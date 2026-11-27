package xyz.aezdek.lockin.data.reminders

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.app.PendingIntent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import xyz.aezdek.lockin.data.R
import xyz.aezdek.lockin.data.dataGraph
import xyz.aezdek.lockin.model.BLOCKS

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val block = BLOCKS.firstOrNull { it.id == intent.getStringExtra(EXTRA_BLOCK) }
        if (block != null && canNotify(context)) {
            Reminders.ensureChannel(context)
            val open = context.packageManager.getLaunchIntentForPackage(context.packageName)
                ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            val tap = open?.let {
                PendingIntent.getActivity(context, 1, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            }
            val notification = NotificationCompat.Builder(context, Reminders.CHANNEL)
                .setSmallIcon(R.drawable.ic_stat_lockin)
                .setColor(0xFF2D50E6.toInt())
                .setContentTitle(Reminders.title(block))
                .setContentText(Reminders.body(block))
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(tap)
                .build()
            NotificationManagerCompat.from(context).notify(block.id.hashCode(), notification)
        }
        context.dataGraph.reminders.scheduleNext()
    }

    private fun canNotify(context: Context) =
        android.os.Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    companion object {
        const val EXTRA_BLOCK = "block"
    }
}
