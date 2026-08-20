package com.wwaypoints.client;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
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
		Waypoint created = manager.createWaypoint(pos, displayName(config, nextNumber(manager, config)), SUPPLY_COLOR, defaultIconId, false, Waypoint.Type.NORMAL);
		created.setAutoSupplyDrop(true);
		created.setDeleteOnArrivalOverride(deleteOnArrivalDefault(config));
		HopliteWaypointStyle.apply(created, config.hopliteSupplyDropAppearance, false);
		if (saveWithHopliteSync != null) {
			saveWithHopliteSync.run();
		}
		playCreateSound(mc);
	}

	public static int nextNumber(WaypointManager manager, ModConfig config) {
		if (manager == null || manager.getInternal() == null) {
			return 1;
		}
		int count = 0;
		int maxNumber = 0;
		for (Waypoint waypoint : manager.getInternal()) {
			if (waypoint != null && waypoint.getType() == Waypoint.Type.NORMAL && waypoint.isAutoSupplyDrop()) {
				count++;
				maxNumber = Math.max(maxNumber, numberFromName(config, waypoint.getName()));
			}
		}
		return Math.max(1, Math.max(count, maxNumber) + 1);
	}

	private static int numberFromName(ModConfig config, String name) {
		if (name == null || name.isBlank()) {
			return 0;
		}
		int templated = numberFromTemplate(name, config != null && config.hopliteSupplyDropAppearance != null ? config.hopliteSupplyDropAppearance.waypointName : null);
		if (templated > 0) {
			return templated;
		}
		int fallback = numberFromTemplate(name, "Supply Drop <#>");
		if (fallback > 0) {
			return fallback;
		}
		Matcher trailing = Pattern.compile("(\\d+)\\s*$").matcher(name);
		if (!trailing.find()) {
			return 0;
		}
		try {
			return Math.max(0, Integer.parseInt(trailing.group(1)));
		} catch (NumberFormatException ignored) {
			return 0;
		}
	}

	private static int numberFromTemplate(String name, String template) {
		if (name == null || template == null || template.isBlank() || !template.contains("<#>")) {
			return 0;
		}
		String[] parts = template.split(Pattern.quote("<#>"), -1);
		StringBuilder regex = new StringBuilder("^");
		for (int i = 0; i < parts.length; i++) {
			regex.append(Pattern.quote(parts[i]));
			if (i < parts.length - 1) {
				regex.append("(\\d+)");
			}
		}
		regex.append("$");
		Matcher matcher = Pattern.compile(regex.toString()).matcher(name);
		if (!matcher.matches()) {
			return 0;
		}
		try {
			return Math.max(0, Integer.parseInt(matcher.group(1)));
		} catch (NumberFormatException ignored) {
			return 0;
		}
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
			//? if >=1.21.2 {
			/*var refOpt = BuiltInRegistries.SOUND_EVENT.get(ResourceLocation.fromNamespaceAndPath("minecraft", "block.note_block.pling"));
			if (refOpt != null && refOpt.isPresent()) {
				SoundEvent sound = refOpt.get().value();
				if (sound != null) mc.player.playSound(sound, 0.9f, 1.3f);
			}
			*///?} else {
			SoundEvent sound = BuiltInRegistries.SOUND_EVENT.get(com.wwaypoints.client.compat.CompatId.of("minecraft", "block.note_block.pling"));
			if (sound != null) mc.player.playSound(sound, 0.9f, 1.3f);
			//?}
		} catch (Throwable ignored) {
		}
	}
}
