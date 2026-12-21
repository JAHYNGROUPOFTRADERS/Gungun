package com.gungun.music.data.extension

import com.google.gson.JsonParser
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

/**
 * Trust / signature status reported to the user prior to installing any extension package.
 *
 * NOTE: A locally calculated SHA-256 hash verifies file integrity only; it does NOT verify
 * publisher authenticity. Gungun does not currently perform cryptographic publisher
 * certificate verification against an allow-list.
 */
enum class ExtensionVerificationStatus(val label: String) {
    UNSIGNED_UNVERIFIED("Unsigned / Unverified publisher")
}

/**
 * Metadata and security assessment for a validated extension archive, produced BEFORE
 * any extension code is loaded or executed.
 */
data class ExtensionPreview(
    val stagingId: String,
    val id: String,
    val name: String,
    val version: String,
    val entryClass: String,
    val description: String?,
    val developer: String?,
    val apiVersion: Int?,
    val sourceLabel: String,
    val fileSizeBytes: Long,
    val sha256: String,
    val capabilities: List<String>,
    val verificationStatus: ExtensionVerificationStatus = ExtensionVerificationStatus.UNSIGNED_UNVERIFIED,
    val securityWarning: String = DEFAULT_SECURITY_WARNING
) {
    companion object {
        const val DEFAULT_SECURITY_WARNING =
            "This extension is unsigned and its publisher is unverified. " +
                "Extension code runs inside the Gungun process with access to the network " +
                "and app storage. Only install files from sources you trust."
    }
}

/** Internal validated manifest extracted without loading DEX bytecode. */
data class ValidatedExtensionManifest(
    val id: String,
    val name: String,
    val version: String,
    val entryClass: String,
    val description: String?,
    val developer: String? = null,
    val apiVersion: Int? = null,
    val capabilities: List<String> = emptyList(),
    val format: String = "gungun-json"
)

/**
 * Pure-JVM validator for user-provided extension archives (`.eapk`, `.apk`, `.zip`, `.jar`).
 *
 * Validates archive structure, entry names (path traversal defense), decompression size/ratio
 * limits (zip-bomb defense), duplicate entries, suspicious native library placement, and
 * manifest format/fields — all without loading or executing any extension bytecode.
 */
object ExtensionValidator {
    const val MANIFEST_NAME = "gungun-extension.json"
    const val SUPPORTED_API_VERSION = 1

    const val MAX_ARCHIVE_BYTES: Long = 25L * 1024L * 1024L // 25 MiB
    const val MAX_UNCOMPRESSED_BYTES: Long = 100L * 1024L * 1024L // 100 MiB
    const val MAX_ENTRY_COUNT: Int = 2_000
    const val MAX_SINGLE_ENTRY_BYTES: Long = 32L * 1024L * 1024L // 32 MiB
    const val MAX_COMPRESSION_RATIO: Long = 50L
    const val RATIO_CHECK_MIN_BYTES: Long = 1L * 1024L * 1024L // 1 MiB

    private val ID_REGEX = Regex("^[a-z0-9][a-z0-9._-]{1,40}$")
    private val CLASS_REGEX = Regex("^[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z_][A-Za-z0-9_]*)+$")
    private val ALLOWED_NATIVE_LIB_REGEX = Regex("^lib/[A-Za-z0-9._-]+/[A-Za-z0-9._-]+\\.so$")

