package com.example.notchtouch.data

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.example.notchtouch.domain.*
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

// ─── Simple JSON helpers (no Gson needed) ────────────────────────────────────
private fun GestureMacro.toJson(): String {
    val stepsJson = steps.joinToString(",") { s ->
        """{"a":"${s.actionTypeName}","p":"${s.packageName}","l":"${s.label}","d":"${s.deepLink}","ms":${s.delayAfterMs}}"""
    }
    return """{"id":"$id","name":"${name.replace("\"","'")}","icon":"${icon}","steps":[$stepsJson]}"""
}

// Finds first char matching pred starting from 'from', returns length if not found
private fun String.findCharFrom(from: Int, pred: (Char) -> Boolean): Int {
    for (i in from until length) if (pred(this[i])) return i
    return length
}

private fun String.jsonField(key: String): String {
    val start = indexOf("\"$key\":") + key.length + 3
    if (start < key.length + 3) return ""
    return if (start < length && get(start) == '"')
        substring(start + 1, indexOf('"', start + 1).takeIf { it >= 0 } ?: length)
    else
        substring(start, findCharFrom(start) { it == ',' || it == '}' })
}

private fun String.toMacro(): GestureMacro? = runCatching {
    val id   = jsonField("id")
    val name = jsonField("name")
    val icon = jsonField("icon").ifBlank { "⚡" }
    val stepsBlock = substringAfter("\"steps\":[").substringBefore("]")
    val steps = if (stepsBlock.isBlank()) emptyList() else
        stepsBlock.split("},{")
            .map { chunk ->
                val c = "{" + chunk.trim('{', '}', ' ') + "}"
                MacroStep(
                    actionTypeName = c.jsonField("a"),
                    packageName    = c.jsonField("p"),
                    label          = c.jsonField("l"),
                    deepLink       = c.jsonField("d"),
                    delayAfterMs   = c.jsonField("ms").toIntOrNull() ?: 500
                )
            }
    GestureMacro(id, name, icon, steps)
}.getOrNull()

private fun List<GestureMacro>.toJsonArray(): String = "[" + joinToString(",") { it.toJson() } + "]"
private fun String.toMacroList(): List<GestureMacro> {
    if (isBlank() || this == "[]") return emptyList()
    val inner = removePrefix("[").removeSuffix("]")
    if (inner.isBlank()) return emptyList()
    // split at top-level },{  
    val items = mutableListOf<String>()
    var depth = 0; var start = 0
    for (i in inner.indices) { when (inner[i]) { '{' -> depth++; '}' -> { depth--; if (depth == 0) { items.add(inner.substring(start, i + 1)); start = i + 2 } }; else -> {} } }
    return items.mapNotNull { it.toMacro() }
}

internal val Context.topGestureDataStore by preferencesDataStore("top_gesture_controller")

