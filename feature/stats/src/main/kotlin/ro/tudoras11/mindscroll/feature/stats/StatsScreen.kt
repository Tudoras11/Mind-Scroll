package ro.tudoras11.mindscroll.feature.stats

import android.text.format.DateUtils
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ro.tudoras11.mindscroll.designsystem.AnimatedTopicTheme
import ro.tudoras11.mindscroll.designsystem.DefaultTopicTheme
import ro.tudoras11.mindscroll.designsystem.MindMotion
import ro.tudoras11.mindscroll.designsystem.MotionIntensity
import ro.tudoras11.mindscroll.designsystem.ParticleBurst
import ro.tudoras11.mindscroll.designsystem.rememberMotionIntensity
import ro.tudoras11.mindscroll.srs.Retention
import ro.tudoras11.mindscroll.srs.RetentionTrend
import kotlin.math.roundToInt

/** `MistakesScreen` folosește același [StatsViewModel]; navigația (Task 17) îl dă amândurora. */
@Composable
fun StatsScreen(onOpenMistakes: () -> Unit, viewModel: StatsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    state?.let { StatsContent(it, onOpenMistakes, rememberMotionIntensity()) }
}

@Composable
fun StatsContent(state: StatsUiState, onOpenMistakes: () -> Unit, intensity: MotionIntensity) {
    AnimatedTopicTheme(DefaultTopicTheme, intensity) {
        val colors = MaterialTheme.colorScheme
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(stringResource(R.string.stats_title), style = MaterialTheme.typography.headlineMedium, color = colors.onBackground)
            Text(stringResource(R.string.streak_days, state.streak), style = MaterialTheme.typography.titleMedium, color = colors.onBackground)
            Text(stringResource(R.string.total_time, formatDuration(state.totalTimeMs)), style = MaterialTheme.typography.titleMedium, color = colors.onBackground)
            Text(stringResource(R.string.goal_history, state.goal), style = MaterialTheme.typography.labelLarge, color = colors.onBackground.copy(alpha = 0.7f))
            Heatmap(state.heatmap, state.goal)
            RetentionCard(state.retention)
            Button(onOpenMistakes) { Text(stringResource(R.string.my_mistakes, state.mistakes.size)) }
            state.topics.forEach { TopicStatsCard(it, intensity) }
        }
    }
}

@Composable
private fun RetentionCard(retention: RetentionTrend) {
    val colors = MaterialTheme.colorScheme
    val small = MaterialTheme.typography.bodySmall
    val dim = colors.onSurface.copy(alpha = 0.75f)
    Surface(color = colors.surface.copy(alpha = 0.88f), shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.retention_title), style = MaterialTheme.typography.labelLarge, color = colors.primary)
            val recent = retention.recent.percent
            if (recent == null) {
                Text(stringResource(R.string.retention_wait, Retention.MIN_ANSWERS, retention.recent.total), style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
            } else {
                Text(stringResource(R.string.retention_recent, recent), style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                Text(stringResource(R.string.retention_basis, retention.recent.total), style = small, color = dim)
            }
            retention.before.percent?.let { Text(stringResource(R.string.retention_before, it, retention.before.total), style = small, color = dim) }
        }
    }
}

internal fun formatDuration(ms: Long): String {
    val minutes = ms / 60_000
    return if (minutes < 60) "$minutes min" else "${minutes / 60} h ${minutes % 60} min"
}

/** 12 coloane (săptămâni) × 7 rânduri; intensitatea = cât din obiectiv s-a atins. */
@Composable
private fun Heatmap(days: List<Int>, goal: Int) {
    val color = MaterialTheme.colorScheme.primary
    val empty = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f)
    Canvas(Modifier.fillMaxWidth().height(110.dp)) {
        val weeks = (days.size + 6) / 7
        val gap = 3.dp.toPx()
        val cell = minOf((size.width - gap * (weeks - 1)) / weeks, (size.height - gap * 6) / 7)
        days.forEachIndexed { i, count ->
            val fraction = (count.toFloat() / goal).coerceIn(0f, 1f)
            drawRoundRect(
                if (count == 0) empty else color.copy(alpha = 0.25f + 0.75f * fraction),
                topLeft = Offset((i / 7) * (cell + gap), (i % 7) * (cell + gap)),
                size = Size(cell, cell),
                cornerRadius = CornerRadius(cell / 4),
            )
        }
    }
}

@Composable
private fun TopicStatsCard(t: TopicStatsUi, intensity: MotionIntensity) {
    val colors = MaterialTheme.colorScheme
    val pop = remember(t.id) { Animatable(1f) }
    LaunchedEffect(t.id, t.leveledUp) {
        if (t.leveledUp && intensity != MotionIntensity.OFF) {
            pop.snapTo(0.6f)
            pop.animateTo(1f, MindMotion.pop)
        }
    }
    Box {
        Surface(color = colors.surface.copy(alpha = 0.88f), shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${t.emoji}  ${t.title}", style = MaterialTheme.typography.titleMedium, color = colors.onSurface, modifier = Modifier.weight(1f))
                    Text(
                        t.level.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.primary,
                        modifier = Modifier.graphicsLayer {
                            scaleX = pop.value
                            scaleY = pop.value
                        },
                    )
                }
                if (t.leveledUp) Text(stringResource(R.string.level_up), style = MaterialTheme.typography.labelMedium, color = colors.primary)
                LinearProgressIndicator(progress = { t.mastery.toFloat() }, modifier = Modifier.fillMaxWidth())
                val small = MaterialTheme.typography.bodySmall
                val dim = colors.onSurface.copy(alpha = 0.75f)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        t.accuracy?.let { stringResource(R.string.accuracy, (it * 100).roundToInt()) } ?: stringResource(R.string.accuracy_none),
                        style = small, color = dim,
                    )
                    Text(stringResource(R.string.seen, t.seen, t.total), style = small, color = dim)
                }
                t.lastSession?.let {
                    Text(stringResource(R.string.last_session, DateUtils.getRelativeTimeSpanString(it.toEpochMilli()).toString()), style = small, color = dim)
                }
            }
        }
        if (t.leveledUp) ParticleBurst(1, "sparks", colors.primary, Modifier.matchParentSize(), intensity)
    }
}
