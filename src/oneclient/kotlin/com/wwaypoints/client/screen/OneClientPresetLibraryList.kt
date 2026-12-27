package com.wwaypoints.client.screen

import com.wwaypoints.client.compat.InputCompat
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mojang.blaze3d.platform.InputConstants
import com.wwaypoints.WaypointsClient
import com.wwaypoints.client.label.preset.LabelPreset
import com.wwaypoints.client.label.preset.LabelPresetStore
import com.wwaypoints.client.sharing.PresetInvitations
import com.wwaypoints.client.sharing.PresetSharingService
import com.wwaypoints.client.sharing.SharingAvailability
import kotlinx.coroutines.delay
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import org.polyfrost.design.ui.components.CardBorder
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.EmptyState
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.IconButton
import org.polyfrost.design.ui.components.IconButtonStyle
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.TextField
import org.polyfrost.design.ui.components.TooltipBox
import org.polyfrost.design.ui.components.cardSurface
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.oneconfig.api.ui.v1.components.KeybindField
import org.polyfrost.oneconfig.api.ui.v1.keybind.OneConfigKeybind

// The "My presets" list of the OneClient Preset Library: the classic rows (drag handle, preview,
// name, keybind, show/hide, copy, share, edit, delete), the invitation banner and the footer.

/** Classic rows are 74 units with a 4-unit gap; sizes below are classic units times [LIBRARY_DP_PER_UNIT]. */
internal fun units(value: Int) = (value * LIBRARY_DP_PER_UNIT).dp

private val ROW_HEIGHT = units(70)

/** Text alpha of a hidden preset's name and drag handle. */
private const val HIDDEN_ALPHA = 0.6f

/** State shared by the library body and its dialogs. */
internal class PresetLibraryUi(val parent: Screen?, val close: () -> Unit) {
    var status by mutableStateOf("")
    var statusError by mutableStateOf(false)
    var statusId by mutableStateOf(0)
    var creating by mutableStateOf(false)
    var duplicating by mutableStateOf<LabelPreset?>(null)
    var deleting by mutableStateOf<LabelPreset?>(null)
    var blockProperties by mutableStateOf<String?>(null)
    var sending by mutableStateOf<LabelPreset?>(null)
    var confirmingDelete by mutableStateOf<LabelPreset?>(null)
    var editingId by mutableStateOf<String?>(null)
        private set
    /** The open rename field's text, kept here so any action can save it first. */
    var renameDraft by mutableStateOf("")
    var busyInvitation by mutableStateOf(false)
    var invitationIndex by mutableStateOf(0)
    val blockEdits = BlockPropertiesEditSession()

    fun say(message: String, error: Boolean = false) {
        status = message
        statusError = error
        statusId++
    }

    fun finishEdits() = blockEdits.finish()

    /** Whether a dialog covers the list, so game-drawn previews under it are hidden. */
    val dialogOpen: Boolean
        get() = creating || duplicating != null || deleting != null || blockProperties != null ||
            sending != null || confirmingDelete != null

    /** Mirrors the classic `onPresetLibraryClosed` refresh the parent screen expects. */
    fun notifyParent() {
        (parent as? PresetLibraryScreen.PresetLibraryParent)?.onPresetLibraryClosed()
    }

    /** Classic re-syncs preset keybinds on every rebuild, so new and copied presets get a key slot. */
    fun changed() {
        WaypointsClient.syncPresetCreateKeybindings()
        OneClientPages.changed()
    }

    /** Opens the inline rename for [preset], saving any other open rename first. */
    fun startRename(preset: LabelPreset) {
        val id = preset.id ?: return
        commitRename()
        renameDraft = preset.name ?: ""
        editingId = id
    }

    /**
     * Classic `commitInlineRename`: saves the open rename (a blank name keeps the old one).
     * Every action and click outside the field runs it first, so a typed name is never lost.
     */
    fun commitRename() {
        val id = editingId ?: return
        editingId = null
        val name = renameDraft.trim()
        if (name.isNotEmpty()) LabelPresetStore.renamePreset(id, name)
        changed()
    }

    fun cancelRename() {
        editingId = null
    }

    fun edit(preset: LabelPreset) {
        val id = preset.id ?: return
        commitRename()
        if (LabelPresetStore.isBlockOnlyPreset(preset)) {
            blockProperties = id
            return
        }
        close()
        // Opened from the native stylist: switch its headless classic stylist to this preset, as classic does.
        val host = (parent as? OneClientLabelStylistScreen)?.controller ?: parent
        if (host is PresetLibraryScreen.PresetLibraryParent) host.openPresetForEditing(id)
        else if (!openNativePresetStylist(parent, id)) ScreenPopupHost.open(parent, SettingsScreen.labelPresetStylist(parent, id))
    }
}

