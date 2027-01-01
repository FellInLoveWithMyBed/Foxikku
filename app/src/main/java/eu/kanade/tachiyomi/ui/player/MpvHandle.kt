// FOX --> one dedicated thread owns the libmpv handle; no mpv call runs on main or on IO
package eu.kanade.tachiyomi.ui.player

import android.content.Context
import android.graphics.Bitmap
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import android.view.Surface
import `is`.xyz.mpv.MPV
import `is`.xyz.mpv.MPVNode
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * The single thread that owns the libmpv handle. Every call that reaches libmpv runs here.
 *
 * The thread starts with the first handle and quits after the last handle is closed, so the app
 * does not keep it for its whole life. A new handle waits for a retiring thread to finish.
 */
internal object MpvThread {
    private val lock = Any()
    private var worker: HandlerThread? = null
    private var workerHandler: Handler? = null
    private var retiring: HandlerThread? = null
    private var handles = 0

    // Main-thread reads: each read waits at most MAIN_CALL_TIMEOUT_MS, and all reads share a
    // budget per window, so a chain of reads from main (PiP params, a settings card) cannot add
    // up to a long main-thread wait. Reads that get no time left are still posted, the caller
    // keeps its own last known value.
    private const val MAIN_CALL_TIMEOUT_MS = 150L
    private const val MAIN_READ_WINDOW_MS = 500L
    private const val MAIN_READ_BUDGET_MS = 200L
    private val budgetLock = Any()
    private var budgetWindowStart = 0L
    private var budgetSpent = 0L

    val isCurrentThread: Boolean
        get() {
            val looper = Looper.myLooper() ?: return false
            synchronized(lock) { return worker?.looper === looper }
        }

    /** A handle takes the mpv thread; it starts when the first handle is created. */
    fun acquire() {
        val old: HandlerThread?
        synchronized(lock) {
            old = retiring
            retiring = null
            if (worker == null) {
                val thread = HandlerThread("mpv")
                thread.start()
                worker = thread
                workerHandler = Handler(thread.looper)
                if (old != null) {
                    // FOX --> wait for the retiring thread on the new mpv thread, not on the caller
                    // (main), so a fast close and reopen of the player never freezes the screen
                    workerHandler?.post {
                        try {
                            old.join(2000)
                        } catch (_: InterruptedException) {
                            // the old thread only drains no-op blocks at this point
                        }
                    }
                    // FOX <--
                }
            }
            handles++
        }
    }

    /** Called on the mpv thread as the last step of close(); quits the thread when it was the last handle. */
    fun releaseOnMpvThread() {
        val done: HandlerThread?
        synchronized(lock) {
            handles = (handles - 1).coerceAtLeast(0)
            done = if (handles == 0) worker else null
            if (done != null) {
                retiring = done
                worker = null
                workerHandler = null
            }
        }
        done?.looper?.quitSafely()
    }

    private fun handlerOrNull(): Handler? = synchronized(lock) { workerHandler }

    fun post(block: () -> Unit): Boolean = handlerOrNull()?.post(block) ?: false

    /**
     * Runs [block] on the mpv thread and returns its result. When the caller is already on the
     * mpv thread the block runs inline. A block must never wait for the main thread. When the
     * thread is already gone (handle closed) the block runs on the caller thread; handle blocks
     * check the closed flag first, so they only return their default.
     */
    fun <T> call(block: () -> T): T {
        if (isCurrentThread) return block()
        val handler = handlerOrNull() ?: return block()
        val result = AtomicReference<Result<T>?>(null)
        val done = CountDownLatch(1)
        // FOX --> a refused post must not leave the caller waiting on the latch forever
        val posted = handler.post {
            result.set(runCatching(block))
            done.countDown()
        }
        if (!posted) return block()
        // FOX <--
        done.await()
        return result.get()!!.getOrThrow()
    }

    /**
     * Runs a read for a main-thread caller with a time box. The wait is capped per read and by a
     * shared budget per window; on timeout (or no budget left) [default] is returned. The posted
     * block still runs on the mpv thread later, so a command is not lost; only a slow read gives
     * up its answer.
     */
    fun <T> callOrDefault(default: T, block: () -> T): T {
        if (isCurrentThread) return block()
        val handler = handlerOrNull() ?: return default
        val result = AtomicReference<Result<T>?>(null)
        val done = CountDownLatch(1)
        // FOX --> a refused post returns the default at once
        val posted = handler.post {
            result.set(runCatching(block))
            done.countDown()
        }
        if (!posted) return default
        // FOX <--
        val waitMs = mainReadWaitMs()
        if (waitMs <= 0L) return default
        val start = SystemClock.elapsedRealtime()
        if (!done.await(waitMs, TimeUnit.MILLISECONDS)) {
            chargeMainRead(waitMs)
            return default
        }
        chargeMainRead(SystemClock.elapsedRealtime() - start)
        return result.get()?.getOrNull() ?: default
    }

