package ro.tudoras11.mindscroll.designsystem

import android.view.View
import org.robolectric.RuntimeEnvironment
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class HapticsTest {
    @Test fun toggling_haptics_off_makes_haptics_a_no_op() {
        var performed = 0
        val view = object : View(RuntimeEnvironment.getApplication()) {
            override fun performHapticFeedback(feedbackConstant: Int): Boolean { performed++; return true }
        }
        var enabled = true
        val haptics = Haptics(view) { enabled }
        haptics.correct()
        assertEquals(1, performed)
        enabled = false
        haptics.correct()
        haptics.wrong()
        assertEquals(1, performed)
    }
}
