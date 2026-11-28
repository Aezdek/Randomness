package xyz.aezdek.hush.ui.messages

import xyz.aezdek.hush.ui.components.AezButton
import xyz.aezdek.hush.ui.components.AezField
import xyz.aezdek.hush.ui.components.EmojiPicker
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.material3.ModalBottomSheet
import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Forward
import androidx.compose.material.icons.automirrored.outlined.Reply
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Poll
import androidx.compose.material.icons.outlined.Add
import xyz.aezdek.hush.client.isAlbum
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PhoneMissed
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Stable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import xyz.aezdek.hush.Graph
import xyz.aezdek.hush.uploads.ChatUploadRow
import xyz.aezdek.hush.uploads.Uploads
import xyz.aezdek.hush.client.AppState
import xyz.aezdek.hush.client.ChatCustom
import xyz.aezdek.hush.client.sendNudge
import xyz.aezdek.hush.client.Display
import xyz.aezdek.hush.client.ChatThemes
import xyz.aezdek.hush.client.Entity
import xyz.aezdek.hush.client.Index
import xyz.aezdek.hush.media.EncryptedDataSource
import xyz.aezdek.hush.media.MediaKind
import xyz.aezdek.hush.media.MediaPrep
import xyz.aezdek.hush.media.VideoPlayer
import xyz.aezdek.hush.media.VoiceRecorder
import xyz.aezdek.hush.protocol.Audience
import xyz.aezdek.hush.protocol.ChatEvent
import xyz.aezdek.hush.protocol.MediaRef
import xyz.aezdek.hush.protocol.MessagePayload
import xyz.aezdek.hush.protocol.MessageType
import xyz.aezdek.hush.protocol.Poll
import xyz.aezdek.hush.protocol.VotePayload
import xyz.aezdek.hush.protocol.Kind
import xyz.aezdek.hush.protocol.ReactionPayload
import xyz.aezdek.hush.protocol.StoryPayload
import xyz.aezdek.hush.service.ConnectionService
import xyz.aezdek.hush.ui.LocalNav
import xyz.aezdek.hush.ui.Screen
import xyz.aezdek.hush.ui.components.ActionSheet
import xyz.aezdek.hush.ui.components.Avatar
import xyz.aezdek.hush.ui.components.IconAction
import xyz.aezdek.hush.ui.components.MediaImage
import xyz.aezdek.hush.ui.components.RichText
import xyz.aezdek.hush.ui.components.SheetItem
import xyz.aezdek.hush.ui.components.Spinner
import xyz.aezdek.hush.ui.components.TopBar
import xyz.aezdek.hush.ui.components.ago
import xyz.aezdek.hush.ui.feed.post
import xyz.aezdek.hush.ui.theme.Aez
import xyz.aezdek.hush.ui.theme.LocalAez
import xyz.aezdek.hush.ui.theme.Brand
import java.text.DateFormat
import java.util.Date

