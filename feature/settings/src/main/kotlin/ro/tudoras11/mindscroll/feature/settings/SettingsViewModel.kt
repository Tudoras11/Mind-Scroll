package ro.tudoras11.mindscroll.feature.settings

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import ro.tudoras11.mindscroll.data.FlaggedCard
import ro.tudoras11.mindscroll.data.ImportResult
import ro.tudoras11.mindscroll.data.ProgressBackup
import ro.tudoras11.mindscroll.data.Settings
import ro.tudoras11.mindscroll.data.SettingsRepository
import ro.tudoras11.mindscroll.data.StudyRepository
import ro.tudoras11.mindscroll.sync.ReminderScheduler
import ro.tudoras11.mindscroll.sync.SyncPrefs
import ro.tudoras11.mindscroll.sync.SyncScheduler
import java.io.OutputStream
import java.time.Instant
import javax.inject.Inject

data class SettingsUiState(val settings: Settings, val lastSyncAt: Instant?)

/** `wt`: modul implicit nu golește un fișier existent, iar coada lui ar strica backup-ul. */
internal fun ContentResolver.openForExport(uri: Uri): OutputStream = openOutputStream(uri, "wt")!!

/** Topicul și sursele lui, pentru „Despre”. */
data class Attribution(val topic: String, val sources: List<String>)

/** `FlagsScreen` și `AboutScreen` folosesc același ViewModel ca `SettingsScreen`. */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repo: SettingsRepository,
    private val backup: ProgressBackup,
    syncPrefs: SyncPrefs,
    study: StudyRepository,
) : ViewModel() {
    val state: StateFlow<SettingsUiState?> = combine(repo.settings, syncPrefs.lastSyncAt, ::SettingsUiState)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val flagged: StateFlow<List<FlaggedCard>> = study.flagged.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val attributions: StateFlow<List<Attribution>> = study.topics.map { topics ->
        topics.mapNotNull { t ->
            val sources = runCatching { Json.decodeFromString<List<String>>(t.attributionJson) }.getOrDefault(emptyList())
            if (sources.isEmpty()) null else Attribution("${t.emoji} ${t.title}", sources)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Rezultatul ultimului export/import, arătat sub butoane. */
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun update(f: (Settings) -> Settings) { viewModelScope.launch { repo.update(f) } }

    /** Mementoul se programează din nou la fiecare schimbare. */
    fun updateReminder(f: (Settings) -> Settings) {
        viewModelScope.launch {
            repo.update(f)
            ReminderScheduler.apply(context, repo.settings.first())
        }
    }

    fun syncNow() = SyncScheduler.syncNow(context)

    fun export(uri: Uri) {
        viewModelScope.launch {
            _message.value = runCatching { context.contentResolver.openForExport(uri).use { backup.export(it) } }
                .fold({ "Progresul a fost exportat." }, { "Exportul nu a reușit." })
        }
    }

    fun import(uri: Uri) {
        viewModelScope.launch {
            val result = runCatching { context.contentResolver.openInputStream(uri)!!.use { backup.import(it) } }
                .getOrElse { ImportResult.Error("Fișierul nu a putut fi citit.") }
            _message.value = when (result) {
                is ImportResult.Ok -> "Progres importat: ${result.srs} carduri, ${result.reviews} recapitulări, ${result.flags} semnalări."
                is ImportResult.Error -> result.message
            }
        }
    }
}
