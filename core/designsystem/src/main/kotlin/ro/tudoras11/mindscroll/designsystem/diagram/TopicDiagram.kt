package ro.tudoras11.mindscroll.designsystem.diagram

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import ro.tudoras11.mindscroll.designsystem.MotionIntensity
import ro.tudoras11.mindscroll.designsystem.R
import ro.tudoras11.mindscroll.model.Diagram
import ro.tudoras11.mindscroll.model.NetworkLink
import kotlin.math.ceil

private const val FULL_MS = 1_100
private const val REDUCED_MS = 200

/** Un schimb de mesaje se citește pe rând, deci are nevoie de timp pentru fiecare. */
private const val MESSAGE_MS = 700

/** Pachetul parcurge drumul de câteva ori, apoi schema stă pe loc: nu se bate cu fundalul animat. */
private const val HOP_MS = 700
internal const val PACKET_PASSES = 4

/** Schema unui fapt. Animația pornește când [active] devine adevărat și reia la fiecare revenire; apoi schema stă pe loc. */
@Composable
fun TopicDiagram(diagram: Diagram, active: Boolean, intensity: MotionIntensity, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val style = MaterialTheme.typography.bodyMedium
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer(cacheSize = 0) // rezultatele rămân în așezare
    val description = diagramDescription(diagram)
    val progress = rememberDiagramProgress(diagram, active, intensity, buildMs(diagram))
    val flow = rememberPacketFlow(diagram, active, intensity)
    val fade = intensity == MotionIntensity.REDUCED
    // Așezarea se face la măsurare, când se știe lățimea, și se refolosește la desenare.
    val cache = remember(diagram, measurer, style, density) {
        LayoutCache { width -> layoutDiagram(diagram, measurer, style, width, density) }
    }
    Layout(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = description }
            .graphicsLayer { alpha = if (fade) progress.value else 1f }
            .drawBehind { cache.layout?.let { drawDiagram(it, if (fade) 1f else progress.value, colors, flow.value) } },
    ) { _, constraints ->
        val size = cache.forWidth(constraints.maxWidth).size
        layout(constraints.maxWidth, ceil(size.height).toInt().coerceIn(constraints.minHeight, constraints.maxHeight)) {}
    }
}

private class LayoutCache(private val compute: (Float) -> DiagramLayout) {
    var layout: DiagramLayout? = null
        private set
    private var width = -1

    fun forWidth(w: Int): DiagramLayout = layout?.takeIf { width == w } ?: compute(w.toFloat()).also {
        layout = it
        width = w
    }
}

private fun buildMs(d: Diagram) = if (d is Diagram.Sequence) MESSAGE_MS * (d.items.size + 1) else FULL_MS

/** Poziția pachetului, 0..1 pe drum; negativ cât nu circulă nimic. Doar cu animații complete, după ce schema s-a desenat. */
@Composable
internal fun rememberPacketFlow(diagram: Diagram, active: Boolean, intensity: MotionIntensity): State<Float> {
    val flow = remember(diagram) { Animatable(-1f) }
    LaunchedEffect(diagram, active, intensity) {
        flow.snapTo(-1f)
        val hops = (diagram as? Diagram.Network)?.path?.let { it.size - 1 } ?: 0
        if (!active || intensity != MotionIntensity.FULL || hops < 1) return@LaunchedEffect
        delay(buildMs(diagram).toLong())
        repeat(PACKET_PASSES) {
            flow.snapTo(0f)
            flow.animateTo(1f, tween(hops * HOP_MS, easing = LinearEasing))
        }
        flow.snapTo(-1f)
    }
    return flow.asState()
}

