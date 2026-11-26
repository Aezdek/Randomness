package xyz.aezdek.famloc.service

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat

object ServiceStarter {

    fun start(context: Context) {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!granted) return
        // Background starts can still be refused (e.g. battery exemption missing); the next app open retries.
        runCatching { ContextCompat.startForegroundService(context, Intent(context, LocatorService::class.java)) }
    }

    fun stop(context: Context) {
        context.stopService(Intent(context, LocatorService::class.java))
    }
}
