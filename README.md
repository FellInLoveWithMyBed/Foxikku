<div align="center">

<img src="./.github/assets/banner.png" alt="Foxikku" width="100%" />

<br />

<a href="https://github.com/FellInLoveWithMyBed/Foxikku">
    <img src="./.github/assets/logo.png" alt="Foxikku logo" title="Foxikku logo" width="104" />
</a>

# 🦊 Foxikku

**One app to watch anime and read manga.**

Built on [Aniyomi](https://github.com/aniyomiorg/aniyomi), with features ported from
[Anikku](https://github.com/komikku-app/anikku) and [Komikku](https://github.com/komikku-app/komikku).

[![Status](https://img.shields.io/badge/status-work%20in%20progress-f59e0b?style=for-the-badge&labelColor=1b1b2f)](./MERGE_PLAN.md)
[![License](https://img.shields.io/github/license/FellInLoveWithMyBed/Foxikku?style=for-the-badge&labelColor=1b1b2f&color=818cf8)](/LICENSE)
[![Android](https://img.shields.io/badge/android-8.0%2B-3ddc84?style=for-the-badge&labelColor=1b1b2f&logo=android&logoColor=3ddc84)](#-requirements)
[![Kotlin](https://img.shields.io/badge/kotlin-%237F52FF?style=for-the-badge&labelColor=1b1b2f&logo=kotlin&logoColor=white)](https://kotlinlang.org)

[![Stars](https://img.shields.io/github/stars/FellInLoveWithMyBed/Foxikku?style=for-the-badge&labelColor=1b1b2f&color=818cf8)](https://github.com/FellInLoveWithMyBed/Foxikku/stargazers)
[![Forks](https://img.shields.io/github/forks/FellInLoveWithMyBed/Foxikku?style=for-the-badge&labelColor=1b1b2f&color=818cf8)](https://github.com/FellInLoveWithMyBed/Foxikku/forks)
[![Issues](https://img.shields.io/github/issues/FellInLoveWithMyBed/Foxikku?style=for-the-badge&labelColor=1b1b2f&color=818cf8)](https://github.com/FellInLoveWithMyBed/Foxikku/issues)
[![Last commit](https://img.shields.io/github/last-commit/FellInLoveWithMyBed/Foxikku?style=for-the-badge&labelColor=1b1b2f&color=818cf8)](https://github.com/FellInLoveWithMyBed/Foxikku/commits/main)

**[Features](#-features)** · **[Requirements](#-requirements)** · **[Build](#-build)** · **[Contributing](#-contributing)** · **[Credits](#-credits)**

</div>

---

## 🎯 About

Foxikku keeps anime and manga in one library. You watch anime in the mpv-based player and
read manga in the reader. Both use the same categories, history, tracking and backups.

The app is a fork of Aniyomi and keeps its extension format, so installed anime and manga
extensions keep working.

> **Status:** work in progress. The app is based on Aniyomi v0.18.2.1. New features are
> ported one at a time. See [MERGE_PLAN.md](./MERGE_PLAN.md) for what comes next.

---

## ✨ Features

| <h3>🎬 Anime</h3> | <h3>📖 Manga</h3> |
| :--- | :--- |
| 🎞️ Configurable player built on mpvKt, with gestures, video filters and subtitle selection | 📖 Configurable reader: multiple viewers, reading directions and other settings |
| 📺 Video hosters and external players | ⬇️ Downloads and offline reading |
| 🧲 Torrent streaming | 📂 Local source for files on your device |
| 🗂️ Seasons and local playback | 🕘 Reading history with saved progress |

| <h3>🔗 Anime and manga</h3> | |
| :--- | :--- |
| 🔄 Trackers: [MyAnimeList](https://myanimelist.net/), [AniList](https://anilist.co/), [Kitsu](https://kitsu.app/), [MangaUpdates](https://mangaupdates.com), [Shikimori](https://shikimori.one), [Simkl](https://simkl.com/), [Bangumi](https://bgm.tv/) | 🗃️ Categories to organize your library |
| ⏰ Schedule library updates for new chapters and episodes | 🌗 Light and dark themes |
| ☁️ Local and cloud backups that read and write the Aniyomi backup format | 🔌 Extension format from Aniyomi, unchanged |

---

## 📱 Requirements

| | |
| :--- | :--- |
| **Android** | 8.0 (API 26) or higher |
| **Build** | Android Studio with a JDK 17 toolchain |
| **Memory** | About 8 GB of RAM for a full app build |

---

## 🛠️ Build

Android Studio with a JDK 17 toolchain is the easiest way to build the app.

```bash
./gradlew :app:assembleDebug
```

The full app needs about 8 GB of RAM. On a smaller machine, check a single module instead:

```bash
./gradlew :source-api:compileDebugKotlinAndroid
```

---

## 🤝 Contributing

[Code of conduct](./CODE_OF_CONDUCT.md) · [Contributing guide](./CONTRIBUTING.md)

Pull requests are welcome. For big changes, open an issue first and say what you want to change.

### Rules for this fork

1. 🍴 Port code from `komikku-app/anikku` only. Do not copy from other forks.
2. 🌿 One feature is one branch and one build check.
3. 🏷️ Mark ported code with `// FOX -->` and `// FOX <--`, and name the source fork.
4. 🌐 Do not edit the upstream `i18n/` and `i18n-aniyomi/` modules for new strings. Use a new
   `i18n-fox/` module.
5. ⚖️ Check the licence of a fork before you copy code from it. See [FORKS.md](./FORKS.md).

### Project files

| File | What it covers |
| :--- | :--- |
| [MERGE_PLAN.md](./MERGE_PLAN.md) | Why Aniyomi is the base, and the port order for new features |
| [FORKS.md](./FORKS.md) | Every active fork in the Aniyomi and Mihon families, with its licence and features |
| [CONTRIBUTING.md](./CONTRIBUTING.md) | How to build, test and send a change |
| [CHANGELOG.md](./CHANGELOG.md) | Release changes |

---

## 🙏 Credits

Foxikku exists because of these projects:

| Project | Role |
| :--- | :--- |
| [Tachiyomi](https://github.com/tachiyomiorg) | The original app |
| [Mihon](https://github.com/mihonapp/mihon) | The manga base after Tachiyomi |
| [Aniyomi](https://github.com/aniyomiorg/aniyomi) | The base of this fork |
| [Komikku](https://github.com/komikku-app/komikku) · [Anikku](https://github.com/komikku-app/anikku) | Source of many ported features |
| [mpvKt](https://github.com/abdallahmehiz/mpvKt) | The video player |

Thank you also to all the people who contributed to the upstream projects.

---

## ⚠️ Disclaimer

Foxikku hosts no content. The developers have no affiliation with any content provider or
extension that you use with the app.

---

## 📄 License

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

<div align="center">

<img src="./.github/assets/logo.png" alt="" width="40" />

**[⬆ Back to top](#-foxikku)**

</div>
