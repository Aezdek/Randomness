package xyz.aezdek.lockin.model.sync

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/**
 * Everything the app stores on the device: the latest version of every record, which of them
 * still have to reach the server ([outbox]), and how far this device has read the server's log ([cursor]).
 */
@Serializable
data class StudyDoc(
    val deviceId: String = "",
    val entities: Map<String, Entity> = emptyMap(),
    val outbox: Set<String> = emptySet(),
    val cursor: Long = 0,
    /** Highest timestamp written or seen, so local versions always move forward even if the clock goes back. */
    val clock: Long = 0,
    val lastSyncAt: Long? = null,
    val lastError: String? = null,
) {
    operator fun get(kind: String, id: String): Entity? = entities[Entity.keyOf(kind, id)]?.takeUnless { it.deleted }

    fun pending(): List<Entity> = outbox.mapNotNull { entities[it] }

    /** A local edit: a new version stamped later than anything this device has seen, queued for upload. */
    fun write(kind: String, id: String, data: JsonObject, now: Long, deleted: Boolean = false): StudyDoc {
        val stamp = maxOf(now, clock + 1)
        val entity = Entity(kind, id, data, stamp, deviceId, deleted)
        return copy(entities = entities + (entity.key to entity), outbox = outbox + entity.key, clock = stamp)
    }

    /**
     * Folds one sync round trip back in. [sent] is what was uploaded; a record stays queued only if
     * it was edited again while the request was in flight. Remote versions win only when newer.
     */
    fun merge(sent: Collection<Entity>, response: SyncResponse, now: Long): StudyDoc {
        val sentByKey = sent.associateBy { it.key }
        val stillPending = outbox.filterTo(mutableSetOf()) { key -> sentByKey[key]?.let { entities[key] != it } ?: true }
        val merged = entities.toMutableMap()
        var seen = clock
        for (remote in response.changes) {
            if (remote.supersedes(merged[remote.key])) merged[remote.key] = remote
            seen = maxOf(seen, remote.updatedAt)
        }
        return copy(
            entities = merged,
            outbox = stillPending,
            cursor = maxOf(cursor, response.rev),
            clock = seen,
            lastSyncAt = now,
            lastError = null,
        )
    }

    fun failed(message: String): StudyDoc = copy(lastError = message)
}
