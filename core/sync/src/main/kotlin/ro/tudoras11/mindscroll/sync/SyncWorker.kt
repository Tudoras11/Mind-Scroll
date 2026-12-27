package ro.tudoras11.mindscroll.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit

@EntryPoint
@InstallIn(SingletonComponent::class)
interface SyncEntryPoint {
    fun seedLoader(): SeedLoader
    fun contentSyncer(): ContentSyncer
}

class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val deps = EntryPointAccessors.fromApplication(applicationContext, SyncEntryPoint::class.java)
        deps.seedLoader().loadIfEmpty()
        deps.contentSyncer().sync()
        return Result.success()
    }
}

object SyncScheduler {
    /** La pornirea procesului, inclusiv când îl pornește WorkManager: doar sync-ul periodic. */
    fun schedule(context: Context) {
        val connected = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "content-sync",
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<SyncWorker>(6, TimeUnit.HOURS).setInitialDelay(6, TimeUnit.HOURS).setConstraints(connected).build(),
        )
    }

    /** Când utilizatorul deschide aplicația. Fără constrângere de rețea: la prima pornire offline încarcă măcar seed-ul. */
    fun syncOnOpen(context: Context) {
        WorkManager.getInstance(context)
            .enqueueUniqueWork("content-sync-start", ExistingWorkPolicy.KEEP, OneTimeWorkRequestBuilder<SyncWorker>().build())
    }

    /** „Sincronizează acum” din Setări: offline, așteaptă rețeaua în loc să arate o eroare. */
    fun syncNow(context: Context) {
        val connected = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            "content-sync-now", ExistingWorkPolicy.KEEP, OneTimeWorkRequestBuilder<SyncWorker>().setConstraints(connected).build(),
        )
    }
}
