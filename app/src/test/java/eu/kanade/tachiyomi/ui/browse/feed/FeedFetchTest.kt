package eu.kanade.tachiyomi.ui.browse.feed

import eu.kanade.tachiyomi.source.model.SManga
import exh.recs.sources.NoResultsException
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import java.io.IOException

class FeedFetchTest {

    @Test
    fun `a normal feed answer keeps the items and has no error`(): Unit = runBlocking {
        val mangas = listOf(
            SManga.create().apply {
                url = "/a"
                title = "A"
            },
        )

        val result = fetchFeed { mangas }

        result.mangas shouldBe mangas
        result.error shouldBe null
    }

    @Test
    fun `an empty feed answer is not an error`(): Unit = runBlocking {
        val result = fetchFeed { emptyList() }

        result.mangas shouldBe emptyList()
        result.error shouldBe null
    }

    @Test
    fun `a no results exception is an empty feed, not an error`(): Unit = runBlocking {
        val result = fetchFeed { throw NoResultsException() }

        result.mangas shouldBe emptyList()
        result.error shouldBe null
    }

    @Test
    fun `a network error is kept so the feed row can show it`(): Unit = runBlocking {
        val failure = IOException("timeout")

        val result = fetchFeed { throw failure }

        result.mangas shouldBe emptyList()
        result.error.shouldBeInstanceOf<IOException>()
        result.error?.message shouldBe "timeout"
    }
}
