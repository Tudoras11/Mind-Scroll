package ro.tudoras11.mindscroll.feature.quiz

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import ro.tudoras11.mindscroll.data.LessonRef
import ro.tudoras11.mindscroll.data.SelectionRepository
import ro.tudoras11.mindscroll.data.StudyRepository
import ro.tudoras11.mindscroll.data.TopicImporter
import ro.tudoras11.mindscroll.data.db.MindScrollDatabase
import ro.tudoras11.mindscroll.model.BackgroundSpec
import ro.tudoras11.mindscroll.model.Fact
import ro.tudoras11.mindscroll.model.Palette
import ro.tudoras11.mindscroll.model.Question
import ro.tudoras11.mindscroll.model.Selection
import ro.tudoras11.mindscroll.model.ThemeSpec
import ro.tudoras11.mindscroll.model.TopicBundle
import ro.tudoras11.mindscroll.model.TopicMeta
import ro.tudoras11.mindscroll.srs.Candidate
import ro.tudoras11.mindscroll.srs.Grade
import ro.tudoras11.mindscroll.srs.ItemKind
import ro.tudoras11.mindscroll.srs.Sm2Scheduler
import ro.tudoras11.mindscroll.srs.SrsState
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

@RunWith(RobolectricTestRunner::class)
class QuizSessionViewModelTest {
    @get:Rule val tmp = TemporaryFolder()

