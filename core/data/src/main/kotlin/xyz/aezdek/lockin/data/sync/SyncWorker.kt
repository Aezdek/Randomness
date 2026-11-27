package xyz.aezdek.lockin.data.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import xyz.aezdek.lockin.data.dataGraph

class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = when (applicationContext.dataGraph.syncEngine.sync()) {
        is SyncOutcome.Retry -> if (runAttemptCount < 8) Result.retry() else Result.failure()
        else -> Result.success()
    }
}
