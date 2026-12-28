package com.rynance.app.ui.codex

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rynance.app.data.remote.dto.BankLinkDto
import com.rynance.app.data.remote.dto.BankProvider
import com.rynance.app.data.remote.dto.PendingChangeDto
import com.rynance.app.domain.model.AllocationMath
import com.rynance.app.domain.model.AllocationSplit
import com.rynance.app.domain.model.Iban
import com.rynance.app.domain.model.Money
import com.rynance.app.domain.model.SettingsRules
import com.rynance.app.domain.model.TimeFormat
import com.rynance.app.ui.auth.ServerAddressDialog
import com.rynance.app.ui.components.EmptyState
import com.rynance.app.ui.components.ErrorState
import com.rynance.app.ui.components.GhostButton
import com.rynance.app.ui.components.GlowButton
import com.rynance.app.ui.components.LoadingState
import com.rynance.app.ui.components.MessageEffect
import com.rynance.app.ui.components.MoneyText
import com.rynance.app.ui.components.RuneCard
import com.rynance.app.ui.components.RuneChip
import com.rynance.app.ui.components.RuneLabel
import com.rynance.app.ui.components.RuneTextField
import com.rynance.app.ui.components.RuneTitle
import com.rynance.app.ui.components.ScreenHeader
import com.rynance.app.ui.components.StatLine
import com.rynance.app.ui.components.StatusPill
import com.rynance.app.ui.components.rememberNow
import com.rynance.app.ui.rynanceViewModel
import com.rynance.app.ui.security.rememberBiometricGate
import com.rynance.app.ui.theme.Amber
import com.rynance.app.ui.theme.Brass
import com.rynance.app.ui.theme.BrassDim
import com.rynance.app.ui.theme.BucketColors
import com.rynance.app.ui.theme.Crimson
import com.rynance.app.ui.theme.Jade
import com.rynance.app.ui.theme.MutedInk
import com.rynance.app.ui.theme.NeonCyan
import com.rynance.app.ui.theme.NumberStyles
import com.rynance.app.ui.theme.Parchment
import com.rynance.app.ui.theme.RuneShapes
import com.rynance.app.ui.theme.SlateRaised
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlin.math.roundToInt

