package com.example.data.backup

import com.squareup.moshi.Moshi
import com.squareup.moshi.Types

object SingleFileBackupCodec {
    private val moshi: Moshi = Moshi.Builder().build()

    private val bundleAdapter = moshi.adapter(SilverLedgerBackupBundle::class.java).indent("  ")
    private val lineItemListType = Types.newParameterizedType(List::class.java, TemplateLineItemDto::class.java)
    private val lineItemListAdapter = moshi.adapter<List<TemplateLineItemDto>>(lineItemListType)

    fun encodeBundle(bundle: SilverLedgerBackupBundle): String {
        return bundleAdapter.toJson(bundle)
    }

    fun decodeAndPreview(jsonString: String): Result<BackupPreview> = runCatching {
        val trimmed = jsonString.trim()
        require(trimmed.isNotEmpty()) { "Backup file is empty." }
        val bundle = bundleAdapter.fromJson(trimmed)
            ?: throw IllegalArgumentException("Could not parse SilverLedger JSON backup.")
        require(bundle.appIdentifier == "SilverLedgerPOS") {
            "Unrecognized backup format (${bundle.appIdentifier}). Expected SilverLedgerPOS single-file backup."
        }
        require(bundle.schemaVersion <= 1) {
            "Backup schema version ${bundle.schemaVersion} is newer than this app supports."
        }
        val bizName = bundle.ownerProfile?.businessName?.ifBlank {
            bundle.ownerProfile.ownerName.ifBlank { "Unnamed Business" }
        } ?: "Unnamed Business"

        BackupPreview(
            bundle = bundle,
            businessName = bizName,
            exportedAt = bundle.exportedAt,
            clientCount = bundle.clients.size,
            catalogCount = bundle.catalogItems.size,
            formTemplateCount = bundle.formTemplates.size,
            transactionCount = bundle.transactions.size
        )
    }

    fun encodeTemplateLineItems(items: List<TemplateLineItemDto>): String {
        return lineItemListAdapter.toJson(items)
    }

    fun decodeTemplateLineItems(json: String): List<TemplateLineItemDto> {
        return runCatching {
            if (json.isBlank()) emptyList()
            else lineItemListAdapter.fromJson(json).orEmpty()
        }.getOrDefault(emptyList())
    }
}
