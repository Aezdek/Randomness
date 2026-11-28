package xyz.aezdek.hush.ui.messages

import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import xyz.aezdek.hush.Graph
import xyz.aezdek.hush.client.AppState
import xyz.aezdek.hush.client.Entity
import xyz.aezdek.hush.client.Index
import xyz.aezdek.hush.protocol.MessagePayload
import xyz.aezdek.hush.protocol.MessageType
import xyz.aezdek.hush.protocol.NotePayload
import xyz.aezdek.hush.protocol.ThreadDto
import xyz.aezdek.hush.protocol.UserDto
import xyz.aezdek.hush.ui.CreateKind
import xyz.aezdek.hush.ui.LocalNav
import xyz.aezdek.hush.ui.Screen
import xyz.aezdek.hush.ui.components.ActionSheet
import xyz.aezdek.hush.ui.components.Avatar
import xyz.aezdek.hush.ui.components.IconAction
import xyz.aezdek.hush.ui.components.SheetItem
import xyz.aezdek.hush.ui.components.TopBar
import xyz.aezdek.hush.ui.components.ago
import xyz.aezdek.hush.ui.feed.ringOf
import xyz.aezdek.hush.ui.theme.Aez
import xyz.aezdek.hush.client.notesToSelf
import xyz.aezdek.hush.client.searchMessages
import androidx.compose.material.icons.outlined.BookmarkBorder

fun sortedThreads(state: AppState, index: Index): List<ThreadDto> {
    val pinned = index.settings.pinnedThreads.toSet()
    return state.threads.values.sortedWith(
        compareByDescending<ThreadDto> { it.id in pinned }
            .thenByDescending { index.lastMessage(it.id)?.dto?.receivedAt ?: it.createdAt },
    )
}

/** What a chat row shows under the name. */
fun lastLine(entity: Entity?, me: String, index: Index, users: Map<String, UserDto>): String {
    entity ?: return "Say hi 👋"
    // Short and on one line, whatever someone else's app put in the message.
    val p = entity.payloadAs<MessagePayload>()?.let { it.copy(text = it.text?.let(xyz.aezdek.hush.client.Display::preview)) } ?: return ""
    val mine = entity.dto.authorId == me
    val prefix = if (mine) "You: " else ""
    return when (p.type) {
        MessageType.SYSTEM -> p.event?.let { index.eventText(entity.dto.threadId, entity.dto.authorId, it, users, me) } ?: "" 
        MessageType.TEXT -> prefix + p.text.orEmpty()
        MessageType.MEDIA -> prefix + if (p.media.any { it.mime.startsWith("video/") }) "Sent a video" else "Sent a photo"
        MessageType.VOICE -> prefix + "Voice message"
        MessageType.SHARE -> prefix + "Shared a post"
        MessageType.STORY_REPLY -> if (mine) "You replied to their story" else "Replied to your story"
        MessageType.STORY_REACTION -> if (mine) "You reacted to their story" else "Reacted to your story ${p.text.orEmpty()}"
        MessageType.CALL -> if (p.call?.missed == true) "Missed ${if (p.call?.video == true) "video " else ""}call" else "${if (p.call?.video == true) "Video" else "Audio"} call"
        MessageType.NOTE_REPLY -> if (mine) "You replied to their note: ${p.text.orEmpty()}" else "Replied to your note: ${p.text.orEmpty()}"
        MessageType.HEART -> prefix + (p.text ?: "❤️")
        MessageType.POLL -> (if (mine) "You created a poll: " else "Poll: ") + (p.poll?.question ?: p.text.orEmpty())
        MessageType.PLAN -> (if (mine) "You made a plan: " else "Plan: ") + (p.plan?.title ?: p.text.orEmpty())
        MessageType.WATCH, MessageType.WATCH_STATE -> "Movie night" + (p.text?.let { ": $it" } ?: "")
        MessageType.FILE -> if (mine) "You sent a file" else "Sent a file"
        MessageType.NUDGE -> if (mine) "You sent a nudge" else "Nudged you 👋"
        MessageType.LIST -> (if (mine) "You made a list: " else "List: ") + p.text.orEmpty()
        MessageType.LIST_CHANGE -> if (mine) "You changed a list" else "Changed a list"
        MessageType.DAILY -> if (mine) "You answered the question of the day" else "Answered the question of the day"
        MessageType.ARRIVED -> (if (mine) "You arrived at " else "Arrived at ") + xyz.aezdek.hush.client.Places.name(p.text)
        MessageType.LOCATION -> if (mine) "You're sharing your live location" else "Shared their live location"
        else -> prefix + (p.text ?: "")
    }
}

