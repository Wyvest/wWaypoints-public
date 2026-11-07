package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModConfig;
import net.minecraft.network.chat.Component;

final class SettingsSpecialStylistPropertyControls {
	private SettingsSpecialStylistPropertyControls() {
	}

	static int addControls(SettingsScreen screen, int y, int rowH, int rowGap) {
		y += 8;
		y = screen.composerAddSectionHeader(y, "Properties");
		if (screen.specialStylistKind == HopliteAppearanceScreen.Kind.DEATH) {
			y = screen.composerAddControlRow(
				y,
				rowH,
				rowGap,
				"Max limit",
				null,
				new RangedIntSlider(
					0,
					0,
					10,
					rowH,
					() -> {
						ModConfig c = WaypointsClient.getConfig();
						return c != null ? c.deathWaypointLimit : 8;
					},
					v -> {
						ModConfig c = WaypointsClient.getConfig();
						if (c == null) return;
						c.deathWaypointLimit = v;
						WaypointsClient.saveConfig();
						WaypointsClient.enforceDeathWaypointLimitNow();
					},
					1,
					32,
					1,
					v -> Component.literal(Integer.toString(v)),
					8
				)
			);
		}
		return screen.composerAddControlRow(
			y,
			rowH,
			rowGap,
			"Delete on arrival",
			null,
			new ComposerSquareToggle(0, 0, rowH, rowH, () -> {
				ModConfig c = WaypointsClient.getConfig();
				if (c == null) return true;
				return switch (screen.specialStylistKind) {
					case AUTO_PICK -> c.hopliteAutoPickDeleteOnArrivalDefault == null || c.hopliteAutoPickDeleteOnArrivalDefault;
					case DEATH -> c.deathWaypointDeleteOnArrivalDefault == null || c.deathWaypointDeleteOnArrivalDefault;
					case SUPPLY_DROP -> c.hopliteSupplyDropDeleteOnArrivalDefault == null || c.hopliteSupplyDropDeleteOnArrivalDefault;
				};
			}, v -> {
				ModConfig c = WaypointsClient.getConfig();
				if (c == null) return;
				switch (screen.specialStylistKind) {
					case AUTO_PICK -> c.hopliteAutoPickDeleteOnArrivalDefault = v;
					case DEATH -> c.deathWaypointDeleteOnArrivalDefault = v;
					case SUPPLY_DROP -> c.hopliteSupplyDropDeleteOnArrivalDefault = v;
				}
				WaypointsClient.saveConfig();
			})
		);
	}
}







