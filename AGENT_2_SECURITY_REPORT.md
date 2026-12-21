# Agent 2 — Authentication & Credential Security Report (PR-4)

**Branch:** `remediation/agent-2-security`  
**Package:** `com.gungun.music`  
**Baseline:** `0eb1f85` (`Initial commit: Gungun Android music player`)

---

## 1. Credential Storage Audit Findings

| File / Class | Storage Mechanism | Data Stored | Previous State | Current State | Classification |
|---|---|---|---|---|---|
| `EchoExtensionAdapter.kt` (`SharedPreferencesEchoSettings`) | `SharedPreferences` (`echo_ext_<id>.xml`) | Echo extension settings, cookies, tokens, session headers | **Plaintext** | **Encrypted** via `SecureCredentialStore` (`gungun_secure_ext_<id>.xml`) | **CONFIRMED** |
| `EchoExtensionAdapter.kt` (`saveUser` / `restoreSavedUser`) | `SharedPreferences` (`echo_ext_<id>.xml`, key `__gungun_saved_user__`) | `User` JSON (`id`, `name`, `subtitle`, `extras` containing cookies/tokens) | **Plaintext** | **Encrypted** via `SecureCredentialStore` | **CONFIRMED** |
| `EchoWebViewLoginDialog.kt` | Android `WebView` + `CookieManager` | Cookies (`youtube.com` / `music.youtube.com` / direct) and intercepted auth headers | Unhardened `WebSettings`; no URL validation; headers retained until GC | Hardened `WebSettings` (`MIXED_CONTENT_NEVER_ALLOW`, no file/content access), HTTPS-only URL validation, `intercepted.clear()` & `WebView.destroy()` on dispose; no cookie/header logging | **CONFIRMED** |
| `ExtensionManager.kt` line ~576 (`DownloadClient`) | `SharedPreferences` (`echo_ext_<id>.xml`) | Download helper extension settings | **Plaintext** (Agent 1 owned) | Legacy constructor kept `@Deprecated` for compatibility; integration note provided for Agent 1 | **CONFIRMED** |
| `GungunPreferences.kt` | DataStore (`gungun_prefs.preferences_pb`) | UI theme, accent, shuffle settings, profile display fields, `active_source_id` | Unencrypted non-sensitive preferences | Unchanged (no tokens, cookies, or auth headers stored here) | **NOT PRESENT IN CURRENT SOURCE** (no credentials) |
| Backup Configuration | `AndroidManifest.xml` (`allowBackup="true"`) | All app data including `shared_prefs/` | No `fullBackupContent` or `dataExtractionRules` | `res/xml/backup_rules.xml` (API 26–30) and `res/xml/data_extraction_rules.xml` (API 31+) exclude `sharedpref` domain (both cloud backup & device transfer) | **CONFIRMED** |

---

## 2. Encryption Architecture

- **Library choice:** Direct platform `AndroidKeyStore` + `javax.crypto.Cipher` (`AES/GCM/NoPadding`).
  - `androidx.security:security-crypto` (`EncryptedSharedPreferences`) is **deprecated** and is not declared in this project's Gradle dependencies (Agent 3 owns Gradle).
  - Zero new dependencies added.
- **Implementation files:**
  - `com.gungun.music.security.CredentialCipher` (`AndroidKeystoreAesGcmCipher`, `AesGcmPayloadCodec`)
  - `com.gungun.music.security.SecureCredentialStore`
- **Cryptographic properties:**
  - 256-bit AES key generated and stored exclusively inside `AndroidKeyStore` (`gungun_credential_aes256_gcm_v1`).
  - `AES/GCM/NoPadding` with 128-bit authentication tag.
  - `setRandomizedEncryptionRequired(true)` ensures a fresh 12-byte IV per encryption; IVs are never reused.
  - Associated Data (AAD) binds `"v1|ext:<extensionId>|key:<key>"` to prevent ciphertext substitution across extensions or keys.
  - Versioned payload format: `v1:<base64url(iv)>:<base64url(ciphertext+tag)>`.
  - Strict validation rejects malformed Base64, wrong version, invalid IV length, and truncated ciphertext.

---

## 3. Idempotent Legacy Credential Migration

