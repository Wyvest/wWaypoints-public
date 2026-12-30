package com.wwaypoints.client.screen;

import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.label.compose.LabelComposition;
import java.util.Locale;
import net.minecraft.network.chat.Component;

final class SettingsComposerGlobalLayoutControls {
	private SettingsComposerGlobalLayoutControls() {
	}

	static int add(SettingsScreen screen, int y, int rowH, int rowGap, ModConfig cfg, LabelComposition comp) {
		var defaults = SettingsComposerDefaults.forScreen(screen).globals();
		Runnable beginDrag = () -> SettingsComposerChangeCoordinator.beginUndoTransaction(screen, cfg);
		Runnable endDrag = () -> SettingsComposerChangeCoordinator.endUndoTransaction(screen, cfg);
		y += 8;
		y = screen.composerAddSectionHeader(y, "Label");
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
				defaults.labelEyeOffset,
				true
			).withLifecycle(beginDrag, endDrag)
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
						"%.1f \u2192 %.1f blocks",
						cfg.labelFadeStartBlocks != null ? cfg.labelFadeStartBlocks : 0.0F,
						cfg.labelFadeEndBlocks != null ? cfg.labelFadeEndBlocks : 0.0F
					)
				),
				() -> defaults.labelFadeStartBlocks,
				() -> defaults.labelFadeEndBlocks
			).withLifecycle(beginDrag, endDrag)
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
					SettingsComposerTransformModel.centerCompositionBounds(
						comp,
						() -> screen.composerLayout(cfg, comp),
						true,
						false,
						() -> SettingsComposerCanvasViewport.computeElementRects(screen, cfg, comp)
					);
				}
				SettingsComposerChangeCoordinator.save(screen, cfg, comp);
				SettingsComposerCanvasViewport.computeElementRects(screen, cfg, comp);
			}).withDefault(defaults.alwaysCenterHorizontally)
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
			}).withDefault(defaults.centerWhenDone)
		);
	}
}







