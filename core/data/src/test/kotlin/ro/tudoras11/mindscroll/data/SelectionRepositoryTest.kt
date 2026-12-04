package ro.tudoras11.mindscroll.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import ro.tudoras11.mindscroll.model.Selection
import java.io.File
import kotlin.test.assertEquals

class SelectionRepositoryTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun repo(scope: CoroutineScope) = SelectionRepository(
        PreferenceDataStoreFactory.create(scope = scope) { File(tmp.root, "settings.preferences_pb") },
    )

    @Test fun persistence_round_trip() = runTest {
        val first = CoroutineScope(Dispatchers.IO + SupervisorJob())
        val r1 = repo(first)
        assertEquals(Selection(), r1.selection.first())
        r1.update { Selection(all = false, domains = setOf("fil"), topics = setOf("bgp")) }
        first.coroutineContext.job.cancelAndJoin() // DataStore eliberează fișierul abia după ce scope-ul s-a oprit

        val second = CoroutineScope(Dispatchers.IO + SupervisorJob())
        assertEquals(Selection(all = false, domains = setOf("fil"), topics = setOf("bgp")), repo(second).selection.first())
        second.coroutineContext.job.cancelAndJoin()
    }
}
