# Agent 2 — HTTPS-First Network Security Report (PR-11)

**Branch:** `remediation/agent-2-security`

---

## 1. Network Stack Audit Findings

| Location | Stack | Finding | Classification | Status |
|---|---|---|---|---|
| `res/xml/network_security_config.xml` | Android Platform | Missing; no explicit cleartext restriction | **CONFIRMED** | **Fixed**: Created with global `cleartextTrafficPermitted="false"` and system-only trust anchors. |
| `AndroidManifest.xml` | Android Platform | Missing `android:networkSecurityConfig` attribute | **CONFIRMED** | **Fixed**: Wired `@xml/network_security_config`. |
| `GungunPlaybackService.kt:34` | Media3 / ExoPlayer (`DefaultHttpDataSource`) | `.setAllowCrossProtocolRedirects(true)` permitted HTTPS→HTTP downgrade redirects | **CONFIRMED** | **Fixed**: Changed to `.setAllowCrossProtocolRedirects(false)`. |
| `EchoExtensionAdapter.kt:204` | Echo Extension Stream Resolution | Accepted both `https://` and `http://` URLs with no scheme or embedded-credential validation | **CONFIRMED** | **Fixed**: Validated via `NetworkSecurityPolicy.validateStreamUrl(...)` with descriptive rejection error. |
| `EchoWebViewLoginDialog.kt` | Android WebView | Did not set `MIXED_CONTENT_NEVER_ALLOW`, `allowFileAccess = false`, `allowContentAccess = false`, or validate initial/redirect URLs | **CONFIRMED** | **Fixed**: Hardened `WebSettings`, validated initial URL and `shouldOverrideUrlLoading` with `NetworkSecurityPolicy.validateAuthUrl(...)`, cleared intercepted headers and destroyed WebView in `DisposableEffect`. |
| `ExtensionManager.kt:82,480` | OkHttp / Download fallback | Uses default `OkHttpClient()` (follows redirects by default) and checks `startsWith("http://")` | **CONFIRMED** (Agent 1 owned) | **Not modified** per ownership boundary. Integration instructions provided in `AGENT_2_INTEGRATION_NOTES.md`. |
| Third-party `.eapk` extensions | Extension-internal clients | Extensions run inside Gungun's process and may construct their own HTTP clients | **PARTIALLY CONFIRMED** | Platform `network_security_config.xml` blocks cleartext globally for `HttpURLConnection`/WebView/OkHttp respecting Android NSC, but custom socket code cannot be prevented without sandboxing (**REQUIRES RUNTIME TESTING**). |

---

## 2. Network Security Policy (`NetworkSecurityPolicy.kt`)

Created reusable utility `com.gungun.music.security.NetworkSecurityPolicy`:

- **HTTPS-first by default:** Rejects `http://` stream, download, and auth URLs with clear user-facing errors explaining that cleartext HTTP is unsupported.
- **No wildcard exceptions:** `network_security_config.xml` contains zero domain-specific cleartext exceptions.
- **Redirect downgrade protection:** `validateRedirect(fromUrl, toUrl)` rejects `https://` → `http://` transitions, malformed destinations, and embedded credentials.
- **Cross-origin credential protection:** `isCrossOrigin(fromUrl, toUrl)` + `SafeRedirectInterceptor` strip `Authorization`, `Cookie`, and `Proxy-Authorization` headers whenever a redirect crosses scheme, host, or effective port.
- **Local media preservation:** `content://`, `file://`, and `android.resource://` URIs remain permitted by `validateStreamUrl` so local offline playback is unaffected. `validateAuthUrl` rejects all non-HTTPS schemes including `file://` and `javascript:`.
- **Log sanitization:** `sanitizeUrlForLogging(rawUrl)` strips userinfo, query parameters, and fragments before logging.

---

## 3. Domain-Specific Exceptions

None. Zero cleartext domain exceptions were added.

---

## 4. Remaining Compatibility & Runtime Risks

- Older third-party Echo extensions returning `http://` stream URLs will now be rejected with: *"Stream requires an unsupported insecure HTTP connection. Only HTTPS is allowed."*
- `GungunPlaybackService` now blocks cross-protocol redirects; legitimate HTTPS→HTTPS CDN redirects continue to work.
- **REQUIRES RUNTIME TESTING:** Verify HTTPS playback, playlist loading, artwork loading (Coil 3), and WebView sign-in with real HTTPS extensions on device/emulator.
- **Pending Agent 1 integration:** `ExtensionManager.kt` should adopt `NetworkSecurityPolicy.createSecureOkHttpClient()` and `NetworkSecurityPolicy.validateStreamUrl()`.
