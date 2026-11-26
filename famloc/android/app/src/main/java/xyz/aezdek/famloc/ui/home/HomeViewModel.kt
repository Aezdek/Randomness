package xyz.aezdek.famloc.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import xyz.aezdek.famloc.data.CredentialStore
import xyz.aezdek.famloc.data.Credentials
import xyz.aezdek.famloc.locate.LocationCodec
import xyz.aezdek.famloc.locate.LocationPayload
import xyz.aezdek.famloc.net.FamLocApi
import xyz.aezdek.famloc.net.LocateResult
import xyz.aezdek.famloc.service.ServiceStatus
import javax.inject.Inject

data class Member(
    val id: String,
    val name: String,
    val online: Boolean,
    val fresh: Boolean,
    val fix: LocationPayload?,
    /** A blob came back but would not decrypt: wrong family key or tampering. */
    val unreadable: Boolean,
)

data class HomeUi(
    val members: List<Member> = emptyList(),
    val locating: Boolean = false,
    val message: String? = null,
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val store: CredentialStore,
    private val api: FamLocApi,
    private val codec: LocationCodec,
    status: ServiceStatus,
) : ViewModel() {
    val credentials: StateFlow<Credentials?> = store.state
    val socket = status.state

    private val _ui = MutableStateFlow(HomeUi())
    val ui: StateFlow<HomeUi> = _ui.asStateFlow()

    fun locate() {
        val c = store.current ?: return
        if (!c.isAdmin || _ui.value.locating) return
        _ui.update { it.copy(locating = true, message = null) }
        viewModelScope.launch {
            runCatching { api.locate(c) }
                .onSuccess { results -> _ui.update { it.copy(members = results.map { r -> r.toMember(c) }, locating = false) } }
                .onFailure { e -> _ui.update { it.copy(locating = false, message = e.message ?: "Couldn't reach the server.") } }
        }
    }

    fun remove(member: Member) {
        val c = store.current ?: return
        viewModelScope.launch {
            runCatching { api.revoke(c, member.id) }
                .onSuccess { _ui.update { ui -> ui.copy(members = ui.members.filterNot { it.id == member.id }, message = "${member.name} removed") } }
                .onFailure { e -> _ui.update { it.copy(message = e.message) } }
        }
    }

    fun leave() {
        store.clear()
    }

    fun consumeMessage() {
        _ui.update { it.copy(message = null) }
    }

    private fun LocateResult.toMember(c: Credentials): Member {
        val fix = if (blob != null && req != null) codec.open(c.familyKey, id, req, blob) else null
        return Member(id = id, name = name, online = online, fresh = fresh, fix = fix, unreadable = blob != null && fix == null)
    }
}
