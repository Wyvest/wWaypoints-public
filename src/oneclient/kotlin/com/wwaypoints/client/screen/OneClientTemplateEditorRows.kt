package com.wwaypoints.client.screen

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wwaypoints.client.WaypointTemplates
import kotlinx.coroutines.delay
import org.polyfrost.design.ui.components.CardBorder
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.EmptyState
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.IconButton
import org.polyfrost.design.ui.components.IconButtonStyle
import org.polyfrost.design.ui.components.ReorderState
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.TextField
import org.polyfrost.design.ui.components.cardSurface
import org.polyfrost.design.ui.components.rememberReorderState
import org.polyfrost.design.ui.components.reorderHandle
import org.polyfrost.design.ui.components.reorderItem
import org.polyfrost.design.ui.components.selectableRow
import org.polyfrost.design.ui.components.withItemMoved
import org.polyfrost.design.ui.theme.PolyTheme

// Rows of the OneClient Template Editor: drag handle, structure preview, bold name and summary,
// then Use, Export, Group preset and Delete, as in the classic `MyPresetRowLayout.forTemplatePicker`.

/** Classic row pitch is 74 with a 4-unit gap, so each card is 70 tall. */
/** The classic row (shared with the Preset Library) in classic units. */
private val ROW_HEIGHT = (70 * LIBRARY_DP_PER_UNIT).dp
private val PREVIEW_SIZE = (60 * LIBRARY_DP_PER_UNIT).dp
/** The classic list scrolls by one row while a drag is within 38 units of either edge. */
private val AUTO_SCROLL_EDGE = 38.dp

@Composable
internal fun TemplateRows(ui: TemplateEditorUi, modifier: Modifier) {
    val spacing = PolyTheme.current.spacing
    val stored = live { ui.templates() }
    var local by remember { mutableStateOf<List<WaypointTemplates.Template>?>(null) }
    var movedName by remember { mutableStateOf<String?>(null) }
    val rows = local ?: stored
    val reorder = rememberReorderState(
        Orientation.Vertical,
        { from, to ->
            val current = local ?: stored
            if (movedName == null) movedName = current.getOrNull(from)?.name
            current.withItemMoved(from, to)?.let { local = it }
        },
        {
            val order = local
            val moved = movedName
            local = null
            movedName = null
            if (order != null && moved != null) {
                val target = order.indexOfFirst { it.name == moved }
                if (target >= 0) ui.move(moved, target)
            }
        },
    )
    if (rows.isEmpty()) {
        Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            EmptyState("No templates yet. Create one from a waypoint group.", icon = "grid")
        }
        return
    }
    val scroll = rememberScrollState()
    RevealSelected(ui, rows, scroll)
    AutoScrollWhileDragging(reorder, scroll, modifier) { tracked ->
        ScrollContainer(scroll, tracked.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                rows.forEachIndexed { index, template ->
                    androidx.compose.runtime.key(template.name ?: "#$index") {
                        TemplateRow(ui, template, index, reorder)
                    }
                }
            }
        }
    }
}

/** Scrolls a newly imported or renamed template into view, like `selectTemplateByName`. */
@Composable
private fun RevealSelected(ui: TemplateEditorUi, rows: List<WaypointTemplates.Template>, scroll: ScrollState) {
    val target = ui.revealName ?: return
    val spacing = PolyTheme.current.spacing
    val density = androidx.compose.ui.platform.LocalDensity.current
    LaunchedEffect(target, rows.size) {
        val index = rows.indexOfFirst { it.name == target }
        ui.revealName = null
        if (index < 0) return@LaunchedEffect
        val pitch = with(density) { (ROW_HEIGHT + spacing.xs).toPx() }
        val top = (index * pitch).toInt()
        val viewport = scroll.viewportSize
        if (top < scroll.value) scroll.animateScrollTo(top)
        else if (viewport > 0 && top + pitch > scroll.value + viewport) scroll.animateScrollTo((top + pitch - viewport).toInt())
    }
}

/**
 * Tracks the pointer over the list and, while a row is dragged near the top or bottom edge,
 * scrolls the list so a template can be moved past the visible rows.
 */
