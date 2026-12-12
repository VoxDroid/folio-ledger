package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.Client
import com.example.data.model.Expense
import com.example.data.model.ExpenseCategory
import com.example.data.model.Invoice
import com.example.data.model.InvoiceLineItem
import com.example.data.model.InvoiceStatus
import com.example.data.model.RecurringCadence
import com.example.data.model.RecurringTemplate
import com.example.data.model.TaxPayment
import com.example.data.model.TaxSettings
import com.example.data.model.TimeEntry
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

    override fun observeClients(userId: String): Flow<List<Client>> = flow {
        validateOwner(userId)
        val path = "users/$userId/clients"
        emitAll(
            db.collection("users").document(userId)
                .collection("clients")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Client::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.name.lowercase() }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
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

    override fun observeRecurringTemplates(userId: String): Flow<List<RecurringTemplate>> = flow {
        validateOwner(userId)
        val path = "users/$userId/recurringTemplates"
        emitAll(
            db.collection("users").document(userId)
                .collection("recurringTemplates")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        RecurringTemplate::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(compareByDescending<RecurringTemplate> { it.active }.thenBy { it.nextIssueDateMillis })
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    override fun observeTimeEntries(userId: String): Flow<List<TimeEntry>> = flow {
        validateOwner(userId)
        val path = "users/$userId/timeEntries"
        emitAll(
            db.collection("users").document(userId)
                .collection("timeEntries")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TimeEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.startedAtMillis }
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
                    "defaultHourlyRateCents" to 15000L,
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
        invoicePrefix: String,
        defaultHourlyRateCents: Long
    ): Result<Unit> {
        val docPath = "users/$userId/profile/settings"
        return try {
            validateOwner(userId)
            val cleanPrefix = invoicePrefix.trim().ifEmpty { "FOL" }.take(10)
            val cleanCurrency = currencyCode.trim().uppercase().filter { it.isLetter() }.take(3).ifEmpty { "USD" }
            require(cleanCurrency.length == 3) { "Currency code must be 3 letters (e.g. USD)." }
            val clampedTax = effectiveTaxRatePct.coerceIn(0L, 60L)
            val clampedRate = defaultHourlyRateCents.coerceIn(0L, 100_000_000L)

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
                        "defaultHourlyRateCents" to clampedRate,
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
                        "defaultHourlyRateCents" to clampedRate,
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

    override suspend fun saveClient(
        userId: String,
        existingClientId: String?,
        name: String,
        email: String,
        company: String,
        phone: String,
        address: String,
        defaultHourlyRateCents: Long,
        notes: String,
        archived: Boolean
    ): Result<String> {
        var docPath = "users/$userId/clients"
        return try {
            validateOwner(userId)
            val cleanName = name.trim().take(120)
            require(cleanName.isNotEmpty()) { "Client name is required." }
            val clampedRate = defaultHourlyRateCents.coerceIn(0L, 100_000_000L)

            val colRef = db.collection("users").document(userId).collection("clients")
            if (existingClientId.isNullOrBlank()) {
                val docRef = colRef.document()
                docPath = docRef.path
                docRef.set(
                    mapOf(
                        "userId" to userId,
                        "name" to cleanName,
                        "email" to email.trim().take(120),
                        "company" to company.trim().take(120),
                        "phone" to phone.trim().take(40),
                        "address" to address.trim().take(240),
                        "defaultHourlyRateCents" to clampedRate,
                        "notes" to notes.trim().take(500),
                        "archived" to archived,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(docRef.id)
            } else {
                val docRef = colRef.document(existingClientId)
                docPath = docRef.path
                docRef.update(
                    mapOf(
                        "name" to cleanName,
                        "email" to email.trim().take(120),
                        "company" to company.trim().take(120),
                        "phone" to phone.trim().take(40),
                        "address" to address.trim().take(240),
                        "defaultHourlyRateCents" to clampedRate,
                        "notes" to notes.trim().take(500),
                        "archived" to archived,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(existingClientId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteClient(userId: String, clientId: String): Result<Unit> {
        val docPath = "users/$userId/clients/$clientId"
        return try {
            validateOwner(userId)
            require(clientId.isNotBlank()) { "Client ID is required." }
            db.collection("users").document(userId)
                .collection("clients").document(clientId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun saveInvoice(
        userId: String,
        existingInvoiceId: String?,
        clientId: String,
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
            val cleanLines = sanitizeLineItems(lineItems)
            require(cleanLines.isNotEmpty()) { "At least one line item is required." }

            val clampedTax = taxRatePct.coerceIn(0L, 50L)
            val totals = TaxCalculator.computeInvoiceTotals(cleanLines, clampedTax)
            require(totals.totalCents <= TaxCalculator.MAX_MONETARY_CENTS) {
                "Invoice total exceeds the maximum supported amount."
            }
            val serializedLines = serializeLineItems(cleanLines)

            val invoicesRef = db.collection("users").document(userId).collection("invoices")
            if (existingInvoiceId.isNullOrBlank()) {
                val docRef = invoicesRef.document()
                docPath = docRef.path
                val payload = mapOf(
                    "userId" to userId,
                    "clientId" to clientId.trim().take(128),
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
                    "reminderCount" to 0L,
                    "lastReminderSentMillis" to 0L,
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
                        "clientId" to clientId.trim().take(128),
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

    override suspend fun recordInvoiceReminder(
        userId: String,
        invoiceId: String,
        nextReminderCount: Long,
        sentAtMillis: Long
    ): Result<Unit> {
        val docPath = "users/$userId/invoices/$invoiceId"
        return try {
            validateOwner(userId)
            require(invoiceId.isNotBlank()) { "Invoice ID is required." }
            db.collection("users").document(userId)
                .collection("invoices").document(invoiceId)
                .update(
                    mapOf(
                        "reminderCount" to nextReminderCount.coerceIn(0L, 1000L),
                        "lastReminderSentMillis" to sentAtMillis.coerceAtLeast(0L),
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

    override suspend fun saveRecurringTemplate(
        userId: String,
        existingTemplateId: String?,
        title: String,
        clientId: String,
        clientName: String,
        clientEmail: String,
        cadence: RecurringCadence,
        nextIssueDateMillis: Long,
        dueInDays: Long,
        taxRatePct: Long,
        notes: String,
        lineItems: List<InvoiceLineItem>,
        active: Boolean
    ): Result<String> {
        var docPath = "users/$userId/recurringTemplates"
        return try {
            validateOwner(userId)
            val cleanTitle = title.trim().take(120)
            val cleanClient = clientName.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "Template title is required." }
            require(cleanClient.isNotEmpty()) { "Client name is required." }
            val cleanLines = sanitizeLineItems(lineItems)
            require(cleanLines.isNotEmpty()) { "At least one line item is required." }

            val clampedTax = taxRatePct.coerceIn(0L, 50L)
            val clampedDueDays = dueInDays.coerceIn(0L, 180L)
            val totals = TaxCalculator.computeInvoiceTotals(cleanLines, clampedTax)
            require(totals.totalCents <= TaxCalculator.MAX_MONETARY_CENTS) {
                "Template total exceeds the maximum supported amount."
            }
            val serializedLines = serializeLineItems(cleanLines)

            val colRef = db.collection("users").document(userId).collection("recurringTemplates")
            if (existingTemplateId.isNullOrBlank()) {
                val docRef = colRef.document()
                docPath = docRef.path
                docRef.set(
                    mapOf(
                        "userId" to userId,
                        "title" to cleanTitle,
                        "clientId" to clientId.trim().take(128),
                        "clientName" to cleanClient,
                        "clientEmail" to clientEmail.trim().take(120),
                        "cadence" to cadence.name,
                        "nextIssueDateMillis" to nextIssueDateMillis.coerceAtLeast(1L),
                        "dueInDays" to clampedDueDays,
                        "taxRatePct" to clampedTax,
                        "notes" to notes.trim().take(500),
                        "lineItems" to serializedLines,
                        "subtotalCents" to totals.subtotalCents,
                        "taxCents" to totals.taxCents,
                        "totalCents" to totals.totalCents,
                        "active" to active,
                        "lastIssuedMillis" to 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(docRef.id)
            } else {
                val docRef = colRef.document(existingTemplateId)
                docPath = docRef.path
                docRef.update(
                    mapOf(
                        "title" to cleanTitle,
                        "clientId" to clientId.trim().take(128),
                        "clientName" to cleanClient,
                        "clientEmail" to clientEmail.trim().take(120),
                        "cadence" to cadence.name,
                        "nextIssueDateMillis" to nextIssueDateMillis.coerceAtLeast(1L),
                        "dueInDays" to clampedDueDays,
                        "taxRatePct" to clampedTax,
                        "notes" to notes.trim().take(500),
                        "lineItems" to serializedLines,
                        "subtotalCents" to totals.subtotalCents,
                        "taxCents" to totals.taxCents,
                        "totalCents" to totals.totalCents,
                        "active" to active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(existingTemplateId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun setRecurringTemplateActive(
        userId: String,
        templateId: String,
        active: Boolean
    ): Result<Unit> {
        val docPath = "users/$userId/recurringTemplates/$templateId"
        return try {
            validateOwner(userId)
            require(templateId.isNotBlank()) { "Template ID is required." }
            db.collection("users").document(userId)
                .collection("recurringTemplates").document(templateId)
                .update(
                    mapOf(
                        "active" to active,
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

    override suspend fun advanceRecurringTemplate(
        userId: String,
        templateId: String,
        nextIssueDateMillis: Long,
        lastIssuedMillis: Long
    ): Result<Unit> {
        val docPath = "users/$userId/recurringTemplates/$templateId"
        return try {
            validateOwner(userId)
            require(templateId.isNotBlank()) { "Template ID is required." }
            db.collection("users").document(userId)
                .collection("recurringTemplates").document(templateId)
                .update(
                    mapOf(
                        "nextIssueDateMillis" to nextIssueDateMillis.coerceAtLeast(1L),
                        "lastIssuedMillis" to lastIssuedMillis.coerceAtLeast(0L),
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

    override suspend fun deleteRecurringTemplate(userId: String, templateId: String): Result<Unit> {
        val docPath = "users/$userId/recurringTemplates/$templateId"
        return try {
            validateOwner(userId)
            require(templateId.isNotBlank()) { "Template ID is required." }
            db.collection("users").document(userId)
                .collection("recurringTemplates").document(templateId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun saveTimeEntry(
        userId: String,
        existingEntryId: String?,
        clientId: String,
        clientName: String,
        projectName: String,
        description: String,
        startedAtMillis: Long,
        endedAtMillis: Long,
        durationSeconds: Long,
        hourlyRateCents: Long,
        billed: Boolean,
        invoiceId: String
    ): Result<String> {
        var docPath = "users/$userId/timeEntries"
        return try {
            validateOwner(userId)
            val cleanProject = projectName.trim().take(120)
            require(cleanProject.isNotEmpty()) { "Project name is required." }
            val safeDuration = durationSeconds.coerceIn(1L, 864_000L)
            val safeRate = hourlyRateCents.coerceIn(0L, 100_000_000L)
            val billableCents = TaxCalculator.computeBillableCents(safeDuration, safeRate)
                .coerceIn(0L, 10_000_000_000L)

            val colRef = db.collection("users").document(userId).collection("timeEntries")
            if (existingEntryId.isNullOrBlank()) {
                val docRef = colRef.document()
                docPath = docRef.path
                docRef.set(
                    mapOf(
                        "userId" to userId,
                        "clientId" to clientId.trim().take(128),
                        "clientName" to clientName.trim().take(120),
                        "projectName" to cleanProject,
                        "description" to description.trim().take(240),
                        "startedAtMillis" to startedAtMillis.coerceAtLeast(1L),
                        "endedAtMillis" to endedAtMillis.coerceAtLeast(0L),
                        "durationSeconds" to safeDuration,
                        "hourlyRateCents" to safeRate,
                        "billableCents" to billableCents,
                        "billed" to billed,
                        "invoiceId" to invoiceId.trim().take(128),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(docRef.id)
            } else {
                val docRef = colRef.document(existingEntryId)
                docPath = docRef.path
                docRef.update(
                    mapOf(
                        "clientId" to clientId.trim().take(128),
                        "clientName" to clientName.trim().take(120),
                        "projectName" to cleanProject,
                        "description" to description.trim().take(240),
                        "startedAtMillis" to startedAtMillis.coerceAtLeast(1L),
                        "endedAtMillis" to endedAtMillis.coerceAtLeast(0L),
                        "durationSeconds" to safeDuration,
                        "hourlyRateCents" to safeRate,
                        "billableCents" to billableCents,
                        "billed" to billed,
                        "invoiceId" to invoiceId.trim().take(128),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(existingEntryId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun markTimeEntriesBilled(
        userId: String,
        entryIds: List<String>,
        invoiceId: String
    ): Result<Unit> {
        val docPath = "users/$userId/timeEntries"
        return try {
            validateOwner(userId)
            if (entryIds.isEmpty()) return Result.success(Unit)
            val batch = db.batch()
            val colRef = db.collection("users").document(userId).collection("timeEntries")
            entryIds.distinct().forEach { id ->
                if (id.isNotBlank()) {
                    batch.update(
                        colRef.document(id),
                        mapOf(
                            "billed" to true,
                            "invoiceId" to invoiceId.trim().take(128),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteTimeEntry(userId: String, entryId: String): Result<Unit> {
        val docPath = "users/$userId/timeEntries/$entryId"
        return try {
            validateOwner(userId)
            require(entryId.isNotBlank()) { "Time entry ID is required." }
            db.collection("users").document(userId)
                .collection("timeEntries").document(entryId)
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

    private fun sanitizeLineItems(lineItems: List<InvoiceLineItem>): List<InvoiceLineItem> {
        return lineItems
            .filter { it.description.trim().isNotEmpty() && it.quantity >= 1L }
            .take(25)
            .map {
                InvoiceLineItem(
                    description = it.description.trim().take(160),
                    quantity = it.quantity.coerceIn(1L, 100_000L),
                    unitPriceCents = it.unitPriceCents.coerceIn(0L, 10_000_000_000L)
                )
            }
    }

    private fun serializeLineItems(lines: List<InvoiceLineItem>): List<Map<String, Any>> {
        return lines.map { line ->
            mapOf(
                "description" to line.description,
                "quantity" to line.quantity,
                "unitPriceCents" to line.unitPriceCents
            )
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
