package ro.tudoras11.mindscroll.feature.quiz

import android.content.Context
import android.os.Looper
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import ro.tudoras11.mindscroll.data.LessonRef
import ro.tudoras11.mindscroll.data.StudyRepository
import ro.tudoras11.mindscroll.data.TopicImporter
import ro.tudoras11.mindscroll.data.db.MindScrollDatabase
import ro.tudoras11.mindscroll.data.db.ReviewLogEntity
import ro.tudoras11.mindscroll.model.BackgroundSpec
import ro.tudoras11.mindscroll.model.Fact
import ro.tudoras11.mindscroll.model.Palette
import ro.tudoras11.mindscroll.model.Question
import ro.tudoras11.mindscroll.model.ThemeSpec
import ro.tudoras11.mindscroll.model.TopicBundle
import ro.tudoras11.mindscroll.model.TopicMeta
import ro.tudoras11.mindscroll.srs.Candidate
import ro.tudoras11.mindscroll.srs.Grade
import ro.tudoras11.mindscroll.srs.ItemKind
import ro.tudoras11.mindscroll.srs.Sm2Scheduler
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * ViewModel-ul rulează pe firul principal, ca în aplicație. Cu `Dispatchers.Unconfined` ar rula pe mai multe fire
 * odată, iar cronometrul s-ar putea ciocni cu `reset()`, ceea ce pe telefon nu se poate întâmpla.
 */
