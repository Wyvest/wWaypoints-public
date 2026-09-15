package com.wwaypoints.client.screen;

import org.lwjgl.glfw.GLFW;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.label.compose.LabelComposition;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;

final class SettingsComposerKeyboardHandler {
	private SettingsComposerKeyboardHandler() {
	}

	static boolean handleComposerShortcutKey(SettingsScreen screen, KeyEvent event) {
		if (!composerShortcutContextActive(screen, event)) {
			return false;
		}
		ModConfig cfg = WaypointsClient.getConfig();
		LabelComposition comp = cfg != null ? cfg.defaultLabelComposition : null;
		if (cfg == null || comp == null) {
			return false;
		}
		if (handleComposerUndoRedoKey(screen, event, cfg)) return true;
		if (handleComposerEscapeKey(screen, event)) return true;
		if (handleComposerDeleteKey(screen, event, cfg)) return true;
		if (handleComposerTabKey(screen, event, comp)) return true;
		if (handleComposerSelectAllKey(screen, event, comp)) return true;
		if (handleComposerRotateKey(screen, event, cfg, comp)) return true;
		if (handleComposerLayerKey(screen, event, cfg)) return true;
		return handleComposerMoveKey(screen, event, cfg, comp);
	}

	private static boolean composerShortcutContextActive(SettingsScreen screen, KeyEvent event) {
		return !screen.isSearchActive()
			&& screen.page == SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST
			&& event != null
			&& !(screen.getFocused() instanceof EditBox)
			&& !(screen.getFocused() instanceof AbstractSliderButton)
			&& !(screen.getFocused() instanceof UiRangeSlider);
	}

	private static boolean handleComposerUndoRedoKey(SettingsScreen screen, KeyEvent event, ModConfig cfg) {
		if (UiInputUtil.isCtrlDown() && event.key() == GLFW.GLFW_KEY_Z) {
			boolean changed = UiInputUtil.isShiftDown() ? SettingsComposerChangeCoordinator.redo(screen, cfg) : SettingsComposerChangeCoordinator.undo(screen, cfg);
			if (changed) {
				screen.init();
			}
			return true;
		}
		return false;
	}

	private static boolean handleComposerEscapeKey(SettingsScreen screen, KeyEvent event) {
		if (event.key() == GLFW.GLFW_KEY_ESCAPE && SettingsComposerContextMenu.active(screen)) {
			SettingsComposerContextMenu.close(screen);
			return true;
		}
		if (event.key() == GLFW.GLFW_KEY_ESCAPE && !screen.composerSelection.isEmpty()) {
			screen.composerSelectClear();
			screen.init();
			return true;
		}
		return false;
	}

	private static boolean handleComposerDeleteKey(SettingsScreen screen, KeyEvent event, ModConfig cfg) {
		if ((event.key() == GLFW.GLFW_KEY_DELETE || event.key() == GLFW.GLFW_KEY_BACKSPACE) && !screen.composerSelection.isEmpty()) {
			for (String k : new ArrayList<>(screen.composerSelection)) {
				screen.composerRemoveElement(cfg, k);
			}
			screen.init();
			return true;
		}
		return false;
	}

	private static boolean handleComposerTabKey(SettingsScreen screen, KeyEvent event, LabelComposition comp) {
		if (event.key() != GLFW.GLFW_KEY_TAB) {
			return false;
		}
		List<String> kinds = screen.composerKinds(comp);
		if (kinds.isEmpty()) {
			return false;
		}
		String primary = screen.composerSelectionPrimary();
		int idx = primary.isEmpty() ? -1 : kinds.indexOf(primary);
		int dir = UiInputUtil.isShiftDown() ? -1 : 1;
		int next = idx < 0 ? 0 : (idx + dir + kinds.size()) % kinds.size();
		screen.composerSelectSingle(kinds.get(next));
		screen.init();
		return true;
	}

	private static boolean handleComposerSelectAllKey(SettingsScreen screen, KeyEvent event, LabelComposition comp) {
		if (!UiInputUtil.isCtrlDown() || event.key() != GLFW.GLFW_KEY_A) {
			return false;
		}
		List<String> kinds = screen.composerKinds(comp);
		screen.composerSelection.clear();
		for (String k : kinds) {
			screen.composerSelection.add(k);
		}
		screen.composerSelectedKind = screen.composerSelection.isEmpty() ? "" : screen.composerSelection.iterator().next();
		screen.init();
		return true;
	}

	private static boolean handleComposerRotateKey(SettingsScreen screen, KeyEvent event, ModConfig cfg, LabelComposition comp) {
		if (!UiInputUtil.isCtrlDown() && event.key() == GLFW.GLFW_KEY_R && screen.composerSelectionContains("shape") && comp.shape != null) {
			SettingsComposerChangeCoordinator.mutatePreservingCenters(screen, cfg, comp, () -> comp.shape.rotationDeg = ((comp.shape.rotationDeg + 90) % 360 + 360) % 360);
			SettingsComposerChangeCoordinator.save(screen, cfg, comp);
			screen.init();
			return true;
		}
		return false;
	}

	private static boolean handleComposerLayerKey(SettingsScreen screen, KeyEvent event, ModConfig cfg) {
		if (screen.composerSelection.isEmpty()) {
			return false;
		}
		boolean bracketLayerKey = !UiInputUtil.isCtrlDown() && (event.key() == GLFW.GLFW_KEY_LEFT_BRACKET || event.key() == GLFW.GLFW_KEY_RIGHT_BRACKET);
		boolean ctrlArrowLayerKey = UiInputUtil.isCtrlDown() && (event.key() == GLFW.GLFW_KEY_UP || event.key() == GLFW.GLFW_KEY_DOWN);
		if (!bracketLayerKey && !ctrlArrowLayerKey) {
			return false;
		}
		int dir = bracketLayerKey
			? (event.key() == GLFW.GLFW_KEY_LEFT_BRACKET ? -1 : 1)
			: (event.key() == GLFW.GLFW_KEY_UP ? -1 : 1);
		for (String k : new ArrayList<>(screen.composerSelection)) {
			screen.composerMoveLayer(cfg, k, dir);
		}
		screen.init();
		return true;
	}

	private static boolean handleComposerMoveKey(SettingsScreen screen, KeyEvent event, ModConfig cfg, LabelComposition comp) {
		if (UiInputUtil.isCtrlDown()) {
			return false;
		}
		float worldStep = UiInputUtil.isShiftDown() ? 10.0F : 1.0F;
		float dx = 0.0F;
		float dy = 0.0F;
		switch (event.key()) {
			case 262:
				dx = worldStep;
				break;
			case 263:
				dx = -worldStep;
				break;
			case 264:
				dy = worldStep;
				break;
			case 265:
				dy = -worldStep;
		}
		if (cfg.labelStylistAlwaysCenterHorizontally) {
			dx = 0.0F;
		}
		if (dx == 0.0F && dy == 0.0F) {
			return false;
		}
		if (!screen.composerSelection.isEmpty()) {
			return screen.moveSelectedComposerElements(cfg, comp, dx, dy);
		}
		comp.groupOffsetX += dx;
		comp.groupOffsetY += dy;
		SettingsComposerCanvasViewport.computeElementRects(screen, cfg, comp);
		SettingsComposerChangeCoordinator.save(screen, cfg, comp);
		return true;
	}
}







