package ro.tudoras11.mindscroll.designsystem

import android.provider.Settings
import androidx.compose.animation.core.KeyframesSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

typealias MotionIntensity = ro.tudoras11.mindscroll.model.MotionIntensity

/** Setarea utilizatorului, furnizată de `MainActivity`. */
val LocalMotionSetting = compositionLocalOf { MotionIntensity.FULL }

/** `OFF` când animațiile de sistem sunt oprite (scara animatorului = 0), altfel setarea utilizatorului. */
@Composable
fun rememberMotionIntensity(setting: MotionIntensity = LocalMotionSetting.current): MotionIntensity {
    val context = LocalContext.current
    // shortcut: scara se citește o dată per context; o schimbare din Setări se vede la următoarea pornire.
    val scale = remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    }
    return if (scale == 0f) MotionIntensity.OFF else setting
}

object MindMotion {
    /** Intrarea și așezarea cardurilor: fără overshoot vizibil. */
    val cardSpring: SpringSpec<Float> = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)

    /** Răspuns corect: scale pop cu overshoot jucăuș. */
    val pop: SpringSpec<Float> = spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium)

    /** Răspuns greșit: offset orizontal în dp, 2–3 oscilații, ~360 ms. */
    val shake: KeyframesSpec<Float> = keyframes {
        durationMillis = 360
        0f at 0
        -12f at 60
        12f at 120
        -8f at 180
        8f at 240
        -3f at 300
        0f at 360
    }
}
