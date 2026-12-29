package eu.kanade.tachiyomi.data.download

import java.io.IOException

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
