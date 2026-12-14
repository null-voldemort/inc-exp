package com.example.ui.transactions

import com.example.ui.theme.cardBorder
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.core.media.ReceiptMediaHelper
import com.example.core.money.Money
import com.example.core.time.DhakaTime
import com.example.data.model.LedgerTransaction
import com.example.data.model.TransactionUpsertRequest
import com.example.data.repository.LedgerFilterMetadata
import com.example.ui.components.WebComboInput
import com.example.ui.components.webTextFieldColors
import com.example.ui.components.WebDatePickerField
import com.example.ui.components.WebDropdownField
import com.example.ui.components.WebOption
import com.example.domain.model.UserRole
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.MonoAmountStyle
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionDetailScreen(
    detailState: TransactionDetailUiState,
    userRole: UserRole,
    isOnline: Boolean,
    onBack: () -> Unit,
    onEdit: (String, TransactionUpsertRequest) -> Unit,
    onVerifyOrFlag: (String, String, String) -> Unit,
    onVoid: (String, String) -> Unit,
    onRestore: (String) -> Unit,
    metadata: LedgerFilterMetadata = LedgerFilterMetadata(),
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val financeColors = LocalFinanceColors.current

    var showEditDialog by remember { mutableStateOf(false) }
    var showFlagDialog by remember { mutableStateOf(false) }
    var showVoidDialog by remember { mutableStateOf(false) }

    LaunchedEffect(detailState.closedAfterVoid) {
        if (detailState.closedAfterVoid) onBack()
    }

    val tx = detailState.transaction

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(tx?.voucherNo ?: "Transaction") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("tx_detail_back")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { innerPadding ->
        if (detailState.loading && tx == null) {
            Column(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        if (tx == null) {
            Column(
                modifier = Modifier.fillMaxSize().padding(innerPadding).padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(detailState.error ?: "Transaction not found.")
            }
            return@Scaffold
        }

        val isIncome = tx.kind == "income"
        val isDeleted = !tx.deletedAt.isNullOrBlank()
        val canVoid = !isDeleted && (userRole.isAdmin || (userRole.canEdit && (tx.categoryGroup ?: "general") == "general"))

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (detailState.error != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        detailState.error,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
            if (detailState.message != null) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        detailState.message,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            if (tx.status == "flagged") {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Flag, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Column {
                            Text("Flagged for Verification", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onErrorContainer)
                            if (!tx.flagNote.isNullOrBlank()) {
                                Text(tx.flagNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                            }
                        }
                    }
                }
            }

            // Summary Header Card
            Card(
        elevation = CardDefaults.cardElevation(
            defaultElevation = 6.dp,
            pressedElevation = 2.dp,
            focusedElevation = 6.dp,
            hoveredElevation = 7.dp,
            draggedElevation = 8.dp,
            disabledElevation = 0.dp,
        ),border = cardBorder(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = (if (isIncome) "+" else "-") + Money.formatBDT(tx.amountPaisa),
                        style = MonoAmountStyle.copy(fontSize = MaterialTheme.typography.headlineLarge.fontSize),
                        color = if (isIncome) financeColors.income else financeColors.expense,
                    )
                    Text(
                        text = "${tx.head} · ${tx.subCategory}",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "Recorded by ${tx.createdByName.ifBlank { "System" }} • ${DhakaTime.formatStamp(tx.createdAt)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Fields Card
            Card(
        elevation = CardDefaults.cardElevation(
            defaultElevation = 6.dp,
            pressedElevation = 2.dp,
            focusedElevation = 6.dp,
            hoveredElevation = 7.dp,
            draggedElevation = 8.dp,
            disabledElevation = 0.dp,
        ),border = cardBorder(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DetailRow("Voucher No", tx.voucherNo)
                    DetailRow("Date", DhakaTime.formatShortDate(tx.txDate))
                    DetailRow("Department", tx.department.ifBlank { if (tx.departmentReview == true) "Pending Classification" else "—" })
                    DetailRow("Payment Method", tx.paymentMethod)
                    DetailRow("Counterparty", tx.counterparty)
                    DetailRow("Fund Source", tx.fundSourceName ?: tx.fundSourceId)
                    DetailRow("Reference #", tx.referenceNo.ifBlank { "—" })
                    DetailRow("Purpose / Remarks", tx.purpose.ifBlank { "—" })
                    if (!tx.notes.isNullOrBlank()) DetailRow("Notes", tx.notes)
                    DetailRow("Verification", "${tx.status}${tx.verifiedByName?.let { " ($it)" }.orEmpty()}")
                }
            }

            // Receipt Viewer
            if (!tx.receiptSha.isNullOrBlank()) {
                Card(
        elevation = CardDefaults.cardElevation(
            defaultElevation = 6.dp,
            pressedElevation = 2.dp,
            focusedElevation = 6.dp,
            hoveredElevation = 7.dp,
            draggedElevation = 8.dp,
            disabledElevation = 0.dp,
        ),border = cardBorder(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Voucher Attachment (${tx.receiptName ?: "Receipt"})", style = MaterialTheme.typography.titleSmall)
                        val bytes = detailState.receiptBytes
                        val mime = detailState.receiptMime.orEmpty()
                        if (detailState.receiptLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp))
                        } else if (bytes != null) {
                            if (mime.contains("pdf")) {
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            val file = ReceiptMediaHelper.saveStreamToCacheFile(
                                                context,
                                                "receipts",
                                                tx.receiptName ?: "${tx.voucherNo}.pdf",
                                                bytes,
                                            )
                                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                            val intent = Intent(Intent.ACTION_VIEW).apply {
                                                setDataAndType(uri, "application/pdf")
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            context.startActivity(Intent.createChooser(intent, "Open PDF"))
                                        }
                                    },
                                ) {
                                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Open PDF Voucher")
                                }
                            } else {
                                val bmp = remember(bytes) {
                                    android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                                }
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp,
                                        contentDescription = "Receipt image",
                                        contentScale = ContentScale.FillWidth,
                                        modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Edit History Diffs
            if (tx.editHistory.isNotEmpty()) {
                Card(
        elevation = CardDefaults.cardElevation(
            defaultElevation = 6.dp,
            pressedElevation = 2.dp,
            focusedElevation = 6.dp,
            hoveredElevation = 7.dp,
            draggedElevation = 8.dp,
            disabledElevation = 0.dp,
        ),border = cardBorder(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Edit History (${tx.editHistory.size})", style = MaterialTheme.typography.titleMedium)
                        }
                        tx.editHistory.forEach { entry ->
                            HorizontalDivider()
                            Text(
                                text = "${entry.byName} (${entry.byRole}) • ${DhakaTime.formatStamp(entry.at)}",
                                style = MaterialTheme.typography.labelMedium,
                            )
                            Text("Reason: ${entry.reason}", style = MaterialTheme.typography.bodySmall)
                            entry.amountDeltaPaisa?.let { delta ->
                                if (delta != 0L) {
                                    Text(
                                        text = "Amount Delta: ${Money.formatDeltaBDT(delta)}",
                                        style = MonoAmountStyle.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize),
                                        color = financeColors.warning,
                                    )
                                }
                            }
                            entry.changes.forEach { diff ->
                                Text(
                                    text = "• ${diff.field}: \"${diff.from}\" → \"${diff.to}\"",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            // Actions
            if (isOnline) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!isDeleted && userRole.canEdit) {
                        OutlinedButton(
                            onClick = { showEditDialog = true },
                            enabled = !detailState.actionBusy,
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("tx_detail_edit_button"),
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Edit Entry")
                        }
                    }

                    if (!isDeleted && userRole.isAdmin) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 4.dp,
            pressedElevation = 1.dp,
            disabledElevation = 0.dp,
        ),
                                onClick = { onVerifyOrFlag(tx.id, "verified", "") },
                                enabled = !detailState.actionBusy && tx.status != "verified",
                                modifier = Modifier.weight(1f).height(48.dp).testTag("tx_detail_verify_button"),
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Verify")
                            }
                            OutlinedButton(
                                onClick = { showFlagDialog = true },
                                enabled = !detailState.actionBusy,
                                modifier = Modifier.weight(1f).height(48.dp).testTag("tx_detail_flag_button"),
                            ) {
                                Icon(Icons.Rounded.Flag, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Flag")
                            }
                        }
                    }

                    if (canVoid) {
                        Button(
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 4.dp,
            pressedElevation = 1.dp,
            disabledElevation = 0.dp,
        ),
                            onClick = { showVoidDialog = true },
                            enabled = !detailState.actionBusy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError,
                            ),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("tx_detail_void_button"),
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Void Entry")
                        }
                    }

                    if (isDeleted && userRole.isAdmin) {
                        Button(
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 4.dp,
            pressedElevation = 1.dp,
            disabledElevation = 0.dp,
        ),
                            onClick = { onRestore(tx.id) },
                            enabled = !detailState.actionBusy,
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("tx_detail_restore_button"),
                        ) {
                            Icon(Icons.Rounded.RestoreFromTrash, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Restore From Bin")
                        }
                    }
                }
            }
        }
    }

    if (showEditDialog && tx != null) {
        EditTransactionDialog(
            tx = tx,
            isAdmin = userRole.isAdmin,
            metadata = metadata,
            onDismiss = { showEditDialog = false },
            onSubmit = { req ->
                showEditDialog = false
                onEdit(tx.id, req)
            },
        )
    }

    if (showFlagDialog && tx != null) {
        var note by remember { mutableStateOf(tx.flagNote.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showFlagDialog = false },
            title = { Text("Flag Entry for Review") },
            text = {
                OutlinedTextField(
            shape = MaterialTheme.shapes.medium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            ),
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Verification note") },
                    modifier = Modifier.fillMaxWidth().testTag("flag_note_input"),
                )
            },
            confirmButton = {
                Button(
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 4.dp,
            pressedElevation = 1.dp,
            disabledElevation = 0.dp,
        ),
                    onClick = {
                        showFlagDialog = false
                        onVerifyOrFlag(tx.id, "flagged", note)
                    },
                    modifier = Modifier.testTag("flag_confirm_button"),
                ) { Text("Flag") }
            },
            dismissButton = { TextButton(onClick = { showFlagDialog = false }) { Text("Cancel") } },
        )
    }

    if (showVoidDialog && tx != null) {
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showVoidDialog = false },
            title = { Text("Void ${tx.voucherNo}?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Voiding moves this entry to the Voided Bin and updates balances. Enter a reason (minimum 4 characters).",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedTextField(
            shape = MaterialTheme.shapes.medium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            ),
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Void reason") },
                        modifier = Modifier.fillMaxWidth().testTag("void_reason_input"),
                    )
                }
            },
            confirmButton = {
                Button(
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 4.dp,
            pressedElevation = 1.dp,
            disabledElevation = 0.dp,
        ),
                    onClick = {
                        showVoidDialog = false
                        onVoid(tx.id, reason)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("void_confirm_button"),
                ) { Text("Void Entry") }
            },
            dismissButton = { TextButton(onClick = { showVoidDialog = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
    }
}

@Composable
private fun EditTransactionDialog(
    tx: LedgerTransaction,
    isAdmin: Boolean,
    metadata: LedgerFilterMetadata,
    onDismiss: () -> Unit,
    onSubmit: (TransactionUpsertRequest) -> Unit,
) {
    var txDate by remember(tx.id) { mutableStateOf(tx.txDate) }
    var amountText by remember(tx.id) { mutableStateOf(Money.fromPaisa(tx.amountPaisa)) }
    var department by remember(tx.id) { mutableStateOf(tx.department) }
    var head by remember(tx.id) { mutableStateOf(tx.head) }
    var subCategory by remember(tx.id) { mutableStateOf(tx.subCategory) }
    var paymentMethod by remember(tx.id) { mutableStateOf(tx.paymentMethod) }
    var counterparty by remember(tx.id) { mutableStateOf(tx.counterparty) }
    var counterpartyPhone by remember(tx.id) { mutableStateOf(tx.counterpartyPhone.orEmpty()) }
    var purpose by remember(tx.id) { mutableStateOf(tx.purpose) }
    var notes by remember(tx.id) { mutableStateOf(tx.notes.orEmpty()) }
    var referenceNo by remember(tx.id) { mutableStateOf(tx.referenceNo) }
    var employeeId by remember(tx.id) { mutableStateOf(tx.employeeId.orEmpty()) }
    var reason by remember(tx.id) { mutableStateOf("") }

    val activeHeads = remember(metadata.heads) { metadata.heads.filter { it.active } }
    val departmentOptions = remember(metadata.departments, tx.department) {
        (metadata.departments.filter { it.active && it.division != "ict" }.map { it.name } + tx.department)
            .filter { it.isNotBlank() }.distinct().sorted()
            .map { WebOption(it, it) }
    }
    val headOptions = remember(activeHeads, tx.kind, tx.head) {
        (activeHeads.filter { it.kind == tx.kind }.map { it.name } + tx.head)
            .filter { it.isNotBlank() }.distinct().sorted()
    }
    val methodKinds = if (tx.kind == "income") setOf("income_method") else setOf("expense_method", "mobile_banking")
    val methodOptions = remember(activeHeads, methodKinds, tx.paymentMethod) {
        (activeHeads.filter { it.kind in methodKinds }.map { it.name } + tx.paymentMethod)
            .filter { it.isNotBlank() }.distinct().sorted()
    }
    val subCategoryOptions = remember(activeHeads, tx.kind, tx.subCategory, tx.categoryGroup) {
        val kind = if (tx.kind == "income") "income_category" else "category"
        val reserved = setOf("salary", "salary advance", "loan", "rent")
        val fromMasters = if (tx.kind == "income") listOf("General Income") else activeHeads
            .filter { it.kind == kind && it.name.trim().lowercase() !in reserved }
            .map { it.name }
        (fromMasters + tx.subCategory).filter { it.isNotBlank() }.distinct().sorted()
    }
    val payeeOptions = remember(metadata.employees, activeHeads, tx.counterparty) {
        (metadata.employees.map { it.name } + activeHeads
            .filter { it.kind in setOf("payee", "source", "bank", "income") }
            .map { it.name } + tx.counterparty)
            .filter { it.isNotBlank() }.distinct().sorted()
    }
    val employeeOptions = remember(metadata.employees, tx.employeeId) {
        val records = metadata.employees.filter { it.active || it.id == tx.employeeId }
        (listOf(WebOption("", "None / External Party")) + records.map {
            WebOption(it.id, it.name, listOf(it.code, it.branch).filter(String::isNotBlank).joinToString(" · "))
        }).distinctBy { it.value }
    }

    val parsedAmount = Money.toPaisa(amountText)
    val amountModified = parsedAmount != null && parsedAmount != tx.amountPaisa
    val valid = txDate.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) &&
        parsedAmount != null && parsedAmount > 0L && head.isNotBlank() && subCategory.isNotBlank() &&
        paymentMethod.isNotBlank() && counterparty.isNotBlank() && reason.trim().length in 3..300 &&
        (tx.kind != "expense" || department.isNotBlank())

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit ${tx.voucherNo}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).heightIn(max = 560.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (amountModified && !isAdmin) {
                    Surface(
                        color = LocalFinanceColors.current.warningContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            "Changing the amount alters balances and flags the entry in the audit log.",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(8.dp),
                        )
                    }
                }
                WebDatePickerField(value = txDate, onValueChange = { txDate = it }, label = "Transaction Date *", clearable = false)
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = Money.sanitizePositiveAmountInput(it) },
                    label = { Text("Amount (৳) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_amount_input"),
                    shape = MaterialTheme.shapes.medium,
                    colors = webTextFieldColors(),
                )
                if (tx.kind == "expense") {
                    WebDropdownField(
                        value = department,
                        options = departmentOptions,
                        onValueChange = { department = it },
                        placeholder = "Select department",
                        label = "Department *",
                    )
                }
                WebComboInput(
                    value = head,
                    onValueChange = { head = it },
                    options = headOptions,
                    placeholder = "Select a configured head / channel",
                    label = "Head / Channel *",
                    strict = true,
                )
                WebComboInput(
                    value = subCategory,
                    onValueChange = { subCategory = it },
                    options = subCategoryOptions,
                    placeholder = "Select category",
                    label = "Category *",
                    strict = true,
                )
                WebDropdownField(
                    value = employeeId,
                    options = employeeOptions,
                    onValueChange = { employeeId = it },
                    placeholder = "None / External Party",
                    label = "Link Employee (Optional)",
                    searchable = true,
                )
                WebComboInput(
                    value = counterparty,
                    onValueChange = { counterparty = it },
                    options = payeeOptions,
                    placeholder = if (tx.kind == "income") "Type or select who sent the money" else "Select a payee or vendor",
                    label = if (tx.kind == "income") "Received From *" else "Paid To / Where Spent *",
                    strict = tx.kind == "expense",
                )
                WebComboInput(
                    value = paymentMethod,
                    onValueChange = { paymentMethod = it },
                    options = methodOptions,
                    placeholder = "Select payment method",
                    label = if (tx.kind == "income") "How Received *" else "How Paid *",
                    strict = true,
                )
                OutlinedTextField(
                    value = referenceNo,
                    onValueChange = { referenceNo = it },
                    label = { Text("Slip / Cheque / Reference #") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    colors = webTextFieldColors(),
                )
                OutlinedTextField(
                    value = counterpartyPhone,
                    onValueChange = { counterpartyPhone = it },
                    label = { Text("Phone (Optional)") },
                    placeholder = { Text("01XXXXXXXXX") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    colors = webTextFieldColors(),
                )
                OutlinedTextField(
                    value = purpose,
                    onValueChange = { purpose = it },
                    label = { Text("Remarks / Purpose") },
                    singleLine = false,
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    colors = webTextFieldColors(),
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Additional Notes") },
                    singleLine = false,
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    colors = webTextFieldColors(),
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it.take(300) },
                    label = { Text("Edit reason (3–300 chars, required)") },
                    modifier = Modifier.fillMaxWidth().testTag("edit_reason_input"),
                    shape = MaterialTheme.shapes.medium,
                    colors = webTextFieldColors(),
                    supportingText = { Text("Explain why this transaction is being changed.") },
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = parsedAmount ?: return@Button
                    val selectedEmployee = metadata.employees.firstOrNull { it.id == employeeId }
                    onSubmit(
                        TransactionUpsertRequest(
                            kind = tx.kind,
                            txDate = txDate.trim(),
                            amountPaisa = amount,
                            department = if (tx.kind == "expense") department.trim() else tx.department,
                            head = head.trim(),
                            subCategory = subCategory.trim(),
                            paymentMethod = paymentMethod.trim(),
                            counterparty = counterparty.trim(),
                            fundSourceId = tx.fundSourceId,
                            referenceNo = referenceNo.trim(),
                            counterpartyPhone = counterpartyPhone.trim().ifBlank { null },
                            purpose = purpose.trim(),
                            notes = notes.trim().ifBlank { null },
                            employeeId = employeeId.ifBlank { null },
                            employeeName = if (employeeId.isBlank()) null else selectedEmployee?.name ?: tx.employeeName,
                            categoryGroup = tx.categoryGroup ?: "general",
                            reason = reason.trim(),
                        ),
                    )
                },
                enabled = valid,
                modifier = Modifier.testTag("edit_save_button"),
            ) { Text("Save Changes") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
