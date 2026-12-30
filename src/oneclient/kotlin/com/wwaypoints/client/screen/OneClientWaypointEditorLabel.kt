package com.wwaypoints.client.screen

import com.wwaypoints.client.compat.ClientScreenCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.remember
import androidx.compose.ui.text.style.TextOverflow
import org.polyfrost.compose.minecraft.mc.McItemIcon
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.FieldState
import org.polyfrost.design.ui.components.SelectDefaults
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.DropdownMenu
import org.polyfrost.design.ui.components.fieldFrame
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import org.polyfrost.design.ui.components.TooltipBox
import org.polyfrost.design.ui.components.Icon
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wwaypoints.client.WaypointColors
import com.wwaypoints.client.WaypointIcons
import com.wwaypoints.client.label.compose.IconElement
import com.wwaypoints.client.label.preset.LabelPreset
import net.minecraft.client.Minecraft
import org.polyfrost.design.ui.components.IconButton
import org.polyfrost.design.ui.components.MenuAction
import org.polyfrost.design.ui.components.RangeSlider
import org.polyfrost.design.ui.components.Select
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.contextMenu
import org.polyfrost.design.ui.theme.PolyTheme

// The classic Label column: label switch, color swatches, preset, label editor, fade range,
// icon type and the icon value with its preview.

/** Which picker popup the editor shows over the window. */
internal class EditorPickers {
    /** Open color picker: -1 edits the current color, 0..8 edits that quick swatch. */
    var colorSlot by mutableIntStateOf(NONE)
    var iconPicker by mutableStateOf(false)
    var lastSwatchClick = 0L
    var lastSwatchIndex = -1

    companion object {
        const val NONE = -2
        const val CURRENT = -1
    }
}

/** Shows the hand-off pickers (owned by the pickers port) for the open request. */
@Composable
internal fun EditorPickerPopups(e: OneClientEditorEngine, pickers: EditorPickers) {
    val slot = pickers.colorSlot
    if (slot != EditorPickers.NONE) {
        val folder = WaypointListDetailsStateController.folderEditorActive(e)
        val initial = if (slot >= 0) WaypointColors.presetRgb(folder, slot) and 0xFFFFFF else e.currentColorRgb and 0xFFFFFF
        ColorPickerPopup(initial, folder, { rgb ->
            OneClientEditor.act { WaypointListColorPickerController.applyHexColorIfValid(it, "%06X".format(rgb and 0xFFFFFF)) }
        }, {
            pickers.colorSlot = EditorPickers.NONE
            OneClientEditor.act {
                WaypointListColorPickerController.closeColorPresetEditor(it)
                WaypointListColorPickerController.closeExpandedColorPicker(it)
            }
        })
    }
    if (pickers.iconPicker) {
        // Classic Browse opens the custom image picker for Custom icons and the item picker otherwise.
        if (WaypointListIconDropdownState.currentQuickIconSource(e) == IconElement.Source.CUSTOM) {
            CustomIconPickerPopup(WaypointListIconDropdownState.currentCustomIconPreviewFile(e), { name ->
                pickers.iconPicker = false
                OneClientEditor.act { WaypointListLabelStyleActions.setQuickCustomIconFile(it, name) }
            }, { pickers.iconPicker = false })
        } else {
            IconPickerPopup(WaypointListIconDropdownState.currentBlockIconId(e), { id ->
                pickers.iconPicker = false
                OneClientEditor.act { WaypointListLabelStyleActions.setQuickBlockIconId(it, id) }
            }, { pickers.iconPicker = false })
        }
    }
}

@Composable
internal fun LabelCard(e: OneClientEditorEngine, pickers: EditorPickers, modifier: Modifier) {
    // Engine state is plain Java; re-read it whenever the editor reports a change.
    live { }
    val spacing = PolyTheme.current.spacing
    val tip = lockTip(e)
    EditorCard(modifier, "Label", toggle = {
        val row = e.labelToggleRow
        val on = WaypointListBlockLabelEditActions.isLabelEnabled(e)
        LockTip(tip) {
            org.polyfrost.design.ui.components.Switch(on, { OneClientEditor.act { WaypointListBlockLabelEditActions.toggleLabelEnabled(it) } },
                enabled = e.usable(row), stateLabel = false)
        }
    }) {
        val folderLike = WaypointListDetailsStateController.folderEditorActive(e) || e.commonBulkFieldsEditorActive()
        if (!folderLike && e.shown(e.colorEyedropperButton)) ColorRow(e, pickers, caption = e.shown(e.colorCaptionWidget))
        // Classic two-column block: [Preset | Manage Presets], then [Icon Type | Edit Label].
        val customize = e.labelCustomizeButton
        val editLabel: (@Composable (Modifier) -> Unit)? = if (e.shown(customize)) {
            { modifier ->
                LockTip(tip) {
                    TextButton("Edit Label", "paintbrush", { openLabelEditor(e) }, modifier,
                        enabled = e.usable(customize), fillWidth = true)
                }
            }
        } else {
            null
        }
        val iconRows = e.shown(e.labelIconTypeDropdown)
        if (e.shown(e.labelPresetDropdown)) PresetRow(e, tip)
        if (e.shown(e.labelFadeRangeSlider)) FadeRange(e, tip)
        if (iconRows) {
            IconRows(e, pickers, tip, editLabel)
        } else if (editLabel != null) {
            editLabel(Modifier.fillMaxWidth())
        }
    }
}

