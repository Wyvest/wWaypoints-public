package com.wwaypoints.client;

import com.wwaypoints.client.compat.ClientMessageCompat;
import com.wwaypoints.client.mixin.MinecraftFpsAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/**
 * Tells a player once when something outside this mod is throttling the HUD,
 * because the symptom is ours and the cause is not.
 *
 * <p>See {@link HudCacheDetector} for what is measured and why. This half only
 * supplies the frame rate and delivers the message.
 *
 * <p>Everything here fails silent. If the frame-rate accessor did not apply,
 * the detector is handed a zero and stays quiet for the rest of the run: a
 * missing diagnostic must never be worse than the thing it diagnoses.
 */
public final class HudCacheWatch {
	private static final HudCacheDetector DETECTOR = new HudCacheDetector();
	private static boolean frameRateUnavailable;

	private HudCacheWatch() {
	}

	/** Called once per HUD draw of the waypoint labels. */
	public static void observe() {
		if (DETECTOR.hasReported()) {
			return;
		}
		if (!DETECTOR.observeHudDraw(frameRate(), System.nanoTime())) {
			return;
		}
		Minecraft client = Minecraft.getInstance();
		if (client == null) {
			return;
		}
		ClientMessageCompat.chat(client, Component.translatable("wwaypoints.notice.hud_cached"));
	}

	private static int frameRate() {
		if (frameRateUnavailable) {
			return 0;
		}
		try {
			return MinecraftFpsAccessor.wwaypoints$fps();
		} catch (Throwable ignored) {
			// One failure is enough; stop paying for it every frame.
			frameRateUnavailable = true;
			return 0;
		}
	}
}
