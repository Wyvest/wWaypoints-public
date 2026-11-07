package com.wwaypoints.client.screen;

import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.label.compose.DistanceElement;
import com.wwaypoints.client.label.compose.ElementStyle;
import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.ShapeElement;
import com.wwaypoints.client.label.compose.TextElement;
import com.wwaypoints.client.label.preset.LabelPresetStore;

import java.util.ArrayList;
import java.util.Map;
import java.util.Map.Entry;

final class SettingsComposerElementActions {
	private SettingsComposerElementActions() {
	}

	static void resetElement(SettingsScreen screen, LabelComposition comp, String kind) {
		if (comp == null || kind == null) {
			return;
		}
		switch (kind) {
			case "icon" -> {
				IconElement n = new IconElement();
				n.visible = true;
				n.source = IconElement.Source.FIRST_LETTER;
				n.capitalizeInitial = true;
				n.squareBackground = true;
				normalizeEnabledElementPosition(screen, comp, n, true);
				comp.icon = n;
			}
			case "text" -> {
				TextElement n = new TextElement();
				n.visible = true;
				n.source = TextElement.Source.WAYPOINT_NAME;
				normalizeEnabledElementPosition(screen, comp, n, true);
				comp.text = n;
			}
			case "distance" -> {
				DistanceElement n = new DistanceElement();
				n.visible = true;
				n.alwaysShow = true;
				normalizeEnabledElementPosition(screen, comp, n, true);
				comp.distance = n;
			}
			case "shape" -> {
				ShapeElement n = new ShapeElement();
				n.visible = true;
				normalizeEnabledElementPosition(screen, comp, n, true);
				comp.shape = n;
			}
			default -> {
			}
		}
	}

	static boolean resetElementFromPresetOrigin(SettingsScreen screen, LabelComposition comp, String kind) {
		LabelComposition source = LabelPresetStore.originCompositionForPreset(screen.activeLabelPreset);
		if (comp == null || source == null || kind == null) {
			return false;
		}
		Object sourceElement = screen.composerElementForKind(source, kind);
		if (sourceElement == null) {
			return false;
		}
		switch (kind) {
			case "icon" -> comp.icon = SettingsScreen.COMPOSER_UNDO_GSON.fromJson(SettingsScreen.COMPOSER_UNDO_GSON.toJson(sourceElement), IconElement.class);
			case "text" -> comp.text = SettingsScreen.COMPOSER_UNDO_GSON.fromJson(SettingsScreen.COMPOSER_UNDO_GSON.toJson(sourceElement), TextElement.class);
			case "distance" -> comp.distance = SettingsScreen.COMPOSER_UNDO_GSON.fromJson(SettingsScreen.COMPOSER_UNDO_GSON.toJson(sourceElement), DistanceElement.class);
			case "shape" -> comp.shape = SettingsScreen.COMPOSER_UNDO_GSON.fromJson(SettingsScreen.COMPOSER_UNDO_GSON.toJson(sourceElement), ShapeElement.class);
			default -> {
				return false;
			}
		}
		return true;
	}

	static String defaultTextFieldValue(SettingsScreen screen, ModConfig cfg) {
		String value = cfg != null && cfg.labelTextDefaultName != null ? cfg.labelTextDefaultName : "";
		if ("t".equals(value)) {
			cfg.labelTextDefaultName = "";
			SettingsStylistPreviewColorController.saveAfterStylistChange(screen);
			value = "";
		}
		if (screen.composerDefaultTextDraft == null || screen.composerDefaultTextDraft.isEmpty() || !screen.composerDefaultTextDraft.equals(value)) {
			screen.composerDefaultTextDraft = value;
		}
		return screen.composerDefaultTextDraft;
	}

	static void ensureSelection(SettingsScreen screen, LabelComposition comp) {
		if (comp == null) {
			screen.composerSelectClear();
		} else {
			screen.composerSelection.removeIf(k -> screen.composerElementForKind(comp, k) == null);
			if (screen.composerSelection.isEmpty()) {
				screen.composerSelectedKind = "";
			} else if (screen.composerSelectedKind.isEmpty() || !screen.composerSelection.contains(screen.composerSelectedKind)) {
				screen.composerSelectedKind = screen.composerSelection.iterator().next();
			}
		}
	}

