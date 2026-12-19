# Power Shade — Notification Panel & Quick Settings

A full-featured, Kotlin + Jetpack Compose replacement for the Android notification
shade, quick-settings panel and status bar. Everything lives in one installable
app: the overlay engine, the theme system, the settings UI and the quick-settings
tile.

```
com.ademesma.powershade
minSdk 24 (Android 7.0) · targetSdk / compileSdk 34 (Android 14)
Kotlin 1.9.24 · AGP 8.5.2 · Gradle 8.8 · Compose BOM 2024.06.00
```

---

## 1. What you get

| Area | Implemented |
| --- | --- |
| **Shade panel** | Full-screen overlay that slides down from the top with a spring animation, tap/drag-to-close scrim, single scrolling surface |
| **Notifications** | Live capture via `NotificationListenerService`, grouped per app, expandable stacks, swipe-left to dismiss, swipe-right to reveal actions, inline action buttons plus a `RemoteInput` reply composer, progress bars, media transport controls, "No notifications" empty state, one-tap clear-all |
| **Quick settings** | 20 tiles (Wi-Fi, Bluetooth, mobile data, airplane, flashlight, DND, rotation, battery saver, location, hotspot, cast, dark mode, screenshot, NFC, settings, brightness, volume, thermal, USB, wallpaper) on a 2–6 × 1–4 grid, long-press detail sheets, add/remove/reorder editor, real screenshots on Android 11+ |
| **Status bar** | Custom clock (12/24 h, seconds, left/center/right, 9–20 sp), date, battery with four icon styles and inside/outside percentage, signal bars/triangle, Wi-Fi waves/dot, Bluetooth + NFC indicators, live network speed |
| **Sliders** | Brightness (system when `WRITE_SETTINGS` is granted, per-window otherwise), media + ringer volume, per-stream volume detail sheet |
| **Backgrounds** | Theme gradient, solid colour, blur, opacity, dim, plus a custom panel image (copied into app storage) with its own dimming |
| **Motion** | High-craft transitions throughout: shared-element thumbnail morph into the theme builder, rubber-band overscroll that stretches list spacing, directional push navigation with the previous screen receding in 3D, Dynamic-Island notification pill morph, velocity-snapping detent sheets, odometer rolling numbers, squishy 0.96× press states, spotlight border glow, scroll-driven header veil, staggered cascades, squash switches, hold-to-confirm destructive actions, button→progress→checkmark morphs, magnetic leans, and a jelly tab-pill glide |
| **Theme engine** | 16 presets, light/dark/AMOLED/system modes, Material-You dynamic colour (API 31+), wallpaper accent extraction, 30+ individually editable colours, opacity, blur, dim, radii, three density profiles |
| **Theme builder** | Live-preview editor for every colour, radius and density value; custom themes are stored separately from presets and can be exported/imported as `.json` |
| **Weather** | Open-Meteo header widget (no API key), city lookup, 15-minute cache, graceful offline fallback |
| **Services** | Accessibility service (overlay owner + real screenshots on API 30+), notification listener, foreground service, boot receiver, system quick-settings tile |
| **Settings app** | Home/onboarding with a permission checklist, theme gallery, theme builder, seven settings categories, About with privacy/changelog/licenses |
| **Tests** | JVM unit tests for theme resolution, colour maths, serialisation round-trips and formatters |

---

## 2. Build & run

```bash
# JDK 17 and the Android SDK (platform 34, build-tools 34) are required.
./gradlew :app:assembleDebug
./gradlew :app:installDebug          # device or emulator attached
./gradlew :app:testDebugUnitTest     # JVM unit tests
```

Open the folder in Android Studio (Giraffe or newer) and run the `app`
configuration if you prefer the IDE.

> The Gradle wrapper JAR is the official one from the Android Compose samples, so
> `./gradlew` works out of the box without regenerating the wrapper.

### First launch checklist

The app walks you through these on the Home tab; each row opens the exact system
screen needed.

1. **Display over other apps** — draw the overlay.
2. **Notification access** — read notifications (`NotificationListenerService`).
3. **Accessibility service** — *Power Shade Gestures* owns the overlay windows.
4. **Modify system settings** — brightness/rotation writes.
5. **Post notifications** — keep the resident service visible (API 33+).

Then flip **Turn on** on the Home tab. Use **Preview** to see the current theme
without granting anything.

---

## 3. How it works

```
AccessibilityService ──► ShadeWindowManager ──► two WindowManager overlay windows
      │                        │                    ├─ status bar strip (Compose)
      │                        │                    └─ full-screen panel (Compose)
      │                        └── ShadeExpandTrigger (SharedFlow) ── panel animation
      │
NotificationListenerService ──► NotificationRepository (StateFlow) ──► panel list

SharedPreferences (Prefs) ──► ThemeManager (StateFlow) ──► both overlays + settings UI
                            └─► SystemRepository (StateFlow per toggle) ──► tiles + status bar
```

