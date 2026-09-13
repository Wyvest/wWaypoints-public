package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.ClientScreenCompat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;

/** Draws over the real destination screen without replacing it or intercepting input. */
final class MembershipCelebrationOverlay {
	private static MembershipCelebrationOverlay active;
	private final Screen destination;
	private final int variant;
	private final String title = MembershipCelebrationCopy.chooseTitle();
	private final MembershipCelebrationClock clock = new MembershipCelebrationClock(MembershipCelebrationTiming.TOTAL_SECONDS);

	private MembershipCelebrationOverlay(Screen destination) {
		this.destination = destination;
		variant = java.util.concurrent.ThreadLocalRandom.current().nextInt(6);
		clock.start();
	}

	static void start(Screen destination) {
		active = destination == null ? null : new MembershipCelebrationOverlay(destination);
	}

	static void render(Screen screen, GuiGraphics graphics) {
		if (active == null) return;
		Minecraft client = Minecraft.getInstance();
		// A visual parent may render inside another popup; only the actual destination draws this overlay.
		if (ClientScreenCompat.screen(client) != active.destination) {
			active = null;
			return;
		}
		if (screen != active.destination) return;
		active.clock.advance(System.nanoTime(), client.isWindowActive());
		if (active.clock.finished()) { active = null; return; }
		active.draw(client, graphics);
	}

	private void draw(Minecraft client, GuiGraphics g) {
		int width = client.getWindow().getGuiScaledWidth();
		int height = client.getWindow().getGuiScaledHeight();
		int cx = width / 2, cy = height / 2 - 12;
		double seconds = clock.seconds();
		double dock = MembershipCelebrationTiming.dock(seconds);
		double alpha = MembershipCelebrationTiming.messageAlpha(seconds);
		if (seconds < MembershipCelebrationTiming.EFFECT_SECONDS) {
			g.fill(0, 0, width, height, MembershipCelebrationRenderer.color(0x090D17, MembershipCelebrationTiming.dim(seconds)));
			MembershipCelebrationRenderer.render(g, variant, cx, cy,
				Math.min(width * 0.46, height * 0.72), MembershipCelebrationTiming.effectTime(seconds));
		}
		// Dock the player portrait and message together; the page remains live underneath.
		int cardWidth = Math.min(width - 12, Math.max(238,
			Math.max(client.font.width(title), client.font.width(MembershipCelebrationCopy.DETAIL)) + 48));
		int left = (width - cardWidth) / 2;
		int cardY = (int) Math.round((cy + 38) * (1 - dock) + 8 * dock);
		cardY -= (int) Math.round(MembershipCelebrationTiming.exit(seconds) * 60);
		if (alpha > 0.02) {
			g.fill(left, cardY, left + cardWidth, cardY + 44,
				MembershipCelebrationRenderer.color(0x111824, alpha * 0.94));
			g.fill(left, cardY, left + cardWidth, cardY + 1,
				MembershipCelebrationRenderer.color(0xEDC878, alpha * 0.8));
			int textX = left + 40;
			g.drawString(client.font, title, textX, cardY + 8,
				MembershipCelebrationRenderer.color(0xFFE4A0, alpha), false);
			g.drawString(client.font, MembershipCelebrationCopy.DETAIL, textX, cardY + 22,
				MembershipCelebrationRenderer.color(0xB7BCCB, alpha), false);
		}
		int faceX = (int) Math.round((cx - 16) * (1 - dock) + (left + 4) * dock);
		int faceY = (int) Math.round((cy - 16) * (1 - dock) + (cardY + 6) * dock);
		// Fixed integer scale avoids resampling; the portrait exits with the confirmation.
		SharePlayerFace.render(g, client.getUser().getName(), faceX, faceY, 32);
	}
}
