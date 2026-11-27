package xyz.aezdek.lockin.feature.sync

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.launch
import xyz.aezdek.lockin.data.DataGraph
import xyz.aezdek.lockin.data.sync.SyncOutcome
import xyz.aezdek.lockin.designsystem.LockIn
import xyz.aezdek.lockin.designsystem.component.ButtonKind
import xyz.aezdek.lockin.designsystem.component.CardShape
import xyz.aezdek.lockin.designsystem.component.Group
import xyz.aezdek.lockin.designsystem.component.Hint
import xyz.aezdek.lockin.designsystem.component.LinkButton
import xyz.aezdek.lockin.designsystem.component.ListCard
import xyz.aezdek.lockin.designsystem.component.Page
import xyz.aezdek.lockin.designsystem.component.PageHeader
import xyz.aezdek.lockin.designsystem.component.PillButton
import xyz.aezdek.lockin.designsystem.component.SectionTitle

@Composable
fun SyncRoute(graph: DataGraph, onBack: () -> Unit) {
    val state by graph.repository.state.collectAsStateWithLifecycle()
    val config by graph.syncConfig.config.collectAsStateWithLifecycle(initialValue = null)
    val scope = rememberCoroutineScope()
    var server by rememberSaveable { mutableStateOf<String?>(null) }
    var token by rememberSaveable { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(config) { if (server == null && config != null) server = config!!.server }

    fun runSync() = scope.launch {
        busy = true
        message = when (val r = graph.syncEngine.sync()) {
            is SyncOutcome.Synced -> "Synced. Sent ${r.pushed}, received ${r.pulled}."
            SyncOutcome.NotConfigured -> "Add a sync token first."
            is SyncOutcome.Retry -> r.reason
            is SyncOutcome.Failed -> r.reason
        }
        busy = false
    }

    val s = state.sync
    Page {
        item {
            PageHeader("Sync", "Everything is saved on this phone first. It goes to your server whenever there's a connection.")
        }
        item {
            Group {
                SectionTitle("Status")
                ListCard {
                    row { Line("Last synced", s.lastSyncAt?.let { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(it)) } ?: "Never") }
                    row { Line("Waiting to send", if (s.pending == 0) "Nothing" else "${s.pending} change${if (s.pending == 1) "" else "s"}") }
                    if (s.lastError != null) row { Line("Last attempt", s.lastError!!) }
                    row { Line("This device", state.doc.deviceId.ifEmpty { "Not registered yet" }) }
                }
                Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PillButton(if (busy) "Syncing…" else "Sync now", onClick = { runSync() }, kind = ButtonKind.Ink, enabled = !busy && config?.token != null)
                }
                if (message != null) Hint(message!!, Modifier.padding(top = 12.dp))
            }
        }
        item {
            Group {
                SectionTitle("Server")
                Field("Server address", server.orEmpty(), { server = it }, KeyboardType.Uri)
                Field(
                    if (config?.token != null) "Sync token (saved; type a new one to replace it)" else "Sync token",
                    token, { token = it }, KeyboardType.Password, secret = true,
                )
                Hint("The token is the LOCKIN_TOKEN set on the server. It's stored encrypted with a key that never leaves this phone.")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PillButton("Save", onClick = {
                        scope.launch {
                            graph.syncConfig.save(server.orEmpty(), token.ifBlank { config?.token })
                            token = ""
                            message = "Saved."
                            runSync()
                        }
                    })
                    if (config?.token != null) PillButton("Forget token", kind = ButtonKind.Ghost, onClick = {
                        scope.launch { graph.syncConfig.save(server.orEmpty(), null); message = "Token removed. Sync is off." }
                    })
                }
            }
        }
        item { LinkButton("Back", onBack) }
    }
}

@Composable
private fun Line(label: String, value: String) {
    val c = LockIn.colors
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, style = LockIn.type.rowTask, color = c.ink, modifier = Modifier.weight(1f))
        Text(value, style = LockIn.type.meta, color = c.muted, modifier = Modifier.weight(1.3f))
    }
}

@Composable
private fun Field(label: String, value: String, onChange: (String) -> Unit, type: KeyboardType, secret: Boolean = false) {
    val c = LockIn.colors
    Column(Modifier.padding(bottom = 12.dp)) {
        Text(label, style = LockIn.type.strong14, color = c.muted, modifier = Modifier.padding(bottom = 6.dp))
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            textStyle = LockIn.type.body.copy(color = c.ink),
            cursorBrush = SolidColor(c.ink),
            keyboardOptions = KeyboardOptions(keyboardType = type, autoCorrectEnabled = false),
            visualTransformation = if (secret) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
            decorationBox = { inner ->
                Row(Modifier.fillMaxWidth().background(c.surface, CardShape).border(1.dp, c.line, CardShape).padding(horizontal = 16.dp, vertical = 14.dp)) { inner() }
            },
        )
    }
}
