package ro.tudoras11.mindscroll.sync

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import javax.inject.Inject

class SyncPrefs @Inject constructor(private val store: DataStore<Preferences>) {
    val baseUrl: Flow<String> = store.data.map { it[BASE_URL] ?: BuildConfig.CONTENT_BASE_URL }
    suspend fun setBaseUrl(url: String) { store.edit { it[BASE_URL] = url } }

    val lastSyncAt: Flow<Instant?> = store.data.map { p -> p[LAST_SYNC]?.let(Instant::ofEpochMilli) }
    suspend fun markSynced(now: Instant) { store.edit { it[LAST_SYNC] = now.toEpochMilli() } }

    val unsupportedTopics: Flow<List<String>> = store.data.map { it[UNSUPPORTED].orEmpty().sorted() }
    suspend fun setUnsupported(ids: List<String>) { store.edit { it[UNSUPPORTED] = ids.toSet() } }

    /** Topicurile venite prin sync și încă nevăzute în Topicuri. */
    val newTopics: Flow<List<String>> = store.data.map { it[NEW].orEmpty().sorted() }
    suspend fun addNew(ids: List<String>) { store.edit { it[NEW] = it[NEW].orEmpty() + ids } }
    suspend fun markSeen(ids: Collection<String>) { store.edit { it[NEW] = it[NEW].orEmpty() - ids.toSet() } }

    private companion object {
        val BASE_URL = stringPreferencesKey("base_url")
        val LAST_SYNC = longPreferencesKey("last_sync_at")
        val UNSUPPORTED = stringSetPreferencesKey("unsupported_topics")
        val NEW = stringSetPreferencesKey("new_topics")
    }
}
