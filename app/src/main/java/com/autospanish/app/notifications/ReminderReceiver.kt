package com.autospanish.app.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.autospanish.app.AutoSpanishApp
import com.autospanish.app.MainActivity
import com.autospanish.app.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != Intent.ACTION_BOOT_COMPLETED && action != ReminderScheduler.ACTION_DAILY_REMINDER) {
            return
        }
        val app = context.applicationContext as? AutoSpanishApp ?: return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val enabled = app.settingsDataStore.reminderEnabled.first()
                if (!enabled) {
                    ReminderScheduler.cancel(context)
                    return@launch
                }
                val hour = app.settingsDataStore.reminderHour.first()
                val minute = app.settingsDataStore.reminderMinute.first()
                ReminderScheduler.schedule(context, hour, minute)

                if (action == Intent.ACTION_BOOT_COMPLETED) return@launch

                val dueCount = app.database.wordDao().countDueOnce(System.currentTimeMillis())
                if (dueCount > 0) {
                    postDueNotification(context, dueCount)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun postDueNotification(context: Context, dueCount: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.reminder_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        )
        manager.createNotificationChannel(channel)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val body = context.resources.getQuantityString(R.plurals.reminder_cards_due, dueCount, dueCount)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(body)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()
        manager.notify(NOTIFICATION_ID, notification)
    }

    companion object {
        const val CHANNEL_ID = "autospanish_daily_reminder"
        private const val NOTIFICATION_ID = 1001

        internal fun isAllowedAction(action: String?): Boolean =
            action == Intent.ACTION_BOOT_COMPLETED || action == ReminderScheduler.ACTION_DAILY_REMINDER
    }
}
