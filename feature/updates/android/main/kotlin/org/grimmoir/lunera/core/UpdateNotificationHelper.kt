package org.grimmoir.lunera.core

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import org.grimmoir.lunera.MainActivity
import org.grimmoir.lunera.core.updater.*
import org.grimmoir.lunera.R

object UpdateNotificationHelper {
    private const val CHANNEL_ID = "updates"
    private const val NOTIFICATION_ID = 1001

    fun cancelUpdateNotification(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }

    fun showUpdateNotification(context: Context, versionName: String, preview: Boolean, code: Int = 0): Boolean {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        val nm = context.getSystemService(NotificationManager::class.java)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.app_updates_title),
                NotificationManager.IMPORTANCE_DEFAULT
            )
            nm.createNotificationChannel(channel)
        }

        if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(CHANNEL_ID)?.importance == NotificationManager.IMPORTANCE_NONE) return false
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val open = Intent(context, MainActivity::class.java).setAction(UpdateReminders.OPEN)
            .putExtra("version", versionName)
        val pending = PendingIntent.getActivity(context, NOTIFICATION_ID, open, flags)
        val update = PendingIntent.getActivity(context, NOTIFICATION_ID,
            Intent(context, UpdateActionActivity::class.java).putExtra("version", versionName), flags)
        val later = PendingIntent.getBroadcast(context, NOTIFICATION_ID,
            Intent(context, SnoozeUpdateReceiver::class.java).putExtra("version", ReminderPolicy.key(versionName, code)), flags)

        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.lunera_notification)
            .setContentTitle("Lunera " + ReminderPolicy.labelWithBuild(versionName, code))
            .setContentText(ReminderPolicy.label(preview) + " available")
            .addAction(0, "Later", later)
            .addAction(0, "Update", update)
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        ) {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notif)
            return true
        }
        return false
    }

    fun showOpenAfterUpdate(context: Context, launch: Intent, id: Int) {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val system = context.getSystemService(NotificationManager::class.java) ?: return
        system.createNotificationChannel(NotificationChannel(CHANNEL_ID,
            context.getString(R.string.app_updates_title), NotificationManager.IMPORTANCE_DEFAULT))
        if (system.getNotificationChannel(CHANNEL_ID)?.importance == NotificationManager.IMPORTANCE_NONE) return
        val open = PendingIntent.getActivity(context, id, launch,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        manager.notify(id, NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.lunera_notification)
            .setContentTitle("Lunera updated")
            .setContentText("Open Lunera to see what’s new.")
            .setSilent(true).setOnlyAlertOnce(true).setAutoCancel(true)
            .setContentIntent(open).build())
    }
}
