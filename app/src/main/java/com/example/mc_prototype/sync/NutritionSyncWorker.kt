package com.example.mc_prototype.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.mc_prototype.data.local.AppDatabase
import com.example.mc_prototype.data.remote.Network
import com.example.mc_prototype.data.repository.RecipeRepositoryImpl

// Runs in the background (scheduled by SyncScheduler), looks up nutrition for every
// pending ingredient, and writes the result back to the database.
//
// It builds its own repository by hand instead of having it passed in, because without
// a DI framework (that's Lab 8) WorkManager can only construct a Worker itself, using just
// (context, params). Once Hilt is added, this becomes a one-line @HiltWorker instead.
class NutritionSyncWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val dao = AppDatabase.getInstance(applicationContext).recipeDao()

        val repository = RecipeRepositoryImpl(
            context = applicationContext,
            dao = dao,
            remote = Network.nutritionDataSource,
        )

        val result = repository.syncPending()
        if (result.syncedCount > 0) {
            SyncNotifications.createChannel(applicationContext)
            SyncNotifications.notifySyncComplete(applicationContext, result.syncedCount)
        }
        return if (result.failedCount > 0) Result.retry() else Result.success()
    }
}