/** Classic column weights of the Label card: dropdowns (141 units) and buttons (112 units). */
internal const val LABEL_LEFT_WEIGHT = 141f
internal const val LABEL_RIGHT_WEIGHT = 112f

/** The nine quick swatches, the current color and the full picker; double-click edits a swatch. */
@Composable
internal fun ColorRow(e: OneClientEditorEngine, pickers: EditorPickers, caption: Boolean) {
    // Engine state is plain Java; re-read it whenever the editor reports a change.
    live { }
    val spacing = PolyTheme.current.spacing
    val enabled = e.usable(e.colorEyedropperButton) && !e.isCurrentEditLocked()
    val folder = WaypointListDetailsStateController.folderEditorActive(e)
    val current = e.currentColorRgb and 0xFFFFFF
    // Wide editors (folders, groups, bulk edits) cap the swatches like classic, so they do not
    // grow huge; the current color bar then takes the rest of the row, as the classic large layout does.
    val wide = WaypointListDetailsStateController.wideCollectionEditorActive(e) || folder || e.commonBulkFieldsEditorActive()
    val maxSwatch = classicDp(WaypointListColorPickerController.colorSwatchSize(e))
    Column {
        if (caption) EditorCaption("Waypoint Color")
        LockTip(lockTip(e)) {
            // The row spans the card: nine swatches and the picker share it evenly, then the current color bar.
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val gap = spacing.xs
                val squares = WaypointListScreen.QUICK_COLOR_SWATCH_COUNT + 1
                val even = ((maxWidth - gap * squares) / (squares + INDICATOR_SHARE)).coerceAtLeast(8.dp)
                val size = if (wide) minOf(even, maxSwatch) else even
                ColorRowItems(e, pickers, enabled, e.isCurrentEditLocked(), folder, current, size, gap)
            }
        }
    }
}

/** Share of a swatch's width the current color bar gets when the swatches fill the row. */
private const val INDICATOR_SHARE = 0.45f

@Composable
private fun ColorRowItems(
    e: OneClientEditorEngine, pickers: EditorPickers, enabled: Boolean, locked: Boolean, folder: Boolean, current: Int,
    size: Dp, gap: Dp,
) {
    // A lock (or read-only shared access) greys the colors like classic, not only their clicks.
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(gap)) {
        for (index in 0 until WaypointListScreen.QUICK_COLOR_SWATCH_COUNT) {
            val rgb = WaypointListColorPickerController.quickColorSwatchRgb(e, index) and 0xFFFFFF
            Swatch(rgb, WaypointListColorPickerRenderer.swatchMatches(current, rgb), enabled, locked, Modifier.size(size).contextMenu {
                listOf(
                    MenuAction("Edit swatch", { editSwatch(pickers, index) }, icon = "paintbrush", enabled = enabled),
                    MenuAction("Reset swatch", {
                        OneClientEditor.act {
                            WaypointListColorPickerController.openColorPresetEditor(it, index)
                            WaypointListColorPickerController.resetColorPresetEditSlot(it)
                            WaypointListColorPickerController.closeColorPresetEditor(it)
                            WaypointListColorPickerController.closeExpandedColorPicker(it)
                        }
                    }, icon = "refresh", enabled = enabled && !WaypointColors.presetMatchesDefault(folder, index)),
                )
            }) { clickSwatch(e, pickers, index) }
        }
        PickerButton(enabled, Modifier.size(size)) { pickers.colorSlot = EditorPickers.CURRENT }
        Box(
            Modifier.weight(1f).height(size)
                .background(Color(WaypointListColorPickerRenderer.swatchFillArgb(current, locked)), PolyTheme.current.buttonShape)
                .border(1.dp, PolyTheme.current.borderColor, PolyTheme.current.buttonShape),
        )
    }
}

