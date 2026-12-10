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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.collectLatest
import ro.tudoras11.mindscroll.designsystem.MotionIntensity
import ro.tudoras11.mindscroll.designsystem.diagram.TopicDiagram
import ro.tudoras11.mindscroll.model.Fact
import ro.tudoras11.mindscroll.model.parseDiagram
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FactCard(
    fact: Fact,
    topic: TopicUi?,
    onKnew: () -> Unit,
    onNew: () -> Unit,
    onLongPress: () -> Unit,
    active: Boolean,
    intensity: MotionIntensity,
    modifier: Modifier = Modifier,
) {
    var showDetail by rememberSaveable(fact.id) { mutableStateOf(false) }
    // `null` și la un tip pe care versiunea asta nu-l știe: rămâne textul.
    val diagram = remember(fact.diagram) { parseDiagram(fact.diagram) }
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
            ScrollableIfNeeded(
                detailOpen = showDetail,
                animateScroll = intensity != MotionIntensity.OFF,
                top = { TopicLabel(topic) },
                bottom = {
                    if (fact.detail != null && !showDetail) {
                        Text(stringResource(R.string.tap_for_detail), style = MaterialTheme.typography.labelMedium, color = colors.onSurface.copy(alpha = 0.6f))
                    }
                },
            ) { detailModifier ->
                if (diagram != null) TopicDiagram(diagram, active, intensity, Modifier.padding(vertical = 20.dp))
                Text(
                    fact.text,
                    // Sub o schemă textul e puțin mai mic, ca ambele să încapă pe un telefon obișnuit.
                    style = if (diagram != null) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall,
                    fontStyle = if (fact.quote) FontStyle.Italic else null,
                    color = colors.onSurface,
                )
                AnimatedVisibility(showDetail && fact.detail != null, detailModifier) {
                    Text(
                        fact.detail.orEmpty(),
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.onSurface.copy(alpha = 0.8f),
                        modifier = Modifier.padding(top = 16.dp),
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PressableButton(stringResource(R.string.knew), onKnew, filled = false, Modifier.weight(1f))
            PressableButton(stringResource(R.string.new_for_me), onNew, filled = true, Modifier.weight(1f))
        }
    }
}

/**
 * Conținutul stă centrat între [top] și [bottom], iar când nu încape (ecran mic, font mare, detaliu deschis) se derulează.
 * Cât încape, derularea e oprită și gesturile ajung direct la feed.
 */
@Composable
private fun ScrollableIfNeeded(
    detailOpen: Boolean,
    animateScroll: Boolean,
    top: @Composable () -> Unit,
    bottom: @Composable () -> Unit,
    content: @Composable ColumnScope.(detailModifier: Modifier) -> Unit,
) {
    val scroll = rememberScrollState()
    val scrollable by remember { derivedStateOf { scroll.maxValue in 1 until Int.MAX_VALUE } }
    var middleTop by remember { mutableIntStateOf(0) }
    var detailTop by remember { mutableIntStateOf(0) }
    LaunchedEffect(detailOpen) {
        // Detaliul se poate deschide sub marginea cardului: cardul îl urmează cât crește, fără să treacă de începutul lui.
        if (detailOpen) snapshotFlow { minOf(scroll.maxValue, middleTop + detailTop) }.collectLatest { target ->
            if (target > scroll.value && scrollable) if (animateScroll) scroll.animateScrollTo(target) else scroll.scrollTo(target)
        }
    }
    BoxWithConstraints {
        Column(
            Modifier.verticalScroll(scroll, enabled = scrollable).heightIn(min = maxHeight).fillMaxWidth().padding(24.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Box { top() }
            Column(Modifier.onPlaced { middleTop = it.positionInParent().y.roundToInt() }) {
                content(Modifier.onPlaced { detailTop = it.positionInParent().y.roundToInt() })
            }
            Box { bottom() }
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
