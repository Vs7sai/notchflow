package com.example.notchtouch

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.navigation.*
import androidx.navigation.compose.*
import com.example.notchtouch.core.*
import com.example.notchtouch.domain.*
import com.example.notchtouch.overlay.TopGestureOverlayService
import com.example.notchtouch.ui.TopGestureViewModel
import com.example.notchtouch.ui.components.*
import com.example.notchtouch.ui.screens.*
import com.example.notchtouch.ui.theme.NotchTouchTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { NotchTouchTheme(darkTheme = true, dynamicColor = false) { AppRoot() } }
    }
}

@Composable
private fun AppRoot(vm: TopGestureViewModel = hiltViewModel()) {
    val nav = rememberNavController()
    val settings by vm.settings.collectAsState()
    val onboarded by vm.onboardingComplete.collectAsState()
    val profiles by vm.appProfiles.collectAsState()

    Box(Modifier.fillMaxSize().background(AppBackground)) {
        NavHost(nav, startDestination = if (onboarded) "home" else "onboarding") {
            composable("onboarding") {
                OnboardingScreen {
                    vm.completeOnboarding()
                    nav.navigate("home") { popUpTo("onboarding") { inclusive = true } }
                }
            }
            composable("home") {
                Box(Modifier.padding(WindowInsets.statusBars.asPaddingValues())) {
                    HomeScreen(settings, profiles, vm, nav)
                }
            }
            composable("area") {
                Box(Modifier.padding(WindowInsets.statusBars.asPaddingValues())) {
                    AreaSettingsScreen(settings.area, onBack = { nav.popBackStack() }) { vm.updateArea(it) }
                }
            }
            composable("smart") {
                Box(Modifier.padding(WindowInsets.statusBars.asPaddingValues())) {
                    SmartFeaturesScreen(
                        smart = settings.smart,
                        macros = settings.macros,
                        onBack = { nav.popBackStack() },
                        onChanged = { vm.updateSmart(it) },
                        onManageMacros = { nav.navigate("macros") }
                    )
                }
            }
            composable("profiles") {
                val ctx = LocalContext.current
                val apps by produceState(emptyList<Pair<String, String>>(), ctx) {
                    value = withContext(Dispatchers.Default) { ctx.launcherApps() }
                }
                Box(Modifier.padding(WindowInsets.statusBars.asPaddingValues())) {
                    AppProfilesScreen(
                        profiles = profiles,
                        onBack = { nav.popBackStack() },
                        onAddProfile = { pkg ->
                            val label = apps.firstOrNull { it.second == pkg }?.first ?: pkg
                            vm.saveAppProfile(AppGestureProfile(pkg, label))
                        },
                        onEditProfile = { nav.navigate("profile/${it.packageName}") },
                        onDeleteProfile = { vm.deleteAppProfile(it) },
                        installedApps = apps
                    )
                }
            }
            composable("macros") {
                Box(Modifier.padding(WindowInsets.statusBars.asPaddingValues())) {
                    MacrosScreen(
                        macros = settings.macros,
                        onBack = { nav.popBackStack() },
                        onSave = { vm.saveMacro(it) },
                        onDelete = { vm.deleteMacro(it) }
                    )
                }
            }
            composable("profile/{pkg}", listOf(navArgument("pkg") { type = NavType.StringType })) { entry ->
                val pkg = entry.arguments?.getString("pkg") ?: return@composable
                val profile = profiles.firstOrNull { it.packageName == pkg } ?: return@composable
                Box(Modifier.padding(WindowInsets.statusBars.asPaddingValues())) {
                    ProfileDetailScreen(profile, onBack = { nav.popBackStack() }, onSave = { vm.saveAppProfile(it) }, nav = nav)
                }
            }
            // Profile-specific action picker
            composable(
                "profile_picker/{pkg}/{gesture}",
                listOf(
                    navArgument("pkg") { type = NavType.StringType },
                    navArgument("gesture") { type = NavType.StringType }
                )
            ) { entry ->
                val pkg     = entry.arguments?.getString("pkg")     ?: return@composable
                val gesture = GestureType.valueOf(entry.arguments?.getString("gesture") ?: return@composable)
                val profile = profiles.firstOrNull { it.packageName == pkg } ?: return@composable
                Box(Modifier.padding(WindowInsets.statusBars.asPaddingValues())) {
                    ActionPickerScreen(
                        gesture     = gesture,
                        selected    = profile.mappings.actionFor(gesture),
                        onBack      = { nav.popBackStack() },
                        onChooseApp = { nav.navigate("profile_apps/$pkg/${gesture.name}") },
                        onChooseDeepLink = { nav.navigate("profile_deeplink/$pkg/${gesture.name}") },
                        onChooseMacro = { nav.navigate("profile_macro_picker/$pkg/${gesture.name}") },
                        onActionSelected = {
                            vm.saveAppProfile(profile.withGestureAction(gesture, it))
                            nav.popBackStack()
                        }
                    )
                }
            }
            // Profile app-picker
            composable(
                "profile_apps/{pkg}/{gesture}",
                listOf(
                    navArgument("pkg")     { type = NavType.StringType },
                    navArgument("gesture") { type = NavType.StringType }
                )
            ) { entry ->
                val pkg     = entry.arguments?.getString("pkg")     ?: return@composable
                val gesture = GestureType.valueOf(entry.arguments?.getString("gesture") ?: return@composable)
                val profile = profiles.firstOrNull { it.packageName == pkg } ?: return@composable
                Box(Modifier.padding(WindowInsets.statusBars.asPaddingValues())) {
                    InstalledAppsScreen(gesture, onBack = { nav.popBackStack() }) { action ->
                        vm.saveAppProfile(profile.withGestureAction(gesture, action))
                        nav.popBackStack("profile/$pkg", inclusive = false)
                    }
                }
            }
            // Profile deep-link
            composable(
                "profile_deeplink/{pkg}/{gesture}",
                listOf(
                    navArgument("pkg")     { type = NavType.StringType },
                    navArgument("gesture") { type = NavType.StringType }
                )
            ) { entry ->
                val pkg     = entry.arguments?.getString("pkg")     ?: return@composable
                val gesture = GestureType.valueOf(entry.arguments?.getString("gesture") ?: return@composable)
                val profile = profiles.firstOrNull { it.packageName == pkg } ?: return@composable
                Box(Modifier.padding(WindowInsets.statusBars.asPaddingValues())) {
                    DeepLinkScreen(gesture, profile.mappings.actionFor(gesture), onBack = { nav.popBackStack() }) { action ->
                        vm.saveAppProfile(profile.withGestureAction(gesture, action))
                        nav.popBackStack("profile/$pkg", inclusive = false)
                    }
                }
            }
            composable(
                "profile_macro_picker/{pkg}/{gesture}",
                listOf(
                    navArgument("pkg")     { type = NavType.StringType },
                    navArgument("gesture") { type = NavType.StringType }
                )
            ) { entry ->
                val pkg     = entry.arguments?.getString("pkg")     ?: return@composable
                val gesture = GestureType.valueOf(entry.arguments?.getString("gesture") ?: return@composable)
                val profile = profiles.firstOrNull { it.packageName == pkg } ?: return@composable
                Box(Modifier.padding(WindowInsets.statusBars.asPaddingValues())) {
                    MacroPickerScreen(
                        macros = settings.macros,
                        onBack = { nav.popBackStack() },
                        onSelected = { macro ->
                            vm.saveAppProfile(profile.withGestureAction(gesture, com.example.notchtouch.domain.GestureAction(com.example.notchtouch.domain.ActionType.RunMacro, packageName = macro.id, label = macro.name)))
                            nav.popBackStack("profile/$pkg", inclusive = false)
                        }
                    )
                }
            }
            composable("picker/{gesture}", listOf(navArgument("gesture") { type = NavType.StringType })) { entry ->
                val gesture = GestureType.valueOf(entry.arguments?.getString("gesture") ?: return@composable)
                Box(Modifier.padding(WindowInsets.statusBars.asPaddingValues())) {
                    ActionPickerScreen(gesture, settings.mappings.actionFor(gesture),
                        onBack = { nav.popBackStack() },
                        onChooseApp = { nav.navigate("apps/${gesture.name}") },
                        onChooseDeepLink = { nav.navigate("deeplink/${gesture.name}") },
                        onChooseMacro = { nav.navigate("macro_picker/${gesture.name}") },
                        onActionSelected = { vm.assignAction(gesture, it); nav.popBackStack() }
                    )
                }
            }
            composable("macro_picker/{gesture}", listOf(navArgument("gesture") { type = NavType.StringType })) { entry ->
                val gesture = GestureType.valueOf(entry.arguments?.getString("gesture") ?: return@composable)
                Box(Modifier.padding(WindowInsets.statusBars.asPaddingValues())) {
                    MacroPickerScreen(
                        macros = settings.macros,
                        onBack = { nav.popBackStack() },
                        onSelected = { macro ->
                            vm.assignAction(gesture, GestureAction(ActionType.RunMacro, packageName = macro.id, label = macro.name))
                            nav.popBackStack("home", false)
                        }
                    )
                }
            }
            composable("apps/{gesture}", listOf(navArgument("gesture") { type = NavType.StringType })) { entry ->
                val gesture = GestureType.valueOf(entry.arguments?.getString("gesture") ?: return@composable)
                Box(Modifier.padding(WindowInsets.statusBars.asPaddingValues())) {
                    InstalledAppsScreen(gesture, onBack = { nav.popBackStack() }) {
                        vm.assignAction(gesture, it)
                        nav.popBackStack("home", false)
                    }
                }
            }
            composable("deeplink/{gesture}", listOf(navArgument("gesture") { type = NavType.StringType })) { entry ->
                val gesture = GestureType.valueOf(entry.arguments?.getString("gesture") ?: return@composable)
                Box(Modifier.padding(WindowInsets.statusBars.asPaddingValues())) {
                    DeepLinkScreen(gesture, settings.mappings.actionFor(gesture), onBack = { nav.popBackStack() }) {
                        vm.assignAction(gesture, it); nav.popBackStack("home", false)
                    }
                }
            }
        }
    }
}

