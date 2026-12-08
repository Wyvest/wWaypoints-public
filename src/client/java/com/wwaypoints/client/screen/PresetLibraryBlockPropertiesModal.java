package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;


final class PresetLibraryBlockPropertiesModal {
	private static final int WIDTH = BlockPropertiesUi.WIDTH;
	private static final int HEIGHT = BlockPropertiesUi.PRESET_HEIGHT;
	private static final int PADDING = BlockPropertiesUi.PADDING;
	private static final int BUTTON_HEIGHT = 20;

	static final class State {
		final BlockPropertiesEditSession edits = new BlockPropertiesEditSession();
		final java.util.List<SettingsRevertButton> resets = new java.util.ArrayList<>();
		LabelPreset preset;
		long openedAtMs;
		BlockPropertiesToggle blockDisplayToggle;
		BlockPropertiesToggle throughWallsToggle;
		PercentSlider fillOpacitySlider;
		PercentSlider outlineOpacitySlider;
		RangedFloatSlider outlineThicknessSlider;
		AbstractWidget applyButton;
		UiButton doneButton;
		UiTextureButton closeButton;

		boolean active() {
			return preset != null;
		}

		void clear() {
			edits.finish();
			resets.clear();
			preset = null;
			openedAtMs = 0L;
			blockDisplayToggle = null;
			throughWallsToggle = null;
			fillOpacitySlider = null;
			outlineOpacitySlider = null;
			outlineThicknessSlider = null;
			applyButton = null;
			doneButton = null;
			closeButton = null;
		}
	}

	private PresetLibraryBlockPropertiesModal() {
	}

	static void open(PresetLibraryScreen screen, LabelPreset preset) {
		if (screen == null || preset == null || preset.id == null) {
			return;
		}
		screen.blockPropertiesModal.preset = preset;
		screen.blockPropertiesModal.openedAtMs = System.currentTimeMillis();
		screen.init();
	}

	static void close(PresetLibraryScreen screen) {
		if (screen == null) {
			return;
		}
		screen.blockPropertiesModal.clear();
		screen.init();
	}

