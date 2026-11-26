package xyz.aezdek.famloc.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import xyz.aezdek.famloc.crypto.FamilyCipher
import java.util.Base64

@Serializable
data class PairingCode(
    val v: Int = 1,
    val s: String,
    val id: String,
    val t: String,
    val k: String? = null,
)

object Pairing {
    private const val PREFIX = "famloc:"

    fun encode(code: PairingCode, json: Json): String =
        PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(json.encodeToString(code).encodeToByteArray())

    fun decode(text: String, json: Json): PairingCode {
        val trimmed = text.trim()
        require(trimmed.startsWith(PREFIX)) { "That isn't a FamLoc code." }
        val code = runCatching {
            json.decodeFromString<PairingCode>(Base64.getUrlDecoder().decode(trimmed.removePrefix(PREFIX)).decodeToString())
        }.getOrElse { throw IllegalArgumentException("That code is damaged. Generate a new one.") }
        require(code.v == 1) { "This code needs a newer FamLoc." }
        require(code.s.startsWith("https://")) { "The server must use https://." }
        require(code.id.isNotBlank() && code.t.isNotBlank()) { "That code is incomplete." }
        code.k?.let {
            require(runCatching { decodeKey(it).size == FamilyCipher.KEY_BYTES }.getOrDefault(false)) { "That code has a bad family key." }
        }
        return code
    }

    fun encodeKey(key: ByteArray): String = Base64.getEncoder().encodeToString(key)

    fun decodeKey(key: String): ByteArray = Base64.getDecoder().decode(key)
}
