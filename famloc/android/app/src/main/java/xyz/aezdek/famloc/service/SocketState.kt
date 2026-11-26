package xyz.aezdek.famloc.service

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

sealed interface SocketState {
    data object Stopped : SocketState
    data object Connecting : SocketState
    data object Connected : SocketState
    data class Waiting(val retryAtMillis: Long) : SocketState
    data object Revoked : SocketState
}

/** Lets the UI see what the service's socket is doing. */
@Singleton
class ServiceStatus @Inject constructor() {
    private val _state = MutableStateFlow<SocketState>(SocketState.Stopped)
    val state: StateFlow<SocketState> = _state.asStateFlow()

    fun update(state: SocketState) {
        _state.value = state
    }
}
