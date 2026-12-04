package ro.tudoras11.mindscroll.cli

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ContentValidatorTest {

    private fun singleError(mutate: File.() -> Unit, expected: String) {
        val root = okContent().apply(mutate)
        val errors = ContentValidator().validate(root)
        assertEquals(1, errors.size, errors.toString())
        assertTrue(expected in errors[0].message, errors[0].toString())
    }

    private val facts = "networking/bgp/facts.json"
    private val questions = "networking/bgp/questions.json"
    private val topic = "networking/bgp/topic.json"

    @Test fun valid_content_has_no_errors() = assertEquals(emptyList(), ContentValidator().validate(okContent()))

    @Test fun duplicate_id() = singleError({ edit(facts, "bgp-f-0002", "bgp-f-0001") }, "id duplicat")

    @Test fun bad_id_format() = singleError({ edit(facts, "bgp-f-0002", "bgp-fact-2") }, "format id")

    @Test fun missing_fact_reference() =
        singleError({ edit(questions, "\"bgp-f-0001\"", "\"bgp-f-0099\"") }, "fapt inexistent")

    @Test fun unknown_font() = singleError({ edit(topic, "\"mono\"", "\"comic\"") }, "font necunoscut")

    @Test fun unknown_background() =
        singleError({ edit(topic, "terminal-packets", "lava") }, "fundal necunoscut")

    @Test fun low_contrast() =
        singleError({ edit(topic, "\"onBackground\": \"#E2E8F0\"", "\"onBackground\": \"#1A2233\"") }, "contrast")

    @Test fun fact_too_long() =
        singleError({ edit(facts, "Al doilea fapt.", "a".repeat(281)) }, "280")

    @Test fun mcq_with_two_options() =
        singleError({ edit(questions, "[\"a\",\"b\",\"c\",\"d\"]", "[\"a\",\"b\"]") }, "variante")

    @Test fun order_with_seven_items() =
        singleError({ edit(questions, "[\"a\",\"b\",\"c\"]", "[\"a\",\"b\",\"c\",\"d\",\"e\",\"f\",\"g\"]") }, "elemente")

    @Test fun correct_index_out_of_range() =
        singleError({ edit(questions, "\"correct\": [1]", "\"correct\": [7]") }, "correct")

    @Test fun unknown_domain() =
        singleError({ edit(topic, "\"domainId\": \"networking\"", "\"domainId\": \"istorie\"") }, "domeniu")

    @Test fun folder_name_differs_from_id() =
        singleError({ resolve("networking/bgp").renameTo(resolve("networking/bgp2")) }, "folder")
}
