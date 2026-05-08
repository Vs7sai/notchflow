package com.example.notchtouch.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import com.example.notchtouch.domain.*
import com.example.notchtouch.ui.components.*

@Composable
fun AreaSettingsScreen(config: GestureAreaConfig, onBack: () -> Unit, onChanged: (GestureAreaConfig) -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { TopBar("Gesture Area", onBack) }
        item { GesturePreview(config, onClick = {}) }
        item { ToggleRow("Enable overlay", "The transparent top area that captures gestures.", config.enabled) { onChanged(config.copy(enabled = it)) } }
        item { ToggleRow("Dynamic Island pill", "Animated pill popup on gesture detection.", config.dynamicIsland) { onChanged(config.copy(dynamicIsland = it)) } }
        item { ToggleRow("Visual feedback", "Gold flash when a gesture is detected.", config.visualFeedback) { onChanged(config.copy(visualFeedback = it)) } }
        item { ToggleRow("Haptic feedback", "Vibration confirmation on gesture.", config.haptics) { onChanged(config.copy(haptics = it)) } }
        item { ToggleRow("Show touch area", "Make the gesture zone lightly visible (useful for alignment).", config.showGuide) { onChanged(config.copy(showGuide = it)) } }
        item { ShapeRow("Area shape", config.shape) { onChanged(config.copy(shape = it)) } }
        item { ToggleRow("Show clock", "Display current time in the gesture area.", config.showClock) { onChanged(config.copy(showClock = it)) } }
        if (config.showClock) {
            item {
                ColorRow("Clock font color", config.clockColor) { onChanged(config.copy(clockColor = it)) }
            }
            item {
                ColorRow("Clock background color", config.clockBackgroundColor) { onChanged(config.copy(clockBackgroundColor = it)) }
            }
        }
        item { SliderRow("Overlay opacity", "${config.alphaPercent}%", config.alphaPercent.toFloat(), 0f..100f) { onChanged(config.copy(alphaPercent = it.toInt())) } }
        item { SliderRow("Haptic intensity", "${config.hapticIntensity}%", config.hapticIntensity.toFloat(), 0f..100f) { onChanged(config.copy(hapticIntensity = it.toInt())) } }
        item { SliderRow("Width", "${config.widthDp} dp", config.widthDp.toFloat(), 80f..360f) { onChanged(config.copy(widthDp = it.toInt())) } }
        item { SliderRow("Height", "${config.heightDp} dp", config.heightDp.toFloat(), 28f..96f) { onChanged(config.copy(heightDp = it.toInt())) } }
        item { SliderRow("Left/Right offset", "${config.horizontalOffsetDp} dp", config.horizontalOffsetDp.toFloat(), -160f..160f) { onChanged(config.copy(horizontalOffsetDp = it.toInt())) } }
        item { SliderRow("Vertical offset", "${config.verticalOffsetDp} dp", config.verticalOffsetDp.toFloat(), 0f..48f) { onChanged(config.copy(verticalOffsetDp = it.toInt())) } }
        item { SliderRow("Corner radius", "${config.cornerRadiusDp} dp", config.cornerRadiusDp.toFloat(), 0f..32f) { onChanged(config.copy(cornerRadiusDp = it.toInt())) } }
        item { SliderRow("Sensitivity", "${"%.1f".format(config.sensitivity)}x", config.sensitivity, 0.5f..3f) { onChanged(config.copy(sensitivity = it)) } }
        item { SliderRow("Double tap speed", "${config.doubleTapSpeedMs} ms", config.doubleTapSpeedMs.toFloat(), 150f..600f) { onChanged(config.copy(doubleTapSpeedMs = it.toInt())) } }
        item { SliderRow("Swipe threshold", "${config.swipeThresholdDp} dp", config.swipeThresholdDp.toFloat(), 20f..120f) { onChanged(config.copy(swipeThresholdDp = it.toInt())) } }
        item { SliderRow("Long press duration", "${config.longPressMs} ms", config.longPressMs.toFloat(), 200f..1500f) { onChanged(config.copy(longPressMs = it.toInt())) } }
    }
}

