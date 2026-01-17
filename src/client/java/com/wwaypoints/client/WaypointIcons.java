package com.wwaypoints.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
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

	public static final String AUTOPICK_ICON_ID = "wwaypoints:autopick";
	public static final Identifier AUTOPICK_ICON_TEX = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/autopick.png");
	private static Boolean autopickIconPresent;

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
		if (AUTOPICK_ICON_ID.equals(iconId)) {
			// Fallback for render paths that only support ItemStack icons.
			return Items.WOODEN_PICKAXE;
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
		if (AUTOPICK_ICON_ID.equals(iconId)) {
			return "AutoPick";
		}
		try {
			return stack(iconId).getHoverName().getString();
		} catch (Exception e) {
			return iconId != null ? iconId : "Unknown";
		}
	}

	public static boolean isCustomTexture(String iconId) {
		return AUTOPICK_ICON_ID.equals(iconId);
	}

	public static Identifier texture(String iconId) {
		if (AUTOPICK_ICON_ID.equals(iconId)) {
			return AUTOPICK_ICON_TEX;
		}
		return null;
	}

	public static void renderIcon(GuiGraphics guiGraphics, String iconId, int x, int y) {
		renderIcon(guiGraphics, iconId, x, y, 16);
	}

	public static void renderIcon(GuiGraphics guiGraphics, String iconId, int x, int y, int size) {
		if (guiGraphics == null) {
			return;
		}
		Identifier tex = texture(iconId);
		if (tex != null) {
			if (AUTOPICK_ICON_TEX.equals(tex)) {
				if (autopickIconPresent == null) {
					Minecraft mc = Minecraft.getInstance();
					boolean present = true;
					if (mc != null) {
						try {
							present = mc.getResourceManager().getResource(tex).isPresent();
						} catch (Throwable ignored) {
							present = true;
						}
					}
					autopickIconPresent = present;
				}
				if (!autopickIconPresent) {
					guiGraphics.renderItem(stack(iconId), x, y);
					return;
				}
			}
			guiGraphics.blit(RenderPipelines.GUI_TEXTURED, tex, x, y, 0.0f, 0.0f, size, size, size, size, 0xFFFFFFFF);
			return;
		}
		guiGraphics.renderItem(stack(iconId), x, y);
	}
}
