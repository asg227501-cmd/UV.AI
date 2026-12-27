package com.example.services

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.data.AppRepository
import com.example.data.ScheduledMessageEntity

class ScheduledAlarmManager(
    private val context: Context,
    private val repository: AppRepository
) {
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun schedule(item: ScheduledMessageEntity): Boolean {
        val intent = Intent(context, ScheduledMessageReceiver::class.java).apply {
            putExtra(EXTRA_MESSAGE_ID, item.id)
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            item.id.toInt(),
            intent,
            flags
        )
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        item.scheduledTimeMillis,
                        pendingIntent
                    )
                } else {
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        item.scheduledTimeMillis,
                        pendingIntent
                    )
                }
            } else {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    item.scheduledTimeMillis,
                    pendingIntent
                )
            }
            repository.log("INFO", "Scheduler", "Alarm set for #${item.id} (${item.contactName}) at ${item.scheduledTimeMillis}")
            true
        } catch (e: Exception) {
            repository.log("ERROR", "Scheduler", "Failed to schedule alarm #${item.id}: ${e.message}")
            false
        }
    }

    fun cancel(messageId: Long) {
        val intent = Intent(context, ScheduledMessageReceiver::class.java)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            messageId.toInt(),
            intent,
            flags
        )
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
        repository.log("INFO", "Scheduler", "Alarm cancelled for #$messageId")
    }

    suspend fun restorePendingAlarms(): Int {
        val now = System.currentTimeMillis()
        val pending = repository.getPendingScheduledMessages()
        var restored = 0
        for (item in pending) {
            if (item.scheduledTimeMillis > now) {
                if (schedule(item)) restored++
            } else {
                // Fire immediately with a short nudge if missed while powered off
                val rescheduled = item.copy(scheduledTimeMillis = now + 5_000L)
                if (schedule(rescheduled)) restored++
            }
        }
        repository.log("INFO", "Scheduler", "Restored $restored scheduled WhatsApp alarm(s)")
        return restored
    }

    companion object {
        const val EXTRA_MESSAGE_ID = "extra_scheduled_message_id"
    }
}
