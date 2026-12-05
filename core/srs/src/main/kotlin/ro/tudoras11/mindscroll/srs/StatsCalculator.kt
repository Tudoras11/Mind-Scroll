package ro.tudoras11.mindscroll.srs

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class ReviewEvent(val itemId: String, val topicId: String, val at: Instant, val grade: Grade)

enum class MasteryLevel(val label: String) {
    INCEPATOR("Începător"), FAMILIAR("Familiar"), SOLID("Solid"), EXPERT("Expert"), MAESTRU("Maestru"),
}

object StatsCalculator {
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
