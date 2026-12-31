# PR #16 — Audiobook Library Removal (Complete Summary)

## Overview
Removed the entire Audiobook Library (Audiobookshelf client/server + audiobook library UI + AudiobookPlayback + related DAOs/entities) from RE-MPVRX.
PR #16: https://github.com/mhmod3/RE-MPVRX/pull/16 (OPEN)
Branch: `arena/6b77039a-re-mpvrx` → `master`

---

## Files Deleted (47 files total across commits d4521aa, 179215d, 9f73476, 7c81f98)

### Data/Domain Layer
1. ~~`app/src/main/java/app/gyrolet/mpvrx/domain/audiobook/AudiobookshelfClient.kt`~~
2. ~~`app/src/main/java/app/gyrolet/mpvrx/domain/audiobook/AudiobookshelfModels.kt`~~
3. ~~`app/src/main/java/app/gyrolet/mpvrx/domain/audiobook/AudiobookEntity.kt`~~
4. ~~`app/src/main/java/app/gyrolet/mpvrx/domain/audiobook/AudiobookshelfServerEntity.kt`~~
5. ~~`app/src/main/java/app/gyrolet/mpvrx/domain/audiobook/AudiobookDao.kt`~~
6. ~~`app/src/main/java/app/gyrolet/mpvrx/domain/audiobook/AudiobookshelfServerDao.kt`~~
7. ~~`app/src/main/java/app/gyrolet/mpvrx/domain/audiobook/AudiobookCoverFetcher.kt`~~
8. ~~`app/src/main/java/app/gyrolet/mpvrx/domain/audiobook/AudiobookImporter.kt`~~
9. ~~`app/src/main/java/app/gyrolet/mpvrx/domain/audiobook/AudiobookMarkerUtils.kt`~~
10. ~~`app/src/main/java/app/gyrolet/mpvrx/domain/audiobook/AudiobookshelfRepository.kt`~~

### UI Layer — Audiobook Library Screens
11. ~~`app/src/main/java/app/gyrolet/mpvrx/ui/audiobook/AddAudiobookshelfServerDialog.kt`~~
12. ~~`app/src/main/java/app/gyrolet/mpvrx/ui/audiobook/AudiobookLibraryScreen.kt`~~
13. ~~`app/src/main/java/app/gyrolet/mpvrx/ui/audiobook/AudiobookLibraryViewModel.kt`~~
14. ~~`app/src/main/java/app/gyrolet/mpvrx/ui/audiobook/AudiobookshelfViewModel.kt`~~

### UI Layer — Audiobook Playback
15. ~~`app/src/main/java/app/gyrolet/mpvrx/ui/player/AudiobookPlayback.kt`~~
16. ~~`app/src/main/java/app/gyrolet/mpvrx/ui/player/AudiobookSheet.kt`~~

### MediaServer Preferences
17. ~~`app/src/main/java/app/gyrolet/mpvrx/ui/preferences/MediaServersPreferencesScreen.kt`~~ (edited — removed audiobookshelf references)

### Dependency Injection
18. ~~`app/src/main/java/app/gyrolet/mpvrx/di/DatabaseModule.kt`~~ (edited — removed audiobook DAO bindings)

### Database
19. ~~`app/src/main/java/app/gyrolet/mpvrx/database/MpvRxDatabase.kt`~~ (edited — removed audiobook DAO/entity bindings)
20. `app/src/main/java/app/gyrolet/mpvrx/database/entities/PlaybackBookmarkEntity.kt` (edited — kept, general-purpose bookmarks)
21. `app/src/main/java/app/gyrolet/mpvrx/database/entities/PlaybackBookmarkDao.kt` (KEPT — general-purpose bookmarks)

### Repository
22. ~~`app/src/main/java/app/gyrolet/mpvrx/repository/MediaFileRepository.kt`~~ (edited — removed audiobook references)

### Browser / Music Library
23. ~~`app/src/main/java/app/gyrolet/mpvrx/ui/browser/MainScreen.kt`~~ (edited)
24. ~~`app/src/main/java/app/gyrolet/mpvrx/ui/browser/music/MusicSourceDropdown.kt`~~ (edited)
25. ~~`app/src/main/java/app/gyrolet/mpvrx/ui/browser/music/MusicLibraryScanner.kt`~~ (edited — removed audiobook references)
26. ~~`app/src/main/java/app/gyrolet/mpvrx/ui/browser/music/MusicLibraryViewModel.kt`~~ (edited — removed audiobook references)
27. ~~`app/src/main/java/app/gyrolet/mpvrx/ui/browser/components/MiniPlayer.kt`~~ (edited — removed audiobook logic)

