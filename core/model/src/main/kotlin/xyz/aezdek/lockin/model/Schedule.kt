package xyz.aezdek.lockin.model

import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

data class Position(val current: Block?, val next: Block?) {
    val focus: Block? get() = current ?: next
}

object Schedule {
    val totalDays: Int = daysBetween(FIRST_DAY, LAST_DAY) + 1

    fun locate(now: LocalDateTime): Position = Position(
        current = BLOCKS.firstOrNull { now >= it.start && now < it.end },
        next = BLOCKS.firstOrNull { it.start > now },
    )

    fun dayNumber(today: LocalDate): Int = (daysBetween(FIRST_DAY, today) + 1).coerceIn(1, totalDays)

    fun blocksOn(date: LocalDate): List<Block> = BLOCKS.filter { it.date == date }

    fun dates(): List<LocalDate> = BLOCKS.map { it.date }.distinct()

    /** Blocks that ended without a tick (not exams, not rest). */
    fun missed(now: LocalDateTime, state: StudyState): List<Block> =
        BLOCKS.filter { it.checkable && it.subject != Subject.EXAM && it.end <= now && !state.isDone(it) }

    fun subjectProgress(subject: Subject, state: StudyState): Double {
        val blocks = BLOCKS.filter { it.subject == subject }
        return if (blocks.isEmpty()) 0.0 else blocks.count(state::isDone).toDouble() / blocks.size
    }

    fun nextExamAfter(date: LocalDate): Subject? = Subject.exams.firstOrNull { it.exam!! > date }

    fun daysBetween(from: LocalDate, to: LocalDate): Int = ChronoUnit.DAYS.between(from, to).toInt()
}

object Format {
    private val longDay = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.UK)
    private val shortDay = DateTimeFormatter.ofPattern("EEE d MMM", Locale.UK)
    private val weekday = DateTimeFormatter.ofPattern("EEEE", Locale.UK)

    fun longDay(d: LocalDate): String = longDay.format(d)
    fun shortDay(d: LocalDate): String = shortDay.format(d)
    fun weekday(d: LocalDate): String = weekday.format(d)
    fun hhmm(hour: Int): String = "%02d:00".format(hour)

    /** Same rounding as the web app: whole minutes, rounded up. */
    fun duration(d: Duration): String {
        val mins = maxOf(0L, (d.toMillis() + 59_999) / 60_000)
        val h = mins / 60
        val m = mins % 60
        return when {
            h > 0 && m > 0 -> "$h h $m min"
            h > 0 -> "$h h"
            else -> "$m min"
        }
    }

    fun whenExam(days: Int): String = when {
        days > 1 -> "$days days"
        days == 1 -> "Tomorrow"
        days == 0 -> "Today"
        else -> "Done"
    }
}
