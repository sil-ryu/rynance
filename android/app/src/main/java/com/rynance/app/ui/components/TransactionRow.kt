package com.rynance.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rynance.app.data.remote.dto.TransactionDto
import com.rynance.app.domain.model.Money
import com.rynance.app.domain.model.TimeFormat
import com.rynance.app.ui.theme.Jade
import com.rynance.app.ui.theme.MutedInk
import com.rynance.app.ui.theme.NeonMagenta
import com.rynance.app.ui.theme.NumberStyles
import com.rynance.app.ui.theme.Parchment
import com.rynance.app.ui.theme.RuneShapes

/** One transaction: category glyph, merchant, category/date, signed amount. */
@Composable
fun TransactionRow(
    tx: TransactionDto,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val title = tx.merchant?.takeIf { it.isNotBlank() } ?: tx.description
    val spoken = buildString {
        append(title)
        append(", ")
        append(tx.category.label())
        append(", ")
        append(Money.format(tx.amountMinor, signed = true))
        if (tx.impulse) append(", flagged as impulse")
    }
    val clickable = if (onClick != null) {
        Modifier.clickable(onClickLabel = "Change category", role = Role.Button, onClick = onClick)
    } else {
        Modifier
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .then(clickable)
            .semantics(mergeDescendants = true) { contentDescription = spoken }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val c = tx.category.color()
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .border(BorderStroke(1.dp, c.copy(alpha = 0.7f)), RuneShapes.Pill)
                .background(c.copy(alpha = 0.12f), RuneShapes.Pill),
        ) {
            Text(tx.category.glyph(), color = c, style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                color = Parchment,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "${tx.category.label()} · ${TimeFormat.shortDate(tx.bookedAt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedInk,
                )
                if (tx.impulse) StatusPill("impulse", NeonMagenta)
            }
        }
        Spacer(Modifier.width(8.dp))
        MoneyText(
            minor = tx.amountMinor,
            signed = true,
            style = NumberStyles.Body,
            color = if (tx.amountMinor > 0) Jade else Parchment,
        )
    }
}
