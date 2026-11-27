package xyz.aezdek.lockin.model

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import xyz.aezdek.lockin.model.sync.Kinds
import xyz.aezdek.lockin.model.sync.StudyDoc

data class Todo(val id: String, val text: String, val subject: Subject?, val done: Boolean, val createdAt: Long)

data class SyncStatus(val pending: Int, val lastSyncAt: Long?, val lastError: String?)

/** Read-only view over a [StudyDoc], with the defaults filled in. */
class StudyState(val doc: StudyDoc) {
    fun isDone(block: Block): Boolean = doc[Kinds.BLOCK, block.id]?.bool("done") == true

    fun topic(topic: Topic): TopicStatus = TopicStatus.of(doc[Kinds.TOPIC, topic.id]?.str("status")) ?: topic.default

    fun concepts(s: CsSubtopic): Concepts = Concepts.of(doc[Kinds.CS, "${s.id}/concepts"]?.str("v")) ?: s.defaultConcepts

    fun topicals(s: CsSubtopic): Topicals = Topicals.of(doc[Kinds.CS, "${s.id}/topicals"]?.str("v")) ?: Topicals.NONE

    fun notes(s: CsSubtopic): String = doc[Kinds.CS, "${s.id}/notes"]?.str("v").orEmpty()

    fun revised(c: CsCheckpoint): Boolean = doc[Kinds.CS, c.id]?.bool("v") == true

    fun clearCount(ch: CsChapter): Int = ch.subtopics.count { concepts(it) == Concepts.CLEAR }
    fun topicalsDone(ch: CsChapter): Int = ch.subtopics.count { topicals(it) == Topicals.DONE }

    /** Concepts and topicals both count, so a chapter is 100% when every subtopic is clear and practiced. */
    fun csScore(chapters: List<CsChapter> = CS_CHAPTERS): Double {
        val subs = chapters.flatMap { it.subtopics }
        return if (subs.isEmpty()) 0.0 else subs.sumOf { concepts(it).score + topicals(it).score } / (2.0 * subs.size)
    }

    fun topicScore(subject: Subject): Double {
        val list = TOPICS[subject].orEmpty()
        return if (list.isEmpty()) 0.0 else list.sumOf { topic(it).score } / list.size
    }

    val todos: List<Todo> by lazy {
        doc.entities.values
            .filter { it.kind == Kinds.TODO && !it.deleted }
            .map { e ->
                Todo(
                    id = e.id,
                    text = e.str("text").orEmpty(),
                    subject = Subject.fromLabel(e.str("subject")),
                    done = e.bool("done") == true,
                    createdAt = e.data["createdAt"]?.jsonPrimitive?.longOrNull ?: e.updatedAt,
                )
            }
            .sortedByDescending { it.createdAt }
    }

    val sync: SyncStatus get() = SyncStatus(doc.outbox.size, doc.lastSyncAt, doc.lastError)

    private fun xyz.aezdek.lockin.model.sync.Entity.str(field: String) = data.str(field)
    private fun xyz.aezdek.lockin.model.sync.Entity.bool(field: String) = data.bool(field)
}

internal fun JsonObject.str(field: String): String? = (this[field] as? JsonPrimitive)?.contentOrNull
internal fun JsonObject.bool(field: String): Boolean? = (this[field] as? JsonPrimitive)?.booleanOrNull
