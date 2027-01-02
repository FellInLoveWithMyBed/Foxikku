package eu.kanade.tachiyomi.data.guide

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class AnimeGuideMapperTest {

    private fun votes(vararg pairs: Pair<String, Int>) = pairs.map { SeverityBreakdown(it.first, it.second) }

    @Test
    fun `parents guide maps the five categories to the top severity`() {
        val response = ParentsGuideResponse(
            parentsGuide = listOf(
                ParentsGuideCategory(
                    category = "SEXUAL_CONTENT",
                    severityBreakdowns = votes("none" to 10, "mild" to 30, "moderate" to 50, "severe" to 5),
                ),
                ParentsGuideCategory(
                    category = "VIOLENCE",
                    severityBreakdowns = votes("none" to 2, "mild" to 1, "moderate" to 4, "severe" to 90),
                ),
                ParentsGuideCategory(
                    category = "PROFANITY",
                    severityBreakdowns = votes("none" to 46, "mild" to 61, "moderate" to 342, "severe" to 687),
                ),
                ParentsGuideCategory(
                    category = "ALCOHOL_DRUGS",
                    severityBreakdowns = votes("none" to 43, "mild" to 602, "moderate" to 149, "severe" to 23),
                ),
                ParentsGuideCategory(
                    category = "FRIGHTENING_INTENSE_SCENES",
                    severityBreakdowns = votes("none" to 29, "mild" to 151, "moderate" to 504, "severe" to 147),
                ),
            ),
        )

        val guide = mapParentsGuideResponse(response)!!

        guide.nudity shouldBe GuideSeverity.MODERATE
        guide.violence shouldBe GuideSeverity.SEVERE
        guide.profanity shouldBe GuideSeverity.SEVERE
        guide.alcoholDrugs shouldBe GuideSeverity.MILD
        guide.frightening shouldBe GuideSeverity.MODERATE
    }

    @Test
    fun `missing categories and none majorities become none`() {
        val response = ParentsGuideResponse(
            parentsGuide = listOf(
                ParentsGuideCategory(
                    category = "VIOLENCE",
                    severityBreakdowns = votes("none" to 100, "mild" to 20, "moderate" to 5),
                ),
            ),
        )

        val guide = mapParentsGuideResponse(response)!!

        guide.violence shouldBe GuideSeverity.NONE
        guide.nudity shouldBe GuideSeverity.NONE
        guide.profanity shouldBe GuideSeverity.NONE
        guide.alcoholDrugs shouldBe GuideSeverity.NONE
        guide.frightening shouldBe GuideSeverity.NONE
    }

    @Test
    fun `empty parents guide returns null`() {
        mapParentsGuideResponse(ParentsGuideResponse()) shouldBe null
    }

    @Test
    fun `credits keep only actors with a name and skip extra voices`() {
        val response = CreditsResponse(
            credits = listOf(
                ImdbCredit(
                    name = ImdbName(
                        displayName = "Tim Robbins",
                        primaryImage = ImdbImage("https://example.com/tim.jpg"),
                    ),
                    category = "actor",
                    characters = listOf("Andy Dufresne"),
                ),
                ImdbCredit(
                    name = ImdbName(displayName = "Frank Darabont"),
                    category = "director",
                    characters = listOf("Director"),
                ),
                ImdbCredit(
                    name = ImdbName(displayName = "Extra Voices"),
                    category = "actor",
                    characters = listOf("Additional Voices"),
                ),
                ImdbCredit(
                    name = ImdbName(displayName = "Morgan Freeman"),
                    category = "actress",
                    characters = listOf("Ellis Boyd 'Red' Redding"),
                ),
                ImdbCredit(
                    name = ImdbName(displayName = "Tim Robbins"),
                    category = "actor",
                    characters = listOf("Duplicate"),
                ),
            ),
        )

        val cast = mapCreditsResponse(response)

        cast shouldBe listOf(
            CastMember("Tim Robbins", "Andy Dufresne", "https://example.com/tim.jpg"),
            CastMember("Morgan Freeman", "Ellis Boyd 'Red' Redding", null),
        )
    }

    @Test
    fun `match prefers the title type and year`() {
        val candidates = listOf(
            ImdbTitle("tt2560140", "tvSeries", "Attack on Titan", "Shingeki no kyojin", 2013, 2023),
            ImdbTitle("tt6450560", "movie", "Attack on Titan", "Attack on Titan", null, null),
            ImdbTitle(
                "tt33175825",
                "movie",
                "Attack on Titan: The Last Attack",
                "Shingeki no Kyojin: The Last Attack",
                2024,
                null,
            ),
        )

        matchImdbId("Attack on Titan", 2013, candidates) shouldBe "tt2560140"
        matchImdbId("Attack on Titan", 2024, candidates) shouldBe null
        matchImdbId("Shingeki no Kyojin", 2013, candidates) shouldBe "tt2560140"
    }

    @Test
    fun `match returns null when the title is ambiguous without a year`() {
        val candidates = listOf(
            ImdbTitle("tt1", "tvSeries", "Attack on Titan", null, 2013, 2023),
            ImdbTitle("tt2", "movie", "Attack on Titan", null, 2024, null),
        )

        matchImdbId("Attack on Titan", null, candidates) shouldBe null
        matchImdbId("Attack on Titan", 2024, candidates) shouldBe "tt2"
    }

    @Test
    fun `match ignores partial titles and wrong types`() {
        val candidates = listOf(
            ImdbTitle("tt1", "movie", "Attack on Titan Part 1", "Shingeki no kyojin", 2015, null),
            ImdbTitle("tt2", "videoGame", "Attack on Titan", null, 2013, null),
        )

        matchImdbId("Attack on Titan", null, candidates) shouldBe null
    }

    @Test
    fun `match normalizes case and punctuation`() {
        val candidates = listOf(
            ImdbTitle("tt1", "tvSeries", "Re:Zero - Starting Life in Another World", null, 2016, null),
        )

        matchImdbId("re zero starting life in another world", 2016, candidates) shouldBe "tt1"
    }

    @Test
    fun `year hint accepts seconds and milliseconds`() {
        val seconds = 1367366400L
        val millis = seconds * 1000L

        yearFromTimestamp(seconds) shouldBe 2013
        yearFromTimestamp(millis) shouldBe 2013
        yearFromTimestamp(null) shouldBe null
        yearFromTimestamp(-1L) shouldBe null
    }
}
