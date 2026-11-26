package xyz.aezdek.famloc.locate

import kotlinx.serialization.Serializable

/** The plaintext inside every encrypted blob. ts is the fix time, so stale fixes are visible. */
@Serializable
data class LocationPayload(
    val lat: Double,
    val lon: Double,
    val acc: Float,
    val ts: Long,
    val bat: Int? = null,
    val charging: Boolean? = null,
)
