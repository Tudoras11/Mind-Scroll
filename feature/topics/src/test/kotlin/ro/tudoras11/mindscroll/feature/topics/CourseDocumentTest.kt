package ro.tudoras11.mindscroll.feature.topics

import ro.tudoras11.mindscroll.model.MotionIntensity
import ro.tudoras11.mindscroll.model.Palette
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CourseDocumentTest {
    private val palette = Palette("#4FD1C5", "#F6AD55", "#0B1220", "#111A2E", "#E2E8F0", "#CBD5E0")

    @Test fun injects_theme_before_head_end_and_motion_on_html() {
        val doc = courseDocument("<!DOCTYPE html><html lang=\"ro\"><head><title>x</title></head><body></body></html>", palette, "mono", MotionIntensity.REDUCED)
        assertTrue("<html data-motion=\"reduced\" lang=\"ro\">" in doc, doc)
        val style = doc.substringAfter("<title>x</title>").substringBefore("</head>")
        listOf("--primary:#4FD1C5", "--accent:#F6AD55", "--background:#0B1220", "--surface:#111A2E", "--on-background:#E2E8F0", "--on-surface:#CBD5E0", "--font-mono:", "--font-body:")
            .forEach { assertTrue(it in style, "$it lipsește din $style") }
        assertTrue("url(\"$COURSE_BASE_URL" + "font/mono\")" in style, style)
    }

    @Test fun without_head_style_goes_after_html_tag() {
        val doc = courseDocument("<!DOCTYPE html><HTML><body>b</body></HTML>", palette, "sans", MotionIntensity.OFF)
        assertTrue(doc.startsWith("<!DOCTYPE html><HTML data-motion=\"off\"><style>"), doc)
        assertTrue(doc.endsWith("<body>b</body></HTML>"), doc)
    }

    @Test fun invalid_palette_falls_back_to_default() {
        val doc = courseDocument("<!DOCTYPE html><html><head></head></html>", palette.copy(primary = "red;}*{x:y"), "sans", MotionIntensity.FULL)
        assertTrue("red;}" !in doc, doc)
        assertTrue("data-motion=\"full\"" in doc, doc)
    }

    /** `instant`: cursurile au `scroll-behavior: smooth`, iar drumul până la capitolul 12 ar trece prin toată pagina. */
    @Test fun chapter_script_jumps_to_that_chapter_and_again_after_fonts() {
        val js = chapterScrollScript(3)
        assertTrue("document.querySelectorAll('section.ch')[3]" in js, js)
        assertTrue("scrollIntoView({behavior:'instant'})" in js, js)
        assertTrue("document.fonts.ready" in js, js)
    }

    @Test fun font_url_maps_to_key() = assertEquals("serif-classic", fontKeyOf("${COURSE_BASE_URL}font/serif-classic"))
}
