package xyz.aezdek.lockin.model

import java.time.LocalDate

enum class Subject(val label: String, val key: String, val exam: LocalDate? = null, val examName: String? = null) {
    MATHS("Maths", "maths", LocalDate.of(2026, 12, 6), "Maths P1"),
    PHYSICS("Physics", "physics", LocalDate.of(2026, 12, 9), "Physics"),
    CS("Comp Sci", "cs", LocalDate.of(2026, 12, 14), "Comp Sci P1"),
    STATS("Stats", "stats", LocalDate.of(2026, 12, 16), "Stats S1"),
    EXAM("Exam", "exam"),
    REST("Rest", "rest");

    companion object {
        val studied = listOf(MATHS, PHYSICS, CS, STATS)
        val exams = entries.filter { it.exam != null }
        fun fromLabel(label: String?): Subject? = entries.firstOrNull { it.label == label }
    }
}
