// FOX -->
package eu.kanade.tachiyomi.data.sync.service

import android.content.Context
import dev.icerock.moko.resources.StringResource
import eu.kanade.domain.sync.SyncPreferences
import eu.kanade.tachiyomi.data.backup.BackupDetector
import eu.kanade.tachiyomi.data.backup.models.Backup
import eu.kanade.tachiyomi.data.backup.models.LegacyBackup
import eu.kanade.tachiyomi.data.sync.SyncNotifier
import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.PUT
import eu.kanade.tachiyomi.network.await
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.protobuf.ProtoBuf
import logcat.LogPriority
import okhttp3.ConnectionPool
import okhttp3.Credentials
import okhttp3.Headers
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.system.logcat
import tachiyomi.i18n.MR
import tachiyomi.i18n.empty_backup_error
import tachiyomi.i18n.fox.FXMR
import tachiyomi.i18n.fox.sync_conflict_detected
import tachiyomi.i18n.fox.webdav_invalid_settings
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.util.concurrent.TimeUnit

private const val HTTP_NOT_MODIFIED = 304
private const val HTTP_NOT_FOUND = 404
private const val HTTP_PRECONDITION_FAILED = 412

// FOX --> a missing or malformed WebDAV setting names the WebDAV settings, not the backup file
internal fun webDavSettingsError(url: String, username: String, password: String): StringResource? =
    when {
        url.isEmpty() || !url.startsWith("http") -> FXMR.strings.webdav_invalid_settings
        username.isBlank() || password.isBlank() -> FXMR.strings.webdav_invalid_settings
        else -> null
    }

