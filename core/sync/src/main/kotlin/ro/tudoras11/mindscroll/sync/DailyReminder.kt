package ro.tudoras11.mindscroll.sync

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import kotlinx.coroutines.flow.first
import ro.tudoras11.mindscroll.data.SelectionRepository
import ro.tudoras11.mindscroll.data.SettingsRepository
import ro.tudoras11.mindscroll.data.StudyRepository
import ro.tudoras11.mindscroll.model.resolve
import ro.tudoras11.mindscroll.model.roCount
import java.time.Clock
import java.time.Duration
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.inject.Inject

private const val CHANNEL = "daily-reminder"
private const val NOTIFICATION_ID = 1
private const val SECONDS_PER_CARD = 15

/** Android poate amâna lucrarea cu ore; mai târziu de atât, mementoul așteaptă ziua următoare. */
private val MAX_LATE = Duration.ofHours(3)

/** Câte carduri anunță mementoul: cel mult ce a rămas din obiectiv; 0 = tăcere. */
internal fun reminderCards(due: Int, doneToday: Int, goal: Int): Int = minOf(due, goal - doneToday).coerceAtLeast(0)

/** Titlul și textul notificării. */
internal fun reminderText(cards: Int): Pair<String, String> {
    val minutes = (cards * SECONDS_PER_CARD + 59) / 60
    return "${roCount(cards, "card", "carduri")} de recapitulat" to "Circa ${roCount(minutes, "minut", "minute")}"
}

/** Cât mai e până la ora aleasă, azi sau mâine. După ora locală, deci nu se mută la schimbarea orei. */
internal fun untilNext(now: ZonedDateTime, minuteOfDay: Int): Duration {
    fun on(day: Long) = now.toLocalDate().plusDays(day).atTime(minuteOfDay / 60, minuteOfDay % 60).atZone(now.zone)
    return Duration.between(now, on(0).takeIf { it > now } ?: on(1))
}

/** Mementoul zilnic: offline, doar din cardurile scadente ale topicurilor alese. */
class DailyReminder @Inject constructor(
    private val study: StudyRepository,
    private val selection: SelectionRepository,
    private val settings: SettingsRepository,
    private val clock: Clock,
) {
    suspend fun remind(context: Context) {
        val s = settings.settings.first()
        val now = clock.instant().atZone(ZoneId.systemDefault())
        val late = Duration.ofDays(1) - untilNext(now, s.reminderMinute)
        if (!s.reminder || late > MAX_LATE) return
        val cards = reminderCards(dueCards(), doneToday(now), s.dailyGoal)
        if (cards > 0) show(context, cards)
    }

    private suspend fun dueCards(): Int {
        val topics = selection.selection.first().resolve(study.topics.first().map { it.id to it.domainId })
        if (topics.isEmpty()) return 0
        val now = clock.instant()
        return study.candidates(topics).first().count { c -> c.state?.let { it.dueAt <= now } == true }
    }

    private suspend fun doneToday(now: ZonedDateTime): Int =
        study.reviewsBetween(now.toLocalDate().atStartOfDay(now.zone).toInstant(), now.toInstant()).first().size

    /** Fără permisiune, Android ignoră notificarea; Setările explică de ce nu apare. */
    private fun show(context: Context, cards: Int) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, context.getString(R.string.reminder_channel), NotificationManager.IMPORTANCE_DEFAULT))
        val (title, text) = reminderText(cards)
        val open = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?.let { PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_IMMUTABLE) }
        manager.notify(
            NOTIFICATION_ID,
            Notification.Builder(context, CHANNEL).setSmallIcon(R.drawable.ic_reminder)
                .setContentTitle(title).setContentText(text).setContentIntent(open).setAutoCancel(true).build(),
        )
    }
}
