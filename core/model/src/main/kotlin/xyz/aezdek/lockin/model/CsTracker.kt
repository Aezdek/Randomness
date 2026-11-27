package xyz.aezdek.lockin.model

/** "Concepts clear?" column of the 9618 tracker. */
enum class Concepts(val wire: String, val label: String, val score: Double) {
    NONE("none", "Not started", 0.0),
    REVISING("revising", "Revising", 0.5),
    CLEAR("clear", "Clear", 1.0);

    fun next(): Concepts = entries[(ordinal + 1) % entries.size]

    companion object {
        fun of(wire: String?): Concepts? = entries.firstOrNull { it.wire == wire }
    }
}

/** "Topicals practiced?" column of the 9618 tracker. */
enum class Topicals(val wire: String, val label: String, val score: Double) {
    NONE("none", "Not started", 0.0),
    IN_PROGRESS("progress", "In progress", 0.5),
    DONE("done", "Done", 1.0);

    fun next(): Topicals = entries[(ordinal + 1) % entries.size]

    companion object {
        fun of(wire: String?): Topicals? = entries.firstOrNull { it.wire == wire }
    }
}

enum class CsWeight(val label: String) { HIGH("High"), MEDIUM("Medium"), STANDARD("Standard"), CORE("Core") }

sealed interface CsItem { val id: String }

/** One subtopic row. [id] is "chapter.number", e.g. "4.7". */
data class CsSubtopic(override val id: String, val name: String, val defaultConcepts: Concepts) : CsItem

/** The gold "revision checkpoint" row that follows every three subtopics. */
data class CsCheckpoint(override val id: String, val label: String) : CsItem

data class CsChapter(
    val number: Int,
    val name: String,
    val paper: Int,
    val weight: CsWeight,
    val weightNote: String,
    val items: List<CsItem>,
) {
    val subtopics: List<CsSubtopic> get() = items.filterIsInstance<CsSubtopic>()
    val title: String get() = "Ch $number. $name"
}

val CS_CHAPTERS: List<CsChapter> = CS_DATA