// ── Home ──────────────────────────────────────────────────────────────────────
@Composable
private fun HomeScreen(
    settings: AppSettings,
    profiles: List<AppGestureProfile>,
    vm: TopGestureViewModel,
    nav: NavController
) {
    val ctx = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var refresh by remember { mutableStateOf(0) }
    val camLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refresh++ }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refresh++ }
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) refresh++ }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }
    val perms = remember(refresh) {
        Perms(ctx.canDrawOverlays(), ctx.isTopGestureAccessibilityEnabled(), ctx.hasCameraPermission(), ctx.hasNotifPermission())
    }
    val running by TopGestureOverlayService.isRunning.collectAsState()

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Header("Top Gesture", "Universal top-area gesture controller") }
        // Status
        item {
            CardSurface(Modifier.height(52.dp)) {
                Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusDot(running)
                    Spacer(Modifier.width(10.dp))
                    Text(if (running) "Overlay active" else "Overlay stopped", color = if (running) TextPrimary else TextMuted, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    if (settings.smart.gamingMode) {
                        Icon(Icons.Rounded.SportsEsports, null, tint = Accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Gaming", color = Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        // Preview
        item { GesturePreview(settings.area, onClick = { nav.navigate("area") }) }
        // Permissions
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PermissionRow("Overlay", "Draws the transparent top gesture area.", perms.overlay) { ctx.startActivity(ctx.overlaySettingsIntent()) }
                PermissionRow("Accessibility", "For Home, Back, Recents navigation.", perms.accessibility) { ctx.startActivity(accessibilitySettingsIntent()) }
                PermissionRow("Camera", "Required for flashlight toggle.", perms.camera) { camLauncher.launch(Manifest.permission.CAMERA) }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    PermissionRow("Notifications", "Required for overlay notification.", perms.notifs) { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                }
            }
        }
        // Start/Stop
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { if (!ctx.canDrawOverlays()) ctx.startActivity(ctx.overlaySettingsIntent()) else ctx.startOverlay() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (running) CardColor else Accent,
                        contentColor = if (running) TextPrimary else AppBackground
                    ),
                    shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f).height(52.dp)
                ) {
                    Text(if (running) "Running" else "Start", fontWeight = FontWeight.ExtraBold)
                }
                Button(
                    onClick = { ctx.stopOverlay() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (running) Danger else CardColor,
                        contentColor = if (running) Color.White else TextPrimary
                    ),
                    shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f).height(52.dp)
                ) {
                    Text("Stop", fontWeight = FontWeight.ExtraBold)
                }
            }
        }
        // Quick nav
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                QuickCard("Smart", Icons.Rounded.AutoAwesome, Modifier.weight(1f)) { nav.navigate("smart") }
                QuickCard("Profiles", Icons.Rounded.PhoneAndroid, Modifier.weight(1f)) { nav.navigate("profiles") }
                QuickCard("Area", Icons.Rounded.Tune, Modifier.weight(1f)) { nav.navigate("area") }
            }
        }
        // Gestures
        item { Text("Gestures", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold) }
        items(GestureType.entries) { g ->
            GestureRow(g, settings.mappings.configFor(g),
                onClick = { nav.navigate("picker/${g.name}") },
                onToggle = { vm.setGestureEnabled(g, it) }
            )
        }
        // Auto start + compliance
        item { ToggleRow("Auto-start on boot", "Start gesture overlay when device boots.", settings.autoStartOnBoot) { vm.setAutoStart(it) } }
        item { ComplianceCard() }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun QuickCard(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier, onClick: () -> Unit) {
    CardSurface(modifier.height(72.dp).clickable(onClick = onClick)) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, tint = Accent, modifier = Modifier.size(22.dp))
            Spacer(Modifier.height(4.dp))
            Text(label, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

// ── Action Picker ─────────────────────────────────────────────────────────────
@Composable
private fun ActionPickerScreen(gesture: GestureType, selected: GestureAction, onBack: () -> Unit,
    onChooseApp: () -> Unit, onChooseDeepLink: () -> Unit, onChooseMacro: () -> Unit, onActionSelected: (GestureAction) -> Unit) {
    val groups = ActionType.entries.groupBy { it.category }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { TopBar(gesture.label, onBack) }
        groups.forEach { (cat, actions) ->
            item { Text(cat.label, color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold) }
            items(actions) { action ->
                ActionRow(action, selected.type == action, if (selected.type == action) selected.label else null) {
                    when (action) {
                        ActionType.OpenAnyApp -> onChooseApp()
                        ActionType.OpenActivity -> onChooseDeepLink()
                        ActionType.RunMacro -> onChooseMacro()
                        else -> onActionSelected(GestureAction(action))
                    }
                }
            }
        }
    }
}

