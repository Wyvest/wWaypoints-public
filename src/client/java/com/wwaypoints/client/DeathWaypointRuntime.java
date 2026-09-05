package com.wwaypoints.client;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;

import java.util.List;
import java.util.Optional;

public final class DeathWaypointRuntime {
	public interface Context {
		WaypointManager activeManager();
		ModConfig config();
		String currentWorldId();
		String activeDimensionId();
		String resolveDimensionId(Minecraft client);
		String canonicalizeDimensionId(String raw);
		boolean syncDeathsFolder(WaypointManager manager, boolean enabled);
		void saveWaypoints();
		void saveConfig();
	}

	private final Context context;
	private boolean lastPlayerDead;
	private boolean lastDeathScreenOpen;
	private BlockPos lastAlivePos;
	private GlobalPos lastRecordedDeathLocation;
	private boolean pendingDeathWaypoint;
	private long pendingDeathAtMs;
	private BlockPos pendingDeathFallbackPos;
	private String pendingDeathFallbackDimensionId;
	private boolean pendingDeathCreatedFromFallback;

	public DeathWaypointRuntime(Context context) {
		this.context = context;
	}

	public void reset() {
		lastPlayerDead = false;
		lastDeathScreenOpen = false;
		lastAlivePos = null;
		lastRecordedDeathLocation = null;
		pendingDeathWaypoint = false;
		pendingDeathAtMs = 0L;
		pendingDeathFallbackPos = null;
		pendingDeathFallbackDimensionId = null;
		pendingDeathCreatedFromFallback = false;
	}

	public void tickCleanup(Minecraft client) {
		if (client == null || client.player == null) {
			return;
		}
		ModConfig config = context.config();
		if (config == null || !config.deathWaypoints) {
			return;
		}
		WaypointManager manager = context.activeManager();
		if (manager.getInternal().isEmpty()) {
			return;
		}
		boolean changed = false;
		changed |= DeathWaypointService.trimToLimit(manager, DeathWaypointService.limit(config));
		double px = client.player.getX();
		double py = client.player.getY();
		double pz = client.player.getZ();
		List<Waypoint> internal = manager.getInternal();
		for (int i = internal.size() - 1; i >= 0; i--) {
			Waypoint waypoint = internal.get(i);
			if (!DeathWaypointService.isDeathWaypointLike(waypoint)) {
				continue;
			}
			boolean deleteOnArrival = waypoint.hasDeleteOnArrivalOverride()
				? waypoint.isDeleteOnArrival()
				: DeathWaypointService.deleteOnArrivalDefault(config);
			if (!deleteOnArrival) {
				continue;
			}
			double wx = waypoint.getX() + 0.5;
			double wy = waypoint.getY() + 0.5;
			double wz = waypoint.getZ() + 0.5;
			double dx = wx - px;
			double dy = wy - py;
			double dz = wz - pz;
			double distSq = dx * dx + dy * dy + dz * dz;
			double end = deleteOnArrivalDistanceBlocks(waypoint, config);
			double endSq = end * end;
			if (distSq <= endSq) {
				manager.removeWaypoint(waypoint);
				changed = true;
			}
		}
		changed |= context.syncDeathsFolder(manager, true);
		if (changed) {
			context.saveWaypoints();
		}
	}

	public void enforceLimitNow() {
		ModConfig config = context.config();
		if (config == null || context.currentWorldId() == null) {
			return;
		}
		WaypointManager manager = context.activeManager();
		if (manager.getInternal().isEmpty()) {
			return;
		}
		boolean changed = DeathWaypointService.trimToLimit(manager, DeathWaypointService.limit(config));
		changed |= context.syncDeathsFolder(manager, config.deathWaypoints);
		if (changed) {
			context.saveWaypoints();
		}
	}