/** 0..1. La plecarea de pe card valoarea rămâne cum e: schema nu se golește cât încă se vede. */
@Composable
internal fun rememberDiagramProgress(key: Any, active: Boolean, intensity: MotionIntensity, fullMs: Int = FULL_MS): State<Float> {
    val progress = remember(key) { Animatable(if (intensity == MotionIntensity.OFF) 1f else 0f) }
    LaunchedEffect(key, active, intensity) {
        when {
            intensity == MotionIntensity.OFF -> progress.snapTo(1f)
            active -> {
                progress.snapTo(0f)
                // Liniar: decelerarea o face fiecare parte, în partProgress.
                progress.animateTo(1f, tween(if (intensity == MotionIntensity.FULL) fullMs else REDUCED_MS, easing = LinearEasing))
            }
        }
    }
    return progress.asState()
}

/** Progresul unei părți, 0..1: elementele pornesc pe rând, se suprapun puțin și încetinesc la final. */
internal fun partProgress(step: Int, steps: Int, progress: Float): Float {
    val span = 1.8f / (steps + 0.8f) // fiecare element pornește înainte să se termine precedentul
    val start = if (steps <= 1) 0f else (1f - span) * step / (steps - 1)
    if (progress >= 1f) return 1f
    val t = ((progress - start) / span).coerceIn(0f, 1f)
    val rest = 1f - t
    return 1f - rest * rest * rest
}

internal fun DrawScope.drawDiagram(layout: DiagramLayout, progress: Float, colors: ColorScheme, flow: Float = -1f) {
    val outline = Stroke(1.5.dp.toPx())
    val corner = CornerRadius(12.dp.toPx())
    val thin = 2.dp.toPx()
    val rise = 8.dp.toPx()
    // Opacă: segmentele se suprapun la capete și s-ar vedea mai închise acolo.
    val lineColor = lerp(colors.surface, colors.onSurface, 0.55f)
    for (part in layout.parts) {
        val p = partProgress(part.step, layout.steps, progress)
        if (p <= 0f) continue
        val shift = Offset(0f, rise * (1f - p))
        when (part) {
            is DiagramPart.Text -> drawText(part.layout, colors.onSurface, part.topLeft + shift, alpha = p)
            is DiagramPart.Box -> {
                val fill = if (part.highlight) colors.primary.copy(alpha = 0.2f) else colors.onSurface.copy(alpha = 0.06f)
                val edge = if (part.highlight) colors.primary else colors.onSurface.copy(alpha = 0.25f)
                drawRoundRect(fill, part.rect.topLeft + shift, part.rect.size, corner, alpha = p)
                drawRoundRect(edge, part.rect.topLeft + shift, part.rect.size, corner, outline, alpha = p)
            }
            is DiagramPart.Bar -> {
                val color = if (part.strong) colors.primary else colors.onSurface.copy(alpha = 0.3f)
                drawRoundRect(color, part.rect.topLeft, Size(part.rect.width * p, part.rect.height), CornerRadius(4.dp.toPx()))
            }
            is DiagramPart.Dot -> drawCircle(if (part.highlight) colors.primary else lineColor, part.radius * p, part.center)
            is DiagramPart.Line -> when (part.tone) {
                Tone.NORMAL -> drawPartialLine(part, p, lineColor, thin)
                Tone.STRONG -> drawPartialLine(part, p, colors.primary, thin * 1.5f)
                Tone.FAINT -> drawPartialLine(part, p, lerp(colors.surface, colors.onSurface, 0.25f), thin)
                Tone.BLOCKED -> drawBlockedLine(part, p, lineColor, colors.error, thin)
            }
            is DiagramPart.Mover -> if (flow in 0f..1f) {
                val at = flow * part.hops.size
                val hop = at.toInt().coerceAtMost(part.hops.lastIndex)
                val (from, to) = part.hops[hop]
                val center = from + (to - from) * FastOutSlowInEasing.transform(at - hop)
                drawCircle(colors.primary.copy(alpha = 0.3f), 9.dp.toPx(), center)
                drawCircle(colors.primary, 5.dp.toPx(), center)
            }
        }
    }
}

