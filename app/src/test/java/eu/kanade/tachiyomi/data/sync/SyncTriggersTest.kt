package eu.kanade.tachiyomi.data.sync

import eu.kanade.domain.sync.SyncPreferences
import eu.kanade.tachiyomi.data.sync.models.SyncTriggerOptions
import eu.kanade.tachiyomi.data.testutil.FakePreferenceStore
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class SyncTriggersTest {

    @Test
    fun `no trigger starts a sync while sync is off`() {
        val preferences = preferences(
            service = 0,
            options = SyncTriggerOptions(
                syncOnChapterSeen = true,
                syncOnChapterOpen = true,
                syncOnAppStart = true,
                syncOnAppResume = true,
            ),
        )

        SyncTriggers.isTriggerEnabled(preferences, SyncTriggerOptions::syncOnChapterSeen) shouldBe false
        SyncTriggers.isTriggerEnabled(preferences, SyncTriggerOptions::syncOnChapterOpen) shouldBe false
        SyncTriggers.isTriggerEnabled(preferences, SyncTriggerOptions::syncOnAppStart) shouldBe false
        SyncTriggers.isTriggerEnabled(preferences, SyncTriggerOptions::syncOnAppResume) shouldBe false
    }

    @Test
    fun `each trigger follows only its own switch`() {
        val chapterSeen = preferences(options = SyncTriggerOptions(syncOnChapterSeen = true))
        SyncTriggers.isTriggerEnabled(chapterSeen, SyncTriggerOptions::syncOnChapterSeen) shouldBe true
        SyncTriggers.isTriggerEnabled(chapterSeen, SyncTriggerOptions::syncOnChapterOpen) shouldBe false
        SyncTriggers.isTriggerEnabled(chapterSeen, SyncTriggerOptions::syncOnAppStart) shouldBe false
        SyncTriggers.isTriggerEnabled(chapterSeen, SyncTriggerOptions::syncOnAppResume) shouldBe false

        val chapterOpen = preferences(options = SyncTriggerOptions(syncOnChapterOpen = true))
        SyncTriggers.isTriggerEnabled(chapterOpen, SyncTriggerOptions::syncOnChapterSeen) shouldBe false
        SyncTriggers.isTriggerEnabled(chapterOpen, SyncTriggerOptions::syncOnChapterOpen) shouldBe true

        val appStart = preferences(options = SyncTriggerOptions(syncOnAppStart = true))
        SyncTriggers.isTriggerEnabled(appStart, SyncTriggerOptions::syncOnAppStart) shouldBe true
        SyncTriggers.isTriggerEnabled(appStart, SyncTriggerOptions::syncOnAppResume) shouldBe false

        val appResume = preferences(options = SyncTriggerOptions(syncOnAppResume = true))
        SyncTriggers.isTriggerEnabled(appResume, SyncTriggerOptions::syncOnAppResume) shouldBe true
        SyncTriggers.isTriggerEnabled(appResume, SyncTriggerOptions::syncOnAppStart) shouldBe false
    }

    @Test
    fun `enabled sync with all triggers off does not start a sync`() {
        val preferences = preferences(service = 3, options = SyncTriggerOptions())

        SyncTriggers.isTriggerEnabled(preferences, SyncTriggerOptions::syncOnChapterSeen) shouldBe false
        SyncTriggers.isTriggerEnabled(preferences, SyncTriggerOptions::syncOnAppStart) shouldBe false
    }

    private fun preferences(
        service: Int = 3,
        options: SyncTriggerOptions = SyncTriggerOptions(),
    ) = SyncPreferences(FakePreferenceStore()).apply {
        syncService().set(service)
        setSyncTriggerOptions(options)
    }
}
