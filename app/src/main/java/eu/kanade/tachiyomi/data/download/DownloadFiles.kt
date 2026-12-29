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
