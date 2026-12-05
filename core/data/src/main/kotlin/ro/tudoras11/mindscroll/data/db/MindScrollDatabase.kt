package ro.tudoras11.mindscroll.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

// Orice schimbare de schemă: version + 1, Migration și test MigrationTestHelper. Fără migrații distructive.
@Database(
    entities = [
        DomainEntity::class, TopicEntity::class, FactEntity::class, QuestionEntity::class,
        SrsStateEntity::class, ReviewLogEntity::class, FlagEntity::class, CourseEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class MindScrollDatabase : RoomDatabase() {
    abstract fun contentDao(): ContentDao
    abstract fun srsDao(): SrsDao
    abstract fun reviewLogDao(): ReviewLogDao
    abstract fun flagDao(): FlagDao

    companion object { const val NAME = "mindscroll.db" }
}
