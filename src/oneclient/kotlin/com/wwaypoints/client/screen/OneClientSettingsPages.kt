package com.wwaypoints.client.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.wwaypoints.protocol.WaypointsFeature
import net.minecraft.ChatFormatting
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import org.polyfrost.design.ui.components.Switch
import org.polyfrost.design.ui.components.TextButton

@Composable
internal fun OneClientGeneralPage() = OneClientPage {
    val cfg = live { config() }
    Section("Waypoint behavior") {
        SwitchRow("Zoom With FOV", "Let zoom mods zoom into waypoint labels.", live { cfg.ignoreFov }, default = DEFAULTS.ignoreFov) {
            saved { SettingsGeneralChanges.zoomWithFov(it) }
        }
        val death = live { cfg.deathWaypoints }
        Row(
            "Death waypoints", "Create a temporary waypoint at your death location.",
            modified = death != DEFAULTS.deathWaypoints, onReset = { saved { SettingsGeneralChanges.deathWaypoints(DEFAULTS.deathWaypoints) } },
        ) {
            TextButton("Configure", { openSpecialStylist(HopliteAppearanceScreen.Kind.DEATH) })
            Switch(death, { saved { SettingsGeneralChanges.deathWaypoints(it) } }, stateLabel = false)
        }
        SwitchRow("Use Block Model", "Block highlights fit slabs, stairs, buttons, and similar block shapes.", live { cfg.useBlockModel }, default = DEFAULTS.useBlockModel) {
            saved { SettingsGeneralChanges.useBlockModel(it) }
        }
        SelectRow(
            "Sort order", "Applies on new waypoints and when opening the Waypoints menu.",
            live { cfg.waypointMenuSortOrder ?: ModConfig.WaypointMenuSortOrder.PROXIMITY },
            listOf(ModConfig.WaypointMenuSortOrder.PROXIMITY, ModConfig.WaypointMenuSortOrder.ALPHABETICAL, ModConfig.WaypointMenuSortOrder.CUSTOM),
            { it.name.lowercase().replaceFirstChar(Char::uppercase) }, default = DEFAULTS.waypointMenuSortOrder,
        ) { saved { cfg.waypointMenuSortOrder = it } }
    }
    Section("Interface") {
        if (OneConfigThemeBridge.available()) {
            SelectRow(
                "Theme", "Match OneClient opens wWaypoints in this window with your OneClient theme.",
                live { cfg.matchOneClientTheme }, listOf(false, true), { if (it) "Match OneClient" else "wWaypoints" },
                default = DEFAULTS.matchOneClientTheme,
            ) { OneConfigSettingsEntry.setFollowOneClient(it); OneClientPages.changed() }
        }
        SelectRow(
            "UI Scale", "Size of wWaypoints' own windows and editors.",
            live { UiScale.normalizeMenuReferenceScale(cfg.waypointMenuGuiScale) },
            listOf(UiScale.MENU_SCALE_SMALL, UiScale.MENU_SCALE_MEDIUM, UiScale.MENU_SCALE_LARGE),
            { UiScale.menuReferenceScaleLabel(it) }, default = UiScale.normalizeMenuReferenceScale(DEFAULTS.waypointMenuGuiScale),
        ) { saved { cfg.waypointMenuGuiScale = it } }
        SliderRow(
            "Menu background darkness", "How dark the backdrop around wWaypoints windows is.",
            live { cfg.menuBackgroundDarknessPercent }, 0..100, format = { "$it%" }, default = DARKNESS_DEFAULT,
        ) { saved { cfg.menuBackgroundDarknessPercent = UiConfigValues.percent(it) } }
        SelectRow(
            "Animations", "All enables full UI motion. Reduced avoids motion that slows you down. None snaps UI changes.",
            live { cfg.uiAnimationMode ?: ModConfig.UiAnimationMode.ALL },
            listOf(ModConfig.UiAnimationMode.ALL, ModConfig.UiAnimationMode.REDUCED, ModConfig.UiAnimationMode.NONE),
            { it.name.lowercase().replaceFirstChar(Char::uppercase) }, default = DEFAULTS.uiAnimationMode,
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
            default = NotificationPreferences.DEFAULT_POPUP_DURATION_SECONDS,
        ) { saved { preferences.popupDurationSeconds = it } }
    }
    Section("Show notifications") {
        val defaults = NotificationPreferences()
        for (category in NotificationPreferences.Category.values()) {
            val enabled = live { preferences.enabled(category) }
            val default = defaults.enabled(category)
            Row(
                category.label(), category.description(),
                modified = enabled != default, onReset = { saved { preferences.setEnabled(category, default) } },
            ) {
                TextButton("Preview", { NotificationPreview.show(category) })
                Switch(enabled, { value -> saved { preferences.setEnabled(category, value) } }, stateLabel = false)
            }
        }
    }
}

