package xyz.aezdek.lockin.model.sync

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/**
 * One synced record. Every edit writes a whole new version; the version with the highest
 * ([updatedAt], [origin]) wins everywhere (last writer wins), so every device and the server
 * settle on the same value no matter the order changes arrive in.
 */
@Serializable
data class Entity(
    val kind: String,
    val id: String,
    val data: JsonObject = JsonObject(emptyMap()),
    val updatedAt: Long,
    val origin: String,
    val deleted: Boolean = false,
) {
    val key: String get() = keyOf(kind, id)

    fun supersedes(other: Entity?): Boolean =
        other == null || updatedAt > other.updatedAt || (updatedAt == other.updatedAt && origin > other.origin)

    companion object {
        fun keyOf(kind: String, id: String) = "$kind:$id"
    }
}

object Kinds {
    const val BLOCK = "block"
    const val TOPIC = "topic"
    const val TODO = "todo"
    /** 9618 tracker field: id is "<subtopic>/concepts", "<subtopic>/topicals", "<subtopic>/notes" or a checkpoint id. */
    const val CS = "cs"
}

@Serializable
data class SyncRequest(val deviceId: String, val since: Long, val changes: List<Entity>)

@Serializable
data class SyncResponse(val rev: Long, val changes: List<Entity> = emptyList(), val more: Boolean = false)
