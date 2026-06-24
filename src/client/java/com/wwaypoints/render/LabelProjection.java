package com.wwaypoints.render;

import net.minecraft.util.Mth;
import org.joml.Quaternionf;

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
		Quaternionf camRot,
		double worldX,
		double worldY,
		double worldZ,
		double focalLength,
		double centerX,
		double centerY,
		float[] out2
	) {
		if (out2 == null || out2.length < 2) return false;
		double rx = worldX - camX;
		double ry = worldY - camY;
		double rz = worldZ - camZ;

		// Camera.rotation() is used as a billboard rotation (camera->world). For view/projection we need world->camera.
		// For a unit quaternion, inverse == conjugate.
		double qx = -camRot.x;
		double qy = -camRot.y;
		double qz = -camRot.z;
		double qw = camRot.w;

		double tx = 2.0 * (qy * rz - qz * ry);
		double ty = 2.0 * (qz * rx - qx * rz);
		double tz = 2.0 * (qx * ry - qy * rx);

		double vx = rx + qw * tx + (qy * tz - qz * ty);
		double vy = ry + qw * ty + (qz * tx - qx * tz);
		double vz = rz + qw * tz + (qx * ty - qy * tx);

		// Vanilla view space looks down -Z.
		double forward = -vz;
		if (!(forward > MIN_FORWARD_DEPTH)) {
			return false;
		}

		double sx = centerX + (vx / forward) * focalLength;
		double sy = centerY - (vy / forward) * focalLength;
		if (!Double.isFinite(sx) || !Double.isFinite(sy)) {
			return false;
		}
		out2[0] = (float) sx;
		out2[1] = (float) sy;
		return true;
	}

	static float cameraFacingDot(Quaternionf camRot, double dx, double dy, double dz) {
		double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
		if (!(len > 1.0E-6) || camRot == null) {
			return 1.0F;
		}
		double qx = -camRot.x;
		double qy = -camRot.y;
		double qz = -camRot.z;
		double qw = camRot.w;
		double tx = 2.0 * (qy * dz - qz * dy);
		double ty = 2.0 * (qz * dx - qx * dz);
		double tz = 2.0 * (qx * dy - qy * dx);
		double vz = dz + qw * tz + (qx * ty - qy * tx);
		return Mth.clamp((float)(-vz / len), -1.0F, 1.0F);
	}
}
