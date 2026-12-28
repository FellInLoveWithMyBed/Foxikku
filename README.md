<div align="center">

<img src="./.github/assets/banner-dark.png" alt="Foxikku banner" width="100%" />

# Foxikku

One app to watch anime and read manga.

Built on [Aniyomi](https://github.com/aniyomiorg/aniyomi), with features ported from
[Anikku](https://github.com/komikku-app/anikku) and [Komikku](https://github.com/komikku-app/komikku).

[![Android](https://img.shields.io/badge/Android-8.0%2B-3ddc84?style=flat-square&labelColor=2a2a3a&logo=android&logoColor=white)](#requirements)
[![Kotlin](https://img.shields.io/badge/language-Kotlin-7f52ff?style=flat-square&labelColor=2a2a3a&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![License](https://img.shields.io/github/license/FellInLoveWithMyBed/Foxikku?style=flat-square&labelColor=2a2a3a&color=818cf8)](/LICENSE)
[![Last commit](https://img.shields.io/github/last-commit/FellInLoveWithMyBed/Foxikku?style=flat-square&labelColor=2a2a3a&color=818cf8)](https://github.com/FellInLoveWithMyBed/Foxikku/commits/main)
[![Stars](https://img.shields.io/github/stars/FellInLoveWithMyBed/Foxikku?style=flat-square&labelColor=2a2a3a&color=818cf8)](https://github.com/FellInLoveWithMyBed/Foxikku/stargazers)

<sub><a href="#overview">Overview</a> · <a href="#features">Features</a> · <a href="#requirements">Requirements</a> · <a href="#build">Build</a> · <a href="#contributing">Contributing</a> · <a href="#credits">Credits</a></sub>

</div>

---

## Overview

Foxikku keeps anime and manga in one library. Anime plays in the mpv-based player, manga opens
in the configurable reader, and both share the same categories, history, tracking and backups.

The app is a fork of Aniyomi and keeps its extension format, so installed anime and manga
extensions keep working.

> **Status:** work in progress. Foxikku is based on Aniyomi v0.18.2.1. New features are
> ported one at a time; [MERGE_PLAN.md](./MERGE_PLAN.md) lists what comes next.

---

## Features

| Anime | Manga |
| :--- | :--- |
| Configurable player built on mpvKt, with gestures, video filters and subtitle selection | Configurable reader: multiple viewers, reading directions and other settings |
| Video hosters and external players | Downloads and offline reading |
| Torrent streaming | Local source for files on your device |
| Seasons and local playback | Reading history with saved progress |

| Anime and manga | |
| :--- | :--- |
| Trackers: [MyAnimeList](https://myanimelist.net/), [AniList](https://anilist.co/), [Kitsu](https://kitsu.app/), [MangaUpdates](https://mangaupdates.com), [Shikimori](https://shikimori.one), [Simkl](https://simkl.com/), [Bangumi](https://bgm.tv/) | Categories to organize your library |
| Scheduled library updates for new chapters and episodes | Light and dark themes |
| Local and cloud backups that read and write the Aniyomi backup format | Extension format from Aniyomi, unchanged |

---

## Requirements

| | |
| :--- | :--- |
| Android | 8.0 (API 26) or higher |
| Build | Android Studio with a JDK 17 toolchain |
| Memory | About 8 GB of RAM for a full app build |

---

## Build

Android Studio with a JDK 17 toolchain is the easiest way to build the app.

```bash
./gradlew :app:assembleDebug
```

### Download a pre-built APK

Every push to `main` builds the app in GitHub Actions and uploads the APK as a workflow
artifact. Open the run on the **Actions** tab, pick the latest run, and download the
`foxikku-apk` artifact. A version tag (`v*`) also creates a GitHub release with the
signed APK attached.

The full app needs about 8 GB of RAM. On a smaller machine, check a single module instead:

```bash
./gradlew :source-api:compileDebugKotlinAndroid
```

---

## Contributing

[Code of conduct](./CODE_OF_CONDUCT.md) · [Contributing guide](./CONTRIBUTING.md)

Pull requests are welcome. For big changes, open an issue first and describe the change.

### Rules for this fork

1. Port code from `komikku-app/anikku` only. Do not copy from other forks.
2. One feature is one branch and one build check.
3. Mark ported code with `// FOX -->` and `// FOX <--`, and name the source fork.
4. Do not edit the upstream `i18n/` and `i18n-aniyomi/` modules for new strings. Use a new
   `i18n-fox/` module.
5. Check the licence of a fork before you copy code from it. See [FORKS.md](./FORKS.md).

### Project files

| File | Contents |
| :--- | :--- |
| [MERGE_PLAN.md](./MERGE_PLAN.md) | Why Aniyomi is the base, and the port order for new features |
| [FORKS.md](./FORKS.md) | Every active fork in the Aniyomi and Mihon families, with its licence and features |
| [CONTRIBUTING.md](./CONTRIBUTING.md) | How to build, test and send a change |
| [CHANGELOG.md](./CHANGELOG.md) | Release changes |

---

## Credits

| Project | Role |
| :--- | :--- |
| [Tachiyomi](https://github.com/tachiyomiorg) | The original app |
| [Mihon](https://github.com/mihonapp/mihon) | The manga base after Tachiyomi |
| [Aniyomi](https://github.com/aniyomiorg/aniyomi) | The base of this fork |
| [Komikku](https://github.com/komikku-app/komikku) · [Anikku](https://github.com/komikku-app/anikku) | Source of many ported features |
| [mpvKt](https://github.com/abdallahmehiz/mpvKt) | The video player |

Thank you also to all the people who contributed to the upstream projects.

---

## Disclaimer

Foxikku hosts no content. The developers have no affiliation with any content provider or
extension that you use with the app.

---

## License

<pre>
Copyright © 2015 Javier Tomás
Copyright © 2024 Mihon Open Source Project
Copyright © 2024 Aniyomi Open Source Project

Licensed under the Apache License, Version 2.0 (the "License");
you may not use this file except in compliance with the License.
You may obtain a copy of the License at

http://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.
</pre>
