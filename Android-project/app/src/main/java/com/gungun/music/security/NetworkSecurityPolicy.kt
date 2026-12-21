package com.gungun.music.security

import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import java.io.IOException
import java.net.URI

/**
 * Reusable HTTPS-first URL validation and redirect protection policy.
 *
 * Enforces:
 * - HTTPS required for remote streams, downloads, and authentication flows.
 * - Cleartext HTTP rejected by default (no wildcard exceptions).
 * - HTTPS-to-HTTP downgrade redirects rejected.
 * - Malformed URIs and embedded credentials (`user:pass@host`) rejected.
 * - Local media URIs (`content://`, `file://`, `android.resource://`) remain permitted
 *   for offline playback.
 * - Sensitive headers (`Authorization`, `Cookie`, `Proxy-Authorization`) are stripped on
 *   cross-origin redirects to prevent credential leakage.
 */
object NetworkSecurityPolicy {

    sealed class UrlValidationResult {
        data class Allowed(val normalizedUrl: String, val isLocal: Boolean) : UrlValidationResult()
        data class Rejected(val reason: String) : UrlValidationResult()
    }

    private val LOCAL_SCHEMES = setOf("content", "file", "android.resource")
    private val SENSITIVE_HEADERS = setOf("authorization", "cookie", "proxy-authorization")

    fun isLocalMediaUri(rawUrl: String): Boolean {
        val scheme = runCatching { URI(rawUrl.trim()).scheme?.lowercase() }.getOrNull()
        return scheme in LOCAL_SCHEMES
    }

    /**
     * Validates a remote stream or download URL.
     * Local URIs are permitted so offline audio playback is unaffected.
     */
    fun validateStreamUrl(
        rawUrl: String,
        allowCleartext: Boolean = false
    ): UrlValidationResult {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) {
            return UrlValidationResult.Rejected("Stream URL is empty.")
        }
        val uri = try {
            URI(trimmed)
        } catch (_: Exception) {
            return UrlValidationResult.Rejected("Stream URL is malformed.")
        }
        val scheme = uri.scheme?.lowercase()
            ?: return UrlValidationResult.Rejected("Stream URL is missing a scheme.")

        if (scheme in LOCAL_SCHEMES) {
            return UrlValidationResult.Allowed(trimmed, isLocal = true)
        }

