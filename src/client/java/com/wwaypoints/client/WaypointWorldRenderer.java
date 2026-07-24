package com.wwaypoints.client;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import com.wwaypoints.client.mixin.RenderSetupAccessor;
import com.wwaypoints.client.mixin.RenderSetupTextureBindingAccessor;
import com.wwaypoints.client.mixin.RenderTypeAccessor;
import com.wwaypoints.client.mixin.RenderTypeInvoker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.ShaderDefines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.item.TrackingItemStackRenderState;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.rendertype.LayeringTransform;
import net.minecraft.client.renderer.rendertype.OutputTarget;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.HalfTransparentBlock;
import net.minecraft.world.level.block.SlimeBlock;
import net.minecraft.world.level.block.StainedGlassBlock;
import net.minecraft.world.level.block.StainedGlassPaneBlock;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.WaterloggedTransparentBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.BlockPos;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import org.lwjgl.BufferUtils;
import com.wwaypoints.WaypointsClient;

import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalDouble;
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
	private static final ByteBufferBuilder IMMEDIATE_BUILDER = new ByteBufferBuilder(256 * 1024);
	private static volatile RenderType XRAY_LINES;
	private static volatile RenderType XRAY_FILLED;
	private static volatile RenderType DEPTH_LINES;
	private static volatile RenderType DEPTH_FILLED;
	private static volatile RenderType TRANSPARENT_HOST_LINES;
	private static volatile RenderType TRANSPARENT_HOST_FILLED;
	private static volatile ModConfig CURRENT_CONFIG;
	private static volatile WaypointManager REGISTERED_MANAGER;
	private static volatile Supplier<ModConfig> REGISTERED_CONFIG_SUPPLIER;
	private static final Map<String, DoubleRef> TMP_GROUP_MIN_DIST_SQ = new HashMap<>();
	private static final double[] TMP_CLUMP_AVG = new double[3];

	// --- Iris shader-pack compatibility (reflective; mod has no compile-time dep on Iris) ---
	// Iris's program patcher hooks vanilla RenderType singletons by identity. Custom RenderTypes
	// built via RenderTypeInvoker (depthLines/xrayLines/depthFilled/xrayFilled/icon backgrounds)
	// are invisible to Iris's lookup, so under a shader pack they render with unpatched programs
	// and end up invisible. Iris exposes IrisApi#assignPipeline(RenderPipeline, IrisProgram) for
	// exactly this case Ã¢â‚¬â€ we register each custom RenderPipeline once with Iris so its patcher
	// knows how to handle it. Reflective so the mod still loads and works without Iris.
	private static volatile boolean IRIS_REGISTRATION_FAILED;
	private static volatile java.lang.invoke.MethodHandle IRIS_ASSIGN_PIPELINE;
	private static volatile Class<?> IRIS_PROGRAM_ENUM;
	private static final java.util.concurrent.ConcurrentHashMap<String, Object> IRIS_PROGRAM_CONSTANTS = new java.util.concurrent.ConcurrentHashMap<>();

	private static void tryAssignIrisProgram(com.mojang.blaze3d.pipeline.RenderPipeline pipeline, String programName) {
		if (pipeline == null || programName == null || IRIS_REGISTRATION_FAILED) {
			return;
		}
		try {
			java.lang.invoke.MethodHandle assign = IRIS_ASSIGN_PIPELINE;
			Class<?> programEnum = IRIS_PROGRAM_ENUM;
			if (assign == null || programEnum == null) {
				if (!net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("iris")) {
					IRIS_REGISTRATION_FAILED = true;
					return;
				}
				Class<?> apiClass = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
				programEnum = Class.forName("net.irisshaders.iris.api.v0.IrisProgram");
				java.lang.invoke.MethodHandles.Lookup lookup = java.lang.invoke.MethodHandles.publicLookup();
				java.lang.invoke.MethodHandle getInstance = lookup.findStatic(apiClass, "getInstance",
					java.lang.invoke.MethodType.methodType(apiClass));
				java.lang.invoke.MethodHandle assignVirtual = lookup.findVirtual(apiClass, "assignPipeline",
					java.lang.invoke.MethodType.methodType(void.class, com.mojang.blaze3d.pipeline.RenderPipeline.class, programEnum));
				Object apiInstance = getInstance.invoke();
				// Bind the receiver so callers just pass (pipeline, programEnumValue).
				assign = assignVirtual.bindTo(apiInstance);
				IRIS_ASSIGN_PIPELINE = assign;
				IRIS_PROGRAM_ENUM = programEnum;
			}
			Object programValue = IRIS_PROGRAM_CONSTANTS.computeIfAbsent(programName, name -> {
				try {
					@SuppressWarnings({"unchecked", "rawtypes"})
					Object v = Enum.valueOf((Class<? extends Enum>) IRIS_PROGRAM_ENUM, name);
					return v;
				} catch (Throwable ignored) {
					return null;
				}
			});
			if (programValue == null) {
				return;
			}
			assign.invoke(pipeline, programValue);
		} catch (Throwable t) {
			// One-shot disable: if registration fails, stop trying. Pipelines still render correctly
			// without Iris patching (just may look wrong under shader packs, which is the pre-fix
			// state Ã¢â‚¬â€ no worse than before).
			IRIS_REGISTRATION_FAILED = true;
		}
	}

	private WaypointWorldRenderer() {
	}

	public static void register(WaypointManager waypointManager, Supplier<ModConfig> configSupplier) {
		REGISTERED_MANAGER = waypointManager;
		REGISTERED_CONFIG_SUPPLIER = configSupplier;
	}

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

		MultiBufferSource consumers = context.consumers();
		boolean needsEndBatch = false;
		if (consumers == null) {
			IMMEDIATE_BUILDER.clear();
			consumers = MultiBufferSource.immediate(IMMEDIATE_BUILDER);
			needsEndBatch = true;
		}

		Object queue = context.commandQueue();
		OrderedSubmitNodeCollector submit = (queue instanceof OrderedSubmitNodeCollector o) ? o : null;
		render(matrices, consumers, needsEndBatch, submit, manager, supplier, BlockRenderPass.ALL);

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

		IMMEDIATE_BUILDER.clear();
		MultiBufferSource consumers = MultiBufferSource.immediate(IMMEDIATE_BUILDER);
		Object queue = context.commandQueue();
		OrderedSubmitNodeCollector submit = (queue instanceof OrderedSubmitNodeCollector o) ? o : null;
		render(matrices, consumers, true, submit, manager, supplier, pass, renderFills, renderOutlines, null);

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

	/**
	 * Draws shader-pack-compatible fills after Iris has produced the final world color, but before
	 * Minecraft clears the main target's world-depth texture for HUD rendering.
	 */
	public static void renderAfterShaderComposite() {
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
		com.wwaypoints.client.WaypointMenuNavigation.State navState = WaypointsClient.getRenderWaypointMenuNavigation();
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
			if (waypointManager.isHiddenIncludingGroup(waypoint, navState)) {
				continue;
			}
			if (!WaypointsClient.allowsWaypointInRenderNavigationScope(waypointManager, waypoint.getId())) {
				continue;
			}
			if (waypointOccupiesBlock(waypointManager, waypoint, selectedPos)) {
				return false;
			}
		}
		return true;
	}

	private static void render(
		PoseStack matrices,
		MultiBufferSource consumers,
		boolean needsEndBatch,
		OrderedSubmitNodeCollector submit,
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
		OrderedSubmitNodeCollector submit,
		WaypointManager waypointManager,
		Supplier<ModConfig> configSupplier,
		BlockRenderPass pass,
		boolean renderFills,
		boolean renderOutlines,
		Vec3 cameraPosOverride
	) {
			ModConfig cfg = configSupplier.get();
			CURRENT_CONFIG = cfg;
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

		Vec3 cameraPos = cameraPosOverride != null ? cameraPosOverride : mc.gameRenderer.getMainCamera().position();
		try {
			matrices.pushPose();

			double playerX = mc.player.getX();
			double playerY = mc.player.getY();
			double playerEyeY = mc.player.getEyeY();
			double playerZ = mc.player.getZ();
			double fadeOutRange = Math.max(0.0, cfg.waypointFadeOutRange);
			com.wwaypoints.client.WaypointMenuNavigation.State navState = WaypointsClient.getRenderWaypointMenuNavigation();
			resetGroupMinDistSq();
			updateGroupMinDistSq(waypointManager, playerX, playerY, playerZ, navState);
			boolean renderBlocks = true;
			boolean itemFocus = WaypointsClient.isRenderWaypointMenuItemFocusActive();
			ArrayList<BlockRenderEntry> blockRenderEntries = new ArrayList<>();

			for (Waypoint waypoint : waypointManager.getInternal()) {
				if (waypoint.getType() != Waypoint.Type.NORMAL && waypoint.getType() != Waypoint.Type.CLUMP) {
					continue;
				}
				if (waypointManager.isHiddenIncludingGroup(waypoint, navState)) continue;
				if (!WaypointsClient.allowsWaypointInRenderNavigationScope(waypointManager, waypoint.getId())) continue;
				if (waypoint.isDynamicY()) continue;
				if (!waypoint.getDisplayMode().includesBlock()) {
					continue;
				}
				boolean transparentHost = isTransparentWaypointHost(waypointManager, waypoint);
				ResolvedWaypointSettings settings = waypointManager.resolveSettings(waypoint, cfg);
				if (pass == BlockRenderPass.TRANSPARENT_HOSTS && !transparentHost) {
					continue;
				}
				if (pass == BlockRenderPass.POST_TRANSLUCENT_FILL && transparentHost) {
					continue;
				}

				int outlineAlpha = PercentAlpha.toAlpha(settings.outlineOpacityPercent, 255);
				int fillAlpha = PercentAlpha.toAlpha(settings.fillOpacityPercent, 64);
				float outlineThickness = Mth.clamp(settings.outlineThickness, 0.0f, 10.0f);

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
				double dist = Math.sqrt(distSq);

				// Cull block visuals to the game's render distance so outlines/fills don't show in fog/void.
				try {
					int chunks = mc.options != null ? mc.options.renderDistance().get() : 0;
					double maxBlocks = Math.max(2.0, chunks * 16.0);
					if (distSq > (maxBlocks * maxBlocks)) {
						continue;
					}
				} catch (Throwable ignored) {
				}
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

				if (distSq > WAYPOINT_RENDER_DISTANCE_HARD_CAP * WAYPOINT_RENDER_DISTANCE_HARD_CAP) {
					continue;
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
					alphaMul *= WaypointsClient.autoPickArrivalAlphaMul(waypoint);
					int outlineAlpha2 = (int) (outlineAlpha * alphaMul);
					int fillAlpha2 = (int) (fillAlpha * alphaMul);
					if (renderBlocks) {
						blockRenderEntries.add(new BlockRenderEntry(waypoint, settings.renderThroughWalls, cfg.useBlockModel, outlineAlpha2, fillAlpha2, outlineThickness));
					}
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
				bs.endBatch();
			}
		}
	}

	private static void resetGroupMinDistSq() {
		TMP_GROUP_MIN_DIST_SQ.clear();
	}

	private static void updateGroupMinDistSq(WaypointManager waypointManager, double playerX, double playerY, double playerZ, com.wwaypoints.client.WaypointMenuNavigation.State navState) {
		if (waypointManager == null) {
			return;
		}
		for (Waypoint waypoint : waypointManager.getInternal()) {
			if (waypoint == null) continue;
			if (waypoint.getType() != Waypoint.Type.NORMAL && waypoint.getType() != Waypoint.Type.CLUMP) continue;
			if (waypointManager.isHiddenIncludingGroup(waypoint, navState)) continue;
			if (!WaypointsClient.allowsWaypointInRenderNavigationScope(waypointManager, waypoint.getId())) continue;
			if (waypoint.isDynamicY()) continue;
			if (!waypoint.getDisplayMode().includesBlock()) continue;
			String groupId = waypointManager.getGroupIdForWaypoint(waypoint.getId());
			if (groupId == null) continue;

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

			DoubleRef ref = TMP_GROUP_MIN_DIST_SQ.computeIfAbsent(groupId, k -> new DoubleRef());
			if (distSq < ref.value) {
				ref.value = distSq;
			}
		}
	}

	private static double groupMinDistSq(String groupId) {
		if (groupId == null) return Double.POSITIVE_INFINITY;
		DoubleRef ref = TMP_GROUP_MIN_DIST_SQ.get(groupId);
		return ref != null ? ref.value : Double.POSITIVE_INFINITY;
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
		return block instanceof TransparentBlock
			|| block instanceof HalfTransparentBlock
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
			drawFilledBox(matrices, fillConsumer, fillBox, waypoint.getColor(), fillAlpha);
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
		if (useBlockModel && BlockModelHighlightGeometry.renderOutline(matrices, consumers.getBuffer(lineRenderType(throughWalls, pass)), waypoint.getPosition(), cameraPos, waypoint.getColor(), outlineAlpha, outlineThickness)) {
			return;
		}
		AABB outlineBox = blockAabbCameraRelative(waypoint, cameraPos, OUTLINE_EXPAND);
		VertexConsumer lineConsumer = consumers.getBuffer(lineRenderType(throughWalls, pass));
		drawLineBox(matrices, lineConsumer, outlineBox, waypoint.getColor(), outlineAlpha, outlineThickness);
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
			Map<FaceKey, Set<Long>> exposedFaces = new HashMap<>();
			for (BlockPos pos : positions) {
				if (!positions.contains(pos.north())) addFilledFaceCell(exposedFaces, pos, Dir.NORTH);
				if (!positions.contains(pos.south())) addFilledFaceCell(exposedFaces, pos, Dir.SOUTH);
				if (!positions.contains(pos.west())) addFilledFaceCell(exposedFaces, pos, Dir.WEST);
				if (!positions.contains(pos.east())) addFilledFaceCell(exposedFaces, pos, Dir.EAST);
				if (!positions.contains(pos.below())) addFilledFaceCell(exposedFaces, pos, Dir.DOWN);
				if (!positions.contains(pos.above())) addFilledFaceCell(exposedFaces, pos, Dir.UP);
			}
			drawMergedFilledFaces(pose, fillConsumer, exposedFaces, cameraPos, OUTLINE_EXPAND, rgb, fillAlpha);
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
		ClumpData clumpData = waypointManager.getClumpData(clump.getId());
		if (clumpData == null || clumpData.size() == 0) {
			renderNormalWaypointOutline(matrices, consumers, clump, cameraPos, throughWalls, useBlockModel, outlineAlpha, outlineThickness, pass);
			return;
		}

		Set<BlockPos> positions = new HashSet<>(clumpData.getMembersByPos().keySet());
		if (useBlockModel && !BlockModelHighlightGeometry.allFullCube(positions)) {
			Set<BlockPos> cubePositions = ClumpCubeHighlightGeometry.cubePositions(positions);
			Set<BlockPos> modelPositions = ClumpCubeHighlightGeometry.modelPositions(positions, cubePositions);
			VertexConsumer lineConsumer = consumers.getBuffer(lineRenderType(throughWalls, pass));
			BlockModelHighlightGeometry.renderClumpOutline(matrices, lineConsumer, modelPositions, positions, cameraPos, clump.getColor(), outlineAlpha, outlineThickness);
			ClumpCubeHighlightGeometry.renderOutline(matrices.last(), lineConsumer, positions, cubePositions, cameraPos, OUTLINE_EXPAND, clump.getColor(), outlineAlpha, outlineThickness);
			return;
		}
		PoseStack.Pose pose = matrices.last();
		float lineWidth = outlineThickness;
		int rgb = clump.getColor();
		int alpha = outlineAlpha;

		Map<EdgeKey, EnumSet<Dir>> edges = new HashMap<>();
		for (BlockPos pos : positions) {
			if (!positions.contains(pos.north())) addFaceEdges(pos, Dir.NORTH, edges);
			if (!positions.contains(pos.south())) addFaceEdges(pos, Dir.SOUTH, edges);
			if (!positions.contains(pos.west())) addFaceEdges(pos, Dir.WEST, edges);
			if (!positions.contains(pos.east())) addFaceEdges(pos, Dir.EAST, edges);
			if (!positions.contains(pos.below())) addFaceEdges(pos, Dir.DOWN, edges);
			if (!positions.contains(pos.above())) addFaceEdges(pos, Dir.UP, edges);
		}

		int r = (rgb >> 16) & 0xFF;
		int g = (rgb >> 8) & 0xFF;
		int b = rgb & 0xFF;

		// Get the line buffer *after* any fill rendering, otherwise switching buffers ends the previous builder
		// and reusing it will crash with "Not building!".
		VertexConsumer lineConsumer = consumers.getBuffer(lineRenderType(throughWalls, pass));

		for (Map.Entry<EdgeKey, EnumSet<Dir>> entry : edges.entrySet()) {
			EnumSet<Dir> dirs = entry.getValue();
			if (dirs.size() < 2) {
				continue;
			}

			double offX = 0;
			double offY = 0;
			double offZ = 0;
			for (Dir dir : dirs) {
				offX += dir.dx * OUTLINE_EXPAND;
				offY += dir.dy * OUTLINE_EXPAND;
				offZ += dir.dz * OUTLINE_EXPAND;
			}

			Corner a0 = entry.getKey().a;
			Corner b0 = entry.getKey().b;
			float ax = (float) (a0.x + offX - cameraPos.x);
			float ay = (float) (a0.y + offY - cameraPos.y);
			float az = (float) (a0.z + offZ - cameraPos.z);
			float bx = (float) (b0.x + offX - cameraPos.x);
			float by = (float) (b0.y + offY - cameraPos.y);
			float bz = (float) (b0.z + offZ - cameraPos.z);
			line(pose, lineConsumer, ax, ay, az, bx, by, bz, r, g, b, alpha, lineWidth);
		}

		double[] avg = waypointManager.clumpAverage(clump.getId());
		double iconBaseX = avg != null ? (avg[0] + 0.5) : (clump.getX() + 0.5);
		double iconBaseY = avg != null ? avg[1] : clump.getY();
		double iconBaseZ = avg != null ? (avg[2] + 0.5) : (clump.getZ() + 0.5);
	}

	private enum Dir {
		NORTH(0, 0, -1),
		SOUTH(0, 0, 1),
		WEST(-1, 0, 0),
		EAST(1, 0, 0),
		DOWN(0, -1, 0),
		UP(0, 1, 0);

		final int dx;
		final int dy;
		final int dz;

		Dir(int dx, int dy, int dz) {
			this.dx = dx;
			this.dy = dy;
			this.dz = dz;
		}
	}

	private record Corner(int x, int y, int z) {}

	private record EdgeKey(Corner a, Corner b) {}

	private record FaceKey(Dir dir, int plane) {}

	private static void addFilledFaceCell(Map<FaceKey, Set<Long>> faces, BlockPos pos, Dir dir) {
		int plane;
		int u;
		int v;
		switch (dir) {
			case NORTH -> {
				plane = pos.getZ();
				u = pos.getX();
				v = pos.getY();
			}
			case SOUTH -> {
				plane = pos.getZ() + 1;
				u = pos.getX();
				v = pos.getY();
			}
			case WEST -> {
				plane = pos.getX();
				u = pos.getZ();
				v = pos.getY();
			}
			case EAST -> {
				plane = pos.getX() + 1;
				u = pos.getZ();
				v = pos.getY();
			}
			case DOWN -> {
				plane = pos.getY();
				u = pos.getX();
				v = pos.getZ();
			}
			case UP -> {
				plane = pos.getY() + 1;
				u = pos.getX();
				v = pos.getZ();
			}
			default -> {
				return;
			}
		}
		faces.computeIfAbsent(new FaceKey(dir, plane), k -> new HashSet<>()).add(packCell(u, v));
	}

	private static void drawMergedFilledFaces(
		PoseStack.Pose pose,
		VertexConsumer consumer,
		Map<FaceKey, Set<Long>> faces,
		Vec3 cameraPos,
		double expand,
		int rgb,
		int alpha
	) {
		for (Map.Entry<FaceKey, Set<Long>> entry : faces.entrySet()) {
			Set<Long> remaining = entry.getValue();
			while (!remaining.isEmpty()) {
				long first = remaining.iterator().next();
				int u0 = unpackU(first);
				int v0 = unpackV(first);
				int width = 1;
				while (remaining.contains(packCell(u0 + width, v0))) {
					width++;
				}

				int height = 1;
				boolean canGrow = true;
				while (canGrow) {
					for (int u = u0; u < u0 + width; u++) {
						if (!remaining.contains(packCell(u, v0 + height))) {
							canGrow = false;
							break;
						}
					}
					if (canGrow) height++;
				}

				for (int v = v0; v < v0 + height; v++) {
					for (int u = u0; u < u0 + width; u++) {
						remaining.remove(packCell(u, v));
					}
				}
				drawFilledFaceRect(pose, consumer, entry.getKey(), u0, v0, u0 + width, v0 + height, cameraPos, expand, rgb, alpha);
			}
		}
	}

	private static long packCell(int u, int v) {
		return ((long) u << 32) ^ (v & 0xffffffffL);
	}

	private static int unpackU(long packed) {
		return (int) (packed >> 32);
	}

	private static int unpackV(long packed) {
		return (int) packed;
	}

	private static void drawFilledFaceRect(
		PoseStack.Pose pose,
		VertexConsumer consumer,
		FaceKey key,
		int u0,
		int v0,
		int u1,
		int v1,
		Vec3 cameraPos,
		double expand,
		int rgb,
		int alpha
	) {
		int r = (rgb >> 16) & 0xFF;
		int g = (rgb >> 8) & 0xFF;
		int b = rgb & 0xFF;
		float off = (float) expand;
		float x0;
		float y0;
		float z0;
		float x1;
		float y1;
		float z1;
		switch (key.dir()) {
			case NORTH -> {
				x0 = (float) (u0 - cameraPos.x);
				x1 = (float) (u1 - cameraPos.x);
				y0 = (float) (v0 - cameraPos.y);
				y1 = (float) (v1 - cameraPos.y);
				z0 = z1 = (float) (key.plane() - cameraPos.z) - off;
				quad(pose, consumer, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0, r, g, b, alpha);
			}
			case SOUTH -> {
				x0 = (float) (u0 - cameraPos.x);
				x1 = (float) (u1 - cameraPos.x);
				y0 = (float) (v0 - cameraPos.y);
				y1 = (float) (v1 - cameraPos.y);
				z0 = z1 = (float) (key.plane() - cameraPos.z) + off;
				quad(pose, consumer, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0, r, g, b, alpha);
			}
			case WEST -> {
				x0 = x1 = (float) (key.plane() - cameraPos.x) - off;
				y0 = (float) (v0 - cameraPos.y);
				y1 = (float) (v1 - cameraPos.y);
				z0 = (float) (u0 - cameraPos.z);
				z1 = (float) (u1 - cameraPos.z);
				quad(pose, consumer, x0, y0, z0, x0, y1, z0, x0, y1, z1, x0, y0, z1, r, g, b, alpha);
			}
			case EAST -> {
				x0 = x1 = (float) (key.plane() - cameraPos.x) + off;
				y0 = (float) (v0 - cameraPos.y);
				y1 = (float) (v1 - cameraPos.y);
				z0 = (float) (u0 - cameraPos.z);
				z1 = (float) (u1 - cameraPos.z);
				quad(pose, consumer, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, r, g, b, alpha);
			}
			case DOWN -> {
				x0 = (float) (u0 - cameraPos.x);
				x1 = (float) (u1 - cameraPos.x);
				y0 = y1 = (float) (key.plane() - cameraPos.y) - off;
				z0 = (float) (v0 - cameraPos.z);
				z1 = (float) (v1 - cameraPos.z);
				quad(pose, consumer, x0, y0, z0, x0, y0, z1, x1, y0, z1, x1, y0, z0, r, g, b, alpha);
			}
			case UP -> {
				x0 = (float) (u0 - cameraPos.x);
				x1 = (float) (u1 - cameraPos.x);
				y0 = y1 = (float) (key.plane() - cameraPos.y) + off;
				z0 = (float) (v0 - cameraPos.z);
				z1 = (float) (v1 - cameraPos.z);
				quad(pose, consumer, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, r, g, b, alpha);
			}
		}
	}

	private static void addFaceEdges(BlockPos pos, Dir dir, Map<EdgeKey, EnumSet<Dir>> edges) {
		int x0 = pos.getX();
		int y0 = pos.getY();
		int z0 = pos.getZ();
		int x1 = x0 + 1;
		int y1 = y0 + 1;
		int z1 = z0 + 1;

		Corner c1;
		Corner c2;
		Corner c3;
		Corner c4;

		switch (dir) {
			case NORTH -> {
				c1 = new Corner(x0, y0, z0);
				c2 = new Corner(x1, y0, z0);
				c3 = new Corner(x1, y1, z0);
				c4 = new Corner(x0, y1, z0);
			}
			case SOUTH -> {
				c1 = new Corner(x0, y0, z1);
				c2 = new Corner(x1, y0, z1);
				c3 = new Corner(x1, y1, z1);
				c4 = new Corner(x0, y1, z1);
			}
			case WEST -> {
				c1 = new Corner(x0, y0, z0);
				c2 = new Corner(x0, y0, z1);
				c3 = new Corner(x0, y1, z1);
				c4 = new Corner(x0, y1, z0);
			}
			case EAST -> {
				c1 = new Corner(x1, y0, z0);
				c2 = new Corner(x1, y0, z1);
				c3 = new Corner(x1, y1, z1);
				c4 = new Corner(x1, y1, z0);
			}
			case DOWN -> {
				c1 = new Corner(x0, y0, z0);
				c2 = new Corner(x1, y0, z0);
				c3 = new Corner(x1, y0, z1);
				c4 = new Corner(x0, y0, z1);
			}
			case UP -> {
				c1 = new Corner(x0, y1, z0);
				c2 = new Corner(x1, y1, z0);
				c3 = new Corner(x1, y1, z1);
				c4 = new Corner(x0, y1, z1);
			}
			default -> {
				return;
			}
		}

		addEdge(edges, c1, c2, dir);
		addEdge(edges, c2, c3, dir);
		addEdge(edges, c3, c4, dir);
		addEdge(edges, c4, c1, dir);
	}

	private static void addEdge(Map<EdgeKey, EnumSet<Dir>> edges, Corner a, Corner b, Dir dir) {
		Corner aa = a;
		Corner bb = b;
		if (compareCorner(aa, bb) > 0) {
			Corner tmp = aa;
			aa = bb;
			bb = tmp;
		}
		EdgeKey key = new EdgeKey(aa, bb);
		EnumSet<Dir> set = edges.computeIfAbsent(key, k -> EnumSet.noneOf(Dir.class));
		set.add(dir);
	}

	private static int compareCorner(Corner a, Corner b) {
		if (a.x != b.x) return Integer.compare(a.x, b.x);
		if (a.y != b.y) return Integer.compare(a.y, b.y);
		return Integer.compare(a.z, b.z);
	}

	private static RenderType lineRenderType(boolean throughWalls, BlockRenderPass pass) {
		if (throughWalls) {
			return xrayLines();
		}
		if (pass == BlockRenderPass.TRANSPARENT_HOSTS) {
			return transparentHostLines();
		}
		return depthLines();
	}

	private static RenderType filledRenderType(boolean throughWalls, BlockRenderPass pass) {
		return filledRenderType(throughWalls, pass, false);
	}

	private static RenderType filledRenderType(boolean throughWalls, BlockRenderPass pass, boolean doubleSided) {
		if (pass == BlockRenderPass.POST_COMPOSITE_FILLS) {
			return WaypointPostCompositeFillRenderer.renderType(doubleSided);
		}
		if (pass == BlockRenderPass.TRANSPARENT_HOSTS || pass == BlockRenderPass.POST_TRANSLUCENT_FILL) {
			return transparentHostFilled();
		}
		return depthFilled();
	}

	private static RenderType transparentHostLines() {
		RenderType cached = TRANSPARENT_HOST_LINES;
		if (cached != null) {
			return cached;
		}
		synchronized (WaypointWorldRenderer.class) {
			if (TRANSPARENT_HOST_LINES != null) {
				return TRANSPARENT_HOST_LINES;
			}

			RenderPipeline pipeline = RenderPipeline.builder(new RenderPipeline.Snippet[0])
				.withLocation("wwaypoints/pipeline/transparent_host_lines")
				.withVertexShader("core/rendertype_lines")
				.withFragmentShader("core/rendertype_lines")
				.withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
				.withUniform("Projection", UniformType.UNIFORM_BUFFER)
				.withUniform("Fog", UniformType.UNIFORM_BUFFER)
				.withUniform("Globals", UniformType.UNIFORM_BUFFER)
				.withBlend(BlendFunction.TRANSLUCENT)
				.withCull(false)
				.withVertexFormat(DefaultVertexFormat.POSITION_COLOR_NORMAL_LINE_WIDTH, com.mojang.blaze3d.vertex.VertexFormat.Mode.LINES)
				.withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
				.withDepthWrite(false)
				.build();
			tryAssignIrisProgram(pipeline, "LINES");

			RenderSetup setup = RenderSetup.builder(pipeline)
				.setLayeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING)
				.setOutputTarget(OutputTarget.MAIN_TARGET)
				.createRenderSetup();

			TRANSPARENT_HOST_LINES = RenderTypeInvoker.wwaypoints$create("wwaypoints_transparent_host_lines", setup);
			return TRANSPARENT_HOST_LINES;
		}
	}

	private static RenderType transparentHostFilled() {
		RenderType cached = TRANSPARENT_HOST_FILLED;
		if (cached != null) {
			return cached;
		}
		synchronized (WaypointWorldRenderer.class) {
			if (TRANSPARENT_HOST_FILLED != null) {
				return TRANSPARENT_HOST_FILLED;
			}

			RenderPipeline pipeline = RenderPipeline.builder(new RenderPipeline.Snippet[0])
				.withLocation("wwaypoints/pipeline/transparent_host_filled")
				.withVertexShader("core/position_color")
				.withFragmentShader("core/position_color")
				.withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
				.withUniform("Projection", UniformType.UNIFORM_BUFFER)
				.withUniform("Fog", UniformType.UNIFORM_BUFFER)
				.withUniform("Globals", UniformType.UNIFORM_BUFFER)
				.withBlend(BlendFunction.TRANSLUCENT)
				.withCull(false)
				.withVertexFormat(DefaultVertexFormat.POSITION_COLOR, com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS)
				.withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
				.withDepthWrite(false)
				.build();
			tryAssignIrisProgram(pipeline, "BASIC");

			RenderSetup setup = RenderSetup.builder(pipeline)
				.setLayeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING)
				.setOutputTarget(OutputTarget.MAIN_TARGET)
				.createRenderSetup();

			TRANSPARENT_HOST_FILLED = RenderTypeInvoker.wwaypoints$create("wwaypoints_transparent_host_filled", setup);
			return TRANSPARENT_HOST_FILLED;
		}
	}

	private static RenderType xrayLines() {
		RenderType cached = XRAY_LINES;
		if (cached != null) {
			return cached;
		}
		synchronized (WaypointWorldRenderer.class) {
			if (XRAY_LINES != null) {
				return XRAY_LINES;
			}

			RenderPipeline pipeline = RenderPipeline.builder(new RenderPipeline.Snippet[0])
				.withLocation("wwaypoints/pipeline/xray_lines")
				.withVertexShader("core/rendertype_lines")
				.withFragmentShader("core/rendertype_lines")
				.withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
				.withUniform("Projection", UniformType.UNIFORM_BUFFER)
				.withUniform("Fog", UniformType.UNIFORM_BUFFER)
				.withUniform("Globals", UniformType.UNIFORM_BUFFER)
				.withBlend(BlendFunction.TRANSLUCENT)
				.withCull(false)
				.withVertexFormat(DefaultVertexFormat.POSITION_COLOR_NORMAL_LINE_WIDTH, com.mojang.blaze3d.vertex.VertexFormat.Mode.LINES)
				.withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
				.withDepthWrite(false)
				.build();
			tryAssignIrisProgram(pipeline, "LINES");

			RenderSetup setup = RenderSetup.builder(pipeline)
				.setLayeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING)
				.setOutputTarget(OutputTarget.MAIN_TARGET)
				.createRenderSetup();

			XRAY_LINES = RenderTypeInvoker.wwaypoints$create("wwaypoints_xray_lines", setup);
			return XRAY_LINES;
		}
	}

	private static RenderType xrayFilled() {
		RenderType cached = XRAY_FILLED;
		if (cached != null) {
			return cached;
		}
		synchronized (WaypointWorldRenderer.class) {
			if (XRAY_FILLED != null) {
				return XRAY_FILLED;
			}

			RenderPipeline pipeline = RenderPipeline.builder(new RenderPipeline.Snippet[0])
				.withLocation("wwaypoints/pipeline/xray_filled")
				.withVertexShader("core/position_color")
				.withFragmentShader("core/position_color")
				.withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
				.withUniform("Projection", UniformType.UNIFORM_BUFFER)
				.withUniform("Fog", UniformType.UNIFORM_BUFFER)
				.withUniform("Globals", UniformType.UNIFORM_BUFFER)
				.withBlend(BlendFunction.TRANSLUCENT)
				.withCull(false)
				.withVertexFormat(DefaultVertexFormat.POSITION_COLOR, com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS)
				.withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
				.withDepthWrite(false)
				.build();
			tryAssignIrisProgram(pipeline, "BASIC");

			RenderSetup setup = RenderSetup.builder(pipeline)
				.setLayeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING)
				.setOutputTarget(OutputTarget.MAIN_TARGET)
				.createRenderSetup();

			XRAY_FILLED = RenderTypeInvoker.wwaypoints$create("wwaypoints_xray_filled", setup);
			return XRAY_FILLED;
		}
	}

	private static RenderType depthLines() {
		RenderType cached = DEPTH_LINES;
		if (cached != null) {
			return cached;
		}
		synchronized (WaypointWorldRenderer.class) {
			if (DEPTH_LINES != null) {
				return DEPTH_LINES;
			}

			RenderPipeline pipeline = RenderPipeline.builder(new RenderPipeline.Snippet[0])
				.withLocation("wwaypoints/pipeline/depth_lines")
				.withVertexShader("core/rendertype_lines")
				.withFragmentShader("core/rendertype_lines")
				.withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
				.withUniform("Projection", UniformType.UNIFORM_BUFFER)
				.withUniform("Fog", UniformType.UNIFORM_BUFFER)
				.withUniform("Globals", UniformType.UNIFORM_BUFFER)
				.withBlend(BlendFunction.TRANSLUCENT)
				.withCull(false)
				.withVertexFormat(DefaultVertexFormat.POSITION_COLOR_NORMAL_LINE_WIDTH, com.mojang.blaze3d.vertex.VertexFormat.Mode.LINES)
				.withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
				.withDepthWrite(false)
				.build();
			tryAssignIrisProgram(pipeline, "LINES");

			RenderSetup setup = RenderSetup.builder(pipeline)
				.setLayeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING)
				.setOutputTarget(OutputTarget.MAIN_TARGET)
				.createRenderSetup();

			DEPTH_LINES = RenderTypeInvoker.wwaypoints$create("wwaypoints_depth_lines", setup);
			return DEPTH_LINES;
		}
	}

	private static RenderType depthFilled() {
		RenderType cached = DEPTH_FILLED;
		if (cached != null) {
			return cached;
		}
		synchronized (WaypointWorldRenderer.class) {
			if (DEPTH_FILLED != null) {
				return DEPTH_FILLED;
			}

			RenderPipeline pipeline = RenderPipeline.builder(new RenderPipeline.Snippet[0])
				.withLocation("wwaypoints/pipeline/depth_filled")
				.withVertexShader("core/position_color")
				.withFragmentShader("core/position_color")
				.withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
				.withUniform("Projection", UniformType.UNIFORM_BUFFER)
				.withUniform("Fog", UniformType.UNIFORM_BUFFER)
				.withUniform("Globals", UniformType.UNIFORM_BUFFER)
				.withBlend(BlendFunction.TRANSLUCENT)
				.withCull(false)
				.withVertexFormat(DefaultVertexFormat.POSITION_COLOR, com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS)
				.withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
				.withDepthWrite(false)
				.build();
			tryAssignIrisProgram(pipeline, "BASIC");

			RenderSetup setup = RenderSetup.builder(pipeline)
				.setLayeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING)
				.setOutputTarget(OutputTarget.MAIN_TARGET)
				.createRenderSetup();

			DEPTH_FILLED = RenderTypeInvoker.wwaypoints$create("wwaypoints_depth_filled", setup);
			return DEPTH_FILLED;
		}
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

	static void drawLineBox(PoseStack matrices, VertexConsumer consumer, AABB box, int rgb, int alpha, float lineWidth) {
		PoseStack.Pose pose = matrices.last();

		int r = (rgb >> 16) & 0xFF;
		int g = (rgb >> 8) & 0xFF;
		int b = rgb & 0xFF;

		float x0 = (float) box.minX;
		float y0 = (float) box.minY;
		float z0 = (float) box.minZ;
		float x1 = (float) box.maxX;
		float y1 = (float) box.maxY;
		float z1 = (float) box.maxZ;

		// Bottom
		line(pose, consumer, x0, y0, z0, x1, y0, z0, r, g, b, alpha, lineWidth);
		line(pose, consumer, x1, y0, z0, x1, y0, z1, r, g, b, alpha, lineWidth);
		line(pose, consumer, x1, y0, z1, x0, y0, z1, r, g, b, alpha, lineWidth);
		line(pose, consumer, x0, y0, z1, x0, y0, z0, r, g, b, alpha, lineWidth);

		// Top
		line(pose, consumer, x0, y1, z0, x1, y1, z0, r, g, b, alpha, lineWidth);
		line(pose, consumer, x1, y1, z0, x1, y1, z1, r, g, b, alpha, lineWidth);
		line(pose, consumer, x1, y1, z1, x0, y1, z1, r, g, b, alpha, lineWidth);
		line(pose, consumer, x0, y1, z1, x0, y1, z0, r, g, b, alpha, lineWidth);

		// Sides
		line(pose, consumer, x0, y0, z0, x0, y1, z0, r, g, b, alpha, lineWidth);
		line(pose, consumer, x1, y0, z0, x1, y1, z0, r, g, b, alpha, lineWidth);
		line(pose, consumer, x1, y0, z1, x1, y1, z1, r, g, b, alpha, lineWidth);
		line(pose, consumer, x0, y0, z1, x0, y1, z1, r, g, b, alpha, lineWidth);
	}

	static void line(
		PoseStack.Pose pose,
		VertexConsumer consumer,
		float x1,
		float y1,
		float z1,
		float x2,
		float y2,
		float z2,
		int r,
		int g,
		int b,
		int a,
		float lineWidth
	) {
		float dx = x2 - x1;
		float dy = y2 - y1;
		float dz = z2 - z1;
		float lenSq = dx * dx + dy * dy + dz * dz;
		float invLen = lenSq > 0.0f ? Mth.invSqrt(lenSq) : 1.0f;
		float nx = dx * invLen;
		float ny = dy * invLen;
		float nz = dz * invLen;
		consumer.addVertex(pose, x1, y1, z1).setColor(r, g, b, a).setNormal(pose, nx, ny, nz).setLineWidth(lineWidth);
		consumer.addVertex(pose, x2, y2, z2).setColor(r, g, b, a).setNormal(pose, nx, ny, nz).setLineWidth(lineWidth);
	}

	static void drawFilledBox(PoseStack matrices, VertexConsumer consumer, AABB box, int rgb, int alpha) {
		PoseStack.Pose pose = matrices.last();

		int r = (rgb >> 16) & 0xFF;
		int g = (rgb >> 8) & 0xFF;
		int b = rgb & 0xFF;

		float x0 = (float) box.minX;
		float y0 = (float) box.minY;
		float z0 = (float) box.minZ;
		float x1 = (float) box.maxX;
		float y1 = (float) box.maxY;
		float z1 = (float) box.maxZ;

		// -Z
		quad(pose, consumer, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0, r, g, b, alpha);
		// +Z
		quad(pose, consumer, x0, y0, z1, x0, y1, z1, x1, y1, z1, x1, y0, z1, r, g, b, alpha);
		// -X
		quad(pose, consumer, x0, y0, z0, x0, y1, z0, x0, y1, z1, x0, y0, z1, r, g, b, alpha);
		// +X
		quad(pose, consumer, x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0, r, g, b, alpha);
		// -Y
		quad(pose, consumer, x0, y0, z0, x0, y0, z1, x1, y0, z1, x1, y0, z0, r, g, b, alpha);
		// +Y
		quad(pose, consumer, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, r, g, b, alpha);
	}

	private static void quad(
		PoseStack.Pose pose,
		VertexConsumer consumer,
		float x1,
		float y1,
		float z1,
		float x2,
		float y2,
		float z2,
		float x3,
		float y3,
		float z3,
		float x4,
		float y4,
		float z4,
		int r,
		int g,
		int b,
		int a
	) {
		consumer.addVertex(pose, x1, y1, z1).setColor(r, g, b, a);
		consumer.addVertex(pose, x4, y4, z4).setColor(r, g, b, a);
		consumer.addVertex(pose, x3, y3, z3).setColor(r, g, b, a);
		consumer.addVertex(pose, x2, y2, z2).setColor(r, g, b, a);
	}

	private static volatile GpuSampler ICON_LABEL_NEAREST_SAMPLER;

	/**
	 * Some vanilla {@link RenderType}s (notably text) can be wired to non-main output targets that are only
	 * composited during specific renderer phases. When we draw custom labels, we need the glyphs to land on the
	 * main target immediately, otherwise only our background quad will be visible.
	 */
	private static final class DoubleRef {
		double value = Double.POSITIVE_INFINITY;
	}

	private record BlockRenderEntry(
		Waypoint waypoint,
		boolean throughWalls,
		boolean useBlockModel,
		int outlineAlpha,
		int fillAlpha,
		float outlineThickness
	) {
	}

	private enum BlockRenderPass {
		ALL,
		POST_TRANSLUCENT_FILL,
		TRANSPARENT_HOSTS,
		POST_COMPOSITE_FILLS
	}

	private static volatile boolean SHADER_COLOR_SUPPORTED_CHECKED = false;
	private static volatile Method SET_SHADER_COLOR_METHOD = null;

}
