package com.wwaypoints.render;

import com.mojang.blaze3d.opengl.GlSampler;
import com.wwaypoints.client.ClumpData;
import com.wwaypoints.client.GroupData;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointFadeDefaults;
import com.wwaypoints.client.WaypointIcons;
import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.ResolvedWaypointSettings;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.label.compose.AngleVisibility;
import com.wwaypoints.client.label.compose.DistanceElement;
import com.wwaypoints.client.label.compose.ElementStyle;
import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.ShapeElement;
import com.wwaypoints.client.label.compose.TextElement;
import com.wwaypoints.client.label.preset.LabelGlobals;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import com.wwaypoints.client.mixin.GameRendererAccessor;
import com.wwaypoints.client.mixin.GuiGraphicsAccessor;
import com.wwaypoints.wWaypointsClient;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.state.BlitRenderState;
import net.minecraft.client.gui.render.state.GuiItemRenderState;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.item.TrackingItemStackRenderState;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.minecraft.server.packs.resources.Resource;
import org.joml.Quaternionf;
import org.joml.Matrix3x2f;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalDouble;

public final class WaypointOverlayLabelRenderer {
	private static final int SOFT_CAP = 200;
	private static final int BOX_GAP_PX = 3;
	private static final int BASE_ICON_PX = 16;
	private static final int MIN_ICON_PX = 6;
	private static final int MAX_ICON_PX = 26;
	// Normalize each label element to a unified visual height (icon natural size)
	// so slider 1.00 means the same height for Text, Icon, and Distance.
	private static final float UNIFIED_REF_PX = (float) BASE_ICON_PX;
	private static final float NORM_TEXT = UNIFIED_REF_PX / 9f;
	private static final float NORM_ICON = 1f;
	private static final float NORM_DISTANCE = UNIFIED_REF_PX / 9f;
	private static final float SHAPE_ICON_FOOTPRINT_SCALE = 1.2F;
	private static final float COMPOSITION_ELEMENT_SCALE_BASELINE = 0.7F;
	private static final float COMPOSITION_ELEMENT_SCALE_MIN = 0.25F;
	private static final float COMPOSITION_ELEMENT_SCALE_MAX = 2.0F;
	private static final float SCALE_REFERENCE_DISTANCE_BLOCKS = 50.0f;
	private static final double SCALE_DISTANCE_EXPONENT_DEFAULT = 0.14;
	private static final float SIZE_ADAPT_REF_PX = 32.0f;
	private static final float SIZE_ADAPT_SIZE_MUL_MIN = 0.5f;
	private static final float SIZE_ADAPT_SIZE_MUL_MAX = 4.0f;
	private static final float AIM_TOP_FULL_ANGLE_DEG = 2.0F;
	private static final float AIM_TOP_FADE_ANGLE_DEG = 7.0F;
	private static final float AIM_TOP_ACTIVATE_MIN_ALPHA = 0.72F;
	private static final float AIM_TOP_FADE_IN_PER_SEC = 9.0F;
	private static final float AIM_TOP_FADE_OUT_PER_SEC = 20.0F;

