package xyz.aezdek.lockin.data.sync

import android.content.Context
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.dataStoreFile
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import xyz.aezdek.lockin.data.store.StoreJson

const val DEFAULT_SERVER = "https://study.aezdek.xyz"

data class SyncConfig(val server: String, val token: String?) {
    val ready: Boolean get() = !token.isNullOrBlank() && server.startsWith("https://")
}

@Serializable
private data class StoredConfig(val server: String = DEFAULT_SERVER, val sealedToken: String? = null)

interface SyncConfigStore {
    val config: Flow<SyncConfig>
    suspend fun current(): SyncConfig = config.first()
    suspend fun save(server: String, token: String?)
}

class DataStoreSyncConfigStore(context: Context, private val cipher: TokenCipher) : SyncConfigStore {
    private val store = DataStoreFactory.create(
        serializer = object : Serializer<StoredConfig> {
            override val defaultValue = StoredConfig()
            override suspend fun readFrom(input: InputStream) =
                runCatching { StoreJson.decodeFromString(StoredConfig.serializer(), input.readBytes().decodeToString()) }
                    .getOrDefault(defaultValue)
            override suspend fun writeTo(t: StoredConfig, output: OutputStream) =
                output.write(StoreJson.encodeToString(StoredConfig.serializer(), t).encodeToByteArray())
        },
        produceFile = { context.dataStoreFile("sync-config.json") },
    )

    override val config: Flow<SyncConfig> =
        store.data.map { SyncConfig(it.server, it.sealedToken?.let(cipher::decrypt)) }

    override suspend fun save(server: String, token: String?) {
        val sealed = token?.trim()?.takeIf { it.isNotEmpty() }?.let(cipher::encrypt)
        store.updateData { StoredConfig(normalizeServer(server), sealed) }
    }
}

fun normalizeServer(input: String): String {
    val s = input.trim().trimEnd('/')
    return if (s.contains("://")) s else "https://$s"
}
