package com.example.ui.admin

import com.example.ui.components.webTextFieldColors
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import com.example.ui.components.WebDropdownField
import com.example.ui.components.WebOption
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
    var expandedTabs by remember { mutableStateOf(setOf(ExpenseSetupTab.CATEGORIES, ExpenseSetupTab.AREAS, ExpenseSetupTab.COMPANIES, ExpenseSetupTab.PRODUCTS)) }
    var showEditor by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf(ExpenseSetupDraft()) }
    var editorError by remember { mutableStateOf<String?>(null) }
    val json = remember { Json { ignoreUnknownKeys = true; prettyPrint = true } }

    fun addNew(tab: ExpenseSetupTab) {
        selectedTab = tab
        draft = ExpenseSetupDraft()
        editorError = null
        showEditor = true
    }

    fun edit(tab: ExpenseSetupTab, item: ExpenseSetupDraft) {
        selectedTab = tab
        draft = item
        editorError = null
        showEditor = true
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Expense master data", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("Expand a group to manage the lists used by expense workflows.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = { expandedTabs = ExpenseSetupTab.entries.toSet() }) { Text("Expand all") }
            TextButton(onClick = { expandedTabs = emptySet() }) { Text("Collapse") }
            IconButton(onClick = viewModel::refreshExpenseSetup, enabled = isOnline && !state.loading) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh expense setup")
            }
        }
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            ExpenseSetupTab.entries.forEach { tab ->
                val count = when (tab) {
                    ExpenseSetupTab.CATEGORIES -> state.expenseCategories.size
                    ExpenseSetupTab.AREAS -> state.expenseAreas.size
                    ExpenseSetupTab.RESELLERS -> state.expenseResellers.size
                    ExpenseSetupTab.ICT_PEOPLE -> state.ictPeople.size
                    ExpenseSetupTab.COMPANIES -> state.purchaseCompanies.size
                    ExpenseSetupTab.PRODUCTS -> state.inventoryProducts.size
                }
                item(key = "expense_setup_header_${tab.name}") {
                    ExpenseSetupGroupHeader(
                        title = tab.label,
                        count = count,
                        hint = when (tab) {
                            ExpenseSetupTab.CATEGORIES -> "Built-in and custom expense forms"
                            ExpenseSetupTab.AREAS -> "Districts and areas for reseller workflows"
                            ExpenseSetupTab.RESELLERS -> "Resellers assigned to areas"
                            ExpenseSetupTab.ICT_PEOPLE -> "ICT Division directory, separate from employees"
                            ExpenseSetupTab.COMPANIES -> "Supplier companies on invoices"
                            ExpenseSetupTab.PRODUCTS -> "Products and current stock on hand"
                        },
                        expanded = tab in expandedTabs,
                        onToggle = { expandedTabs = if (tab in expandedTabs) expandedTabs - tab else expandedTabs + tab },
                        onAdd = { addNew(tab) },
                        addEnabled = isOnline && !state.busy,
                    )
                }
                if (tab in expandedTabs) {
                    when (tab) {
                        ExpenseSetupTab.CATEGORIES -> items(state.expenseCategories, key = { "category_${it.id}" }) { item ->
                            SetupCard(
                                title = item.name,
                                subtitle = "${item.systemKey} · ${item.workflow.steps.size} steps · ${if (item.active) "Active" else "Archived"}",
                                onEdit = { edit(tab, ExpenseSetupDraft(id = item.id, name = item.name, active = item.active, workflow = json.encodeToString(ExpenseWorkflow.serializer(), item.workflow))) },
                                enabled = isOnline,
                            )
                        }
                        ExpenseSetupTab.AREAS -> items(state.expenseAreas, key = { "area_${it.id}" }) { item ->
                            SetupCard(item.name, if (item.active) "Active" else "Archived", { edit(tab, item.toDraft()) }, isOnline)
                        }
                        ExpenseSetupTab.RESELLERS -> {
                            if (state.expenseAreas.isEmpty()) item { SetupEmptyHint("Add an area first, then add resellers inside it.") }
                            state.expenseAreas.forEach { area ->
                                val children = state.expenseResellers.filter { it.areaId == area.id }
                                item(key = "reseller_area_${area.id}") {
                                    Text("${area.name} · ${children.size} reseller${if (children.size == 1) "" else "s"}", modifier = Modifier.padding(start = 12.dp, top = 4.dp, bottom = 2.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                                }
                                items(children, key = { "reseller_${it.id}" }) { reseller ->
                                    SetupCard(reseller.name, if (reseller.active) "${area.name} · Active" else "${area.name} · Archived", { edit(tab, reseller.toDraft()) }, isOnline, indent = true)
                                }
                            }
                        }
                        ExpenseSetupTab.ICT_PEOPLE -> {
                            val grouped = state.ictPeople.groupBy { it.department }.toSortedMap()
                            if (grouped.isEmpty()) item { SetupEmptyHint("No ICT people yet. Add a person and assign an ICT Division department.") }
                            grouped.forEach { (department, people) ->
                                item(key = "ict_department_$department") {
                                    Text(department, modifier = Modifier.padding(start = 12.dp, top = 4.dp, bottom = 2.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                                }
                                items(people, key = { "ict_person_${it.id}" }) { person ->
                                    SetupCard(person.name, if (person.active) "Active · ICT Division" else "Archived · ICT Division", { edit(tab, person.toDraft()) }, isOnline, indent = true)
                                }
                            }
                        }
                        ExpenseSetupTab.COMPANIES -> items(state.purchaseCompanies, key = { "company_${it.id}" }) { item ->
                            SetupCard(item.name, if (item.active) "Active" else "Archived", { edit(tab, item.toDraft()) }, isOnline)
                        }
                        ExpenseSetupTab.PRODUCTS -> items(state.inventoryProducts, key = { "product_${it.id}" }) { item ->
                            SetupCard(item.name, "${item.unit} · On hand: ${item.quantityOnHand} · ${if (item.active) "Active" else "Archived"}", { edit(tab, item.toDraft()) }, isOnline)
                        }
                    }
                    if (count == 0) item { SetupEmptyHint("No ${tab.label.lowercase()} yet. Use Add to create the first one.") }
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
                                editorError = "The workflow configuration could not be saved: ${t.message ?: "check the configured steps"}"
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
private fun ExpenseSetupGroupHeader(
    title: String,
    count: Int,
    hint: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    onAdd: () -> Unit,
    addEnabled: Boolean,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        border = cardBorder(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(if (expanded) "⌄" else "›", modifier = Modifier.clickable(onClick = onToggle), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.titleLarge)
            Column(modifier = Modifier.weight(1f).clickable(onClick = onToggle)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(count.toString(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            IconButton(onClick = onAdd, enabled = addEnabled) {
                Icon(Icons.Rounded.Add, contentDescription = "Add to $title", tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun SetupEmptyHint(message: String) {
    Text(message, modifier = Modifier.fillMaxWidth().padding(start = 14.dp, top = 6.dp, bottom = 8.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun SetupCard(title: String, subtitle: String, onEdit: () -> Unit, enabled: Boolean, indent: Boolean = false) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(start = if (indent) 18.dp else 0.dp),
        shape = MaterialTheme.shapes.small,
        border = cardBorder(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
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
    val json = remember { Json { ignoreUnknownKeys = true; prettyPrint = true } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${if (isEdit) "Edit" else "Add"} ${tab.label.removeSuffix("s")}") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 640.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
            colors = webTextFieldColors(),
                    value = draft.name,
                    onValueChange = { onDraftChange(draft.copy(name = it)) },
                    label = { Text(if (tab == ExpenseSetupTab.CATEGORIES) "Category name" else "Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                when (tab) {
                    ExpenseSetupTab.RESELLERS -> {
                        WebDropdownField(
                            value = draft.detail,
                            options = areas.map { area -> WebOption(area.id, area.name, if (area.active) "Active area" else "Archived area") },
                            onValueChange = { onDraftChange(draft.copy(detail = it)) },
                            placeholder = "Choose an area",
                            label = "Area",
                            enabled = !busy,
                            searchable = areas.size > 8,
                        )
                    }
                    ExpenseSetupTab.ICT_PEOPLE -> {
                        WebDropdownField(
                            value = draft.detail,
                            options = ictDepartments.map { department -> WebOption(department.name, department.name, "ICT Division") },
                            onValueChange = { onDraftChange(draft.copy(detail = it)) },
                            placeholder = "Choose an ICT Division department",
                            label = "Department",
                            enabled = !busy,
                            searchable = ictDepartments.size > 8,
                        )
                    }
                    ExpenseSetupTab.PRODUCTS -> OutlinedTextField(
            colors = webTextFieldColors(),
                        value = draft.detail,
                        onValueChange = { onDraftChange(draft.copy(detail = it)) },
                        label = { Text("Unit (e.g. pcs, box, kg)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    ExpenseSetupTab.CATEGORIES -> if (isEdit) {
                        val workflowJson = remember(draft.workflow) {
                            runCatching { json.decodeFromString<ExpenseWorkflow>(draft.workflow) }.getOrNull()
                        }
                        Text("Visual workflow builder", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Configure the same steps, options, dependencies, payment channels and save behavior used by the web app.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (workflowJson == null) {
                            Text(
                                "This saved workflow could not be opened. Refresh the category before editing it.",
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        } else {
                            ExpenseWorkflowVisualEditor(
                                workflow = workflowJson,
                                onChange = { updated -> onDraftChange(draft.copy(workflow = json.encodeToString(ExpenseWorkflow.serializer(), updated))) },
                                enabled = !busy,
                                modifier = Modifier.height(520.dp),
                            )
                        }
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
