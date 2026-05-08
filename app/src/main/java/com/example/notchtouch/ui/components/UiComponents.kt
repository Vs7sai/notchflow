package com.example.notchtouch.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.notchtouch.domain.ActionType
import com.example.notchtouch.domain.GestureAction
import com.example.notchtouch.domain.GestureAreaConfig
import com.example.notchtouch.domain.GestureConfig
import com.example.notchtouch.domain.GestureType

// ─── Design tokens ───────────────────────────────────────────────────────────
val AppBackground = Color(0xFF080A0D)
val CardColor     = Color(0xFF131720)
val StrokeColor   = Color(0xFF232A34)
val IconTile      = Color(0xFF1E1830)
val Accent        = Color(0xFFD8B46A)
val AccentDim     = Color(0xFF8B7540)
val Success       = Color(0xFF4ADE80)
val Danger        = Color(0xFFFF6B6B)
val TextPrimary   = Color(0xFFF4F0E8)
val TextMuted     = Color(0xFFA49D91)
val GradStart     = Color(0xFF1A1424)
val GradEnd       = Color(0xFF0D1018)

// ─── Card ────────────────────────────────────────────────────────────────────
@Composable
fun CardSurface(
    modifier: Modifier = Modifier,
    color: Color = CardColor,
    borderColor: Color = StrokeColor,
    content: @Composable () -> Unit
) = Box(
    modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .background(color)
        .border(BorderStroke(1.dp, borderColor), RoundedCornerShape(14.dp))
) { content() }

// ─── Header ──────────────────────────────────────────────────────────────────
@Composable
fun Header(title: String, subtitle: String) {
    Column {
        Text(title, color = TextPrimary, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold,
            lineHeight = 34.sp, letterSpacing = (-0.5).sp)
        Spacer(Modifier.height(4.dp))
        Text(subtitle, color = TextMuted, fontSize = 14.sp, fontWeight = FontWeight.Medium, lineHeight = 20.sp)
    }
}

// ─── TopBar ───────────────────────────────────────────────────────────────────
@Composable
fun TopBar(title: String, onBack: () -> Unit, action: (@Composable () -> Unit)? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = TextPrimary)
        }
        Spacer(Modifier.width(4.dp))
        Text(title, color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.3).sp, modifier = Modifier.weight(1f))
        action?.invoke()
    }
}

// ─── Icon bubble ─────────────────────────────────────────────────────────────
@Composable
fun IconBubble(icon: ImageVector, tint: Color = Accent, size: Int = 50) {
    Box(
        Modifier.size(size.dp).clip(RoundedCornerShape(12.dp))
            .background(Brush.linearGradient(listOf(GradStart, GradEnd))),
        contentAlignment = Alignment.Center
    ) { Icon(icon, null, tint = tint, modifier = Modifier.size((size * 0.52f).dp)) }
}

// ─── Pulsing status dot ───────────────────────────────────────────────────────
@Composable
fun StatusDot(active: Boolean) {
    val inf = rememberInfiniteTransition(label = "pulse")
    val alpha by inf.animateFloat(0.35f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "a")
    Box(Modifier.size(11.dp).clip(CircleShape)
        .background(if (active) Success.copy(alpha = alpha) else Color(0xFF444444)))
}