@Composable
internal fun PresetLibraryBody(
    parent: Screen?,
    waypointId: String?,
    close: () -> Unit,
    modifier: Modifier = Modifier,
    register: (PresetLibraryUi) -> Unit,
) {
    val ui = remember { PresetLibraryUi(parent, close).also(register) }
    val spacing = PolyTheme.current.spacing
    LaunchedEffect(Unit) {
        LabelPresetStore.ensureLoaded()
        WaypointsClient.syncPresetCreateKeybindings()
        // Invitations arrive and expire outside Compose; the banner ticks its own countdown.
        var seen = -1L
        while (true) {
            val revision = PresetInvitations.get().revision()
            if (revision != seen) {
                seen = revision
                OneClientPages.changed()
            }
            delay(500)
        }
    }
    LaunchedEffect(ui.statusId) {
        if (ui.status.isNotEmpty()) {
            val id = ui.statusId
            delay(4000)
            if (id == ui.statusId) ui.status = ""
        }
    }
    DisposableEffect(Unit) { onDispose { ui.finishEdits() } }
    // One box, so the dialogs never add a gap to the window's spaced column (the footer jumped when one opened).
    Box(modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(spacing.m)) {
            if (!SharingAvailability.blocked()) InvitationBanner(ui)
            PresetRows(ui, Modifier.weight(1f))
            PresetFooter(ui)
        }
        McPreviewLayer(ui.dialogOpen) { PresetLibraryDialogs(ui) }
    }
}

@Composable
private fun PresetRows(ui: PresetLibraryUi, modifier: Modifier) {
    val spacing = PolyTheme.current.spacing
    val rows = live { LabelPresetStore.myPresets().filterNotNull() }
    val reorder = rememberListReorder(spacing.xs, null) { from, to ->
        rows.getOrNull(from)?.id?.let { LabelPresetStore.movePreset(it, to) }
        OneClientPages.changed()
    }
    // Block Only is not a drop slot, so no row can be dropped below it.
    reorder.lastIndex = rows.indexOfLast { !LabelPresetStore.isBlockOnlyPreset(it) }
    if (rows.isEmpty()) {
        Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { EmptyState("No presets saved", icon = "paintbrush") }
        return
    }
    val visibleCount = PresetDeletionService.visiblePresetCount(rows)
    val scroll = rememberScrollState()
    ScrollContainer(scroll, modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
            rows.forEachIndexed { index, preset ->
                androidx.compose.runtime.key(preset.id ?: index) {
                    PresetRow(ui, preset, index, LabelPresetStore.canDeletePreset(preset.id), visibleCount, reorder)
                }
            }
        }
    }
}

@Composable
private fun PresetRow(
    ui: PresetLibraryUi,
    preset: LabelPreset,
    index: Int,
    canDelete: Boolean,
    visibleCount: Int,
    reorder: ListReorder,
) {
    val theme = PolyTheme.current
    val spacing = theme.spacing
    val id = preset.id
    val blockOnly = LabelPresetStore.isBlockOnlyPreset(preset)
    val visible = preset.visibleInLists
    val editing = id != null && ui.editingId == id
    val draggable = !blockOnly && !editing && id != null
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val twoLine = maxWidth < units(480)
        Row(
            Modifier.fillMaxWidth().height(ROW_HEIGHT)
                // Block Only stays last and cannot be dragged.
                .then(if (blockOnly) Modifier else Modifier.listReorderItem(reorder, id ?: index, index, draggable))
                .cardSurface(hoverGlow = false, border = CardBorder.Solid)
                .padding(horizontal = spacing.m, vertical = spacing.s),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.m),
        ) {
            Box(Modifier.width(16.dp), contentAlignment = Alignment.Center) {
                if (!blockOnly) Icon("dots-grid", "Drag to reorder", Modifier.size(16.dp), tint = if (visible) theme.textColorSecondary else theme.mutedText.copy(alpha = HIDDEN_ALPHA))
            }
            PresetPreviewBox(preset, Modifier.size(if (twoLine) units(56) else units(60)))
            if (twoLine) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    NameCell(ui, preset, blockOnly, visible, editing, Modifier.fillMaxWidth())
                    RowActions(ui, preset, blockOnly, canDelete, visibleCount, compact = true)
                }
            } else {
                NameCell(ui, preset, blockOnly, visible, editing, Modifier.weight(1f))
                RowActions(ui, preset, blockOnly, canDelete, visibleCount, compact = false)
            }
        }
    }
}

