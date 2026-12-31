package eu.kanade.tachiyomi.extension.manga.api

import android.content.Context
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.extension.ExtensionUpdateNotifier
import eu.kanade.tachiyomi.extension.manga.MangaExtensionManager
import eu.kanade.tachiyomi.extension.manga.model.MangaExtension
import eu.kanade.tachiyomi.extension.manga.model.MangaLoadResult
import eu.kanade.tachiyomi.extension.manga.util.MangaExtensionLoader
import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.network.awaitSuccess
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromByteArray
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import kotlinx.serialization.protobuf.ProtoBuf
import logcat.LogPriority
import mihon.domain.extensionrepo.manga.interactor.GetMangaExtensionRepo
import mihon.domain.extensionrepo.manga.interactor.UpdateMangaExtensionRepo
import mihon.domain.extensionrepo.model.ExtensionRepo
import mihon.domain.extensionrepo.service.NetworkExtensionStoreDto
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.system.logcat
import uy.kohesive.injekt.injectLazy
import java.time.Instant
import java.util.zip.GZIPInputStream
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.days

internal class MangaExtensionApi {

    private val networkService: NetworkHelper by injectLazy()
    private val preferenceStore: PreferenceStore by injectLazy()
    private val getExtensionRepo: GetMangaExtensionRepo by injectLazy()
    private val updateExtensionRepo: UpdateMangaExtensionRepo by injectLazy()
    private val extensionManager: MangaExtensionManager by injectLazy()
    private val sourcePreferences: SourcePreferences by injectLazy()
    private val json: Json by injectLazy()

    // FOX --> v2 store index (index.pb) support
    private val protoBuf: ProtoBuf by injectLazy()
    // FOX <--

    private val lastExtCheck: Preference<Long> by lazy {
        // FOX --> own app-state key, so the anime list check does not reset this stamp
        preferenceStore.getLong(Preference.appStateKey("last_ext_check_manga"), 0)
        // FOX <--
    }

    suspend fun findExtensions(): List<MangaExtension.Available> {
        // FOX --> skip the repos the user turned off, ported from Komikku
        val disabledRepos = sourcePreferences.disabledMangaExtensionRepos().get()
        // FOX <--
        return withIOContext {
            getExtensionRepo.getAll()
                // FOX -->
                .filterNot { it.baseUrl in disabledRepos }
                // FOX <--
                .map { async { getExtensions(it) } }
                .awaitAll()
                .flatten()
        }
    }

    private suspend fun getExtensions(extRepo: ExtensionRepo): List<MangaExtension.Available> {
        val repoBaseUrl = extRepo.baseUrl
        return try {
            // FOX --> fall back to the newer index.pb store format
            getLegacyExtensions(repoBaseUrl) ?: getStoreExtensions(repoBaseUrl)
            // FOX <--
        } catch (e: Throwable) {
            logcat(LogPriority.ERROR, e) { "Failed to get extensions from $repoBaseUrl" }
            emptyList()
        }
    }

    // FOX --> v2 store index (index.pb) support

