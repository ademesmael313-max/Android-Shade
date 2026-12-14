# Architecture

## 1. Process and component map

Power Shade runs in a single process with four entry points:

| Entry point | Started by | Purpose |
| --- | --- | --- |
| `ui.MainActivity` | Launcher | Onboarding, permissions, themes, settings |
| `ui.PreviewActivity` | MainActivity | Full-screen theme preview without permissions |
| `services.PowerShadeAccessibilityService` | User (system Settings) | Owns the overlay windows |
| `services.PowerShadeNotificationListener` | User (system Settings) | Captures notifications |
| `services.ShadeForegroundService` | App / boot receiver | Keeps the process resident |
| `services.PowerShadeTileService` | System QS panel | Master on/off tile |
| `services.BootReceiver` | System | Restores state after reboot/update |

Because any of these can be the *first* component created, no component may
assume another is alive. All shared state therefore lives in three process-wide
holders, each of which is lazily created and safe to construct anywhere:

```
Prefs (SharedPreferences facade, synchronous reads)
NotificationRepository (LinkedHashMap + StateFlows)
SystemRepository (broadcast receiver + StateFlows per toggle)
```

## 2. Data flow

### Theme

```
Prefs (themeMode, activePresetId, customThemeJson, geometry, opacity…)
        │
ThemeManager.loadTheme()
        1. resolve preset OR custom theme
        2. apply theme mode  (light / dark / amoled / system)  → deriveTwin()
        3. apply dynamic colour (API 31+)                     → dynamicFromSystem()
        4. apply user overrides (accent, opacity, blur, radii, density)
        │
        ├─ current: StateFlow<PowerTheme>
        │     ├─ PowerShadeTheme() → ShadeColors + Material3 scheme (overlays)
        │     └─ PowerShadeTheme() (settings app)
        └─ wallpaperAccent: StateFlow<Long?>  (Palette extraction, IO dispatcher)
```

`ThemeManager` registers a preference listener for the keys it cares about, so
flipping a switch in Settings repaints a live overlay within a frame.

### Notifications

```
StatusBarNotification
   │ NotificationMapper.map()   (defensive extras parsing)
   ▼
ShadeNotification (immutable snapshot + PendingIntents)
   │ NotificationRepository.upsert / remove / upsertAll
   ▼
notifications, groups, unseenCount : StateFlow
   │ visibleGroups() applies hideSilent / showOngoing / grouping / sort
   ▼
ShadeContent → NotificationGroupCard (swipe, expand, actions)
```

Dismissal goes through `PowerShadeNotificationListener.cancelNotification(key)`
so the system and the panel stay consistent; `NotificationManagerCompat` is a
fallback.

### System state

`SystemRepository` registers **one** broadcast receiver for all relevant system
broadcasts plus a 2-second ticker for values Android does not broadcast (network
speed, thermal status, hotspot). It exposes a `StateFlow` per value; tiles and the
status bar simply collect them. Toggles return `Boolean` to say whether the
platform actually let the write happen.

## 3. Overlay windows

`ShadeWindowManager` creates two windows, both
`WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY`:

| Window | Size | Flags | Notes |
| --- | --- | --- | --- |
| Status bar | panel width × 28 dp, top-center | `NOT_FOCUSABLE`, `LAYOUT_IN_SCREEN`, `LAYOUT_NO_LIMITS`, `WATCH_OUTSIDE_TOUCH` | Drag/tap handled inside Compose |
| Panel | match × match | `NOT_FOCUSABLE` initially, `HARDWARE_ACCELERATED` | `NOT_FOCUSABLE` cleared while open so inputs work |

Focus handling: the panel must be non-focusable when closed (otherwise the app
underneath loses its IME and back key), and focusable when open (so a reply box
or search field can be typed into). `expand()`/`collapse()` flip that flag and
call `updateViewLayout`.

Animation is driven entirely from Compose: `ShadePanelSurface` owns an
`Animatable<Float>` progress used for the panel translation and the scrim alpha,
so a drag and a programmatic open share one code path and one spring.

Compose outside an Activity requires three view-tree owners. `OverlayLifecycleOwner`
provides `Lifecycle`, `ViewModelStore` and a `SavedStateRegistryController`.

## 4. Threading

| Work | Dispatcher |
| --- | --- |
| Compose UI, window ops | Main |
| Notification mapping / repository writes | `Dispatchers.Default` (listener scope) |
| Wallpaper decode + Palette | `Dispatchers.IO` |
| Weather HTTP | `Dispatchers.IO` |
| System broadcast handling | Main (receiver), cheap reads only |

No blocking I/O happens on the main thread: preference reads are in-memory,
notification snapshots are built off-main, and both network paths are suspending.

## 5. Error strategy

The shade is a *replacement* surface, so a crash is far more disruptive than in a
normal app. Rules applied consistently:

1. Every `PackageManager`, `Notification.extras`, `Settings` and reflection call is
   wrapped (`runCatching` / try-catch) and degrades to a sensible default.
2. `WindowManager.addView` failures are logged, not thrown — on some ROMs the
   overlay is refused until the accessibility service has fully connected.
3. `NotificationRepository` never trusts a notification's shape: null titles,
   missing icons, absent channels and malformed spans all render.
4. Foreground-service starts swallow `ForegroundServiceStartNotAllowedException`
   (Android 12+ background restriction) and rely on the boot receiver / next app
   open to recover.

## 6. Extending

**New tile** → add a constant to `TileId` (icon + label), a `TileState` entry in
`TileController.observe()` and a branch in `toggle()` / `openDetailOrSettings()`.
Nothing else needs changing; the editor, grid and persistence are data-driven.

**New theme** → add a `PowerTheme` to `PresetThemes` and append it to `all`.

**New setting** → add a property to `Prefs` (properties are keyed by name, so no
string constants), then a `SwitchRow` / `SliderRow` / `ChoiceRow` in the relevant
settings screen.

**New panel section** → add an `item { }` to the `LazyColumn` in `ShadeContent`.
