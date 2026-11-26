package xyz.aezdek.famloc.locate

import kotlinx.serialization.json.Json
import xyz.aezdek.famloc.crypto.FamilyCipher
import xyz.aezdek.famloc.data.Pairing
import java.util.Base64
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LocationCodec @Inject constructor(private val json: Json) {

    fun seal(familyKey: String, deviceId: String, req: String, payload: LocationPayload): String {
        val sealed = FamilyCipher.seal(
            Pairing.decodeKey(familyKey),
            json.encodeToString(payload).encodeToByteArray(),
            FamilyCipher.aad(deviceId, req),
        )
        return Base64.getEncoder().encodeToString(sealed)
    }

    /** Null when the blob was tampered with, swapped between devices, or sealed with another key. */
    fun open(familyKey: String, deviceId: String, req: String, blob: String): LocationPayload? = runCatching {
        val plain = FamilyCipher.open(Pairing.decodeKey(familyKey), Base64.getDecoder().decode(blob), FamilyCipher.aad(deviceId, req))
        json.decodeFromString<LocationPayload>(plain.decodeToString())
    }.getOrNull()
}
