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

/** Hârtie care derivă lent: fibre fine și pete. */
internal val Parchment: BackgroundRenderer = { t, amount, c ->
    drawRect(c.background)
    val w = size.width
    val h = size.height
    val u = density
    repeat((40 * amount).toInt()) { i ->
        val y = wrap(rnd(i, 1) * h - t * 6 * u, h)
        val x = rnd(i, 2) * w
        val len = 40 * u + rnd(i, 3) * w * 0.4f
        drawLine(c.onBackground.copy(alpha = 0.035f), Offset(x, y), Offset(x + len, y + (rnd(i, 4) - 0.5f) * 6 * u), strokeWidth = u)
    }
    repeat((6 * amount).toInt()) { i ->
        val x = wrap(rnd(i, 5) * w + sin(t * 0.1f + i) * 20 * u, w)
        val y = wrap(rnd(i, 6) * h - t * 3 * u, h)
        drawCircle(c.secondary.copy(alpha = 0.05f), (30 + rnd(i, 7) * 60) * u, Offset(x, y))
    }
}
