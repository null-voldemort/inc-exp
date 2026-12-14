package com.example.ui.admin

import com.example.ui.components.webTextFieldColors
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ExpenseWorkflow
import com.example.data.model.ExpenseWorkflowFilterBy
import com.example.data.model.ExpenseWorkflowLedger
import com.example.data.model.ExpenseWorkflowOption
import com.example.data.model.ExpenseWorkflowShowWhen
import com.example.data.model.ExpenseWorkflowStep
import com.example.ui.components.WebDropdownField
import com.example.ui.components.WebOption

private val workflowKinds = listOf(
    "text" to "Short text",
    "textarea" to "Long text",
    "number" to "Number",
    "date" to "Date",
    "month" to "Month",
    "choice" to "Fixed choices",
    "lookup" to "Pick from a list",
    "lineItems" to "Item rows (product, quantity, price)",
    "payment" to "Payment channel",
    "fund" to "Fund source",
    "remarks" to "Remarks",
    "amount" to "Amount",
)
private val workflowSources = listOf(
    "departments" to "Departments / offices",
    "ictDepartments" to "ICT Division departments",
    "employees" to "Employees",
    "ictPeople" to "ICT Division people (not employees)",
    "areas" to "Reseller areas",
    "resellers" to "Resellers",
    "rentItems" to "Rent items",
    "companies" to "Supplier companies",
    "products" to "Products",
)
private val workflowEffects = listOf(
    "none" to "Ledger entry only",
    "salary" to "Also record an employee salary payment",
    "loan_issue" to "Also issue an employee loan",
    "rent" to "Also record a rent payment",
    "stock_in" to "Also add purchased items to product stock",
)
private val workflowRoles = listOf(
    "department" to "Department / office",
    "employee" to "Employee",
    "ictPerson" to "ICT Division person",
    "area" to "Area",
    "reseller" to "Reseller",
    "rentItem" to "Rent item",
    "rentType" to "Rent type",
    "month" to "Payment month",
    "billMonth" to "Bill month",
    "company" to "Supplier",
    "invoiceNo" to "Invoice number",
    "invoiceDate" to "Invoice date",
    "division" to "Division",
    "lineItems" to "Purchased items",
    "payee" to "Paid to",
)
private val requiredKinds = setOf("text", "textarea", "number", "date", "month", "choice", "lookup", "remarks")

