package com.example.util

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.data.local.PaymentMode
import com.example.data.repository.AccountingSnapshot
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

enum class ReportType {
    PURCHASE_BILL_REGISTER,
    PARTY_LEDGER,
    PENDING_BILL_REPORT,
    PAYMENT_REPORT,
    DISCOUNT_REPORT,
    ADJUSTMENT_REPORT,
    CASH_PAYMENT_REPORT,
    UPI_PAYMENT_REPORT,
    BANK_PAYMENT_REPORT,
    PARTY_OUTSTANDING_REPORT
}

data class ReportTable(
    val title: String,
    val subtitle: String,
    val headers: List<String>,
    val rows: List<List<String>>,
    val summaryPairs: List<Pair<String, String>>
)

object ReportGenerator {

    fun buildReport(
        type: ReportType,
        snapshot: AccountingSnapshot,
        selectedPartyId: Long?,
        currencySymbol: String = "₹"
    ): ReportTable {
        val partyMap = snapshot.parties.associateBy { it.id }
        val partyNameFilter = selectedPartyId?.let { partyMap[it]?.name } ?: "All Parties"
        val generatedAt = "Generated: ${MoneyUtils.formatDateTime(System.currentTimeMillis())} • Filter: $partyNameFilter"

        return when (type) {
            ReportType.PURCHASE_BILL_REGISTER -> {
                val filtered = snapshot.billSummaries.filter { selectedPartyId == null || it.bill.partyId == selectedPartyId }
                val rows = filtered.map {
                    listOf(
                        MoneyUtils.formatDateShort(it.bill.billDate),
                        it.partyName,
                        it.bill.billNumber,
                        MoneyUtils.formatPaise(it.bill.billAmountPaise, currencySymbol),
                        MoneyUtils.formatPaise(it.bill.gstAmountPaise, currencySymbol),
                        MoneyUtils.formatPaise(it.pendingAmountPaise, currencySymbol),
                        it.status.name.replace("_", " ")
                    )
                }
                ReportTable(
                    title = "Purchase Bill Register",
                    subtitle = generatedAt,
                    headers = listOf("Date", "Party", "Bill No", "Amount", "GST", "Pending", "Status"),
                    rows = rows,
                    summaryPairs = listOf(
                        "Total Bills" to filtered.size.toString(),
                        "Total Purchase" to MoneyUtils.formatPaise(filtered.sumOf { it.bill.billAmountPaise }, currencySymbol),
                        "Total GST" to MoneyUtils.formatPaise(filtered.sumOf { it.bill.gstAmountPaise }, currencySymbol),
                        "Total Pending" to MoneyUtils.formatPaise(filtered.sumOf { it.pendingAmountPaise }, currencySymbol)
                    )
                )
            }

            ReportType.PARTY_LEDGER -> {
                val targetParty = selectedPartyId?.let { partyMap[it] } ?: snapshot.parties.firstOrNull()
                if (targetParty == null) {
                    ReportTable(
                        title = "Party Ledger",
                        subtitle = generatedAt,
                        headers = listOf("Date", "Particulars", "Bill (+)", "Paid (-)", "Disc (-)", "Adj (+/-)", "Running Bal"),
                        rows = emptyList(),
                        summaryPairs = listOf("Status" to "No party available")
                    )
                } else {
                    val pBills = snapshot.bills.filter { it.partyId == targetParty.id }
                    val pPayments = snapshot.payments.filter { it.partyId == targetParty.id }
                    val pAdj = snapshot.adjustments.filter { it.partyId == targetParty.id }
                    val ledger = AccountingCalculator.buildPartyLedger(targetParty, pBills, pPayments, pAdj)
                    val rows = ledger.map { entry ->
                        val netAdj = entry.debitAdjustmentPaise - entry.creditAdjustmentPaise
                        listOf(
                            MoneyUtils.formatDateShort(entry.date),
                            entry.title,
                            if (entry.debitIncreasePaise > 0) MoneyUtils.formatPaise(entry.debitIncreasePaise, currencySymbol) else "-",
                            if (entry.actualPaymentPaise > 0) MoneyUtils.formatPaise(entry.actualPaymentPaise, currencySymbol) else "-",
                            if (entry.discountPaise > 0) MoneyUtils.formatPaise(entry.discountPaise, currencySymbol) else "-",
                            if (netAdj != 0L) MoneyUtils.formatPaise(netAdj, currencySymbol, showSign = true) else "-",
                            MoneyUtils.formatPaise(entry.runningBalancePaise, currencySymbol)
                        )
                    }
                    val closing = ledger.lastOrNull()?.runningBalancePaise ?: targetParty.openingBalancePaise
                    ReportTable(
                        title = "Party Ledger — ${targetParty.name}",
                        subtitle = "Generated: ${MoneyUtils.formatDateTime(System.currentTimeMillis())}",
                        headers = listOf("Date", "Particulars", "Bill (+)", "Paid (-)", "Disc (-)", "Adj", "Running Bal"),
                        rows = rows,
                        summaryPairs = listOf(
                            "Opening Balance" to MoneyUtils.formatPaise(targetParty.openingBalancePaise, currencySymbol),
                            "Total Purchase" to MoneyUtils.formatPaise(pBills.sumOf { it.billAmountPaise }, currencySymbol),
                            "Total Paid" to MoneyUtils.formatPaise(pPayments.sumOf { it.actualPaymentPaise }, currencySymbol),
                            "Closing Balance" to MoneyUtils.formatPaise(closing, currencySymbol)
                        )
                    )
                }
            }

            ReportType.PENDING_BILL_REPORT -> {
                val pending = snapshot.billSummaries.filter {
                    it.pendingAmountPaise > 0L && (selectedPartyId == null || it.bill.partyId == selectedPartyId)
                }
                val rows = pending.map {
                    listOf(
                        MoneyUtils.formatDateShort(it.bill.billDate),
                        it.partyName,
                        it.bill.billNumber,
                        MoneyUtils.formatPaise(it.bill.billAmountPaise, currencySymbol),
                        MoneyUtils.formatPaise(it.totalBalanceReductionPaise, currencySymbol),
                        MoneyUtils.formatPaise(it.pendingAmountPaise, currencySymbol)
                    )
                }
                ReportTable(
                    title = "Pending Bill Report",
                    subtitle = generatedAt,
                    headers = listOf("Date", "Party", "Bill No", "Bill Amt", "Settled", "Pending"),
                    rows = rows,
                    summaryPairs = listOf(
                        "Pending Bills" to pending.size.toString(),
                        "Total Bill Value" to MoneyUtils.formatPaise(pending.sumOf { it.bill.billAmountPaise }, currencySymbol),
                        "Total Pending" to MoneyUtils.formatPaise(pending.sumOf { it.pendingAmountPaise }, currencySymbol)
                    )
                )
            }

            ReportType.PAYMENT_REPORT -> buildPaymentReport(
                title = "Payment Report (All Modes)",
                modeFilter = null,
                snapshot = snapshot,
                selectedPartyId = selectedPartyId,
                currencySymbol = currencySymbol,
                subtitle = generatedAt
            )

            ReportType.CASH_PAYMENT_REPORT -> buildPaymentReport(
                title = "Cash Payment Report",
                modeFilter = PaymentMode.CASH,
                snapshot = snapshot,
                selectedPartyId = selectedPartyId,
                currencySymbol = currencySymbol,
                subtitle = generatedAt
            )

            ReportType.UPI_PAYMENT_REPORT -> buildPaymentReport(
                title = "UPI Payment Report",
                modeFilter = PaymentMode.UPI,
                snapshot = snapshot,
                selectedPartyId = selectedPartyId,
                currencySymbol = currencySymbol,
                subtitle = generatedAt
            )

            ReportType.BANK_PAYMENT_REPORT -> buildPaymentReport(
                title = "Bank Payment Report",
                modeFilter = PaymentMode.BANK_TRANSFER,
                snapshot = snapshot,
                selectedPartyId = selectedPartyId,
                currencySymbol = currencySymbol,
                subtitle = generatedAt
            )

            ReportType.DISCOUNT_REPORT -> {
                val discounted = snapshot.payments.filter {
                    it.discountPaise > 0L && (selectedPartyId == null || it.partyId == selectedPartyId)
                }
                val rows = discounted.map {
                    listOf(
                        MoneyUtils.formatDateShort(it.paymentDate),
                        partyMap[it.partyId]?.name ?: "",
                        it.paymentMode.replace("_", " "),
                        MoneyUtils.formatPaise(it.actualPaymentPaise, currencySymbol),
                        MoneyUtils.formatPaise(it.discountPaise, currencySymbol),
                        it.notes
                    )
                }
                ReportTable(
                    title = "Discount Report",
                    subtitle = generatedAt,
                    headers = listOf("Date", "Party", "Mode", "Actual Paid", "Discount", "Notes"),
                    rows = rows,
                    summaryPairs = listOf(
                        "Entries" to discounted.size.toString(),
                        "Total Discount" to MoneyUtils.formatPaise(discounted.sumOf { it.discountPaise }, currencySymbol)
                    )
                )
            }

            ReportType.ADJUSTMENT_REPORT -> {
                val filtered = snapshot.adjustments.filter { selectedPartyId == null || it.partyId == selectedPartyId }
                val rows = filtered.map {
                    listOf(
                        MoneyUtils.formatDateShort(it.adjustmentDate),
                        partyMap[it.partyId]?.name ?: "",
                        it.category.replace("_", " "),
                        it.direction,
                        MoneyUtils.formatPaise(it.amountPaise, currencySymbol),
                        it.notes
                    )
                }
                val creditSum = filtered.filter { it.direction == "CREDIT" }.sumOf { it.amountPaise }
                val debitSum = filtered.filter { it.direction == "DEBIT" }.sumOf { it.amountPaise }
                ReportTable(
                    title = "Adjustment Report",
                    subtitle = generatedAt,
                    headers = listOf("Date", "Party", "Category", "Type", "Amount", "Notes"),
                    rows = rows,
                    summaryPairs = listOf(
                        "Credit Adj." to MoneyUtils.formatPaise(creditSum, currencySymbol),
                        "Debit Adj." to MoneyUtils.formatPaise(debitSum, currencySymbol),
                        "Net Adj." to MoneyUtils.formatPaise(creditSum - debitSum, currencySymbol)
                    )
                )
            }

            ReportType.PARTY_OUTSTANDING_REPORT -> {
                val filtered = snapshot.partySummaries.filter { selectedPartyId == null || it.party.id == selectedPartyId }
                val rows = filtered.map {
                    listOf(
                        it.party.name,
                        MoneyUtils.formatPaise(it.party.openingBalancePaise, currencySymbol),
                        MoneyUtils.formatPaise(it.totalPurchasePaise, currencySymbol),
                        MoneyUtils.formatPaise(it.totalActualPaymentsPaise, currencySymbol),
                        MoneyUtils.formatPaise(it.totalDiscountsPaise, currencySymbol),
                        MoneyUtils.formatPaise(it.outstandingBalancePaise, currencySymbol),
                        MoneyUtils.formatPaise(it.advanceBalancePaise, currencySymbol)
                    )
                }
                ReportTable(
                    title = "Party Outstanding Report",
                    subtitle = generatedAt,
                    headers = listOf("Party", "Opening", "Purchase", "Paid", "Discount", "Outstanding", "Advance"),
                    rows = rows,
                    summaryPairs = listOf(
                        "Total Parties" to filtered.size.toString(),
                        "Total Outstanding" to MoneyUtils.formatPaise(filtered.sumOf { it.outstandingBalancePaise }, currencySymbol),
                        "Total Advance" to MoneyUtils.formatPaise(filtered.sumOf { it.advanceBalancePaise }, currencySymbol)
                    )
                )
            }
        }
    }

