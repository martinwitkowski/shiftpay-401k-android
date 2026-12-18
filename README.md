# ShiftPay 401k (Android)

An Android time-tracking, paycheck deduction, paystub OCR scanner, CSV spreadsheet backup, and 401(k) projection app built with Kotlin, Jetpack Compose, Material 3, and on-device Google ML Kit OCR.

## Direct Download for Android Phone (No Cable Needed)
1. On your Android phone, tap here to download the latest APK (`v1.1.0`):
   **[Download ShiftPay-401k-v1.1.0.apk](https://github.com/martinwitkowski/shiftpay-401k-android/raw/main/releases/ShiftPay-401k-v1.1.0.apk)**
2. Open the downloaded `.apk` file from your phone's notification bar or **Files / Downloads** app.
3. Tap **Update** (your existing logged hours and settings are preserved!) or **Install** if installing for the first time.

## Features
- **Day-by-Day Time Log**: Track straight time and overtime (default `1.5x`, editable multiplier or custom hourly rate, plus optional per-day rate overrides).
- **Editable Deductions**: Federal taxes (`%` or `$`), Local taxes (`%` or `$`), and **Traditional (pre-tax)**, **Roth (post-tax)**, or **Split** 401(k) deductions.
- **On-Device Check / Paystub Scanner**: Capture a photo with your camera, pick an image from your gallery, or paste digital paystub text to calculate and auto-fill deduction percentages.
- **Auto-Backup & Spreadsheet Sync (CSV)**: Automatically updates an Excel- and Google Sheets-ready `.csv` backup on every change and once per day via WorkManager, with Google Drive file linking, local `Documents/ShiftPay/` safety copy, 1-tap Share CSV, and CSV Import/Restore.
- **401(k) Projection Calculator**: Test raising or lowering your 401(k) contribution to see 1-year savings, per-paycheck take-home impact, and **10, 15, 20, 30, and 35-year** balance projections with a 35-year compound growth chart.
