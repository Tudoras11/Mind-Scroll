package ro.tudoras11.mindscroll.designsystem.diagram

import androidx.compose.ui.geometry.Rect
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import ro.tudoras11.mindscroll.model.Bar
import ro.tudoras11.mindscroll.model.Diagram
import ro.tudoras11.mindscroll.model.Event
import ro.tudoras11.mindscroll.model.Label
import ro.tudoras11.mindscroll.model.diagramErrors
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DiagramLayoutTest {
    /** Etichete de 24 de caractere: un singur cuvânt, trei cuvinte, un cuvânt lung între două scurte. */
    private val longest = listOf("nemaipomenitdelungcuvant", "trei cuvinte destul lung", "o constantinopolitană să")

    private fun biggest(label: String): List<Diagram> {
        fun labels(n: Int) = List(n) { Label(label) }
        return listOf(
            Diagram.Steps(labels(5), 1),
            Diagram.Timeline(List(5) { Event("secolul XVII", label) }, 1),
            Diagram.Bars(List(5) { Bar(label, 1.0 + it, "1.234.567 km") }, 1),
            Diagram.Cycle(labels(5), 1),
            Diagram.Layers(labels(5), 1),
            Diagram.Tree(label, labels(4), 1),
            Diagram.Number("1.234.5678", "patruzeci de caractere pentru o legendă!"),
        ).onEach { assertEquals(emptyList(), diagramErrors(it)) }
    }

    /** Toate combinațiile grele: formă × etichetă × lățime × mărimea fontului × font. */
    private fun everyWorstCase(check: (String, DiagramLayout, Float) -> Unit) {
        for (label in longest) for (d in biggest(label)) for (widthDp in listOf(272, 312, 600, 720)) {
            for (scale in listOf(1f, 1.3f, 2f)) for (font in listOf("sans", "mono", "serif-renaissance")) {
                val layout = testLayout(d, widthDp, scale, font)
                check("${d::class.simpleName} „$label” ${widthDp}dp ×$scale $font", layout, widthDp * TEST_DENSITY)
            }
        }
    }

    private fun DiagramLayout.texts() = parts.filterIsInstance<DiagramPart.Text>()

    @Test fun texts_stay_inside_width() = everyWorstCase { case, layout, width ->
        layout.texts().forEach {
            assertTrue(it.bounds.left >= -0.5f && it.bounds.right <= width + 0.5f, "$case: ${it.bounds}")
            assertTrue(it.bounds.top >= -0.5f && it.bounds.bottom <= layout.size.height + 0.5f, "$case: ${it.bounds}")
            assertTrue(!it.layout.hasVisualOverflow, "$case: text tăiat")
        }
    }

    @Test fun texts_do_not_overlap() = everyWorstCase { case, layout, _ ->
        val bounds = layout.texts().map { it.bounds.deflate(0.5f) }
        bounds.forEachIndexed { i, a -> bounds.drop(i + 1).forEach { b -> assertTrue(!a.overlaps(b), "$case: $a $b") } }
    }

    @Test fun boxes_do_not_overlap() {
        everyWorstCase { case, layout, _ -> assertBoxesApart(case, layout) }
        // Etichetele medii încap ca roată, deci trec pe altă așezare decât cele de lungime maximă.
        val medium = listOf("împăratul cere tribut", "provinciile se răscoală", "armata costă mai mult", "taxele cresc din nou", "apare un rival").map(::Label)
        for (n in 3..5) for (widthDp in listOf(272, 312, 400, 500, 560, 600, 720, 900)) for (scale in listOf(1f, 1.3f, 2f)) {
            for (font in listOf("sans", "mono", "serif-renaissance")) {
                assertBoxesApart("ciclu de $n ${widthDp}dp ×$scale $font", testLayout(Diagram.Cycle(medium.take(n)), widthDp, scale, font))
            }
        }
    }

    private fun assertBoxesApart(case: String, layout: DiagramLayout) {
        val boxes = layout.parts.filterIsInstance<DiagramPart.Box>().map { it.rect }
        boxes.forEachIndexed { i, a -> boxes.drop(i + 1).forEach { b -> assertTrue(!a.overlaps(b), "$case: $a $b") } }
    }

    @Test fun text_at_least_12sp() = everyWorstCase { case, layout, _ ->
        layout.texts().forEach { assertTrue(it.layout.layoutInput.style.fontSize.value >= 12f, case) }
    }

    @Test fun every_label_is_drawn() = everyWorstCase { case, layout, _ ->
        val expected = if (case.startsWith("Number")) 2 else if (case.startsWith("Timeline") || case.startsWith("Bars")) 10 else 5
        assertEquals(expected, layout.texts().size, case)
    }

    @Test fun normal_labels_take_at_most_two_lines() {
        val labels = listOf("anunță prefixul", "alege cea mai bună rută", "instalează ruta").map(::Label)
        listOf(Diagram.Steps(labels), Diagram.Cycle(labels), Diagram.Layers(labels), Diagram.Tree("router", labels)).forEach { d ->
            testLayout(d, 272, 1.3f).texts().forEach { assertTrue(it.layout.lineCount <= 2, "$d") }
        }
    }

    @Test fun slightly_smaller_text_is_preferred_to_a_second_line() {
        val labels = listOf("phishing prin e-mail", "programe de răscumpărare", "parole refolosite").map(::Label)
        val texts = testLayout(Diagram.Tree("amenințări", labels), 272, 1f, "mono").texts().drop(1)
        assertEquals(listOf(1, 1, 1), texts.map { it.layout.lineCount })
    }

    @Test fun two_line_labels_do_not_leave_a_lonely_word() {
        val text = testLayout(Diagram.Layers(listOf("alege cea mai bună rută", "x").map(::Label)), 272, 1.8f).texts().first().layout
        assertEquals(2, text.lineCount)
        assertTrue(text.getLineEnd(0, visibleEnd = true) < "alege cea mai bună".length, "prima linie ia ${text.getLineEnd(0)} caractere")
    }

    private fun boxes(d: Diagram): List<Rect> = testLayout(d).parts.filterIsInstance<DiagramPart.Box>().map { it.rect }

    @Test fun short_steps_are_horizontal() {
        val b = boxes(Diagram.Steps(List(3) { Label("AS ${it + 1}") }))
        assertEquals(1, b.map { it.top }.toSet().size)
        assertTrue(b.zipWithNext().all { (a, c) -> a.right < c.left })
    }

    @Test fun long_steps_are_vertical() {
        val b = boxes(Diagram.Steps(List(4) { Label("pasul cu numărul ${it + 1}") }))
        assertEquals(1, b.map { it.left }.toSet().size)
        assertTrue(b.zipWithNext().all { (a, c) -> a.bottom < c.top })
    }

    private fun bars(vararg values: Double) =
        testLayout(Diagram.Bars(values.map { Bar("x", it, "$it") })).parts.filterIsInstance<DiagramPart.Bar>().map { it.rect.width }

    @Test fun bar_lengths_are_proportional() {
        val (a, b) = bars(10.0, 5.0)
        assertEquals(2f, a / b, 0.001f)
    }

    @Test fun zero_bar_has_zero_length() = assertEquals(0f, bars(10.0, 0.0)[1])

    @Test fun highlight_marks_only_its_item() {
        val marked = testLayout(Diagram.Layers(List(3) { Label("L$it") }, highlight = 1)).parts.filterIsInstance<DiagramPart.Box>().map { it.highlight }
        assertEquals(listOf(false, true, false), marked)
    }

    @Test fun part_progress_ends_at_one() {
        for (steps in 1..6) for (step in 0 until steps) {
            assertEquals(0f, partProgress(step, steps, 0f))
            assertEquals(1f, partProgress(step, steps, 1f))
        }
        assertTrue(partProgress(0, 4, 0.4f) > partProgress(3, 4, 0.4f))
    }
}
