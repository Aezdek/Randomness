package xyz.aezdek.lockin.data.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import xyz.aezdek.lockin.data.dataGraph

class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        context.dataGraph.reminders.scheduleNext()
        context.dataGraph.syncScheduler.requestSoon(delaySeconds = 0)
    }
}
