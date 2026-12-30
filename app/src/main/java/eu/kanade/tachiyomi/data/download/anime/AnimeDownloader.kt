package eu.kanade.tachiyomi.data.download.anime

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.core.net.toUri
import aniyomi.core.common.torrent.TorrentServerApi
import aniyomi.core.common.torrent.TorrentServerUtils
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.FFmpegKitConfig
import com.arthenica.ffmpegkit.FFprobeKit
import com.arthenica.ffmpegkit.FFprobeSession
import com.arthenica.ffmpegkit.Level
import com.arthenica.ffmpegkit.LogCallback
import com.arthenica.ffmpegkit.LogRedirectionStrategy
import com.arthenica.ffmpegkit.StatisticsCallback
import com.hippo.unifile.UniFile
import eu.kanade.tachiyomi.animesource.UnmeteredSource
import eu.kanade.tachiyomi.animesource.model.HttpServer
import eu.kanade.tachiyomi.animesource.model.Track
import eu.kanade.tachiyomi.animesource.model.Video
import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource
import eu.kanade.tachiyomi.data.download.anime.model.AnimeDownload
import eu.kanade.tachiyomi.data.download.downloadIncompleteMessage
import eu.kanade.tachiyomi.data.download.isAnimeDownloadComplete
import eu.kanade.tachiyomi.data.download.isLowDiskSpace
import eu.kanade.tachiyomi.data.download.parseProbeDuration
import eu.kanade.tachiyomi.data.download.requireDownloadComplete
import eu.kanade.tachiyomi.data.download.requireDownloadDirectory
import eu.kanade.tachiyomi.data.download.requireDownloadRenamed
import eu.kanade.tachiyomi.data.download.selectActiveDownloads
import eu.kanade.tachiyomi.data.download.sessionFailureReason
import eu.kanade.tachiyomi.data.library.anime.AnimeLibraryUpdateNotifier
import eu.kanade.tachiyomi.data.notification.NotificationHandler
import eu.kanade.tachiyomi.data.torrent.service.TorrentServerService
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.network.await
import eu.kanade.tachiyomi.ui.main.MainActivity
import eu.kanade.tachiyomi.ui.player.loader.EpisodeLoader
import eu.kanade.tachiyomi.ui.player.loader.HosterLoader
import eu.kanade.tachiyomi.ui.player.loader.TrackFilter
import eu.kanade.tachiyomi.util.storage.DiskUtil
import eu.kanade.tachiyomi.util.storage.toFFmpegString
import eu.kanade.tachiyomi.util.system.copyToClipboard
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.suspendCancellableCoroutine
import logcat.LogPriority
import okhttp3.Headers
import okhttp3.OkHttpClient
import okhttp3.Request
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.storage.extension
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.lang.withUIContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.download.service.DownloadPreferences
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.items.episode.model.Episode
import tachiyomi.domain.source.anime.service.AnimeSourceManager
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.i18n.aniyomi.download_insufficient_space
import tachiyomi.i18n.aniyomi.download_queue_size_warning
import tachiyomi.i18n.aniyomi.video_list_empty_error
import tachiyomi.i18n.download_notifier_unknown_error
import tachiyomi.i18n.invalid_location
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import uy.kohesive.injekt.injectLazy
import java.io.File
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * This class is the one in charge of downloading episodes.
 *
 * Its queue contains the list of episodes to download. In order to download them, the downloader
 * subscription must be running and the list of episodes must be sent to them by [downloaderJob].
 *
 * The queue manipulation must be done in one thread (currently the main thread) to avoid unexpected
 * behavior, but it's safe to read it from multiple threads.
 */
