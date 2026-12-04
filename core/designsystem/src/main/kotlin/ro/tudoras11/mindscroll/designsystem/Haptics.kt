package ro.tudoras11.mindscroll.designsystem

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View

/** [enabled] vine din setarea de haptice (Task 16). */
class Haptics(private val view: View, private val enabled: () -> Boolean = { true }) {
    fun correct() = perform(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY)

    fun wrong() = perform(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS)

    fun celebrate() {
        correct()
        view.postDelayed({ correct() }, 110)
    }

    private fun perform(constant: Int) {
        if (enabled()) view.performHapticFeedback(constant)
    }
}
