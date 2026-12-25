package ro.tudoras11.mindscroll.feature.quiz

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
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
import kotlin.test.assertEquals

/** „Vezi în curs” și întoarcerea din curs: întrebarea trebuie să rămână cum ai lăsat-o. */
@RunWith(RobolectricTestRunner::class)
class LessonLinkTest {
    @get:Rule val rule = createComposeRule()
    private val restoration = StateRestorationTester(rule)

    private val mcq = Question.Mcq("q1", "Capitala Franței?", listOf("Lyon", "Paris", "Nisa"), listOf(1), "Paris e capitala.")
    private val lesson = LessonRef("a", 4, "Doi")
    private val results = mutableListOf<Boolean>()

    private fun showCard(q: Question) =
        restoration.setContent { QuizCard(q, DefaultTopicTheme, { c, _ -> results += c }, intensity = MotionIntensity.OFF) }

    @Test fun a_wrong_answer_links_to_its_chapter() {
        var state by mutableStateOf(QuizSessionState(listOf(QuizQuestionUi(mcq, "a", "A", DefaultTopicTheme)), loading = false))
        val opened = mutableListOf<LessonRef>()
        rule.setContent {
            QuizSessionContent(
                state, onAnswered = { id, ok, _ -> state = state.copy(answers = mapOf(id to ok), lessons = mapOf(id to lesson)) },
                onNext = {}, onRetry = {}, onClose = {}, intensity = MotionIntensity.OFF, onOpenLesson = { opened += it },
            )
        }
        rule.onNodeWithText("Vezi în curs").assertDoesNotExist()
        rule.onNodeWithText("Nisa").performClick()
        rule.onNodeWithText("Vezi în curs").performScrollTo().performClick()
        assertEquals(listOf(lesson), opened)
    }

    @Test fun no_link_without_a_chapter() {
        showCard(mcq)
        rule.onNodeWithText("Nisa").performClick()
        rule.onNodeWithText("Vezi în curs").assertDoesNotExist()
    }

    @Test fun a_choice_stays_answered_after_coming_back() {
        showCard(mcq)
        rule.onNodeWithText("Nisa").performClick()
        restoration.emulateSavedInstanceStateRestore()
        rule.onNodeWithText("✗").assertExists()
        rule.onNodeWithText("Paris e capitala.").assertExists()
        rule.onNodeWithText("Paris").performClick()
        assertEquals(listOf(false), results)
    }

    @Test fun a_typed_answer_stays_answered_after_coming_back() {
        showCard(Question.Fill("q2", "Cine a ctitorit Putna?", listOf("Ștefan cel Mare"), explanation = "Putna, 1466."))
        rule.onNodeWithText("Răspunsul tău").performTextInput("Mircea")
        rule.onNodeWithText("Verifică").performClick()
        restoration.emulateSavedInstanceStateRestore()
        rule.onNodeWithText("Răspuns corect: Ștefan cel Mare").assertExists()
        rule.onNodeWithText("Verifică").assertDoesNotExist()
    }

    @Test fun an_ordering_stays_answered_after_coming_back() {
        showCard(Question.Order("q3", "Ordinea", listOf("Weight", "LOCAL_PREF", "AS_PATH"), "Așa decide BGP."))
        rule.onNodeWithText("Verifică").performClick()
        val wrong = rule.onAllNodesWithText("✗").fetchSemanticsNodes().size
        restoration.emulateSavedInstanceStateRestore()
        rule.onAllNodesWithText("✗").assertCountEquals(wrong)
        rule.onNodeWithText("Verifică").assertDoesNotExist()
    }

    /** După ce Android închide aplicația, sesiunea e alta: un răspuns vechi ar lăsa întrebarea fără „Următoarea”. */
    @Test fun a_new_session_does_not_inherit_old_answers() {
        var state = QuizSessionState(listOf(QuizQuestionUi(mcq, "a", "A", DefaultTopicTheme)), loading = false, session = 1)
        restoration.setContent { QuizSessionContent(state, { _, _, _ -> }, {}, {}, {}, MotionIntensity.OFF) }
        rule.onNodeWithText("Nisa").performClick()
        rule.onNodeWithText("✗").assertExists()
        state = state.copy(session = 2)
        restoration.emulateSavedInstanceStateRestore()
        rule.onNodeWithText("✗").assertDoesNotExist()
    }
}