/** The classic eyedropper square: opens the full color picker for the current color. */
@Composable
private fun PickerButton(enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val theme = PolyTheme.current
    val shape = theme.buttonShape
    // The weight sits on the outer box: TooltipBox would otherwise hide it from the Row.
    Box(modifier) {
        TooltipBox("More colors") {
            Box(
                Modifier.fillMaxWidth().aspectRatio(1f).background(theme.componentBackground, shape).border(1.dp, theme.borderColor, shape)
                    .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier),
                contentAlignment = Alignment.Center,
            ) {
                Icon("paintbrush", "More colors", Modifier.fillMaxSize(0.6f),
                    tint = if (enabled) theme.textColor else theme.textColorSecondary)
            }
        }
    }
}

@Composable
private fun Swatch(rgb: Int, selected: Boolean, enabled: Boolean, locked: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = PolyTheme.current.buttonShape
    Box(
        modifier.aspectRatio(1f)
            .background(Color(WaypointListColorPickerRenderer.swatchFillArgb(rgb, locked)), shape)
            .border(if (selected) 2.dp else 1.dp, if (selected) PolyTheme.accent else PolyTheme.current.borderColor, shape)
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier),
    )
}

/** Click applies the swatch; a second click on the same swatch opens it for editing, like the classic double-click. */
private fun clickSwatch(e: OneClientEditorEngine, pickers: EditorPickers, index: Int) {
    val now = System.currentTimeMillis()
    val double = pickers.lastSwatchIndex == index && now - pickers.lastSwatchClick < 400L
    pickers.lastSwatchClick = now
    pickers.lastSwatchIndex = index
    if (double) {
        editSwatch(pickers, index)
        return
    }
    OneClientEditor.act { WaypointListColorPickerController.chooseQuickColor(it, index) }
}

private fun editSwatch(pickers: EditorPickers, index: Int) {
    OneClientEditor.act { WaypointListColorPickerController.openColorPresetEditor(it, index) }
    pickers.colorSlot = index
}

@Composable
private fun PresetRow(e: OneClientEditorEngine, tip: String?) {
    // Engine state is plain Java; re-read it whenever the editor reports a change.
    live { }
    val spacing = PolyTheme.current.spacing
    val dropdown = e.labelPresetDropdown ?: return
    val multiple = WaypointListStyleEditingController.currentBulkWaypointStyleStatus(e) == "Multiple presets"
    val options: List<LabelPreset?> = WaypointListStyleEditingController.visibleLabelPresetChoices()
    val current = if (multiple) MISSING else WaypointListStyleEditingController.currentSourcePreset(e)
    Column {
        EditorCaption("Preset")
        LockTip(tip) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.m)) {
                Select(
                    current, options, { preset ->
                        if (preset != null) OneClientEditor.act { WaypointListStylistPresetActions.applyPresetToCurrentSelection(it, preset) }
                    },
                    Modifier.weight(LABEL_LEFT_WEIGHT),
                    label = { WaypointListStyleEditingController.labelPresetDropdownText(e, it) },
                    enabled = e.usable(dropdown),
                    placeholder = if (multiple) "Multiple presets" else WaypointListStyleEditingController.labelPresetDropdownText(e, null),
                )
                val manage = e.managePresetsButton
                if (e.shown(manage)) {
                    TextButton("Manage Presets", { openPresets(e) }, Modifier.weight(LABEL_RIGHT_WEIGHT),
                        enabled = e.usable(manage), fillWidth = true)
                }
            }
        }
    }
}

private val MISSING: LabelPreset? = LabelPreset()

@Composable
private fun FadeRange(e: OneClientEditorEngine, tip: String?) {
    // Engine state is plain Java; re-read it whenever the editor reports a change.
    live { }
    val slider = e.labelFadeRangeSlider
    val start = WaypointListBlockLabelEditActions.getCurrentEditLabelFadeStartEffective(e)
        ?: WaypointListBlockLabelEditActions.defaultLabelFadeStartForSelected(e)
    val end = WaypointListBlockLabelEditActions.getCurrentEditLabelFadeEndEffective(e)
        ?: WaypointListBlockLabelEditActions.defaultLabelFadeEndForSelected(e)
    // Lowering a value above 10 must not shrink the track under the pointer halfway through a drag.
    var dragMax by remember { mutableStateOf(0f) }
    val max = maxOf(dragMax, WaypointListBlockLabelEditActions.fadeSliderMax(start, end))
    LockTip(tip) {
        Column(Modifier.contextMenu {
            listOf(MenuAction("Reset to default", {
                OneClientEditor.act { WaypointListBlockLabelEditActions.setCurrentEditLabelFadeRange(it, null, null) }
            }, icon = "refresh", enabled = e.usable(slider)))
        }) {
            EditorCaption(WaypointListBlockLabelEditActions.labelFadeRangeLabel(e).string)
            RangeSlider(
                start, end, { s, t ->
                    dragMax = max
                    OneClientEditor.dragStep { WaypointListBlockLabelEditActions.setCurrentEditLabelFadeRange(it, s, t) }
                },
                Modifier.fillMaxWidth(), range = 0f..max, step = 0.1f, enabled = e.usable(slider),
                valueText = { "%.1f".format(it) },
                // Stores the drag's single undo entry and refreshes the panel once the drag ends.
                onValueChangeFinished = {
                    dragMax = 0f
                    OneClientEditor.act { }
                },
            )
        }
    }
}

