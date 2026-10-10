package com.rynance.app.ui.vault

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.rynance.app.data.remote.dto.UnlockReason
import com.rynance.app.data.remote.dto.VaultResponse
import com.rynance.app.domain.model.Money
import com.rynance.app.domain.model.TimeFormat
import com.rynance.app.domain.model.UnlockRules
import com.rynance.app.ui.components.GhostButton
import com.rynance.app.ui.components.GlowButton
import com.rynance.app.ui.components.RuleViolationCard
import com.rynance.app.ui.components.RuneCard
import com.rynance.app.ui.components.RuneChip
import com.rynance.app.ui.components.RuneLabel
import com.rynance.app.ui.components.RuneTextField
import com.rynance.app.ui.components.RuneTitle
import com.rynance.app.ui.components.SectionDivider
import com.rynance.app.ui.components.StatLine
import com.rynance.app.ui.components.color
import com.rynance.app.ui.components.label
import com.rynance.app.ui.theme.Brass
import com.rynance.app.ui.theme.BrassDim
import com.rynance.app.ui.theme.Crimson
import com.rynance.app.ui.theme.Jade
import com.rynance.app.ui.theme.MutedInk
import com.rynance.app.ui.theme.NeonMagenta
import com.rynance.app.ui.theme.NumberStyles
import com.rynance.app.ui.theme.Obsidian
import com.rynance.app.ui.theme.Parchment
import com.rynance.app.ui.theme.RuneShapes
import com.rynance.app.ui.theme.Slate
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

private const val BREATH_SECONDS = 5

