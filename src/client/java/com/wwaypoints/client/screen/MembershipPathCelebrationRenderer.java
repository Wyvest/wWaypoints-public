package com.wwaypoints.client.screen;

import net.minecraft.client.gui.GuiGraphics;

/** Transient W-shaped trajectories, never a letter overlay or replacement player artwork. */
final class MembershipPathCelebrationRenderer {
	private MembershipPathCelebrationRenderer() { }

	static void render(GuiGraphics g, int variant, int cx, int cy, double radius, double t) {
		switch (variant) {
			case 3 -> arc(g, cx, cy, radius, t);
			case 4 -> current(g, cx, cy, radius, t);
			case 5 -> comets(g, cx, cy, radius, t);
			default -> { }
		}
	}

	private static void arc(GuiGraphics g, int cx, int cy, double r, double t) {
		// A travelling electrical leader writes four bends, with short branching discharges.
		double head = ease((t - 0.1) / 1.4);
		double fade = 1 - ease((t - 1.65) / 0.85);
		for (int i = 0; i <= 260; i++) {
			double u = i / 260.0;
			if (u > head) break;
			double age = head - u;
			double intensity = (0.22 + 0.65 * Math.exp(-age * 14)) * fade;
			double x = cx + (u * 2 - 1) * r;
			double y = cy + pathY(u, false) * r;
			double jag = Math.sin(i * 2.13) * Math.sin(i * 0.61) * 2.2;
			light(g, x, y + jag, 1, 0x99CDFF, intensity);
			if (age < 0.04) light(g, x, y, 1, 0xF0F8FF, intensity);
			if (i % 23 == 0) {
				for (int j = 1; j < 12; j++)
					light(g, x + j * 0.6, y - j + Math.sin(j * 1.6), 1, 0x79B9FF,
						intensity * (1 - j / 12.0) * 0.5);
			}
		}
		// The charge releases as rising embers rather than a shared ring/burst effect.
		for (int i = 0; i < 38; i++) {
			double rise = ease((t - 1.5 - (i % 5) * 0.04) / 1.3);
			if (rise <= 0 || rise >= 1) continue;
			double u = i / 37.0;
			light(g, cx + (u * 2 - 1) * r + Math.sin(i * 8.1) * rise * 13,
				cy + pathY(u, false) * r - rise * 45, 1, 0xB7DFFF, Math.sin(rise * Math.PI) * 0.6);
		}
	}

	private static void current(GuiGraphics g, int cx, int cy, double r, double t) {
		// A silk-like stream crosses two rounded valleys; layers lag behind its leading tip.
		for (int lane = 0; lane < 5; lane++) {
			double head = ease((t - lane * 0.065) / 1.8);
			double fade = 1 - ease((t - 2.0) / 1.1);
			for (int i = 0; i < 230; i++) {
				double u = i / 229.0;
				if (u > head) break;
				double trail = Math.max(0, 1 - (head - u) / 0.65);
				double flutter = Math.sin(u * 14 - t * 4 + lane * 0.5) * Math.sin(u * Math.PI) * 3;
				light(g, cx + (u * 2 - 1) * r,
					cy + pathY(u, true) * r + (lane - 2) * 2 + flutter,
					1, lane < 2 ? 0x76E1D2 : 0xFFE0A3, trail * fade * 0.42);
			}
		}
	}

	private static void comets(GuiGraphics g, int cx, int cy, double r, double t) {
		// Two falling comets rebound at separate low points, then climb past one another.
		for (int side = 0; side < 2; side++) {
			for (int i = 95; i >= 0; i--) {
				double local = (t - 0.1 - i * 0.009) / 1.7;
				if (local <= 0) continue;
				double p = Math.min(1, local);
				double u = p * 0.5;
				double x = (u * 2 - 1) * r;
				double y = pathY(u, false) * r;
				if (local > 1) {
					double escape = local - 1;
					x += escape * r * 1.8;
					y -= escape * r * 1.5;
				}
				double fade = 1 - ease((t - 2.0) / 1.0);
				light(g, cx + (side == 0 ? x : -x), cy + y, i < 4 ? 2 : 1,
					side == 0 ? 0xFFC782 : 0xADAFFF, (1 - i / 96.0) * fade * 0.8);
			}
		}
	}

	/** Two valleys with a raised center; normalized so the animation scales with its canvas. */
	static double pathY(double progress, boolean smooth) {
		double p = Math.max(0, Math.min(1, progress));
		double segment = p * 4;
		int index = Math.min(3, (int) segment);
		double local = segment - index;
		if (smooth) local = ease(local);
		double start = level(index), end = level(index + 1);
		return start + (end - start) * local;
	}

	private static double level(int vertex) { return vertex % 2 == 1 ? 0.30 : vertex == 2 ? -0.35 : -0.55; }
	private static double ease(double value) { return MembershipCelebrationRenderer.ease(value); }
	private static void light(GuiGraphics g, double x, double y, int size, int rgb, double alpha) {
		MembershipCelebrationRenderer.light(g, x, y, size, rgb, alpha);
	}
}
