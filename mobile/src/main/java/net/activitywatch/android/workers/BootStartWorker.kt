package net.activitywatch.android.workers

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.work.Worker
import androidx.work.WorkerParameters
import net.activitywatch.android.BackgroundService

/**
 * Starts the foreground service from WorkManager rather than directly from the
 * BOOT_COMPLETED receiver. The job is attributed to JobScheduler instead of the
 * boot broadcast, so Android 15/16's restrictions on foreground services started
 * from BOOT_COMPLETED cannot reject it (the same pattern ntfy uses).
 */
class BootStartWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val serviceIntent = Intent(applicationContext, BackgroundService::class.java).apply {
            putExtra(
                BackgroundService.EXTRA_START_ORIGIN,
                BackgroundService.START_ORIGIN_BOOT,
            )
        }
        return try {
            ContextCompat.startForegroundService(applicationContext, serviceIntent)
            Log.i(TAG, "Started background service after boot")
            Result.success()
        } catch (e: Exception) {
            // ForegroundServiceDidNotStartInTimeException or a start restriction can
            // occur; log and fail without crashing the app.
            Log.e(TAG, "Failed to start background service after boot", e)
            Result.failure()
        }
    }

    companion object {
        private const val TAG = "BootStartWorker"
        const val UNIQUE_WORK_NAME = "BootStartWorker"
    }
}
