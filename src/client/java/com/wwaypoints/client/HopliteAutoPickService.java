package com.wwaypoints.client;

import com.wwaypoints.client.compat.NbtCompat;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
//? if >=1.20.5
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.HitResult;

import java.util.List;
import java.util.function.ToDoubleFunction;

public final class HopliteAutoPickService {
	private static final boolean INCLUDES_START = true;
	private static final long UPDATE_WINDOW_MS = 250L;
	public static final int WAYPOINT_COLOR = 0x8B5A2B;
	private static final String CIVID = "trapper_pickaxe";
	private static final String NAME_PREFIX = "AutoPick x";
	private static final String WAYPOINT_ICON_ID = WaypointIcons.AUTOPICK_ICON_ID;
	private static final String WAYPOINT_ICON_ID_LEGACY = "minecraft:wooden_pickaxe";
	private static final int BLOCKS_MIN = 1;
	private static final int BLOCKS_MAX = 64;
	private static final int CLOSE_CONFIRM_TICKS = 6;
	private static final long CLOSE_FADE_MS = 220L;

	private static String lastWaypointId;
	private static long lastCreatedAtMs;
	private static final java.util.HashMap<String, ArrivalState> ARRIVAL_BY_ID = new java.util.HashMap<>();

	private HopliteAutoPickService() {
	}

	public static void tickArrivalCleanup(Minecraft client, WaypointManager manager, ModConfig config, Runnable saveWaypoints, ToDoubleFunction<Waypoint> arrivalDistanceBlocks) {
		if (client == null || client.player == null || client.level == null) {
			ARRIVAL_BY_ID.clear();
			return;
		}
		if (config == null || !config.hopliteEnabled || !config.hopliteAutoPickCreatesWaypoint) {
			ARRIVAL_BY_ID.clear();
			return;
		}
		List<Waypoint> internal = manager != null ? manager.getInternal() : null;
		if (internal == null || internal.isEmpty()) {
			ARRIVAL_BY_ID.clear();
			return;
		}

		long gameTick = client.level.getGameTime();
		long nowMs = System.currentTimeMillis();
		double px = client.player.getX();
		double py = client.player.getY();
		double pz = client.player.getZ();

		boolean changed = false;
		for (int i = internal.size() - 1; i >= 0; i--) {
			Waypoint waypoint = internal.get(i);
			if (!isWaypoint(waypoint)) {
				continue;
			}
			String id = waypoint.getId();
			boolean deleteOnArrival = waypoint.hasDeleteOnArrivalOverride()
				? waypoint.isDeleteOnArrival()
				: deleteOnArrivalDefault(config);
			if (!deleteOnArrival) {
				ARRIVAL_BY_ID.remove(id);
				continue;
			}
			ArrivalState state = ARRIVAL_BY_ID.get(id);
			if (state == null) {
				state = new ArrivalState();
				ARRIVAL_BY_ID.put(id, state);
			}
			state.lastSeenGameTick = gameTick;

			double wx = waypoint.getX() + 0.5;
			double wy = waypoint.getY() + 0.5;
			double wz = waypoint.getZ() + 0.5;
			double dx = wx - px;
			double dy = wy - py;
			double dz = wz - pz;
			double distSq = dx * dx + dy * dy + dz * dz;

			double closeDist = arrivalDistanceBlocks.applyAsDouble(waypoint);
			double closeDistSq = closeDist * closeDist;
			double hystDistSq = (closeDist * 1.2) * (closeDist * 1.2);

			if (distSq <= closeDistSq) {
				if (state.insideTicks == 0) {
					state.fadeStartAtMs = nowMs;
				}
				if (state.insideTicks < CLOSE_CONFIRM_TICKS + 8) {
					state.insideTicks++;
				}
				if (state.insideTicks >= CLOSE_CONFIRM_TICKS) {
					manager.removeWaypoint(waypoint);
					ARRIVAL_BY_ID.remove(id);
					changed = true;
				}
				continue;
			}

			if (distSq <= hystDistSq && state.insideTicks > 0) {
				state.insideTicks = Math.max(0, state.insideTicks - 1);
				if (state.insideTicks == 0) {
					state.fadeStartAtMs = 0L;
				}
				continue;
			}

			state.insideTicks = 0;
			state.fadeStartAtMs = 0L;
		}

		for (java.util.Iterator<java.util.Map.Entry<String, ArrivalState>> it = ARRIVAL_BY_ID.entrySet().iterator(); it.hasNext(); ) {
			java.util.Map.Entry<String, ArrivalState> entry = it.next();
			ArrivalState state = entry.getValue();
			if (state == null || state.lastSeenGameTick != gameTick) {
				it.remove();
			}
		}

		if (changed && saveWaypoints != null) {
			saveWaypoints.run();
		}
	}

