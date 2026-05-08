package com.example.notchtouch.engine

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
import android.view.KeyEvent
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.example.notchtouch.MainActivity
import com.example.notchtouch.accessibility.AccessibilityActionBridge
import com.example.notchtouch.domain.ActionType
import com.example.notchtouch.domain.GestureAction
import com.example.notchtouch.domain.GestureMacro
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ActionExecutor @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private var flashlightEnabled = false
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    // Called with a resolved macroId -> macro lookup supplied by the overlay service
    var macroProvider: ((String) -> GestureMacro?)? = null

    fun execute(action: GestureAction) {
        when (action.type) {
            ActionType.None           -> Unit
            ActionType.Home           -> global(AccessibilityService.GLOBAL_ACTION_HOME)
            ActionType.Back           -> global(AccessibilityService.GLOBAL_ACTION_BACK)
            ActionType.RecentApps,
            ActionType.RecentlyUsedApps -> global(AccessibilityService.GLOBAL_ACTION_RECENTS)
            ActionType.Notifications  -> global(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)
            ActionType.QuickSettings  -> global(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS)
            ActionType.LockScreen     -> lockScreen()
            ActionType.SplitScreen    -> splitScreen()
            ActionType.OpenCamera     -> start(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
            ActionType.ToggleFlashlight -> toggleFlashlight()
            ActionType.VolumeUp       -> volume(AudioManager.ADJUST_RAISE)
            ActionType.VolumeDown     -> volume(AudioManager.ADJUST_LOWER)
            ActionType.Mute           -> volume(AudioManager.ADJUST_TOGGLE_MUTE)
            ActionType.BrightnessPanel -> start(Intent(Settings.ACTION_DISPLAY_SETTINGS))
            ActionType.RotationToggle -> openSettings(Settings.ACTION_DISPLAY_SETTINGS)
            ActionType.MediaPlayPause -> media(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            ActionType.MediaNext      -> media(KeyEvent.KEYCODE_MEDIA_NEXT)
            ActionType.MediaPrevious  -> media(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            ActionType.Screenshot     -> screenshot()
            ActionType.ScreenRecording -> start(Intent(MediaStore.INTENT_ACTION_VIDEO_CAMERA))
            ActionType.OpenAnyApp     -> openApp(action.packageName)
            ActionType.OpenActivity   -> openDeepLink(action.deepLink)
            ActionType.Calculator     -> start(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALCULATOR))
            ActionType.Assistant      -> start(Intent(Intent.ACTION_VOICE_COMMAND))
            ActionType.FavoriteWebsite -> start(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com")))
            ActionType.RunMacro       -> runMacro(action.packageName) // packageName holds macroId
        }
    }

    private fun runMacro(macroId: String?) {
        if (macroId.isNullOrBlank()) { toast("No macro selected."); return }
        val macro = macroProvider?.invoke(macroId)
        if (macro == null) { toast("Macro not found."); return }
        scope.launch {
            macro.steps.forEach { step ->
                execute(step.toGestureAction())
                if (step.delayAfterMs > 0) delay(step.delayAfterMs.toLong())
            }
        }
    }

    private fun global(action: Int) {
        if (!AccessibilityActionBridge.perform(action)) toast("Enable accessibility for navigation gestures.")
    }

    private fun lockScreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            global(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)
        } else {
            toast("Lock screen requires Android 9+.")
        }
    }

    private fun splitScreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            global(AccessibilityService.GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN)
        } else {
            toast("Split screen requires Android 7+.")
        }
    }

    private fun screenshot() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            global(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT)
        } else {
            launchMain("screenshot")
        }
    }

    private fun toggleFlashlight() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            toast("Camera permission needed for flashlight.")
            return
        }
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val cameraId = manager.cameraIdList.firstOrNull { id ->
            manager.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: run { toast("No flashlight found."); return }
        flashlightEnabled = !flashlightEnabled
        runCatching { manager.setTorchMode(cameraId, flashlightEnabled) }
    }

    private fun volume(direction: Int) {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI)
    }

    private fun media(code: Int) {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
    }

    private fun openApp(packageName: String?) {
        val intent = packageName?.let { context.packageManager.getLaunchIntentForPackage(it) }
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (intent != null) start(intent) else launchMain("app_picker")
    }

    private fun openDeepLink(deepLink: String?) {
        val uri = deepLink?.takeIf { it.isNotBlank() }?.let(Uri::parse)
        if (uri != null) start(Intent(Intent.ACTION_VIEW, uri)) else launchMain("activity_picker")
    }

    private fun openSettings(action: String) = start(Intent(action))

    private fun launchMain(mode: String) =
        start(Intent(context, MainActivity::class.java).putExtra("mode", mode))

    private fun start(intent: Intent) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
            .onFailure { toast("No app available for this action.") }
    }

    private fun toast(msg: String) = Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
}
