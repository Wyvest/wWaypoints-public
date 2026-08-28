package com.wwaypoints.client;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

/** Coordinates Hoplite waypoint creation, folder membership, and arrival cleanup. */
public final class HopliteWaypointRuntime {
	public interface Context {
		WaypointManager waypointManager();
		ModConfig config();
		String currentWorldId();
		String defaultIconId();
		boolean isDeathWaypoint(Waypoint waypoint);
		void saveWaypoints();
	}

	private final Context context;

	public HopliteWaypointRuntime(Context context) {
		this.context = context;
	}

	public void tickSupplyDrops(Minecraft client) {
		WaypointManager manager = context.waypointManager();
		ModConfig config = context.config();
		HopliteSupplyDropService.tickArrivalCleanup(client, manager, config, context::saveWaypoints, waypoint -> fadeEndBlocks(waypoint, context.config()));
	}

	public void tickAutoPick(Minecraft client) {
		WaypointManager manager = context.waypointManager();
		ModConfig config = context.config();
		HopliteAutoPickService.tickArrivalCleanup(client, manager, config, context::saveWaypoints, waypoint -> fadeEndBlocks(waypoint, context.config()));
	}

	public boolean syncFolder(WaypointManager manager, boolean enabled) {
		return SystemFolderService.syncHopliteFolder(manager, enabled, this::isHopliteWaypoint);
	}

	public void syncFolderStateNow() {
		String worldId = context.currentWorldId();
		if (context.config() == null || worldId == null || worldId.isBlank()) {
			return;
		}
		if (syncFolder(context.waypointManager(), true)) {
			context.saveWaypoints();
		}
	}

	public void maybeCreateSupplyDrop(int x, int z) {
		HopliteSupplyDropService.maybeCreate(x, z, context.waypointManager(), context.config(), context.defaultIconId(), () -> {
			syncFolder(context.waypointManager(), true);
			context.saveWaypoints();
		});
	}

	public boolean createAutoPickTestWaypoint(Minecraft client) {
		if (client == null || client.player == null) {
			return false;
		}
		WaypointManager manager = context.waypointManager();
		BlockPos pos = client.player.blockPosition();
		if (manager.isOccupied(pos)) {
			com.wwaypoints.client.compat.ClientMessageCompat.overlay(client, net.minecraft.network.chat.Component.literal("wWaypoints: Block is already occupied by a waypoint."));
			return false;
		}
		Waypoint created = manager.createWaypoint(pos, "AutoPick Test", HopliteAutoPickService.WAYPOINT_COLOR, HopliteAutoPickService.waypointIconId(), false, Waypoint.Type.NORMAL);
		created.setAutoPickWaypoint(true);
		applyAppearance(created, context.config().hopliteAutoPickAppearance);
		created.setDeleteOnArrivalOverride(false);
		syncFolder(manager, true);
		context.saveWaypoints();
		return true;
	}

	public void handleAutoPickUse(net.minecraft.world.entity.player.Player player, net.minecraft.world.phys.BlockHitResult hit) {
		HopliteAutoPickService.handleUse(player, hit, context.waypointManager(), context.config(), () -> {
			syncFolder(context.waypointManager(), true);
			context.saveWaypoints();
		});
	}

	public boolean isAutoPickWaypoint(Waypoint waypoint) {
		return HopliteAutoPickService.isWaypoint(waypoint);
	}

	public float autoPickArrivalAlphaMultiplier(Waypoint waypoint) {
		return HopliteAutoPickService.arrivalAlphaMul(waypoint);
	}

	private boolean isHopliteWaypoint(Waypoint waypoint) {
		return waypoint != null && (waypoint.isAutoSupplyDrop() || waypoint.isAutoPickWaypoint() || isAutoPickWaypoint(waypoint));
	}

	private double fadeEndBlocks(Waypoint waypoint, ModConfig config) {
		if (waypoint == null) {
			return 0.0;
		}
		if (waypoint.hasLabelFadeRangeOverride()) {
			float value = waypoint.getLabelFadeEndBlocksOverride();
			return Double.isFinite(value) ? Math.max(0.0, value) : 0.0;
		}
		if (waypoint.isAutoSupplyDrop()) {
			return appearanceFadeEnd(config != null ? config.hopliteSupplyDropAppearance : null, WaypointFadeDefaults.HOPLITE_SUPPLY_LABEL_FADE_END_BLOCKS);
		}
		if (context.isDeathWaypoint(waypoint)) {
			return appearanceFadeEnd(config != null ? config.deathWaypointAppearance : null, WaypointFadeDefaults.DEATH_LABEL_FADE_END_BLOCKS);
		}
		if (isAutoPickWaypoint(waypoint)) {
			return appearanceFadeEnd(config != null ? config.hopliteAutoPickAppearance : null, WaypointFadeDefaults.HOPLITE_AUTO_PICK_LABEL_FADE_END_BLOCKS);
		}
		return 0.0;
	}

	private static double appearanceFadeEnd(ModConfig.HopliteAppearance appearance, double fallback) {
		Float value = appearance != null ? appearance.labelFadeEndBlocks : null;
		return value != null && Float.isFinite(value) ? Math.max(0.0, value) : fallback;
	}

	private void applyAppearance(Waypoint waypoint, ModConfig.HopliteAppearance appearance) {
		HopliteWaypointStyle.apply(waypoint, appearance, isAutoPickWaypoint(waypoint));
	}
}
