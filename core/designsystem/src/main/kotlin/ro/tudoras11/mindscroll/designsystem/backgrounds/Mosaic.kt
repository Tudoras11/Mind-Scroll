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

/** Tesere aurii care sclipesc. */
internal val Mosaic: BackgroundRenderer = { t, amount, c ->
    drawRect(c.background)
    val w = size.width
    val h = size.height
    val u = density
    val cell = 18 * u
    val gap = 2 * u
    val cols = (w / cell).toInt() + 1
    val rows = (h / cell).toInt() + 1
    val share = 0.25f * amount
    for (row in 0 until rows) for (col in 0 until cols) {
        val i = row * cols + col
        if (rnd(i, 1) < share) {
            val twinkle = 0.5f + 0.5f * sin(t * 1.5f + rnd(i, 2) * 6.28f)
            drawRect(c.secondary.copy(alpha = 0.12f + 0.25f * twinkle), Offset(col * cell, row * cell), Size(cell - gap, cell - gap))
        } else if (rnd(i, 3) < 0.15f) {
            drawRect(c.primary.copy(alpha = 0.08f), Offset(col * cell, row * cell), Size(cell - gap, cell - gap))
        }
    }
}