    private fun buildPaymentReport(
        title: String,
        modeFilter: String?,
        snapshot: AccountingSnapshot,
        selectedPartyId: Long?,
        currencySymbol: String,
        subtitle: String
    ): ReportTable {
        val partyMap = snapshot.parties.associateBy { it.id }
        val filtered = snapshot.payments.filter {
            (modeFilter == null || it.paymentMode == modeFilter) &&
                (selectedPartyId == null || it.partyId == selectedPartyId)
        }
        val rows = filtered.map { p ->
            val ref = p.upiTransactionId.ifBlank { p.bankReferenceNumber }.ifBlank { "-" }
            val reduction = AccountingCalculator.calculatePaymentBalanceReduction(p)
            listOf(
                MoneyUtils.formatDateShort(p.paymentDate),
                partyMap[p.partyId]?.name ?: "",
                p.paymentMode.replace("_", " "),
                MoneyUtils.formatPaise(p.actualPaymentPaise, currencySymbol),
                MoneyUtils.formatPaise(p.discountPaise, currencySymbol),
                MoneyUtils.formatPaise(reduction, currencySymbol),
                ref
            )
        }
        return ReportTable(
            title = title,
            subtitle = subtitle,
            headers = listOf("Date", "Party", "Mode", "Actual Paid", "Discount", "Reduction", "Ref / ID"),
            rows = rows,
            summaryPairs = listOf(
                "Payments" to filtered.size.toString(),
                "Actual Paid" to MoneyUtils.formatPaise(filtered.sumOf { it.actualPaymentPaise }, currencySymbol),
                "Discounts" to MoneyUtils.formatPaise(filtered.sumOf { it.discountPaise }, currencySymbol),
                "Balance Reduction" to MoneyUtils.formatPaise(filtered.sumOf { AccountingCalculator.calculatePaymentBalanceReduction(it) }, currencySymbol)
            )
        )
    }

