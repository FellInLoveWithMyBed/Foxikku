package eu.kanade.presentation.category

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class CategoryNameTest {

    private val existing = listOf("Reading", "Later", "  Done  ")

    @Test
    fun `a new category name is trimmed before it is saved`() {
        newCategoryName("  Favs  ", existing) shouldBe "Favs"
    }

    @Test
    fun `a blank category name is rejected`() {
        newCategoryName("", existing) shouldBe null
        newCategoryName("   ", existing) shouldBe null
    }

    @Test
    fun `a name that another category already uses is rejected`() {
        newCategoryName("Reading", existing) shouldBe null
        newCategoryName("  Reading ", existing) shouldBe null
        newCategoryName("Done", existing) shouldBe null
    }

    @Test
    fun `a rename to the same name is not applied`() {
        newCategoryName("Reading", existing, originalName = "Reading") shouldBe null
        newCategoryName(" Reading ", existing, originalName = "Reading") shouldBe null
    }

    @Test
    fun `a rename keeps its own name out of the duplicate check`() {
        newCategoryName("Read", existing, originalName = "Reading") shouldBe "Read"
        newCategoryName("Later", existing, originalName = "Reading") shouldBe null
    }

    @Test
    fun `a rename to a blank name is rejected`() {
        newCategoryName("  ", existing, originalName = "Reading") shouldBe null
    }

    @Test
    fun `taken check ignores the category being renamed`() {
        isCategoryNameTaken("Reading", existing, originalName = "Reading") shouldBe false
        isCategoryNameTaken("Later", existing, originalName = "Reading") shouldBe true
        isCategoryNameTaken("Done", existing, originalName = "Reading") shouldBe true
    }
}
