package com.wwaypoints.render;

import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.PercentAlpha;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointIcons;
import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.preset.LabelGlobals;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;

/** Renders the pre-composer label style retained for compatibility. */
final class LegacyWaypointLabelRenderer {
	private static final int BOX_GAP_PX = 3;
	private static final int BASE_ICON_PX = 16;
	private static final float UNIFIED_REF_PX = BASE_ICON_PX;
	private static final float NORM_ICON = 1.0F;
	private static final int DISTANCE_NEAR_FADE_START_BLOCKS = 20;
	private static final int DISTANCE_NEAR_FADE_END_BLOCKS = 16;

	private LegacyWaypointLabelRenderer() {
	}

	static void draw(
			GuiGraphics g,
		Font font,
		Minecraft mc,
		ModConfig cfg,
		WaypointManager waypointManager,
		Waypoint wp,
		double playerX,
		double playerY,
		double playerZ,
		double worldX,
		double worldY,
		double worldZ,
		double camDistance,
		float alphaMul,
			float iconScale,
			boolean showDistance,
			float screenX,
			float screenY,
			float fovScaleMul,
			float angleDotProduct
		) {
			int bgAlpha = PercentAlpha.toAlpha(cfg.labelOpacityPercent, 255);
			int bgA = Mth.clamp(Math.round(bgAlpha * alphaMul), 0, 255);
			int textA = Mth.clamp(Math.round(255.0f * alphaMul), 0, 255);
		if (bgA <= 0 && textA <= 0) {
			return;
		}

		Waypoint.LabelType labelType = wp.getLabelType();
		if (labelType == Waypoint.LabelType.NONE) {
			labelType = Waypoint.LabelType.INITIAL;
		}

		boolean presetBackedStyle = labelType == Waypoint.LabelType.STYLIST
			|| wp.hasSourcePresetId()
			|| wp.hasLabelComposition()
			|| LabelPresetStore.defaultPresetIdForWaypoint(wp, cfg) != null;
		if (presetBackedStyle) {
			LabelComposition comp = LabelPresetStore.effectiveComposition(wp, cfg);
			if (comp != null) {
				LabelGlobals globals = LabelPresetStore.effectiveGlobals(wp);
				float effectiveIconScale = globals != null ? globals.totalScale : iconScale;
				LabelCompositionRenderer.drawLabelComposition(g, font, mc, cfg, comp, wp, camDistance, alphaMul, effectiveIconScale, screenX, screenY, fovScaleMul, angleDotProduct);
				return;
			}
		}

		if (presetBackedStyle && cfg.defaultLabelComposition != null) {
			LabelCompositionRenderer.drawLabelComposition(g, font, mc, cfg, cfg.defaultLabelComposition, wp, camDistance, alphaMul, iconScale, screenX, screenY, fovScaleMul, angleDotProduct);
			return;
		}

		double exactDistanceBlocks = distanceToPlayerDistance(worldX, worldY, worldZ, playerX, playerY, playerZ);
		int distanceBlocks = (int) Math.round(exactDistanceBlocks);
		String distanceText = showDistance ? wp.getDistanceLabel(distanceBlocks) : null;
		LabelGlobals globals = LabelPresetStore.effectiveGlobals(wp);
		float distanceAlphaMul = distanceText != null && !distanceText.isEmpty()
			? distanceDisplayAlpha(cfg, globals, exactDistanceBlocks)
			: 1.0f;

			float userScale = Mth.clamp(iconScale, 0.05f, 20.0f);
			// Use this waypoint's bound preset curve (if any), else fall back to cfg.
			com.wwaypoints.client.label.preset.LabelPresetStore.CurveParams curveLegacy =
				com.wwaypoints.client.label.preset.LabelPresetStore.effectiveCurveFor(wp, cfg);
			float scale = LabelScaleMath.computeFinalScaleDefault(userScale, camDistance, curveLegacy);
			if (Float.isFinite(fovScaleMul) && fovScaleMul > 0.000001f) {
				scale *= fovScaleMul;
			}
			scale = Mth.clamp(scale, 0.01f, 200.0f);
			LabelGlobals legacyGlobals = LabelPresetStore.effectiveGlobals(wp);
			float labelContentScale = Mth.clamp(legacyGlobals != null ? legacyGlobals.labelContentScale : cfg.labelContentScale, 0.25f, 3.0f);
			float distanceContentScale = Mth.clamp(legacyGlobals != null ? legacyGlobals.distanceContentScale : cfg.distanceContentScale, 0.25f, 3.0f);

		com.wwaypoints.client.compat.GuiCompat.pose(g).pushMatrix();
		com.wwaypoints.client.compat.GuiCompat.pose(g).scale(scale, scale);
		com.wwaypoints.client.compat.GuiCompat.pose(g).translate(screenX / scale, screenY / scale);

		int baseBgRgb = cfg.colorLabels ? (wp.getColor() & 0xFFFFFF) : 0x000000;
		int bgArgb = (bgA << 24) | baseBgRgb;
		int textArgb = (textA << 24) | 0xFFFFFF;
		int shadowArgb = shadowColor(cfg, wp.getColor(), textA);

		int padPx = Mth.clamp(Math.round(cfg.labelBgPad), 0, 24);

		String mainText = null;
		String mainLetter = null;
		ItemStack mainItem = null;
		net.minecraft.resources.ResourceLocation mainTex = null;
		int contentW;
		int contentH;
		float activeTextNormalization = TextInkMetrics.normalizeToHeight(UNIFIED_REF_PX, TextInkMetrics.referenceLineHeight(font));
		float normFactor;
		if (labelType == Waypoint.LabelType.TEXT) {
			String base = wp.getType() == Waypoint.Type.CLUMP && waypointManager != null ? waypointManager.getClumpBaseName(wp) : wp.getBoxTextOrPositionLabel();
			mainText = base != null ? base : "";
			contentW = Math.max(0, font.width(mainText));
			contentH = font.lineHeight;
			normFactor = activeTextNormalization;
		} else {
			if (labelType == Waypoint.LabelType.INITIAL || wp.getIconLabelMode() == Waypoint.IconLabelMode.FIRST_LETTER) {
				// For clumps with no user-provided name, render "W" (same rule as normal waypoints),
				// even though the UI may show an auto-generated fallback display name like "Clump 1".
				mainLetter = wp.getFirstLetterOrW();
				if (cfg.initialAlwaysCapitalize && mainLetter != null && !mainLetter.isEmpty()) {
					mainLetter = mainLetter.toUpperCase(Locale.ROOT);
				}
				contentW = Math.max(0, font.width(mainLetter));
				contentH = font.lineHeight;
				normFactor = activeTextNormalization;
			} else {
				String iconId = wp.getIconId();
				mainTex = WaypointIcons.texture(iconId);
				if (mainTex == null) {
					mainItem = WaypointIcons.stack(iconId);
				}
				if (mainTex == null && mainItem == null) {
					String fallbackId = (cfg.labelIconFallbackId == null || cfg.labelIconFallbackId.isBlank()) ? "minecraft:grass_block" : cfg.labelIconFallbackId;
					mainTex = WaypointIcons.texture(fallbackId);
					if (mainTex == null) {
						mainItem = WaypointIcons.stack(fallbackId);
					}
				}
				contentW = BASE_ICON_PX;
				contentH = BASE_ICON_PX;
				normFactor = NORM_ICON;
			}
		}

		// Unified-height rule: every element renders at the same content height at slider 1.00.
		// Icon stays at BASE_ICON_PX; text/letter rescale from the active font's line height.
		float mainContentScale = labelContentScale * normFactor;
		int mainBoxW = Math.max(1, (int) Math.ceil(contentW * mainContentScale) + padPx * 2);
		int mainBoxH = Math.max(1, (int) Math.ceil(contentH * mainContentScale) + padPx * 2);
		if (mainLetter != null && cfg.initialSquareBackground) {
			int size = Math.max(mainBoxW, mainBoxH);
			mainBoxW = size;
			mainBoxH = size;
		}
		// Keep boxes even-sized so integer centering doesn't bias to top/left when dimensions are odd.
		if ((mainBoxW & 1) == 1) mainBoxW++;
		if ((mainBoxH & 1) == 1) mainBoxH++;
		int mainX0 = -mainBoxW / 2;
		int mainY0 = -mainBoxH / 2;

		if (bgA > 0) {
			g.fill(mainX0, mainY0, mainX0 + mainBoxW, mainY0 + mainBoxH, bgArgb);
		}

		if (mainItem != null) {
			com.wwaypoints.client.compat.GuiCompat.pose(g).pushMatrix();
			com.wwaypoints.client.compat.GuiCompat.pose(g).scale(mainContentScale, mainContentScale);
			float a = Mth.clamp(alphaMul, 0.0f, 1.0f);
			int iconA = Mth.clamp(Math.round(255.0f * a), 0, 255);
			WaypointLabelGraphics.renderItemWithAlpha(g, mc, mainItem, -BASE_ICON_PX / 2, -BASE_ICON_PX / 2, iconA);
			com.wwaypoints.client.compat.GuiCompat.pose(g).popMatrix();
		} else if (mainTex != null) {
			com.wwaypoints.client.compat.GuiCompat.pose(g).pushMatrix();
			com.wwaypoints.client.compat.GuiCompat.pose(g).scale(mainContentScale, mainContentScale);
			int a = Mth.clamp(Math.round(255.0f * Mth.clamp(alphaMul, 0.0f, 1.0f)), 0, 255);
			int argb = (a << 24) | 0xFFFFFF;
			WaypointLabelGraphics.blitNearest(g, mc, mainTex, -BASE_ICON_PX / 2, -BASE_ICON_PX / 2, BASE_ICON_PX, BASE_ICON_PX, argb);
			com.wwaypoints.client.compat.GuiCompat.pose(g).popMatrix();
		} else if (mainText != null) {
			WaypointLabelGraphics.drawCenteredStringScaled(g, font, mainText, 0, 0, textArgb, shadowArgb, mainContentScale);
		} else if (mainLetter != null) {
			WaypointLabelGraphics.drawCenteredStringScaled(g, font, mainLetter, 0, 0, textArgb, shadowArgb, mainContentScale);
		}

		if (distanceText != null && !distanceText.isEmpty()) {
			int distanceBgA = Mth.clamp(Math.round(bgA * distanceAlphaMul), 0, 255);
			int distanceTextA = Mth.clamp(Math.round(textA * distanceAlphaMul), 0, 255);
			int distanceTextArgb = (distanceTextA << 24) | 0xFFFFFF;
			int distanceShadowArgb = shadowColor(cfg, wp.getColor(), distanceTextA);
			int distW = Math.max(0, font.width(distanceText));
			int distH = font.lineHeight;
			float effectiveDistanceScale = distanceContentScale * activeTextNormalization;
			int distBoxW = Math.max(1, (int) Math.ceil(distW * effectiveDistanceScale) + padPx * 2);
			int distBoxH = Math.max(1, (int) Math.ceil(distH * effectiveDistanceScale) + padPx * 2);
			if ((distBoxW & 1) == 1) distBoxW++;
			if ((distBoxH & 1) == 1) distBoxH++;
			int distCenterY = (mainBoxH / 2) + BOX_GAP_PX + (distBoxH / 2);
			int distX0 = -distBoxW / 2;
			int distY0 = distCenterY - distBoxH / 2;
			if (distanceBgA > 0) {
				int distanceBgArgb = (distanceBgA << 24) | baseBgRgb;
				g.fill(distX0, distY0, distX0 + distBoxW, distY0 + distBoxH, distanceBgArgb);
			}
			com.wwaypoints.client.compat.GuiCompat.pose(g).pushMatrix();
			com.wwaypoints.client.compat.GuiCompat.pose(g).translate(0.0f, distCenterY);
			WaypointLabelGraphics.drawCenteredStringScaled(g, font, distanceText, 0, 0, distanceTextArgb, distanceShadowArgb, effectiveDistanceScale);
			com.wwaypoints.client.compat.GuiCompat.pose(g).popMatrix();
		}

		com.wwaypoints.client.compat.GuiCompat.pose(g).popMatrix();
	}


