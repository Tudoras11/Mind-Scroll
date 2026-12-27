package ro.tudoras11.mindscroll

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import dagger.hilt.android.AndroidEntryPoint
import ro.tudoras11.mindscroll.data.Settings
import ro.tudoras11.mindscroll.data.SettingsRepository
import ro.tudoras11.mindscroll.designsystem.LocalHapticsEnabled
import ro.tudoras11.mindscroll.designsystem.LocalMotionSetting
import ro.tudoras11.mindscroll.sync.SyncScheduler
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var settingsRepository: SettingsRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Nu și la rotire sau la revenirea dintr-o stare salvată.
        if (savedInstanceState == null) SyncScheduler.syncOnOpen(this)
        setContent {
            val settings by settingsRepository.settings.collectAsState(Settings())
            CompositionLocalProvider(LocalMotionSetting provides settings.motion, LocalHapticsEnabled provides settings.haptics) {
                MindScrollNavHost()
            }
        }
    }
}