    private fun mainReadWaitMs(): Long = synchronized(budgetLock) {
        val now = SystemClock.elapsedRealtime()
        if (now - budgetWindowStart >= MAIN_READ_WINDOW_MS) {
            budgetWindowStart = now
            budgetSpent = 0L
        }
        minOf(MAIN_CALL_TIMEOUT_MS, MAIN_READ_BUDGET_MS - budgetSpent).coerceAtLeast(0L)
    }

    private fun chargeMainRead(ms: Long) {
        synchronized(budgetLock) {
            budgetSpent += ms.coerceAtLeast(0L)
        }
    }
}

/**
 * Thread-safe front for one libmpv instance. All method calls run on [MpvThread], in call order.
 *
 * The handle is created asynchronously on the mpv thread: the constructor returns at once, also
 * when it is called on main (the player view model is built there). Commands, setters and
 * observers called before creation is done are queued and run right after it. [isInitialized] is
 * a cached flag that only the mpv thread writes.
 *
 * Main-thread rule: the main thread never waits long for the mpv thread. Commands are queued
 * without waiting, and value reads wait only in a short time box (see [MpvThread.callOrDefault]);
 * callers keep their own last known value for a default. Threads that may block (IO, mpv itself)
 * wait for the real answer, including the handle creation.
 */
class MpvHandle(context: Context, beforeCreate: (() -> Unit)? = null, options: (MPV) -> Unit) {
    private val appContext = context.applicationContext

    @Volatile
    private var initialized = false

    @Volatile
    private var failed = false

    @Volatile
    private var raw: MPV? = null

    // FOX --> close() runs its work once; later calls and calls after close are no-ops
    private val closed = AtomicBoolean(false)
    // FOX <--

    init {
        MpvThread.acquire()
        MpvThread.post {
            // FOX --> close() may run during the config wait; skip libmpv creation then
            if (closed.get()) return@post
            // FOX <--
            try {
                // FOX --> optional gate that runs on the mpv thread before libmpv is created, so a
                // short wait (for example the app-resume config copy) never blocks the main thread
                runCatching { beforeCreate?.invoke() }
                // FOX --> a handle closed during the wait does not create libmpv either
                if (closed.get()) return@post
                // FOX <--
                val handle = MPV(appContext) { options(it) }
                raw = handle
                initialized = handle.isInitialized
                if (!initialized) failed = true
            } catch (e: Throwable) {
                failed = true
                logcat(LogPriority.ERROR, e) { "Failed to create mpv" }
            }
        }
    }

    val isInitialized: Boolean get() = initialized

    /** True when mpv could not be created; the handle will never become ready. */
    val hasFailed: Boolean get() = failed

    /** The raw handle. Only use it on the mpv thread, after creation ran there. */
    fun rawForMpvThread(): MPV = checkNotNull(raw) { "mpv is not created yet" }

    private fun isMainThread(): Boolean = Looper.myLooper() === Looper.getMainLooper()

    /**
     * Runs [block] on the mpv thread now (inline when already there), if the handle is alive.
     * From the main thread the block is queued and the caller returns at once; calls stay in
     * the order the main thread made them.
     */
    fun runOnMpvThread(block: () -> Unit) {
        if (closed.get()) return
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
        if (!closed.compareAndSet(false, true)) return
        val posted = MpvThread.post {
            val m = raw
            val wasInitialized = initialized
            raw = null
            initialized = false
            if (wasInitialized && m != null) m.close()
            MpvThread.releaseOnMpvThread()
        }
        if (!posted) {
            // the mpv thread is already gone: release the handle here so the next handle can start one
            raw = null
            initialized = false
            MpvThread.releaseOnMpvThread()
            logcat(LogPriority.WARN) { "mpv thread was gone at close" }
        }
    }

    private fun <T> onMpv(default: T, block: (MPV) -> T): T {
        if (closed.get()) return default
        if (isMainThread()) {
            return MpvThread.callOrDefault(default) {
                val m = raw
                if (initialized && m != null) block(m) else default
            }
        }
        return MpvThread.call {
            val m = raw
            if (initialized && m != null) block(m) else default
        }
    }

    /** Commands and setters: queued when called from the main thread, run on the mpv thread. */
    private fun onMpvCommand(block: (MPV) -> Unit) {
        if (closed.get()) return
        if (MpvThread.isCurrentThread) {
            val m = raw
            if (initialized && m != null) block(m)
            return
        }
        if (isMainThread()) {
            MpvThread.post {
                val m = raw
                if (initialized && m != null) block(m)
            }
            return
        }
        MpvThread.call {
            val m = raw
            if (initialized && m != null) block(m)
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
}
// FOX <--
