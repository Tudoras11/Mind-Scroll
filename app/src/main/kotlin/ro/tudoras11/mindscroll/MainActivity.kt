package ro.tudoras11.mindscroll

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dagger.hilt.android.AndroidEntryPoint
import ro.tudoras11.mindscroll.feature.feed.FeedScreen

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Task 17 pune aici navigația (Feed · Quiz · Topicuri · Statistici · Setări).
        setContent { FeedScreen(onOpenSelector = {}) }
    }
}