	public static void handleUse(net.minecraft.world.entity.player.Player player, net.minecraft.world.phys.BlockHitResult providedHit, WaypointManager manager, ModConfig config, Runnable saveWithHopliteSync) {
		if (player == null || manager == null) {
			return;
		}
		if (config == null || !config.hopliteEnabled || !config.hopliteAutoPickCreatesWaypoint) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.level == null) {
			return;
		}

		ItemStack stack = findStack(player);
		if (stack == null || stack.isEmpty()) {
			return;
		}

		net.minecraft.world.phys.HitResult hitResult = mc.hitResult;
		net.minecraft.world.phys.BlockHitResult hit = (hitResult instanceof net.minecraft.world.phys.BlockHitResult blockHit) ? blockHit : providedHit;
		if (hit == null || hit.getType() != HitResult.Type.BLOCK) {
			return;
		}

		int blocks = readBlocks(stack);
		if (blocks <= 0) {
			return;
		}
		BlockPos start = hit.getBlockPos();
		net.minecraft.core.Direction side = hit.getDirection().getOpposite();
		int dist = INCLUDES_START ? Math.max(0, blocks - 1) : blocks;
		BlockPos end = start.relative(side, dist);

		String name = NAME_PREFIX + blocks;
		long now = System.currentTimeMillis();
		String updateId = (now - lastCreatedAtMs) <= UPDATE_WINDOW_MS ? lastWaypointId : null;
		Waypoint existing = updateId != null ? manager.getById(updateId) : null;
		if (existing != null && existing.getType() == Waypoint.Type.NORMAL) {
			if (manager.hasNormalAt(end, existing.getId())) {
				return;
			}
			existing.setPosition(end);
			existing.setName(name);
			existing.setAutoPickWaypoint(true);
			if (!existing.hasDeleteOnArrivalOverride()) {
				existing.setDeleteOnArrivalOverride(deleteOnArrivalDefault(config));
			}
			HopliteWaypointStyle.apply(existing, config.hopliteAutoPickAppearance, true);
			if (saveWithHopliteSync != null) {
				saveWithHopliteSync.run();
			}
			lastCreatedAtMs = now;
			return;
		}

