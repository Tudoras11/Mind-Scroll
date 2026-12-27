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

    private fun net(
        nodes: List<NetworkNode> = listOf(NetworkNode("A", 0, 0), NetworkNode("B", 2, 0), NetworkNode("C", 1, 1)),
        links: List<NetworkLink> = listOf(NetworkLink(0, 1), NetworkLink(1, 2), NetworkLink(0, 2, blocked = true)),
        path: List<Int> = listOf(0, 1, 2),
        highlight: Int? = null,
    ) = Diagram.Network(nodes, links, path, highlight)

    @Test fun network_rules() {
        ok(net()); ok(net(path = emptyList(), highlight = 2))
        val (a, b, c) = net().nodes
        bad(net(nodes = listOf(a, b, c.copy(label = s(9)))), "max 8")
        bad(net(nodes = listOf(a, b, c.copy(y = 3))), "grilei")
        bad(net(nodes = listOf(a, b, c.copy(x = 0, y = 0))), "același loc")
        bad(net(nodes = listOf(a, b, NetworkNode("C", 1, 0)), path = listOf(1, 2)), "peste alt nod")
        bad(net(links = net().links + NetworkLink(1, 0)), "dublă")
        bad(net(links = net().links + NetworkLink(1, 7)), "inexistent")
        bad(net(path = listOf(0, 2)), "fără o legătură liberă")
        bad(net(path = listOf(0)), "un singur nod")
        bad(net(highlight = 3), "highlight")
        bad(net(nodes = List(3) { NetworkNode("n$it", 0, it) }, links = listOf(NetworkLink(0, 1)), path = emptyList()), "o singură coloană")
    }

    @Test fun sequence_rules() {
        fun seq(actors: Int = 2, n: Int = 2, to: Int = 1, label: String = "x") =
            Diagram.Sequence(List(actors) { "A$it" }, List(n) { SequenceMessage(0, if (it == 0) to else 1, label) })
        ok(seq()); ok(seq(3, 5, 2, s(24)))
        bad(seq(n = 6), "elemente"); bad(seq(actors = 4), "participanți"); bad(seq(to = 2), "capete"); bad(seq(to = 0), "capete")
        bad(Diagram.Sequence(listOf("A", s(13)), seq().items), "12")
    }

    @Test fun packet_rules() {
        fun packet(n: Int, size: Double = 1.0, display: String = "1") = Diagram.Packet(List(n - 1) { PacketField("e$it", 8.0, "8") } + PacketField("z", size, display))
        ok(packet(2)); ok(packet(6)); bad(packet(7), "elemente")
        bad(packet(3, size = 0.0), "mărime"); bad(packet(3, size = Double.NaN), "mărime"); bad(packet(3, display = s(13)), "12")
    }

    @Test fun compare_rules() {
        fun compare(n: Int, cell: String = "x", head: String = "HSRP") = Diagram.Compare(head, "VRRP", List(n) { CompareRow("c$it", if (it == 0) cell else "a", "b") })
        ok(compare(2, s(16), s(12))); ok(compare(4)); bad(compare(5), "criterii"); bad(compare(1), "criterii")
        bad(compare(2, s(17)), "16"); bad(compare(2, head = s(13)), "12"); bad(compare(2).copy(highlight = 2), "highlight")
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
