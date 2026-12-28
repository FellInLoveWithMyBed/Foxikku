package eu.kanade.tachiyomi.data.sync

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
}
