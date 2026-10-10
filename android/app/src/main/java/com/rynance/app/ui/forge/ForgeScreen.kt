package com.rynance.app.ui.forge

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rynance.app.data.remote.dto.PositionDto
import com.rynance.app.data.remote.dto.Sleeve
import com.rynance.app.data.remote.dto.SleeveDto
import com.rynance.app.data.remote.dto.TradeDto
import com.rynance.app.domain.model.Money
import com.rynance.app.domain.model.Percent
import com.rynance.app.domain.model.TimeFormat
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
import com.rynance.app.ui.components.RuneTitle
import com.rynance.app.ui.components.ScreenHeader
import com.rynance.app.ui.components.StatLine
import com.rynance.app.ui.components.StatusPill
import com.rynance.app.ui.components.WeightBar
import com.rynance.app.ui.rynanceViewModel
import com.rynance.app.ui.theme.Brass
import com.rynance.app.ui.theme.BrassDim
import com.rynance.app.ui.theme.BucketColors
import com.rynance.app.ui.theme.Crimson
import com.rynance.app.ui.theme.Jade
import com.rynance.app.ui.theme.MutedInk
import com.rynance.app.ui.theme.NeonCyan
import com.rynance.app.ui.theme.NumberStyles
import com.rynance.app.ui.theme.Parchment
import com.rynance.app.ui.theme.SlateRaised

