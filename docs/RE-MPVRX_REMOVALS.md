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
| Ambient Mode (video) | Glow, YouTube, Cinema, Echo, Mirror, and Ambilight styles. Details in the "Ambient Mode removed" section. |
| TinyASR (on-device speech-to-text) | `repository/ai/Tiny.kt`, `TinyCaptions.kt`, `TimedText.java`, `Realtime*` (3 files), `ui/preferences/OfflineTinyASRCard.kt`, `ui/player/OfflineAction.kt`, `ui/player/OfflineTracks.kt`, `cpp/asr.cpp`, `assets/tinyasr-models.json`, `assets/TinyASR-LICENSE.txt`, `TinyCaptionTest`, the `mpvrx_asr` CMake/cargo block, and the Rust CI step. Also removed: generated offline lyrics (`Lyrics.generatedOffline`), the Captions action in the subtitle sheet, the live-caption status line, `AiService.translateRealtimeCues`, and the `tiny_*` and `realtime_subtitles_*` strings. Details in the "TinyASR removed" section. |
| Statistics translation pipeline | `ui/player/StatisticsTranslations.kt`, `PlaybackSession.updateStatisticsLanguage`, its calls in `App` and `MPVView`, and `values/stats.xml`'s `stats_lua_labels` array with its 250 `stats_lua_*` label strings. The Lua overlay falls back to English when no labels are supplied (`labels[text] or text`). |
| Syncplay | The whole synchronized-room client. Details in the "Syncplay removed" section. |
| AI integration | `repository/ai/` (AiService, AiClient, model/pricing/capability tables, the OpenAI, Anthropic, Groq, OpenRouter, Together and OpenCode clients, response parser, output sanitiser), `preferences/AiPreferences.kt`, `ui/preferences/AiIntegrationScreen.kt`, `ModelSearchDialog.kt`, `BulkAiRenameDialog.kt`, the AI branch of the rename dialog, the AI rename entry in the video list's multi-select menu, the AI title-formatting button in the online subtitle search, AI subtitle translation (`PlayerViewModel.translateSubtitle` / `cancelTranslation` / `saveTranslatedSubtitle`, the translate actions and language picker in the subtitles sheet, the translation banners in both control layouts), the AI settings section and its search entries/anchors, and 30 `ai_*` / translation strings. Online subtitle search, wyzie's own AI/human filter and music lyric translation are untouched. |
| Extra colour themes | 29 of the 32 `AppTheme` entries, with their `theme_*` string resources. Kept: Lavender (the default), Dynamic (Material You), Catppuccin. AMOLED Pure Black stays as the separate `amoled_mode` switch. A stored theme that no longer exists falls back to the default through `getEnum`'s `IllegalArgumentException` catch, so nothing breaks on upgrade. |
| Audiobook Library (Audiobookshelf) | The Audiobookshelf client/sync, the local audiobook library (import, track/chapter model, resume-rewind, sleep timer, covers), the library screen, the media-servers settings section, and the audiobook Room entities/DAOs with a database migration. Details in the "Audiobook Library removed" section. |

### Pending (Level 1)
- Jellyfin client
- Navidrome / Subsonic client
- In-app update feature code: `domain/update/` (`UpdateManager`, `UpdateInstaller`, `UpdateNotifications`, `UpdateWork`) is still in the tree with the `ENABLE_UPDATE_FEATURE` BuildConfig flag off in every flavor, and `UpdateManager` still holds the upstream `Riteshp2001/mpvRx-updates` URLs. The flag-off builds are safe; the code goes with its deletion.

"Speech-to-Subtitle (cloud and Whisper)" used to be listed here, but no such code exists anywhere in this tree — the cloud-transcription surface went with the AI integration removal, and the only remaining "speech-to-text" reference is the yt-dlp auto-caption fetch setting (`ui_fetch_auto_caption_tracks_*`), which is not an STT engine. The item is withdrawn.

### Decisions — implemented
Both recorded decisions are done; the subsections below document them:
- **Sora:** kept, because Config Editor uses `MpvScriptEditor` (a Sora wrapper). The script-editing screens were removed — see "Sora script editing removed".
- **Lua Scripts (remove all):** removed, together with custom buttons — see "Lua Scripts and Custom Buttons removed".

### Known leftovers (to clean up with their owning feature)
- `assets/mpv/stats.lua` still observes `user-data/mpvrx/statistics-language`. It is inert without the property and will be removed with the statistics overlay refactor.
- `CHANGE_WIFI_MULTICAST_STATE` is kept because `LocalServerDiscovery` (and the Jellyfin/remote discovery paths) still take a multicast lock.
- `website/` is pending a docs sweep: it still describes Syncplay, video compression, Audiobookshelf, and the custom commands surface.
- Audiobook-specific leftovers are listed under "Audiobook Library known leftovers".

## Lua Scripts and Custom Buttons removed
Removed completely, with no flag. Built-in mpv scripts still work.
- Removed user scripts: the Lua Scripts screen and its enable switch, the script editor (`LuaScriptEditorScreen`), the player's Scripts panel and More-sheet entry, the `ui/lua` package, and the `enable_lua_scripts` / `selected_lua_scripts` preferences. Stored values stay in the preference file but are no longer read.
- Removed custom buttons: the player button row (landscape left and right, and portrait), `CustomButtonScreen`, `PlayerPreferences.customButtons`, the `CustomButton` models, and the generated `custombuttons.lua` / `.js` files. `PlayerViewModel` loses the button state, `setupCustomButtons`, `reloadCustomButtonsScript`, and the call and long-press handlers. `PlayerControls` loses the row measurements, and the skip chip now sits one spacing unit above the bottom cluster.
- Removed the script bridge: `ScriptCurlBridge`, the `user-data/mpvrx/*` dispatcher (`handleLuaInvocation`) and its observers (`show_text`, `toggle_ui`, `show_panel`, `seek_*`, `software_keyboard`, the button properties, `curl_request`/`curl_response`), and the `seek_*_with_text` helpers. The statistics properties stay.
- Removed the script queue: `ScriptQueueCommands` and the `user-data/mpvrx/queue_request` handler in `PlaybackSession`, with its unit tests.
- Startup: `load-scripts=no` is now set for every build. Built-in OSC and yt-dlp still load through `lua_load_osc` and `lua_load_ytdl`, and the statistics overlay still loads by path. The core key no longer includes a `scripts=` segment, and the user-script reload checks are gone (`userScriptsNeedReload`, `loadManagedUserScripts`, `syncManagedUserScripts`).
- Config folder sync: `scripts/` and `script-modules/` are no longer copied from the user's folder. Those two directories are deleted from app storage at core init. `script-opts/`, `shaders/`, `fonts/`, `mpv.conf`, and `input.conf` still sync.
- Kept: `MpvScriptAssets.installStatisticsScript` and `stats.lua`. `MpvScriptEditor` stays for the Config Editor, which edits `mpv.conf` and `input.conf`. `ExternalTextEditorActivity` no longer accepts `.lua` or `.js` files.
- Search and navigation: removed the Lua and custom-button search entries and their TV-policy and screen-navigation references. Advanced-screen item anchors after the removed Scripts section are renumbered by -2.
- Strings: removed 34 unused `values/strings.xml` entries (Lua, scripts, and custom buttons). The 37 `stats.xml` strings are kept.
- Deleted `MPVRX_CUSTOM_COMMANDS.md`, the scripting API guide for the removed `user-data/mpvrx` surface.
- Follow-up: the website docs (`website/`) still describe custom commands and are outside this branch's scope.
- `MpvDocumentationRepository` keeps its JS API entries. `MpvHelpScreen` shows them, so they are not script-editor-only.

## Sora script editing removed
- `MpvScriptEditor`: removed the Lua and JS modes. That means the `( )`, `{ }`, quote, and `=` tool chips, the Lua `--` and JS `//` comment tokens, and the `lua`/`js`/`javascript` language mappings. The editor always uses `#` comments.
- `MpvAutoCompleteProvider`: removed `MpvCompletionMode.SCRIPT` and the `js` completion list. Only the mpv.conf and input.conf completions remain.
- Assets: removed the Lua TextMate grammar (`assets/textmate/lua`) and its `languages.json` entry. The JavaScript grammar stays, because `json` maps to `source.js`.
- Kept: the Config Editor, which edits `mpv.conf` and `input.conf`, and the Sora library it uses.

