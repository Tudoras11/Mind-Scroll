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

/** Etichete care își schimbă culoarea și valoarea la fiecare nod de pe traseu. */
internal val LabelSwap: BackgroundRenderer = { t, amount, c ->
    drawRect(c.background)
    val w = size.width
    val h = size.height
    val u = density
    val hop = w / 4
    for (route in 0..2) {
        val y = h * (0.3f + route * 0.25f)
        drawLine(c.onBackground.copy(alpha = 0.10f), Offset(0f, y), Offset(w, y), strokeWidth = u)
        for (k in 0..4) drawCircle(c.primary.copy(alpha = 0.25f), 6 * u, Offset(k * hop, y), style = Hairline)
        repeat((3 * amount).toInt().coerceAtLeast(1)) { i ->
            val x = wrap(rnd(i, route + 1) * w + t * (35 + route * 10) * u, w)
            val segment = (x / hop).toInt()
            val color = if ((segment + i) % 2 == 0) c.primary else c.secondary
            drawRoundRect(color.copy(alpha = 0.55f), Offset(x - 14 * u, y - 8 * u), Size(28 * u, 16 * u), CornerRadius(4 * u))
            drawRect(c.onBackground.copy(alpha = 0.5f), Offset(x - 10 * u, y - u), Size((6 + segment * 3) * u, 2 * u))
        }
    }
}
