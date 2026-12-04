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

/** Aer care tremură sub un soare jos. */
internal val HeatHaze: BackgroundRenderer = { t, amount, c ->
    drawRect(c.background)
    val w = size.width
    val h = size.height
    val u = density
    val sun = Offset(w * 0.78f, h * 0.16f)
    drawCircle(c.secondary.copy(alpha = 0.08f), w * 0.30f, sun)
    drawCircle(c.secondary.copy(alpha = 0.18f), w * 0.16f, sun)
    val n = (18 * amount).toInt().coerceAtLeast(1)
    repeat(n) { i ->
        val y = h * (i + 0.5f) / n + sin(t * 1.3f + i * 0.7f) * 4 * u
        val x = sin(t * 0.9f + i * 1.1f) * 10 * u
        val color = if (i % 2 == 0) c.secondary else c.primary
        drawRect(color.copy(alpha = 0.04f), Offset(x - 10 * u, y), Size(w + 20 * u, (2 + rnd(i, 1) * 6) * u))
    }
}
