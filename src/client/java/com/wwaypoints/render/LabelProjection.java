package com.wwaypoints.render;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

final class LabelProjection {
	private static final double MIN_FORWARD_DEPTH = 1e-3;
	private static final double MIN_VALID_FOV_DEG = 0.01;
	private static final double MAX_VALID_FOV_DEG = 179.0;
	private static final float MAX_FOV_SCALE_MUL = 10_000.0F;
	private static final float BASE_VIEWPORT_MARGIN_PX = 64.0F;

	private LabelProjection() {
	}

	static float sanitizeFovDegrees(float fovDeg, float fallbackFovDeg) {
		float fallback = Float.isFinite(fallbackFovDeg)
			? (float) Mth.clamp(fallbackFovDeg, MIN_VALID_FOV_DEG, MAX_VALID_FOV_DEG)
			: 70.0F;
		if (!Float.isFinite(fovDeg) || fovDeg <= 0.0F || fovDeg >= 180.0F) {
			return fallback;
		}
		return (float) Mth.clamp(fovDeg, MIN_VALID_FOV_DEG, MAX_VALID_FOV_DEG);
	}

	static float fovScaleMultiplier(float currentFovDeg, float referenceFovDeg) {
		float current = sanitizeFovDegrees(currentFovDeg, referenceFovDeg);
		float reference = sanitizeFovDegrees(referenceFovDeg, 70.0F);
		double tanHalfCurrent = Math.tan(Math.toRadians(current) * 0.5);
		double tanHalfReference = Math.tan(Math.toRadians(reference) * 0.5);
		if (!Double.isFinite(tanHalfCurrent) || !Double.isFinite(tanHalfReference)
			|| tanHalfCurrent <= 0.0 || tanHalfReference <= 0.0) {
			return 1.0F;
		}
		return Mth.clamp((float) (tanHalfReference / tanHalfCurrent), 0.0001F, MAX_FOV_SCALE_MUL);
	}

	static float viewportMargin(int screenW, int screenH, float fovScaleMul) {
		float zoomScale = Float.isFinite(fovScaleMul) ? Math.max(1.0F, fovScaleMul) : 1.0F;
		float maxMargin = Math.max(BASE_VIEWPORT_MARGIN_PX, Math.max(screenW, screenH) * 2.0F);
		return Mth.clamp(BASE_VIEWPORT_MARGIN_PX * zoomScale, BASE_VIEWPORT_MARGIN_PX, maxMargin);
	}

	static boolean isWithinExpandedViewport(float x, float y, int screenW, int screenH, float margin) {
		return Float.isFinite(x) && Float.isFinite(y)
			&& x >= -margin && x <= screenW + margin
			&& y >= -margin && y <= screenH + margin;
	}

	static boolean worldToScreen(
		double camX,
		double camY,
		double camZ,
		float yawDeg,
		float pitchDeg,
		double worldX,
		double worldY,
		double worldZ,
		double focalLength,
		double centerX,
		double centerY,
		float[] out2
	) {
		return project(basis(yawDeg, pitchDeg), worldX - camX, worldY - camY, worldZ - camZ,
			focalLength, centerX, centerY, out2);
	}

	record Basis(Vec3 forward, Vec3 right, Vec3 up) {}

	static Basis basis(float yawDeg, float pitchDeg) {
		Vec3 forward = forward(yawDeg, pitchDeg);
		Vec3 right = right(yawDeg);
		return new Basis(forward, right, up(forward, right));
	}

	static boolean project(Basis basis, double rx, double ry, double rz,
		double focalLength, double centerX, double centerY, float[] out2) {
		if (out2 == null || out2.length < 2) return false;
		Vec3 forward = basis.forward;
		Vec3 right = basis.right;
		Vec3 up = basis.up;
		double depth = rx * forward.x + ry * forward.y + rz * forward.z;
		if (!(depth > MIN_FORWARD_DEPTH)) {
			return false;
		}

		double viewX = rx * right.x + ry * right.y + rz * right.z;
		double viewY = rx * up.x + ry * up.y + rz * up.z;
		double sx = centerX + (viewX / depth) * focalLength;
		double sy = centerY - (viewY / depth) * focalLength;
		if (!Double.isFinite(sx) || !Double.isFinite(sy)) {
			return false;
		}
		out2[0] = (float) sx;
		out2[1] = (float) sy;
		return true;
	}

	static float cameraFacingDot(float yawDeg, float pitchDeg, double dx, double dy, double dz) {
		return cameraFacingDot(forward(yawDeg, pitchDeg), dx, dy, dz);
	}

	static float cameraFacingDot(Vec3 forward, double dx, double dy, double dz) {
		double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
		if (!(len > 1.0E-6)) {
			return 1.0F;
		}
		double dot = dx * forward.x + dy * forward.y + dz * forward.z;
		return Mth.clamp((float) (dot / len), -1.0F, 1.0F);
	}

	private static Vec3 forward(float yawDeg, float pitchDeg) {
		return Vec3.directionFromRotation(pitchDeg, yawDeg).normalize();
	}

	private static Vec3 right(float yawDeg) {
		double yawRadians = Math.toRadians(yawDeg);
		return new Vec3(-Math.cos(yawRadians), 0.0D, -Math.sin(yawRadians)).normalize();
	}

	private static Vec3 up(Vec3 forward, Vec3 right) {
		return right.cross(forward).normalize();
	}
}
