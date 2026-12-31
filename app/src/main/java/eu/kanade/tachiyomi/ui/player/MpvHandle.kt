// FOX --> one dedicated thread owns the libmpv handle; no mpv call runs on main or on IO
package eu.kanade.tachiyomi.ui.player

import android.content.Context
import android.graphics.Bitmap
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.view.Surface
import `is`.xyz.mpv.MPV
import `is`.xyz.mpv.MPVNode
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/**
 * The single thread that owns the libmpv handle. Every call that reaches libmpv runs here.
 */
internal object MpvThread {
    private val thread = HandlerThread("mpv").apply { start() }
    private val handler = Handler(thread.looper)

    val isCurrentThread: Boolean get() = Looper.myLooper() === thread.looper

    fun post(block: () -> Unit) {
        handler.post(block)
    }

    /**
     * Runs [block] on the mpv thread and returns its result. When the caller is already on the
     * mpv thread the block runs inline. A block must never wait for the main thread.
     */
    fun <T> call(block: () -> T): T {
        if (isCurrentThread) return block()
        val result = AtomicReference<Result<T>?>(null)
        val done = CountDownLatch(1)
        handler.post {
            result.set(runCatching(block))
            done.countDown()
        }
        done.await()
        return result.get()!!.getOrThrow()
    }

    /**
     * Like [call], but the wait is capped at [timeoutMs] and [default] is returned on timeout.
     * The posted block still runs on the mpv thread later, so a command is not lost; only a slow
     * read gives up its answer. Used for main-thread callers so a busy mpv thread (surface
     * attach, file load) can never freeze the UI or cause an ANR.
     */
    fun <T> callOrDefault(default: T, timeoutMs: Long, block: () -> T): T {
        if (isCurrentThread) return block()
        val result = AtomicReference<Result<T>?>(null)
        val done = CountDownLatch(1)
        handler.post {
            result.set(runCatching(block))
            done.countDown()
        }
        if (timeoutMs > 0 && !done.await(timeoutMs, TimeUnit.MILLISECONDS)) return default
        return result.get()?.getOrNull() ?: default
    }
}

/**
 * Thread-safe front for one libmpv instance. All method calls run on [MpvThread], in call order.
 * [isInitialized] is a cached flag that only the mpv thread writes (after the handle is created
 * in the constructor and before it is closed in [close]), so other threads never read the native
 * handle state.
 *
 * Main-thread rule: the main thread never waits long for the mpv thread. Commands are queued
 * without waiting, and value reads wait at most [MAIN_CALL_TIMEOUT_MS] and return their default
 * when the mpv thread is busy. Threads that may block (IO, mpv itself) wait for the real answer.
 */
class MpvHandle(context: Context, options: (MPV) -> Unit) {
    private val appContext = context.applicationContext

    @Volatile
    private var initialized = false

    private val raw: MPV = MpvThread.call {
        MPV(appContext) { options(it) }.also { initialized = it.isInitialized }
    }

    val isInitialized: Boolean get() = initialized

    /** The raw handle. Only use it on the mpv thread. */
    fun rawForMpvThread(): MPV = raw

    private fun isMainThread(): Boolean = Looper.myLooper() === Looper.getMainLooper()

    /**
     * Runs [block] on the mpv thread now (inline when already there), if the handle is alive.
     * From the main thread the block is queued and the caller returns at once; calls stay in
     * the order the main thread made them.
     */
    fun runOnMpvThread(block: () -> Unit) {
        if (MpvThread.isCurrentThread) {
            if (initialized) block()
            return
        }
        if (isMainThread()) {
            MpvThread.post {
                if (initialized) block()
            }
        } else {
            MpvThread.call {
                if (initialized) block()
            }
        }
    }

    fun close() {
        MpvThread.post {
            if (!initialized) return@post
            initialized = false
            raw.close()
        }
    }

    private fun <T> onMpv(default: T, block: (MPV) -> T): T {
        if (isMainThread()) {
            return MpvThread.callOrDefault(default, MAIN_CALL_TIMEOUT_MS) {
                if (initialized) block(raw) else default
            }
        }
        return MpvThread.call {
            if (initialized) block(raw) else default
        }
    }

    /** Commands and setters: queued when called from the main thread, run on the mpv thread. */
    private fun onMpvCommand(block: (MPV) -> Unit) {
        if (MpvThread.isCurrentThread) {
            if (initialized) block(raw)
            return
        }
        if (isMainThread()) {
            MpvThread.post {
                if (initialized) block(raw)
            }
            return
        }
        MpvThread.call {
            if (initialized) block(raw)
        }
    }

    fun command(vararg args: String) = onMpvCommand { it.command(*args) }

    fun commandNode(vararg args: String): MPVNode? = onMpv(null) { it.commandNode(*args) }

    fun setOptionString(name: String, value: String): Int = onMpv(-1) { it.setOptionString(name, value) }

    fun getPropertyInt(name: String): Int? = onMpv(null) { it.getPropertyInt(name) }

    fun setPropertyInt(name: String, value: Int) = onMpvCommand { it.setPropertyInt(name, value) }

    fun getPropertyDouble(name: String): Double? = onMpv(null) { it.getPropertyDouble(name) }

    fun setPropertyDouble(name: String, value: Double) = onMpvCommand { it.setPropertyDouble(name, value) }

    fun getPropertyBoolean(name: String): Boolean? = onMpv(null) { it.getPropertyBoolean(name) }

    fun setPropertyBoolean(name: String, value: Boolean) = onMpvCommand { it.setPropertyBoolean(name, value) }

    fun getPropertyString(name: String): String? = onMpv(null) { it.getPropertyString(name) }

    fun setPropertyString(name: String, value: String) = onMpvCommand { it.setPropertyString(name, value) }

    fun observeProperty(name: String, format: Int) = onMpvCommand { it.observeProperty(name, format) }

    fun addObserver(observer: MPV.EventObserver) = onMpvCommand { it.addObserver(observer) }

    fun removeObserver(observer: MPV.EventObserver) = onMpvCommand { it.removeObserver(observer) }

    fun addLogObserver(observer: MPV.LogObserver) = onMpvCommand { it.addLogObserver(observer) }

    fun removeLogObserver(observer: MPV.LogObserver) = onMpvCommand { it.removeLogObserver(observer) }

    fun attachSurface(surface: Surface) = onMpvCommand { it.attachSurface(surface) }

    fun detachSurface() = onMpvCommand { it.detachSurface() }

    fun grabThumbnail(width: Int): Bitmap? = onMpv(null) { it.grabThumbnail(width) }

    private companion object {
        // A healthy mpv thread answers a property read in a few ms. A longer wait means it is
        // busy with a slow call (surface attach, loadfile): give up the read, keep the UI live.
        const val MAIN_CALL_TIMEOUT_MS = 150L
    }
}
// FOX <--
