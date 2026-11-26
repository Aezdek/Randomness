package xyz.aezdek.famloc.ui.add

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import xyz.aezdek.famloc.data.CredentialStore
import xyz.aezdek.famloc.data.Pairing
import xyz.aezdek.famloc.data.PairingCode
import xyz.aezdek.famloc.data.Role
import xyz.aezdek.famloc.net.FamLocApi
import javax.inject.Inject

sealed interface AddState {
    data object Form : AddState
    data object Working : AddState
    data class Ready(val name: String, val code: String) : AddState
    data class Error(val message: String) : AddState
}

@HiltViewModel
class AddMemberViewModel @Inject constructor(
    private val store: CredentialStore,
    private val api: FamLocApi,
    private val json: Json,
) : ViewModel() {
    private val _state = MutableStateFlow<AddState>(AddState.Form)
    val state: StateFlow<AddState> = _state.asStateFlow()

    fun create(name: String, role: Role) {
        val c = store.current ?: return
        _state.value = AddState.Working
        viewModelScope.launch {
            _state.value = runCatching {
                val created = api.createDevice(c, name.trim(), role)
                val code = Pairing.encode(PairingCode(s = c.server, id = created.id, t = created.token, k = c.familyKey), json)
                AddState.Ready(created.name, code)
            }.getOrElse { AddState.Error(it.message ?: "Couldn't reach the server.") }
        }
    }

    fun back() {
        _state.value = AddState.Form
    }
}