class WebDavSyncService(
    context: Context,
    json: Json,
    syncPreferences: SyncPreferences,
    private val notifier: SyncNotifier,
    private val protoBuf: ProtoBuf = Injekt.get(),
) : SyncService(context, json, syncPreferences) {

    private class WebDavException(message: String?) : Exception(message)

    private val url: String = syncPreferences.webDavUrl().get().trim()
    private val folder: String = syncPreferences.webDavFolder().get().trim('/')
    private val username: String = syncPreferences.webDavUsername().get().trim()
    private val password: String = syncPreferences.webDavPassword().get().trim()
    private val credentials: String = Credentials.basic(username, password)

    private fun buildWebDavFileUrl(fileName: String = "backup.proto"): String {
        val cleanBase = url.trimEnd('/')
        return if (folder.isNotEmpty()) "$cleanBase/$folder/$fileName" else "$cleanBase/$fileName"
    }

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .connectionPool(ConnectionPool(5, 5, TimeUnit.MINUTES))
            .build()
    }

    private fun validateSettings(): Boolean {
        // FOX --> show the real WebDAV settings error
        val error = webDavSettingsError(url, username, password) ?: return true
        notifier.showSyncError(context.stringResource(error))
        return false
        // FOX <--
    }

    private suspend fun ensureFolderExists() {
        if (folder.isEmpty()) return
        if (!validateSettings()) return
        val baseUrl = url.trimEnd('/')
        val folderParts = folder.split('/').filter { it.isNotEmpty() }
        if (folderParts.isEmpty()) return

        var currentPath = baseUrl
        for (part in folderParts) {
            currentPath = "$currentPath/$part"
            if (!createSingleFolder(currentPath)) {
                throw WebDavException("Failed to create folder: $currentPath")
            }
        }
    }

    private suspend fun createSingleFolder(folderUrl: String): Boolean {
        val request = Request.Builder()
            .url(folderUrl)
            .method("MKCOL", null)
            .header("Authorization", credentials)
            .header("Content-Length", "0")
            .build()

        val response = client.newCall(request).await()
        val success = response.isSuccessful || response.code == 405 || response.code == 409
        response.close()
        return success
    }

    override suspend fun doSync(syncData: SyncData): Backup? {
        // Returning the local data without uploading it would count as a successful sync and hide the error
        if (!validateSettings()) return null

        try {
            // FOX --> folder errors are sync errors, not a crash
            ensureFolderExists()
            // FOX <--
            val (remoteData, etag) = pullSyncData()

            val finalSyncData = if (remoteData != null) {
                assert(etag.isNotEmpty()) { "ETag should never be empty if remote data is not null" }
                logcat(LogPriority.DEBUG) { "Try update remote data with ETag($etag)" }
                mergeSyncData(syncData, remoteData)
            } else {
                logcat(LogPriority.DEBUG) { "Try overwrite remote data with ETag($etag)" }
                syncData
            }

            // FOX --> a failed upload (conflict or error) must not count as a finished sync
            if (!pushSyncData(finalSyncData, etag)) return null
            // FOX <--
            return finalSyncData.backup
        } catch (e: CancellationException) {
            // FOX --> a cancelled sync is not an error and must stop the job
            throw e
        } catch (e: Exception) {
            // FOX <--
            logcat(LogPriority.ERROR, e) { "WebDAV sync error" }
            notifier.showSyncError(e.message)
            return null
        }
    }

    private suspend fun pullSyncData(): Pair<SyncData?, String> {
        if (!validateSettings()) return Pair(null, "")

        val lastETag = syncPreferences.lastSyncEtag().get()
        val headersBuilder = Headers.Builder().add("Authorization", credentials)
        if (lastETag.isNotEmpty()) headersBuilder.add("If-None-Match", lastETag)

        val requestUrl = buildWebDavFileUrl()
        val request = GET(requestUrl, headers = headersBuilder.build())
        val response = client.newCall(request).await()

        return when (response.code) {
            HTTP_NOT_MODIFIED -> {
                response.close()
                Pair(null, lastETag)
            }

            HTTP_NOT_FOUND -> {
                response.close()
                Pair(null, "")
            }

            else -> {
                if (response.isSuccessful) {
                    val newETag = response.headers["ETag"] ?: ""
                    val bytes = response.body.byteStream().use { it.readBytes() }
                    try {
                        val backup = if (BackupDetector.isLegacyBackup(bytes)) {
                            protoBuf.decodeFromByteArray(LegacyBackup.serializer(), bytes)
                                .toBackup()
                        } else {
                            protoBuf.decodeFromByteArray(Backup.serializer(), bytes)
                        }
                        Pair(SyncData(backup = backup), newETag)
                    } catch (e: Exception) {
                        logcat(LogPriority.ERROR, e) { "Invalid backup format" }
                        Pair(null, "")
                    }
                } else {
                    val body = response.body.string()
                    throw WebDavException("Failed to download: $body")
                }
            }
        }
    }

    // FOX --> returns false when the remote data was not written
    private suspend fun pushSyncData(syncData: SyncData, eTag: String): Boolean {
        val backup = syncData.backup ?: return true

        if (!validateSettings()) return false

        val byteArray = protoBuf.encodeToByteArray(Backup.serializer(), backup)
        if (byteArray.isEmpty()) {
            throw IllegalStateException(context.stringResource(MR.strings.empty_backup_error))
        }

        val body = byteArray.toRequestBody("application/octet-stream".toMediaType())
        val headersBuilder = Headers.Builder().add("Authorization", credentials)
        if (eTag.isNotEmpty()) headersBuilder.add("If-Match", eTag)

        val requestUrl = buildWebDavFileUrl()
        val request = PUT(requestUrl, headers = headersBuilder.build(), body = body)
        val response = client.newCall(request).await()

        return when {
            response.isSuccessful -> {
                val newETag = response.headers["ETag"] ?: ""
                if (newETag.isNotEmpty()) syncPreferences.lastSyncEtag().set(newETag)
                response.close()
                logcat(LogPriority.DEBUG) { "WebDAV sync completed" }
                true
            }

            response.code == HTTP_PRECONDITION_FAILED -> {
                response.close()
                notifier.showSyncError(context.stringResource(FXMR.strings.sync_conflict_detected))
                false
            }

            else -> {
                val bodyStr = response.body.string()
                throw WebDavException("Upload failed: $bodyStr")
            }
        }
    }
    // FOX <--
}
// FOX <--
