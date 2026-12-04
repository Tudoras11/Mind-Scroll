package ro.tudoras11.mindscroll.designsystem

import androidx.compose.ui.graphics.Color
import ro.tudoras11.mindscroll.model.BackgroundSpec
import ro.tudoras11.mindscroll.model.FONT_KEYS
import ro.tudoras11.mindscroll.model.Palette
import ro.tudoras11.mindscroll.model.ThemeSpec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertSame

class TopicThemeMapperTest {
    private val spec = ThemeSpec(
        Palette("#4FD1C5", "#F6AD55", "#0B1220", "#111A2E", "#E2E8F0", "#CBD5E1"),
        font = "mono", background = BackgroundSpec("terminal-packets", speed = 0.8f), particle = "bits",
    )

    @Test fun palette_hex_maps_to_colors() {
        val c = spec.toTopicTheme().colors
        assertEquals(Color(0xFF4FD1C5), c.primary)
        assertEquals(Color(0xFFF6AD55), c.secondary)
        assertEquals(Color(0xFF0B1220), c.background)
        assertEquals(Color(0xFF111A2E), c.surface)
        assertEquals(Color(0xFFE2E8F0), c.onBackground)
        assertEquals(Color(0xFFCBD5E1), c.onSurface)
    }

    @Test fun keeps_background_and_particle() {
        val t = spec.toTopicTheme()
        assertEquals(BackgroundSpec("terminal-packets", speed = 0.8f), t.background)
        assertEquals("bits", t.particle)
        assertSame(FontCatalog.family("mono"), t.font)
    }

    @Test fun unknown_font_key_gives_default_font() {
        assertSame(FontCatalog.Default, spec.copy(font = "comic").toTopicTheme().font)
    }

    @Test fun every_font_key_resolves() {
        FONT_KEYS.forEach { assertNotNull(FontCatalog.families[it], "font $it") }
    }

    @Test fun invalid_hex_falls_back_to_default_colors() {
        val broken = spec.copy(palette = spec.palette.copy(primary = "verde"))
        assertEquals(DefaultTopicTheme.colors, broken.toTopicTheme().colors)
    }
}
