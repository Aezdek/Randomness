package xyz.aezdek.famloc

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import xyz.aezdek.famloc.crypto.FamilyCipher
import xyz.aezdek.famloc.data.Pairing
import xyz.aezdek.famloc.locate.LocationCodec
import xyz.aezdek.famloc.locate.LocationPayload
import java.util.Base64

class CryptoTest {
    private val codec = LocationCodec(Json)
    private val key = Pairing.encodeKey(FamilyCipher.newKey())
    private val fix = LocationPayload(lat = 51.5, lon = -0.12, acc = 8f, ts = 1_700_000_000_000, bat = 64, charging = false)

    @Test
    fun roundTrips() {
        val blob = codec.seal(key, "mom", "req1", fix)
        assertEquals(fix, codec.open(key, "mom", "req1", blob))
    }

    @Test
    fun serverCannotSwapDevicesOrRequests() {
        val blob = codec.seal(key, "mom", "req1", fix)
        assertNull(codec.open(key, "kid", "req1", blob))
        assertNull(codec.open(key, "mom", "req2", blob))
    }

    @Test
    fun rejectsWrongKeyAndTampering() {
        val blob = codec.seal(key, "mom", "req1", fix)
        assertNull(codec.open(Pairing.encodeKey(FamilyCipher.newKey()), "mom", "req1", blob))
        val bytes = Base64.getDecoder().decode(blob).also { it[20] = (it[20].toInt() xor 1).toByte() }
        assertNull(codec.open(key, "mom", "req1", Base64.getEncoder().encodeToString(bytes)))
    }

    @Test
    fun sealsAreNotDeterministic() {
        assert(codec.seal(key, "mom", "r", fix) != codec.seal(key, "mom", "r", fix))
    }

    @Test
    fun rejectsShortKeys() {
        assertThrows(IllegalArgumentException::class.java) { FamilyCipher.seal(ByteArray(16), byteArrayOf(1), byteArrayOf()) }
    }
}
