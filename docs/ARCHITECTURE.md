# Folio Architecture & Technical Reference

This document details Folio's client architecture, deterministic financial arithmetic, Firestore schema and security model, document export pipeline, and Google Play Billing integration.

---

## 1. Application Architecture (MVVM + UDF)

Folio follows unidirectional data flow (UDF) using Jetpack Compose, `ViewModel`, Kotlin `StateFlow`/`SharedFlow`, and a repository interface boundary:

```text
Compose Screens & Modals
   │  (events / user actions)
   ▼
FolioViewModel
   │  combines 5 live reactive streams:
   │  ├── repository.observeTaxSettings(uid)
   │  ├── repository.observeInvoices(uid)
   │  ├── repository.observeExpenses(uid)
   │  ├── repository.observeTaxPayments(uid)
   │  └── billingManager.billingState
   │  (computes deterministic TaxVaultSummary via TaxCalculator)
   ▼
StateFlow<UiState<FolioDashboardData>>
```

### Repository Abstraction

- **`LedgerRepository`** (`data/repository/LedgerRepository.kt`): Defines all read streams and validated write mutations.
- **`FirestoreLedgerRepository`** (`data/repository/FirestoreLedgerRepository.kt`): Production implementation backed by Cloud Firestore and `FirebaseAuth`. Enforces owner checks (`auth.currentUser?.uid == userId`) prior to every stream subscription and write operation.
- **`TestLedgerRepository`** (`data/repository/TestLedgerRepository.kt`): Deterministic in-memory repository seeded with realistic test invoices, expenses, and Q1 settlement data. Used by `FolioFeatureFlowTest` for fast, offline JVM tests.

---

## 2. Deterministic Cent-Based Math (`TaxCalculator.kt`)

All monetary values are stored and calculated as **integer cents** (`Long`) to prevent IEEE-754 floating-point rounding drift.

### Invoice Totals

- `subtotalCents = sum(line.quantity.coerceAtLeast(0L) * line.unitPriceCents.coerceAtLeast(0L))`
- `taxRatePct` is clamped to `0L..50L`
- `taxCents = ((subtotalCents * clampedRate) / 100.0).roundToLong()`
- `totalCents = subtotalCents + taxCents`

### Tax Vault & Safe-to-Spend Model

1. **Gross Collected Revenue**: Sum of `totalCents` for `PAID` invoices (optionally scoped to the selected tax year when `filterByYear = true`).
2. **Deductible Expenses**: Sum of `amountCents` for expenses with `deductible = true`.
3. **Net Profit**: `(grossPaidCents - deductibleExpensesCents).coerceAtLeast(0L)`.
4. **Self-Employment Tax** *(when enabled)*:
   `round(netProfit * 0.9235 * 0.153)`
5. **Income Tax**:
   `taxableIncome = (netProfit - (selfEmploymentTax / 2)).coerceAtLeast(0L)`
   `incomeTax = round(taxableIncome * (effectiveTaxRatePct.coerceIn(0L, 60L) / 100.0))`
6. **Total Estimated Tax**: `selfEmploymentTax + incomeTax`
7. **Remaining Tax Reserve vs. Overpaid Credit**:
   - `totalPaidQuarterlyCents`: Sum of `paidAmountCents` across settled quarters for the scoped year
   - `remainingTaxReserveCents = (totalEstimatedTax - totalPaidQuarterlyCents).coerceAtLeast(0L)`
   - `overpaidCreditCents = (totalPaidQuarterlyCents - totalEstimatedTax).coerceAtLeast(0L)`
8. **Safe to Spend**: `(netProfit - totalEstimatedTax).coerceAtLeast(0L)`

### Effective Overdue Detection & Client Summaries

- `isInvoiceEffectivelyOverdue(invoice, nowMillis)` flags both explicit `OVERDUE` invoices and `SENT` invoices whose `dueDateMillis` has passed.
- `computeClientSummaries(invoices)` aggregates billed, paid, and open balances by client name while excluding `DRAFT` invoices.

---

## 3. Firestore Schema & Zero-Trust Rules

Canonical schemas are defined in `firebase-blueprint.json` and enforced server-side in `firestore.rules`.

```text
users/{userId}/
├── profile/settings           (TaxSettings)
├── invoices/{invoiceId}       (Invoice + bounded lineItems[1..25])
├── expenses/{expenseId}       (Expense + receiptLocalPath)
└── taxPayments/{quarterId}    (TaxPayment, e.g. "2026-Q1")
```

### Security Highlights (`firestore.rules`)

- **Global Default Deny**: Any unmatched path is explicitly denied (`allow read, write: if false;`).
- **Owner-Only Isolation**: Every read and write checks `request.auth != null && request.auth.uid == userId`.
- **Immutable Audit Fields**: `userId` and `createdAt` cannot be modified on update; `createdAt` and `updatedAt` must match `request.time`.
- **Strict Field Whitelisting**: `incoming().keys().hasAll(...)` and `hasOnly(...)` reject unexpected keys or malformed payloads; `affectedKeys().hasOnly(...)` restricts update paths.
- **No Profile Deletion**: `users/{userId}/profile/{profileDocId}` disallows client deletion.

---

## 4. Document Export & Receipt Storage

- **PDF Export (`InvoicePdfExporter`)**: Draws an A4 (`595 × 842` pt) vector Swiss editorial document using `android.graphics.pdf.PdfDocument`, wraps multi-line studio addresses cleanly, writes to `cacheDir/exports/`, and shares via `FileProvider` (`${applicationId}.fileprovider`). Free tier adds a subtle Folio Ledger footer note; Folio Pro prints an unbranded studio footer.
- **CSV Export (`TaxCsvExporter`)**: Generates an RFC 4180 compliant ledger filtered by the selected tax year (`filterYear`), formats dollar amounts cleanly without thousands separators, and prefixes formula-trigger characters (`=`, `+`, `-`, `@`, `\t`, `\r`) with `'` to neutralize spreadsheet formula injection.
- **Receipt Storage (`ReceiptStorage`)**: Copies images selected via the zero-permission Android Photo Picker into `filesDir/receipts/` using UUID filenames, and validates `resolveReceiptFile` with canonical path traversal checks so only files inside `filesDir/receipts/` can be opened.

---

## 5. Google Play Billing & Free Tier Limits

- Managed in `PlayBillingManager` (`BillingGateway` interface for deterministic unit test faking).
- Free tier limits: **3 invoices** and **10 expenses** (`FolioViewModel.FREE_INVOICE_LIMIT`, `FREE_EXPENSE_LIMIT`).
- Subscriptions: `folio_pro_monthly` and `folio_pro_annual`.
- Unacknowledged `PURCHASED` entitlements are automatically acknowledged via `acknowledgePurchase` and re-queried on `Lifecycle.Event.ON_RESUME`.
