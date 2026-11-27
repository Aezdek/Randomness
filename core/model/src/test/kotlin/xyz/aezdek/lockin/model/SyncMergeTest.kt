package xyz.aezdek.lockin.model

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import xyz.aezdek.lockin.model.sync.Entity
import xyz.aezdek.lockin.model.sync.Kinds
import xyz.aezdek.lockin.model.sync.StudyDoc
import xyz.aezdek.lockin.model.sync.SyncResponse

class SyncMergeTest {
    private val block = BLOCKS.first()
    private val phone = StudyDoc(deviceId = "phone")

    @Test fun localEditIsQueuedAndStampedForward() {
        val doc = phone.copy(clock = 5_000).let { Mutations.toggleBlock(it, block, now = 1_000) }
        val e = doc.entities.values.single()
        assertEquals(5_001, e.updatedAt)
        assertEquals(setOf(e.key), doc.outbox)
        assertTrue(StudyState(doc).isDone(block))
    }

    @Test fun acknowledgedEditLeavesOutboxButLaterEditStays() {
        val first = Mutations.toggleBlock(phone, block, 1_000)
        val sent = first.pending()
        val editedInFlight = Mutations.toggleBlock(first, block, 2_000)
        val merged = editedInFlight.merge(sent, SyncResponse(rev = 7, changes = sent), now = 3_000)
        assertEquals(1, merged.outbox.size)
        assertFalse(StudyState(merged).isDone(block))
        assertEquals(7, merged.cursor)

        val clean = first.merge(sent, SyncResponse(rev = 7, changes = sent), now = 3_000)
        assertTrue(clean.outbox.isEmpty())
        assertEquals(3_000L, clean.lastSyncAt)
    }

    @Test fun newerRemoteWinsOlderRemoteLoses() {
        val local = Mutations.toggleBlock(phone, block, 1_000)
        val older = remote(done = false, at = 500)
        val newer = remote(done = false, at = 9_000)
        assertTrue(StudyState(local.merge(emptyList(), SyncResponse(1, listOf(older)), 0)).isDone(block))
        assertFalse(StudyState(local.merge(emptyList(), SyncResponse(2, listOf(newer)), 0)).isDone(block))
    }

    @Test fun tieBreaksOnOriginSoAllDevicesAgree() {
        val a = remote(done = true, at = 10, origin = "a")
        val b = remote(done = false, at = 10, origin = "b")
        assertTrue(b.supersedes(a))
        assertFalse(a.supersedes(b))
    }

    @Test fun deletedTodoStaysDeletedAcrossDevices() {
        var doc = Mutations.addTodo(phone, "t1", "Print paper", Subject.MATHS, 1_000)
        doc = Mutations.removeTodo(doc, "t1", 2_000)
        assertTrue(StudyState(doc).todos.isEmpty())
        val staleAdd = doc.entities.values.single().copy(updatedAt = 1_500, deleted = false, origin = "web")
        assertTrue(StudyState(doc.merge(emptyList(), SyncResponse(3, listOf(staleAdd)), 0)).todos.isEmpty())
    }

    @Test fun csFieldsMergeIndependently() {
        val s = CS_CHAPTERS[1].subtopics[0]
        var phoneDoc = Mutations.cycleConcepts(phone, s, 1_000)
        val webNotes = StudyDoc(deviceId = "web").let { Mutations.setNotes(it, s, "mixes up CSMA/CD", 2_000) }
        phoneDoc = phoneDoc.merge(emptyList(), SyncResponse(4, webNotes.pending()), 3_000)
        val state = StudyState(phoneDoc)
        assertEquals(Concepts.REVISING, state.concepts(s))
        assertEquals("mixes up CSMA/CD", state.notes(s))
    }

    private fun remote(done: Boolean, at: Long, origin: String = "web") =
        Entity(Kinds.BLOCK, block.id, buildJsonObject { put("done", done) }, at, origin)
}