/**
 * Two-step unlock request: (1) form with live rule checks, (2) a friction step — honest
 * self-check questions and a short breathing pause — before the biometric prompt.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnlockRequestSheet(
    vault: VaultResponse,
    hasPending: Boolean,
    submitting: Boolean,
    serverError: String?,
    serverErrorIsRule: Boolean,
    createdSignal: Int,
    onDismiss: () -> Unit,
    onClearError: () -> Unit,
    onSubmit: (reason: UnlockReason, amountMinor: Long, note: String, tripStartDate: LocalDate?) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val initialSignal = remember { createdSignal }
    LaunchedEffect(createdSignal) {
        if (createdSignal != initialSignal) {
            sheetState.hide()
            onDismiss()
        }
    }

    var step by rememberSaveable { mutableIntStateOf(0) }
    var reason by rememberSaveable { mutableStateOf<UnlockReason?>(null) }
    var amountText by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var tripDateIso by rememberSaveable { mutableStateOf<String?>(null) }
    var attempted by rememberSaveable { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    val today = remember { LocalDate.now() }
    val tripDate = tripDateIso?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    val amountMinor = Money.parse(amountText)
    val rules = vault.rules
    val problems = UnlockRules.validate(
        reason = reason,
        amountMinor = amountMinor,
        note = note,
        tripStartDate = tripDate,
        today = today,
        vaultBalanceMinor = vault.balanceMinor,
        tripNoticeDays = rules.tripNoticeDays,
        tripMaxPct = rules.tripMaxPct,
        newYearOpenNow = rules.newYearOpenNow,
        hasPendingRequest = hasPending,
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Slate,
        shape = RuneShapes.Sheet,
        dragHandle = { BottomSheetDefaults.DragHandle(color = BrassDim) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (step == 0) {
                RuneTitle("Request access")
                Text(
                    "The vault exists to protect you from this exact moment. Choose honestly.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedInk,
                )
                RuneLabel("Reason")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    UnlockReason.entries.forEach { r ->
                        val closed = r == UnlockReason.NEW_YEAR && !rules.newYearOpenNow
                        RuneChip(
                            text = if (closed) "${r.label()} ✕" else r.label(),
                            selected = reason == r,
                            onClick = {
                                reason = r
                                onClearError()
                            },
                            color = r.color(),
                            enabled = !closed,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                ReasonHint(reason, vault)

                RuneTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        onClearError()
                    },
                    label = "Amount",
                    prefix = Money.SYMBOL,
                    keyboardType = KeyboardType.Decimal,
                    isError = attempted && (amountMinor == null || amountMinor <= 0),
                    supportingText = if (reason == UnlockReason.TRIP) {
                        "Trip max ${Money.format(UnlockRules.tripMaxMinor(vault.balanceMinor, rules.tripMaxPct))}"
                    } else {
                        "Vault holds ${Money.format(vault.balanceMinor)}"
                    },
                )
                RuneTextField(
                    value = note,
                    onValueChange = {
                        note = it
                        onClearError()
                    },
                    label = "Why do you need this?",
                    singleLine = false,
                    minLines = 3,
                    imeAction = ImeAction.Default,
                    capitalization = KeyboardCapitalization.Sentences,
                    isError = attempted && note.trim().length < UnlockRules.MIN_NOTE_LENGTH,
                    supportingText = "${note.trim().length}/${UnlockRules.MIN_NOTE_LENGTH} characters minimum",
                )
                if (reason == UnlockReason.TRIP) {
                    GhostButton(
                        text = tripDate?.let { "Trip starts ${TimeFormat.localDate(it)}" } ?: "Pick trip start date",
                        onClick = { showDatePicker = true },
                        color = UnlockReason.TRIP.color(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    tripDate?.let {
                        Text(
                            "Funds open ${TimeFormat.localDate(UnlockRules.tripFundsAvailableOn(it))} (2 days before departure).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedInk,
                        )
                    }
                }

                if (attempted && problems.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        problems.forEach { p ->
                            Text("✕ $p", style = MaterialTheme.typography.bodySmall, color = Crimson)
                        }
                    }
                }
                ServerErrorBlock(serverError, serverErrorIsRule)

                GlowButton(
                    text = "Continue",
                    onClick = {
                        attempted = true
                        if (problems.isEmpty()) step = 1
                    },
                    color = reason?.color() ?: Jade,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                val r = reason
                val amount = amountMinor
                if (r == null || amount == null) {
                    LaunchedEffect(Unit) { step = 0 }
                } else {
                    ConfirmStep(
                        reason = r,
                        amountMinor = amount,
                        note = note.trim(),
                        tripDate = tripDate,
                        cooldownHours = rules.emergencyCooldownHours,
                        submitting = submitting,
                        serverError = serverError,
                        serverErrorIsRule = serverErrorIsRule,
                        onBack = {
                            onClearError()
                            step = 0
                        },
                        onConfirm = { onSubmit(r, amount, note.trim(), if (r == UnlockReason.TRIP) tripDate else null) },
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        val earliest = UnlockRules.earliestTripDate(today, rules.tripNoticeDays)
        val earliestMillis = earliest.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val selectable = remember(earliestMillis) {
            object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis >= earliestMillis
                override fun isSelectableYear(year: Int): Boolean = year >= earliest.year
            }
        }
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = (tripDate ?: earliest).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            selectableDates = selectable,
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        tripDateIso = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toString()
                        onClearError()
                    }
                    showDatePicker = false
                }) { Text("Choose", color = Jade) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel", color = MutedInk) }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
private fun ReasonHint(reason: UnlockReason?, vault: VaultResponse) {
    val r = vault.rules
    val text = when (reason) {
        null -> "Pick the one reason that truly applies."
        UnlockReason.EMERGENCY ->
            "Funds become available after a ${r.emergencyCooldownHours}-hour cooldown. Real emergencies survive a night's sleep."
        UnlockReason.NEW_YEAR ->
            if (r.newYearOpenNow) {
                "The New Year window (${r.newYearWindow.start} → ${r.newYearWindow.end}) is open. Funds are available immediately."
            } else {
                "The New Year window (${r.newYearWindow.start} → ${r.newYearWindow.end}) is closed."
            }
        UnlockReason.TRIP ->
            "Needs ${r.tripNoticeDays} days' notice and may release up to ${r.tripMaxPct}% of the vault. " +
                "Funds open 2 days before departure."
    }
    Text(text, style = MaterialTheme.typography.bodySmall, color = reason?.color() ?: MutedInk)
}

@Composable
private fun ServerErrorBlock(serverError: String?, isRule: Boolean) {
    if (serverError == null) return
    if (isRule) {
        RuleViolationCard(serverError)
    } else {
        Text(serverError, style = MaterialTheme.typography.bodyMedium, color = Crimson)
    }
}

private data class Friction(val question: String, val checks: List<String>)

private fun frictionFor(reason: UnlockReason, cooldownHours: Int): Friction = when (reason) {
    UnlockReason.EMERGENCY -> Friction(
        question = "Is this truly an emergency?",
        checks = listOf(
            "It's urgent: it cannot wait until payday.",
            "It's unexpected: not something I've been wanting for a while.",
            "It's necessary: health, home, safety or income is at stake.",
            "I accept a $cooldownHours-hour cooldown before the funds open.",
        ),
    )
    UnlockReason.TRIP -> Friction(
        question = "Is this journey real and planned?",
        checks = listOf(
            "The travel dates are fixed.",
            "This amount covers the trip, not shopping on the trip.",
            "I'll come back to a vault that still protects me.",
        ),
    )
    UnlockReason.NEW_YEAR -> Friction(
        question = "A deliberate new beginning?",
        checks = listOf(
            "I know exactly what this money is for.",
            "I've left enough in the vault to keep growing.",
        ),
    )
}

@Composable
private fun ConfirmStep(
    reason: UnlockReason,
    amountMinor: Long,
    note: String,
    tripDate: LocalDate?,
    cooldownHours: Int,
    submitting: Boolean,
    serverError: String?,
    serverErrorIsRule: Boolean,
    onBack: () -> Unit,
    onConfirm: () -> Unit,
) {
    val friction = remember(reason, cooldownHours) { frictionFor(reason, cooldownHours) }
    val checks = remember(reason) { mutableStateListOf(*Array(friction.checks.size) { false }) }
    var breath by remember { mutableIntStateOf(BREATH_SECONDS) }
    LaunchedEffect(reason) {
        breath = BREATH_SECONDS
        while (breath > 0) {
            delay(1_000)
            breath -= 1
        }
    }
    val allChecked = checks.all { it }

    Text(
        friction.question.uppercase(),
        style = MaterialTheme.typography.titleLarge,
        color = if (reason == UnlockReason.EMERGENCY) NeonMagenta else Parchment,
    )
    RuneCard(Modifier.fillMaxWidth(), borderColor = reason.color().copy(alpha = 0.5f)) {
        StatLine("Reason", reason.label(), valueColor = reason.color())
        StatLine("Amount", Money.format(amountMinor))
        tripDate?.let { StatLine("Trip starts", TimeFormat.localDate(it)) }
        Spacer(Modifier.height(6.dp))
        Text("“$note”", style = MaterialTheme.typography.bodyMedium, color = Parchment)
    }
    Column {
        friction.checks.forEachIndexed { index, label ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .toggleable(
                        value = checks[index],
                        role = Role.Checkbox,
                        onValueChange = { checks[index] = it },
                    ),
            ) {
                Checkbox(
                    checked = checks[index],
                    onCheckedChange = null,
                    colors = CheckboxDefaults.colors(
                        checkedColor = reason.color(),
                        uncheckedColor = Brass,
                        checkmarkColor = Obsidian,
                    ),
                )
                Spacer(Modifier.width(10.dp))
                Text(label, style = MaterialTheme.typography.bodyMedium, color = Parchment)
            }
        }
    }
    SectionDivider()
    Text(
        if (breath > 0) "Breathe in… and out. ${breath}s" else "If the answer is still yes, seal it.",
        style = NumberStyles.Small,
        color = if (breath > 0) Brass else Jade,
        modifier = Modifier.fillMaxWidth(),
    )
    ServerErrorBlock(serverError, serverErrorIsRule)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        GhostButton("Back", onClick = onBack, color = MutedInk, modifier = Modifier.weight(1f))
        GlowButton(
            text = if (breath > 0) "Wait ${breath}s" else "Seal request",
            onClick = onConfirm,
            enabled = allChecked && breath == 0,
            loading = submitting,
            color = reason.color(),
            modifier = Modifier.weight(1.4f),
        )
    }
}
