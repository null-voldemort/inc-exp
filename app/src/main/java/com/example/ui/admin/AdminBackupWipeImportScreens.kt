package com.example.ui.admin

import com.example.ui.theme.cardBorder
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.TableView
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
            Card(border = cardBorder(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Download Full Backup", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "SQLite snapshots are streamed cleanly for large databases. JSON backups remain supported for portability.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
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
            Card(border = cardBorder(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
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
                            value = restorePassword,
                            onValueChange = { restorePassword = it },
                            label = { Text("Admin Password *") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("restore_password_input"),
                        )
                        Button(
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
                            value = wipeConfirmText,
                            onValueChange = { wipeConfirmText = it },
                            label = { Text("Type WIPE to confirm *") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("wipe_confirm_input"),
                        )
                        OutlinedTextField(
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
                Card(border = cardBorder(), colors = CardDefaults.cardColors(containerColor = financeColors.incomeContainer), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = financeColors.income)
                            Text("Import Complete", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            "Imported records are committed to the cryptographic audit trail.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Button(onClick = { viewModel.clearImportWizard() }) { Text("Done") }
                    }
                }
            }
        }

        val validation = state.importValidation
        val plan = state.importPlan
        if (validation == null || plan == null) {
            item {
                Card(border = cardBorder(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Import Excel Workbook (.xlsx)", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Preview parsed entries, payroll sheets, loans, and rent items, resolve warnings or conflicts, and commit into the audited records.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(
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
                Card(border = cardBorder(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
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

            // Toggleable Entry Rows
            item { Text("Cashbook Entries (${plan.entries.size})", style = MaterialTheme.typography.titleMedium) }
            items(plan.entries, key = { it.id }) { entry ->
                Card(border = cardBorder(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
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
                        Column(modifier = Modifier.weight(1f)) {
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
                            entry.issues.forEach { iss ->
                                Text(
                                    iss.message,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (iss.level == "error") MaterialTheme.colorScheme.error else financeColors.warning,
                                )
                            }
                        }
                    }
                }
            }

            // Commit Bar
            item {
                Card(border = cardBorder(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = ackReviewed, onCheckedChange = { ackReviewed = it })
                            Text("I have reviewed the preview and reconciliation", style = MaterialTheme.typography.bodySmall)
                        }
                        OutlinedTextField(
                            value = commitPassword,
                            onValueChange = { commitPassword = it },
                            label = { Text("Admin Password *") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("import_commit_password"),
                        )
                        Button(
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
