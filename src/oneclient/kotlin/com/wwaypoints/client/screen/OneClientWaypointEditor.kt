package com.wwaypoints.client.screen

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import com.wwaypoints.client.Waypoint
import com.wwaypoints.client.sharing.PartySyncService
import com.wwaypoints.client.sharing.SharingAvailability
import kotlinx.coroutines.delay
import net.minecraft.client.gui.components.EditBox
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.EmptyState
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.TextField
import org.polyfrost.design.ui.theme.PolyTheme

// Right pane of the OneClient Waypoints window: the classic details panel, drawn natively.
// Every control reads and writes the classic panel's state through [OneClientEditor], so
// validation, undo, saving and sharing sync are the classic code paths.

/** The classic create form, shown when nothing is selected. */
@Composable
internal fun NoSelection() = EditorHost(null)

/** The classic details panel for one waypoint, clump, group or folder. */
@Composable
internal fun WaypointEditor(waypoint: Waypoint) = EditorHost(setOf(waypoint.id))

/** The classic bulk editor for several selected items (two or more ids). */
@Composable
internal fun WaypointMultiEditor(ids: Set<String>) = EditorHost(ids)

/** Kept for callers of the earlier editor: deletes through the classic Delete action. */
internal fun delete(waypoint: Waypoint) {
    val e = OneClientEditor.engine() ?: return
    OneClientEditor.bindSingle(e, waypoint.id)
    OneClientEditor.act { it.deleteSelected() }
}

@Composable
private fun EditorHost(ids: Set<String>?) {
    val e = live { OneClientEditor.engine() }
    if (e == null) {
        EmptyState("Join a world first", Modifier.fillMaxSize(), icon = "list", text = "Waypoints belong to a world or server.")
        return
    }
    remember(e, ids) {
        when {
            ids == null -> OneClientEditor.bindSingle(e, null)
            ids.size <= 1 -> OneClientEditor.bindSingle(e, ids.first())
            else -> OneClientEditor.bindMulti(e, ids)
        }
        e
    }
    LaunchedEffect(e) {
        // The waypoint list already ticks the engine it shares with this editor.
        while (OneClientWaypointListBackend.current?.screen !== e) {
            delay(50)
            OneClientEditor.tick()
        }
    }
    DisposableEffect(e) { onDispose { OneClientEditor.flush(e) } }
    // Binding fills the engine's plain Java fields, which Compose cannot observe; rebuild the panel
    // for each selection (as classic rebuilds its widgets) so no field keeps the previous item.
    key(ids) { DetailsPanel(e) }
}

@Composable
private fun DetailsPanel(e: OneClientEditorEngine) {
    val spacing = PolyTheme.current.spacing
    live { }
    val multiOnly = e.multiSelectedIds.size > 1 && e.currentBulkEditCollection() == null
    val shared = e.sharedFolderEditor?.active() == true
    val pickers = remember(e) { EditorPickers() }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(spacing.l)) {
            if (!multiOnly) {
                ModeHeader(e)
                TopCard(e, pickers)
            }
            // The classic panel never scrolls in its usual modes: the cards fill the space down to
            // the footer. Only unusually tall content (shared folders, long member lists) scrolls.
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val viewport = constraints.maxHeight
                ScrollContainer(rememberScrollState(), Modifier.fillMaxSize(), gutter = 0.dp) {
                    when {
                        multiOnly -> Unit
                        shared -> Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing.l)) { SharedFolderSections(e) }
                        else -> PropertySections(e, pickers, viewport)
                    }
                }
            }
            Footer(e)
        }
        EditorPickerPopups(e, pickers)
    }
}

/** Label and Block Display side by side and equally tall, then the Advanced card down to the footer. */
@Composable
private fun PropertySections(e: OneClientEditorEngine, pickers: EditorPickers, viewport: Int) {
    val spacing = PolyTheme.current.spacing
    val label = e.shown(e.labelHeaderWidget)
    val block = e.shown(e.blockHeaderWidget)
    val advanced = advancedCardShown(e)
    FillLastColumn(viewport, spacing.l, Modifier.fillMaxWidth()) {
        if (label || block) {
            EqualHeightRow(listOf(1f, 1f), spacing.l, Modifier.fillMaxWidth()) {
                if (label) LabelCard(e, pickers, Modifier.fillMaxSize())
                if (block) BlockCard(e, Modifier.fillMaxSize())
            }
        }
        if (advanced) AdvancedCard(e, Modifier.fillMaxSize())
    }
}

