package ro.tudoras11.mindscroll.designsystem.backgrounds

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.rotate
import ro.tudoras11.mindscroll.designsystem.BackgroundRenderer
import ro.tudoras11.mindscroll.designsystem.Hairline
import ro.tudoras11.mindscroll.designsystem.rnd
import ro.tudoras11.mindscroll.designsystem.wrap
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Ornamente care se rotesc lent. */
internal val Renaissance: BackgroundRenderer = { t, amount, c ->
    drawRect(c.background)
    val w = size.width
    val h = size.height
    val u = density
    val center = Offset(w / 2, h * 0.4f)
    val r = min(w, h) * 0.42f
    drawCircle(c.primary.copy(alpha = 0.10f), r, center, style = Hairline)
    drawCircle(c.secondary.copy(alpha = 0.12f), r * 0.35f, center, style = Hairline)
    val spokes = (12 * amount).toInt().coerceAtLeast(4)
    rotate(t * 4f, center) {
        repeat(spokes) { i ->
            rotate(i * 360f / spokes, center) {
                drawLine(c.primary.copy(alpha = 0.12f), Offset(center.x, center.y - r * 0.35f), Offset(center.x, center.y - r), strokeWidth = 1.5f * u)
                drawCircle(c.secondary.copy(alpha = 0.18f), 4 * u, Offset(center.x, center.y - r))
            }
        }
    }
    val small = Offset(w * 0.85f, h * 0.88f)
    rotate(-t * 7f, small) {
        repeat(8) { i ->
            rotate(i * 45f, small) {
                drawOval(c.secondary.copy(alpha = 0.12f), Offset(small.x - 4 * u, small.y - 36 * u), Size(8 * u, 30 * u))
            }
        }
    }
}
