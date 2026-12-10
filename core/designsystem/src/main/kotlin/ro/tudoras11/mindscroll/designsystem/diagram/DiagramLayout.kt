package ro.tudoras11.mindscroll.designsystem.diagram

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import ro.tudoras11.mindscroll.model.Diagram
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Așezare pură: aceeași intrare dă aceeași ieșire. Ordinea părților e ordinea desenării, `step` dă ordinea apariției. */
internal class DiagramLayout(val size: Size, val parts: List<DiagramPart>) {
    val steps = (parts.maxOfOrNull { it.step } ?: 0) + 1
}

/** [step] = elementul căruia îi aparține partea; o săgeată apare odată cu elementul spre care duce. */
internal sealed interface DiagramPart {
    val step: Int
    val bounds: Rect

    class Text(override val step: Int, val layout: TextLayoutResult, val topLeft: Offset) : DiagramPart {
        override val bounds = Rect(topLeft, Size(layout.size.width.toFloat(), layout.size.height.toFloat()))
    }

    class Box(override val step: Int, val rect: Rect, val highlight: Boolean) : DiagramPart {
        override val bounds get() = rect
    }

    class Bar(override val step: Int, val rect: Rect, val strong: Boolean) : DiagramPart {
        override val bounds get() = rect
    }

    class Dot(override val step: Int, val center: Offset, val radius: Float, val highlight: Boolean) : DiagramPart {
        override val bounds = Rect(center, radius)
    }

    /** Linie frântă; un arc e eșantionat în [points], ca trasarea parțială să fie la fel pentru toate. */
    class Line(override val step: Int, val points: List<Offset>, val arrow: Boolean) : DiagramPart {
        val length = points.zipWithNext { a, b -> (b - a).getDistance() }.sum()
        override val bounds = Rect(points.minOf { it.x }, points.minOf { it.y }, points.maxOf { it.x }, points.maxOf { it.y })
    }
}

internal fun layoutDiagram(d: Diagram, measurer: TextMeasurer, style: TextStyle, width: Float, density: Density): DiagramLayout =
    DiagramBuilder(measurer, style, width, density).build(d)

private val LABEL_SIZES = listOf(16, 14, 13, 12)
private val NUMBER_SIZES = listOf(64, 56, 48, 40, 32, 24, 18, 14, 12)

