package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;


final class PresetBlockPropertiesScreen extends ScaledModalScreen {
	private final String presetId;
	private final BlockPropertiesEditSession edits = new BlockPropertiesEditSession();
	private BlockPropertiesToggle blockDisplayToggle;
	private BlockPropertiesToggle throughWallsToggle;
	private PercentSlider fillOpacitySlider;
	private PercentSlider outlineOpacitySlider;
	private RangedFloatSlider outlineThicknessSlider;
	private AbstractWidget applyButton;

	PresetBlockPropertiesScreen(Screen parent, String presetId) {
		super(parent, Component.literal("Block Properties"), BlockPropertiesUi.WIDTH, BlockPropertiesUi.PRESET_HEIGHT, BlockPropertiesUi.PRESET_HEIGHT);
		this.presetId = presetId;
	}

	String nativePresetId() { return presetId; }

	@Override
	protected void initModal() {
		edits.finish();
		LabelPreset preset = preset();
		if (preset == null) {
			closeToParent();
			return;
		}
		padding = BlockPropertiesUi.PADDING;
		addModalWidget(BlockPropertiesUi.closeButton(panelX, panelY, panelWidth, this::closeToParent));
		int rowH = BlockPropertiesUi.ROW_HEIGHT;
		int gap = BlockPropertiesUi.ROW_GAP;
		int x = panelX + padding;
		int y = panelY + BlockPropertiesUi.CONTENT_TOP;
		int w = panelWidth - padding * 2;

		blockDisplayToggle = BlockPropertiesUi.toggle(x, y, "Block Display", this::blockDisplayEnabled, () -> {
			LabelPreset current = preset();
			if (current == null || LabelPresetStore.isBlockOnlyPreset(current)) return;
			current.blockRender = !current.blockRender;
			edits.save(current);
			refreshState();
		}).withDefault(() -> PresetBlockPropertiesActions.DEFAULT_BLOCK_DISPLAY);
		BlockPropertiesUi.addPresetBlockDisplayRow(this::addModalWidget, blockDisplayToggle, x, y, w, LabelPresetStore.isBlockOnlyPreset(preset));
		y += rowH + gap;

		throughWallsToggle = BlockPropertiesUi.toggle(x, y, "Render Through Walls", this::renderThroughWalls, () -> {
			LabelPreset current = preset();
			if (current == null) return;
			current.blockThroughWalls = !current.blockThroughWalls;
			edits.save(current);
			refreshState();
		}).withDefault(() -> PresetBlockPropertiesActions.DEFAULT_THROUGH_WALLS);
		BlockPropertiesUi.addRow(this::addModalWidget, throughWallsToggle, x, y, w, "Through Walls", "Show highlights behind blocks.");
		y += rowH + gap;

		fillOpacitySlider = new PercentSlider(x, y, w, rowH,
			() -> effectiveFillOpacity(preset()),
			value -> {
				LabelPreset current = preset();
				if (current == null) return;
				int global = WaypointsClient.getConfig().fillOpacityPercent;
				current.fillOpacityPercent = value == global ? -1 : Mth.clamp(value, 0, 100);
				edits.save(current);
				refreshState();
			},
			value -> Component.literal(value + "%"),
			WaypointsClient.getConfig().fillOpacityPercent
		);
		BlockPropertiesUi.addRow(this::addModalWidget, fillOpacitySlider, x, y, w, "Fill Opacity", "Block fill transparency.");
		y += rowH + gap;

		outlineOpacitySlider = new PercentSlider(x, y, w, rowH,
			() -> effectiveOutlineOpacity(preset()),
			value -> {
				LabelPreset current = preset();
				if (current == null) return;
				int global = WaypointsClient.getConfig().outlineOpacityPercent;
				current.outlineOpacityPercent = value == global ? -1 : Mth.clamp(value, 0, 100);
				edits.save(current);
				refreshState();
			},
			value -> Component.literal(value + "%"),
			WaypointsClient.getConfig().outlineOpacityPercent
		);
		BlockPropertiesUi.addRow(this::addModalWidget, outlineOpacitySlider, x, y, w, "Outline Opacity", "Block edge transparency.");
		y += rowH + gap;

		outlineThicknessSlider = new RangedFloatSlider(x, y, w, rowH,
			() -> effectiveOutlineThickness(preset()),
			value -> {
				LabelPreset current = preset();
				if (current == null) return;
				float global = WaypointsClient.getConfig().outlineThickness;
				current.outlineThickness = Math.abs(value - global) < 0.0001f ? null : Mth.clamp(value, 0.0f, 10.0f);
				edits.save(current);
				refreshState();
			},
			0.0f,
			10.0f,
			0.5f,
			value -> BlockPropertiesUi.thicknessLabel(value, preset() != null && preset().outlineThickness != null),
			WaypointsClient.getConfig().outlineThickness
		);
		BlockPropertiesUi.addRow(this::addModalWidget, outlineThicknessSlider, x, y, w, "Outline Thickness", "Block edge width.");

		int bottomY = panelY + panelHeight - padding - buttonHeight;
		applyButton = new ApplyToAllButton(panelX + padding, bottomY, 170, buttonHeight, Component.literal("Apply to All Presets"), this::applyToAllPresets, SettingsScreen.APPLY_TO_ALL_ICON);
		addModalWidget(applyButton);
		addModalWidget(new UiButton(panelX + panelWidth - padding - 78, bottomY, 78, buttonHeight, Component.literal("Done"), this::closeToParent));
		refreshState();
	}

