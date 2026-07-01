package com.wwaypoints.client.screen;

import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.preset.LabelPreset;
import java.util.Locale;
import net.minecraft.network.chat.Component;

final class SettingsComposerGlobalLayoutControls {
	private SettingsComposerGlobalLayoutControls() {
	}

	static int add(SettingsScreen screen, int y, int rowH, int rowGap, ModConfig cfg, LabelComposition comp) {
		y += 8;
		y = screen.composerAddSectionHeader(y, "Label");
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
			preset = com.wwaypoints.client.label.preset.LabelPresetStore.findById(cfg.activeLabelPresetId);
		}
		return preset;
	}
}







