package com.example.export

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.model.Expense
import com.example.data.model.Invoice
import com.example.data.model.InvoiceStatus
import com.example.data.model.TaxSettings
import com.example.domain.Formatters
import com.example.domain.TaxCalculator
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID

object ReceiptStorage {
    fun importReceiptFromUri(context: Context, sourceUri: Uri): Result<String> = runCatching {
        val receiptsDir = File(context.filesDir, "receipts").apply { mkdirs() }
        val fileName = "receipt_${UUID.randomUUID()}.jpg"
        val destFile = File(receiptsDir, fileName)
        context.contentResolver.openInputStream(sourceUri)?.use { input ->
            FileOutputStream(destFile).use { output ->
                input.copyTo(output)
            }
        } ?: error("Unable to open selected image.")
        fileName
    }

    fun resolveReceiptFile(context: Context, receiptLocalPath: String): File? {
        if (receiptLocalPath.isBlank()) return null
        val safeName = File(receiptLocalPath).name
        if (safeName.isBlank()) return null
        val receiptsDir = File(context.filesDir, "receipts")
        val candidate = File(receiptsDir, safeName)
        return runCatching {
            val canonicalBase = receiptsDir.canonicalPath
            val canonicalTarget = candidate.canonicalPath
            if (canonicalTarget.startsWith(canonicalBase + File.separator) && candidate.isFile) {
                candidate
            } else {
                null
            }
        }.getOrNull()
    }
}

object InvoicePdfExporter {
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_X = 42f

    fun generateInvoicePdf(
        context: Context,
        invoice: Invoice,
        settings: TaxSettings
    ): Result<File> = runCatching {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = invoice.invoiceNumber.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { "invoice" }
        val outFile = File(exportDir, "$safeName.pdf")

        val pdf = PdfDocument()
        try {
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
            val page = pdf.startPage(pageInfo)
            drawAtelierInvoicePage(page.canvas, invoice, settings)
            pdf.finishPage(page)

            FileOutputStream(outFile).use { stream ->
                pdf.writeTo(stream)
            }
        } finally {
            pdf.close()
        }
        outFile
    }