@Composable
fun Inbox() {
    val nav = LocalNav.current
    val state by Graph.client.state.collectAsState()
    val index by Graph.client.index.collectAsState()
    val me = state.me ?: return
    var filter by remember { mutableStateOf("all") }
    val threads = sortedThreads(state, index).filter {
        when (filter) {
            "unread" -> index.unreadCount(it, me.id) > 0
            "groups" -> it.isGroup
            else -> true
        }
    }
    var menuFor by remember { mutableStateOf<ThreadDto?>(null) }
    var query by remember { mutableStateOf("") }
    // Searching looks inside every chat too, here on the phone (the server only holds ciphertext).
    val foundAll = remember(index, query) { if (query.trim().length >= 2) index.searchMessages(query, 30) else emptyList() }
    // Hidden chats stay out of the list and out of search, until their code is typed here; then only they show.
    val hidden by Graph.prefs.hiddenThreads.collectAsState()
    val showHidden = remember(query) { Graph.prefs.isHiddenCode(query.trim()) }
    val found = if (showHidden) emptyList() else foundAll.filter { it.dto.threadId !in hidden }
    val shownThreads = when {
        showHidden -> threads.filter { it.id in hidden }
        query.isBlank() -> threads.filter { it.id !in hidden }
        else -> threads.filter { it.id !in hidden && index.threadTitle(it, state.users, me.id).contains(query.trim(), ignoreCase = true) }
    }
    val hasNotes = index.notesToSelf(state) != null
    Column(Modifier.fillMaxSize()) {
        // Beside the feed (swiped to), the back arrow slides back to it; opened on its own, it goes back a screen.
        val pager = xyz.aezdek.hush.ui.shell.LocalHomePager.current?.takeIf { nav.current == Screen.Home }
        val slideBack = rememberCoroutineScope()
        TopBar(
            me.username,
            onBack = pager?.let { p -> { slideBack.launch { p.animateScrollToPage(0) }; Unit } },
            actions = { IconAction(Icons.Outlined.Edit, "New message", { nav.go(Screen.NewChat) }) },
        )
        LazyColumn(Modifier.weight(1f)) {
            item {
                xyz.aezdek.hush.ui.components.AezField(query, { query = it.take(80) }, "Search chats and messages",
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp))
            }
            if (query.isBlank()) item { NotesRow(index, state) }
            item {
                Text("Messages", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 6.dp))
            }
            item {
                // Instagram's inbox filters; the chosen one is solid.
                Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for ((key, label) in listOf("all" to "All", "unread" to "Unread", "groups" to "Groups")) {
                        val on = filter == key
                        Text(
                            label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (on) Aez.colors.bg else Aez.colors.text,
                            modifier = Modifier.clip(CircleShape).background(if (on) Aez.colors.text else Aez.colors.elev2).clickable { filter = key }
                                .padding(horizontal = 14.dp, vertical = 7.dp),
                        )
                    }
                }
            }
            if (query.isBlank() && filter == "all" && !hasNotes) {
                item {
                    Row(
                        Modifier.fillMaxWidth().clickable {
                            Graph.launch { nav.go(Screen.Chat(Graph.client.composer.openNotesToSelf())) }
                        }.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(56.dp).clip(CircleShape).background(xyz.aezdek.hush.ui.theme.Brand.gradient), contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.BookmarkBorder, null, tint = Color.White, modifier = Modifier.size(26.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Notes to self", fontWeight = FontWeight.Medium, fontSize = 15.sp, color = Aez.colors.text)
                            Text("Save links, lists and photos for later", fontSize = 13.sp, color = Aez.colors.text3)
                        }
                    }
                }
            }
            items(shownThreads, key = { it.id }) { thread ->
                // Chats reorder smoothly when a new message moves one to the top.
                Box(Modifier.animateItem()) { ThreadRow(thread, index, state, onLongPress = { menuFor = thread }) { nav.go(Screen.Chat(thread.id)) } }
            }
            if (found.isNotEmpty()) {
                item { Text("In messages", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 6.dp)) }
                items(found, key = { "hit:" + it.id }) { hit ->
                    val thread = state.threads[hit.dto.threadId] ?: return@items
                    val p = hit.payloadAs<MessagePayload>()
                    val who = if (hit.dto.authorId == me.id) "You" else index.nameIn(thread.id, hit.dto.authorId, state.users)
                    Row(
                        Modifier.fillMaxWidth().clickable { nav.go(Screen.Chat(thread.id, focus = hit.id)) }.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Avatar(hit.dto.authorId, 44.dp, index, state.users[hit.dto.authorId]?.username)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(index.threadTitle(thread, state.users, me.id), fontWeight = FontWeight.Medium, fontSize = 15.sp, color = Aez.colors.text, maxLines = 1)
                            Text("$who: " + xyz.aezdek.hush.client.Display.preview(p?.plan?.title ?: p?.poll?.question ?: p?.text ?: p?.quote), fontSize = 13.sp, color = Aez.colors.text2,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text(ago(hit.dto.receivedAt), fontSize = 12.sp, color = Aez.colors.text3)
                    }
                }
            }
            if (shownThreads.isEmpty() && found.isEmpty()) {
                item {
                    Text(
                        when (filter) {
                            "unread" -> "You're all caught up."
                            "groups" -> "No group chats yet."
                            else -> "No chats yet. Tap ✎ to message someone."
                        },
                        color = Aez.colors.text3, modifier = Modifier.padding(20.dp),
                    )
                }
            }
        }
    }
    menuFor?.let { thread ->
        val pinned = thread.id in index.settings.pinnedThreads
        val muted = thread.id in index.settings.mutedThreads
        ActionSheet({ menuFor = null }) {
            SheetItem(if (pinned) "Unpin" else "Pin", Icons.Outlined.PushPin) {
                menuFor = null
                Graph.launch {
                    Graph.client.composer.saveSettings { s ->
                        s.copy(pinnedThreads = if (pinned) s.pinnedThreads - thread.id else (s.pinnedThreads + thread.id).distinct())
                    }
                }
            }
            val isHidden = thread.id in hidden
            SheetItem(if (isHidden) "Unhide chat" else "Hide chat", Icons.Outlined.VisibilityOff) {
                menuFor = null
                if (!isHidden && !Graph.prefs.hasHiddenCode) Graph.toast("Set a code first: Settings → Disguise → Hidden chats", error = true)
                else {
                    Graph.prefs.setHidden(thread.id, !isHidden)
                    Graph.toast(if (isHidden) "Back in your inbox" else "Hidden. Type your code into search to see it.")
                }
            }
            SheetItem(if (muted) "Unmute" else "Mute messages", Icons.Outlined.NotificationsOff) {
                menuFor = null
                Graph.launch {
                    Graph.client.composer.saveSettings { s ->
                        s.copy(mutedThreads = if (muted) s.mutedThreads - thread.id else (s.mutedThreads + thread.id).distinct())
                    }
                }
            }
        }
    }
}

