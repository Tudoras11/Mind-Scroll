package ro.tudoras11.mindscroll.data

import androidx.room.withTransaction
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import ro.tudoras11.mindscroll.data.db.CourseEntity
import ro.tudoras11.mindscroll.data.db.DomainEntity
import ro.tudoras11.mindscroll.data.db.FactEntity
import ro.tudoras11.mindscroll.data.db.MindScrollDatabase
import ro.tudoras11.mindscroll.data.db.QuestionEntity
import ro.tudoras11.mindscroll.data.db.TopicEntity
import ro.tudoras11.mindscroll.model.Domain
import ro.tudoras11.mindscroll.model.Question
import ro.tudoras11.mindscroll.model.ThemeSpec
import ro.tudoras11.mindscroll.model.TopicBundle

/** Scrie conținutul unui topic. Nu atinge niciodată SRS, istoricul sau semnalările. */
class TopicImporter(private val db: MindScrollDatabase) {
    private val dao = db.contentDao()

    suspend fun import(bundle: TopicBundle, hash: String) = db.withTransaction {
        val t = bundle.topic
        dao.upsertTopic(
            TopicEntity(
                id = t.id, domainId = t.domainId, title = t.title, subtitle = t.subtitle, emoji = t.emoji,
                order = t.order,
                themeJson = Json.encodeToString(ThemeSpec.serializer(), t.theme),
                attributionJson = Json.encodeToString(ListSerializer(String.serializer()), t.attribution),
                hash = hash, schemaVersion = bundle.schemaVersion,
            ),
        )
        dao.upsertFacts(
            bundle.facts.map {
                FactEntity(
                    it.id, t.id, it.text, it.detail, it.source, it.quote, active = true, diagramJson = it.diagram?.toString(),
                    hideJson = it.hide.ifEmpty { null }?.let { hide -> Json.encodeToString(ListSerializer(String.serializer()), hide) },
                )
            },
        )
        dao.upsertQuestions(bundle.questions.map { QuestionEntity(it.id, t.id, it.type, Json.encodeToString(Question.serializer(), it), active = true) })
        bundle.course?.let { dao.upsertCourse(CourseEntity(t.id, it)) } ?: dao.deleteCourse(t.id)
        dao.deactivateFactsExcept(t.id, bundle.facts.map { it.id })
        dao.deactivateQuestionsExcept(t.id, bundle.questions.map { it.id })
    }

    suspend fun importDomains(domains: List<Domain>) =
        dao.upsertDomains(domains.map { DomainEntity(it.id, it.name, it.emoji, it.order) })

    private val Question.type
        get() = when (this) {
            is Question.Mcq -> "mcq"
            is Question.Fill -> "fill"
            is Question.Order -> "order"
        }
}
