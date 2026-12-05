package ro.tudoras11.mindscroll.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.Instant

data class ActiveItems(val facts: List<FactEntity>, val questions: List<QuestionEntity>)

@Dao
interface ContentDao {
    @Upsert suspend fun upsertDomains(domains: List<DomainEntity>)
    @Upsert suspend fun upsertTopic(topic: TopicEntity)
    @Upsert suspend fun upsertFacts(facts: List<FactEntity>)
    @Upsert suspend fun upsertQuestions(questions: List<QuestionEntity>)

    @Query("UPDATE facts SET active = 0 WHERE topicId = :topicId AND id NOT IN (:keep)")
    suspend fun deactivateFactsExcept(topicId: String, keep: List<String>)

    @Query("UPDATE questions SET active = 0 WHERE topicId = :topicId AND id NOT IN (:keep)")
    suspend fun deactivateQuestionsExcept(topicId: String, keep: List<String>)

    @Query("SELECT * FROM domains ORDER BY `order`")
    fun domains(): Flow<List<DomainEntity>>

    @Query("SELECT * FROM topics ORDER BY `order`")
    fun topics(): Flow<List<TopicEntity>>

    @Query("SELECT * FROM facts WHERE id = :id")
    suspend fun fact(id: String): FactEntity?

    @Query("SELECT * FROM questions WHERE id = :id")
    suspend fun question(id: String): QuestionEntity?

    @Query("SELECT * FROM facts WHERE active = 1 AND topicId IN (:topicIds)")
    fun activeFacts(topicIds: Set<String>): Flow<List<FactEntity>>

    @Query("SELECT * FROM questions WHERE active = 1 AND topicId IN (:topicIds)")
    fun activeQuestions(topicIds: Set<String>): Flow<List<QuestionEntity>>

    @Upsert suspend fun upsertCourse(course: CourseEntity)

    @Query("DELETE FROM courses WHERE topicId = :topicId")
    suspend fun deleteCourse(topicId: String)

    @Query("SELECT html FROM courses WHERE topicId = :topicId")
    suspend fun course(topicId: String): String?

    @Query("SELECT topicId FROM courses ORDER BY topicId")
    fun courseTopicIds(): Flow<List<String>>

    fun activeItemsForTopics(topicIds: Set<String>): Flow<ActiveItems> =
        combine(activeFacts(topicIds), activeQuestions(topicIds), ::ActiveItems)
}

@Dao
interface SrsDao {
    @Query("SELECT * FROM srs_state WHERE itemId IN (:ids)")
    suspend fun get(ids: Collection<String>): List<SrsStateEntity>

    @Upsert suspend fun upsert(state: SrsStateEntity)

    @Query("SELECT * FROM srs_state")
    fun observeAll(): Flow<List<SrsStateEntity>>

    @Insert suspend fun insertAll(states: List<SrsStateEntity>)

    @Query("DELETE FROM srs_state")
    suspend fun clear()
}

@Dao
interface ReviewLogDao {
    @Insert suspend fun insert(entry: ReviewLogEntity)

    @Query("SELECT * FROM review_log WHERE at >= :from AND at < :to ORDER BY at")
    fun between(from: Instant, to: Instant): Flow<List<ReviewLogEntity>>

    @Query("SELECT * FROM review_log ORDER BY at")
    fun all(): Flow<List<ReviewLogEntity>>

    @Insert suspend fun insertAll(entries: List<ReviewLogEntity>)

    @Query("DELETE FROM review_log")
    suspend fun clear()
}

@Dao
interface FlagDao {
    @Upsert suspend fun upsert(flag: FlagEntity)

    @Query("DELETE FROM flags WHERE itemId = :itemId")
    suspend fun delete(itemId: String)

    @Query("SELECT * FROM flags ORDER BY at DESC")
    fun all(): Flow<List<FlagEntity>>

    @Insert suspend fun insertAll(flags: List<FlagEntity>)

    @Query("DELETE FROM flags")
    suspend fun clear()
}
