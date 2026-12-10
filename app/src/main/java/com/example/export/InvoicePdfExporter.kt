package com.example.export

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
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

object ReceiptStorage {
    fun copyUriToAppReceipts(context: Context, sourceUri: Uri): Result<String> = runCatching {
        val receiptsDir = File(context.filesDir, "receipts").apply { mkdirs() }
        val fileName = "receipt_${System.currentTimeMillis()}.jpg"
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
        val file = File(File(context.filesDir, "receipts"), safeName)
        return file.takeIf { it.exists() }
    }
}

object InvoicePdfExporter {
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_X = 44f

    fun exportAndShareInvoice(
        context: Context,
        invoice: Invoice,
        settings: TaxSettings,
        isPro: Boolean
    ): Result<Unit> = runCatching {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = invoice.invoiceNumber.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val outFile = File(exportDir, "$safeName.pdf")

        val pdf = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
        val page = pdf.startPage(pageInfo)
        drawSwissInvoicePage(page.canvas, invoice, settings, isPro)
        pdf.finishPage(page)

        FileOutputStream(outFile).use { stream ->
            pdf.writeTo(stream)
        }
        pdf.close()

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            outFile
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Invoice ${invoice.invoiceNumber}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Share Invoice ${invoice.invoiceNumber}")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    private fun drawSwissInvoicePage(
        canvas: Canvas,
        invoice: Invoice,
        settings: TaxSettings,
        isPro: Boolean
    ) {
        val paperPaint = Paint().apply {
            color = Color.parseColor("#FDFCF9")
            style = Paint.Style.FILL
        }
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), paperPaint)

        val inkColor = Color.parseColor("#111111")
        val mutedColor = Color.parseColor("#57534E")
        val vermilionColor = Color.parseColor("#D9381E")
        val mintColor = Color.parseColor("#1B5E3A")
        val ruleColor = Color.parseColor("#D6D1C7")

        val rulePaint = Paint().apply {
            color = ruleColor
            strokeWidth = 1f
        }
        val accentRulePaint = Paint().apply {
            color = vermilionColor
            strokeWidth = 3f
        }
        val studioPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            textSize = 18f
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            textSize = 30f
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        }
        val monoLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedColor
            textSize = 9f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        val monoValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            textSize = 11f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            textSize = 11f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val bodyMutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedColor
            textSize = 10f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

        // Top Swiss vermilion registration bar
        canvas.drawLine(MARGIN_X, 42f, PAGE_WIDTH - MARGIN_X, 42f, accentRulePaint)

        // Studio header vs Invoice title
        val studioName = settings.businessName.ifBlank { "Independent Studio" }
        canvas.drawText(studioName, MARGIN_X, 72f, studioPaint)
        var studioY = 88f
        if (settings.businessEmail.isNotBlank()) {
            canvas.drawText(settings.businessEmail, MARGIN_X, studioY, bodyMutedPaint)
            studioY += 14f
        }
        if (settings.businessAddress.isNotBlank()) {
            settings.businessAddress
                .lines()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .take(2)
                .forEach { line ->
                    canvas.drawText(line.take(64), MARGIN_X, studioY, bodyMutedPaint)
                    studioY += 14f
                }
        }

        val rightX = PAGE_WIDTH - MARGIN_X
        titlePaint.textAlign = Paint.Align.RIGHT
        canvas.drawText("INVOICE", rightX, 74f, titlePaint)
        monoValuePaint.textAlign = Paint.Align.RIGHT
        canvas.drawText(invoice.invoiceNumber, rightX, 92f, monoValuePaint)

        val statusPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = when (invoice.invoiceStatus) {
                InvoiceStatus.PAID -> mintColor
                InvoiceStatus.OVERDUE -> vermilionColor
                else -> mutedColor
            }
            textSize = 10f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText("STATUS: ${invoice.status}", rightX, 108f, statusPaint)
        monoValuePaint.textAlign = Paint.Align.LEFT

        // Hairline divider
        canvas.drawLine(MARGIN_X, 134f, rightX, 134f, rulePaint)

        // Metadata Grid
        canvas.drawText("BILLED TO", MARGIN_X, 156f, monoLabelPaint)
        canvas.drawText(invoice.clientName, MARGIN_X, 174f, bodyPaint)
        if (invoice.clientEmail.isNotBlank()) {
            canvas.drawText(invoice.clientEmail, MARGIN_X, 190f, bodyMutedPaint)
        }

        val col2X = 340f
        canvas.drawText("ISSUED", col2X, 156f, monoLabelPaint)
        canvas.drawText(Formatters.formatDate(invoice.issueDateMillis), col2X, 174f, monoValuePaint)
        canvas.drawText("DUE DATE", col2X + 115f, 156f, monoLabelPaint)
        canvas.drawText(Formatters.formatDate(invoice.dueDateMillis), col2X + 115f, 174f, monoValuePaint)

        // Table Header
        var y = 232f
        canvas.drawLine(MARGIN_X, y, rightX, y, Paint().apply {
            color = inkColor
            strokeWidth = 1.5f
        })
        y += 18f
        canvas.drawText("DESCRIPTION", MARGIN_X, y, monoLabelPaint)
        monoLabelPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText("QTY", 370f, y, monoLabelPaint)
        canvas.drawText("RATE", 455f, y, monoLabelPaint)
        canvas.drawText("AMOUNT", rightX, y, monoLabelPaint)
        monoLabelPaint.textAlign = Paint.Align.LEFT
        y += 10f
        canvas.drawLine(MARGIN_X, y, rightX, y, rulePaint)

        // Line items
        val currency = settings.currencyCode.ifBlank { "USD" }
        for (item in invoice.lineItems) {
            y += 24f
            if (y > 670f) break
            canvas.drawText(item.description.take(46), MARGIN_X, y, bodyPaint)
            monoValuePaint.textAlign = Paint.Align.RIGHT
            canvas.drawText(item.quantity.toString(), 370f, y, monoValuePaint)
            canvas.drawText(Formatters.formatCents(item.unitPriceCents, currency), 455f, y, monoValuePaint)
            canvas.drawText(Formatters.formatCents(item.lineTotalCents, currency), rightX, y, monoValuePaint)
            monoValuePaint.textAlign = Paint.Align.LEFT
            y += 12f
            canvas.drawLine(MARGIN_X, y, rightX, y, rulePaint)
        }

        // Totals Block
        y += 28f
        val totalsLabelX = 375f
        canvas.drawText("SUBTOTAL", totalsLabelX, y, monoLabelPaint)
        monoValuePaint.textAlign = Paint.Align.RIGHT
        canvas.drawText(Formatters.formatCents(invoice.subtotalCents, currency), rightX, y, monoValuePaint)

        y += 20f
        canvas.drawText("TAX (${invoice.taxRatePct}%)", totalsLabelX, y, monoLabelPaint)
        canvas.drawText(Formatters.formatCents(invoice.taxCents, currency), rightX, y, monoValuePaint)

        y += 14f
        canvas.drawLine(totalsLabelX, y, rightX, y, Paint().apply {
            color = inkColor
            strokeWidth = 1.5f
        })
        y += 24f
        val grandLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            textSize = 11f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val grandValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            textSize = 16f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText("TOTAL DUE", totalsLabelX, y, grandLabelPaint)
        canvas.drawText(Formatters.formatCents(invoice.totalCents, currency), rightX, y, grandValuePaint)
        monoValuePaint.textAlign = Paint.Align.LEFT

        // Notes
        if (invoice.notes.isNotBlank()) {
            val notesTop = (y + 44f).coerceAtLeast(560f)
            canvas.drawLine(MARGIN_X, notesTop, rightX, notesTop, rulePaint)
            canvas.drawText("PAYMENT TERMS & NOTES", MARGIN_X, notesTop + 18f, monoLabelPaint)
            canvas.drawText(invoice.notes.take(90), MARGIN_X, notesTop + 36f, bodyMutedPaint)
        }

        // Footer
        canvas.drawLine(MARGIN_X, PAGE_HEIGHT - 64f, rightX, PAGE_HEIGHT - 64f, rulePaint)
        val footerText = if (isPro) {
            "$studioName  •  Document ${invoice.invoiceNumber}"
        } else {
            "Prepared with Folio Ledger  •  Upgrade to Folio Pro to remove footer mark"
        }
        canvas.drawText(footerText, MARGIN_X, PAGE_HEIGHT - 44f, bodyMutedPaint)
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
                val y = TaxCalculator.yearOfMillis(inv.issueDateMillis)
                y == null || y == filterYear
            }
        } else {
            invoices
        }
        val scopedExpenses = if (filterYear != null) {
            expenses.filter { exp ->
                val y = TaxCalculator.yearOfMillis(exp.dateMillis)
                y == null || y == filterYear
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

    fun exportAndShareYearSummary(
        context: Context,
        year: Int,
        invoices: List<Invoice>,
        expenses: List<Expense>,
        currencyCode: String
    ): Result<Unit> = runCatching {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outFile = File(exportDir, "folio-tax-ledger-$year.csv")
        outFile.writeText(buildYearSummaryCsv(invoices, expenses, currencyCode, filterYear = year))
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            outFile
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Folio Tax Ledger $year")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Export Tax Summary CSV")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    private fun formatDecimalCents(cents: Long): String =
        String.format(Locale.US, "%.2f", cents / 100.0)

    internal fun escapeCsv(raw: String): String {
        val clean = raw.replace("\n", " ").replace("\r", " ")
        val formulaSafe = if (clean.isNotEmpty() && clean.first() in charArrayOf('=', '+', '-', '@')) {
            "'$clean"
        } else {
            clean
        }
        return if (formulaSafe.contains(",") || formulaSafe.contains("\"")) {
            "\"${formulaSafe.replace("\"", "\"\"")}\""
        } else {
            formulaSafe
        }
    }
}
