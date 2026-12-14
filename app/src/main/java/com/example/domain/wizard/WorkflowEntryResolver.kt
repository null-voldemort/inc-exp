package com.example.domain.wizard

import com.example.core.money.Money
import com.example.data.model.ExpenseWorkflow
import com.example.data.model.ExpenseWorkflowOption
import com.example.data.model.ExpenseWorkflowStep

/** Kotlin counterpart of the web app's src/utils/workflow.ts entry-side rules. */
object WorkflowEntryResolver {
    private val paymentParts = listOf("payVia", "bank", "branch", "method", "mobile")
    private val defaultChannels = listOf("cash", "bank", "mobile")

    fun normalizedAnswers(
        workflow: ExpenseWorkflow,
        state: WorkflowEntryUiState,
        data: WorkflowEntryMasterData,
    ): Map<String, String> {
        val answers = state.answers.toMutableMap()
        repeat(2) {
            workflow.steps.forEach { step ->
                if (!isVisible(step, answers)) return@forEach
                if (step.kind == "payment") {
                    val channels = step.channels?.takeIf { it.isNotEmpty() } ?: defaultChannels
                    if (channels.size == 1) answers["payVia"] = channels.first()
                    else if (answers["payVia"] !in channels) answers.remove("payVia")
                } else if (step.kind == "choice" && step.optionsFrom != null) {
                    val options = options(workflow, step, answers, state, data)
                    if (options.size == 1) answers[step.key] = options.first().value
                    else if (options.none { it.value == answers[step.key] }) answers.remove(step.key)
                }
            }
        }
        return answers
    }

    fun visibleSteps(
        workflow: ExpenseWorkflow,
        state: WorkflowEntryUiState,
        data: WorkflowEntryMasterData,
    ): List<ExpandedWorkflowStep> {
        val answers = normalizedAnswers(workflow, state, data)
        val hasLines = workflow.steps.any { it.kind == "lineItems" }
        val out = mutableListOf<ExpandedWorkflowStep>()
        workflow.steps.forEach { step ->
            if (!isVisible(step, answers)) return@forEach
            if (step.kind == "payment") {
                val channels = step.channels?.takeIf { it.isNotEmpty() } ?: defaultChannels
                if (channels.size > 1) out += ExpandedWorkflowStep("${step.key}:payVia", step, "payVia")
                when (answers["payVia"]) {
                    "bank" -> listOf("bank", "branch", "method").forEach { out += ExpandedWorkflowStep("${step.key}:$it", step, it) }
                    "mobile" -> out += ExpandedWorkflowStep("${step.key}:mobile", step, "mobile")
                }
                return@forEach
            }
            if (step.kind == "amount" && hasLines) return@forEach
            if (step.kind == "choice" && step.optionsFrom != null && options(workflow, step, answers, state, data).size <= 1) return@forEach
            out += ExpandedWorkflowStep(step.key, step)
        }
        return out
    }

