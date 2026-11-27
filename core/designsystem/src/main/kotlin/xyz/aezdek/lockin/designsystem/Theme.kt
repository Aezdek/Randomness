package xyz.aezdek.lockin.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember

object LockIn {
    val colors: LockInColors @Composable get() = LocalLockInColors.current
    val type: LockInType @Composable get() = LocalLockInType.current
}

@Composable
fun LockInTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val c = if (dark) DarkColors else LightColors
    val scheme = remember(dark) {
        val base = if (dark) darkColorScheme() else lightColorScheme()
        base.copy(
            primary = c.ink, onPrimary = c.bg, background = c.bg, onBackground = c.ink,
            surface = c.surface, onSurface = c.ink, onSurfaceVariant = c.muted, outline = c.line,
        )
    }
    val type = remember { LockInType() }
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(
            LocalLockInColors provides c,
            LocalLockInType provides type,
            LocalTextSelectionColors provides TextSelectionColors(c.maths, mix(c.maths, 30f, c.surface)),
            content = content,
        )
    }
}
