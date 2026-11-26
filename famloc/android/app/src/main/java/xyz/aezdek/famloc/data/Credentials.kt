package xyz.aezdek.famloc.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class Role {
    @SerialName("admin") ADMIN,
    @SerialName("member") MEMBER,
}

@Serializable
data class Credentials(
    val server: String,
    val deviceId: String,
    val token: String,
    val familyKey: String,
    val role: Role,
    val name: String,
) {
    val isAdmin: Boolean get() = role == Role.ADMIN
}
