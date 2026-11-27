package xyz.aezdek.lockin.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import xyz.aezdek.lockin.model.Subject

/** The web app's CSS tokens (styles.css :root and its dark-mode override). */
@Immutable
data class LockInColors(
    val bg: Color,
    val surface: Color,
    val ink: Color,
    val muted: Color,
    val line: Color,
    val maths: Color,
    val physics: Color,
    val cs: Color,
    val stats: Color,
    val exam: Color,
    val rest: Color,
    val gold: Color,
    val dark: Boolean,
) {
    fun of(subject: Subject?): Color = when (subject) {
        Subject.MATHS -> maths
        Subject.PHYSICS -> physics
        Subject.CS -> cs
        Subject.STATS -> stats
        Subject.EXAM -> exam
        Subject.REST -> rest
        null -> muted
    }

    /** Text on a filled subject colour: white in light mode, the page colour in dark mode. */
    val onFill: Color get() = if (dark) bg else Color.White
}

val LightColors = LockInColors(
    bg = Color(0xFFE9ECF0), surface = Color(0xFFF7F8FA), ink = Color(0xFF141820), muted = Color(0xFF5F6879),
    line = Color(0xFFD3D8E0), maths = Color(0xFF2D50E6), physics = Color(0xFFE2701B), cs = Color(0xFF7C4DEB),
    stats = Color(0xFF0E937C), exam = Color(0xFFD93A45), rest = Color(0xFF8A93A3), gold = Color(0xFFB7861A),
    dark = false,
)

val DarkColors = LockInColors(
    bg = Color(0xFF0E1117), surface = Color(0xFF161A22), ink = Color(0xFFE8EBF0), muted = Color(0xFF8D96A8),
    line = Color(0xFF262C38), maths = Color(0xFF6E8BFF), physics = Color(0xFFFF9A4D), cs = Color(0xFFA585FF),
    stats = Color(0xFF3CC7AC), exam = Color(0xFFFF6B74), rest = Color(0xFF6F7787), gold = Color(0xFFE5B84B),
    dark = true,
)

/** CSS `color-mix(in srgb, [c] [pct]%, [base])`. */
fun mix(c: Color, pct: Float, base: Color): Color = lerp(base, c, pct / 100f)

val LocalLockInColors = staticCompositionLocalOf { LightColors }
