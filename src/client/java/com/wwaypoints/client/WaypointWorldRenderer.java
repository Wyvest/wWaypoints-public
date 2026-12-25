package com.wwaypoints.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
//? if >=1.21
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
//? if <1.21
//import com.mojang.blaze3d.vertex.BufferBuilder;
import net.minecraft.client.Minecraft;
//? if <26.2
import net.minecraft.client.renderer.MultiBufferSource;
//? if >=26.2
//import net.minecraft.client.renderer.SubmitNodeCollector;
//? if >=1.21.10
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.HalfTransparentBlock;
import net.minecraft.world.level.block.SlimeBlock;
import net.minecraft.world.level.block.StainedGlassBlock;
import net.minecraft.world.level.block.StainedGlassPaneBlock;
//? if >=1.20.3
import net.minecraft.world.level.block.TransparentBlock;
//? if >=1.20.3
import net.minecraft.world.level.block.WaterloggedTransparentBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.BlockPos;
//? if >=1.21.10 && fabric {
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
//?}
//? if fabric && <1.21.9
//import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import com.wwaypoints.WaypointsClient;

import it.unimi.dsi.fastutil.objects.Object2DoubleOpenHashMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Supplier;

public final class WaypointWorldRenderer {
	/**
	 * Waypoints are effectively "infinite range" (no user slider), but we keep a very large hard cap
	 * to avoid pathological per-frame work when a world has many waypoints spread across huge distances.
	 */
	private static final double WAYPOINT_RENDER_DISTANCE_HARD_CAP = 16384.0;
	private static final double HIDE_FADE_RANGE_BLOCKS = 8.0;
	// Hoplite supply drops fade fully by 10 blocks, then get auto-removed by the client tick.
	private static final double HOPLITE_SUPPLY_FADE_START_BLOCKS = 15.0;
	private static final double HOPLITE_SUPPLY_FADE_END_BLOCKS = 10.0;
	// Death waypoints fade fully by 5 blocks (3D), then get auto-removed by the client tick.
	private static final double DEATH_WAYPOINT_FADE_START_BLOCKS = 7.5;
	private static final double DEATH_WAYPOINT_FADE_END_BLOCKS = 5.0;
	private static final double OUTLINE_EXPAND = 0.002;
	//? if >=1.21 {
	private static final ByteBufferBuilder IMMEDIATE_BUILDER = new ByteBufferBuilder(256 * 1024);
	//?} else {
	/*private static final BufferBuilder IMMEDIATE_BUILDER = new BufferBuilder(256 * 1024);
	*///?}
	private static volatile WaypointManager REGISTERED_MANAGER;
	private static volatile Supplier<ModConfig> REGISTERED_CONFIG_SUPPLIER;
	private static final Object2DoubleOpenHashMap<String> TMP_GROUP_MIN_DIST_SQ = new Object2DoubleOpenHashMap<>();
	private static final double[] TMP_CLUMP_AVG = new double[3];

	private WaypointWorldRenderer() {
	}

	public static void register(WaypointManager waypointManager, Supplier<ModConfig> configSupplier) {
		REGISTERED_MANAGER = waypointManager;
		REGISTERED_CONFIG_SUPPLIER = configSupplier;
	}

	// The legacy late hook has no shared buffer; preserve its camera-transformed matrices.
	//? if fabric && <1.21.9 {
	/*public static void renderLegacyFabric(WorldRenderContext context) {
		WaypointManager manager = WaypointsClient.getRenderWaypointManager();
		Supplier<ModConfig> supplier = REGISTERED_CONFIG_SUPPLIER;
		if (context == null || manager == null || supplier == null) {
			return;
		}
		PoseStack matrices = context.matrixStack();
		if (matrices == null) {
			return;
		}
		IMMEDIATE_BUILDER.clear();
		MultiBufferSource consumers = MultiBufferSource.immediate(IMMEDIATE_BUILDER);
		renderDefault(matrices, consumers, true, null, manager, supplier, BlockRenderPass.ALL);
	}
	*///?}

	//? if (neoforge || forge) && <26.2 {
	/*public static void renderNative(PoseStack matrices) {
		WaypointManager manager = WaypointsClient.getRenderWaypointManager();
		Supplier<ModConfig> supplier = REGISTERED_CONFIG_SUPPLIER;
		if (matrices == null || manager == null || supplier == null) {
			return;
		}
		IMMEDIATE_BUILDER.clear();
		MultiBufferSource consumers = MultiBufferSource.immediate(IMMEDIATE_BUILDER);
		renderDefault(matrices, consumers, true, null, manager, supplier, BlockRenderPass.ALL);
	}
	*///?}

