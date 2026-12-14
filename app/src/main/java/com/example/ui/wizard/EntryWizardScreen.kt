package com.example.ui.wizard

import com.example.ui.theme.cardBorder
import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.R
import com.example.core.media.ReceiptMediaHelper
import com.example.core.money.Money
import com.example.core.time.DhakaTime
import com.example.data.model.EmployeeLoan
import com.example.data.model.ExpenseReturnCandidate
import com.example.domain.wizard.EntryWizardUiState
import com.example.domain.wizard.ExpenseCategoryGroup
import com.example.domain.wizard.WizardMasterData
import com.example.domain.wizard.WizardStepId
import com.example.domain.wizard.WizardStepResolver
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.MonoAmountStyle
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EntryWizardScreen(
    state: EntryWizardUiState,
    masterData: WizardMasterData,
    loadingMasterData: Boolean,
    isOnline: Boolean,
    expenseReturnCandidates: List<ExpenseReturnCandidate>,
    selectedExpenseReturn: ExpenseReturnCandidate?,
    expenseReturnSearch: String,
    expenseReturnLoading: Boolean,
    onExpenseReturnSearchChange: (String) -> Unit,
    onRefreshExpenseReturnCandidates: () -> Unit,
    onSelectOriginalExpense: (ExpenseReturnCandidate) -> Unit,
    onSelectKind: (String) -> Unit,
    onSelectIncomeCategory: (String) -> Unit,
    onSelectChannel: (String) -> Unit,
    onSelectBank: (String) -> Unit,
    onSelectBranch: (String) -> Unit,
    onUpdateSource: (String) -> Unit,
    onSelectMethod: (String) -> Unit,
    onSelectPayVia: (String) -> Unit,
    onSelectMobileProvider: (String) -> Unit,
    onSelectFundSource: (String) -> Unit,
    onSelectDepartment: (String) -> Unit,
    onSelectCategory: (String) -> Unit,
    onSelectPerson: (String) -> Unit,
    onSelectLoan: (String) -> Unit,
    onUpdateRemarks: (String) -> Unit,
    onUpdateAmount: (String) -> Unit,
    onUpdateTxDate: (String) -> Unit,
    onUpdateMonthKey: (String) -> Unit,
    onAttachUri: (Uri) -> Unit,
    onAttachCameraFile: (File) -> Unit,
    onRemoveReceipt: () -> Unit,
    onNext: () -> Unit,
    onBack: () -> Boolean,
    onJumpTo: (WizardStepId) -> Unit,
    onSubmit: () -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val steps = remember(state, masterData) { WizardStepResolver.resolveSteps(state, masterData) }
    val currentStep = remember(state, masterData) { WizardStepResolver.currentStep(state, masterData) }
    val stepNumber = steps.indexOf(currentStep) + 1
    val totalSteps = steps.size.coerceAtLeast(1)
    val progress by animateFloatAsState(
        targetValue = stepNumber.toFloat() / totalSteps.toFloat(),
        label = "wizard_progress",
    )

    BackHandler {
        if (!onBack()) onClose()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.new_entry_title)) },
                navigationIcon = {
                    IconButton(
                        onClick = { if (!onBack()) onClose() },
                        modifier = Modifier.testTag("wizard_top_back_button"),
                    ) {
                        Icon(
                            imageVector = if (stepNumber > 1) Icons.AutoMirrored.Rounded.ArrowBack else Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.back_button),
                        )
                    }
                },
                actions = {
                    Text(
                        text = stringResource(R.string.step_counter, stepNumber, totalSteps),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(end = 16.dp),
                    )
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().height(6.dp),
                )

                if (!isOnline) {
                    Surface(
                        color = LocalFinanceColors.current.warningContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = LocalFinanceColors.current.warning,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = stringResource(R.string.offline_entry_blocked_banner),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }

                // Answered step chips (tap to edit)
                val rows = remember(state, masterData, selectedExpenseReturn) { WizardStepResolver.reviewRows(state, masterData, selectedExpenseReturn) }
                val currentIdx = steps.indexOf(currentStep)
                val answeredChips = rows.filter { row ->
                    val i = steps.indexOf(row.stepId)
                    i >= 0 && i < currentIdx && row.value.isNotBlank()
                }
                if (answeredChips.isNotEmpty() && currentStep != WizardStepId.REVIEW) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        answeredChips.forEach { row ->
                            AssistChip(
                                onClick = { onJumpTo(row.stepId) },
                                label = {
                                    Text(
                                        text = "${row.label}: ${row.value}",
                                        maxLines = 1,
                                    )
                                },
                                modifier = Modifier.testTag("wizard_chip_${row.stepId.name.lowercase()}"),
                            )
                        }
                    }
                }

                if (loadingMasterData && masterData.heads.isEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }

                AnimatedContent(targetState = currentStep, label = "wizard_step_content") { step ->
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = WizardStepResolver.titleForStep(step, state),
                            style = MaterialTheme.typography.headlineMedium,
                        )
                        WizardStepResolver.hintForStep(step, state)?.let { hintText ->
                            Text(
                                text = hintText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        if (state.error.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth().testTag("wizard_error_banner"),
                            ) {
                                Text(
                                    text = state.error,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }

                        when (step) {
                            WizardStepId.KIND -> KindStepContent(
                                selectedKind = state.kind,
                                availablePaisa = masterData.availablePaisa,
                                onSelect = onSelectKind,
                            )

                            WizardStepId.INCOME_CATEGORY -> IncomeCategoryStepContent(
                                selected = state.incomeCategory,
                                onSelect = onSelectIncomeCategory,
                            )

                            WizardStepId.ORIGINAL_EXPENSE -> OriginalExpenseStepContent(
                                candidates = expenseReturnCandidates,
                                selectedId = state.originalExpenseId,
                                query = expenseReturnSearch,
                                loading = expenseReturnLoading,
                                onQueryChange = onExpenseReturnSearchChange,
                                onRefresh = onRefreshExpenseReturnCandidates,
                                onSelect = onSelectOriginalExpense,
                            )

                            WizardStepId.CHANNEL -> StrictOptionListStep(
                                options = WizardStepResolver.channelOptions(masterData),
                                selected = state.channel,
                                emptyMessage = "No income channels set up yet. Ask an admin to add one.",
                                tagPrefix = "channel",
                                onSelect = onSelectChannel,
                            )

                            WizardStepId.BANK -> StrictOptionListStep(
                                options = WizardStepResolver.bankOptions(masterData),
                                selected = state.bankName,
                                emptyMessage = "No banks set up yet. Ask an admin to add one.",
                                tagPrefix = "bank",
                                onSelect = onSelectBank,
                            )

                            WizardStepId.BRANCH -> StrictOptionListStep(
                                options = WizardStepResolver.branchOptions(masterData),
                                selected = state.bankBranch,
                                emptyMessage = "No bank branches set up yet. Ask an admin to add one.",
                                tagPrefix = "branch",
                                onSelect = onSelectBranch,
                            )

                            WizardStepId.SOURCE -> SourceStepContent(
                                source = state.source,
                                suggestions = WizardStepResolver.sourceOptions(masterData),
                                isExpenseReturn = state.incomeCategory == "expense_return",
                                onSourceChange = onUpdateSource,
                                onNext = onNext,
                            )

                            WizardStepId.METHOD -> StrictOptionListStep(
                                options = if (state.kind == "income") WizardStepResolver.incomeMethodOptions(masterData)
                                    else WizardStepResolver.expenseMethodOptions(masterData),
                                selected = state.method,
                                emptyMessage = "No payment methods configured. Ask an admin to add one.",
                                tagPrefix = "method",
                                onSelect = onSelectMethod,
                            )

                            WizardStepId.MONTH -> MonthStepContent(
                                monthKey = state.effectiveMonth,
                                onMonthChange = onUpdateMonthKey,
                                onNext = onNext,
                            )

                            WizardStepId.PAY_VIA -> PayViaStepContent(
                                selected = state.payVia,
                                onSelect = onSelectPayVia,
                            )

                            WizardStepId.MOBILE -> StrictOptionListStep(
                                options = WizardStepResolver.mobileBankingOptions(masterData),
                                selected = state.mobileProvider,
                                emptyMessage = "No mobile banking providers configured. Ask an admin to add one.",
                                tagPrefix = "mobile_banking",
                                onSelect = onSelectMobileProvider,
                            )

                            WizardStepId.FUND_SOURCE -> StrictOptionListStep(
                                options = WizardStepResolver.fundSourceOptions(masterData),
                                selected = state.fundSource,
                                emptyMessage = "No fund sources are set up yet. Ask an admin to add one under Admin → Master data → Fund Sources.",
                                tagPrefix = "fund_source",
                                onSelect = onSelectFundSource,
                            )

                            WizardStepId.DEPT -> StrictOptionListStep(
                                options = WizardStepResolver.departmentOptions(masterData),
                                selected = state.department,
                                emptyMessage = "No departments set up yet. Ask an admin to add one.",
                                tagPrefix = "dept",
                                onSelect = onSelectDepartment,
                            )

                            WizardStepId.CATEGORY -> StrictOptionListStep(
                                options = WizardStepResolver.categoryOptions(masterData),
                                selected = state.category,
                                emptyMessage = "",
                                tagPrefix = "category",
                                onSelect = onSelectCategory,
                            )

                            WizardStepId.PERSON -> {
                                val group = WizardStepResolver.expenseGroup(state)
                                val options = when {
                                    state.kind == "income" && state.incomeCategory == "loan_repayment" ->
                                        WizardStepResolver.personOptions(masterData)
                                    group == ExpenseCategoryGroup.RENT ->
                                        WizardStepResolver.activeRentItems(masterData).map { it.name }
                                    group != ExpenseCategoryGroup.GENERAL ->
                                        WizardStepResolver.employeeOptions(masterData).map { it.label }
                                    else ->
                                        WizardStepResolver.personOptions(masterData)
                                }
                                StrictOptionListStep(
                                    options = options,
                                    selected = state.person,
                                    emptyMessage = if (group == ExpenseCategoryGroup.RENT) {
                                        "No active rent items set up yet. Ask an admin to add one."
                                    } else {
                                        "No matching employees or payees available."
                                    },
                                    tagPrefix = "person",
                                    onSelect = onSelectPerson,
                                )
                            }

                            WizardStepId.LOAN -> {
                                val loans = WizardStepResolver.employeeActiveLoans(state, masterData)
                                LoanSelectionStepContent(
                                    loans = loans,
                                    selectedLoanId = state.loanId,
                                    onSelectLoan = onSelectLoan,
                                )
                            }

                            WizardStepId.REMARKS -> RemarksStepContent(
                                remarks = state.remarks,
                                onUpdateRemarks = onUpdateRemarks,
                                onNext = onNext,
                            )

                            WizardStepId.AMOUNT -> AmountStepContent(
                                state = state,
                                masterData = masterData,
                                returnCandidate = selectedExpenseReturn,
                                onUpdateAmount = onUpdateAmount,
                                onNext = onNext,
                            )

                            WizardStepId.REVIEW -> ReviewStepContent(
                                context = context,
                                state = state,
                                masterData = masterData,
                                returnCandidate = selectedExpenseReturn,
                                isOnline = isOnline,
                                onJumpTo = onJumpTo,
                                onUpdateTxDate = onUpdateTxDate,
                                onUpdateMonthKey = onUpdateMonthKey,
                                onAttachUri = onAttachUri,
                                onAttachCameraFile = onAttachCameraFile,
                                onRemoveReceipt = onRemoveReceipt,
                                onBack = { onBack() },
                                onSubmit = onSubmit,
                            )
                        }

                        if (step != WizardStepId.KIND &&
                            step != WizardStepId.REMARKS &&
                            step != WizardStepId.AMOUNT &&
                            step != WizardStepId.MONTH &&
                            step != WizardStepId.REVIEW
                        ) {
                            OutlinedButton(
                                onClick = { onBack() },
                                modifier = Modifier.height(48.dp).testTag("wizard_back_button"),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.back_button))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KindStepContent(
    selectedKind: String,
    availablePaisa: Long?,
    onSelect: (String) -> Unit,
) {
    val financeColors = LocalFinanceColors.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedCard(
            onClick = { onSelect("income") },
            elevation = CardDefaults.cardElevation(defaultElevation = 6.dp, pressedElevation = 2.dp),
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(
                width = if (selectedKind == "income") 2.dp else 1.dp,
                color = if (selectedKind == "income") financeColors.income else MaterialTheme.colorScheme.outline,
            ),
            modifier = Modifier.fillMaxWidth().testTag("wizard_kind_income"),
        ) {
            Row(
                modifier = Modifier.padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Surface(
                    color = financeColors.incomeContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.size(48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowDownward,
                            contentDescription = null,
                            tint = financeColors.income,
                        )
                    }
                }
                Column {
                    Text("Income (Money In)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "General income, employee loan repayment, or returned expense money",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        OutlinedCard(
            onClick = { onSelect("expense") },
            elevation = CardDefaults.cardElevation(defaultElevation = 6.dp, pressedElevation = 2.dp),
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(
                width = if (selectedKind == "expense") 2.dp else 1.dp,
                color = if (selectedKind == "expense") financeColors.expense else MaterialTheme.colorScheme.outline,
            ),
            modifier = Modifier.fillMaxWidth().testTag("wizard_kind_expense"),
        ) {
            Row(
                modifier = Modifier.padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Surface(
                    color = financeColors.expenseContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.size(48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowUpward,
                            contentDescription = null,
                            tint = financeColors.expense,
                        )
                    }
                }
                Column {
                    Text("Expense (Money Out)", style = MaterialTheme.typography.titleMedium)
                    val availHint = availablePaisa?.let {
                        "Available balance: ${Money.formatBDT(maxOf(0L, it))}"
                    } ?: "Salary, advance, loan, rent, or general spending"
                    Text(
                        availHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun IncomeCategoryStepContent(
    selected: String,
    onSelect: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SelectionTile(
            title = "General Income",
            subtitle = "Bank transfer, cash receipt, or upfront client payment",
            selected = selected == "general",
            testTag = "wizard_income_cat_general",
            onClick = { onSelect("general") },
        )
        SelectionTile(
            title = "Loan Repayment",
            subtitle = "Employee or payee returning an issued loan",
            selected = selected == "loan_repayment",
            testTag = "wizard_income_cat_repayment",
            onClick = { onSelect("loan_repayment") },
        )
        SelectionTile(
            title = "Expense Return",
            subtitle = "Unused money returned against an earlier expense",
            selected = selected == "expense_return",
            testTag = "wizard_income_cat_expense_return",
            onClick = { onSelect("expense_return") },
        )
    }
}

@Composable
private fun OriginalExpenseStepContent(
    candidates: List<ExpenseReturnCandidate>,
    selectedId: String,
    query: String,
    loading: Boolean,
    onQueryChange: (String) -> Unit,
    onRefresh: () -> Unit,
    onSelect: (ExpenseReturnCandidate) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            label = { Text("Search original expense") },
            placeholder = { Text("Voucher, payee, category or date") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("expense_return_search"),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Eligible expenses", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = onRefresh, enabled = !loading) { Text("Refresh") }
        }
        if (loading) {
            Box(Modifier.fillMaxWidth().padding(18.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (candidates.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    "No expenses are currently available for return. Only eligible original expenses with an unreturned balance appear here.",
                    modifier = Modifier.padding(14.dp),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        } else {
            candidates.forEach { candidate ->
                val tx = candidate.transaction
                val name = tx.counterparty.ifBlank { tx.head.ifBlank { tx.subCategory } }
                val title = listOf(tx.voucherNo, name).filter { it.isNotBlank() }.joinToString(" · ")
                val subtitle = buildString {
                    append(tx.txDate)
                    append(" · Original ").append(Money.formatBDT(tx.amountPaisa))
                    append(" · Returned ").append(Money.formatBDT(candidate.returnedPaisa))
                    append(" · Remaining ").append(Money.formatBDT(candidate.remainingPaisa))
                }
                SelectionTile(
                    title = title.ifBlank { "Expense ${tx.id}" },
                    subtitle = subtitle,
                    selected = tx.id == selectedId,
                    testTag = "expense_return_candidate_${tx.id}",
                    onClick = { onSelect(candidate) },
                )
            }
        }
    }
}

@Composable
private fun StrictOptionListStep(
    options: List<String>,
    selected: String,
    emptyMessage: String,
    tagPrefix: String,
    onSelect: (String) -> Unit,
) {
    var search by remember(options) { mutableStateOf("") }
    val filtered = remember(options, search) {
        if (search.isBlank()) options else options.filter { it.contains(search.trim(), ignoreCase = true) }
    }

    if (options.isEmpty()) {
        Card(
        elevation = CardDefaults.cardElevation(
            defaultElevation = 6.dp,
            pressedElevation = 2.dp,
            focusedElevation = 6.dp,
            hoveredElevation = 7.dp,
            draggedElevation = 8.dp,
            disabledElevation = 0.dp,
        ),border = cardBorder(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = emptyMessage.ifBlank { "No options available." },
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(16.dp),
            )
        }
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (options.size > 6) {
            OutlinedTextField(
            shape = MaterialTheme.shapes.medium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            ),
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("wizard_${tagPrefix}_search"),
            )
        }

        filtered.forEach { option ->
            val isSelected = option.equals(selected.trim(), ignoreCase = true)
            SelectionTile(
                title = option,
                subtitle = null,
                selected = isSelected,
                testTag = "wizard_${tagPrefix}_option_${option.lowercase().replace(Regex("[^a-z0-9]+"), "_")}",
                onClick = { onSelect(option) },
            )
        }
        if (filtered.isEmpty()) {
            Text(
                text = "No matching items in pick-list.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun LoanSelectionStepContent(
    loans: List<EmployeeLoan>,
    selectedLoanId: String,
    onSelectLoan: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        loans.forEach { loan ->
            SelectionTile(
                title = "${loan.loanNo} · Due ${Money.formatBDT(loan.remainingPaisa)}",
                subtitle = "Issued ${DhakaTime.formatShortDate(loan.issuedDate)} · Principal ${Money.formatBDT(loan.principalPaisa)}",
                selected = loan.id == selectedLoanId,
                testTag = "wizard_loan_${loan.id}",
                onClick = { onSelectLoan(loan.id) },
            )
        }
    }
}

@Composable
private fun SelectionTile(
    title: String,
    subtitle: String?,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    OutlinedCard(
        onClick = onClick,
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp, pressedElevation = 2.dp),
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier.fillMaxWidth().testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleSmall)
                if (!subtitle.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun RemarksStepContent(
    remarks: String,
    onUpdateRemarks: (String) -> Unit,
    onNext: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            shape = MaterialTheme.shapes.medium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            ),
            value = remarks,
            onValueChange = onUpdateRemarks,
            label = { Text("Remarks (optional)") },
            supportingText = { Text("${remarks.length} / 400") },
            minLines = 2,
            maxLines = 4,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onNext() }),
            modifier = Modifier.fillMaxWidth().testTag("wizard_remarks_input"),
        )
        Button(
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 4.dp,
            pressedElevation = 1.dp,
            disabledElevation = 0.dp,
        ),
            onClick = onNext,
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("wizard_remarks_next"),
        ) {
            Text(stringResource(R.string.next_button))
            Spacer(Modifier.width(6.dp))
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun AmountStepContent(
    state: EntryWizardUiState,
    masterData: WizardMasterData,
    returnCandidate: ExpenseReturnCandidate?,
    onUpdateAmount: (String) -> Unit,
    onNext: () -> Unit,
) {
    val emp = WizardStepResolver.matchedEmployee(state, masterData)
    val group = WizardStepResolver.expenseGroup(state)
    val activeLoanPaisa = WizardStepResolver.employeeActiveLoans(state, masterData).sumOf { it.remainingPaisa }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (state.kind == "income" && state.incomeCategory == "expense_return" && returnCandidate != null) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth().testTag("wizard_expense_return_limit"),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Available to return: ${Money.formatBDT(returnCandidate.remainingPaisa)}", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Original ${Money.formatBDT(returnCandidate.transaction.amountPaisa)} · Already returned ${Money.formatBDT(returnCandidate.returnedPaisa)}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    TextButton(onClick = { onUpdateAmount(Money.fromPaisa(returnCandidate.remainingPaisa)) }) {
                        Text("Return remaining balance")
                    }
                }
            }
        }
        if (state.kind == "expense" &&
            group == ExpenseCategoryGroup.LOAN_ISSUE &&
            emp != null &&
            emp.loanLimitPaisa > 0L
        ) {
            val remainingCap = maxOf(0L, emp.loanLimitPaisa - activeLoanPaisa)
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth().testTag("wizard_loan_limit_banner"),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${emp.name} Limit: ${Money.formatBDT(emp.loanLimitPaisa)}",
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Text(
                        text = "Available: ${Money.formatBDT(remainingCap)}",
                        style = MonoAmountStyle,
                    )
                }
            }
        }

        if (state.kind == "expense" && masterData.availablePaisa != null) {
            Text(
                text = "Total Available Fund Balance: ${Money.formatBDT(maxOf(0L, masterData.availablePaisa))}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
            value = state.amount,
            onValueChange = onUpdateAmount,
            label = { Text("Amount (৳)") },
            placeholder = { Text("0.00") },
            prefix = { Text("৳ ") },
            textStyle = MonoAmountStyle.copy(fontSize = MaterialTheme.typography.headlineMedium.fontSize),
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Decimal,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { onNext() }),
            modifier = Modifier.fillMaxWidth().testTag("wizard_amount_input"),
        )

        Button(
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 4.dp,
            pressedElevation = 1.dp,
            disabledElevation = 0.dp,
        ),
            onClick = onNext,
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("wizard_amount_next"),
        ) {
            Text(stringResource(R.string.review_button))
            Spacer(Modifier.width(6.dp))
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SourceStepContent(
    source: String,
    suggestions: List<String>,
    isExpenseReturn: Boolean,
    onSourceChange: (String) -> Unit,
    onNext: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            shape = MaterialTheme.shapes.medium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            ),
            value = source,
            onValueChange = onSourceChange,
            label = { Text(if (isExpenseReturn) "Returned by" else "Received from") },
            placeholder = { Text(if (isExpenseReturn) "Who brought the unused money back?" else "Type or select who sent the money") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("wizard_source_input"),
        )
        if (suggestions.isNotEmpty()) {
            Text("Suggestions", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                suggestions.take(12).forEach { item ->
                    AssistChip(onClick = { onSourceChange(item) }, label = { Text(item) })
                }
            }
        }
        Button(
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 4.dp,
            pressedElevation = 1.dp,
            disabledElevation = 0.dp,
        ),onClick = onNext, modifier = Modifier.fillMaxWidth().height(50.dp).testTag("wizard_source_next")) {
            Text("Continue")
        }
    }
}

@Composable
private fun PayViaStepContent(
    selected: String,
    onSelect: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SelectionTile("Cash", "Paid in cash", selected == "cash", "wizard_payvia_cash") { onSelect("cash") }
        SelectionTile("Bank", "Paid from a bank account", selected == "bank", "wizard_payvia_bank") { onSelect("bank") }
        SelectionTile("Mobile Banking", "bKash, Nagad, Rocket and other providers", selected == "mobile", "wizard_payvia_mobile") { onSelect("mobile") }
    }
}