@Composable
private fun NameCell(ui: PresetLibraryUi, preset: LabelPreset, blockOnly: Boolean, visible: Boolean, editing: Boolean, modifier: Modifier) {
    val theme = PolyTheme.current
    val id = preset.id
    if (editing && id != null) {
        RenameField(ui, modifier)
        return
    }
    var lastDown = remember { 0L }
    Box(
        modifier.height(28.dp).pointerInput(id, blockOnly) {
            // Observes presses without consuming them so a press on the name can still start a drag.
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val now = System.currentTimeMillis()
                if (!blockOnly && id != null && now - lastDown <= 450L) {
                    lastDown = 0L
                    ui.startRename(preset)
                } else lastDown = now
            }
        },
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            LabelPresetStore.displayNameWithState(preset),
            // Classic greys out only the name and handle of a hidden preset; its buttons stay normal.
            color = if (visible) theme.textColor else theme.mutedText.copy(alpha = HIDDEN_ALPHA),
            style = PolyTheme.typography.body,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            legacyFormatting = false,
        )
    }
}

/** Enter or focus loss saves, Escape cancels; the text lives in [PresetLibraryUi.renameDraft]. */
@Composable
private fun RenameField(ui: PresetLibraryUi, modifier: Modifier) {
    val focus = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    TextField(
        ui.renameDraft, { ui.renameDraft = it },
        modifier
            .onPreviewKeyEvent {
                if (it.type == KeyEventType.KeyDown && it.key == Key.Escape) {
                    ui.cancelRename()
                    true
                } else false
            }
            .onFocusChanged {
                if (it.hasFocus) focused = true
                else if (focused) ui.commitRename()
            },
        placeholder = "Preset name",
        size = ControlSize.Compact,
        maxLength = 64,
        focusRequester = focus,
        onSubmit = { ui.commitRename() },
    )
}

@Composable
private fun RowActions(ui: PresetLibraryUi, preset: LabelPreset, blockOnly: Boolean, canDelete: Boolean, visibleCount: Int, compact: Boolean) {
    val spacing = PolyTheme.current.spacing
    val id = preset.id
    val sharingOk = !SharingAvailability.outdated()
    Row(horizontalArrangement = Arrangement.spacedBy(spacing.s), verticalAlignment = Alignment.CenterVertically) {
        PresetKeybind(preset, Modifier.width(if (compact) units(96) else units(110)))
        IconButton(
            if (visible(preset)) "eye" else "eye-off",
            if (preset.visibleInLists) "Hide preset" else "Show preset",
            {
                // The store updates the shared preset object; flipping it again here would undo it in memory.
                val next = !preset.visibleInLists
                ui.commitRename()
                if (id != null && LabelPresetStore.setVisibleInLists(id, next)) {
                    preset.visibleInLists = next
                    ui.changed()
                }
            },
            enabled = !blockOnly && !(preset.visibleInLists && visibleCount <= 1),
            style = IconButtonStyle.Framed,
            tooltip = "Show in Waypoint menu",
        )
        IconButton(
            "copy", "Copy Preset", {
                ui.commitRename()
                ui.duplicating = preset
            },
            enabled = !blockOnly && id != null, style = IconButtonStyle.Framed,
        )
        IconButton(
            "upload", "Share Preset", {
                ui.commitRename()
                ui.sending = preset
            },
            enabled = sharingOk && !blockOnly && id != null, style = IconButtonStyle.Framed,
        )
        IconButton("paintbrush", "Edit Preset", { ui.edit(preset) }, style = IconButtonStyle.Framed)
        IconButton(
            "trash", "Delete Preset", {
                ui.commitRename()
                openDeleteConfirmation(ui, preset)
            },
            enabled = canDelete, style = IconButtonStyle.Framed, danger = true,
            // Classic draws delete red at rest, not only on hover.
            restTint = PolyTheme.current.error,
        )
    }
}

private fun visible(preset: LabelPreset) = preset.visibleInLists

