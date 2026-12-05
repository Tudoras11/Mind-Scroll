package ro.tudoras11.mindscroll.data

import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import ro.tudoras11.mindscroll.data.db.MIGRATION_1_2
import ro.tudoras11.mindscroll.data.db.MindScrollDatabase
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class MigrationTest {
    @get:Rule val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), MindScrollDatabase::class.java)

    @Test fun migrate1To2_keeps_progress_and_adds_courses() {
        helper.createDatabase("m.db", 1).use {
            it.execSQL("INSERT INTO srs_state VALUES ('bgp-f-0001', 3.0, 2.5, 1000, 2, 0, 900)")
            it.execSQL("INSERT INTO topics VALUES ('bgp', 'networking', 'BGP', NULL, 'x', 1, '{}', '[]', 'h-vechi', 1)")
        }
        helper.runMigrationsAndValidate("m.db", 2, true, MIGRATION_1_2).use { db ->
            db.query("SELECT itemId FROM srs_state").use { c -> c.moveToFirst(); assertEquals("bgp-f-0001", c.getString(0)) }
            // Hash golit: sync-ul reimportă topicurile, ca să aducă și cursurile ignorate de aplicația veche.
            db.query("SELECT hash FROM topics").use { c -> c.moveToFirst(); assertEquals("", c.getString(0)) }
            db.query("SELECT COUNT(*) FROM courses").use { c -> c.moveToFirst(); assertEquals(0, c.getInt(0)) }
        }
    }
}
