package xyz.aezdek.lockin.model

enum class TopicStatus(val wire: String, val label: String, val score: Double) {
    NONE("none", "Not started", 0.0),
    SHAKY("shaky", "Shaky", 0.5),
    DONE("done", "Done", 1.0);

    fun next(): TopicStatus = when (this) { NONE -> SHAKY; SHAKY -> DONE; DONE -> NONE }

    companion object {
        fun of(wire: String?): TopicStatus? = entries.firstOrNull { it.wire == wire }
    }
}

data class Topic(val subject: Subject, val name: String, val default: TopicStatus) {
    /** Sync id, same as the web app's "Subject/Name" key. */
    val id: String get() = "${subject.label}/$name"
}

/** Maths, Physics and Stats topics. Comp Sci has its own chapter tracker, see [CS_CHAPTERS]. */
val TOPICS: Map<Subject, List<Topic>> = linkedMapOf(
    Subject.MATHS to listOf(
        "Quadratics" to TopicStatus.DONE,
        "Functions" to TopicStatus.NONE,
        "Coordinate geometry" to TopicStatus.DONE,
        "Circular measure" to TopicStatus.DONE,
        "Trigonometry" to TopicStatus.SHAKY,
    ),
    Subject.PHYSICS to listOf(
        "Kinematics" to TopicStatus.NONE,
        "Projectiles" to TopicStatus.NONE,
        "Dynamics" to TopicStatus.SHAKY,
        "Momentum" to TopicStatus.DONE,
        "Forces, density, pressure" to TopicStatus.NONE,
        "Work, energy, power" to TopicStatus.SHAKY,
        "Deformation of solids" to TopicStatus.NONE,
    ),
    Subject.STATS to listOf(
        "Representation of data" to TopicStatus.NONE,
        "Permutations and combinations" to TopicStatus.NONE,
        "Probability" to TopicStatus.NONE,
        "Discrete random variables" to TopicStatus.NONE,
        "Normal distribution" to TopicStatus.NONE,
    ),
).mapValues { (subject, list) -> list.map { (name, status) -> Topic(subject, name, status) } }
