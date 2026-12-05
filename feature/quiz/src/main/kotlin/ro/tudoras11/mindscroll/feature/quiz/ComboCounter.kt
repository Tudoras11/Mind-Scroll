package ro.tudoras11.mindscroll.feature.quiz

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import ro.tudoras11.mindscroll.designsystem.MindMotion
import ro.tudoras11.mindscroll.designsystem.MotionIntensity

/** „×N” de la 2 răspunsuri corecte la rând; pop la fiecare creștere, strălucire mai puternică la 3, 5 și 10. */
@Composable
fun ComboCounter(combo: Int, modifier: Modifier = Modifier, intensity: MotionIntensity = MotionIntensity.FULL) {
    val color = MaterialTheme.colorScheme.primary
    AnimatedVisibility(combo >= 2, modifier, enter = scaleIn(), exit = scaleOut()) {
        val scale = remember { Animatable(1f) }
        LaunchedEffect(combo) {
            if (intensity != MotionIntensity.OFF) {
                scale.snapTo(1.35f)
                scale.animateTo(1f, MindMotion.pop)
            }
        }
        val glow = when {
            combo >= 10 -> 0.6f
            combo >= 5 -> 0.4f
            combo >= 3 -> 0.25f
            else -> 0f
        }
        Text(
            "×$combo",
            Modifier
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                }
                .drawBehind {
                    if (glow > 0f) drawCircle(Brush.radialGradient(listOf(color.copy(alpha = glow), Color.Transparent)), radius = size.maxDimension)
                }
                .padding(horizontal = 8.dp),
            style = if (combo >= 10) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
            color = color,
        )
    }
}