Design decisions worth knowing:

* **One process, pure state flows.** No singletons with mutable UI state, no
  bound services. The listener, the accessibility service and the settings app
  talk only through `StateFlow`s and `SharedPreferences`, so any of them can be
  created or killed first.
* **`TYPE_ACCESSIBILITY_OVERLAY` windows.** They are the only way for a
  non-system app to draw above the real status bar and on the lock screen without
  a privileged install. It also means no "draw over other apps" prompt for every
  reboot.
* **Compose in a Service.** `ShadeWindowManager` installs a synthetic
  `LifecycleOwner` / `ViewModelStoreOwner` / `SavedStateRegistryOwner` on the
  window's view tree, which is what Compose requires outside an Activity.
* **Defensive platform access.** Every system toggle, notification extra and
  reflective call is wrapped: the panel must never crash because one OEM returns
  null or forbids a write. Where Android forbids an action, the tile opens the
  matching Settings screen instead of failing silently.
* **Theme = data.** A `PowerTheme` is a flat, Gson-serialisable record of ARGB
  longs, so themes can be imported/exported, versioned, and derived (light ↔ dark,
  dynamic colour) without touching UI code.

See [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) for the module map and
[`docs/PLATFORM-LIMITS.md`](docs/PLATFORM-LIMITS.md) for exactly what Android
does and does not allow a third-party shade to do.

---

## 4. Project layout

```
app/src/main/java/com/ademesma/powershade/
├── PowerShadeApp.kt              Application: prefs + notification channels
├── core/
│   ├── system/SystemRepository.kt   every system read/toggle + broadcast pump
│   └── util/                        Prefs, permissions, colour maths, haptics,
│                                    formatters, app info, theme transfer
├── services/
│   ├── PowerShadeAccessibilityService.kt  owns the overlays, screenshots
│   ├── PowerShadeNotificationListener.kt  notification capture + dismissal
│   ├── ShadeForegroundService.kt          resident service + ongoing notification
│   ├── PowerShadeTileService.kt           system quick-settings tile
│   └── BootReceiver.kt                    restore after reboot / update
├── panel/ShadeWindowManager.kt     window creation, focus, expand/collapse
├── notifications/                  models, mapper, repository, action semantics
├── tiles/                          TileId catalogue + TileController
├── theming/                        PowerTheme model, 16 presets, ThemeManager
├── weather/WeatherRepository.kt    Open-Meteo client with cache
└── ui/
    ├── MainActivity.kt, PreviewActivity.kt
    ├── AppState.kt, MainScreen.kt   settings shell
    ├── theme/PowerTheme.kt          PowerTheme -> Material3 palette + ShadeColors
    ├── shade/                       ShadeHost, panel, header, tiles, cards, sliders
    ├── components/                  settings widgets + HSV colour picker
    └── screens/                     Home, ThemeGallery, ThemeBuilder, Settings, About
```

---

## 5. Themes

Sixteen presets ship in `PresetThemes.kt`: Material You, Ocean Blue, Sunset
Orange, Forest Green, Royal Purple, Crimson Red, Midnight Dark, Pure Black
(AMOLED), Rose Gold, Teal Mint, Neon Cyber, Pastel Dreams, Monochrome, Cyberpunk
Yellow, Material Pink and Graphite.

Selecting a preset only sets an ID; every user-level override (opacity, blur,
dim, radii, density, accent) is layered on top by `ThemeManager`, so switching
presets never silently discards your tweaks. `deriveTwin()` produces a light or
dark sibling of any preset, which is how "Force dark" works for light-only
themes.

Import/export format (`ThemeTransfer`):

```
POWERSHADE-THEME/1
{ ...serialised PowerTheme... }
```

---

## 6. Platform limits (short version)

Android does not let an ordinary installed app:

* hide the system status bar entirely (a privileged/system install would),
* toggle mobile data, NFC or airplane mode on modern versions,
* call `WifiManager.setWifiEnabled` or `BluetoothAdapter.enable` resultfully on
  Android 10+ / 13+,
* rewrite the global dark-mode switch (per-app `uiMode` only).

In each of those cases the tile falls back to the corresponding system Settings
screen, and the About tab lists this honestly. Details and per-API-version notes:
[`docs/PLATFORM-LIMITS.md`](docs/PLATFORM-LIMITS.md).

---

## 7. Privacy

No analytics, no ads, no accounts. Notification content is held in memory only.
The single network call is the optional weather lookup (Open-Meteo), which sends
the city you configured. Full text in the app's About tab.

---

## 8. License

Apache License 2.0.
