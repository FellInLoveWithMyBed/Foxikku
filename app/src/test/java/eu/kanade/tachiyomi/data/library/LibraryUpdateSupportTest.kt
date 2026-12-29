package eu.kanade.tachiyomi.data.library

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test

class LibraryUpdateSupportTest {

    @Test
    fun `a failed source entry is recorded and other entries still update`() = runBlocking {
        val updated = mutableListOf<String>()
        val failed = mutableListOf<String>()

        updateEntriesCatching(
            entries = listOf("source-a-1", "source-b-1", "source-a-2"),
            onEntry = { entry ->
                if (entry.startsWith("source-a")) {
                    throw IllegalStateException("source a is down")
                }
                updated.add(entry)
            },
            onError = { entry, error -> failed.add("$entry:${error.message}") },
        )

        updated shouldBe listOf("source-b-1")
        failed shouldBe listOf(
            "source-a-1:source a is down",
            "source-a-2:source a is down",
        )
    }

    @Test
    fun `cancellation is not recorded as a source failure`() = runBlocking {
        val failed = mutableListOf<String>()

        shouldThrow<CancellationException> {
            updateEntriesCatching(
                entries = listOf("entry"),
                onEntry = { throw CancellationException("stopped") },
                onError = { entry, _ -> failed.add(entry) },
            )
        }

        failed shouldBe emptyList()
    }

    @Test
    fun `a scheduled update skips when the device is offline on a wifi only run`() {
        decideAutoLibraryJob(
            onlyOnWifi = true,
            connectedToWifi = false,
            manualRunning = false,
        ) shouldBe AutoLibraryJobDecision.SKIP_OFFLINE
    }

    @Test
    fun `a scheduled update skips while a manual update runs`() {
        decideAutoLibraryJob(
            onlyOnWifi = false,
            connectedToWifi = true,
            manualRunning = true,
        ) shouldBe AutoLibraryJobDecision.SKIP_MANUAL_RUNNING
    }

    @Test
    fun `a scheduled update runs when the device is online and no manual update runs`() {
        decideAutoLibraryJob(
            onlyOnWifi = true,
            connectedToWifi = true,
            manualRunning = false,
        ) shouldBe AutoLibraryJobDecision.RUN
    }
}
