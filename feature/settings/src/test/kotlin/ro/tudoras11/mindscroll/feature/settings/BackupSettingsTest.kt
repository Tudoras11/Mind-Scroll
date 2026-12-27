package ro.tudoras11.mindscroll.feature.settings

import android.content.Context
import android.net.Uri
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import ro.tudoras11.mindscroll.data.Settings
import ro.tudoras11.mindscroll.designsystem.MotionIntensity
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class BackupSettingsTest {
    @get:Rule val rule = createComposeRule()
    @get:Rule val tmp = TemporaryFolder()
    private var imports = 0

    private fun show() = rule.setContent {
        SettingsContent(SettingsUiState(Settings(), null), null, {}, {}, {}, { imports++ }, {}, {}, MotionIntensity.OFF)
    }

    @Test fun import_warns_before_replacing_the_progress() {
        show()
        rule.onNodeWithText("Importă").performScrollTo().performClick()
        assertEquals(0, imports)
        rule.onNodeWithText("Alege fișierul").performClick()
        rule.waitForIdle()
        assertEquals(1, imports)
        rule.onNodeWithText("Alege fișierul").assertDoesNotExist()
    }

    @Test fun import_can_be_cancelled() {
        show()
        rule.onNodeWithText("Importă").performScrollTo().performClick()
        rule.onNodeWithText("Renunță").performClick()
        rule.waitForIdle()
        assertEquals(0, imports)
        rule.onNodeWithText("Renunță").assertDoesNotExist()
    }

    /** Bug: un export mai scurt peste un fișier vechi îi lăsa coada, iar backup-ul nu mai putea fi citit. */
    @Test fun export_over_an_older_file_replaces_it_completely() {
        val file = tmp.newFile("progres.json").apply { writeText("{\"vechi\": \"mult mai lung\"}") }
        val context: Context = RuntimeEnvironment.getApplication()
        context.contentResolver.openForExport(Uri.fromFile(file)).use { it.write("{}".toByteArray()) }
        assertEquals("{}", file.readText())
    }
}