    /**
     * Computes a lowercase hex SHA-256 digest of [file].
     * This verifies file integrity only, NOT publisher authenticity.
     */
    fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(8192)
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                digest.update(buf, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    /**
     * Validates an archive entry name to reject path traversal, absolute paths,
     * backslashes, and null bytes.
     */
    fun isSafeEntryName(name: String): Boolean {
        if (name.isBlank()) return false
        if (name.indexOf('\u0000') >= 0) return false
        if (name.startsWith("/") || name.startsWith("\\")) return false
        if (name.contains('\\')) return false
        // Reject Windows drive-letter style prefixes like "C:/..."
        if (name.length >= 2 && name[1] == ':' && name[0].isLetter()) return false
        val segments = name.split('/')
        return segments.none { it == ".." }
    }

    /**
     * Validates a user-provided extension archive and returns an [ExtensionPreview]
     * without executing any code inside the archive.
     */
    fun validate(
        file: File,
        stagingId: String,
        sourceLabel: String
    ): ExtensionPreview {
        if (!file.isFile) error("Extension file does not exist.")
        val fileSize = file.length()
        if (fileSize <= 0L) error("The selected extension file is empty.")
        if (fileSize > MAX_ARCHIVE_BYTES) {
            error("Extension archive exceeds the ${MAX_ARCHIVE_BYTES / (1024 * 1024)} MB size limit.")
        }

        val sha256 = computeSha256(file)
        val hasDex: Boolean
        val hasNativeLibs: Boolean
        val manifestText: String?

        ZipFile(file).use { zip ->
            val seenNames = HashSet<String>()
            var entryCount = 0
            var totalUncompressed = 0L
            var foundDex = false
            var foundNativeLib = false
            var rawManifest: String? = null

            val entries = zip.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                entryCount++
                if (entryCount > MAX_ENTRY_COUNT) {
                    error("Extension archive contains too many entries (limit: $MAX_ENTRY_COUNT).")
                }

                val name = entry.name
                if (!isSafeEntryName(name)) {
                    error("Rejected unsafe archive entry path: $name")
                }

                if (!seenNames.add(name)) {
                    error("Rejected archive containing duplicate entry: $name")
                }

                if (!entry.isDirectory) {
                    if (name.endsWith(".so") && !ALLOWED_NATIVE_LIB_REGEX.matches(name)) {
                        error("Rejected suspicious native library path: $name")
                    }
                    if (name.endsWith(".dex")) {
                        foundDex = true
                    }
                    if (name.endsWith(".so")) {
                        foundNativeLib = true
                    }

                    val declaredSize = entry.size
                    if (declaredSize > MAX_SINGLE_ENTRY_BYTES) {
                        error("Archive entry exceeds single-file size limit: $name")
                    }

                    val actualSize = measureEntryBytesCapped(
                        zip.getInputStream(entry),
                        MAX_SINGLE_ENTRY_BYTES
                    )
                    totalUncompressed += actualSize
                    if (totalUncompressed > MAX_UNCOMPRESSED_BYTES) {
                        error("Archive exceeds maximum uncompressed size limit.")
                    }

                    val compressedSize = entry.compressedSize
                    if (actualSize >= RATIO_CHECK_MIN_BYTES && compressedSize > 0L) {
                        val ratio = actualSize / compressedSize
                        if (ratio > MAX_COMPRESSION_RATIO) {
                            error("Rejected suspiciously compressed archive entry: $name")
                        }
                    }

                    if (name == MANIFEST_NAME) {
                        if (actualSize > 64L * 1024L) {
                            error("Manifest file $MANIFEST_NAME is unexpectedly large.")
                        }
                        rawManifest = zip.getInputStream(entry)
                            .bufferedReader(Charsets.UTF_8)
                            .use { it.readText() }
                    }
                }
            }

            hasDex = foundDex
            hasNativeLibs = foundNativeLib
            manifestText = rawManifest
        }

        if (!hasDex) {
            error("Extension archive does not contain compiled DEX code.")
        }

        val manifest = parseValidatedManifest(
            file = file,
            gungunManifestJson = manifestText,
            hasNativeLibs = hasNativeLibs
        )

        return ExtensionPreview(
            stagingId = stagingId,
            id = manifest.id,
            name = manifest.name,
            version = manifest.version,
            entryClass = manifest.entryClass,
            description = manifest.description,
            developer = manifest.developer,
            apiVersion = manifest.apiVersion,
            sourceLabel = sourceLabel.ifBlank { "Local file" },
            fileSizeBytes = fileSize,
            sha256 = sha256,
            capabilities = manifest.capabilities,
            verificationStatus = ExtensionVerificationStatus.UNSIGNED_UNVERIFIED
        )
    }

