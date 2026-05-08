package com.example.notchtouch.domain

// ─── Gestures ───────────────────────────────────────────────────────────────
enum class GestureType(val label: String) {
    SingleTap("Single Tap"),
    DoubleTap("Double Tap"),
    SwipeLeft("Swipe Left"),
    SwipeRight("Swipe Right"),
    LongPress("Long Press")
}

enum class GestureAreaShape {
    Pill,
    Circle
}

// ─── Action categories / types ───────────────────────────────────────────────
enum class ActionCategory(val label: String) {
    System("System"),
    Apps("Apps"),
    Controls("Controls"),
    Screen("Screen"),
    Utilities("Utilities")
}

enum class ActionType(val title: String, val category: ActionCategory) {
    None("No Action", ActionCategory.Utilities),
    // System
    Home("Home", ActionCategory.System),
    Back("Back", ActionCategory.System),
    RecentApps("Recent Apps", ActionCategory.System),
    Notifications("Open Notifications", ActionCategory.System),
    QuickSettings("Open Quick Settings", ActionCategory.System),
    LockScreen("Lock Screen", ActionCategory.System),
    SplitScreen("Split Screen", ActionCategory.System),
    // Controls
    ToggleFlashlight("Toggle Flashlight", ActionCategory.Controls),
    VolumeUp("Volume Up", ActionCategory.Controls),
    VolumeDown("Volume Down", ActionCategory.Controls),
    Mute("Mute / Unmute", ActionCategory.Controls),
    BrightnessPanel("Brightness Panel", ActionCategory.Controls),
    RotationToggle("Toggle Auto-Rotation", ActionCategory.Controls),
    MediaPlayPause("Play / Pause Media", ActionCategory.Controls),
    MediaNext("Next Track", ActionCategory.Controls),
    MediaPrevious("Previous Track", ActionCategory.Controls),
    // Screen
    Screenshot("Take Screenshot", ActionCategory.Screen),
    ScreenRecording("Record Video", ActionCategory.Screen),
    // Apps
    OpenCamera("Open Camera", ActionCategory.Utilities),
    OpenAnyApp("Open Any App", ActionCategory.Apps),
    OpenActivity("Open Deep Link", ActionCategory.Apps),
    RecentlyUsedApps("Recently Used Apps", ActionCategory.Apps),
    // Utilities
    Calculator("Calculator", ActionCategory.Utilities),
    Assistant("Open Assistant", ActionCategory.Utilities),
    FavoriteWebsite("Open Favourite Website", ActionCategory.Utilities),
    // Macro
    RunMacro("Run Macro", ActionCategory.Utilities)
}

// ─── Gesture action mapping ───────────────────────────────────────────────────
data class GestureAction(
    val type: ActionType,
    val packageName: String? = null,
    val label: String? = null,
    val deepLink: String? = null
) {
    val displayTitle: String get() = label?.takeIf { it.isNotBlank() } ?: type.title
}

data class GestureConfig(
    val enabled: Boolean = true,
    val action: GestureAction = GestureAction(ActionType.None)
)

data class GestureMappings(
    val singleTap: GestureConfig = GestureConfig(action = GestureAction(ActionType.OpenCamera)),
    val doubleTap: GestureConfig = GestureConfig(action = GestureAction(ActionType.ToggleFlashlight)),
    val swipeLeft: GestureConfig = GestureConfig(action = GestureAction(ActionType.Back)),
    val swipeRight: GestureConfig = GestureConfig(action = GestureAction(ActionType.Notifications)),
    val longPress: GestureConfig = GestureConfig(action = GestureAction(ActionType.RecentApps))
) {
    fun configFor(gesture: GestureType): GestureConfig = when (gesture) {
        GestureType.SingleTap -> singleTap
        GestureType.DoubleTap -> doubleTap
        GestureType.SwipeLeft -> swipeLeft
        GestureType.SwipeRight -> swipeRight
        GestureType.LongPress -> longPress
    }
    fun actionFor(gesture: GestureType): GestureAction = configFor(gesture).action
}

// ─── Per-App Profile ─────────────────────────────────────────────────────────
data class AppGestureProfile(
    val packageName: String,
    val appLabel: String,
    val enabled: Boolean = true,               // false = disable ALL gestures for this app
    val mappings: GestureMappings = GestureMappings()
)

// ─── Overlay / area config ────────────────────────────────────────────────────
data class GestureAreaConfig(
    val enabled: Boolean = true,
    val widthDp: Int = 120,
    val heightDp: Int = 44,
    val horizontalOffsetDp: Int = 0,
    val verticalOffsetDp: Int = 0,
    val cornerRadiusDp: Int = 14,
    val alphaPercent: Int = 0,               // 0 = fully transparent
    val sensitivity: Float = 1f,
    val doubleTapSpeedMs: Int = 250,
    val swipeThresholdDp: Int = 32,
    val longPressMs: Int = 450,
    val haptics: Boolean = true,
    val hapticIntensity: Int = 50,           // 0-100
    val visualFeedback: Boolean = true,
    val showGuide: Boolean = false,
    val showClock: Boolean = false,
    val clockColor: Int = 0xFFFFFFFF.toInt(),
    val clockBackgroundColor: Int = 0x00000000,
    val shape: GestureAreaShape = GestureAreaShape.Pill,
    val dynamicIsland: Boolean = true
)

// ─── Macro ────────────────────────────────────────────────────────────────────
data class MacroStep(
    val actionTypeName: String,    // ActionType.name
    val packageName: String = "",
    val label: String = "",
    val deepLink: String = "",
    val delayAfterMs: Int = 500    // delay AFTER this step fires (0-3000ms)
) {
    fun toGestureAction() = GestureAction(
        type = runCatching { ActionType.valueOf(actionTypeName) }.getOrDefault(ActionType.None),
        packageName = packageName.takeIf { it.isNotBlank() },
        label = label.takeIf { it.isNotBlank() },
        deepLink = deepLink.takeIf { it.isNotBlank() }
    )
}

data class GestureMacro(
    val id: String,
    val name: String,
    val icon: String = "⚡",       // emoji icon
    val steps: List<MacroStep> = emptyList()
)

// ─── Smart features ───────────────────────────────────────────────────────────
data class SmartFeatures(
    val gamingMode: Boolean = false,
    val pocketProtection: Boolean = false,
    val musicMode: Boolean = false,
    val batterySaverMode: Boolean = false,
    val adaptiveSensitivity: Boolean = false,
    val smartSuggestions: Boolean = false,
    val dynamicIslandPill: Boolean = true,   // animated pill popup on gesture
    val gestureMacros: Boolean = false       // enable macro runner
)

// ─── App settings root ────────────────────────────────────────────────────────
data class AppSettings(
    val area: GestureAreaConfig = GestureAreaConfig(),
    val mappings: GestureMappings = GestureMappings(),
    val smart: SmartFeatures = SmartFeatures(),
    val macros: List<GestureMacro> = emptyList(),
    val autoStartOnBoot: Boolean = false
)
