package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.ExtraFeatures;
import com.wwaypoints.client.ServerFeaturePolicy;
import com.wwaypoints.client.ToggleSneakService;
import com.wwaypoints.protocol.WaypointsFeature;
import java.util.List;
import java.util.function.BooleanSupplier;

final class SettingsToggleSneakSection {
    private SettingsToggleSneakSection() { }

    static void build(SettingsScreen screen, ModConfig cfg, int y, int rowH, int gap) {
        y = SettingsContentRows.addHeader(screen, y, "Toggle Sneak");
        var options = screen.minecraftClient().options;
        y = SettingsContentRows.addKeybindRow(screen, y, rowH, gap, "Hold Sneak Keybind",
            "Changes the key you hold to sneak. Press Esc while rebinding to clear it.", options.keyShift);
        y = SettingsContentRows.addKeybindRow(screen, y, rowH, gap, "Toggle Sneak Keybind",
            "Changes the key used to toggle sneak on or off. Press Esc while rebinding to clear it.",
            WaypointsClient.getToggleSneakKey());
        UiButton keybind = screen.keybindButtons.get(WaypointsClient.getToggleSneakKey());
        if (keybind != null) SettingsContentRows.bindContentWidgetActive(screen, keybind, () -> ExtraFeatures.enabled(cfg) && ServerFeaturePolicy.allowsMod());

        // Index every option without changing the disclosure; search results reveal their owner on navigation.
        if (!screen.searchIndexingMode && !screen.searchFilterMode) {
            var disclosure = screen.toggleSneakDisclosure;
            int headerY = y - 4;
            int headerH = 16;
            screen.addSettingsWidget(new SettingsAdvancedDisclosure(screen.panelLeft() + 9, headerY,
                screen.panelRight() - screen.panelLeft() - 18, headerH, disclosure));
            // Card measurement happens before widget positions are captured. Include the disclosure's own row.
            screen.rowTexts.add(new RowText(headerY + 4, "", "", null, headerH - 4, screen.panelLeft() + 9,
                screen.panelWidth() - 18, UiTheme.textSubtle(), UiTheme.textSubtle(), null));
            int closedBottom = headerY + headerH;
            int firstWidget = screen.children().size();
            y = closedBottom + gap;
            buildAdvanced(screen, cfg, y, rowH, gap);
            disclosure.capture(screen, closedBottom, firstWidget);
            return;
        }
        buildAdvanced(screen, cfg, y, rowH, gap);
    }

    static boolean isAdvancedResult(String section, String label) {
        return "Toggle Sneak".equals(section) && label != null && List.of("Stay Sneaked in Containers",
            "Better Sneak Interactions", "Sneak Keybind Overrides", "Toggle Sneak Indicator").contains(label);
    }

    private static void buildAdvanced(SettingsScreen screen, ModConfig cfg, int y, int rowH, int gap) {
        BooleanSupplier allowed = new SettingsServerRestriction(WaypointsFeature.SNEAK_MODIFICATIONS, true);
        y = SettingsContentRows.addToggleRow(screen, y, rowH, gap, "Stay Sneaked in Containers",
            "Keeps Toggle Sneak active while inventory and container screens are open.",
            SettingsDefaults.toggle(() -> ToggleSneakService.staySneakedInContainersEnabled(cfg), () -> cfg.toggleSneakStaySneakedInContainers, SettingsDefaults.CONFIG.toggleSneakStaySneakedInContainers), value -> {
                cfg.toggleSneakStaySneakedInContainers = value;
                WaypointsClient.saveConfig();
            }, allowed);
        y = SettingsContentRows.addToggleRow(screen, y, rowH, gap, "Better Sneak Interactions",
            "Lets container clicks work with items in hand and waterlogs slabs while toggle-sneaking.",
            SettingsDefaults.toggle(() -> ToggleSneakService.betterInteractionsEnabled(cfg), () -> cfg.toggleSneakBetterInteractions, SettingsDefaults.CONFIG.toggleSneakBetterInteractions), value -> {
                cfg.toggleSneakBetterInteractions = value;
                WaypointsClient.saveConfig();
            }, allowed);
        y = SettingsContentRows.addToggleRow(screen, y, rowH, gap, "Sneak Keybind Overrides",
            "While Toggle Sneak is enabled, tapping Sneak will cancel Toggle Sneak when you release it.",
            SettingsDefaults.toggle(() -> ToggleSneakService.keybindOverridesEnabled(cfg), () -> cfg.sneakKeybindOverrides, SettingsDefaults.CONFIG.sneakKeybindOverrides), value -> {
                cfg.sneakKeybindOverrides = value;
                WaypointsClient.saveConfig();
            }, allowed);
        UiDropdown<ModConfig.ToggleSneakIndicatorMode> indicator = new UiDropdown<>(0, 0, 10, rowH,
            List.of(ModConfig.ToggleSneakIndicatorMode.OFF, ModConfig.ToggleSneakIndicatorMode.WHEN_CRAWLING,
                ModConfig.ToggleSneakIndicatorMode.ALWAYS),
            cfg.toggleSneakIndicatorMode != null ? cfg.toggleSneakIndicatorMode : ModConfig.ToggleSneakIndicatorMode.OFF,
            SettingsToggleSneakSection::indicatorLabel, value -> {
                cfg.toggleSneakIndicatorMode = value != null ? value : ModConfig.ToggleSneakIndicatorMode.OFF;
                cfg.crawlToggleSneakIndicator = cfg.toggleSneakIndicatorMode != ModConfig.ToggleSneakIndicatorMode.OFF;
                WaypointsClient.saveConfig();
            });
        indicator.withDefault(SettingsDefaults.CONFIG.toggleSneakIndicatorMode);
        y = SettingsContentRows.addSettingRow(screen, y, rowH, gap, "Toggle Sneak Indicator",
            "Show a persistent Toggle Sneak Enabled indicator above the hotbar.", indicator);
        SettingsContentRows.bindContentWidgetActive(screen, indicator, () -> ExtraFeatures.enabled(cfg) && ServerFeaturePolicy.allowsMod());
    }

    private static String indicatorLabel(ModConfig.ToggleSneakIndicatorMode mode) {
        return switch (mode) {
            case OFF -> "Off";
            case WHEN_CRAWLING -> "When Crawling";
            case ALWAYS -> "Always";
        };
    }
}
