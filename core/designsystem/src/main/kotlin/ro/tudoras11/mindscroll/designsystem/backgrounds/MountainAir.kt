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

/** Creste reci și zăpadă fină purtată de vânt. */
internal val MountainAir: BackgroundRenderer = { t, amount, c ->
    drawRect(c.background)
    val w = size.width
    val h = size.height
    val u = density
    for (layer in 0..1) {
        val base = h * (0.70f + layer * 0.12f)
        val alpha = 0.12f + layer * 0.10f
        val peaks = 6
        var prev = Offset(0f, base)
        for (k in 1..peaks) {
            val x = w * k / peaks
            val y = base - (if (k % 2 == 1) 1f else 0.3f) * h * (0.10f + rnd(k, layer + 10) * 0.12f)
            val next = Offset(x, y)
            drawLine(c.primary.copy(alpha = alpha), prev, next, strokeWidth = 1.5f * u)
            prev = next
        }
    }
    repeat((70 * amount).toInt()) { i ->
        val x = wrap(rnd(i, 1) * w + t * 10 * u * (0.5f + rnd(i, 3)) + sin(t + i) * 8 * u, w)
        val y = wrap(rnd(i, 2) * h + t * (20 + rnd(i, 4) * 25) * u, h)
        drawCircle(c.primary.copy(alpha = 0.35f), (0.8f + rnd(i, 5) * 1.6f) * u, Offset(x, y))
    }
}
