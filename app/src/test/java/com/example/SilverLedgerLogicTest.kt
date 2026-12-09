package com.example

import com.example.data.backup.CatalogItemDto
import com.example.data.backup.ClientDto
import com.example.data.backup.CashierFormTemplateDto
import com.example.data.backup.OwnerProfileDto
import com.example.data.backup.SilverLedgerBackupBundle
import com.example.data.backup.SingleFileBackupCodec
import com.example.data.backup.TemplateLineItemDto
import com.example.data.backup.TransactionDto
import com.example.data.backup.TransactionLineItemDto
import com.example.data.backup.toEntity
import com.example.data.local.TransactionWithItems
import com.example.data.model.CatalogItemType
import com.example.data.model.ExportPurpose
import com.example.data.model.KycStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.model.TransactionType
import com.example.export.DocumentExportEngine
import com.example.export.ExportInput
import com.example.util.formatMoney
import com.example.util.formatQty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class SilverLedgerLogicTest {

    @Test
    fun `single-file json backup round-trip preserves forms, clients, catalog, and transactions`() {
        val templateLines = SingleFileBackupCodec.encodeTemplateLineItems(
            listOf(
                TemplateLineItemDto(
                    catalogItemId = 10L,
                    itemName = "Advisory Retainer",
                    itemType = CatalogItemType.SERVICE.name,
                    quantity = 2.0,
                    unitCost = 50.0,
                    unitPrice = 300.0
                )
            )
        )
        val bundle = SilverLedgerBackupBundle(
            ownerProfile = OwnerProfileDto(
                businessName = "Silver Studio",
                ownerName = "Andi",
                taxId = "TAX-001",
                amlReviewThreshold = 5000.0
            ),
            clients = listOf(
                ClientDto(id = 1L, name = "Acme Corp", kycStatus = KycStatus.VERIFIED.name)
            ),
            catalogItems = listOf(
                CatalogItemDto(id = 10L, name = "Advisory Retainer", unitCost = 50.0, unitPrice = 300.0)
            ),
            formTemplates = listOf(
                CashierFormTemplateDto(
                    id = 5L,
                    title = "Monthly Retainer",
                    badgeLabel = "RET",
                    autoPutBackPercent = 25.0,
                    lineItemsJson = templateLines
                )
            ),
            transactions = listOf(
                TransactionDto(
                    id = 99L,
                    referenceCode = "INV-261208-101",
                    timestamp = 1796786740000L,
                    type = TransactionType.SALE_INCOME.name,
                    clientId = 1L,
                    clientNameSnapshot = "Acme Corp",
                    paymentMethod = PaymentMethod.BANK_TRANSFER.name,
                    status = PaymentStatus.PAID.name,
                    subtotal = 600.0,
                    totalAmount = 600.0,
                    costBasis = 100.0,
                    netProfitImpact = 500.0,
                    items = listOf(
                        TransactionLineItemDto(
                            id = 1L,
                            transactionId = 99L,
                            catalogItemId = 10L,
                            itemNameSnapshot = "Advisory Retainer",
                            quantity = 2.0,
                            unitCost = 50.0,
                            unitPrice = 300.0
                        )
                    )
                )
            )
        )

        val encoded = SingleFileBackupCodec.encodeBundle(bundle)
        val preview = SingleFileBackupCodec.decodeAndPreview(encoded).getOrThrow()

        assertEquals("Silver Studio", preview.businessName)
        assertEquals(1, preview.clientCount)
        assertEquals(1, preview.catalogCount)
        assertEquals(1, preview.formTemplateCount)
        assertEquals(1, preview.transactionCount)

        val decodedLines = SingleFileBackupCodec.decodeTemplateLineItems(
            preview.bundle.formTemplates.first().lineItemsJson
        )
        assertEquals(1, decodedLines.size)
        assertEquals("Advisory Retainer", decodedLines.first().itemName)
    }

    @Test
    fun `csv export writes tax and aml compliance headers and rows`() {
        val owner = OwnerProfileDto(
            businessName = "Silver Studio",
            taxId = "NPWP-77",
            currencySymbol = "$",
            currencyCode = "USD",
            amlReviewThreshold = 2000.0
        ).toEntity()
        val client = ClientDto(
            id = 1L,
            name = "Global Trading",
            taxId = "GT-88",
            kycStatus = KycStatus.VERIFIED.name
        ).toEntity()

        val txEntity = com.example.data.local.TransactionEntity(
            id = 1L,
            referenceCode = "INV-001",
            timestamp = 1796786740000L,
            type = TransactionType.SALE_INCOME,
            clientId = 1L,
            clientNameSnapshot = "Global Trading",
            paymentMethod = PaymentMethod.CASH,
            status = PaymentStatus.PAID,
            subtotal = 2500.0,
            taxAmount = 250.0,
            discountAmount = 0.0,
            totalAmount = 2750.0,
            costBasis = 500.0,
            netProfitImpact = 2000.0,
            sourceOfFundsNote = "Cash settlement invoice #1",
            isAmlFlagged = true,
            amlFlagReason = "Exceeds threshold"
        )
        val line = com.example.data.local.TransactionLineItemEntity(
            id = 1L,
            transactionId = 1L,
            itemNameSnapshot = "Consulting",
            quantity = 1.0,
            unitCost = 500.0,
            unitPrice = 2500.0
        )

        val amlOut = ByteArrayOutputStream()
        DocumentExportEngine.writeCsv(
            ExportInput(
                purpose = ExportPurpose.AML,
                owner = owner,
                clients = listOf(client),
                catalog = emptyList(),
                transactions = listOf(TransactionWithItems(txEntity, listOf(line))),
                periodLabel = "All"
            ),
            amlOut
        )
        val amlCsv = amlOut.toString(Charsets.UTF_8.name())
        assertTrue(amlCsv.contains("AML COMPLIANCE SUMMARY"))
        assertTrue(amlCsv.contains("INV-001"))
        assertTrue(amlCsv.contains("Exceeds threshold"))

        assertEquals("+$1,250.50", formatMoney(1250.5, "$", includeSign = true))
        assertEquals("5", formatQty(5.0))
    }
}
