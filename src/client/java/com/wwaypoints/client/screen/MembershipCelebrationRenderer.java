package com.wwaypoints.client.screen;

import net.minecraft.client.gui.GuiGraphics;

/** Decorative light geometry only; player and membership artwork remain existing textures. */
final class MembershipCelebrationRenderer {
	private static final double TAU = Math.PI * 2;
	private MembershipCelebrationRenderer() { }

	static void render(GuiGraphics g, int variant, int cx, int cy, double radius, double time) {
		if (variant >= 3) {
			MembershipPathCelebrationRenderer.render(g, variant, cx, cy, radius, time);
			return;
		}
		double intro = ease(time / 0.45);
		double settle = ease((time - 1.8) / 1.2);
		// Wide, low-opacity halo establishes depth without a full-screen flash.
		for (int band = 20; band > 0; band--) {
			double r = radius * (0.25 + band * 0.045);
			ring(g, cx, cy, r, 0.58, 0xD6A84F, intro * (1 - settle * 0.6) * 0.018, 3);
		}
		switch (variant) {
			case 1 -> aurora(g, cx, cy, radius, time);
			case 2 -> constellation(g, cx, cy, radius, time);
			default -> swirl(g, cx, cy, radius, time);
		}
		double burst = ease((time - 1.5) / 0.9);
		if (burst > 0 && burst < 1) {
			ring(g, cx, cy, 30 + radius * burst, 0.72, 0xFFE6AF, (1 - burst) * 0.7, 2);
		}
		// Deterministic sparks keep replays comparable and allocate nothing per frame.
		for (int i = 0; i < 42; i++) {
			double angle = i * 2.399963 + time * (i % 2 == 0 ? 0.1 : -0.1);
			double travel = ease((time - 1.5 - (i % 7) * 0.035) / 1.35);
			double r = 24 + radius * travel * (0.5 + (i % 9) / 10.0);
			double alpha = Math.sin(travel * Math.PI) * 0.65;
			light(g, cx + Math.cos(angle) * r, cy + Math.sin(angle) * r * 0.6,
				1, i % 3 == 0 ? 0xB9DFFF : 0xFFE4A0, alpha);
		}
	}

	private static void swirl(GuiGraphics g, int cx, int cy, double radius, double t) {
		double head = ease(t / 1.65);
		double fade = 1 - ease((t - 1.85) / 1.0);
		// Twin helices weave around a travelling W-shaped spine instead of a circular orbit.
		for (int arm = 0; arm < 2; arm++) {
			for (int j = 0; j < 240; j++) {
				double u = j / 239.0;
				if (u > head) break;
				double angle = u * TAU * 3 - t * 5 + arm * Math.PI;
				double depth = Math.sin(angle);
				double coil = radius * 0.075 * (1 - ease((t - 1.35) / 0.6) * 0.7);
				double trail = 0.25 + 0.75 * Math.max(0, 1 - (head - u) / 0.5);
				light(g, cx + (u * 2 - 1) * radius + Math.cos(angle) * coil,
					cy + MembershipPathCelebrationRenderer.pathY(u, true) * radius + depth * coil,
					depth > 0 ? 2 : 1, arm == 0 ? 0xFFCF77 : 0xB6D8FF,
					trail * fade * ease(t / 0.3) * (0.55 + depth * 0.15));
			}
		}
	}

	private static void aurora(GuiGraphics g, int cx, int cy, double radius, double t) {
		double open = ease((t - 1.8) / 1.2);
		double alpha = ease(t / 0.4) * (1 - ease((t - 2) / 1.2));
		for (int ribbon = 0; ribbon < 3; ribbon++) {
			int rgb = ribbon == 0 ? 0x69CCCA : ribbon == 1 ? 0x9B9CE8 : 0xF1CD83;
			for (int i = 0; i < 180; i++) {
				double u = i / 179.0;
				double x = cx + (u * 2 - 1) * radius;
				// Broad curtains keep two valleys visible while their edges gently flutter.
				double wave = Math.sin(u * 13 + t * 1.4 + ribbon * 0.7) * 0.035;
				double y = cy + (MembershipPathCelebrationRenderer.pathY(u, true) + wave) * radius
					+ (ribbon - 1) * 5 - open * radius * 0.45;
				double strength = (0.35 + 0.65 * Math.sin(u * Math.PI)) * alpha;
				for (int layer = 7; layer >= 0; layer--) {
					int px = (int) Math.round(x);
					int py = (int) Math.round(y - layer * 4);
					g.fill(px, py, px + Math.max(2, (int) Math.ceil(radius / 60)), py + 5,
						color(rgb, strength * (0.1 - layer * 0.01)));
				}
				light(g, x, y, 1, rgb, strength * 0.5);
			}
		}
	}

	private static void constellation(GuiGraphics g, int cx, int cy, double radius, double t) {
		double fade = 1 - ease((t - 2.1) / 1.1) * 0.85;
		// Five main stars and their smaller intermediate points ignite an open W chain.
		for (int i = 0; i <= 12; i++) {
			double u = i / 12.0;
			double x = cx + (u * 2 - 1) * radius;
			double y = cy + MembershipPathCelebrationRenderer.pathY(u, false) * radius;
			double progress = ease((t - 0.1 - i * 0.085) / 0.35);
			if (i < 12) {
				double next = (i + 1) / 12.0;
				double nextX = cx + (next * 2 - 1) * radius;
				double nextY = cy + MembershipPathCelebrationRenderer.pathY(next, false) * radius;
				line(g, x, y, x + (nextX - x) * progress, y + (nextY - y) * progress,
					0xAACCEB, progress * fade * 0.5);
			}
			light(g, x, y, i % 3 == 0 ? 2 : 1, 0xFFE4AA, progress * fade);
		}
	}

	private static void ring(GuiGraphics g, double cx, double cy, double radius, double aspect,
		int rgb, double alpha, int size) {
		if (alpha < 0.004) return;
		for (int i = 0; i < 160; i++) {
			double angle = i * TAU / 160;
			int x = (int) Math.round(cx + Math.cos(angle) * radius);
			int y = (int) Math.round(cy + Math.sin(angle) * radius * aspect);
			g.fill(x, y, x + size, y + size, color(rgb, alpha));
		}
	}

	private static void line(GuiGraphics g, double x, double y, double endX, double endY, int rgb, double alpha) {
		int steps = Math.max(1, (int) Math.ceil(Math.max(Math.abs(endX - x), Math.abs(endY - y))));
		for (int i = 0; i <= steps; i++) {
			int px = (int) Math.round(x + (endX - x) * i / steps);
			int py = (int) Math.round(y + (endY - y) * i / steps);
			g.fill(px, py, px + 1, py + 1, color(rgb, alpha));
		}
	}

	static void light(GuiGraphics g, double x, double y, int size, int rgb, double alpha) {
		if (alpha < 0.004) return;
		int px = (int) Math.round(x), py = (int) Math.round(y);
		g.fill(px - size - 3, py - size - 3, px + size + 3, py + size + 3, color(rgb, alpha * 0.045));
		g.fill(px - size - 1, py - size - 1, px + size + 1, py + size + 1, color(rgb, alpha * 0.14));
		g.fill(px - size, py - size, px + size, py + size, color(rgb, alpha));
	}

	static double ease(double value) {
		double clamped = Math.max(0, Math.min(1, value));
		return clamped * clamped * (3 - 2 * clamped);
	}
	static int color(int rgb, double alpha) {
		return ((int) Math.round(Math.max(0, Math.min(1, alpha)) * 255) << 24) | (rgb & 0xFFFFFF);
	}
}
