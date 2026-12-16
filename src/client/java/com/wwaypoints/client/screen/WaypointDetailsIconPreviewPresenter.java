package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.WidgetVisibility;

import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointIcons;
import com.wwaypoints.client.label.compose.IconElement;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;

final class WaypointDetailsIconPreviewPresenter {
	private WaypointDetailsIconPreviewPresenter() {
	}

	static void render(
		GuiGraphics guiGraphics,
		Font font,
		int detailsScrollLeft,
		AbstractWidget initialIconPreviewAnchor,
		AbstractWidget blockIconDropdown,
		AbstractWidget customIconDropdown,
		IconElement.Source source,
		boolean multipleIconTypes,
		String blockIconId,
		String customIconPreviewFile,
		String nameFieldValue,
		Waypoint bulkPreviewWaypoint,
		Waypoint displayedStyleTarget,
		IconElement bulkPreviewIcon,
		String bulkPreviewWorldBlockIconId,
		String bulkPreviewRememberedBlockIconId,
		String defaultBlockIconId
	) {
		if (guiGraphics == null) {
			return;
		}
		AbstractWidget anchor = anchor(initialIconPreviewAnchor, blockIconDropdown, customIconDropdown, source, multipleIconTypes);
		if (anchor == null) {
			return;
		}
		int x = detailsScrollLeft + 14;
		int y = anchor.getY();
		int h = anchor.getHeight();
		int w = h;
		WaypointIconPreviewRenderer.renderBox(guiGraphics, x, y, w, h);
		if (multipleIconTypes) {
			renderBulkMixed(guiGraphics, font, x, y, w, h, bulkPreviewWaypoint, bulkPreviewIcon, bulkPreviewWorldBlockIconId, bulkPreviewRememberedBlockIconId, defaultBlockIconId);
		} else if (source == IconElement.Source.BLOCK) {
			WaypointIconPreviewRenderer.renderBlockStack(guiGraphics, WaypointIcons.stack(blockIconId), x, y, w, h);
		} else if (source == IconElement.Source.CUSTOM) {
			WaypointIconPreviewRenderer.renderCustom(guiGraphics, font, customIconPreviewFile, x + 2, y + 2, Math.max(1, w - 4), Math.max(1, h - 4));
		} else {
			WaypointIconPreviewRenderer.renderInitial(
				guiGraphics,
				font,
				WaypointIconPreviewModel.initialText(bulkPreviewWaypoint, displayedStyleTarget, nameFieldValue),
				x,
				y,
				w,
				h
			);
		}
	}

	private static AbstractWidget anchor(
		AbstractWidget initialIconPreviewAnchor,
		AbstractWidget blockIconDropdown,
		AbstractWidget customIconDropdown,
		IconElement.Source source,
		boolean multipleIconTypes
	) {
		if (multipleIconTypes && initialIconPreviewAnchor != null && WidgetVisibility.get(initialIconPreviewAnchor)) {
			return initialIconPreviewAnchor;
		}
		if (source == IconElement.Source.BLOCK && blockIconDropdown != null && WidgetVisibility.get(blockIconDropdown)) {
			return blockIconDropdown;
		}
		if (source == IconElement.Source.CUSTOM && customIconDropdown != null && WidgetVisibility.get(customIconDropdown)) {
			return customIconDropdown;
		}
		if (source == IconElement.Source.FIRST_LETTER && initialIconPreviewAnchor != null && WidgetVisibility.get(initialIconPreviewAnchor)) {
			return initialIconPreviewAnchor;
		}
		return null;
	}

	private static void renderBulkMixed(
		GuiGraphics guiGraphics,
		Font font,
		int x,
		int y,
		int w,
		int h,
		Waypoint waypoint,
		IconElement icon,
		String worldBlockIconId,
		String rememberedBlockIconId,
		String defaultBlockIconId
	) {
		if (waypoint == null) {
			return;
		}
		IconElement.Source source = icon != null && icon.source != null ? icon.source : IconElement.Source.FIRST_LETTER;
		if (source == IconElement.Source.BLOCK) {
			String iconId = WaypointIconPreviewModel.blockIconId(waypoint, icon, worldBlockIconId, rememberedBlockIconId, defaultBlockIconId);
			WaypointIconPreviewRenderer.renderBlockStack(guiGraphics, WaypointIcons.stack(iconId), x, y, w, h);
			return;
		}
		if (source == IconElement.Source.CUSTOM) {
			String filename = icon != null && icon.customIconFile != null ? icon.customIconFile : "";
			WaypointIconPreviewRenderer.renderCustom(guiGraphics, font, filename, x + 2, y + 2, Math.max(1, w - 4), Math.max(1, h - 4));
			return;
		}
		WaypointIconPreviewRenderer.renderInitial(guiGraphics, font, WaypointListRules.initialFor(waypoint), x, y, w, h);
	}
}







