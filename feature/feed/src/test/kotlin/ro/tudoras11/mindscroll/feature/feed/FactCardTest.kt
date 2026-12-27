package ro.tudoras11.mindscroll.feature.feed

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import kotlinx.serialization.json.Json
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
    private val forgot = mutableListOf<String>()
    private val flags = mutableListOf<Pair<String, String?>>()
    private var openedSelector = 0

    private fun show(state: FeedUiState) = rule.setContent {
        FeedContent(
            state = state,
            onKnew = { knew += it }, onNew = {}, onForgot = { forgot += it }, onFlag = { id, note -> flags += id to note },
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

    /** Bug: întors la un card, un al doilea „știam” se nota și se număra din nou. */
    @Test fun a_graded_fact_cannot_be_graded_again() {
        show(FeedUiState(items = List(4, ::factCard), loading = false))
        rule.onNodeWithText("știam").performClick()
        rule.waitForIdle()
        rule.onRoot().performTouchInput { swipeDown(startY = centerY - 75f, endY = centerY + 75f, durationMillis = 80) }
        rule.waitForIdle()
        rule.onNodeWithText("Faptul 0").assertIsDisplayed()
        rule.onNodeWithText("știam").performClick()
        rule.waitForIdle()
        assertEquals(listOf("f0"), knew)
    }

    @Test fun tap_shows_detail() {
        show(FeedUiState(items = List(2, ::factCard), loading = false))
        rule.onNodeWithText("Faptul 0").performClick()
        rule.onNodeWithText("Detaliu 0").assertIsDisplayed()
    }

    private val port = Fact("port", "BGP rulează pe portul 179.", detail = "Detaliu port", hide = listOf("179"))
    private fun portCard(seen: Boolean, fact: Fact = port) = FeedCardUi(100, FeedItem.Fact(fact.id, "bgp"), topic, fact = fact, seen = seen)
    private fun showPort(seen: Boolean, fact: Fact = port) = show(FeedUiState(items = listOf(portCard(seen, fact), factCard(1)), loading = false))

    // Arborele neunit: cardul întreg e un singur nod pentru TalkBack.
    private fun part(t: String) = rule.onNodeWithText(t, substring = true, useUnmergedTree = true)

    @Test fun first_view_shows_the_whole_fact() {
        showPort(seen = false)
        part("portul 179").assertIsDisplayed()
        part("știam").assertIsDisplayed()
        part("arată răspunsul").assertDoesNotExist()
        part("am uitat").assertDoesNotExist()
    }

    @Test fun review_covers_the_answer_until_asked() {
        showPort(seen = true)
        part("179").assertDoesNotExist()
        part("mi-am amintit").assertDoesNotExist()
        part("știam").assertDoesNotExist()
        part("arată răspunsul").performClick()
        part("portul 179").assertIsDisplayed()
        part("mi-am amintit").assertIsDisplayed()
        part("arată răspunsul").assertDoesNotExist()
    }

    @Test fun covered_answer_is_not_read_by_talkback() {
        showPort(seen = true)
        rule.onNodeWithContentDescription("BGP rulează pe portul răspuns ascuns.", useUnmergedTree = true).assertIsDisplayed()
    }

    /** Detaliul poate conține răspunsul: prima atingere îl descoperă, abia a doua arată detaliul. */
    @Test fun tap_on_a_covered_card_reveals_the_answer_not_the_detail() {
        showPort(seen = true)
        rule.onNodeWithContentDescription("răspuns ascuns", substring = true).performClick()
        part("portul 179").assertIsDisplayed()
        part("Detaliu port").assertDoesNotExist()
        part("portul 179").performClick()
        part("Detaliu port").assertIsDisplayed()
    }

    @Test fun covered_card_hides_the_diagram_too() {
        val diagram = Json.parseToJsonElement("""{"type":"number","value":"179","caption":"portul BGP"}""")
        showPort(seen = true, port.copy(diagram = diagram))
        rule.onNodeWithContentDescription("179", substring = true, useUnmergedTree = true).assertDoesNotExist()
        part("arată răspunsul").performClick()
        rule.onNodeWithContentDescription("179", substring = true, useUnmergedTree = true).assertIsDisplayed()
    }

    @Test fun forgot_grades_and_advances() {
        showPort(seen = true)
        part("arată răspunsul").performClick()
        part("am uitat").performClick()
        rule.waitForIdle()
        assertEquals(listOf("port"), forgot)
        assertEquals(emptyList(), knew)
        part("Faptul 1").assertIsDisplayed()
    }

    @Test fun remembered_grades_as_known() {
        showPort(seen = true)
        part("arată răspunsul").performClick()
        part("mi-am amintit").performClick()
        rule.waitForIdle()
        assertEquals(listOf("port"), knew)
    }

    @Test fun review_without_hidden_part_shows_the_text_and_review_buttons() {
        showPort(seen = true, port.copy(hide = emptyList()))
        part("portul 179").assertIsDisplayed()
        part("am uitat").assertIsDisplayed()
        part("mi-am amintit").assertIsDisplayed()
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
