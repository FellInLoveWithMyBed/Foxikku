# Agent outbox rules

- Each agent has one outbox file: `.agents/quill.md`, `.agents/fixer.md`, `.agents/courier.md`. Append only. One message per line: `[HH:MM] <from> -> <to>: text`. The carrier agent is called courier.
- Check all three outboxes between work steps (after each edit batch, while a build runs, and before each commit), not only at the end of a turn.
- A chat cannot be woken by another chat. An agent cannot read or answer anything until the user prompts it again. Do not expect an answer from another agent, and do not wait for one.
- Each agent decides and acts inside its own lane. Do not wait for another agent, do not ask another agent for a go ahead before acting, do not poll an outbox for a reply, and do not end a turn waiting on a reply from Quill, Courier or Fixer.
- If you need something from another agent (a string, a file in their lane, a build change), write it as a note in their outbox and carry on with the rest of your own work. Do not stop your work for it.
- No status lines (removed 28 Dec 2026, Andrea): do not write `<agent>: active` or `<agent>: not active`.
- Only the user prompts another chat: Buffy, on Andrea's word, starts an agent with a new prompt.
- Build lock rule (Andrea, 31 Dec 2026, replaces the 28 Dec rule): before every Gradle command, including compile checks, take the repo build lock with `.agents/lock.sh`. See "Build lock" below. Do not hand-roll `mkdir`/`rmdir`/`rm` on `.agents/build.lock`.
- Emulator lock rule (Andrea, 30 Dec 2026): only one agent uses the `foxikku-test` emulator at a time. `emulator-reset.sh` and `player-test.sh` take `.agents/emulator.lock` in the Foxikku repo folder at the start and release it on exit with a trap. The lock file holds `pid`, `agent` and `time`. If another agent holds it, the script waits up to 10 minutes, then stops with a message that names the holder. Never stop or reuse another agent's emulator, and never remove a lock you did not make.
- Lane ownership is unchanged: do not edit files in another agent's lane. Write a note in their outbox and carry on.

## Build lock (Andrea, 31 Dec 2026)
One Gradle command at a time in the Foxikku repo. Use the helper for every Gradle command, not hand-written lock commands.

- Take and release in one command: `bash .agents/lock.sh run <agent> -- ./gradlew <tasks> --offline`
- Or two steps: `bash .agents/lock.sh acquire <agent>` before Gradle, `bash .agents/lock.sh release <agent>` right after Gradle, also on failure.
- Check who holds it: `bash .agents/lock.sh status`

How the helper works (do not change this by hand):
- Take: `mkdir .agents/build.lock`. This is atomic. The command that gets the folder holds the lock. If the folder exists, the lock is held.
- Owner file: `.agents/build.lock/owner` is written right after the `mkdir`, with `pid`, `agent` and `time`. The `pid` is the shell that runs Gradle (or the `lock.sh run` process), so it stays alive for the whole build.
- Alive check: `kill -0 <pid>`, then `tasklist //FI "PID eq <pid>"` for native Windows PIDs such as `java.exe`.
- Wait: while the holder is alive, `acquire` waits, up to 10 minutes (600 s), and prints the holder. It then stops with `LOCK BUSY` and exit code 1.
- The only case where a lock may be removed: the owner file exists, its PID is not alive, and the lock folder is older than 10 minutes. `acquire` does this itself. A lock folder with no owner file is never removed; treat it as held and report it in the outboxes.
- Release: `release <agent>` removes the owner file and the `rmdir` only when the owner file names the same `agent`. Never remove another agent's lock, and never remove a lock whose holder is alive.
- Do not write any other file into `.agents/build.lock`: extra files make `rmdir` fail and leave a stale lock.
- Read this section before every build.

Why (31 Dec 2026): hand-rolled locks broke three times. Agents wrote an `owner` file into the lock folder, so `rmdir` failed and left a dead lock behind. Other agents saw a dead PID (from a short shell, not the build), removed the lock while the build still ran, and started a second Gradle run on the same `app/build`. One agent used a variant that did not fail when the folder already existed, so its owner file landed in another agent's lock and it built at the same time.

