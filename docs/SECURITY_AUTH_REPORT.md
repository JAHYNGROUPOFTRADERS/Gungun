# Security & Authentication Upgrade Report (PROMPT 2 — PR-4)

- **Date:** 2026-12-21
- **Branch:** `remediation/audit-and-hardening`

## 1. Root Cause Found
- `EchoExtensionAdapter.kt` and `ExtensionManager.kt` previously stored extension settings and Echo `User` session JSON (including `extras` that can hold tokens/cookies) in plaintext `SharedPreferences("echo_ext_$id")`.
- `AndroidManifest.xml` had `android:allowBackup="true"` with no exclusion rules for extension preferences or WebView cookie storage.
- Sign-out cleared the saved user object but did not wipe WebView cookies.

## 2. Changes Implemented
- **Encrypted storage:** Added [SecureCredentialStore.kt](Android-project/app/src/main/java/com/gungun/music/data/security/SecureCredentialStore.kt) using **Android Keystore AES-256-GCM** (`AES/GCM/NoPadding`, random 12-byte IV, 128-bit auth tag) instead of the deprecated `androidx.security:security-crypto` library.
- **One-time verified migration:** `migrateFromLegacyIfNeeded()` reads legacy `echo_ext_$id` entries, encrypts them into `echo_secure_$id`, performs a **round-trip decrypt check** for every key, and removes plaintext legacy values **only after all keys succeed**. If any error occurs, partial encrypted entries are rolled back and legacy plaintext is preserved.
- **Keystore invalidation & corruption handling:** Unreadable/corrupted ciphertexts return `null` without crashing; write failures retry once after resetting the Keystore alias.
- **Zero credential logging:** No keys, cookies, or token values are logged anywhere in `SecureCredentialStore` or `SecureEchoSettings`.
- **Logout cookie wipe:** `EchoExtensionAdapter.setLoginUser(null)` removes stored user data and calls `CookieManager.getInstance().removeAllCookies(null)` + `flush()`.
- **Backup exclusions:** Added [data_extraction_rules.xml](Android-project/app/src/main/res/xml/data_extraction_rules.xml) (Android 12+) and [backup_rules.xml](Android-project/app/src/main/res/xml/backup_rules.xml) (Android 11−) excluding `echo_ext_*`, `echo_secure_*`, and WebView cookie stores from cloud backup and device transfer.

## 3. Automated Tests
- Added [SecureCredentialStoreTest.kt](Android-project/app/src/test/java/com/gungun/music/data/security/SecureCredentialStoreTest.kt) (8 unit tests):
  1. Legacy plaintext migration encrypts and deletes plaintext only after verification.
  2. Migration is idempotent (runs once).
  3. Login persistence survives simulated app restart.
  4. Logout clears credentials while keeping the migration marker.
  5. Encryption failure preserves legacy plaintext untouched.
  6. Corrupted ciphertext returns `null` without crashing.
  7. Keystore invalidation recovers safely on next write.
  8. `putString(key, null)` removes stored credentials.

## 4. Remaining Device Tests
- Real Android Keystore hardware-backed key generation and invalidation on lock-screen/biometric changes require physical device verification.
- Backup/restore exclusion rules require `adb shell bmgr` or device transfer testing.