@Composable
internal fun OneClientKeybindsPage() = OneClientPage {
    val cfg = live { config() }
    Section("Create wWaypoint") {
        val presets = live { LabelPresetStore.myPresets().filter { it?.id != null } }
        // Classic registers the per-preset keybinds once when the page is built; here, when the presets change.
        LaunchedEffect(presets.map { it.id }) {
            WaypointsClient.syncPresetCreateKeybindings()
            OneClientPages.changed()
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
        SwitchRow("Enable Hoplite features", "Master switch for all Hoplite integration features.", on, default = DEFAULTS.hopliteEnabled) {
            saved { SettingsHoplitePage.applyMasterToggle(cfg, it) }
        }
        val supply = live { cfg.hopliteAutoSupplyDropWaypoints }
        Row(
            "Auto supply drop waypoints", "Automatically creates supply drop waypoints.", on,
            supply != DEFAULTS.hopliteAutoSupplyDropWaypoints, { saved { cfg.hopliteAutoSupplyDropWaypoints = DEFAULTS.hopliteAutoSupplyDropWaypoints } },
        ) {
            TextButton("Configure", { openSpecialStylist(HopliteAppearanceScreen.Kind.SUPPLY_DROP) }, enabled = on)
            Switch(supply, { saved { cfg.hopliteAutoSupplyDropWaypoints = it } }, enabled = on, stateLabel = false)
        }
        val pick = live { cfg.hopliteAutoPickCreatesWaypoint }
        Row(
            "Auto pick waypoint", "Creates a waypoint when you auto-pick a block.", on,
            pick != DEFAULTS.hopliteAutoPickCreatesWaypoint, { saved { cfg.hopliteAutoPickCreatesWaypoint = DEFAULTS.hopliteAutoPickCreatesWaypoint } },
        ) {
            TextButton("Configure", { openSpecialStylist(HopliteAppearanceScreen.Kind.AUTO_PICK) }, enabled = on)
            Switch(pick, { saved { cfg.hopliteAutoPickCreatesWaypoint = it } }, enabled = on, stateLabel = false)
        }
    }
    val party = on && live { cfg.hoplitePartyManagement }
    Section("Party") {
        SwitchRow("Party Management", "Sync parties you host with an automatically generated Party Folder.", live { cfg.hoplitePartyManagement }, on, default = DEFAULTS.hoplitePartyManagement) {
            saved { cfg.hoplitePartyManagement = it }
        }
        SwitchRow(
            "Add New Waypoints to Party",
            "Puts new waypoints from the menu or keybinds in your username folder inside the active Party Folder.",
            live { cfg.hopliteNewWaypointsToParty }, party, default = DEFAULTS.hopliteNewWaypointsToParty,
        ) { saved { cfg.hopliteNewWaypointsToParty = it } }
        SwitchRow(
            "Allow Party Members to Warp for Me",
            "Let party members use /p warp through you when you lead a Patreon-powered party. Members share a 15-second cooldown. Your warps have no cooldown.",
            live { cfg.hopliteAllowPartyWarp }, party, default = DEFAULTS.hopliteAllowPartyWarp,
        ) { saved { cfg.hopliteAllowPartyWarp = it } }
    }
}

private val extrasStatus = PageStatus()

@Composable
internal fun OneClientExtrasPage() = OneClientPage {
    val cfg = live { config() }
    val on = live { ExtraFeatures.enabled(cfg) }
    val modAllowed = live { ServerFeaturePolicy.allowsMod() }
    Section("Extras") {
        SwitchRow(
            "Enable extra features",
            "Enable additional features unrelated to waypoints." + if (on) "" else " Some servers may ban you for using these features.",
            on, default = false,
        ) { enabled -> setExtras(cfg, enabled) }
        StatusRow(extrasStatus)
    }
    Section("Extra features") {
        // ON means the sign editor is suppressed; a server that blocks sign changes reads OFF and locks the row.
        SwitchRow(
            "Disable Sign GUI popup", "Placing signs will not open the sign editor. A server can turn this feature off.",
            live { ServerFeaturePolicy.suppressesSignEditor(cfg) }, on, default = !DEFAULTS.signGuiPopup,
            restricted = live { !ServerFeaturePolicy.allows(WaypointsFeature.SIGN_MODIFICATIONS) }, stored = live { !cfg.signGuiPopup },
        ) { saved { cfg.signGuiPopup = !it } }
        SwitchRow(
            "Nick Hider", "Show your real account name, skin and cape locally instead of a server nick.",
            live { cfg.nickHider }, on, default = DEFAULTS.nickHider,
        ) { saved { cfg.nickHider = it } }
        SwitchRow(
            "Show hidden potion effects (HUD)", "Effects with hidden particles still show on the HUD.",
            live { cfg.showHiddenPotionEffectsOnHud }, on, default = DEFAULTS.showHiddenPotionEffectsOnHud,
        ) { saved { cfg.showHiddenPotionEffectsOnHud = it } }
    }
    Section("Toggle Sneak") {
        val sneakLocked = live { !ServerFeaturePolicy.allows(WaypointsFeature.SNEAK_MODIFICATIONS) }
        KeyRow("Hold Sneak Keybind", "Changes the key you hold to sneak. Press Esc while rebinding to clear it.", Minecraft.getInstance().options.keyShift)
        KeyRow(
            "Toggle Sneak Keybind", "Changes the key used to toggle sneak on or off. Press Esc while rebinding to clear it.",
            WaypointsClient.getToggleSneakKey(), on && modAllowed,
        )
        SwitchRow(
            "Stay Sneaked in Containers", "Keeps Toggle Sneak active while inventory and container screens are open.",
            live { ToggleSneakService.staySneakedInContainersEnabled(cfg) }, on, default = DEFAULTS.toggleSneakStaySneakedInContainers,
            restricted = sneakLocked, stored = live { cfg.toggleSneakStaySneakedInContainers },
        ) { saved { cfg.toggleSneakStaySneakedInContainers = it } }
        SwitchRow(
            "Better Sneak Interactions", "Lets container clicks work with items in hand and waterlogs slabs while toggle-sneaking.",
            live { ToggleSneakService.betterInteractionsEnabled(cfg) }, on, default = DEFAULTS.toggleSneakBetterInteractions,
            restricted = sneakLocked, stored = live { cfg.toggleSneakBetterInteractions },
        ) { saved { cfg.toggleSneakBetterInteractions = it } }
        SwitchRow(
            "Sneak Keybind Overrides", "While Toggle Sneak is enabled, tapping Sneak will cancel Toggle Sneak when you release it.",
            live { ToggleSneakService.keybindOverridesEnabled(cfg) }, on, default = DEFAULTS.sneakKeybindOverrides,
            restricted = sneakLocked, stored = live { cfg.sneakKeybindOverrides },
        ) { saved { cfg.sneakKeybindOverrides = it } }
        SelectRow(
            "Toggle Sneak Indicator", "Show a persistent Toggle Sneak Enabled indicator above the hotbar.",
            live { cfg.toggleSneakIndicatorMode ?: ModConfig.ToggleSneakIndicatorMode.OFF },
            listOf(ModConfig.ToggleSneakIndicatorMode.OFF, ModConfig.ToggleSneakIndicatorMode.WHEN_CRAWLING, ModConfig.ToggleSneakIndicatorMode.ALWAYS),
            ::indicatorLabel, on && modAllowed, DEFAULTS.toggleSneakIndicatorMode,
        ) { mode ->
            saved {
                cfg.toggleSneakIndicatorMode = mode
                cfg.crawlToggleSneakIndicator = mode != ModConfig.ToggleSneakIndicatorMode.OFF
            }
        }
    }
}

/** Classic's master switch: turning extras off first restores the vanilla hold-to-sneak key, or says why it can't. */
private fun setExtras(cfg: ModConfig, enabled: Boolean) {
    val client = Minecraft.getInstance()
    if (!enabled) {
        try {
            SneakKeybindMigration.restoreHoldIfNeeded(client, WaypointsClient.getToggleSneakKey())
        } catch (failure: IllegalStateException) {
            extrasStatus.show(Component.literal(failure.message ?: ""), ChatFormatting.RED)
            return
        }
    }
    saved {
        cfg.extrasEnabled = enabled
        if (!enabled) ToggleSneakService.forceDisable(client)
    }
}

private fun indicatorLabel(mode: ModConfig.ToggleSneakIndicatorMode) = when (mode) {
    ModConfig.ToggleSneakIndicatorMode.OFF -> "Off"
    ModConfig.ToggleSneakIndicatorMode.WHEN_CRAWLING -> "When Crawling"
    ModConfig.ToggleSneakIndicatorMode.ALWAYS -> "Always"
}

/** Defaults the revert actions restore, as classic's SettingsDefaults. */
private val DEFAULTS: ModConfig get() = SettingsDefaults.CONFIG

/** Classic's darkness slider resets to 50%. */
private const val DARKNESS_DEFAULT = 50

/** Death and Hoplite "Configure": the native stylist when available, else the classic popup. */
private fun openSpecialStylist(kind: HopliteAppearanceScreen.Kind) {
    if (!openNativeSpecialStylist(Minecraft.getInstance().screen, kind)) openPopup { SettingsScreen.specialLabelStylist(it, kind) }
}
