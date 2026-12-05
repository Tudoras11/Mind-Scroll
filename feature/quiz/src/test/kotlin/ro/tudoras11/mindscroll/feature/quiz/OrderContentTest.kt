package ro.tudoras11.mindscroll.feature.quiz

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import ro.tudoras11.mindscroll.designsystem.DefaultTopicTheme
import ro.tudoras11.mindscroll.designsystem.MotionIntensity
import ro.tudoras11.mindscroll.model.Question
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class OrderContentTest {
    @get:Rule val rule = createComposeRule()

    private val q = Question.Order("q3", "Ordinea atributelor", listOf("Weight", "LOCAL_PREF", "Locally originated", "AS_PATH"), "Așa decide BGP.")

    @Test fun wrong_order_marks_each_row_and_reports_false() {
        val results = mutableListOf<Boolean>()
        rule.setContent { QuizCard(q, DefaultTopicTheme, { c, _ -> results += c }, intensity = MotionIntensity.OFF) }
        rule.onNodeWithText("Verifică").performClick() // ordinea inițială nu e niciodată cea corectă
        assertEquals(listOf(false), results)
        val wrong = rule.onAllNodesWithText("✗").fetchSemanticsNodes().size
        val right = rule.onAllNodesWithText("✓").fetchSemanticsNodes().size
        assertTrue(wrong > 0)
        assertEquals(4, wrong + right)
    }

    @Test fun shuffle_never_returns_correct_order() {
        repeat(50) { assertNotEquals(listOf(0, 1, 2), shuffledIndices(3)) }
    }

    @Test fun move_reorders() {
        assertEquals(listOf(1, 0, 2), listOf(0, 1, 2).move(0, 1))
        assertEquals(listOf(2, 0, 1), listOf(0, 1, 2).move(2, 0))
    }
}
