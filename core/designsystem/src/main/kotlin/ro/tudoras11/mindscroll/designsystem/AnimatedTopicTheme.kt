package ro.tudoras11.mindscroll.designsystem

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily

/** Tema topicului curent: culorile trec lin spre [target], fundalul animat face crossfade. */
@Composable
fun AnimatedTopicTheme(
    target: TopicTheme,
    intensity: MotionIntensity = MotionIntensity.FULL,
    content: @Composable () -> Unit,
) {
    val off = intensity == MotionIntensity.OFF
    val colorSpec: AnimationSpec<Color> = if (off) snap() else spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessLow)
    val t = target.colors
    val colors = t.copy(
        primary = animateColorAsState(t.primary, colorSpec, label = "primary").value,
        onPrimary = animateColorAsState(t.onPrimary, colorSpec, label = "onPrimary").value,
        secondary = animateColorAsState(t.secondary, colorSpec, label = "secondary").value,
        onSecondary = animateColorAsState(t.onSecondary, colorSpec, label = "onSecondary").value,
        background = animateColorAsState(t.background, colorSpec, label = "background").value,
        onBackground = animateColorAsState(t.onBackground, colorSpec, label = "onBackground").value,
        surface = animateColorAsState(t.surface, colorSpec, label = "surface").value,
        onSurface = animateColorAsState(t.onSurface, colorSpec, label = "onSurface").value,
        surfaceVariant = animateColorAsState(t.surfaceVariant, colorSpec, label = "surfaceVariant").value,
        onSurfaceVariant = animateColorAsState(t.onSurfaceVariant, colorSpec, label = "onSurfaceVariant").value,
    )
    val typography = remember(target.font) { Typography().withFont(target.font) }
    MaterialTheme(colorScheme = colors, typography = typography) {
        Box(Modifier.fillMaxSize()) {
            Crossfade(target.background, animationSpec = if (off) snap() else tween(600), label = "background") { bg ->
                AnimatedBackground(bg, colors, intensity, Modifier.fillMaxSize())
            }
            content()
        }
    }
}

private fun Typography.withFont(f: FontFamily): Typography {
    fun TextStyle.f() = copy(fontFamily = f)
    return copy(
        displayLarge = displayLarge.f(), displayMedium = displayMedium.f(), displaySmall = displaySmall.f(),
        headlineLarge = headlineLarge.f(), headlineMedium = headlineMedium.f(), headlineSmall = headlineSmall.f(),
        titleLarge = titleLarge.f(), titleMedium = titleMedium.f(), titleSmall = titleSmall.f(),
        bodyLarge = bodyLarge.f(), bodyMedium = bodyMedium.f(), bodySmall = bodySmall.f(),
        labelLarge = labelLarge.f(), labelMedium = labelMedium.f(), labelSmall = labelSmall.f(),
    )
}
