package com.example.ui.auth

import com.example.ui.theme.cardBorder
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.time.DhakaTime
import java.util.Locale

@Composable
fun LoginScreen(
    needsFirstAdminSetup: Boolean,
    reasonMessage: String?,
    actionState: AuthActionState,
    onLogin: (username: String, password: String, screen: String, tz: String, lang: String) -> Unit,
    onSetupAdmin: (
        username: String,
        displayName: String,
        password: String,
        confirmPassword: String,
        screen: String,
        tz: String,
        lang: String,
    ) -> Unit,
) {
    var username by rememberSaveable { mutableStateOf("") }
    var displayName by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    val cfg = LocalConfiguration.current
    val screenSpec = "${cfg.screenWidthDp}x${cfg.screenHeightDp}"
    val tz = DhakaTime.DHAKA_ZONE.id
    val lang = Locale.getDefault().toLanguageTag()
    val logoPulse by rememberInfiniteTransition(label = "login-logo").animateFloat(
        initialValue = 0.97f,
        targetValue = 1.035f,
        animationSpec = infiniteRepeatable(animation = tween(1_800), repeatMode = RepeatMode.Reverse),
        label = "login-logo-pulse",
    )

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { innerPadding ->
        val canvas = MaterialTheme.colorScheme.background
        val accent = MaterialTheme.colorScheme.primary
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.radialGradient(listOf(accent.copy(alpha = 0.13f), canvas), radius = 1100f))
                .padding(innerPadding),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 18.dp, end = 18.dp)
                    .size(118.dp)
                    .shadow(18.dp, CircleShape)
                    .background(Brush.radialGradient(listOf(accent.copy(alpha = 0.18f), accent.copy(alpha = 0.01f))), CircleShape),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 14.dp, bottom = 18.dp)
                    .size(82.dp)
                    .shadow(14.dp, CircleShape)
                    .background(Brush.radialGradient(listOf(accent.copy(alpha = 0.14f), accent.copy(alpha = 0.01f))), CircleShape),
            )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Column(
                modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Surface(
                    shape = RoundedCornerShape(30.dp),
                    // The Income & Expense wordmark is deep navy; keep this branded panel
                    // softly light in every theme so the logo remains legible in dark mode.
                    color = Color(0xFFF1F3F7),
                    border = cardBorder(),
                    shadowElevation = 12.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            shape = CircleShape,
                            modifier = Modifier.size(58.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Rounded.AccountBalanceWallet,
                                    contentDescription = null,
                                    modifier = Modifier.size(30.dp).graphicsLayer(scaleX = logoPulse, scaleY = logoPulse),
                                )
                            }
                        }
                        Spacer(Modifier.size(14.dp))
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color(0xFF172B4D),
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.app_tagline),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = if (needsFirstAdminSetup) {
                        stringResource(R.string.first_admin_subtitle)
                    } else {
                        stringResource(R.string.sign_in_subtitle)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (cfg.screenWidthDp >= 600) {
                    Spacer(Modifier.height(8.dp))
                    ClayLoginStage(busy = actionState.busy)
                }
                Spacer(Modifier.height(16.dp))

                if (!reasonMessage.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    ) {
                        Text(
                            text = reasonMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }

                Card(
                    shape = RoundedCornerShape(32.dp),
                    border = cardBorder(),
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 8.dp, pressedElevation = 4.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (needsFirstAdminSetup) {
                            OutlinedTextField(
                            shape = RoundedCornerShape(18.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            ),
                                value = displayName,
                                onValueChange = { displayName = it },
                                label = { Text(stringResource(R.string.full_name_label)) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                modifier = Modifier.fillMaxWidth().testTag("setup_display_name_input"),
                            )
                        }

                        OutlinedTextField(
                            shape = RoundedCornerShape(18.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            ),
                            value = username,
                            onValueChange = { username = it },
                            label = { Text(stringResource(R.string.username_label)) },
                            leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Ascii,
                                imeAction = ImeAction.Next,
                            ),
                            modifier = Modifier.fillMaxWidth().testTag("login_username_input"),
                        )

                        OutlinedTextField(
                            shape = RoundedCornerShape(18.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            ),
                            value = password,
                            onValueChange = { password = it },
                            label = { Text(stringResource(R.string.password_label)) },
                            leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                            trailingIcon = {
                                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                    Icon(
                                        imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = stringResource(R.string.toggle_password_visibility),
                                    )
                                }
                            },
                            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = if (needsFirstAdminSetup) ImeAction.Next else ImeAction.Done,
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    if (!needsFirstAdminSetup && !actionState.busy && actionState.lockoutRemainingSeconds <= 0) {
                                        onLogin(username, password, screenSpec, tz, lang)
                                    }
                                },
                            ),
                            modifier = Modifier.fillMaxWidth().testTag("login_password_input"),
                        )

                        if (needsFirstAdminSetup) {
                            OutlinedTextField(
                            shape = RoundedCornerShape(18.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            ),
                                value = confirmPassword,
                                onValueChange = { confirmPassword = it },
                                label = { Text(stringResource(R.string.confirm_password_label)) },
                                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Done,
                                ),
                                modifier = Modifier.fillMaxWidth().testTag("setup_confirm_password_input"),
                            )
                        }

                        if (actionState.lockoutRemainingSeconds > 0) {
                            val mins = actionState.lockoutRemainingSeconds / 60
                            val secs = actionState.lockoutRemainingSeconds % 60
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.rate_limit_countdown,
                                        String.format(Locale.US, "%d:%02d", mins, secs),
                                    ),
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(10.dp),
                                )
                            }
                        } else if (actionState.error != null) {
                            Text(
                                text = actionState.error,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }

                        Button(
                            shape = RoundedCornerShape(22.dp),
                            elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 4.dp,
            pressedElevation = 1.dp,
            disabledElevation = 0.dp,
        ),
                            onClick = {
                                if (needsFirstAdminSetup) {
                                    onSetupAdmin(username, displayName, password, confirmPassword, screenSpec, tz, lang)
                                } else {
                                    onLogin(username, password, screenSpec, tz, lang)
                                }
                            },
                            enabled = !actionState.busy && actionState.lockoutRemainingSeconds <= 0,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("login_submit_button"),
                        ) {
                            if (actionState.busy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                            } else {
                                Text(
                                    if (needsFirstAdminSetup) {
                                        stringResource(R.string.create_admin_button)
                                    } else {
                                        stringResource(R.string.sign_in_button)
                                    },
                                )
                            }
                        }
                    }
                }

            }
        }
        }
    }
}

