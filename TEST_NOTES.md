# Phone test notes (all agents, 28 Dec 2026)

One line per check. Tick only after you see it on the phone.

## Library sync (Fixer, feature 6)
- [ ] Settings > Data > Sync: configure a WebDAV or Google Drive server. Tap "Sync now". The library syncs without a crash.
- [ ] After sync, entries, categories, history and tracking match the other device.

## Related manga suggestions (Quill, item 7)
- [ ] Open a manga from a source with related support. The detail screen shows a "Suggestions" row under the description while loading (spinner).
- [ ] Tap a card in the row: the manga detail screen opens.
- [ ] Tap the "Suggestions" title or arrow: the suggestions screen opens with groups and a grid.
- [ ] Settings > Browse > Suggestions: turn "Show source suggestions" off. The row and overflow action do not show.

## Recommendations (Quill, item 8)
- [ ] Open a manga from a catalogue source. The top bar overflow menu has "Recommendations".
- [ ] Tap it. The screen opens with groups (AniList, MangaUpdates, MyAnimeList). Tap a group header to open the full list screen.
- [ ] Tap a card: the manga detail opens (or the tracker page in a web view).

## Reader autoscroll (Quill, item 22)
- [ ] In a reader chapter, tap the reader menu, then the Play button in the bottom bar. Pages scroll on their own; the button shows Pause. Tap Pause to stop.
- [ ] Reader settings > Reading mode tab: "Interval in seconds" field shows 3.0. Set 5 and autoscroll waits 5 seconds. Clear or 0: "Invalid frequency" shows and the old interval stays.
- [ ] Webtoon mode: "Smooth Auto Scroll" on glides; off jumps one screen.

## Discord Rich Presence (Courier, feature 2)
- [ ] Settings > Connections: the entry opens and shows the switches.
- [ ] Tap "+", log in to Discord. The account appears with avatar and "Active Account".
- [ ] Turn Rich Presence on. On a PC with Discord open, the profile shows Foxikku and the current screen.
- [ ] Open Library, Updates, History, Browse, More: the profile text changes for each tab.
- [ ] Open a WebView page: Discord shows the web view, then returns to the tab text after close.
- [ ] Play an episode: the profile shows the episode and cover; returns to the last screen when you close the player.
- [ ] Turn the switch off: the Foxikku notification disappears and the profile stops.

## Progress banner (Courier, item 10)
- [ ] Start a library update. The top banner shows "Updating library" with a percent.
- [ ] Restore a backup. The top banner shows "Restoring backup" while it runs.
- [ ] Settings > Data/Library: the three "Show ... progress banner" switches exist and turn the banners off.

## Saved searches and Feed (Fixer, item 5)
- [ ] Browse a source, save a search. The saved search appears in the Feed tab.
- [ ] Open the Feed tab: saved-search chips show entries. Tap a chip to open the search.
- [ ] Delete a saved search: it disappears from the Feed.

## Cast (Courier, feature 3)
- [ ] Open the player, tap the cast icon top-right. The device list opens. Cast an http(s) stream to a Chromecast. Torrent or local files are skipped (no crash).

## Later beta check ports (Quill, 28 Dec 2026)
- [ ] Settings > Downloads: the switch "Skip broken external tracks" exists. With it on, download an episode whose subtitle or audio track link is broken: the episode downloads without that track and does not fail.
- [ ] Settings > Player > Subtitles: the switch "Include system fonts" exists. Turn it on, open a video, open the subtitle typography card and the font list: system font names such as Roboto or Noto Sans show and a picked font applies to subtitles.
- [ ] Turn the switch off: the font list changes without reopening the player.
- [ ] Reader: open a chapter with a page whose cached image is broken (error plus Retry shows). Tap Retry: the page downloads again and shows. The same for a page that failed to download.
- [ ] Settings > Reader: the switch "Skip queue on retry" exists and is on by default. With it on, a chapter with several pages still downloading: tap Retry on a failed page and the page starts downloading at once, without waiting for the pages ahead in the queue. With it off, the retry waits its turn in the queue.
- [ ] Restore a backup where an entry is in the library on one side only: after restore, the date added is the one from the side that had it in the library.
- [ ] Settings > Data > Export library list: an earlier .csv file can be picked (not greyed out) and is replaced by the new export. With full storage the export fails and the old file is still there, not empty.
- [ ] Browse a source: the request User-Agent is Chrome with the installed WebView version (149 or higher), not Firefox.
- [ ] Simkl tracker: refresh a Simkl entry. The last watched time comes from Simkl after the fix.

## Bug fixes and WebView client hints (Quill, 28 Dec 2026)
- [ ] Manga detail > three-dot menu > Edit info on a phone: all seven status chips (Default, Ongoing, Completed, Licensed, Publishing finished, Cancelled, On hiatus) show and can be tapped. The last chips wrap to a second line instead of being cut off.
- [ ] Manga Upcoming screen, tap the star ("To be updated"): the calendar dots match the dates of that list, and a tap on a day scrolls to the same date in that list. With no manga to be updated, the loading spinner stops and the screen does not stay on the loader.
- [ ] Sources screen: pick a new category tab, open Source categories and rename or delete that category (or delete the last category), go back: the tab is gone and "All" is selected. A tab with no sources shows the empty message and the tabs stay, so you can switch back.
- [ ] Player: open the subtitle typography card and its font list. Open Settings > Player > Subtitles, turn "Include system fonts" on and off, go back to the typography card: the font list changes without closing the player.
- [ ] WebView screen (source "Open in web view" or a WebViewActivity link): open a page that shows client hints (for example browserleaks.com/client-hints). Sec-CH-UA shows "Google Chrome" and "Chromium" with the same major version as the User-Agent, not "Android WebView".
- [ ] WebView screen with a Firefox User-Agent (a source whose headers set one): the client hints do not name Chromium or Google Chrome.
- [ ] Source behind a Cloudflare challenge: the WebView still solves the challenge, and its client hints match its User-Agent (not "Android WebView").

## Later beta check ports (Fixer, 28 Dec 2026)
- [ ] Settings > Data and storage > Sync with private settings OFF. Make a backup and open it with a proto viewer: there is no `connection_webdav_password` and no `connection_sync_client_api_key` under a plain key, and no private copy of either.
- [ ] Sync once with private settings OFF: the data on the WebDAV folder or the SyncYomi server has no secret under the plain keys either.
- [ ] Turn private settings ON and sync: both secrets are in the backup and in the sync data, under the private keys.
- [ ] SyncYomi with a wrong host: the sync reports an error and the last sync time in the settings does not change.
- [ ] Change only the WebDAV URL, then restore a backup that has no password: the old password is cleared, so it is not sent to the new server.
- [ ] Two devices that sync: remove a manga from the library on device A, sync A, sync B. The manga leaves the library on B too. The same for an anime.
- [ ] Turn off "Chapters" in the sync settings, sync: the read state on this device is not replaced by the remote one.
- [ ] Kill the app during a restore and sync again: no entry stays stuck.
- [ ] Open a source behind Cloudflare with the default Firefox user agent: the challenge page opens and the source loads, or one more try with an Android user agent solves it.
- [ ] A site that redirects to another host before the challenge: the WebView shows the challenged host and the source loads.
- [ ] Solve a challenge in the WebView screen, then open the source at once: it loads without a second WebView.
- [ ] A challenge that cannot be solved: the request fails with the "cannot bypass" message instead of hanging, and no second WebView opens for the same host while one is solving.
- [ ] No crash when the WebView renderer dies during a solve: only that request fails.

## JVM unit tests and bug fixes (Fixer, 28 Dec 2026)
Tests run on the computer, no phone. `:domain:testDebugUnitTest` passed (79 tests, 8 new) and `:app:testDebugUnitTest` passed (77 tests, 71 new); `spotlessCheck` passed for the whole repo (online, build lock held). Setup: the existing JUnit 5 + MockK + kotest JVM tests in `app` and `domain`; the project has no Robolectric, and no build file change was needed. Test helpers: `FakePreferenceStore`, `FakeMangaDatabaseHandler`, `LocalHttpServer` (loopback HTTP, no new dependency).
- Saved searches and Feed: saved search and feed insert run in one open transaction and return the new id; an existing row is reused; a different query or global flag inserts a new row; feed reorder and partial updates work.
- Feed limit: the limit is reached at 20 feeds, not 21 (bug fixed).
- Library sync: WebDAV failed upload (412 or 500) returns null and keeps the etag; SyncYomi conflict returns null; a SyncYomi error is shown once; merge drops remote plain and obsolete secrets without private settings and moves them to private keys with private settings; a newer remote favorite change wins over a higher local version; parts not synced are dropped; remote removal unfavorites local entries; restore options follow the sync settings.
- Secrets in backups and restore: legacy plain secrets move to private keys, obsolete keys are dropped, a filled private value wins over a plain one, an empty private value is replaced; the app backup keeps secrets out without private settings; a replaced WebDAV URL or username or SyncYomi host clears the secret under its private key (bug fixed: it deleted the old plain key).
- Custom manga info: set/get/getAll, empty set removes, reset removes; the mapper applies edited values over the source values and keeps the og values; the backup keeps source values in the usual fields and edits in the custom fields, and restore reads them back.
- Source categories: create, set, rename, delete, manga and anime kept apart, subscribe sorting, enabled sources show and refresh the category.
- Lewd filter: adult tags, lewd source names, the E-Hentai/NHentai Non-H rule including E-Hentai language extensions by source name (bug fixed), old source ids, filter default off.
- Not covered by these JVM tests: Android UI and real WebDAV/SyncYomi servers (the next section has the sync, backup and mapper tests added later). The phone checks above stay open.

## JVM test gaps closed (Fixer, 28 Dec 2026)

The 25 new JVM tests in `app/src/test` run without a device. `:app:testDebugUnitTest` has 102 tests and all pass. Whole-repo `spotlessCheck` is green.

- `SyncManagerTest` (6): full `syncData()` with a fake preference store, fake database handlers and a local WebDAV HTTP server. Covers the four `resetIsSyncing` calls, the backup options passed to the creator, the restore file write and decode, the restore options from the sync settings, chapters/tracking/history dropped when off, remote private source preferences dropped without private settings, remote removals unfavorite local entries, first sync, empty remote, no changed favorites, failed upload and the progress callback.
- `BackupCreatorTest` (5): gzip output decoded with the real `BackupDecoder`, all backup options on and off, library entries off, auto backup file creation and timestamp, file delete and rethrow on a write error.
- `BackupDecoderTest` (7): gzip, plain and legacy backups, categories, JSON rejection, unknown bytes and gzip with unknown data.
- `BackupRestorerTest` (3): restore options gate every restorer, categories are passed only when on, no categories are passed when off.
- `MangaMapperInjektTest` (1): `MangaMapper.mapManga` reads custom manga info through the Injekt-wired repository.
- `SyncBackupSecretsTest` (+3): full `restoreAppPreferences` keeps the old WebDAV password when the backup is from the same server, clears it when the URL changes, and stores a legacy backup password for the same server.
- Test seams added: `SyncManager` takes the notifier, protobuf, local backup provider and restore starter; `BackupCreator` takes the validator and the `UniFile` lookup; `BackupRestorer` takes the decoder; `PreferenceRestorer.restoreAppPreferences` is internal.
- Sync progress banner (item 10, Courier request): `SyncDataJob` now starts and stops `SyncStatus`, `SyncManager.syncData` reports progress, and `SyncDataJob.stop` clears the banner.
- Not covered by these JVM tests: the Android jobs and workers on a device, real WebDAV/SyncYomi servers, the `SyncDataJob` worker with WorkManager, and the auto backup old-file trimming.
- Phone check: start a manual library sync with the syncing progress banner setting on: the in-app banner shows during the sync and goes away when the sync ends or is stopped.

## Notes
- Items 16 (dock Read/Resume) and 21 (fast browsing) are parked. Andrea must define them.
- Discord uses Anikku's application id for now; Andrea decides whether to register a Foxikku one.
- Nothing was pushed and no release was made.

## 18. Review defects fixed (Fixer, 28 Dec 2026)

`build.ps1 :app:testDebugUnitTest spotlessCheck` (Fixer Home/tests-28dec-12.log): BUILD SUCCESSFUL, 117 app tests passed, 0 failed, whole-repo `spotlessCheck` green online. No phone run; no push.

- Custom manga info read path: `libraryView.sq` and all full-row queries in `mangas.sq` LEFT JOIN `custom_manga_info` and select its columns; generated `libraryView` and manga query listeners include `custom_manga_info`, so edits/resets re-emit the library and detail flows. `MangaMapper.mapManga`/`mapLibraryManga` read the custom columns of the same query row (genre JSON decoded, invalid genre falls back to the source), with no repository cache or Injekt lookup. Tests: `MangaMapperCustomInfoTest` now has 6 tests (query-row mapper, invalid genre, library mapper, apply helpers); `MangaMapperInjektTest` was removed because the mapper no longer needs Injekt. Quill note: no screen re-read needed; `MangaScreenModel.refreshCustomMangaState` workaround may be removed by Quill.
- Saved-search filters: ported `FilterSerializer` for manga `Filter` types into `app/src/main/java/eu/kanade/tachiyomi/data/source/manga/FilterSerializer.kt`, added `SavedSearchFilters.encode/decode`; `BrowseMangaSourceScreenModel.saveSearch` now writes `filtersJson` from the active filters, `onSavedSearch` restores them, and `FeedScreenModel.getFilterList` decodes them instead of the stub. The repository already stored `filtersJson`; tests now cover a non-null value and mapper mapping. Tests: `SavedSearchFiltersTest` (3). Quill request: Feed saved-search click needs `savedSearchId` routing in `BrowseMangaSourceScreen`.
- Sync triggers: added `SyncTriggers` (`onChapterSeen`, `onChapterOpen`, `onAppStart`, `onAppResume`, each checks sync enabled and its switch) and wired chapter seen in the domain `SetReadStatus` mark-read path. Tests: `SyncTriggersTest` (3). Quill requests: call `SyncTriggers.onAppStart/onAppResume` from `App.kt` and `onChapterOpen/onChapterSeen` from `ReaderViewModel` (app lifecycle and reader hooks are Quill lane).
- Restore custom manga info: `MangaRestorer` now calls internal `restoreCustomMangaInfo`, which sets the backup edit or resets the local edit when the backup has no custom info. Tests: `MangaCustomInfoBackupTest` +2 (local edit deleted when absent from backup; backup edit restored).
- Sync with Entries off: `SyncManager.syncData` only treats an empty remote entry list as an error when `libraryEntries` is on; other synced settings can complete. Test: `SyncManagerTest` +1 (Entries off, empty remote library, success and timestamp updated); existing Entries-on empty remote error test stays green.
- Courier items fixed in data layer: `BackupRestorer.restoreFromFile` sets `animeSourceMapping` from `backupAnimeSources`; `AnimeRestorer.copyFrom` uses `restoredDateAdded(base: Anime, newer: Anime)`. Tests: `BackupRestorerTest` +1 (anime restore error log uses the anime source name), `RestoredDateAddedTest` (2, manga and anime guards). Courier notified in `.agents/courier.md`.
- Left for Quill (not edited): `App.kt` app start/resume hooks, `ReaderViewModel` chapter open/seen hooks, and Feed saved-search click routing in `BrowseMangaSourceScreen`. Also in `Quill Home/FEATURE_GAP.md` and `.agents/quill.md`. Phone checks remain open.

## MangaDex browse crash, sync triggers, saved searches, player and reader fixes (Quill, 28 Dec 2026)

Not run on a phone. `:app:compileReleaseKotlin` online GREEN (`Quill Home/build-check35.log`, `build-check36.log` after the App.kt change); `:app:spotlessKotlinCheck` GREEN (`Quill Home/spotless-check39.log`); whole-repo `spotlessCheck` GREEN (`Quill Home/spotless-check40.log`).

- [ ] **MangaDex browse crash (re-test).** Fresh install, finish onboarding, add Keiyoushi, install MangaDex, then open Browse > Manga Sources > MangaDex for the first time in the session. The screen must open without "Whoops!". Repeat with the first open of another just-installed source (manga and anime), and with Browse > Anime Sources, since they use the same preference state.
- [ ] After that cold open works: open the display-mode menu in the browse toolbar and pick another layout. The grid changes and the choice stays after a restart (all `asState` preferences go through the fixed `PreferenceMutableState`).
- [ ] **Sync triggers.** Settings > Sync: turn on a trigger, for example "Sync on chapter open" or "Sync on app resume". Open a chapter: a sync starts. Read a chapter to the last page: with "Sync on chapter seen" on, a sync starts. Start the app cold or bring it to the foreground: "Sync on app start" / "Sync on app resume" starts a sync. With the switch off, nothing starts.
- [ ] **Feed saved search.** Open the Feed tab, tap a saved search feed entry: the source opens with the saved search query and filters applied (the chip is selected, the toolbar shows the query, the filter count is not zero).
- [ ] **Saved search chip delete.** In a source browse screen, long-press a saved search chip: the delete dialog opens. Tap (short press) still applies the search. Cancel and delete both work.
- [ ] **Settings > Player crash.** Open Settings > Player, go Home (do not press back), and kill the app process (for example with `adb shell am kill app.foxikku` while the app is not in front, then reopen). No BadParcelableException; the app reopens.
- [ ] **Autoscroll interval.** Reader settings, type "15" in the autoscroll interval field: the field keeps "15" while you type, and the value is saved when you tap Done or leave the field. Reopen the settings: the field shows 15.
- [ ] **Player audio selection.** Play an episode with an external audio track. Open the Audio sheet: the selected audio track row shows selected (radio on, bold italic), and tapping an external audio track marks it selected.