@Composable
fun SmartFeaturesScreen(
    smart: SmartFeatures,
    macros: List<com.example.notchtouch.domain.GestureMacro>,
    onBack: () -> Unit,
    onChanged: (SmartFeatures) -> Unit,
    onManageMacros: () -> Unit
) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { TopBar("Smart Features", onBack) }
        item {
            CardSurface(modifier = Modifier.height(56.dp)) {
                Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.AutoAwesome, null, tint = Accent, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("Intelligent modes that adapt to your context.", color = TextMuted, fontSize = 13.sp)
                }
            }
        }

        // ── Premium Features Section ──────────────────────────────────────────
        item {
            Text("✨  Premium", color = Accent, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(start = 4.dp, top = 4.dp))
        }
        item {
            ToggleRow(
                "Dynamic Island Pill",
                "Show an animated pill popup with gesture name every time an action fires.",
                smart.dynamicIslandPill
            ) { onChanged(smart.copy(dynamicIslandPill = it)) }
        }
        item {
            // Gesture Macros toggle + manage button
            CardSurface(modifier = Modifier.wrapContentHeight()) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Gesture Macros", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text(
                                "Chain multiple actions on a single gesture. ${macros.size} macro(s) configured.",
                                color = TextMuted, fontSize = 12.sp, maxLines = 2
                            )
                        }
                        Switch(
                            checked = smart.gestureMacros,
                            onCheckedChange = { onChanged(smart.copy(gestureMacros = it)) },
                            colors = SwitchDefaults.colors(checkedTrackColor = Accent, checkedThumbColor = AppBackground)
                        )
                    }
                    if (smart.gestureMacros) {
                        Spacer(Modifier.height(10.dp))
                        androidx.compose.material3.OutlinedButton(
                            onClick = onManageMacros,
                            border = androidx.compose.foundation.BorderStroke(1.dp, Accent),
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, null, tint = Accent, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Manage Macros", color = Accent, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // ── Standard Smart Features ───────────────────────────────────────────
        item {
            Text("⚙️  Controls", color = TextMuted, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(start = 4.dp, top = 4.dp))
        }
        item { ToggleRow("Gaming Mode", "Disables gestures while gaming (e.g. Call of Duty) to prevent accidental exits.", smart.gamingMode) { onChanged(smart.copy(gamingMode = it)) } }
        item { ToggleRow("Pocket Protection", "Uses sensors to disable the touch area when the phone is in your pocket.", smart.pocketProtection) { onChanged(smart.copy(pocketProtection = it)) } }
        item { ToggleRow("Music Mode", "Auto-switches gestures to Next/Previous track when a music app is playing.", smart.musicMode) { onChanged(smart.copy(musicMode = it)) } }
        item { ToggleRow("Battery Saver Mode", "Reduces touch polling rate when battery is low to save power.", smart.batterySaverMode) { onChanged(smart.copy(batterySaverMode = it)) } }
        item { ToggleRow("Adaptive Sensitivity", "Automatically adjusts touch sensitivity based on your tapping speed.", smart.adaptiveSensitivity) { onChanged(smart.copy(adaptiveSensitivity = it)) } }
        item { ToggleRow("Smart Suggestions", "Reminds you to use gestures for common tasks like taking screenshots.", smart.smartSuggestions) { onChanged(smart.copy(smartSuggestions = it)) } }
    }
}

@Composable
fun AppProfilesScreen(
    profiles: List<AppGestureProfile>,
    onBack: () -> Unit,
    onAddProfile: (String) -> Unit,
    onEditProfile: (AppGestureProfile) -> Unit,
    onDeleteProfile: (String) -> Unit,
    installedApps: List<Pair<String, String>>   // label to packageName
) {
    var showPicker by remember { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            TopBar("Per-App Profiles", onBack) {
                IconButton(onClick = { showPicker = true }) {
                    Icon(Icons.Rounded.Add, "Add profile", tint = Accent)
                }
            }
        }
        item {
            CardSurface(modifier = Modifier.height(56.dp)) {
                Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.PhoneAndroid, null, tint = Accent, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("Custom gesture mappings per app. Tap to configure.", color = TextMuted, fontSize = 13.sp)
                }
            }
        }
        if (profiles.isEmpty()) {
            item {
                CardSurface(modifier = Modifier.height(80.dp)) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No profiles yet — tap + to add one.", color = TextMuted, fontSize = 14.sp)
                    }
                }
            }
        }
        items(profiles, key = { it.packageName }) { profile ->
            AppRow(
                label = profile.appLabel,
                packageName = profile.packageName,
                trailing = {
                    Row {
                        IconButton(onClick = { onEditProfile(profile) }) {
                            Icon(Icons.Rounded.Edit, "Edit", tint = TextMuted)
                        }
                        IconButton(onClick = { onDeleteProfile(profile.packageName) }) {
                            Icon(Icons.Rounded.Delete, "Delete", tint = Danger)
                        }
                    }
                },
                onClick = { onEditProfile(profile) }
            )
        }
    }
    if (showPicker) {
        AppPickerDialog(
            apps = installedApps,
            existingPackages = profiles.map { it.packageName }.toSet(),
            onDismiss = { showPicker = false },
            onSelected = { pkg ->
                showPicker = false
                onAddProfile(pkg)
            }
        )
    }
}

@Composable
private fun AppPickerDialog(
    apps: List<Pair<String, String>>,
    existingPackages: Set<String>,
    onDismiss: () -> Unit,
    onSelected: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(apps, query) {
        apps.filter { (label, pkg) ->
            pkg !in existingPackages &&
                (query.isBlank() || label.contains(query, ignoreCase = true))
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardColor,
        title = { Text("Choose an App", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                OutlinedTextField(
                    value = query, onValueChange = { query = it },
                    placeholder = { Text("Search…", color = TextMuted) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Accent, unfocusedBorderColor = StrokeColor, focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                LazyColumn(modifier = Modifier.height(320.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(filtered, key = { it.second }) { (label, pkg) ->
                        AppRow(label = label, packageName = pkg, onClick = { onSelected(pkg) })
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextMuted) }
        },
        shape = RoundedCornerShape(16.dp)
    )
}