@Composable
private fun ClayLoginStage(busy: Boolean) {
    val transition = rememberInfiniteTransition(label = "clay-login-stage")
    val floatY by transition.animateFloat(
        initialValue = 0f,
        targetValue = -7f,
        animationSpec = infiniteRepeatable(tween(2_000), repeatMode = RepeatMode.Reverse),
        label = "clay-coin-float",
    )
    val pulse by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.88f,
        animationSpec = infiniteRepeatable(tween(850), repeatMode = RepeatMode.Reverse),
        label = "clay-bars-pulse",
    )
    val accent = MaterialTheme.colorScheme.primary
    val heights = listOf(0.40f, 0.59f, 0.78f, 1f)

    Box(modifier = Modifier.fillMaxWidth().widthIn(max = 330.dp).height(112.dp)) {
        Row(
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(0.84f).height(92.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            heights.forEachIndexed { index, ratio ->
                val shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 12.dp, bottomEnd = 12.dp)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(ratio)
                        .graphicsLayer(scaleY = if (busy) pulse else 1f)
                        .shadow(9.dp, shape)
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    accent.copy(alpha = 0.48f + index * 0.10f),
                                    accent.copy(alpha = 0.92f),
                                ),
                            ),
                            shape,
                        ),
                )
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 8.dp)
                .offset(y = floatY.dp)
                .size(48.dp)
                .shadow(12.dp, CircleShape)
                .background(
                    Brush.radialGradient(listOf(Color.White.copy(alpha = 0.95f), accent)),
                    CircleShape,
                )
                .border(1.dp, Color.White.copy(alpha = 0.42f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .border(2.dp, MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.26f), CircleShape),
            )
        }
    }
}