## Progress banner switches (Quill, 28 Dec 2026)

Not run on a phone. `:app:compileReleaseKotlin` online GREEN (`Quill Home/build-check37.log`); whole-repo `spotlessCheck` GREEN (`Quill Home/spotless-check41.log`). Commit `9fb32bc4b`.

- [ ] Settings > Data > Backup: the switch "Show restoring progress banner" exists and is on by default. Turn it off, start a backup restore: no restoring banner shows. Turn it on: the banner shows during the restore.
- [ ] Settings > Data > Sync: the switch "Show syncing progress banner" exists and is on by default. With it off, a sync shows no banner; with it on, the banner shows during the sync.
- [ ] Settings > Library > Library update: the switch "Show updating progress banner" exists and is on by default. With it off, a library update shows no banner; with it on, the banner shows during the update.

## 19. WebDAV ETag quotes and saved-search/feed backup (Fixer, 28 Dec 2026)

- Log: `Fixer Home/tests-28dec-17.log`; `build.ps1 :app:testDebugUnitTest spotlessCheck` BUILD SUCCESSFUL, 124 app tests passed, 0 failed, whole-repo `spotlessCheck` green online. No phone run; no push.
- WebDAV ETag: `WebDavSyncService` no longer strips the quotes from the `ETag` response header. The stored value is sent verbatim in `If-None-Match` and `If-Match`. `SyncServicesTest` now expects quoted ETags, and a new strict local HTTP server test rejects unquoted conditional headers with 412 and expects the quoted ones: first sync pulls with `"strict-v0"` and pushes with `"strict-v1"`, second sync gets 304 with `"strict-upload-1"` and pushes with `"strict-upload-1"`, then stores `"strict-upload-2"`.
- Saved searches and feeds in backup/restore: ported `BackupSavedSearch` (proto 600) and `BackupFeed` (proto 610), creators and restorers, like Anikku. They are gated by the existing `options.libraryEntries` option, so no new backup/restore option is needed. The restorers run in one transaction, skip rows already present, and a feed reuses or creates its saved search once.
- Sync merges saved searches and feeds without duplicates; `SyncManager` restores them and treats a change of only these lists as a remote change. Tests: `SavedSearchBackupTest` (3), plus new cases in `BackupCreatorTest`, `BackupRestorerTest`, `BackupDecoderTest` and `SyncServiceMergeTest`.
- Quill request (not edited here): the saved-search chip long-press delete was fixed by Quill in `6ac6ed7ea`. Optional UI follow-up: a dedicated restore/backup toggle for saved searches and feeds if Library entries is too broad.

## Self-review fixes on today's Quill commits (28 Dec 2026)

Not run on a phone. `:app:compileReleaseKotlin` online GREEN (`Quill Home/build-check38.log`); whole-repo `spotlessCheck` GREEN (`Quill Home/spotless-check42.log`).

- [ ] Settings > Player: open it, go Home, kill the app process, reopen the app and go back to Settings > Player. The list shows and no crash (follow-up to the crash fix: `d10a45aca`).
- [ ] Sync on chapter seen: with the trigger on, read a chapter to the last page (one sync starts). Open the same read chapter again and jump to the last page: no new sync starts (`188aaa427`).
- [ ] Saved search chips: a short tap still applies the search and a long press still opens the delete dialog (`cd4aa9650`). With TalkBack on, each chip is one node that reads the search name (not two).
- [ ] Reader settings: type "15" in the autoscroll interval field and leave the screen with the Back button without pressing Done. Reopen the settings: the field shows 15 (`2bd1a91aa`).

## Defect hunt on items 13, 14, 9, 18, 12, 8 and reader autoscroll (Quill, 28 Dec 2026)

Not run on a phone. `:app:compileReleaseKotlin` online GREEN (`Quill Home/build-check39.log`); whole-repo `spotlessCheck` GREEN (`Quill Home/spotless-check43.log`). Two defects found and fixed, each with its own commit.

- [ ] **Upcoming "To be updated" with a completed entry (follow-up to the fix `33fbcf663`).** Settings > Library > Library update: turn OFF the "Completed" update restriction. In the library, mark a manga as Completed and set its update strategy to Always update. Open Upcoming and turn on "To be updated": the completed manga sits under a date header for its next update date (not under the header of the previous entry), and each header count matches the entries below it. With the "Completed" restriction ON (default) the entry is not in that list at all.
- [ ] **Recommendations for one source (follow-up to the fix `9dbdb546c`).** Open a manga > Recommendations, tap a source group (for example AniList) to open the per-source list: it shows the entries. If the list has no entries it shows "No results found" instead of an empty grid. With a recommendation group that no longer exists (not reproducible on demand; the model now marks it not found) the screen shows "No results found" instead of a spinner that never stops.
- Checked and found clean, no change: item 13 source categories (`SourceCategoryScreen`/`ScreenModel`/tabs/dialog, edit-categories icon on both source screens, category reset on rename/delete), item 14 toolbar toggle and loading/empty handling (`toggleUpdatingMangas`), item 9 Edit info save/reset/refresh paths and `EditMangaDialog`, item 18 `cleanTitles()` and the library toolbar action, item 12 lewd row in the library filter dialog, reader autoscroll button and loop (`enableFoxAutoScroll`, `BottomReaderBar`, `ReaderAppBars`, R2L pager and webtoon scroll).
- `BrowseRecommendsScreenModel`: returned with `recSource == null` when `getManga.await(mangaId)` was null or the source class name was not in `createSources()`, so the screen showed a `CircularProgressIndicator` forever. It now sets `State.notFound`, and the screen shows `EmptyScreen` ("No results found") for that state and for a pager that loads zero items.
- `UpcomingMangaScreenModel`: `updatingMangas()` lets a COMPLETED manga with ALWAYS_UPDATE through when the `ENTRY_NON_COMPLETED` restriction is off, and `Manga.expectedNextUpdate` is null for COMPLETED. `toUpcomingMangaUIModels()` emitted no header for it, counted it into the previous header and showed it under the previous date. `toUpcomingMangaUIModels(dateOf)` now takes a date selector and the updating list falls back to `nextUpdate` when `expectedNextUpdate` is null.
- `SyncDataJob.startNow` unique work name note: Fixer's file, not touched (Andrea passes it to Fixer).

## Defect hunt on downloads, reader navigation, library and upgrade path (Quill, 29 Dec 2026)

Not run on a phone. `:app:compileReleaseKotlin` online GREEN (`Quill Home/build-check40.log`); whole-repo `spotlessCheck` GREEN (`Quill Home/spotless-check44.log`). One defect found and fixed, commit `4c911ed07`.

- [ ] **Panorama display mode in anime (follow-up to the fix `4c911ed07`).** Library, manga: open the filter sheet > Display > pick "Comfortable grid (panorama)". Open the anime library: the Display chips show the panorama chip selected and the anime library uses the wide panorama covers. Open Browse > Anime source: the display-mode menu shows "Comfortable grid (panorama)" checked and the anime grid uses the panorama covers. Pick another mode in anime: the manga library and manga browse follow the same mode (the preference is shared).
- Found: the display mode preference is shared by manga and anime (`pref_display_mode_library`, `pref_display_mode_catalogue`), but `LibraryDisplayMode.ComfortableGridPanorama` was only offered in the manga library Display chips and the manga browse menu. After the user picked panorama in manga, the anime library Display chips and the anime browse display-mode menu showed no selected option, and the anime grids showed a plain comfortable grid. Fix: panorama chip in `AnimeLibrarySettingsDialog`, panorama entry in `BrowseAnimeSourceToolbar`, and `usePanoramaCover` passed through `AnimeLibraryPager`/`AnimeLibraryComfortableGrid` and `BrowseAnimeSourceScreen`/`BrowseAnimeSourceComfortableGrid`.
- Checked and found clean, no change: downloads (download queue screen and model, queue pause/resume/cancel/clear, chapter download/delete actions in `MangaScreenModel`, download badge, error indicator and retry path through `MangaDownloader.start()`), reader chapter navigation (next/previous chapter buttons in `ChapterNavigator` and `ReaderActivity`, `loadNextChapter`/`loadPreviousChapter`, reading mode switch in `setMangaReadingMode`, returning to the manga screen and library), library sorting/filtering/search/selection (`applyFilters`/`applySort` with the 13-flow preferences combine, lewd filter row, `matches` search, long-press selection actions, `MangaLibrarySort` serializers), upgrade path (see below).
- Upgrade path checked: `Migrator` with Foxikku version codes ~83xx runs only `Migration.ALWAYS` migrations; Fixer's `DiscordAccountsPrivateKeyMigration` returns false when the old key is not set, so no changelog dialog appears without a real migration; `37.sqm` (schema 38) recreates `libraryView`; `35.sqm` creates `custom_manga_info`; all new preference keys (`pref_filter_library_lewd`, the three banner switches, `eh_util_autoscroll_interval`, `smooth_auto_scroll`, `eh_reader_instant_retry`) have safe defaults when missing; the three banner switches are app-state keys (on by default, not backed up), same as other app-state preferences.

## 20. Upgrade migration for libraryView and sync trigger fix (Fixer, 29 Dec 2026)

- Log: `Fixer Home/tests-28dec-21.log`; `build.ps1 :app:testDebugUnitTest spotlessCheck` BUILD SUCCESSFUL, 127 app tests passed, 0 failed, whole-repo `spotlessCheck` green online. No phone run; no push.
- Upgrade bug (Courier report): `libraryView` gained `custom_manga_info` columns without a migration, so a database upgraded from 0.8.0 failed with `no such column: libraryView.custom_title` and the manga library spun forever. Added `37.sqm` (drops and recreates `libraryView` with the custom columns; schema version is now 38). `DatabaseMigrationTest` builds an old database in real SQLite (new `sqlite-driver` test dependency) and migrates it from version 34 to 38, then reads `custom_title` and `custom_genre` from `libraryView`.
- Discord legacy backup key: the plain `discord_accounts` key (with login tokens) now moves to its private key on backup and restore, like the WebDAV password and SyncYomi key. `SyncBackupSecretsTest` covers it. Courier's `DiscordAccountsPrivateKeyMigration` handles the on-device move.
- Sync triggers: `SyncDataJob.startNow(context)` (app start, resume, chapter open/seen) used the periodic work name `SyncDataJob:auto` with `ExistingWorkPolicy.KEEP`, so a configured periodic sync dropped the one-time sync. One-time auto sync now uses its own unique name `SyncDataJob:now`; `stop()` does not re-enqueue the periodic task when it cancels a one-time sync. `SyncDataJobTest` (2).
- Out of lane, noted for Courier: Discord Rich Presence still lacks the "hide NSFW or unknown entries" check in `data/connections/discord/DiscordRPCService.kt`.

## Defect hunt on manga/anime parity, history, updates and global search (Quill, 29 Dec 2026)

Not run on a phone. `:app:compileReleaseKotlin` online GREEN (`Quill Home/build-check41.log`); whole-repo `spotlessCheck` GREEN (`Quill Home/spotless-check46.log`; the first run failed on an import order in `BrowseRecommendsScreen.kt`, fixed). Six fixes, one commit each.

- [ ] **Anime history panorama cover** (`f91d2da19`). History > Anime with a wide (landscape) cover in the list: the cover shows wide, like the manga history rows. The shared pref (`use_panorama_cover_grid`) is on by default and had no anime reader before.
- [ ] **Anime updates panorama cover** (`fae8b4bec`). Updates > Anime with a recent episode that has a wide cover: the cover shows wide, like the manga updates rows.
- [ ] **Panorama Cover Flow in anime global search and related rows** (`cc215fd88`). Settings > Appearance > "Panorama Cover Flow" OFF: Browse > Global Search for an anime with a wide cover shows a normal card; turn it ON: the card widens to the panorama box (same as manga global search). On an anime detail page, set the browse display mode to "Comfortable grid (panorama)": the related anime rows show wide covers as panorama.
- [ ] **Panorama Cover Flow in suggestions** (`888e9c2eb`). Manga > Recommendations (Suggestions screen): with "Panorama Cover Flow" ON, wide covers in the card rows and the grid show as panorama; with it OFF, normal covers.
- [ ] **Updates error state** (`9082e213e`). Hard to trigger by hand. If the update list query throws, Updates no longer shows a spinner forever: it shows the empty state ("No recent updates") plus the "Something went wrong" snackbar, for manga and anime.
- [ ] **History error state** (`c7b769897`). Hard to trigger by hand. If the history query throws, History shows the empty state plus the snackbar instead of a permanent spinner, and the app start does not wait on `MainActivity.ready` (manga and anime).

Found clean, no change:
- Library settings dialogs: Filter, Sort and Display pages symmetric for manga and anime (panorama chip in both after `4c911ed07`; lewd row is manga-only by design). `MangaLibraryScreenModel` vs `AnimeLibraryScreenModel`: same pref set, same filter flows.
- `SettingsLibraryScreen`: global update group and both behaviour groups symmetric; FOX updating banner switch is shared. `SettingsDownloadScreen`: auto download, download ahead (watching and reading), delete chapters, category excludes and external downloader groups symmetric; `ignoreBrokenTracks` is anime-only by design and read by `AnimeDownloader`.
- Search field and history: shared `SearchToolbar`; the app has no search-history preference or store.
- Toolbars and menus: `BrowseMangaSourceToolbar` vs `BrowseAnimeSourceToolbar` identical actions; `EntryToolbar` overflow FOX actions (edit info, related mangas, recommendations) are manga-only because anime has its own relation rows.
- Global search screens, toolbars and models symmetric: per-source Loading item resolves to Success or Error, error shows `GlobalSearchErrorResultItem` with the message, single-source shortcut leaves the loading screen on error or empty result; blank query leaves an empty result list (no spinner).
- History and Updates: empty list shows `EmptyScreen`, null/true loading shows `LoadingScreen` only while loading; `InternalError` event shows the snackbar in all four tabs.

## 21. Sync robustness: merge tie, errors and cancel (Fixer, 29 Dec 2026)

- Defect fixed: the merge key was source + url + title + author. If one device edited the title or author, the two sides of the same entry no longer matched and the merge produced two entries. The key is now source + url. When both sides change the same entry to the same version, the newer `lastModifiedAt` wins; with the same version and time the local entry wins. `SyncServiceMergeTest` +2.
- Found clean: WebDAV 401 on download or upload shows one error and stops; the ETag stays unchanged on a rejected upload; an unreachable server shows one error; the next sync uses a new WebDAV password in every request (the service is built per sync, Basic auth only, no token refresh). A cancelled WebDAV or SyncYomi sync now rethrows `CancellationException` before the generic handler and shows no error. `SyncServicesTest` +5.
- Log: `Fixer Home/tests-29dec-4.log`; `:app:testDebugUnitTest` BUILD SUCCESSFUL, 145 app tests passed, 0 failed. No push.
- Not covered: real Nextcloud/WebDAV server; phone checks for cancel and 401.

## 22. Download engine: final file, retry and delete (Fixer, 29 Dec 2026)

- Defect fixed: a failed final move still marked a chapter or episode downloaded. `MangaDownloader` ignored `tmpDir.renameTo(chapterDirname)` and the CBZ `zip.renameTo`; `AnimeDownloader` ignored `tmpDir.renameTo(episodeDirname)` in both finalize paths and the ffmpeg `.tmp` to `.mkv` rename; image downloads also ignored their rename. Every move is checked now. On failure the temp folder stays for retry and the download is `ERROR`, and no cache entry is added.
- Defect fixed: the anime completeness check compared `extension == ".tmp"`, but `UniFile.extension` has no dot. A leftover `.tmp` file counted as a finished video. It now checks `substringAfterLast('.') != "tmp"`.
- Defect fixed: deleting one chapter or episode left its `_tmp` partly downloaded folder on disk. `findChapterDirs` and `findEpisodeDirs` now include the temp folder names.
- New helper `DownloadFiles.kt`; tests in `DownloadFilesTest` (7).
- Not covered: real device storage, external downloader app hand-off, phone download/cancel/delete checks.

## 23. Backup and restore completeness (Fixer, 29 Dec 2026)

