package ro.tudoras11.mindscroll.sync

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class SyncSchedulerTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Before fun setUp() = WorkManagerTestInitHelper.initializeTestWorkManager(
        context, Configuration.Builder().setExecutor(SynchronousExecutor()).build(),
    )

    private fun works(name: String) = WorkManager.getInstance(context).getWorkInfosForUniqueWork(name).get()

    /** Bug: Android pornește procesul și pentru sync-ul periodic, iar pornirea mai lansa unul în paralel. */
    @Test fun process_start_only_schedules_the_periodic_sync() {
        SyncScheduler.schedule(context)
        assertEquals(1, works("content-sync").size)
        assertEquals(0, works("content-sync-start").size)
    }

    @Test fun opening_the_app_syncs_once() {
        SyncScheduler.syncOnOpen(context)
        assertEquals(1, works("content-sync-start").size)
    }
}
