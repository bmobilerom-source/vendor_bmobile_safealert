# SafeAlert — Main settings screen (first page)

This document describes the **primary SafeAlert settings screen** (`safealert_preferences.xml`),
shown when the user opens **Settings → Safety & emergency → SafeAlert** or the Emergency
information entry.

## Screen layout (top → bottom)

| Order | Key | Type | Visible | Purpose |
|-------|-----|------|---------|---------|
| −1000 | `safealert_illustration` | Lottie (`IllustrationPreference`) | Always | Hero animation (`safealert_hero.json`) |
| −100 | `safealert_intro` | Non-selectable preference | Always | **How it works** — one-line product summary |
| −90 | `safealert_setup_banner` | Non-selectable preference | Always | **Setup status** — contacts + permissions gate |
| −80 | `safealert_stop_alert` | Action preference | When siren playing | **Stop alert** — silences active siren |
| 10 | `safealert_triggers_category` | Category | Always | **SOS triggers** — shake, SMS, siren, call, maps |
| 20 | `safealert_actions_category` | Category | Always | **Test & verify** — dry-run SMS/siren/call |
| 30 | `safealert_resources` | Navigation preference | Always | Opens combined guides & helplines page |

## Combined resources page (`safealert_resources.xml`)

Opened from the main screen. Contains:

| Section | Content |
|---------|---------|
| Hero | Lottie (`safealert_helplines_hero.json`) |
| Intro | Page summary |
| Numbers | 112, 116 006, 116 111, UK Refuge — tap to dial |
| Safety tips | Four practical tips |
| Safety guide | DV survivor guide (inline paragraphs) |
| Help for kids | Child guide (inline paragraphs) |
| Footer | SheGuard (MIT) attribution |

Fragment: `SafeAlertResourcesFragment`

## SOS triggers category (detail)

| Key | Control | Default | Notes |
|-----|---------|---------|-------|
| `safealert_shake_enabled` | Switch | Off | Starts `ShakeSosService` foreground monitor |
| `safealert_shake_sensitivity` | SeekBar 0–100 | 70 | Hidden when shake off; higher = easier to trigger |
| `safealert_sms_enabled` | Switch | Off | SMS to Emergency Info contacts with location link |
| `safealert_siren_enabled` | Switch | Off | Looping alarm during SOS |
| `safealert_call_enabled` | Switch | Off | Dials configured emergency number (default 112) |
| `safealert_use_google_maps_links` | Switch | Off | OSM default; Google Maps URL when installed + opted in |

## Adaptive cards

Root header rows (`intro`, `setup_banner`, `stop_alert`) and each category’s children are
styled by `SafeAlertAdaptiveCardHelper` (appsec-style grouped cards, light + `drawable-night`
backgrounds).

Card layouts live under `res/layout/safealert_adaptive_preference_card_*.xml`.

## Runtime updates

`SafeAlertPreferenceFragment` refreshes on `onResume`:

- **Setup banner** — title + summary from `EmergencyInfoHostBridge` + permission state
- **Stop alert** — visible only while `SafeAlertHelper.isSirenPlaying()`
- **Shake sensitivity** — visible only when shake SOS is enabled
- **Maps toggle** — summary shows live example URL (OSM vs Google)
- **Shake service** — `syncShakeService()` ensures monitor matches toggle

## Related files

| File | Role |
|------|------|
| `res/xml/safealert_preferences.xml` | Screen structure |
| `res/values/strings_safealert.xml` | Copy for intro, setup, toggles |
| `src/.../SafeAlertPreferenceFragment.java` | Bindings + live state |
| `src/.../SafeAlertAdaptiveCardHelper.java` | Card grouping |
| `res/layout/safealert_settings_activity.xml` | Toolbar + fragment container |
| `res/values/styles_safealert.xml` | AppCompat day/night theme |

## UX guidelines for edits

1. **Do not duplicate the screen title** in `safealert_intro` — the toolbar already shows “SafeAlert”.
2. Keep **setup status** actionable in copy (“add contacts… grant permissions”) not vague.
3. **Stop alert** must stay above categories when visible so users can silence quickly.
4. **Sensitivity** stays inside triggers category, directly under shake toggle.
5. Re-run `SafeAlertAdaptiveCardHelper.apply()` after any visibility change.
