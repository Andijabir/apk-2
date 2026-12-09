package com.example.export

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.data.local.CatalogItemEntity
import com.example.data.local.ClientEntity
import com.example.data.local.OwnerProfileEntity
import com.example.data.local.TransactionWithItems
import com.example.data.model.CatalogItemType
import com.example.data.model.ExportPurpose
import com.example.data.model.KycStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.model.TransactionType
import com.example.util.formatDateShort
import com.example.util.formatDateTime
import com.example.util.formatIsoDate
import com.example.util.formatMoney
import com.example.util.formatMonthBucket
import com.example.util.formatQty
import java.io.OutputStream
import java.util.Locale

data class ExportInput(
    val purpose: ExportPurpose,
    val owner: OwnerProfileEntity,
    val clients: List<ClientEntity>,
    val catalog: List<CatalogItemEntity>,
    val transactions: List<TransactionWithItems>,
    val periodLabel: String
)

object DocumentExportEngine {

    fun writeCsv(input: ExportInput, outputStream: OutputStream) {
        val sb = StringBuilder()
        val sym = input.owner.currencySymbol
        val txs = input.transactions.sortedBy { it.transaction.timestamp }

        sb.appendLine(csvRow("Report Purpose", input.purpose.title))
        sb.appendLine(csvRow("Business / Entity", input.owner.businessName.ifBlank { input.owner.ownerName.ifBlank { "SilverLedger User" } }))
        sb.appendLine(csvRow("Owner Tax ID", input.owner.taxId))
        sb.appendLine(csvRow("Bank / Account", "${input.owner.bankName} ${input.owner.bankAccountNumber}".trim()))
        sb.appendLine(csvRow("Period", input.periodLabel))
        sb.appendLine(csvRow("Currency", "${input.owner.currencyCode} ($sym)"))
        sb.appendLine(csvRow("Generated At", formatDateTime(System.currentTimeMillis())))
        sb.appendLine()

        when (input.purpose) {
            ExportPurpose.TAX -> {
                val sales = txs.filter { it.transaction.type == TransactionType.SALE_INCOME }
                val expenses = txs.filter { it.transaction.type == TransactionType.OPERATING_EXPENSE }
                val losses = txs.filter { it.transaction.type == TransactionType.LOSS }
                val putBack = txs.filter { it.transaction.type == TransactionType.PUT_BACK }
                val grossRev = sales.sumOf { it.transaction.subtotal - it.transaction.discountAmount }
                val taxCollected = sales.sumOf { it.transaction.taxAmount }
                val cogs = sales.sumOf { it.transaction.costBasis }
                val opEx = expenses.sumOf { it.transaction.totalAmount }
                val totalLoss = losses.sumOf { it.transaction.totalAmount }
                val totalPutBack = putBack.sumOf { it.transaction.totalAmount }
                val taxableProfit = grossRev - cogs - opEx - totalLoss

                sb.appendLine(csvRow("TAX SUMMARY METRIC", "AMOUNT ($sym)"))
                sb.appendLine(csvRow("Gross Revenue (Excl. Tax)", num2(grossRev)))
                sb.appendLine(csvRow("Cost of Goods & Services", num2(cogs)))
                sb.appendLine(csvRow("Deductible Operating Expenses", num2(opEx)))
                sb.appendLine(csvRow("Deductible Losses & Write-Offs", num2(totalLoss)))
                sb.appendLine(csvRow("Capital Put Back (Reinvested)", num2(totalPutBack)))
                sb.appendLine(csvRow("Sales Tax / VAT Collected", num2(taxCollected)))
                sb.appendLine(csvRow("Net Taxable Profit", num2(taxableProfit)))
                sb.appendLine()
            }
            ExportPurpose.BANK -> {
                val inflows = txs.filter { it.transaction.type == TransactionType.SALE_INCOME && it.transaction.status == PaymentStatus.PAID }
                    .sumOf { it.transaction.totalAmount }
                val pending = txs.filter { it.transaction.type == TransactionType.SALE_INCOME && it.transaction.status != PaymentStatus.PAID }
                    .sumOf { it.transaction.totalAmount }
                val outflows = txs.filter {
                    it.transaction.type == TransactionType.SUPPLY_RESTOCK ||
                        it.transaction.type == TransactionType.OPERATING_EXPENSE ||
                        it.transaction.type == TransactionType.LOSS
                }.sumOf { it.transaction.totalAmount }
                val putBack = txs.filter { it.transaction.type == TransactionType.PUT_BACK }.sumOf { it.transaction.totalAmount }

                sb.appendLine(csvRow("BANK STATEMENT SUMMARY", "AMOUNT ($sym)"))
                sb.appendLine(csvRow("Settled Cash Inflows", num2(inflows)))
                sb.appendLine(csvRow("Pending / Overdue Receivables", num2(pending)))
                sb.appendLine(csvRow("Operational Outflows & Restocks", num2(outflows)))
                sb.appendLine(csvRow("Capital Reinvested (Put Back)", num2(putBack)))
                sb.appendLine(csvRow("Net Liquid Position", num2(inflows - outflows)))
                sb.appendLine()
            }
            ExportPurpose.AML -> {
                val flaggedCount = txs.count { it.transaction.isAmlFlagged }
                sb.appendLine(csvRow("AML COMPLIANCE SUMMARY", "VALUE"))
                sb.appendLine(csvRow("Configured AML Review Threshold", "$sym${num2(input.owner.amlReviewThreshold)}"))
                sb.appendLine(csvRow("Total Audited Transactions", txs.size.toString()))
                sb.appendLine(csvRow("Flagged Transactions", flaggedCount.toString()))
                PaymentMethod.entries.forEach { method ->
                    val sum = txs.filter { it.transaction.paymentMethod == method }.sumOf { it.transaction.totalAmount }
                    sb.appendLine(csvRow("Payment Rail - ${method.label}", num2(sum)))
                }
                sb.appendLine()
            }
            ExportPurpose.RECORD -> {
                sb.appendLine(csvRow("CATALOG SUPPLY & VALUATION", "SKU", "TYPE", "STOCK", "UNIT COST", "UNIT PRICE", "STOCK VALUE"))
                input.catalog.forEach { item ->
                    sb.appendLine(
                        csvRow(
                            item.name,
                            item.sku,
                            item.type.label,
                            if (item.type == CatalogItemType.GOODS) formatQty(item.currentStock) else "Service",
                            num2(item.unitCost),
                            num2(item.unitPrice),
                            if (item.type == CatalogItemType.GOODS) num2(item.currentStock * item.unitCost) else "0.00"
                        )
                    )
                }
                sb.appendLine()
            }
        }

        val clientMap = input.clients.associateBy { it.id }
        sb.appendLine(
            csvRow(
                "DateTime",
                "Reference",
                "Type",
                "Client / Counterparty",
                "Client Tax ID",
                "Client KYC",
                "Payment Rail",
                "Status",
                "Subtotal",
                "Discount",
                "Tax",
                "Total",
                "Cost Basis",
                "Profit Impact",
                "AML Flagged",
                "AML Reason",
                "Source of Funds",
                "Line Items",
                "Notes"
            )
        )
        txs.forEach { pair ->
            val t = pair.transaction
            val client = t.clientId?.let { clientMap[it] }
            val itemsSummary = pair.items.joinToString(" | ") {
                "${it.itemNameSnapshot} x${formatQty(it.quantity)} @ ${num2(it.unitPrice)}"
            }
            sb.appendLine(
                csvRow(
                    formatDateTime(t.timestamp),
                    t.referenceCode,
                    t.type.label,
                    t.clientNameSnapshot,
                    client?.taxId.orEmpty(),
                    client?.kycStatus?.label ?: "N/A",
                    t.paymentMethod.label,
                    t.status.label,
                    num2(t.subtotal),
                    num2(t.discountAmount),
                    num2(t.taxAmount),
                    num2(t.totalAmount),
                    num2(t.costBasis),
                    num2(t.netProfitImpact),
                    if (t.isAmlFlagged) "YES" else "NO",
                    t.amlFlagReason,
                    t.sourceOfFundsNote,
                    itemsSummary,
                    t.notes
                )
            )
        }

        outputStream.bufferedWriter(Charsets.UTF_8).use { writer ->
            writer.write(sb.toString())
        }
    }

