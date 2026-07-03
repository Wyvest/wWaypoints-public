package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.Objects;

final class PresetBlockPropertiesScreen extends ScaledModalScreen {
	private final String presetId;
	private ToggleRowWidget blockDisplayToggle;
	private ToggleRowWidget throughWallsToggle;
	private PercentSlider fillOpacitySlider;
	private PercentSlider outlineOpacitySlider;
	private RangedFloatSlider outlineThicknessSlider;
	private AbstractWidget applyButton;

	PresetBlockPropertiesScreen(Screen parent, String presetId) {
		super(parent, Component.literal("Block Properties"), 360, 228, 214);
		this.presetId = presetId;
	}

	@Override
	protected void initModal() {
		LabelPreset preset = preset();
		if (preset == null) {
			closeToParent();
			return;
		}
		int rowH = 22;
		int gap = 8;
		int x = panelX + padding;
		int y = panelY + 34;
		int w = panelWidth - padding * 2;

		blockDisplayToggle = new ToggleRowWidget(x, y, w, rowH, "Block Display", this::blockDisplayEnabled, () -> {
			LabelPreset current = preset();
			if (current == null || LabelPresetStore.isBlockOnlyPreset(current)) return;
			current.blockRender = !current.blockRender;
			save(current);
			refreshState();
		});
		addModalWidget(blockDisplayToggle);
		y += rowH + gap;

		throughWallsToggle = new ToggleRowWidget(x, y, w, rowH, "Render Through Walls", this::renderThroughWalls, () -> {
			LabelPreset current = preset();
			if (current == null) return;
			current.blockThroughWalls = !current.blockThroughWalls;
			save(current);
			refreshState();
		});
		addModalWidget(throughWallsToggle);
		y += rowH + gap;

		fillOpacitySlider = new PercentSlider(x, y, w, rowH,
			() -> effectiveFillOpacity(preset()),
			value -> {
				LabelPreset current = preset();
				if (current == null) return;
				int global = WaypointsClient.getConfig().fillOpacityPercent;
				current.fillOpacityPercent = value == global ? -1 : Mth.clamp(value, 0, 100);
				save(current);
				refreshState();
			},
			value -> Component.literal("Fill Opacity: " + value + "%"),
			WaypointsClient.getConfig().fillOpacityPercent
		);
		addModalWidget(fillOpacitySlider);
		y += rowH + gap;

		outlineOpacitySlider = new PercentSlider(x, y, w, rowH,
			() -> effectiveOutlineOpacity(preset()),
			value -> {
				LabelPreset current = preset();
				if (current == null) return;
				int global = WaypointsClient.getConfig().outlineOpacityPercent;
				current.outlineOpacityPercent = value == global ? -1 : Mth.clamp(value, 0, 100);
				save(current);
				refreshState();
			},
			value -> Component.literal("Outline Opacity: " + value + "%"),
			WaypointsClient.getConfig().outlineOpacityPercent
		);
		addModalWidget(outlineOpacitySlider);
		y += rowH + gap;

		outlineThicknessSlider = new RangedFloatSlider(x, y, w, rowH,
			() -> effectiveOutlineThickness(preset()),
			value -> {
				LabelPreset current = preset();
				if (current == null) return;
				float global = WaypointsClient.getConfig().outlineThickness;
				current.outlineThickness = Math.abs(value - global) < 0.0001f ? null : Mth.clamp(value, 0.0f, 10.0f);
				save(current);
				refreshState();
			},
			0.0f,
			10.0f,
			0.5f,
			value -> WaypointListDisplayText.outlineThicknessLabel(WaypointsClient.getConfig().outlineThickness, value, preset() != null && preset().outlineThickness != null),
			WaypointsClient.getConfig().outlineThickness
		);
		addModalWidget(outlineThicknessSlider);

		int bottomY = panelY + panelHeight - padding - buttonHeight;
		applyButton = new ApplyToAllButton(panelX + padding, bottomY, 170, buttonHeight, Component.literal("Apply to All Presets"), this::applyToAllPresets, SettingsScreen.APPLY_TO_ALL_ICON);
		addModalWidget(applyButton);
		addModalWidget(new UiButton(panelX + panelWidth - padding - 78, bottomY, 78, buttonHeight, Component.literal("Done"), this::closeToParent));
		refreshState();
	}

