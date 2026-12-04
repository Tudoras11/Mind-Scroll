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

/** Fallback pentru chei necunoscute: două pete de culoare care derivă lent. */
internal val DefaultBackground: BackgroundRenderer = { t, _, c ->
    drawRect(c.background)
    val w = size.width
    val h = size.height
    drawCircle(c.primary.copy(alpha = 0.10f), w * 0.6f, Offset(w * (0.3f + 0.15f * sin(t * 0.2f)), h * (0.3f + 0.1f * cos(t * 0.17f))))
    drawCircle(c.secondary.copy(alpha = 0.08f), w * 0.5f, Offset(w * (0.7f + 0.15f * cos(t * 0.15f)), h * (0.75f + 0.1f * sin(t * 0.22f))))
}
