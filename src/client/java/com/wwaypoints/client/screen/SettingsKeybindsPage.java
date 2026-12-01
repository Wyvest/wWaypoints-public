package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import java.util.function.BooleanSupplier;

final class SettingsKeybindsPage {
	private static final int PRESET_NAME_COLOR = 0x78C7FF;

	private SettingsKeybindsPage() {
	}

	static void build(SettingsScreen screen, int startY, int btnH, int rowGap) {
		ModConfig cfg = WaypointsClient.getConfig();
		if (cfg != null) {
			WaypointsClient.syncPresetCreateKeybindings();
			int y = startY;
			y = SettingsContentRows.addHeader(screen, y, "Create wWaypoint");
			for (LabelPreset preset : LabelPresetStore.myPresets()) {
				if (preset == null || preset.id == null) {
					continue;
				}
				String name = LabelPresetStore.displayName(preset);
				KeyMapping mapping = WaypointsClient.getPresetCreateWaypointKey(preset.id);
				String label = name + " Waypoint";
				String description = "Creates a waypoint using the " + name + " preset.";
				Component nameComponent = Component.literal(name).withStyle(style -> style.withColor(PRESET_NAME_COLOR));
				Component labelComponent = Component.empty().append(nameComponent).append(Component.literal(" Waypoint"));
				Component descriptionComponent = Component.literal("Creates a waypoint using the ").append(nameComponent.copy()).append(Component.literal(" preset."));
				y = SettingsContentRows.addStyledKeybindRow(screen, y, btnH, rowGap, label, description, labelComponent, descriptionComponent, mapping);
			}
			y = SettingsContentRows.addSectionSpacer(screen, y, 10);
			y = SettingsContentRows.addHeader(screen, y, "Menus & Utility");
			y = SettingsContentRows.addKeybindRow(screen, y, btnH, rowGap, "Open waypoint menu", "Opens the waypoint list/menu.", WaypointsClient.getOpenWaypointMenuKey());
			y = SettingsContentRows.addKeybindRow(screen, y, btnH, rowGap, "Open settings", "Opens wWaypoints settings.", WaypointsClient.getOpenWaypointSettingsKey());
			y = SettingsContentRows.addKeybindRow(screen, y, btnH, rowGap, "Delete all unlocked Waypoints", "Prompts to delete all unlocked waypoints.", WaypointsClient.getClearUnlockedKey());
			y = SettingsContentRows.addSectionSpacer(screen, y, 10);
			y = SettingsContentRows.addHeader(screen, y, "Hide Waypoints");
			y = SettingsContentRows.addKeybindRow(screen, y, btnH, rowGap, "Keybind", "Cycles through waypoint visibility modes.", WaypointsClient.getHideWaypointsKey());
			y = addCycleOptionsRow(screen, y, btnH, rowGap, cfg);
			if (com.wwaypoints.client.ExtraFeatures.enabled(cfg)) {
				y = SettingsContentRows.addSectionSpacer(screen, y, 10);
				y = SettingsContentRows.addHeaderLink(screen, y, "Extras", SettingsScreen.Page.HOPLITE_EXTRAS);
				y = SettingsContentRows.addKeybindRow(screen, y, btnH, rowGap, "Hold Sneak", "Hold this key to sneak.", screen.minecraftClient().options.keyShift);
				y = SettingsContentRows.addKeybindRow(screen, y, btnH, rowGap, "Toggle Sneak", "Toggles sneak on or off.", WaypointsClient.getToggleSneakKey(), () -> SettingsSearchCoordinator.openToggleSneakOptions(screen));
				SettingsContentRows.addKeybindRow(screen, y, btnH, rowGap, "Disable Sign GUI popup", "Toggles suppressing the Sign GUI popup on or off.", WaypointsClient.getSignGuiPopupToggleKey());
			}
		}
	}

	private static int addCycleOptionsRow(SettingsScreen screen, int y, int rowH, int rowGap, ModConfig cfg) {
		String label = "Cycle Options";
		String description = "Press the keybind to cycle through these options from left to right.";
		if (!screen.matchesSearchRow(label, description)) {
			return y;
		}
		y = screen.flushSearchHeaders(y);
		SettingsContentLayout.RowLayout layout = SettingsContentLayout.rowLayout(
			screen.searchFilterMode, screen.panelLeft(), screen.panelRight(), screen.panelWidth(), 0, false
		);
		int innerX = layout.innerX();
		int innerW = layout.innerW();
		BooleanSupplier enabled = () -> {
			KeyMapping mapping = WaypointsClient.getHideWaypointsKey();
			return mapping != null && !mapping.isUnbound();
		};
		screen.searchRowTextAllowed = true;
		int extra = SettingsContentRows.addRowText(screen, y, label, description, innerX, Math.max(1, innerW - SettingsRowReverts.LABEL_SPACE),
			UiTheme.text(), UiTheme.textSubtle(), rowH, null, enabled);
		screen.searchRowTextAllowed = false;

		int editorY = y + rowH + extra + 4;
		HideWaypointCycleEditor cycleEditor = new HideWaypointCycleEditor(innerX, editorY, innerW, 58, cfg);
		screen.addSettingsWidget(cycleEditor);
		SettingsContentRows.bindContentWidgetActive(screen, cycleEditor, enabled);
		SettingsRowReverts.add(screen, cycleEditor, label);
		if (screen.searchFilterMode) {
			String meta = screen.currentSearchMetaLine();
			screen.addSearchJumpTarget(meta, label, innerX, y, innerW, cycleEditor.getY() + cycleEditor.getHeight() - y);
		} else if (screen.matchesJumpHighlight(label)) {
			screen.setJumpHighlightBounds(innerX - 6, y - 3, innerW + 12, cycleEditor.getY() + cycleEditor.getHeight() - y + 6);
		}
		return cycleEditor.getY() + cycleEditor.getHeight() + rowGap + screen.searchResultExtraGap();
	}
}
