package com.gungun.music.crash

/**
 * Minimal, privacy-safe crash report payload.
 * Intentionally excludes song titles, listening history, usernames, cookies,
 * tokens, private URLs, local file paths, and advertising/device tracking IDs.
 *
 * Uses a self-contained JSON encoder so serialization has zero dependency on
 * Android framework stubs and is directly testable on the JVM.
 */
data class CrashReportPayload(
    val appVersionName: String,
    val appVersionCode: Int,
    val buildType: String,
    val sdkInt: Int,
    val deviceManufacturer: String,
    val deviceModel: String,
    val exceptionClass: String,
    val message: String,
    val stackTrace: String,
    val timestampMs: Long
) {
    fun toJsonString(): String {
        val redactedMessage = SensitiveDataRedactor.redact(message).take(MAX_MESSAGE_LENGTH)
        val redactedStack = SensitiveDataRedactor.redact(stackTrace).take(MAX_STACK_LENGTH)
        return buildString {
            append('{')
            append("\"appVersionName\":").append(jsonQuote(appVersionName)).append(',')
            append("\"appVersionCode\":").append(appVersionCode).append(',')
            append("\"buildType\":").append(jsonQuote(buildType)).append(',')
            append("\"sdkInt\":").append(sdkInt).append(',')
            append("\"deviceManufacturer\":").append(jsonQuote(deviceManufacturer)).append(',')
            append("\"deviceModel\":").append(jsonQuote(deviceModel)).append(',')
            append("\"exceptionClass\":").append(jsonQuote(exceptionClass)).append(',')
            append("\"message\":").append(jsonQuote(redactedMessage)).append(',')
            append("\"stackTrace\":").append(jsonQuote(redactedStack)).append(',')
            append("\"timestampMs\":").append(timestampMs)
            append('}')
        }
    }

    private fun jsonQuote(value: String): String = buildString(value.length + 2) {
        append('"')
        for (ch in value) {
            when (ch) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\b' -> append("\\b")
                '\u000C' -> append("\\f")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (ch.code < 0x20) {
                    append("\\u")
                    append(ch.code.toString(16).padStart(4, '0'))
                } else {
                    append(ch)
                }
            }
        }
        append('"')
    }

    companion object {
        const val MAX_MESSAGE_LENGTH = 512
        const val MAX_STACK_LENGTH = 8_192

        fun fromThrowable(
            throwable: Throwable,
            appVersionName: String,
            appVersionCode: Int,
            buildType: String,
            sdkInt: Int,
            deviceManufacturer: String,
            deviceModel: String,
            timestampMs: Long = System.currentTimeMillis()
        ): CrashReportPayload = CrashReportPayload(
            appVersionName = appVersionName,
            appVersionCode = appVersionCode,
            buildType = buildType,
            sdkInt = sdkInt,
            deviceManufacturer = deviceManufacturer,
            deviceModel = deviceModel,
            exceptionClass = throwable::class.java.name,
            message = SensitiveDataRedactor.redact(throwable.message).take(MAX_MESSAGE_LENGTH),
            stackTrace = SensitiveDataRedactor.redact(throwable.stackTraceToString()).take(MAX_STACK_LENGTH),
            timestampMs = timestampMs
        )
    }
}
