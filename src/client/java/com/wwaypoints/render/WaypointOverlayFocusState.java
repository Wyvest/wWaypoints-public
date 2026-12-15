package com.wwaypoints.render;

import com.wwaypoints.client.Waypoint;
import net.minecraft.util.Mth;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Owns reusable focus/overlap scratch state and its per-frame ordering updates. */
final class WaypointOverlayFocusState {
	private static final float AIM_TOP_FULL_ANGLE_DEG = 2.0F;
	private static final float AIM_TOP_FADE_ANGLE_DEG = 7.0F;
	private static final float AIM_TOP_ACTIVATE_MIN_ALPHA = 0.72F;
	private static final float AIM_TOP_FADE_IN_PER_SEC = 9.0F;
	private static final float AIM_TOP_FADE_OUT_PER_SEC = 20.0F;

	private final Waypoint[] waypoints;
	private final double[] distanceSquared;
	private final double[] worldX;
	private final double[] worldY;
	private final double[] worldZ;
	private final float[] alpha;
	private final float[] iconScale;
	private final boolean[] showDistance;
	private final float[] facingDot;
	final float[] aimTopAlpha;
	final float[] overlapDimAlpha;
	final float[] screenX;
	final float[] screenY;
	final boolean[] screenVisible;
	private final boolean[] aimTopEligible;
	final boolean[] overlayDrawn;
	private final float[] projection = new float[2];
	private final Map<String, Float> aimTopAlphaById = new HashMap<>();
	private final Set<String> seenIds = new HashSet<>();
	private long lastAimUpdateMillis;

	WaypointOverlayFocusState(
		Waypoint[] waypoints, double[] distanceSquared, double[] worldX, double[] worldY, double[] worldZ,
		float[] alpha, float[] iconScale, boolean[] showDistance, float[] facingDot
	) {
		this.waypoints = waypoints;
		this.distanceSquared = distanceSquared;
		this.worldX = worldX;
		this.worldY = worldY;
		this.worldZ = worldZ;
		this.alpha = alpha;
		this.iconScale = iconScale;
		this.showDistance = showDistance;
		this.facingDot = facingDot;
		int capacity = waypoints.length;
		this.aimTopAlpha = new float[capacity];
		this.overlapDimAlpha = new float[capacity];
		this.screenX = new float[capacity];
		this.screenY = new float[capacity];
		this.screenVisible = new boolean[capacity];
		this.aimTopEligible = new boolean[capacity];
		this.overlayDrawn = new boolean[capacity];
	}

	void updateScreenFocusEligibility(
		int count, double cameraX, double cameraY, double cameraZ, float cameraYaw, float cameraPitch,
		double focalLength, double centerX, double centerY, int screenWidth, int screenHeight, float viewportMargin
	) {
		if (count == 0) return;
		LabelProjection.Basis basis = LabelProjection.basis(cameraYaw, cameraPitch);
		for (int i = 0; i < count; i++) {
			screenVisible[i] = false;
			aimTopEligible[i] = false;
			overlapDimAlpha[i] = 0.0F;
			double dx = worldX[i] - cameraX;
			double dy = worldY[i] - cameraY;
			double dz = worldZ[i] - cameraZ;
			facingDot[i] = LabelProjection.cameraFacingDot(basis.forward(), dx, dy, dz);
			if (LabelProjection.project(basis, dx, dy, dz, focalLength, centerX, centerY, projection)) {
				screenX[i] = projection[0];
				screenY[i] = projection[1];
				screenVisible[i] = LabelProjection.isWithinExpandedViewport(
					screenX[i], screenY[i], screenWidth, screenHeight, viewportMargin);
			}
		}
		for (int i = 0; i < count; i++) {
			float focusAlpha = targetAlpha(facingDot[i]);
			if (!screenVisible[i] || focusAlpha < AIM_TOP_ACTIVATE_MIN_ALPHA) continue;
			for (int j = 0; j < count; j++) {
				if (i == j || !screenVisible[j]) continue;
				if (Math.abs(screenX[i] - screenX[j]) <= 44.0F && Math.abs(screenY[i] - screenY[j]) <= 22.0F) {
					aimTopEligible[i] = true;
					if (distanceSquared[j] > distanceSquared[i]) {
						overlapDimAlpha[j] = Math.max(overlapDimAlpha[j], 0.45F * focusAlpha);
					}
					break;
				}
			}
		}
	}

