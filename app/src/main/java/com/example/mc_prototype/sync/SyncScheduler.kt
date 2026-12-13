package com.example.mc_prototype.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager

object SyncScheduler {
    // A fixed name so repeated calls don't queue up duplicate jobs (see ExistingWorkPolicy.KEEP).
    private const val WORK_NAME = "nutrition-sync"

    fun enqueue(context: Context) {
        val request = OneTimeWorkRequestBuilder<NutritionSyncWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build(),
            )
            .build()

        // KEEP = if a sync is already queued or running, don't start a second one.
        WorkManager.getInstance(context)
            .enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.KEEP, request)
    }
}
