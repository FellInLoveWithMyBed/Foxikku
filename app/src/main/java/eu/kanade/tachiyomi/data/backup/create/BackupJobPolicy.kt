package eu.kanade.tachiyomi.data.backup.create

internal enum class BackupJobDecision {
    RUN,
    SKIP_RESTORE_RUNNING,
    FAIL_NO_LOCATION,
}

/**
 * A scheduled backup that meets a running restore is skipped for this run and returns success,
 * so it is not retried again and again. Manual backups still run.
 */
internal fun decideBackupJob(
    isAutoBackup: Boolean,
    restoreRunning: Boolean,
    hasLocation: Boolean,
): BackupJobDecision {
    return when {
        isAutoBackup && restoreRunning -> BackupJobDecision.SKIP_RESTORE_RUNNING
        !hasLocation -> BackupJobDecision.FAIL_NO_LOCATION
        else -> BackupJobDecision.RUN
    }
}
