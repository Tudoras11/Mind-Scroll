package ro.tudoras11.mindscroll.feature.quiz

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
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

@RunWith(RobolectricTestRunner::class)
class McqContentTest {
    @get:Rule val rule = createComposeRule()

    private val q = Question.Mcq("q1", "Capitala Franței?", listOf("Lyon", "Paris", "Nisa", "Lille"), listOf(1), "Paris e capitala.")
    private val results = mutableListOf<Boolean>()

    @Test fun tap_on_correct_option_reports_true_and_highlights_it() {
        rule.setContent { QuizCard(q, DefaultTopicTheme, { c, _ -> results += c }, intensity = MotionIntensity.OFF) }
        rule.onNodeWithText("Paris").performClick()
        assertEquals(listOf(true), results)
        rule.onNodeWithText("Paris").assertIsSelected()
        rule.onNodeWithText("✓").assertExists()
        rule.onNodeWithText("Paris e capitala.").assertExists()
    }

    @Test fun tap_on_wrong_option_reports_false_and_reveals_correct() {
        rule.setContent { QuizCard(q, DefaultTopicTheme, { c, _ -> results += c }, intensity = MotionIntensity.OFF) }
        rule.onNodeWithText("Nisa").performClick()
        rule.onNodeWithText("Paris").performClick() // după răspuns nu mai contează
        assertEquals(listOf(false), results)
        rule.onNodeWithText("✗").assertExists()
        rule.onNodeWithText("✓").assertExists()
    }

    @Test fun options_order_is_stable_across_recomposition() {
        var tick by mutableIntStateOf(0)
        rule.setContent {
            val t = tick
            QuizCard(q, DefaultTopicTheme, { c, _ -> results += c; println(t) }, intensity = MotionIntensity.OFF)
        }
        fun tops() = q.options.map { rule.onNodeWithText(it).getUnclippedBoundsInRoot().top }
        val before = tops()
        repeat(5) { tick++; rule.waitForIdle() }
        assertEquals(before, tops())
    }
}
