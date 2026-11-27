package xyz.aezdek.lockin.feature.today

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import java.time.Duration
import java.time.LocalDateTime
import xyz.aezdek.lockin.designsystem.LockIn
import xyz.aezdek.lockin.designsystem.component.ButtonKind
import xyz.aezdek.lockin.designsystem.component.Pill
import xyz.aezdek.lockin.designsystem.component.PillButton
import xyz.aezdek.lockin.designsystem.component.Tag
import xyz.aezdek.lockin.designsystem.mix
import xyz.aezdek.lockin.model.Block
import xyz.aezdek.lockin.model.Format
import xyz.aezdek.lockin.model.Schedule
import xyz.aezdek.lockin.model.StudyState

private val HeroShape = RoundedCornerShape(22.dp)

/** The "now" card: current block with time left, or the next one with time until it starts. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Hero(state: StudyState, now: LocalDateTime, onToggle: (Block) -> Unit, onFocus: () -> Unit) {
    val c = LockIn.colors
    val position = Schedule.locate(now)
    val b = position.focus
    if (b == null) {
        Box(
            Modifier.fillMaxWidth().padding(bottom = 40.dp).clip(HeroShape).background(mix(c.muted, 9f, c.surface))
                .border(1.dp, mix(c.muted, 28f, c.line), HeroShape).padding(22.dp),
        ) {
            Text("That's every exam. Go sleep.", style = LockIn.type.hero, color = c.muted)
        }
        return
    }
    val color = c.of(b.subject)
    val done = state.isDone(b)
    val current = position.current != null
    val label: String
    val left: String
    val fuse: Float
    if (current) {
        val remaining = Duration.between(now, b.end)
        label = "Now, ${b.slot.name.lowercase()}"
        left = "${Format.duration(remaining)} left"
        fuse = remaining.toMillis().toFloat() / Duration.between(b.start, b.end).toMillis()
    } else {
        label = if (b.date == now.toLocalDate()) "Up next, ${Format.hhmm(b.slot.start)}"
        else "Up next, ${Format.weekday(b.date)} ${Format.hhmm(b.slot.start)}"
        left = "starts in ${Format.duration(Duration.between(now, b.start))}"
        fuse = 1f
    }

    Column(
        Modifier.fillMaxWidth().padding(bottom = 40.dp).clip(HeroShape).background(mix(color, 9f, c.surface))
            .border(1.dp, mix(color, 28f, c.line), HeroShape).padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 24.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Tag(b.subject.label, color)
            Text(label, style = LockIn.type.label, color = c.muted)
        }
        Text(
            b.task,
            style = LockIn.type.hero.copy(textDecoration = if (done) TextDecoration.LineThrough else null),
            color = if (done) c.muted else c.ink,
            modifier = Modifier.padding(top = 14.dp, bottom = 26.dp).semantics { heading() },
        )
        Fuse(fuse, color)
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(left, style = LockIn.type.sub.copy(fontWeight = FontWeight.SemiBold), color = c.ink)
            if (current) Text("ends ${Format.hhmm(b.slot.end)}", style = LockIn.type.sub, color = c.muted)
        }
        FlowRow(Modifier.padding(top = 24.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (b.checkable) {
                PillButton(
                    if (done) "Done. Undo" else "Mark done",
                    onClick = { onToggle(b) },
                    kind = if (done) ButtonKind.Ghost else ButtonKind.Primary,
                    accent = color,
                )
            }
            PillButton("Focus mode", onClick = onFocus)
        }
    }
}

@Composable
private fun Fuse(left: Float, color: androidx.compose.ui.graphics.Color) {
    val c = LockIn.colors
    val v by animateFloatAsState(left.coerceIn(0f, 1f), tween(1000), label = "fuse")
    Box(
        Modifier.fillMaxWidth().height(8.dp).clip(Pill).background(mix(color, 16f, c.line)).semantics {
            contentDescription = "Time left in block"
            progressBarRangeInfo = ProgressBarRangeInfo(left, 0f..1f)
        },
    ) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(v).clip(Pill).background(color))
    }
}
