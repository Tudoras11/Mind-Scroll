package ro.tudoras11.mindscroll.model

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull

class DiagramTest {
    private fun json(s: String): JsonElement = Json.parseToJsonElement(s)

    private fun bundle(diagram: String?) = """
        { "schemaVersion": 1,
          "topic": { "schemaVersion": 1, "id": "t", "domainId": "d", "title": "T", "emoji": "x", "order": 1,
            "theme": { "palette": { "primary": "#4FD1C5", "accent": "#F6AD55", "background": "#0B1220",
              "surface": "#111A2E", "onBackground": "#E2E8F0", "onSurface": "#E2E8F0" },
              "font": "mono", "background": { "key": "fog" } } },
          "facts": [{ "id": "t-f-0001", "text": "Fapt."${diagram?.let { ", \"diagram\": $it" }.orEmpty()} }],
          "questions": [] }"""

    private fun parse(diagram: String?) = assertIs<ParseResult.Ok<TopicBundle>>(ContentParser.parseBundle(bundle(diagram))).value

    @Test fun parses_all_seven_types() {
        val ab = listOf(Label("a"), Label("b"))
        val abJson = """[{"label":"a"},{"label":"b"}]"""
        assertEquals(Diagram.Steps(ab, highlight = 1), parseDiagram(json("""{"type":"steps","items":$abJson,"highlight":1}""")))
        assertEquals(
            Diagram.Timeline(listOf(Event("1299", "a"), Event("1453", "b"))),
            parseDiagram(json("""{"type":"timeline","items":[{"when":"1299","label":"a"},{"when":"1453","label":"b"}]}""")),
        )
        assertEquals(
            Diagram.Bars(listOf(Bar("a", 10.0, "10%"), Bar("b", 5.5, "5,5%"))),
            parseDiagram(json("""{"type":"bars","items":[{"label":"a","value":10,"display":"10%"},{"label":"b","value":5.5,"display":"5,5%"}]}""")),
        )
        assertEquals(
            Diagram.Cycle(ab + Label("c")),
            parseDiagram(json("""{"type":"cycle","items":[{"label":"a"},{"label":"b"},{"label":"c"}]}""")),
        )
        assertEquals(Diagram.Layers(ab), parseDiagram(json("""{"type":"layers","items":$abJson}""")))
        assertEquals(Diagram.Tree("r", ab), parseDiagram(json("""{"type":"tree","root":"r","items":$abJson}""")))
        assertEquals(Diagram.Number("42", "c"), parseDiagram(json("""{"type":"number","value":"42","caption":"c"}""")))
    }

    @Test fun parses_the_network_types() {
        assertEquals(
            Diagram.Network(
                listOf(NetworkNode("A", 0, 0), NetworkNode("B", 1, 0), NetworkNode("C", 1, 1)),
                listOf(NetworkLink(0, 1), NetworkLink(1, 2), NetworkLink(0, 2, blocked = true)), path = listOf(0, 1, 2),
            ),
            parseDiagram(json("""{"type":"network","nodes":[{"label":"A","x":0,"y":0},{"label":"B","x":1,"y":0},{"label":"C","x":1,"y":1}],
                "links":[{"from":0,"to":1},{"from":1,"to":2},{"from":0,"to":2,"blocked":true}],"path":[0,1,2]}""")),
        )
        assertEquals(
            Diagram.Sequence(listOf("A", "B"), listOf(SequenceMessage(0, 1, "x"), SequenceMessage(1, 0, "y")), highlight = 1),
            parseDiagram(json("""{"type":"sequence","actors":["A","B"],"items":[{"from":0,"to":1,"label":"x"},{"from":1,"to":0,"label":"y"}],"highlight":1}""")),
        )
        assertEquals(
            Diagram.Packet(listOf(PacketField("TPID", 16.0, "16 biți"), PacketField("PCP", 3.0, "3 biți"))),
            parseDiagram(json("""{"type":"packet","items":[{"label":"TPID","size":16,"display":"16 biți"},{"label":"PCP","size":3,"display":"3 biți"}]}""")),
        )
        assertEquals(
            Diagram.Compare("HSRP", "VRRP", listOf(CompareRow("hello", "3 s", "1 s"), CompareRow("preempt", "oprit", "pornit"))),
            parseDiagram(json("""{"type":"compare","left":"HSRP","right":"VRRP","items":[{"label":"hello","left":"3 s","right":"1 s"},{"label":"preempt","left":"oprit","right":"pornit"}]}""")),
        )
    }

    @Test fun unknown_fields_are_ignored() =
        assertEquals(Diagram.Number("42", "c"), parseDiagram(json("""{"type":"number","value":"42","caption":"c","nou":1}""")))

    @Test fun missing_diagram_is_null() = assertNull(parseDiagram(null))

    @Test fun unknown_type_is_null() = assertNull(parseDiagram(json("""{"type":"pie"}""")))

    @Test fun broken_data_is_null() {
        for (s in listOf("\"text\"", "[]", "5", "{}", """{"type":5}""", """{"type":["steps"]}""", """{"type":"bars","items":[{"label":"a"}]}""")) {
            assertNull(parseDiagram(json(s)), s)
        }
    }

    @Test fun data_over_the_limits_is_null() =
        assertNull(parseDiagram(json("""{"type":"steps","items":[{"label":"${"a".repeat(25)}"},{"label":"b"}]}""")))

    @Test fun topic_with_broken_diagram_still_parses() = assertEquals("Fapt.", parse("5").facts.single().text)

    @Test fun null_diagram_means_no_diagram() = assertNull(parse("null").facts.single().diagram)

    @Test fun unknown_diagram_survives_roundtrip() {
        val b = parse("""{"type":"pie","slices":[1,2]}""")
        assertEquals(json("""{"type":"pie","slices":[1,2]}"""), b.facts.single().diagram)
        assertEquals(ParseResult.Ok(b), ContentParser.parseBundle(ContentParser.encodeBundle(b)))
    }

    @Test fun fact_without_diagram_encodes_as_before() = assertFalse("diagram" in ContentParser.encodeBundle(parse(null)))
}
