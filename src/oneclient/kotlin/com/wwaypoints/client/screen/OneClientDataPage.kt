package com.wwaypoints.client.screen

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import net.minecraft.client.Minecraft
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.DialogDefaults
import org.polyfrost.design.ui.components.ProgressBar
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.theme.PolyTheme
import kotlin.math.floor

// The Data tab. Back up, Restore and both resets run in place through the same Java actions as
// classic Settings > Import / Export, and report as OneClient notifications (see PageStatus).

private val backupStatus = PageStatus("backup")
private val resetStatus = PageStatus("reset")

@Composable
internal fun OneClientDataPage() = OneClientPage {
    Section("Complete backup") {
        ButtonRow(
            "Back up all wWaypoints data",
            "Back up your worlds, settings, presets, templates and icons to move between your own devices. Use Sharing to receive someone else's waypoints.",
            "Back up",
        ) { onScreen { SettingsBackupActions.backup(backupStatus) } }
        ButtonRow("Restore backup", "Restore your wWaypoints data and settings from a backup. Applies immediately and saves a recovery copy first.", "Restore") {
            onScreen { parent ->
                SettingsBackupActions.restore(parent, backupStatus) { message, color ->
                    OneClientPages.changed()
                    backupStatus.show(message, color)
                }
            }
        }
    }
    Section("Import waypoints") {
        ButtonRow("Import From Another World", "Import from any recognized waypoint save, including previous LAN sessions and legacy saves.", "Open") {
            openPopup { ImportFromWorldScreen(it) }
        }
        ButtonRow("Import from Xaero's Minimap", "Imports Xaero minimap waypoints. Read-only: does not modify Xaero files.", "Open") {
            openPopup { com.wwaypoints.importers.xaero.XaeroImportScreen(it) }
        }
        ButtonRow("Manage Saves", "Browse, import, rename labels, or delete waypoint saves.", "Manage") {
            openPopup { ImportFromWorldScreen.manageSaves(it) }
        }
    }
    Section("Reset") {
        ButtonRow("Reset All Settings", SettingsResetDescription.SETTINGS, "Reset settings") {
            openClassic { OneClientResetDialog(it, settingsOnly = true) }
        }
        ButtonRow(
            "Factory Reset wWaypoints", "Deletes all wWaypoints save data, settings, presets, templates, custom icons, and backups.",
            "Factory Reset wWaypoints", style = ControlStyle.Danger,
        ) { openClassic { OneClientResetDialog(it, settingsOnly = false) } }
    }
}

/**
 * Classic Settings' reset popup: the warning, what is lost, and a button that must be held for
 * three seconds. Releasing early, sliding off the button or leaving the game window cancels.
 */
internal class OneClientResetDialog(
    parent: net.minecraft.client.gui.screens.Screen?,
    private val settingsOnly: Boolean,
) : OneClientDialogScreen(SettingsResetActions.title(settingsOnly), parent) {
    private val hold = SettingsResetHold()

    private fun now() = System.nanoTime() / 1_000_000L

    private fun confirm() {
        val outcome = if (settingsOnly) SettingsResetActions.resetSettings() else SettingsResetActions.factoryReset()
        closeToParent()
        OneClientPages.changed()
        resetStatus.show(outcome.message(), outcome.color())
    }

    @Composable
    override fun Dialog() {
        val theme = PolyTheme.current
        val interaction = remember { MutableInteractionSource() }
        val pressed by interaction.collectIsPressedAsState()
        var progress by remember { mutableFloatStateOf(0f) }
        var clock by remember { mutableLongStateOf(now()) }
        // The hold is plain Java state; `clock` and `progress` redraw the label and bar. This window
        // only notices a state change made outside a frame at the next input event, so the idle
        // label after a release is set inside a frame.
        LaunchedEffect(pressed) {
            if (!pressed) {
                hold.cancel()
                withFrameMillis { progress = 0f; clock = now() }
                return@LaunchedEffect
            }
            hold.start(now())
            while (hold.isHolding()) {
                withFrameMillis { }
                val time = now()
                if (!Minecraft.getInstance().isWindowActive) hold.cancel()
                else if (hold.complete(time)) {
                    confirm()
                    return@LaunchedEffect
                }
                clock = time
                // The bar eases each change over 250 ms, so a new value every frame would keep
                // restarting it near empty; 10% steps let each step finish.
                progress = floor(hold.progress(time) * 10f) / 10f
            }
            withFrameMillis { progress = 0f; clock = now() }
        }
        ClassicDialog(
            // No minimum height: the classic 234 scales with the window but this text does not,
            // so on large windows it left a tall empty area below the buttons. The dialog fits its
            // content like the other native dialogs instead.
            360, 0, SettingsResetActions.title(settingsOnly),
            // The standard design-ui dialog width, so "Hold 3s to Factory Reset" fits beside
            // Cancel at every GUI scale instead of being cut off.
            minWidth = DialogDefaults.width,
            buttons = {
                TextButton("Cancel", { closeToParent() })
                // The press drives the countdown; a click (an early release) does nothing.
                TextButton(
                    SettingsResetActions.holdLabel(settingsOnly, hold, clock), {},
                    style = ControlStyle.DangerFilled, interactionSource = interaction,
                )
            },
        ) {
            Text(SettingsResetActions.WARNING, color = theme.error, legacyFormatting = false)
            PromptText(SettingsResetActions.body(settingsOnly))
            Text(SettingsResetActions.HINT, color = theme.mutedText, style = PolyTheme.typography.small, legacyFormatting = false)
            // The bar's row is always there, so the hold button does not move when the bar appears.
            Box(Modifier.fillMaxWidth().height(4.dp)) {
                if (progress > 0f) ProgressBar(progress, Modifier.fillMaxWidth())
            }
        }
    }
}
