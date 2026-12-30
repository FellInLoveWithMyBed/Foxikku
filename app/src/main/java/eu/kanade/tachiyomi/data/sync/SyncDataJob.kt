// FOX -->
package eu.kanade.tachiyomi.data.sync

import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkQuery
import androidx.work.WorkerParameters
import eu.kanade.domain.sync.SyncPreferences
import eu.kanade.tachiyomi.data.SyncStatus
import eu.kanade.tachiyomi.data.notification.Notifications
import eu.kanade.tachiyomi.util.system.cancelNotification
import eu.kanade.tachiyomi.util.system.isOnline
import eu.kanade.tachiyomi.util.system.isRunning
import eu.kanade.tachiyomi.util.system.setForegroundSafely
import eu.kanade.tachiyomi.util.system.workManager
import kotlinx.coroutines.CancellationException
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.util.concurrent.TimeUnit

class SyncDataJob(private val context: Context, workerParams: WorkerParameters) :
    CoroutineWorker(context, workerParams) {

    private val notifier = SyncNotifier(context)

    override suspend fun doWork(): Result {
        if (tags.contains(TAG_AUTO)) {
            if (!context.isOnline()) {
                return Result.retry()
            }
            // Find a running manual worker. If one exists, try again later
            if (context.workManager.isRunning(TAG_MANUAL)) {
                return Result.retry()
            }
        }

        setForegroundSafely()

        // FOX --> in-app progress banner
        SyncStatus.start()
        // FOX <--

        return try {
            SyncManager(context).syncData { progress ->
                SyncStatus.updateProgress(progress)
            }
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e)
            notifier.showSyncError(e.message)
            Result.success() // try again next time
        } finally {
            context.cancelNotification(Notifications.ID_BACKUP_PROGRESS)
            // FOX --> in-app progress banner
            SyncStatus.stop()
            // FOX <--
        }
    }

    override suspend fun getForegroundInfo(): ForegroundInfo {
        return ForegroundInfo(
            Notifications.ID_BACKUP_PROGRESS,
            notifier.showSyncProgress().build(),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            } else {
                0
            },
        )
    }

    companion object {
        internal const val TAG_JOB = "SyncDataJob"
        internal const val TAG_AUTO = "$TAG_JOB:auto"
        private const val TAG_NOW = "$TAG_JOB:now"
        const val TAG_MANUAL = "$TAG_JOB:manual"

        // FOX --> work names for the JVM unit tests; the one-time auto sync must not use the periodic name
        internal fun autoWorkName(): String = TAG_AUTO

        internal fun startNowWorkName(manual: Boolean): String = if (manual) TAG_MANUAL else TAG_NOW

        internal fun startNowTags(manual: Boolean): List<String> = if (manual) {
            listOf(TAG_JOB, TAG_MANUAL)
        } else {
            // FOX --> TAG_NOW is also a tag, so stop() finds the one-time auto sync it must not re-enqueue
            listOf(TAG_JOB, TAG_AUTO, TAG_NOW)
            // FOX <--
        }

        internal fun isPeriodicAutoSync(tags: Set<String>): Boolean =
            tags.contains(TAG_AUTO) && !tags.contains(TAG_NOW)
        // FOX <--

        fun isRunning(context: Context): Boolean {
            return context.workManager.isRunning(TAG_JOB)
        }

        fun setupTask(context: Context, prefInterval: Int? = null) {
            val syncPreferences = Injekt.get<SyncPreferences>()
            val interval = prefInterval ?: syncPreferences.syncInterval().get()

            if (interval > 0) {
                val request = PeriodicWorkRequestBuilder<SyncDataJob>(
                    interval.toLong(),
                    TimeUnit.MINUTES,
                    10,
                    TimeUnit.MINUTES,
                )
                    .addTag(TAG_JOB)
                    .addTag(TAG_AUTO)
                    .build()

                context.workManager.enqueueUniquePeriodicWork(TAG_AUTO, ExistingPeriodicWorkPolicy.UPDATE, request)
            } else {
                context.workManager.cancelUniqueWork(TAG_AUTO)
            }
        }

        fun startNow(context: Context, manual: Boolean = false) {
            val wm = context.workManager
            if (wm.isRunning(TAG_JOB)) {
                // Already running either as a scheduled or a manual job
                return
            }
            val request = OneTimeWorkRequestBuilder<SyncDataJob>()
                .apply { startNowTags(manual).forEach { addTag(it) } }
                .build()
            // FOX --> a separate name for the one-time auto sync, so the periodic work with the TAG_AUTO
            // name does not drop it under ExistingWorkPolicy.KEEP
            context.workManager.enqueueUniqueWork(startNowWorkName(manual), ExistingWorkPolicy.KEEP, request)
            // FOX <--
        }

        fun stop(context: Context) {
            val syncPreferences = Injekt.get<SyncPreferences>()
            val syncEnabled = syncPreferences.isSyncEnabled()
            val wm = context.workManager
            val workQuery = WorkQuery.Builder.fromTags(listOf(TAG_JOB, TAG_AUTO, TAG_MANUAL))
                .addStates(listOf(WorkInfo.State.RUNNING))
                .build()
            wm.getWorkInfos(workQuery).get()
                // Should only return one work but just in case
                .forEach {
                    wm.cancelWorkById(it.id)

                    // Re-enqueue cancelled scheduled work, but not a cancelled one-time auto sync
                    if (syncEnabled && isPeriodicAutoSync(it.tags)) {
                        setupTask(context)
                    }
                }
            // FOX --> in-app progress banner
            SyncStatus.stop()
            // FOX <--
        }
    }
}
// FOX <--
