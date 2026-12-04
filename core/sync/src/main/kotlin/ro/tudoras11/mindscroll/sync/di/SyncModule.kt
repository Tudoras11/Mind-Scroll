package ro.tudoras11.mindscroll.sync.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import ro.tudoras11.mindscroll.data.TopicImporter
import ro.tudoras11.mindscroll.data.db.ContentDao
import ro.tudoras11.mindscroll.sync.SeedLoader
import java.time.Clock
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object SyncModule {
    @Provides @Singleton fun okHttp() = OkHttpClient()

    @Provides @Singleton
    fun syncStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("sync") }

    @Provides fun clock(): Clock = Clock.systemUTC()

    @Provides
    fun seedLoader(@ApplicationContext context: Context, importer: TopicImporter, dao: ContentDao) =
        SeedLoader({ path -> context.assets.open(path).bufferedReader().use { it.readText() } }, importer, dao)
}
