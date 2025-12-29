package com.wwaypoints.client;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.LinkedHashMap;
import java.util.Map;

public final class WaypointIcons {
	private WaypointIcons() {
	}

	private static final int STACK_CACHE_MAX = 256;
	private static final Map<String, ItemStack> STACK_CACHE = new LinkedHashMap<>(STACK_CACHE_MAX, 0.75f, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<String, ItemStack> eldest) {
			return size() > STACK_CACHE_MAX;
		}
	};

	public static Item resolveItem(String iconId) {
		if (iconId == null || iconId.isBlank()) {
			return Items.GRASS_BLOCK;
		}
		Identifier id = Identifier.tryParse(iconId);
		if (id == null) {
			return Items.GRASS_BLOCK;
		}
		Item item = BuiltInRegistries.ITEM.getValue(id);
		return item != null && item != Items.AIR ? item : Items.GRASS_BLOCK;
	}

	public static ItemStack stack(String iconId) {
		String key = iconId != null ? iconId : "";
		ItemStack cached = STACK_CACHE.get(key);
		if (cached != null) {
			return cached;
		}
		ItemStack stack = new ItemStack(resolveItem(iconId));
		STACK_CACHE.put(key, stack);
		return stack;
	}

	public static String displayName(String iconId) {
		try {
			return stack(iconId).getHoverName().getString();
		} catch (Exception e) {
			return iconId != null ? iconId : "Unknown";
		}
	}
}