// ── Installed Apps ────────────────────────────────────────────────────────────
@Composable
private fun InstalledAppsScreen(gesture: GestureType, onBack: () -> Unit, onSelected: (GestureAction) -> Unit) {
    val ctx = LocalContext.current
    val all by produceState(emptyList<AppInfo>(), ctx) { value = withContext(Dispatchers.Default) { ctx.launcherAppInfos() } }
    var query by remember { mutableStateOf("") }
    val apps = remember(all, query) { if (query.isBlank()) all else all.filter { it.label.contains(query, true) } }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { TopBar("Open App", onBack) }
        item {
            CardSurface(Modifier.height(50.dp)) {
                Row(Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Search, null, tint = TextMuted, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    BasicTextField(query, { query = it }, singleLine = true,
                        textStyle = TextStyle(color = TextPrimary, fontSize = 14.sp),
                        cursorBrush = SolidColor(Accent), modifier = Modifier.weight(1f),
                        decorationBox = { i -> Box { if (query.isEmpty()) Text("Search…", color = TextMuted, fontSize = 14.sp); i() } })
                }
            }
        }
        items(apps, key = { it.pkg }) { app ->
            AppRow(app.label, app.pkg) { onSelected(GestureAction(ActionType.OpenAnyApp, app.pkg, app.label)) }
        }
    }
}

