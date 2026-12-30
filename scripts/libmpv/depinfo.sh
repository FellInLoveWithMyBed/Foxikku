#!/bin/bash -e

v_sdk=11076708_latest
v_ndk=r27c
v_ndk_n=27.2.12479018
v_sdk_platform=35
v_sdk_build_tools=35.0.0

v_lua=5.2.4
v_unibreak=6.1
v_harfbuzz=13.0.1
v_fribidi=1.0.16
v_freetype=2.14.2
v_mbedtls=3.6.5
v_ffmpeg=n9.1
v_libxml2=2.15.2
v_fontconfig=2.17.1
v_libass=0.17.5
v_libplacebo=v7.387.0
v_mpv=v0.42.0

dep_mbedtls=()
dep_dav1d=()
dep_libxml2=()
dep_freetype2=()
dep_fontconfig=(libxml2 freetype2)
dep_fribidi=()
dep_harfbuzz=()
dep_unibreak=()
dep_libass=(freetype2 fontconfig fribidi harfbuzz unibreak)
dep_lua=()
dep_libplacebo=()
dep_mpv=(libass lua libplacebo)