private class DiagramBuilder(
    private val measurer: TextMeasurer,
    private val style: TextStyle,
    private val width: Float,
    private val density: Density,
) {
    private val parts = mutableListOf<DiagramPart>()
    private val padX = px(12.dp)
    private val padY = px(8.dp)
    private val arrow = px(22.dp)

    private fun px(dp: Dp) = with(density) { dp.toPx() }

    fun build(d: Diagram): DiagramLayout {
        when (d) {
            is Diagram.Steps -> steps(d.items.map { it.label }, d.highlight)
            is Diagram.Timeline -> timeline(d)
            is Diagram.Bars -> bars(d)
            is Diagram.Cycle -> cycle(d.items.map { it.label }, d.highlight)
            is Diagram.Layers -> column(d.items.map { it.label }, d.highlight, gap = px(4.dp), fill = true)
            is Diagram.Tree -> tree(d)
            is Diagram.Number -> number(d)
        }
        return DiagramLayout(Size(width, parts.maxOf { it.bounds.bottom }), parts)
    }

    // ---- Text

    private fun measure(text: String, sp: Int, maxWidth: Float, align: TextAlign, weight: FontWeight?, maxLines: Int = Int.MAX_VALUE) = measurer.measure(
        text,
        style.merge(TextStyle(fontSize = sp.sp, lineHeight = 1.25.em, textAlign = align, fontWeight = weight, lineBreak = LineBreak.Heading)),
        maxLines = maxLines,
        constraints = Constraints(maxWidth = maxWidth.toInt().coerceAtLeast(1)),
        density = density,
    )

    /**
     * Cea mai mare mărime la care toate textele încap în [maxLines] rânduri fără cuvinte rupte; `null` dacă nici la cea mai mică.
     * Un rând la o mărime puțin mai mică bate două rânduri la mărimea plină.
     */
    private fun fit(
        texts: List<String>, maxWidth: Float, align: TextAlign = TextAlign.Center, weight: FontWeight? = null,
        maxLines: Int = 2, sizes: List<Int> = LABEL_SIZES,
    ): List<TextLayoutResult>? = (sizes.take(2).map { it to 1 } + sizes.map { it to maxLines }).firstNotNullOfOrNull { (sp, lines) ->
        texts.map { measure(it, sp, maxWidth, align, weight, lines) }
            .takeIf { all -> all.all { !it.hasVisualOverflow && it.multiParagraph.minIntrinsicWidth <= maxWidth } }
    }

    /** Ca [fit]; la font de sistem foarte mare textul primește câte rânduri îi trebuie, ca să nu fie tăiat. */
    private fun fitOrWrap(
        texts: List<String>, maxWidth: Float, align: TextAlign = TextAlign.Center, weight: FontWeight? = null,
        maxLines: Int = 2, sizes: List<Int> = LABEL_SIZES,
    ) = fit(texts, maxWidth, align, weight, maxLines, sizes) ?: texts.map { measure(it, sizes.last(), maxWidth, align, weight) }

    private fun text(step: Int, t: TextLayoutResult, x: Float, y: Float) {
        parts += DiagramPart.Text(step, t, Offset(x, y))
    }

    private fun box(step: Int, rect: Rect, t: TextLayoutResult, highlight: Boolean) {
        parts += DiagramPart.Box(step, rect, highlight)
        text(step, t, rect.center.x - t.size.width / 2f, rect.center.y - t.size.height / 2f)
    }

    private fun line(step: Int, points: List<Offset>, arrow: Boolean = false) {
        parts += DiagramPart.Line(step, points, arrow)
    }

    private fun List<TextLayoutResult>.boxHeight() = maxOf { it.size.height } + 2 * padY

    private fun List<TextLayoutResult>.boxWidth() = maxOf { it.size.width } + 2 * padX

    // ---- Forme

    /** Căsuțe egale una sub alta; cu [arrows], legate prin săgeți. */
    private fun column(
        labels: List<String>, highlight: Int?, gap: Float, arrows: Boolean = false, fill: Boolean = false,
        left: Float = 0f, right: Float = width, top: Float = 0f, firstStep: Int = 0,
    ): List<Rect> {
        val texts = fitOrWrap(labels, right - left - 2 * padX)
        val w = if (fill) right - left else texts.boxWidth().coerceIn((right - left) * 0.6f, right - left)
        val h = texts.boxHeight()
        val x = left + (right - left - w) / 2
        return texts.mapIndexed { i, t ->
            val rect = Rect(Offset(x, top + i * (h + gap)), Size(w, h))
            if (arrows && i > 0) line(i, listOf(Offset(rect.center.x, rect.top - gap + px(3.dp)), Offset(rect.center.x, rect.top - px(3.dp))), arrow = true)
            box(firstStep + i, rect, t, i == highlight)
            rect
        }
    }

    /** Căsuțe egale una lângă alta; `null` dacă etichetele nu încap întregi. */
    private fun row(labels: List<String>, gap: Float, maxLines: Int): Pair<List<TextLayoutResult>, Float>? {
        val w = (width - gap * (labels.size - 1)) / labels.size
        val texts = fit(labels, w - padX, maxLines = maxLines) ?: return null
        return texts to w
    }

    private fun steps(labels: List<String>, highlight: Int?) {
        val (texts, w) = row(labels, arrow, maxLines = if (labels.size <= 3) 2 else 1)
            ?: return column(labels, highlight, arrow, arrows = true).let {}
        val h = texts.boxHeight() + padY
        texts.forEachIndexed { i, t ->
            val rect = Rect(Offset(i * (w + arrow), 0f), Size(w, h))
            if (i > 0) line(i, listOf(Offset(rect.left - arrow + px(3.dp), h / 2), Offset(rect.left - px(3.dp), h / 2)), arrow = true)
            box(i, rect, t, i == highlight)
        }
    }

    private fun timeline(d: Diagram.Timeline) {
        val gutter = px(28.dp)
        val axis = px(10.dp)
        val inner = width - gutter - 2 * padX
        val whens = fitOrWrap(d.items.map { it.at }, inner, TextAlign.Start, FontWeight.Bold, maxLines = 1)
        val whenWidth = whens.maxOf { it.size.width } + padX
        val beside = if (whenWidth <= inner * 0.45f) fit(d.items.map { it.label }, inner - whenWidth, TextAlign.Start) else null
        val labels = beside ?: fitOrWrap(d.items.map { it.label }, inner, TextAlign.Start)

        var top = 0f
        var previous: Offset? = null
        d.items.indices.forEach { i ->
            val at = whens[i]
            val label = labels[i]
            val h = 2 * padY + if (beside != null) maxOf(at.size.height, label.size.height) else at.size.height + label.size.height
            val marked = i == d.highlight
            val dot = Offset(axis, top + padY + at.getLineBottom(0) / 2)
            previous?.let { line(i, listOf(it + Offset(0f, px(9.dp)), dot - Offset(0f, px(9.dp)))) }
            if (marked) parts += DiagramPart.Box(i, Rect(gutter, top, width, top + h), true)
            parts += DiagramPart.Dot(i, dot, px(if (marked) 7.dp else 5.dp), marked)
            // Prima linie a ambelor texte stă pe aceeași bază, și când mărimile diferă.
            val shift = if (beside != null) at.firstBaseline - label.firstBaseline else 0f
            text(i, at, gutter + padX, top + padY)
            if (beside != null) text(i, label, gutter + padX + whenWidth, top + padY + shift.coerceAtLeast(0f))
            else text(i, label, gutter + padX, top + padY + at.size.height)
            previous = dot
            top += h + px(4.dp)
        }
    }

    private fun bars(d: Diagram.Bars) {
        val gap = px(8.dp)
        val barHeight = px(16.dp)
        val labels = fitOrWrap(d.items.map { it.label }, width, TextAlign.Start)
        val shown = fitOrWrap(d.items.map { it.display }, width, TextAlign.Start, FontWeight.Bold, maxLines = 1)
        val shownWidth = shown.maxOf { it.size.width } + gap
        // Valoarea stă la capătul barei; dacă ar strivi barele, trece pe rândul ei.
        val beside = shownWidth <= width * 0.45f
        val full = if (beside) width - shownWidth else width
        val max = d.items.maxOf { it.value }

        var top = 0f
        d.items.forEachIndexed { i, item ->
            text(i, labels[i], 0f, top)
            top += labels[i].size.height + px(4.dp)
            val value = shown[i]
            if (!beside) {
                text(i, value, 0f, top)
                top += value.size.height + px(4.dp)
            }
            val rowHeight = if (beside) maxOf(barHeight, value.size.height.toFloat()) else barHeight
            val length = (full * (item.value / max)).toFloat()
            parts += DiagramPart.Bar(i, Rect(Offset(0f, top + (rowHeight - barHeight) / 2), Size(length, barHeight)), d.highlight == null || d.highlight == i)
            if (beside) text(i, value, if (length > 0f) length + gap else 0f, top + (rowHeight - value.size.height) / 2)
            top += rowHeight + px(12.dp)
        }
    }

    private fun cycle(labels: List<String>, highlight: Int?) {
        if (ring(labels, highlight)) return
        // Nu încape roata: aceleași căsuțe pe verticală, cu o săgeată care se întoarce la prima.
        val side = px(28.dp)
        val rects = column(labels, highlight, arrow, arrows = true, left = side / 2, right = width - side)
        val first = rects.first()
        val last = rects.last()
        val x = last.right + side * 0.7f
        val near = px(4.dp)
        line(
            labels.size,
            listOf(
                Offset(last.right + near, last.center.y), Offset(x, last.center.y),
                Offset(x, first.center.y), Offset(first.right + near, first.center.y),
            ),
            arrow = true,
        )
    }

    private fun ring(labels: List<String>, highlight: Int?): Boolean {
        val n = labels.size
        val angles = List(n) { -PI / 2 + 2 * PI * it / n }
        val spread = angles.maxOf { cos(it) }
        // Pe ecran lat roata nu se întinde; lățimea ei limitează și căsuțele, ca să nu se atingă.
        val span = minOf(width, px(420.dp))
        // Cât de late pot fi căsuțele ca cele de pe același rând să nu se atingă.
        val between = px(if (n == 4) 16.dp else 36.dp)
        val rowSpread = if (n == 5) cos(angles[2]) / spread else 1.0
        val maxBox = ((rowSpread * span - between) / (1 + rowSpread)).toFloat()
        val texts = fit(labels, maxBox - 2 * padX) ?: return false
        val w = texts.boxWidth()
        val h = texts.boxHeight()
        val rx = ((span - w) / 2 / spread).toFloat()
        val rowStep = sin(angles[1]) - sin(angles[0])
        val ry = ((h + px(30.dp)) / rowStep).toFloat().coerceAtLeast(rx * 0.55f)
        val center = Offset(width / 2, ry + h / 2)
        fun at(a: Double) = center + Offset((rx * cos(a)).toFloat(), (ry * sin(a)).toFloat())
        val rects = angles.map { a -> Rect(at(a) - Offset(w / 2, h / 2), Size(w, h)) }

        for (i in 0 until n) {
            val next = (i + 1) % n
            val from = rects[i].inflate(px(5.dp))
            val to = rects[next].inflate(px(5.dp))
            val arc = List(49) { k -> at(angles[i] + 2 * PI / n * k / 48) }.filter { it !in from && it !in to }
            // Ultima săgeată închide ciclul, după ce au apărut toate elementele.
            if (arc.size >= 2) parts += DiagramPart.Line(i + 1, arc, arrow = true)
        }
        rects.forEachIndexed { i, rect -> box(i, rect, texts[i], i == highlight) }
        return true
    }

    private fun tree(d: Diagram.Tree) {
        val labels = d.items.map { it.label }
        val root = fitOrWrap(listOf(d.root), width - 2 * padX, weight = FontWeight.Bold)
        val rootSize = Size(root.boxWidth(), root.boxHeight())
        val inRow = row(labels, px(8.dp), maxLines = 2)
        if (inRow != null) {
            val (texts, w) = inRow
            val rootRect = Rect(Offset((width - rootSize.width) / 2, 0f), rootSize)
            val top = rootRect.bottom + px(36.dp)
            val middle = rootRect.bottom + px(18.dp)
            box(0, rootRect, root.single(), false)
            texts.forEachIndexed { i, t ->
                val rect = Rect(Offset(i * (w + px(8.dp)), top), Size(w, texts.boxHeight()))
                line(i + 1, listOf(rootRect.bottomCenter, Offset(rootRect.center.x, middle), Offset(rect.center.x, middle), rect.topCenter))
                box(i + 1, rect, t, i == d.highlight)
            }
        } else {
            val trunk = px(14.dp)
            val rootRect = Rect(Offset.Zero, rootSize)
            box(0, rootRect, root.single(), false)
            val rects = column(
                labels, d.highlight, gap = px(10.dp), fill = true,
                left = px(36.dp), top = rootRect.bottom + px(12.dp), firstStep = 1,
            )
            rects.forEachIndexed { i, r ->
                line(i + 1, listOf(Offset(trunk, rootRect.bottom), Offset(trunk, r.center.y), Offset(r.left, r.center.y)))
            }
        }
    }

    private fun number(d: Diagram.Number) {
        val value = fitOrWrap(listOf(d.value), width, weight = FontWeight.Bold, maxLines = 1, sizes = NUMBER_SIZES).single()
        val caption = fitOrWrap(listOf(d.caption), width).single()
        text(0, value, (width - value.size.width) / 2, 0f)
        val top = value.size.height + px(6.dp)
        val accent = Size(px(48.dp), px(4.dp))
        parts += DiagramPart.Bar(1, Rect(Offset((width - accent.width) / 2, top), accent), true)
        text(1, caption, (width - caption.size.width) / 2, top + accent.height + px(10.dp))
    }
}