/** Linie întreruptă; ✕-ul apare odată cu ultima bucată. */
private fun DrawScope.drawBlockedLine(line: DiagramPart.Line, fraction: Float, color: Color, cross: Color, width: Float) {
    val from = line.points.first()
    val delta = line.points.last() - from
    val dash = 5.dp.toPx()
    val direction = delta / line.length.coerceAtLeast(1f)
    var at = 0f
    while (at < line.length * fraction) {
        drawLine(color, from + direction * at, from + direction * minOf(at + dash, line.length * fraction), width, StrokeCap.Round)
        at += 2 * dash
    }
    val center = from + delta / 2f
    val arm = 5.dp.toPx() * fraction
    drawLine(cross, center + Offset(-arm, -arm), center + Offset(arm, arm), width * 1.5f, StrokeCap.Round)
    drawLine(cross, center + Offset(-arm, arm), center + Offset(arm, -arm), width * 1.5f, StrokeCap.Round)
}

/** Primii [fraction] din linie; vârful săgeții merge cu capătul. */
private fun DrawScope.drawPartialLine(line: DiagramPart.Line, fraction: Float, color: Color, width: Float) {
    var left = line.length * fraction
    var tip = line.points.first()
    var direction = Offset.Zero
    for (i in 1 until line.points.size) {
        val from = line.points[i - 1]
        val delta = line.points[i] - from
        val length = delta.getDistance()
        if (length == 0f) continue
        if (left <= 0f) break
        direction = delta / length
        tip = from + direction * minOf(left, length)
        drawLine(color, from, tip, width, StrokeCap.Round)
        left -= length
    }
    if (line.arrow && direction != Offset.Zero) {
        val back = direction * (-5.dp.toPx())
        val side = Offset(-back.y, back.x) * 0.8f
        drawLine(color, tip, tip + back + side, width, StrokeCap.Round)
        drawLine(color, tip, tip + back - side, width, StrokeCap.Round)
    }
}

/** Schema în cuvinte, pentru TalkBack. */
@Composable
fun diagramDescription(diagram: Diagram): String = when (diagram) {
    is Diagram.Steps -> stringResource(R.string.diagram_steps, diagram.items.joinToString("; ") { it.label })
    is Diagram.Timeline -> stringResource(R.string.diagram_timeline, diagram.items.joinToString("; ") { "${it.at}, ${it.label}" })
    is Diagram.Bars -> stringResource(R.string.diagram_bars, diagram.items.joinToString("; ") { "${it.label}, ${it.display}" })
    is Diagram.Cycle -> stringResource(R.string.diagram_cycle, diagram.items.joinToString("; ") { it.label })
    is Diagram.Layers -> stringResource(R.string.diagram_layers, diagram.items.joinToString("; ") { it.label })
    is Diagram.Tree -> stringResource(R.string.diagram_tree, diagram.root, diagram.items.joinToString("; ") { it.label })
    is Diagram.Number -> "${diagram.value}, ${diagram.caption}"
    is Diagram.Network -> {
        fun link(l: NetworkLink) = "${diagram.nodes[l.from].label} – ${diagram.nodes[l.to].label}"
        listOfNotNull(
            stringResource(R.string.diagram_network, diagram.links.filter { !it.blocked }.joinToString("; ", transform = ::link)),
            diagram.links.filter { it.blocked }.takeIf { it.isNotEmpty() }
                ?.let { stringResource(R.string.diagram_network_blocked, it.joinToString("; ", transform = ::link)) },
            diagram.path.takeIf { it.isNotEmpty() }
                ?.let { p -> stringResource(R.string.diagram_network_path, p.joinToString(", ") { diagram.nodes[it].label }) },
        ).joinToString(". ")
    }
    is Diagram.Sequence -> stringResource(
        R.string.diagram_sequence, diagram.items.joinToString("; ") { "${diagram.actors[it.from]} către ${diagram.actors[it.to]}, ${it.label}" },
    )
    is Diagram.Packet -> stringResource(R.string.diagram_packet, diagram.items.joinToString("; ") { "${it.label}, ${it.display}" })
    is Diagram.Compare -> stringResource(
        R.string.diagram_compare, diagram.left, diagram.right, diagram.items.joinToString("; ") { "${it.label}: ${it.left}, ${it.right}" },
    )
}
