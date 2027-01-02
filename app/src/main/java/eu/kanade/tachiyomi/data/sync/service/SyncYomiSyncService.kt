// FOX -->
package eu.kanade.tachiyomi.data.sync.service

import android.content.Context
import eu.kanade.domain.sync.SyncPreferences
import eu.kanade.tachiyomi.data.backup.BackupDetector
import eu.kanade.tachiyomi.data.backup.models.Backup
import eu.kanade.tachiyomi.data.backup.models.LegacyBackup
import eu.kanade.tachiyomi.data.sync.SyncNotifier
import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.PUT
import eu.kanade.tachiyomi.network.await
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.protobuf.ProtoBuf
import logcat.LogPriority
import okhttp3.Headers
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.system.logcat
import tachiyomi.i18n.MR
import tachiyomi.i18n.empty_backup_error
import tachiyomi.i18n.fox.FXMR
import tachiyomi.i18n.fox.sync_conflict_try_again
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.util.concurrent.TimeUnit

private const val HTTP_NOT_MODIFIED = 304
private const val HTTP_NOT_FOUND = 404
private const val HTTP_PRECONDITION_FAILED = 412

class SyncYomiSyncService(
    context: Context,
    json: Json,
    syncPreferences: SyncPreferences,
    private val notifier: SyncNotifier,
    private val protoBuf: ProtoBuf = Injekt.get(),
) : SyncService(context, json, syncPreferences) {

    private class SyncYomiException(message: String?) : Exception(message)

    override suspend fun doSync(syncData: SyncData): Backup? {
        try {
            val (remoteData, etag) = pullSyncData()

            val finalSyncData = if (remoteData != null) {
                assert(etag.isNotEmpty()) { "ETag should never be empty if remote data is not null" }
                mergeSyncData(syncData, remoteData)
            } else {
                syncData
            }

            // FOX --> ported from Anikku: a failed upload must not count as a finished sync
            if (!pushSyncData(finalSyncData, etag)) return null
            // FOX <--
            return finalSyncData.backup
        } catch (e: CancellationException) {
            // FOX --> a cancelled sync is not an error and must stop the job
            throw e
        } catch (e: Exception) {
            // FOX <--
            logcat(LogPriority.ERROR) { "Error syncing: ${e.message}" }
            notifier.showSyncError(e.message)
            return null
        }
    }

    private suspend fun pullSyncData(): Pair<SyncData?, String> {
        val host = syncPreferences.clientHost().get()
        val apiKey = syncPreferences.clientAPIKey().get()
        val downloadUrl = "$host/api/sync/content"

        val headersBuilder = Headers.Builder().add("X-API-Token", apiKey)
        val lastETag = syncPreferences.lastSyncEtag().get()
        if (lastETag != "") {
            headersBuilder.add("If-None-Match", lastETag)
        }
        val headers = headersBuilder.build()

        val downloadRequest = GET(url = downloadUrl, headers = headers)

        val client = OkHttpClient()
        val response = client.newCall(downloadRequest).await()

        if (response.code == HTTP_NOT_MODIFIED) {
            assert(lastETag.isNotEmpty())
            return Pair(null, lastETag)
        } else if (response.code == HTTP_NOT_FOUND) {
            return Pair(null, "")
        }

        if (response.isSuccessful) {
            val newETag = response.headers["ETag"]
                ?.takeIf { it.isNotEmpty() } ?: throw SyncYomiException("Missing ETag")

            val byteArray = response.body.byteStream().use { it.readBytes() }

            return try {
                val backup = if (BackupDetector.isLegacyBackup(byteArray)) {
                    protoBuf.decodeFromByteArray(LegacyBackup.serializer(), byteArray)
                        .toBackup()
                } else {
                    protoBuf.decodeFromByteArray(Backup.serializer(), byteArray)
                }
                Pair(SyncData(backup = backup), newETag)
            } catch (_: SerializationException) {
                // The body is invalid, return a default value so we can overwrite it
                Pair(null, "")
            }
        } else {
            // FOX --> doSync shows the error once in its catch block
            val responseBody = response.body.string()
            throw SyncYomiException("Failed to download sync data: $responseBody")
            // FOX <--
        }
    }

    // FOX --> ported from Anikku: returns false when the remote data was not written
    private suspend fun pushSyncData(syncData: SyncData, eTag: String): Boolean {
        val backup = syncData.backup ?: return true

        val host = syncPreferences.clientHost().get()
        val apiKey = syncPreferences.clientAPIKey().get()
        val uploadUrl = "$host/api/sync/content"
        val timeout = 30L

        val headersBuilder = Headers.Builder().add("X-API-Token", apiKey)
        if (eTag.isNotEmpty()) {
            headersBuilder.add("If-Match", eTag)
        }
        val headers = headersBuilder.build()

        val client = OkHttpClient.Builder()
            .connectTimeout(timeout, TimeUnit.SECONDS)
            .readTimeout(timeout, TimeUnit.SECONDS)
            .writeTimeout(timeout, TimeUnit.SECONDS)
            .build()

        val byteArray = protoBuf.encodeToByteArray(Backup.serializer(), backup)
        if (byteArray.isEmpty()) {
            throw IllegalStateException(context.stringResource(MR.strings.empty_backup_error))
        }
        val body = byteArray.toRequestBody("application/octet-stream".toMediaType())

        val uploadRequest = PUT(url = uploadUrl, headers = headers, body = body)

        val response = client.newCall(uploadRequest).await()

        return if (response.isSuccessful) {
            val newETag = response.headers["ETag"]
                ?.takeIf { it.isNotEmpty() } ?: throw SyncYomiException("Missing ETag")
            syncPreferences.lastSyncEtag().set(newETag)
            true
        } else if (response.code == HTTP_PRECONDITION_FAILED) {
            notifier.showSyncError(context.stringResource(FXMR.strings.sync_conflict_try_again))
            false
        } else {
            val responseBody = response.body.string()
            notifier.showSyncError("Failed to upload sync data: $responseBody")
            false
        }
        // FOX <--
    }
}
// FOX <--
