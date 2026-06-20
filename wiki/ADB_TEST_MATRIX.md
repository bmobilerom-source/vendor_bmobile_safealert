# SafeAlert — ADB Test Matrix

Comprehensive on-device validation for **SafeAlert** (`com.android.emergency`) and the **Safety & emergency** Settings dashboard on bmobile LineageOS builds.

**Record results:** Copy [test-results/TEMPLATE-run.md](test-results/TEMPLATE-run.md) per session → save as `test-results/run-YYYY-MM-DD.md`.

**Related:** [02-debug-guide.md](02-debug-guide.md) (logcat, known failures) · [01-developer-wiki.md](01-developer-wiki.md) (architecture)

---

## 0. Preflight

Run before any test session. Confirms the device, packages, and log window are ready.

```bash
adb devices -l
adb shell getprop ro.product.device          # e.g. crosshatch
adb shell getprop ro.build.fingerprint
adb shell dumpsys package com.android.emergency | grep versionName
adb shell dumpsys package com.android.settings | grep versionName
```

**Terminal 2 — log window (keep open):**

```bash
adb logcat -c
adb logcat -s ShakeSosService SafeAlertHelper EmergencyInfoHostBridge AndroidRuntime
```

**Permission baseline:**

```bash
adb shell dumpsys package com.android.emergency | grep -E "SEND_SMS|ACCESS_FINE|CALL_PHONE|READ_CONTACTS|POST_NOTIFICATIONS"
```

| Check | Pass criteria |
|-------|---------------|
| Device connected | `adb devices` shows `device` (not `unauthorized`) |
| EmergencyInfo installed | `com.android.emergency` resolves; `versionName` present |
| No stale crash loop | `adb logcat -d -s AndroidRuntime:E` empty after cold start |
| Privapp SMS | `SEND_SMS: granted=true` (whitelist in `com.android.emergency.xml`) |

**Setup prerequisite for SMS / test-alert tests:** At least one **emergency contact** configured via **Settings → Safety & emergency → Emergency information**. Without contacts, the setup banner shows incomplete and **Test alert** shows a toast instead of the full dialog.

---

## 1. Launch & navigation (SA-01 – SA-02)

These tests confirm SafeAlert opens without force-close and is reachable from the same entry points users see in Settings.

### SA-01 — Direct open (primary intent)

**Purpose:** Validates the standalone SafeAlert activity, toolbar theme, and preference screen load.

```bash
adb shell am force-stop com.android.emergency
adb logcat -c
adb shell am start -a com.bmobile.safealert.OPEN_SETTINGS
sleep 2
adb logcat -d -s AndroidRuntime:E
adb shell uiautomator dump /data/local/tmp/sa01.xml
```

| Pass criteria | Failure usually means |
|---------------|----------------------|
| No `AndroidRuntime` FATAL | AppCompat theme crash, missing resource, ProGuard strip |
| Toolbar title **SafeAlert** visible | Activity/fragment inflation error |
| Intro + setup banner + SOS triggers visible | `safealert_preferences.xml` or adaptive card helper crash |

**What you are checking:** `SafeAlertSettingsActivity` + `SafeAlertPreferenceFragment` inflate under `Theme.SafeAlert` with Lottie hero and adaptive cards.

---

### SA-02 — Settings dashboard tile (IA_SETTINGS alias)

**Purpose:** Confirms the injected Settings tile opens the same UI (not a duplicate or broken alias).

```bash
adb shell am start -n com.android.emergency/com.bmobile.safealert.ui.SafeAlertSettingsEntry
sleep 2
adb logcat -d -s AndroidRuntime:E
```

| Pass criteria | Notes |
|---------------|-------|
| Same `SafeAlertSettingsActivity` component | Alias `SafeAlertSettingsEntry` → target activity |
| No crash | Manifest merge + `IA_SETTINGS` meta-data intact |

**Manual path (user-facing):** **Settings → Safety & emergency → SafeAlert** (tile grouped under Apps & services on the emergency dashboard). On some bmobile dashboard layouts, **Safety & emergency** lives under **System** grid instead of the top-level homepage — use the in-ROM path if ADB cannot reach SubSettings (see SA-10).

---

## 2. Foreground shake monitor (SA-03 – SA-06)

These tests validate `ShakeSosService`: foreground notification, accelerometer registration, shake detection, SOS cooldown, and post-SOS recovery.