	// ─── Universal scaling protocol ──────────────────────────────────────────
	// ONE anchor table (cfg.universalAnchorSizes) defines target rendered label-height in pixels
	// at each of the 7 distance buckets in ModConfig.UNIVERSAL_ANCHOR_DISTANCES. Every label
	// renders to that target height regardless of its natural composition size — element scales
	// only affect proportions within the label.
	private static final double MIN_FORWARD_DEPTH = 1e-3;
	private static final double MIN_VALID_FOV_DEG = 0.01;
	private static final double MAX_VALID_FOV_DEG = 179.0;
	private static final float MAX_FOV_SCALE_MUL = 10_000.0F;
	private static final float BASE_VIEWPORT_MARGIN_PX = 64.0F;
	private static final double HIDE_FADE_RANGE_BLOCKS = 8.0;
	private static final float LAYER_FACING_FADE_ANGLE_DEG = 5.0F;
	private static final float LAYER_FACING_HIDE_ANGLE_DEG = 9.0F;
	private static final int DISTANCE_NEAR_FADE_START_BLOCKS = 20;
	private static final int DISTANCE_NEAR_FADE_END_BLOCKS = 16;
	private static final String WAYPOINT_ICON_ALPHA_PREFIX = "wwaypoints_icon_alpha:";
	private static final int ASCII_FONT_COLUMNS = 16;
	private static final int ASCII_FONT_ROWS = 16;
	private static final int ASCII_FONT_CELL_PX = 8;
	private static final Identifier ASCII_FONT_TEXTURE = Identifier.fromNamespaceAndPath("minecraft", "textures/font/ascii.png");
	private static final float SHAPE_MASK_EDGE_OVERLAP_PX = 2.0F;
	private static final float SHAPE_MASK_SUPERSAMPLE = 3.0F;
	private static volatile GpuSampler ICON_LABEL_NEAREST_SAMPLER;
	private static volatile GlyphInkMetric[] ASCII_GLYPH_INK_METRICS;
	private static final int SHAPE_MASK_CACHE_MAX = 96;
	private static final Map<ShapeMaskKey, ShapeMaskTexture> SHAPE_MASK_CACHE = new LinkedHashMap<>(SHAPE_MASK_CACHE_MAX, 0.75F, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<ShapeMaskKey, ShapeMaskTexture> eldest) {
			if (size() > SHAPE_MASK_CACHE_MAX) {
				closeShapeMask(eldest.getValue());
				return true;
			}
			return false;
		}
	};

	private static final Map<String, DoubleRef> GROUP_MIN_DIST_SQ = new HashMap<>();
	private static final float[] TMP_SCREEN = new float[2];
	private static final double[] TMP_POS3 = new double[3];

	private static Waypoint[] tmpWaypoints = new Waypoint[SOFT_CAP];
	private static double[] tmpDistSq = new double[SOFT_CAP];
	private static double[] tmpWorldX = new double[SOFT_CAP];
	private static double[] tmpWorldY = new double[SOFT_CAP];
	private static double[] tmpWorldZ = new double[SOFT_CAP];
	private static float[] tmpAlpha = new float[SOFT_CAP];
	private static float[] tmpIconScale = new float[SOFT_CAP];
	private static boolean[] tmpShowDistance = new boolean[SOFT_CAP];
	private static float[] tmpFacingDot = new float[SOFT_CAP];
	private static float[] tmpAimTopAlpha = new float[SOFT_CAP];
	private static float[] tmpOverlapDimAlpha = new float[SOFT_CAP];
	private static float[] tmpScreenX = new float[SOFT_CAP];
	private static float[] tmpScreenY = new float[SOFT_CAP];
	private static boolean[] tmpScreenVisible = new boolean[SOFT_CAP];
	private static boolean[] tmpAimTopEligible = new boolean[SOFT_CAP];
	private static boolean[] tmpOverlayDrawn = new boolean[SOFT_CAP];
	private static final Map<String, Float> AIM_TOP_ALPHA_BY_ID = new HashMap<>();
	private static long aimTopLastUpdateMs;

	private WaypointOverlayLabelRenderer() {
	}

	public static final class CompositionRect {
		public final float x;
		public final float y;
		public final float w;
		public final float h;

		private CompositionRect(float x, float y, float w, float h) {
			this.x = x;
			this.y = y;
			this.w = Math.max(0.001F, w);
			this.h = Math.max(0.001F, h);
		}

		public float right() {
			return this.x + this.w;
		}

		public float bottom() {
			return this.y + this.h;
		}
	}

	public static final class CompositionElementLayout {
		public final String kind;
		public final int index;
		public final Object element;
		public final CompositionRect bgRect;
		public final CompositionRect contentRect;
		public final float drawX;
		public final float drawY;
		public final int textDrawX;
		public final int textDrawY;
		public final float centerX;
		public final float centerY;
		public final float naturalCenterY;
		public final float contentScale;
		public final String text;
		public final boolean blockIcon;
		public final boolean fitInsideCell;
		public final float fitScale;
		public final float fitTranslateX;
		public final float fitTranslateY;

		private CompositionElementLayout(
			String kind,
			int index,
			Object element,
			CompositionRect bgRect,
			CompositionRect contentRect,
			float drawX,
			float drawY,
			int textDrawX,
			int textDrawY,
			float centerX,
			float centerY,
			float naturalCenterY,
			float contentScale,
			String text,
			boolean blockIcon,
			boolean fitInsideCell,
			float fitScale,
			float fitTranslateX,
			float fitTranslateY
		) {
			this.kind = kind;
			this.index = index;
			this.element = element;
			this.bgRect = bgRect;
			this.contentRect = contentRect;
			this.drawX = drawX;
			this.drawY = drawY;
			this.textDrawX = textDrawX;
			this.textDrawY = textDrawY;
			this.centerX = centerX;
			this.centerY = centerY;
			this.naturalCenterY = naturalCenterY;
			this.contentScale = contentScale;
			this.text = text;
			this.blockIcon = blockIcon;
			this.fitInsideCell = fitInsideCell;
			this.fitScale = fitScale;
			this.fitTranslateX = fitTranslateX;
			this.fitTranslateY = fitTranslateY;
		}
	}

	public static final class CompositionLayout {
		public final List<CompositionElementLayout> elements;
		public final float totalH;
		private final CompositionElementLayout[] byIndex = new CompositionElementLayout[4];

		private CompositionLayout(List<CompositionElementLayout> elements, float totalH) {
			this.elements = Collections.unmodifiableList(elements);
			this.totalH = totalH;
			for (CompositionElementLayout element : elements) {
				if (element != null && element.index >= 0 && element.index < this.byIndex.length) {
					this.byIndex[element.index] = element;
				}
			}
		}

		public CompositionElementLayout elementForKind(String kind) {
			int idx = kindIndex(kind);
			return idx >= 0 ? this.byIndex[idx] : null;
		}
	}

	private static final class PendingCompositionElement {
		private final String kind;
		private final int index;
		private final Object element;
		private final float bgW;
		private final float bgH;
		private final float contentW;
		private final float contentH;
		private final float contentScale;
		private final String text;
		private final boolean blockIcon;
		private final int textDrawX;
		private final int textDrawY;
		private final boolean fitInsideCell;
		private final float fitScale;
		private final float fitTranslateX;
		private final float fitTranslateY;

		private PendingCompositionElement(
			String kind,
			int index,
			Object element,
			float bgW,
			float bgH,
			float contentW,
			float contentH,
			float contentScale,
			String text,
			boolean blockIcon,
			int textDrawX,
			int textDrawY,
			boolean fitInsideCell,
			float fitScale,
			float fitTranslateX,
			float fitTranslateY
		) {
			this.kind = kind;
			this.index = index;
			this.element = element;
			this.bgW = bgW;
			this.bgH = bgH;
			this.contentW = contentW;
			this.contentH = contentH;
			this.contentScale = contentScale;
			this.text = text;
			this.blockIcon = blockIcon;
			this.textDrawX = textDrawX;
			this.textDrawY = textDrawY;
			this.fitInsideCell = fitInsideCell;
			this.fitScale = fitScale;
			this.fitTranslateX = fitTranslateX;
			this.fitTranslateY = fitTranslateY;
		}
	}

	private static final class TextInkBounds {
		private final int left;
		private final int top;
		private final int right;
		private final int bottom;

		private TextInkBounds(int left, int top, int right, int bottom) {
			this.left = left;
			this.top = top;
			this.right = Math.max(left + 1, right);
			this.bottom = Math.max(top + 1, bottom);
		}

		private int width() {
			return Math.max(1, this.right - this.left);
		}

		private int height() {
			return Math.max(1, this.bottom - this.top);
		}
	}

	private static final class GlyphInkMetric {
		private final int left;
		private final int top;
		private final int right;
		private final int bottom;
		private final boolean visible;

		private GlyphInkMetric(int left, int top, int right, int bottom, boolean visible) {
			this.left = left;
			this.top = top;
			this.right = Math.max(left, right);
			this.bottom = Math.max(top, bottom);
			this.visible = visible;
		}
	}

	private static double labelEyeOffsetFor(ModConfig cfg, Waypoint wp) {
		if (cfg == null) {
			return 0.0;
		}
		LabelGlobals globals = LabelPresetStore.effectiveGlobals(wp);
		if (globals != null && Float.isFinite(globals.labelEyeOffset)) {
			return globals.labelEyeOffset;
		}
		float base = cfg.labelEyeOffset;
		if (wp == null) {
			return base;
		}
		ModConfig.TypeDefaults d;
		if (wp.getType() == Waypoint.Type.CLUMP) {
			d = cfg.clumpDefaults;
		} else if (wp.getType() == Waypoint.Type.NORMAL) {
			d = cfg.singleWaypointDefaults;
		} else {
			return base;
		}
		if (d != null && d.overrideLabelStylist && d.labelEyeOffset != null && Float.isFinite(d.labelEyeOffset)) {
			return d.labelEyeOffset;
		}
		return base;
	}

	private static boolean tunerOverrideActive() {
		return false;
	}

	private static float distanceDisplayAlpha(ModConfig cfg, double distanceBlocks) {
		if (tunerOverrideActive()) return 1.0f;
		if (cfg == null || cfg.alwaysShowDistance) {
			return 1.0f;
		}
		if (distanceBlocks >= DISTANCE_NEAR_FADE_START_BLOCKS) {
			return 1.0f;
		}
		if (distanceBlocks <= DISTANCE_NEAR_FADE_END_BLOCKS) {
			return 0.0f;
		}
		float fade = (float) ((distanceBlocks - DISTANCE_NEAR_FADE_END_BLOCKS)
			/ (double) (DISTANCE_NEAR_FADE_START_BLOCKS - DISTANCE_NEAR_FADE_END_BLOCKS));
		return Mth.clamp(fade, 0.0f, 1.0f);
	}

	private static float distanceDisplayAlpha(ModConfig cfg, LabelGlobals globals, double distanceBlocks) {
		if (tunerOverrideActive()) return 1.0f;
		if (globals == null) {
			return distanceDisplayAlpha(cfg, distanceBlocks);
		}
		if (globals.alwaysShowDistance) {
			return 1.0f;
		}
		if (distanceBlocks >= DISTANCE_NEAR_FADE_START_BLOCKS) {
			return 1.0f;
		}
		if (distanceBlocks <= DISTANCE_NEAR_FADE_END_BLOCKS) {
			return 0.0f;
		}
		float fade = (float) ((distanceBlocks - DISTANCE_NEAR_FADE_END_BLOCKS)
			/ (double) (DISTANCE_NEAR_FADE_START_BLOCKS - DISTANCE_NEAR_FADE_END_BLOCKS));
		return Mth.clamp(fade, 0.0f, 1.0f);
	}

	private static float layerHideWhenNearAlpha(double distanceBlocks) {
		if (distanceBlocks >= DISTANCE_NEAR_FADE_START_BLOCKS) {
			return 1.0F;
		}
		if (distanceBlocks <= DISTANCE_NEAR_FADE_END_BLOCKS) {
			return 0.0F;
		}
		float fade = (float)((distanceBlocks - DISTANCE_NEAR_FADE_END_BLOCKS)
			/ (double)(DISTANCE_NEAR_FADE_START_BLOCKS - DISTANCE_NEAR_FADE_END_BLOCKS));
		return Mth.clamp(fade, 0.0F, 1.0F);
	}

	public static void clearSpriteCache() {
		// no-op; icons are rendered via GuiGraphics#renderItem which uses vanilla caches
	}

	private record RenderFrame(
		Minecraft mc,
		Font font,
		Vec3 camPos,
		Quaternionf camRot,
		int screenW,
		int screenH,
		double focalLength,
		double centerX,
		double centerY,
		float labelFovScaleMul,
		float viewportMargin,
		double playerX,
		double playerY,
		double playerZ,
		boolean hideActive,
		int hideThreshold,
		double hideThresholdSq,
		boolean itemFocus,
		com.wwaypoints.client.WaypointMenuNavigation.State navState
	) {}

	private record SelectionState(int selected, double farthest, int farthestIdx) {}

	public static void render(GuiGraphics guiGraphics, DeltaTracker tickDelta, WaypointManager waypointManager, ModConfig cfg) {
		if (guiGraphics == null || waypointManager == null || cfg == null) {
			return;
		}

		RenderFrame frame = createRenderFrame(tickDelta, cfg);
		if (frame == null) {
			return;
		}

		resetGroupMinDistSq();
		updateGroupMinDistSq(waypointManager, frame.playerX, frame.playerY, frame.playerZ, frame.navState);

		SelectionState state = new SelectionState(0, Double.NEGATIVE_INFINITY, -1);
		state = gatherWaypointLabels(waypointManager, cfg, frame, state);
		state = gatherCollapsedGroupLabels(waypointManager, cfg, frame, state);
		int selected = state.selected();

		updateScreenFocusEligibility(
			selected,
			frame.camPos.x, frame.camPos.y, frame.camPos.z,
			frame.camRot,
			frame.focalLength,
			frame.centerX,
			frame.centerY,
			frame.screenW,
			frame.screenH,
			frame.viewportMargin
		);
		updateAimTopAlphas(selected);
		insertionSortByDistSq(tmpDistSq, selected);

		drawBaseLabelPass(guiGraphics, waypointManager, cfg, frame, selected);
		drawAimOverlayLabelPass(guiGraphics, waypointManager, cfg, frame, selected);
	}

	private static RenderFrame createRenderFrame(DeltaTracker tickDelta, ModConfig cfg) {
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.level == null || mc.player == null) {
			return null;
		}

		boolean hideActive = wWaypointsClient.areWaypointsHidden();
		int hideThreshold = Math.max(0, cfg.hideWaypointsDistanceThreshold);
		double hideThresholdSq = (double) hideThreshold * (double) hideThreshold;
		if (hideActive && hideThreshold <= 0) {
			return null;
		}

		Font font = mc.font;
		if (font == null) {
			return null;
		}

		int screenW = mc.getWindow().getGuiScaledWidth();
		int screenH = mc.getWindow().getGuiScaledHeight();
		if (screenW <= 0 || screenH <= 0) {
			return null;
		}

		Camera cam = mc.gameRenderer.getMainCamera();
		Vec3 camPos = cam.position();
		Quaternionf camRot = cam.rotation();

		float partialTick = tickDelta != null ? tickDelta.getGameTimeDeltaPartialTick(true) : 0.0f;
		float rawFovDeg = ((GameRendererAccessor) (Object) mc.gameRenderer).wwaypoints$invokeGetFov(cam, partialTick, true);
		float fovDeg = sanitizeFovDegrees(rawFovDeg, (float) mc.options.fov().get());
		double focalLength = (screenH * 0.5) / Math.tan(Math.toRadians(fovDeg) * 0.5);
		double centerX = screenW * 0.5;
		double centerY = screenH * 0.5;

		float labelFovScaleMul = 1.0f;
		if (cfg.ignoreFov) {
			float referenceFovDeg = cfg.ignoreFovBaselineDeg;
			if (!Float.isFinite(referenceFovDeg) || referenceFovDeg < 10.0f || referenceFovDeg > 170.0f) {
				referenceFovDeg = (float) mc.options.fov().get();
			}
			labelFovScaleMul = fovScaleMultiplier(fovDeg, referenceFovDeg);
		}
		float viewportMargin = viewportMargin(screenW, screenH, labelFovScaleMul);

		return new RenderFrame(
			mc,
			font,
			camPos,
			camRot,
			screenW,
			screenH,
			focalLength,
			centerX,
			centerY,
			labelFovScaleMul,
			viewportMargin,
			mc.player.getX(),
			mc.player.getY(),
			mc.player.getZ(),
			hideActive,
			hideThreshold,
			hideThresholdSq,
			wWaypointsClient.isWaypointMenuItemFocusActive(),
			wWaypointsClient.getWaypointMenuNavigationForCurrentContext()
		);
	}

	private static SelectionState gatherWaypointLabels(WaypointManager waypointManager, ModConfig cfg, RenderFrame frame, SelectionState state) {

		List<Waypoint> waypoints = waypointManager.getInternal();
		for (int i = 0; i < waypoints.size(); i++) {
			Waypoint wp = waypoints.get(i);
			if (wp == null) continue;
			if (wp.getType() != Waypoint.Type.NORMAL && wp.getType() != Waypoint.Type.CLUMP) continue;
			if (waypointManager.isHiddenIncludingGroup(wp, frame.navState)) continue;
			if (!wWaypointsClient.allowsWaypointInWaypointMenuNavigationScope(wp.getId())) continue;
			if (!wp.getDisplayMode().includesLabel()) continue;

			String groupId = waypointManager.getGroupIdForWaypoint(wp.getId());
			boolean groupCollapseEnabled = groupId != null && !frame.itemFocus;
			if (groupCollapseEnabled) {
				double cutoff = Math.max(0.0, cfg.groupCollapseDistance);
				Waypoint group = groupId != null ? waypointManager.getById(groupId) : null;
				if (group != null && group.getType() == Waypoint.Type.GROUP && group.hasGroupCollapseDistanceOverride()) {
					cutoff = Math.max(0.0, group.getGroupCollapseDistanceOverride());
				}
				double groupCollapseDistSq = cutoff * cutoff;
				double minSq = groupMinDistSq(groupId);
				if (minSq != Double.POSITIVE_INFINITY && minSq > groupCollapseDistSq) {
					continue;
				}
			}

			labelBasePos(waypointManager, wp, TMP_POS3);
			double wx = TMP_POS3[0];
			double wy = TMP_POS3[1];
			double wz = TMP_POS3[2];

			double dxP = wx - frame.playerX;
			double dyP = wy - frame.playerY;
			double dzP = wz - frame.playerZ;
			double playerDistSq = dxP * dxP + dyP * dyP + dzP * dzP;
			double playerDist = Math.sqrt(playerDistSq);
			LabelGlobals labelGlobals = LabelPresetStore.effectiveGlobals(wp);
			float alphaMul = waypointLabelAlpha(waypointManager, cfg, frame, wp, groupId, groupCollapseEnabled, labelGlobals, playerDistSq, playerDist, dxP, dzP);
			if (alphaMul <= 0.02f) {
				continue;
			}

			double worldY = wy + labelEyeOffsetFor(cfg, wp);
			double lx = wx - frame.camPos.x;
			double ly = worldY - frame.camPos.y;
			double lz = wz - frame.camPos.z;
			double camDistSq = lx * lx + ly * ly + lz * lz;

			ResolvedWaypointSettings settings = waypointManager.resolveSettings(wp, cfg);
			if (settings == null) continue;
			float resolvedIconScale = settings.iconScale;
			boolean resolvedShowDistance = settings.showDistance;
			if (labelGlobals != null) {
				resolvedIconScale = labelGlobals.totalScale;
				resolvedShowDistance = labelGlobals.showDistance;
			}
			float facingDot = cameraFacingDot(frame.camRot, wx - frame.camPos.x, worldY - frame.camPos.y, wz - frame.camPos.z);
			state = addSelectedLabel(state, wp, camDistSq, wx, worldY, wz, alphaMul, resolvedIconScale, resolvedShowDistance, facingDot);
		}
		return state;
	}

	private static float waypointLabelAlpha(
		WaypointManager waypointManager,
		ModConfig cfg,
		RenderFrame frame,
		Waypoint wp,
		String groupId,
		boolean groupCollapseEnabled,
		LabelGlobals labelGlobals,
		double playerDistSq,
		double playerDist,
		double dxP,
		double dzP
	) {
		float hideFade = hiddenWaypointFade(frame, playerDistSq, playerDist);
		if (hideFade <= 0.02f) {
			return 0.0f;
		}
		float groupFade = groupCollapsedMemberFade(waypointManager, cfg, groupId, groupCollapseEnabled, playerDist);
		if (groupFade <= 0.0f) {
			return 0.0f;
		}
		float alphaMul = groupFade * hideFade;
		if (wp.getType() != Waypoint.Type.GROUP) {
			alphaMul *= waypointDistanceFadeAlpha(cfg, wp, labelGlobals, playerDist, dxP, dzP);
		}
		return alphaMul;
	}

	private static float hiddenWaypointFade(RenderFrame frame, double playerDistSq, double playerDist) {
		if (!frame.hideActive) {
			return 1.0f;
		}
		if (playerDistSq > frame.hideThresholdSq) {
			return 0.0f;
		}
		double fadeStart = Math.max(0.0, frame.hideThreshold - HIDE_FADE_RANGE_BLOCKS);
		if (playerDist <= fadeStart) {
			return 1.0f;
		}
		float hideFade = (float) ((frame.hideThreshold - playerDist) / Math.max(0.001, HIDE_FADE_RANGE_BLOCKS));
		return Mth.clamp(hideFade, 0.0f, 1.0f);
	}

	private static float groupCollapsedMemberFade(WaypointManager waypointManager, ModConfig cfg, String groupId, boolean enabled, double playerDist) {
		if (!enabled) {
			return 1.0f;
		}
		double groupDist = playerDist;
		if (groupId != null) {
			double minSq = groupMinDistSq(groupId);
			if (minSq != Double.POSITIVE_INFINITY) {
				groupDist = Math.sqrt(minSq);
			}
		}
		double cutoff = Math.max(0.0, cfg.groupCollapseDistance);
		Waypoint group = groupId != null ? waypointManager.getById(groupId) : null;
		if (group != null && group.getType() == Waypoint.Type.GROUP && group.hasGroupCollapseDistanceOverride()) {
			cutoff = Math.max(0.0, group.getGroupCollapseDistanceOverride());
		}
		double start = Math.max(0.0, cutoff - 6.0);
		if (groupDist >= cutoff) {
			return 0.0f;
		}
		if (groupDist > start) {
			return (float) (1.0 - (groupDist - start) / (cutoff - start));
		}
		return 1.0f;
	}

	private static float waypointDistanceFadeAlpha(ModConfig cfg, Waypoint wp, LabelGlobals labelGlobals, double playerDist, double dxP, double dzP) {
		double fadeStart = 0.0;
		double fadeEnd = 0.0;
		if (wp.hasLabelFadeRangeOverride()) {
			fadeStart = wp.getLabelFadeStartBlocksOverride();
			fadeEnd = wp.getLabelFadeEndBlocksOverride();
		} else if (labelGlobals != null && labelGlobals.labelFadeStartBlocks != null && labelGlobals.labelFadeEndBlocks != null) {
			fadeStart = labelGlobals.labelFadeStartBlocks;
			fadeEnd = labelGlobals.labelFadeEndBlocks;
		} else if (wp.isAutoSupplyDrop()) {
			ModConfig.HopliteAppearance a = cfg != null ? cfg.hopliteSupplyDropAppearance : null;
			fadeStart = (a != null && a.labelFadeStartBlocks != null) ? a.labelFadeStartBlocks : WaypointFadeDefaults.HOPLITE_SUPPLY_LABEL_FADE_START_BLOCKS;
			fadeEnd = (a != null && a.labelFadeEndBlocks != null) ? a.labelFadeEndBlocks : WaypointFadeDefaults.HOPLITE_SUPPLY_LABEL_FADE_END_BLOCKS;
		} else if (wWaypointsClient.isAutoPickWaypoint(wp)) {
			ModConfig.HopliteAppearance a = cfg != null ? cfg.hopliteAutoPickAppearance : null;
			fadeStart = (a != null && a.labelFadeStartBlocks != null) ? a.labelFadeStartBlocks : WaypointFadeDefaults.HOPLITE_AUTO_PICK_LABEL_FADE_START_BLOCKS;
			fadeEnd = (a != null && a.labelFadeEndBlocks != null) ? a.labelFadeEndBlocks : WaypointFadeDefaults.HOPLITE_AUTO_PICK_LABEL_FADE_END_BLOCKS;
		} else if (wp.isDeathWaypoint()) {
			ModConfig.HopliteAppearance a = cfg != null ? cfg.deathWaypointAppearance : null;
			fadeStart = (a != null && a.labelFadeStartBlocks != null) ? a.labelFadeStartBlocks : WaypointFadeDefaults.DEATH_LABEL_FADE_START_BLOCKS;
			fadeEnd = (a != null && a.labelFadeEndBlocks != null) ? a.labelFadeEndBlocks : WaypointFadeDefaults.DEATH_LABEL_FADE_END_BLOCKS;
		} else if (cfg != null) {
			fadeStart = cfg.labelFadeStartBlocks != null ? cfg.labelFadeStartBlocks : 0.0;
			fadeEnd = cfg.labelFadeEndBlocks != null ? cfg.labelFadeEndBlocks : 0.0;
		}
		fadeStart = Math.max(0.0, fadeStart);
		fadeEnd = Math.max(0.0, fadeEnd);
		if (fadeStart < fadeEnd) {
			double tmp = fadeStart;
			fadeStart = fadeEnd;
			fadeEnd = tmp;
		}
		if (fadeStart <= 0.0 && fadeEnd <= 0.0) {
			return 1.0f;
		}
		double distForFade = wp.isAutoSupplyDrop() ? Math.sqrt(dxP * dxP + dzP * dzP) : playerDist;
		if (distForFade <= fadeEnd) {
			return 0.0f;
		}
		if (distForFade < fadeStart && fadeStart > fadeEnd) {
			double t = (distForFade - fadeEnd) / Math.max(0.001, (fadeStart - fadeEnd));
			return (float) Mth.clamp(t, 0.0, 1.0);
		}
		return 1.0f;
	}

	private static SelectionState gatherCollapsedGroupLabels(WaypointManager waypointManager, ModConfig cfg, RenderFrame frame, SelectionState state) {

		for (Map.Entry<String, GroupData> entry : waypointManager.getGroupsByIdInternal().entrySet()) {
			String groupId = entry.getKey();
			GroupData data = entry.getValue();
			if (groupId == null || data == null) continue;

			double minSq = groupMinDistSq(groupId);
			if (minSq == Double.POSITIVE_INFINITY) continue;

			Waypoint group = waypointManager.getById(groupId);
			if (group == null || group.getType() != Waypoint.Type.GROUP) continue;
			if (waypointManager.isHiddenIncludingGroup(group, frame.navState)) continue;
			if (!wWaypointsClient.allowsWaypointInWaypointMenuNavigationScope(groupId)) continue;
			if (!group.getDisplayMode().includesLabel()) continue;

			if (data.size() <= 0) continue;

			double sumX = 0.0;
			double sumY = 0.0;
			double sumZ = 0.0;
			int count = 0;
			List<String> memberIds = data.getMemberIds();
			for (int i = 0; i < memberIds.size(); i++) {
				Waypoint member = waypointManager.getById(memberIds.get(i));
				if (member == null) continue;
				if (member.getType() != Waypoint.Type.NORMAL && member.getType() != Waypoint.Type.CLUMP) continue;
				if (waypointManager.isHiddenIncludingGroup(member, frame.navState)) continue;
				if (!wWaypointsClient.allowsWaypointInWaypointMenuNavigationScope(member.getId())) continue;
				if (!member.getDisplayMode().includesLabel() && !member.getDisplayMode().includesBlock()) continue;
				labelBasePos(waypointManager, member, TMP_POS3);
				sumX += TMP_POS3[0];
				sumY += TMP_POS3[1];
				sumZ += TMP_POS3[2];
				count++;
			}
			if (count <= 0) continue;

			double gx = sumX / count;
			double gy = sumY / count;
			double gz = sumZ / count;
			double worldY = gy + labelEyeOffsetFor(cfg, group);

			double dx = gx - frame.camPos.x;
			double dy = worldY - frame.camPos.y;
			double dz = gz - frame.camPos.z;
			double camDistSq = dx * dx + dy * dy + dz * dz;

			double cutoff = Math.max(0.0, cfg.groupCollapseDistance);
			if (group.hasGroupCollapseDistanceOverride()) {
				cutoff = Math.max(0.0, group.getGroupCollapseDistanceOverride());
			}
			double minDist = Math.sqrt(minSq);
			double groupFadeStart = Math.max(0.0, cutoff - 6.0);
			if (minDist <= groupFadeStart) {
				continue;
			}
			float hideFade = 1.0f;
			if (frame.hideActive) {
				if (minSq > frame.hideThresholdSq) {
					continue;
				}
				double fadeStart = Math.max(0.0, frame.hideThreshold - HIDE_FADE_RANGE_BLOCKS);
				if (minDist > fadeStart) {
					hideFade = (float) ((frame.hideThreshold - minDist) / Math.max(0.001, HIDE_FADE_RANGE_BLOCKS));
					hideFade = Mth.clamp(hideFade, 0.0f, 1.0f);
					if (hideFade <= 0.02f) {
						continue;
					}
				}
			}
			float alphaMul = 1.0f;
			if (minDist < cutoff && cutoff > groupFadeStart) {
				alphaMul = (float) ((minDist - groupFadeStart) / Math.max(0.001, (cutoff - groupFadeStart)));
			}
			alphaMul *= hideFade;
			if (alphaMul <= 0.02f) continue;

			ResolvedWaypointSettings settings = waypointManager.resolveSettings(group, cfg);
			if (settings == null) continue;
			float facingDot = cameraFacingDot(frame.camRot, gx - frame.camPos.x, worldY - frame.camPos.y, gz - frame.camPos.z);
			state = addSelectedLabel(state, group, camDistSq, gx, worldY, gz, alphaMul, settings.iconScale, settings.showDistance, facingDot);
		}
		return state;
	}

	private static SelectionState addSelectedLabel(
		SelectionState state,
		Waypoint waypoint,
		double camDistSq,
		double worldX,
		double worldY,
		double worldZ,
		float alpha,
		float iconScale,
		boolean showDistance,
		float facingDot
	) {
		int selected = state.selected();
		if (selected < SOFT_CAP) {
			storeSelectedLabel(selected, waypoint, camDistSq, worldX, worldY, worldZ, alpha, iconScale, showDistance, facingDot);
			double farthest = state.farthest();
			int farthestIdx = state.farthestIdx();
			if (camDistSq > farthest) {
				farthest = camDistSq;
				farthestIdx = selected;
			}
			return new SelectionState(selected + 1, farthest, farthestIdx);
		}
		if (camDistSq >= state.farthest() || state.farthestIdx() < 0) {
			return state;
		}
		storeSelectedLabel(state.farthestIdx(), waypoint, camDistSq, worldX, worldY, worldZ, alpha, iconScale, showDistance, facingDot);
		return recomputeFarthestSelected(selected);
	}

	private static void storeSelectedLabel(
		int index,
		Waypoint waypoint,
		double camDistSq,
		double worldX,
		double worldY,
		double worldZ,
		float alpha,
		float iconScale,
		boolean showDistance,
		float facingDot
	) {
		tmpWaypoints[index] = waypoint;
		tmpDistSq[index] = camDistSq;
		tmpWorldX[index] = worldX;
		tmpWorldY[index] = worldY;
		tmpWorldZ[index] = worldZ;
		tmpAlpha[index] = alpha;
		tmpIconScale[index] = iconScale;
		tmpShowDistance[index] = showDistance;
		tmpFacingDot[index] = facingDot;
	}

	private static SelectionState recomputeFarthestSelected(int selected) {
		double farthest = tmpDistSq[0];
		int farthestIdx = 0;
		for (int j = 1; j < selected; j++) {
			if (tmpDistSq[j] > farthest) {
				farthest = tmpDistSq[j];
				farthestIdx = j;
			}
		}
		return new SelectionState(selected, farthest, farthestIdx);
	}

	private static void drawBaseLabelPass(GuiGraphics guiGraphics, WaypointManager waypointManager, ModConfig cfg, RenderFrame frame, int selected) {
		for (int i = selected - 1; i >= 0; i--) {
			Waypoint wp = tmpWaypoints[i];
			if (wp == null) continue;

			double worldX = tmpWorldX[i];
			double worldY = tmpWorldY[i];
			double worldZ = tmpWorldZ[i];
			double distSq = tmpDistSq[i];
			float alphaMul = tmpAlpha[i];
			float dimMul = 1.0F - Mth.clamp(tmpOverlapDimAlpha[i], 0.0F, 0.7F);
			float baseAlphaMul = alphaMul * dimMul * (1.0F - Mth.clamp(tmpAimTopAlpha[i], 0.0F, 1.0F));
			float iconScale = tmpIconScale[i];
			boolean showDistance = tmpShowDistance[i];

			if (!worldToScreen(
				frame.camPos.x, frame.camPos.y, frame.camPos.z,
				frame.camRot,
				worldX, worldY, worldZ,
				frame.focalLength,
				frame.centerX,
				frame.centerY,
				TMP_SCREEN
			)) {
				continue;
			}
			float sx = TMP_SCREEN[0];
			float sy = TMP_SCREEN[1];
			if (!isWithinExpandedViewport(sx, sy, frame.screenW, frame.screenH, frame.viewportMargin)) {
				continue;
			}

				drawLabel(
					guiGraphics,
					frame.font,
					frame.mc,
					cfg,
				waypointManager,
				wp,
				frame.playerX, frame.playerY, frame.playerZ,
				worldX, worldY, worldZ,
				Math.sqrt(distSq),
				baseAlphaMul,
					iconScale,
					showDistance,
					sx,
					sy,
					frame.labelFovScaleMul,
					tmpFacingDot[i]
				);
			}
	}

	private static void drawAimOverlayLabelPass(GuiGraphics guiGraphics, WaypointManager waypointManager, ModConfig cfg, RenderFrame frame, int selected) {
		for (int i = 0; i < selected; i++) {
			tmpOverlayDrawn[i] = false;
		}
		for (int pass = 0; pass < selected; pass++) {
			int i = nextOverlayDrawIndex(selected);
			if (i < 0) break;
			tmpOverlayDrawn[i] = true;
			float topAlpha = tmpAimTopAlpha[i];
			if (topAlpha <= 0.02F) continue;
			Waypoint wp = tmpWaypoints[i];
			if (wp == null) continue;
			double worldX = tmpWorldX[i];
			double worldY = tmpWorldY[i];
			double worldZ = tmpWorldZ[i];
			if (!worldToScreen(
				frame.camPos.x, frame.camPos.y, frame.camPos.z,
				frame.camRot,
				worldX, worldY, worldZ,
				frame.focalLength,
				frame.centerX,
				frame.centerY,
				TMP_SCREEN
			)) {
				continue;
			}
			float sx = TMP_SCREEN[0];
			float sy = TMP_SCREEN[1];
			if (!isWithinExpandedViewport(sx, sy, frame.screenW, frame.screenH, frame.viewportMargin)) {
				continue;
			}
			drawLabel(
				guiGraphics,
				frame.font,
				frame.mc,
				cfg,
				waypointManager,
				wp,
				frame.playerX, frame.playerY, frame.playerZ,
				worldX, worldY, worldZ,
				Math.sqrt(tmpDistSq[i]),
				tmpAlpha[i] * topAlpha,
				tmpIconScale[i],
				tmpShowDistance[i],
				sx,
				sy,
				frame.labelFovScaleMul,
				tmpFacingDot[i]
			);
		}
	}

	public static void renderPreview(
		GuiGraphics guiGraphics,
		ModConfig cfg,
		Waypoint waypoint,
		float screenX,
		float screenY,
		int distanceBlocks,
		float iconScale,
		boolean showDistance
	) {
		if (guiGraphics == null || cfg == null || waypoint == null) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.font == null) {
			return;
		}
			drawLabel(
				guiGraphics,
				mc.font,
				mc,
			cfg,
			null,
			waypoint,
			0.0, 0.0, 0.0,
			distanceBlocks, 0.0, 0.0,
			Math.max(0.0, distanceBlocks),
			1.0f,
				iconScale,
				showDistance,
				screenX,
				screenY,
				1.0f,
				1.0F
			);
		}

		private static void drawLabel(
			GuiGraphics g,
		Font font,
		Minecraft mc,
		ModConfig cfg,
		WaypointManager waypointManager,
		Waypoint wp,
		double playerX,
		double playerY,
		double playerZ,
		double worldX,
		double worldY,
		double worldZ,
		double camDistance,
		float alphaMul,
			float iconScale,
			boolean showDistance,
			float screenX,
			float screenY,
			float fovScaleMul,
			float angleDotProduct
		) {
			int bgAlpha = alphaPercentToAlpha(cfg.labelOpacityPercent, 255);
			int bgA = Mth.clamp(Math.round(bgAlpha * alphaMul), 0, 255);
			int textA = Mth.clamp(Math.round(255.0f * alphaMul), 0, 255);
		if (bgA <= 0 && textA <= 0) {
			return;
		}

		Waypoint.LabelType labelType = wp.getLabelType();
		if (labelType == Waypoint.LabelType.NONE) {
			labelType = Waypoint.LabelType.INITIAL;
		}

		boolean presetBackedStyle = labelType == Waypoint.LabelType.STYLIST
			|| wp.hasSourcePresetId()
			|| wp.hasLabelComposition()
			|| LabelPresetStore.defaultPresetIdForWaypoint(wp, cfg) != null;
		if (presetBackedStyle) {
			LabelComposition comp = LabelPresetStore.effectiveComposition(wp, cfg);
			if (comp != null) {
				LabelGlobals globals = LabelPresetStore.effectiveGlobals(wp);
				float effectiveIconScale = globals != null ? globals.totalScale : iconScale;
				drawLabelComposition(g, font, mc, cfg, comp, wp, camDistance, alphaMul, effectiveIconScale, screenX, screenY, fovScaleMul, angleDotProduct);
				return;
			}
		}

		if (presetBackedStyle && cfg.defaultLabelComposition != null) {
			drawLabelComposition(g, font, mc, cfg, cfg.defaultLabelComposition, wp, camDistance, alphaMul, iconScale, screenX, screenY, fovScaleMul, angleDotProduct);
			return;
		}

		double exactDistanceBlocks = distanceToPlayerDistance(worldX, worldY, worldZ, playerX, playerY, playerZ);
		int distanceBlocks = (int) Math.round(exactDistanceBlocks);
		String distanceText = showDistance ? wp.getDistanceLabel(distanceBlocks) : null;
		LabelGlobals globals = LabelPresetStore.effectiveGlobals(wp);
		float distanceAlphaMul = distanceText != null && !distanceText.isEmpty()
			? distanceDisplayAlpha(cfg, globals, exactDistanceBlocks)
			: 1.0f;

			float userScale = Mth.clamp(iconScale, 0.05f, 20.0f);
			// Use this waypoint's bound preset curve (if any), else fall back to cfg.
			com.wwaypoints.client.label.preset.LabelPresetStore.CurveParams curveLegacy =
				com.wwaypoints.client.label.preset.LabelPresetStore.effectiveCurveFor(wp, cfg);
			float scale = computeFinalScale(userScale, camDistance, SIZE_ADAPT_REF_PX, curveLegacy);
			if (Float.isFinite(fovScaleMul) && fovScaleMul > 0.000001f) {
				scale *= fovScaleMul;
			}
			scale = Mth.clamp(scale, 0.01f, 200.0f);
			LabelGlobals legacyGlobals = LabelPresetStore.effectiveGlobals(wp);
			float labelContentScale = Mth.clamp(legacyGlobals != null ? legacyGlobals.labelContentScale : cfg.labelContentScale, 0.25f, 3.0f);
			float distanceContentScale = Mth.clamp(legacyGlobals != null ? legacyGlobals.distanceContentScale : cfg.distanceContentScale, 0.25f, 3.0f);

		g.pose().pushMatrix();
		g.pose().scale(scale, scale);
		g.pose().translate(screenX / scale, screenY / scale);

		int baseBgRgb = cfg.colorLabels ? (wp.getColor() & 0xFFFFFF) : 0x000000;
		int bgArgb = (bgA << 24) | baseBgRgb;
		int textArgb = (textA << 24) | 0xFFFFFF;
		int shadowArgb = shadowColor(cfg, wp.getColor(), textA);

		int padPx = Mth.clamp(Math.round(cfg.labelBgPad), 0, 24);

		String mainText = null;
		String mainLetter = null;
		ItemStack mainItem = null;
		net.minecraft.resources.Identifier mainTex = null;
		int contentW;
		int contentH;
		float normFactor;
		if (labelType == Waypoint.LabelType.TEXT) {
			String base = wp.getType() == Waypoint.Type.CLUMP && waypointManager != null ? waypointManager.getClumpBaseName(wp) : wp.getBoxTextOrPositionLabel();
			mainText = base != null ? base : "";
			contentW = Math.max(0, font.width(mainText));
			contentH = font.lineHeight;
			normFactor = NORM_TEXT;
		} else {
			if (labelType == Waypoint.LabelType.INITIAL || wp.getIconLabelMode() == Waypoint.IconLabelMode.FIRST_LETTER) {
				// For clumps with no user-provided name, render "W" (same rule as normal waypoints),
				// even though the UI may show an auto-generated fallback display name like "Clump 1".
				mainLetter = wp.getFirstLetterOrW();
				if (cfg.initialAlwaysCapitalize && mainLetter != null && !mainLetter.isEmpty()) {
					mainLetter = mainLetter.toUpperCase(Locale.ROOT);
				}
				contentW = Math.max(0, font.width(mainLetter));
				contentH = font.lineHeight;
				normFactor = NORM_TEXT;
			} else {
				String iconId = wp.getIconId();
				mainTex = WaypointIcons.texture(iconId);
				if (mainTex == null) {
					mainItem = WaypointIcons.stack(iconId);
				}
				if (mainTex == null && mainItem == null) {
					String fallbackId = (cfg.labelIconFallbackId == null || cfg.labelIconFallbackId.isBlank()) ? "minecraft:grass_block" : cfg.labelIconFallbackId;
					mainTex = WaypointIcons.texture(fallbackId);
					if (mainTex == null) {
						mainItem = WaypointIcons.stack(fallbackId);
					}
				}
				contentW = BASE_ICON_PX;
				contentH = BASE_ICON_PX;
				normFactor = NORM_ICON;
			}
		}

		// Unified-height rule: every element renders at the same content height at slider 1.00.
		// Icon stays at BASE_ICON_PX (NORM_ICON=1); text/letter rescale by NORM_TEXT (16/9).
		float mainContentScale = labelContentScale * normFactor;
		int mainBoxW = Math.max(1, (int) Math.ceil(contentW * mainContentScale) + padPx * 2);
		int mainBoxH = Math.max(1, (int) Math.ceil(contentH * mainContentScale) + padPx * 2);
		if (mainLetter != null && cfg.initialSquareBackground) {
			int size = Math.max(mainBoxW, mainBoxH);
			mainBoxW = size;
			mainBoxH = size;
		}
		// Keep boxes even-sized so integer centering doesn't bias to top/left when dimensions are odd.
		if ((mainBoxW & 1) == 1) mainBoxW++;
		if ((mainBoxH & 1) == 1) mainBoxH++;
		int mainX0 = -mainBoxW / 2;
		int mainY0 = -mainBoxH / 2;

		if (bgA > 0) {
			g.fill(mainX0, mainY0, mainX0 + mainBoxW, mainY0 + mainBoxH, bgArgb);
		}

		if (mainItem != null) {
			g.pose().pushMatrix();
			g.pose().scale(mainContentScale, mainContentScale);
			float a = Mth.clamp(alphaMul, 0.0f, 1.0f);
			String iconKey;
			try {
				iconKey = mainItem.getItem() != null && mainItem.getItem().builtInRegistryHolder() != null
					? String.valueOf(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(mainItem.getItem()))
					: "item";
			} catch (Throwable t) {
				iconKey = "item";
			}
			int iconA = Mth.clamp(Math.round(255.0f * a), 0, 255);
			renderItemWithAlphaKeyed(g, mc, mainItem, iconKey, -BASE_ICON_PX / 2, -BASE_ICON_PX / 2, iconA);
			g.pose().popMatrix();
		} else if (mainTex != null) {
			g.pose().pushMatrix();
			g.pose().scale(mainContentScale, mainContentScale);
			int a = Mth.clamp(Math.round(255.0f * Mth.clamp(alphaMul, 0.0f, 1.0f)), 0, 255);
			int argb = (a << 24) | 0xFFFFFF;
			blitNearest(g, mc, mainTex, -BASE_ICON_PX / 2, -BASE_ICON_PX / 2, BASE_ICON_PX, BASE_ICON_PX, argb);
			g.pose().popMatrix();
		} else if (mainText != null) {
			drawCenteredStringScaled(g, font, mainText, 0, 0, textArgb, shadowArgb, mainContentScale);
		} else if (mainLetter != null) {
			drawCenteredStringScaled(g, font, mainLetter, 0, 0, textArgb, shadowArgb, mainContentScale);
		}

		if (distanceText != null && !distanceText.isEmpty()) {
			int distanceBgA = Mth.clamp(Math.round(bgA * distanceAlphaMul), 0, 255);
			int distanceTextA = Mth.clamp(Math.round(textA * distanceAlphaMul), 0, 255);
			int distanceTextArgb = (distanceTextA << 24) | 0xFFFFFF;
			int distanceShadowArgb = shadowColor(cfg, wp.getColor(), distanceTextA);
			int distW = Math.max(0, font.width(distanceText));
			int distH = font.lineHeight;
			float effectiveDistanceScale = distanceContentScale * NORM_DISTANCE;
			int distBoxW = Math.max(1, (int) Math.ceil(distW * effectiveDistanceScale) + padPx * 2);
			int distBoxH = Math.max(1, (int) Math.ceil(distH * effectiveDistanceScale) + padPx * 2);
			if ((distBoxW & 1) == 1) distBoxW++;
			if ((distBoxH & 1) == 1) distBoxH++;
			int distCenterY = (mainBoxH / 2) + BOX_GAP_PX + (distBoxH / 2);
			int distX0 = -distBoxW / 2;
			int distY0 = distCenterY - distBoxH / 2;
			if (distanceBgA > 0) {
				int distanceBgArgb = (distanceBgA << 24) | baseBgRgb;
				g.fill(distX0, distY0, distX0 + distBoxW, distY0 + distBoxH, distanceBgArgb);
			}
			g.pose().pushMatrix();
			g.pose().translate(0.0f, distCenterY);
			drawCenteredStringScaled(g, font, distanceText, 0, 0, distanceTextArgb, distanceShadowArgb, effectiveDistanceScale);
			g.pose().popMatrix();
		}

		g.pose().popMatrix();
	}

	private static String firstLetterOrW(String name) {
		if (name == null) {
			return "W";
		}
		String trimmed = name.trim();
		if (trimmed.isEmpty()) {
			return "W";
		}
		int cp = trimmed.codePointAt(0);
		return new String(Character.toChars(cp));
	}

	private static void renderItemWithAlpha(GuiGraphics g, Minecraft mc, ItemStack item, int x, int y, float alphaMul) {
		if (g == null || item == null || item.isEmpty()) {
			return;
		}
		int iconA = Mth.clamp(Math.round(255.0f * Mth.clamp(alphaMul, 0.0f, 1.0f)), 0, 255);
		if (iconA >= 255) {
			renderItemWithAlphaKeyed(g, mc, item, "item", x, y, 255);
			return;
		}
		renderItemWithAlphaKeyed(g, mc, item, "item", x, y, iconA);
	}

	private static void renderItemWithAlphaKeyed(GuiGraphics g, Minecraft mc, ItemStack item, String cacheKey, int x, int y, int iconA) {
		if (g == null || item == null || item.isEmpty()) {
			return;
		}
		iconA = Mth.clamp(iconA, 0, 255);
		if (mc == null || mc.level == null || mc.player == null) {
			g.renderItem(item, x, y);
			return;
		}
		GuiRenderState renderState = ((GuiGraphicsAccessor) (Object) g).wwaypoints$getGuiRenderState();
		if (renderState == null) {
			g.renderItem(item, x, y);
			return;
		}

		TrackingItemStackRenderState itemState = new TrackingItemStackRenderState();
		mc.getItemModelResolver().updateForTopItem(itemState, item, ItemDisplayContext.GUI, mc.level, mc.player, 0);

		String key = cacheKey != null ? cacheKey : "";
		String name = WAYPOINT_ICON_ALPHA_PREFIX + key + ":" + iconA;
		renderState.submitItem(new GuiItemRenderState(name, new Matrix3x2f(g.pose()), itemState, x, y, null));
	}

	private static void drawString(GuiGraphics g, Font font, String text, int x, int y, int argb, int shadowArgb) {
		if (text == null || text.isEmpty()) return;
		if (((shadowArgb >>> 24) & 0xFF) != 0) {
			g.drawString(font, text, x + 1, y + 1, shadowArgb, false);
		}
		g.drawString(font, text, x, y, argb, false);
	}

	private static GpuSampler iconLabelNearestSampler() {
		GpuSampler existing = ICON_LABEL_NEAREST_SAMPLER;
		if (existing != null) {
			return existing;
		}
		synchronized (WaypointOverlayLabelRenderer.class) {
			existing = ICON_LABEL_NEAREST_SAMPLER;
			if (existing != null) {
				return existing;
			}
			ICON_LABEL_NEAREST_SAMPLER = new GlSampler(
				AddressMode.CLAMP_TO_EDGE,
				AddressMode.CLAMP_TO_EDGE,
				FilterMode.NEAREST,
				FilterMode.NEAREST,
				1,
				OptionalDouble.empty()
			);
			return ICON_LABEL_NEAREST_SAMPLER;
		}
	}

	private static void blitNearest(GuiGraphics g, Minecraft mc, net.minecraft.resources.Identifier tex, int x, int y, int w, int h, int argb) {
		if (g == null || tex == null) {
			return;
		}
		int tinted = argb;
		if (mc == null) {
			g.blit(RenderPipelines.GUI_TEXTURED, tex, x, y, 0.0f, 0.0f, w, h, w, h, tinted);
			return;
		}
		GuiRenderState renderState;
		try {
			renderState = ((GuiGraphicsAccessor) (Object) g).wwaypoints$getGuiRenderState();
		} catch (Throwable t) {
			renderState = null;
		}
		if (renderState == null) {
			g.blit(RenderPipelines.GUI_TEXTURED, tex, x, y, 0.0f, 0.0f, w, h, w, h, tinted);
			return;
		}
		AbstractTexture texture;
		try {
			texture = mc.getTextureManager().getTexture(tex);
		} catch (Throwable t) {
			texture = null;
		}
		if (texture == null || texture.getTextureView() == null) {
			g.blit(RenderPipelines.GUI_TEXTURED, tex, x, y, 0.0f, 0.0f, w, h, w, h, tinted);
			return;
		}

		TextureSetup setup = TextureSetup.singleTexture(texture.getTextureView(), iconLabelNearestSampler());
		renderState.submitBlitToCurrentLayer(new BlitRenderState(
			RenderPipelines.GUI_TEXTURED,
			setup,
			new Matrix3x2f(g.pose()),
			x,
			y,
			x + w,
			y + h,
			0.0f,
			1.0f,
			0.0f,
			1.0f,
			tinted,
			null,
			null
		));
	}

	private static void drawCenteredStringScaled(GuiGraphics g, Font font, String text, int centerX, int centerY, int argb, int shadowArgb, float scale) {
		if (text == null || text.isEmpty()) {
			return;
		}
		float s = Mth.clamp(scale, 0.01f, 20.0f);
		boolean shadow = ((shadowArgb >>> 24) & 0xFF) != 0;
		TextInkBounds ink = measureTextInkBounds(font, text, shadow);
		float scaledW = ink.width() * s;
		float scaledH = ink.height() * s;
		int x = Math.round(centerX - scaledW / 2.0F);
		int y = Math.round(centerY - scaledH / 2.0F);
		if (s >= 0.999f && s <= 1.001f) {
			drawString(g, font, text, x - ink.left, y - ink.top, argb, shadowArgb);
			return;
		}
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(s, s);
		drawString(g, font, text, -ink.left, -ink.top, argb, shadowArgb);
		g.pose().popMatrix();
	}

	private static void resetGroupMinDistSq() {
		GROUP_MIN_DIST_SQ.clear();
	}

	private static void updateGroupMinDistSq(WaypointManager waypointManager, double px, double py, double pz, com.wwaypoints.client.WaypointMenuNavigation.State navState) {
		List<Waypoint> waypoints = waypointManager.getInternal();
		for (int i = 0; i < waypoints.size(); i++) {
			Waypoint wp = waypoints.get(i);
			if (wp == null) continue;
			if (wp.getType() != Waypoint.Type.NORMAL && wp.getType() != Waypoint.Type.CLUMP) continue;
			if (waypointManager.isHiddenIncludingGroup(wp, navState)) continue;
			if (!wWaypointsClient.allowsWaypointInWaypointMenuNavigationScope(wp.getId())) continue;
			if (!wp.getDisplayMode().includesLabel() && !wp.getDisplayMode().includesBlock()) continue;
			String groupId = waypointManager.getGroupIdForWaypoint(wp.getId());
			if (groupId == null) continue;

			labelBasePos(waypointManager, wp, TMP_POS3);
			double wx = TMP_POS3[0];
			double wy = TMP_POS3[1];
			double wz = TMP_POS3[2];

			double dx = wx - px;
			double dy = wy - py;
			double dz = wz - pz;
			double distSq = dx * dx + dy * dy + dz * dz;

			DoubleRef ref = GROUP_MIN_DIST_SQ.computeIfAbsent(groupId, k -> new DoubleRef());
			if (distSq < ref.value) ref.value = distSq;
		}
	}

	private static double groupMinDistSq(String groupId) {
		if (groupId == null) return Double.POSITIVE_INFINITY;
		DoubleRef ref = GROUP_MIN_DIST_SQ.get(groupId);
		return ref != null ? ref.value : Double.POSITIVE_INFINITY;
	}

	private static void labelBasePos(WaypointManager manager, Waypoint wp, double[] out3) {
		if (out3 == null || out3.length < 3 || manager == null || wp == null) return;
		if (wp.getType() == Waypoint.Type.CLUMP && manager.clumpAverageInto(wp.getId(), out3)) {
			out3[0] = out3[0] + 0.5;
			out3[2] = out3[2] + 0.5;
			return;
		}
		BlockPos p = wp.getPosition();
		out3[0] = p.getX() + 0.5;
		out3[1] = p.getY();
		out3[2] = p.getZ() + 0.5;
	}

	private static void insertionSortByDistSq(double[] distSq, int count) {
		for (int i = 1; i < count; i++) {
			double keyDist = distSq[i];
			Waypoint keyWp = tmpWaypoints[i];
			double keyX = tmpWorldX[i];
			double keyY = tmpWorldY[i];
			double keyZ = tmpWorldZ[i];
			float keyA = tmpAlpha[i];
			float keyScale = tmpIconScale[i];
			boolean keyShow = tmpShowDistance[i];
			float keyFacingDot = tmpFacingDot[i];
			float keyAimTopAlpha = tmpAimTopAlpha[i];
			float keyOverlapDimAlpha = tmpOverlapDimAlpha[i];
			float keyScreenX = tmpScreenX[i];
			float keyScreenY = tmpScreenY[i];
			boolean keyScreenVisible = tmpScreenVisible[i];
			boolean keyAimTopEligible = tmpAimTopEligible[i];

			int j = i - 1;
			while (j >= 0 && distSq[j] > keyDist) {
				distSq[j + 1] = distSq[j];
				tmpWaypoints[j + 1] = tmpWaypoints[j];
				tmpWorldX[j + 1] = tmpWorldX[j];
				tmpWorldY[j + 1] = tmpWorldY[j];
				tmpWorldZ[j + 1] = tmpWorldZ[j];
				tmpAlpha[j + 1] = tmpAlpha[j];
				tmpIconScale[j + 1] = tmpIconScale[j];
				tmpShowDistance[j + 1] = tmpShowDistance[j];
				tmpFacingDot[j + 1] = tmpFacingDot[j];
				tmpAimTopAlpha[j + 1] = tmpAimTopAlpha[j];
				tmpOverlapDimAlpha[j + 1] = tmpOverlapDimAlpha[j];
				tmpScreenX[j + 1] = tmpScreenX[j];
				tmpScreenY[j + 1] = tmpScreenY[j];
				tmpScreenVisible[j + 1] = tmpScreenVisible[j];
				tmpAimTopEligible[j + 1] = tmpAimTopEligible[j];
				j--;
			}
			distSq[j + 1] = keyDist;
			tmpWaypoints[j + 1] = keyWp;
			tmpWorldX[j + 1] = keyX;
			tmpWorldY[j + 1] = keyY;
			tmpWorldZ[j + 1] = keyZ;
			tmpAlpha[j + 1] = keyA;
			tmpIconScale[j + 1] = keyScale;
			tmpShowDistance[j + 1] = keyShow;
			tmpFacingDot[j + 1] = keyFacingDot;
			tmpAimTopAlpha[j + 1] = keyAimTopAlpha;
			tmpOverlapDimAlpha[j + 1] = keyOverlapDimAlpha;
			tmpScreenX[j + 1] = keyScreenX;
			tmpScreenY[j + 1] = keyScreenY;
			tmpScreenVisible[j + 1] = keyScreenVisible;
			tmpAimTopEligible[j + 1] = keyAimTopEligible;
		}
	}

	private static void updateAimTopAlphas(int count) {
		long now = System.currentTimeMillis();
		float dt = aimTopLastUpdateMs > 0L ? Mth.clamp((now - aimTopLastUpdateMs) / 1000.0F, 0.0F, 0.1F) : 0.016F;
		aimTopLastUpdateMs = now;
		java.util.HashSet<String> seen = new java.util.HashSet<>();
		for (int i = 0; i < count; i++) {
			Waypoint wp = tmpWaypoints[i];
			String id = wp != null ? wp.getId() : null;
			if (id == null || id.isBlank()) {
				tmpAimTopAlpha[i] = 0.0F;
				continue;
			}
			seen.add(id);
			if (!tmpAimTopEligible[i]) {
				AIM_TOP_ALPHA_BY_ID.remove(id);
				tmpAimTopAlpha[i] = 0.0F;
				continue;
			}
			float target = aimTopTargetAlpha(tmpFacingDot[i]);
			float cur = AIM_TOP_ALPHA_BY_ID.getOrDefault(id, 0.0F);
			float rate = target > cur ? AIM_TOP_FADE_IN_PER_SEC : AIM_TOP_FADE_OUT_PER_SEC;
			float next = approach(cur, target, rate * dt);
			if (next <= 0.001F) {
				AIM_TOP_ALPHA_BY_ID.remove(id);
				next = 0.0F;
			} else {
				AIM_TOP_ALPHA_BY_ID.put(id, next);
			}
			tmpAimTopAlpha[i] = next;
		}
		AIM_TOP_ALPHA_BY_ID.keySet().removeIf(id -> !seen.contains(id));
	}

	private static int nextOverlayDrawIndex(int count) {
		int best = -1;
		for (int i = 0; i < count; i++) {
			if (tmpOverlayDrawn[i] || tmpAimTopAlpha[i] <= 0.02F) continue;
			if (best < 0 || shouldDrawOverlayBefore(i, best)) {
				best = i;
			}
		}
		return best;
	}

	private static boolean shouldDrawOverlayBefore(int a, int b) {
		float targetA = aimTopTargetAlpha(tmpFacingDot[a]);
		float targetB = aimTopTargetAlpha(tmpFacingDot[b]);
		if (Math.abs(targetA - targetB) > 0.001F) {
			return targetA < targetB;
		}
		if (Math.abs(tmpAimTopAlpha[a] - tmpAimTopAlpha[b]) > 0.001F) {
			return tmpAimTopAlpha[a] < tmpAimTopAlpha[b];
		}
		return tmpDistSq[a] > tmpDistSq[b];
	}

	private static void updateScreenFocusEligibility(
		int count,
		double camX,
		double camY,
		double camZ,
		Quaternionf camRot,
		double focalLength,
		double centerX,
		double centerY,
		int screenW,
		int screenH,
		float viewportMargin
	) {
		for (int i = 0; i < count; i++) {
			tmpScreenVisible[i] = false;
			tmpAimTopEligible[i] = false;
			tmpOverlapDimAlpha[i] = 0.0F;
			if (worldToScreen(camX, camY, camZ, camRot, tmpWorldX[i], tmpWorldY[i], tmpWorldZ[i], focalLength, centerX, centerY, TMP_SCREEN)) {
				float sx = TMP_SCREEN[0];
				float sy = TMP_SCREEN[1];
				tmpScreenX[i] = sx;
				tmpScreenY[i] = sy;
				tmpScreenVisible[i] = isWithinExpandedViewport(sx, sy, screenW, screenH, viewportMargin);
			}
		}
		for (int i = 0; i < count; i++) {
			float focusAlpha = aimTopTargetAlpha(tmpFacingDot[i]);
			if (!tmpScreenVisible[i] || focusAlpha < AIM_TOP_ACTIVATE_MIN_ALPHA) continue;
			for (int j = 0; j < count; j++) {
				if (i == j || !tmpScreenVisible[j]) continue;
				if (Math.abs(tmpScreenX[i] - tmpScreenX[j]) <= 44.0F && Math.abs(tmpScreenY[i] - tmpScreenY[j]) <= 22.0F) {
					tmpAimTopEligible[i] = true;
					if (tmpDistSq[j] > tmpDistSq[i]) {
						tmpOverlapDimAlpha[j] = Math.max(tmpOverlapDimAlpha[j], 0.45F * focusAlpha);
					}
					break;
				}
			}
		}
	}

	static float sanitizeFovDegrees(float fovDeg, float fallbackFovDeg) {
		float fallback = Float.isFinite(fallbackFovDeg)
			? (float) Mth.clamp(fallbackFovDeg, MIN_VALID_FOV_DEG, MAX_VALID_FOV_DEG)
			: 70.0F;
		if (!Float.isFinite(fovDeg) || fovDeg <= 0.0F || fovDeg >= 180.0F) {
			return fallback;
		}
		return (float) Mth.clamp(fovDeg, MIN_VALID_FOV_DEG, MAX_VALID_FOV_DEG);
	}

	static float fovScaleMultiplier(float currentFovDeg, float referenceFovDeg) {
		float current = sanitizeFovDegrees(currentFovDeg, referenceFovDeg);
		float reference = sanitizeFovDegrees(referenceFovDeg, 70.0F);
		double tanHalfCurrent = Math.tan(Math.toRadians(current) * 0.5);
		double tanHalfReference = Math.tan(Math.toRadians(reference) * 0.5);
		if (!Double.isFinite(tanHalfCurrent) || !Double.isFinite(tanHalfReference)
			|| tanHalfCurrent <= 0.0 || tanHalfReference <= 0.0) {
			return 1.0F;
		}
		return Mth.clamp((float) (tanHalfReference / tanHalfCurrent), 0.0001F, MAX_FOV_SCALE_MUL);
	}

	static float viewportMargin(int screenW, int screenH, float fovScaleMul) {
		float zoomScale = Float.isFinite(fovScaleMul) ? Math.max(1.0F, fovScaleMul) : 1.0F;
		float maxMargin = Math.max(BASE_VIEWPORT_MARGIN_PX, Math.max(screenW, screenH) * 2.0F);
		return Mth.clamp(BASE_VIEWPORT_MARGIN_PX * zoomScale, BASE_VIEWPORT_MARGIN_PX, maxMargin);
	}

	static boolean isWithinExpandedViewport(float x, float y, int screenW, int screenH, float margin) {
		return Float.isFinite(x) && Float.isFinite(y)
			&& x >= -margin && x <= screenW + margin
			&& y >= -margin && y <= screenH + margin;
	}

	private static float aimTopTargetAlpha(float dotProduct) {
		float angleDeg = (float)Math.toDegrees(Math.acos(Mth.clamp(dotProduct, -1.0F, 1.0F)));
		if (angleDeg <= AIM_TOP_FULL_ANGLE_DEG) {
			return 1.0F;
		}
		if (angleDeg >= AIM_TOP_FADE_ANGLE_DEG) {
			return 0.0F;
		}
		float t = 1.0F - (angleDeg - AIM_TOP_FULL_ANGLE_DEG) / Math.max(0.1F, AIM_TOP_FADE_ANGLE_DEG - AIM_TOP_FULL_ANGLE_DEG);
		return t * t * (3.0F - 2.0F * t);
	}

	private static float approach(float current, float target, float maxDelta) {
		if (current < target) {
			return Math.min(target, current + maxDelta);
		}
		return Math.max(target, current - maxDelta);
	}

	private static boolean worldToScreen(
		double camX,
		double camY,
		double camZ,
		Quaternionf camRot,
		double worldX,
		double worldY,
		double worldZ,
		double focalLength,
		double centerX,
		double centerY,
		float[] out2
	) {
		if (out2 == null || out2.length < 2) return false;
		double rx = worldX - camX;
		double ry = worldY - camY;
		double rz = worldZ - camZ;

		// Camera.rotation() is used as a billboard rotation (camera->world). For view/projection we need world->camera.
		// For a unit quaternion, inverse == conjugate.
		double qx = -camRot.x;
		double qy = -camRot.y;
		double qz = -camRot.z;
		double qw = camRot.w;

		double tx = 2.0 * (qy * rz - qz * ry);
		double ty = 2.0 * (qz * rx - qx * rz);
		double tz = 2.0 * (qx * ry - qy * rx);

		double vx = rx + qw * tx + (qy * tz - qz * ty);
		double vy = ry + qw * ty + (qz * tx - qx * tz);
		double vz = rz + qw * tz + (qx * ty - qy * tx);

		// Vanilla view space looks down -Z.
		double forward = -vz;
		if (!(forward > MIN_FORWARD_DEPTH)) {
			return false;
		}

		double sx = centerX + (vx / forward) * focalLength;
		double sy = centerY - (vy / forward) * focalLength;
		if (!Double.isFinite(sx) || !Double.isFinite(sy)) {
			return false;
		}
		out2[0] = (float) sx;
		out2[1] = (float) sy;
		return true;
	}

	private static float cameraFacingDot(Quaternionf camRot, double dx, double dy, double dz) {
		double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
		if (!(len > 1.0E-6) || camRot == null) {
			return 1.0F;
		}
		double qx = -camRot.x;
		double qy = -camRot.y;
		double qz = -camRot.z;
		double qw = camRot.w;
		double tx = 2.0 * (qy * dz - qz * dy);
		double ty = 2.0 * (qz * dx - qx * dz);
		double tz = 2.0 * (qx * dy - qy * dx);
		double vz = dz + qw * tz + (qx * ty - qy * tx);
		return Mth.clamp((float)(-vz / len), -1.0F, 1.0F);
	}

	public static float computeFinalScalePublic(float userScale, double camDistance, float compTotalPx) {
		return computeFinalScale(userScale, camDistance, compTotalPx, null);
	}

	private static float computeFinalScale(float userScale, double camDistance) {
		return computeFinalScale(userScale, camDistance, SIZE_ADAPT_REF_PX, null);
	}

	private static float computeFinalScale(float userScale, double camDistance, float compTotalPx) {
		return computeFinalScale(userScale, camDistance, compTotalPx, null);
	}

	/** Log-distance interp through a sorted (distance → size) table. */
	private static float anchorInterp(int[] dists, int[] sizes, double d) {
		if (d <= dists[0]) return sizes[0];
		int last = dists.length - 1;
		if (d >= dists[last]) return sizes[last];
		for (int i = 0; i < last; i++) {
			if (dists[i] <= d && d <= dists[i + 1]) {
				double logLo = Math.log(dists[i]);
				double logHi = Math.log(dists[i + 1]);
				double logD = Math.log(d);
				double t = (logD - logLo) / Math.max(1e-9, logHi - logLo);
				return (float)(sizes[i] + t * (sizes[i + 1] - sizes[i]));
			}
		}
		return sizes[last];
	}

	/** Universal scale MULTIPLIER at {@code distance}. Smooth closed-form curve: a near clamp at
	 *  2.0× plus two sigmoid drop-offs — one in the 5m–100m range, plateau, another in the 1k–100k
	 *  range. Applied as a pure multiplier on each label's natural composition size, so
	 *  Small/Medium/Big preserve their built-in element-size differences. */
	private static float universalScaleMul(double distance) {
		double d = Math.max(0.01, distance);
		double x = Math.log10(d);
		double s1 = 1.0 / (1.0 + Math.exp( 2.8 * (x - 1.4)));
		double s2 = 1.0 / (1.0 + Math.exp( 2.5 * (x - 4.0)));
		double percent = 33.0 + 43.0 * s1 + 27.0 * s2;
		return (float)(percent / 100.0);
	}

	private static float computeFinalScale(float userScale, double camDistance, float compTotalPx,
	                                       com.wwaypoints.client.label.preset.LabelPresetStore.CurveParams curve) {
		double distance = Math.max(0.01, camDistance);
		// Universal protocol: one anchor table of MULTIPLIERS (percent: 100 = 1.0×) keyed by
		// distance bucket. Multiplied straight into userScale — each preset's natural composition
		// size (Small ≈ 0.25× elements, Medium 1.0×, Big ≈ 2.5×) is preserved.
		float mul = universalScaleMul(distance);
		float scale = mul * userScale;
		return Mth.clamp(scale, 0.01F, 200.0F);
	}

	private static float computeFinalScale_LEGACY_UNUSED(float userScale, double camDistance, float compTotalPx,
	                                       com.wwaypoints.client.label.preset.LabelPresetStore.CurveParams curve) {
		double distance = Math.max(0.01, camDistance);
		ModConfig cfg = wWaypointsClient.getConfig();
		// Read curve params from the per-waypoint preset if supplied; otherwise fall back to cfg
		// (legacy / unbound waypoints / stylist preview).
		double baseExp = curve != null ? curve.exp() : (cfg != null ? cfg.waypointScaleExponent : SCALE_DISTANCE_EXPONENT_DEFAULT);
		baseExp = Mth.clamp(baseExp, 0.0, 2.0);
		double adapt = curve != null ? curve.sizeAdaptStrength() : (cfg != null ? cfg.labelSizeAdaptStrength : 0.0);
		adapt = Mth.clamp(adapt, 0.0, 0.5);
		float sizeMul = Mth.clamp(compTotalPx * userScale / SIZE_ADAPT_REF_PX, SIZE_ADAPT_SIZE_MUL_MIN, SIZE_ADAPT_SIZE_MUL_MAX);
		double effExp = Math.max(0.0, baseExp + adapt * (sizeMul - 1.0));
		double refDist = curve != null ? curve.refDistance() : (cfg != null ? cfg.labelScaleRefDistance : SCALE_REFERENCE_DISTANCE_BLOCKS);
		refDist = Mth.clamp(refDist, 1.0, 500.0);
		double ratio = refDist / distance;
		boolean nearClamp = curve != null ? curve.nearClamp() : (cfg != null && cfg.labelScaleNearClamp);
		if (nearClamp && ratio > 1.0) ratio = 1.0;
		double distScale = Math.pow(ratio, effExp);
		double desiredIconPx = BASE_ICON_PX * (double) userScale * distScale;
		int maxPx = curve != null ? curve.maxPx() : (cfg != null ? cfg.labelIconMaxPx : MAX_ICON_PX);
		maxPx = Mth.clamp(maxPx, 8, 96);
		int absMinPx = curve != null ? curve.minPx() : (cfg != null ? cfg.labelIconMinPx : MIN_ICON_PX);
		absMinPx = Mth.clamp(absMinPx, 1, 16);
		double minFraction = cfg != null ? Mth.clamp(cfg.labelMinScaleFraction, 0.0, 1.0) : 0.5;
		double sizeFloor = compTotalPx * (double) userScale * minFraction;
		double effectiveMinPx = Math.max(absMinPx, sizeFloor);
		double clampedIconPx = Mth.clamp(desiredIconPx, effectiveMinPx, maxPx);
		return (float) (clampedIconPx / BASE_ICON_PX);
	}

	private static int alphaPercentToAlpha(int percent, int defaultAlpha) {
		if (percent < 0) {
			return defaultAlpha;
		}
		return (int) Math.round((Mth.clamp(percent, 0, 100) / 100.0) * 255.0);
	}

	private static int shadowColor(ModConfig cfg, int waypointRgb, int textAlpha) {
		if (cfg.labelTextShadow != null && !cfg.labelTextShadow) {
			return 0;
		}
		float opacityMul = Mth.clamp(cfg.labelTextShadowOpacityPercent, 0, 100) / 100.0f;
		int a = Mth.clamp(Math.round(textAlpha * opacityMul), 0, 255);
		if (a <= 0) {
			return 0;
		}
		return a << 24;
	}

	private static int darkenRgb(int rgb, float mul) {
		int r = Mth.clamp(Math.round(((rgb >> 16) & 0xFF) * mul), 0, 255);
		int g = Mth.clamp(Math.round(((rgb >> 8) & 0xFF) * mul), 0, 255);
		int b = Mth.clamp(Math.round((rgb & 0xFF) * mul), 0, 255);
		return (r << 16) | (g << 8) | b;
	}

	private static double distanceToPlayerDistance(double worldX, double worldY, double worldZ, double playerX, double playerY, double playerZ) {
		double dx = worldX - playerX;
		double dy = worldY - playerY;
		double dz = worldZ - playerZ;
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
	}

	private static final class DoubleRef {
		double value = Double.POSITIVE_INFINITY;
	}

	// === Label Composition rendering (new path) ===

	public static void renderCompositionPreview(
		GuiGraphics g,
		Font font,
		Minecraft mc,
		ModConfig cfg,
		LabelComposition comp,
		Waypoint wp,
		float screenX,
		float screenY,
		int distanceBlocks,
		float iconScale
	) {
		if (g != null && cfg != null && comp != null) {
			drawLabelComposition(g, font, mc, cfg, comp, wp, distanceBlocks, 1.0F, iconScale, screenX, screenY, 1.0F, 1.0F);
		}
	}

	private static int kindIndex(String kind) {
		return switch (kind) {
			case "icon" -> 0;
			case "text" -> 1;
			case "distance" -> 2;
			case "shape" -> 3;
			default -> -1;
		};
	}

	private static boolean isElVisible(Object el) {
		if (el instanceof IconElement ie) {
			return ie.visible;
		} else if (el instanceof TextElement te) {
			return te.visible;
		} else if (el instanceof DistanceElement de) {
			return de.visible;
		} else {
			return el instanceof ShapeElement se ? se.visible : false;
		}
	}

	private static boolean getElHideWhenNear(Object el) {
		if (el instanceof IconElement ie) {
			return ie.hideWhenNear;
		} else if (el instanceof TextElement te) {
			return te.hideWhenNear;
		} else if (el instanceof DistanceElement de) {
			return de.hideWhenNear;
		} else {
			return el instanceof ShapeElement se && se.hideWhenNear;
		}
	}

	private static boolean getElShowOnlyWhenFacing(Object el) {
		if (el instanceof IconElement ie) {
			return ie.showOnlyWhenFacing;
		} else if (el instanceof TextElement te) {
			return te.showOnlyWhenFacing;
		} else if (el instanceof DistanceElement de) {
			return de.showOnlyWhenFacing;
		} else {
			return el instanceof ShapeElement se && se.showOnlyWhenFacing;
		}
	}

	private static float getElOffsetX(Object el) {
		if (el instanceof IconElement ie) {
			return ie.offsetX;
		} else if (el instanceof TextElement te) {
			return te.offsetX;
		} else if (el instanceof DistanceElement de) {
			return de.offsetX;
		} else {
			return el instanceof ShapeElement se ? se.offsetX : 0.0F;
		}
	}

	private static float getElOffsetY(Object el) {
		if (el instanceof IconElement ie) {
			return ie.offsetY;
		} else if (el instanceof TextElement te) {
			return te.offsetY;
		} else if (el instanceof DistanceElement de) {
			return de.offsetY;
		} else {
			return el instanceof ShapeElement se ? se.offsetY : 0.0F;
		}
	}

	private static float getElScale(Object el) {
		if (el instanceof IconElement ie) {
			return ie.scale;
		} else if (el instanceof TextElement te) {
			return te.scale;
		} else if (el instanceof DistanceElement de) {
			return de.scale;
		} else {
			return el instanceof ShapeElement se ? Math.max(se.scaleX, se.scaleY) : 1.0F;
		}
	}

	private static ElementStyle getElStyle(Object el) {
		if (el instanceof IconElement ie) {
			return ie.style;
		} else if (el instanceof TextElement te) {
			return te.style;
		} else if (el instanceof DistanceElement de) {
			return de.style;
		} else {
			return el instanceof ShapeElement se ? se.style : null;
		}
	}

	private static AngleVisibility getElAngleVisibility(Object el) {
		if (el instanceof IconElement ie) {
			return ie.angleVisibility;
		} else if (el instanceof TextElement te) {
			return te.angleVisibility;
		} else if (el instanceof DistanceElement de) {
			return de.angleVisibility;
		} else {
			return el instanceof ShapeElement se ? se.angleVisibility : null;
		}
	}

	private static float elementContentScaleFor(ModConfig cfg, Waypoint wp, String kind, Object el) {
		if (cfg == null || el == null) return 1.0F;
		LabelGlobals globals = LabelPresetStore.effectiveGlobals(wp);
		float base = "distance".equals(kind)
			? (globals != null ? globals.distanceContentScale : cfg.distanceContentScale)
			: (globals != null ? globals.labelContentScale : cfg.labelContentScale);
		float elScale = 1.0F;
		if (el instanceof IconElement ie) elScale = ie.scale;
		else if (el instanceof TextElement te) elScale = te.scale;
		else if (el instanceof DistanceElement de) elScale = de.scale;
		else if (el instanceof ShapeElement se) elScale = Math.max(se.scaleX, se.scaleY);
		elScale = compositionElementVisualScale(elScale);
		return Mth.clamp(base * elScale, 0.25F, 8.0F);
	}

	private static float compositionElementVisualScale(float userScale) {
		return Mth.clamp(userScale, COMPOSITION_ELEMENT_SCALE_MIN, COMPOSITION_ELEMENT_SCALE_MAX) * COMPOSITION_ELEMENT_SCALE_BASELINE;
	}

	public static CompositionLayout layoutLabelComposition(Font font, ModConfig cfg, LabelComposition comp, Waypoint wp, int distBlocks) {
		return layoutLabelComposition(font, cfg, comp, wp, distBlocks, distBlocks);
	}

	private static CompositionLayout layoutLabelComposition(Font font, ModConfig cfg, LabelComposition comp, Waypoint wp, int distBlocks, double exactDistanceBlocks) {
		if (font == null || cfg == null || comp == null) {
			return new CompositionLayout(new ArrayList<>(), 0.0F);
		}

		ArrayList<PendingCompositionElement> pending = new ArrayList<>();
		List<String> order = comp.layerOrder != null ? comp.layerOrder : Collections.emptyList();
		for (String kind : order) {
			int idx = kindIndex(kind);
			if (idx < 0) {
				continue;
			}
			Object el = comp.elementForKind(kind);
			if (!isElVisible(el)) {
				continue;
			}
			PendingCompositionElement measured = measureLayoutElement(el, kind, idx, font, cfg, wp, distBlocks, exactDistanceBlocks);
			if (measured != null) {
				pending.add(measured);
			}
		}

		float totalH = 0.0F;
		int visibleCount = 0;
		float prevCs = 0.0F;
		for (PendingCompositionElement el : pending) {
			if (visibleCount > 0) {
				totalH += BOX_GAP_PX * Math.max(0.01F, Math.min(prevCs, el.contentScale));
			}
			totalH += el.bgH;
			visibleCount++;
			prevCs = el.contentScale;
		}

		ArrayList<CompositionElementLayout> elements = new ArrayList<>();
		float cursorY = -totalH / 2.0F;
		float prevCs2 = 0.0F;
		int visCount2 = 0;
		for (PendingCompositionElement measured : pending) {
			if (visCount2 > 0) {
				cursorY += BOX_GAP_PX * Math.max(0.01F, Math.min(prevCs2, measured.contentScale));
			}
			float naturalCenterY = cursorY + measured.bgH / 2.0F;
			float centerX = comp.groupOffsetX + getElOffsetX(measured.element);
			float centerY = naturalCenterY + comp.groupOffsetY + getElOffsetY(measured.element);
			float bgX = centerX - measured.bgW / 2.0F;
			float bgY = centerY - measured.bgH / 2.0F;
			float contentX = bgX + (measured.bgW - measured.contentW) / 2.0F;
			float contentY = bgY + (measured.bgH - measured.contentH) / 2.0F;
			CompositionRect bgRect = new CompositionRect(bgX, bgY, measured.bgW, measured.bgH);
			CompositionRect contentRect = new CompositionRect(contentX, contentY, measured.contentW, measured.contentH);
			elements.add(new CompositionElementLayout(
				measured.kind,
				measured.index,
				measured.element,
				bgRect,
				contentRect,
				contentX,
				contentY,
				measured.textDrawX,
				measured.textDrawY,
				centerX,
				centerY,
				naturalCenterY,
				measured.contentScale,
				measured.text,
				measured.blockIcon,
				measured.fitInsideCell,
				measured.fitScale,
				measured.fitTranslateX,
				measured.fitTranslateY
			));
			cursorY += measured.bgH;
			prevCs2 = measured.contentScale;
			visCount2++;
		}

		return new CompositionLayout(elements, totalH);
	}

	private static PendingCompositionElement measureLayoutElement(Object el, String kind, int idx, Font font, ModConfig cfg, Waypoint wp, int distBlocks, double exactDistanceBlocks) {
		if (el == null) {
			return null;
		}
		ElementStyle style = getElStyle(el);
		int padPercent = style != null ? Mth.clamp(style.paddingPercent, 0, 100) : 10;
		float contentScale = elementContentScaleFor(cfg, wp, kind, el);
		boolean shadow = hasVisibleTextShadow(style);

		if ("shape".equals(kind) && el instanceof ShapeElement se) {
			LabelGlobals globals = LabelPresetStore.effectiveGlobals(wp);
			float baseScale = globals != null ? globals.labelContentScale : cfg.labelContentScale;
			float sx = Mth.clamp(baseScale * compositionElementVisualScale(se.scaleX) * SHAPE_ICON_FOOTPRINT_SCALE, 0.1F, 8.0F);
			float sy = Mth.clamp(baseScale * compositionElementVisualScale(se.scaleY) * SHAPE_ICON_FOOTPRINT_SCALE, 0.1F, 8.0F);
			float fillW = Math.max(0.001F, BASE_ICON_PX * sx);
			float fillH = Math.max(0.001F, BASE_ICON_PX * sy);
			float outline = shapeOutlineThicknessPixels(se, fillW, fillH);
			float outerW = fillW + outline * 2.0F;
			float outerH = fillH + outline * 2.0F;
			int rotMod = ((se.rotationDeg % 360) + 360) % 360;
			boolean swap = rotMod == 90 || rotMod == 270;
			float bgW = Math.max(0.001F, swap ? outerH : outerW);
			float bgH = Math.max(0.001F, swap ? outerW : outerH);
			float contentW = Math.max(0.001F, swap ? fillH : fillW);
			float contentH = Math.max(0.001F, swap ? fillW : fillH);
			return new PendingCompositionElement(kind, idx, el, bgW, bgH, contentW, contentH, contentScale, "", false, 0, 0, false, 1.0F, 0.0F, 0.0F);
		}

		if ("icon".equals(kind) && el instanceof IconElement ie && ie.source != IconElement.Source.FIRST_LETTER) {
			float contentW = scaledLayoutPixels(BASE_ICON_PX, contentScale);
			float contentH = scaledLayoutPixels(BASE_ICON_PX, contentScale);
			float padPx = scaledPaddingPixels(padPercent, contentScale, BASE_ICON_PX);
			float bgW = Math.max(0.001F, contentW + padPx * 2.0F);
			float bgH = Math.max(0.001F, contentH + padPx * 2.0F);
			float outlinePx = elementOutlinePixels(style, contentScale);
			bgW += outlinePx * 2.0F;
			bgH += outlinePx * 2.0F;
			return new PendingCompositionElement(kind, idx, el, bgW, bgH, contentW, contentH, contentScale, "", true, 0, 0, false, 1.0F, 0.0F, 0.0F);
		}

		String text = textForLayoutElement(el, kind, wp, distBlocks, exactDistanceBlocks);
		if (text == null) {
			text = "";
		}
		TextInkBounds ink = measureTextInkBounds(font, text, shadow);

		// First-letter icon: fit the letter to a BASE_ICON_PX cell so the same Scale value
		// produces the same visual footprint as a block icon. Padding hugs the letter exactly
		// at 0%, and the BG can be either the full square cell or shrink-wrapped to the letter
		// depending on squareBackground.
		if ("icon".equals(kind) && el instanceof IconElement ie && ie.source == IconElement.Source.FIRST_LETTER) {
			boolean asciiMetrics = isAsciiOnly(text);
			int inkW = Math.max(1, asciiMetrics ? ink.width() : font.width(text));
			int inkH = Math.max(1, asciiMetrics ? ink.height() : font.lineHeight);
			float target = BASE_ICON_PX;
			float fitScale = Math.min(target / (float) inkW, target / (float) inkH);
			fitScale = Math.max(0.1F, fitScale);
			float visibleW = fitScale * inkW;
			float visibleH = fitScale * inkH;
			float cellW = ie.squareBackground ? BASE_ICON_PX : visibleW;
			float cellH = ie.squareBackground ? BASE_ICON_PX : visibleH;
			float scale = Mth.clamp(contentScale, 0.1F, 8.0F);
			float contentW = Math.max(0.001F, cellW * scale);
			float contentH = Math.max(0.001F, cellH * scale);
			float padPx = scaledPaddingPixels(padPercent, contentScale, BASE_ICON_PX);
			float bgW = Math.max(0.001F, contentW + padPx * 2.0F);
			float bgH = Math.max(0.001F, contentH + padPx * 2.0F);
			float outlinePx = elementOutlinePixels(style, contentScale);
			bgW += outlinePx * 2.0F;
			bgH += outlinePx * 2.0F;
			float fitTranslateX = ie.squareBackground ? (BASE_ICON_PX - visibleW) * 0.5F : 0.0F;
			float fitTranslateY = ie.squareBackground ? (BASE_ICON_PX - visibleH) * 0.5F : 0.0F;
			int textDrawX = asciiMetrics ? -ink.left : 0;
			int textDrawY = asciiMetrics ? -ink.top : 0;
			return new PendingCompositionElement(kind, idx, el, bgW, bgH, contentW, contentH, contentScale, text, false, textDrawX, textDrawY, true, fitScale, fitTranslateX, fitTranslateY);
		}

		// Unified-height rule: text/distance render at NORM_TEXT (= BASE_ICON_PX/font.lineHeight)
		// times their user-facing scale, so a slider at 1.00 produces the same content height
		// as an icon at 1.00. The BG box is also floored at the icon-equivalent height so all
		// element boxes line up vertically at the same Scale value.
		boolean textLike = "text".equals(kind) || "distance".equals(kind);
		float effectiveScale = textLike ? contentScale * NORM_TEXT : contentScale;
		float contentW = scaledLayoutPixels(ink.width(), effectiveScale);
		float contentH = scaledLayoutPixels(ink.height(), effectiveScale);
		int padRefH = textLike ? Math.max(1, font.lineHeight) : ink.height();
		float padPx = scaledPaddingPixels(padPercent, effectiveScale, padRefH);
		float bgW = Math.max(0.001F, contentW + padPx * 2.0F);
		float bgH = Math.max(0.001F, contentH + padPx * 2.0F);
		if (textLike) {
			float unifiedBgH = scaledLayoutPixels(BASE_ICON_PX, contentScale) + padPx * 2.0F;
			bgH = Math.max(bgH, unifiedBgH);
		}
		if ("icon".equals(kind) && el instanceof IconElement ie && ie.squareBackground) {
			float square = Math.max(bgW, bgH);
			bgW = square;
			bgH = square;
		}
		float outlinePx = elementOutlinePixels(style, contentScale);
		bgW += outlinePx * 2.0F;
		bgH += outlinePx * 2.0F;
		return new PendingCompositionElement(kind, idx, el, bgW, bgH, contentW, contentH, effectiveScale, text, false, -ink.left, -ink.top, false, 1.0F, 0.0F, 0.0F);
	}

	private static float elementOutlinePixels(ElementStyle style, float scale) {
		if (style == null || !style.outlineEnabled) {
			return 0.0F;
		}
		float pct = Mth.clamp(style.outlineThicknessPercent / 100.0F, 0.0F, 1.0F);
		return Math.max(0.0F, pct * 0.2F * BASE_ICON_PX * Mth.clamp(scale, 0.1F, 8.0F));
	}

	private static boolean isAsciiOnly(String text) {
		if (text == null) return true;
		for (int i = 0; i < text.length();) {
			int cp = text.codePointAt(i);
			if (cp < 0 || cp >= 128) {
				return false;
			}
			i += Character.charCount(cp);
		}
		return true;
	}

	private static boolean hasVisibleTextShadow(ElementStyle style) {
		return style == null || (style.shadowEnabled && style.shadowOpacityPercent > 0);
	}

	private static TextInkBounds measureTextInkBounds(Font font, String text, boolean includeShadow) {
		if (font == null || text == null || text.isEmpty()) {
			return new TextInkBounds(0, 0, 1, 1);
		}
		TextInkBounds bitmapBounds = measureAsciiBitmapTextInkBounds(font, text, includeShadow);
		if (bitmapBounds != null) {
			return bitmapBounds;
		}
		ScreenRectangle rawBounds = null;
		try {
			Font.PreparedText prepared = font.prepareText(text, 0.0F, 0.0F, 0xFFFFFFFF, false, 0);
			rawBounds = prepared != null ? prepared.bounds() : null;
		} catch (Throwable ignored) {
			rawBounds = null;
		}
		if (rawBounds == null) {
			int fallbackW = Math.max(1, font.width(text));
			return new TextInkBounds(0, 0, fallbackW + (includeShadow ? 1 : 0), 1 + (includeShadow ? 1 : 0));
		}
		int left = rawBounds.left();
		int top = rawBounds.top();
		int right = rawBounds.right();
		int bottom = rawBounds.bottom();
		if (includeShadow) {
			right = Math.max(right, rawBounds.right() + 1);
			bottom = Math.max(bottom, rawBounds.bottom() + 1);
		}
		return new TextInkBounds(left, top, right, bottom);
	}

	private static TextInkBounds measureAsciiBitmapTextInkBounds(Font font, String text, boolean includeShadow) {
		GlyphInkMetric[] metrics = asciiGlyphInkMetrics();
		if (metrics == null) {
			return null;
		}
		int left = Integer.MAX_VALUE;
		int top = Integer.MAX_VALUE;
		int right = Integer.MIN_VALUE;
		int bottom = Integer.MIN_VALUE;
		boolean anyVisible = false;

		for (int charOffset = 0; charOffset < text.length();) {
			int cp = text.codePointAt(charOffset);
			if (cp < 0 || cp >= metrics.length) {
				return null;
			}
			GlyphInkMetric metric = metrics[cp];
			if (metric == null) {
				return null;
			}
			if (metric.visible) {
				String prefix = text.substring(0, charOffset);
				int glyphX = font.width(prefix);
				left = Math.min(left, glyphX + metric.left);
				top = Math.min(top, metric.top);
				right = Math.max(right, glyphX + metric.right);
				bottom = Math.max(bottom, metric.bottom);
				anyVisible = true;
			}
			charOffset += Character.charCount(cp);
		}

		if (!anyVisible) {
			return new TextInkBounds(0, 0, 1, 1);
		}
		if (includeShadow) {
			right += 1;
			bottom += 1;
		}
		return new TextInkBounds(left, top, right, bottom);
	}

	private static GlyphInkMetric[] asciiGlyphInkMetrics() {
		GlyphInkMetric[] existing = ASCII_GLYPH_INK_METRICS;
		if (existing != null) {
			return existing.length == 0 ? null : existing;
		}
		synchronized (WaypointOverlayLabelRenderer.class) {
			existing = ASCII_GLYPH_INK_METRICS;
			if (existing != null) {
				return existing.length == 0 ? null : existing;
			}
			GlyphInkMetric[] loaded = loadAsciiGlyphInkMetrics();
			ASCII_GLYPH_INK_METRICS = loaded != null ? loaded : new GlyphInkMetric[0];
			return loaded;
		}
	}

	private static GlyphInkMetric[] loadAsciiGlyphInkMetrics() {
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.getResourceManager() == null) {
			return null;
		}
		try {
			java.util.Optional<Resource> resource = mc.getResourceManager().getResource(ASCII_FONT_TEXTURE);
			if (resource.isEmpty()) {
				return null;
			}
			try (InputStream in = resource.get().open(); NativeImage image = NativeImage.read(in)) {
				if (image.getWidth() < ASCII_FONT_COLUMNS * ASCII_FONT_CELL_PX || image.getHeight() < ASCII_FONT_ROWS * ASCII_FONT_CELL_PX) {
					return null;
				}
				GlyphInkMetric[] metrics = new GlyphInkMetric[256];
				for (int cp = 0; cp < metrics.length; cp++) {
					int cellX = cp % ASCII_FONT_COLUMNS * ASCII_FONT_CELL_PX;
					int cellY = cp / ASCII_FONT_COLUMNS * ASCII_FONT_CELL_PX;
					int left = ASCII_FONT_CELL_PX;
					int top = ASCII_FONT_CELL_PX;
					int right = 0;
					int bottom = 0;
					for (int y = 0; y < ASCII_FONT_CELL_PX; y++) {
						for (int x = 0; x < ASCII_FONT_CELL_PX; x++) {
							if (Byte.toUnsignedInt(image.getLuminanceOrAlpha(cellX + x, cellY + y)) > 0) {
								left = Math.min(left, x);
								top = Math.min(top, y);
								right = Math.max(right, x + 1);
								bottom = Math.max(bottom, y + 1);
							}
						}
					}
					boolean visible = right > left && bottom > top;
					metrics[cp] = visible ? new GlyphInkMetric(left, top, right, bottom, true) : new GlyphInkMetric(0, 0, 0, 0, false);
				}
				return metrics;
			}
		} catch (Throwable ignored) {
			return null;
		}
	}

	private static String textForLayoutElement(Object el, String kind, Waypoint wp, int distBlocks, double exactDistanceBlocks) {
		if ("distance".equals(kind)) {
			if (el instanceof DistanceElement de && !de.shortenDistance) {
				return formatDistanceLong(exactDistanceBlocks);
			}
			return wp != null ? wp.getDistanceLabel(distBlocks) : distBlocks + "m";
		}
		if ("text".equals(kind) && el instanceof TextElement te) {
			return resolveTextEl(te, wp);
		}
		if ("icon".equals(kind) && el instanceof IconElement ie) {
			String letter = wp != null ? wp.getFirstLetterOrW() : "W";
			if (letter == null || letter.isEmpty()) {
				letter = "W";
			}
			return ie.capitalizeInitial ? letter.toUpperCase(Locale.ROOT) : letter;
		}
		return "";
	}

	private static float scaledLayoutPixels(int rawPx, float contentScale) {
		return Math.max(0.001F, Math.max(1, rawPx) * Mth.clamp(contentScale, 0.1F, 8.0F));
	}

	private static float scaledPaddingPixels(int padPercent, float contentScale, int contentUnitPx) {
		float scale = Mth.clamp(contentScale, 0.1F, 8.0F);
		return Math.max(0.0F, (Mth.clamp(padPercent, 0, 100) / 100.0F) * Math.max(1, contentUnitPx) * scale);
	}

	private static float computeAngleAlpha(AngleVisibility av, float dotProduct) {
		if (av != null && av.enabled) {
			float angleDeg = (float)Math.toDegrees(Math.acos(Mth.clamp(dotProduct, -1.0F, 1.0F)));
			if (angleDeg >= av.hideAngleDeg) {
				return 0.0F;
			} else {
				return angleDeg <= av.fadeAngleDeg ? 1.0F : 1.0F - (angleDeg - av.fadeAngleDeg) / Math.max(1.0F, av.hideAngleDeg - av.fadeAngleDeg);
			}
		} else {
			return 1.0F;
		}
	}

	private static String formatDistanceLong(double exactDistanceBlocks) {
		double d = Math.max(0.0, Double.isFinite(exactDistanceBlocks) ? exactDistanceBlocks : 0.0);
		if (d < 20.0) {
			return String.format(Locale.ROOT, "[%.1fm]", d);
		}
		return "[" + Math.round(d) + "m]";
	}

	private static float computeFacingOnlyAlpha(Object el, float dotProduct) {
		if (!getElShowOnlyWhenFacing(el)) {
			return 1.0F;
		}
		float angleDeg = (float)Math.toDegrees(Math.acos(Mth.clamp(dotProduct, -1.0F, 1.0F)));
		if (angleDeg >= LAYER_FACING_HIDE_ANGLE_DEG) {
			return 0.0F;
		}
		if (angleDeg <= LAYER_FACING_FADE_ANGLE_DEG) {
			return 1.0F;
		}
		return 1.0F - (angleDeg - LAYER_FACING_FADE_ANGLE_DEG) / Math.max(1.0F, LAYER_FACING_HIDE_ANGLE_DEG - LAYER_FACING_FADE_ANGLE_DEG);
	}

	private static int shadowArgb(ModConfig cfg, int waypointColorRgb, int textA, int shadowOpPct) {
		int a = Mth.clamp(Math.round(textA * (shadowOpPct / 100.0F)), 0, 255);
		return a << 24;
	}

	private static String resolveTextEl(TextElement te, Waypoint wp) {
		if (te.source == TextElement.Source.LITERAL) {
			return te.literalText != null ? te.literalText : "";
		} else {
			return wp != null ? wp.getBoxTextOrPositionLabel() : "Waypoint";
		}
	}

	private static void drawTextLayout(GuiGraphics g, Font font, CompositionElementLayout layout, int textArgb, int shadowArgb) {
		if (layout == null || layout.text == null || layout.text.isEmpty()) {
			return;
		}
		g.pose().pushMatrix();
		g.pose().translate(layout.drawX, layout.drawY);
		g.pose().scale(layout.contentScale, layout.contentScale);
		if (layout.fitInsideCell) {
			g.pose().translate(layout.fitTranslateX, layout.fitTranslateY);
			g.pose().scale(layout.fitScale, layout.fitScale);
		}
		drawString(g, font, layout.text, layout.textDrawX, layout.textDrawY, textArgb, shadowArgb);
		g.pose().popMatrix();
	}

	private static void fillFloatRect(GuiGraphics g, CompositionRect rect, int argb) {
		if (g == null || rect == null || rect.w <= 0.0F || rect.h <= 0.0F) {
			return;
		}
		float eps = 0.01F;
		g.pose().pushMatrix();
		g.pose().translate(rect.x - eps, rect.y - eps);
		g.pose().scale(rect.w + eps * 2.0F, rect.h + eps * 2.0F);
		g.fill(0, 0, 1, 1, argb);
		g.pose().popMatrix();
	}

	private static CompositionRect insetRect(CompositionRect rect, float inset) {
		if (rect == null || inset <= 0.0F) {
			return rect;
		}
		float ix = Math.min(inset, rect.w * 0.5F);
		float iy = Math.min(inset, rect.h * 0.5F);
		return new CompositionRect(rect.x + ix, rect.y + iy, Math.max(0.001F, rect.w - ix * 2.0F), Math.max(0.001F, rect.h - iy * 2.0F));
	}

	private static void drawRectVisualOutline(GuiGraphics g, CompositionRect rect, float thickness, int argb) {
		if (rect == null || thickness <= 0.0F || rect.w <= 0.0F || rect.h <= 0.0F) {
			return;
		}
		float tX = Math.min(thickness, rect.w * 0.5F);
		float tY = Math.min(thickness, rect.h * 0.5F);
		fillRectFloat(g, rect.x, rect.y, rect.w, tY, argb);
		fillRectFloat(g, rect.x, rect.y + rect.h - tY, rect.w, tY, argb);
		fillRectFloat(g, rect.x, rect.y + tY, tX, Math.max(0.0F, rect.h - tY * 2.0F), argb);
		fillRectFloat(g, rect.x + rect.w - tX, rect.y + tY, tX, Math.max(0.0F, rect.h - tY * 2.0F), argb);
	}

	private static void drawBlockIconLayout(GuiGraphics g, Minecraft mc, CompositionElementLayout layout, Waypoint wp, int textArgb, boolean composerPreview) {
		if (layout == null || !(layout.element instanceof IconElement ie)) {
			return;
		}
		if (ie.source == IconElement.Source.CUSTOM) {
			net.minecraft.resources.Identifier customTex = com.wwaypoints.client.label.CustomIcons.resolve(ie.customIconFile);
			if (customTex == null) {
				return;
			}
			int[] dims = com.wwaypoints.client.label.CustomIcons.pixelSize(ie.customIconFile);
			int texW = dims != null ? Math.max(1, dims[0]) : BASE_ICON_PX;
			int texH = dims != null ? Math.max(1, dims[1]) : BASE_ICON_PX;
			float fit = Math.min(BASE_ICON_PX / (float) texW, BASE_ICON_PX / (float) texH);
			int drawW = Math.max(1, Math.round(texW * fit));
			int drawH = Math.max(1, Math.round(texH * fit));
			int offX = Math.round((BASE_ICON_PX - drawW) * 0.5F);
			int offY = Math.round((BASE_ICON_PX - drawH) * 0.5F);
			g.pose().pushMatrix();
			g.pose().translate(layout.drawX, layout.drawY);
			g.pose().scale(layout.contentScale, layout.contentScale);
			g.blit(RenderPipelines.GUI_TEXTURED, customTex, offX, offY, 0.0F, 0.0F, drawW, drawH, texW, texH, texW, texH, textArgb);
			g.pose().popMatrix();
			return;
		}
		String iconId = resolveBlockIconIdForRender(ie, wp, mc, composerPreview);
		ItemStack item = WaypointIcons.stack(iconId);
		net.minecraft.resources.Identifier tex = item == null ? WaypointIcons.texture(iconId) : null;
		if (tex == null && item == null) {
			item = WaypointIcons.stack("minecraft:grass_block");
			if (item == null) {
				tex = WaypointIcons.texture("minecraft:grass_block");
			}
		}
		if (item == null && tex == null) {
			return;
		}

		g.pose().pushMatrix();
		g.pose().translate(layout.drawX, layout.drawY);
		g.pose().scale(layout.contentScale, layout.contentScale);
		if (item != null) {
			renderItemWithAlphaKeyed(g, mc, item, "icon_" + iconId, 0, 0, textArgb >>> 24 & 0xFF);
		} else {
			blitNearest(g, mc, tex, 0, 0, BASE_ICON_PX, BASE_ICON_PX, textArgb);
		}
		g.pose().popMatrix();
	}

	private static String resolveBlockIconIdForRender(IconElement icon, Waypoint wp, Minecraft mc, boolean composerPreview) {
		String iconId = icon != null ? icon.iconId : null;
		if (!WaypointIcons.isDefaultBlockIcon(iconId)) {
			return iconId != null && !iconId.isBlank() ? iconId : "minecraft:grass_block";
		}
		if (composerPreview) {
			return WaypointIcons.defaultBlockPreviewIconId();
		}
		String clumpMajority = defaultClumpBlockIconId(wp, mc);
		if (clumpMajority != null && !clumpMajority.isBlank()) {
			return clumpMajority;
		}
		String rememberedIconId = wp != null ? wp.getIconId() : null;
		if (!WaypointIcons.isDefaultBlockIcon(rememberedIconId)) {
			return rememberedIconId;
		}
		if (wp != null && wp.getPosition() != null && mc != null && mc.level != null) {
			try {
				if (!mc.level.hasChunkAt(wp.getPosition())) {
					return WaypointIcons.DEFAULT_BLOCK_ICON_ID;
				}
				Item item = mc.level.getBlockState(wp.getPosition()).getBlock().asItem();
				if (item != null && item != net.minecraft.world.item.Items.AIR) {
					Identifier id = BuiltInRegistries.ITEM.getKey(item);
					if (id != null) {
						return id.toString();
					}
				}
			} catch (Exception ignored) {
			}
		}
		return WaypointIcons.DEFAULT_BLOCK_ICON_ID;
	}

	private static String defaultClumpBlockIconId(Waypoint wp, Minecraft mc) {
		if (wp == null || wp.getType() != Waypoint.Type.CLUMP || mc == null || mc.level == null || wWaypointsClient.waypointManager == null) {
			return null;
		}
		ClumpData data = wWaypointsClient.waypointManager.getClumpData(wp.getId());
		if (data == null || data.getMembersByPos().isEmpty()) {
			return null;
		}
		Map<String, Integer> counts = new HashMap<>();
		for (ClumpData.Member member : data.getMembersByPos().values()) {
			if (member == null || member.pos() == null) {
				continue;
			}
			String id = null;
			try {
				Item item = mc.level.getBlockState(member.pos()).getBlock().asItem();
				if (item == null || item == Items.AIR) {
					continue;
				}
				Identifier itemId = item != null ? BuiltInRegistries.ITEM.getKey(item) : null;
				id = itemId != null ? itemId.toString() : null;
			} catch (Exception ignored) {
				id = null;
			}
			if (id == null || id.isBlank()) {
				continue;
			}
			counts.merge(id, 1, Integer::sum);
		}
		String best = null;
		int bestCount = -1;
		for (Map.Entry<String, Integer> entry : counts.entrySet()) {
			if (entry.getValue() > bestCount) {
				best = entry.getKey();
				bestCount = entry.getValue();
			}
		}
		return best != null ? best : "minecraft:grass_block";
	}

	public static void drawLabelComposition(
		GuiGraphics g,
		Font font,
		Minecraft mc,
		ModConfig cfg,
		LabelComposition comp,
		Waypoint wp,
		double exactDistanceBlocks,
		float alphaMul,
		float globalIconScale,
		float screenX,
		float screenY,
		float fovScaleMul,
		float angleDotProduct
	) {
		drawLabelComposition(g, font, mc, cfg, comp, wp, exactDistanceBlocks, alphaMul, globalIconScale, screenX, screenY, fovScaleMul, angleDotProduct, false);
	}

	public static void drawLabelComposition(
		GuiGraphics g,
		Font font,
		Minecraft mc,
		ModConfig cfg,
		LabelComposition comp,
		Waypoint wp,
		double exactDistanceBlocks,
		float alphaMul,
		float globalIconScale,
		float screenX,
		float screenY,
		float fovScaleMul,
		float angleDotProduct,
		boolean composerPreview
	) {
		if (comp == null || !comp.hasAnyVisible()) return;
		float userScale = Mth.clamp(globalIconScale, 0.05F, 20.0F);
		int distanceBlocks = (int)Math.round(exactDistanceBlocks);
		int waypointColor = wp != null ? wp.getColor() & 0xFFFFFF : 0xFFFFFF;
		CompositionLayout layout = layoutLabelComposition(font, cfg, comp, wp, distanceBlocks, exactDistanceBlocks);
		if (layout.elements.isEmpty()) {
			return;
		}
		// Composer-preview mode (the stylist canvas): render the label as a proportional preview
		// at its baseline content size, independent of the distance curve / tuner override / clamps.
		// fovScaleMul still carries the canvas zoom + STYLIST_CANVAS_BOOST so the canvas widget can
		// scale the whole thing for editability.
		// For non-preview (in-world) rendering, use THIS waypoint's bound preset curve so each
		// waypoint renders with its own preset's tuning regardless of which preset is "active".
		com.wwaypoints.client.label.preset.LabelPresetStore.CurveParams curve = composerPreview
			? null
			: com.wwaypoints.client.label.preset.LabelPresetStore.effectiveCurveFor(wp, cfg);
		float scale = composerPreview
			? userScale
			: computeFinalScale(userScale, exactDistanceBlocks, layout.totalH, curve);
		if (Float.isFinite(fovScaleMul) && fovScaleMul > 1.0E-6F) scale *= fovScaleMul;
		scale = Mth.clamp(scale, 0.01F, 200.0F);

		g.pose().pushMatrix();
		g.pose().scale(scale, scale);
		g.pose().translate(screenX / scale, screenY / scale);

		for (CompositionElementLayout elementLayout : layout.elements) {
			if (elementLayout != null) {
				Object el = elementLayout.element;
				float nearAlphaMul = !composerPreview && getElHideWhenNear(el) ? layerHideWhenNearAlpha(exactDistanceBlocks) : 1.0F;
				float angleAlphaMul = computeAngleAlpha(getElAngleVisibility(el), angleDotProduct) * computeFacingOnlyAlpha(el, angleDotProduct) * nearAlphaMul;
				float elAlpha = alphaMul * angleAlphaMul;
				if (elAlpha <= 0.0F) continue;
				ElementStyle style = getElStyle(el);
				int bgPercent = style != null ? style.opacityPercent : 50;
				int bgRgb = style != null && style.coloredFill
					? waypointColor
					: (style != null && style.backgroundColorMode == 1 ? style.backgroundColorRgb : 0);
				int bgA = Mth.clamp(Math.round(alphaPercentToAlpha(bgPercent, 255) * elAlpha), 0, 255);
				int textA = Mth.clamp(Math.round(255.0F * elAlpha), 0, 255);
				boolean shadow = hasVisibleTextShadow(style);
				boolean isShape = "shape".equals(elementLayout.kind);
				float elementOutline = !isShape ? elementOutlinePixels(style, elementLayout.contentScale) : 0.0F;
				if (!isShape && elementOutline > 0.0F) {
					int outlineRgb = style != null && style.coloredOutline ? waypointColor : 0xFFFFFF;
					int outlineA = Mth.clamp(Math.round(255.0F * elAlpha), 0, 255);
					drawRectVisualOutline(g, elementLayout.bgRect, elementOutline, outlineA << 24 | outlineRgb);
				}
				if (!isShape && (style == null || style.backgroundEnabled) && bgA > 0) {
					fillFloatRect(g, insetRect(elementLayout.bgRect, elementOutline), bgA << 24 | bgRgb);
				}
				int shadowOpPct = style != null ? style.shadowOpacityPercent : 70;
				int shadowArgbVal = shadow ? shadowArgb(cfg, waypointColor, textA, shadowOpPct) : 0;
				int textArgb = textA << 24 | 0xFFFFFF;
				switch (elementLayout.kind) {
					case "icon" -> {
						if (elementLayout.blockIcon) {
							drawBlockIconLayout(g, mc, elementLayout, wp, textArgb, composerPreview);
						} else {
							drawTextLayout(g, font, elementLayout, textArgb, shadowArgbVal);
						}
					}
					case "text" -> drawTextLayout(g, font, elementLayout, textArgb, shadowArgbVal);
					case "distance" -> {
						if (elementLayout.text != null && !elementLayout.text.isEmpty()) {
							float dAlpha = elAlpha;
							if (el instanceof DistanceElement de && !de.alwaysShow) {
								dAlpha = elAlpha * Mth.clamp((float)(exactDistanceBlocks - de.nearFadeBlocks) / (de.nearFadeBlocks * 0.25F + 1.0F), 0.0F, 1.0F);
							}
							int dtA = Mth.clamp(Math.round(255.0F * dAlpha), 0, 255);
							int dtShadow = shadow ? shadowArgb(cfg, waypointColor, dtA, shadowOpPct) : 0;
							drawTextLayout(g, font, elementLayout, dtA << 24 | 0xFFFFFF, dtShadow);
						}
					}
					case "shape" -> drawShapeLayout(g, elementLayout, elAlpha, waypointColor);
				}
			}
		}

		g.pose().popMatrix();
	}

	private static void drawShapeLayout(GuiGraphics g, CompositionElementLayout layout, float elAlpha, int waypointColor) {
		if (!(layout.element instanceof ShapeElement sh)) return;
		float bw = layout.bgRect.w;
		float bh = layout.bgRect.h;
		if (bw <= 0.0F || bh <= 0.0F) return;

		// bgRect is the rotated AABB. Recover un-rotated primitive size by swapping back for 90°/270°.
		int rotMod = ((sh.rotationDeg % 360) + 360) % 360;
		boolean rotSwap = rotMod == 90 || rotMod == 270;
		float fillW = rotSwap ? layout.contentRect.h : layout.contentRect.w;
		float fillH = rotSwap ? layout.contentRect.w : layout.contentRect.h;
		float outline = shapeOutlineThicknessPixels(sh, fillW, fillH);
		float outerW = fillW + outline * 2.0F;
		float outerH = fillH + outline * 2.0F;

		int fillA = Mth.clamp(Math.round(alphaPercentToAlpha(sh.fillOpacityPercent, 255) * elAlpha), 0, 255);
		int outlineA = sh.outlineEnabled ? Mth.clamp(Math.round(alphaPercentToAlpha(sh.outlineOpacityPercent, 255) * elAlpha), 0, 255) : 0;
		int fillRgb = sh.coloredFill ? waypointColor : 0x000000;
		int outlineRgb = sh.coloredOutline ? waypointColor : sh.outlineRgb;
		int fillArgb = (fillA << 24) | (fillRgb & 0xFFFFFF);
		int outlineArgb = (outlineA << 24) | (outlineRgb & 0xFFFFFF);

		float cx = layout.bgRect.x + bw * 0.5F;
		float cy = layout.bgRect.y + bh * 0.5F;

		g.pose().pushMatrix();
		g.pose().translate(cx, cy);
		if (sh.rotationDeg != 0) {
			g.pose().rotate((float) Math.toRadians(sh.rotationDeg));
		}

		if (outline > 0.0F && outlineA > 0 && outerW > 0.0F && outerH > 0.0F) {
			drawShapeOutsideOutline(g, sh.type, outerW, outerH, fillW, fillH, outlineArgb);
		}

		if (fillA > 0 && fillW > 0.0F && fillH > 0.0F) {
			drawShapePrimitive(g, sh.type, fillW, fillH, fillArgb);
		}

		g.pose().popMatrix();
	}

	private static float shapeOutlineThicknessPixels(ShapeElement sh, float fillW, float fillH) {
		if (sh == null || !sh.outlineEnabled || sh.outlineThicknessPercent <= 0) {
			return 0.0F;
		}
		float pct = Mth.clamp(sh.outlineThicknessPercent / 100.0F, 0.0F, 1.0F);
		return Math.max(0.0F, pct * 0.2F * Math.min(Math.max(0.0F, fillW), Math.max(0.0F, fillH)));
	}

	private static void drawShapeOutsideOutline(GuiGraphics g, ShapeElement.Type type, float w, float h, float fillW, float fillH, int argb) {
		switch (type) {
			case SQUARE -> drawRectOutsideOutline(g, w, h, fillW, fillH, argb);
			case CIRCLE, DIAMOND, TRIANGLE -> drawShapeMaskBlit(g, type, w, h, fillW, fillH, argb);
		}
	}

	private static void drawRectOutsideOutline(GuiGraphics g, float w, float h, float fillW, float fillH, int argb) {
		if (w <= 0.0F || h <= 0.0F || fillW <= 0.0F || fillH <= 0.0F) return;
		float tX = Math.max(0.0F, (w - fillW) * 0.5F);
		float tY = Math.max(0.0F, (h - fillH) * 0.5F);
		if (tX <= 0.0F && tY <= 0.0F) return;
		g.pose().pushMatrix();
		g.pose().translate(-w * 0.5F, -h * 0.5F);
		fillRectFloat(g, 0.0F, 0.0F, w, tY, argb);
		fillRectFloat(g, 0.0F, h - tY, w, tY, argb);
		fillRectFloat(g, 0.0F, tY, tX, fillH, argb);
		fillRectFloat(g, w - tX, tY, tX, fillH, argb);
		g.pose().popMatrix();
	}

	private static void fillRectFloat(GuiGraphics g, float x, float y, float w, float h, int argb) {
		if (w <= 0.0F || h <= 0.0F) return;
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(w, h);
		g.fill(0, 0, 1, 1, argb);
		g.pose().popMatrix();
	}

	private static void drawShapePrimitive(GuiGraphics g, ShapeElement.Type type, float w, float h, int argb) {
		switch (type) {
			case SQUARE -> {
				g.pose().pushMatrix();
				g.pose().translate(-w * 0.5F, -h * 0.5F);
				g.pose().scale(w, h);
				g.fill(0, 0, 1, 1, argb);
				g.pose().popMatrix();
			}
			case DIAMOND -> drawShapeMaskBlit(g, type, w, h, 0.0F, 0.0F, argb);
			case CIRCLE, TRIANGLE -> drawShapeMaskBlit(g, type, w, h, 0.0F, 0.0F, argb);
		}
	}

	private static void drawShapeMaskBlit(GuiGraphics g, ShapeElement.Type type, float w, float h, float innerW, float innerH, int argb) {
		int dw = Mth.clamp(Math.round(w * SHAPE_MASK_SUPERSAMPLE), 1, 1024);
		int dh = Mth.clamp(Math.round(h * SHAPE_MASK_SUPERSAMPLE), 1, 1024);
		float maskInnerW = innerW;
		float maskInnerH = innerH;
		if (type != ShapeElement.Type.TRIANGLE && maskInnerW > 0.0F && maskInnerH > 0.0F) {
			float overlap = 0.0F;
			maskInnerW = Math.max(0.0F, maskInnerW - overlap * 2.0F);
			maskInnerH = Math.max(0.0F, maskInnerH - overlap * 2.0F);
		}
		float resX = dw / Math.max(0.001F, w);
		float resY = dh / Math.max(0.001F, h);
		int iw = Math.max(0, Math.round(maskInnerW * resX));
		int ih = Math.max(0, Math.round(maskInnerH * resY));
		ShapeMaskTexture tex = shapeMaskTexture(type, dw, dh, iw, ih);
		if (tex == null) {
			return;
		}
		g.pose().pushMatrix();
		g.pose().translate(-w * 0.5F, -h * 0.5F);
		g.pose().scale(w / (float) dw, h / (float) dh);
		g.blit(RenderPipelines.GUI_TEXTURED, tex.id, 0, 0, 0.0F, 0.0F, dw, dh, dw, dh, dw, dh, argb);
		g.pose().popMatrix();
	}

	private static ShapeMaskTexture shapeMaskTexture(ShapeElement.Type type, int w, int h, int innerW, int innerH) {
		if (type == null || type == ShapeElement.Type.SQUARE || w <= 0 || h <= 0) {
			return null;
		}
		int clampedW = Mth.clamp(w, 1, 1024);
		int clampedH = Mth.clamp(h, 1, 1024);
		int clampedInnerW = Mth.clamp(innerW, 0, clampedW);
		int clampedInnerH = Mth.clamp(innerH, 0, clampedH);
		ShapeMaskKey key = new ShapeMaskKey(type, clampedW, clampedH, clampedInnerW, clampedInnerH);
		synchronized (SHAPE_MASK_CACHE) {
			ShapeMaskTexture cached = SHAPE_MASK_CACHE.get(key);
			if (cached != null) {
				return cached;
			}
			ShapeMaskTexture created = createShapeMaskTexture(key);
			if (created != null) {
				SHAPE_MASK_CACHE.put(key, created);
			}
			return created;
		}
	}

	private static ShapeMaskTexture createShapeMaskTexture(ShapeMaskKey key) {
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.getTextureManager() == null) {
			return null;
		}
		NativeImage image = new NativeImage(key.w, key.h, false);
		boolean outline = key.innerW > 0 && key.innerH > 0;
		float innerX = (key.w - key.innerW) * 0.5F;
		float innerY = (key.h - key.innerH) * 0.5F;
		for (int y = 0; y < key.h; y++) {
			for (int x = 0; x < key.w; x++) {
				float outerCoverage = shapePixelCoverage(key.type, x, y, 0.0F, 0.0F, key.w, key.h);
				float innerCoverage = outline ? shapePixelCoverage(key.type, x, y, innerX, innerY, key.innerW, key.innerH) : 0.0F;
				float coverage = outline && key.type == ShapeElement.Type.TRIANGLE
					? triangleOutsideStrokeCoverage(x, y, innerX, innerY, key.innerW, key.innerH, key.w, key.h)
					: (outline ? Math.max(0.0F, outerCoverage - innerCoverage) : outerCoverage);
				int a = Mth.clamp(Math.round(coverage * 255.0F), 0, 255);
				image.setPixelABGR(x, y, (a << 24) | 0x00FFFFFF);
			}
		}
		Identifier id = Identifier.fromNamespaceAndPath(
			"wwaypoints",
			"dynamic/shape_mask/" + key.type.name().toLowerCase(Locale.ROOT) + "_" + key.w + "x" + key.h + "_" + key.innerW + "x" + key.innerH
		);
		DynamicTexture texture = new DynamicTexture(() -> "wwaypoints shape mask " + key, image);
		mc.getTextureManager().register(id, texture);
		return new ShapeMaskTexture(id, texture);
	}

	private static float shapePixelCoverage(ShapeElement.Type type, int px, int py, float x, float y, float w, float h) {
		if (w <= 0.0F || h <= 0.0F) {
			return 0.0F;
		}
		final int samples = 4;
		int inside = 0;
		for (int sy = 0; sy < samples; sy++) {
			for (int sx = 0; sx < samples; sx++) {
				float sampleX = px + (sx + 0.5F) / samples;
				float sampleY = py + (sy + 0.5F) / samples;
				if (shapeContains(type, sampleX - x, sampleY - y, w, h)) {
					inside++;
				}
			}
		}
		return inside / (float)(samples * samples);
	}

	private static float triangleOutsideStrokeCoverage(int px, int py, float x, float y, float w, float h, float outerW, float outerH) {
		if (w <= 0.0F || h <= 0.0F) {
			return 0.0F;
		}
		float stroke = Math.max(0.0F, Math.min(Math.max(0.0F, (outerW - w) * 0.5F), Math.max(0.0F, (outerH - h) * 0.5F)));
		if (stroke <= 0.0F) {
			return 0.0F;
		}
		float ax = x + w * 0.5F;
		float ay = y;
		float bx = x + w;
		float by = y + h;
		float cx = x;
		float cy = y + h;
		final int samples = 4;
		int covered = 0;
		for (int sy = 0; sy < samples; sy++) {
			for (int sx = 0; sx < samples; sx++) {
				float sampleX = px + (sx + 0.5F) / samples;
				float sampleY = py + (sy + 0.5F) / samples;
				if (shapeContains(ShapeElement.Type.TRIANGLE, sampleX - x, sampleY - y, w, h)) {
					continue;
				}
				float dist = Math.min(
					pointSegmentDistance(sampleX, sampleY, ax, ay, bx, by),
					Math.min(pointSegmentDistance(sampleX, sampleY, bx, by, cx, cy), pointSegmentDistance(sampleX, sampleY, cx, cy, ax, ay))
				);
				if (dist <= stroke) {
					covered++;
				}
			}
		}
		return covered / (float)(samples * samples);
	}

	private static float pointSegmentDistance(float px, float py, float ax, float ay, float bx, float by) {
		float vx = bx - ax;
		float vy = by - ay;
		float len2 = vx * vx + vy * vy;
		if (len2 <= 1.0E-6F) {
			return (float)Math.hypot(px - ax, py - ay);
		}
		float t = ((px - ax) * vx + (py - ay) * vy) / len2;
		t = Mth.clamp(t, 0.0F, 1.0F);
		float dx = px - (ax + vx * t);
		float dy = py - (ay + vy * t);
		return (float)Math.hypot(dx, dy);
	}

	private static boolean shapeContains(ShapeElement.Type type, float x, float y, float w, float h) {
		if (x < 0.0F || x > w || y < 0.0F || y > h) {
			return false;
		}
		switch (type) {
			case CIRCLE -> {
				float rx = Math.max(0.0001F, w * 0.5F);
				float ry = Math.max(0.0001F, h * 0.5F);
				float nx = (x - w * 0.5F) / rx;
				float ny = (y - h * 0.5F) / ry;
				return nx * nx + ny * ny <= 1.0F;
			}
			case DIAMOND -> {
				float rx = Math.max(0.0001F, w * 0.5F);
				float ry = Math.max(0.0001F, h * 0.5F);
				return Math.abs(x - w * 0.5F) / rx + Math.abs(y - h * 0.5F) / ry <= 1.0F;
			}
			case TRIANGLE -> {
				float t = h <= 0.0F ? 0.0F : y / h;
				float half = w * 0.5F * t;
				return Math.abs(x - w * 0.5F) <= half;
			}
			default -> {
				return true;
			}
		}
	}

	private static void closeShapeMask(ShapeMaskTexture tex) {
		if (tex == null || tex.texture == null) {
			return;
		}
		try {
			tex.texture.close();
		} catch (Throwable ignored) {
		}
	}

	private record ShapeMaskKey(ShapeElement.Type type, int w, int h, int innerW, int innerH) {
	}

	private record ShapeMaskTexture(Identifier id, DynamicTexture texture) {
	}
}
