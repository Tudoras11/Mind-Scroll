package ro.tudoras11.mindscroll.designsystem

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontFamily
import ro.tudoras11.mindscroll.model.BackgroundSpec
import ro.tudoras11.mindscroll.model.Palette
import ro.tudoras11.mindscroll.model.ThemeSpec

@Immutable
data class TopicTheme(val colors: ColorScheme, val font: FontFamily, val background: BackgroundSpec, val particle: String)

// Înaintea lui DefaultTopicTheme: proprietățile top-level se inițializează în ordine.
private val HEX = Regex("^#[0-9A-Fa-f]{6}$")

val DefaultPalette = Palette("#7C9CFF", "#F6C177", "#10131A", "#181C25", "#E6E9F0", "#D5D9E2")

val DefaultTopicTheme = TopicTheme(
    colors = DefaultPalette.toColorScheme()!!,
    font = FontCatalog.Default,
    background = BackgroundSpec("default"),
    particle = "sparks",
)

/** Culorile invalide (conținut stricat) cad pe paleta implicită, nu dau crash. */
fun ThemeSpec.toTopicTheme() = TopicTheme(
    colors = palette.toColorScheme() ?: DefaultTopicTheme.colors,
    font = FontCatalog.family(font),
    background = background,
    particle = particle ?: DefaultTopicTheme.particle,
)

private fun Palette.toColorScheme(): ColorScheme? {
    val p = hex(primary) ?: return null
    val a = hex(accent) ?: return null
    val bg = hex(background) ?: return null
    val s = hex(surface) ?: return null
    val onBg = hex(onBackground) ?: return null
    val onS = hex(onSurface) ?: return null
    val base = if (bg.luminance() < 0.5f) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = p, onPrimary = readableOn(p),
        secondary = a, onSecondary = readableOn(a),
        background = bg, onBackground = onBg,
        surface = s, onSurface = onS,
        surfaceVariant = s, onSurfaceVariant = onS,
    )
}

private fun hex(s: String): Color? = if (HEX.matches(s)) Color(0xFF000000 or s.substring(1).toLong(16)) else null

/** Negru sau alb, care are contrastul mai mare pe [c]. */
private fun readableOn(c: Color): Color {
    val l = c.luminance()
    return if ((l + 0.05f) / 0.05f >= 1.05f / (l + 0.05f)) Color.Black else Color.White
}