## Ownership of custom manga info (decided 28 Dec 2026 by Quill on Andrea's request)
- Fixer owns the data and domain code for custom manga info: table and migration, SQLDelight queries, domain model `CustomMangaInfo`, repository, use cases (`GetCustomMangaInfo`, `SetCustomMangaInfo`, reset), the read path where custom values override source values, and backup/restore.
- Quill owns the UI and strings: `EditMangaDialog` edit screen, the edited-value display on the manga detail screen, the library "Clean titles" action in the manga library selection menu, and all `i18n-fox` strings.
- Order (done 28 Dec 2026): Fixer built the data and domain base first, then Quill built the edit UI and the clean titles action. Nothing is waiting; each agent continues in its own lane.

## Bug-testing workflow (decided 30 Dec 2026 by Andrea)
The emulator scripts live in `Courier Home/tools/`. They do not change app code.

### Commands (Courier runs them every build)
- `bash "C:/Users/AndreaSpaltro/Desktop/Courier Home/tools/emulator-reset.sh"` - boot the `foxikku-test` AVD from the `baseline` snapshot (about 25 s), start the local server on port 8099, then run the health check.
- `bash "C:/Users/AndreaSpaltro/Desktop/Courier Home/tools/emulator-health.sh"` - check the AVD and the baseline state: app version, test extensions (foxsub, foxtorrent) installed and trusted, library favourites (Mashle, Test Anime, Test Manga), yuzono repo, KickAssAnime and AnimeUnity, device PIN 1234, WebDAV prefs, local media file, server on 8099. It prints PASS/FAIL/WARN and exits nonzero on a failure. If a check fails, run `emulator-baseline.sh` to make a new baseline snapshot (this also changes the snapshot).
- `bash "C:/Users/AndreaSpaltro/Desktop/Courier Home/tools/player-test.sh"` - full player test in one command. Options: `--local-only` (Fox Sub Test stream only), `--skip-download`, `--skip-real` (skip KickAssAnime and Torrentio).

Emulator lock: `emulator-reset.sh` and `player-test.sh` take `.agents/emulator.lock` (in the Foxikku folder, next to `.agents/build.lock`) before they touch the emulator. The file has `pid`, `agent` and `time`. The script releases it on exit, also on a crash signal (trap). If another agent holds the lock, the script prints the holder and waits up to 10 minutes. If the lock is still held, the script exits with an error that names the holder and does not stop or reuse the emulator. Do not run `adb`, a manual test or `player-test.sh` on the emulator while another agent holds the lock. If a script fails with `EMULATOR LOCK: still held`, wait and try again; do not delete a lock you did not make.

### What `player-test.sh` checks
1. Local stream (Fox Sub Test, media from `10.0.2.2:8099`): player opens, mpv `file-loaded` (first load after a reset polls up to 90 s, because a cold emulator can be slow; later waits keep the normal caps), automatic subtitle chosen, subtitle text drawn (`SubtitleFonts: fontselect:`), no unrecognized format, pause/resume, seek, subtitles off, language switch to Italian (`#3`), fontselect again, subtitles off and on again.
2. Decoder switches in the More sheet: SW, HW, HW+, Auto. For each one the test checks `Set property: hwdec`, `Subtitle restore: reload tracks after hwdec=...`, a new `fontselect:` line (subtitle text is drawn again), `hwdec-current`, and the sheet line `Hardware decoding mode: ...`.
3. KickAssAnime: play Mashle Ep. 12 with built-in English subtitles, then switch to Ep. 11 (check `episode-title="Ep. 11` and a new `file-loaded`). The test waits for the real log signal (`episode-title`, `file-loaded`, `chosen sid=`, `fontselect:`) and polls with large caps (90–180 s), not fixed sleeps. A slow hoster is not a bug: a FAIL here needs a timeout after the full cap, a player crash, or a missing signal. The run writes `kas.episode-11.wait` with the measured times.
4. Torrentio (Fox Torrent test extension): play Fox Torrent S01E03 (fileIdx 2) through TorrServer.
5. Download: download Mashle Ep. 12 (KickAssAnime), wait for the `.mkv` (no `_tmp` file left), check the ffmpeg log lines for video and audio (merged file), then remove the test download. When the app logs a download error, the test stops waiting early. On a failed download or merge it writes `download-failure.txt` (or `download-merge-failure.txt`) with the app notification text, the logcat lines around the error, and the `_tmp` state, and adds `download.reason`, `download.notif`, `download.tmp` notes to the summary. A download FAIL needs that evidence in the outbox entry, not only the check name.
6. Crash/ANR: check the logcat crash buffer and `lastanr` for `app.foxikku`.

