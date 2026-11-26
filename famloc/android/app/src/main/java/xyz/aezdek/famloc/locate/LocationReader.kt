package xyz.aezdek.famloc.locate

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.Location
import android.os.BatteryManager
import androidx.core.content.ContextCompat
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton

/** One-shot fixes only. GPS is never left running between requests. */
@Singleton
class LocationReader @Inject constructor(@ApplicationContext private val context: Context) {
    private val client = LocationServices.getFusedLocationProviderClient(context)

    @SuppressLint("MissingPermission")
    suspend fun read(): LocationPayload? {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            return null
        }
        val request = CurrentLocationRequest.Builder()
            .setPriority(Priority.PRIORITY_HIGH_ACCURACY)
            .setMaxUpdateAgeMillis(20_000)
            .setDurationMillis(FIX_TIMEOUT_MS)
            .build()
        val tokens = CancellationTokenSource()
        val fix: Location? = withTimeoutOrNull(FIX_TIMEOUT_MS) { client.getCurrentLocation(request, tokens.token).await(tokens) }
            ?: runCatching { client.lastLocation.await() }.getOrNull()
        return fix?.let { it.toPayload() }
    }

    private fun Location.toPayload(): LocationPayload {
        val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val plugged = (battery?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0
        return LocationPayload(
            lat = latitude,
            lon = longitude,
            acc = accuracy,
            ts = time,
            bat = if (level >= 0 && scale > 0) level * 100 / scale else null,
            charging = plugged,
        )
    }

    private companion object {
        const val FIX_TIMEOUT_MS = 15_000L
    }
}
