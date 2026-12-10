package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.Expense
import com.example.data.model.ExpenseCategory
import com.example.data.model.Invoice
import com.example.data.model.InvoiceLineItem
import com.example.data.model.InvoiceStatus
import com.example.data.model.TaxPayment
import com.example.data.model.TaxSettings
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.domain.TaxCalculator
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirestoreLedgerRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : LedgerRepository {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun validateOwner(userId: String) {
        val current = requireUserId()
        check(current == userId) { "Signed-in user mismatch; refusing cross-user access." }
    }

    override fun observeTaxSettings(userId: String): Flow<TaxSettings> = flow {
        validateOwner(userId)
        val path = "users/$userId/profile/settings"
        emitAll(
            db.collection("users").document(userId)
                .collection("profile").document("settings")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        TaxSettings::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: TaxSettings(userId = userId)
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    override fun observeInvoices(userId: String): Flow<List<Invoice>> = flow {
        validateOwner(userId)
        val path = "users/$userId/invoices"
        emitAll(
            db.collection("users").document(userId)
                .collection("invoices")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Invoice::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.issueDateMillis }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    override fun observeExpenses(userId: String): Flow<List<Expense>> = flow {
        validateOwner(userId)
        val path = "users/$userId/expenses"
        emitAll(
            db.collection("users").document(userId)
                .collection("expenses")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Expense::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.dateMillis }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    override fun observeTaxPayments(userId: String): Flow<List<TaxPayment>> = flow {
        validateOwner(userId)
        val path = "users/$userId/taxPayments"
        emitAll(
            db.collection("users").document(userId)
                .collection("taxPayments")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TaxPayment::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    override suspend fun ensureDefaultSettings(userId: String, defaultEmail: String): Result<Unit> {
        val docPath = "users/$userId/profile/settings"
        return try {
            validateOwner(userId)
            val docRef = db.collection("users").document(userId)
                .collection("profile").document("settings")
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to userId,
                    "businessName" to "Independent Studio",
                    "businessEmail" to defaultEmail.take(120),
                    "businessAddress" to "",
                    "currencyCode" to "USD",
                    "effectiveTaxRatePct" to 22L,
                    "includeSelfEmploymentTax" to true,
                    "invoicePrefix" to "FOL",
                    "nextInvoiceNumber" to 101L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun saveTaxSettings(
        userId: String,
        businessName: String,
        businessEmail: String,
        businessAddress: String,
        currencyCode: String,
        effectiveTaxRatePct: Long,
        includeSelfEmploymentTax: Boolean,
        invoicePrefix: String
    ): Result<Unit> {
        val docPath = "users/$userId/profile/settings"
        return try {
            validateOwner(userId)
            val cleanPrefix = invoicePrefix.trim().ifEmpty { "FOL" }.take(10)
            val cleanCurrency = currencyCode.trim().uppercase().take(3).ifEmpty { "USD" }
            require(cleanCurrency.length == 3) { "Currency code must be 3 letters." }
            val clampedTax = effectiveTaxRatePct.coerceIn(0L, 60L)

            val docRef = db.collection("users").document(userId)
                .collection("profile").document("settings")
            val snapshot = docRef.get().await()
            if (snapshot.exists()) {
                docRef.update(
                    mapOf(
                        "businessName" to businessName.trim().take(100),
                        "businessEmail" to businessEmail.trim().take(120),
                        "businessAddress" to businessAddress.trim().take(240),
                        "currencyCode" to cleanCurrency,
                        "effectiveTaxRatePct" to clampedTax,
                        "includeSelfEmploymentTax" to includeSelfEmploymentTax,
                        "invoicePrefix" to cleanPrefix,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to userId,
                        "businessName" to businessName.trim().take(100),
                        "businessEmail" to businessEmail.trim().take(120),
                        "businessAddress" to businessAddress.trim().take(240),
                        "currencyCode" to cleanCurrency,
                        "effectiveTaxRatePct" to clampedTax,
                        "includeSelfEmploymentTax" to includeSelfEmploymentTax,
                        "invoicePrefix" to cleanPrefix,
                        "nextInvoiceNumber" to 101L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun saveInvoice(
        userId: String,
        existingInvoiceId: String?,
        invoiceNumber: String,
        clientName: String,
        clientEmail: String,
        status: InvoiceStatus,
        issueDateMillis: Long,
        dueDateMillis: Long,
        taxRatePct: Long,
        notes: String,
        lineItems: List<InvoiceLineItem>,
        incrementNextSequence: Boolean
    ): Result<String> {
        var docPath = "users/$userId/invoices"
        return try {
            validateOwner(userId)
            val cleanNumber = invoiceNumber.trim().take(32)
            val cleanClient = clientName.trim().take(120)
            require(cleanNumber.isNotEmpty()) { "Invoice number is required." }
            require(cleanClient.isNotEmpty()) { "Client name is required." }
            val cleanLines = lineItems
                .filter { it.description.trim().isNotEmpty() && it.quantity >= 1L }
                .take(25)
                .map {
                    InvoiceLineItem(
                        description = it.description.trim().take(160),
                        quantity = it.quantity.coerceIn(1L, 100_000L),
                        unitPriceCents = it.unitPriceCents.coerceIn(0L, 10_000_000_000L)
                    )
                }
            require(cleanLines.isNotEmpty()) { "At least one line item is required." }

            val clampedTax = taxRatePct.coerceIn(0L, 50L)
            val totals = TaxCalculator.computeInvoiceTotals(cleanLines, clampedTax)
            val serializedLines = cleanLines.map { line ->
                mapOf(
                    "description" to line.description,
                    "quantity" to line.quantity,
                    "unitPriceCents" to line.unitPriceCents
                )
            }

            val invoicesRef = db.collection("users").document(userId).collection("invoices")
            if (existingInvoiceId.isNullOrBlank()) {
                val docRef = invoicesRef.document()
                docPath = docRef.path
                val payload = mapOf(
                    "userId" to userId,
                    "invoiceNumber" to cleanNumber,
                    "clientName" to cleanClient,
                    "clientEmail" to clientEmail.trim().take(120),
                    "status" to status.name,
                    "issueDateMillis" to issueDateMillis.coerceAtLeast(1L),
                    "dueDateMillis" to dueDateMillis.coerceAtLeast(1L),
                    "taxRatePct" to clampedTax,
                    "notes" to notes.trim().take(500),
                    "lineItems" to serializedLines,
                    "subtotalCents" to totals.subtotalCents,
                    "taxCents" to totals.taxCents,
                    "totalCents" to totals.totalCents,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                if (incrementNextSequence) {
                    val settingsRef = db.collection("users").document(userId)
                        .collection("profile").document("settings")
                    runCatching {
                        settingsRef.update(
                            mapOf(
                                "nextInvoiceNumber" to FieldValue.increment(1L),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
                Result.success(docRef.id)
            } else {
                val docRef = invoicesRef.document(existingInvoiceId)
                docPath = docRef.path
                docRef.update(
                    mapOf(
                        "invoiceNumber" to cleanNumber,
                        "clientName" to cleanClient,
                        "clientEmail" to clientEmail.trim().take(120),
                        "status" to status.name,
                        "issueDateMillis" to issueDateMillis.coerceAtLeast(1L),
                        "dueDateMillis" to dueDateMillis.coerceAtLeast(1L),
                        "taxRatePct" to clampedTax,
                        "notes" to notes.trim().take(500),
                        "lineItems" to serializedLines,
                        "subtotalCents" to totals.subtotalCents,
                        "taxCents" to totals.taxCents,
                        "totalCents" to totals.totalCents,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(existingInvoiceId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun updateInvoiceStatus(
        userId: String,
        invoiceId: String,
        newStatus: InvoiceStatus
    ): Result<Unit> {
        val docPath = "users/$userId/invoices/$invoiceId"
        return try {
            validateOwner(userId)
            require(invoiceId.isNotBlank()) { "Invoice ID is required." }
            db.collection("users").document(userId)
                .collection("invoices").document(invoiceId)
                .update(
                    mapOf(
                        "status" to newStatus.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteInvoice(userId: String, invoiceId: String): Result<Unit> {
        val docPath = "users/$userId/invoices/$invoiceId"
        return try {
            validateOwner(userId)
            require(invoiceId.isNotBlank()) { "Invoice ID is required." }
            db.collection("users").document(userId)
                .collection("invoices").document(invoiceId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun saveExpense(
        userId: String,
        existingExpenseId: String?,
        merchant: String,
        category: ExpenseCategory,
        amountCents: Long,
        dateMillis: Long,
        deductible: Boolean,
        receiptLocalPath: String,
        notes: String
    ): Result<String> {
        var docPath = "users/$userId/expenses"
        return try {
            validateOwner(userId)
            val cleanMerchant = merchant.trim().take(120)
            require(cleanMerchant.isNotEmpty()) { "Merchant name is required." }
            require(amountCents in 1L..10_000_000_000L) { "Amount must be greater than zero." }

            val expensesRef = db.collection("users").document(userId).collection("expenses")
            if (existingExpenseId.isNullOrBlank()) {
                val docRef = expensesRef.document()
                docPath = docRef.path
                docRef.set(
                    mapOf(
                        "userId" to userId,
                        "merchant" to cleanMerchant,
                        "category" to category.name,
                        "amountCents" to amountCents,
                        "dateMillis" to dateMillis.coerceAtLeast(1L),
                        "deductible" to deductible,
                        "receiptLocalPath" to receiptLocalPath.trim().take(400),
                        "notes" to notes.trim().take(400),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(docRef.id)
            } else {
                val docRef = expensesRef.document(existingExpenseId)
                docPath = docRef.path
                docRef.update(
                    mapOf(
                        "merchant" to cleanMerchant,
                        "category" to category.name,
                        "amountCents" to amountCents,
                        "dateMillis" to dateMillis.coerceAtLeast(1L),
                        "deductible" to deductible,
                        "receiptLocalPath" to receiptLocalPath.trim().take(400),
                        "notes" to notes.trim().take(400),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(existingExpenseId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteExpense(userId: String, expenseId: String): Result<Unit> {
        val docPath = "users/$userId/expenses/$expenseId"
        return try {
            validateOwner(userId)
            require(expenseId.isNotBlank()) { "Expense ID is required." }
            db.collection("users").document(userId)
                .collection("expenses").document(expenseId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun upsertTaxPayment(
        userId: String,
        quarterId: String,
        taxYear: Long,
        quarter: Long,
        paidAmountCents: Long,
        settled: Boolean,
        notes: String
    ): Result<Unit> {
        val docPath = "users/$userId/taxPayments/$quarterId"
        return try {
            validateOwner(userId)
            require(quarterId.isNotBlank()) { "Quarter ID is required." }
            require(taxYear in 2020L..2100L) { "Tax year out of range." }
            require(quarter in 1L..4L) { "Quarter must be 1..4." }
            val cleanPaid = paidAmountCents.coerceIn(0L, 10_000_000_000L)
            val paidDate = if (settled) System.currentTimeMillis() else 0L

            val docRef = db.collection("users").document(userId)
                .collection("taxPayments").document(quarterId)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "paidAmountCents" to cleanPaid,
                        "paidDateMillis" to paidDate,
                        "settled" to settled,
                        "notes" to notes.trim().take(300),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to userId,
                        "taxYear" to taxYear,
                        "quarter" to quarter,
                        "paidAmountCents" to cleanPaid,
                        "paidDateMillis" to paidDate,
                        "settled" to settled,
                        "notes" to notes.trim().take(300),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    private fun logStreamError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        expectedUid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }
}
