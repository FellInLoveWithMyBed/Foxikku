package eu.kanade.tachiyomi.data.source.manga

import eu.kanade.tachiyomi.source.model.Filter
import eu.kanade.tachiyomi.source.model.FilterList
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Test

class SavedSearchFiltersTest {

    @Test
    fun `saved filters round trip through filters json`() {
        val saved = FilterList(
            TestText("text", "query"),
            TestCheckBox("check", true),
            TestTriState("tri", Filter.TriState.STATE_EXCLUDE),
            TestSelect("select", 1),
            TestGroup("group", listOf(TestText("nested", "value"))),
            TestSort("sort", Filter.Sort.Selection(1, false)),
        )

        val encoded = SavedSearchFilters.encode(saved)!!
        val json = Json.parseToJsonElement(encoded).jsonArray

        json.size shouldBe 6
        json[0].jsonObject.getValue("state").jsonPrimitive.content shouldBe "query"
        json[1].jsonObject.getValue("state").jsonPrimitive.boolean shouldBe true
        json[2].jsonObject.getValue("state").jsonPrimitive.int shouldBe Filter.TriState.STATE_EXCLUDE
        json[3].jsonObject.getValue("state").jsonPrimitive.int shouldBe 1
        val group = json[4].jsonObject.getValue("state").jsonArray
        group.single().jsonObject.getValue("state").jsonPrimitive.content shouldBe "value"
        val sort = json[5].jsonObject.getValue("state").jsonObject
        sort.getValue("index").jsonPrimitive.int shouldBe 1
        sort.getValue("ascending").jsonPrimitive.boolean shouldBe false

        val defaults = defaultFilters()
        val restored = SavedSearchFilters.decode(encoded, { defaults })

        (restored[0] as TestText).state shouldBe "query"
        (restored[1] as TestCheckBox).state shouldBe true
        (restored[2] as TestTriState).state shouldBe Filter.TriState.STATE_EXCLUDE
        (restored[3] as TestSelect).state shouldBe 1
        val restoredGroup = restored[4] as TestGroup
        (restoredGroup.state.single() as TestText).state shouldBe "value"
        (restored[5] as TestSort).state shouldBe Filter.Sort.Selection(1, false)
    }

    @Test
    fun `empty filters encode as null so the column stays empty`() {
        SavedSearchFilters.encode(FilterList()) shouldBe null
    }

    @Test
    fun `missing or invalid filters json returns the default filters`() {
        val defaults = defaultFilters()

        val fromNull = SavedSearchFilters.decode(null) { defaults }
        val fromBlank = SavedSearchFilters.decode("  ") { defaults }
        val fromInvalid = SavedSearchFilters.decode("not json") { defaults }

        (fromNull[0] as TestText).state shouldBe ""
        (fromBlank[0] as TestText).state shouldBe ""
        (fromInvalid[0] as TestText).state shouldBe ""
    }

    private fun defaultFilters() = FilterList(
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
}
