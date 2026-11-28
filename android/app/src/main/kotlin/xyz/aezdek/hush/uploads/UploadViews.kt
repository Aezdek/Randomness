package xyz.aezdek.hush.uploads

import android.graphics.Bitmap
import android.net.Uri
import android.util.Size
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size as GeoSize
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import xyz.aezdek.hush.ui.theme.Aez
import xyz.aezdek.hush.ui.theme.Brand

/** A small picture of the photo or video being sent, read from the phone (it never leaves unencrypted). */
@Composable
private fun rememberThumbnail(uri: Uri?, edge: Int): Bitmap? {
    val context = LocalContext.current
    var bitmap by remember(uri) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(uri) {
        if (uri == null) return@LaunchedEffect
        bitmap = withContext(Dispatchers.IO) { runCatching { context.contentResolver.loadThumbnail(uri, Size(edge, edge), null) }.getOrNull() }
    }
    return bitmap
}

/**
 * The thumbnail with a ring that fills as it goes: a soft pulse and a turning highlight while it works, a tick when
 * it lands, a retry arrow if it didn't.
 */
@Composable
fun UploadThumb(upload: Uploads.Upload, size: Dp, corner: Dp = 14.dp, onRetry: () -> Unit = {}) {
    val thumb = rememberThumbnail(upload.preview, 256)
    val progress by animateFloatAsState(upload.progress, spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow), label = "progress")
    val motion = rememberInfiniteTransition(label = "upload")
    val spin by motion.animateFloat(0f, 360f, infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "spin")
    val breathe by motion.animateFloat(0.92f, 1f, infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "breathe")
    val working = upload.failed == null && !upload.done
    Box(
        Modifier.size(size).graphicsLayer { if (working) { scaleX = breathe; scaleY = breathe } }.clip(RoundedCornerShape(corner)).background(Aez.colors.elev2),
        contentAlignment = Alignment.Center,
    ) {
        if (thumb != null) {
            Image(thumb.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Box(Modifier.fillMaxSize().background(Brand.gradient), contentAlignment = Alignment.Center) {
                Icon(if (upload.title.contains("voice", ignoreCase = true)) Icons.Outlined.Mic else Icons.AutoMirrored.Outlined.InsertDriveFile, null,
                    tint = Color.White, modifier = Modifier.size(size * 0.36f))
            }
        }
        // Darker while it works, clearing as it fills, so the picture "develops" as it uploads.
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = if (upload.done) 0f else 0.45f * (1f - progress) + 0.15f)))
        val ring = size * 0.5f
        when {
            upload.failed != null -> Box(
                Modifier.size(ring).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f)).clickable(onClick = onRetry),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Outlined.Refresh, "Retry", tint = Color.White, modifier = Modifier.size(ring * 0.55f)) }
            upload.done -> androidx.compose.animation.AnimatedVisibility(
                remember { MutableTransitionState(false).apply { targetState = true } },
                enter = scaleIn(spring(dampingRatio = 0.45f)) + fadeIn(),
            ) {
                Box(Modifier.size(ring).clip(CircleShape).background(Brand.gradient), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Check, "Sent", tint = Color.White, modifier = Modifier.size(ring * 0.6f))
                }
            }
            else -> Canvas(Modifier.size(ring)) {
                val stroke = (this.size.minDimension * 0.11f)
                val inset = stroke / 2
                val arcSize = GeoSize(this.size.width - stroke, this.size.height - stroke)
                drawArc(Color.White.copy(alpha = 0.28f), 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
                rotate(spin) {
                    drawArc(Brand.sweep, -90f, 360f * progress.coerceAtLeast(0.04f), false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
                }
            }
        }
    }
}

/** A gradient bar that fills smoothly, with a light sweeping along it while it works. */
@Composable
fun UploadBar(upload: Uploads.Upload, modifier: Modifier = Modifier) {
    val progress by animateFloatAsState(if (upload.done) 1f else upload.progress, spring(stiffness = Spring.StiffnessLow), label = "bar")
    val shine by rememberInfiniteTransition(label = "shine").animateFloat(-0.3f, 1.3f, infiniteRepeatable(tween(1300, easing = LinearEasing)), label = "x")
    Box(modifier.height(3.dp).clip(RoundedCornerShape(2.dp)).background(Aez.colors.elev2)) {
        Box(
            Modifier.fillMaxWidth(progress.coerceIn(0.02f, 1f)).fillMaxSize()
                .background(if (upload.failed != null) Brush.linearGradient(listOf(Aez.colors.danger, Aez.colors.danger)) else Brand.gradient)
                .drawWithContent {
                    drawContent()
                    if (upload.failed == null && !upload.done) {
                        val x = size.width * shine
                        drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.55f), Color.Transparent), x - 60f, x + 60f))
                    }
                },
        )
    }
}

/** In a chat: what you're sending, on your side, with how far along it is. Leaving the chat doesn't stop it. */
@Composable
fun ChatUploadRow(upload: Uploads.Upload, onRetry: () -> Unit, onDismiss: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(end = 10.dp)) {
            val percent = (upload.progress * 100).toInt()
            Text(
                when {
                    upload.failed != null -> "Not sent"
                    upload.done -> "Sent"
                    else -> "${upload.status} · $percent%"
                },
                fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                color = if (upload.failed != null) Aez.colors.danger else Aez.colors.text2,
            )
            if (upload.failed != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Retry", fontSize = 12.sp, color = Aez.colors.link, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = onRetry).padding(4.dp))
                    Icon(Icons.Outlined.Close, "Cancel", tint = Aez.colors.text3, modifier = Modifier.size(28.dp).clip(CircleShape).clickable(onClick = onDismiss).padding(6.dp))
                }
            } else {
                Text(upload.title, fontSize = 12.sp, color = Aez.colors.text3, maxLines = 1)
            }
        }
        UploadThumb(upload, if (upload.preview != null) 132.dp else 64.dp, 18.dp, onRetry)
    }
}

/** At the top of the feed while a post, reel or story goes up, as on Instagram: "Posting…", then "Posted". */
@Composable
fun PostingBars() {
    val context = LocalContext.current
    val shared = Uploads.active.filter { it.kind != Uploads.Kind.MESSAGE }
    for (upload in shared) {
        key(upload.id) {
            var shown by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { shown = true }
            AnimatedVisibility(shown, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        UploadThumb(upload, 44.dp, 10.dp) { Uploads.retry(context, upload) }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            val what = when (upload.kind) { Uploads.Kind.REEL -> "reel"; Uploads.Kind.STORY -> "story"; else -> "post" }
                            Text(
                                when {
                                    upload.failed != null -> "Your $what wasn't shared"
                                    upload.done -> "Shared"
                                    else -> "Sharing your $what…"
                                },
                                fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Aez.colors.text,
                            )
                            Text(
                                upload.failed ?: if (upload.done) "Everyone it's for can see it now" else upload.status,
                                fontSize = 12.sp, color = if (upload.failed != null) Aez.colors.danger else Aez.colors.text2, maxLines = 2,
                            )
                        }
                        if (upload.failed != null) {
                            Icon(Icons.Outlined.Refresh, "Retry", tint = Aez.colors.text, modifier = Modifier.size(36.dp).clip(CircleShape).clickable { Uploads.retry(context, upload) }.padding(7.dp))
                            Icon(Icons.Outlined.Close, "Cancel", tint = Aez.colors.text2, modifier = Modifier.size(36.dp).clip(CircleShape).clickable { Uploads.dismiss(upload) }.padding(7.dp))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    UploadBar(upload, Modifier.fillMaxWidth())
                }
            }
        }
    }
}
