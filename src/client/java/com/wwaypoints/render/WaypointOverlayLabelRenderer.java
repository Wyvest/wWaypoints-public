package com.wwaypoints.render;

import com.mojang.blaze3d.opengl.GlSampler;
import com.wwaypoints.client.ClumpData;
import com.wwaypoints.client.GroupData;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointFadeDefaults;
import com.wwaypoints.client.WaypointIcons;
import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.ResolvedWaypointSettings;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.label.compose.AngleVisibility;
import com.wwaypoints.client.label.compose.DistanceElement;
import com.wwaypoints.client.label.compose.ElementStyle;
import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.ShapeElement;
import com.wwaypoints.client.label.compose.TextElement;
import com.wwaypoints.client.label.preset.LabelGlobals;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import com.wwaypoints.client.mixin.GameRendererAccessor;
import com.wwaypoints.client.mixin.GuiGraphicsAccessor;
import com.wwaypoints.wWaypointsClient;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.state.BlitRenderState;
import net.minecraft.client.gui.render.state.GuiItemRenderState;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.item.TrackingItemStackRenderState;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Matrix3x2f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalDouble;

public final class WaypointOverlayLabelRenderer {
	private static final int SOFT_CAP = 200;
	private static final int BOX_GAP_PX = 3;
	private static final int BASE_ICON_PX = 16;
	// Normalize each label element to a unified visual height (icon natural size)
	// so slider 1.00 means the same height for Text, Icon, and Distance.
	private static final float UNIFIED_REF_PX = (float) BASE_ICON_PX;
	private static final float NORM_TEXT = UNIFIED_REF_PX / 9f;
	private static final float NORM_ICON = 1f;
	private static final float NORM_DISTANCE = UNIFIED_REF_PX / 9f;
	private static final float SHAPE_ICON_FOOTPRINT_SCALE = 1.2F;
	private static final float COMPOSITION_ELEMENT_SCALE_BASELINE = 0.7F;
	private static final float COMPOSITION_ELEMENT_SCALE_MIN = 0.25F;
	private static final float COMPOSITION_ELEMENT_SCALE_MAX = 2.0F;
	private static final float AIM_TOP_FULL_ANGLE_DEG = 2.0F;
	private static final float AIM_TOP_FADE_ANGLE_DEG = 7.0F;
	private static final float AIM_TOP_ACTIVATE_MIN_ALPHA = 0.72F;
	private static final float AIM_TOP_FADE_IN_PER_SEC = 9.0F;
	private static final float AIM_TOP_FADE_OUT_PER_SEC = 20.0F;

	// â”€â”€â”€ Universal scaling protocol â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€
	// ONE anchor table (cfg.universalAnchorSizes) defines target rendered label-height in pixels
	// at each of the 7 distance buckets in ModConfig.UNIVERSAL_ANCHOR_DISTANCES. Every label
	// renders to that target height regardless of its natural composition size â€” element scales
	// only affect proportions within the label.
	private static final double HIDE_FADE_RANGE_BLOCKS = 8.0;
	private static final float LAYER_FACING_FADE_ANGLE_DEG = 5.0F;
	private static final float LAYER_FACING_HIDE_ANGLE_DEG = 9.0F;
	private static final int DISTANCE_NEAR_FADE_START_BLOCKS = 20;
	private static final int DISTANCE_NEAR_FADE_END_BLOCKS = 16;
	private static final String WAYPOINT_ICON_ALPHA_PREFIX = "wwaypoints_icon_alpha:";
	private static volatile GpuSampler ICON_LABEL_NEAREST_SAMPLER;

	private static final Map<String, DoubleRef> GROUP_MIN_DIST_SQ = new HashMap<>();
	private static final float[] TMP_SCREEN = new float[2];
	private static final double[] TMP_POS3 = new double[3];

	private static Waypoint[] tmpWaypoints = new Waypoint[SOFT_CAP];
	private static double[] tmpDistSq = new double[SOFT_CAP];
	private static double[] tmpWorldX = new double[SOFT_CAP];
	private static double[] tmpWorldY = new double[SOFT_CAP];
	private static double[] tmpWorldZ = new double[SOFT_CAP];
	private static float[] tmpAlpha = new float[SOFT_CAP];
	private static float[] tmpIconScale = new float[SOFT_CAP];
	private static boolean[] tmpShowDistance = new boolean[SOFT_CAP];
	private static float[] tmpFacingDot = new float[SOFT_CAP];
	private static float[] tmpAimTopAlpha = new float[SOFT_CAP];
	private static float[] tmpOverlapDimAlpha = new float[SOFT_CAP];
	private static float[] tmpScreenX = new float[SOFT_CAP];
	private static float[] tmpScreenY = new float[SOFT_CAP];
	private static boolean[] tmpScreenVisible = new boolean[SOFT_CAP];
	private static boolean[] tmpAimTopEligible = new boolean[SOFT_CAP];
	private static boolean[] tmpOverlayDrawn = new boolean[SOFT_CAP];
	private static final Map<String, Float> AIM_TOP_ALPHA_BY_ID = new HashMap<>();
	private static long aimTopLastUpdateMs;

	private WaypointOverlayLabelRenderer() {
	}


	private static double labelEyeOffsetFor(ModConfig cfg, Waypoint wp) {
		if (cfg == null) {
			return 0.0;
		}
		LabelGlobals globals = LabelPresetStore.effectiveGlobals(wp);
		if (globals != null && Float.isFinite(globals.labelEyeOffset)) {
			return globals.labelEyeOffset;
		}
		float base = cfg.labelEyeOffset;
		if (wp == null) {
			return base;
		}
		ModConfig.TypeDefaults d;
		if (wp.getType() == Waypoint.Type.CLUMP) {
			d = cfg.clumpDefaults;
		} else if (wp.getType() == Waypoint.Type.NORMAL) {
			d = cfg.singleWaypointDefaults;
		} else {
			return base;
		}
		if (d != null && d.overrideLabelStylist && d.labelEyeOffset != null && Float.isFinite(d.labelEyeOffset)) {
			return d.labelEyeOffset;
		}
		return base;
	}

	private static boolean tunerOverrideActive() {
		return false;
	}

	private static float distanceDisplayAlpha(ModConfig cfg, double distanceBlocks) {
		if (tunerOverrideActive()) return 1.0f;
		if (cfg == null || cfg.alwaysShowDistance) {
			return 1.0f;
		}
		if (distanceBlocks >= DISTANCE_NEAR_FADE_START_BLOCKS) {
			return 1.0f;
		}
		if (distanceBlocks <= DISTANCE_NEAR_FADE_END_BLOCKS) {
			return 0.0f;
		}
		float fade = (float) ((distanceBlocks - DISTANCE_NEAR_FADE_END_BLOCKS)
			/ (double) (DISTANCE_NEAR_FADE_START_BLOCKS - DISTANCE_NEAR_FADE_END_BLOCKS));
		return Mth.clamp(fade, 0.0f, 1.0f);
	}