	static void init(PresetLibraryScreen screen) {
		LabelPreset preset = preset(screen);
		if (screen == null || preset == null) {
			return;
		}
		screen.addLibraryWidget(new RenderCallbackWidget(
			screen.embeddedMode ? screen.modalViewportX : screen.panelX,
			screen.embeddedMode ? screen.modalViewportY : screen.panelY,
			screen.embeddedMode ? screen.modalViewportW : screen.panelW,
			screen.embeddedMode ? screen.modalViewportH : screen.panelH,
			(graphics, mouseX, mouseY, delta) -> render(screen, graphics, screen.renderMouseX, screen.renderMouseY)
		));

		int rowH = BlockPropertiesUi.ROW_HEIGHT;
		int gap = BlockPropertiesUi.ROW_GAP;
		int x = modalX(screen) + PADDING;
		int y = modalY(screen) + BlockPropertiesUi.CONTENT_TOP;
		int w = modalW(screen) - PADDING * 2;

		State state = screen.blockPropertiesModal;
		state.resets.clear();
		state.closeButton = BlockPropertiesUi.closeButton(modalX(screen), modalY(screen), modalW(screen), () -> close(screen));
		screen.addLibraryWidget(state.closeButton);
		state.blockDisplayToggle = BlockPropertiesUi.toggle(x, y, "Block Display", () -> blockDisplayEnabled(screen), () -> {
			LabelPreset current = preset(screen);
			if (current == null || LabelPresetStore.isBlockOnlyPreset(current)) {
				return;
			}
			current.blockRender = !current.blockRender;
			screen.blockPropertiesModal.edits.save(current);
			refresh(screen);
		}).withDefault(() -> PresetBlockPropertiesActions.DEFAULT_BLOCK_DISPLAY);
		BlockPropertiesUi.addPresetBlockDisplayRow(widget -> addRowWidget(screen, widget), state.blockDisplayToggle, x, y, w, LabelPresetStore.isBlockOnlyPreset(preset));
		y += rowH + gap;

		state.throughWallsToggle = BlockPropertiesUi.toggle(x, y, "Render Through Walls", () -> renderThroughWalls(screen), () -> {
			LabelPreset current = preset(screen);
			if (current == null) {
				return;
			}
			current.blockThroughWalls = !current.blockThroughWalls;
			screen.blockPropertiesModal.edits.save(current);
			refresh(screen);
		}).withDefault(() -> PresetBlockPropertiesActions.DEFAULT_THROUGH_WALLS);
		BlockPropertiesUi.addRow(widget -> addRowWidget(screen, widget), state.throughWallsToggle, x, y, w, "Through Walls", "Show highlights behind blocks.");
		y += rowH + gap;

		state.fillOpacitySlider = new PercentSlider(
			x,
			y,
			w,
			rowH,
			() -> effectiveFillOpacity(preset(screen)),
			value -> {
				LabelPreset current = preset(screen);
				if (current == null) {
					return;
				}
				int global = WaypointsClient.getConfig().fillOpacityPercent;
				current.fillOpacityPercent = value == global ? -1 : Mth.clamp(value, 0, 100);
				screen.blockPropertiesModal.edits.save(current);
				refresh(screen);
			},
			value -> Component.literal(value + "%"),
			WaypointsClient.getConfig().fillOpacityPercent
		);
		BlockPropertiesUi.addRow(widget -> addRowWidget(screen, widget), state.fillOpacitySlider, x, y, w, "Fill Opacity", "Block fill transparency.");
		y += rowH + gap;

		state.outlineOpacitySlider = new PercentSlider(
			x,
			y,
			w,
			rowH,
			() -> effectiveOutlineOpacity(preset(screen)),
			value -> {
				LabelPreset current = preset(screen);
				if (current == null) {
					return;
				}
				int global = WaypointsClient.getConfig().outlineOpacityPercent;
				current.outlineOpacityPercent = value == global ? -1 : Mth.clamp(value, 0, 100);
				screen.blockPropertiesModal.edits.save(current);
				refresh(screen);
			},
			value -> Component.literal(value + "%"),
			WaypointsClient.getConfig().outlineOpacityPercent
		);
		BlockPropertiesUi.addRow(widget -> addRowWidget(screen, widget), state.outlineOpacitySlider, x, y, w, "Outline Opacity", "Block edge transparency.");
		y += rowH + gap;

		state.outlineThicknessSlider = new RangedFloatSlider(
			x,
			y,
			w,
			rowH,
			() -> effectiveOutlineThickness(preset(screen)),
			value -> {
				LabelPreset current = preset(screen);
				if (current == null) {
					return;
				}
				float global = WaypointsClient.getConfig().outlineThickness;
				current.outlineThickness = Math.abs(value - global) < 0.0001f ? null : Mth.clamp(value, 0.0f, 10.0f);
				screen.blockPropertiesModal.edits.save(current);
				refresh(screen);
			},
			0.0f,
			10.0f,
			0.5f,
			value -> BlockPropertiesUi.thicknessLabel(value, preset(screen) != null && preset(screen).outlineThickness != null),
			WaypointsClient.getConfig().outlineThickness
		);
		BlockPropertiesUi.addRow(widget -> addRowWidget(screen, widget), state.outlineThicknessSlider, x, y, w, "Outline Thickness", "Block edge width.");

		int bottomY = modalY(screen) + modalH(screen) - PADDING - BUTTON_HEIGHT;
		state.applyButton = new ApplyToAllButton(modalX(screen) + PADDING, bottomY, 170, BUTTON_HEIGHT, Component.literal("Apply to All Presets"), () -> applyToAllPresets(screen), SettingsScreen.APPLY_TO_ALL_ICON);
		screen.addLibraryWidget(state.applyButton);
		state.doneButton = new UiButton(
			modalX(screen) + modalW(screen) - PADDING - 78,
			bottomY,
			78,
			BUTTON_HEIGHT,
			Component.literal("Done"),
			() -> close(screen)
		);
		screen.addLibraryWidget(state.doneButton);
		refresh(screen);
	}

	private static void addRowWidget(PresetLibraryScreen screen, AbstractWidget widget) {
		if (widget instanceof SettingsRevertButton reset) {
			screen.blockPropertiesModal.resets.add(reset);
			screen.myPresetTooltips.put(reset, "Reset to default");
		}
		screen.addLibraryWidget(widget);
	}

	static boolean contains(PresetLibraryScreen screen, double mouseX, double mouseY) {
		return screen != null
			&& mouseX >= modalX(screen)
			&& mouseX <= modalX(screen) + modalW(screen)
			&& mouseY >= modalY(screen)
			&& mouseY <= modalY(screen) + modalH(screen);
	}

	static void refresh(PresetLibraryScreen screen) {
		LabelPreset preset = preset(screen);
		boolean blockEnabled = blockDisplayEnabled(screen);
		boolean blockOnly = LabelPresetStore.isBlockOnlyPreset(preset);
		BlockPropertiesUi.setActive(
			screen.blockPropertiesModal.blockDisplayToggle,
			!blockOnly,
			blockEnabled,
			screen.blockPropertiesModal.throughWallsToggle,
			screen.blockPropertiesModal.fillOpacitySlider,
			screen.blockPropertiesModal.outlineOpacitySlider,
			screen.blockPropertiesModal.outlineThicknessSlider
		);
		if (screen.blockPropertiesModal.applyButton != null) {
			screen.blockPropertiesModal.applyButton.active = canApplyToAllPresets(preset);
		}
	}

