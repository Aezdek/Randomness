package xyz.aezdek.famloc.data

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import xyz.aezdek.famloc.crypto.KeystoreBox
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CredentialStore @Inject constructor(
    @ApplicationContext context: Context,
    private val json: Json,
) {
    private val file = File(context.noBackupFilesDir, "credentials.bin")
    private val box = KeystoreBox("famloc_credentials")
    private val _state = MutableStateFlow(load())

    val state: StateFlow<Credentials?> = _state.asStateFlow()
    val current: Credentials? get() = _state.value

    @Synchronized
    fun save(credentials: Credentials) {
        val tmp = File(file.path + ".tmp")
        tmp.writeBytes(box.encrypt(json.encodeToString(credentials).encodeToByteArray()))
        check(tmp.renameTo(file)) { "could not store credentials" }
        _state.value = credentials
    }

    @Synchronized
    fun clear() {
        file.delete()
        _state.value = null
    }

    private fun load(): Credentials? = runCatching {
        if (!file.exists()) return null
        json.decodeFromString<Credentials>(box.decrypt(file.readBytes()).decodeToString())
    }.getOrNull()
}
