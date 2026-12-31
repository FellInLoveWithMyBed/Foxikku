/*
 * Copyright 2024 Abdallah Mehiz
 * https://github.com/abdallahmehiz/mpvKt
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package eu.kanade.tachiyomi.ui.player

import android.content.Context
import android.os.Build
import android.os.Environment
import android.util.AttributeSet
import android.view.KeyCharacterMap
import android.view.KeyEvent
import android.view.SurfaceHolder
import eu.kanade.tachiyomi.network.NetworkPreferences
import eu.kanade.tachiyomi.ui.player.controls.components.panels.toColorHexString
import eu.kanade.tachiyomi.ui.player.settings.AdvancedPlayerPreferences
import eu.kanade.tachiyomi.ui.player.settings.AudioPreferences
import eu.kanade.tachiyomi.ui.player.settings.DecoderPreferences
import eu.kanade.tachiyomi.ui.player.settings.PlayerPreferences
import eu.kanade.tachiyomi.ui.player.settings.SubtitlePreferences
import `is`.xyz.mpv.BaseMPVView
import `is`.xyz.mpv.KeyMapping
import `is`.xyz.mpv.MPV
import logcat.LogPriority
import logcat.logcat
import uy.kohesive.injekt.injectLazy
import kotlin.reflect.KProperty

// FOX --> build the vf chain once so one filter does not replace the other
internal fun videoFilterChain(debanding: Debanding, useYuv420p: Boolean): String? {
    val filters = buildList {
        if (debanding == Debanding.CPU) add("gradfun=radius=12")
        if (useYuv420p) add("format=yuv420p")
    }
    return filters.takeIf { it.isNotEmpty() }?.joinToString(",")
}
// FOX <--

class AniyomiMPVView(context: Context, attributes: AttributeSet?) : BaseMPVView(context, attributes) {
    private val playerPreferences: PlayerPreferences by injectLazy()
    private val decoderPreferences: DecoderPreferences by injectLazy()
    private val subtitlePreferences: SubtitlePreferences by injectLazy()
    private val audioPreferences: AudioPreferences by injectLazy()
    private val advancedPreferences: AdvancedPlayerPreferences by injectLazy()
    private val networkPreferences: NetworkPreferences by injectLazy()

    var isExiting = false

    // FOX --> true only between surfaceCreated (surface attached to mpv) and surfaceDestroyed
    @Volatile
    var isSurfaceReady: Boolean = false
        private set
    var onSurfaceReady: (() -> Unit)? = null
    // FOX <--

    // FOX --> never call mpv after it is closed; it logs "libmpv is not initialized"
    private val readyMpv: MPV? get() = mpv?.ifInitialized()

    private fun getPropertyInt(property: String): Int? = readyMpv?.getPropertyInt(property)

    private fun getPropertyBoolean(property: String): Boolean? = readyMpv?.getPropertyBoolean(property)

    private fun getPropertyDouble(property: String): Double? = readyMpv?.getPropertyDouble(property)

    private fun getPropertyString(property: String): String? = readyMpv?.getPropertyString(property)
    // FOX <--

    val duration: Int?
        get() = getPropertyInt("duration")

    var timePos: Int?
        get() = getPropertyInt("time-pos")
        set(position) {
            readyMpv?.setPropertyInt("time-pos", position!!)
        }

    var paused: Boolean?
        get() = getPropertyBoolean("pause")
        set(paused) {
            readyMpv?.setPropertyBoolean("pause", paused!!)
        }

    val hwdecActive: String
        get() = getPropertyString("hwdec-current") ?: "no"

    val videoH: Int?
        get() = getPropertyInt("video-params/h")

    /**
     * Returns the video aspect ratio. Rotation is taken into account.
     */
    fun getVideoOutAspect(): Double? {
        return getPropertyDouble("video-params/aspect")?.let {
            if (it < 0.001) return 0.0
            if ((getPropertyInt("video-params/rotate") ?: 0) % 180 == 90) 1.0 / it else it
        }
    }

    inner class TrackDelegate(private val name: String) {
        operator fun getValue(thisRef: Any?, property: KProperty<*>): Int {
            val v = getPropertyString(name)
            // we can get null here for "no" or other invalid value
            return v?.toIntOrNull() ?: -1
        }
        operator fun setValue(thisRef: Any?, property: KProperty<*>, value: Int) {
            readyMpv?.let {
                if (value == -1) {
                    it.setPropertyString(name, "no")
                } else {
                    it.setPropertyInt(name, value)
                }
            }
        }
    }

    var sid: Int by TrackDelegate("sid")
    var secondarySid: Int by TrackDelegate("secondary-sid")
    var aid: Int by TrackDelegate("aid")

    /**
     * Binds the mpv instance and applies the player options. Mirrors Anikku v0.2.1.
     */
    fun init(mpvInst: MPV) {
        this.mpv = mpvInst
        setVo(if (decoderPreferences.gpuNext().get()) "gpu-next" else "gpu")
        // FOX --> a surface that already exists must be attached before any file loads
        if (!isSurfaceReady && holder.surface?.isValid == true) {
            surfaceCreated(holder)
        }
        // FOX <--
        mpv?.setPropertyBoolean("pause", true)
        mpv?.setOptionString("profile", "fast")
        mpv?.setOptionString("hwdec", if (decoderPreferences.tryHWDecoding().get()) "auto" else "no")
        when (decoderPreferences.videoDebanding().get()) {
            Debanding.GPU -> mpv?.setOptionString("deband", "yes")
            Debanding.None, Debanding.CPU -> {}
        }

        // FOX --> keep CPU debanding and yuv420p in the same filter chain
        videoFilterChain(
            debanding = decoderPreferences.videoDebanding().get(),
            useYuv420p = decoderPreferences.useYUV420P().get(),
        )?.let { mpv?.setOptionString("vf", it) }
        // FOX <--
        // FOX --> keep libass info lines (font provider, font picked for each track) in logcat also
        // without verbose logging, so the subtitle font path is visible on a real phone
        val msgLevel = if (networkPreferences.verboseLogging().get()) "all=v" else "all=warn,sub/ass=info"
        mpv?.setOptionString("msg-level", msgLevel)
        // FOX <--

        mpv?.setPropertyBoolean("keep-open", true)
        mpv?.setPropertyBoolean("input-default-bindings", true)

        mpv?.setOptionString("ytdl", "no")
        mpv?.setOptionString("tls-verify", "yes")
        mpv?.setOptionString("tls-ca-file", "${context.filesDir.path}/${PlayerActivity.MPV_DIR}/cacert.pem")

        // Limit demuxer cache since the defaults are too high for mobile devices
        val cacheMegs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) 64 else 32
        mpv?.setOptionString("demuxer-max-bytes", "${cacheMegs * 1024 * 1024}")
        mpv?.setOptionString("demuxer-max-back-bytes", "${cacheMegs * 1024 * 1024}")
        //
        val screenshotDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
        screenshotDir.mkdirs()
        mpv?.setOptionString("screenshot-directory", screenshotDir.path)

        VideoFilters.entries.forEach {
            mpv?.setOptionString(it.mpvProperty, it.preference(decoderPreferences).get().toString())
        }

        mpv?.setOptionString("speed", playerPreferences.playerSpeed().get().toString())
        // workaround for <https://github.com/mpv-player/mpv/issues/14651>
        mpv?.setOptionString("vd-lavc-film-grain", "cpu")

        setupSubtitlesOptions()
        setupAudioOptions()

        // FOX --> apply the saved resize mode when playback starts; before it was only applied on rotation
        val aspect = playerPreferences.aspectState().get()
        val displayMetrics = context.resources.displayMetrics
        mpv?.setOptionString("panscan", aspect.panscanValue().toString())
        mpv?.setAspectOverride(
            aspect.aspectOverrideValue(displayMetrics.widthPixels, displayMetrics.heightPixels),
        )
        // FOX <--

        postInitOptions()
        observeProperties()
    }

    fun observeProperties() {
        for ((name, format) in observedProps) readyMpv?.observeProperty(name, format)
    }

    // FOX --> BaseMPVView sets a property here without an isInitialized check
    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        if (readyMpv != null) super.surfaceChanged(holder, format, width, height)
    }

    // BaseMPVView attaches the surface and sets vo=voInUse in surfaceCreated. Mark the
    // surface ready only after that, then let the activity flush a queued file load.
    override fun surfaceCreated(holder: SurfaceHolder) {
        super.surfaceCreated(holder)
        isSurfaceReady = readyMpv != null
        if (isSurfaceReady) onSurfaceReady?.invoke()
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        isSurfaceReady = false
        super.surfaceDestroyed(holder)
    }
    // FOX <--

    fun postInitOptions() {
        advancedPreferences.playerStatisticsPage().get().let {
            if (it != 0) {
                mpv?.command("script-binding", "stats/display-stats-toggle")
                mpv?.command("script-binding", "stats/display-page-$it")
            }
        }
    }

    fun onKey(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_MULTIPLE || KeyEvent.isModifierKey(event.keyCode)) {
            return false
        }

        var mapped = KeyMapping[event.keyCode]
        if (mapped == null) {
            // Fallback to produced glyph
            if (!event.isPrintingKey) {
                if (event.repeatCount == 0) {
                    logcat(LogPriority.DEBUG) { "Unmapped non-printable key ${event.keyCode}" }
                }
                return false
            }

            val ch = event.unicodeChar
            if (ch.and(KeyCharacterMap.COMBINING_ACCENT) != 0) {
                return false // dead key
            }
            mapped = ch.toChar().toString()
        }

        if (event.repeatCount > 0) {
            return true // eat event but ignore it, mpv has its own key repeat
        }

        val mod: MutableList<String> = mutableListOf()
        event.isShiftPressed && mod.add("shift")
        event.isCtrlPressed && mod.add("ctrl")
        event.isAltPressed && mod.add("alt")
        event.isMetaPressed && mod.add("meta")

        val action = if (event.action == KeyEvent.ACTION_DOWN) "keydown" else "keyup"
        mod.add(mapped)
        mpv?.command(action, mod.joinToString("+"))

        return true
    }

    private val observedProps = mapOf(
        "chapter" to MPV.mpvFormat.MPV_FORMAT_INT64,
        "chapter-list" to MPV.mpvFormat.MPV_FORMAT_NONE,
        "track-list" to MPV.mpvFormat.MPV_FORMAT_NONE,

        "time-pos" to MPV.mpvFormat.MPV_FORMAT_INT64,
        "demuxer-cache-time" to MPV.mpvFormat.MPV_FORMAT_INT64,
        "duration" to MPV.mpvFormat.MPV_FORMAT_INT64,
        "volume" to MPV.mpvFormat.MPV_FORMAT_INT64,
        "volume-max" to MPV.mpvFormat.MPV_FORMAT_INT64,

        "sid" to MPV.mpvFormat.MPV_FORMAT_STRING,
        "secondary-sid" to MPV.mpvFormat.MPV_FORMAT_STRING,
        "aid" to MPV.mpvFormat.MPV_FORMAT_STRING,

        "speed" to MPV.mpvFormat.MPV_FORMAT_DOUBLE,
        "video-params/aspect" to MPV.mpvFormat.MPV_FORMAT_DOUBLE,

        "hwdec-current" to MPV.mpvFormat.MPV_FORMAT_STRING,
        "hwdec" to MPV.mpvFormat.MPV_FORMAT_STRING,

        "pause" to MPV.mpvFormat.MPV_FORMAT_FLAG,
        "paused-for-cache" to MPV.mpvFormat.MPV_FORMAT_FLAG,
        "seeking" to MPV.mpvFormat.MPV_FORMAT_FLAG,
        "eof-reached" to MPV.mpvFormat.MPV_FORMAT_FLAG,

        "user-data/aniyomi/show_text" to MPV.mpvFormat.MPV_FORMAT_STRING,
        "user-data/aniyomi/toggle_ui" to MPV.mpvFormat.MPV_FORMAT_STRING,
        "user-data/aniyomi/show_panel" to MPV.mpvFormat.MPV_FORMAT_STRING,
        "user-data/aniyomi/software_keyboard" to MPV.mpvFormat.MPV_FORMAT_STRING,
        "user-data/aniyomi/set_button_title" to MPV.mpvFormat.MPV_FORMAT_STRING,
        "user-data/aniyomi/reset_button_title" to MPV.mpvFormat.MPV_FORMAT_STRING,
        "user-data/aniyomi/toggle_button" to MPV.mpvFormat.MPV_FORMAT_STRING,
        "user-data/aniyomi/switch_episode" to MPV.mpvFormat.MPV_FORMAT_STRING,
        "user-data/aniyomi/pause" to MPV.mpvFormat.MPV_FORMAT_STRING,
        "user-data/aniyomi/seek_by" to MPV.mpvFormat.MPV_FORMAT_STRING,
        "user-data/aniyomi/seek_to" to MPV.mpvFormat.MPV_FORMAT_STRING,
        "user-data/aniyomi/seek_by_with_text" to MPV.mpvFormat.MPV_FORMAT_STRING,
        "user-data/aniyomi/seek_to_with_text" to MPV.mpvFormat.MPV_FORMAT_STRING,
        "user-data/aniyomi/launch_int_picker" to MPV.mpvFormat.MPV_FORMAT_STRING,

        "user-data/current-anime/intro-length" to MPV.mpvFormat.MPV_FORMAT_INT64,

        // FOX --> subtitle placement follows the picture size, the controls and the saved size
        "osd-dimensions" to MPV.mpvFormat.MPV_FORMAT_NONE,
        "sub-font-size" to MPV.mpvFormat.MPV_FORMAT_INT64,
        "sub-scale" to MPV.mpvFormat.MPV_FORMAT_DOUBLE,
        // FOX <--
    )

    private fun setupAudioOptions() {
        mpv?.setOptionString("alang", audioPreferences.preferredAudioLanguages().get())
        mpv?.setOptionString("audio-delay", (audioPreferences.audioDelay().get() / 1000.0).toString())
        mpv?.setOptionString("audio-pitch-correction", audioPreferences.enablePitchCorrection().get().toString())
        mpv?.setOptionString("volume-max", (audioPreferences.volumeBoostCap().get() + 100).toString())
    }

    private fun setupSubtitlesOptions() {
        mpv?.setOptionString("sub-delay", (subtitlePreferences.subtitlesDelay().get() / 1000.0).toString())
        mpv?.setOptionString("sub-speed", subtitlePreferences.subtitlesSpeed().get().toString())
        mpv?.setOptionString(
            "secondary-sub-delay",
            (subtitlePreferences.subtitlesSecondaryDelay().get() / 1000.0).toString(),
        )

        mpv?.setOptionString("sub-font", subtitlePreferences.subtitleFont().get())
        if (subtitlePreferences.overrideSubsASS().get()) {
            mpv?.setOptionString("sub-ass-override", "force")
            mpv?.setOptionString("sub-ass-justify", "yes")
        }
        mpv?.setOptionString("sub-font-size", subtitlePreferences.effectiveSubtitleFontSize().toString())
        mpv?.setOptionString("sub-bold", if (subtitlePreferences.boldSubtitles().get()) "yes" else "no")
        mpv?.setOptionString("sub-italic", if (subtitlePreferences.italicSubtitles().get()) "yes" else "no")
        mpv?.setOptionString("sub-justify", subtitlePreferences.subtitleJustification().get().value)
        mpv?.setOptionString("sub-color", subtitlePreferences.textColorSubtitles().get().toColorHexString())
        mpv?.setOptionString(
            "sub-back-color",
            subtitlePreferences.backgroundColorSubtitles().get().toColorHexString(),
        )
        mpv?.setOptionString("sub-border-color", subtitlePreferences.borderColorSubtitles().get().toColorHexString())
        mpv?.setOptionString("sub-border-size", subtitlePreferences.subtitleBorderSize().get().toString())
        mpv?.setOptionString("sub-border-style", subtitlePreferences.borderStyleSubtitles().get().value)
        mpv?.setOptionString("sub-shadow-offset", subtitlePreferences.shadowOffsetSubtitles().get().toString())
        // FOX --> mpv/libass cuts plain text off below 100 (in % of screen height); clamp old saved values
        mpv?.setOptionString("sub-pos", subtitlePreferences.subtitlePos().get().coerceIn(0, 100).toString())
        // FOX <--
        // FOX --> the saved size is clamped; the secondary line uses the same size and scale
        val fontScale = subtitlePreferences.effectiveSubtitleFontScale()
        mpv?.setOptionString("sub-scale", fontScale.toString())
        mpv?.setOptionString("secondary-sub-scale", fontScale.toString())
        mpv?.setOptionString("secondary-sub-pos", SubtitlePlacement.DEFAULT_SECONDARY_SUB_POS.toString())
        mpv?.setOptionString("sub-margin-y", SubtitlePlacement.DEFAULT_SUB_MARGIN_Y.toString())
        // FOX <--
    }
}
