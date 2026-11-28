package xyz.aezdek.hush.ui.shell

import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.Crossfade
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.automirrored.outlined.StickyNote2
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import xyz.aezdek.hush.Graph
import xyz.aezdek.hush.ui.CreateKind
import xyz.aezdek.hush.ui.LocalNav
import xyz.aezdek.hush.ui.Screen
import xyz.aezdek.hush.ui.components.Avatar
import xyz.aezdek.hush.ui.components.Hairline
import xyz.aezdek.hush.ui.theme.Aez
import xyz.aezdek.hush.ui.theme.Brand

/** Where the app is: how deep, and on which screen. Deeper screens slide in over the one below. */
private data class Frame(val depth: Int, val screen: Screen)

/** Screens that come up from the bottom (and go back down) rather than in from the side. */
private val Screen.rises: Boolean get() = this is Screen.Stories || this is Screen.Highlight || this is Screen.Create

/** The signed-in app: the current screen, and the glass tab bar on the main screens. */
@OptIn(ExperimentalAnimationApi::class)
@Composable
fun Shell() {
    val nav = LocalNav.current
    val holder = rememberSaveableStateHolder()
    var creating by remember { mutableStateOf(false) }
    val screen = nav.current
    val me = Graph.client.state.collectAsState().value.me
    // The feed and the messages side by side, as on Instagram: swipe left from the feed for your chats.
    val homePager = rememberPagerState { 2 }
    val onInbox = screen == Screen.Home && homePager.currentPage == 1
    val showBar = !onInbox && (screen.tab || screen == Screen.Activity || (screen is Screen.Profile && screen.userId == me?.id && nav.stack.size == 1))

    // Navigation drives one transition that a back swipe can also scrub: the screen follows your finger, as on Android.
    val frame = Frame(nav.stack.size, screen)
    val seekable = remember { SeekableTransitionState(frame) }
    LaunchedEffect(frame) { if (seekable.targetState != frame || seekable.currentState != frame) seekable.animateTo(frame) }
    val previous = nav.stack.getOrNull(nav.stack.lastIndex - 1)
    PredictiveBackHandler(enabled = previous != null && !creating) { events ->
        val back = Frame(nav.stack.size - 1, previous!!)
        try {
            events.collect { event -> seekable.seekTo(event.progress.coerceIn(0f, 1f) * 0.98f, back) }
            seekable.animateTo(back)
            nav.back()
        } catch (e: CancellationException) {
            seekable.animateTo(frame)
            throw e
        }
    }
    val transition = rememberTransition(seekable, label = "screen")

    CompositionLocalProvider(LocalHomePager provides homePager) {
        Box(Modifier.fillMaxSize().background(Aez.colors.bg)) {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f)) {
                    transition.AnimatedContent(
                        transitionSpec = { motionBetween(initialState, targetState) },
                        contentKey = { "${it.depth}:${it.screen}" },
                    ) { target ->
                        holder.SaveableStateProvider("${target.depth}:${target.screen}") { Route(target.screen, onCreate = { creating = true }) }
                    }
                }
                AnimatedVisibility(
                    showBar,
                    enter = slideInVertically(spring(stiffness = Spring.StiffnessMediumLow)) { it } + fadeIn(),
                    exit = slideOutVertically(tween(160)) { it } + fadeOut(tween(120)),
                ) { BottomBar(screen, onCreate = { creating = true }) }
            }
        }
    }
    if (creating) CreateSheet(onDismiss = { creating = false })
}

/**
 * How one screen gives way to the next. Going deeper, the new screen slides in from the right over the old one, which
 * drifts left and dims; going back is the reverse. Stories and the create screens rise from the bottom. Switching tabs
 * is a quick fade with a touch of scale, as on Instagram.
 */
private fun AnimatedContentTransitionScope<Frame>.motionBetween(from: Frame, to: Frame): ContentTransform {
    val slide = spring<IntOffset>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 520f)
    val fade = tween<Float>(220, easing = FastOutSlowInEasing)
    return when {
        to.depth > from.depth && to.screen.rises ->
            (slideInVertically(slide) { it } + fadeIn(fade)) togetherWith fadeOut(tween(240)) using SizeTransform(clip = false)
        to.depth < from.depth && from.screen.rises ->
            fadeIn(tween(200)) togetherWith (slideOutVertically(slide) { it } + fadeOut(fade)) using SizeTransform(clip = false)
        to.depth > from.depth ->
            (slideInHorizontally(slide) { it } + fadeIn(tween(160))) togetherWith (slideOutHorizontally(slide) { -it / 4 } + fadeOut(tween(260), 0.55f))
        to.depth < from.depth ->
            (slideInHorizontally(slide) { -it / 4 } + fadeIn(tween(260), 0.55f)) togetherWith (slideOutHorizontally(slide) { it } + fadeOut(tween(200)))
        else ->
            (fadeIn(tween(200, 40)) + scaleIn(tween(240, easing = FastOutSlowInEasing), initialScale = 0.985f)) togetherWith fadeOut(tween(110))
    }.apply {
        // The deeper screen is always drawn on top, whichever way it's moving.
        targetContentZIndex = to.depth.toFloat()
    }
}

