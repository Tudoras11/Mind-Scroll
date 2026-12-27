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
        is Diagram.Network -> addAll(networkErrors(d))
        is Diagram.Sequence -> {
            if (d.actors.size !in 2..3) add("${d.actors.size} participanți (2–3)")
            d.actors.forEach { text("participant", it, 12) }
            items(d.items.map { it.label }, 2..5, d.highlight)
            d.items.filter { it.from == it.to || it.from !in d.actors.indices || it.to !in d.actors.indices }
                .forEach { add("mesajul „${it.label}” are capete nepermise: ${it.from} → ${it.to}") }
        }
        is Diagram.Packet -> {
            items(d.items.map { it.label }, 2..6, d.highlight)
            d.items.forEach { text("display", it.display, 12) }
            d.items.filter { !it.size.isFinite() || it.size <= 0 }.forEach { add("mărime nepermisă: ${it.size}") }
        }
        is Diagram.Compare -> {
            text("left", d.left, 12)
            text("right", d.right, 12)
            if (d.items.size !in 2..4) add("${d.items.size} criterii (2–4)")
            d.items.forEach {
                text("criteriu", it.label, 20)
                text("left", it.left, 16)
                text("right", it.right, 16)
            }
            if (d.highlight != null && d.highlight !in d.items.indices) add("highlight ${d.highlight} în afara elementelor")
        }
    }
}

private fun networkErrors(d: Diagram.Network): List<String> = buildList {
    val n = d.nodes
    if (n.size !in 3..6) add("${n.size} noduri (3–6)")
    n.forEach {
        if (it.label.isBlank()) add("nod gol") else if (it.label.length > 8) add("nodul „${it.label}” are ${it.label.length} caractere (max 8)")
        if (it.x !in 0..2 || it.y !in 0..2) add("nodul „${it.label}” e în afara grilei 3 × 3")
    }
    if (n.map { it.x to it.y }.toSet().size != n.size) add("două noduri în același loc")
    if (n.isNotEmpty() && n.map { it.x }.toSet().size < 2) add("nodurile stau pe o singură coloană")
    if (d.highlight != null && d.highlight !in n.indices) add("highlight ${d.highlight} în afara nodurilor")
    if (d.links.isEmpty()) add("nicio legătură")
    val valid = d.links.filter { it.from in n.indices && it.to in n.indices && it.from != it.to }
    if (valid.size != d.links.size) add("legătură spre un nod inexistent sau spre sine")
    if (valid.map { setOf(it.from, it.to) }.toSet().size != valid.size) add("legătură dublă")
    valid.filter { l -> n.any { it !== n[l.from] && it !== n[l.to] && between(n[l.from], n[l.to], it) } }
        .forEach { add("legătura ${n[it.from].label} – ${n[it.to].label} trece peste alt nod") }
    if (d.path.size == 1) add("path cu un singur nod")
    d.path.zipWithNext().filter { (a, b) -> valid.none { !it.blocked && setOf(it.from, it.to) == setOf(a, b) } }
        .forEach { (a, b) -> add("path trece de la $a la $b fără o legătură liberă") }
}

/** [p] e strict între [a] și [b], pe segmentul care le unește. */
private fun between(a: NetworkNode, b: NetworkNode, p: NetworkNode): Boolean {
    if (listOf(a, b).any { it.x == p.x && it.y == p.y }) return false
    val cross = (b.x - a.x) * (p.y - a.y) - (b.y - a.y) * (p.x - a.x)
    return cross == 0 && p.x in minOf(a.x, b.x)..maxOf(a.x, b.x) && p.y in minOf(a.y, b.y)..maxOf(a.y, b.y)
}
