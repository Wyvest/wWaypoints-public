package com.wwaypoints.client.screen;

/** Caps modal scale to its minimum layout while retaining whole framebuffer pixels when possible. */
public final class ModalScaleFit {
	public static float fit(float requested, double guiScale, int width, int height, int minimumWidth, int minimumHeight) {
		float limit = requested;
		if (minimumWidth > 0) limit = Math.min(limit, (float) width / minimumWidth);
		if (minimumHeight > 0) limit = Math.min(limit, (float) height / minimumHeight);
		if (limit >= requested) return requested;
		if (guiScale > 0) {
			int pixels = (int) Math.floor(limit * guiScale);
			if (pixels >= 1) return (float) (pixels / guiScale);
		}
		return limit;
	}
}
