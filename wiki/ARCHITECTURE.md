# SafeAlert — Architecture

## Module layout

```
vendor/bmobile/safealert/
├── src/com/bmobile/safealert/
│   ├── service/ShakeSosService.java       # Accelerometer foreground service
│   ├── alert/SafeAlertHelper.java         # SOS orchestration (SheGuard-aligned)
│   ├── location/LocationLinkHelper.java   # OSM / Google Maps URLs
│   ├── prefs/SafeAlertPreferences.java    # Toggle keys
│   ├── host/EmergencyInfoHostBridge.java  # Emergency Info contacts
│   ├── SafeAlertBootReceiver.java         # Resume shake monitor after reboot
│   └── ui/                                # Settings, guides, emergency UI hook
├── res/                                   # All strings & layouts
└── hooks/                                 # Host integration + verification
```

## Host integration

`EmergencyInfo` links `SafeAlertLib` as a **static library**. Manifest merge registers
`SafeAlertSettingsActivity`, `ShakeSosService`, IA_SETTINGS alias, and boot receiver
under `com.android.emergency`.

Emergency information entry uses **`SafeAlertEmergencyUi.injectEditScreenEntry()`**
in `EditInfoFragment` (not an RRO overlay — see `overlay/README.md`).

## SOS flow (SheGuard-aligned)

1. User enables **Use shake SOS** → `ShakeSosService` starts (foreground notification)
2. Accelerometer: `sqrt(x²+y²+z²) − gravity` > **user threshold** (default ~7.3 via sensitivity 70; legacy **10.2**), debounced **1 s**
3. Full SOS at most once per **10 s** (prevents SMS/call spam)
4. `SafeAlertHelper.triggerSos()` runs **enabled toggles only**, in order:
   1. **Call 112** — `TelecomManager.placeCall()` (privileged, same as EmergencyInfo contacts)
   2. **SMS** — waits for **3** location fixes (or cached/timeout), personalized per contact
   3. **Siren** — looping alarm at max volume (or stops if toggle off)
5. Service **re-starts monitoring** after SOS (call UI can kill foreground state)

## Preference keys

| Key | Purpose |
|-----|---------|
| `safealert_shake_enabled` | Shake monitoring service |
| `safealert_shake_sensitivity` | SeekBar 0–100 (higher = easier trigger) |
| `safealert_sms_enabled` | SMS alerts on SOS |
| `safealert_siren_enabled` | Loud siren on SOS |
| `safealert_call_enabled` | Dial 112 on SOS |
| `safealert_use_google_maps_links` | Google Maps URL opt-in (default **off**) |

## Main settings UI

See [FIRST_SCREEN.md](FIRST_SCREEN.md) for the first-page layout (illustration, intro, setup status, triggers, test, resources).

## Access without standalone APK

| Entry | Mechanism |
|-------|-----------|
| Settings → Safety & emergency | `activity-alias` + `IA_SETTINGS` |
| Emergency information | `SafeAlertEmergencyUi` preference injection |

## Code types

| Layer | Role |
|-------|------|
| Service | Background shake detection |
| Alert | Call / SMS / siren side effects |
| Host bridge | Read `emergency_contacts` shared pref |
| UI | AppCompat settings + guides |
