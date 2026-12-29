package eu.kanade.tachiyomi.ui.browse

import eu.kanade.tachiyomi.animesource.model.AnimeFilter
import eu.kanade.tachiyomi.animesource.model.AnimeFilterList
import eu.kanade.tachiyomi.source.model.Filter
import eu.kanade.tachiyomi.source.model.FilterList
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/**
 * Checks that the browse filter sheet values are copied into the fresh default filter list that
 * the pager uses, so applying two filters reloads with both and a new list object is returned.
 */
class SourceFilterCopyTest {

    private class Text(name: String, state: String = "") : Filter.Text(name, state)
    private class CheckBox(name: String, state: Boolean = false) : Filter.CheckBox(name, state)
    private class TriState(name: String, state: Int = Filter.TriState.STATE_IGNORE) :
        Filter.TriState(name, state)
    private class Select(name: String, state: Int = 0) :
        Filter.Select<String>(name, arrayOf("Popular", "Latest", "New"), state)
    private class Group(name: String, state: List<Filter<*>>) : Filter.Group<Filter<*>>(name, state)
    private class Sort(name: String, state: Selection? = null) :
        Filter.Sort(name, arrayOf("Score", "Name"), state)

    private class AText(name: String, state: String = "") : AnimeFilter.Text(name, state)
    private class ATriState(name: String, state: Int = AnimeFilter.TriState.STATE_IGNORE) :
        AnimeFilter.TriState(name, state)
    private class ACheckBox(name: String, state: Boolean = false) : AnimeFilter.CheckBox(name, state)
    private class ASelect(name: String, state: Int = 0) :
        AnimeFilter.Select<String>(name, arrayOf("Popular", "Latest"), state)
    private class ASort(name: String, state: Selection? = null) :
        AnimeFilter.Sort(name, arrayOf("Score", "Name"), state)

    private fun defaultMangaFilters() = FilterList(
        Text("Title"),
        CheckBox("Complete"),
        TriState("Scanlator"),
        Select("Order"),
        Sort("Sort"),
        Group("Tags", listOf(TriState("Action"), CheckBox("Comedy"))),
    )

    @Test
    fun `copies two changed manga filters into a new list`() {
        val edited = defaultMangaFilters()
        (edited[0] as Text).state = "dragon"
        (edited[4] as Sort).state = Filter.Sort.Selection(1, false)

        val fresh = defaultMangaFilters()
        val applied = SourceFilterCopy.manga(edited, fresh)

        applied shouldBe fresh
        (applied[0] as Text).state shouldBe "dragon"
        (applied[4] as Sort).state shouldBe Filter.Sort.Selection(1, false)
        // The new default list is untouched.
        (defaultMangaFilters()[0] as Text).state shouldBe ""
        (defaultMangaFilters()[4] as Sort).state shouldBe null
    }

    @Test
    fun `copies checkbox tristate and select values`() {
        val edited = defaultMangaFilters()
        (edited[1] as CheckBox).state = true
        (edited[2] as TriState).state = Filter.TriState.STATE_INCLUDE
        (edited[3] as Select).state = 2

        val applied = SourceFilterCopy.manga(edited, defaultMangaFilters())
        (applied[1] as CheckBox).state shouldBe true
        (applied[2] as TriState).state shouldBe Filter.TriState.STATE_INCLUDE
        (applied[3] as Select).state shouldBe 2
    }

    @Test
    fun `select and sort indexes are clamped to the default values`() {
        val edited = defaultMangaFilters()
        (edited[3] as Select).state = 9
        (edited[4] as Sort).state = Filter.Sort.Selection(7, true)

        val applied = SourceFilterCopy.manga(edited, defaultMangaFilters())
        (applied[3] as Select).state shouldBe 2
        (applied[4] as Sort).state shouldBe Filter.Sort.Selection(1, true)
    }

    @Test
    fun `copies nested group filters`() {
        val edited = defaultMangaFilters()
        val group = edited[5] as Group
        (group.state[0] as TriState).state = Filter.TriState.STATE_EXCLUDE
        (group.state[1] as CheckBox).state = true

        val applied = SourceFilterCopy.manga(edited, defaultMangaFilters())
        val appliedGroup = applied[5] as Group
        (appliedGroup.state[0] as TriState).state shouldBe Filter.TriState.STATE_EXCLUDE
        (appliedGroup.state[1] as CheckBox).state shouldBe true
    }

    @Test
    fun `shorter source list keeps default values and does not crash`() {
        val edited = FilterList(Text("Title"), CheckBox("Complete"))
        (edited[0] as Text).state = "one piece"
        (edited[1] as CheckBox).state = true

        val applied = SourceFilterCopy.manga(edited, defaultMangaFilters())
        applied.size shouldBe 6
        (applied[0] as Text).state shouldBe "one piece"
        (applied[1] as CheckBox).state shouldBe true
        (applied[2] as TriState).state shouldBe Filter.TriState.STATE_IGNORE
    }

    @Test
    fun `copies anime filters and clamps the anime sort index`() {
        fun animeFilters() = AnimeFilterList(
            AText("Title"),
            ATriState("Genre"),
            ACheckBox("Finished"),
            ASelect("Order"),
            ASort("Sort"),
        )

        val edited = animeFilters()
        (edited[0] as AText).state = "naruto"
        (edited[1] as ATriState).state = AnimeFilter.TriState.STATE_INCLUDE
        (edited[2] as ACheckBox).state = true
        (edited[3] as ASelect).state = 5
        (edited[4] as ASort).state = AnimeFilter.Sort.Selection(4, false)

        val applied = SourceFilterCopy.anime(edited, animeFilters())
        (applied[0] as AText).state shouldBe "naruto"
        (applied[1] as ATriState).state shouldBe AnimeFilter.TriState.STATE_INCLUDE
        (applied[2] as ACheckBox).state shouldBe true
        (applied[3] as ASelect).state shouldBe 1
        (applied[4] as ASort).state shouldBe AnimeFilter.Sort.Selection(1, false)
    }
}
