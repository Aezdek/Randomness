package xyz.aezdek.lockin

import android.app.Application
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.work.Configuration
import xyz.aezdek.lockin.data.DataGraph
import xyz.aezdek.lockin.data.DataGraphOwner

class LockInApplication : Application(), DataGraphOwner, Configuration.Provider {
    override val dataGraph: DataGraph by lazy { DataGraph(this) }

    override val workManagerConfiguration: Configuration get() = Configuration.Builder().build()

    override fun onCreate() {
        super.onCreate()
        dataGraph.syncScheduler.ensurePeriodic()
        dataGraph.reminders.scheduleNext()
        // Every time the app comes to the front: pull what other devices changed, push anything left over.
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                dataGraph.syncScheduler.requestSoon(delaySeconds = 0)
            }
        })
    }
}
