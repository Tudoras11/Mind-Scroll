package ro.tudoras11.mindscroll.sync

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import ro.tudoras11.mindscroll.data.SelectionRepository
import ro.tudoras11.mindscroll.data.SettingsRepository
import ro.tudoras11.mindscroll.data.StudyRepository
import ro.tudoras11.mindscroll.data.TopicImporter
import ro.tudoras11.mindscroll.data.db.MindScrollDatabase
import ro.tudoras11.mindscroll.data.db.ReviewLogEntity
import ro.tudoras11.mindscroll.data.db.SrsStateEntity
import ro.tudoras11.mindscroll.model.Selection
import ro.tudoras11.mindscroll.srs.Grade
import ro.tudoras11.mindscroll.srs.Sm2Scheduler
import java.io.File
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class DailyReminderTest {
    @get:Rule val tmp = TemporaryFolder()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val db = Room.inMemoryDatabaseBuilder(context, MindScrollDatabase::class.java).allowMainThreadQueries().build()
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val store by lazy { PreferenceDataStoreFactory.create(scope = scope) { File(tmp.root, "settings.preferences_pb") } }
    private val selection by lazy { SelectionRepository(store) }
    private val settings by lazy { SettingsRepository(store) }
    private val now = Instant.parse("2026-12-05T17:00:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)
    private val reminder by lazy { DailyReminder(StudyRepository(db, Sm2Scheduler(), clock), selection, settings, clock) }

    @After fun close() { db.close(); scope.cancel() }

    /** Topicul a: 12 fapte, primele [due] scadente. Topicul b: 5 fapte scadente, dar nealese. Mementoul a fost cerut acum [late] minute. */
    private suspend fun seed(due: Int = 12, late: Long = 0, on: Boolean = true) {
        val importer = TopicImporter(db)
        importer.import(bundle("a", *Array(12) { "A$it" }), "ha")
        importer.import(bundle("b", *Array(5) { "B$it" }), "hb")
        fun state(id: String, at: Instant) = SrsStateEntity(id, 1.0, 2.5, at, 1, 0, now.minusSeconds(90_000))
        val ids = db.contentDao().let { dao -> (1..12).map { "a-f-000$it" }.filter { dao.fact(it) != null } }
        ids.forEachIndexed { i, id -> db.srsDao().upsert(state(id, if (i < due) now.minusSeconds(60) else now.plusSeconds(60))) }
        (1..5).forEach { db.srsDao().upsert(state("b-f-000$it", now.minusSeconds(60))) }
        selection.update { Selection(all = false, topics = setOf("a")) }
        val at = now.atZone(ZoneId.systemDefault()).minusMinutes(late)
        settings.update { it.copy(reminder = on, reminderMinute = at.hour * 60 + at.minute) }
    }

    private suspend fun answered(n: Int) = repeat(n) {
        db.reviewLogDao().insert(ReviewLogEntity(itemId = "x$it", topicId = "a", at = now.minusSeconds(120), grade = Grade.CORRECT, latencyMs = null))
    }

    private suspend fun shown(): List<String> {
        reminder.remind(context)
        return shadowOf(context.getSystemService(NotificationManager::class.java)).allNotifications
            .map { it.extras.getString(Notification.EXTRA_TITLE) + " / " + it.extras.getString(Notification.EXTRA_TEXT) }
    }

    @Test fun counts_due_cards_from_the_chosen_topics() = runTest {
        seed()
        assertEquals(listOf("12 carduri de recapitulat / Circa 3 minute"), shown())
    }

    @Test fun announces_only_what_is_left_of_the_daily_goal() = runTest {
        seed()
        answered(15) // obiectivul implicit e 20
        assertEquals(listOf("5 carduri de recapitulat / Circa 2 minute"), shown())
    }

    @Test fun stays_silent_when_the_goal_is_met() = runTest {
        seed()
        answered(20)
        assertEquals(emptyList(), shown())
    }

    @Test fun stays_silent_with_nothing_due() = runTest {
        seed(due = 0)
        assertEquals(emptyList(), shown())
    }

    @Test fun stays_silent_when_turned_off() = runTest {
        seed(on = false)
        assertEquals(emptyList(), shown())
    }

    /** Android poate amâna lucrarea cu ore: un memento de la 19:00 nu trebuie să sune noaptea. */
    @Test fun skips_a_reminder_that_comes_too_late() = runTest {
        seed(late = 4 * 60)
        assertEquals(emptyList(), shown())
    }

    @Test fun a_small_delay_still_reminds() = runTest {
        seed(late = 2 * 60)
        assertEquals(1, shown().size)
    }

    @Test fun text_agrees_with_the_number() {
        assertEquals("1 card de recapitulat" to "Circa 1 minut", reminderText(1))
        assertEquals("20 de carduri de recapitulat" to "Circa 5 minute", reminderText(20))
    }

    private fun at(local: String) = ZonedDateTime.parse("$local[Europe/Bucharest]")

    @Test fun next_time_is_today_or_tomorrow() {
        assertEquals(Duration.ofHours(1), untilNext(at("2026-12-05T18:00+02:00"), 19 * 60))
        assertEquals(Duration.ofHours(24), untilNext(at("2026-12-05T19:00+02:00"), 19 * 60))
        assertEquals(Duration.ofHours(23), untilNext(at("2026-12-05T20:00+02:00"), 19 * 60))
    }

    @Test fun the_local_hour_stays_the_same_when_the_clocks_change() {
        assertEquals(Duration.ofHours(23), untilNext(at("2027-03-27T19:00+02:00"), 19 * 60))
        assertEquals(Duration.ofHours(25), untilNext(at("2027-10-30T19:00+03:00"), 19 * 60))
    }
}
