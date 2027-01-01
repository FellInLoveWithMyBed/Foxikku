package animiru.feature.mpvfiles

import android.content.Context
import android.content.res.AssetManager
import com.hippo.unifile.UniFile
import eu.kanade.tachiyomi.ui.player.settings.AdvancedPlayerPreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import logcat.LogPriority
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.custombuttons.interactor.GetCustomButtons
import tachiyomi.domain.custombuttons.model.CustomButton
import tachiyomi.domain.storage.service.StorageManager
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * Copies the mpv files (scripts, script options, shaders, fonts, the Lua bridge and the custom
 * buttons) to the app files directory. Ported from Anikku v0.2.1 (quickdesh/animiru#143 and the
 * fixes that followed): the copy runs on app resume, waits while a player is alive and replay the
 * request that came during a copy.
 */
class MpvConfig(
    private val context: Context,
    private val storageManager: StorageManager,
    private val advancedPlayerPreferences: AdvancedPlayerPreferences,
    private val getCustomButtons: GetCustomButtons,
) {
    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO +
            CoroutineExceptionHandler { _, throwable ->
                logcat(LogPriority.ERROR, throwable) { "Uncaught failure while copying mpv files" }
            },
    )

    /** Number of live PlayerActivity instances. */
    private val playerSessions = AtomicInteger(0)
    private val copyPending = AtomicBoolean(false)

    // FOX --> written on the main thread, read on the mpv thread by awaitCopy()
    @Volatile
    private var copyJob: Job? = null
    // FOX <--

    fun copyFiles() {
        // Copying wipes the scripts/script-opts/shaders/fonts directories first, which must never
        // happen underneath a running mpv instance. MainActivity stays resumed behind the player in
        // picture-in-picture and split-screen, so defer while any player lives.
        //
        // A request that arrives mid-copy is deferred too: the copy may already have passed the
        // directory it concerns, so it is recorded and replayed by the loop below instead of being
        // dropped.
        if (playerSessions.get() > 0 || copyJob?.isActive == true) {
            copyPending.set(true)
            return
        }

        copyJob = scope.launchIO {
            do {
                // Cleared at the start of the pass, so a request racing with it is recorded again
                // and picked up by the loop condition rather than overwritten.
                copyPending.set(false)
                try {
                    val mpvDir = getMpvDir()
                    copyUserFiles(mpvDir)
                    copyFontsDirectory(mpvDir)
                    copyAssets(mpvDir)
                    writeFontsConf(context, mpvDir)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    logcat(LogPriority.ERROR, e) { "Failed to copy mpv files" }
                }
                // Bail out if a player started during the pass; onPlayerDestroyed() flushes the
                // still-pending request once it is safe again.
            } while (copyPending.get() && playerSessions.get() == 0)
        }
    }

    /**
     * Suspends until any in-flight copy has finished, so mpv never initializes against a
     * directory tree that is still being deleted and rewritten.
     */
    suspend fun awaitCopy() {
        copyJob?.join()
    }

    fun onPlayerCreated() {
        playerSessions.incrementAndGet()
    }

    fun onPlayerDestroyed() {
        val remaining = playerSessions.updateAndGet { (it - 1).coerceAtLeast(0) }
        if (remaining == 0 && copyPending.get()) {
            copyFiles()
        }
    }

    private fun getMpvDir(): UniFile {
        return UniFile.fromFile(context.filesDir)!!.createDirectory(MPV_DIR)!!
    }

    private suspend fun copyUserFiles(mpvDir: UniFile) {
        // First, delete all present scripts
        val scriptsDir = deleteAndGet(mpvDir, MPV_SCRIPTS_DIR)
        val scriptOptsDir = deleteAndGet(mpvDir, MPV_SCRIPTS_OPTS_DIR)
        val shadersDir = deleteAndGet(mpvDir, MPV_SHADERS_DIR)

        // Then, copy the user files from the Aniyomi directory
        if (advancedPlayerPreferences.mpvUserFiles().get()) {
            copyDirectoryContents(storageManager.getScriptsDirectory(), scriptsDir)
            copyDirectoryContents(storageManager.getScriptOptsDirectory(), scriptOptsDir)
            copyDirectoryContents(storageManager.getShadersDirectory(), shadersDir)
        }

        val buttons = getCustomButtons.getAll()
        setupCustomButtons(buttons)

        // Copy over the bridge file
        val luaFile = scriptsDir.createFile("aniyomi.lua") ?: return
        context.assets.open("aniyomi.lua").use { inputStream ->
            luaFile.openOutputStream().use { outputStream ->
                inputStream.copyTo(outputStream)
            }
        }
    }

    fun setupCustomButtons(buttons: List<CustomButton>) {
        val scriptsDir = getMpvDir().createDirectory(MPV_SCRIPTS_DIR)!!
        val primaryButtonId = buttons.firstOrNull { it.isFavorite }?.id ?: 0L

        val customButtonsContent = buildString {
            appendLine(
                """
                    local lua_modules = mp.find_config_file('scripts')
                    if lua_modules then
                        package.path = package.path .. ';' .. lua_modules .. '/?.lua;' .. lua_modules .. '/?/init.lua;' .. '${scriptsDir.filePath}' .. '/?.lua'
                    end
                    local aniyomi = require 'aniyomi'
                """.trimIndent(),
            )

            buttons.forEach { button ->
                appendLine(
                    """
                        ${button.getButtonOnStartup(primaryButtonId)}
                        function button${button.id}()
                            ${button.getButtonContent(primaryButtonId)}
                        end
                        mp.register_script_message('call_button_${button.id}', button${button.id})
                        function button${button.id}long()
                            ${button.getButtonLongPressContent(primaryButtonId)}
                        end
                        mp.register_script_message('call_button_${button.id}_long', button${button.id}long)
                    """.trimIndent(),
                )
            }
        }

        val file = scriptsDir.createFile("custombuttons.lua")
        file?.openOutputStream()?.bufferedWriter()?.use {
            it.write(customButtonsContent)
        }
    }

    private suspend fun copyFontsDirectory(mpvDir: UniFile) {
        // TODO: I think this is a bad hack.
        //  We need to find a way to let MPV directly access our fonts directory.
        val fontsDirectory = deleteAndGet(mpvDir, MPV_FONTS_DIR)
        copyDirectoryContents(storageManager.getFontsDirectory(), fontsDirectory)
    }

    private fun copyAssets(mpvDir: UniFile) {
        val assetManager = context.assets
        val files = arrayOf("cacert.pem")
        for (filename in files) {
            var ins: InputStream? = null
            var out: OutputStream? = null
            try {
                ins = assetManager.open(filename, AssetManager.ACCESS_STREAMING)
                val outFile = mpvDir.createFile(filename)!!
                // Note that .available() officially returns an *estimated* number of bytes available
                // this is only true for generic streams, asset streams return the full file size
                if (outFile.length() == ins.available().toLong()) {
                    logcat(LogPriority.VERBOSE) { "Skipping copy of asset file (exists same size): $filename" }
                    continue
                }
                out = outFile.openOutputStream()
                ins.copyTo(out)
                logcat(LogPriority.WARN) { "Copied asset file: $filename" }
            } catch (e: IOException) {
                logcat(LogPriority.ERROR, e) { "Failed to copy asset file: $filename" }
            } finally {
                ins?.close()
                out?.close()
            }
        }
    }

    /**
     * Writes files/mpv/fonts.conf again and reports what font directories it found. Also called
     * right before mpv starts (see PlayerActivity.setupPlayerMPV), so a missing or old font setup
     * is repaired even when the copy on app resume was skipped, deferred or timed out.
     */
    fun ensureFontsConf(): FontSetup = writeFontsConf(context, getMpvDir())

    private fun writeFontsConf(context: Context, mpvDir: UniFile): FontSetup {
        // User provided fonts, then the Android system font directories
        val appFontsDir = mpvDir.createDirectory(MPV_FONTS_DIR)?.filePath
            ?: File(context.filesDir, "$MPV_DIR/$MPV_FONTS_DIR").also { it.mkdirs() }.path
        val fontDirs = listOf("/system/fonts", "/product/fonts", appFontsDir).mapNotNull { path ->
            val dir = File(path)
            val count = try {
                if (dir.isDirectory && dir.canRead()) {
                    dir.listFiles()
                        ?.count { it.isFile && FONT_EXTENSIONS.any { ext -> it.name.endsWith(ext, ignoreCase = true) } }
                        ?: 0
                } else {
                    null
                }
            } catch (_: SecurityException) {
                null
            }
            count?.let { path to it }
        }
        // Keep the fontconfig cache in its own folder so it never mixes with other mpv caches
        val cacheDir = File(context.cacheDir, "fontconfig")
        val cachePath = cacheDir.path.takeIf { cacheDir.isDirectory || cacheDir.mkdirs() }

        val preferSans = listOf("Roboto", "Roboto Flex", "Noto Sans", "Google Sans", "Droid Sans", "DejaVu Sans")
        val parts = buildList {
            add("<fontconfig>")
            fontDirs.forEach { (path, _) -> add("  <dir>$path</dir>") }
            if (cachePath != null) add("  <cachedir>$cachePath</cachedir>")
            // There is no Java API to query the system default fonts, so name the families Android
            // uses by default and let fontconfig pick the first one that exists on this device.
            add("  <alias><family>serif</family><prefer>")
            add("    <family>Noto Serif</family>")
            preferSans.forEach { add("    <family>$it</family>") }
            add("  </prefer></alias>")
            add("  <alias><family>sans-serif</family><prefer>")
            preferSans.forEach { add("    <family>$it</family>") }
            add("  </prefer></alias>")
            add("  <alias><family>Sans Serif</family><prefer>")
            preferSans.forEach { add("    <family>$it</family>") }
            add("  </prefer></alias>")
            add("  <alias><family>monospace</family><prefer>")
            MONOSPACE_FAMILIES.forEach { add("    <family>$it</family>") }
            add("  </prefer></alias>")
            // A track that asks for a family the phone does not have (Arial, Times New Roman, a
            // fansub font) falls back to these, so libass still finds a font with glyphs.
            add("  <match target=\"pattern\">")
            add("    <edit name=\"family\" mode=\"append_last\" binding=\"weak\">")
            preferSans.forEach { add("      <string>$it</string>") }
            add("    </edit>")
            add("  </match>")
            add("</fontconfig>")
        }

        val confFile = File(context.filesDir, "$MPV_DIR/fonts.conf")
        val written = try {
            confFile.parentFile?.mkdirs()
            confFile.writeText(parts.joinToString("\n", postfix = "\n"))
            true
        } catch (e: IOException) {
            logcat(LogPriority.ERROR, e) { "Failed to write fonts.conf" }
            false
        }

        val setup = FontSetup(confFile.path, written, fontDirs)
        val dirsSummary = fontDirs.joinToString(", ") { (path, count) -> "$path ($count fonts)" }
        if (setup.fontCount == 0) {
            logcat(LogPriority.WARN) {
                "Subtitle fonts: fontconfig found no font files; fonts.conf=${setup.confPath} " +
                    "(written=$written); dirs checked: $dirsSummary"
            }
        } else {
            logcat(LogPriority.INFO) {
                "Subtitle fonts: fonts.conf=${setup.confPath} (written=$written); $dirsSummary"
            }
        }
        return setup
    }

    data class FontSetup(
        val confPath: String,
        val written: Boolean,
        val fontDirs: List<Pair<String, Int>>,
    ) {
        val fontCount: Int get() = fontDirs.sumOf { it.second }
    }

    private fun deleteAndGet(parent: UniFile, name: String): UniFile {
        parent.createDirectory(name)?.delete()
        return parent.createDirectory(name)!!
    }

    private suspend fun copyDirectoryContents(sourceDir: UniFile?, destDir: UniFile) {
        sourceDir?.listFiles()?.forEach { file ->
            if (!currentCoroutineContext().isActive) {
                throw CancellationException()
            }

            val outFile = destDir.createFile(file.name) ?: return@forEach
            file.openInputStream().use { input ->
                outFile.openOutputStream().use { output ->
                    input.copyTo(output)
                }
            }
        }
    }

    companion object {
        const val MPV_DIR = "mpv"
        const val MPV_FONTS_DIR = "fonts"
        const val MPV_SCRIPTS_DIR = "scripts"
        const val MPV_SCRIPTS_OPTS_DIR = "script-opts"
        const val MPV_SHADERS_DIR = "shaders"

        private val FONT_EXTENSIONS = listOf(".ttf", ".otf", ".ttc", ".otc")
        private val MONOSPACE_FAMILIES = listOf("Roboto Mono", "Droid Sans Mono", "Noto Sans Mono", "DejaVu Sans Mono")
    }
}
