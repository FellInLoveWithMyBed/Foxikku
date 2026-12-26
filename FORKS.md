# Fork census — 25 December 2026

Every active fork of the Aniyomi and Mihon families, with the features that upstream does
not have. Use it as the port menu. GitHub stars and push dates are a snapshot.

## Read this first: licences

Foxikku is Apache-2.0 (from Aniyomi).

- **Apache-2.0 forks**: code can be copied into Foxikku. Keep the notice.
- **GPL-3.0 forks**: code **cannot** be copied, or Foxikku must become GPL-3.0 too. For these
  forks, read the code, then write our own version of the feature. Never paste the file.
- GPL-3.0 forks found: **Animiru**, **Chimahon**, **streamlah**. **NyanTV** is AGPL-3.0.
- Licence unconfirmed, check before copying: **AniZen**, **osphvdhwj/Animetail**, **Shiro**,
  **NeonHub**, **Kiroku**.

## Anime family (Aniyomi line)

| Fork | ★ | Last push | Licence | What it adds |
|---|---:|---|---|---|
| Anikku | 1200 | 21 Dec 26 | Apache-2.0 | Suggestions, cover theme colour, bulk favourite, 2-way tracker sync, TV/Fire TV, Cast, Discord RPC, Library sync (SyncYomi/Drive), Feed tab, grouped updates, seasons, mass migration, panorama cover |
| Animiru | 967 | 24 Dec 26 | **GPL-3.0** | Cast, player gestures (zoom, pan, hold to speed, frame step), new downloader, Hikka tracker, mpv curl args, separate Updates/History tabs |
| Animetail | 642 | 25 Dec 26 | Apache-2.0 | Multimedia home feed with TMDB/AniList hero carousel, Cast, Discord RPC, Monet themes, TV banner mode, per-show auto-download |
| Tadami | 317 | 23 Dec 26 | Apache-2.0 | Aurora UI, novels (LNReader sources), Reels feed, source-language filter, upcoming calendar, signed extension updates |
| AniZen | 213 | 23 Dec 26 | check | Anime4K, motion interpolation, mpv filter suite, AniSkip, filler skip, watch stats, extension health, AI diagnostics |
| Nekoyomi | 60 | 11 Sep 26 | Apache-2.0 | Custom series (seasons under one cover), mass migration with review, OpenSubtitles in the player, reread counters |
| rayniyomi | 21 | 25 Dec 26 | Apache-2.0 | AI manga translation (own API key), 10 trackers, resumable downloads, filler marks, Live Updates, page-curl reader |
| Kitsu-X | 19 | 18 Oct 26 | Apache-2.0 | Jikan/AniList discover page, Recents views, download queue with per-item retry |
| aniyomi_plus | 10 | 3 Nov 26 | Apache-2.0 | Nested library categories, AniList dashboard, library column counts |
| aniyomi-revived | 3 | 30 Nov 26 | Apache-2.0 | Hold-to-speed, player error overlay, parallel downloads, external downloaders, 2-page prefetch, signed-only extensions |
| Shiro | 2 | 11 Dec 26 | check | Telegram channel ingest, Matrix social layer, AnimeThemes OP/ED, synced lyrics, delta updates |

Forks of these (second generation): AniZen (from Anikku), NeonHub (from Animetail), AniTenshi
(from Animetail, fixes modern extension index decoding), osphvdhwj/Animetail (Rust core), Yume
(from Animiru), Kiroku (from ReDantotsu).

## Manga family (Mihon line)

