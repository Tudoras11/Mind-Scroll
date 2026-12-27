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

    /** Titlul topicului și răspunsul descoperit se scriu cu `primary`. */
    @Test fun low_primary_contrast() =
        singleError({ edit(topic, "\"primary\": \"#4FD1C5\"", "\"primary\": \"#1F4A6A\"") }, "contrast sub AA: primary")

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

    private val course = "networking/bgp/course.html"
    private fun File.course(html: String) = resolve(course).writeText(html)
    private val okCourse = "<!DOCTYPE html><html lang=\"ro\"><body><div data-fact-ids=\"bgp-f-0001  bgp-f-0002\"></div>" +
        "<a href=\"https://www.rfc-editor.org/rfc/rfc4271\">RFC</a></body></html>"

    @Test fun course_with_https_anchor_is_valid() =
        assertEquals(emptyList(), ContentValidator().validate(okContent().apply { course(okCourse) }))

    @Test fun course_too_large() = singleError({ course(okCourse + " ".repeat(256_001)) }, "250 KB")

    @Test fun course_missing_doctype() = singleError({ course(okCourse.removePrefix("<!DOCTYPE html>")) }, "DOCTYPE")

    @Test fun course_loads_external_resource() =
        singleError({ course(okCourse.replace("</body>", "<script src=\"https://cdn.x/a.js\"></script></body>")) }, "resursă externă")

    @Test fun course_unknown_fact_id() = singleError({ course(okCourse.replace("bgp-f-0002", "bgp-f-0099")) }, "bgp-f-0099")

    private fun File.hide(json: String) = edit(facts, "\"Al doilea fapt.\"", "\"Al doilea fapt.\", \"hide\": $json")

    @Test fun hide_is_valid() = assertEquals(emptyList(), ContentValidator().validate(okContent().apply { hide("[\"doilea\"]") }))

    @Test fun hide_must_be_in_the_text() = singleError({ hide("[\"treilea\"]") }, "bgp-f-0002: hide")

    private fun File.diagram(json: String, text: String = "Al doilea fapt.") =
        edit(facts, "\"Al doilea fapt.\"", "\"$text\", \"diagram\": $json")
    private val okDiagram = """{"type":"steps","items":[{"label":"a"},{"label":"b"}]}"""

    @Test fun valid_diagram() =
        assertEquals(emptyList(), ContentValidator().validate(okContent().apply { diagram(okDiagram, "a".repeat(140)) }))

    @Test fun unknown_diagram_type() = singleError({ diagram("""{"type":"pie"}""") }, "tip de schemă necunoscut: pie")

    @Test fun diagram_without_type() = singleError({ diagram("5") }, "tip de schemă necunoscut")

    @Test fun diagram_with_missing_data() = singleError({ diagram("""{"type":"steps"}""") }, "schemă stricată")

    @Test fun diagram_label_too_long() =
        singleError({ diagram("""{"type":"steps","items":[{"label":"a"},{"label":"${"b".repeat(25)}"}]}""") }, "24")

    @Test fun diagram_fact_text_too_long() = singleError({ diagram(okDiagram, "a".repeat(141)) }, "140")
}
