package ro.tudoras11.mindscroll.srs

import java.time.Duration
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals

class Sm2SchedulerTest {
    private val s = Sm2Scheduler()
    private val now = Instant.parse("2026-12-04T10:00:00Z")
    private val later = now.plus(Duration.ofDays(5))
    private val fresh = s.initial("f1", now)
    private fun days(d: Double, from: Instant) = from.plusMillis((d * 86_400_000).toLong())

    @Test fun initial_values() {
        assertEquals(SrsState("f1", 0.0, 2.5, now, 0, 0, null), fresh)
    }

    @Test fun correct_first_is_1_day() {
        val r = s.next(fresh, Grade.CORRECT, now)
        assertEquals(1.0, r.intervalDays)
        assertEquals(1, r.reps)
        assertEquals(2.55, r.ease, 1e-9)
        assertEquals(days(1.0, now), r.dueAt)
        assertEquals(now, r.lastReviewedAt)
    }

    @Test fun correct_second_is_3_days() {
        val r = s.next(s.next(fresh, Grade.CORRECT, now), Grade.CORRECT, later)
        assertEquals(3.0, r.intervalDays)
        assertEquals(2, r.reps)
        assertEquals(days(3.0, later), r.dueAt)
    }

    @Test fun correct_after_two_multiplies_by_ease() {
        val st = fresh.copy(intervalDays = 3.0, reps = 2, ease = 2.5)
        val r = s.next(st, Grade.CORRECT, later)
        assertEquals(7.5, r.intervalDays, 1e-9)
        assertEquals(2.55, r.ease, 1e-9)
        assertEquals(3, r.reps)
        assertEquals(days(7.5, later), r.dueAt)
    }

    @Test fun wrong_resets_and_is_due_in_10_minutes() {
        val st = fresh.copy(intervalDays = 7.5, reps = 3, lapses = 1)
        val r = s.next(st, Grade.WRONG, later)
        assertEquals(0.0, r.intervalDays)
        assertEquals(0, r.reps)
        assertEquals(2, r.lapses)
        assertEquals(2.3, r.ease, 1e-9)
        assertEquals(later.plus(Duration.ofMinutes(10)), r.dueAt)
        assertEquals(later, r.lastReviewedAt)
    }

    @Test fun knew_fact_first_is_14_days() {
        val r = s.next(fresh, Grade.KNEW_FACT, now)
        assertEquals(14.0, r.intervalDays)
        assertEquals(1, r.reps)
        assertEquals(2.5, r.ease)
        assertEquals(days(14.0, now), r.dueAt)
    }

    @Test fun remembered_fact_multiplies_by_ease_like_a_correct_answer() {
        val r = s.next(fresh.copy(intervalDays = 4.0, reps = 2, ease = 1.8), Grade.KNEW_FACT, later)
        assertEquals(7.2, r.intervalDays, 1e-9)
        assertEquals(1.85, r.ease, 1e-9)
        assertEquals(3, r.reps)
        assertEquals(days(7.2, later), r.dueAt)
    }

    @Test fun forgotten_fact_resets_and_is_due_in_10_minutes() {
        val r = s.next(fresh.copy(intervalDays = 35.0, reps = 2, lapses = 1), Grade.FORGOT_FACT, later)
        assertEquals(0.0, r.intervalDays)
        assertEquals(0, r.reps)
        assertEquals(2, r.lapses)
        assertEquals(2.3, r.ease, 1e-9)
        assertEquals(later.plus(Duration.ofMinutes(10)), r.dueAt)
    }

    /** Nu 14 zile, ca la un fapt știut din prima. */
    @Test fun fact_remembered_after_forgetting_starts_again_at_1_day() {
        val forgotten = s.next(s.next(fresh, Grade.KNEW_FACT, now), Grade.FORGOT_FACT, later)
        val r = s.next(forgotten, Grade.KNEW_FACT, later)
        assertEquals(1.0, r.intervalDays)
        assertEquals(1, r.reps)
        assertEquals(days(1.0, later), r.dueAt)
    }

    @Test fun new_fact_first_is_1_day() {
        val r = s.next(fresh, Grade.NEW_FACT, now)
        assertEquals(1.0, r.intervalDays)
        assertEquals(1, r.reps)
        assertEquals(2.5, r.ease)
        assertEquals(days(1.0, now), r.dueAt)
    }

    @Test fun new_fact_later_multiplies_by_ease() {
        val r = s.next(fresh.copy(intervalDays = 2.0, reps = 1, ease = 2.0), Grade.NEW_FACT, later)
        assertEquals(4.0, r.intervalDays, 1e-9)
        assertEquals(2, r.reps)
        assertEquals(days(4.0, later), r.dueAt)
    }

    /** Bug: cinci răspunsuri corecte în aceeași zi duceau întrebarea la 56 de zile. */
    @Test fun correct_again_right_away_keeps_the_plan() {
        val once = s.next(fresh, Grade.CORRECT, now)
        assertEquals(once, s.next(once, Grade.CORRECT, now.plusSeconds(60)))
    }

    /** Bug: un al doilea „știam” ducea faptul de la 14 la 35 de zile. */
    @Test fun knew_again_right_away_keeps_the_plan() {
        val once = s.next(fresh, Grade.KNEW_FACT, now)
        assertEquals(once, s.next(once, Grade.KNEW_FACT, now.plusSeconds(60)))
    }

    private val tenDays = fresh.copy(intervalDays = 10.0, reps = 3, ease = 2.0, lastReviewedAt = now, dueAt = days(10.0, now))

    @Test fun early_review_grows_only_by_the_time_waited() {
        val at = days(8.0, now)
        val r = s.next(tenDays, Grade.CORRECT, at)
        assertEquals(16.0, r.intervalDays, 1e-9) // 10 × 2 × 8/10
        assertEquals(4, r.reps)
        assertEquals(days(16.0, at), r.dueAt)
    }

    @Test fun early_review_never_shortens_the_interval() {
        assertEquals(tenDays, s.next(tenDays, Grade.CORRECT, days(2.0, now)))
    }

    @Test fun wrong_counts_even_when_early() {
        assertEquals(0.0, s.next(tenDays, Grade.WRONG, days(2.0, now)).intervalDays)
    }

    @Test fun fact_pulled_forward_and_remembered_returns_to_its_plan() {
        val pulled = s.pullForward(tenDays, days(1.0, now))
        assertEquals(tenDays, s.next(pulled, Grade.KNEW_FACT, days(1.0, now).plusSeconds(900)))
    }

    @Test fun pull_forward_brings_due_to_10_minutes() {
        val st = fresh.copy(dueAt = days(30.0, now))
        assertEquals(now.plus(Duration.ofMinutes(10)), s.pullForward(st, now).dueAt)
    }

    @Test fun pull_forward_keeps_earlier_due() {
        val st = fresh.copy(dueAt = now.minusSeconds(60))
        assertEquals(st, s.pullForward(st, now))
    }

    @Test fun ease_never_below_1_3() {
        var st = fresh
        repeat(10) { st = s.next(st, Grade.WRONG, now) }
        assertEquals(1.3, st.ease, 1e-9)
    }

    @Test fun ease_never_above_3_0() {
        var st = fresh
        repeat(30) { st = s.next(st, Grade.CORRECT, st.dueAt) }
        assertEquals(3.0, st.ease, 1e-9)
    }
}
