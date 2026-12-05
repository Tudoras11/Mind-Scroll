package ro.tudoras11.mindscroll.designsystem

import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight

/** Cheile din `FONT_KEYS` → fonturi OFL din `res/font` (fonturi variabile, licențele în `res/raw`). */
object FontCatalog {
    @OptIn(ExperimentalTextApi::class)
    private fun variable(res: Int) = FontFamily(
        listOf(400, 500, 600, 700).map { w ->
            Font(res, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
        },
    )

    /** Fișierele, și pentru WebView-ul cursului. */
    val resources: Map<String, Int> = mapOf(
        "serif-classic" to R.font.eb_garamond,
        "serif-renaissance" to R.font.cinzel,
        "sans" to R.font.inter,
        "mono" to R.font.jetbrains_mono,
        "display" to R.font.playfair_display,
    )

    val families: Map<String, FontFamily> = resources.mapValues { variable(it.value) }

    val Default: FontFamily = families.getValue("sans")

    fun family(key: String): FontFamily = families[key] ?: Default

    /** Pentru Setări → Despre. */
    val licenses = listOf(
        "EB Garamond" to R.raw.ofl_eb_garamond,
        "Cinzel" to R.raw.ofl_cinzel,
        "Inter" to R.raw.ofl_inter,
        "JetBrains Mono" to R.raw.ofl_jetbrains_mono,
        "Playfair Display" to R.raw.ofl_playfair_display,
    )
}
