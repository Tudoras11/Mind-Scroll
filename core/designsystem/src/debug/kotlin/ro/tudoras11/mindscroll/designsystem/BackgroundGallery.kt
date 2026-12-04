package ro.tudoras11.mindscroll.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ro.tudoras11.mindscroll.model.BACKGROUND_KEYS
import ro.tudoras11.mindscroll.model.BackgroundSpec

/** Doar în debug: toate cele 14 fundaluri, pentru verificare vizuală. */
@Preview(heightDp = 2400)
@Composable
fun BackgroundGallery() {
    Column(Modifier.verticalScroll(rememberScrollState())) {
        BACKGROUND_KEYS.sorted().forEach { key ->
            Box(Modifier.fillMaxWidth().height(160.dp)) {
                AnimatedBackground(BackgroundSpec(key), DefaultTopicTheme.colors, MotionIntensity.FULL, Modifier.fillMaxWidth().height(160.dp))
                Text(key, color = DefaultTopicTheme.colors.onBackground, modifier = Modifier.padding(8.dp))
            }
        }
    }
}
