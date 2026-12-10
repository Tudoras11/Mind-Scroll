package ro.tudoras11.mindscroll.model

/** Textul unui fapt cu schemă: scurt, ca totul să se prindă dintr-o privire. */
const val MAX_DIAGRAM_FACT_TEXT = 140

/** Limitele în care desenul încape sigur pe un telefon mic. Listă goală = în regulă. */
fun diagramErrors(d: Diagram): List<String> = buildList {
    fun text(name: String, s: String, max: Int) {
        if (s.isBlank()) add("$name gol") else if (s.length > max) add("$name „$s” are ${s.length} caractere (max $max)")
    }
    fun items(labels: List<String>, range: IntRange, highlight: Int?) {
        if (labels.size !in range) add("${labels.size} elemente (${range.first}–${range.last})")
        labels.forEach { text("label", it, 24) }
        if (highlight != null && highlight !in labels.indices) add("highlight $highlight în afara elementelor")
    }
    when (d) {
        is Diagram.Steps -> items(d.items.map { it.label }, 2..5, d.highlight)
        is Diagram.Timeline -> {
            items(d.items.map { it.label }, 2..5, d.highlight)
            d.items.forEach { text("when", it.at, 12) }
        }
        is Diagram.Bars -> {
            items(d.items.map { it.label }, 2..5, d.highlight)
            d.items.forEach { text("display", it.display, 12) }
            d.items.filter { !it.value.isFinite() || it.value < 0 }.forEach { add("valoare nepermisă: ${it.value}") }
            if (d.items.isNotEmpty() && d.items.all { it.value == 0.0 }) add("toate barele sunt zero")
        }
        is Diagram.Cycle -> items(d.items.map { it.label }, 3..5, d.highlight)
        is Diagram.Layers -> items(d.items.map { it.label }, 2..5, d.highlight)
        is Diagram.Tree -> {
            text("root", d.root, 24)
            items(d.items.map { it.label }, 2..4, d.highlight)
        }
        is Diagram.Number -> {
            text("value", d.value, 10)
            text("caption", d.caption, 40)
        }
    }
}
