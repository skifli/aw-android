package net.activitywatch.android.watcher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import net.activitywatch.android.widget.AsyncBroadcast
import net.activitywatch.android.workers.BootStartWorker

private const val TAG = "AlarmReceiver"

/** The receiver's heartbeat/completion path, with its existing unbounded IO lifetime. */
internal fun launchAlarmHeartbeats(
    finish: () -> Unit,
    scope: CoroutineScope = CoroutineScope(Dispatchers.IO),
    log: (String, Throwable?) -> Unit = { message, error -> Log.e(TAG, message, error); Unit },
    work: suspend () -> Unit,
): Job {
    val once = AsyncBroadcast.FinishOnce(finish, log)
    return scope.launch {
        try {
            work()
        } catch (e: Exception) {
            log("Failed to send heartbeats from alarm", e)
        } finally {
            once.finish()
        }
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Log.w(TAG, "AlarmReceiver called")
        val usw = UsageStatsWatcher(context)
        if (intent.action == "android.intent.action.BOOT_COMPLETED") {
            Log.w(TAG, "Received BOOT_COMPLETED, setting up alarm and enqueueing background service start")
            usw.setupAlarm()
            // Do not start the foreground service directly here: Android 15/16 may reject
            // FGS starts attributed to BOOT_COMPLETED. WorkManager's job runs under a
            // different attribution, which is allowed (same pattern as ntfy).
            WorkManager.getInstance(context).enqueueUniqueWork(
                BootStartWorker.UNIQUE_WORK_NAME,
                ExistingWorkPolicy.KEEP,
                OneTimeWorkRequestBuilder<BootStartWorker>().build(),
            )
        } else if (intent.action == "net.activitywatch.android.watcher.LOG_DATA") {
            Log.w(TAG, "Action ${intent.action}, running sendHeartbeats")
            if (UsageStatsWatcher.isUsageAllowed(context)) {
                val pendingResult = goAsync()
                launchAlarmHeartbeats(finish = pendingResult::finish) {
                    usw.sendHeartbeatsSuspend()
                }
            }
        } else {
            Log.w(TAG, "Unknown intent $intent with action ${intent.action}, doing nothing")
        }
    }
}