	void updateAimTopAlphas(int count) {
		long now = System.currentTimeMillis();
		float deltaSeconds = lastAimUpdateMillis > 0L
			? Mth.clamp((now - lastAimUpdateMillis) / 1000.0F, 0.0F, 0.1F) : 0.016F;
		lastAimUpdateMillis = now;
		seenIds.clear();
		for (int i = 0; i < count; i++) {
			Waypoint waypoint = waypoints[i];
			String id = waypoint != null ? waypoint.getId() : null;
			if (id == null || id.isBlank()) {
				aimTopAlpha[i] = 0.0F;
				continue;
			}
			if (!aimTopEligible[i]) {
				aimTopAlphaById.remove(id);
				aimTopAlpha[i] = 0.0F;
				continue;
			}
			float target = targetAlpha(facingDot[i]);
			float current = aimTopAlphaById.getOrDefault(id, 0.0F);
			float rate = target > current ? AIM_TOP_FADE_IN_PER_SEC : AIM_TOP_FADE_OUT_PER_SEC;
			float next = approach(current, target, rate * deltaSeconds);
			if (next <= 0.001F) {
				aimTopAlphaById.remove(id);
				next = 0.0F;
			} else {
				seenIds.add(id);
				aimTopAlphaById.put(id, next);
			}
			aimTopAlpha[i] = next;
		}
		aimTopAlphaById.keySet().removeIf(id -> !seenIds.contains(id));
	}

	void sortByDistance(int count) {
		for (int i = 1; i < count; i++) {
			double keyDistance = distanceSquared[i];
			Waypoint keyWaypoint = waypoints[i];
			double keyX = worldX[i];
			double keyY = worldY[i];
			double keyZ = worldZ[i];
			float keyAlpha = alpha[i];
			float keyScale = iconScale[i];
			boolean keyShowDistance = showDistance[i];
			float keyFacing = facingDot[i];
			float keyAimAlpha = aimTopAlpha[i];
			float keyDimAlpha = overlapDimAlpha[i];
			float keyScreenX = screenX[i];
			float keyScreenY = screenY[i];
			boolean keyScreenVisible = screenVisible[i];
			boolean keyEligible = aimTopEligible[i];
			int j = i - 1;
			while (j >= 0 && distanceSquared[j] > keyDistance) {
				copy(j, j + 1);
				j--;
			}
			int target = j + 1;
			distanceSquared[target] = keyDistance;
			waypoints[target] = keyWaypoint;
			worldX[target] = keyX;
			worldY[target] = keyY;
			worldZ[target] = keyZ;
			alpha[target] = keyAlpha;
			iconScale[target] = keyScale;
			showDistance[target] = keyShowDistance;
			facingDot[target] = keyFacing;
			aimTopAlpha[target] = keyAimAlpha;
			overlapDimAlpha[target] = keyDimAlpha;
			screenX[target] = keyScreenX;
			screenY[target] = keyScreenY;
			screenVisible[target] = keyScreenVisible;
			aimTopEligible[target] = keyEligible;
		}
	}

	int nextOverlayDrawIndex(int count) {
		int best = -1;
		for (int i = 0; i < count; i++) {
			if (overlayDrawn[i] || aimTopAlpha[i] <= 0.02F) continue;
			if (best < 0 || shouldDrawBefore(i, best)) best = i;
		}
		return best;
	}

	private boolean shouldDrawBefore(int first, int second) {
		float targetFirst = targetAlpha(facingDot[first]);
		float targetSecond = targetAlpha(facingDot[second]);
		if (Math.abs(targetFirst - targetSecond) > 0.001F) return targetFirst < targetSecond;
		if (Math.abs(aimTopAlpha[first] - aimTopAlpha[second]) > 0.001F) {
			return aimTopAlpha[first] < aimTopAlpha[second];
		}
		return distanceSquared[first] > distanceSquared[second];
	}

	private void copy(int source, int target) {
		distanceSquared[target] = distanceSquared[source];
		waypoints[target] = waypoints[source];
		worldX[target] = worldX[source];
		worldY[target] = worldY[source];
		worldZ[target] = worldZ[source];
		alpha[target] = alpha[source];
		iconScale[target] = iconScale[source];
		showDistance[target] = showDistance[source];
		facingDot[target] = facingDot[source];
		aimTopAlpha[target] = aimTopAlpha[source];
		overlapDimAlpha[target] = overlapDimAlpha[source];
		screenX[target] = screenX[source];
		screenY[target] = screenY[source];
		screenVisible[target] = screenVisible[source];
		aimTopEligible[target] = aimTopEligible[source];
	}

	private static float targetAlpha(float dotProduct) {
		float angle = (float) Math.toDegrees(Math.acos(Mth.clamp(dotProduct, -1.0F, 1.0F)));
		if (angle <= AIM_TOP_FULL_ANGLE_DEG) return 1.0F;
		if (angle >= AIM_TOP_FADE_ANGLE_DEG) return 0.0F;
		float value = 1.0F - (angle - AIM_TOP_FULL_ANGLE_DEG)
			/ Math.max(0.1F, AIM_TOP_FADE_ANGLE_DEG - AIM_TOP_FULL_ANGLE_DEG);
		return value * value * (3.0F - 2.0F * value);
	}

	private static float approach(float current, float target, float maxDelta) {
		return current < target ? Math.min(target, current + maxDelta) : Math.max(target, current - maxDelta);
	}

}
