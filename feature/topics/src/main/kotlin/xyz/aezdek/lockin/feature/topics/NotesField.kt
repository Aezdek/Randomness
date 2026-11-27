package xyz.aezdek.lockin.feature.topics

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import xyz.aezdek.lockin.designsystem.LockIn
import xyz.aezdek.lockin.designsystem.component.CardShape
import xyz.aezdek.lockin.designsystem.component.LinkButton

/** "Notes / weak areas". Saves 600 ms after you stop typing, and again when the field closes. */
@Composable
internal fun NotesField(initial: String, onSave: (String) -> Unit, onDone: () -> Unit, modifier: Modifier = Modifier) {
    val c = LockIn.colors
    var text by remember { mutableStateOf(initial) }
    val save by rememberUpdatedState(onSave)
    LaunchedEffect(text) {
        delay(600)
        save(text)
    }
    DisposableEffect(Unit) { onDispose { save(text) } }
    Column(modifier.fillMaxWidth()) {
        BasicTextField(
            value = text,
            onValueChange = { text = it.take(2000) },
            textStyle = LockIn.type.meta.copy(color = c.ink),
            cursorBrush = SolidColor(c.ink),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            minLines = 2,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Notes and weak areas" },
            decorationBox = { inner ->
                Box(Modifier.fillMaxWidth().background(c.bg, CardShape).border(1.dp, c.line, CardShape).padding(12.dp)) {
                    if (text.isEmpty()) Text("What do you keep getting wrong?", style = LockIn.type.meta, color = c.muted.copy(alpha = 0.75f))
                    inner()
                }
            },
        )
        LinkButton("Done", onDone, Modifier.padding(top = 4.dp))
    }
}
