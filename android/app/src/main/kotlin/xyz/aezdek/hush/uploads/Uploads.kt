package xyz.aezdek.hush.uploads

import android.annotation.SuppressLint
import android.app.Notification
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import xyz.aezdek.hush.Graph
import xyz.aezdek.hush.R
import xyz.aezdek.hush.service.Notifier

/**
 * Photos, videos, voice notes, files, posts, reels and stories on their way to the server. They belong to the app,
 * not to the screen they were started on: leave the chat, go back to the feed or switch apps and they carry on, as on
 * Instagram. While any is running a foreground service keeps Hush alive (and the CPU awake) and shows the progress
 * in a notification.
 */
object Uploads {
    enum class Kind { MESSAGE, POST, REEL, STORY }

    @Stable
    class Upload internal constructor(
        val id: String,
        val kind: Kind,
        /** The chat it goes to, for messages. */
        val threadId: String?,
        /** What it is, in a few words ("Photo", "3 photos", "Reel", "notes.pdf"). */
        val title: String,
        /** The picked photo or video, for a thumbnail; null for voice notes and files. */
        val preview: Uri?,
        internal val work: suspend Upload.() -> Unit,
    ) {
        /** What it's doing now ("Optimising video", "Sending"…). */
        var status by mutableStateOf("Getting ready")
            private set
        /** 0..1 over the whole job. */
        var progress by mutableFloatStateOf(0f)
            private set
        /** Why it stopped, if it did; it can be retried. */
        var failed by mutableStateOf<String?>(null)
            internal set
        /** Done: shown for a moment ("Posted"), then gone. */
        var done by mutableStateOf(false)
            internal set
        internal var job: Job? = null

        fun step(status: String, progress: Float) {
            this.status = status
            this.progress = progress.coerceIn(0f, 1f)
        }
    }

    /** Everything on its way, oldest first. Read from the UI; changed on the main thread. */
    val active = mutableStateListOf<Upload>()

    private val main = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** Starts [work] for something going to the server. It runs until it's done, whatever screen you're on. */
    fun start(context: Context, kind: Kind, title: String, preview: Uri? = null, threadId: String? = null, work: suspend Upload.() -> Unit): Upload {
        val upload = Upload(java.util.UUID.randomUUID().toString(), kind, threadId, title, preview, work)
        main.launch {
            active.add(upload)
            run(context.applicationContext, upload)
        }
        return upload
    }

    fun retry(context: Context, upload: Upload) {
        if (upload.job?.isActive == true) return
        main.launch { run(context.applicationContext, upload) }
    }

    /** Stops it (if it's still going) and takes it off the screen. */
    fun dismiss(upload: Upload) {
        upload.job?.cancel()
        active.remove(upload)
    }

    private suspend fun run(context: Context, upload: Upload) {
        upload.failed = null
        upload.done = false
        upload.step("Getting ready", 0f)
        UploadService.start(context)
        val job = Graph.scope.launch(Dispatchers.Default) {
            try {
                upload.work(upload)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                // Kept on screen with the reason and a retry, rather than vanishing.
                val message = Graph.messageOf(e)
                withContext(Dispatchers.Main) { upload.failed = message }
            }
        }
        upload.job = job
        try {
            job.join()
            if (job.isCancelled || upload.failed != null) return
            upload.step(if (upload.kind == Kind.MESSAGE) "Sent" else "Shared", 1f)
            upload.done = true
            // A moment to see it land ("Posted ✓"), then it makes way for the real thing.
            delay(if (upload.kind == Kind.MESSAGE) 250 else 1600)
            active.remove(upload)
        } finally {
            upload.job = null
        }
    }

    internal fun running(): List<Upload> = active.filter { it.failed == null && !it.done }
}

/** Keeps Hush running while something is uploading, with its progress in a notification. */
class UploadService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var wake: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    @SuppressLint("WakelockTimeout")
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            ServiceCompat.startForeground(
                this, Notifier.ID_UPLOAD, notification(),
                if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0,
            )
        } catch (_: Exception) {
            // Not allowed right now (started from the background): the upload still runs while Hush is alive.
            stopSelf()
            return START_NOT_STICKY
        }
        if (wake == null) {
            // The screen going off mustn't pause an upload halfway; released as soon as nothing is left.
            wake = (getSystemService(POWER_SERVICE) as PowerManager).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "hush:upload").apply {
                setReferenceCounted(false)
                acquire(60 * 60 * 1000L)
            }
            scope.launch {
                snapshotFlow { Uploads.running().map { it.status to (it.progress * 100).toInt() } }.collectLatest { running ->
                    if (running.isEmpty()) {
                        stop()
                    } else {
                        Graph.notifier.post(Notifier.ID_UPLOAD, notification())
                        delay(500) // at most two updates a second
                    }
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun stop() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun notification(): Notification {
        val running = Uploads.running()
        val title = when {
            running.isEmpty() -> "Sending"
            running.size == 1 -> "${running[0].status}: ${running[0].title}"
            else -> "Sending ${running.size} things"
        }
        val progress = if (running.isEmpty()) 0 else (running.sumOf { it.progress.toDouble() } / running.size * 100).toInt()
        // While disguised, nothing here may say what the app really is.
        val disguised = xyz.aezdek.hush.disguise.Disguise.isOn
        return NotificationCompat.Builder(this, Notifier.UPLOADS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(if (disguised) "Syncing" else title)
            .setContentText(if (disguised) null else "Encrypted on this phone before it leaves")
            .setProgress(100, progress, running.isEmpty())
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setContentIntent(Graph.notifier.openIntent("home", Notifier.ID_UPLOAD))
            .build()
    }

    override fun onDestroy() {
        scope.cancel()
        wake?.let { if (it.isHeld) it.release() }
        wake = null
        super.onDestroy()
    }

    companion object {
        fun start(context: Context) {
            try {
                ContextCompat.startForegroundService(context, Intent(context, UploadService::class.java))
            } catch (_: Exception) {
                // From the background Android may refuse; the upload goes on regardless while Hush is alive.
            }
        }
    }
}