When `SecureCredentialStore.createForExtension(context, extensionId)` runs:
1. Checks `__gungun_crypto_meta__migrated_v1`; if `true`, returns immediately (migration runs once).
2. Reads each key from legacy `echo_ext_<id>` without logging values.
3. Encrypts and persists to `gungun_secure_ext_<sanitizedId>` via synchronous `commit()`.
4. Reads back the persisted ciphertext, decrypts it, and verifies equality with the original encoded value.
5. **Only after verified round-trip**, removes that legacy plaintext key via `commit()`.
6. If any key fails migration, records a non-sensitive diagnostic status (`PARTIAL_RETRY` or `FAILED` + `CryptoFailureReason`) and preserves the legacy plaintext key as a readable fallback so the user is **never silently logged out**.
7. Marks migration `COMPLETED` only when all keys succeed.

---

## 4. Backup Protection Policy

- **Files added:**
  - `Android-project/app/src/main/res/xml/backup_rules.xml` (`android:fullBackupContent` for API 26–30)
  - `Android-project/app/src/main/res/xml/data_extraction_rules.xml` (`android:dataExtractionRules` for API 31+)
- **Policy:** `<exclude domain="sharedpref" path="." />` in Auto Backup, cloud backup, and device-to-device transfer.
- **Why `domain="sharedpref" path="."`:** Android backup XML `path` matches exact filenames rather than prefixes, and extension IDs are dynamic. All non-sensitive user data lives in **Room** (`gungun_music.db`) and **DataStore** (`gungun_prefs.preferences_pb`), so excluding `sharedpref` protects all current and future extension credential files while preserving playlists, favorites, history, and user preferences.

---

## 5. Logout, Restart & Key Invalidation Handling

- **Logout:** `saveUser(null)` calls `SecureCredentialStore.remove(KEY_SAVED_USER)`, deleting both the encrypted entry and any remaining legacy copy.
- **App restart:** Encrypted credentials persist in `gungun_secure_ext_<id>` and are restored via `restoreSavedUser()` during `onAttach` and `ensureInitialized`.
- **Key invalidation / corruption / GCM tag mismatch:** Caught safely and recorded in `lastCryptoErrorReason` (non-sensitive enum). Corrupted ciphertext is **not** silently wiped. When legacy plaintext has already been migrated and removed and an `AndroidKeyStore` key is permanently invalidated (e.g., device lock-screen reset or hardware failure), the encrypted data is cryptographically unrecoverable and reauthentication is required.

---

## 6. Verification & Test Results

Executed: `./gradlew testDebugUnitTest processDebugManifest --no-daemon` — **BUILD SUCCESSFUL** (26 actionable tasks).

| Test Suite | Tests | Passed | Failed | Skipped | Scope |
|---|---|---|---|---|---|
| `SmartShuffleEngineTest` | 8 | 8 | 0 | 0 | Existing baseline regression check |
| `AesGcmPayloadCodecTest` | 4 | 4 | 0 | 0 | Versioned format, malformed payload, unsupported version, IV/ciphertext length |
| `SecureCredentialStoreTest` | 6 | 6 | 0 | 0 | Migration, idempotency, failure preservation, logout, AAD isolation, corruption & key invalidation (JVM AES-256-GCM + in-memory `SharedPreferences` fake) |
| `NetworkSecurityPolicyTest` | 10 | 10 | 0 | 0 | HTTPS-first validation, downgrade rejection, embedded credentials, local URIs, sanitization, XML config & manifest checks |
| **Total** | **28** | **28** | **0** | **0** | **All passing** |

> **Important:** `SecureCredentialStoreTest` verifies logic with a real JVM `AES/GCM/NoPadding` cipher and fake `SharedPreferences`. It does **not** prove real Android hardware-backed `AndroidKeyStore` / TEE / StrongBox behavior.

---

## 7. Remaining Risks & Required Runtime Tests

1. **REQUIRES RUNTIME TESTING:** Install on a physical Android device/emulator to verify:
   - Real `AndroidKeyStore` key generation, encryption, decryption, and survival across app restarts and device reboots.
   - Real migration of a pre-existing plaintext `echo_ext_<id>.xml` file from an older build.
   - Real WebView login, session restoration, and logout on an HTTPS Echo extension.
   - Android Auto Backup / device transfer exclusion via `adb shell bmgr`.
2. **Pending Agent 1 integration:** `ExtensionManager.kt:576–577` still uses the deprecated plaintext `SharedPreferencesEchoSettings(sp)` constructor for download-helper extensions (see `AGENT_2_INTEGRATION_NOTES.md`).
3. **No instrumented tests executed:** No emulator/device was attached during this run.