@Composable
fun CodexScreen() {
    val vm = rynanceViewModel {
        CodexViewModel(it.settingsRepository, it.financeRepository, it.authRepository, it.prefs)
    }
    val state by vm.state.collectAsStateWithLifecycle()
    val gate = rememberBiometricGate()
    var showServerDialog by rememberSaveable { mutableStateOf(false) }
    var confirmLogout by rememberSaveable { mutableStateOf(false) }
    var confirmUnlinkId by rememberSaveable { mutableStateOf<String?>(null) }
    MessageEffect(state.message, vm::messageShown)
    val uriHandler = LocalUriHandler.current
    LaunchedEffect(state.connectUrl) {
        state.connectUrl?.let { url ->
            runCatching { uriHandler.openUri(url) }
            vm.connectUrlOpened()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { ScreenHeader("Codex", "Settings") }
        val user = state.user
        val settings = state.settings
        val draft = state.draft
        when {
            (user == null || settings == null || draft == null) && state.loading -> item { LoadingState() }
            user == null || settings == null || draft == null -> item {
                ErrorState(state.error ?: "Settings unavailable.", onRetry = vm::load)
            }
            else -> {
                val weakened = draft.weakenedFields(settings)

                // Profile
                item {
                    RuneCard(Modifier.fillMaxWidth()) {
                        RuneTitle("Profile")
                        Spacer(Modifier.height(8.dp))
                        Text(user.email, style = NumberStyles.Small, color = MutedInk)
                        Spacer(Modifier.height(8.dp))
                        RuneTextField(
                            value = draft.name,
                            onValueChange = vm::onName,
                            label = "Name",
                            capitalization = KeyboardCapitalization.Words,
                        )
                        Spacer(Modifier.height(8.dp))
                        RuneTextField(
                            value = draft.occupation,
                            onValueChange = vm::onOccupation,
                            label = "Occupation",
                            supportingText = "Career change or a corpo R&D role? Update it here.",
                        )
                    }
                }

                // Income & allocation
                item {
                    RuneCard(Modifier.fillMaxWidth()) {
                        RuneTitle("Income & allocation")
                        Spacer(Modifier.height(8.dp))
                        RuneTextField(
                            value = draft.incomeText,
                            onValueChange = vm::onIncome,
                            label = "Monthly income",
                            prefix = Money.SYMBOL,
                            keyboardType = KeyboardType.Decimal,
                            isError = draft.incomeMinor == null,
                            supportingText = if (draft.incomeMinor == null) "Enter an amount like 22.500 or 22500,00" else "Currency: ${settings.currency}",
                        )
                        Spacer(Modifier.height(12.dp))
                        PercentSlider(
                            label = "Vault (locked savings)",
                            value = draft.savingsPct,
                            max = AllocationMath.MAX_PROTECTED_PCT,
                            color = BucketColors.Vault,
                            deferred = "savingsPct" in weakened,
                            onChange = vm::onSavings,
                        )
                        PercentSlider(
                            label = "Invest (auto)",
                            value = draft.investPct,
                            max = AllocationMath.MAX_PROTECTED_PCT,
                            color = NeonCyan,
                            deferred = "investPct" in weakened,
                            onChange = vm::onInvest,
                        )
                        PercentSlider(
                            label = "Short sleeve share of invest",
                            value = draft.investShortPct,
                            max = 100,
                            color = BucketColors.InvestShort,
                            deferred = false,
                            onChange = vm::onInvestShort,
                        )
                        StatLine("Allowance (derived)", "${draft.allowancePct}%", valueColor = BucketColors.Allowance)
                        Text(
                            "Vault + invest may total at most ${AllocationMath.MAX_PROTECTED_PCT}%, so your allowance never drops below 10%.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedInk,
                        )
                        Spacer(Modifier.height(12.dp))
                        AllocationPreview(state, draft)
                    }
                }

                // Rhythm & protections
                item {
                    RuneCard(Modifier.fillMaxWidth()) {
                        RuneTitle("Rhythm & protections")
                        Spacer(Modifier.height(4.dp))
                        Stepper("Payday (day of month)", draft.paydayDay, "", false, vm::onPayday)
                        Stepper("Emergency cooldown", draft.emergencyCooldownHours, "h", "emergencyCooldownHours" in weakened, vm::onCooldown)
                        Stepper("Trip notice", draft.tripNoticeDays, "d", "tripNoticeDays" in weakened, vm::onNotice)
                        Stepper("Trip max of vault", draft.tripMaxPct, "%", "tripMaxPct" in weakened, vm::onTripMax)
                    }
                }

                // Save bar
                item {
                    RuneCard(
                        Modifier.fillMaxWidth(),
                        glow = if (!state.patchIsEmpty) Jade else null,
                        borderColor = if (!state.patchIsEmpty) Jade.copy(alpha = 0.5f) else BrassDim,
                    ) {
                        if (weakened.isNotEmpty()) {
                            RuneLabel("Will wait ${SettingsRules.DEFER_DAYS} days", color = Amber)
                            weakened.forEach { f ->
                                Text(
                                    "⏳ ${SettingsRules.label(f)}: ${SettingsRules.deferralReason(f)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Amber,
                                )
                            }
                            Text(
                                "Loosening a protection is delayed to outlast the impulse. Tightening applies instantly.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedInk,
                            )
                            Spacer(Modifier.height(10.dp))
                        }
                        val validation = draft.validationError
                        if (validation != null) {
                            Text(validation, style = MaterialTheme.typography.bodySmall, color = Crimson)
                        }
                        state.saveError?.let {
                            Text(it, style = MaterialTheme.typography.bodyMedium, color = Crimson)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            GhostButton(
                                text = "Reset",
                                onClick = vm::resetDraft,
                                enabled = !state.patchIsEmpty && !state.saving,
                                color = MutedInk,
                                modifier = Modifier.weight(1f),
                            )
                            GlowButton(
                                text = "Seal changes",
                                onClick = {
                                    gate.guard("Seal settings", "Confirm it's really you") { vm.save() }
                                },
                                enabled = !state.patchIsEmpty && validation == null,
                                loading = state.saving,
                                modifier = Modifier.weight(1.5f),
                            )
                        }
                    }
                }

                if (state.lastApplied.isNotEmpty() || state.lastDeferred.isNotEmpty()) {
                    item { LastResultCard(state.lastApplied, state.lastDeferred, vm::dismissLastResult) }
                }

                item { PendingChangesCard(state.pending, state.cancellingPendingId, vm::cancelPending) }

                item {
                    BankCard(
                        state = state,
                        onProvider = vm::onProvider,
                        onIban = vm::onIban,
                        onLink = {
                            if (vm.canLink()) {
                                gate.guard("Link bank account", Iban.grouped(state.ibanInput)) { vm.linkBank() }
                            }
                        },
                        onSync = vm::syncBank,
                        onConnect = { gate.guard("Connect Kuveyt Türk", "Opens the bank login to approve read access") { vm.connectKuveytTurk() } },
                        onUnlink = { id -> confirmUnlinkId = id },
                    )
                }

                item {
                    RuneCard(Modifier.fillMaxWidth()) {
                        RuneTitle("Server")
                        Spacer(Modifier.height(6.dp))
                        Text(state.baseUrl, style = NumberStyles.Small, color = Parchment)
                        Text(
                            if (state.baseUrl == state.defaultBaseUrl) "Build default" else "Custom (default: ${state.defaultBaseUrl})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedInk,
                        )
                        Spacer(Modifier.height(8.dp))
                        GhostButton("Change server", onClick = { showServerDialog = true }, modifier = Modifier.fillMaxWidth())
                    }
                }

                item {
                    GhostButton(
                        text = "Log out",
                        onClick = { confirmLogout = true },
                        color = Crimson,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }

    if (showServerDialog) {
        ServerAddressDialog(
            current = state.baseUrl,
            onDismiss = { showServerDialog = false },
            onSave = { raw ->
                val valid = raw.isBlank() || com.rynance.app.domain.model.BaseUrl.normalize(raw) != null
                if (valid) {
                    showServerDialog = false
                    gate.guard("Change server", "Requests will go to a new address") { vm.saveBaseUrl(raw) }
                }
                valid
            },
        )
    }

    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            containerColor = SlateRaised,
            title = { Text("LOG OUT?", style = MaterialTheme.typography.titleMedium, color = Parchment) },
            text = { Text("Your vault rules keep running on the server while you're away.", color = MutedInk) },
            confirmButton = {
                GlowButton("Log out", color = Crimson, onClick = {
                    confirmLogout = false
                    vm.logout()
                })
            },
            dismissButton = { GhostButton("Stay", onClick = { confirmLogout = false }, color = MutedInk) },
        )
    }

    confirmUnlinkId?.let { id ->
        AlertDialog(
            onDismissRequest = { confirmUnlinkId = null },
            containerColor = SlateRaised,
            title = { Text("UNLINK BANK?", style = MaterialTheme.typography.titleMedium, color = Parchment) },
            text = { Text("Syncing and automatic allocation stop until you link again.", color = MutedInk) },
            confirmButton = {
                GlowButton("Unlink", color = Crimson, onClick = {
                    confirmUnlinkId = null
                    gate.guard("Unlink bank", "Automatic allocation will stop") { vm.unlink(id) }
                })
            },
            dismissButton = { GhostButton("Keep", onClick = { confirmUnlinkId = null }, color = MutedInk) },
        )
    }
}

@Composable
private fun PercentSlider(
    label: String,
    value: Int,
    max: Int,
    color: Color,
    deferred: Boolean,
    onChange: (Int) -> Unit,
) {
    Column(Modifier.padding(vertical = 2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = Parchment, modifier = Modifier.weight(1f))
            if (deferred) {
                StatusPill("+7d", Amber)
                Spacer(Modifier.width(8.dp))
            }
            Text("$value%", style = NumberStyles.Body, color = color)
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.roundToInt()) },
            valueRange = 0f..max.toFloat(),
            steps = (max - 1).coerceAtLeast(0),
            colors = SliderDefaults.colors(
                thumbColor = color,
                activeTrackColor = color,
                inactiveTrackColor = SlateRaised,
                activeTickColor = Color.Transparent,
                inactiveTickColor = Color.Transparent,
            ),
            modifier = Modifier.semantics {
                contentDescription = label
                stateDescription = "$value percent" + if (deferred) ", will be deferred 7 days" else ""
            },
        )
    }
}

