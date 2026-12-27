package ro.tudoras11.mindscroll.feature.topics

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ro.tudoras11.mindscroll.designsystem.AnimatedTopicTheme
import ro.tudoras11.mindscroll.designsystem.DefaultTopicTheme
import ro.tudoras11.mindscroll.designsystem.MotionIntensity
import ro.tudoras11.mindscroll.designsystem.rememberMotionIntensity
import ro.tudoras11.mindscroll.model.EXAM_DOMAIN
import ro.tudoras11.mindscroll.model.Selection
import ro.tudoras11.mindscroll.model.TriState
import ro.tudoras11.mindscroll.model.toggleAll
import ro.tudoras11.mindscroll.model.toggleDomain
import ro.tudoras11.mindscroll.model.toggleTopic

@Composable
fun TopicsScreen(onOpenCourse: (String) -> Unit, onOpenExam: () -> Unit, viewModel: TopicsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // La plecare, nu la deschidere: altfel insigna ar dispărea sub ochi.
    LifecycleResumeEffect(viewModel) {
        onPauseOrDispose { viewModel.markNewSeen() }
    }
    state?.let { TopicsContent(it, viewModel::update, rememberMotionIntensity(), onOpenCourse, onOpenExam) }
}

/** [onChange] primește transformarea selecției; ecranul nu ține stare proprie. */
@Composable
fun TopicsContent(
    state: TopicsUiState,
    onChange: ((Selection) -> Selection) -> Unit,
    intensity: MotionIntensity,
    onOpenCourse: (String) -> Unit = {},
    onOpenExam: () -> Unit = {},
) {
    AnimatedTopicTheme(DefaultTopicTheme, intensity) {
        val colors = MaterialTheme.colorScheme
        // shortcut: Column, nu LazyColumn — câteva zeci de topicuri; de trecut pe lazy dacă devin sute.
        Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
            Text(
                stringResource(R.string.topics_title),
                style = MaterialTheme.typography.headlineMedium,
                color = colors.onBackground,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            )
            CheckRow(if (state.all) ToggleableState.On else ToggleableState.Off, onClick = { onChange { it.toggleAll() } }) {
                Text(stringResource(R.string.all), style = MaterialTheme.typography.titleLarge, color = colors.onBackground)
            }
            state.domains.forEach { d ->
                val ids = d.topics.map { it.id }
                CheckRow(d.state.toToggleable(), onClick = { onChange { it.toggleDomain(d.id, ids, state.allDomains) } }) {
                    Text(d.emoji, style = MaterialTheme.typography.titleMedium)
                    Text(d.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = colors.onBackground)
                    if (d.id == EXAM_DOMAIN) OutlinedButton(onOpenExam) { Text(stringResource(R.string.exam)) }
                }
                d.topics.forEach { t ->
                    CheckRow(
                        if (t.selected) ToggleableState.On else ToggleableState.Off,
                        onClick = { onChange { it.toggleTopic(t.id, d.id, ids, state.allDomains) } },
                        indent = true,
                    ) {
                        Text(t.emoji, style = MaterialTheme.typography.titleMedium)
                        Column(Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(t.title, style = MaterialTheme.typography.bodyLarge, color = colors.onBackground)
                                if (t.isNew) NewBadge(intensity)
                            }
                            t.subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.onBackground.copy(alpha = 0.7f)) }
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                val small = MaterialTheme.typography.labelSmall
                                Text(stringResource(R.string.mastery, t.mastery), style = small, color = colors.onBackground.copy(alpha = 0.6f))
                                if (t.due > 0) Text(stringResource(R.string.due, t.due), style = small, color = colors.primary)
                            }
                        }
                        if (t.hasCourse) OutlinedButton(onClick = { onOpenCourse(t.id) }) { Text(stringResource(R.string.course)) }
                    }
                }
            }
            state.unsupported.forEach {
                Text(
                    stringResource(R.string.update_app_for, it),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.error,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
            }
        }
    }
}

private fun TriState.toToggleable() = when (this) {
    TriState.ON -> ToggleableState.On
    TriState.OFF -> ToggleableState.Off
    TriState.PARTIAL -> ToggleableState.Indeterminate
}

/** Tot rândul e ținta de atingere; bifa e doar vizuală. Topicurile folosesc `toggleable`, ca să fie citite On/Off. */
@Composable
private fun CheckRow(state: ToggleableState, onClick: () -> Unit, indent: Boolean = false, content: @Composable RowScope.() -> Unit) {
    val toggle = if (indent) {
        Modifier.toggleable(state == ToggleableState.On, role = Role.Checkbox) { onClick() }
    } else {
        Modifier.triStateToggleable(state, role = Role.Checkbox, onClick = onClick)
    }
    Row(
        Modifier.fillMaxWidth().then(toggle).padding(start = if (indent) 44.dp else 12.dp, end = 20.dp, top = 6.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (indent) Checkbox(state == ToggleableState.On, onCheckedChange = null) else TriStateCheckbox(state, onClick = null)
        content()
    }
}

/** Insignă „nou” cu un puls scurt la apariție. */
@Composable
private fun NewBadge(intensity: MotionIntensity) {
    val scale = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        if (intensity != MotionIntensity.OFF) {
            repeat(2) {
                scale.animateTo(1.2f, tween(180))
                scale.animateTo(1f, tween(220))
            }
        }
    }
    Text(
        stringResource(R.string.new_badge),
        Modifier
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            }
            .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 2.dp),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onPrimary,
    )
}
