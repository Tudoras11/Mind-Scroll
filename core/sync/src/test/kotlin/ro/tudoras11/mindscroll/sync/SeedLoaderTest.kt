package ro.tudoras11.mindscroll.sync

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import ro.tudoras11.mindscroll.data.TopicImporter
import ro.tudoras11.mindscroll.data.db.MindScrollDatabase
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class SeedLoaderTest {
    private val db = Room.inMemoryDatabaseBuilder(
        ApplicationProvider.getApplicationContext<Context>(), MindScrollDatabase::class.java,
    ).allowMainThreadQueries().build()

    @After fun close() = db.close()

    @Test fun loads_seed_into_empty_db_once() = runTest {
        val a = bundle("a", "Faptul A.")
        val files = mapOf("seed/index.json" to index(a.entry()), "seed/topics/a.json" to a.json())
        val reads = mutableListOf<String>()
        val loader = SeedLoader({ reads += it; files.getValue(it) }, TopicImporter(db), db.contentDao())

        loader.loadIfEmpty()
        loader.loadIfEmpty()

        assertEquals(listOf("seed/index.json", "seed/topics/a.json"), reads)
        val topic = db.contentDao().topics().first().single()
        assertEquals(a.entry().hash, topic.hash)
        assertEquals(listOf("networking"), db.contentDao().domains().first().map { it.id })
    }
}