// ── Deep Link ─────────────────────────────────────────────────────────────────
@Composable
private fun DeepLinkScreen(gesture: GestureType, current: GestureAction, onBack: () -> Unit, onSave: (GestureAction) -> Unit) {
    var v by remember(current.deepLink) { mutableStateOf(current.deepLink.orEmpty()) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { TopBar("Deep Link", onBack) }
        item {
            CardSurface(Modifier.height(120.dp)) {
                Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("URI for ${gesture.label}", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    TextField(v, { v = it }, singleLine = true,
                        placeholder = { Text("app://screen or https://…") },
                        colors = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent, focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary, cursorColor = Accent),
                        modifier = Modifier.fillMaxWidth())
                }
            }
        }
        item {
            Button(onClick = { onSave(GestureAction(ActionType.OpenActivity, deepLink = v.trim(), label = v.trim().takeIf { it.isNotBlank() })) },
                enabled = v.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = AppBackground),
                shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text("Save", fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

// ── Per-App Profile Detail ────────────────────────────────────────────────────
@Composable
private fun ProfileDetailScreen(profile: AppGestureProfile, onBack: () -> Unit, onSave: (AppGestureProfile) -> Unit, nav: NavController) {
    var current by remember(profile) { mutableStateOf(profile) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { TopBar(current.appLabel, onBack) }
        item {
            ToggleRow(
                "Enable gestures for this app",
                "When OFF, all gestures are disabled in ${current.appLabel}.",
                current.enabled
            ) {
                current = current.copy(enabled = it)
                onSave(current)
            }
        }
        if (current.enabled) {
            item { Text("Tap a gesture to assign a custom action.", color = TextMuted, fontSize = 13.sp) }
            items(GestureType.entries) { g ->
                val cfg = current.mappings.configFor(g)
                GestureRow(
                    gesture = g,
                    config = cfg,
                    onClick = { nav.navigate("profile_picker/${current.packageName}/${g.name}") },
                    onToggle = { on ->
                        current = current.withGestureEnabled(g, on)
                        onSave(current)
                    }
                )
            }
        }
    }
}

private fun AppGestureProfile.withGestureEnabled(g: GestureType, on: Boolean): AppGestureProfile {
    val m = mappings
    val updated = when (g) {
        GestureType.SingleTap  -> m.copy(singleTap  = m.singleTap.copy(enabled = on))
        GestureType.DoubleTap  -> m.copy(doubleTap  = m.doubleTap.copy(enabled = on))
        GestureType.SwipeLeft  -> m.copy(swipeLeft  = m.swipeLeft.copy(enabled = on))
        GestureType.SwipeRight -> m.copy(swipeRight = m.swipeRight.copy(enabled = on))
        GestureType.LongPress  -> m.copy(longPress  = m.longPress.copy(enabled = on))
    }
    return copy(mappings = updated)
}

private fun AppGestureProfile.withGestureAction(g: GestureType, action: GestureAction): AppGestureProfile {
    val m = mappings
    val updated = when (g) {
        GestureType.SingleTap  -> m.copy(singleTap  = m.singleTap.copy(action = action))
        GestureType.DoubleTap  -> m.copy(doubleTap  = m.doubleTap.copy(action = action))
        GestureType.SwipeLeft  -> m.copy(swipeLeft  = m.swipeLeft.copy(action = action))
        GestureType.SwipeRight -> m.copy(swipeRight = m.swipeRight.copy(action = action))
        GestureType.LongPress  -> m.copy(longPress  = m.longPress.copy(action = action))
    }
    return copy(mappings = updated)
}

// ── Helpers ───────────────────────────────────────────────────────────────────
private data class Perms(val overlay: Boolean, val accessibility: Boolean, val camera: Boolean, val notifs: Boolean)
private data class AppInfo(val label: String, val pkg: String)

private fun Context.hasNotifPermission() =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

private fun Context.startOverlay() {
    val i = Intent(this, TopGestureOverlayService::class.java)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(i) else startService(i)
}

private fun Context.stopOverlay() {
    startService(Intent(this, TopGestureOverlayService::class.java).setAction(TopGestureOverlayService.ACTION_STOP))
}

private fun Context.launcherApps(): List<Pair<String, String>> = launcherAppInfos().map { it.label to it.pkg }

private fun Context.launcherAppInfos(): List<AppInfo> {
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val list = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
        packageManager.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
    else @Suppress("DEPRECATION") packageManager.queryIntentActivities(intent, 0)
    return list.mapNotNull { it.toAppInfo(packageManager) }.distinctBy { it.pkg }.sortedBy { it.label.lowercase() }
}

private fun ResolveInfo.toAppInfo(pm: PackageManager): AppInfo? {
    val ai = activityInfo ?: return null
    return AppInfo(loadLabel(pm)?.toString()?.takeIf { it.isNotBlank() } ?: ai.packageName, ai.packageName)
}

// ── Macros Screen ─────────────────────────────────────────────────────────────
@Composable
private fun MacrosScreen(
    macros: List<com.example.notchtouch.domain.GestureMacro>,
    onBack: () -> Unit,
    onSave: (com.example.notchtouch.domain.GestureMacro) -> Unit,
    onDelete: (String) -> Unit
) {
    var editingMacro by remember { mutableStateOf<com.example.notchtouch.domain.GestureMacro?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    if (editingMacro != null) {
        MacroEditorScreen(
            macro = editingMacro!!,
            onBack = { editingMacro = null },
            onSave = { onSave(it); editingMacro = null }
        )
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            com.example.notchtouch.ui.components.TopBar("Gesture Macros", onBack) {
                IconButton(onClick = { showCreateDialog = true }) {
                    Icon(Icons.Rounded.Add, "Add macro",
                        tint = com.example.notchtouch.ui.components.Accent)
                }
            }
        }
        item {
            com.example.notchtouch.ui.components.CardSurface(modifier = Modifier.wrapContentHeight()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.AutoAwesome, null,
                        tint = com.example.notchtouch.ui.components.Accent, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "Chain multiple actions on one gesture. Assign a macro via gesture → Run Macro.",
                        color = com.example.notchtouch.ui.components.TextMuted,
                        fontSize = 13.sp, lineHeight = 18.sp
                    )
                }
            }
        }
        if (macros.isEmpty()) {
            item {
                com.example.notchtouch.ui.components.CardSurface(modifier = Modifier.height(100.dp)) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Rounded.AutoAwesome, null,
                                tint = com.example.notchtouch.ui.components.TextMuted,
                                modifier = Modifier.size(28.dp))
                            Spacer(Modifier.height(8.dp))
                            Text("No macros yet — tap + to create one.",
                                color = com.example.notchtouch.ui.components.TextMuted, fontSize = 14.sp)
                        }
                    }
                }
            }
        }
        items(macros, key = { it.id }) { macro ->
            com.example.notchtouch.ui.components.CardSurface(
                modifier = Modifier.wrapContentHeight().clickable { editingMacro = macro }
            ) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(48.dp)
                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                            .background(androidx.compose.ui.graphics.Brush.linearGradient(
                                listOf(Color(0xFF1A1424), Color(0xFF0D1018)))),
                        contentAlignment = Alignment.Center
                    ) { Text(macro.icon, fontSize = 22.sp) }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(macro.name, color = com.example.notchtouch.ui.components.TextPrimary,
                            fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        val preview = macro.steps.take(2)
                            .joinToString(" → ") { s ->
                                runCatching { ActionType.valueOf(s.actionTypeName).title }.getOrDefault("?")
                            } + if (macro.steps.size > 2) " …" else ""
                        Text("${macro.steps.size} step(s): $preview",
                            color = com.example.notchtouch.ui.components.Accent,
                            fontSize = 12.sp, maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = { editingMacro = macro }) {
                        Icon(Icons.Rounded.Edit, "Edit",
                            tint = com.example.notchtouch.ui.components.TextMuted)
                    }
                    IconButton(onClick = { onDelete(macro.id) }) {
                        Icon(Icons.Rounded.Delete, "Delete",
                            tint = com.example.notchtouch.ui.components.Danger)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showCreateDialog) {
        MacroNameDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = { name, icon ->
                showCreateDialog = false
                val newMacro = com.example.notchtouch.domain.GestureMacro(
                    id = java.util.UUID.randomUUID().toString(),
                    name = name, icon = icon
                )
                onSave(newMacro)
                editingMacro = newMacro
            }
        )
    }
}

