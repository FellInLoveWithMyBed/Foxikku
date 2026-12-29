package eu.kanade.tachiyomi.data.backup.create

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class BackupJobPolicyTest {

    @Test
    fun `a scheduled backup skips once while a restore runs`() {
        decideBackupJob(
            isAutoBackup = true,
            restoreRunning = true,
            hasLocation = true,
        ) shouldBe BackupJobDecision.SKIP_RESTORE_RUNNING
    }

    @Test
    fun `a manual backup still runs while a restore runs`() {
        decideBackupJob(
            isAutoBackup = false,
            restoreRunning = true,
            hasLocation = true,
        ) shouldBe BackupJobDecision.RUN
    }

    @Test
    fun `a backup without a location fails with a clear result`() {
        decideBackupJob(
            isAutoBackup = true,
            restoreRunning = false,
            hasLocation = false,
        ) shouldBe BackupJobDecision.FAIL_NO_LOCATION
    }

    @Test
    fun `a scheduled backup runs when no restore runs and a location is set`() {
        decideBackupJob(
            isAutoBackup = true,
            restoreRunning = false,
            hasLocation = true,
        ) shouldBe BackupJobDecision.RUN
    }
}
