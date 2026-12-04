package ro.tudoras11.mindscroll.feature.feed

import android.text.format.DateUtils
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import java.time.Instant

@Composable
fun FeedHeader(daily: DailyProgress, combo: Int, lastSyncAt: Instant?, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            CircularProgressIndicator(
                progress = { (daily.done.toFloat() / daily.goal).coerceAtMost(1f) },
                modifier = Modifier.size(40.dp),
                color = colors.primary,
                trackColor = colors.primary.copy(alpha = 0.2f),
                strokeWidth = 4.dp,
            )
            Text("${daily.done}", style = MaterialTheme.typography.labelMedium, color = colors.onBackground)
        }
        Column {
            Text(stringResource(R.string.daily_goal, daily.done, daily.goal), style = MaterialTheme.typography.labelLarge, color = colors.onBackground)
            if (lastSyncAt != null) {
                val ago = DateUtils.getRelativeTimeSpanString(lastSyncAt.toEpochMilli()).toString()
                Text(stringResource(R.string.synced, ago), style = MaterialTheme.typography.labelSmall, color = colors.onBackground.copy(alpha = 0.5f))
            }
        }
        if (daily.streak > 0) Text("🔥 ${daily.streak}", style = MaterialTheme.typography.labelLarge, color = colors.onBackground)
        Spacer(Modifier.weight(1f))
        AnimatedVisibility(combo >= 2, enter = scaleIn(), exit = scaleOut()) {
            Text("×$combo", style = MaterialTheme.typography.titleMedium, color = colors.primary)
        }
    }
}
