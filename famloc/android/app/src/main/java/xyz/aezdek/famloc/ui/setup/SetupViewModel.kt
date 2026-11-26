package xyz.aezdek.famloc.ui.setup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import xyz.aezdek.famloc.crypto.FamilyCipher
import xyz.aezdek.famloc.data.CredentialStore
import xyz.aezdek.famloc.data.Credentials
import xyz.aezdek.famloc.data.Pairing
import xyz.aezdek.famloc.data.PairingCode
import xyz.aezdek.famloc.data.Role
import xyz.aezdek.famloc.net.DeviceDto
import xyz.aezdek.famloc.net.FamLocApi
import javax.inject.Inject

sealed interface SetupState {
    data object Idle : SetupState
    data object Working : SetupState
    data class NeedsFamilyKey(val code: PairingCode, val me: DeviceDto) : SetupState
    data class Error(val message: String) : SetupState
}

@HiltViewModel
class SetupViewModel @Inject constructor(
    private val api: FamLocApi,
    private val store: CredentialStore,
    private val json: Json,
) : ViewModel() {
    private val _state = MutableStateFlow<SetupState>(SetupState.Idle)
    val state: StateFlow<SetupState> = _state.asStateFlow()

    fun submit(text: String) {
        if (_state.value == SetupState.Working) return
        _state.value = SetupState.Working
        viewModelScope.launch {
            _state.value = runCatching {
                val code = Pairing.decode(text, json)
                val me = api.me(code.s, code.t)
                check(me.id == code.id) { "That code doesn't match the server." }
                when {
                    code.k != null -> save(code, me, code.k)
                    me.role == Role.ADMIN -> SetupState.NeedsFamilyKey(code, me)
                    else -> SetupState.Error("This code has no family key. Ask an admin to add you from their FamLoc app.")
                }
            }.getOrElse { SetupState.Error(it.message ?: "Couldn't reach the server.") }
        }
    }

    fun createFamily() {
        val pending = _state.value as? SetupState.NeedsFamilyKey ?: return
        _state.value = save(pending.code, pending.me, Pairing.encodeKey(FamilyCipher.newKey()))
    }

    fun dismiss() {
        _state.value = SetupState.Idle
    }

    private fun save(code: PairingCode, me: DeviceDto, key: String): SetupState {
        store.save(Credentials(server = code.s.trimEnd('/'), deviceId = me.id, token = code.t, familyKey = key, role = me.role, name = me.name))
        return SetupState.Idle
    }
}
