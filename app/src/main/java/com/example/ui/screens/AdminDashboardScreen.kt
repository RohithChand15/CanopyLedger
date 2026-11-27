package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.CameraEnhance
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Forest
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.ExpensePurposeCategory
import com.example.data.PayeeCategory
import com.example.data.PlantationStatus
import com.example.ui.CanopyDashboardData
import com.example.ui.components.AuditRuleNoticeCard
import com.example.ui.components.LiveTransparencyBanner
import com.example.ui.components.PhotoEvidencePickerField
import com.example.ui.components.QrScannerDialog
import com.example.ui.theme.LedgerTextStyles
import com.example.ui.theme.VerifiedEmerald
import com.example.ui.theme.VerifiedEmeraldBg
import com.example.util.Formatters

private enum class AdminSection(val label: String) {
    NEW_DRIVE("New Drive"),
    QR_EXPENSE("QR Expense"),
    PLANTED_PROOF("Planted Proof"),
    ACCESS("Field Admins")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminDashboardScreen(
    data: CanopyDashboardData,
    currentUserId: String,
    defaultAdminName: String,
    isSubmitting: Boolean,
    onCreatePlantationDrive: (
        adminName: String,
        driveTitle: String,
        speciesName: String,
        siteLocation: String,
        saplingsCount: Long,
        saplingPhotoData: String,
        onSuccess: () -> Unit
    ) -> Unit,
    onRecordQrExpense: (
        adminName: String,
        plantationId: String,
        driveTitle: String,
        amountRupees: Long,
        availableBalanceRupees: Long,
        purposeCategory: ExpensePurposeCategory,
        purposeDescription: String,
        vendorName: String,
        payeeCategory: PayeeCategory,
        qrPayload: String,
        billNumber: String,
        receiptPhotoData: String,
        onSuccess: () -> Unit
    ) -> Unit,
    onMarkPlantedAndVerified: (
        plantationId: String,
        treesPlantedCount: Long,
        plantedPhotoData: String,
        onSuccess: () -> Unit
    ) -> Unit,
    onGrantFieldAdmin: (targetUid: String, label: String, onSuccess: () -> Unit) -> Unit,
    onShowMessage: (String) -> Unit
) {
    var activeSection by remember { mutableStateOf(AdminSection.NEW_DRIVE) }
    val clipboard = LocalClipboardManager.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(
                modifier = Modifier.widthIn(max = 720.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                LiveTransparencyBanner(summary = data.summary)

                if (!data.isAdmin) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Verified Field Admin Access Required",
                                    style = MaterialTheme.typography.titleLarge
                                )
                            }
                            Text(
                                text = "Only authorized forestry officers can create plantation batches, log QR-verified vendor expenses, and publish planting photo proof. Your account is currently in Donor / Company audit mode.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Your User UID", style = MaterialTheme.typography.labelSmall)
                                        Text(currentUserId, style = LedgerTextStyles.MonoCode)
                                    }
                                    TextButton(
                                        onClick = {
                                            clipboard.setText(AnnotatedString(currentUserId))
                                            onShowMessage("User UID copied to clipboard.")
                                        }
                                    ) {
                                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Copy")
                                    }
                                }
                            }
                        }
                    }
                } else {
                    AuditRuleNoticeCard(
                        title = "Field Officer Compliance Active",
                        body = "All expenses require a scanned institutional QR code, non-personal payee category, purpose, bill #, and receipt photo, capped at Available Balance (${Formatters.rupees(data.summary.availableBalanceRupees)})."
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AdminSection.entries.forEach { sec ->
                            FilterChip(
                                selected = activeSection == sec,
                                onClick = { activeSection = sec },
                                label = { Text(sec.label) }
                            )
                        }
                    }

                    when (activeSection) {
                        AdminSection.NEW_DRIVE -> NewPlantationDriveForm(
                            defaultAdminName = defaultAdminName,
                            isSubmitting = isSubmitting,
                            onSubmit = onCreatePlantationDrive,
                            onError = onShowMessage
                        )
                        AdminSection.QR_EXPENSE -> RecordQrExpenseForm(
                            data = data,
                            defaultAdminName = defaultAdminName,
                            isSubmitting = isSubmitting,
                            onSubmit = onRecordQrExpense,
                            onError = onShowMessage
                        )
                        AdminSection.PLANTED_PROOF -> PublishPlantedProofForm(
                            data = data,
                            isSubmitting = isSubmitting,
                            onSubmit = onMarkPlantedAndVerified,
                            onError = onShowMessage
                        )
                        AdminSection.ACCESS -> GrantAdminForm(
                            isSubmitting = isSubmitting,
                            onSubmit = onGrantFieldAdmin
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NewPlantationDriveForm(
    defaultAdminName: String,
    isSubmitting: Boolean,
    onSubmit: (String, String, String, String, Long, String, () -> Unit) -> Unit,
    onError: (String) -> Unit
) {
    var adminName by remember { mutableStateOf(defaultAdminName) }
    var driveTitle by remember { mutableStateOf("") }
    var speciesName by remember { mutableStateOf("") }
    var siteLocation by remember { mutableStateOf("") }
    var saplingsInput by remember { mutableStateOf("100") }
    var saplingPhotoData by remember { mutableStateOf<String?>(null) }
    var localError by remember { mutableStateOf<String?>(null) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Outlined.Forest, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("1. Create Plantation Batch & Sapling Proof", style = MaterialTheme.typography.titleLarge)
            }

            OutlinedTextField(
                value = adminName,
                onValueChange = { adminName = it },
                label = { Text("Field Officer Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = driveTitle,
                onValueChange = { driveTitle = it },
                label = { Text("Plantation Drive Title") },
                placeholder = { Text("e.g., Aravalli Native Ridge Plot B") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_drive_title_input")
            )
            OutlinedTextField(
                value = speciesName,
                onValueChange = { speciesName = it },
                label = { Text("Tree Species") },
                placeholder = { Text("e.g., Neem, Banyan & Pongamia") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = siteLocation,
                onValueChange = { siteLocation = it },
                label = { Text("Watershed / Site Location") },
                placeholder = { Text("e.g., Sector 4, Kaveri Basin") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = saplingsInput,
                onValueChange = { if (it.all { c -> c.isDigit() } && it.length <= 6) saplingsInput = it },
                label = { Text("Saplings Purchased Count") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            PhotoEvidencePickerField(
                label = "Sapling Nursery Purchase Photo (Mandatory)",
                selectedPhotoData = saplingPhotoData,
                sampleDrawableKey = "img_sapling_nursery",
                sampleLabel = "Nursery Field Sample",
                onPhotoSelected = { saplingPhotoData = it },
                onError = onError
            )

            if (localError != null) {
                Text(localError!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }

            Button(
                onClick = {
                    localError = null
                    val count = saplingsInput.toLongOrNull() ?: 0L
                    when {
                        adminName.trim().length < 2 -> localError = "Enter field officer name."
                        driveTitle.trim().length < 3 -> localError = "Enter a drive title (3+ chars)."
                        speciesName.trim().length < 2 -> localError = "Enter tree species."
                        siteLocation.trim().length < 3 -> localError = "Enter site location."
                        count < 1L -> localError = "Enter at least 1 sapling."
                        saplingPhotoData.isNullOrBlank() -> localError = "Attach sapling purchase photo proof."
                        else -> onSubmit(
                            adminName.trim(),
                            driveTitle.trim(),
                            speciesName.trim(),
                            siteLocation.trim(),
                            count,
                            saplingPhotoData!!
                        ) {
                            driveTitle = ""
                            speciesName = ""
                            siteLocation = ""
                            saplingPhotoData = null
                        }
                    }
                },
                enabled = !isSubmitting,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("create_plantation_drive_button")
            ) {
                Text(if (isSubmitting) "Creating Drive..." else "Register Sapling Batch")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecordQrExpenseForm(
    data: CanopyDashboardData,
    defaultAdminName: String,
    isSubmitting: Boolean,
    onSubmit: (
        String, String, String, Long, Long, ExpensePurposeCategory, String,
        String, PayeeCategory, String, String, String, () -> Unit
    ) -> Unit,
    onError: (String) -> Unit
) {
    var showQrScanner by remember { mutableStateOf(false) }
    var selectedPlantationId by remember(data.plantations) {
        mutableStateOf(data.plantations.firstOrNull()?.id.orEmpty())
    }
    var amountInput by remember { mutableStateOf("") }
    var purposeCategory by remember { mutableStateOf(ExpensePurposeCategory.SAPLING_PURCHASE) }
    var purposeDescription by remember { mutableStateOf("") }
    var payeeCategory by remember { mutableStateOf(PayeeCategory.REGISTERED_NURSERY) }
    var vendorName by remember { mutableStateOf("") }
    var qrPayload by remember { mutableStateOf("") }
    var billNumber by remember { mutableStateOf("") }
    var receiptPhotoData by remember { mutableStateOf<String?>(null) }
    var localError by remember { mutableStateOf<String?>(null) }

    val selectedDrive = data.plantations.firstOrNull { it.id == selectedPlantationId }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Outlined.QrCodeScanner, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("2. QR-Verified Expense Payment", style = MaterialTheme.typography.titleLarge)
            }

            if (data.plantations.isEmpty()) {
                Text(
                    text = "Create a Plantation Drive first in 'New Drive' so every rupee spent is linked to a verifiable plantation batch.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text("Link to Plantation Batch", style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    data.plantations.forEach { drive ->
                        FilterChip(
                            selected = selectedPlantationId == drive.id,
                            onClick = { selectedPlantationId = drive.id },
                            label = { Text(drive.driveTitle) }
                        )
                    }
                }

                // Mandatory QR Scanner Gate
                OutlinedButton(
                    onClick = { showQrScanner = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("open_qr_scanner_button")
                ) {
                    Icon(Icons.Outlined.QrCodeScanner, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (qrPayload.isBlank()) "Scan Merchant Payment QR (Required)" else "Re-Scan Merchant QR")
                }

                if (qrPayload.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = VerifiedEmeraldBg
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Outlined.Verified, contentDescription = null, tint = VerifiedEmerald)
                            Column {
                                Text("QR Verified", style = MaterialTheme.typography.titleSmall, color = VerifiedEmerald)
                                Text(qrPayload, style = LedgerTextStyles.MonoCode, maxLines = 2)
                            }
                        }
                    }
                }

                Text("Institutional Payee Category (No Personal Accounts)", style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PayeeCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = payeeCategory == cat,
                            onClick = { payeeCategory = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = vendorName,
                    onValueChange = { vendorName = it },
                    label = { Text("Registered Vendor / Nursery Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { if (it.all { c -> c.isDigit() } && it.length <= 9) amountInput = it },
                    label = { Text("Expense Amount (₹)") },
                    prefix = { Text("₹ ") },
                    supportingText = {
                        Text("Max available: ${Formatters.rupees(data.summary.availableBalanceRupees)}")
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("expense_amount_input")
                )

                Text("Expense Purpose Category", style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ExpensePurposeCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = purposeCategory == cat,
                            onClick = { purposeCategory = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = purposeDescription,
                    onValueChange = { purposeDescription = it },
                    label = { Text("Detailed Purpose Description") },
                    placeholder = { Text("e.g., 250 native Neem & Pongamia saplings + organic potting bags") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = billNumber,
                    onValueChange = { billNumber = it },
                    label = { Text("Invoice / Bill Reference Number") },
                    placeholder = { Text("e.g., INV-2026-409") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                PhotoEvidencePickerField(
                    label = "Bill / Receipt Photo Proof (Mandatory)",
                    selectedPhotoData = receiptPhotoData,
                    sampleDrawableKey = "img_sapling_nursery",
                    sampleLabel = "Verified Invoice Sample",
                    onPhotoSelected = { receiptPhotoData = it },
                    onError = onError
                )

                if (localError != null) {
                    Text(localError!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }

                Button(
                    onClick = {
                        localError = null
                        val amt = amountInput.toLongOrNull() ?: 0L
                        when {
                            selectedDrive == null -> localError = "Select a linked plantation batch."
                            qrPayload.isBlank() -> localError = "Scan and verify vendor QR code before payment."
                            vendorName.trim().length < 2 -> localError = "Enter registered vendor name."
                            amt < 1L -> localError = "Enter expense amount >= ₹1."
                            amt > data.summary.availableBalanceRupees ->
                                localError = "Insufficient balance (${Formatters.rupees(data.summary.availableBalanceRupees)} available)."
                            purposeDescription.trim().length < 5 ->
                                localError = "Enter detailed purpose (min 5 chars)."
                            billNumber.trim().length < 3 -> localError = "Enter bill / invoice number."
                            receiptPhotoData.isNullOrBlank() -> localError = "Attach bill / receipt photo proof."
                            else -> onSubmit(
                                defaultAdminName,
                                selectedDrive.id,
                                selectedDrive.driveTitle,
                                amt,
                                data.summary.availableBalanceRupees,
                                purposeCategory,
                                purposeDescription.trim(),
                                vendorName.trim(),
                                payeeCategory,
                                qrPayload,
                                billNumber.trim(),
                                receiptPhotoData!!
                            ) {
                                amountInput = ""
                                purposeDescription = ""
                                billNumber = ""
                                qrPayload = ""
                                receiptPhotoData = null
                            }
                        }
                    },
                    enabled = !isSubmitting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("submit_qr_expense_button")
                ) {
                    Text(if (isSubmitting) "Auditing & Recording..." else "Record QR-Verified Expense")
                }
            }
        }
    }

    if (showQrScanner) {
        QrScannerDialog(
            initialPayload = qrPayload,
            onDismiss = { showQrScanner = false },
            onQrVerified = { raw, result ->
                qrPayload = raw
                if (vendorName.isBlank() && !result.extractedVendorName.isNullOrBlank()) {
                    vendorName = result.extractedVendorName
                }
                showQrScanner = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PublishPlantedProofForm(
    data: CanopyDashboardData,
    isSubmitting: Boolean,
    onSubmit: (String, Long, String, () -> Unit) -> Unit,
    onError: (String) -> Unit
) {
    val pendingDrives = remember(data.plantations) {
        data.plantations.filter { it.resolvedStatus == PlantationStatus.SAPLINGS_PURCHASED }
    }
    var selectedDriveId by remember(pendingDrives) {
        mutableStateOf(pendingDrives.firstOrNull()?.id.orEmpty())
    }
    val selectedDrive = pendingDrives.firstOrNull { it.id == selectedDriveId }
    var plantedCountInput by remember(selectedDrive?.id) {
        mutableStateOf(selectedDrive?.saplingsCount?.toString() ?: "")
    }
    var plantedPhotoData by remember { mutableStateOf<String?>(null) }
    var localError by remember { mutableStateOf<String?>(null) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Outlined.CameraEnhance, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("3. Publish Planted Trees Photo Proof", style = MaterialTheme.typography.titleLarge)
            }

            if (pendingDrives.isEmpty()) {
                Text(
                    text = "All registered sapling batches already have planted tree verification photos, or none have been created yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    pendingDrives.forEach { drive ->
                        FilterChip(
                            selected = selectedDriveId == drive.id,
                            onClick = { selectedDriveId = drive.id },
                            label = { Text(drive.driveTitle) }
                        )
                    }
                }

                OutlinedTextField(
                    value = plantedCountInput,
                    onValueChange = { if (it.all { c -> c.isDigit() } && it.length <= 6) plantedCountInput = it },
                    label = { Text("Verified Trees Planted Count") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                PhotoEvidencePickerField(
                    label = "Planted Trees Field Photo (Mandatory)",
                    selectedPhotoData = plantedPhotoData,
                    sampleDrawableKey = "img_planted_grove",
                    sampleLabel = "Planted Grove Field Sample",
                    onPhotoSelected = { plantedPhotoData = it },
                    onError = onError
                )

                if (localError != null) {
                    Text(localError!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }

                Button(
                    onClick = {
                        localError = null
                        val count = plantedCountInput.toLongOrNull() ?: 0L
                        when {
                            selectedDrive == null -> localError = "Select a plantation drive."
                            count < 1L -> localError = "Enter at least 1 planted tree."
                            plantedPhotoData.isNullOrBlank() -> localError = "Attach planted tree photo proof."
                            else -> onSubmit(selectedDrive.id, count, plantedPhotoData!!) {
                                plantedPhotoData = null
                            }
                        }
                    },
                    enabled = !isSubmitting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("publish_planted_proof_button")
                ) {
                    Text(if (isSubmitting) "Publishing Proof..." else "Mark Planted & Publish Proof")
                }
            }
        }
    }
}

@Composable
private fun GrantAdminForm(
    isSubmitting: Boolean,
    onSubmit: (String, String, () -> Unit) -> Unit
) {
    var targetUid by remember { mutableStateOf("") }
    var officerLabel by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Outlined.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Authorize Field Officer", style = MaterialTheme.typography.titleLarge)
            }
            Text(
                text = "Grant field admin privileges to an additional forestry officer using their Firebase UID.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = targetUid,
                onValueChange = { targetUid = it },
                label = { Text("Officer Firebase UID") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = officerLabel,
                onValueChange = { officerLabel = it },
                label = { Text("Officer Role / Region Label") },
                placeholder = { Text("e.g., Western Ghats Regional Lead") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (localError != null) {
                Text(localError!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            Button(
                onClick = {
                    localError = null
                    when {
                        targetUid.trim().isBlank() -> localError = "Enter valid UID."
                        officerLabel.trim().length < 2 -> localError = "Enter officer label."
                        else -> onSubmit(targetUid.trim(), officerLabel.trim()) {
                            targetUid = ""
                            officerLabel = ""
                        }
                    }
                },
                enabled = !isSubmitting,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Outlined.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Grant Field Admin Role")
            }
        }
    }
}
