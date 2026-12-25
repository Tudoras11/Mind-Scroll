package ro.tudoras11.mindscroll.data

import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import ro.tudoras11.mindscroll.data.db.MIGRATION_1_2
import ro.tudoras11.mindscroll.data.db.MIGRATION_2_3
import ro.tudoras11.mindscroll.data.db.MIGRATION_3_4
import ro.tudoras11.mindscroll.data.db.MindScrollDatabase
import kotlin.test.assertEquals
import kotlin.test.assertTrue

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

    @Test fun migrate2To3_keeps_progress_and_clears_hashes() {
        helper.createDatabase("m3.db", 2).use {
            it.execSQL("INSERT INTO srs_state VALUES ('bgp-f-0001', 3.0, 2.5, 1000, 2, 0, 900)")
            it.execSQL("INSERT INTO topics VALUES ('bgp', 'networking', 'BGP', NULL, 'x', 1, '{}', '[]', 'h-vechi', 1)")
            it.execSQL("INSERT INTO facts VALUES ('bgp-f-0001', 'bgp', 'Text.', 'Detaliu.', NULL, 0, 1)")
        }
        helper.runMigrationsAndValidate("m3.db", 3, true, MIGRATION_2_3).use { db ->
            db.query("SELECT itemId FROM srs_state").use { c -> c.moveToFirst(); assertEquals("bgp-f-0001", c.getString(0)) }
            // Hash golit: aplicația veche a ignorat schemele, dar a salvat hash-ul.
            db.query("SELECT hash FROM topics").use { c -> c.moveToFirst(); assertEquals("", c.getString(0)) }
            db.query("SELECT text, detail, diagramJson FROM facts").use { c ->
                c.moveToFirst()
                assertEquals("Text.", c.getString(0))
                assertEquals("Detaliu.", c.getString(1))
                assertTrue(c.isNull(2))
            }
        }
    }

    @Test fun migrate3To4_keeps_progress_and_clears_hashes() {
        helper.createDatabase("m4.db", 3).use {
            it.execSQL("INSERT INTO srs_state VALUES ('bgp-f-0001', 3.0, 2.5, 1000, 2, 0, 900)")
            it.execSQL("INSERT INTO topics VALUES ('bgp', 'networking', 'BGP', NULL, 'x', 1, '{}', '[]', 'h-vechi', 1)")
            it.execSQL("INSERT INTO facts VALUES ('bgp-f-0001', 'bgp', 'Text.', 'Detaliu.', NULL, 0, 1, '{\"type\":\"x\"}')")
        }
        helper.runMigrationsAndValidate("m4.db", 4, true, MIGRATION_3_4).use { db ->
            db.query("SELECT itemId, intervalDays, dueAt FROM srs_state").use { c ->
                c.moveToFirst()
                assertEquals("bgp-f-0001", c.getString(0))
                assertEquals(3.0, c.getDouble(1))
                assertEquals(1000, c.getLong(2))
            }
            // Hash golit: aplicația veche a ignorat `hide`, dar a salvat hash-ul.
            db.query("SELECT hash FROM topics").use { c -> c.moveToFirst(); assertEquals("", c.getString(0)) }
            db.query("SELECT text, diagramJson, hideJson FROM facts").use { c ->
                c.moveToFirst()
                assertEquals("Text.", c.getString(0))
                assertEquals("{\"type\":\"x\"}", c.getString(1))
                assertTrue(c.isNull(2))
            }
        }
    }

    @Test fun migrate1To4_runs_all() {
        helper.createDatabase("m14.db", 1).use {
            it.execSQL("INSERT INTO srs_state VALUES ('bgp-f-0001', 3.0, 2.5, 1000, 2, 0, 900)")
        }
        helper.runMigrationsAndValidate("m14.db", 4, true, MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4).use { db ->
            db.query("SELECT COUNT(*) FROM srs_state").use { c -> c.moveToFirst(); assertEquals(1, c.getInt(0)) }
        }
    }

    @Test fun migrate1To3_runs_both() {
        helper.createDatabase("m13.db", 1).use {
            it.execSQL("INSERT INTO srs_state VALUES ('bgp-f-0001', 3.0, 2.5, 1000, 2, 0, 900)")
        }
        helper.runMigrationsAndValidate("m13.db", 3, true, MIGRATION_1_2, MIGRATION_2_3).use { db ->
            db.query("SELECT COUNT(*) FROM srs_state").use { c -> c.moveToFirst(); assertEquals(1, c.getInt(0)) }
        }
    }
}