@Singleton
class SettingsDataStore @Inject constructor(
    @ApplicationContext private val context: Context
) : SettingsRepository {

    // ── App profiles stored in memory + JSON string in DataStore ──────────────
    private val _profilesFlow = MutableStateFlow<List<AppGestureProfile>>(emptyList())
    override val appProfiles: Flow<List<AppGestureProfile>> = _profilesFlow

    override val settings: Flow<AppSettings> = context.topGestureDataStore.data.map { p ->
        AppSettings(
            area = GestureAreaConfig(
                enabled = p[Keys.areaEnabled] ?: true,
                widthDp = p[Keys.areaWidth] ?: 120,
                heightDp = p[Keys.areaHeight] ?: 44,
                horizontalOffsetDp = p[Keys.areaOffsetH] ?: 0,
                verticalOffsetDp = p[Keys.areaOffsetV] ?: 0,
                cornerRadiusDp = p[Keys.cornerRadius] ?: 14,
                alphaPercent = p[Keys.alphaPercent] ?: 0,
                sensitivity = p[Keys.sensitivity] ?: 1f,
                doubleTapSpeedMs = p[Keys.doubleTapSpeed] ?: 300,
                swipeThresholdDp = p[Keys.swipeThreshold] ?: 42,
                longPressMs = p[Keys.longPressMs] ?: 500,
                haptics = p[Keys.haptics] ?: true,
                hapticIntensity = p[Keys.hapticIntensity] ?: 50,
                visualFeedback = p[Keys.visualFeedback] ?: true,
                showGuide = p[Keys.showGuide] ?: false,
                showClock = p[Keys.showClock] ?: false,
                clockColor = p[Keys.clockColor] ?: 0xFFFFFFFF.toInt(),
                clockBackgroundColor = p[Keys.clockBackgroundColor] ?: 0x00000000,
                shape = try { GestureAreaShape.valueOf(p[Keys.shape] ?: "Pill") } catch(e: Exception) { GestureAreaShape.Pill },
                dynamicIsland = p[Keys.dynamicIsland] ?: true
            ),
            mappings = GestureMappings(
                singleTap = p.toGestureConfig(Keys.singleTap, Keys.singleTapEnabled, Keys.singleTapPkg, Keys.singleTapLabel, Keys.singleTapDeepLink, ActionType.OpenCamera),
                doubleTap = p.toGestureConfig(Keys.doubleTap, Keys.doubleTapEnabled, Keys.doubleTapPkg, Keys.doubleTapLabel, Keys.doubleTapDeepLink, ActionType.ToggleFlashlight),
                swipeLeft = p.toGestureConfig(Keys.swipeLeft, Keys.swipeLeftEnabled, Keys.swipeLeftPkg, Keys.swipeLeftLabel, Keys.swipeLeftDeepLink, ActionType.Back),
                swipeRight = p.toGestureConfig(Keys.swipeRight, Keys.swipeRightEnabled, Keys.swipeRightPkg, Keys.swipeRightLabel, Keys.swipeRightDeepLink, ActionType.Notifications),
                longPress = p.toGestureConfig(Keys.longPress, Keys.longPressEnabled, Keys.longPressPkg, Keys.longPressLabel, Keys.longPressDeepLink, ActionType.RecentApps)
            ),
            smart = SmartFeatures(
                gamingMode = p[Keys.gamingMode] ?: false,
                pocketProtection = p[Keys.pocketProtection] ?: false,
                musicMode = p[Keys.musicMode] ?: false,
                batterySaverMode = p[Keys.batterySaver] ?: false,
                adaptiveSensitivity = p[Keys.adaptiveSensitivity] ?: false,
                smartSuggestions = p[Keys.smartSuggestions] ?: false,
                dynamicIslandPill = p[Keys.dynamicIslandPill] ?: true,
                gestureMacros = p[Keys.gestureMacros] ?: false
            ),
            macros = (p[Keys.macrosJson] ?: "").toMacroList(),
            autoStartOnBoot = p[Keys.autoStart] ?: false
        )
    }

    override val onboardingComplete: Flow<Boolean> = context.topGestureDataStore.data.map { p ->
        p[Keys.onboardingComplete] ?: false
    }

    override suspend fun setGestureAction(gesture: GestureType, action: GestureAction) {
        context.topGestureDataStore.edit { p ->
            val k = gesture.keys()
            p[k.type] = action.type.name
            action.packageName.writeOrRemove(p, k.packageName)
            action.label.writeOrRemove(p, k.label)
            action.deepLink.writeOrRemove(p, k.deepLink)
        }
    }

    override suspend fun setGestureEnabled(gesture: GestureType, enabled: Boolean) {
        context.topGestureDataStore.edit { p -> p[gesture.keys().enabled] = enabled }
    }

    override suspend fun setAreaConfig(config: GestureAreaConfig) {
        context.topGestureDataStore.edit { p ->
            p[Keys.areaEnabled] = config.enabled
            p[Keys.areaWidth] = config.widthDp
            p[Keys.areaHeight] = config.heightDp
            p[Keys.areaOffsetH] = config.horizontalOffsetDp
            p[Keys.areaOffsetV] = config.verticalOffsetDp
            p[Keys.cornerRadius] = config.cornerRadiusDp
            p[Keys.alphaPercent] = config.alphaPercent
            p[Keys.sensitivity] = config.sensitivity
            p[Keys.doubleTapSpeed] = config.doubleTapSpeedMs
            p[Keys.swipeThreshold] = config.swipeThresholdDp
            p[Keys.longPressMs] = config.longPressMs
            p[Keys.haptics] = config.haptics
            p[Keys.hapticIntensity] = config.hapticIntensity
            p[Keys.visualFeedback] = config.visualFeedback
            p[Keys.showGuide] = config.showGuide
            p[Keys.showClock] = config.showClock
            p[Keys.clockColor] = config.clockColor
            p[Keys.clockBackgroundColor] = config.clockBackgroundColor
            p[Keys.shape] = config.shape.name
            p[Keys.dynamicIsland] = config.dynamicIsland
        }
    }

    override suspend fun setSmartFeatures(smart: SmartFeatures) {
        context.topGestureDataStore.edit { p ->
            p[Keys.gamingMode] = smart.gamingMode
            p[Keys.pocketProtection] = smart.pocketProtection
            p[Keys.musicMode] = smart.musicMode
            p[Keys.batterySaver] = smart.batterySaverMode
            p[Keys.adaptiveSensitivity] = smart.adaptiveSensitivity
            p[Keys.smartSuggestions] = smart.smartSuggestions
            p[Keys.dynamicIslandPill] = smart.dynamicIslandPill
            p[Keys.gestureMacros] = smart.gestureMacros
        }
    }

    override suspend fun setAutoStart(enabled: Boolean) {
        context.topGestureDataStore.edit { p -> p[Keys.autoStart] = enabled }
    }

    override suspend fun setOnboardingComplete(complete: Boolean) {
        context.topGestureDataStore.edit { p -> p[Keys.onboardingComplete] = complete }
    }

    override suspend fun saveAppProfile(profile: AppGestureProfile) {
        val current = _profilesFlow.value.toMutableList()
        val idx = current.indexOfFirst { it.packageName == profile.packageName }
        if (idx >= 0) current[idx] = profile else current.add(profile)
        _profilesFlow.value = current
    }

    override suspend fun deleteAppProfile(packageName: String) {
        _profilesFlow.value = _profilesFlow.value.filter { it.packageName != packageName }
    }

    override suspend fun saveMacro(macro: GestureMacro) {
        context.topGestureDataStore.edit { p ->
            val current = (p[Keys.macrosJson] ?: "").toMacroList().toMutableList()
            val idx = current.indexOfFirst { it.id == macro.id }
            if (idx >= 0) current[idx] = macro else current.add(macro)
            p[Keys.macrosJson] = current.toJsonArray()
        }
    }

    override suspend fun deleteMacro(id: String) {
        context.topGestureDataStore.edit { p ->
            val updated = (p[Keys.macrosJson] ?: "").toMacroList().filter { it.id != id }
            p[Keys.macrosJson] = updated.toJsonArray()
        }
    }

    // ─── Helpers ─────────────────────────────────────────────────────────────
    private fun Preferences.toGestureConfig(
        typeKey: Preferences.Key<String>,
        enabledKey: Preferences.Key<Boolean>,
        pkgKey: Preferences.Key<String>,
        labelKey: Preferences.Key<String>,
        deepLinkKey: Preferences.Key<String>,
        default: ActionType,
        defaultEnabled: Boolean = true
    ): GestureConfig {
        val type = runCatching { this[typeKey]?.let(ActionType::valueOf) }.getOrNull() ?: default
        return GestureConfig(
            enabled = this[enabledKey] ?: defaultEnabled,
            action = GestureAction(type, this[pkgKey], this[labelKey], this[deepLinkKey])
        )
    }

    private fun String?.writeOrRemove(p: MutablePreferences, key: Preferences.Key<String>) {
        if (isNullOrBlank()) p.remove(key) else p[key] = this
    }

    private data class GestureKeys(
        val type: Preferences.Key<String>,
        val enabled: Preferences.Key<Boolean>,
        val packageName: Preferences.Key<String>,
        val label: Preferences.Key<String>,
        val deepLink: Preferences.Key<String>
    )

    private fun GestureType.keys(): GestureKeys = when (this) {
        GestureType.SingleTap -> GestureKeys(Keys.singleTap, Keys.singleTapEnabled, Keys.singleTapPkg, Keys.singleTapLabel, Keys.singleTapDeepLink)
        GestureType.DoubleTap -> GestureKeys(Keys.doubleTap, Keys.doubleTapEnabled, Keys.doubleTapPkg, Keys.doubleTapLabel, Keys.doubleTapDeepLink)
        GestureType.SwipeLeft -> GestureKeys(Keys.swipeLeft, Keys.swipeLeftEnabled, Keys.swipeLeftPkg, Keys.swipeLeftLabel, Keys.swipeLeftDeepLink)
        GestureType.SwipeRight -> GestureKeys(Keys.swipeRight, Keys.swipeRightEnabled, Keys.swipeRightPkg, Keys.swipeRightLabel, Keys.swipeRightDeepLink)
        GestureType.LongPress -> GestureKeys(Keys.longPress, Keys.longPressEnabled, Keys.longPressPkg, Keys.longPressLabel, Keys.longPressDeepLink)
    }

    internal object Keys {
        // Area
        val areaEnabled = booleanPreferencesKey("area_enabled")
        val areaWidth = intPreferencesKey("area_width_dp")
        val areaHeight = intPreferencesKey("area_height_dp")
        val areaOffsetH = intPreferencesKey("area_offset_h")
        val areaOffsetV = intPreferencesKey("area_offset_v")
        val cornerRadius = intPreferencesKey("corner_radius")
        val alphaPercent = intPreferencesKey("alpha_percent")
        val sensitivity = floatPreferencesKey("sensitivity")
        val doubleTapSpeed = intPreferencesKey("double_tap_speed")
        val swipeThreshold = intPreferencesKey("swipe_threshold")
        val longPressMs = intPreferencesKey("long_press_ms")
        val haptics = booleanPreferencesKey("haptics")
        val hapticIntensity = intPreferencesKey("haptic_intensity")
        val visualFeedback = booleanPreferencesKey("visual_feedback")
        val showGuide = booleanPreferencesKey("show_guide")
        val showClock = booleanPreferencesKey("show_clock")
        val clockColor = intPreferencesKey("clock_color")
        val clockBackgroundColor = intPreferencesKey("clock_bg_color")
        val shape = stringPreferencesKey("area_shape")
        val dynamicIsland = booleanPreferencesKey("dynamic_island")
        val autoStart = booleanPreferencesKey("auto_start")
        val onboardingComplete = booleanPreferencesKey("onboarding_complete")
        // Smart
        val gamingMode = booleanPreferencesKey("gaming_mode")
        val pocketProtection = booleanPreferencesKey("pocket_protection")
        val musicMode = booleanPreferencesKey("music_mode")
        val batterySaver = booleanPreferencesKey("battery_saver")
        val adaptiveSensitivity = booleanPreferencesKey("adaptive_sensitivity")
        val smartSuggestions = booleanPreferencesKey("smart_suggestions")
        val dynamicIslandPill = booleanPreferencesKey("dynamic_island_pill")
        val gestureMacros = booleanPreferencesKey("gesture_macros")
        val macrosJson = stringPreferencesKey("macros_json")
        // Gesture: single tap
        val singleTap = stringPreferencesKey("st_action"); val singleTapEnabled = booleanPreferencesKey("st_enabled")
        val singleTapPkg = stringPreferencesKey("st_pkg"); val singleTapLabel = stringPreferencesKey("st_label"); val singleTapDeepLink = stringPreferencesKey("st_deep")
        // Gesture: double tap
        val doubleTap = stringPreferencesKey("dt_action"); val doubleTapEnabled = booleanPreferencesKey("dt_enabled")
        val doubleTapPkg = stringPreferencesKey("dt_pkg"); val doubleTapLabel = stringPreferencesKey("dt_label"); val doubleTapDeepLink = stringPreferencesKey("dt_deep")
        // Gesture: swipe left
        val swipeLeft = stringPreferencesKey("sl_action"); val swipeLeftEnabled = booleanPreferencesKey("sl_enabled")
        val swipeLeftPkg = stringPreferencesKey("sl_pkg"); val swipeLeftLabel = stringPreferencesKey("sl_label"); val swipeLeftDeepLink = stringPreferencesKey("sl_deep")
        // Gesture: swipe right
        val swipeRight = stringPreferencesKey("sr_action"); val swipeRightEnabled = booleanPreferencesKey("sr_enabled")
        val swipeRightPkg = stringPreferencesKey("sr_pkg"); val swipeRightLabel = stringPreferencesKey("sr_label"); val swipeRightDeepLink = stringPreferencesKey("sr_deep")
        // Gesture: long press
        val longPress = stringPreferencesKey("lp_action"); val longPressEnabled = booleanPreferencesKey("lp_enabled")
        val longPressPkg = stringPreferencesKey("lp_pkg"); val longPressLabel = stringPreferencesKey("lp_label"); val longPressDeepLink = stringPreferencesKey("lp_deep")
    }
}
