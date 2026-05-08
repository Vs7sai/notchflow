package com.example.notchtouch.core

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.text.TextUtils
import androidx.core.content.ContextCompat
import com.example.notchtouch.accessibility.TopGestureAccessibilityService

fun Context.canDrawOverlays(): Boolean = Settings.canDrawOverlays(this)

fun Context.hasCameraPermission(): Boolean =
    ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

fun Context.isTopGestureAccessibilityEnabled(): Boolean {
    val expected = "$packageName/${TopGestureAccessibilityService::class.java.name}"
    val enabled = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
    return enabled?.split(':')?.any { TextUtils.equals(it, expected) } == true
}

fun Context.overlaySettingsIntent(): Intent =
    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))

fun accessibilitySettingsIntent(): Intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
