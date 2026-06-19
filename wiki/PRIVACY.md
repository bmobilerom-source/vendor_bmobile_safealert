# SafeAlert — Privacy

SafeAlert is designed **not to collect data**.

## No network telemetry

- No `INTERNET` permission in SafeAlert
- No Firebase, Analytics, or crash reporting
- No cloud account or login

## Local storage only

- Toggle settings stored in device **SharedPreferences**
- Uses existing **Emergency information** contacts (local)

## When data leaves the device

Only when **you trigger an alert** and enabled features run:

| Action | Data sent | Where |
|--------|-----------|-------|
| SMS alert | Message + location link | Your mobile network → chosen contacts |
| Call 112 | Voice call | Emergency network |
| Siren | Sound | Local only |

## Location links

- **Default:** OpenStreetMap URLs (no Google unless you opt in and Maps is installed)
- Location fix uses Android **LocationManager** (GPS); no Google Play Services SDK

## Compared to original SheGuard

Original SheGuard used Firebase Auth, Firestore, FCM, and client-side service accounts. **All removed** in SafeAlert.