	public void syncHiddenStateAfterToggle(boolean enabled) {
		ModConfig config = context.config();
		String currentWorldId = context.currentWorldId();
		if (config == null || currentWorldId == null || currentWorldId.isBlank()) {
			return;
		}
		if (config.deathWaypointsAutoHiddenIds == null) {
			config.deathWaypointsAutoHiddenIds = new java.util.ArrayList<>();
		}

		WaypointStorage.DimensionKey activeKey = WaypointStorage.DimensionKey.fromId(context.activeDimensionId());
		java.util.LinkedHashSet<String> autoHidden = new java.util.LinkedHashSet<>(config.deathWaypointsAutoHiddenIds);
		boolean configChanged = false;

		WaypointManager activeManager = context.activeManager();
		boolean activeChanged = DeathWaypointService.updateVisibility(activeManager, enabled, autoHidden);
		activeChanged |= context.syncDeathsFolder(activeManager, enabled);
		if (activeChanged) {
			context.saveWaypoints();
		}

		for (WaypointStorage.DimensionKey key : WaypointStorage.DimensionKey.values()) {
			if (key == null || key == activeKey) {
				continue;
			}
			if (!WaypointStorage.hasData(currentWorldId, key)) {
				continue;
			}
			WaypointStorage.LoadResult loaded = WaypointStorage.load(currentWorldId, key);
			WaypointManager manager = new WaypointManager();
			manager.replaceAll(loaded.waypoints(), loaded.clumpsById(), loaded.groupsById(), loaded.foldersById());
			boolean changed = DeathWaypointService.updateVisibility(manager, enabled, autoHidden);
			changed |= context.syncDeathsFolder(manager, enabled);
			if (!changed) {
				continue;
			}
			WaypointStorage.save(
				currentWorldId,
				key,
				manager.getInternal(),
				manager.getClumpsByIdInternal(),
				manager.getGroupsByIdInternal(),
				manager.getFoldersByIdInternal(),
				loaded.foldedGroupIds(),
				loaded.foldedFolderIds(),
				loaded.waypointMenuNavStack()
			);
		}

		if (!config.deathWaypointsAutoHiddenIds.equals(new java.util.ArrayList<>(autoHidden))) {
			config.deathWaypointsAutoHiddenIds.clear();
			config.deathWaypointsAutoHiddenIds.addAll(autoHidden);
			configChanged = true;
		}
		if (configChanged) {
			context.saveConfig();
		}
	}

