package ro.tudoras11.mindscroll.srs

import java.time.Instant

data class SrsState(
    val itemId: String,
    val intervalDays: Double,
    val ease: Double,
    val dueAt: Instant,
    val reps: Int,
    val lapses: Int,
    val lastReviewedAt: Instant?,
)

/** La fapte: `KNEW_FACT` = „știam” la prima vedere, „mi-am amintit” la revedere; `NEW_FACT` și `FORGOT_FACT` = „nou pentru mine”, „am uitat”. */
enum class Grade { WRONG, CORRECT, KNEW_FACT, NEW_FACT, FORGOT_FACT }

interface Scheduler {
    fun initial(itemId: String, now: Instant): SrsState
    fun next(s: SrsState, g: Grade, now: Instant): SrsState
    fun pullForward(s: SrsState, now: Instant): SrsState
}