class AnimeDownloader(
    private val context: Context,
    private val provider: AnimeDownloadProvider,
    private val cache: AnimeDownloadCache,
    private val sourceManager: AnimeSourceManager = Injekt.get(),
    private val torrentServerApi: TorrentServerApi = Injekt.get(),
    private val torrentServerUtils: TorrentServerUtils = Injekt.get(),
) {
    /**
     * Store for persisting downloads across restarts.
     */
    private val store = AnimeDownloadStore(context)

    /**
     * Queue where active downloads are kept.
     */
    private val _queueState = MutableStateFlow<List<AnimeDownload>>(emptyList())
    val queueState = _queueState.asStateFlow()

    /**
     * Notifier for the downloader state and progress.
     */
    private val notifier by lazy { AnimeDownloadNotifier(context) }

    /**
     * Coroutine scope used for download job scheduling
     */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * Job object for download queue management
     */
    private var downloaderJob: Job? = null

    // Bumped when a retried download must be picked up by the running queue.
    private val queueWake = MutableStateFlow(0)

    /**
     * Whether the downloader is paused
     */
    @Volatile
    var isPaused: Boolean = false

    /**
     * Preference for user's choice of external downloader
     */
    private val preferences: DownloadPreferences by injectLazy()

    /**
     * Whether the downloader is running.
     */
    val isRunning: Boolean
        get() = downloaderJob?.isActive ?: false

    // FOX --> skip broken tracks
    private val networkService: NetworkHelper by injectLazy()
    private val client: OkHttpClient
        get() = networkService.client
    // FOX <--

    // FOX --> FFmpegKitNext uses OpenSSL, which finds no Android CA store; use the bundled CA bundle
    private val caFile by lazy { prepareCaFile() }

    // FFmpeg 9.1 HLS rejects segments whose content type does not match their extension
    // (KickAssAnime serves MPEG-TS segments named .jpg)
    private fun hlsInputOptions(url: String): List<String> {
        if (!isHlsUrl(url)) return emptyList()
        return listOf("-extension_picky", "0")
    }

    // ca_file is a TLS option; an http input (including the local HLS proxy) rejects it
    private fun caOptionFor(caOption: String?, url: String): String? {
        return caOption?.takeIf { url.startsWith("https", ignoreCase = true) }
    }

    private fun isHlsUrl(url: String): Boolean {
        val path = url.substringBefore('?').lowercase()
        return path.endsWith(".m3u8") || path.endsWith(".m3u")
    }

    private fun prepareCaFile(): String? {
        val target = File(context.filesDir, "cacert.pem")
        val path = if (target.length() > 0L) {
            target.absolutePath
        } else {
            try {
                val tempFile = File(context.filesDir, "cacert.pem.tmp")
                context.assets.open("cacert.pem").use { input ->
                    tempFile.outputStream().use { output -> input.copyTo(output) }
                }
                if (tempFile.renameTo(target)) target.absolutePath else tempFile.absolutePath
            } catch (e: IOException) {
                logcat(LogPriority.WARN, e) { "Could not prepare CA bundle for ffmpeg" }
                return null
            }
        }
        return path
    }
    // FOX <--

    // FOX --> keep the restore job, so a restarted download job waits for the saved queue
    private val restoreJob = scope.launch {
        val episodes = async { store.restore() }
        addAllToQueue(episodes.await())
    }

    suspend fun awaitRestore() {
        restoreJob.join()
    }
    // FOX <--

    /**
     * Starts the downloader. It doesn't do anything if it's already running or there isn't anything
     * to download.
     *
     * @return true if the downloader is started, false otherwise.
     */
    fun start(): Boolean {
        if (queueState.value.isEmpty()) {
            return false
        }

        val pending = queueState.value.filter { it.status != AnimeDownload.State.DOWNLOADED }
        if (pending.isEmpty()) {
            return false
        }

        isPaused = false

        if (isRunning) {
            // FOX --> only failed downloads go back to the queue; running downloads keep their state
            val failed = pending.filter { it.status == AnimeDownload.State.ERROR }
            if (failed.isEmpty()) {
                return true
            }
            failed.forEach { it.status = AnimeDownload.State.QUEUE }
            queueWake.update { it + 1 }
            // FOX <--
        } else {
            pending.forEach { if (it.status != AnimeDownload.State.QUEUE) it.status = AnimeDownload.State.QUEUE }
            launchDownloaderJob()
        }

        return true
    }

    /**
     * Stops the downloader.
     */
    fun stop(reason: String? = null) {
        // FOX --> mark stopped items first, so their temp folders are cleaned on cancel
        queueState.value
            .filter { it.status == AnimeDownload.State.DOWNLOADING }
            .forEach { it.status = AnimeDownload.State.ERROR }
        cancelDownloaderJob()
        // FOX <--

        if (reason != null) {
            // FOX --> dismiss the progress notification and clear the pause state on a network stop
            notifier.dismissProgress()
            notifier.onWarning(reason)
            isPaused = false
            return
            // FOX <--
        }

        if (isPaused && queueState.value.isNotEmpty()) {
            notifier.onPaused()
        } else {
            notifier.onComplete()
        }

        isPaused = false

        AnimeDownloadJob.stop(context)
    }

    /**
     * Pauses the downloader
     */
    fun pause() {
        // FOX --> set QUEUE before cancel, so pause keeps the temp folder for resume
        queueState.value
            .filter { it.status == AnimeDownload.State.DOWNLOADING }
            .forEach { it.status = AnimeDownload.State.QUEUE }
        isPaused = true
        cancelDownloaderJob()
        // FOX <--
    }

    /**
     * Removes everything from the queue.
     */
    fun clearQueue() {
        // FOX --> mark NOT_DOWNLOADED first, so cancelled items clean their temp folders
        internalClearQueue()
        cancelDownloaderJob()
        // FOX <--
        notifier.dismissProgress()
    }

    /**
     * Prepares the jobs to start downloading.
     */
    private fun launchDownloaderJob() {
        if (isRunning) return

        downloaderJob = scope.launch {
            val activeDownloadsFlow = combine(queueState, queueWake) { queue, _ -> queue }.transformLatest { queue ->
                while (true) {
                    val activeDownloads = selectActiveDownloads(
                        downloads = queue,
                        // FOX --> use the Parallel downloads setting (1 to 5), it was never read
                        maxParallelSources = preferences.numberOfDownloads().get(),
                        // FOX <--
                        sourceOf = AnimeDownload::source,
                        // Ignore completed downloads, leave them in the queue
                        isActive = { it.status.value <= AnimeDownload.State.DOWNLOADING.value },
                    )
                    emit(activeDownloads)

                    if (activeDownloads.isEmpty()) break

                    // Suspend until a download enters the ERROR state
                    val activeDownloadsErroredFlow =
                        combine(activeDownloads.map(AnimeDownload::statusFlow)) { states ->
                            states.contains(AnimeDownload.State.ERROR)
                        }.filter { it }
                    activeDownloadsErroredFlow.first()
                }

                if (areAllAnimeDownloadsFinished()) stop()
            }.distinctUntilChanged()

            // Use supervisorScope to cancel child jobs when the downloader job is cancelled
            supervisorScope {
                val downloadJobs = mutableMapOf<AnimeDownload, Job>()

                activeDownloadsFlow.collectLatest { activeDownloads ->
                    val downloadJobsToStop = downloadJobs.filter { it.key !in activeDownloads }
                    downloadJobsToStop.forEach { (download, job) ->
                        job.cancel()
                        // A cancelled active download goes back to the queue so it runs later.
                        if (download.status == AnimeDownload.State.DOWNLOADING) {
                            download.status = AnimeDownload.State.QUEUE
                        }
                        downloadJobs.remove(download)
                    }

                    val downloadsToStart = activeDownloads.filter { it !in downloadJobs }
                    downloadsToStart.forEach { download ->
                        downloadJobs[download] = launchDownloadJob(download)
                    }
                }
            }
        }
    }

    /**
     * Launch the job responsible for download a single video
     */
    private fun CoroutineScope.launchDownloadJob(download: AnimeDownload) = launchIO {
        // This try-catch manages the job cancellation
        try {
            downloadEpisode(download)

            // Remove successful download from queue
            if (download.status == AnimeDownload.State.DOWNLOADED) {
                removeFromQueue(download)
            }
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            logcat(LogPriority.ERROR, e)
            notifier.onError(e.message)
            stop()
        }
    }

    /**
     * Destroys the downloader subscriptions.
     */
    private fun cancelDownloaderJob() {
        downloaderJob?.cancel()
        downloaderJob = null
    }

    /**
     * Creates a download object for every episode and adds them to the downloads queue.
     *
     * @param anime the anime of the episodes to download.
     * @param episodes the list of episodes to download.
     * @param autoStart whether to start the downloader after enqueing the episodes.
     */
    fun queueEpisodes(
        anime: Anime,
        episodes: List<Episode>,
        autoStart: Boolean,
        changeDownloader: Boolean = false,
        video: Video? = null,
    ) {
        if (episodes.isEmpty()) return

        val source = sourceManager.get(anime.source) as? AnimeHttpSource ?: return
        val wasEmpty = queueState.value.isEmpty()

        val episodesToQueue = episodes.asSequence()
            // Filter out those already downloaded.
            .filter { provider.findEpisodeDir(it.name, it.scanlator, anime.title, source) == null }
            // Add episodes to queue from the start.
            .sortedByDescending { it.sourceOrder }
            // Filter out those already enqueued.
            .filter { episode -> queueState.value.none { it.episode.id == episode.id } }
            // Create a download for each one.
            .map { AnimeDownload(source, anime, it, changeDownloader, video) }
            .toList()

        if (episodesToQueue.isNotEmpty()) {
            addAllToQueue(episodesToQueue)

            // Start downloader if needed
            if (autoStart && wasEmpty) {
                val queuedDownloads =
                    queueState.value.count { it: AnimeDownload -> it.source !is UnmeteredSource }
                val maxDownloadsFromSource = queueState.value
                    .groupBy { it.source }
                    .filterKeys { it !is UnmeteredSource }
                    .maxOfOrNull { it.value.size }
                    ?: 0
                // TODO: show warnings in stable
                if (
                    queuedDownloads > DOWNLOADS_QUEUED_WARNING_THRESHOLD ||
                    maxDownloadsFromSource > EPISODES_PER_SOURCE_QUEUE_WARNING_THRESHOLD
                ) {
                    notifier.onWarning(
                        context.stringResource(AYMR.strings.download_queue_size_warning),
                        WARNING_NOTIF_TIMEOUT_MS,
                        NotificationHandler.openUrl(
                            context,
                            AnimeLibraryUpdateNotifier.HELP_WARNING_URL,
                        ),
                    )
                }
                AnimeDownloadJob.start(context)
            }
        }
    }

    /**
     * Download the video associated with download object
     *
     * @param download the episode to be downloaded.
     */
    private suspend fun downloadEpisode(download: AnimeDownload) {
        var tmpDir: UniFile? = null
        try {
            val animeDir = provider.getAnimeDir(download.anime.title, download.source)

            if (isLowDiskSpace(DiskUtil.getAvailableStorageSpace(animeDir))) {
                throw IOException(context.stringResource(AYMR.strings.download_insufficient_space))
            }

            val episodeDirname = provider.getEpisodeDirName(download.episode.name, download.episode.scanlator)
            val episodeTmpDir = requireDownloadDirectory(
                animeDir.createDirectory(episodeDirname + TMP_DIR_SUFFIX),
                context.stringResource(MR.strings.invalid_location, episodeDirname),
            )
            tmpDir = episodeTmpDir
            if (download.video == null) {
                // Pull video from network and add them to download object
                val hosters = EpisodeLoader.getHosters(download.episode, download.anime, download.source)
                if (hosters.isEmpty()) {
                    throw Exception(context.stringResource(AYMR.strings.video_list_empty_error))
                }
                val bestVideo = HosterLoader.getBestVideo(download.source, hosters)
                    ?: throw Exception(context.stringResource(AYMR.strings.video_list_empty_error))
                download.video = bestVideo
            }

            withIOContext {
                getOrDownloadVideoFile(download, episodeTmpDir)
            }

            val lowSpace = isLowDiskSpace(DiskUtil.getAvailableStorageSpace(animeDir))
            requireDownloadComplete(
                isDownloadSuccessful(download, episodeTmpDir),
                downloadIncompleteMessage(
                    lowSpace,
                    context.stringResource(AYMR.strings.download_insufficient_space),
                    context.stringResource(MR.strings.download_notifier_unknown_error),
                ),
            )

            val filename = DiskUtil.buildValidFilename("${download.anime.title} - ${download.episode.name}")
            episodeTmpDir.findFile("${filename}_tmp.mkv")?.delete()
            requireDownloadRenamed(episodeTmpDir.renameTo(episodeDirname), episodeDirname)
            tmpDir = null

            cache.addEpisode(episodeDirname, animeDir, download.anime)

            DiskUtil.createNoMediaFile(episodeTmpDir, context)

            download.status = AnimeDownload.State.DOWNLOADED
        } catch (error: Throwable) {
            if (error is CancellationException) {
                // FOX --> clean a cancelled item, but keep the temp folder on pause or reorder
                if (download.status == AnimeDownload.State.NOT_DOWNLOADED ||
                    download.status == AnimeDownload.State.ERROR
                ) {
                    deleteTempDir(tmpDir, download.episode.name)
                }
                // FOX <--
                throw error
            }
            // FOX --> a final failure removes its temp folder, so a retry starts clean
            deleteTempDir(tmpDir, download.episode.name)
            // FOX <--
            // If the video threw, it will resume here
            logcat(LogPriority.ERROR, error)
            download.status = AnimeDownload.State.ERROR
            val message = error.message?.takeIf { it.isNotBlank() }
                ?: context.stringResource(MR.strings.download_notifier_unknown_error)
            notifier.onError(
                message,
                download.episode.name,
                download.anime.title,
                download.anime.id,
            )
        }
    }

    private fun deleteTempDir(tmpDir: UniFile?, episodeName: String) {
        if (tmpDir == null) return
        try {
            tmpDir.delete()
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e) { "Failed to delete temp folder for $episodeName" }
        }
    }

    /**
     * Gets the video file if already downloaded, otherwise downloads it
     *
     * @param download the download of the video.
     * @param tmpDir the temporary directory of the download.
     */
    private suspend fun getOrDownloadVideoFile(
        download: AnimeDownload,
        tmpDir: UniFile,
    ) {
        val video = download.video!!

        video.status = Video.State.LOAD_VIDEO

        var progressJob: Job? = null
        var httpServer: HttpServer? = null

        // Get filename from download info
        val filename = DiskUtil.buildValidFilename(download.episode.name)

        // Delete temp file if it exists
        tmpDir.findFile("$filename.tmp")?.delete()

        // Try to find the video file
        val videoFile = tmpDir.listFiles()?.firstOrNull { it.name!!.startsWith("$filename.mkv") }

        try {
            // If the video is already downloaded, do nothing. Otherwise download from network
            val file = when {
                videoFile != null -> videoFile

                else -> {
                    notifier.onProgressChange(download)

                    download.status = AnimeDownload.State.DOWNLOADING
                    download.progress = 0

                    // If videoFile is not existing then download it
                    if (preferences.useExternalDownloader().get() == download.changeDownloader) {
                        progressJob = scope.launch {
                            while (download.status == AnimeDownload.State.DOWNLOADING) {
                                delay(50)
                                notifier.onProgressChange(download)
                            }
                        }

                        // Start and set http server if needed
                        if (video.usesHttpServer()) {
                            httpServer = download.source.createHttpServer()
                            httpServer?.start()
                            download.video = download.video?.copyHttpServer(httpServer?.listeningPort ?: 0)
                        }

                        downloadVideo(download, tmpDir, filename)
                    } else {
                        if (download.video!!.usesHttpServer()) {
                            val (success, port) = MainActivity.startHttpServerService(context, download.source.id)
                            if (!success) throw Exception("Failed to start server")
                            download.video = download.video!!.copyHttpServer(port)
                        }

                        val betterFileName = DiskUtil.buildValidFilename(
                            "${download.anime.title} - ${download.episode.name}",
                        )
                        downloadVideoExternal(
                            video = download.video!!,
                            source = download.source,
                            tmpDir = tmpDir,
                            filename = betterFileName,
                        )
                    }
                }
            }

            video.videoUrl = file.uri.path ?: ""
            download.progress = 100
            video.status = Video.State.READY
            httpServer?.stop()
            progressJob?.cancel()
        } catch (e: Exception) {
            httpServer?.stop()
            progressJob?.cancel()
            if (e is CancellationException) throw e
            video.status = Video.State.ERROR
            // FOX --> rethrow so the real cause reaches the log and the error notification
            throw e
            // FOX <--
        }
    }

    /**
     * Define a retry routine in order to accommodate some errors that can be raised
     *
     * @param download the download reference
     * @param tmpDir the directory where placing the file
     * @param filename the name to give to download file
     */
    private suspend fun downloadVideo(
        download: AnimeDownload,
        tmpDir: UniFile,
        filename: String,
    ): UniFile {
        return flow {
            tmpDir.findFile("$filename.tmp")?.delete()
            val videoFile = tmpDir.createFile("$filename.tmp")!!
            try {
                // FOX --> torrent downloads always use the bundled torrent server, like Anikku
                if (isTorrent(download.video)) {
                    // FOX <--
                    torrentDownload(download, tmpDir, videoFile, filename)
                } else {
                    ffmpegDownload(download, tmpDir, videoFile, filename)
                }
            } catch (e: Exception) {
                videoFile.delete()
                throw e
            }

            emit(videoFile)
        }
            // Retry 3 times, waiting 2, 4 and 8 seconds between attempts.
            .retryWhen { _, attempt ->
                if (attempt < 3) {
                    delay((2L shl attempt.toInt()) * 1000)
                    true
                } else {
                    false
                }
            }
            .flowOn(Dispatchers.IO)
            .first()
    }

    private fun isTorrent(video: Video?): Boolean {
        val url = video?.videoUrl ?: return false
        return url.startsWith("magnet") || url.endsWith(".torrent") || url.startsWith(torrentServerApi.hostUrl)
    }

    private suspend fun torrentDownload(
        download: AnimeDownload,
        tmpDir: UniFile,
        videoFile: UniFile,
        filename: String,
    ) {
        val video = download.video!!
        TorrentServerService.start()
        // FOX --> 0-based file index, as in the magnet "index" from torrent extensions (Torrentio
        // fileIdx). getTorrentPlayLink adds 1 for the torrent server.
        var fileIndex = 0
        if (video.videoUrl.startsWith(torrentServerApi.hostUrl)) {
            // A saved play link has the 1-based torrent server file id in its "index"
            val hash = video.videoUrl.substringAfter("link=").substringBefore("&")
            val fileId = video.videoUrl.substringAfter("index=").substringBefore("&").toIntOrNull() ?: 1
            fileIndex = (fileId - 1).coerceAtLeast(0)
            video.videoUrl = "magnet:?xt=urn:btih:$hash&index=$fileIndex"
        } else if (video.videoUrl.contains("index=")) {
            fileIndex = try {
                video.videoUrl.substringAfter("index=")
                    .substringBefore("&").toInt()
            } catch (_: Exception) {
                0
            }
        }
        val currentTorrent = torrentServerApi.addTorrent(video.videoUrl, video.videoTitle, "", "", false)
        val torrentUrl = torrentServerUtils.getTorrentPlayLink(currentTorrent, fileIndex)
        // FOX <--
        video.videoUrl = torrentUrl
        ffmpegDownload(download, tmpDir, videoFile, filename)
    }

    // ffmpeg is always on safe mode
    private suspend fun ffmpegDownload(
        download: AnimeDownload,
        tmpDir: UniFile,
        videoFile: UniFile,
        filename: String,
    ) {
        val video = download.video!!

        val ffmpegFilename = { videoFile.uri.toFFmpegString(context) }

        val headers = video.headers ?: download.source.headers
        val headerOptions = headers.joinToString("", "-headers '", "'") {
            "${it.first}: ${it.second}\r\n"
        }

        FFmpegKitConfig.setLogRedirectionStrategy(LogRedirectionStrategy.ALWAYS_PRINT_LOGS)
        // FOX --> TLS inputs (HLS over https) need the CA bundle, or OpenSSL fails verification
        val caOption = caFile?.let { "-ca_file \"$it\"" }
        // FOX <--
        // FOX --> FFmpeg 9.1 verifies TLS for HLS segments, but they do not get -ca_file.
        // OkHttp trusts the Android CA store, so HLS inputs go through a local HTTP proxy.
        val trackUrls = listOf(video.videoUrl) +
            video.audioTracks.map { it.url } +
            video.subtitleTracks.map { it.url }
        val hlsProxy = if (trackUrls.any(::isHlsUrl)) LocalHlsProxy(client, headers) else null
        val inputUrl = { url: String -> if (hlsProxy != null && isHlsUrl(url)) hlsProxy.localUrl(url) else url }
        // FOX <--
        // FOX --> skip broken tracks
        val ffmpegOptions = getFFmpegOptions(video, headers, headerOptions, caOption, inputUrl, ffmpegFilename())
        // FOX <--
        val ffprobeCommand = { file: String, ffprobeHeaders: String? ->
            val inputOptions = buildList {
                caOptionFor(caOption, file)?.let { add(it) }
                addAll(hlsInputOptions(file))
                ffprobeHeaders?.let { add(it) }
            }.joinToString(" ")
            FFmpegKitConfig.parseArguments(
                "${inputOptions.plus(" ")}-v error -show_entries " +
                    "format=duration -of default=noprint_wrappers=1:nokey=1 \"$file\"",
            )
        }

        var duration = 0L

        val logCallback = LogCallback { log ->
            if (log.level <= Level.AV_LOG_WARNING) {
                log.message?.let {
                    logcat(LogPriority.ERROR) { it }
                }
            }
        }

        val statCallback = StatisticsCallback { s ->
            val outTime = (s.time / 1000.0).toLong()

            if (duration != 0L && outTime > 0) {
                download.progress = (100 * outTime / duration).toInt()
            }
        }

        try {
            duration =
                getDuration(ffprobeCommand(inputUrl(video.videoUrl), headerOptions), video.videoUrl)?.toLong() ?: 0L

            suspendCancellableCoroutine { continuation ->
                val session = FFmpegKit.executeWithArgumentsAsync(
                    ffmpegOptions,
                    {
                        // FOX --> FFmpegKitNext Kotlin API: use getReturnCode() and isValueSuccess()
                        if (it.getReturnCode()?.isValueSuccess() == true) {
                            val tmpFile = tmpDir.findFile("$filename.tmp")
                            if (tmpFile != null && tmpFile.renameTo("$filename.mkv")) {
                                continuation.resume(it)
                            } else {
                                continuation.resumeWithException(Exception("Failed to finalize ffmpeg output"))
                            }
                        } else {
                            // FOX --> include the real ffmpeg cause in the log and the notification
                            val reason = sessionFailureReason(
                                it.getReturnCode()?.value,
                                it.getOutput(),
                                it.getFailStackTrace(),
                            )
                            continuation.resumeWithException(Exception("Error in ffmpeg: $reason"))
                            // FOX <--
                        }
                    },
                    logCallback,
                    statCallback,
                )
                continuation.invokeOnCancellation {
                    session.cancel()
                }
            }
        } finally {
            hlsProxy?.close()
        }
    }

    // FOX --> skip broken tracks
    private suspend fun getFFmpegOptions(
        video: Video,
        headers: Headers,
        headerOptions: String,
        caOption: String?,
        inputUrl: (String) -> String,
        ffmpegFilename: String,
    ): Array<String> {
        // FOX <--
        fun formatInputs(tracks: List<Track>) = tracks.joinToString(" ", postfix = " ") {
            val url = inputUrl(it.url)
            buildList {
                if (url.startsWith("http")) {
                    caOptionFor(caOption, url)?.let { add(it) }
                    addAll(hlsInputOptions(url))
                    add(headerOptions)
                }
                add("-i")
                add("\"$url\"")
            }.joinToString(" ")
        }

        fun formatMaps(tracks: List<Track>, type: String, offset: Int = 0) = tracks.indices.joinToString(" ") {
            "-map ${it + 1 + offset}:$type"
        }

        fun formatMetadata(tracks: List<Track>, type: String) = tracks.mapIndexed { i, track ->
            "-metadata:s:$type:$i \"title=${track.lang}\""
        }.joinToString(" ")

        // FOX --> skip broken tracks
        val subtitleTracks = filterTracks(video.subtitleTracks, headers)
        // FOX <--
        val subtitleInputs = formatInputs(subtitleTracks)
        val subtitleMaps = formatMaps(subtitleTracks, "s")
        val subtitleMetadata = formatMetadata(subtitleTracks, "s")

        // FOX --> skip broken tracks
        val audioTracks = filterTracks(video.audioTracks, headers)
        // FOX <--
        val audioInputs = formatInputs(audioTracks)
        val audioMaps = formatMaps(audioTracks, "a", subtitleTracks.size)
        val audioMetadata = formatMetadata(audioTracks, "a")

        val sourceStreamOptions = video.ffmpegStreamArgs.joinToString(" ") { (key, value) ->
            "-$key \"$value\""
        }
        val sourceVideoOptions = video.ffmpegVideoArgs.joinToString(" ") { (key, value) ->
            "-$key \"$value\""
        }

        val videoUrl = inputUrl(video.videoUrl)
        val videoInput = buildList {
            if (videoUrl.startsWith("http")) {
                caOptionFor(caOption, videoUrl)?.let { add(it) }
                addAll(hlsInputOptions(videoUrl))
                add(headerOptions)
            }
            add(sourceStreamOptions)
            add("-i")
            add("\"$videoUrl\"")
        }.joinToString(" ")

        val command = listOf(
            videoInput, subtitleInputs, audioInputs,
            "-map 0:v", audioMaps, "-map 0:a?", subtitleMaps, "-map 0:s? -map 0:t?",
            "-f matroska -c:a copy -c:v copy -c:s copy",
            subtitleMetadata, audioMetadata, sourceVideoOptions,
            "\"$ffmpegFilename\" -y",
        )
            .filter(String::isNotBlank)
            .joinToString(" ")

        return FFmpegKitConfig.parseArguments(command)
    }

    // FOX --> skip broken tracks, from Anikku v0.2.1, using the shared TrackFilter helper
    private suspend fun filterTracks(tracks: List<Track>, headers: Headers): List<Track> {
        return TrackFilter.filter(tracks, enabled = preferences.ignoreBrokenTracks().get()) { track ->
            val request = Request.Builder()
                .url(track.url)
                .headers(headers)
                .head()
                .build()

            // Same subtitle CDNs reject HEAD with 405/501; fall back to a ranged GET
            val headCode = client.newCall(request).await().use { it.code }
            if (headCode != 405 && headCode != 501) {
                return@filter headCode in 200..299
            }

            val rangedRequest = Request.Builder()
                .url(track.url)
                .headers(headers)
                .header("Range", "bytes=0-0")
                .build()
            client.newCall(rangedRequest).await().use { it.isSuccessful }
        }
    }
    // FOX <--

    // FOX --> probing is optional: on failure log the real reason and continue without a duration
    private suspend fun getDuration(ffprobeCommand: Array<String>, videoUrl: String): Float? {
        val session = try {
            suspendCancellableCoroutine<FFprobeSession> { continuation ->
                val session = FFprobeKit.executeWithArgumentsAsync(ffprobeCommand) {
                    continuation.resume(it)
                }
                continuation.invokeOnCancellation { session.cancel() }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val message = e.message?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName
            logcat(LogPriority.WARN) { "Duration probe failed for $videoUrl: $message" }
            return null
        }

        val output = session.getOutput()
        val duration = parseProbeDuration(output)
        if (duration == null) {
            val reason = sessionFailureReason(
                session.getReturnCode()?.value,
                output,
                session.getFailStackTrace(),
            )
            logcat(LogPriority.WARN) { "Duration probe failed for $videoUrl: $reason" }
        }
        return duration
    }
    // FOX <--

    /**
     * Returns the observable which downloads the video with an external downloader.
     *
     * @param video the video to download.
     * @param source the source of the video.
     * @param tmpDir the temporary directory of the download.
     * @param filename the filename of the video.
     */
    private suspend fun downloadVideoExternal(
        video: Video,
        source: AnimeHttpSource,
        tmpDir: UniFile,
        filename: String,
    ): UniFile {
        try {
            val file = tmpDir.createFile("${filename}_tmp.mkv")!!
            withUIContext {
                context.copyToClipboard("Episode download location", tmpDir.filePath!!.substringBeforeLast("_tmp"))
            }

            // TODO: support other file formats!!
            // start download with intent
            val pm = context.packageManager
            val pkgName = preferences.externalDownloaderSelection().get()
            val intent: Intent
            if (pkgName.isNotEmpty()) {
                intent = pm.getLaunchIntentForPackage(pkgName) ?: throw Exception(
                    "Launch intent not found",
                )
                when {
                    // 1DM
                    pkgName.startsWith("idm.internet.download.manager") -> {
                        val headers = (video.headers ?: source.headers).toMap()
                        val bundle = Bundle()
                        for ((key, value) in headers) {
                            bundle.putString(key, value)
                        }

                        intent.apply {
                            component = ComponentName(
                                pkgName,
                                "idm.internet.download.manager.Downloader",
                            )
                            action = Intent.ACTION_VIEW
                            data = video.videoUrl.toUri()

                            putExtra("extra_filename", "$filename.mkv")
                            putExtra("extra_headers", bundle)
                        }
                    }

                    // ADM
                    pkgName.startsWith("com.dv.adm") -> {
                        val headers = (video.headers ?: source.headers).toList()
                        val bundle = Bundle()
                        headers.forEach { a ->
                            bundle.putString(
                                a.first,
                                a.second.replace("http", "h_ttp"),
                            )
                        }

                        intent.apply {
                            component = ComponentName(pkgName, "$pkgName.AEditor")
                            action = Intent.ACTION_VIEW
                            putExtra(
                                "com.dv.get.ACTION_LIST_ADD",
                                "${video.videoUrl.toUri()}<info>$filename.mkv",
                            )
                            putExtra(
                                "com.dv.get.ACTION_LIST_PATH",
                                tmpDir.filePath!!.substringBeforeLast("_"),
                            )
                            putExtra("android.media.intent.extra.HTTP_HEADERS", bundle)
                        }
                        file.delete()
                        tmpDir.delete()
                        queueState.value.find { anime -> anime.video == video }?.let { download ->
                            download.status = AnimeDownload.State.DOWNLOADED
                            // Delete successful downloads from queue
                            if (download.status == AnimeDownload.State.DOWNLOADED) {
                                // Remove downloaded episode from queue
                                removeFromQueue(download)
                            }
                            if (areAllAnimeDownloadsFinished()) {
                                stop()
                            }
                        }
                    }
                }
            } else {
                intent = Intent(Intent.ACTION_VIEW).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    setDataAndType(video.videoUrl.toUri(), "video/*")
                    putExtra("extra_filename", filename)
                }
            }
            context.startActivity(intent)
            return file
        } catch (e: Exception) {
            tmpDir.findFile("${filename}_tmp.mkv")?.delete()
            throw e
        }
    }

    /**
     * Checks if the download was successful.
     *
     * @param download the download to check.
     * @param tmpDir the directory where the download is currently stored.
     */
    private fun isDownloadSuccessful(
        download: AnimeDownload,
        tmpDir: UniFile,
    ): Boolean {
        return isAnimeDownloadComplete(tmpDir.listFiles().orEmpty().map { it.name })
    }

    /**
     * Checks if the download was successful.
     *
     * @param download the download to check.
     * @param animeDir the anime directory of the download.
     * @param tmpDir the directory where the download is currently stored.
     * @param dirname the real (non temporary) directory name of the download.
     */
    private suspend fun ensureSuccessfulAnimeDownload(
        download: AnimeDownload,
        animeDir: UniFile,
        tmpDir: UniFile,
        dirname: String,
    ) {
        // Ensure that the episode folder has the full video
        val isComplete = isAnimeDownloadComplete(tmpDir.listFiles().orEmpty().map { it.name })

        download.status = if (isComplete) {
            // Only rename the directory if it's downloaded
            val filename = DiskUtil.buildValidFilename("${download.anime.title} - ${download.episode.name}")
            tmpDir.findFile("${filename}_tmp.mkv")?.delete()
            requireDownloadRenamed(tmpDir.renameTo(dirname), dirname)

            cache.addEpisode(dirname, animeDir, download.anime)

            DiskUtil.createNoMediaFile(tmpDir, context)
            AnimeDownload.State.DOWNLOADED
        } else {
            throw Exception("Unable to finalize download")
        }
    }

    /**
     * Returns true if all the queued downloads are in DOWNLOADED or ERROR state.
     */
    private fun areAllAnimeDownloadsFinished(): Boolean {
        return queueState.value.none { it.status.value <= AnimeDownload.State.DOWNLOADING.value }
    }

    private fun addAllToQueue(downloads: List<AnimeDownload>) {
        _queueState.update {
            downloads.forEach { download ->
                download.status = AnimeDownload.State.QUEUE
            }
            store.addAll(downloads)
            it + downloads
        }
    }

    private fun removeFromQueue(download: AnimeDownload) {
        _queueState.update {
            store.remove(download)
            if (download.status == AnimeDownload.State.DOWNLOADING || download.status == AnimeDownload.State.QUEUE) {
                download.status = AnimeDownload.State.NOT_DOWNLOADED
            }
            it - download
        }
    }

    private inline fun removeFromQueueIf(predicate: (AnimeDownload) -> Boolean) {
        _queueState.update { queue ->
            val downloads = queue.filter { predicate(it) }
            store.removeAll(downloads)
            downloads.forEach { download ->
                if (download.status == AnimeDownload.State.DOWNLOADING ||
                    download.status == AnimeDownload.State.QUEUE
                ) {
                    download.status = AnimeDownload.State.NOT_DOWNLOADED
                }
            }
            queue - downloads.toSet()
        }
    }

    fun removeFromQueue(episodes: List<Episode>) {
        val episodeIds = episodes.map { it.id }
        removeFromQueueIf { it.episode.id in episodeIds }
    }

    fun removeFromQueue(anime: Anime) {
        removeFromQueueIf { it.anime.id == anime.id }
    }

    private fun internalClearQueue() {
        _queueState.update {
            it.forEach { download ->
                if (download.status == AnimeDownload.State.DOWNLOADING ||
                    download.status == AnimeDownload.State.QUEUE
                ) {
                    download.status = AnimeDownload.State.NOT_DOWNLOADED
                }
            }
            store.clear()
            emptyList()
        }
    }

    fun updateQueue(downloads: List<AnimeDownload>) {
        if (queueState == downloads) return

        if (downloads.isEmpty()) {
            clearQueue()
            stop()
            return
        }

        val wasRunning = isRunning

        pause()
        internalClearQueue()
        addAllToQueue(downloads)

        if (wasRunning) {
            start()
        }
    }

    companion object {
        const val TMP_DIR_SUFFIX = "_tmp"
        const val WARNING_NOTIF_TIMEOUT_MS = 30_000L
        const val EPISODES_PER_SOURCE_QUEUE_WARNING_THRESHOLD = 10
        private const val DOWNLOADS_QUEUED_WARNING_THRESHOLD = 20
    }
}
