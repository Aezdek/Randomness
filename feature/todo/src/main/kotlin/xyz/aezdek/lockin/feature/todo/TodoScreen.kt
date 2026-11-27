package xyz.aezdek.lockin.feature.todo

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import xyz.aezdek.lockin.data.StudyRepository
import xyz.aezdek.lockin.designsystem.LockIn
import xyz.aezdek.lockin.designsystem.component.ButtonKind
import xyz.aezdek.lockin.designsystem.component.CardShape
import xyz.aezdek.lockin.designsystem.component.Empty
import xyz.aezdek.lockin.designsystem.component.Group
import xyz.aezdek.lockin.designsystem.component.LinkButton
import xyz.aezdek.lockin.designsystem.component.ListCard
import xyz.aezdek.lockin.designsystem.component.Page
import xyz.aezdek.lockin.designsystem.component.PageHeader
import xyz.aezdek.lockin.designsystem.component.Pill
import xyz.aezdek.lockin.designsystem.component.PillButton
import xyz.aezdek.lockin.designsystem.component.SectionTitle
import xyz.aezdek.lockin.designsystem.component.TodoRow
import xyz.aezdek.lockin.designsystem.mix
import xyz.aezdek.lockin.model.StudyState
import xyz.aezdek.lockin.model.Subject

@Composable
fun TodoRoute(repository: StudyRepository) {
    val state by repository.state.collectAsStateWithLifecycle()
    TodoScreen(state, repository::addTodo, repository::toggleTodo, repository::removeTodo, repository::clearDoneTodos)
}

@Composable
fun TodoScreen(
    state: StudyState,
    onAdd: (String, Subject?) -> Unit,
    onToggle: (String) -> Unit,
    onRemove: (String) -> Unit,
    onClearDone: () -> Unit,
) {
    val all = state.todos
    val open = all.filter { !it.done }
    val done = all.filter { it.done }
    Page {
        item {
            PageHeader(
                "To-do",
                if (all.isNotEmpty()) "${open.size} open, ${done.size} done" else "Anything that isn’t a study block goes here.",
            )
        }
        item { AddForm(onAdd) }
        item {
            when {
                open.isNotEmpty() -> Group { ListCard { open.forEach { t -> row { TodoRow(t, { onToggle(t.id) }, { onRemove(t.id) }) } } } }
                all.isNotEmpty() -> Empty("All clear. Add the next thing when it comes up.")
                else -> Empty("Nothing yet. Add things like a question for your teacher, a paper to print, or a topic to ask about.")
            }
        }
        if (done.isNotEmpty()) item {
            Group {
                SectionTitle("Done") { LinkButton("Clear ${done.size} done", onClearDone) }
                ListCard { done.forEach { t -> row { TodoRow(t, { onToggle(t.id) }, { onRemove(t.id) }) } } }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddForm(onAdd: (String, Subject?) -> Unit) {
    val c = LockIn.colors
    var text by rememberSaveable { mutableStateOf("") }
    var subjectLabel by rememberSaveable { mutableStateOf<String?>(null) }
    val focus = remember { FocusRequester() }
    val submit = {
        val t = text.trim()
        if (t.isNotEmpty()) {
            onAdd(t, Subject.fromLabel(subjectLabel))
            text = ""
            focus.requestFocus()
        }
    }
    Column(Modifier.padding(bottom = 28.dp)) {
        BasicTextField(
            value = text,
            onValueChange = { text = it.take(140) },
            singleLine = true,
            textStyle = LockIn.type.body.copy(fontSize = 17.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium, color = c.ink),
            cursorBrush = SolidColor(c.ink),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submit() }),
            modifier = Modifier.fillMaxWidth().focusRequester(focus).semantics { contentDescription = "New to-do" },
            decorationBox = { inner ->
                Row(
                    Modifier.fillMaxWidth().clip(CardShape).background(c.surface).border(1.dp, c.line, CardShape)
                        .padding(horizontal = 16.dp, vertical = 15.dp),
                ) {
                    if (text.isEmpty()) Text("Print Maths 2023 paper 12", style = LockIn.type.body.copy(fontSize = 17.sp), color = c.muted.copy(alpha = 0.75f))
                    inner()
                }
            },
        )
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FlowRow(
                Modifier.weight(1f).selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                (listOf<Subject?>(null) + Subject.studied).forEach { s ->
                    val selected = subjectLabel == s?.label
                    val color = c.of(s)
                    Text(
                        s?.label ?: "No subject",
                        style = LockIn.type.strong14,
                        color = if (selected) color else c.muted,
                        modifier = Modifier.clip(Pill)
                            .background(if (selected) mix(color, 12f, c.surface) else c.surface)
                            .border(1.dp, if (selected) color else c.line, Pill)
                            .selectable(selected, role = Role.RadioButton) { subjectLabel = s?.label }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
            PillButton("Add", onClick = submit, kind = ButtonKind.Ink, compact = true)
        }
    }
}
