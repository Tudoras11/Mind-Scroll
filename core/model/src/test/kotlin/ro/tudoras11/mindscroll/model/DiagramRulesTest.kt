package ro.tudoras11.mindscroll.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DiagramRulesTest {
    private fun ok(d: Diagram) = assertEquals(emptyList(), diagramErrors(d), d.toString())
    private fun bad(d: Diagram, expected: String) {
        val errors = diagramErrors(d)
        assertEquals(1, errors.size, "$d: $errors")
        assertTrue(expected in errors[0], errors[0])
    }

    private fun labels(n: Int) = List(n) { Label("e$it") }
    private fun events(n: Int) = List(n) { Event("$it", "e$it") }
    private fun bars(n: Int) = List(n) { Bar("e$it", it + 1.0, "$it") }
    private fun s(n: Int) = "a".repeat(n)

    @Test fun item_counts() {
        fun check(range: IntRange, make: (Int) -> Diagram) {
            ok(make(range.first)); ok(make(range.last))
            bad(make(range.first - 1), "elemente"); bad(make(range.last + 1), "elemente")
        }
        check(2..5) { Diagram.Steps(labels(it)) }
        check(2..5) { Diagram.Timeline(events(it)) }
        check(2..5) { Diagram.Bars(bars(it)) }
        check(3..5) { Diagram.Cycle(labels(it)) }
        check(2..5) { Diagram.Layers(labels(it)) }
        check(2..4) { Diagram.Tree("r", labels(it)) }
    }

    @Test fun text_lengths() {
        ok(Diagram.Steps(labels(1) + Label(s(24)))); bad(Diagram.Steps(labels(1) + Label(s(25))), "24")
        ok(Diagram.Timeline(events(1) + Event(s(12), s(24))))
        bad(Diagram.Timeline(events(1) + Event(s(13), "x")), "12")
        ok(Diagram.Bars(bars(1) + Bar("x", 1.0, s(12)))); bad(Diagram.Bars(bars(1) + Bar("x", 1.0, s(13))), "12")
        ok(Diagram.Tree(s(24), labels(2))); bad(Diagram.Tree(s(25), labels(2)), "24")
        ok(Diagram.Number(s(10), s(40)))
        bad(Diagram.Number(s(11), "x"), "10"); bad(Diagram.Number("x", s(41)), "40")
    }

    @Test fun blank_text_is_an_error() = bad(Diagram.Steps(labels(1) + Label(" ")), "gol")

    @Test fun bar_values() {
        ok(Diagram.Bars(listOf(Bar("a", 0.0, "0"), Bar("b", 1.0, "1"))))
        bad(Diagram.Bars(listOf(Bar("a", -1.0, "-1"), Bar("b", 1.0, "1"))), "valoare")
        bad(Diagram.Bars(listOf(Bar("a", Double.NaN, "?"), Bar("b", 1.0, "1"))), "valoare")
        bad(Diagram.Bars(listOf(Bar("a", 0.0, "0"), Bar("b", 0.0, "0"))), "zero")
    }

    @Test fun highlight_in_range() {
        ok(Diagram.Steps(labels(3), highlight = 2))
        bad(Diagram.Steps(labels(3), highlight = 3), "highlight")
        bad(Diagram.Tree("r", labels(2), highlight = -1), "highlight")
    }
}
