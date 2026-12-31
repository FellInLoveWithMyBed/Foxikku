/*
 * Copyright 2024 Abdallah Mehiz
 * https://github.com/abdallahmehiz/mpvKt
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package eu.kanade.tachiyomi.ui.player

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import `is`.xyz.mpv.Utils
import logcat.LogPriority
import logcat.logcat

internal fun Uri.openContentFd(context: Context): String? {
    return context.contentResolver.openFileDescriptor(this, "r")?.detachFd()?.let {
        Utils.findRealPath(it)?.also { _ ->
            ParcelFileDescriptor.adoptFd(it).close()
        } ?: "fd://$it"
    }
}

internal fun Uri.resolveUri(context: Context): String? {
    val filepath = when (scheme) {
        "file" -> path
        "content" -> openContentFd(context)
        "data" -> "data://$schemeSpecificPart"
        in Utils.PROTOCOLS -> toString()
        else -> null
    }

    if (filepath == null) logcat(LogPriority.ERROR) { "unknown scheme: $scheme" }
    return filepath
}

internal fun Uri.getFileName(context: Context): String? {
    return context.contentResolver.query(this, null, null, null, null)?.use { cursor ->
        val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        cursor.moveToFirst()
        cursor.getString(nameIndex)
    }
}

internal fun MpvHandle.command(cmd: Array<String>) = command(*cmd)

/**
 * The mpv handle when it is ready, else null. Reads the cached flag only (updated on the mpv
 * thread), so it is safe from any thread and never reads native mpv state.
 */
internal fun MpvHandle.ifInitialized(): MpvHandle? = takeIf { it.isInitialized }

/**
 * Sends the [block] to the mpv thread; it runs right after the handle is created (or at once when
 * called on the mpv thread), in call order, and only while the handle is alive. The handle is
 * created on the mpv thread now, so a block sent before creation is not lost.
 */
internal fun MpvHandle.whenInitialized(block: MpvHandle.() -> Unit) {
    runOnMpvThread { block() }
}

/**
 * Applies the resize mode aspect to mpv.
 *
 * `null` uses the container aspect the new way: `video-aspect-override=no` with
 * `video-aspect-method=container`. mpv 0.42 has no `video-aspect-mode` option; the
 * deprecation text names it by mistake. A ratio keeps `video-aspect-override=<ratio>`.
 */
internal fun MpvHandle.setAspectOverride(override: Double?) {
    if (override == null) {
        setPropertyString("video-aspect-override", "no")
        setPropertyString("video-aspect-method", "container")
    } else {
        setPropertyDouble("video-aspect-override", override)
    }
}
