package ro.tudoras11.mindscroll.srs

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class StatsCalculatorTest {
    private val t0 = Instant.parse("2026-12-05T10:00:00Z")
    private fun state(interval: Double) = SrsState("x", interval, 2.5, t0, 1, 0, null)
    private fun ev(id: String, grade: Grade, at: Instant = t0) = ReviewEvent(id, "t", at, grade)

    @Test fun mastery_weights_intervals() {
        assertEquals(0.0, StatsCalculator.mastery(emptyList()))
        // 21 → 1, 7 → 0.5, 6.9 → 0, nou → 0
        assertEquals(1.5 / 4, StatsCalculator.mastery(listOf(state(21.0), state(7.0), state(6.9), null)))
    }

    @Test fun level_thresholds_at_boundaries() {
        assertEquals(MasteryLevel.INCEPATOR, StatsCalculator.level(0.0999))
        assertEquals(MasteryLevel.FAMILIAR, StatsCalculator.level(0.10))
        assertEquals(MasteryLevel.SOLID, StatsCalculator.level(0.35))
        assertEquals(MasteryLevel.EXPERT, StatsCalculator.level(0.60))
        assertEquals(MasteryLevel.EXPERT, StatsCalculator.level(0.8499))
        assertEquals(MasteryLevel.MAESTRU, StatsCalculator.level(0.85))
        assertEquals("Începător", MasteryLevel.INCEPATOR.label)
    }

    @Test fun accuracy_ignores_fact_grades() {
        assertNull(StatsCalculator.accuracy(listOf(ev("f", Grade.KNEW_FACT), ev("f2", Grade.NEW_FACT))))
        assertEquals(2.0 / 3, StatsCalculator.accuracy(listOf(ev("q1", Grade.CORRECT), ev("q2", Grade.CORRECT), ev("q3", Grade.WRONG), ev("f", Grade.KNEW_FACT))))
    }

    @Test fun streak_counts_goal_days_ending_yesterday_when_today_is_below_goal() {
        val today = LocalDate.of(2026, 12, 5)
        val daily = mapOf(today to 3, today.minusDays(1) to 20, today.minusDays(2) to 25, today.minusDays(3) to 19, today.minusDays(4) to 30)
        assertEquals(2, StatsCalculator.streak(daily, goal = 20, today = today))
        assertEquals(3, StatsCalculator.streak(daily + (today to 20), goal = 20, today = today))
        assertEquals(0, StatsCalculator.streak(mapOf(today.minusDays(2) to 50), goal = 20, today = today))
    }

    @Test fun events_at_2359_and_0001_local_fall_on_different_days() {
        val zone = ZoneId.of("Europe/Bucharest")
        val late = LocalDate.of(2026, 12, 4).atTime(23, 59).atZone(zone).toInstant()
        val early = LocalDate.of(2026, 12, 5).atTime(0, 1).atZone(zone).toInstant()
        val counts = StatsCalculator.dailyCounts(listOf(ev("a", Grade.CORRECT, late), ev("b", Grade.CORRECT, early)), zone)
        assertEquals(mapOf(LocalDate.of(2026, 12, 4) to 1, LocalDate.of(2026, 12, 5) to 1), counts)
    }

    @Test fun changing_zone_moves_a_0100_local_event_to_previous_day() {
        val at = LocalDate.of(2026, 12, 5).atTime(1, 0).atZone(ZoneId.of("Europe/Bucharest")).toInstant()
        assertEquals(setOf(LocalDate.of(2026, 12, 5)), StatsCalculator.dailyCounts(listOf(ev("a", Grade.CORRECT, at)), ZoneId.of("Europe/Bucharest")).keys)
        assertEquals(setOf(LocalDate.of(2026, 12, 4)), StatsCalculator.dailyCounts(listOf(ev("a", Grade.CORRECT, at)), ZoneOffset.UTC).keys)
    }

    private fun daysAgo(days: Long) = t0.minus(Duration.ofDays(days))

    @Test fun retention_counts_only_answers_after_a_week_without_that_question() {
        val events = listOf(
            ev("q1", Grade.WRONG, daysAgo(20)), // prima oară: nu e memorie, e noroc
            ev("q1", Grade.CORRECT, daysAgo(14)), // după 6 zile
            ev("q1", Grade.CORRECT, daysAgo(7)), // după 7 zile: contează
            ev("q2", Grade.CORRECT, daysAgo(10)),
            ev("q2", Grade.WRONG, daysAgo(1)), // după 9 zile: contează
        )
        assertEquals(Retention(correct = 1, total = 2), StatsCalculator.retention(events.shuffled(), now = t0).recent)
    }

    @Test fun retention_ignores_self_graded_facts() {
        val events = listOf(ev("f1", Grade.NEW_FACT, daysAgo(20)), ev("f1", Grade.KNEW_FACT, daysAgo(2)), ev("f2", Grade.KNEW_FACT, daysAgo(20)), ev("f2", Grade.FORGOT_FACT, daysAgo(2)))
        assertEquals(Retention(0, 0), StatsCalculator.retention(events, now = t0).recent)
    }

    @Test fun retention_splits_the_last_30_days_from_what_came_before() {
        val events = listOf(
            ev("q1", Grade.CORRECT, daysAgo(60)), ev("q1", Grade.WRONG, daysAgo(31)),
            ev("q1", Grade.CORRECT, daysAgo(20)),
        )
        assertEquals(RetentionTrend(recent = Retention(1, 1), before = Retention(0, 1)), StatsCalculator.retention(events, now = t0))
    }

    @Test fun retention_has_a_percent_only_from_10_answers() {
        assertNull(Retention(9, 9).percent)
        assertEquals(67, Retention(8, 12).percent)
    }

    @Test fun mistakes_drop_questions_later_answered_correctly_newest_first() {
        val events = listOf(
            ev("q1", Grade.WRONG, t0),
            ev("q2", Grade.WRONG, t0.plusSeconds(1)),
            ev("q1", Grade.CORRECT, t0.plusSeconds(2)),
            ev("q3", Grade.WRONG, t0.plusSeconds(3)),
            ev("f1", Grade.KNEW_FACT, t0.plusSeconds(4)),
        )
        assertEquals(listOf("q3", "q2"), StatsCalculator.mistakes(events.shuffled()))
    }
}
