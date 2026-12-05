package ro.tudoras11.mindscroll.feature.settings

import android.content.ClipData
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import ro.tudoras11.mindscroll.data.FlaggedCard
import ro.tudoras11.mindscroll.designsystem.AnimatedTopicTheme
import ro.tudoras11.mindscroll.designsystem.DefaultTopicTheme
import ro.tudoras11.mindscroll.designsystem.MotionIntensity
import ro.tudoras11.mindscroll.designsystem.rememberMotionIntensity

/** O linie pe card, `id — topic — text`, cu nota la final când există; o lipești în Claude Code. */
fun flagsCopyText(cards: List<FlaggedCard>): String =
    cards.joinToString("\n") { c -> listOfNotNull(c.id, c.topic, c.text, c.note?.takeIf { it.isNotBlank() }).joinToString(" — ") }

@Composable
fun FlagsScreen(viewModel: SettingsViewModel, onBack: () -> Unit) {
    val cards by viewModel.flagged.collectAsStateWithLifecycle()
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    FlagsContent(
        cards = cards,
        onCopy = { text -> scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Carduri semnalate", text))) } },
        onBack = onBack,
        intensity = rememberMotionIntensity(),
    )
}

@Composable
fun FlagsContent(cards: List<FlaggedCard>, onCopy: (String) -> Unit, onBack: () -> Unit, intensity: MotionIntensity) {
    AnimatedTopicTheme(DefaultTopicTheme, intensity) {
        val colors = MaterialTheme.colorScheme
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onBack) { Text(stringResource(R.string.back)) }
                Text(stringResource(R.string.flags_title), style = MaterialTheme.typography.titleLarge, color = colors.onBackground, modifier = Modifier.weight(1f))
                if (cards.isNotEmpty()) Button({ onCopy(flagsCopyText(cards)) }) { Text(stringResource(R.string.copy_list)) }
            }
            if (cards.isEmpty()) {
                Text(stringResource(R.string.no_flags), style = MaterialTheme.typography.titleMedium, color = colors.onBackground, modifier = Modifier.padding(24.dp))
            }
            LazyColumn(contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(cards, key = { it.id }) {
                    Column {
                        Text("${it.topic} · ${it.id}", style = MaterialTheme.typography.labelMedium, color = colors.primary)
                        Text(it.text, style = MaterialTheme.typography.bodyLarge, color = colors.onBackground)
                        it.note?.let { note -> Text(note, style = MaterialTheme.typography.bodyMedium, color = colors.onBackground.copy(alpha = 0.7f)) }
                    }
                }
            }
        }
    }
}