@Composable
fun ExpenseWorkflowVisualEditor(
    workflow: ExpenseWorkflow,
    onChange: (ExpenseWorkflow) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val steps = workflow.steps
    val kindOptions = remember { workflowKinds.map { WebOption(it.first, it.second) } }
    val sourceOptions = remember { workflowSources.map { WebOption(it.first, it.second) } }
    val effectOptions = remember { workflowEffects.map { WebOption(it.first, it.second) } }

    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Card(
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("What happens when this expense is saved", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                WebDropdownField(
                    value = workflow.effect,
                    options = effectOptions,
                    onValueChange = { onChange(workflow.copy(effect = it)) },
                    placeholder = "Choose save behavior",
                    label = "Save behavior",
                    enabled = enabled,
                    searchable = false,
                )
                Text("Built-in categories keep their server-defined save behavior. Custom categories can use any supported effect.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
            colors = webTextFieldColors(),
                    value = workflow.ledger?.department.orEmpty(),
                    onValueChange = { value -> onChange(workflow.copy(ledger = ledgerCopy(workflow.ledger, department = value))) },
                    enabled = enabled,
                    label = { Text("Fixed ledger department (optional)") },
                    placeholder = { Text("Use a department / area / rent item step instead") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.small,
                )
                OutlinedTextField(
            colors = webTextFieldColors(),
                    value = workflow.ledger?.counterparty.orEmpty(),
                    onValueChange = { value -> onChange(workflow.copy(ledger = ledgerCopy(workflow.ledger, counterparty = value))) },
                    enabled = enabled,
                    label = { Text("Fixed ledger payee (optional)") },
                    placeholder = { Text("Leave empty to use an answer") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.small,
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Text("Workflow steps (${steps.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text("Add, reorder, and configure each screen shown during expense entry.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Button(
                enabled = enabled && steps.size < 40,
                onClick = {
                    val key = uniqueWorkflowKey("new_step", steps)
                    onChange(workflow.copy(steps = steps + ExpenseWorkflowStep(key = key, label = "New step", kind = "text")))
                },
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Text("Add step")
            }
        }

        steps.forEachIndexed { index, step ->
            val update: (ExpenseWorkflowStep) -> Unit = { changed -> onChange(workflow.copy(steps = workflow.steps.mapIndexed { i, old -> if (i == index) changed else old })) }
            val earlier = steps.take(index)
            val allowedRoles = rolesFor(step).filter { role -> steps.none { it.role == role && it.key != step.key } || step.role == role }
            val filterOptions = buildList {
                add(WebOption("", "Show the whole list"))
                val parentSource = when (step.source) {
                    "employees" -> "departments"
                    "ictPeople" -> "ictDepartments"
                    "resellers" -> "areas"
                    else -> null
                }
                if (parentSource != null) {
                    earlier.filter { it.kind == "lookup" && it.source == parentSource }.forEach { parent ->
                        val desc = when (step.source) {
                            "employees" -> "Only employees in “${parent.label}”"
                            "ictPeople" -> "Only ICT people in “${parent.label}”"
                            else -> "Only resellers in “${parent.label}”"
                        }
                        add(WebOption(parent.key, desc))
                    }
                }
            }
            val showWhenOptions = buildList {
                add(WebOption("", "Always ask"))
                earlier.filter { it.kind in setOf("choice", "lookup", "text", "month", "date", "number") }.forEach { add(WebOption(it.key, it.label)) }
            }

            Card(
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            ) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Card(
                            shape = MaterialTheme.shapes.small,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        ) {
                            Text("${index + 1}", modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp), color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                        }
                        Column(Modifier.weight(1f).padding(start = 8.dp)) {
                            Text(step.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            Text("Key: ${step.key}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(enabled = enabled && index > 0, onClick = {
                            val reordered = steps.toMutableList().apply { add(index - 1, removeAt(index)) }
                            onChange(workflow.copy(steps = reordered))
                        }) { Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move step up") }
                        IconButton(enabled = enabled && index < steps.lastIndex, onClick = {
                            val reordered = steps.toMutableList().apply { add(index + 1, removeAt(index)) }
                            onChange(workflow.copy(steps = reordered))
                        }) { Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move step down") }
                        IconButton(enabled = enabled, onClick = {
                            val removedKey = step.key
                            val remaining = steps.filterNot { it.key == removedKey }.map { s ->
                                s.copy(
                                    filterBy = s.filterBy?.takeUnless { it.step == removedKey },
                                    showWhen = s.showWhen?.takeUnless { it.step == removedKey },
                                )
                            }
                            onChange(workflow.copy(steps = remaining))
                        }) { Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove step", tint = MaterialTheme.colorScheme.error) }
                    }
                    OutlinedTextField(
            colors = webTextFieldColors(),
                        value = step.label,
                        onValueChange = { update(step.copy(label = it)) },
                        enabled = enabled,
                        label = { Text("Step label") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.small,
                    )
                    OutlinedTextField(
            colors = webTextFieldColors(),
                        value = step.key,
                        onValueChange = { update(step.copy(key = it.lowercase().replace(Regex("[^a-z0-9_]"), "_"))) },
                        enabled = enabled,
                        label = { Text("Answer key") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.small,
                    )
                    WebDropdownField(
                        value = step.kind,
                        options = kindOptions,
                        onValueChange = { kind -> update(stepForKind(step, kind)) },
                        placeholder = "Choose step type",
                        label = "Step type",
                        enabled = enabled,
                        searchable = true,
                    )
                    if (step.kind == "lookup") {
                        WebDropdownField(
                            value = step.source.orEmpty(),
                            options = sourceOptions,
                            onValueChange = { source -> update(step.copy(source = source, filterBy = null, role = null)) },
                            placeholder = "Choose the list source",
                            label = "List comes from",
                            enabled = enabled,
                            searchable = true,
                        )
                    }
                    if (allowedRoles.isNotEmpty() || step.role != null) {
                        WebDropdownField(
                            value = step.role.orEmpty(),
                            options = listOf(WebOption("", "Just record the answer")) + allowedRoles.mapNotNull { role -> workflowRoles.firstOrNull { it.first == role }?.let { WebOption(it.first, it.second) } },
                            onValueChange = { role -> update(step.copy(role = role.ifBlank { null })) },
                            placeholder = "Just record the answer",
                            label = "Meaning for the ledger",
                            enabled = enabled,
                            searchable = true,
                        )
                    }
                    if (step.kind == "lookup" && filterOptions.size > 1) {
                        WebDropdownField(
                            value = step.filterBy?.step.orEmpty(),
                            options = filterOptions,
                            onValueChange = { parent -> update(step.copy(filterBy = parent.takeIf { it.isNotBlank() }?.let { ExpenseWorkflowFilterBy(step = it, match = if (step.source == "resellers") "area" else "department") })) },
                            placeholder = "Show the whole list",
                            label = "Narrow the list by",
                            enabled = enabled,
                        )
                    }
                    if (step.kind == "choice") {
                        val rentTypes = step.optionsFrom == "rentTypes"
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Checkbox(checked = rentTypes, onCheckedChange = { checked -> update(if (checked) step.copy(optionsFrom = "rentTypes", options = null) else step.copy(optionsFrom = null, options = emptyList())) }, enabled = enabled)
                            Column(Modifier.weight(1f)) {
                                Text("Use regular / urgent from selected rent item", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                                Text("This option is for a rent type choice linked to a Rent Item step.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (!rentTypes) {
                            val optionsText = step.options.orEmpty().joinToString("\n") { if (it.value == it.label) it.value else "${it.value} = ${it.label}" }
                            OutlinedTextField(
            colors = webTextFieldColors(),
                                value = optionsText,
                                onValueChange = { raw -> update(step.copy(options = parseWorkflowOptions(raw))) },
                                enabled = enabled,
                                label = { Text("Choices — one per line") },
                                placeholder = { Text("Cash\nBank transfer\nmobile = Mobile Banking") },
                                supportingText = { Text("Use “value = label” when the stored value should differ from what users see.") },
                                minLines = 3,
                                maxLines = 6,
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.small,
                            )
                        }
                    }
                    if (step.kind == "payment") {
                        Text("Allowed payment channels", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("cash" to "Cash", "bank" to "Bank", "mobile" to "Mobile").forEach { (id, label) ->
                                FilterChip(
                                    selected = (step.channels ?: listOf("cash", "bank", "mobile")).contains(id),
                                    onClick = {
                                        val current = step.channels ?: listOf("cash", "bank", "mobile")
                                        val next = if (current.contains(id)) current - id else current + id
                                        if (next.isNotEmpty()) update(step.copy(channels = listOf("cash", "bank", "mobile").filter { it in next }))
                                    },
                                    enabled = enabled,
                                    label = { Text(label) },
                                )
                            }
                        }
                        Text("A single allowed channel is selected automatically during entry.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (step.kind == "amount") {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = step.prefill == "rentAmount", onCheckedChange = { update(step.copy(prefill = if (it) "rentAmount" else null)) }, enabled = enabled)
                            Text("Start with the selected rent item's configured amount", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    if (earlier.isNotEmpty()) {
                        WebDropdownField(
                            value = step.showWhen?.step.orEmpty(),
                            options = showWhenOptions,
                            onValueChange = { parent -> update(step.copy(showWhen = parent.takeIf { it.isNotBlank() }?.let { ExpenseWorkflowShowWhen(step = it, equals = step.showWhen?.equals) })) },
                            placeholder = "Always ask",
                            label = "Show only when",
                            enabled = enabled,
                        )
                        if (step.showWhen != null) {
                            OutlinedTextField(
            colors = webTextFieldColors(),
                                value = step.showWhen?.equals.orEmpty().joinToString(", "),
                                onValueChange = { raw -> update(step.copy(showWhen = step.showWhen?.copy(equals = raw.split(',', '\n').map { it.trim() }.filter { it.isNotBlank() }.take(20)))) },
                                enabled = enabled,
                                label = { Text("Only when answer is one of (comma separated)") },
                                placeholder = { Text("Leave empty to show when answered") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.small,
                            )
                        }
                    }
                    OutlinedTextField(
            colors = webTextFieldColors(),
                        value = step.help.orEmpty(),
                        onValueChange = { update(step.copy(help = it.takeIf { text -> text.isNotBlank() })) },
                        enabled = enabled,
                        label = { Text("Hint shown under the question (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.small,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (step.kind in requiredKinds) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Checkbox(checked = step.required != false, onCheckedChange = { update(step.copy(required = if (it) null else false)) }, enabled = enabled)
                                Text("Required", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        if (index > 0) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Checkbox(checked = step.together == true, onCheckedChange = { update(step.copy(together = it.takeIf { value -> value })) }, enabled = enabled)
                                Text("Same screen as previous", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }

        val problems = workflowProblems(workflow)
        if (problems.isNotEmpty()) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer), shape = MaterialTheme.shapes.small) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Please fix the workflow", color = MaterialTheme.colorScheme.onErrorContainer, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                    problems.forEach { Text("• $it", color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
        Card(
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("What the person will be asked", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                steps.forEachIndexed { i, step ->
                    Text("${i + 1}. ${step.label} — ${workflowKinds.firstOrNull { it.first == step.kind }?.second ?: step.kind}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(workflowEffects.firstOrNull { it.first == workflow.effect }?.second.orEmpty(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
        }
        Spacer(Modifier.height(2.dp))
    }
}

private fun ledgerCopy(current: ExpenseWorkflowLedger?, department: String? = null, counterparty: String? = null): ExpenseWorkflowLedger {
    val dept = department ?: current?.department
    val party = counterparty ?: current?.counterparty
    return ExpenseWorkflowLedger(department = dept?.takeIf { it.isNotBlank() }, counterparty = party?.takeIf { it.isNotBlank() })
}

private fun uniqueWorkflowKey(base: String, steps: List<ExpenseWorkflowStep>): String {
    var candidate = base
    var i = 2
    val existing = steps.map { it.key }.toSet()
    while (candidate in existing) candidate = "${base}_$i".also { i++ }
    return candidate
}

private fun stepForKind(step: ExpenseWorkflowStep, kind: String): ExpenseWorkflowStep {
    return when (kind) {
        "lookup" -> step.copy(kind = kind, source = step.source ?: "departments", role = null, options = null, optionsFrom = null)
        "lineItems" -> step.copy(kind = kind, source = "products", role = "lineItems", options = null, optionsFrom = null)
        "choice" -> step.copy(kind = kind, source = null, role = null, options = step.options ?: emptyList(), optionsFrom = null)
        "payment" -> step.copy(kind = kind, source = null, role = null, channels = step.channels ?: listOf("cash", "bank", "mobile"), options = null, optionsFrom = null)
        else -> step.copy(kind = kind, source = null, role = null, options = null, optionsFrom = null, channels = null, filterBy = null)
    }
}

private fun parseWorkflowOptions(raw: String): List<ExpenseWorkflowOption> = raw.split('\n').mapNotNull { line ->
    val clean = line.trim()
    if (clean.isBlank()) null else {
        val at = clean.indexOf('=')
        if (at < 0) ExpenseWorkflowOption(value = clean, label = clean)
        else ExpenseWorkflowOption(value = clean.substring(0, at).trim(), label = clean.substring(at + 1).trim())
    }
}.filter { it.value.isNotBlank() && it.label.isNotBlank() }.take(50)

private fun rolesFor(step: ExpenseWorkflowStep): List<String> {
    return when (step.kind) {
        "lookup" -> (when (step.source) {
            "departments", "ictDepartments" -> listOf("department")
            "employees" -> listOf("employee")
            "ictPeople" -> listOf("ictPerson")
            "areas" -> listOf("area")
            "resellers" -> listOf("reseller")
            "rentItems" -> listOf("rentItem")
            "companies" -> listOf("company")
            else -> emptyList()
        } + "payee")
        "choice" -> listOf("rentType", "division")
        "month" -> listOf("month", "billMonth")
        "text" -> listOf("invoiceNo", "payee")
        "date" -> listOf("invoiceDate")
        "lineItems" -> listOf("lineItems")
        else -> emptyList()
    }
}

private fun workflowProblems(workflow: ExpenseWorkflow): List<String> {
    val steps = workflow.steps
    val problems = mutableListOf<String>()
    if (steps.isEmpty()) problems += "Add at least one step."
    if (steps.size > 40) problems += "A workflow can have at most 40 steps."
    val duplicateKeys = steps.groupBy { it.key }.filterValues { it.size > 1 }.keys
    if (duplicateKeys.isNotEmpty()) problems += "Step keys must be unique."
    steps.forEachIndexed { index, step ->
        if (step.label.trim().length < 2) problems += "Step ${index + 1} needs a label of at least 2 characters."
        if (!Regex("^[a-z][a-z0-9_]{0,39}$").matches(step.key)) problems += "“${step.label}” has an invalid answer key."
        if (step.kind == "lookup" && step.source.isNullOrBlank()) problems += "Choose a list source for “${step.label}”."
        if (step.kind == "choice" && step.optionsFrom != "rentTypes" && step.options.orEmpty().isEmpty()) problems += "Add at least one choice for “${step.label}”."
        if (step.kind == "choice" && step.role == "rentType" && step.optionsFrom != "rentTypes" && step.options.orEmpty().any { it.value !in setOf("regular", "urgent") }) problems += "Rent type values must be regular and urgent."
        if (step.kind == "choice" && step.role == "division" && step.options.orEmpty().any { it.value !in setOf("ict_division", "reseller") }) problems += "Division values must be ict_division and reseller."
        step.role?.let { role -> if (role !in rolesFor(step)) problems += "“${step.label}” cannot use the selected ledger meaning with this step type / list source." }
        if (step.kind == "payment" && step.channels.orEmpty().ifEmpty { listOf("cash", "bank", "mobile") }.isEmpty()) problems += "Allow at least one payment channel."
        step.filterBy?.let { f ->
            val parentIndex = steps.indexOfFirst { it.key == f.step }
            if (parentIndex !in 0 until index) problems += "“${step.label}” can only be narrowed by an earlier step."
            else {
                val parent = steps[parentIndex]
                val allowed = (step.source == "employees" && parent.source == "departments") ||
                    (step.source == "ictPeople" && parent.source == "ictDepartments") ||
                    (step.source == "resellers" && parent.source == "areas")
                if (!allowed) problems += "“${step.label}” has an incompatible parent filter."
            }
        }
        step.showWhen?.let { s -> if (steps.indexOfFirst { it.key == s.step } !in 0 until index) problems += "“${step.label}” depends on a step that must appear above it." }
    }
    fun count(kind: String) = steps.count { it.kind == kind }
    if (count("fund") != 1) problems += "Add exactly one Fund source step."
    if (listOf("payment", "remarks", "amount", "lineItems").any { count(it) > 1 }) problems += "Payment, remarks, amount and item rows can each be used once."
    if (count("amount") == 0 && count("lineItems") == 0) problems += "Add an Amount step or item rows."
    if (count("amount") > 0 && count("lineItems") > 0) problems += "Use Amount or item rows, not both."
    val roles = steps.mapNotNull { it.role }
    if (roles.distinct().size != roles.size) problems += "Each ledger meaning can be assigned to only one step."
    val effectRoles = when (workflow.effect) {
        "salary" -> listOf("department", "employee", "month")
        "loan_issue" -> listOf("department", "employee")
        "rent" -> listOf("rentItem", "month")
        "stock_in" -> listOf("lineItems", "company")
        else -> emptyList()
    }
    effectRoles.filterNot { it in roles }.forEach { problems += "${it} is required for this save behavior." }
    if ("rentType" in roles && "rentItem" !in roles) problems += "A rent type step needs a rent item step."
    if (steps.none { it.role == "department" || it.role == "area" || it.role == "rentItem" } && workflow.ledger?.department.isNullOrBlank()) problems += "Add a department / area / rent item step or a fixed ledger department."
    return problems.distinct()
}
