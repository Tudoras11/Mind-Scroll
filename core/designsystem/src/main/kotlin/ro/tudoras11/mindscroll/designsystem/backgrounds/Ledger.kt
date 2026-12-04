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

/** Grilă de registru cu cifre care urcă și se sting. */
internal val Ledger: BackgroundRenderer = { t, amount, c ->
    drawRect(c.background)
    val w = size.width
    val h = size.height
    val u = density
    val line = 28 * u
    var y = line
    while (y < h) { drawLine(c.primary.copy(alpha = 0.08f), Offset(0f, y), Offset(w, y), strokeWidth = u); y += line }
    drawLine(c.secondary.copy(alpha = 0.25f), Offset(56 * u, 0f), Offset(56 * u, h), strokeWidth = 1.5f * u)
    drawLine(c.primary.copy(alpha = 0.06f), Offset(w * 0.6f, 0f), Offset(w * 0.6f, h), strokeWidth = u)
    drawLine(c.primary.copy(alpha = 0.06f), Offset(w * 0.8f, 0f), Offset(w * 0.8f, h), strokeWidth = u)
    repeat((26 * amount).toInt()) { i ->
        val x = 72 * u + rnd(i, 1) * (w - 100 * u).coerceAtLeast(0f)
        val gy = h - wrap(t * (14 + rnd(i, 2) * 18) * u + rnd(i, 3) * h, h + 40 * u)
        val alpha = 0.35f * (gy / h).coerceIn(0f, 1f)
        drawRect(c.primary.copy(alpha = alpha), Offset(x, gy), Size(5 * u, 9 * u), style = Hairline)
        if (i % 2 == 0) drawRect(c.primary.copy(alpha = alpha), Offset(x + 8 * u, gy), Size(5 * u, 9 * u), style = Hairline)
    }
}
