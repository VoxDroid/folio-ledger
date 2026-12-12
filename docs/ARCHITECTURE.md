# Folio Architecture & Technical Reference

This document details Folio's client architecture, deterministic overflow-safe financial arithmetic, Cloud Firestore 7-collection schema and zero-trust rules, document export pipeline, and Archival Monograph Atelier UI system.

---

## 1. Application Architecture (MVVM + UDF)

Folio follows unidirectional data flow (UDF) using Jetpack Compose, `ViewModel`, Kotlin `StateFlow`/`SharedFlow`, and a strict repository interface boundary:

```text
Compose Screens & Modals
   │  (events / user actions)
   ▼
FolioViewModel
   │  combines 7 live reactive Firestore streams (4 core + 3 ledger):
   │  ├── repository.observeTaxSettings(uid)
   │  ├── repository.observeClients(uid)
   │  ├── repository.observeInvoices(uid)
   │  ├── repository.observeRecurringTemplates(uid)
   │  ├── repository.observeTimeEntries(uid)
   │  ├── repository.observeExpenses(uid)
   │  └── repository.observeTaxPayments(uid)
   │  (computes TaxVaultSummary, ClientBillingSummary, reminders,
   │   unbilled totals & recurring run rate via TaxCalculator)
   ▼
StateFlow<UiState<FolioDashboardData>>
```

### Concurrency & Write Safety

- Every mutating action in `FolioViewModel` (`saveInvoice`, `issueInvoiceFromTemplate`, `saveRecurringTemplate`, `saveClient`, `saveExpense`, `saveTaxSettings`, `stopAndSaveTimer`, `logManualTimeEntry`) claims an atomic synchronous lock (`_isSaving.compareAndSet(false, true)`) before launching a coroutine and releases it inside `try { ... } finally { _isSaving.value = false }`. This prevents duplicate invoice creation on rapid double-taps and guarantees the saving lock cannot stall on cancellation or failure.
- Partial batch failures (such as marking time entries as billed after invoice creation) are surfaced transparently via the `SharedFlow<String>` `messages` channel.

### Repository Abstraction

- **`LedgerRepository`** (`app/src/main/java/com/example/data/repository/LedgerRepository.kt`): Defines all 7 read streams and validated write mutations.
- **`FirestoreLedgerRepository`** (`app/src/main/java/com/example/data/repository/FirestoreLedgerRepository.kt`): Production implementation backed by Cloud Firestore and `FirebaseAuth`. Verifies `auth.currentUser?.uid == userId` prior to every stream subscription and write, enforces 3-letter ISO currency codes, validates monetary ceilings (`MAX_MONETARY_CENTS = 10_000_000_000L`), and uses atomic batches for invoice sequence increments and bulk time-entry billing.
- **`TestLedgerRepository`** (`app/src/test/java/com/example/data/repository/TestLedgerRepository.kt`): Test-only in-memory repository residing exclusively in `src/test/` (zero mock/seed code ships in production APKs). Used by `FolioFeatureFlowTest` and `FolioBreakTest`.

---

## 2. Deterministic Cent-Based Math (`TaxCalculator.kt`)

All monetary values are stored and calculated as **integer cents** (`Long`) with saturating arithmetic and explicit upper bounds (`MAX_MONETARY_CENTS = 10_000_000_000L`, matching `firestore.rules`) to prevent IEEE-754 floating-point drift and `Long` overflow.

### Invoice & Time Math

- `InvoiceLineItem.lineTotalCents`: Saturating multiplication (`quantity * unitPriceCents`, returning `0L` for non-positive inputs and capping at `Long.MAX_VALUE`).
- `TaxCalculator.computeInvoiceTotals`: Uses `saturatingAdd`, clamps `taxRatePct` to `0L..50L`, computes `taxCents = (subtotal * rate / 100.0).roundToLong()`, and sums safely.
- `TaxCalculator.computeBillableCents`: Computes `((seconds / 3600.0) * hourlyRateCents).roundToLong().coerceIn(0L, MAX_MONETARY_CENTS)` with non-positive guards.
- `Formatters.parseDollarsToCents`: Rejects `NaN`, `Infinity`, negatives, blank strings, and values exceeding `$100,000,000.00`.

### Tax Vault & Safe-to-Spend Model

1. **Gross Collected Revenue**: Sum of `totalCents` for `PAID` invoices (strictly matching `yearOfMillis(issueDateMillis) == currentYear` when `filterByYear = true`, excluding undated `0L` records).
2. **Outstanding vs. Overdue Parity**: `isInvoiceEffectivelyOverdue(invoice, nowMillis)` flags both explicit `OVERDUE` invoices and past-due `SENT` invoices; `computeSummary` counts effectively overdue invoices inside `overdueCents` and non-overdue `SENT` invoices inside `outstandingSentCents`.
3. **Deductible Expenses**: Sum of `amountCents` for expenses with `deductible = true`.
4. **Net Profit**: `(grossPaidCents - deductibleExpensesCents).coerceAtLeast(0L)`.
5. **Self-Employment Tax** *(when enabled)*:
   `round(netProfit * 0.9235 * 0.153)`
6. **Income Tax**:
   `taxableIncome = (netProfit - (selfEmploymentTax / 2)).coerceAtLeast(0L)`
   `incomeTax = round(taxableIncome * (effectiveTaxRatePct.coerceIn(0L, 60L) / 100.0))`
