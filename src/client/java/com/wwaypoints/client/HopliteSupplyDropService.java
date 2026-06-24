package com.wwaypoints.client;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

import java.util.List;
import java.util.function.ToDoubleFunction;

public final class HopliteSupplyDropService {
	private static final int SUPPLY_DROP_Y = 64;
	private static final int SUPPLY_COLOR = 0xFFAA00;

	private HopliteSupplyDropService() {
	}

	public static void maybeCreate(int x, int z, WaypointManager manager, ModConfig config, String defaultIconId, Runnable saveWithHopliteSync) {
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.level == null) {
			return;
		}
		if (manager == null || config == null || !config.hopliteEnabled || !config.hopliteAutoSupplyDropWaypoints) {
			return;
		}
		BlockPos pos = new BlockPos(x, SUPPLY_DROP_Y, z);
		if (manager.isOccupied(pos)) {
			return;
		}
		Waypoint created = manager.createWaypoint(pos, displayName(config, nextNumber(manager)), SUPPLY_COLOR, defaultIconId, false, Waypoint.Type.NORMAL);
		created.setAutoSupplyDrop(true);
		created.setDeleteOnArrivalOverride(deleteOnArrivalDefault(config));
		HopliteWaypointStyle.apply(created, config.hopliteSupplyDropAppearance, false);
		if (saveWithHopliteSync != null) {
			saveWithHopliteSync.run();
		}
		playCreateSound(mc);
	}

	public static int nextNumber(WaypointManager manager) {
		if (manager == null || manager.getInternal() == null) {
			return 1;
		}
		int count = 0;
		for (Waypoint waypoint : manager.getInternal()) {
			if (waypoint != null && waypoint.getType() == Waypoint.Type.NORMAL && waypoint.isAutoSupplyDrop()) {
				count++;
			}
		}
		return Math.max(1, count + 1);
	}

	public static String displayName(ModConfig config, int number) {
		ModConfig.HopliteAppearance appearance = config != null ? config.hopliteSupplyDropAppearance : null;
		String template = appearance != null ? appearance.waypointName : null;
		if (template == null || template.isBlank()) {
			template = "Supply Drop <#>";
		}
		return template.replace("<#>", Integer.toString(Math.max(1, number)));
	}

	public static boolean deleteOnArrivalDefault(ModConfig config) {
		return config == null || config.hopliteSupplyDropDeleteOnArrivalDefault == null || config.hopliteSupplyDropDeleteOnArrivalDefault;
	}

	public static void tickArrivalCleanup(Minecraft client, WaypointManager manager, ModConfig config, Runnable saveWaypoints, ToDoubleFunction<Waypoint> arrivalDistanceBlocks) {
		if (client == null || client.player == null) {
			return;
		}
		if (manager == null || config == null || !config.hopliteEnabled || !config.hopliteAutoSupplyDropWaypoints) {
			return;
		}
		List<Waypoint> internal = manager.getInternal();
		if (internal == null || internal.isEmpty()) {
			return;
		}
		boolean changed = false;
		double px = client.player.getX();
		double pz = client.player.getZ();
		for (int i = internal.size() - 1; i >= 0; i--) {
			Waypoint waypoint = internal.get(i);
			if (waypoint == null || !waypoint.isAutoSupplyDrop() || waypoint.getType() != Waypoint.Type.NORMAL) {
				continue;
			}
			if (waypoint.hasDeleteOnArrivalOverride()) {
				if (!waypoint.isDeleteOnArrival()) {
					continue;
				}
			} else if (!deleteOnArrivalDefault(config)) {
				continue;
			}
			double wx = waypoint.getX() + 0.5;
			double wz = waypoint.getZ() + 0.5;
			double dx = wx - px;
			double dz = wz - pz;
			double distSq = dx * dx + dz * dz;
			double end = arrivalDistanceBlocks.applyAsDouble(waypoint);
			double endSq = end * end;
			if (distSq <= endSq) {
				manager.removeWaypoint(waypoint);
				changed = true;
			}
		}
		if (changed && saveWaypoints != null) {
			saveWaypoints.run();
		}
	}

	private static void playCreateSound(Minecraft mc) {
		if (mc == null || mc.player == null) {
			return;
		}
		try {
			var refOpt = BuiltInRegistries.SOUND_EVENT.get(Identifier.fromNamespaceAndPath("minecraft", "block.note_block.pling"));
			if (refOpt != null && refOpt.isPresent()) {
				SoundEvent sound = refOpt.get().value();
				if (sound != null) mc.player.playSound(sound, 0.9f, 1.3f);
			}
		} catch (Throwable ignored) {
		}
	}
}
