package ro.tudoras11.mindscroll.sync

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import ro.tudoras11.mindscroll.data.TopicImporter
import ro.tudoras11.mindscroll.data.db.ContentDao
import ro.tudoras11.mindscroll.model.ContentParser
import ro.tudoras11.mindscroll.model.IndexEntry
import ro.tudoras11.mindscroll.model.ParseResult
import ro.tudoras11.mindscroll.model.SUPPORTED_SCHEMA_VERSION
import java.security.MessageDigest
import java.time.Clock
import javax.inject.Inject

data class SyncResult(
    val updated: List<String> = emptyList(),
    val skippedUnsupported: List<String> = emptyList(),
    val failed: List<String> = emptyList(),
    val newTopics: List<String> = emptyList(),
)

class ContentSyncer @Inject constructor(
    private val api: ContentApi,
    private val importer: TopicImporter,
    private val contentDao: ContentDao,
    private val prefs: SyncPrefs,
    private val clock: Clock,
) {
    /** Nu aruncă niciodată spre UI: offline sau eroare → rezultat gol sau parțial. */
    suspend fun sync(): SyncResult {
        val base = prefs.baseUrl.first().trimEnd('/') + "/"
        val index = try {
            (ContentParser.parseIndex(api.get(base + "index.json")) as? ParseResult.Ok)?.value
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        } ?: return SyncResult()

        index.movedTo?.let { prefs.setBaseUrl(it) }
        importer.importDomains(index.domains)
        val stored = contentDao.topics().first().associate { it.id to it.hash }
        val updated = mutableListOf<String>()
        val skipped = mutableListOf<String>()
        val failed = mutableListOf<String>()

        for (entry in index.topics.filter { it.hash != stored[it.id] }) {
            if (entry.schemaVersion > SUPPORTED_SCHEMA_VERSION) {
                skipped += entry.id
                continue
            }
            when (fetch(base, entry)) {
                Outcome.UPDATED -> updated += entry.id
                Outcome.UNSUPPORTED -> skipped += entry.id
                Outcome.FAILED -> failed += entry.id
            }
        }

        val newTopics = updated.filter { it !in stored }
        prefs.setUnsupported(skipped)
        prefs.setNew(newTopics)
        prefs.markSynced(clock.instant())
        return SyncResult(updated, skipped, failed, newTopics)
    }

    private enum class Outcome { UPDATED, UNSUPPORTED, FAILED }

    /** Fiecare topic e importat în tranzacția lui; un eșec nu le atinge pe celelalte. */
    private suspend fun fetch(base: String, entry: IndexEntry): Outcome = try {
        val text = api.get(base + entry.path)
        if (sha256(text.toByteArray()) != entry.hash) {
            Outcome.FAILED
        } else when (val parsed = ContentParser.parseBundle(text)) {
            is ParseResult.Ok -> { importer.import(parsed.value, entry.hash); Outcome.UPDATED }
            is ParseResult.Unsupported -> Outcome.UNSUPPORTED
            is ParseResult.Invalid -> Outcome.FAILED
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Outcome.FAILED
    }
}

internal fun sha256(bytes: ByteArray) =
    MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
