package com.wwaypoints.client.screen

import androidx.compose.runtime.Composable
import com.wwaypoints.client.WaypointTemplates
import com.wwaypoints.client.compat.ClientScreenCompat
import com.wwaypoints.client.label.preset.LabelPreset
import com.wwaypoints.client.label.preset.LabelPresetStore
import com.wwaypoints.client.sharing.PresetInvitations
import com.wwaypoints.client.sharing.ReceivedLabelAppearance
import com.wwaypoints.client.sharing.SharingAuthService
import com.wwaypoints.client.sharing.SharingAvailability
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import org.polyfrost.design.ui.components.Badge
import org.polyfrost.design.ui.components.BadgeTone
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.TextButton

@Composable
internal fun OneClientSharingPage() = OneClientPage {
    val service = SharingAuthService.get()
    val state = live { service.snapshot() }
    val outdated = live { SharingAvailability.outdated() }
    val refresh = { OneClientPages.changed() }
    Section("Account") {
        val signedIn = state.status() == SharingAuthService.Status.SIGNED_IN
        val account = when {
            outdated -> "Sharing needs a newer wWaypoints release."
            state.patreonConnected() -> "${state.minecraftUsername()} · ${state.membershipTier() ?: "Patreon"} membership"
            signedIn -> "Signed in as ${state.minecraftUsername()}. Connect Patreon for shared folders and live Party Folders."
            state.status() == SharingAuthService.Status.WAITING -> "Finish signing in with Patreon in your browser."
            else -> state.message()?.takeIf { it.isNotBlank() } ?: "Sharing uses your signed-in Minecraft account."
        }
        Row("Patreon membership", account, !outdated) {
            if (state.patreonConnected()) {
                TextButton("Plans", { SettingsSharingMembershipCard.openPlans() })
                TextButton("Sign out", {
                    val token = service.sessionToken()
                    openPopup {
                        StyledConfirmPopupScreen(
                            it, Component.literal("Sign out of Patreon?"),
                            Component.literal("This disconnects your membership from ${state.minecraftUsername()}. Your Patreon subscription is unchanged."),
                            { confirmed -> if (confirmed && token == service.sessionToken()) service.unlinkPatreon(refresh) },
                            Component.literal("Sign out"), Component.literal("Cancel"),
                        )
                    }
                }, style = ControlStyle.Danger)
            } else {
                TextButton("Sign in with Patreon", {
                    when (service.snapshot().status()) {
                        SharingAuthService.Status.WAITING -> service.restartBrowserConnection(refresh)
                        SharingAuthService.Status.SIGNED_IN -> service.startSignIn("", refresh)
                        else -> service.retryMinecraftAuthentication {
                            refresh()
                            if (service.snapshot().status() == SharingAuthService.Status.SIGNED_IN) service.startSignIn("", refresh)
                        }
                    }
                }, style = ControlStyle.Primary, enabled = !outdated)
            }
        }
    }
    Section("Receiving") {
        val cfg = config()
        SelectRow(
            "Received label appearance", "Keep received labels or match them to your presets. Block properties stay as sent.",
            live { cfg.receivedLabelAppearance ?: ReceivedLabelAppearance.EXACT },
            listOf(ReceivedLabelAppearance.EXACT, ReceivedLabelAppearance.BEST_FIT),
            { if (it == ReceivedLabelAppearance.BEST_FIT) "Match my presets" else "As received" },
        ) { saved { cfg.receivedLabelAppearance = it } }
        ButtonRow("Who can send to you", "Choose who may send you waypoints, presets and folder invitations.", "Edit", !outdated) {
            openClassicSettings(SettingsScreen.Page.SHARING)
        }
    }
    Section("Shared folders") {
        ButtonRow("Shared folders", "Manage your shared folders and invited members. Existing local copies are kept.", "Manage", !outdated) {
            openPopup { CloudFoldersScreen(it) }
        }
    }
}

