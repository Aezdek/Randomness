package xyz.aezdek.lockin.data.store

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.dataStoreFile
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import xyz.aezdek.lockin.model.sync.StudyDoc

internal val StoreJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

private object StudyDocSerializer : Serializer<StudyDoc> {
    override val defaultValue = StudyDoc()

    override suspend fun readFrom(input: InputStream): StudyDoc = try {
        StoreJson.decodeFromString(StudyDoc.serializer(), input.readBytes().decodeToString())
    } catch (e: SerializationException) {
        throw CorruptionException("Unreadable study data", e)
    }

    override suspend fun writeTo(t: StudyDoc, output: OutputStream) {
        output.write(StoreJson.encodeToString(StudyDoc.serializer(), t).encodeToByteArray())
    }
}

class DataStoreDocStore(context: Context) : DocStore {
    private val store: DataStore<StudyDoc> = DataStoreFactory.create(
        serializer = StudyDocSerializer,
        produceFile = { context.dataStoreFile("study.json") },
    )

    override val data: Flow<StudyDoc> = store.data.map { it.withDeviceId() }

    override suspend fun update(transform: (StudyDoc) -> StudyDoc): StudyDoc =
        store.updateData { transform(it.withDeviceId()) }

    private fun StudyDoc.withDeviceId() =
        if (deviceId.isNotEmpty()) this else copy(deviceId = "android-" + UUID.randomUUID().toString().take(8))
}
