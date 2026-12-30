// FOX --> Chromecast: byte range for the local server (players ask for parts of a file)
package eu.kanade.tachiyomi.ui.player.cast

internal object ByteRange {
    sealed interface Result {
        data class Ok(val start: Long, val endInclusive: Long) : Result {
            val length: Long
                get() = endInclusive - start + 1
        }

        data object Unsatisfiable : Result
    }

    /**
     * Reads a `Range: bytes=...` header for a file of [length] bytes. Returns null when there is no
     * range header, [Result.Unsatisfiable] when the range cannot be served, or the byte window to
     * send. Only the first range of a multi-range header is used.
     */
    fun parse(header: String?, length: Long): Result? {
        val value = header?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (length <= 0) return Result.Unsatisfiable
        if (!value.startsWith("bytes=", ignoreCase = true)) return Result.Unsatisfiable
        val spec = value.substring(6).substringBefore(',').trim()
        val dash = spec.indexOf('-')
        if (dash < 0) return Result.Unsatisfiable
        val startText = spec.substring(0, dash).trim()
        val endText = spec.substring(dash + 1).trim()
        return try {
            if (startText.isEmpty()) {
                // bytes=-N: the last N bytes
                val suffix = endText.toLong()
                if (suffix <= 0) return Result.Unsatisfiable
                val start = (length - suffix).coerceAtLeast(0)
                Result.Ok(start, length - 1)
            } else {
                val start = startText.toLong()
                if (start < 0 || start >= length) return Result.Unsatisfiable
                val end = if (endText.isEmpty()) length - 1 else endText.toLong()
                if (end < start) return Result.Unsatisfiable
                Result.Ok(start, end.coerceAtMost(length - 1))
            }
        } catch (e: NumberFormatException) {
            Result.Unsatisfiable
        }
    }
}
// FOX <--
