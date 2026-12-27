package ro.tudoras11.mindscroll.feature.settings

import android.Manifest
import android.app.NotificationManager
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS
import android.provider.Settings.EXTRA_APP_PACKAGE
import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ro.tudoras11.mindscroll.data.Settings
import ro.tudoras11.mindscroll.designsystem.AnimatedTopicTheme
import ro.tudoras11.mindscroll.designsystem.DefaultTopicTheme
import ro.tudoras11.mindscroll.designsystem.MotionIntensity
import ro.tudoras11.mindscroll.designsystem.rememberMotionIntensity
import java.time.Instant

private val GOALS = listOf(10, 20, 30, 50)

@Composable
fun SettingsScreen(onOpenFlags: () -> Unit, onOpenAbout: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { it?.let(viewModel::export) }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(viewModel::import) }
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(true) }
    var refused by rememberSaveable { mutableStateOf(false) }
    // La revenire: permisiunea se poate schimba din setările telefonului.
    LifecycleResumeEffect(Unit) {
        allowed = context.notificationsAllowed()
        onPauseOrDispose { }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        allowed = context.notificationsAllowed()
        refused = !granted
        if (granted) viewModel.updateReminder { it.copy(reminder = true) }
    }
    state?.let {
        SettingsContent(
            state = it,
            message = message,
            onChange = viewModel::update,
            onSyncNow = viewModel::syncNow,
            onExport = { exporter.launch("mind-scroll-progres.json") },
            onImport = { importer.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) },
            onOpenFlags = onOpenFlags,
            onOpenAbout = onOpenAbout,
            intensity = rememberMotionIntensity(),
            onReminder = { on ->
                when {
                    !on || context.notificationsAllowed() -> viewModel.updateReminder { it.copy(reminder = on) }
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    else -> refused = true
                }
            },
            onPickReminderTime = {
                val minute = it.settings.reminderMinute
                TimePickerDialog(context, { _, h, m -> viewModel.updateReminder { s -> s.copy(reminderMinute = h * 60 + m) } }, minute / 60, minute % 60, true).show()
            },
            notificationsBlocked = !allowed && (refused || it.settings.reminder),
            onOpenNotificationSettings = {
                context.startActivity(Intent(ACTION_APP_NOTIFICATION_SETTINGS).putExtra(EXTRA_APP_PACKAGE, context.packageName))
            },
        )
    }
}

private fun Context.notificationsAllowed() = getSystemService(NotificationManager::class.java).areNotificationsEnabled()

@Composable
fun SettingsContent(
    state: SettingsUiState,
    message: String?,
    onChange: ((Settings) -> Settings) -> Unit,
    onSyncNow: () -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onOpenFlags: () -> Unit,
    onOpenAbout: () -> Unit,
    intensity: MotionIntensity,
    onReminder: (Boolean) -> Unit = {},
    onPickReminderTime: () -> Unit = {},
    notificationsBlocked: Boolean = false,
    onOpenNotificationSettings: () -> Unit = {},
) {
    AnimatedTopicTheme(DefaultTopicTheme, intensity) {
        val colors = MaterialTheme.colorScheme
        val s = state.settings
        var confirmImport by rememberSaveable { mutableStateOf(false) }
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineMedium, color = colors.onBackground)

            Label(stringResource(R.string.goal_setting))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GOALS.forEach { g -> FilterChip(s.dailyGoal == g, { onChange { it.copy(dailyGoal = g) } }, { Text("$g") }) }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    Modifier.fillMaxWidth().toggleable(s.reminder, role = Role.Switch, onValueChange = onReminder),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Label(stringResource(R.string.reminder), Modifier.weight(1f))
                    Switch(s.reminder, onCheckedChange = null)
                }
                Text(stringResource(R.string.reminder_about), style = MaterialTheme.typography.bodyMedium, color = colors.onBackground.copy(alpha = 0.7f))
                if (s.reminder) OutlinedButton(onPickReminderTime) { Text("%02d:%02d".format(s.reminderMinute / 60, s.reminderMinute % 60)) }
                if (notificationsBlocked) {
                    Text(stringResource(R.string.reminder_blocked), style = MaterialTheme.typography.bodyMedium, color = colors.error)
                    TextButton(onOpenNotificationSettings) { Text(stringResource(R.string.reminder_open_settings)) }
                }
            }

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Label(stringResource(R.string.haptics), Modifier.weight(1f))
                Switch(s.haptics, { on -> onChange { it.copy(haptics = on) } })
            }

            Label(stringResource(R.string.motion))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(MotionIntensity.FULL to R.string.motion_full, MotionIntensity.REDUCED to R.string.motion_reduced, MotionIntensity.OFF to R.string.motion_off)
                    .forEach { (m, label) -> FilterChip(s.motion == m, { onChange { it.copy(motion = m) } }, { Text(stringResource(label)) }) }
            }

            Button(onSyncNow) { Text(stringResource(R.string.sync_now)) }
            Text(
                stringResource(R.string.last_sync, state.lastSyncAt?.let { formatTime(it) } ?: stringResource(R.string.never)),
                style = MaterialTheme.typography.bodyMedium, color = colors.onBackground.copy(alpha = 0.7f),
            )

            Label(stringResource(R.string.progress))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onExport) { Text(stringResource(R.string.export)) }
                OutlinedButton({ confirmImport = true }) { Text(stringResource(R.string.import_)) }
            }
            message?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.onBackground) }

            TextButton(onOpenFlags) { Text(stringResource(R.string.flags_title)) }
            TextButton(onOpenAbout) { Text(stringResource(R.string.about_title)) }
        }
        if (confirmImport) {
            AlertDialog(
                onDismissRequest = { confirmImport = false },
                title = { Text(stringResource(R.string.import_title)) },
                text = { Text(stringResource(R.string.import_warning)) },
                confirmButton = { TextButton({ confirmImport = false; onImport() }) { Text(stringResource(R.string.import_pick)) } },
                dismissButton = { TextButton({ confirmImport = false }) { Text(stringResource(R.string.import_cancel)) } },
            )
        }
    }
}

@Composable
private fun Label(text: String, modifier: Modifier = Modifier) =
    Text(text, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground, modifier = modifier)

@Composable
private fun formatTime(at: Instant): String =
    DateUtils.formatDateTime(LocalContext.current, at.toEpochMilli(), DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME)
