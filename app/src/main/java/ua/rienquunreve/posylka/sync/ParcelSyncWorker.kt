package ua.rienquunreve.posylka.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkRequest
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import ua.rienquunreve.posylka.PosylkaApp
import ua.rienquunreve.posylka.data.prefs.SettingsRepository
import ua.rienquunreve.posylka.notify.ParcelNotifier
import ua.rienquunreve.posylka.widget.updateAllPosylkaWidgets

/**
 * Background WorkManager worker that refreshes all active non-demo parcels via
 * [ua.rienquunreve.posylka.data.repo.ParcelsRepository.refreshAllActive], dispatches
 * status-change notifications via [ParcelNotifier] when enabled, and updates all
 * installed Posylka Glance home-screen widgets via [updateAllPosylkaWidgets].
 */
class ParcelSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? PosylkaApp ?: return Result.failure()
        val container = app.container

        return try {
            val changes = container.parcels.refreshAllActive()
            val settings = container.settings.current()

            if (settings.notificationsEnabled && changes.isNotEmpty()) {
                val notifier = ParcelNotifier(applicationContext)
                notifier.notifyStatusChanges(changes)
            }

            requestWidgetUpdate(applicationContext)
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            if (runAttemptCount < MAX_RETRY_ATTEMPTS) {
                Result.retry()
            } else {
                Result.failure()
            }
        }
    }

    companion object {
        const val PERIODIC_WORK_NAME = "posylka_periodic_parcel_sync"
        const val ONE_TIME_WORK_NAME = "posylka_immediate_parcel_sync"
        const val WORK_TAG = "posylka_parcel_sync"
        const val DEFAULT_INTERVAL_MINUTES = 60
        const val MIN_INTERVAL_MINUTES = SettingsRepository.MIN_SYNC_INTERVAL_MINUTES

        private const val MAX_RETRY_ATTEMPTS = 3

        /**
         * Schedules or updates the periodic background parcel sync using
         * [ExistingPeriodicWorkPolicy.UPDATE] and [NetworkType.CONNECTED].
         */
        fun schedule(
            context: Context,
            intervalMinutes: Int = DEFAULT_INTERVAL_MINUTES,
        ) {
            val clampedMinutes = intervalMinutes
                .toLong()
                .coerceAtLeast(MIN_INTERVAL_MINUTES.toLong())

            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = PeriodicWorkRequestBuilder<ParcelSyncWorker>(
                clampedMinutes,
                TimeUnit.MINUTES,
            )
                .setConstraints(constraints)
                .setBackoffCriteria(
                    BackoffPolicy.EXPONENTIAL,
                    WorkRequest.MIN_BACKOFF_MILLIS,
                    TimeUnit.MILLISECONDS,
                )
                .addTag(WORK_TAG)
                .build()

            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request,
            )
        }

        /** Enqueues an immediate one-time sync when network connectivity is available. */
        fun enqueueNow(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = OneTimeWorkRequestBuilder<ParcelSyncWorker>()
                .setConstraints(constraints)
                .setBackoffCriteria(
                    BackoffPolicy.EXPONENTIAL,
                    WorkRequest.MIN_BACKOFF_MILLIS,
                    TimeUnit.MILLISECONDS,
                )
                .addTag(WORK_TAG)
                .build()

            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                ONE_TIME_WORK_NAME,
                ExistingWorkPolicy.KEEP,
                request,
            )
        }

        /** Cancels the scheduled periodic background parcel sync. */
        fun cancelScheduled(context: Context) {
            WorkManager.getInstance(context.applicationContext)
                .cancelUniqueWork(PERIODIC_WORK_NAME)
        }

        /** Refreshes all active Posylka Glance home-screen widgets safely. */
        suspend fun requestWidgetUpdate(context: Context) {
            try {
                updateAllPosylkaWidgets(context.applicationContext)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Ignore widget refresh failures in headless/test environments.
            }
        }
    }
}
