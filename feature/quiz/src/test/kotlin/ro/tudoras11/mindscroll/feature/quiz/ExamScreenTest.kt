package ro.tudoras11.mindscroll.feature.quiz

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import ro.tudoras11.mindscroll.data.LessonRef
import ro.tudoras11.mindscroll.designsystem.DefaultTopicTheme
import ro.tudoras11.mindscroll.designsystem.MotionIntensity
import ro.tudoras11.mindscroll.model.Question
import java.time.Duration
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class ExamScreenTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val mcq = Question.Mcq("q1", "Capitala Franței?", listOf("Lyon", "Paris", "Nisa"), listOf(1), "Paris e capitala.")
    private val fill = Question.Fill("q2", "Cine a ctitorit Putna?", listOf("Ștefan cel Mare"), explanation = "Putna, 1466.")
    private val order = Question.Order("q3", "Ordinea", listOf("Weight", "LOCAL_PREF", "AS_PATH"), "Așa decide BGP.")
    private val answers = mutableListOf<Pair<String, Boolean>>()
    private val started = mutableListOf<Int>()
    private val opened = mutableListOf<LessonRef>()
    private var finished = 0

    private fun running(vararg q: Question) =
        ExamState(loading = false, questions = q.map { QuizQuestionUi(it, "a", "A", DefaultTopicTheme) }, remaining = Duration.ofSeconds(3_725))

    /** Starea nu se schimbă după răspuns: dacă ecranul ar arăta un verdict, l-am vedea aici. */
    private fun show(state: ExamState) = rule.setContent {
        ExamContent(state, { started += it }, { id, ok, _ -> answers += id to ok }, { finished++ }, {}, { opened += it }, {}, MotionIntensity.OFF)
    }

    private fun assertNothingRevealed(vararg texts: String) =
        (texts.toList() + listOf("✓", "✗", "Corect!", "Greșit", "Vezi în curs")).forEach { rule.onNodeWithText(it, substring = true).assertDoesNotExist() }

    @Test fun setup_offers_lengths_with_their_time() {
        show(ExamState(loading = false, available = 60, modules = listOf("🔀  Layer 2")))
        rule.onNodeWithText("Acoperă modulele scrise până acum: 🔀  Layer 2").assertExists()
        rule.onNodeWithText("100", substring = true).assertDoesNotExist()
        rule.onNodeWithText("50 de întrebări · 60 min").performScrollTo().performClick()
        assertEquals(listOf(50), started)
    }

    @Test fun without_questions_there_is_no_exam() {
        show(ExamState(loading = false))
        rule.onNodeWithText("Nu există încă întrebări pentru examen.").assertExists()
    }

    @Test fun a_choice_can_be_changed_and_shows_no_verdict() {
        show(running(mcq, fill))
        rule.onNodeWithText("Întrebarea 1 din 2").assertExists()
        rule.onNodeWithText("1:02:05").assertExists()
        rule.onNodeWithText("Răspunde").assertIsNotEnabled()
        rule.onNodeWithText("Nisa").performClick()
        assertEquals(emptyList(), answers)
        rule.onNodeWithText("Paris").performClick()
        rule.onNodeWithText("Răspunde").assertIsEnabled().performClick()
        assertEquals(listOf("q1" to true), answers)
        assertNothingRevealed("Paris e capitala.")
    }

    @Test fun a_wrong_typed_answer_shows_no_verdict() {
        show(running(fill))
        rule.onNodeWithText("Răspunsul tău").performTextInput("Mircea")
        rule.onNodeWithText("Răspunde").performClick()
        assertEquals(listOf("q2" to false), answers)
        assertNothingRevealed("Ștefan", "1466")
    }

    @Test fun an_ordering_shows_no_verdict() {
        show(running(order))
        rule.onNodeWithText("Răspunde").performScrollTo().performClick()
        assertEquals(listOf("q3" to false), answers)
        assertNothingRevealed("Așa decide BGP.")
    }

    @Test fun i_do_not_know_counts_as_wrong() {
        show(running(mcq))
        rule.onNodeWithText("Nu știu").performClick()
        assertEquals(listOf("q1" to false), answers)
    }

    @Test fun back_asks_before_ending_the_exam() {
        show(running(mcq))
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.onNodeWithText("Închei simularea?").assertExists()
        assertEquals(0, finished)
        rule.onNodeWithText("Vezi raportul").performClick()
        assertEquals(1, finished)
    }

    @Test fun report_says_what_to_review() {
        val lesson = LessonRef("a", 4, "Sesiunea BGP")
        val exam = running(mcq, fill, order)
        show(
            exam.copy(
                questions = exam.questions.dropLast(1) + exam.questions.last().copy(topicId = "b", topicLabel = "B"),
                answers = mapOf("q1" to true, "q2" to false), took = Duration.ofMinutes(3),
                review = listOf(ExamReview(lesson, "A", 1)),
            ),
        )
        rule.onNodeWithText("1 / 3").assertExists()
        rule.onNodeWithText("33% · 3 min din 4").assertExists()
        rule.onNodeWithText("1 / 2").assertExists()
        rule.onNodeWithText("0 / 1").assertExists()
        rule.onNodeWithText("Fără răspuns: 1").assertExists()
        rule.onNodeWithText("Sesiunea BGP").performScrollTo().assertExists()
        rule.onNodeWithText("Vezi în curs").performScrollTo().performClick()
        assertEquals(listOf(lesson), opened)
    }
}
