package com.rynance.app.ui.purse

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rynance.app.data.remote.dto.Category
import com.rynance.app.data.remote.dto.DashboardResponse
import com.rynance.app.data.remote.dto.TransactionDto
import com.rynance.app.domain.model.Money
import com.rynance.app.ui.components.EmptyState
import com.rynance.app.ui.components.ErrorState
import com.rynance.app.ui.components.GhostButton
import com.rynance.app.ui.components.LoadingState
import com.rynance.app.ui.components.MessageEffect
import com.rynance.app.ui.components.MoneyText
import com.rynance.app.ui.components.RuneCard
import com.rynance.app.ui.components.RuneChip
import com.rynance.app.ui.components.RuneLabel
import com.rynance.app.ui.components.RuneMeter
import com.rynance.app.ui.components.RuneTitle
import com.rynance.app.ui.components.ScreenHeader
import com.rynance.app.ui.components.StatLine
import com.rynance.app.ui.components.TransactionRow
import com.rynance.app.ui.components.color
import com.rynance.app.ui.components.glyph
import com.rynance.app.ui.components.label
import com.rynance.app.ui.rynanceViewModel
import com.rynance.app.ui.theme.BrassDim
import com.rynance.app.ui.theme.BucketColors
import com.rynance.app.ui.theme.Jade
import com.rynance.app.ui.theme.MutedInk
import com.rynance.app.ui.theme.NeonMagenta
import com.rynance.app.ui.theme.NumberStyles
import com.rynance.app.ui.theme.Parchment
import com.rynance.app.ui.theme.RuneShapes
import com.rynance.app.ui.theme.Slate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PurseScreen() {
    val vm = rynanceViewModel { PurseViewModel(it.financeRepository) }
    val state by vm.state.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<TransactionDto?>(null) }
    MessageEffect(state.message, vm::messageShown)

    val listState = rememberLazyListState()
    val nearEnd by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            info.totalItemsCount > 0 && last >= info.totalItemsCount - 6
        }
    }
    LaunchedEffect(nearEnd, state.items.size) {
        if (nearEnd) vm.loadMore()
    }

    PullToRefreshBox(
        isRefreshing = state.refreshing,
        onRefresh = vm::refresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item { ScreenHeader("Purse", "Allowance & transactions") }
            state.dashboard?.let { dash -> item { AllowanceCard(dash) } }
            item {
                Spacer(Modifier.height(6.dp))
                CategoryFilterRow(selected = state.filter, onSelect = vm::setFilter)
                Spacer(Modifier.height(6.dp))
            }
            when {
                state.loading && state.items.isEmpty() -> item { LoadingState(message = "Unrolling the ledger…") }
                state.error != null && state.items.isEmpty() -> item {
                    ErrorState(state.error ?: "", onRetry = vm::refresh)
                }
                state.items.isEmpty() -> item {
                    EmptyState(
                        title = "Nothing here",
                        body = if (state.filter == null) {
                            "No transactions yet. Sync your bank from the Sanctum."
                        } else {
                            "No ${state.filter?.label()?.lowercase()} transactions."
                        },
                    )
                }
                else -> {
                    item {
                        Text(
                            "Tap a transaction to correct its category. Rynance learns the merchant rule.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedInk,
                        )
                    }
                    items(state.items, key = { it.id }) { tx ->
                        Column {
                            TransactionRow(tx, onClick = { editing = tx })
                            HorizontalDivider(color = BrassDim.copy(alpha = 0.2f))
                        }
                    }
                    item {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            when {
                                state.loadingMore -> CircularProgressIndicator(
                                    Modifier.size(24.dp),
                                    color = Jade,
                                    strokeWidth = 2.dp,
                                )
                                state.endReached -> Text(
                                    "── ◆ end of the ledger ◆ ──",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedInk,
                                )
                                else -> GhostButton("Load more", onClick = vm::loadMore)
                            }
                        }
                    }
                }
            }
        }
    }

    editing?.let { tx ->
        CategorySheet(
            tx = tx,
            saving = state.savingCategory,
            onDismiss = { editing = null },
            onPick = { cat -> vm.recategorize(tx, cat) { editing = null } },
        )
    }
}

@Composable
private fun AllowanceCard(dash: DashboardResponse) {
    val m = dash.month
    val remaining = dash.balances.allowanceMinor
    val low = remaining <= 0L || m.dailySafeSpendMinor <= 0L
    RuneCard(
        modifier = Modifier.fillMaxWidth(),
        glow = if (low) NeonMagenta else null,
        borderColor = (if (low) NeonMagenta else BucketColors.Allowance).copy(alpha = 0.5f),
    ) {
        RuneLabel("Allowance remaining")
        MoneyText(remaining, style = NumberStyles.Large, color = if (low) NeonMagenta else Parchment)
        Spacer(Modifier.height(8.dp))
        RuneMeter(
            progress = Money.fraction(remaining, m.allowanceBudgetMinor.coerceAtLeast(remaining)),
            color = if (low) NeonMagenta else Jade,
        )
        Spacer(Modifier.height(6.dp))
        StatLine("Safe to spend today", Money.format(m.dailySafeSpendMinor), valueColor = Jade)
        StatLine("This month's budget", Money.format(m.allowanceBudgetMinor))
        StatLine("Spent so far", Money.format(m.spentMinor))
        StatLine("Days until payday", m.daysUntilPayday.toString())
    }
}

@Composable
private fun CategoryFilterRow(selected: Category?, onSelect: (Category?) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            RuneChip(text = "All", selected = selected == null, onClick = { onSelect(null) })
        }
        items(Category.entries.toList()) { c ->
            RuneChip(
                text = "${c.glyph()} ${c.label()}",
                selected = selected == c,
                onClick = { onSelect(c) },
                color = c.color(),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategorySheet(
    tx: TransactionDto,
    saving: Boolean,
    onDismiss: () -> Unit,
    onPick: (Category) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            RuneTitle("Change category")
            TransactionRow(tx)
            Text(
                "Your correction teaches Rynance's model: future transactions from " +
                    "${tx.merchant?.takeIf { it.isNotBlank() } ?: "this merchant"} will be sorted the same way, " +
                    "and your insights get sharper.",
                style = MaterialTheme.typography.bodySmall,
                color = MutedInk,
            )
            if (saving) {
                CircularProgressIndicator(
                    Modifier
                        .size(24.dp)
                        .align(Alignment.CenterHorizontally),
                    color = Jade,
                    strokeWidth = 2.dp,
                )
            }
            Category.entries.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { c ->
                        RuneChip(
                            text = "${c.glyph()} ${c.label()}",
                            selected = tx.category == c,
                            onClick = { onPick(c) },
                            color = c.color(),
                            enabled = !saving,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}
