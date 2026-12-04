package ro.tudoras11.mindscroll.feature.feed

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import ro.tudoras11.mindscroll.model.Fact

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FactCard(
    fact: Fact,
    topic: TopicUi?,
    onKnew: () -> Unit,
    onNew: () -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showDetail by rememberSaveable(fact.id) { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Column(modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp)) {
        CardSurface(
            Modifier.weight(1f).combinedClickable(
                onClickLabel = stringResource(R.string.show_detail),
                onLongClickLabel = stringResource(R.string.flag_card),
                onLongClick = onLongPress,
                onClick = { showDetail = !showDetail },
            ),
        ) {
            Column(Modifier.padding(24.dp)) {
                TopicLabel(topic)
                Spacer(Modifier.weight(1f))
                Text(
                    fact.text,
                    style = MaterialTheme.typography.headlineSmall,
                    fontStyle = if (fact.quote) FontStyle.Italic else null,
                    color = colors.onSurface,
                )
                AnimatedVisibility(showDetail && fact.detail != null) {
                    Text(
                        fact.detail.orEmpty(),
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.onSurface.copy(alpha = 0.8f),
                        modifier = Modifier.padding(top = 16.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                if (fact.detail != null && !showDetail) {
                    Text(stringResource(R.string.tap_for_detail), style = MaterialTheme.typography.labelMedium, color = colors.onSurface.copy(alpha = 0.6f))
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PressableButton(stringResource(R.string.knew), onKnew, filled = false, Modifier.weight(1f))
            PressableButton(stringResource(R.string.new_for_me), onNew, filled = true, Modifier.weight(1f))
        }
    }
}

@Composable
internal fun CardSurface(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
        shape = RoundedCornerShape(28.dp),
        content = content,
    )
}

@Composable
internal fun TopicLabel(topic: TopicUi?) {
    if (topic != null) {
        Text("${topic.emoji}  ${topic.title}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    }
}

/** Micro-animație la apăsare: se strânge puțin, revine cu spring rapid. */
@Composable
private fun PressableButton(text: String, onClick: () -> Unit, filled: Boolean, modifier: Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale = animateFloatAsState(
        if (pressed) 0.94f else 1f,
        spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessHigh),
        label = "pressScale",
    )
    val m = modifier.graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    }
    if (filled) {
        Button(onClick, m, interactionSource = interaction) { Text(text) }
    } else {
        OutlinedButton(onClick, m, interactionSource = interaction) { Text(text) }
    }
}