	private static float distanceDisplayAlpha(ModConfig cfg, LabelGlobals globals, double distanceBlocks) {
		if (tunerOverrideActive()) return 1.0f;
		if (globals == null) {
			return distanceDisplayAlpha(cfg, distanceBlocks);
		}
		if (globals.alwaysShowDistance) {
			return 1.0f;
		}
		if (distanceBlocks >= DISTANCE_NEAR_FADE_START_BLOCKS) {
			return 1.0f;
		}
		if (distanceBlocks <= DISTANCE_NEAR_FADE_END_BLOCKS) {
			return 0.0f;
		}
		float fade = (float) ((distanceBlocks - DISTANCE_NEAR_FADE_END_BLOCKS)
			/ (double) (DISTANCE_NEAR_FADE_START_BLOCKS - DISTANCE_NEAR_FADE_END_BLOCKS));
		return Mth.clamp(fade, 0.0f, 1.0f);
	}

	static float layerHideWhenNearAlpha(double distanceBlocks) {
		if (distanceBlocks >= DISTANCE_NEAR_FADE_START_BLOCKS) {
			return 1.0F;
		}
		if (distanceBlocks <= DISTANCE_NEAR_FADE_END_BLOCKS) {
			return 0.0F;
		}
		float fade = (float)((distanceBlocks - DISTANCE_NEAR_FADE_END_BLOCKS)
			/ (double)(DISTANCE_NEAR_FADE_START_BLOCKS - DISTANCE_NEAR_FADE_END_BLOCKS));
		return Mth.clamp(fade, 0.0F, 1.0F);
	}

	public static void clearSpriteCache() {
		// no-op; icons are rendered via GuiGraphics#renderItem which uses vanilla caches
	}

	private record RenderFrame(
		Minecraft mc,
		Font font,
		Vec3 camPos,
		Quaternionf camRot,
		int screenW,
		int screenH,
		double focalLength,
		double centerX,
		double centerY,
		float labelFovScaleMul,
		float viewportMargin,
		double playerX,
		double playerY,
		double playerZ,
		boolean hideActive,
		int hideThreshold,
		double hideThresholdSq,
		boolean itemFocus,
		com.wwaypoints.client.WaypointMenuNavigation.State navState
	) {}

	private record SelectionState(int selected, double farthest, int farthestIdx) {}

	public static void render(GuiGraphics guiGraphics, DeltaTracker tickDelta, WaypointManager waypointManager, ModConfig cfg) {
		if (guiGraphics == null || waypointManager == null || cfg == null) {
			return;
		}

		RenderFrame frame = createRenderFrame(tickDelta, cfg);
		if (frame == null) {
			return;
		}

		resetGroupMinDistSq();
		updateGroupMinDistSq(waypointManager, frame.playerX, frame.playerY, frame.playerZ, frame.navState);

		SelectionState state = new SelectionState(0, Double.NEGATIVE_INFINITY, -1);
		state = gatherWaypointLabels(waypointManager, cfg, frame, state);
		state = gatherCollapsedGroupLabels(waypointManager, cfg, frame, state);
		int selected = state.selected();

		updateScreenFocusEligibility(
			selected,
			frame.camPos.x, frame.camPos.y, frame.camPos.z,
			frame.camRot,
			frame.focalLength,
			frame.centerX,
			frame.centerY,
			frame.screenW,
			frame.screenH,
			frame.viewportMargin
		);
		updateAimTopAlphas(selected);
		insertionSortByDistSq(tmpDistSq, selected);

		drawBaseLabelPass(guiGraphics, waypointManager, cfg, frame, selected);
		drawAimOverlayLabelPass(guiGraphics, waypointManager, cfg, frame, selected);
	}

	private static RenderFrame createRenderFrame(DeltaTracker tickDelta, ModConfig cfg) {
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.level == null || mc.player == null) {
			return null;
		}

		boolean hideActive = wWaypointsClient.areWaypointsHidden();
		int hideThreshold = Math.max(0, cfg.hideWaypointsDistanceThreshold);
		double hideThresholdSq = (double) hideThreshold * (double) hideThreshold;
		if (hideActive && hideThreshold <= 0) {
			return null;
		}

		Font font = mc.font;
		if (font == null) {
			return null;
		}

		int screenW = mc.getWindow().getGuiScaledWidth();
		int screenH = mc.getWindow().getGuiScaledHeight();
		if (screenW <= 0 || screenH <= 0) {
			return null;
		}

		Camera cam = mc.gameRenderer.getMainCamera();
		Vec3 camPos = cam.position();
		Quaternionf camRot = cam.rotation();

		float partialTick = tickDelta != null ? tickDelta.getGameTimeDeltaPartialTick(true) : 0.0f;
		float rawFovDeg = ((GameRendererAccessor) (Object) mc.gameRenderer).wwaypoints$invokeGetFov(cam, partialTick, true);
		float fovDeg = LabelProjection.sanitizeFovDegrees(rawFovDeg, (float) mc.options.fov().get());
		double focalLength = (screenH * 0.5) / Math.tan(Math.toRadians(fovDeg) * 0.5);
		double centerX = screenW * 0.5;
		double centerY = screenH * 0.5;

		float labelFovScaleMul = 1.0f;
		if (cfg.ignoreFov) {
			float referenceFovDeg = cfg.ignoreFovBaselineDeg;
			if (!Float.isFinite(referenceFovDeg) || referenceFovDeg < 10.0f || referenceFovDeg > 170.0f) {
				referenceFovDeg = (float) mc.options.fov().get();
			}
			labelFovScaleMul = LabelProjection.fovScaleMultiplier(fovDeg, referenceFovDeg);
		}
		float viewportMargin = LabelProjection.viewportMargin(screenW, screenH, labelFovScaleMul);

