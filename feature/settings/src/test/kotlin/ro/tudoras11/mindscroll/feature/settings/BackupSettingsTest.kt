package ro.tudoras11.mindscroll.feature.settings

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import ro.tudoras11.mindscroll.data.Settings
import ro.tudoras11.mindscroll.designsystem.MotionIntensity
import java.io.File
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

    /**
     * Bug: un export mai scurt peste un fișier vechi îi lăsa coada, iar backup-ul nu mai putea fi citit.
     * Se verifică modul cerut: spre deosebire de telefon, Robolectric golește fișierul și cu `w`.
     */
    @Test fun export_asks_for_an_emptied_file() {
        val provider = Robolectric.buildContentProvider(FileProvider::class.java).create("test.backup").get()
        provider.file = tmp.newFile("progres.json")
        val context: Context = RuntimeEnvironment.getApplication()
        context.contentResolver.openForExport(Uri.parse("content://test.backup/progres.json")).use { it.write("{}".toByteArray()) }
        assertEquals("wt", provider.mode)
        assertEquals("{}", provider.file.readText())
    }

    class FileProvider : ContentProvider() {
        lateinit var file: File
        var mode: String? = null

        override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
            this.mode = mode
            return ParcelFileDescriptor.open(file, ParcelFileDescriptor.parseMode(mode))
        }

        override fun onCreate() = true
        override fun getType(uri: Uri): String? = null
        override fun query(uri: Uri, projection: Array<String>?, selection: String?, args: Array<String>?, order: String?): Cursor? = null
        override fun insert(uri: Uri, values: ContentValues?): Uri? = null
        override fun delete(uri: Uri, selection: String?, args: Array<String>?) = 0
        override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<String>?) = 0
    }
}
