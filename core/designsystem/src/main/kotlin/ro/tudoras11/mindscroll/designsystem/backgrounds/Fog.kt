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

/** Ceață densă care trece încet. */
internal val Fog: BackgroundRenderer = { t, amount, c ->
    drawRect(c.background)
    val w = size.width
    val h = size.height
    val u = density
    val span = w * 1.6f
    repeat((10 * amount).toInt()) { i ->
        val r = w * (0.3f + rnd(i, 1) * 0.4f)
        val x = wrap(rnd(i, 2) * span + t * (6 + rnd(i, 3) * 10) * u, span) - w * 0.3f
        val y = rnd(i, 4) * h + sin(t * 0.2f + i) * 12 * u
        drawCircle(c.onBackground.copy(alpha = 0.035f), r, Offset(x, y))
    }
}
