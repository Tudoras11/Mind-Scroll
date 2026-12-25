package ro.tudoras11.mindscroll.srs

import java.time.Duration
import java.time.Instant

class Sm2Scheduler : Scheduler {
    override fun initial(itemId: String, now: Instant) = SrsState(itemId, 0.0, 2.5, now, 0, 0, null)

    override fun next(s: SrsState, g: Grade, now: Instant): SrsState {
        if (g == Grade.WRONG || g == Grade.FORGOT_FACT) {
            return s.copy(
                intervalDays = 0.0, ease = maxOf(1.3, s.ease - 0.2), dueAt = now.plus(TEN_MIN),
                reps = 0, lapses = s.lapses + 1, lastReviewedAt = now,
            )
        }
        val first = s.reps == 0 && s.lapses == 0
        val interval = when (g) {
            Grade.CORRECT -> when (s.reps) { 0 -> 1.0; 1 -> 3.0; else -> s.intervalDays * s.ease }
            Grade.KNEW_FACT -> when {
                first -> 14.0
                s.reps == 0 -> 1.0 // amintit după ce l-a uitat
                else -> s.intervalDays * s.ease
            }
            else -> if (s.reps == 0) 1.0 else s.intervalDays * s.ease
        }.coerceAtMost(MAX_DAYS)
        val recalled = g == Grade.CORRECT || (g == Grade.KNEW_FACT && !first)
        val ease = if (recalled) minOf(3.0, s.ease + 0.05) else s.ease
        return s.copy(
            intervalDays = interval, ease = ease, dueAt = now.plusMillis((interval * DAY_MS).toLong()),
            reps = s.reps + 1, lastReviewedAt = now,
        )
    }

    override fun pullForward(s: SrsState, now: Instant) = s.copy(dueAt = minOf(s.dueAt, now.plus(TEN_MIN)))

    private companion object {
        val TEN_MIN: Duration = Duration.ofMinutes(10)
        const val DAY_MS = 86_400_000.0
        // Cap keeps now + interval inside Instant's range after long CORRECT streaks.
        const val MAX_DAYS = 36_500.0
    }
}
