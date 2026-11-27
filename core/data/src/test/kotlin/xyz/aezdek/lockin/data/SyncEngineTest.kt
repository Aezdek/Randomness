package xyz.aezdek.lockin.data

import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import xyz.aezdek.lockin.data.store.DocStore
import xyz.aezdek.lockin.data.sync.SyncClient
import xyz.aezdek.lockin.data.sync.SyncConfig
import xyz.aezdek.lockin.data.sync.SyncConfigStore
import xyz.aezdek.lockin.data.sync.SyncEngine
import xyz.aezdek.lockin.data.sync.SyncOutcome
import xyz.aezdek.lockin.model.BLOCKS
import xyz.aezdek.lockin.model.Mutations
import xyz.aezdek.lockin.model.StudyState
import xyz.aezdek.lockin.model.sync.StudyDoc
import xyz.aezdek.lockin.model.sync.SyncRequest
import xyz.aezdek.lockin.model.sync.SyncResponse

class SyncEngineTest {
    private val server = MockWebServer()
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val time = TimeSource(Clock.fixed(Instant.ofEpochMilli(50_000), ZoneOffset.UTC))
    private lateinit var store: MemoryStore

    @Before fun setUp() { server.start(); store = MemoryStore(StudyDoc(deviceId = "phone")) }
    @After fun tearDown() = server.close()

    private fun engine(token: String? = "secret") = SyncEngine(
        store,
        object : SyncConfigStore {
            override val config: Flow<SyncConfig> = flowOf(SyncConfig(server.url("/").toString(), token))
            override suspend fun save(server: String, token: String?) = Unit
        },
        SyncClient(),
        time,
        allowCleartext = true,
    )

    @Test fun pushesOutboxAndPagesThroughPulls() = runTest {
        store.update { Mutations.toggleBlock(it, BLOCKS[0], 1_000) }
        val pushed = store.doc.value.pending()
        val remote = Mutations.toggleBlock(StudyDoc(deviceId = "web"), BLOCKS[1], 2_000).pending()
        server.enqueue(ok(SyncResponse(rev = 2, changes = pushed, more = true)))
        server.enqueue(ok(SyncResponse(rev = 3, changes = remote)))

        val outcome = engine().sync()

        assertEquals(SyncOutcome.Synced(pushed = 1, pulled = 2), outcome)
        val first = server.takeRequest()
        assertEquals("Bearer secret", first.headers["Authorization"])
        val body = json.decodeFromString(SyncRequest.serializer(), first.body!!.utf8())
        assertEquals(0L, body.since)
        assertEquals(1, body.changes.size)
        val second = json.decodeFromString(SyncRequest.serializer(), server.takeRequest().body!!.utf8())
        assertEquals(2L, second.since)
        assertTrue(second.changes.isEmpty())
        val state = StudyState(store.doc.value)
        assertTrue(state.isDone(BLOCKS[0]) && state.isDone(BLOCKS[1]))
        assertTrue(store.doc.value.outbox.isEmpty())
        assertEquals(3L, store.doc.value.cursor)
    }

    @Test fun offlineKeepsChangesQueued() = runTest {
        store.update { Mutations.toggleBlock(it, BLOCKS[0], 1_000) }
        server.close()
        val outcome = engine().sync()
        assertTrue(outcome is SyncOutcome.Retry)
        assertEquals(1, store.doc.value.outbox.size)
        assertTrue(store.doc.value.lastError!!.startsWith("Offline"))
    }

    @Test fun badTokenIsNotRetried() = runTest {
        server.enqueue(MockResponse.Builder().code(401).build())
        assertTrue(engine().sync() is SyncOutcome.Failed)
    }

    @Test fun noTokenDoesNothing() = runTest {
        assertEquals(SyncOutcome.NotConfigured, engine(token = null).sync())
        assertEquals(0, server.requestCount)
    }

    private fun ok(r: SyncResponse) =
        MockResponse.Builder().code(200).body(json.encodeToString(SyncResponse.serializer(), r)).build()

    private class MemoryStore(initial: StudyDoc) : DocStore {
        val doc = MutableStateFlow(initial)
        override val data: Flow<StudyDoc> = doc
        override suspend fun update(transform: (StudyDoc) -> StudyDoc): StudyDoc = transform(doc.value).also { doc.value = it }
    }
}
