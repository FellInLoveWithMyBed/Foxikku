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
}

/**
 * Thread-safe front for one libmpv instance. All method calls run on [MpvThread], in call order.
 * [isInitialized] is a cached flag that only the mpv thread writes (after the handle is created
 * in the constructor and before it is closed in [close]), so other threads never read the native
 * handle state.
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

    /** Runs [block] on the mpv thread now (inline when already there), if the handle is alive. */
    fun runOnMpvThread(block: () -> Unit) {
        MpvThread.call {
            if (initialized) block()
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
        return MpvThread.call {
            if (initialized) block(raw) else default
        }
    }

    fun command(vararg args: String) = onMpv(Unit) { it.command(*args) }

    fun commandNode(vararg args: String): MPVNode? = onMpv(null) { it.commandNode(*args) }

    fun setOptionString(name: String, value: String): Int = onMpv(-1) { it.setOptionString(name, value) }

    fun getPropertyInt(name: String): Int? = onMpv(null) { it.getPropertyInt(name) }

    fun setPropertyInt(name: String, value: Int) = onMpv(Unit) { it.setPropertyInt(name, value) }

    fun getPropertyDouble(name: String): Double? = onMpv(null) { it.getPropertyDouble(name) }

    fun setPropertyDouble(name: String, value: Double) = onMpv(Unit) { it.setPropertyDouble(name, value) }

    fun getPropertyBoolean(name: String): Boolean? = onMpv(null) { it.getPropertyBoolean(name) }

    fun setPropertyBoolean(name: String, value: Boolean) = onMpv(Unit) { it.setPropertyBoolean(name, value) }

    fun getPropertyString(name: String): String? = onMpv(null) { it.getPropertyString(name) }

    fun setPropertyString(name: String, value: String) = onMpv(Unit) { it.setPropertyString(name, value) }

    fun observeProperty(name: String, format: Int) = onMpv(Unit) { it.observeProperty(name, format) }

    fun addObserver(observer: MPV.EventObserver) = onMpv(Unit) { it.addObserver(observer) }

    fun removeObserver(observer: MPV.EventObserver) = onMpv(Unit) { it.removeObserver(observer) }

    fun addLogObserver(observer: MPV.LogObserver) = onMpv(Unit) { it.addLogObserver(observer) }

    fun removeLogObserver(observer: MPV.LogObserver) = onMpv(Unit) { it.removeLogObserver(observer) }

    fun attachSurface(surface: Surface) = onMpv(Unit) { it.attachSurface(surface) }

    fun detachSurface() = onMpv(Unit) { it.detachSurface() }

    fun grabThumbnail(width: Int): Bitmap? = onMpv(null) { it.grabThumbnail(width) }
}
// FOX <--
