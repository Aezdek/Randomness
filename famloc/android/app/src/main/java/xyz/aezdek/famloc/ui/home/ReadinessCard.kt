package xyz.aezdek.famloc.ui.home

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import xyz.aezdek.famloc.ui.Readiness
import xyz.aezdek.famloc.ui.appSettingsIntent
import xyz.aezdek.famloc.ui.batteryExemptionIntent
import xyz.aezdek.famloc.ui.isSamsung

@Composable
fun ReadinessCard(readiness: Readiness, onChanged: () -> Unit) {
    val context = LocalContext.current
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onChanged() }
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { onChanged() }
    val settings = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { onChanged() }

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Finish setup so this phone can answer", style = MaterialTheme.typography.titleMedium)
            Step("Location", readiness.location) {
                permissions.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
            }
            Step("Location \"Allow all the time\"", readiness.background, enabled = readiness.location) {
                permission.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
            }
            Step("Notifications", readiness.notifications) {
                permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            Step("Battery: unrestricted", readiness.battery) {
                settings.launch(batteryExemptionIntent(context))
            }
            if (isSamsung) {
                Text(
                    "Samsung: also open App info → Battery → Unrestricted, and make sure FamLoc isn't under " +
                        "Settings → Battery → Background usage limits → Sleeping apps.",
                    style = MaterialTheme.typography.bodySmall,
                )
                TextButton(onClick = { settings.launch(appSettingsIntent(context)) }) { Text("Open App info") }
            }
        }
    }
}

@Composable
private fun Step(label: String, done: Boolean, enabled: Boolean = true, onFix: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(
            if (done) Icons.Default.CheckCircle else Icons.Outlined.Circle,
            contentDescription = if (done) "Done" else "Not done",
            tint = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        )
        Text(label, Modifier.weight(1f))
        if (!done) FilledTonalButton(onClick = onFix, enabled = enabled) { Text("Fix") }
    }
}
