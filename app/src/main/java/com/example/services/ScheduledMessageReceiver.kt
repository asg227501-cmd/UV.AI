package com.example.services

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationCompat
import com.example.R
import com.example.UvApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ScheduledMessageReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val messageId = intent.getLongExtra(ScheduledAlarmManager.EXTRA_MESSAGE_ID, -1L)
        if (messageId <= 0L) return

        val app = context.applicationContext as? UvApplication ?: return
        val repo = app.container.repository
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val item = repo.getScheduledMessageById(messageId)
                if (item == null || item.status != "SCHEDULED") return@launch

                val digits = item.phoneNumber.replace(Regex("[^0-9]"), "")
                val waUrl = "https://api.whatsapp.com/send?phone=$digits&text=${Uri.encode(item.message)}"
                val waIntent = Intent(Intent.ACTION_VIEW, Uri.parse(waUrl)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    `package` = "com.whatsapp"
                }
                val fallbackIntent = Intent(Intent.ACTION_VIEW, Uri.parse(waUrl)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }

                // Arm accessibility send only when the alarm the user scheduled fires
                if (UvAccessibilityService.isServiceEnabled(context)) {
                    UvAccessibilityService.armCommand(PendingAccessibilityAction.WHATSAPP_SEND)
                }

                val openPendingIntent = PendingIntent.getActivity(
                    context,
                    item.id.toInt() + 1000,
                    waIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                val notif = NotificationCompat.Builder(context, UvApplication.CHANNEL_SCHEDULED_WA)
                    .setSmallIcon(R.mipmap.ic_launcher)
                    .setContentTitle("Scheduled WhatsApp: ${item.contactName}")
                    .setContentText(item.message)
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setAutoCancel(true)
                    .setContentIntent(openPendingIntent)
                    .addAction(0, context.getString(R.string.action_send_now), openPendingIntent)
                    .build()

                val nm = context.getSystemService(NotificationManager::class.java)
                nm?.notify((item.id + 5000).toInt(), notif)

                repo.postNotification(
                    "Scheduled WhatsApp ready",
                    "To ${item.contactName}: ${item.message}"
                )

                // Try opening WhatsApp directly if allowed
                try {
                    if (waIntent.resolveActivity(context.packageManager) != null) {
                        context.startActivity(waIntent)
                    } else {
                        context.startActivity(fallbackIntent)
                    }
                    repo.updateScheduledStatus(item.id, "SENT")
                    repo.log("TOOL", "Scheduler", "Triggered WhatsApp message #${item.id} to ${item.contactName}")
                } catch (e: Exception) {
                    repo.updateScheduledStatus(item.id, "READY")
                    repo.log("WARN", "Scheduler", "Notification posted (background launch blocked): ${e.message}")
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
