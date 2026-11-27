package xyz.aezdek.lockin.data.sync

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.MediaType.Companion.toMediaType
import xyz.aezdek.lockin.data.store.StoreJson
import xyz.aezdek.lockin.model.sync.SyncRequest
import xyz.aezdek.lockin.model.sync.SyncResponse

sealed class SyncFailure(message: String) : Exception(message) {
    class Offline(cause: IOException) : SyncFailure("Offline. Changes are saved and will sync later.")
    class Unauthorized : SyncFailure("The server rejected the sync token.")
    class Server(code: Int) : SyncFailure("Server error $code.")
    class NotConfigured : SyncFailure("Sync isn't set up.")
    class Insecure : SyncFailure("The server address must start with https://")
}

class SyncClient(
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(false)
        .build(),
) {
    private val jsonType = "application/json".toMediaType()

    suspend fun sync(config: SyncConfig, request: SyncRequest, allowCleartext: Boolean = false): SyncResponse =
        withContext(Dispatchers.IO) {
            val token = config.token?.takeIf { it.isNotBlank() } ?: throw SyncFailure.NotConfigured()
            if (!allowCleartext && !config.server.startsWith("https://")) throw SyncFailure.Insecure()
            val body = StoreJson.encodeToString(SyncRequest.serializer(), request).toRequestBody(jsonType)
            val call = http.newCall(
                Request.Builder()
                    .url(config.server.trimEnd('/') + "/api/sync")
                    .header("Authorization", "Bearer $token")
                    .post(body)
                    .build(),
            )
            val response = try { call.execute() } catch (e: IOException) { throw SyncFailure.Offline(e) }
            response.use {
                when {
                    it.code == 401 || it.code == 403 || it.code in 300..399 -> throw SyncFailure.Unauthorized()
                    !it.isSuccessful -> throw SyncFailure.Server(it.code)
                }
                val text = try { it.body.string() } catch (e: IOException) { throw SyncFailure.Offline(e) }
                StoreJson.decodeFromString(SyncResponse.serializer(), text)
            }
        }
}
