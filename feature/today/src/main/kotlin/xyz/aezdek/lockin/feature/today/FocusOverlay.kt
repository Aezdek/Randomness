package xyz.aezdek.lockin.feature.today

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.time.Duration
import java.time.LocalDateTime
import xyz.aezdek.lockin.designsystem.LockIn
import xyz.aezdek.lockin.designsystem.component.PillButton
import xyz.aezdek.lockin.model.Format
import xyz.aezdek.lockin.model.Schedule

/** Full-screen focus mode: keeps the screen on and hides the system bars until you leave. */
@Composable
fun FocusOverlay(now: LocalDateTime, onLeave: () -> Unit) {
    val view = LocalView.current
    DisposableEffect(Unit) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        view.keepScreenOn = true
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            view.keepScreenOn = false
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }
    BackHandler(onBack = onLeave)

    val c = LockIn.colors
    val position = Schedule.locate(now)
    Box(Modifier.fillMaxSize().background(c.bg).padding(horizontal = 24.dp, vertical = 32.dp), contentAlignment = Alignment.Center) {
        val b = position.focus
        Column(Modifier.widthIn(max = 640.dp)) {
            if (b != null) {
                val current = position.current != null
                val end = if (current) b.end else b.start
                Text(
                    if (current) "Phone down. Until ${Format.hhmm(b.slot.end)}." else "Starts at ${Format.hhmm(b.slot.start)}.",
                    style = LockIn.type.label, color = c.muted,
                )
                Text(b.task, style = LockIn.type.focus, color = c.ink, modifier = Modifier.padding(top = 16.dp, bottom = 28.dp))
                val d = Format.duration(Duration.between(now, end))
                Text(if (current) "$d left" else "in $d", style = LockIn.type.clock, color = c.of(b.subject), modifier = Modifier.padding(bottom = 36.dp))
            }
            PillButton("Leave focus mode", onClick = onLeave)
        }
    }
}
