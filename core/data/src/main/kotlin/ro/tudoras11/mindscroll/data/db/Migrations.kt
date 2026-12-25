package ro.tudoras11.mindscroll.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `courses` (`topicId` TEXT NOT NULL, `html` TEXT NOT NULL, PRIMARY KEY(`topicId`))")
        // v1 a ignorat `course` dar a salvat hash-ul: fără asta, cursurile deja publicate n-ar mai fi aduse.
        // Progresul e legat de id-ul cardului, deci reimportul nu-l atinge.
        db.execSQL("UPDATE topics SET hash = ''")
    }
}

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `facts` ADD COLUMN `diagramJson` TEXT")
        // Ca la v2: schemele sincronizate de aplicația veche au fost ignorate, deci topicurile se aduc din nou.
        db.execSQL("UPDATE topics SET hash = ''")
    }
}

val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `facts` ADD COLUMN `hideJson` TEXT")
        // Ca la v2 și v3: `hide` sincronizat de aplicația veche a fost ignorat, deci topicurile se aduc din nou.
        db.execSQL("UPDATE topics SET hash = ''")
    }
}
