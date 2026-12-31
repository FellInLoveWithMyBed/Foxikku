# FFmpegKitNext 9.1.0 for Foxikku

Foxikku uses a local AAR, `app/libs/ffmpeg-kit-next-9.1.0.aar`. It holds the
Android wrapper and the FFmpeg n9.1 shared libraries for 4 ABIs
(`arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`).

## Why this base

- `jmir1/ffmpeg-kit` (the old `com.github.jmir1:ffmpeg-kit:1.18` source) is on
  FFmpeg n7.1 and was last pushed in Oct 2025. No fork publishes an Android
  build for FFmpeg 9.1.
- `arthenica/ffmpeg-kit-next` is the official continuation of ffmpeg-kit. It
  builds against FFmpeg n9.0.2 (source only, no prebuilt binaries) and keeps
  the `com.arthenica.ffmpegkit` API (`FFmpegKit`, `FFprobeKit`,
  `FFmpegKitConfig`, `LogCallback`, `StatisticsCallback`,
  `LogRedirectionStrategy`, `Level`, `ReturnCode`).

So the AAR is FFmpegKitNext v9.0.2 with its FFmpeg tag bumped from `n9.0.2` to
`n9.1`.

## Build

Run inside a Linux container with the Android SDK, NDK r27d, JDK 17,
autotools, cmake, meson, ninja, groff (needed by libiconv), gperf, nasm and
rsync.

1. Clone `https://github.com/arthenica/ffmpeg-kit-next` at tag `v9.0.2`.
2. Apply `patch-9.1.sh`, which:
   - sets the FFmpeg source tag to `n9.1` in `scripts/source.sh`;
   - sets `FFMPEG_KIT_VERSION` to `9.1.0` in `ffmpegkit.h` and `versionName` in
     `android/ffmpeg-kit-next-android-lib/build.gradle`;
   - removes two includes from the copied fftools files that FFmpeg n9.1 no
     longer ships: `compat/va_copy.h` in `fftools/cmdutils.c` and
     `libavutil/libm.h` in `fftools/ffprobe.c`.
3. Clone FFmpeg n9.1 into `src/ffmpeg` and apply `patch-tls.sh` from that source
   root (run it again after any `--redownload-lib-ffmpeg`). It adds `ca_file`,
   `tls_verify` and `verifyhost` to `ffio_copy_url_options` in
   `libavformat/aviobuf.c`, so HLS playlist and segment requests inherit the TLS
   options of the main input (`-ca_file`).
3b. Apply `patch-mpv-log.sh` (`bash patch-mpv-log.sh /work/ffmpeg-kit-next`). It
   edits `ffmpegkit.c` and `ffprobekit.c` so every ffmpeg/ffprobe session
   re-installs the ffmpeg-kit `av_log` and statistics callbacks while redirection
   is on. `libmpv.so` links the same `libavutil.so` as ffmpeg-kit-next, and mpv
   installs its own `av_log` callback when the player opens. Without the patch,
   ffmpeg/ffprobe sessions after the player got no log lines (empty session
   output, e.g. `Error in ffmpeg: exit code 1` with no certificate text).
   To rebuild only the JNI library after this patch, run `ndk-build` in
   `android/` (4 ABIs, `libs/<abi>/libffmpegkit.so`), then
   `./gradlew :ffmpeg-kit-next-android-lib:assembleRelease`, and add
   `libc++_shared.so` back under `jni/<abi>/` in the AAR (step 6).
4. Run:

   ```sh
   export ANDROID_SDK_ROOT=/opt/android-sdk
   export ANDROID_NDK_ROOT=/opt/android-sdk/ndk/27.3.13750724
   export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64
   export PATH="$JAVA_HOME/bin:$PATH"
   ./android.sh --enable-gpl --enable-lib-dav1d --enable-lib-libxml2 \
     --enable-lib-openssl --enable-lib-android-media-codec \
     --enable-lib-android-zlib --disable-arch-arm-v7a-neon \
     --jobs=10 --no-archive
   ```

   This matches the old 1.18 library set (GPL, dav1d, libxml2, TLS,
   MediaCodec, zlib) with openssl in place of mbedtls, which FFmpegKitNext
   does not offer.
5. Build the AAR with `android/ffmpeg-kit-next-android-lib:assembleRelease`.
6. Add `libc++_shared.so` from the NDK r27d sysroot (`usr/lib/<triple>/`)
   under `jni/<abi>/` in the AAR. FFmpegKitNext builds C only (`APP_STL=none`),
   but `libmpv.so` and `libplayer.so` need it.
7. Copy the AAR to `app/libs/ffmpeg-kit-next-9.1.0.aar`.

The local AAR replaces the old Maven dependency in `app`, `core:common` and
`source-local`.

## TLS and the CA path the app uses

- The downloader (`AnimeDownloader`) copies `assets/cacert.pem` to
  `<app filesDir>/cacert.pem` on first use (fallback `<app filesDir>/cacert.pem.tmp`
  if the rename fails) and passes `-ca_file "<app filesDir>/cacert.pem"` to every
  https ffmpeg and ffprobe input. `assets/cacert.pem` comes from
  `app/libs/mpv-android-lib-0.1.14-foxikku.aar`.
- HLS playlist and segment requests get the same `-ca_file` through the
  `ffio_copy_url_options` patch in `patch-tls.sh`.
- The downloader does not use the Android system CA store
  (`/apex/com.android.conscrypt/cacerts`, `/system/etc/security/cacerts`), so
  `patch-tls.sh` does not patch `libavformat/tls_openssl.c`. A build from the
  script trusts the same bundle as the app. The committed AAR still contains
  the earlier no-`ca_file` fallback in `tls_openssl.c`; it is not used because
  the downloader always passes `-ca_file`.

## App API changes from jmir1 1.18 (Java) to FFmpegKitNext (Kotlin)

- `returnCode.isValueSuccess` becomes `getReturnCode()?.isValueSuccess() == true`.
- `session.output` / `session.allLogsAsString` becomes `session.getOutput()`.
