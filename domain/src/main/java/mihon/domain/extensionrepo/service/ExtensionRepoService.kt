package mihon.domain.extensionrepo.service

import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.network.awaitSuccess
import eu.kanade.tachiyomi.network.parseAs
import kotlinx.serialization.decodeFromByteArray
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import kotlinx.serialization.protobuf.ProtoBuf
import logcat.LogPriority
import mihon.domain.extensionrepo.model.ExtensionRepo
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.system.logcat
import java.util.zip.GZIPInputStream
import kotlin.coroutines.cancellation.CancellationException

class ExtensionRepoService(
    networkHelper: NetworkHelper,
    private val json: Json,
    // FOX --> v2 store index (index.pb) support, see NetworkExtensionStoreDto
    private val protoBuf: ProtoBuf,
    // FOX <--
) {
    val client = networkHelper.client

    /**
     * Reads the details of the store at [repo], which may be a base URL or a link to an index file.
     *
     * Tries the newer `index.pb` store format first, then the older `repo.json` one.
     */
    suspend fun fetchRepoDetails(
        repo: String,
    ): ExtensionRepo? {
        val baseUrl = repo.trim()
            .removeSuffix("/")
            .removeSuffix("/index.pb")
            .removeSuffix("/index.min.json")
            .removeSuffix("/index.json")
            .removeSuffix("/repo.json")
            .removeSuffix("/")

        return fetchStoreDetails(baseUrl) ?: fetchLegacyRepoDetails(baseUrl)
    }

    // FOX --> v2 store index (index.pb) support
    private suspend fun fetchStoreDetails(baseUrl: String): ExtensionRepo? {
        return withIOContext {
            try {
                val store = client.newCall(GET("$baseUrl/index.pb"))
                    .awaitSuccess()
                    .use { it.body.bytes().gunzipIfGzipped().toStore() }

                if (!ExtensionRepoValidation.isValidStoreDetails(store.name, store.signingKey)) {
                    logcat(LogPriority.WARN) { "Malformed index.pb store at '$baseUrl'" }
                    return@withIOContext null
                }

                ExtensionRepo(
                    baseUrl = baseUrl,
                    name = store.name,
                    shortName = store.badgeLabel.ifBlank { null },
                    website = store.contact?.website?.ifBlank { null } ?: baseUrl,
                    signingKeyFingerprint = store.signingKey,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logcat(LogPriority.WARN, e) { "No index.pb store at '$baseUrl'" }
                null
            }
        }
    }

    private fun ByteArray.toStore(): NetworkExtensionStoreDto = if (isNotEmpty() && this[0] == '{'.code.toByte()) {
        json.decodeFromString<NetworkExtensionStoreDto>(decodeToString())
    } else {
        protoBuf.decodeFromByteArray<NetworkExtensionStoreDto>(this)
    }

    private fun ByteArray.gunzipIfGzipped(): ByteArray =
        if (size > 1 && this[0] == 0x1f.toByte() && this[1] == 0x8b.toByte()) {
            GZIPInputStream(inputStream()).use { it.readBytes() }
        } else {
            this
        }
    // FOX <--

    private suspend fun fetchLegacyRepoDetails(
        baseUrl: String,
    ): ExtensionRepo? {
        return withIOContext {
            try {
                with(json) {
                    client.newCall(GET("$baseUrl/repo.json"))
                        .awaitSuccess()
                        .parseAs<ExtensionRepoMetaDto>()
                        .toExtensionRepo(baseUrl = baseUrl)
                }.takeIf {
                    ExtensionRepoValidation.isValidStoreDetails(it.name, it.signingKeyFingerprint)
                } ?: run {
                    logcat(LogPriority.WARN) { "Malformed repo.json store at '$baseUrl'" }
                    null
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e) { "Failed to fetch repo details" }
                null
            }
        }
    }
}