### SA-03 — Service starts when shake SOS enabled

**Purpose:** User enables **Use shake SOS** → foreground service must start with ongoing notification.

**Steps (on device):** Open SafeAlert → enable **Use shake SOS** (grant permissions if prompted).

```bash
adb shell dumpsys activity services com.android.emergency | grep -iA8 ShakeSos
adb shell dumpsys notification --noredact | grep -i safealert
```

| Pass criteria | Failure usually means |
|---------------|----------------------|
| `ShakeSosService` listed, `isForeground=true` | Missing `FOREGROUND_SERVICE` / `startForeground()` |
| Notification channel `safealert_monitoring` | Channel not created or wrong importance |
| logcat: `Shake monitor active (threshold=…)` | Pref not committed before service start |

**Healthy logcat (one registration per cold start after robustness fix):**

```
ShakeSosService: Shake monitor active (threshold=7.3)
ShakeSosService: Accelerometer listener registered
```

**Known issue (pre-fix builds):** Triple `Accelerometer listener registered` + `lastStartId=3` on single open — fixed in tree via idempotent `onStartCommand` + `syncShakeService()` debounce. Rebuild `EmergencyInfo` to verify.

---

### SA-04 — Service dump / stickiness

**Purpose:** Confirms the service record survives brief backgrounding while the app is in foreground.

```bash
adb shell dumpsys activity services com.android.emergency | grep -E "ShakeSos|lastStartId|isForeground"
```

| Pass criteria |
|---------------|
| `startRequested=true`, `isForeground=true` |
| `packageName=com.android.emergency` |

**Note:** `adb shell am startservice` directly to `ShakeSosService` will fail with *Requires permission not exported* — expected; only in-app toggle or `startMonitoring()` from the app UID may start it.

---

### SA-05 — Shake triggers SOS

**Purpose:** Physical accelerometer event crosses threshold → `SafeAlertHelper.triggerSos()`.

**Steps (manual):** Enable shake SOS + at least one of SMS / siren / call. Firmly shake the device.

```bash
adb logcat -c
# shake device
adb logcat -d -s ShakeSosService SafeAlertHelper
```

| Pass criteria | Failure usually means |
|---------------|----------------------|
| `Shake detected (accel=…) — activating SOS` | Threshold too high — lower **Shake sensitivity** |
| Enabled actions run (dial / SMS / siren per toggles) | Missing permission or no contacts |
| Siren audible if **Play loud siren** ON | `MediaPlayer` / audio focus failure |

**Debug tip:** Every ~200 accel samples log at `D/ShakeSosService` — confirms listener is alive:

```
ShakeSosService: Accel sample=2.15 threshold=7.3
```

---

### SA-06 — Repeat shake after cooldown

**Purpose:** SOS must fire again after cooldown (10 s), not “only once”.

**Steps:** After SA-05, wait **≥ 10 seconds**, shake again.

| Pass criteria | Failure usually means |
|---------------|----------------------|
| Second `activating SOS` in logcat | Service killed after call; stale `isShakeEnabled` guard |
| Or `Shake detected but SOS cooldown active` within 10 s | Cooldown working as designed |

---

## 3. Alert actions & test dialog (SA-07 – SA-08)

These tests validate user-visible SOS actions without requiring a real emergency.

### SA-07 — Test siren + stop

**Purpose:** **Test alert** dialog siren path and stop control.

**Steps (on device):** SafeAlert → scroll to **Test alert** → tap → **TEST SIREN** → button becomes **STOP SIREN** → tap again to stop. Optionally verify **Stop alert** preference on main screen while siren plays.

```bash
adb logcat -c
# after tapping TEST SIREN
adb logcat -d -s SafeAlertHelper AndroidRuntime:E
```

| Pass criteria |
|---------------|
| Button text toggles TEST SIREN ↔ STOP SIREN |
| Siren audible at alarm volume |
| Stop silences playback; no crash |

**UIAutomator tap coords (Pixel 3 XL reference, dialog open):** TEST SIREN button ~`(311, 1988)` from bounds `[135,1894][487,2083]`.

---

### SA-08 — Test SMS preview & send

**Purpose:** SMS template, location link, and privapp send path.

**Steps:** **Test alert** → review preview (OpenStreetMap link by default) → **SEND TEST SMS**.

