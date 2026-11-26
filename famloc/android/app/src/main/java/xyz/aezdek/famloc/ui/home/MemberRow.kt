package xyz.aezdek.famloc.ui.home

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import xyz.aezdek.famloc.ui.accuracy
import xyz.aezdek.famloc.ui.ago

@Composable
fun MemberRow(member: Member, onRemove: () -> Unit) {
    val context = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    val fix = member.fix
    val detail = when {
        member.unreadable -> "Can't decrypt: this phone has a different family key"
        fix == null && !member.online -> "Offline, no location yet"
        fix == null -> "No answer (location off?)"
        else -> buildString {
            append(ago(fix.ts)).append(" · ").append(accuracy(fix.acc))
            fix.bat?.let { append(" · ").append(it).append('%').append(if (fix.charging == true) " ⚡" else "") }
            if (!member.fresh) append(" · last known")
        }
    }

    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(member.name, style = MaterialTheme.typography.titleMedium)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (fix != null) {
            IconButton(onClick = {
                val uri = Uri.parse("geo:${fix.lat},${fix.lon}?q=${fix.lat},${fix.lon}(${Uri.encode(member.name)})")
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
            }) { Icon(Icons.Default.Map, contentDescription = "Open in maps") }
        }
        IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, contentDescription = "More") }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(text = { Text("Remove from family") }, onClick = {
                menu = false
                onRemove()
            })
        }
    }
}