private val EMOJI = Regex("^(\\p{So}|\\p{Cn}|[\\uD83C-\\uDBFF\\uDC00-\\uDFFF\\u200D\\uFE0F\\u2600-\\u27BF]){1,8}$")
private val QUICK = listOf("❤️", "😂", "😮", "😢", "😡", "👍")
/** The "+" in the reaction row: the emojis people react with most, as on Instagram (same list as the web app). */
@Composable
fun Chat(threadId: String, focus: String? = null) {
    val nav = LocalNav.current
    val context = LocalContext.current
    val state by Graph.client.state.collectAsState()
    val index by Graph.client.index.collectAsState()
    val me = state.me ?: return
    val thread = state.threads[threadId]
    if (thread == null) {
        Column(Modifier.fillMaxSize()) {
            TopBar("Chat")
            Spinner()
        }
        return
    }
    val messages = index.messages[threadId].orEmpty()
    val others = thread.members.map { it.userId }.filter { it != me.id }
    val custom = index.chatCustom(threadId)
    val theme = ChatThemes.byId(custom.theme) ?: ChatThemes.all.first()
    val themeBrush = Brush.linearGradient(theme.colors.map { Color(it) })
    val look = theme.look(Aez.colors.isDark)
    val accent = Color(look?.accent ?: theme.colors[0])
    var vanish by remember(threadId) { mutableStateOf(Graph.prefs.vanish(threadId)) }
    var replyTo by remember { mutableStateOf<Entity?>(null) }
    var editing by remember { mutableStateOf<Entity?>(null) }
    var menu by remember { mutableStateOf<Entity?>(null) }
    var forwarding by remember { mutableStateOf<MessagePayload?>(null) }
    var polling by remember { mutableStateOf(false) }
    var extras by remember { mutableStateOf(false) }
    var extra by remember { mutableStateOf<ChatExtra?>(null) }
    var gallery by remember(threadId) { mutableStateOf(true) }
    val pending = remember(threadId) { mutableStateListOf<PendingText>() }
    var once by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    DisposableEffect(threadId) {
        ConnectionService.visibleThread = threadId
        Graph.notifier.cancelChat(threadId)
        onDispose { if (ConnectionService.visibleThread == threadId) ConnectionService.visibleThread = null }
    }
    // Vanish mode, disappearing messages and view-once photos: Android blocks screenshots and screen recording of the
    // chat (FLAG_SECURE). On Android 14+, a screenshot that gets through anyway is told to the chat.
    val protected = vanish || custom.disappearAfter > 0 || messages.any { it.dto.audience == Audience.ONCE }
    val activity = remember(context) { context.findActivity() }
    DisposableEffect(protected, activity) {
        val window = activity?.window
        if (!protected || window == null) return@DisposableEffect onDispose {}
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        val callback = if (android.os.Build.VERSION.SDK_INT >= 34) {
            android.app.Activity.ScreenCaptureCallback {
                Graph.launch { Graph.client.composer.sendChatEvent(threadId, ChatEvent(screenshot = true)) }
            }.also { runCatching { activity.registerScreenCaptureCallback(activity.mainExecutor, it) } }
        } else null
        onDispose {
            // Unless the disguise keeps the window secure anyway (before Android 13: see Disguise.wantsSecureWindow).
            if (!xyz.aezdek.hush.disguise.Disguise.wantsSecureWindow()) window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
            if (android.os.Build.VERSION.SDK_INT >= 34 && callback != null) runCatching { activity.unregisterScreenCaptureCallback(callback) }
        }
    }
    val notesToSelf = !thread.isGroup && others.isEmpty()
    val album = index.isAlbum(threadId)

    val lastId = messages.lastOrNull()?.id
    LaunchedEffect(lastId) {
        val mine = thread.members.firstOrNull { it.userId == me.id }
        val last = messages.lastOrNull()
        if (mine != null && last != null && last.dto.receivedAt > mine.lastReadAt) runCatching { Graph.client.composer.markRead(threadId) }
    }

    /** Sends a text you just wrote; it shows at once with a paper plane, and waits for a retry if it doesn't go. */
    fun deliver(item: PendingText) {
        item.failed = false
        Graph.scope.launch {
            val sent = try {
                Graph.client.composer.sendMessage(threadId, MessagePayload(MessageType.TEXT, text = item.text, replyTo = item.replyTo), audience = item.audience)
                true
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                false
            }
            if (sent) pending.remove(item) else item.failed = true
        }
    }

    fun send(payload: MessagePayload, audience: String = if (vanish) Audience.VANISH else Audience.THREAD) {
        Graph.launch { Graph.client.composer.sendMessage(threadId, payload, audience = audience) }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(10)) { uris: List<Uri> ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        val viewOnce = once
        once = false
        val audience = if (viewOnce) Audience.ONCE else if (vanish) Audience.VANISH else Audience.THREAD
        val videos = uris.count { MediaPrep.isVideo(context, it) }
        val title = when {
            uris.size > 1 -> "${uris.size} photos and videos"
            videos == 1 -> "Video"
            else -> "Photo"
        }
        // The app's own upload, not this screen's: leaving the chat or the app doesn't stop it (see Uploads).
        Uploads.start(context, Uploads.Kind.MESSAGE, title, uris.first(), threadId) {
            val n = uris.size
            val refs = uris.mapIndexed { i, uri ->
                val base = i.toFloat() / n
                val prepared = if (MediaPrep.isVideo(context, uri)) {
                    step("Optimising", base)
                    MediaPrep.prepareVideo(context, uri, MediaKind.MESSAGE) { f -> step("Optimising", base + f * 0.5f / n) }
                } else {
                    step("Preparing", base)
                    MediaPrep.prepareImage(context, uri, MediaKind.MESSAGE)
                }
                Graph.client.media.upload(prepared) { f -> step("Sending", base + (0.5f + 0.5f * f) / n) }
            }
            step("Sending", 1f)
            Graph.client.composer.sendMessage(threadId, MessagePayload(MessageType.MEDIA, media = refs), audience = audience)
        }
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) sendFileInBackground(context, threadId, uri)
    }
    var lastNudge by remember(threadId) { mutableLongStateOf(0L) }

    val title = index.threadTitle(thread, state.users, me.id)
    val typing = state.typing[threadId].orEmpty().filter { (u, until) -> u != me.id && until > System.currentTimeMillis() }.keys
    val online = others.any { state.presence[it] == true }
    val lastActive = others.mapNotNull { state.users[it]?.lastActiveAt }.maxOrNull()
    val subtitle = when {
        notesToSelf -> "Only you can see this"
        album -> "Shared album · ${thread.members.size} members"
        typing.isNotEmpty() -> "typing…"
        online -> "Active now"
        lastActive != null -> ago(lastActive).let { if (it == "now") "Active now" else "Active $it ago" }
        thread.isGroup -> "${thread.members.size} members"
        else -> null
    }

    // A theme with a background turns the whole chat into its palette: its dark or light version, as the app is.
    val base = Aez.colors
    val palette = when {
        look == null -> base
        base.isDark -> base.copy(
            bg = Color.Transparent, elev1 = Color(0x1AFFFFFF), elev2 = Color(0x26FFFFFF), elev3 = Color(0x33FFFFFF),
            text = Color.White, text2 = Color(0xB8FFFFFF), text3 = Color(0x80FFFFFF), border = Color(0x1AFFFFFF), borderStrong = Color(0x33FFFFFF),
            glass = Color(0x3D000000), bubbleOther = Color(look.received),
        )
        else -> base.copy(
            bg = Color.Transparent, elev1 = Color(0xB3FFFFFF), elev2 = Color(0xD9FFFFFF), elev3 = Color(0xFFFFFFFF),
            text = Color(0xFF0B0B0E), text2 = Color(0x9E000000), text3 = Color(0x6B000000), border = Color(0x14000000), borderStrong = Color(0x24000000),
            glass = Color(0x9EFFFFFF), bubbleOther = Color(look.received),
        )
    }
    val chatBackground = if (look != null) {
        Modifier.background(Brush.verticalGradient(look.background.map { Color(it) }))
            .drawBehind {
                // A soft glow of the theme's accent at the top, as on the web.
                val glow = accent.copy(alpha = if (base.isDark) 0.18f else 0.12f)
                drawRect(Brush.radialGradient(listOf(glow, Color.Transparent), center = Offset(size.width / 2f, 0f), radius = size.width * 0.9f))
            }
            .chatScene(theme, dark = base.isDark)
    } else Modifier.background(base.bg)
    CompositionLocalProvider(LocalAez provides palette) {
    Column(Modifier.fillMaxSize().then(chatBackground)) {
        TopBar(
            title, subtitle = subtitle,
            leading = {
                Avatar(others.firstOrNull() ?: me.id, 36.dp, index, state.users[others.firstOrNull() ?: me.id]?.username, online = online) {
                    if (!thread.isGroup) others.firstOrNull()?.let { nav.go(Screen.Profile(it)) }
                }
            },
            actions = {
                if (album) {
                    Text(if (gallery) "Chat" else "Gallery", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Aez.colors.text,
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(Aez.colors.elev2).clickable { gallery = !gallery }.padding(horizontal = 14.dp, vertical = 7.dp))
                } else if (!notesToSelf) {
                    IconAction(Icons.Outlined.Call, "Audio call", { Graph.calls.start(threadId, video = false) }, size = 24.dp)
                    IconAction(Icons.Outlined.Videocam, "Video call", { Graph.calls.start(threadId, video = true) }, size = 26.dp)
                }
                IconAction(Icons.Outlined.Info, "Details", { nav.go(Screen.ThreadInfo(threadId)) }, size = 24.dp)
            },
        )
        if (vanish) {
            Text("Vanish mode: seen messages disappear when you leave the chat", color = Color.White, fontSize = 12.sp, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().background(Brand.messageGradient).padding(6.dp))
        } else if (custom.disappearAfter > 0) {
            Text("New messages disappear after ${xyz.aezdek.hush.protocol.Disappearing.label(custom.disappearAfter)}", color = Aez.colors.text2,
                fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().background(Aez.colors.elev1).padding(6.dp))
        }
        CountdownBar(custom)
        val listState = rememberLazyListState()
        val reversed = messages.asReversed()
        // The list is drawn bottom up (newest first), with the typing bubble as its first item while someone types.
        fun itemOf(messageId: String): Int? = reversed.indexOfFirst { it.id == messageId }.takeIf { it >= 0 }?.let { it + if (typing.isNotEmpty()) 1 else 0 }
        var flash by remember { mutableStateOf<String?>(null) }
        fun jump(messageId: String) {
            val at = itemOf(messageId) ?: return Graph.toast("That message is no longer in the chat")
            scope.launch {
                listState.animateScrollToItem(at)
                flash = messageId
                delay(1400)
                if (flash == messageId) flash = null
            }
        }
        var focused by remember(threadId, focus) { mutableStateOf(focus == null) }
        // Scrolled up to read? New messages don't pull the chat down; the "jump to latest" button counts them instead.
        val scrolledUp by remember { derivedStateOf { listState.firstVisibleItemIndex > 2 } }
        var newBelow by remember(threadId) { mutableIntStateOf(0) }
        var seenSize by remember(threadId) { mutableIntStateOf(-1) }
        var newestSeen by remember(threadId) { mutableStateOf<String?>(null) }
        LaunchedEffect(messages.size) {
            val first = seenSize < 0
            val grew = messages.size > seenSize
            val added = messages.size - seenSize.coerceAtLeast(0)
            seenSize = messages.size
            // Was the newest message on screen when these arrived? The list keeps its place on what it showed, so a burst
            // of several new messages leaves the newest below, out of view; whoever was looking at the latest is taken
            // down to it. (Counting how far up the list is would call that "scrolled up".)
            val wasAtLatest = newestSeen == null || listState.layoutInfo.visibleItemsInfo.any { it.key == newestSeen }
            // The newest message that draws something: list changes, watch updates and a run of nudges draw nothing, and
            // an item with no height can't be "on screen" to tell whether the reader was at the bottom.
            newestSeen = messages.lastOrNull { m ->
                val p = m.payloadAs<MessagePayload>()
                p?.type != MessageType.LIST_CHANGE && p?.type != MessageType.WATCH_STATE && p?.type != MessageType.NUDGE
            }?.id ?: messages.lastOrNull()?.id
            if (!focused && focus != null) {
                focused = true
                jump(focus)
            } else if (messages.isNotEmpty() && (first || wasAtLatest || messages.last().dto.authorId == me.id)) {
                newBelow = 0
                // One new message slides in; a burst (or opening the chat) goes straight there, so a second burst
                // arriving mid-slide can't leave the list stranded halfway.
                if (first || added > 1) listState.scrollToItem(0) else listState.animateScrollToItem(0)
            } else if (grew) newBelow++
        }
        LaunchedEffect(scrolledUp) { if (!scrolledUp) newBelow = 0 }
        val pinned = custom.pinned.asReversed().firstNotNullOfOrNull { id -> messages.firstOrNull { it.id == id } }
        if (pinned != null) {
            val p = pinned.payloadAs<MessagePayload>()
            Row(
                Modifier.fillMaxWidth().background(Aez.colors.elev1).clickable { jump(pinned.id) }.padding(horizontal = 16.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.PushPin, null, tint = Color(theme.colors[1]), modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    (if (pinned.dto.authorId == me.id) "You" else index.nameIn(threadId, pinned.dto.authorId, state.users)) + "  " +
                        (Display.preview(p?.text).takeIf { it.isNotBlank() } ?: if (p?.media?.isNotEmpty() == true) "Photo or video" else "Message"),
                    fontSize = 13.sp, color = Aez.colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                )
                if (custom.pinned.size > 1) Text("${custom.pinned.size} pinned", fontSize = 12.sp, color = Aez.colors.text3)
            }
        }
        val reveal = remember { TimeReveal() }
        val theirRead = thread.members.filter { it.userId != me.id }.minOfOrNull { it.lastReadAt } ?: 0L
        val lastMine = messages.lastOrNull { it.dto.authorId == me.id && it.payloadAs<MessagePayload>()?.type !in xyz.aezdek.hush.client.LINE_TYPES }
        if (album && gallery) {
            AlbumGallery(threadId, index, state, onAdd = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
                modifier = Modifier.weight(1f).fillMaxWidth())
        } else
        Box(Modifier.weight(1f).fillMaxWidth()) {
        LazyColumn(Modifier.fillMaxSize().clipToBounds(), state = listState, reverseLayout = true) {
            // What's on its way to this chat, newest at the bottom; it keeps going if you leave.
            items(Uploads.active.filter { it.threadId == threadId }.reversed(), key = { "upload-" + it.id }) { upload ->
                Box(Modifier.animateItem()) { ChatUploadRow(upload, onRetry = { Uploads.retry(context, upload) }, onDismiss = { Uploads.dismiss(upload) }) }
            }
            items(pending.reversed(), key = { it.id }) { item ->
                Box(Modifier.animateItem()) { PendingBubble(item, themeBrush, Color(theme.mineText)) { deliver(item) } }
            }
            if (typing.isNotEmpty()) item { TypingBubble(typing.first(), index, state) }
            itemsIndexed(reversed, key = { _, m -> m.id }) { reversedIndex, message ->
                // Slides and fades into place when it arrives, rather than popping in.
                Box(Modifier.animateItem()) {
                val i = messages.lastIndex - reversedIndex
                val prev = messages.getOrNull(i - 1)
                val next = messages.getOrNull(i + 1)
                val newDay = prev == null || !sameDay(prev.dto.receivedAt, message.dto.receivedAt)
                val gap = prev != null && message.dto.receivedAt - prev.dto.receivedAt > 30 * 60_000L
                Column {
                    if (newDay || gap) {
                        Text(dayLabel(message.dto.receivedAt), fontSize = 12.sp, color = Aez.colors.text3,
                            fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp))
                    }
                    fun isEvent(e: Entity?) = e?.payloadAs<MessagePayload>()?.type in xyz.aezdek.hush.client.LINE_TYPES
                    // A nudge straight after another from the same person: a hundred of them are still one line.
                    val repeatedNudge = message.payloadAs<MessagePayload>()?.type == MessageType.NUDGE &&
                        prev?.dto?.authorId == message.dto.authorId && prev.payloadAs<MessagePayload>()?.type == MessageType.NUDGE
                    if (!repeatedNudge) Bubble(
                        message, index, state, isGroup = thread.isGroup, themeBrush = themeBrush, themeColor = Color(theme.colors[0]), mineText = Color(theme.mineText),
                        firstOfGroup = prev?.dto?.authorId != message.dto.authorId || newDay || gap || isEvent(prev),
                        lastOfGroup = next?.dto?.authorId != message.dto.authorId || isEvent(next),
                        flash = flash == message.id,
                        reveal = reveal,
                        onLongPress = { menu = message },
                        onReply = { replyTo = message },
                    )
                    if (message === lastMine && theirRead >= message.dto.receivedAt) {
                        Text("Seen", fontSize = 11.sp, color = Aez.colors.text3, textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth().padding(end = 16.dp, top = 2.dp))
                    }
                }
                }
            }
            if (messages.isEmpty()) item { ChatIntro(others.firstOrNull(), title, index, state) }
        }
            androidx.compose.animation.AnimatedVisibility(
                scrolledUp, Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp),
                enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.slideInVertically { it / 2 },
                exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.slideOutVertically { it / 2 },
            ) {
                Row(
                    Modifier.clip(CircleShape).background(if (newBelow > 0) accent else Aez.colors.elev2)
                        .clickable { scope.launch { listState.animateScrollToItem(0) } }
                        .padding(start = 10.dp, end = if (newBelow > 0) 14.dp else 10.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.KeyboardArrowDown, "Jump to latest messages", tint = if (newBelow > 0) Color.White else Aez.colors.text, modifier = Modifier.size(20.dp))
                    if (newBelow > 0) {
                        Spacer(Modifier.width(4.dp))
                        Text(if (newBelow == 1) "1 new message" else "$newBelow new messages", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        Composer(
            threadId = threadId,
            replyTo = replyTo, editing = editing, vanish = vanish, once = once,
            onCancel = { replyTo = null; editing = null },
            onToggleOnce = { once = !once },
            onPick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
            onSend = { text ->
                val edit = editing
                val reply = replyTo
                editing = null
                replyTo = null
                if (edit != null) {
                    val p = edit.payloadAs<MessagePayload>() ?: return@Composer
                    Graph.launch { Graph.client.composer.edit(edit, p.copy(text = text, edited = true)) }
                } else {
                    val item = PendingText(java.util.UUID.randomUUID().toString(), text, reply?.id, if (vanish) Audience.VANISH else Audience.THREAD)
                    pending.add(item)
                    deliver(item)
                }
            },
            quickReaction = custom.quickReaction,
            accent = accent,
            themed = theme.hasBackground,
            onHeart = { send(MessagePayload(MessageType.HEART, text = custom.quickReaction.takeIf { it != ChatCustom.DEFAULT_REACTION })) },
            onPoll = { extras = true },
            onVoice = { media ->
                val audience = if (vanish) Audience.VANISH else Audience.THREAD
                Uploads.start(context, Uploads.Kind.MESSAGE, "Voice message", null, threadId) {
                    val ref = Graph.client.media.upload(media) { f -> step("Sending", f * 0.95f) }
                    Graph.client.composer.sendMessage(threadId, MessagePayload(MessageType.VOICE, media = listOf(ref)), audience = audience)
                }
            },
        )
    }
    }
    forwarding?.let { payload -> ShareSheet(null, forward = payload) { forwarding = null } }
    if (polling) {
        PollSheet({ polling = false }) { poll -> send(MessagePayload(MessageType.POLL, text = poll.question, poll = poll), Audience.THREAD) }
    }
    if (extras) {
        ExtrasSheet(thread.isGroup, { extras = false }) { picked ->
            when (picked) {
                ChatExtra.POLL -> polling = true
                ChatExtra.FILE -> filePicker.launch("*/*")
                ChatExtra.NUDGE -> {
                    // No words, and not over and over: one every half minute.
                    if (System.currentTimeMillis() - lastNudge < 30_000) Graph.toast("Give it a moment before nudging again", error = true)
                    else {
                        lastNudge = System.currentTimeMillis()
                        Graph.launch { Graph.client.composer.sendNudge(threadId) }
                    }
                }
                else -> extra = picked
            }
        }
    }
    when (extra) {
        ChatExtra.PLAN -> PlanSheet({ extra = null }) { plan -> Graph.launch { Graph.client.composer.sendPlan(threadId, plan) } }
        ChatExtra.LOCATION -> LocationSheet(threadId) { extra = null }
        ChatExtra.LIST -> ListSheet(threadId) { extra = null }
        ChatExtra.LATER -> LaterSheet(threadId) { extra = null }
        ChatExtra.WATCH -> WatchSheet(threadId) { extra = null }
        ChatExtra.DAILY -> DailySheet(thread, index, state) { extra = null }
        ChatExtra.COUNTDOWN -> CountdownSheet(threadId, custom) { extra = null }
        else -> {}
    }
    menu?.let { message ->
        val mine = message.dto.authorId == me.id
        val p = message.payloadAs<MessagePayload>()
        var more by remember(message.id) { mutableStateOf(false) }
        ActionSheet({ menu = null }) {
            Text(fullTime(message.dto.receivedAt), fontSize = 12.sp, color = Aez.colors.text3, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
            Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                for (emoji in QUICK) {
                    Text(emoji, fontSize = 30.sp, modifier = Modifier.clip(CircleShape).clickable {
                        menu = null
                        Graph.launch { Graph.client.composer.react(message, emoji) }
                    }.padding(6.dp))
                }
                Box(
                    Modifier.size(40.dp).clip(CircleShape).background(if (more) Aez.colors.elev3 else Aez.colors.elev2).clickable { more = !more },
                    contentAlignment = Alignment.Center,
                ) { Text("+", fontSize = 24.sp, color = Aez.colors.text2) }
            }
            if (more) {
                EmojiPicker(onPick = { emoji ->
                    menu = null
                    Graph.launch { Graph.client.composer.react(message, emoji) }
                })
            }
            SheetItem("Reply", Icons.AutoMirrored.Outlined.Reply) { menu = null; replyTo = message }
            val forwardable = message.dto.audience != Audience.VANISH && message.dto.audience != Audience.ONCE &&
                p?.type in setOf(MessageType.TEXT, MessageType.MEDIA, MessageType.VOICE, MessageType.SHARE, MessageType.HEART)
            if (forwardable) SheetItem("Forward", Icons.AutoMirrored.Outlined.Forward) { menu = null; forwarding = p }
            if (p?.type == MessageType.TEXT) {
                SheetItem("Copy", Icons.Outlined.ContentCopy) {
                    menu = null
                    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("message", p.text.orEmpty()))
                }
                if (mine) SheetItem("Edit", Icons.Outlined.Edit) { menu = null; editing = message }
            }
            if (message.dto.audience != Audience.VANISH && message.dto.audience != Audience.ONCE && p?.type != MessageType.SYSTEM) {
                val isPinned = message.id in custom.pinned
                SheetItem(if (isPinned) "Unpin" else "Pin", Icons.Outlined.PushPin) {
                    menu = null
                    Graph.launch { Graph.client.composer.sendChatEvent(threadId, if (isPinned) ChatEvent(unpin = message.id) else ChatEvent(pin = message.id)) }
                }
            }
            if (mine) {
                SheetItem("Unsend", Icons.Outlined.Delete, danger = true) {
                    menu = null
                    Graph.launch { Graph.client.composer.delete(message.id) }
                }
            }
        }
    }
}

/** A group-chat poll: tap an option to vote (again to take it back); everyone sees who voted for what. */
@Composable
private fun PollCard(message: Entity, poll: Poll, index: Index, state: AppState, accent: Color, modifier: Modifier) {
    val me = state.me ?: return
    val votes = index.children[message.id].orEmpty().filter { it.dto.kind == Kind.VOTE }
    val myVote = votes.firstOrNull { it.dto.authorId == me.id }?.payloadAs<VotePayload>()?.option
    Column(
        modifier.widthIn(max = 290.dp).clip(RoundedCornerShape(20.dp)).background(Aez.colors.bubbleOther).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Icon(Icons.Outlined.Poll, null, tint = Aez.colors.text2, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(Display.text(poll.question, 300), fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Aez.colors.text)
        }
        poll.options.take(Display.MAX_POLL_OPTIONS).forEachIndexed { i, option ->
            val voters = votes.filter { it.payloadAs<VotePayload>()?.option == i }
            val share = if (votes.isEmpty()) 0f else voters.size / votes.size.toFloat()
            val chosen = myVote == i
            val shape = RoundedCornerShape(12.dp)
            Box(
                Modifier.fillMaxWidth().clip(shape).border(1.dp, if (chosen) accent else Aez.colors.borderStrong, shape)
                    .clickable { Graph.launch { Graph.client.composer.votePoll(message, i) } },
            ) {
                Box(Modifier.matchParentSize()) { Box(Modifier.fillMaxHeight().fillMaxWidth(share).background(accent.copy(alpha = 0.22f))) }
                Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(option, Modifier.weight(1f), color = Aez.colors.text, fontSize = 14.sp, fontWeight = if (chosen) FontWeight.SemiBold else FontWeight.Normal)
                    for (v in voters.take(3)) Avatar(v.dto.authorId, 18.dp, index, state.users[v.dto.authorId]?.username)
                    if (votes.isNotEmpty()) Text("  ${voters.size}", fontSize = 12.sp, color = Aez.colors.text2)
                }
            }
        }
        Text(
            if (votes.isEmpty()) "No votes yet · tap to vote" else "${votes.size} vote" + if (votes.size == 1) "" else "s",
            fontSize = 12.sp, color = Aez.colors.text3,
        )
    }
}

