package com.gungun.music.crash

/**
 * Strips credentials, cookies, private URLs, local file paths, and emails from
 * crash messages and stack traces before any report is stored or transmitted.
 */
object SensitiveDataRedactor {

    private val bearerRegex = Regex("""(?i)\b(bearer|basic)\s+[A-Za-z0-9._\-+=/]{6,}""")
    private val jwtRegex = Regex("""\beyJ[A-Za-z0-9_-]{8,}\.[A-Za-z0-9_-]{8,}\.[A-Za-z0-9_-]{8,}\b""")
    private val authHeaderRegex = Regex("""(?i)\b(authorization|proxy-authorization|x-api-key|api[_-]?key|access[_-]?token|refresh[_-]?token|id[_-]?token|client[_-]?secret|password|passwd|secret)\s*[:=]\s*[^\s,;'"}\]]+""")
    private val cookieHeaderRegex = Regex("""(?i)\b(set-cookie|cookie)\s*:\s*[^\r\n]+""")
    private val knownCookieRegex = Regex("""(?i)\b(SAPISID|HSID|SSID|APISID|SID|SIDCC|__Secure-[A-Za-z0-9_-]+|JSESSIONID|PHPSESSID)=[^\s;,'"&]+""")
    private val urlWithQueryRegex = Regex("""https?://[^\s"'<>)\]]+""")
    private val contentOrFileUriRegex = Regex("""(?i)\b(content|file)://[^\s"'<>)\]]+""")
    private val unixPathRegex = Regex("""/(?:storage|sdcard|data|mnt|proc|system/data)/[^\s"'<>)\]:,]+""")
    private val emailRegex = Regex("""[A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,}""")

    fun redact(input: String?): String {
        if (input.isNullOrEmpty()) return ""
        var out = input
        out = cookieHeaderRegex.replace(out) { "${it.groupValues[1]}: [REDACTED_COOKIE]" }
        out = knownCookieRegex.replace(out) { "${it.groupValues[1]}=[REDACTED_COOKIE]" }
        out = jwtRegex.replace(out, "[REDACTED_JWT]")
        out = bearerRegex.replace(out) { "${it.groupValues[1]} [REDACTED_TOKEN]" }
        out = authHeaderRegex.replace(out) { "${it.groupValues[1]}=[REDACTED]" }
        out = urlWithQueryRegex.replace(out) { match ->
            val raw = match.value
            val schemeEnd = raw.indexOf("://")
            val pathStart = if (schemeEnd >= 0) raw.indexOf('/', schemeEnd + 3) else -1
            if (pathStart > 0) {
                "${raw.substring(0, pathStart)}/[REDACTED_URL]"
            } else {
                raw.substringBefore('?').substringBefore('#')
            }
        }
        out = contentOrFileUriRegex.replace(out) { "${it.groupValues[1]}://[REDACTED_PATH]" }
        out = unixPathRegex.replace(out, "[REDACTED_PATH]")
        out = emailRegex.replace(out, "[REDACTED_EMAIL]")
        return out
    }
}
