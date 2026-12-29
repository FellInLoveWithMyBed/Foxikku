# libmpv 0.42.0 for Foxikku

The player uses a local AAR, `app/libs/mpv-android-lib-0.1.14-foxikku.aar`.
It is the official `io.github.secozzi:mpv-android-lib:0.1.14` AAR (same Java/Kotlin
classes, `cacert.pem`) with the native libraries rebuilt for mpv v0.42.0:

- `jni/<abi>/libmpv.so`: built from mpv v0.42.0 (see below).
- `jni/<abi>/libplayer.so`: the 0.1.14 JNI wrapper (`lib/src/main/jni` of
  `Secozzi/mpv-android` tag `v0.1.14`), rebuilt against the mpv 0.42.0 headers.
  The Java/Kotlin API is unchanged (`is.xyz.mpv.MPV`, `BaseMPVView`, `MPVNode`,
  `Utils`). `libplayer.sh` builds it.
- `jni/<abi>/libxml2.so`, `jni/<abi>/libpostproc.so`: unchanged from 0.1.14.

The new `libmpv.so` is linked against the FFmpeg n7.1 shared libraries that
`com.github.jmir1:ffmpeg-kit:1.18` already ships (`libavcodec`, `libavformat`,
`libavutil`, `libswscale`, `libswresample`, `libavfilter`, `libavdevice`,
`libc++_shared`). It does not ship its own `libav*.so`, so there is no clash with
the downloader that still uses ffmpeg-kit. Its NEEDED list is the same as the
0.1.14 `libmpv.so`. `libplayer.so` links `libmpv.so`, ffmpeg-kit's `libavcodec.so`
and `libswscale.so`, `libc++_shared.so`, `liblog`, `libGLESv3`, `libEGL`, `libc`,
`libm`, `libdl` (same 10 NEEDED entries as the 0.1.14 `libplayer.so`).

## Sources

- Base: `Secozzi/mpv-android` tag `v0.1.14`, `buildscripts/` (NDK r27c, API 21,
  16 KB page alignment) and `lib/src/main/jni/` (wrapper C++ sources).
- mpv `v0.42.0`, libplacebo `v7.387.0`, libass `0.17.5`, lua 5.2.4, libunibreak 6.1,
  harfbuzz 13.0.1, fribidi 1.0.16, freetype 2.14.2, fontconfig 2.17.1, libxml2 2.15.2
  (all static except libxml2, like the 0.1.14 build).
- FFmpeg n7.1 headers only, for compiling mpv and the wrapper. The libraries come
  from the ffmpeg-kit 1.18 AAR.

## Files

- `Dockerfile`: Ubuntu 26.04 build image.
- `prepare.sh`: downloads NDK r27c, FFmpeg n7.1 headers and the dependency sources.
- `depinfo.sh`, `download-deps.sh`, `mpv.sh`, `ffmpegkit.sh`: replace the same files
  in the `v0.1.14` `buildscripts/` folders (`include/`, `scripts/`).
- `buildall.patch`: makes `prefix_name` exported in `buildall.sh` (needed so
  `mpv.sh` can pick the ffmpeg-kit ABI folder).
- `libplayer.sh`: builds `libplayer.so` for the 4 ABIs against the mpv 0.42.0
  headers, using the AAR's `libmpv.so`/`libxml2.so`/`libpostproc.so` and the
  ffmpeg-kit 1.18 `.so` files for linking.

## Build libmpv.so

1. Copy the `v0.1.14` `buildscripts/` tree into a Linux container from the image.
2. Replace the listed files and apply `buildall.patch`; convert line endings to LF.
3. Put the ffmpeg-kit 1.18 `jni/<abi>` libraries in `/work/ffmpeg-kit/{arm64,armv7l,x86,x86_64}`.
4. Run `/work/prepare.sh`, then for every arch (`arm64`, `armv7l`, `x86`, `x86_64`):
   `./buildall.sh --arch <arch> mpv`.
5. Copy `buildscripts/prefix/<arch>/lib/libmpv.so` over
   `jni/<abi>/libmpv.so` in the 0.1.14 AAR and zip it again.

The container must use internal disk, not a Windows bind mount (unzip of the NDK
over a shared folder is very slow).

## Build libplayer.so

1. Use the same container, with NDK r27c at `/work/android-ndk-r27c`, the mpv
   v0.42.0 source at `/work/mpv-0.42.0`, the FFmpeg n7.1 source at
   `/work/FFmpeg-n7.1`, the repo at `/work/repo` and the ffmpeg-kit 1.18 `jni`
   folders at `/work/fk/<abi>` (copy them from the Gradle cache or the AAR).
2. Run `REPO=/work/repo bash /work/repo/scripts/libmpv/libplayer.sh`. It clones
   `Secozzi/mpv-android` v0.1.14 (if missing), compiles the unchanged JNI sources
   with `ndk-build` (`APP_ABI` all 4, `APP_PLATFORM=android-21`,
   `APP_STL=c++_shared`, `APP_SUPPORT_FLEXIBLE_PAGE_SIZES=true`) and writes
   `/work/out/<abi>/libplayer.so`.
3. Copy the 4 `libplayer.so` files over `jni/<abi>/libplayer.so` in the AAR and
   zip it again (keep the same 21 entries: manifest, R.txt, classes.jar, metadata,
   `assets/cacert.pem`, and 4 files per ABI).

The result is code-identical to the 0.1.14 `libplayer.so`: the mpv client API
(`mpv_format`, `mpv_event_id`, `mpv_event`/`mpv_node`) did not change between
mpv 0.41.0 (the 0.1.14 build) and 0.42.0. The binaries differ only in the ELF
build-id (19 bytes per ABI, same sizes: arm64-v8a 34,480; armeabi-v7a 24,204;
x86 29,436; x86_64 33,552 bytes). The `libplayer.so` of
AngelKrak/mpv-android v0.2.1 is also code-identical to 0.1.14; its only
difference is the FFmpeg version symbols (`LIBSWSCALE_8`/`LIBAVCODEC_61`).

## Verification done on the built files

- All 4 ABIs: `NEEDED` matches the 0.1.14 `libmpv.so` (16 entries) and the 0.1.14
  `libplayer.so` (10 entries); `LOAD` aligned to 0x4000 on both.
- No undefined symbol of the new `libmpv.so` is missing from ffmpeg-kit 1.18,
  `libxml2.so`, `libpostproc.so` and the Android system libraries (only the weak
  `memfd_create`, same as 0.1.14).
- Every symbol `libplayer.so` needs from `libmpv.so` is exported by the new
  `libmpv.so`. The only removed export is `pl_log_create_364` (unused).
- `libplayer.so`: 20 exported `Java_is_xyz_mpv_*` JNI functions on each ABI, same
  as 0.1.14; 18 `mpv_*` imports, all exported by the new `libmpv.so`.
- Gradle `:app:compileDebugKotlin :app:testDebugUnitTest :app:spotlessCheck` green
  with the new AAR (see `TEST_NOTES.md`, section 45).
- Not tested on a device in this repo step: playback, HLS seek, tracks, subtitles
  and downloads need an emulator/phone check.
