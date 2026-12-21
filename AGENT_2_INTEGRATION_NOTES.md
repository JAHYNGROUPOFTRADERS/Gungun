# Agent 2 — Cross-Agent Integration Notes

**From:** Agent 2 (`remediation/agent-2-security`)  
**Scope:** PR-4 (Credentials), PR-6 (`RECEIVE_BOOT_COMPLETED`), PR-7 (Manifest), PR-11 (HTTPS-first Network)

No Agent 1 or Agent 3 owned files were modified.

---

## For Agent 1 (Extensions & Licensing)

1. **Adopt encrypted settings for download-helper extensions (`ExtensionManager.kt` ~line 576)**
   - **Current:** `val sp = context.getSharedPreferences("echo_ext_${entity.id}", Context.MODE_PRIVATE)` wrapped in `EchoExtensionAdapter.SharedPreferencesEchoSettings(sp)`.
   - **Change:** Replace with:
     ```kotlin
     runCatching {
         dc.setSettings(EchoExtensionAdapter.SharedPreferencesEchoSettings.forExtension(context, entity.id))
     }
     ```
   - The legacy constructor remains `@Deprecated` solely so your branch compiles cleanly before integration.

2. **Adopt HTTPS-first network policy in `ExtensionManager.kt`**
   - Line ~82: Replace `private val httpClient = OkHttpClient()` with:
     ```kotlin
     private val httpClient = NetworkSecurityPolicy.createSecureOkHttpClient()
     ```
     This disables automatic SSL/HTTP redirects and runs `SafeRedirectInterceptor` to block HTTPS→HTTP downgrades and strip `Authorization`/`Cookie`/`Proxy-Authorization` headers on cross-origin redirects.
   - Line ~480 (`resolveStream`): Replace `if (url.startsWith("https://") || url.startsWith("http://"))` with:
     ```kotlin
     when (val validation = NetworkSecurityPolicy.validateStreamUrl(url)) {
         is NetworkSecurityPolicy.UrlValidationResult.Allowed ->
             OnlineResult.Success(resolved.copy(url = validation.normalizedUrl))
         is NetworkSecurityPolicy.UrlValidationResult.Rejected ->
             OnlineResult.Error(message = validation.reason, kind = OnlineErrorKind.UNAVAILABLE)
     }
     ```
   - When logging errors involving URLs, use `NetworkSecurityPolicy.sanitizeUrlForLogging(url)`.

3. **Coordinate with `EchoWebViewLoginDialog`**
   - `EchoWebViewLoginDialog` now rejects non-HTTPS login URLs and sets `MIXED_CONTENT_NEVER_ALLOW`. Extensions whose WebView login flows require cleartext HTTP will surface an error instead of loading insecurely.

---

## For Agent 3 (Release Build, R8, Shrinking, Localization)

1. **Keep rules / R8 verification**
   - `AndroidKeystoreAesGcmCipher` uses standard `java.security.KeyStore`, `javax.crypto.*`, and `android.security.keystore.KeyGenParameterSpec` (no reflection or third-party crypto libs).
   - No new Gradle dependencies were added.
2. **Release merged manifest verification**
   - After enabling release build/R8 configuration, run `./gradlew processReleaseMainManifest --no-daemon` and confirm:
     - `androidx.compose.ui.tooling.PreviewActivity` is **absent**.
     - `android.permission.RECEIVE_BOOT_COMPLETED` is **absent**.
     - `androidx.work.impl.diagnostics.DiagnosticsReceiver` is **absent**.
     - `android:networkSecurityConfig="@xml/network_security_config"`, `android:fullBackupContent="@xml/backup_rules"`, and `android:dataExtractionRules="@xml/data_extraction_rules"` are **present**.
     - `android:debuggable` is **absent / false**.
3. **Localization note (optional follow-up)**
   - User-facing rejection messages in `NetworkSecurityPolicy.kt` are currently English strings (`"Stream requires an unsupported insecure HTTP connection. Only HTTPS is allowed."`). You may map them to localized string resources when implementing global localization.
4. **WorkManager dependency review (optional)**
   - `androidx.work:work-runtime-ktx:2.12.0` is currently unused in source code. Agent 2 kept the dependency untouched (Gradle ownership) and removed only the transitive `RECEIVE_BOOT_COMPLETED` permission and `DiagnosticsReceiver` via manifest merger. Agent 3 may consider whether to remove or retain `work-runtime-ktx` during APK optimization.
