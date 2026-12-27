package ro.tudoras11.mindscroll.feature.feed

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import ro.tudoras11.mindscroll.data.LessonRef
import ro.tudoras11.mindscroll.data.SelectionRepository
import ro.tudoras11.mindscroll.data.StatsPrefs
import ro.tudoras11.mindscroll.data.StudyRepository
import ro.tudoras11.mindscroll.data.TopicImporter
import ro.tudoras11.mindscroll.data.db.MindScrollDatabase
import ro.tudoras11.mindscroll.data.db.SrsStateEntity
import ro.tudoras11.mindscroll.model.BackgroundSpec
import ro.tudoras11.mindscroll.model.Fact
import ro.tudoras11.mindscroll.model.Palette
import ro.tudoras11.mindscroll.model.Question
import ro.tudoras11.mindscroll.model.Selection
import ro.tudoras11.mindscroll.model.ThemeSpec
import ro.tudoras11.mindscroll.model.TopicBundle
import ro.tudoras11.mindscroll.model.TopicMeta
import ro.tudoras11.mindscroll.srs.FeedItem
import ro.tudoras11.mindscroll.srs.Grade
import ro.tudoras11.mindscroll.srs.Sm2Scheduler
import ro.tudoras11.mindscroll.sync.ContentApi
import ro.tudoras11.mindscroll.sync.ContentSyncer
import ro.tudoras11.mindscroll.sync.SyncPrefs
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class FeedViewModelTest {
    @get:Rule val tmp = TemporaryFolder()

    private val now = Instant.parse("2026-12-04T10:00:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)
    private val db = Room.inMemoryDatabaseBuilder(
        ApplicationProvider.getApplicationContext<Context>(), MindScrollDatabase::class.java,
    ).allowMainThreadQueries().build()
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private lateinit var selection: SelectionRepository
    private lateinit var vm: FeedViewModel
    private lateinit var stats: StatsPrefs

    private val diagram = Json.parseToJsonElement("""{"type":"number","value":"179","caption":"portul"}""")

    private fun meta(id: String, order: Int) = TopicMeta(
        schemaVersion = 1, id = id, domainId = "net", title = id.uppercase(), emoji = "🌐", order = order,
        theme = ThemeSpec(Palette("#4FD1C5", "#F6AD55", "#0B1220", "#111A2E", "#E2E8F0", "#E2E8F0"), "mono", BackgroundSpec("terminal-packets")),
    )

    @Before fun setUp() = runBlocking {
        // Nu UnconfinedTestDispatcher: fără runTest, un launch imbricat rămâne uneori în coada scheduler-ului și testul se agață.
        Dispatchers.setMain(Dispatchers.Unconfined)
        val importer = TopicImporter(db)
        importer.import(TopicBundle(1, meta("a", 1), List(10) { Fact("a-f-$it", "A$it") }, emptyList()), "ha")
        importer.import(TopicBundle(1, meta("b", 2), List(10) { Fact("b-f-$it", "B$it") }, emptyList()), "hb")
        // Toate topicurile intră înainte de ViewModel: unul importat ulterior apare abia după cardurile pregătite deja.
        importer.import(TopicBundle(1, meta("c", 3), List(10) { Fact("c-f-$it", "C$it") }, emptyList()), "hc")
        importer.import(TopicBundle(1, meta("d", 4), List(10) { Fact("d-f-$it", "D$it", diagram = if (it < 3) diagram else null) }, emptyList()), "hd")
        val store = PreferenceDataStoreFactory.create(scope = scope) { File(tmp.root, "settings.preferences_pb") }
        selection = SelectionRepository(store)
        val prefs = SyncPrefs(store)
        val study = StudyRepository(db, Sm2Scheduler(), clock)
        val syncer = ContentSyncer(ContentApi(OkHttpClient()), importer, db.contentDao(), prefs, clock)
        stats = StatsPrefs(store)
        vm = FeedViewModel(study, selection, syncer, prefs, stats, clock)
    }

    @After fun tearDown() = runBlocking {
        // Întâi se oprește ViewModel-ul: o scriere prinsă de închiderea bazei ar pica testul următor.
        vm.viewModelScope.coroutineContext.job.cancelAndJoin()
        Dispatchers.resetMain()
        scope.coroutineContext.job.cancelAndJoin()
        db.close()
    }

    private fun <T> StateFlow<T>.await(p: (T) -> Boolean): T =
        runBlocking { withContext(Dispatchers.Default) { withTimeout(10_000) { first(p) } } }

    private fun FeedUiState.facts() = items.mapNotNull { it.item as? FeedItem.Fact }

    @Test fun prefetches_three_cards_ahead_with_topic_info() {
        val s = vm.state.await { it.items.size >= 4 }
        assertEquals(4, s.items.size)
        val first = s.items.first()
        assertEquals(first.topic!!.title.first(), first.fact!!.text.first())
    }

    @Test fun onKnew_grades_KNEW_FACT() {
        val id = vm.state.await { it.items.isNotEmpty() }.facts().first().itemId
        vm.onKnew(id)
        val log = runBlocking { withTimeout(10_000) { db.reviewLogDao().between(now, now.plusSeconds(1)).first { it.isNotEmpty() } } }
        assertEquals(listOf(Grade.KNEW_FACT), log.map { it.grade })
        assertEquals(1, vm.state.await { it.daily.done == 1 }.daily.done)
    }

    @Test fun onNew_grades_NEW_FACT() {
        val id = vm.state.await { it.items.isNotEmpty() }.facts().first().itemId
        vm.onNew(id)
        val state = runBlocking { withTimeout(10_000) { db.srsDao().observeAll().first { it.isNotEmpty() } } }.single()
        assertEquals(1.0, state.intervalDays)
    }

    @Test fun onForgot_grades_FORGOT_FACT_and_brings_the_fact_back_in_the_session() {
        val id = vm.state.await { it.items.isNotEmpty() }.facts().first().itemId
        vm.onForgot(id)
        val log = runBlocking { withTimeout(10_000) { db.reviewLogDao().between(now, now.plusSeconds(1)).first { it.isNotEmpty() } } }
        assertEquals(listOf(Grade.FORGOT_FACT), log.map { it.grade })
        vm.onPageChanged(16)
        assertEquals(2, vm.state.await { it.items.size >= 20 }.facts().count { it.itemId == id })
    }

    /** Topicul c, cu primele [due] fapte văzute și scadente. */
    private fun selectWithDue(due: Int): FeedUiState {
        val before = vm.state.await { it.items.isNotEmpty() }
        runBlocking {
            repeat(due) { db.srsDao().upsert(SrsStateEntity("c-f-$it", 1.0, 2.5, now.minusSeconds(60L + it), 1, 0, now.minusSeconds(90_000))) }
            selection.update { Selection(all = false, topics = setOf("c")) }
        }
        return vm.state.await { it.generation > before.generation && it.items.isNotEmpty() }
    }

    @Test fun only_facts_with_progress_are_marked_as_seen() {
        selectWithDue(3)
        vm.onPageChanged(6)
        val cards = vm.state.await { it.items.size >= 10 }.items.filter { it.fact != null }
        assertEquals(setOf("c-f-0", "c-f-1", "c-f-2"), cards.filter { it.seen }.map { it.fact!!.id }.toSet())
    }

    @Test fun new_facts_wait_while_due_exceed_the_daily_goal() {
        runBlocking { stats.setDailyGoal(2) }
        selectWithDue(8)
        vm.onPageChanged(4)
        val firstEight = vm.state.await { it.items.size >= 8 }.facts().take(8).map { it.itemId }
        assertEquals(List(8) { "c-f-$it" }.toSet(), firstEight.toSet())
    }

    /** Bug raportat: cu toate topicurile selectate, feed-ul arăta doar două. */
    @Test fun all_selected_topics_appear_in_feed() {
        vm.state.await { it.items.isNotEmpty() }
        vm.onPageChanged(26)
        val topics = vm.state.await { it.items.size >= 30 }.facts().map { it.topicId }
        assertEquals(setOf("a", "b", "c", "d"), topics.toSet(), "topics: $topics")
    }

    @Test fun feed_spaces_out_diagram_facts() {
        vm.state.await { it.items.isNotEmpty() }
        vm.onPageChanged(26)
        val facts = vm.state.await { it.items.size >= 30 }.items.mapNotNull { it.fact }
        val at = facts.indices.filter { facts[it].diagram != null }
        assertEquals(3, at.size, "scheme la $at")
        // Fără limită de sus: alegerea e aleatoare, iar schema așteaptă un card când topicul ei e în pauză (vezi FeedComposerTest).
        assertTrue((listOf(-1) + at).zipWithNext { a, b -> b - a - 1 }.all { it >= 4 }, "scheme la $at")
    }

    @Test fun page_change_keeps_three_ahead() {
        vm.state.await { it.items.size >= 4 }
        vm.onPageChanged(5)
        assertEquals(9, vm.state.await { it.items.size >= 9 }.items.size)
    }

    @Test fun selection_change_rebuilds_feed() {
        val before = vm.state.await { it.items.isNotEmpty() }
        runBlocking { selection.update { Selection(all = false, topics = setOf("b")) } }
        val after = vm.state.await { it.generation > before.generation && it.items.isNotEmpty() }
        assertTrue(after.facts().all { it.topicId == "b" })
    }

    /** Bug: cu „Toate” ales, un topic adus de sync arunca feed-ul la început în timp ce citeai. */
    @Test fun a_topic_brought_by_sync_joins_without_restarting_the_feed() {
        val before = vm.state.await { it.items.size >= 4 }
        runBlocking { TopicImporter(db).import(TopicBundle(1, meta("e", 5), List(10) { Fact("e-f-$it", "E$it") }, emptyList()), "he") }
        var page = 1
        while (vm.state.value.facts().none { it.topicId == "e" }) {
            check(page < 500) { "topicul nou nu apare în feed" }
            vm.onPageChanged(page++)
            Thread.sleep(10)
        }
        val after = vm.state.value
        assertEquals(before.generation, after.generation)
        assertEquals(before.items.map { it.key }, after.items.take(before.items.size).map { it.key })
    }

    @Test fun empty_selection_is_reported() {
        vm.state.await { it.items.isNotEmpty() }
        runBlocking { selection.update { Selection(all = false) } }
        val s = vm.state.await { it.emptySelection }
        assertTrue(s.items.isEmpty())
    }

    @Test fun a_wrong_answer_brings_the_chapter_that_explains_it() {
        val before = vm.state.await { it.items.isNotEmpty() }
        val course = """<section class="ch"><h2>Unu</h2><p data-fact-ids="q-f-1"></p></section>"""
        val questions = List(2) { Question.Mcq("q-q-$it", "?", listOf("x", "y"), listOf(0), "e", factIds = listOf("q-f-1")) }
        runBlocking {
            TopicImporter(db).import(TopicBundle(1, meta("q", 5), listOf(Fact("q-f-1", "Q1")), questions, course), "hq")
            questions.forEach { db.srsDao().upsert(SrsStateEntity(it.id, 1.0, 2.5, now.minusSeconds(60), 1, 0, now.minusSeconds(90_000))) }
            selection.update { Selection(all = false, topics = setOf("q")) }
        }
        val (right, wrong) = vm.state.await { s -> s.generation > before.generation && s.items.mapNotNull { it.question?.id }.toSet().size == 2 }
            .items.mapNotNull { it.question?.id }.distinct()
        vm.onAnswered(right, correct = true, latencyMs = 1000)
        vm.onAnswered(wrong, correct = false, latencyMs = 1000)
        val lessons = vm.state.await { s -> s.items.any { it.lesson != null } }.items.filter { it.lesson != null }
        assertEquals(setOf(wrong to LessonRef("q", 0, "Unu")), lessons.map { it.question!!.id to it.lesson!! }.toSet())
    }

    /** Cheile sunt și locul unde ecranul ține răspunsurile: repornită, aplicația nu trebuie să le lege de alte carduri. */
    @Test fun card_keys_do_not_repeat_after_a_restart() {
        val first = vm.state.await { it.items.isNotEmpty() }.items.first().key
        assertNotEquals(0, first)
    }

    @Test fun flag_is_stored() {
        val id = vm.state.await { it.items.isNotEmpty() }.facts().first().itemId
        vm.onFlag(id, "greșit")
        val flags = runBlocking { withTimeout(10_000) { db.flagDao().all().first { it.isNotEmpty() } } }
        assertEquals(id to "greșit", flags.single().let { it.itemId to it.note })
    }

    @Test fun answers_drive_combo() {
        vm.state.await { it.items.isNotEmpty() }
        vm.onAnswered("x", correct = true, latencyMs = 1000)
        vm.onAnswered("y", correct = true, latencyMs = 1000)
        assertEquals(2, vm.state.await { it.combo == 2 }.combo)
        vm.onAnswered("z", correct = false, latencyMs = 1000)
        assertEquals(0, vm.state.await { it.combo == 0 }.combo)
    }

    @Test fun reaching_the_daily_goal_celebrates_once_per_day() {
        runBlocking { stats.setDailyGoal(2) }
        val ids = vm.state.await { it.facts().size >= 3 }.facts().map { it.itemId }
        vm.onKnew(ids[0])
        vm.onKnew(ids[1])
        assertEquals(1, vm.state.await { it.daily.done == 2 }.goalCelebration)
        vm.onKnew(ids[2])
        val s = vm.state.await { it.daily.done == 3 }
        assertEquals(1, s.goalCelebration)
        assertEquals(1, s.daily.streak)
        assertEquals(now.atZone(java.time.ZoneId.systemDefault()).toLocalDate(), runBlocking { withTimeout(10_000) { stats.goalCelebratedOn.first { it != null } } })
    }
}
