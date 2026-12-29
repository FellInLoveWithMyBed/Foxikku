FROM ubuntu:26.04
ENV DEBIAN_FRONTEND=noninteractive
RUN apt-get update && apt-get install -y build-essential curl git libtool pkg-config python3 python3-pip unzip wget lld clang cmake ninja-build meson autoconf automake libtool-bin yasm nasm texinfo help2man gperf autopoint bison flex gettext file && apt-get clean && rm -rf /var/lib/apt/lists/*
RUN pip3 install --break-system-packages jsonschema jinja2
RUN mkdir -p /work
