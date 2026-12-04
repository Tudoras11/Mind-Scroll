package ro.tudoras11.mindscroll.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class AnswerCheckerTest {

    @Test fun normalize_strips_diacritics_case_punctuation_and_spaces() {
        assertEquals("stefan cel mare", AnswerChecker.normalize("  Ștefan cel Mare! "))
        assertEquals("intelepciune", AnswerChecker.normalize("ÎNȚELEPCIUNE"))
    }

    @Test fun fill_exact_after_normalization() {
        assertEquals(FillResult.Exact, AnswerChecker.checkFill("stefan cel mare", listOf("Ștefan cel Mare")))
        assertEquals(FillResult.Exact, AnswerChecker.checkFill("as path", listOf("AS_PATH", "as path")))
    }

    @Test fun fill_tolerates_one_typo_on_long_answers() {
        val r = AnswerChecker.checkFill("constantinopol", listOf("Constantinopole"))
        assertIs<FillResult.Tolerated>(r)
        assertEquals("Constantinopole", r.canonical)
    }

    @Test fun fill_rejects_distance_two() {
        assertEquals(FillResult.Wrong, AnswerChecker.checkFill("conztantinopal", listOf("Constantinopole")))
    }

    @Test fun fill_no_tolerance_on_short_answers() {
        assertEquals(FillResult.Wrong, AnswerChecker.checkFill("ago", listOf("AGP")))
    }

    @Test fun fill_digits_must_match_exactly() {
        assertEquals(FillResult.Wrong, AnswerChecker.checkFill("1435", listOf("1453")))
        assertEquals(FillResult.Exact, AnswerChecker.checkFill("1453", listOf("1453")))
    }

    @Test fun order_reports_per_item() {
        assertEquals(
            OrderResult(false, listOf(false, false, true)),
            AnswerChecker.checkOrder(listOf("b", "a", "c"), listOf("a", "b", "c")),
        )
    }

    @Test fun mcq_requires_exact_set() {
        assertTrue(AnswerChecker.checkMcq(setOf(1), listOf(1)))
        assertFalse(AnswerChecker.checkMcq(setOf(0, 1), listOf(1)))
    }
}