| Fork | ★ | Last push | Licence | What it adds |
|---|---:|---|---|---|
| TachiyomiJ2K | 5432 | 21 Dec 26 | Apache-2.0 | Double-page reader, in-reader chapter list, collapsible single-list library, staggered grid, dynamic categories, scanlator handling |
| Komikku | 5222 | 20 Dec 26 | Apache-2.0 | Hidden categories, bulk favourite, suggestions, 2-way tracker sync, WebDAV/SyncYomi/Drive sync, cover theme colour, custom palettes, grouped updates, update-error list, Feed, progress banner |
| TachiyomiSY | 4215 | 13 Nov 26 | Apache-2.0 | Webtoon detection, autoscroll, smart background, dynamic categories, merge across sources, saved searches, lewd filter, E-Hentai source |
| Neko | 2832 | 24 Dec 26 | Apache-2.0 | MangaDex-native, MDList sync, recommendations from MAL/MangaUpdates/AniList, gap filling |
| Yokai | 1940 | 14 Dec 26 | Apache-2.0 | J2K reader plus NSFW library filter, `ComicInfo.xml` local chapters, new theme |
| Kahon | 383 | 21 Dec 26 | Apache-2.0 | Extension rate limits ignored, trust all extensions, ad-block WebView, more concurrent downloads |
| Chimahon | 291 | 25 Dec 26 | **GPL-3.0** | Dictionary lookup (Yomitan), OCR, Anki mining, panel detection, EPUB reader, MPV player |
| yomihon | 153 | 21 Dec 26 | Apache-2.0 | OCR, Yomitan dictionaries, one-click Anki cards, offline panel reading |
| Rokku | 75 | 24 Dec 26 | Apache-2.0 | Resumable download pages, Komikku update-error list, extension-lib 1.6 |
| Hyoukan | 73 | 24 Dec 26 | Apache-2.0 | WebGPU reader with HDR, EPUB library, smart categories by tracker status, MangaBaka/ComicK trackers, per-category reader rules |
| Reikai | 54 | 24 Dec 26 | Apache-2.0 | Manga and light novels in one library, merged series with per-source switcher, novel trackers, Cloudflare proxy |
| Hayai | 51 | 3 Oct 26 | Apache-2.0 | Light novel reader with TTS and EPUB export, LNReader JS plugins |
| ShinKu | 63 | 22 Dec 26 | Apache-2.0 | Gemini "Vibe Search", chapter translation, Discover carousel, bidirectional tracker sync, stats |
| AkaRead | 0 | 25 Dec 26 | Apache-2.0 | WebGPU reader, chapter thumbnails, 12 trackers, RAR5/7z archives, `.akabk` backups |
| NEXUS | 4 | 7 Oct 26 | Apache-2.0 | Hidden categories behind authentication, chapter/page bookmarks |
| Tegaki | 4 | 20 Dec 26 | Apache-2.0 | Priority scanlator filter, WebView ad-blocker |
| Pokomi | 13 | 19 Dec 26 | Apache-2.0 | Author pages, library grouped by author |
| Dōchō | 3 | 30 Nov 26 | Apache-2.0 | Kavita/Komga/Suwayomi sources with two-way progress sync, KOReader sync |

## Feature pool, by area, with the cheapest source

Each line names the fork to read. Apache-2.0 means copy is allowed.

**Library and organisation**
- Hidden categories — Komikku (also NEXUS: behind a lock)
- Bulk favourite — Komikku
- Grouped updates — Komikku (J2K idea)
- Update-error list with bulk migration — Komikku, Rokku
- Feed tab with saved searches and filters — Komikku, SY
- Nested categories — aniyomi_plus, Hyoukan
- Custom series / merged series with source switcher — Nekoyomi, Reikai
- Pin to top, lewd filter, tracking filter — SY, Komikku
- Author pages, library by author — Pokomi

**Player (anime)**
- Cast — Animetail, Nekoyomi, rayniyomi
- Hold-to-speed, frame step, gestures — Animiru (GPL: rewrite), aniyomi-revived
- Anime4K and mpv filters — AniZen (licence check)
- Filler marks — rayniyomi
- OpenSubtitles in player — Nekoyomi
- Resume downloads — rayniyomi, Rokku

**Reader (manga)**
- Double page, in-reader chapter list — J2K, Yokai
- Autoscroll, webtoon detect, smart background — SY
- Resumable pages, preload tuning — Rokku, aniyomi-revived
- Panel detection, dictionary, Anki — Chimahon (GPL: rewrite), yomihon
- EPUB and light novels — Hyoukan, Reikai, Hayai

**Theme and UI**
- Cover theme colour and custom palettes — Komikku, Anikku
- Progress banner for jobs — Komikku
- Panorama cover — Anikku
- Source and language badges — Komikku, Anikku
- TV and Fire TV — Anikku, Animetail, NyanTV

**Sync and data**
- Two-way tracker sync — Komikku, ShinKu
- Library sync: SyncYomi, Drive, WebDAV — Komikku, SY
- Big backups, streaming restore — Tadami, Hyoukan
- Tracker set: Komga, Kavita, Jellyfin, Hikka, MangaBaka, ComicK — rayniyomi, Hyoukan

## Port order for Foxikku

P0 (small, high value, Apache)
1. Grouped updates — Komikku
2. Bulk favourite — Komikku
3. Hidden categories — Komikku
4. Update-error list — Komikku

P1 (medium)
5. Suggestions on the detail screen — Komikku, Anikku
6. Cover theme colour and palettes — Komikku
7. Feed tab and saved searches — Komikku
8. Two-way tracker sync — Komikku

P2 (large)
9. Cast — Animetail
10. TV and Fire TV — Anikku
11. Library sync (Drive, WebDAV) — Komikku

Do not start a P1 item before the P0 items build and run. Each port is one branch and one
build check. Mark ported code with `// FOX -->` / `// FOX <--` and name the fork it came from.