    fun shareFile(
        context: Context,
        file: File,
        mimeType: String,
        title: String
    ) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun drawAtelierInvoicePage(
        canvas: Canvas,
        invoice: Invoice,
        settings: TaxSettings
    ) {
        val paperColor = Color.parseColor("#F6F2EA")
        val cardColor = Color.parseColor("#FDFBF7")
        val forestHeroColor = Color.parseColor("#1F3A30")
        val forestAccent = Color.parseColor("#1F5C45")
        val terracottaColor = Color.parseColor("#C05638")
        val ochreColor = Color.parseColor("#B67B28")
        val inkColor = Color.parseColor("#1D1A16")
        val mutedColor = Color.parseColor("#615A50")
        val ivoryColor = Color.parseColor("#F6F2EA")
        val heroMutedColor = Color.parseColor("#B7C8BF")
        val ruleColor = Color.parseColor("#DDD5C7")

        val rightX = PAGE_WIDTH - MARGIN_X

        // Warm archival cotton-rag background
        canvas.drawRect(
            0f,
            0f,
            PAGE_WIDTH.toFloat(),
            PAGE_HEIGHT.toFloat(),
            Paint().apply {
                color = paperColor
                style = Paint.Style.FILL
            }
        )

        // Deep Botanical Forest masthead block
        val heroBottom = 148f
        canvas.drawRect(
            0f,
            0f,
            PAGE_WIDTH.toFloat(),
            heroBottom,
            Paint().apply {
                color = forestHeroColor
                style = Paint.Style.FILL
            }
        )

        // Kiln terracotta signature bar below masthead
        canvas.drawRect(
            0f,
            heroBottom,
            PAGE_WIDTH.toFloat(),
            heroBottom + 4f,
            Paint().apply {
                color = terracottaColor
                style = Paint.Style.FILL
            }
        )

        val studioPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ivoryColor
            textSize = 20f
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        }
        val heroSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = heroMutedColor
            textSize = 10f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val invoiceTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ivoryColor
            textSize = 28f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        }
        val heroMonoRightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ivoryColor
            textSize = 11f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val rulePaint = Paint().apply {
            color = ruleColor
            strokeWidth = 1f
        }
        val monoLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedColor
            textSize = 8.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        val monoValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            textSize = 10.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            textSize = 11f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val bodyBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            textSize = 12f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyMutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedColor
            textSize = 10f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

        val studioName = settings.businessName.ifBlank { "Independent Studio" }
        canvas.drawText(studioName.take(40), MARGIN_X, 56f, studioPaint)
        var studioY = 76f
        if (settings.businessEmail.isNotBlank()) {
            canvas.drawText(settings.businessEmail.take(56), MARGIN_X, studioY, heroSubPaint)
            studioY += 15f
        }
        if (settings.businessAddress.isNotBlank()) {
            settings.businessAddress
                .lines()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .take(2)
                .forEach { line ->
                    canvas.drawText(line.take(64), MARGIN_X, studioY, heroSubPaint)
                    studioY += 14f
                }
        }

        canvas.drawText("Invoice", rightX, 60f, invoiceTitlePaint)
        canvas.drawText(invoice.invoiceNumber, rightX, 82f, heroMonoRightPaint)

        // Status pill inside masthead
        val statusText = invoice.invoiceStatus.label.uppercase(Locale.US)
        val statusPillColor = when (invoice.invoiceStatus) {
            InvoiceStatus.PAID -> forestAccent
            InvoiceStatus.OVERDUE -> terracottaColor
            InvoiceStatus.SENT -> ochreColor
            InvoiceStatus.DRAFT -> Color.parseColor("#4B5A53")
        }
        val pillWidth = 86f
        val pillRect = RectF(rightX - pillWidth, 94f, rightX, 114f)
        canvas.drawRoundRect(
            pillRect,
            6f,
            6f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = statusPillColor
                style = Paint.Style.FILL
            }
        )
        canvas.drawText(
            statusText,
            pillRect.centerX(),
            107.5f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ivoryColor
                textSize = 8.5f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
        )

        // Billed To & Dates archival card
        val metaCardRect = RectF(MARGIN_X, 174f, rightX, 248f)
        canvas.drawRoundRect(
            metaCardRect,
            10f,
            10f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = cardColor
                style = Paint.Style.FILL
            }
        )
        canvas.drawRoundRect(
            metaCardRect,
            10f,
            10f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ruleColor
                style = Paint.Style.STROKE
                strokeWidth = 1f
            }
        )

        canvas.drawText("BILLED TO", MARGIN_X + 16f, 196f, monoLabelPaint)
        canvas.drawText(invoice.clientName.take(44), MARGIN_X + 16f, 215f, bodyBoldPaint)
        if (invoice.clientEmail.isNotBlank()) {
            canvas.drawText(invoice.clientEmail.take(48), MARGIN_X + 16f, 232f, bodyMutedPaint)
        }

        val col2X = 338f
        canvas.drawText("ISSUED", col2X, 196f, monoLabelPaint)
        canvas.drawText(Formatters.formatDate(invoice.issueDateMillis), col2X, 215f, monoValuePaint)
        canvas.drawText("DUE DATE", col2X + 108f, 196f, monoLabelPaint)
        canvas.drawText(Formatters.formatDate(invoice.dueDateMillis), col2X + 108f, 215f, monoValuePaint)

        // Table Header
        var y = 278f
        canvas.drawLine(MARGIN_X, y, rightX, y, Paint().apply {
            color = forestHeroColor
            strokeWidth = 1.5f
        })
        y += 18f
        canvas.drawText("DESCRIPTION", MARGIN_X, y, monoLabelPaint)
        monoLabelPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText("QTY", 374f, y, monoLabelPaint)
        canvas.drawText("RATE", 458f, y, monoLabelPaint)
        canvas.drawText("AMOUNT", rightX, y, monoLabelPaint)
        monoLabelPaint.textAlign = Paint.Align.LEFT
        y += 10f
        canvas.drawLine(MARGIN_X, y, rightX, y, rulePaint)

        // Line items (capped cleanly so totals, notes, and footer never collide)
        val currency = settings.currencyCode.ifBlank { "USD" }
        var drawnCount = 0
        for (item in invoice.lineItems) {
            if (y + 36f > 540f) break
            y += 24f
            canvas.drawText(item.description.take(48), MARGIN_X, y, bodyPaint)
            monoValuePaint.textAlign = Paint.Align.RIGHT
            canvas.drawText(item.quantity.toString(), 374f, y, monoValuePaint)
            canvas.drawText(Formatters.formatCents(item.unitPriceCents, currency), 458f, y, monoValuePaint)
            canvas.drawText(Formatters.formatCents(item.lineTotalCents, currency), rightX, y, monoValuePaint)
            monoValuePaint.textAlign = Paint.Align.LEFT
            y += 12f
            canvas.drawLine(MARGIN_X, y, rightX, y, rulePaint)
            drawnCount++
        }
        val remainingItems = invoice.lineItems.size - drawnCount
        if (remainingItems > 0) {
            y += 18f
            canvas.drawText(
                "+ $remainingItems additional line item(s) included in subtotal below",
                MARGIN_X,
                y,
                bodyMutedPaint
            )
            y += 8f
            canvas.drawLine(MARGIN_X, y, rightX, y, rulePaint)
        }

        // Totals Block
        y += 26f
        val totalsLabelX = 365f
        canvas.drawText("SUBTOTAL", totalsLabelX, y, monoLabelPaint)
        monoValuePaint.textAlign = Paint.Align.RIGHT
        canvas.drawText(Formatters.formatCents(invoice.subtotalCents, currency), rightX, y, monoValuePaint)

        y += 20f
        canvas.drawText("TAX (${invoice.taxRatePct}%)", totalsLabelX, y, monoLabelPaint)
        canvas.drawText(Formatters.formatCents(invoice.taxCents, currency), rightX, y, monoValuePaint)

        y += 14f
        canvas.drawLine(totalsLabelX, y, rightX, y, Paint().apply {
            color = forestHeroColor
            strokeWidth = 1.5f
        })
        y += 26f

        val grandLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            textSize = 11f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val grandValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = forestAccent
            textSize = 17f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText("TOTAL DUE", totalsLabelX, y, grandLabelPaint)
        canvas.drawText(Formatters.formatCents(invoice.totalCents, currency), rightX, y, grandValuePaint)
        monoValuePaint.textAlign = Paint.Align.LEFT

        // Notes
        if (invoice.notes.isNotBlank()) {
            val notesTop = (y + 38f).coerceAtLeast(568f).coerceAtMost(715f)
            canvas.drawLine(MARGIN_X, notesTop, rightX, notesTop, rulePaint)
            canvas.drawText("PAYMENT TERMS & NOTES", MARGIN_X, notesTop + 18f, monoLabelPaint)
            val lines = invoice.notes.chunked(84).take(3)
            var noteY = notesTop + 36f
            lines.forEach { chunk ->
                canvas.drawText(chunk, MARGIN_X, noteY, bodyMutedPaint)
                noteY += 14f
            }
        }

        // Clean Studio Footer (all features unlocked — no watermark)
        canvas.drawLine(MARGIN_X, PAGE_HEIGHT - 60f, rightX, PAGE_HEIGHT - 60f, rulePaint)
        canvas.drawText(
            "$studioName  •  Document ${invoice.invoiceNumber}",
            MARGIN_X,
            PAGE_HEIGHT - 40f,
            bodyMutedPaint
        )
        val rightFooter = Paint(bodyMutedPaint).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText(
            "Thank you for your business",
            rightX,
            PAGE_HEIGHT - 40f,
            rightFooter
        )
    }
}

