package ro.tudoras11.mindscroll.feature.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ro.tudoras11.mindscroll.designsystem.AnimatedTopicTheme
import ro.tudoras11.mindscroll.designsystem.DefaultTopicTheme
import ro.tudoras11.mindscroll.designsystem.MotionIntensity
import ro.tudoras11.mindscroll.designsystem.rememberMotionIntensity

/** [onRetry] primește id-urile pentru `QuizSource.Mistakes`. */
@Composable
fun MistakesScreen(viewModel: StatsViewModel, onRetry: (List<String>) -> Unit, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    MistakesContent(state?.mistakes.orEmpty(), onRetry, onBack, rememberMotionIntensity(MotionIntensity.FULL))
}

@Composable
fun MistakesContent(mistakes: List<MistakeUi>, onRetry: (List<String>) -> Unit, onBack: () -> Unit, intensity: MotionIntensity) {
    AnimatedTopicTheme(DefaultTopicTheme, intensity) {
        val colors = MaterialTheme.colorScheme
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onBack) { Text(stringResource(R.string.back)) }
                Text(stringResource(R.string.mistakes_title), style = MaterialTheme.typography.titleLarge, color = colors.onBackground, modifier = Modifier.weight(1f))
                if (mistakes.isNotEmpty()) Button({ onRetry(mistakes.map { it.id }) }) { Text(stringResource(R.string.retry)) }
            }
            if (mistakes.isEmpty()) {
                Text(stringResource(R.string.no_mistakes), style = MaterialTheme.typography.titleMedium, color = colors.onBackground, modifier = Modifier.padding(24.dp))
            }
            LazyColumn(contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(mistakes, key = { it.id }) {
                    Column {
                        Text(it.topicLabel, style = MaterialTheme.typography.labelMedium, color = colors.primary)
                        Text(it.prompt, style = MaterialTheme.typography.bodyLarge, color = colors.onBackground)
                    }
                }
            }
        }
    }
}
