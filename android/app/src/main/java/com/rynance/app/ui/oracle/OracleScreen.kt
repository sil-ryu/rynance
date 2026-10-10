package com.rynance.app.ui.oracle

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rynance.app.data.remote.dto.CategorySpendDto
import com.rynance.app.data.remote.dto.ForecastDto
import com.rynance.app.data.remote.dto.ImpulseDto
import com.rynance.app.domain.model.Money
import com.rynance.app.domain.model.Percent
import com.rynance.app.domain.model.TimeFormat
import com.rynance.app.ui.components.EmptyState
import com.rynance.app.ui.components.ErrorState
import com.rynance.app.ui.components.ImpulseGauge
import com.rynance.app.ui.components.LoadingState
import com.rynance.app.ui.components.MoneyText
import com.rynance.app.ui.components.RuneCard
import com.rynance.app.ui.components.RuneLabel
import com.rynance.app.ui.components.RuneMeter
import com.rynance.app.ui.components.RuneTitle
import com.rynance.app.ui.components.ScreenHeader
import com.rynance.app.ui.components.StatLine
import com.rynance.app.ui.components.StatusPill
import com.rynance.app.ui.components.color
import com.rynance.app.ui.components.glyph
import com.rynance.app.ui.components.impulseColor
import com.rynance.app.ui.components.label
import com.rynance.app.ui.rynanceViewModel
import com.rynance.app.ui.theme.Brass
import com.rynance.app.ui.theme.FaintInk
import com.rynance.app.ui.theme.Jade
import com.rynance.app.ui.theme.MutedInk
import com.rynance.app.ui.theme.NeonMagenta
import com.rynance.app.ui.theme.NumberStyles
import com.rynance.app.ui.theme.Parchment
import com.rynance.app.ui.theme.SlateRaised
import kotlin.math.abs

@Composable
fun OracleScreen() {
    val vm = rynanceViewModel { OracleViewModel(it.financeRepository) }
    val state by vm.state.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { ScreenHeader("Oracle", "Insights") }
        item {
            MonthPicker(
                title = TimeFormat.monthTitle(state.month),
                canGoForward = state.canGoForward,
                onPrevious = vm::previousMonth,
                onNext = vm::nextMonth,
            )
        }
        val insights = state.insights
        when {
            insights == null && state.loading -> item { LoadingState(message = "Reading the omens…") }
            insights == null -> item { ErrorState(state.error ?: "No insights.", onRetry = vm::load) }
            else -> {
                item { ForecastCard(insights.spentMinor, insights.forecast) }
                item { BreakdownCard(insights.byCategory) }
                item { ImpulseCard(insights.impulse) }
                item { RecommendationsCard(insights.recommendations) }
            }
        }
    }
}

@Composable
private fun MonthPicker(title: String, canGoForward: Boolean, onPrevious: () -> Unit, onNext: () -> Unit) {
    RuneCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onPrevious, modifier = Modifier.semantics { contentDescription = "Previous month" }) {
                Text("‹", style = MaterialTheme.typography.headlineMedium, color = Brass)
            }
            Text(
                title.uppercase(),
                style = MaterialTheme.typography.titleMedium,
                color = Parchment,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = onNext,
                enabled = canGoForward,
                modifier = Modifier.semantics { contentDescription = "Next month" },
            ) {
                Text("›", style = MaterialTheme.typography.headlineMedium, color = if (canGoForward) Brass else FaintInk)
            }
        }
    }
}