	//? if (neoforge || forge) && >=26.2 {
	/*public static void renderNative(PoseStack matrices, SubmitNodeCollector submit) {
		WaypointManager manager = WaypointsClient.getRenderWaypointManager();
		Supplier<ModConfig> supplier = REGISTERED_CONFIG_SUPPLIER;
		if (matrices == null || submit == null || manager == null || supplier == null) {
			return;
		}
		MultiBufferSource.BufferSource consumers = new MultiBufferSource.BufferSource(submit);
		renderDefault(matrices, consumers, true, submit, manager, supplier, BlockRenderPass.ALL);
		consumers.flushAll();
	}
	*///?}

	//? if >=1.21.10 && fabric {
	/**
	 * Render during the world render pass. Called from {@link net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents}.
	 */
	public static void renderAfterEntities(WorldRenderContext context) {
		WaypointManager manager = WaypointsClient.getRenderWaypointManager();
		Supplier<ModConfig> supplier = REGISTERED_CONFIG_SUPPLIER;
		if (context == null || manager == null || supplier == null) {
			return;
		}
		PoseStack matrices = context.matrices();
		if (matrices == null) {
			return;
		}

		//? if >=26.2 {
		/*SubmitNodeCollector queue = context.commandQueue();
		MultiBufferSource.BufferSource consumers = new MultiBufferSource.BufferSource(queue);
		render(matrices, consumers, true, queue, manager, supplier, BlockRenderPass.ALL, true, true, null);
		consumers.flushAll();
		*///?} else {
		MultiBufferSource consumers = context.consumers();
		boolean needsEndBatch = false;
		if (consumers == null) {
			IMMEDIATE_BUILDER.clear();
			consumers = MultiBufferSource.immediate(IMMEDIATE_BUILDER);
			needsEndBatch = true;
		}

		//? if >=1.21.10 {
		Object queue = context.commandQueue();
		OrderedSubmitNodeCollector submit = (queue instanceof OrderedSubmitNodeCollector o) ? o : null;
		//?} else
		//OrderedSubmitNodeCollector submit = null;
		renderDefault(matrices, consumers, needsEndBatch, submit, manager, supplier, BlockRenderPass.ALL);
		//?}

		ModConfig cfg = supplier.get();
		// Labels are rendered in screen-space HUD overlay now.
	}

	/**
	 * Render transparent-host waypoints after translucent terrain so the waypoint remains visible over its
	 * own transparent block.
	 */
	public static void renderEndMainTransparentImmediate(WorldRenderContext context) {
		boolean deferFills = WaypointPostCompositeFillRenderer.captureFrame();
		renderImmediate(context, BlockRenderPass.POST_TRANSLUCENT_FILL, !deferFills, true);
		renderImmediate(context, BlockRenderPass.TRANSPARENT_HOSTS, !deferFills, true);
	}

	private static void renderImmediate(WorldRenderContext context, BlockRenderPass pass) {
		renderImmediate(context, pass, true, true);
	}

	private static void renderImmediate(
		WorldRenderContext context,
		BlockRenderPass pass,
		boolean renderFills,
		boolean renderOutlines
	) {
		WaypointManager manager = WaypointsClient.getRenderWaypointManager();
		Supplier<ModConfig> supplier = REGISTERED_CONFIG_SUPPLIER;
		if (context == null || manager == null || supplier == null) {
			return;
		}
		PoseStack matrices = context.matrices();
		if (matrices == null) {
			return;
		}

		//? if >=26.2 {
		/*SubmitNodeCollector queue = context.commandQueue();
		MultiBufferSource.BufferSource consumers = new MultiBufferSource.BufferSource(queue);
		render(matrices, consumers, true, queue, manager, supplier, pass, renderFills, renderOutlines, null);
		consumers.flushAll();
		*///?} else {
		IMMEDIATE_BUILDER.clear();
		MultiBufferSource consumers = MultiBufferSource.immediate(IMMEDIATE_BUILDER);
		//? if >=1.21.10 {
		Object queue = context.commandQueue();
		OrderedSubmitNodeCollector submit = (queue instanceof OrderedSubmitNodeCollector o) ? o : null;
		//?} else
		//OrderedSubmitNodeCollector submit = null;
		render(matrices, consumers, true, submit, manager, supplier, pass, renderFills, renderOutlines, null);
		//?}

		ModConfig cfg = supplier.get();
		// Labels are rendered in screen-space HUD overlay now.
	}

	/**
	 * Fallback render entrypoint for phases where the shared BufferSource has already been ended by vanilla.
	 * This uses an immediate buffer and flushes it ourselves.
	 */
	public static void renderEndMainImmediate(WorldRenderContext context) {
		renderImmediate(context, BlockRenderPass.ALL);
	}
	//?}

