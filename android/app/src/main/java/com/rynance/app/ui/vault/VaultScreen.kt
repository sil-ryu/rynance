package com.rynance.app.ui.vault

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rynance.app.data.remote.dto.UnlockRequestDto
import com.rynance.app.data.remote.dto.UnlockStatus
import com.rynance.app.data.remote.dto.VaultResponse
import com.rynance.app.domain.model.Money
import com.rynance.app.domain.model.TimeFormat
import com.rynance.app.domain.model.UnlockRules
import com.rynance.app.ui.components.EmptyState
import com.rynance.app.ui.components.EnsoRing
import com.rynance.app.ui.components.ErrorState
import com.rynance.app.ui.components.GhostButton
import com.rynance.app.ui.components.GlowButton
import com.rynance.app.ui.components.LoadingState
import com.rynance.app.ui.components.MessageEffect
import com.rynance.app.ui.components.MoneyText
import com.rynance.app.ui.components.RuleViolationCard
import com.rynance.app.ui.components.RuneCard
import com.rynance.app.ui.components.RuneLabel
import com.rynance.app.ui.components.RuneTitle
import com.rynance.app.ui.components.ScreenHeader
import com.rynance.app.ui.components.SectionDivider
import com.rynance.app.ui.components.StatLine
import com.rynance.app.ui.components.StatusPill
import com.rynance.app.ui.components.color
import com.rynance.app.ui.components.label
import com.rynance.app.ui.components.rememberNow
import com.rynance.app.ui.rynanceViewModel
import com.rynance.app.ui.security.rememberBiometricGate
import com.rynance.app.ui.theme.Amber
import com.rynance.app.ui.theme.Brass
import com.rynance.app.ui.theme.Crimson
import com.rynance.app.ui.theme.Jade
import com.rynance.app.ui.theme.MutedInk
import com.rynance.app.ui.theme.NumberStyles
import com.rynance.app.ui.theme.Parchment
import com.rynance.app.ui.theme.SlateRaised

@Composable
fun VaultScreen() {
    val vm = rynanceViewModel { VaultViewModel(it.financeRepository) }
    val state by vm.state.collectAsStateWithLifecycle()
    val gate = rememberBiometricGate()
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    var confirmCancelId by rememberSaveable { mutableStateOf<String?>(null) }
    MessageEffect(state.message, vm::messageShown)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { ScreenHeader("Vault", "Savings lock") }
        val vault = state.vault
        when {
            vault == null && state.loading -> item { LoadingState(message = "Unsealing the ledger…") }
            vault == null -> item { ErrorState(state.error ?: "Vault unavailable.", onRetry = vm::load) }
            else -> {
                item { VaultRingCard(vault, state.pendingAmountMinor) }
                state.violation?.let { v ->
                    item {
                        Column {
                            RuleViolationCard(v)
                            TextButton(onClick = vm::dismissViolation) { Text("Dismiss", color = MutedInk) }
                        }
                    }
                }
                item {
                    Column {
                        GlowButton(
                            text = "Request access",
                            onClick = {
                                vm.clearSheetError()
                                sheetOpen = true
                            },
                            enabled = !state.hasPending && vault.balanceMinor > 0,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        val hint = when {
                            state.hasPending -> "One request at a time. Resolve the pending request below first."
                            vault.balanceMinor <= 0 -> "The vault is empty. Income allocations will fill it."
                            else -> "Access is for emergencies, the New Year window, or a planned trip."
                        }
                        Text(
                            hint,
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedInk,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                        )
                    }
                }
                item { RulesCard(vault) }
                item { SectionDivider(label = "Requests") }
                if (vault.requests.isEmpty()) {
                    item {
                        EmptyState(
                            title = "Sealed and silent",
                            body = "No unlock requests. Every day the vault stays closed, future you gets richer.",
                            glyph = "◎",
                        )
                    }
                } else {
                    items(vault.requests, key = { it.id }) { req ->
                        UnlockRequestCard(
                            request = req,
                            busy = state.busyId == req.id,
                            onRelease = {
                                gate.guard(
                                    title = "Release ${Money.format(req.amountMinor)}",
                                    subtitle = "Funds move from the Vault to your Allowance",
                                ) { vm.release(req.id) }
                            },
                            onCancel = { confirmCancelId = req.id },
                        )
                    }
                }
            }
        }
    }

    val vault = state.vault
    if (sheetOpen && vault != null) {
        UnlockRequestSheet(
            vault = vault,
            hasPending = state.hasPending,
            submitting = state.submitting,
            serverError = state.sheetError,
            serverErrorIsRule = state.sheetErrorIsRule,
            createdSignal = state.createdSignal,
            onDismiss = { sheetOpen = false },
            onClearError = vm::clearSheetError,
            onSubmit = { reason, amount, note, tripDate ->
                gate.guard(
                    title = "Seal unlock request",
                    subtitle = "${reason.label()} · ${Money.format(amount)}",
                ) { vm.create(reason, amount, note, tripDate) }
            },
        )
    }

    confirmCancelId?.let { id ->
        AlertDialog(
            onDismissRequest = { confirmCancelId = null },
            containerColor = SlateRaised,
            title = { Text("CANCEL REQUEST?", style = MaterialTheme.typography.titleMedium, color = Parchment) },
            text = {
                Text(
                    "The funds stay locked in the vault. You can make a new request later.",
                    color = MutedInk,
                )
            },
            confirmButton = {
                GlowButton("Cancel request", onClick = {
                    confirmCancelId = null
                    vm.cancel(id)
                })
            },
            dismissButton = {
                GhostButton("Keep it", onClick = { confirmCancelId = null }, color = MutedInk)
            },
        )
    }
}

