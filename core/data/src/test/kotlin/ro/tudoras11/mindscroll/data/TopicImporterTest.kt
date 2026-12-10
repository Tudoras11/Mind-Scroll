package ro.tudoras11.mindscroll.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import ro.tudoras11.mindscroll.data.db.MindScrollDatabase
import ro.tudoras11.mindscroll.data.db.ReviewLogEntity
import ro.tudoras11.mindscroll.data.db.toEntity
import ro.tudoras11.mindscroll.model.BackgroundSpec
import ro.tudoras11.mindscroll.model.Fact
import ro.tudoras11.mindscroll.model.Palette
import ro.tudoras11.mindscroll.model.Question
import ro.tudoras11.mindscroll.model.ThemeSpec
import ro.tudoras11.mindscroll.model.TopicBundle
import ro.tudoras11.mindscroll.model.TopicMeta
import ro.tudoras11.mindscroll.srs.Grade
import ro.tudoras11.mindscroll.srs.Sm2Scheduler
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class TopicImporterTest {
    private val db = Room.inMemoryDatabaseBuilder(
        ApplicationProvider.getApplicationContext<Context>(), MindScrollDatabase::class.java,
    ).allowMainThreadQueries().build()
    private val importer = TopicImporter(db)
    private val now = Instant.parse("2026-12-04T10:00:00Z")

    private val meta = TopicMeta(
        schemaVersion = 1, id = "bgp", domainId = "networking", title = "BGP", emoji = "🌐", order = 1,
        theme = ThemeSpec(
            Palette("#112233", "#445566", "#000000", "#111111", "#FFFFFF", "#EEEEEE"),
            font = "inter", background = BackgroundSpec("grid"),
        ),
    )
    private val q1 = Question.Mcq("bgp-q-0001", "Port?", listOf("179", "80"), listOf(0), "TCP 179")
    private fun bundle(facts: List<Fact>, questions: List<Question> = listOf(q1)) =
        TopicBundle(1, meta, facts, questions)
    private val f1 = Fact("bgp-f-0001", "BGP folosește TCP.")
    private val f2 = Fact("bgp-f-0002", "BGP e un protocol path-vector.")

    @After fun close() = db.close()

    @Test fun import_then_reimport_with_edited_text_keeps_srs() = runTest {
        importer.import(bundle(listOf(f1, f2)), "h1")
        val srs = Sm2Scheduler().let { it.next(it.initial(f1.id, now), Grade.KNEW_FACT, now) }
        db.srsDao().upsert(srs.toEntity())

        importer.import(bundle(listOf(f1.copy(text = "BGP rulează peste TCP, portul 179."), f2)), "h2")

        val items = db.contentDao().activeItemsForTopics(setOf("bgp")).first()
        assertEquals("BGP rulează peste TCP, portul 179.", items.facts.single { it.id == f1.id }.text)
        assertEquals(listOf(srs.toEntity()), db.srsDao().get(listOf(f1.id)))
        assertEquals("h2", db.contentDao().topics().first().single().hash)
    }

    @Test fun removed_fact_becomes_inactive_and_keeps_history() = runTest {
        importer.import(bundle(listOf(f1, f2)), "h1")
        db.reviewLogDao().insert(ReviewLogEntity(itemId = f2.id, topicId = "bgp", at = now, grade = Grade.NEW_FACT, latencyMs = null))

        importer.import(bundle(listOf(f1)), "h2")

        assertFalse(db.contentDao().fact(f2.id)!!.active)
        assertEquals(listOf(f2.id), db.reviewLogDao().between(now.minusSeconds(1), now.plusSeconds(1)).first().map { it.itemId })
        assertEquals(listOf(f1.id), db.contentDao().activeItemsForTopics(setOf("bgp")).first().facts.map { it.id })
    }

    @Test fun new_question_is_added_active() = runTest {
        importer.import(bundle(listOf(f1)), "h1")
        val q2 = Question.Fill("bgp-q-0002", "Ce port?", listOf("179"), explanation = "TCP 179")

        importer.import(bundle(listOf(f1), listOf(q1, q2)), "h2")

        val questions = db.contentDao().activeItemsForTopics(setOf("bgp")).first().questions
        assertEquals(setOf(q1.id, q2.id), questions.map { it.id }.toSet())
        assertTrue(questions.single { it.id == q2.id }.active)
        assertEquals("fill", questions.single { it.id == q2.id }.type)
    }

    @Test fun imports_course_and_reimport_without_course_deletes_it() = runTest {
        importer.import(bundle(listOf(f1)).copy(course = "<!DOCTYPE html><p>curs</p>"), "h1")
        assertEquals("<!DOCTYPE html><p>curs</p>", db.contentDao().course("bgp"))
        assertEquals(listOf("bgp"), db.contentDao().courseTopicIds().first())

        importer.import(bundle(listOf(f1)), "h2")

        assertEquals(null, db.contentDao().course("bgp"))
        assertEquals(emptyList(), db.contentDao().courseTopicIds().first())
    }

    @Test fun reimport_without_diagram_clears_it() = runTest {
        importer.import(bundle(listOf(f1.copy(diagram = Json.parseToJsonElement("""{"type":"pie"}""")))), "h1")
        assertEquals("""{"type":"pie"}""", db.contentDao().fact(f1.id)!!.diagramJson)

        importer.import(bundle(listOf(f1)), "h2")

        assertEquals(null, db.contentDao().fact(f1.id)!!.diagramJson)
    }
}
