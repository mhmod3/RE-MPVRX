# RE-MPVRX: removal log

Every removal is a full deletion (code, resources, manifest entries, Gradle dependencies). Nothing is hidden behind flags.

## Phase 1 — identity (PR #1)
- `applicationId` → `app.gyrolet.mpvrx.re`; Play flavor → `com.gyrolet.mpvrx.re`.
- App name → `RE-MPVRX` (debug: `RE-MPVRX-Debug`).
- Default launcher icon → `ic_launcher_re` (indigo backdrop).
- In-app update check: `ENABLE_UPDATE_FEATURE=false` in all flavors (flag-off; code removal is still pending).

## Phase 2 — Level 1 (in progress)

### Done
| Item | What was removed |
|---|---|
| Google Cast | `ui/cast/` package (all 9 files), Cast player button and its layout migration, `CastPlaybackController` wiring in `PlayerActivity`, Cast/MediaRouter activities, `MediaTransferReceiver`, `OPTIONS_PROVIDER` meta-data, `play-services-cast-framework` dependency and version catalog entries, `cast_expanded_controls` menu, the Cast open-source credit, Cast icon, and Cast strings. |
| All languages except English | `values-ar`, `values-de`, `values-es`, `values-fr`, `values-hi`, `values-ja`, `values-pt-rBR`, `values-ru`, `values-uk`, `values-zh-rCN`. |
| In-app language picker | `AppLanguage` enum and its list item in Advanced settings, its search entries and anchors (indices of later Advanced items shifted by one), `pref_app_language_*` strings (except the restart button label, still used by settings import). |
| Video Compressor | `ui/browser/dialogs/VideoCompressor*` and `CompressorPresetModels` (3 files), its overlay in the file browser, media library, video list and media info screens, the bottom-bar compressor button (`onDownscaleClick`/`showDownscale`), the media-info compressor button, the "compressor" folder emblem, and `compressor_*` / `ui_compressor` / `ui_movies_compressor` strings. Kept `compressor_volume` (used by the audio output sheet) and `media3-transformer` (used by clip export). |
| Statistics translation pipeline | `ui/player/StatisticsTranslations.kt`, `PlaybackSession.updateStatisticsLanguage`, its calls in `App` and `MPVView`, and `values/stats.xml`'s `stats_lua_labels` array with its 250 `stats_lua_*` label strings. The Lua overlay falls back to English when no labels are supplied (`labels[text] or text`). |

### Pending (Level 1)
- Ambient Mode (GLOW, FRAME_EXTEND, shader cache)
- Sora Code Editor (keep Config Editor)
- Custom User Buttons (Lua/JS runtime, Lua modules)
- AI Integration (providers, subtitle translation, renaming)
- Speech-to-Subtitle (cloud and Whisper)
- Syncplay
- Audiobook Library
- Jellyfin client
- Navidrome / Subsonic client
- Themes beyond Default, Dynamic, AMOLED Pure Black, Catppuccin

### Decisions recorded (not yet implemented)
- **TinyASR / Speech-to-Subtitle:** remove completely, including on-device generated lyrics (`Tiny.kt`, `TinyCaptions.kt`, `Realtime*`, `OfflineTinyASRCard`, and their use in `PlayerViewModel` and lyric UI). It is entangled with `PlayerViewModel` offline/translation functions, so it needs its own change.
- **Sora:** keep the library because Config Editor uses `MpvScriptEditor` (a Sora wrapper). Remove the script-editing screens (`CustomButtonScreen`, `LuaScriptEditorScreen`) and the Lua Scripts management screen.
- **Lua Scripts (decided: remove all):** touchpoints to clean up together: `LuaScriptsScreen`, `LuaScriptEditorScreen`, `CustomButtonScreen`, `ui/lua/LuaScriptsUi.kt`, the player panel `LuaScriptsPanel` and `Panels.LuaScripts` (`PlayerPanels`, `PlayerSheets`, `PlayerEnums`), `MoreSheet` Scripts entry, `PlayerActivity` script sync and `handleLuaInvocation` (around the `syncScripts`/`user-data/mpvrx` code), `MPVView` script gate, `AdvancedPreferences.enableLuaScripts` / `selectedLuaScripts`, `ScreenNavigation` routes, `TvSettingsPolicy`, and their search entries and anchors. Changes the mpv startup path, so it needs a dedicated PR.
  - Keep `MpvScriptAssets.installStatisticsScript` and `stats.lua`: the statistics overlay loads it, and it is not a user script.
  - `ScriptCurlBridge` and `handleLuaInvocation` (`user-data/mpvrx` dispatcher) exist only for user scripts; remove them with Lua.
  - Custom buttons in `PlayerViewModel` span about 2820–3900 (state, `setupCustomButtons`, `reloadCustomButtonsScript`) and `PlayerPreferences.customButtons`; remove them together with `CustomButtonScreen`.

