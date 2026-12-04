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

/** Forme organice care respiră. */
internal val Organic: BackgroundRenderer = { t, amount, c ->
    drawRect(c.background)
    val w = size.width
    val h = size.height
    val u = density
    repeat((5 * amount).toInt().coerceAtLeast(1)) { i ->
        val cx = w * (0.2f + 0.6f * rnd(i, 1)) + sin(t * 0.13f * (1 + rnd(i, 2))) * 40 * u
        val cy = h * (0.15f + 0.7f * rnd(i, 3)) + cos(t * 0.11f * (1 + rnd(i, 4))) * 40 * u
        val r = w * (0.18f + 0.12f * rnd(i, 5)) * (1 + 0.08f * sin(t * 0.6f + i))
        val color = if (i % 2 == 0) c.primary else c.secondary
        drawCircle(color.copy(alpha = 0.10f), r, Offset(cx, cy))
        drawCircle(color.copy(alpha = 0.08f), r * 0.6f, Offset(cx + r * 0.15f, cy - r * 0.1f))
    }
}
