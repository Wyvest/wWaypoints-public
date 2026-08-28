package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointIcons;
import com.wwaypoints.client.WaypointTemplates;
import com.wwaypoints.client.label.compose.LabelCompositions;
import com.wwaypoints.client.label.preset.LabelGlobals;
import com.wwaypoints.render.WaypointOverlayLabelRenderer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;

final class TemplatePreviewRenderer {
	private TemplatePreviewRenderer() {
	}

	static void renderPreviewBox(GuiGraphics graphics, WaypointTemplates.Template template, int x, int y, int size) {
		graphics.fill(x, y, x + size, y + size, 0x3813171B);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(graphics, x, y, size, size, 0x604F5964);
		renderChecker(graphics, x + 1, y + 1, size - 2, size - 2, 8);
		Waypoint preview = templatePreviewWaypoint(template);
		ModConfig cfg = WaypointsClient.getConfig();
		if (preview == null || cfg == null) {
			String iconId = template != null && template.group != null && template.group.iconId != null ? template.group.iconId : "minecraft:grass_block";
			int iconX = x + (size - 16) / 2;
			int iconY = y + (size - 16) / 2;
			WaypointIcons.renderIcon(graphics, iconId, iconX, iconY);
			return;
		}
		graphics.enableScissor(x + 1, y + 1, x + size - 1, y + size - 1);
		WaypointOverlayLabelRenderer.renderPreview(
			graphics,
			cfg,
			preview,
			x + size / 2.0F,
			y + size / 2.0F,
			50,
			Math.max(0.35F, cfg.iconScale * 0.82F),
			false
		);
		graphics.disableScissor();
	}

	static Waypoint templatePreviewWaypoint(WaypointTemplates.Template template) {
		if (template == null || template.group == null) {
			return null;
		}
		WaypointTemplates.Group group = template.group;
		String name = template.name != null && !template.name.isBlank() ? template.name : "Template";
		String iconId = group.iconId != null && !group.iconId.isBlank() ? group.iconId : "minecraft:grass_block";
		Waypoint preview = new Waypoint("template_preview", BlockPos.ZERO, name, group.colorRgb, iconId, group.locked, Waypoint.Type.GROUP);
		preview.setColorHsv(group.hueDeg, group.saturation, group.value);
		Waypoint.DisplayMode displayMode = group.displayMode != null
			? group.displayMode
			: ((group.labelType != null && group.labelType == Waypoint.LabelType.NONE) ? Waypoint.DisplayMode.BLOCK_ONLY : Waypoint.DisplayMode.BOTH);
		preview.setDisplayMode(displayMode);
		preview.setLabelType(safeTemplateLabelType(group.labelType, group.iconLabelMode, displayMode));
		preview.setIconLabelMode(Waypoint.IconLabelMode.BLOCK);
		if (group.outlineOpacityPercentOverride != null) preview.setOutlineOpacityPercentOverride(group.outlineOpacityPercentOverride);
		if (group.fillOpacityPercentOverride != null) preview.setFillOpacityPercentOverride(group.fillOpacityPercentOverride);
		if (group.outlineThicknessOverride != null) preview.setOutlineThicknessOverride(group.outlineThicknessOverride);
		if (group.iconScaleOverride != null) preview.setIconScaleOverride(group.iconScaleOverride);
		if (group.showDistanceOverride != null) preview.setShowDistanceOverride(group.showDistanceOverride);
		if (group.renderThroughWallsOverride != null) preview.setRenderThroughWallsOverride(group.renderThroughWallsOverride);
		if (group.labelFadeStartBlocksOverride != null && group.labelFadeEndBlocksOverride != null) {
			preview.setLabelFadeRangeOverride(group.labelFadeStartBlocksOverride, group.labelFadeEndBlocksOverride);
		}
		if (group.sourcePresetId != null && !group.sourcePresetId.isBlank()) {
			preview.setSourcePresetId(group.sourcePresetId);
			preview.setLabelType(Waypoint.LabelType.STYLIST);
		}
		if (group.labelComposition != null) {
			preview.setLabelComposition(LabelCompositions.deepCopy(group.labelComposition));
			preview.setLabelType(Waypoint.LabelType.STYLIST);
		}
		if (group.labelGlobals != null) {
			preview.setLabelGlobals(LabelGlobals.copy(group.labelGlobals));
			preview.setLabelType(Waypoint.LabelType.STYLIST);
		}
		preview.setPendingBlockIconResolution(group.pendingBlockIconResolution);
		return preview;
	}

	private static Waypoint.LabelType safeTemplateLabelType(Waypoint.LabelType labelType, Waypoint.IconLabelMode iconLabelMode, Waypoint.DisplayMode displayMode) {
		Waypoint.LabelType result = labelType != null ? labelType : Waypoint.LabelType.INITIAL;
		if (result == Waypoint.LabelType.ICON && iconLabelMode == Waypoint.IconLabelMode.FIRST_LETTER) {
			result = Waypoint.LabelType.INITIAL;
		}
		if (displayMode.includesLabel() && result == Waypoint.LabelType.NONE) {
			result = Waypoint.LabelType.INITIAL;
		}
		return result;
	}

	private static void renderChecker(GuiGraphics graphics, int x, int y, int w, int h, int cell) {
		for (int yy = 0; yy < h; yy += cell) {
			for (int xx = 0; xx < w; xx += cell) {
				int color = (((xx / cell) + (yy / cell)) & 1) == 0 ? 0x101E2630 : 0x102B3540;
				graphics.fill(x + xx, y + yy, x + Math.min(w, xx + cell), y + Math.min(h, yy + cell), color);
			}
		}
	}
}
