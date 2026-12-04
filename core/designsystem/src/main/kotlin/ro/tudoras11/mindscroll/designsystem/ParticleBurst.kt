package ro.tudoras11.mindscroll.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Explozie scurtă de particule la fiecare schimbare a lui [trigger] (> 0). Stilurile: `PARTICLE_KEYS`; necunoscut → `sparks`. */
@Composable
fun ParticleBurst(
    trigger: Int,
    style: String,
    color: Color,
    modifier: Modifier = Modifier,
    intensity: MotionIntensity = MotionIntensity.FULL,
) {
    val progress = remember { Animatable(1f) }
    LaunchedEffect(trigger) {
        if (trigger > 0 && intensity != MotionIntensity.OFF) {
            progress.snapTo(0f)
            val ms = if (intensity == MotionIntensity.REDUCED) 400 else 750
            progress.animateTo(1f, tween(ms, easing = FastOutSlowInEasing))
        }
    }
    val count = if (intensity == MotionIntensity.REDUCED) 10 else 22
    Canvas(modifier) {
        val p = progress.value
        if (p >= 1f) return@Canvas
        val maxR = size.minDimension * 0.45f
        val alpha = 1f - p
        val unit = 1f * density
        repeat(count) { i ->
            val angle = (i.toFloat() / count) * 2f * PI.toFloat() + rnd(i, 7) * 0.4f
            val dist = maxR * p * (0.6f + 0.4f * rnd(i, 8))
            val pos = Offset(center.x + cos(angle) * dist, center.y + sin(angle) * dist + p * p * maxR * 0.25f)
            when (style) {
                "petals" -> rotate(angle * 57.3f + p * 180f, pos) {
                    drawOval(color.copy(alpha = alpha), Offset(pos.x - 6 * unit, pos.y - 3 * unit), Size(12 * unit, 6 * unit))
                }
                "bits" -> drawRect(color.copy(alpha = alpha), Offset(pos.x - 3 * unit, pos.y - 3 * unit), Size(6 * unit, 6 * unit))
                "coins" -> {
                    drawCircle(color.copy(alpha = alpha), 5 * unit, pos)
                    drawCircle(Color.White.copy(alpha = alpha * 0.5f), 2 * unit, pos)
                }
                "dust" -> drawCircle(color.copy(alpha = alpha * 0.6f), 2.5f * unit * (1f + rnd(i, 9)), pos)
                else -> drawLine(
                    color.copy(alpha = alpha), pos,
                    Offset(pos.x - cos(angle) * 10 * unit * alpha, pos.y - sin(angle) * 10 * unit * alpha),
                    strokeWidth = 2 * unit, cap = StrokeCap.Round,
                )
            }
        }
    }
}
