package ro.tudoras11.mindscroll.feature.quiz

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

/** Verdictul și explicația; apare doar după răspuns ([verdict] != null). */
@Composable
internal fun AnswerFeedback(verdict: String?, correct: Boolean, explanation: String) {
    val colors = MaterialTheme.colorScheme
    AnimatedVisibility(verdict != null, enter = fadeIn() + expandVertically()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(verdict.orEmpty(), style = MaterialTheme.typography.titleMedium, color = if (correct) colors.primary else colors.error)
            Text(explanation, style = MaterialTheme.typography.bodyLarge, color = colors.onSurface.copy(alpha = 0.85f))
            Text(stringResource(R.string.scroll_on), style = MaterialTheme.typography.labelMedium, color = colors.onSurface.copy(alpha = 0.6f))
        }
    }
}
