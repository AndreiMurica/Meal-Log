package com.example.mc_prototype.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager

object SyncScheduler {
    // A fixed name so the jobs form one queue and never run at the same time.
    private const val WORK_NAME = "nutrition-sync"

    fun enqueue(context: Context) {
        val request = OneTimeWorkRequestBuilder<NutritionSyncWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build(),
            )
            .build()

        // APPEND_OR_REPLACE = run after the sync that is already queued or running. KEEP would drop
        // this request, and a running sync has already read its list, so it would miss the new
        // recipe. "OR_REPLACE": if the previous job failed, start a new queue instead of failing too.
        WorkManager.getInstance(context)
            .enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
    }
}
