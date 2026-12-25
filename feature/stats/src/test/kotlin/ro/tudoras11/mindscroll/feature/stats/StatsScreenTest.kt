package ro.tudoras11.mindscroll.feature.stats

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import ro.tudoras11.mindscroll.designsystem.MotionIntensity
import ro.tudoras11.mindscroll.srs.Retention
import ro.tudoras11.mindscroll.srs.RetentionTrend

@RunWith(RobolectricTestRunner::class)
class StatsScreenTest {
    @get:Rule val rule = createComposeRule()

    private fun show(recent: Retention, before: Retention) = rule.setContent {
        StatsContent(StatsUiState(3, 20, 60_000, List(84) { 0 }, emptyList(), emptyList(), RetentionTrend(recent, before)), {}, MotionIntensity.OFF)
    }

    @Test fun retention_shows_the_last_30_days_next_to_what_came_before() {
        show(Retention(41, 50), Retention(84, 120))
        rule.onNodeWithText("82% corect după cel puțin 7 zile de pauză").assertExists()
        rule.onNodeWithText("Ultimele 30 de zile · răspunsuri: 50").assertExists()
        rule.onNodeWithText("Înainte: 70% · răspunsuri: 120").assertExists()
    }

    @Test fun too_few_answers_show_how_many_are_still_needed_not_a_percent() {
        show(Retention(4, 4), Retention(0, 0))
        rule.onNodeWithText("Procentul apare după 10 răspunsuri date la cel puțin 7 zile de pauză. În ultimele 30 de zile ai 4.").assertExists()
        rule.onNodeWithText("Înainte:", substring = true).assertDoesNotExist()
    }
}
