package ro.tudoras11.mindscroll.feature.quiz

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import ro.tudoras11.mindscroll.designsystem.DefaultTopicTheme
import ro.tudoras11.mindscroll.designsystem.MotionIntensity
import ro.tudoras11.mindscroll.model.Question
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class FillContentTest {
    @get:Rule val rule = createComposeRule()

    private val q = Question.Fill("q2", "Cine a ctitorit Putna?", listOf("Ștefan cel Mare"), explanation = "Mănăstirea Putna, 1466.")
    private val results = mutableListOf<Boolean>()

    private fun answer(text: String) {
        rule.setContent { QuizCard(q, DefaultTopicTheme, { c, _ -> results += c }, intensity = MotionIntensity.OFF) }
        rule.onNodeWithText("Răspunsul tău").performTextInput(text)
        rule.onNodeWithText("Verifică").performClick()
    }

    @Test fun answer_without_diacritics_is_correct() {
        answer("stefan cel mare")
        assertEquals(listOf(true), results)
        rule.onNodeWithText("Corect!").assertExists()
    }

    @Test fun tolerated_answer_shows_canonical_text() {
        answer("stefan cel mar")
        assertEquals(listOf(true), results)
        rule.onNodeWithText("Corect (forma exactă: Ștefan cel Mare)").assertExists()
    }

    @Test fun wrong_answer_reveals_correct_one() {
        answer("Mircea")
        assertEquals(listOf(false), results)
        rule.onNodeWithText("Răspuns corect: Ștefan cel Mare").assertExists()
    }
}