	public void maybeCreateOnDeath(Minecraft client) {
		if (client == null || client.level == null) {
			reset();
			return;
		}
		ModConfig config = context.config();
		boolean enabled = config != null && config.deathWaypoints;

		boolean deadNow;
		net.minecraft.client.player.LocalPlayer player = client.player;
		if (player == null) {
			reset();
			return;
		}
		try {
			deadNow = player.getHealth() <= 0.0f || player.isDeadOrDying() || !player.isAlive();
		} catch (Throwable t) {
			deadNow = false;
		}

		GlobalPos deathLoc = null;
		try {
			Optional<GlobalPos> opt = (Optional<GlobalPos>) (Object) player.getLastDeathLocation();
			if (opt != null && opt.isPresent()) {
				deathLoc = opt.get();
			}
		} catch (Throwable ignored) {
		}

		if (!deadNow) {
			lastAlivePos = player.blockPosition();
		}

		boolean deathScreenNow = com.wwaypoints.client.compat.ClientScreenCompat.screen(client) instanceof net.minecraft.client.gui.screens.DeathScreen;
		boolean deathEvent = (enabled && !lastPlayerDead && deadNow) || (enabled && !lastDeathScreenOpen && deathScreenNow);
		long nowMs = System.currentTimeMillis();

		if (enabled && deathLoc != null && lastRecordedDeathLocation == null && !deadNow && !deathScreenNow && !lastPlayerDead && !lastDeathScreenOpen) {
			lastRecordedDeathLocation = deathLoc;
		}

		if (!enabled) {
			pendingDeathWaypoint = false;
			pendingDeathAtMs = 0L;
			pendingDeathFallbackPos = null;
			pendingDeathFallbackDimensionId = null;
			pendingDeathCreatedFromFallback = false;
		}

		if (enabled && deathEvent) {
			pendingDeathWaypoint = true;
			pendingDeathAtMs = nowMs;
			pendingDeathFallbackPos = lastAlivePos != null ? lastAlivePos : player.blockPosition();
			pendingDeathFallbackDimensionId = context.resolveDimensionId(client);
			pendingDeathCreatedFromFallback = false;
		}

		boolean deathLocChanged = enabled && deathLoc != null && !deathLoc.equals(lastRecordedDeathLocation);
		if (enabled && pendingDeathCreatedFromFallback && deathLocChanged) {
			lastRecordedDeathLocation = deathLoc;
			pendingDeathCreatedFromFallback = false;
			moveLatestTo(deathLoc);
		} else if (deathLocChanged && (deadNow || deathScreenNow || pendingDeathWaypoint)) {
			lastRecordedDeathLocation = deathLoc;
			pendingDeathWaypoint = false;
			pendingDeathAtMs = 0L;
			pendingDeathFallbackPos = null;
			pendingDeathFallbackDimensionId = null;
			pendingDeathCreatedFromFallback = false;
			createAt(deathLoc.pos(), deathLoc.dimension().identifier().toString());
		} else if (enabled && pendingDeathWaypoint && nowMs - pendingDeathAtMs >= 1500L) {
			BlockPos pos = pendingDeathFallbackPos != null ? pendingDeathFallbackPos : player.blockPosition();
			String dim = pendingDeathFallbackDimensionId != null ? pendingDeathFallbackDimensionId : context.resolveDimensionId(client);
			pendingDeathWaypoint = false;
			pendingDeathAtMs = 0L;
			pendingDeathFallbackPos = null;
			pendingDeathFallbackDimensionId = null;
			pendingDeathCreatedFromFallback = true;
			createAt(pos, dim);
		}

		lastPlayerDead = deadNow;
		lastDeathScreenOpen = deathScreenNow;
	}

	private void moveLatestTo(GlobalPos deathLoc) {
		String currentWorldId = context.currentWorldId();
		if (deathLoc == null || deathLoc.pos() == null || currentWorldId == null) {
			return;
		}
		String dimId = context.canonicalizeDimensionId(deathLoc.dimension().identifier().toString());
		BlockPos targetPos = deathLoc.pos();

		if (dimId != null && dimId.equals(context.activeDimensionId())) {
			WaypointManager manager = context.activeManager();
			Waypoint latest = findLatestDeath(manager);
			if (latest == null) {
				return;
			}
			if (!targetPos.equals(latest.getPosition()) && manager.isOccupied(targetPos)) {
				return;
			}
			latest.setPosition(targetPos);
			DeathWaypointService.applyStyle(latest, DeathWaypointService.displayName(context.config(), "Latest", 1), context.config());
			context.syncDeathsFolder(manager, true);
			context.saveWaypoints();
			return;
		}

		WaypointStorage.LoadResult loaded = WaypointStorage.loadByDimensionId(currentWorldId, dimId);
		WaypointManager manager = new WaypointManager();
		manager.replaceAll(loaded.waypoints(), loaded.clumpsById(), loaded.groupsById(), loaded.foldersById());
		Waypoint latest = findLatestDeath(manager);
		if (latest == null) {
			return;
		}
		if (!targetPos.equals(latest.getPosition()) && manager.isOccupied(targetPos)) {
			return;
		}
		latest.setPosition(targetPos);
		DeathWaypointService.applyStyle(latest, DeathWaypointService.displayName(context.config(), "Latest", 1), context.config());
		context.syncDeathsFolder(manager, true);
		saveLoadedDimension(currentWorldId, dimId, manager, loaded);
	}

