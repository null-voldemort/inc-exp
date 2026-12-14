package com.example.ui.admin

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ExpenseArea
import com.example.data.model.ExpenseCategory
import com.example.data.model.ExpenseReseller
import com.example.data.model.ExpenseWorkflow
import com.example.data.model.IctPerson
import com.example.data.model.InventoryProduct
import com.example.data.model.PurchaseCompany
import com.example.ui.theme.cardBorder
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

private enum class ExpenseSetupTab(val label: String) {
    CATEGORIES("Categories"),
    AREAS("Areas"),
    RESELLERS("Resellers"),
    ICT_PEOPLE("ICT People"),
    COMPANIES("Suppliers"),
    PRODUCTS("Products"),
}

private data class ExpenseSetupDraft(
    val id: String = "",
    val name: String = "",
    val detail: String = "",
    val active: Boolean = true,
    val workflow: String = "",
)

@Composable
fun AdminExpenseSetupSection(
    state: AdminUiState,
    isOnline: Boolean,
    viewModel: AdminViewModel,
) {
    var selectedTab by remember { mutableStateOf(ExpenseSetupTab.CATEGORIES) }
    var showEditor by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf(ExpenseSetupDraft()) }
    var editorError by remember { mutableStateOf<String?>(null) }
    val json = remember { Json { ignoreUnknownKeys = true; prettyPrint = true } }

    fun addNew() {
        draft = ExpenseSetupDraft()
        editorError = null
        showEditor = true
    }

    fun edit(item: ExpenseSetupDraft) {
        draft = item
        editorError = null
        showEditor = true
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ExpenseSetupTab.entries.forEach { tab ->
                FilterChip(
                    selected = selectedTab == tab,
                    onClick = { selectedTab = tab },
                    label = { Text(tab.label) },
                    modifier = Modifier.testTag("expense_setup_tab_${tab.name.lowercase()}"),
                )
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(selectedTab.label, style = MaterialTheme.typography.titleMedium)
                        Text(
                            when (selectedTab) {
                                ExpenseSetupTab.CATEGORIES -> "Manage built-in and custom expense workflows."
                                ExpenseSetupTab.AREAS -> "Districts and areas used by reseller workflows."
                                ExpenseSetupTab.RESELLERS -> "Resellers are linked to an area."
                                ExpenseSetupTab.ICT_PEOPLE -> "Separate ICT Division directory; these are not employees."
                                ExpenseSetupTab.COMPANIES -> "Supplier companies for product purchases."
                                ExpenseSetupTab.PRODUCTS -> "Products and units. Stock is changed by saved purchases."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = viewModel::refreshExpenseSetup, enabled = isOnline && !state.loading) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh expense setup")
                    }
                    Button(
                        enabled = isOnline && !state.busy,
                        onClick = ::addNew,
                        modifier = Modifier.testTag("expense_setup_add_button"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("Add")
                    }
                }
            }

            when (selectedTab) {
                ExpenseSetupTab.CATEGORIES -> items(state.expenseCategories, key = { it.id }) { item ->
                    SetupCard(
                        title = item.name,
                        subtitle = "${item.systemKey} · ${item.workflow.steps.size} workflow steps · ${if (item.active) "Active" else "Archived"}",
                        onEdit = {
                            edit(
                                ExpenseSetupDraft(
                                    id = item.id,
                                    name = item.name,
                                    active = item.active,
                                    workflow = json.encodeToString(ExpenseWorkflow.serializer(), item.workflow),
                                ),
                            )
                        },
                        enabled = isOnline,
                    )
                }
                ExpenseSetupTab.AREAS -> items(state.expenseAreas, key = { it.id }) { item ->
                    SetupCard(item.name, if (item.active) "Active" else "Archived", { edit(item.toDraft()) }, isOnline)
                }
                ExpenseSetupTab.RESELLERS -> items(state.expenseResellers, key = { it.id }) { item ->
                    SetupCard(item.name, "${item.areaName.ifBlank { item.areaId }} · ${if (item.active) "Active" else "Archived"}", { edit(item.toDraft()) }, isOnline)
                }
                ExpenseSetupTab.ICT_PEOPLE -> items(state.ictPeople, key = { it.id }) { item ->
                    SetupCard(item.name, "${item.department} · ${if (item.active) "Active" else "Archived"}", { edit(item.toDraft()) }, isOnline)
                }
                ExpenseSetupTab.COMPANIES -> items(state.purchaseCompanies, key = { it.id }) { item ->
                    SetupCard(item.name, if (item.active) "Active" else "Archived", { edit(item.toDraft()) }, isOnline)
                }
                ExpenseSetupTab.PRODUCTS -> items(state.inventoryProducts, key = { it.id }) { item ->
                    SetupCard(item.name, "${item.unit} · On hand: ${item.quantityOnHand} · ${if (item.active) "Active" else "Archived"}", { edit(item.toDraft()) }, isOnline)
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    if (showEditor) {
        ExpenseSetupEditor(
            tab = selectedTab,
            draft = draft,
            busy = state.busy,
            error = editorError,
            areas = state.expenseAreas,
            ictDepartments = state.departments.filter { it.division == "ict" && it.active },
            onDraftChange = { draft = it },
            onDismiss = { showEditor = false },
            onSave = {
                val cleanName = draft.name.trim()
                if (cleanName.isBlank()) {
                    editorError = "Name is required."
                    return@ExpenseSetupEditor
                }
                editorError = null
                if (selectedTab == ExpenseSetupTab.RESELLERS && draft.detail.isBlank()) {
                    editorError = "Choose an area for this reseller."
                    return@ExpenseSetupEditor
                }
                if (selectedTab == ExpenseSetupTab.ICT_PEOPLE && draft.detail.isBlank()) {
                    editorError = "Choose an ICT Division department."
                    return@ExpenseSetupEditor
                }
                val done = { showEditor = false }
                when (selectedTab) {
                    ExpenseSetupTab.CATEGORIES -> {
                        if (draft.id.isBlank()) {
                            viewModel.createExpenseCategory(cleanName, done)
                        } else {
                            val workflow = try {
                                json.decodeFromString<ExpenseWorkflow>(draft.workflow)
                            } catch (t: Throwable) {
                                editorError = "Workflow JSON is invalid: ${t.message ?: "check the JSON structure"}"
                                return@ExpenseSetupEditor
                            }
                            viewModel.updateExpenseCategory(
                                draft.id,
                                com.example.data.model.ExpenseCategoryUpdateRequest(
                                    name = cleanName,
                                    active = draft.active,
                                    workflow = workflow,
                                ),
                                done,
                            )
                        }
                    }
                    ExpenseSetupTab.AREAS -> if (draft.id.isBlank()) viewModel.createExpenseArea(cleanName, done)
                        else viewModel.updateExpenseArea(draft.id, com.example.data.model.ExpenseAreaUpdateRequest(cleanName, draft.active), done)
                    ExpenseSetupTab.RESELLERS -> if (draft.id.isBlank()) viewModel.createExpenseReseller(draft.detail, cleanName, done)
                        else viewModel.updateExpenseReseller(draft.id, com.example.data.model.ExpenseResellerUpdateRequest(draft.detail, cleanName, draft.active), done)
                    ExpenseSetupTab.ICT_PEOPLE -> if (draft.id.isBlank()) viewModel.createIctPerson(draft.detail, cleanName, done)
                        else viewModel.updateIctPerson(draft.id, com.example.data.model.IctPersonUpdateRequest(draft.detail, cleanName, draft.active), done)
                    ExpenseSetupTab.COMPANIES -> if (draft.id.isBlank()) viewModel.createPurchaseCompany(cleanName, done)
                        else viewModel.updatePurchaseCompany(draft.id, com.example.data.model.PurchaseCompanyUpdateRequest(cleanName, draft.active), done)
                    ExpenseSetupTab.PRODUCTS -> if (draft.id.isBlank()) viewModel.createInventoryProduct(cleanName, draft.detail.ifBlank { "pcs" }, done)
                        else viewModel.updateInventoryProduct(draft.id, com.example.data.model.InventoryProductUpdateRequest(cleanName, draft.detail.ifBlank { "pcs" }, draft.active), done)
                }
            },
        )
    }
}

@Composable
private fun SetupCard(title: String, subtitle: String, onEdit: () -> Unit, enabled: Boolean) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        border = cardBorder(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onEdit, enabled = enabled) {
                Icon(Icons.Rounded.Edit, contentDescription = "Edit $title")
            }
        }
    }
}

