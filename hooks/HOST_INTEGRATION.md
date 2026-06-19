# SafeAlert host integration (minimal — outside vendor/bmobile/safealert/)

Copy **`vendor/bmobile/safealert/`** to your ROM, then apply **only** these host hooks.

Full verification: **`VERIFICATION.md`**. Multi-repo commits: **`../COMMITS.md`**.

## 1. Product makefile

**Repo:** `vendor/lineage` (`android_vendor_lineage`)

```makefile
$(call inherit-product-if-exists, vendor/bmobile/safealert/config.mk)
```

`config.mk` registers the Soong namespace (`PRODUCT_SOONG_NAMESPACES`).

## 2. EmergencyInfo — link library

**Repo:** `packages/apps/EmergencyInfo`

`Android.bp` → `EmergencyInfo-lib`:

```bp
static_libs: [
    ...
    "SafeAlertLib",
],
```

## 3. EmergencyInfo — permissions

**Repo:** `packages/apps/EmergencyInfo`

In `AndroidManifest.xml` (if not already present from merge):

```xml
<uses-permission android:name="android.permission.SEND_SMS"/>
<uses-permission android:name="android.permission.ACCESS_FINE_LOCATION"/>
<uses-permission android:name="android.permission.ACCESS_COARSE_LOCATION"/>
<uses-permission android:name="android.permission.POST_NOTIFICATIONS"/>
<uses-permission android:name="android.permission.FOREGROUND_SERVICE_SPECIAL_USE"/>
```

Maps package visibility (Android 11+):

```xml
<queries>
    <package android:name="com.google.android.apps.maps" />
</queries>
```

## 4. Privapp whitelist

**Repo:** `frameworks/base`

Merge `hooks/privapp-com.android.emergency.snippet.xml` into
`data/etc/com.android.emergency.xml` for `com.android.emergency`.

## 5. EmergencyInfo — edit screen entry

**Repo:** `packages/apps/EmergencyInfo`

In `src/com/android/emergency/edit/EditInfoFragment.java`, end of `onCreatePreferences()`:

```java
import com.bmobile.safealert.ui.SafeAlertEmergencyUi;
// ...
SafeAlertEmergencyUi.injectEditScreenEntry(getPreferenceScreen());
```

## 6. ProGuard

**Repo:** `packages/apps/EmergencyInfo`

In `proguard.flags`:

```
-keep class com.bmobile.safealert.** { *; }
```

## 7. No Settings app edits

- **All strings** → `vendor/bmobile/safealert/res/values/strings_safealert.xml`
- **Settings → Safety & emergency** → SafeAlert `activity-alias` (SafeAlert manifest)
- **Emergency information** → Java hook above (not RRO)

## Build

```bash
m SafeAlertLib EmergencyInfo
```
