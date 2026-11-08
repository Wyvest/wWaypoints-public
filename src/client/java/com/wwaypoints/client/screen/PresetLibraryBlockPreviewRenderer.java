package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.LabelPresetColorService;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.PercentAlpha;
import com.wwaypoints.client.compat.GuiCompat;
import com.wwaypoints.client.compat.CompatId;
import com.wwaypoints.client.compat.TextureCompat;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.resources.Identifier;
import java.util.LinkedHashMap;
import java.util.Map;
import com.wwaypoints.client.label.preset.LabelPreset;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/** Draws the block-only preset's isometric preview geometry. */
final class PresetLibraryBlockPreviewRenderer {
	private static final Map<RasterKey, Identifier> CACHE = new LinkedHashMap<>(16, .75F, true);
	private static long nextId;

	private PresetLibraryBlockPreviewRenderer() {
	}

	static void render(GuiGraphics g, LabelPreset preset, int x, int y, int w, int h) {
		if (g == null || w <= 0 || h <= 0) return;
		PreviewStyle style = style(preset, WaypointsClient.getConfig());
		float scale = Math.min(framebufferScale(g), 512F / Math.max(w, h));
		int pixelsW = Math.max(1, Math.round(w * scale));
		int pixelsH = Math.max(1, Math.round(h * scale));
		RasterKey key = new RasterKey(pixelsW, pixelsH, style);
		Identifier texture = CACHE.get(key);
		if (texture == null) {
			var raster = PresetLibraryBlockPreviewRaster.draw(pixelsW, pixelsH, style);
			NativeImage image = new NativeImage(pixelsW, pixelsH, true);
			for (int py = 0; py < pixelsH; py++) {
				for (int px = 0; px < pixelsW; px++) {
					int argb = raster.getRGB(px, py);
					TextureCompat.setPixelAbgr(image, px, py,
						(argb & 0xFF00FF00) | ((argb & 255) << 16) | ((argb >>> 16) & 255));
				}
			}
			texture = CompatId.of("wwaypoints", "dynamic/block_preview/" + nextId++);
			Minecraft.getInstance().getTextureManager().register(texture,
				TextureCompat.dynamic(() -> "Block preset preview", image));
			CACHE.put(key, texture);
			if (CACHE.size() > 16) {
				var oldest = CACHE.entrySet().iterator();
				Minecraft.getInstance().getTextureManager().release(oldest.next().getValue());
				oldest.remove();
			}
		}
		GuiCompat.blit(g, texture, x, y, 0, 0, w, h, pixelsW, pixelsH, pixelsW, pixelsH);
	}

	static PreviewStyle style(LabelPreset preset, ModConfig config) {
		int fillPct = preset != null && preset.fillOpacityPercent >= 0
			? preset.fillOpacityPercent
			: config.fillOpacityPercent;
		int outlinePct = preset != null && preset.outlineOpacityPercent >= 0
			? preset.outlineOpacityPercent
			: config.outlineOpacityPercent;
		float thickness = preset != null && preset.outlineThickness != null && Float.isFinite(preset.outlineThickness)
			? preset.outlineThickness : config.outlineThickness;
		int rgb = LabelPresetColorService.previewRgb(preset);
		return new PreviewStyle((PercentAlpha.toAlpha(fillPct, 64) << 24) | rgb,
			(PercentAlpha.toAlpha(outlinePct, 255) << 24) | rgb, Mth.clamp(thickness, 0, 10));
	}

	private static float framebufferScale(GuiGraphics g) {
		// Match raster resolution to the display; stroke weight scales with the cube.
		// Include the current pose so embedded, standalone, and animated views agree.
		//? if >=1.21.6 {
		var matrix = g.pose();
		//?} else {
		/*var matrix = g.pose().last().pose();
		*///?}
		float poseScale = (float) Math.sqrt(Math.abs(matrix.m00() * matrix.m11() - matrix.m01() * matrix.m10()));
		return poseScale * (float) Minecraft.getInstance().getWindow().getGuiScale();
	}

	record PreviewStyle(int fill, int outline, float thickness) {}

	private record RasterKey(int width, int height, PreviewStyle style) {}
}
