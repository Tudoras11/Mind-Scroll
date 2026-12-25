package ro.tudoras11.mindscroll.data.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import ro.tudoras11.mindscroll.data.TopicImporter
import ro.tudoras11.mindscroll.data.db.MIGRATION_1_2
import ro.tudoras11.mindscroll.data.db.MIGRATION_2_3
import ro.tudoras11.mindscroll.data.db.MIGRATION_3_4
import ro.tudoras11.mindscroll.data.db.MindScrollDatabase
import ro.tudoras11.mindscroll.srs.Scheduler
import ro.tudoras11.mindscroll.srs.Sm2Scheduler
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DataModule {
    @Provides @Singleton
    fun database(@ApplicationContext context: Context): MindScrollDatabase =
        Room.databaseBuilder(context, MindScrollDatabase::class.java, MindScrollDatabase.NAME)
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
            .build()

    /** Un singur DataStore de preferințe pentru toată aplicația (selecție, sync, setări). */
    @Provides @Singleton
    fun preferences(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("settings") }

    @Provides fun contentDao(db: MindScrollDatabase) = db.contentDao()
    @Provides fun srsDao(db: MindScrollDatabase) = db.srsDao()
    @Provides fun reviewLogDao(db: MindScrollDatabase) = db.reviewLogDao()
    @Provides fun flagDao(db: MindScrollDatabase) = db.flagDao()
    @Provides fun scheduler(): Scheduler = Sm2Scheduler()
    @Provides @Singleton fun topicImporter(db: MindScrollDatabase) = TopicImporter(db)
}
