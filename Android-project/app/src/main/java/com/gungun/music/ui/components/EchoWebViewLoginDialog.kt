package com.gungun.music.ui.components

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.util.Base64
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.gungun.music.ui.theme.GungunSpacing
import com.gungun.music.ui.theme.GungunTheme
import dev.brahmkshatriya.echo.common.helpers.WebViewRequest
import dev.brahmkshatriya.echo.common.models.NetworkRequest
import dev.brahmkshatriya.echo.common.models.User
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.CopyOnWriteArrayList

private const val SPOTIFY_MOBILE_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/137.0.0.0 Mobile Safari/537.36"

/** True when [url] is a Google sign-in page, which Google blocks inside app WebViews. */
private fun isGoogleAuthUrl(url: String): Boolean {
    val host = runCatching { Uri.parse(url).host }.getOrNull()?.lowercase() ?: return false
    return host == "accounts.google.com" ||
        host.endsWith(".accounts.google.com") ||
        host == "accounts.youtube.com" ||
        host == "myaccount.google.com"
}

/**
 * Decodes an inline `data:text/html` URL (base64 or URL-encoded) into plain HTML.
 * WebView can block top-level navigations to `data:` URLs on some versions, so the dialog
 * loads this HTML with [WebView.loadDataWithBaseURL] instead of [WebView.loadUrl].
 */
private fun decodeDataHtmlUrl(url: String): String? {
    if (!url.startsWith("data:", ignoreCase = true)) return null
    val comma = url.indexOf(',')
    if (comma <= 5) return null
    val header = url.substring(5, comma).lowercase()
    if (!header.startsWith("text/html")) return null
    val body = url.substring(comma + 1)
    return runCatching {
        if (header.contains(";base64")) {
            String(Base64.decode(body, Base64.DEFAULT), Charsets.UTF_8)
        } else {
            Uri.decode(body)
        }
    }.getOrNull()
}

