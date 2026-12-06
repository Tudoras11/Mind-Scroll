package ro.tudoras11.mindscroll.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ro.tudoras11.mindscroll.designsystem.AnimatedTopicTheme
import ro.tudoras11.mindscroll.designsystem.DefaultTopicTheme
import ro.tudoras11.mindscroll.designsystem.FontCatalog
import ro.tudoras11.mindscroll.designsystem.rememberMotionIntensity

/** Sursele din topicuri și licențele fonturilor. */
@Composable
fun AboutScreen(viewModel: SettingsViewModel, onBack: () -> Unit) {
    val attributions by viewModel.attributions.collectAsStateWithLifecycle()
    AnimatedTopicTheme(DefaultTopicTheme, rememberMotionIntensity()) {
        val colors = MaterialTheme.colorScheme
        Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onBack) { Text(stringResource(R.string.back)) }
                Text(stringResource(R.string.about_title), style = MaterialTheme.typography.titleLarge, color = colors.onBackground)
            }
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.about_text), style = MaterialTheme.typography.bodyLarge, color = colors.onBackground)
                val context = LocalContext.current
                val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }
                Text(stringResource(R.string.version, version), style = MaterialTheme.typography.bodyMedium, color = colors.onBackground)
                if (attributions.isNotEmpty()) {
                    Text(stringResource(R.string.sources), style = MaterialTheme.typography.titleMedium, color = colors.onBackground)
                    attributions.forEach { a ->
                        Column {
                            Text(a.topic, style = MaterialTheme.typography.labelLarge, color = colors.primary)
                            a.sources.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium, color = colors.onBackground) }
                        }
                    }
                }
                Text(stringResource(R.string.fonts), style = MaterialTheme.typography.titleMedium, color = colors.onBackground)
                FontCatalog.licenses.forEach { (name, res) -> FontLicense(name, res) }
            }
        }
    }
}

@Composable
private fun FontLicense(name: String, res: Int) {
    var open by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val text = remember(open) { if (open) context.resources.openRawResource(res).bufferedReader().use { it.readText() } else "" }
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(name, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
            TextButton({ open = !open }) { Text(stringResource(R.string.license)) }
        }
        if (open) Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onBackground)
    }
}
