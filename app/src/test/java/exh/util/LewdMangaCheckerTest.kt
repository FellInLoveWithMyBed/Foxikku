package exh.util

import eu.kanade.tachiyomi.data.testutil.FakePreferenceStore
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.library.service.LibraryPreferences

class LewdMangaCheckerTest {

    private val eHentaiId = 1713178126840476467L
    private val exHentaiId = 6225928719850211219L
    private val nHentaiId = 7309872737163460316L
    private val normalSource = 100L

    @Test
    fun `normal source with no adult tags is not lewd`() {
        isLewdEntry(normalSource, "MangaDex", listOf("Action", "Comedy")) shouldBe false
    }

    @Test
    fun `adult tags make an entry lewd`() {
        val adultTags = listOf(
            "Hentai",
            "Adult",
            "Smut",
            "Lewd",
            "NSFW",
            "Erotica",
            "Pornographic",
            "Mature",
            "18+",
        )
        adultTags.forEach { tag ->
            isLewdEntry(normalSource, "MangaDex", listOf("Action", tag)) shouldBe true
        }
        isLewdEntry(normalSource, "MangaDex", listOf("hentai")) shouldBe true
    }

    @Test
    fun `non-h tag on a normal source is not lewd`() {
        isLewdEntry(normalSource, "MangaDex", listOf("Non-H")) shouldBe false
    }

    @Test
    fun `lewd source names are lewd without adult tags`() {
        val names = listOf(
            "Hentai Cafe",
            "nhentai",
            "Tsumino",
            "AllPornComic",
            "8muses",
            "HBrowse",
            "Doujins",
            "Pururin",
        )
        names.forEach { name ->
            isLewdEntry(1000L, name, listOf("Action")) shouldBe true
        }
        isLewdEntry(1000L, "Jaimini's Box", listOf("Action")) shouldBe false
    }

    @Test
    fun `e-hentai and nhentai follow the non-h rule`() {
        isLewdEntry(eHentaiId, "E-Hentai", emptyList()) shouldBe true
        isLewdEntry(eHentaiId, "E-Hentai", listOf("Non-H")) shouldBe false
        isLewdEntry(exHentaiId, null, listOf("Action")) shouldBe true
        isLewdEntry(nHentaiId, "NHentai", emptyList()) shouldBe true
        isLewdEntry(nHentaiId, "NHentai", listOf("non-h")) shouldBe false
    }

    @Test
    fun `e-hentai language extensions follow the non-h rule by source name`() {
        val languageExtensionId = 7712345678901234567L
        isLewdEntry(languageExtensionId, "E-Hentai (Something)", listOf("Non-H")) shouldBe false
        isLewdEntry(languageExtensionId, "ExHentai (English)", listOf("Non-H")) shouldBe false
        isLewdEntry(languageExtensionId, "E-Hentai (Something)", listOf("Hentai")) shouldBe true
        isLewdEntry(languageExtensionId, "E-Hentai (Something)", emptyList()) shouldBe true
    }

    @Test
    fun `old and known lewd source ids are lewd`() {
        isLewdEntry(6906L, "Some old source", emptyList()) shouldBe true
        isLewdEntry(6904L, "Some old source", emptyList()) shouldBe false
        isLewdEntry(2221515250486218861L, null, emptyList()) shouldBe true
    }

    @Test
    fun `isEhBasedSource checks ids and names`() {
        isEhBasedSource(eHentaiId, null) shouldBe true
        isEhBasedSource(exHentaiId, null) shouldBe true
        isEhBasedSource(42L, "E-Hentai (Something)") shouldBe true
        isEhBasedSource(42L, "ExHentai") shouldBe true
        isEhBasedSource(42L, "MangaDex") shouldBe false
        isEhBasedSource(42L, null) shouldBe false
    }

    @Test
    fun `library lewd filter defaults to off and can be toggled`() {
        val preferences = LibraryPreferences(FakePreferenceStore())
        preferences.filterLewd().get() shouldBe TriState.DISABLED
        preferences.filterLewd().set(TriState.ENABLED_IS)
        preferences.filterLewd().get() shouldBe TriState.ENABLED_IS
        preferences.filterLewd().set(TriState.DISABLED)
        preferences.filterLewd().get() shouldBe TriState.DISABLED
    }
}
