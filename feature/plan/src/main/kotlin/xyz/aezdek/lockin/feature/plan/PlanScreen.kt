package xyz.aezdek.lockin.feature.plan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import xyz.aezdek.lockin.data.StudyRepository
import xyz.aezdek.lockin.designsystem.LockIn
import xyz.aezdek.lockin.designsystem.component.BlockRow
import xyz.aezdek.lockin.designsystem.component.ListCard
import xyz.aezdek.lockin.designsystem.component.Meter
import xyz.aezdek.lockin.designsystem.component.Page
import xyz.aezdek.lockin.designsystem.component.PageHeader
import xyz.aezdek.lockin.designsystem.component.alertBorder
import xyz.aezdek.lockin.model.BLOCKS
import xyz.aezdek.lockin.model.Block
import xyz.aezdek.lockin.model.Format
import xyz.aezdek.lockin.model.Schedule
import xyz.aezdek.lockin.model.StudyState
import xyz.aezdek.lockin.model.Subject

@Composable
fun PlanRoute(repository: StudyRepository, today: LocalDate) {
    val state by repository.state.collectAsStateWithLifecycle()
    PlanScreen(state, today, repository::toggleBlock)
}

@Composable
fun PlanScreen(state: StudyState, today: LocalDate, onToggle: (Block) -> Unit) {
    val dates = remember { Schedule.dates() }
    // Opens on today, like the web plan scrolling to #d-<today>. Item 0 is the header.
    val start = dates.indexOf(today).let { if (it >= 0) it + 1 else 0 }
    val list = rememberLazyListState(initialFirstVisibleItemIndex = start)
    val total = BLOCKS.count { it.checkable }
    val done = BLOCKS.count { it.checkable && state.isDone(it) }

    Page(list) {
        item {
            PageHeader("The plan", "$done of $total blocks done") {
                Meter(done.toFloat() / total, LockIn.colors.ink, Modifier.padding(top = 14.dp), height = 6.dp)
            }
        }
        items(dates, key = { it.toString() }) { d -> Day(d, today, state, onToggle) }
    }
}

@Composable
private fun Day(date: LocalDate, today: LocalDate, state: StudyState, onToggle: (Block) -> Unit) {
    val c = LockIn.colors
    val blocks = Schedule.blocksOn(date)
    val exam = blocks.firstOrNull { it.subject == Subject.EXAM }
    val next = Schedule.nextExamAfter(date)
    val caption = when {
        exam != null -> exam.task.lowercase().replace(" exam", " exam day").replaceFirstChar { it.uppercase() }
        next != null -> "${Schedule.daysBetween(date, next.exam!!)} days to ${next.examName}"
        else -> ""
    }
    val isToday = date == today
    Column(Modifier.fillMaxWidth().padding(bottom = 28.dp).alpha(if (date < today) 0.62f else 1f)) {
        Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
            Text(
                Format.shortDay(date),
                style = LockIn.type.dayHead.copy(textDecoration = if (isToday) TextDecoration.Underline else null),
                color = c.ink,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                (if (isToday) "Today. " else "") + caption,
                style = TextStyle(fontFamily = LockIn.type.meta.fontFamily, fontSize = LockIn.type.meta.fontSize, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium),
                color = c.muted,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f).padding(start = 12.dp),
            )
        }
        ListCard(border = if (exam != null) alertBorder(50f) else c.line) {
            blocks.forEach { b -> row { BlockRow(b, state.isDone(b), { onToggle(b) }) } }
        }
    }
}