    private val now = Instant.parse("2026-12-05T10:00:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)
    private val db = Room.inMemoryDatabaseBuilder(
        ApplicationProvider.getApplicationContext<Context>(), MindScrollDatabase::class.java,
    ).allowMainThreadQueries().build()
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private lateinit var selection: SelectionRepository
    private lateinit var vm: QuizSessionViewModel

    private fun meta(id: String, order: Int) = TopicMeta(
        schemaVersion = 1, id = id, domainId = "net", title = id.uppercase(), emoji = "🌐", order = order,
        theme = ThemeSpec(Palette("#4FD1C5", "#F6AD55", "#0B1220", "#111A2E", "#E2E8F0", "#E2E8F0"), "mono", BackgroundSpec("terminal-packets")),
    )
    private fun mcq(id: String) = Question.Mcq(id, "Întrebarea $id", listOf("x", "y", "z"), listOf(0), "pentru că")

    @Before fun setUp() = runBlocking {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val importer = TopicImporter(db)
        importer.import(TopicBundle(1, meta("a", 1), emptyList(), List(15) { mcq("a-q-$it") }), "ha")
        importer.import(TopicBundle(1, meta("b", 2), emptyList(), List(3) { mcq("b-q-$it") }), "hb")
        val store = PreferenceDataStoreFactory.create(scope = scope) { File(tmp.root, "settings.preferences_pb") }
        selection = SelectionRepository(store)
        vm = QuizSessionViewModel(StudyRepository(db, Sm2Scheduler(), clock), selection, clock)
    }

    @After fun tearDown() = runBlocking {
        // Întâi se oprește ViewModel-ul: o scriere prinsă de închiderea bazei ar pica testul următor.
        vm.viewModelScope.coroutineContext.job.cancelAndJoin()
        Dispatchers.resetMain()
        scope.coroutineContext.job.cancelAndJoin()
        db.close()
    }

    private fun <T> StateFlow<T>.await(p: (T) -> Boolean): T =
        runBlocking { withContext(Dispatchers.Default) { withTimeout(10_000) { first(p) } } }

    private fun loaded() = vm.state.await { !it.loading }

    @Test fun session_caps_at_10() {
        vm.open(QuizSource.Selection)
        assertEquals(10, loaded().questions.size)
    }

    @Test fun fewer_available_gives_shorter_session() {
        runBlocking { selection.update { Selection(all = false, topics = setOf("b")) } }
        vm.open(QuizSource.Selection)
        assertEquals(3, loaded().questions.size)
    }

    @Test fun topic_source_only_picks_that_topic() {
        vm.open(QuizSource.Topic("b"))
        assertEquals(setOf("b"), loaded().questions.map { it.topicId }.toSet())
        assertEquals(3, vm.state.value.questions.size)
    }

    @Test fun topic_without_questions_gives_empty_session() {
        vm.open(QuizSource.Topic("missing"))
        assertEquals(emptyList(), loaded().questions)
    }

    @Test fun mistakes_source_uses_exactly_those_ids() {
        vm.open(QuizSource.Mistakes(listOf("b-q-2", "a-q-5", "missing")))
        assertEquals(listOf("b-q-2", "a-q-5"), loaded().questions.map { it.question.id })
    }

    @Test fun answers_are_graded_and_counted() {
        vm.open(QuizSource.Mistakes(listOf("b-q-0", "b-q-1", "a-q-0")))
        loaded()
        vm.onAnswered("b-q-0", true, 900)
        vm.onAnswered("b-q-1", false, 900)
        vm.onAnswered("a-q-0", true, 900)
        vm.onAnswered("a-q-0", false, 900) // al doilea răspuns la aceeași întrebare e ignorat
        val s = vm.state.value
        assertEquals(2, s.correct)
        assertEquals(listOf("b-q-1"), s.mistakes)
        assertEquals(listOf(TopicScore("🌐  B", 1, 2), TopicScore("🌐  A", 1, 1)), s.byTopic)
        val log = runBlocking { withTimeout(10_000) { db.reviewLogDao().between(now, now.plusSeconds(1)).first { it.size == 3 } } }
        assertEquals(mapOf("b-q-0" to Grade.CORRECT, "b-q-1" to Grade.WRONG, "a-q-0" to Grade.CORRECT), log.associate { it.itemId to it.grade })
    }

    @Test fun a_wrong_answer_brings_the_chapter_that_explains_it() {
        val course = """<section class="ch"><h2>Unu</h2></section><section class="ch"><h2>Doi</h2><p data-fact-ids="c-f-1"></p></section>"""
        val questions = listOf(mcq("c-q-0"), mcq("c-q-1")).map { it.copy(factIds = listOf("c-f-1")) }
        runBlocking { TopicImporter(db).import(TopicBundle(1, meta("c", 3), listOf(Fact("c-f-1", "C1")), questions, course), "hc") }
        vm.open(QuizSource.Topic("c"))
        loaded()
        vm.onAnswered("c-q-0", true, 900)
        vm.onAnswered("c-q-1", false, 900)
        assertEquals(mapOf("c-q-1" to LessonRef("c", 1, "Doi")), vm.state.await { it.lessons.isNotEmpty() }.lessons)
    }

    @Test fun each_session_has_its_own_id() {
        vm.open(QuizSource.Mistakes(listOf("b-q-0")))
        val first = loaded().session
        vm.onAnswered("b-q-0", false, 900)
        vm.retryMistakes()
        assertNotEquals(first, vm.state.await { !it.loading && it.answers.isEmpty() }.session)
    }

    @Test fun retry_mistakes_starts_a_session_with_the_wrong_ones() {
        vm.open(QuizSource.Mistakes(listOf("b-q-0", "b-q-1")))
        loaded()
        vm.onAnswered("b-q-0", false, 900)
        vm.onAnswered("b-q-1", true, 900)
        vm.retryMistakes()
        assertEquals(listOf("b-q-0"), vm.state.await { !it.loading && it.answers.isEmpty() }.questions.map { it.question.id })
    }

    @Test fun pick_prefers_new_questions_about_facts_already_seen() {
        val seen = SrsState("f2", 1.0, 2.5, now.plusSeconds(99), 1, 0, null)
        val c = listOf(
            Candidate("f1", "t", ItemKind.FACT, null),
            Candidate("f2", "t", ItemKind.FACT, seen),
            Candidate("q1", "t", ItemKind.QUESTION, null, listOf("f1")),
            Candidate("q2", "t", ItemKind.QUESTION, null, listOf("f2")),
            Candidate("q3", "t", ItemKind.QUESTION, null),
            Candidate("q4", "t", ItemKind.QUESTION, null, listOf("f1", "f2")),
        )
        assertEquals(listOf("q2", "q4", "q1", "q3"), pickQuestions(now, c, 10).map { it.itemId })
    }

    @Test fun pick_orders_due_then_new_then_weakest() {
        fun state(id: String, due: Instant, ease: Double) = SrsState(id, 1.0, ease, due, 1, 0, null)
        val c = listOf(
            Candidate("weak2", "t", ItemKind.QUESTION, state("weak2", now.plusSeconds(99), 2.5)),
            Candidate("new1", "t", ItemKind.QUESTION, null),
            Candidate("due2", "t", ItemKind.QUESTION, state("due2", now.minusSeconds(10), 2.5)),
            Candidate("weak1", "t", ItemKind.QUESTION, state("weak1", now.plusSeconds(99), 1.3)),
            Candidate("fact", "t", ItemKind.FACT, null),
            Candidate("due1", "t", ItemKind.QUESTION, state("due1", now.minusSeconds(100), 2.5)),
        )
        assertEquals(listOf("due1", "due2", "new1", "weak1", "weak2"), pickQuestions(now, c, 10).map { it.itemId })
        assertEquals(listOf("due1", "due2"), pickQuestions(now, c, 2).map { it.itemId })
    }
}