    // --- Native Multi-page PDF Generator ---

    fun writePdfToOutputStream(table: ReportTable, outputStream: OutputStream) {
        val pageWidth = 595 // A4 portrait points
        val pageHeight = 842
        val margin = 28f
        val contentWidth = pageWidth - margin * 2

        val pdf = PdfDocument()
        val headerBgPaint = Paint().apply { color = Color.rgb(15, 76, 129) }
        val tableHeaderPaint = Paint().apply { color = Color.rgb(235, 242, 252) }
        val zebraPaint = Paint().apply { color = Color.rgb(248, 250, 252) }
        val linePaint = Paint().apply {
            color = Color.rgb(203, 213, 225)
            strokeWidth = 0.7f
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(219, 234, 254)
            textSize = 9.5f
        }
        val summaryLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(71, 85, 105)
            textSize = 8.5f
        }
        val summaryValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val cellHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 76, 129)
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 8.2f
        }
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 8f
        }

        val colCount = maxOf(1, table.headers.size)
        val colWidth = contentWidth / colCount
        val rowHeight = 20f

        var pageNum = 1
        var rowIndex = 0

        do {
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
            val page = pdf.startPage(pageInfo)
            val canvas = page.canvas
            var y = margin

            // Top Banner
            canvas.drawRect(margin, y, pageWidth - margin, y + 48f, headerBgPaint)
            canvas.drawText("MY ACCOUNTING BOOK — ${table.title}", margin + 12f, y + 22f, titlePaint)
            canvas.drawText(table.subtitle, margin + 12f, y + 38f, subPaint)
            y += 58f

            // Summary Row on page 1
            if (pageNum == 1 && table.summaryPairs.isNotEmpty()) {
                val boxWidth = contentWidth / table.summaryPairs.size
                table.summaryPairs.forEachIndexed { idx, (label, value) ->
                    val bx = margin + idx * boxWidth
                    canvas.drawRect(bx, y, bx + boxWidth - 4f, y + 34f, tableHeaderPaint)
                    canvas.drawText(truncateText(label, 20), bx + 6f, y + 13f, summaryLabelPaint)
                    canvas.drawText(truncateText(value, 22), bx + 6f, y + 27f, summaryValuePaint)
                }
                y += 44f
            }

            // Table Header
            canvas.drawRect(margin, y, pageWidth - margin, y + rowHeight, tableHeaderPaint)
            table.headers.forEachIndexed { cIdx, header ->
                canvas.drawText(truncateText(header, 16), margin + cIdx * colWidth + 4f, y + 13f, cellHeaderPaint)
            }
            y += rowHeight
            canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)

            // Rows
            if (table.rows.isEmpty()) {
                canvas.drawText("No records found for the selected filter.", margin + 8f, y + 18f, cellPaint)
            } else {
                while (rowIndex < table.rows.size && y + rowHeight < pageHeight - 38f) {
                    if (rowIndex % 2 == 1) {
                        canvas.drawRect(margin, y, pageWidth - margin, y + rowHeight, zebraPaint)
                    }
                    val row = table.rows[rowIndex]
                    row.forEachIndexed { cIdx, value ->
                        val maxChars = maxOf(10, (colWidth / 4.6f).toInt())
                        canvas.drawText(truncateText(value, maxChars), margin + cIdx * colWidth + 4f, y + 13f, cellPaint)
                    }
                    y += rowHeight
                    canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
                    rowIndex++
                }
            }

            // Footer
            canvas.drawText("My Accounting Book (Offline) • Page $pageNum", margin, pageHeight - 16f, footerPaint)
            pdf.finishPage(page)
            pageNum++
        } while (rowIndex < table.rows.size)

        pdf.writeTo(outputStream)
        pdf.close()
    }

    // --- Pure Kotlin Native .xlsx (OOXML Excel) Generator ---

    fun writeXlsxToOutputStream(table: ReportTable, outputStream: OutputStream) {
        val sheetXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")

            var rowNum = 1
            // Row 1: Report Title
            append(buildXmlRow(rowNum++, listOf("MY ACCOUNTING BOOK - ${table.title}"), styleId = 1))
            // Row 2: Subtitle
            append(buildXmlRow(rowNum++, listOf(table.subtitle), styleId = 0))
            // Row 3: Summary
            if (table.summaryPairs.isNotEmpty()) {
                val summaryCells = table.summaryPairs.map { "${it.first}: ${it.second}" }
                append(buildXmlRow(rowNum++, summaryCells, styleId = 2))
            }
            rowNum++ // blank separator row
            // Header row
            append(buildXmlRow(rowNum++, table.headers, styleId = 1))
            // Data rows
            table.rows.forEach { dataRow ->
                append(buildXmlRow(rowNum++, dataRow, styleId = 0))
            }

            append("</sheetData></worksheet>")
        }

        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""

        val rootRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

        val workbook = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="Report" sheetId="1" r:id="rId1"/>
  </sheets>
