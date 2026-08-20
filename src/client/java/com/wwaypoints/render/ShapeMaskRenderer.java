package com.wwaypoints.render;

import com.wwaypoints.client.compat.TextureCompat;

import com.mojang.blaze3d.platform.NativeImage;
import com.wwaypoints.client.label.compose.ShapeElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

final class ShapeMaskRenderer {
	private static final float SHAPE_MASK_SUPERSAMPLE = 3.0F;
	private static final int SHAPE_MASK_CACHE_MAX = 96;
	private static final Map<ShapeMaskKey, ShapeMaskTexture> SHAPE_MASK_CACHE = new LinkedHashMap<>(SHAPE_MASK_CACHE_MAX, 0.75F, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<ShapeMaskKey, ShapeMaskTexture> eldest) {
			if (size() > SHAPE_MASK_CACHE_MAX) {
				closeShapeMask(eldest.getValue());
				return true;
			}
			return false;
		}
	};

	private ShapeMaskRenderer() {
	}

	static void drawShapeMaskBlit(GuiGraphics g, ShapeElement.Type type, float w, float h, float innerW, float innerH, int argb) {
		int dw = Mth.clamp(Math.round(w * SHAPE_MASK_SUPERSAMPLE), 1, 1024);
		int dh = Mth.clamp(Math.round(h * SHAPE_MASK_SUPERSAMPLE), 1, 1024);
		float maskInnerW = innerW;
		float maskInnerH = innerH;
		if (type != ShapeElement.Type.TRIANGLE && maskInnerW > 0.0F && maskInnerH > 0.0F) {
			float overlap = 0.0F;
			maskInnerW = Math.max(0.0F, maskInnerW - overlap * 2.0F);
			maskInnerH = Math.max(0.0F, maskInnerH - overlap * 2.0F);
		}
		float resX = dw / Math.max(0.001F, w);
		float resY = dh / Math.max(0.001F, h);
		int iw = Math.max(0, Math.round(maskInnerW * resX));
		int ih = Math.max(0, Math.round(maskInnerH * resY));
		ShapeMaskTexture tex = shapeMaskTexture(type, dw, dh, iw, ih);
		if (tex == null) {
			return;
		}
		com.wwaypoints.client.compat.GuiCompat.pose(g).pushMatrix();
		com.wwaypoints.client.compat.GuiCompat.pose(g).translate(-w * 0.5F, -h * 0.5F);
		com.wwaypoints.client.compat.GuiCompat.pose(g).scale(w / (float) dw, h / (float) dh);
		com.wwaypoints.client.compat.GuiCompat.blit(g, tex.id, 0, 0, 0.0F, 0.0F, dw, dh, dw, dh, dw, dh, argb);
		com.wwaypoints.client.compat.GuiCompat.pose(g).popMatrix();
	}

	private static ShapeMaskTexture shapeMaskTexture(ShapeElement.Type type, int w, int h, int innerW, int innerH) {
		if (type == null || type == ShapeElement.Type.SQUARE || w <= 0 || h <= 0) {
			return null;
		}
		int clampedW = Mth.clamp(w, 1, 1024);
		int clampedH = Mth.clamp(h, 1, 1024);
		int clampedInnerW = Mth.clamp(innerW, 0, clampedW);
		int clampedInnerH = Mth.clamp(innerH, 0, clampedH);
		ShapeMaskKey key = new ShapeMaskKey(type, clampedW, clampedH, clampedInnerW, clampedInnerH);
		synchronized (SHAPE_MASK_CACHE) {
			ShapeMaskTexture cached = SHAPE_MASK_CACHE.get(key);
			if (cached != null) {
				return cached;
			}
			ShapeMaskTexture created = createShapeMaskTexture(key);
			if (created != null) {
				SHAPE_MASK_CACHE.put(key, created);
			}
			return created;
		}
	}

	private static ShapeMaskTexture createShapeMaskTexture(ShapeMaskKey key) {
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.getTextureManager() == null) {
			return null;
		}
		NativeImage image = new NativeImage(key.w, key.h, false);
		boolean outline = key.innerW > 0 && key.innerH > 0;
		float innerX = (key.w - key.innerW) * 0.5F;
		float innerY = (key.h - key.innerH) * 0.5F;
		for (int y = 0; y < key.h; y++) {
			for (int x = 0; x < key.w; x++) {
				float outerCoverage = shapePixelCoverage(key.type, x, y, 0.0F, 0.0F, key.w, key.h);
				float innerCoverage = outline ? shapePixelCoverage(key.type, x, y, innerX, innerY, key.innerW, key.innerH) : 0.0F;
				float coverage = outline && key.type == ShapeElement.Type.TRIANGLE
					? triangleOutsideStrokeCoverage(x, y, innerX, innerY, key.innerW, key.innerH, key.w, key.h)
					: (outline ? Math.max(0.0F, outerCoverage - innerCoverage) : outerCoverage);
				int a = Mth.clamp(Math.round(coverage * 255.0F), 0, 255);
				TextureCompat.setPixelAbgr(image, x, y, (a << 24) | 0x00FFFFFF);
			}
		}
		ResourceLocation id = com.wwaypoints.client.compat.CompatId.of(
			"wwaypoints",
			"dynamic/shape_mask/" + key.type.name().toLowerCase(Locale.ROOT) + "_" + key.w + "x" + key.h + "_" + key.innerW + "x" + key.innerH
		);
		DynamicTexture texture = TextureCompat.dynamic(() -> "wwaypoints shape mask " + key, image);
		mc.getTextureManager().register(id, texture);
		return new ShapeMaskTexture(id, texture);
	}

	private static float shapePixelCoverage(ShapeElement.Type type, int px, int py, float x, float y, float w, float h) {
		if (w <= 0.0F || h <= 0.0F) {
			return 0.0F;
		}
		final int samples = 4;
		int inside = 0;
		for (int sy = 0; sy < samples; sy++) {
			for (int sx = 0; sx < samples; sx++) {
				float sampleX = px + (sx + 0.5F) / samples;
				float sampleY = py + (sy + 0.5F) / samples;
				if (shapeContains(type, sampleX - x, sampleY - y, w, h)) {
					inside++;
				}
			}
		}
		return inside / (float)(samples * samples);
	}

	private static float triangleOutsideStrokeCoverage(int px, int py, float x, float y, float w, float h, float outerW, float outerH) {
		if (w <= 0.0F || h <= 0.0F) {
			return 0.0F;
		}
		float stroke = Math.max(0.0F, Math.min(Math.max(0.0F, (outerW - w) * 0.5F), Math.max(0.0F, (outerH - h) * 0.5F)));
		if (stroke <= 0.0F) {
			return 0.0F;
		}
		float ax = x + w * 0.5F;
		float ay = y;
		float bx = x + w;
		float by = y + h;
		float cx = x;
		float cy = y + h;
		final int samples = 4;
		int covered = 0;
		for (int sy = 0; sy < samples; sy++) {
			for (int sx = 0; sx < samples; sx++) {
				float sampleX = px + (sx + 0.5F) / samples;
				float sampleY = py + (sy + 0.5F) / samples;
				if (shapeContains(ShapeElement.Type.TRIANGLE, sampleX - x, sampleY - y, w, h)) {
					continue;
				}
				float dist = Math.min(
					pointSegmentDistance(sampleX, sampleY, ax, ay, bx, by),
					Math.min(pointSegmentDistance(sampleX, sampleY, bx, by, cx, cy), pointSegmentDistance(sampleX, sampleY, cx, cy, ax, ay))
				);
				if (dist <= stroke) {
					covered++;
				}
			}
		}
		return covered / (float)(samples * samples);
	}

	private static float pointSegmentDistance(float px, float py, float ax, float ay, float bx, float by) {
		float vx = bx - ax;
		float vy = by - ay;
		float len2 = vx * vx + vy * vy;
		if (len2 <= 1.0E-6F) {
			return (float)Math.hypot(px - ax, py - ay);
		}
		float t = ((px - ax) * vx + (py - ay) * vy) / len2;
		t = Mth.clamp(t, 0.0F, 1.0F);
		float dx = px - (ax + vx * t);
		float dy = py - (ay + vy * t);
		return (float)Math.hypot(dx, dy);
	}

	private static boolean shapeContains(ShapeElement.Type type, float x, float y, float w, float h) {
		if (x < 0.0F || x > w || y < 0.0F || y > h) {
			return false;
		}
		switch (type) {
			case CIRCLE -> {
				float rx = Math.max(0.0001F, w * 0.5F);
				float ry = Math.max(0.0001F, h * 0.5F);
				float nx = (x - w * 0.5F) / rx;
				float ny = (y - h * 0.5F) / ry;
				return nx * nx + ny * ny <= 1.0F;
			}
			case DIAMOND -> {
				float rx = Math.max(0.0001F, w * 0.5F);
				float ry = Math.max(0.0001F, h * 0.5F);
				return Math.abs(x - w * 0.5F) / rx + Math.abs(y - h * 0.5F) / ry <= 1.0F;
			}
			case TRIANGLE -> {
				float t = h <= 0.0F ? 0.0F : y / h;
				float half = w * 0.5F * t;
				return Math.abs(x - w * 0.5F) <= half;
			}
			default -> {
				return true;
			}
		}
	}

	private static void closeShapeMask(ShapeMaskTexture tex) {
		if (tex == null || tex.texture == null) {
			return;
		}
		try {
			tex.texture.close();
		} catch (Throwable ignored) {
		}
	}

	private record ShapeMaskKey(ShapeElement.Type type, int w, int h, int innerW, int innerH) {
	}

	private record ShapeMaskTexture(ResourceLocation id, DynamicTexture texture) {
	}
}
