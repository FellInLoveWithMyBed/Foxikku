package eu.kanade.tachiyomi.data.download

import com.hippo.unifile.UniFile
import java.io.IOException

/**
 * Minimum free space required before a download starts or finishes: 200 MB.
 */
internal const val MIN_DISK_SPACE = 200L * 1024 * 1024

/**
 * Returns true when the free space check failed or is below the threshold.
 */
internal fun isLowDiskSpace(availableSpace: Long, minSpace: Long = MIN_DISK_SPACE): Boolean {
    return availableSpace != -1L && availableSpace < minSpace
}

/**
 * Returns the image extension detected from the file bytes. Fails for non-image data.
 */
internal fun requireImageExtension(extension: String?, message: String): String {
    return extension ?: throw IOException(message)
}

/**
 * Fails when the downloaded page cannot be decoded as an image.
 */
internal fun requireValidImage(valid: Boolean, message: String) {
    if (!valid) {
        throw IOException(message)
    }
}

/**
 * Fails when a finished download could not be moved to its final name.
 * Without this check a chapter or episode is marked downloaded while its file is missing.
 */
internal fun requireDownloadRenamed(renamed: Boolean, targetName: String) {
    if (!renamed) {
        throw IOException("Failed to move download to $targetName")
    }
}

/**
 * Returns true when the temporary folder holds exactly one finished video file.
 * A `.tmp` file does not count as a finished video.
 */
internal fun isAnimeDownloadComplete(fileNames: List<String?>): Boolean {
    return fileNames.count { name -> name != null && name.substringAfterLast('.', "") != "tmp" } == 1
}

/**
 * Adds the temporary folder name of every final download directory name.
 * Deleting a chapter or episode must also delete its partly downloaded temporary folder.
 */
internal fun downloadDirNamesWithTmp(names: List<String>, tmpSuffix: String): List<String> {
    return names.flatMap { listOf(it, "$it$tmpSuffix") }
}

/**
 * Finds a child by listing the parent. A direct findFile query on a missing SAF child makes
 * MediaProvider log an IllegalArgumentException for every level of a missing download folder.
 */
internal fun findDownloadChild(parent: UniFile?, name: String): UniFile? {
    return parent?.listFiles()?.firstOrNull { it.name == name }
}

/**
 * Fails with a message the user can act on when a chapter or episode folder cannot be created.
 * A missing folder returns null from UniFile.createDirectory, which must not turn into a crash.
 */
internal fun requireDownloadDirectory(directory: UniFile?, message: String): UniFile {
    return directory ?: throw IOException(message)
}

/**
 * Fails when a download did not finish. An error is shown instead of a silent ERROR state.
 */
internal fun requireDownloadComplete(complete: Boolean, message: String) {
    if (!complete) {
        throw IOException(message)
    }
}

/**
 * Picks the downloads that should run now: one per source, in queue order, only the unfinished
 * ones, and at most [maxParallelSources] different sources at once (clamped to 1 to 5).
 */
internal fun <T> selectActiveDownloads(
    downloads: List<T>,
    maxParallelSources: Int,
    sourceOf: (T) -> Any,
    isActive: (T) -> Boolean,
): List<T> {
    return downloads.asSequence()
        .filter(isActive)
        .groupBy(sourceOf)
        .toList()
        .take(maxParallelSources.coerceIn(1, 5))
        .map { (_, sourceDownloads) -> sourceDownloads.first() }
}

private const val MAX_SESSION_ERROR_CHARS = 300
private const val MAX_CAUSE_LINES = 2

// Lines that name a real cause (TLS, DNS, HTTP status) are kept before the generic ffmpeg
// "Error opening input ... I/O error" lines that only repeat the failure.
private val CAUSE_LINE_REGEX = Regex(
    "(?i)certificate|\\btls\\b|\\bssl\\b|verify|\\bdns\\b|resolve|refused|handshake|forbidden|" +
        "unauthorized|not found|server returned|timed out|timeout|unreachable|no route|\\b[45]\\d\\d\\b",
)

/**
 * Reads the duration from ffprobe output. Returns null for empty, non-numeric or non-positive text.
 */
internal fun parseProbeDuration(output: String?): Float? {
    return output?.trim()?.toFloatOrNull()?.takeIf { it.isFinite() && it > 0f }
}

/**
 * Returns a short, never empty reason for a failed ffprobe or ffmpeg session.
 * It uses the first line of the fail stack trace, else the last output lines, else the exit code.
 */
internal fun sessionFailureReason(
    returnCode: Int?,
    output: String?,
    failStackTrace: String?,
): String {
    val stackLine = failStackTrace
        ?.lineSequence()
        ?.map { it.trim() }
        ?.firstOrNull { it.isNotEmpty() && !it.startsWith("at ") }
    if (!stackLine.isNullOrEmpty()) return stackLine.take(MAX_SESSION_ERROR_CHARS)

    val lines = output
        ?.lineSequence()
        ?.map { it.trim() }
        ?.filter { it.isNotEmpty() }
        ?.toList()
        .orEmpty()
    val causes = lines.filter { CAUSE_LINE_REGEX.containsMatchIn(it) }
    val picked = if (causes.isNotEmpty()) causes.takeLast(MAX_CAUSE_LINES) else lines.takeLast(3)
    val outputText = picked.joinToString(" ")
    if (outputText.isNotEmpty()) return outputText.take(MAX_SESSION_ERROR_CHARS)

    return if (returnCode != null) "exit code $returnCode" else "unknown error"
}

/**
 * Picks the message for an unfinished download: low storage space or a general download error.
 */
internal fun downloadIncompleteMessage(
    lowSpace: Boolean,
    lowSpaceMessage: String,
    unknownMessage: String,
): String {
    return if (lowSpace) lowSpaceMessage else unknownMessage
}