        return validateRemoteUri(uri, trimmed, allowCleartext, contextLabel = "Stream")
    }

    /**
     * Validates a URL used for WebView authentication.
     * Strictly requires HTTPS and rejects embedded credentials and local/script schemes.
     */
    fun validateAuthUrl(rawUrl: String): UrlValidationResult {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) {
            return UrlValidationResult.Rejected("Authentication URL is empty.")
        }
        val uri = try {
            URI(trimmed)
        } catch (_: Exception) {
            return UrlValidationResult.Rejected("Authentication URL is malformed.")
        }
        return validateRemoteUri(uri, trimmed, allowCleartext = false, contextLabel = "Authentication")
    }

    /**
     * Validates an HTTP redirect transition from [fromUrl] to [toUrl].
     * Rejects HTTPS-to-HTTP downgrades, malformed destinations, and embedded credentials.
     */
    fun validateRedirect(
        fromUrl: String,
        toUrl: String,
        allowCleartext: Boolean = false
    ): UrlValidationResult {
        val fromUri = try {
            URI(fromUrl.trim())
        } catch (_: Exception) {
            return UrlValidationResult.Rejected("Origin URL is malformed.")
        }
        val toTrimmed = toUrl.trim()
        val toUri = try {
            URI(toTrimmed)
        } catch (_: Exception) {
            return UrlValidationResult.Rejected("Redirect destination URL is malformed.")
        }

        val fromScheme = fromUri.scheme?.lowercase()
        val toScheme = toUri.scheme?.lowercase()
            ?: return UrlValidationResult.Rejected("Redirect destination is missing a scheme.")

        if (fromScheme == "https" && toScheme == "http") {
            return UrlValidationResult.Rejected(
                "Insecure redirect blocked: HTTPS to HTTP downgrade is not permitted."
            )
        }

        return validateRemoteUri(toUri, toTrimmed, allowCleartext, contextLabel = "Redirect")
    }

    /**
     * Returns true when redirecting from [fromUrl] to [toUrl] crosses origin boundaries
     * (scheme, host, or effective port differ), indicating sensitive auth headers must be stripped.
     */
    fun isCrossOrigin(fromUrl: String, toUrl: String): Boolean {
        val a = runCatching { URI(fromUrl.trim()) }.getOrNull() ?: return true
        val b = runCatching { URI(toUrl.trim()) }.getOrNull() ?: return true
        val portA = effectivePort(a)
        val portB = effectivePort(b)
        return !a.scheme.equals(b.scheme, ignoreCase = true) ||
            !a.host.equals(b.host, ignoreCase = true) ||
            portA != portB
    }

    /**
     * Strips query parameters, fragments, and userinfo before writing any URL to logs or errors.
     */
    fun sanitizeUrlForLogging(rawUrl: String): String {
        val uri = runCatching { URI(rawUrl.trim()) }.getOrNull() ?: return "<invalid-url>"
        val scheme = uri.scheme?.lowercase() ?: return "<invalid-url>"
        val host = uri.host ?: return "$scheme://<no-host>"
        val portSuffix = if (uri.port != -1) ":${uri.port}" else ""
        return "$scheme://$host$portSuffix/..."
    }

    /**
     * Creates an [OkHttpClient] hardened with HTTPS-first redirect validation and
     * cross-origin credential header stripping. Intended for Agent 1's `ExtensionManager`.
     */
    fun createSecureOkHttpClient(base: OkHttpClient = OkHttpClient()): OkHttpClient {
        return base.newBuilder()
            .followRedirects(false)
            .followSslRedirects(false)
            .addNetworkInterceptor(SafeRedirectInterceptor())
            .build()
    }

    /**
     * OkHttp interceptor that validates redirect hops manually against [validateRedirect]
     * and strips sensitive auth headers when crossing origin boundaries.
     */
    class SafeRedirectInterceptor(
        private val maxRedirects: Int = 5
    ) : Interceptor {
        override fun intercept(chain: Interceptor.Chain): Response {
            var request = chain.request()
            val initialCheck = validateStreamUrl(request.url.toString())
            if (initialCheck is UrlValidationResult.Rejected) {
                throw IOException(initialCheck.reason)
            }

            var redirects = 0
            var response = chain.proceed(request)
            while (response.isRedirect && redirects < maxRedirects) {
                val location = response.header("Location") ?: return response
                val resolved = request.url.resolve(location)
                    ?: throw IOException("Redirect destination URL is malformed.")
                val fromUrl = request.url.toString()
                val toUrl = resolved.toString()

                val check = validateRedirect(fromUrl, toUrl)
                if (check is UrlValidationResult.Rejected) {
                    response.close()
                    throw IOException(check.reason)
                }

                val crossOrigin = isCrossOrigin(fromUrl, toUrl)
                val nextBuilder = request.newBuilder().url(resolved)
                if (crossOrigin) {
                    for (name in request.headers.names()) {
                        if (name.lowercase() in SENSITIVE_HEADERS) {
                            nextBuilder.removeHeader(name)
                        }
                    }
                }
                response.close()
                request = nextBuilder.build()
                response = chain.proceed(request)
                redirects++
            }
            if (response.isRedirect && redirects >= maxRedirects) {
                response.close()
                throw IOException("Too many redirects.")
            }
            return response
        }
    }

    private fun validateRemoteUri(
        uri: URI,
        normalized: String,
        allowCleartext: Boolean,
        contextLabel: String
    ): UrlValidationResult {
        val scheme = uri.scheme?.lowercase()
        when (scheme) {
            "https" -> Unit
            "http" -> if (!allowCleartext) {
                return UrlValidationResult.Rejected(
                    "$contextLabel requires an unsupported insecure HTTP connection. Only HTTPS is allowed."
                )
            }
            else -> return UrlValidationResult.Rejected(
                "$contextLabel uses an unsupported URL scheme."
            )
        }
        val host = uri.host
        if (host.isNullOrBlank()) {
            return UrlValidationResult.Rejected("$contextLabel URL is missing a valid host.")
        }
        if (!uri.rawUserInfo.isNullOrEmpty()) {
            return UrlValidationResult.Rejected(
                "$contextLabel URL must not contain embedded credentials."
            )
        }
        return UrlValidationResult.Allowed(normalized, isLocal = false)
    }

    private fun effectivePort(uri: URI): Int {
        if (uri.port != -1) return uri.port
        return when (uri.scheme?.lowercase()) {
            "https" -> 443
            "http" -> 80
            else -> -1
        }
    }
}
