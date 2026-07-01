package com.wwaypoints.client.screen;

import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;

final class SettingsComposerGlobalLayoutControls {
	private SettingsComposerGlobalLayoutControls() {
	}

	static int add(SettingsScreen screen, int y, int rowH, int rowGap, ModConfig cfg, LabelComposition comp) {
		y += 8;
		y = screen.composerAddSectionHeader(y, "Label");
		y = addPresetColorRows(screen, y, rowH, rowGap);
		y = addPresetBlockPropertiesRow(screen, y, rowH, rowGap);
		y += 8;
		y = screen.composerAddControlRow(
			y,
			rowH,
			rowGap,
			"Label height",
			null,
			new RangedFloatSlider(
				0,
				0,
				10,
				rowH,
				() -> cfg.labelEyeOffset,
				v -> {
					cfg.labelEyeOffset = v;
					SettingsComposerChangeCoordinator.save(screen, cfg, comp);
				},
				SettingsScreen.COMPOSER_LABEL_HEIGHT_MIN_BLOCKS,
				SettingsScreen.COMPOSER_LABEL_HEIGHT_MAX_BLOCKS,
				0.1F,
				v -> Component.literal(String.format(Locale.ROOT, "%.1f blocks", v)),
				SettingsScreen.COMPOSER_DEFAULT_LABEL_HEIGHT_BLOCKS,
				true
			)
		);
		y += 8;
		y = screen.composerAddControlRow(
			y,
			rowH,
			rowGap,
			"Fade Range (Blocks)",
			null,
			new UiRangeSlider(
				0,
				0,
				10,
				rowH,
				0.0F,
				10.0F,
				0.1F,
				2.0F,
				() -> cfg.labelFadeStartBlocks != null ? cfg.labelFadeStartBlocks : 0.0F,
				() -> cfg.labelFadeEndBlocks != null ? cfg.labelFadeEndBlocks : 0.0F,
				(start, end) -> {
					cfg.labelFadeStartBlocks = start;
					cfg.labelFadeEndBlocks = end;
					SettingsComposerChangeCoordinator.save(screen, cfg, comp);
				},
				() -> Component.literal(
					String.format(
						Locale.ROOT,
						"%.1f â†’ %.1f blocks",
						cfg.labelFadeStartBlocks != null ? cfg.labelFadeStartBlocks : 0.0F,
						cfg.labelFadeEndBlocks != null ? cfg.labelFadeEndBlocks : 0.0F
					)
				)
			)
		);
		y += 8;
		y = screen.composerAddSectionHeader(y, "Centering");
		y = screen.composerAddControlRow(
			y,
			rowH,
			rowGap,
			"Always Center X",
			null,
			new ComposerSquareToggle(0, 0, rowH, rowH, () -> cfg.labelStylistAlwaysCenterHorizontally, v -> {
				cfg.labelStylistAlwaysCenterHorizontally = v;
				if (v) {
					SettingsComposerChangeCoordinator.centerAllElementKindsX(screen, cfg, comp);
				}
				SettingsComposerChangeCoordinator.save(screen, cfg, comp);
				SettingsComposerCanvasViewport.computeElementRects(screen, cfg, comp);
			})
		);
		return screen.composerAddControlRow(
			y,
			rowH,
			rowGap,
			"Center When Done",
			null,
			new ComposerSquareToggle(0, 0, rowH, rowH, () -> cfg.labelStylistCenterWhenDone, v -> {
				cfg.labelStylistCenterWhenDone = v;
				SettingsComposerChangeCoordinator.save(screen, cfg, comp);
			})
		);
	}

	private static int addPresetColorRows(SettingsScreen screen, int y, int rowH, int rowGap) {
		LabelPreset preset = activeEditablePreset(screen);
		if (preset == null) {
			return y;
		}
		ModConfig.DefaultColorRule selected = preset.colorRule != null && preset.colorRule != ModConfig.DefaultColorRule.INHERIT
			? preset.colorRule
			: ModConfig.DefaultColorRule.RANDOM;
		UiDropdown<ModConfig.DefaultColorRule> colorRule = new UiDropdown<>(
			0,
			0,
			10,
			rowH,
			List.of(ModConfig.DefaultColorRule.FIXED, ModConfig.DefaultColorRule.RANDOM),
			selected,
			value -> value == ModConfig.DefaultColorRule.FIXED ? "Fixed" : "Random",
			value -> {
				LabelPreset current = activeEditablePreset(screen);
				if (current == null) return;
				current.colorRule = value == ModConfig.DefaultColorRule.FIXED ? ModConfig.DefaultColorRule.FIXED : ModConfig.DefaultColorRule.RANDOM;
				current.lastModifiedMs = System.currentTimeMillis();
				LabelPresetStore.save();
				screen.activeLabelPreset = LabelPresetStore.findById(current.id);
				screen.init();
			}
		);
		y = screen.composerAddControlRow(y, rowH, rowGap, "Color rule", null, colorRule);
		if (selected == ModConfig.DefaultColorRule.FIXED) {
			String hex = String.format(Locale.ROOT, "#%06X", preset.fixedColorRgb & 0xFFFFFF);
			UiButton fixedColor = new UiButton(0, 0, 10, rowH, Component.literal(hex), () -> {
				LabelPreset current = activeEditablePreset(screen);
				if (current == null) return;
				ScreenPopupHost.open(screen, new HsvColorPickerScreen(screen, Component.literal("Pick Fixed Color"), current.fixedColorRgb, rgb -> {
					LabelPreset updated = activeEditablePreset(screen);
					if (updated == null) return;
					updated.fixedColorRgb = rgb & 0xFFFFFF;
					updated.lastModifiedMs = System.currentTimeMillis();
					LabelPresetStore.save();
					screen.activeLabelPreset = LabelPresetStore.findById(updated.id);
				}));
			});
			y = screen.composerAddControlRow(y, rowH, rowGap, "Fixed color", null, fixedColor);
		}
		return y;
	}

	private static int addPresetBlockPropertiesRow(SettingsScreen screen, int y, int rowH, int rowGap) {
		LabelPreset preset = activeEditablePreset(screen);
		if (preset == null) {
			return y;
		}
		UiButton blockProperties = new UiButton(0, 0, 10, rowH, Component.literal("Block Properties"), () ->
			ScreenPopupHost.open(screen, new PresetBlockPropertiesScreen(screen, preset.id)),
			true
		);
		return screen.composerAddControlRow(y, rowH, rowGap, "Block Properties", null, blockProperties);
	}

	private static LabelPreset activeEditablePreset(SettingsScreen screen) {
		if (screen == null || screen.detachedStylistActive()) {
			return null;
		}
		LabelPreset preset = screen.activeLabelPreset;
		ModConfig cfg = com.wwaypoints.WaypointsClient.getConfig();
		if (preset == null && cfg != null && cfg.activeLabelPresetId != null && !cfg.activeLabelPresetId.isBlank()) {
			preset = LabelPresetStore.findById(cfg.activeLabelPresetId);
		}
		return preset;
	}
}







