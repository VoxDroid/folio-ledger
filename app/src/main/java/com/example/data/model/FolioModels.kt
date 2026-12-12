package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class InvoiceStatus(val label: String) {
    DRAFT("Draft"),
    SENT("Sent"),
    PAID("Paid"),
    OVERDUE("Overdue");

    companion object {
        fun fromRaw(raw: String?): InvoiceStatus =
            entries.firstOrNull { it.name == raw } ?: DRAFT
    }
}

enum class ExpenseCategory(val label: String) {
    EQUIPMENT("Equipment"),
    SOFTWARE("Software"),
    TRAVEL("Travel"),
    STUDIO("Studio"),
    MEALS("Meals"),
    CONTRACTORS("Contractors"),
    OTHER("Other");

    companion object {
        fun fromRaw(raw: String?): ExpenseCategory =
            entries.firstOrNull { it.name == raw } ?: OTHER
    }
}

enum class RecurringCadence(val label: String, val shortLabel: String) {
    WEEKLY("Weekly", "Weekly"),
    BIWEEKLY("Every 2 Weeks", "Biweekly"),
    MONTHLY("Monthly", "Monthly"),
    QUARTERLY("Quarterly", "Quarterly");

    companion object {
        fun fromRaw(raw: String?): RecurringCadence =
            entries.firstOrNull { it.name == raw } ?: MONTHLY
    }
}

@Keep
@IgnoreExtraProperties
data class TaxSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val businessName: String = "",
    val businessEmail: String = "",
    val businessAddress: String = "",
    val currencyCode: String = "USD",
    val effectiveTaxRatePct: Long = 22L,
    val includeSelfEmploymentTax: Boolean = true,
    val invoicePrefix: String = "FOL",
    val nextInvoiceNumber: Long = 101L,
    val defaultHourlyRateCents: Long = 15000L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Client(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val email: String = "",
    val company: String = "",
    val phone: String = "",
    val address: String = "",
    val defaultHourlyRateCents: Long = 15000L,
    val notes: String = "",
    val archived: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class InvoiceLineItem(
    val description: String = "",
    val quantity: Long = 1L,
    val unitPriceCents: Long = 0L
) {
    val lineTotalCents: Long
        get() {
            val q = quantity.coerceAtLeast(0L)
            val u = unitPriceCents.coerceAtLeast(0L)
            if (q == 0L || u == 0L) return 0L
            return if (q > Long.MAX_VALUE / u) Long.MAX_VALUE else q * u
        }
}

@Keep
@IgnoreExtraProperties
data class Invoice(
    @DocumentId val id: String = "",
    val userId: String = "",
    val clientId: String = "",
    val invoiceNumber: String = "",
    val clientName: String = "",
    val clientEmail: String = "",
    val status: String = InvoiceStatus.DRAFT.name,
    val issueDateMillis: Long = 0L,
    val dueDateMillis: Long = 0L,
    val taxRatePct: Long = 0L,
    val notes: String = "",
    val lineItems: List<InvoiceLineItem> = emptyList(),
    val subtotalCents: Long = 0L,
    val taxCents: Long = 0L,
    val totalCents: Long = 0L,
    val reminderCount: Long = 0L,
    val lastReminderSentMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val invoiceStatus: InvoiceStatus
        get() = InvoiceStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class RecurringTemplate(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val clientId: String = "",
    val clientName: String = "",
    val clientEmail: String = "",
    val cadence: String = RecurringCadence.MONTHLY.name,
    val nextIssueDateMillis: Long = 0L,
    val dueInDays: Long = 14L,
    val taxRatePct: Long = 0L,
    val notes: String = "",
    val lineItems: List<InvoiceLineItem> = emptyList(),
    val subtotalCents: Long = 0L,
    val taxCents: Long = 0L,
    val totalCents: Long = 0L,
    val active: Boolean = true,
    val lastIssuedMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val recurringCadence: RecurringCadence
        get() = RecurringCadence.fromRaw(cadence)
}

@Keep
@IgnoreExtraProperties
data class TimeEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val clientId: String = "",
    val clientName: String = "",
    val projectName: String = "",
    val description: String = "",
    val startedAtMillis: Long = 0L,
    val endedAtMillis: Long = 0L,
    val durationSeconds: Long = 0L,
    val hourlyRateCents: Long = 0L,
    val billableCents: Long = 0L,
    val billed: Boolean = false,
    val invoiceId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Expense(
    @DocumentId val id: String = "",
    val userId: String = "",
    val merchant: String = "",
    val category: String = ExpenseCategory.OTHER.name,
    val amountCents: Long = 0L,
    val dateMillis: Long = 0L,
    val deductible: Boolean = true,
    val receiptLocalPath: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val expenseCategory: ExpenseCategory
        get() = ExpenseCategory.fromRaw(category)
}

@Keep
@IgnoreExtraProperties
data class TaxPayment(
    @DocumentId val id: String = "",
    val userId: String = "",
    val taxYear: Long = 2026L,
    val quarter: Long = 1L,
    val paidAmountCents: Long = 0L,
    val paidDateMillis: Long = 0L,
    val settled: Boolean = false,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