		if (manager.isOccupied(end)) {
			return;
		}
		Waypoint created = manager.createWaypoint(end, name, WAYPOINT_COLOR, WAYPOINT_ICON_ID, false, Waypoint.Type.NORMAL);
		created.setAutoPickWaypoint(true);
		created.setDeleteOnArrivalOverride(deleteOnArrivalDefault(config));
		HopliteWaypointStyle.apply(created, config.hopliteAutoPickAppearance, true);
		if (saveWithHopliteSync != null) {
			saveWithHopliteSync.run();
		}
		lastWaypointId = created.getId();
		lastCreatedAtMs = now;
	}

	public static boolean isWaypoint(Waypoint waypoint) {
		if (waypoint == null || waypoint.getType() != Waypoint.Type.NORMAL) {
			return false;
		}
		if (waypoint.isAutoPickWaypoint()) {
			return true;
		}
		String name = waypoint.getName();
		if (name == null || !name.startsWith(NAME_PREFIX)) {
			return false;
		}
		if ((waypoint.getColor() & 0xFFFFFF) != WAYPOINT_COLOR) {
			return false;
		}
		String iconId = waypoint.getIconId();
		return iconId != null && (iconId.equals(WAYPOINT_ICON_ID) || iconId.equals(WAYPOINT_ICON_ID_LEGACY));
	}

	public static float arrivalAlphaMul(Waypoint waypoint) {
		if (!isWaypoint(waypoint)) {
			return 1.0f;
		}
		ArrivalState state = ARRIVAL_BY_ID.get(waypoint.getId());
		if (state == null || state.fadeStartAtMs <= 0L) {
			return 1.0f;
		}
		long elapsedMs = System.currentTimeMillis() - state.fadeStartAtMs;
		if (elapsedMs <= 0L) {
			return 1.0f;
		}
		float t = 1.0f - (elapsedMs / (float) Math.max(1L, CLOSE_FADE_MS));
		return Mth.clamp(t, 0.0f, 1.0f);
	}

	public static boolean deleteOnArrivalDefault(ModConfig config) {
		return config == null || config.hopliteAutoPickDeleteOnArrivalDefault == null || config.hopliteAutoPickDeleteOnArrivalDefault;
	}

	public static String waypointIconId() {
		return WAYPOINT_ICON_ID;
	}

	public static ItemStack findStack(net.minecraft.world.entity.player.Player player) {
		if (player == null) return ItemStack.EMPTY;
		ItemStack main = player.getMainHandItem();
		if (isStack(main)) {
			return main;
		}
		ItemStack off = player.getOffhandItem();
		if (isStack(off)) {
			return off;
		}
		return ItemStack.EMPTY;
	}

	public static boolean isStack(ItemStack stack) {
		if (stack == null || stack.isEmpty()) {
			return false;
		}
		try {
			//? if >=1.20.5 {
			var customData = stack.getComponents().get(DataComponents.CUSTOM_DATA);
			if (customData == null || customData.isEmpty()) {
				return false;
			}
			CompoundTag tag = customData.copyTag();
			//?} else {
			/*CompoundTag tag = stack.getTag();
			*///?}
			if (tag == null || tag.isEmpty()) {
				return false;
			}
			CompoundTag publicBukkitValues = NbtCompat.compoundOrEmpty(tag, "PublicBukkitValues");
			if (publicBukkitValues.isEmpty()) {
				return false;
			}
			String civid = NbtCompat.stringOr(publicBukkitValues, "hoplite:civid", "");
			return CIVID.equals(civid);
		} catch (Throwable ignored) {
			return false;
		}
	}

	public static int readBlocks(ItemStack stack) {
		try {
			//? if >=1.20.5 {
			var customData = stack.getComponents().get(DataComponents.CUSTOM_DATA);
			if (customData == null || customData.isEmpty()) return 0;
			CompoundTag tag = customData.copyTag();
			//?} else {
			/*CompoundTag tag = stack.getTag();
			*///?}
			if (tag == null || tag.isEmpty()) return 0;
			CompoundTag publicBukkitValues = NbtCompat.compoundOrEmpty(tag, "PublicBukkitValues");
			if (publicBukkitValues.isEmpty()) return 0;
			String key = "hoplite:trapper_pickaxe_blocks";
			int value = NbtCompat.intOr(publicBukkitValues, key, 0);
			if (value <= 0) {
				String text = NbtCompat.stringOr(publicBukkitValues, key, "");
				value = text != null && !text.isBlank() ? Integer.parseInt(text.trim()) : 0;
			}
			if (value < BLOCKS_MIN) value = BLOCKS_MIN;
			if (value > BLOCKS_MAX) value = BLOCKS_MAX;
			return value;
		} catch (Throwable ignored) {
			return 0;
		}
	}

	private static final class ArrivalState {
		int insideTicks;
		long fadeStartAtMs;
		long lastSeenGameTick;
	}
}
