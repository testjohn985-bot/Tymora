package com.cadence.tasks.data.cleanup

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.cadence.tasks.CadenceApplication
import com.cadence.tasks.data.model.CompletedCleanupDuration
import java.util.concurrent.TimeUnit

/**
 * Offline background worker that permanently deletes completed tasks, reminders
 * (cascading to their subtasks), and expired completion history entries once they
 * exceed the user-configured retention duration.
 *
 * Active, pending, upcoming, and incomplete items—including recurring tasks whose
 * next occurrence is still open—are never touched.
 */
class CompletedCleanupWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            val app = applicationContext as? CadenceApplication ?: return Result.failure()
            app.container.repository.cleanupExpiredCompletedItems()
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}

object CompletedCleanupScheduler {
    private const val PERIODIC_WORK_NAME = "tymora_completed_items_cleanup_periodic"
    private const val IMMEDIATE_WORK_NAME = "tymora_completed_items_cleanup_now"

    fun syncSchedule(
        context: Context,
        enabled: Boolean,
        duration: CompletedCleanupDuration
    ) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        if (!enabled || duration == CompletedCleanupDuration.NEVER) {
            workManager.cancelUniqueWork(PERIODIC_WORK_NAME)
            return
        }

        val intervalHours = when (duration) {
            CompletedCleanupDuration.IMMEDIATELY,
            CompletedCleanupDuration.ONE_DAY,
            CompletedCleanupDuration.THREE_DAYS -> 12L
            CompletedCleanupDuration.SEVEN_DAYS,
            CompletedCleanupDuration.FOURTEEN_DAYS,
            CompletedCleanupDuration.THIRTY_DAYS,
            CompletedCleanupDuration.SIXTY_DAYS,
            CompletedCleanupDuration.NINETY_DAYS -> 24L
            CompletedCleanupDuration.NEVER -> return
        }

        val request = PeriodicWorkRequestBuilder<CompletedCleanupWorker>(
            intervalHours,
            TimeUnit.HOURS
        ).build()

        workManager.enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun runNow(context: Context) {
        val request = OneTimeWorkRequestBuilder<CompletedCleanupWorker>().build()
        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            IMMEDIATE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }
}
