package ro.tudoras11.mindscroll.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HiddenAnswerTest {
    private val text = "Constantinopolul cade în 1453. Din 1453, orașul e capitală otomană."

    private fun hidden(text: String, vararg hide: String) = hiddenRanges(text, hide.toList()).map { text.substring(it) }

    @Test fun every_occurrence_is_hidden_in_text_order() =
        assertEquals(listOf("Constantinopolul", "1453", "1453"), hidden(text, "1453", "Constantinopolul"))

    @Test fun only_whole_words_are_hidden() {
        assertEquals(listOf(14..15), hiddenRanges("În 2012 a dat 12 ani.", listOf("12")))
        assertEquals(emptyList(), hiddenRanges("Orașele libere", listOf("Oraș")))
    }

    @Test fun a_digit_inside_a_longer_number_is_not_hidden() =
        assertEquals(listOf(7..7), hiddenRanges("cost = 2; metoda long = 2.000, adică 1,2 sau 2,5", listOf("2")))

    @Test fun punctuation_and_hyphen_end_a_word() = assertEquals(listOf("BGP", "179"), hidden("BGP-ul folosește portul 179.", "179", "BGP"))

    @Test fun missing_fragment_is_ignored() = assertEquals(emptyList(), hiddenRanges(text, listOf("1922", "")))

    @Test fun overlapping_fragments_become_one() = assertEquals(listOf("cade în 1453", "1453"), hidden(text, "cade în 1453", "1453"))

    @Test fun good_hide_has_no_errors() = assertEquals(emptyList(), hideErrors(text, listOf("1453", "Constantinopolul")))

    private fun error(expected: String, vararg hide: String) {
        val errors = hideErrors(text, hide.toList())
        assertEquals(1, errors.size, errors.toString())
        assertTrue(expected in errors[0], errors[0])
    }

    @Test fun fragment_not_in_text() = error("lipsește din text", "1922")
    @Test fun part_of_a_word() = error("lipsește din text", "Constantinopol")
    @Test fun blank_fragment() = error("gol", " ")
    @Test fun spaces_at_the_ends() = error("spații", " 1453")
    @Test fun too_many_fragments() = error("max 3", "1453", "cade", "orașul", "capitală")
    @Test fun overlapping_fragments() = error("se suprapun", "cade în 1453", "1453")
    @Test fun almost_everything_hidden() = error("60%", "Constantinopolul cade în 1453", "orașul e capitală otomană")
}
