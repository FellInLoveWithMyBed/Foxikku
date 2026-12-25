# Foxikku — one app for anime and manga

Goal: one Android app that watches anime and reads manga, with the best features of
`komikku-app/anikku` (anime) and `komikku-app/komikku` (manga).

Base: **Aniyomi** (`aniyomiorg/aniyomi`), forked here as `Foxikku`.
Aniyomi last release: v0.18.2.1. The upstream repo was archived on 11 Nov 2026.

## Why Aniyomi is the base

Anikku did not delete its manga code — it **renamed the anime code to manga names**.

| Evidence | Path in Anikku |
|---|---|
| `Manga` model holds anime fields (`backgroundUrl`, `SeasonDisplayMode`, `FetchType`) | `domain/src/main/java/tachiyomi/domain/manga/model/Manga.kt` |
| `MangaMapper` reads the **animes** table | `data/src/main/java/tachiyomi/data/manga/MangaMapper.kt` |
| No `mangas` table exists | `data/src/main/sqldelight/tachiyomi/data/` |
| `MangaScreen` is the anime detail screen | `app/src/main/java/eu/kanade/tachiyomi/ui/manga/MangaScreen.kt` |

Komikku uses the same class names for real manga. A direct merge collides on names in
domain, data and UI. Aniyomi already has both halves with separate names
(`Anime`/`Episode` and `Manga`/`Chapter`), so features can be ported one by one.

## What the base already has (checked, no port needed)

- Torrent support: `source-api/.../torrentutils/`, `data/torrent/service/TorrentServerService.kt`,
  `PlayerSettingsTorrentScreen.kt`, torrent icon in the extensions screen.
- mpv player, trackers (MAL, AniList, Kitsu, Simkl, Shikimori, Bangumi), local anime playback,
  manga reader, categories, backups.
- Anime and manga extensions both load.

## Port order

**Step 0 — base fixes (done on this branch)**
- `com.github.arkon.FlexibleAdapter:c8013533` is dead on JitPack (404) and broke dependency
  resolution. Replaced with `eu.davidea:flexible-adapter:5.1.0` (the coordinate Anikku uses).

**Step 1 — rebrand to Foxikku**
- `applicationId = "app.foxikku"`, app name, launcher label, `About` screen version line.
- Keep Aniyomi's version code line, so extension ABI stays the same.

**Step 2 — anime features from Anikku (small to large)**
1. `Anime Suggestions` on the anime detail screen (source recommendations).
2. Cover on update notifications.
3. Grouped updates in the Updates tab.
4. Update-error screen and migrate-away.
5. Discord Rich Presence.
6. Cast support (Animetail).
7. Android TV / Fire TV support.

**Step 3 — manga and shared features from Komikku**
1. Auto theme colour from the cover.
2. Bulk favourite.
3. Hidden categories.
4. Anime/manga suggestions and recommendations screens.
5. Library sync (Google Drive / SyncYomi).
6. Feed tab across sources, saved searches with filters.
7. Mass migration, custom cover, manual metadata edit.

**Step 4 — data**
- Extend one SQLDelight schema. New `.sqm` migration numbers continue Aniyomi's sequence,
  never Komikku's. Never reuse a number.
- Extend the backup format with the new fields; old backups must still restore.

## Rules for each port

- Source of code: `komikku-app/anikku` only, never other forks.
- One feature = one branch = one build check.
- Wrap ported code in `// FOX -->` / `// FOX <--`, so future syncs stay readable.
- New strings go in a new `i18n-fox/` module. Do not edit upstream `i18n/` or `i18n-aniyomi/`.
- Check: `./gradlew :app:compileDebugKotlin` on CI, or `./gradlew :source-api:compileDebugKotlinAndroid`
  locally (the local machine has 4 GB RAM and cannot compile the full app).

## Risks

- Aniyomi is archived. Manga fixes can come from Komikku; anime fixes are manual.
- Anikku's own code tracks Komikku `master` and its UI is a different design from Aniyomi's.
  Ports need review, not copy-paste.
- `source-api` must not break installed anime or manga extensions.
