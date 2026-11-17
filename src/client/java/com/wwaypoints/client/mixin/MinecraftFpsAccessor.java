package com.wwaypoints.client.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Reads the frame rate the game already counts.
 *
 * <p>{@code Minecraft.fps} is a private static field on every version this mod
 * builds for, from 1.20.1 to 26.3, so one accessor spans the range; the public
 * {@code getFps()} only appears later. HudCacheDetector needs it to tell a HUD
 * someone else is caching apart from a machine that is simply slow.
 */
@Mixin(Minecraft.class)
public interface MinecraftFpsAccessor {
	@Accessor("fps")
	static int wwaypoints$fps() {
		throw new AssertionError("MinecraftFpsAccessor was not applied");
	}
}
