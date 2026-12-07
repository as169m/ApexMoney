package com.example.core.pdf

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.core.common.MoneyFormatter
import java.io.File
import java.io.FileOutputStream

enum class InvoiceTemplateStyle(val label: String, val headerColorHex: Int, val paperLabel: String) {
    CLASSIC("Classic Professional", 0xFF0F172A.toInt(), "A4"),
    MINIMAL("Minimal Clean", 0xFF334155.toInt(), "A4"),
    CORPORATE("Corporate Navy", 0xFF1E3A8A.toInt(), "A4"),
    MODERN_BLUE("Modern Blue", 0xFF2563EB.toInt(), "A4"),
    RETAIL("Retail Bold", 0xFF7C3AED.toInt(), "A4"),
    COMPACT("Compact A5", 0xFF0F766E.toInt(), "A5"),
    PREMIUM("Premium Emerald", 0xFF065F46.toInt(), "A4"),
    GST_DETAILED("GST Detailed", 0xFF1D4ED8.toInt(), "A4"),
    THERMAL_80MM("Thermal Receipt", 0xFF111827.toInt(), "80mm"),
    SERVICE("Service Invoice", 0xFF4F46E5.toInt(), "A4")
}

data class PdfInvoiceLine(
    val name: String,
    val hsn: String,
    val qty: Double,
    val unit: String,
    val ratePaise: Long,
    val taxRate: Double,
    val totalPaise: Long
)

data class PdfInvoicePayload(
    val businessName: String,
    val businessAddress: String,
    val businessGstin: String,
    val businessPhone: String,
    val businessUpi: String,
    val documentTitle: String,
    val invoiceNumber: String,
    val invoiceDate: String,
    val dueDate: String,
    val customerName: String,
    val customerPhone: String,
    val customerGstin: String,
    val items: List<PdfInvoiceLine>,
    val subtotalPaise: Long,
    val cgstPaise: Long,
    val sgstPaise: Long,
    val igstPaise: Long,
    val discountPaise: Long,
    val grandTotalPaise: Long,
    val paidPaise: Long,
    val currencyCode: String = "INR",
    val terms: String = "Payment due within 15 days. Thank you for your business!",
    val template: InvoiceTemplateStyle = InvoiceTemplateStyle.MODERN_BLUE
)

/**
 * Generates real PDF invoices, financial reports, and CSV/JSON exports using Android PdfDocument + FileProvider.
 */
object InvoicePdfAndExportEngine {

    fun generateInvoicePdf(context: Context, payload: PdfInvoicePayload): File {
        val doc = PdfDocument()
        val isThermal = payload.template == InvoiceTemplateStyle.THERMAL_80MM
        val pageWidth = if (isThermal) 240 else 595
        val pageHeight = if (isThermal) 560 else 842

        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val margin = if (isThermal) 12f else 36f
        val contentWidth = pageWidth - margin * 2

        val headerPaint = Paint().apply {
            color = payload.template.headerColorHex
            style = Paint.Style.FILL
        }
        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = if (isThermal) 12f else 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = Paint().apply {
            color = Color.rgb(226, 232, 240)
            textSize = if (isThermal) 8f else 10f
        }
        val boldPaint = Paint().apply {
            color = Color.rgb(15, 23, 42)
            textSize = if (isThermal) 8.5f else 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint().apply {
            color = Color.rgb(51, 65, 85)
            textSize = if (isThermal) 8f else 10f
        }
        val linePaint = Paint().apply {
            color = Color.rgb(203, 213, 225)
            strokeWidth = 1f
        }

        // Header banner
        val headerHeight = if (isThermal) 52f else 90f
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), headerHeight, headerPaint)
        canvas.drawText(payload.businessName, margin, if (isThermal) 20f else 36f, titlePaint)
        if (payload.businessGstin.isNotBlank()) {
            canvas.drawText("GSTIN: ${payload.businessGstin}", margin, if (isThermal) 32f else 54f, subtitlePaint)
        }
        if (payload.businessPhone.isNotBlank()) {
            canvas.drawText("Ph: ${payload.businessPhone}", margin, if (isThermal) 43f else 70f, subtitlePaint)
        }

        if (!isThermal) {
            val rightPaint = Paint(titlePaint).apply { textAlign = Paint.Align.RIGHT; textSize = 16f }
            val rightSub = Paint(subtitlePaint).apply { textAlign = Paint.Align.RIGHT }
            canvas.drawText(payload.documentTitle.uppercase(), pageWidth - margin, 36f, rightPaint)
            canvas.drawText("#${payload.invoiceNumber}", pageWidth - margin, 54f, rightSub)
            canvas.drawText("Date: ${payload.invoiceDate} | Due: ${payload.dueDate}", pageWidth - margin, 70f, rightSub)
        }

        var y = headerHeight + 22f
        canvas.drawText("Bill To: ${payload.customerName}", margin, y, boldPaint)
        y += 14f
        if (payload.customerPhone.isNotBlank()) {
            canvas.drawText("Phone: ${payload.customerPhone}", margin, y, bodyPaint)
            y += 13f
        }
        if (payload.customerGstin.isNotBlank()) {
            canvas.drawText("Customer GSTIN: ${payload.customerGstin}", margin, y, bodyPaint)
            y += 13f
        }

