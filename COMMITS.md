# SafeAlert — multi-repo commit series

**Unified commit title (all repos):**

```
SafeAlert: local shake/SMS SOS with sensitivity and emergency dashboard
```

Apply commits **in order** (1 → 5). Each repo uses the **same subject line**;
the body references this series and its position.

---

## Commit 1/5 — SafeAlert module (vendor tree)

| Field | Value |
|-------|--------|
| **Path in tree** | `vendor/bmobile/safealert/` |
| **Git status** | Local vendor tree (not a separate `repo` project today) |
| **Recommended remote** | `android_vendor_lineage` under `vendor/bmobile/safealert/` |
| **Files** | Entire `vendor/bmobile/safealert/` directory |

### Commands

```bash
git add vendor/bmobile/safealert/
git commit -m "$(cat <<'EOF'
SafeAlert: local shake/SMS SOS with sensitivity and emergency dashboard

Commit 1/5 — SafeAlert portable module (vendor/bmobile/safealert/).

Adds SafeAlertLib merged into com.android.emergency: SheGuard-aligned shake
SOS (MIT), adjustable sensitivity, reliable foreground monitoring, local SMS
with OSM-default location links, optional siren and 112 call, EU helplines,
DV/child guides, adaptive-card settings UI, and developer wiki.

No Firebase or cloud. See vendor/bmobile/safealert/COMMITS.md for commits 2–5.

EOF
)"
```

---

## Commit 2/5 — EmergencyInfo host integration

| Field | Value |
|-------|--------|
| **Path in tree** | `packages/apps/EmergencyInfo/` |
| **Remote** | `https://github.com/LineageOS/android_packages_apps_EmergencyInfo` |

### Files changed

- `Android.bp` — `SafeAlertLib` in `EmergencyInfo-lib` static_libs
- `AndroidManifest.xml` — SOS permissions; `<queries>` for Google Maps
- `proguard.flags` — keep `com.bmobile.safealert.**`
- `src/com/android/emergency/edit/EditInfoFragment.java` — `SafeAlertEmergencyUi.injectEditScreenEntry()`

### Commands

```bash
cd packages/apps/EmergencyInfo
git add Android.bp AndroidManifest.xml proguard.flags \
  src/com/android/emergency/edit/EditInfoFragment.java
git commit -m "$(cat <<'EOF'
SafeAlert: local shake/SMS SOS with sensitivity and emergency dashboard

Commit 2/5 — EmergencyInfo host integration.

Links SafeAlertLib, merges permissions and Maps package visibility,
keeps SafeAlert classes in release builds, injects SafeAlert entry on
the Emergency information edit screen.

Depends on: Commit 1/5 (vendor/bmobile/safealert/).
Repo: packages/apps/EmergencyInfo

EOF
)"
```

---

## Commit 3/5 — Product inherit

| Field | Value |
|-------|--------|
| **Path in tree** | `vendor/lineage/` |
| **Remote** | `https://github.com/bmobilerom-source/android_vendor_lineage` |

### Files changed

- `config/common.mk` — `inherit-product` for `vendor/bmobile/safealert/config.mk`

### Commands

```bash
cd vendor/lineage
git add config/common.mk
git commit -m "$(cat <<'EOF'
SafeAlert: local shake/SMS SOS with sensitivity and emergency dashboard

Commit 3/5 — product makefile inherit.

Registers SafeAlert Soong namespace via vendor/bmobile/safealert/config.mk.

Depends on: Commit 1/5. See vendor/bmobile/safealert/COMMITS.md.

Repo: vendor/lineage (android_vendor_lineage)

EOF
)"
```

---

## Commit 4/5 — Privapp SMS whitelist

| Field | Value |
|-------|--------|
| **Path in tree** | `frameworks/base/` |
| **Remote** | `https://github.com/bmobilerom-source/android_frameworks_base` |

### Files changed

- `data/etc/com.android.emergency.xml` — `android.permission.SEND_SMS` for `com.android.emergency`

**Important:** Commit **only** this file. Do not include unrelated `frameworks/base` changes.

### Commands

```bash
cd frameworks/base
git add data/etc/com.android.emergency.xml
git commit -m "$(cat <<'EOF'
SafeAlert: local shake/SMS SOS with sensitivity and emergency dashboard

Commit 4/5 — privapp SMS for com.android.emergency.

Allows EmergencyInfo (hosting SafeAlertLib) to send distress SMS to
emergency contacts as a privileged app.

Depends on: Commits 1–3. See vendor/bmobile/safealert/COMMITS.md.

Repo: frameworks/base (android_frameworks_base)

EOF
)"
```

---

## Commit 5/5 — Settings emergency dashboard

| Field | Value |
|-------|--------|
| **Path in tree** | `packages/apps/Settings/` |
| **Remote** | `https://github.com/LineageOS/android_packages_apps_Settings` (or bmobile fork) |

### Files changed

- `res/xml/emergency_settings.xml` — Lottie hero, intro, SOS/apps/alerts categories
- `res/values/strings.xml` — emergency dashboard strings
- `src/com/android/settings/emergency/EmergencyDashboardFragment.java` — IA_SETTINGS tile grouping, adaptive cards
- `src/com/android/settings/widget/AdaptivePreferenceCardHelper.java` — reset card layouts before re-apply

### Commands

```bash
cd packages/apps/Settings
git add res/xml/emergency_settings.xml res/values/strings.xml \
  src/com/android/settings/emergency/EmergencyDashboardFragment.java \
  src/com/android/settings/widget/AdaptivePreferenceCardHelper.java
git commit -m "$(cat <<'EOF'
SafeAlert: local shake/SMS SOS with sensitivity and emergency dashboard

Commit 5/5 — Safety & emergency dashboard polish.

Groups SafeAlert and Emergency information IA_SETTINGS tiles under Apps &
services, adds Lottie hero and adaptive cards, fixes card re-apply on
dashboard revisit.

Depends on: Commit 1/5 (SafeAlert IA_SETTINGS alias). See COMMITS.md.

Repo: packages/apps/Settings

EOF
)"
```

---

## Series summary

| # | Repo path | Remote (bmobile / upstream) |
|---|-----------|----------------------------|
| 1 | `vendor/bmobile/safealert/` | Local / vendor_lineage subtree |
| 2 | `packages/apps/EmergencyInfo` | LineageOS/android_packages_apps_EmergencyInfo |
| 3 | `vendor/lineage` | bmobilerom-source/android_vendor_lineage |
| 4 | `frameworks/base` | bmobilerom-source/android_frameworks_base |
| 5 | `packages/apps/Settings` | LineageOS/android_packages_apps_Settings |

## Post-commit validation

```bash
m SafeAlertLib EmergencyInfo Settings
adb logcat -s ShakeSosService SafeAlertHelper
```

Full on-device script: `hooks/VERIFICATION.md`

## Gerrit

Topic: `safealert-sos-integration` — link all five commits or use the same `Change-Id` footer if your workflow requires it.
