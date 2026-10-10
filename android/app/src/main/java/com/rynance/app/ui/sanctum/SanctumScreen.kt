package com.rynance.app.ui.sanctum

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rynance.app.data.remote.dto.DashboardResponse
import com.rynance.app.data.remote.dto.UnlockRequestDto
import com.rynance.app.domain.model.Money
import com.rynance.app.domain.model.TimeFormat
import com.rynance.app.ui.components.EmptyState
import com.rynance.app.ui.components.ErrorState
import com.rynance.app.ui.components.GhostButton
import com.rynance.app.ui.components.ImpulseGauge
import com.rynance.app.ui.components.LoadingState
import com.rynance.app.ui.components.MessageEffect
import com.rynance.app.ui.components.MoneyText
import com.rynance.app.ui.components.RuneCard
import com.rynance.app.ui.components.RuneLabel
import com.rynance.app.ui.components.RuneMeter
import com.rynance.app.ui.components.RuneTitle
import com.rynance.app.ui.components.ScreenHeader
import com.rynance.app.ui.components.StatusPill
import com.rynance.app.ui.components.TransactionRow
import com.rynance.app.ui.components.color
import com.rynance.app.ui.components.label
import com.rynance.app.ui.components.rememberNow
import com.rynance.app.ui.rynanceViewModel
import com.rynance.app.ui.theme.BrassDim
import com.rynance.app.ui.theme.BucketColors
import com.rynance.app.ui.theme.Jade
import com.rynance.app.ui.theme.MutedInk
import com.rynance.app.ui.theme.NeonMagenta
import com.rynance.app.ui.theme.NumberStyles
import com.rynance.app.ui.theme.Parchment

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SanctumScreen(onOpenVault: () -> Unit, onOpenPurse: () -> Unit) {
    val vm = rynanceViewModel { SanctumViewModel(it.financeRepository) }
    val state by vm.state.collectAsStateWithLifecycle()
    MessageEffect(state.message, vm::messageShown)

    PullToRefreshBox(
        isRefreshing = state.refreshing,
        onRefresh = vm::refresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                ScreenHeader(
                    title = "Sanctum",
                    subtitle = "Dashboard" + (state.dashboard?.month?.label?.let { " · $it" } ?: ""),
                ) {
                    IconButton(onClick = vm::syncBank, enabled = !state.syncing) {
                        if (state.syncing) {
                            CircularProgressIndicator(Modifier.size(20.dp), color = Jade, strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Filled.Refresh, contentDescription = "Sync bank", tint = Jade)
                        }
                    }
                }
            }
            val dash = state.dashboard
            when {
                dash == null && state.loading -> item { LoadingState() }
                dash == null -> item {
                    ErrorState(message = state.error ?: "No data yet.", onRetry = vm::load)
                }
                else -> {
                    item { SafeSpendCard(dash) }
                    item { NetWorthCard(dash) }
                    item { BucketGrid(dash, onOpenVault, onOpenPurse) }
                    dash.activeUnlock?.let { unlock ->
                        item { ActiveUnlockBanner(unlock, onOpenVault) }
                    }
                    item {
                        RuneCard(Modifier.fillMaxWidth()) {
                            RuneTitle("Impulse score")
                            Spacer(Modifier.height(8.dp))
                            ImpulseGauge(dash.impulseScore, Modifier.fillMaxWidth())
                        }
                    }
                    item { RecentTransactionsCard(dash, onOpenPurse) }
                    item {
                        GhostButton(
                            text = if (state.syncing) "Syncing…" else "Sync bank",
                            onClick = vm::syncBank,
                            enabled = !state.syncing,
                            color = Jade,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SafeSpendCard(dash: DashboardResponse) {
    val m = dash.month
    val overspent = m.allowanceBudgetMinor > 0 && m.spentMinor > m.allowanceBudgetMinor
    val accent = if (m.dailySafeSpendMinor <= 0L || overspent) NeonMagenta else Jade
    RuneCard(Modifier.fillMaxWidth(), glow = accent, borderColor = accent.copy(alpha = 0.6f)) {
        RuneLabel("Today's safe spend")
        MoneyText(m.dailySafeSpendMinor, style = NumberStyles.Hero, color = accent)
        Text(
            "per day · ${m.daysUntilPayday} day${if (m.daysUntilPayday == 1) "" else "s"} until payday",
            style = MaterialTheme.typography.bodyMedium,
            color = MutedInk,
        )
        Spacer(Modifier.height(14.dp))
        RuneMeter(
            progress = Money.fraction(m.spentMinor, m.allowanceBudgetMinor),
            color = if (overspent) NeonMagenta else Jade,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "Spent ${Money.format(m.spentMinor)} of ${Money.format(m.allowanceBudgetMinor)} allowance this month",
            style = MaterialTheme.typography.bodySmall,
            color = MutedInk,
        )
    }
}

@Composable
private fun NetWorthCard(dash: DashboardResponse) {
    RuneCard(Modifier.fillMaxWidth()) {
        RuneLabel("Net worth")
        MoneyText(dash.balances.netWorthMinor, style = NumberStyles.Large, color = Parchment)
        Text(
            "Income this month ${Money.format(dash.month.incomeMinor)}",
            style = MaterialTheme.typography.bodySmall,
            color = MutedInk,
        )
    }
}

@Composable
private fun BucketGrid(dash: DashboardResponse, onOpenVault: () -> Unit, onOpenPurse: () -> Unit) {
    val b = dash.balances
    val total = b.netWorthMinor.coerceAtLeast(1L)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BucketCard("Vault", "Locked savings", b.vaultMinor, total, BucketColors.Vault, Modifier.weight(1f), onOpenVault)
            BucketCard("Allowance", "Spendable", b.allowanceMinor, total, BucketColors.Allowance, Modifier.weight(1f), onOpenPurse)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BucketCard("Invest · Short", "Quick sleeve", b.investShortMinor, total, BucketColors.InvestShort, Modifier.weight(1f), null)
            BucketCard("Invest · Long", "Patient sleeve", b.investLongMinor, total, BucketColors.InvestLong, Modifier.weight(1f), null)
        }
    }
}

@Composable
private fun BucketCard(
    title: String,
    caption: String,
    amountMinor: Long,
    totalMinor: Long,
    color: Color,
    modifier: Modifier,
    onClick: (() -> Unit)?,
) {
    RuneCard(modifier = modifier, borderColor = color.copy(alpha = 0.45f), onClick = onClick) {
        RuneLabel(title, color = color)
        Spacer(Modifier.height(4.dp))
        MoneyText(amountMinor, style = NumberStyles.Body, color = Parchment, withDecimals = false)
        Text(caption, style = MaterialTheme.typography.bodySmall, color = MutedInk)
        Spacer(Modifier.height(8.dp))
        RuneMeter(Money.fraction(amountMinor, totalMinor), color = color)
    }
}

@Composable
private fun ActiveUnlockBanner(unlock: UnlockRequestDto, onOpenVault: () -> Unit) {
    val now by rememberNow()
    val remaining = TimeFormat.millisUntil(unlock.availableAt, now)
    val accent = unlock.reason.color()
    RuneCard(
        modifier = Modifier.fillMaxWidth(),
        glow = accent,
        borderColor = accent.copy(alpha = 0.7f),
        onClick = onOpenVault,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RuneLabel("Vault unlock · ${unlock.reason.label()}", color = accent, modifier = Modifier.weight(1f))
            StatusPill(unlock.status.name, unlock.status.color())
        }
        Spacer(Modifier.height(6.dp))
        MoneyText(unlock.amountMinor, style = NumberStyles.Medium, color = Parchment)
        Text(
            if (remaining > 0) "Opens in ${TimeFormat.countdown(remaining)}" else "Ready to release — tap to open the Vault",
            style = NumberStyles.Small,
            color = if (remaining > 0) MutedInk else Jade,
        )
    }
}

@Composable
private fun RecentTransactionsCard(dash: DashboardResponse, onOpenPurse: () -> Unit) {
    RuneCard(Modifier.fillMaxWidth()) {
        RuneTitle("Recent transactions")
        Spacer(Modifier.height(4.dp))
        if (dash.recentTransactions.isEmpty()) {
            EmptyState(
                title = "Quiet ledger",
                body = "No transactions yet. Link your bank in Codex, then sync.",
            )
        } else {
            dash.recentTransactions.forEachIndexed { i, tx ->
                if (i > 0) HorizontalDivider(color = BrassDim.copy(alpha = 0.25f))
                TransactionRow(tx)
            }
            Spacer(Modifier.height(4.dp))
            GhostButton("All transactions", onClick = onOpenPurse, modifier = Modifier.fillMaxWidth())
        }
    }
}
