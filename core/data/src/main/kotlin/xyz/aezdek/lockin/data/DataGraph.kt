package xyz.aezdek.lockin.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import xyz.aezdek.lockin.data.reminders.Reminders
import xyz.aezdek.lockin.data.store.DataStoreDocStore
import xyz.aezdek.lockin.data.sync.DataStoreSyncConfigStore
import xyz.aezdek.lockin.data.sync.KeystoreTokenCipher
import xyz.aezdek.lockin.data.sync.SyncClient
import xyz.aezdek.lockin.data.sync.SyncConfigStore
import xyz.aezdek.lockin.data.sync.SyncEngine
import xyz.aezdek.lockin.data.sync.SyncScheduler

/** The app's object graph. One instance, owned by the Application. */
class DataGraph(context: Context) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val time = TimeSource()
    private val docs = DataStoreDocStore(context)
    val syncConfig: SyncConfigStore = DataStoreSyncConfigStore(context, KeystoreTokenCipher())
    val syncScheduler = SyncScheduler(context)
    val syncEngine = SyncEngine(docs, syncConfig, SyncClient(), time)
    val repository = StudyRepository(docs, time, scope) { syncScheduler.requestSoon() }
    val reminders = Reminders(context, time)
}

interface DataGraphOwner {
    val dataGraph: DataGraph
}

val Context.dataGraph: DataGraph get() = (applicationContext as DataGraphOwner).dataGraph
