package ro.tudoras11.mindscroll.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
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

@Entity(tableName = "review_log", indices = [Index("at"), Index("itemId")])
data class ReviewLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val itemId: String,
    val topicId: String,
    val at: Instant,
    val grade: Grade,
    val latencyMs: Long?,
)

@Entity(tableName = "flags")
data class FlagEntity(@PrimaryKey val itemId: String, val at: Instant, val note: String?)