	static boolean mouseClicked(PresetLibraryScreen screen, net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		if (screen == null || event == null || !screen.blockPropertiesModal.active()) {
			return false;
		}
		for (SettingsRevertButton reset : screen.blockPropertiesModal.resets) {
			if (com.wwaypoints.client.compat.InputCompat.mouseClicked(reset, event, doubleClick)) {
				screen.setFocused(reset);
				return true;
			}
		}
		for (AbstractWidget widget : modalWidgetsInClickOrder(screen)) {
			boolean slider = widget instanceof PercentSlider || widget instanceof RangedFloatSlider;
			if (slider && widget.active && widget.isMouseOver(event.x(), event.y()) && event.button() == 0) screen.blockPropertiesModal.edits.begin();
			if (widget != null && com.wwaypoints.client.compat.InputCompat.mouseClicked(widget, event, doubleClick)) {
				screen.setFocused(widget);
				if (event.button() == 0) screen.setDragging(true);
				return true;
			}
		}
		return contains(screen, event.x(), event.y());
	}

	private static void render(PresetLibraryScreen screen, GuiGraphics graphics, int mouseX, int mouseY) {
		com.wwaypoints.client.compat.GuiCompat.beginOverlay(graphics);
		int dimAlpha = 0x68;
		int dimX = screen.embeddedMode ? screen.modalViewportX : screen.panelX;
		int dimY = screen.embeddedMode ? screen.modalViewportY : screen.panelY;
		int dimW = screen.embeddedMode ? screen.modalViewportW : screen.panelW;
		int dimH = screen.embeddedMode ? screen.modalViewportH : screen.panelH;
		graphics.fill(dimX, dimY, dimX + dimW, dimY + dimH, dimAlpha << 24);
		int x = modalX(screen);
		int y = modalY(screen);
		int w = modalW(screen);
		int h = modalH(screen);
		graphics.fill(x - 6, y - 6, x + w + 6, y + h + 6, 0x30000000);
		graphics.fill(x, y, x + w, y + h, BlockPropertiesUi.MODAL_BG());
		com.wwaypoints.client.compat.GuiCompat.renderOutline(graphics, x, y, w, h, UiTheme.panelBorder());
		graphics.fill(x, y, x + w, y + 24, BlockPropertiesUi.MODAL_HEADER_BG());
		graphics.drawString(screen.uiFont(), Component.literal("Block Properties"), x + PADDING, y + 8, UiTheme.text(), false);
		BlockPropertiesUi.renderChrome(graphics, x, y, w, h);
	}

	private static LabelPreset preset(PresetLibraryScreen screen) {
		if (screen == null || screen.blockPropertiesModal.preset == null) {
			return null;
		}
		String id = screen.blockPropertiesModal.preset.id;
		LabelPreset current = id != null ? LabelPresetStore.findById(id) : null;
		return current != null ? current : screen.blockPropertiesModal.preset;
	}

	private static boolean blockDisplayEnabled(PresetLibraryScreen screen) {
		LabelPreset preset = preset(screen);
		return preset != null && (LabelPresetStore.isBlockOnlyPreset(preset) || preset.blockRender);
	}

	private static boolean renderThroughWalls(PresetLibraryScreen screen) {
		LabelPreset preset = preset(screen);
		return preset != null && preset.blockThroughWalls;
	}

	private static void applyToAllPresets(PresetLibraryScreen screen) {
		if (PresetBlockPropertiesActions.apply(preset(screen), LabelPresetStore.myPresets(), WaypointsClient.getConfig())) LabelPresetStore.save();
		refresh(screen);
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

	private static AbstractWidget[] modalWidgetsInClickOrder(PresetLibraryScreen screen) {
		State state = screen.blockPropertiesModal;
		return new AbstractWidget[] {
			state.closeButton,
			state.doneButton,
			state.applyButton,
			state.outlineThicknessSlider,
			state.outlineOpacitySlider,
			state.fillOpacitySlider,
			state.throughWallsToggle,
			state.blockDisplayToggle
		};
	}

	private static int modalW(PresetLibraryScreen screen) {
		int basis = screen.embeddedMode ? screen.modalViewportW : screen.panelW;
		return Math.min(WIDTH, Math.max(320, basis - 80));
	}

	private static int modalH(PresetLibraryScreen screen) {
		return HEIGHT;
	}

	private static int modalX(PresetLibraryScreen screen) {
		int basisX = screen.embeddedMode ? screen.modalViewportX : screen.panelX;
		int basisW = screen.embeddedMode ? screen.modalViewportW : screen.panelW;
		return basisX + (basisW - modalW(screen)) / 2;
	}

	private static int modalY(PresetLibraryScreen screen) {
		int basisY = screen.embeddedMode ? screen.modalViewportY : screen.panelY;
		int basisH = screen.embeddedMode ? screen.modalViewportH : screen.panelH;
		return basisY + (basisH - modalH(screen)) / 2;
	}
}
