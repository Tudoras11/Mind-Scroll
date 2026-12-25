package ro.tudoras11.mindscroll

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import ro.tudoras11.mindscroll.data.SettingsRepository
import ro.tudoras11.mindscroll.sync.ReminderScheduler
import ro.tudoras11.mindscroll.sync.SyncScheduler
import javax.inject.Inject

@HiltAndroidApp
class MindScrollApp : Application() {
    @Inject lateinit var settings: SettingsRepository

    override fun onCreate() {
        super.onCreate()
        SyncScheduler.schedule(this)
        CoroutineScope(Dispatchers.Default).launch { ReminderScheduler.ensure(this@MindScrollApp, settings.settings.first()) }
    }
}
