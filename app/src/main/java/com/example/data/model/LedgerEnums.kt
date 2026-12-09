package com.example.data.model

enum class CatalogItemType(val label: String) {
    SERVICE("Service"),
    GOODS("Physical Goods")
}

enum class TransactionType(val label: String, val shortLabel: String) {
    SALE_INCOME("Sale / Invoice", "Sale"),
    PUT_BACK("Put Back (Reinvest)", "Put Back"),
    LOSS("Loss / Write-Off", "Loss"),
    SUPPLY_RESTOCK("Supply Restock", "Restock"),
    OPERATING_EXPENSE("Operating Expense", "Expense")
}

enum class PaymentMethod(val label: String) {
    CASH("Cash"),
    BANK_TRANSFER("Bank Transfer"),
    CARD("Card / Terminal"),
    EWALLET("Digital Wallet")
}

enum class PaymentStatus(val label: String) {
    PAID("Settled / Paid"),
    PENDING("Pending"),
    OVERDUE("Overdue")
}

enum class ClientCategory(val label: String) {
    INDIVIDUAL("Individual"),
    CORPORATE("Corporate / Entity")
}

enum class KycStatus(val label: String) {
    VERIFIED("KYC Verified"),
    PENDING("Pending Review"),
    FLAGGED("AML Flagged")
}

enum class TimePeriod(val label: String, val days: Int?) {
    DAY_7("7D", 7),
    DAY_30("30D", 30),
    DAY_90("90D", 90),
    YEAR_1("1Y", 365),
    ALL("ALL", null)
}

enum class ExportPurpose(
    val title: String,
    val subtitle: String,
    val fileSlug: String
) {
    TAX(
        title = "Tax Filing Report",
        subtitle = "Gross income, deductible expenses, losses, reinvested capital & tax collected",
        fileSlug = "tax_report"
    ),
    BANK(
        title = "Bank & Credit Statement",
        subtitle = "Cashflow stability, margins, net liquidity & owner bank verification",
        fileSlug = "bank_statement"
    ),
    RECORD(
        title = "Full Accounting Record",
        subtitle = "Complete itemized ledger, client attributions & inventory valuation",
        fileSlug = "full_record"
    ),
    AML(
        title = "AML Compliance Dossier",
        subtitle = "Source-of-funds audit trail, client KYC status & flagged high-value cashflows",
        fileSlug = "aml_compliance_dossier"
    )
}

enum class ExportFormat(val extension: String, val mimeType: String) {
    PDF("pdf", "application/pdf"),
    CSV("csv", "text/csv")
}
