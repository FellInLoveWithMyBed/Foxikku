# libmpv 0.42.0 for Foxikku

The player uses a local AAR, `app/libs/mpv-android-lib-0.1.14-foxikku.aar`.
It is the official `io.github.secozzi:mpv-android-lib:0.1.14` AAR (same Java/Kotlin
classes, `cacert.pem`, same 21 entries) with its native libraries rebuilt for
mpv v0.42.0 and FFmpeg n9.1:

- `jni/<abi>/libmpv.so`: built from mpv v0.42.0 (see below).
- `jni/<abi>/libplayer.so`: the 0.1.14 JNI wrapper (`lib/src/main/jni` of
  `Secozzi/mpv-android` tag `v0.1.14`), rebuilt against the mpv 0.42.0 headers.
  The Java/Kotlin API is unchanged (`is.xyz.mpv.MPV`, `BaseMPVView`, `MPVNode`,
  `Utils`). `libplayer.sh` builds it.
- `jni/<abi>/libxml2.so`, `jni/<abi>/libpostproc.so`: unchanged from 0.1.14.

The new `libmpv.so` is linked against the FFmpeg 9.1 shared libraries of the
local `app/libs/ffmpeg-kit-next-9.1.0.aar` (`libavcodec` 63.24.100, `libavdevice`
63.5.100, `libavfilter` 12.8.100, `libavformat` 63.16.100, `libavutil` 61.19.100,
`libswresample` 7.6.100, `libswscale` 10.5.100). It does not ship its own
`libav*.so`; they come from the ffmpeg-kit-next AAR, which also ships
`libc++_shared.so`. The NEEDED list is the same 16 entries as the 0.1.14
`libmpv.so`. `libplayer.so` links `libmpv.so`, `libavcodec.so` and
`libswscale.so`, `libc++_shared.so`, `liblog`, `libGLESv3`, `libEGL`, `libc`,
`libm`, `libdl` (same 10 NEEDED entries as the 0.1.14 `libplayer.so`).

## Sources

- Base: `Secozzi/mpv-android` tag `v0.1.14`, `buildscripts/` (NDK r27, API 21,
  16 KB page alignment) and `lib/src/main/jni/` (wrapper C++ sources).
- mpv `v0.42.0`, libplacebo `v7.387.0`, libass `0.17.5`, lua 5.2.4, libunibreak 6.1,
  harfbuzz 13.0.1, fribidi 1.0.16, freetype 2.14.2, fontconfig 2.17.1, libxml2 2.15.2
  (all static except libxml2, like the 0.1.14 build).
- FFmpeg n9.1 headers for compiling mpv and the wrapper. The libraries come
  from the local `ffmpeg-kit-next-9.1.0.aar` (see `scripts/ffmpeg-kit/README.md`).

## Files

- `Dockerfile`: Ubuntu 26.04 build image.
- `prepare.sh`: downloads NDK r27c, FFmpeg n9.1 headers and the dependency sources.
- `depinfo.sh`, `download-deps.sh`, `mpv.sh`, `ffmpegkit.sh`: replace the same files
  in the `v0.1.14` `buildscripts/` folders (`include/`, `scripts/`).
- `buildall.patch`: makes `prefix_name` exported in `buildall.sh` (needed so
  `mpv.sh` can pick the ffmpeg-kit ABI folder).
- `libplayer.sh`: builds `libplayer.so` for the 4 ABIs against the mpv 0.42.0
  headers, using the AAR's `libmpv.so`/`libxml2.so`/`libpostproc.so` and the
  ffmpeg-kit-next 9.1.0 `.so` files for linking.

## Build libmpv.so

1. Copy the `v0.1.14` `buildscripts/` tree into a Linux container from the image.
2. Replace the listed files; convert line endings to LF. In `buildall.sh`, export
   `prefix_name` and `cc_triple` in `loadarch` (same change as `buildall.patch`).
3. Put the ffmpeg-kit-next 9.1.0 `jni/<abi>` libraries in
   `/work/ffmpeg-kit/{arm64,armv7l,x86,x86_64}` and FFmpeg n9.1 headers in
   `/work/ffmpeg-src`.
4. Run `/work/prepare.sh` (without the ffmpeg download) and the dependency
   download, then for every arch (`arm64`, `armv7l`, `x86`, `x86_64`):
   `./buildall.sh --arch <arch> mpv`.
5. Copy `buildscripts/prefix/<arch>/lib/libmpv.so` over
   `jni/<abi>/libmpv.so` in the 0.1.14 AAR and zip it again.

The container must use internal disk, not a Windows bind mount (unzip of the NDK
over a shared folder is very slow).

## Build libplayer.so

1. Use the same container, with NDK r27c/r27d at `/work/android-ndk-r27c`, the mpv
   v0.42.0 source at `/work/mpv-0.42.0`, the FFmpeg n9.1 source at
   `/work/FFmpeg-n9.1`, the repo at `/work/repo` and the ffmpeg-kit-next 9.1.0
   `jni` folders at `/work/fk/<abi>`.
2. Run `REPO=/work/repo bash /work/repo/scripts/libmpv/libplayer.sh`. It clones
   `Secozzi/mpv-android` v0.1.14 (if missing), compiles the unchanged JNI sources
   with `ndk-build` (`APP_ABI` all 4, `APP_PLATFORM=android-21`,
   `APP_STL=c++_shared`, `APP_SUPPORT_FLEXIBLE_PAGE_SIZES=true`) and writes
   `/work/out/<abi>/libplayer.so`.
3. Copy the 4 `libplayer.so` files over `jni/<abi>/libplayer.so` in the AAR and
   zip it again (keep the same 21 entries: manifest, R.txt, classes.jar, metadata,
   `assets/cacert.pem`, and 4 files per ABI).

## Verification done on the FFmpeg 9.1 build

- All 4 ABIs: `NEEDED` matches the 0.1.14 `libmpv.so` (16 entries) and the 0.1.14
  `libplayer.so` (10 entries); `LOAD` aligned to 0x4000 on both.
- All 4 ABIs: every strong undefined symbol of the new `libmpv.so` and
  `libplayer.so` is defined by the ffmpeg-kit-next 9.1.0 libraries
  (`libav*.so`, `libsw*.so`, `libc++_shared.so`), the AAR's `libxml2.so` /
  `libpostproc.so`, or the Android API 24 system libraries. Only weak symbols
  stay unresolved.
- `libplayer.so`: 20 exported `Java_is_xyz_mpv_*` JNI functions on each ABI, same
  as 0.1.14.
- Not tested on a device in this repo step: playback, HLS seek, tracks, subtitles
  and downloads need an emulator/phone check.
