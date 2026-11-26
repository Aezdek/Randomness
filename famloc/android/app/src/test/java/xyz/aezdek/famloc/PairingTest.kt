package xyz.aezdek.famloc

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import xyz.aezdek.famloc.crypto.FamilyCipher
import xyz.aezdek.famloc.data.Pairing
import xyz.aezdek.famloc.data.PairingCode

class PairingTest {
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    @Test
    fun roundTripsWithAndWithoutKey() {
        val withKey = PairingCode(s = "https://loc.example.com", id = "abc", t = "tok", k = Pairing.encodeKey(FamilyCipher.newKey()))
        assertEquals(withKey, Pairing.decode(Pairing.encode(withKey, json), json))
        val bare = withKey.copy(k = null)
        assertEquals(bare, Pairing.decode(Pairing.encode(bare, json), json))
    }

    @Test
    fun readsServerGeneratedCode() {
        // Output of `famloc-server add` for {"v":1,"s":"https://loc.example.com","id":"0011","t":"tok"}.
        val code = Pairing.decode("famloc:eyJ2IjoxLCJzIjoiaHR0cHM6Ly9sb2MuZXhhbXBsZS5jb20iLCJpZCI6IjAwMTEiLCJ0IjoidG9rIn0", json)
        assertEquals("0011", code.id)
        assertEquals(null, code.k)
    }

    @Test
    fun refusesPlainHttpAndJunk() {
        val http = PairingCode(s = "http://192.168.1.5:8080", id = "a", t = "b")
        assertThrows(IllegalArgumentException::class.java) { Pairing.decode(Pairing.encode(http, json), json) }
        assertThrows(IllegalArgumentException::class.java) { Pairing.decode("https://evil.example", json) }
        assertThrows(IllegalArgumentException::class.java) { Pairing.decode("famloc:!!!", json) }
        val badKey = PairingCode(s = "https://x", id = "a", t = "b", k = "c2hvcnQ=")
        assertThrows(IllegalArgumentException::class.java) { Pairing.decode(Pairing.encode(badKey, json), json) }
    }
}
