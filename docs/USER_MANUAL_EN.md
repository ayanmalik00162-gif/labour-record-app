# User Manual (English) — Labour Record

**Tagline:** Smart Labour Management & Wage Records  
**Developed by Madni • 03465440313**

---

## Main Daily Workflow
**ADD WORKER → SET DAILY WAGE → MARK WORKING DAYS → AUTOMATIC HISAB → RECORD PAYMENTS → GENERATE PDF → SHARE ON WHATSAPP**

---

## 1. Dashboard
Shows real-time offline totals:
- **Total Mistries**, **Total Labour**, **Workers Present Today**, **Today's Cost**
- **Total Overtime Hours**, **Total Paid**, **Total Outstanding**, **Current Month Expenses**
- **Monthly Expense Trend** & **Worker-wise Earnings** charts
- Quick top-right **EN / اردو** button to switch language and RTL/LTR instantly.

## 2. Add, Edit & Archive Workers
1. Tap **Add Worker**.
2. Enter Full Name, optional Father's Name & Mobile, choose **Mistry / Labour / Other**.
3. Set each worker's individual **Daily Wage** (e.g., Mistry A = Rs. 2,000, Mistry B = Rs. 1,800, Labour A = Rs. 1,000) and **Standard Hours** (default `8`).
4. To remove a worker, tap **Archive Worker**. This **never deletes** past attendance, payments, or reports — all history stays preserved under the **Archived** tab and can be reactivated anytime.
5. Changing a worker's daily wage creates a **Wage History** entry and **never changes previous attendance calculations**.

## 3. Daily Attendance & Overtime Calculator
1. Tap **Attendance** and pick a date.
2. Tap **Full Day (1.0)**, **Half Day (0.5)**, or enter a **Custom** value.
3. Choose Overtime mode:
   - **Additional OT Hrs**: Extra hours on top of regular day (e.g., 2 hrs OT on 1 full day).
   - **Total Worked Hrs**: Enter total hours worked (e.g., 10 total hrs on an 8-hour day automatically splits into 8 regular + 2 OT — never double-counted!).
4. Pick OT multiplier (`1x`, `1.5x`, `2x`, or custom).
5. Select multiple workers and tap **Save Attendance** to mark everyone in one go.
6. Duplicate entries for the same worker and date are prevented. Editing an existing record asks for confirmation and saves an **Edit History** audit log.

## 4. Automatic Hisab & Reports
- **Daily Hisab**, **Weekly Report**, **Monthly Report**, **Yearly Report**, and **Custom Range**.
- Filter by **All / Paid / Unpaid / Partially Paid**.
- Tap any worker card to open their full account ledger (`Date | Days | OT | Wage | Earned | Paid | Balance`).

## 5. Payments & Receipts
1. Tap **Payments → Record Payment**.
2. Choose Worker, Date, Amount, Type (**Regular / Advance**), Method (**Cash / Bank / Other**), optional Reference No. & Notes.
3. If an identical payment exists on the same date, the app warns you before saving.
4. Every payment receives a unique **Receipt No.** and can be shared as a PDF receipt.

## 6. PDF Reports & WhatsApp Sharing
1. Tap **PDF Reports**.
2. Select **Individual Worker Statement** or **Company Summary Report**, Date Range, and PDF Language (**English** or **اردو**).
3. Tap **Generate PDF**, then use:
   - **Download PDF** (saves to `Downloads/LabourRecord/`)
   - **WhatsApp Share** (opens WhatsApp so you review and confirm sending manually)
   - **Share PDF** / **Other Apps Share**
   - **Print PDF** (Android PrintManager)

## 7. Backup & Restore
1. Go to **Backup & Restore**.
2. Tap **Create Backup** for an instant checksum-verified `.lrbak` local backup.
3. Use **Export to Storage** / **Import from Storage** to save backups to Google Drive, SD card, or another phone.
4. **Automatic Daily Local Backup** is enabled by default.
5. Restoring automatically creates a **safety backup** of your existing data first.

## 8. Settings & Security
- Switch **English / اردو** and **Light / Dark / System** mode.
- Set Company Name, Contractor Name, Phone, Address, and **Company Logo** (shown on PDFs!).
- Configure Currency Symbol (`Rs.`), Default Working Hours (`8`), and Default OT Multiplier.
- Enable **App PIN Lock** (4-digit salted SHA-256 hash stored locally).
- View **About App** / **Application Information** for developer support (`Developed by Madni • 03465440313`).
