# SafeAlert Test Run — TEMPLATE

Copy this file to `run-YYYY-MM-DD.md` and fill in all sections.

---

## Run metadata

| Field | Value |
|-------|-------|
| **Date** | YYYY-MM-DD |
| **Tester** | |
| **Device** | crosshatch / other: ______ |
| **ADB serial** | |
| **Build fingerprint** | `adb shell getprop ro.build.fingerprint` |
| **EmergencyInfo** | `adb shell dumpsys package com.android.emergency \| grep versionName` |
| **Settings** | `adb shell dumpsys package com.android.settings \| grep versionName` |
| **Git commits** | safealert: _____ EmergencyInfo: _____ Settings: _____ frameworks/base: _____ |

---

## Summary

| Metric | Value |
|--------|-------|
| **ADB / manual tests** | Pass: __ / Fail: __ / Skip: __ / Manual pending: __ |
| **Pass rate** | __% (count Pass / total executed) |
| **Blocking issues** | |
| **Fixes landed this session** | |
| **Rebuild required** | Yes / No |

---

## Results by test ID

| ID | Result | Notes |
|----|--------|-------|
| SA-01 | Pass / Fail / Skip | |
| SA-02 | | |
| SA-03 | | |
| SA-04 | | |
| SA-05 | | |
| SA-06 | | |
| SA-07 | | |
| SA-08 | | |
| SA-08b | | |
| SA-09 | | |
| SA-10 | | |
| SA-11 | | |
| SA-12 | | |
| SA-13 | | |
| SA-14 | | |
| SA-15 | | |
| SA-16 | | |

---

## Log excerpts (failures / notable)

```
(paste relevant logcat — AndroidRuntime, ShakeSosService, SafeAlertHelper)
```

---

## Next actions

- [ ] Rebuild: `m SafeAlertLib EmergencyInfo Settings`
- [ ] Flash / `adb sync system_ext`
- [ ] Re-test IDs: _______________
- [ ] Manual re-check after flash: SA-05, SA-06, SA-11
