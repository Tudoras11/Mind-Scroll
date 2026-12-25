package ro.tudoras11.mindscroll.sync

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import ro.tudoras11.mindscroll.data.Settings
import java.time.Duration
import java.time.ZonedDateTime
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

@RunWith(RobolectricTestRunner::class)
class ReminderSchedulerTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val now = ZonedDateTime.parse("2026-12-05T18:00+02:00[Europe/Bucharest]")
    private val on = Settings(reminder = true)

    @Before fun setUp() = WorkManagerTestInitHelper.initializeTestWorkManager(
        context, Configuration.Builder().setExecutor(SynchronousExecutor()).build(),
    )

    private fun waiting() = WorkManager.getInstance(context).getWorkInfosForUniqueWork(ReminderScheduler.WORK).get().filter { it.state == WorkInfo.State.ENQUEUED }

    private fun delays() = waiting().map { Duration.ofMillis(it.initialDelayMillis) }

    @Test fun turning_it_on_waits_until_the_chosen_hour() {
        ReminderScheduler.apply(context, on, now)
        assertEquals(listOf(Duration.ofHours(1)), delays())
    }

    @Test fun a_new_hour_replaces_the_old_one() {
        ReminderScheduler.apply(context, on, now)
        ReminderScheduler.apply(context, on.copy(reminderMinute = 21 * 60), now)
        assertEquals(listOf(Duration.ofHours(3)), delays())
    }

    @Test fun turning_it_off_cancels_it() {
        ReminderScheduler.apply(context, on, now)
        assertEquals(1, waiting().size)
        ReminderScheduler.apply(context, on.copy(reminder = false), now)
        assertEquals(emptyList(), waiting())
    }

    @Test fun the_running_reminder_schedules_the_next_one_without_cancelling_itself() {
        ReminderScheduler.apply(context, on, now)
        val running = waiting().single().id
        ReminderScheduler.scheduleNext(context, on, now.plusHours(1))
        val works = WorkManager.getInstance(context).getWorkInfosForUniqueWork(ReminderScheduler.WORK).get()
        assertEquals(WorkInfo.State.ENQUEUED, works.single { it.id == running }.state)
        assertEquals(Duration.ofHours(24), Duration.ofMillis(works.single { it.id != running }.initialDelayMillis))
    }

    /** Android pornește aplicația și ca să livreze mementoul: pornirea nu are voie să-l reprogrameze. */
    @Test fun app_start_leaves_a_scheduled_reminder_alone() {
        ReminderScheduler.apply(context, on, now)
        val id = waiting().single().id
        ReminderScheduler.ensure(context, on, now.plusHours(1))
        assertEquals(id, waiting().single().id)
    }

    /** De exemplu pe un telefon nou: setările vin din backup, lucrările programate nu. */
    @Test fun app_start_schedules_a_missing_reminder_only_if_it_is_on() {
        ReminderScheduler.ensure(context, on.copy(reminder = false), now)
        assertEquals(emptyList(), waiting())
        ReminderScheduler.ensure(context, on, now)
        assertNotEquals(emptyList(), waiting())
    }
}