@Composable
private fun VaultRingCard(vault: VaultResponse, pendingMinor: Long) {
    val sealedFraction = if (vault.balanceMinor <= 0) 0f else {
        ((vault.balanceMinor - pendingMinor).toDouble() / vault.balanceMinor).toFloat().coerceIn(0f, 1f)
    }
    RuneCard(Modifier.fillMaxWidth(), glow = Jade, borderColor = Jade.copy(alpha = 0.5f)) {
        EnsoRing(
            progress = sealedFraction,
            strokeWidth = 16.dp,
            modifier = Modifier
                .size(240.dp)
                .align(Alignment.CenterHorizontally),
            contentDescription = "Vault balance ${Money.format(vault.balanceMinor)}, " +
                "${(sealedFraction * 100).toInt()} percent sealed",
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                RuneLabel("Sealed")
                MoneyText(vault.balanceMinor, style = NumberStyles.Large, color = Parchment, withDecimals = false)
                if (pendingMinor > 0) {
                    Text(
                        "${Money.format(pendingMinor)} requested",
                        style = NumberStyles.Small,
                        color = Amber,
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "Half of every paycheck rests here. It leaves only for emergencies, the New Year, or a planned journey.",
            style = MaterialTheme.typography.bodySmall,
            color = MutedInk,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun RulesCard(vault: VaultResponse) {
    val r = vault.rules
    RuneCard(Modifier.fillMaxWidth()) {
        RuneTitle("Rules of the vault")
        Spacer(Modifier.height(8.dp))
        StatLine("Emergency cooldown", "${r.emergencyCooldownHours} h")
        StatLine("Trip notice", "${r.tripNoticeDays} days")
        StatLine(
            "Trip maximum",
            "${r.tripMaxPct}% · ${Money.formatWhole(UnlockRules.tripMaxMinor(vault.balanceMinor, r.tripMaxPct))}",
        )
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
            Text(
                "New Year window ${r.newYearWindow.start} → ${r.newYearWindow.end}",
                style = MaterialTheme.typography.bodyMedium,
                color = MutedInk,
                modifier = Modifier.weight(1f),
            )
            StatusPill(if (r.newYearOpenNow) "Open" else "Closed", if (r.newYearOpenNow) Jade else MutedInk)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "Trip funds become available 2 days before departure. Emergency funds after the cooldown.",
            style = MaterialTheme.typography.bodySmall,
            color = MutedInk,
        )
    }
}

@Composable
private fun UnlockRequestCard(
    request: UnlockRequestDto,
    busy: Boolean,
    onRelease: () -> Unit,
    onCancel: () -> Unit,
) {
    val now by rememberNow()
    val remaining = TimeFormat.millisUntil(request.availableAt, now)
    val pending = request.status == UnlockStatus.PENDING
    val accent = request.reason.color()
    RuneCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = if (pending) accent.copy(alpha = 0.6f) else Brass.copy(alpha = 0.25f),
        glow = if (pending && remaining <= 0) Jade else null,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            StatusPill(request.reason.label(), accent)
            Spacer(Modifier.size(8.dp))
            StatusPill(request.status.name, request.status.color())
            Spacer(Modifier.weight(1f))
            MoneyText(request.amountMinor, style = NumberStyles.Medium, color = Parchment)
        }
        Spacer(Modifier.height(8.dp))
        Text("“${request.note}”", style = MaterialTheme.typography.bodyMedium, color = Parchment)
        request.tripStartDate?.let {
            Text("Trip starts ${TimeFormat.date(it)}", style = MaterialTheme.typography.bodySmall, color = MutedInk)
        }
        Text(
            "Requested ${TimeFormat.dateTime(request.createdAt)}",
            style = MaterialTheme.typography.bodySmall,
            color = MutedInk,
        )
        if (request.resolvedAt != null) {
            Text(
                "Resolved ${TimeFormat.dateTime(request.resolvedAt)}",
                style = MaterialTheme.typography.bodySmall,
                color = MutedInk,
            )
        }
        if (pending) {
            Spacer(Modifier.height(10.dp))
            if (remaining > 0) {
                RuneLabel("Opens in")
                Text(TimeFormat.countdown(remaining), style = NumberStyles.Large, color = Amber)
                Text(
                    "Available ${TimeFormat.dateTime(request.availableAt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedInk,
                )
            } else {
                Text("Available now", style = NumberStyles.Medium, color = Jade)
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlowButton(
                    text = "Release",
                    onClick = onRelease,
                    enabled = remaining <= 0,
                    loading = busy,
                    modifier = Modifier.weight(1f),
                )
                GhostButton(
                    text = "Cancel",
                    onClick = onCancel,
                    enabled = !busy,
                    color = Crimson,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