/** The feed/messages pager, for screens that move it (the messages button, the inbox's back arrow). */
val LocalHomePager = androidx.compose.runtime.staticCompositionLocalOf<PagerState?> { null }

/** The feed with your chats one swipe to the left. */
@Composable
private fun HomeWithInbox() {
    val pager = LocalHomePager.current ?: return xyz.aezdek.hush.ui.feed.Home()
    val scope = rememberCoroutineScope()
    BackHandler(enabled = pager.currentPage == 1) { scope.launch { pager.animateScrollToPage(0) } }
    HorizontalPager(pager, Modifier.fillMaxSize(), key = { it }) { page ->
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                // The page you're leaving drifts back a little, as on Instagram.
                val offset = ((pager.currentPage - page) + pager.currentPageOffsetFraction).coerceIn(-1f, 1f)
                val away = kotlin.math.abs(offset)
                alpha = 1f - 0.25f * away
                scaleX = 1f - 0.03f * away
                scaleY = 1f - 0.03f * away
            },
        ) {
            if (page == 0) xyz.aezdek.hush.ui.feed.Home() else xyz.aezdek.hush.ui.messages.Inbox()
        }
    }
}

@Composable
private fun Route(screen: Screen, onCreate: () -> Unit) {
    Routes.render(screen, onCreate)
}

/** Screen registry: every feature file registers its composable here. */
object Routes {
    @Composable
    fun render(screen: Screen, onCreate: () -> Unit) {
        when (screen) {
            Screen.Home -> HomeWithInbox()
            is Screen.Post -> xyz.aezdek.hush.ui.feed.PostDetail(screen.id)
            Screen.Inbox -> xyz.aezdek.hush.ui.messages.Inbox()
            is Screen.Chat -> xyz.aezdek.hush.ui.messages.Chat(screen.threadId, screen.focus)
            Screen.NewChat -> xyz.aezdek.hush.ui.messages.NewChat()
            is Screen.ThreadInfo -> xyz.aezdek.hush.ui.messages.ThreadInfo(screen.threadId)
            is Screen.Explore -> xyz.aezdek.hush.ui.explore.Explore()
            is Screen.Hashtag -> xyz.aezdek.hush.ui.explore.Hashtag(screen.tag)
            Screen.Activity -> xyz.aezdek.hush.ui.explore.Activity()
            is Screen.Reels -> xyz.aezdek.hush.ui.reels.Reels(screen.startId)
            is Screen.Profile -> xyz.aezdek.hush.ui.profile.Profile(screen.userId)
            Screen.EditProfile -> xyz.aezdek.hush.ui.profile.EditProfile()
            is Screen.FollowList -> xyz.aezdek.hush.ui.profile.FollowList(screen.userId, screen.followers)
            is Screen.Stories -> xyz.aezdek.hush.ui.stories.StoryViewer(screen.userIds, screen.start)
            is Screen.Highlight -> xyz.aezdek.hush.ui.stories.HighlightViewer(screen.highlightId)
            is Screen.Create -> when (screen.kind) {
                CreateKind.POST -> xyz.aezdek.hush.ui.create.CreatePost()
                CreateKind.STORY -> xyz.aezdek.hush.ui.create.CreateStory()
                CreateKind.REEL -> xyz.aezdek.hush.ui.create.CreateReel()
                CreateKind.NOTE -> xyz.aezdek.hush.ui.create.CreateNote()
            }
            is Screen.Settings -> xyz.aezdek.hush.ui.settings.Settings(screen.section)
            is Screen.Verify -> xyz.aezdek.hush.ui.settings.Verify(screen.userId)
            Screen.Readiness -> xyz.aezdek.hush.ui.settings.Readiness()
        }
    }
}

