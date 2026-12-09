package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.OwnerProfileEntity

@Composable
fun OwnerProfileView(
    owner: OwnerProfileEntity,
    onSave: (OwnerProfileEntity) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    var businessName by remember(owner) { mutableStateOf(owner.businessName) }
    var ownerName by remember(owner) { mutableStateOf(owner.ownerName) }
    var legalEntity by remember(owner) { mutableStateOf(owner.legalEntityType) }
    var taxId by remember(owner) { mutableStateOf(owner.taxId) }
    var address by remember(owner) { mutableStateOf(owner.address) }
    var phone by remember(owner) { mutableStateOf(owner.phone) }
    var email by remember(owner) { mutableStateOf(owner.email) }
    var bankName by remember(owner) { mutableStateOf(owner.bankName) }
    var bankAccount by remember(owner) { mutableStateOf(owner.bankAccountNumber) }
    var currencySymbol by remember(owner) { mutableStateOf(owner.currencySymbol) }
    var currencyCode by remember(owner) { mutableStateOf(owner.currencyCode) }
    var defaultTax by remember(owner) { mutableStateOf(owner.defaultTaxRatePercent.toString()) }
    var amlThreshold by remember(owner) { mutableStateOf(owner.amlReviewThreshold.toString()) }
    var signatoryNote by remember(owner) { mutableStateOf(owner.signatoryNote) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("owner_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Information on Me", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            "Used across Tax, Bank & AML PDF/CSV headers",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = businessName,
                    onValueChange = { businessName = it },
                    label = { Text("Business / Trade Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                OutlinedTextField(
                    value = ownerName,
                    onValueChange = { ownerName = it },
                    label = { Text("Owner / Authorized Signatory Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = legalEntity,
                        onValueChange = { legalEntity = it },
                        label = { Text("Entity Type") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = taxId,
                        onValueChange = { taxId = it },
                        label = { Text("Tax ID / EIN") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = bankName,
                        onValueChange = { bankName = it },
                        label = { Text("Bank Name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = bankAccount,
                        onValueChange = { bankAccount = it },
                        label = { Text("Account / IBAN") },
                        singleLine = true,
                        modifier = Modifier.weight(1.2f)
                    )
                }
            }
            item {
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Business Address") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Phone") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = currencySymbol,
                        onValueChange = { currencySymbol = it.take(4) },
                        label = { Text("Symbol ($/Rp/€)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = currencyCode,
                        onValueChange = { currencyCode = it.uppercase().take(5) },
                        label = { Text("Currency Code") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = defaultTax,
                        onValueChange = { defaultTax = it },
                        label = { Text("Default Tax %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = amlThreshold,
                        onValueChange = { amlThreshold = it },
                        label = { Text("AML Flag Limit") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1.2f)
                    )
                }
            }
            item {
                OutlinedTextField(
                    value = signatoryNote,
                    onValueChange = { signatoryNote = it },
                    label = { Text("PDF Statement Attestation / Footer") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                Spacer(Modifier.height(6.dp))
                Button(
                    onClick = {
                        onSave(
                            owner.copy(
                                businessName = businessName.trim(),
                                ownerName = ownerName.trim(),
                                legalEntityType = legalEntity.trim(),
                                taxId = taxId.trim(),
                                address = address.trim(),
                                phone = phone.trim(),
                                email = email.trim(),
                                bankName = bankName.trim(),
                                bankAccountNumber = bankAccount.trim(),
                                currencySymbol = currencySymbol.trim().ifBlank { "$" },
                                currencyCode = currencyCode.trim().ifBlank { "USD" },
                                defaultTaxRatePercent = defaultTax.toDoubleOrNull() ?: 0.0,
                                amlReviewThreshold = amlThreshold.toDoubleOrNull() ?: 10000.0,
                                signatoryNote = signatoryNote.trim()
                            )
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("save_owner_profile_btn")
                ) {
                    Icon(Icons.Default.Save, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Save Owner Profile")
                }
            }
        }
    }
}
