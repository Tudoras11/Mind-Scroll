package ro.tudoras11.mindscroll.feature.quiz

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ro.tudoras11.mindscroll.designsystem.MindMotion
import ro.tudoras11.mindscroll.designsystem.MotionIntensity
import ro.tudoras11.mindscroll.model.AnswerChecker
import ro.tudoras11.mindscroll.model.Question
import kotlin.math.roundToInt

private val RowHeight = 56.dp
private val RowGap = 8.dp

/** Permutare a lui 0 until n, diferită de ordinea corectă (când n ≥ 2). */
internal fun shuffledIndices(n: Int): List<Int> {
    val correct = List(n) { it }
    if (n < 2) return correct
    while (true) correct.shuffled().let { if (it != correct) return it }
}

internal fun <T> List<T>.move(from: Int, to: Int): List<T> = toMutableList().apply { add(to, removeAt(from)) }

/** Drag după long-press (sau acțiunile de accesibilitate); „Verifică” marchează rândurile ✓/✗ și apoi le așază în ordinea corectă. */
@Composable
internal fun OrderContent(q: Question.Order, intensity: MotionIntensity, exam: Boolean = false, report: (Boolean) -> Unit) {
    // order[poziție] = indexul elementului în q.items
    var order by rememberSaveable(q.id) { mutableStateOf(shuffledIndices(q.items.size)) }
    var marks by rememberSaveable(q.id) { mutableStateOf<Map<Int, Boolean>?>(null) }
    var dragging by remember(q.id) { mutableStateOf<Int?>(null) }
    var settling by remember(q.id) { mutableStateOf<Int?>(null) }
    var dragOffset by remember(q.id) { mutableFloatStateOf(0f) }
    var settleJob by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()
    val stepPx = with(LocalDensity.current) { (RowHeight + RowGap).toPx() }
    val n = q.items.size

    LaunchedEffect(marks) {
        if (marks?.values?.all { it } == false) {
            delay(700)
            order = q.items.indices.toList()
        }
    }

    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    val up = stringResource(R.string.move_up)
    val down = stringResource(R.string.move_down)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (marks == null) {
            Text(stringResource(R.string.drag_hint), style = MaterialTheme.typography.bodyMedium, color = colors.onSurface.copy(alpha = 0.7f))
        }
        Box(Modifier.fillMaxWidth().height(RowHeight * n + RowGap * (n - 1))) {
            q.items.forEachIndexed { item, text ->
                key(item) {
                    val pos = order.indexOf(item)
                    val isDragged = dragging == item
                    val y = animateFloatAsState(
                        pos * stepPx,
                        if (isDragged || intensity == MotionIntensity.OFF) snap() else MindMotion.cardSpring,
                        label = "orderRow",
                    )
                    val mark = marks?.get(item)
                    val editable = marks == null
                    Row(
                        Modifier
                            .zIndex(if (isDragged) 1f else 0f)
                            .graphicsLayer {
                                translationY = y.value + if (settling == item) dragOffset else 0f
                                val s = if (isDragged) 1.03f else 1f
                                scaleX = s
                                scaleY = s
                            }
                            .fillMaxWidth()
                            .height(RowHeight)
                            .clip(shape)
                            .background(
                                when (mark) {
                                    true -> colors.primary.copy(alpha = 0.25f)
                                    false -> colors.error.copy(alpha = 0.25f)
                                    null -> colors.onSurface.copy(alpha = if (isDragged) 0.18f else 0.08f)
                                },
                            )
                            .semantics {
                                if (editable) {
                                    customActions = listOf(
                                        CustomAccessibilityAction(up) { (pos > 0).also { if (it) order = order.move(pos, pos - 1) } },
                                        CustomAccessibilityAction(down) { (pos < n - 1).also { if (it) order = order.move(pos, pos + 1) } },
                                    )
                                }
                            }
                            .then(
                                if (!editable) {
                                    Modifier
                                } else {
                                    Modifier.pointerInput(item) {
                                        val release = {
                                            dragging = null
                                            settleJob = scope.launch {
                                                animate(dragOffset, 0f, animationSpec = MindMotion.cardSpring) { v, _ -> dragOffset = v }
                                            }
                                        }
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = {
                                                settleJob?.cancel()
                                                dragOffset = 0f
                                                settling = item
                                                dragging = item
                                            },
                                            onDragEnd = release,
                                            onDragCancel = release,
                                        ) { change, amount ->
                                            change.consume()
                                            dragOffset += amount.y
                                            val from = order.indexOf(item)
                                            val to = (from + (dragOffset / stepPx).roundToInt()).coerceIn(0, n - 1)
                                            if (to != from) {
                                                order = order.move(from, to)
                                                dragOffset -= (to - from) * stepPx
                                            }
                                        }
                                    }
                                },
                            )
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (editable) Text("≡  ", color = colors.onSurface.copy(alpha = 0.5f))
                        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = colors.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (mark != null) Text(if (mark) "✓" else "✗", style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                    }
                }
            }
        }
        if (marks == null) {
            Button({
                val r = AnswerChecker.checkOrder(order.map { q.items[it] }, q.items)
                if (!exam) marks = order.mapIndexed { p, item -> item to r.perItem[p] }.toMap()
                report(r.correct)
            }) { Text(stringResource(if (exam) R.string.answer else R.string.check)) }
        }
        AnswerFeedback(
            verdict = marks?.let { m -> stringResource(if (m.values.all { it }) R.string.correct else R.string.order_wrong) },
            correct = marks?.values?.all { it } == true,
            explanation = q.explanation,
        )
    }
}