## TinyASR removed
- Scope: the whole on-device speech-to-text feature: file transcription to `.srt`/`.lrc`, near-live captions, the TinyLID language detector, and the offline lyrics generated from audio.
- Player: `PlayerViewModel` loses the offline generation and live caption session, the realtime status flows, the seek and audio-change hooks that drove them, and the teardown calls. Lyric loading no longer checks a saved transcript file, so `loadLyricsForCurrentTrack` always uses the online and embedded sources.
- Lyrics: `Lyrics.generatedOffline` is removed. Nothing else sets it, so the "TinyASR" source label in `LyricsProviderPicker` and its argument in `AudioPlayerControls` are removed too.
- Subtitles: `SubtitlesSheet` no longer takes `captionPanel` or `captionRunning`. The action row goes from 4 items to 3.
- Playback status: the live-caption line in `PlayerControlsPortrait` and `PlayerControlsLandscape` is removed. Those widgets still show the AI translation status.
- Settings: `OfflineTinyASRCard` is removed from AI Integration. Its search entries and the anchors for `search_stt_title`, `pref_stt_title`, and `pref_audio_language_title` are removed. The later AI anchors move up one index. `ui_real_time_model` is removed too.
- The AI toggle summary uses `ai_enabled_summary`, which is `tiny_optional_ai` without the sentence "Audio stays on this device.", since the app no longer does on-device audio processing for AI.
- Services: `RealtimeSubtitleService` is removed from `DomainModule`. `AiService.translateRealtimeCues` had no other caller and is removed. `AiService.translateSubtitle` and the translation cache stay, because subtitle translation uses them.
- Build: the `mpvrx_asr` target (sparse git checkout of tinyasr, cargo build, `asr.cpp`) is removed from `app/src/main/cpp/CMakeLists.txt`. The `rustup target add aarch64-linux-android` step is removed from `build.yml`.
- Strings: all `tiny_*` and `realtime_subtitles_*` entries are removed from `values/strings.xml`. Other locales never had them.
- Not compiled here: the sandbox has no Android SDK. CI is the build check.

## Anime4K removed
- Deleted: `domain/anime4k/` (manager and shader catalog), `ui/player/anime4k/` (playback helpers and UI state), and `assets/shaders/anime4k/` (all 22 GLSL files).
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

