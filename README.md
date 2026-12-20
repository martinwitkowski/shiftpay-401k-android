# ShiftPay (Android)

An Android shift-tracking, income analytics, 2026 Federal & New York progressive withholding, Year Projection, Monthly Income charts, union dues & paystub OCR scanner, custom payroll cutoff, recurring shifts, daily quick-add overtime reminder, CSV spreadsheet backup, and 401(k) projection app built with Kotlin, Jetpack Compose, Material 3, and on-device Google ML Kit OCR.

## Direct Download for Android Phone (No Cable Needed)
1. On your Android phone, tap here to download the latest APK (`v1.8.0`):
   **[Download ShiftPay-v1.8.0.apk](https://github.com/martinwitkowski/shiftpay-401k-android/raw/main/releases/ShiftPay-v1.8.0.apk)**
2. Open the downloaded `.apk` file from your phone's notification bar or **Files / Downloads** app.
3. Tap **Update** (your existing logged shifts, rates, and settings are preserved!) or **Install** if installing for the first time.

## Features
- **Monthly Income Chart on Main Screen**: Interactive 12-month bar chart right on the **Shift Pay** home screen showing monthly Gross vs. Net and Straight vs. Overtime income, with tap-to-inspect monthly totals and live updates as shifts are added.
- **Year Projection Tab**: Dynamically calculates your projected annual **Net, Gross, Taxes, and 401(k) contributions + estimated 1-year return** from your active pay pace, with 3 live charts (Annual Split Donut Chart, 12-Month Cumulative Actual vs. Projected Trajectory, and Taxes & 401(k) Breakdown Bars).
- **Multiple Shifts Per Day, Overnight Times & Work Locations**: Log split or double shifts on the same day (e.g. `7:00 AM – 2:00 PM` + `5:00 PM – 1:00 AM`), auto-calculate shift hours from start/end times, tag each shift with a **Work Location** (with 1-tap recent site chips & location filter), and export start/end times + locations to CSV.
- **2026 Progressive Federal & New York Tax Engine (Auto Overtime Scaling)**: Uses 2026 IRS Pub 15-T Federal brackets, 2026 NY State brackets, NYC/Yonkers progressive local tax, FICA (Social Security 6.2% + Medicare 1.45%), and NY PFL (0.432%) + NY SDI ($0.60/wk cap) so overtime paychecks automatically scale into higher tax brackets just like real payroll software.
- **Full-Auto Paycheck Scanner**: Scan a paper or digital paystub via Camera, Gallery, or Paste to automatically detect and convert Federal/NY/NYC taxes, FICA, NY PFL/SDI, **Union Dues**, Traditional/Roth 401(k), Health/Medical/Dental/HRA/Annuity/Vacation Fund deductions, and any remaining Net-Pay gap into percentage-based deductions.
- **Daily Check-In Reminder & Quick-Add Overtime Notification**: Customizable reminder time (default **7:00 PM**) showing straight time logged today with 3 editable quick-add OT action buttons (`+1h OT`, `+2h OT`, `+4h OT`).
- **Custom Payroll Periods & Cutoff Time**: Weekly, Bi-Weekly, or Custom Date cycles with exact cutoff day & time (default **Wednesday at 2:00 PM**), including overnight shift cutoff detection.
- **Recurring Weekly Shifts & 250-Char Descriptions**: Auto-log your Mon–Fri schedule (with default start/end times & location) and tap the bottom of any shift card to record location or what you did that shift.
- **Auto-Backup & Spreadsheet Sync (CSV)**: Excel- and Google Sheets-ready CSV backup on every change + daily 24h refresh + Google Drive link/share + CSV Import/Restore.
- **Invest & 401(k) Tab**: Compare raising/lowering your 401(k) contribution over 1 year and **10, 15, 20, 30, and 35 years** with a compound growth chart.
