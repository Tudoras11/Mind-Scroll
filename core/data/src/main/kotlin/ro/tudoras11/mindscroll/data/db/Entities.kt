@file:UseSerializers(InstantMillisSerializer::class)

package ro.tudoras11.mindscroll.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import ro.tudoras11.mindscroll.srs.Grade
import ro.tudoras11.mindscroll.srs.SrsState
import java.time.Instant

@Entity(tableName = "domains")
data class DomainEntity(@PrimaryKey val id: String, val name: String, val emoji: String, val order: Int)

@Entity(tableName = "topics")
data class TopicEntity(
    @PrimaryKey val id: String,
    val domainId: String,
    val title: String,
    val subtitle: String?,
    val emoji: String,
    val order: Int,
    val themeJson: String,
    val attributionJson: String,
    val hash: String,
    val schemaVersion: Int,
)

@Entity(tableName = "facts", indices = [Index("topicId")])
data class FactEntity(
    @PrimaryKey val id: String,
    val topicId: String,
    val text: String,
    val detail: String?,
    val source: String?,
    val quote: Boolean,
    val active: Boolean,
    /** `Fact.diagram`, brut; și tipurile pe care versiunea asta nu le știe. */
    val diagramJson: String? = null,
    /** `Fact.hide`, ca listă JSON; `null` când faptul nu acoperă nimic. */
    val hideJson: String? = null,
)

/** `payloadJson` = `Question` codificată cu discriminatorul `type`. */
@Entity(tableName = "questions", indices = [Index("topicId")])
data class QuestionEntity(
    @PrimaryKey val id: String,
    val topicId: String,
    val type: String,
    val payloadJson: String,
    val active: Boolean,
)

@Serializable
@Entity(tableName = "srs_state")
data class SrsStateEntity(
    @PrimaryKey val itemId: String,
    val intervalDays: Double,
    val ease: Double,
    val dueAt: Instant,
    val reps: Int,
    val lapses: Int,
    val lastReviewedAt: Instant?,
)

fun SrsState.toEntity() = SrsStateEntity(itemId, intervalDays, ease, dueAt, reps, lapses, lastReviewedAt)
fun SrsStateEntity.toState() = SrsState(itemId, intervalDays, ease, dueAt, reps, lapses, lastReviewedAt)

@Serializable
@Entity(tableName = "review_log", indices = [Index("at"), Index("itemId")])
data class ReviewLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val itemId: String,
    val topicId: String,
    val at: Instant,
    val grade: Grade,
    val latencyMs: Long?,
)

@Serializable
@Entity(tableName = "flags")
data class FlagEntity(@PrimaryKey val itemId: String, val at: Instant, val note: String?)

/** Pentru backup: momentele se scriu în milisecunde, ca în baza de date. */
object InstantMillisSerializer : KSerializer<Instant> {
    override val descriptor = PrimitiveSerialDescriptor("InstantMillis", PrimitiveKind.LONG)
    override fun serialize(encoder: Encoder, value: Instant) = encoder.encodeLong(value.toEpochMilli())
    override fun deserialize(decoder: Decoder): Instant = Instant.ofEpochMilli(decoder.decodeLong())
}

/** `course.html` al topicului; separat de `topics`, ca listele de topicuri să nu-l încarce. */
@Entity(tableName = "courses")
data class CourseEntity(@PrimaryKey val topicId: String, val html: String)
