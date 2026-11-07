package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.LabelPresetColorService;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.WaypointColors;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import com.wwaypoints.render.WaypointOverlayLabelRenderer;
import java.util.List;
import net.minecraft.network.chat.Component;

final class SettingsComposerPresetColorControls {
	private SettingsComposerPresetColorControls() {
	}

	static int addControls(SettingsScreen screen, int y, int rowH, int rowGap) {
		LabelPreset preset = currentPreset(screen);
		if (preset == null) {
			return y;
		}
		LabelPresetColorService.ensureColorOrigin(preset);
		y = firstControlY(y, screen.composerPropsScrollTop);
		ModConfig.DefaultColorRule selected = LabelPresetColorService.normalizedRule(preset);
		UiDropdown<ModConfig.DefaultColorRule> rule = new UiDropdown<>(
			0,
			0,
			10,
			rowH,
			List.of(ModConfig.DefaultColorRule.RANDOM, ModConfig.DefaultColorRule.FIXED),
			selected,
			value -> value == ModConfig.DefaultColorRule.FIXED ? "Fixed" : "Random",
			value -> {
				LabelPreset current = currentPreset(screen);
				if (current == null) return;
				persist(screen, current, value, current.fixedColorRgb, true);
			}
		);
		rule.withDefaultSetting(new DefaultSetting() {
			public boolean differsFromDefault() {
				return LabelPresetColorService.differsFromColorOrigin(currentPreset(screen));
			}
			public void revertToDefault() {
				LabelPreset current = currentPreset(screen);
				if (current != null) persist(screen, current, current.originColorRule, current.originFixedColorRgb, true);
			}
		});
		y = screen.composerAddControlRow(
			y,
			rowH,
			rowGap,
			"Color",
			"Choose how this preset assigns waypoint colors.",
			rule
		);
		if (selected != ModConfig.DefaultColorRule.FIXED) {
			return y;
		}

		int paletteX = screen.composerPropsPanelX + 8;
		int paletteW = Math.max(1, screen.composerPropsPanelW - 16);
		int paletteH = Math.max(18, rowH);
		SettingsContentRows.addRowText(screen, y, "Fixed Color", null, paletteX, paletteW, 12);
		y += 14;
		PresetColorPaletteWidget palette = new PresetColorPaletteWidget(
			paletteX,
			y,
			paletteW,
			paletteH,
			index -> WaypointColors.presetRgb(false, index),
			() -> {
				LabelPreset current = currentPreset(screen);
				return current != null ? current.fixedColorRgb : 0xFFFFFF;
			},
			rgb -> {
				LabelPreset current = currentPreset(screen);
				if (current != null) {
					persist(screen, current, ModConfig.DefaultColorRule.FIXED, rgb, false);
				}
			},
			() -> openCustomPicker(screen)
		);
		screen.composerAddRenderableWidget(palette);
		SettingsComposerPropsCoordinator.registerScrollWidget(screen, palette);
		return y + paletteH + rowGap;
	}

	static int firstControlY(int requestedY, int viewportTop) {
		return Math.max(requestedY, viewportTop);
	}

	private static void openCustomPicker(SettingsScreen screen) {
		LabelPreset preset = currentPreset(screen);
		if (preset == null) return;
		ScreenPopupHost.open(
			screen,
			new HsvColorPickerScreen(screen, Component.literal("Pick Preset Color"), preset.fixedColorRgb, rgb -> {
				LabelPreset current = currentPreset(screen);
				if (current != null) {
					persist(screen, current, ModConfig.DefaultColorRule.FIXED, rgb, false);
				}
			})
		);
	}

	private static void persist(
		SettingsScreen screen,
		LabelPreset preset,
		ModConfig.DefaultColorRule rule,
		int fixedColorRgb,
		boolean rebuild
	) {
		if (preset == null) return;
		if (LabelPresetStore.updatePresetColorPolicy(preset.id, rule, fixedColorRgb)) {
			screen.activeLabelPreset = LabelPresetStore.findById(preset.id);
			WaypointOverlayLabelRenderer.clearSpriteCache();
		}
		if (rebuild) {
			screen.init();
		}
	}

	private static LabelPreset currentPreset(SettingsScreen screen) {
		if (screen == null || screen.detachedStylistActive()) {
			return null;
		}
		if (screen.activeLabelPreset != null) {
			return screen.activeLabelPreset;
		}
		ModConfig cfg = WaypointsClient.getConfig();
		return cfg != null && cfg.activeLabelPresetId != null && !cfg.activeLabelPresetId.isBlank()
			? LabelPresetStore.findById(cfg.activeLabelPresetId)
			: null;
	}
}
