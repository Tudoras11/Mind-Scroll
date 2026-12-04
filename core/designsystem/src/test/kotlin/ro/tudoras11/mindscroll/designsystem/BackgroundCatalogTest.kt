package ro.tudoras11.mindscroll.designsystem

import androidx.compose.runtime.MutableFloatState
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import ro.tudoras11.mindscroll.model.BACKGROUND_KEYS
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BackgroundCatalogTest {
    @get:Rule val rule = createComposeRule()

    @Test fun every_background_key_has_a_renderer() {
        assertEquals(emptySet(), BACKGROUND_KEYS - BackgroundCatalog.renderers.keys)
    }

    @Test fun unknown_key_uses_default_renderer() {
        assertSame(BackgroundCatalog.Default, BackgroundCatalog.renderer("nope"))
    }

    @Test fun every_renderer_draws_a_frame() {
        val bitmap = ImageBitmap(360, 780)
        (BackgroundCatalog.renderers.values + BackgroundCatalog.Default).forEach { renderer ->
            listOf(0f, 37.5f, 3_600f).forEach { t ->
                CanvasDrawScope().draw(Density(2.5f), LayoutDirection.Ltr, Canvas(bitmap), Size(360f, 780f)) {
                    renderer(t, 1f, DefaultTopicTheme.colors)
                }
            }
        }
    }

    @Test fun off_requests_no_frames_and_stays_static() {
        val time = timeAfter(MotionIntensity.OFF)
        assertEquals(0f, time.floatValue)
        rule.waitForIdle() // fără bucla de frame-uri, Compose ajunge idle
    }

    @Test fun full_advances_with_the_clock() {
        assertTrue(timeAfter(MotionIntensity.FULL).floatValue in 0.9f..1.1f)
    }

    @Test fun reduced_runs_slower() {
        assertTrue(timeAfter(MotionIntensity.REDUCED).floatValue in 0.3f..0.4f)
    }

    private fun timeAfter(intensity: MotionIntensity): MutableFloatState {
        lateinit var time: MutableFloatState
        rule.mainClock.autoAdvance = false
        rule.setContent { time = rememberBackgroundTime(speed = 1f, intensity = intensity) }
        rule.mainClock.advanceTimeBy(1_000)
        return time
    }
}
