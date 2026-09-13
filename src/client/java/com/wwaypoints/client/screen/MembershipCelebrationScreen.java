package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.CompatScreen;
import com.wwaypoints.client.dev.DeveloperPreviewState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** Launch-gated demo controls for the shared effect choreography. */
public final class MembershipCelebrationScreen extends CompatScreen {
	private static final String[] NAMES = {"Swirl", "Aurora", "Constellation", "Arc", "Current", "Comets"};
	private final MembershipCelebrationClock clock = new MembershipCelebrationClock(MembershipCelebrationTiming.TOTAL_SECONDS);
	private int variant;
	private UiButton play;
	private String celebrationTitle = "";

	private MembershipCelebrationScreen(int variant) {
		super(Component.literal("Membership celebration demos"));
		this.variant = Math.floorMod(variant, NAMES.length);
	}

	public static void openDemo(int variant) {
		if (DeveloperPreviewState.enabled()) Minecraft.getInstance().setScreen(new MembershipCelebrationScreen(variant));
	}

	@Override protected void init() {
		int buttonWidth = Math.min(100, (width - 32) / 3);
		for (int i = 0; i < NAMES.length; i++) {
			final int index = i;
			addRenderableWidget(new UiButton(width / 2 - (buttonWidth * 3 + 12) / 2 + (i % 3) * (buttonWidth + 6),
				30 + (i / 3) * 24, buttonWidth, 20, Component.literal(NAMES[i]), () -> select(index)));
		}
		play = addRenderableWidget(new UiButton(width / 2 - 72, height - 55, 144, 22,
			Component.literal(clock.started() ? "Replay" : "Continue"), this::play));
	}

	private void select(int index) {
		variant = index;
		clock.reset();
		play.active = true;
		play.setMessage(Component.literal("Continue"));
	}

	private void play() {
		if (clock.started() && !clock.finished()) return;
		celebrationTitle = MembershipCelebrationCopy.chooseTitle();
		clock.start();
		play.active = false;
		play.setMessage(Component.literal("Playing…"));
	}

	@Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		clock.advance(System.nanoTime(), minecraft.isWindowActive());
		if (clock.finished()) {
			play.active = true;
			play.setMessage(Component.literal("Replay"));
		}
		graphics.fill(0, 0, width, height, 0xFF090D17);
		int cx = width / 2;
		int cy = Math.min(height / 2, height - 134);
		double t = MembershipCelebrationTiming.effectTime(clock.seconds());
		graphics.enableScissor(0, 80, width, Math.max(81, height - 64));
		if (clock.started()) MembershipCelebrationRenderer.render(graphics, variant, cx, cy,
			Math.min(width / 2.4, Math.max(35, (height - 145) / 2.0)), t);
		int faceY = cy - 24 + (int) Math.round((1 - MembershipCelebrationRenderer.ease(t / 1.5)) * 8);
		SharePlayerFace.render(graphics, minecraft.getUser().getName(), cx - 24, faceY, 48);
		if (t > 1.6) PartyPowerActionVisuals.bolt(graphics, cx + 17, faceY + 34, 0xFFFFE4A0);
		double reveal = MembershipCelebrationRenderer.ease((t - 1.65) / 0.6);
		if (!clock.started()) {
			graphics.drawCenteredString(font, "Ready for your big moment?", cx, cy + 42, 0xFFEBDCC0);
		} else if (reveal > 0.02) {
			int y = cy + 40 + (int) ((1 - reveal) * 8);
			graphics.drawCenteredString(font, celebrationTitle, cx, y,
				MembershipCelebrationRenderer.color(0xFFE4A0, reveal));
			graphics.drawCenteredString(font, MembershipCelebrationCopy.DETAIL, cx, y + 17,
				MembershipCelebrationRenderer.color(0xB7BCCB, reveal));
		}
		graphics.disableScissor();
			graphics.drawCenteredString(font, "CELEBRATION DEMO / " + NAMES[variant], cx, 13, 0xFFE4C98A);
			graphics.drawCenteredString(font, "Visual preview only · no account changes", cx, height - 23, 0xFF8A93A7);
		super.render(graphics, mouseX, mouseY, delta);
	}

	@Override public boolean keyPressed(KeyEvent event) {
		if (event != null) {
			if (event.key() >= GLFW.GLFW_KEY_1 && event.key() <= GLFW.GLFW_KEY_6) {
				select(event.key() - GLFW.GLFW_KEY_1);
				return true;
			}
			if (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER) {
				play();
				return true;
			}
		}
		return super.keyPressed(event);
	}
	@Override public boolean isPauseScreen() { return false; }
	@Override public void onClose() { minecraft.setScreen(null); }
}