@Composable
private fun MonthStepContent(
    monthKey: String,
    onMonthChange: (String) -> Unit,
    onNext: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            shape = MaterialTheme.shapes.medium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            ),
            value = monthKey,
            onValueChange = onMonthChange,
            label = { Text("Month (YYYY-MM)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("wizard_month_input"),
        )
        Button(
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 4.dp,
            pressedElevation = 1.dp,
            disabledElevation = 0.dp,
        ),
            onClick = onNext,
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("wizard_month_next"),
        ) { Text("Continue") }
    }
}

@Composable
private fun ReviewStepContent(
    context: android.content.Context,
    state: EntryWizardUiState,
    masterData: WizardMasterData,
    returnCandidate: ExpenseReturnCandidate?,
    isOnline: Boolean,
    onJumpTo: (WizardStepId) -> Unit,
    onUpdateTxDate: (String) -> Unit,
    onUpdateMonthKey: (String) -> Unit,
    onAttachUri: (Uri) -> Unit,
    onAttachCameraFile: (File) -> Unit,
    onRemoveReceipt: () -> Unit,
    onBack: () -> Unit,
    onSubmit: () -> Unit,
) {
    val rows = remember(state, masterData, returnCandidate) { WizardStepResolver.reviewRows(state, masterData, returnCandidate) }
    val showsMonth = WizardStepResolver.showsMonthOnReview(state)
    val group = WizardStepResolver.expenseGroup(state)
    val selectedLoan = WizardStepResolver.selectedLoan(state, masterData)
    val financeColors = LocalFinanceColors.current

    var pendingCameraFile by remember { mutableStateOf<File?>(null) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { ok ->
        val f = pendingCameraFile
        if (ok && f != null) {
            onAttachCameraFile(f)
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            val file = ReceiptMediaHelper.createCameraTempFile(context)
            pendingCameraFile = file
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            takePictureLauncher.launch(uri)
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) onAttachUri(uri)
    }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) onAttachUri(uri)
    }

    fun startCameraCapture() {
        val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            val file = ReceiptMediaHelper.createCameraTempFile(context)
            pendingCameraFile = file
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            takePictureLauncher.launch(uri)
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
            Column(modifier = Modifier.padding(16.dp)) {
                rows.forEachIndexed { idx, row ->
                    if (idx > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = row.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(104.dp),
                        )
                        Text(
                            text = row.value,
                            style = if (row.stepId == WizardStepId.AMOUNT) {
                                MonoAmountStyle.copy(fontWeight = FontWeight.Bold)
                            } else {
                                MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                            },
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = { onJumpTo(row.stepId) },
                            modifier = Modifier.size(48.dp).testTag("wizard_edit_${row.stepId.name.lowercase()}"),
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit ${row.label}", modifier = Modifier.size(18.dp))
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                OutlinedTextField(
            shape = MaterialTheme.shapes.medium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            ),
                    value = state.txDate,
                    onValueChange = onUpdateTxDate,
                    label = { Text("Entry Date (YYYY-MM-DD, Asia/Dhaka)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("wizard_review_date_input"),
                )

                if (showsMonth) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
            shape = MaterialTheme.shapes.medium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            ),
                        value = state.effectiveMonth,
                        onValueChange = onUpdateMonthKey,
                        label = { Text(if (group == ExpenseCategoryGroup.RENT) "Rent Month (YYYY-MM)" else "Payroll Month (YYYY-MM)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("wizard_review_month_input"),
                    )
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                Text("Voucher / Receipt (Optional)", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(6.dp))

                if (state.receipt != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(state.receipt.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                                Text(
                                    "${state.receipt.rawBytesSize / 1024} KB",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(onClick = onRemoveReceipt, modifier = Modifier.testTag("wizard_remove_receipt")) {
                                Text("Remove")
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { startCameraCapture() },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("wizard_camera_button"),
                    ) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Photo")
                    }
                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("wizard_gallery_button"),
                    ) {
                        Icon(Icons.Rounded.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Gallery")
                    }
                    OutlinedButton(
                        onClick = {
                            documentPickerLauncher.launch(arrayOf("application/pdf", "image/*"))
                        },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("wizard_pdf_button"),
                    ) {
                        Text("PDF/File")
                    }
                }
            }
        }

        if (state.kind == "income" && state.incomeCategory == "loan_repayment" && selectedLoan == null) {
            Surface(
                color = financeColors.warningContainer,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth().testTag("wizard_unlinked_loan_notice"),
            ) {
                Text(
                    text = "No outstanding loan was linked. This receipt will appear in Transactions, but it will not reduce any loan balance.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }

        if (state.kind == "expense" && group != ExpenseCategoryGroup.GENERAL) {
            val sideEffectMsg = when (group) {
                ExpenseCategoryGroup.SALARY -> "This also records the salary payment on the Finance → Salary tab."
                ExpenseCategoryGroup.SALARY_ADVANCE -> "This also records the salary advance on the Finance → Salary tab."
                ExpenseCategoryGroup.LOAN_ISSUE -> "This also opens a loan on the Finance → Loans tab."
                ExpenseCategoryGroup.RENT -> "This also records the payment on the Finance → Rent tab."
                ExpenseCategoryGroup.GENERAL -> ""
            }
            Text(
                text = sideEffectMsg,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(
                onClick = onBack,
                enabled = !state.busy,
                modifier = Modifier.weight(1f).height(50.dp).testTag("wizard_review_back"),
            ) {
                Text(stringResource(R.string.back_button))
            }
            Button(
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 4.dp,
            pressedElevation = 1.dp,
            disabledElevation = 0.dp,
        ),
                onClick = onSubmit,
                enabled = !state.busy && isOnline,
                modifier = Modifier.weight(2f).height(50.dp).testTag("wizard_confirm_save"),
            ) {
                if (state.busy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                } else {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Yes, save entry")
                }
            }
        }
    }
}
