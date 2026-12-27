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
import ro.tudoras11.mindscroll.model.CompareRow
import ro.tudoras11.mindscroll.model.Diagram
import ro.tudoras11.mindscroll.model.Event
import ro.tudoras11.mindscroll.model.Label
import ro.tudoras11.mindscroll.model.NetworkLink
import ro.tudoras11.mindscroll.model.NetworkNode
import ro.tudoras11.mindscroll.model.PacketField
import ro.tudoras11.mindscroll.model.SequenceMessage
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

    private val network = Diagram.Network(
        listOf(NetworkNode("A", 0, 0), NetworkNode("B", 1, 0), NetworkNode("C", 1, 1)),
        listOf(NetworkLink(0, 1), NetworkLink(1, 2), NetworkLink(0, 2, blocked = true)), listOf(0, 1, 2),
    )

    private fun flow(d: Diagram, intensity: MotionIntensity): State<Float> {
        lateinit var f: State<Float>
        rule.mainClock.autoAdvance = false
        rule.setContent { f = rememberPacketFlow(d, active, intensity) }
        return f
    }

    @Test fun packet_starts_after_the_diagram_is_drawn_and_stops() {
        val f = flow(network, MotionIntensity.FULL)
        rule.mainClock.advanceTimeBy(1_000)
        assertTrue(f.value < 0f, "înainte să fie gata schema: ${f.value}")
        rule.mainClock.advanceTimeBy(700)
        assertTrue(f.value in 0f..1f, "pe drum: ${f.value}")
        rule.mainClock.advanceTimeBy(PACKET_PASSES * 1_500L)
        assertTrue(f.value < 0f, "după ultima trecere: ${f.value}")
    }

    @Test fun packet_does_not_move_with_reduced_motion() {
        val f = flow(network, MotionIntensity.REDUCED)
        rule.mainClock.advanceTimeBy(2_000)
        assertTrue(f.value < 0f)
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
            network to "Rețea, legături: A – B; B – C. Blocate: A – C. Drumul pachetului: A, B, C",
            Diagram.Sequence(listOf("client", "server"), listOf(SequenceMessage(0, 1, "cerere"), SequenceMessage(1, 0, "răspuns"))) to
                "Mesaje: client către server, cerere; server către client, răspuns",
            Diagram.Packet(listOf(PacketField("TPID", 16.0, "16 biți"), PacketField("PCP", 3.0, "3 biți"))) to "Câmpuri, în ordine: TPID, 16 biți; PCP, 3 biți",
            Diagram.Compare("HSRP", "VRRP", listOf(CompareRow("hello", "3 s", "1 s"), CompareRow("preempt", "oprit", "pornit"))) to
                "HSRP față de VRRP. hello: 3 s, 1 s; preempt: oprit, pornit",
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
