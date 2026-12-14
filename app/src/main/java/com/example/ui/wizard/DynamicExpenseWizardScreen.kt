package com.example.ui.wizard

import com.example.ui.components.webTextFieldColors
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.example.ui.components.WebChoiceGrid
import com.example.ui.components.WebComboInput
import com.example.ui.components.WebComboSelect
import com.example.ui.components.WebDatePickerField
import com.example.ui.components.WebMonthPickerField
import com.example.ui.components.WebOption
import com.example.core.money.Money
import com.example.data.model.ExpenseCategory
import com.example.data.model.ExpenseWorkflowOption
import com.example.domain.wizard.ExpandedWorkflowStep
import com.example.domain.wizard.WorkflowEntryMasterData
import com.example.domain.wizard.WorkflowEntryResolver
import com.example.domain.wizard.WorkflowEntryUiState
import com.example.domain.wizard.WorkflowLineAnswer

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun DynamicExpenseWizardScreen(
    state: WorkflowEntryUiState,
    masterData: WorkflowEntryMasterData,
    loading: Boolean,
    isOnline: Boolean,
    payrollSummary: com.example.data.model.EmployeePayrollSummary?,
    onBack: () -> Boolean,
    onClose: () -> Unit,
    onRefresh: () -> Unit,
    onSelectCategory: (String) -> Unit,
    onDateChange: (String) -> Unit,
    onAnswerChange: (String, String) -> Unit,
    onLineChange: (String, Int, WorkflowLineAnswer) -> Unit,
    onAddLine: (String) -> Unit,
    onRemoveLine: (String, Int) -> Unit,
    onNext: () -> Unit,
    onSubmit: () -> Unit,
    onAttachReceipt: (android.net.Uri) -> Unit,
    onRemoveReceipt: () -> Unit,
) {
    val context = LocalContext.current
    val receiptPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onAttachReceipt(uri)
    }
    val category = remember(state.selectedCategoryId, masterData.categories) {
        masterData.categories.firstOrNull { it.id == state.selectedCategoryId && it.active }
    }
    val steps = remember(category, state, masterData) {
        category?.let { WorkflowEntryResolver.visibleSteps(it.workflow, state, masterData) }.orEmpty()
    }
    val review = category != null && state.stepIndex >= steps.size

    BackHandler {
        if (!onBack()) onClose()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("New Expense") },
                navigationIcon = {
                    IconButton(onClick = { if (!onBack()) onClose() }) {
                        Icon(if (state.stepIndex > 0 || state.selectedCategoryId.isNotBlank()) Icons.AutoMirrored.Rounded.ArrowBack else Icons.Rounded.Close, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onRefresh, enabled = !loading) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh expense data")
                    }
                },
            )
        },
    ) { insets ->
        Column(
            modifier = Modifier.fillMaxSize().padding(insets).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Card(
                modifier = Modifier.widthIn(max = 620.dp).fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = com.example.ui.theme.cardBorder(),
                elevation = CardDefaults.cardElevation(defaultElevation = 5.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                if (!isOnline) {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                        Text("You are offline. Expense entries cannot be saved or queued until the connection returns.", modifier = Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onErrorContainer)
                    }
                }
                if (state.error.isNotBlank()) {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                        Text(state.error, modifier = Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onErrorContainer)
                    }
                }
                if (category == null) {
                    Text("Choose the expense category", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("Choose from the categories configured by an administrator. New categories appear here automatically.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    if (loading && masterData.categories.isEmpty()) {
                        Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                    } else if (masterData.categories.isEmpty()) {
                        Text("No active expense categories were returned. Refresh the list or ask an administrator to configure expense categories.", color = MaterialTheme.colorScheme.error)
                    } else {
                        val categoryOptions = masterData.categories.filter { it.active }.sortedBy { it.sortOrder }.map { item ->
                            WebOption(
                                value = item.id,
                                label = item.name,
                                supportingText = if (item.systemKey == "custom") "Custom workflow" else item.systemKey.replace('_', ' ').replaceFirstChar { it.uppercase() },
                            )
                        }
                        WebComboSelect(
                            value = state.selectedCategoryId,
                            options = categoryOptions,
                            onValueChange = onSelectCategory,
                            placeholder = if (loading) "Loading categories..." else "Select an expense category",
                            label = "Expense category",
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "expense_category_select",
                        )
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text(category.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text("${(state.stepIndex + 1).coerceAtMost(steps.size)} of ${steps.size + 1}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    if (steps.isNotEmpty()) {
                        LinearProgressIndicator(
                            progress = { ((state.stepIndex + 1).toFloat() / (steps.size + 1).toFloat()).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(5.dp),
                        )
                    }
                    if (!review && state.stepIndex < steps.size) {
                        val expanded = steps[state.stepIndex]
                        WorkflowStepForm(
                            expanded = expanded,
                            category = category,
                            state = state,
                            masterData = masterData,
                            payrollSummary = payrollSummary,
                            onAnswerChange = onAnswerChange,
                            onNext = onNext,
                            onLineChange = onLineChange,
                            onAddLine = onAddLine,
                            onRemoveLine = onRemoveLine,
                        )
                    } else {
                        Text("Review expense", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        val paisa = WorkflowEntryResolver.amountPaisa(category.workflow, state, masterData) ?: 0L
                        ReviewValue("Category", category.name)
                        WebDatePickerField(
                            value = state.txDate,
                            onValueChange = onDateChange,
                            modifier = Modifier.fillMaxWidth(),
                            label = "Transaction date",
                            placeholder = "Select transaction date",
                            clearable = false,
                            testTag = "expense_transaction_date",
                        )
                        ReviewValue("Amount", Money.formatBDT(paisa))
                        val fundStep = category.workflow.steps.firstOrNull { it.kind == "fund" }
                        val fundName = fundStep?.let { step -> masterData.funds.firstOrNull { it.id == state.answers[step.key] }?.name }.orEmpty()
                        ReviewValue("Fund source", fundName)
                        category.workflow.steps.forEach { step ->
                            if (step.kind in setOf("fund", "payment", "amount", "lineItems")) return@forEach
                            val value = state.answers[step.key].orEmpty()
                            if (value.isNotBlank()) {
                                val label = when (step.role) {
                                    "employee" -> masterData.employees.firstOrNull { it.id == value }?.name ?: value
                                    "ictPerson" -> masterData.ictPeople.firstOrNull { it.id == value }?.name ?: value
                                    "area" -> masterData.areas.firstOrNull { it.id == value }?.name ?: value
                                    "reseller" -> masterData.resellers.firstOrNull { it.id == value }?.name ?: value
                                    "rentItem" -> masterData.rentItems.firstOrNull { it.id == value }?.name ?: value
                                    "company" -> masterData.companies.firstOrNull { it.id == value }?.name ?: value
                                    else -> value
                                }
                                ReviewValue(step.label, label)
                            }
                        }
                        val remarksStep = category.workflow.steps.firstOrNull { it.kind == "remarks" }
                        remarksStep?.let { state.answers[it.key] }?.takeIf { it.isNotBlank() }?.let { ReviewValue("Remarks", it) }
                        if (state.receipt != null) ReviewValue("Receipt", state.receipt.name)
                    }

                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.ReceiptLong, contentDescription = null)
                                Column(Modifier.weight(1f)) {
                                    Text(state.receipt?.name ?: "Attach receipt (optional)", fontWeight = FontWeight.Medium)
                                    Text("Image or PDF", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                TextButton(onClick = { receiptPicker.launch(arrayOf("image/*", "application/pdf")) }) {
                                    Icon(Icons.Rounded.AttachFile, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Attach")
                                }
                                if (state.receipt != null) {
                                    IconButton(onClick = onRemoveReceipt) { Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove receipt") }
                                }
                            }
                        }
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { if (!onBack()) onClose() },
                            modifier = Modifier.weight(1f),
                            enabled = !state.busy,
                        ) { Text("Back") }
                        Button(
                            onClick = if (review) onSubmit else onNext,
                            modifier = Modifier.weight(1f),
                            enabled = !state.busy && isOnline,
                        ) {
                            if (state.busy) CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.height(18.dp))
                            else Text(if (review) "Save expense" else "Continue")
                        }
                    }
                }
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun WorkflowStepForm(
    expanded: ExpandedWorkflowStep,
    category: ExpenseCategory,
    state: WorkflowEntryUiState,
    masterData: WorkflowEntryMasterData,
    payrollSummary: com.example.data.model.EmployeePayrollSummary?,
    onAnswerChange: (String, String) -> Unit,
    onNext: () -> Unit,
    onLineChange: (String, Int, WorkflowLineAnswer) -> Unit,
    onAddLine: (String) -> Unit,
    onRemoveLine: (String, Int) -> Unit,
) {
    val step = expanded.step
    val part = expanded.paymentPart
    val valueKey = when (part) {
        "payVia" -> "payVia"
        "bank" -> "bankName"
        "branch" -> "bankBranch"
        "method" -> "method"
        "mobile" -> "mobileProvider"
        else -> step.key
    }
    val title = when (part) {
        "payVia" -> "Payment channel"
        "bank" -> "Bank"
        "branch" -> "Branch"
        "method" -> "Banking method"
        "mobile" -> "Mobile banking provider"
        else -> step.label
    }
    val value = state.answers[valueKey].orEmpty()
    val autoAdvanceAfterChoose = part == "payVia" || part == "method" || step.kind == "choice" || step.kind == "fund"
    val chooseOption: (String) -> Unit = { selectedValue ->
        onAnswerChange(valueKey, selectedValue)
        if (autoAdvanceAfterChoose) onNext()
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title.ifBlank { "Enter details" }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        step.help?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall) }
        when {
            part != null || step.kind == "choice" || step.kind == "lookup" || step.kind == "fund" -> {
                val options: List<WebOption> = when {
                    part == "payVia" -> (step.channels?.takeIf { it.isNotEmpty() } ?: listOf("cash", "bank", "mobile")).map { id ->
                        WebOption(id, when (id) { "cash" -> "Cash"; "bank" -> "Bank"; "mobile" -> "Mobile Banking"; else -> id.replaceFirstChar { it.uppercase() } })
                    }
                    part == "bank" -> masterData.heads.filter { it.active && it.kind == "bank" }.map { WebOption(it.name, it.name) }
                    part == "branch" -> masterData.heads.filter { it.active && it.kind == "branch" }.map { WebOption(it.name, it.name) }
                    part == "method" -> masterData.heads.filter { it.active && it.kind == "expense_method" }.map { WebOption(it.name, it.name) }
                    part == "mobile" -> masterData.heads.filter { it.active && it.kind == "mobile_banking" }.map { WebOption(it.name, it.name) }
                    step.kind == "fund" -> masterData.funds.filter { it.active }.map { fund -> WebOption(fund.id, fund.name, "Available ${Money.formatBDT(fund.balancePaisa)}") }
                    else -> WorkflowEntryResolver.options(category.workflow, step, state.answers, state, masterData).map { WebOption(it.value, it.label) }
                }
                if (options.isEmpty()) {
                    Text("No active options are configured for this field. Ask an administrator to review the master data or workflow.", color = MaterialTheme.colorScheme.error)
                } else {
                    val webOptions = options
                    when {
                        part == "payVia" -> WebChoiceGrid(
                            options = webOptions,
                            value = value,
                            onValueChange = chooseOption,
                            columns = 3,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        part == "method" -> WebChoiceGrid(
                            options = webOptions,
                            value = value,
                            onValueChange = chooseOption,
                            columns = 2,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        part == "bank" || part == "branch" || part == "mobile" -> WebComboInput(
                            value = value,
                            onValueChange = chooseOption,
                            options = options.map { it.label },
                            placeholder = "Select ${title.lowercase()}",
                            strict = true,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "workflow_select_${step.key}_${part}",
                        )
                        step.kind == "choice" -> WebChoiceGrid(
                            options = webOptions,
                            value = value,
                            onValueChange = chooseOption,
                            columns = 2,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        step.kind == "fund" -> WebChoiceGrid(
                            options = webOptions,
                            value = value,
                            onValueChange = chooseOption,
                            columns = 2,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        else -> WebComboSelect(
                            value = value,
                            options = webOptions,
                            onValueChange = chooseOption,
                            placeholder = if (step.filterBy != null && state.answers[step.filterBy.step].isNullOrBlank()) "Choose the earlier step first" else "Select ${title.lowercase()}",
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "workflow_select_${step.key}",
                        )
                    }
                }
            }
            step.kind == "lineItems" -> {
                val rows = state.lineAnswers[step.key].orEmpty().ifEmpty { listOf(WorkflowLineAnswer()) }
                rows.forEachIndexed { index, line ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Item ${index + 1}", modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                                IconButton(onClick = { onRemoveLine(step.key, index) }) { Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove item") }
                            }
                            val products = masterData.products.filter { it.active }
                            WebComboSelect(
                                value = line.productId,
                                options = products.map { product ->
                                    WebOption(
                                        value = product.id,
                                        label = product.name,
                                        supportingText = "${product.unit} · On hand: ${product.quantityOnHand}",
                                    )
                                },
                                onValueChange = { onLineChange(step.key, index, line.copy(productId = it)) },
                                placeholder = "Select product",
                                label = "Product",
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "workflow_product_${index + 1}",
                            )
                            OutlinedTextField(
            colors = webTextFieldColors(),
                                value = line.quantity,
                                onValueChange = { onLineChange(step.key, index, line.copy(quantity = it.filter(Char::isDigit).take(9))) },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("Quantity (whole number)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                            )
                            OutlinedTextField(
            colors = webTextFieldColors(),
                                value = line.unitPrice,
                                onValueChange = { onLineChange(step.key, index, line.copy(unitPrice = Money.sanitizePositiveAmountInput(it))) },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("Unit price (৳)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                            )
                            val total = (line.quantity.toLongOrNull() ?: 0L).let { q ->
                                val price = Money.toPaisa(line.unitPrice) ?: 0L
                                if (q > 0 && price > 0) runCatching { Math.multiplyExact(q, price) }.getOrDefault(0L) else 0L
                            }
                            Text("Line total: ${Money.formatBDT(total)}", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                OutlinedButton(onClick = { onAddLine(step.key) }, modifier = Modifier.fillMaxWidth()) { Text("Add another item") }
                val total = rows.sumOf { row ->
                    val q = row.quantity.toLongOrNull() ?: 0L
                    val price = Money.toPaisa(row.unitPrice) ?: 0L
                    if (q > 0 && price > 0) runCatching { Math.multiplyExact(q, price) }.getOrDefault(0L) else 0L
                }
                Text("Purchase total: ${Money.formatBDT(total)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            step.kind == "textarea" || step.kind == "remarks" -> {
                OutlinedTextField(
            colors = webTextFieldColors(),value = value, onValueChange = { onAnswerChange(valueKey, it.take(500)) }, modifier = Modifier.fillMaxWidth(), label = { Text(step.label) }, minLines = 3)
            }
            step.kind == "date" -> {
                WebDatePickerField(
                    value = value,
                    onValueChange = { onAnswerChange(valueKey, it) },
                    modifier = Modifier.fillMaxWidth(),
                    label = step.label,
                    placeholder = "Select date",
                    clearable = step.required == false,
                    testTag = "workflow_date_${step.key}",
                )
            }
            step.kind == "month" -> {
                WebMonthPickerField(
                    value = value,
                    onValueChange = { onAnswerChange(valueKey, it) },
                    modifier = Modifier.fillMaxWidth(),
                    label = step.label,
                    placeholder = "Select month",
                    testTag = "workflow_month_${step.key}",
                )
            }
            step.kind == "amount" || step.kind == "number" -> {
                OutlinedTextField(
            colors = webTextFieldColors(),
                    value = value,
                    onValueChange = { onAnswerChange(valueKey, if (step.kind == "amount") Money.sanitizePositiveAmountInput(it) else it.take(24)) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(if (step.kind == "amount") "Amount (৳)" else step.label) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                )
            }
            else -> {
                val supporting = when (step.kind) {
                    "date" -> "YYYY-MM-DD"
                    "month" -> "YYYY-MM"
                    else -> step.help.orEmpty()
                }
                OutlinedTextField(
            colors = webTextFieldColors(),
                    value = value,
                    onValueChange = { onAnswerChange(valueKey, it.take(500)) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(step.label) },
                    supportingText = { if (supporting.isNotBlank()) Text(supporting) },
                    singleLine = step.kind != "textarea",
                    minLines = if (step.kind == "textarea") 3 else 1,
                )
            }
        }
        if (step.role == "employee" && payrollSummary != null) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f))) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("Payroll summary · ${payrollSummary.monthKey}", fontWeight = FontWeight.SemiBold)
                    Text("Monthly salary: ${Money.formatBDT(payrollSummary.monthlySalaryPaisa)}")
                    Text("Already paid: ${Money.formatBDT(payrollSummary.paidPaisa)}")
                    Text("Remaining: ${Money.formatBDT(payrollSummary.remainingPaisa)}")
                    Text("Outstanding loans: ${Money.formatBDT(payrollSummary.loanRemainingPaisa)}")
                    payrollSummary.loanAvailablePaisa?.let { Text("Loan availability: ${Money.formatBDT(it)}") }
                }
            }
        }
    }
}

@Composable
private fun ReviewValue(label: String, value: String) {
    if (value.isBlank()) return
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(12.dp))
        Text(value, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
}