	//? if =1.21.9 {
	/*public static void renderWorldPassImmediate() {
		WaypointManager manager = WaypointsClient.getRenderWaypointManager();
		Supplier<ModConfig> supplier = REGISTERED_CONFIG_SUPPLIER;
		if (manager == null || supplier == null) {
			return;
		}
		PoseStack matrices = new PoseStack();
		IMMEDIATE_BUILDER.clear();
		MultiBufferSource consumers = MultiBufferSource.immediate(IMMEDIATE_BUILDER);
		renderDefault(matrices, consumers, true, null, manager, supplier, BlockRenderPass.ALL);
	}
	*///?}

	/**
	 * Draws shader-pack-compatible fills after Iris has produced the final world color, but before
	 * Minecraft clears the main target's world-depth texture for HUD rendering.
	 */
	public static void renderAfterShaderComposite() {
		if (!ServerFeaturePolicy.allowsMod()) return;
		WaypointPostCompositeFillRenderer.renderCapturedFrame();
	}

	static void renderPostCompositeFills(PoseStack matrices, MultiBufferSource consumers, Vec3 cameraPos) {
		WaypointManager manager = WaypointsClient.getRenderWaypointManager();
		Supplier<ModConfig> supplier = REGISTERED_CONFIG_SUPPLIER;
		if (manager == null || supplier == null) {
			return;
		}
		render(
			matrices,
			consumers,
			true,
			null,
			manager,
			supplier,
			BlockRenderPass.POST_COMPOSITE_FILLS,
			true,
			false,
			cameraPos
		);
	}