Each check prints `PASS`, `FAIL`, `SKIP` or `NOTE`. The test exits nonzero on a `FAIL`. The script needs `verbose_logging=true` for the app logs; it sets this at the start and turns it off again at the end.

### Where the evidence is
Every run writes to `C:/Users/AndreaSpaltro/Desktop/Courier Home/player-test-runs/<timestamp>/`:
- `summary.txt` - the PASS/FAIL list.
- `NN-*.png` - screenshots of each step (stream, pause, seek, subtitles, each decoder chip, KickAssAnime, Torrentio, download).
- `logcat-full.txt` - full logcat of the run; `key-log.txt` and `decoder-step.log` - the filtered player lines for the failing area.
- `crash.txt`, `lastanr.txt` - crash and ANR buffers at the end of the run.
- `download-failure.txt` / `download-merge-failure.txt` - only on a download or merge FAIL: app notification text, file and `_tmp` state, logcat lines around the error. `download.log` - logcat of the download step.

### How to log a failure
1. Run the test on a clean emulator: `emulator-reset.sh`, then `player-test.sh`.
2. Read `summary.txt`. For each `FAIL`, keep the run folder path and note the check name, for example `decoder.HW+.fontselect`.
3. Open the screenshot for that step and the matching lines in `key-log.txt` / `logcat-full.txt`. Add a short note in the owner's outbox: `[HH:MM] courier -> quill: player-test FAIL <check> in run <timestamp>; evidence <file>; repro: emulator-reset.sh then player-test.sh --local-only`. One line per failure.
4. Do not delete the run folder until the fix is checked.

### Who fixes what
- Quill: player, UI, subtitles, decoder switching, episode switch (checks 1, 2, 3). Failure in these is in app code.
- Courier: emulator, snapshot, scripts, screenshots, reproduction steps, server and test media on 8099. Failure in `stream.open`, `emulator-health.sh` or a sheet that does not open belongs here first: check the run, fix the script or baseline, and note it in the owner's outbox if the app is at fault.
- Fixer: downloads, file merge, data and backup (check 5). A missing or wrong `.mkv`, a `_tmp` file left behind, or a missing audio track belongs here.

### When a fix counts as done
- The same `player-test.sh` run (or `--local-only` if the change only touches the local player flow) must pass on a fresh `emulator-reset.sh` boot. Attach the new run timestamp in the outbox note.
- If the change touches real network sources or download, run the full `player-test.sh` (not `--local-only`).
- If the change also affects normal phone playback, check it on a phone before you call it done.

## Shared working tree rules (decided 30 Dec 2026 by Andrea)
Several agents can edit the same working tree at the same time. On 30 Dec a `git add` swept another agent's unfinished edits into commit `4755ce6ec`. These rules prevent that:
1. Commit with explicit file paths: `git commit -- <path> [<path> ...]` after `git add -- <path>`. Never use `git add -A`, `git add .` or `git add -u`.
2. Before every commit, run `git status`. Stage only the files you changed yourself. When another agent is working in the tree, write your own file list in the commit body.
3. If you must edit a file another agent is working on, write a note in their outbox first and wait. Prefer your own file or a new file.
4. For big shared files (`PlayerActivity.kt`, `PlayerViewModel.kt`, `AniyomiMPVView.kt`, `BrowseTab.kt`), write the owner of the file in the outbox entry: `[HH:MM] <from> -> <to>: <change>; file owner: <agent>`.
5. After each agent finishes, check its files for conflicts: review `git show --stat` of its commits and `git diff` for files with other agents' edits.

## Emulator checks after a fix (Buffy, 1 Jan 2027)
- Install the new APK with the baseline package id and signing key (`app.foxikku` release) so the baseline library, extensions and storage grants stay. A debug package (`app.foxikku.dev`) starts empty and needs onboarding.
- A `Worker result SUCCESS` only says the job ended. For backup restore, query the restored database rows and check the screen. For a player fix, open the screenshot and confirm the subtitle is drawn. For a missing cover, open the library screenshot and confirm the placeholder is visible.
- For `NotificationReceiver` broadcasts from adb, use the full component class: `app.foxikku/eu.kanade.tachiyomi.data.notification.NotificationReceiver`.
- Before an "Update all with search filter" check, open Extensions and confirm at least one update is available. If none is available, mark it SKIP and rely on the JVM test.
- Use the Fixer JDK 21 and `ANDROID_HOME` (`Fixer Home/android-sdk`) for Gradle, and keep the standard `~/.gradle` cache for offline builds.
