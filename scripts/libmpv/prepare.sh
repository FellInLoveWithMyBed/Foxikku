#!/bin/bash
set -e
cd /work/mpv-android/buildscripts
mkdir -p sdk
if [ ! -d sdk/android-ndk-r27c ]; then
  echo "downloading NDK..."
  wget -q https://dl.google.com/android/repository/android-ndk-r27c-linux.zip -O /tmp/ndk.zip
  unzip -q /tmp/ndk.zip -d sdk
  rm /tmp/ndk.zip
  echo "NDK ready"
fi
if [ ! -d /work/ffmpeg-src/libavcodec ]; then
  echo "downloading ffmpeg headers..."
  mkdir -p /work/ffmpeg-src
  wget -q https://github.com/FFmpeg/FFmpeg/archive/refs/tags/n9.1.tar.gz -O - | tar -xz -C /work/ffmpeg-src --strip-components=1
  echo "ffmpeg src ready"
fi
echo "downloading deps..."
./include/download-deps.sh
echo "deps ready"
ls deps
