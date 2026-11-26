package xyz.aezdek.famloc.ui.setup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning

@Composable
fun SetupScreen(vm: SetupViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var pasted by rememberSaveable { mutableStateOf("") }

    fun scan() {
        // Google's scanner runs in Play services: no camera permission for us, no frames in our process.
        val options = GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
        val scanner = GmsBarcodeScanning.getClient(context, options)
        scanner.startScan().addOnSuccessListener { code -> code.rawValue?.let(vm::submit) }
    }

    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Join your family", style = MaterialTheme.typography.headlineMedium)
        Text("Scan the code an admin shows you in their FamLoc app. The first admin scans the code printed by the server.")
        Button(onClick = { scan() }, enabled = state != SetupState.Working, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.QrCodeScanner, contentDescription = null)
            Text("  Scan code")
        }
        OutlinedTextField(
            value = pasted,
            onValueChange = { pasted = it },
            label = { Text("…or paste the famloc: code") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedButton(
            onClick = { vm.submit(pasted) },
            enabled = pasted.isNotBlank() && state != SetupState.Working,
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Join") }

        when (val s = state) {
            SetupState.Working -> CircularProgressIndicator()
            is SetupState.Error -> Text(s.message, color = MaterialTheme.colorScheme.error)
            else -> Unit
        }
    }

    (state as? SetupState.NeedsFamilyKey)?.let { s ->
        AlertDialog(
            onDismissRequest = vm::dismiss,
            title = { Text("Start a new family?") },
            text = {
                Text(
                    "Hi ${s.me.name}. This phone will create the family's encryption key. Every other phone gets it " +
                        "from an admin's QR code, and the server never sees it.\n\nOnly do this for the very first admin. " +
                        "If your family already uses FamLoc, ask an existing admin to add you instead.",
                )
            },
            confirmButton = { TextButton(onClick = vm::createFamily) { Text("Create family") } },
            dismissButton = { TextButton(onClick = vm::dismiss) { Text("Cancel") } },
        )
    }
}
