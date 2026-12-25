package ro.tudoras11.mindscroll.feature.topics

import ro.tudoras11.mindscroll.designsystem.DefaultPalette
import ro.tudoras11.mindscroll.model.MotionIntensity
import ro.tudoras11.mindscroll.model.Palette

/** Originea documentului; cererile spre ea sunt servite local (fonturi), restul primesc 404. */
const val COURSE_BASE_URL = "https://appassets.androidplatform.net/"

private val HEX = Regex("^#[0-9A-Fa-f]{6}$")
private val HTML_TAG = Regex("<html(\\s[^>]*)?>", RegexOption.IGNORE_CASE)
private val HEAD_END = Regex("</head>", RegexOption.IGNORE_CASE)

/** `https://appassets…/font/<key>` → `<key>`, altfel null. */
fun fontKeyOf(url: String): String? = url.removePrefix(COURSE_BASE_URL).takeIf { it != url && it.startsWith("font/") }?.removePrefix("font/")

/** Sare la capitolul [index] (de la 0) și încă o dată după fonturi, care schimbă înălțimea paginii. */
fun chapterScrollScript(index: Int): String =
    "(function(){var c=document.querySelectorAll('section.ch')[$index];if(!c)return;" +
        "var go=function(){c.scrollIntoView({behavior:'instant'})};go();document.fonts.ready.then(go)})()"

/** Culorile invalide (conținut stricat) cad pe paleta implicită, ca peste tot în aplicație. */
fun Palette.orDefault(): Palette =
    takeIf { listOf(primary, accent, background, surface, onBackground, onSurface).all(HEX::matches) } ?: DefaultPalette

/** Contractul din `course-authoring.md`: variabilele de culoare și font + `data-motion` pe `<html>`. */
fun courseDocument(html: String, palette: Palette, fontKey: String, motion: MotionIntensity): String {
    val p = palette.orDefault()
    val style = "<style>" +
        "@font-face{font-family:'MS Topic';src:url(\"${COURSE_BASE_URL}font/$fontKey\")}" +
        "@font-face{font-family:'MS Mono';src:url(\"${COURSE_BASE_URL}font/mono\")}" +
        ":root{--primary:${p.primary};--accent:${p.accent};--background:${p.background};--surface:${p.surface};" +
        "--on-background:${p.onBackground};--on-surface:${p.onSurface};" +
        "--font-body:'MS Topic',system-ui,sans-serif;--font-display:'MS Topic',system-ui,sans-serif;--font-mono:'MS Mono',monospace}" +
        "</style>"
    val motionAttr = " data-motion=\"${motion.name.lowercase()}\""
    val tag = HTML_TAG.find(html)
    val withMotion = if (tag == null) html else html.replaceRange(tag.range, tag.value.substring(0, 5) + motionAttr + tag.value.substring(5))
    HEAD_END.find(withMotion)?.let { return withMotion.replaceRange(it.range, style + it.value) }
    val afterHtml = HTML_TAG.find(withMotion)?.range?.last?.plus(1) ?: 0
    return withMotion.substring(0, afterHtml) + style + withMotion.substring(afterHtml)
}