@Composable
private fun PresetKeybind(preset: LabelPreset, modifier: Modifier) {
    val id = preset.id
    val mapping = live { if (id != null) WaypointsClient.getPresetCreateWaypointKey(id) else null }
    val key = live { mapping?.let { InputConstants.getKey(it.saveString()) } }
    val bind = key?.takeIf { it != InputConstants.UNKNOWN }?.let {
        if (it.type == InputConstants.Type.MOUSE) OneConfigKeybind(null, intArrayOf(it.value), 0, 0L) { false }
        else OneConfigKeybind(intArrayOf(it.value), null, 0, 0L) { false }
    }
    // Classic: the bound key on hover, or why the field is disabled.
    val tooltip = if (mapping == null) "Restart Minecraft to register this preset keybind."
    else "Keybind: " + live { WaypointsClient.getKeybindDisplayLabel(mapping).string }
    TooltipBox(tooltip, modifier) {
        KeybindField(bind, { changed ->
            if (mapping == null) return@KeybindField
            val code = changed?.keyCodes?.firstOrNull()
            val mouse = changed?.mouseBtns?.firstOrNull()
            val next = when {
                code != null -> InputConstants.Type.KEYSYM.getOrCreate(code)
                mouse != null -> InputCompat.recordedMouseKey(mouse)
                else -> null
            }
            WaypointsClient.rebindKeyMapping(mapping, next)
            OneClientPages.changed()
        }, Modifier.fillMaxWidth(), enabled = mapping != null, conflict = false, singleKey = true, size = ControlSize.Compact)
    }
}

@Composable
private fun PresetFooter(ui: PresetLibraryUi) {
    val theme = PolyTheme.current
    // Classic layout: the hint (or status) on its own line, then Done on the left and Create New on the right.
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(theme.spacing.s)) {
        if (ui.status.isNotEmpty()) {
            Text(
                ui.status, color = if (ui.statusError) theme.error else theme.textColor, style = PolyTheme.typography.small,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        } else {
            Text("Drag and drop to reorder presets.", color = theme.mutedText, style = PolyTheme.typography.small, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton("Done", {
                ui.commitRename()
                ui.notifyParent()
                ui.close()
            })
            Box(Modifier.weight(1f))
            TextButton("Create New", { ui.commitRename(); ui.creating = true }, style = ControlStyle.Primary, leading = { Icon("plus", null, Modifier.size(16.dp)) })
        }
    }
}

/** Inline, temporary deliveries from other players, shown above the rows for two minutes. */
@Composable
private fun InvitationBanner(ui: PresetLibraryUi) {
    val theme = PolyTheme.current
    val spacing = theme.spacing
    val items = live { PresetInvitations.get().snapshot() }
    if (items.isEmpty()) return
    val index = ui.invitationIndex.coerceIn(0, items.lastIndex)
    val item = items[index]
    // Classic redraws the countdown every frame; re-reading it four times a second keeps each step on time.
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(item.id()) {
        while (true) {
            delay(250)
            tick++
        }
    }
    val remaining = live { tick; PresetInvitations.get().remainingSeconds(item.id()) }
    if (remaining == 0) return
    val valid = remember(item.id()) {
        runCatching { com.wwaypoints.client.label.preset.SharedPresetSnapshot.preview(item.payload()) }.isSuccess
    }
    val count = if (items.size > 1) " (${index + 1}/${items.size})" else ""
    Column(
        Modifier.fillMaxWidth().cardSurface(hoverGlow = false, border = CardBorder.Solid).padding(spacing.m),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        Text("Preset invitation$count · ${remaining}s left", color = PolyTheme.accent, style = PolyTheme.typography.small)
        Text("${item.sender()} sent “${item.name()}”", color = theme.textColor, maxLines = 1, overflow = TextOverflow.Ellipsis, legacyFormatting = false)
        Text(
            if (ui.busyInvitation) "Saving your response…" else if (valid) "Adds a copy. Your current setup stays." else "Unsupported preset. You can decline it.",
            color = theme.mutedText, style = PolyTheme.typography.small,
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.s, Alignment.End), verticalAlignment = Alignment.CenterVertically) {
            if (items.size > 1) {
                TextButton("Next", { ui.invitationIndex = (index + 1) % items.size }, enabled = !ui.busyInvitation)
                Box(Modifier.weight(1f))
            }
            TextButton("Decline", { respond(ui, item, false) }, enabled = !ui.busyInvitation && sharingActive())
            TextButton("Add preset", { respond(ui, item, true) }, style = ControlStyle.Primary, enabled = !ui.busyInvitation && valid && sharingActive())
        }
    }
}

private fun sharingActive() = !SharingAvailability.blocked()

private fun respond(ui: PresetLibraryUi, item: PresetSharingService.Request, accept: Boolean) {
    if (SharingAvailability.blocked() || ui.busyInvitation) return
    ui.busyInvitation = true
    PresetInvitations.get().respond(item, accept).whenComplete { message, error ->
        Minecraft.getInstance().execute {
            ui.busyInvitation = false
            if (error == null) {
                ui.say(message)
                WaypointsClient.syncPresetCreateKeybindings()
            } else ui.say(PresetSharingService.errorMessage(error), error = true)
            ui.changed()
        }
    }
}
