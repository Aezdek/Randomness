package xyz.aezdek.lockin.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import xyz.aezdek.lockin.designsystem.LockIn

/** The round tick: outlined in the subject colour, filled with a drawn check when done. */
@Composable
fun CheckCircle(checked: Boolean, color: Color, label: String, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val fill by animateColorAsState(if (checked) color else Color.Transparent, tween(180), label = "fill")
    val draw by animateFloatAsState(if (checked) 1f else 0f, tween(250), label = "draw")
    val tick = LockIn.colors.onFill
    Box(
        modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(role = Role.Checkbox, onClick = onToggle)
            .semantics {
                contentDescription = (if (checked) "Mark not done: " else "Mark done: ") + label
                stateDescription = if (checked) "Done" else "Not done"
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(26.dp).clip(CircleShape).background(fill).border(2.dp, color, CircleShape), contentAlignment = Alignment.Center) {
            if (draw > 0f) {
                Canvas(Modifier.size(16.dp)) {
                    val s = size.width / 20f
                    val path = Path().apply {
                        moveTo(5f * s, 10.5f * s); lineTo(8.2f * s, 13.7f * s); lineTo(15f * s, 7f * s)
                    }
                    val len = PathMeasure().apply { setPath(path, false) }.length
                    drawPath(
                        path, tick,
                        style = Stroke(
                            width = 2.2f * s, cap = StrokeCap.Round, join = StrokeJoin.Round,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(len, len), len * (1 - draw)),
                        ),
                    )
                }
            }
        }
    }
}

/** Dashed empty circle used for rest slots. */
@Composable
fun RestCircle(modifier: Modifier = Modifier) {
    val line = LockIn.colors.line
    Box(modifier.size(44.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(26.dp)) {
            drawCircle(line, radius = size.minDimension / 2 - 1.dp.toPx(), style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 4f))))
        }
    }
}

enum class ButtonKind { Default, Primary, Ink, Ghost }

@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ButtonKind = ButtonKind.Default,
    accent: Color = LockIn.colors.ink,
    compact: Boolean = false,
    enabled: Boolean = true,
) {
    val c = LockIn.colors
    val (bg, fg, border) = when (kind) {
        ButtonKind.Default -> Triple(c.surface, c.ink, c.line)
        ButtonKind.Primary -> Triple(accent, c.onFill, accent)
        ButtonKind.Ink -> Triple(c.ink, c.bg, c.ink)
        ButtonKind.Ghost -> Triple(Color.Transparent, c.ink, c.line)
    }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, tween(120), label = "press")
    Text(
        text,
        style = LockIn.type.button,
        color = if (enabled) fg else fg.copy(alpha = 0.5f),
        modifier = modifier
            .scale(scale)
            .clip(Pill)
            .background(bg)
            .border(BorderStroke(1.dp, border), Pill)
            .clickable(interactionSource = interaction, indication = ripple(), enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 22.dp, vertical = if (compact) 10.dp else 13.dp),
    )
}

@Composable
fun LinkButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Text(
        text,
        style = LockIn.type.strong14.copy(textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline),
        color = LockIn.colors.muted,
        modifier = modifier.clip(Pill).clickable(role = Role.Button, onClick = onClick).padding(vertical = 6.dp, horizontal = 2.dp),
    )
}

/** The three-state pip on Topics: dashed (not started), half (shaky), full (done). */
@Composable
fun Pip(level: Int, color: Color, modifier: Modifier = Modifier) {
    val muted = LockIn.colors.muted
    Canvas(modifier.size(18.dp)) {
        val r = size.minDimension / 2
        val stroke = 2.dp.toPx()
        when (level) {
            0 -> drawCircle(muted, r - stroke / 2, style = Stroke(stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 3f))))
            1 -> {
                drawArc(color, 90f, 180f, useCenter = true)
                drawCircle(color, r - stroke / 2, style = Stroke(stroke))
            }
            else -> drawCircle(color, r)
        }
    }
}
