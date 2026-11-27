package xyz.aezdek.lockin

import java.time.LocalDateTime
import xyz.aezdek.lockin.model.BLOCKS
import xyz.aezdek.lockin.model.CS_CHAPTERS
import xyz.aezdek.lockin.model.Mutations
import xyz.aezdek.lockin.model.StudyState
import xyz.aezdek.lockin.model.Subject
import xyz.aezdek.lockin.model.TOPICS
import xyz.aezdek.lockin.model.sync.StudyDoc

object Fixtures {
    /** Sunday 29 Nov, mid-afternoon: one block ticked, one missed, a few to-dos. */
    val now: LocalDateTime = LocalDateTime.of(2026, 11, 29, 15, 20)

    fun doc(): StudyDoc {
        var d = StudyDoc(deviceId = "android-test")
        d = Mutations.toggleBlock(d, BLOCKS.first { it.id == "2026-11-28-0" }, 1)
        d = Mutations.toggleBlock(d, BLOCKS.first { it.id == "2026-11-28-2" }, 2)
        d = Mutations.toggleBlock(d, BLOCKS.first { it.id == "2026-11-29-0" }, 3)
        d = Mutations.addTodo(d, "a", "Ask Sir about projectile range question", Subject.PHYSICS, 10)
        d = Mutations.addTodo(d, "b", "Print Maths 2023 paper 12", Subject.MATHS, 11)
        d = Mutations.addTodo(d, "c", "Buy a new calculator battery", null, 12)
        d = Mutations.toggleTodo(d, "c", 13)
        d = Mutations.cycleTopic(d, TOPICS.getValue(Subject.MATHS)[1], 14)
        val ch2 = CS_CHAPTERS[1]
        d = Mutations.cycleConcepts(d, ch2.subtopics[0], 15)
        d = Mutations.cycleTopicals(d, ch2.subtopics[0], 16)
        d = Mutations.setNotes(d, ch2.subtopics[0], "Mixes up switch vs router", 17)
        d = Mutations.toggleCheckpoint(d, ch2.items[3] as xyz.aezdek.lockin.model.CsCheckpoint, 18)
        return d.copy(lastSyncAt = null)
    }

    fun state() = StudyState(doc())
}
