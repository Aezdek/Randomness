package xyz.aezdek.lockin.feature.topics

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import xyz.aezdek.lockin.data.StudyRepository
import xyz.aezdek.lockin.designsystem.LockIn
import xyz.aezdek.lockin.designsystem.component.Group
import xyz.aezdek.lockin.designsystem.component.ListCard
import xyz.aezdek.lockin.designsystem.component.Meter
import xyz.aezdek.lockin.designsystem.component.Page
import xyz.aezdek.lockin.designsystem.component.PageHeader
import xyz.aezdek.lockin.designsystem.component.Pip
import xyz.aezdek.lockin.designsystem.component.SectionTitle
import xyz.aezdek.lockin.model.StudyState
import xyz.aezdek.lockin.model.Subject
import xyz.aezdek.lockin.model.TOPICS
import xyz.aezdek.lockin.model.Topic
import xyz.aezdek.lockin.model.TopicStatus

@Composable
fun TopicsRoute(repository: StudyRepository) {
    val state by repository.state.collectAsStateWithLifecycle()
    TopicsScreen(state, TrackerActions(repository), repository::cycleTopic)
}

@Composable
fun TopicsScreen(state: StudyState, cs: TrackerActions, onCycle: (Topic) -> Unit) {
    Page {
        item { PageHeader("Topics", "Tap a topic to move it from not started, to shaky, to done.") }
        // Same order as the web: Maths, Physics, Comp Sci, Stats.
        for (subject in Subject.studied) {
            if (subject == Subject.CS) csTracker(state, cs)
            else item(key = subject.key) { SubjectTopics(subject, state, onCycle) }
        }
    }
}

@Composable
private fun SubjectTopics(subject: Subject, state: StudyState, onCycle: (Topic) -> Unit) {
    val c = LockIn.colors
    val color = c.of(subject)
    val score = state.topicScore(subject)
    Group {
        SectionTitle(subject.examName ?: subject.label) {
            Text("${Math.round(score * 100)}%", style = LockIn.type.group.copy(fontSize = 18.sp), color = color)
        }
        Meter(score.toFloat(), color, Modifier.padding(bottom = 12.dp))
        ListCard {
            TOPICS[subject].orEmpty().forEach { t ->
                row {
                    val status = state.topic(t)
                    Row(
                        Modifier.fillMaxWidth()
                            .clickable(role = Role.Button) { onCycle(t) }
                            .semantics { stateDescription = status.label }
                            .padding(horizontal = 16.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Pip(status.ordinal, color)
                        Text(t.name, style = LockIn.type.rowTask, color = c.ink, modifier = Modifier.weight(1f))
                        Text(
                            status.label,
                            style = LockIn.type.meta.copy(fontWeight = if (status == TopicStatus.DONE) FontWeight.SemiBold else FontWeight.Normal),
                            color = if (status == TopicStatus.DONE) color else c.muted,
                        )
                    }
                }
            }
        }
    }
}
