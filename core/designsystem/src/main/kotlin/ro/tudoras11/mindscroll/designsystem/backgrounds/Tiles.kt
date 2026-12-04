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

/** Faianță geometrică: romburi care pulsează în val dinspre centru. */
internal val Tiles: BackgroundRenderer = { t, _, c ->
    drawRect(c.background)
    val w = size.width
    val h = size.height
    val u = density
    val cell = 56 * u
    val half = cell * 0.32f
    var y = cell / 2
    while (y < h + cell) {
        var x = cell / 2
        while (x < w + cell) {
            val dx = x - w / 2
            val dy = y - h / 2
            val dist = kotlin.math.sqrt(dx * dx + dy * dy)
            val pulse = 0.5f + 0.5f * sin(t * 1.2f - dist / (120 * u))
            val center = Offset(x, y)
            rotate(45f, center) {
                drawRect(c.primary.copy(alpha = 0.10f + 0.16f * pulse), Offset(x - half, y - half), Size(half * 2, half * 2), style = Hairline)
                drawRect(c.secondary.copy(alpha = 0.18f * pulse), Offset(x - half * 0.3f, y - half * 0.3f), Size(half * 0.6f, half * 0.6f))
            }
            x += cell
        }
        y += cell
    }
}
