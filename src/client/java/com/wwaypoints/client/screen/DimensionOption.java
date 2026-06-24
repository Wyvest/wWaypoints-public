package com.wwaypoints.client.screen;

import com.wwaypoints.wWaypointsClient;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

final class DimensionOption {
	static final DimensionOption OVERWORLD = new DimensionOption("Overworld", new ItemStack(Items.GRASS_BLOCK), "minecraft:overworld", true);
	static final DimensionOption NETHER = new DimensionOption("Nether", new ItemStack(Items.NETHERRACK), "minecraft:the_nether", true);
	static final DimensionOption END = new DimensionOption("End", new ItemStack(Items.END_STONE), "minecraft:the_end", true);

	final String label;
	final ItemStack icon;
	final String dimensionId;
	final boolean vanilla;

	DimensionOption(String label, ItemStack icon, String dimensionId, boolean vanilla) {
		this.label = label;
		this.icon = icon;
		this.dimensionId = dimensionId;
		this.vanilla = vanilla;
	}

	Component buttonLabel() {
		return Component.literal("   " + label);
	}

	static DimensionOption fromDimensionId(String id) {
		if ("minecraft:the_nether".equals(id)) return NETHER;
		if ("minecraft:the_end".equals(id)) return END;
		if ("minecraft:overworld".equals(id) || id == null || id.isBlank()) return OVERWORLD;
		return new DimensionOption(displayLabel(id), new ItemStack(Items.COMMAND_BLOCK), id, false);
	}

	static List<DimensionOption> valuesList() {
		ArrayList<DimensionOption> out = new ArrayList<>();
		for (String id : wWaypointsClient.getKnownDimensionIds()) {
			DimensionOption option = fromDimensionId(id);
			boolean exists = false;
			for (DimensionOption current : out) {
				if (current.dimensionId.equals(option.dimensionId)) {
					exists = true;
					break;
				}
			}
			if (!exists) out.add(option);
		}
		return out;
	}

	private static String displayLabel(String id) {
		if (id == null || id.isBlank()) return "Unknown";
		int colon = id.indexOf(':');
		String path = colon >= 0 ? id.substring(colon + 1) : id;
		if (path.isBlank()) return id;
		String[] parts = path.replace('_', ' ').replace('/', ' ').split(" ");
		StringBuilder sb = new StringBuilder();
		for (String part : parts) {
			if (part.isBlank()) continue;
			if (!sb.isEmpty()) sb.append(' ');
			sb.append(Character.toUpperCase(part.charAt(0))).append(part.length() > 1 ? part.substring(1) : "");
		}
		return sb.isEmpty() ? id : sb.toString();
	}

	@Override
	public boolean equals(Object obj) {
		return obj instanceof DimensionOption other && Objects.equals(this.dimensionId, other.dimensionId);
	}

	@Override
	public int hashCode() {
		return Objects.hashCode(this.dimensionId);
	}

	@Override
	public String toString() {
		return label;
	}
}
