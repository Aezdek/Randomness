package xyz.aezdek.lockin.feature.topics

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import xyz.aezdek.lockin.data.StudyRepository
import xyz.aezdek.lockin.designsystem.LockIn
import xyz.aezdek.lockin.designsystem.component.CheckCircle
import xyz.aezdek.lockin.designsystem.component.Hint
import xyz.aezdek.lockin.designsystem.component.ListCard
import xyz.aezdek.lockin.designsystem.component.Meter
import xyz.aezdek.lockin.designsystem.component.Pill
import xyz.aezdek.lockin.designsystem.component.Pip
import xyz.aezdek.lockin.designsystem.component.SectionTitle
import xyz.aezdek.lockin.designsystem.component.Tag
import xyz.aezdek.lockin.designsystem.mix
import xyz.aezdek.lockin.model.CS_CHAPTERS
import xyz.aezdek.lockin.model.Concepts
import xyz.aezdek.lockin.model.CsChapter
import xyz.aezdek.lockin.model.CsCheckpoint
import xyz.aezdek.lockin.model.CsSubtopic
import xyz.aezdek.lockin.model.CsWeight
import xyz.aezdek.lockin.model.StudyState
import xyz.aezdek.lockin.model.Topicals

class TrackerActions(
    val cycleConcepts: (CsSubtopic) -> Unit,
    val cycleTopicals: (CsSubtopic) -> Unit,
    val setNotes: (CsSubtopic, String) -> Unit,
    val toggleCheckpoint: (CsCheckpoint) -> Unit,
) {
    constructor(r: StudyRepository) : this(r::cycleConcepts, r::cycleTopicals, r::setNotes, r::toggleCheckpoint)
}

/** Comp Sci as the AS 9618 tracker: every chapter, both columns, notes and revision checkpoints. */
internal fun LazyListScope.csTracker(state: StudyState, actions: TrackerActions) {
    item(key = "cs-head") { CsHeader(state) }
    for (paper in listOf(1, 2)) {
        item(key = "cs-paper-$paper") {
            Text(
                if (paper == 1) "Paper 1, Theory Fundamentals" else "Paper 2, Problem-solving and Programming",
                style = LockIn.type.strong14, color = LockIn.colors.muted,
                modifier = Modifier.padding(bottom = 8.dp, top = if (paper == 2) 8.dp else 0.dp),
            )
        }
        CS_CHAPTERS.filter { it.paper == paper }.forEach { ch ->
            item(key = "cs-${ch.number}") { Chapter(ch, state, actions) }
        }
    }
    item(key = "cs-end") { androidx.compose.foundation.layout.Spacer(Modifier.size(32.dp)) }
}

@Composable
private fun CsHeader(state: StudyState) {
    val c = LockIn.colors
    val subs = CS_CHAPTERS.flatMap { it.subtopics }
    val score = state.csScore()
    val clear = subs.count { state.concepts(it) == Concepts.CLEAR }
    val practiced = subs.count { state.topicals(it) == Topicals.DONE }
    SectionTitle("Comp Sci 9618") {
        Text("${Math.round(score * 100)}%", style = LockIn.type.group.copy(fontSize = androidx.compose.ui.unit.TextUnit(18f, androidx.compose.ui.unit.TextUnitType.Sp)), color = c.cs)
    }
    Meter(score.toFloat(), c.cs, Modifier.padding(bottom = 12.dp))
    Hint("$clear of ${subs.size} subtopics clear, $practiced with topicals done. Tap Concepts or Topicals to move them on.")
}


@Composable
private fun weightColor(w: CsWeight): Color = when (w) {
    CsWeight.HIGH -> LockIn.colors.exam
    CsWeight.MEDIUM -> LockIn.colors.physics
    CsWeight.CORE -> LockIn.colors.cs
    CsWeight.STANDARD -> LockIn.colors.muted
}

