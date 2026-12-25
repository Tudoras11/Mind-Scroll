package ro.tudoras11.mindscroll.feature.settings

import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import ro.tudoras11.mindscroll.data.Settings
import ro.tudoras11.mindscroll.designsystem.MotionIntensity
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class ReminderSettingsTest {
    @get:Rule val rule = createComposeRule()
    private val calls = mutableListOf<String>()

    private fun show(settings: Settings, blocked: Boolean = false) = rule.setContent {
        SettingsContent(
            SettingsUiState(settings, null), null, {}, {}, {}, {}, {}, {}, MotionIntensity.OFF,
            onReminder = { calls += "memento $it" }, onPickReminderTime = { calls += "ora" },
            notificationsBlocked = blocked, onOpenNotificationSettings = { calls += "setările telefonului" },
        )
    }

    @Test fun off_by_default_and_without_an_hour() {
        show(Settings())
        rule.onNodeWithText("19:00").assertDoesNotExist()
        rule.onNodeWithText("Memento zilnic").performScrollTo().assertIsOff().performClick()
        assertEquals(listOf("memento true"), calls)
    }

    @Test fun when_on_the_hour_can_be_changed() {
        show(Settings(reminder = true, reminderMinute = 7 * 60 + 5))
        rule.onNodeWithText("07:05").performScrollTo().performClick()
        assertEquals(listOf("ora"), calls)
    }

    @Test fun blocked_notifications_are_explained() {
        show(Settings(reminder = true), blocked = true)
        rule.onNodeWithText("Android blochează notificările Mind-Scroll, deci mementoul nu apare.").performScrollTo().assertExists()
        rule.onNodeWithText("Deschide setările telefonului").performScrollTo().performClick()
        assertEquals(listOf("setările telefonului"), calls)
    }
}
