# SafeAlert file manifest

## vendor/bmobile/safealert/ — copy this entire tree to port

### Build & config
- Android.bp
- AndroidManifest.xml
- config.mk
- proguard.flags
- NOTICE
- UPSTREAM
- FILES.md
- COMMITS.md

### Hooks
- hooks/HOST_INTEGRATION.md
- hooks/VERIFICATION.md
- hooks/privapp-com.android.emergency.snippet.xml

### Overlay (deprecated — see overlay/README.md)
- overlay/README.md

### Wiki
- wiki/README.md
- wiki/FIRST_SCREEN.md
- wiki/FEATURES.md
- wiki/PRIVACY.md
- wiki/ARCHITECTURE.md
- wiki/DEVELOPER_GUIDE.md
- wiki/ATTRIBUTION.md
- wiki/USER_GUIDE_DV_SURVIVOR.md
- wiki/USER_GUIDE_CHILD.md
- wiki/PORTING.md

### Source (Java)
- src/com/bmobile/safealert/SafeAlertBootReceiver.java
- src/com/bmobile/safealert/prefs/SafeAlertPreferences.java
- src/com/bmobile/safealert/location/LocationLinkHelper.java
- src/com/bmobile/safealert/host/EmergencyInfoHostBridge.java
- src/com/bmobile/safealert/alert/SafeAlertHelper.java
- src/com/bmobile/safealert/service/ShakeSosService.java
- src/com/bmobile/safealert/ui/SafeAlertSettingsActivity.java
- src/com/bmobile/safealert/ui/SafeAlertPreferenceFragment.java
- src/com/bmobile/safealert/ui/SafeAlertEmergencyUi.java
- src/com/bmobile/safealert/ui/SafeAlertAdaptiveCardHelper.java
- src/com/bmobile/safealert/ui/SafeAlertResourcesFragment.java

### Resources
- res/values/strings_safealert.xml
- res/values/config_safealert.xml
- res/values/colors_safealert.xml
- res/values/styles_safealert.xml
- res/xml/safealert_preferences.xml
- res/xml/safealert_resources.xml
- res/layout/safealert_settings_activity.xml
- res/layout/safealert_status_card.xml
- res/drawable/safealert_ic_settings.xml

## Host edits (outside vendor/bmobile/safealert/)

| File | Change |
|------|--------|
| `vendor/lineage/config/common.mk` | inherit `vendor/bmobile/safealert/config.mk` |
| `packages/apps/EmergencyInfo/Android.bp` | `SafeAlertLib` in `EmergencyInfo-lib` |
| `packages/apps/EmergencyInfo/AndroidManifest.xml` | permissions + Maps `<queries>` |
| `packages/apps/EmergencyInfo/proguard.flags` | keep `com.bmobile.safealert.**` |
| `packages/apps/EmergencyInfo/.../EditInfoFragment.java` | `SafeAlertEmergencyUi.injectEditScreenEntry()` |
| `frameworks/base/data/etc/com.android.emergency.xml` | privapp `SEND_SMS` |
| `packages/apps/Settings/res/xml/emergency_settings.xml` | Safety & emergency dashboard layout |
| `packages/apps/Settings/res/values/strings.xml` | Emergency dashboard strings |
| `packages/apps/Settings/.../EmergencyDashboardFragment.java` | IA_SETTINGS tile grouping |
| `packages/apps/Settings/.../AdaptivePreferenceCardHelper.java` | Card layout reset on re-apply |

## Not modified for SafeAlert core

- Other `packages/apps/Settings/` files — SafeAlert entry is IA_SETTINGS alias only (no Settings strings for SafeAlert itself)
