package xyz.aezdek.lockin.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import xyz.aezdek.lockin.data.DataGraph
import xyz.aezdek.lockin.designsystem.LockIn
import xyz.aezdek.lockin.designsystem.component.LocalPageInsets
import xyz.aezdek.lockin.designsystem.component.PageInsets
import xyz.aezdek.lockin.designsystem.component.rememberNow
import xyz.aezdek.lockin.feature.plan.PlanRoute
import xyz.aezdek.lockin.feature.sync.SyncRoute
import xyz.aezdek.lockin.feature.today.FocusOverlay
import xyz.aezdek.lockin.feature.today.TodayRoute
import xyz.aezdek.lockin.feature.todo.TodoRoute
import xyz.aezdek.lockin.feature.topics.TopicsRoute

@Composable
fun LockInApp(graph: DataGraph) {
    var current by rememberSaveable { mutableStateOf(Destination.TODAY) }
    var focusing by rememberSaveable { mutableStateOf(false) }
    var navHeight by rememberSaveable { mutableStateOf(84) }
    val now = rememberNow(periodMs = if (focusing) 5_000 else 15_000, source = graph.time::now)
    val density = LocalDensity.current

    BackHandler(enabled = current != Destination.TODAY && !focusing) {
        current = if (current == Destination.SYNC) Destination.TODAY else Destination.TODAY
    }

    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    CompositionLocalProvider(LocalPageInsets provides PageInsets(top = top, bottom = navHeight.dp)) {
        Box(Modifier.fillMaxSize().background(LockIn.colors.bg)) {
            AnimatedContent(
                targetState = current,
                transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) },
                label = "destination",
            ) { dest ->
                when (dest) {
                    Destination.TODAY -> TodayRoute(
                        graph.repository, now,
                        onFocus = { focusing = true },
                        onOpenTodo = { current = Destination.TODO },
                        onOpenSync = { current = Destination.SYNC },
                    )
                    Destination.PLAN -> PlanRoute(graph.repository, now.toLocalDate())
                    Destination.TODO -> TodoRoute(graph.repository)
                    Destination.TOPICS -> TopicsRoute(graph.repository)
                    Destination.SYNC -> SyncRoute(graph, onBack = { current = Destination.TODAY })
                }
            }
            BottomNav(
                current = current,
                onSelect = { current = it },
                onMeasured = { px -> navHeight = with(density) { px.toDp().value.toInt() } },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
            AnimatedVisibility(focusing, enter = fadeIn(tween(200)), exit = fadeOut(tween(160))) {
                FocusOverlay(now, onLeave = { focusing = false })
            }
        }
    }
}
