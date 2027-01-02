// FOX --> recover legacy tracking updates only when the track type is unambiguous
package mihon.core.migration.migrations

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import eu.kanade.domain.track.anime.service.DelayedAnimeTrackingUpdateJob
import eu.kanade.domain.track.anime.store.DelayedAnimeTrackingStore
import eu.kanade.domain.track.manga.service.DelayedMangaTrackingUpdateJob
import eu.kanade.domain.track.manga.store.DelayedMangaTrackingStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import logcat.LogPriority
import mihon.core.migration.Migration
import mihon.core.migration.MigrationContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.track.anime.repository.AnimeTrackRepository
import tachiyomi.domain.track.manga.repository.MangaTrackRepository

/**
 * The old shared `tracking_queue` file stored only a track id and a progress value. Manga track
 * ids and anime track ids come from different tables and can overlap. A queued value is moved
 * only when its id exists in exactly one of the two track tables. Ambiguous, unknown and invalid
 * entries stay in the old file so we never write progress to the wrong track type. The new
 * stores do not read that file, so the migration logs each kept entry as not migrated.
 */
class RecoverLegacyTrackingQueueMigration : Migration {
    override val version = Migration.ALWAYS

    override suspend fun invoke(migrationContext: MigrationContext): Boolean {
        val context = migrationContext.get<Application>() ?: return false
        val legacy = context.getSharedPreferences(LEGACY_QUEUE_FILE, Context.MODE_PRIVATE)
        if (legacy.all.isEmpty()) return false

        val mangaRepository = migrationContext.get<MangaTrackRepository>() ?: return false
        val animeRepository = migrationContext.get<AnimeTrackRepository>() ?: return false
        val mangaStore = migrationContext.get<DelayedMangaTrackingStore>() ?: return false
        val animeStore = migrationContext.get<DelayedAnimeTrackingStore>() ?: return false

        return try {
            val mangaIds = mangaRepository.getMangaTracksAsFlow().first().map { it.id }.toSet()
            val animeIds = animeRepository.getAnimeTracksAsFlow().first().map { it.id }.toSet()
            val recovered = recoverLegacyQueue(
                items = legacy.all,
                mangaTrackIds = mangaIds,
                animeTrackIds = animeIds,
                addManga = mangaStore::addManga,
                addAnime = animeStore::addAnime,
            )
            recovered.skipped.forEach { skip ->
                logcat(LogPriority.WARN) {
                    "Legacy tracking queue entry ${skip.key} was not migrated and stays in the old " +
                        "file: ${skip.reason}"
                }
            }
            if (recovered.keys.isEmpty()) return false
            legacy.edit {
                recovered.keys.forEach { remove(it) }
            }
            if (recovered.manga) DelayedMangaTrackingUpdateJob.setupTask(context)
            if (recovered.anime) DelayedAnimeTrackingUpdateJob.setupTask(context)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            try {
                logcat(LogPriority.ERROR, e) { "Failed to recover the legacy tracking queue" }
            } catch (_: Throwable) {
                // Logging must not stop the migration chain.
            }
            false
        }
    }
}

internal data class LegacyQueueSkip(val key: String, val reason: String)

internal data class RecoveredLegacyQueue(
    val keys: Set<String>,
    val manga: Boolean,
    val anime: Boolean,
    val skipped: List<LegacyQueueSkip>,
)

internal fun recoverLegacyQueue(
    items: Map<String, *>,
    mangaTrackIds: Set<Long>,
    animeTrackIds: Set<Long>,
    addManga: (Long, Double) -> Unit,
    addAnime: (Long, Double) -> Unit,
): RecoveredLegacyQueue {
    val recoveredKeys = mutableSetOf<String>()
    val skipped = mutableListOf<LegacyQueueSkip>()
    var manga = false
    var anime = false

    items.forEach { (rawKey, rawValue) ->
        val trackId = rawKey.toLongOrNull()
        if (trackId == null) {
            skipped += LegacyQueueSkip(rawKey, "invalid track id")
            return@forEach
        }
        val progress = legacyQueueProgress(rawValue)
        if (progress == null) {
            skipped += LegacyQueueSkip(rawKey, "invalid or non-positive progress")
            return@forEach
        }
        val inManga = trackId in mangaTrackIds
        val inAnime = trackId in animeTrackIds
        when {
            inManga && inAnime -> {
                skipped += LegacyQueueSkip(rawKey, "track id exists in both manga and anime tables")
                return@forEach
            }

            !inManga && !inAnime -> {
                skipped += LegacyQueueSkip(rawKey, "track id not found in manga or anime tracks")
                return@forEach
            }

            inManga -> {
                addManga(trackId, progress)
                manga = true
            }

            else -> {
                addAnime(trackId, progress)
                anime = true
            }
        }
        recoveredKeys += rawKey
    }

    return RecoveredLegacyQueue(recoveredKeys, manga, anime, skipped)
}

internal fun legacyQueueProgress(value: Any?): Double? {
    val progress = when (value) {
        is Number -> value.toDouble()
        is String -> value.substringAfterLast(':').toDoubleOrNull()
        else -> null
    } ?: return null
    return progress.takeIf { it.isFinite() && it > 0.0 }
}

private const val LEGACY_QUEUE_FILE = "tracking_queue"
// FOX <--
