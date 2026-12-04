package ro.tudoras11.mindscroll.model

import java.text.Normalizer
import java.util.Locale

sealed interface FillResult {
    data object Exact : FillResult
    data class Tolerated(val canonical: String) : FillResult
    data object Wrong : FillResult
}

/** perItem[i] = user[i] == correct[i] */
data class OrderResult(val correct: Boolean, val perItem: List<Boolean>)

object AnswerChecker {
    private val marks = Regex("\\p{Mn}+")
    private val separators = Regex("[_\\-\\s]+")
    private val edgePunct = Regex("^[\\p{P}\\s]+|[\\p{P}\\s]+$")

    fun normalize(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFD)
            .replace(marks, "")
            .lowercase(Locale.ROOT)
            .replace(separators, " ")
            .replace(edgePunct, "")

    fun checkFill(input: String, answers: List<String>): FillResult {
        val n = normalize(input)
        if (answers.any { normalize(it) == n }) return FillResult.Exact
        val near = answers.firstOrNull {
            val a = normalize(it)
            a.length >= 5 && a.none(Char::isDigit) && levenshtein(n, a) <= 1
        }
        return near?.let { FillResult.Tolerated(it) } ?: FillResult.Wrong
    }

    fun checkMcq(selected: Set<Int>, correct: List<Int>): Boolean = selected == correct.toSet()

    fun checkOrder(user: List<String>, correct: List<String>): OrderResult {
        val perItem = correct.indices.map { user.getOrNull(it) == correct[it] }
        return OrderResult(user.size == correct.size && perItem.all { it }, perItem)
    }

    private fun levenshtein(a: String, b: String): Int {
        var prev = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val cur = IntArray(b.length + 1)
            cur[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + cost)
            }
            prev = cur
        }
        return prev[b.length]
    }
}
