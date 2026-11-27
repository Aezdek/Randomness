package xyz.aezdek.lockin.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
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

/**
 * Round trip against a running lockin-server. Skipped unless LOCKIN_E2E_URL and LOCKIN_E2E_TOKEN are set:
 *   LOCKIN_E2E_URL=http://127.0.0.1:8787 LOCKIN_E2E_TOKEN=... ./gradlew :core:data:testDebugUnitTest --tests '*LiveServer*'
 */
class LiveServerTest {
    private val url = System.getenv("LOCKIN_E2E_URL")
    private val token = System.getenv("LOCKIN_E2E_TOKEN")

    @Test fun twoPhonesConverge() = runTest {
        assumeTrue(url != null && token != null)
        val phone = Store(StudyDoc(deviceId = "android-e2e-a"))
        val tablet = Store(StudyDoc(deviceId = "android-e2e-b"))
        phone.update { Mutations.toggleBlock(it, BLOCKS[5], System.currentTimeMillis()) }
        phone.update { Mutations.addTodo(it, "from-android", "Added on the phone", null, System.currentTimeMillis()) }

        assertTrue(engine(phone).sync() is SyncOutcome.Synced)
        assertTrue(phone.doc.value.outbox.isEmpty())
        assertTrue(engine(tablet).sync() is SyncOutcome.Synced)

        val s = StudyState(tablet.doc.value)
        assertTrue(s.isDone(BLOCKS[5]))
        assertTrue(s.todos.any { it.text == "Added on the phone" })
        println("tablet sees: " + s.todos.map { it.text } + ", cs 2.1 notes=" + s.notes(xyz.aezdek.lockin.model.CS_CHAPTERS[1].subtopics[0]))
        assertEquals(phone.doc.value.cursor <= tablet.doc.value.cursor, true)
    }

    private fun engine(store: Store) = SyncEngine(
        store,
        object : SyncConfigStore {
            override val config: Flow<SyncConfig> = flowOf(SyncConfig(url!!, token))
            override suspend fun save(server: String, token: String?) = Unit
        },
        SyncClient(), TimeSource(), allowCleartext = true,
    )

    private class Store(initial: StudyDoc) : DocStore {
        val doc = MutableStateFlow(initial)
        override val data: Flow<StudyDoc> = doc
        override suspend fun update(transform: (StudyDoc) -> StudyDoc) = transform(doc.value).also { doc.value = it }
    }
}
