package eu.kanade.tachiyomi.util

import android.content.Context
import android.os.Build
import androidx.core.net.toUri
import com.hippo.unifile.UniFile
import eu.kanade.tachiyomi.BuildConfig
import eu.kanade.tachiyomi.extension.anime.AnimeExtensionManager
import eu.kanade.tachiyomi.extension.manga.MangaExtensionManager
import eu.kanade.tachiyomi.util.storage.getUriCompat
import eu.kanade.tachiyomi.util.system.WebViewUtil
import eu.kanade.tachiyomi.util.system.createFileInCacheDir
import eu.kanade.tachiyomi.util.system.toShareIntent
import eu.kanade.tachiyomi.util.system.toast
import tachiyomi.core.common.util.lang.withNonCancellableContext
import tachiyomi.core.common.util.lang.withUIContext
import tachiyomi.domain.storage.service.StoragePreferences
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.File
import java.time.OffsetDateTime
import java.time.ZoneId

class CrashLogUtil(
    private val context: Context,
    // FOX --> the crash screen runs in its own process with only the preferences loaded,
    // so these can be missing there
    private val mangaExtensionManager: MangaExtensionManager? = runCatching {
        Injekt.get<MangaExtensionManager>()
    }.getOrNull(),
    private val animeExtensionManager: AnimeExtensionManager? = runCatching {
        Injekt.get<AnimeExtensionManager>()
    }.getOrNull(),
    private val storagePreferences: StoragePreferences? = runCatching {
        Injekt.get<StoragePreferences>()
    }.getOrNull(),
    // FOX <--
) {

    // FOX --> one report holds what a fix needs: build, device, storage state, last crash and logcat.
    suspend fun dumpLogs(exception: Throwable? = null) = withNonCancellableContext {
        try {
            val file = context.createFileInCacheDir("foxikku_report.txt")

            file.appendText(getDebugInfo() + "\n\n")
            file.appendText(getStorageInfo() + "\n\n")
            getMangaExtensionsInfo()?.let { file.appendText("$it\n\n") }
            getAnimeExtensionsInfo()?.let { file.appendText("$it\n\n") }

            val crash = exception?.stackTraceToString() ?: getLastCrash()
            crash?.let { file.appendText("=== Crash ===\n$it\n\n") }

            Runtime.getRuntime().exec("logcat *:E -d -v year -v zone -f ${file.absolutePath}").waitFor()

            val uri = file.getUriCompat(context)
            context.startActivity(uri.toShareIntent(context, "text/plain"))
        } catch (e: Throwable) {
            withUIContext { context.toast("Failed to get logs") }
        }
    }

    fun getDebugInfo(): String {
        return """
            App ID: ${BuildConfig.APPLICATION_ID}
            App version: ${BuildConfig.VERSION_NAME} (${BuildConfig.COMMIT_SHA}, ${BuildConfig.VERSION_CODE}, ${BuildConfig.BUILD_TIME})
            Android version: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT}; build ${Build.DISPLAY})
            Device brand: ${Build.BRAND}
            Device manufacturer: ${Build.MANUFACTURER}
            Device name: ${Build.DEVICE} (${Build.PRODUCT})
            Device model: ${Build.MODEL}
            WebView: ${WebViewUtil.getVersion(context)}
            Current time: ${OffsetDateTime.now(ZoneId.systemDefault())}
            MPV version: 6764488
            Libplacebo version: v7.349.0
            FFmpeg version: n7.1
        """.trimIndent()
        // TODO: Use this again (from aniyomi-mpv-lib 1.17.n onwards):

        //    MPV version: ${Utils.VERSIONS.mpv}
        //    Libplacebo version: ${Utils.VERSIONS.libPlacebo}
        //    FFmpeg version: ${Utils.VERSIONS.ffmpeg}
    }

    // FOX --> tells if the saved folder opens, which is the first thing to check on a pick failure.
    fun getStorageInfo(): String {
        val lines = mutableListOf("=== Storage ===")
        val saved = storagePreferences?.baseStorageDirectory()?.get()
        lines += "Saved folder: ${saved ?: "unknown"}"
        if (saved == null) {
            // FOX --> crash screen process: the storage preferences are not loaded there
            lines += "Storage info not available in the crash screen"
            return lines.joinToString("\n")
        }

        val dir = try {
            UniFile.fromUri(context, saved.toUri())
        } catch (e: Throwable) {
            lines += "Open folder failed: ${e.javaClass.name}: ${e.message}"
            null
        }

        lines += "Resolved folder: ${dir?.uri ?: "none"}"
        lines += "Folder exists: ${dir?.exists()}"
        lines += "Folder readable: ${dir?.canRead()}"
        lines += "Folder writable: ${dir?.canWrite()}"
        return lines.joinToString("\n")
    }

    private fun getLastCrash(): String? {
        val file = lastCrashFile(context)
        return if (file.exists() && file.length() > 0L) file.readText() else null
    }

    private fun getMangaExtensionsInfo(): String? {
        val manager = mangaExtensionManager ?: return null
        val availableExtensions = manager.availableExtensionsFlow.value.associateBy { it.pkgName }

        val extensionInfoList = manager.installedExtensionsFlow.value
            .sortedBy { it.name }
            .mapNotNull {
                val availableExtension = availableExtensions[it.pkgName]
                val hasUpdate = (availableExtension?.versionCode ?: 0) > it.versionCode

                if (!hasUpdate && !it.isObsolete) return@mapNotNull null

                """
                    - ${it.name}
                      Installed: ${it.versionName} / Available: ${availableExtension?.versionName ?: "?"}
                      Orphaned: ${it.isObsolete}
                """.trimIndent()
            }

        return if (extensionInfoList.isNotEmpty()) {
            (listOf("Problematic extensions:") + extensionInfoList)
                .joinToString("\n")
        } else {
            null
        }
    }

    private fun getAnimeExtensionsInfo(): String? {
        val manager = animeExtensionManager ?: return null
        val availableExtensions = manager.availableExtensionsFlow.value.associateBy { it.pkgName }

        val extensionInfoList = manager.installedExtensionsFlow.value
            .sortedBy { it.name }
            .mapNotNull {
                val availableExtension = availableExtensions[it.pkgName]
                val hasUpdate = (availableExtension?.versionCode ?: 0) > it.versionCode

                if (!hasUpdate && !it.isObsolete) return@mapNotNull null

                """
                    - ${it.name}
                      Installed: ${it.versionName} / Available: ${availableExtension?.versionName ?: "?"}
                      Obsolete: ${it.isObsolete}
                """.trimIndent()
            }

        return if (extensionInfoList.isNotEmpty()) {
            (listOf("Problematic extensions:") + extensionInfoList)
                .joinToString("\n")
        } else {
            null
        }
    }

    companion object {
        private const val LAST_CRASH_FILE = "last_crash.txt"

        // FOX --> the handler saves the crash here, so a report made after the restart still has it.
        fun lastCrashFile(context: Context): File = File(context.cacheDir, LAST_CRASH_FILE)
    }
}