@Composable
private fun Stepper(label: String, value: Int, unit: String, deferred: Boolean, onChange: (Int) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = Parchment)
            if (deferred) Text("⏳ deferred 7 days", style = MaterialTheme.typography.labelSmall, color = Amber)
        }
        IconButton(
            onClick = { onChange(value - 1) },
            modifier = Modifier.semantics { contentDescription = "Decrease $label" },
        ) { Text("−", style = MaterialTheme.typography.titleLarge, color = Brass) }
        Text(
            "$value$unit",
            style = NumberStyles.Body,
            color = if (deferred) Amber else Parchment,
            modifier = Modifier.width(56.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        IconButton(
            onClick = { onChange(value + 1) },
            modifier = Modifier.semantics { contentDescription = "Increase $label" },
        ) { Text("+", style = MaterialTheme.typography.titleLarge, color = Brass) }
    }
}

@Composable
private fun AllocationPreview(state: CodexUiState, draft: SettingsDraft) {
    val settings = state.settings ?: return
    val income = draft.incomeMinor ?: return
    val server = state.serverPreview
    val useServer = draft.splitMatchesSaved(settings) && server != null && state.previewIncomeMinor == income
    val split = if (useServer) {
        AllocationSplit(server.vaultMinor, server.investShortMinor, server.investLongMinor, server.allowanceMinor)
    } else {
        AllocationMath.split(income, draft.savingsPct, draft.investPct, draft.investShortPct)
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RuneShapes.Plate)
            .background(SlateRaised)
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RuneLabel("Per paycheck", modifier = Modifier.weight(1f))
            StatusPill(if (useServer) "Server preview" else "Draft projection", if (useServer) Jade else NeonCyan)
        }
        Spacer(Modifier.height(8.dp))
        AllocationBar(split)
        Spacer(Modifier.height(8.dp))
        PreviewLine("Vault", split.vaultMinor, BucketColors.Vault)
        PreviewLine("Invest · Short", split.investShortMinor, BucketColors.InvestShort)
        PreviewLine("Invest · Long", split.investLongMinor, BucketColors.InvestLong)
        PreviewLine("Allowance", split.allowanceMinor, BucketColors.Allowance)
        if (!useServer) {
            Text(
                "Projected locally from your draft. The server preview follows once saved.",
                style = MaterialTheme.typography.bodySmall,
                color = MutedInk,
            )
        }
    }
}