@Composable
private fun MacroNameDialog(onDismiss: () -> Unit, onCreate: (String, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var icon by remember { mutableStateOf("⚡") }
    val emojis = listOf("⚡", "🔥", "🚀", "🎯", "🎵", "📸", "💡", "🔒", "🌙", "⚙️", "🔔", "🏠")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = com.example.notchtouch.ui.components.CardColor,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
        title = {
            Text("New Macro", color = com.example.notchtouch.ui.components.TextPrimary,
                fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Choose an icon",
                    color = com.example.notchtouch.ui.components.TextMuted, fontSize = 13.sp)
                androidx.compose.foundation.lazy.LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(emojis) { e ->
                        Box(
                            Modifier.size(40.dp)
                                .clip(androidx.compose.foundation.shape.CircleShape)
                                .background(
                                    if (e == icon) com.example.notchtouch.ui.components.Accent
                                    else com.example.notchtouch.ui.components.StrokeColor
                                )
                                .clickable { icon = e },
                            contentAlignment = Alignment.Center
                        ) { Text(e, fontSize = 18.sp) }
                    }
                }
                OutlinedTextField(
                    value = name, onValueChange = { name = it },
                    label = { Text("Macro name",
                        color = com.example.notchtouch.ui.components.TextMuted) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = com.example.notchtouch.ui.components.Accent,
                        unfocusedBorderColor = com.example.notchtouch.ui.components.StrokeColor,
                        focusedTextColor = com.example.notchtouch.ui.components.TextPrimary,
                        unfocusedTextColor = com.example.notchtouch.ui.components.TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (name.isNotBlank()) onCreate(name.trim(), icon) },
                enabled = name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = com.example.notchtouch.ui.components.Accent,
                    contentColor = com.example.notchtouch.ui.components.AppBackground
                ),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp)
            ) { Text("Create", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = com.example.notchtouch.ui.components.TextMuted)
            }
        }
    )
}

