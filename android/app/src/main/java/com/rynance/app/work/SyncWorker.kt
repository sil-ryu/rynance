package com.rynance.app.work

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.rynance.app.RynanceApp
import com.rynance.app.data.remote.ApiErrorCode
import com.rynance.app.data.remote.ApiResult
import com.rynance.app.data.remote.getOrNull
import com.rynance.app.domain.model.SafeSpend
import java.time.LocalDate
import java.util.concurrent.TimeUnit

/**
 * Every 12h: `POST /bank/sync`, then notify about new income allocations and, at most once a
 * day, when the daily safe spend has dropped low.
 */
class SyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as RynanceApp).container
        if (container.prefs.currentToken().isNullOrBlank()) return Result.success()
        val finance = container.financeRepository

        when (val sync = finance.syncBank()) {
            is ApiResult.Failure -> {
                val transient = sync.error.code == ApiErrorCode.NETWORK || sync.error.code == ApiErrorCode.INTERNAL
                return if (transient && runAttemptCount < MAX_RETRIES) Result.retry() else Result.success()
            }
            is ApiResult.Success -> {
                if (sync.data.allocations.isNotEmpty()) {
                    Notifications.notifyAllocations(applicationContext, sync.data.allocations)
                }
            }
        }

        val dashboard = finance.dashboard().getOrNull() ?: return Result.success()
        val month = dashboard.month
        if (SafeSpend.isLow(month.dailySafeSpendMinor, month.allowanceBudgetMinor)) {
            val today = LocalDate.now().toString()
            if (container.prefs.lastLowAlertDate() != today) {
                Notifications.notifyLowSafeSpend(applicationContext, month.dailySafeSpendMinor, month.daysUntilPayday)
                container.prefs.setLastLowAlertDate(today)
            }
        }
        return Result.success()
    }

    private companion object {
        const val MAX_RETRIES = 3
    }
}

object SyncScheduler {
    private const val UNIQUE_NAME = "rynance-bank-sync"

    fun schedulePeriodic(context: Context) {
        val request = PeriodicWorkRequestBuilder<SyncWorker>(12, TimeUnit.HOURS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build(),
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            UNIQUE_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }
}
