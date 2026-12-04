package ro.tudoras11.mindscroll.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class ContrastTest {

    @Test fun black_on_white_is_21() {
        assertEquals(21.0, Contrast.ratio("#000000", "#FFFFFF"), 0.01)
    }

    @Test fun close_greys_fail_aa() {
        assertFalse(Contrast.passesAA("#777777", "#888888"))
    }
}