	private void createAt(BlockPos pos, String dimensionIdRaw) {
		String currentWorldId = context.currentWorldId();
		if (pos == null || currentWorldId == null) {
			return;
		}
		String dimId = dimensionIdRaw != null ? context.canonicalizeDimensionId(dimensionIdRaw) : context.activeDimensionId();

		if (dimId != null && dimId.equals(context.activeDimensionId())) {
			WaypointManager manager = context.activeManager();
			Waypoint target = resolveDeathTarget(manager, pos);
			if (target == null) {
				return;
			}

			DeathWaypointService.renameExistingToOld(manager, context.config());
			DeathWaypointService.applyStyle(target, DeathWaypointService.displayName(context.config(), "Latest", 1), context.config());
			DeathWaypointService.trimToLimit(manager, DeathWaypointService.limit(context.config()));
			context.syncDeathsFolder(manager, true);
			context.saveWaypoints();
			return;
		}

		WaypointStorage.LoadResult loaded = WaypointStorage.loadByDimensionId(currentWorldId, dimId);
		WaypointManager manager = new WaypointManager();
		manager.replaceAll(loaded.waypoints(), loaded.clumpsById(), loaded.groupsById(), loaded.foldersById());
		Waypoint target = resolveDeathTarget(manager, pos);
		if (target == null) {
			return;
		}

		DeathWaypointService.renameExistingToOld(manager, context.config());
		DeathWaypointService.applyStyle(target, DeathWaypointService.displayName(context.config(), "Latest", 1), context.config());
		DeathWaypointService.trimToLimit(manager, DeathWaypointService.limit(context.config()));
		context.syncDeathsFolder(manager, true);
		saveLoadedDimension(currentWorldId, dimId, manager, loaded);
	}

	private Waypoint resolveDeathTarget(WaypointManager manager, BlockPos pos) {
		Waypoint existing = manager.getWaypointAt(pos);
		if (existing == null) {
			if (manager.isOccupied(pos)) {
				return null;
			}
			return manager.createWaypoint(pos, DeathWaypointService.displayName(context.config(), "Latest", 1), DeathWaypointService.COLOR, "minecraft:grass_block", false, Waypoint.Type.NORMAL);
		}
		if (existing.getType() == Waypoint.Type.NORMAL && DeathWaypointService.isDeathWaypointLike(existing)) {
			return existing;
		}
		return null;
	}

	private Waypoint findLatestDeath(WaypointManager manager) {
		for (Waypoint waypoint : manager.getInternal()) {
			if (!DeathWaypointService.isDeathWaypointLike(waypoint)) continue;
			if (!DeathWaypointService.isLatestName(waypoint.getName(), context.config())) continue;
			return waypoint;
		}
		return null;
	}

	private double deleteOnArrivalDistanceBlocks(Waypoint waypoint, ModConfig config) {
		if (waypoint == null) {
			return 0.0;
		}
		if (waypoint.hasLabelFadeRangeOverride()) {
			float value = waypoint.getLabelFadeEndBlocksOverride();
			return Double.isFinite(value) ? Math.max(0.0, value) : 0.0;
		}
		ModConfig.HopliteAppearance appearance = config != null ? config.deathWaypointAppearance : null;
		Float value = appearance != null ? appearance.labelFadeEndBlocks : null;
		return value != null && Float.isFinite(value) ? Math.max(0.0, value) : WaypointFadeDefaults.DEATH_LABEL_FADE_END_BLOCKS;
	}

	private static void saveLoadedDimension(String currentWorldId, String dimId, WaypointManager manager, WaypointStorage.LoadResult loaded) {
		WaypointStorage.saveByDimensionId(
			currentWorldId,
			dimId,
			manager.getInternal(),
			manager.getClumpsByIdInternal(),
			manager.getGroupsByIdInternal(),
			manager.getFoldersByIdInternal(),
			loaded.foldedGroupIds(),
			loaded.foldedFolderIds(),
			loaded.waypointMenuNavStack()
		);
	}
}
