package xyz.aezdek.famloc.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import xyz.aezdek.famloc.data.Credentials
import xyz.aezdek.famloc.data.Role
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

class ApiException(val code: Int, message: String) : IOException(message)

@Singleton
class FamLocApi @Inject constructor(
    private val http: OkHttpClient,
    private val json: Json,
) {
    suspend fun me(server: String, token: String): DeviceDto =
        json.decodeFromString(call(server, token, "GET", "/api/me", null))

    suspend fun devices(c: Credentials): List<DeviceDto> =
        json.decodeFromString(call(c.server, c.token, "GET", "/api/devices", null))

    suspend fun createDevice(c: Credentials, name: String, role: Role): CreatedDevice =
        json.decodeFromString(call(c.server, c.token, "POST", "/api/devices", json.encodeToString(CreateDeviceRequest(name, role))))

    suspend fun revoke(c: Credentials, id: String) {
        call(c.server, c.token, "DELETE", "/api/devices/$id", null)
    }

    suspend fun locate(c: Credentials, ids: List<String> = emptyList()): List<LocateResult> =
        json.decodeFromString(call(c.server, c.token, "POST", "/api/locate", json.encodeToString(LocateRequest(ids))))

    private suspend fun call(server: String, token: String, method: String, path: String, body: String?): String =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url(server.trimEnd('/') + path)
                .header("Authorization", "Bearer $token")
                .method(method, body?.toRequestBody(JSON))
                .build()
            http.newCall(request).execute().use { resp ->
                val text = resp.body.string()
                if (!resp.isSuccessful) {
                    val msg = runCatching { json.decodeFromString<ErrorBody>(text).error }.getOrNull()
                    throw ApiException(resp.code, msg ?: "Server said ${resp.code}")
                }
                text
            }
        }

    private companion object {
        val JSON = "application/json".toMediaType()
    }
}
