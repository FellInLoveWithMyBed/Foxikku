package eu.kanade.tachiyomi.ui.player

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class DefaultExceptionHandlerGuardTest {

    private class RecordingHandler(private val calls: MutableList<String>, private val name: String) :
        Thread.UncaughtExceptionHandler {
        override fun uncaughtException(thread: Thread, throwable: Throwable) {
            calls += "$name:${throwable.message}"
        }
    }

    private lateinit var original: Thread.UncaughtExceptionHandler?

    @BeforeEach
    fun saveOriginal() {
        original = Thread.getDefaultUncaughtExceptionHandler()
    }

    @AfterEach
    fun restoreOriginal() {
        Thread.setDefaultUncaughtExceptionHandler(original)
    }

    @Test
    fun `the player handler runs first and then the previous handler`() {
        val calls = mutableListOf<String>()
        val appHandler = RecordingHandler(calls, "app")
        Thread.setDefaultUncaughtExceptionHandler(appHandler)
        val guard = DefaultExceptionHandlerGuard()

        guard.install { _, throwable -> calls += "player:${throwable.message}" } shouldBe true
        val current = Thread.getDefaultUncaughtExceptionHandler()!!
        current.uncaughtException(Thread.currentThread(), RuntimeException("boom"))

        calls shouldBe listOf("player:boom", "app:boom")
    }

    @Test
    fun `restore puts the previous handler back`() {
        val calls = mutableListOf<String>()
        val appHandler = RecordingHandler(calls, "app")
        Thread.setDefaultUncaughtExceptionHandler(appHandler)
        val guard = DefaultExceptionHandlerGuard()
        guard.install { _, _ -> calls += "player" }

        guard.restore() shouldBe true

        val current = Thread.getDefaultUncaughtExceptionHandler()
        current shouldBe appHandler
        current!!.uncaughtException(Thread.currentThread(), RuntimeException("x"))
        calls shouldBe listOf("app:x")
    }

    @Test
    fun `a second install and a second restore do nothing`() {
        val guard = DefaultExceptionHandlerGuard()

        guard.install { _, _ -> } shouldBe true
        guard.install { _, _ -> } shouldBe false
        guard.restore() shouldBe true
        guard.restore() shouldBe false
    }

    @Test
    fun `restore keeps a newer handler that replaced the player's one`() {
        val calls = mutableListOf<String>()
        val newerHandler = RecordingHandler(calls, "newer")
        val guard = DefaultExceptionHandlerGuard()
        guard.install { _, _ -> }
        Thread.setDefaultUncaughtExceptionHandler(newerHandler)

        guard.restore() shouldBe true

        Thread.getDefaultUncaughtExceptionHandler() shouldBe newerHandler
    }
}
