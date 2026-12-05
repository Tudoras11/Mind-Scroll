package ro.tudoras11.mindscroll.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import ro.tudoras11.mindscroll.srs.MasteryLevel
import java.time.LocalDate
import javax.inject.Inject

class StatsPrefs @Inject constructor(private val store: DataStore<Preferences>) {
    val dailyGoal: Flow<Int> = store.data.map { it[GOAL] ?: DEFAULT_GOAL }
    suspend fun setDailyGoal(goal: Int) { store.edit { it[GOAL] = goal.coerceAtLeast(1) } }

    /** Ziua ultimei celebrări a obiectivului: una pe zi. */
    val goalCelebratedOn: Flow<LocalDate?> = store.data.map { p -> p[CELEBRATED]?.let { runCatching { LocalDate.parse(it) }.getOrNull() } }
    suspend fun markGoalCelebrated(day: LocalDate) { store.edit { it[CELEBRATED] = day.toString() } }

    /** Ultimul nivel văzut pe topic, pentru animația de level-up. */
    val seenLevels: Flow<Map<String, MasteryLevel>> = store.data.map { p ->
        p[LEVELS].orEmpty().mapNotNull { e ->
            val (topic, level) = e.split('=', limit = 2).takeIf { it.size == 2 } ?: return@mapNotNull null
            runCatching { topic to MasteryLevel.valueOf(level) }.getOrNull()
        }.toMap()
    }
    suspend fun setSeenLevels(levels: Map<String, MasteryLevel>) { store.edit { p -> p[LEVELS] = levels.map { "${it.key}=${it.value.name}" }.toSet() } }

    companion object {
        const val DEFAULT_GOAL = 20
        /** Același key îl scrie și [SettingsRepository]. */
        internal val GOAL = intPreferencesKey("daily_goal")
        private val CELEBRATED = stringPreferencesKey("goal_celebrated_on")
        private val LEVELS = stringSetPreferencesKey("seen_levels")
    }
}
