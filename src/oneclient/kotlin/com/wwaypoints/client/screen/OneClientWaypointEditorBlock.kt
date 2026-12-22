package com.wwaypoints.client.screen

import com.wwaypoints.client.compat.InputCompat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.mojang.blaze3d.platform.InputConstants
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.NumberField
import org.polyfrost.design.ui.components.Slider
import org.polyfrost.design.ui.components.Switch
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TooltipBox
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.oneconfig.api.ui.v1.components.KeybindField
import org.polyfrost.oneconfig.api.ui.v1.keybind.OneConfigKeybind
import org.lwjgl.glfw.GLFW

// The classic Block Display column and the full-width Advanced card.

@Composable
internal fun BlockCard(e: OneClientEditorEngine, modifier: Modifier) {
    // Engine state is plain Java; re-read it whenever the editor reports a change.
    live { }
    val tip = lockTip(e)
    EditorCard(modifier, "Block Display", toggle = {
        LockTip(tip) {
            Switch(
                WaypointListBlockLabelEditActions.isBlockEnabled(e),
                { OneClientEditor.act { WaypointListBlockLabelEditActions.toggleBlockEnabled(it) } },
                enabled = e.usable(e.blockToggleRow), stateLabel = false,
            )
        }
    }) {
        val walls = e.throughWallsRow
        if (e.shown(walls)) {
            EditorToggle(
                "Render Through Walls", WaypointListBlockLabelEditActions.getCurrentEditRenderThroughWallsEffective(e),
                e.usable(walls), Modifier.fillMaxWidth(), tooltip = tip, switchAtEnd = true,
            ) { OneClientEditor.act { WaypointListBlockLabelEditActions.toggleRenderThroughBlocks(it) } }
            val enabled = WaypointListBlockOpacityController.blockOpacityControlsEnabled(e)
            OpacityRow("Fill Opacity", WaypointListBlockOpacityController.getFillOpacityHeaderPercent(e), enabled, tip) { value, save ->
                opacityEdit(save) { WaypointListBlockOpacityController.setFillOpacityHeaderPercent(it, value, save) }
            }
            OpacityRow("Outline Opacity", WaypointListBlockOpacityController.getOutlineOpacityHeaderPercent(e), enabled, tip) { value, save ->
                opacityEdit(save) { WaypointListBlockOpacityController.setOutlineOpacityHeaderPercent(it, value, save) }
            }
        }
    }
}

/** Drag steps go through [OneClientEditor.dragStep]; the final, saving step is a full action. */
private fun opacityEdit(save: Boolean, action: (OneClientEditorEngine) -> Unit) {
    if (save) OneClientEditor.act(action) else OneClientEditor.dragStep(action)
}

/** A 0-100% opacity slider with its percent field, saving when a drag or edit ends like the classic header. */
@Composable
private fun OpacityRow(label: String, percent: Int, enabled: Boolean, tip: String?, onChange: (Int, Boolean) -> Unit) {
    val spacing = PolyTheme.current.spacing
    var dragging by remember { mutableStateOf<Int?>(null) }
    LockTip(tip) {
        Column {
            EditorCaption(label)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.m)) {
                Slider(
                    (dragging ?: percent).toFloat(), {
                        val value = it.toInt().coerceIn(0, 100)
                        dragging = value
                        onChange(value, false)
                    }, Modifier.weight(1f), range = 0f..100f, step = 1f, enabled = enabled,
                    onValueChangeFinished = {
                        dragging?.let { onChange(it, true) }
                        dragging = null
                    },
                )
                NumberField(
                    percent.toFloat(), { onChange(it.toInt().coerceIn(0, 100), true) },
                    range = 0f..100f, unit = "%", enabled = enabled, width = 72.dp,
                )
            }
        }
    }
}

/** Whether any Advanced row applies to the current selection. */
internal fun advancedCardShown(e: OneClientEditorEngine): Boolean =
    e.shown(e.openClumpToggleButton) || e.shown(e.groupCollapseDistanceSlider) || e.shown(e.folderKeybindRow) || e.shown(e.lockedToggleRow)

/** Clump Edits, Collapse Distance, the folder shortcut and Locked, in the classic order. */
@Composable
internal fun AdvancedCard(e: OneClientEditorEngine, modifier: Modifier = Modifier) {
    // Engine state is plain Java; re-read it whenever the editor reports a change.
    live { }
    val clump = e.shown(e.openClumpToggleButton)
    val collapse = e.shown(e.groupCollapseDistanceSlider)
    val keybind = e.shown(e.folderKeybindRow)
    val locked = e.shown(e.lockedToggleRow)
    if (!advancedCardShown(e)) return
    val tip = lockTip(e)
    EditorCard(modifier, title = "Advanced") {
        if (clump) {
            EditorToggle(
                "Clump Edits", WaypointListSpecialPropertyActions.isCurrentClumpOpen(e), e.usable(e.openClumpToggleButton),
                Modifier.fillMaxWidth(), icon = "dots-grid", tooltip = tip, switchAtEnd = true,
            ) { OneClientEditor.act { WaypointListSpecialPropertyActions.toggleOpenClump(it) } }
        }
        // Classic puts Collapse Distance and Locked side by side in the group editor.
        if (collapse && locked) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(PolyTheme.current.spacing.l)) {
                CollapseDistance(e, tip, Modifier.weight(1f))
                LockedToggle(e, Modifier.weight(1f))
            }
        } else if (collapse) {
            CollapseDistance(e, tip, Modifier.fillMaxWidth())
        }
        if (keybind) FolderShortcut(e)
        if (locked && !collapse) LockedToggle(e, Modifier.fillMaxWidth())
    }
}

