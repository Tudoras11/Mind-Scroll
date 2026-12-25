package ro.tudoras11.mindscroll.feature.topics

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import ro.tudoras11.mindscroll.data.db.DomainEntity
import ro.tudoras11.mindscroll.data.db.TopicEntity
import ro.tudoras11.mindscroll.designsystem.MotionIntensity
import ro.tudoras11.mindscroll.model.Selection
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class TopicsScreenTest {
    @get:Rule val rule = createComposeRule()

    private val domains = listOf(DomainEntity("net", "Networking", "🌐", 1), DomainEntity("ist", "Istorie", "🏛️", 2), DomainEntity("fil", "Filosofie", "🤔", 3), DomainEntity("ccnp-encor", "CCNP ENCOR", "🎓", 4))
    private fun topic(id: String, domain: String, title: String, order: Int) =
        TopicEntity(id, domain, title, "despre $title", "📘", order, "{}", "[]", "h", 1)
    private val topics = listOf(topic("bgp", "net", "BGP", 1), topic("mpls", "net", "MPLS", 2), topic("byz", "ist", "Bizanț", 3), topic("l2", "ccnp-encor", "Layer 2", 4))

    private val opened = mutableListOf<String>()

    private fun show(initial: Selection, due: Map<String, Int> = emptyMap(), unsupported: List<String> = emptyList()) {
        var sel by mutableStateOf(initial)
        rule.setContent {
            TopicsContent(
                state = topicsUiState(sel, domains, topics, due, newTopics = setOf("mpls"), unsupported = unsupported, mastery = mapOf("byz" to 0.375), courses = setOf("bgp")),
                onChange = { f -> sel = f(sel) },
                intensity = MotionIntensity.OFF,
                onOpenCourse = { opened += it },
                onOpenExam = { opened += "examen" },
            )
        }
    }

    private fun state(s: ToggleableState) = SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, s)

    @Test fun tapping_a_domain_toggles_all_its_topics() {
        show(Selection(all = false))
        rule.onNodeWithText("Networking").performClick()
        rule.onNodeWithText("BGP").assertIsOn()
        rule.onNodeWithText("MPLS").assertIsOn()
        rule.onNodeWithText("Bizanț").assertIsOff()
        rule.onNodeWithText("Networking").performClick()
        rule.onNodeWithText("BGP").assertIsOff()
        rule.onNodeWithText("MPLS").assertIsOff()
    }

    @Test fun one_topic_off_in_a_full_domain_shows_partial() {
        show(Selection())
        rule.onNodeWithText("MPLS").performClick()
        rule.onNodeWithText("Networking").assert(state(ToggleableState.Indeterminate))
        rule.onNodeWithText("Istorie").assert(state(ToggleableState.On))
        rule.onNodeWithText("BGP").assertIsOn()
        rule.onNodeWithText("Toate").assertIsOff()
    }

    @Test fun all_off_then_on_restores_everything() {
        show(Selection(all = false, topics = setOf("bgp")))
        rule.onNodeWithText("Toate").performClick()
        rule.onNodeWithText("Toate").assertIsOn()
        listOf("BGP", "MPLS", "Bizanț").forEach { rule.onNodeWithText(it).assertIsOn() }
        rule.onNodeWithText("Toate").performClick()
        listOf("BGP", "MPLS", "Bizanț").forEach { rule.onNodeWithText(it).assertIsOff() }
        rule.onNodeWithText("Toate").performClick()
        listOf("BGP", "MPLS", "Bizanț").forEach { rule.onNodeWithText(it).assertIsOn() }
    }

    @Test fun due_count_new_badge_and_unsupported_are_rendered() {
        show(Selection(), due = mapOf("bgp" to 4), unsupported = listOf("persia"))
        rule.onNodeWithText("de recapitulat: 4").assertExists()
        rule.onNodeWithText("stăpânire 38%").assertExists()
        rule.onNodeWithText("nou").assertExists()
        rule.onNodeWithText("Actualizează aplicația pentru topicul persia").assertExists()
        rule.onNodeWithText("Filosofie").assertDoesNotExist() // domeniu fără topicuri
    }

    @Test fun exam_button_only_on_the_encor_domain() {
        show(Selection())
        rule.onAllNodesWithText("Examen").assertCountEquals(1)
        rule.onNodeWithText("Examen").performClick()
        assertEquals(listOf("examen"), opened)
        rule.onNodeWithText("Layer 2").assertIsOn() // butonul nu schimbă selecția
    }

    @Test fun course_button_only_on_topics_with_course() {
        show(Selection())
        rule.onAllNodesWithText("Curs").assertCountEquals(1)
        rule.onNodeWithText("Curs").performClick()
        assertEquals(listOf("bgp"), opened)
        rule.onNodeWithText("BGP").assertIsOn() // butonul nu schimbă selecția
    }
}
