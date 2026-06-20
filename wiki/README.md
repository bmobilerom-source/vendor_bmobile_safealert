# SafeAlert

SafeAlert is a portable, local-only emergency SOS module integrated into **Emergency information** on bmobile LineageOS builds.

## What it solves

- Discreet **shake-triggered** alerts when dialling or speaking may be unsafe
- **SMS with location link** to emergency contacts (OpenStreetMap by default)
- Optional **loud siren** and **112** call
- **EU helplines** (112, 116 006, 116 111) and offline safety tips
- **No cloud**, no account, no analytics

## Open SafeAlert

- **Settings → Safety & emergency → SafeAlert** (IA_SETTINGS activity-alias in SafeAlert manifest)
- **Emergency information → SafeAlert** (`SafeAlertEmergencyUi` Java hook in `EditInfoFragment`)

## Documentation

| Guide | File |
|-------|------|
| Feature list | [FEATURES.md](FEATURES.md) |
| Privacy | [PRIVACY.md](PRIVACY.md) |
| DV survivor manual | [USER_GUIDE_DV_SURVIVOR.md](USER_GUIDE_DV_SURVIVOR.md) |
| Child guide | [USER_GUIDE_CHILD.md](USER_GUIDE_CHILD.md) |
| Developers | [DEVELOPER_GUIDE.md](DEVELOPER_GUIDE.md) |
| Architecture | [ARCHITECTURE.md](ARCHITECTURE.md) |
| Main settings screen | [FIRST_SCREEN.md](FIRST_SCREEN.md) |
| Attribution | [ATTRIBUTION.md](ATTRIBUTION.md) |
| Porting | [PORTING.md](PORTING.md) |
| Host hooks | [../hooks/HOST_INTEGRATION.md](../hooks/HOST_INTEGRATION.md) |
| Verification | [../hooks/VERIFICATION.md](../hooks/VERIFICATION.md) |
| ADB test matrix | [ADB_TEST_MATRIX.md](ADB_TEST_MATRIX.md) |
| Test run archive | [test-results/](test-results/) |
| Multi-repo commits | [../COMMITS.md](../COMMITS.md) |

## Attribution

Shake SOS logic adapted from [SheGuard](https://github.com/Mahmud0808/SheGuard) (MIT). See [ATTRIBUTION.md](ATTRIBUTION.md).
