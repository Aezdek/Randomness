package xyz.aezdek.lockin.model

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import xyz.aezdek.lockin.model.sync.Kinds
import xyz.aezdek.lockin.model.sync.StudyDoc

/** Every user action, as a pure edit of the document. Shared by the app and its tests. */
object Mutations {
    fun toggleBlock(doc: StudyDoc, block: Block, now: Long): StudyDoc {
        val done = StudyState(doc).isDone(block)
        return doc.write(Kinds.BLOCK, block.id, buildJsonObject { put("done", !done); put("at", now) }, now)
    }

    fun cycleTopic(doc: StudyDoc, topic: Topic, now: Long): StudyDoc {
        val next = StudyState(doc).topic(topic).next()
        return doc.write(Kinds.TOPIC, topic.id, buildJsonObject { put("status", next.wire) }, now)
    }

    fun cycleConcepts(doc: StudyDoc, s: CsSubtopic, now: Long): StudyDoc =
        doc.writeCs("${s.id}/concepts", JsonPrimitive(StudyState(doc).concepts(s).next().wire), now)

    fun cycleTopicals(doc: StudyDoc, s: CsSubtopic, now: Long): StudyDoc =
        doc.writeCs("${s.id}/topicals", JsonPrimitive(StudyState(doc).topicals(s).next().wire), now)

    fun setNotes(doc: StudyDoc, s: CsSubtopic, text: String, now: Long): StudyDoc =
        if (StudyState(doc).notes(s) == text) doc else doc.writeCs("${s.id}/notes", JsonPrimitive(text.take(2000)), now)

    fun toggleCheckpoint(doc: StudyDoc, c: CsCheckpoint, now: Long): StudyDoc =
        doc.writeCs(c.id, JsonPrimitive(!StudyState(doc).revised(c)), now)

    fun addTodo(doc: StudyDoc, id: String, text: String, subject: Subject?, now: Long): StudyDoc =
        doc.writeTodo(Todo(id, text.trim().take(140), subject, done = false, createdAt = now), now)

    fun toggleTodo(doc: StudyDoc, id: String, now: Long): StudyDoc {
        val todo = StudyState(doc).todos.firstOrNull { it.id == id } ?: return doc
        return doc.writeTodo(todo.copy(done = !todo.done), now)
    }

    fun removeTodo(doc: StudyDoc, id: String, now: Long): StudyDoc {
        val todo = StudyState(doc).todos.firstOrNull { it.id == id } ?: return doc
        return doc.write(Kinds.TODO, todo.id, todoJson(todo), now, deleted = true)
    }

    fun clearDoneTodos(doc: StudyDoc, now: Long): StudyDoc =
        StudyState(doc).todos.filter { it.done }.fold(doc) { d, t -> removeTodo(d, t.id, now) }

    private fun StudyDoc.writeCs(id: String, value: JsonPrimitive, now: Long) =
        write(Kinds.CS, id, buildJsonObject { put("v", value) }, now)

    private fun StudyDoc.writeTodo(todo: Todo, now: Long) = write(Kinds.TODO, todo.id, todoJson(todo), now)

    private fun todoJson(t: Todo) = buildJsonObject {
        put("text", t.text)
        put("subject", t.subject?.label)
        put("done", t.done)
        put("createdAt", t.createdAt)
    }
}
