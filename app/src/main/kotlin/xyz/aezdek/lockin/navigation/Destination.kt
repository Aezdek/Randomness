package xyz.aezdek.lockin.navigation

enum class Destination(val label: String) {
    TODAY("Today"),
    PLAN("Plan"),
    TODO("To-do"),
    TOPICS("Topics"),
    SYNC("Sync"),
    ;

    companion object {
        val tabs = listOf(TODAY, PLAN, TODO, TOPICS)
    }
}