@Composable
private fun Chapter(ch: CsChapter, state: StudyState, actions: TrackerActions) {
    val c = LockIn.colors
    var open by rememberSaveable(ch.number) { mutableStateOf(false) }
    val clear = state.clearCount(ch)
    val practiced = state.topicalsDone(ch)
    val n = ch.subtopics.size
    val score = ch.subtopics.sumOf { state.concepts(it).score + state.topicals(it).score } / (2.0 * n)
    Column(Modifier.padding(bottom = 10.dp)) {
        ListCard {
            row {
                Column(
                    Modifier.fillMaxWidth()
                        .clickable(role = Role.Button, onClickLabel = if (open) "Collapse" else "Expand") { open = !open }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(ch.title, style = LockIn.type.rowTask.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), color = c.ink, modifier = Modifier.weight(1f))
                        Tag(ch.weight.label, weightColor(ch.weight), Modifier.padding(top = 2.dp))
                        Chevron(open)
                    }
                    Text("$clear/$n clear, $practiced/$n topicals done", style = LockIn.type.meta, color = c.muted, modifier = Modifier.padding(top = 2.dp, bottom = 10.dp))
                    Meter(score.toFloat(), c.cs)
                }
            }
            if (open) {
                row { Text(ch.weightNote.replaceFirstChar { it.uppercase() }, style = LockIn.type.meta, color = c.muted, modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) }
                ch.items.forEach { item ->
                    row {
                        when (item) {
                            is CsSubtopic -> SubtopicRow(item, state, actions)
                            is CsCheckpoint -> CheckpointRow(item, state.revised(item)) { actions.toggleCheckpoint(item) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Chevron(open: Boolean) {
    val muted = LockIn.colors.muted
    val angle by animateFloatAsState(if (open) 180f else 0f, label = "chevron")
    Canvas(Modifier.padding(top = 4.dp).size(16.dp).rotate(angle)) {
        val s = size.width / 16f
        drawLine(muted, Offset(3 * s, 6 * s), Offset(8 * s, 11 * s), 1.8f * s, StrokeCap.Round)
        drawLine(muted, Offset(8 * s, 11 * s), Offset(13 * s, 6 * s), 1.8f * s, StrokeCap.Round)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SubtopicRow(s: CsSubtopic, state: StudyState, actions: TrackerActions) {
    val c = LockIn.colors
    val concepts = state.concepts(s)
    val topicals = state.topicals(s)
    val notes = state.notes(s)
    var editing by rememberSaveable(s.id) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp)) {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Pip(concepts.ordinal, c.cs, Modifier.padding(top = 2.dp))
            Text("${s.id.substringAfter('.')}. ${s.name}", style = LockIn.type.rowTask, color = c.ink, modifier = Modifier.weight(1f))
        }
        FlowRow(
            Modifier.padding(start = 30.dp, top = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            StateChip("Concepts", concepts.label, concepts.score, c.cs) { actions.cycleConcepts(s) }
            StateChip("Topicals", topicals.label, topicals.score, c.stats) { actions.cycleTopicals(s) }
            StateChip("Notes", if (notes.isBlank()) "Add" else "Edit", 0.0, c.muted, outlined = true) { editing = !editing }
        }
        if (notes.isNotBlank() && !editing) {
            Text(notes, style = LockIn.type.meta, color = c.muted, modifier = Modifier.padding(start = 30.dp, top = 8.dp))
        }
        AnimatedVisibility(editing) {
            NotesField(notes, onSave = { actions.setNotes(s, it) }, onDone = { editing = false }, modifier = Modifier.padding(start = 30.dp, top = 10.dp))
        }
    }
}

@Composable
private fun StateChip(label: String, value: String, score: Double, color: Color, outlined: Boolean = false, onClick: () -> Unit) {
    val c = LockIn.colors
    val active = score > 0
    val fg = if (active) color else c.muted
    Row(
        Modifier.clip(Pill)
            .background(if (score >= 1.0) mix(color, 14f, c.surface) else c.surface)
            .border(1.dp, if (active) color else c.line, Pill)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = "$label: $value"
                if (!outlined) stateDescription = value
            }
            .padding(horizontal = 11.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = LockIn.type.tag.copy(fontSize = LockIn.type.meta.fontSize), color = c.muted)
        Text(value, style = LockIn.type.tag.copy(fontSize = LockIn.type.meta.fontSize), color = fg)
    }
}

@Composable
private fun CheckpointRow(cp: CsCheckpoint, revised: Boolean, onToggle: () -> Unit) {
    val c = LockIn.colors
    Row(
        Modifier.fillMaxWidth().background(mix(c.gold, 10f, c.surface)).padding(start = 7.dp, end = 16.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CheckCircle(revised, c.gold, "Revision checkpoint, ${cp.label}", onToggle)
        Column(Modifier.weight(1f).padding(start = 9.dp)) {
            Text("Revision checkpoint", style = LockIn.type.strong14, color = c.gold)
            Text(if (revised) "${cp.label}. Revised." else "${cp.label} before moving on.", style = LockIn.type.meta, color = c.muted)
        }
    }
}
