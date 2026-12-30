package eu.kanade.tachiyomi.data.sync

import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import org.junit.jupiter.api.Test

class SyncDataJobTest {

    @Test
    fun `a one-time auto sync does not use the periodic work name`() {
        SyncDataJob.startNowWorkName(manual = false) shouldNotBe SyncDataJob.autoWorkName()
    }

    @Test
    fun `a manual sync has its own work name and is not the one-time auto name`() {
        SyncDataJob.startNowWorkName(manual = true) shouldBe SyncDataJob.TAG_MANUAL
        SyncDataJob.startNowWorkName(manual = true) shouldNotBe SyncDataJob.startNowWorkName(manual = false)
    }

    @Test
    fun `the one-time auto sync carries the tag that stop checks`() {
        val tags = SyncDataJob.startNowTags(manual = false)

        tags shouldContain SyncDataJob.TAG_AUTO
        tags shouldContain SyncDataJob.startNowWorkName(manual = false)
        SyncDataJob.isPeriodicAutoSync(tags.toSet()) shouldBe false
    }

    @Test
    fun `a scheduled auto sync and a manual sync are not treated as a one-time auto sync`() {
        SyncDataJob.isPeriodicAutoSync(setOf(SyncDataJob.TAG_JOB, SyncDataJob.TAG_AUTO)) shouldBe true
        SyncDataJob.isPeriodicAutoSync(SyncDataJob.startNowTags(manual = true).toSet()) shouldBe false
    }
}
