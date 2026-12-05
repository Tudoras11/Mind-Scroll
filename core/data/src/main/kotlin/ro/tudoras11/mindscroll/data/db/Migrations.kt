package ro.tudoras11.mindscroll.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `courses` (`topicId` TEXT NOT NULL, `html` TEXT NOT NULL, PRIMARY KEY(`topicId`))")
    }
}
