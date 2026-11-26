package xyz.aezdek.famloc.ui.add

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import xyz.aezdek.famloc.data.Role
import xyz.aezdek.famloc.ui.qrBitmap

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddMemberScreen(onDone: () -> Unit, vm: AddMemberViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    var name by rememberSaveable { mutableStateOf("") }
    var role by rememberSaveable { mutableStateOf(Role.MEMBER) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Add family member") },
                navigationIcon = { IconButton(onClick = onDone) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (val s = state) {
                is AddState.Ready -> {
                    val qr = remember(s.code) { qrBitmap(s.code) }
                    Text("Scan this on ${s.name}'s phone", style = MaterialTheme.typography.titleLarge)
                    Image(qr, contentDescription = "Pairing code", modifier = Modifier.fillMaxWidth().aspectRatio(1f))
                    Text(
                        "This code holds the family key and ${s.name}'s password. Whoever scans it joins as ${s.name} " +
                            "until you remove them, so don't photograph or send it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Button(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text("Done") }
                }
                else -> {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(40) },
                        label = { Text("Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = role == Role.MEMBER, onClick = { role = Role.MEMBER }, label = { Text("Member") })
                        FilterChip(selected = role == Role.ADMIN, onClick = { role = Role.ADMIN }, label = { Text("Admin (can locate)") })
                    }
                    Button(
                        onClick = { vm.create(name, role) },
                        enabled = name.isNotBlank() && state != AddState.Working,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Create code") }
                    if (state == AddState.Working) CircularProgressIndicator()
                    (state as? AddState.Error)?.let { Text(it.message, color = MaterialTheme.colorScheme.error) }
                }
            }
        }
    }
}
