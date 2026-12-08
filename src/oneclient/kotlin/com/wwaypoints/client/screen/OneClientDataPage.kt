package com.wwaypoints.client.screen

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import net.minecraft.client.Minecraft
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.ProgressBar
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.theme.PolyTheme

// The Data tab. Back up, Restore and both resets run in place through the same Java actions as
// classic Settings > Import / Export, and report on this page the way classic shows its status line.

private val backupStatus = PageStatus()
private val resetStatus = PageStatus()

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
        StatusRow(backupStatus)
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
        StatusRow(resetStatus)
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
        LaunchedEffect(pressed) {
            if (!pressed) {
                hold.cancel()
                progress = 0f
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
                progress = hold.progress(time)
            }
            progress = 0f
        }
        ClassicDialog(
            360, 234, SettingsResetActions.title(settingsOnly),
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
            if (hold.isHolding()) ProgressBar(progress, Modifier.fillMaxWidth())
        }
    }
}
