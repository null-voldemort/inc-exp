package com.example.ui.admin

import com.example.ui.theme.cardBorder
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.TableView
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.time.DhakaTime
import com.example.data.model.PlanEntry
import com.example.data.model.ImportPlan
import com.example.data.model.PlanLoan
import com.example.data.model.PlanSalaryPayment
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.MonoAmountStyle

@Composable
fun AdminBackupWipeSection(
    state: AdminUiState,
    isOnline: Boolean,
    viewModel: AdminViewModel,
    onFactoryReset: () -> Unit,
) {
    val context = LocalContext.current

    var restorePassword by remember { mutableStateOf("") }
    var selectedRestoreName by remember { mutableStateOf<String?>(null) }
    var selectedRestoreBytes by remember { mutableStateOf<ByteArray?>(null) }
    var isSqliteRestore by remember { mutableStateOf(false) }

    var wipeArmed by remember { mutableStateOf(false) }
    var wipeConfirmText by remember { mutableStateOf("") }
    var wipePassword by remember { mutableStateOf("") }
    var wipeIncludeUsers by remember { mutableStateOf(false) }

    var localErr by remember { mutableStateOf<String?>(null) }

    val saveSqliteLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/x-sqlite3"),
    ) { uri: Uri? ->
        if (uri != null) {
            val out = context.contentResolver.openOutputStream(uri)
            if (out != null) viewModel.exportBackup(sqlite = true, out = out)
        }
    }

    val saveJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri: Uri? ->
        if (uri != null) {
            val out = context.contentResolver.openOutputStream(uri)
            if (out != null) viewModel.exportBackup(sqlite = false, out = out)
        }
    }

    val openRestoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            val name = resolveName(context.contentResolver, uri)
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            if (bytes == null || bytes.isEmpty()) {
                localErr = "Selected backup file is empty or unreadable."
            } else {
                selectedRestoreName = name
                selectedRestoreBytes = bytes
                isSqliteRestore = name.endsWith(".sqlite", true) ||
                    name.endsWith(".sqlite3", true) ||
                    name.endsWith(".db", true) ||
                    (bytes.size >= 15 && bytes.copyOfRange(0, 15).toString(Charsets.US_ASCII) == "SQLite format 3")
                localErr = null
            }
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        if (localErr != null) {
            item {
                Surface(color = MaterialTheme.colorScheme.errorContainer, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth()) {
                    Text(localErr!!, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
                }
            }
        }

        // Export Backup
        item {
            Card(
        elevation = CardDefaults.cardElevation(
            defaultElevation = 6.dp,
            pressedElevation = 2.dp,
            focusedElevation = 6.dp,
            hoveredElevation = 7.dp,
            draggedElevation = 8.dp,
            disabledElevation = 0.dp,
        ),border = cardBorder(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Download Full Backup", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "SQLite snapshots are streamed cleanly for large databases. JSON backups remain supported for portability.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 4.dp,
            pressedElevation = 1.dp,
            disabledElevation = 0.dp,
        ),
                            enabled = isOnline && !state.busy,
                            onClick = { saveSqliteLauncher.launch("income_expense_backup_${DhakaTime.today()}.sqlite") },
                            modifier = Modifier.weight(1f).testTag("export_sqlite_button"),
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("SQLite")
                        }
                        OutlinedButton(
                            enabled = isOnline && !state.busy,
                            onClick = { saveJsonLauncher.launch("income_expense_backup_${DhakaTime.today()}.json") },
                            modifier = Modifier.weight(1f).testTag("export_json_button"),
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("JSON")
                        }
                    }
                }
            }
        }

        // Restore Backup
        item {
            Card(
        elevation = CardDefaults.cardElevation(
            defaultElevation = 6.dp,
            pressedElevation = 2.dp,
            focusedElevation = 6.dp,
            hoveredElevation = 7.dp,
            draggedElevation = 8.dp,
            disabledElevation = 0.dp,
        ),border = cardBorder(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Restore from Backup", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Replaces server data after checking integrity. Requires your Admin password.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(
                        enabled = isOnline && !state.busy,
                        onClick = { openRestoreLauncher.launch(arrayOf("*/*")) },
                        modifier = Modifier.fillMaxWidth().testTag("pick_restore_file_button"),
                    ) {
                        Icon(Icons.Rounded.UploadFile, contentDescription = null)
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(selectedRestoreName ?: "Choose .sqlite or .json backup")
                    }
                    if (selectedRestoreBytes != null) {
                        Text(
                            "Detected format: ${if (isSqliteRestore) "SQLite Database" else "JSON Backup"}",
                            style = MaterialTheme.typography.labelMedium,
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
                            value = restorePassword,
                            onValueChange = { restorePassword = it },
                            label = { Text("Admin Password *") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("restore_password_input"),
                        )
                        Button(
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 4.dp,
            pressedElevation = 1.dp,
            disabledElevation = 0.dp,
        ),
                            enabled = isOnline && !state.busy && restorePassword.isNotEmpty(),
                            onClick = {
                                val bytes = selectedRestoreBytes ?: return@Button
                                if (isSqliteRestore) {
                                    viewModel.restoreSqliteBackup(restorePassword, bytes) {
                                        selectedRestoreBytes = null
                                        selectedRestoreName = null
                                        restorePassword = ""
                                    }
                                } else {
                                    viewModel.restoreJsonBackup(restorePassword, bytes.toString(Charsets.UTF_8)) {
                                        selectedRestoreBytes = null
                                        selectedRestoreName = null
                                        restorePassword = ""
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth().testTag("confirm_restore_button"),
                        ) {
                            Text(if (state.busy) "Restoring…" else "Restore Backup")
                        }
                    }
                }
            }
        }

        // Wipe Database
        item {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Wipe Database & Start Fresh",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Text(
                        "Deletes all transactions, staff profiles, salaries, loans, locks, receipts, and audit blocks.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (!wipeArmed) {
                        Button(
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 4.dp,
            pressedElevation = 1.dp,
            disabledElevation = 0.dp,
        ),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            enabled = isOnline && !state.busy,
                            onClick = { wipeArmed = true },
                            modifier = Modifier.testTag("arm_wipe_button"),
                        ) {
                            Icon(Icons.Rounded.DeleteForever, contentDescription = null)
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Wipe Database")
                        }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = wipeIncludeUsers, onCheckedChange = { wipeIncludeUsers = it })
                            Text(
                                "Also erase all user accounts (factory reset)",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        OutlinedTextField(
            shape = MaterialTheme.shapes.medium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            ),
                            value = wipeConfirmText,
                            onValueChange = { wipeConfirmText = it },
                            label = { Text("Type WIPE to confirm *") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("wipe_confirm_input"),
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
                            value = wipePassword,
                            onValueChange = { wipePassword = it },
                            label = { Text("Admin Password *") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("wipe_password_input"),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                enabled = !state.busy,
                                onClick = {
                                    wipeArmed = false
                                    wipeConfirmText = ""
                                    wipePassword = ""
                                },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Cancel")
                            }
                            Button(
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 4.dp,
            pressedElevation = 1.dp,
            disabledElevation = 0.dp,
        ),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                enabled = isOnline && !state.busy && wipeConfirmText.trim().equals("WIPE", true) && wipePassword.isNotEmpty() && state.rateLimitSecondsRemaining == 0,
                                onClick = {
                                    viewModel.wipeDatabase(wipePassword, wipeConfirmText.trim(), wipeIncludeUsers) { factoryReset ->
                                        wipeArmed = false
                                        wipeConfirmText = ""
                                        wipePassword = ""
                                        if (factoryReset) onFactoryReset()
                                    }
                                },
                                modifier = Modifier.weight(1f).testTag("wipe_submit_button"),
                            ) {
                                Text("Wipe Now")
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

@Composable
fun AdminImportSection(
    state: AdminUiState,
    isOnline: Boolean,
    viewModel: AdminViewModel,
) {
    val context = LocalContext.current
    val financeColors = LocalFinanceColors.current
    var ackReviewed by remember { mutableStateOf(false) }
    var commitPassword by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }
    var editingEntry by remember { mutableStateOf<PlanEntry?>(null) }
    var entryDraft by remember { mutableStateOf<PlanEntry?>(null) }
    var editingImportRow by remember { mutableStateOf<ImportEditTarget?>(null) }
    var defaultFundDraft by remember { mutableStateOf("") }
    var openingPayerDraft by remember { mutableStateOf("") }
    var shortfallPayerDraft by remember { mutableStateOf("") }
    var newFundSourceDraft by remember { mutableStateOf("") }
    var attentionOnly by remember { mutableStateOf(false) }
    var showSkipped by remember { mutableStateOf(true) }

    val xlsxPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            val fileName = resolveName(context.contentResolver, uri)
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            if (bytes == null || bytes.isEmpty()) {
                localError = "Could not read workbook file."
            } else {
                localError = null
                ackReviewed = false
                viewModel.previewImport(fileName, bytes)
            }
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        localError?.let { err ->
            item {
                Surface(color = MaterialTheme.colorScheme.errorContainer, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth()) {
                    Text(err, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
                }
            }
        }

        if (state.importCommitResult != null) {
            item {
                Card(
        elevation = CardDefaults.cardElevation(
            defaultElevation = 6.dp,
            pressedElevation = 2.dp,
            focusedElevation = 6.dp,
            hoveredElevation = 7.dp,
            draggedElevation = 8.dp,
            disabledElevation = 0.dp,
        ),border = cardBorder(), colors = CardDefaults.cardColors(containerColor = financeColors.incomeContainer), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = financeColors.income)
                            Text("Import Complete", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            "Imported records are committed to the cryptographic audit trail.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Button(
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 4.dp,
            pressedElevation = 1.dp,
            disabledElevation = 0.dp,
        ),onClick = { viewModel.clearImportWizard() }) { Text("Done") }
                    }
                }
            }
        }

        val validation = state.importValidation
        val plan = state.importPlan
        if (validation == null || plan == null) {
            item {
                Card(
        elevation = CardDefaults.cardElevation(
            defaultElevation = 6.dp,
            pressedElevation = 2.dp,
            focusedElevation = 6.dp,
            hoveredElevation = 7.dp,
            draggedElevation = 8.dp,
            disabledElevation = 0.dp,
        ),border = cardBorder(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Import Excel Workbook (.xlsx)", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Preview parsed entries, payroll sheets, loans, and rent items, resolve warnings or conflicts, and commit into the audited records.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 4.dp,
            pressedElevation = 1.dp,
            disabledElevation = 0.dp,
        ),
                            enabled = isOnline && !state.busy,
                            onClick = {
                                xlsxPicker.launch(
                                    arrayOf(
                                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                        "application/vnd.ms-excel",
                                    ),
                                )
                            },
                            modifier = Modifier.testTag("pick_xlsx_button"),
                        ) {
                            Icon(Icons.Rounded.TableView, contentDescription = null)
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(if (state.busy) "Parsing Workbook…" else "Select .xlsx File")
                        }
                    }
                }
            }
        } else {
            // Summary & Issues
            item {
                Card(
        elevation = CardDefaults.cardElevation(
            defaultElevation = 6.dp,
            pressedElevation = 2.dp,
            focusedElevation = 6.dp,
            hoveredElevation = 7.dp,
            draggedElevation = 8.dp,
            disabledElevation = 0.dp,
        ),border = cardBorder(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(plan.fileName, style = MaterialTheme.typography.titleSmall)
                            TextButton(onClick = { viewModel.clearImportWizard() }) { Text("Discard") }
                        }
                        Text(
                            "Entries ${validation.counts.entries} · Staff ${validation.counts.employees} · Salaries ${validation.counts.salaryPayments} · Loans ${validation.counts.loans} · Rent ${validation.counts.rentItems} · Skipped ${validation.counts.skipped}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = if (validation.errorCount > 0) {
                                "${validation.errorCount} error(s) must be resolved before commit"
                            } else {
                                "Ready to import · ${validation.warnCount} warning(s)"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = if (validation.errorCount > 0) MaterialTheme.colorScheme.error else financeColors.income,
                        )
                        validation.planIssues.forEach { issue ->
                            Text("• ${issue.message}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (validation.reconcile.isNotEmpty()) {
                            HorizontalDivider()
                            Text("Reconciliation", style = MaterialTheme.typography.labelMedium)
                            validation.reconcile.forEach { rec ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(rec.label, style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        rec.detail ?: if (rec.ok == true) "Match" else "Diff",
                                        style = MonoAmountStyle,
                                    )
                                }
                            }
                        }
                        OutlinedButton(enabled = isOnline && !state.busy, onClick = { viewModel.revalidateImport() }) {
                            Text("Re-Validate Plan")
                        }
                    }
                }
            }

            item {
                Card(
                    elevation = CardDefaults.cardElevation(defaultElevation = 6.dp, pressedElevation = 2.dp),
                    border = cardBorder(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Fund source allocation", style = MaterialTheme.typography.titleMedium)
                        Text("Use the same fund-source names shown in the website importer. Applying the default updates every imported cashbook, salary, loan and repayment row.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        LaunchedEffect(plan.fileHash, plan.defaultFundSource, plan.openingPaidBy, plan.shortfallPaidBy) {
                            defaultFundDraft = plan.defaultFundSource
                            openingPayerDraft = plan.openingPaidBy.orEmpty()
                            shortfallPayerDraft = plan.shortfallPaidBy.orEmpty()
                        }
                        ImportChoiceField(
                            label = "Default fund source",
                            value = defaultFundDraft,
                            options = validation.fundSources.map { it to it },
                            onValueChange = { defaultFundDraft = it },
                        )
                        ImportChoiceField(
                            label = "Who paid a negative opening balance?",
                            value = openingPayerDraft,
                            options = listOf("" to "No attribution") + validation.fundSources.map { it to it },
                            onValueChange = { openingPayerDraft = it },
                        )
                        ImportChoiceField(
                            label = "Who funded a spending shortfall?",
                            value = shortfallPayerDraft,
                            options = listOf("" to "Leave it on the fund") + validation.fundSources.map { it to it },
                            onValueChange = { shortfallPayerDraft = it },
                        )
                        OutlinedTextField(
                            value = newFundSourceDraft,
                            onValueChange = { newFundSourceDraft = it },
                            label = { Text("Add a person / fund source") },
                            placeholder = { Text("e.g. Rahim (personal)") },
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                            TextButton(
                                enabled = isOnline && !state.busy && newFundSourceDraft.trim().length >= 2,
                                onClick = {
                                    val name = newFundSourceDraft.trim()
                                    viewModel.createFundSource(name) {
                                        viewModel.updateImportPlan { current -> current.copy(
                                            defaultFundSource = name,
                                            entries = current.entries.map { it.copy(fundSource = name) },
                                            salaryPayments = current.salaryPayments.map { it.copy(fundSource = name) },
                                            loans = current.loans.map { it.copy(fundSource = name) },
                                            loanRepayments = current.loanRepayments.map { it.copy(fundSource = name) },
                                        ) }
                                        defaultFundDraft = name
                                        newFundSourceDraft = ""
                                    }
                                },
                            ) { Text("Add as default") }
                            TextButton(
                                enabled = isOnline && !state.busy && newFundSourceDraft.trim().length >= 2,
                                onClick = {
                                    val name = newFundSourceDraft.trim()
                                    viewModel.createFundSource(name) {
                                        viewModel.updateImportPlan { it.copy(openingPaidBy = name) }
                                        openingPayerDraft = name
                                        newFundSourceDraft = ""
                                    }
                                },
                            ) { Text("Opening payer") }
                            TextButton(
                                enabled = isOnline && !state.busy && newFundSourceDraft.trim().length >= 2,
                                onClick = {
                                    val name = newFundSourceDraft.trim()
                                    viewModel.createFundSource(name) {
                                        viewModel.updateImportPlan { it.copy(shortfallPaidBy = name) }
                                        shortfallPayerDraft = name
                                        newFundSourceDraft = ""
                                    }
                                },
                            ) { Text("Shortfall payer") }
                        }
                        Button(
                            elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp, pressedElevation = 1.dp, disabledElevation = 0.dp),
                            enabled = isOnline && !state.busy,
                            onClick = {
                                val fund = defaultFundDraft.trim()
                                viewModel.updateImportPlan { current -> current.copy(
                                    defaultFundSource = fund,
                                    openingPaidBy = openingPayerDraft.trim().ifBlank { null },
                                    shortfallPaidBy = shortfallPayerDraft.trim().ifBlank { null },
                                    entries = current.entries.map { it.copy(fundSource = fund) },
                                    salaryPayments = current.salaryPayments.map { it.copy(fundSource = fund) },
                                    loans = current.loans.map { it.copy(fundSource = fund) },
                                    loanRepayments = current.loanRepayments.map { it.copy(fundSource = fund) },
                                ) }
                            },
                        ) { Text("Apply allocation and re-check") }
                        if (validation.funds.isNotEmpty()) {
                            HorizontalDivider()
                            Text("Projected balances", style = MaterialTheme.typography.titleSmall)
                            validation.funds.forEach { fund ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(fund.fundSource, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                    Text("৳${"%.2f".format(java.util.Locale.US, fund.closing)}", style = MonoAmountStyle)
                                }
                            }
                        }
                        if (validation.fundSources.isNotEmpty()) {
                            Text("Existing fund sources", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            validation.fundSources.forEach { fundName ->
                                TextButton(onClick = { viewModel.updateImportPlan { p -> p.copy(defaultFundSource = fundName, entries = p.entries.map { it.copy(fundSource = fundName) }, salaryPayments = p.salaryPayments.map { it.copy(fundSource = fundName) }, loans = p.loans.map { it.copy(fundSource = fundName) }, loanRepayments = p.loanRepayments.map { it.copy(fundSource = fundName) }) } }) {
                                    Text("Use $fundName for all rows")
                                }
                            }
                        }
                    }
                }
            }

            // Keep the native review list usable on phones while matching the web importer's
            // attention-only and include/skip filters.
            val visibleEntries = plan.entries.filter { row ->
                (showSkipped || row.include) && (!attentionOnly || row.issues.any { it.level != "info" })
            }
            val visibleEmployees = plan.employees.filter { row ->
                (showSkipped || row.include) && (!attentionOnly || row.issues.any { it.level != "info" })
            }
            val visibleSalaryPayments = plan.salaryPayments.filter { row ->
                (showSkipped || row.include) && (!attentionOnly || row.issues.any { it.level != "info" })
            }
            val visibleLoans = plan.loans.filter { row ->
                (showSkipped || row.include) && (!attentionOnly || row.issues.any { it.level != "info" })
            }
            val visibleRepayments = plan.loanRepayments.filter { row ->
                (showSkipped || row.include) && (!attentionOnly || row.issues.any { it.level != "info" })
            }
            val visibleRentItems = plan.rentItems.filter { row ->
                (showSkipped || row.include) && (!attentionOnly || row.issues.any { it.level != "info" })
            }
            item {
                Card(
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp, pressedElevation = 1.dp),
                    border = cardBorder(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Checkbox(checked = attentionOnly, onCheckedChange = { attentionOnly = it })
                            Text("Only needs attention", style = MaterialTheme.typography.labelSmall)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Checkbox(checked = showSkipped, onCheckedChange = { showSkipped = it })
                            Text("Show unticked", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            // Toggleable Entry Rows
            item { Text("Cashbook Entries (${visibleEntries.size} of ${plan.entries.size})", style = MaterialTheme.typography.titleMedium) }
            items(visibleEntries, key = { it.id }) { entry ->
                Card(
        elevation = CardDefaults.cardElevation(
            defaultElevation = 6.dp,
            pressedElevation = 2.dp,
            focusedElevation = 6.dp,
            hoveredElevation = 7.dp,
            draggedElevation = 8.dp,
            disabledElevation = 0.dp,
        ),border = cardBorder(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Switch(
                            checked = entry.include,
                            onCheckedChange = { checked ->
                                viewModel.updateImportPlan { p ->
                                    p.copy(entries = p.entries.map { if (it.id == entry.id) it.copy(include = checked) else it })
                                }
                            },
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                "${entry.kind.uppercase()} · ${entry.head.ifBlank { entry.department }} · ৳${entry.amount}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                "${entry.txDate} · ${entry.counterparty} · Fund: ${entry.fundSource}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (entry.guessed.isNotEmpty()) {
                                Surface(
                                    color = financeColors.warningContainer,
                                    shape = MaterialTheme.shapes.small,
                                ) {
                                    Text(
                                        "Suggested values to review: ${entry.guessed.joinToString { it.replace(Regex("([a-z])([A-Z])"), "$1 $2") }}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = financeColors.warning,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    )
                                }
                            }
                            entry.coveredBy?.let { covered ->
                                Text(covered, style = MaterialTheme.typography.labelSmall, color = financeColors.income)
                            }
                            entry.issues.forEach { iss ->
                                Text(
                                    iss.message,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (iss.level == "error") MaterialTheme.colorScheme.error else financeColors.warning,
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                TextButton(
                                    onClick = { editingEntry = entry; entryDraft = entry },
                                ) { Text("Review / edit fields") }
                                if (entry.include && entry.payrollHint != null) {
                                    TextButton(
                                        onClick = { viewModel.updateImportPlan { plan -> convertPayrollHint(plan, entry) } },
                                    ) {
                                        Text("Make it ${if (entry.payrollHint.type == "loan") "a loan" else if (entry.payrollHint.type == "advance") "an advance" else "payroll"}")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Text("Employees (${visibleEmployees.size} of ${plan.employees.size})", style = MaterialTheme.typography.titleMedium) }
            items(visibleEmployees, key = { "employee-${it.id}" }) { row ->
                ImportReviewRowCard(
                    title = row.name.ifBlank { row.key },
                    subtitle = "${row.key} · ${row.role} · ${row.department.ifBlank { row.branch }} · Monthly ৳${row.monthlySalary}",
                    source = row.source,
                    include = row.include,
                    issues = row.issues.map { it.message },
                    existingMatch = null,
                    existingAction = null,
                    onToggle = { value -> viewModel.updateImportPlan { p -> p.copy(employees = p.employees.map { if (it.id == row.id) it.copy(include = value) else it }) } },
                    onExistingAction = null,
                    onEdit = {
                        editingImportRow = ImportEditTarget("employees", row.id, "Edit employee", listOf(
                            ImportEditField("name", "Employee name", row.name),
                            ImportEditField("role", "Role", row.role),
                            ImportEditField("branch", "Branch", row.branch),
                            ImportEditField("department", "Department", row.department),
                            ImportEditField("monthlySalary", "Monthly salary", row.monthlySalary),
                            ImportEditField("linkExistingId", "Link to existing employee", row.linkExistingId, listOf("" to "Create new") + validation.existingEmployees.map { it.id to "${it.name} (${it.code})" }),
                        ))
                    },
                )
            }

            item { Text("Salary payments (${visibleSalaryPayments.size} of ${plan.salaryPayments.size})", style = MaterialTheme.typography.titleMedium) }
            items(visibleSalaryPayments, key = { "salary-${it.id}" }) { row ->
                ImportReviewRowCard(
                    title = "${row.type.uppercase()} · ৳${row.amount}",
                    subtitle = "${row.employeeRef} · ${row.txDate} · ${row.monthKey} · ${row.department}",
                    source = row.source,
                    include = row.include,
                    issues = row.issues.map { it.message },
                    existingMatch = row.existingMatch,
                    existingAction = row.existingAction,
                    onToggle = { value -> viewModel.updateImportPlan { p -> p.copy(salaryPayments = p.salaryPayments.map { if (it.id == row.id) it.copy(include = value) else it }) } },
                    onExistingAction = { value -> viewModel.updateImportPlan { p -> p.copy(salaryPayments = p.salaryPayments.map { if (it.id == row.id) it.copy(existingAction = value) else it }) } },
                    onEdit = {
                        editingImportRow = ImportEditTarget("salaryPayments", row.id, "Edit salary payment", listOf(
                            ImportEditField("employeeRef", "Employee", row.employeeRef, employeeImportOptions(plan, validation)),
                            ImportEditField("type", "Type", row.type, listOf("salary" to "Salary", "advance" to "Advance")),
                            ImportEditField("txDate", "Payment date (YYYY-MM-DD)", row.txDate),
                            ImportEditField("monthKey", "For month (YYYY-MM)", row.monthKey),
                            ImportEditField("amount", "Amount", row.amount),
                            ImportEditField("department", "Department", row.department),
                            ImportEditField("paymentMethod", "Payment method", row.paymentMethod, importPaymentOptions()),
                            ImportEditField("fundSource", "Fund source", row.fundSource, validation.fundSources.map { it to it }),
                            ImportEditField("note", "Note", row.note),
                        ))
                    },
                )
            }

            item { Text("Loans given (${visibleLoans.size} of ${plan.loans.size})", style = MaterialTheme.typography.titleMedium) }
            items(visibleLoans, key = { "loan-${it.id}" }) { row ->
                ImportReviewRowCard(
                    title = "Loan · ৳${row.amount}",
                    subtitle = "${row.employeeRef} · ${row.txDate} · ${row.department} · ${row.purpose}",
                    source = row.source,
                    include = row.include,
                    issues = row.issues.map { it.message },
                    existingMatch = row.existingMatch,
                    existingAction = row.existingAction,
                    onToggle = { value -> viewModel.updateImportPlan { p -> p.copy(loans = p.loans.map { if (it.id == row.id) it.copy(include = value) else it }) } },
                    onExistingAction = { value -> viewModel.updateImportPlan { p -> p.copy(loans = p.loans.map { if (it.id == row.id) it.copy(existingAction = value) else it }) } },
                    onEdit = {
                        editingImportRow = ImportEditTarget("loans", row.id, "Edit loan", listOf(
                            ImportEditField("employeeRef", "Employee", row.employeeRef, employeeImportOptions(plan, validation)),
                            ImportEditField("txDate", "Issue date (YYYY-MM-DD)", row.txDate),
                            ImportEditField("amount", "Amount", row.amount),
                            ImportEditField("department", "Department", row.department),
                            ImportEditField("paymentMethod", "Payment method", row.paymentMethod, importPaymentOptions()),
                            ImportEditField("fundSource", "Fund source", row.fundSource, validation.fundSources.map { it to it }),
                            ImportEditField("purpose", "Purpose", row.purpose),
                            ImportEditField("referenceNo", "Reference number", row.referenceNo),
                        ))
                    },
                )
            }

            item { Text("Loan repayments (${visibleRepayments.size} of ${plan.loanRepayments.size})", style = MaterialTheme.typography.titleMedium) }
            items(visibleRepayments, key = { "repayment-${it.id}" }) { row ->
                ImportReviewRowCard(
                    title = "Repayment · ৳${row.amount}",
                    subtitle = "${row.employeeRef} · ${row.txDate} · ${row.treatment} · ${row.loanRef}",
                    source = row.source,
                    include = row.include,
                    issues = row.issues.map { it.message },
                    existingMatch = null,
                    existingAction = null,
                    onToggle = { value -> viewModel.updateImportPlan { p -> p.copy(loanRepayments = p.loanRepayments.map { if (it.id == row.id) it.copy(include = value) else it }) } },
                    onExistingAction = null,
                    onEdit = {
                        editingImportRow = ImportEditTarget("loanRepayments", row.id, "Edit loan repayment", listOf(
                            ImportEditField("employeeRef", "Employee", row.employeeRef, employeeImportOptions(plan, validation)),
                            ImportEditField("loanRef", "Loan", row.loanRef, loanImportOptions(plan, validation)),
                            ImportEditField("txDate", "Payment date (YYYY-MM-DD)", row.txDate),
                            ImportEditField("amount", "Amount", row.amount),
                            ImportEditField("treatment", "Cash treatment", row.treatment, listOf("review" to "Choose treatment…", "cash" to "Cash received (add income)", "already-recorded" to "Already in cash book")),
                            ImportEditField("department", "Department", row.department),
                            ImportEditField("paymentMethod", "Payment method", row.paymentMethod, importPaymentOptions()),
                            ImportEditField("fundSource", "Fund source", row.fundSource, validation.fundSources.map { it to it }),
                            ImportEditField("note", "Note", row.note),
                        ))
                    },
                )
            }

            item { Text("Rent items (${visibleRentItems.size} of ${plan.rentItems.size})", style = MaterialTheme.typography.titleMedium) }
            items(visibleRentItems, key = { "rent-${it.id}" }) { row ->
                ImportReviewRowCard(
                    title = row.name.ifBlank { "Rent item" },
                    subtitle = "${row.category} · Regular ৳${row.monthlyAmount} · Urgent ৳${row.urgentAmount} · ${row.department}",
                    source = row.source,
                    include = row.include,
                    issues = row.issues.map { it.message },
                    existingMatch = null,
                    existingAction = null,
                    onToggle = { value -> viewModel.updateImportPlan { p -> p.copy(rentItems = p.rentItems.map { if (it.id == row.id) it.copy(include = value) else it }) } },
                    onExistingAction = null,
                    onEdit = {
                        editingImportRow = ImportEditTarget("rentItems", row.id, "Edit rent item", listOf(
                            ImportEditField("name", "Rent item", row.name),
                            ImportEditField("category", "Kind", row.category, listOf("regular" to "Regular", "urgent" to "Urgent")),
                            ImportEditField("monthlyAmount", "Regular amount", row.monthlyAmount),
                            ImportEditField("urgentAmount", "Urgent amount", row.urgentAmount),
                            ImportEditField("department", "Department", row.department),
                            ImportEditField("notes", "Notes", row.notes),
                            ImportEditField("linkExistingId", "Existing rent item ID", row.linkExistingId),
                        ))
                    },
                )
            }

            // Commit Bar
            item {
                Card(
        elevation = CardDefaults.cardElevation(
            defaultElevation = 6.dp,
            pressedElevation = 2.dp,
            focusedElevation = 6.dp,
            hoveredElevation = 7.dp,
            draggedElevation = 8.dp,
            disabledElevation = 0.dp,
        ),border = cardBorder(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = ackReviewed, onCheckedChange = { ackReviewed = it })
                            Text("I have reviewed the preview and reconciliation", style = MaterialTheme.typography.bodySmall)
                        }
                        OutlinedTextField(
            shape = MaterialTheme.shapes.medium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            ),
                            value = commitPassword,
                            onValueChange = { commitPassword = it },
                            label = { Text("Admin Password *") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("import_commit_password"),
                        )
                        Button(
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 4.dp,
            pressedElevation = 1.dp,
            disabledElevation = 0.dp,
        ),
                            enabled = isOnline && !state.busy && validation.errorCount == 0 && ackReviewed && commitPassword.isNotEmpty(),
                            onClick = { viewModel.commitImport(commitPassword) { commitPassword = "" } },
                            modifier = Modifier.fillMaxWidth().testTag("import_commit_button"),
                        ) {
                            Text(if (state.busy) "Importing…" else "Commit Workbook Import")
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    val genericEdit = editingImportRow
    if (genericEdit != null) {
        ImportPlanRowEditorDialog(
            target = genericEdit,
            busy = state.busy,
            onDismiss = { editingImportRow = null },
            onSave = { values ->
                viewModel.updateImportPlan { plan -> patchImportRow(plan, genericEdit, values) }
                editingImportRow = null
            },
        )
    }

    val draft = entryDraft
    if (editingEntry != null && draft != null) {
        AlertDialog(
            onDismissRequest = { editingEntry = null; entryDraft = null },
            title = { Text("Review imported ${draft.kind} entry") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        "Amber fields were inferred from the workbook. Check them carefully before importing.",
                        style = MaterialTheme.typography.bodySmall,
                        color = financeColors.warning,
                    )
                    ImportReviewField("Date", "txDate", draft.txDate, draft.guessed) { value ->
                        entryDraft = draft.copy(txDate = value, guessed = draft.guessed - "txDate")
                    }
                    ImportReviewField("Amount", "amount", draft.amount, draft.guessed) { value ->
                        entryDraft = draft.copy(amount = value, guessed = draft.guessed - "amount")
                    }
                    if (draft.kind == "income") {
                        ImportReviewField("Income channel", "head", draft.head, draft.guessed) { value ->
                            entryDraft = draft.copy(head = value, department = value, guessed = draft.guessed - "head" - "department")
                        }
                    } else {
                        ImportReviewField("Office / department", "department", draft.department, draft.guessed) { value ->
                            entryDraft = draft.copy(department = value, head = value, guessed = draft.guessed - "department" - "head")
                        }
                    }
                    ImportReviewField("Category", "subCategory", draft.subCategory, draft.guessed) { value ->
                        entryDraft = draft.copy(subCategory = value, guessed = draft.guessed - "subCategory")
                    }
                    ImportChoiceField(
                        label = "Payment method",
                        value = draft.paymentMethod,
                        options = importPaymentOptions(),
                        warning = "paymentMethod" in draft.guessed,
                        onValueChange = { value -> entryDraft = draft.copy(paymentMethod = value, guessed = draft.guessed - "paymentMethod") },
                    )
                    ImportReviewField("${if (draft.kind == "income") "Received from" else "Paid to / for"}", "counterparty", draft.counterparty, draft.guessed) { value ->
                        entryDraft = draft.copy(counterparty = value, guessed = draft.guessed - "counterparty")
                    }
                    ImportReviewField("Reason / purpose", "purpose", draft.purpose, draft.guessed) { value ->
                        entryDraft = draft.copy(purpose = value, guessed = draft.guessed - "purpose")
                    }
                    ImportChoiceField(
                        label = "Fund source",
                        value = draft.fundSource,
                        options = state.importValidation?.fundSources.orEmpty().map { it to it },
                        warning = "fundSource" in draft.guessed,
                        onValueChange = { value -> entryDraft = draft.copy(fundSource = value, guessed = draft.guessed - "fundSource") },
                    )
                    ImportReviewField("Notes", "notes", draft.notes, draft.guessed) { value ->
                        entryDraft = draft.copy(notes = value, guessed = draft.guessed - "notes")
                    }
                }
            },
            confirmButton = {
                Button(
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp, pressedElevation = 1.dp, disabledElevation = 0.dp),
                    enabled = !state.busy,
                    onClick = {
                        val saved = entryDraft ?: return@Button
                        viewModel.updateImportPlan { plan ->
                            plan.copy(entries = plan.entries.map { if (it.id == saved.id) saved else it })
                        }
                        editingEntry = null
                        entryDraft = null
                    },
                ) { Text("Save and re-check") }
            },
            dismissButton = {
                TextButton(onClick = { editingEntry = null; entryDraft = null }) { Text("Cancel") }
            },
        )
    }
}

private data class ImportEditField(
    val key: String,
    val label: String,
    val value: String,
    val options: List<Pair<String, String>> = emptyList(),
)

private fun employeeImportOptions(plan: ImportPlan, validation: com.example.data.model.ImportValidation): List<Pair<String, String>> =
    listOf("" to "— choose —") +
        plan.employees.map { it.key to "${it.name} (${it.key})" } +
        validation.existingEmployees.map { "db:${it.id}" to "${it.name} · existing ${it.code}" }

private fun loanImportOptions(plan: ImportPlan, validation: com.example.data.model.ImportValidation): List<Pair<String, String>> =
    listOf("" to "— choose —") +
        plan.loans.map { it.id to "${it.employeeRef.ifBlank { "?" }} · ${it.txDate} · ৳${it.amount}${if (it.include) "" else " (unticked)"}" } +
        validation.existingLoans.map { "db:${it.id}" to it.label }

private fun importPaymentOptions(): List<Pair<String, String>> = listOf(
    "Cash in Hand" to "Cash in Hand",
    "BRAC Bank ATM" to "BRAC Bank ATM",
    "BRAC Bank Transfer" to "BRAC Bank Transfer",
    "Bank Cheque" to "Bank Cheque",
    "bKash / Nagad" to "bKash / Nagad",
    "Card / POS" to "Card / POS",
    "Adjustment" to "Adjustment",
)

private data class ImportEditTarget(
    val listKey: String,
    val rowId: String,
    val title: String,
    val fields: List<ImportEditField>,
)

@Composable
private fun ImportReviewRowCard(
    title: String,
    subtitle: String,
    source: String,
    include: Boolean,
    issues: List<String>,
    existingMatch: String?,
    existingAction: String?,
    onToggle: (Boolean) -> Unit,
    onExistingAction: ((String) -> Unit)?,
    onEdit: () -> Unit,
) {
    Card(
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp, pressedElevation = 2.dp),
        border = cardBorder(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Switch(checked = include, onCheckedChange = onToggle)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Text("From $source", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            issues.forEach { issue ->
                Text("• $issue", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
            }
            if (!existingMatch.isNullOrBlank() && onExistingAction != null) {
                Text("Already in ledger: $existingMatch", style = MaterialTheme.typography.labelSmall, color = LocalFinanceColors.current.warning)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("replace" to "Replace", "skip" to "Skip", "add" to "Add anyway").forEach { (value, label) ->
                        TextButton(onClick = { onExistingAction(value) }) {
                            Text(if ((existingAction ?: "").ifBlank { "replace" } == value) "✓ $label" else label)
                        }
                    }
                }
            }
            TextButton(onClick = onEdit) { Text("Review / edit fields") }
        }
    }
}

@Composable
private fun ImportPlanRowEditorDialog(
    target: ImportEditTarget,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSave: (Map<String, String>) -> Unit,
) {
    val values = remember(target) { androidx.compose.runtime.mutableStateMapOf<String, String>().apply { target.fields.forEach { put(it.key, it.value) } } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(target.title) },
        text = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Check the source values before importing. The server will validate the edited row again.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                target.fields.forEach { field ->
                    if (field.options.isNotEmpty()) {
                        ImportChoiceField(
                            label = field.label,
                            value = values[field.key].orEmpty(),
                            options = field.options,
                            onValueChange = { values[field.key] = it },
                        )
                    } else {
                        OutlinedTextField(
                            value = values[field.key].orEmpty(),
                            onValueChange = { values[field.key] = it },
                            label = { Text(field.label) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            ),
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp, pressedElevation = 1.dp, disabledElevation = 0.dp),enabled = !busy, onClick = { onSave(values.toMap()) }) { Text("Save and re-check") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun ImportChoiceField(
    label: String,
    value: String,
    options: List<Pair<String, String>>,
    warning: Boolean = false,
    onValueChange: (String) -> Unit,
) {
    var expanded by remember(label) { mutableStateOf(false) }
    val selectedLabel = options.firstOrNull { it.first == value }?.second ?: value.ifBlank { "Choose…" }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (warning) Text("Suggested · verify", style = MaterialTheme.typography.labelSmall, color = LocalFinanceColors.current.warning)
        }
        Box(modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { expanded = true },
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(selectedLabel, modifier = Modifier.weight(1f), maxLines = 1)
                    Text("⌄")
                }
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { (optionValue, optionLabel) ->
                    DropdownMenuItem(
                        text = { Text(optionLabel) },
                        onClick = {
                            onValueChange(optionValue)
                            expanded = false
                        },
                    )
                }
            }
        }
    }
}

private fun patchImportRow(plan: ImportPlan, target: ImportEditTarget, values: Map<String, String>): ImportPlan {
    fun value(key: String, old: String) = values[key] ?: old
    return when (target.listKey) {
        "employees" -> plan.copy(employees = plan.employees.map { row ->
            if (row.id != target.rowId) row else row.copy(
                name = value("name", row.name), role = value("role", row.role), branch = value("branch", row.branch),
                department = value("department", row.department), monthlySalary = value("monthlySalary", row.monthlySalary),
                linkExistingId = value("linkExistingId", row.linkExistingId),
            )
        })
        "salaryPayments" -> plan.copy(salaryPayments = plan.salaryPayments.map { row ->
            if (row.id != target.rowId) row else row.copy(
                employeeRef = value("employeeRef", row.employeeRef), type = value("type", row.type),
                txDate = value("txDate", row.txDate), monthKey = value("monthKey", row.monthKey),
                amount = value("amount", row.amount), department = value("department", row.department),
                paymentMethod = value("paymentMethod", row.paymentMethod), fundSource = value("fundSource", row.fundSource),
                note = value("note", row.note),
            )
        })
        "loans" -> plan.copy(loans = plan.loans.map { row ->
            if (row.id != target.rowId) row else row.copy(
                employeeRef = value("employeeRef", row.employeeRef), txDate = value("txDate", row.txDate),
                amount = value("amount", row.amount), department = value("department", row.department),
                paymentMethod = value("paymentMethod", row.paymentMethod), fundSource = value("fundSource", row.fundSource),
                purpose = value("purpose", row.purpose), referenceNo = value("referenceNo", row.referenceNo),
            )
        })
        "loanRepayments" -> plan.copy(loanRepayments = plan.loanRepayments.map { row ->
            if (row.id != target.rowId) row else row.copy(
                employeeRef = value("employeeRef", row.employeeRef), loanRef = value("loanRef", row.loanRef),
                txDate = value("txDate", row.txDate), amount = value("amount", row.amount),
                treatment = value("treatment", row.treatment), department = value("department", row.department),
                paymentMethod = value("paymentMethod", row.paymentMethod), fundSource = value("fundSource", row.fundSource),
                note = value("note", row.note),
            )
        })
        "rentItems" -> plan.copy(rentItems = plan.rentItems.map { row ->
            if (row.id != target.rowId) row else row.copy(
                name = value("name", row.name), category = value("category", row.category),
                monthlyAmount = value("monthlyAmount", row.monthlyAmount), urgentAmount = value("urgentAmount", row.urgentAmount),
                department = value("department", row.department), notes = value("notes", row.notes),
                linkExistingId = value("linkExistingId", row.linkExistingId),
            )
        })
        else -> plan
    }
}

private fun convertPayrollHint(plan: ImportPlan, entry: PlanEntry): ImportPlan {
    val hint = entry.payrollHint ?: return plan
    if (!entry.include) return plan
    val employeeDepartment = plan.employees.firstOrNull { it.key == hint.employeeRef }?.department
    val department = employeeDepartment?.takeIf { it.isNotBlank() } ?: entry.department
    val entries = plan.entries.map { row ->
        if (row.id == entry.id) row.copy(
            include = false,
            payrollHint = null,
            coveredBy = "Payroll row created from ${entry.source}",
        ) else row
    }
    return if (hint.type == "loan") {
        plan.copy(
            entries = entries,
            loans = plan.loans + PlanLoan(
                id = "loan-native-${java.util.UUID.randomUUID()}",
                include = true,
                source = entry.source,
                employeeRef = hint.employeeRef,
                txDate = entry.txDate,
                amount = entry.amount,
                paymentMethod = entry.paymentMethod.ifBlank { "Cash in Hand" },
                department = department,
                fundSource = entry.fundSource,
                purpose = "Employee loan (${entry.counterparty})",
            ),
        )
    } else {
        plan.copy(
            entries = entries,
            salaryPayments = plan.salaryPayments + PlanSalaryPayment(
                id = "salary-native-${java.util.UUID.randomUUID()}",
                include = true,
                source = entry.source,
                employeeRef = hint.employeeRef,
                type = if (hint.type == "advance") "advance" else "salary",
                txDate = entry.txDate,
                monthKey = plan.sheetMonth,
                amount = entry.amount,
                paymentMethod = entry.paymentMethod.ifBlank { "Cash in Hand" },
                department = department,
                fundSource = entry.fundSource,
                note = "From cash book: ${entry.counterparty}",
            ),
        )
    }
}

@Composable
private fun ImportReviewField(
    label: String,
    fieldKey: String,
    value: String,
    guessedFields: List<String>,
    onValueChange: (String) -> Unit,
) {
    val financeColors = LocalFinanceColors.current
    val guessed = fieldKey in guessedFields
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(if (guessed) "$label · suggested" else label) },
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = if (guessed) financeColors.warningContainer else MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = if (guessed) financeColors.warningContainer else MaterialTheme.colorScheme.surface,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            focusedBorderColor = if (guessed) financeColors.warning else MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = if (guessed) financeColors.warning.copy(alpha = 0.75f) else MaterialTheme.colorScheme.outlineVariant,
        ),
    )
}

private fun resolveName(resolver: android.content.ContentResolver, uri: Uri): String {
    resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) {
            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) return c.getString(idx) ?: "file"
        }
    }
    return uri.lastPathSegment?.substringAfterLast('/') ?: "file"
}