/** Icon Type, then the block / image / initial value with its preview, at the bottom of the card. */
@Composable
private fun IconRows(e: OneClientEditorEngine, pickers: EditorPickers, tip: String?, editLabel: (@Composable (Modifier) -> Unit)?) {
    // Engine state is plain Java; re-read it whenever the editor reports a change.
    live { }
    val spacing = PolyTheme.current.spacing
    val typeDropdown = e.labelIconTypeDropdown ?: return
    val multipleTypes = WaypointListIconDropdownState.bulkHasMultipleIconTypes(e)
    val source = WaypointListIconDropdownState.currentQuickIconSource(e)
    val sources = listOf(IconElement.Source.BLOCK, IconElement.Source.FIRST_LETTER, IconElement.Source.CUSTOM)
    val block = e.shown(e.blockIconDropdown)
    val custom = e.shown(e.customIconDropdown)
    val initial = e.shown(e.initialIconPreviewAnchor)
    Column(verticalArrangement = Arrangement.spacedBy(spacing.m)) {
        Column {
            EditorCaption("Icon Type")
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.m)) {
                Box(Modifier.weight(LABEL_LEFT_WEIGHT)) {
                    LockTip(tip) {
                        Select(
                            if (multipleTypes) null else source, sources,
                            { picked -> if (picked != null) OneClientEditor.act { WaypointListLabelStyleActions.setQuickIconSource(it, picked) } },
                            Modifier.fillMaxWidth(), label = ::sourceLabel, enabled = e.usable(typeDropdown), placeholder = "Multiple",
                        )
                    }
                }
                Box(Modifier.weight(LABEL_RIGHT_WEIGHT)) { editLabel?.invoke(Modifier.fillMaxWidth()) }
            }
        }
        if (block || custom || initial) {
            Column {
                EditorCaption(iconCaption(e, multipleTypes, source, initial))
                LockTip(tip) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.m)) {
                        EditorIconPreview(e, block, custom)
                        when {
                            block -> BlockSelect(e, Modifier.weight(1f))
                            custom -> CustomSelect(e, Modifier.weight(1f))
                            else -> Box(Modifier.weight(1f))
                        }
                        val browse = e.labelIconValueButton
                        if (e.shown(browse)) TextButton("Browse", { browseIcon(e, pickers) }, enabled = e.usable(browse))
                    }
                }
            }
        }
    }
}

private fun sourceLabel(source: IconElement.Source?): String = when (source) {
    IconElement.Source.BLOCK -> "Block"
    IconElement.Source.CUSTOM -> "Custom"
    else -> "Initial"
}

private fun iconCaption(e: OneClientEditorEngine, multipleTypes: Boolean, source: IconElement.Source, initial: Boolean): String {
    if (multipleTypes || (e.isBulkEditActive() && initial)) return "Preview"
    return when (source) {
        IconElement.Source.CUSTOM -> "Image"
        IconElement.Source.FIRST_LETTER -> "Initial Preview"
        else -> "Block"
    }
}

/**
 * The classic Block dropdown: the field shows only the name (`showHeaderIcon(false)`), every menu row
 * shows its block icon. design-ui's [Select] has no per-row content, so this pairs a [fieldFrame]
 * field with a [DropdownMenu] whose [MenuAction] rows carry the item in their leading slot.
 * Classic names the default entry "Default Block" in the list but shows the block it resolves to in
 * the field (`UiDropdown.isRenderingHeader`).
 */