        y += 8f
        canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
        y += 16f

        // Table Header
        canvas.drawText("Item", margin, y, boldPaint)
        canvas.drawText("Qty", margin + contentWidth * 0.52f, y, boldPaint)
        canvas.drawText("Rate", margin + contentWidth * 0.66f, y, boldPaint)
        val rightBody = Paint(bodyPaint).apply { textAlign = Paint.Align.RIGHT }
        val rightBold = Paint(boldPaint).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("Amount", pageWidth - margin, y, rightBold)
        y += 8f
        canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
        y += 15f

        for (item in payload.items) {
            canvas.drawText(item.name.take(30), margin, y, bodyPaint)
            canvas.drawText("${item.qty} ${item.unit}", margin + contentWidth * 0.52f, y, bodyPaint)
            canvas.drawText(MoneyFormatter.format(item.ratePaise, payload.currencyCode), margin + contentWidth * 0.66f, y, bodyPaint)
            canvas.drawText(MoneyFormatter.format(item.totalPaise, payload.currencyCode), pageWidth - margin, y, rightBody)
            y += 15f
        }

        y += 8f
        canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
        y += 16f

        fun drawTotalRow(label: String, value: Long, isStrong: Boolean = false) {
            val lp = if (isStrong) boldPaint else bodyPaint
            val rp = if (isStrong) rightBold else rightBody
            canvas.drawText(label, margin + contentWidth * 0.45f, y, lp)
            canvas.drawText(MoneyFormatter.format(value, payload.currencyCode, showDecimals = true), pageWidth - margin, y, rp)
            y += 15f
        }

        drawTotalRow("Taxable Subtotal", payload.subtotalPaise)
        if (payload.discountPaise > 0) drawTotalRow("Discount", -payload.discountPaise)
        if (payload.cgstPaise > 0) drawTotalRow("CGST", payload.cgstPaise)
        if (payload.sgstPaise > 0) drawTotalRow("SGST", payload.sgstPaise)
        if (payload.igstPaise > 0) drawTotalRow("IGST", payload.igstPaise)
        drawTotalRow("Grand Total", payload.grandTotalPaise, isStrong = true)
        drawTotalRow("Amount Paid", payload.paidPaise)
        drawTotalRow("Balance Due", (payload.grandTotalPaise - payload.paidPaise).coerceAtLeast(0L), isStrong = true)

        y += 12f
        canvas.drawText("In Words: ${MoneyFormatter.toIndianWords(payload.grandTotalPaise)}", margin, y, bodyPaint)
        y += 18f
        if (payload.businessUpi.isNotBlank()) {
            canvas.drawText("UPI Payment ID: ${payload.businessUpi}", margin, y, boldPaint)
            y += 15f
        }
        canvas.drawText("Terms: ${payload.terms}", margin, y, bodyPaint)

        doc.finishPage(page)

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeNum = payload.invoiceNumber.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val file = File(dir, "ApexMoney_${safeNum}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun generateTextReportPdf(
        context: Context,
        title: String,
        subtitle: String,
        rows: List<Pair<String, String>>,
        fileName: String
    ): File {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val headerPaint = Paint().apply { color = 0xFF0F172A.toInt() }
        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint().apply { color = Color.rgb(203, 213, 225); textSize = 10f }
        val rowLabel = Paint().apply { color = Color.rgb(30, 41, 59); textSize = 11f }
        val rowValue = Paint().apply {
            color = Color.rgb(15, 23, 42)
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val divider = Paint().apply { color = Color.rgb(226, 232, 240); strokeWidth = 1f }

        canvas.drawRect(0f, 0f, 595f, 80f, headerPaint)
        canvas.drawText("ApexMoney — $title", 36f, 36f, titlePaint)
        canvas.drawText(subtitle, 36f, 56f, subPaint)

        var y = 110f
        for ((k, v) in rows) {
            if (y > 800f) break
            canvas.drawText(k.take(55), 36f, y, rowLabel)
            canvas.drawText(v, 559f, y, rowValue)
            y += 8f
            canvas.drawLine(36f, y, 559f, y, divider)
            y += 18f
        }

        doc.finishPage(page)
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "$fileName.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun writeCsvFile(context: Context, fileName: String, header: List<String>, rows: List<List<String>>): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "$fileName.csv")
        val sb = StringBuilder()
        sb.appendLine(header.joinToString(",") { escapeCsv(it) })
        for (row in rows) {
            sb.appendLine(row.joinToString(",") { escapeCsv(it) })
        }
        file.writeText(sb.toString())
        return file
    }

    private fun escapeCsv(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    fun shareFile(context: Context, file: File, mimeType: String, subject: String) {
        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, subject).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun shareText(context: Context, text: String, title: String = "Share Reminder") {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun openWhatsAppReminder(context: Context, phone: String, message: String) {
        val digits = phone.filter { it.isDigit() }.let {
            if (it.length == 10) "91$it" else it
        }
        val encoded = java.net.URLEncoder.encode(message, "UTF-8")
        val uri = Uri.parse("https://wa.me/$digits?text=$encoded")
        val intent = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
            .onFailure { shareText(context, message, "Send Payment Reminder") }
    }
}
