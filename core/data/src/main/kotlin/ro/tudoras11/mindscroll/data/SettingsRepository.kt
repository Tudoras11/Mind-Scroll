package ro.tudoras11.mindscroll.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import ro.tudoras11.mindscroll.model.MotionIntensity
import javax.inject.Inject

@Serializable
data class Settings(
    val dailyGoal: Int = StatsPrefs.DEFAULT_GOAL,
    val haptics: Boolean = true,
    val motion: MotionIntensity = MotionIntensity.FULL,
    /** Mementoul zilnic local, oprit implicit. */
    val reminder: Boolean = false,
    /** Ora mementoului, în minute de la miezul nopții. */
    val reminderMinute: Int = 19 * 60,
)

class SettingsRepository @Inject constructor(private val store: DataStore<Preferences>) {
    val settings: Flow<Settings> = store.data.map(::read)

    suspend fun update(f: (Settings) -> Settings) {
        store.edit { p ->
            val s = f(read(p))
            p[StatsPrefs.GOAL] = s.dailyGoal.coerceAtLeast(1)
            p[HAPTICS] = s.haptics
            p[MOTION] = s.motion.name
            p[REMINDER] = s.reminder
            p[REMINDER_MINUTE] = s.reminderMinute
        }
    }

    private fun read(p: Preferences) = Settings(
        dailyGoal = p[StatsPrefs.GOAL] ?: StatsPrefs.DEFAULT_GOAL,
        haptics = p[HAPTICS] ?: true,
        motion = p[MOTION]?.let { runCatching { MotionIntensity.valueOf(it) }.getOrNull() } ?: MotionIntensity.FULL,
        reminder = p[REMINDER] ?: Settings().reminder,
        reminderMinute = p[REMINDER_MINUTE] ?: Settings().reminderMinute,
    )

    private companion object {
        val HAPTICS = booleanPreferencesKey("haptics")
        val MOTION = stringPreferencesKey("motion")
        val REMINDER = booleanPreferencesKey("reminder")
        val REMINDER_MINUTE = intPreferencesKey("reminder_minute")
    }
}
