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

/** Stele pe trei planuri, cu parallax și sclipire. */
internal val Starfield: BackgroundRenderer = { t, amount, c ->
    drawRect(c.background)
    val w = size.width
    val h = size.height
    val u = density
    for (layer in 0..2) {
        val count = ((40 - layer * 14) * amount).toInt()
        val speed = (4 + layer * layer * 6 + layer * 3) * u
        val radius = (0.8f + layer * 0.6f) * u
        repeat(count) { i ->
            val k = i + layer * 1000
            val x = rnd(k, 1) * w
            val y = wrap(rnd(k, 2) * h + t * speed, h)
            val twinkle = 0.5f + 0.5f * sin(t * (1 + rnd(k, 3) * 2) + rnd(k, 4) * 6.28f)
            drawCircle(c.onBackground.copy(alpha = 0.3f + 0.5f * twinkle), radius, Offset(x, y))
        }
    }
}