@Composable
private fun AllocationBar(split: AllocationSplit) {
    val total = split.totalMinor.coerceAtLeast(1L).toFloat()
    val parts = listOf(
        split.vaultMinor to BucketColors.Vault,
        split.investShortMinor to BucketColors.InvestShort,
        split.investLongMinor to BucketColors.InvestLong,
        split.allowanceMinor to BucketColors.Allowance,
    ).filter { it.first > 0 }
    Row(
        Modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(RuneShapes.Pill),
    ) {
        parts.forEach { (amount, color) ->
            Box(
                Modifier
                    .weight(amount / total)
                    .fillMaxHeight()
                    .background(color),
            )
        }
    }
}

@Composable
private fun PreviewLine(label: String, minor: Long, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
        Box(
            Modifier
                .width(10.dp)
                .height(10.dp)
                .background(color, RuneShapes.Pill),
        )
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MutedInk, modifier = Modifier.weight(1f))
        MoneyText(minor, style = NumberStyles.Body, color = Parchment)
    }
}

@Composable
private fun LastResultCard(applied: List<String>, deferred: List<String>, onDismiss: () -> Unit) {
    RuneCard(Modifier.fillMaxWidth(), borderColor = Brass.copy(alpha = 0.5f)) {
        RuneTitle("Last seal")
        Spacer(Modifier.height(6.dp))
        if (applied.isNotEmpty()) {
            RuneLabel("Applied now", color = Jade)
            applied.forEach { Text("✓ ${SettingsRules.label(it)}", style = MaterialTheme.typography.bodyMedium, color = Parchment) }
            Spacer(Modifier.height(6.dp))
        }
        if (deferred.isNotEmpty()) {
            RuneLabel("Deferred ${SettingsRules.DEFER_DAYS} days", color = Amber)
            deferred.forEach { f ->
                Text("⏳ ${SettingsRules.label(f)}", style = MaterialTheme.typography.bodyMedium, color = Parchment)
                Text(SettingsRules.deferralReason(f), style = MaterialTheme.typography.bodySmall, color = MutedInk)
            }
        }
        GhostButton("Dismiss", onClick = onDismiss, color = MutedInk)
    }
}