    /**
     * Extensions from the older store format, or null when the store has no `index.min.json`.
     */
    private suspend fun getLegacyExtensions(repoBaseUrl: String): List<MangaExtension.Available>? {
        return try {
            val body = networkService.client.newCall(GET("$repoBaseUrl/index.min.json"))
                .awaitSuccess()
                .use { it.body.string() }

            json.decodeFromString<List<ExtensionJsonObject>>(body).toExtensions(repoBaseUrl)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }

    private suspend fun getStoreExtensions(repoBaseUrl: String): List<MangaExtension.Available> {
        val store = networkService.client.newCall(GET("$repoBaseUrl/index.pb"))
            .awaitSuccess()
            .use { it.body.bytes().gunzipIfGzipped().toStore() }

        val extensionList = store.extensionList ?: store.extensionListUrl?.let { url ->
            networkService.client.newCall(GET(url))
                .awaitSuccess()
                .use { it.body.bytes().gunzipIfGzipped().toExtensionList() }
        } ?: return emptyList()

        return extensionList.toExtensions(repoBaseUrl)
    }

    private fun ByteArray.toStore(): NetworkExtensionStoreDto = if (isNotEmpty() && this[0] == '{'.code.toByte()) {
        json.decodeFromString<NetworkExtensionStoreDto>(decodeToString())
    } else {
        protoBuf.decodeFromByteArray<NetworkExtensionStoreDto>(this)
    }

    private fun ByteArray.toExtensionList(): NetworkExtensionStoreDto.ExtensionList =
        if (isNotEmpty() && this[0] == '{'.code.toByte()) {
            json.decodeFromString<NetworkExtensionStoreDto.ExtensionList>(decodeToString())
        } else {
            protoBuf.decodeFromByteArray<NetworkExtensionStoreDto.ExtensionList>(this)
        }

    private fun ByteArray.gunzipIfGzipped(): ByteArray =
        if (size > 1 && this[0] == 0x1f.toByte() && this[1] == 0x8b.toByte()) {
            GZIPInputStream(inputStream()).use { it.readBytes() }
        } else {
            this
        }

    private fun NetworkExtensionStoreDto.ExtensionList.toExtensions(
        repoBaseUrl: String,
    ): List<MangaExtension.Available> {
        return extensions
            .filter {
                val libVersion = it.extensionLib.toDouble()
                libVersion >= MangaExtensionLoader.LIB_VERSION_MIN && libVersion <= MangaExtensionLoader.LIB_VERSION_MAX
            }
            .map {
                val lang = it.sources.map { source -> source.language }.toSet()
                MangaExtension.Available(
                    name = it.name,
                    pkgName = it.packageName,
                    versionName = it.versionName,
                    versionCode = it.versionCode,
                    libVersion = it.extensionLib.toDouble(),
                    lang = if (lang.size == 1) lang.first() else "all",
                    isNsfw = it.contentWarning >= NetworkExtensionStoreDto.ContentWarning.MIXED,
                    sources = it.sources.map { source ->
                        MangaExtension.Available.MangaSource(
                            id = source.id,
                            lang = source.language,
                            name = source.name,
                            baseUrl = source.homeUrl,
                        )
                    },
                    apkUrl = it.resources.apkUrl,
                    iconUrl = it.resources.iconUrl,
                    repoUrl = repoBaseUrl,
                )
            }
    }
    // FOX <--

    suspend fun checkForUpdates(
        context: Context,
        fromAvailableExtensionList: Boolean = false,
    ): List<MangaExtension.Installed>? {
        // Limit checks to once a day at most
        if (fromAvailableExtensionList &&
            Instant.now().toEpochMilli() < lastExtCheck.get() + 1.days.inWholeMilliseconds
        ) {
            return null
        }

        // Update extension repo details
        updateExtensionRepo.awaitAll()

        val extensions = if (fromAvailableExtensionList) {
            extensionManager.availableExtensionsFlow.value
        } else {
            findExtensions().also { lastExtCheck.set(Instant.now().toEpochMilli()) }
        }

        val installedExtensions = MangaExtensionLoader.loadMangaExtensions(context)
            .filterIsInstance<MangaLoadResult.Success>()
            .map { it.extension }

        val extensionsWithUpdate = mutableListOf<MangaExtension.Installed>()
        for (installedExt in installedExtensions) {
            val pkgName = installedExt.pkgName
            val availableExt = extensions.find { it.pkgName == pkgName } ?: continue
            val hasUpdatedVer = availableExt.versionCode > installedExt.versionCode
            val hasUpdatedLib = availableExt.libVersion > installedExt.libVersion
            val hasUpdate = hasUpdatedVer || hasUpdatedLib
            if (hasUpdate) {
                extensionsWithUpdate.add(installedExt)
            }
        }

        if (extensionsWithUpdate.isNotEmpty()) {
            ExtensionUpdateNotifier(context).promptUpdates(extensionsWithUpdate.map { it.name })
        }

        return extensionsWithUpdate
    }

    private fun List<ExtensionJsonObject>.toExtensions(repoUrl: String): List<MangaExtension.Available> {
        return this
            .filter {
                val libVersion = it.extractLibVersion()
                libVersion >= MangaExtensionLoader.LIB_VERSION_MIN && libVersion <= MangaExtensionLoader.LIB_VERSION_MAX
            }
            .map {
                MangaExtension.Available(
                    name = it.name.substringAfter("Tachiyomi: "),
                    pkgName = it.pkg,
                    versionName = it.version,
                    versionCode = it.code,
                    libVersion = it.extractLibVersion(),
                    lang = it.lang,
                    isNsfw = it.nsfw == 1,
                    sources = it.sources?.map(extensionSourceMapper).orEmpty(),
                    // FOX --> holds the full apk link, as the store format uses absolute links
                    apkUrl = "$repoUrl/apk/${it.apk}",
                    // FOX <--
                    iconUrl = "$repoUrl/icon/${it.pkg}.png",
                    repoUrl = repoUrl,
                )
            }
    }

    fun getApkUrl(extension: MangaExtension.Available): String {
        // FOX --> holds the full apk link
        return extension.apkUrl
        // FOX <--
    }

    private fun ExtensionJsonObject.extractLibVersion(): Double {
        return version.substringBeforeLast('.').toDouble()
    }
}

@Serializable
private data class ExtensionJsonObject(
    val name: String,
    val pkg: String,
    val apk: String,
    val lang: String,
    val code: Long,
    val version: String,
    val nsfw: Int,
    val sources: List<ExtensionSourceJsonObject>?,
)

@Serializable
private data class ExtensionSourceJsonObject(
    val id: Long,
    val lang: String,
    val name: String,
    val baseUrl: String,
)

private val extensionSourceMapper: (ExtensionSourceJsonObject) -> MangaExtension.Available.MangaSource = {
    MangaExtension.Available.MangaSource(
        id = it.id,
        lang = it.lang,
        name = it.name,
        baseUrl = it.baseUrl,
    )
}
