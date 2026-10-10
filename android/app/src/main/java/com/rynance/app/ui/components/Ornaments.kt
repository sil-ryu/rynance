package com.rynance.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rynance.app.ui.theme.Brass
import com.rynance.app.ui.theme.BrassDim
import com.rynance.app.ui.theme.Jade
import com.rynance.app.ui.theme.MutedInk
import com.rynance.app.ui.theme.Parchment
import com.rynance.app.ui.theme.RuneShapes
import com.rynance.app.ui.theme.Slate

/** "── ◆ ──" ornamental divider, optionally with a small-caps label. */
@Composable
fun SectionDivider(modifier: Modifier = Modifier, label: String? = null) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .weight(1f)
                .height(1.dp)
                .background(Brush.horizontalGradient(listOf(Color.Transparent, BrassDim))),
        )
        Text(
            text = if (label == null) "  ◆  " else "  ◆  ${label.uppercase()}  ◆  ",
            style = MaterialTheme.typography.labelSmall,
            color = Brass,
            modifier = if (label != null) Modifier.semantics { heading() } else Modifier,
        )
        Box(
            Modifier
                .weight(1f)
                .height(1.dp)
                .background(Brush.horizontalGradient(listOf(BrassDim, Color.Transparent))),
        )
    }
}

/** Heraldic screen title (uppercase serif) + plain subtitle, with optional actions on the right. */
@Composable
fun ScreenHeader(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Column(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = title.uppercase(),
                    style = MaterialTheme.typography.headlineMedium,
                    color = Parchment,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedInk,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, content = actions)
        }
        SectionDivider()
    }
}

/** Small uppercase serif label used above values in cards. */
@Composable
fun RuneLabel(text: String, modifier: Modifier = Modifier, color: Color = MutedInk) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.titleSmall,
        color = color,
        modifier = modifier,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Card section title (uppercase serif with a leading diamond). */
@Composable
fun RuneTitle(text: String, modifier: Modifier = Modifier, color: Color = Parchment) {
    Row(modifier.semantics(mergeDescendants = true) { heading() }, verticalAlignment = Alignment.CenterVertically) {
        Text("◆", color = Brass, style = MaterialTheme.typography.labelSmall)
        Spacer(Modifier.width(8.dp))
        Text(text.uppercase(), style = MaterialTheme.typography.titleMedium, color = color)
    }
}

/** Outlined status tag, e.g. PENDING / OPEN / PAPER. */
@Composable
fun StatusPill(text: String, color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .border(BorderStroke(1.dp, color.copy(alpha = 0.8f)), RuneShapes.Pill)
            .background(color.copy(alpha = 0.12f), RuneShapes.Pill)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(text.uppercase(), style = MaterialTheme.typography.labelSmall, color = color, maxLines = 1)
    }
}

/** Selectable cut-corner chip with a 48dp touch target. */
@Composable
fun RuneChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Jade,
    enabled: Boolean = true,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RuneShapes.Chip,
        color = if (selected) color.copy(alpha = 0.18f) else Slate,
        border = BorderStroke(1.dp, if (selected) color else BrassDim),
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .semantics {
                this.selected = selected
                role = Role.Tab
            },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = when {
                    !enabled -> MutedInk.copy(alpha = 0.5f)
                    selected -> color
                    else -> Parchment
                },
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
    }
}

/** "Label ........ value" row used inside cards. */
@Composable
fun StatLine(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = Parchment,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MutedInk, modifier = Modifier.weight(1f))
        Text(value, style = com.rynance.app.ui.theme.NumberStyles.Body, color = valueColor)
    }
}
