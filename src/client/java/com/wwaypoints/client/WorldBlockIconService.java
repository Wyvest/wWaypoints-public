package com.wwaypoints.client;

import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.client.label.compose.LabelCompositions;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.material.Fluids;

public final class WorldBlockIconService {
	private WorldBlockIconService() {
	}

	public static String iconIdForWorldBlock(BlockPos pos) {
		Minecraft mc = Minecraft.getInstance();
		if (pos == null || mc == null || mc.level == null) {
			return null;
		}
		if (!mc.level.hasChunkAt(pos)) {
			return null;
		}
		net.minecraft.world.level.block.state.BlockState state = mc.level.getBlockState(pos);
		var fluid = state.getFluidState();
		if (fluid != null && !fluid.isEmpty()) {
			if (fluid.is(Fluids.WATER) || fluid.is(Fluids.FLOWING_WATER)) {
				var id = BuiltInRegistries.ITEM.getKey(net.minecraft.world.item.Items.WATER_BUCKET);
				return id != null ? id.toString() : "minecraft:water_bucket";
			}
			if (fluid.is(Fluids.LAVA) || fluid.is(Fluids.FLOWING_LAVA)) {
				var id = BuiltInRegistries.ITEM.getKey(net.minecraft.world.item.Items.LAVA_BUCKET);
				return id != null ? id.toString() : "minecraft:lava_bucket";
			}
		}
		net.minecraft.world.item.Item item = state.getBlock().asItem();
		if (item == null || item == net.minecraft.world.item.Items.AIR) {
			return null;
		}
		var id = BuiltInRegistries.ITEM.getKey(item);
		return id != null ? id.toString() : null;
	}

	public static String iconIdForWorldBlockIgnoringAir(BlockPos pos) {
		Minecraft mc = Minecraft.getInstance();
		if (pos == null || mc == null || mc.level == null) {
			return null;
		}
		net.minecraft.world.level.block.state.BlockState state = mc.level.getBlockState(pos);
		var fluid = state.getFluidState();
		if (fluid != null && !fluid.isEmpty()) {
			if (fluid.is(Fluids.WATER) || fluid.is(Fluids.FLOWING_WATER)) {
				var id = BuiltInRegistries.ITEM.getKey(net.minecraft.world.item.Items.WATER_BUCKET);
				return id != null ? id.toString() : "minecraft:water_bucket";
			}
			if (fluid.is(Fluids.LAVA) || fluid.is(Fluids.FLOWING_LAVA)) {
				var id = BuiltInRegistries.ITEM.getKey(net.minecraft.world.item.Items.LAVA_BUCKET);
				return id != null ? id.toString() : "minecraft:lava_bucket";
			}
		}
		net.minecraft.world.item.Item item = state.getBlock().asItem();
		if (item == null || item == net.minecraft.world.item.Items.AIR) {
			return null;
		}
		var id = BuiltInRegistries.ITEM.getKey(item);
		return id != null ? id.toString() : null;
	}

	public static boolean resolvePendingBlockIconImports(WaypointManager waypointManager) {
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.level == null || waypointManager == null) {
			return false;
		}
		boolean changed = false;
		for (Waypoint waypoint : waypointManager.getInternal()) {
			if (waypoint == null || !waypoint.hasPendingBlockIconResolution() || waypoint.getPosition() == null) {
				continue;
			}
			if (!mc.level.hasChunkAt(waypoint.getPosition())) {
				continue;
			}
			String iconId = iconIdForWorldBlock(waypoint.getPosition());
			if (iconId == null || iconId.isBlank()) {
				continue;
			}
			waypoint.setIconId(iconId);
			waypoint.clearPendingBlockIconResolution();
			com.wwaypoints.client.label.compose.LabelComposition composition = waypoint.getLabelComposition();
			if (composition == null && waypoint.getSourcePresetId() != null && !waypoint.getSourcePresetId().isBlank()) {
				composition = LabelCompositions.deepCopy(
					com.wwaypoints.client.label.preset.LabelPresetStore.getCompositionForPresetId(waypoint.getSourcePresetId())
				);
			}
			if (composition != null) {
				if (composition.icon == null) {
					composition.icon = new IconElement();
				}
				composition.icon.visible = true;
				composition.icon.source = IconElement.Source.BLOCK;
				composition.icon.iconId = iconId;
				composition.icon.customIconFile = "";
				waypoint.setLabelComposition(composition);
			}
			changed = true;
		}
		return changed;
	}
}
