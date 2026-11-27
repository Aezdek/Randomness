package xyz.aezdek.lockin.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import xyz.aezdek.lockin.designsystem.LockIn
import xyz.aezdek.lockin.designsystem.component.Pill

/** The web's floating pill nav: a translucent bar with a segmented control, current page in ink. */
@Composable
internal fun BottomNav(current: Destination, onSelect: (Destination) -> Unit, onMeasured: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = LockIn.colors
    val narrow = LocalConfiguration.current.screenWidthDp <= 380
    Column(
        modifier
            .fillMaxWidth()
            .onSizeChanged { onMeasured(it.height) }
            .background(c.bg.copy(alpha = 0.92f)),
    ) {
        HorizontalDivider(thickness = 1.dp, color = c.line)
        Box(
            Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars).padding(horizontal = 16.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                Modifier.clip(Pill).background(c.surface).border(1.dp, c.line, Pill).padding(4.dp).selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Destination.tabs.forEach { d ->
                    val selected = d == current
                    val bg by animateColorAsState(if (selected) c.ink else c.surface, label = "tab")
                    val fg by animateColorAsState(if (selected) c.bg else c.muted, label = "tabText")
                    Text(
                        d.label,
                        style = LockIn.type.button.copy(fontSize = if (narrow) 14.sp else 15.sp),
                        color = fg,
                        modifier = Modifier
                            .clip(Pill)
                            .background(bg)
                            .selectable(selected, role = Role.Tab) { onSelect(d) }
                            .padding(horizontal = if (narrow) 12.dp else 16.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}
