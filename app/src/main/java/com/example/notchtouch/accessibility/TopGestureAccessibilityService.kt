package com.example.notchtouch.accessibility

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent

class TopGestureAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        AccessibilityActionBridge.attach(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Track foreground app changes for per-app profile switching
        if (event == null) return
        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                val pkg = event.packageName?.toString() ?: return
                // Ignore system UI and our own app
                if (pkg != "com.android.systemui" && pkg != "com.example.notchtouch") {
                    AccessibilityActionBridge.updateForeground(pkg)
                }
            }
        }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        AccessibilityActionBridge.detach(this)
        super.onDestroy()
    }
}
