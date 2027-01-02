# AGENTS.md — RE-MPVRX Project

This file is for any agent or developer entering the **RE-MPVRX** repository. Read it before making any code changes. It explains the project idea, the full repository structure, what changed across the merged PRs, and what to avoid.

The primary language of this document is **English**. Technical terms retain their English names.

---

## 1) Project Idea

**RE-MPVRX** is a reduction-focused fork of **mpvRx** upstream (`Riteshp2001/mpvRx`). The goal is an Android video and music player built on the **libmpv** library (via the artefact `app.gyrolet.mpvlib:mpvlib`), with no ads, no trackers, and a calm surface.

### Core identity points
- **Project name:** `RE-MPVRX` (debug: `RE-MPVRX-Debug`)
- **Standard application ID:** `app.gyrolet.mpvrx.re`
- **Google Play flavor application ID:** `com.gyrolet.mpvrx.re` — installs side-by-side with the original mpvRx
- **Gradle root project name:** `RE-MPVRX`
- **Package:** `app.gyrolet.mpvrx`
- **License:** GNU AGPL v3.0-or-later (`LICENSE`)
- **Repository:** `github.com/mhmod3/RE-MPVRX`

### What the app currently offers (after the removal rounds)
- Video and audio playback through the native mpv player with a Jetpack Compose UI (Material 3 Expressive)
- 25+ color themes (default Lavender, Dynamic/Material You, Catppuccin; AMOLED Pure Black as a separate overlay)
- Advanced gesture system (double-tap seek zones, horizontal swipe seek, pinch-to-zoom, playback speed control, subtitle drag)
- Shader-based HDR pipeline (hdr-toys): Astra tone mapping, Flores gamut mapping, five HDR modes, SDR-to-HDR boost, GPU deband
- Thermal and battery management (thermal headroom sampled every 10s during playback, adaptive shader budget, Anime4K quality throttling — note: Anime4K itself was removed, only its monitoring framework remains)
- Dual subtitle system, online search via Wyzie/SubtitleHub/Hybrid, TMDB integration, subtitle font manager, experimental speech-to-subtitle generation (cloud or offline Whisper)
- Player tools: customizable buttons, different portrait/landscape layouts, control lock, Picture-in-Picture, background playback, sleep timer, media notification, 12 video filter presets, A-B loop, frame navigation, chapters and bookmarks restored to the default layout
- Local file browser with two modes (Album grid and Tree hierarchy), folder pinning, folder emblems, recursive file counts, network protocols (SMB, FTP, WebDAV), local IPTV playlist discovery (M3U/M3U8)
- Torrent streaming and downloads (non-Play flavors only): open magnet links or `.torrent` files, play or download individual media files, background downloads to the `Torrents` subfolder
- Instant streaming of direct links (HLS, MP4) and YouTube URLs via **yt-dlp** (native Python bridge, SDK 29+ bypass, independent quality preferences: codec, resolution, FPS, HDR, container, audio bitrate)
- Local music library and internet radio via Jellyfin/Navidrome (supported flavors), lyrics from LRCLIB, four audio visualizers, playlists and favorites, locally imported audiobooks
- Secure folder (PIN + optional biometrics), screenshot templates, dynamic refresh rate, Chromecast (tokenized temporary LAN server for local files)
- AI for subtitle translation/formatting and file renaming (providers: OpenAI, Anthropic, Groq, OpenRouter, Together, OpenCode Zen) — see the removal log below for what remains in the tree

### What was deliberately removed (nothing left behind flags)
See `docs/RE-MPVRX_REMOVALS.md` for the complete removal record per PR. In short: Google Cast, Video Compressor, Anime4K, Ambient Mode (video), TinyASR (on-device speech-to-text), user Lua/JS scripting and custom buttons, Syncplay, the entire AI integration layer (six providers), Audiobook Library, in-app music player UI and all lyrics, 29 of 32 color themes, media servers (Jellyfin/Seerr/Navidrome) and the Music tab, liquid glass, wallpapers, animated backgrounds, second-device remote control, device sync, Hall of Fame, the bundled `website/`, issue templates, `SUPPORT.md`, `vercel.json`, and more.

---

## 2) What Happened — Log and Merged PRs

