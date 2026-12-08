package com.wwaypoints.client.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import com.wwaypoints.WaypointsClient
import com.wwaypoints.client.LabelPresetColorService
import com.wwaypoints.client.label.preset.BuiltInPresets
import com.wwaypoints.client.label.preset.LabelPreset
import com.wwaypoints.client.label.preset.LabelPresetStore
import org.polyfrost.design.ui.components.Card
import org.polyfrost.design.ui.components.CardBorder
import org.polyfrost.design.ui.components.ConfirmDialog
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.DialogTitle
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.ModalDialog
import org.polyfrost.design.ui.components.Placement
import org.polyfrost.design.ui.components.Select
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.TextField
import org.polyfrost.design.ui.components.cardSurface
import org.polyfrost.design.ui.theme.PolyTheme

// Dialogs of the OneClient Preset Library: Create From, copy name, delete (with remap) and the
// block-properties and send flows. Every action calls the same Java services as the classic screen.

@Composable
internal fun PresetLibraryDialogs(ui: PresetLibraryUi) {
    if (ui.creating) CreateFromDialog(ui)
    ui.duplicating?.let { DuplicateDialog(ui, it) }
    ui.deleting?.let { DeleteDialog(ui, it) }
    ui.blockProperties?.let { id ->
        ModalDialog(
            onDismiss = { ui.blockEdits.finish(); ui.blockProperties = null },
            width = units(460),
            title = { DialogTitle("Block Properties") },
            buttons = {
                val model = remember(id) { PresetBlockModel(id, ui.blockEdits) }
                PresetApplyToAll(model)
                Box(Modifier.weight(1f))
                TextButton("Done", { ui.blockEdits.finish(); ui.blockProperties = null }, style = ControlStyle.Primary)
            },
        ) {
            BlockPropertiesRows(remember(id) { PresetBlockModel(id, ui.blockEdits) })
        }
    }
    ui.confirmingDelete?.let { preset ->
        val name = preset.name?.takeIf { it.isNotBlank() } ?: "Preset"
        ConfirmDialog(
            "Delete Preset",
            "You have modified this preset.\nAre you sure you want to delete $name?",
            "Delete Preset",
            {
                ui.confirmingDelete = null
                PresetDeletionService.applyDeletion(preset, null)
                ui.changed()
            },
            { ui.confirmingDelete = null },
            danger = true,
            icon = "trash",
        )
    }
    ui.sending?.let { preset ->
        ModalDialog(
            onDismiss = { ui.sending = null },
            width = units(420),
            title = { DialogTitle("Send preset") },
            scrollBody = true,
        ) {
            PresetSendBody(preset) { ui.sending = null }
        }
    }
}

/** The classic delete flow: silent when nothing is lost, confirm when modified, remap when in use. */
internal fun openDeleteConfirmation(ui: PresetLibraryUi, preset: LabelPreset) {
    val replacements = PresetDeletionService.replacementPresetsFor(preset)
    val counts = PresetDeletionService.countAffectedWaypoints(preset)
    val hasSavedReferences = counts != null && counts.total() > 0
    val modified = !PresetDeletionService.presetMatchesOrigin(preset)
    if (!hasSavedReferences && !modified) {
        PresetDeletionService.applyDeletion(preset, null)
        ui.changed()
        return
    }
    if (hasSavedReferences && replacements.isEmpty()) {
        WaypointsClient.toast("At least one other label preset is required.")
        return
    }
    if (hasSavedReferences) {
        ui.deleting = preset
        return
    }
    // An in-window dialog (not the global Confirm host) so game-drawn previews stay below it.
    ui.confirmingDelete = preset
}

