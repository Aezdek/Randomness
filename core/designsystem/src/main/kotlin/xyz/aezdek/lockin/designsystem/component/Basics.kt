package xyz.aezdek.lockin.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import xyz.aezdek.lockin.designsystem.LockIn
import xyz.aezdek.lockin.designsystem.mix

val CardShape = RoundedCornerShape(14.dp)
val Pill = RoundedCornerShape(999.dp)

@Composable
fun PageHeader(title: String, sub: String?, modifier: Modifier = Modifier, extra: @Composable ColumnScope.() -> Unit = {}) {
    Column(modifier.padding(bottom = 28.dp)) {
        Text(title, style = LockIn.type.headDate, color = LockIn.colors.ink, modifier = Modifier.semantics { heading() })
        if (sub != null) Text(sub, style = LockIn.type.sub, color = LockIn.colors.muted, modifier = Modifier.padding(top = 2.dp))
        extra()
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: @Composable () -> Unit = {}) {
    Row(
        modifier.fillMaxWidth().padding(bottom = 12.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text, style = LockIn.type.group, color = LockIn.colors.ink, modifier = Modifier.weight(1f, fill = false).semantics { heading() })
        trailing()
    }
}

/** The subject chip: tinted text on a 13% wash of the same colour. */
@Composable
fun Tag(text: String, color: Color, modifier: Modifier = Modifier) {
    Text(
        text,
        style = LockIn.type.tag,
        color = color,
        maxLines = 1,
        modifier = modifier
            .clip(Pill)
            .background(color.copy(alpha = 0.13f))
            .padding(horizontal = 9.dp, vertical = 5.dp),
    )
}

/** Thin progress bar; [value] in 0..1. */
@Composable
fun Meter(value: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 5.dp, track: Color = LockIn.colors.line, description: String? = null) {
    val v by animateFloatAsState(value.coerceIn(0f, 1f), tween(400), label = "meter")
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(Pill)
            .background(track)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(value, 0f..1f)
                if (description != null) contentDescription = description
            },
    ) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(v).clip(Pill).background(color))
    }
}

/** A rounded surface card whose children are separated by hairlines, like `.list` on the web. */
@Composable
fun ListCard(modifier: Modifier = Modifier, border: Color = LockIn.colors.line, rows: ListCardScope.() -> Unit) {
    val scope = ListCardScope().apply(rows)
    Column(
        modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(LockIn.colors.surface)
            .border(1.dp, border, CardShape),
    ) {
        scope.items.forEachIndexed { i, item ->
            if (i > 0) HorizontalDivider(thickness = 1.dp, color = LockIn.colors.line)
            item()
        }
    }
}

class ListCardScope {
    internal val items = mutableListOf<@Composable () -> Unit>()
    fun row(content: @Composable () -> Unit) { items += content }
}

@Composable
fun Group(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().padding(bottom = 40.dp), content = content)
}

@Composable
fun Hint(text: String, modifier: Modifier = Modifier) {
    Text(text, style = LockIn.type.sub, color = LockIn.colors.muted, modifier = modifier.padding(top = 0.dp, bottom = 12.dp))
}

@Composable
fun Empty(text: String) {
    Text(text, style = LockIn.type.body, color = LockIn.colors.muted, modifier = Modifier.padding(start = 2.dp, top = 8.dp, bottom = 24.dp))
}

@Composable
fun VSpace(h: Dp) = Spacer(Modifier.height(h))

/** `.list` border tinted towards the exam red, for "Catch up" and exam days. */
@Composable
fun alertBorder(pct: Float): Color = mix(LockIn.colors.exam, pct, LockIn.colors.line)
