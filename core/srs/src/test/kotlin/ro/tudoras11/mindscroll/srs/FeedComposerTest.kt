package ro.tudoras11.mindscroll.srs

import java.time.Duration
import java.time.Instant
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FeedComposerTest {
    private val now = Instant.parse("2026-12-04T10:00:00Z")
    private fun state(id: String, dueInHours: Long) =
        SrsState(id, 1.0, 2.5, now.plus(Duration.ofHours(dueInHours)), 1, 0, now.minus(Duration.ofDays(1)))

    private fun fact(id: String, topic: String = "a", dueInHours: Long? = null) =
        Candidate(id, topic, ItemKind.FACT, dueInHours?.let { state(id, it) })

    private fun question(id: String, topic: String = "a", dueInHours: Long? = null, linked: List<String> = emptyList()) =
        Candidate(id, topic, ItemKind.QUESTION, dueInHours?.let { state(id, it) }, linked)

    private val composer = FeedComposer(FeedConfig(), Random(42))

    /** Ia [n] carduri; fiecare e înregistrat ca văzut. */
    private fun run(n: Int, candidates: List<Candidate>, session: FeedSession = FeedSession(), maxDue: Int = Int.MAX_VALUE, wrong: (FeedItem) -> Boolean = { false }) =
        List(n) { composer.next(now, candidates, session, maxDue).also { composer.record(session, it, wrong(it), hasDiagram = it.isDiagram(candidates)) } }

    private val FeedItem.topic get() = when (this) {
        is FeedItem.Fact -> topicId
        is FeedItem.Quiz -> topicId
        else -> null
    }

    private fun diagram(id: String, topic: String = "a", dueInHours: Long? = null) = fact(id, topic, dueInHours).copy(hasDiagram = true)

    private fun FeedItem.isDiagram(candidates: List<Candidate>) =
        this is FeedItem.Fact && candidates.any { it.itemId == itemId && it.hasDiagram }

    /** Câte fapte text apar înaintea fiecărei scheme. */
    private fun diagramGaps(items: List<FeedItem>, candidates: List<Candidate>): List<Int> {
        val facts = items.filterIsInstance<FeedItem.Fact>()
        val at = facts.indices.filter { facts[it].isDiagram(candidates) }
        return (listOf(-1) + at).zipWithNext { a, b -> b - a - 1 }
    }

    @Test fun empty_candidates_gives_Empty() {
        assertEquals(FeedItem.Empty, composer.next(now, emptyList(), FeedSession()))
    }

    @Test fun quiz_appears_every_3_to_5_facts() {
        val candidates = List(500) { fact("f$it") } + List(500) { question("q$it") }
        val items = run(200, candidates)
        val quizPositions = items.indices.filter { items[it] is FeedItem.Quiz }
        val gaps = (listOf(-1) + quizPositions).zipWithNext { a, b -> b - a - 1 }
        assertTrue(gaps.size > 30)
        assertTrue(gaps.all { it in 3..5 }, "gaps: $gaps")
    }

    @Test fun review_share_about_70_percent() {
        val candidates = List(1000) { fact("d$it", dueInHours = -1L - it) } + List(1000) { fact("n$it") }
        val items = run(1000, candidates)
        val share = items.count { (it as FeedItem.Fact).itemId.startsWith("d") } / 1000.0
        assertTrue(share in 0.65..0.75, "share $share")
    }

    @Test fun never_more_than_3_in_a_row_from_one_topic() {
        val candidates = List(300) { fact("a$it", "a") } + List(150) { fact("b$it", "b") } +
            List(100) { question("qa$it", "a") } + List(50) { question("qb$it", "b") }
        val topics = run(300, candidates).map { it.topic!! }
        var longest = 0
        var cur = 0
        topics.forEachIndexed { i, t -> cur = if (i > 0 && topics[i - 1] == t) cur + 1 else 1; longest = maxOf(longest, cur) }
        assertTrue(longest <= 3, "longest run $longest")
    }

    @Test fun single_topic_selection_is_not_blocked_by_run_rule() {
        val items = run(20, List(50) { fact("f$it") })
        assertTrue(items.all { it is FeedItem.Fact })
    }

    @Test fun wrong_question_returns_after_gap() {
        val candidates = List(100) { fact("f$it") } + question("q1") + List(20) { question("x$it", dueInHours = 48) }
        val items = run(30, candidates, wrong = { it is FeedItem.Quiz && it.itemId == "q1" })
        val positions = items.indices.filter { (items[it] as? FeedItem.Quiz)?.itemId == "q1" }
        assertTrue(positions.size >= 2, "q1 at $positions")
        assertTrue(positions.zipWithNext { a, b -> b - a - 1 }.all { it >= 5 })
    }

    @Test fun wrong_recorded_later_returns_after_gap() {
        val candidates = List(100) { fact("f$it") } + question("q1")
        val session = FeedSession()
        val first = run(6, candidates, session)
        assertTrue(FeedItem.Quiz("q1", "a") in first)
        composer.recordWrong(session, "q1")
        val next = run(20, candidates, session)
        val at = next.indexOf(FeedItem.Quiz("q1", "a"))
        assertTrue(at >= 5, "q1 at $at")
    }

    @Test fun exhausted_emits_AllCaughtUp_once_then_early_review() {
        val candidates = listOf(fact("later", dueInHours = 48), fact("sooner", dueInHours = 24))
        val items = run(10, candidates)
        assertEquals(FeedItem.AllCaughtUp, items.first())
        assertEquals(1, items.count { it == FeedItem.AllCaughtUp })
        assertEquals(FeedItem.Fact("sooner", "a"), items[1])
        assertEquals(FeedItem.Fact("later", "a"), items[2])
        assertTrue(items.drop(1).all { it is FeedItem.Fact })
    }

    @Test fun topic_with_only_facts_never_requests_quiz() {
        val items = run(40, List(10) { fact("f$it") })
        assertTrue(items.all { it is FeedItem.Fact || it == FeedItem.AllCaughtUp })
        assertTrue(items.none { it == FeedItem.Empty })
    }

    @Test fun quiz_prefers_question_linked_to_recent_fact() {
        val candidates = List(5) { fact("f$it") } +
            question("q-old", dueInHours = -48, linked = listOf("f99")) +
            question("q-linked", dueInHours = -24, linked = listOf("f0"))
        val quiz = run(6, candidates).first { it is FeedItem.Quiz }
        assertEquals("q-linked", (quiz as FeedItem.Quiz).itemId)
    }

    private val FeedItem.id get() = when (this) {
        is FeedItem.Fact -> itemId
        is FeedItem.Quiz -> itemId
        else -> null
    }

    /** 30 de scadente și carduri noi, toate din același topic. */
    private val backlog = List(20) { fact("d$it", dueInHours = -1L - it) } + List(10) { question("dq$it", dueInHours = -1L - it) } +
        List(40) { fact("n$it") } + List(20) { question("nq$it") }

    @Test fun new_items_stop_while_due_exceed_the_limit() {
        val ids = run(25, backlog, maxDue = 20).map { it.id!! }
        assertTrue(ids.none { it.startsWith("n") }, "$ids")
    }

    @Test fun new_items_come_when_due_are_within_the_limit() {
        val ids = run(25, backlog, maxDue = 30).map { it.id!! }
        assertTrue(ids.any { it.startsWith("n") }, "$ids")
    }

    @Test fun new_items_return_when_all_due_were_shown() {
        val items = run(40, backlog, maxDue = 20)
        assertTrue(items.take(30).none { it.id!!.startsWith("n") }, "$items")
        assertTrue(items.drop(30).all { it.id!!.startsWith("n") }, "$items")
    }

    /** Altfel ar reveni bugul de mai jos: doar topicurile cu recapitulări în feed. */
    @Test fun topics_never_started_are_not_paused() {
        val started = List(60) { fact("a-d$it", "a", dueInHours = -1L - it) } + List(20) { fact("a-n$it", "a") }
        val untouched = listOf("b", "c").flatMap { t -> List(20) { fact("$t-n$it", t) } }
        val items = run(30, started + untouched, maxDue = 20)
        assertEquals(setOf("a", "b", "c"), items.map { it.topic }.toSet())
        assertTrue(items.none { it.id!!.startsWith("a-n") }, "$items")
    }

    @Test fun forgotten_fact_returns_after_gap() {
        val candidates = List(100) { fact("f$it") } + fact("forgot", dueInHours = 1)
        val session = FeedSession()
        run(3, candidates, session)
        composer.recordWrong(session, "forgot")
        val items = run(20, candidates, session)
        assertEquals(listOf(6), items.indices.filter { items[it].id == "forgot" })
    }

    @Test fun new_question_prefers_facts_already_seen() {
        val candidates = List(20) { fact("f$it") } + fact("seen", dueInHours = 48) +
            List(20) { question("other$it", linked = listOf("f$it")) } + question("q-seen", linked = listOf("seen"))
        repeat(20) { seed ->
            val composer = FeedComposer(FeedConfig(), Random(seed))
            val session = FeedSession()
            val quiz = generateSequence { composer.next(now, candidates, session).also { composer.record(session, it) } }.first { it is FeedItem.Quiz }
            val linked = candidates.single { it.itemId == quiz.id }.linkedFactIds.single()
            assertTrue(linked == "seen" || linked in session.shownFacts, "seed $seed: $quiz")
        }
    }

    /** Bug raportat: cu toate topicurile selectate apăreau doar cele două care aveau carduri de recapitulat. */
    @Test fun topics_with_only_new_items_still_rotate_when_others_have_reviews() {
        val reviewed = listOf("a", "b").flatMap { t ->
            List(40) { fact("$t-f$it", t, dueInHours = -1L - it) } + List(30) { question("$t-q$it", t, dueInHours = -1L - it) }
        }
        val fresh = listOf("c", "d", "e", "f").flatMap { t -> List(40) { fact("$t-f$it", t) } + List(30) { question("$t-q$it", t) } }
        val topics = run(24, reviewed + fresh).mapNotNull { it.topic }
        assertTrue(topics.toSet().size == 6, "topics: $topics")
    }

    @Test fun new_items_are_random_across_all_topics() {
        val candidates = listOf("a", "b", "c").flatMap { t -> List(20) { fact("$t$it", t) } + List(5) { question("q$t$it", t) } }
        val firsts = List(30) { seed -> FeedComposer(FeedConfig(), Random(seed)).next(now, candidates, FeedSession()) }
        assertTrue(firsts.toSet().size > 10, "firsts: $firsts")
        assertEquals(setOf("a", "b", "c"), firsts.map { it.topic }.toSet())
    }

    @Test fun diagram_every_4_to_6_text_facts() {
        val candidates = List(500) { fact("f$it") } + List(100) { diagram("d$it") }
        val gaps = diagramGaps(run(200, candidates), candidates)
        assertTrue(gaps.size > 25, "gaps: $gaps")
        assertEquals(setOf(4, 5, 6), gaps.toSet())
    }

    @Test fun topics_rich_in_diagrams_show_them_more_often() {
        val candidates = List(200) { fact("f$it") } + List(100) { diagram("d$it") }
        assertEquals(setOf(2, 3), diagramGaps(run(100, candidates), candidates).toSet())
    }

    @Test fun quizzes_do_not_count_toward_diagram_gap() {
        val candidates = List(500) { fact("f$it") } + List(100) { diagram("d$it") } + List(500) { question("q$it") }
        val items = run(200, candidates)
        assertTrue(items.any { it is FeedItem.Quiz })
        assertEquals(setOf(4, 5, 6), diagramGaps(items, candidates).toSet())
    }

    @Test fun diagram_gap_holds_with_reviews_and_several_topics() {
        val candidates = listOf("a", "b", "c").flatMap { t ->
            List(100) { fact("$t-f$it", t, dueInHours = -1L - it) } + List(100) { fact("$t-n$it", t) } + List(20) { diagram("$t-d$it", t) }
        }
        assertEquals(setOf(4, 5, 6), diagramGaps(run(200, candidates), candidates).toSet())
    }

    @Test fun only_diagrams_left_are_still_shown() {
        val candidates = List(5) { diagram("d$it") }
        assertEquals(5, run(5, candidates).filterIsInstance<FeedItem.Fact>().toSet().size)
    }

    @Test fun known_diagram_is_not_pulled_before_due() {
        val candidates = List(50) { fact("f$it") } + diagram("d", dueInHours = 24)
        assertTrue(run(40, candidates).none { it == FeedItem.Fact("d", "a") })
    }

    /** Toate schemele într-un singur topic: regula „cel mult 3 la rând” are prioritate și poate doar să amâne schema. */
    @Test fun diagram_is_late_only_when_its_topic_is_paused() {
        val candidates = listOf("a", "b", "c").flatMap { t -> List(10) { fact("$t$it", t) } } +
            List(7) { fact("d$it", "d") } + List(3) { diagram("dd$it", "d") }
        var late = 0
        repeat(5_000) { seed ->
            val composer = FeedComposer(FeedConfig(), Random(seed))
            val session = FeedSession()
            val items = List(30) { composer.next(now, candidates, session).also { composer.record(session, it, hasDiagram = it.isDiagram(candidates)) } }
            var gap = 0
            items.forEachIndexed { i, item ->
                if (!item.isDiagram(candidates)) { gap++; return@forEachIndexed }
                assertTrue(gap >= 4, "seed $seed: $gap")
                if (gap > 6) {
                    late++
                    assertEquals(listOf("d", "d", "d"), items.subList(i - 4, i - 1).map { it.topic }, "seed $seed: $gap")
                }
                gap = 0
            }
        }
        assertTrue(late > 0, "cazul nu a apărut")
    }
}
