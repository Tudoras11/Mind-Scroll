package ro.tudoras11.mindscroll.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import ro.tudoras11.mindscroll.model.Selection
import javax.inject.Inject

class SelectionRepository @Inject constructor(private val store: DataStore<Preferences>) {
    private val json = Json { ignoreUnknownKeys = true }

    val selection: Flow<Selection> = store.data.map { p ->
        p[KEY]?.let { runCatching { json.decodeFromString(Selection.serializer(), it) }.getOrNull() } ?: Selection()
    }

    suspend fun update(f: (Selection) -> Selection) {
        store.edit { p ->
            val current = p[KEY]?.let { runCatching { json.decodeFromString(Selection.serializer(), it) }.getOrNull() } ?: Selection()
            p[KEY] = json.encodeToString(Selection.serializer(), f(current))
        }
    }

    private companion object { val KEY = stringPreferencesKey("selection") }
}