@Composable
private fun ForecastCard(spentMinor: Long, forecast: ForecastDto) {
    val accent = if (forecast.onTrack) Jade else NeonMagenta
    RuneCard(Modifier.fillMaxWidth(), glow = accent, borderColor = accent.copy(alpha = 0.5f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RuneLabel("Spent this month", modifier = Modifier.weight(1f))
            StatusPill(if (forecast.onTrack) "On track" else "Off track", accent)
        }
        MoneyText(spentMinor, style = NumberStyles.Large, color = Parchment)
        Spacer(Modifier.height(10.dp))
        RuneMeter(
            progress = Money.fraction(forecast.projectedSpendMinor, forecast.allowanceBudgetMinor),
            color = accent,
        )
        Spacer(Modifier.height(6.dp))
        StatLine("Projected by month end", Money.format(forecast.projectedSpendMinor), valueColor = accent)
        StatLine("Allowance budget", Money.format(forecast.allowanceBudgetMinor))
        Text(
            if (forecast.onTrack) {
                "At this pace you finish the month within your allowance."
            } else {
                "At this pace you overrun your allowance. Slow down now and the month is still winnable."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MutedInk,
        )
    }
}

@Composable
private fun BreakdownCard(slices: List<CategorySpendDto>) {
    RuneCard(Modifier.fillMaxWidth()) {
        RuneTitle("Where it went")
        Spacer(Modifier.height(10.dp))
        val visible = slices.filter { it.spentMinor != 0L }.sortedByDescending { abs(it.spentMinor) }
        if (visible.isEmpty()) {
            EmptyState(title = "No spending", body = "Nothing spent this month — or nothing synced yet.")
        } else {
            CategoryDonut(
                visible,
                Modifier
                    .size(210.dp)
                    .align(Alignment.CenterHorizontally),
            )
            Spacer(Modifier.height(14.dp))
            visible.forEach { s ->
                Column(Modifier.padding(vertical = 6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(s.category.glyph(), color = s.category.color(), style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "${s.category.label()} · ${s.count}×",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Parchment,
                            modifier = Modifier.weight(1f),
                        )
                        Text(Percent.format(s.pct), style = NumberStyles.Small, color = MutedInk)
                        Spacer(Modifier.width(10.dp))
                        MoneyText(abs(s.spentMinor), style = NumberStyles.Small, withDecimals = false)
                    }
                    Spacer(Modifier.height(4.dp))
                    RuneMeter((s.pct / 100.0).toFloat(), color = s.category.color())
                }
            }
        }
    }
}

@Composable
private fun CategoryDonut(slices: List<CategorySpendDto>, modifier: Modifier = Modifier) {
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(slices) { started = true }
    val reveal by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(1100, easing = FastOutSlowInEasing),
        label = "donut",
    )
    val total = slices.sumOf { abs(it.spentMinor) }.coerceAtLeast(1L)
    val description = slices.take(5).joinToString { "${it.category.label()} ${Percent.format(it.pct)}" }
    Box(modifier.semantics { contentDescription = "Spending breakdown: $description" }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val stroke = size.minDimension * 0.15f
            val diameter = size.minDimension - stroke
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            val arcSize = Size(diameter, diameter)
            drawArc(
                color = SlateRaised,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(stroke),
            )
            var start = -90f
            val gap = if (slices.size > 1) 2.5f else 0f
            slices.forEach { s ->
                val sweep = 360f * (abs(s.spentMinor).toFloat() / total.toFloat()) * reveal
                if (sweep > gap) {
                    drawArc(
                        color = s.category.color(),
                        startAngle = start + gap / 2f,
                        sweepAngle = sweep - gap,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(stroke, cap = StrokeCap.Butt),
                    )
                }
                start += sweep
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            RuneLabel("Spent")
            MoneyText(total, style = NumberStyles.Medium, withDecimals = false)
        }
    }
}

@Composable
private fun ImpulseCard(impulse: ImpulseDto) {
    RuneCard(Modifier.fillMaxWidth(), borderColor = impulseColor(impulse.score / 100f).copy(alpha = 0.5f)) {
        RuneTitle("Impulse signals")
        Spacer(Modifier.height(8.dp))
        ImpulseGauge(impulse.score, Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        if (impulse.signals.isEmpty()) {
            Text("No impulse patterns detected. Serene.", style = MaterialTheme.typography.bodyMedium, color = Jade)
        } else {
            impulse.signals.sortedByDescending { it.weight }.forEach { sig ->
                Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.Top) {
                    Text("⚠", color = NeonMagenta, style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(sig.label, style = MaterialTheme.typography.bodyLarge, color = Parchment)
                        Text(sig.detail, style = MaterialTheme.typography.bodySmall, color = MutedInk)
                    }
                    Text("+${sig.weight.toInt()}", style = NumberStyles.Small, color = NeonMagenta)
                }
            }
        }
    }
}

@Composable
private fun RecommendationsCard(recommendations: List<String>) {
    RuneCard(Modifier.fillMaxWidth(), borderColor = Brass.copy(alpha = 0.5f)) {
        RuneTitle("The Oracle advises")
        Spacer(Modifier.height(8.dp))
        if (recommendations.isEmpty()) {
            Text("Nothing to advise. Hold your course.", style = MaterialTheme.typography.bodyMedium, color = MutedInk)
        } else {
            recommendations.forEach { rec ->
                Row(Modifier.padding(vertical = 5.dp)) {
                    Text("◆", color = Brass, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 4.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(rec, style = MaterialTheme.typography.bodyMedium, color = Parchment)
                }
            }
        }
    }
}