@RunWith(RobolectricTestRunner::class)
class ExamViewModelTest {
    private class MovingClock(@Volatile var now: Instant) : Clock() {
        override fun instant() = now
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId) = this
    }

    private val start = Instant.parse("2026-12-05T10:00:00Z")
    private val clock = MovingClock(start)
    private val db = Room.inMemoryDatabaseBuilder(
        ApplicationProvider.getApplicationContext<Context>(), MindScrollDatabase::class.java,
    ).allowMainThreadQueries().build()
    private val saved = SavedStateHandle()
    private lateinit var vm: ExamViewModel

    private fun bundle(id: String, domain: String, order: Int, questions: Int) = TopicBundle(
        1,
        TopicMeta(
            schemaVersion = 1, id = id, domainId = domain, title = id.uppercase(), emoji = "🌐", order = order,
            theme = ThemeSpec(Palette("#4FD1C5", "#F6AD55", "#0B1220", "#111A2E", "#E2E8F0", "#E2E8F0"), "mono", BackgroundSpec("terminal-packets")),
        ),
        listOf(Fact("$id-f-1", "F")),
        List(questions) { Question.Mcq("$id-q-$it", "?", listOf("x", "y"), listOf(0), "e", factIds = listOf("$id-f-1")) },
        """<section class="ch"><h2>Introducere</h2></section><section class="ch"><h2>Capitolul $id</h2><p data-fact-ids="$id-f-1"></p></section>""",
    )

    @Before fun setUp() = runBlocking {
        val importer = TopicImporter(db)
        importer.import(bundle("e1", "ccnp-encor", 1, 15), "h1")
        importer.import(bundle("e2", "ccnp-encor", 2, 15), "h2")
        importer.import(bundle("alt", "istorie", 3, 40), "h3")
        vm = newViewModel()
    }

    @After fun tearDown() {
        // Întâi se oprește ViewModel-ul: o scriere prinsă de închiderea bazei ar pica testul următor.
        stopViewModel()
        db.close()
    }

    /** Testul stă chiar pe firul principal, deci îl lasă el să lucreze cât așteaptă; ceasul firului merge mai repede decât cel real. */
    private fun waitFor(done: () -> Boolean) {
        val deadline = System.nanoTime() + 10_000_000_000
        while (!done()) {
            check(System.nanoTime() < deadline) { "10 secunde fără rezultat: ${vm.state.value}" }
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50))
            Thread.sleep(1)
        }
    }

    private fun stopViewModel() {
        val job = vm.viewModelScope.coroutineContext.job
        job.cancel()
        waitFor { job.isCompleted }
    }

    /** Android a închis aplicația și a pornit-o din nou, cu aceeași stare salvată. */
    private fun restartApp() {
        stopViewModel()
        vm = newViewModel()
    }

    private fun newViewModel() = ExamViewModel(saved, StudyRepository(db, Sm2Scheduler(), clock), clock)

    private fun <T> StateFlow<T>.await(p: (T) -> Boolean): T {
        waitFor { p(value) }
        return value
    }

    private fun started(length: Int): ExamState {
        vm.state.await { !it.loading }
        vm.start(length)
        return vm.state.await { it.questions.isNotEmpty() }
    }

    private fun answerCurrent(correct: Boolean): String {
        val id = vm.state.value.current!!.question.id
        vm.onAnswered(id, correct, 900)
        return id
    }

    private fun log(size: Int): List<ReviewLogEntity> {
        var rows = emptyList<ReviewLogEntity>()
        waitFor { rows = runBlocking { db.reviewLogDao().all().first() }; rows.size >= size }
        return rows
    }

    @Test fun questions_are_shared_equally_and_small_modules_are_topped_up() {
        val c = listOf("a" to 30, "b" to 30, "c" to 4).flatMap { (t, n) -> List(n) { Candidate("$t-$it", t, ItemKind.QUESTION, null) } } +
            Candidate("f", "a", ItemKind.FACT, null)
        val picked = pickExam(c, 20, Random(1))
        assertEquals(20, picked.map { it.itemId }.toSet().size)
        assertEquals(mapOf("a" to 8, "b" to 8, "c" to 4), picked.groupingBy { it.topicId }.eachCount().toSortedMap().toMap())
        assertTrue(picked.none { it.kind == ItemKind.FACT })
        assertTrue(picked.zipWithNext().any { (x, y) -> x.topicId == y.topicId }, "modulele nu trebuie să vină pe rând: ${picked.map { it.topicId }}")
    }

    @Test fun the_same_seed_is_needed_for_the_same_exam() {
        val c = List(50) { Candidate("q-$it", "a", ItemKind.QUESTION, null) }
        assertTrue(pickExam(c, 20, Random(1)) != pickExam(c, 20, Random(2)))
    }

    @Test fun setup_knows_the_modules_and_offers_lengths_that_fit() {
        val s = vm.state.await { !it.loading && it.available > 0 }
        assertEquals(30, s.available)
        assertEquals(listOf("🌐  E1", "🌐  E2"), s.modules)
        assertEquals(listOf(20), s.lengths)
        assertEquals(listOf(20, 50, 100), s.copy(available = 171).lengths)
        assertEquals(listOf(12), s.copy(available = 12).lengths)
    }

    @Test fun exam_has_only_its_domain_and_72_seconds_per_question() {
        val s = started(20)
        assertEquals(setOf("e1", "e2"), s.questions.map { it.topicId }.toSet())
        assertEquals(20, s.questions.size)
        assertEquals(Duration.ofMinutes(24), s.remaining)
        assertEquals(Duration.ofMinutes(120), examTime(100))
    }

    @Test fun answers_move_on_and_are_logged_once() {
        started(20)
        val first = answerCurrent(correct = true)
        vm.onAnswered(first, false, 900) // atingere dublă
        val second = answerCurrent(correct = false)
        assertEquals(mapOf(first to true, second to false), vm.state.value.answers)
        assertEquals(mapOf(first to Grade.CORRECT, second to Grade.WRONG), log(2).associate { it.itemId to it.grade })
    }

    @Test fun when_time_is_up_the_exam_ends_and_unanswered_questions_only_count_in_the_score() {
        started(20)
        answerCurrent(correct = true)
        clock.now = start.plus(Duration.ofHours(3))
        val s = vm.state.await { it.took != null }
        assertEquals(Duration.ofMinutes(24), s.took)
        assertNull(s.current)
        assertEquals(1, s.correct)
        assertEquals(20, s.byTopic.sumOf { it.total })
        assertEquals(1, log(1).size)
    }

    @Test fun an_answer_after_the_time_is_up_does_not_count() {
        started(20)
        clock.now = start.plus(Duration.ofHours(3))
        vm.state.value.current?.let { vm.onAnswered(it.question.id, true, 900) }
        assertEquals(0, vm.state.await { it.took != null }.correct)
    }

    @Test fun report_starts_with_the_weakest_module_and_lists_chapters_to_review() {
        started(20)
        repeat(20) { answerCurrent(correct = vm.state.value.current!!.topicId == "e1") }
        val s = vm.state.await { it.review.isNotEmpty() }
        assertNotNull(s.took)
        assertEquals(listOf(TopicScore("🌐  E2", 0, 10), TopicScore("🌐  E1", 10, 10)), s.byTopic)
        assertEquals(listOf(ExamReview(LessonRef("e2", 1, "Capitolul e2"), "🌐  E2", 10)), s.review)
    }

    @Test fun ending_early_gives_the_report() {
        started(20)
        answerCurrent(correct = true)
        clock.now = start.plusSeconds(90)
        vm.finish()
        assertEquals(Duration.ofSeconds(90), vm.state.value.took)
    }

    /** Android poate închide aplicația în două ore de examen. */
    @Test fun exam_continues_after_the_app_was_killed() {
        val before = started(20)
        val first = answerCurrent(correct = true)
        clock.now = start.plus(Duration.ofMinutes(4))
        restartApp()
        val s = vm.state.await { it.questions.isNotEmpty() }
        assertEquals(before.questions.map { it.question.id }, s.questions.map { it.question.id })
        assertEquals(mapOf(first to true), s.answers)
        assertEquals(before.questions[1].question.id, s.current!!.question.id)
        assertEquals(Duration.ofMinutes(20), s.remaining)
    }

    @Test fun the_report_is_still_there_after_the_app_was_killed() {
        started(20)
        answerCurrent(correct = false)
        clock.now = start.plusSeconds(90)
        vm.finish()
        clock.now = start.plus(Duration.ofHours(1))
        restartApp()
        val s = vm.state.await { it.review.isNotEmpty() }
        assertEquals(Duration.ofSeconds(90), s.took)
        assertEquals(20, s.questions.size)
    }

    @Test fun a_new_exam_starts_from_setup() {
        started(20)
        vm.finish()
        vm.reset()
        val s = vm.state.await { !it.loading && it.questions.isEmpty() }
        assertEquals(30, s.available)
        assertNull(s.took)
        assertEquals(20, started(20).questions.size)
    }
}
