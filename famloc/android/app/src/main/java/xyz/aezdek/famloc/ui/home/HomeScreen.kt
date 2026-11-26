package xyz.aezdek.famloc.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import xyz.aezdek.famloc.service.ServiceStarter
import xyz.aezdek.famloc.service.SocketState
import xyz.aezdek.famloc.ui.Readiness

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(onAddMember: () -> Unit, vm: HomeViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val credentials by vm.credentials.collectAsStateWithLifecycle()
    val socket by vm.socket.collectAsStateWithLifecycle()
    val ui by vm.ui.collectAsStateWithLifecycle()
    val c = credentials ?: return

    var readiness by remember { mutableStateOf(Readiness.of(context)) }
    var confirmLeave by remember { mutableStateOf(false) }
    var confirmRemove by remember { mutableStateOf<Member?>(null) }
    val snackbar = remember { SnackbarHostState() }

    fun refresh() {
        readiness = Readiness.of(context)
        ServiceStarter.start(context)
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh() }
    LaunchedEffect(ui.message) {
        ui.message?.let {
            snackbar.showSnackbar(it)
            vm.consumeMessage()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (c.isAdmin) "Family" else "FamLoc") },
                actions = {
                    if (c.isAdmin) IconButton(onClick = onAddMember) { Icon(Icons.Default.PersonAdd, contentDescription = "Add family member") }
                    IconButton(onClick = { confirmLeave = true }) { Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Leave") }
                },
            )
        },
        floatingActionButton = {
            if (c.isAdmin) {
                ExtendedFloatingActionButton(
                    onClick = vm::locate,
                    icon = { if (ui.locating) CircularProgressIndicator(Modifier.padding(2.dp)) else Icon(Icons.Default.MyLocation, null) },
                    text = { Text(if (ui.locating) "Asking phones…" else "Locate everyone") },
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { StatusLine(c.name, socket) }
            if (!readiness.ready) item { ReadinessCard(readiness, onChanged = ::refresh) }
            if (c.isAdmin) {
                item {
                    Box(Modifier.fillMaxWidth().height(320.dp).clip(RoundedCornerShape(16.dp))) {
                        MemberMap(ui.members, Modifier.fillMaxSize())
                    }
                }
                items(ui.members, key = { it.id }) { m -> MemberRow(m, onRemove = { confirmRemove = m }) }
            } else {
                item {
                    Text(
                        "Your location is only read when a family admin checks, and it's encrypted on this phone " +
                            "before it's sent. Nothing is tracked in between.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
    }

    if (confirmLeave) {
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = { Text("Leave the family on this phone?") },
            text = { Text("This phone stops answering and forgets the family key. An admin has to add it again.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmLeave = false
                    ServiceStarter.stop(context)
                    vm.leave()
                }) { Text("Leave") }
            },
            dismissButton = { TextButton(onClick = { confirmLeave = false }) { Text("Cancel") } },
        )
    }
    confirmRemove?.let { m ->
        AlertDialog(
            onDismissRequest = { confirmRemove = null },
            title = { Text("Remove ${m.name}?") },
            text = { Text("Their phone is disconnected right away and can't rejoin without a new code.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmRemove = null
                    vm.remove(m)
                }) { Text("Remove") }
            },
            dismissButton = { TextButton(onClick = { confirmRemove = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun StatusLine(name: String, socket: SocketState) {
    val text = when (socket) {
        SocketState.Connected -> "$name · connected, ready to answer"
        SocketState.Connecting -> "$name · connecting…"
        is SocketState.Waiting -> "$name · offline, retrying"
        SocketState.Revoked -> "$name · removed from the family by an admin"
        SocketState.Stopped -> "$name · not running yet"
    }
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