- Tables checked: mangas, chapters, manga_sync, history, mangas_categories, excluded_scanlators, custom_manga_info; animes, episodes, anime_sync, animehistory, animes_categories; manga and anime categories; saved_search, feed_saved_search; extension_repos; extension_store; custom_buttons. Every one is written and restored. `sources` and `animesources` are derived metadata; `anime_relations` is a cache and is neither written nor restored.
- Defect fixed: chapter `memo` was in the database but not in the backup (`backupChapterMapper` ignored the column and `BackupChapter` had no field), and restore of an existing chapter cleared it (`memo = null`). The backup now carries the chapter memo (proto 13, like the episode memo) and restores it for new and existing chapters. `ChapterMemoBackupTest` +2.
- Defect fixed: categories were restored in parallel with library entries, so an entry could look up categories before they existed and lose its categories. `BackupRestorer` now waits for the categories job before restoring entries. `BackupRestorerTest` +1.
- Saved search and feed restore (feed parent row) was fixed in section 19.
- Not covered: phone restore with categories and chapter memos.

## 24. Download location and storage errors (Fixer, 29 Dec 2026)

- Defect fixed: in `MangaDownloader.downloadChapter` and `AnimeDownloader.downloadEpisode`, the folder lookup, free space check and temp folder creation ran before the `try`. A removed or renamed SD/user folder threw outside the handler, and a null `createDirectory` became an NPE outside it. The job catch did not set the download to ERROR and showed a weak message, so the item could stay stuck. Now all of it runs inside the handler, a null folder throws an actionable `Invalid location: <name>` error, and the download is set to ERROR with an error notification.
- Defect fixed: a page failure or full disk left `isDownloadSuccessful` false and set ERROR with no notification. It now throws an error with the low-space message or the general download error, so the user sees it. No chapter or episode is marked downloaded.
- New helpers in `DownloadFiles.kt`; `DownloadFilesTest` +4. Provider lookup already threw `invalid_location` for a missing base folder; that path is clean.
- Not covered: real SD card removal, Android SAF permission revoke, real full disk. Courier phone checks needed.

## 25. Reader page data and prefetch cancellation (Fixer, 29 Dec 2026)

- Defect fixed: `HttpPageLoader` cached a 200 response with HTML or no bytes and marked the page READY; the broken data stayed in the chapter cache and came back on reopen. It now checks the response header for real image data before caching, checks the cached file too, and downloads a broken cached file again. Bad URLs and HTTP errors already threw and showed the page error with Retry; the page list failure path already sets `ReaderChapter.State.Error` and the transition error with Retry. Both clean.
- Defect fixed: when the reader switched chapters, the old chapter stayed in `ViewerChapters` as the previous neighbor, so its `HttpPageLoader` was not recycled and its queued prefetch kept loading old pages. `PageLoader.cancelPrefetch` now cancels the old chapter prefetch work when the active chapter changes, removes its queued prefetch entries, and `PrefetchGuard` skips stale work. A cancelled page load goes back to QUEUE instead of ERROR.
- Defect fixed: `HttpPageLoader.recycle` used the global `launchIO` (GlobalScope) for the page list cache save. It now uses the loader scope with `NonCancellable`.
- New `ReaderImageCheckTest` (5) and `ReaderPrefetchTest` (2).
- Not covered: phone reader checks for broken pages and fast chapter switching.

## 26. Library update and scheduled backup jobs (Fixer, 29 Dec 2026)

- Defect fixed: in both library update jobs, a throw from outside the inner try (DB lookup, notification, wrapper) cancelled the whole source coroutine and `awaitAll` cancelled the other sources, and the failure was not recorded. `updateEntriesCatching` now catches each entry throw (except cancellation) and records it, so the rest of the source and the other sources still update, and `UpdateErrorStores` stores the failure.
- Defect fixed: a scheduled library update returned `Result.retry()` when offline on a wifi-only run or while a manual update ran; it could retry again and again. It now skips that run with `Result.success()` and waits for the next interval. `addMangaToQueue`/`addAnimeToQueue` now run inside the job try/finally so the progress notification is always cancelled and an error does not escape. `CancellationException` is rethrown.
- Defect fixed: `BackupCreateJob` returned `Result.retry()` while a restore ran (scheduled backup could retry forever); it now skips that scheduled run with success. A missing backup location failed silently; it now shows the error notification. Auto backup failures were silent; they now show the error notification too. `CancellationException` is no longer caught as a failure.
- New helpers in `LibraryUpdateSupport.kt` and `BackupJobPolicy.kt`; `LibraryUpdateSupportTest` (5) and `BackupJobPolicyTest` (4). Update error store already persisted and capped errors; setup constraints already require a connected network for scheduled work.
- Log: `Fixer Home/tests-29dec-5.log`; `:app:testDebugUnitTest` BUILD SUCCESSFUL, 163 tests, 0 failed. Spotless: see `Fixer Home/spotless-29dec-2.log`.
- Not covered: WorkManager timing on a device, real offline scheduled run, phone backup/library update checks.

## Hunt: loading states left on errors, reverse check and i18n check (Quill, 29 Dec 2026)

Not run on a phone. `:app:compileReleaseKotlin` online GREEN (`Quill Home/build-check44.log`; `build-check42.log` failed in my new stats tabs on a non-exhaustive `when`, fixed). `spotlessCheck`: every file I touched passes. The whole-repo task fails only on two files of other agents' uncommitted work (`BackupJobPolicy.kt`, `ReaderPrefetch.kt`, both in `spotless-check50.log`); earlier runs also listed their `BackupCreateJob.kt`, `HttpPageLoader.kt`, `ReaderImageCheckTest.kt`. I did not touch those files. Eleven fixes, one commit each, all local on `main`.

Notes: these fixes need a failed list load to show, so most are hard to see by hand. The taps below are where to look.

- [ ] **Migration source list** (`d85cf2ec7`). Browse > Migrate (manga or anime) > pick sources: if the source list fails to load, the empty state shows (not a spinner forever).
- [ ] **Sources list** (`a26cee3e3`). Browse > Anime Sources / Manga Sources: if the list fails to load, the empty state shows with the error snackbar.
- [ ] **Feed** (`4970f14c0`). Feed tab: if the feed list fails to load, the empty state shows with the error snackbar.
- [ ] **Extension language filter** (`2769fe1a9`). Settings > Browse > Extension languages (manga and anime): if the languages fail to load, an empty list shows and the error toast still shows.
- [ ] **Extension repos and stores** (`5a88d7ca8`). Settings > Browse > Extension repos (manga) and Extension stores (anime): a failed list load shows the empty state.
- [ ] **Source categories** (`e678c91d7`). Browse > Sources > Edit categories (source categories screen): a failed list load shows the empty state.
- [ ] **Extensions screen** (`8a56acb1d`). Settings > Browse > Extensions (manga and anime): a failed list load shows the empty state.
- [ ] **Per-source recommendations** (`f7dc71ca2`). Manga detail > Recommendations > tap a source group: if the manga lookup fails, the "not found" message shows.
- [ ] **Custom buttons** (`601914748`). Settings > Player > Custom buttons: a failed list load shows the empty state.
- [ ] **Statistics** (`768f802fe`). More > Statistics: if the load fails, an error screen with a Retry button shows. Tap Retry: the stats load again. Same for the anime tab.
- [ ] **Anime extension store retry** (`e73cd4d2a`, formatting follow-up `504e928e3`). Settings > Browse > Extension stores (anime) > add a store with a bad URL: the error text shows. Tap Add again: the old error clears while it processes, and the new result shows. A working store closes the dialog.

Reverse check (a success path that leaves an error or snackbar set, so a retry looks failed):
- Found one: the anime extension store dialog kept the old error text during a retry (`e73cd4d2a`).
- Clean: restore backup validate clears the error on success (`RestoreBackupScreenModel.validate`), sources filter error state is replaced on the next success, global search error cards are replaced on a new search, feed items are replaced on refresh, recommendation error items are replaced on retry, custom button and manga repo dialogs are cleared on success.
- Left unchanged, no catch and no error state in the screen (same as upstream Mihon; the load is a local DB read, and source refresh errors there are caught and show a snackbar): `MangaScreenModel` and `AnimeScreenModel` first load (`awaitManga`/`awaitChapters`), `CommonStorageScreenModel` (it sets an empty Success before the work), `MigrationListScreenModel` / migration config screens (items default to empty), `PlayerSettingsEditorScreenModel` (list reads the local config folder; create/rename/delete errors toast), `DeepLink*ScreenModel` (has a NoResults state), `CodeEditScreenModel` (has an Error state), reader page list (a failed page shows its own error with retry).

i18n-fox check:
- One strings file exists: `i18n-fox/src/commonMain/moko-resources/base/strings.xml`, 199 keys, 0 duplicates. No other translation files exist in `i18n-fox`, so there is no missing translation key to add.
- All 179 keys used in app code (`FXMR.strings.*` and `tachiyomi.i18n.fox.*` imports) exist in the file. No missing key, no raw-key fallback. The banner switches and panorama and related-manga strings added in this work are present.
- Defined but not used in code (harmless leftover strings, no change): `action_panorama_cover`, `pref_theme_cover_based`, `pref_theme_cover_based_style`, `saved_searches_add_feed`, `saved_searches_delete`, the `rec_*` keys, `pref_discord_incognito_categories_details`, the `discord_status_*` keys, `discord_app_description_anime`, `discord_download_button_anime`.

## Hunt: zero-result recommendations, dead controls and data-loading dialogs (Quill, 29 Dec 2026)

Not run on a phone. `:app:compileReleaseKotlin` online GREEN (`Quill Home/build-check46.log`; `build-check45.log` failed first on my async call outside a coroutine scope and a wrong `LoadState.Error` field name, both fixed before the commits). `spotlessCheck` (`Quill Home/spotless-check52.log`): every file I touched passes. The whole-repo task fails only on other agents' uncommitted files (`AnimeExtensionLoader.kt`, `MangaExtensionLoader.kt`, `BackupDecoderTest.kt`); I did not touch them. Six commits, local on `main`.

- [ ] **Zero-result recommendations** (`c59c917e7`). Manga detail > Recommendations > open a source group that has no results: the screen shows "No results found" (not a title bar with an empty box). With a real network error it shows the error message and a Retry button; tap Retry: the request runs again.
- [ ] **Remember volume** (`1f8d0d935`). Settings > Player > Controls: turn "Remember volume" on. Open a video, change the volume, close the player, open another video: the volume is the same. Turn it off: the device volume is used.
- [ ] **Tracker search buttons** (`98a960432`). Manga or anime detail > Tracking > add a tracker > search: before you tap a result, the Track and private Track buttons are greyed out. Tap a result: both buttons enable; Track adds the entry.
- [ ] **Bulk favorite errors** (`f05a7bdcb`). Browse a source > long press > select entries > bulk Add to library: if a lookup fails, the selection toolbar does not stay disabled for good. (Hard to see by hand.)
- [ ] **Episode options dialog** (`46e3400cf`). Open the episode options (quality) dialog on an episode whose hoster list fails to load: the dialog shows the error message with Retry instead of a spinner forever. Tap Retry: the hosters load again. With no hosters, the dialog closes with the "No available videos" toast once, not on every redraw.
- [ ] **Parallel downloads** (`742fb0fec`). Settings > Downloads > Parallel downloads: set 1 and download several entries from different sources: only one downloads at a time. Set 4: up to four download at once (manga and anime).

Clean paths checked, no change:
- Detail settings dialogs: `EpisodeSettingsDialog`, `SeasonSettingsDialog`, `ChapterSettingsDialog`, and the `AnimeScreen`/`MangaScreen` callbacks. The previews and summaries checkbox flag logic is correct.
- Library: `MangaLibrarySettingsDialog` and `AnimeLibrarySettingsDialog` (the lewd filter is manga only, the model reads it), library content and delete dialog, `LibraryToolbar`.
- Track info dialog home and `TrackServiceSearchScreen`: the load error and the empty result show correctly; the Track button enable state was the only defect (fixed).
- Browse: `SourceCategoryDialog`, `CategoryDialogs`, `SourceFeedDialogs`, `UpdatesDialog`, `ItemsDialogs`, `ReaderPageActionsDialog`, bulk favorite dialogs (now fixed in the shared model), migration dialog.
- Per-source settings: `MangaSourcePreferencesScreen` and `AnimeSourcePreferencesScreen` (a source that is not configurable shows an empty preference screen).
- Player: progress banner switches (all three read in `MainActivity`), `PlayerSheet` and `MoreSheet` (their empty `onClick` are drag or overlay interceptors, the custom button chip uses a combined clickable overlay), `BulkSelectionToolbar` (the disabled placeholder while a job runs).
- Settings data: `SettingsDiscordAccountsScreen` (uses `runCatching`, clears `isLoading`, shows `no_accounts_found` when empty), `CreateBackupScreen`, `RestoreBackupScreen` (catches), `ClearDatabaseScreen`, `ClearAnimeDatabaseScreen`, `PlayerSettingsEditorScreen`.
- Preference scan: every preference in `UiPreferences`, `ReaderPreferences`, `GesturePreferences`, `AudioPreferences`, `SubtitlePreferences`, `TrackPreferences`, `DownloadPreferences`, `SourcePreferences` is read in app code; the only unread switches were Remember volume and Parallel downloads (fixed). The season and episode default prefs in `LibraryPreferences` are read by `SetAnimeDefaultEpisodeFlags` and the backup mapping only, no UI switch.

## 27. Extension repos and private extension updates (Fixer, 29 Dec 2026)

- Commit `34cdbcb7e`. Test log `Fixer Home/tests-29dec-9.log`: `:app:testDebugUnitTest` GREEN, 177 tests, 0 failures, 0 errors. No phone run; no push.
- Bad/unreachable/malformed repo index: `index.pb`/`repo.json` details are now validated (`ExtensionRepoValidation`), so protobuf garbage or HTML that decodes to blank name/signing key is rejected instead of saved. Anime store fetch returns a failure for malformed details. Manga repo add and refresh failures now show a toast instead of only logging.
- Failed or wrong private extension update: `checkPrivateExtensionInstall` now rejects unsigned new APKs (even on first install), downgrades and signature mismatch, and handles a missing current signature without an NPE. `replacePrivateExtensionFile` copies to a temp file and moves it over the target, so a failed copy or rename keeps the old extension. Used by both manga and anime private loaders.
- Disappearing repo: a refresh failure keeps the last saved repo details (no half-updated or removed row) and now reports the failure count to the screen. Extension list isolation per repo was already present.
- Tests: `ExtensionInstallValidationTest` (new/unsigned, downgrade, signature, failed/successful file swap, malformed store details; 5 tests).

## 28. Backup import from Mihon/Komikku (Fixer, 29 Dec 2026)

- Commit `358307673`. Same test log: 177 green.
- Truncated/invalid file: `BackupDecoder` now returns a clear `IOException` for a missing content stream, truncated or corrupt gzip, and malformed data instead of an NPE or raw EOF error.
- Unsupported schema: a backup that decodes only to default/unknown fields (and is still marked legacy) is rejected with a new "unsupported backup format" message. An empty backup written by this app (`isLegacy=false`) is still accepted.
- Partially valid file: every restore section now runs through `launchSection`; a failure in categories, saved searches/feeds, preferences, custom buttons, extension stores or extensions is recorded in the error log and does not cancel the other sections. Per-entry manga/anime errors were already recorded; error list updates are synchronized.
- Tests: `BackupDecoderTest` (truncated gzip, missing stream, unknown-only schema, empty app backup; 4 added) and `BackupRestorerTest` (failed section keeps other sections, one bad entry keeps good entry; 2 added).

## 29. Chapter and episode read state (Fixer, 29 Dec 2026)

- Commit `a7e6b8709`. Same test log: 177 green.
- Reader progress used to write the stale local `read=false` on every page change and could overwrite a read marker from sync or a notification, and could lower `lastPageRead`. New SQL `updateProgress` keeps the DB read flag when the update sends null and keeps the highest page; `ReaderViewModel` sends `read=true` only when the chapter is actually read.
- Player progress used to write stale `seen=false`, `bookmark`, `fillermark` and an older second. `saveEpisodeProgress` now uses `updateEpisodeProgress`, which never clears `seen` or lowers `lastSecondSeen`; bookmark/fillermark stay in their own updates.
- History: SQLite upserts for `history` and `animehistory` now keep the newer `last_read`/`last_seen` when two updates arrive out of order; the UNIQUE chapter/episode columns still prevent duplicate rows.
- Tests: `ReadStateConcurrencyTest` runs real in-memory SQLite: sync-read plus stale reader progress, one history row with newest time and summed duration, seen/second and anime history (3 tests).

## Hunt: reader and player controls, state restore and unit tests (Quill, 29 Dec 2026)