### Known leftovers (to clean up with their owning feature)
- `assets/mpv/stats.lua` still observes `user-data/mpvrx/statistics-language`. It is inert without the property and will be removed with the statistics overlay refactor.
- `CHANGE_WIFI_MULTICAST_STATE` is kept because `LocalServerDiscovery` uses it.

## Anime4K removed
- Deleted: `domain/anime4k/` (manager and shader catalog), `ui/player/anime4k/` (playback helpers and UI state), and `assets/shaders/anime4k/` (all 25 GLSL files).
- Decoder settings: removed the Anime4K switch, the "shader options" group (4K toggle, quality, darken, thin, deblur), the GPU Next incompatibility warning, and the Anime4K branch of the Vulkan toggle. Removed the `DecoderPreferences` Anime4K keys. Stored values stay in the preference file but are no longer read.
- Player: removed the Anime4K presets section from the More sheet, both the narrow and the wide layouts. Removed `PlayerViewModel.selectAnime4KMode` and the `anime4KUiState` flow, the `MPVView` shader application, and the live renderer-switch triggers.
- Smart Render Backend is kept. `selectRenderBackend` no longer takes an Anime4K input, so the Anime4K-only fallback (gpu-next without Vulkan falls back to gpu/opengl) is gone. The normal gpu-next/opengl and gpu/opengl paths are unchanged.
- `DecoderAvailability.fallbackRenderer` takes only the gpu-next flag.
- Removed `ThermalMonitor.shouldThrottleAnime4K` (it has no other caller). Thermal budgets are removed separately in Level 2.
- mpv.conf override: removed the Anime4K feature set (`MpvConfigControlledFeatures.ANIME4K`). The HDR and shader override text no longer names Anime4K.
- Removed 29 `anime4k_*` / `pref_anime4k_*` / `oss_anime4k_description` strings (none had remaining references), the Anime4K entry in the About open-source list, and the settings-search entries and anchors.
- `protectedNames` in the shader sync is now `emptySet()`, because the built-in Anime4K shader names it protected no longer exist.
- Tests: `DecoderAvailabilityTest` now checks the single-argument fallback. `PlaybackStatePersistenceTest` uses `custom-a.glsl` as its sample name instead of `anime4k.glsl`.
- Kept: `PostProcessingShaderBuilder` says its Eden Denoise port is Anime4K-derived. That is attribution for the algorithm and stays.

## CI workflow trimmed
- `.github/workflows/build.yml` now has one job that builds `assembleStandardRelease -PtargetAbi=arm64-v8a` and uploads the arm64-v8a APK. The FongMi, No Vulkan, Play Store APK, and Play Store bundle matrix entries, the universal/x86/x86_64/armeabi-v7a outputs, the flavor-output checks, and the APK signing step are gone.
- The `prepare` job (upstream-only CI version allocation and rollback dispatch) and the `deliver-update` job (publishing to the upstream `mpvRx-updates` repository) are removed.
- `.github/workflows/release.yml` (multi-flavor tag release publishing) and `scripts/deliver-ci-update.sh` (upstream update-repo delivery) are deleted.
- The Rust step installs only `aarch64-linux-android`. It stays until TinyASR is removed.
- Behaviour after this change: the APK is unsigned, because this fork has no signing secrets.
- Build fix: removing the Video Compressor call site in `MediaInfoActivity.kt` also dropped the closing brace of the screen function. That broke `shareMediaInfo` and the `MediaInfoDetails` / `mediaInfoDisplayName` references. The brace is restored.
- The build step now tees its output to `build.log`. On failure, Kotlin errors are published as file-level annotations (`::error file=...`), and the Gradle failure summary is published as a `Gradle failure` annotation. The log is also uploaded as an artifact.
- Remaining upstream reference: `UpdateManager.kt` still holds `Riteshp2001/mpvRx-updates` URLs. The update feature is already disabled, and those constants go with its deletion.

## Settings migration
Android does not let one app read another app's private data, so settings cannot be copied directly from mpvRx. An export/import flow is planned as a separate change.

## Verification status
The sandbox has no JDK/Android SDK, and Gradle/Maven hosts are not reachable, so these changes have not been compiled locally. CI is the first build check. Static checks run locally: no dangling `R.string` references (except `android.R.string`), no unused imports in edited Kotlin files, and no remaining references to the removed classes.
