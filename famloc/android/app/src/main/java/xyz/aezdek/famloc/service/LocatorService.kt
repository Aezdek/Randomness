package xyz.aezdek.famloc.service

import android.app.Notification
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import xyz.aezdek.famloc.FamLocApp
import xyz.aezdek.famloc.MainActivity
import xyz.aezdek.famloc.R
import xyz.aezdek.famloc.data.CredentialStore
import xyz.aezdek.famloc.locate.LocationCodec
import xyz.aezdek.famloc.locate.LocationReader
import javax.inject.Inject

/**
 * The only always-on part of the app: a foreground service holding an idle socket.
 * Location is read only when an admin asks, then encrypted before it leaves the phone.
 */
@AndroidEntryPoint
class LocatorService : LifecycleService() {
    @Inject lateinit var credentials: CredentialStore
    @Inject lateinit var http: OkHttpClient
    @Inject lateinit var json: Json
    @Inject lateinit var reader: LocationReader
    @Inject lateinit var codec: LocationCodec
    @Inject lateinit var status: ServiceStatus

    private lateinit var socket: SocketClient
    private var inForeground = false

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            lifecycleScope.launch { socket.nudge() }
        }
    }

    override fun onCreate() {
        super.onCreate()
        val wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "famloc:locate")
            .apply { setReferenceCounted(false) }
        socket = SocketClient(http, json, lifecycleScope, wakeLock, ::answer)
        getSystemService(ConnectivityManager::class.java).registerDefaultNetworkCallback(networkCallback)

        lifecycleScope.launch {
            socket.state.collect { state ->
                status.update(state)
                if (inForeground) NotificationManagerCompat.from(this@LocatorService).notify(NOTIFICATION_ID, notification(state))
            }
        }
        lifecycleScope.launch {
            credentials.state.collect { c -> if (c == null) stopSelf() else socket.start(c) }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        try {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification(socket.state.value), ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
            inForeground = true
        } catch (e: SecurityException) {
            // Location permission was revoked; nothing useful can run.
            stopSelf()
            return START_NOT_STICKY
        }
        if (credentials.current == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        socket.stop()
        status.update(SocketState.Stopped)
        runCatching { getSystemService(ConnectivityManager::class.java).unregisterNetworkCallback(networkCallback) }
        super.onDestroy()
    }

    private suspend fun answer(req: String): String? {
        val c = credentials.current ?: return null
        val fix = reader.read() ?: return null
        return codec.seal(c.familyKey, c.deviceId, req, fix)
    }

    private fun notification(state: SocketState): Notification {
        val text = when (state) {
            SocketState.Connected -> "Sharing with your family when they check"
            SocketState.Revoked -> "This phone was removed from the family"
            SocketState.Stopped, SocketState.Connecting -> "Connecting…"
            is SocketState.Waiting -> "Offline, retrying"
        }
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(this, FamLocApp.CHANNEL_SERVICE)
            .setSmallIcon(R.drawable.ic_stat_famloc)
            .setContentTitle("FamLoc")
            .setContentText(text)
            .setContentIntent(open)
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    private companion object {
        const val NOTIFICATION_ID = 1
    }
}