7. **Total Estimated Tax**: `selfEmploymentTax + incomeTax`
8. **Remaining Tax Reserve vs. Overpaid Credit**:
   - `totalPaidQuarterlyCents`: Sum of `paidAmountCents` across settled quarters for the scoped year
   - `remainingTaxReserveCents = (totalEstimatedTax - totalPaidQuarterlyCents).coerceAtLeast(0L)`
   - `overpaidCreditCents = (totalPaidQuarterlyCents - totalEstimatedTax).coerceAtLeast(0L)`
9. **Safe to Spend**: `(netProfit - totalEstimatedTax).coerceAtLeast(0L)`

### Client Summaries, Reminders & Time Conversion

- `computeClientSummaries(invoices, clients, timeEntries)` aggregates active (non-archived) client dossiers by matching `clientId` or normalized `clientName`, excludes `DRAFT` invoices from billed totals, and computes unbilled hours and cents without double-counting.
- `computeReminderCandidates(invoices)` surfaces past-due and due-within-3-days `SENT`/`OVERDUE` invoices.
- `convertTimeEntriesToLineItems(entries, currencyCode)` filters zero-duration logs, caps at 25 line items (matching `firestore.rules`), and truncates descriptions to 160 characters.

---

## 3. Firestore Schema & Zero-Trust Rules

Canonical schemas are defined in `firebase-blueprint.json` and enforced server-side in `firestore.rules`.

```text
users/{userId}/
├── profile/settings                  (TaxSettings)
├── clients/{clientId}                (Client)
├── invoices/{invoiceId}              (Invoice + bounded lineItems[1..25])
├── recurringTemplates/{templateId}   (RecurringTemplate + cadence & schedule)
├── timeEntries/{entryId}             (TimeEntry + durationSeconds[1..864000])
├── expenses/{expenseId}              (Expense + receiptLocalPath)
└── taxPayments/{quarterId}           (TaxPayment, e.g. "2026-Q1")
```

### Security Highlights (`firestore.rules`)

- **Global Default Deny**: Any unmatched path is explicitly denied (`allow read, write: if false;`).
- **Owner-Only Isolation**: Every read and write checks `request.auth != null && request.auth.uid == userId`.
- **Timestamp & Immutability Checks**: `userId` and `createdAt` are immutable on update; `createdAt` and `updatedAt` must be valid timestamps `<= request.time`.
- **Strict Field & Bounds Validation**: `hasAll` / `hasOnly` / `affectedKeys` whitelists reject unexpected keys; monetary values are capped at `10_000_000_000`, line items at `1..25`, currency codes at length `3`, and time entry durations at `1..864_000` seconds (240 hours).
- **No Profile Deletion**: `users/{userId}/profile/{profileDocId}` disallows client deletion.

---

## 4. Document Export & Receipt Storage (`InvoicePdfExporter.kt`)

- **PDF Export (`InvoicePdfExporter`)**: Draws an unbranded A4 (`595 × 842` pt) vector Atelier invoice using `android.graphics.pdf.PdfDocument` inside a `try/finally { pdf.close() }` block, wraps multi-line studio addresses cleanly, caps rendered line-item rows above `y = 540f` with an overflow summary line so totals/notes/footer never collide, writes to `cacheDir/exports/`, and shares via `FileProvider` (`${applicationId}.fileprovider`).
- **CSV Export (`TaxCsvExporter`)**: Generates an RFC 4180 compliant ledger strictly filtered by `filterYear` (excluding undated `0L` rows), formats dollar amounts without thousands separators, strips raw CR/LF/tabs, and prefixes formula-trigger values (including leading-whitespace-obfuscated `=`, `+`, `-`, `@`) with `'` to neutralize spreadsheet formula injection.
- **Receipt Storage (`ReceiptStorage`)**: Copies images chosen via the zero-permission Android Photo Picker (`PickVisualMedia`) into `filesDir/receipts/` using UUID filenames, and guards `resolveReceiptFile` with `canonicalPath.startsWith(canonicalBase + File.separator) && candidate.isFile` to prevent path traversal and sibling-prefix escapes.

---

## 5. Archival Monograph Atelier Design System

- **Color Palette (`ui/theme/Color.kt`)**: Cotton-rag paper (`#F5F2EB`), recessed linen (`#ECE6DA`), obsidian ink (`#141311`), deep forest (`#1B3A2F`), warm terracotta (`#C85A32`), ochre (`#B07D2B`), and hairline stone rules (`#DED7C9`), plus a matching dark Atelier surface hierarchy.
- **Typography (`ui/theme/Type.kt`)**: Bundled local `.ttf` fonts (`Fraunces` editorial serif display, `Plus Jakarta Sans` UI sans, `JetBrains Mono` with `tnum` tabular numerals for aligned currency columns).
- **Custom Architectural Primitives (`SwissComponents.kt` & `SwissCharts.kt`)**: Tactile cotton-paper `Canvas` texture, clipped top-right Hero Plates with offset terracotta shadows, open-paper numbered ledger rows (`01`, `02`, ...) with `3.dp` vertical ink indicators, serrated receipt voucher slips, 60-tick Studio Chronograph, diagonal-hatched 6-month Cashflow chart, and a gliding terracotta top-bar Index Dock / Navigation Rail.