	public static boolean shouldRenderVanillaBlockOutline() {
		if (!ServerFeaturePolicy.allowsMod()) return true;
		// Lunar's Block Outline mod positions its box from the vanilla outline; hiding it on a
		// waypoint block leaves Lunar drawing a stale, drifting box (WWP-BR119).
		if (com.wwaypoints.client.compat.LunarClientCompat.detected()) return true;
		Minecraft mc = Minecraft.getInstance();
		WaypointManager waypointManager = REGISTERED_MANAGER;
		if (mc == null || mc.hitResult == null || waypointManager == null) {
			return true;
		}
		if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
			return true;
		}
		BlockPos selectedPos = hit.getBlockPos();
		if (selectedPos == null) {
			return true;
		}
		WaypointMenuNavigation.State navState = WaypointsClient.getRenderWaypointMenuNavigation();
		for (Waypoint waypoint : waypointManager.getInternal()) {
			if (waypoint == null) {
				continue;
			}
			if (waypoint.getType() != Waypoint.Type.NORMAL && waypoint.getType() != Waypoint.Type.CLUMP) {
				continue;
			}
			if (waypoint.isDynamicY()) {
				continue;
			}
			if (!waypoint.getDisplayMode().includesBlock()) {
				continue;
			}
			if (waypointOccupiesBlock(waypointManager, waypoint, selectedPos)
				&& navState.allowsWaypoint(waypointManager, waypoint.getId())
				&& !waypointManager.isHiddenIncludingGroup(waypoint, navState)) {
				return false;
			}
		}
		return true;
	}

	private static void renderDefault(
		PoseStack matrices,
		MultiBufferSource consumers,
		boolean needsEndBatch,
		Object submit,
		WaypointManager waypointManager,
		Supplier<ModConfig> configSupplier,
		BlockRenderPass pass
	) {
		render(matrices, consumers, needsEndBatch, submit, waypointManager, configSupplier, pass, true, true, null);
	}

	private static void render(
		PoseStack matrices,
		MultiBufferSource consumers,
		boolean needsEndBatch,
		Object submit,
		WaypointManager waypointManager,
		Supplier<ModConfig> configSupplier,
		BlockRenderPass pass,
		boolean renderFills,
		boolean renderOutlines,
		Vec3 cameraPosOverride
	) {
			if (!ServerFeaturePolicy.allowsMod()) return;
			ModConfig cfg = configSupplier.get();
			if (cfg == null) {
				return;
			}
			int hideThreshold = WaypointsClient.currentHideWaypointThreshold();
			boolean hideActive = hideThreshold >= HideWaypointCycle.HIDE_ALL;
			double hideThresholdSq = (double) hideThreshold * (double) hideThreshold;
			if (hideActive && hideThreshold <= 0) {
				return;
			}

		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null) {
			return;
		}

		//? if >=1.21.6 {
		Vec3 cameraPos = cameraPosOverride != null ? cameraPosOverride : mc.gameRenderer.getMainCamera().position();
		//?} else {
		/*Vec3 cameraPos = cameraPosOverride != null ? cameraPosOverride : mc.gameRenderer.getMainCamera().getPosition();
		*///?}
		try (var ignored = cfg.useBlockModel ? BlockModelRenderPass.begin() : null) {
			matrices.pushPose();

			double playerX = mc.player.getX();
			double playerY = mc.player.getY();
			double playerZ = mc.player.getZ();
			int renderDistanceChunks = mc.options != null ? mc.options.renderDistance().get() : 0;
			double renderDistanceBlocks = Math.max(2.0, renderDistanceChunks * 16.0);
			double renderDistanceSq = renderDistanceBlocks * renderDistanceBlocks;
			WaypointMenuNavigation.State navState = WaypointsClient.getRenderWaypointMenuNavigation();
			boolean itemFocus = navState.activeType() == WaypointMenuNavigation.ScopeType.ITEM;
			resetGroupMinDistSq();
			if (!itemFocus) updateGroupMinDistSq(waypointManager, playerX, playerY, playerZ, navState);
			ArrayList<BlockRenderEntry> blockRenderEntries = new ArrayList<>();

			for (Waypoint waypoint : waypointManager.getInternal()) {
				if (waypoint.getType() != Waypoint.Type.NORMAL && waypoint.getType() != Waypoint.Type.CLUMP) {
					continue;
				}
				if (waypoint.isDynamicY() || !waypoint.getDisplayMode().includesBlock()) continue;
				double wx;
				double wy;
				double wz;
				if (waypoint.getType() == Waypoint.Type.CLUMP && waypointManager.clumpAverageInto(waypoint.getId(), TMP_CLUMP_AVG)) {
					wx = TMP_CLUMP_AVG[0] + 0.5;
					wy = TMP_CLUMP_AVG[1] + 1.0;
					wz = TMP_CLUMP_AVG[2] + 0.5;
				} else {
					wx = waypoint.getX() + 0.5;
					wy = waypoint.getY() + 1.0;
					wz = waypoint.getZ() + 0.5;
				}

				double dx = wx - playerX;
				double dy = wy - playerY;
				double dz = wz - playerZ;
				double distSq = dx * dx + dy * dy + dz * dz;
				// Cull block visuals to the game's render distance so outlines/fills don't show in fog/void.
				if (distSq > renderDistanceSq || distSq > WAYPOINT_RENDER_DISTANCE_HARD_CAP * WAYPOINT_RENDER_DISTANCE_HARD_CAP) {
					continue;
				}
				if (!navState.allowsWaypoint(waypointManager, waypoint.getId())) continue;
				if (waypointManager.isHiddenIncludingGroup(waypoint, navState)) continue;
				double dist = Math.sqrt(distSq);
				float hideFade = 1.0f;
				if (hideActive) {
					if (distSq > hideThresholdSq) {
						continue;
					}
					double d = dist;
					double fadeStart = Math.max(0.0, hideThreshold - HIDE_FADE_RANGE_BLOCKS);
					if (d > fadeStart) {
						hideFade = (float) ((hideThreshold - d) / Math.max(0.001, HIDE_FADE_RANGE_BLOCKS));
						hideFade = Mth.clamp(hideFade, 0.0f, 1.0f);
						if (hideFade <= 0.02f) {
							continue;
						}
					}
				}
				float groupFade = 1.0f;
				String groupId = waypointManager.getGroupIdForWaypoint(waypoint.getId());
				if (!itemFocus && groupId != null) {
					double cutoff = Math.max(0.0, cfg.groupCollapseDistance);
					Waypoint group = waypointManager.getById(groupId);
					if (group != null && group.getType() == Waypoint.Type.GROUP && group.hasGroupCollapseDistanceOverride()) {
						cutoff = Math.max(0.0, group.getGroupCollapseDistanceOverride());
					}
					double groupCollapseDistSq = cutoff * cutoff;
					double minSq = groupMinDistSq(groupId);
					if (minSq != Double.POSITIVE_INFINITY && minSq > groupCollapseDistSq) {
						continue;
					}
					double d = minSq != Double.POSITIVE_INFINITY ? Math.sqrt(minSq) : dist;
					double start = Math.max(0.0, cutoff - 6.0);
					if (d >= cutoff) {
						groupFade = 0.0f;
					} else if (d > start) {
						groupFade = (float) (1.0 - (d - start) / (cutoff - start));
					}
					if (groupFade <= 0.0f) {
						continue;
					}
				}

				float alphaMul = groupFade * hideFade;
				if (waypoint.isAutoSupplyDrop()) {
					double horiz = Math.sqrt(dx * dx + dz * dz);
					if (horiz <= HOPLITE_SUPPLY_FADE_END_BLOCKS) {
						continue;
					}
					if (horiz < HOPLITE_SUPPLY_FADE_START_BLOCKS) {
						double t = (horiz - HOPLITE_SUPPLY_FADE_END_BLOCKS) / Math.max(0.001, (HOPLITE_SUPPLY_FADE_START_BLOCKS - HOPLITE_SUPPLY_FADE_END_BLOCKS));
						alphaMul *= Mth.clamp((float) t, 0.0f, 1.0f);
					}
				}
				if (waypoint.isDeathWaypoint()) {
					if (dist <= DEATH_WAYPOINT_FADE_END_BLOCKS) {
						continue;
					}
					if (dist < DEATH_WAYPOINT_FADE_START_BLOCKS) {
						double t = (dist - DEATH_WAYPOINT_FADE_END_BLOCKS) / Math.max(0.001, (DEATH_WAYPOINT_FADE_START_BLOCKS - DEATH_WAYPOINT_FADE_END_BLOCKS));
						alphaMul *= Mth.clamp((float) t, 0.0f, 1.0f);
					}
				}
				// Only the split passes need world lookups. Reject distant or collapsed entries first.
				if (pass == BlockRenderPass.TRANSPARENT_HOSTS || pass == BlockRenderPass.POST_TRANSLUCENT_FILL) {
					boolean transparent = isTransparentWaypointHost(waypointManager, waypoint);
					if (transparent != (pass == BlockRenderPass.TRANSPARENT_HOSTS)) continue;
				}
				ResolvedWaypointSettings settings = waypointManager.resolveSettings(waypoint, cfg);
				alphaMul *= WaypointsClient.autoPickArrivalAlphaMul(waypoint);
				int outlineAlpha = (int) (PercentAlpha.toAlpha(settings.outlineOpacityPercent, 255) * alphaMul);
				int fillAlpha = (int) (PercentAlpha.toAlpha(settings.fillOpacityPercent, 64) * alphaMul);
				float outlineThickness = Mth.clamp(settings.outlineThickness, 0.0f, 10.0f);
				blockRenderEntries.add(new BlockRenderEntry(waypoint, settings.renderThroughWalls,
					cfg.useBlockModel, outlineAlpha, fillAlpha, outlineThickness));
			}

			if (renderFills) {
				for (BlockRenderEntry entry : blockRenderEntries) {
					if (entry.waypoint().getType() == Waypoint.Type.NORMAL) {
						renderNormalWaypointFill(matrices, consumers, entry.waypoint(), cameraPos, entry.throughWalls(), entry.useBlockModel(), entry.fillAlpha(), pass);
					} else if (entry.waypoint().getType() == Waypoint.Type.CLUMP) {
						renderClumpWaypointFill(matrices, consumers, waypointManager, entry.waypoint(), cameraPos, entry.throughWalls(), entry.useBlockModel(), entry.fillAlpha(), pass);
					}
				}
			}
			if (renderOutlines) {
				blockRenderEntries.sort(BlockRenderEntry.OUTLINE_BATCH_ORDER);
				for (BlockRenderEntry entry : blockRenderEntries) {
					if (entry.waypoint().getType() == Waypoint.Type.NORMAL) {
						renderNormalWaypointOutline(matrices, consumers, entry.waypoint(), cameraPos, entry.throughWalls(), entry.useBlockModel(), entry.outlineAlpha(), entry.outlineThickness(), pass);
					} else if (entry.waypoint().getType() == Waypoint.Type.CLUMP) {
						renderClumpWaypointOutline(matrices, consumers, waypointManager, entry.waypoint(), cameraPos, entry.throughWalls(), entry.useBlockModel(), entry.outlineAlpha(), entry.outlineThickness(), pass);
					}
				}
			}

		} finally {
			matrices.popPose();
			if (needsEndBatch && consumers instanceof MultiBufferSource.BufferSource bs) {
				//? if >=26.2
				//bs.flushAll();
				//? if <26.2
				bs.endBatch();
			}
		}
	}

	private static void resetGroupMinDistSq() {
		TMP_GROUP_MIN_DIST_SQ.clear();
	}

	private static void updateGroupMinDistSq(WaypointManager waypointManager, double playerX, double playerY, double playerZ, WaypointMenuNavigation.State navState) {
		if (waypointManager == null || waypointManager.getGroupsByIdInternal().isEmpty()) return;
		var waypoints = waypointManager.getInternal();
		for (int i = 0; i < waypoints.size(); i++) {
			Waypoint waypoint = waypoints.get(i);
			if (waypoint == null) continue;
			if (waypoint.getType() != Waypoint.Type.NORMAL && waypoint.getType() != Waypoint.Type.CLUMP) continue;
			if (waypoint.isDynamicY() || !waypoint.getDisplayMode().includesBlock()) continue;
			String groupId = waypointManager.getGroupIdForWaypoint(waypoint.getId());
			if (groupId == null || !navState.allowsWaypoint(waypointManager, waypoint.getId())) continue;
			if (waypointManager.isHiddenIncludingGroup(waypoint, navState)) continue;

			double wx;
			double wy;
			double wz;
			if (waypoint.getType() == Waypoint.Type.CLUMP && waypointManager.clumpAverageInto(waypoint.getId(), TMP_CLUMP_AVG)) {
				wx = TMP_CLUMP_AVG[0] + 0.5;
				wy = TMP_CLUMP_AVG[1] + 1.0;
				wz = TMP_CLUMP_AVG[2] + 0.5;
			} else {
				wx = waypoint.getX() + 0.5;
				wy = waypoint.getY() + 1.0;
				wz = waypoint.getZ() + 0.5;
			}

			double dx = wx - playerX;
			double dy = wy - playerY;
			double dz = wz - playerZ;
			double distSq = dx * dx + dy * dy + dz * dz;

			if (distSq < groupMinDistSq(groupId)) TMP_GROUP_MIN_DIST_SQ.put(groupId, distSq);
		}
	}

	private static double groupMinDistSq(String groupId) {
		return TMP_GROUP_MIN_DIST_SQ.getOrDefault(groupId, Double.POSITIVE_INFINITY);
	}

	private static boolean isTransparentWaypointHost(WaypointManager waypointManager, Waypoint waypoint) {
		if (waypoint == null) {
			return false;
		}
		if (waypoint.getType() == Waypoint.Type.CLUMP) {
			ClumpData clumpData = waypointManager != null ? waypointManager.getClumpData(waypoint.getId()) : null;
			if (clumpData == null || clumpData.size() == 0) {
				return isTransparentBlockAt(waypoint.getPosition());
			}
			for (BlockPos pos : clumpData.getMembersByPos().keySet()) {
				if (isTransparentBlockAt(pos)) {
					return true;
				}
			}
			return false;
		}
		return isTransparentBlockAt(waypoint.getPosition());
	}

	private static boolean waypointOccupiesBlock(WaypointManager waypointManager, Waypoint waypoint, BlockPos pos) {
		if (waypoint == null || pos == null) {
			return false;
		}
		if (waypoint.getType() == Waypoint.Type.CLUMP) {
			ClumpData clumpData = waypointManager != null ? waypointManager.getClumpData(waypoint.getId()) : null;
			return clumpData != null && clumpData.getMembersByPos().containsKey(pos);
		}
		return pos.equals(waypoint.getPosition());
	}

	private static boolean isTransparentBlockAt(BlockPos pos) {
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.level == null || pos == null) {
			return false;
		}
		BlockState state = mc.level.getBlockState(pos);
		if (state == null) {
			return false;
		}
		if (state.isAir()) {
			return false;
		}
		Object block = state.getBlock();
		return
			//? if >=1.20.3
			block instanceof TransparentBlock ||
			block instanceof HalfTransparentBlock
			//? if >=1.20.3
			|| block instanceof WaterloggedTransparentBlock
			|| block instanceof StainedGlassBlock
			|| block instanceof StainedGlassPaneBlock
			|| block instanceof SlimeBlock
			|| !state.canOcclude();
	}

	private static void renderNormalWaypointFill(
		PoseStack matrices,
		MultiBufferSource consumers,
		Waypoint waypoint,
		Vec3 cameraPos,
		boolean throughWalls,
		boolean useBlockModel,
		int fillAlpha,
		BlockRenderPass pass
	) {
		if (fillAlpha > 0) {
			boolean cameraInside = pass == BlockRenderPass.POST_COMPOSITE_FILLS
				&& (useBlockModel
					? BlockModelHighlightGeometry.containsPointOrFallback(waypoint.getPosition(), cameraPos, OUTLINE_EXPAND)
					: containsExpandedBlock(waypoint.getPosition(), cameraPos));
			VertexConsumer fillConsumer = consumers.getBuffer(filledRenderType(throughWalls, pass, cameraInside));
			if (useBlockModel && BlockModelHighlightGeometry.renderFill(matrices, fillConsumer, waypoint.getPosition(), cameraPos, waypoint.getColor(), fillAlpha)) {
				return;
			}
			AABB fillBox = blockAabbCameraRelative(waypoint, cameraPos, OUTLINE_EXPAND);
			WaypointBoxDrawing.drawFilledBox(matrices, fillConsumer, fillBox, waypoint.getColor(), fillAlpha);
		}
	}

	private static void renderNormalWaypointOutline(
		PoseStack matrices,
		MultiBufferSource consumers,
		Waypoint waypoint,
		Vec3 cameraPos,
		boolean throughWalls,
		boolean useBlockModel,
		int outlineAlpha,
		float outlineThickness,
		BlockRenderPass pass
	) {
		if (outlineAlpha <= 0 || outlineThickness <= 0.0F) return;
		if (useBlockModel && BlockModelHighlightGeometry.renderOutline(matrices, consumers.getBuffer(lineRenderType(throughWalls, pass, outlineThickness)), waypoint.getPosition(), cameraPos, waypoint.getColor(), outlineAlpha, outlineThickness)) {
			return;
		}
		AABB outlineBox = blockAabbCameraRelative(waypoint, cameraPos, OUTLINE_EXPAND);
		VertexConsumer lineConsumer = consumers.getBuffer(lineRenderType(throughWalls, pass, outlineThickness));
		WaypointBoxDrawing.drawLineBox(matrices, lineConsumer, outlineBox, waypoint.getColor(), outlineAlpha, outlineThickness);
	}

	private static void renderClumpWaypointFill(
		PoseStack matrices,
		MultiBufferSource consumers,
		WaypointManager waypointManager,
		Waypoint clump,
		Vec3 cameraPos,
		boolean throughWalls,
		boolean useBlockModel,
		int fillAlpha,
		BlockRenderPass pass
	) {
		ClumpData clumpData = waypointManager.getClumpData(clump.getId());
		if (clumpData == null || clumpData.size() == 0) {
			renderNormalWaypointFill(matrices, consumers, clump, cameraPos, throughWalls, useBlockModel, fillAlpha, pass);
			return;
		}

		Set<BlockPos> positions = new HashSet<>(clumpData.getMembersByPos().keySet());
		if (useBlockModel && !BlockModelHighlightGeometry.allFullCube(positions)) {
			Set<BlockPos> cubePositions = ClumpCubeHighlightGeometry.cubePositions(positions);
			Set<BlockPos> modelPositions = ClumpCubeHighlightGeometry.modelPositions(positions, cubePositions);
			boolean cameraInside = pass == BlockRenderPass.POST_COMPOSITE_FILLS
				&& (containsExpandedBlock(cubePositions, cameraPos)
					|| BlockModelHighlightGeometry.containsPoint(modelPositions, cameraPos, OUTLINE_EXPAND));
			VertexConsumer fillConsumer = consumers.getBuffer(filledRenderType(throughWalls, pass, cameraInside));
			BlockModelHighlightGeometry.renderClumpFill(matrices, fillConsumer, modelPositions, positions, cameraPos, clump.getColor(), fillAlpha);
			ClumpCubeHighlightGeometry.renderFill(matrices.last(), fillConsumer, positions, cubePositions, cameraPos, OUTLINE_EXPAND, clump.getColor(), fillAlpha);
			return;
		}
		PoseStack.Pose pose = matrices.last();
		int rgb = clump.getColor();

		if (fillAlpha > 0) {
			boolean cameraInside = pass == BlockRenderPass.POST_COMPOSITE_FILLS
				&& containsExpandedBlock(positions, cameraPos);
			VertexConsumer fillConsumer = consumers.getBuffer(filledRenderType(throughWalls, pass, cameraInside));
			WaypointClumpGeometry.renderFill(pose, fillConsumer, positions, cameraPos, OUTLINE_EXPAND, rgb, fillAlpha);
		}
	}

	private static void renderClumpWaypointOutline(
		PoseStack matrices,
		MultiBufferSource consumers,
		WaypointManager waypointManager,
		Waypoint clump,
		Vec3 cameraPos,
		boolean throughWalls,
		boolean useBlockModel,
		int outlineAlpha,
		float outlineThickness,
		BlockRenderPass pass
	) {
		if (outlineAlpha <= 0 || outlineThickness <= 0.0F) return;
		ClumpData clumpData = waypointManager.getClumpData(clump.getId());
		if (clumpData == null || clumpData.size() == 0) {
			renderNormalWaypointOutline(matrices, consumers, clump, cameraPos, throughWalls, useBlockModel, outlineAlpha, outlineThickness, pass);
			return;
		}

		Set<BlockPos> positions = new HashSet<>(clumpData.getMembersByPos().keySet());
		if (useBlockModel) {
			VertexConsumer lineConsumer = consumers.getBuffer(lineRenderType(throughWalls, pass, outlineThickness));
			ClumpModelOutline.render(matrices.last(), lineConsumer, positions, cameraPos,
				clump.getColor(), outlineAlpha, outlineThickness);
			return;
		}
		PoseStack.Pose pose = matrices.last();
		float lineWidth = outlineThickness;
		int rgb = clump.getColor();
		int alpha = outlineAlpha;

		// Get the line buffer *after* any fill rendering, otherwise switching buffers ends the previous builder
		// and reusing it will crash with "Not building!".
		VertexConsumer lineConsumer = consumers.getBuffer(lineRenderType(throughWalls, pass, outlineThickness));
		WaypointClumpGeometry.renderOutline(pose, lineConsumer, positions, cameraPos, OUTLINE_EXPAND,
			rgb, alpha, lineWidth);
	}

	private static RenderType lineRenderType(boolean throughWalls, BlockRenderPass pass, float lineWidth) {
		if (throughWalls) return WaypointBlockRenderTypes.xrayLines(lineWidth);
		if (pass == BlockRenderPass.TRANSPARENT_HOSTS) return WaypointBlockRenderTypes.transparentHostLines(lineWidth);
		return WaypointBlockRenderTypes.depthLines(lineWidth);
	}

	private static RenderType filledRenderType(boolean throughWalls, BlockRenderPass pass) {
		return filledRenderType(throughWalls, pass, false);
	}

	private static RenderType filledRenderType(boolean throughWalls, BlockRenderPass pass, boolean doubleSided) {
		if (pass == BlockRenderPass.POST_COMPOSITE_FILLS) {
			return WaypointPostCompositeFillRenderer.renderType(doubleSided);
		}
		if (pass == BlockRenderPass.TRANSPARENT_HOSTS || pass == BlockRenderPass.POST_TRANSLUCENT_FILL) {
			return WaypointBlockRenderTypes.transparentHostFilled();
		}
		return WaypointBlockRenderTypes.depthFilled();
	}

	private static AABB blockAabbCameraRelative(Waypoint waypoint, Vec3 cameraPos, double expand) {
		return blockAabbCameraRelative(waypoint.getPosition(), cameraPos, expand);
	}

	private static AABB blockAabbCameraRelative(net.minecraft.core.BlockPos pos, Vec3 cameraPos, double expand) {
		double x0 = pos.getX() - cameraPos.x - expand;
		double y0 = pos.getY() - cameraPos.y - expand;
		double z0 = pos.getZ() - cameraPos.z - expand;
		double x1 = pos.getX() + 1.0 - cameraPos.x + expand;
		double y1 = pos.getY() + 1.0 - cameraPos.y + expand;
		double z1 = pos.getZ() + 1.0 - cameraPos.z + expand;
		return new AABB(x0, y0, z0, x1, y1, z1);
	}

	private static boolean containsExpandedBlock(BlockPos pos, Vec3 point) {
		return pos != null && point != null
			&& point.x >= pos.getX() - OUTLINE_EXPAND && point.x <= pos.getX() + 1.0 + OUTLINE_EXPAND
			&& point.y >= pos.getY() - OUTLINE_EXPAND && point.y <= pos.getY() + 1.0 + OUTLINE_EXPAND
			&& point.z >= pos.getZ() - OUTLINE_EXPAND && point.z <= pos.getZ() + 1.0 + OUTLINE_EXPAND;
	}

	private static boolean containsExpandedBlock(Set<BlockPos> positions, Vec3 point) {
		if (positions == null) {
			return false;
		}
		for (BlockPos pos : positions) {
			if (containsExpandedBlock(pos, point)) {
				return true;
			}
		}
		return false;
	}

	static void line(
		PoseStack.Pose pose, VertexConsumer consumer,
		float x1, float y1, float z1, float x2, float y2, float z2,
		int r, int g, int b, int a, float lineWidth
	) {
		WaypointBoxDrawing.line(pose, consumer, x1, y1, z1, x2, y2, z2, r, g, b, a, lineWidth);
	}

	record BlockRenderEntry(
		Waypoint waypoint,
		boolean throughWalls,
		boolean useBlockModel,
		int outlineAlpha,
		int fillAlpha,
		float outlineThickness
	) {
		// Every render type change flushes a draw call, and line width is part of the type before 1.21.11.
		// Through-wall outlines go last so they stay on top, and thin ones after thick so they stay visible.
		static final Comparator<BlockRenderEntry> OUTLINE_BATCH_ORDER = Comparator
			.comparing(BlockRenderEntry::throughWalls)
			.thenComparing(BlockRenderEntry::outlineThickness, Comparator.reverseOrder());
	}

	private enum BlockRenderPass {
		ALL,
		POST_TRANSLUCENT_FILL,
		TRANSPARENT_HOSTS,
		POST_COMPOSITE_FILLS
	}

}