Not run on a phone. `:app:compileReleaseKotlin` online GREEN (`Quill Home/build-check47.log`). `:app:testDebugUnitTest --tests "eu.kanade.tachiyomi.ui.player.*"` GREEN, 12 tests (`Quill Home/test-check01.log`). `spotlessCheck` (`Quill Home/spotless-check53.log`) fails only on `SecureActivityDelegate.kt` (another agent's file, not mine).

Reader:
- [ ] **Dual page checkboxes** (`b2faaa0f8`). Reader settings > Reading mode > Paged: "Split two pages" now turns split on, and the invert box under it turns page invert on. Before, "Split two pages" set "Invert pages" and the invert box set "Rotate to fit invert". Check: turn "Split two pages" on, read a two-page spread; pages show side by side. Turn the invert box on: the spread order flips.
- [ ] **Reader menu after process kill** (`47d70c05a`). Open a chapter, open the reader menu, kill the app (recents or "Don't keep activities"), open the chapter again: the menu is still shown. Before it closed.
- [ ] **Next chapter start page** (`47d70c05a`). Read to page 15 of chapter 1, go to chapter 2: chapter 2 opens at its own page (start for a new chapter), not at index 15. Then kill and reopen chapter 2: it opens at the page you left.

Player:
- [ ] **Resize mode after restart** (`1ae41361d`). Set a video to Stretch (resize button), close the app fully or restart the phone, play a video: Stretch is active at once. Before it was Fit until a rotation.
- [ ] **Gesture and double tap setting changes** (`17913a1fe`). Change "Enable volume/brightness gestures", "Swap volume/brightness", "Smooth seek", "Show seek bar" or "Skip length" while a player is open: the next gesture uses the new setting. The shown/hidden controls state also survives a process kill.
- [ ] **Secondary subtitle delay** (`978f4010f`). Subtitles > Delay > Secondary: change the delay, press Apply, restart the app, open the delay panel: the secondary delay is kept. Before it returned to 0.
- [ ] **Default intro length dialog** (`536bef049`). Gestures > Default intro length: pick a value and press OK: the picked value is saved. Before a redraw could reset it to 0.

Clean paths checked, no change:
- Reader: tap zones and their layout, inversion for LTR and RTL (`RectF.invert`, `ViewerNavigation`), page transitions and `doubleTapAnimSpeed`, reader theme/background (`readerTheme`), color filter/grayscale/inverted, `keepScreenOn`, fullscreen and cutout (`cutoutShort`), brightness and custom brightness, rotation lock (`defaultOrientationType`, per-manga `setMangaOrientationType`/`setMangaReadingMode`), volume key page turn and invert (`useVolumeKeys`, `volumeKeysInvert` in `PagerViewer`/`WebtoonViewer`), `readWithLongTap`, image scale type, `dualPage*` in the page holders, `preserveReadingPosition`, `readerInstantRetry`, `skipRead`/`skipFiltered`/`skipDupe`, `navigateToPan`/`landscapeZoom`, `autoscrollInterval`/`smoothAutoScroll`. Tap to scroll is the autoscroll setting; there is no separate scroll amount setting, and there is no webtoon/paged text size setting (reader background is `readerTheme`). Rotation recreates the reader activity; the ViewModel and SavedStateHandle restore chapter and page (`chapter_id`, `page_index` were already saved).
- Player: playback speed sheet (make default saves `playerSpeed`, reset deletes it and applies 1), bottom-left speed cycle saves, speed applied in `initOptions`; subtitle typography (font, size, bold, italic, border, shadow, justify, reset) saves and applies to mpv; primary delay and speed save; track choice by language/whitelist/blacklist (`TrackSelect`) is kept across episodes; `autoplayEnabled` read in `endFile`; sleep timer (`startTimer`, `remainingTime`, More sheet button); `preserveWatchingPosition`; playback position after process kill comes from saved progress plus `quality_index`/`episode_id`/`episode_position` in SavedStateHandle; rotation is handled by `configChanges` (no activity recreate) and `onConfigurationChanged` re-applies the saved aspect.

Tests added: `app/src/test/java/eu/kanade/tachiyomi/ui/player/` — `controls/GestureMathTest` (4), `VideoAspectTest` (3), `utils/TrackSelectTest` (5). Run: `./gradlew :app:testDebugUnitTest --tests "eu.kanade.tachiyomi.ui.player.*"`.

Left alone (other agents): `SecureActivityDelegate.kt` spotless violation; dirty files `NotificationReceiver`, `MainActivity`, `BasePreferences`, backup/download/library notifiers, `AnimeExtensionManager`, `OnboardingScreen`, `UnlockActivity`, new `NotificationLogic.kt`/`AppLockLogic.kt` and their tests.

## 30. Notifications (Fixer, 29 Dec 2026)

- Commit `d99e5bb5d`. `:app:testDebugUnitTest` GREEN, 206 tests, 0 failures (`Fixer Home/fix29dec-2.log`). Whole-repo `spotlessCheck` GREEN (`Fixer Home/spotless-29dec-fix2.log`). No new strings needed.
- Dismiss and actions: one notification dismiss used to call `cancelAll()` and clear every app notification; it now cancels only that id. The mark-as-read/seen, download and open-entry extras rejected negative `manga.id.hashCode()`/`anime.id.hashCode()` values (`> -1`); the sentinel is now `-1` only. Dismissing a grouped entry now cancels the entry itself and its summary only when no other entry remains (before, the summary was cancelled but the entry stayed when two were active).
- New chapter/episode: the anime Download action passed the manga summary id (`ID_NEW_CHAPTERS`) as its group; it now passes `ID_NEW_EPISODES`. Old per-manga/per-anime entry notifications from a previous update are cancelled when they are not in the new update list, so group and summary counts match.
- Progress and duplicate posts: backup and restore foreground builders no longer call `show()` while WorkManager is also posting the `ForegroundInfo`; app update start no longer posts twice; backup/restore/sync builders clear old content intents and actions, and the sync progress cancel action now stops `SyncDataJob` (before it called the restore cancel). `SyncDataJob` cancels its progress notification in `finally`. App update `promptInstall`/`onDownloadError` cancel the progress id, and the error is no longer ongoing with an old install intent. Backup/library progress fractions handle a zero total and clamp to 0..1.
- Downloads and images: download error notifications are built fresh (no stale warning timeout, style or auto-cancel state) and are swipeable; `SaveImageNotifier` errors use a fresh builder, completion clears old text, and a callback after `onClear` is ignored.
- Extensions: manga and anime update prompts use different notification ids (`ID_UPDATES_TO_EXTS` and new `ID_UPDATES_TO_ANIME_EXTS`), and AnimeExtensionManager dismisses only the anime one.
- Permission: onboarding already asked Android 13+ users and `notify()` already returns quietly when refused, so jobs continue. Upgraded users with onboarding complete now get one request after launch; finishing onboarding marks it handled so a refusal is not asked again.
- Tests: `NotificationLogicTest` (9) covers id validity, group summary cancel, stale group ids, progress clamp, separate extension ids and permission timing.

## 31. App lock (Fixer, 29 Dec 2026)

- Commit `4c24d3be3`. Same test log: 206 green.
- Recent-apps snapshot: `SecureActivityDelegate` now keeps `FLAG_SECURE` while app lock is on, sets it before opening `UnlockActivity`, and `UnlockActivity` sets it on its own window. Before, only the separate Secure screen setting set it, so a locked app could show the library in recents.
- Cancel/fail fallback: `UnlockActivity` used to call `finishAffinity()` on any biometric error. It now opens the system device-credential screen (PIN, pattern or password) and unlocks on success; cancelling the PIN closes the task.
- Timing: lock timeout and save-close rules are pure helpers; cold start, locked background, never/always/delayed timeout, authenticating skip each tested. Player, reader and web view already register the delegate and lock on resume; configuration changes recreate the activity with the same `requireUnlock` state.
- Tests: `AppLockLogicTest` (8) covers cold start, locked close, never/always/delayed timeout, save-close rules and secure screen policy.

Phone checks needed: post new chapter/episode, download and image notifications and use Mark as read/seen, Download, open entry and close; check group counts after two updates; start backup/restore/sync and check one progress notice, cancel it, and no stuck 100%; complete and fail an app update; update manga and anime extensions together; on Android 13+ upgrade and refuse permission; enable app lock with Secure screen off, open recents while locked, cancel biometric and use PIN, test timeout, rotate, and lock over reader and player.

## 32. Library management and download queue (Quill, 29 Dec 2026)

Fixed (commits `d3e0efcd2`, `7ce9ead41`, `f9061f1a0`, `ae908ade1`, `e35d6b67b`):
- Delete category: the manga exclude list was never cleaned (the include list was cleaned twice). Anime was correct.
- Categories tab: the anime event collector ran only after the manga one ended, so anime errors never showed. Both run now.
- Category create/rename: names are trimmed, blank names are rejected, rename back to the same name is not applied, and a category no longer conflicts with its own old name. A duplicate shows the "already exists" error.
- Library settings: turning categorized display off reset only manga per-category sort. It resets anime too.
- Download retry: retry did nothing while another download was active, so a failed chapter stayed failed. It now wakes the running queue. A cancelled active download goes back to the queue instead of staying "downloading". Same for anime.
- New pure tests: `CategoryNameTest` (7), `DeleteMangaCategoryTest` (4), `DownloadQueueSelectTest` (5). All 16 green in `test-check04.log`.

Already correct (no change):
- Sort and filter choices are saved in preferences and read on start. Per-category sort is saved in category flags when categorized display is on.
- Category create, rename, reorder and delete exist. Default category is a normal row (id 0). Delete removes the category links in SQL; a manga stays in its other categories. Move uses the Change category dialog with include/exclude.
- Bulk selection: mark read/unread (unread resets to page 0), download, delete (with a confirm dialog), set category. Select all, invert, and range select from a long press to the last selected item. Selection mode ends and the toolbar clears when the selection empties or back is pressed.
- Edit manga info: fields are trimmed, an empty or unchanged title falls back to the original, cancel only closes the dialog.
- Download queue: order and pause state are saved and restored after restart. Failed chapters stay in the queue with an error icon. Cancel one chapter leaves the others running. Parallel downloads is 1 to 5 sources. Delete removes the folder, `_tmp` folders, `.cbz` and cache rows. Low space (under 200 MB) is checked before and after and shows a warning.
- There is no drag-to-select gesture across items. Range selection is long press then tap the last item.

Phone checks for Courier:
1. Library: change sort and filter, close and reopen the app, check they are kept. Turn on categorized display, set a different sort per category, restart, check it is kept.
2. Categories: create "  Test  " (name is trimmed), try empty and duplicate names, rename then rename back, delete a category, reorder. Check manga stay in their other categories.
3. Bulk: select several manga, mark unread, set category, delete. Press back and empty the selection; check the toolbar clears.
4. Edit info: change title to blank, save, check it falls back. Cancel an edit and check nothing changed.
5. Downloads: start several from one source, retry a failed one while another runs (should start), cancel one (others continue), pause, restart, check order and pause. Delete a downloaded chapter and check the folder is gone.

## 33. NoResultsException error paths and R8 keep rule (Quill, 29 Dec 2026)

Fixed (commits `8b952be59`, `4796ed8c9`, `57247c9ac`, `5bc5870e3`):
- Error screens showed `NoResultsException: null` because the exception has no message. `formattedMessage` now maps `NoResultsException` to "No results found". This covers browse (manga and anime), entry error screens, and the recommendations group rows.
- Recommendations group screen: its real-error branch now uses the same `formattedMessage` path as the group row and the rest of the app.
- Feed: `getFeed` caught every source error and returned an empty list, so a network error showed "No results found". `fetchFeed` now treats `NoResultsException` and an empty list as "No results found" (no error), and keeps any other failure as an error. The feed row shows the error message and a Retry button that reloads the feed. New test `FeedFetchTest` (4).
- R8: added `-keep class exh.recs.sources.NoResultsException { <init>(); }` in `app/proguard-rules.pro`.

Checked on the release APK:
- `:app:assembleRelease` online GREEN (`release-check02.log`).
- Dumped the classes from `app-universal-release.apk` with `dexdump` (`dex-check01.log`): `Lexh/recs/sources/NoResultsException;` has `PUBLIC CONSTRUCTOR '<init>' ()V`. The release build keeps the constructor.
- Focused tests GREEN (`test-check07.log`, 4 tests). `spotlessCheck` (`spotless-check57.log`) clean for my files, fails only on Fixer's `SourceFilterCopy.kt`.

Not touched: global search and migration search messages (`Fixer` owns them).

Phone checks for Courier:
1. Browse with the Fox Test source in "no results" mode: the error screen should show "No results found", not `NoResultsException: null`.
2. Open recommendations for an entry and check the MangaUpdates group row shows "No results found", same as the group screen.
3. Feed with the source in "network error" mode: the feed row shows the error message and Retry. Retry should reload the row. With an empty list it still shows "No results found".
4. On the release build, use the "no results" source mode once more to confirm the source can throw the exception.

## 32. Global search, browse filters and migration (Fixer, 29 Dec 2026)

- Commits `4e10fb575` (search), `29809fbe4` (browse), `28eba3c5f` (migration).
- Test logs: `Fixer Home/search-browse-migrate-test4.log` full `:app:testDebugUnitTest` GREEN, 232 tests, 0 failures, 0 errors. `Fixer Home/search-browse-migrate-test5.log` focused `GlobalSearchLogicTest` GREEN, 7 tests (the timeout test was added after the full run, so the suite now has 233 tests). Rename commit `ecd6b43c9` fixed the two ktlint filename lints. Spotless log `Fixer Home/search-browse-migrate-spotless2.log` listed only those two filenames (now renamed) and another agent's `FeedFetch.kt` filename; the final whole-repo run did not start because the build lock was held by another build. No phone run; no push. No new i18n string.
- Global search, fixed:
  - The pinned/all source filter was only in screen state. It is now saved per manga and anime (`global_manga_search_pinned_only`, `global_anime_search_pinned_only`). The language filter was already saved by the source filter screen (`source_languages`).
  - Anime search now cancels the previous search job like manga search. Both models cancel the search job and close their executor on dispose.
  - Each source call has a 30 s limit (`runSourceSearchWithTimeout`), so one hanging source becomes its own error group instead of keeping progress unfinished.
  - Each error group now has a Retry button (`retrySource`) that reruns only that source. Other source groups stay as they are.
  - Migrate search screens no longer use `getManga.await(id)!!` / `getAnime.await(id)!!`; a missing entry does not crash.
- Global search, already correct: per-source failure was already caught per source; a result group shows loading, results or error alone; `progress` counts finished groups, `total` counts groups, and the bar shows only while `1 <= progress < total`; `onlyShowHasResults` was already saved. Tests cover progress, total, filtering, timeout and saved source filter.
- Global search history: the app has no search-history store or history UI, so there is no clear action to fix. `SettingsAdvancedScreen.clearHistory()` clears WebView history only. No new string added.
- Browse and source screens, fixed:
  - A filter change could fail to reload the listing because the active listing and the filter sheet shared one `FilterList`, and changing a value in place looked equal to the old listing. `SourceFilterCopy` now copies filter values into fresh defaults when a search starts (manga and anime).
  - Reset now clears both the filter sheet and the active Search listing filters.
  - `source.getFilterList()` is guarded in the manga and anime browse models, so a source that throws does not crash the screen.
  - The filter sheet no longer throws on an unknown tristate value or a null sort selection.
- Browse empty state, already correct: an empty source page becomes `NoChaptersException`/`NoEpisodesException`, which reaches `LoadResult.Error`, and the screen shows `EmptyScreen` with Retry/WebView/Help. The spinner shows only while the first refresh is loading.
- Migration, fixed:
  - Both migration dialogs now call the shared use cases (`MigrateMangaUseCase`, `MigrateAnimeUseCase`). The old dialog read-state copy missed `read` and `lastPageRead` and could mark lower unread chapters read; it now uses the shared copy.
  - Both use cases return `Boolean`. `null` target source, target source failure, or a write failure returns false. A missing entry in the migrate list does not crash.
  - Network fetch and reads happen first. Writes run in one `NonCancellable` block: sync chapters/episodes, copy read state/bookmark/last page/categories/tracks/covers, add target to library, delete old downloads, then remove old entry last. Cancel before the commit changes nothing; cancel during the commit finishes the whole commit instead of leaving a partial state.
  - A failed migration keeps the old entry and its downloads. The dialog stays open on failure, and `migrateNow` removes the list row only on success.
- Migration, already correct: category copy, tracker copy, custom cover copy, old download removal, and target favorite update were present in the shared use cases. The mass list search/pick flow builds the target manga and only migrates on Success.
- Tests added: `GlobalSearchLogicTest` (7 tests): progress/total counts, only-show-results filter, source timeout isolation, saved source filter, manga filter copy with bad value clamp and detached snapshot, anime filter copy, migration dialog flag mapping.
- Phone checks needed: global search with one dead/slow source and Retry; anime search restart while running; source filter survives leaving and reopening global search; browse filter change reload and Reset; source with throwing `getFilterList`; migrate success and failure with old downloads; cancel migration during loading.

## 34. Updates, More settings and data actions (Quill, 29 Dec 2026)

Fixed (commits `59928e396`, `cd1d5aa0b`, `662858a3e`):
- Links with no handler: About, More, Data/Advanced settings and license page links now catch the missing-app error and show the new string "No app can open this link" instead of crashing. `LinkIcon` catches it too.
- Clear cookies: the action now reports a failure with the cache error toast instead of crashing.
- Free space figure (`StorageInfo`): it now recomputes after the chapter cache is cleared, without a restart.
- Clear database (manga and anime): the delete is wrapped, so a failure shows an error toast and keeps the selection. Success shows the done toast. The anime screen's invert action showed the "Select all" label; it now shows "Invert selection".
- Settings search: the "No results found" message now sits below the search bar. The match and breadcrumb helpers moved to `SettingsSearchLogic.kt` with `SettingsSearchLogicTest` (5 tests). Also renamed `FeedFetch.kt` to `FeedFetchResult.kt` for the ktlint file name rule (`c807a43bf`).

Already correct (no change):
- Settings search reads the translated title and subtitle, ignores case, links each result to its screen with breadcrumbs, and shows "No results found" when nothing matches. The search covers every settings screen on the Settings page, including the player settings group.
- About: version line (tap copies debug info), update check, licenses screen, website, Discord and GitHub links.
- Data and storage: clear chapter cache reports deleted file count or a failure and updates the cache size. Clear history is in History (confirm dialog and "History cleared" or error snackbar). Clear database asks first, removes only non-library entries for the picked sources, and the list refreshes.
- Updates screen: pull-to-refresh starts the library update and shows "updating" or "already running". The refresh interval is the Library update interval setting. Groups expand and collapse; a long press selects, the bottom bar marks read or unread, bookmarks, downloads, deletes (with confirm). A single row has the delete action. The list comes from a database view with `favorite = 1`, so a removed library entry drops out and a renamed entry shows the new title without a restart.

Missing (not built): the Updates screen has no filters. There is no "unread only", "downloaded only" or per-category filter and no saved update filter preference in Foxikku or upstream Mihon. The screen always shows the last 3 months of updates for the library. This is a new feature, not a defect. It is noted in `FEATURE_GAP.md`.

Phone checks for Courier:
1. Settings search: type a translated setting name, tap the result, check the right screen opens. Type "zzzz" and check "No results found" shows below the search bar.
2. About: tap each link with a browser installed. Disable or remove all browsers and tap a link again: check the toast shows and the app does not crash.
3. Data and storage: note the free space, clear the chapter cache, check the free space figure updates and the cache size resets. Clear cookies and check the toast. Open Clear database, pick a source, delete, confirm: check the done toast and the list shrinks. In the anime screen check the invert action label.
4. Updates: pull to refresh, expand and collapse a group, select a row and mark read, delete a downloaded chapter from a row. Rename a library entry and remove another: check the Updates list follows.

## 35. Trackers and anime detail screen (Quill, 29 Dec 2026)

Fixed (commit `ae4265db9`):
- Tracker add and remote update failures (manga and anime) now always show a message: "Unknown error" when the exception has no text. Before, the toast could be empty.
- Tracking settings: the help icon now uses the safe link helper, so a device without a browser does not crash. A failed login now shows "Unknown error" instead of the word "null" when the exception has no text.
- `TrackChapter.kt`: removed a repeated nested check that did nothing.
- New test `MissingEpisodesTest` (5 tests): episode gap and missing count, unknown numbers, duplicates.

Already correct (no change):
- Trackers: MAL and AniList login through the browser (safe open), logout clears only that tracker's username, password, token and auth state. Adding an entry calls bind, stores it, and pushes local progress up plus pulls service progress with a two-way sync toast. Remote status, score, episode, date and private changes update the service and then the local row; a failure shows a toast and leaves the local row unchanged. Marking seen or read updates the tracker, with ALWAYS, ASK or NEVER behavior. Delayed retry job records failures and keeps local progress. Expired token shows the tracker error toast during refresh. Remove entry deletes local only, or service and local if "delete from service" is checked; a service delete failure is logged.
- Tracking settings: auto update switch, two-way sync switch, track on add to library switch, next airing time switch, mark-read auto track list. Per-entry track list shows only logged-in services and hides enhanced services that do not accept the source.
- Anime detail: next unseen episode uses current filters and sort; aired next episode number and time come from the service. Season list uses the recognized season number and the number or title display mode. Episode list filters (unseen, downloaded, bookmarked, fillermark) combine and stay saved in the anime flags. Sorting by source, number, upload date and name keeps the saved order. Watched or unwatched grouping is the unseen filter. Download state per episode comes from queue plus cache and updates live. Mark previous as watched, fillermark, delete downloads, delete episodes confirm and remove-with-delete-downloads snackbar are wired. Delete from library confirm lives in the library screen (`DeleteLibraryEntryDialog`); the detail heart removes without a confirm, as upstream.
- Missing marker: Aniyomi has a filler marker ("Filler") only. There is no recap marker in Foxikku or upstream. Not built.

Phone checks for Courier:
1. Log in to MyAnimeList and AniList. Add an entry from a manga and from an anime, check it appears on the service. Read a chapter or watch an episode, check progress on the service.
2. Change score and status in the track dialog, check they save and stay after reopen. Remove an entry, with and without "delete from service".
3. Airplane mode: add an entry, change score, mark seen. Each should show a toast and keep local state. Let the token expire (or revoke in the service) and refresh: check the track error toast.
4. Tracking settings: toggle the switches, check sync from service pulls chapters, logout one service and check the other stays logged in and its tracks remain.
5. Anime detail: next episode button, season numbers, filler tag, sort and order, unseen filter, downloaded state, restart and check they persist. Mark previous as watched, toggle fillermark, delete downloads with confirm, delete episodes confirm, remove from library and choose delete downloads.

## 36. Private extension failure messages, appearance, language and statistics (Fixer, 29 Dec 2026)

Commits `5e2522fcf`, `12c239285`, `f98299187`, `56b6ddd39`. Full `:app:testDebugUnitTest` GREEN: 249 tests, 0 failures, 0 errors (`Fixer Home/buffy-tests-29dec.log`). This suite included other agents' current worktree changes; our 6 new tests are green (`ExtensionInstallValidationTest` +1, `PlayerOrientationTest` 2, `AmoledColorSchemeTest` 2, `NavStyleTest` 1). Whole-repo `spotlessCheck` GREEN (`Fixer Home/buffy-spotless3-29dec.log`). No device run, no push.

Fixed:
- Private extension update failures now show a toast from the manga and anime loaders/installers: invalid package, downgrade, unsigned package, signature mismatch, copy/save failure, and temp file read/delete failure. The old extension file and its downloads stay as before. New base strings (Quill to translate in `i18n-fox`): `extension_install_failed`, `extension_update_downgrade`, `extension_update_unsigned`, `extension_update_signature_mismatch`, `extension_update_copy_failed`.
- AMOLED pure black: background, surface, surfaceVariant and all surfaceContainer colors are now black for all themes, plus XML surfaceVariant and surfaceContainerLow/Lowest in the night theme. Dialogs and containers no longer use dark grey.
- Player orientation: `ReverseLandscape` mapped to `SCREEN_ORIENTATION_REVERSE_PORTRAIT`; it now maps to reverse landscape. Added `PlayerOrientation.toActivityOrientation()`.
- Navigation layout: `HomeScreen` cached the More tab when the screen model was created, so a layout change left Back/start logic on the old tab. It now reads the saved `navStyle.moreTab` live.
- Language: extension language headers kept the localized name from the screen model; they now keep the language code and resolve the name in Compose with `LocalContext`, so they change right after a language switch. The Feed source subtitle is now resolved in Compose from the source, saved search and current locale.
- Statistics: manga and anime stats models now collect the library flows, so the numbers update after reading without a restart; an ended flow shows the Retry state. Anime season entries now count episodes, viewed episodes and watch time from their child season episodes.

Already correct (checked in code, not on a device):
- Theme choices (mode, app theme, AMOLED switch, custom color/style) persist in preferences and recreate the Activity; `App.onCreate` restores the theme mode. Root Compose content wraps the app in `TachiyomiTheme`; dynamic MONET color uses `MonetColorScheme`.
- Reader and player position: theme recreate saves state (`rememberSaveable` / saved state and player position persistence). No device check.
- No app-wide orientation setting exists. The player default orientation is respected. Only per-entry reader orientation exists.
- Navigation style is saved in `bottom_rail_nav_style`. No separate user-defined tab-order setting exists.
- Language: `AppCompatDelegate.setApplicationLocales` recreates the Activity; manifest locale config and `autoStoreLocales=true` keep the choice after restart.
- Manga stats library counts query the library view, read chapter counts and total chapters; total read duration comes from the history query. Counts count completed entries with 0 unread chapters as completed.

Old-language screens or cases still possible:
- On Android 12 and lower, strings formatted in ScreenModels with the `Application` context (for example manga/anime screen snackbars and dialogs, track dialogs, cover/image actions, backup/restore notifications) can stay in the old language until restart. Android 13+ updates app resources automatically. Needs Courier device check.
- The `Navigation Style` title in `SettingsAppearanceScreen` is hardcoded English (not a translated string).
- Notifications already posted before the change stay in the old language until posted again.

Phone checks for Courier:
1. Private extension update with wrong signature, downgrade and failed copy: check the toast appears and the old extension still works.
2. Switch each theme choice and AMOLED, open dialogs (filter, delete confirm, tracker) and check surfaces are pure black. Rotate/check player reverse landscape.
3. Change navigation layout in appearance, restart, and check the More/back/start tab behavior.
4. Change app language, check Manga/Anime Extensions headers and Feed subtitles change at once, open several other screens and list any that stay old, then restart and check the language is kept.
5. Read one chapter/episode, open Stats without restart and check the numbers change and match History/read chapters. Check an anime with child seasons.

## 36. History and Extensions screens (Quill, 29 Dec 2026)

Fixed (commit for history + anime history rows):
- History rows (manga and anime) now show the source name after the chapter/episode and date line. Before, the source name was missing. `MangaHistoryItem.kt`, `AnimeHistoryItem.kt`.
- Manga history Back button (when History is under More) opened the anime library tab. It now opens the manga library tab. `MangaHistoryTab.kt`.

History, checked and already correct:
- Rows come from the `history` view: newest first (`ORDER BY readAt DESC`), one row per manga/anime (latest chapter/episode), with the chapter/episode number and date ("Ch. 12 - 12 Dec 2026").
- Search bar filters as you type by title (case-insensitive substring). Empty search shows the normal empty text; a search with no match shows "No results found". Search does not match the source name (upstream behaviour, noted as a gap).
- Delete one entry (trash icon): dialog offers "remove" (this entry only) or "reset" (all history of that title). Delete all (top bar): confirm dialog, then a "History cleared" snackbar. Empty state: "No recent manga" / no recent anime.
- Tap row: opens the chapter/episode at its stored page (reader restores `lastPageRead`; player resumes position). If no next chapter exists, shows "No next chapter".
- Dates come from the database `history.last_read` and survive a restart.
- Not changed: Extensions trust prompt, install/update/uninstall and repo error paths were reviewed only at the call sites. `findAvailableExtensions` shows "Extension API error" and empties the list on failure; repo add/refresh/remove show localized error messages; uninstall goes through the package installer. No defect was found in the code read.
- Not done this round: a new unit test for the history separator/date formatting, and deep review of per-extension settings clear/reset. Listed in FEATURE_GAP.md.

Phone checks for Courier:
1. History: open it on a fresh install. Check row order (newest first), chapter/episode + date + source name on every row. Search by part of a title and by a source name (title only). Delete one entry and check only that entry goes. Do "reset" on one title and check only that title goes. Delete all with confirm.
2. Tap a row with a half-read chapter: reader opens at the saved page. Tap an anime row: player resumes.
3. Restart the phone and check dates and order stay.
4. Extensions: add a repo with a bad URL and an unreachable URL (messages only), add a good repo, refresh, remove with confirm. Install an extension, check version and icon, update and check the version changes. Uninstall an extension with downloads and check the message and the source gone from Browse and Search. Check the trust prompt for a sideloaded extension.
5. Per-extension settings: change one setting, restart, check it stays. Clear settings and check defaults return.

## 37. Extensions follow-up and history separator test (Quill, 29 Dec 2026)

Fixed / added:
- `HistorySeparatorTest` (5 tests): day header rule of the manga and anime history lists (empty, one row, same day, two days newest first, one header per day).
- i18n-fox now also holds the five extension install/update failure strings Fixer added to the i18n base file.

Extensions, checked in code (no defect found):
- Trust prompt: tapping an untrusted extension or its Trust icon opens the dialog. Trust stores the package, version code and signature hash, moves it to installed, registers its sources; sources stay hidden from Browse and Search until then. Uninstall removes it. Tap outside (decline) closes the dialog and keeps the extension untrusted; the prompt shows again on the next tap because the dialog state is local. The strings are "Untrusted extension", the warning text, "Trust" and "Uninstall".
- Uninstall with downloads: the package uninstall broadcast unregisters the extension; both source managers watch the installed extension flow, so its sources leave Browse and Search. Downloads are kept (upstream behaviour): they stay on disk and in the Downloads list. No message says they are kept. Gap noted.
- Per-extension settings: the gear icon on a configurable source opens the extension's own preference screen, saved through `SharedPreferencesDataStore(source.sourcePreferences())`, so a change survives a restart. There is no in-app "clear settings" action; the extension owns its keys. Gap noted.
- Repos: add validates the URL (`invalid_repo_name`), rejects a duplicate (`error_repo_exists`), asks on a signing key conflict, and shows `error_repo_add` on an unreachable repo or bad index. Refresh shows `error_repo_refresh` when any repo fails and keeps the old data. Remove asks for confirm (`RepoDialog.Delete`) and deletes only the database row. A failed load leaves the list empty, not a spinner.
- Repo URL and index checks were hardened in an earlier commit (`34cdbcb7e`).

Phone checks for Courier:
1. Install an untrusted (sideloaded or private) extension: tap it, check the trust dialog. Decline (tap outside): it stays "Untrusted". Tap again: the dialog shows again. Trust: its sources appear in Browse and Search. Uninstall again: the sources leave Browse and Search.
2. With downloads in a source of that extension, uninstall: check the sources are gone. Note if downloads stay in Downloads and can still be opened.
3. Extension details: gear icon on a source with settings. Change a value, restart, check it stays. Check there is no clear/reset action.
4. Repos: add "not a url", add a good URL twice, add an unreachable URL, refresh with one repo down, remove with confirm.

## 24. Library screen and download engine audit (Fixer, 29 Dec 2026)

Compiled and JVM tests only: `build.ps1 :app:testDebugUnitTest spotlessCheck` BUILD SUCCESSFUL, 257 app tests (3 new), 0 failed, whole-repo `spotlessCheck` green (`Fixer Home/library-download-tests.log`). Commits `277de3a8c` (library) and `666b3f0f7` (download). Not run on a phone.
Fixed in code: global "Downloaded only" counts as an active filter; stale category index is guarded in selection/refresh/random; removed local source folders hide library entries on resume/restart; edited manga title renames its download folder; anime pause keeps items queued; retry/start wakes a running queue and requeues only failed items; restart job waits for the restored queue; network stop clears progress and pause state.
Phone checks: see `Fixer Home/TEST_NOTES.md` section 24 (library controls, empty states, download edge cases, local source). Gaps: no in-app add/remove local source action and the favorite row stays after folder removal; no separate Retry all failed button (Resume/start retries failed); title-edit download rename is manga only.

## 38. Manga detail screen, incognito mode, categories (Quill, 29 Dec 2026)

Fixed:
- Category save failure now shows a message (commits `4744471d4`). `SetMangaCategories` and `SetAnimeCategories` swallowed database errors. When the database is busy or fails, the detail screen now shows "Internal error" and the saved categories stay as before (the list reads from the database, so it stays correct).
- Copy link (long-press the browser icon) crashed when the source URL function threw (commit `678ccda27`). It now uses the safe helper and shows "Could not get the link" (new i18n-fox string `could_not_get_link`) when there is no URL. Share now shows "Unknown error" when the error has no text.
- New test `ChapterListOrderTest` (7 tests, commit `e2166b91d`): chapter sort by number, upload date, name and source order with both directions, and the unread, bookmarked and downloaded filters and their AND combination.

Manga detail, already correct:
- Chapter row shows title from the display mode (chapter number or name), unread dot, bookmark icon, date, read progress ("page x", only when not read), scanlator and the download indicator.
- Sort mode and direction are stored in `manga.chapterFlags` and survive a restart. Filters (unread, downloaded, bookmarked) are tri-state values stored the same way, combine with AND, and the scanlator filter is stored in excluded scanlators.
- Actions: swipe or selection mark read/unread, bookmark/unbookmark, mark previous as read, download start/stop, delete download, delete chapters (removes from database with confirm), selection mode read state. Mark read updates the tracker when the auto track setting is ALWAYS, asks with a snackbar on ASK, and skips on NEVER.
- Header: favourite on/off (adds to library, category dialog when needed, binds trackers), change category (favourite only), track (opens login settings when no tracker is logged in), share and open in WebView (HTTP sources only), refresh, download actions, migrate, settings, edit info, related mangas.
- Cover, author, description, status and genres come from the extension through `getMangaUpdate` and are saved in the database.

Gaps:
- Alternate titles: Mihon and Foxikku do not store or show alternate titles for manga. Nothing to show.
- The same share fallback is still missing in the anime detail screen (`AnimeScreen.kt`, `context.toast(e.message)`). Not changed (anime screen out of this round).
- Category delete: manga stay in the library, they are removed from the deleted category only (default category setting and the update/download category lists are cleaned by `DeleteMangaCategory`).

Incognito mode, already correct:
- The switch is in More. It is stored as an app key in shared preferences, so it survives a restart. A notification shows while it is on and has a disable action.
- Reader: history and last page/read state are not saved while incognito is on (`updateHistory`, `updateChapterProgress`), and tracker progress is not updated (`updateTrackChapterRead`). Per-extension incognito is also respected (`GetMangaIncognitoState`, `GetAnimeIncognitoState`).
- Player: history and seen state are skipped while incognito is on. Note: when a title has trackers, the player still tracks progress (upstream rule).

Categories:
- Create, rename and delete (confirm dialog) call the domain interactors and show "Internal error" on failure. Reorder is drag and drop; the new order is saved by `ReorderMangaCategory`.
- Delete keeps the manga in the library, removes them from the deleted category, renumbers the remaining order, and removes the id from the default category, update include/exclude, and download category lists.
- Adding/removing a manga from a category on its own (detail screen category dialog), from selection mode in the library (include/exclude tri-state dialog) and tab counts are in the library screen; not edited (Fixer's area).
- Exclude from update: settings > library uses tri-state include/exclude lists for manga and anime; `MangaLibraryUpdateJob` and `AnimeLibraryUpdateJob` apply include first and then remove excludes. A single category update updates that category only (exclude list does not apply to an explicit category update, as upstream).

Phone checks for Courier:
1. Manga detail: sort by number/date/name/source, both directions, restart and check order stays. Turn on unread, downloaded, bookmarked filters together, restart, check they stay. Set the scanlator filter.
2. Chapter actions: swipe read/unread, long-press selection: bookmark, mark read/unread, mark previous, download, delete download, delete chapters. Check delete chapters confirm and download indicator states.
3. Header: favourite on/off, change category (while in library), track with no account (opens settings) and with account (dialog), share, browser icon, long-press browser icon (copies link). Check a source with a broken URL function if you can build one: no crash, toast.
4. Incognito: More > Incognito mode on. Read a chapter: no new History row, last page not saved, tracker progress unchanged. Restart: incognito still on. Turn it off.
5. Categories: create, rename, drag to reorder, delete with confirm. Check the manga of the deleted category are still in the library and no longer in that category. Counts on library tabs. Settings > Library: exclude a category from update, then update all and check that category is skipped. Update one category from the library.
6. Fill the database or turn on airplane mode to force a category save failure if possible: check the "Internal error" toast and that the old categories remain.

## 39. Source browse screens, source switcher, global search (Quill, 29 Dec 2026)

Fixed:
- A source with no entries showed a blank grid in manga and anime browse. It now shows the "No results found" empty screen (`BrowseMangaSourceScreen.kt`, `BrowseAnimeSourceScreen.kt`). A source with no entries no longer looks stuck on a spinner: loading shows the loading screen only while `refresh` is Loading.
- Browse extension search bar typed into the wrong list. The Feed tab (page 0) shifted the page numbers, so the even/odd rule in `TabbedScreen` picked the opposite extension model: typing in Manga extensions searched Anime extensions and the text came from the other model. `BrowseTab.kt` now passes the two models in the slots that match the pages.
- Anime detail Share showed an empty toast when the error had no text. It now shows "Unknown error", like the manga one (`AnimeScreen.kt`).
- New test `SourceFilterCopyTest` (6 tests): manga and anime filter sheet copy into the fresh default list (text, checkbox, tri-state, select, sort, nested group, clamping, shorter source list).

Already correct in code:
- Browse source: toolbar Popular/Latest tabs switch the listing; the search bar path sets `Listing.Search` with the query and applies filters; the pager uses a new filter list per listing so a filter change reloads; PagingConfig page size 25 appends pages, and `NetworkToLocalManga` + `GetManga.subscribe` map each item to one local row, so no duplicates by URL and no gaps from paging.
- Filters: the sheet edits `state.filters`, Apply calls `search(query, filters)` with `SourceFilterCopy`, Reset reloads the source defaults and copies them into the listing. Filters are kept in the screen model while the screen lives (rotation keeps the screen model); a full close and reopen resets to source defaults (upstream behaviour).
- Loading and errors: first load shows the loading screen; a refresh error with no items shows the error screen with Retry and WebView/Help; an append error with items shows a snackbar with Retry (`retry()`, which retries the failed append); a refresh with items is not blocked.
- Anime source screen is the same model logic (side-by-side diff: only names, filter types and saved-search extras differ). Saved searches are manga-only.
- Episode list, episode sort and filter, and the video server choice live on the anime detail screen (episode list and filters checked in section 35). Video server choice is in the player (`PlayerViewModel`): the server list comes from the extension and the selected server is remembered per episode/source by the player; not changed.
- Source switcher: the Sources tab lists manga sources and the Sources tab shows anime sources as separate tabs (Browse has both Sources tabs). The last browsed source is saved per type (`lastUsedMangaSource`, `lastUsedAnimeSource`, app state keys in shared preferences, so they survive a restart) and shown in the "Last used" group. In incognito mode browsing a source does not update the last used source (by design, so the Sources list does not reveal browsing). Uninstalled extensions drop their sources because the source managers watch the installed extension flow (checked in section 36).
- Global search (manga and anime): one query runs `getSearchManga(1, query, filters)` per enabled source with a timeout; each source is its own async group with Loading, Success, or Error. One source failing or timing out only sets that group to Error; the others finish and stay visible. `MangaSearchStateLogic` / `AnimeSearchStateLogic` cover progress, total and the "only show with results" filter (tested earlier). Each group has its own retry (`retrySource`). Result cards open the manga or anime. Cancelling a job does not report an error.

Gaps:
- Filters, sort and query are not saved across a full close of a source browse screen (upstream Mihon behaviour). Saved searches exist for manga only.
- The Browse tab page itself is not saved across an app restart; the last used source and the library/sources tabs are.
- Video server choice was not changed or deep-checked this round.

Phone checks for Courier:
1. Test extension modes: popular OK, empty (no results), and error (network). Check manga and anime: loading screen, empty screen "No results found" (not a spinner, not a blank grid), error screen with Retry, and Retry loads. Scroll a long list (normal mode) to the bottom: spinner at the bottom, then more items, no duplicates.
2. Search bar in a source: type a query, check the results change. Open filters, change two filters, Apply: both apply. Rotate the phone: filters stay. Close and reopen: source defaults. Reset: values go back.
3. Browse > Manga extensions: type in the search bar, check the Manga extensions list filters (and not the Anime one). Do the same on Anime extensions.
4. Sources tab: browse a source, restart, check the last used source is on top; check in incognito mode it does not move. Uninstall an extension, check its sources leave both Sources tabs.
5. Global search from Browse: one phrase, wait for all groups, check results per source; with a failing source (test extension error mode) the other groups still show and the failed group shows its error with retry; tap a result and check it opens.
6. Anime detail: Share with a source that throws (if available): check the toast says "Unknown error". Check the video server list and that a chosen server is used.

## 40. Player in depth (Quill, 29 Dec 2026)

TabbedScreen audit: only TabbedScreen has the even/odd page rule. HistoriesTab is anime tab 0 and manga tab 1 and passes the matching query and model (correct). CategoriesTab, StatsTab, StorageTab and UpdatesTab do not enable the search bar, so they cannot mix the slots. BrowseTab was the only wrong one and is fixed (section 39).

Fixed:
- Source with no video: `loadHosters` threw `ExceptionWithStringResource` inside an uncaught coroutine, so the global uncaught handler showed the raw English message (or nothing when it had no text) and closed the player. It is now caught and shown as the translated message (`no_available_videos` / new `player_videos_load_failed`) and the player closes with the message. A failing server picked from the sheet now shows "Could not load this video. Try another server." and keeps the other servers listed; automatic fallback to the preferred or first valid video still runs.
- Server choice for the next episode: `loadVideo` saves the server name and quality index. On an episode change the player passes them to `loadHosters` when the new list has the same server name (`savedQualityFor`); otherwise it falls back to the preferred or first valid video as before.
- Audio and subtitle track choice: a track picked by hand is remembered by name (and Off), and the next episode picks the same name when it exists, before the language preference. If the track is missing, the language preference applies again.
- Subtitle and audio file that cannot be opened now shows "Could not open the subtitle file" / "Could not open the audio file" instead of nothing. mpv open errors (including a failed subtitle download URL) already show the mpv error text with the HTTP error in `PlayerObserver.efEvent`.
- External player: the fallback message "Cannot open episode" is now the translated `cannot_open_episode`; `setInitialEpisodeError` shows "Unknown error" when the error has no text.
- New test `HosterLoaderTest` (6 tests): preferred video first, first video with URL, skip ERROR and LOAD_VIDEO states, skip empty URL, no usable video returns (-1, -1).

Already correct in code:
- Quality sheet: hosters list with Ready, Loading, Error and Idle states; a lazy (Idle) hoster loads when tapped and then shows its videos; an Error hoster stays listed with its state and is not selectable; selecting a video pauses, loads, updates the selected index and dismisses the sheet.
- Subtitle controls: secondary subtitle, delay (`subtitlesDelay`, `subtitlesSecondaryDelay`), font, size/scale, border, colours, style, justification, position (`subtitlePos`), ASS override, speed, all saved in SubtitlePreferences and applied through mpv properties. Audio preferences (preferred languages) saved in AudioPreferences.
- Gestures and controls (settings in GesturePreferences/PlayerPreferences): volume and brightness on each side with swap option, horizontal seek gesture, double tap left/centre/right with per-area action and seek length (`skipLengthPreference`, `seekAmountForward/Back`), lock controls, rotation lock (`cycleScreenRotations`), resize mode (`aspectState`), screenshot (`picture_saved` toast).
- Playback: audio focus loss / pause on call via mpv `pause` and Android audio focus in the player; background play (`pauseOnTheFeed`/media session), picture in picture (`enablePip`, `pipOnExit`, toasts), external player intents, progress saved on exit (`saveCurrentEpisodeWatchingProgress`) and on non-config change.
- Gesture math and orientation already have tests (`GestureMathTest`, `PlayerOrientationTest`, `VideoAspectTest`, `TrackSelectTest`).

Gaps:
- The global `Thread.setDefaultUncaughtExceptionHandler` in `PlayerActivity.onCreate` is not restored after the player closes (upstream Aniyomi style). Not changed this round.
- Picture in picture, background play, audio focus and call handling were read in code only, not tested on a device.
- Manual server/video memory matches by server name and quality index, so a server that reorders quality between episodes falls back to the automatic choice.

Phone checks for Courier (see `.agents/courier.md` for the anime repo):
1. Anime repo `https://raw.githubusercontent.com/yuzono/anime-repo/repo/index.min.json`: add it, install an anime extension, open an anime and an episode.
2. Quality sheet: pick another server/quality, check it reloads; go to next episode and check the same server is picked. Tap a broken server: message and other servers still listed.
3. Tracks: change audio and subtitle, check they hold; go to next episode with the same tracks and check they stay. Change subtitle delay, font size, style and position; check they apply and stay. Add a bad subtitle file: check the message.
4. Gestures: brightness and volume left/right, swap; double tap left/centre/right with a changed seek length; hold the forward/back buttons with their settings; lock, rotation lock, resize mode, screenshot.
5. Playback: pause on call / audio focus loss and resume; background play off and on; PiP; external player; exit back to episode list and check the saved position.
6. Failure: episode with no video (source returns empty video list) -> toast naming the problem and player closes; episode URL that fails -> mpv error message; subtitle URL that fails -> message.

## 40. Download page validation, temp cleanup, SAF free space, extension strings and backup export (Fixer, 29 Dec 2026)

Compiled and JVM tests only: `build.ps1 :app:testDebugUnitTest spotlessCheck` BUILD SUCCESSFUL, 272 app tests (3 new), 0 failed, whole-repo `spotlessCheck` green (`Fixer Home/download-fixes-tests5.log`). Commits `65a2eec10` (download), `e2822e12c` (extension strings), `4ad60df61` (backup test).
Fixed in code:
- A page that is HTML (status 200) or cannot be decoded now fails the chapter with `decode_image_error`. Every page is checked before rename and before it enters the CBZ. Existing same-name leftovers are validated and deleted when invalid. A failed chapter is ERROR, not downloaded; the final folder/CBZ is removed.
- Chapter and episode `_tmp` folders are deleted on cancel and on a final failure. Pause keeps `_tmp` for resume. Retry starts clean. Cancel no longer pauses first, so the item does not stay queued.
- `DiskUtil.getAvailableStorageSpace` resolves the SAF tree/document ID to the real storage volume, then reads `StatFs`, so the 200 MB low-space warning runs for the default SAF download folder. `DownloadFilesTest` covers the threshold and non-image page rejection.
- The five extension failure strings now use `i18n-fox` (`FXMR`); the upstream `i18n` base copy is removed; wording is unchanged.
- Backup export was already covered for a full backup (library, categories, settings), decode/validate, restore on a clean profile and write failure (file deleted and error rethrown). Added an empty-library export test in `BackupCreatorTest`; `BackupRestorerTest` covers restore on a clean profile.

Phone checks (none done yet):
1. Bad pages: source returns HTTP 200 HTML for a page. Start a chapter download. Check: chapter error, not downloaded, no CBZ/final folder, no HTML saved as `.jpg`, no `_tmp` left. Fix the page and retry: it downloads.
2. Temp cleanup: cancel a slow chapter (and episode if available). Check: `_tmp` is gone and other queue items keep running. Force a final failure with airplane mode: `_tmp` is gone. Turn network on and retry: clean start and finish.
3. Pause/resume during a slow download: item resumes and finishes, no error.
4. Free space: about 150 MB free with the default SAF download folder: low-space warning shows and no download starts. Free above 200 MB: download works.
5. Extension failure toasts (install failed, downgrade, unsigned, signature mismatch, copy failed): text shows in the current language.
6. Backup export full: library with entries, categories and settings -> export -> restore on a clean profile -> entries, categories and settings come back.
7. Backup export empty library on a clean profile: writes without error and restores clean.
8. Backup export write failure (unwritable target or full storage): error shows and no partial file stays.

## 41. Player on mpv-android-lib 0.1.14 (Quill, 29 Dec 2026)

Library: `io.github.secozzi:mpv-android-lib:0.1.14` (Maven Central). `com.github.jmir1:ffmpeg-kit:1.18` stays, same as Anikku. The old `aniyomi-mpv-lib` and its `MPVLib` singleton are gone.

Ported from Anikku v0.2.1 (`komikku-app/anikku`, master commits `8d8636c409ac`, `cb3988f6236b`, `c97002bbb161`, `80369e8934fc`, `6261ab8166a4`, `80c01aba4b1b`, `1777eccb5431`, `d22833a13373`):
- Instance API: `MPV` is created and owned by `PlayerViewModel` (`config`, `config-dir`, shader/icc cache, `keep-open`) and closed in `onCleared()`. `AniyomiMPVView` extends the new `BaseMPVView` and gets the instance through `init(mpv)`; `BaseMPVView` attaches and detaches the surface. `PlayerObserver` implements `MPV.EventObserver` and `MPV.LogObserver`; `MPV_EVENT_END_FILE` reads `file_error` and adds the HTTP error text. The panels, sheets, gesture handler and custom buttons receive the `mpv` instance instead of calling the singleton. `proguard` keeps `is.xyz.mpv.**` members.
- Copy mpv files on app resume: new `MpvConfig` copies scripts, script-opts, shaders, fonts, `aniyomi.lua`, `custombuttons.lua`, `cacert.pem` and `fonts.conf` on `MainActivity.onResume`. It has a `SupervisorJob` and exception handler, defers while a player lives, replays a deferred request, and `PlayerActivity` awaits the copy (5 s timeout) before `player.init(mpv)`.
- IO context: `EpisodeLoader` runs hoster list, video list and video URL resolution in `withIOContext`.

Already in the tree, kept: system font fallback (`fonts.conf` with `/system/fonts` and `/product/fonts`, settings switch and system font list in the subtitle typography card). Its `fonts.conf` write moved into `MpvConfig`; no new commit was needed for it.

Skipped: download part of "Add option to skip invalid tracks". `Downloader.kt`, `DownloadPreferences.kt` and `SettingsDownloadScreen.kt` are Fixer's files. A pure `TrackFilter` helper (http-only check, parallel, cancellation rethrown, a failed check drops the track) and `TrackFilterTest` (7 tests) are added so the logic can be tested on the JVM; Fixer can call it from `getFFmpegOptions` with his HEAD/ranged GET check.

AngelKrak `mpv-android-lib` v0.2.1 (GitHub release `AngelKrak/mpv-android` tag `v0.2.1`, `mpv-android-lib-v0.2.1.aar`): same classes and method signatures as official 0.1.14 (`MPV`, `BaseMPVView`, `MPVNode`, `Utils`, no `MPVLib`), native libs bundle FFmpeg 9.1 inside `libmpv.so`. `:app:assembleDebug` succeeds with the AAR (`build-check66.log`). Not adopted: playback on a device could not be checked here, so the build stays on official v0.1.14 until Courier confirms v0.2.1 plays on the emulator.

Checks: `:app:compileReleaseKotlin` GREEN (`build-check67.log`), full `:app:testDebugUnitTest` GREEN 279 tests incl. `HosterLoaderTest` 6, `TrackFilterTest` 7, `TrackSelectTest` 5 (`test-check19.log`), whole-app `:app:spotlessCheck` GREEN (`spotless-check72.log`). Lock removed. No device test.

Phone checks for Courier (anime repo: https://raw.githubusercontent.com/yuzono/anime-repo/repo/index.min.json):
1. Open an anime and play an episode. Video must show, sound must play, pause/seek/next episode must work. No crash on open or on exit.
2. Switch server and quality; go to next episode and check the same server is picked. Tap a bad server: message shown, other servers still listed.
3. Audio and subtitle tracks: switch, check audio and subtitles change; next episode with the same tracks keeps the manual choice. Subtitle delay, size, style, position and colours change and stay.
4. Add a bad subtitle file: message "Could not open the subtitle file".
5. Episode with no video: toast names the problem and the player closes (no black screen). Episode URL that fails: mpv error message with HTTP text.
6. Pause on call and on lost audio focus, resume after; background play off and on; picture in picture; external player; lock, rotation lock, resize mode, screenshot.
7. mpv files: add a script or font in settings, close and reopen the app, play again and check the file is used (copy on resume). With the player open in PiP, resume the app and check no crash.

## 42. mpv library evaluation and external subtitle message (Quill, 29 Dec 2026)

- AngelKrak mpv-android-lib v0.2.1 (FFmpeg 9.1) fails on open: `UnsatisfiedLinkError: library "libpostproc.so" not found`. Its AAR ships only libmpv, libplayer, libxml2 and libc++; no libpostproc.so. We stay on `io.github.secozzi:mpv-android-lib:0.1.14` (FFmpeg 7.1, needs aniyomi-ffmpeg-kit 1.18, minSdk 21, 4 ABIs, libmpv/libplayer/libpostproc/libxml2). Foxikku minSdk 26, compileSdk 37.
- midasvo/libmpv-android: `io.github.midasvo:libmpv:1.5.1` (15 Dec 2026), mpv 0.42.0, FFmpeg 9.1, libplacebo 7.387.0, dav1d 1.5.5, curl 8.24.0, mbedTLS 3.6.8. AAR 53 MB, self-contained per ABI: libmpv, libplayer, 7 libav*.so, libc++_shared; ABIs arm64-v8a, armeabi-v7a, x86, x86_64; minSdk 26; needs compileSdk >= 37 (we have 37.2). Package `dev.jdtech.mpv`, class `MPVLib` (create/init/destroy/attachSurface/detachSurface). No BaseMPVView. EventObserver is event(id), eventEndFile(reason, errorInt), eventProperty(...), logMessage(...); no event(id, node); `file_error` HTTP text not in the event. New extensions: commandAsync, property flows, eventFlow (MpvPlayerEvent.EndFile(reason, errorInt)), MpvNode. The bundled libav*.so names clash with jmir1 ffmpeg-kit 1.18 (same 7 libs, libc++_shared) -> cannot package both as-is; AnimeDownloader uses ffmpeg-kit. Verdict: moderate port, needs own SurfaceView and Observer rewrite, drops the file_error text unless taken from the log. Not adopted.
- Aryan447/mpv-android-lib: `io.github.aryan447:mpv-android-lib:0.1.2` (KMP; Android artifact `io.github.aryan447:mpv-android-lib-android:0.1.2`, 21 Dec 2026). mpv 0.42 line, FFmpeg pinned n9.0.2, same `is.xyz.mpv` package and API shape as 0.1.14 (MPV(context,...), BaseMPVView, EventObserver.event(id, MPVNode), propFlow). AAR 80 MB, self-contained per ABI: libmpv, libplayer, 7 libav*.so, libc++_shared; 4 ABIs; minSdk 24; minCompileSdk 36. Same libav*.so clash with ffmpeg-kit. Verdict: mostly mechanical port; not adopted.
- External subtitle fix: `addSubtitle` now uses `mpv.commandNode("sub-add", ...)`; `null` means mpv could not open the file, and the existing translated `player_subtitle_open_failed` toast shows. Compile debug GREEN (`build-check68.log`), spotless GREEN (`spotless-check73.log`). Not tested on a device.

## 43. libmpv 0.42.0 built against FFmpeg 7.1 from ffmpeg-kit 1.18 (Quill, 29 Dec 2026)

Build experiment (Andrea's go): the player now uses a local AAR, `app/libs/mpv-android-lib-0.1.14-foxikku.aar`, in place of `io.github.secozzi:mpv-android-lib:0.1.14` (Maven). No player Kotlin/Java code changed: the AAR keeps the 0.1.14 classes (`is.xyz.mpv.MPV`, `BaseMPVView`, `MPVNode`, `Utils`), `libplayer.so`, `libxml2.so`, `libpostproc.so` and `cacert.pem`. Only `libmpv.so` for each of the 4 ABIs is new.

How it was built (scripts in `scripts/libmpv/`):
- Base: `Secozzi/mpv-android` tag `v0.1.14` buildscripts, NDK r27c, API 21, 16 KB page alignment (`-Wl,-z,max-page-size=16384`).
- mpv `v0.42.0` (same release line as midasvo/Aryan447), libplacebo `v7.387.0`, libass `0.17.5`, lua 5.2.4, libunibreak 6.1, harfbuzz 13.0.1, fribidi 1.0.16, freetype 2.14.2, fontconfig 2.17.1, libxml2 2.15.2 (kept as shared library, same as 0.1.14). All other libraries are static inside `libmpv.so`.
- FFmpeg is not built: FFmpeg n7.1 headers compile mpv, and mpv links against the 7 `libav*.so` + `libc++_shared.so` of `com.github.jmir1:ffmpeg-kit:1.18` (its `libavcodec.so` reports 61.19.100, i.e. n7.1). The new `libmpv.so` ships no `libav*.so`, so the downloader (ffmpeg-kit) is untouched.
- Built in Docker (Ubuntu 26.04 image) with the `buildscripts` file changes: `depinfo.sh` (pinned versions, ffmpeg out of `dep_mpv`), `download-deps.sh` (only the needed sources), new `scripts/ffmpegkit.sh` (writes FFmpeg headers, copies ffmpeg-kit `.so` and writes the 7 `.pc` files into the ABI prefix), `mpv.sh` (calls `ffmpegkit.sh`), `buildall.patch` (exports `prefix_name`).

What changed in the repo:
- `app/libs/mpv-android-lib-0.1.14-foxikku.aar` (14,218,486 bytes): 0.1.14 AAR with the 4 new `libmpv.so` (arm64-v8a 7,935,888; armeabi-v7a 7,246,496; x86 7,766,336; x86_64 8,023,576 bytes).
- `app/build.gradle.kts`: `implementation(files("libs/mpv-android-lib-0.1.14-foxikku.aar"))` replaces `implementation(aniyomilibs.mpv.lib)`.
- `gradle/aniyomi.versions.toml`: removed the `mpv-lib` version and library entry.
- `scripts/libmpv/`: README, Dockerfile, prepare.sh and the changed build scripts for a rebuild.

Static checks on the built files:
- `NEEDED` of the new `libmpv.so` is the same 16 entries as the 0.1.14 `libmpv.so` (libavcodec, libavdevice, libavfilter, libavformat, libavutil, libswresample, libswscale, libxml2, libc++_shared, libc, libm, libz, libdl, libandroid, libEGL, libOpenSLES); `LOAD` segments align to 0x4000.
- All 4 ABIs: every dynamic symbol the new `libmpv.so` needs is provided by ffmpeg-kit 1.18, `libxml2.so`, `libpostproc.so` or the Android system libraries; only the weak `memfd_create` is unresolved, same as 0.1.14.
- Every symbol `libplayer.so` needs from `libmpv.so` is still exported; the only removed export is `pl_log_create_364` (unused).

Checks run (build lock held and removed):
- `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest :app:spotlessCheck` GREEN, BUILD SUCCESSFUL in 12m 24s (`Quill Home/build-check74.log`); 279 app unit tests, 0 failed, 0 errors, 0 skipped; spotlessCheck green.
- `./gradlew :app:assembleDebug` GREEN, BUILD SUCCESSFUL in 6m 12s (`Quill Home/build-check75.log`); the arm64 APK has one `libmpv.so` of 7,935,888 bytes and the ffmpeg-kit `libav*.so` unchanged (13,516,616 libavcodec etc.).

Risk and phone checks (none done yet):
1. Not tested on a device in this step. Courier: play an episode (video + sound), seek, next episode, clean exit; HLS stream seek and quality switch; audio/subtitle tracks, subtitle delay/size/style/position and external subtitle file; bad subtitle file message (`player_subtitle_open_failed`); download an episode (ffmpeg-kit still works); mpv scripts/fonts copied on resume.
2. `libplayer.so` is still the 0.1.14 JNI wrapper (same classes). If the emulator shows any player start failure, the next step is rebuilding `libplayer.so` against the mpv 0.42 headers.
3. `libmpv.so` is about 1.7 MB larger than the 0.1.14 one (arm64: 7.94 MB vs 6.20 MB); the APK grows by about the same.

## 44. mpv 0.42 cleanup: aspect option and calls after mpv close (Quill, 29 Dec 2026)

Courier emulator test on 8443 (07b716209) passed all player checks (play, HLS seek, tracks, external subtitle and toast, ffmpeg-kit download, mpv script/font copy). Andrea keeps mpv 0.42. Two small fixes from the logcat:

- Resize mode aspect: mpv 0.42 warns on `video-aspect-override=-1`. In the v0.42.0 source the option `video-aspect-mode` named in the warning does not exist; the real options are `video-aspect-override=no` (value -2) and `video-aspect-method=container`. `VideoAspect.aspectOverrideValue` now returns `Double?`: `null` for Fit and Crop, the screen ratio for Stretch. New helper `MPV.setAspectOverride` (PlayerUtils.kt) sets `video-aspect-override=no` and `video-aspect-method=container` for null, or `video-aspect-override=<ratio>` for Stretch. Same behaviour as -1 before, no warning.
- `E mpv: libmpv is not initialized`: the text is in `libplayer.so` and is logged by any JNI property/command call on an `MPV` whose handle is closed (`nativeDestroy`), not before init (the instance is created and initialized in `PlayerViewModel` before any read). New helpers `MPV.ifInitialized()` and `MPV.whenInitialized {}` (PlayerUtils.kt). Guarded: all property getters/setters in `AniyomiMPVView` (plus an override of `surfaceChanged`, where BaseMPVView sets a property without a check); PlayerViewModel constructor reads, track/chapter reads, decoder, add audio/subtitle, seek, aspect change and the async `init`/`updateEpisode` mpv writes; PlayerActivity `setVideo`, `setHttpOptions`, `torrentLinkHandler`, `setupCustomButtons`, `onPause` stop, `executeMPVCommand`, `fileLoaded`, `setMpvOptions`, `setMpvMediaTitle`.

Tests: `VideoAspectTest` now expects `null` for Fit and Crop. Checks with build lock (log `Quill Home/build-check77.log`): `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest :app:spotlessCheck` BUILD SUCCESSFUL in 6m 3s, exit 0; 279 tests, 0 failed; spotless green. Lock removed. No APK built, no push.

Phone check for Courier: player plays and seeks the same as 8443; resize mode Fit/Crop/Stretch still changes the picture as before; logcat shows no `Setting video-aspect-override to -1 is deprecated` line and no `E mpv: libmpv is not initialized` line when opening or closing the player.

## 45. libplayer.so rebuilt against mpv 0.42.0 and the Pixel 8 subtitle report (Quill, 29 Dec 2026)

### libplayer.so

`app/libs/mpv-android-lib-0.1.14-foxikku.aar` now holds a `libplayer.so` for all 4 ABIs built against the mpv 0.42.0 headers instead of the mpv 0.41.0 headers of 0.1.14. Source: unchanged `Secozzi/mpv-android` v0.1.14 `lib/src/main/jni` (same Java/Kotlin API, no app code change). Flags: NDK r27c, API 21, `c++_shared`, `APP_SUPPORT_FLEXIBLE_PAGE_SIZES=true`. Headers: mpv v0.42.0 and FFmpeg n7.1. Linked as before: the AAR `libmpv.so`/`libxml2.so`/`libpostproc.so`, ffmpeg-kit 1.18 `libavcodec.so`, `libswscale.so`, `libc++_shared.so`, and the Android system libraries. No own `libav*.so`, so anime downloads with ffmpeg-kit are unchanged.

- Script `scripts/libmpv/libplayer.sh` (inputs, steps in `scripts/libmpv/README.md`). AAR: 13,814,937 bytes, sha256 `fa87f930b2e09e847e9c020dc61978a3d8f25580325082e608584454da72047b`, same 21 entries, same name, no Gradle change.
- Static checks, 4 ABIs: 10 `NEEDED` entries, same as the 0.1.14 `libplayer.so`; `LOAD` aligned to 0x4000; 20 exported `Java_is_xyz_mpv_*` JNI functions; 18 `mpv_*` imports, all exported by the new `libmpv.so`.
- The new wrapper is code-identical to the 0.1.14 one: the mpv client API (`mpv_format`, `mpv_event_id`, `mpv_event`, `mpv_node`) did not change between mpv 0.41.0 (in 0.1.14) and 0.42.0. Only the ELF build-id differs (19 bytes; same sizes: 34,480 / 24,204 / 29,436 / 33,552). The AngelKrak v0.2.1 `libplayer.so` is also the same code (only FFmpeg version symbols differ).
- Checks with build lock (log `Quill Home/build-check78.log`): `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest :app:spotlessCheck` GREEN, 279 tests, 0 failed, spotless green. Not device-tested. No APK built, no push.

### Subtitles on the Pixel 8 (v0.9.0 report "subtitles don't work")

Emulator build 8443 (same mpv 0.42, `07b716209`) showed HLS subtitles, track pick/untick and an external `.srt`. Read the code for what can differ on a real phone (no fix confirmed, no player code changed this round):

- Wrapper ruled out (above). All `sub-*` options the app sets exist in mpv 0.42.0: `sub-delay`, `sub-speed`, `secondary-sub-delay`, `sub-font`, `sub-font-size`, `sub-bold`, `sub-italic`, `sub-justify`, `sub-color`, `sub-back-color`, `sub-border-color`, `sub-border-size`, `sub-border-style`, `sub-shadow-offset`, `sub-pos`, `sub-scale`, `sub-ass-override`, `sub-ass-justify`, `sub-fonts-dir`, `osd-fonts-dir`, `sub-ass-force-margins`, `sub-use-margins`. Colours are `#AARRGGBB`; mpv 0.42 `parse_color` reads `#[AA]RRGGBB`, so the colours are correct. `video-aspect-override=no` + `video-aspect-method=container` is mpv's own default, not a subtitle cause.
- Track selection: `PlayerViewModel.loadTracks()` reads `track-list` on the UI thread (`viewModelScope` Main.immediate), `onFinishLoadingTracks()` sets `sid`/`secondary-sid` right after `fileLoaded` (or after `sub-add` when the source lists external tracks). Tapping a track in the sheet writes `sid` again (`selectSub`). The sheet code is fine.
- Fonts (most likely to differ): libass uses the fontconfig provider (`sub-font-provider=auto`). The app writes `files/mpv/fonts.conf` in `MpvConfig.writeFontsConf` on app resume (not when the player opens): dirs `/system/fonts`, `/product/fonts`, `files/mpv/fonts`, cache `files/cache`; aliases `Sans Serif` -> `Roboto`, `Noto Sans`; `monospace` -> `Droid Sans Mono` (no longer on Android). App `sub-font` default is `Sans Serif` (mpv 0.42 default is `sans-serif`). `PlayerActivity.setupPlayerMPV` sets `sub-fonts-dir`/`osd-fonts-dir` after `player.init(mpv)`. If fontconfig on the phone finds no usable font, libass draws no text for HLS WebVTT/SRT tracks (they have no embedded fonts). Log lines to look for: `Using font provider fontconfig`, `No usable fontconfig configuration file found`, `No valid fontconfig configuration found!`, `Failed to load fontconfig fonts!`, `can't find selected font provider`.
- Hardware decode: the emulator log had `h264_mediacodec: Both surface and native_window are NULL`, so the emulator played in software. A Pixel 8 normally uses MediaCodec. mpv 0.42 replaced the ASS bitmap packer (`sub/packer.c`, `mp_sub_packer_pack_ass`) and changed `sd_ass.c`. Test with Decoder = SW to see if subtitles appear.
- Forced margins: Foxikku hardcodes `sub-ass-force-margins=yes` and `sub-use-margins=yes` (Anikku has a preference, default off). Subtitles are placed in the black bars; `sub-pos` (default pref 100) and `sub-scale` (default pref 1.0) come from the phone's saved preferences.
- User `mpv.conf`: the app writes the Advanced > MPV config text to `files/mpv/mpv.conf` and starts mpv with `config=yes`. A line like `sub-visibility=no`, `no-sub`, `sub-ass=no` or `sid=no` there hides subtitles. For downloaded files `setMpvOptions()` also applies `MPV_ARGS_TAG` metadata options at file-loaded.

For Courier (emulator) and Andrea (Pixel 8), see `.agents/courier.md` [18:32]: the same episode as 8443, fresh install (clear app data) to drop old subtitle prefs, sheet list, tap a track, external `.srt`, Decoder SW, reset Typography/Misc, and a `logcat -s mpv` capture with verbose logging on for the first 30 s.

## 46. Subtitle fonts made robust, font log lines, fallback (Quill, 29 Dec 2026)

Andrea on the Pixel 8 (v0.9.0): the subtitle sheet lists the tracks, but no text is drawn on the video. Tracks are found and loaded, so the font path (libass + fontconfig) is the top cause. No phone test yet; not device-tested.

- `MpvConfig.writeFontsConf` rewritten and `MpvConfig.ensureFontsConf()` added. `PlayerActivity.setupPlayerMPV` now calls it right before `player.init(mpv)` (after the copy await), so `files/mpv/fonts.conf` is rewritten on every player start, also when the copy on app resume was skipped, deferred or timed out. `copyFiles()` (MainActivity onResume, so also after every update) still writes it.
  - `<dir>` entries only for readable directories: `/system/fonts`, `/product/fonts`, `files/mpv/fonts` (app fonts). Missing or unreadable directories are left out.
  - Cache dir moved to `cache/fontconfig` (its own folder), created if missing.
  - Aliases: `serif` -> Noto Serif, Roboto, ...; `sans-serif` and `Sans Serif` -> Roboto, Roboto Flex, Noto Sans, Google Sans, Droid Sans, DejaVu Sans; `monospace` -> Roboto Mono, Droid Sans Mono, Noto Sans Mono, DejaVu Sans Mono.
  - A weak `<match target="pattern">` rule appends the sans families as a last fallback to every font pattern, so an unknown family (Arial, a fansub font) still resolves to a font on the phone.
  - Log line each time: `Subtitle fonts: fonts.conf=<path> (written=..); /system/fonts (N fonts), /product/fonts (M fonts), ...`; or WARN `fontconfig found no font files` with the dirs checked.
- Which font libass picked: `msg-level` is now `all=warn,sub/ass=info` (or `all=v` with verbose logging), so libass info lines always reach logcat: `Using font provider fontconfig`, `fontselect: (family, bold, italic) -> /path/font.ttf, index, name`. `PlayerObserver` copies every libass/fontconfig line to tag `SubtitleFonts` and calls `PlayerActivity.onSubtitleFontLog`; failures (`No usable fontconfig`, `No valid fontconfig`, `Failed to load fontconfig`, `can't find selected font provider`, `failed to find any fallback`) log WARN `Subtitle fonts: libass reports a font problem: ...`.
- Fallback to plain text: if no font file is readable in any configured dir at player start, or libass reports one of the fontconfig failures above, the app sets `sub-ass-override=strip` once (if the user did not choose the ASS force override), so ASS styling is dropped and plain text uses the app `sub-font`. A WARN line says when this happened. On a normal device with fonts the fallback never runs. Note: if zero fonts exist at all, even plain text cannot be drawn; then the `Subtitle fonts:` log line shows which dirs were empty.
- Diagnostics for the phone: on every `sid` / `hwdec-current` change PlayerActivity logs INFO `Subtitle state: sid=.. hwdec-current=.. sub-visibility=.. sub-ass-override=.. sub-font=..`.
- Hardware decode theory (MediaCodec on the Pixel 8 + mpv 0.42 `sub/packer.c`): not confirmed and not tested on a phone. The emulator plays with software decode (`h264_mediacodec: Both surface and native_window are NULL`), so it cannot show the difference. Test on the phone: tap Decoder in the player and turn hardware decoding off (or pick the software decoder), replay the same episode: do subtitles show? The `Subtitle state` line shows which decoder is active (`hwdec-current`). No `hwdec=no` is forced by the app: that would slow down every video with subtitles and the cause is not proven.
- Checks with build lock (log `Quill Home/build-check79.log`): `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest :app:spotlessCheck` GREEN (BUILD SUCCESSFUL in 49s), 279 tests, 0 failed, spotless green. No APK, no push, no release.

## 47. Pixel 8 0.9.1 report: other-language subtitles and Auto decoder (Quill, 29 Dec 2026)

Andrea on the Pixel 8 (0.9.1, build 8449): (A) subtitles in other languages do not work and sometimes no subtitle shows on any track; (B) the player Decoder setting does not stay on Auto. No phone test yet.

### A. Subtitle language matching and fallback

Found causes in the code:
- `PlayerActivity.setupTracks()` sent source subtitle/audio tracks with `sub-add <url> auto <lang>` / `audio-add <url> auto <lang>`. That puts the language value in the *title* argument only; mpv's language tag stays empty. The track list then shows the code (for example `it`) as the title and `track-list/N/lang` is empty. `TrackSelect.containsLang` only compared the title with the full language name ("Italian", "italiano"), so a code-only title (`it`, `en`) never matched. On the emulator the fallback picked the first track (English), so it looked fine. Now `setupTracks()` passes the value as title and language (`sub-add url auto <lang> <lang>`, same for audio).
- `TrackSelect.containsLang` used the regex `\b<iso3>|<lang>\b` and only matched the full English/local name in the title. It missed 3-letter bibliographic tags that containers use (`fre`, `ger`, `chi`, `dut`, ...) against a 2-letter setting (`fr`, `de`, `zh`, ...), and codes in the title. New matching builds normalized keys per language: the raw setting, `locale.language`, `iso3Language`, the English display name and the local display name; for the track it checks the language tag and the title words (so `it`, `eng`, `German`, `Italiano` all match). `en`/`eng` and `fr`/`fre`/`fra` match each other through the English display name.
- When no preferred language matched, `onFinishLoadingTracks()` took `subtitleTracks.firstOrNull()`, which could be a blacklisted, forced-only or signs/songs track. New `TrackSelect.getFallbackTrackIndex()` skips the blacklist and lines containing forced/signs/songs/commentary/sdh, then picks the first usable track.
- The selected subtitle is now logged under the `Subtitle state` prefix: `Subtitle state: chosen sid=.. lang=.. title=.. by=preferred|manual|fallback|off` (PlayerViewModel). `PlayerActivity.logSubtitleState` also logs `sub-lang`, `sub-title`, `hwdec` (requested), `hwdec-current` and the existing `sub-visibility`/`sub-ass-override`/`sub-font`.
- The subtitle sheet still selects two tracks (first tap = primary #1, second tap = secondary #2, as upstream: footer says secondary subtitles have no ASS styling). Not changed.
- mpv `slang`, `sub-auto` and `sub-codepage` are not set by the app (mpv defaults). The HLS/demuxer track list is the same for all languages; the difference was the empty language tag above.

### B. Decoder Auto does not stay Auto

Found cause: `PlayerViewModel.getDecoder()` set `_currentDecoder` from `activity.player.hwdecActive` (`hwdec-current`, the decoder really in use), not from the requested `hwdec` property. With `hwdec=auto`, mpv reports `hwdec-current=mediacodec-copy` (or `no` when hardware decode fails), so `getDecoderFromValue()` turned Auto into `HW` (or `SW`) and the chip in the More sheet moved by itself. No preference is written on decoder failure; `pref_try_hwdec` is only written by the Settings switch and read in `AniyomiMPVView.init` (`auto`/`no`).

Changes:
- `PlayerViewModel.getDecoder()` now reads `hwdec` (requested mode); `updateDecoder()` also sets the state directly. New `activeDecoder` state gets `hwdec-current` from PlayerActivity (`hwdec-current` event calls `updateActiveDecoder`), separate from `currentDecoder`.
- More sheet chips now list `Decoder.Auto` (`auto`) instead of `AutoCopy` (`auto-copy`, hidden because it had the same "Auto" title); values are Auto, SW, HW, HW+. The requested mode stays selected; the real decoder is shown on a small line under the chips: `<Hardware decoding label>: <hwdec-current>`.
- `Subtitle state` log now contains both `hwdec=..` and `hwdec-current=..`.

Hardware decode note: courier saw `hwdec-current=mediacodec-copy` on the AVD. If the Pixel 8 still shows no subtitle text, compare `hwdec-current` with the chips (Auto selected) and the `Subtitle fonts` lines; the app no longer hides the real decoder behind the Auto chip.

### Checks

Checks with build lock (log `Quill Home/build-check80.log`): `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest :app:spotlessCheck` GREEN (BUILD SUCCESSFUL in 1m 13s, GRADLE_EXIT=0), 282 tests (3 new in `TrackSelectTest`: code in title with empty tag, `de` vs `ger`, fallback skips forced/blacklisted), 0 failed, spotless green. Lock removed. No APK, no push, no release.

For Courier: see `.agents/courier.md`. Test on emulator and phone: set Preferred languages to `it`, play an episode with English and Italian subtitles; check the Italian track is chosen and the log has `Subtitle state: chosen sid=.. lang=.. title=.. by=preferred` and `current-tracks/sub/lang` not empty; play an episode with only another language and check the fallback skips Signs/Forced tracks and logs `by=fallback`; in More, select Auto and check Auto stays selected while the line under it shows the real decoder (`mediacodec-copy`, `no`, ...); logcat `Subtitle state` now has `hwdec=auto hwdec-current=...`; tapping Off still turns subtitles off.

## 48. FFmpeg 9.1 (FFmpegKitNext 9.1.0) and mpv 0.42.0 rebuilt against it (Buffy, 30 Dec 2026)

Andrea asked to move Foxikku from FFmpeg 7.1 to FFmpeg 9.1 with our own build, keep libmpv 0.42.0 on the same FFmpeg, and keep the app stack working. Not tested on a device in this step.

### 1. Fork check (no maintained fork builds FFmpeg 9.1)

- `jmir1/ffmpeg-kit` (source of `com.github.jmir1:ffmpeg-kit:1.18`): FFmpeg n7.1, release 1.18 (2 Oct 2025), last push 2 Oct 2025. Built from `aniyomi-mpv-lib` v1.18.n `buildscripts` (FFmpeg n7.1, mbedtls, dav1d, libxml2).
- `arthenica/ffmpeg-kit-next` (FFmpegKitNext, official continuation, active): v9.0.2 (24 Oct 2026) and main build against FFmpeg n9.0.2 (`scripts/source.sh`), source only, no prebuilt AAR; Android build with `android.sh` (non-Nix) or Nix profile `android-r27d`. Same `com.arthenica.ffmpegkit` Kotlin API. No 9.1 yet.
- Other AARs seen: `lunardoesdev/ffmpegkitnext-for-wednesday` (FFmpegKitNext 9.0.0 AAR), `harley654321/ffmpeg-aar-builder` (FFmpegKitNext 9.0.2, arm64-v8a only), `akashskypatel/ffmpeg-kit-builders` (FFmpegKit 9.0.1), `ipsilondev/ffmpeg-kit-lgpl-android` (FFmpeg n6.0). None on 9.1.
- Decision: base on FFmpegKitNext v9.0.2 (maintained, already on FFmpeg 9.x wrapper code) and bump its FFmpeg tag from n9.0.2 to n9.1. jmir1's 7.1 wrapper would need a full fftools port.

### 2. FFmpegKitNext 9.1.0 AAR (4 ABIs)

- `app/libs/ffmpeg-kit-next-9.1.0.aar`, 48,655,750 B (old `ffmpeg-kit-1.18.aar` 47,153,031 B). Same `com.arthenica.ffmpegkit` classes; includes `jni/<abi>/libavcodec.so` 63.24.100, `libavdevice.so` 63.5.100, `libavfilter.so` 12.8.100, `libavformat.so` 63.16.100, `libavutil.so` 61.19.100, `libswresample.so` 7.6.100, `libswscale.so` 10.5.100, `libffmpegkit.so`, `libffmpegkit_abidetect.so`, and `libc++_shared.so` (from NDK r27d; FFmpegKitNext builds C only but libmpv/libplayer need it, same as the old ffmpeg-kit AAR did).
- Build: Ubuntu 26.04 container, Android SDK, NDK r27d (27.3.13750724), JDK 17. `./android.sh --enable-gpl --enable-lib-dav1d --enable-lib-libxml2 --enable-lib-openssl --enable-lib-android-media-codec --enable-lib-android-zlib --disable-arch-arm-v7a-neon --jobs=10` (old set: GPL, dav1d, libxml2, TLS (mbedtls), MediaCodec; FFmpegKitNext has no mbedtls, openssl used). Groff needed for libiconv man pages.
- Patches for n9.1: `scripts/source.sh` tag `n9.0.2` -> `n9.1`; `FFMPEG_KIT_VERSION` `9.0.2` -> `9.1.0` in `ffmpegkit.h`; `versionName` `9.1.0`; remove `#include "compat/va_copy.h"` from `fftools/cmdutils.c` and `#include "libavutil/libm.h"` from `fftools/cmdutils.c` and `fftools/ffprobe.c` (both headers gone in n9.1). FFmpeg n9.1 itself built for all 4 ABIs without further patches. Reproduce: `scripts/ffmpeg-kit/README.md` + `patch-9.1.sh`.
- Gradle change: `com.github.jmir1:ffmpeg-kit` removed from `gradle/aniyomi.versions.toml`; the local AAR is used by `app`, `core:common` and `source-local`.
- App API adaptation (FFmpegKitNext is Kotlin): `AnimeDownloader` uses `it.getReturnCode()?.isValueSuccess() == true`, `it.getOutput()`; `LocalAnimeSource` uses `ffProbe.getOutput()`. No other call sites changed.

### 3. libmpv 0.42.0 and libplayer rebuilt against FFmpeg 9.1

- `app/libs/mpv-android-lib-0.1.14-foxikku.aar`: same 21 entries (manifest, R.txt, classes.jar, metadata, `assets/cacert.pem`, `libxml2.so`/`libpostproc.so`/`libmpv.so`/`libplayer.so` per ABI), size 13,821,306 B (was 13,814,937 B). `libmpv.so` rebuilt from mpv v0.42.0 with FFmpeg n9.1 headers and linked to the new ffmpeg-kit-next `.so` files: arm64-v8a 7,937,192; armeabi-v7a 7,247,780; x86 7,768,000; x86_64 8,026,120 bytes. `libplayer.so` rebuilt from unchanged Secozzi v0.1.14 JNI sources: same sizes as before (34,480; 24,204; 29,436; 33,552 B). Scripts in `scripts/libmpv/` updated (depinfo n9.1, ffmpegkit.sh versions, libplayer.sh `unzip 'jni/*'` fix, README).
- All 4 ABIs: `libmpv.so` NEEDED = same 16 entries as before; `libplayer.so` NEEDED = same 10 entries; LOAD aligned 0x4000. Every strong undefined symbol of both is defined by the ffmpeg-kit-next 9.1.0 libs, the AAR `libxml2.so`/`libpostproc.so` or API 24 system libs (only weak symbols remain).

### 4. Checks and APK size

- Build lock check (`Quill Home/build-check85.log`, `:app:compileDebugKotlin :app:testDebugUnitTest :app:spotlessCheck :app:assembleDebug`): BUILD SUCCESSFUL in 8m 14s, exit 0, 282 tests, 0 failed, spotless green. The earlier check 84 was green too.
- Debug APK size change (same date, before -> after): universal 329,218,845 -> 326,174,099 (-3,044,746 B, -0.92%); arm64-v8a 121,461,923 -> 121,612,057 (+150,134); armeabi-v7a 113,744,069 -> 113,713,979 (-30,090); x86 124,733,421 -> 124,359,267 (-374,154); x86_64 131,491,638 -> 128,954,796 (-2,536,842).
- No push, no release. `out_0.bin`/`out_1.bin` left alone.

### 5. Not tested yet (Courier)

No emulator or phone run in this step. Needs the full AVD + phone check: play stream (video + sound), HLS seek and quality switch, Torrentio play, download merging video and audio with subtitles (FFmpegKitNext `ffmpeg`/`ffprobe`), subtitle tracks and external `.srt`, bad subtitle toast, local anime episode thumbnail/duration (uses `FFprobeKit`). Check logcat for `UnsatisfiedLinkError`, `libav*` version lines and the FFmpeg kit session logs.
