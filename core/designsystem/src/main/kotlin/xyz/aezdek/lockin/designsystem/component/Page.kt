package xyz.aezdek.lockin.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Space the app's bars take at the top and bottom, so page content can scroll underneath them. */
data class PageInsets(val top: Dp = 0.dp, val bottom: Dp = 0.dp)

val LocalPageInsets = compositionLocalOf { PageInsets() }

/** `.main`: one centred, 680dp-wide scrolling column with the web's 28/20 padding. */
@Composable
fun Page(state: LazyListState = rememberLazyListState(), content: LazyListScope.() -> Unit) {
    val insets = LocalPageInsets.current
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            state = state,
            modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = insets.top + 28.dp, bottom = insets.bottom + 24.dp),
            content = content,
        )
    }
}
