package com.example.ui.admin

import com.example.ui.theme.cardBorder
import com.example.ui.components.WebDropdownField
import com.example.ui.components.WebOption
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.money.Money
import com.example.data.model.AdminCreateUserRequest
import com.example.data.model.AdminUpdateUserRequest
import com.example.data.model.AdminUserSummary
import com.example.data.model.DepartmentRecord
import com.example.data.model.DepartmentUpdateRequest
import com.example.data.model.DepartmentUpsertRequest
import com.example.data.model.FundSource
import com.example.data.model.FundSourceUpdateRequest
import com.example.data.model.HeadRenameRequest
import com.example.data.model.HeadUpsertRequest
import com.example.data.model.LedgerHead
import com.example.domain.model.PasswordRules
import com.example.domain.model.UserRole
import com.example.ui.theme.MonoAmountStyle

@Composable
fun AdminUsersSection(
    state: AdminUiState,
    currentUserId: String,
    isOnline: Boolean,
    viewModel: AdminViewModel,
) {
    var showCreate by remember { mutableStateOf(false) }
    var editingUser by remember { mutableStateOf<AdminUserSummary?>(null) }
    var resettingUser by remember { mutableStateOf<AdminUserSummary?>(null) }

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
                Text("${state.users.size} Accounts", style = MaterialTheme.typography.titleMedium)
                Button(
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 4.dp,
            pressedElevation = 1.dp,
            disabledElevation = 0.dp,
        ),
                    enabled = isOnline && !state.busy,
                    onClick = { showCreate = true },
                    modifier = Modifier.testTag("admin_add_user_button"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Add User")
                }
            }
        }

        if (state.loading && state.users.isEmpty()) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        } else {
            items(state.users, key = { it.id }) { user ->
                val isSelf = user.id == currentUserId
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
                    modifier = Modifier.fillMaxWidth().testTag("admin_user_${user.id}"),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    user.displayName.ifBlank { user.username } + if (isSelf) " (You)" else "",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    "@${user.username} · ${UserRole.fromWire(user.role).label}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (user.disabled) {
                                Surface(color = MaterialTheme.colorScheme.errorContainer, shape = MaterialTheme.shapes.extraSmall) {
                                    Text(
                                        "Disabled",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedButton(
                                enabled = isOnline,
                                onClick = { editingUser = user },
                                modifier = Modifier.testTag("edit_user_${user.id}"),
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.size(4.dp))
                                Text("Edit")
                            }
                            OutlinedButton(
                                enabled = isOnline,
                                onClick = { resettingUser = user },
                                modifier = Modifier.testTag("reset_pwd_${user.id}"),
                            ) {
                                Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.size(4.dp))
                                Text("Reset Pwd")
                            }
                            if (!isSelf) {
                                TextButton(
                                    enabled = isOnline && !state.busy,
                                    onClick = { viewModel.setUserDisabled(user.id, !user.disabled) },
                                ) {
                                    Text(if (user.disabled) "Enable" else "Disable")
                                }
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    if (showCreate) {
        CreateUserDialog(
            busy = state.busy,
            onDismiss = { showCreate = false },
            onSubmit = { req -> viewModel.createUser(req) { showCreate = false } },
        )
    }

    if (editingUser != null) {
        val target = editingUser!!
        EditUserDialog(
            user = target,
            busy = state.busy,
            onDismiss = { editingUser = null },
            onSubmit = { req -> viewModel.updateUser(target.id, req) { editingUser = null } },
        )
    }

    if (resettingUser != null) {
        val target = resettingUser!!
        ResetPasswordDialog(
            user = target,
            busy = state.busy,
            onDismiss = { resettingUser = null },
            onSubmit = { pwd -> viewModel.resetUserPassword(target.id, pwd) { resettingUser = null } },
        )
    }
}

@Composable
private fun CreateUserDialog(
    busy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (AdminCreateUserRequest) -> Unit,
) {
    var username by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var role by remember { mutableStateOf(UserRole.ACCOUNTANT) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Account") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
            shape = MaterialTheme.shapes.medium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            ),
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Username *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("create_user_username"),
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
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("Display Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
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
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password (min ${PasswordRules.MIN_LENGTH} chars) *") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("create_user_password"),
                )
                WebDropdownField(
                    value = role.wireName,
                    options = UserRole.entries.map { WebOption(it.wireName, it.label) },
                    onValueChange = { wire -> role = UserRole.fromWire(wire) },
                    placeholder = "Choose account role",
                    label = "Role",
                    enabled = !busy,
                    searchable = false,
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 4.dp,
            pressedElevation = 1.dp,
            disabledElevation = 0.dp,
        ),
                enabled = !busy,
                onClick = {
                    val uErr = PasswordRules.validateUsername(username)
                    if (uErr != null) {
                        error = uErr
                        return@Button
                    }
                    val pErr = PasswordRules.passwordProblem(password, username)
                    if (pErr != null) {
                        error = pErr
                        return@Button
                    }
                    error = null
                    val norm = PasswordRules.normalizeUsername(username)
                    onSubmit(
                        AdminCreateUserRequest(
                            username = norm,
                            displayName = displayName.trim().ifBlank { norm },
                            password = password,
                            role = role.wireName,
                        ),
                    )
                },
                modifier = Modifier.testTag("create_user_submit"),
            ) {
                Text(if (busy) "Creating…" else "Create")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun EditUserDialog(
    user: AdminUserSummary,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (AdminUpdateUserRequest) -> Unit,
) {
    var displayName by remember { mutableStateOf(user.displayName) }
    var phone by remember { mutableStateOf(user.phoneNumber.orEmpty()) }
    var email by remember { mutableStateOf(user.email.orEmpty()) }
    var role by remember { mutableStateOf(UserRole.fromWire(user.role)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit @${user.username}") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
            shape = MaterialTheme.shapes.medium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            ),
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("Display Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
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
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone Number") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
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
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                WebDropdownField(
                    value = role.wireName,
                    options = UserRole.entries.map { WebOption(it.wireName, it.label) },
                    onValueChange = { wire -> role = UserRole.fromWire(wire) },
                    placeholder = "Choose account role",
                    label = "Role",
                    enabled = !busy,
                    searchable = false,
                )
            }
        },
        confirmButton = {
            Button(
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 4.dp,
            pressedElevation = 1.dp,
            disabledElevation = 0.dp,
        ),
                enabled = !busy,
                onClick = {
                    onSubmit(
                        AdminUpdateUserRequest(
                            displayName = displayName.trim().ifBlank { user.username },
                            role = role.wireName,
                            phoneNumber = phone.trim().takeIf { it.isNotEmpty() },
                            email = email.trim().takeIf { it.isNotEmpty() },
                        ),
                    )
                },
            ) {
                Text("Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun ResetPasswordDialog(
    user: AdminUserSummary,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit,
) {
    var pwd by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Reset Password · @${user.username}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
            shape = MaterialTheme.shapes.medium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            ),
                    value = pwd,
                    onValueChange = { pwd = it },
                    label = { Text("New Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("reset_pwd_input"),
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 4.dp,
            pressedElevation = 1.dp,
            disabledElevation = 0.dp,
        ),
                enabled = !busy,
                onClick = {
                    val err = PasswordRules.passwordProblem(pwd, user.username)
                    if (err != null) {
                        error = err
                        return@Button
                    }
                    error = null
                    onSubmit(pwd)
                },
            ) {
                Text("Reset")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private enum class MasterTab(val wireKind: String, val label: String, val group: String, val division: String? = null) {
    INCOME("income", "Income Channels", "Income"),
    INCOME_CATEGORY("income_category", "Income Categories", "Income"),
    INCOME_METHOD("income_method", "Income Methods", "Income"),
    SOURCE("source", "Received From", "Income"),
    EXPENSE("expense", "Expense Cost Centers", "Expense"),
    EXPENSE_METHOD("expense_method", "Bank Payment Methods", "Expense"),
    MOBILE_BANKING("mobile_banking", "Mobile Banking", "Expense"),
    PAYEE("payee", "Payees", "Expense"),
    CATEGORY("category", "Expense Categories", "Expense"),
    OFFICES("department", "Offices & Projects", "Expense", "general"),
    ICT_DEPARTMENTS("department", "ICT Division Departments", "Expense", "ict"),
    BANK("bank", "Banks", "Shared"),
    BRANCH("branch", "Bank Branches", "Shared"),
    FUND_SOURCES("fund_source", "Fund Sources", "Funds"),
}

@Composable
fun AdminMasterDataSection(
    state: AdminUiState,
    isOnline: Boolean,
    viewModel: AdminViewModel,
) {
    var selectedTab by remember { mutableStateOf(MasterTab.INCOME) }
    var showAddDialog by remember { mutableStateOf(false) }
    var renamingHead by remember { mutableStateOf<LedgerHead?>(null) }
    var editingDept by remember { mutableStateOf<DepartmentRecord?>(null) }
    var editingFund by remember { mutableStateOf<FundSource?>(null) }
    var query by remember { mutableStateOf("") }
    var pendingDeleteHead by remember { mutableStateOf<LedgerHead?>(null) }
    var pendingDeleteDepartment by remember { mutableStateOf<DepartmentRecord?>(null) }

    val normalizedQuery = query.trim()
    val visibleDepartments = state.departments.filter { it.division == selectedTab.division && (normalizedQuery.isEmpty() || it.name.contains(normalizedQuery, true) || it.description.orEmpty().contains(normalizedQuery, true)) }
    val visibleFunds = state.fundSources.filter { normalizedQuery.isEmpty() || it.name.contains(normalizedQuery, true) }
    val visibleHeads = state.heads.filter { it.kind == selectedTab.wireKind && (normalizedQuery.isEmpty() || it.name.contains(normalizedQuery, true) || it.description.orEmpty().contains(normalizedQuery, true)) }
    val selectedCount = when (selectedTab) {
        MasterTab.OFFICES, MasterTab.ICT_DEPARTMENTS -> state.departments.count { it.division == selectedTab.division }
        MasterTab.FUND_SOURCES -> state.fundSources.size
        else -> state.heads.count { it.kind == selectedTab.wireKind }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            WebDropdownField(
                value = selectedTab.name,
                options = MasterTab.entries.map { WebOption(it.name, it.label, it.group) },
                onValueChange = { id -> MasterTab.entries.firstOrNull { it.name == id }?.let { selectedTab = it; query = "" } },
                placeholder = "Choose a master list",
                label = "Master list",
                modifier = Modifier.fillMaxWidth(),
                searchable = true,
                testTag = "master_list_selector",
            )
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
                    Text(selectedTab.label, style = MaterialTheme.typography.titleMedium)
                    Button(
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 4.dp,
            pressedElevation = 1.dp,
            disabledElevation = 0.dp,
        ),
                        enabled = isOnline && !state.busy,
                        onClick = { showAddDialog = true },
                        modifier = Modifier.testTag("master_add_button"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Add")
                    }
                }
                Text("$selectedCount items · ${selectedTab.group}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (selectedCount > 8) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth().testTag("master_search_input"),
                        placeholder = { Text("Search ${selectedTab.label.lowercase()}…") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, contentDescription = "Clear search") } },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        ),
                    )
                }
            }

            when (selectedTab) {
                MasterTab.OFFICES, MasterTab.ICT_DEPARTMENTS -> {
                    items(visibleDepartments, key = { it.id }) { dept ->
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
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(dept.name, style = MaterialTheme.typography.titleSmall)
                                    Text(if (dept.active) "Active" else "Archived", style = MaterialTheme.typography.labelSmall, color = if (dept.active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (!dept.description.isNullOrBlank()) {
                                        Text(dept.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                TextButton(
                                    enabled = isOnline,
                                    onClick = { viewModel.updateDepartment(dept.id, DepartmentUpdateRequest(name = dept.name, description = dept.description, active = !dept.active, division = dept.division)) },
                                ) { Text(if (dept.active) "Archive" else "Enable", style = MaterialTheme.typography.labelSmall) }
                                IconButton(enabled = isOnline, onClick = { editingDept = dept }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit department")
                                }
                                IconButton(enabled = isOnline, onClick = { pendingDeleteDepartment = dept }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete department", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }

                MasterTab.FUND_SOURCES -> {
                    items(visibleFunds, key = { it.id }) { fs ->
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
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(fs.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Balance ${Money.formatBDT(fs.balancePaisa)} · ${if (fs.active) "Active" else "Archived"}",
                                        style = MonoAmountStyle,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                TextButton(
                                    enabled = isOnline,
                                    onClick = { viewModel.updateFundSource(fs.id, FundSourceUpdateRequest(fs.name, !fs.active)) },
                                ) { Text(if (fs.active) "Archive" else "Enable", style = MaterialTheme.typography.labelSmall) }
                                IconButton(enabled = isOnline, onClick = { editingFund = fs }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit fund source")
                                }
                            }
                        }
                    }
                }

                else -> {
                    items(visibleHeads, key = { it.id }) { h ->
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
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(h.name, style = MaterialTheme.typography.titleSmall, color = if (h.active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(if (h.active) "Active" else "Archived", style = MaterialTheme.typography.labelSmall, color = if (h.active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (!h.description.isNullOrBlank()) {
                                        Text(h.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                TextButton(
                                    enabled = isOnline,
                                    onClick = { viewModel.upsertHead(HeadUpsertRequest(kind = h.kind, name = h.name, description = h.description, active = !h.active)) },
                                ) { Text(if (h.active) "Archive" else "Enable", style = MaterialTheme.typography.labelSmall) }
                                IconButton(enabled = isOnline, onClick = { renamingHead = h }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Rename head")
                                }
                                IconButton(enabled = isOnline, onClick = { pendingDeleteHead = h }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete head", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }

    if (pendingDeleteHead != null) {
        val target = pendingDeleteHead!!
        AlertDialog(
            onDismissRequest = { pendingDeleteHead = null },
            title = { Text("Delete ${target.name}?") },
            text = { Text("This removes the name from future pick-lists. Existing transactions and historical reports remain unchanged.") },
            confirmButton = {
                Button(onClick = { pendingDeleteHead = null; viewModel.deleteHead(target.id) }, enabled = isOnline && !state.busy, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { pendingDeleteHead = null }) { Text("Cancel") } },
        )
    }

    if (pendingDeleteDepartment != null) {
        val target = pendingDeleteDepartment!!
        AlertDialog(
            onDismissRequest = { pendingDeleteDepartment = null },
            title = { Text("Delete ${target.name}?") },
            text = { Text("This removes the department from future pick-lists. Existing transactions and historical reports remain unchanged.") },
            confirmButton = {
                Button(onClick = { pendingDeleteDepartment = null; viewModel.deleteDepartment(target.id) }, enabled = isOnline && !state.busy, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { pendingDeleteDepartment = null }) { Text("Cancel") } },
        )
    }

    if (showAddDialog) {
        MasterAddDialog(
            tab = selectedTab,
            busy = state.busy,
            onDismiss = { showAddDialog = false },
            onSubmit = { name, desc, division ->
                when (selectedTab) {
                    MasterTab.OFFICES, MasterTab.ICT_DEPARTMENTS -> viewModel.upsertDepartment(
                        DepartmentUpsertRequest(name = name, description = desc.takeIf { it.isNotBlank() }, active = true, division = division),
                    ) { showAddDialog = false }
                    MasterTab.FUND_SOURCES -> viewModel.createFundSource(name) { showAddDialog = false }
                    else -> viewModel.upsertHead(
                        HeadUpsertRequest(kind = selectedTab.wireKind, name = name, description = desc.takeIf { it.isNotBlank() }, active = true),
                    ) { showAddDialog = false }
                }
            },
        )
    }

    if (renamingHead != null) {
        val h = renamingHead!!
        MasterRenameDialog(
            title = "Edit ${h.name}",
            initialName = h.name,
            initialDesc = h.description.orEmpty(),
            showActiveSwitch = false,
            initialActive = h.active,
            busy = state.busy,
            onDismiss = { renamingHead = null },
            onSubmit = { name, desc, _ ->
                viewModel.renameHead(h.id, HeadRenameRequest(name, desc)) { renamingHead = null }
            },
        )
    }

    if (editingDept != null) {
        val d = editingDept!!
        MasterRenameDialog(
            title = "Edit Department",
            initialName = d.name,
            initialDesc = d.description.orEmpty(),
            showActiveSwitch = true,
            initialActive = d.active,
            busy = state.busy,
            onDismiss = { editingDept = null },
            onSubmit = { name, desc, active ->
                viewModel.updateDepartment(d.id, DepartmentUpdateRequest(name, desc, active)) { editingDept = null }
            },
        )
    }

    if (editingFund != null) {
        val f = editingFund!!
        MasterRenameDialog(
            title = "Edit Fund Source",
            initialName = f.name,
            initialDesc = "",
            showDescField = false,
            showActiveSwitch = true,
            initialActive = f.active,
            busy = state.busy,
            onDismiss = { editingFund = null },
            onSubmit = { name, _, active ->
                viewModel.updateFundSource(f.id, FundSourceUpdateRequest(name, active)) { editingFund = null }
            },
        )
    }
}

@Composable
private fun MasterAddDialog(
    tab: MasterTab,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (String, String, String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    val departmentDivision = tab.division ?: "general"
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add to ${tab.label}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
            shape = MaterialTheme.shapes.medium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            ),
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("master_add_name"),
                )
                if (tab != MasterTab.FUND_SOURCES) {
                    OutlinedTextField(
            shape = MaterialTheme.shapes.medium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            ),
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text("Description (optional)") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            Button(
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 4.dp,
            pressedElevation = 1.dp,
            disabledElevation = 0.dp,
        ),enabled = !busy && name.trim().length >= 2, onClick = { onSubmit(name.trim(), desc.trim(), departmentDivision) }) {
                Text("Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun MasterRenameDialog(
    title: String,
    initialName: String,
    initialDesc: String,
    showDescField: Boolean = true,
    showActiveSwitch: Boolean,
    initialActive: Boolean,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (String, String, Boolean) -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    var desc by remember { mutableStateOf(initialDesc) }
    var active by remember { mutableStateOf(initialActive) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
            shape = MaterialTheme.shapes.medium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            ),value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (showDescField) {
                    OutlinedTextField(
            shape = MaterialTheme.shapes.medium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            ),value = desc, onValueChange = { desc = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
                }
                if (showActiveSwitch) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Active")
                        Switch(checked = active, onCheckedChange = { active = it })
                    }
                }
            }
        },
        confirmButton = {
            Button(
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 4.dp,
            pressedElevation = 1.dp,
            disabledElevation = 0.dp,
        ),enabled = !busy && name.trim().length >= 2, onClick = { onSubmit(name.trim(), desc.trim(), active) }) {
                Text("Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
