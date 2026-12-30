#!/bin/bash -e
# Patch a fresh arthenica/ffmpeg-kit-next v9.0.2 checkout to build with FFmpeg n9.1.
# Run from the ffmpeg-kit-next repository root.
cd "$(dirname "$0")"
[ -f scripts/source.sh ] || { echo "run from ffmpeg-kit-next root" >&2; exit 1; }

sed -i 's/SOURCE_ID="n9.0.2"/SOURCE_ID="n9.1"/' scripts/source.sh
sed -i 's/#define FFMPEG_KIT_VERSION "9.0.2"/#define FFMPEG_KIT_VERSION "9.1.0"/' \
  android/ffmpeg-kit-next-android-lib/src/main/cpp/ffmpegkit.h
sed -i 's/versionName "9.0.2"/versionName "9.1.0"/' \
  android/ffmpeg-kit-next-android-lib/build.gradle

# FFmpeg n9.1 dropped compat/va_copy.h and libavutil/libm.h.
sed -i '/#include "compat\/va_copy.h"/d' \
  android/ffmpeg-kit-next-android-lib/src/main/cpp/fftools/cmdutils.c
sed -i '/#include "libavutil\/libm.h"/d' \
  android/ffmpeg-kit-next-android-lib/src/main/cpp/fftools/cmdutils.c
sed -i '/#include "libavutil\/libm.h"/d' \
  android/ffmpeg-kit-next-android-lib/src/main/cpp/fftools/ffprobe.c

echo "FFmpegKitNext patched for FFmpeg n9.1"
