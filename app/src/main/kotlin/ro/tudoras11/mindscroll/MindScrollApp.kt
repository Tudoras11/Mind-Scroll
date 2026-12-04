package ro.tudoras11.mindscroll

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import ro.tudoras11.mindscroll.sync.SyncScheduler

@HiltAndroidApp
class MindScrollApp : Application() {
    override fun onCreate() {
        super.onCreate()
        SyncScheduler.schedule(this)
    }
}