@Composable
private fun PendingChangesCard(pending: List<PendingChangeDto>, cancellingId: String?, onCancel: (String) -> Unit) {
    val now by rememberNow(tickMillis = 30_000L)
    RuneCard(Modifier.fillMaxWidth()) {
        RuneTitle("Pending changes")
        Spacer(Modifier.height(4.dp))
        if (pending.isEmpty()) {
            Text("No deferred changes. Every protection is in force.", style = MaterialTheme.typography.bodySmall, color = MutedInk)
        } else {
            Text(
                "These loosen a protection, so they wait ${SettingsRules.DEFER_DAYS} days. Changed your mind? Withdraw them.",
                style = MaterialTheme.typography.bodySmall,
                color = MutedInk,
            )
            pending.forEachIndexed { i, pc ->
                if (i > 0) HorizontalDivider(color = BrassDim.copy(alpha = 0.2f))
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(SettingsRules.label(pc.field), style = MaterialTheme.typography.bodyLarge, color = Parchment)
                        Text(
                            "${displayValue(pc.field, pc.fromValue)} → ${displayValue(pc.field, pc.toValue)}",
                            style = NumberStyles.Small,
                            color = Amber,
                        )
                        val remaining = TimeFormat.millisUntil(pc.effectiveAt, now)
                        Text(
                            "Takes effect ${TimeFormat.dateTime(pc.effectiveAt)}" +
                                if (remaining > 0) " · in ${TimeFormat.countdown(remaining)}" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedInk,
                        )
                    }
                    GhostButton(
                        text = if (cancellingId == pc.id) "…" else "Withdraw",
                        onClick = { onCancel(pc.id) },
                        enabled = cancellingId == null,
                        color = Jade,
                    )
                }
            }
        }
    }
}

private fun displayValue(field: String, value: JsonElement): String {
    val primitive = value as? JsonPrimitive ?: return value.toString()
    return when {
        field == "monthlyIncomeMinor" -> primitive.longOrNull?.let { Money.format(it) } ?: primitive.content
        field.endsWith("Pct") -> primitive.content + "%"
        field == "emergencyCooldownHours" -> primitive.content + " h"
        field == "tripNoticeDays" -> primitive.content + " d"
        else -> primitive.content
    }
}

