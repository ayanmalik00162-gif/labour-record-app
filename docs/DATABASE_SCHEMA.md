# Database Schema — Labour Record (لیبر ریکارڈ)

**Engine:** SQLite via AndroidX Room (`labour_record.db`, Schema Version `1`)  
**Developed by Madni • 03465440313**

## Precision & Integrity Guarantees
- **No floating-point currency:** All money values are stored as exact `INTEGER` **paisa** (`1 PKR = 100 paisa`).
- **No floating-point days:** Working days are scaled by `1000` (`1.0 day = 1000`, `0.5 day = 500`, `1.25 day = 1250`).
- **Time stored in minutes:** Standard hours and overtime are stored in integer minutes (`8 hrs = 480`, `1.5 hrs = 90`).
- **Overtime multiplier in basis points:** Scaled by `100` (`1x = 100`, `1.5x = 150`, `2x = 200`).
- **Historical wage immutability:** Every `attendance` row snapshots `dailyWagePaisaSnapshot`, `standardHoursMinutesSnapshot`, `hourlyRatePaisaSnapshot`, and `overtimeMultiplierBpsSnapshot`. Changing a worker's wage NEVER alters past records.
- **No permanent worker deletion:** Removing a worker uses `isActive = 0` (Archive/Deactivate). All foreign keys use `ON DELETE RESTRICT` for financial tables.
- **Duplicate prevention:**
  - `attendance` has a **UNIQUE index** on `(workerId, date)`.
  - `payments` has **UNIQUE indices** on `receiptNumber` and `idempotencyKey`, plus a duplicate check warning on `(workerId, paymentDate, amountPaisa)`.

## Relational Diagram
```mermaid
erDiagram
    workers ||--o{ wage_history : "tracks changes"
    workers ||--o{ attendance : "daily records"
    workers ||--o{ payments : "payment ledger"
    workers ||--o{ attendance_audit_log : "edit history"
    attendance ||--o| overtime : "1:1 overtime detail"
```

## Tables Summary

| Table | Purpose | Key Constraints |
|---|---|---|
| `contractors` | Contractor & company branding details (name, phone, address, logo path) | PK `id` |
| `workers` | Worker master records (`MISTRY`, `LABOUR`, `OTHER`), current wage, archive status | PK `id`, Indexed `fullName`, `workerType`, `isActive`, `mobileNumber` |
| `wage_history` | Immutable audit trail of every daily wage / standard hours change | PK `id`, FK `workerId` (`RESTRICT`) |
| `attendance` | Daily attendance with immutable wage & overtime snapshot | PK `id`, FK `workerId` (`RESTRICT`), **UNIQUE `(workerId, date)`** |
| `overtime` | Dedicated overtime tracking (`ADDITIONAL_OVERTIME` or `ACTUAL_TOTAL_HOURS`) | PK `id`, **UNIQUE `attendanceId`** (`CASCADE`), FK `workerId` (`RESTRICT`) |
| `attendance_audit_log` | Tracks every confirmed edit to an existing attendance entry | PK `id`, Indexed `attendanceId`, `workerId` |
| `payments` | Append-only payment transactions (`CASH`/`BANK`/`OTHER`, `REGULAR`/`ADVANCE`) | PK `id`, FK `workerId` (`RESTRICT`), **UNIQUE `receiptNumber`**, **UNIQUE `idempotencyKey`** |
| `settings` | Singleton (`id = 1`) app configuration: language (`en`/`ur`), theme, defaults, PIN hash/salt | PK `id = 1` |
| `backup_history` | Log of local/auto/pre-restore/export/import `.lrbak` backups with SHA-256 checksum | PK `id` |

## Backup Format (`.lrbak`)
JSON envelope containing:
1. `checksumSha256` — SHA-256 hex digest of `payloadJson`
2. `payloadJson` — Full serialized snapshot of all data tables

Before any restore executes, the app automatically creates a `PRE_RESTORE` safety backup and verifies the SHA-256 checksum, then restores all rows inside a single SQLite transaction.
