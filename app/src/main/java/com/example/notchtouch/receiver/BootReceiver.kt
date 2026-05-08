package com.example.notchtouch.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.datastore.preferences.core.booleanPreferencesKey
import com.example.notchtouch.data.topGestureDataStore
import com.example.notchtouch.overlay.TopGestureOverlayService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Receives BOOT_COMPLETED to auto-start the overlay service
 * if the user has enabled auto-start in settings.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = context.topGestureDataStore.data.first()
                val autoStart = prefs[booleanPreferencesKey("auto_start")] ?: false
                val areaEnabled = prefs[booleanPreferencesKey("area_enabled")] ?: true

                if (autoStart && areaEnabled && Settings.canDrawOverlays(context)) {
                    val serviceIntent = Intent(context, TopGestureOverlayService::class.java)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        context.startForegroundService(serviceIntent)
                    } else {
                        context.startService(serviceIntent)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