@Composable
private fun NotesRow(index: Index, state: AppState) {
    val nav = LocalNav.current
    val me = state.me ?: return
    val people = listOf(me.id) + index.notes.keys.filter { it != me.id && state.users[it]?.blockedByMe != true }
    var open by remember { mutableStateOf<String?>(null) }
    open?.let { NoteSheet(it) { open = null } }
    LazyRow(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        items(people, key = { it }) { userId ->
            val note = index.notes[userId]?.payloadAs<NotePayload>()
            Column(Modifier.width(92.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().height(118.dp), contentAlignment = Alignment.BottomCenter) {
                    Avatar(userId, 68.dp, index, state.users[userId]?.username ?: me.username, ring = ringOf(userId, index, state)) {
                        if (note != null) open = userId else if (userId == me.id) nav.go(Screen.Create(CreateKind.NOTE)) else nav.go(Screen.Profile(userId))
                    }
                    // A thought bubble above the avatar: two lines at most, with the little tail Instagram's notes have.
                    Column(Modifier.align(Alignment.TopCenter)) {
                        Box(
                            Modifier.widthIn(min = 56.dp, max = 92.dp).clip(RoundedCornerShape(16.dp)).background(Aez.colors.elev2)
                                .clickable { if (note != null) open = userId else if (userId == me.id) nav.go(Screen.Create(CreateKind.NOTE)) }
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                note?.let { (it.emoji?.plus(" ") ?: "") + it.text } ?: if (userId == me.id) "Share a note" else "",
                                fontSize = 11.sp, lineHeight = 14.sp, color = if (note == null) Aez.colors.text3 else Aez.colors.text, maxLines = 2,
                                overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                            )
                        }
                        Box(Modifier.padding(start = 16.dp, top = 2.dp).size(7.dp).clip(CircleShape).background(Aez.colors.elev2))
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(if (userId == me.id) "Your note" else state.users[userId]?.username ?: "", fontSize = 11.sp, color = Aez.colors.text2, maxLines = 1)
            }
        }
    }
}

@Composable
private fun ThreadRow(thread: ThreadDto, index: Index, state: AppState, onLongPress: () -> Unit, onClick: () -> Unit) {
    val me = state.me ?: return
    val unread = index.unreadCount(thread, me.id)
    val others = thread.members.map { it.userId }.filter { it != me.id }
    val first = others.firstOrNull()
    val online = others.any { state.presence[it] == true }
    val muted = thread.id in index.settings.mutedThreads
    val typing = state.typing[thread.id].orEmpty().any { (u, until) -> u != me.id && until > System.currentTimeMillis() }
    Row(
        Modifier.fillMaxWidth().combinedClickable(onLongClick = onLongPress, onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (thread.isGroup && others.size > 1) {
            Box(Modifier.size(56.dp)) {
                Box(Modifier.align(Alignment.TopEnd)) { Avatar(others[0], 38.dp, index, state.users[others[0]]?.username) }
                Box(Modifier.align(Alignment.BottomStart).background(Aez.colors.bg, CircleShape).padding(2.dp)) {
                    Avatar(others[1], 38.dp, index, state.users[others[1]]?.username)
                }
            }
        } else {
            Avatar(first ?: me.id, 56.dp, index, state.users[first ?: me.id]?.username, online = online)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(index.threadTitle(thread, state.users, me.id), fontWeight = if (unread > 0) FontWeight.Bold else FontWeight.Medium, fontSize = 15.sp,
                color = Aez.colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            // The text shortens; the time after it always shows, as on Instagram.
            val last = index.lastMessage(thread.id)
            val tone = if (unread > 0) Aez.colors.text else Aez.colors.text3
            val heft = if (unread > 0) FontWeight.SemiBold else FontWeight.Normal
            Row {
                Text(
                    if (typing) "typing…" else lastLine(last, me.id, index, state.users),
                    fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = tone, fontWeight = heft,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (!typing && last != null) Text("  ·  " + ago(last.dto.receivedAt), fontSize = 13.sp, maxLines = 1, color = tone, fontWeight = heft)
            }
        }
        if (muted) Icon(Icons.Outlined.NotificationsOff, "Muted", tint = Aez.colors.text3, modifier = Modifier.size(16.dp))
        if (thread.id in index.settings.pinnedThreads) Icon(Icons.Outlined.PushPin, "Pinned", tint = Aez.colors.text3, modifier = Modifier.size(16.dp))
        if (unread > 0) {
            Spacer(Modifier.width(8.dp))
            Box(Modifier.size(9.dp).background(Color(0xFF3B82F6), CircleShape))
        }
    }
}