/**
 * Full-screen WebView sign-in screen driven by an Echo [WebViewRequest] (`Cookie`, `Headers`, or `Evaluate`).
 * It renders as an in-app overlay in the Activity window (not a Compose Dialog, where WebView can stay
 * blank on some devices). Intercepts background requests, retries safely when cookies are not yet ready,
 * and automatically closes back into Stealth as soon as sign-in completes without leaving the user on the website.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun EchoWebViewLoginDialog(
    title: String,
    request: WebViewRequest<List<User>>,
    onSuccess: (User) -> Unit,
    onDismiss: () -> Unit,
    onError: (String) -> Unit
) {
    val palette = GungunTheme.palette
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(true) }
    var completingSignIn by remember { mutableStateOf(false) }
    var inFlight by remember { mutableStateOf(false) }
    var completed by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var googleBlocked by remember { mutableStateOf(false) }
    // Google blocks OAuth inside app WebViews for Spotify, so only the Spotify flow
    // stops Google sign-in and shows guidance. Other sources (for example YouTube)
    // keep their normal WebView sign-in flow.
    val spotifyFlow = remember(request) {
        request.stopUrlRegex.pattern.contains("spotify", ignoreCase = true)
    }
    val webViewRef = remember { mutableStateOf<WebView?>(null) }
    val intercepted = remember { CopyOnWriteArrayList<NetworkRequest>() }

    BackHandler(enabled = true) { onDismiss() }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                val view = webViewRef.value
                webViewRef.value = null
                view?.stopLoading()
                view?.removeAllViews()
                view?.destroy()
            }
        }
    }

    fun collectCookieString(url: String): String {
        val cm = CookieManager.getInstance()
        cm.flush()
        val direct = cm.getCookie(url).orEmpty()
        val relatedUrls = when {
            url.contains("youtube.com", ignoreCase = true) ->
                listOf("https://www.youtube.com", "https://music.youtube.com", url)
            url.contains("spotify.com", ignoreCase = true) ->
                listOf("https://accounts.spotify.com", "https://open.spotify.com", "https://www.spotify.com", url)
            else -> return direct
        }
        val merged = LinkedHashMap<String, String>()
        for (origin in relatedUrls) {
            cm.getCookie(origin).orEmpty().split(";").forEach { pair ->
                val trimmed = pair.trim()
                val eq = trimmed.indexOf('=')
                if (eq > 0) {
                    merged[trimmed.substring(0, eq).trim()] = trimmed.substring(eq + 1).trim()
                }
            }
        }
        return if (merged.isNotEmpty()) {
            merged.entries.joinToString("; ") { "${it.key}=${it.value}" }
        } else {
            direct
        }
    }

    fun needsMoreCookies(url: String, cookie: String): Boolean {
        if (url.contains("spotify.com", ignoreCase = true)) {
            return !cookie.contains("sp_dc")
        }
        return cookie.isBlank()
    }

    fun tryComplete(view: WebView?, url: String, allowEval: Boolean) {
        if (completed || inFlight) return
        if (!request.stopUrlRegex.containsMatchIn(url)) return

        completingSignIn = true
        inFlight = true
        val netReq = NetworkRequest(url = url)

        when (request) {
            is WebViewRequest.Cookie -> {
                scope.launch {
                    // Brief pause allows Set-Cookie headers to flush into CookieManager.
                    delay(250L)
                    var cookie = collectCookieString(url)
                    var attempts = 0
                    while (needsMoreCookies(url, cookie) && attempts < 12) {
                        delay(250L)
                        cookie = collectCookieString(url)
                        attempts++
                    }
                    if (needsMoreCookies(url, cookie)) {
                        // Login is not finished yet (for example a public Spotify page before sign-in).
                        // Keep the dialog open and wait for a later navigation with the real cookie.
                        inFlight = false
                        completingSignIn = false
                        return@launch
                    }
                    val res = runCatching {
                        withContext(Dispatchers.IO) { request.onStop(netReq, cookie) }
                    }
                    res.onSuccess { users ->
                        val chosen = users?.firstOrNull()
                        if (chosen != null) {
                            completed = true
                            view?.stopLoading()
                            onSuccess(chosen)
                        } else {
                            inFlight = false
                            completingSignIn = false
                        }
                    }.onFailure { err ->
                        inFlight = false
                        completingSignIn = false
                        onError(err.message ?: "Sign-in failed.")
                    }
                }
            }
            is WebViewRequest.Headers -> {
                scope.launch {
                    delay(250L)
                    val res = runCatching {
                        withContext(Dispatchers.IO) { request.onStop(intercepted.toList()) }
                    }
                    res.onSuccess { users ->
                        val chosen = users?.firstOrNull()
                        if (chosen != null) {
                            completed = true
                            view?.stopLoading()
                            onSuccess(chosen)
                        } else {
                            inFlight = false
                            completingSignIn = false
                        }
                    }.onFailure { err ->
                        inFlight = false
                        completingSignIn = false
                        onError(err.message ?: "Sign-in failed.")
                    }
                }
            }
            is WebViewRequest.Evaluate -> {
                if (!allowEval) {
                    inFlight = false
                    return
                }
                view?.evaluateJavascript(request.javascriptToEvaluate) { raw ->
                    scope.launch {
                        val res = runCatching {
                            withContext(Dispatchers.IO) { request.onStop(netReq, raw) }
                        }
                        res.onSuccess { users ->
                            val chosen = users?.firstOrNull()
                            if (chosen != null) {
                                completed = true
                                view.stopLoading()
                                onSuccess(chosen)
                            } else {
                                inFlight = false
                            }
                        }.onFailure { err ->
                            inFlight = false
                            completingSignIn = false
                            onError(err.message ?: "Sign-in failed.")
                        }
                    }
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = GungunSpacing.md, vertical = GungunSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.primaryText,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close sign in",
                        tint = palette.primaryText
                    )
                }
            }
            if (loading) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = palette.accent,
                    trackColor = palette.divider
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clipToBounds()
            ) {
                AndroidView(
                    modifier = Modifier
                        .fillMaxSize()
                        .clipToBounds(),
                    factory = { ctx ->
                        val webView = WebView(ctx).apply {
                            setBackgroundColor(palette.background.toArgb())
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.setSupportMultipleWindows(false)
                            settings.javaScriptCanOpenWindowsAutomatically = false
                            settings.allowFileAccess = false
                            settings.allowContentAccess = false
                            settings.cacheMode =
                                if (request.dontCache) WebSettings.LOAD_NO_CACHE else WebSettings.LOAD_DEFAULT
                            val initialUserAgent = request.initialUrl.headers.entries
                                .firstOrNull { it.key.equals("User-Agent", ignoreCase = true) }
                                ?.value
                            settings.userAgentString = when {
                                // Spotify's accounts page rejects desktop user agents on phones, so
                                // present the sign-in page as the phone's Chrome browser.
                                spotifyFlow -> SPOTIFY_MOBILE_USER_AGENT
                                !initialUserAgent.isNullOrBlank() -> initialUserAgent
                                else -> settings.userAgentString
                            }
                            CookieManager.getInstance().setAcceptCookie(true)
                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                            webChromeClient = WebChromeClient()

                            webViewClient = object : WebViewClient() {
                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    loading = true
                                    loadError = null
                                    if (request is WebViewRequest.Evaluate) {
                                        request.javascriptToEvaluateOnPageStart?.let { js ->
                                            view?.evaluateJavascript(js, null)
                                        }
                                    }
                                    val u = url ?: return
                                    if (spotifyFlow && isGoogleAuthUrl(u)) {
                                        googleBlocked = true
                                        loading = false
                                        view?.stopLoading()
                                        return
                                    }
                                    if (request.stopUrlRegex.containsMatchIn(u)) {
                                        completingSignIn = true
                                        if (request !is WebViewRequest.Evaluate) {
                                            tryComplete(view, u, allowEval = false)
                                        }
                                    }
                                }

                                override fun doUpdateVisitedHistory(
                                    view: WebView?,
                                    url: String?,
                                    isReload: Boolean
                                ) {
                                    super.doUpdateVisitedHistory(view, url, isReload)
                                    val u = url ?: return
                                    tryComplete(view, u, allowEval = true)
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    loading = false
                                    val u = url ?: return
                                    tryComplete(view, u, allowEval = true)
                                }

                                override fun onReceivedError(
                                    view: WebView?,
                                    resourceRequest: WebResourceRequest?,
                                    error: WebResourceError?
                                ) {
                                    super.onReceivedError(view, resourceRequest, error)
                                    if (resourceRequest?.isForMainFrame == true) {
                                        loading = false
                                        loadError = error?.description?.toString()
                                            ?.takeIf { it.isNotBlank() }
                                            ?: "Could not load the sign-in page."
                                    }
                                }

                                override fun onReceivedHttpError(
                                    view: WebView?,
                                    resourceRequest: WebResourceRequest?,
                                    errorResponse: WebResourceResponse?
                                ) {
                                    super.onReceivedHttpError(view, resourceRequest, errorResponse)
                                    if (resourceRequest?.isForMainFrame == true) {
                                        val code = errorResponse?.statusCode ?: 0
                                        if (code >= 400) {
                                            loading = false
                                            loadError = "Sign-in page returned error $code."
                                        }
                                    }
                                }

                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    resourceRequest: WebResourceRequest?
                                ): Boolean {
                                    val u = resourceRequest?.url?.toString() ?: return false
                                    if (spotifyFlow && isGoogleAuthUrl(u)) {
                                        // Google blocks OAuth inside embedded WebViews. Stop the
                                        // navigation and explain how to sign in instead.
                                        loading = false
                                        googleBlocked = true
                                        return true
                                    }
                                    if (request is WebViewRequest.Headers &&
                                        request.interceptUrlRegex.containsMatchIn(u)
                                    ) {
                                        val headers = resourceRequest.requestHeaders?.toMap().orEmpty()
                                        intercepted += NetworkRequest(url = u, headers = headers)
                                    }
                                    if (request.stopUrlRegex.containsMatchIn(u)) {
                                        completingSignIn = true
                                    }
                                    return false
                                }

                                override fun shouldInterceptRequest(
                                    view: WebView?,
                                    resourceRequest: WebResourceRequest?
                                ): WebResourceResponse? {
                                    val u = resourceRequest?.url?.toString()
                                    if (u != null && request is WebViewRequest.Headers &&
                                        request.interceptUrlRegex.containsMatchIn(u)
                                    ) {
                                        val headers = resourceRequest.requestHeaders?.toMap().orEmpty()
                                        intercepted += NetworkRequest(url = u, headers = headers)
                                    }
                                    return super.shouldInterceptRequest(view, resourceRequest)
                                }
                            }

                            webViewRef.value = this
                        }

                        val initialUrl = request.initialUrl.url
                        val inlineHtml = decodeDataHtmlUrl(initialUrl)
                        if (inlineHtml != null) {
                            // Extension login pages written as inline HTML.
                            val baseUrl = if (spotifyFlow) {
                                "https://accounts.spotify.com/"
                            } else {
                                "https://example.com/"
                            }
                            webView.loadDataWithBaseURL(baseUrl, inlineHtml, "text/html", "utf-8", null)
                        } else {
                            val extraHeaders = if (initialUrl.startsWith("http", ignoreCase = true)) {
                                request.initialUrl.headers.filterKeys {
                                    !it.equals("User-Agent", ignoreCase = true)
                                }
                            } else {
                                emptyMap()
                            }
                            webView.loadUrl(initialUrl, extraHeaders)
                        }

                        // Wrap the WebView in a FrameLayout with explicit match-parent layout params.
                        // Compose interop can otherwise measure WebView wrongly and leave it blank.
                        FrameLayout(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            addView(
                                webView,
                                FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            )
                        }
                    }
                )

                loadError?.let { message ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(palette.background),
                        contentAlignment = Alignment.Center
                    ) {
                        GlassCard(elevated = true) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(
                                    horizontal = GungunSpacing.lg,
                                    vertical = GungunSpacing.md
                                )
                            ) {
                                Text(
                                    text = "Sign-in page did not load",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.primaryText
                                )
                                Spacer(modifier = Modifier.height(GungunSpacing.xs))
                                Text(
                                    text = message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.secondaryText,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(GungunSpacing.md))
                                GlassButton(
                                    text = "Retry",
                                    primary = true,
                                    onClick = {
                                        loadError = null
                                        loading = true
                                        val view = webViewRef.value ?: return@GlassButton
                                        val url = request.initialUrl.url
                                        val html = decodeDataHtmlUrl(url)
                                        if (html != null) {
                                            val baseUrl =
                                                if (spotifyFlow) {
                                                    "https://accounts.spotify.com/"
                                                } else {
                                                    "https://example.com/"
                                                }
                                            view.loadDataWithBaseURL(baseUrl, html, "text/html", "utf-8", null)
                                        } else {
                                            view.reload()
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                googleBlocked.takeIf { it }?.let {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(palette.background),
                        contentAlignment = Alignment.Center
                    ) {
                        GlassCard(elevated = true) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(
                                    horizontal = GungunSpacing.lg,
                                    vertical = GungunSpacing.md
                                )
                            ) {
                                Text(
                                    text = "Google sign-in does not work in apps",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.primaryText,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(GungunSpacing.xs))
                                Text(
                                    text = "Google blocks its sign-in page inside apps. Go back and sign in with your Spotify email and password instead. If your Spotify account was made with Google, first set a password at spotify.com/password-reset.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.secondaryText,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(GungunSpacing.md))
                                GlassButton(
                                    text = "Back to sign in",
                                    primary = true,
                                    onClick = {
                                        googleBlocked = false
                                        loading = true
                                        val view = webViewRef.value
                                        if (view != null && view.canGoBack()) view.goBack()
                                    }
                                )
                                Spacer(modifier = Modifier.height(GungunSpacing.xs))
                                GlassButton(
                                    text = "Open password reset page",
                                    primary = false,
                                    onClick = {
                                        runCatching {
                                            context.startActivity(
                                                Intent(
                                                    Intent.ACTION_VIEW,
                                                    Uri.parse("https://www.spotify.com/password-reset")
                                                )
                                            )
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                // Covers the external website as soon as post-login redirect hits stopUrlRegex,
                // returning the user directly back into Stealth.
                if (completingSignIn) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(palette.background.copy(alpha = 0.94f)),
                        contentAlignment = Alignment.Center
                    ) {
                        GlassCard(elevated = true) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = GungunSpacing.lg, vertical = GungunSpacing.md)
                            ) {
                                CircularProgressIndicator(color = palette.accent)
                                Spacer(modifier = Modifier.height(GungunSpacing.md))
                                Text(
                                    text = "Returning to Stealth…",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.primaryText
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
