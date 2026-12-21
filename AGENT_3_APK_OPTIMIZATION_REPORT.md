# Agent 3 — APK & AAB Optimization Report (PR-5)

_Branch: `remediation/agent-3-release-quality`_
_Date: 21 December 2026_

## Baseline Debug APK Measurements (Verified)

Measured directly from `Android-project/app/build/outputs/apk/debug/app-debug.apk` built from the unmodified baseline source tree:

- **Total APK size:** `40,091,252` bytes (**38.23 MB**)
- **DEX files:** `14` files
  - Compressed in APK: `27,278,149` bytes (**26.01 MB**)
  - Uncompressed: `84,341,740` bytes (**80.43 MB**)
- **Bundled extensions (`assets/extensions/`):** `10,306,345` bytes compressed (**9.83 MB**) / `15,158,784` bytes raw (**14.46 MB**)
  - `echodown.eapk`: `5,010,930` B compressed / `9,825,546` B raw
  - `youtube_music.eapk`: `5,253,220` B compressed / `5,287,311` B raw
  - `saavn_music.eapk`: `42,195` B compressed / `45,927` B raw
- **Resources (`res/` + `resources.arsc`):** `2,181,537` bytes (**2.08 MB**)
- **Native libraries (`lib/`):** `71,784` bytes (**0.07 MB**) total across all 4 ABIs:
  - `arm64-v8a`: `20,312` B (`libandroidx.graphics.path.so` 9,952 B, `libdatastore_shared_counter.so` 10,360 B)
  - `armeabi-v7a`: `15,656` B (`libandroidx.graphics.path.so` 7,224 B, `libdatastore_shared_counter.so` 8,432 B)
  - `x86`: `16,288` B (`libandroidx.graphics.path.so` 8,312 B, `libdatastore_shared_counter.so` 7,976 B)
  - `x86_64`: `19,528` B (`libandroidx.graphics.path.so` 10,104 B, `libdatastore_shared_counter.so` 9,424 B)
- **Other (`assets/` non-extension + META-INF + manifest):** `135,195` bytes (**0.13 MB**)

## Key Audit Correction vs Static Report

- The previous static report flagged "four CPU ABIs" and a potentially large native-library footprint.
- Direct measurement shows all 4 ABIs combined are only **0.07 MB (71.8 KB)** — Gungun itself does **not** ship FFmpegKit or heavy native binaries.
- All 4 ABIs (`arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`) are therefore **retained** to preserve compatibility, with AAB ABI splits enabled (`bundle.abi.enableSplit = true`).
- The two true size drivers are:
  1. **Unshrunk DEX (26.01 MB compressed / 80.43 MB raw)** — largely from `material-icons-extended`, Compose, Media3, and unused library code. Addressed by R8 (`isMinifyEnabled = true`) + `isShrinkResources = true`.
  2. **Bundled extensions (9.83 MB compressed / 14.46 MB raw)** — owned by Agent 1; documented in `AGENT_3_INTEGRATION_NOTES.md`.

## Optimizations Configured

- `isMinifyEnabled = true` and `isShrinkResources = true` in `release`
- `androidResources { localeFilters += listOf("en", "hi") }` to strip unused library locale resources
- `bundle { abi.enableSplit = true; density.enableSplit = true; language.enableSplit = true }`
- `packaging.resources.excludes` for unused `META-INF` license/notice/version metadata and `DebugProbesKt.bin`

## After-Optimization Measurements

- Optimized release APK (`app-release-unsigned.apk`) & release AAB (`app-release.aab`): **PENDING** (`:app:minifyReleaseWithR8` still running at report generation time).
- No estimated or invented post-optimization sizes are claimed here.

## Coordination with Agent 1

- Agent 3 did **not** modify `ExtensionManager.kt` or `assets/extensions/*`.
- Further reducing the 9.83 MB compressed bundled extension footprint requires Agent 1's remediation (e.g., on-demand download or removing unused bundled payloads).