    internal fun parseValidatedManifest(
        file: File,
        gungunManifestJson: String?,
        hasNativeLibs: Boolean
    ): ValidatedExtensionManifest {
        if (gungunManifestJson != null) {
            val json = runCatching {
                val parsed = JsonParser.parseString(gungunManifestJson)
                if (!parsed.isJsonObject) error("Root JSON must be an object.")
                parsed.asJsonObject
            }.getOrElse { error("Invalid $MANIFEST_NAME JSON: ${it.message}") }

            fun optString(key: String): String {
                val el = json.get(key) ?: return ""
                return if (el.isJsonPrimitive) el.asString else ""
            }

            val id = optString("id").trim()
            val name = optString("name").trim()
            val version = optString("version").trim().ifBlank { "1.0.0" }
            val entryClass = optString("entryClass").trim()
            val description = optString("description").trim().takeIf { it.isNotEmpty() }
            val developer = optString("developer").trim()
                .ifBlank { optString("author").trim() }
                .takeIf { it.isNotEmpty() }
            val apiVersion = if (json.has("apiVersion")) {
                val v = runCatching { json.get("apiVersion").asInt }.getOrDefault(-1)
                if (v != SUPPORTED_API_VERSION) {
                    error("Unsupported extension apiVersion: $v (supported: $SUPPORTED_API_VERSION).")
                }
                v
            } else {
                SUPPORTED_API_VERSION
            }

            if (!ID_REGEX.matches(id)) {
                error("Manifest id must be 2-41 chars of a-z, 0-9, dot, dash or underscore.")
            }
            if (name.isBlank()) error("Manifest name is required.")
            if (entryClass.isBlank() || !CLASS_REGEX.matches(entryClass)) {
                error("Manifest entryClass must be a valid fully-qualified class name.")
            }

            val caps = buildList {
                add("Runs inside Gungun app process")
                add("Network & app-storage access")
                if (hasNativeLibs) add("Contains native (.so) libraries")
                val declaredCaps = json.get("capabilities")?.takeIf { it.isJsonArray }?.asJsonArray
                if (declaredCaps != null) {
                    for (item in declaredCaps) {
                        if (item.isJsonPrimitive) {
                            val c = item.asString.trim()
                            if (c.isNotEmpty()) add(c)
                        }
                    }
                }
            }.distinct()

            return ValidatedExtensionManifest(
                id = id,
                name = name,
                version = version,
                entryClass = entryClass,
                description = description,
                developer = developer,
                apiVersion = apiVersion,
                capabilities = caps,
                format = "gungun-json"
            )
        }

        val echoMeta = EchoManifestParser.parse(file)
            ?: error("Not a supported extension: missing $MANIFEST_NAME and Echo AndroidManifest metadata.")
        if (!ID_REGEX.matches(echoMeta.id)) {
            error("Echo manifest id is invalid: ${echoMeta.id}")
        }
        if (!CLASS_REGEX.matches(echoMeta.entryClass)) {
            error("Echo manifest entryClass is invalid: ${echoMeta.entryClass}")
        }
        val caps = buildList {
            add("Echo extension compatibility layer")
            add("Runs inside Gungun app process")
            add("Network & app-storage access")
            if (hasNativeLibs) add("Contains native (.so) libraries")
        }
        return ValidatedExtensionManifest(
            id = echoMeta.id,
            name = echoMeta.name,
            version = echoMeta.version,
            entryClass = echoMeta.entryClass,
            description = echoMeta.description,
            developer = null,
            apiVersion = null,
            capabilities = caps,
            format = "echo-eapk"
        )
    }

    private fun measureEntryBytesCapped(input: InputStream, maxBytes: Long): Long {
        var total = 0L
        val buffer = ByteArray(8192)
        input.use { stream ->
            while (true) {
                val read = stream.read(buffer)
                if (read <= 0) break
                total += read
                if (total > maxBytes) {
                    error("Archive entry decompressed beyond allowed limit.")
                }
            }
        }
        return total
    }
}
