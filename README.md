# ShiftPay 401k (Android)

An Android time-tracking, custom payroll cutoff, recurring shifts, daily quick-add overtime reminder, paycheck deduction, paystub OCR scanner, CSV spreadsheet backup, and 401(k) projection app built with Kotlin, Jetpack Compose, Material 3, and on-device Google ML Kit OCR.

## Direct Download for Android Phone (No Cable Needed)
1. On your Android phone, tap here to download the latest APK (`v1.3.0`):
   **[Download ShiftPay-401k-v1.3.0.apk](https://github.com/martinwitkowski/shiftpay-401k-android/raw/main/releases/ShiftPay-401k-v1.3.0.apk)**
2. Open the downloaded `.apk` file from your phone's notification bar or **Files / Downloads** app.
3. Tap **Update** (your existing logged shifts, rates, and settings are preserved!) or **Install** if installing for the first time.

## Features
- **Daily Check-In Reminder & Quick-Add Overtime Notification**: Choose your reminder time (default **7:00 PM**). Automatically reports how many hours of straight time were added today and shows 3 editable quick-add overtime action buttons (default `+1h OT`, `+2h OT`, `+4h OT`) right in the notification bar — tap to add overtime without opening the app, or dismiss if done.
- **Custom Payroll Periods & Cutoff Time**: Configure Weekly, Bi-Weekly, or Custom Date payroll cycles with an exact cutoff day and time (defaults to **Wednesday at 2:00 PM**). Shifts ending after the cutoff automatically roll into the next payroll period.
- **Recurring Weekly Shifts**: Automatically log your regular weekly schedule (e.g., **Mon–Fri, 7 hours/day**) so you don't have to enter it manually — edit any day for overtime or delete a day off without it coming back.
- **Shift Work Descriptions (250 chars max)**: Tap the bottom of any shift card to jot down what you worked on that day (automatically saved in your CSV backups too).
- **Editable Pay & Deductions**: Regular & overtime rates (default `1.5x` or custom), Federal/Local taxes (`%` or `$`), and **Traditional (pre-tax)**, **Roth (post-tax)**, or **Split** 401(k) deductions.
- **On-Device Check / Paystub Scanner**: Scan a paper or digital paystub via Camera, Gallery, or Paste to calculate and auto-fill deduction percentages.
- **Auto-Backup & Spreadsheet Sync (CSV)**: Excel- and Google Sheets-ready CSV backup on every change + daily 24h WorkManager refresh + Google Drive link/share + CSV Import/Restore.
- **401(k) Projection Calculator**: Compare raising/lowering your 401(k) contribution over 1 year and **10, 15, 20, 30, and 35 years** with a compound growth chart.
