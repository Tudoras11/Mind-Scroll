package ro.tudoras11.mindscroll.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import ro.tudoras11.mindscroll.data.db.MindScrollDatabase
import ro.tudoras11.mindscroll.model.BackgroundSpec
import ro.tudoras11.mindscroll.model.Fact
import ro.tudoras11.mindscroll.model.Palette
import ro.tudoras11.mindscroll.model.Question
import ro.tudoras11.mindscroll.model.ThemeSpec
import ro.tudoras11.mindscroll.model.TopicBundle
import ro.tudoras11.mindscroll.model.TopicMeta
import ro.tudoras11.mindscroll.srs.Grade
import ro.tudoras11.mindscroll.srs.ItemKind
import ro.tudoras11.mindscroll.srs.Sm2Scheduler
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertNull

@RunWith(RobolectricTestRunner::class)
class StudyRepositoryTest {
    private val db = Room.inMemoryDatabaseBuilder(
        ApplicationProvider.getApplicationContext<Context>(), MindScrollDatabase::class.java,
    ).allowMainThreadQueries().build()
    private val now = Instant.parse("2026-12-04T10:00:00Z")
    private val repo = StudyRepository(db, Sm2Scheduler(), Clock.fixed(now, ZoneOffset.UTC))

    private fun meta(id: String, order: Int) = TopicMeta(
        schemaVersion = 1, id = id, domainId = "net", title = id, emoji = "🌐", order = order,
        theme = ThemeSpec(Palette("#112233", "#445566", "#000000", "#111111", "#FFFFFF", "#EEEEEE"), "mono", BackgroundSpec("grid")),
    )

    private suspend fun seed() {
        val importer = TopicImporter(db)
        importer.import(
            TopicBundle(
                1, meta("b", 2), listOf(Fact("b-f-1", "B1")),
                listOf(Question.Mcq("b-q-1", "?", listOf("x", "y"), listOf(0), "e", factIds = listOf("b-f-1"))),
            ),
            "hb",
        )
        importer.import(TopicBundle(1, meta("a", 1), listOf(Fact("a-f-2", "A2"), Fact("a-f-1", "A1")), emptyList()), "ha")
    }

    @After fun close() = db.close()

    @Test fun candidates_are_ordered_by_topic_order_then_id_with_links() = runTest {
        seed()
        val c = repo.candidates(setOf("a", "b")).first()
        assertEquals(listOf("a-f-1", "a-f-2", "b-f-1", "b-q-1"), c.map { it.itemId })
        assertEquals(listOf("b-f-1"), c.single { it.kind == ItemKind.QUESTION }.linkedFactIds)
        assertNull(c.first().state)
    }

    @Test fun grade_updates_state_and_log_and_candidates() = runTest {
        seed()
        repo.grade("a-f-1", "a", Grade.KNEW_FACT, null, now)

        assertEquals(14.0, repo.candidates(setOf("a")).first().single { it.itemId == "a-f-1" }.state!!.intervalDays)
        assertEquals(listOf(Grade.KNEW_FACT), repo.reviewsBetween(now, now.plusSeconds(1)).first().map { it.grade })
    }

    @Test fun wrong_question_pulls_linked_facts_forward() = runTest {
        seed()
        repo.grade("b-f-1", "b", Grade.KNEW_FACT, null, now) // due in 14 days
        repo.grade("b-q-1", "b", Grade.WRONG, 3_000, now)

        val fact = db.srsDao().get(listOf("b-f-1")).single()
        assertEquals(now.plus(Duration.ofMinutes(10)), fact.dueAt)
    }

    @Test fun flag_is_stored_and_items_load() = runTest {
        seed()
        repo.flag("a-f-1", "text greșit")
        assertEquals("text greșit", db.flagDao().all().first().single().note)
        assertEquals("A1", repo.fact("a-f-1").text)
        assertEquals("?", repo.question("b-q-1").prompt)
    }
}
