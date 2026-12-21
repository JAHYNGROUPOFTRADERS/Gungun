package com.gungun.music.crash

import java.net.HttpURLConnection
import java.net.URL

interface CrashReportTransport {
    /** Returns true if the report was accepted by the endpoint (HTTP 2xx). */
    fun send(endpoint: String, jsonBody: String): Boolean
}

/**
 * Minimal zero-dependency HTTPS POST transport using [HttpURLConnection].
 * Rejects non-HTTPS endpoints and never throws on network errors.
 */
class HttpCrashReportTransport(
    private val connectTimeoutMs: Int = 5_000,
    private val readTimeoutMs: Int = 5_000
) : CrashReportTransport {

    override fun send(endpoint: String, jsonBody: String): Boolean {
        val trimmed = endpoint.trim()
        if (!trimmed.startsWith("https://")) return false
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(trimmed).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
            conn.outputStream.use { out ->
                out.write(jsonBody.toByteArray(Charsets.UTF_8))
            }
            conn.responseCode in 200..299
        } catch (_: Throwable) {
            false
        } finally {
            conn?.disconnect()
        }
    }
}
