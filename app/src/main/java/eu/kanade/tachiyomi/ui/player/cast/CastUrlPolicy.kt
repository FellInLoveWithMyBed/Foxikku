// FOX --> Chromecast: how a stream or track link reaches the TV
package eu.kanade.tachiyomi.ui.player.cast

import java.net.URLDecoder

internal object CastUrlPolicy {
    enum class Kind {
        /** The TV can open the link as it is. */
        DIRECT,

        /** A link on the phone itself (127.0.0.1 / localhost, e.g. the torrent server); the phone must pass it on. */
        LOOPBACK,

        /** A file on the phone (content://, file:// or a plain path); the phone must serve it. */
        LOCAL,

        /** Nothing the TV can open (magnet links, data urls, other protocols). */
        UNSUPPORTED,
    }

    fun kindOf(url: String): Kind {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return Kind.UNSUPPORTED
        val lower = trimmed.lowercase()
        return when {
            lower.startsWith("http://") || lower.startsWith("https://") -> {
                val authority = lower.substringAfter("://")
                    .substringBefore('/')
                    .substringBefore('?')
                    .substringBefore('#')
                if (isLoopbackAuthority(authority)) Kind.LOOPBACK else Kind.DIRECT
            }

            lower.startsWith("content://") || lower.startsWith("file://") -> Kind.LOCAL

            lower.startsWith("magnet:") || lower.startsWith("data:") || lower.startsWith("rtmp") ||
                lower.contains("://") -> Kind.UNSUPPORTED

            else -> Kind.LOCAL
        }
    }

    private fun isLoopbackAuthority(authority: String): Boolean {
        val hostPort = authority.substringAfterLast('@')
        if (hostPort.startsWith("[::1]")) return true
        val host = hostPort.substringBefore(':')
        return host == "127.0.0.1" || host == "localhost"
    }

    fun videoContentType(urlOrName: String): String = when (extensionOf(urlOrName)) {
        "m3u8" -> "application/x-mpegURL"
        "mpd" -> "application/dash+xml"
        "webm" -> "video/webm"
        "mkv" -> "video/x-matroska"
        "ts" -> "video/mp2t"
        "mov" -> "video/quicktime"
        else -> "video/mp4"
    }

    fun subtitleContentType(url: String): String = when (extensionOf(url)) {
        "srt" -> "application/x-subrip"
        "ass", "ssa" -> "text/x-ssa"
        else -> "text/vtt"
    }

    /** A safe file name with the extension kept, built from the last part of the link. */
    fun fileName(url: String): String {
        val path = url.substringBefore('?').substringBefore('#')
        val raw = path.substringAfterLast('/')
        val decoded = runCatching { URLDecoder.decode(raw.replace("+", "%2B"), "UTF-8") }
            .getOrDefault(raw)
            .substringAfterLast('/')
            .substringAfterLast('\\')
        val name = decoded.filter { it.isLetterOrDigit() || it == '.' || it == '-' || it == '_' }.trim('.')
        return name.ifBlank { "video" }
    }

    private fun extensionOf(urlOrName: String): String {
        val path = urlOrName.substringBefore('?').substringBefore('#')
        val name = path.substringAfterLast('/')
        val dot = name.lastIndexOf('.')
        if (dot < 0 || dot == name.length - 1) return ""
        val extension = name.substring(dot + 1).lowercase()
        return if (extension.length in 1..5 && extension.all { it.isLetterOrDigit() }) extension else ""
    }
}
// FOX <--
