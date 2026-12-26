package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ExtraFeatures;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.ServerFeaturePolicy;
import com.wwaypoints.protocol.WaypointsFeature;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

final class SettingsExtrasPage {
    private static final String MASTER_DESCRIPTION = "Enable additional features unrelated to waypoints.";
    private SettingsExtrasPage() { }

	static void build(SettingsScreen screen, int startY, int btnH, int rowGap) {
		int y = SettingsContentRows.addHeader(screen, startY, "Extras");
		ModConfig cfg = WaypointsClient.getConfig();
		if (cfg != null) {
            Component description = masterDescription(ExtraFeatures.enabled(cfg));
            y = SettingsContentRows.addToggleRow(screen, y, btnH, rowGap, "Enable extra features",
                description.getString(),
                SettingsDefaults.toggle(() -> ExtraFeatures.enabled(cfg), false), enabled -> {
                    if (!enabled) {
                        try {
                            com.wwaypoints.client.SneakKeybindMigration.restoreHoldIfNeeded(
                                screen.minecraftClient(), WaypointsClient.getToggleSneakKey());
                        } catch (IllegalStateException failure) {
                            screen.showStatus(net.minecraft.network.chat.Component.literal(failure.getMessage()),
                                net.minecraft.ChatFormatting.RED);
                            return;
                        }
                    }
                    cfg.extrasEnabled = enabled;
                    cfg.extrasRechecked = true;
                    if (!enabled) com.wwaypoints.client.ToggleSneakService.forceDisable(screen.minecraftClient());
                    WaypointsClient.saveConfig();
                    screen.refreshPage();
                }, true);
            styleMasterDescription(screen, description, btnH);
            if (!ExtraFeatures.enabled(cfg)) return;
			y = SettingsContentRows.addSectionSpacer(screen, y, 10);
			y = SettingsContentRows.addHeader(screen, y, "Extra features");
			y = SettingsContentRows.addToggleRowWithKeybindButton(screen,
				y, btnH, rowGap, "Disable Sign GUI popup", "When ON, placing signs will not open the sign editor. A server can turn this feature off.",
				// ON means the mod is suppressing the sign editor, which is exactly suppressesSignEditor: so a server
				// that blocks sign modifications reads OFF and the row is locked, off both visually and technically,
				// while "everything off" stays vanilla. The saved preference is preserved for allowing servers.
				SettingsDefaults.toggle(() -> ServerFeaturePolicy.suppressesSignEditor(cfg), () -> !cfg.signGuiPopup, !SettingsDefaults.CONFIG.signGuiPopup), v -> {
					cfg.signGuiPopup = !v;
					WaypointsClient.saveConfig();
				}, new SettingsServerRestriction(WaypointsFeature.SIGN_MODIFICATIONS, true), WaypointsClient.getSignGuiPopupToggleKey()
			);
			y = SettingsContentRows.addToggleRow(screen, y, btnH, rowGap, "Nick Hider",
				"Show your real Minecraft account name, skin and cape locally instead of a server nick. Other players still see the server's identity.",
				SettingsDefaults.toggle(() -> cfg.nickHider, SettingsDefaults.CONFIG.nickHider), v -> {
					cfg.nickHider = v;
					WaypointsClient.saveConfig();
				}, () -> ExtraFeatures.enabled(cfg));
			// 1.8.9 draws no potion effects on the HUD at all, so there is nothing for this to reveal there.
			//? if !ornithe {
			y = SettingsContentRows.addToggleRow(screen,
				y,
				btnH,
				rowGap,
				"Show hidden potion effects (HUD)",
				"When ON, effects with hideParticles=true still show on the HUD.",
				SettingsDefaults.toggle(() -> cfg.showHiddenPotionEffectsOnHud, SettingsDefaults.CONFIG.showHiddenPotionEffectsOnHud),
				v -> {
					cfg.showHiddenPotionEffectsOnHud = v;
					WaypointsClient.saveConfig();
				},
				() -> ExtraFeatures.enabled(cfg)
			);
			//?}
			y = SettingsContentRows.addSectionSpacer(screen, y, 10);
			SettingsToggleSneakSection.build(screen, cfg, y, btnH, rowGap);
		}
	}


    private static Component masterDescription(boolean enabled) {
        Component description = Component.literal(MASTER_DESCRIPTION);
        return enabled ? description : description.copy().append(Component.literal(
            "\nWarning: Some servers may ban you for using these features.").withStyle(ChatFormatting.RED));
    }

    private static void styleMasterDescription(SettingsScreen screen, Component description, int rowH) {
        // Keep the warning inside the measured master row, using the same wrapping and inset.
        for (int i = screen.rowTexts.size() - 1; i >= 0; i--) {
            RowText row = screen.rowTexts.get(i);
            if (!"Enable extra features".equals(row.label)) continue;
            screen.rowTexts.set(i, new RowText(row.y, row.label, row.description, row.labelComponent,
                description, row.boxHeight, row.x, row.w, row.labelColor, row.descColor,
                row.action, row.enabledSupplier));
            if (!screen.searchIndexingMode) {
                // Anchor to the ordinary description, so adding/removing the warning never moves the switch.
                int baseHeight = rowH + SettingsRowTextRenderer.extraHeight(screen.screenFont(),
                    MASTER_DESCRIPTION, row.w, rowH);
                screen.children().stream().filter(UiToggle.class::isInstance).map(UiToggle.class::cast)
                    .reduce((previous, current) -> current)
                    .ifPresent(toggle -> toggle.setY(row.y + Math.max(0, (baseHeight - toggle.getHeight()) / 2)));
            }
            break;
        }
    }
}
