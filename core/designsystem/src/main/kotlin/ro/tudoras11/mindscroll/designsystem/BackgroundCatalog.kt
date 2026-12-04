package ro.tudoras11.mindscroll.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import ro.tudoras11.mindscroll.designsystem.backgrounds.DefaultBackground
import ro.tudoras11.mindscroll.designsystem.backgrounds.Fog
import ro.tudoras11.mindscroll.designsystem.backgrounds.HeatHaze
import ro.tudoras11.mindscroll.designsystem.backgrounds.LabelSwap
import ro.tudoras11.mindscroll.designsystem.backgrounds.Ledger
import ro.tudoras11.mindscroll.designsystem.backgrounds.Mosaic
import ro.tudoras11.mindscroll.designsystem.backgrounds.MountainAir
import ro.tudoras11.mindscroll.designsystem.backgrounds.Organic
import ro.tudoras11.mindscroll.designsystem.backgrounds.Parchment
import ro.tudoras11.mindscroll.designsystem.backgrounds.Renaissance
import ro.tudoras11.mindscroll.designsystem.backgrounds.RollingStone
import ro.tudoras11.mindscroll.designsystem.backgrounds.Starfield
import ro.tudoras11.mindscroll.designsystem.backgrounds.Steppe
import ro.tudoras11.mindscroll.designsystem.backgrounds.TerminalPackets
import ro.tudoras11.mindscroll.designsystem.backgrounds.Tiles
import ro.tudoras11.mindscroll.model.BackgroundSpec
import kotlin.math.floor
import kotlin.math.sin

/**
 * Desenează un frame. `t` = secunde × `speed`, `amount` = `density` din conținut.
 * Doar primitive pe Canvas: fără bitmap-uri, `Path` sau `Brush` noi la fiecare frame.
 */
typealias BackgroundRenderer = DrawScope.(t: Float, amount: Float, colors: ColorScheme) -> Unit

object BackgroundCatalog {
    val Default: BackgroundRenderer = DefaultBackground

    val renderers: Map<String, BackgroundRenderer> = mapOf(
        "parchment" to Parchment,
        "heat-haze" to HeatHaze,
        "rolling-stone" to RollingStone,
        "renaissance" to Renaissance,
        "mountain-air" to MountainAir,
        "fog" to Fog,
        "terminal-packets" to TerminalPackets,
        "label-swap" to LabelSwap,
        "mosaic" to Mosaic,
        "tiles" to Tiles,
        "steppe" to Steppe,
        "ledger" to Ledger,
        "starfield" to Starfield,
        "organic" to Organic,
    )

    fun renderer(key: String): BackgroundRenderer = renderers[key] ?: Default
}

/** Cu `OFF` desenează un singur frame static și nu cere deloc frame-uri. */
@Composable
fun AnimatedBackground(
    spec: BackgroundSpec,
    colors: ColorScheme,
    intensity: MotionIntensity,
    modifier: Modifier = Modifier,
) {
    val renderer = BackgroundCatalog.renderer(spec.key)
    val time = rememberBackgroundTime(spec.speed, intensity)
    // Timpul se citește doar în draw: un frame nou redesenează, nu recompune.
    Canvas(modifier) { renderer(time.floatValue, spec.density, colors) }
}

/** Secunde × viteză; cu `OFF` rămâne 0 și nu pornește nicio buclă de frame-uri. */
@Composable
internal fun rememberBackgroundTime(speed: Float, intensity: MotionIntensity): MutableFloatState {
    val time = remember { mutableFloatStateOf(0f) }
    if (intensity != MotionIntensity.OFF) {
        LaunchedEffect(speed, intensity) {
            val factor = speed * if (intensity == MotionIntensity.REDUCED) 0.35f else 1f
            val base = time.floatValue
            val start = withFrameNanos { it }
            while (true) {
                withFrameNanos { time.floatValue = base + (it - start) / 1_000_000_000f * factor }
            }
        }
    }
    return time
}

/** Pseudo-aleator determinist în [0, 1), fără alocări. */
internal fun rnd(i: Int, salt: Int): Float {
    val x = sin(i * 12.9898f + salt * 78.233f) * 43758.547f
    return x - floor(x)
}

internal fun wrap(v: Float, max: Float): Float = if (max <= 0f) 0f else ((v % max) + max) % max

/** Contur subțire refolosit (px); `Stroke` nou la fiecare frame ar aloca. */
internal val Hairline = Stroke(width = 2f)
