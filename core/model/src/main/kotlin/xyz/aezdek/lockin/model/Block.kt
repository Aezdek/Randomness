package xyz.aezdek.lockin.model

import java.time.LocalDate
import java.time.LocalDateTime

data class Slot(val name: String, val start: Int, val end: Int)

val SLOTS = listOf(
    Slot("Morning", 9, 12),
    Slot("Afternoon", 14, 17),
    Slot("Evening", 19, 22),
)

/** One study block. [id] matches the web app ("2026-11-28-0") so ticks sync between both. */
data class Block(val id: String, val date: LocalDate, val slot: Slot, val subject: Subject, val task: String) {
    val checkable: Boolean get() = subject != Subject.REST
    val start: LocalDateTime get() = date.atTime(slot.start, 0)
    val end: LocalDateTime get() = date.atTime(slot.end, 0)
}

val BLOCKS: List<Block> = PLAN.flatMap { (date, items) ->
    val day = LocalDate.parse(date)
    items.mapIndexed { i, (subject, task) ->
        Block("$date-$i", day, SLOTS[i], Subject.fromLabel(subject)!!, task)
    }
}

val FIRST_DAY: LocalDate = BLOCKS.first().date
val LAST_DAY: LocalDate = BLOCKS.last().date
