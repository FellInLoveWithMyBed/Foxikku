#!/bin/bash -e
. ./include/depinfo.sh
[ -z "$WGET" ] && WGET=wget
mkdir -p deps && cd deps
[ ! -d lua ] && mkdir lua && $WGET -q "https://www.lua.org/ftp/lua-$v_lua.tar.gz" -O - | tar -xz -C lua --strip-components=1
[ ! -d unibreak ] && mkdir unibreak && $WGET -q "https://github.com/adah1972/libunibreak/releases/download/libunibreak_${v_unibreak//./_}/libunibreak-${v_unibreak}.tar.gz" -O - | tar -xz -C unibreak --strip-components=1
[ ! -d harfbuzz ] && mkdir harfbuzz && $WGET -q "https://github.com/harfbuzz/harfbuzz/releases/download/$v_harfbuzz/harfbuzz-$v_harfbuzz.tar.xz" -O - | tar -xJ -C harfbuzz --strip-components=1
[ ! -d fribidi ] && mkdir fribidi && $WGET -q "https://github.com/fribidi/fribidi/releases/download/v$v_fribidi/fribidi-$v_fribidi.tar.xz" -O - | tar -xJ -C fribidi --strip-components=1
[ ! -d freetype2 ] && mkdir freetype2 && $WGET -q "https://github.com/freetype/freetype/archive/refs/tags/VER-${v_freetype//./-}.tar.gz" -O - | tar -xz -C freetype2 --strip-components=1
[ ! -d libxml2 ] && mkdir libxml2 && $WGET -q "https://gitlab.gnome.org/GNOME/libxml2/-/archive/v${v_libxml2}/libxml2-v${v_libxml2}.tar.gz" -O - | tar -xz -C libxml2 --strip-components=1
[ ! -d fontconfig ] && mkdir fontconfig && $WGET -q "https://gitlab.freedesktop.org/fontconfig/fontconfig/-/archive/${v_fontconfig}/fontconfig-${v_fontconfig}.tar.gz" -O - | tar -xz -C fontconfig --strip-components=1
[ ! -d libass ] && git clone -q --depth 1 --branch $v_libass https://github.com/libass/libass
[ ! -d libplacebo ] && git clone -q --depth 1 --branch $v_libplacebo --recursive --shallow-submodules https://github.com/haasn/libplacebo
[ ! -d mpv ] && mkdir mpv && $WGET -q "https://github.com/mpv-player/mpv/archive/refs/tags/${v_mpv}.tar.gz" -O - | tar -xz -C mpv --strip-components=1
cd ..