		return new RenderFrame(
			mc,
			font,
			camPos,
			camRot,
			screenW,
			screenH,
			focalLength,
			centerX,
			centerY,
			labelFovScaleMul,
			viewportMargin,
			mc.player.getX(),
			mc.player.getY(),
			mc.player.getZ(),
			hideActive,
			hideThreshold,
			hideThresholdSq,
			wWaypointsClient.isWaypointMenuItemFocusActive(),
			wWaypointsClient.getWaypointMenuNavigationForCurrentContext()
		);
	}

	private static SelectionState gatherWaypointLabels(WaypointManager waypointManager, ModConfig cfg, RenderFrame frame, SelectionState state) {

		List<Waypoint> waypoints = waypointManager.getInternal();
		for (int i = 0; i < waypoints.size(); i++) {
			Waypoint wp = waypoints.get(i);
			if (wp == null) continue;
			if (wp.getType() != Waypoint.Type.NORMAL && wp.getType() != Waypoint.Type.CLUMP) continue;
			if (waypointManager.isHiddenIncludingGroup(wp, frame.navState)) continue;
			if (!wWaypointsClient.allowsWaypointInWaypointMenuNavigationScope(wp.getId())) continue;
			if (!wp.getDisplayMode().includesLabel()) continue;

			String groupId = waypointManager.getGroupIdForWaypoint(wp.getId());
			boolean groupCollapseEnabled = groupId != null && !frame.itemFocus;
			if (groupCollapseEnabled) {
				double cutoff = Math.max(0.0, cfg.groupCollapseDistance);
				Waypoint group = groupId != null ? waypointManager.getById(groupId) : null;
				if (group != null && group.getType() == Waypoint.Type.GROUP && group.hasGroupCollapseDistanceOverride()) {
					cutoff = Math.max(0.0, group.getGroupCollapseDistanceOverride());
				}
				double groupCollapseDistSq = cutoff * cutoff;
				double minSq = groupMinDistSq(groupId);
				if (minSq != Double.POSITIVE_INFINITY && minSq > groupCollapseDistSq) {
					continue;
				}
			}

			labelBasePos(waypointManager, wp, TMP_POS3);
			double wx = TMP_POS3[0];
			double wy = TMP_POS3[1];
			double wz = TMP_POS3[2];

			double dxP = wx - frame.playerX;
			double dyP = wy - frame.playerY;
			double dzP = wz - frame.playerZ;
			double playerDistSq = dxP * dxP + dyP * dyP + dzP * dzP;
			double playerDist = Math.sqrt(playerDistSq);
			LabelGlobals labelGlobals = LabelPresetStore.effectiveGlobals(wp);
			float alphaMul = waypointLabelAlpha(waypointManager, cfg, frame, wp, groupId, groupCollapseEnabled, labelGlobals, playerDistSq, playerDist, dxP, dzP);
			if (alphaMul <= 0.02f) {
				continue;
			}

			double worldY = wy + labelEyeOffsetFor(cfg, wp);
			double lx = wx - frame.camPos.x;
			double ly = worldY - frame.camPos.y;
			double lz = wz - frame.camPos.z;
			double camDistSq = lx * lx + ly * ly + lz * lz;

			ResolvedWaypointSettings settings = waypointManager.resolveSettings(wp, cfg);
			if (settings == null) continue;
			float resolvedIconScale = settings.iconScale;
			boolean resolvedShowDistance = settings.showDistance;
			if (labelGlobals != null) {
				resolvedIconScale = labelGlobals.totalScale;
				resolvedShowDistance = labelGlobals.showDistance;
			}
			float facingDot = LabelProjection.cameraFacingDot(frame.camRot, wx - frame.camPos.x, worldY - frame.camPos.y, wz - frame.camPos.z);
			state = addSelectedLabel(state, wp, camDistSq, wx, worldY, wz, alphaMul, resolvedIconScale, resolvedShowDistance, facingDot);
		}
		return state;
	}

	private static float waypointLabelAlpha(
		WaypointManager waypointManager,
		ModConfig cfg,
		RenderFrame frame,
		Waypoint wp,
		String groupId,
		boolean groupCollapseEnabled,
		LabelGlobals labelGlobals,
		double playerDistSq,
		double playerDist,
		double dxP,
		double dzP
	) {
		float hideFade = hiddenWaypointFade(frame, playerDistSq, playerDist);
		if (hideFade <= 0.02f) {
			return 0.0f;
		}
		float groupFade = groupCollapsedMemberFade(waypointManager, cfg, groupId, groupCollapseEnabled, playerDist);
		if (groupFade <= 0.0f) {
			return 0.0f;
		}
		float alphaMul = groupFade * hideFade;
		if (wp.getType() != Waypoint.Type.GROUP) {
			alphaMul *= waypointDistanceFadeAlpha(cfg, wp, labelGlobals, playerDist, dxP, dzP);
		}
		return alphaMul;
	}

	private static float hiddenWaypointFade(RenderFrame frame, double playerDistSq, double playerDist) {
		if (!frame.hideActive) {
			return 1.0f;
		}
		if (playerDistSq > frame.hideThresholdSq) {
			return 0.0f;
		}
		double fadeStart = Math.max(0.0, frame.hideThreshold - HIDE_FADE_RANGE_BLOCKS);
		if (playerDist <= fadeStart) {
			return 1.0f;
		}
		float hideFade = (float) ((frame.hideThreshold - playerDist) / Math.max(0.001, HIDE_FADE_RANGE_BLOCKS));
		return Mth.clamp(hideFade, 0.0f, 1.0f);
	}

	private static float groupCollapsedMemberFade(WaypointManager waypointManager, ModConfig cfg, String groupId, boolean enabled, double playerDist) {
		if (!enabled) {
			return 1.0f;
		}
		double groupDist = playerDist;
		if (groupId != null) {
			double minSq = groupMinDistSq(groupId);
			if (minSq != Double.POSITIVE_INFINITY) {
				groupDist = Math.sqrt(minSq);
			}
		}
		double cutoff = Math.max(0.0, cfg.groupCollapseDistance);
		Waypoint group = groupId != null ? waypointManager.getById(groupId) : null;
		if (group != null && group.getType() == Waypoint.Type.GROUP && group.hasGroupCollapseDistanceOverride()) {
			cutoff = Math.max(0.0, group.getGroupCollapseDistanceOverride());
		}
		double start = Math.max(0.0, cutoff - 6.0);
		if (groupDist >= cutoff) {
			return 0.0f;
		}
		if (groupDist > start) {
			return (float) (1.0 - (groupDist - start) / (cutoff - start));
		}
		return 1.0f;
	}

	private static float waypointDistanceFadeAlpha(ModConfig cfg, Waypoint wp, LabelGlobals labelGlobals, double playerDist, double dxP, double dzP) {
		double fadeStart = 0.0;
		double fadeEnd = 0.0;
		if (wp.hasLabelFadeRangeOverride()) {
			fadeStart = wp.getLabelFadeStartBlocksOverride();
			fadeEnd = wp.getLabelFadeEndBlocksOverride();
		} else if (labelGlobals != null && labelGlobals.labelFadeStartBlocks != null && labelGlobals.labelFadeEndBlocks != null) {
			fadeStart = labelGlobals.labelFadeStartBlocks;
			fadeEnd = labelGlobals.labelFadeEndBlocks;
		} else if (wp.isAutoSupplyDrop()) {
			ModConfig.HopliteAppearance a = cfg != null ? cfg.hopliteSupplyDropAppearance : null;
			fadeStart = (a != null && a.labelFadeStartBlocks != null) ? a.labelFadeStartBlocks : WaypointFadeDefaults.HOPLITE_SUPPLY_LABEL_FADE_START_BLOCKS;
			fadeEnd = (a != null && a.labelFadeEndBlocks != null) ? a.labelFadeEndBlocks : WaypointFadeDefaults.HOPLITE_SUPPLY_LABEL_FADE_END_BLOCKS;
		} else if (wWaypointsClient.isAutoPickWaypoint(wp)) {
			ModConfig.HopliteAppearance a = cfg != null ? cfg.hopliteAutoPickAppearance : null;
			fadeStart = (a != null && a.labelFadeStartBlocks != null) ? a.labelFadeStartBlocks : WaypointFadeDefaults.HOPLITE_AUTO_PICK_LABEL_FADE_START_BLOCKS;
			fadeEnd = (a != null && a.labelFadeEndBlocks != null) ? a.labelFadeEndBlocks : WaypointFadeDefaults.HOPLITE_AUTO_PICK_LABEL_FADE_END_BLOCKS;
		} else if (wp.isDeathWaypoint()) {
			ModConfig.HopliteAppearance a = cfg != null ? cfg.deathWaypointAppearance : null;
			fadeStart = (a != null && a.labelFadeStartBlocks != null) ? a.labelFadeStartBlocks : WaypointFadeDefaults.DEATH_LABEL_FADE_START_BLOCKS;
			fadeEnd = (a != null && a.labelFadeEndBlocks != null) ? a.labelFadeEndBlocks : WaypointFadeDefaults.DEATH_LABEL_FADE_END_BLOCKS;
		} else if (cfg != null) {
			fadeStart = cfg.labelFadeStartBlocks != null ? cfg.labelFadeStartBlocks : 0.0;
			fadeEnd = cfg.labelFadeEndBlocks != null ? cfg.labelFadeEndBlocks : 0.0;
		}
		fadeStart = Math.max(0.0, fadeStart);
		fadeEnd = Math.max(0.0, fadeEnd);
		if (fadeStart < fadeEnd) {
			double tmp = fadeStart;
			fadeStart = fadeEnd;
			fadeEnd = tmp;
		}
		if (fadeStart <= 0.0 && fadeEnd <= 0.0) {
			return 1.0f;
		}
		double distForFade = wp.isAutoSupplyDrop() ? Math.sqrt(dxP * dxP + dzP * dzP) : playerDist;
		if (distForFade <= fadeEnd) {
			return 0.0f;
		}
		if (distForFade < fadeStart && fadeStart > fadeEnd) {
			double t = (distForFade - fadeEnd) / Math.max(0.001, (fadeStart - fadeEnd));
			return (float) Mth.clamp(t, 0.0, 1.0);
		}
		return 1.0f;
	}

	private static SelectionState gatherCollapsedGroupLabels(WaypointManager waypointManager, ModConfig cfg, RenderFrame frame, SelectionState state) {

		for (Map.Entry<String, GroupData> entry : waypointManager.getGroupsByIdInternal().entrySet()) {
			String groupId = entry.getKey();
			GroupData data = entry.getValue();
			if (groupId == null || data == null) continue;

			double minSq = groupMinDistSq(groupId);
			if (minSq == Double.POSITIVE_INFINITY) continue;

			Waypoint group = waypointManager.getById(groupId);
			if (group == null || group.getType() != Waypoint.Type.GROUP) continue;
			if (waypointManager.isHiddenIncludingGroup(group, frame.navState)) continue;
			if (!wWaypointsClient.allowsWaypointInWaypointMenuNavigationScope(groupId)) continue;
			if (!group.getDisplayMode().includesLabel()) continue;

			if (data.size() <= 0) continue;

			double sumX = 0.0;
			double sumY = 0.0;
			double sumZ = 0.0;
			int count = 0;
			List<String> memberIds = data.getMemberIds();
			for (int i = 0; i < memberIds.size(); i++) {
				Waypoint member = waypointManager.getById(memberIds.get(i));
				if (member == null) continue;
				if (member.getType() != Waypoint.Type.NORMAL && member.getType() != Waypoint.Type.CLUMP) continue;
				if (waypointManager.isHiddenIncludingGroup(member, frame.navState)) continue;
				if (!wWaypointsClient.allowsWaypointInWaypointMenuNavigationScope(member.getId())) continue;
				if (!member.getDisplayMode().includesLabel() && !member.getDisplayMode().includesBlock()) continue;
				labelBasePos(waypointManager, member, TMP_POS3);
				sumX += TMP_POS3[0];
				sumY += TMP_POS3[1];
				sumZ += TMP_POS3[2];
				count++;
			}
			if (count <= 0) continue;

			double gx = sumX / count;
			double gy = sumY / count;
			double gz = sumZ / count;
			double worldY = gy + labelEyeOffsetFor(cfg, group);

			double dx = gx - frame.camPos.x;
			double dy = worldY - frame.camPos.y;
			double dz = gz - frame.camPos.z;
			double camDistSq = dx * dx + dy * dy + dz * dz;

			double cutoff = Math.max(0.0, cfg.groupCollapseDistance);
			if (group.hasGroupCollapseDistanceOverride()) {
				cutoff = Math.max(0.0, group.getGroupCollapseDistanceOverride());
			}
			double minDist = Math.sqrt(minSq);
			double groupFadeStart = Math.max(0.0, cutoff - 6.0);
			if (minDist <= groupFadeStart) {
				continue;
			}
			float hideFade = 1.0f;
			if (frame.hideActive) {
				if (minSq > frame.hideThresholdSq) {
					continue;
				}
				double fadeStart = Math.max(0.0, frame.hideThreshold - HIDE_FADE_RANGE_BLOCKS);
				if (minDist > fadeStart) {
					hideFade = (float) ((frame.hideThreshold - minDist) / Math.max(0.001, HIDE_FADE_RANGE_BLOCKS));
					hideFade = Mth.clamp(hideFade, 0.0f, 1.0f);
					if (hideFade <= 0.02f) {
						continue;
					}
				}
			}
			float alphaMul = 1.0f;
			if (minDist < cutoff && cutoff > groupFadeStart) {
				alphaMul = (float) ((minDist - groupFadeStart) / Math.max(0.001, (cutoff - groupFadeStart)));
			}
			alphaMul *= hideFade;
			if (alphaMul <= 0.02f) continue;

			ResolvedWaypointSettings settings = waypointManager.resolveSettings(group, cfg);
			if (settings == null) continue;
			float facingDot = LabelProjection.cameraFacingDot(frame.camRot, gx - frame.camPos.x, worldY - frame.camPos.y, gz - frame.camPos.z);
			state = addSelectedLabel(state, group, camDistSq, gx, worldY, gz, alphaMul, settings.iconScale, settings.showDistance, facingDot);
		}
		return state;
	}

	private static SelectionState addSelectedLabel(
		SelectionState state,
		Waypoint waypoint,
		double camDistSq,
		double worldX,
		double worldY,
		double worldZ,
		float alpha,
		float iconScale,
		boolean showDistance,
		float facingDot
	) {
		int selected = state.selected();
		if (selected < SOFT_CAP) {
			storeSelectedLabel(selected, waypoint, camDistSq, worldX, worldY, worldZ, alpha, iconScale, showDistance, facingDot);
			double farthest = state.farthest();
			int farthestIdx = state.farthestIdx();
			if (camDistSq > farthest) {
				farthest = camDistSq;
				farthestIdx = selected;
			}
			return new SelectionState(selected + 1, farthest, farthestIdx);
		}
		if (camDistSq >= state.farthest() || state.farthestIdx() < 0) {
			return state;
		}
		storeSelectedLabel(state.farthestIdx(), waypoint, camDistSq, worldX, worldY, worldZ, alpha, iconScale, showDistance, facingDot);
		return recomputeFarthestSelected(selected);
	}

	private static void storeSelectedLabel(
		int index,
		Waypoint waypoint,
		double camDistSq,
		double worldX,
		double worldY,
		double worldZ,
		float alpha,
		float iconScale,
		boolean showDistance,
		float facingDot
	) {
		tmpWaypoints[index] = waypoint;
		tmpDistSq[index] = camDistSq;
		tmpWorldX[index] = worldX;
		tmpWorldY[index] = worldY;
		tmpWorldZ[index] = worldZ;
		tmpAlpha[index] = alpha;
		tmpIconScale[index] = iconScale;
		tmpShowDistance[index] = showDistance;
		tmpFacingDot[index] = facingDot;
	}

	private static SelectionState recomputeFarthestSelected(int selected) {
		double farthest = tmpDistSq[0];
		int farthestIdx = 0;
		for (int j = 1; j < selected; j++) {
			if (tmpDistSq[j] > farthest) {
				farthest = tmpDistSq[j];
				farthestIdx = j;
			}
		}
		return new SelectionState(selected, farthest, farthestIdx);
	}

	private static void drawBaseLabelPass(GuiGraphics guiGraphics, WaypointManager waypointManager, ModConfig cfg, RenderFrame frame, int selected) {
		for (int i = selected - 1; i >= 0; i--) {
			Waypoint wp = tmpWaypoints[i];
			if (wp == null) continue;

			double worldX = tmpWorldX[i];
			double worldY = tmpWorldY[i];
			double worldZ = tmpWorldZ[i];
			double distSq = tmpDistSq[i];
			float alphaMul = tmpAlpha[i];
			float dimMul = 1.0F - Mth.clamp(tmpOverlapDimAlpha[i], 0.0F, 0.7F);
			float baseAlphaMul = alphaMul * dimMul * (1.0F - Mth.clamp(tmpAimTopAlpha[i], 0.0F, 1.0F));
			float iconScale = tmpIconScale[i];
			boolean showDistance = tmpShowDistance[i];

			if (!LabelProjection.worldToScreen(
				frame.camPos.x, frame.camPos.y, frame.camPos.z,
				frame.camRot,
				worldX, worldY, worldZ,
				frame.focalLength,
				frame.centerX,
				frame.centerY,
				TMP_SCREEN
			)) {
				continue;
			}
			float sx = TMP_SCREEN[0];
			float sy = TMP_SCREEN[1];
			if (!LabelProjection.isWithinExpandedViewport(sx, sy, frame.screenW, frame.screenH, frame.viewportMargin)) {
				continue;
			}

				drawLabel(
					guiGraphics,
					frame.font,
					frame.mc,
					cfg,
				waypointManager,
				wp,
				frame.playerX, frame.playerY, frame.playerZ,
				worldX, worldY, worldZ,
				Math.sqrt(distSq),
				baseAlphaMul,
					iconScale,
					showDistance,
					sx,
					sy,
					frame.labelFovScaleMul,
					tmpFacingDot[i]
				);
			}
	}

	private static void drawAimOverlayLabelPass(GuiGraphics guiGraphics, WaypointManager waypointManager, ModConfig cfg, RenderFrame frame, int selected) {
		for (int i = 0; i < selected; i++) {
			tmpOverlayDrawn[i] = false;
		}
		for (int pass = 0; pass < selected; pass++) {
			int i = nextOverlayDrawIndex(selected);
			if (i < 0) break;
			tmpOverlayDrawn[i] = true;
			float topAlpha = tmpAimTopAlpha[i];
			if (topAlpha <= 0.02F) continue;
			Waypoint wp = tmpWaypoints[i];
			if (wp == null) continue;
			double worldX = tmpWorldX[i];
			double worldY = tmpWorldY[i];
			double worldZ = tmpWorldZ[i];
			if (!LabelProjection.worldToScreen(
				frame.camPos.x, frame.camPos.y, frame.camPos.z,
				frame.camRot,
				worldX, worldY, worldZ,
				frame.focalLength,
				frame.centerX,
				frame.centerY,
				TMP_SCREEN
			)) {
				continue;
			}
			float sx = TMP_SCREEN[0];
			float sy = TMP_SCREEN[1];
			if (!LabelProjection.isWithinExpandedViewport(sx, sy, frame.screenW, frame.screenH, frame.viewportMargin)) {
				continue;
			}
			drawLabel(
				guiGraphics,
				frame.font,
				frame.mc,
				cfg,
				waypointManager,
				wp,
				frame.playerX, frame.playerY, frame.playerZ,
				worldX, worldY, worldZ,
				Math.sqrt(tmpDistSq[i]),
				tmpAlpha[i] * topAlpha,
				tmpIconScale[i],
				tmpShowDistance[i],
				sx,
				sy,
				frame.labelFovScaleMul,
				tmpFacingDot[i]
			);
		}
	}

	public static void renderPreview(
		GuiGraphics guiGraphics,
		ModConfig cfg,
		Waypoint waypoint,
		float screenX,
		float screenY,
		int distanceBlocks,
		float iconScale,
		boolean showDistance
	) {
		if (guiGraphics == null || cfg == null || waypoint == null) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.font == null) {
			return;
		}
			drawLabel(
				guiGraphics,
				mc.font,
				mc,
			cfg,
			null,
			waypoint,
			0.0, 0.0, 0.0,
			distanceBlocks, 0.0, 0.0,
			Math.max(0.0, distanceBlocks),
			1.0f,
				iconScale,
				showDistance,
				screenX,
				screenY,
				1.0f,
				1.0F
			);
		}

		private static void drawLabel(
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
			int bgAlpha = alphaPercentToAlpha(cfg.labelOpacityPercent, 255);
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

		g.pose().pushMatrix();
		g.pose().scale(scale, scale);
		g.pose().translate(screenX / scale, screenY / scale);

		int baseBgRgb = cfg.colorLabels ? (wp.getColor() & 0xFFFFFF) : 0x000000;
		int bgArgb = (bgA << 24) | baseBgRgb;
		int textArgb = (textA << 24) | 0xFFFFFF;
		int shadowArgb = shadowColor(cfg, wp.getColor(), textA);

		int padPx = Mth.clamp(Math.round(cfg.labelBgPad), 0, 24);

		String mainText = null;
		String mainLetter = null;
		ItemStack mainItem = null;
		net.minecraft.resources.Identifier mainTex = null;
		int contentW;
		int contentH;
		float normFactor;
		if (labelType == Waypoint.LabelType.TEXT) {
			String base = wp.getType() == Waypoint.Type.CLUMP && waypointManager != null ? waypointManager.getClumpBaseName(wp) : wp.getBoxTextOrPositionLabel();
			mainText = base != null ? base : "";
			contentW = Math.max(0, font.width(mainText));
			contentH = font.lineHeight;
			normFactor = NORM_TEXT;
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
				normFactor = NORM_TEXT;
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
		// Icon stays at BASE_ICON_PX (NORM_ICON=1); text/letter rescale by NORM_TEXT (16/9).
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
			g.pose().pushMatrix();
			g.pose().scale(mainContentScale, mainContentScale);
			float a = Mth.clamp(alphaMul, 0.0f, 1.0f);
			String iconKey;
			try {
				iconKey = mainItem.getItem() != null && mainItem.getItem().builtInRegistryHolder() != null
					? String.valueOf(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(mainItem.getItem()))
					: "item";
			} catch (Throwable t) {
				iconKey = "item";
			}
			int iconA = Mth.clamp(Math.round(255.0f * a), 0, 255);
			renderItemWithAlphaKeyed(g, mc, mainItem, iconKey, -BASE_ICON_PX / 2, -BASE_ICON_PX / 2, iconA);
			g.pose().popMatrix();
		} else if (mainTex != null) {
			g.pose().pushMatrix();
			g.pose().scale(mainContentScale, mainContentScale);
			int a = Mth.clamp(Math.round(255.0f * Mth.clamp(alphaMul, 0.0f, 1.0f)), 0, 255);
			int argb = (a << 24) | 0xFFFFFF;
			blitNearest(g, mc, mainTex, -BASE_ICON_PX / 2, -BASE_ICON_PX / 2, BASE_ICON_PX, BASE_ICON_PX, argb);
			g.pose().popMatrix();
		} else if (mainText != null) {
			drawCenteredStringScaled(g, font, mainText, 0, 0, textArgb, shadowArgb, mainContentScale);
		} else if (mainLetter != null) {
			drawCenteredStringScaled(g, font, mainLetter, 0, 0, textArgb, shadowArgb, mainContentScale);
		}

		if (distanceText != null && !distanceText.isEmpty()) {
			int distanceBgA = Mth.clamp(Math.round(bgA * distanceAlphaMul), 0, 255);
			int distanceTextA = Mth.clamp(Math.round(textA * distanceAlphaMul), 0, 255);
			int distanceTextArgb = (distanceTextA << 24) | 0xFFFFFF;
			int distanceShadowArgb = shadowColor(cfg, wp.getColor(), distanceTextA);
			int distW = Math.max(0, font.width(distanceText));
			int distH = font.lineHeight;
			float effectiveDistanceScale = distanceContentScale * NORM_DISTANCE;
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
			g.pose().pushMatrix();
			g.pose().translate(0.0f, distCenterY);
			drawCenteredStringScaled(g, font, distanceText, 0, 0, distanceTextArgb, distanceShadowArgb, effectiveDistanceScale);
			g.pose().popMatrix();
		}

		g.pose().popMatrix();
	}

	static void renderItemWithAlphaKeyed(GuiGraphics g, Minecraft mc, ItemStack item, String cacheKey, int x, int y, int iconA) {
		if (g == null || item == null || item.isEmpty()) {
			return;
		}
		iconA = Mth.clamp(iconA, 0, 255);
		if (mc == null || mc.level == null || mc.player == null) {
			g.renderItem(item, x, y);
			return;
		}
		GuiRenderState renderState = ((GuiGraphicsAccessor) (Object) g).wwaypoints$getGuiRenderState();
		if (renderState == null) {
			g.renderItem(item, x, y);
			return;
		}

		TrackingItemStackRenderState itemState = new TrackingItemStackRenderState();
		mc.getItemModelResolver().updateForTopItem(itemState, item, ItemDisplayContext.GUI, mc.level, mc.player, 0);

		String key = cacheKey != null ? cacheKey : "";
		String name = WAYPOINT_ICON_ALPHA_PREFIX + key + ":" + iconA;
		renderState.submitItem(new GuiItemRenderState(name, new Matrix3x2f(g.pose()), itemState, x, y, null));
	}

	static void drawString(GuiGraphics g, Font font, String text, int x, int y, int argb, int shadowArgb) {
		if (text == null || text.isEmpty()) return;
		if (((shadowArgb >>> 24) & 0xFF) != 0) {
			g.drawString(font, text, x + 1, y + 1, shadowArgb, false);
		}
		g.drawString(font, text, x, y, argb, false);
	}

	private static GpuSampler iconLabelNearestSampler() {
		GpuSampler existing = ICON_LABEL_NEAREST_SAMPLER;
		if (existing != null) {
			return existing;
		}
		synchronized (WaypointOverlayLabelRenderer.class) {
			existing = ICON_LABEL_NEAREST_SAMPLER;
			if (existing != null) {
				return existing;
			}
			ICON_LABEL_NEAREST_SAMPLER = new GlSampler(
				AddressMode.CLAMP_TO_EDGE,
				AddressMode.CLAMP_TO_EDGE,
				FilterMode.NEAREST,
				FilterMode.NEAREST,
				1,
				OptionalDouble.empty()
			);
			return ICON_LABEL_NEAREST_SAMPLER;
		}
	}

	static void blitNearest(GuiGraphics g, Minecraft mc, net.minecraft.resources.Identifier tex, int x, int y, int w, int h, int argb) {
		if (g == null || tex == null) {
			return;
		}
		int tinted = argb;
		if (mc == null) {
			g.blit(RenderPipelines.GUI_TEXTURED, tex, x, y, 0.0f, 0.0f, w, h, w, h, tinted);
			return;
		}
		GuiRenderState renderState;
		try {
			renderState = ((GuiGraphicsAccessor) (Object) g).wwaypoints$getGuiRenderState();
		} catch (Throwable t) {
			renderState = null;
		}
		if (renderState == null) {
			g.blit(RenderPipelines.GUI_TEXTURED, tex, x, y, 0.0f, 0.0f, w, h, w, h, tinted);
			return;
		}
		AbstractTexture texture;
		try {
			texture = mc.getTextureManager().getTexture(tex);
		} catch (Throwable t) {
			texture = null;
		}
		if (texture == null || texture.getTextureView() == null) {
			g.blit(RenderPipelines.GUI_TEXTURED, tex, x, y, 0.0f, 0.0f, w, h, w, h, tinted);
			return;
		}

		TextureSetup setup = TextureSetup.singleTexture(texture.getTextureView(), iconLabelNearestSampler());
		renderState.submitBlitToCurrentLayer(new BlitRenderState(
			RenderPipelines.GUI_TEXTURED,
			setup,
			new Matrix3x2f(g.pose()),
			x,
			y,
			x + w,
			y + h,
			0.0f,
			1.0f,
			0.0f,
			1.0f,
			tinted,
			null,
			null
		));
	}

	private static void drawCenteredStringScaled(GuiGraphics g, Font font, String text, int centerX, int centerY, int argb, int shadowArgb, float scale) {
		if (text == null || text.isEmpty()) {
			return;
		}
		float s = Mth.clamp(scale, 0.01f, 20.0f);
		boolean shadow = ((shadowArgb >>> 24) & 0xFF) != 0;
		TextInkBounds ink = TextInkMetrics.measureTextInkBounds(font, text, shadow);
		float scaledW = ink.width() * s;
		float scaledH = ink.height() * s;
		int x = Math.round(centerX - scaledW / 2.0F);
		int y = Math.round(centerY - scaledH / 2.0F);
		if (s >= 0.999f && s <= 1.001f) {
			drawString(g, font, text, x - ink.left, y - ink.top, argb, shadowArgb);
			return;
		}
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(s, s);
		drawString(g, font, text, -ink.left, -ink.top, argb, shadowArgb);
		g.pose().popMatrix();
	}

	private static void resetGroupMinDistSq() {
		GROUP_MIN_DIST_SQ.clear();
	}

	private static void updateGroupMinDistSq(WaypointManager waypointManager, double px, double py, double pz, com.wwaypoints.client.WaypointMenuNavigation.State navState) {
		List<Waypoint> waypoints = waypointManager.getInternal();
		for (int i = 0; i < waypoints.size(); i++) {
			Waypoint wp = waypoints.get(i);
			if (wp == null) continue;
			if (wp.getType() != Waypoint.Type.NORMAL && wp.getType() != Waypoint.Type.CLUMP) continue;
			if (waypointManager.isHiddenIncludingGroup(wp, navState)) continue;
			if (!wWaypointsClient.allowsWaypointInWaypointMenuNavigationScope(wp.getId())) continue;
			if (!wp.getDisplayMode().includesLabel() && !wp.getDisplayMode().includesBlock()) continue;
			String groupId = waypointManager.getGroupIdForWaypoint(wp.getId());
			if (groupId == null) continue;

			labelBasePos(waypointManager, wp, TMP_POS3);
			double wx = TMP_POS3[0];
			double wy = TMP_POS3[1];
			double wz = TMP_POS3[2];

			double dx = wx - px;
			double dy = wy - py;
			double dz = wz - pz;
			double distSq = dx * dx + dy * dy + dz * dz;

			DoubleRef ref = GROUP_MIN_DIST_SQ.computeIfAbsent(groupId, k -> new DoubleRef());
			if (distSq < ref.value) ref.value = distSq;
		}
	}

	private static double groupMinDistSq(String groupId) {
		if (groupId == null) return Double.POSITIVE_INFINITY;
		DoubleRef ref = GROUP_MIN_DIST_SQ.get(groupId);
		return ref != null ? ref.value : Double.POSITIVE_INFINITY;
	}

	private static void labelBasePos(WaypointManager manager, Waypoint wp, double[] out3) {
		if (out3 == null || out3.length < 3 || manager == null || wp == null) return;
		if (wp.getType() == Waypoint.Type.CLUMP && manager.clumpAverageInto(wp.getId(), out3)) {
			out3[0] = out3[0] + 0.5;
			out3[2] = out3[2] + 0.5;
			return;
		}
		BlockPos p = wp.getPosition();
		out3[0] = p.getX() + 0.5;
		out3[1] = p.getY();
		out3[2] = p.getZ() + 0.5;
	}

	private static void insertionSortByDistSq(double[] distSq, int count) {
		for (int i = 1; i < count; i++) {
			double keyDist = distSq[i];
			Waypoint keyWp = tmpWaypoints[i];
			double keyX = tmpWorldX[i];
			double keyY = tmpWorldY[i];
			double keyZ = tmpWorldZ[i];
			float keyA = tmpAlpha[i];
			float keyScale = tmpIconScale[i];
			boolean keyShow = tmpShowDistance[i];
			float keyFacingDot = tmpFacingDot[i];
			float keyAimTopAlpha = tmpAimTopAlpha[i];
			float keyOverlapDimAlpha = tmpOverlapDimAlpha[i];
			float keyScreenX = tmpScreenX[i];
			float keyScreenY = tmpScreenY[i];
			boolean keyScreenVisible = tmpScreenVisible[i];
			boolean keyAimTopEligible = tmpAimTopEligible[i];

			int j = i - 1;
			while (j >= 0 && distSq[j] > keyDist) {
				distSq[j + 1] = distSq[j];
				tmpWaypoints[j + 1] = tmpWaypoints[j];
				tmpWorldX[j + 1] = tmpWorldX[j];
				tmpWorldY[j + 1] = tmpWorldY[j];
				tmpWorldZ[j + 1] = tmpWorldZ[j];
				tmpAlpha[j + 1] = tmpAlpha[j];
				tmpIconScale[j + 1] = tmpIconScale[j];
				tmpShowDistance[j + 1] = tmpShowDistance[j];
				tmpFacingDot[j + 1] = tmpFacingDot[j];
				tmpAimTopAlpha[j + 1] = tmpAimTopAlpha[j];
				tmpOverlapDimAlpha[j + 1] = tmpOverlapDimAlpha[j];
				tmpScreenX[j + 1] = tmpScreenX[j];
				tmpScreenY[j + 1] = tmpScreenY[j];
				tmpScreenVisible[j + 1] = tmpScreenVisible[j];
				tmpAimTopEligible[j + 1] = tmpAimTopEligible[j];
				j--;
			}
			distSq[j + 1] = keyDist;
			tmpWaypoints[j + 1] = keyWp;
			tmpWorldX[j + 1] = keyX;
			tmpWorldY[j + 1] = keyY;
			tmpWorldZ[j + 1] = keyZ;
			tmpAlpha[j + 1] = keyA;
			tmpIconScale[j + 1] = keyScale;
			tmpShowDistance[j + 1] = keyShow;
			tmpFacingDot[j + 1] = keyFacingDot;
			tmpAimTopAlpha[j + 1] = keyAimTopAlpha;
			tmpOverlapDimAlpha[j + 1] = keyOverlapDimAlpha;
			tmpScreenX[j + 1] = keyScreenX;
			tmpScreenY[j + 1] = keyScreenY;
			tmpScreenVisible[j + 1] = keyScreenVisible;
			tmpAimTopEligible[j + 1] = keyAimTopEligible;
		}
	}

	private static void updateAimTopAlphas(int count) {
		long now = System.currentTimeMillis();
		float dt = aimTopLastUpdateMs > 0L ? Mth.clamp((now - aimTopLastUpdateMs) / 1000.0F, 0.0F, 0.1F) : 0.016F;
		aimTopLastUpdateMs = now;
		java.util.HashSet<String> seen = new java.util.HashSet<>();
		for (int i = 0; i < count; i++) {
			Waypoint wp = tmpWaypoints[i];
			String id = wp != null ? wp.getId() : null;
			if (id == null || id.isBlank()) {
				tmpAimTopAlpha[i] = 0.0F;
				continue;
			}
			seen.add(id);
			if (!tmpAimTopEligible[i]) {
				AIM_TOP_ALPHA_BY_ID.remove(id);
				tmpAimTopAlpha[i] = 0.0F;
				continue;
			}
			float target = aimTopTargetAlpha(tmpFacingDot[i]);
			float cur = AIM_TOP_ALPHA_BY_ID.getOrDefault(id, 0.0F);
			float rate = target > cur ? AIM_TOP_FADE_IN_PER_SEC : AIM_TOP_FADE_OUT_PER_SEC;
			float next = approach(cur, target, rate * dt);
			if (next <= 0.001F) {
				AIM_TOP_ALPHA_BY_ID.remove(id);
				next = 0.0F;
			} else {
				AIM_TOP_ALPHA_BY_ID.put(id, next);
			}
			tmpAimTopAlpha[i] = next;
		}
		AIM_TOP_ALPHA_BY_ID.keySet().removeIf(id -> !seen.contains(id));
	}

	private static int nextOverlayDrawIndex(int count) {
		int best = -1;
		for (int i = 0; i < count; i++) {
			if (tmpOverlayDrawn[i] || tmpAimTopAlpha[i] <= 0.02F) continue;
			if (best < 0 || shouldDrawOverlayBefore(i, best)) {
				best = i;
			}
		}
		return best;
	}

	private static boolean shouldDrawOverlayBefore(int a, int b) {
		float targetA = aimTopTargetAlpha(tmpFacingDot[a]);
		float targetB = aimTopTargetAlpha(tmpFacingDot[b]);
		if (Math.abs(targetA - targetB) > 0.001F) {
			return targetA < targetB;
		}
		if (Math.abs(tmpAimTopAlpha[a] - tmpAimTopAlpha[b]) > 0.001F) {
			return tmpAimTopAlpha[a] < tmpAimTopAlpha[b];
		}
		return tmpDistSq[a] > tmpDistSq[b];
	}

	private static void updateScreenFocusEligibility(
		int count,
		double camX,
		double camY,
		double camZ,
		Quaternionf camRot,
		double focalLength,
		double centerX,
		double centerY,
		int screenW,
		int screenH,
		float viewportMargin
	) {
		for (int i = 0; i < count; i++) {
			tmpScreenVisible[i] = false;
			tmpAimTopEligible[i] = false;
			tmpOverlapDimAlpha[i] = 0.0F;
			if (LabelProjection.worldToScreen(camX, camY, camZ, camRot, tmpWorldX[i], tmpWorldY[i], tmpWorldZ[i], focalLength, centerX, centerY, TMP_SCREEN)) {
				float sx = TMP_SCREEN[0];
				float sy = TMP_SCREEN[1];
				tmpScreenX[i] = sx;
				tmpScreenY[i] = sy;
				tmpScreenVisible[i] = LabelProjection.isWithinExpandedViewport(sx, sy, screenW, screenH, viewportMargin);
			}
		}
		for (int i = 0; i < count; i++) {
			float focusAlpha = aimTopTargetAlpha(tmpFacingDot[i]);
			if (!tmpScreenVisible[i] || focusAlpha < AIM_TOP_ACTIVATE_MIN_ALPHA) continue;
			for (int j = 0; j < count; j++) {
				if (i == j || !tmpScreenVisible[j]) continue;
				if (Math.abs(tmpScreenX[i] - tmpScreenX[j]) <= 44.0F && Math.abs(tmpScreenY[i] - tmpScreenY[j]) <= 22.0F) {
					tmpAimTopEligible[i] = true;
					if (tmpDistSq[j] > tmpDistSq[i]) {
						tmpOverlapDimAlpha[j] = Math.max(tmpOverlapDimAlpha[j], 0.45F * focusAlpha);
					}
					break;
				}
			}
		}
	}

	static float sanitizeFovDegrees(float fovDeg, float fallbackFovDeg) {
		return LabelProjection.sanitizeFovDegrees(fovDeg, fallbackFovDeg);
	}

	static float fovScaleMultiplier(float currentFovDeg, float referenceFovDeg) {
		return LabelProjection.fovScaleMultiplier(currentFovDeg, referenceFovDeg);
	}

	static float viewportMargin(int screenW, int screenH, float fovScaleMul) {
		return LabelProjection.viewportMargin(screenW, screenH, fovScaleMul);
	}

	static boolean isWithinExpandedViewport(float x, float y, int screenW, int screenH, float margin) {
		return LabelProjection.isWithinExpandedViewport(x, y, screenW, screenH, margin);
	}

	private static float aimTopTargetAlpha(float dotProduct) {
		float angleDeg = (float)Math.toDegrees(Math.acos(Mth.clamp(dotProduct, -1.0F, 1.0F)));
		if (angleDeg <= AIM_TOP_FULL_ANGLE_DEG) {
			return 1.0F;
		}
		if (angleDeg >= AIM_TOP_FADE_ANGLE_DEG) {
			return 0.0F;
		}
		float t = 1.0F - (angleDeg - AIM_TOP_FULL_ANGLE_DEG) / Math.max(0.1F, AIM_TOP_FADE_ANGLE_DEG - AIM_TOP_FULL_ANGLE_DEG);
		return t * t * (3.0F - 2.0F * t);
	}

	private static float approach(float current, float target, float maxDelta) {
		if (current < target) {
			return Math.min(target, current + maxDelta);
		}
		return Math.max(target, current - maxDelta);
	}

	public static float computeFinalScalePublic(float userScale, double camDistance, float compTotalPx) {
		return LabelScaleMath.computeFinalScale(userScale, camDistance, compTotalPx, null);
	}

	private static float computeFinalScale(float userScale, double camDistance) {
		return LabelScaleMath.computeFinalScaleDefault(userScale, camDistance, null);
	}

	private static float computeFinalScale(float userScale, double camDistance, float compTotalPx) {
		return LabelScaleMath.computeFinalScale(userScale, camDistance, compTotalPx, null);
	}

	/** Log-distance interp through a sorted (distance â†’ size) table. */
	/** Universal scale MULTIPLIER at {@code distance}. Smooth closed-form curve: a near clamp at
	 *  2.0Ã— plus two sigmoid drop-offs â€” one in the 5mâ€“100m range, plateau, another in the 1kâ€“100k
	 *  range. Applied as a pure multiplier on each label's natural composition size, so
	 *  Small/Medium/Big preserve their built-in element-size differences. */
	static float computeFinalScale(float userScale, double camDistance, float compTotalPx,
	                                       com.wwaypoints.client.label.preset.LabelPresetStore.CurveParams curve) {
		// Universal protocol: one anchor table of MULTIPLIERS (percent: 100 = 1.0Ã—) keyed by
		// distance bucket. Multiplied straight into userScale â€” each preset's natural composition
		// size (Small â‰ˆ 0.25Ã— elements, Medium 1.0Ã—, Big â‰ˆ 2.5Ã—) is preserved.
		return LabelScaleMath.computeFinalScale(userScale, camDistance, compTotalPx, curve);
	}

	static int alphaPercentToAlpha(int percent, int defaultAlpha) {
		if (percent < 0) {
			return defaultAlpha;
		}
		return (int) Math.round((Mth.clamp(percent, 0, 100) / 100.0) * 255.0);
	}

	private static int shadowColor(ModConfig cfg, int waypointRgb, int textAlpha) {
		if (cfg.labelTextShadow != null && !cfg.labelTextShadow) {
			return 0;
		}
		float opacityMul = Mth.clamp(cfg.labelTextShadowOpacityPercent, 0, 100) / 100.0f;
		int a = Mth.clamp(Math.round(textAlpha * opacityMul), 0, 255);
		if (a <= 0) {
			return 0;
		}
		return a << 24;
	}

	private static double distanceToPlayerDistance(double worldX, double worldY, double worldZ, double playerX, double playerY, double playerZ) {
		double dx = worldX - playerX;
		double dy = worldY - playerY;
		double dz = worldZ - playerZ;
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
	}

	private static final class DoubleRef {
		double value = Double.POSITIVE_INFINITY;
	}

}