	@Override
	protected void renderModalContent(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		BlockPropertiesUi.renderDisabledOverlay(this, graphics, blockDisplayEnabled(), throughWallsToggle, outlineThicknessSlider);
	}

	@Override
	protected int modalPanelBackground() {
		return BlockPropertiesUi.MODAL_BG;
	}

	@Override
	protected int modalHeaderBackground() {
		return BlockPropertiesUi.MODAL_HEADER_BG;
	}

	private void refreshState() {
		LabelPreset preset = preset();
		boolean blockEnabled = blockDisplayEnabled();
		boolean blockOnly = LabelPresetStore.isBlockOnlyPreset(preset);
		BlockPropertiesUi.setActive(blockDisplayToggle, !blockOnly, blockEnabled, throughWallsToggle, fillOpacitySlider, outlineOpacitySlider, outlineThicknessSlider);
		if (applyButton != null) {
			applyButton.active = canApplyToAllPresets(preset);
		}
	}

	private LabelPreset preset() {
		return presetId != null ? LabelPresetStore.findById(presetId) : null;
	}

	private boolean blockDisplayEnabled() {
		LabelPreset preset = preset();
		return preset != null && (LabelPresetStore.isBlockOnlyPreset(preset) || preset.blockRender);
	}

	private boolean renderThroughWalls() {
		LabelPreset preset = preset();
		return preset != null && preset.blockThroughWalls;
	}

	private void applyToAllPresets() {
		LabelPreset source = preset();
		if (!canApplyToAllPresets(source)) return;
		for (LabelPreset target : LabelPresetStore.myPresets()) {
			if (target == null || LabelPresetStore.isBlockOnlyPreset(target)) continue;
			target.blockRender = source.blockRender;
			target.blockThroughWalls = source.blockThroughWalls;
			target.fillOpacityPercent = source.fillOpacityPercent;
			target.outlineOpacityPercent = source.outlineOpacityPercent;
			target.outlineThickness = source.outlineThickness;
			target.lastModifiedMs = System.currentTimeMillis();
		}
		LabelPresetStore.save();
		refreshState();
	}

	private static boolean canApplyToAllPresets(LabelPreset source) {
		if (source == null || LabelPresetStore.isBlockOnlyPreset(source)) return false;
		for (LabelPreset target : LabelPresetStore.myPresets()) {
			if (target == null || target == source || Objects.equals(source.id, target.id) || LabelPresetStore.isBlockOnlyPreset(target)) continue;
			if (!blockPropertiesMatch(source, target)) {
				return true;
			}
		}
		return false;
	}

	private static boolean blockPropertiesMatch(LabelPreset source, LabelPreset target) {
		return source.blockRender == target.blockRender
			&& source.blockThroughWalls == target.blockThroughWalls
			&& source.fillOpacityPercent == target.fillOpacityPercent
			&& source.outlineOpacityPercent == target.outlineOpacityPercent
			&& Objects.equals(source.outlineThickness, target.outlineThickness);
	}

	private static int effectiveFillOpacity(LabelPreset preset) {
		int global = WaypointsClient.getConfig().fillOpacityPercent;
		return preset != null && preset.fillOpacityPercent >= 0 ? preset.fillOpacityPercent : global;
	}

	private static int effectiveOutlineOpacity(LabelPreset preset) {
		int global = WaypointsClient.getConfig().outlineOpacityPercent;
		return preset != null && preset.outlineOpacityPercent >= 0 ? preset.outlineOpacityPercent : global;
	}

	private static float effectiveOutlineThickness(LabelPreset preset) {
		float global = WaypointsClient.getConfig().outlineThickness;
		return preset != null && preset.outlineThickness != null && Float.isFinite(preset.outlineThickness) ? preset.outlineThickness : global;
	}

	private static void save(LabelPreset preset) {
		if (preset == null) return;
		preset.lastModifiedMs = System.currentTimeMillis();
		LabelPresetStore.save();
	}
}