    fun options(
        workflow: ExpenseWorkflow,
        step: ExpenseWorkflowStep,
        rawAnswers: Map<String, String>,
        state: WorkflowEntryUiState,
        data: WorkflowEntryMasterData,
    ): List<ExpenseWorkflowOption> {
        val answers = rawAnswers
        if (step.kind == "choice") {
            if (step.optionsFrom == "rentTypes") {
                val rentStep = workflow.steps.firstOrNull { it.role == "rentItem" }
                val itemId = rentStep?.let { answers[it.key] }.orEmpty()
                val item = data.rentItems.firstOrNull { it.id == itemId }
                if (item == null) return emptyList()
                return listOf(
                    ExpenseWorkflowOption("regular", if (item.monthlyAmountPaisa > 0) "Regular monthly rent · ${Money.formatBDT(item.monthlyAmountPaisa)}" else "Regular monthly rent"),
                    ExpenseWorkflowOption("urgent", if (item.urgentAmountPaisa > 0) "Urgent / ad-hoc rent · ${Money.formatBDT(item.urgentAmountPaisa)}" else "Urgent / ad-hoc rent"),
                )
            }
            return step.options.orEmpty()
        }
        if (step.kind != "lookup") return emptyList()
        val parentValue = step.filterBy?.let { answers[it.step].orEmpty() }.orEmpty()
        fun option(value: String, label: String = value) = ExpenseWorkflowOption(value, label)
        return when (step.source) {
            "departments" -> data.departments.filter { it.active && it.division != "ict" }.map { option(it.name) }
            "ictDepartments" -> data.departments.filter { it.active && it.division == "ict" }.map { option(it.name) }
            "employees" -> data.employees.filter { emp -> emp.active && (step.filterBy == null || (parentValue.isNotBlank() && emp.department.equals(parentValue, true))) }.map { option(it.id, it.name) }
            "ictPeople" -> data.ictPeople.filter { person -> person.active && (step.filterBy == null || (parentValue.isNotBlank() && person.department.equals(parentValue, true))) }.map { option(it.id, it.name) }
            "areas" -> data.areas.filter { it.active }.map { option(it.id, it.name) }
            "resellers" -> data.resellers.filter { reseller -> reseller.active && (step.filterBy == null || (parentValue.isNotBlank() && reseller.areaId == parentValue)) }.map { option(it.id, it.name) }
            "rentItems" -> data.rentItems.filter { it.active }.map { option(it.id, it.name) }
            "companies" -> data.companies.filter { it.active }.map { option(it.id, it.name) }
            "products" -> data.products.filter { it.active }.map { option(it.id, it.name) }
            else -> emptyList()
        }
    }

    fun isVisible(step: ExpenseWorkflowStep, answers: Map<String, String>): Boolean {
        val condition = step.showWhen ?: return true
        val value = answers[condition.step].orEmpty()
        val requiredAnswers = condition.equals.orEmpty()
        return if (requiredAnswers.isEmpty()) value.isNotBlank() else value in requiredAnswers
    }

    fun amountPaisa(workflow: ExpenseWorkflow, state: WorkflowEntryUiState, data: WorkflowEntryMasterData): Long? {
        val lineStep = workflow.steps.firstOrNull { it.kind == "lineItems" }
        if (lineStep != null) {
            val lines = state.lineAnswers[lineStep.key].orEmpty()
            if (lines.isEmpty()) return null
            var sum = 0L
            for (line in lines) {
                val product = data.products.firstOrNull { it.id == line.productId && it.active } ?: return null
                val quantity = line.quantity.toLongOrNull() ?: return null
                val price = Money.toPaisa(line.unitPrice) ?: return null
                if (quantity !in 1..1_000_000 || price <= 0L) return null
                val lineTotal = runCatching { Math.multiplyExact(quantity, price) }.getOrNull() ?: return null
                sum = runCatching { Math.addExact(sum, lineTotal) }.getOrNull() ?: return null
                if (sum > Money.MAX_PAISA) return null
                if (product.id.isBlank()) return null
            }
            return sum.takeIf { it > 0L }
        }
        val amountStep = workflow.steps.firstOrNull { it.kind == "amount" } ?: return null
        return Money.toPaisa(state.answers[amountStep.key])?.takeIf { it > 0L }
    }

