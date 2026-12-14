package com.fadileledath.runtimeinsights

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.fadileledath.runtimeinsights.data.UsageCollector
import com.fadileledath.runtimeinsights.data.UsageDatabase
import com.fadileledath.runtimeinsights.data.UsageStatsRepository
import java.util.concurrent.TimeUnit

class UsageCollectionWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val context = applicationContext
        UsageCollector(UsageStatsRepository(context), UsageDatabase.get(context).usageSessionDao()).collect()
        return Result.success()
    }
    companion object {
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<UsageCollectionWorker>(15, TimeUnit.MINUTES).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork("usage_collection", ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