@Composable
internal fun OneClientPresetsPage() = OneClientPage {
    val presets = live { LabelPresetStore.myPresets().filterNotNull() }
    val defaultId = live { LabelPresetStore.defaultPreset()?.id }
    val invitations = live { PresetInvitations.get().snapshot() }
    Section("My presets") {
        // Classic Settings pins this route above its pages; OneClient owns this page's chrome.
        invitations.firstOrNull()?.let { first ->
            val title = if (invitations.size == 1) "${first.sender()} sent you a preset" else "${invitations.size} preset invitations"
            val left = live { PresetInvitations.get().remainingSeconds(first.id()) }
            Row(title, "Review in wWaypoints presets · ${left}s left") {
                TextButton("Review", { openClassic { PresetLibraryScreen(it) } }, style = ControlStyle.Primary)
            }
        }
        Row("Preset library", "Presets set how new waypoint labels and blocks look.") {
            TextButton("Manage Presets", { openClassic { PresetLibraryScreen(it) } })
            TextButton("Open Label Stylist", { openActiveStylist() }, style = ControlStyle.Primary)
        }
        for (preset in presets) {
            Row(LabelPresetStore.displayName(preset), if (preset.isBuiltIn) "Based on a built-in preset" else "Custom preset") {
                if (preset.id == defaultId) Badge("Default", tone = BadgeTone.Accent)
                TextButton("Edit", { editPreset(preset) })
            }
        }
    }
}

/** The stylist on the active preset; classic Settings shows it as its Waypoint Presets page. */
private fun openActiveStylist() = onScreen { parent ->
    if (!openNativeLabelStylist(parent, null)) openClassicSettings(SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST)
}

/** Classic `labelPresetStylist`: the clicked preset becomes active and the stylist edits it. */
private fun editPreset(preset: LabelPreset) {
    val id = preset.id ?: return
    onScreen { parent ->
        // Block-only presets have no label; the preset library edits their block properties.
        if (LabelPresetStore.isBlockOnlyPreset(preset)) Minecraft.getInstance().setScreen(PresetLibraryScreen(parent))
        else if (!openNativePresetStylist(parent, id)) ScreenPopupHost.open(parent, SettingsScreen.labelPresetStylist(parent, id))
    }
}

/** Runs [action] on the client thread with the screen showing then (the OneClient window). */
internal fun onScreen(action: (Screen?) -> Unit) {
    val client = Minecraft.getInstance()
    client.execute { action(ClientScreenCompat.screen(client)) }
}

@Composable
internal fun OneClientTemplatesPage() = OneClientPage {
    val templates = live { WaypointTemplates.all().toList() }
    Section("Templates") {
        Row("Waypoint templates", "Templates place a saved arrangement of waypoints relative to you.") {
            TextButton("Use Template", { openPopup { TemplatePickerScreen(it) {} } }, enabled = templates.isNotEmpty())
            TextButton("Open Template Editor", { openClassic { TemplateEditorScreen(it) } }, style = ControlStyle.Primary)
        }
        if (templates.isEmpty()) {
            Row("No templates yet", "Create one from a group of waypoints in the Template Editor.") {}
        }
        for (template in templates) {
            val count = template.members?.size ?: 0
            Row(template.name ?: "Template", if (count == 1) "1 waypoint" else "$count waypoints") {
                TextButton("Edit", { openClassic { TemplateEditorScreen(it) } })
                TextButton("Delete", {
                    openPopup {
                        StyledConfirmPopupScreen(
                            it, Component.literal("Delete template?"),
                            Component.literal("Delete \"${template.name}\"? Waypoints already placed are kept."),
                            { confirmed -> if (confirmed) { WaypointTemplates.deleteTemplate(template.name); OneClientPages.changed() } },
                            Component.literal("Delete"), Component.literal("Cancel"),
                        )
                    }
                }, style = ControlStyle.Danger)
            }
        }
    }
}
