# Top Gesture Controller

Top Gesture Controller is a free Android app that creates a transparent, gesture-sensitive area at the top of the screen. It works with centered notches, punch-hole cutouts, and no-notch phones by falling back to a virtual top area.

## Architecture

- Kotlin, Jetpack Compose, Navigation Compose
- MVVM with a clean domain/data/engine split
- Hilt dependency injection
- StateFlow for UI state
- DataStore for gesture mappings and overlay configuration
- Foreground overlay service using `SYSTEM_ALERT_WINDOW`
- AccessibilityService bridge for user-enabled navigation actions

## Core Modules

- `domain`: gesture/action models and repository contract
- `data`: DataStore-backed settings repository
- `overlay`: foreground overlay service and universal top-area resolver
- `engine`: gesture detector and action executor
- `accessibility`: accessibility service and global-action bridge
- `ui`: Compose screens for permissions, preview, area tuning, gesture settings, app picking, and deep-link actions

## Setup

1. Open the project in Android Studio.
2. Sync Gradle and build the debug variant.
3. Install on a physical Android device.
4. Grant overlay permission from the app.
5. Enable the accessibility service only if you want Home, Back, Recents, Notifications, Quick Settings, or Screenshot actions.
6. Grant Camera permission only if you assign Toggle Flashlight.
7. On Android 13+, grant Notifications so the foreground overlay service can show its active indicator.
8. Tap Start in the app to activate the transparent top gesture area.

## User Configuration

The app supports Single Tap, Double Tap, Swipe Left, and Swipe Right. Each gesture can be mapped to system actions, device controls, screen utilities, installed apps, or a custom URI/deep link.

The Gesture Area screen lets users enable or disable the area, resize width and height, move it left or right, tune sensitivity, and toggle haptic or visual feedback.

## Play Store Compliance Notes

Accessibility is used only after explicit user consent for gesture-based navigation actions. The app does not read screen content and does not use accessibility for hidden automation, analytics, or ad behavior.

Restricted toggles such as Wi-Fi and mobile data are intentionally not implemented. For restricted system areas, the app opens the appropriate settings or panel instead of using private APIs.

## Product Differentiators

- Universal cutout strategy: real DisplayCutout when available, expanded punch-hole area, and centered virtual area fallback.
- Direct manipulation preview for width, height, offset, sensitivity, haptics, and feedback.
- Any gesture can trigger any supported action.
- Lazy installed-app loading for lower startup cost.
- Transparent overlay only captures the configured top area, keeping the rest of the screen pass-through.