@Composable
private fun PollSheet(onDismiss: () -> Unit, onSend: (Poll) -> Unit) {
    var question by remember { mutableStateOf("") }
    val options = remember { mutableStateListOf("", "") }
    val filled = options.map { it.trim() }.filter { it.isNotEmpty() }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Aez.colors.elev1) {
        Column(
            Modifier.fillMaxWidth().imePadding().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Poll", fontWeight = FontWeight.Bold, fontSize = 20.sp, color = Aez.colors.text)
            AezField(question, { question = it.take(140) }, "Ask a question…")
            options.forEachIndexed { i, option ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { AezField(option, { options[i] = it.take(60) }, "Option ${i + 1}") }
                    if (options.size > 2) {
                        Text("✕", color = Aez.colors.text2, modifier = Modifier.clip(CircleShape).clickable { options.removeAt(i) }.padding(12.dp))
                    }
                }
            }
            if (options.size < 6) {
                Text("+ Add option", color = Aez.colors.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { options.add("") }.padding(vertical = 8.dp, horizontal = 4.dp))
            }
            AezButton("Send poll", {
                onSend(Poll(question.trim(), filled))
                onDismiss()
            }, Modifier.fillMaxWidth(), enabled = question.isNotBlank() && filled.size >= 2)
            Spacer(Modifier.height(8.dp))
        }
    }
}