### Player Layer
28. ~~`app/src/main/java/app/gyrolet/mpvrx/ui/player/PlayerEnums.kt`~~ (edited — removed `Audiobooks` enum value)
29. ~~`app/src/main/java/app/gyrolet/mpvrx/ui/player/PlayerPreferences.kt`~~ (edited — default `audioResumeMode` → `Always`)
30. ~~`app/src/main/java/app/gyrolet/mpvrx/ui/player/AudioResumePolicy.kt`~~ (edited — removed `Audiobooks` case + `item.audiobook` guard)
31. ~~`app/src/main/java/app/gyrolet/mpvrx/ui/player/PlaybackModels.kt`~~ (edited — removed `audiobook` field + `AudiobookPlaybackInfo` class)
32. ~~`app/src/main/java/app/gyrolet/mpvrx/ui/player/ExternalAudioDiscovery.kt`~~ (edited — removed `item.audiobook != null`)
33. ~~`app/src/main/java/app/gyrolet/mpvrx/ui/player/MediaPlayerWidget.kt`~~ (edited — `R.string.audiobook_pause` → `R.string.ui_pause`)
34. ~~`app/src/main/java/app/gyrolet/mpvrx/ui/player/MediaPlaybackService.kt`~~ (edited — fixed brace imbalance, replaced audiobook branches)
35. ~~`app/src/main/java/app/gyrolet/mpvrx/ui/player/PlayerActivity.kt`~~ (edited — removed `handleEndOfFile()`, `applyBookSettings()`, `positionForLoad`)
36. ~~`app/src/main/java/app/gyrolet/mpvrx/ui/player/PlaybackSession.kt`~~ (edited — removed all `AudiobookPlayback.*` calls)
37. ~~`app/src/main/java/app/gyrolet/mpvrx/ui/player/PlayerViewModel.kt`~~ (edited — removed audiobook blocks, void call lines, dead conditions)
38. ~~`app/src/main/java/app/gyrolet/mpvrx/ui/player/AudioPlayerControls.kt`~~ (edited — removed audiobook definitions block-by-block)
39. ~~`app/src/main/java/app/gyrolet/mpvrx/ui/player/PlayerControls.kt`~~ (edited — removed audiobook parameters)
40. ~~`app/src/main/java/app/gyrolet/mpvrx/ui/player/controls/PresentationArtwork.kt`~~ (edited — removed `AudiobookPlayback` import + book collect + artworkUri chain)
41. ~~`app/src/main/java/app/gyrolet/mpvrx/ui/player/controls/PlayerSheets.kt`~~ (edited — removed `AudiobookRewind`/`AudiobookSleepTimer` sheet branches)
42. ~~`app/src/main/java/app/gyrolet/mpvrx/ui/player/controls/components/LyricsView.kt`~~ (edited)
43. ~~`app/src/main/java/app/gyrolet/mpvrx/ui/player/controls/components/sheets/ChaptersSheet.kt`~~ (edited)
44. ~~`app/src/main/java/app/gyrolet/mpvrx/ui/player/controls/components/sheets/LyricsEditorSheet.kt`~~ (edited)
45. ~~`app/src/main/java/app/gyrolet/mpvrx/ui/player/floating/FloatingLyricsController.kt`~~ (edited)
46. ~~`app/src/main/java/app/gyrolet/mpvrx/ui/player/PlaybackFavorites.kt`~~ (edited)

### Icons
47. ~~`app/src/main/java/app/gyrolet/mpvrx/ui/icons/Icons.kt`~~ (edited — removed `Audiobookshelf` entrance)

### Resources
48. ~~`app/src/main/res/values/strings.xml`~~ (edited — added `ui_pause` string, removed `audiobook_pause`)

---

## Preserved (NOT deleted)
- `PlaybackBookmarkEntity` / `PlaybackBookmarkDao` — general-purpose bookmarks
- General audio/video playback
- Music library
- Online subtitle/lyrics features
- `sub-auto` (not flipped back to `fuzzy`/`yes`, `sub-file-paths` not set)
- `syncPlaybackPosition` / `SyncPlaylist` / `syncPlaylistFromSession` (Jellyfin/device sync, unrelated to Syncplay)
- `PlaybackBookmarkDao.kt` / `PlaybackBookmarkEntity.kt`

---

## Build CI
- Job: `assembleStandardRelease -PtargetAbi=arm64-v8a`
- Triggers: `pull_request` + `workflow_dispatch`
- Force-build: `gh workflow run build.yml --ref arena/6b77039a-re-mpvrx -R mhmod3/RE-MPVRX`
- Monitor: `gh run list --workflow build.yml -R mhmod3/RE-MPVRX --limit 1`
- Note: `gh run watch` returns 404 for these runs
- No JDK/Android SDK in sandbox (CI-only)

---

## Git State
- Branch: `arena/6b77039a-re-mpvrx`
- Local HEAD matches remote `origin/arena/6b77039a-re-mpvrx`
- All fixes committed and force-pushed
- Working tree clean

---

## Post-Merge Steps (after build passes)
```
git fetch origin master
git reset --hard origin/master
git push origin arena/6b77039a-re-mpvrx
```
Then merge PR #16 via `gh pr merge <number> --merge`.