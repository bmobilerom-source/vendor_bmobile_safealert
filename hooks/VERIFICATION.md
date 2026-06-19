# SafeAlert host integration verification

After `m SafeAlertLib EmergencyInfo` and flash, confirm each item.

Multi-repo commit plan: **`../COMMITS.md`**.

## Wiring (build-time)

| Check | Path |
|-------|------|
| Product inherit | `vendor/lineage/config/common.mk` → `vendor/bmobile/safealert/config.mk` |
| Library linked | `packages/apps/EmergencyInfo/Android.bp` → `SafeAlertLib` |
| Permissions | `packages/apps/EmergencyInfo/AndroidManifest.xml` + merged SafeAlert manifest |
| Privapp SMS | `frameworks/base/data/etc/com.android.emergency.xml` |
| Edit screen entry | `EditInfoFragment.java` → `SafeAlertEmergencyUi.injectEditScreenEntry()` |
| Maps visibility | `<queries>` for `com.google.android.apps.maps` |
| ProGuard keep | `packages/apps/EmergencyInfo/proguard.flags` |
| AppCompat theme | `res/values/styles_safealert.xml` — no force-close on open |

## Entry points (device)

1. **Settings → Safety & emergency → SafeAlert**
2. **Emergency information → SafeAlert**

## SheGuard parity (local only)

| Feature | SheGuard | SafeAlert |
|---------|----------|-----------|
| Shake formula | `sqrt(x²+y²+z²) − G` > threshold | Same; user threshold via sensitivity |
| Shake debounce | 1000 ms | Same |
| SOS cooldown | — | 10 s between full activations |
| SOS order | call → SMS/location → siren | Same |
| Location fixes before SMS | 3 updates | Same |
| SMS text | Personalized per contact | `Hey {name}, I need help!...` |
| Cloud push | Firebase | **Removed** |
| Contacts | In-app list | **Emergency Info contacts** |
| Maps links | Google only | OSM default; Google opt-in |
| Emergency dial | `ACTION_CALL` / privileged | `TelecomManager.placeCall()` |

## On-device test script

1. **Emergency information** → add at least one contact with a real mobile number
2. Open **SafeAlert** → grant SMS, phone, location, contacts, notifications
3. **Alert contacts by SMS** ON → **Test alert** → **Send test SMS**
4. **Play loud siren** → **Test siren** → **Stop siren** (or **Stop alert** row)
5. **Call for help** → **Test alert** → **Call 112** (confirm)
6. **Google Maps links** toggle → summary shows example URL change
7. **Use shake SOS** ON → notification; firm shake with other toggles ON
8. Reboot with shake still ON → monitoring restarts

## logcat

```bash
adb logcat -s ShakeSosService SafeAlertHelper EmergencyInfoHostBridge
```

## Known non-goals

- No Firebase / FCM (unlike SheGuard)
- No standalone launcher icon
- Does not replace Settings **Emergency SOS** (power button)
