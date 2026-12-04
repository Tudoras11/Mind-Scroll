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

/** Un bolovan care urcă panta, iar și iar. */
internal val RollingStone: BackgroundRenderer = { t, amount, c ->
    drawRect(c.background)
    val w = size.width
    val h = size.height
    val u = density
    val y0 = h * 0.85f
    val rise = h * 0.40f
    drawLine(c.onBackground.copy(alpha = 0.15f), Offset(0f, y0), Offset(w, y0 - rise), strokeWidth = 2 * u)
    val p = wrap(t * 0.03f, 1f)
    val r = 28 * u
    val center = Offset(w * p, y0 - rise * p - r)
    drawCircle(c.primary.copy(alpha = 0.5f), r, center)
    rotate(p * w / r * 57.3f, center) {
        drawLine(c.onBackground.copy(alpha = 0.3f), Offset(center.x - r * 0.6f, center.y), Offset(center.x + r * 0.3f, center.y + r * 0.4f), strokeWidth = 1.5f * u)
        drawLine(c.onBackground.copy(alpha = 0.25f), Offset(center.x, center.y - r * 0.7f), Offset(center.x + r * 0.2f, center.y - r * 0.1f), strokeWidth = 1.5f * u)
    }
    repeat((8 * amount).toInt()) { i ->
        val dx = (rnd(i, 1) - 0.5f) * r * 3
        val dy = wrap(t * 12 * u + rnd(i, 2) * r * 2, r * 2)
        drawCircle(c.onBackground.copy(alpha = 0.12f * (1 - dy / (r * 2))), (1 + rnd(i, 3) * 2) * u, Offset(center.x - r + dx, center.y + r - dy))
    }
}
