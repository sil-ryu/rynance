package com.rynance.app.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rynance.app.ui.components.EnsoRing
import com.rynance.app.ui.components.GhostButton
import com.rynance.app.ui.components.GlowButton
import com.rynance.app.ui.components.RuneCard
import com.rynance.app.ui.components.RuneChip
import com.rynance.app.ui.components.RuneLabel
import com.rynance.app.ui.components.RuneTextField
import com.rynance.app.ui.components.SectionDivider
import com.rynance.app.ui.rynanceViewModel
import com.rynance.app.ui.theme.Brass
import com.rynance.app.ui.theme.Crimson
import com.rynance.app.ui.theme.Jade
import com.rynance.app.ui.theme.MutedInk
import com.rynance.app.ui.theme.NumberStyles
import com.rynance.app.ui.theme.Obsidian
import com.rynance.app.ui.theme.Parchment
import com.rynance.app.ui.theme.SlateRaised

@Composable
fun AuthScreen(modifier: Modifier = Modifier) {
    val vm = rynanceViewModel { AuthViewModel(it.authRepository, it.prefs) }
    val state by vm.state.collectAsStateWithLifecycle()
    var showPassword by rememberSaveable { mutableStateOf(false) }
    var showServerDialog by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Obsidian)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(24.dp))
        EnsoRing(
            progress = 1f,
            strokeWidth = 9.dp,
            modifier = Modifier.size(120.dp),
            contentDescription = "Rynance emblem",
        ) {
            Text("◆", style = MaterialTheme.typography.headlineLarge, color = Brass)
        }
        Spacer(Modifier.height(16.dp))
        Text("RYNANCE", style = MaterialTheme.typography.displaySmall, color = Parchment)
        Text(
            "Discipline, sealed. Your income, allocated before impulse can reach it.",
            style = MaterialTheme.typography.bodyMedium,
            color = MutedInk,
            textAlign = TextAlign.Center,
        )
        SectionDivider()

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            RuneChip(
                text = "Sign in",
                selected = !state.isRegister,
                onClick = { vm.setMode(false) },
                modifier = Modifier.weight(1f),
            )
            RuneChip(
                text = "Create account",
                selected = state.isRegister,
                onClick = { vm.setMode(true) },
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(16.dp))

        RuneCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (state.isRegister) {
                    RuneTextField(
                        value = state.name,
                        onValueChange = vm::onName,
                        label = "Name",
                        capitalization = KeyboardCapitalization.Words,
                    )
                    RuneTextField(
                        value = state.occupation,
                        onValueChange = vm::onOccupation,
                        label = "Occupation (optional)",
                        supportingText = "e.g. R&D",
                    )
                }
                RuneTextField(
                    value = state.email,
                    onValueChange = vm::onEmail,
                    label = "Email",
                    keyboardType = KeyboardType.Email,
                    isError = state.emailError != null,
                    supportingText = state.emailError,
                )
                RuneTextField(
                    value = state.password,
                    onValueChange = vm::onPassword,
                    label = "Password",
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done,
                    isError = state.passwordError != null,
                    supportingText = state.passwordError ?: if (state.isRegister) "Minimum 8 characters" else null,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailing = {
                        TextButton(onClick = { showPassword = !showPassword }) {
                            Text(if (showPassword) "Hide" else "Show", color = Jade)
                        }
                    },
                )
                if (state.error != null) {
                    Text(state.error!!, color = Crimson, style = MaterialTheme.typography.bodyMedium)
                }
                GlowButton(
                    text = if (state.isRegister) "Forge my account" else "Enter the sanctum",
                    onClick = vm::submit,
                    enabled = state.canSubmit,
                    loading = state.loading,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        Spacer(Modifier.height(20.dp))
        RuneLabel("Server")
        Text(state.baseUrl, style = NumberStyles.Small, color = MutedInk, textAlign = TextAlign.Center)
        if (state.serverStatus != null) {
            Text(state.serverStatus!!, style = MaterialTheme.typography.bodySmall, color = Parchment)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = vm::testServer, enabled = !state.testingServer) {
                Text(if (state.testingServer) "Testing…" else "Test connection", color = Jade)
            }
            TextButton(onClick = { showServerDialog = true }) { Text("Change", color = Brass) }
        }
        Spacer(Modifier.height(24.dp))
    }

    if (showServerDialog) {
        ServerAddressDialog(
            current = state.baseUrl,
            onDismiss = { showServerDialog = false },
            onSave = { raw -> vm.saveBaseUrl(raw).also { ok -> if (ok) showServerDialog = false } },
        )
    }
}

/** Shared with Codex: edit the backend address (emulator 10.0.2.2 vs LAN IP for a phone). */
@Composable
fun ServerAddressDialog(
    current: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Boolean,
) {
    var text by remember { mutableStateOf(current) }
    var invalid by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SlateRaised,
        title = { Text("SERVER ADDRESS", style = MaterialTheme.typography.titleMedium, color = Parchment) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Emulator: http://10.0.2.2:3000/api/v1/\nPhone on Wi-Fi: http://<your PC's LAN IP>:3000/api/v1/\nLeave empty to restore the default.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedInk,
                )
                RuneTextField(
                    value = text,
                    onValueChange = { text = it; invalid = false },
                    label = "Base URL",
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Done,
                    isError = invalid,
                    supportingText = if (invalid) "Not a valid http(s) address" else null,
                )
            }
        },
        confirmButton = {
            GlowButton(text = "Save", onClick = { invalid = !onSave(text) })
        },
        dismissButton = {
            GhostButton(text = "Cancel", onClick = onDismiss, color = MutedInk)
        },
    )
}