@Composable
private fun BankCard(
    state: CodexUiState,
    onProvider: (BankProvider) -> Unit,
    onIban: (String) -> Unit,
    onLink: () -> Unit,
    onSync: () -> Unit,
    onConnect: () -> Unit,
    onUnlink: (String) -> Unit,
) {
    RuneCard(Modifier.fillMaxWidth()) {
        RuneTitle("Bank link")
        Spacer(Modifier.height(6.dp))
        if (state.links.isEmpty()) {
            EmptyState(
                title = "No bank linked",
                body = "Link your account so income can be allocated before you see it.",
                glyph = "⛓",
            )
        } else {
            state.links.forEach { link -> BankLinkRow(link, state.syncing, state.linkBusy, onSync, onConnect, onUnlink) }
        }
        Spacer(Modifier.height(10.dp))
        RuneLabel(if (state.links.isEmpty()) "Link an account" else "Replace link")
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RuneChip(
                text = "Kuveyt Türk",
                selected = state.linkProvider == BankProvider.KUVEYTTURK,
                onClick = { onProvider(BankProvider.KUVEYTTURK) },
                modifier = Modifier.weight(1f),
            )
            RuneChip(
                text = "Mock (demo)",
                selected = state.linkProvider == BankProvider.MOCK,
                onClick = { onProvider(BankProvider.MOCK) },
                color = NeonCyan,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(8.dp))
        RuneTextField(
            value = state.ibanInput,
            onValueChange = onIban,
            label = "IBAN",
            keyboardType = KeyboardType.Ascii,
            capitalization = KeyboardCapitalization.Characters,
            isError = state.ibanError != null,
            supportingText = state.ibanError
                ?: if (state.ibanInput.isNotBlank()) Iban.grouped(state.ibanInput) else "TR followed by 24 digits",
        )
        Spacer(Modifier.height(8.dp))
        GlowButton(
            text = "Link account",
            onClick = onLink,
            enabled = state.ibanInput.isNotBlank(),
            loading = state.linkBusy,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            "Only the masked IBAN is shown after linking. One active link per account; a new link replaces the old.",
            style = MaterialTheme.typography.bodySmall,
            color = MutedInk,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

@Composable
private fun BankLinkRow(
    link: BankLinkDto,
    syncing: Boolean,
    busy: Boolean,
    onSync: () -> Unit,
    onConnect: () -> Unit,
    onUnlink: (String) -> Unit,
) {
    val needsConsent = link.status.equals("NEEDS_CONSENT", ignoreCase = true)
    Column(Modifier.padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (link.provider == BankProvider.KUVEYTTURK) "Kuveyt Türk" else "Mock bank",
                style = MaterialTheme.typography.bodyLarge,
                color = Parchment,
                modifier = Modifier.weight(1f),
            )
            StatusPill(link.status, if (link.status.equals("ACTIVE", ignoreCase = true)) Jade else MutedInk)
        }
        Text(link.ibanMasked, style = NumberStyles.Body, color = Brass)
        Text(
            "Last sync: " + (link.lastSyncAt?.let { TimeFormat.dateTime(it) } ?: "never"),
            style = MaterialTheme.typography.bodySmall,
            color = MutedInk,
        )
        Spacer(Modifier.height(8.dp))
        if (link.provider == BankProvider.KUVEYTTURK) {
            GlowButton(
                text = if (needsConsent) "Connect Kuveyt Türk" else "Reconnect",
                onClick = onConnect,
                loading = busy,
                color = if (needsConsent) Jade else Brass,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                "Bank access lasts about a day; reconnect when sync asks you to.",
                style = MaterialTheme.typography.bodySmall,
                color = MutedInk,
                modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlowButton(
                text = "Sync",
                onClick = onSync,
                enabled = !needsConsent,
                loading = syncing,
                color = NeonCyan,
                modifier = Modifier.weight(1f),
            )
            GhostButton(
                text = "Unlink",
                onClick = { onUnlink(link.id) },
                enabled = !busy,
                color = Crimson,
                modifier = Modifier.weight(1f),
            )
        }
    }
}