	private static boolean tunerOverrideActive() {
		return false;
	}

	private static float distanceDisplayAlpha(ModConfig config, LabelGlobals globals, double distanceBlocks) {
		if (tunerOverrideActive() || (globals != null ? globals.alwaysShowDistance : config == null || config.alwaysShowDistance)) {
			return 1.0F;
		}
		if (distanceBlocks >= DISTANCE_NEAR_FADE_START_BLOCKS) return 1.0F;
		if (distanceBlocks <= DISTANCE_NEAR_FADE_END_BLOCKS) return 0.0F;
		return Mth.clamp((float) ((distanceBlocks - DISTANCE_NEAR_FADE_END_BLOCKS)
			/ (DISTANCE_NEAR_FADE_START_BLOCKS - DISTANCE_NEAR_FADE_END_BLOCKS)), 0.0F, 1.0F);
	}

	private static int shadowColor(ModConfig config, int waypointRgb, int textAlpha) {
		if (config.labelTextShadow != null && !config.labelTextShadow) return 0;
		float opacity = Mth.clamp(config.labelTextShadowOpacityPercent, 0, 100) / 100.0F;
		int alpha = Mth.clamp(Math.round(textAlpha * opacity), 0, 255);
		return alpha > 0 ? alpha << 24 : 0;
	}

	private static double distanceToPlayerDistance(
		double worldX, double worldY, double worldZ, double playerX, double playerY, double playerZ
	) {
		double dx = worldX - playerX;
		double dy = worldY - playerY;
		double dz = worldZ - playerZ;
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
	}
}
