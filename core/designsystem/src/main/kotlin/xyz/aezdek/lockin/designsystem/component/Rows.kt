package xyz.aezdek.lockin.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import xyz.aezdek.lockin.designsystem.LockIn
import xyz.aezdek.lockin.model.Block
import xyz.aezdek.lockin.model.Format
import xyz.aezdek.lockin.model.Todo

/** `.row` from the web: tick, task with its slot underneath, subject tag. */
@Composable
fun BlockRow(block: Block, done: Boolean, onToggle: () -> Unit, showDate: Boolean = false) {
    val c = LockIn.colors
    val color = c.of(block.subject)
    val meta = buildString {
        if (showDate) append(Format.shortDay(block.date)).append(", ")
        append(block.slot.name.lowercase()).append(", ")
        append(Format.hhmm(block.slot.start)).append("–").append(Format.hhmm(block.slot.end))
    }
    RowFrame(
        leading = {
            if (block.checkable) CheckCircle(done, color, block.task, onToggle) else RestCircle()
        },
        trailing = { Tag(block.subject.label, color, Modifier.padding(top = 1.dp)) },
    ) {
        Text(
            block.task,
            style = LockIn.type.rowTask.copy(textDecoration = if (done) TextDecoration.LineThrough else null),
            color = if (done || !block.checkable) c.muted else c.ink,
        )
        Text(meta, style = LockIn.type.meta, color = c.muted, modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
fun TodoRow(todo: Todo, onToggle: () -> Unit, onRemove: () -> Unit) {
    val c = LockIn.colors
    val color = c.of(todo.subject)
    RowFrame(
        leading = { CheckCircle(todo.done, color, todo.text, onToggle) },
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (todo.subject != null) Tag(todo.subject!!.label, color)
                CrossButton("Delete: ${todo.text}", onRemove)
            }
        },
    ) {
        Text(
            todo.text,
            style = LockIn.type.rowTask.copy(textDecoration = if (todo.done) TextDecoration.LineThrough else null),
            color = if (todo.done) c.muted else c.ink,
        )
    }
}

@Composable
private fun RowFrame(
    leading: @Composable () -> Unit,
    trailing: @Composable () -> Unit,
    body: @Composable () -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(start = 7.dp, end = 16.dp, top = 14.dp, bottom = 14.dp), verticalAlignment = Alignment.Top) {
        // 44dp touch target around the 26dp circle; shifted so the circle sits where the web draws it.
        Box(Modifier.offset(y = (-10).dp)) { leading() }
        Column(Modifier.weight(1f).padding(start = 9.dp, end = 14.dp)) { body() }
        trailing()
    }
}

@Composable
fun CrossButton(label: String, onClick: () -> Unit) {
    val muted = LockIn.colors.muted
    Box(
        Modifier
            .offset(x = 8.dp, y = (-6).dp)
            .size(44.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(18.dp)) {
            val s = size.width / 20f
            val w = 1.8f * s
            drawLine(muted, androidx.compose.ui.geometry.Offset(6 * s, 6 * s), androidx.compose.ui.geometry.Offset(14 * s, 14 * s), w, StrokeCap.Round)
            drawLine(muted, androidx.compose.ui.geometry.Offset(14 * s, 6 * s), androidx.compose.ui.geometry.Offset(6 * s, 14 * s), w, StrokeCap.Round)
        }
    }
}