The local repository is shallow-grafted: only one commit appears in `git log`, the merge of PR #24 (`e0c3485`) from branch `mhmod3/arena/df656741-re-mpvrx`, titled:

> `cleanup: remove dead code, dead resources, and disconnected files left by the removal PRs`

That is, all prior removal history is compressed into this single merge. The details are documented in `docs/RE-MPVRX_REMOVALS.md`, `docs/RE-MPVRX_REVIEW.md`, and `CHANGELOG.md` (section "RE-MPVRX fork").

### Main phases (from `docs/RE-MPVRX_REMOVALS.md`)
1. **PR #1 — Identity:** `applicationId` → `app.gyrolet.mpvrx.re`, app name → RE-MPVRX, default launcher icon → `ic_launcher_re`, in-app update check disabled (`ENABLE_UPDATE_FEATURE=false` in all flavors).
2. **Level 1 (in progress removals):** Google Cast, all languages except English, in-app language picker, Video Compressor, Ambient Mode, TinyASR, statistics translation pipeline, Syncplay, AI integration, 29 of 32 color themes, Audiobook Library, music player UI and lyrics.
3. **PR #21:** Fixed the broken media-load path (a stray `return@launch` in `startMediaLoad` that prevented any media from being loaded).
4. **PR #22:** Deleted Jellyfin/Seerr/Navidrome and the Music tab + `Migration(36, 37)` dropping the `jellyfin_servers` and `navidrome_servers` tables.
5. **PR #23:** Deleted liquid glass, wallpapers, animated backgrounds, remote control, device sync, and Hall of Fame.
6. **PR #24 (current):** Dead-code sweep — walked every merged removal PR and deleted what the sweeps left behind: `SharedServerDialogs.kt` (659 lines, no caller after media-server removal), 17 files plus GLSL assets of the audio-visualizer stack, the audio-visualizer style picker and its player sheet, `ServerUrlUtils.kt`, `ToggleDebouncer.kt`, `AudioFormatArtworkBadge.kt`, `LiquidButton.kt`, the audiobook sort dialog, and ten single dead declarations. Four symbols wrongly called dead in the first pass were restored after CI: `SmbRpcDecodeException` (ASM `ClassRemapper` in `app/build.gradle.kts` maps Android's missing `java.rmi.UnmarshalException` to it), `YtdlpOptionsBuilder`/`RawYtdlpOption` and `hasV2OnlyMagnet` (used from the `sideload` source set), and `entry_torrent_label` (a `sideload` manifest label).

### Current CI state
One job in `.github/workflows/build.yml`:
- `testStandardDebugUnitTest` then `assembleStandardRelease -PtargetAbi=arm64-v8a`
- Signature verification (`apksigner` v2/v3)
- R8 configuration probe + lambda pinning checks
- Uploads the APK and `mapping.txt` as build artifacts

