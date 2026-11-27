package xyz.aezdek.lockin.data

import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import xyz.aezdek.lockin.data.store.DocStore
import xyz.aezdek.lockin.model.Block
import xyz.aezdek.lockin.model.CsCheckpoint
import xyz.aezdek.lockin.model.CsSubtopic
import xyz.aezdek.lockin.model.Mutations
import xyz.aezdek.lockin.model.StudyState
import xyz.aezdek.lockin.model.Subject
import xyz.aezdek.lockin.model.Topic
import xyz.aezdek.lockin.model.sync.StudyDoc

/** Every edit lands on the device first, then [onLocalChange] queues it for the server. */
class StudyRepository(
    private val store: DocStore,
    private val time: TimeSource,
    private val scope: CoroutineScope,
    private val onLocalChange: () -> Unit,
) {
    val state: StateFlow<StudyState> = store.data
        .map(::StudyState)
        .stateIn(scope, SharingStarted.Eagerly, StudyState(StudyDoc()))

    fun toggleBlock(block: Block) = edit { Mutations.toggleBlock(it, block, time.millis()) }
    fun cycleTopic(topic: Topic) = edit { Mutations.cycleTopic(it, topic, time.millis()) }
    fun cycleConcepts(s: CsSubtopic) = edit { Mutations.cycleConcepts(it, s, time.millis()) }
    fun cycleTopicals(s: CsSubtopic) = edit { Mutations.cycleTopicals(it, s, time.millis()) }
    fun setNotes(s: CsSubtopic, text: String) = edit { Mutations.setNotes(it, s, text, time.millis()) }
    fun toggleCheckpoint(c: CsCheckpoint) = edit { Mutations.toggleCheckpoint(it, c, time.millis()) }
    fun addTodo(text: String, subject: Subject?) =
        edit { Mutations.addTodo(it, UUID.randomUUID().toString().take(12), text, subject, time.millis()) }
    fun toggleTodo(id: String) = edit { Mutations.toggleTodo(it, id, time.millis()) }
    fun removeTodo(id: String) = edit { Mutations.removeTodo(it, id, time.millis()) }
    fun clearDoneTodos() = edit { Mutations.clearDoneTodos(it, time.millis()) }

    private fun edit(change: (StudyDoc) -> StudyDoc) {
        scope.launch {
            store.update(change)
            onLocalChange()
        }
    }
}
