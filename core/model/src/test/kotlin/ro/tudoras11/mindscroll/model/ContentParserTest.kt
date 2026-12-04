package ro.tudoras11.mindscroll.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class ContentParserTest {

    private val topicJson = """
        { "schemaVersion": 1, "id": "bgp", "domainId": "networking", "title": "BGP",
          "subtitle": "Border Gateway Protocol", "emoji": "🛰️", "order": 1,
          "theme": { "palette": { "primary": "#4FD1C5", "accent": "#F6AD55", "background": "#0B1220",
                                  "surface": "#111A2E", "onBackground": "#E2E8F0", "onSurface": "#E2E8F0" },
                     "font": "mono", "background": { "key": "terminal-packets", "speed": 1.0, "density": 1.0 },
                     "particle": "bits" },
          "attribution": ["RFC 4271"] }
    """

    private val factJson = """{ "id": "bgp-f-0001", "text": "BGP rulează peste TCP, portul 179.", "detail": null, "tags": [], "source": null, "quote": false }"""

    private val mcq = """{ "id": "bgp-q-0001", "type": "mcq", "prompt": "Port?", "options": ["178","179","180"], "correct": [1], "explanation": "TCP 179.", "factIds": ["bgp-f-0001"], "difficulty": 2 }"""
    private val fill = """{ "id": "bgp-q-0002", "type": "fill", "prompt": "Atribut?", "answers": ["LOCAL_PREF","local preference"], "hint": null, "explanation": "…", "factIds": [] }"""
    private val order = """{ "id": "bgp-q-0003", "type": "order", "prompt": "Ordinea?", "items": ["Weight","LOCAL_PREF","Locally originated","AS_PATH"], "explanation": "…", "factIds": [] }"""

    private fun bundle(
        schemaVersion: Int = 1,
        topic: String = topicJson,
        fact: String = factJson,
        questions: List<String> = listOf(mcq, fill, order),
    ) = """{ "schemaVersion": $schemaVersion, "topic": $topic, "facts": [$fact], "questions": [${questions.joinToString(",")}] }"""

    @Test
    fun parses_all_three_question_types() {
        val r = assertIs<ParseResult.Ok<TopicBundle>>(ContentParser.parseBundle(bundle()))
        assertEquals(
            listOf(Question.Mcq::class, Question.Fill::class, Question.Order::class),
            r.value.questions.map { it::class },
        )
        assertEquals(0, r.skippedQuestions)
    }

    @Test
    fun skips_unknown_question_type() {
        val match = """{ "id": "bgp-q-0004", "type": "match", "prompt": "?", "pairs": [["a","b"]], "explanation": "…", "factIds": [] }"""
        val r = assertIs<ParseResult.Ok<TopicBundle>>(
            ContentParser.parseBundle(bundle(questions = listOf(mcq, fill, order, match))),
        )
        assertEquals(3, r.value.questions.size)
        assertEquals(1, r.skippedQuestions)
    }

    @Test
    fun ignores_unknown_fields() {
        val json = bundle(
            topic = topicJson.replaceFirst("{", """{ "foo": 1,"""),
            fact = factJson.replaceFirst("{", """{ "foo": 1,"""),
            questions = listOf(mcq.replaceFirst("{", """{ "foo": 1,"""), fill, order),
        )
        assertIs<ParseResult.Ok<TopicBundle>>(ContentParser.parseBundle(json))
    }

    @Test
    fun rejects_higher_schema_version() {
        assertEquals(ParseResult.Unsupported(2), ContentParser.parseBundle(bundle(schemaVersion = 2)))
    }

    @Test
    fun malformed_json_is_invalid() {
        assertIs<ParseResult.Invalid>(ContentParser.parseBundle("{"))
    }

    @Test
    fun bundle_roundtrip() {
        val b = assertIs<ParseResult.Ok<TopicBundle>>(ContentParser.parseBundle(bundle())).value
        assertEquals(ParseResult.Ok(b), ContentParser.parseBundle(ContentParser.encodeBundle(b)))
    }
}
