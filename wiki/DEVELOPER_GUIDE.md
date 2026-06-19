# SafeAlert — Developer Guide

Comprehensive reference for ROM engineers integrating, building, debugging, and extending SafeAlert.

## Quick links

| Topic | Document |
|-------|----------|
| Main settings UI layout | [FIRST_SCREEN.md](FIRST_SCREEN.md) |
| Module layout & SOS flow | [ARCHITECTURE.md](ARCHITECTURE.md) |
| Feature matrix | [FEATURES.md](FEATURES.md) |
| Host wiring checklist | [../hooks/HOST_INTEGRATION.md](../hooks/HOST_INTEGRATION.md) |
| On-device tests | [../hooks/VERIFICATION.md](../hooks/VERIFICATION.md) |
| Multi-repo commits | [../COMMITS.md](../COMMITS.md) |
| File manifest | [../FILES.md](../FILES.md) |

---

## What SafeAlert is

SafeAlert is a **portable Soong library** (`SafeAlertLib`) merged into **`com.android.emergency`**
(EmergencyInfo). It adds local-only shake SOS, SMS with location links, optional siren and
emergency call, EU helplines, and survivor/child guides — **no Firebase, no cloud account**.

Shake detection patterns are adapted from [SheGuard](https://github.com/Mahmud0808/SheGuard) (MIT).

---

## Repository map (5 repos)

| # | Tree path | Remote (bmobile / upstream) | What changes |
|---|-----------|----------------------------|--------------|
| 1 | `vendor/bmobile/safealert/` | Local / `android_vendor_lineage` | Entire SafeAlert module |
| 2 | `packages/apps/EmergencyInfo` | LineageOS `android_packages_apps_EmergencyInfo` | `SafeAlertLib` link, manifest, EditInfo hook |
| 3 | `vendor/lineage` | `android_vendor_lineage` | `config/common.mk` inherit |
| 4 | `frameworks/base` | `android_frameworks_base` | Privapp `SEND_SMS` for `com.android.emergency` |
| 5 | `packages/apps/Settings` | LineageOS `android_packages_apps_Settings` | Safety & emergency dashboard UI |

Apply commits **in order** — see [COMMITS.md](../COMMITS.md) for exact messages and `git add` paths.

---

## Build

```bash
source build/envsetup.sh
lunch lineage_<device>-userdebug
m SafeAlertLib EmergencyInfo Settings
```

Full ROM: `m bacon`.

Incremental after Java/XML edits:

```bash
m EmergencyInfo   # ships SafeAlert inside priv-app EmergencyInfo
m Settings        # emergency dashboard only
```

---

## Why EmergencyInfo is the host

| Reason | Detail |
|--------|--------|
| Privileged | `CALL_PRIVILEGED`, privapp SMS whitelist |
| Contacts | User already maintains emergency contacts in Emergency Info |
| Footprint | No second APK on `/product` |
| Trust | Same signing domain as platform emergency features |

---

## Entry points

| Path | Mechanism |
|------|-----------|
| Settings → Safety & emergency → SafeAlert | `activity-alias` + `com.android.settings.action.IA_SETTINGS` |
| Emergency information → SafeAlert | `SafeAlertEmergencyUi.injectEditScreenEntry()` in `EditInfoFragment` |
| `com.bmobile.safealert.OPEN_SETTINGS` | Explicit intent to `SafeAlertSettingsActivity` |

---

## Shake SOS service (`ShakeSosService`)

### Lifecycle

1. User enables **Use shake SOS** → `startMonitoring()` → foreground service + accelerometer.
2. `onSensorChanged`: `sqrt(x²+y²+z²) − G` compared to user threshold.
3. Debounce **1 s** between evaluations; full SOS cooldown **10 s** (anti-spam).
4. After SOS (`call` / SMS / siren), service **re-asserts** foreground + listener (call UI can background the process).
5. Toggle off or `stopMonitoring()` → unregisters sensor, removes notification.
6. Reboot → `SafeAlertBootReceiver` restarts if shake was enabled.

### Sensitivity

| SeekBar | Label | Approx. threshold (m/s² above gravity) |
|---------|-------|----------------------------------------|
| 0 | Less sensitive | 15.0 |
| 70 (default) | Sensitive | ~7.3 |
| 100 | Very sensitive | 4.0 |

Legacy installs without a saved sensitivity value use `config_safealert.xml` (**10.2**).

Preference key: `safealert_shake_sensitivity` (0–100).

### Important implementation rules

- **Never** start the service with a partial intent that skips `startForeground()` + sensor register.
- Persist `safealert_shake_enabled` with **`commit()`** before `startMonitoring()` (avoids stale pref reads).
- Use explicit `ComponentName` intents — host package is `com.android.emergency`, class is `com.bmobile.safealert.service.ShakeSosService`.

---

## SOS orchestration (`SafeAlertHelper`)

Runs **only enabled toggles**, in order (SheGuard-aligned):

1. **Call** — `TelecomManager.placeCall()` → configured number (default **112**)
2. **SMS** — up to 3 location fixes (or cache/timeout), personalized per Emergency Info contact
3. **Siren** — looping alarm at max volume, or stop if toggle off

Location links: **OpenStreetMap default**; Google Maps when user opts in and Maps is installed
(`LocationLinkHelper`).

---

## Preference keys

| Key | Purpose |
|-----|---------|
| `safealert_shake_enabled` | Foreground shake monitor |
| `safealert_shake_sensitivity` | SeekBar 0–100 |
| `safealert_sms_enabled` | SMS on SOS |
| `safealert_siren_enabled` | Siren on SOS |
| `safealert_call_enabled` | Emergency call on SOS |
| `safealert_use_google_maps_links` | Google Maps URL opt-in (default **off**) |

All stored in `PreferenceManager.getDefaultSharedPreferences` for `com.android.emergency`.

---

## UI stack

- **Theme**: `Theme.SafeAlert` — AppCompat DayNight + Toolbar (no `?android:attr` on AppCompat action bar).
- **Cards**: `SafeAlertAdaptiveCardHelper` — grouped adaptive cards; resets layouts before re-apply.
- **Settings dashboard**: `EmergencyDashboardFragment` + `emergency_settings.xml` — Lottie hero, IA_SETTINGS tile grouping, `AdaptivePreferenceCardHelper`.

Main screen structure: [FIRST_SCREEN.md](FIRST_SCREEN.md).

---

## SheGuard port decisions

| SheGuard | SafeAlert |
|----------|-----------|
| Firebase Auth / FCM / Firestore | **Removed** |
| Separate APK | `SafeAlertLib` in EmergencyInfo |
| Google Maps default | **OSM default**, Maps opt-in |
| In-app contact JSON | **Emergency Info contacts** |
| Fixed shake threshold 10.2 | User-adjustable + legacy fallback |
| `com.android.sheguard` | `com.bmobile.safealert` |

---

## Customize EU defaults

Edit:

- `res/values/config_safealert.xml` — emergency number, legacy threshold string
- `res/values/strings_safealert.xml` — helplines, copy, guides

---

## Test checklist

See [../hooks/VERIFICATION.md](../hooks/VERIFICATION.md). Minimum smoke test:

- [ ] Emergency contacts added in Emergency information
- [ ] SafeAlert opens without force-close (light + dark mode)
- [ ] Permissions granted; setup banner shows “All set”
- [ ] Test alert: SMS preview, siren start/stop, call confirm
- [ ] Shake ON → persistent notification → firm shake triggers enabled actions
- [ ] Second shake after 10+ s works again
- [ ] Sensitivity slider changes response threshold
- [ ] Reboot with shake ON → monitoring restarts
- [ ] Settings → Safety & emergency dashboard shows SafeAlert tile under Apps & services

---

## Troubleshooting

| Symptom | Likely cause | Fix / check |
|---------|--------------|-------------|
| Force-close on open | Bad theme attrs on AppCompat | `styles_safealert.xml`; logcat `AndroidRuntime` |
| SMS fails | Privapp or runtime permission | `com.android.emergency.xml` + `SEND_SMS` granted |
| Call fails | Telecom / privileged call | `CALL_PRIVILEGED` on host; logcat `SafeAlertHelper` |
| Shake never fires | Service not foreground / threshold too high | `adb logcat -s ShakeSosService`; lower sensitivity |
| Works once then stops | Service killed after call | Fixed: post-SOS `startMonitoring()` — rebuild EmergencyInfo |
| No notification when shake ON | FGS not started | Toggle shake off/on; check `FOREGROUND_SERVICE_SPECIAL_USE` |
| Maps toggle no effect | Maps not installed / no `<queries>` | Merged manifest queries block |
| Dashboard tile at wrong place | Tile refresh | `EmergencyDashboardFragment.organizeInjectedTiles()` |
| Cards wrong on revisit | Stale card layouts | `AdaptivePreferenceCardHelper` reset-before-apply |

### logcat

```bash
adb logcat -s ShakeSosService SafeAlertHelper EmergencyInfoHostBridge
```

Healthy startup:

```
ShakeSosService: Shake monitor active (threshold=7.3)
ShakeSosService: Accelerometer listener registered
ShakeSosService: Shake detected (accel=12.45) — activating SOS
```

---

## Porting to another host

Copy `vendor/bmobile/safealert/` and follow [PORTING.md](PORTING.md) + [../hooks/HOST_INTEGRATION.md](../hooks/HOST_INTEGRATION.md).

Implement `EmergencyInfoHostBridge` for your host’s contact storage.

---

## Commits & Gerrit

Multi-repo series: **[COMMITS.md](../COMMITS.md)**  
Suggested Gerrit topic: `safealert-sos-integration`