## Ambient Mode removed
Ambient is the video backdrop that projects the frame's colors into the area around the picture. Removed completely, with no flag.
- Deleted files: `ui/player/AmbientGeometry.kt`, `AmbientShaderBuilder.kt`, `FxAmbientShaderBuilder.kt`, `ui/player/components/VideoAmbientBackground.kt` (the capture and overlay composable), and `ui/player/controls/components/sheets/AmbientSheet.kt`.
- `ui/player/ThermalMonitor.kt` is deleted. Its only job was to cap the Ambient sample budget from thermal headroom. Its 10-second sampling loop in `PlayerViewModel` is gone too.
- `PlayerViewModel`: removed the Ambient state flows, preferences mirrors, debounced shader update, battery-saver policy, the fast/balanced/high-quality profiles, the style and parameter setters, and the geometry hooks. Removed `onOrientationChanged`, which only served Ambient. Removed the battery-state call into Ambient (the `user-data/android/battery-*` mpv properties are still published).
- `PlaybackSession`: removed the Ambient shader tracking, the shader-command interception in the `command`, `commandNode`, and subtitle-add (`sub-add`) paths, the video transform overrides for `video-zoom`/`video-pan-*` while Ambient owned the canvas, the `blend-subtitles` override, the YouTube subtitle-margin override, and `ambientGeometry`, `installAmbientShader`, `clearAmbientShader`. `applySubtitleFitLayout` keeps its behavior with plain reads and writes.
- `PlayerActivity`: removed the Ambient layer setup and content, the YouTube picture-bounds helper, the PiP and lifecycle hooks for Ambient, and the statistics-opacity constant for the Ambient layer.
- `MpvSurfaceHost.ambientCaptureBounds`, `MpvConfigControlledFeatures.AMBIENT`, the `PlayerButton.AMBIENT_MODE` button and its control-bar entry, `Sheets.AmbientConfig`, the `AmbientStyle` enum, and about 47 `ambient_*` preferences.
- `PresentationArtwork`: the audio-album-art Ambient backdrop branch is removed; the plain album art stays.
- `subtitleBlendMode()` no longer takes an Ambient flag. The zoom and the "blend subtitles with video" preference still decide the mode.
- `player_layout.xml`: removed the `ambient_background` ComposeView.
- `strings.xml`: removed 17 Ambient strings (style names, battery-saver messages, sheet labels, and the Ambient button label). Reworded two descriptions that mentioned Ambient: `player_sheets_sub_blend_with_video_summary` and `pref_action_feedback_overlay_summary`.
- `assets/mpv/stats.lua`: the long-press help line "Hold ambient / post-processing" now reads "Hold post-processing". The statistics overlay stays.
- Tests: removed `SubtitleFitLayoutTest.layeredAmbientCanEnterOrExitBeforeOrAfterFit` (it only tested Ambient layering). Renamed sample shader names that said `ambient.glsl` to `custom-b.glsl`.
- **Moved, not removed:** `ambientBoxBlur` lived in `VideoAmbientBackground.kt`, but the home-screen widget (`MediaPlayerWidget`) uses it for its artwork backdrop. It is now `components/ArtworkBlur.kt` as `artworkBoxBlur` with the same code.
- **Kept, different features:** Audio "ambient mode" (`audioAmbientMode`, the music player's cover-color background, its search entries and strings); Liquid Glass `Highlight.Ambient` and `LiquidGlassHighlightStyle.Ambient`; `osdOverlayAttached` (the statistics page still uses it to decide where to draw); the thermal reading shown in the statistics diagnostics.
- Kept `VideoAspectGeometry.currentEffectiveDisplayAspect`, which the video zoom stops use. Its comments no longer name Ambient.

## Syncplay removed
Syncplay is the synchronized-room client. Removed completely, with no flag.
- Deleted the `domain/syncplay/` package: `SyncplayManager` (connection, handshake, ping, room state, player-binding hooks), `SyncplayClient` (the JSON-over-TCP transport), `SyncplayMessages` (the protocol data classes), `SyncplayEndpoint` (host and port parsing and validation), and `SyncplayCredentialsStore` (the saved server, username, room, and password preferences).
- Deleted `ui/browser/networkstreaming/SyncplayPanel.kt`, the server form, room status, and user list.
- Network Streaming loses its third tab: `NetworkTab.SYNC_PLAY` and its pager branch are gone, so the tabs are Local Network and Media. The top bar search button is no longer hidden on any tab, so `onSearchClick` is a plain `{ isSearching = true }`.
- `PlayerViewModel` loses the `syncplayManager` injection, the `hostedInBrowser` binding block (`playbackStateProvider`, `fileInfoProvider`, `onRemotePause`, `onRemoteSeek`), the two helpers `currentSyncplayPlaybackState` and `currentSyncplayFileInfo`, and every `updatePlayerState` / `updateFileInfo` push from the pause, resume, seek, scrub, gesture, frame-seek, chapter, and skip-marker paths. Those paths keep their mpv calls and their audio-focus handling; only the room broadcast is gone.
- Cleanups the removal forced: `seekBy` no longer captures the `commandForGenerationIf` result, since only the room push read it. `seekFromScrub` no longer derives `pausedAfterRelease`, which only fed the room push. `seekPastSkipSegment` keeps its `label` lookup.
- The player controls lose the "Syncplay: room (n users)" badge in both `TopLeftPlayerControlsLandscape` and `TopPlayerControlsPortrait`, with their `SyncplayManager` lookups and the now-unused `collectAsState` imports (and `koinInject` in the portrait file).
- `App` no longer calls `onAppForegrounded` / `onAppBackgrounded`, and `DomainModule` no longer registers `SyncplayManager`.
- `strings.xml`: removed all 22 `syncplay_*` strings, including the connection-failure explanations, the connect/disconnect labels, and the player badge format.
- Not removed: the Jellyfin and device-sync names that contain "Play"/"Playlist" (`syncPlaybackPosition`, `SyncPlaylist`, `syncPlaylistFromSession`). They belong to the Jellyfin client and the device-sync engine, not to Syncplay.
- Follow-up, same as the other feature removals: `website/content/docs/advanced/syncplay.mdx` and its entry in `meta.ts` still describe the feature. README and CHANGELOG are untouched, as in the earlier phases.

## Audiobook Library removed
Audiobookshelf server sync and the local audiobook library: import, track/chapter model, per-book resume and rewind, the audiobook sleep timer, online covers, and the library screen. Removed completely, with no flag (PR #16, rebuilt fixed as PR #17).

- Deleted files: `data/audiobookshelf/AudiobookshelfClient.kt`, `database/dao/AudiobookDao.kt`, `database/dao/AudiobookshelfServerDao.kt`, `database/entities/AudiobookEntity.kt`, `AudiobookTrackEntity.kt`, `AudiobookChapterEntity.kt`, `AudiobookshelfServerEntity.kt`, `domain/audiobook/` (AudiobookCoverFetcher, AudiobookImporter, AudiobookMarkerUtils), `domain/audiobookshelf/AudiobookshelfModels.kt`, `repository/AudiobookshelfRepository.kt`, `ui/browser/audiobooks/` (AudiobookLibraryScreen, AudiobookLibraryViewModel, AudiobookshelfViewModel, AddAudiobookshelfServerDialog), `ui/player/AudiobookPlayback.kt`, and `ui/player/controls/components/sheets/AudiobookSheet.kt` — 16 files deleted, about 6,300 lines removed across the 48 touched files.
- Database: the four audiobook entities and the two DAOs are out of `MpvRxDatabase`, and `DatabaseModule` loses the `audiobookDao`, `audiobookshelfServerDao`, `AudiobookshelfClient`, and `AudiobookshelfRepository` bindings. `PlaybackBookmarkEntity` keeps its `bookTrackId` column (existing rows survive as plain data) but loses the CASCADE foreign key to `audiobook_tracks`, and its `audiobookMediaId` helper is gone. The legacy migrations still create the old tables on the way up; `MIGRATION_35_36` drops them again and rebuilds `playback_bookmarks` without the foreign key, keeping every row. The version bump 35 → 36 is required: removing entities changes Room's identity hash, and with the version unchanged an existing install would crash on open with "Room cannot verify the data integrity". New installs and migrated installs get the same 15-table schema.
- Player: `Sheets.AudiobookRewind` and `Sheets.AudiobookSleepTimer` are gone from the enum, and `AudioResumeMode.Audiobooks` is gone (a stored value falls back to `Always` through `getEnum`'s catch). The playback engine and its chapter/rewind/sleep-timer plumbing are removed from `PlaybackSession`, `PlayerViewModel`, `PlayerActivity` (the EOF handler now treats former audiobooks as regular audio), `MediaPlaybackService`, `MediaPlayerWidget`, `ExternalAudioDiscovery`, `AudioResumePolicy`, `PlaybackFavorites`, `PlaybackModels`, and `PresentationArtwork`.
- Controls: `MiniPlayer` loses the book progress row (`MiniPlayerBookProgress`) and the book title/artwork fallbacks; `AudioPlayerControls`' audiobook chapter card is disabled in place (`if (false)`, to be deleted with the controls refactor); `ChaptersSheet`'s `isAudiobook` stub is `false`, so the sheet always reads "Bookmarks"; the `Sheets.Playlist` branch shows the playlist unconditionally — the audiobook-only `ChaptersSheetWithBookmarks` detour is gone (the chapters sheet itself still uses that composable).
- Browser and settings: the audiobooks tab and library screen in `MainScreen`, the audiobook directory markers in `MusicLibraryScanner` / `MusicLibraryViewModel` / `MediaScanOptions`, the ABS item in `MusicSourceDropdown`, `Icons.Audiobookshelf`, and the Audiobookshelf section of `MediaServersPreferencesScreen` (263 lines) are removed.
- Build fix in the same PR: the removal surgery left stray closing braces. In `PlayerSheets.kt` an extra `}` closed `when (sheetShown)` early, orphaning every later sheet branch and producing the CI failures (`Syntax error: Unexpected tokens`, `@Composable invocations can only happen from the context of a @Composable function`, and a knock-on false `'when' expression must be exhaustive`). In `MiniPlayer.kt` an extra closer plus a missing final brace shifted the whole tail of `MiniPlayerContent` one nesting level — it still parsed, so CI showed nothing there. Both structures restored; every edited file was parsed with kotlinc before pushing.
- CI: the arm64-v8a release APK builds, is verified signed, and uploads as an artifact (run 53043660327 on PR #17).

### Audiobook Library known leftovers (to clean up in a follow-up)
- `SearchablePreference` still registers three Audiobookshelf search entries and `SettingsSearchNavigation` still carries the `pref_audiobookshelf_title` anchor (`itemIndex = 7`) for the removed media-servers section, so settings search returns dead hits.
- 76 `audiobook`-related string entries remain in `values/strings.xml` and are unused.
- `app/schemas/.../36.json` is committed best-effort; the authoritative identity hash is regenerated by KSP at build time.
- `website/` still documents Audiobookshelf.

## Music player UI removed
The in-app music player UI: the local music library browser, the in-app music player sheet, the dedicated audio controls screen, and all lyrics features. Removed completely, with no flag. Audio **playback itself** is not removed: audio files opened from the file browser (or any launch) play through the normal video player controls, and audio-only launches keep their no-video policy (brightness, PiP, background playback, orientation). The Jellyfin/Navidrome music surfaces are deferred — they go with the Jellyfin/Navidrome client removal (see "Pending").

Decisions behind the split (user-confirmed):
- UI only. The `mpv` audio engine, audio background playback, the mini player hand-off, playlists, Recently played, Equalizer/Visualizer/Audio-output sheets stay.
- Lyrics: remove everything (online providers, editor, translation, floating pill, embedded extraction).
- Navidrome/Subsonic and the Jellyfin music tab stay until the later server-removal PR.
- Music-only extras removed: MusicSleepTimerSheet, the Apple/Spotify/Tidal/high-quality artwork fetchers, `AudioResumeMode.Songs`. The video player's own sleep-timer sheet and the shared `PlaybackSession` timer engine stay.
- `MediaPlayerWidget` stays (it also serves video); it was already music-agnostic.

### Deleted (66 files, ~30,500 lines)
- Local music library: `ui/browser/music/{MusicLibraryContent,MusicLibraryScanner,MusicLibraryViewModel,SongMetadataAutofill,SongMetadataAutofillSheet,ArtistImageRepository,MatroskaAudioTagReader}.kt`.
- In-app player sheet: `ui/player/InAppMusicPlayer.kt` (`LocalInAppMusicSheet`, `InAppMusicSheetState`, `rememberInAppMusicSheetState`, `InAppMusicPlayerSheet`, the mini-source/covered/drag modifiers) and `ui/player/MusicBestPart.kt`.
- Audio controls: `ui/player/controls/AudioPlayerControls.kt` (~4,400 lines), plus `BestPartArtworkBadge`, `LyricFill`, `LyricsView`, `AmllLyricsList`, `LyricsPlaceholderLines`, `LyricsViewportFocus`.
- Lyrics: `domain/lyrics/`, `data/lyrics/` (LrcLib API, translation service, 15 provider clients), `repository/lyrics/`, sheets (`LyricsSheet`, `LyricsEditorSheet`, `LyricsProviderSheet`, `LyricsTranslateDialog`, `MusicSleepTimerSheet`), `FloatingLyricsPreference`, the floating-lyrics overlay (`floating/{FloatingLyricsController,Pill,DropTargets,Window}`), and `utils/media/{EmbeddedLyricsExtractor,LyricsExporter,LyricsUtils}.kt`.
- Artwork fetchers: `data/artwork/{AppleMusic,Spotify,SpotifyCanvasQuery,SpotifyToken,Tidal,HighQualityArtworkRepository,MotionArtwork}*.kt` and `ui/player/controls/RemoteMotionArtwork.kt`. `EmbeddedMotionArtwork.kt` stays (embedded cover animation is local metadata, not an online fetcher).

### Build fixes recorded with this removal
Four keepers still referenced things that lived in the deleted files or that the surgery had removed; CI caught each and the fixes are recorded here:
- The lyrics excision slice in `PlayerViewModel` also removed the equalizer setters (`setEqualizerEnabled`/`setEqualizerMode`/`applyEqualizerPreset`/`setEqualizerBandGain`/`setEqualizerTone`/`setEqualizerToneFocused`) that `PlayerSheets`' Equalizer sheet binds to. They are restored verbatim — the equalizer stays (kept scope).
- The `SWITCH_PLAYER_LAYOUT` player button called `setAudioPlayerPresentation`. Without the music player a video/audio layout switch is meaningless, so the button is deleted from the `PlayerButton` enum, both renderers, the default control layouts, its appearance migration, and the `player_switch_to_audio` string. Stored layouts that still name it are parsed out gracefully (`valueOf` catch).
- `SharedMusicComponents` (kept for Jellyfin/Navidrome) used `LocalAlbumArtImage`, which lived in the deleted `MusicLibraryContent`. The composable and its `MusicSong.toVideo` helper moved into `SharedMusicComponents`.
- `PresentationArtwork` used `rememberMpvAlbumArt` and `rememberAudioPresentationMetadata` (with its `AudioPresentationMetadataCache`), which lived in the deleted `AudioPlayerControls`. All moved into `PresentationArtwork`; the matroska-tag artist fallback (`MatroskaAudioTagReader`) is dropped with the deleted reader. `NavigationPager`'s predictive-back handler still consulted the removed music sheet; it falls back directly now. The moved helpers' extension imports (`ThumbnailRepository.getArtwork`, `EmbeddedArtworkResolver`, `EmbeddedMotionArtwork`) are restored.

- **Startup `VerifyError` crash (R8 lambda class merge):** the removal shrank the class graph, and R8's horizontal class merging merged a pair of same-arity Kotlin lambda classes invoked during the first composition. ART rejected the merged bytecode at class load — `java.lang.VerifyError: Verifier rejected class ... 'this' argument ... not instance of ...` — and the app died on launch (release build, first frame). Fix, following the repo's scoped-keep precedents (#708 verifier, Sora events, OkHttp IdnaMappingTable; global `-dontoptimize` stays off). The first attempt kept only `* extends kotlin.jvm.internal.Lambda` and a rebuild (`92f37d6`) still crashed with the same signature (`of4.invoke(Object, Object, Object)`) — the compose compiler's @Composable lambda block classes implement kotlin `Function3` directly instead of extending `Lambda`, so the merge had simply moved to that family. The working rule set keeps three families distinct and unmerged (plain `-keep` pins a class, and R8's horizontal merger refuses pinned classes): `** extends kotlin.jvm.internal.Lambda`, `** implements kotlin.jvm.functions.Function*` — every arity, because compose's `@Composable () -> Unit` blocks are `Function2<Composer, Int, Unit>` implementers, not `Function3` — and `androidx.compose.runtime.internal.**` (the ComposableLambda machinery invoked during composition). CI's lambda-pin canary counts genuinely renamed lambda classes in `mapping.txt` — comparing each line's new name against its original, because mapping.txt also lists kept classes under identity names — and prints the first failing classes' invoke arities as an annotation. Original names are preserved so lambda frames stay readable in crash reports. Even that set left 54 `ComposableSingletons` classes genuinely renamed in `mapping.txt` under AGP 9.6.0-alpha08 (the canary now compares each mapping line's new name against its original leaf, since mapping.txt also lists kept classes under identity names — earlier canary counts were mostly identity noise). With the keep plumbing under this AGP not behaving as documented, the final fix is the AGP-9-sanctioned escape hatch: `-dontoptimize` in the custom rules file. It disables every optimizer pass — horizontal class merging included — so no merged lambda bytecode can reach ART; shrinking and obfuscation still run. The tradeoff is performance/jank (this repo previously rejected a global `-dontoptimize` for Android-vitals reasons), recorded as temporary: restore optimizer behavior once the merger honors pins again or AGP stabilizes. A CI probe dumps the merged R8 configuration (`-printconfiguration`) and annotates whether the rules file is actually read, plus the identity status of two keep-pinned classes — the data needed to diagnose the keep plumbing and revive the scoped-keep approach. CI now also uploads the R8 `mapping.txt` and publishes the `app.gyrolet.*` classes that map to short obfuscated names in the job summary, so obfuscated crash reports can be decoded without fetching artifacts.

### Player behaviour after the removal
- `PlayerControls`' audio branch is gone; one controls layout serves both audio and video files.
- The audio/video "presentation" state machine is deleted: `PlayerViewModel.playerPresentation`, `setAudioPlayerPresentation`, `resetPlayerPresentation`, and the `EXTRA_PLAYER_PRESENTATION_VIDEO` intent flag. `isAudioPresentationActive()` becomes `isCurrentPlaybackAudio()`, the black cover now releases on every successful video load, and the notification/background-playback paths read the media kind directly.
- `PresentationArtwork` still renders album art as the backdrop, but only for audio-only media or media whose default layout resolved as audio.
- `PlayerViewModel` loses the whole lyrics machine (UI state, load requests, provider picker origin, editor/save/restore, translation, `updateLyricsActiveLine`, the Best-Part seek helpers `resolveMusicBestPart`/`jumpToBestPart`/`canJumpToBestPart` and `seekAudioTo`).
- `MediaPlaybackService` loses the floating-lyrics controller and its start/stop plumbing.
- `MiniPlayer` opens the player directly (`openPlayer`) instead of morphing through the sheet, and its drag is a plain swipe-up. `MainActivity` hosts no sheet; `NavigationPager`/`ScreenNavigation` back handling no longer consults the sheet. The `PlayerSheetTransition` machinery stays (the mini/full swipe hand-off is still used).
- `MainScreen`'s MUSIC tab now renders only the provider-gated Jellyfin/Navidrome content (it shows the "no server" card when unconfigured).

### Preferences and search
- `AudioPreferences` loses the lyrics/floating-lyrics keys, `highQualityArtwork`, the Apple/Tidal/Spotify artwork keys, `audioWavySeekbar`, `showVolumeSlider`, `immersiveArtwork`, `audioAmbientMode`, `dualPaneForTablet`, `enabledMusicTabs`, `musicTabOrder`, `tapArtworkSideToSeek`, `swipeArtworkToSeek`, and `fullArtwork`; `AudioResumeMode.Songs` is gone (stored values fall back through `getEnum`).
- `AudioPreferencesScreen` drops the lyrics sources section, floating lyrics, the music-tabs reorder card, the artwork toggles, and the Spotify cookie entry; the music-source picker now offers Jellyfin/Navidrome only. `MediaServerPreferences.MusicSourceProvider` is `JELLYFIN | NAVIDROME` (local is gone, and the dead `AudiobookSourceProvider` enum went with the audiobook removal follow-through).
- `SearchablePreference`, `SettingsSearchNavigation`, and `TvSettingsPolicy` drop the removed entries; `MusicModels.MusicTab` and its sort-fields mapping are gone.
- Strings: 157 unused entries removed from `values/strings.xml` (lyrics, floating lyrics, Spotify/Apple/Tidal artwork, music tabs, ambient/wavy/volume-slider/dual-pane audio, `ui_songs`/`ui_artists`, `music_source_local`).

## CI workflow trimmed
- `.github/workflows/build.yml` now has one job that builds `assembleStandardRelease -PtargetAbi=arm64-v8a` and uploads the arm64-v8a APK. The FongMi, No Vulkan, Play Store APK, and Play Store bundle matrix entries, the universal/x86/x86_64/armeabi-v7a outputs, the flavor-output checks, and the APK signing step are gone.
- The `prepare` job (upstream-only CI version allocation and rollback dispatch) and the `deliver-update` job (publishing to the upstream `mpvRx-updates` repository) are removed.
- `.github/workflows/release.yml` (multi-flavor tag release publishing) and `scripts/deliver-ci-update.sh` (upstream update-repo delivery) are deleted.
- The Rust step (`rustup target add aarch64-linux-android`) was removed with TinyASR. See "TinyASR removed".
- The APK was unsigned only in the window before the `forkRelease` signing config landed; since then it is signed and signature-verified in CI — see "Release signing".
- Build fix: removing the Video Compressor call site in `MediaInfoActivity.kt` also dropped the closing brace of the screen function. That broke `shareMediaInfo` and the `MediaInfoDetails` / `mediaInfoDisplayName` references. The brace is restored.
- The build step now tees its output to `build.log`. On failure, Kotlin errors are published as file-level annotations (`::error file=...`), and the Gradle failure summary is published as a `Gradle failure` annotation. The log is also uploaded as an artifact.
- Remaining upstream reference: `UpdateManager.kt` still holds `Riteshp2001/mpvRx-updates` URLs. The update feature is already disabled, and those constants go with its deletion.

## Release signing
- Symptom: the phone said the app was not installed because the package appeared invalid. Cause: the release APK had no signature, because no `signingConfigs` existed and the fork has no signing secrets. Android refuses unsigned APKs.
- Fix: `app/build.gradle.kts` adds the `forkRelease` signing config. It uses `app/re-mpvrx-release.p12`, a PKCS12 key that is committed on purpose. The `.gitignore` has an exception for that single file. Passwords are in the Gradle file. This is not a secret store key, and anyone can sign with it. It is used only so that each CI APK installs and updates over the previous one. Replace it with a repository secret if you ever publish.
- CI: after the build, `Verify APK output` runs `apksigner verify` and fails the job if the APK is not signed with v2 or v3.
- Target devices: Infinix X6525 (Smart 8), Unisoc T606/T616, arm64-v8a, Android 13. Its APK is arm64-v8a, `minSdk` is 26, and no `uses-feature` requirement blocks it.

## Settings migration
Android does not let one app read another app's private data, so settings cannot be copied directly from mpvRx. An export/import flow is planned as a separate change.

## Restored: chapters, bookmarks, frame navigation, and video zoom
Not a removal. Recorded here because it reverses a default the upstream line set.
- Cause: upstream commit `424eda54` ("ship lightweight defaults") trimmed the player's default control layout. It dropped `CURRENT_CHAPTER` from `top_right_controls`, `BOOKMARKS_CHAPTERS` from `portrait_bottom_controls`, and `FRAME_NAVIGATION` and `VIDEO_ZOOM` from `bottom_right_controls`. Nothing was deleted: the buttons, the `ChaptersSheet`, the frame navigation sheet, the video zoom sheet, the bookmark database, the `PlaybackBookmarkEditor`, the bookmark edit/delete actions, and the long-press gestures all survived. They were simply not in the default layout, so the player showed no entry point and the chapters sheet was unreachable on a phone unless the layout was customized by hand.
- `AppearancePreferences`: `top_right_controls` defaults to `CURRENT_CHAPTER,AUDIO_TRACK,SUBTITLES,MORE_OPTIONS`, `bottom_right_controls` starts with `FRAME_NAVIGATION,VIDEO_ZOOM`, and `portrait_bottom_controls` puts `BOOKMARKS_CHAPTERS` back after `SUBTITLES`. `CAST` and `DECODER` stay out: Cast is deleted and the decoder button was not part of this restore.
- Migration `bookmark_chapter_button_migration_complete`: an install that already stored a layout keeps its arrangement and gets the missing button appended once. Landscape gets `CURRENT_CHAPTER` in the top-right, portrait gets `BOOKMARKS_CHAPTERS` in the bottom row, and neither is added if the layout already has one of the two.
- Migration `frame_navigation_zoom_button_migration_complete`: the same for `FRAME_NAVIGATION` and `VIDEO_ZOOM`. Each is appended to `bottom_right_controls` only when no landscape cluster already carries it, and only when the layout was stored.
- Behaviour change, deliberate: `CURRENT_CHAPTER` no longer hides itself in landscape when the file has no chapters. It falls back to the small bookmarks button, so a bookmark can always be created. The landscape chip still replaces it whenever a chapter is playing. This is the one place that differs from upstream.
- Gestures that come back with the button: tap opens the chapter list, long-press creates a bookmark at the current position (then opens the bookmark editor). The seekbar already snaps a tap onto nearby chapter and bookmark stops, and the sheet's per-bookmark edit and delete buttons are unchanged.

## Restored: same-folder subtitle autoload, cheaper subtitle re-layout, still loading chips
Also not a removal; recorded for completeness (PR #13).
- Same-folder subtitle autoload: when a SAF or MediaStore item has no resolvable filesystem path, `PlayerActivity` now hands `SubtitleOps` the content URI (whose path still names the file) so sibling subtitle files next to the video are discovered again instead of silently finding none.
- Subtitle re-layout: `SubtitlePositioning` writes `sub-pos` / `secondary-sub-pos` only when the value differs from what mpv already holds (`setSubtitlePositionIfChanged`). libass re-lays-out the active cue on every position write, and the `sub-text` observer calls the positioner once per subtitle line, so the redundant writes hitched playback whenever a secondary track was visible.
- Loading chips: the playlist sheet's loading chip and the audio-format artwork badge dropped their sweeping shimmer overlay, which re-drew the chip on every frame while the list was loading; both use a still highlight block now.

## Verification status
The sandbox has no Android SDK, so full Gradle builds run in CI. A local syntax gate exists since the Audiobook Library removal: kotlinc 2.5.0 (npm `kotlin-compiler`) on a pip `jdk4py` JVM parses every edited Kotlin file before pushing (31 files for the audiobook fix; 22 for this music-UI removal — zero syntax errors both times, error counts per file diffed against the pre-change tree), and hunk-level brace balance is diffed against the pre-change tree so parser-passing damage like the MiniPlayer shift cannot slip through again. CI builds the arm64-v8a release APK and verifies its signature (runs 53043660327 on PR #17 and 53134148773 on PR #19 are green). Static checks remain in force: no dangling `R.string` references (except `android.R.string`), no unused imports in edited Kotlin files, and no remaining references to the removed classes.
For the Syncplay removal, the extra check was a repo-wide `grep -i syncplay` over Kotlin, Gradle, XML, and ProGuard files. Nothing matches except `syncPlaybackPosition`, `SyncPlaylist`, and `syncPlaylistFromSession`, which are Jellyfin and device-sync names, and `website/` + `CHANGELOG.md`, which stay for now.
The `MIGRATION_35_36` statements were additionally executed against an in-memory SQLite database shaped by the committed `35.json` schema: table set, column definitions, and indices after the migration match `36.json`, and every `playback_bookmarks` row survives.

## Documentation sync (PR #20)

With the removal program complete, all repository documentation was reviewed against the
shrunken feature set (2027-01-01): the root `CHANGELOG.md` gained an RE-MPVRX fork section
covering the whole program, and `CITATION.md`, `SUPPORT.md`, and `CODE_OF_CONDUCT.md` were
pointed at the fork repository and its scope. The earlier plan to rewrite or stub the
bundled `website/` docs was superseded by removal: the whole `website/` directory (the
Blume static site and its 33 doc pages, all written feature-by-feature for upstream mpvRx)
is deleted, closing every "website still documents X" follow-up above. The
`.github/ISSUE_TEMPLATE/` templates were deleted as well, and `SUPPORT.md` links to plain
new-issue pages instead. `README.md` (upstream text, untouched per decision), the PR
template, the format-logo provenance file, and the agent skill file were reviewed and kept.

## Player regression caused by the audiobook removal (fixed 2027-01-01)

The audiobook removal replaced its feature conditions by literal `false`/`true`
values instead of deleting the surrounding logic, and one deletion left a
statement behind. In `PlayerActivity.startMediaLoad` the `if (internal_launch &&
bookId > 0) { ... prepare audiobook queue ...; return@launch }` block was removed
while its `return@launch` stayed — now unconditional, on the first line of the
media-load coroutine, so every path that reaches it returns before
`PlaybackSession.load()` is ever issued. `completePlayerCreation` (the very first
playback after the Activity is created) and `loadPlaylistItemInternal` (tapping
another playlist row) both funnel through it, which is why the player opens with a
visible duration, a frozen position, no audio, no video, no subtitles and no
statistics overlay while the device log shows a healthy core
(`MPV core prepared`, `Android renderer ready: current-vo=gpu`) and not one error
line: no file was ever loaded, so no error could be reported. The statistics page
and subtitle list stay inert for the same reason — the session never leaves
`LOADING`, and both are gated on `withReadyCore`.

`PlaybackSession` kept two more consequences of the same substitution:
`replaceQueue` forced `setShuffleEnabled(false)` and `RepeatMode.OFF` on every
media (previously an audiobook-only rule) and `setRepeatMode(mode)` discarded its
argument and stored `RepeatMode.OFF`, so repeat and shuffle could no longer be
changed at all. `cycleQueuePlaybackMode` reads that stored value, so the queue
mode control was affected too.

Three lines removed and two statements restored. The remaining literal
substitutions were checked one by one: each keeps the exact behaviour the
condition had for non-audiobook media (the feature was never active for them), so
they are inert leftovers rather than regressions. The removals themselves are
*not* reverted — the audiobook feature stays gone.

## Jellyfin, Seerr, Navidrome and the Music tab

Scope agreed for this pass: **Jellyfin, Seerr and Navidrome only**. Xtream/IPTV, DLNA/UPnP and
SMB/FTP/WebDAV browsing stay, so `domain/network`, `data/network` and the network-streaming browser
are untouched apart from the metadata fallback described below.

**Removed (49 files).** `data/jellyfin`, `data/navidrome`, `domain/jellyfin`, `domain/navidrome`,
`domain/seerr`, the three repositories (`JellyfinRepository`, `NavidromeRepository`,
`SeerrRepository`), `preferences/SeerrPreferences`, `preferences/MediaServerPreferences` (which held
`MusicSourceProvider`), the `JellyfinServer*`/`NavidromeServer*` DAOs and entities,
`utils/media/JellyfinSessionReporter`, `ui/browser/jellyfin` including its `seerr/` subtree,
`ui/browser/navidrome`, `ui/browser/music` (the music source dropdown and shared rows),
`ui/preferences/MediaServersPreferencesScreen`, the Jellyfin metadata unit test, the
`ic_jellyfin`/`ic_navidrome`/`ic_seerr_logo` drawables and `Icons.Jellyfin`/`Icons.Seerr`.

**Music bottom tab.** `MainScreen.MainTab` is now `HOME, NETWORK, PROFILE`: `MUSIC` and `JELLYFIN`
are gone with their `show_music_tab`/`show_jellyfin_tab` switches, the reorderable navigation
preferences, the browser preview, the tab labels and icons, and the tab-content branches. The default
`bottom_navigation_tab_order` is `HOME, NETWORK, PROFILE`; the stored order is filtered through that
list when it is read, so an existing installation that had `MUSIC`/`JELLYFIN` in it simply loses
those entries instead of needing a stored-value migration.

**Call sites.** `MainScreen` no longer builds the Jellyfin/Navidrome view models or the music-source
lookup; `PlayerActivity` lost the Jellyfin playback-session reporter (start/progress/stop plus its
10-second loop) and the `isJellyfinLaunchSource` guard, which only ever suppressed recently-played
rows for streams this build cannot produce; `PlaybackFavorites` keeps local playlist favorites and
drops the media-server star mirroring (server lookup, refresh throttle, update channel);
`AddToPlaylistViewModel` and its dialog lose the `isJellyfin` mode; `BrowserSortDialogs` loses
`JellyfinSortDialog` and `MusicSortDialog` (the enums they keyed on lived in `MusicModels.kt` and are
gone, and no caller remains); `NetworkStreamingViewModel` loses its Jellyfin artwork fallback, so a
torrent title that TMDB/Wyzie cannot resolve now simply keeps the plain name; `ThumbnailRepository`
loses the Jellyfin image-URL builder and the HTTP fetch that only served it;
`AppDownloadManager` loses the Jellyfin duplicate/completed lookups; `DownloadLocations` loses the
`Jellyfin/` directory helpers; `PlayerViewModel` loses `currentJellyfinVideoSource`, so downloading a
selected quality goes through yt-dlp as before; the settings search index drops the media-server
entries, rows and anchors.

**Database (version 36 → 37).** `MIGRATION_36_37` drops `jellyfin_servers` and `navidrome_servers`.
The three nullable `jellyfinServerId`/`jellyfinItemId`/`jellyfinSeriesName` columns on
`download_items` and their entity fields stay on purpose: downloads made by an older build still
carry values, and dropping them would rewrite the largest table for no visible gain. The historical
migrations that *created* those tables also stay, because they belong to upgrade paths from much
older versions and `MIGRATION_36_37` drops the tables for anyone arriving through them.

**Settings backup/sync.** Every key whose feature left (music source provider, Jellyfin/Navidrome
view and sort keys, the two tab switches, the ten `seerr_*` account keys) is listed in
`RETIRED_PREFERENCE_KEYS` next to `LEGACY_CLIPBOARD_LINK_KEY`, so a backup file written by an older
build cannot restore state nothing reads — including Seerr account data for a login this build has no
way to use.

**CI.** The build now runs `./gradlew testStandardDebugUnitTest` before assembling the APK and turns
failures into annotations. Tests had never run in CI, which is how `LyricsViewportFocusTest` kept
compiling against `lyricsViewportFocusIndex` after PR #19 removed that symbol from every main source
file; the orphaned test is deleted here.

---

## Task C — liquid glass, wallpapers, animated backgrounds, remote control, device sync, hall of fame

Everything in this section was removed together: the five features are wired into the same
appearance, navigation and settings plumbing, and deleting one of them alone would have left the
others reading state nothing writes.

### What left

**Liquid glass (the effect, not the widgets).** The whole backdrop pipeline is gone: `Backdrop` /
`LayerBackdrop` capture, `rememberLiquidGlassBackdrop`, `captureLiquidGlassBackdrop`,
`ProvideLiquidGlassBackdrop`, `LocalKyantPlayerBackdrop`, `LocalPlayerGlassSurfaceActive`,
`GlassSettings` / `collectGlassSettings`, `liquidGlassEffects`, the popup blur (`PopupBlur.kt`),
`PlayerGlassSurface.kt`, `LiquidSlider.kt`, `LiquidToggle.kt`, `VideoGlassBackdrop.kt`, and the
`LiquidGlassPreferencesScreen` with its 18 `liquid_glass_*` preferences. Surfaces that used to sample
the video behind them now paint the material directly: the same shape, the same spring-driven press
response, a translucent gradient fill and a lit rim drawn with `outsideShadow` + `clip` +
`background` + `border`. `LiquidButton`, `LiquidSlider`, `LiquidToggle`, `AdaptiveControlsButton`,
`AdaptiveControlsContainer`, `LiquidPillButton`, `LiquidIconButton` and
`ExpressivePillNavigationBar` all stay, so no control row changes size or position. `AppSlider` and
`AppRangeSlider` are now thin Material 3 wrappers, and `IconSwitch` is a plain `Switch`.

**Wallpapers.** `AppWallpaper` (the host), `WallpaperColorExtractor`, `WallpaperPresets`,
`WallpaperEditorScreen`, `WallpaperHomePreview`, `WallpaperPreferenceCard`, `WallpaperPresetCard` and
`WallpaperScaleMode` are deleted, together with the `custom_wallpaper_*` preferences and
`saveWallpaperCopy`. Screens that asked the wallpaper for a background now use
`MaterialTheme.colorScheme.background` — one solid colour, no layers, no gradients. The player sheet,
the browser top bar, the floating bottom bar, the mini player and the navigation transitions lost
their wallpaper sampling; the seasonal title icon in `BrowserTopBar` (which existed to greet users
over a seasonal wallpaper) is gone with them. The two launcher-icon variants named *Wallpaper* stay:
they are shipped static mipmaps, unrelated to the wallpaper feature.

**Animated backgrounds.** The entire `ui/background/` package (9 renderers: aurora, bokeh, bubbles,
circles, constellation, diwali, fireflies, galaxy, jelly, plasma, wave …) is deleted along with
`BackgroundAnimationPreferencesScreen`, `BackgroundType`, `RandomInterval`, `background_type`,
`background_parallax`, `background_over_wallpaper`, `seasonal_themes`, `random_background_interval`,
`last_random_background*` and the whole `strings_background.xml`. The MPV home-screen widget and the
browser screens no longer mount a background layer.

**Remote control, device sync, hall of fame** were removed in the same pass (see the earlier commit
`98f08bb`): the `remote/` package and `ui/remote/`, `TvInputDispatcher`, `ui/sync/DeviceSyncScreen`
plus six `sync/*` files, and `HallOfFameScreen` with its contributor repository, counter, asset and
DI. The TV *layout* and D-pad focus navigation were deliberately kept — this removes the second
phone driving this one, not the ability to use the app with a TV remote. `SyncSettingsFilter.kt`
survives because the local XML settings export still uses it as its key filter.

### What the app looks like now

- Every screen paints one solid `MaterialTheme.colorScheme.background`; no empty slots, no transparent
  regions where a wallpaper used to show, and no reflow: control geometry, spacing and shapes are the
  values the "liquid glass off, wallpaper off" configuration already used.
- Player sheets, dialogs, dropdowns, combo boxes, bottom sheets and the toast host lost their blur
  argument (`popupBlur?.x ?: fallback` resolved to `fallback`) rather than their layout.
- The navigation bar keeps its haze-based progressive blur and the expressive pill shape; only the
  refraction shader left.
- The seek bar's liquid thumb, the volume/brightness level pills and the player update chips keep
  their size, animation and film colours; they draw them directly instead of sampling the video.

### Preferences safety

33 further keys (18 `liquid_glass_*`, 8 `custom_wallpaper_*`, 7 background/seasonal) joined
`RETIRED_PREFERENCE_KEYS`, so an old backup cannot resurrect a removed feature — including the
glass optics sliders and a stored wallpaper URI pointing at a file this build never reads.

### Renderer note

`shouldUseTextureRendering()` existed only to move the video onto a Compose-recordable `TextureView`
so the glass could sample it. With the effect gone it always returned false, so it is deleted and
`MPVView` pins `setTextureRendering(false)` at init. `PlayerActivity` still tracks the HDR signature
(`hdrScreenOutput` × `hdrScreenMode`) to invalidate frame readiness, and the `MpvSurfaceHost`
recording path stays in place as inert renderer internals — the `io.github.kyant0:backdrop-android`
dependency therefore remains declared, and its open-source attribution row stays in About.

### CI: أول تجميع كامل بعد الحذف (PR #23)

بوابة الصياغة لا ترى أسماءً غير معرَّفة، فمرّت ثلاثة leftover حتى أول `compileStandardDebugKotlin`
حقيقي في GitHub Actions، وكلها صُححت قبل أن ينجو البناء:

| الخطأ | السبب | الإصلاح |
| --- | --- | --- |
| `mergeStandardDebugResources` FAILED | `oss_backdrop_description` فيه فاصلة عليا انجليزية (`player's`) غير هاربة | `48339c7` إعادة صياغة النص بلا فاصلة عليا |
| `Unresolved reference` لأربع كبسولات + `Float.formatSpeed` | المسح حذف مع `PlayerUpdate` جيرانها في الملف نفسه | `340a65b` إعادتها مع فرع مسطّح (ظل + قص + تعبيفة) |
| `plusAssign`/`minusAssign` على `Preference<Set<String>>` | `+=` و`-=` لا يتركان اسم الاستيراد ظاهراً في النص فأزالهما مُنظّف الاستيرادات | `340a65b` استيراد المشغّل لهما |
| `shouldUseTextureRendering` import معلّق | الدالة حُذفت وبقي استيرادها | `340a65b` حذف الاستيراد |
| `compileStandardDebugUnitTestKotlin` FAILED | `BackdropMotionTest` يستورد `ui.background` المحذوفة كلها | `d3abf70` حذف الاختبار |

النتيجة: `Run unit tests` = ok، `Build release APK` = ok، `Verify APK output` = ok، فحوص R8
وتثبيت أصناف اللامبدا = ok. التشغيل `53191311096`، commit `d3abf70`،
الأثر `app-standard-arm64-v8a-release-...` (id 18423240354، 59MB) و`mapping-...` (id 18422712806).

درس تقني: قائمة المفاتيح المحالة للتقاعد صارت 35 مفتاحاً، ومُنظّف الاستيرادات أعمى عن
أسماء الدوال المشغّلة (operators) والتوابع الممدودة المستوردة باسم العائل؛ الفحص الموثوق هو
مقارنة استيرادات كل ملف معدَّل بالنسخة القديمة ثم التحقق لكل اسم محذوف على حدة.

## Task D — جولة تنظيف البقايا (PR #24)

مراجعة كل الـ PRs المدموجة (من #1 حتى #23) ثم مسح الشجرة بحثاً عن كود مات مع الميزة التي
حذفها أحد الـ PRs. المقياس: اسم الرمز لا يظهر في أي مكان من الشجرة (كوتلين + جافا + XML +
Manifest + ProGuard + gradle) — لا «يبدو غير مستخدم».

### حُذف من كوتلين

| العنصر | السبب |
| --- | --- |
| `ui/browser/dialogs/SharedServerDialogs.kt` (659 سطراً) | `SharedAddServerDialog` و`SharedManageServersDialog` بلا مستدعٍ بعد حذف Jellyfin/Seerr/Navidrome (PR #22) |
| 21 ملفاً من `ui/player/visualizer/` + `assets/shaders/visualizer/` (15 ملف GLSL) | طبقات Blob/Galaxy/Cuboid/Particle ومعالجاتها GLSL و`Icosphere`/`TrackballRotation`/`VisualizerInteraction`/`VisualizerTextureView`/`AudioSpectrumAnalyzer`(مع `VisualizerManager`)/`VocalTracker`/`AudioReactiveSmoother`/`GlUtils` — لم يعد يرسمها شيء بعد زوال واجهة مشغّل الموسيقى (PR #19) |
| `AudioFeatures.kt`, `OneUiWaveVisualizer.kt`, `VisualizerPalette.kt`, `VoiceMotion.kt` + أربع وسائط في `Seekbar` (`showWavyVisualizer`, `waveFeatures`, `wavePalette`, `waveSheetOpen`) | التغطية الصوتية التفاعلية لشريط التقدم لم تكن لتُرسم أصلاً: لا شاشة تمرّر `waveFeatures`/`wavePalette` منذ حذف مشغّل الموسيقى، فالشرط `waveSeekbarActive` كان دائماً false. **شكل الشريط المموّج (`useWavySeekbar` + `SeekbarStyle.Wavy`) حركة إجرائية خاصة به ولم تُمس** |
| `VisualizerStyleSheet.kt` + فرع `Sheets.VisualizerStyle` + `enum AudioVisualizerStyle` + `audio_visualizer_style`/`show_audio_visualizer` + `showVisualizerInAudioPlayer`/`toggleAudioVisualizer`/`ToggleDebouncer.kt` | صفّان في الإعدادات (شاشة الصوت + ورقة المشغّل) كانا يكتبان في مفتاح لا يقرأه أحد، والورقة نفسها لا يفتحها أي زر |
| `data/network/ServerUrlUtils.kt`, `utils/device/BackgroundPriority.kt`, `presentation/components/AudioFormatArtworkBadge.kt`, `ui/liquidglass/LiquidButton.kt` | كل ما فيها غير مُشار إليه (`ServerUrlUtils` بدواله الأربع، `runAtLowThreadPriority`، شارة غلاف الصوت، استثناء SMB، `liquidControlBackground` بعد زوال آخر مستهلكيه) |
| `AudiobookSortDialog` (من `BrowserSortDialogs.kt`) | بقايا مكتبة الكتب الصوتية (PR #17) |
| `InteractiveHighlight`, `portraitGlassShadowRoom`, `playerSheetWallpaper`, `drawAppWallpaper`, `rememberSettingsSearchHighlight`, `WhitelistedFolderItem` | رموز مفردة لا يستدعيها أحد (بعضها بقايا الزجاج السائل والصور الخلفية) |
| فهرس البحث في الإعدادات | كانت `SearchablePreference` و`SettingsSearchNavigation` تزالان تدلّان على صف «نمط المؤثر الصوتي» المحذوف |

### أُعيد بعد أن تبيّن أنه حيّ (أخطاء في الفحص الأول)

| ما أُعيد | لماذا هو حيّ |
| --- | --- |
| `SmbRpcDecodeException.kt` | `app/build.gradle.kts` يعيد توجيه بايتكود SMBJ-RPC: كل إشارة إلى `java/rmi/UnmarshalException` (غير الموجود في أندرويد) تُستبدل بـ `app/gyrolet/mpvrx/data/network/client/SmbRpcDecodeException` عبر `ClassRemapper`. حذفه كان يعني `NoClassDefFoundError` في مسارات أخطاء SMB — لا يراه المُجمِّع ولا البحث في `app/src` |
| `object YtdlpOptionsBuilder` + `data class RawYtdlpOption` | يستعملهما `app/src/sideload/java/.../ytdlp/YtdlpManager.kt` (خمس مواضع: `buildRawOptions`، `DEFAULT_USER_AGENT`، `FORMAT`، `integrationRawOptions`) |
| `fun hasV2OnlyMagnet` | يستعمله `app/src/sideload/java/.../torrent/TorrentStreamingEngine.kt:398` |
| نص `entry_torrent_label` | `@string/entry_torrent_label` في `app/src/sideload/AndroidManifest.xml` (تسميات نشاطات الـ torrent aliases) |
| `private val restoredEqualizerBands` في `PlayerViewModel.kt` | لم يكن ميتاً؛ حُذف بخطأ شريحة في السكربت (حذف السطر التالي للمطلوب) وأعاد CI اكتشافه |

**الدرس:** في مشروع متعدد مجموعات المصدر لا يكفي `app/src/main/java`. corpus الفحص يجب أن يكون
`app/src/**` (main + sideload + playstore + ytdlp + test) + كل `AndroidManifest.xml` +
`app/build.gradle.kts` (إعادة توجيه البايتكود وRules) + `proguard-rules.pro`. بعد تصحيح الفحص
صار «الرموز المحذوفة ما زالت referenced» = 0 على الشجرة كلها.

### الموارد

- **292** عنصراً بلا مرجع من `values` (291 نصاً + `diagnostics_playback_decoder_header`)؛ منها بقايا AI وAmbient والكتب الصوتية والخوادم والموسيقى.
- 3 ملفات صور: `drawable/ic_audiobookshelf.xml`، `drawable/ic_audiobookshelf_header.xml`، `mipmap-anydpi-v26/ic_launcher_black_solid.xml`.
- **لم تُحذف** أنماط `Theme.mpvrx.Splash.*` الستة رغم أنها لا تظهر في البحث النصي: `LauncherIconManager` يختارها عبر `R.style.Theme_mpvrx_Splash_*` (النقاط تصبح سفلات)، وهذا خطأ شائع في هذا النوع من المسح.
- نصّان كانا يصفان ميزات محذوفة أُعيدت صياغتهما: `pref_audio_summary` (كان «Ambient mode, visualizer style…») و`playlist_audio_empty_description` (كان يشير إلى تبويب الموسيقى)، وملخّص طبقة ردّ الفعل لم يعد يذكر Lua.

### خطأ كشفه CI في هذه الجولة

أول تشغيل لتنظيف الموارد (`53200714743`) **فشل** في `processStandardDebugResources`: النص
`entry_torrent_label` حُذف لأنه لا يظهر في `app/src/main/AndroidManifest.xml`، لكنه مستعمل في
مانيفست مجموعة مصدر أخرى — `app/src/sideload/AndroidManifest.xml` (خمس مرات: تسميات
نشاطات الـ torrent aliases). أُعيد النص في نفس الفرع، والمحصّل النهائي 292 عنصراً بدل 293.

الدرس المنهجي: corpus الفحص يجب أن يشمل **كل** `app/src/*/AndroidManifest.xml` وكل ملفات
الـ source sets (`sideload`, `playstore`, `ytdlp`, `test`)، لا `main` وحدها. الفحص الصحيح الذي
يُطبق الآن: لكل اسم محذوف، البحث عن الاسم في **كل ملفات المستودع غير التوثيقية** مع مطابقة
النقاط بالسفلات.

### ملفات الجذر والحُزم

حُذف: `SUPPORT.md` (بطلب صريح؛ نصيحته صارت في `CHANGELOG.md` وهذا الملف)، `vercel.json` (يأمر ببناء `website/` المحذوف فيفشل أي ربط Vercel حتماً)، `skills-lock.json` مع `.agents/skills/gh-axi/` (المهارة المطلوب حذفها وملف قفلها)، `.ignore` (يعيد إظهار `.trail/` و`graft/` وهما غير موجودين هنا).

حُدّث: `settings.gradle.kts` (`rootProject.name = "RE-MPVRX"`)، `CITATION.cff` (اسم المشروع والمستودع + مرجع لأعلى mpvRx وحذف كلمات Anime4K/Chromecast/Google Cast/Jellyfin/Navidrome/Subsonic/speech-to-text)، `CITATION.md`، `CODE_OF_CONDUCT.md` (استُبدل رابط SUPPORT.md)، و`fastlane/metadata` (العنوان والوصف القصير والوصف الكامل يعكسان ما يقدّمه هذا الفرع فعلاً).

**README.md تُرك كما هو بطلب صريح**، لذلك بقي فيه رابطان مكسوران إلى `SUPPORT.md` المحذوف وأقسام تسوّق ميزات محذوفة؛ ولهذا أيضاً بقيت كل الأصول التي يشير إليها README (أيقونات `.github/readme/icons/*` ولقطتا `jellyfin.jpg` و`music-player.jpg`) حتى لا تُكسر الصور.

### مفاتيح الإعدادات

أُضيف **115** مفتاحاً إلى `RETIRED_PREFERENCE_KEYS` (المجموع **175** مدخلاً): 37 من AI، 45 من Ambient، 7 من Anime4K (بما فيها `enable_anime4k`)، 3 من Lua والأزرار المخصصة، مفتاح Cast، 20 من مشغّل الموسيقى والكلمات الغنائية وجالب الفنون، مفتاح الكتب الصوتية، وراية ترحيل تخطيط المشغّل. مفتاحا المؤثر الصوتي أُضيفا مع حذف الصفّين أعلاه. المنهج: قورنت كل المفاتيح التي كانت تُقرأ عند أساس الشوكة (`5d6a3e9^`: 686 مفتاحاً) بما يُقرأ الآن (519) فالمفقود لم يعد referenced في الشجرة أُحيل للتقاعد، فلا تُعيد نسخة احتياطية قديمة مفتاحاً لميزة لم تعد موجودة.

### تُرك عمداً (مع السبب)

- **`MpvPcmCapture` + `AudioCaptureSource`** — `PermissionDeniedState` يسأل `MpvPcmCapture.isBuildSupported` ليقرّر هل تطلب الشاشة إذن الميكروفون، فالحذف كان سيغيّر نصّ شاشة الأذونات.
- **`MpvSurfaceHost.videoBackdrop` + تبعية `com.kyant.backdrop`**: المسجّل طبقة الفيديو (`rememberLayerBackdrop`) ما زال يُبنى ويُفرَّغ؛ فصله يعني إعادة تمديد اختيار المُصيّر في ملف العرض، وهو أعلى الملفات خطورة في التشغيل.
- **`PlayerSheetSlot.WALLPAPER`** داخل تشوّه الورقة: بقي الحقل والمسار الداخلي لأن `drawPlayerSheet` يرسمه؛ ما حُذف فقط هو نقطتا الدخول الميتتان (`playerSheetWallpaper` و`drawAppWallpaper`).
- **`object YtdlpSettingsScreen` و`data class CustomThemeEditorScreen`**: مفاتيح تنقّل تُترك لحماية كومة تنقّل محفوظة من إصدار قديم.
- **`scripts/preview-media-badges.mjs`**: أداة QA حقيقية لأصول `media_format_logos` (تُستدعى يدوياً بـ `node`)، لا كود ميت.

### التحقق

بوابة الصياغة `syntax_errors=0` على كل الملفات المعدَّلة، و«استيراد حُذف وما زال مستخدماً» = 0، وكل ملفات `res` تُحلَّل، و0 إشارة إلى مورد غير معرَّف، ولا نوع محذوف ما زال referenced على الشجرة كلها.

CI — ثلاث تشغيلات قبل الأخضر:

| التشغيل | النتيجة | السبب |
| --- | --- | --- |
| `53200714743` | فشل `processStandardDebugResources` | `entry_torrent_label` مستعمل في مانيفست `sideload` |
| `53202306968` | فشل `compileStandardDebugKotlin` | `YtdlpOptionsBuilder`/`RawYtdlpOption`/`hasV2OnlyMagnet` من مجموعة مصدر `sideload`، و`restoredEqualizerBands` حُذف بخطأ شريحة |
| `53203133656` | **نجح بالكامل** | الاختبارات + بناء الـAPK + `Verify APK output` + فحوص R8 وتثبيت اللامبدا = ok |

الأثر: `app-standard-arm64-v8a-release-…` (id **18427855427**) و`mapping-…` (id 18427885327). حجم الـAPK 62,742,603 بايت بعد أن كان 62,871,146 = **−128,543 بايت**. البوابة عمياء عن الأسماء غير المعرَّفة في كوتلين، فالتجميع الحقيقي يحدث في CI.
