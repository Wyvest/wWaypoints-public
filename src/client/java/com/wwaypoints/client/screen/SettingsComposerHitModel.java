package com.wwaypoints.client.screen;

import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.ShapeElement;
import net.minecraft.util.Mth;

import java.util.List;

final class SettingsComposerHitModel {
	private SettingsComposerHitModel() {
	}

	static void setRect(int[] rect, int x, int y, int w, int h) {
		if (rect != null && rect.length >= 4) {
			rect[0] = x;
			rect[1] = y;
			rect[2] = w;
			rect[3] = h;
		}
	}

	static boolean rectContains(int[] rect, double mouseX, double mouseY) {
		return rect != null
			&& rect.length >= 4
			&& rect[2] > 0
			&& rect[3] > 0
			&& mouseX >= rect[0]
			&& mouseX <= rect[0] + rect[2]
			&& mouseY >= rect[1]
			&& mouseY <= rect[1] + rect[3];
	}

	static boolean previewColorHit(double mouseX, double mouseY, int[] swatchRect, int[] hexRect, int[] overlayRect) {
		return rectContains(swatchRect, mouseX, mouseY)
			|| rectContains(hexRect, mouseX, mouseY)
			|| rectContains(overlayRect, mouseX, mouseY);
	}

	static String hitElement(
		double mouseX,
		double mouseY,
		LabelComposition comp,
		List<String> kinds,
		float[] screenXF,
		float[] screenYF,
		float[] screenWF,
		float[] screenHF
	) {
		for (int i = kinds.size() - 1; i >= 0; i--) {
			String kind = kinds.get(i);
			int idx = SettingsComposerSelectionModel.index(kind);
			if (idx < 0 || screenWF[idx] <= 0.0F || screenHF[idx] <= 0.0F) {
				continue;
			}
			float halfW = screenWF[idx] * 0.5F;
			float halfH = screenHF[idx] * 0.5F;
			float tol = Math.min(2.0F, 0.25F * Math.min(halfW, halfH));
			float cx = screenXF[idx] + halfW;
			float cy = screenYF[idx] + halfH;
			Object element = comp != null ? comp.elementForKind(kind) : null;
			if (element instanceof ShapeElement shape) {
				float lx = (float)(mouseX - cx);
				float ly = (float)(mouseY - cy);
				if (shape.rotationDeg != 0) {
					double rad = -Math.toRadians(shape.rotationDeg);
					double rc = Math.cos(rad);
					double rs = Math.sin(rad);
					float nx = (float)(lx * rc - ly * rs);
					float ny = (float)(lx * rs + ly * rc);
					lx = nx;
					ly = ny;
				}
				if (shapePrimitiveContains(shape.type, lx, ly, halfW, halfH, tol)) {
					return kind;
				}
			} else if (mouseX >= cx - halfW - tol
				&& mouseX <= cx + halfW + tol
				&& mouseY >= cy - halfH - tol
				&& mouseY <= cy + halfH + tol) {
				return kind;
			}
		}
		return "";
	}

	static int hitHandleIndex(double mouseX, double mouseY, int[] centers, int handle, boolean[] visibleMask) {
		for (int i = 0; i < centers.length; i += 2) {
			int handleIdx = i / 2;
			if (visibleMask != null && handleIdx < visibleMask.length && !visibleMask[handleIdx]) {
				continue;
			}
			if (Math.abs(mouseX - centers[i]) <= handle && Math.abs(mouseY - centers[i + 1]) <= handle) {
				return handleIdx;
			}
		}
		return -1;
	}

	private static boolean shapePrimitiveContains(ShapeElement.Type type, float lx, float ly, float halfW, float halfH, float tol) {
		float ax = halfW + tol;
		float ay = halfH + tol;
		if (Math.abs(lx) > ax || Math.abs(ly) > ay) return false;
		switch (type) {
			case SQUARE:
				return true;
			case CIRCLE: {
				if (ax <= 0.0F || ay <= 0.0F) return false;
				float nx = lx / ax;
				float ny = ly / ay;
				return nx * nx + ny * ny <= 1.0F;
			}
			case DIAMOND: {
				if (ax <= 0.0F || ay <= 0.0F) return false;
				return Math.abs(lx) / ax + Math.abs(ly) / ay <= 1.0F;
			}
			case TRIANGLE: {
				if (ay <= 0.0F) return false;
				float yT = (ly + ay) / (2.0F * ay);
				yT = Mth.clamp(yT, 0.0F, 1.0F);
				float xMax = ax * yT;
				return Math.abs(lx) <= xMax + tol;
			}
			default:
				return true;
		}
	}
}







