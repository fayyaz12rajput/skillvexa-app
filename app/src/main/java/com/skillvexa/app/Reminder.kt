package com.skillvexa.app

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.work.*
import java.util.concurrent.TimeUnit

class DailyReminderWorker(ctx: Context, params: WorkerParameters) : Worker(ctx, params) {
    override fun doWork(): Result {
        val store = Store(applicationContext)
        val pending = store.enrollments().values.filter { it.percent < 100 }
        if (pending.isNotEmpty()) {
            val nm = applicationContext.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel("skillvexa_reminders", "SkillVexa course reminders", NotificationManager.IMPORTANCE_DEFAULT))
            val first = pending.first()
            val notif = NotificationCompat.Builder(applicationContext, "skillvexa_reminders")
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("SkillVexa: Daily progress")
                .setContentText("${first.title} - you have completed ${first.percent}% of this course. Continue learning today on SkillVexa!")
                .setAutoCancel(true).build()
            try { nm.notify(1001, notif) } catch (e: SecurityException) { }
        }
        return Result.success()
    }
    companion object {
        fun schedule(ctx: Context) {
            val req = PeriodicWorkRequestBuilder<DailyReminderWorker>(1, TimeUnit.DAYS)
                .setInitialDelay(1, TimeUnit.DAYS).build()
            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("skillvexa_daily", ExistingPeriodicWorkPolicy.KEEP, req)
        }
    }
}