// ─── Permission row ───────────────────────────────────────────────────────────
@Composable
fun PermissionRow(title: String, subtitle: String, granted: Boolean, onClick: () -> Unit) {
    val bg by animateColorAsState(if (granted) Accent else CardColor, label = "perm")
    CardSurface(Modifier.height(72.dp).clickable(onClick = onClick), color = bg) {
        Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (granted) Icons.Rounded.Check else Icons.Rounded.Security, null,
                tint = if (granted) AppBackground else Accent, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = if (granted) AppBackground else TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(subtitle, color = if (granted) Color(0xFF302810) else TextMuted,
                    fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

// ─── Gesture row (with enable switch) ────────────────────────────────────────
@Composable
fun GestureRow(
    gesture: GestureType,
    config: GestureConfig,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit
) {
    CardSurface(Modifier.height(86.dp).clickable(onClick = onClick)) {
        Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBubble(gesture.icon(), tint = if (config.enabled) Accent else TextMuted)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(gesture.label, color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text(
                    if (config.enabled) config.action.displayTitle else "Disabled",
                    color = if (config.enabled) Accent else TextMuted,
                    fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            Switch(
                checked = config.enabled, onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(checkedTrackColor = Accent, checkedThumbColor = AppBackground),
                modifier = Modifier.padding(start = 8.dp)
            )
        }
    }
}

// ─── Action row ───────────────────────────────────────────────────────────────
@Composable
fun ActionRow(action: ActionType, selected: Boolean, selectedLabel: String?, onClick: () -> Unit) {
    CardSurface(Modifier.height(72.dp).clickable(onClick = onClick),
        borderColor = if (selected) Accent else StrokeColor) {
        Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(action.icon(), null, tint = if (selected) Accent else TextPrimary, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(action.title, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (!selectedLabel.isNullOrBlank())
                    Text(selectedLabel, color = TextMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (selected) Icon(Icons.Rounded.Check, null, tint = Accent, modifier = Modifier.size(20.dp))
        }
    }
}

// ─── Toggle row ───────────────────────────────────────────────────────────────
@Composable
fun ToggleRow(title: String, subtitle: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    CardSurface(Modifier.height(82.dp)) {
        Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(subtitle, color = TextMuted, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Switch(checked = checked, onCheckedChange = onChecked,
                colors = SwitchDefaults.colors(checkedTrackColor = Accent, checkedThumbColor = AppBackground))
        }
    }
}

// ─── Slider row ───────────────────────────────────────────────────────────────
@Composable
fun SliderRow(title: String, value: String, sliderValue: Float,
              range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    CardSurface(Modifier.height(104.dp)) {
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 10.dp)) {
            Row {
                Text(title, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text(value, color = Accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            Slider(value = sliderValue, onValueChange = onChange, valueRange = range,
                colors = SliderDefaults.colors(thumbColor = Accent, activeTrackColor = Accent, inactiveTrackColor = StrokeColor))
        }
    }
}

// ─── Gesture preview ─────────────────────────────────────────────────────────
@Composable
fun GesturePreview(config: GestureAreaConfig, onClick: () -> Unit) {
    CardSurface(Modifier.height(164.dp).clickable(onClick = onClick)) {
        Column(Modifier.fillMaxSize().padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Smartphone, null, tint = Accent, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Live preview", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(12.dp))
            Canvas(Modifier.fillMaxWidth().height(86.dp)) {
                val pw = size.width
                drawRoundRect(Color(0xFF0D1014), Offset(0f, 8f), Size(pw, size.height - 8f), CornerRadius(28f))
                val aw = (config.widthDp / 360f).coerceIn(0.18f, 0.92f) * pw
                val x = (pw - aw) / 2f + (config.horizontalOffsetDp / 180f) * pw * 0.35f
                val ah = (config.heightDp / 96f).coerceIn(0.22f, 0.88f) * (size.height - 16f)
                drawRoundRect(
                    Brush.horizontalGradient(listOf(Accent, AccentDim)),
                    Offset(x.coerceIn(0f, pw - aw), 8f),
                    Size(aw, ah),
                    CornerRadius(config.cornerRadiusDp.toFloat() * 2),
                    alpha = if (config.enabled) 1f else 0.3f
                )
            }
        }
    }
}

// ─── App row ─────────────────────────────────────────────────────────────────
@Composable
fun AppRow(label: String, packageName: String, trailing: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
    CardSurface(Modifier.height(72.dp).clickable(onClick = onClick)) {
        Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Apps, null, tint = Accent, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(label, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(packageName, color = TextMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            trailing?.invoke()
        }
    }
}

// ─── Compliance card ─────────────────────────────────────────────────────────
@Composable
fun ComplianceCard() {
    CardSurface(Modifier.height(104.dp), borderColor = Color(0xFF3A3020)) {
        Row(Modifier.fillMaxSize().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Security, null, tint = Accent, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(12.dp))
            Text(
                "Accessibility is used only after your consent — for Home, Back, Recents, notifications, and quick settings. No data is read or collected.",
                color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp
            )
        }
    }
}

// ─── Icon helpers ─────────────────────────────────────────────────────────────
fun GestureType.icon(): ImageVector = when (this) {
    GestureType.SingleTap  -> Icons.Rounded.TouchApp
    GestureType.DoubleTap  -> Icons.Rounded.AdsClick
    GestureType.SwipeLeft  -> Icons.Rounded.SwipeLeft
    GestureType.SwipeRight -> Icons.Rounded.SwipeRight
    GestureType.LongPress  -> Icons.Rounded.PanTool
}

fun ActionType.icon(): ImageVector = when (this) {
    ActionType.Home                -> Icons.Rounded.Home
    ActionType.Back                -> Icons.AutoMirrored.Rounded.ArrowBack
    ActionType.RecentApps,
    ActionType.RecentlyUsedApps   -> Icons.Rounded.CopyAll
    ActionType.Notifications       -> Icons.Rounded.Notifications
    ActionType.QuickSettings       -> Icons.Rounded.Settings
    ActionType.LockScreen          -> Icons.Rounded.Lock
    ActionType.SplitScreen         -> Icons.Rounded.ViewStream
    ActionType.OpenCamera          -> Icons.Rounded.CameraAlt
    ActionType.ToggleFlashlight    -> Icons.Rounded.FlashlightOn
    ActionType.VolumeUp,
    ActionType.VolumeDown          -> Icons.AutoMirrored.Rounded.VolumeUp
    ActionType.Mute                -> Icons.Rounded.VolumeOff
    ActionType.BrightnessPanel     -> Icons.Rounded.BrightnessHigh
    ActionType.RotationToggle      -> Icons.Rounded.ScreenRotation
    ActionType.MediaPlayPause      -> Icons.Rounded.PlayArrow
    ActionType.MediaNext           -> Icons.Rounded.SkipNext
    ActionType.MediaPrevious       -> Icons.Rounded.SkipPrevious
    ActionType.Screenshot          -> Icons.Rounded.Screenshot
    ActionType.ScreenRecording     -> Icons.Rounded.Videocam
    ActionType.OpenAnyApp,
    ActionType.OpenActivity,
    ActionType.RecentlyUsedApps   -> Icons.Rounded.Apps
    ActionType.Calculator          -> Icons.Rounded.Calculate
    ActionType.Assistant           -> Icons.Rounded.Mic
    ActionType.FavoriteWebsite     -> Icons.Rounded.Language
    ActionType.RunMacro            -> Icons.Rounded.AutoAwesome
    ActionType.None                -> Icons.Rounded.Close
}

// ─── Color picker row ────────────────────────────────────────────────────────
@Composable
fun ColorRow(title: String, selectedColor: Int, onColorSelected: (Int) -> Unit) {
    val colors = listOf(
        0x00000000 to "None",
        0xFF000000.toInt() to "Black",
        0xFFFFFFFF.toInt() to "White",
        0xFFD8B46A.toInt() to "Gold",
        0xFFFF5252.toInt() to "Red",
        0xFF69F0AE.toInt() to "Green",
        0xFF40C4FF.toInt() to "Blue",
        0xFFFF4081.toInt() to "Pink"
    )
    CardSurface(Modifier.height(72.dp)) {
        Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                colors.forEach { (color, _) ->
                    Box(
                        Modifier
                            .size(24.dp)
                            .clip(androidx.compose.foundation.shape.CircleShape)
                            .background(androidx.compose.ui.graphics.Color(color))
                            .clickable { onColorSelected(color) }
                            .then(if (selectedColor == color) 
                                Modifier.border(2.dp, TextPrimary, androidx.compose.foundation.shape.CircleShape) 
                                else Modifier)
                    )
                }
            }
        }
    }
}

// ─── Shape picker row ────────────────────────────────────────────────────────
@Composable
fun ShapeRow(title: String, selectedShape: com.example.notchtouch.domain.GestureAreaShape, onShapeSelected: (com.example.notchtouch.domain.GestureAreaShape) -> Unit) {
    CardSurface(Modifier.height(72.dp)) {
        Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                com.example.notchtouch.domain.GestureAreaShape.entries.forEach { shape ->
                    val selected = selectedShape == shape
                    Box(
                        Modifier
                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                            .background(if (selected) Accent else CardColor)
                            .border(1.dp, if (selected) Accent else StrokeColor, androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                            .clickable { onShapeSelected(shape) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(shape.name, color = if (selected) AppBackground else TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
