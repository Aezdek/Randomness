package xyz.aezdek.lockin.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import java.time.LocalDateTime
import kotlinx.coroutines.delay

/** Wall-clock time that recomposes every [periodMs] (the web re-renders Today every 30 s). */
@Composable
fun rememberNow(periodMs: Long = 15_000, source: () -> LocalDateTime = LocalDateTime::now): LocalDateTime {
    var now by remember { mutableStateOf(source()) }
    LaunchedEffect(periodMs) {
        while (true) {
            delay(periodMs - (System.currentTimeMillis() % periodMs))
            now = source()
        }
    }
    return now
}