	static void toggleVisibilityPreserveY(SettingsScreen screen, ModConfig cfg, LabelComposition comp, String kind) {
		if (cfg != null && comp != null && kind != null && !kind.isEmpty()) {
			Map<String, Float> preY = SettingsComposerChangeCoordinator.naturalYWorld(screen, cfg, comp);
			boolean nowVisible = !screen.composerIsVisible(comp, kind);
			setVisible(screen, comp, kind, nowVisible);
			Map<String, Float> postY = SettingsComposerChangeCoordinator.naturalYWorld(screen, cfg, comp);

			for (Entry<String, Float> e : preY.entrySet()) {
				String k = e.getKey();
				if (!k.equals(kind)) {
					Float post = postY.get(k);
					if (post != null) {
						float shift = e.getValue() - post;
						if (shift != 0.0F) {
							Object el = screen.composerElementForKind(comp, k);
							if (el != null) {
								screen.composerSetOffsets(el, screen.composerOffsetX(el), screen.composerOffsetY(el) + shift);
							}
						}
					}
				}
			}

			SettingsComposerChangeCoordinator.save(screen, cfg, comp);
		}
	}

	static void ensureAllElements(SettingsScreen screen, ModConfig cfg) {
		if (cfg != null && cfg.defaultLabelComposition != null) {
			LabelComposition comp = cfg.defaultLabelComposition;
			boolean changed = false;
			if (comp.icon == null) {
				comp.icon = new IconElement();
				comp.icon.visible = false;
				changed = true;
			}

			if (comp.text == null) {
				comp.text = new TextElement();
				comp.text.visible = false;
				changed = true;
			}

			if (comp.distance == null) {
				comp.distance = new DistanceElement();
				comp.distance.visible = false;
				changed = true;
			}

			if (comp.shape == null) {
				comp.shape = new ShapeElement();
				comp.shape.visible = false;
				changed = true;
			}

			if (comp.text != null && comp.text.source != TextElement.Source.WAYPOINT_NAME) {
				comp.text.source = TextElement.Source.WAYPOINT_NAME;
				changed = true;
			}

			if (comp.layerOrder == null) {
				comp.layerOrder = new ArrayList<>();
				changed = true;
			}

			for (String kind : new String[]{"icon", "text", "distance", "shape"}) {
				if (!comp.layerOrder.contains(kind)) {
					comp.layerOrder.add(kind);
					changed = true;
				}
			}

			if (changed) {
				SettingsComposerChangeCoordinator.save(screen, cfg, comp);
			}
		}
	}

	static void setVisible(SettingsScreen screen, LabelComposition comp, String kind, boolean visible) {
		Object element = screen.composerElementForKind(comp, kind);
		boolean wasVisible = screen.composerIsVisible(comp, kind);
		SettingsComposerElementModel.setVisible(element, visible);
		if (visible && !wasVisible) {
			normalizeEnabledElementPosition(screen, comp, element, false);
		}
	}

	static void normalizeEnabledElementPosition(SettingsScreen screen, LabelComposition comp, Object element, boolean force) {
		if (comp == null || element == null) {
			return;
		}
		float x = screen.composerOffsetX(element);
		float y = screen.composerOffsetY(element);
		boolean unset = Math.abs(x) <= 0.001F && Math.abs(y) <= 0.001F;
		boolean invalid = !Float.isFinite(x) || !Float.isFinite(y);
		if (force || invalid || unset) {
			screen.composerSetOffsets(element, 0.0F - comp.groupOffsetX, 0.0F - comp.groupOffsetY);
		}
	}

	static void removeElement(SettingsScreen screen, ModConfig cfg, String kind) {
		if (cfg != null && kind != null && !kind.isBlank() && cfg.defaultLabelComposition != null) {
			LabelComposition comp = cfg.defaultLabelComposition;
			switch (kind) {
				case "icon":
					comp.icon = null;
					break;
				case "text":
					comp.text = null;
					break;
				case "distance":
					comp.distance = null;
					break;
				case "shape":
					comp.shape = null;
					break;
				default:
					return;
			}

			comp.layerOrder.remove(kind);
			screen.composerSelection.remove(kind);
			ensureSelection(screen, comp);
			SettingsComposerChangeCoordinator.save(screen, cfg, comp);
		}
	}
}