@Composable
fun ForgeScreen() {
    val vm = rynanceViewModel { ForgeViewModel(it.financeRepository) }
    val state by vm.state.collectAsStateWithLifecycle()
    var confirm by rememberSaveable { mutableStateOf<ForgeAction?>(null) }
    MessageEffect(state.message, vm::messageShown)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            ScreenHeader("Forge", "Investments") {
                if (state.invest?.mode == "paper") StatusPill("Paper mode", NeonCyan)
            }
        }
        val invest = state.invest
        when {
            invest == null && state.loading -> item { LoadingState(message = "Stoking the forge…") }
            invest == null -> item { ErrorState(state.error ?: "Investments unavailable.", onRetry = vm::load) }
            else -> {
                if (invest.mode == "paper") {
                    item {
                        Text(
                            "Paper trading: simulated orders with real discipline. No real money moves yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedInk,
                        )
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RuneChip(
                            text = "Short · quick",
                            selected = state.selected == Sleeve.SHORT,
                            onClick = { vm.select(Sleeve.SHORT) },
                            color = BucketColors.InvestShort,
                            modifier = Modifier.weight(1f),
                        )
                        RuneChip(
                            text = "Long · patient",
                            selected = state.selected == Sleeve.LONG,
                            onClick = { vm.select(Sleeve.LONG) },
                            color = BucketColors.InvestLong,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                val sleeve = invest.sleeves.firstOrNull { it.sleeve == state.selected }
                if (sleeve == null) {
                    item {
                        EmptyState(
                            title = "Cold anvil",
                            body = "This sleeve has no holdings yet. Income allocations will fund it.",
                        )
                    }
                } else {
                    item { SleeveSummary(sleeve) }
                    item { SectionDividerLabel("Positions") }
                    if (sleeve.positions.isEmpty()) {
                        item { EmptyState(title = "No positions", body = "Cash waits for the next rebalance.") }
                    } else {
                        items(sleeve.positions, key = { it.symbol }) { p -> PositionCard(p, sleeveColor(sleeve.sleeve)) }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GlowButton(
                            text = "Rebalance",
                            onClick = { confirm = ForgeAction.REBALANCE },
                            loading = state.busy == ForgeAction.REBALANCE,
                            enabled = state.busy == null,
                            color = NeonCyan,
                            modifier = Modifier.weight(1f),
                        )
                        GhostButton(
                            text = "Harvest",
                            onClick = { confirm = ForgeAction.HARVEST },
                            enabled = state.busy == null,
                            color = Brass,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                item {
                    Text(
                        "Last rebalance: " + (invest.lastRebalanceAt?.let { TimeFormat.dateTime(it) } ?: "never"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedInk,
                    )
                }
            }
        }
    }

    confirm?.let { action ->
        val (title, body) = when (action) {
            ForgeAction.REBALANCE -> "REBALANCE BOTH SLEEVES?" to
                "Positions are bought or sold to return to their target weights."
            ForgeAction.HARVEST -> "HARVEST SHORT GAINS?" to
                "Gains above cost in the SHORT sleeve move to your Allowance. The cost basis stays invested."
        }
        AlertDialog(
            onDismissRequest = { confirm = null },
            containerColor = SlateRaised,
            title = { Text(title, style = MaterialTheme.typography.titleMedium, color = Parchment) },
            text = { Text(body, color = MutedInk) },
            confirmButton = {
                GlowButton(
                    text = "Proceed",
                    color = if (action == ForgeAction.REBALANCE) NeonCyan else Brass,
                    onClick = {
                        confirm = null
                        if (action == ForgeAction.REBALANCE) vm.rebalance() else vm.harvest()
                    },
                )
            },
            dismissButton = { GhostButton("Not now", onClick = { confirm = null }, color = MutedInk) },
        )
    }

    state.trades?.takeIf { it.isNotEmpty() }?.let { trades ->
        TradesDialog(trades, onDismiss = vm::tradesShown)
    }
}

private fun sleeveColor(s: Sleeve) = if (s == Sleeve.SHORT) BucketColors.InvestShort else BucketColors.InvestLong

@Composable
private fun SectionDividerLabel(text: String) {
    com.rynance.app.ui.components.SectionDivider(label = text)
}

@Composable
private fun SleeveSummary(sleeve: SleeveDto) {
    val color = sleeveColor(sleeve.sleeve)
    val gain = sleeve.pnlMinor >= 0
    RuneCard(Modifier.fillMaxWidth(), glow = color, borderColor = color.copy(alpha = 0.5f)) {
        RuneLabel(if (sleeve.sleeve == Sleeve.SHORT) "Short sleeve value" else "Long sleeve value", color = color)
        MoneyText(sleeve.valueMinor, style = NumberStyles.Large, color = Parchment)
        Row(verticalAlignment = Alignment.CenterVertically) {
            MoneyText(sleeve.pnlMinor, signed = true, style = NumberStyles.Body, color = if (gain) Jade else Crimson)
            Text(
                "  (" + Percent.format(sleeve.pnlPct, decimals = 2, signed = true) + ")",
                style = NumberStyles.Body,
                color = if (gain) Jade else Crimson,
            )
        }
        Spacer(Modifier.height(8.dp))
        StatLine("Cost basis", Money.format(sleeve.costMinor))
        StatLine("Cash", Money.format(sleeve.cashMinor))
        Text(
            if (sleeve.sleeve == Sleeve.SHORT) {
                "Quick money: gains here can be harvested into your allowance."
            } else {
                "Patient money: left to compound for the long run."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MutedInk,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun PositionCard(p: PositionDto, color: androidx.compose.ui.graphics.Color) {
    val gain = p.valueMinor - p.costMinor
    RuneCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(p.symbol, style = NumberStyles.Body, color = color)
                Text(
                    p.name,
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                MoneyText(p.valueMinor, style = NumberStyles.Body, color = Parchment)
                MoneyText(gain, signed = true, style = NumberStyles.Small, color = if (gain >= 0) Jade else Crimson)
            }
        }
        Spacer(Modifier.height(10.dp))
        WeightBar(actualPct = p.weight, targetPct = p.targetWeight, color = color)
        Row(Modifier.fillMaxWidth()) {
            Text(
                "Actual ${Percent.format(p.weight)}",
                style = NumberStyles.Small,
                color = color,
                modifier = Modifier.weight(1f),
            )
            Text("Target ${Percent.format(p.targetWeight)}", style = NumberStyles.Small, color = Brass)
        }
        Text(
            "Qty ${"%.4f".format(p.quantity)} @ ${Money.format(p.priceMinor)}",
            style = NumberStyles.Small,
            color = MutedInk,
        )
    }
}

@Composable
private fun TradesDialog(trades: List<TradeDto>, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SlateRaised,
        title = { RuneTitle("Trades executed") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                trades.forEach { t ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StatusPill(t.side, if (t.side == "BUY") Jade else Crimson)
                        Text(
                            "  ${t.symbol} · ${t.sleeve.name}",
                            style = NumberStyles.Small,
                            color = Parchment,
                            modifier = Modifier.weight(1f),
                        )
                        MoneyText(t.amountMinor, style = NumberStyles.Small, color = Parchment)
                    }
                    HorizontalDivider(color = BrassDim.copy(alpha = 0.2f))
                }
            }
        },
        confirmButton = { GlowButton("Done", onClick = onDismiss) },
    )
}
