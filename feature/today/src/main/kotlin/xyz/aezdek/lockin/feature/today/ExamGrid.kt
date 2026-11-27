package xyz.aezdek.lockin.feature.today

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import xyz.aezdek.lockin.designsystem.LockIn
import xyz.aezdek.lockin.designsystem.component.CardShape
import xyz.aezdek.lockin.designsystem.component.Meter
import xyz.aezdek.lockin.model.Format
import xyz.aezdek.lockin.model.Schedule
import xyz.aezdek.lockin.model.StudyState
import xyz.aezdek.lockin.model.Subject

@Composable
internal fun ExamGrid(state: StudyState, today: LocalDate) {
    val columns = if (LocalConfiguration.current.screenWidthDp >= 560) 4 else 2
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Subject.exams.chunked(columns).forEach { rowItems ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                rowItems.forEach { ExamCard(it, state, today, Modifier.weight(1f)) }
                repeat(columns - rowItems.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun ExamCard(subject: Subject, state: StudyState, today: LocalDate, modifier: Modifier) {
    val c = LockIn.colors
    val color = c.of(subject)
    val days = Schedule.daysBetween(today, subject.exam!!)
    val pct = (Schedule.subjectProgress(subject, state) * 100).toInt()
    Column(
        modifier.alpha(if (days < 0) 0.5f else 1f).clip(CardShape).background(c.surface).border(1.dp, c.line, CardShape),
    ) {
        Box(Modifier.fillMaxWidth().height(4.dp).background(color))
        Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 16.dp)) {
            Text(subject.examName!!, style = LockIn.type.strong14, color = c.ink)
            Text(Format.whenExam(days), style = LockIn.type.examWhen, color = c.ink, modifier = Modifier.padding(top = 8.dp))
            Text(Format.shortDay(subject.exam!!), style = LockIn.type.small, color = c.muted, modifier = Modifier.padding(bottom = 12.dp))
            Meter(pct / 100f, color, description = "$pct% of ${subject.examName} blocks done")
        }
    }
}
