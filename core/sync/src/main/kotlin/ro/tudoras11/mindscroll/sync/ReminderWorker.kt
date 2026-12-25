package ro.tudoras11.mindscroll.sync

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import ro.tudoras11.mindscroll.data.Settings
import ro.tudoras11.mindscroll.data.SettingsRepository
import java.time.ZonedDateTime

@EntryPoint
@InstallIn(SingletonComponent::class)
interface ReminderEntryPoint {
    fun dailyReminder(): DailyReminder
    fun settings(): SettingsRepository
}

class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val deps = EntryPointAccessors.fromApplication(applicationContext, ReminderEntryPoint::class.java)
        try {
            deps.dailyReminder().remind(applicationContext)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // O zi ratată nu trebuie să le oprească pe următoarele.
            Log.w("ReminderWorker", e)
        }
        ReminderScheduler.scheduleNext(applicationContext, deps.settings().settings.first())
        return Result.success()
    }
}

/** O lucrare pe zi, care o programează pe următoarea: una periodică s-ar abate de la ora aleasă. */
object ReminderScheduler {
    internal const val WORK = "daily-reminder"

    /** La pornirea aplicației: programează mementoul doar dacă lipsește. */
    fun ensure(context: Context, settings: Settings, now: ZonedDateTime = ZonedDateTime.now()) {
        if (settings.reminder) enqueue(context, settings, now, ExistingWorkPolicy.KEEP)
    }

    /** După o schimbare în Setări. */
    fun apply(context: Context, settings: Settings, now: ZonedDateTime = ZonedDateTime.now()) {
        if (settings.reminder) enqueue(context, settings, now, ExistingWorkPolicy.REPLACE) else WorkManager.getInstance(context).cancelUniqueWork(WORK)
    }

    /** Din lucrarea în curs: `REPLACE` ar anula-o chiar pe ea. */
    internal fun scheduleNext(context: Context, settings: Settings, now: ZonedDateTime = ZonedDateTime.now()) {
        if (settings.reminder) enqueue(context, settings, now, ExistingWorkPolicy.APPEND_OR_REPLACE)
    }

    private fun enqueue(context: Context, settings: Settings, now: ZonedDateTime, policy: ExistingWorkPolicy) {
        val request = OneTimeWorkRequestBuilder<ReminderWorker>().setInitialDelay(untilNext(now, settings.reminderMinute)).build()
        WorkManager.getInstance(context).enqueueUniqueWork(WORK, policy, request)
    }
}