```bash
adb logcat -d -s SafeAlertHelper
```

| Pass criteria | Failure usually means |
|---------------|----------------------|
| Preview shows contact name + OSM/Google link | `buildPreviewMessage` / maps toggle |
| logcat: `SMS sent to +…` | Missing `SEND_SMS` privapp whitelist |
| SMS received on contact device (manual) | Carrier / dual-SIM routing |

**Blocked without contacts:** Toast **setup incomplete** — add emergency contact first.

---

### SA-08b — Test call confirm (optional)

**Steps:** **Test alert** → **CALL 112** → confirm dialog → OK.

| Pass criteria |
|---------------|
| Confirmation dialog shows emergency number |
| `Dialing 112 via TelecomManager` or `ACTION_CALL` in logcat |
| No crash (real call may initiate — use caution) |

---

## 4. Resources & guides hub (SA-09)

**Purpose:** Single combined page replaces separate helplines / tips / DV / child fragments.

```bash
adb shell am start -a com.bmobile.safealert.OPEN_SETTINGS
sleep 2
adb shell input swipe 720 2600 720 900 350    # scroll to bottom prefs
adb shell input tap 623 2758                   # Guides, helplines & attribution
sleep 2
adb shell uiautomator dump /data/local/tmp/sa09.xml
```

**Scroll for footer:**

```bash
for i in 1 2 3 4 5 6; do adb shell input swipe 720 2900 720 200 280; sleep 0.5; done
adb shell uiautomator dump /data/local/tmp/sa09_footer.xml
```

| Pass criteria | Content to verify |
|---------------|-------------------|
| Page title **Guides, helplines & attribution** | `SafeAlertResourcesFragment` |
| Helplines: 112, 116 006, 116 111, Refuge (UK) | Tap-to-dial intents |
| Safety tips (home, public, phone, emergency) | Non-selectable summary prefs |
| DV survivor guide section | Category + bullet summaries |
| Child guide section | Category + rules OK / not OK |
| Footer: SheGuard (MIT) attribution | `safealert_footer` preference |

| Failure usually means |
|----------------------|
| Crash on navigate | Missing `Bundle` import / fragment class |
| Empty page | `safealert_resources.xml` not packaged in `SafeAlertLib` |

---

## 5. Emergency dashboard integration (SA-10)

**Purpose:** Settings **Safety & emergency** page shows gesture SOS, SafeAlert tile, Emergency information, wireless alerts; adaptive cards survive revisit.

### Launch options

```bash
# Preferred (when exported on build):
adb shell am start -a android.settings.SAFETY_CENTER_SETTINGS

# bmobile fallback — manual navigation:
# Settings → System → Safety & emergency
# (EmergencyDashboardFragment via System grid on neo/custom layouts)

# Direct tile (SafeAlert only):
adb shell am start -n com.android.emergency/com.bmobile.safealert.ui.SafeAlertSettingsEntry
```

**SubSettings via shell** (`com.android.settings/.SubSettings` + `:settings:show_fragment`) often fails with *Permission Denial: not exported* — use manual navigation or homepage search on device.

| Pass criteria |
|---------------|
| No crash opening dashboard |
| **Emergency SOS** (gesture) tile present |
| **SafeAlert** under Apps & services |
| **Emergency information** tile present |
| **Wireless emergency alerts** present |
| Category title clutter removed (hidden category headers) |
| Revisit page → adaptive cards not duplicated / wrong order |

| Failure usually means |
|----------------------|
| Settings FC | Missing imports in `EmergencyDashboardFragment` |
| Cards wrong on 2nd visit | `clearAdaptiveCardLayouts()` not called before re-apply |

---

## 6. Boot persistence (SA-11)

**Purpose:** `SafeAlertBootReceiver` restarts monitoring after reboot when shake was left ON.

**Steps:**

1. Enable **Use shake SOS** in SafeAlert.
2. `adb reboot`
3. After boot, without opening the app:

```bash
adb wait-for-device
sleep 30
adb shell dumpsys activity services com.android.emergency | grep -i ShakeSos
adb shell dumpsys notification | grep -i safealert
```

| Pass criteria |
|---------------|
| `ShakeSosService` running |
| Ongoing **Shake SOS is active** notification |

---

## 7. Setup banner & permissions (SA-12 – SA-13)

