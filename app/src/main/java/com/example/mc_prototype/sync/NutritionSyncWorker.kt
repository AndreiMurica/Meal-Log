package com.example.mc_prototype.sync

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.mc_prototype.data.repository.RecipeRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

// Runs in the background (scheduled by SyncScheduler), looks up nutrition for every
// pending ingredient, and writes the result back to the database.
//
// Assisted injection: WorkManager supplies the @Assisted values, because they exist only when a
// job runs, and Hilt supplies the repository. MealLogApp connects the two.
@HiltWorker
class NutritionSyncWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val repository: RecipeRepository,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val result = repository.syncPending()
        if (result.syncedCount > 0) {
            SyncNotifications.createChannel(applicationContext)
            SyncNotifications.notifySyncComplete(applicationContext, result.syncedCount)
        }
        return when {
            !result.shouldRetry -> Result.success() // FAILED ingredients too: a retry can't fix them
            runAttemptCount < MAX_RETRIES -> Result.retry() // WorkManager waits longer each time
            else -> Result.failure()
        }
    }

    private companion object {
        const val MAX_RETRIES = 5
    }
}
