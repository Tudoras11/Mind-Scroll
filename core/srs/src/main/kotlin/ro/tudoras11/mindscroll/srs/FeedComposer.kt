package ro.tudoras11.mindscroll.srs

import java.time.Instant
import kotlin.random.Random

enum class ItemKind { FACT, QUESTION }

/** `state == null` ⇒ item nou. */
data class Candidate(
    val itemId: String,
    val topicId: String,
    val kind: ItemKind,
    val state: SrsState?,
    val linkedFactIds: List<String> = emptyList(),
    val hasDiagram: Boolean = false,
)

/** Faptele cu progres salvat. */
fun List<Candidate>.seenFactIds(): Set<String> =
    filter { it.kind == ItemKind.FACT && it.state != null }.map { it.itemId }.toSet()

sealed interface FeedItem {
    data class Fact(val itemId: String, val topicId: String) : FeedItem
    data class Quiz(val itemId: String, val topicId: String) : FeedItem
    data object AllCaughtUp : FeedItem
    data object Empty : FeedItem
}

data class FeedConfig(
    val reviewShare: Double = 0.7,
    val maxSameTopicRun: Int = 3,
    val quizEveryMin: Int = 3,
    val quizEveryMax: Int = 5,
    val wrongRetryGap: Int = 5,
    /** Câte fapte text între două fapte cu schemă; mai puține unde schemele sunt dese. */
    val diagramEveryMin: Int = 4,
    val diagramEveryMax: Int = 6,
)

/** Memoria unei sesiuni de feed. */
class FeedSession {
    internal val shown = mutableSetOf<String>()
    internal val shownFacts = mutableSetOf<String>()
    internal val wrongAt = mutableMapOf<String, Int>()
    internal val recentTopics = ArrayDeque<String>()
    internal var position = 0
    internal var factsSinceQuiz = 0
    internal var quizTarget: Int? = null
    internal var textSinceDiagram = 0
    internal var diagramTarget: Int? = null
    internal var caughtUpShown = false
}

class FeedComposer(private val config: FeedConfig, private val random: Random) {

    /** Cu mai mult de [maxDue] iteme scadente, cele noi așteaptă (vezi [withoutNewIfBehind]). */
    fun next(now: Instant, candidates: List<Candidate>, session: FeedSession, maxDue: Int = Int.MAX_VALUE): FeedItem {
        if (candidates.isEmpty()) return FeedItem.Empty
        var pool = candidates.filter { it.itemId !in session.shown || session.retryReady(it) }
        if (pool.isEmpty()) {
            // S-a arătat tot în sesiune: o rundă nouă, ca feed-ul să nu rămână niciodată gol.
            session.shown.clear()
            pool = candidates
        }
        var fresh = withoutNewIfBehind(pool.filter { it.isNewOrDue(now) || session.retryReady(it) }, candidates, now, maxDue)
        if (fresh.isEmpty()) {
            if (!session.caughtUpShown) {
                session.caughtUpShown = true
                return FeedItem.AllCaughtUp
            }
            fresh = pool // early review
        }
        val picks = withoutRunTopic(fresh, session)
        val questions = picks.filter { it.kind == ItemKind.QUESTION }
        val facts = picks.filter { it.kind == ItemKind.FACT }
        val wantQuiz = session.factsSinceQuiz >= session.target()
        return if ((wantQuiz && questions.isNotEmpty()) || facts.isEmpty()) {
            pickQuestion(questions, candidates, now, session).let { FeedItem.Quiz(it.itemId, it.topicId) }
        } else {
            // Un fapt uitat revine înaintea ritmului schemelor.
            val fact = facts.firstOrNull { session.retryReady(it) } ?: pickFact(withDiagramRhythm(facts, candidates, now, session), now)
            fact.let { FeedItem.Fact(it.itemId, it.topicId) }
        }
    }

    fun record(session: FeedSession, item: FeedItem, wrong: Boolean = false, hasDiagram: Boolean = false) {
        when (item) {
            is FeedItem.Fact -> {
                session.shownFacts += item.itemId
                session.wrongAt.remove(item.itemId)
                session.factsSinceQuiz++
                if (hasDiagram) {
                    session.textSinceDiagram = 0
                    session.diagramTarget = null
                } else {
                    session.textSinceDiagram++
                }
                session.card(item.itemId, item.topicId)
            }
            is FeedItem.Quiz -> {
                if (wrong) session.wrongAt[item.itemId] = session.position else session.wrongAt.remove(item.itemId)
                session.factsSinceQuiz = 0
                session.quizTarget = null
                session.card(item.itemId, item.topicId)
            }
            FeedItem.AllCaughtUp -> session.caughtUpShown = true
            FeedItem.Empty -> Unit
        }
    }

    /** Pentru un card deja înregistrat (pre-încărcat): întrebarea greșită sau faptul uitat revine după `wrongRetryGap` carduri de acum. */
    fun recordWrong(session: FeedSession, itemId: String) {
        session.wrongAt[itemId] = session.position
    }

