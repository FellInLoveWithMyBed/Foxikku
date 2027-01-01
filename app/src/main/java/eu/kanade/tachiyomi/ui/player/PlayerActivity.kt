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

/*
 * Code is a mix between PlayerActivity from mpvKt and the former
 * PlayerActivity from Aniyomi.
 */

package eu.kanade.tachiyomi.ui.player

import android.annotation.SuppressLint
import android.app.PictureInPictureParams
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.AssetManager
import android.content.res.Configuration
import android.graphics.Rect
import android.media.AudioManager
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Rational
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewModelScope
import androidx.media.AudioAttributesCompat
import androidx.media.AudioFocusRequestCompat
import androidx.media.AudioManagerCompat
import androidx.mediarouter.app.MediaRouteButton
import animiru.feature.mpvfiles.MpvConfig
import aniyomi.core.common.torrent.TorrentServerApi
import aniyomi.core.common.torrent.TorrentServerUtils
import com.google.android.gms.cast.framework.CastButtonFactory
import com.hippo.unifile.UniFile
import eu.kanade.presentation.theme.TachiyomiTheme
import eu.kanade.tachiyomi.animesource.model.ChapterType
import eu.kanade.tachiyomi.animesource.model.Hoster
import eu.kanade.tachiyomi.animesource.model.HttpServer
import eu.kanade.tachiyomi.animesource.model.SerializableHoster.Companion.serialize
import eu.kanade.tachiyomi.animesource.model.Video
import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource
import eu.kanade.tachiyomi.data.connections.discord.DiscordRPCService
import eu.kanade.tachiyomi.data.connections.discord.PlayerData
import eu.kanade.tachiyomi.data.connections.discord.PlayerPresence
import eu.kanade.tachiyomi.data.notification.NotificationReceiver
import eu.kanade.tachiyomi.data.notification.Notifications
import eu.kanade.tachiyomi.data.torrent.service.TorrentServerService
import eu.kanade.tachiyomi.databinding.PlayerLayoutBinding
import eu.kanade.tachiyomi.network.NetworkPreferences
import eu.kanade.tachiyomi.ui.base.activity.BaseActivity
import eu.kanade.tachiyomi.ui.player.controls.PlayerControls
import eu.kanade.tachiyomi.ui.player.settings.AdvancedPlayerPreferences
import eu.kanade.tachiyomi.ui.player.settings.AudioPreferences
import eu.kanade.tachiyomi.ui.player.settings.GesturePreferences
import eu.kanade.tachiyomi.ui.player.settings.PlayerPreferences
import eu.kanade.tachiyomi.ui.player.settings.SubtitlePreferences
import eu.kanade.tachiyomi.ui.player.utils.ChapterUtils
import eu.kanade.tachiyomi.ui.player.utils.ChapterUtils.Companion.getStringRes
import eu.kanade.tachiyomi.util.system.powerManager
import eu.kanade.tachiyomi.util.system.toShareIntent
import eu.kanade.tachiyomi.util.system.toast
import `is`.xyz.mpv.MPV
import `is`.xyz.mpv.MPVNode
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import logcat.LogPriority
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.launchNonCancellable
import tachiyomi.core.common.util.lang.launchUI
import tachiyomi.core.common.util.lang.withUIContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.custombuttons.model.CustomButton
import tachiyomi.domain.storage.service.StorageManager
import tachiyomi.i18n.MR
import tachiyomi.i18n.action_share
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.i18n.aniyomi.background_updated
import tachiyomi.i18n.aniyomi.http_server_start_failure
import tachiyomi.i18n.aniyomi.mpv_media_title
import tachiyomi.i18n.aniyomi.no_hosters
import tachiyomi.i18n.aniyomi.no_next_episode
import tachiyomi.i18n.aniyomi.player_hoster_failed
import tachiyomi.i18n.aniyomi.share_screenshot_info
import tachiyomi.i18n.aniyomi.thumbnail_updated
import tachiyomi.i18n.cover_updated
import tachiyomi.i18n.fox.FXMR
import tachiyomi.i18n.fox.cast_no_local_network
import tachiyomi.i18n.fox.cast_not_supported
import tachiyomi.i18n.fox.player_audio_open_failed
import tachiyomi.i18n.fox.player_subtitle_open_failed
import tachiyomi.i18n.notification_cover_update_failed
import tachiyomi.i18n.notification_first_add_to_library
import tachiyomi.i18n.picture_saved
import tachiyomi.i18n.unknown_error
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class PlayerActivity : BaseActivity() {
    private val viewModel by viewModels<PlayerViewModel>(factoryProducer = { PlayerViewModelProviderFactory(this) })
    private val binding by lazy { PlayerLayoutBinding.inflate(layoutInflater) }
    private val playerObserver by lazy { PlayerObserver(this) }
    val player by lazy { binding.player }
    private val mpv get() = viewModel.mpv

    // FOX --> main-thread handler and file load sequence used to thread mpv safely
    private val mainHandler = Handler(Looper.getMainLooper())
    private val loadFileSequence = AtomicLong(0)

    // FOX <--
    val windowInsetsController by lazy { WindowCompat.getInsetsController(window, window.decorView) }
    val audioManager by lazy { getSystemService(Context.AUDIO_SERVICE) as AudioManager }

    private var mediaSession: MediaSession? = null
    private val gesturePreferences: GesturePreferences by lazy { viewModel.gesturePreferences }
    private val playerPreferences: PlayerPreferences by lazy { viewModel.playerPreferences }
    private val audioPreferences: AudioPreferences = Injekt.get()
    private val advancedPlayerPreferences: AdvancedPlayerPreferences = Injekt.get()
    private val subtitlePreferences: SubtitlePreferences = Injekt.get()
    private val mpvConfig: MpvConfig = Injekt.get()
    private val networkPreferences: NetworkPreferences = Injekt.get()
    private val storageManager: StorageManager = Injekt.get()
    private val torrentServerApi: TorrentServerApi = Injekt.get()
    private val torrentServerUtils: TorrentServerUtils = Injekt.get()

    private var audioFocusRequest: AudioFocusRequestCompat? = null
    private var restoreAudioFocus: () -> Unit = {}

    private var pipRect: Rect? = null

    // FOX --> last known values for the PiP params, written from mpv events; createPipParams
    // reads these instead of mpv properties, so it never waits on the mpv thread on main
    @Volatile
    private var pipVideoHeight = 0

    @Volatile
    private var pipVideoAspect: Double? = null

    @Volatile
    private var pipVideoRotation = 0
    // FOX <--

    // FOX --> set once when the subtitle font fallback (sub-ass-override=strip) was applied
    private var fontFallbackApplied = false

    // FOX --> re-apply subtitle rendering after mpv recreates its video output (decoder switch,
    // hwdec fallback, vo reconfig). On some phones libass then stops drawing until the subtitle
    // track is loaded again.
    private var pendingSubtitleRestore: Runnable? = null

    @Volatile
    private var pendingSubtitleReapply: Runnable? = null
    private val subtitleRestoreState = SubtitleRestoreState()

    // FOX <--
    val isPipSupportedAndEnabled by lazy {
        packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE) &&
            playerPreferences.enablePip().get()
    }

    private var pipReceiver: BroadcastReceiver? = null
    private var httpServer: HttpServer? = null

    // FOX --> Chromecast
    private val castManager by lazy { CastManager(this) }
    private var castRouteButton: MediaRouteButton? = null
    private var resumeLocalAfterCast = false

    // Play, pause, seek and stop of the phone controls go to the TV while this is set
    private val castControl = object : CastSessionControl {
        override fun play() = castManager.resume()

        override fun pause() = castManager.pause()

        override fun seekBy(positionMs: Long) = castManager.seekBy(positionMs)

        override fun seekTo(positionMs: Long) = castManager.seekTo(positionMs)

        override fun stop() = castManager.stopCasting()
    }
    // FOX <--

    // FOX --> keep the app's uncaught exception handler (crash screen and crash file) for the player's
    // lifetime and give it back when the player closes
    private val crashHandlerGuard = DefaultExceptionHandlerGuard()
    // FOX <--

    private val noisyReceiver = object : BroadcastReceiver() {
        var initialized = false
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                viewModel.pause()
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }

    companion object {
        fun newIntent(
            context: Context,
            animeId: Long?,
            episodeId: Long?,
            hostList: List<Hoster>? = null,
            hostIndex: Int? = null,
            vidIndex: Int? = null,
        ): Intent {
            return Intent(context, PlayerActivity::class.java).apply {
                putExtra("animeId", animeId)
                putExtra("episodeId", episodeId)
                hostIndex?.let { putExtra("hostIndex", it) }
                vidIndex?.let { putExtra("vidIndex", it) }
                hostList?.let { putExtra("hostList", it.serialize()) }
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
        }

        internal const val MPV_DIR = "mpv"
        private const val MPV_COPY_AWAIT_TIMEOUT_MS = 5000L

        // FOX --> wait for the new surface size after a rotation before placing the subtitles
        private const val SUBTITLE_PLACEMENT_DELAY_MS = 300L
        // FOX <--

        // FOX --> brief retry of the only file load until the mpv handle is ready
        private const val LOAD_RETRY_DELAY_MS = 50L

        // FOX <--
        private const val MPV_FONTS_DIR = "fonts"
        private const val MPV_SCRIPTS_DIR = "scripts"
        private const val MPV_SCRIPTS_OPTS_DIR = "script-opts"
        private const val MPV_SHADERS_DIR = "shaders"
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)

        val animeId = intent.extras?.getLong("animeId") ?: -1
        val episodeId = intent.extras?.getLong("episodeId") ?: -1
        val hostList = intent.extras?.getString("hostList") ?: ""
        val hostIndex = intent.extras?.getInt("hostIndex") ?: -1
        val vidIndex = intent.extras?.getInt("vidIndex") ?: -1
        if (animeId == -1L || episodeId == -1L) {
            finish()
            return
        }
        NotificationReceiver.dismissNotification(
            this,
            animeId.hashCode(),
            Notifications.ID_NEW_EPISODES,
        )

        viewModel.saveCurrentEpisodeWatchingProgress()

        lifecycleScope.launchNonCancellable {
            viewModel.updateIsLoadingEpisode(true)
            viewModel.updateIsLoadingHosters(true)

            val initResult = viewModel.init(animeId, episodeId, hostList, hostIndex, vidIndex)
            if (!initResult.second.getOrDefault(false)) {
                val exception = initResult.second.exceptionOrNull() ?: IllegalStateException(
                    "Unknown error",
                )
                withUIContext {
                    setInitialEpisodeError(exception)
                }
            }

            viewModel.updateIsLoadingHosters(false)

            lifecycleScope.launch {
                viewModel.loadHosters(
                    source = viewModel.currentSource.value!!,
                    hosterList = initResult.first.hosterList ?: emptyList(),
                    hosterIndex = initResult.first.videoIndex.first,
                    videoIndex = initResult.first.videoIndex.second,
                )
            }
        }

        setIntent(intent)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        registerSecureActivity(this)
        super.onCreate(savedInstanceState)
        setContentView(binding.root)

        // FOX --> Chromecast
        setupCast()
        // FOX <--

        // FOX --> stop MpvConfig from wiping the config directory while this player lives
        mpvConfig.onPlayerCreated()
        // FOX <--

        // FOX --> Discord Rich Presence
        setupDiscordPresence()
        // FOX <--

        setupPlayerMPV()
        setupPlayerAudio()
        setupMediaSession()
        setupPlayerOrientation()

        // FOX --> place subtitles inside the picture again when the controls show or hide
        lifecycleScope.launch {
            viewModel.controlsShown.collect { updateSubtitlePlacement() }
        }
        // FOX <--

        // FOX --> add a player message on top of the app's crash handler, then chain to it so the
        // crash screen and crash file still work while the player is open (the handler is restored
        // in onDestroy)
        crashHandlerGuard.install { _, throwable ->
            logcat(LogPriority.ERROR, throwable)
            runOnUiThread {
                if (!isFinishing && !isDestroyed) {
                    val text = throwable.message
                    if (text != null) toast(text) else toast(MR.strings.unknown_error)
                }
            }
        }
        // FOX <--

        viewModel.eventFlow
            .onEach { event ->
                when (event) {
                    is PlayerViewModel.Event.SavedImage -> {
                        onSaveImageResult(event.result)
                    }

                    is PlayerViewModel.Event.ShareImage -> {
                        onShareImageResult(event.uri, event.seconds)
                    }

                    is PlayerViewModel.Event.SetArtResult -> {
                        onSetAsArtResult(event.result, event.artType)
                    }
                }
            }
            .launchIn(lifecycleScope)

        binding.controls.setContent {
            TachiyomiTheme {
                // FOX --> Chromecast
                val castState by castManager.castState.collectAsState()
                // FOX <--
                PlayerControls(
                    viewModel = viewModel,
                    // FOX --> Chromecast
                    castState = castState,
                    onCastClick = { castRouteButton?.performClick() },
                    // FOX <--
                    onBackPress = {
                        if (isPipSupportedAndEnabled && !viewModel.paused.value &&
                            playerPreferences.pipOnExit().get()
                        ) {
                            enterPictureInPictureMode(createPipParams())
                        } else {
                            finish()
                        }
                    },
                    modifier = Modifier.onGloballyPositioned {
                        pipRect = run {
                            val boundsInWindow = it.boundsInWindow()
                            Rect(
                                boundsInWindow.left.toInt(),
                                boundsInWindow.top.toInt(),
                                boundsInWindow.right.toInt(),
                                boundsInWindow.bottom.toInt(),
                            )
                        }
                    },
                )
            }
        }

        onNewIntent(this.intent)
    }

    // FOX --> Discord Rich Presence
    private fun setupDiscordPresence() {
        lifecycleScope.launch {
            viewModel.currentEpisode.collect { episode ->
                if (episode == null) {
                    DiscordRPCService.requestScreen(applicationContext)
                    return@collect
                }
                val anime = viewModel.currentAnime.value
                // FOX --> the player position is in seconds, Discord timestamps are in milliseconds
                val (startTimestamp, endTimestamp) = PlayerPresence.timestamps(
                    positionSeconds = viewModel.pos.value,
                    durationSeconds = viewModel.duration.value,
                    nowMs = System.currentTimeMillis(),
                )
                // FOX <--
                val playerData = PlayerData(
                    incognitoMode = viewModel.isNsfwForDiscord(anime?.id ?: -1L) || viewModel.incognitoMode,
                    animeId = anime?.id,
                    animeTitle = anime?.title,
                    episodeNumber = episode.name,
                    thumbnailUrl = anime?.thumbnailUrl,
                    startTimestamp = startTimestamp,
                    endTimestamp = endTimestamp,
                )
                DiscordRPCService.setPlayerActivity(
                    applicationContext,
                    playerData,
                    update = DiscordRPCService.newPlayerUpdate(playerData),
                )
            }
        }
    }
    // FOX <--

    // FOX --> Chromecast
    private fun setupCast() {
        if (!castManager.isAvailable) return

        // The route button is what opens the device list. It is kept here, 1 dp big and see-through,
        // and the cast icon of the player controls presses it.
        val routeButton = MediaRouteButton(this).apply {
            visibility = View.VISIBLE
            alpha = 0f
        }
        CastButtonFactory.setUpMediaRouteButton(this, routeButton)
        (binding.root as? ViewGroup)?.addView(routeButton, ViewGroup.LayoutParams(1, 1))
        castRouteButton = routeButton

        castManager.mediaProvider = {
            val video = viewModel.currentVideo.value
            if (video == null) {
                null
            } else {
                CastManager.CastRequest(
                    video = video,
                    title = viewModel.currentAnime.value?.title.orEmpty(),
                    subtitle = viewModel.currentEpisode.value?.name.orEmpty(),
                    thumbnailUrl = viewModel.currentAnime.value?.thumbnailUrl,
                    durationMs = (viewModel.duration.value * 1000).toLong(),
                    // FOX --> the player position is in seconds, the cast API wants milliseconds
                    positionMs = (viewModel.pos.value * 1000).toLong(),
                    // FOX <--
                )
            }
        }
        castManager.onLoadFailed = { result ->
            val message = if (result == CastManager.LoadResult.NO_LOCAL_NETWORK) {
                FXMR.strings.cast_no_local_network
            } else {
                FXMR.strings.cast_not_supported
            }
            toast(message)
        }
        castManager.registerListener()

        // FOX --> while a cast session is active the phone pauses and its controls drive the TV;
        // when the session ends the phone plays again if it was playing before
        lifecycleScope.launch {
            castManager.castState.collect { state ->
                if (state == CastManager.CastState.CONNECTED) {
                    if (!viewModel.castRouter.isCasting) {
                        resumeLocalAfterCast = !viewModel.paused.value
                        viewModel.castRouter.cast = castControl
                        viewModel.pauseLocal()
                    }
                } else if (viewModel.castRouter.isCasting) {
                    viewModel.castRouter.cast = null
                    if (resumeLocalAfterCast && !player.isExiting) {
                        viewModel.unpauseLocal()
                    }
                    resumeLocalAfterCast = false
                }
            }
        }
        // FOX <--
    }
    // FOX <--

    override fun onDestroy() {
        player.isExiting = true

        // FOX --> drop a subtitle restore that is still waiting for its second step
        pendingSubtitleRestore?.let { player.removeCallbacks(it) }
        pendingSubtitleRestore = null
        pendingSubtitleReapply?.let { player.removeCallbacks(it) }
        pendingSubtitleReapply = null
        subtitleRestoreState.cancel()
        // FOX <--

        // FOX --> Chromecast: leaving the player stops the TV session and gives the phone back its
        // controls; the app's crash handler comes back too
        viewModel.castRouter.cast = null
        if (castManager.castState.value == CastManager.CastState.CONNECTED) {
            castManager.stopCasting()
        }
        castManager.release()
        crashHandlerGuard.restore()
        // FOX <--

        // FOX --> Discord Rich Presence: clear the episode so Discord does not stay on it
        DiscordRPCService.playerInPip = false
        DiscordRPCService.newPlayerUpdate(null)
        DiscordRPCService.requestScreen(applicationContext)
        // FOX <--

        httpServer?.stop()
        httpServer = null

        // FOX --> a pending file load belongs to the closed player
        synchronized(loadFileLock) {
            pendingLoadFile = null
        }
        // FOX <--

        audioFocusRequest?.let {
            AudioManagerCompat.abandonAudioFocusRequest(audioManager, it)
        }
        audioFocusRequest = null

        mediaSession?.let {
            it.isActive = false
            it.release()
        }

        if (noisyReceiver.initialized) {
            unregisterReceiver(noisyReceiver)
            noisyReceiver.initialized = false
        }

        mpv.removeLogObserver(playerObserver)
        mpv.removeObserver(playerObserver)
        // FOX --> mpv is owned by the retained view model and closed in onCleared()
        mpvConfig.onPlayerDestroyed()

        super.onDestroy()
    }

    override fun onPause() {
        viewModel.saveCurrentEpisodeWatchingProgress()

        if (isInPictureInPictureMode) {
            super.onPause()
            return
        }

        // FOX --> finish a pending subtitle reload before pausing, so a pause inside the
        // 120 ms window cannot leave subtitles off
        applySubtitleRestore()
        // FOX <--

        player.isExiting = true
        if (isFinishing) {
            viewModel.deletePendingEpisodes()
            mpv.whenInitialized { command(arrayOf("stop")) }
        } else {
            // FOX --> pause the phone player only, a cast session keeps playing on the TV
            viewModel.pauseLocal()
            // FOX <--
        }

        super.onPause()
    }

    override fun onStop() {
        window.attributes.screenBrightness.let {
            if (playerPreferences.rememberPlayerBrightness().get() && it != -1f) {
                playerPreferences.playerBrightnessValue().set(it)
            }
        }

        // FOX --> the remember volume switch had no reader, save the current volume
        if (playerPreferences.rememberPlayerVolume().get()) {
            playerPreferences.playerVolumeValue().set(viewModel.currentVolume.value.toFloat())
        }
        // FOX <--

        // FOX --> also finish a pending subtitle reload when the activity stops
        applySubtitleRestore()
        // FOX <--

        if (isInPictureInPictureMode && powerManager.isInteractive) {
            viewModel.deletePendingEpisodes()
        }

        super.onStop()
    }

    override fun onUserLeaveHint() {
        if (isPipSupportedAndEnabled && !viewModel.paused.value && playerPreferences.pipOnExit().get()) {
            enterPictureInPictureMode()
        }
        super.onUserLeaveHint()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (isPipSupportedAndEnabled && !viewModel.paused.value && playerPreferences.pipOnExit().get()) {
            if (viewModel.sheetShown.value == Sheets.None &&
                viewModel.panelShown.value == Panels.None &&
                viewModel.dialogShown.value == Dialogs.None
            ) {
                enterPictureInPictureMode()
            }
        } else {
            super.onBackPressed()
        }
    }

    override fun onStart() {
        super.onStart()
        setPictureInPictureParams(createPipParams())
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.setFlags(
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        )
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        binding.root.systemUiVisibility =
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_LOW_PROFILE
        windowInsetsController.hide(WindowInsetsCompat.Type.systemBars())
        windowInsetsController.hide(WindowInsetsCompat.Type.navigationBars())
        windowInsetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes.layoutInDisplayCutoutMode = if (playerPreferences.playerFullscreen().get()) {
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            } else {
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_NEVER
            }
        }

        if (playerPreferences.rememberPlayerBrightness().get()) {
            playerPreferences.playerBrightnessValue().get().let {
                if (it != -1f) viewModel.changeBrightnessTo(it)
            }
        }

        // FOX --> restore the remembered volume
        if (playerPreferences.rememberPlayerVolume().get()) {
            playerPreferences.playerVolumeValue().get().let {
                if (it >= 0f) viewModel.changeVolumeTo(it.toInt())
            }
        }
        // FOX <--
    }

    private fun executeMPVCommand(commands: Array<String>) {
        if (!player.isExiting) {
            mpv.whenInitialized { command(commands) }
        }
    }

    private fun UniFile.writeText(text: String) {
        this.openOutputStream().use {
            it.write(text.toByteArray())
        }
    }

    /**
     * FOX --> mpv reads scripts/, script-opts/ and shaders/ when libmpv is created, so wait for an
     * in-flight config copy. Called on the mpv thread (MpvHandle.beforeCreate), not on main; bounded
     * by [MPV_COPY_AWAIT_TIMEOUT_MS]. A copy that is not running returns at once.
     */
    fun waitForMpvConfigCopy() {
        val copied = runBlocking {
            withTimeoutOrNull(MPV_COPY_AWAIT_TIMEOUT_MS.milliseconds) { mpvConfig.awaitCopy() } != null
        }
        if (!copied) {
            logcat(LogPriority.WARN) { "Timed out waiting for the mpv config copy; initializing anyway" }
        }
    }
    // FOX <--

    private fun setupPlayerMPV() {
        val mpvDir = UniFile.fromFile(applicationContext.filesDir)?.createDirectory(MPV_DIR)
            ?: run {
                logcat(LogPriority.ERROR) {
                    "Failed to create MPV directory: $MPV_DIR in ${applicationContext.filesDir}"
                }
                finish()
                return
            }

        val mpvConfFile = mpvDir.createFile("mpv.conf")!!
        advancedPlayerPreferences.mpvConf().get().let { mpvConfFile.writeText(it) }
        val mpvInputFile = mpvDir.createFile("input.conf")!!
        advancedPlayerPreferences.mpvInput().get().let { mpvInputFile.writeText(it) }

        // FOX --> always write files/mpv/fonts.conf right before mpv starts, so libass never runs
        // with a missing or stale fontconfig file (the copy on app resume may have been skipped)
        val fontSetup = mpvConfig.ensureFontsConf()
        // FOX <--

        // FOX --> flush a file load that waited for the surface attachment
        player.onSurfaceReady = { flushPendingLoadFile() }
        // FOX <--
        // FOX --> the handle creation waits for the mpv config copy on the mpv thread, so this
        // main-thread call returns at once (see waitForMpvConfigCopy)
        player.init(mpv)

        val fontsDirectory = mpvDir.createDirectory(MPV_FONTS_DIR)!!
        // FOX --> no readable font file at all: drop ASS styling so plain text has the best chance
        val applyFontFallback = fontSetup.fontCount == 0 && !subtitlePreferences.overrideSubsASS().get()
        if (applyFontFallback) fontFallbackApplied = true
        // FOX <--
        // FOX --> all of this is queued on the mpv thread right behind the init block, so the
        // main thread never waits for the mpv options to be applied
        mpv.runOnMpvThread {
            // player.init applies the hwdec option without a property event; read it back so
            // the decoder chip shows the real requested mode (Auto) instead of the default (SW)
            viewModel.refreshMpvState()
            mpv.setPropertyString("sub-fonts-dir", fontsDirectory.filePath!!)
            mpv.setPropertyString("osd-fonts-dir", fontsDirectory.filePath!!)
            // keep subtitles inside the video picture: "yes" put them in the black bar at the
            // bottom/top of the screen (under the controls, or cut off) when the video is letterboxed
            mpv.setOptionString("sub-ass-force-margins", "no")
            mpv.setOptionString("sub-use-margins", "no")
            // plain text size follows the video height, not the window height: in portrait the
            // letterboxed video is much shorter than the window, so the default size 55 was ~4x too big
            mpv.setOptionString("sub-scale-with-window", "no")
            if (applyFontFallback) {
                mpv.setPropertyString("sub-ass-override", "strip")
                logcat(LogPriority.WARN) { "Subtitle fonts: no font files found; set sub-ass-override=strip" }
            }
            mpv.addLogObserver(playerObserver)
            mpv.addObserver(playerObserver)
        }
        // FOX <--
    }

    fun setupCustomButtons(buttons: List<CustomButton>) {
        // FOX --> write the script on IO, but use mpv and the view model only on the main thread.
        // The view model lazy (by viewModels) is not thread-safe and mpv.close() runs on the main
        // thread: an IO call could create a second mpv instance or run a command on a closed one.
        lifecycleScope.launchIO {
            mpvConfig.setupCustomButtons(buttons)
            val file = UniFile.fromFile(applicationContext.filesDir)
                ?.createDirectory(MPV_DIR)
                ?.createDirectory(MpvConfig.MPV_SCRIPTS_DIR)
                ?.createFile("custombuttons.lua")
            val path = file?.filePath ?: return@launchIO
            withUIContext {
                val alive = !player.isExiting && !isFinishing && !isDestroyed
                if (alive) {
                    // FOX --> queued on the mpv thread: it runs after the handle is created
                    mpv.runOnMpvThread {
                        if (!player.isExiting) mpv.command("load-script", path)
                    }
                }
            }
        }
        // FOX <--
    }

    private fun setupPlayerAudio() {
        with(audioPreferences) {
            audioChannels().get().let { mpv.setPropertyString(it.property, it.value) }

            val request = AudioFocusRequestCompat.Builder(AudioManagerCompat.AUDIOFOCUS_GAIN).also {
                it.setAudioAttributes(
                    AudioAttributesCompat.Builder().setUsage(AudioAttributesCompat.USAGE_MEDIA)
                        .setContentType(AudioAttributesCompat.CONTENT_TYPE_MUSIC).build(),
                )
                it.setOnAudioFocusChangeListener(audioFocusChangeListener)
            }.build()
            AudioManagerCompat.requestAudioFocus(audioManager, request).let {
                if (it == AudioManager.AUDIOFOCUS_REQUEST_FAILED) return@let
                audioFocusRequest = request
            }
        }
    }

    private val audioFocusChangeListener = AudioManager.OnAudioFocusChangeListener {
        when (it) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            -> {
                val oldRestore = restoreAudioFocus
                val wasPlayerPaused = viewModel.paused.value
                viewModel.pause()
                restoreAudioFocus = {
                    oldRestore()
                    if (!wasPlayerPaused) viewModel.unpause()
                }
            }

            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                mpv.command(arrayOf("multiply", "volume", "0.5"))
                restoreAudioFocus = {
                    mpv.command(arrayOf("multiply", "volume", "2"))
                }
            }

            AudioManager.AUDIOFOCUS_GAIN -> {
                restoreAudioFocus()
                restoreAudioFocus = {}
            }

            AudioManager.AUDIOFOCUS_REQUEST_FAILED -> {
                logcat(LogPriority.DEBUG) { "didn't get audio focus" }
            }
        }
    }

    override fun onResume() {
        if (!player.isExiting) {
            super.onResume()
            return
        }

        player.isExiting = false
        super.onResume()

        // FOX --> re-apply a subtitle reload that could not run before the activity stopped
        applySubtitleRestore()
        // FOX <--

        // FOX --> a load that was requested while the activity was paused runs now
        flushPendingLoadFile()
        // FOX <--

        viewModel.currentVolume.update {
            audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).also {
                if (it < viewModel.maxVolume) viewModel.changeMPVVolumeTo(100)
            }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        if (!isInPictureInPictureMode) {
            viewModel.changeVideoAspect(playerPreferences.aspectState().get())
            // FOX --> the picture size changes with the rotation; place the subtitles for the new size
            player.postDelayed({ updateSubtitlePlacement() }, SUBTITLE_PLACEMENT_DELAY_MS)
            // FOX <--
        } else {
            viewModel.hideControls()
        }
        super.onConfigurationChanged(newConfig)
    }

    fun showToast(message: String) {
        runOnUiThread { toast(message) }
    }

    // FOX --> run an mpv observer callback on the main thread, drop it if the player is gone
    internal fun postToMainIfAlive(block: () -> Unit) {
        mainHandler.post {
            if (isDestroyed || isFinishing) return@post
            block()
        }
    }

    /** Updates the picture-in-picture actions and size. Safe from any thread. */
    fun updatePipParams() {
        val update = Runnable {
            if (isDestroyed || isFinishing) return@Runnable
            runCatching { setPictureInPictureParams(createPipParams()) }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            update.run()
        } else {
            mainHandler.post(update)
        }
    }
    // FOX <--

    // A bunch of observers

    internal fun onObserverEvent(property: String, value: Long) {
        if (player.isExiting) return
        when (property) {
            // FOX --> a new subtitle font size also moves the secondary line
            "sub-font-size" -> updateSubtitlePlacement()

            // FOX <--
            "time-pos" -> {
                viewModel.updatePlayBackPos(value.toFloat())
                viewModel.setChapter(value.toFloat())
            }

            "demuxer-cache-time" -> viewModel.updateReadAhead(value = value)

            "volume" -> viewModel.setMPVVolume(value.toInt())

            "volume-max" -> viewModel.volumeBoostCap = value.toInt() - 100

            // "chapter" -> viewModel.updateChapter(value)
            "duration" -> viewModel.duration.update { value.toFloat() }

            // FOX --> cached for the PiP aspect, so createPipParams reads no mpv property on main
            "video-params/h" -> pipVideoHeight = value.toInt()

            "video-params/rotate" -> pipVideoRotation = value.toInt()

            // FOX <--

            "user-data/current-anime/intro-length" -> viewModel.setAnimeSkipIntroLength(value)
        }
    }

    internal fun onObserverEvent(property: String) {
        if (player.isExiting) return
        when (property) {
            // FOX --> the video picture changed (rotation, resize, resize mode, new file)
            "osd-dimensions" -> updateSubtitlePlacement()

            // FOX <--
            "chapter-list" -> {
                viewModel.loadChapters()
                viewModel.updateChapter(0)
            }

            "track-list" -> viewModel.loadTracks()
        }
    }

    internal fun onObserverEvent(property: String, value: Boolean) {
        if (player.isExiting) return
        when (property) {
            "pause" -> {
                // FOX --> mpv reports the phone player state; keep the cached state in sync and
                // never send it on to a cast session
                viewModel.onMpvPauseEvent(value)
                if (value) {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
                // FOX <--

                runCatching {
                    setPictureInPictureParams(createPipParams())
                }
            }

            "paused-for-cache" -> {
                viewModel.isLoading.update { value }
            }

            "seeking" -> {
                viewModel.isLoading.update { value }
            }

            "eof-reached" -> {
                endFile(value)
            }
        }
    }

    val trackId: (String) -> Int? = {
        when (it) {
            "auto" -> null
            "no" -> -1
            else -> it.toInt()
        }
    }

    internal fun onObserverEvent(property: String, value: String) {
        if (player.isExiting) return
        when (property.substringBeforeLast("/")) {
            "aid" -> trackId(value)?.let { viewModel.updateAudio(it) }

            "sid" -> {
                trackId(value)?.let { viewModel.updateSubtitle(it, viewModel.selectedSubtitles.value.second) }
                logSubtitleState(value)
            }

            "secondary-sid" -> trackId(value)?.let {
                viewModel.updateSubtitle(viewModel.selectedSubtitles.value.first, it)
            }

            "hwdec" -> {
                viewModel.getDecoder()
                logSubtitleState(mpv.ifInitialized()?.getPropertyString("sid") ?: "?")
                scheduleSubtitleRestore("hwdec=$value")
            }

            "hwdec-current" -> {
                viewModel.updateActiveDecoder(value)
                logSubtitleState(mpv.ifInitialized()?.getPropertyString("sid") ?: "?")
                scheduleSubtitleRestore("hwdec-current=$value")
            }

            "user-data/aniyomi" -> viewModel.handleLuaInvocation(property, value)
        }
    }

    // FOX --> mpv recreates the video output on a decoder switch or hwdec fallback. Reload the
    // selected subtitle track(s) shortly after, so libass builds a new subtitle renderer and
    // draws text again (the track sheet keeps the same tick).
    private fun scheduleSubtitleRestore(reason: String) {
        if (player.isExiting || mpv.ifInitialized() == null) return
        pendingSubtitleRestore?.let { player.removeCallbacks(it) }
        val selected = viewModel.selectedSubtitles.value
        if (selected.first == -1 && selected.second == -1) return
        val runnable = Runnable { startSubtitleRestore(reason) }
        pendingSubtitleRestore = runnable
        player.postDelayed(runnable, 200)
    }

    private fun startSubtitleRestore(reason: String) {
        pendingSubtitleRestore = null
        if (isFinishing || isDestroyed || player.isExiting) return
        if (mpv.ifInitialized() == null) return
        val selected = viewModel.selectedSubtitles.value
        if (selected.first == -1 && selected.second == -1) return
        // FOX --> read and switch the tracks on the mpv thread: the values are real even when a
        // main-thread read would time out (mpv busy after a decoder switch), so the reload is
        // never skipped; the main thread only posts the block
        mpv.runOnMpvThread {
            if (isFinishing || isDestroyed || player.isExiting) return@runOnMpvThread
            val m = mpv.ifInitialized() ?: return@runOnMpvThread
            // a restore still waiting for its second step owns the tracks; finish it first
            applySubtitleRestore()
            val primary = m.getPropertyString("sid")?.toIntOrNull() ?: -1
            val secondary = m.getPropertyString("secondary-sid")?.toIntOrNull() ?: -1
            if (!subtitleRestoreState.begin(primary, secondary)) return@runOnMpvThread
            val visible = m.getPropertyBoolean("sub-visibility")
            if (visible == false) m.setPropertyBoolean("sub-visibility", true)
            logcat(LogPriority.INFO) {
                "Subtitle restore: reload tracks after $reason sid=$primary secondary-sid=$secondary " +
                    "sub-visibility=$visible"
            }
            if (primary >= 0) m.setPropertyString("sid", "no")
            if (secondary >= 0) m.setPropertyString("secondary-sid", "no")
            pendingSubtitleReapply?.let { player.removeCallbacks(it) }
            val runnable = Runnable { applySubtitleRestore() }
            pendingSubtitleReapply = runnable
            player.postDelayed(runnable, 120)
        }
    }

    /**
     * Switches the remembered subtitle tracks back on. Runs at the end of the 120 ms window, and
     * also from onPause, onStop and onResume when the window is cut short, so a pause or a stop
     * of the activity never leaves subtitles off.
     */
    private fun applySubtitleRestore() {
        pendingSubtitleReapply?.let { player.removeCallbacks(it) }
        pendingSubtitleReapply = null
        val tracks = subtitleRestoreState.take() ?: return
        if (isFinishing || isDestroyed) return
        val m = mpv.ifInitialized()
        if (m == null) {
            // mpv is not ready yet; keep the tracks for the next resume
            subtitleRestoreState.begin(tracks.first, tracks.second)
            return
        }
        val (primary, secondary) = tracks
        // FOX --> the tracks are written on the mpv thread; main only posts the block
        mpv.runOnMpvThread {
            if (isFinishing || isDestroyed) return@runOnMpvThread
            val m = mpv.ifInitialized() ?: return@runOnMpvThread
            if (primary >= 0) m.setPropertyInt("sid", primary)
            if (secondary >= 0) m.setPropertyInt("secondary-sid", secondary)
            viewModel.updateSubtitle(primary, secondary)
            logSubtitleState(primary.toString())
        }
    }
    // FOX <--

    // FOX --> place the primary line and the secondary line inside the video picture with a
    // margin in both orientations. The picture size comes from mpv (osd-dimensions), so a
    // letterboxed portrait video and a fullscreen landscape video both get the right distance.
    // When the controls are visible over the picture (landscape fullscreen), the lines move
    // above the bottom controls and below the top controls.
    internal fun updateSubtitlePlacement() {
        if (player.isExiting) return
        val density = resources.displayMetrics.density
        // FOX --> run the whole read+set block on the mpv thread: the main thread never waits
        mpv.runOnMpvThread {
            if (player.isExiting) return@runOnMpvThread
            val m = mpv.ifInitialized() ?: return@runOnMpvThread
            val windowHeight = m.getPropertyInt("osd-dimensions/h") ?: return@runOnMpvThread
            val top = m.getPropertyInt("osd-dimensions/mt") ?: 0
            val bottom = m.getPropertyInt("osd-dimensions/mb") ?: 0
            val pictureHeight = windowHeight - top - bottom
            if (pictureHeight <= 0) return@runOnMpvThread
            val fontSize = m.getPropertyInt("sub-font-size")
                ?: subtitlePreferences.effectiveSubtitleFontSize()
            val fontScale = (
                m.getPropertyDouble("sub-scale")
                    ?: subtitlePreferences.subtitleFontScale().get().toDouble()
                ).toFloat()
            val controlsShown = viewModel.controlsShown.value
            val margins = SubtitlePlacement.margins(
                pictureHeightPx = pictureHeight,
                topLetterboxPx = top,
                bottomLetterboxPx = bottom,
                density = density,
                controlsShown = controlsShown,
            )
            val marginY = SubtitlePlacement.subMarginY(pictureHeight, margins.bottomPx)
            val bottomPx = SubtitlePlacement.marginPx(pictureHeight, marginY)
            val secondaryPos = SubtitlePlacement.secondarySubPos(
                pictureHeightPx = pictureHeight,
                bottomMarginPx = bottomPx,
                topMarginPx = margins.topPx,
                fontSize = fontSize,
                fontScale = fontScale,
            )
            val clampedScale = SubtitlePlacement.clampFontScale(fontScale)
            m.setPropertyInt("sub-margin-y", marginY)
            m.setPropertyDouble("secondary-sub-scale", clampedScale.toDouble())
            m.setPropertyDouble("secondary-sub-pos", secondaryPos.toDouble())
            logcat(LogPriority.INFO) {
                "Subtitle placement: picture=${pictureHeight}px letterbox=$top/$bottom window=${windowHeight}px " +
                    "controls=$controlsShown bottomMargin=${margins.bottomPx}px topMargin=${margins.topPx}px " +
                    "sub-margin-y=$marginY secondary-sub-pos=${(secondaryPos * 10).roundToInt() / 10f}"
            }
        }
        // FOX <--
    }
    // FOX <--

    // FOX --> one log line per subtitle/decoder change: enough to see on a phone why no text
    // is drawn (no subtitle visible, ASS override, hardware decoder, font family)
    private fun logSubtitleState(sid: String) {
        // FOX --> read the properties on the mpv thread; the main thread only posts the block
        mpv.runOnMpvThread {
            val m = mpv.ifInitialized() ?: return@runOnMpvThread
            val subLang = m.getPropertyString("current-tracks/sub/lang").orEmpty()
            val subTitle = m.getPropertyString("current-tracks/sub/title").orEmpty()
            val hwdec = m.getPropertyString("hwdec")
            val hwdecCurrent = m.getPropertyString("hwdec-current")
            // FOX --> keep the decoder line in the More sheet in sync with the real decoder
            if (hwdecCurrent != null) viewModel.updateActiveDecoder(hwdecCurrent)
            val subVisibility = m.getPropertyBoolean("sub-visibility")
            val subOverride = m.getPropertyString("sub-ass-override")
            val subFont = m.getPropertyString("sub-font")
            logcat(LogPriority.INFO) {
                "Subtitle state: sid=$sid sub-lang=$subLang sub-title=$subTitle " +
                    "hwdec=$hwdec hwdec-current=$hwdecCurrent " +
                    "sub-visibility=$subVisibility sub-ass-override=$subOverride sub-font=$subFont"
            }
        }
        // FOX <--
    }

    /**
     * Called for libass / fontconfig log lines. If libass cannot use fontconfig, switch once to
     * plain text (sub-ass-override=strip), unless the user chose to force the app style.
     */
    internal fun onSubtitleFontLog(text: String) {
        val lower = text.lowercase()
        val failed = (
            lower.contains("fontconfig") &&
                (lower.contains("no usable") || lower.contains("no valid") || lower.contains("failed"))
            ) ||
            lower.contains("can't find selected font provider") ||
            lower.contains("failed to find any fallback")
        if (!failed || fontFallbackApplied || player.isExiting) return
        fontFallbackApplied = true
        logcat(LogPriority.WARN) { "Subtitle fonts: libass reports a font problem: $text" }
        if (!subtitlePreferences.overrideSubsASS().get()) {
            mpv.ifInitialized()?.setPropertyString("sub-ass-override", "strip")
            logcat(LogPriority.WARN) { "Subtitle fonts: set sub-ass-override=strip so plain text can show" }
        }
    }
    // FOX <--

    @SuppressLint("NewApi")
    internal fun onObserverEvent(property: String, value: Double) {
        if (player.isExiting) return
        when (property) {
            // FOX --> a new subtitle scale also moves the secondary line
            "sub-scale" -> updateSubtitlePlacement()

            // FOX <--
            "speed" -> viewModel.playbackSpeed.update { value.toFloat() }

            "video-params/aspect" -> {
                // FOX --> keep the last known aspect for the PiP params and refresh them
                pipVideoAspect = value
                if (isPipSupportedAndEnabled) updatePipParams()
                // FOX <--
            }
        }
    }

    internal fun onObserverEvent(property: String, value: MPVNode) {
        if (player.isExiting) return
    }

    internal fun event(eventId: Int, data: MPVNode) {
        if (player.isExiting) return
        when (eventId) {
            MPV.mpvEvent.MPV_EVENT_FILE_LOADED -> {
                viewModel.viewModelScope.launchIO { fileLoaded() }
            }

            MPV.mpvEvent.MPV_EVENT_SEEK -> viewModel.isLoading.update { true }

            // FOX --> video output was recreated (decoder switch, hwdec fallback, surface change)
            MPV.mpvEvent.MPV_EVENT_VIDEO_RECONFIG -> {
                scheduleSubtitleRestore("video-reconfig")
                updateSubtitlePlacement()
            }

            MPV.mpvEvent.MPV_EVENT_PLAYBACK_RESTART -> player.isExiting = false

            // FOX --> name the failure when the file ends with an error, like Anikku v0.2.1
            MPV.mpvEvent.MPV_EVENT_END_FILE -> {
                val errorNode = data.asMap()?.get("file_error")
                if (errorNode == null) {
                    playerObserver.clearFailureDetails()
                    return
                }
                var errorMessage = errorNode.asString() ?: "Error: File ended"

                // FOX --> add the real mpv/ffmpeg cause (for example a TLS certificate error)
                // with the same line selection as the download notification
                val reason = playerObserver.failureReason()
                if (!reason.isNullOrEmpty() && !errorMessage.contains(reason, ignoreCase = true)) {
                    errorMessage += ": $reason"
                }
                // FOX <--

                val httpError = playerObserver.httpError
                if (!httpError.isNullOrEmpty() && !errorMessage.contains(httpError, ignoreCase = true)) {
                    errorMessage += ": $httpError"
                }
                playerObserver.clearFailureDetails()

                // FOX --> a failed load must stop the loading spinner, or it spins forever
                viewModel.isLoading.update { false }
                viewModel.updateIsLoadingEpisode(false)
                viewModel.isLoadingTracks.update { false }
                // FOX <--

                logcat(LogPriority.ERROR) { errorMessage }
                showToast(errorMessage)
            }
            // FOX <--
        }
    }

    // FOX --> a track URL that mpv cannot open (for example a failed subtitle download)
    fun onTrackLoadedFailure(url: String) {
        val video = viewModel.currentVideo.value
        val isAudio = video?.audioTracks?.any { it.url == url } == true
        runOnUiThread {
            if (isAudio) {
                toast(
                    FXMR.strings.player_audio_open_failed,
                )
            } else {
                toast(FXMR.strings.player_subtitle_open_failed)
            }
        }
    }
    // FOX <--

    fun createPipParams(): PictureInPictureParams {
        val builder = PictureInPictureParams.Builder()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val anime = viewModel.currentAnime.value
            val episode = viewModel.currentEpisode.value

            if (anime != null && episode != null) {
                builder.setTitle(anime.title).setSubtitle(episode.name)
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val autoEnter = playerPreferences.pipOnExit().get()
            // FOX --> use the cached pause state, not an mpv read on main
            val paused = viewModel.paused.value
            builder.setAutoEnterEnabled(!paused && autoEnter)
            builder.setSeamlessResizeEnabled(!paused && autoEnter)
            // FOX <--
        }
        builder.setActions(
            createPipActions(
                context = this,
                isPaused = viewModel.paused.value,
                replaceWithPrevious = playerPreferences.pipReplaceWithPrevious().get(),
                playlistCount = viewModel.currentPlaylist.value.size,
                playlistPosition = viewModel.getCurrentEpisodeIndex(),
            ),
        )
        builder.setSourceRectHint(pipRect)
        // FOX --> the aspect comes from the last video-params events, not from mpv reads on main;
        // an unknown value keeps the default aspect instead of crashing
        val height = pipVideoHeight
        val aspect = pipVideoAspect
        if (height > 0 && aspect != null) {
            val videoAspect = when {
                aspect < 0.001 -> 0.0
                pipVideoRotation % 180 == 90 -> 1.0 / aspect
                else -> aspect
            }
            if (videoAspect > 0.0) {
                val width = height * videoAspect
                val rational = Rational(height, width.toInt()).toFloat()
                if (rational in 0.42..2.38) builder.setAspectRatio(Rational(width.toInt(), height))
            }
        }
        // FOX <--
        return builder.build()
    }

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        // FOX --> Discord Rich Presence: keep the episode while the picture-in-picture window plays
        DiscordRPCService.playerInPip = isInPictureInPictureMode
        // FOX <--
        if (!isInPictureInPictureMode) {
            pipReceiver?.let {
                unregisterReceiver(pipReceiver)
                pipReceiver = null
            }
        } else {
            setPictureInPictureParams(createPipParams())
            viewModel.hideControls()
            viewModel.hideSeekBar()
            viewModel.isBrightnessSliderShown.update { false }
            viewModel.isVolumeSliderShown.update { false }
            viewModel.sheetShown.update { Sheets.None }
            pipReceiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) {
                    if (intent == null || intent.action != PIP_INTENTS_FILTER) return
                    when (intent.getIntExtra(PIP_INTENT_ACTION, 0)) {
                        PIP_PAUSE -> viewModel.pause()
                        PIP_PLAY -> viewModel.unpause()
                        PIP_NEXT -> viewModel.changeEpisode(false)
                        PIP_PREVIOUS -> viewModel.changeEpisode(true)
                        PIP_SKIP -> viewModel.seekBy(10)
                    }
                    setPictureInPictureParams(createPipParams())
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(pipReceiver, IntentFilter(PIP_INTENTS_FILTER), RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(pipReceiver, IntentFilter(PIP_INTENTS_FILTER))
            }
        }

        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
    }

    private fun setupPlayerOrientation() {
        if (player.isExiting) return
        // FOX --> Reverse landscape now uses the landscape flag, not the reverse portrait flag
        val orientation = playerPreferences.defaultPlayerOrientationType().get()
        requestedOrientation = if (orientation == PlayerOrientation.Video) {
            if ((player.getVideoOutAspect() ?: 0.0) > 1.0) {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            } else {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            }
        } else {
            orientation.toActivityOrientation()
        }
        // FOX <--
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP -> {
                viewModel.changeVolumeBy(1)
                viewModel.displayVolumeSlider()
            }

            KeyEvent.KEYCODE_VOLUME_DOWN -> {
                viewModel.changeVolumeBy(-1)
                viewModel.displayVolumeSlider()
            }

            KeyEvent.KEYCODE_DPAD_LEFT -> viewModel.handleLeftDoubleTap()

            KeyEvent.KEYCODE_DPAD_RIGHT -> viewModel.handleRightDoubleTap()

            KeyEvent.KEYCODE_SPACE -> viewModel.pauseUnpause()

            KeyEvent.KEYCODE_MEDIA_STOP -> finishAndRemoveTask()

            KeyEvent.KEYCODE_MEDIA_REWIND -> viewModel.handleLeftDoubleTap()

            KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> viewModel.handleRightDoubleTap()

            // other keys should be bound by the user in input.conf ig
            else -> {
                event?.let { player.onKey(it) }
                super.onKeyDown(keyCode, event)
            }
        }
        return true
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        if (player.onKey(event!!)) return true
        return super.onKeyUp(keyCode, event)
    }

    private fun setupMediaSession() {
        val previousAction = gesturePreferences.mediaPreviousGesture().get()
        val playAction = gesturePreferences.mediaPlayPauseGesture().get()
        val nextAction = gesturePreferences.mediaNextGesture().get()

        mediaSession = MediaSession(this, "PlayerActivity").apply {
            setCallback(
                object : MediaSession.Callback() {
                    override fun onPlay() {
                        when (playAction) {
                            SingleActionGesture.None -> {}

                            SingleActionGesture.Seek -> {}

                            SingleActionGesture.PlayPause -> {
                                super.onPlay()
                                viewModel.unpause()
                                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                            }

                            SingleActionGesture.Custom -> {
                                mpv.command(arrayOf("keypress", CustomKeyCodes.MediaPlay.keyCode))
                            }

                            SingleActionGesture.Switch -> {}
                        }
                    }

                    override fun onPause() {
                        when (playAction) {
                            SingleActionGesture.None -> {}

                            SingleActionGesture.Seek -> {}

                            SingleActionGesture.PlayPause -> {
                                super.onPause()
                                viewModel.pause()
                                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                            }

                            SingleActionGesture.Custom -> {
                                mpv.command(arrayOf("keypress", CustomKeyCodes.MediaPlay.keyCode))
                            }

                            SingleActionGesture.Switch -> {}
                        }
                    }

                    override fun onSkipToPrevious() {
                        when (previousAction) {
                            SingleActionGesture.None -> {}

                            SingleActionGesture.Seek -> {
                                viewModel.leftSeek()
                            }

                            SingleActionGesture.PlayPause -> {
                                viewModel.pauseUnpause()
                            }

                            SingleActionGesture.Custom -> {
                                mpv.command(arrayOf("keypress", CustomKeyCodes.MediaPrevious.keyCode))
                            }

                            SingleActionGesture.Switch -> viewModel.changeEpisode(true)
                        }
                    }

                    override fun onSkipToNext() {
                        when (nextAction) {
                            SingleActionGesture.None -> {}

                            SingleActionGesture.Seek -> {
                                viewModel.rightSeek()
                            }

                            SingleActionGesture.PlayPause -> {
                                viewModel.pauseUnpause()
                            }

                            SingleActionGesture.Custom -> {
                                mpv.command(arrayOf("keypress", CustomKeyCodes.MediaNext.keyCode))
                            }

                            SingleActionGesture.Switch -> viewModel.changeEpisode(false)
                        }
                    }

                    override fun onStop() {
                        super.onStop()
                        isActive = false
                        this@PlayerActivity.onStop()
                    }
                },
            )
            setPlaybackState(
                PlaybackState.Builder()
                    .setActions(
                        PlaybackState.ACTION_PLAY or
                            PlaybackState.ACTION_PAUSE or
                            PlaybackState.ACTION_STOP or
                            PlaybackState.ACTION_SKIP_TO_PREVIOUS or
                            PlaybackState.ACTION_SKIP_TO_NEXT,
                    )
                    .build(),
            )
            isActive = true
        }

        val filter = IntentFilter().apply { addAction(AudioManager.ACTION_AUDIO_BECOMING_NOISY) }
        registerReceiver(noisyReceiver, filter)
        noisyReceiver.initialized = true
    }

    // ==== END MPVKT ====

    override fun onSaveInstanceState(outState: Bundle) {
        if (!isChangingConfigurations) {
            viewModel.onSaveInstanceStateNonConfigurationChange()
        }
        super.onSaveInstanceState(outState)
    }

    /**
     * Switches to the episode based on [episodeId],
     * @param episodeId id of the episode to switch the player to
     * @param autoPlay whether the episode is switching due to auto play
     */
    internal fun changeEpisode(episodeId: Long?, autoPlay: Boolean = false) {
        viewModel.sheetShown.update { _ -> Sheets.None }
        viewModel.panelShown.update { _ -> Panels.None }
        // FOX --> pause the phone player only; the hoster and quality lists stay until the new
        // episode loaded, so a failed switch keeps the old episode's servers and qualities
        viewModel.pauseLocal()
        // FOX <--
        viewModel.isLoading.update { _ -> true }

        lifecycleScope.launch {
            viewModel.updateIsLoadingEpisode(true)
            viewModel.updateIsLoadingHosters(true)
            viewModel.cancelHosterVideoLinksJob()

            val pipEpisodeToasts = playerPreferences.pipEpisodeToasts().get()
            val outcome = viewModel.loadEpisode(episodeId)

            viewModel.updateIsLoadingHosters(false)

            when (outcome) {
                is PlayerViewModel.EpisodeLoadOutcome.NotFound -> {
                    if (viewModel.currentAnime.value != null && !autoPlay) {
                        launchUI { toast(AYMR.strings.no_next_episode) }
                    }
                    viewModel.isLoading.update { _ -> false }
                }

                is PlayerViewModel.EpisodeLoadOutcome.Failed -> {
                    // FOX --> a failed switch keeps the old episode, its hoster list and its quality
                    // list, and shows the real error (also with auto play)
                    val error = outcome.error
                    logcat(LogPriority.ERROR, error) { "Episode switch failed" }
                    viewModel.isLoading.update { _ -> false }
                    if (error is PlayerViewModel.ExceptionWithStringResource) {
                        launchUI { toast(error.stringResource) }
                    } else {
                        val text = error.message
                        launchUI {
                            if (text != null) toast(text) else toast(MR.strings.unknown_error)
                        }
                    }
                    // FOX <--
                }

                is PlayerViewModel.EpisodeLoadOutcome.Loaded -> {
                    val switchMethod = outcome.result
                    // FOX --> clear the old lists only now, after the new episode loaded
                    viewModel.resetState()
                    // FOX <--
                    if (switchMethod.hosterList != null) {
                        when {
                            switchMethod.hosterList.isEmpty() -> setInitialEpisodeError(
                                PlayerViewModel.ExceptionWithStringResource(
                                    "Hoster list is empty",
                                    AYMR.strings.no_hosters,
                                ),
                            )

                            else -> {
                                // FOX --> keep the server and quality picked in the previous episode
                                val savedQuality = viewModel.savedQualityFor(switchMethod.hosterList)
                                viewModel.loadHosters(
                                    source = switchMethod.source,
                                    hosterList = switchMethod.hosterList,
                                    hosterIndex = savedQuality.first,
                                    videoIndex = savedQuality.second,
                                )
                                // FOX <--
                            }
                        }
                    } else {
                        logcat(LogPriority.ERROR) { "Error getting links" }
                    }

                    if (isInPictureInPictureMode && pipEpisodeToasts) {
                        launchUI { toast(switchMethod.episodeTitle) }
                    }
                }
            }
        }

        viewModel.updateHasPreviousEpisode(
            viewModel.getCurrentEpisodeIndex() != 0,
        )
        viewModel.updateHasNextEpisode(
            viewModel.getCurrentEpisodeIndex() != viewModel.currentPlaylist.value.size - 1,
        )
    }

    fun setVideo(video: Video?, position: Long? = null) {
        if (player.isExiting) return
        if (video == null) return
        // FOX --> mpv is created on the mpv thread; the load is queued and sent when it is ready
        // FOX <--
        // FOX --> every load gets a number; a newer load cancels older requests before they
        // reach mpv, so the last one always wins on a quick episode or server switch
        val generation = loadFileSequence.incrementAndGet()
        // FOX <--
        httpServer?.stop()
        httpServer = null

        setHttpOptions(video)

        if (viewModel.isLoadingEpisode.value) {
            viewModel.currentEpisode.value?.let { episode ->
                val preservePos = playerPreferences.preserveWatchingPosition().get()
                val resumePosition = position
                    ?: if (episode.seen && !preservePos) {
                        0L
                    } else {
                        episode.last_second_seen
                    }
                mpv.command(arrayOf("set", "start", "${resumePosition / 1000F}"))
            }
        } else {
            player.timePos?.let {
                mpv.whenInitialized { command(arrayOf("set", "start", "$it")) }
            }
        }

        val videoOptions = video.mpvArgs.joinToString(",") { (option, value) ->
            "$option=\"$value\""
        }

        // FOX --> torrent links always go through the bundled torrent server, like Anikku
        val isTorrentVideo = video.videoUrl.startsWith(torrentServerApi.hostUrl) ||
            video.videoUrl.startsWith("magnet") ||
            video.videoUrl.endsWith("torrent")
        if (isTorrentVideo) {
            // FOX --> tie the load work to the activity, so it stops when the player closes
            lifecycleScope.launchIO {
                TorrentServerService.start()
                try {
                    torrentLinkHandler(video.videoUrl, video.videoTitle, videoOptions, generation)
                } catch (e: Exception) {
                    // Without a message the episode would keep loading forever
                    if (generation == loadFileSequence.get()) {
                        logcat(LogPriority.ERROR, e) { "Failed to load torrent" }
                        launchUI { toast(e.message ?: e.toString()) }
                    }
                }
            }
        } else {
            // FOX <--
            lifecycleScope.launchIO {
                if (generation != loadFileSequence.get()) return@launchIO
                val httpSource = viewModel.currentSource.value as? AnimeHttpSource
                var videoUrl: String = video.videoUrl
                if (video.usesHttpServer() && httpSource != null) {
                    val server = try {
                        httpSource.createHttpServer()
                    } catch (e: Exception) {
                        logcat(LogPriority.ERROR, e) { "Failed to start http server" }
                        launchUI {
                            toast(AYMR.strings.http_server_start_failure)
                        }
                        return@launchIO
                    }
                    // FOX --> a newer load started while this one prepared its server
                    if (generation != loadFileSequence.get()) {
                        server?.stop()
                        return@launchIO
                    }
                    val port = try {
                        httpServer = server
                        server?.start()
                        server?.listeningPort ?: 0
                    } catch (e: Exception) {
                        logcat(LogPriority.ERROR, e) { "Failed to start http server" }
                        launchUI {
                            toast(AYMR.strings.http_server_start_failure)
                        }
                        return@launchIO
                    }
                    // FOX <--

                    val newVideo = video.copyHttpServer(port)
                    videoUrl = newVideo.videoUrl
                    viewModel.updateVideo(newVideo)
                }

                loadFile(parseVideoUrl(videoUrl) ?: videoUrl, videoOptions, generation)
            }
        }
    }

    // FOX --> mpv can create the video output (vo_mediacodec_embed, gpu) only after the
    // SurfaceView has attached its surface to mpv. A loadfile sent earlier asserts
    // "WinID != 0". Queue the latest loadfile and send it right after surfaceCreated.
    // Two loads can race (quick episode switch, server pick). Each load has a request number:
    // the newest number wins, older requests are dropped before they reach mpv, and a loadfile
    // that was already sent is replaced cleanly by the newer "loadfile ... replace" command.
    private data class PendingLoadFile(val generation: Long, val url: String, val videoOptions: String)

    private val loadFileLock = Any()
    private var pendingLoadFile: PendingLoadFile? = null
    private var loadRetryScheduled = false
    private var mpvFailureShown = false

    private fun loadFile(url: String, videoOptions: String, generation: Long) {
        runOnUiThread {
            synchronized(loadFileLock) {
                if (isFinishing || isDestroyed) return@runOnUiThread
                if (generation != loadFileSequence.get()) {
                    logcat(LogPriority.INFO) { "Drop an old file load request" }
                    return@runOnUiThread
                }
                if (player.isExiting || !player.isSurfaceReady) {
                    // keep the newest request; it runs when the surface is ready or on resume
                    pendingLoadFile = PendingLoadFile(generation, url, videoOptions)
                    logcat(LogPriority.INFO) { "Surface not ready, queue the file load" }
                    return@runOnUiThread
                }
                pendingLoadFile = null
                sendLoadFile(url, videoOptions, generation)
            }
        }
    }

    private fun flushPendingLoadFile() {
        runOnUiThread {
            synchronized(loadFileLock) {
                val pending = pendingLoadFile ?: return@runOnUiThread
                if (player.isExiting || !player.isSurfaceReady) return@runOnUiThread
                pendingLoadFile = null
                if (pending.generation != loadFileSequence.get()) return@runOnUiThread
                sendLoadFile(pending.url, pending.videoOptions, pending.generation)
                logcat(LogPriority.INFO) { "Surface ready, sent the queued file load" }
            }
        }
    }

    private fun sendLoadFile(url: String, videoOptions: String, generation: Long) {
        if (player.isExiting || isFinishing || isDestroyed) return
        val m = mpv.ifInitialized()
        if (m == null) {
            // FOX --> mpv is created asynchronously on the mpv thread: keep the load queued until
            // the handle is ready instead of dropping it after 40 tries (black screen); only a
            // failed creation stops the retries
            if (mpv.hasFailed) {
                pendingLoadFile = null
                logcat(LogPriority.ERROR) { "mpv could not be created, file load stopped" }
                // FOX --> a silent creation failure left a black player with no message
                if (!mpvFailureShown) {
                    mpvFailureShown = true
                    showToast(stringResource(AYMR.strings.player_hoster_failed))
                }
                return
                // FOX <--
            }
            pendingLoadFile = PendingLoadFile(generation, url, videoOptions)
            if (!loadRetryScheduled) {
                loadRetryScheduled = true
                mainHandler.postDelayed(
                    {
                        loadRetryScheduled = false
                        flushPendingLoadFile()
                    },
                    LOAD_RETRY_DELAY_MS,
                )
            }
            return
            // FOX <--
        }
        playerObserver.clearFailureDetails()
        m.command(arrayOf("loadfile", url, "replace", "0", videoOptions))
    }
    // FOX <--

    /**
     * Called from the presenter if the initial load couldn't load the videos of the episode. In
     * this case the activity is closed and a toast is shown to the user.
     */
    internal fun setInitialEpisodeError(error: Throwable) {
        if (error is PlayerViewModel.ExceptionWithStringResource) {
            toast(error.stringResource)
        } else {
            // FOX --> an error with no text must still show a message
            val text = error.message
            if (text != null) toast(text) else toast(MR.strings.unknown_error)
            // FOX <--
        }
        logcat(LogPriority.ERROR, error)
        finish()
    }

    private suspend fun torrentLinkHandler(
        videoUrl: String,
        title: String,
        videoOptions: String,
        generation: Long,
    ) {
        // FOX --> 0-based file index, as in the magnet "index" from torrent extensions (Torrentio
        // fileIdx, e.g. 0 for the first file). getTorrentPlayLink adds 1 for the torrent server.
        var fileIndex = 0
        // FOX <--

        // check if link is from localSource
        if (videoUrl.startsWith("content://")) {
            val videoInputStream = applicationContext.contentResolver.openInputStream(videoUrl.toUri())
            val torrent = torrentServerApi.uploadTorrent(videoInputStream!!, title, false)
            val torrentUrl = torrentServerUtils.getTorrentPlayLink(torrent, 0)

            loadFile(torrentUrl, videoOptions, generation)
            return
        }

        // check if link is from magnet, in that check if index is present
        if (videoUrl.startsWith("magnet")) {
            if (videoUrl.contains("index=")) {
                fileIndex = try {
                    videoUrl.substringAfter("index=").substringBefore("&").toInt()
                } catch (_: NumberFormatException) {
                    0
                }
            }
        }

        val currentTorrent = torrentServerApi.addTorrent(videoUrl, title, "", "", false)
        val videoTorrentUrl = torrentServerUtils.getTorrentPlayLink(currentTorrent, fileIndex)

        loadFile(videoTorrentUrl, videoOptions, generation)
    }

    fun parseVideoUrl(videoUrl: String?): String? {
        return videoUrl?.toUri()?.resolveUri(this)
            ?: videoUrl
    }

    fun setHttpOptions(video: Video) {
        if (viewModel.isEpisodeOnline() != true) return
        val source = viewModel.currentSource.value as? AnimeHttpSource ?: return

        val headers = (video.headers ?: source.headers)
            .toMultimap()
            .mapValues { it.value.firstOrNull() ?: "" }
            .toMutableMap()

        val httpHeaderString = headers.map {
            it.key + ": " + it.value.replace(",", "\\,")
        }.joinToString(",")

        mpv.setOptionString("http-header-fields", httpHeaderString)

        // need to fix the cache
        // mpv.setOptionString("cache-on-disk", "yes")
        // val cacheDir = File(applicationContext.filesDir, "media").path
        // mpv.setOptionString("cache-dir", cacheDir)
    }

    /**
     * Called from the presenter when a screenshot is ready to be shared. It shows Android's
     * default sharing tool.
     */
    private fun onShareImageResult(uri: Uri, seconds: String) {
        val anime = viewModel.currentAnime.value ?: return
        val episode = viewModel.currentEpisode.value ?: return

        val intent = uri.toShareIntent(
            context = applicationContext,
            message = stringResource(AYMR.strings.share_screenshot_info, anime.title, episode.name, seconds),
        )
        startActivity(Intent.createChooser(intent, stringResource(MR.strings.action_share)))
    }

    /**
     * Called from the presenter when a screenshot is saved or fails. It shows a message
     * or logs the event depending on the [result].
     */
    private fun onSaveImageResult(result: PlayerViewModel.SaveImageResult) {
        when (result) {
            is PlayerViewModel.SaveImageResult.Success -> {
                toast(MR.strings.picture_saved)
            }

            is PlayerViewModel.SaveImageResult.Error -> {
                logcat(LogPriority.ERROR, result.error)
            }
        }
    }

    /**
     * Called from the presenter when a screenshot is set as art or fails.
     * It shows a different message depending on the [result].
     */
    private fun onSetAsArtResult(result: SetAsArt, artType: ArtType) {
        toast(
            when (result) {
                SetAsArt.Success ->
                    when (artType) {
                        ArtType.Cover -> MR.strings.cover_updated
                        ArtType.Background -> AYMR.strings.background_updated
                        ArtType.Thumbnail -> AYMR.strings.thumbnail_updated
                    }

                SetAsArt.AddToLibraryFirst -> MR.strings.notification_first_add_to_library

                SetAsArt.Error -> MR.strings.notification_cover_update_failed
            },
        )
    }

    // TODO: exception java.util.ConcurrentModificationException:
    //  UPDATE: MAY HAVE BEEN FIXED
    // at java.lang.Object java.util.ArrayList$Itr.next() (ArrayList.java:860)
    // at void eu.kanade.tachiyomi.ui.player.PlayerActivity.fileLoaded() (PlayerActivity.kt:1874)
    // at void eu.kanade.tachiyomi.ui.player.PlayerActivity.event(int) (PlayerActivity.kt:1566)
    // at void is.xyz.mpv.mpv.event(int) (mpv.java:86)
    private fun fileLoaded() {
        if (player.isExiting || mpv.ifInitialized() == null) return
        // FOX --> mpv is used on the main thread only (the aniSkip request below stays on IO)
        runOnUiThread {
            if (player.isExiting || mpv.ifInitialized() == null) return@runOnUiThread
            setMpvOptions()
            setMpvMediaTitle()
            setupPlayerOrientation()
            setupChapters()
            setupTracks()
            updateSubtitlePlacement()
        }
        // FOX <--

        // aniSkip stuff
        viewModel.waitingSkipIntro = playerPreferences.waitingTimeIntroSkip().get()
        runBlocking {
            if (
                viewModel.introSkipEnabled &&
                playerPreferences.aniSkipEnabled().get() &&
                !(playerPreferences.disableAniSkipOnChapters().get() && viewModel.chapters.value.isNotEmpty())
            ) {
                viewModel.aniSkipResponse(player.duration)?.let {
                    viewModel.updateChapters(
                        ChapterUtils.mergeChapters(
                            currentChapters = viewModel.chapters.value,
                            stamps = it,
                            duration = player.duration,
                        ),
                    )
                    viewModel.setChapter(viewModel.pos.value)
                }
            }
        }
    }

    private fun setMpvOptions() {
        if (player.isExiting || mpv.ifInitialized() == null) return
        val video = viewModel.currentVideo.value ?: return

        // Only check for `MPV_ARGS_TAG` on downloaded videos
        if (listOf("file", "content", "data").none { video.videoUrl.startsWith(it) }) {
            return
        }

        try {
            val metadata = Json.decodeFromString<Map<String, String>>(
                mpv.getPropertyString("metadata") ?: "{}",
            )

            val opts = metadata[Video.MPV_ARGS_TAG]
                ?.split(";")
                ?.map { it.split("=", limit = 2) }
                ?: return

            opts.forEach { (option, value) ->
                mpv.setPropertyString(option, value)
            }
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e) { "Failed to read video metadata" }
        }
    }

    private fun setupTracks() {
        if (player.isExiting) return
        viewModel.isLoadingTracks.update { _ -> true }

        val audioTracks = viewModel.currentVideo.value?.audioTracks?.takeIf { it.isNotEmpty() }
        val subtitleTracks = viewModel.currentVideo.value?.subtitleTracks?.takeIf { it.isNotEmpty() }

        // If no external audio or subtitle tracks are present, loadTracks() won't be
        // called and we need to call onFinishLoadingTracks() manually
        if (audioTracks == null && subtitleTracks == null) {
            viewModel.onFinishLoadingTracks()
            return
        }

        audioTracks?.forEach { audio ->
            executeMPVCommand(arrayOf("audio-add", audio.url, "auto", audio.lang, audio.lang))
        }
        subtitleTracks?.forEach { sub ->
            executeMPVCommand(arrayOf("sub-add", sub.url, "auto", sub.lang, sub.lang))
        }

        viewModel.isLoadingTracks.update { _ -> false }
    }

    private fun setupChapters() {
        if (player.isExiting) return

        val timestamps = viewModel.currentVideo.value?.timestamps?.takeIf { it.isNotEmpty() }
            ?.map { timestamp ->
                if (timestamp.name.isEmpty() && timestamp.type != ChapterType.Other) {
                    timestamp.copy(
                        name = timestamp.type.getStringRes()?.let(::stringResource) ?: "",
                    )
                } else {
                    timestamp
                }
            }
            ?: return

        viewModel.updateChapters(
            ChapterUtils.mergeChapters(
                currentChapters = viewModel.chapters.value,
                stamps = timestamps,
                duration = player.duration,
            ),
        )
        viewModel.setChapter(viewModel.pos.value)
    }

    private fun setMpvMediaTitle() {
        if (player.isExiting || mpv.ifInitialized() == null) return
        val anime = viewModel.currentAnime.value ?: return
        val episode = viewModel.currentEpisode.value ?: return

        // Write to mpv table
        mpv.setPropertyString("user-data/current-anime/episode-title", episode.name)

        val epNumber = episode.episode_number.let { number ->
            if (ceil(number) == floor(number)) number.toInt() else number
        }.toString().padStart(2, '0')

        val title = stringResource(
            AYMR.strings.mpv_media_title,
            anime.title,
            epNumber,
            episode.name,
        )

        mpv.setPropertyString("force-media-title", title)
    }

    private fun endFile(eofReached: Boolean) {
        if (eofReached && playerPreferences.autoplayEnabled().get()) {
            viewModel.changeEpisode(previous = false, autoPlay = true)
        }
    }
}