    fun writePdf(input: ExportInput, outputStream: OutputStream) {
        val pdf = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 38f
        val contentWidth = pageWidth - margin * 2

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 36, 43)
            textSize = 18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(83, 94, 107)
            textSize = 10f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 36, 43)
            textSize = 11.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(35, 42, 50)
            textSize = 9f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val monoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(35, 42, 50)
            textSize = 8.5f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(197, 204, 213)
            strokeWidth = 1f
        }
        val headerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(227, 231, 236)
        }
        val yellowAlertPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(255, 242, 194)
        }
        val yellowBarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(245, 180, 0)
        }

        var pageNumber = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas: Canvas = page.canvas
        var y = margin

        fun startNextPage() {
            pdf.finishPage(page)
            pageNumber++
            page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            canvas = page.canvas
            y = margin
            canvas.drawText(
                "${input.purpose.title} — Page $pageNumber",
                margin,
                y,
                subtitlePaint
            )
            y += 18f
            canvas.drawLine(margin, y, pageWidth - margin, y, borderPaint)
            y += 16f
        }

        fun ensureSpace(needed: Float) {
            if (y + needed > pageHeight - margin - 20f) {
                startNextPage()
            }
        }

        // Document Masthead
        canvas.drawRect(margin, y, pageWidth - margin, y + 66f, headerBgPaint)
        canvas.drawRect(margin, y, margin + 6f, y + 66f, yellowBarPaint)
        canvas.drawText(input.purpose.title.uppercase(Locale.US), margin + 16f, y + 22f, titlePaint)
        val bizDisplay = input.owner.businessName.ifBlank {
            input.owner.ownerName.ifBlank { "SilverLedger Business Entity" }
        }
        canvas.drawText(
            "$bizDisplay  |  Period: ${input.periodLabel}  |  Generated: ${formatDateShort(System.currentTimeMillis())}",
            margin + 16f,
            y + 39f,
            subtitlePaint
        )
        canvas.drawText(
            "Tax ID: ${input.owner.taxId.ifBlank { "Not Specified" }}   •   Bank: ${input.owner.bankName.ifBlank { "Not Specified" }} ${input.owner.bankAccountNumber}",
            margin + 16f,
            y + 54f,
            subtitlePaint
        )
        y += 84f

        val sym = input.owner.currencySymbol
        val txs = input.transactions.sortedBy { it.transaction.timestamp }
        val sales = txs.filter { it.transaction.type == TransactionType.SALE_INCOME }
        val putBacks = txs.filter { it.transaction.type == TransactionType.PUT_BACK }
        val losses = txs.filter { it.transaction.type == TransactionType.LOSS }
        val expenses = txs.filter { it.transaction.type == TransactionType.OPERATING_EXPENSE }
        val restocks = txs.filter { it.transaction.type == TransactionType.SUPPLY_RESTOCK }

        val grossRevenue = sales.sumOf { it.transaction.subtotal - it.transaction.discountAmount }
        val taxCollected = sales.sumOf { it.transaction.taxAmount }
        val netProfit = txs.sumOf { it.transaction.netProfitImpact }
        val totalPutBack = putBacks.sumOf { it.transaction.totalAmount }
        val totalLoss = losses.sumOf { it.transaction.totalAmount }
        val totalSpend = expenses.sumOf { it.transaction.totalAmount } + restocks.sumOf { it.transaction.totalAmount }

        // Executive Summary Grid
        canvas.drawText("1. EXECUTIVE FINANCIAL SUMMARY", margin, y, sectionPaint)
        y += 14f
        val summaryRows = listOf(
            "Gross Sales Revenue" to formatMoney(grossRevenue, sym),
            "Net Profit Impact" to formatMoney(netProfit, sym, includeSign = true),
            "Capital Put Back (Reinvested)" to formatMoney(totalPutBack, sym),
            "Recorded Losses & Write-Offs" to formatMoney(totalLoss, sym),
            "Operating Expenses & Restocks" to formatMoney(totalSpend, sym),
            "Tax Collected (${input.owner.currencyCode})" to formatMoney(taxCollected, sym)
        )
        summaryRows.forEach { (label, value) ->
            ensureSpace(16f)
            canvas.drawText(label, margin + 8f, y, bodyPaint)
            canvas.drawText(value, margin + 260f, y, monoPaint)
            y += 14f
        }
        y += 10f
        canvas.drawLine(margin, y, pageWidth - margin, y, borderPaint)
        y += 18f

        // Purpose-specific section
        when (input.purpose) {
            ExportPurpose.AML -> {
                ensureSpace(64f)
                canvas.drawText("2. AML SOURCE-OF-FUNDS & KYC VERIFICATION AUDIT", margin, y, sectionPaint)
                y += 16f
                val flagged = txs.filter { it.transaction.isAmlFlagged }
                if (flagged.isNotEmpty()) {
                    canvas.drawRect(margin, y - 10f, pageWidth - margin, y + 12f, yellowAlertPaint)
                    canvas.drawText(
                        "ATTENTION: ${flagged.size} transaction(s) met or exceeded review rules (Threshold: ${formatMoney(input.owner.amlReviewThreshold, sym)})",
                        margin + 8f,
                        y + 4f,
                        sectionPaint
                    )
                    y += 22f
                }
                PaymentMethod.entries.forEach { rail ->
                    ensureSpace(15f)
                    val railSum = txs.filter { it.transaction.paymentMethod == rail }.sumOf { it.transaction.totalAmount }
                    val railCount = txs.count { it.transaction.paymentMethod == rail }
                    canvas.drawText("${rail.label} ($railCount tx)", margin + 8f, y, bodyPaint)
                    canvas.drawText(formatMoney(railSum, sym), margin + 260f, y, monoPaint)
                    y += 14f
                }
                y += 8f
                val verifiedKyc = input.clients.count { it.kycStatus == KycStatus.VERIFIED }
                val pendingKyc = input.clients.count { it.kycStatus == KycStatus.PENDING }
                val flaggedKyc = input.clients.count { it.kycStatus == KycStatus.FLAGGED }
                ensureSpace(16f)
                canvas.drawText(
                    "Client Directory KYC: $verifiedKyc Verified  |  $pendingKyc Pending  |  $flaggedKyc Flagged",
                    margin + 8f,
                    y,
                    bodyPaint
                )
                y += 18f
            }
            ExportPurpose.BANK -> {
                ensureSpace(50f)
                canvas.drawText("2. MONTHLY CASHFLOW & MARGIN STABILITY", margin, y, sectionPaint)
                y += 16f
                val groupedByMonth = txs.groupBy { formatMonthBucket(it.transaction.timestamp) }
                if (groupedByMonth.isEmpty()) {
                    canvas.drawText("No transactions recorded in selected period.", margin + 8f, y, bodyPaint)
                    y += 16f
                } else {
                    groupedByMonth.forEach { (month, list) ->
                        ensureSpace(16f)
                        val mIn = list.filter { it.transaction.type == TransactionType.SALE_INCOME }.sumOf { it.transaction.totalAmount }
                        val mProfit = list.sumOf { it.transaction.netProfitImpact }
                        val mPutBack = list.filter { it.transaction.type == TransactionType.PUT_BACK }.sumOf { it.transaction.totalAmount }
                        canvas.drawText(
                            "$month  |  Inflow: ${formatMoney(mIn, sym)}  |  Profit: ${formatMoney(mProfit, sym, true)}  |  Put Back: ${formatMoney(mPutBack, sym)}",
                            margin + 8f,
                            y,
                            monoPaint
                        )
                        y += 14f
                    }
                }
                y += 10f
            }
            ExportPurpose.RECORD -> {
                ensureSpace(50f)
                canvas.drawText("2. SUPPLY & DEMAND INVENTORY SNAPSHOT (${input.catalog.size} ITEMS)", margin, y, sectionPaint)
                y += 16f
                input.catalog.take(25).forEach { item ->
                    ensureSpace(15f)
                    val stockInfo = if (item.type == CatalogItemType.GOODS) {
                        "Stock: ${formatQty(item.currentStock)} ${item.unitLabel}"
                    } else {
                        "Service"
                    }
                    canvas.drawText(
                        "${item.name.take(28)}  ($stockInfo)  Cost ${formatMoney(item.unitCost, sym)} / Price ${formatMoney(item.unitPrice, sym)}",
                        margin + 8f,
                        y,
                        monoPaint
                    )
                    y += 14f
                }
                y += 10f
            }
            ExportPurpose.TAX -> {
                ensureSpace(40f)
                canvas.drawText("2. TAX & DEDUCTION RECONCILIATION", margin, y, sectionPaint)
                y += 16f
                canvas.drawText(
                    "Owner / Entity Address: ${input.owner.address.ifBlank { "Not specified" }}",
                    margin + 8f,
                    y,
                    bodyPaint
                )
                y += 18f
            }
        }

        // Chronological Itemized Ledger
        ensureSpace(36f)
        canvas.drawLine(margin, y, pageWidth - margin, y, borderPaint)
        y += 16f
        canvas.drawText("3. ITEMIZED CHRONOLOGICAL LEDGER (${txs.size} ENTRIES)", margin, y, sectionPaint)
        y += 16f

        if (txs.isEmpty()) {
            canvas.drawText("No transactions matched the selected export criteria.", margin + 8f, y, bodyPaint)
            y += 16f
        } else {
            txs.forEach { pair ->
                val t = pair.transaction
                val blockHeight = if (t.isAmlFlagged || t.sourceOfFundsNote.isNotBlank()) 36f else 24f
                ensureSpace(blockHeight)
                if (t.isAmlFlagged) {
                    canvas.drawRect(margin, y - 9f, pageWidth - margin, y + blockHeight - 12f, yellowAlertPaint)
                }
                val line1 = "${formatIsoDate(t.timestamp)}  ${t.referenceCode.take(15)}  [${t.type.shortLabel}]  ${t.clientNameSnapshot.take(20)}"
                val line1Amount = "${formatMoney(t.totalAmount, sym)} (${t.paymentMethod.label})"
                canvas.drawText(line1, margin + 4f, y, monoPaint)
                canvas.drawText(line1Amount, pageWidth - margin - 145f, y, monoPaint)
                y += 11f

                val detailText = buildString {
                    append("Status: ${t.status.label} | Profit: ${formatMoney(t.netProfitImpact, sym, true)}")
                    if (t.isAmlFlagged) append(" | AML FLAG: ${t.amlFlagReason.take(45)}")
                    else if (t.sourceOfFundsNote.isNotBlank()) append(" | Source: ${t.sourceOfFundsNote.take(45)}")
                }
                canvas.drawText(detailText, margin + 10f, y, subtitlePaint)
                y += 14f
            }
        }

        // Signatory Footer
        ensureSpace(40f)
        y += 12f
        canvas.drawLine(margin, y, pageWidth - margin, y, borderPaint)
        y += 14f
        canvas.drawText(
            "Attestation: ${input.owner.signatoryNote.ifBlank { "Certified accurate from offline SilverLedger records." }}",
            margin,
            y,
            subtitlePaint
        )
        y += 12f
        canvas.drawText(
            "Signatory: ${input.owner.ownerName.ifBlank { "Authorized Owner" }}  •  Contact: ${input.owner.email.ifBlank { input.owner.phone }}",
            margin,
            y,
            subtitlePaint
        )

        pdf.finishPage(page)
        pdf.writeTo(outputStream)
        pdf.close()
    }

    private fun num2(value: Double): String = String.format(Locale.US, "%.2f", value)

    private fun csvRow(vararg cells: String): String {
        return cells.joinToString(",") { raw ->
            val escaped = raw.replace("\"", "\"\"")
            if (escaped.contains(',') || escaped.contains('"') || escaped.contains('\n') || escaped.contains('\r')) {
                "\"$escaped\""
            } else {
                escaped
            }
        }
    }
}
