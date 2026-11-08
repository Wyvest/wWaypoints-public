package com.wwaypoints.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.wwaypoints.protocol.WaypointsFeature;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.lwjgl.glfw.GLFW;

public final class ToggleSneakService {
	private static final ThreadLocal<Integer> INTERACTION_SUPPRESS_DEPTH = ThreadLocal.withInitial(() -> 0);
	private static volatile boolean enabled;
	private static boolean normalKeyWasDown;
	private static boolean cancelArmed;

	private ToggleSneakService() {
	}

	public static boolean isEnabled() {
		return enabled && ExtraFeatures.enabled(com.wwaypoints.WaypointsClient.getConfig()) && ServerFeaturePolicy.allowsMod();
	}

	public static boolean staySneakedInContainersEnabled(ModConfig config) {
		return ServerFeaturePolicy.allows(WaypointsFeature.SNEAK_MODIFICATIONS)
			&& ExtraFeatures.enabled(config) && Boolean.TRUE.equals(config.toggleSneakStaySneakedInContainers);
	}

	public static boolean betterInteractionsEnabled(ModConfig config) {
		return ServerFeaturePolicy.allows(WaypointsFeature.SNEAK_MODIFICATIONS)
			&& ExtraFeatures.enabled(config) && Boolean.TRUE.equals(config.toggleSneakBetterInteractions);
	}

	public static boolean keybindOverridesEnabled(ModConfig config) {
		return ServerFeaturePolicy.allows(WaypointsFeature.SNEAK_MODIFICATIONS)
			&& ExtraFeatures.enabled(config) && config.sneakKeybindOverrides;
	}

	public static void toggle(Minecraft client) {
		if (!ServerFeaturePolicy.allowsMod() || !ExtraFeatures.enabled(com.wwaypoints.WaypointsClient.getConfig())) {
			forceDisable(client);
			return;
		}
		if (!canToggle(client != null && com.wwaypoints.client.compat.ClientScreenCompat.screen(client) != null)) return;
		boolean next = !enabled;
		if (next && client != null && client.options != null && client.options.keyShift != null) {
			client.options.keyShift.setDown(false);
		}
		enabled = next;
		// Only a new normal-sneak tap may cancel this toggle, not the activating press
		// when both actions share a key or normal sneak is already held.
		cancelArmed = false;
		normalKeyWasDown = isPhysicalSneakKeyDown(client);
	}

	public static boolean canToggle(boolean screenOpen) {
		return ExtraFeatures.enabled(com.wwaypoints.WaypointsClient.getConfig()) && ServerFeaturePolicy.allowsMod()
			&& (!screenOpen || ServerFeaturePolicy.allows(WaypointsFeature.SNEAK_MODIFICATIONS));
	}

	public static void tickKeybindOverrides(Minecraft client, ModConfig config) {
		if (!ServerFeaturePolicy.allowsMod() || !ExtraFeatures.enabled(config)) {
			forceDisable(client);
			return;
		}
		boolean overridesEnabled = keybindOverridesEnabled(config);
		boolean physicalSneakDown = isPhysicalSneakKeyDown(client);
		if (com.wwaypoints.client.compat.FlashbackInputCompat.keyboardCaptured()
			|| (client != null && com.wwaypoints.client.compat.ClientScreenCompat.screen(client) != null)) {
			cancelArmed = false;
			normalKeyWasDown = physicalSneakDown;
			return;
		}
		if (!overridesEnabled || !enabled) {
			cancelArmed = false;
			normalKeyWasDown = physicalSneakDown;
			return;
		}
		if (!normalKeyWasDown && physicalSneakDown) {
			cancelArmed = true;
		}
		if (normalKeyWasDown && !physicalSneakDown && cancelArmed) {
			enabled = false;
			cancelArmed = false;
			if (client != null && client.options != null && client.options.keyShift != null) {
				client.options.keyShift.setDown(false);
			}
		}
		normalKeyWasDown = physicalSneakDown;
	}

	public static void renderIndicator(GuiGraphics graphics, ModConfig config) {
		if (graphics == null || !isEnabled()) {
			return;
		}
		ModConfig.ToggleSneakIndicatorMode mode = config != null && config.toggleSneakIndicatorMode != null
			? config.toggleSneakIndicatorMode
			: ModConfig.ToggleSneakIndicatorMode.OFF;
		if (config == null || mode == ModConfig.ToggleSneakIndicatorMode.OFF) {
			return;
		}
		Minecraft client = Minecraft.getInstance();
		if (client == null || client.player == null || client.font == null) {
			return;
		}
		if (mode == ModConfig.ToggleSneakIndicatorMode.WHEN_CRAWLING && !isVisuallyCrawling(client.player)) {
			return;
		}
		int x = (client.getWindow().getGuiScaledWidth() - client.font.width("Toggle Sneak Enabled")) / 2;
		int y = client.getWindow().getGuiScaledHeight() - 59;
		Component text = Component.literal("Toggle Sneak Enabled").withStyle(ChatFormatting.GRAY);
		graphics.drawString(client.font, text, x, y, 0xFF9A9A9A, false);
	}

	public static boolean interactionSuppressed() {
		Integer depth = INTERACTION_SUPPRESS_DEPTH.get();
		return depth != null && depth > 0;
	}

	public static boolean vanillaSneakInteractionOverrideActive(Minecraft client, ModConfig config) {
		return enabled
			&& betterInteractionsEnabled(config)
			&& config != null
			&& !config.sneakKeybindOverrides
			&& client != null
			&& com.wwaypoints.client.compat.ClientScreenCompat.screen(client) == null
			&& isPhysicalSneakKeyDown(client);
	}

	public static void pushInteractionSuppression() {
		INTERACTION_SUPPRESS_DEPTH.set(INTERACTION_SUPPRESS_DEPTH.get() + 1);
	}

	public static void popInteractionSuppression() {
		int depth = INTERACTION_SUPPRESS_DEPTH.get();
		INTERACTION_SUPPRESS_DEPTH.set(Math.max(0, depth - 1));
	}

	public static void forceDisable(Minecraft client) {
		boolean wasEnabled = enabled;
		enabled = false;
		cancelArmed = false;
		normalKeyWasDown = false;
		INTERACTION_SUPPRESS_DEPTH.remove();
		// Repeated whole-mod enforcement must not clear the player's vanilla sneak key.
		if (wasEnabled && client != null && client.options != null && client.options.keyShift != null) {
			client.options.keyShift.setDown(false);
		}
	}

	private static boolean isPhysicalSneakKeyDown(Minecraft client) {
		if (client == null || client.options == null || client.options.keyShift == null || client.getWindow() == null) {
			return false;
		}
		try {
			InputConstants.Key key = KeyInputService.currentKey(client.options.keyShift);
			if (key == null) {
				return false;
			}
			if (key.getType() == InputConstants.Type.MOUSE) {
				int button = key.getValue();
				return button >= 0 && GLFW.glfwGetMouseButton(client.getWindow().handle(), button) == GLFW.GLFW_PRESS;
			}
			//? if <26.3 {
			if (key.getType() == InputConstants.Type.SCANCODE) {
				return false;
			}
			//?}
			return key.getValue() > 0 && InputConstants.isKeyDown(client.getWindow(), key.getValue());
		} catch (Throwable ignored) {
			return false;
		}
	}

	private static boolean isVisuallyCrawling(Player player) {
		try {
			return player != null && player.getPose() == Pose.SWIMMING && player.onGround() && !player.isInWater();
		} catch (Throwable ignored) {
			return false;
		}
	}
}
