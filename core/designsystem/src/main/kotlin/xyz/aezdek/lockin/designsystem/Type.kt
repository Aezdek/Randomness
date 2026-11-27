package xyz.aezdek.lockin.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalTextApi::class)
private fun archivo(weight: Int, width: Float) = FontFamily(
    Font(
        R.font.archivo_variable,
        weight = FontWeight(weight),
        variationSettings = FontVariation.Settings(FontVariation.weight(weight), FontVariation.width(width)),
    ),
)

val Figtree = FontFamily(
    Font(R.font.figtree_regular, FontWeight.Normal),
    Font(R.font.figtree_medium, FontWeight.Medium),
    Font(R.font.figtree_semibold, FontWeight.SemiBold),
)

private val trim = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both)

/** Text styles lifted from styles.css; Archivo's width axis does the condensed headlines. */
@Immutable
class LockInType {
    val body = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp)
    val rowTask = body.copy(fontWeight = FontWeight.Medium, lineHeight = 21.6.sp)
    val meta = body.copy(fontSize = 14.sp, lineHeight = 20.sp)
    val sub = body.copy(fontSize = 15.sp, lineHeight = 22.sp)
    val label = body.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium)
    val button = body.copy(fontWeight = FontWeight.SemiBold)
    val tag = body.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, lineHeight = 12.5.sp, lineHeightStyle = trim)
    val small = body.copy(fontSize = 13.5.sp, lineHeight = 18.sp)
    val strong14 = body.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, lineHeight = 20.sp)

    val headDate = TextStyle(fontFamily = archivo(700, 100f), fontSize = 17.sp, lineHeight = 22.sp)
    val group = TextStyle(fontFamily = archivo(700, 86f), fontSize = 22.sp, lineHeight = 26.sp, letterSpacing = (-0.01).em)
    val dayHead = group.copy(fontSize = 18.sp, lineHeight = 22.sp)
    val hero = TextStyle(
        fontFamily = archivo(760, 78f), fontSize = 40.sp, lineHeight = 39.sp, letterSpacing = (-0.025).em,
        lineHeightStyle = trim,
    )
    val focus = hero.copy(fontSize = 36.sp, lineHeight = 37.sp)
    val examWhen = TextStyle(fontFamily = archivo(760, 78f), fontSize = 30.sp, lineHeight = 31.5.sp, letterSpacing = (-0.02).em)
    val clock = TextStyle(fontFamily = archivo(700, 100f), fontSize = 22.sp, lineHeight = 22.sp)
    val brand = TextStyle(fontFamily = archivo(750, 80f), fontSize = 20.sp, lineHeight = 20.sp, letterSpacing = (-0.01).em)
}

val LocalLockInType = staticCompositionLocalOf { LockInType() }
