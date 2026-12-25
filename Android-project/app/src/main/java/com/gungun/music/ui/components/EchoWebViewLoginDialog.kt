package com.gungun.music.ui.components

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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

/**
 * Full-screen WebView sign-in dialog driven by an Echo [WebViewRequest] (`Cookie`, `Headers`, or `Evaluate`).
 * Intercepts background requests, retries safely when cookies are not yet ready, and automatically
 * closes back into Gungun as soon as sign-in completes without leaving the user on the website.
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
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(true) }
    var completingSignIn by remember { mutableStateOf(false) }
    var inFlight by remember { mutableStateOf(false) }
    var completed by remember { mutableStateOf(false) }
    val intercepted = remember { CopyOnWriteArrayList<NetworkRequest>() }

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

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.background)
                .statusBarsPadding()
        ) {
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
            Box(modifier = Modifier.fillMaxSize()) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.setSupportMultipleWindows(false)
                            settings.javaScriptCanOpenWindowsAutomatically = false
                            val initialUserAgent = request.initialUrl.headers.entries
                                .firstOrNull { it.key.equals("User-Agent", ignoreCase = true) }
                                ?.value
                            if (!initialUserAgent.isNullOrBlank()) {
                                settings.userAgentString = initialUserAgent
                            }
                            CookieManager.getInstance().setAcceptCookie(true)
                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                            webViewClient = object : WebViewClient() {
                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    loading = true
                                    if (request is WebViewRequest.Evaluate) {
                                        request.javascriptToEvaluateOnPageStart?.let { js ->
                                            view?.evaluateJavascript(js, null)
                                        }
                                    }
                                    val u = url ?: return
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

                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    resourceRequest: WebResourceRequest?
                                ): Boolean {
                                    val u = resourceRequest?.url?.toString() ?: return false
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

                            // WebView ignores extra headers on non-HTTP URLs such as data: login pages.
                            val extraHeaders = if (request.initialUrl.url.startsWith("http", ignoreCase = true)) {
                                request.initialUrl.headers.filterKeys {
                                    !it.equals("User-Agent", ignoreCase = true)
                                }
                            } else {
                                emptyMap()
                            }
                            loadUrl(request.initialUrl.url, extraHeaders)
                        }
                    }
                )

                // Covers the external website as soon as post-login redirect hits stopUrlRegex,
                // returning the user directly back into Gungun.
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
                                    text = "Returning to Gungun…",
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
