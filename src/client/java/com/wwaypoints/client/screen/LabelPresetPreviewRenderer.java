package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.LabelPresetColorService;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.preset.LabelGlobals;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.render.LabelCompositionRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/** One composition-fitting path for library cards and live preset dropdown samples. */
final class LabelPresetPreviewRenderer {
    private LabelPresetPreviewRenderer() {}
    static void render(GuiGraphics g, LabelComposition comp, LabelGlobals globals, LabelPreset preset,
                       Waypoint waypoint, int x, int y, int w, int h, int distanceBlocks) {
        render(g, comp, globals, preset, waypoint, x, y, w, h, distanceBlocks, false);
    }

    static void renderDetail(GuiGraphics g, LabelComposition comp, LabelGlobals globals, LabelPreset preset,
                             Waypoint waypoint, int x, int y, int w, int h, int distanceBlocks) {
        render(g, comp, globals, preset, waypoint, x, y, w, h, distanceBlocks, true);
    }

    private static void render(GuiGraphics g, LabelComposition comp, LabelGlobals globals, LabelPreset preset,
                               Waypoint waypoint, int x, int y, int w, int h, int distanceBlocks, boolean detail) {
        waypoint.setName("wWaypoint");
        waypoint.setColor(LabelPresetColorService.previewRgb(preset));
        waypoint.setIconId("minecraft:grass_block");
        renderWaypoint(g, comp, globals, waypoint, x, y, w, h, distanceBlocks, detail);
    }

    static void renderWaypoint(GuiGraphics g, LabelComposition comp, LabelGlobals globals, Waypoint waypoint,
                               int x, int y, int w, int h, int distanceBlocks) {
        renderWaypoint(g, comp, globals, waypoint, x, y, w, h, distanceBlocks, false);
    }

    private static void renderWaypoint(GuiGraphics g, LabelComposition comp, LabelGlobals globals, Waypoint waypoint,
                                       int x, int y, int w, int h, int distanceBlocks, boolean detail) {
        if (comp == null || waypoint == null || w <= 0 || h <= 0) return;
        var mc = Minecraft.getInstance();
        var font = mc.font;
        ModConfig cfg = WaypointsClient.getConfig();
        if (cfg == null) return;
        waypoint.setLabelType(Waypoint.LabelType.STYLIST);
        waypoint.setIconLabelMode(Waypoint.IconLabelMode.BLOCK);
        waypoint.setLabelGlobals(globals);
		LabelCompositionRenderer.CompositionLayout layout = LabelCompositionRenderer.layoutLabelComposition(font, cfg, comp, waypoint, distanceBlocks);
		float minX = Float.POSITIVE_INFINITY;
		float minY = Float.POSITIVE_INFINITY;
		float maxX = Float.NEGATIVE_INFINITY;
		float maxY = Float.NEGATIVE_INFINITY;
		if (layout != null) {
			for (LabelCompositionRenderer.CompositionElementLayout element : layout.elements) {
				if (element == null) continue;
				if (element.bgRect != null) {
					minX = Math.min(minX, element.bgRect.x);
					minY = Math.min(minY, element.bgRect.y);
					maxX = Math.max(maxX, element.bgRect.right());
					maxY = Math.max(maxY, element.bgRect.bottom());
				}
				if (element.contentRect != null) {
					minX = Math.min(minX, element.contentRect.x);
					minY = Math.min(minY, element.contentRect.y);
					maxX = Math.max(maxX, element.contentRect.right());
					maxY = Math.max(maxY, element.contentRect.bottom());
				}
			}
		}
		if (!Float.isFinite(minX) || !Float.isFinite(minY) || !Float.isFinite(maxX) || !Float.isFinite(maxY)) {
			minX = -12.0F;
			minY = -12.0F;
			maxX = 12.0F;
			maxY = 12.0F;
		}
		float boundsW = Math.max(1.0F, maxX - minX);
		float boundsH = Math.max(1.0F, maxY - minY);
		float fit = Math.min(w / boundsW, h / boundsH);
		fit = Mth.clamp(fit, 0.22F, 3.0F);
		float cx = (minX + maxX) * 0.5F;
		float cy = (minY + maxY) * 0.5F;
		com.wwaypoints.client.compat.GuiCompat.pose(g).pushMatrix();
		com.wwaypoints.client.compat.GuiCompat.pose(g).translate(x + w / 2.0F, y + h / 2.0F);
		com.wwaypoints.client.compat.GuiCompat.pose(g).scale(fit, fit);
		if (detail) {
			// The card already fits measured composition bounds; distance scaling would shrink it twice.
			LabelCompositionRenderer.drawLabelComposition(g, font, mc, cfg, comp, waypoint, distanceBlocks,
				1.0F, 1.0F, -cx, -cy, 1.0F, 1.0F, true);
		} else {
			LabelCompositionRenderer.renderCompositionPreview(g, font, mc, cfg, comp, waypoint, -cx, -cy, distanceBlocks, 1.0F);
		}
		com.wwaypoints.client.compat.GuiCompat.pose(g).popMatrix();

    }
}
