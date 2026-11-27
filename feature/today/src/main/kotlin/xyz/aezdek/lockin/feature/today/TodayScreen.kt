package xyz.aezdek.lockin.feature.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDateTime
import xyz.aezdek.lockin.data.StudyRepository
import xyz.aezdek.lockin.designsystem.LockIn
import xyz.aezdek.lockin.designsystem.component.BlockRow
import xyz.aezdek.lockin.designsystem.component.Group
import xyz.aezdek.lockin.designsystem.component.Hint
import xyz.aezdek.lockin.designsystem.component.LinkButton
import xyz.aezdek.lockin.designsystem.component.ListCard
import xyz.aezdek.lockin.designsystem.component.Page
import xyz.aezdek.lockin.designsystem.component.PageHeader
import xyz.aezdek.lockin.designsystem.component.SectionTitle
import xyz.aezdek.lockin.designsystem.component.TodoRow
import xyz.aezdek.lockin.designsystem.component.alertBorder
import xyz.aezdek.lockin.model.Format
import xyz.aezdek.lockin.model.Schedule
import xyz.aezdek.lockin.model.StudyState

@Composable
fun TodayRoute(
    repository: StudyRepository,
    now: LocalDateTime,
    onFocus: () -> Unit,
    onOpenTodo: () -> Unit,
    onOpenSync: () -> Unit,
) {
    val state by repository.state.collectAsStateWithLifecycle()
    TodayScreen(state, now, repository::toggleBlock, repository::toggleTodo, repository::removeTodo, onFocus, onOpenTodo, onOpenSync)
}

@Composable
fun TodayScreen(
    state: StudyState,
    now: LocalDateTime,
    onToggleBlock: (xyz.aezdek.lockin.model.Block) -> Unit,
    onToggleTodo: (String) -> Unit,
    onRemoveTodo: (String) -> Unit,
    onFocus: () -> Unit,
    onOpenTodo: () -> Unit,
    onOpenSync: () -> Unit,
) {
    val today = now.toLocalDate()
    val todays = Schedule.blocksOn(today)
    val countable = todays.count { it.checkable }
    val doneToday = todays.count { it.checkable && state.isDone(it) }
    val missed = Schedule.missed(now, state)
    val open = state.todos.filter { !it.done }

    Page { item { Column {
        PageHeader(
            Format.longDay(today),
            "Day ${Schedule.dayNumber(today)} of ${Schedule.totalDays}" + if (countable > 0) ", $doneToday of $countable blocks done" else "",
        )
        Hero(state, now, onToggleBlock, onFocus)

        if (todays.isNotEmpty()) Group {
            SectionTitle("Today")
            ListCard { todays.forEach { b -> row { BlockRow(b, state.isDone(b), { onToggleBlock(b) }) } } }
        }

        if (open.isNotEmpty()) Group {
            SectionTitle("To-do")
            ListCard { open.take(3).forEach { t -> row { TodoRow(t, { onToggleTodo(t.id) }, { onRemoveTodo(t.id) }) } } }
            if (open.size > 3) LinkButton("${open.size - 3} more in To-do", onOpenTodo, Modifier.padding(top = 4.dp))
        }

        if (missed.isNotEmpty()) Group {
            SectionTitle("Catch up")
            Hint("Blocks that ended without a tick. Fit them into a rest slot, or tick them if you did them.")
            ListCard(border = alertBorder(45f)) {
                missed.forEach { b -> row { BlockRow(b, state.isDone(b), { onToggleBlock(b) }, showDate = true) } }
            }
        }

        Group {
            SectionTitle("Exams")
            ExamGrid(state, today)
        }

        SyncFooter(state, now, onOpenSync)
    } } }
}

@Composable
private fun SyncFooter(state: StudyState, now: LocalDateTime, onOpenSync: () -> Unit) {
    val s = state.sync
    val text = when {
        s.lastError != null && s.pending > 0 -> "${s.pending} change${if (s.pending == 1) "" else "s"} saved on this phone, waiting to sync"
        s.lastSyncAt == null -> "Not synced yet"
        else -> "Synced ${ago(s.lastSyncAt!!, now)}"
    }
    Row(Modifier.fillMaxWidth().padding(bottom = 24.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(text, style = LockIn.type.meta, color = LockIn.colors.muted, modifier = Modifier.weight(1f).padding(top = 6.dp, end = 12.dp))
        LinkButton("Sync settings", onOpenSync)
    }
}

internal fun ago(millis: Long, now: LocalDateTime): String {
    val nowMs = now.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
    val mins = ((nowMs - millis) / 60_000).coerceAtLeast(0)
    return when {
        mins < 1 -> "just now"
        mins < 60 -> "$mins min ago"
        mins < 60 * 24 -> "${mins / 60} h ago"
        else -> "${mins / (60 * 24)} days ago"
    }
}
