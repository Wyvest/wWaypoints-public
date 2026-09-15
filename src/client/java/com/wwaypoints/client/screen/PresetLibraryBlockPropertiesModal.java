package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.Objects;

final class PresetLibraryBlockPropertiesModal {
	private static final int WIDTH = 360;
	private static final int HEIGHT = 228;
	private static final int PADDING = 10;
	private static final int BUTTON_HEIGHT = 20;

	static final class State {
		LabelPreset preset;
		long openedAtMs;
		ToggleRowWidget blockDisplayToggle;
		ToggleRowWidget throughWallsToggle;
		PercentSlider fillOpacitySlider;
		PercentSlider outlineOpacitySlider;
		RangedFloatSlider outlineThicknessSlider;
		AbstractWidget applyButton;
		UiButton doneButton;

		boolean active() {
			return preset != null;
		}

		void clear() {
			preset = null;
			openedAtMs = 0L;
			blockDisplayToggle = null;
			throughWallsToggle = null;
			fillOpacitySlider = null;
			outlineOpacitySlider = null;
			outlineThicknessSlider = null;
			applyButton = null;
			doneButton = null;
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

		int rowH = 22;
		int gap = 8;
		int x = modalX(screen) + PADDING;
		int y = modalY(screen) + 34;
		int w = modalW(screen) - PADDING * 2;

		State state = screen.blockPropertiesModal;
		state.blockDisplayToggle = new ToggleRowWidget(x, y, w, rowH, "Block Display", () -> blockDisplayEnabled(screen), () -> {
			LabelPreset current = preset(screen);
			if (current == null || LabelPresetStore.isBlockOnlyPreset(current)) {
				return;
			}
			current.blockRender = !current.blockRender;
			save(current);
			refresh(screen);
		});
		screen.addLibraryWidget(state.blockDisplayToggle);
		y += rowH + gap;

		state.throughWallsToggle = new ToggleRowWidget(x, y, w, rowH, "Render Through Walls", () -> renderThroughWalls(screen), () -> {
			LabelPreset current = preset(screen);
			if (current == null) {
				return;
			}
			current.blockThroughWalls = !current.blockThroughWalls;
			save(current);
			refresh(screen);
		});
		screen.addLibraryWidget(state.throughWallsToggle);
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
				save(current);
				refresh(screen);
			},
			value -> Component.literal("Fill Opacity: " + value + "%"),
			WaypointsClient.getConfig().fillOpacityPercent
		);
		screen.addLibraryWidget(state.fillOpacitySlider);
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
				save(current);
				refresh(screen);
			},
			value -> Component.literal("Outline Opacity: " + value + "%"),
			WaypointsClient.getConfig().outlineOpacityPercent
		);
		screen.addLibraryWidget(state.outlineOpacitySlider);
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
				save(current);
				refresh(screen);
			},
			0.0f,
			10.0f,
			0.5f,
			value -> WaypointListDisplayText.outlineThicknessLabel(WaypointsClient.getConfig().outlineThickness, value, preset(screen) != null && preset(screen).outlineThickness != null),
			WaypointsClient.getConfig().outlineThickness
		);
		screen.addLibraryWidget(state.outlineThicknessSlider);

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
		for (AbstractWidget widget : modalWidgetsInClickOrder(screen)) {
			if (widget != null && com.wwaypoints.client.compat.InputCompat.mouseClicked(widget, event, doubleClick)) {
				screen.setFocused(widget);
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
		graphics.fill(x, y, x + w, y + h, BlockPropertiesUi.MODAL_BG);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(graphics, x, y, w, h, UiTheme.PANEL_BORDER);
		graphics.fill(x, y, x + w, y + 24, BlockPropertiesUi.MODAL_HEADER_BG);
		graphics.drawCenteredString(screen.uiFont(), Component.literal("Block Properties"), x + w / 2, y + 8, UiTheme.TEXT);
		renderDisabledOverlay(screen, graphics);
	}

	private static void renderDisabledOverlay(PresetLibraryScreen screen, GuiGraphics graphics) {
		if (blockDisplayEnabled(screen)) {
			return;
		}
		int x = modalX(screen) + PADDING;
		int y = screen.blockPropertiesModal.throughWallsToggle != null ? screen.blockPropertiesModal.throughWallsToggle.getY() - 3 : modalY(screen) + 64;
		int h = screen.blockPropertiesModal.outlineThicknessSlider != null
			? screen.blockPropertiesModal.outlineThicknessSlider.getY() + screen.blockPropertiesModal.outlineThicknessSlider.getHeight() + 3 - y
			: 96;
		graphics.fill(x - 2, y, x + modalW(screen) - PADDING * 2 + 2, y + h, 0x30000000);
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
		LabelPreset source = preset(screen);
		if (!canApplyToAllPresets(source)) {
			return;
		}
		for (LabelPreset target : LabelPresetStore.myPresets()) {
			if (target == null || LabelPresetStore.isBlockOnlyPreset(target)) {
				continue;
			}
			target.blockRender = source.blockRender;
			target.blockThroughWalls = source.blockThroughWalls;
			target.fillOpacityPercent = source.fillOpacityPercent;
			target.outlineOpacityPercent = source.outlineOpacityPercent;
			target.outlineThickness = source.outlineThickness;
			target.lastModifiedMs = System.currentTimeMillis();
		}
		LabelPresetStore.save();
		refresh(screen);
	}

	private static boolean canApplyToAllPresets(LabelPreset source) {
		if (source == null || LabelPresetStore.isBlockOnlyPreset(source)) {
			return false;
		}
		for (LabelPreset target : LabelPresetStore.myPresets()) {
			if (target == null || target == source || Objects.equals(source.id, target.id) || LabelPresetStore.isBlockOnlyPreset(target)) {
				continue;
			}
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
		if (preset == null) {
			return;
		}
		preset.lastModifiedMs = System.currentTimeMillis();
		LabelPresetStore.save();
	}

	private static AbstractWidget[] modalWidgetsInClickOrder(PresetLibraryScreen screen) {
		State state = screen.blockPropertiesModal;
		return new AbstractWidget[] {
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
		return Math.min(WIDTH, Math.max(260, basis - 80));
	}

	private static int modalH(PresetLibraryScreen screen) {
		int basis = screen.embeddedMode ? screen.modalViewportH : screen.panelH;
		return Math.min(HEIGHT, Math.max(214, basis - 64));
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
