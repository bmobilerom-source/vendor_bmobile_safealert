# SafeAlert — Test Results Archive

Save one file per on-device test session in this folder.

## Naming convention

```
run-YYYY-MM-DD.md          # e.g. run-2026-06-20.md
run-YYYY-MM-DD-v2.md       # second pass same day (after rebuild/flash)
```

## How to record a run

1. Copy [TEMPLATE-run.md](TEMPLATE-run.md) → `run-YYYY-MM-DD.md`
2. Fill in device, build fingerprint, package versions, commit hashes
3. Run [../06-adb-test-matrix.md](../06-adb-test-matrix.md) — mark each test ID Pass / Fail / Skip / Manual
4. Paste logcat excerpts for failures only
5. List blocking issues and next actions
6. Add a row to the index table below

## Index of runs

| Date | File | Pass rate | Device | Notes |
|------|------|-----------|--------|-------|
| 2026-06-20 | [run-2026-06-20.md](run-2026-06-20.md) | 10/13 automated+manual | crosshatch | First full ADB matrix; service triple-start found |

## Related

- Test procedures: [../06-adb-test-matrix.md](../06-adb-test-matrix.md)
- logcat & known failures: [../02-debug-guide.md](../02-debug-guide.md)
- Code review: [../05-code-review-checklist.md](../05-code-review-checklist.md)