@Composable
private fun AutoScrollWhileDragging(
    reorder: ReorderState,
    scroll: ScrollState,
    modifier: Modifier,
    content: @Composable (Modifier) -> Unit,
) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    var pointerY by remember { mutableFloatStateOf(-1f) }
    var height by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(reorder.isDragging) {
        val edge = with(density) { AUTO_SCROLL_EDGE.toPx() }
        val step = with(density) { 8.dp.toPx() }
        while (reorder.isDragging) {
            val y = pointerY
            if (y >= 0f && height > 0f) {
                if (y <= edge && scroll.value > 0) scroll.scrollBy(-step)
                else if (y >= height - edge && scroll.value < scroll.maxValue) scroll.scrollBy(step)
            }
            delay(16)
        }
    }
    content(
        modifier.onSizeChanged { height = it.height.toFloat() }.pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    pointerY = event.changes.firstOrNull()?.position?.y ?: -1f
                }
            }
        },
    )
}

@Composable
private fun TemplateRow(ui: TemplateEditorUi, template: WaypointTemplates.Template, index: Int, reorder: ReorderState) {
    val theme = PolyTheme.current
    val spacing = theme.spacing
    val name = template.name
    val key: Any = name ?: index
    val editing = name != null && ui.editingName == name
    val selected = name != null && ui.selectedName == name
    Row(
        Modifier.fillMaxWidth().height(ROW_HEIGHT)
            // Drags start from the handle or the name only, as in the classic list.
            .reorderItem(reorder, key, index, false)
            .cardSurface(hoverGlow = true, border = CardBorder.Solid)
            .selectableRow(selected, { ui.select(template) }, name ?: "Template", sound = null)
            .padding(horizontal = spacing.m, vertical = spacing.s),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.m),
    ) {
        Row(
            Modifier.fillMaxHeight().reorderHandle(reorder, key, !editing).selectOnPress { ui.select(template) },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.m),
        ) {
            Box(Modifier.width(16.dp), contentAlignment = Alignment.Center) {
                Icon("dots-grid", "Drag to reorder", Modifier.size(16.dp), tint = theme.textColorSecondary)
            }
            TemplateStructureThumbnail(template, Modifier.size(PREVIEW_SIZE))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
            if (editing && name != null) {
                TemplateRenameField(name, Modifier.fillMaxWidth(), { ui.commitRename(name, it) }, ui::cancelRename)
            } else {
                Box(
                    Modifier.fillMaxWidth().reorderHandle(reorder, key, name != null).doublePress {
                        ui.select(template)
                        ui.beginRename(template)
                    },
                ) {
                    Text(
                        name ?: "Template", color = theme.textColor, style = PolyTheme.typography.body.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1, overflow = TextOverflow.Ellipsis, legacyFormatting = false,
                    )
                }
            }
            Text(
                live { TemplatePreviewRenderer.summary(template) }, color = theme.mutedText, style = PolyTheme.typography.small,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        TextButton("Use", { ui.editingName = null; ui.apply(template) }, size = ControlSize.Compact, leading = { Icon("right-arrow", null, Modifier.size(14.dp)) })
        IconButton("upload", "Export", { ui.editingName = null; ui.export(template) }, style = IconButtonStyle.Framed, size = ControlSize.Compact)
        TemplateGroupPresetButton(template) {
            ui.select(template)
            ui.changed()
        }
        IconButton("trash", "Delete", { ui.delete(template) }, style = IconButtonStyle.Framed, size = ControlSize.Compact, danger = true, restTint = PolyTheme.current.error)
    }
}

/** Runs [onPress] on every press without consuming it, so the press can still start a drag. */
private fun Modifier.selectOnPress(onPress: () -> Unit): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        onPress()
    }
}

/** The classic name double-click (450 ms) that starts an inline rename; presses are not consumed. */
private fun Modifier.doublePress(onDouble: () -> Unit): Modifier = pointerInput(Unit) {
    var last = 0L
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val now = System.currentTimeMillis()
        if (now - last <= 450L) {
            last = 0L
            onDouble()
        } else last = now
    }
}

/** Inline rename: Enter or clicking away commits, Escape cancels, at most 64 characters. */
@Composable
private fun TemplateRenameField(initial: String, modifier: Modifier, onCommit: (String) -> Unit, onCancel: () -> Unit) {
    var value by remember { mutableStateOf(initial) }
    val focus = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    TextField(
        value, { value = it },
        modifier
            .onPreviewKeyEvent {
                if (it.type == KeyEventType.KeyDown && it.key == Key.Escape) {
                    finished = true
                    onCancel()
                    true
                } else false
            }
            .onFocusChanged {
                if (it.hasFocus) focused = true
                else if (focused && !finished) {
                    finished = true
                    onCommit(value)
                }
            },
        placeholder = "Template name",
        size = ControlSize.Compact,
        maxLength = 64,
        focusRequester = focus,
        onSubmit = {
            if (!finished) {
                finished = true
                onCommit(value)
            }
        },
    )
}