/** "Today 21:40", "Yesterday 09:12", "Tuesday 18:03", then the date, as Instagram's chat dividers read. */
private fun dayLabel(at: Long, now: Long = System.currentTimeMillis()): String {
    val time = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(at))
    val days = run {
        val day = 86_400_000L
        val zone = java.util.TimeZone.getDefault()
        (now + zone.getOffset(now)) / day - (at + zone.getOffset(at)) / day
    }
    return when {
        days == 0L -> "Today $time"
        days == 1L -> "Yesterday $time"
        days < 7L -> java.text.SimpleDateFormat("EEEE", java.util.Locale.getDefault()).format(Date(at)) + " $time"
        else -> DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(at)) + ", $time"
    }
}

private fun clock(at: Long) = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(at))
private fun fullTime(at: Long) = DateFormat.getDateTimeInstance(DateFormat.FULL, DateFormat.SHORT).format(Date(at))

/** How far the chat is dragged left to show every message's time (Instagram's gesture), shared by all the rows. */
@Stable
private class TimeReveal {
    var px by mutableFloatStateOf(0f)
}

private fun sameDay(a: Long, b: Long): Boolean {
    val day = 86_400_000L
    val offset = java.util.TimeZone.getDefault().getOffset(a)
    return (a + offset) / day == (b + offset) / day
}

