package com.wwaypoints.client.util;

import java.lang.reflect.Field;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/** Compatibility helpers for key mapping metadata not exposed by Minecraft. */
public final class KeyMappingUtils {
	private KeyMappingUtils() {
	}

	public static int vanillaSneakOrder() {
		try {
			Minecraft client = Minecraft.getInstance();
			if (client == null || client.options == null || client.options.keyShift == null) {
				return 0;
			}
			Field order = KeyMapping.class.getDeclaredField("order");
			order.setAccessible(true);
			return order.getInt(client.options.keyShift);
		} catch (Throwable ignored) {
			return 0;
		}
	}
}