@Composable
private fun DeleteDialog(ui: PresetLibraryUi, preset: LabelPreset) {
    val theme = PolyTheme.current
    val spacing = theme.spacing
    val replacements = remember(preset) { PresetDeletionService.replacementPresetsFor(preset) }
    val counts = remember(preset) { PresetDeletionService.countAffectedWaypoints(preset) }
    var replacement by remember(preset) { mutableStateOf(replacements.firstOrNull()) }
    val name = preset.name?.takeIf { it.isNotBlank() } ?: "Preset"
    val dismiss = { ui.deleting = null }
    ModalDialog(
        onDismiss = dismiss,
        width = units(356),
        title = { DialogTitle("Delete Preset") },
        buttons = {
            TextButton("Cancel", dismiss)
            TextButton(
                "Delete Preset", {
                    val chosen = replacement
                    if (chosen != null || counts.total() <= 0) {
                        ui.deleting = null
                        PresetDeletionService.applyDeletion(preset, chosen)
                        ui.changed()
                    }
                },
                style = ControlStyle.DangerFilled, enabled = counts.total() <= 0 || replacement != null,
                leading = { Icon("trash", null, Modifier.size(16.dp)) },
            )
        },
    ) {
        Text("Are you sure you want to delete $name?", legacyFormatting = false)
        Column(
            Modifier.fillMaxWidth().cardSurface(hoverGlow = false, border = CardBorder.Solid).padding(spacing.l),
            verticalArrangement = Arrangement.spacedBy(spacing.m),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.m)) {
                Icon("hud", null, Modifier.size(16.dp), tint = theme.textColor)
                Text("This world: ${waypointCount(counts.currentWorld())}", color = theme.textColorSecondary)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.m)) {
                Icon("folder", null, Modifier.size(16.dp), tint = theme.textColor)
                Text("Other saves: ${waypointCount(counts.otherWorlds())}", color = theme.textColorSecondary)
            }
        }
        Text("Remap these waypoints to:", color = theme.textColorSecondary)
        Select(
            replacement, replacements, { replacement = it }, Modifier.fillMaxWidth(),
            label = { LabelPresetStore.displayName(it) }, enabled = replacements.isNotEmpty(),
            // Opens upward: the game-drawn preview below would otherwise paint over the open list.
            placement = Placement.AboveStart,
        )
        replacement?.let { PresetPreviewBox(it, Modifier.fillMaxWidth().height(units(46))) }
    }
}

private fun waypointCount(count: Int) = "$count waypoint" + if (count == 1) "" else "s"

@Composable
private fun CharacterCount(value: String) {
    Text("${value.length}/32", color = PolyTheme.current.mutedText, style = PolyTheme.typography.small)
}

@Composable
private fun DuplicateDialog(ui: PresetLibraryUi, source: LabelPreset) {
    val theme = PolyTheme.current
    var name by remember(source) { mutableStateOf(LabelPresetStore.suggestedCopyName(source)) }
    var error by remember(source) { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(source) { runCatching { focus.requestFocus() } }
    val copy = {
        val id = source.id
        val normalized = LabelPresetStore.normalizePresetName(name)
        if (id == null) Unit
        else if (!LabelPresetStore.isValidPresetName(normalized)) error = "Name is required."
        else {
            val created = LabelPresetStore.duplicatePreset(id, normalized)
            if (created?.id == null) error = "Preset could not be copied."
            else {
                ui.duplicating = null
                ui.say("Copied " + LabelPresetStore.displayName(created))
                ui.notifyParent()
                ui.changed()
            }
        }
    }
    ModalDialog(
        onDismiss = { ui.duplicating = null },
        width = units(360),
        title = { DialogTitle("Name Copied Preset") },
        buttons = {
            TextButton("Cancel", { ui.duplicating = null })
            TextButton("Copy", copy, style = ControlStyle.Primary)
        },
    ) {
        Text("Choose a name for the copied preset.", color = theme.mutedText)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(theme.spacing.m)) {
            TextField(
                name, { name = it; error = "" }, Modifier.weight(1f),
                placeholder = "Preset name", label = "Preset name", invalid = error.isNotEmpty(), maxLength = 32,
                focusRequester = focus, onSubmit = copy,
            )
            CharacterCount(name)
        }
        if (error.isNotEmpty()) Text(error, color = theme.error, style = PolyTheme.typography.small)
    }
}

