package com.wwaypoints.client.screen

import androidx.compose.runtime.Composable
import com.wwaypoints.WaypointsClient
import com.wwaypoints.client.ExtraFeatures
import com.wwaypoints.client.ModConfig
import com.wwaypoints.client.NotificationPreferences
import com.wwaypoints.client.ServerFeaturePolicy
import com.wwaypoints.client.SneakKeybindMigration
import com.wwaypoints.client.ToggleSneakService
import com.wwaypoints.client.UiScale
import com.wwaypoints.client.compat.OneConfigThemeBridge
import com.wwaypoints.client.label.preset.LabelPresetStore
import net.minecraft.client.Minecraft
import org.polyfrost.design.ui.components.Switch
import org.polyfrost.design.ui.components.TextButton

@Composable
internal fun OneClientGeneralPage() = OneClientPage {
    val cfg = live { config() }
    Section("Waypoint behavior") {
        SwitchRow("Zoom With FOV", "Let zoom mods zoom into waypoint labels.", live { cfg.ignoreFov }) {
            saved { SettingsGeneralChanges.zoomWithFov(it) }
        }
        Row("Death waypoints", "Create a temporary waypoint at your death location.") {
            TextButton("Configure", { openSpecialStylist(HopliteAppearanceScreen.Kind.DEATH) })
            Switch(live { cfg.deathWaypoints }, { saved { SettingsGeneralChanges.deathWaypoints(it) } }, stateLabel = false)
        }
        SwitchRow("Use Block Model", "Block highlights fit slabs, stairs, buttons, and similar block shapes.", live { cfg.useBlockModel }) {
            saved { SettingsGeneralChanges.useBlockModel(it) }
        }
        SelectRow(
            "Sort order", "Applies on new waypoints and when opening the Waypoints menu.",
            live { cfg.waypointMenuSortOrder ?: ModConfig.WaypointMenuSortOrder.PROXIMITY },
            listOf(ModConfig.WaypointMenuSortOrder.PROXIMITY, ModConfig.WaypointMenuSortOrder.ALPHABETICAL, ModConfig.WaypointMenuSortOrder.CUSTOM),
            { it.name.lowercase().replaceFirstChar(Char::uppercase) },
        ) { saved { cfg.waypointMenuSortOrder = it } }
    }
    Section("Interface") {
        if (OneConfigThemeBridge.available()) {
            SelectRow(
                "Theme", "Match OneClient opens wWaypoints in this window with your OneClient theme.",
                live { cfg.matchOneClientTheme }, listOf(false, true), { if (it) "Match OneClient" else "wWaypoints" },
            ) { OneConfigSettingsEntry.setFollowOneClient(it); OneClientPages.changed() }
        }
        SelectRow(
            "UI Scale", "Size of wWaypoints' own windows and editors.",
            live { UiScale.normalizeMenuReferenceScale(cfg.waypointMenuGuiScale) },
            listOf(UiScale.MENU_SCALE_SMALL, UiScale.MENU_SCALE_MEDIUM, UiScale.MENU_SCALE_LARGE),
            { UiScale.menuReferenceScaleLabel(it) },
        ) { saved { cfg.waypointMenuGuiScale = it } }
        SliderRow(
            "Menu background darkness", "How dark the backdrop around wWaypoints windows is.",
            live { cfg.menuBackgroundDarknessPercent }, 0..100, format = { "$it%" },
        ) { saved { cfg.menuBackgroundDarknessPercent = UiConfigValues.percent(it) } }
        SelectRow(
            "Animations", "All enables full UI motion. Reduced avoids motion that slows you down. None snaps UI changes.",
            live { cfg.uiAnimationMode ?: ModConfig.UiAnimationMode.ALL },
            listOf(ModConfig.UiAnimationMode.ALL, ModConfig.UiAnimationMode.REDUCED, ModConfig.UiAnimationMode.NONE),
            { it.name.lowercase().replaceFirstChar(Char::uppercase) },
        ) { saved { cfg.uiAnimationMode = it } }
    }
}

