package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.WidgetVisibility;

import java.util.List;
import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;

final class PresetLibraryMyPresetRows {
	private PresetLibraryMyPresetRows() {
	}

	static boolean tabToAdjacentRow(PresetLibraryScreen screen, boolean forward) {
		int current = focusedRow(screen);
		if (current < 0) return false;
		List<AbstractWidget> controls = controls(screen, current);
		int step = forward ? 1 : -1;
		for (int i = controls.indexOf(screen.getFocused()) + step; i >= 0 && i < controls.size(); i += step) {
			if (controls.get(i).active && WidgetVisibility.get(controls.get(i))) return false;
		}

		int next = current + step;
		if (next < 0 || next >= screen.myRows.size()) return false;
		reveal(screen, next);
		controls = controls(screen, next);
		for (int i = forward ? 0 : controls.size() - 1; i >= 0 && i < controls.size(); i += step) {
			AbstractWidget candidate = controls.get(i);
			if (candidate.active && WidgetVisibility.get(candidate)) {
				screen.setFocused(candidate);
				return true;
			}
		}
		return false;
	}

	static void revealFocusedRow(PresetLibraryScreen screen) {
		int row = focusedRow(screen);
		if (row < 0) return;
		int index = controls(screen, row).indexOf(screen.getFocused());
		if (reveal(screen, row)) {
			List<AbstractWidget> controls = controls(screen, row);
			if (index < controls.size()) screen.setFocused(controls.get(index));
		}
	}

	private static int focusedRow(PresetLibraryScreen screen) {
		var focused = screen.getFocused();
		if (focused == null) return -1;
		for (int i = 0; i < screen.myRows.size(); i++) {
			if (controls(screen, i).contains(focused)) return i;
		}
		return -1;
	}

	private static List<AbstractWidget> controls(PresetLibraryScreen screen, int row) {
		return screen.myPresetRowWidgets.getOrDefault(screen.myRows.get(row).id, List.of());
	}

	private static boolean reveal(PresetLibraryScreen screen, int row) {
		int rowTop = screen.myPresetRowTop(row);
		int rowHeight = PresetLibraryScreen.MY_PRESET_ROW_H;
		int top = screen.myPresetRowsTop();
		int bottom = screen.myPresetRowsBottom();
		if (bottom - top < rowHeight) {
			var layout = screen.myPresetRowLayout();
			rowTop += layout.actionYOffset(rowHeight);
			rowHeight = layout.actionHeight();
		}
		int adjustment = rowTop < top ? rowTop - top : Math.max(0, rowTop + rowHeight - bottom);
		double scroll = UiListViewport.clampPixelScroll(screen.myPresetsScroll + adjustment, screen.myPresetMaxScroll());
		if (scroll == screen.myPresetsScroll) return false;
		screen.myPresetsScroll = scroll;
		screen.init();
		return true;
	}

	static void renderWidget(PresetLibraryScreen screen, net.minecraft.client.gui.components.AbstractWidget widget,
		net.minecraft.client.gui.GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		// Controls and inline rename fields must use the same clip as their cards.
		graphics.enableScissor(screen.panelX, screen.myPresetRowsTop(),
			screen.panelX + screen.panelW, screen.myPresetRowsBottom());
		try {
			com.wwaypoints.client.compat.GuiCompat.render(widget, graphics, mouseX, mouseY, delta);
		} finally {
			graphics.disableScissor();
		}
	}