@Composable
private fun BlockSelect(e: OneClientEditorEngine, modifier: Modifier) {
    // The value lives in the Java engine (Browse also changes it): re-read it on every editor change.
    live { }
    val theme = PolyTheme.current
    val enabled = e.usable(e.blockIconDropdown)
    val current = WaypointListIconDropdownState.currentBlockIconDropdownValue(e)
    val values = WaypointListIconDropdownState.pinnedBlockIconValues(e)
    val header = if (current == WaypointListScreen.DEFAULT_BLOCK_DROPDOWN_ID) {
        WaypointIcons.displayName(WaypointListIconDropdownState.currentDefaultBlockPreviewIconId(e))
    } else {
        WaypointListIconDropdownState.blockIconDropdownLabel(e, current)
    }
    var open by remember { mutableStateOf(false) }
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val focused by source.collectIsFocusedAsState()
    Box(modifier) {
        Row(
            Modifier.fillMaxWidth().height(ControlSize.Regular.height)
                .fieldFrame(FieldState.of(hovered && enabled, open || focused, false))
                .onKeyEvent {
                    val opens = it.key == Key.Enter || it.key == Key.NumPadEnter || it.key == Key.Spacebar || it.key == Key.DirectionDown
                    if (enabled && !open && opens && it.type == KeyEventType.KeyDown) { open = true; true } else false
                }
                .focusable(enabled, source)
                .hoverable(source, enabled)
                .clickable(source, null, enabled) { open = !open }
                .padding(horizontal = SelectDefaults.horizontalPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SelectDefaults.leadingLabelSpacing),
        ) {
            // Select's value colours: muted when disabled, full when hovered or open, secondary at rest.
            val color = when {
                !enabled -> theme.mutedText
                hovered || open -> theme.textColor
                else -> theme.textColorSecondary
            }
            Text(header, Modifier.weight(1f), color = color, style = PolyTheme.typography.body, maxLines = 1, overflow = TextOverflow.Ellipsis, legacyFormatting = false)
            Icon("down", null, Modifier.size(14.dp), tint = color)
        }
        DropdownMenu(
            open, { open = false },
            values.map { id ->
                MenuAction(
                    WaypointListIconDropdownState.blockIconDropdownLabel(e, id), {
                        open = false
                        OneClientEditor.act { WaypointListLabelStyleActions.setQuickBlockIconId(it, id) }
                    },
                    checked = id == current,
                    leading = {
                        McItemIcon(WaypointIcons.stack(WaypointListIconDropdownState.resolveBlockDropdownIconId(e, id)), Modifier.size(16.dp))
                    },
                )
            },
            matchAnchorWidth = true,
        )
    }
}

@Composable
private fun CustomSelect(e: OneClientEditorEngine, modifier: Modifier) {
    val values = WaypointListIconDropdownState.pinnedCustomIconValues(e)
    Select(
        WaypointListIconDropdownState.currentCustomIconDropdownValue(e), values,
        { name -> OneClientEditor.act { WaypointListLabelStyleActions.setQuickCustomIconFile(it, name) } },
        modifier, label = { WaypointListIconDropdownState.customIconDropdownLabel(it) }, enabled = e.usable(e.customIconDropdown),
    )
}

/** Browse: snapshot the waypoint's style like the classic picker does, then open the shared icon picker. */
private fun browseIcon(e: OneClientEditorEngine, pickers: EditorPickers) {
    if (e.selected != null || e.isBulkEditActive()) {
        OneClientEditor.act {
            val waypoint = WaypointListLabelStyleActions.ensureWaypointCustomStyleSnapshot(it)
            WaypointListLabelStyleActions.ensureWaypointCustomIconElement(it, waypoint)
        }
    }
    pickers.iconPicker = true
}

/** Edit Label: the native Label Stylist when available, otherwise the classic stylist exactly as the classic panel opens it. */
private fun openLabelEditor(e: OneClientEditorEngine) {
    val single = e.selected != null && !e.isBulkEditActive()
    if (single) {
        OneClientEditor.act {
            WaypointListLabelStyleActions.ensureWaypointCustomStyleSnapshot(it)
            WaypointListLabelStyleActions.saveWaypointCustomStyleChange(it)
        }
        if (openNativeLabelStylist(ClientScreenCompat.screen(Minecraft.getInstance()), e.selected?.id)) return
    }
    OneClientEditor.act { WaypointListLabelStyleActions.openWaypointLabelCustomize(it) }
}

/** Manage Presets: the native Preset Library when available, otherwise the classic one. */
private fun openPresets(e: OneClientEditorEngine) {
    if (openNativePresetLibrary(ClientScreenCompat.screen(Minecraft.getInstance()), e.selected?.id)) return
    OneClientEditor.act { WaypointListStyleEditingController.openPresetLibrary(it) }
}