@Composable
internal fun OneClientNotificationsPage() = OneClientPage {
    val preferences = live { NotificationPreferences.current() }
    Section("Notification duration") {
        SliderRow(
            "Popup duration", "How long notification popup cards stay visible.",
            live { preferences.popupDurationSeconds }, 1..NotificationPreferences.MAX_POPUP_DURATION_SECONDS, format = { "$it s" },
        ) { saved { preferences.popupDurationSeconds = it } }
    }
    Section("Show notifications") {
        for (category in NotificationPreferences.Category.values()) {
            Row(category.label(), category.description()) {
                TextButton("Preview", { NotificationPreview.show(category) })
                Switch(live { preferences.enabled(category) }, { enabled -> saved { preferences.setEnabled(category, enabled) } }, stateLabel = false)
            }
        }
    }
}

@Composable
internal fun OneClientKeybindsPage() = OneClientPage {
    val cfg = live { config() }
    Section("Create wWaypoint") {
        val presets = live {
            WaypointsClient.syncPresetCreateKeybindings()
            LabelPresetStore.myPresets().filter { it?.id != null }
        }
        for (preset in presets) {
            val name = LabelPresetStore.displayName(preset)
            KeyRow("$name Waypoint", "Creates a waypoint using the $name preset.", WaypointsClient.getPresetCreateWaypointKey(preset.id))
        }
    }
    Section("Menus & Utility") {
        KeyRow("Open waypoint menu", "Opens the waypoint list.", WaypointsClient.getOpenWaypointMenuKey())
        KeyRow("Open settings", "Opens wWaypoints settings.", WaypointsClient.getOpenWaypointSettingsKey())
        KeyRow("Delete all unlocked Waypoints", "Prompts to delete all unlocked waypoints.", WaypointsClient.getClearUnlockedKey())
    }
    Section("Hide Waypoints") {
        KeyRow("Keybind", "Cycles through waypoint visibility modes.", WaypointsClient.getHideWaypointsKey())
        ButtonRow("Cycle Options", "Choose which visibility modes the keybind cycles through.", "Edit") {
            openClassicSettings(SettingsScreen.Page.KEYBINDS)
        }
    }
    val extras = live { ExtraFeatures.enabled(cfg) }
    Section("Extras") {
        KeyRow("Hold Sneak", "Hold this key to sneak.", Minecraft.getInstance().options.keyShift)
        KeyRow("Toggle Sneak", "Toggles sneak on or off. Needs extra features.", WaypointsClient.getToggleSneakKey(), extras)
        KeyRow("Disable Sign GUI popup", "Toggles suppressing the Sign GUI popup. Needs extra features.", WaypointsClient.getSignGuiPopupToggleKey(), extras)
    }
}

@Composable
internal fun OneClientHoplitePage() = OneClientPage {
    val cfg = live { config() }
    val on = live { cfg.hopliteEnabled }
    Section("Hoplite") {
        SwitchRow("Enable Hoplite features", "Master switch for all Hoplite integration features.", on) {
            saved { SettingsHoplitePage.applyMasterToggle(cfg, it) }
        }
        Row("Auto supply drop waypoints", "Automatically creates supply drop waypoints.", on) {
            TextButton("Configure", { openSpecialStylist(HopliteAppearanceScreen.Kind.SUPPLY_DROP) }, enabled = on)
            Switch(live { cfg.hopliteAutoSupplyDropWaypoints }, { saved { cfg.hopliteAutoSupplyDropWaypoints = it } }, enabled = on, stateLabel = false)
        }
        Row("Auto pick waypoint", "Creates a waypoint when you auto-pick a block.", on) {
            TextButton("Configure", { openSpecialStylist(HopliteAppearanceScreen.Kind.AUTO_PICK) }, enabled = on)
            Switch(live { cfg.hopliteAutoPickCreatesWaypoint }, { saved { cfg.hopliteAutoPickCreatesWaypoint = it } }, enabled = on, stateLabel = false)
        }
    }
    val party = on && live { cfg.hoplitePartyManagement }
    Section("Party") {
        SwitchRow("Party Management", "Sync parties you host with an automatically generated Party Folder.", live { cfg.hoplitePartyManagement }, on) {
            saved { cfg.hoplitePartyManagement = it }
        }
        SwitchRow(
            "Add New Waypoints to Party",
            "Puts new waypoints from the menu or keybinds in your username folder inside the active Party Folder.",
            live { cfg.hopliteNewWaypointsToParty }, party,
        ) { saved { cfg.hopliteNewWaypointsToParty = it } }
        SwitchRow(
            "Allow Party Members to Warp for Me",
            "Let party members use /p warp through you when you lead a Patreon-powered party. Members share a 15-second cooldown.",
            live { cfg.hopliteAllowPartyWarp }, party,
        ) { saved { cfg.hopliteAllowPartyWarp = it } }
    }
}

