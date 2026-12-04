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

/** Linii de orizont și rafale de vânt. */
internal val Steppe: BackgroundRenderer = { t, amount, c ->
    drawRect(c.background)
    val w = size.width
    val h = size.height
    val u = density
    drawCircle(c.secondary.copy(alpha = 0.2f), 40 * u, Offset(w * 0.2f, h * 0.55f))
    repeat(5) { i ->
        val y = h * (0.62f + i * 0.07f)
        drawLine(c.primary.copy(alpha = 0.10f + i * 0.03f), Offset(0f, y), Offset(w, y), strokeWidth = 1.5f * u)
    }
    repeat((30 * amount).toInt()) { i ->
        val y = h * (0.55f + rnd(i, 1) * 0.45f)
        val x = wrap(rnd(i, 2) * w + t * (60 + rnd(i, 3) * 80) * u, w + 80 * u) - 40 * u
        val len = (20 + rnd(i, 4) * 50) * u
        drawLine(c.onBackground.copy(alpha = 0.10f), Offset(x, y), Offset(x + len, y - len * 0.05f), strokeWidth = u)
    }
}
