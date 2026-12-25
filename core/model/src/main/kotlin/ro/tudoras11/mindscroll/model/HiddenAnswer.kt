package ro.tudoras11.mindscroll.model

/** Câte fragmente poate acoperi un fapt. */
const val MAX_HIDE = 3

/** Cât din text poate fi acoperit, ca restul să ajungă drept întrebare. */
private const val MAX_HIDDEN_SHARE = 0.6

/**
 * Locurile din [text] de acoperit, în ordine: toate aparițiile fragmentelor din [hide], doar ca întreg („12” nu acoperă „2012” sau „12,5”).
 * Un fragment care nu apare e ignorat, iar suprapunerile se unesc.
 */
fun hiddenRanges(text: String, hide: List<String>): List<IntRange> =
    hide.flatMap { occurrences(text, it) }.sortedBy { it.first }.fold(emptyList<IntRange>()) { merged, r ->
        val last = merged.lastOrNull()
        if (last == null || r.first > last.last) merged + listOf(r) else merged.dropLast(1) + listOf(last.first..maxOf(last.last, r.last))
    }

/** Regulile pentru conținut. Listă goală = în regulă. */
fun hideErrors(text: String, hide: List<String>): List<String> = buildList {
    if (hide.size > MAX_HIDE) add("${hide.size} fragmente (max $MAX_HIDE)")
    hide.forEach {
        when {
            it.isBlank() -> add("fragment gol")
            it != it.trim() -> add("„$it” are spații la capete")
            occurrences(text, it).isEmpty() -> add("„$it” lipsește din text ca întreg")
        }
    }
    val all = hide.flatMap { occurrences(text, it) }.sortedBy { it.first }
    if (all.zipWithNext().any { (a, b) -> b.first <= a.last }) add("fragmentele se suprapun")
    if (hiddenRanges(text, hide).sumOf { it.count() } > text.length * MAX_HIDDEN_SHARE) add("acoperă peste 60% din text")
}

private fun occurrences(text: String, fragment: String): List<IntRange> {
    if (fragment.isBlank()) return emptyList()
    return generateSequence(text.indexOf(fragment)) { text.indexOf(fragment, it + 1) }.takeWhile { it >= 0 }
        .map { it until it + fragment.length }
        .filter { !continues(text, it.first, -1) && !continues(text, it.last, 1) }
        .toList()
}

/** Cuvântul sau numărul de la [edge] trece de marginea fragmentului, în direcția [step]. */
private fun continues(text: String, edge: Int, step: Int): Boolean {
    val next = text.getOrNull(edge + step) ?: return false
    if (next.isLetterOrDigit()) return true
    return next in ".," && text[edge].isDigit() && text.getOrNull(edge + 2 * step)?.isDigit() == true
}