    private fun FeedSession.card(itemId: String, topicId: String) {
        shown += itemId
        position++
        recentTopics.addLast(topicId)
        if (recentTopics.size > config.maxSameTopicRun) recentTopics.removeFirst()
    }

    private fun FeedSession.target() =
        quizTarget ?: random.nextInt(config.quizEveryMin, config.quizEveryMax + 1).also { quizTarget = it }

    /** Topicurile bogate în scheme le arată mai des: altfel textele s-ar termina primele și ar rămâne o coadă doar de scheme. */
    private fun FeedSession.diagramTarget(candidates: List<Candidate>) = diagramTarget ?: run {
        val (diagrams, texts) = candidates.filter { it.kind == ItemKind.FACT }.partition { it.hasDiagram }
        val ratio = texts.size / diagrams.size.coerceAtLeast(1)
        if (ratio >= config.diagramEveryMin) random.nextInt(config.diagramEveryMin, config.diagramEveryMax + 1)
        else ratio.coerceAtLeast(1).let { random.nextInt(it, it + 2) }
    }.also { diagramTarget = it }

    /** Ritmul schemelor. Doar între faptele noi sau scadente: o schemă știută nu revine mai devreme ca să umple golul. */
    private fun withDiagramRhythm(facts: List<Candidate>, candidates: List<Candidate>, now: Instant, session: FeedSession): List<Candidate> {
        if (facts.none { it.hasDiagram } || facts.none { it.isNewOrDue(now) }) return facts
        val wantDiagram = session.textSinceDiagram >= session.diagramTarget(candidates)
        return facts.filter { it.hasDiagram == wantDiagram }.ifEmpty { facts }
    }

    private fun FeedSession.retryReady(c: Candidate) =
        wrongAt[c.itemId]?.let { position - it - 1 >= config.wrongRetryGap } ?: false

    private fun Candidate.isDue(now: Instant) = state != null && !state.dueAt.isAfter(now)

    private fun Candidate.isNewOrDue(now: Instant) = state == null || isDue(now)

    /**
     * Restanțele întâi, altfel s-ar aduna fără limită. Topicurile neîncepute trec, ca toate cele alese să apară în feed,
     * iar când scadentele au fost deja arătate în sesiune, cardurile noi revin.
     */
    private fun withoutNewIfBehind(fresh: List<Candidate>, candidates: List<Candidate>, now: Instant, maxDue: Int): List<Candidate> {
        if (fresh.none { it.isDue(now) } || candidates.count { it.isDue(now) } <= maxDue) return fresh
        val started = candidates.filter { it.state != null }.map { it.topicId }.toSet()
        return fresh.filter { it.state != null || it.topicId !in started }
    }

    /** Cu 2+ topicuri disponibile, topicul ultimelor `maxSameTopicRun` carduri e exclus la alegerea asta. */
    private fun withoutRunTopic(items: List<Candidate>, session: FeedSession): List<Candidate> {
        val recent = session.recentTopics
        if (recent.size < config.maxSameTopicRun || recent.distinct().size != 1) return items
        val others = items.filter { it.topicId != recent.first() }
        return others.ifEmpty { items }
    }

    private fun pickQuestion(qs: List<Candidate>, candidates: List<Candidate>, now: Instant, session: FeedSession): Candidate {
        qs.firstOrNull { session.retryReady(it) }?.let { return it }
        val due = qs.filter { it.isDue(now) }.shuffled(random)
        return due.firstOrNull { q -> q.linkedFactIds.any { it in session.shownFacts } }
            ?: due.firstOrNull()
            ?: pickNewQuestion(qs.filter { it.state == null }, candidates, session)
            ?: qs.minBy { it.state!!.dueAt }
    }

    /** Întâi despre un fapt deja văzut: altfel întrebarea cere ceva ce n-ai citit încă. */
    private fun pickNewQuestion(new: List<Candidate>, candidates: List<Candidate>, session: FeedSession): Candidate? {
        val seen = candidates.seenFactIds() + session.shownFacts
        return new.filter { q -> q.linkedFactIds.any { it in seen } }.ifEmpty { new }.randomOrNull(random)
    }

    // Aleator, nu primul din listă: listele vin sortate pe topic, iar „primul” dădea mereu același început de feed și topicurile de la coadă nu apăreau.
    private fun pickFact(facts: List<Candidate>, now: Instant): Candidate {
        val due = facts.filter { it.isDue(now) }
        val new = facts.filter { it.state == null }
        return when {
            due.isNotEmpty() && new.isNotEmpty() ->
                if (random.nextDouble() < config.reviewShare) due.random(random) else new.random(random)
            due.isNotEmpty() -> due.random(random)
            new.isNotEmpty() -> new.random(random)
            else -> facts.minBy { it.state!!.dueAt }
        }
    }
}
