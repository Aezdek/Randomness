package xyz.aezdek.famloc.net

import kotlinx.serialization.Serializable
import xyz.aezdek.famloc.data.Role

@Serializable
data class DeviceDto(
    val id: String,
    val name: String,
    val role: Role,
    val online: Boolean = false,
    val lastSeen: String? = null,
)

@Serializable
data class CreateDeviceRequest(val name: String, val role: Role)

@Serializable
data class CreatedDevice(val id: String, val name: String, val role: Role, val token: String)

@Serializable
data class LocateRequest(val ids: List<String>)

@Serializable
data class LocateResult(
    val id: String,
    val name: String,
    val online: Boolean,
    val fresh: Boolean,
    val req: String? = null,
    val blob: String? = null,
    val at: String? = null,
)

@Serializable
data class SocketMessage(val t: String, val req: String? = null, val blob: String? = null)

@Serializable
internal data class ErrorBody(val error: String)
