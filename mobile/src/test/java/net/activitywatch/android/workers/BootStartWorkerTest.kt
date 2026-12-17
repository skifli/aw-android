package net.activitywatch.android.workers

import android.app.Application
import android.content.Intent
import androidx.work.WorkManager
import androidx.work.testing.TestWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import java.util.concurrent.Executors
import net.activitywatch.android.BackgroundService
import net.activitywatch.android.watcher.AlarmReceiver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class)
class BootStartWorkerTest {
    private lateinit var app: Application

    @Before
    fun setUp() {
        app = RuntimeEnvironment.getApplication()
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
    }

    @Test
    fun doWork_startsBackgroundServiceWithBootOrigin() {
        val worker = TestWorkerBuilder.from(
            app,
            BootStartWorker::class.java,
            Executors.newSingleThreadExecutor(),
        ).build()

        assertEquals(androidx.work.ListenableWorker.Result.success(), worker.doWork())

        val started = shadowOf(app).nextStartedService
        assertNotNull("BackgroundService was not started", started)
        assertEquals(BackgroundService::class.java.name, started.component?.className)
        assertEquals(
            BackgroundService.START_ORIGIN_BOOT,
            started.getStringExtra(BackgroundService.EXTRA_START_ORIGIN),
        )
    }

    @Test
    fun bootCompletedReceiver_enqueuesBootStartWorker() {
        AlarmReceiver().onReceive(app, Intent(Intent.ACTION_BOOT_COMPLETED))

        val workInfos = WorkManager.getInstance(app)
            .getWorkInfosForUniqueWork(BootStartWorker.UNIQUE_WORK_NAME)
            .get()
        assertEquals(1, workInfos.size)
    }
}
