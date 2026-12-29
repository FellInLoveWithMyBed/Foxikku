package eu.kanade.tachiyomi.ui.browse.globalsearch

import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.animesource.model.AnimeFilter
import eu.kanade.tachiyomi.animesource.model.AnimeFilterList
import eu.kanade.tachiyomi.data.testutil.FakePreferenceStore
import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.source.model.Filter
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.ui.browse.SourceFilterCopy
import eu.kanade.tachiyomi.ui.browse.manga.migration.MangaMigrationFlags
import eu.kanade.tachiyomi.ui.browse.manga.source.globalsearch.MangaSearchItemResult
import eu.kanade.tachiyomi.ui.browse.manga.source.globalsearch.MangaSearchStateLogic
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import mihon.domain.migration.model.MigrationFlag
import org.junit.jupiter.api.Test

class GlobalSearchLogicTest {

    private fun source(id: Long): CatalogueSource = object : CatalogueSource {
        override val id = id
        override val name = "Source $id"
        override val lang = "en"
        override val supportsLatest = true
        override fun getFilterList() = FilterList()
    }

    @Test
    fun `progress counts finished sources and total counts result groups`() {
        val ok = source(1)
        val loading = source(2)
        val failed = source(3)
        val items = mapOf(
            ok to MangaSearchItemResult.Success(emptyList()),
            loading to MangaSearchItemResult.Loading,
            failed to MangaSearchItemResult.Error(IllegalStateException("boom")),
        )

        MangaSearchStateLogic.total(items) shouldBe 3
        MangaSearchStateLogic.progress(items) shouldBe 2
    }

    @Test
    fun `only show results hides loading and empty groups`() {
        val ok = source(1)
        val loading = source(2)
        val empty = source(3)
        val items = mapOf(
            ok to MangaSearchItemResult.Success(emptyList()),
            loading to MangaSearchItemResult.Loading,
            empty to MangaSearchItemResult.Success(emptyList()),
        )

        MangaSearchStateLogic.filteredItems(items, onlyShowHasResults = false).size shouldBe 3
        MangaSearchStateLogic.filteredItems(items, onlyShowHasResults = true).size shouldBe 0
    }

    @Test
    fun `one slow source times out without stopping a fast source`(): Unit = runBlocking {
        val fast = runSourceSearchWithTimeout(1_000) { "ok" }
        fast shouldBe "ok"

        val error = runCatching {
            runSourceSearchWithTimeout(20) {
                delay(200)
                "late"
            }
        }.exceptionOrNull()

        error.shouldBeInstanceOf<TimeoutCancellationException>()
        Unit
    }

    @Test
    fun `global search source filter choice is saved for manga and anime`() {
        val store = FakePreferenceStore()
        val preferences = SourcePreferences(store)

        preferences.globalMangaSearchPinnedOnly().get() shouldBe true
        preferences.globalAnimeSearchPinnedOnly().get() shouldBe true

        preferences.globalMangaSearchPinnedOnly().set(false)
        preferences.globalAnimeSearchPinnedOnly().set(false)

        val reloaded = SourcePreferences(store)
        reloaded.globalMangaSearchPinnedOnly().get() shouldBe false
        reloaded.globalAnimeSearchPinnedOnly().get() shouldBe false
    }

    @Test
    fun `filter copy snapshots values into fresh defaults and clamps bad values`() {
        val from = FilterList(
            TestText("text", "value"),
            TestCheckBox("check", true),
            TestTriState("tri", Filter.TriState.STATE_EXCLUDE),
            TestSelect("select", 99),
            TestGroup("group", listOf(TestText("nested", "inside"))),
            TestSort("sort", Filter.Sort.Selection(99, false)),
        )
        val into = defaultMangaFilters()

        SourceFilterCopy.manga(from, into)

        (into[0] as TestText).state shouldBe "value"
        (into[1] as TestCheckBox).state shouldBe true
        (into[2] as TestTriState).state shouldBe Filter.TriState.STATE_EXCLUDE
        (into[3] as TestSelect).state shouldBe 1
        val group = into[4] as TestGroup
        (group.state.single() as TestText).state shouldBe "inside"
        (into[5] as TestSort).state shouldBe Filter.Sort.Selection(1, false)

        (from[0] as TestText).state = "changed"
        (into[0] as TestText).state shouldBe "value"
    }

    @Test
    fun `anime filter copy snapshots values into fresh defaults`() {
        val from = AnimeFilterList(
            TestAnimeText("text", "value"),
            TestAnimeTriState("tri", 99),
        )
        val into = AnimeFilterList(
            TestAnimeText("text"),
            TestAnimeTriState("tri"),
        )

        SourceFilterCopy.anime(from, into)

        (into[0] as TestAnimeText).state shouldBe "value"
        (into[1] as TestAnimeTriState).state shouldBe 99
    }

    @Test
    fun `migration dialog flags map to shared migration flags`() {
        val none = MangaMigrationFlags.toMigrationFlags(0)
        none shouldContain MigrationFlag.TRACK
        none shouldContain MigrationFlag.EXTRA
        none shouldNotContain MigrationFlag.EPISODES
        none shouldNotContain MigrationFlag.CATEGORY
        none shouldNotContain MigrationFlag.REMOVE_DOWNLOAD

        val all = MangaMigrationFlags.toMigrationFlags(0b11111)
        all shouldContain MigrationFlag.EPISODES
        all shouldContain MigrationFlag.CATEGORY
        all shouldContain MigrationFlag.CUSTOM_COVER
        all shouldContain MigrationFlag.REMOVE_DOWNLOAD
    }

    private fun defaultMangaFilters() = FilterList(
        TestText("text"),
        TestCheckBox("check"),
        TestTriState("tri"),
        TestSelect("select"),
        TestGroup("group", listOf(TestText("nested"))),
        TestSort("sort"),
    )

    private class TestText(name: String, state: String = "") : Filter.Text(name, state)
    private class TestCheckBox(name: String, state: Boolean = false) : Filter.CheckBox(name, state)
    private class TestTriState(name: String, state: Int = Filter.TriState.STATE_IGNORE) :
        Filter.TriState(name, state)
    private class TestSelect(name: String, state: Int = 0) : Filter.Select<String>(name, arrayOf("A", "B"), state)
    private class TestGroup(name: String, state: List<Filter<*>>) : Filter.Group<Filter<*>>(name, state)
    private class TestSort(name: String, state: Selection? = null) :
        Filter.Sort(name, arrayOf("A", "B"), state)

    private class TestAnimeText(name: String, state: String = "") : AnimeFilter.Text(name, state)
    private class TestAnimeTriState(name: String, state: Int = AnimeFilter.TriState.STATE_IGNORE) :
        AnimeFilter.TriState(name, state)
}
