package com.example.ui.employees
import com.example.ui.components.webTextFieldColors
import com.example.ui.components.WebDropdownField
import com.example.ui.components.WebOption
import com.example.ui.components.WebComboInput
import com.example.ui.components.WebDatePickerField
import com.example.ui.components.WebSegmentedControl

import com.example.ui.theme.cardBorder
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.money.Money
import com.example.core.time.DhakaTime
import com.example.data.model.Employee
import com.example.data.model.EmployeeSpendStat
import com.example.data.model.EmployeeUpsertRequest
import com.example.data.model.DepartmentRecord
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.MonoAmountStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmployeesScreen(
    state: EmployeesUiState,
    isAdmin: Boolean,
    isOnline: Boolean,
    onRefresh: () -> Unit,
    onSearchChange: (String) -> Unit,
    onStatusFilterChange: (EmployeeStatusFilter) -> Unit,
    onBranchFilterChange: (String) -> Unit,
    onOpenEmployee: (Employee) -> Unit,
    onSaveEmployee: (editingId: String?, req: EmployeeUpsertRequest, onDone: () -> Unit) -> Unit,
    departments: List<DepartmentRecord> = emptyList(),
) {
    var showAddDialog by remember { mutableStateOf(false) }

    Scaffold(
        floatingActionButton = {
            if (isAdmin && isOnline) {
                FloatingActionButton(
                    onClick = { showAddDialog = true },
                    modifier = Modifier.testTag("add_employee_fab"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add employee")
                }
            }
        },
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = state.refreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                item {
                    OutlinedTextField(
            shape = MaterialTheme.shapes.medium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            ),
                        value = state.search,
                        onValueChange = onSearchChange,
                        placeholder = { Text("Search name, code, role, phone…") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (state.search.isNotEmpty()) {
                                IconButton(onClick = { onSearchChange("") }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("employees_search_input"),
                    )
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        WebDropdownField(
                            value = state.branchFilter,
                            options = listOf(WebOption("all", "All Offices & Projects")) + state.branches.map { WebOption(it, it) },
                            onValueChange = onBranchFilterChange,
                            placeholder = "All Offices & Projects",
                            label = "Office / Project",
                            modifier = Modifier.weight(1f),
                            searchable = state.branches.size > 8,
                            testTag = "employee_branch_filter",
                        )
                        WebDropdownField(
                            value = state.statusFilter.name.lowercase(),
                            options = listOf(
                                WebOption("active", "Active Only"),
                                WebOption("all", "All Staff"),
                                WebOption("inactive", "Inactive"),
                            ),
                            onValueChange = { value -> EmployeeStatusFilter.entries.firstOrNull { it.name.equals(value, ignoreCase = true) }?.let(onStatusFilterChange) },
                            placeholder = "Active Only",
                            label = "Status",
                            modifier = Modifier.weight(1f),
                            searchable = false,
                            testTag = "employee_status_filter",
                        )
                    }
                }

                if (state.error != null) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = state.error,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                }

                if (state.message != null) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = state.message,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                }

                if (state.loading && state.employees.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(48.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                } else {
                    val items = state.filteredEmployees
                    if (items.isEmpty()) {
                        item {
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
                                Text(
                                    text = "No matching staff members found.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(24.dp),
                                )
                            }
                        }
                    } else {
                        items(items, key = { it.id }) { emp ->
                            EmployeeRowCard(
                                employee = emp,
                                stat = state.statsById[emp.id],
                                hasPeriodActivity = state.activePeriodIds.contains(emp.id),
                                onClick = { onOpenEmployee(emp) },
                            )
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(64.dp)) }
            }
        }
    }

    if (showAddDialog) {
        EmployeeFormDialog(
            initial = null,
            saving = state.savingEmployee,
            departments = departments,
            branchOptions = (departments.map { it.name } + state.branches).distinct().sorted(),
            onDismiss = { showAddDialog = false },
            onSubmit = { req ->
                onSaveEmployee(null, req) {
                    showAddDialog = false
                }
            },
        )
    }
}

