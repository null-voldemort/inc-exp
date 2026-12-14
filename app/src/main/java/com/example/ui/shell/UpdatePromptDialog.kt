package com.example.ui.shell

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.example.BuildConfig
import com.example.core.update.UpdateManager
import com.example.domain.update.UpdateState

@Composable
fun UpdatePromptDialog(
    state: UpdateState,
    manualCheckVisible: Boolean,
    updateManager: UpdateManager,
    onDismissManualFeedback: () -> Unit,
) {
    val context = LocalContext.current
    var canInstallUnknown by remember { mutableStateOf(updateManager.canRequestPackageInstalls()) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        canInstallUnknown = updateManager.canRequestPackageInstalls()
    }

    when (state) {
        UpdateState.Idle -> Unit

        UpdateState.Checking -> {
            if (!manualCheckVisible) return
            AlertDialog(
                onDismissRequest = onDismissManualFeedback,
                title = { Text("Checking for Updates") },
                text = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.height(24.dp).width(24.dp))
                        Text("Contacting release server…")
                    }
                },
                confirmButton = {
                    TextButton(onClick = onDismissManualFeedback) {
                        Text("Close")
                    }
                },
            )
        }

        UpdateState.UpToDate -> {
            if (!manualCheckVisible) return
            AlertDialog(
                onDismissRequest = {
                    updateManager.dismissIfOptional()
                    onDismissManualFeedback()
                },
                icon = {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                },
                title = { Text("Up to Date") },
                text = {
                    Text("You are running the latest version (${BuildConfig.VERSION_NAME}).")
                },
                confirmButton = {
                    Button(
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 4.dp,
            pressedElevation = 1.dp,
            disabledElevation = 0.dp,
        ),
                        onClick = {
                            updateManager.dismissIfOptional()
                            onDismissManualFeedback()
                        },
                        modifier = Modifier.testTag("update_up_to_date_ok"),
                    ) {
                        Text("OK")
                    }
                },
            )
        }

        is UpdateState.Available -> {
            val update = state.update
            val mandatory = update.mandatory
            AlertDialog(
                onDismissRequest = {
                    if (!mandatory) {
                        updateManager.dismissIfOptional()
                        onDismissManualFeedback()
                    }
                },
                properties = DialogProperties(
                    dismissOnBackPress = !mandatory,
                    dismissOnClickOutside = !mandatory,
                ),
                icon = {
                    Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                },
                title = {
                    Text(
                        if (mandatory) "Required Update Available" else "Update Available",
                    )
                },
                text = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                    ) {
                        Text(
                            text = "Version ${update.manifest.versionName} (${update.manifest.versionCode})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (mandatory) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = MaterialTheme.shapes.small,
                            ) {
                                Text(
                                    text = "This update is mandatory before continuing.",
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                )
                            }
                        }
                        if (update.manifest.releaseNotes.isNotBlank()) {
                            Text(
                                text = update.manifest.releaseNotes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
        ),
                        onClick = { updateManager.startDownload(update) },
                        modifier = Modifier.testTag("download_update_button"),
                    ) {
                        Text("Download & Install")
                    }
                },
                dismissButton = if (!mandatory) {
                    {
                        TextButton(
                            onClick = {
                                updateManager.dismissIfOptional()
                                onDismissManualFeedback()
                            },
                            modifier = Modifier.testTag("dismiss_update_button"),
                        ) {
                            Text("Later")
                        }
                    }
                } else {
                    null
                },
            )
        }

        is UpdateState.Downloading -> {
            AlertDialog(
                onDismissRequest = {},
                properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
                title = { Text("Downloading Update") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LinearProgressIndicator(
                            progress = { (state.progressPercent.coerceIn(0, 100)) / 100f },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = "${state.progressPercent}% downloaded…",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                },
                confirmButton = {},
            )
        }

        UpdateState.Verifying -> {
            AlertDialog(
                onDismissRequest = {},
                properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
                icon = {
                    Icon(Icons.Rounded.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                },
                title = { Text("Verifying Package") },
                text = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.height(24.dp).width(24.dp))
                        Text("Checking SHA-256 and signing certificate…")
                    }
                },
                confirmButton = {},
            )
        }

        is UpdateState.ReadyToInstall -> {
            val mandatory = state.update.mandatory
            AlertDialog(
                onDismissRequest = {
                    if (!mandatory) {
                        updateManager.dismissIfOptional()
                        onDismissManualFeedback()
                    }
                },
                properties = DialogProperties(
                    dismissOnBackPress = !mandatory,
                    dismissOnClickOutside = !mandatory,
                ),
                icon = {
                    Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                },
                title = { Text("Ready to Install") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Version ${state.update.manifest.versionName} passed integrity and signature verification.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        if (!canInstallUnknown) {
                            Text(
                                "Allow Income & Expense to install updates in Android settings, then return to complete installation.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                confirmButton = {
                    if (canInstallUnknown) {
                        Button(
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 4.dp,
            pressedElevation = 1.dp,
            disabledElevation = 0.dp,
        ),
                            onClick = {
                                launchIntentSafely(context, updateManager.createInstallApkIntent(state.apkFile))
                            },
                            modifier = Modifier.testTag("install_verified_apk_button"),
                        ) {
                            Text("Install Update")
                        }
                    } else {
                        Button(
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 4.dp,
            pressedElevation = 1.dp,
            disabledElevation = 0.dp,
        ),
                            onClick = {
                                launchIntentSafely(context, updateManager.createInstallPermissionIntent())
                            },
                            modifier = Modifier.testTag("grant_install_permission_button"),
                        ) {
                            Text("Allow App Installs")
                        }
                    }
                },
                dismissButton = if (!mandatory) {
                    {
                        OutlinedButton(
                            onClick = {
                                updateManager.dismissIfOptional()
                                onDismissManualFeedback()
                            },
                        ) {
                            Text("Cancel")
                        }
                    }
                } else {
                    null
                },
            )
        }

        is UpdateState.Error -> {
            if (!manualCheckVisible && !state.mandatory) return
            AlertDialog(
                onDismissRequest = {
                    if (!state.mandatory) {
                        updateManager.dismissIfOptional()
                        onDismissManualFeedback()
                    }
                },
                properties = DialogProperties(
                    dismissOnBackPress = !state.mandatory,
                    dismissOnClickOutside = !state.mandatory,
                ),
                icon = {
                    Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                },
                title = { Text("Update Notice") },
                text = { Text(state.message) },
                confirmButton = {
                    Button(
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 4.dp,
            pressedElevation = 1.dp,
            disabledElevation = 0.dp,
        ),
                        onClick = { updateManager.checkNow(silentIfUpToDate = false) },
                    ) {
                        Text("Retry")
                    }
                },
                dismissButton = if (!state.mandatory) {
                    {
                        TextButton(
                            onClick = {
                                updateManager.dismissIfOptional()
                                onDismissManualFeedback()
                            },
                        ) {
                            Text("Close")
                        }
                    }
                } else {
                    null
                },
            )
        }
    }
}

private fun launchIntentSafely(context: Context, intent: Intent) {
    runCatching { context.startActivity(intent) }
}
