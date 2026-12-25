package ro.tudoras11.mindscroll.data

import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import ro.tudoras11.mindscroll.data.db.FlagEntity
import ro.tudoras11.mindscroll.data.db.MindScrollDatabase
import ro.tudoras11.mindscroll.data.db.ReviewLogEntity
import ro.tudoras11.mindscroll.data.db.SrsStateEntity
import ro.tudoras11.mindscroll.model.Selection
import java.io.InputStream
import java.io.OutputStream
import java.time.Clock
import javax.inject.Inject

@Serializable
data class BackupFile(
    val version: Int = ProgressBackup.VERSION,
    val exportedAt: String,
    val srs: List<SrsStateEntity>,
    val reviewLog: List<ReviewLogEntity>,
    val flags: List<FlagEntity>,
    val selection: Selection,
    val settings: Settings,
)

sealed interface ImportResult {
    data class Ok(val srs: Int, val reviews: Int, val flags: Int) : ImportResult
    data class Error(val message: String) : ImportResult
}

/** Exportă și importă progresul (SRS, istoric, semnalări, selecție, setări). Conținutul nu intră în backup. */
class ProgressBackup @Inject constructor(
    private val db: MindScrollDatabase,
    private val selection: SelectionRepository,
    private val settings: SettingsRepository,
    private val clock: Clock,
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    suspend fun export(out: OutputStream) {
        val file = BackupFile(
            exportedAt = clock.instant().toString(),
            srs = db.srsDao().observeAll().first(),
            reviewLog = db.reviewLogDao().all().first(),
            flags = db.flagDao().all().first(),
            selection = selection.selection.first(),
            settings = settings.settings.first(),
        )
        withContext(Dispatchers.IO) { out.write(json.encodeToString(BackupFile.serializer(), file).toByteArray()) }
    }

    /** Înlocuiește tabelele de progres într-o singură tranzacție; la eroare nu schimbă nimic. */
    suspend fun import(input: InputStream): ImportResult {
        val text = withContext(Dispatchers.IO) { input.readBytes().decodeToString() }
        val file = try {
            val obj = json.parseToJsonElement(text).jsonObject
            val version = obj["version"]?.jsonPrimitive?.intOrNull ?: VERSION
            if (version > VERSION) return ImportResult.Error("Backup-ul vine dintr-o versiune mai nouă a aplicației. Actualizează aplicația și încearcă din nou.")
            json.decodeFromJsonElement(BackupFile.serializer(), obj)
        } catch (e: IllegalArgumentException) { // include SerializationException
            return ImportResult.Error("Fișierul nu e un backup Mind-Scroll valid.")
        }
        db.withTransaction {
            db.srsDao().clear()
            db.reviewLogDao().clear()
            db.flagDao().clear()
            db.srsDao().insertAll(file.srs)
            db.reviewLogDao().insertAll(file.reviewLog)
            db.flagDao().insertAll(file.flags)
        }
        selection.update { file.selection }
        // Mementoul ține de telefon: permisiunea și programarea lui nu vin cu backup-ul.
        settings.update { phone -> file.settings.copy(reminder = phone.reminder, reminderMinute = phone.reminderMinute) }
        return ImportResult.Ok(file.srs.size, file.reviewLog.size, file.flags.size)
    }

    companion object {
        /** 2: istoricul poate conține `FORGOT_FACT`, necunoscut aplicațiilor cu versiunea 1. */
        const val VERSION = 2
    }
}
