package com.example.notchtouch.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.notchtouch.core.accessibilitySettingsIntent
import com.example.notchtouch.core.canDrawOverlays
import com.example.notchtouch.core.isTopGestureAccessibilityEnabled
import com.example.notchtouch.core.overlaySettingsIntent
import com.example.notchtouch.ui.components.Accent
import com.example.notchtouch.ui.components.AppBackground
import com.example.notchtouch.ui.components.CardColor
import com.example.notchtouch.ui.components.TextMuted
import com.example.notchtouch.ui.components.TextPrimary

private data class OnboardingPage(
    val icon: ImageVector,
    val title: String,
    val body: String,
    val buttonLabel: String,
    val needsPermission: Boolean = false
)

@Composable
fun OnboardingScreen(onComplete: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var refresh by remember { mutableStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) refresh++ }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    val pages = listOf(
        OnboardingPage(Icons.Rounded.Gesture, "Top Gesture Controller",
            "Transform the top of your screen into a smart gesture zone.\nWorks on every Android device — notch, punch-hole, or flat.", "Get Started"),
        OnboardingPage(Icons.Rounded.Layers, "Overlay Permission",
            "We draw a tiny, transparent touch area at the top of your screen.\nOnly that area captures gestures — everything else passes through.", "Grant Overlay", needsPermission = true),
        OnboardingPage(Icons.Rounded.Security, "Accessibility Service",
            "Required only for navigation gestures (Home, Back, Recents).\nWe never read, collect, or share any data.", "Grant Accessibility", needsPermission = true),
        OnboardingPage(Icons.Rounded.RocketLaunch, "You're All Set!",
            "Tap below to finish setup.\nYou can customise every gesture from the main screen.", "Let's Go!")
    )

    var step by remember { mutableIntStateOf(0) }
    val overlayOk = remember(refresh) { context.canDrawOverlays() }
    val accessibilityOk = remember(refresh) { context.isTopGestureAccessibilityEnabled() }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refresh++ }

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF0E0A16), AppBackground)))
    ) {
        AnimatedContent(
            targetState = step,
            transitionSpec = {
                (slideInHorizontally { it } + fadeIn()) togetherWith (slideOutHorizontally { -it } + fadeOut())
            },
            label = "onboarding"
        ) { currentStep ->
            val page = pages[currentStep]
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                PulsingIcon(page.icon)
                Spacer(Modifier.height(36.dp))
                Text(page.title, color = TextPrimary, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center, letterSpacing = (-0.3).sp)
                Spacer(Modifier.height(14.dp))
                Text(page.body, color = TextMuted, fontSize = 15.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, lineHeight = 22.sp)
                Spacer(Modifier.height(40.dp))

                val isGranted = when (currentStep) {
                    1 -> overlayOk
                    2 -> accessibilityOk
                    else -> false
                }

                if (page.needsPermission && isGranted) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Check, null, tint = Accent, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Granted", color = Accent, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(16.dp))
                }

                Button(
                    onClick = {
                        when (currentStep) {
                            0 -> step = 1
                            1 -> {
                                if (overlayOk) step = 2
                                else context.startActivity(context.overlaySettingsIntent())
                            }
                            2 -> {
                                if (accessibilityOk) step = 3
                                else context.startActivity(accessibilitySettingsIntent())
                            }
                            3 -> {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                                onComplete()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = AppBackground),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                ) {
                    Text(
                        if (page.needsPermission && isGranted) "Continue" else page.buttonLabel,
                        fontWeight = FontWeight.ExtraBold, fontSize = 16.sp
                    )
                }

                if (currentStep > 0 && !(page.needsPermission && isGranted)) {
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { step = (step + 1).coerceAtMost(pages.lastIndex) },
                        colors = ButtonDefaults.buttonColors(containerColor = CardColor, contentColor = TextMuted),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text("Skip", fontWeight = FontWeight.SemiBold) }
                }
            }
        }

        // Step indicator dots
        Row(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 48.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            pages.indices.forEach { i ->
                Box(
                    Modifier
                        .size(if (i == step) 10.dp else 7.dp)
                        .clip(CircleShape)
                        .background(if (i == step) Accent else TextMuted.copy(alpha = 0.4f))
                )
            }
        }
    }
}

@Composable
private fun PulsingIcon(icon: ImageVector) {
    val inf = rememberInfiniteTransition(label = "iconPulse")
    val scale by inf.animateFloat(1f, 1.08f, infiniteRepeatable(tween(1200), RepeatMode.Reverse), label = "s")
    Box(
        Modifier
            .size(100.dp)
            .scale(scale)
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF2A1F3C), Color(0xFF151020)))),
        contentAlignment = Alignment.Center
    ) { Icon(icon, null, tint = Accent, modifier = Modifier.size(48.dp)) }
}