@Composable
private fun LockedToggle(e: OneClientEditorEngine, modifier: Modifier) {
    // Its parameters never change when the lock does, so without its own subscription Compose
    // skips it and the switch keeps showing the state from when the panel was built.
    live { }
    val on = e.isCurrentLockEnabled()
    EditorToggle("Locked", on, e.usable(e.lockedToggleRow), modifier, icon = if (on) "lock" else "unlock", switchAtEnd = true) {
        OneClientEditor.act { it.toggleCurrentLock() }
    }
}

@Composable
private fun CollapseDistance(e: OneClientEditorEngine, tip: String?, modifier: Modifier) {
    // Engine state is plain Java; re-read it whenever the editor reports a change.
    live { }
    val theme = PolyTheme.current
    val value = WaypointListSpecialPropertyActions.getSelectedGroupCollapseDistance(e)
    var dragging by remember { mutableStateOf<Float?>(null) }
    val shown = dragging ?: value
    val enabled = e.usable(e.groupCollapseDistanceSlider)
    // Classic row: icon and "Collapse Distance" on the left, the slider with its value above it on the right.
    // Like the classic slider it hints at, and opens, the right-click "Set Value" prompt. It opens
    // when the right button is released: opening a screen while Compose is still delivering the
    // press replays that press when the window returns, which reopened the prompt after OK/Cancel.
    val setValue = Modifier.pointerInput(enabled) {
        if (!enabled) return@pointerInput
        awaitPointerEventScope {
            var armed = false
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                when (event.type) {
                    PointerEventType.Press -> armed = event.buttons.isSecondaryPressed
                    PointerEventType.Exit -> armed = false
                    PointerEventType.Release -> if (armed && !event.buttons.isSecondaryPressed) {
                        armed = false
                        OneClientEditor.act { engine -> engine.groupCollapseDistanceSlider?.openNumericInput { apply -> OneClientEditor.act { apply.run() } } }
                    }
                }
            }
        }
    }
    LockTip(tip ?: UiSliderTooltip.hintText(), modifier) { Row(Modifier.fillMaxWidth().then(setValue), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(theme.spacing.s)) {
        Icon("group", null, Modifier.size(16.dp), tint = theme.textColorSecondary)
        Text(
            "Collapse Distance", style = PolyTheme.typography.bodyMedium, maxLines = 1,
            color = if (enabled) theme.textColor else theme.textColorSecondary,
        )
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            EditorCaption(WaypointListSpecialPropertyActions.groupCollapseDistanceLabel(e, shown).string)
            Slider(
                shown, { dragging = it }, Modifier.fillMaxWidth(), range = 8f..128f, step = 1f,
                enabled = enabled,
                onValueChangeFinished = {
                    dragging?.let { picked -> OneClientEditor.act { WaypointListSpecialPropertyActions.setSelectedGroupCollapseDistance(it, picked) } }
                    dragging = null
                },
            )
        }
    } }
}

/**
 * The folder navigation shortcut. Each recorded key goes through the classic capture
 * controller, so the same keyboard-only rule, clearing keys and feedback apply.
 */
@Composable
internal fun FolderShortcut(e: OneClientEditorEngine) {
    // Engine state is plain Java; re-read it whenever the editor reports a change.
    live { }
    val spacing = PolyTheme.current.spacing
    val name = e.selected?.folderNavigationKeybind
    val key = name?.takeIf { it.isNotBlank() }?.let { runCatching { InputConstants.getKey(it) }.getOrNull() }
    val bind = key?.takeIf { it != InputConstants.UNKNOWN && it.type == InputConstants.Type.KEYSYM }
        ?.let { OneConfigKeybind(intArrayOf(it.value), null, 0, 0L) { false } }
    TooltipBox(FOLDER_KEYBIND_TOOLTIP) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.m)) {
            Text("Keybind", Modifier.weight(1f), style = PolyTheme.typography.bodyMedium, maxLines = 1)
            KeybindField(bind, { changed ->
                val code = changed?.keyCodes?.firstOrNull()
                val mouse = changed?.mouseBtns?.firstOrNull()
                OneClientEditor.act {
                    WaypointFolderKeybindCaptureController.begin(it)
                    when {
                        code != null -> WaypointFolderKeybindCaptureController.handleKey(it, InputCompat.keyEvent(code, 0))
                        mouse != null -> {
                            WaypointFolderKeybindCaptureController.cancel(it)
                            it.showStatusToast("Use a keyboard key for folder navigation.")
                        }
                        else -> WaypointFolderKeybindCaptureController.handleKey(it, InputCompat.keyEvent(GLFW.GLFW_KEY_ESCAPE, 0))
                    }
                }
            }, Modifier.width(140.dp), enabled = e.usable(e.folderKeybindRow), singleKey = true)
        }
    }
}

private const val FOLDER_KEYBIND_TOOLTIP =
    "Press to bind a keyboard shortcut for this folder in this world. Esc, Backspace, or Delete clears it."
