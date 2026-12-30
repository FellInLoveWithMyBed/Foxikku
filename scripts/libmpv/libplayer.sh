#!/bin/bash -e
# Builds libplayer.so (the app-side libmpv JNI wrapper) against the mpv 0.42.0 headers.
#
# The wrapper source is the unchanged Secozzi/mpv-android v0.1.14 `lib/src/main/jni`
# tree (the Java/Kotlin API stays the same). It is compiled with NDK r27c, API 21,
# 16 KB page alignment, and linked against the same libraries as before:
#   libmpv.so (new, mpv 0.42.0), libavcodec.so and libswscale.so (ffmpeg-kit-next 9.1.0),
#   libxml2.so, libpostproc.so and libc++_shared.so.
#
# Run inside Docker with internal disk (the NDK unpack is slow on shared folders):
#   WORK=/work REPO=/work/repo bash $REPO/scripts/libmpv/libplayer.sh
#
# Inputs (defaults under $WORK):
#   AAR        $WORK/repo/app/libs/mpv-android-lib-0.1.14-foxikku.aar
#              (libmpv.so, libxml2.so, libpostproc.so; gets updated in place only by hand)
#   FFMPEG_KIT $WORK/fk      ffmpeg-kit-next 9.1.0 jni libs: $FFMPEG_KIT/<abi>/*.so
#   MPV_SRC    $WORK/mpv-0.42.0       mpv v0.42.0 source (headers only)
#   FF_SRC     $WORK/FFmpeg-n9.1      FFmpeg n9.1 source (headers only)
#   NDK        $WORK/android-ndk-r27c
#   SRC        $WORK/mpav             Secozzi/mpv-android v0.1.14 (cloned if absent)
# Output: $WORK/out/<abi>/libplayer.so for arm64-v8a, armeabi-v7a, x86, x86_64.
WORK=${WORK:-/work}
REPO=${REPO:-$WORK/repo}
AAR=${AAR:-$REPO/app/libs/mpv-android-lib-0.1.14-foxikku.aar}
FFMPEG_KIT=${FFMPEG_KIT:-$WORK/fk}
MPV_SRC=${MPV_SRC:-$WORK/mpv-0.42.0}
FF_SRC=${FF_SRC:-$WORK/FFmpeg-n9.1}
NDK=${NDK:-$WORK/android-ndk-r27c}
SRC=${SRC:-$WORK/mpav}
ABIS="arm64-v8a armeabi-v7a x86 x86_64"

if [ ! -d "$SRC/lib/src/main/jni" ]; then
	git clone -q --depth 1 --branch v0.1.14 https://github.com/Secozzi/mpv-android.git "$SRC"
fi
if [ ! -d "$NDK" ] || [ ! -d "$MPV_SRC/include/mpv" ] || [ ! -d "$FF_SRC/libavcodec" ]; then
	echo "missing NDK, mpv v0.42.0 source or FFmpeg n9.1 source; see README.md" >&2
	exit 1
fi

mkdir -p "$WORK/proj" "$WORK/out"
rm -rf "$WORK/proj/jni" "$WORK/aar-libplayer"
mkdir -p "$WORK/aar-libplayer"
cp "$AAR" "$WORK/aar-libplayer/aar.aar"
(cd "$WORK/aar-libplayer" && unzip -oq aar.aar 'jni/*' META-INF/*)
cp -r "$SRC/lib/src/main/jni" "$WORK/proj/jni"

for abi in $ABIS; do
	p="$WORK/prefix-libplayer/$abi"
	mkdir -p "$p/include" "$p/lib"
	cp -rf "$MPV_SRC/include/mpv" "$p/include/"
	for d in libavcodec libavformat libavutil libswscale libswresample libavfilter libavdevice; do
		cp -rf "$FF_SRC/$d" "$p/include/"
	done
	case "$abi" in
		arm64-v8a|x86|x86_64) fast=1 ;;
		*) fast=0 ;;
	esac
	printf '#define AV_HAVE_BIGENDIAN 0\n#define AV_HAVE_FAST_UNALIGNED %s\n' "$fast" > "$p/include/libavutil/avconfig.h"
	printf '#define FFMPEG_VERSION "n9.1"\n' > "$p/include/libavutil/ffversion.h"
	cp "$WORK/aar-libplayer/jni/$abi/libmpv.so" "$WORK/aar-libplayer/jni/$abi/libxml2.so" \
		"$WORK/aar-libplayer/jni/$abi/libpostproc.so" "$p/lib/"
	cp "$FFMPEG_KIT/$abi"/libav*.so "$FFMPEG_KIT/$abi/libswscale.so" "$FFMPEG_KIT/$abi/libswresample.so" \
		"$FFMPEG_KIT/$abi/libc++_shared.so" "$p/lib/"
done

cd "$WORK/proj"
"$NDK/ndk-build" APP_ABI="$ABIS" \
	PREFIX32="$WORK/prefix-libplayer/armeabi-v7a" \
	PREFIX64="$WORK/prefix-libplayer/arm64-v8a" \
	PREFIX_X86="$WORK/prefix-libplayer/x86" \
	PREFIX_X64="$WORK/prefix-libplayer/x86_64" \
	APP_SUPPORT_FLEXIBLE_PAGE_SIZES=true -j"$(nproc)"

for abi in $ABIS; do
	mkdir -p "$WORK/out/$abi"
	cp "libs/$abi/libplayer.so" "$WORK/out/$abi/libplayer.so"
	ls -l "$WORK/out/$abi/libplayer.so"
done
