# ApexMoney – Personal Finance, Digital Ledger & Business Management

**Manage Money. Grow Business.**

ApexMoney is an offline-first native Android application (Kotlin + Jetpack Compose + Material 3 + Room SQLite) paired with an affordable PHP 8.2 / MySQL 8 REST API backend.

---

## 1. Architecture Overview

- **Dual Isolated Workspaces**: Independent Personal Finance and Business Management profiles with strict `workspaceId` data isolation and optional consolidated cash & bank view.
- **Exact Financial Arithmetic**: All monetary amounts are stored as `Long` / `BIGINT` minor currency units (paise = 1/100 INR) with `BigDecimal` `RoundingMode.HALF_UP` conversions — zero floating-point drift.
- **Core Pure-Kotlin Engines (`app/src/main/java/com/example/core/`)**:
  - `common/ApexDate.kt` — Deterministic leap-year, month-end clamping, day-of-week, and Indian Financial Year (`Apr–Mar`) calendar math.
  - `common/MoneyFormatter.kt` — Indian comma grouping (`₹12,34,567`), Lakhs/Crores compact notation, and Indian Amount-in-Words for GST invoices.
  - `recurrence/RecurrenceEngine.kt` — Virtual materialization (24–60 months), 14 recurrence frequencies, Feb/31st clamping, weekend shifting, variable estimation, effective-date amount revisions, and deterministic occurrence keys (`${ruleId}_${yyyy-MM-dd}`).
  - `forecasting/ForecastEngine.kt` — Daily, weekly, monthly (up to 60M), Conservative/Expected/Optimistic modes, strict balance rollover, zero double-counting of paid bills, business collection probability, and non-destructive What-If Financial Simulator.
  - `accounting/AccountingEngine.kt` — Internal double-entry accounting engine (`sum(debits) == sum(credits)`), Chart of Accounts, Weighted-Average Inventory Costing, EMI Amortization `LoanCalculator`, and Indian `GstCalculator` (Intra-State CGST+SGST vs Inter-State IGST, tax-inclusive/exclusive, rounding).
  - `insights/SmartInsightsEngine.kt` — 100% local rule-based financial insights (shortfall warnings, 7-day bill alerts, MoM spending spikes, credit utilization, emergency fund runway, overdue customer collections, low-stock alerts) + UPI URI & WhatsApp reminder builder.
  - `pdf/InvoicePdfAndExportEngine.kt` — Native Android `PdfDocument` generator supporting 10 invoice styles (A4, A5, 80mm thermal), financial report PDFs, CSV exports, and `FileProvider` sharing.

## 2. Database & Synchronization Strategy

- **Local Primary Store**: 21 normalized Room tables (`ApexDatabase`) with GUID primary keys, `workspaceId` composite indexes, immutable `stock_movements` & `journal_entries`, and `sync_outbox`.
- **Cloud Sync (`/backend/`)**: Outbox-based idempotent push (`POST /api/v1/sync/push`) with `sync_idempotency_log`, server-side workspace RBAC (`workspace_members`), and row-locked invoice sequence allocation (`SELECT ... FOR UPDATE`).

## 3. Security Highlights

- Offline-first by default; zero mandatory login.
- Salted SHA-256 local App PIN lock via Android DataStore.
- Never requests or stores online banking passwords, card CVVs, or UPI PINs.
- Backend uses Argon2id password hashing, HS256 JWT tokens, and 100% MySQLi prepared statements.
