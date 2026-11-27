package xyz.aezdek.lockin.data.sync

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import xyz.aezdek.lockin.data.TimeSource
import xyz.aezdek.lockin.data.store.DocStore
import xyz.aezdek.lockin.model.sync.SyncRequest

sealed interface SyncOutcome {
    data class Synced(val pushed: Int, val pulled: Int) : SyncOutcome
    data object NotConfigured : SyncOutcome
    /** Worth retrying later (offline, server down). Local data is untouched. */
    data class Retry(val reason: String) : SyncOutcome
    /** Won't fix itself (bad token). */
    data class Failed(val reason: String) : SyncOutcome
}

/**
 * Pushes the outbox and pulls everything newer than the cursor in one round trip, repeating while the
 * server says there is more. Safe to call from anywhere at any time: runs are serialised, a request lost
 * halfway is simply sent again (the server ignores versions it already has).
 */
class SyncEngine(
    private val store: DocStore,
    private val configs: SyncConfigStore,
    private val client: SyncClient,
    private val time: TimeSource,
    private val allowCleartext: Boolean = false,
) {
    private val mutex = Mutex()

    suspend fun sync(): SyncOutcome = mutex.withLock {
        val config = configs.current()
        if (config.token.isNullOrBlank()) return SyncOutcome.NotConfigured
        var pushed = 0
        var pulled = 0
        try {
            do {
                val doc = store.update { it } // also persists a freshly minted device id
                val sent = doc.pending()
                val response = client.sync(config, SyncRequest(doc.deviceId, doc.cursor, sent), allowCleartext)
                store.update { it.merge(sent, response, time.millis()) }
                pushed += sent.size
                pulled += response.changes.size
            } while (response.more)
            SyncOutcome.Synced(pushed, pulled)
        } catch (e: SyncFailure) {
            store.update { it.failed(e.message.orEmpty()) }
            when (e) {
                is SyncFailure.Offline, is SyncFailure.Server -> SyncOutcome.Retry(e.message.orEmpty())
                is SyncFailure.NotConfigured -> SyncOutcome.NotConfigured
                else -> SyncOutcome.Failed(e.message.orEmpty())
            }
        } catch (e: kotlinx.serialization.SerializationException) {
            store.update { it.failed("Unexpected reply from the server.") }
            SyncOutcome.Retry("Unexpected reply from the server.")
        }
    }
}
