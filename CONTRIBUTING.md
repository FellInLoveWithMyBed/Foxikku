Thanks for your interest in contributing to Foxikku!

Looking to report a bug or ask for a feature? Read the [README file](./README.md) first.
Before you open a new issue, check the open [issues](https://github.com/FellInLoveWithMyBed/Foxikku/issues)
and the [changelog](./CHANGELOG.md).

# Code contributions

Pull requests are welcome.

If you want to work on an [open issue](https://github.com/FellInLoveWithMyBed/Foxikku/issues),
write a comment on it so other people know. You do not need to ask for permission or wait
for an assignment.

## Prerequisites

You must know how to use these:

- Basic [Android development](https://developer.android.com/)
- [Kotlin](https://kotlinlang.org/)

Existing contributors will not teach them to you.

### Tools

- [Android Studio](https://developer.android.com/studio)
- An emulator or a phone with developer options on, to test your changes.

## Build and check

The full app needs about 8 GB of RAM. Build it with:

```bash
./gradlew :app:assembleDebug
```

On a smaller machine, check one module instead:

```bash
./gradlew :source-api:compileDebugKotlinAndroid
```

## Fork rules

Foxikku merges the anime features of
[Anikku](https://github.com/komikku-app/anikku) into the base of
[Aniyomi](https://github.com/aniyomiorg/aniyomi), and later the manga features of
[Komikku](https://github.com/komikku-app/komikku). The full plan is in
[MERGE_PLAN.md](./MERGE_PLAN.md).

Follow these rules when you add a feature:

- Port code from `komikku-app/anikku` only. Never copy from other forks.
- One feature is one branch and one build check.
- Wrap ported code in `// FOX -->` and `// FOX <--`, and name the fork the code came from.
  This keeps future syncs readable.
- Put new strings in a new `i18n-fox/` module. Do not edit the upstream `i18n/` or
  `i18n-aniyomi/` modules.
- Extend the existing SQLDelight schema. New `.sqm` migration numbers continue Aniyomi's
  sequence. Never reuse a number.
- Old backups must still restore when you add a field to the backup format.
- `source-api` must not break installed anime or manga extensions.

## Licences

Foxikku is Apache-2.0. Before you copy code, check the licence of the source fork in
[FORKS.md](./FORKS.md).

- Apache-2.0 code can go into Foxikku. Keep the notice.
- GPL-3.0 and AGPL-3.0 code cannot be copied. Read it, then write your own version of the
  feature.

# Translations

The app follows the upstream string files. Add new strings to `i18n-fox/` and use English
text. Do not change the upstream `i18n/` and `i18n-aniyomi/` modules.

# Forks of Foxikku

Forks are allowed as long as they follow [the project's LICENSE](./LICENSE).

When you make a fork, do these things to avoid confusion and install conflicts:

- Change the app name.
- Change the app icon.
- Change or disable the app update checker, at
  `app/src/main/java/eu/kanade/tachiyomi/data/updater/AppUpdateChecker.kt`.
- Change the `applicationId` in [`app/build.gradle.kts`](./app/build.gradle.kts).

# Getting help

Open an [issue](https://github.com/FellInLoveWithMyBed/Foxikku/issues) or a discussion in the
repository. Read the [code of conduct](./CODE_OF_CONDUCT.md) before you post.
