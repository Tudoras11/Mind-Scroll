package ro.tudoras11.mindscroll.designsystem

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalView

/** Setarea de vibrații, furnizată de `MainActivity`. */
val LocalHapticsEnabled = compositionLocalOf { true }

/** [Haptics] care urmează setarea curentă din [LocalHapticsEnabled]. */
@Composable
fun rememberHaptics(): Haptics {
    val view = LocalView.current
    val enabled by rememberUpdatedState(LocalHapticsEnabled.current)
    return remember(view) { Haptics(view) { enabled } }
}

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
