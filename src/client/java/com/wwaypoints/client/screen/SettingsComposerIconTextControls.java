package com.wwaypoints.client.screen;

import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.WaypointIconDropdownService;
import com.wwaypoints.client.WaypointIcons;
import com.wwaypoints.client.label.compose.ElementStyle;
import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.client.label.compose.LabelComposition;
import java.util.List;
import net.minecraft.network.chat.Component;

final class SettingsComposerIconTextControls {
	private SettingsComposerIconTextControls() {
	}

	static int add(
		SettingsScreen screen,
		int y,
		int rowH,
		int rowGap,
		ModConfig cfg,
		LabelComposition comp,
		IconElement icon,
		ElementStyle style
	) {
		var defaults = SettingsComposerDefaults.forScreen(screen);
		y += 6;
		y = screen.composerAddSectionHeader(y, "Text");
		y = screen.composerAddControlRow(
			y,
			rowH,
			rowGap,
			"Icon source",
			null,
			new UiDropdown<>(
				0,
				0,
				10,
				rowH,
				List.of(IconElement.Source.FIRST_LETTER, IconElement.Source.BLOCK, IconElement.Source.CUSTOM),
				icon.source,
				v -> switch (v) {
					case BLOCK -> "Block";
					case CUSTOM -> "Custom";
					default -> "Initial";
				},
				v -> {
					IconElement.Source next = v != null ? v : IconElement.Source.FIRST_LETTER;
					IconElement.Source previous = icon.source != null ? icon.source : IconElement.Source.FIRST_LETTER;
					icon.source = next;
					icon.iconId = WaypointIconDropdownService.iconIdAfterSourceChange(
						previous,
						next,
						icon.iconId,
						WaypointIcons.DEFAULT_BLOCK_ICON_ID,
						WaypointIcons::isDefaultBlockIcon
					);
					SettingsComposerChangeCoordinator.save(screen, cfg, comp);
					screen.init();
				}
			).withDefault(defaults.icon().source)
		);
		if (icon.source == IconElement.Source.BLOCK) {
			UiIconButton iconPicker = new UiIconButton(
				0,
				0,
				10,
				rowH,
				() -> {
					String current = icon.iconId != null && !icon.iconId.isBlank() ? icon.iconId : WaypointIcons.DEFAULT_BLOCK_ICON_ID;
					ScreenPopupHost.open(screen, new IconPickerScreen(screen, id -> {
						icon.iconId = id;
						SettingsComposerChangeCoordinator.save(screen, cfg, comp);
					}, false, current));
				},
				() -> icon.iconId != null && !icon.iconId.isBlank() ? icon.iconId : WaypointIcons.DEFAULT_BLOCK_ICON_ID,
				() -> Component.literal(WaypointIcons.displayName(icon.iconId != null && !icon.iconId.isBlank() ? icon.iconId : WaypointIcons.DEFAULT_BLOCK_ICON_ID))
			);
			y = screen.composerAddControlRow(y, rowH, rowGap, "Block icon", null, iconPicker);
		} else if (icon.source == IconElement.Source.CUSTOM) {
			UiButton customPicker = new UiButton(
				0,
				0,
				10,
				rowH,
				Component.literal(icon.customIconFile != null && !icon.customIconFile.isBlank() ? icon.customIconFile : "(none)"),
				() -> {
					String current = icon.customIconFile != null ? icon.customIconFile : "";
					ScreenPopupHost.open(screen, new CustomIconPickerScreen(screen, name -> {
						icon.customIconFile = name != null ? name : "";
						SettingsComposerChangeCoordinator.save(screen, cfg, comp);
					}, current));
				}
			);
			y = screen.composerAddControlRow(y, rowH, rowGap, "Custom icon", null, customPicker);
		} else {
			y = screen.composerAddControlRow(y, rowH, rowGap, "Text Shadow", null, new ComposerSquareToggle(0, 0, rowH, rowH, () -> style.shadowEnabled, v -> {
				style.shadowEnabled = v;
				if (v) {
					style.shadowOpacityPercent = 70;
				}
				SettingsComposerChangeCoordinator.save(screen, cfg, comp);
			}).withDefault(defaults.style("icon").shadowEnabled));
			y = screen.composerAddControlRow(
				y, rowH, rowGap, "Capitalize", null, new ComposerSquareToggle(0, 0, rowH, rowH, () -> icon.capitalizeInitial, v -> {
					icon.capitalizeInitial = v;
					SettingsComposerChangeCoordinator.save(screen, cfg, comp);
				}).withDefault(defaults.icon().capitalizeInitial)
			);
			y = screen.composerAddControlRow(
				y, rowH, rowGap, "Square BG", null, new ComposerSquareToggle(0, 0, rowH, rowH, () -> icon.squareBackground, v -> {
					icon.squareBackground = v;
					SettingsComposerChangeCoordinator.save(screen, cfg, comp);
				}).withDefault(defaults.icon().squareBackground)
			);
		}
		return y;
	}
}







