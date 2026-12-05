package ro.tudoras11.mindscroll.feature.quiz

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ro.tudoras11.mindscroll.designsystem.Haptics
import ro.tudoras11.mindscroll.designsystem.MotionIntensity
import ro.tudoras11.mindscroll.designsystem.ParticleBurst

/** Scor, rezultat pe topic, „Reia greșelile”; sărbătoare de la 80%. */
@Composable
fun QuizResultScreen(state: QuizSessionState, onRetry: () -> Unit, onClose: () -> Unit, intensity: MotionIntensity) {
    val colors = MaterialTheme.colorScheme
    val view = LocalView.current
    val haptics = remember(view) { Haptics(view) }
    LaunchedEffect(state.celebrate) { if (state.celebrate) haptics.celebrate() }
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (state.celebrate) Text(stringResource(R.string.excellent), style = MaterialTheme.typography.headlineMedium, color = colors.primary)
            Text(
                stringResource(R.string.score, state.correct, state.questions.size),
                style = MaterialTheme.typography.displaySmall,
                color = colors.onBackground,
            )
            state.byTopic.forEach {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(it.label, style = MaterialTheme.typography.bodyLarge, color = colors.onBackground)
                    Text("${it.correct} / ${it.total}", style = MaterialTheme.typography.bodyLarge, color = colors.onBackground)
                }
            }
            if (state.mistakes.isNotEmpty()) Button(onRetry) { Text(stringResource(R.string.retry_mistakes)) }
            OutlinedButton(onClose) { Text(stringResource(R.string.close)) }
        }
        if (state.celebrate) ParticleBurst(1, "sparks", colors.primary, Modifier.matchParentSize(), intensity)
    }
}
