#!/usr/bin/env bash
# Foxikku TLS patch for FFmpeg n9.1 (run from the FFmpeg source root):
#  libavformat/aviobuf.c: ffio_copy_url_options also copies the TLS options
#  (ca_file, tls_verify, verifyhost) so HLS playlist/segment requests inherit
#  -ca_file from the main input.
#
#  The Foxikku downloader always passes -ca_file "<app filesDir>/cacert.pem"
#  (copied from assets/cacert.pem in the mpv-android-lib AAR) for https inputs,
#  so no Android system CA store patch is needed. A build from this script
#  trusts the same bundle as the app.
set -e
cd "${1:-.}"
[ -f libavformat/aviobuf.c ] || { echo "run from FFmpeg source root" >&2; exit 1; }

python3 - <<'PY'
import sys

def repl(path, olds, new):
    with open(path) as f:
        s = f.read()
    if new in s:
        print(path, "already patched")
        return
    for old in olds:
        if old in s:
            with open(path, "w") as f:
                f.write(s.replace(old, new, 1))
            print(path, "patched")
            return
    print("PATTERN NOT FOUND in", path)
    sys.exit(1)

repl("libavformat/aviobuf.c",
['''        "headers", "user_agent", "cookies", "http_proxy", "referer", "rw_timeout", "icy", "prefer_libcurl", NULL };'''],
'''        "headers", "user_agent", "cookies", "http_proxy", "referer", "rw_timeout", "icy", "prefer_libcurl",
        /* FOX: give HLS segment/playlist requests the same TLS options (e.g. ca_file) as the main input */
        "ca_file", "tls_verify", "verifyhost", NULL };''')
PY

git diff --stat
