package com.gungun.music.crash

import android.content.Context
import android.os.Build
import com.gungun.music.BuildConfig
import java.io.File
import java.util.concurrent.Executors

/**
 * Opt-in, privacy-friendly crash reporter for Gungun Music.
 *
 * - Disabled by default (requires explicit user consent via Settings → Privacy).
 * - Requires a configured HTTPS endpoint (`BuildConfig.CRASH_REPORT_ENDPOINT`).
 * - Redacts tokens, cookies, private URLs, paths, and emails before persisting/sending.
 * - Fails silently offline or when the endpoint is unavailable; never crashes the app.
 */
class CrashReporter(
    private val reportsDir: File,
    private val endpoint: String = BuildConfig.CRASH_REPORT_ENDPOINT,
    private val appVersionName: String = BuildConfig.VERSION_NAME,
    private val appVersionCode: Int = BuildConfig.VERSION_CODE,
    private val buildType: String = BuildConfig.BUILD_TYPE,
    private val sdkInt: Int = Build.VERSION.SDK_INT,
    private val deviceManufacturer: String = Build.MANUFACTURER.orEmpty(),
    private val deviceModel: String = Build.MODEL.orEmpty(),
    private val transport: CrashReportTransport = HttpCrashReportTransport()
) {
    private val executor = Executors.newSingleThreadExecutor()

    @Volatile
    private var consentEnabled: Boolean = false

    val isEndpointConfigured: Boolean
        get() = endpoint.trim().startsWith("https://")

    val isActive: Boolean
        get() = consentEnabled && isEndpointConfigured

    fun setConsentEnabled(enabled: Boolean) {
        consentEnabled = enabled
        if (enabled && isEndpointConfigured) {
            flushPendingReportsAsync()
        }
    }

    fun isConsentEnabled(): Boolean = consentEnabled

    fun installUncaughtExceptionHandler() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                handleCrash(throwable)
            } catch (_: Throwable) {
                // Never mask the original crash or throw from the handler.
            } finally {
                previous?.uncaughtException(thread, throwable)
            }
        }
    }

    /** Records a redacted crash report locally if consent and endpoint are active. Returns true if saved. */
    fun handleCrash(throwable: Throwable): Boolean {
        if (!consentEnabled || !isEndpointConfigured) return false
        return try {
            reportsDir.mkdirs()
            pruneOldReports()
            val payload = CrashReportPayload.fromThrowable(
                throwable = throwable,
                appVersionName = appVersionName,
                appVersionCode = appVersionCode,
                buildType = buildType,
                sdkInt = sdkInt,
                deviceManufacturer = deviceManufacturer,
                deviceModel = deviceModel
            )
            val file = File(reportsDir, "crash_${payload.timestampMs}.json")
            file.writeText(payload.toJsonString(), Charsets.UTF_8)
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun pendingReportCount(): Int =
        reportsDir.listFiles { f -> f.isFile && f.name.endsWith(".json") }?.size ?: 0

    fun flushPendingReportsAsync() {
        if (!isActive) return
        executor.execute { flushPendingReports() }
    }

    /** Attempts to upload queued crash reports synchronously. Deletes each report only on HTTP 2xx. */
    fun flushPendingReports(): Int {
        if (!isActive) return 0
        val files = reportsDir.listFiles { f -> f.isFile && f.name.endsWith(".json") }
            ?.sortedBy { it.name }
            ?: return 0
        var sentCount = 0
        for (file in files) {
            val ok = try {
                val body = file.readText(Charsets.UTF_8)
                transport.send(endpoint, body)
            } catch (_: Throwable) {
                false
            }
            if (ok) {
                file.delete()
                sentCount++
            } else {
                // Stop early when offline/unreachable to avoid unnecessary retries.
                break
            }
        }
        return sentCount
    }

    fun clearPendingReports() {
        reportsDir.listFiles { f -> f.isFile && f.name.endsWith(".json") }?.forEach { it.delete() }
    }

    private fun pruneOldReports() {
        val existing = reportsDir.listFiles { f -> f.isFile && f.name.endsWith(".json") }
            ?.sortedBy { it.lastModified() }
            ?: return
        val excess = existing.size - (MAX_PENDING_REPORTS - 1)
        if (excess > 0) {
            existing.take(excess).forEach { it.delete() }
        }
    }

    companion object {
        const val MAX_PENDING_REPORTS = 5

        fun create(context: Context): CrashReporter =
            CrashReporter(reportsDir = File(context.filesDir, "crash_reports"))
    }
}