@Composable
internal fun OneClientExtrasPage() = OneClientPage {
    val cfg = live { config() }
    val on = live { ExtraFeatures.enabled(cfg) }
    Section("Extras") {
        SwitchRow(
            "Enable extra features",
            "Enable additional features unrelated to waypoints." + if (on) "" else " Some servers may ban you for using these features.",
            on,
        ) { enabled ->
            val client = Minecraft.getInstance()
            if (!enabled) {
                try {
                    SneakKeybindMigration.restoreHoldIfNeeded(client, WaypointsClient.getToggleSneakKey())
                } catch (failure: IllegalStateException) {
                    return@SwitchRow
                }
            }
            saved {
                cfg.extrasEnabled = enabled
                if (!enabled) ToggleSneakService.forceDisable(client)
            }
        }
    }
    Section("Extra features") {
        SwitchRow(
            "Disable Sign GUI popup", "Placing signs will not open the sign editor. A server can turn this feature off.",
            live { ServerFeaturePolicy.suppressesSignEditor(cfg) }, on,
        ) { saved { cfg.signGuiPopup = !it } }
        SwitchRow(
            "Nick Hider", "Show your real account name, skin and cape locally instead of a server nick.",
            live { cfg.nickHider }, on,
        ) { saved { cfg.nickHider = it } }
        SwitchRow(
            "Show hidden potion effects (HUD)", "Effects with hidden particles still show on the HUD.",
            live { cfg.showHiddenPotionEffectsOnHud }, on,
        ) { saved { cfg.showHiddenPotionEffectsOnHud = it } }
    }
    Section("Toggle Sneak") {
        ButtonRow("Toggle Sneak options", "Choose how Toggle Sneak behaves and where its indicator appears.", "Edit", on) {
            openClassicSettings(SettingsScreen.Page.HOPLITE_EXTRAS)
        }
    }
}

@Composable
internal fun OneClientDataPage() = OneClientPage {
    Section("Complete backup") {
        ButtonRow("Back up all wWaypoints data", "Back up your worlds, settings, presets, templates and icons to move between your own devices.", "Back up") {
            openClassicSettings(SettingsScreen.Page.IMPORT)
        }
        ButtonRow("Restore backup", "Restore your wWaypoints data and settings from a backup. A recovery copy is saved first.", "Restore") {
            openClassicSettings(SettingsScreen.Page.IMPORT)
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
            openClassicSettings(SettingsScreen.Page.IMPORT)
        }
        ButtonRow(
            "Factory Reset wWaypoints", "Deletes all wWaypoints save data, settings, presets, templates, custom icons, and backups.",
            "Factory Reset", style = org.polyfrost.design.ui.components.ControlStyle.Danger,
        ) { openClassicSettings(SettingsScreen.Page.IMPORT) }
    }
}

/** Death and Hoplite "Configure": the native stylist when available, else the classic popup. */
private fun openSpecialStylist(kind: HopliteAppearanceScreen.Kind) {
    if (!openNativeSpecialStylist(Minecraft.getInstance().screen, kind)) openPopup { SettingsScreen.specialLabelStylist(it, kind) }
}
