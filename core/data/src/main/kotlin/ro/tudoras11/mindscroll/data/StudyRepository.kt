package ro.tudoras11.mindscroll.data

import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import ro.tudoras11.mindscroll.data.db.DomainEntity
import ro.tudoras11.mindscroll.data.db.FlagEntity
import ro.tudoras11.mindscroll.data.db.MindScrollDatabase
import ro.tudoras11.mindscroll.data.db.QuestionEntity
import ro.tudoras11.mindscroll.data.db.ReviewLogEntity
import ro.tudoras11.mindscroll.data.db.TopicEntity
import ro.tudoras11.mindscroll.data.db.toEntity
import ro.tudoras11.mindscroll.data.db.toState
import ro.tudoras11.mindscroll.model.Fact
import ro.tudoras11.mindscroll.model.Question
import ro.tudoras11.mindscroll.model.ThemeSpec
import ro.tudoras11.mindscroll.model.courseChapters
import ro.tudoras11.mindscroll.srs.Candidate
import ro.tudoras11.mindscroll.srs.Grade
import ro.tudoras11.mindscroll.srs.ItemKind
import ro.tudoras11.mindscroll.srs.Scheduler
import java.time.Clock
import java.time.Instant
import javax.inject.Inject

data class FlaggedCard(val id: String, val topic: String, val text: String, val note: String?)

/** Un capitol din cursul topicului; [chapter] e poziția lui în pagină, de la 0. */
data class LessonRef(val topicId: String, val chapter: Int, val title: String)

/** Legătura dintre conținut, starea SRS, istoric și semnalări, pentru feed și quiz. */
class StudyRepository @Inject constructor(
    private val db: MindScrollDatabase,
    private val scheduler: Scheduler,
    private val clock: Clock,
) {
    private val content = db.contentDao()
    private val srs = db.srsDao()

    val domains: Flow<List<DomainEntity>> = content.domains()

    val topics: Flow<List<TopicEntity>> = content.topics()

    /** Itemii activi din [topicIds], ordonați după ordinea topicului, apoi după id; `state == null` ⇒ nou. */
    fun candidates(topicIds: Set<String>): Flow<List<Candidate>> {
        // Separat de stări: un răspuns schimbă doar starea, deci JSON-ul întrebărilor nu se mai decodează la fiecare card.
        val items = combine(content.activeItemsForTopics(topicIds), content.topics()) { active, topics ->
            val order = topics.associate { it.id to it.order }
            val facts = active.facts.map { Candidate(it.id, it.topicId, ItemKind.FACT, state = null, hasDiagram = it.diagramJson != null) }
            val questions = active.questions.map { Candidate(it.id, it.topicId, ItemKind.QUESTION, state = null, it.toQuestion()?.factIds.orEmpty()) }
            (facts + questions).sortedWith(compareBy({ order[it.topicId] ?: Int.MAX_VALUE }, { it.topicId }, { it.itemId }))
        }
        return combine(items, srs.observeAll()) { candidates, states ->
            val stateById = states.associateBy { it.itemId }
            candidates.map { it.copy(state = stateById[it.itemId]?.toState()) }
        }.flowOn(Dispatchers.Default)
    }

    /** Topicurile care au curs. */
    val courseTopicIds: Flow<Set<String>> = content.courseTopicIds().map { it.toSet() }

    suspend fun course(topicId: String): String? = content.course(topicId)

    /** Capitolul primului fapt din [factIds] explicat în curs; `null` dacă niciunul nu are capitol. */
    suspend fun lesson(topicId: String, factIds: List<String>): LessonRef? {
        val html = course(topicId) ?: return null
        val chapters = withContext(Dispatchers.Default) { courseChapters(html) }
        return factIds.firstNotNullOfOrNull { id ->
            chapters.indexOfFirst { id in it.factIds }.takeIf { it >= 0 }?.let { LessonRef(topicId, it, chapters[it].title) }
        }
    }

    /** Un `WRONG` la o întrebare aduce înainte și faptele legate de ea. */
    suspend fun grade(itemId: String, topicId: String, grade: Grade, latencyMs: Long?, now: Instant) = db.withTransaction {
        val current = srs.get(listOf(itemId)).firstOrNull()?.toState() ?: scheduler.initial(itemId, now)
        srs.upsert(scheduler.next(current, grade, now).toEntity())
        db.reviewLogDao().insert(ReviewLogEntity(itemId = itemId, topicId = topicId, at = now, grade = grade, latencyMs = latencyMs))
        if (grade == Grade.WRONG) {
            val factIds = content.question(itemId)?.toQuestion()?.factIds.orEmpty()
            srs.get(factIds).forEach { srs.upsert(scheduler.pullForward(it.toState(), now).toEntity()) }
        }
    }

    /** Tot istoricul, pentru statistici (serie, greșeli, timp total). */
    val reviews: Flow<List<ReviewLogEntity>> = db.reviewLogDao().all()

    fun reviewsBetween(from: Instant, to: Instant): Flow<List<ReviewLogEntity>> = db.reviewLogDao().between(from, to)

    suspend fun flag(itemId: String, note: String?) = db.flagDao().upsert(FlagEntity(itemId, clock.instant(), note))

    /** Cardurile semnalate, cele mai noi primele; [FlaggedCard.text] e faptul sau enunțul întrebării. */
    val flagged: Flow<List<FlaggedCard>> = combine(db.flagDao().all(), content.topics()) { flags, topics ->
        val titles = topics.associate { it.id to it.title }
        flags.map { f ->
            val fact = content.fact(f.itemId)
            val question = if (fact == null) content.question(f.itemId) else null
            val topicId = fact?.topicId ?: question?.topicId
            FlaggedCard(f.itemId, titles[topicId] ?: topicId.orEmpty(), fact?.text ?: question?.toQuestion()?.prompt.orEmpty(), f.note)
        }
    }

    suspend fun fact(id: String): Fact = content.fact(id)!!.let {
        Fact(
            it.id, it.text, it.detail, source = it.source, quote = it.quote, diagram = it.diagramJson?.let(json::parseToJsonElement),
            hide = it.hideJson?.let { hide -> json.decodeFromString<List<String>>(hide) }.orEmpty(),
        )
    }

    suspend fun question(id: String): Question = content.question(id)!!.toQuestion()!!
}

private val json = Json { ignoreUnknownKeys = true }

fun QuestionEntity.toQuestion(): Question? = runCatching { json.decodeFromString(Question.serializer(), payloadJson) }.getOrNull()

fun TopicEntity.themeSpec(): ThemeSpec? = runCatching { json.decodeFromString(ThemeSpec.serializer(), themeJson) }.getOrNull()