    fun validate(
        workflow: ExpenseWorkflow,
        expanded: ExpandedWorkflowStep,
        state: WorkflowEntryUiState,
        data: WorkflowEntryMasterData,
    ): String? {
        val answers = normalizedAnswers(workflow, state, data)
        val step = expanded.step
        val label = step.label.ifBlank { "This field" }
        val required = step.required != false
        val part = expanded.paymentPart
        if (part != null) {
            val valueKey = when (part) {
                "payVia" -> "payVia"
                "bank" -> "bankName"
                "branch" -> "bankBranch"
                "method" -> "method"
                "mobile" -> "mobileProvider"
                else -> part
            }
            val value = answers[valueKey].orEmpty()
            val channels = step.channels?.takeIf { it.isNotEmpty() } ?: defaultChannels
            return when (part) {
                "payVia" -> if (value in channels) null else "Choose how this was paid."
                "bank" -> if (data.heads.any { it.active && it.kind == "bank" && it.name.equals(value, true) }) null else "Choose a bank from the admin list."
                "branch" -> if (data.heads.any { it.active && it.kind == "branch" && it.name.equals(value, true) }) null else "Choose a bank branch from the admin list."
                "method" -> if (data.heads.any { it.active && it.kind == "income_method" && it.name.equals(value, true) }) null else "Choose a banking method from the admin list."
                "mobile" -> if (data.heads.any { it.active && it.kind == "mobile_banking" && it.name.equals(value, true) }) null else "Choose a mobile banking provider from the admin list."
                else -> null
            }
        }
        val value = answers[step.key].orEmpty().trim()
        return when (step.kind) {
            "text", "textarea" -> when {
                required && value.isBlank() -> "Complete the required \"$label\" field."
                value.length > 500 -> "\"$label\" is too long."
                else -> null
            }
            "number" -> when {
                required && value.isBlank() -> "Complete the required \"$label\" field."
                value.isNotBlank() && !Regex("^-?\\d+(\\.\\d+)?$").matches(value) -> "Enter a valid number for \"$label\"."
                else -> null
            }
            "date" -> when {
                required && value.isBlank() -> "Choose a date for \"$label\"."
                value.isNotBlank() && !Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(value) -> "Enter a valid date for \"$label\"."
                else -> null
            }
            "month" -> when {
                required && value.isBlank() -> "Choose a month for \"$label\"."
                value.isNotBlank() && !Regex("^\\d{4}-(0[1-9]|1[0-2])$").matches(value) -> "Choose a valid month for \"$label\"."
                else -> null
            }
            "choice", "lookup" -> {
                if (value.isBlank() && !required) null
                else if (value.isBlank()) "Choose \"$label\"."
                else if (options(workflow, step, answers, state, data).any { it.value == value }) null
                else "Choose a valid option for \"$label\"."
            }
            "fund" -> if (data.funds.any { it.active && it.id == value }) null else "Choose the fund source this expense will be paid from."
            "remarks" -> when {
                value.length > 400 -> "Remarks are too long (400 characters at most)."
                required && value.isBlank() -> "Remarks are required."
                else -> null
            }
            "amount" -> {
                val amount = Money.toPaisa(value) ?: 0L
                when {
                    amount <= 0L -> "Enter an amount greater than ৳0.00."
                    amount > Money.MAX_PAISA -> "The amount is outside the supported limit."
                    else -> {
                        val fundStep = workflow.steps.firstOrNull { it.kind == "fund" }
                        val fund = fundStep?.let { data.funds.firstOrNull { f -> f.id == answers[it.key] && f.active } }
                        if (fund != null && amount > fund.balancePaisa) "Not enough funds in ${fund.name}. Available balance is ${Money.formatBDT(fund.balancePaisa)}." else null
                    }
                }
            }
            "lineItems" -> {
                val lines = state.lineAnswers[step.key].orEmpty()
                if (lines.isEmpty() || lines.size > 100) return "Add at least one item row (up to 100)."
                val amount = amountPaisa(workflow, state, data)
                if (amount == null || amount <= 0L) "Choose a product and enter a whole-number quantity and valid unit price on every row."
                else {
                    val fundStep = workflow.steps.firstOrNull { it.kind == "fund" }
                    val fund = fundStep?.let { data.funds.firstOrNull { f -> f.id == answers[it.key] && f.active } }
                    if (fund != null && amount > fund.balancePaisa) "Not enough funds in ${fund.name}. Available balance is ${Money.formatBDT(fund.balancePaisa)}." else null
                }
            }
            else -> null
        }
    }

    fun defaultAnswerForStep(step: ExpenseWorkflowStep): String = when (step.kind) {
        "date" -> ""
        "month" -> ""
        else -> ""
    }
}