object TaxCsvExporter {
    fun buildYearSummaryCsv(
        invoices: List<Invoice>,
        expenses: List<Expense>,
        currencyCode: String,
        filterYear: Int? = null
    ): String {
        val scopedInvoices = if (filterYear != null) {
            invoices.filter { inv ->
                TaxCalculator.yearOfMillis(inv.issueDateMillis) == filterYear
            }
        } else {
            invoices
        }
        val scopedExpenses = if (filterYear != null) {
            expenses.filter { exp ->
                TaxCalculator.yearOfMillis(exp.dateMillis) == filterYear
            }
        } else {
            expenses
        }

        val sb = StringBuilder()
        sb.appendLine("RecordType,Date,Reference,PartyOrCategory,StatusOrDeductible,SubtotalOrAmount,Tax,Total,Currency,Notes")

        for (inv in scopedInvoices) {
            val date = Formatters.formatDate(inv.issueDateMillis)
            sb.appendLine(
                listOf(
                    "INVOICE",
                    escapeCsv(date),
                    escapeCsv(inv.invoiceNumber),
                    escapeCsv(inv.clientName),
                    escapeCsv(inv.status),
                    formatDecimalCents(inv.subtotalCents),
                    formatDecimalCents(inv.taxCents),
                    formatDecimalCents(inv.totalCents),
                    escapeCsv(currencyCode),
                    escapeCsv(inv.notes)
                ).joinToString(",")
            )
        }

        for (exp in scopedExpenses) {
            val date = Formatters.formatDate(exp.dateMillis)
            sb.appendLine(
                listOf(
                    "EXPENSE",
                    escapeCsv(date),
                    escapeCsv(exp.id.take(8)),
                    escapeCsv("${exp.merchant} (${exp.category})"),
                    if (exp.deductible) "DEDUCTIBLE" else "NON_DEDUCTIBLE",
                    formatDecimalCents(exp.amountCents),
                    "0.00",
                    formatDecimalCents(exp.amountCents),
                    escapeCsv(currencyCode),
                    escapeCsv(exp.notes)
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    fun generateTaxCsv(
        context: Context,
        year: Int,
        invoices: List<Invoice>,
        expenses: List<Expense>,
        currencyCode: String
    ): Result<File> = runCatching {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outFile = File(exportDir, "folio-tax-ledger-$year.csv")
        outFile.writeText(buildYearSummaryCsv(invoices, expenses, currencyCode, filterYear = year))
        outFile
    }

    private fun formatDecimalCents(cents: Long): String =
        String.format(Locale.US, "%.2f", cents / 100.0)

    internal fun escapeCsv(raw: String): String {
        val clean = raw.replace("\r", " ").replace("\n", " ")
        val firstNonWs = clean.trimStart().firstOrNull()
        val isDangerousFormula = clean.isNotEmpty() && (
            clean.first() in charArrayOf('=', '+', '-', '@', '\t') ||
                (firstNonWs != null && firstNonWs in charArrayOf('=', '+', '-', '@'))
            )
        val sanitized = clean.replace("\t", " ")
        val formulaSafe = if (isDangerousFormula) "'$sanitized" else sanitized
        return if (formulaSafe.contains(",") || formulaSafe.contains("\"")) {
            "\"${formulaSafe.replace("\"", "\"\"")}\""
        } else {
            formulaSafe
        }
    }
}