/** "Create waypoint" / "Edit folder" with its helper line and the Visible toggle at the right. */
@Composable
private fun ModeHeader(e: OneClientEditorEngine) {
    // Engine state is plain Java; re-read it whenever the editor reports a change.
    live { }
    val spacing = PolyTheme.current.spacing
    val partyFolder = WaypointPartyFolderActions.isPartyFolder(e.selected, PartySyncService.get().snapshot())
    val state = WaypointListModeHeaderRenderer.state(e.multiSelectedIds.size, e.currentBulkEditCollection(), e.selected, partyFolder)
    if (!state.visible()) return
    Row(Modifier.fillMaxWidth().heightIn(min = waypointHeaderHeight), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.m)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
            Text(state.title(), style = PolyTheme.typography.titleMedium, maxLines = 1)
            Text(state.helperText(), color = PolyTheme.current.textColorSecondary, style = PolyTheme.typography.small, maxLines = 1)
        }
        val toggle = e.waypointVisibleToggle
        if (toggle != null && toggle.shown) {
            val visible = e.isCurrentWaypointVisible()
            EditorToggle("Visible", visible, toggle.active, icon = if (visible) "eye" else "eye-off", tooltip = lockTip(e)) {
                OneClientEditor.act { it.toggleCurrentWaypointVisible() }
            }
        }
    }
}

/** Name, coordinates and Copy Coords; folders and common bulk edits also carry their color row here. */
@Composable
private fun TopCard(e: OneClientEditorEngine, pickers: EditorPickers) {
    // Engine state is plain Java; re-read it whenever the editor reports a change.
    live { }
    val spacing = PolyTheme.current.spacing
    val nameField = e.nameField ?: return
    val coords = e.xField?.shown == true
    val folderLike = WaypointListDetailsStateController.folderEditorActive(e) || e.commonBulkFieldsEditorActive()
    EditorCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(spacing.m)) {
            if (nameField.shown) {
                Column(Modifier.weight(1f)) {
                    EditorCaption("Name")
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.s)) {
                        SharingAttribution(e)
                        val mixed = WaypointListDetailsStateController.bulkNameFieldHasMixedNames(e)
                        EngineField(e, { it.nameField }, Modifier.weight(1f), if (mixed) "Multiple names" else "Name") { field, _, next ->
                            OneClientEditor.act { field.setValue(next) }
                        }
                    }
                }
            }
            if (coords) CoordinateFields(e)
            val copy = e.copyCoordsButton
            if (copy != null && copy.shown) {
                TextButton("Copy Coords", "copy", { OneClientEditor.act { it.copySelectedCoordsToClipboard() } }, enabled = copy.active)
            }
        }
        if (folderLike && e.shown(e.colorEyedropperButton)) ColorRow(e, pickers, caption = false)
    }
}

@Composable
private fun CoordinateFields(e: OneClientEditorEngine) {
    // Engine state is plain Java; re-read it whenever the editor reports a change.
    live { }
    val focus = remember { List(3) { FocusRequester() } }
    val fields: List<(OneClientEditorEngine) -> EditBox?> = listOf({ it.xField }, { it.yField }, { it.zField })
    val hints = listOf(e.createHintX, e.createHintY, e.createHintZ)
    val hinted = e.selected == null && e.createHintsActive
    for (axis in 0..2) {
        Column(Modifier.width(84.dp)) {
            EditorCaption(listOf("X", "Y", "Z")[axis])
            val placeholder = if (hinted) hints[axis] else null
            EngineField(e, fields[axis], Modifier.fillMaxWidth(), placeholder, focus[axis]) { field, old, next ->
                editCoordinate(e, field, old, next, axis == 1, focus.getOrNull(axis + 1))
            }
        }
    }
}

/** Mirrors the classic coordinate key handling: Space moves on, '~' makes Y dynamic, paste fills all three. */
private fun editCoordinate(e: OneClientEditorEngine, field: EditBox, old: String, next: String, y: Boolean, nextField: FocusRequester?) {
    val added = next.length - old.length
    when {
        // Pasting over a selected number may not make the text longer.
        WaypointListCoordinateFields.isCoordinateTriple(next) ->
            OneClientEditor.act { WaypointListCoordinateFields.tryPasteIntoFocusedCoordinateField(it) }
        added == 1 && next.count { it == ' ' } > old.count { it == ' ' } -> nextField?.requestFocus()
        added == 1 && y && next.count { it == '~' } > old.count { it == '~' } ->
            OneClientEditor.act { WaypointListCoordinateFields.setFocusedYFieldDynamic(it) }
        added > 1 -> OneClientEditor.act { WaypointListCoordinateFields.tryPasteIntoFocusedCoordinateField(it) }
        else -> OneClientEditor.act { field.setValue(next) }
    }
}

