# Overlay removed

The EmergencyInfo RRO overlay (`SafeAlertEmergencyInfoOverlay`) was removed.

**Reason:** Full XML replacement could not link host resources at aapt2 build time without fragile workarounds.

**Replacement:** `SafeAlertEmergencyUi.injectEditScreenEntry()` in
`packages/apps/EmergencyInfo/src/com/android/emergency/edit/EditInfoFragment.java`
(one Java hook documented in `hooks/HOST_INTEGRATION.md`).