**There is no lint, no ktlint, and no androidTest in CI.** The practical quality gate is only "does it compile and sign?" — and the review proved this is insufficient (PR #23 passed three build-breaking errors that only CI caught).

---

## 3) Full Repository Structure

### 3.1 Root and build configuration
| File | Purpose |
|------|---------|
| `settings.gradle.kts` | Sets root `rootProject.name = "RE-MPVRX"` and includes only the `:app` module. Repositories: Google Maven, Maven Central (Google mirror to avoid rate limits), Gradle Plugin Portal, mpvlib releases from GitHub (`Riteshp2001/mpvlibAndroid`), JitPack for specific groups only. |
| `build.gradle.kts` (root) | Applies shared plugins only (AGP, Kotlin Compose Compiler, KSP, Room, ktlint) to the `:app` module. |
| `app/build.gradle.kts` | Heart of the build: Android config, product flavors, signing, dependencies, ASM instrumentation for SMBRPC, version codes, ABI splits. |
| `gradle/libs.versions.toml` | Version catalog and dependencies (AGP 9.6.0-alpha08, Kotlin 2.5.0, Compose BOM 2026.12.00, Room 2.8.5, Media3 1.12.0-rc01, Koin 4.3.0-Beta1, mpvlib 1.1.11.12, libtorrent4j 2.1.0-39, Sora Editor 0.24.7, etc.). |
| `gradle.properties` | General Gradle properties. |
| `gradlew` / `gradlew.bat` | Gradle wrapper (committed in the repo). |
| `.gitignore` | Excludes normal Android build outputs, with an explicit exception for `app/re-mpvrx-release.p12` (the signing key committed on purpose). |
| `.editorconfig` / `.gitattributes` | Encoding and line endings. |

### 3.2 Product flavors — dimension "distribution"
Defined in `app/build.gradle.kts`:
1. **`standard`** — main release with in-app update support (disabled in the fork), non-scoped storage, mpv supports Vulkan.
2. **`playstore`** — `applicationId = com.gyrolet.mpvrx.re` for Play Store distribution, scoped storage, Play-managed updates.
3. **`noVulkan`** — Vulkan-free native distribution, universal APK.
4. **`fongmi`** — alternative native distribution with MediaCodec/Vulkan support, universal APK, extra FongMi features (in-place surface swap, direct Dolby Vision, etc.).

yt-dlp and torrent streaming are enabled only in `sideloadDistributions = {standard, noVulkan, fongmi}` because Play forbids downloadable executable code (yt-dlp) and torrent streaming.

### 3.3 Source sets
- `app/src/main/` — code and resources shared by all flavors.
- `app/src/sideload/java/` — code specific to non-Play flavors (yt-dlp, torrent, download engine, merger service, torrent selection, etc.). Manually added to `kotlin.directories` in `build.gradle.kts`.
- `app/src/playstore/` — Play Store-specific resources and manifests (translated strings, manifest).
- `app/src/ytdlp/` — yt-dlp assets (`python313.zip`, `setup.py`, `wrapper`, and `libpython.so` per ABI) bundled as assets and native libraries.
- `app/src/test/` — unit tests (JUnit 4.13.2).

### 3.4 Main code packages (under `app/gyrolet/mpvrx`)
| Package | Content |
|---------|---------|
| `data/` | Network clients (SMBJ-RPC, DCERPC, JSCH, Sardine, NanoHTTPd, etc.), network credentials, network proxy |
| `data/network/client/` | Clients including `SmbRpcDecodeException.kt` (restored via ASM ClassRemapper) |
| `database/` | Room database (version 37), converters, DAOs, entities, repositories, migrations |
| `di/` | Dependency injection via Koin (`DomainModule`, etc.) |
| `domain/` | Business logic: archive, browser, download, fonts, framecapture, HDR, media, motion, playbackstate, recentlyplayed, thumbnail, torrent, update |
| `network/` | Upper network layers |
| `preferences/` | App preferences, `SearchablePreference`, `RETIRED_PREFERENCE_KEYS` (175 entries) |
| `presentation/` | UI components, pull-to-refresh, crash |
| `repository/` | Data repositories |
| `ui/` | All Compose screens and components: browser, cards, dialogs, player, controls, media, framecapture, securefolder, imageviewer, TV, editor, playlists, networkstreaming, clipboard, mediainfo |
| `ui/player/` | Largest package (77 files): `PlayerActivity.kt` (~9,916 lines), `PlayerViewModel.kt` (~6,560), `PlaybackSession.kt` (~5,300), `Seekbar.kt` (~2,751), etc. |

### 3.5 Resources and assets
- `app/src/main/res/` — values, themes, colors, mipmap icons, XML layouts, strings (`strings.xml` ≈ 2,475 entries after removal), settings XML, crash report paths, content provider paths, network security config, media widget XML.
- `app/src/main/assets/` — audio/media format logos, AutoEq equalizer targets, folder icons, mpv scripts (`stats.lua`), HDR shaders (`hdr-toys`), TextMate grammars (for `mpv.conf`/`input.conf` editor), Anime4K shaders (folder deleted), Python asset for yt-dlp.
- `app/src/main/cpp/` — native C/C++ code (CMake 3.22.1, NDK r27) including `quickjs` for JavaScript binding, and libmpv build files.
- `app/schemas/` — Room database schemas (from `19.json` to `36.json`; current version 37).
- `fastlane/metadata/` — Play Store metadata (description, screenshots, icon, UPI QR code).
- `.github/workflows/build.yml` — single CI workflow.
- `.github/PULL_REQUEST_TEMPLATE.md` — pull request template.
- `docs/` — `RE-MPVRX_REMOVALS.md` (official removal log), `RE-MPVRX_REVIEW.md` (post-cleanup review).
- `scripts/preview-media-badges.mjs` — manual QA tool for `media_format_logos` assets (invoked manually via Node.js, not dead code).

### 3.6 Signing and releases
- `forkRelease` signing config in `app/build.gradle.kts` uses a repo-committed file: `app/re-mpvrx-release.p12` (PKCS12), explicit password in the file (`re-mpvrx-fork-2026`), alias `re-mpvrx`.
- Purpose: to allow CI APKs to install on devices and update over each other. **Not** a secret-store key for public publishing — anyone can sign a build with this key. If the project is published publicly, move the key to GitHub Secrets (`SIGNING_KEYSTORE`, `SIGNING_KEY_ALIAS`, `SIGNING_STORE_PASSWORD`, `KEY_PASSWORD`) and remove the committed file and explicit password.
- CI verifies the signature (v2/v3) on every build.
- `versionCode` = 310 (stable band tops at 3,099,999), `versionName` = 3.5.1. Play Store flavor derives its version code from git commit count (`stableVersionCode * 10 + commitCount`) and requires full git history (fetch-depth: 0).

### 3.7 Database (Room)
- Schema version: `version = 37`.
- Migrations complete through `Migration(36, 37)` which drops `jellyfin_servers` and `navidrome_servers`.
- `MIGRATION_35_36` drops audiobook tables and rebuilds `playback_bookmarks` without the foreign key to `audiobook_tracks`, preserving all rows.
- Schemas committed in `app/schemas/` (latest `36.json`; the authoritative identity hash is regenerated by KSP at build time).
- Note: changing entities without raising the schema version causes a "Room cannot verify the data integrity" crash on upgrade.

### 3.8 App preferences and retired keys
- 519 preference keys currently in use versus 686 at the fork base.
- `RETIRED_PREFERENCE_KEYS` contains 175 entries (keys from removed areas: AI, Ambient, Anime4K, Lua, custom buttons, Cast, music, lyrics, artwork fetchers, audiobooks, player layout migration banner, audio effects, etc.).
- Purpose: prevent an old backup from re-importing settings for features that no longer exist.
- Migrations: `bookmark_chapter_button_migration_complete` and `frame_navigation_zoom_button_migration_complete` append missing buttons to stored layouts exactly once.

### 3.9 Tests
- 18 test files in `app/src/test/` (JUnit 4.13.2): `NativeTombstoneSummaryTest`, `AudioVolumeLimitTest`, `DecoderAvailabilityTest`, `HdrDriverCompatibilityTest`, `MatroskaDemuxerRoutingTest`, `MediaBadgeSizingTest`, `PlaybackPropertyTest`, `PlaybackStatePersistenceTest`, `ProviderChaptersTest`, `RendererPictureRecoveryPolicyTest`, `SubtitleFitLayoutTest`, `SubtitleGestureHighlightTest`, `VideoBrightnessSessionTest`, `VideoFilterRendererPolicyTest`, `VolumeRockerPolicyTest`, `ClipboardLinkDetectorTest`, `MediaInfoExportTest`.
- There is a local syntax gate (`kotlinc 2.5.0` via `jdk4py`) run on every modified Kotlin file before pushing, but it **does not see** undefined names or resource errors — evidence that PR #23 passed three build-breaking errors that only CI caught.

---

## 4) What to Avoid (Do's and Don'ts)

This list is distilled from real mistakes made during the removal and cleanup rounds (PR #17, #23, #24) and documented in `RE-MPVRX_REMOVALS.md` and `RE-MPVRX_REVIEW.md`.

### 4.1 Do not leave dead code or unreferenced resources
- After removing any feature, delete **everything related to it**: Kotlin/Java code, Manifest entries, Gradle dependencies, ProGuard/CleanUp entries, `values/` resources (`strings.xml`, `colors.xml`, `themes.xml`, `styles.xml`), icons, shaders, assets, UI entry points, settings-search entries (`SearchablePreference`, `SettingsSearchNavigation`, `TvSettingsPolicy`), and keys added to `RETIRED_PREFERENCE_KEYS` if needed.
- The standard used in PR #24: **the symbol name must not appear anywhere in the tree** (Kotlin + Java + XML + Manifest + ProGuard + Gradle), not just "appears unused".
- Do not rely on text-only search; operator names (e.g. `plusAssign`), imports by class name, and dotted styles (`Theme.mpvrx.Splash.*` ↔ `R.style.Theme_mpvrx_Splash_*`) fool plain text search.

### 4.2 Check every source set, not just `main`
- Before deleting any symbol, search **all** of `app/src/*/` (`main`, `sideload`, `playstore`, `ytdlp`, `test`) + every `AndroidManifest.xml` + `app/build.gradle.kts` + `proguard-rules.pro`.
- Real example from PR #24: `YtdlpOptionsBuilder`, `RawYtdlpOption`, and `hasV2OnlyMagnet` were considered dead because they are used only in the `sideload` source set; `SmbRpcDecodeException` was considered dead but is a target of the ASM `ClassRemapper` in `build.gradle.kts`; `entry_torrent_label` was deleted from `values` then restored after CI caught it being used in `app/src/sideload/AndroidManifest.xml` (five times).
- PR #24 result: "deleted symbols still referenced" = 0 across the whole tree after fixing the search.

### 4.3 Do not trust the "does it compile?" gate alone
- Current CI runs no lint, no ktlint, no androidTest. The practical quality gate is compilation and signing only.
- This means logic errors, unreferenced resources, undefined symbols in specific files, and version-compatibility issues can pass until actually built in GitHub Actions.
- **Recommendation:** before pushing any change, run `./gradlew assembleStandardDebug -PtargetAbi=arm64-v8a` if a local Android SDK is available, and verify there are no R8 warnings or uncompiled resources.

### 4.4 Beware of R8 and lambda class merging
- After the removal rounds, code deletion shrank the class graph, and R8's horizontal class merging merged a pair of same-arity Kotlin lambda classes, causing `java.lang.VerifyError` at first Compose composition (app crashed on launch in the minified release build).
- The first three scoped `-keep` attempts on `kotlin.jvm.internal.Lambda`, `kotlin.jvm.functions.Function*`, and `androidx.compose.runtime.internal.**` did not hold under AGP 9.6.0-alpha08.
- The current temporary fix: `-dontoptimize` in the custom ProGuard rules file (`app/proguard-rules.pro`). This disables every optimization pass — including horizontal class merging — while shrinking and obfuscation still run.
- If you want to restore the optimizer later: monitor whether keep pins are honored or AGP stabilizes, and use the CI probe (`-printconfiguration`) to check whether the rules file is actually read.
- Do not remove `-dontoptimize` without testing a release build on a real device.

### 4.5 Room database — do not change entities without raising the schema version
- Any addition/removal/modification of Room entities or DAOs requires raising `version` in `MpvRxDatabase` and writing an appropriate Migration.
- Not raising it causes a crash on upgrade: `Room cannot verify the data integrity`.
- Old migrations that created previously deleted tables remain as-is (they belong to upgrade paths from much older versions), and the latest migration drops the tables for anyone arriving through them.
- Schemas in `app/schemas/` are best-effort; the authoritative identity hash is regenerated by KSP at build time.

### 4.6 Do not commit a secret signing key for public publishing
- Key `app/re-mpvrx-release.p12` is committed with an explicit password in `build.gradle.kts`. This is acceptable only for CI APKs that update over each other.
- If you intend to publish publicly or distribute widely, move the key to GitHub Secrets and remove the committed file and explicit password.

### 4.7 Do not touch `README.md`, `.github/readme` assets, or `fastlane` screenshots without coordination
- `README.md` was intentionally left untouched, although it contains broken links to the deleted `SUPPORT.md` and sections advertising removed features (Cast, Ambient, Anime4K, Syncplay, lyrics, audiobooks, servers, Music tab, etc.).
- Deleting any `.github/readme/icons/*` or `jellyfin.jpg`/`music-player.jpg` screenshots breaks README images.
- Two broken links to `SUPPORT.md` (lines 399 and 515) are documented; alternative documentation is in `CHANGELOG.md` and `docs/RE-MPVRX_REMOVALS.md`.

### 4.8 The six `Theme.mpvrx.Splash.*` styles — do not delete based on text search
- Although they do not appear in a simple text search, `LauncherIconManager` selects them via `R.style.Theme_mpvrx_Splash_*` (dots become underscores in resource identifiers). They are live and used by the player icon screen.
- This is a common false-positive in dead-code sweeps.

### 4.9 Navigation entry points and preference migration keys — do not delete indiscriminately
- `object YtdlpSettingsScreen` and `data class CustomThemeEditorScreen` are kept to protect a saved navigation stack from an older version.
- Retired preference keys (`RETIRED_PREFERENCE_KEYS`) prevent restoring state from an old backup for features that no longer exist.
- Do not delete `MpvPcmCapture`/`AudioCaptureSource` because `PermissionDeniedState` asks `isBuildSupported` before requesting the microphone.
- Do not casually remove `MpvSurfaceHost.videoBackdrop` and its `com.kyant.backdrop` dependency; separating them means re-extending renderer selection in the display file, one of the riskiest playback files.

### 4.10 Do not use feature flags as a substitute for deletion
- The in-app update feature (`domain/update/` with `UpdateManager`, `UpdateInstaller`, `UpdateNotifications`, `UpdateWork`) remains in the tree with `ENABLE_UPDATE_FEATURE=false` in every flavor, but `UpdateManager` still holds upstream `Riteshp2001/mpvRx-updates` URLs. Flag-off builds are safe; the code goes with its deletion later.
- If you delete a feature, delete its code completely; do not leave a flag behind.

### 4.11 Manifest and native files — modify with care
- `AndroidManifest.xml` contains sensitive permissions (`MANAGE_EXTERNAL_STORAGE`, `FOREGROUND_SERVICE_*`, `SYSTEM_ALERT_WINDOW`, `UPDATE_PACKAGES_WITHOUT_USER_ACTION`, `RECORD_AUDIO`, etc.) and `uses-feature` entries deliberately marked `required="false"` to avoid making them install requirements on Play Store.
- Changes to `applicationId` must be consistent across flavors (`app.gyrolet.mpvrx.re` standard, `com.gyrolet.mpvrx.re` Play Store).
- Do not delete multicast permission (`CHANGE_WIFI_MULTICAST_STATE`) because `LocalServerDiscovery` and remote Jellyfin discovery paths still take a multicast lock.

### 4.12 Giant files — watch out for brace errors
- Files like `PlayerActivity.kt` (~9,916 lines), `PlayerViewModel.kt` (~6,560), `PlaybackSession.kt` (~5,300), `MediaPlaybackService.kt` (~3,288), `Seekbar.kt` (~2,751) contain past surgeries that caused brace errors (PR #3, #17, #23): extra or missing braces closing functions early or moving entire blocks to a different nesting level, causing `Unexpected tokens`, `@Composable invocations can only happen from the context of a @Composable function`, and `'when' expression must be exhaustive` errors.
- Before pushing any change to these files, verify brace balance (`{}` at column zero in uniformly formatted files), run the syntax gate, and if possible build.

### 4.13 Do not remove a feature and leave its dependent logic behind
- When removing a feature (e.g. audiobooks), replace its conditions with literal `false`/`true` values instead of deleting the surrounding logic, because deleting a block while leaving a `return` can cause paths to return before `PlaybackSession.load()` is ever issued (happened in PR #21: player opens with visible duration, frozen position, no audio, no video, no subtitles, and no statistics overlay).
- Similarly, `replaceQueue` forced `setShuffleEnabled(false)` and `RepeatMode.OFF` on all media, and `setRepeatMode(mode)` ignored its argument and stored `RepeatMode.OFF`, so repeat and shuffle could no longer be changed.

---

## 5) Common Build Commands

```bash
# Build a debug standard flavor (requires a local Android SDK)
./gradlew assembleStandardDebug -PtargetAbi=arm64-v8a

# Build arm64-v8a release (as in CI)
./gradlew assembleStandardRelease -PtargetAbi=arm64-v8a

# Run tests
./gradlew testStandardDebugUnitTest

# Clean
./gradlew clean
```

**Build requirements:** JDK 17, Android SDK Platform 37.2 with current command-line and build tools, Git.

---

## 6) In-repository References

- `README.md` — feature overview (not updated for some removed features; see section 4.7).
- `CHANGELOG.md` — changelog including the RE-MPVRX fork section.
- `docs/RE-MPVRX_REMOVALS.md` — official log of every removal (the most important source for this AGENTS.md).
- `docs/RE-MPVRX_REVIEW.md` — post-cleanup review (project state, PR assessments, known leftovers, pre-release checklist).
- `CITATION.md` / `CITATION.cff` — citation and attribution information.
- `CODE_OF_CONDUCT.md` — code of conduct.
- `LICENSE` — AGPL-3.0-or-later.
- `app/proguard-rules.pro` — shrink/obfuscation rules (contains the temporary `-dontoptimize`).

---

## 7) Rust Bridge (Phase 0 — `rust/` workspace)

The `hybrid-rust` branch converts a small, pure-logic slice of the app to Rust. The full plan is `plan.md`; the executed-phase evidence is `rust/BUILDLOG.md`.

### Layout
| Path | Purpose |
|------|---------|
| `rust/Cargo.toml` | Workspace root (`members = ["crates/*"]`); AGPL-3.0-or-later. |
| `rust/uniffi.toml` | UniFFI global config (crate roots + Kotlin `package_name = app.gyrolet.mpvrx.rust`). |
| `rust/crates/re-m3u/` | Phase 1 — pure M3U/M3U8 parsing (no Android APIs). |
| `rust/crates/re-ffi/` | The **only** UniFFI facade: every crate contributes to one `librust_re.so`. |
| `rust/BUILDLOG.md` | Dated record of every gate run (commands, sizes, results). |
| `app/src/main/java/app/gyrolet/mpvrx/rust/` | Committed UniFFI-generated Kotlin bindings (`rust_re.kt`). |
| `app/build/rustJniLibs/<abi>/librust_re.so` | cargo-ndk output — **never committed**. |

### Build commands
```bash
# Host checks (before any Gradle build)
cd rust && cargo test --workspace && cargo fmt --check && cargo clippy --all-targets -- -D warnings

# Regenerate the Kotlin bindings after an exported API change (host build, then bindgen)
cd rust && cargo build -p re-ffi --lib
cargo run -p re-ffi --bin uniffi-bindgen -- generate --library target/debug/librust_re.so \
  --language kotlin --config uniffi.toml --no-format --out-dir ../app/src/main/java

# Android build — buildRust (cargo-ndk, four ABIs) is wired into preBuild
./gradlew assembleStandardDebug -PtargetAbi=arm64-v8a
./gradlew assembleStandardRelease -PtargetAbi=arm64-v8a
```
`buildRust` runs `cargo ndk` for all four shipped ABIs (`arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`); `verifyRustAbis` fails the build if any ABI is missing. `buildRustHost` builds the host library for the JVM unit tests (`RustBridgeTest`). Prerequisites: Rust toolchain + the four Android Rust targets + `cargo-ndk`, and `ANDROID_NDK_HOME` (or `ANDROID_HOME` with NDK `27.3.13750724`).

### Rules
- **Never touch** the red-zone files (`plan.md` §1): Compose UI, `PlayerActivity.kt`, `PlayerViewModel.kt`, `Seekbar.kt`, `PlaybackSession.kt`, `MediaPlaybackService.kt`, `MpvSurfaceHost`/`MPVView`, Room/preferences/SAF.
- **Two implementations side by side:** every converted module stays behind a Kotlin interface with both the Kotlin and Rust implementations in the tree. Deleting the Kotlin one is deferred until the fork has two tagged stable releases (it currently has zero).
- **FFI boundary:** UniFFI only (no hand-written JNI); ≤ 40 exported functions total; streams cross in ≥ 64 KB chunks; `NetworkClient` adapters keep JVM types (`InputStream`/`Uri`) on the Kotlin side.
- **Single library, four ABIs:** `librust_re.so` carries every crate's symbols; a device without the Rust library falls back to the Kotlin implementation.
- **R8:** `app/proguard-rules.pro` keeps `app.gyrolet.mpvrx.rust.**` and JNA's reflection targets; verify minified release builds after any FFI change.
- **No PRs:** all work lands as commits on the `hybrid-rust` branch. Checks run on GitHub Actions on that branch.

---

*This file was created based on a full review of repository files, Git history, merged PRs (#1 to #24), and removal documentation in `docs/`, dated 2027-01-02.*