package ro.tudoras11.mindscroll.designsystem.diagram

import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import ro.tudoras11.mindscroll.designsystem.MotionIntensity
import ro.tudoras11.mindscroll.model.Bar
import ro.tudoras11.mindscroll.model.Diagram
import ro.tudoras11.mindscroll.model.Event
import ro.tudoras11.mindscroll.model.Label
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TopicDiagramTest {
    @get:Rule val rule = createComposeRule()

    private var active by mutableStateOf(true)

    private fun progress(intensity: MotionIntensity): State<Float> {
        lateinit var p: State<Float>
        rule.mainClock.autoAdvance = false
        rule.setContent { p = rememberDiagramProgress("schema", active, intensity) }
        return p
    }

    /** Cu ceasul oprit, recompunerea află de schimbare doar dacă notificarea e trimisă explicit. */
    private fun change(block: () -> Unit) = rule.runOnUiThread {
        block()
        Snapshot.sendApplyNotifications()
    }

    @Test fun description_lists_items_in_order() {
        val labels = listOf(Label("unu"), Label("doi"), Label("trei"))
        val expected = mapOf(
            Diagram.Steps(labels) to "Pași: unu; doi; trei",
            Diagram.Timeline(listOf(Event("1299", "întemeierea"), Event("1453", "Constantinopol"))) to "Cronologie: 1299, întemeierea; 1453, Constantinopol",
            Diagram.Bars(listOf(Bar("iBGP", 200.0, "200"), Bar("eBGP", 20.0, "20"))) to "Comparație: iBGP, 200; eBGP, 20",
            Diagram.Cycle(labels) to "Ciclu: unu; doi; trei",
            Diagram.Layers(labels) to "Straturi, de sus în jos: unu; doi; trei",
            Diagram.Tree("rădăcina", labels) to "rădăcina, cu ramurile: unu; doi; trei",
            Diagram.Number("179", "portul TCP") to "179, portul TCP",
        )
        val actual = mutableMapOf<Diagram, String>()
        rule.setContent { expected.keys.forEach { actual[it] = diagramDescription(it) } }
        rule.waitForIdle()
        assertEquals(expected, actual)
    }

    @Test fun diagram_is_announced_and_takes_space() {
        rule.setContent { TopicDiagram(Diagram.Number("179", "portul TCP"), active = true, intensity = MotionIntensity.OFF) }
        rule.onNodeWithContentDescription("179, portul TCP").assertIsDisplayed()
    }

    @Test fun off_shows_final_state_without_animation() {
        assertEquals(1f, progress(MotionIntensity.OFF).value)
    }

    @Test fun full_finishes_within_1200_ms() {
        val p = progress(MotionIntensity.FULL)
        rule.mainClock.advanceTimeBy(400)
        assertTrue(p.value in 0.01f..0.99f, "la 400 ms: ${p.value}")
        rule.mainClock.advanceTimeBy(850) // 1,2 s și cadrele de pornire
        assertEquals(1f, p.value)
    }

    @Test fun reduced_is_a_short_fade() {
        val p = progress(MotionIntensity.REDUCED)
        rule.mainClock.advanceTimeBy(260)
        assertEquals(1f, p.value)
    }

    @Test fun waits_until_active_then_plays() {
        active = false
        val p = progress(MotionIntensity.FULL)
        rule.mainClock.advanceTimeBy(2_000)
        assertEquals(0f, p.value)
        change { active = true }
        rule.mainClock.advanceTimeBy(1_300)
        assertEquals(1f, p.value)
    }

    @Test fun replays_on_return_and_ends_complete() {
        val p = progress(MotionIntensity.FULL)
        rule.mainClock.advanceTimeBy(500)
        change { active = false } // plecare la jumătatea animației
        rule.mainClock.advanceTimeBy(100)
        change { active = true }
        rule.mainClock.advanceTimeBy(200)
        assertTrue(p.value < 0.5f, "reia de la început: ${p.value}")
        rule.mainClock.advanceTimeBy(1_100)
        assertEquals(1f, p.value)
    }

    @Test fun turning_motion_off_completes_the_diagram() {
        var intensity by mutableStateOf(MotionIntensity.FULL)
        lateinit var p: State<Float>
        rule.mainClock.autoAdvance = false
        rule.setContent { p = rememberDiagramProgress("schema", active = false, intensity) }
        change { intensity = MotionIntensity.OFF }
        rule.mainClock.advanceTimeBy(100)
        assertEquals(1f, p.value)
    }
}
