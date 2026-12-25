package ro.tudoras11.mindscroll.data

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import ro.tudoras11.mindscroll.data.db.FlagEntity
import ro.tudoras11.mindscroll.data.db.MindScrollDatabase
import ro.tudoras11.mindscroll.data.db.ReviewLogEntity
import ro.tudoras11.mindscroll.data.db.SrsStateEntity
import ro.tudoras11.mindscroll.model.MotionIntensity
import ro.tudoras11.mindscroll.model.Selection
import ro.tudoras11.mindscroll.srs.Grade
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class ProgressBackupTest {
    @get:Rule val tmp = TemporaryFolder()

    private val db = Room.inMemoryDatabaseBuilder(
        ApplicationProvider.getApplicationContext<Context>(), MindScrollDatabase::class.java,
    ).allowMainThreadQueries().build()
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val store = PreferenceDataStoreFactory.create(scope = scope) { File(tmp.root, "settings.preferences_pb") }
    private val selection = SelectionRepository(store)
    private val settings = SettingsRepository(store)
    private val now = Instant.parse("2026-12-05T10:00:00Z")
    private val backup = ProgressBackup(db, selection, settings, Clock.fixed(now, ZoneOffset.UTC))

    private val srsRows = listOf(
        SrsStateEntity("bgp-f-0001", 3.0, 2.5, now.plusSeconds(86_400), 2, 0, now),
        SrsStateEntity("bgp-q-0001", 1.0, 2.3, now, 1, 1, null),
    )

    private suspend fun seed() {
        db.srsDao().insertAll(srsRows)
        db.reviewLogDao().insert(ReviewLogEntity(itemId = "bgp-f-0001", topicId = "bgp", at = now, grade = Grade.KNEW_FACT, latencyMs = 1200))
        db.reviewLogDao().insert(ReviewLogEntity(itemId = "bgp-q-0001", topicId = "bgp", at = now, grade = Grade.WRONG, latencyMs = null))
        db.flagDao().upsert(FlagEntity("bgp-f-0001", now, "greșit"))
        selection.update { Selection(all = false, topics = setOf("bgp")) }
        settings.update { it.copy(dailyGoal = 30, haptics = false, motion = MotionIntensity.REDUCED) }
    }

    @After fun close() { db.close(); scope.cancel() }

    @Test fun export_wipe_import_restores_progress() = runTest {
        seed()
        val out = ByteArrayOutputStream()
        backup.export(out)

        db.srsDao().clear(); db.reviewLogDao().clear(); db.flagDao().clear()
        selection.update { Selection() }
        settings.update { Settings() }

        val result = backup.import(out.toByteArray().inputStream())
        assertEquals(ImportResult.Ok(2, 2, 1), result)
        assertEquals(srsRows.sortedBy { it.itemId }, db.srsDao().observeAll().first().sortedBy { it.itemId })
        assertEquals(2, db.reviewLogDao().all().first().size)
        assertEquals(listOf(FlagEntity("bgp-f-0001", now, "greșit")), db.flagDao().all().first())
        assertEquals(Selection(all = false, topics = setOf("bgp")), selection.selection.first())
        assertEquals(Settings(30, false, MotionIntensity.REDUCED), settings.settings.first())
    }

    /** Permisiunea și programarea țin de telefon: un backup nu pornește și nu oprește notificări. */
    @Test fun import_keeps_the_reminder_of_this_phone() = runTest {
        settings.update { it.copy(reminder = false, reminderMinute = 8 * 60) }
        val out = ByteArrayOutputStream()
        backup.export(out)
        settings.update { it.copy(dailyGoal = 50, reminder = true, reminderMinute = 21 * 60) }
        backup.import(out.toByteArray().inputStream())
        assertEquals(Settings(reminder = true, reminderMinute = 21 * 60), settings.settings.first())
    }

    @Test fun newer_version_is_rejected_and_changes_nothing() = runTest {
        seed()
        val result = backup.import("""{"version":3,"exportedAt":"x","srs":[],"reviewLog":[],"flags":[],"selection":{},"settings":{}}""".byteInputStream())
        assertIs<ImportResult.Error>(result)
        assertEquals(2, db.srsDao().observeAll().first().size)
        assertEquals(2, db.reviewLogDao().all().first().size)
        assertEquals(30, settings.settings.first().dailyGoal)
    }

    /** O aplicație cu backup v1 nu știe `FORGOT_FACT`: versiunea îi spune să se actualizeze, nu că fișierul e stricat. */
    @Test fun forgotten_facts_are_exported_as_version_2() = runTest {
        db.reviewLogDao().insert(ReviewLogEntity(itemId = "bgp-f-0001", topicId = "bgp", at = now, grade = Grade.FORGOT_FACT, latencyMs = null))
        val out = ByteArrayOutputStream()
        backup.export(out)
        assertTrue("\"version\":2" in out.toString(), out.toString())
        assertIs<ImportResult.Ok>(backup.import(out.toByteArray().inputStream()))
        assertEquals(listOf(Grade.FORGOT_FACT), db.reviewLogDao().all().first().map { it.grade })
    }

    @Test fun version_1_is_still_imported() = runTest {
        val result = backup.import(
            """{"version":1,"exportedAt":"x","srs":[{"itemId":"a","intervalDays":14.0,"ease":2.5,"dueAt":5,"reps":1,"lapses":0,"lastReviewedAt":4}],
            "reviewLog":[{"id":1,"itemId":"a","topicId":"t","at":4,"grade":"KNEW_FACT","latencyMs":null}],"flags":[],"selection":{},"settings":{}}""".byteInputStream(),
        )
        assertEquals(ImportResult.Ok(1, 1, 0), result)
    }

    @Test fun garbage_is_rejected() = runTest {
        assertIs<ImportResult.Error>(backup.import("nu e json".byteInputStream()))
    }
}
