package ro.tudoras11.mindscroll.model

import kotlin.math.pow

/** WCAG 2.x contrast for `#RRGGBB` colors. */
object Contrast {
    fun ratio(fgHex: String, bgHex: String): Double {
        val a = luminance(fgHex)
        val b = luminance(bgHex)
        return (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
    }

    fun passesAA(fgHex: String, bgHex: String): Boolean = ratio(fgHex, bgHex) >= 4.5

    private fun luminance(hex: String): Double {
        val rgb = hex.removePrefix("#").toInt(16)
        fun ch(shift: Int): Double {
            val c = ((rgb shr shift) and 0xFF) / 255.0
            return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * ch(16) + 0.7152 * ch(8) + 0.0722 * ch(0)
    }
}