	@Override
	protected void renderModalContent(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		BlockPropertiesUi.renderChrome(graphics, panelX, panelY, panelWidth, panelHeight);
	}

	@Override
	protected void renderModalOverlay(GuiGraphics graphics, int mouseX, int mouseY) {
		if (getFocused() instanceof AbstractWidget widget && widget.active && widget.isFocused()
			&& (widget == fillOpacitySlider || widget == outlineOpacitySlider || widget == outlineThicknessSlider)) {
			com.wwaypoints.client.compat.GuiCompat.renderOutline(graphics,
				widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight(), UiTheme.ACCENT);
		}
	}

	@Override
	protected void renderScreenOverlay(GuiGraphics graphics, int mouseX, int mouseY) {
		if (blockDisplayToggle != null) blockDisplayToggle.renderLockTooltip(graphics, font,
			(int)Math.round(mouseX / screenScale), (int)Math.round(mouseY / screenScale), mouseX, mouseY);
	}

	@Override
	protected int minimumLayoutWidth() { return BlockPropertiesUi.WIDTH + 24; }

	@Override
	protected int minimumLayoutHeight() { return preferredPanelHeight + 24; }

	@Override
	protected void renderModalHeaderTitle(GuiGraphics graphics) {
		graphics.drawString(font, title, panelX + padding,
			UiRenderUtil.centeredTextY(panelY, PANEL_HEADER_HEIGHT, font.lineHeight), UiTheme.TEXT, false);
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
		if (PresetBlockPropertiesActions.apply(preset(), LabelPresetStore.myPresets(), WaypointsClient.getConfig())) LabelPresetStore.save();
		refreshState();
	}

	private static boolean canApplyToAllPresets(LabelPreset source) {
		return PresetBlockPropertiesActions.canApply(source, LabelPresetStore.myPresets(), WaypointsClient.getConfig());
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

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		if (event != null && event.button() == 0) {
			for (AbstractWidget slider : new AbstractWidget[]{fillOpacitySlider, outlineOpacitySlider, outlineThicknessSlider}) {
				if (slider != null && slider.active && slider.isMouseOver(event.x() / screenScale, event.y() / screenScale)) {
					edits.begin();
					break;
				}
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
		boolean handled = super.mouseReleased(event);
		if (event != null && event.button() == 0) edits.finish();
		return handled;
	}

	@Override
	public void removed() {
		edits.finish();
		super.removed();
	}
}
