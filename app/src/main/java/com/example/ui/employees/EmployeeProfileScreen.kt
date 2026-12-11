package com.example.ui.employees

import com.example.ui.theme.cardBorder
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.core.media.MediaTarget
import com.example.core.media.ReceiptMediaHelper
import com.example.core.money.Money
import com.example.core.time.DhakaTime
import com.example.data.model.EmployeeDocument
import com.example.data.model.EmployeeDocumentUploadRequest
import com.example.data.model.EmployeeUpsertRequest
import com.example.ui.theme.LocalFinanceColors
import kotlinx.coroutines.launch
import java.util.Locale

private val DOC_CATEGORIES = listOf(
    "photo" to "Staff Photo",
    "nid_front" to "NID Front",
    "nid_back" to "NID Back",
    "passport" to "Passport",
    "cv" to "CV / Resume",
    "contract" to "Contract",
    "certificate" to "Certificate",
    "other" to "Other",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmployeeProfileScreen(
    state: EmployeeProfileUiState,
    isAdmin: Boolean,
    isOnline: Boolean,
    onBack: () -> Unit,
    onSelectDocFilter: (String) -> Unit,
    onSaveEmployee: (String, EmployeeUpsertRequest, () -> Unit) -> Unit,
    onUploadDocument: (String, EmployeeDocumentUploadRequest, () -> Unit) -> Unit,
    onDeleteDocument: (String, String) -> Unit,
    onDownloadDocument: suspend (String, String) -> Result<Pair<String, ByteArray>>,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val financeColors = LocalFinanceColors.current
    val emp = state.employee

    var showEditDialog by remember { mutableStateOf(false) }
    var showUploadDialog by remember { mutableStateOf(false) }
    var pendingDocDelete by remember { mutableStateOf<EmployeeDocument?>(null) }
    var localError by remember { mutableStateOf<String?>(null) }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri: Uri? ->
        if (uri != null && emp != null) {
            scope.launch {
                ReceiptMediaHelper.prepareFromUri(context, uri, MediaTarget.PROFILE_PHOTO).fold(
                    onSuccess = { prepared ->
                        onSaveEmployee(
                            emp.id,
                            EmployeeUpsertRequest(photoUrl = prepared.dataUri),
                        ) {}
                    },
                    onFailure = { err ->
                        localError = err.message ?: "Could not process photo."
                    },
                )
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(emp?.name ?: "Employee Profile") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("emp_profile_back")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (isAdmin && isOnline && emp != null) {
                        IconButton(
                            onClick = { showEditDialog = true },
                            modifier = Modifier.testTag("emp_profile_edit"),
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit Employee")
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        if (state.loading && emp == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        if (emp == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(state.error ?: "Employee not found.")
            }
            return@Scaffold
        }

        val visibleDocs = remember(state.documents, state.docFilter) {
            if (state.docFilter == "all") state.documents else state.documents.filter { it.category == state.docFilter }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            (localError ?: state.error)?.let { errMsg ->
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        errMsg,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
            state.message?.let { okMsg ->
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        okMsg,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            // Header Card
            Card(border = cardBorder(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(64.dp),
                    ) {
                        if (!emp.photoUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = emp.photoUrl,
                                contentDescription = emp.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize().clip(CircleShape),
                            )
                        } else {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Rounded.Person,
                                    contentDescription = null,
                                    modifier = Modifier.size(32.dp),
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(emp.name, style = MaterialTheme.typography.titleLarge)
                        Text(
                            listOfNotNull(
                                emp.code.takeIf { it.isNotBlank() },
                                emp.role.takeIf { it.isNotBlank() },
                                emp.department.takeIf { it.isNotBlank() },
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Surface(
                            color = if (emp.active) financeColors.incomeContainer else MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.extraSmall,
                        ) {
                            Text(
                                if (emp.active) "Active Staff" else "Inactive",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (emp.active) financeColors.income else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }

                    if (isAdmin && isOnline) {
                        IconButton(onClick = { avatarPicker.launch("image/*") }) {
                            Icon(Icons.Rounded.PhotoCamera, contentDescription = "Change staff photo")
                        }
                    }
                }
            }

            // Compensation & Official Info
            Card(border = cardBorder(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Employment & Pay", style = MaterialTheme.typography.titleSmall)
                    ProfileRow("Monthly Salary", Money.formatBDT(emp.monthlySalaryPaisa))
                    ProfileRow(
                        "Loan Limit",
                        if (emp.loanLimitPaisa > 0L) Money.formatBDT(emp.loanLimitPaisa) else "Unlimited",
                    )
                    ProfileRow("Branch", emp.branch.ifBlank { "—" })
                    ProfileRow("Joined", emp.joinedDate.takeIf { it.isNotBlank() }?.let { DhakaTime.formatShortDate(it) } ?: "—")
                    ProfileRow("Phone", emp.phone.ifBlank { "—" })
                    if (!emp.email.isNullOrBlank()) ProfileRow("Email", emp.email)
                }
            }

            // Identification & Banking Vault Details
            Card(border = cardBorder(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Identity & Banking", style = MaterialTheme.typography.titleSmall)
                    ProfileRow("NID", emp.nidNumber ?: "—")
                    if (!emp.passportNumber.isNullOrBlank()) ProfileRow("Passport", emp.passportNumber)
                    if (!emp.tinNumber.isNullOrBlank()) ProfileRow("TIN", emp.tinNumber)
                    if (!emp.bloodGroup.isNullOrBlank()) ProfileRow("Blood Group", emp.bloodGroup)
                    ProfileRow("Bank", emp.bankName ?: "—")
                    ProfileRow("Account No", emp.bankAccountNo ?: "—")
                    ProfileRow("bKash / Nagad", emp.bkashNagadNo ?: "—")
                    if (!emp.presentAddress.isNullOrBlank()) ProfileRow("Address", emp.presentAddress)
                    if (!emp.emergencyContactName.isNullOrBlank()) {
                        ProfileRow(
                            "Emergency Contact",
                            "${emp.emergencyContactName} (${emp.emergencyContactRelation.orEmpty()}) ${emp.emergencyContactPhone.orEmpty()}".trim(),
                        )
                    }
                    if (!emp.notes.isNullOrBlank()) ProfileRow("Notes", emp.notes)
                }
            }

            // Document Vault
            Card(border = cardBorder(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Document Vault (${state.documents.size})",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        if (isAdmin && isOnline) {
                            OutlinedButton(
                                onClick = { showUploadDialog = true },
                                modifier = Modifier.testTag("vault_upload_button"),
                            ) {
                                Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("Upload")
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FilterChip(
                            selected = state.docFilter == "all",
                            onClick = { onSelectDocFilter("all") },
                            label = { Text("All") },
                        )
                        DOC_CATEGORIES.forEach { (id, label) ->
                            FilterChip(
                                selected = state.docFilter == id,
                                onClick = { onSelectDocFilter(id) },
                                label = { Text(label) },
                            )
                        }
                    }

                    if (visibleDocs.isEmpty()) {
                        Text(
                            "No documents stored in this category.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        visibleDocs.forEach { doc ->
                            HorizontalDivider()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(doc.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    Text(
                                        "${DOC_CATEGORIES.firstOrNull { it.first == doc.category }?.second ?: doc.category} · ${doc.fileName} (${formatBytes(doc.size)})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(
                                    enabled = state.openingDocId != doc.id,
                                    onClick = {
                                        scope.launch {
                                            onDownloadDocument(emp.id, doc.id).onSuccess { (mime, bytes) ->
                                                val file = ReceiptMediaHelper.saveStreamToCacheFile(
                                                    context = context,
                                                    subdir = "vault_docs",
                                                    fileName = doc.fileName.ifBlank { "${doc.id}.bin" },
                                                    bytes = bytes,
                                                )
                                                val uri = FileProvider.getUriForFile(
                                                    context,
                                                    "${context.packageName}.fileprovider",
                                                    file,
                                                )
                                                val intent = Intent(Intent.ACTION_VIEW).apply {
                                                    setDataAndType(uri, mime.ifBlank { "*/*" })
                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                }
                                                runCatching { context.startActivity(intent) }
                                                    .onFailure {
                                                        localError = "No app installed to open ${doc.fileName}."
                                                    }
                                            }
                                        }
                                    },
                                    modifier = Modifier.testTag("vault_open_${doc.id}"),
                                ) {
                                    if (state.openingDocId == doc.id) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    } else {
                                        @Suppress("DEPRECATION")
                                        Icon(Icons.Rounded.OpenInNew, contentDescription = "Open document")
                                    }
                                }
                                if (isAdmin && isOnline) {
                                    IconButton(
                                        enabled = state.deletingDocId != doc.id,
                                        onClick = { pendingDocDelete = doc },
                                        modifier = Modifier.testTag("vault_delete_${doc.id}"),
                                    ) {
                                        Icon(
                                            Icons.Rounded.Delete,
                                            contentDescription = "Delete document",
                                            tint = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showEditDialog && emp != null) {
        EmployeeFormDialog(
            initial = emp,
            saving = state.savingEdit,
            onDismiss = { showEditDialog = false },
            onSubmit = { req ->
                onSaveEmployee(emp.id, req) {
                    showEditDialog = false
                }
            },
        )
    }

    if (showUploadDialog && emp != null) {
        VaultDocumentUploadDialog(
            uploading = state.uploadingDoc,
            onDismiss = { showUploadDialog = false },
            onSubmit = { req ->
                onUploadDocument(emp.id, req) {
                    showUploadDialog = false
                }
            },
        )
    }

    if (pendingDocDelete != null && emp != null) {
        val target = pendingDocDelete!!
        AlertDialog(
            onDismissRequest = { pendingDocDelete = null },
            title = { Text("Delete Document") },
            text = { Text("Remove \"${target.title}\" from ${emp.name}'s vault?") },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDocDelete = null
                        onDeleteDocument(emp.id, target.id)
                    },
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDocDelete = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun VaultDocumentUploadDialog(
    uploading: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (EmployeeDocumentUploadRequest) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var category by remember { mutableStateOf("nid_front") }
    var title by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var fileName by remember { mutableStateOf<String?>(null) }
    var dataUri by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                ReceiptMediaHelper.prepareFromUri(context, uri, MediaTarget.VAULT_OR_TRANSACTION).fold(
                    onSuccess = { prep ->
                        fileName = prep.name
                        dataUri = prep.dataUri
                        if (title.isBlank()) {
                            title = prep.name.substringBeforeLast('.')
                        }
                        error = null
                    },
                    onFailure = { err ->
                        error = err.message ?: "Unsupported or oversized file (10 MB max)."
                    },
                )
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Upload Vault Document") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Category", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    DOC_CATEGORIES.forEach { (id, label) ->
                        FilterChip(
                            selected = category == id,
                            onClick = { category = id },
                            label = { Text(label) },
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedButton(
                    onClick = { picker.launch(arrayOf("image/*", "application/pdf")) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = null)
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(fileName ?: "Select Image or PDF (≤ 10 MB)")
                }
                if (error != null) {
                    Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !uploading && dataUri != null && title.isNotBlank(),
                onClick = {
                    val data = dataUri ?: return@Button
                    onSubmit(
                        EmployeeDocumentUploadRequest(
                            category = category,
                            title = title.trim(),
                            fileData = data,
                            fileName = fileName,
                            notes = notes.trim(),
                        ),
                    )
                },
            ) {
                Text(if (uploading) "Uploading…" else "Upload")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun ProfileRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(modifier = Modifier.size(12.dp))
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    if (bytes < 1024L) return "$bytes B"
    if (bytes < 1024L * 1024L) return "${bytes / 1024L} KB"
    return String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
}