</workbook>"""

        val workbookRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

        val styles = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="2">
    <font><sz val="11"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
  </fonts>
  <fills count="4">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF0F4C81"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFEBF2FC"/></patternFill></fill>
  </fills>
  <borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>
  <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
  <cellXfs count="3">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1"/>
    <xf numFmtId="0" fontId="0" fillId="3" borderId="0" xfId="0" applyFill="1"/>
  </cellXfs>
</styleSheet>"""

        ZipOutputStream(outputStream).use { zos ->
            writeZipEntry(zos, "[Content_Types].xml", contentTypes)
            writeZipEntry(zos, "_rels/.rels", rootRels)
            writeZipEntry(zos, "xl/workbook.xml", workbook)
            writeZipEntry(zos, "xl/_rels/workbook.xml.rels", workbookRels)
            writeZipEntry(zos, "xl/styles.xml", styles)
            writeZipEntry(zos, "xl/worksheets/sheet1.xml", sheetXml)
        }
    }

    private fun writeZipEntry(zos: ZipOutputStream, name: String, content: String) {
        zos.putNextEntry(ZipEntry(name))
        zos.write(content.toByteArray(Charsets.UTF_8))
        zos.closeEntry()
    }

    private fun buildXmlRow(rowIndex: Int, cells: List<String>, styleId: Int): String = buildString {
        append("""<row r="$rowIndex">""")
        cells.forEachIndexed { colIdx, text ->
            val colRef = columnLetter(colIdx) + rowIndex
            val escaped = xmlEscape(text)
            append("""<c r="$colRef" t="inlineStr" s="$styleId"><is><t>$escaped</t></is></c>""")
        }
        append("</row>")
    }

    private fun columnLetter(index: Int): String {
        var n = index
        val sb = StringBuilder()
        while (n >= 0) {
            sb.append(('A' + (n % 26)))
            n = n / 26 - 1
        }
        return sb.reverse().toString()
    }

    private fun xmlEscape(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    private fun truncateText(text: String, maxChars: Int): String {
        return if (text.length <= maxChars) text else text.take(maxOf(1, maxChars - 1)) + "…"
    }
}
