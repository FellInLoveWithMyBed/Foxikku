#!/usr/bin/env bash
# Foxikku TLS patch for FFmpeg n9.1 (run from the FFmpeg source root):
#  1. libavformat/aviobuf.c: ffio_copy_url_options also copies the TLS options
#     (ca_file, tls_verify, verifyhost) so HLS playlist/segment requests inherit
#     -ca_file from the main input.
#  2. libavformat/tls_openssl.c: when no ca_file is given, load the Android
#     system CA store (APEX on Android 14+, /system/etc/security/cacerts before),
#     because the OpenSSL build-time cert path does not exist on a device.
#     The CA files are loaded one by one: the hashed-directory lookup of
#     SSL_CTX_load_verify_locations() does not find Android's hashed file names.
set -e
cd "${1:-.}"
[ -f libavformat/aviobuf.c ] && [ -f libavformat/tls_openssl.c ] || { echo "run from FFmpeg source root" >&2; exit 1; }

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

repl("libavformat/tls_openssl.c",
['''static av_cold int openssl_init_ca_key_cert(URLContext *h)'''],
'''#ifdef __ANDROID__
#include <dirent.h>
#include <limits.h>
#include <pthread.h>
#include <sys/stat.h>

// FOX: Android has no OpenSSL default CA path. Build a shared X509_STORE from
// the system CA files (APEX on Android 14+, /system/etc/security/cacerts before).
// The hashed directory lookup of SSL_CTX_load_verify_locations() does not find
// Android's hashed file names, so load every CA file directly.
static X509_STORE *fox_android_ca_store;
static pthread_once_t fox_android_ca_once = PTHREAD_ONCE_INIT;

static void fox_load_android_ca_dir(X509_STORE *store, const char *dir)
{
    DIR *d = opendir(dir);
    struct dirent *e;
    X509_LOOKUP *lookup;

    if (!d)
        return;
    lookup = X509_STORE_add_lookup(store, X509_LOOKUP_file());
    if (!lookup) {
        closedir(d);
        return;
    }
    while ((e = readdir(d))) {
        char path[PATH_MAX];
        struct stat st;
        if (e->d_name[0] == '.')
            continue;
        snprintf(path, sizeof(path), "%s/%s", dir, e->d_name);
        if (stat(path, &st) < 0 || !S_ISREG(st.st_mode))
            continue;
        X509_LOOKUP_load_file(lookup, path, X509_FILETYPE_PEM);
    }
    closedir(d);
}

static void fox_init_android_ca_store(void)
{
    X509_STORE *store = X509_STORE_new();
    if (!store)
        return;
    fox_load_android_ca_dir(store, "/apex/com.android.conscrypt/cacerts");
    fox_load_android_ca_dir(store, "/system/etc/security/cacerts");
    fox_android_ca_store = store;
}

static void fox_set_android_ca_store(SSL_CTX *ctx)
{
    pthread_once(&fox_android_ca_once, fox_init_android_ca_store);
    if (fox_android_ca_store)
        SSL_CTX_set1_cert_store(ctx, fox_android_ca_store);
}
#endif

static av_cold int openssl_init_ca_key_cert(URLContext *h)''')

OLD_ELSE = '''    } else {
        if (!SSL_CTX_set_default_verify_paths(c->ctx)) {
            // Only log the failure but do not error out, as this is not fatal
            av_log(h, AV_LOG_WARNING, "Failure setting default verify locations: %s\\n",
                openssl_get_error(c));
        }
    }
'''
OLD_ELSE_PATCHED = '''    } else {
        if (!SSL_CTX_set_default_verify_paths(c->ctx)) {
            // Only log the failure but do not error out, as this is not fatal
            av_log(h, AV_LOG_WARNING, "Failure setting default verify locations: %s\\n",
                openssl_get_error(c));
        }
#ifdef __ANDROID__
        // FOX: the OpenSSL build-time cert path does not exist on Android.
        // Load the system CA store: APEX on Android 14+, /system on older releases.
        SSL_CTX_load_verify_locations(c->ctx, NULL, "/apex/com.android.conscrypt/cacerts");
        SSL_CTX_load_verify_locations(c->ctx, NULL, "/system/etc/security/cacerts");
#endif
    }
'''
NEW_ELSE = '''    } else {
        if (!SSL_CTX_set_default_verify_paths(c->ctx)) {
            // Only log the failure but do not error out, as this is not fatal
            av_log(h, AV_LOG_WARNING, "Failure setting default verify locations: %s\\n",
                openssl_get_error(c));
        }
#ifdef __ANDROID__
        // FOX: the OpenSSL build-time cert path does not exist on Android.
        fox_set_android_ca_store(c->ctx);
#endif
    }
'''
repl("libavformat/tls_openssl.c", [OLD_ELSE_PATCHED, OLD_ELSE], NEW_ELSE)
PY

git diff --stat
