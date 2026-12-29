package eu.kanade.core.util

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.time.LocalDate

/**
 * Checks the day separator rule used by the manga and anime history lists:
 * a header goes before the first item of each day, and no header goes between two items of the same day.
 */
class HistorySeparatorTest {

    private data class Row(val id: Long, val day: LocalDate)

    private sealed interface Model {
        data class Item(val row: Row) : Model
        data class Header(val day: LocalDate) : Model
    }

    private fun List<Row>.toModels(): List<Model> {
        return map { Model.Item(it) }
            .insertSeparators { before, after ->
                val beforeDate = (before as? Model.Item)?.row?.day
                val afterDate = (after as? Model.Item)?.row?.day
                when {
                    beforeDate != afterDate && afterDate != null -> Model.Header(afterDate)
                    else -> null
                }
            }
    }

    @Test
    fun `empty history has no models`() {
        emptyList<Row>().toModels() shouldBe emptyList()
    }

    @Test
    fun `a single row gets one header above it`() {
        val day = LocalDate.of(2026, 12, 29)
        val result = listOf(Row(1, day)).toModels()
        result shouldBe listOf(Model.Header(day), Model.Item(Row(1, day)))
    }

    @Test
    fun `rows of the same day share one header`() {
        val day = LocalDate.of(2026, 12, 29)
        val result = listOf(Row(3, day), Row(2, day), Row(1, day)).toModels()
        result shouldBe listOf(
            Model.Header(day),
            Model.Item(Row(3, day)),
            Model.Item(Row(2, day)),
            Model.Item(Row(1, day)),
        )
    }

    @Test
    fun `newest first order is kept and a new header starts each new day`() {
        val today = LocalDate.of(2026, 12, 29)
        val yesterday = LocalDate.of(2026, 12, 28)
        val result = listOf(Row(4, today), Row(3, today), Row(2, yesterday), Row(1, yesterday)).toModels()
        result shouldBe listOf(
            Model.Header(today),
            Model.Item(Row(4, today)),
            Model.Item(Row(3, today)),
            Model.Header(yesterday),
            Model.Item(Row(2, yesterday)),
            Model.Item(Row(1, yesterday)),
        )
    }

    @Test
    fun `every row of a different day gets its own header`() {
        val first = LocalDate.of(2026, 12, 29)
        val second = LocalDate.of(2026, 12, 28)
        val third = LocalDate.of(2026, 12, 27)
        val result = listOf(Row(3, first), Row(2, second), Row(1, third)).toModels()
        result shouldBe listOf(
            Model.Header(first),
            Model.Item(Row(3, first)),
            Model.Header(second),
            Model.Item(Row(2, second)),
            Model.Header(third),
            Model.Item(Row(1, third)),
        )
    }
}
