# SafeAlert — Porting to another ROM

## Copy one folder

```
vendor/bmobile/safealert/   →   your ROM (any path)
```

Everything portable lives here:

| Path | Contents |
|------|----------|
| `res/values/strings_safealert.xml` | **All user-visible strings** |
| `res/values/config_safealert.xml` | 112, shake threshold, Maps default off |
| `res/xml/` | Preference screens |
| `src/` | All Java code |
| `hooks/` | Host integration, privapp snippet, verification |
| `wiki/` | Documentation |
| `COMMITS.md` | Multi-repo commit plan |

**No strings in Settings or EmergencyInfo host trees.**

## Host hooks (see `hooks/HOST_INTEGRATION.md`)

1. `inherit-product` → `config.mk`
2. `EmergencyInfo-lib` `static_libs` += `SafeAlertLib`
3. Manifest permissions on `com.android.emergency`
4. Privapp `SEND_SMS` in `com.android.emergency.xml`
5. `EditInfoFragment` → `SafeAlertEmergencyUi.injectEditScreenEntry()`
6. ProGuard keep rule for `com.bmobile.safealert.**`
7. `<queries>` for `com.google.android.apps.maps` (or merge from SafeAlert manifest)

## Settings entry (automatic)

SafeAlert registers an **IA_SETTINGS activity-alias** merged into `com.android.emergency`.
Appears under **Settings → Safety & emergency** without editing the Settings app.

## Emergency information entry (one Java hook)

Inject preference via `SafeAlertEmergencyUi` — **do not** use a full XML RRO overlay
(see `overlay/README.md`).

## Validate

```bash
m SafeAlertLib EmergencyInfo
```

See `hooks/VERIFICATION.md` for on-device tests.

## Multi-repo commits

See `COMMITS.md` for numbered commits across vendor / EmergencyInfo / lineage / frameworks.
