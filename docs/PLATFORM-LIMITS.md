# Platform limits — what a third-party shade can and cannot do

This document records, per feature, what Android actually permits and what Power
Shade does instead when a switch cannot be flipped. It exists because "it doesn't
work on my phone" is usually a platform rule, not a bug.

## Status bar

| Goal | Reality | Implementation |
| --- | --- | --- |
| Draw a custom status bar | Allowed with `TYPE_ACCESSIBILITY_OVERLAY` | `ShadeWindowManager.addStatusBar()` |
| Hide the *system* status bar | Only a privileged/system app may. The historical `setOverscan` trick is blocked from Android 8+ for normal apps | `OverscanController` attempts it, reports failure, and the custom bar is drawn over the (usually transparent) system one |
| Change status-bar icon tint globally | Not possible for other apps | Our bar has its own colours; the system bar is untouched |

## Quick settings toggles

| Tile | API 24–27 | API 28–29 | API 30+ |
| --- | --- | --- | --- |
| Wi-Fi | `setWifiEnabled` works | `setWifiEnabled` returns false for non-system apps | Same; tile opens Wi-Fi Settings |
| Bluetooth | `enable()` / `disable()` | Works | **No-op for non-system apps since Android 13**; opens Bluetooth Settings |
| Mobile data | Reflective `setDataEnabled` | Blocked (API 28) | Opens data settings |
| Airplane mode | `Settings.Global.AIRPLANE_MODE_ON` + broadcast, with `WRITE_SECURE_SETTINGS` | Same | Almost always refused; opens airplane settings |
| DND | Needs notification-policy access | Same | Works when granted, otherwise the access screen |
| Auto-rotate | `Settings.System.ACCELEROMETER_ROTATION` + `WRITE_SETTINGS` | Works with grant | Works with grant |
| Battery saver | `Settings.Global.low_power` with `WRITE_SETTINGS` | Works with grant | Works with grant; falls back to battery-saver settings |
| Flashlight | `CameraManager.setTorchMode` | Works | Works |
| Location | Toggle is not exposed; we read `isLocationEnabled` | Same | Opens location settings |
| Hotspot | `soft_ap_enabled` read only | Same | Opens tethering settings |
| NFC | Not toggleable by third-party apps | Same | Opens NFC settings |
| Dark mode | Global switch is not exposed; per-app `uiMode` only | Same | Opens display settings |
| Screenshot | Not available to normal apps; `AccessibilityService#takeScreenshot` from API 30 | Opens system screenshot (volume-down+power prompt) | Real screenshot via `takeScreenshot` |
| Cast / USB / thermal | Partially readable | Same | Read + open settings |

Design rule: **a tile tap always produces feedback**, and if the platform refuses
the write the user lands on the exact system screen that can perform it.

## Notifications

* Reading notifications requires the user to enable the listener in system
  Settings; there is no runtime prompt for it. Power Shade detects the state and
  deep-links there.
* Dismissal from a listener is supported via `cancelNotification(key)`.
  `NotificationManagerCompat.cancel` only works for notifications the app posted
  itself, so it is used purely as a fallback.
* `onNotificationRemoved` can be rate-limited by the system; the repository
  additionally prunes on every `onListenerConnected` re-read.
* Inline replies require `RemoteInput` on the action; the panel shows the action
  button and forwards the `PendingIntent`, which opens the app's own reply UI.

## Overlays

* `SYSTEM_ALERT_WINDOW` overlays cannot be drawn over the status bar or the
  keyguard. `TYPE_ACCESSIBILITY_OVERLAY` can, which is why the accessibility
  service — not the foreground service — owns the windows.
* On Android 12+ a foreground service cannot be started from the background. The
  boot receiver delays the attempt and tolerates failure; the accessibility
  service recreates the windows on reconnect regardless.
* Some OEM ROMs (MIUI, ColorOS, EMUI) kill accessibility services on screen-off
  unless the app is whitelisted. The Home tab prompts for battery-optimisation
  exemption for this reason.

## Brightness

* `Settings.System.SCREEN_BRIGHTNESS` needs `WRITE_SETTINGS`.
* Without it, `WindowManager.LayoutParams.screenBrightness` dims only our own
  window — the UI states which mode is in effect rather than pretending.

## Weather

* No location permission is requested by default; the widget geocodes a
  configured city (default: Addis Ababa) through Open-Meteo, which needs no API
  key.
* Requests are HTTPS-only, 8-second timeouts, cached for 15 minutes and mirrored
  to `SharedPreferences` so the header still renders offline.
