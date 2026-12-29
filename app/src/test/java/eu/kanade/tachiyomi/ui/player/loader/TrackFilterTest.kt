package eu.kanade.tachiyomi.ui.player.loader

import eu.kanade.tachiyomi.animesource.model.Track
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test

class TrackFilterTest {

    private val good = Track("https://cdn.example/sub-en.vtt", "en")
    private val bad = Track("https://cdn.example/sub-broken.vtt", "it")
    private val local = Track("fd://42", "en")

    @Test
    fun `the filter keeps every track when the option is off`(): Unit = runBlocking {
        var checked = false
        val result = TrackFilter.filter(listOf(good, bad), enabled = false) {
            checked = true
            true
        }
        result shouldBe listOf(good, bad)
        checked shouldBe false
    }

    @Test
    fun `the filter keeps reachable tracks and drops the broken one`(): Unit = runBlocking {
        val result = TrackFilter.filter(listOf(good, bad), enabled = true) { it != bad }
        result shouldBe listOf(good)
    }

    @Test
    fun `the filter keeps non-http tracks without a check`(): Unit = runBlocking {
        var checks = 0
        val result = TrackFilter.filter(listOf(local, bad), enabled = true) {
            checks++
            false
        }
        result shouldBe listOf(local)
        checks shouldBe 1
    }

    @Test
    fun `the filter drops a track when its check fails`(): Unit = runBlocking {
        val result = TrackFilter.filter(listOf(good, bad), enabled = true) { track ->
            if (track == bad) error("network down") else true
        }
        result shouldBe listOf(good)
    }

    @Test
    fun `the filter keeps the list order`(): Unit = runBlocking {
        val second = Track("https://cdn.example/sub-fr.vtt", "fr")
        val result = TrackFilter.filter(listOf(good, bad, second), enabled = true) { it != bad }
        result shouldBe listOf(good, second)
    }

    @Test
    fun `the filter checks the tracks at the same time`(): Unit = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val started = CompletableDeferred<Unit>()
        var startedCount = 0
        val job = async {
            TrackFilter.filter(listOf(good, bad), enabled = true) {
                if (++startedCount == 2) started.complete(Unit)
                gate.await()
                true
            }
        }
        started.await()
        gate.complete(Unit)
        job.await() shouldBe listOf(good, bad)
    }

    @Test
    fun `the filter rethrows a cancellation`(): Unit = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val started = CompletableDeferred<Unit>()
        coroutineScope {
            val job = async {
                TrackFilter.filter(listOf(good), enabled = true) {
                    started.complete(Unit)
                    gate.await()
                    true
                }
            }
            started.await()
            job.cancel()
            shouldThrow<kotlinx.coroutines.CancellationException> {
                job.await()
            }
        }
    }
}