/**
 * A native text field backed by one of the engine's EditBoxes. Focus is mirrored onto the
 * EditBox so classic rules that look at the focused field (bulk name sync, coordinate paste)
 * behave the same; the EditBox's filter and responder validate and apply every change.
 */
@Composable
private fun EngineField(
    e: OneClientEditorEngine,
    field: (OneClientEditorEngine) -> EditBox?,
    modifier: Modifier,
    placeholder: String?,
    focusRequester: FocusRequester? = null,
    onEdit: (EditBox, String, String) -> Unit,
) {
    // Subscribe to editor changes: classic code (undo, coordinate paste, bulk name sync) rewrites
    // the EditBox without this field's parameters changing.
    val box = live { field(e) } ?: return
    val boxValue = box.value
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    var text by remember { mutableStateOf(boxValue) }
    // While focused the field shows its own text; take the EditBox value whenever something else
    // changed it, so a later keystroke cannot write the old text back.
    val seen = remember { arrayOf(boxValue) }
    if (seen[0] != boxValue) {
        seen[0] = boxValue
        text = boxValue
    }
    LaunchedEffect(focused) {
        field(e)?.let {
            text = it.value
            if (it.isFocused != focused) it.isFocused = focused
        }
    }
    TextField(
        if (focused) text else boxValue,
        { next ->
            val current = field(e) ?: return@TextField
            if (!current.isFocused) current.isFocused = true
            onEdit(current, current.value, next)
            text = field(e)?.value ?: next
        },
        modifier,
        placeholder = placeholder,
        enabled = box.active,
        focusRequester = focusRequester,
        interactionSource = source,
    )
}

/** The editor face shown before the name of a shared item, with "editor — action" on hover. */
@Composable
private fun SharingAttribution(e: OneClientEditorEngine) {
    val attribution = live { OneClientEditorSharing.attribution(e) } ?: return
    LockTip("${attribution.editor()} — ${attribution.action()}") {
        PartyPlayerFace(attribution.editor(), null, 18.dp)
    }
}

/** The classic footer: Warp, Send/Invite, Delete (or Disband/Leave/Stop Sharing) and Done, or Create and Cancel. */
@Composable
private fun Footer(e: OneClientEditorEngine) {
    // Engine state is plain Java; re-read it whenever the editor reports a change.
    live { }
    val spacing = PolyTheme.current.spacing
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.m)) {
        val create = e.createButton
        if (create != null && create.shown) {
            TextButton(create.message.string, "plus", { OneClientEditor.act { it.primaryAction() } }, Modifier.weight(1f),
                style = ControlStyle.Primary, enabled = create.active, fillWidth = true)
        } else {
            Box(Modifier.weight(1f))
        }
        WarpButton(e)
        val share = e.shareButton
        if (share != null && share.shown) {
            val blocked = (share as? UiButton)?.sharingBlocked() == true
            val tip = if (blocked) SharingAvailability.hint() else OneClientEditorSharing.shareTooltip(e)
            LockTip(tip) {
                TextButton(share.message.string, "upload", { OneClientEditor.act { it.openSharing() } },
                    style = ControlStyle.Primary, enabled = share.active && !blocked)
            }
        }
        val delete = e.deleteButton
        if (delete != null && delete.shown) {
            val blocked = (delete as? UiButton)?.sharingBlocked() == true
            val label = delete.message.string
            LockTip(if (blocked) SharingAvailability.hint() else null) {
                TextButton(label, if (label == "Delete") "trash" else "x-circle", { OneClientEditor.act { it.deleteSelected() } },
                    style = ControlStyle.Danger, enabled = delete.active && !blocked)
            }
        }
        val close = e.closeButton
        if (close != null) TextButton(close.message.string, { OneClientEditor.act { it.closeScreen() } })
    }
}

/** The classic locked-edit tooltip, shown over controls a lock disables. */
internal fun lockTip(e: OneClientEditorEngine): String? =
    if (e.selected != null && e.isCurrentEditLocked()) e.lockedEditTooltip().string else null