// ── Macro Editor Screen ────────────────────────────────────────────────────────
@Composable
private fun MacroEditorScreen(
    macro: com.example.notchtouch.domain.GestureMacro,
    onBack: () -> Unit,
    onSave: (com.example.notchtouch.domain.GestureMacro) -> Unit
) {
    var steps by remember(macro.id) { mutableStateOf(macro.steps) }
    var showStepPicker by remember { mutableStateOf(false) }

    val actionGroups = ActionType.entries
        .filter { it != ActionType.RunMacro && it != ActionType.None }
        .groupBy { it.category }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back",
                    tint = com.example.notchtouch.ui.components.TextPrimary)
            }
            Text("${macro.icon}  ${macro.name}",
                color = com.example.notchtouch.ui.components.TextPrimary,
                fontSize = 20.sp, fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.weight(1f))
            Button(
                onClick = { onSave(macro.copy(steps = steps)) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = com.example.notchtouch.ui.components.Accent,
                    contentColor = com.example.notchtouch.ui.components.AppBackground
                ),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
                modifier = Modifier.padding(end = 8.dp)
            ) { Text("Save", fontWeight = FontWeight.ExtraBold) }
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                com.example.notchtouch.ui.components.CardSurface(Modifier.wrapContentHeight()) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Info, null,
                            tint = com.example.notchtouch.ui.components.Accent,
                            modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Steps run in order. Set a delay after each one.",
                            color = com.example.notchtouch.ui.components.TextMuted, fontSize = 13.sp)
                    }
                }
            }

            if (steps.isEmpty()) {
                item {
                    com.example.notchtouch.ui.components.CardSurface(Modifier.height(80.dp)) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("No steps yet — tap Add Step below",
                                color = com.example.notchtouch.ui.components.TextMuted, fontSize = 14.sp)
                        }
                    }
                }
            }

            itemsIndexed(steps) { idx, step ->
                val actionTitle = runCatching {
                    ActionType.valueOf(step.actionTypeName).title
                }.getOrDefault("Unknown")
                com.example.notchtouch.ui.components.CardSurface(Modifier.wrapContentHeight()) {
                    Column(Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(32.dp)
                                    .clip(androidx.compose.foundation.shape.CircleShape)
                                    .background(com.example.notchtouch.ui.components.Accent),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("${idx + 1}",
                                    color = com.example.notchtouch.ui.components.AppBackground,
                                    fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(actionTitle,
                                color = com.example.notchtouch.ui.components.TextPrimary,
                                fontSize = 15.sp, fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f))
                            IconButton(onClick = {
                                steps = steps.toMutableList().also { it.removeAt(idx) }
                            }) {
                                Icon(Icons.Rounded.Delete, "Remove",
                                    tint = com.example.notchtouch.ui.components.Danger,
                                    modifier = Modifier.size(20.dp))
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Timer, null,
                                tint = com.example.notchtouch.ui.components.TextMuted,
                                modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Delay after: ${step.delayAfterMs} ms",
                                color = com.example.notchtouch.ui.components.TextMuted,
                                fontSize = 12.sp, modifier = Modifier.weight(1f))
                        }
                        Slider(
                            value = step.delayAfterMs.toFloat(),
                            onValueChange = { v ->
                                steps = steps.toMutableList().also {
                                    it[idx] = step.copy(delayAfterMs = v.toInt())
                                }
                            },
                            valueRange = 0f..3000f,
                            steps = 29,
                            colors = SliderDefaults.colors(
                                thumbColor = com.example.notchtouch.ui.components.Accent,
                                activeTrackColor = com.example.notchtouch.ui.components.Accent,
                                inactiveTrackColor = com.example.notchtouch.ui.components.StrokeColor
                            )
                        )
                    }
                }
            }

            item {
                Button(
                    onClick = { showStepPicker = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = com.example.notchtouch.ui.components.StrokeColor,
                        contentColor = com.example.notchtouch.ui.components.TextPrimary
                    ),
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) {
                    Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add Step", fontWeight = FontWeight.Bold)
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    if (showStepPicker) {
        AlertDialog(
            onDismissRequest = { showStepPicker = false },
            containerColor = com.example.notchtouch.ui.components.CardColor,
            shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
            title = {
                Text("Add Step",
                    color = com.example.notchtouch.ui.components.TextPrimary,
                    fontWeight = FontWeight.ExtraBold)
            },
            text = {
                LazyColumn(
                    modifier = Modifier.height(380.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    actionGroups.forEach { (cat, actions) ->
                        item {
                            Text(cat.label,
                                color = com.example.notchtouch.ui.components.Accent,
                                fontSize = 12.sp, fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(top = 8.dp, bottom = 2.dp))
                        }
                        items(actions) { actionType ->
                            com.example.notchtouch.ui.components.CardSurface(
                                modifier = Modifier.height(52.dp).clickable {
                                    steps = steps + com.example.notchtouch.domain.MacroStep(
                                        actionTypeName = actionType.name, delayAfterMs = 500
                                    )
                                    showStepPicker = false
                                }
                            ) {
                                Row(
                                    Modifier.fillMaxSize().padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(actionType.icon(), null,
                                        tint = com.example.notchtouch.ui.components.TextPrimary,
                                        modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Text(actionType.title,
                                        color = com.example.notchtouch.ui.components.TextPrimary,
                                        fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showStepPicker = false }) {
                    Text("Cancel",
                        color = com.example.notchtouch.ui.components.TextMuted)
                }
            }
        )
    }
}

@Composable
private fun MacroPickerScreen(
    macros: List<com.example.notchtouch.domain.GestureMacro>,
    onBack: () -> Unit,
    onSelected: (com.example.notchtouch.domain.GestureMacro) -> Unit
) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { TopBar("Select Macro", onBack) }
        if (macros.isEmpty()) {
            item {
                CardSurface(Modifier.height(100.dp)) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No macros created yet.", color = TextMuted, fontSize = 14.sp)
                    }
                }
            }
        }
        items(macros) { macro ->
            CardSurface(Modifier.height(72.dp).clickable { onSelected(macro) }) {
                Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Brush.linearGradient(listOf(Color(0xFF1A1424), Color(0xFF0D1018)))),
                        contentAlignment = Alignment.Center
                    ) { Text(macro.icon, fontSize = 18.sp) }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(macro.name, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text("${macro.steps.size} steps", color = Accent, fontSize = 12.sp)
                    }
                    Icon(Icons.Rounded.ChevronRight, null, tint = TextMuted)
                }
            }
        }
    }
}
