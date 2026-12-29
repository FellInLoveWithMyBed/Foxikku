#!/bin/bash -e
prefix_dir="$1"
abi="$2"
src=/work/ffmpeg-src
fk=/work/ffmpeg-kit/$abi
mkdir -p "$prefix_dir/include" "$prefix_dir/lib/pkgconfig"
for d in libavcodec libavdevice libavfilter libavformat libavutil libswresample libswscale; do
	cp -rf "$src/$d" "$prefix_dir/include/"
done
case "$abi" in
	arm64|x86|x86_64) fast=1 ;;
	*) fast=0 ;;
esac
printf '#define AV_HAVE_BIGENDIAN 0\n#define AV_HAVE_FAST_UNALIGNED %s\n' "$fast" > "$prefix_dir/include/libavutil/avconfig.h"
printf '#define FFMPEG_VERSION "n7.1"\n' > "$prefix_dir/include/libavutil/ffversion.h"
for l in avcodec avdevice avfilter avformat avutil swresample swscale; do
	cp -f "$fk/lib$l.so" "$prefix_dir/lib/lib$l.so"
done
write_pc() {
	local name="$1" ver="$2"
	cat > "$prefix_dir/lib/pkgconfig/$name.pc" <<PC
prefix=/usr/local
exec_prefix=\${prefix}
libdir=\${prefix}/lib
includedir=\${prefix}/include

Name: $name
Description: FFmpeg $name from ffmpeg-kit 1.18
Version: $ver
Libs: -L\${libdir} -l$name
Libs.private: -lm -lz
Cflags: -I\${includedir}
PC
}
write_pc libavcodec 61.19.100
write_pc libavdevice 61.3.100
write_pc libavfilter 10.4.100
write_pc libavformat 61.7.100
write_pc libavutil 59.39.100
write_pc libswresample 5.3.100
write_pc libswscale 8.3.100
