package eu.kanade.tachiyomi.ui.entries.anime

import eu.kanade.tachiyomi.ui.browse.anime.migration.anime.season.MigrateSeasonSelectScreen
import eu.kanade.tachiyomi.ui.browse.anime.migration.search.AnimeSourceSearchScreen
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.jupiter.api.Test
import tachiyomi.domain.entries.anime.model.Anime
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import java.io.Serializable

class AnimeSavedStateSerializationTest {

    private fun roundTrip(value: Serializable): Serializable {
        val bytes = ByteArrayOutputStream().use { out ->
            ObjectOutputStream(out).use { it.writeObject(value) }
            out.toByteArray()
        }
        return ObjectInputStream(ByteArrayInputStream(bytes)).use { it.readObject() as Serializable }
    }

    private fun anime(memo: JsonObject) = Anime.create().copy(
        id = 7L,
        title = "Test anime",
        memo = memo,
    )

    @Test
    fun `anime with memo survives java serialization`() {
        val memo = buildJsonObject {
            put("custom", "value")
            put("nested", buildJsonObject { put("count", 3) })
        }
        val original = anime(memo)

        val copy = roundTrip(original) as Anime

        copy shouldBe original
        copy.memo shouldBe memo
    }

    @Test
    fun `anime with empty memo survives java serialization`() {
        val original = anime(JsonObject(emptyMap()))

        val copy = roundTrip(original) as Anime

        copy shouldBe original
        copy.memo shouldBe JsonObject(emptyMap())
    }

    @Test
    fun `migration screens save only ids`() {
        val seasonScreen = MigrateSeasonSelectScreen(oldAnimeId = 1L, animeId = 2L)
        val searchScreen = AnimeSourceSearchScreen(oldAnimeId = 3L, sourceId = 4L, query = "query")

        roundTrip(seasonScreen) shouldBe MigrateSeasonSelectScreen(oldAnimeId = 1L, animeId = 2L)
        roundTrip(searchScreen) shouldBe AnimeSourceSearchScreen(
            oldAnimeId = 3L,
            sourceId = 4L,
            query = "query",
        )
    }
}