@Composable
private fun EmployeeRowCard(
    employee: Employee,
    stat: EmployeeSpendStat?,
    hasPeriodActivity: Boolean,
    onClick: () -> Unit,
) {
    val financeColors = LocalFinanceColors.current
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
        modifier = Modifier
            .fillMaxWidth()
            .testTag("employee_card_${employee.id}")
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(48.dp),
            ) {
                if (!employee.photoUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = employee.photoUrl,
                        contentDescription = employee.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape),
                    )
                } else {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Rounded.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = employee.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (!employee.active) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.extraSmall,
                        ) {
                            Text(
                                "Inactive",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    } else if (hasPeriodActivity) {
                        Surface(
                            color = financeColors.incomeContainer,
                            shape = MaterialTheme.shapes.extraSmall,
                        ) {
                            Text(
                                "Active",
                                style = MaterialTheme.typography.labelSmall,
                                color = financeColors.income,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }

                Text(
                    text = listOfNotNull(
                        employee.code.takeIf { it.isNotBlank() },
                        employee.role.takeIf { it.isNotBlank() },
                        employee.branch.takeIf { it.isNotBlank() },
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Icon(Icons.Rounded.Badge, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = "Salary ${Money.formatBDT(employee.monthlySalaryPaisa)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if ((employee.documentCount ?: 0) > 0) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Icon(Icons.Rounded.Folder, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "${employee.documentCount} docs",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            if (stat != null && stat.totalTakenPaisa > 0L) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = Money.formatBDT(stat.totalTakenPaisa),
                        style = MonoAmountStyle.copy(fontWeight = FontWeight.SemiBold),
                        color = when (stat.spendLevel) {
                            "high" -> MaterialTheme.colorScheme.error
                            "elevated" -> financeColors.warning
                            else -> MaterialTheme.colorScheme.onSurface
                        },
                    )
                    Text(
                        text = "${stat.txCount} tx · ${stat.spendLevel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
fun EmployeeFormDialog(
    initial: Employee?,
    saving: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (EmployeeUpsertRequest) -> Unit,
    departments: List<DepartmentRecord> = emptyList(),
    branchOptions: List<String> = emptyList(),
) {
    var formSection by remember { mutableStateOf("identity") }
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var code by remember { mutableStateOf(initial?.code.orEmpty()) }
    var role by remember { mutableStateOf(initial?.role.orEmpty()) }
    var department by remember { mutableStateOf(initial?.department.orEmpty()) }
    var branch by remember { mutableStateOf(initial?.branch.orEmpty()) }
    var phone by remember { mutableStateOf(initial?.phone.orEmpty()) }
    var email by remember { mutableStateOf(initial?.email.orEmpty()) }
    var monthlySalary by remember { mutableStateOf(if (initial != null && initial.monthlySalaryPaisa > 0L) Money.fromPaisa(initial.monthlySalaryPaisa) else "") }
    var loanLimit by remember { mutableStateOf(if (initial != null && initial.loanLimitPaisa > 0L) Money.fromPaisa(initial.loanLimitPaisa) else "") }
    var joinedDate by remember { mutableStateOf(initial?.joinedDate?.ifBlank { DhakaTime.today() } ?: DhakaTime.today()) }
    var active by remember { mutableStateOf(initial?.active ?: true) }
    var nidNumber by remember { mutableStateOf(initial?.nidNumber.orEmpty()) }
    var passportNumber by remember { mutableStateOf(initial?.passportNumber.orEmpty()) }
    var tinNumber by remember { mutableStateOf(initial?.tinNumber.orEmpty()) }
    var dateOfBirth by remember { mutableStateOf(initial?.dateOfBirth.orEmpty()) }
    var bloodGroup by remember { mutableStateOf(initial?.bloodGroup.orEmpty()) }
    var fatherName by remember { mutableStateOf(initial?.fatherName.orEmpty()) }
    var motherName by remember { mutableStateOf(initial?.motherName.orEmpty()) }
    var bankName by remember { mutableStateOf(initial?.bankName.orEmpty()) }
    var bankAccountNo by remember { mutableStateOf(initial?.bankAccountNo.orEmpty()) }
    var bkashNagadNo by remember { mutableStateOf(initial?.bkashNagadNo.orEmpty()) }
    var presentAddress by remember { mutableStateOf(initial?.presentAddress.orEmpty()) }
    var permanentAddress by remember { mutableStateOf(initial?.permanentAddress.orEmpty()) }
    var emergencyContactName by remember { mutableStateOf(initial?.emergencyContactName.orEmpty()) }
    var emergencyContactPhone by remember { mutableStateOf(initial?.emergencyContactPhone.orEmpty()) }
    var emergencyContactRelation by remember { mutableStateOf(initial?.emergencyContactRelation.orEmpty()) }
    var notes by remember { mutableStateOf(initial?.notes.orEmpty()) }
    var localError by remember { mutableStateOf<String?>(null) }

    val departmentOptions = buildList {
        add(WebOption("", if (departments.isEmpty()) "No saved departments / offices" else "Select department / office"))
        departments.filter { it.active && it.division != "ict" }.sortedBy { it.sortOrder }.forEach { add(WebOption(it.name, it.name)) }
        if (department.isNotBlank() && none { it.value == department }) add(WebOption(department, "$department (archived)"))
    }
    val bloodOptions = listOf("", "A+", "A-", "B+", "B-", "O+", "O-", "AB+", "AB-").map {
        WebOption(it, if (it.isBlank()) "Select blood group" else it)
    }
    val allBranchOptions = (branchOptions + initial?.branch.orEmpty()).filter(String::isNotBlank).distinct().sorted()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Employee" else "Edit Employee") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 620.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                WebSegmentedControl(
                    options = listOf(
                        WebOption("identity", "Identity"),
                        WebOption("official", "Official"),
                        WebOption("contact", "Contact"),
                        WebOption("banking", "Banking"),
                    ),
                    value = formSection,
                    onValueChange = { formSection = it },
                    modifier = Modifier.fillMaxWidth(),
                    testTagPrefix = "employee_form_section",
                )

                when (formSection) {
                    "identity" -> {
                        OutlinedTextField(
            colors = webTextFieldColors(),value = name, onValueChange = { name = it }, label = { Text("Full Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("emp_form_name"), shape = MaterialTheme.shapes.medium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
            colors = webTextFieldColors(),value = code, onValueChange = { code = it }, enabled = initial == null, label = { Text("Staff Code (Auto if blank)") }, singleLine = true, modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.medium)
                            OutlinedTextField(
            colors = webTextFieldColors(),value = role, onValueChange = { role = it }, label = { Text("Role / Designation *") }, singleLine = true, modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.medium)
                        }
                        WebDropdownField(
                            value = department,
                            options = departmentOptions,
                            onValueChange = { department = it },
                            placeholder = if (departments.isEmpty()) "No saved departments / offices" else "Select department / office",
                            label = "Department / Office *",
                            modifier = Modifier.fillMaxWidth(),
                            enabled = departmentOptions.size > 1 || department.isNotBlank(),
                            searchable = departments.size > 8,
                            testTag = "emp_form_department",
                        )
                        if (departments.isEmpty()) {
                            Text("Add an active department or office in Admin → Channels & Offices first.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                        WebComboInput(
                            value = branch,
                            onValueChange = { branch = it },
                            options = allBranchOptions,
                            placeholder = "Select or enter branch / project",
                            label = "Branch / Project (optional)",
                            strict = false,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "emp_form_branch",
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
            colors = webTextFieldColors(),value = monthlySalary, onValueChange = { monthlySalary = it }, label = { Text("Monthly Base Salary (BDT ৳)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f).testTag("emp_form_salary"), shape = MaterialTheme.shapes.medium)
                            OutlinedTextField(
            colors = webTextFieldColors(),value = loanLimit, onValueChange = { loanLimit = it }, label = { Text("Loan Limit (BDT ৳)") }, placeholder = { Text("0 = No limit") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.medium)
                        }
                        WebDatePickerField(value = joinedDate, onValueChange = { joinedDate = it }, label = "Joined Date", modifier = Modifier.fillMaxWidth(), testTag = "emp_form_joined_date")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
            colors = webTextFieldColors(),value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, singleLine = true, modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.medium)
                            OutlinedTextField(
            colors = webTextFieldColors(),value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true, modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.medium)
                        }
                        if (initial != null) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Active Staff Member", style = MaterialTheme.typography.bodyMedium)
                                Switch(checked = active, onCheckedChange = { active = it })
                            }
                        }
                    }
                    "official" -> {
                        OutlinedTextField(
            colors = webTextFieldColors(),value = nidNumber, onValueChange = { nidNumber = it }, label = { Text("NID / Smart Card No.") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
            colors = webTextFieldColors(),value = passportNumber, onValueChange = { passportNumber = it }, label = { Text("Passport No.") }, singleLine = true, modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.medium)
                            OutlinedTextField(
            colors = webTextFieldColors(),value = tinNumber, onValueChange = { tinNumber = it }, label = { Text("e-TIN Number") }, singleLine = true, modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.medium)
                        }
                        WebDatePickerField(value = dateOfBirth, onValueChange = { dateOfBirth = it }, label = "Date of Birth", placeholder = "Select date of birth", modifier = Modifier.fillMaxWidth())
                        WebDropdownField(value = bloodGroup, options = bloodOptions, onValueChange = { bloodGroup = it }, placeholder = "Select blood group", label = "Blood Group", modifier = Modifier.fillMaxWidth(), searchable = false)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
            colors = webTextFieldColors(),value = fatherName, onValueChange = { fatherName = it }, label = { Text("Father's Name") }, singleLine = true, modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.medium)
                            OutlinedTextField(
            colors = webTextFieldColors(),value = motherName, onValueChange = { motherName = it }, label = { Text("Mother's Name") }, singleLine = true, modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.medium)
                        }
                    }
                    "contact" -> {
                        OutlinedTextField(
            colors = webTextFieldColors(),value = presentAddress, onValueChange = { presentAddress = it }, label = { Text("Present Address") }, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium)
                        OutlinedTextField(
            colors = webTextFieldColors(),value = permanentAddress, onValueChange = { permanentAddress = it }, label = { Text("Permanent Address") }, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium)
                        Text("Emergency Contact", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        OutlinedTextField(
            colors = webTextFieldColors(),value = emergencyContactName, onValueChange = { emergencyContactName = it }, label = { Text("Contact Name") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
            colors = webTextFieldColors(),value = emergencyContactRelation, onValueChange = { emergencyContactRelation = it }, label = { Text("Relationship") }, singleLine = true, modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.medium)
                            OutlinedTextField(
            colors = webTextFieldColors(),value = emergencyContactPhone, onValueChange = { emergencyContactPhone = it }, label = { Text("Emergency Phone") }, singleLine = true, modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.medium)
                        }
                    }
                    "banking" -> {
                        OutlinedTextField(
                            value = bankName,
                            onValueChange = { bankName = it },
                            label = { Text("Bank Name") },
                            placeholder = { Text("Enter bank name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            colors = webTextFieldColors(),
                        )
                        OutlinedTextField(
            colors = webTextFieldColors(),value = bankAccountNo, onValueChange = { bankAccountNo = it }, label = { Text("Bank Account No.") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium)
                        OutlinedTextField(
            colors = webTextFieldColors(),value = bkashNagadNo, onValueChange = { bkashNagadNo = it }, label = { Text("bKash / Nagad") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium)
                        OutlinedTextField(
            colors = webTextFieldColors(),value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium)
                    }
                }
                if (localError != null) Text(localError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(enabled = !saving, onClick = {
                val trimmedName = name.trim()
                if (trimmedName.length < 2) { formSection = "identity"; localError = "Name must be at least 2 characters."; return@Button }
                if (role.isBlank()) { formSection = "identity"; localError = "Role / designation is required."; return@Button }
                if (department.isBlank()) { formSection = "identity"; localError = "Select a department / office."; return@Button }
                val salaryPaisa = if (monthlySalary.isBlank()) 0L else Money.toPaisa(monthlySalary)
                if (salaryPaisa == null) { formSection = "identity"; localError = "Enter a valid monthly salary."; return@Button }
                val limitPaisa = if (loanLimit.isBlank()) 0L else Money.toPaisa(loanLimit)
                if (limitPaisa == null) { formSection = "identity"; localError = "Enter a valid loan limit."; return@Button }
                if (joinedDate.isNotBlank() && !DhakaTime.isValidIsoDate(joinedDate.trim())) { formSection = "identity"; localError = "Joined date must be YYYY-MM-DD."; return@Button }
                if (dateOfBirth.isNotBlank() && !DhakaTime.isValidIsoDate(dateOfBirth.trim())) { formSection = "official"; localError = "Date of birth must be YYYY-MM-DD."; return@Button }
                localError = null
                onSubmit(EmployeeUpsertRequest(
                    name = trimmedName,
                    code = code.trim().takeIf(String::isNotEmpty),
                    role = role.trim(),
                    department = department.trim(),
                    branch = branch.trim(),
                    phone = phone.trim(),
                    email = email.trim().takeIf(String::isNotEmpty),
                    joinedDate = joinedDate.trim(),
                    monthlySalaryPaisa = salaryPaisa,
                    loanLimitPaisa = limitPaisa,
                    active = active,
                    nidNumber = nidNumber.trim().takeIf(String::isNotEmpty),
                    passportNumber = passportNumber.trim().takeIf(String::isNotEmpty),
                    tinNumber = tinNumber.trim().takeIf(String::isNotEmpty),
                    dateOfBirth = dateOfBirth.trim().takeIf(String::isNotEmpty),
                    bloodGroup = bloodGroup.takeIf(String::isNotEmpty),
                    fatherName = fatherName.trim().takeIf(String::isNotEmpty),
                    motherName = motherName.trim().takeIf(String::isNotEmpty),
                    bankName = bankName.trim().takeIf(String::isNotEmpty),
                    bankAccountNo = bankAccountNo.trim().takeIf(String::isNotEmpty),
                    bkashNagadNo = bkashNagadNo.trim().takeIf(String::isNotEmpty),
                    presentAddress = presentAddress.trim().takeIf(String::isNotEmpty),
                    permanentAddress = permanentAddress.trim().takeIf(String::isNotEmpty),
                    emergencyContactName = emergencyContactName.trim().takeIf(String::isNotEmpty),
                    emergencyContactPhone = emergencyContactPhone.trim().takeIf(String::isNotEmpty),
                    emergencyContactRelation = emergencyContactRelation.trim().takeIf(String::isNotEmpty),
                    notes = notes.trim().takeIf(String::isNotEmpty),
                ))
            }, modifier = Modifier.testTag("emp_form_submit")) { Text(if (saving) "Saving…" else "Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
