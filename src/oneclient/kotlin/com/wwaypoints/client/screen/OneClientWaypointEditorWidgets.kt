package com.wwaypoints.client.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import net.minecraft.client.gui.components.AbstractWidget
import org.polyfrost.design.ui.components.CardBorder
import org.polyfrost.design.ui.components.Divider
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.Switch
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TooltipBox
import org.polyfrost.design.ui.components.TooltipDefaults
import org.polyfrost.design.ui.components.cardSurface
import org.polyfrost.design.ui.theme.PolyTheme

// Small building blocks of the native details panel, mirroring the classic row widgets.

/** Whether a classic details-scroll widget is shown, as decided by the classic visibility rules. */
internal fun OneClientEditorEngine.shown(widget: AbstractWidget?): Boolean =
    widget != null && detailsScrollState.desiredVisible(widget)

/** Whether a classic details-scroll widget accepts input. */
internal fun OneClientEditorEngine.usable(widget: AbstractWidget?): Boolean =
    widget != null && detailsScrollState.desiredActive(widget)

/** The muted caption above a control, like the classic CaptionWidget. */
@Composable
internal fun EditorCaption(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.padding(bottom = PolyTheme.current.spacing.xs), color = PolyTheme.current.textColorSecondary, style = PolyTheme.typography.small, maxLines = 1)
}

/**
 * A titled card, like the classic Label and Block Display panels: the title row carries the
 * section's own on/off switch where the classic header carries its toggle row.
 */
@Composable
internal fun EditorCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    toggle: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val spacing = PolyTheme.current.spacing
    Column(
        modifier.fillMaxWidth().cardSurface(hoverGlow = false, border = CardBorder.Solid).padding(spacing.l),
        verticalArrangement = Arrangement.spacedBy(spacing.m),
    ) {
        if (title != null) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f), style = PolyTheme.typography.titleSmall, maxLines = 1)
                toggle?.invoke(this)
            }
            Divider()
        }
        content()
    }
}

/** The classic ToggleRowWidget: an optional icon, a label and a switch. */
@Composable
internal fun EditorToggle(
    label: String,
    checked: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    icon: String? = null,
    tooltip: String? = null,
    switchAtEnd: Boolean = false,
    onToggle: () -> Unit,
) {
    val spacing = PolyTheme.current.spacing
    LockTip(tooltip, modifier) {
        Row(
            // Full-width rows fill the space the caller gave; the compact Visible toggle wraps.
            if (switchAtEnd) Modifier.fillMaxWidth() else Modifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.s),
        ) {
            if (icon != null) Icon(icon, null, Modifier.size(16.dp), tint = PolyTheme.current.textColorSecondary)
            // Full-width rows put the switch at the right edge, as the classic toggle rows do.
            Text(label, Modifier.weight(1f, fill = switchAtEnd), style = PolyTheme.typography.bodyMedium, maxLines = 1)
            Switch(checked, { if (it != checked) onToggle() }, enabled = enabled, stateLabel = false)
        }
    }
}

/** A row of label and trailing controls filling the card width. */
@Composable
internal fun EditorRow(label: String, modifier: Modifier = Modifier, trailing: @Composable RowScope.() -> Unit) {
    val spacing = PolyTheme.current.spacing
    Row(
        modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.m),
    ) {
        Text(label, Modifier.weight(1f), style = PolyTheme.typography.bodyMedium, maxLines = 1)
        trailing()
    }
}

/**
 * Shows the classic locked-edit tooltip over controls that a lock disables. The tooltip host
 * stays in place while [text] is null (it then never opens), so locking or unlocking does not
 * rebuild the control and reset its hover, focus or drag. [modifier] goes on the outermost node,
 * where a parent Row's weight still applies.
 */
@Composable
internal fun LockTip(text: String?, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    TooltipBox(
        text ?: "",
        modifier,
        showOnFocus = text != null,
        delayMillis = if (text != null) TooltipDefaults.delayMillis else Long.MAX_VALUE,
    ) { content() }
}
