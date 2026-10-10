package com.rynance.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rynance.app.domain.model.Money
import com.rynance.app.ui.theme.Brass
import com.rynance.app.ui.theme.Crimson
import com.rynance.app.ui.theme.MutedInk
import com.rynance.app.ui.theme.NeonMagenta
import com.rynance.app.ui.theme.NumberStyles
import com.rynance.app.ui.theme.Parchment
import androidx.compose.ui.text.TextStyle

/** Money in TRY from minor units, monospace (`₺22.500,00`). */
@Composable
fun MoneyText(
    minor: Long,
    modifier: Modifier = Modifier,
    style: TextStyle = NumberStyles.Body,
    color: Color = Parchment,
    signed: Boolean = false,
    withDecimals: Boolean = true,
) {
    Text(
        text = Money.format(minor, signed = signed, withDecimals = withDecimals),
        style = style,
        color = color,
        modifier = modifier,
        maxLines = 1,
    )
}

@Composable
fun LoadingState(modifier: Modifier = Modifier, message: String = "Consulting the ledger…") {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        EnsoSpinner()
        Spacer(Modifier.height(16.dp))
        Text(message, style = MaterialTheme.typography.bodyMedium, color = MutedInk)
    }
}

@Composable
fun EmptyState(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    glyph: String = "◇",
    action: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp, horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(glyph, style = MaterialTheme.typography.displaySmall, color = Brass)
        Spacer(Modifier.height(8.dp))
        Text(title.uppercase(), style = MaterialTheme.typography.titleMedium, color = Parchment, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MutedInk, textAlign = TextAlign.Center)
        if (action != null) {
            Spacer(Modifier.height(16.dp))
            action()
        }
    }
}

@Composable
fun ErrorState(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    RuneCard(modifier = modifier.fillMaxWidth(), borderColor = Crimson.copy(alpha = 0.6f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("✕", color = Crimson, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                RuneLabel("The ledger is silent", color = Crimson)
                Text(
                    message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Parchment,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        GhostButton(text = "Try again", onClick = onRetry, color = Crimson)
    }
}

/** Prominent message for 422 RULE_VIOLATION responses from the vault/settings. */
@Composable
fun RuleViolationCard(
    message: String,
    modifier: Modifier = Modifier,
    title: String = "The vault refuses",
) {
    RuneCard(
        modifier = modifier.fillMaxWidth(),
        borderColor = NeonMagenta,
        glow = NeonMagenta,
    ) {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("⛨", color = NeonMagenta, style = MaterialTheme.typography.titleLarge)
            Column(Modifier.weight(1f)) {
                RuneLabel(title, color = NeonMagenta)
                Text(
                    message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Parchment,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
                )
            }
        }
    }
}