@Composable
private fun ExpenseSetupEditor(
    tab: ExpenseSetupTab,
    draft: ExpenseSetupDraft,
    busy: Boolean,
    error: String?,
    areas: List<ExpenseArea>,
    ictDepartments: List<com.example.data.model.DepartmentRecord>,
    onDraftChange: (ExpenseSetupDraft) -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
) {
    val isEdit = draft.id.isNotBlank()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${if (isEdit) "Edit" else "Add"} ${tab.label.removeSuffix("s")}") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = draft.name,
                    onValueChange = { onDraftChange(draft.copy(name = it)) },
                    label = { Text(if (tab == ExpenseSetupTab.CATEGORIES) "Category name" else "Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                when (tab) {
                    ExpenseSetupTab.RESELLERS -> {
                        Text("Choose area", style = MaterialTheme.typography.labelMedium)
                        Column(modifier = Modifier.height(120.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            areas.forEach { area ->
                                FilterChip(
                                    selected = draft.detail == area.id,
                                    onClick = { onDraftChange(draft.copy(detail = area.id)) },
                                    label = { Text(area.name + if (!area.active) " (archived)" else "") },
                                )
                            }
                        }
                    }
                    ExpenseSetupTab.ICT_PEOPLE -> {
                        Text("Choose ICT Division department", style = MaterialTheme.typography.labelMedium)
                        Column(modifier = Modifier.height(120.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            ictDepartments.forEach { department ->
                                FilterChip(
                                    selected = draft.detail == department.name,
                                    onClick = { onDraftChange(draft.copy(detail = department.name)) },
                                    label = { Text(department.name) },
                                )
                            }
                        }
                    }
                    ExpenseSetupTab.PRODUCTS -> OutlinedTextField(
                        value = draft.detail,
                        onValueChange = { onDraftChange(draft.copy(detail = it)) },
                        label = { Text("Unit (e.g. pcs, box, kg)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    ExpenseSetupTab.CATEGORIES -> if (isEdit) {
                        Text("Workflow configuration (JSON)", style = MaterialTheme.typography.labelMedium)
                        OutlinedTextField(
                            value = draft.workflow,
                            onValueChange = { onDraftChange(draft.copy(workflow = it)) },
                            label = { Text("Workflow JSON") },
                            minLines = 6,
                            maxLines = 12,
                            modifier = Modifier.fillMaxWidth(),
                            textStyle = MaterialTheme.typography.bodySmall,
                        )
                        Text(
                            "Edit the complete server workflow schema. Keep version, effect and steps valid; entry forms use this configuration.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    else -> Unit
                }
                if (isEdit) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Active")
                        Switch(checked = draft.active, onCheckedChange = { onDraftChange(draft.copy(active = it)) })
                    }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(onClick = onSave, enabled = !busy && draft.name.isNotBlank()) {
                Text(if (busy) "Saving…" else "Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text("Cancel") } },
    )
}

private fun ExpenseArea.toDraft() = ExpenseSetupDraft(id = id, name = name, active = active)
private fun ExpenseReseller.toDraft() = ExpenseSetupDraft(id = id, name = name, detail = areaId, active = active)
private fun IctPerson.toDraft() = ExpenseSetupDraft(id = id, name = name, detail = department, active = active)
private fun PurchaseCompany.toDraft() = ExpenseSetupDraft(id = id, name = name, active = active)
private fun InventoryProduct.toDraft() = ExpenseSetupDraft(id = id, name = name, detail = unit, active = active)
