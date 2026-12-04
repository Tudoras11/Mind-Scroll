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

/** Grilă de rețea pe care circulă pachete. */
internal val TerminalPackets: BackgroundRenderer = { t, amount, c ->
    drawRect(c.background)
    val w = size.width
    val h = size.height
    val u = density
    val step = 48 * u
    val grid = c.primary.copy(alpha = 0.07f)
    var x = 0f
    while (x < w) { drawLine(grid, Offset(x, 0f), Offset(x, h), strokeWidth = u); x += step }
    var y = 0f
    while (y < h) { drawLine(grid, Offset(0f, y), Offset(w, y), strokeWidth = u); y += step }
    val rows = (h / step).toInt().coerceAtLeast(1)
    val cols = (w / step).toInt().coerceAtLeast(1)
    repeat((24 * amount).toInt()) { i ->
        val color = if (i % 3 == 0) c.secondary else c.primary
        val speed = (30 + rnd(i, 3) * 60) * u
        if (i % 2 == 0) {
            val py = (rnd(i, 1) * rows).toInt() * step
            val px = wrap(rnd(i, 2) * w + t * speed, w + 40 * u) - 20 * u
            drawRect(color.copy(alpha = 0.2f), Offset(px - 24 * u, py - u), Size(24 * u, 2 * u))
            drawRect(color.copy(alpha = 0.7f), Offset(px, py - 2 * u), Size(10 * u, 4 * u))
        } else {
            val px = (rnd(i, 1) * cols).toInt() * step
            val py = wrap(rnd(i, 2) * h + t * speed, h + 40 * u) - 20 * u
            drawRect(color.copy(alpha = 0.2f), Offset(px - u, py - 24 * u), Size(2 * u, 24 * u))
            drawRect(color.copy(alpha = 0.7f), Offset(px - 2 * u, py), Size(4 * u, 10 * u))
        }
    }
}
