package ro.tudoras11.mindscroll.model

import kotlin.test.Test
import kotlin.test.assertEquals

class CountingTest {
    @Test fun numbers_agree_as_in_romanian() {
        val said = listOf(0, 1, 2, 19, 20, 45, 100, 101, 112, 120).map { roCount(it, "card", "carduri") }
        assertEquals(
            listOf("0 carduri", "1 card", "2 carduri", "19 carduri", "20 de carduri", "45 de carduri", "100 de carduri", "101 carduri", "112 carduri", "120 de carduri"),
            said,
        )
    }
}
