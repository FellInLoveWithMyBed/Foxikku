#!/usr/bin/env bash
# Foxikku patch for the FFmpegKitNext 9.1.0 AAR (run in the fkbuild container):
#   bash patch-mpv-log.sh /work/ffmpeg-kit-next
# libmpv links the same libavutil.so as ffmpeg-kit-next (both in the APK).
# mpv installs its own av_log callback when the player opens, so ffmpeg-kit
# stops receiving FFmpeg logs: sessions end with empty output (e.g. "exit code 1"
# without the real certificate error). Re-install the ffmpeg-kit log/statistics
# callbacks at the start of every ffmpeg/ffprobe session while redirection is on.
set -e
ROOT="${1:-/work/ffmpeg-kit-next}"
CPP="$ROOT/android/ffmpeg-kit-next-android-lib/src/main/cpp"
[ -f "$CPP/ffmpegkit.c" ] && [ -f "$CPP/ffprobekit.c" ] || { echo "run from the ffmpeg-kit-next root" >&2; exit 1; }

python3 - "$CPP" <<'PY'
import sys

cpp = sys.argv[1]

def repl(path, old, new):
    with open(path) as f:
        s = f.read()
    if new in s:
        print(path, "already patched")
        return
    if old not in s:
        print("PATTERN NOT FOUND in", path)
        sys.exit(1)
    with open(path, "w") as f:
        f.write(s.replace(old, new, 1))
    print(path, "patched")

repl(cpp + "/ffmpegkit.c",
'''int ffmpegkit_redirection_enabled(void) { return redirectionEnabled; }''',
'''int ffmpegkit_redirection_enabled(void) { return redirectionEnabled; }

/*
 * FOX: libavutil.so is shared with libmpv (both in the APK). mpv calls
 * av_log_set_callback() for itself when the player opens, which replaces the
 * ffmpeg-kit callbacks: later ffmpeg/ffprobe sessions then collect no logs and
 * their output is empty. Re-install our callbacks before every session.
 */
void ffmpegkit_statistics_callback_function(int frameNumber, float fps, float quality, int64_t size, double time, double bitrate, double speed);

void ffmpegkit_rearm_log_redirection(void) {
    pthread_mutex_lock(&redirectionMutex);
    if (redirectionEnabled != 0) {
        av_log_set_callback(ffmpegkit_log_callback_function);
        set_report_callback(ffmpegkit_statistics_callback_function);
    }
    pthread_mutex_unlock(&redirectionMutex);
}''')

repl(cpp + "/ffmpegkit.c",
'''    // SETS DEFAULT LOG LEVEL BEFORE STARTING A NEW RUN
    av_log_set_level(configuredLogLevel);

    if (stringArray) {
        int programArgumentCount = (*env)->GetArrayLength(env, stringArray);
        argumentCount = programArgumentCount + 1;

        tempArray =
            (jstring *)av_mallocz(sizeof(jstring) * programArgumentCount);
    }

    /* PRESERVE USAGE FORMAT
     *
     * ffmpeg <arguments>
     */''',
'''    // SETS DEFAULT LOG LEVEL BEFORE STARTING A NEW RUN
    av_log_set_level(configuredLogLevel);
    ffmpegkit_rearm_log_redirection();

    if (stringArray) {
        int programArgumentCount = (*env)->GetArrayLength(env, stringArray);
        argumentCount = programArgumentCount + 1;

        tempArray =
            (jstring *)av_mallocz(sizeof(jstring) * programArgumentCount);
    }

    /* PRESERVE USAGE FORMAT
     *
     * ffmpeg <arguments>
     */''')

repl(cpp + "/ffprobekit.c",
'''extern void resetMessagesInTransmit(long sessionId);''',
'''extern void resetMessagesInTransmit(long sessionId);
/* FOX: re-install the av_log callback taken by libmpv (see ffmpegkit.c) */
extern void ffmpegkit_rearm_log_redirection(void);''')

# both ffprobe JNI entry points set the log level; re-arm right after it
with open(cpp + "/ffprobekit.c") as f:
    s = f.read()
old = '''    // SETS DEFAULT LOG LEVEL BEFORE STARTING A NEW RUN
    av_log_set_level(configuredLogLevel);
'''
new = '''    // SETS DEFAULT LOG LEVEL BEFORE STARTING A NEW RUN
    av_log_set_level(configuredLogLevel);
    ffmpegkit_rearm_log_redirection();
'''
count = s.count(old)
if "ffmpegkit_rearm_log_redirection();" in s and count == 0:
    print(cpp + "/ffprobekit.c", "already patched")
elif count == 2:
    with open(cpp + "/ffprobekit.c", "w") as f:
        f.write(s.replace(old, new))
    print(cpp + "/ffprobekit.c", "patched 2 call sites")
else:
    print("UNEXPECTED call site count:", count)
    sys.exit(1)
PY
grep -n "ffmpegkit_rearm_log_redirection" "$CPP/ffmpegkit.c" "$CPP/ffprobekit.c"
