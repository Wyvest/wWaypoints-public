package com.wwaypoints.render;

import com.wwaypoints.api.VisibleWaypoint;
import com.wwaypoints.client.BlockModelRenderPass;
import com.wwaypoints.client.GroupData;
import com.wwaypoints.client.HideWaypointCycle;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointFadeDefaults;
import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.WaypointLabelAnchor;
import com.wwaypoints.client.ResolvedWaypointSettings;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.label.preset.LabelGlobals;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import com.wwaypoints.client.mixin.GameRendererAccessor;
import com.wwaypoints.WaypointsClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Camera;
//? if >=1.21
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import it.unimi.dsi.fastutil.objects.Object2DoubleOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class WaypointOverlayLabelRenderer {
	private static final int SOFT_CAP = 200;
	private static final double HIDE_FADE_RANGE_BLOCKS = 8.0;
	private static final int DISTANCE_NEAR_FADE_START_BLOCKS = 20;
	private static final int DISTANCE_NEAR_FADE_END_BLOCKS = 16;
	private static final Object2DoubleOpenHashMap<String> GROUP_MIN_DIST_SQ = new Object2DoubleOpenHashMap<>();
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
	private static int visibleCount;
	/** The level at the last client tick; the HUD is not drawn while the next one loads. */
	private static Object visibleLevel;
	private static List<VisibleWaypoint> visibleList;
	private static final WaypointOverlayFocusState FOCUS = new WaypointOverlayFocusState(
		tmpWaypoints, tmpDistSq, tmpWorldX, tmpWorldY, tmpWorldZ,
		tmpAlpha, tmpIconScale, tmpShowDistance, tmpFacingDot
	);

	private WaypointOverlayLabelRenderer() {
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
		float camYaw,
		float camPitch,
		int screenW,
		int screenH,
		double focalLength,
		double centerX,
		double centerY,
		float labelFovScaleMul,
		float viewportMargin,
		double playerX,
		double playerY,
		double playerEyeY,
		double playerZ,
		boolean hideActive,
		int hideThreshold,
		double hideThresholdSq,
		boolean itemFocus,
		com.wwaypoints.client.WaypointMenuNavigation.State navState
	) {}

	private record SelectionState(int selected, double farthest, int farthestIdx) {}

	public static void render(
		GuiGraphics guiGraphics,
		//? if >=1.21
		DeltaTracker tickDelta,
		//? if <1.21
		//float tickDelta,
		WaypointManager waypointManager,
		ModConfig cfg
	) {
		visibleCount = 0;
		if (!com.wwaypoints.client.ServerFeaturePolicy.allowsMod()) return;
		// Every HUD draw of the labels passes through here, so this is where a
		// HUD someone else is throttling becomes visible. See HudCacheDetector.
		com.wwaypoints.client.HudCacheWatch.observe();
		if (guiGraphics == null || waypointManager == null || cfg == null) {
			return;
		}

		RenderFrame frame = createRenderFrame(tickDelta, cfg);
		if (frame == null) {
			return;
		}

		// Labels are recomputed from the camera every frame, so they must not be baked into a
		// multi-frame HUD cache. This is a no-op unless Gnetum is installed.
		Object hudCacheScope = com.wwaypoints.client.compat.GnetumCompat.begin();
		try {
			renderResolvedLabels(guiGraphics, waypointManager, cfg, frame);
		} finally {
			com.wwaypoints.client.compat.GnetumCompat.end(hudCacheScope);
		}
	}

	private static void renderResolvedLabels(
		GuiGraphics guiGraphics,
		WaypointManager waypointManager,
		ModConfig cfg,
		RenderFrame frame
	) {
		resetGroupMinDistSq();
		if (!frame.itemFocus) {
			updateGroupMinDistSq(waypointManager, frame.playerX, frame.playerY, frame.playerEyeY, frame.playerZ, frame.navState);
		}

		SelectionState state = new SelectionState(0, Double.NEGATIVE_INFINITY, -1);
		try (var ignored = cfg.useBlockModel ? BlockModelRenderPass.begin() : null) {
			state = gatherWaypointLabels(waypointManager, cfg, frame, state);
			if (!frame.itemFocus) state = gatherCollapsedGroupLabels(waypointManager, cfg, frame, state);
		}
		int selected = state.selected();

		FOCUS.updateScreenFocusEligibility(
			selected,
			frame.camPos.x, frame.camPos.y, frame.camPos.z,
			frame.camYaw,
			frame.camPitch,
			frame.focalLength,
			frame.centerX,
			frame.centerY,
			frame.screenW,
			frame.screenH,
			frame.viewportMargin
		);
		FOCUS.updateAimTopAlphas(selected);
		FOCUS.sortByDistance(selected);
		visibleCount = selected;

		drawBaseLabelPass(guiGraphics, waypointManager, cfg, frame, selected);
		drawAimOverlayLabelPass(guiGraphics, waypointManager, cfg, frame, selected);
	}

	/** Labels gathered by the last {@link #render}, nearest first, including those off screen. */
	public static List<VisibleWaypoint> visibleWaypoints() {
		// The world or server policy can change between the tick that last checked them and this call.
		if (!isCurrent(visibleLevel, Minecraft.getInstance().level)) return List.of();
		if (visibleList == null) {
			visibleList = snapshot(tmpWaypoints, tmpWorldX, tmpWorldY, tmpWorldZ, tmpAlpha, visibleCount, WaypointsClient.getConfig());
		}
		return visibleList;
	}

	public static void onClientTick(Object level) {
		if (!isCurrent(visibleLevel, level)) visibleCount = 0;
		visibleLevel = level;
		visibleList = null;
	}

	/** Whether labels gathered in {@code gatheredIn} still apply to {@code level}. */
	static boolean isCurrent(Object gatheredIn, Object level) {
		return level != null && gatheredIn == level && com.wwaypoints.client.ServerFeaturePolicy.allowsMod();
	}

	static List<VisibleWaypoint> snapshot(
		Waypoint[] waypoints, double[] x, double[] y, double[] z, float[] alpha, int count, ModConfig config
	) {
		List<VisibleWaypoint> visible = new ArrayList<>(count);
		for (int i = 0; i < count; i++) {
			Waypoint waypoint = waypoints[i];
			WaypointLabelIcon icon = WaypointLabelIcon.of(waypoint, config);
			if (icon == null) continue;
			String name = waypoint.getName();
			visible.add(new VisibleWaypoint(waypoint.getId(), name == null ? "" : name,
				x[i], y[i], z[i], waypoint.getColor(), alpha[i],
				icon.letter(), icon.item(), icon.image()));
		}
		return List.copyOf(visible);
	}

	private static RenderFrame createRenderFrame(
		//? if >=1.21
		DeltaTracker tickDelta,
		//? if <1.21
		//float tickDelta,
		ModConfig cfg
	) {
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.level == null || mc.player == null) {
			return null;
		}

		int hideThreshold = WaypointsClient.currentHideWaypointThreshold();
		boolean hideActive = hideThreshold >= HideWaypointCycle.HIDE_ALL;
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
		//? if >=1.21.6 {
		Vec3 camPos = cam.position();
		//?} else
		//Vec3 camPos = cam.getPosition();
		float camYaw = cam.yRot();
		float camPitch = cam.xRot();

		//? if >=1.21 {
		float partialTick = tickDelta != null ? tickDelta.getGameTimeDeltaPartialTick(true) : 0.0f;
		//?} else {
		/*float partialTick = tickDelta;
		*///?}
		//? if >=26.1 {
		/*float rawFovDeg = cam.getFov();
		*///?} else
		float rawFovDeg = (float) ((GameRendererAccessor) (Object) mc.gameRenderer).wwaypoints$invokeGetFov(cam, partialTick, true);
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

		var navState = WaypointsClient.getRenderWaypointMenuNavigation();
		return new RenderFrame(
			mc,
			font,
			camPos,
			camYaw,
			camPitch,
			screenW,
			screenH,
			focalLength,
			centerX,
			centerY,
			labelFovScaleMul,
			viewportMargin,
			mc.player.getX(),
			mc.player.getY(),
			camPos.y,
			mc.player.getZ(),
			hideActive,
			hideThreshold,
			hideThresholdSq,
			navState.activeType() == com.wwaypoints.client.WaypointMenuNavigation.ScopeType.ITEM,
			navState
		);
	}

	private static SelectionState gatherWaypointLabels(WaypointManager waypointManager, ModConfig cfg, RenderFrame frame, SelectionState state) {

		List<Waypoint> waypoints = waypointManager.getInternal();
		for (int i = 0; i < waypoints.size(); i++) {
			Waypoint wp = waypoints.get(i);
			if (wp == null) continue;
			if (wp.getType() != Waypoint.Type.NORMAL && wp.getType() != Waypoint.Type.CLUMP) continue;
			if (!wp.getDisplayMode().includesLabel()) continue;
			if (!frame.navState.allowsWaypoint(waypointManager, wp.getId())) continue;
			if (waypointManager.isHiddenIncludingGroup(wp, frame.navState)) continue;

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

			WaypointLabelAnchor.baseInto(waypointManager, wp, TMP_POS3);
			double wx = TMP_POS3[0];
			double wy = TMP_POS3[1];
			double wz = TMP_POS3[2];
			if (wp.isDynamicY()) {
				wy = dynamicYFor(frame, wp);
			}

			double dxP = wx - frame.playerX;
			double dyP = wp.isDynamicY() ? 0.0 : wy - frame.playerY;
			double dzP = wz - frame.playerZ;
			double playerDistSq = dxP * dxP + dyP * dyP + dzP * dzP;
			double playerDist = Math.sqrt(playerDistSq);
			LabelGlobals labelGlobals = LabelPresetStore.effectiveGlobals(wp);
			float alphaMul = waypointLabelAlpha(waypointManager, cfg, frame, wp, groupId, groupCollapseEnabled, labelGlobals, playerDistSq, playerDist, dxP, dzP);
			if (alphaMul <= 0.02f) {
				continue;
			}

			if (cfg.useBlockModel) {
				WaypointLabelAnchor.modelBaseInto(waypointManager, wp, TMP_POS3);
				wx = TMP_POS3[0];
				if (!wp.isDynamicY()) wy = TMP_POS3[1];
				wz = TMP_POS3[2];
			}
			double worldY = wp.isDynamicY() ? wy : wy + WaypointLabelAnchor.heightOffset(cfg, wp);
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
			state = addSelectedLabel(state, wp, camDistSq, wx, worldY, wz, alphaMul, resolvedIconScale, resolvedShowDistance);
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
		} else if (WaypointsClient.isAutoPickWaypoint(wp)) {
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
			if (!frame.navState.allowsWaypoint(waypointManager, groupId)) continue;
			if (!group.getDisplayMode().includesLabel()) continue;

			if (data.size() <= 0) continue;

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
				if (!frame.navState.allowsWaypoint(waypointManager, member.getId())) continue;
				if (!member.getDisplayMode().includesLabel() && !member.getDisplayMode().includesBlock()) continue;
				WaypointLabelAnchor.baseInto(waypointManager, member, TMP_POS3);
				if (cfg.useBlockModel) {
					WaypointLabelAnchor.modelBaseInto(waypointManager, member, TMP_POS3);
				}
				if (member.isDynamicY()) {
					TMP_POS3[1] = dynamicYFor(frame, member);
				}
				sumX += TMP_POS3[0];
				sumY += TMP_POS3[1];
				sumZ += TMP_POS3[2];
				count++;
			}
			if (count <= 0) continue;

			double gx = sumX / count;
			double gy = sumY / count;
			double gz = sumZ / count;
			double worldY = gy + WaypointLabelAnchor.heightOffset(cfg, group);

			double dx = gx - frame.camPos.x;
			double dy = worldY - frame.camPos.y;
			double dz = gz - frame.camPos.z;
			double camDistSq = dx * dx + dy * dy + dz * dz;

			ResolvedWaypointSettings settings = waypointManager.resolveSettings(group, cfg);
			if (settings == null) continue;
			state = addSelectedLabel(state, group, camDistSq, gx, worldY, gz, alphaMul, settings.iconScale, settings.showDistance);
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
		boolean showDistance
	) {
		int selected = state.selected();
		if (selected < SOFT_CAP) {
			storeSelectedLabel(selected, waypoint, camDistSq, worldX, worldY, worldZ, alpha, iconScale, showDistance);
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
		storeSelectedLabel(state.farthestIdx(), waypoint, camDistSq, worldX, worldY, worldZ, alpha, iconScale, showDistance);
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
		boolean showDistance
	) {
		tmpWaypoints[index] = waypoint;
		tmpDistSq[index] = camDistSq;
		tmpWorldX[index] = worldX;
		tmpWorldY[index] = worldY;
		tmpWorldZ[index] = worldZ;
		tmpAlpha[index] = alpha;
		tmpIconScale[index] = iconScale;
		tmpShowDistance[index] = showDistance;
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

	private static void drawBaseLabelPass(GuiGraphics graphics, WaypointManager manager, ModConfig cfg, RenderFrame frame, int selected) {
		for (int i = selected - 1; i >= 0; i--) {
			if (!FOCUS.screenVisible[i]) continue;
			float dim = 1.0F - Mth.clamp(FOCUS.overlapDimAlpha[i], 0.0F, 0.7F);
			float base = 1.0F - Mth.clamp(FOCUS.aimTopAlpha[i], 0.0F, 1.0F);
			drawProjectedLabel(graphics, manager, cfg, frame, i, tmpAlpha[i] * dim * base);
		}
	}

	private static void drawAimOverlayLabelPass(GuiGraphics graphics, WaypointManager manager, ModConfig cfg, RenderFrame frame, int selected) {
		java.util.Arrays.fill(FOCUS.overlayDrawn, 0, selected, false);
		for (int pass = 0; pass < selected; pass++) {
			int i = FOCUS.nextOverlayDrawIndex(selected);
			if (i < 0) break;
			FOCUS.overlayDrawn[i] = true;
			if (!FOCUS.screenVisible[i]) continue;
			drawProjectedLabel(graphics, manager, cfg, frame, i, tmpAlpha[i] * FOCUS.aimTopAlpha[i]);
		}
	}

	private static void drawProjectedLabel(GuiGraphics graphics, WaypointManager manager, ModConfig cfg, RenderFrame frame, int i, float alpha) {
		Waypoint wp = tmpWaypoints[i];
		if (wp == null) return;
		drawLabel(graphics, frame.font, frame.mc, cfg, manager, wp,
			frame.playerX, wp.isDynamicY() ? tmpWorldY[i] : frame.playerY, frame.playerZ,
			tmpWorldX[i], tmpWorldY[i], tmpWorldZ[i], Math.sqrt(tmpDistSq[i]),
			alpha, tmpIconScale[i], tmpShowDistance[i], FOCUS.screenX[i], FOCUS.screenY[i],
			frame.labelFovScaleMul, tmpFacingDot[i]);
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
		renderPreview(guiGraphics, cfg, waypoint, screenX, screenY, distanceBlocks, iconScale, showDistance, 1.0F);
	}

	public static void renderPreview(
		GuiGraphics guiGraphics,
		ModConfig cfg,
		Waypoint waypoint,
		float screenX,
		float screenY,
		int distanceBlocks,
		float iconScale,
		boolean showDistance,
		float alphaMul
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
			Mth.clamp(alphaMul, 0.0F, 1.0F),
				iconScale,
				showDistance,
				screenX,
				screenY,
				1.0f,
				1.0F
			);
		}

	private static void drawLabel(
		GuiGraphics graphics,
		Font font,
		Minecraft minecraft,
		ModConfig config,
		WaypointManager waypointManager,
		Waypoint waypoint,
		double playerX,
		double playerY,
		double playerZ,
		double worldX,
		double worldY,
		double worldZ,
		double cameraDistance,
		float alphaMultiplier,
		float iconScale,
		boolean showDistance,
		float screenX,
		float screenY,
		float fovScaleMultiplier,
		float angleDotProduct
	) {
		LegacyWaypointLabelRenderer.draw(
			graphics, font, minecraft, config, waypointManager, waypoint,
			playerX, playerY, playerZ, worldX, worldY, worldZ, cameraDistance,
			alphaMultiplier, iconScale, showDistance, screenX, screenY,
			fovScaleMultiplier, angleDotProduct
		);
	}

	private static void resetGroupMinDistSq() {
		GROUP_MIN_DIST_SQ.clear();
	}

	private static double dynamicYFor(RenderFrame frame, Waypoint waypoint) {
		return WaypointLabelAnchor.dynamicY(waypoint, frame.playerEyeY);
	}

	private static void updateGroupMinDistSq(WaypointManager waypointManager, double px, double py, double eyeY, double pz, com.wwaypoints.client.WaypointMenuNavigation.State navState) {
		if (waypointManager.getGroupsByIdInternal().isEmpty()) return;
		List<Waypoint> waypoints = waypointManager.getInternal();
		for (int i = 0; i < waypoints.size(); i++) {
			Waypoint wp = waypoints.get(i);
			if (wp == null) continue;
			if (wp.getType() != Waypoint.Type.NORMAL && wp.getType() != Waypoint.Type.CLUMP) continue;
			if (!wp.getDisplayMode().includesLabel() && !wp.getDisplayMode().includesBlock()) continue;
			String groupId = waypointManager.getGroupIdForWaypoint(wp.getId());
			if (groupId == null || !navState.allowsWaypoint(waypointManager, wp.getId())) continue;
			if (waypointManager.isHiddenIncludingGroup(wp, navState)) continue;

			WaypointLabelAnchor.baseInto(waypointManager, wp, TMP_POS3);
			double wx = TMP_POS3[0];
			double wy = wp.isDynamicY() ? eyeY : TMP_POS3[1];
			double wz = TMP_POS3[2];

			double dx = wx - px;
			double dy = wp.isDynamicY() ? 0.0 : wy - py;
			double dz = wz - pz;
			double distSq = dx * dx + dy * dy + dz * dz;

			if (distSq < groupMinDistSq(groupId)) GROUP_MIN_DIST_SQ.put(groupId, distSq);
		}
	}

	private static double groupMinDistSq(String groupId) {
		return GROUP_MIN_DIST_SQ.getOrDefault(groupId, Double.POSITIVE_INFINITY);
	}
}