### SA-12 — Setup banner states

| State | When | Expected summary |
|-------|------|------------------|
| Incomplete | No contacts and/or missing permissions | `safealert_setup_incomplete` |
| All set | Contacts + core permissions granted | `safealert_setup_ready` |

```bash
adb shell dumpsys package com.android.emergency | grep -A1 "android.permission"
```

Core permissions: `SEND_SMS`, `CALL_PHONE`, `READ_CONTACTS`, `ACCESS_FINE_LOCATION`, `POST_NOTIFICATIONS` (API 33+).

---

### SA-13 — Shake sensitivity

**Purpose:** Seekbar persists and updates threshold without restarting the whole service unnecessarily.

**Steps:** Enable shake SOS → adjust **Shake sensitivity** → check logcat.

| Pass criteria |
|---------------|
| Summary updates (e.g. Sensitive / Medium / Firm) |
| logcat threshold changes OR `Shake monitor already active` (post-fix) |
| Shake still fires at new sensitivity |

---

## 8. Regression & security (SA-14 – SA-16)

### SA-14 — Stop alert preference

While siren is playing (shake or test), **Stop alert** preference becomes visible and enabled.

| Pass criteria |
|---------------|
| Tap stops siren + toast **Alert stopped** |
| Preference hides when siren off |

---

### SA-15 — SELinux / privapp

```bash
adb logcat -d | grep -i "avc.*emergency"
adb shell dumpsys package com.android.emergency | grep -i priv
```

| Pass criteria |
|---------------|
| No new AVC denials for SMS/call/location |
| `SEND_SMS` in privapp whitelist |

---

### SA-16 — Dark mode / revisit UI

**Steps:** Toggle system dark mode → reopen SafeAlert and Resources → revisit emergency dashboard twice.

| Pass criteria |
|---------------|
| No clipped cards; readable contrast |
| Lottie hero renders |
| No duplicate adaptive card corners |

---

## 9. Quick reference — all test IDs

| ID | Name | Type | Pass summary |
|----|------|------|--------------|
| SA-01 | App opens | ADB + UI | No crash; main prefs visible |
| SA-02 | Settings tile | ADB / manual | IA_SETTINGS alias opens SafeAlert |
| SA-03 | Shake service ON | Manual + dumpsys | Foreground service + notification |
| SA-04 | Service dump | ADB | `ShakeSosService` in dumpsys |
| SA-05 | Shake trigger | Manual + logcat | `activating SOS` |
| SA-06 | Repeat shake | Manual + logcat | Second activation after 10 s |
| SA-07 | Test siren / stop | Manual | Siren plays and stops |
| SA-08 | Test SMS | Manual + logcat | Preview + `SMS sent` |
| SA-08b | Test call confirm | Manual | Confirm dialog; dial log |
| SA-09 | Resources page | ADB + manual | Combined guides + footer |
| SA-10 | Emergency dashboard | Manual | Tiles + cards on revisit |
| SA-11 | Reboot persistence | Manual + ADB | Service after reboot |
| SA-12 | Setup banner | Manual | Incomplete / All set |
| SA-13 | Shake sensitivity | Manual | Threshold updates |
| SA-14 | Stop alert | Manual | Stops active siren |
| SA-15 | SELinux / privapp | ADB | No denials; SMS granted |
| SA-16 | Dark mode / revisit | Manual | UI stable |

---

## 10. Build before testing new fixes

```bash
source build/envsetup.sh
lunch lineage_crosshatch-userdebug
m SafeAlertLib EmergencyInfo Settings
adb root && adb remount
adb sync system_ext
adb reboot
```

Re-run **SA-01**, **SA-03** (single accelerometer registration), **SA-05–SA-06**, **SA-11** after flashing.

---

## 11. Known platform limitations (this ROM layout)

| Limitation | Workaround |
|------------|------------|
| `SAFETY_CENTER_SETTINGS` not resolved on some builds | Navigate **System → Safety & emergency** |
| `SubSettings` not exported to `adb shell` | Manual navigation or IA_SETTINGS alias for SafeAlert only |
| Physical shake not automatable | Manual shake or lower sensitivity for SA-05/06 |
| `adb shell am startservice` to ShakeSosService blocked | Enable via in-app toggle |

---

*Last updated: 2026-06-20 — session crosshatch (`8C7Y157K0`)*