@Composable
private fun CreateFromDialog(ui: PresetLibraryUi) {
    val theme = PolyTheme.current
    val spacing = theme.spacing
    val defs = remember { BuiltInPresets.all() }
    var selected by remember { mutableStateOf(defs.firstOrNull()) }
    var name by remember { mutableStateOf(selected?.let { LabelPresetStore.suggestedNameForBuiltIn(it.builtInId()) } ?: "") }
    var userModified by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val create = {
        val normalized = LabelPresetStore.normalizePresetName(name)
        val definition = selected
        if (!LabelPresetStore.isValidPresetName(normalized)) error = "Name is required."
        else if (definition == null) error = "Choose a starting preset."
        else {
            val created = LabelPresetStore.createFromBuiltIn(definition.builtInId(), normalized)
            if (created?.id == null) error = "Preset could not be created."
            else {
                ui.creating = false
                ui.say("Created " + LabelPresetStore.displayName(created))
                ui.notifyParent()
                ui.changed()
            }
        }
    }
    ModalDialog(
        onDismiss = { ui.creating = false },
        width = units(620),
        title = { DialogTitle("Create From") },
        buttons = {
            TextButton("Cancel", { ui.creating = false })
            TextButton("Create", create, style = ControlStyle.Primary, enabled = selected != null)
        },
    ) {
        Text("Choose a built-in preset to use as a starting point.", color = theme.mutedText)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.m)) {
            TextField(
                name, { name = it; userModified = true; error = "" }, Modifier.weight(1f),
                placeholder = "Preset name", label = "Preset name", invalid = error.isNotEmpty(), maxLength = 32,
                focusRequester = focus, onSubmit = create,
            )
            CharacterCount(name)
        }
        if (error.isNotEmpty()) Text(error, color = theme.error, style = PolyTheme.typography.small)
        // Classic cards share the row evenly (104 to 132 units wide, 12 apart) and are 110 tall.
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(units(12), Alignment.CenterHorizontally)) {
            for (definition in defs) {
                val isSelected = selected?.builtInId() == definition.builtInId()
                Card(
                    Modifier.weight(1f).widthIn(max = units(132)).height(units(110)),
                    onClick = {
                        selected = definition
                        if (!userModified) name = LabelPresetStore.suggestedNameForBuiltIn(definition.builtInId())
                        error = ""
                    },
                    label = definition.displayName(), selected = isSelected, hoverGlow = false, border = CardBorder.Solid,
                ) {
                    Column(Modifier.padding(spacing.s), verticalArrangement = Arrangement.spacedBy(spacing.xs), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.fillMaxWidth().weight(1f)) {
                            val composition = remember(definition) { definition.factory().get() }
                            val globals = remember(definition) { definition.globalsFactory().get() }
                            PresetCardPreview(composition, globals, Modifier.fillMaxSize())
                        }
                        Text(
                            definition.displayName(),
                            color = if (isSelected) theme.textColor else theme.textColorSecondary,
                            maxLines = 1, legacyFormatting = false,
                        )
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().cardSurface(hoverGlow = false, border = CardBorder.Solid).padding(spacing.l),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.l),
        ) {
            Icon("info", null, Modifier.size(16.dp), tint = theme.textColor)
            Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                Text(selected?.displayName() ?: "Select a preset", legacyFormatting = false)
                Text(descriptionFor(selected), color = theme.mutedText, style = PolyTheme.typography.small)
            }
        }
    }
}

@Composable
private fun PresetCardPreview(
    composition: com.wwaypoints.client.label.compose.LabelComposition?,
    globals: com.wwaypoints.client.label.preset.LabelGlobals?,
    modifier: Modifier,
) {
    Box(modifier, contentAlignment = Alignment.Center) {
        GameLabelPreview(composition, globals, null, Modifier.fillMaxSize(), 50f)
    }
}

private fun descriptionFor(def: BuiltInPresets.Definition?): String {
    if (def == null) return "Choose a built-in preset to continue."
    return when (def.builtInId()) {
        "builtin.icon" -> "Displays an icon above the distance label."
        "builtin.text" -> "Displays waypoint text above the distance label."
        "builtin.icon_colored" -> "Displays a colored icon above the distance label."
        "builtin.text_colored" -> "Displays colored waypoint text above the distance label."
        "builtin.simple" -> "Displays a compact simple marker style."
        else -> "Uses this built-in preset as a starting point."
    }
}
