package xyz.aezdek.lockin.data.reminders

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import xyz.aezdek.lockin.data.TimeSource
import xyz.aezdek.lockin.model.BLOCKS
import xyz.aezdek.lockin.model.Block
import xyz.aezdek.lockin.model.Subject

/**
 * A notification ten minutes before each study block. Only the next alarm is ever set; when it fires,
 * the receiver sets the one after. Boot, time and time-zone changes set it again.
 */
class Reminders(private val context: Context, private val time: TimeSource) {
    private val alarms = context.getSystemService(AlarmManager::class.java)

    fun nextBlock(): Block? {
        val now = time.now()
        return BLOCKS.firstOrNull { it.subject != Subject.REST && it.start.minusMinutes(LEAD_MIN) > now }
    }

    fun scheduleNext() {
        ensureChannel(context)
        val pending = pendingIntent(null)
        alarms.cancel(pending)
        val block = nextBlock() ?: return
        val at = block.start.minusMinutes(LEAD_MIN).atZone(time.zone).toInstant().toEpochMilli()
        val intent = pendingIntent(block.id)
        val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()
        if (exact) alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
        else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
    }

    private fun pendingIntent(blockId: String?): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java)
        if (blockId != null) intent.putExtra(ReminderReceiver.EXTRA_BLOCK, blockId)
        return PendingIntent.getBroadcast(
            context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val LEAD_MIN = 10L
        const val CHANNEL = "blocks"

        fun ensureChannel(context: Context) {
            val nm = context.getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel(CHANNEL) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL, "Study blocks", NotificationManager.IMPORTANCE_HIGH).apply {
                        description = "A heads-up ten minutes before each block and exam"
                    },
                )
            }
        }

        fun title(b: Block) = if (b.subject == Subject.EXAM) "${b.task} in $LEAD_MIN min" else "${b.subject.label} in $LEAD_MIN min"
        fun body(b: Block) = if (b.subject == Subject.EXAM) "Water, pens, calculator. You’ve got this." else "${b.task}. Phone away."
    }
}
