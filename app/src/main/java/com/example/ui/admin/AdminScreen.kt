package com.example.ui.admin

import com.example.ui.theme.cardBorder
import com.example.ui.components.WebDropdownField
import com.example.ui.components.WebOption
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.TableView
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.UserRole
import com.example.ui.auth.AuthActionState
import com.example.ui.theme.AppThemeMode

private data class AdminHubTile(
    val section: AdminSection,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
)

private val ADMIN_TILES = listOf(
    AdminHubTile(AdminSection.USERS, "Users & Roles", "Create accounts, assign roles, reset passwords", Icons.Rounded.Group),
    AdminHubTile(AdminSection.MASTER_DATA, "Master Data", "Heads, banks, payees, departments & fund sources", Icons.Rounded.Category),
    AdminHubTile(AdminSection.EXPENSE_SETUP, "Expense Setup", "Categories, workflows, resellers, ICT people, suppliers & products", Icons.Rounded.Category),
    AdminHubTile(AdminSection.LOCKS_AUDIT, "Locks & Audit", "Period close locks and hash-chain verification", Icons.Rounded.Lock),
    AdminHubTile(AdminSection.ACTIVITY_SECURITY, "Activity & Security", "User actions and authentication audit log", Icons.Rounded.Security),
    AdminHubTile(AdminSection.BIN, "Voided Bin", "Inspect voided entries and restore mistaken voids", Icons.Rounded.DeleteSweep),
    AdminHubTile(AdminSection.BACKUP_WIPE, "Backup, Restore & Wipe", "SQLite/JSON snapshots, restore & database wipe", Icons.Rounded.Backup),
    AdminHubTile(AdminSection.IMPORT, "Excel Import", "Preview, validate, and commit .xlsx workbooks", Icons.Rounded.TableView),
    AdminHubTile(AdminSection.APPEARANCE, "Web Login Appearance", "Set the web sign-in theme; Android keeps its original login screen", Icons.Rounded.Category),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminScreen(
    state: AdminUiState,
    userRole: UserRole,
    currentUserId: String,
    isOnline: Boolean,
    onOpenSection: (AdminSection) -> Unit,
    onBack: () -> Unit,
    viewModel: AdminViewModel,
    onOpenTransactionId: (String) -> Unit,
    onFactoryReset: () -> Unit,
    globalLoginTheme: String?,
    globalThemeActionState: AuthActionState,
    onUpdateGlobalLoginTheme: (String?) -> Unit,
) {
    if (!userRole.isAdmin) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Administration") },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    },
                )
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = MaterialTheme.colorScheme.error,
                    )
                    Text("Admin Access Required", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Only Finance Admins can manage users, master data, period locks, backups, and imports.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        return
    }

    if (state.section != AdminSection.HUB) {
        BackHandler { onOpenSection(AdminSection.HUB) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.section.label) },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (state.section == AdminSection.HUB) {
                                onBack()
                            } else {
                                onOpenSection(AdminSection.HUB)
                            }
                        },
                        modifier = Modifier.testTag("admin_back_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (state.rateLimitSecondsRemaining > 0) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    shape = MaterialTheme.shapes.small,
                ) {
                    Text(
                        "Rate limited. Try again in ${state.rateLimitSecondsRemaining}s.",
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            state.error?.let { err ->
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                ) {
                    Text(
                        err,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            state.message?.let { msg ->
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                ) {
                    Text(
                        msg,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            when (state.section) {
                AdminSection.HUB -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(ADMIN_TILES, key = { it.section.name }) { tile ->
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
                                    .testTag("admin_tile_${tile.section.name.lowercase()}")
                                    .clickable { onOpenSection(tile.section) },
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = MaterialTheme.shapes.medium,
                                        modifier = Modifier.size(44.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                tile.icon,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(tile.title, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            tile.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                                }
                            }
                        }
                        item { Spacer(modifier = Modifier.height(24.dp)) }
                    }
                }

                AdminSection.USERS -> AdminUsersSection(
                    state = state,
                    currentUserId = currentUserId,
                    isOnline = isOnline,
                    viewModel = viewModel,
                )

                AdminSection.MASTER_DATA -> AdminMasterDataSection(
                    state = state,
                    isOnline = isOnline,
                    viewModel = viewModel,
                )

                AdminSection.EXPENSE_SETUP -> AdminExpenseSetupSection(
                    state = state,
                    isOnline = isOnline,
                    viewModel = viewModel,
                )

                AdminSection.LOCKS_AUDIT -> AdminLocksAuditSection(
                    state = state,
                    isOnline = isOnline,
                    viewModel = viewModel,
                    onOpenTransactionId = onOpenTransactionId,
                )

                AdminSection.ACTIVITY_SECURITY -> AdminActivitySecuritySection(
                    state = state,
                    onRefresh = { viewModel.refreshGovernance() },
                )

                AdminSection.BIN -> AdminBinSection(
                    state = state,
                    isOnline = isOnline,
                    onRefresh = { viewModel.refreshBin() },
                    onLoadMore = { viewModel.loadMoreBin() },
                    onRestore = { viewModel.restoreFromBin(it) },
                    onOpenTransactionId = onOpenTransactionId,
                )

                AdminSection.BACKUP_WIPE -> AdminBackupWipeSection(
                    state = state,
                    isOnline = isOnline,
                    viewModel = viewModel,
                    onFactoryReset = onFactoryReset,
                )

                AdminSection.IMPORT -> AdminImportSection(
                    state = state,
                    isOnline = isOnline,
                    viewModel = viewModel,
                )

                AdminSection.APPEARANCE -> AdminLoginThemeSection(
                    theme = globalLoginTheme,
                    isOnline = isOnline,
                    busy = globalThemeActionState.busy,
                    error = globalThemeActionState.error,
                    message = globalThemeActionState.successMessage,
                    onSelectTheme = onUpdateGlobalLoginTheme,
                )
            }
        }
    }
}


@Composable
private fun AdminLoginThemeSection(
    theme: String?,
    isOnline: Boolean,
    busy: Boolean,
    error: String?,
    message: String?,
    onSelectTheme: (String?) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Global web sign-in appearance", style = MaterialTheme.typography.titleMedium)
        Text(
            "This controls the web app sign-in screen for everyone. The native Android app keeps its original sign-in design and appearance; this setting does not change it or any signed-in user's personal theme.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        WebDropdownField(
            value = theme ?: "system",
            options = listOf(WebOption("system", "Follow device system", "Each device uses its own light or dark mode")) +
                AppThemeMode.entries.map { mode -> WebOption(mode.wireId, "${mode.label} · ${mode.wireId}", mode.subtitle) },
            onValueChange = { selected -> onSelectTheme(selected.takeUnless { it == "system" }) },
            placeholder = "Choose web sign-in theme",
            label = "Global web sign-in theme",
            enabled = isOnline && !busy,
            searchable = true,
        )
        if (busy) {
            androidx.compose.material3.CircularProgressIndicator()
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        message?.let { Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall) }
        if (!isOnline) {
            Text("Connect to the server to change the web sign-in theme.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
