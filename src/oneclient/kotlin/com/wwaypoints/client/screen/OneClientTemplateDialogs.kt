package com.wwaypoints.client.screen

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wwaypoints.client.Waypoint
import com.wwaypoints.client.WaypointTemplates
import com.wwaypoints.client.label.preset.LabelPreset
import com.wwaypoints.client.label.preset.LabelPresetStore
import net.minecraft.client.gui.screens.Screen
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.DialogTitle
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.ModalDialog
import org.polyfrost.design.ui.components.Select
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.TextField
import org.polyfrost.design.ui.theme.PolyTheme

// The template import dialog, the "Group preset" settings window and the create/rename name
// windows (classic `ImportDropModalUi`, `TemplateGroupSettingsScreen`, `TemplateCreateScreen`
// and `TemplateRenameScreen`). Each performs the classic screen's callbacks.

/** The classic import drop zone: drop a .wtemplate anywhere, or browse for one. */
@Composable
internal fun TemplateImportDialog(ui: TemplateEditorUi) {
    val theme = PolyTheme.current
    val spacing = theme.spacing
    val close = { ui.importOpen = false }
    ModalDialog(
        onDismiss = close,
        width = units(390),
        title = { DialogTitle("Import Template") },
        buttons = { TextButton("Cancel", close) },
        scrollBody = false,
    ) {
        Column(
            Modifier.fillMaxWidth().height(170.dp).border(1.dp, theme.borderColor, theme.shapes.medium).padding(spacing.l),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.m, Alignment.CenterVertically),
        ) {
            Icon("down", null, Modifier.size(34.dp), tint = theme.textColor)
            Text("Drag and drop your .wtemplate file here", color = theme.textColor, textAlign = TextAlign.Center)
            Text("or click the button below to browse", color = theme.mutedText, style = PolyTheme.typography.small, textAlign = TextAlign.Center)
            TextButton("Browse File", ui::browseImport, style = ControlStyle.Primary)
        }
        if (ui.status.isNotEmpty()) {
            Text(ui.status, color = statusColor(ui.statusTone), style = PolyTheme.typography.small, maxLines = 2, overflow = TextOverflow.Ellipsis, legacyFormatting = false)
        }
    }
}

/** `TemplateGroupSettingsScreen`: picks the template group's label preset, saved on Save. */
internal class OneClientTemplateGroupSettingsWindow(
    previous: Screen?,
    private val templateName: String?,
    private val onClose: Runnable?,
) : OneClientWindowScreen("Group preset", previous) {
    private val draft: WaypointTemplates.Group? =
        WaypointTemplates.getByName(templateName)?.group?.let { TemplateGroupAppearance.copy(it).also { g -> g.collapsed = true } }

    override fun classicSize(layoutWidth: Int, layoutHeight: Int): Pair<Int, Int> = templateGroupSettingsUnits()

    @Composable
    override fun ColumnScope.Body() {
        val theme = PolyTheme.current
        val spacing = theme.spacing
        val group = draft
        if (group == null) {
            LaunchedEffect(Unit) { dismiss() }
            return
        }
        val choices = remember { presetChoices(group) }
        var selected by remember { mutableStateOf(LabelPresetStore.findById(group.sourcePresetId) ?: LabelPresetStore.defaultPreset()) }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.l)) {
            Column(Modifier.weight(1f)) {
                Text("Label Preset", color = theme.textColor)
                Muted("Applied to the template group label.")
            }
            Select(
                selected, choices, { preset ->
                    selected = preset
                    val id = preset?.id
                    if (!id.isNullOrBlank()) {
                        group.sourcePresetId = id
                        group.labelType = Waypoint.LabelType.STYLIST
                        group.displayMode = Waypoint.DisplayMode.BOTH
                    }
                },
                Modifier.width(200.dp),
                label = { it?.name?.takeIf { n -> n.isNotBlank() } ?: "Preset" },
            )
        }
        Box(Modifier.weight(1f))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.m, Alignment.End)) {
            TextButton("Cancel", ::dismiss)
            TextButton("Save", { save(group) }, style = ControlStyle.Primary)
        }
    }

    /** The classic preset list: visible presets (or all), with the current one first when hidden. */
    private fun presetChoices(group: WaypointTemplates.Group): List<LabelPreset?> {
        var presets: List<LabelPreset?> = LabelPresetStore.visiblePresets()
        if (presets.isEmpty()) presets = LabelPresetStore.myPresets()
        val current = LabelPresetStore.findById(group.sourcePresetId) ?: LabelPresetStore.defaultPreset()
        if (current != null && presets.none { it != null && current.id != null && current.id == it.id }) presets = listOf(current) + presets
        return presets
    }

    /** `saveAndClose`: normalizes the draft exactly as the classic screen does, then saves it. */
    private fun save(group: WaypointTemplates.Group) {
        if (group.iconId.isNullOrBlank()) group.iconId = "minecraft:grass_block"
        if (group.sourcePresetId.isNullOrBlank() || LabelPresetStore.findById(group.sourcePresetId) == null) {
            group.sourcePresetId = LabelPresetStore.defaultPreset()?.id ?: ""
        }
        group.collapsed = true
        group.labelType = Waypoint.LabelType.STYLIST
        group.displayMode = Waypoint.DisplayMode.BOTH
        group.collapsedIconId = group.iconId
        WaypointTemplates.updateGroupSettings(templateName, TemplateGroupAppearance.copy(group))
        onClose?.run()
        OneClientPages.changed()
        dismiss()
    }
}

internal enum class TemplateNameDialog(val title: String, val label: String, val confirm: String, val classicHeight: Int) {
    CREATE("Create Template", "Template name", "Save", 160),
    RENAME("Rename Template", "Name", "OK", 140),
}

/**
 * `TemplateCreateScreen` / `TemplateRenameScreen`: one name field; Save/OK or Enter passes the
 * trimmed, non-blank name to the classic callback and closes, Cancel or Escape just closes.
 */
internal class OneClientTemplateNameWindow(
    previous: Screen?,
    private val kind: TemplateNameDialog,
    private val initial: String,
    private val onSubmit: java.util.function.Consumer<String>?,
) : OneClientWindowScreen(kind.title, previous) {
    override val showHeader: Boolean get() = false

    override fun classicSize(layoutWidth: Int, layoutHeight: Int): Pair<Int, Int> = templateModalUnits(360, kind.classicHeight, 140)

    @Composable
    override fun ColumnScope.Body() {
        val spacing = PolyTheme.current.spacing
        var value by remember { mutableStateOf(initial.take(32)) }
        val focus = remember { FocusRequester() }
        LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
        val submit = {
            val name = value.trim()
            if (name.isNotEmpty()) onSubmit?.accept(name)
            OneClientPages.changed()
            dismiss()
        }
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(spacing.s)) {
            Text(kind.title, Modifier.fillMaxWidth(), color = PolyTheme.current.textColor, style = PolyTheme.typography.title, textAlign = TextAlign.Center)
            Muted(kind.label)
            // A classic EditBox keeps its default 32-character limit.
            TextField(value, { value = it }, Modifier.fillMaxWidth(), size = ControlSize.Compact, maxLength = 32, focusRequester = focus, onSubmit = { submit() })
            Box(Modifier.weight(1f))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.s, Alignment.CenterHorizontally)) {
                TextButton("Cancel", ::dismiss, Modifier.width(88.dp), size = ControlSize.Compact)
                TextButton(kind.confirm, { submit() }, Modifier.width(88.dp), style = ControlStyle.Primary, size = ControlSize.Compact)
            }
        }
    }
}
