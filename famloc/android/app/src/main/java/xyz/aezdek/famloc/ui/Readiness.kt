package xyz.aezdek.famloc.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat

/** Everything that has to be true for Samsung (and stock Android) to leave the service alone. */
data class Readiness(
    val location: Boolean,
    val background: Boolean,
    val notifications: Boolean,
    val battery: Boolean,
) {
    val ready: Boolean get() = location && background && notifications && battery

    companion object {
        fun of(context: Context): Readiness {
            fun granted(p: String) = ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED
            return Readiness(
                location = granted(Manifest.permission.ACCESS_FINE_LOCATION),
                background = granted(Manifest.permission.ACCESS_BACKGROUND_LOCATION),
                notifications = Build.VERSION.SDK_INT < 33 || granted(Manifest.permission.POST_NOTIFICATIONS),
                battery = context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName),
            )
        }
    }
}

// Sideloaded family app, so the direct exemption prompt is fine (Play would want a justification).
@SuppressLint("BatteryLife")
fun batteryExemptionIntent(context: Context) =
    Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}"))

fun appSettingsIntent(context: Context) =
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))

val isSamsung: Boolean get() = Build.MANUFACTURER.equals("samsung", ignoreCase = true)
