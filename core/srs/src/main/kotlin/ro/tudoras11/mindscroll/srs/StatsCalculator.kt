package ro.tudoras11.mindscroll.srs

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

data class ReviewEvent(val itemId: String, val topicId: String, val at: Instant, val grade: Grade)

enum class MasteryLevel(val label: String) {
    INCEPATOR("Începător"), FAMILIAR("Familiar"), SOLID("Solid"), EXPERT("Expert"), MAESTRU("Maestru"),
}

/** Răspunsuri la întrebări date după o pauză de cel puțin o săptămână. */
data class Retention(val correct: Int, val total: Int) {
    /** `null` sub [MIN_ANSWERS]: din câteva răspunsuri, procentul ar sări de la o zi la alta. */
    val percent: Int? get() = if (total < MIN_ANSWERS) null else (100.0 * correct / total).roundToInt()

    companion object {
        const val MIN_ANSWERS = 10
    }
}

/** Ultimele 30 de zile și tot ce a fost înaintea lor. */
data class RetentionTrend(val recent: Retention, val before: Retention)

object StatsCalculator {
    private val RETENTION_GAP = Duration.ofDays(7)
    private val RETENTION_WINDOW = Duration.ofDays(30)

    /** `null` = item nevăzut. Interval ≥ 21 zile → 1, 7–21 → 0,5, altfel 0; media pe toți itemii. */
    fun mastery(states: List<SrsState?>): Double {
        if (states.isEmpty()) return 0.0
        return states.sumOf { s ->
            val d = s?.intervalDays ?: 0.0
            when {
                d >= 21 -> 1.0
                d >= 7 -> 0.5
                else -> 0.0
            }
        } / states.size
    }

    fun level(mastery: Double): MasteryLevel = when {
        mastery < 0.10 -> MasteryLevel.INCEPATOR
        mastery < 0.35 -> MasteryLevel.FAMILIAR
        mastery < 0.60 -> MasteryLevel.SOLID
        mastery < 0.85 -> MasteryLevel.EXPERT
        else -> MasteryLevel.MAESTRU
    }

    /** Doar întrebările; `null` când n-a răspuns la niciuna. */
    fun accuracy(events: List<ReviewEvent>): Double? {
        val correct = events.count { it.grade == Grade.CORRECT }
        val wrong = events.count { it.grade == Grade.WRONG }
        return if (correct + wrong == 0) null else correct.toDouble() / (correct + wrong)
    }

    /** Cât știi după cel puțin 7 zile fără întrebarea aceea. Faptele nu intră: „mi-am amintit” e o apreciere proprie. */
    fun retention(events: List<ReviewEvent>, now: Instant): RetentionTrend {
        val spaced = events.filter { it.grade == Grade.CORRECT || it.grade == Grade.WRONG }
            .groupBy { it.itemId }.values
            .flatMap { answers ->
                answers.sortedBy { it.at }.zipWithNext().filter { (previous, next) -> Duration.between(previous.at, next.at) >= RETENTION_GAP }.map { it.second }
            }
        val (recent, before) = spaced.partition { it.at >= now - RETENTION_WINDOW }
        return RetentionTrend(recent.toRetention(), before.toRetention())
    }

    private fun List<ReviewEvent>.toRetention() = Retention(count { it.grade == Grade.CORRECT }, size)

    fun dailyCounts(events: List<ReviewEvent>, zone: ZoneId): Map<LocalDate, Int> =
        events.groupingBy { it.at.atZone(zone).toLocalDate() }.eachCount()

    /** Zilele consecutive cu obiectivul atins; azi, încă neatins, nu rupe seria. */
    fun streak(daily: Map<LocalDate, Int>, goal: Int, today: LocalDate): Int {
        val min = goal.coerceAtLeast(1) // cu 0 orice zi ar conta și bucla n-ar avea sfârșit
        var day = if ((daily[today] ?: 0) >= min) today else today.minusDays(1)
        var n = 0
        while ((daily[day] ?: 0) >= min) {
            n++
            day = day.minusDays(1)
        }
        return n
    }

    /** Întrebările al căror ultim răspuns e greșit, cele mai recente primele. */
    fun mistakes(events: List<ReviewEvent>): List<String> =
        events.filter { it.grade == Grade.CORRECT || it.grade == Grade.WRONG }
            .sortedByDescending { it.at }
            .distinctBy { it.itemId }
            .filter { it.grade == Grade.WRONG }
            .map { it.itemId }
}
