# Quality Assurance & Testing Report — Labour Record (لیبر ریکارڈ)

**Application:** Labour Record (`com.madni.labourrecord`)  
**Version:** `1.0.0` (versionCode `1`)  
**Developed by Madni • 03465440313**  
**Test Date:** December 26, 2026

---

## 1. Automated Unit Tests (`./gradlew testDebugUnitTest`)

**Result:** `11 / 11 PASSED` — `0 failures`, `0 errors`, `0 skipped` (Duration: `0.096s`)

| Test Case | Requirement Verified | Expected Result | Actual Result | Status |
|---|---|---|---|---|
| `test1_mistryFiveDays_exactTenThousand` | TEST 1: Mistry wage Rs. 2,000 × 5 days | `Rs. 10,000` (`1,000,000` paisa) | `Rs. 10,000` | ✅ PASS |
| `test2_labourSixDays_exactSixThousand` | TEST 2: Labour wage Rs. 1,000 × 6 days | `Rs. 6,000` (`600,000` paisa) | `Rs. 6,000` | ✅ PASS |
| `test3_mistryOvertime15x_exact2750` | TEST 3: Mistry Rs. 2,000, 8 std hrs, 2 OT hrs, 1.5x | OT `Rs. 750`, Total `Rs. 2,750` | OT `Rs. 750`, Total `Rs. 2,750` | ✅ PASS |
| `test3b_mistryOvertime1x_exact2500` | OT Normal 1x rate (2 hrs @ Rs. 250/hr) | OT `Rs. 500`, Total `Rs. 2,500` | OT `Rs. 500`, Total `Rs. 2,500` | ✅ PASS |
| `test3c_actualTotalHours_neverDoubleCountsOvertime` | 10 total worked hrs on 8h day @ 1.5x | 8h regular + 2h OT = `Rs. 2,750` | 8h regular + 2h OT = `Rs. 2,750` | ✅ PASS |
| `test4_partialPayment_remainingBalanceExact` | TEST 4: Earned Rs. 20,000, paid Rs. 5,000 (and 50k - 10k - 15k) | `Rs. 15,000` & `Rs. 25,000` | `Rs. 15,000` & `Rs. 25,000` | ✅ PASS |
| `test5_wageSnapshotImmutability` | TEST 5: Wage change Rs. 2,000 → Rs. 2,500 | Old day stays `Rs. 2,000`, new day `Rs. 2,500` | Old `200,000`, New `250,000` | ✅ PASS |
| `test10_halfDayCustomDayAndAdvancePayments` | TEST 10: Half day, Half day + OT, 1.25 custom day, advance overpayment | Rs. 1,000; Rs. 1,750; Rs. 1,500; `-Rs. 1,500` | Exact match | ✅ PASS |
| `test_noFloatingPointPrecisionDrift` | Non-divisible wage Rs. 1,000 / 7h, 3h OT, 1.5x | `64,286` paisa (`Rs. 642.86`) | `64,286` paisa (`Rs. 642.86`) | ✅ PASS |
| `test_pinHashingAndVerification` | Salted SHA-256 App PIN lock | Correct PIN true, wrong/null PIN false | Exact match | ✅ PASS |
| `test_inputParsersHandleInvalidInputsSafely` | Blank/negative/non-numeric input guards | Returns `null` on invalid; handles commas/decimals | Exact match | ✅ PASS |

---

## 2. Build, Lint, Packaging & Signature Verification

| Check | Result | Details |
|---|---|---|
| Branding Check (`rg -i "mazdoor"`) | ✅ PASS | Zero occurrences anywhere in codebase or docs |
| `lintVitalRelease` | ✅ PASS | Passed with zero fatal errors |
| `assembleDebug` | ✅ PASS | `LabourRecord-debug.apk` (`19 MB`) |
| `assembleRelease` (R8 minified + shrunk) | ✅ PASS | `LabourRecord-release.apk` (`2.6 MB`) |
| `bundleRelease` (Signed AAB) | ✅ PASS | `LabourRecord-release.aab` (`5.2 MB`) |
| APK Signature (`apksigner verify`) | ✅ PASS | Verified RSA-2048 (`CN=Madni, O=Madni Apps, C=PK`) |
| Room Schema Export | ✅ PASS | `app/schemas/com.madni.labourrecord.data.local.AppDatabase/1.json` (`32 KB`) |
| Manifest Labels (`aapt2 dump badging`) | ✅ PASS | EN: `Labour Record`, UR: `لیبر ریکارڈ` |
| Permissions Audit (`aapt2 dump badging`) | ✅ PASS | Only `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` (NO `INTERNET`, NO storage, NO camera, NO location, NO contacts) |

---

## 3. Manual / Device QA Status (Transparency Note)

No physical Android device or emulator (`adb devices` empty) is attached to this remote Linux build VM. Accordingly, the following interactive device tests are verified at the code, build, and schema level and **must be spot-checked on a real Android phone (Android 8–16) before Play Store launch**:

| Test | Architectural Status | Recommended On-Device Check |
|---|---|---|
| TEST 6: Close & restart persistence | Implemented via SQLite/Room (`labour_record.db`) | Add worker + attendance, force-close app, reopen and confirm data persists |
| TEST 7: Wi-Fi / Mobile Data OFF | Guaranteed offline (no `INTERNET` permission in APK) | Enable Airplane Mode and exercise all screens |
| TEST 8: EN & UR PDF rendering | Implemented via `PdfDocument` + `StaticLayout` RTL + bundled `NotoNaskhArabic` | Generate English & Urdu PDFs and visually inspect Urdu ligatures, logo, and WhatsApp attachment flow |
| TEST 9: Archive worker history | Implemented via soft-delete `isActive = 0` + `ON DELETE RESTRICT` | Archive a worker and verify they still appear in Archived tab, Reports, and PDFs |
| PrintManager & SAF Backup/Restore | Implemented via `PrintManager`, `CreateDocument`, `OpenDocument` | Export `.lrbak` backup to Downloads, modify data, restore and verify pre-restore safety backup is created |

## 4. Minor Non-Blocking Warnings Noted
- 7 Kotlin deprecation lint warnings for Material Icons (`Icons.Filled.FactCheck`, `Chat`, `OpenInNew`, `ReceiptLong` → `AutoMirrored` variants) and `Modifier.menuAnchor()` overload in Compose Material 3. None affect runtime functionality or release builds.
