package ro.tudoras11.mindscroll.data.di

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import ro.tudoras11.mindscroll.data.TopicImporter
import ro.tudoras11.mindscroll.data.db.MindScrollDatabase
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DataModule {
    @Provides @Singleton
    fun database(@ApplicationContext context: Context): MindScrollDatabase =
        Room.databaseBuilder(context, MindScrollDatabase::class.java, MindScrollDatabase.NAME).build()

    @Provides fun contentDao(db: MindScrollDatabase) = db.contentDao()
    @Provides fun srsDao(db: MindScrollDatabase) = db.srsDao()
    @Provides fun reviewLogDao(db: MindScrollDatabase) = db.reviewLogDao()
    @Provides fun flagDao(db: MindScrollDatabase) = db.flagDao()
    @Provides @Singleton fun topicImporter(db: MindScrollDatabase) = TopicImporter(db)
}
