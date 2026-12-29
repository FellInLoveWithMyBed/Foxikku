# libmpv 0.42.0 for Foxikku

The player uses a local AAR, `app/libs/mpv-android-lib-0.1.14-foxikku.aar`.
It is the official `io.github.secozzi:mpv-android-lib:0.1.14` AAR (same Java/Kotlin
classes, `libplayer.so`, `libxml2.so`, `libpostproc.so`, `cacert.pem`) with one change:
`libmpv.so` for each ABI is built from mpv v0.42.0 instead of the version in 0.1.14.

The new `libmpv.so` is linked against the FFmpeg n7.1 shared libraries that
`com.github.jmir1:ffmpeg-kit:1.18` already ships (`libavcodec`, `libavformat`,
`libavutil`, `libswscale`, `libswresample`, `libavfilter`, `libavdevice`,
`libc++_shared`). It does not ship its own `libav*.so`, so there is no clash with
the downloader that still uses ffmpeg-kit. Its NEEDED list is the same as the
0.1.14 `libmpv.so`.

## Sources

- Base: `Secozzi/mpv-android` tag `v0.1.14`, `buildscripts/` (NDK r27c, API 21,
  16 KB page alignment).
- mpv `v0.42.0`, libplacebo `v7.387.0`, libass `0.17.5`, lua 5.2.4, libunibreak 6.1,
  harfbuzz 13.0.1, fribidi 1.0.16, freetype 2.14.2, fontconfig 2.17.1, libxml2 2.15.2
  (all static except libxml2, like the 0.1.14 build).
- FFmpeg n7.1 headers only, for compiling mpv. The libraries come from the
  ffmpeg-kit 1.18 AAR.

## Files

- `Dockerfile`: Ubuntu 26.04 build image.
- `prepare.sh`: downloads NDK r27c, FFmpeg n7.1 headers and the dependency sources.
- `depinfo.sh`, `download-deps.sh`, `mpv.sh`, `ffmpegkit.sh`: replace the same files
  in the `v0.1.14` `buildscripts/` folders (`include/`, `scripts/`).
- `buildall.patch`: makes `prefix_name` exported in `buildall.sh` (needed so
  `mpv.sh` can pick the ffmpeg-kit ABI folder).

## Build

1. Copy the `v0.1.14` `buildscripts/` tree into a Linux container from the image.
2. Replace the listed files and apply `buildall.patch`; convert line endings to LF.
3. Put the ffmpeg-kit 1.18 `jni/<abi>` libraries in `/work/ffmpeg-kit/{arm64,armv7l,x86,x86_64}`.
4. Run `/work/prepare.sh`, then for every arch (`arm64`, `armv7l`, `x86`, `x86_64`):
   `./buildall.sh --arch <arch> mpv`.
5. Copy `buildscripts/prefix/<arch>/lib/libmpv.so` over
   `jni/<abi>/libmpv.so` in the 0.1.14 AAR and zip it again.

The container must use internal disk, not a Windows bind mount (unzip of the NDK
over a shared folder is very slow).

## Verification done on the built files

- All 4 ABIs: `NEEDED` matches the 0.1.14 `libmpv.so` (16 entries), `LOAD` aligned
  to 0x4000.
- No undefined symbol of the new `libmpv.so` is missing from ffmpeg-kit 1.18,
  `libxml2.so`, `libpostproc.so` and the Android system libraries (only the weak
  `memfd_create`, same as 0.1.14).
- Every symbol `libplayer.so` needs from `libmpv.so` is exported by the new
  `libmpv.so`. The only removed export is `pl_log_create_364` (unused).
- Not tested on a device in this repo step: playback, HLS seek, tracks, subtitles
  and downloads need an emulator/phone check.
