package ro.tudoras11.mindscroll.sync

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import ro.tudoras11.mindscroll.data.TopicImporter
import ro.tudoras11.mindscroll.data.db.MindScrollDatabase
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class ContentSyncerTest {
    @get:Rule val tmp = TemporaryFolder()

    private val db = Room.inMemoryDatabaseBuilder(
        ApplicationProvider.getApplicationContext<Context>(), MindScrollDatabase::class.java,
    ).allowMainThreadQueries().build()
    private val importer = TopicImporter(db)
    private val dao = db.contentDao()
    private val server = MockWebServer()
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val prefs by lazy {
        SyncPrefs(PreferenceDataStoreFactory.create(scope = scope) { File(tmp.root, "sync.preferences_pb") })
    }
    private val now = Instant.parse("2026-12-04T10:00:00Z")
    private val syncer by lazy {
        ContentSyncer(ContentApi(OkHttpClient()), importer, dao, prefs, Clock.fixed(now, ZoneOffset.UTC))
    }

    private val a = bundle("a", "Faptul A.")
    private val b = bundle("b", "Faptul B.")

    private fun serve(routes: Map<String, MockResponse>) {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) = routes[request.path] ?: MockResponse().setResponseCode(404)
        }
        server.start()
    }

    private fun ok(body: String) = MockResponse().setBody(body)
    private fun paths() = List(server.requestCount) { server.takeRequest().path }

    @After fun tearDown() {
        server.shutdown()
        scope.cancel()
        db.close()
    }

    @Test fun imports_only_changed_topics() = runTest {
        importer.import(a, a.entry().hash)
        serve(mapOf("/index.json" to ok(index(a.entry(), b.entry())), "/topics/b.json" to ok(b.json())))
        prefs.setBaseUrl(server.url("/").toString())

        val r = syncer.sync()

        assertEquals(listOf("b"), r.updated)
        assertEquals(listOf("b"), r.newTopics)
        assertEquals(listOf("/index.json", "/topics/b.json"), paths())
        assertEquals(listOf("b"), prefs.newTopics.first())
        assertEquals(now, prefs.lastSyncAt.first())
    }

    /** Bug: topicul adus în fundal își pierdea insigna „nou” la sync-ul de la pornirea aplicației. */
    @Test fun a_topic_stays_new_after_the_next_sync() = runTest {
        serve(mapOf("/index.json" to ok(index(b.entry())), "/topics/b.json" to ok(b.json())))
        prefs.setBaseUrl(server.url("/").toString())

        syncer.sync()
        syncer.sync()

        assertEquals(listOf("b"), prefs.newTopics.first())
    }

    @Test fun a_seen_topic_is_no_longer_new() = runTest {
        prefs.addNew(listOf("a", "b"))
        prefs.markSeen(listOf("a"))
        assertEquals(listOf("b"), prefs.newTopics.first())
    }

    @Test fun unsupported_schema_is_skipped() = runTest {
        serve(mapOf("/index.json" to ok(index(b.entry(schemaVersion = 2)))))
        prefs.setBaseUrl(server.url("/").toString())

        val r = syncer.sync()

        assertEquals(listOf("b"), r.skippedUnsupported)
        assertTrue(dao.topics().first().isEmpty())
        assertEquals(listOf("b"), prefs.unsupportedTopics.first())
    }

    @Test fun hash_mismatch_keeps_previous_content() = runTest {
        importer.import(b, "old")
        val edited = bundle("b", "Faptul B, editat.")
        serve(mapOf("/index.json" to ok(index(edited.entry(hash = "0".repeat(64)))), "/topics/b.json" to ok(edited.json())))
        prefs.setBaseUrl(server.url("/").toString())

        val r = syncer.sync()

        assertEquals(listOf("b"), r.failed)
        assertEquals("Faptul B.", dao.fact("b-f-0001")!!.text)
        assertTrue(dao.fact("b-f-0001")!!.active)
        assertEquals("old", dao.topics().first().single().hash)
    }

    @Test fun network_drop_midway_keeps_completed_topics() = runTest {
        serve(
            mapOf(
                "/index.json" to ok(index(a.entry(), b.entry())),
                "/topics/a.json" to ok(a.json()),
                "/topics/b.json" to MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START),
            ),
        )
        prefs.setBaseUrl(server.url("/").toString())

        val r = syncer.sync()

        assertEquals(listOf("a"), r.updated)
        assertEquals(listOf("b"), r.failed)
        assertEquals(listOf("a"), dao.topics().first().map { it.id })
    }

    @Test fun index_unreachable_returns_empty_result() = runTest {
        serve(mapOf("/index.json" to MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START)))
        prefs.setBaseUrl(server.url("/").toString())

        assertEquals(SyncResult(), syncer.sync())
    }

    @Test fun movedTo_updates_base_url() = runTest {
        serve(mapOf("/index.json" to ok(index(movedTo = "https://example.org/mind/"))))
        prefs.setBaseUrl(server.url("/").toString())

        syncer.sync()

        assertEquals("https://example.org/mind/", prefs.baseUrl.first())
    }
}
