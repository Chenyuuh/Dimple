package com.dimple.journal.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.dimple.journal.data.DimpleDatabase
import com.dimple.journal.data.SettingsStore
import com.dimple.journal.domain.Clock
import kotlinx.coroutines.flow.first
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * 每天固定时间看一眼：今天有照片吗？
 * 有就安静过去，没有才发一条通知。用 WorkManager 而不是精确闹钟，
 * 所以会晚几分钟到几十分钟，但不会在国产系统上被后台限制搞死。
 */
class DailyReminder(private val context: Context) {

    fun schedule(hour: Int, minute: Int, replace: Boolean = false) {
        val request = PeriodicWorkRequestBuilder<ReminderWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(delayUntil(hour, minute), TimeUnit.MILLISECONDS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiresBatteryNotLow(true)
                    .build(),
            )
            .addTag(TAG)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            NAME,
            if (replace) ExistingPeriodicWorkPolicy.UPDATE else ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }

    fun cancel() {
        WorkManager.getInstance(context).cancelUniqueWork(NAME)
    }

    private fun delayUntil(hour: Int, minute: Int): Long {
        val now = System.currentTimeMillis()
        val calendar = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (calendar.timeInMillis <= now) {
            calendar.add(Calendar.DAY_OF_YEAR, 1)
        }
        return calendar.timeInMillis - now
    }

    companion object {
        private const val NAME = "dimple_daily_reminder"
        private const val TAG = "daily_reminder"
    }
}

class ReminderWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val enabled = runCatching {
            SettingsStore(applicationContext).flow.first().reminderEnabled
        }.getOrDefault(true)
        if (!enabled) return Result.success()

        val today = Clock.todayEpochDay()
        val count = runCatching {
            DimpleDatabase.get(applicationContext).photoDao().countOfDay(today)
        }.getOrDefault(0)

        if (count == 0) {
            Notifications.showDailyReminder(applicationContext)
        }
        return Result.success()
    }
}