@Composable
private fun ChatIntro(userId: String?, title: String, index: Index, state: AppState) {
    val nav = LocalNav.current
    Column(Modifier.fillMaxWidth().padding(top = 40.dp, bottom = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Avatar(userId, 96.dp, index, state.users[userId]?.username)
        Spacer(Modifier.height(12.dp))
        Text(title, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = Aez.colors.text)
        if (userId != null) {
            Text("View profile", color = Aez.colors.text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
                modifier = Modifier.padding(top = 10.dp).clip(RoundedCornerShape(10.dp)).background(Aez.colors.elev2).clickable { nav.go(Screen.Profile(userId)) }
                    .padding(horizontal = 14.dp, vertical = 8.dp))
        }
        Spacer(Modifier.height(14.dp))
        Text("🔒 Messages and calls are end-to-end encrypted. Not even the server can read them.", color = Aez.colors.text3, fontSize = 12.sp,
            textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 40.dp))
    }
}

@Composable
private fun TypingBubble(userId: String, index: Index, state: AppState) {
    Row(Modifier.padding(start = 12.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.Bottom) {
        Avatar(userId, 28.dp, index, state.users[userId]?.username)
        Spacer(Modifier.width(8.dp))
        Text("•••", color = Aez.colors.text2, fontSize = 18.sp, modifier = Modifier.clip(RoundedCornerShape(18.dp)).background(Aez.colors.bubbleOther).padding(horizontal = 16.dp, vertical = 6.dp))
    }
}

@Composable
private fun Bubble(
    message: Entity, index: Index, state: AppState, isGroup: Boolean, themeBrush: Brush, themeColor: Color, firstOfGroup: Boolean, lastOfGroup: Boolean,
    mineText: Color = Color.White,
    flash: Boolean, reveal: TimeReveal, onLongPress: () -> Unit, onReply: () -> Unit,
) {
    val nav = LocalNav.current
    val me = state.me ?: return
    val p = message.payloadAs<MessagePayload>() ?: return
    // A change to a list shows on the list itself.
    if (p.type == MessageType.LIST_CHANGE || p.type == MessageType.WATCH_STATE) return
    if (p.type == MessageType.NUDGE || p.type == MessageType.ARRIVED) {
        val mine = message.dto.authorId == me.id
        Text(xyz.aezdek.hush.client.lineOf(p, mine, index.nameIn(message.dto.threadId, message.dto.authorId, state.users)), fontSize = 12.sp, color = Aez.colors.text2,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 10.dp))
        return
    }
    if (p.type == MessageType.SYSTEM) {
        // "Ana changed the theme to Ocean": a line in the conversation, not a bubble.
        p.event?.let {
            Text(index.eventText(message.dto.threadId, message.dto.authorId, it, state.users, me.id), fontSize = 12.sp, color = Aez.colors.text2,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 10.dp))
        }
        return
    }
    val mine = message.dto.authorId == me.id
    val reactions = index.reactionsOf(message.id)
    val once = message.dto.audience == Audience.ONCE
    var opened by remember { mutableStateOf(false) }
    val big = p.type == MessageType.HEART || (p.type == MessageType.TEXT && p.text.orEmpty().length <= 32 && EMOJI.matches(p.text.orEmpty().trim()))
    val shape = RoundedCornerShape(
        topStart = if (!mine && !firstOfGroup) 6.dp else 20.dp, topEnd = if (mine && !firstOfGroup) 6.dp else 20.dp,
        bottomStart = if (!mine && !lastOfGroup) 6.dp else 20.dp, bottomEnd = if (mine && !lastOfGroup) 6.dp else 20.dp,
    )
    // Drag left: every message slides over to show its time at the edge. Drag this one right: reply to it.
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val timeWidth = with(density) { 64.dp.toPx() }
    val replyAt = with(density) { 64.dp.toPx() }
    var swipe by remember { mutableFloatStateOf(0f) }
    var mode by remember { mutableIntStateOf(0) }
    fun release() {
        if (mode == 2 && swipe >= replyAt) onReply()
        mode = 0
        scope.launch { animate(reveal.px, 0f, animationSpec = spring(dampingRatio = 0.8f)) { v, _ -> reveal.px = v } }
        scope.launch { animate(swipe, 0f, animationSpec = spring(dampingRatio = 0.8f)) { v, _ -> swipe = v } }
    }
    Box(
        Modifier.fillMaxWidth().pointerInput(message.id) {
            detectHorizontalDragGestures(onDragEnd = { release() }, onDragCancel = { release() }) { change, amount ->
                change.consume()
                if (mode == 0) mode = if (amount < 0) 1 else 2
                if (mode == 1) reveal.px = (reveal.px + amount).coerceIn(-timeWidth, 0f)
                else {
                    val before = swipe
                    swipe = (swipe + amount).coerceIn(0f, replyAt * 1.3f)
                    if (before < replyAt && swipe >= replyAt) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                }
            }
        },
    ) {
    Icon(
        Icons.AutoMirrored.Outlined.Reply, null, tint = Aez.colors.text,
        // The fade comes first in the chain so it covers the circle's background too, not just the arrow.
        modifier = Modifier.align(Alignment.CenterStart).padding(start = 12.dp)
            .graphicsLayer {
                val progress = (swipe / replyAt).coerceIn(0f, 1f)
                alpha = progress
                scaleX = 0.6f + 0.4f * progress
                scaleY = scaleX
            }
            .size(30.dp).clip(CircleShape).background(Aez.colors.elev2).padding(6.dp),
    )
    Text(
        clock(message.dto.receivedAt), fontSize = 11.sp, color = Aez.colors.text3, maxLines = 1,
        modifier = Modifier.align(Alignment.CenterEnd).width(56.dp).offset { IntOffset((reveal.px + timeWidth).toInt(), 0) }
            .graphicsLayer { alpha = (-reveal.px / timeWidth).coerceIn(0f, 1f) },
    )
    Column(
        Modifier.fillMaxWidth().offset { IntOffset((reveal.px + swipe).toInt(), 0) }.padding(horizontal = 10.dp, vertical = 1.dp),
        horizontalAlignment = if (mine) Alignment.End else Alignment.Start,
    ) {
        if (isGroup && !mine && firstOfGroup) {
            Text(index.nameIn(message.dto.threadId, message.dto.authorId, state.users), fontSize = 11.sp, color = Aez.colors.text3, modifier = Modifier.padding(start = 46.dp, top = 6.dp))
        }
        if (p.forwarded) {
            Row(Modifier.padding(start = if (mine) 0.dp else 38.dp, top = 6.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Outlined.Forward, null, tint = Aez.colors.text3, modifier = Modifier.size(12.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (mine) "You forwarded a message" else "Forwarded", fontSize = 11.sp, color = Aez.colors.text3)
            }
        }
        p.replyTo?.let { id ->
            val quoted = state.entities[id]?.payloadAs<MessagePayload>()
            Text(
                quoted?.text?.let(Display::preview) ?: "Original message", fontSize = 12.sp, color = Aez.colors.text2, maxLines = 2,
                modifier = Modifier.padding(start = if (mine) 0.dp else 38.dp, top = 4.dp).widthIn(max = 240.dp)
                    .clip(RoundedCornerShape(14.dp)).background(Aez.colors.elev1).padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
        Row(verticalAlignment = Alignment.Bottom) {
            if (!mine) {
                if (lastOfGroup) Avatar(message.dto.authorId, 28.dp, index, state.users[message.dto.authorId]?.username) { nav.go(Screen.Profile(message.dto.authorId)) }
                else Spacer(Modifier.width(28.dp))
                Spacer(Modifier.width(8.dp))
            }
            val clickModifier = Modifier.combinedClickable(onLongClick = onLongPress, onDoubleClick = {
                Graph.launch { Graph.client.composer.react(message, "❤️") }
            }, onClick = {})
            when {
                big -> Text(if (p.type == MessageType.HEART) Display.heart(p.text, ChatCustom.DEFAULT_REACTION) else p.text.orEmpty(), fontSize = 44.sp, modifier = clickModifier.padding(4.dp))
                p.type == MessageType.MEDIA && once && !mine && !opened -> {
                    Row(
                        Modifier.clip(shape).background(Aez.colors.bubbleOther).combinedClickable(onLongClick = onLongPress) {
                            opened = true
                            Graph.launch { Graph.client.composer.recordView(message.id) }
                        }.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.Visibility, null, tint = Aez.colors.text, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("View once · tap to open", color = Aez.colors.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                p.type == MessageType.MEDIA -> Column(clickModifier.widthIn(max = 260.dp).clip(RoundedCornerShape(18.dp)), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    for (ref in p.media.take(Display.MAX_MEDIA)) MediaBubble(ref)
                    p.text?.takeIf { it.isNotBlank() }?.let { Text(Display.text(it, 2_000), modifier = Modifier.background(Aez.colors.bubbleOther).padding(10.dp), color = Aez.colors.text) }
                }
                p.type == MessageType.VOICE && p.media.isNotEmpty() -> Box(clickModifier.clip(shape).background(if (mine) themeColor else Aez.colors.bubbleOther)) {
                    VoiceBubble(p.media.first(), if (mine) mineText else Aez.colors.text)
                }
                p.type == MessageType.SHARE -> SharedPost(p, state, clickModifier)
                p.type == MessageType.POLL && p.poll != null -> PollCard(message, p.poll!!, index, state, themeColor, clickModifier)
                p.type == MessageType.PLAN && p.plan != null -> PlanCard(message, p.plan!!, index, state, themeColor, clickModifier)
                p.type == MessageType.LOCATION && p.location != null -> LocationCard(message, p.location!!, mine, clickModifier)
                p.type == MessageType.FILE -> FileCard(p.file, clickModifier)
                p.type == MessageType.WATCH -> WatchCard(message, p.watch, index, clickModifier)
                p.type == MessageType.LIST -> ListCard(message, index, clickModifier)
                p.type == MessageType.DAILY && p.daily != null && state.threads[message.dto.threadId] != null ->
                    DailyCard(message, p.daily!!, state.threads[message.dto.threadId]!!, index, me.id, clickModifier)
                p.type == MessageType.CALL -> CallBubble(p, mine, clickModifier.clip(shape).background(Aez.colors.bubbleOther)) {
                    message.dto.threadId?.let { Graph.calls.start(it, p.call?.video ?: true) }
                }
                else -> {
                    val story = p.storyId?.let { state.entities[it] }
                    Column(horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
                        if (p.type == MessageType.NOTE_REPLY) {
                            Text(if (mine) "You replied to their note" else "Replied to your note", fontSize = 11.sp, color = Aez.colors.text3)
                            p.quote?.let { quote ->
                                Text(quote, fontSize = 12.sp, color = Aez.colors.text, maxLines = 3,
                                    modifier = Modifier.padding(vertical = 4.dp).widthIn(max = 220.dp).clip(RoundedCornerShape(16.dp)).background(Aez.colors.elev3)
                                        .padding(horizontal = 12.dp, vertical = 8.dp))
                            }
                        }
                        if (p.type == MessageType.STORY_REPLY || p.type == MessageType.STORY_REACTION) {
                            Text(if (mine) "You replied to their story" else "Replied to your story", fontSize = 11.sp, color = Aez.colors.text3)
                            story?.payloadAs<StoryPayload>()?.let { s ->
                                Box(Modifier.padding(vertical = 4.dp).width(90.dp).aspectRatio(9f / 16f).clip(RoundedCornerShape(12.dp))) {
                                    MediaImage(s.media?.poster ?: s.media, Modifier.fillMaxSize(), maxEdge = 360)
                                }
                            }
                        }
                        Box(
                            clickModifier.widthIn(max = 280.dp).clip(shape)
                                .then(if (mine) Modifier.background(themeBrush) else Modifier.background(Aez.colors.bubbleOther))
                                .then(if (flash) Modifier.border(2.dp, themeColor, shape) else Modifier)
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                        ) {
                            // A long message shows its start; "Read more" shows the rest.
                            var expanded by remember(message.id) { mutableStateOf(false) }
                            val full = Display.text(p.text)
                            val shown = if (expanded) full else Display.fold(full)
                            val tone = if (mine) mineText else Aez.colors.text
                            Column {
                                RichText(shown, style = TextStyle(color = tone, fontSize = 15.sp, lineHeight = 20.sp))
                                if (shown.length < full.length) {
                                    Text("Read more", color = tone, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(top = 6.dp).clip(RoundedCornerShape(6.dp)).clickable { expanded = true })
                                }
                            }
                        }
                    }
                }
            }
        }
        if (p.edited) Text("Edited", fontSize = 10.sp, color = Aez.colors.text3, modifier = Modifier.padding(horizontal = 40.dp))
        if (reactions.isNotEmpty()) {
            Text(
                reactions.mapNotNull { it.payloadAs<ReactionPayload>()?.emoji }.distinct().joinToString("") + if (reactions.size > 1) " ${reactions.size}" else "",
                fontSize = 13.sp,
                modifier = Modifier.padding(start = if (mine) 0.dp else 40.dp, end = 6.dp).clip(RoundedCornerShape(12.dp))
                    .background(Aez.colors.elev2).padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
    }
    }
}

@Composable
private fun MediaBubble(ref: MediaRef) {
    val ratio = if (ref.width > 0 && ref.height > 0) (ref.width.toFloat() / ref.height).coerceIn(0.56f, 1.8f) else 1f
    Box(Modifier.width(240.dp).aspectRatio(ratio)) {
        if (ref.mime.startsWith("video/")) {
            var play by remember { mutableStateOf(false) }
            if (play) VideoPlayer(ref, Modifier.fillMaxSize(), playing = true, loop = false, fill = true, controls = true)
            else {
                MediaImage(ref.poster, Modifier.fillMaxSize().clickable { play = true })
                Icon(Icons.Filled.PlayArrow, "Play", tint = Color.White, modifier = Modifier.align(Alignment.Center).size(48.dp))
            }
        } else {
            MediaImage(ref, Modifier.fillMaxSize(), maxEdge = 1080)
        }
    }
}

@Composable
private fun SharedPost(p: MessagePayload, state: AppState, modifier: Modifier) {
    val nav = LocalNav.current
    val entity = p.sharedObjectId?.let { state.entities[it] }
    val post = entity?.post()
    Column(modifier.width(230.dp).clip(RoundedCornerShape(18.dp)).background(Aez.colors.bubbleOther).clickable {
        p.sharedObjectId?.let { nav.go(Screen.Post(it)) }
    }) {
        Text("@" + (state.users[p.sharedAuthorId]?.username ?: "post"), fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Aez.colors.text,
            modifier = Modifier.padding(10.dp))
        val cover = post?.media?.firstOrNull()?.let { if (it.mime.startsWith("video/")) it.poster else it }
        if (cover != null) MediaImage(cover, Modifier.fillMaxWidth().aspectRatio(1f), maxEdge = 720)
        else Text("Post unavailable", color = Aez.colors.text3, modifier = Modifier.padding(10.dp))
        post?.caption?.takeIf { it.isNotBlank() }?.let { Text(it, maxLines = 2, fontSize = 13.sp, color = Aez.colors.text2, modifier = Modifier.padding(10.dp)) }
    }
}

@Composable
private fun CallBubble(p: MessagePayload, mine: Boolean, modifier: Modifier, onCallBack: () -> Unit) {
    val call = p.call ?: return
    Row(modifier.clickable(onClick = onCallBack).padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(if (call.missed) Icons.Outlined.PhoneMissed else if (call.video) Icons.Outlined.Videocam else Icons.Outlined.Call, null,
            tint = if (call.missed) Aez.colors.danger else Aez.colors.text, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Column {
            Text(if (call.missed) "Missed call" else if (call.video) "Video call" else "Audio call", fontWeight = FontWeight.SemiBold, color = Aez.colors.text)
            val s = Display.duration(call.durationMs) / 1000
            Text(if (call.missed) "Tap to call back" else "%d:%02d".format(s / 60, s % 60), fontSize = 12.sp, color = Aez.colors.text3)
        }
    }
}

/** A voice note, streamed and decrypted through the same data source as video. */
@OptIn(UnstableApi::class)
@Composable
private fun VoiceBubble(ref: MediaRef, tint: Color) {
    val context = LocalContext.current
    var playing by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    val player = remember(ref.blobId) {
        ExoPlayer.Builder(context).setMediaSourceFactory(DefaultMediaSourceFactory(EncryptedDataSource.Factory())).build().apply {
            setMediaItem(MediaItem.fromUri(EncryptedDataSource.uriOf(ref)))
            prepare()
        }
    }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playing = isPlaying
            }

            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_ENDED) {
                    player.seekTo(0)
                    player.pause()
                    progress = 0f
                }
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }
    LaunchedEffect(playing) {
        while (playing) {
            val d = player.duration
            if (d > 0) progress = player.currentPosition.toFloat() / d
            delay(100)
        }
    }
    Row(Modifier.width(220.dp).padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (playing) "Pause" else "Play", tint = tint,
            modifier = Modifier.size(30.dp).clip(CircleShape).clickable { if (playing) player.pause() else player.play() })
        Spacer(Modifier.width(8.dp))
        Box(Modifier.weight(1f).height(26.dp), contentAlignment = Alignment.CenterStart) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                val bars = 28
                for (i in 0 until bars) {
                    val h = 6 + ((i * 7919 + ref.blobId.hashCode()) and 15)
                    Box(Modifier.weight(1f).height(h.dp).clip(RoundedCornerShape(2.dp))
                        .background(tint.copy(alpha = if (i.toFloat() / bars <= progress) 1f else 0.4f)))
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        val s = Display.duration(ref.durationMs) / 1000
        Text("%d:%02d".format(s / 60, s % 60), color = tint, fontSize = 12.sp)
    }
}

@Composable
private fun Composer(
    threadId: String,
    replyTo: Entity?,
    editing: Entity?,
    vanish: Boolean,
    once: Boolean,
    onCancel: () -> Unit,
    onToggleOnce: () -> Unit,
    onPick: () -> Unit,
    onSend: (String) -> Unit,
    quickReaction: String,
    accent: Color,
    /** In a chat with a theme the buttons take its accent, as on Instagram. */
    themed: Boolean,
    onHeart: () -> Unit,
    onVoice: (xyz.aezdek.hush.client.PreparedMedia) -> Unit,
    /** The "+": a plan, live location, or (in groups) a poll. */
    onPoll: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    var text by remember(editing?.id) { mutableStateOf(editing?.payloadAs<MessagePayload>()?.text.orEmpty()) }
    var lastTyping by remember { mutableLongStateOf(0L) }
    val recorder = remember { VoiceRecorder(context) }
    var recording by remember { mutableStateOf(false) }
    var elapsed by remember { mutableLongStateOf(0L) }
    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            runCatching { recorder.start() }.onSuccess { recording = true }
        }
    }
    LaunchedEffect(recording) {
        while (recording) {
            elapsed = recorder.elapsedMs
            delay(200)
        }
    }
    DisposableEffect(Unit) { onDispose { recorder.cancel() } }

    Column(Modifier.fillMaxWidth().imePadding().navigationBarsPadding()) {
        val banner = when {
            editing != null -> "Editing message"
            replyTo != null -> "Replying to " + (replyTo.payloadAs<MessagePayload>()?.text?.take(60) ?: "a message")
            else -> null
        }
        if (banner != null) {
            Row(Modifier.fillMaxWidth().background(Aez.colors.elev1).padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text(banner, color = Aez.colors.text2, fontSize = 13.sp, modifier = Modifier.weight(1f), maxLines = 1)
                Text("✕", color = Aez.colors.text2, modifier = Modifier.clickable(onClick = onCancel))
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(10.dp).clip(RoundedCornerShape(26.dp))
                .background(if (vanish) Brand.violet.copy(alpha = 0.18f) else Aez.colors.elev1).padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (recording) {
                Box(Modifier.size(10.dp).background(Color(0xFFFF3040), CircleShape))
                Spacer(Modifier.width(10.dp))
                val s = elapsed / 1000
                Text("Recording  %d:%02d".format(s / 60, s % 60), color = Aez.colors.text, modifier = Modifier.weight(1f))
                Text("Cancel", color = Aez.colors.text2, modifier = Modifier.clickable { recorder.cancel(); recording = false }.padding(10.dp))
                Box(Modifier.size(38.dp).clip(CircleShape).background(Brand.pink).clickable {
                    recording = false
                    recorder.stop()?.let(onVoice)
                }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Stop, "Send voice message", tint = Color.White, modifier = Modifier.size(20.dp))
                }
                return@Row
            }
            Box(Modifier.size(38.dp).clip(CircleShape).then(if (themed) Modifier.background(accent) else Modifier.background(Brand.gradient)).clickable(onClick = onPick), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Image, "Photos", tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(10.dp))
            Box(Modifier.weight(1f).padding(vertical = 10.dp)) {
                if (text.isEmpty()) Text(if (vanish) "Vanish message…" else "Message…", color = Aez.colors.text3, fontSize = 15.sp)
                BasicTextField(
                    text,
                    {
                        text = it
                        val now = System.currentTimeMillis()
                        if (now - lastTyping > 3000) {
                            lastTyping = now
                            Graph.client.sendTyping(threadId)
                        }
                    },
                    textStyle = TextStyle(color = Aez.colors.text, fontSize = 15.sp),
                    cursorBrush = SolidColor(Aez.colors.text),
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 6,
                )
            }
            if (text.isNotBlank()) {
                Text(if (editing != null) "Save" else "Send", color = accent, fontWeight = FontWeight.Bold, modifier = Modifier.clickable {
                    onSend(text.trim())
                    text = ""
                }.padding(horizontal = 12.dp, vertical = 10.dp))
            } else {
                IconAction(Icons.Outlined.Visibility, if (once) "View once on" else "View once off", onToggleOnce,
                    tint = if (once) Brand.pink else Aez.colors.text2, size = 22.dp)
                IconAction(Icons.Filled.Mic, "Voice message", { micPermission.launch(Manifest.permission.RECORD_AUDIO) }, size = 24.dp)
                onPoll?.let { IconAction(Icons.Outlined.Add, "Add to chat", it, size = 24.dp) }
                if (quickReaction == ChatCustom.DEFAULT_REACTION) IconAction(Icons.Filled.Favorite, "Send a heart", onHeart, tint = if (themed) accent else Brand.pink, size = 24.dp)
                else Text(quickReaction, fontSize = 22.sp, modifier = Modifier.clip(CircleShape).clickable(onClick = onHeart).padding(8.dp))
            }
        }
    }
}

/** The activity this context belongs to (Compose hands out wrappers). */
internal fun android.content.Context.findActivity(): android.app.Activity? {
    var current: android.content.Context? = this
    while (current is android.content.ContextWrapper) {
        if (current is android.app.Activity) return current
        current = current.baseContext
    }
    return null
}
