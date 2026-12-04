package ro.tudoras11.mindscroll.feature.feed

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import ro.tudoras11.mindscroll.designsystem.DefaultTopicTheme
import ro.tudoras11.mindscroll.designsystem.MotionIntensity
import ro.tudoras11.mindscroll.model.Fact
import ro.tudoras11.mindscroll.srs.FeedItem
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class FactCardTest {
    @get:Rule val rule = createComposeRule()

    private val topic = TopicUi("bgp", "BGP", "🌐", DefaultTopicTheme)
    private fun factCard(i: Int) = FeedCardUi(i.toLong(), FeedItem.Fact("f$i", "bgp"), topic, fact = Fact("f$i", "Faptul $i", detail = "Detaliu $i"))

    private val knew = mutableListOf<String>()
    private val flags = mutableListOf<Pair<String, String?>>()
    private var openedSelector = 0

    private fun show(state: FeedUiState) = rule.setContent {
        FeedContent(
            state = state,
            onKnew = { knew += it }, onNew = {}, onFlag = { id, note -> flags += id to note },
            onAnswered = { _, _, _ -> }, onPageChanged = {}, onRefresh = {},
            onOpenSelector = { openedSelector++ }, intensity = MotionIntensity.OFF,
        )
    }

    @Test fun knew_grades_and_advances_to_next_card() {
        show(FeedUiState(items = List(4, ::factCard), loading = false))
        rule.onNodeWithText("știam").performClick()
        rule.waitForIdle()
        assertEquals(listOf("f0"), knew)
        rule.onNodeWithText("Faptul 1").assertIsDisplayed()
    }

    @Test fun tap_shows_detail() {
        show(FeedUiState(items = List(2, ::factCard), loading = false))
        rule.onNodeWithText("Faptul 0").performClick()
        rule.onNodeWithText("Detaliu 0").assertIsDisplayed()
    }

    @Test fun long_press_opens_flag_sheet_and_flags() {
        show(FeedUiState(items = List(2, ::factCard), loading = false))
        rule.onNodeWithText("Faptul 0").performTouchInput { longClick() }
        rule.onNodeWithText("Semnalează cardul").assertIsDisplayed()
        rule.onNodeWithText("Ce e greșit? (opțional)").performTextInput("data e alta")
        rule.onNodeWithText("Semnalează").performClick()
        rule.waitForIdle()
        assertEquals(listOf<Pair<String, String?>>("f0" to "data e alta"), flags)
    }

    @Test fun all_caught_up_card_text() {
        show(FeedUiState(items = listOf(FeedCardUi(0, FeedItem.AllCaughtUp)), loading = false))
        rule.onNodeWithText("Ai terminat tot ce era de azi — continui cu recapitulare").assertIsDisplayed()
    }

    @Test fun empty_selection_asks_for_a_topic() {
        show(FeedUiState(emptySelection = true, loading = false))
        rule.onNodeWithText("Alege cel puțin un topic").assertIsDisplayed()
        rule.onNodeWithText("Alege topicuri").performClick()
        assertEquals(1, openedSelector)
    }
}
