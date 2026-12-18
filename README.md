# ShiftPay 401k (Android)

An Android time-tracking, 2026 Federal & New York progressive withholding, union dues & paystub OCR scanner, custom payroll cutoff, recurring shifts, daily quick-add overtime reminder, CSV spreadsheet backup, and 401(k) projection app built with Kotlin, Jetpack Compose, Material 3, and on-device Google ML Kit OCR.

## Direct Download for Android Phone (No Cable Needed)
1. On your Android phone, tap here to download the latest APK (`v1.4.2`):
   **[Download ShiftPay-401k-v1.4.2.apk](https://github.com/martinwitkowski/shiftpay-401k-android/raw/main/releases/ShiftPay-401k-v1.4.2.apk)**
2. Open the downloaded `.apk` file from your phone's notification bar or **Files / Downloads** app.
3. Tap **Update** (your existing logged shifts, rates, and settings are preserved!) or **Install** if installing for the first time.

## Features
- **2026 Progressive Federal & New York Tax Engine (Auto Overtime Scaling)**: Uses 2026 IRS Pub 15-T Federal brackets, 2026 NY State brackets, NYC/Yonkers progressive local tax, FICA (Social Security 6.2% + Medicare 1.45%), and NY PFL (0.432%) + NY SDI ($0.60/wk cap) so overtime paychecks automatically scale into higher tax brackets just like real payroll software.
- **Full-Auto Paycheck Scanner**: Scan a paper or digital paystub via Camera, Gallery, or Paste to automatically detect and convert Federal/NY/NYC taxes, FICA, NY PFL/SDI, **Union Dues**, Traditional/Roth 401(k), Health/Medical/Dental/Annuity/Vacation Fund deductions, and any remaining Net-Pay gap into percentage-based deductions.
- **Daily Check-In Reminder & Quick-Add Overtime Notification**: Customizable reminder time (default **7:00 PM**) showing straight time logged today with 3 editable quick-add OT action buttons (`+1h OT`, `+2h OT`, `+4h OT`).
- **Custom Payroll Periods & Cutoff Time**: Weekly, Bi-Weekly, or Custom Date cycles with exact cutoff day & time (default **Wednesday at 2:00 PM**).
- **Recurring Weekly Shifts & 250-Char Descriptions**: Auto-log your Mon–Fri schedule and tap the bottom of any shift card to record what you did that day.
- **Auto-Backup & Spreadsheet Sync (CSV)**: Excel- and Google Sheets-ready CSV backup on every change + daily 24h refresh + Google Drive link/share + CSV Import/Restore.
- **401(k) Projection Calculator**: Compare raising/lowering your 401(k) contribution over 1 year and **10, 15, 20, 30, and 35 years** with a compound growth chart.