@Composable
private fun BottomBar(screen: Screen, onCreate: () -> Unit) {
    val nav = LocalNav.current
    val state by Graph.client.state.collectAsState()
    val index by Graph.client.index.collectAsState()
    val me = state.me
    Column(Modifier.fillMaxWidth().background(Aez.colors.glass).navigationBarsPadding()) {
        Hairline()
        Row(Modifier.fillMaxWidth().height(54.dp), horizontalArrangement = Arrangement.SpaceAround, verticalAlignment = Alignment.CenterVertically) {
            val pager = LocalHomePager.current
            val scope = rememberCoroutineScope()
            Tab(if (screen == Screen.Home) Icons.Filled.Home else Icons.Outlined.Home, "Home", screen == Screen.Home) {
                // Home again while on the feed: back to the top of it, chats closed.
                scope.launch { if (screen == Screen.Home) pager?.animateScrollToPage(0) else pager?.scrollToPage(0) }
                nav.go(Screen.Home)
            }
            Tab(if (screen is Screen.Explore) Icons.Filled.Search else Icons.Outlined.Search, "Search", screen is Screen.Explore) { nav.go(Screen.Explore()) }
            Box(Modifier.size(48.dp).clip(CircleShape).clickable(onClick = onCreate), contentAlignment = Alignment.Center) {
                Box(Modifier.size(width = 36.dp, height = 28.dp).clip(RoundedCornerShape(10.dp)).background(Brand.gradient), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Add, "Create", tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(20.dp))
                }
            }
            Tab(if (screen is Screen.Reels) Icons.Filled.Movie else Icons.Outlined.Movie, "Reels", screen is Screen.Reels) { nav.go(Screen.Reels()) }
            Box(
                Modifier.size(48.dp).clip(CircleShape).clickable { me?.let { nav.root(Screen.Profile(it.id)) } },
                contentAlignment = Alignment.Center,
            ) {
                val selected = screen is Screen.Profile && screen.userId == me?.id
                Box(
                    Modifier.size(30.dp).then(if (selected) Modifier.background(Aez.colors.text, CircleShape).padding(2.dp) else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    Avatar(me?.id, if (selected) 26.dp else 28.dp, index, me?.username)
                }
            }
        }
    }
}

@Composable
private fun Tab(icon: ImageVector, label: String, selected: Boolean = false, onClick: () -> Unit) {
    // A quick squash on press and a little pop when it becomes the current tab.
    val press = remember { MutableInteractionSource() }
    val pressed by press.collectIsPressedAsState()
    val scale by animateFloatAsState(
        when { pressed -> 0.84f; selected -> 1.06f; else -> 1f },
        spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium), label = "tab",
    )
    Box(
        Modifier.size(48.dp).clip(CircleShape).clickable(press, indication = null, onClick = onClick).graphicsLayer { scaleX = scale; scaleY = scale },
        contentAlignment = Alignment.Center,
    ) {
        Crossfade(icon, animationSpec = tween(160), label = "icon") { Icon(it, label, tint = Aez.colors.text, modifier = Modifier.size(28.dp)) }
    }
}

@Composable
private fun CreateSheet(onDismiss: () -> Unit) {
    val nav = LocalNav.current
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Aez.colors.elev1) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 28.dp)) {
            Text("Create", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 4.dp, bottom = 12.dp))
            Option(Icons.Outlined.GridView, "Post", "Photos and videos on your profile") { onDismiss(); nav.go(Screen.Create(CreateKind.POST)) }
            Option(Icons.Outlined.AutoStories, "Story", "Disappears from the tray after 24 hours") { onDismiss(); nav.go(Screen.Create(CreateKind.STORY)) }
            Option(Icons.Outlined.Movie, "Reel", "A full-screen vertical video") { onDismiss(); nav.go(Screen.Create(CreateKind.REEL)) }
            Option(Icons.AutoMirrored.Outlined.StickyNote2, "Note", "A short thought above your chats") { onDismiss(); nav.go(Screen.Create(CreateKind.NOTE)) }
            Option(Icons.Outlined.Videocam, "Live", "Go live to your followers", live = true) { onDismiss(); Graph.calls.startLive() }
        }
    }
}

@Composable
private fun Option(icon: ImageVector, title: String, subtitle: String, live: Boolean = false, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(if (live) Brand.live.copy(alpha = 0.15f) else Aez.colors.elev2),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = if (live) Brand.live else Aez.colors.text, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = Aez.colors.text)
            Text(subtitle, fontSize = 13.sp, color = Aez.colors.text2)
        }
    }
}
