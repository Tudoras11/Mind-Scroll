package ro.tudoras11.mindscroll.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.test.assertEquals

class SettingsRepositoryTest {
    @get:Rule val tmp = TemporaryFolder()
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val settings by lazy { SettingsRepository(PreferenceDataStoreFactory.create(scope = scope) { File(tmp.root, "settings.preferences_pb") }) }

    @After fun close() = scope.cancel()

    @Test fun the_reminder_is_off_until_asked_for() = runTest {
        assertEquals(false to 19 * 60, settings.settings.first().let { it.reminder to it.reminderMinute })
    }

    @Test fun the_reminder_is_remembered() = runTest {
        settings.update { it.copy(reminder = true, reminderMinute = 7 * 60 + 30) }
        assertEquals(true to 450, settings.settings.first().let { it.reminder to it.reminderMinute })
    }
}
