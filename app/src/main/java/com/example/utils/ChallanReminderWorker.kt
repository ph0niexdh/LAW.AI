package com.example.utils

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class ChallanReminderWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val challanId = inputData.getString("challan_id") ?: ""
        val violation = inputData.getString("violation") ?: "Traffic Challan"
        val fineStr = inputData.getString("fine") ?: "N/A"
        val daysLeft = inputData.getInt("days_left", 0)

        val title = when {
            daysLeft == 0 -> "🚨 Challan Payment Due TODAY"
            daysLeft == 1 -> "⚠️ Challan Payment Due TOMORROW"
            else -> "📅 Challan Due in $daysLeft Days"
        }
        val text = "Your fine of ₹$fineStr for '$violation' is due. Tap to open LAW.AI and process payment."

        showNotification(applicationContext, title, text, challanId.hashCode())
        return Result.success()
    }

    private fun showNotification(context: Context, title: String, text: String, notificationId: Int) {
        val channelId = "law_ai_reminders"
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Challan Penalties & Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifies about pending e-challans and traffic tickets"
            }
            manager.createNotificationChannel(channel)
        }

        // Use native Android material-styled dialog icon for notifications
        val notification = NotificationCompat.Builder(context, channelId)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(android.R.drawable.stat_sys_warning)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .build()

        manager.notify(notificationId, notification)
    }
}

object ReminderScheduler {
    private const val TAG = "ReminderScheduler"

    /**
     * Schedules 3-days prior, 1-day prior and due-day notifications.
     */
    fun scheduleChallanReminders(context: Context, challanId: String, violation: String, fineAmount: Double, dueDateStr: String) {
        val workManager = WorkManager.getInstance(context)
        val format = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())

        val dueDate: Date = try {
            format.parse(dueDateStr) ?: return
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing due date '$dueDateStr', skipping schedulers", e)
            return
        }

        val nowMs = System.currentTimeMillis()
        val calendar = Calendar.getInstance()

        // Reminder 1: 3 days before
        calendar.time = dueDate
        calendar.add(Calendar.DAY_OF_YEAR, -3)
        calendar.set(Calendar.HOUR_OF_DAY, 9) // 9:00 AM
        val time3DaysBefore = calendar.timeInMillis
        val delay3Days = time3DaysBefore - nowMs
        if (delay3Days > 0) {
            enqueueNotification(workManager, challanId, violation, fineAmount.toString(), 3, delay3Days)
        }

        // Reminder 2: 1 day before
        calendar.time = dueDate
        calendar.add(Calendar.DAY_OF_YEAR, -1) // Reset from previous add
        calendar.set(Calendar.HOUR_OF_DAY, 9)
        val time1DayBefore = calendar.timeInMillis
        val delay1Day = time1DayBefore - nowMs
        if (delay1Day > 0) {
            enqueueNotification(workManager, challanId, violation, fineAmount.toString(), 1, delay1Day)
        }

        // Reminder 3: Due day
        calendar.time = dueDate
        calendar.set(Calendar.HOUR_OF_DAY, 9)
        val timeDueDay = calendar.timeInMillis
        val delayDueDay = timeDueDay - nowMs
        if (delayDueDay > 0) {
            enqueueNotification(workManager, challanId, violation, fineAmount.toString(), 0, delayDueDay)
        }
    }

    private fun enqueueNotification(
        workManager: WorkManager,
        challanId: String,
        violation: String,
        fine: String,
        daysLeft: Int,
        delayMs: Long
    ) {
        val inputData = Data.Builder()
            .putString("challan_id", challanId)
            .putString("violation", violation)
            .putString("fine", fine)
            .putInt("days_left", daysLeft)
            .build()

        val workRequest = OneTimeWorkRequestBuilder<ChallanReminderWorker>()
            .setInputData(inputData)
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .addTag("challan_remind_${challanId}_$daysLeft")
            .build()

        workManager.enqueue(workRequest)
        Log.d(TAG, "Notification enqueued for challan $challanId in $daysLeft days. Delay is ${delayMs / 1000}s")
    }

    /**
     * Cancels all scheduled reminders for a resolved/deleted challan.
     */
    fun cancelRemindersForChallan(context: Context, challanId: String) {
        val workManager = WorkManager.getInstance(context)
        workManager.cancelAllWorkByTag("challan_remind_${challanId}_3")
        workManager.cancelAllWorkByTag("challan_remind_${challanId}_1")
        workManager.cancelAllWorkByTag("challan_remind_${challanId}_0")
        Log.d(TAG, "Cancelled WorkReminders for challan $challanId")
    }
}
