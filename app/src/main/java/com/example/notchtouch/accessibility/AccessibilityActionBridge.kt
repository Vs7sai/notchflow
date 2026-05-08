package com.example.notchtouch.accessibility

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import java.lang.ref.WeakReference

object AccessibilityActionBridge {
    private var serviceRef: WeakReference<AccessibilityService>? = null

    /** Package name of the app currently in the foreground */
    @Volatile
    var foregroundPackage: String = ""
        private set

    fun attach(service: AccessibilityService) {
        serviceRef = WeakReference(service)
    }

    fun detach(service: AccessibilityService) {
        if (serviceRef?.get() == service) serviceRef = null
    }

    fun perform(action: Int): Boolean =
        serviceRef?.get()?.performGlobalAction(action) == true

    /** Called by the AccessibilityService when the foreground app changes */
    fun updateForeground(packageName: String) {
        if (packageName.isNotBlank()) foregroundPackage = packageName
    }
}
