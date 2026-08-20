package com.wwaypoints.client;

import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class WaylandCursorRecoveryService {
	private static final Logger LOGGER = LoggerFactory.getLogger("wWaypoints");
	private static int pendingRegrabTicks;

	private WaylandCursorRecoveryService() {
	}

	public static void schedule(Minecraft client) {
		if (client != null && isLinuxWaylandSession()) {
			pendingRegrabTicks = Math.max(pendingRegrabTicks, 1);
		}
	}

	public static void tick(Minecraft client) {
		if (pendingRegrabTicks <= 0) {
			return;
		}
		if (!canRegrab(client)) {
			pendingRegrabTicks = 0;
			return;
		}
		pendingRegrabTicks--;
		if (pendingRegrabTicks > 0) {
			return;
		}
		try {
			client.mouseHandler.grabMouse();
		} catch (Throwable error) {
			LOGGER.warn("Failed to re-grab mouse after closing wWaypoints screen", error);
		}
	}

	private static boolean canRegrab(Minecraft client) {
		return client != null
			&& isLinuxWaylandSession()
			&& com.wwaypoints.client.compat.ClientScreenCompat.screen(client) == null
			&& client.player != null
			&& client.level != null;
	}

	static boolean isLinuxWaylandSession() {
		String osName = System.getProperty("os.name", "");
		if (osName == null || !osName.toLowerCase(java.util.Locale.ROOT).contains("linux")) {
			return false;
		}
		try {
			return GLFW.glfwGetPlatform() == GLFW.GLFW_PLATFORM_WAYLAND;
		} catch (Throwable ignored) {
		}
		String sessionType = System.getenv("XDG_SESSION_TYPE");
		String waylandDisplay = System.getenv("WAYLAND_DISPLAY");
		return (sessionType != null && sessionType.equalsIgnoreCase("wayland"))
			|| (waylandDisplay != null && !waylandDisplay.isBlank());
	}
}
