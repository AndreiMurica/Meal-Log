package com.example.mc_prototype.sync

import androidx.work.ListenableWorker.Result
import androidx.work.WorkerParameters
import com.example.mc_prototype.data.repository.RecipeRepository
import com.example.mc_prototype.data.repository.SyncResult
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** Tests only the worker's decision: success, retry or failure. The repository is mocked. */
class NutritionSyncWorkerTest {

    private suspend fun runWorker(shouldRetry: Boolean, failedCount: Int = 0, attempt: Int = 0): Result {
        val repository = mockk<RecipeRepository>()
        coEvery { repository.syncPending() } returns SyncResult(0, failedCount, shouldRetry)
        val params = mockk<WorkerParameters>(relaxed = true)
        every { params.runAttemptCount } returns attempt
        return NutritionSyncWorker(mockk(relaxed = true), params, repository).doWork()
    }

    @Test
    fun `not found does not cause a retry`() = runTest {
        assertEquals(Result.success(), runWorker(shouldRetry = false, failedCount = 1))
    }

    @Test
    fun `an error causes a retry`() = runTest {
        assertEquals(Result.retry(), runWorker(shouldRetry = true, attempt = 0))
    }

    @Test
    fun `gives up after the maximum number of retries`() = runTest {
        assertEquals(Result.retry(), runWorker(shouldRetry = true, attempt = 4))
        assertEquals(Result.failure(), runWorker(shouldRetry = true, attempt = 5))
    }
}