	static void init(PresetLibraryScreen screen) {
		WaypointsClient.syncPresetCreateKeybindings();
		int totalPresets = screen.myRows.size();
		int visiblePresetCount = PresetDeletionService.visiblePresetCount(screen.myRows);
		int rowsTop = screen.myPresetRowsTop();
		int rowsBottom = screen.myPresetRowsBottom();
		MyPresetRowLayout layout = screen.myPresetRowLayout();
		int renameW = Math.max(80, layout.nameRight() - layout.nameX());
		for (int i = 0; i < screen.myRows.size(); i++) {
			LabelPreset preset = screen.myRows.get(i);
			int rowY = screen.myPresetRowTop(i);
			if (rowY + PresetLibraryScreen.MY_PRESET_ROW_H < rowsTop || rowY > rowsBottom) continue;
			LabelPreset captured = preset;
			boolean blockOnly = LabelPresetStore.isBlockOnlyPreset(captured);
			screen.initInlineRenameBox(captured, layout, rowY, renameW);
			net.minecraft.client.KeyMapping presetKeyMapping = captured != null && captured.id != null
				? WaypointsClient.getPresetCreateWaypointKey(captured.id)
				: null;
			PresetActionButton keybind = new PresetActionButton(
				layout.keybindX(), rowY + layout.actionYOffset(PresetLibraryScreen.MY_PRESET_ROW_H), layout.keybindW(), layout.actionHeight(),
				PresetLibraryKeybindController.label(screen, captured),
				PresetLibraryScreen.KEYBOARD_ICON,
				() -> {
					if (presetKeyMapping != null) {
						screen.editingPresetKeyMapping = presetKeyMapping;
						screen.init();
					}
				},
				false
			);
			keybind.active = presetKeyMapping != null;
			screen.myPresetTooltips.put(keybind, presetKeyMapping != null
				? Component.literal("Keybind: ").append(PresetLibraryKeybindController.label(screen, captured))
				: Component.literal("Restart Minecraft to register this preset keybind."));
			screen.registerMyPresetRowWidget(captured, keybind);
			screen.addLibraryWidget(keybind);
			UiTextureButton visible = new UiTextureButton(
				layout.visibilityX(), rowY + layout.actionYOffset(PresetLibraryScreen.MY_PRESET_ROW_H), layout.visibilityW(), layout.actionHeight(),
				Component.literal(captured != null && captured.visibleInLists ? "Hide preset" : "Show preset"),
				() -> captured != null && captured.visibleInLists ? PresetLibraryScreen.EYE_ICON : PresetLibraryScreen.EYE_CLOSED_ICON,
				16,
				(layout.actionHeight() - 16) / 2,
				() -> {
					if (captured != null && captured.id != null) {
						boolean visibleInLists = !captured.visibleInLists;
						if (LabelPresetStore.setVisibleInLists(captured.id, visibleInLists)) {
							captured.visibleInLists = visibleInLists;
							refreshVisibility(screen);
						}
					}
				}
			).withIconTint(() -> blockOnly ? 0xFF5E6772 : (captured != null && captured.visibleInLists ? 0xFFFFFFFF : 0xFF7A8490));
			visible.active = !blockOnly && !(captured != null && captured.visibleInLists && visiblePresetCount <= 1);
			screen.myPresetTooltips.put(visible, "Show in Waypoint menu");
			screen.registerMyPresetRowWidget(captured, visible);
			screen.addLibraryWidget(visible);
			PresetActionButton copy = new PresetActionButton(
				layout.copyX(), rowY + layout.actionYOffset(PresetLibraryScreen.MY_PRESET_ROW_H), layout.copyW(), layout.actionHeight(),
				Component.literal("Copy"),
				PresetLibraryScreen.COPY_ICON,
				() -> screen.openDuplicateModal(captured),
				false,
				true
			);
			copy.active = !blockOnly && captured != null && captured.id != null;
			screen.myPresetTooltips.put(copy, "Copy Preset");
			screen.registerMyPresetRowWidget(captured, copy);
			screen.addLibraryWidget(copy);
			PresetActionButton share = new PresetActionButton(
				layout.shareX(), rowY + layout.actionYOffset(PresetLibraryScreen.MY_PRESET_ROW_H), layout.shareW(), layout.actionHeight(),
				Component.literal("Share"),
				PresetLibraryScreen.SHARE_ICON,
				() -> PresetLibraryImportExport.sharePreset(screen, captured),
				false,
				true
			);
			share.withSharingGate();
			share.active = !com.wwaypoints.client.sharing.SharingAvailability.outdated() && !blockOnly && captured != null && captured.id != null;
			screen.myPresetTooltips.put(share, "Share Preset");
			screen.registerMyPresetRowWidget(captured, share);
			screen.addLibraryWidget(share);
			PresetActionButton edit = new PresetActionButton(
				layout.editX(), rowY + layout.actionYOffset(PresetLibraryScreen.MY_PRESET_ROW_H), layout.editW(), layout.actionHeight(),
				Component.literal("Edit"),
				PresetLibraryScreen.EDIT_ICON,
				() -> {
					screen.commitInlineRename();
					if (LabelPresetStore.isBlockOnlyPreset(captured)) {
						var parent = screen.embeddedMode ? screen.parent : screen;
						ScreenPopupHost.open(parent, new PresetBlockPropertiesScreen(parent, captured.id));
						return;
					}
					if (captured != null && captured.id != null && screen.parent instanceof PresetLibraryScreen.PresetLibraryParent refreshable) {
						refreshable.openPresetForEditing(captured.id);
					}
				},
				false,
				true
			);
			screen.myPresetTooltips.put(edit, "Edit Preset");
			screen.registerMyPresetRowWidget(captured, edit);
			screen.addLibraryWidget(edit);
			PresetActionButton del = new PresetActionButton(
				layout.deleteX(), rowY + layout.actionYOffset(PresetLibraryScreen.MY_PRESET_ROW_H), layout.deleteW(), layout.actionHeight(),
				Component.literal("Delete"),
				PresetLibraryScreen.DELETE_ICON,
				() -> screen.openDeleteConfirmation(captured),
				true,
				true
			);
			del.active = !blockOnly && totalPresets > 1;
			screen.myPresetTooltips.put(del, "Delete Preset");
			screen.registerMyPresetRowWidget(captured, del);
			screen.addLibraryWidget(del);
		}
		screen.updateMyPresetRowWidgetPositions();
		screen.addLibraryWidget(new RenderCallbackWidget(screen.panelX, screen.panelY + PresetLibraryScreen.HEADER_H, screen.panelW, screen.panelH - PresetLibraryScreen.HEADER_H,
			(graphics, mouseX, mouseY, delta) -> screen.renderer.renderMyPresetReservedZoneCovers(graphics)));
	}

	private static void refreshVisibility(PresetLibraryScreen screen) {
		int visibleCount = PresetDeletionService.visiblePresetCount(screen.myRows);
		for (LabelPreset preset : screen.myRows) {
			for (AbstractWidget control : screen.myPresetRowWidgets.getOrDefault(preset.id, List.of())) {
				if (control instanceof UiTextureButton) {
					control.setMessage(Component.literal(preset.visibleInLists ? "Hide preset" : "Show preset"));
					control.active = !LabelPresetStore.isBlockOnlyPreset(preset) && (!preset.visibleInLists || visibleCount > 1);
				}
			}
		}
	}
}
