package com.wwaypoints;

import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.screen.WaypointListScreen;
import com.wwaypoints.client.screen.WaypointListScreen.CreatePreset;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.GroupData;
import com.wwaypoints.client.FolderData;
import com.wwaypoints.client.WaypointStorage;
import com.wwaypoints.client.WaypointWorldRenderer;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.ConfigStorage;
import com.wwaypoints.client.ModPaths;
import com.wwaypoints.client.ClumpData;
import com.wwaypoints.client.WaypointTemplates;
import com.wwaypoints.client.WaypointIcons;
import com.wwaypoints.client.WaypointFadeDefaults;
import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.client.label.compose.LabelCompositions;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import com.wwaypoints.client.mixin.RenderSetupAccessor;
import com.wwaypoints.client.mixin.RenderTypeAccessor;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.client.renderer.rendertype.OutputTarget;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.util.Mth;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.tags.BlockTags;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import com.wwaypoints.render.WaypointOverlayLabelRenderer;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;

public class wWaypointsClient implements ClientModInitializer {
	private static final Logger LOGGER = LoggerFactory.getLogger("wWaypoints");
	private static final int DEFAULT_NORMAL_COLOR = 0xFFFFFF;
	private static final int DEFAULT_CLUMP_COLOR_OFF = 0x000000;
	private static final String DEFAULT_ICON_ID = "minecraft:grass_block";
	private static final String CHAT_ADD_COMMAND = "wwp_add";
	private static final String DEV_NOTES_TEXT =
		"Purpose: finalize a clean default label setup. Labels now support TEXT or ICON style, include overlap clipping so back labels don’t bleed through, add a full RGB color picker, add optional Color Labels backgrounds, and add group collapse markers beyond the group distance. K opens settings.";
	private static final String DEV_NOTES_TEXT_V2 =
		"Purpose: fix label rendering defaults. Labels now render in-world (xray-style) by default, support per-waypoint label types (None/Text/Icon), and the waypoint menu includes an integrated HSV picker for colors. K opens settings.";
	private static String currentWorldId = "default";
	private static String currentDimensionId = "minecraft:overworld";
	private static String activeDimensionId = "minecraft:overworld";
	private static String sessionInitialRemoteAddress;
	private static String sessionActiveRemoteAddress;
	private static boolean menuDimensionOverrideActive;
	private static ModConfig config;
	private static KeyMapping createWaypointKey;
	private static KeyMapping openWaypointMenuKey;
	private static KeyMapping openWaypointSettingsKey;
	private static KeyMapping toggleSneakKey;
	private static KeyMapping hideWaypointsKey;
	private static KeyMapping clearUnlockedKey;
	private static KeyMapping signGuiPopupToggleKey;
	private static int pendingWaylandCursorRegrabTicks;
	private static final KeyMapping.Category KEY_CATEGORY = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("wwaypoints", "wwaypoints"));
	private static final KeyMapping.Category KEY_CATEGORY_EXTRAS = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("wwaypoints", "extras"));
	
	public static final WaypointManager waypointManager = new WaypointManager();

	private static final java.util.Map<String, java.util.Set<String>> FOLDED_GROUP_IDS_BY_CONTEXT = new java.util.HashMap<>();
	private static final java.util.Map<String, java.util.Set<String>> FOLDED_FOLDER_IDS_BY_CONTEXT = new java.util.HashMap<>();
	private static final java.util.Map<String, com.wwaypoints.client.WaypointMenuNavigation.State> WAYPOINT_MENU_NAV_BY_CONTEXT = new java.util.HashMap<>();

	// Session-only cache for quick-waypoint toggles (not persisted).
	private static final java.util.Map<QuickWaypointKey, QuickWaypointSnapshot> QUICK_WAYPOINT_SESSION_CACHE = new java.util.HashMap<>();
	private static volatile boolean toggleSneakEnabled;
	private static boolean toggleSneakNormalKeyWasDown;
	private static boolean toggleSneakCancelArmed;

	private static final Random RANDOM_COLOR_RNG = new Random();

	private static final Pattern XYZ_ONLY = Pattern.compile("^\\s*([+-]?\\d+)\\s+([+-]?\\d+)\\s+([+-]?\\d+)\\s*$");
	// Require an explicit separator so we don't accidentally match things like "x2" in chat.
	private static final Pattern LABEL_X = Pattern.compile("(?i)\\bx\\s*[:=]\\s*([+-]?\\d+)");
	private static final Pattern LABEL_Y = Pattern.compile("(?i)\\by\\s*[:=]\\s*([+-]?\\d+)");
	private static final Pattern LABEL_Z = Pattern.compile("(?i)\\bz\\s*[:=]\\s*([+-]?\\d+)");
	private static final Pattern TRIPLE_INT = Pattern.compile("([+-]?\\d+)\\s*[ ,/|;]+\\s*([+-]?\\d+)\\s*[ ,/|;]+\\s*([+-]?\\d+)");
	private static final Pattern DOUBLE_INT = Pattern.compile("([+-]?\\d+)\\s*[ ,/|;]+\\s*([+-]?\\d+)");

	private static final int HOPLITE_SUPPLY_DROP_Y = 64;
	private static final int HOPLITE_SUPPLY_COLOR = 0xFFAA00;
	private static final double HOPLITE_SUPPLY_DELETE_DIST_SQ = 10.0 * 10.0;

	private static final int DEATH_WAYPOINT_COLOR = 0xC8C8C8;
	private static final double DEATH_WAYPOINT_DELETE_DIST_SQ = 5.0 * 5.0;
	private static final String LATEST_DEATH_WAYPOINT_NAME = "\u2620 Latest Death";
	private static final String OLD_DEATH_WAYPOINT_NAME = "\u2620 Old Death";
	private static final String DEFAULT_DEATH_WAYPOINT_NAME_TEMPLATE = "\u2620 <status> Death";
	private static final String DEATHS_FOLDER_NAME = "Deaths";
	private static final String DEATHS_FOLDER_ICON_ID = "minecraft:structure_void";
	private static final String DEATHS_FOLDER_ICON_ID_LEGACY = "wwaypoints:deaths_folder";
	private static final String HOPLITE_FOLDER_NAME = "Hoplite";
	private static final String HOPLITE_FOLDER_ICON_ID = "wwaypoints:autopick";
	private static final int HOPLITE_FOLDER_COLOR = 0xFF8A00;

	public static boolean isSystemDeathsFolder(Waypoint waypoint) {
		return waypoint != null
			&& waypoint.getType() == Waypoint.Type.FOLDER
			&& (DEATHS_FOLDER_ICON_ID.equals(waypoint.getIconId()) || DEATHS_FOLDER_ICON_ID_LEGACY.equals(waypoint.getIconId()));
	}

	private static boolean syncDeathsFolderInManager(WaypointManager mgr, boolean enabled) {
		if (mgr == null) {
			return false;
		}

		java.util.ArrayList<Waypoint> deaths = new java.util.ArrayList<>();
		for (Waypoint wp : mgr.getInternal()) {
			if (wp == null || wp.getType() != Waypoint.Type.NORMAL) continue;
			if (isDeathWaypointLike(wp)) {
				deaths.add(wp);
			}
		}

		Waypoint deathsFolder = null;
		for (Waypoint wp : mgr.getWaypoints()) {
			if (isSystemDeathsFolder(wp)) {
				deathsFolder = wp;
				break;
			}
		}

		if (!enabled || deaths.isEmpty()) {
			if (deathsFolder == null) {
				return false;
			}
			mgr.removeWaypoint(deathsFolder);
			return true;
		}

		boolean changed = false;
		if (deathsFolder == null) {
			deathsFolder = mgr.createEmptyFolder(DEATHS_FOLDER_NAME, DEATH_WAYPOINT_COLOR);
			deathsFolder.setIconId(DEATHS_FOLDER_ICON_ID);
			changed = true;
		} else {
			if (!DEATHS_FOLDER_ICON_ID.equals(deathsFolder.getIconId())) {
				deathsFolder.setIconId(DEATHS_FOLDER_ICON_ID);
				changed = true;
			}
			if (!DEATHS_FOLDER_NAME.equals(deathsFolder.getName())) {
				deathsFolder.setName(DEATHS_FOLDER_NAME);
				changed = true;
			}
			if ((deathsFolder.getColor() & 0xFFFFFF) != (DEATH_WAYPOINT_COLOR & 0xFFFFFF)) {
				deathsFolder.setColor(DEATH_WAYPOINT_COLOR);
				changed = true;
			}
		}

		FolderData data = mgr.getFolderData(deathsFolder.getId());
		if (data != null) {
			for (String memberId : new java.util.ArrayList<>(data.getMemberIds())) {
				if (memberId == null) continue;
				Waypoint member = mgr.getById(memberId);
				if (member == null || member.getType() != Waypoint.Type.NORMAL || !isDeathWaypointLike(member)) {
					mgr.removeWaypointFromFolder(memberId);
					changed = true;
				}
			}
		}

		for (Waypoint wp : deaths) {
			if (wp == null) continue;
			if (!deathsFolder.getId().equals(mgr.getFolderIdForWaypoint(wp.getId()))) {
				mgr.addMemberToFolder(deathsFolder, wp);
				changed = true;
			}
		}

		return changed;
	}

	private static boolean lastPlayerDead;
	private static boolean lastDeathScreenOpen;
	private static BlockPos lastAlivePos;
	private static GlobalPos lastRecordedDeathLocation;
	private static boolean pendingDeathWaypoint;
	private static long pendingDeathAtMs;
	private static BlockPos pendingDeathFallbackPos;
	private static String pendingDeathFallbackDimensionId;
	private static boolean pendingDeathCreatedFromFallback;

	private record InteractionPos(BlockPos pos, boolean targeted) {}
	private record IntMatch(int value, int start, int end) {}
	private record ParsedCoords(int x, Integer y, int z, int start, int end) {}
	private record QuickCreateContainer(String folderId, String groupId) {}

	private static final boolean AUTO_PICK_INCLUDES_START = true;
	private static final long AUTO_PICK_UPDATE_WINDOW_MS = 250L;
	private static final int AUTO_PICK_COLOR_BROWN = 0x8B5A2B;
	private static final String AUTO_PICK_CIVID = "trapper_pickaxe";
	private static final String AUTO_PICK_NAME_PREFIX = "AutoPick x";
	private static final String AUTO_PICK_WAYPOINT_ICON_ID = WaypointIcons.AUTOPICK_ICON_ID;
	private static final String AUTO_PICK_WAYPOINT_ICON_ID_LEGACY = "minecraft:wooden_pickaxe";
	private static final int AUTO_PICK_BLOCKS_MIN = 1;
	private static final int AUTO_PICK_BLOCKS_MAX = 64;

	private static String lastAutoPickWaypointId;
	private static long lastAutoPickCreatedAtMs;
	private static final double AUTO_PICK_CLOSE_DIST_SQ = 1.5 * 1.5; // ~1.5 blocks
	private static final double AUTO_PICK_CLOSE_HYSTERESIS_DIST_SQ = (1.5 * 1.2) * (1.5 * 1.2);
	private static final int AUTO_PICK_CLOSE_CONFIRM_TICKS = 6;
	private static final long AUTO_PICK_CLOSE_FADE_MS = 220L;
	private static final java.util.HashMap<String, AutoPickArrivalState> AUTO_PICK_ARRIVAL_BY_ID = new java.util.HashMap<>();

	private static boolean quickWaypointDown;
	private static long quickWaypointPressedAtMs;
	private static boolean quickWaypointHeld;
	private static long quickWaypointHoverPosLong;
	private static boolean quickWaypointHoverValid;
	private static long quickWaypointLastPaintPosLong;
	private static boolean quickWaypointHasLastPaintPos;
	private static boolean quickWaypointPaintSubtractMode;
	private static boolean quickWaypointPaintSubtractSinglesOnly;
	private static String quickWaypointPaintClumpId;
	private static boolean quickWaypointPaintOwnClump;
	private static boolean quickWaypointPaintDirty;
	private static QuickCreateContainer quickWaypointPaintContainer;
	private static boolean quickWaypointPaintAllowClumpInteraction;
	private static boolean quickWaypointTapPerformed;
	private static long quickWaypointTapPosLong;
	private static QuickWaypointTapResult quickWaypointTapResult = QuickWaypointTapResult.NONE;
	private static final BlockPos.MutableBlockPos TMP_QUICK_POS = new BlockPos.MutableBlockPos();
	private static final BlockPos.MutableBlockPos TMP_QUICK_NEIGHBOR = new BlockPos.MutableBlockPos();
	private static final int[][] NEIGHBOR_OFFSETS_6 = new int[][] {
		{0, 0, -1},
		{0, 0, 1},
		{-1, 0, 0},
		{1, 0, 0},
		{0, -1, 0},
		{0, 1, 0}
	};

	private static void log(String location, String message, Object data) {
		// Dev log removed.
	}

	public static void scheduleWaylandCursorRegrab(Minecraft client) {
		if (client == null || !isLinuxWaylandSession()) {
			return;
		}
		pendingWaylandCursorRegrabTicks = Math.max(pendingWaylandCursorRegrabTicks, 1);
	}

	private static void tickWaylandCursorRegrab(Minecraft client) {
		if (pendingWaylandCursorRegrabTicks <= 0) {
			return;
		}
		if (client == null || !isLinuxWaylandSession()) {
			pendingWaylandCursorRegrabTicks = 0;
			return;
		}
		if (client.screen != null || client.player == null || client.level == null) {
			pendingWaylandCursorRegrabTicks = 0;
			return;
		}
		pendingWaylandCursorRegrabTicks--;
		if (pendingWaylandCursorRegrabTicks > 0) {
			return;
		}
		try {
			client.mouseHandler.grabMouse();
		} catch (Throwable t) {
			LOGGER.warn("Failed to re-grab mouse after closing wWaypoints screen", t);
		}
	}

	private static boolean isLinuxWaylandSession() {
		String osName = System.getProperty("os.name", "");
		if (osName == null || !osName.toLowerCase(java.util.Locale.ROOT).contains("linux")) {
			return false;
		}
		try {
			return GLFW.glfwGetPlatform() == GLFW.GLFW_PLATFORM_WAYLAND;
		} catch (Throwable ignored) {
		}
		String sessionType = System.getenv("XDG_SESSION_TYPE");
		String waylandDisplay = System.getenv("WAYLAND_DISPLAY");
		return (sessionType != null && sessionType.equalsIgnoreCase("wayland"))
			|| (waylandDisplay != null && !waylandDisplay.isBlank());
	}

	private static final float RANDOM_HUE_MIN_DELTA = 28.0f;
	private static final float RANDOM_HUE_MIN_DELTA_2 = 16.0f;
	private static final float RANDOM_HUE_JITTER = 8.0f;

	private static final float RANDOM_GREY_V_MIN = 0.15f;
	private static final float RANDOM_GREY_V_MAX = 0.80f;
	private static final float RANDOM_GREY_MIN_V_DELTA = 0.12f;
	private static final float RANDOM_GREY_JITTER = 0.04f;
	private static final float RANDOM_CLUMP_V_MIN_CLUMPS_ONLY = 0.55f;
	private static final float RANDOM_CLUMP_V_MAX_CLUMPS_ONLY = 0.92f;

	private static float lastHue = Float.NaN;
	private static float lastHue2 = Float.NaN;
	private static float lastGreyV = Float.NaN;

	public static int pickNewWaypointColor(Waypoint.Type type) {
		ModConfig cfg = getConfig();
		ModConfig.RandomColorsMode mode = cfg != null && cfg.randomColorsMode != null ? cfg.randomColorsMode : ModConfig.RandomColorsMode.ON;
		boolean isClump = type == Waypoint.Type.CLUMP;
		if (mode == ModConfig.RandomColorsMode.OFF) {
			if (!isClump) {
				return userDefaultSingleColor(cfg);
			}
			return pickOffModeClumpGrey();
		}
		if (mode == ModConfig.RandomColorsMode.CLUMPS_ONLY && !isClump) {
			return userDefaultSingleColor(cfg);
		}
		if (mode == ModConfig.RandomColorsMode.CLUMPS_ONLY && isClump) {
			return pickClumpsOnlyClumpColor();
		}
		return pickOnModeColor(isClump);
	}

	private static int userDefaultSingleColor(ModConfig cfg) {
		if (cfg == null) {
			return DEFAULT_NORMAL_COLOR;
		}
		int rgb = cfg.labelStylistPreviewColorRgb;
		return rgb >= 0 ? (rgb & 0xFFFFFF) : DEFAULT_NORMAL_COLOR;
	}

	private static int pickOffModeClumpGrey() {
		float v = pickGreyVUnbiased();
		return net.minecraft.util.Mth.hsvToRgb(0.0f, 0.0f, v) & 0xFFFFFF;
	}

	private static float pickGreyVUnbiased() {
		float candidate = randomBetween(RANDOM_GREY_V_MIN, RANDOM_GREY_V_MAX);
		if (!Float.isNaN(lastGreyV) && Math.abs(candidate - lastGreyV) < RANDOM_GREY_MIN_V_DELTA) {
			float dir = RANDOM_COLOR_RNG.nextBoolean() ? 1.0f : -1.0f;
			candidate = lastGreyV + dir * RANDOM_GREY_MIN_V_DELTA + randomBetween(-RANDOM_GREY_JITTER, RANDOM_GREY_JITTER);
			candidate = net.minecraft.util.Mth.clamp(candidate, RANDOM_GREY_V_MIN, RANDOM_GREY_V_MAX);
			if (Math.abs(candidate - lastGreyV) < RANDOM_GREY_MIN_V_DELTA) {
				candidate = net.minecraft.util.Mth.clamp(lastGreyV - dir * RANDOM_GREY_MIN_V_DELTA, RANDOM_GREY_V_MIN, RANDOM_GREY_V_MAX);
			}
		}
		lastGreyV = candidate;
		return candidate;
	}

	private static int pickOnModeColor(boolean clump) {
		float hue = pickHueUnbiased();
		float saturation = clump ? randomBetween(0.80f, 1.00f) : randomBetween(0.45f, 0.65f);
		float value = clump ? randomBetween(0.80f, 0.95f) : randomBetween(0.90f, 1.00f);
		return net.minecraft.util.Mth.hsvToRgb(hue / 360.0f, saturation, value) & 0xFFFFFF;
	}

	private static int pickClumpsOnlyClumpColor() {
		float hue = pickHueUnbiased();
		float saturation = randomBetween(0.80f, 1.00f);
		// Extend the existing clump range downward so CLUMPS_ONLY can produce some darker colors without going near-black.
		float value = randomBetween(RANDOM_CLUMP_V_MIN_CLUMPS_ONLY, RANDOM_CLUMP_V_MAX_CLUMPS_ONLY);
		return net.minecraft.util.Mth.hsvToRgb(hue / 360.0f, saturation, value) & 0xFFFFFF;
	}

	private static float pickHueUnbiased() {
		float candidate = RANDOM_COLOR_RNG.nextFloat() * 360.0f;
		if (!Float.isNaN(lastHue)) {
			float d = angularDistanceDeg(candidate, lastHue);
			if (d < RANDOM_HUE_MIN_DELTA) {
				float dir = RANDOM_COLOR_RNG.nextBoolean() ? 1.0f : -1.0f;
				candidate = normalizeHueDeg(lastHue + dir * RANDOM_HUE_MIN_DELTA + randomBetween(-RANDOM_HUE_JITTER, RANDOM_HUE_JITTER));
			}
			if (!Float.isNaN(lastHue2)) {
				float d2 = angularDistanceDeg(candidate, lastHue2);
				if (d2 < RANDOM_HUE_MIN_DELTA_2) {
					float dir2 = RANDOM_COLOR_RNG.nextBoolean() ? 1.0f : -1.0f;
					candidate = normalizeHueDeg(candidate + dir2 * (RANDOM_HUE_MIN_DELTA_2 - d2) + randomBetween(-RANDOM_HUE_JITTER, RANDOM_HUE_JITTER));
				}
			}
			if (angularDistanceDeg(candidate, lastHue) < RANDOM_HUE_MIN_DELTA) {
				float dir = RANDOM_COLOR_RNG.nextBoolean() ? 1.0f : -1.0f;
				candidate = normalizeHueDeg(lastHue + dir * RANDOM_HUE_MIN_DELTA + randomBetween(-RANDOM_HUE_JITTER, RANDOM_HUE_JITTER));
			}
		}
		lastHue2 = lastHue;
		lastHue = candidate;
		return candidate;
	}

	private static float angularDistanceDeg(float a, float b) {
		float delta = Math.abs(a - b);
		return Math.min(delta, 360.0f - delta);
	}

	private static float normalizeHueDeg(float hue) {
		hue = hue % 360.0f;
		if (hue < 0.0f) {
			hue += 360.0f;
		}
		return hue;
	}

	private static float randomBetween(float min, float max) {
		if (max <= min) {
			return min;
		}
		return min + RANDOM_COLOR_RNG.nextFloat() * (max - min);
	}

	private static void tickToggleSneakKeybindOverrides(Minecraft client) {
		ModConfig cfg = getConfig();
		boolean enabled = cfg != null && cfg.toggleSneakImprovements && cfg.sneakKeybindOverrides;

		boolean physicalSneakDown = isPhysicalSneakKeyDown(client);
		if (client != null && client.screen != null) {
			toggleSneakCancelArmed = false;
			toggleSneakNormalKeyWasDown = physicalSneakDown;
			return;
		}
		if (!enabled || !toggleSneakEnabled) {
			toggleSneakCancelArmed = false;
			toggleSneakNormalKeyWasDown = physicalSneakDown;
			return;
		}

		if (!toggleSneakNormalKeyWasDown && physicalSneakDown) {
			toggleSneakCancelArmed = true;
		}
		if (toggleSneakNormalKeyWasDown && !physicalSneakDown && toggleSneakCancelArmed) {
			toggleSneakEnabled = false;
			toggleSneakCancelArmed = false;
			if (client != null && client.options != null && client.options.keyShift != null) {
				client.options.keyShift.setDown(false);
			}
		}
		toggleSneakNormalKeyWasDown = physicalSneakDown;
	}

	private static boolean isPhysicalSneakKeyDown(Minecraft client) {
		if (client == null || client.options == null || client.options.keyShift == null) {
			return false;
		}
		if (client.getWindow() == null) {
			return false;
		}
		try {
			InputConstants.Key key = getCurrentKeyForKeyMapping(client.options.keyShift);
			if (key == null) {
				return false;
			}
			if (key.getType() == InputConstants.Type.MOUSE) {
				int button = key.getValue();
				return button >= 0 && GLFW.glfwGetMouseButton(client.getWindow().handle(), button) == GLFW.GLFW_PRESS;
			}
			if (key.getType() == InputConstants.Type.SCANCODE) {
				return false;
			}
			int code = key.getValue();
			if (code <= 0) {
				return false;
			}
			return InputConstants.isKeyDown(client.getWindow(), code);
		} catch (Throwable ignored) {
			return false;
		}
	}

	private static InputConstants.Key getCurrentKeyForKeyMapping(KeyMapping mapping) {
		if (mapping == null) {
			return null;
		}
		try {
			String saved = mapping.saveString();
			if (saved != null && !saved.isBlank()) {
				InputConstants.Key key = InputConstants.getKey(saved);
				if (key != null) {
					return key;
				}
			}
		} catch (Throwable ignored) {
		}
		try {
			java.lang.reflect.Field f = KeyMapping.class.getDeclaredField("key");
			f.setAccessible(true);
			Object v = f.get(mapping);
			if (v instanceof InputConstants.Key k) {
				return k;
			}
		} catch (Throwable ignored) {
		}
		try {
			return mapping.getDefaultKey();
		} catch (Throwable ignored) {
			return null;
		}
	}

	private static boolean isVisuallyCrawling(Player player) {
		if (player == null) {
			return false;
		}
		try {
			return player.getPose() == Pose.SWIMMING && player.onGround() && !player.isInWater();
		} catch (Throwable ignored) {
			return false;
		}
	}

	private static void renderToggleSneakIndicator(GuiGraphics guiGraphics) {
		if (guiGraphics == null || !toggleSneakEnabled) {
			return;
		}
		ModConfig cfg = getConfig();
		ModConfig.ToggleSneakIndicatorMode indicatorMode = cfg != null && cfg.toggleSneakIndicatorMode != null
			? cfg.toggleSneakIndicatorMode
			: ModConfig.ToggleSneakIndicatorMode.OFF;
		if (cfg == null || !cfg.toggleSneakImprovements || indicatorMode == ModConfig.ToggleSneakIndicatorMode.OFF) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.player == null || mc.font == null) {
			return;
		}
		if (indicatorMode == ModConfig.ToggleSneakIndicatorMode.WHEN_CRAWLING && !isVisuallyCrawling(mc.player)) {
			return;
		}
		int w = mc.getWindow().getGuiScaledWidth();
		int h = mc.getWindow().getGuiScaledHeight();
		Component text = Component.literal("Toggle Sneak Enabled").withStyle(ChatFormatting.GRAY);
		int x = (w - mc.font.width(text)) / 2;
		int y = h - 59;
		guiGraphics.drawString(mc.font, text, x, y, 0xFF9A9A9A, false);
	}

	public static KeyMapping getCreateWaypointKey() {
		return createWaypointKey;
	}

	public static KeyMapping getOpenWaypointMenuKey() {
		return openWaypointMenuKey;
	}

	public static KeyMapping getOpenWaypointSettingsKey() {
		return openWaypointSettingsKey;
	}

	public static KeyMapping getToggleSneakKey() {
		return toggleSneakKey;
	}

	public static boolean isToggleSneakEnabled() {
		return toggleSneakEnabled;
	}

	public static boolean areToggleSneakImprovementsEnabled() {
		ModConfig cfg = getConfig();
		return cfg != null && cfg.toggleSneakImprovements;
	}

	private static final ThreadLocal<Integer> TOGGLE_SNEAK_INTERACTION_SUPPRESS_DEPTH = ThreadLocal.withInitial(() -> 0);

	public static boolean isToggleSneakInteractionSuppressed() {
		Integer depth = TOGGLE_SNEAK_INTERACTION_SUPPRESS_DEPTH.get();
		return depth != null && depth > 0;
	}

	public static void pushToggleSneakInteractionSuppression() {
		int depth = TOGGLE_SNEAK_INTERACTION_SUPPRESS_DEPTH.get();
		TOGGLE_SNEAK_INTERACTION_SUPPRESS_DEPTH.set(depth + 1);
	}

	public static void popToggleSneakInteractionSuppression() {
		int depth = TOGGLE_SNEAK_INTERACTION_SUPPRESS_DEPTH.get();
		if (depth <= 1) {
			TOGGLE_SNEAK_INTERACTION_SUPPRESS_DEPTH.set(0);
			return;
		}
		TOGGLE_SNEAK_INTERACTION_SUPPRESS_DEPTH.set(depth - 1);
	}

	public static KeyMapping getHideWaypointsKey() {
		return hideWaypointsKey;
	}

	public static KeyMapping getClearUnlockedKey() {
		return clearUnlockedKey;
	}

	public static KeyMapping getSignGuiPopupToggleKey() {
		return signGuiPopupToggleKey;
	}

	public static Component getKeybindDisplayLabel(KeyMapping mapping) {
		if (mapping == null) {
			return Component.literal("Unbound");
		}
		String saved = null;
		try {
			saved = mapping.saveString();
		} catch (Throwable ignored) {
		}
		boolean savedUnknown = saved == null
			|| saved.isBlank()
			|| "key.keyboard.unknown".equalsIgnoreCase(saved)
			|| "key.mouse.unknown".equalsIgnoreCase(saved);
		InputConstants.Key key = getCurrentKeyForKeyMapping(mapping);
		try {
			Component label = mapping.getTranslatedKeyMessage();
			String text = label != null ? label.getString().trim() : "";
			if (!savedUnknown && !text.isBlank() && !"None".equalsIgnoreCase(text) && !"Unbound".equalsIgnoreCase(text) && !"Unknown".equalsIgnoreCase(text)) {
				return label;
			}
		} catch (Throwable ignored) {
		}
		if (key == null || isUnknownKey(key)) {
			if (!savedUnknown) {
				String prettySaved = prettySavedKeyName(saved);
				if (prettySaved != null && !prettySaved.isBlank()) {
					return Component.literal(prettySaved);
				}
			}
			return Component.literal("Unbound");
		}
		try {
			Component label = key.getDisplayName();
			if (label != null && !label.getString().isBlank() && !"None".equalsIgnoreCase(label.getString().trim()) && !"Unbound".equalsIgnoreCase(label.getString().trim())) {
				return label;
			}
		} catch (Throwable ignored) {
		}
		String pretty = prettyInputKeyName(key);
		if (pretty != null && !pretty.isBlank()) {
			return Component.literal(pretty);
		}
		String prettySaved = prettySavedKeyName(saved);
		if (prettySaved != null && !prettySaved.isBlank()) {
			return Component.literal(prettySaved);
		}
		return Component.literal("Unbound");
	}

	public static InputConstants.Key resolveInputKey(net.minecraft.client.input.KeyEvent event) {
		if (event == null) {
			return null;
		}
		int keyCode = event.key();
		int scanCode = extractKeyEventScanCode(event);
		try {
			InputConstants.Key resolved = InputConstants.getKey(event);
			if (resolved != null && !isUnknownKey(resolved)) {
				return resolved;
			}
		} catch (Throwable ignored) {
		}
		if (keyCode != GLFW.GLFW_KEY_UNKNOWN) {
			return InputConstants.Type.KEYSYM.getOrCreate(keyCode);
		}
		if (scanCode >= 0) {
			try {
				return InputConstants.Type.SCANCODE.getOrCreate(scanCode);
			} catch (Throwable ignored) {
			}
		}
		return null;
	}

	public static void rebindKeyMapping(KeyMapping mapping, InputConstants.Key key) {
		if (mapping == null) {
			return;
		}
		InputConstants.Key next = key != null ? key : unknownInputKey();
		try {
			Minecraft mc = Minecraft.getInstance();
			mapping.setKey(next);
			KeyMapping.resetMapping();
			if (mc != null && mc.options != null) {
				mc.options.save();
			}
		} catch (Throwable ignored) {
		}
	}

	private static boolean isUnknownKey(InputConstants.Key key) {
		if (key == null) {
			return true;
		}
		return key.getType() == InputConstants.Type.KEYSYM && key.getValue() == GLFW.GLFW_KEY_UNKNOWN;
	}

	private static String prettyInputKeyName(InputConstants.Key key) {
		if (key == null) {
			return null;
		}
		String raw;
		try {
			raw = key.getName();
		} catch (Throwable ignored) {
			return null;
		}
		if (raw == null || raw.isBlank()) {
			return null;
		}
		String name = raw.trim();
		if (name.startsWith("key.keyboard.")) {
			name = name.substring("key.keyboard.".length());
		} else if (name.startsWith("key.mouse.")) {
			name = "mouse." + name.substring("key.mouse.".length());
		}
		name = name.replace('_', ' ').replace('.', ' ').trim();
		if (name.isBlank()) {
			return null;
		}
		String[] parts = name.split("\\s+");
		StringBuilder sb = new StringBuilder(name.length() + 4);
		for (int i = 0; i < parts.length; i++) {
			String part = parts[i];
			if (part.isEmpty()) {
				continue;
			}
			if (sb.length() > 0) {
				sb.append(' ');
			}
			if (part.length() == 1) {
				sb.append(part.toUpperCase(java.util.Locale.ROOT));
				continue;
			}
			if ("kp".equals(part) || "keypad".equals(part)) {
				sb.append("Numpad");
				continue;
			}
			if (part.length() >= 2 && part.length() <= 3 && (part.charAt(0) == 'f' || part.charAt(0) == 'F') && Character.isDigit(part.charAt(1))) {
				sb.append(part.toUpperCase(java.util.Locale.ROOT));
				continue;
			}
			sb.append(Character.toUpperCase(part.charAt(0)));
			if (part.length() > 1) {
				sb.append(part.substring(1));
			}
		}
		return sb.toString();
	}

	private static String prettySavedKeyName(String raw) {
		if (raw == null || raw.isBlank() || "key.keyboard.unknown".equalsIgnoreCase(raw) || "key.mouse.unknown".equalsIgnoreCase(raw)) {
			return null;
		}
		return prettyInputKeyName(InputConstants.getKey(raw));
	}

	private static InputConstants.Key unknownInputKey() {
		return InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_UNKNOWN);
	}

	private static int extractKeyEventScanCode(net.minecraft.client.input.KeyEvent event) {
		if (event == null) {
			return -1;
		}
		for (String methodName : new String[] { "scanCode", "scancode", "scan_code" }) {
			try {
				java.lang.reflect.Method method = event.getClass().getMethod(methodName);
				Object result = method.invoke(event);
				if (result instanceof Number number) {
					return number.intValue();
				}
			} catch (Throwable ignored) {
			}
		}
		for (String fieldName : new String[] { "scanCode", "scancode", "scan_code" }) {
			try {
				java.lang.reflect.Field field = event.getClass().getDeclaredField(fieldName);
				field.setAccessible(true);
				Object result = field.get(event);
				if (result instanceof Number number) {
					return number.intValue();
				}
			} catch (Throwable ignored) {
			}
		}
		try {
			if (event.getClass().isRecord()) {
				for (java.lang.reflect.RecordComponent component : event.getClass().getRecordComponents()) {
					if (component == null) {
						continue;
					}
					String name = component.getName();
					if (!"scanCode".equalsIgnoreCase(name) && !"scancode".equalsIgnoreCase(name) && !"scan_code".equalsIgnoreCase(name)) {
						continue;
					}
					java.lang.reflect.Method accessor = component.getAccessor();
					if (accessor == null) {
						continue;
					}
					Object result = accessor.invoke(event);
					if (result instanceof Number number) {
						return number.intValue();
					}
				}
			}
		} catch (Throwable ignored) {
		}
		return -1;
	}

	private static volatile boolean waypointsHidden;

	public static boolean areWaypointsHidden() {
		return waypointsHidden;
	}

	public static void applyConfig(ModConfig cfg) {
		if (cfg == null) {
			return;
		}
		config = cfg;
		saveConfig();
	}

	@Override
	public void onInitializeClient() {
		log("wWaypointsClient.onInitializeClient", "Client initialization started", null);

		loadStartupState();
		registerClientCommands();
		registerRenderCallbacks();
		registerBlockInteractionCallbacks();
		registerKeybinds();
		registerClientTickHandlers();
		registerChatHandlers();
		registerWorldLifecycleHandlers();
	}

	private static void loadStartupState() {
		if (config == null) {
			config = ConfigStorage.load();
		}
		// (Older destructive preset migrations intentionally removed.)
		// Targeted built-in preset retune: normalizes shipping built-in copies, then updates
		// scale-curve fields for any remaining built-in-tagged presets.
		if (config != null && !config.scaleCurvesTunedV3) {
			com.wwaypoints.client.label.preset.LabelPresetStore.retuneScaleCurvesFromBuiltIns();
			config.scaleCurvesTunedV3 = true;
			ConfigStorage.save(config);
		}
		// Install / re-tune anchor arrays on built-in-named presets (Small/Medium/Big).
		if (config != null && (!config.scaleAnchorsInstalledV1 || !config.scaleAnchorsInstalledV2)) {
			// Force re-install by clearing the user's existing anchors so the migration overwrites
			// them with the new shipping values (otherwise the "don't stomp tuning" guard skips).
			for (com.wwaypoints.client.label.preset.LabelPreset p : com.wwaypoints.client.label.preset.LabelPresetStore.myPresets()) {
				if (p == null || p.globals == null || p.name == null) continue;
				String nm = p.name.trim();
				if (nm.equalsIgnoreCase("Small") || nm.equalsIgnoreCase("Medium") || nm.equalsIgnoreCase("Big")) {
					p.globals.scaleAnchorDistances = null;
					p.globals.scaleAnchorSizes = null;
				}
			}
			com.wwaypoints.client.label.preset.LabelPresetStore.retuneScaleCurvesFromBuiltIns();
			config.scaleAnchorsInstalledV1 = true;
			config.scaleAnchorsInstalledV2 = true;
			ConfigStorage.save(config);
		}
		// Sync cfg from the active preset's stored globals so the renderer reads the latest curve
		// on startup.
		if (config != null) {
			com.wwaypoints.client.label.preset.LabelPreset defaultPreset =
				com.wwaypoints.client.label.preset.LabelPresetStore.defaultPreset();
			if (defaultPreset != null) {
				if (config.activeLabelPresetId == null || config.activeLabelPresetId.isBlank()
					|| com.wwaypoints.client.label.preset.LabelPresetStore.findById(config.activeLabelPresetId) == null) {
					config.activeLabelPresetId = defaultPreset.id;
				}
				repairDefaultLabelPresetId(config.singleWaypointDefaults, defaultPreset.id);
				repairDefaultLabelPresetId(config.clumpDefaults, defaultPreset.id);
				repairDefaultLabelPresetId(config.groupDefaults, defaultPreset.id);
			}
			com.wwaypoints.client.label.preset.LabelPreset active =
				com.wwaypoints.client.label.preset.LabelPresetStore.findById(config.activeLabelPresetId);
			if (active != null && active.globals != null) {
				com.wwaypoints.client.label.preset.LabelGlobals.copy(active.globals).applyToConfig(config);
				ConfigStorage.save(config);
			}
		}
		WaypointTemplates.load();
	}

	private static void registerClientCommands() {
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
			var addRoot = ClientCommandManager.literal(CHAT_ADD_COMMAND);

			addRoot = addRoot.then(ClientCommandManager.literal("autopick")
				.executes(ctx -> {
					Minecraft mc = Minecraft.getInstance();
					if (mc.level == null || mc.player == null) {
						return 0;
					}
					BlockPos pos = mc.player.blockPosition();
					if (waypointManager.isOccupied(pos)) {
						mc.player.displayClientMessage(Component.literal("wWaypoints: Block is already occupied by a waypoint."), true);
						return 0;
					}
					Waypoint created = waypointManager.createWaypoint(pos, "AutoPick Test", AUTO_PICK_COLOR_BROWN, autoPickIconId(), false, Waypoint.Type.NORMAL);
					created.setAutoPickWaypoint(true);
					applyHopliteAppearance(created, getConfig().hopliteAutoPickAppearance);
					created.setDeleteOnArrivalOverride(false);
					syncHopliteFolderInManager(waypointManager, true);
					saveWaypoints();
					mc.player.displayClientMessage(Component.literal("wWaypoints: Created AutoPick test waypoint."), true);
					return 1;
				})
			);

			addRoot = addRoot.then(ClientCommandManager.argument("x", IntegerArgumentType.integer())
				.then(ClientCommandManager.argument("z", IntegerArgumentType.integer())
					.executes(ctx -> {
						int x = IntegerArgumentType.getInteger(ctx, "x");
						int z = IntegerArgumentType.getInteger(ctx, "z");
						Minecraft mc = Minecraft.getInstance();
						if (mc.level == null || mc.player == null) {
							return 0;
						}
						openWaypointMenuCreateFromChatCoords(x, null, z, true);
						return 1;
					})
				)
				.then(ClientCommandManager.argument("y", IntegerArgumentType.integer())
					.then(ClientCommandManager.argument("z", IntegerArgumentType.integer())
						.executes(ctx -> {
							int x = IntegerArgumentType.getInteger(ctx, "x");
							int y = IntegerArgumentType.getInteger(ctx, "y");
							int z = IntegerArgumentType.getInteger(ctx, "z");
							openWaypointMenuCreateFromChatCoords(x, y, z, false);
							return 1;
						})
					)
				)
			);

			var addNode = dispatcher.register(addRoot);
			// Common typo alias (so "/add_add ..." still works).
			dispatcher.register(ClientCommandManager.literal("add_add").redirect(addNode));

			dispatcher.register(ClientCommandManager.literal("coords")
				.executes(ctx -> {
					Minecraft mc = Minecraft.getInstance();
					if (mc.level == null || mc.player == null) {
						return 0;
					}
					BlockPos pos = mc.player.blockPosition();
					mc.player.connection.sendChat(pos.getX() + " " + pos.getY() + " " + pos.getZ());
					return 1;
				})
				.then(ClientCommandManager.argument("player", StringArgumentType.word())
					.suggests((ctx, builder) -> {
						Minecraft mc = Minecraft.getInstance();
						if (mc != null && mc.getConnection() != null) {
							java.util.ArrayList<String> names = new java.util.ArrayList<>();
							for (var info : mc.getConnection().getOnlinePlayers()) {
								if (info == null || info.getProfile() == null) continue;
								String name = info.getProfile().name();
								if (name != null && !name.isBlank()) {
									names.add(name);
								}
							}
							names.sort(String.CASE_INSENSITIVE_ORDER);
							return SharedSuggestionProvider.suggest(names, builder);
						}
						return builder.buildFuture();
					})
					.executes(ctx -> {
						Minecraft mc = Minecraft.getInstance();
						if (mc.level == null || mc.player == null) {
							return 0;
						}
						String player = StringArgumentType.getString(ctx, "player");
						BlockPos pos = mc.player.blockPosition();
						mc.player.connection.sendCommand("msg " + player + " " + pos.getX() + " " + pos.getY() + " " + pos.getZ());
						return 1;
					})
					.then(ClientCommandManager.argument("rest", StringArgumentType.greedyString())
						.executes(ctx -> {
							sendChat(Component.literal("Usage: /coords or /coords <player>"));
							return 0;
						})
					)
				)
			);

		});
	}

	private static void registerRenderCallbacks() {
		WaypointWorldRenderer.register(waypointManager, () -> config);
		// Render after entities so we are still inside vanilla's main BufferSource lifetime (text/icon layers flush correctly).
		WorldRenderEvents.AFTER_ENTITIES.register(WaypointWorldRenderer::renderAfterEntities);
		// Labels render in screen-space HUD overlay (not world geometry).
		HudRenderCallback.EVENT.register((guiGraphics, tickDelta) -> WaypointOverlayLabelRenderer.render(guiGraphics, tickDelta, waypointManager, getConfig()));
		HudRenderCallback.EVENT.register((guiGraphics, tickDelta) -> renderToggleSneakIndicator(guiGraphics));
	}

	private static void registerBlockInteractionCallbacks() {
		UseBlockCallback.EVENT.register((player, world, hand, hitResult) -> {
			try {
				handleAutoPickUse(player, hitResult);
			} catch (Throwable ignored) {
			}
			return net.minecraft.world.InteractionResult.PASS;
		});
	}

	private static void registerKeybinds() {
		// Register keybinds
		createWaypointKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
			"key.wwaypoints.create_waypoint",
			InputConstants.Type.KEYSYM,
			GLFW.GLFW_KEY_N,
			KEY_CATEGORY
		));
		openWaypointMenuKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
			"key.wwaypoints.open_menu",
			InputConstants.Type.KEYSYM,
			GLFW.GLFW_KEY_M,
			KEY_CATEGORY
		));
		openWaypointSettingsKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
			"key.wwaypoints.open_settings",
			InputConstants.Type.KEYSYM,
			GLFW.GLFW_KEY_K,
			KEY_CATEGORY
		));
		int sneakOrder = resolveVanillaSneakOrder();
		toggleSneakKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
			"key.wwaypoints.toggle_sneak",
			InputConstants.Type.KEYSYM,
			GLFW.GLFW_KEY_UNKNOWN,
			KEY_CATEGORY_EXTRAS,
			sneakOrder
		));

		hideWaypointsKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
			"key.wwaypoints.hide_waypoints",
			InputConstants.Type.KEYSYM,
			GLFW.GLFW_KEY_UNKNOWN,
			KEY_CATEGORY
		));

		clearUnlockedKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
			"key.wwaypoints.clear_unlocked",
			InputConstants.Type.KEYSYM,
			GLFW.GLFW_KEY_MINUS,
			KEY_CATEGORY
		));
		signGuiPopupToggleKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
			"key.wwaypoints.sign_gui_popup_toggle",
			InputConstants.Type.KEYSYM,
			GLFW.GLFW_KEY_UNKNOWN,
			KEY_CATEGORY_EXTRAS
		));
	}

	private static void registerClientTickHandlers() {
		// Handle keybind presses
		ClientTickEvents.END_CLIENT_TICK.register(wWaypointsClient::tickClient);
	}

	private static void tickClient(Minecraft client) {
		tickWaylandCursorRegrab(client);
		tickWorldContext(client);
		tickServerTransferDetection(client);
		tickAutoSupplyDrops(client);
		tickDeathWaypoints(client);
		tickAutoPickWaypoints(client);
		maybeCreateDeathWaypointOnDeath(client);
		tickQuickWaypointKey(client);
		handleOpenWaypointMenuKey(client);
		handleOpenWaypointSettingsKey(client);
		handleToggleSneakKey(client);
		handleHideWaypointsKey(client);
		handleSignGuiPopupToggleKey(client);
		handleClearUnlockedKey(client);
	}

	private static void tickWorldContext(Minecraft client) {
		String dimNow = resolveDimensionId(client);
		if (dimNow != null && !dimNow.equals(currentDimensionId)) {
			currentDimensionId = dimNow;
			if (!menuDimensionOverrideActive) {
				switchActiveDimension(currentDimensionId);
			}
		}
		if (menuDimensionOverrideActive && client != null && client.screen == null) {
			clearWaypointMenuDimensionOverride(client);
		}
	}

	private static void tickQuickWaypointKey(Minecraft client) {
		// Handle create waypoint keybind (debounced + hold modes)
		if (createWaypointKey.isDown()) {
			while (createWaypointKey.consumeClick()) {
			}
			if (!quickWaypointDown) {
				beginQuickWaypointPress(client);
			} else {
				continueQuickWaypointPress(client);
			}
		} else if (quickWaypointDown) {
			finishQuickWaypointPress(client);
		}
	}

	private static void beginQuickWaypointPress(Minecraft client) {
		quickWaypointPressedAtMs = System.currentTimeMillis();
		quickWaypointDown = true;
		quickWaypointHeld = false;
		quickWaypointHoverValid = false;
		quickWaypointHasLastPaintPos = false;
		quickWaypointPaintSubtractMode = false;
		quickWaypointPaintSubtractSinglesOnly = false;
		quickWaypointPaintClumpId = null;
		quickWaypointPaintOwnClump = false;
		quickWaypointPaintDirty = false;
		quickWaypointTapPerformed = false;
		quickWaypointTapPosLong = 0L;
		quickWaypointTapResult = QuickWaypointTapResult.NONE;
		tickQuickWaypointHover(client);
		if (quickWaypointHoverValid) {
			handleInitialQuickWaypointHover(client);
		}
	}

	private static void handleInitialQuickWaypointHover(Minecraft client) {
		BlockPos hoverPos = blockPosFromLong(quickWaypointHoverPosLong);
		Waypoint clumpAt = hoverPos != null ? waypointManager.getClumpAt(hoverPos) : null;
		if (clumpAt != null
			&& clumpAt.getType() == Waypoint.Type.CLUMP
			&& !clumpAt.isLocked()
			&& waypointManager.isClumpOpen(clumpAt.getId())) {
			// Holding on an open clump should immediately enter subtract paint mode (no tap-toggle).
			quickWaypointTapPerformed = true;
			quickWaypointTapPosLong = quickWaypointHoverPosLong;
			quickWaypointTapResult = QuickWaypointTapResult.NONE;
			enterQuickWaypointPaintMode(client, false, false);
			return;
		}
		quickWaypointTapResult = safeHandleQuickWaypointTap(client, hoverPos);
		quickWaypointTapPerformed = true;
		quickWaypointTapPosLong = quickWaypointHoverPosLong;
	}

	private static void continueQuickWaypointPress(Minecraft client) {
		tickQuickWaypointHover(client);
		if (!quickWaypointTapPerformed && quickWaypointHoverValid) {
			quickWaypointTapResult = safeHandleQuickWaypointTap(client, blockPosFromLong(quickWaypointHoverPosLong));
			quickWaypointTapPerformed = true;
			quickWaypointTapPosLong = quickWaypointHoverPosLong;
		}

		if (!quickWaypointHeld) {
			maybeEnterQuickWaypointPaintModeOnMove(client);
			return;
		}
		try {
			tickQuickWaypointPaintSession(client);
		} catch (Throwable t) {
			LOGGER.error("Quick waypoint paint tick failed", t);
			resetQuickWaypointHoldState();
		}
	}

	private static void maybeEnterQuickWaypointPaintModeOnMove(Minecraft client) {
		// If the user moves their standing/targeted block while holding, assume they want to paint immediately.
		if (!quickWaypointTapPerformed || !quickWaypointHoverValid || quickWaypointHoverPosLong == quickWaypointTapPosLong) {
			return;
		}
		boolean forceAdd = quickWaypointTapResult == QuickWaypointTapResult.CREATED_NORMAL
			|| quickWaypointTapResult == QuickWaypointTapResult.RESTORED_NORMAL
			|| quickWaypointTapResult == QuickWaypointTapResult.ADDED_TO_CLUMP
			|| quickWaypointTapResult == QuickWaypointTapResult.MOVED_INTO_CLUMP;
		enterQuickWaypointPaintMode(client, forceAdd, true);
	}

	private static void finishQuickWaypointPress(Minecraft client) {
		tickQuickWaypointHover(client);
		if (!quickWaypointHeld) {
			// If we never got a valid hover while the key was down, fall back to the old behavior on release.
			if (!quickWaypointTapPerformed && quickWaypointHoverValid) {
				safeHandleQuickWaypointTap(client, blockPosFromLong(quickWaypointHoverPosLong));
			}
		} else {
			safeFinishQuickWaypointHoldSession(client);
		}
		resetQuickWaypointHoldState();
	}

	private static void handleOpenWaypointMenuKey(Minecraft client) {
		while (openWaypointMenuKey.consumeClick()) {
			if (client.player == null || client.level == null) {
				showJoinWorldFirst(client);
				continue;
			}
			try {
				openWaypointMenuFromKeybind(client);
			} catch (Exception e) {
				LOGGER.error("Exception opening screen", e);
			}
		}
	}

	private static void openWaypointMenuFromKeybind(Minecraft client) {
		// Only treat "menu dimension override" as active when the user explicitly selects a dimension in the UI.
		// Opening the menu normally should not put us into override mode.
		menuDimensionOverrideActive = false;
		currentDimensionId = resolveDimensionId(client);
		switchActiveDimension(currentDimensionId);
		try {
			waypointManager.applyWaypointMenuSortNow(client.player != null ? client.player.blockPosition() : null);
		} catch (Throwable ignored) {
		}
		InteractionPos interaction = resolveInteractionPos(client);
		BlockPos pos = interaction.pos();
		Waypoint target = pos != null ? waypointManager.getWaypointAt(pos) : null;

		WaypointListScreen screen;
		if (target != null) {
			screen = new WaypointListScreen(target.getId());
		} else if (interaction.targeted() && pos != null) {
			screen = new WaypointListScreen(null, pos);
		} else {
			screen = new WaypointListScreen(null);
		}
		client.setScreen(screen);
	}

	private static void handleOpenWaypointSettingsKey(Minecraft client) {
		while (openWaypointSettingsKey.consumeClick()) {
			if (client.player == null || client.level == null) {
				showJoinWorldFirst(client);
				continue;
			}
			try {
				Screen parent = client.screen;
				client.setScreen(new com.wwaypoints.client.screen.SettingsScreen(parent));
			} catch (Exception e) {
				LOGGER.error("Exception opening settings screen", e);
			}
		}
	}

	private static void handleToggleSneakKey(Minecraft client) {
		while (toggleSneakKey.consumeClick()) {
			boolean next = !toggleSneakEnabled;
			// Clear the normal Sneak key state so it can't fight our toggle.
			if (next && client.options != null && client.options.keyShift != null) {
				client.options.keyShift.setDown(false);
			}
			toggleSneakEnabled = next;
		}
		tickToggleSneakKeybindOverrides(client);
	}

	private static void handleHideWaypointsKey(Minecraft client) {
		while (hideWaypointsKey.consumeClick()) {
			waypointsHidden = !waypointsHidden;
			if (client.gui == null) {
				continue;
			}
			int threshold = Math.max(0, getConfig().hideWaypointsDistanceThreshold);
			Component msg = waypointsHidden
				? (threshold <= 0
					? Component.literal("Hiding all waypoints")
					: Component.literal("Hiding waypoints " + threshold + "+ blocks away"))
				: Component.literal("Showing waypoints");
			showActionbarStyleFeedback(client, msg);
		}
	}

	private static void handleSignGuiPopupToggleKey(Minecraft client) {
		while (signGuiPopupToggleKey.consumeClick()) {
			ModConfig cfg = getConfig();
			if (cfg == null) {
				continue;
			}
			cfg.signGuiPopup = !cfg.signGuiPopup;
			saveConfig();
			if (client.gui != null) {
				showActionbarStyleFeedback(client, Component.literal("Sign GUI Popup: " + (cfg.signGuiPopup ? "ON" : "OFF")));
			}
		}
	}

	private static void showActionbarStyleFeedback(Minecraft client, Component msg) {
		Component styled = msg.copy().withStyle(ChatFormatting.GRAY).withStyle(ChatFormatting.ITALIC);
		// Single-line "subtitle-style" feedback (actionbar), no title/subtitle overlay.
		if (client.player != null) {
			client.player.displayClientMessage(styled, true);
		} else {
			client.gui.setOverlayMessage(styled, false);
		}
	}

	private static void handleClearUnlockedKey(Minecraft client) {
		while (clearUnlockedKey.consumeClick()) {
			if (client.player == null || client.level == null) {
				showJoinWorldFirst(client);
				continue;
			}

			Screen prev = client.screen;
			Component title = Component.literal("Clear unlocked waypoints?");
			Component desc = Component.literal("This cannot be undone.");
			client.setScreen(new ConfirmScreen(confirmed -> {
				Minecraft mc = Minecraft.getInstance();
				if (confirmed) {
					waypointManager.clearUnlocked();
					saveWaypoints();
					if (mc.gui != null && mc.gui.getChat() != null) {
						mc.gui.getChat().addMessage(Component.literal("wWaypoints: Cleared unlocked waypoints."));
					}
				}
				mc.setScreen(prev);
			}, title, desc));
		}
	}

	private static void showJoinWorldFirst(Minecraft client) {
		if (client.gui != null && client.gui.getChat() != null) {
			client.gui.getChat().addMessage(Component.literal("wWaypoints: Join a world first."));
		}
	}

	private static void registerChatHandlers() {
		// Chat integration: clickable "X Y Z" creates waypoint locally via intercepted command
		ClientSendMessageEvents.ALLOW_CHAT.register(message -> {
			return true;
		});

		ClientSendMessageEvents.ALLOW_COMMAND.register(command -> {
			String raw = command != null ? command.trim() : "";
			if (raw.startsWith("/")) {
				raw = raw.substring(1);
			}
			if (!raw.startsWith(CHAT_ADD_COMMAND)) {
				return true;
			}
			String args = raw.substring(CHAT_ADD_COMMAND.length()).trim();
			ParsedCoords coords = findCoordsInText(args);
			if (coords == null) {
				// Not a coordinate payload (e.g. subcommands like "/wwp_add autopick").
				// Allow normal command processing (including client commands).
				return true;
			}
			openWaypointMenuCreateFromChatCoords(coords.x, coords.y, coords.z, coords.y == null);
			return false;
		});

		ClientReceiveMessageEvents.ALLOW_CHAT.register((message, signedMessage, sender, params, timestamp) -> handleIncomingMessage(message, false));
		ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> handleIncomingMessage(message, overlay));
	}

	private static void registerWorldLifecycleHandlers() {
		// Load/save per world
		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> handleWorldJoin(client));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> handleWorldDisconnect());
	}

	private static void handleWorldJoin(Minecraft client) {
		String resolvedWorldId = resolveWorldId(client);
		String legacyWorldId = resolveLegacyWorldId(client);
		sessionInitialRemoteAddress = resolveRemoteAddressKey(client);
		sessionActiveRemoteAddress = sessionInitialRemoteAddress;
		currentWorldId = resolvedWorldId;
		currentDimensionId = resolveDimensionId(client);
		activeDimensionId = currentDimensionId;
		WaypointStorage.setActiveLocation(resolveWorldLocation(client, resolvedWorldId));
		LabelPresetStore.ensureLoaded();
		menuDimensionOverrideActive = false;
		clearQuickWaypointSessionCache();
		resetDeathTracking();

		migrateWorldIdsIfNeeded(client, resolvedWorldId, legacyWorldId);
		WaypointStorage.LoadResult loaded = loadCurrentWorldWaypoints(legacyWorldId);
		applyFoldedStateFromLoad(currentWorldId, currentDimensionId, loaded);
		waypointManager.replaceAll(loaded.waypoints(), loaded.clumpsById(), loaded.groupsById(), loaded.foldersById());
		sanitizeWaypointMenuNavigationForCurrentContext();
		migrateLegacyRenderThroughWallsDefaults();
		sanitizeLoadedWaypoints();
		ModConfig cfg = getConfig();
		boolean folderChanged = syncDeathsFolderInManager(waypointManager, cfg != null && cfg.deathWaypoints);
		folderChanged |= syncHopliteFolderInManager(waypointManager, true);
		if (folderChanged) {
			saveWaypoints();
		}
		// Persist any on-load cleanup (e.g., removing legacy trap entries).
		saveWaypoints();
	}

	private static void migrateWorldIdsIfNeeded(Minecraft client, String resolvedWorldId, String legacyWorldId) {
		if (resolvedWorldId == null || resolvedWorldId.isBlank()) {
			return;
		}
		// Migrate from legacy singleplayer id (display-name-based) to the new id (save-folder-based).
		if (legacyWorldId != null && !legacyWorldId.isBlank() && !legacyWorldId.equals(resolvedWorldId)) {
			boolean hasNewAny = WaypointStorage.hasAnyData(resolvedWorldId);
			boolean hasLegacyAny = WaypointStorage.hasAnyData(legacyWorldId);
			if (!hasNewAny && hasLegacyAny) {
				WaypointStorage.migrateWorldIdIfNeeded(legacyWorldId, resolvedWorldId);
			}
		}

		// Migration safety net: a buggy id resolver may have produced a constant "sp_." id. If it exists and
		// the new id is empty, copy it once so users don't lose data (even if it was mixed).
		if (client != null && client.getCurrentServer() == null && client.getSingleplayerServer() != null) {
			String dotId = "sp_.";
			if (!dotId.equals(resolvedWorldId) && !WaypointStorage.hasAnyData(resolvedWorldId) && WaypointStorage.hasAnyData(dotId)) {
				WaypointStorage.migrateWorldIdIfNeeded(dotId, resolvedWorldId);
			}
		}
	}

	private static WaypointStorage.LoadResult loadCurrentWorldWaypoints(String legacyWorldId) {
		WaypointStorage.LoadResult loaded = WaypointStorage.loadByDimensionId(currentWorldId, currentDimensionId);
		if (legacyWorldId != null && !legacyWorldId.isBlank() && !legacyWorldId.equals(currentWorldId)) {
			// If the new id has no data but the legacy id does, load legacy once and persist under the new id.
			WaypointStorage.DimensionKey dimKey = WaypointStorage.DimensionKey.fromId(currentDimensionId);
			boolean hasNew = WaypointStorage.hasData(currentWorldId, dimKey);
			boolean hasLegacy = WaypointStorage.hasData(legacyWorldId, dimKey);
			if (!hasNew && hasLegacy) {
				loaded = WaypointStorage.load(legacyWorldId, dimKey);
			}
		}
		return loaded;
	}

	private static void handleWorldDisconnect() {
		saveWaypoints();
		sessionInitialRemoteAddress = null;
		sessionActiveRemoteAddress = null;
		clearQuickWaypointSessionCache();
		resetDeathTracking();
		WaypointStorage.clearActiveLocation();
	}

	private static void resetDeathTracking() {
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

	private static void tickAutoSupplyDrops(Minecraft client) {
		if (client == null || client.player == null) {
			return;
		}
		ModConfig cfg = getConfig();
		if (cfg == null || !cfg.hopliteEnabled || !cfg.hopliteAutoSupplyDropWaypoints) {
			return;
		}
		if (waypointManager.getInternal().isEmpty()) {
			return;
		}
		boolean changed = false;
		double px = client.player.getX();
		double pz = client.player.getZ();
		List<Waypoint> internal = waypointManager.getInternal();
		for (int i = internal.size() - 1; i >= 0; i--) {
			Waypoint wp = internal.get(i);
			if (wp == null || !wp.isAutoSupplyDrop() || wp.getType() != Waypoint.Type.NORMAL) {
				continue;
			}
			if (wp.hasDeleteOnArrivalOverride()) {
				if (!wp.isDeleteOnArrival()) {
					continue;
				}
			} else if (!hopliteSupplyDropDeleteOnArrivalDefault()) {
				continue;
			}
			double wx = wp.getX() + 0.5;
			double wz = wp.getZ() + 0.5;
			double dx = wx - px;
			double dz = wz - pz;
			double distSq = dx * dx + dz * dz;
			double end = resolveDeleteOnArrivalFadeEndBlocks(wp, cfg);
			double endSq = end * end;
			if (distSq <= endSq) {
				waypointManager.removeWaypoint(wp);
				changed = true;
			}
		}
		if (changed) {
			saveWaypoints();
		}
	}

	private static void sanitizeLoadedWaypoints() {
		ModConfig cfg = getConfig();
		if (cfg == null) {
			return;
		}
		boolean changed = false;
		for (Waypoint wp : waypointManager.getInternal()) {
			if (wp == null) continue;
			if (wp.getDisplayMode() == Waypoint.DisplayMode.HIDDEN) {
				wp.setDisplayMode(Waypoint.DisplayMode.LABEL_ONLY);
				wp.setHidden(true);
				changed = true;
			}
		}
		if (changed) {
			saveWaypoints();
		}
	}

	private static void tickDeathWaypoints(Minecraft client) {
		if (client == null || client.player == null) {
			return;
		}
		ModConfig cfg = getConfig();
		if (cfg == null || !cfg.deathWaypoints) {
			return;
		}
		if (waypointManager.getInternal().isEmpty()) {
			return;
		}
		boolean changed = false;
		changed |= trimDeathWaypointsToLimit(waypointManager, deathWaypointLimit(cfg));
		double px = client.player.getX();
		double py = client.player.getY();
		double pz = client.player.getZ();
		List<Waypoint> internal = waypointManager.getInternal();
		for (int i = internal.size() - 1; i >= 0; i--) {
			Waypoint wp = internal.get(i);
			if (wp == null || wp.getType() != Waypoint.Type.NORMAL || !isDeathWaypointLike(wp)) {
				continue;
			}
			boolean deleteOnArrival = wp.hasDeleteOnArrivalOverride() ? wp.isDeleteOnArrival() : deathWaypointDeleteOnArrivalDefault();
			if (!deleteOnArrival) {
				continue;
			}
			double wx = wp.getX() + 0.5;
			double wy = wp.getY() + 0.5;
			double wz = wp.getZ() + 0.5;
			double dx = wx - px;
			double dy = wy - py;
			double dz = wz - pz;
			double distSq = dx * dx + dy * dy + dz * dz;
			double end = resolveDeleteOnArrivalFadeEndBlocks(wp, cfg);
			double endSq = end * end;
			if (distSq <= endSq) {
				waypointManager.removeWaypoint(wp);
				changed = true;
			}
		}
		changed |= syncDeathsFolderInManager(waypointManager, true);
		if (changed) {
			saveWaypoints();
		}
	}

	private static boolean isDeathWaypointLike(Waypoint wp) {
		if (wp == null || wp.getType() != Waypoint.Type.NORMAL) {
			return false;
		}
		if (wp.isDeathWaypoint()) {
			return true;
		}
		String n = wp.getName();
		return LATEST_DEATH_WAYPOINT_NAME.equals(n) || OLD_DEATH_WAYPOINT_NAME.equals(n);
	}

	public static void enforceDeathWaypointLimitNow() {
		ModConfig cfg = getConfig();
		if (cfg == null) {
			return;
		}
		if (currentWorldId == null) {
			return;
		}
		if (waypointManager.getInternal().isEmpty()) {
			return;
		}
		boolean changed = trimDeathWaypointsToLimit(waypointManager, deathWaypointLimit(cfg));
		changed |= syncDeathsFolderInManager(waypointManager, cfg.deathWaypoints);
		if (changed) {
			saveWaypoints();
		}
	}

	private static int deathWaypointLimit(ModConfig cfg) {
		int v = cfg != null ? cfg.deathWaypointLimit : 8;
		if (v <= 0) return 8;
		return Math.max(1, Math.min(32, v));
	}

	private static boolean trimDeathWaypointsToLimit(WaypointManager mgr, int limit) {
		if (mgr == null) {
			return false;
		}
		List<Waypoint> internal = mgr.getInternal();
		if (internal == null || internal.isEmpty()) {
			return false;
		}
		int capped = Math.max(1, Math.min(32, limit));

		java.util.ArrayList<Waypoint> deaths = new java.util.ArrayList<>();
		for (Waypoint wp : internal) {
			if (wp == null || wp.getType() != Waypoint.Type.NORMAL) continue;
			boolean isDeath = wp.isDeathWaypoint();
			if (!isDeath) {
				String n = wp.getName();
				isDeath = LATEST_DEATH_WAYPOINT_NAME.equals(n) || OLD_DEATH_WAYPOINT_NAME.equals(n);
			}
			if (isDeath) {
				deaths.add(wp);
			}
		}
		if (deaths.size() <= capped) {
			return false;
		}

		Waypoint latest = null;
		for (int i = deaths.size() - 1; i >= 0; i--) {
			Waypoint wp = deaths.get(i);
			if (wp != null && isLatestDeathWaypointName(wp.getName())) {
				latest = wp;
				break;
			}
		}
		if (latest == null) {
			latest = deaths.get(deaths.size() - 1);
		}

		java.util.LinkedHashSet<String> keepIds = new java.util.LinkedHashSet<>();
		if (latest != null) {
			keepIds.add(latest.getId());
		}
		for (int i = deaths.size() - 1; i >= 0 && keepIds.size() < capped; i--) {
			Waypoint wp = deaths.get(i);
			if (wp == null) continue;
			keepIds.add(wp.getId());
		}

		boolean changed = false;
		for (Waypoint wp : deaths) {
			if (wp == null) continue;
			if (keepIds.contains(wp.getId())) continue;
			mgr.removeWaypoint(wp);
			changed = true;
		}
		return changed;
	}

	private static double resolveDeleteOnArrivalFadeEndBlocks(Waypoint wp, ModConfig cfg) {
		if (wp == null) {
			return 0.0;
		}
		if (wp.hasLabelFadeRangeOverride()) {
			float v = wp.getLabelFadeEndBlocksOverride();
			return Double.isFinite(v) ? Math.max(0.0, v) : 0.0;
		}
		if (wp.isAutoSupplyDrop()) {
			ModConfig.HopliteAppearance a = cfg != null ? cfg.hopliteSupplyDropAppearance : null;
			Float v = a != null ? a.labelFadeEndBlocks : null;
			return v != null && Float.isFinite(v) ? Math.max(0.0, v) : WaypointFadeDefaults.HOPLITE_SUPPLY_LABEL_FADE_END_BLOCKS;
		}
		if (isDeathWaypointLike(wp)) {
			ModConfig.HopliteAppearance a = cfg != null ? cfg.deathWaypointAppearance : null;
			Float v = a != null ? a.labelFadeEndBlocks : null;
			return v != null && Float.isFinite(v) ? Math.max(0.0, v) : WaypointFadeDefaults.DEATH_LABEL_FADE_END_BLOCKS;
		}
		if (isAutoPickWaypoint(wp)) {
			ModConfig.HopliteAppearance a = cfg != null ? cfg.hopliteAutoPickAppearance : null;
			Float v = a != null ? a.labelFadeEndBlocks : null;
			return v != null && Float.isFinite(v) ? Math.max(0.0, v) : WaypointFadeDefaults.HOPLITE_AUTO_PICK_LABEL_FADE_END_BLOCKS;
		}
		return 0.0;
	}

	public static void syncDeathWaypointsHiddenStateAfterToggle(boolean enabled) {
		ModConfig cfg = getConfig();
		if (cfg == null || currentWorldId == null || currentWorldId.isBlank()) {
			return;
		}
		if (cfg.deathWaypointsAutoHiddenIds == null) {
			cfg.deathWaypointsAutoHiddenIds = new java.util.ArrayList<>();
		}

		WaypointStorage.DimensionKey activeKey = WaypointStorage.DimensionKey.fromId(activeDimensionId);
		java.util.LinkedHashSet<String> autoHidden = new java.util.LinkedHashSet<>(cfg.deathWaypointsAutoHiddenIds);
		boolean cfgChanged = false;

		boolean activeChanged = updateDeathWaypointVisibilityInManager(waypointManager, enabled, autoHidden);
		activeChanged |= syncDeathsFolderInManager(waypointManager, enabled);
		if (activeChanged) {
			saveWaypoints();
		}

		for (WaypointStorage.DimensionKey key : WaypointStorage.DimensionKey.values()) {
			if (key == null || key == activeKey) {
				continue;
			}
			if (!WaypointStorage.hasData(currentWorldId, key)) {
				continue;
			}
			WaypointStorage.LoadResult loaded = WaypointStorage.load(currentWorldId, key);
			WaypointManager mgr = new WaypointManager();
			mgr.replaceAll(loaded.waypoints(), loaded.clumpsById(), loaded.groupsById(), loaded.foldersById());
			boolean changed = updateDeathWaypointVisibilityInManager(mgr, enabled, autoHidden);
			changed |= syncDeathsFolderInManager(mgr, enabled);
			if (!changed) {
				continue;
			}
			WaypointStorage.save(
				currentWorldId,
				key,
				mgr.getInternal(),
				mgr.getClumpsByIdInternal(),
				mgr.getGroupsByIdInternal(),
				mgr.getFoldersByIdInternal(),
				loaded.foldedGroupIds(),
				loaded.foldedFolderIds(),
				loaded.waypointMenuNavStack()
			);
		}

		if (!cfg.deathWaypointsAutoHiddenIds.equals(new java.util.ArrayList<>(autoHidden))) {
			cfg.deathWaypointsAutoHiddenIds.clear();
			cfg.deathWaypointsAutoHiddenIds.addAll(autoHidden);
			cfgChanged = true;
		}
		if (cfgChanged) {
			saveConfig();
		}
	}

	private static boolean updateDeathWaypointVisibilityInManager(WaypointManager mgr, boolean enabled, java.util.LinkedHashSet<String> autoHiddenIds) {
		if (mgr == null) {
			return false;
		}
		List<Waypoint> internal = mgr.getInternal();
		if (internal == null || internal.isEmpty()) {
			return false;
		}
		boolean changed = false;
		for (Waypoint wp : internal) {
			if (wp == null || wp.getType() != Waypoint.Type.NORMAL) {
				continue;
			}
			boolean isDeath = wp.isDeathWaypoint();
			if (!isDeath) {
				String name = wp.getName();
				isDeath = LATEST_DEATH_WAYPOINT_NAME.equals(name) || OLD_DEATH_WAYPOINT_NAME.equals(name);
			}
			if (!isDeath) {
				continue;
			}

			String id = wp.getId();
			if (!enabled) {
				if (wp.getDisplayMode() == Waypoint.DisplayMode.HIDDEN) {
					wp.setDisplayMode(Waypoint.DisplayMode.LABEL_ONLY);
					changed = true;
				}
				if (!wp.isHidden()) {
					wp.setHidden(true);
					changed = true;
					if (id != null && !id.isBlank()) {
						autoHiddenIds.add(id);
					}
				}
				continue;
			}

			if (id == null || id.isBlank()) {
				continue;
			}
			if (!autoHiddenIds.contains(id)) {
				continue;
			}
			// Only unhide waypoints we auto-hid (do not override user-hidden waypoints).
			if (wp.isHidden()) {
				wp.setHidden(false);
				changed = true;
			}
			if (wp.getDisplayMode() == Waypoint.DisplayMode.HIDDEN) {
				wp.setDisplayMode(Waypoint.DisplayMode.LABEL_ONLY);
				changed = true;
			}
			autoHiddenIds.remove(id);
		}
		return changed;
	}

	private static void tickAutoPickWaypoints(Minecraft client) {
		if (client == null || client.player == null || client.level == null) {
			AUTO_PICK_ARRIVAL_BY_ID.clear();
			return;
		}
		ModConfig cfg = getConfig();
		if (cfg == null || !cfg.hopliteEnabled || !cfg.hopliteAutoPickCreatesWaypoint) {
			AUTO_PICK_ARRIVAL_BY_ID.clear();
			return;
		}
		List<Waypoint> internal = waypointManager.getInternal();
		if (internal.isEmpty()) {
			AUTO_PICK_ARRIVAL_BY_ID.clear();
			return;
		}

		long gameTick = client.level.getGameTime();
		long nowMs = System.currentTimeMillis();
		double px = client.player.getX();
		double py = client.player.getY();
		double pz = client.player.getZ();

		boolean changed = false;
		for (int i = internal.size() - 1; i >= 0; i--) {
			Waypoint wp = internal.get(i);
			if (!isAutoPickWaypoint(wp)) {
				continue;
			}
			String id = wp.getId();
			boolean deleteOnArrival = wp.hasDeleteOnArrivalOverride() ? wp.isDeleteOnArrival() : hopliteAutoPickDeleteOnArrivalDefault();
			if (!deleteOnArrival) {
				AUTO_PICK_ARRIVAL_BY_ID.remove(id);
				continue;
			}
			AutoPickArrivalState state = AUTO_PICK_ARRIVAL_BY_ID.get(id);
			if (state == null) {
				state = new AutoPickArrivalState();
				AUTO_PICK_ARRIVAL_BY_ID.put(id, state);
			}
			state.lastSeenGameTick = gameTick;

			double wx = wp.getX() + 0.5;
			double wy = wp.getY() + 0.5;
			double wz = wp.getZ() + 0.5;
			double dx = wx - px;
			double dy = wy - py;
			double dz = wz - pz;
			double distSq = dx * dx + dy * dy + dz * dz;

			double closeDist = resolveDeleteOnArrivalFadeEndBlocks(wp, cfg);
			double closeDistSq = closeDist * closeDist;
			double hystDistSq = (closeDist * 1.2) * (closeDist * 1.2);

			if (distSq <= closeDistSq) {
				if (state.insideTicks == 0) {
					state.fadeStartAtMs = nowMs;
				}
				if (state.insideTicks < AUTO_PICK_CLOSE_CONFIRM_TICKS + 8) {
					state.insideTicks++;
				}
				if (state.insideTicks >= AUTO_PICK_CLOSE_CONFIRM_TICKS) {
					waypointManager.removeWaypoint(wp);
					AUTO_PICK_ARRIVAL_BY_ID.remove(id);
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

		for (java.util.Iterator<java.util.Map.Entry<String, AutoPickArrivalState>> it = AUTO_PICK_ARRIVAL_BY_ID.entrySet().iterator(); it.hasNext(); ) {
			java.util.Map.Entry<String, AutoPickArrivalState> e = it.next();
			AutoPickArrivalState st = e.getValue();
			if (st == null || st.lastSeenGameTick != gameTick) {
				it.remove();
			}
		}

		if (changed) {
			saveWaypoints();
		}
	}

	private static void maybeCreateDeathWaypointOnDeath(Minecraft client) {
		if (client == null || client.level == null) {
			lastPlayerDead = false;
			lastDeathScreenOpen = false;
			lastAlivePos = null;
			lastRecordedDeathLocation = null;
			pendingDeathWaypoint = false;
			pendingDeathAtMs = 0L;
			pendingDeathFallbackPos = null;
			pendingDeathFallbackDimensionId = null;
			pendingDeathCreatedFromFallback = false;
			return;
		}
		ModConfig cfg = getConfig();
		boolean enabled = cfg != null && cfg.deathWaypoints;

		boolean deadNow = false;
		net.minecraft.client.player.LocalPlayer player = client.player;
		if (player == null) {
			lastPlayerDead = false;
			lastDeathScreenOpen = false;
			lastAlivePos = null;
			lastRecordedDeathLocation = null;
			pendingDeathWaypoint = false;
			pendingDeathAtMs = 0L;
			pendingDeathFallbackPos = null;
			pendingDeathFallbackDimensionId = null;
			pendingDeathCreatedFromFallback = false;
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

		boolean deathScreenNow = client.screen instanceof net.minecraft.client.gui.screens.DeathScreen;
		boolean deathEvent = (enabled && !lastPlayerDead && deadNow) || (enabled && !lastDeathScreenOpen && deathScreenNow);
		long nowMs = System.currentTimeMillis();

		// On join/rejoin, Minecraft can still have a last-death location from a previous session.
		// Don't auto-recreate a death waypoint just because it exists; only create on an actual death event.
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
			// Defer creation until the death location updates (it can lag by a few ticks and still point at the previous death).
			pendingDeathWaypoint = true;
			pendingDeathAtMs = nowMs;
			pendingDeathFallbackPos = lastAlivePos != null ? lastAlivePos : player.blockPosition();
			pendingDeathFallbackDimensionId = resolveDimensionId(client);
			pendingDeathCreatedFromFallback = false;
		}

		boolean deathLocChanged = enabled && deathLoc != null && !deathLoc.equals(lastRecordedDeathLocation);
		if (enabled && pendingDeathCreatedFromFallback && deathLocChanged) {
			// If the true death location arrives after we created a fallback waypoint, move the latest death waypoint
			// instead of creating a second one (which would resurrect previously deleted deaths as "Old Death").
			lastRecordedDeathLocation = deathLoc;
			pendingDeathCreatedFromFallback = false;
			moveLatestDeathWaypointTo(deathLoc);
		} else if (deathLocChanged && (deadNow || deathScreenNow || pendingDeathWaypoint)) {
			lastRecordedDeathLocation = deathLoc;
			pendingDeathWaypoint = false;
			pendingDeathAtMs = 0L;
			pendingDeathFallbackPos = null;
			pendingDeathFallbackDimensionId = null;
			pendingDeathCreatedFromFallback = false;
			createDeathWaypointAt(deathLoc.pos(), deathLoc.dimension().identifier().toString());
		} else if (enabled && pendingDeathWaypoint && nowMs - pendingDeathAtMs >= 1500L) {
			// Timeout fallback: create at last known alive position if the game never updates lastDeathLocation promptly.
			BlockPos pos = pendingDeathFallbackPos != null ? pendingDeathFallbackPos : player.blockPosition();
			String dim = pendingDeathFallbackDimensionId != null ? pendingDeathFallbackDimensionId : resolveDimensionId(client);
			pendingDeathWaypoint = false;
			pendingDeathAtMs = 0L;
			pendingDeathFallbackPos = null;
			pendingDeathFallbackDimensionId = null;
			pendingDeathCreatedFromFallback = true;
			createDeathWaypointAt(pos, dim);
		}

		lastPlayerDead = deadNow;
		lastDeathScreenOpen = deathScreenNow;
	}

	private static void moveLatestDeathWaypointTo(GlobalPos deathLoc) {
		if (deathLoc == null || deathLoc.pos() == null || currentWorldId == null) {
			return;
		}
		String dimId = canonicalizeDimensionId(deathLoc.dimension().identifier().toString());
		BlockPos targetPos = deathLoc.pos();

		if (dimId != null && dimId.equals(activeDimensionId)) {
			Waypoint latest = null;
			for (Waypoint wp : waypointManager.getInternal()) {
				if (wp == null || wp.getType() != Waypoint.Type.NORMAL) continue;
				if (!isDeathWaypointLike(wp)) continue;
				if (!isLatestDeathWaypointName(wp.getName())) continue;
				latest = wp;
				break;
			}
			if (latest == null) {
				return;
			}
			if (!targetPos.equals(latest.getPosition()) && waypointManager.isOccupied(targetPos)) {
				return;
			}
			latest.setPosition(targetPos);
			applyDeathWaypointStyle(latest, deathWaypointDisplayName("Latest", 1));
			syncDeathsFolderInManager(waypointManager, true);
			saveWaypoints();
			return;
		}

		WaypointStorage.LoadResult loaded = WaypointStorage.loadByDimensionId(currentWorldId, dimId);
		WaypointManager mgr = new WaypointManager();
		mgr.replaceAll(loaded.waypoints(), loaded.clumpsById(), loaded.groupsById(), loaded.foldersById());
		Waypoint latest = null;
		for (Waypoint wp : mgr.getInternal()) {
			if (wp == null || wp.getType() != Waypoint.Type.NORMAL) continue;
			if (!isDeathWaypointLike(wp)) continue;
			if (!isLatestDeathWaypointName(wp.getName())) continue;
			latest = wp;
			break;
		}
		if (latest == null) {
			return;
		}
		if (!targetPos.equals(latest.getPosition()) && mgr.isOccupied(targetPos)) {
			return;
		}
		latest.setPosition(targetPos);
		applyDeathWaypointStyle(latest, deathWaypointDisplayName("Latest", 1));
		syncDeathsFolderInManager(mgr, true);
		WaypointStorage.saveByDimensionId(
			currentWorldId,
			dimId,
			mgr.getInternal(),
			mgr.getClumpsByIdInternal(),
			mgr.getGroupsByIdInternal(),
			mgr.getFoldersByIdInternal(),
			loaded.foldedGroupIds(),
			loaded.foldedFolderIds(),
			loaded.waypointMenuNavStack()
		);
	}

	private static void createDeathWaypointAt(BlockPos pos, String dimensionIdRaw) {
		if (pos == null || currentWorldId == null) {
			return;
		}
		String dimId = dimensionIdRaw != null ? canonicalizeDimensionId(dimensionIdRaw) : activeDimensionId;

		if (dimId != null && dimId.equals(activeDimensionId)) {
			Waypoint target = null;
			Waypoint existing = waypointManager.getWaypointAt(pos);
			if (existing == null) {
				if (waypointManager.isOccupied(pos)) {
					return;
				}
				target = waypointManager.createWaypoint(pos, deathWaypointDisplayName("Latest", 1), DEATH_WAYPOINT_COLOR, DEFAULT_ICON_ID, false, Waypoint.Type.NORMAL);
			} else if (existing.getType() == Waypoint.Type.NORMAL && isDeathWaypointLike(existing)) {
				target = existing;
			} else {
				return;
			}

			renameDeathWaypointsToOld(waypointManager);
			applyDeathWaypointStyle(target, deathWaypointDisplayName("Latest", 1));
			trimDeathWaypointsToLimit(waypointManager, deathWaypointLimit(getConfig()));
			syncDeathsFolderInManager(waypointManager, true);
			saveWaypoints();
			return;
		}

		// Non-active dimension: load/modify/save in-place.
		WaypointStorage.LoadResult loaded = WaypointStorage.loadByDimensionId(currentWorldId, dimId);
		WaypointManager mgr = new WaypointManager();
		mgr.replaceAll(loaded.waypoints(), loaded.clumpsById(), loaded.groupsById(), loaded.foldersById());
		Waypoint target = null;
		Waypoint existing = mgr.getWaypointAt(pos);
		if (existing == null) {
			if (mgr.isOccupied(pos)) {
				return;
			}
			target = mgr.createWaypoint(pos, deathWaypointDisplayName("Latest", 1), DEATH_WAYPOINT_COLOR, DEFAULT_ICON_ID, false, Waypoint.Type.NORMAL);
		} else if (existing.getType() == Waypoint.Type.NORMAL && isDeathWaypointLike(existing)) {
			target = existing;
		} else {
			return;
		}

		renameDeathWaypointsToOld(mgr);
		applyDeathWaypointStyle(target, deathWaypointDisplayName("Latest", 1));
		trimDeathWaypointsToLimit(mgr, deathWaypointLimit(getConfig()));
		syncDeathsFolderInManager(mgr, true);
		WaypointStorage.saveByDimensionId(
			currentWorldId,
			dimId,
			mgr.getInternal(),
			mgr.getClumpsByIdInternal(),
			mgr.getGroupsByIdInternal(),
			mgr.getFoldersByIdInternal(),
			loaded.foldedGroupIds(),
			loaded.foldedFolderIds(),
			loaded.waypointMenuNavStack()
		);
	}

	private static boolean renameDeathWaypointsToOld(WaypointManager mgr) {
		if (mgr == null) {
			return false;
		}
		List<Waypoint> internal = mgr.getInternal();
		if (internal == null || internal.isEmpty()) {
			return false;
		}
		boolean changed = false;
		int deathNumber = 2;
		for (Waypoint wp : internal) {
			if (wp == null || wp.getType() != Waypoint.Type.NORMAL || !isDeathWaypointLike(wp)) {
				continue;
			}
			if (!wp.isDeathWaypoint()) {
				wp.setDeathWaypoint(true);
				changed = true;
			}
			String oldName = deathWaypointDisplayName("Old", deathNumber++);
			if (!oldName.equals(wp.getName())) {
				wp.setName(oldName);
				changed = true;
			}
		}
		return changed;
	}

	public static boolean isSystemHopliteFolder(Waypoint waypoint) {
		return waypoint != null
			&& waypoint.getType() == Waypoint.Type.FOLDER
			&& (HOPLITE_FOLDER_NAME.equals(waypoint.getName()) || HOPLITE_FOLDER_ICON_ID.equals(waypoint.getIconId()));
	}

	private static boolean syncHopliteFolderInManager(WaypointManager mgr, boolean enabled) {
		if (mgr == null) return false;
		java.util.ArrayList<Waypoint> hoplite = new java.util.ArrayList<>();
		for (Waypoint wp : mgr.getInternal()) {
			if (wp == null || wp.getType() != Waypoint.Type.NORMAL) continue;
			if (wp.isAutoSupplyDrop() || wp.isAutoPickWaypoint() || isAutoPickWaypoint(wp)) {
				hoplite.add(wp);
			}
		}

		Waypoint folder = null;
		for (Waypoint wp : mgr.getWaypoints()) {
			if (isSystemHopliteFolder(wp)) {
				folder = wp;
				break;
			}
		}

		if (!enabled || hoplite.isEmpty()) {
			if (folder == null) return false;
			mgr.removeWaypoint(folder);
			return true;
		}

		boolean changed = false;
		if (folder == null) {
			folder = mgr.createEmptyFolder(HOPLITE_FOLDER_NAME, HOPLITE_FOLDER_COLOR);
			folder.setIconId(HOPLITE_FOLDER_ICON_ID);
			changed = true;
		} else {
			if (!HOPLITE_FOLDER_NAME.equals(folder.getName())) {
				folder.setName(HOPLITE_FOLDER_NAME);
				changed = true;
			}
			if (!HOPLITE_FOLDER_ICON_ID.equals(folder.getIconId())) {
				folder.setIconId(HOPLITE_FOLDER_ICON_ID);
				changed = true;
			}
			if ((folder.getColor() & 0xFFFFFF) != (HOPLITE_FOLDER_COLOR & 0xFFFFFF)) {
				folder.setColor(HOPLITE_FOLDER_COLOR);
				changed = true;
			}
		}
		if (folder.hasSourcePresetId() || folder.hasLabelComposition() || folder.hasLabelGlobals()) {
			folder.clearSourcePresetId();
			folder.clearLabelComposition();
			folder.clearLabelGlobals();
			folder.setLabelType(Waypoint.LabelType.TEXT);
			changed = true;
		}

		FolderData data = mgr.getFolderData(folder.getId());
		if (data != null) {
			for (String memberId : new java.util.ArrayList<>(data.getMemberIds())) {
				if (memberId == null) continue;
				Waypoint member = mgr.getById(memberId);
				if (member == null || member.getType() != Waypoint.Type.NORMAL || !(member.isAutoSupplyDrop() || member.isAutoPickWaypoint() || isAutoPickWaypoint(member))) {
					mgr.removeWaypointFromFolder(memberId);
					changed = true;
				}
			}
		}

		for (Waypoint wp : hoplite) {
			if (wp == null) continue;
			if (!folder.getId().equals(mgr.getFolderIdForWaypoint(wp.getId()))) {
				mgr.addMemberToFolder(folder, wp);
				changed = true;
			}
		}

		return changed;
	}

	public static void syncHopliteFolderStateNow() {
		ModConfig cfg = getConfig();
		if (cfg == null || currentWorldId == null || currentWorldId.isBlank()) {
			return;
		}
		if (syncHopliteFolderInManager(waypointManager, true)) {
			saveWaypoints();
		}
	}

	private static boolean isLatestDeathWaypointName(String name) {
		return LATEST_DEATH_WAYPOINT_NAME.equals(name) || deathWaypointDisplayName("Latest", 1).equals(name);
	}

	private static String deathWaypointDisplayName(String status, int number) {
		ModConfig cfg = getConfig();
		ModConfig.HopliteAppearance a = cfg != null ? cfg.deathWaypointAppearance : null;
		String template = a != null ? a.waypointName : null;
		if (template == null || template.isBlank()) {
			template = DEFAULT_DEATH_WAYPOINT_NAME_TEMPLATE;
		}
		String resolvedStatus = status != null && !status.isBlank() ? status : "Death";
		int resolvedNumber = Math.max(1, number);
		return template
			.replace("<status>", resolvedStatus)
			.replace("<#>", Integer.toString(resolvedNumber));
	}

	private static void applyDeathWaypointStyle(Waypoint waypoint, String name) {
		if (waypoint == null) return;
		if (name != null) {
			waypoint.setName(name);
		}
		waypoint.setDeathWaypoint(true);
		waypoint.setDeleteOnArrivalOverride(deathWaypointDeleteOnArrivalDefault());

		ModConfig cfg = getConfig();
		ModConfig.HopliteAppearance a = cfg != null ? cfg.deathWaypointAppearance : ModConfig.defaultDeathWaypointAppearance();
		applyHopliteAppearance(waypoint, a);

		// Keep death waypoints label-only by design (styling is label-focused).
		waypoint.setDisplayMode(Waypoint.DisplayMode.LABEL_ONLY);
		waypoint.setRenderThroughWallsOverride(Boolean.FALSE);
		waypoint.setFillOpacityPercentOverride(0);
		waypoint.setOutlineOpacityPercentOverride(0);
	}

	private static boolean deathWaypointDeleteOnArrivalDefault() {
		ModConfig cfg = getConfig();
		return cfg == null || cfg.deathWaypointDeleteOnArrivalDefault == null || cfg.deathWaypointDeleteOnArrivalDefault;
	}

	private static boolean hopliteSupplyDropDeleteOnArrivalDefault() {
		ModConfig cfg = getConfig();
		return cfg == null || cfg.hopliteSupplyDropDeleteOnArrivalDefault == null || cfg.hopliteSupplyDropDeleteOnArrivalDefault;
	}

	private static boolean hopliteAutoPickDeleteOnArrivalDefault() {
		ModConfig cfg = getConfig();
		return cfg == null || cfg.hopliteAutoPickDeleteOnArrivalDefault == null || cfg.hopliteAutoPickDeleteOnArrivalDefault;
	}

	private static String resolveWorldId(Minecraft client) {
		if (client == null) {
			return "default";
		}
		if (client.getCurrentServer() != null) {
			String addr = client.getCurrentServer().ip;
			return addr.replaceAll("[^a-zA-Z0-9_.-]", "_");
		}
		if (client.getSingleplayerServer() != null) {
			String folder = resolveSingleplayerSaveFolderName(client);
			if (folder != null && !folder.isBlank()) {
				return ("sp_" + folder).replaceAll("[^a-zA-Z0-9_.-]", "_");
			}
			// Fallback: legacy behavior (display name).
			try {
				if (client.getSingleplayerServer().getWorldData() != null) {
					return ("sp_" + client.getSingleplayerServer().getWorldData().getLevelName()).replaceAll("[^a-zA-Z0-9_.-]", "_");
				}
			} catch (Exception ignored) {
			}
		}
		return "local";
	}

	private static WaypointStorage.WorldLocation resolveWorldLocation(Minecraft client, String resolvedWorldId) {
		String safe = ModPaths.sanitizeForFilename(resolvedWorldId);
		if (client == null) {
			return new WaypointStorage.WorldLocation(ModPaths.WorldKind.SINGLEPLAYER, safe);
		}
		if (client.getSingleplayerServer() != null) {
			String folder = resolveSingleplayerSaveFolderName(client);
			return new WaypointStorage.WorldLocation(ModPaths.WorldKind.SINGLEPLAYER, ModPaths.sanitizeForFilename(folder != null ? folder : safe));
		}
		if (client.getCurrentServer() != null) {
			Object server = client.getCurrentServer();
			if (isRealmServer(server)) {
				return new WaypointStorage.WorldLocation(ModPaths.WorldKind.REALM, safe);
			}
			return new WaypointStorage.WorldLocation(ModPaths.WorldKind.SERVER, safe);
		}
		return new WaypointStorage.WorldLocation(ModPaths.WorldKind.SINGLEPLAYER, safe);
	}

	private static void tickServerTransferDetection(Minecraft client) {
		if (client == null || client.player == null || client.level == null || client.getCurrentServer() == null) {
			return;
		}
		if (sessionInitialRemoteAddress == null || sessionInitialRemoteAddress.isBlank()) {
			return;
		}
		String liveRemote = resolveRemoteAddressKey(client);
		if (liveRemote == null || liveRemote.isBlank()) {
			return;
		}
		if (liveRemote.equals(sessionActiveRemoteAddress)) {
			return;
		}

		sessionActiveRemoteAddress = liveRemote;
		if (liveRemote.equals(sessionInitialRemoteAddress)) {
			return;
		}

		String transferWorldId = resolveTransferredServerWorldId(client, liveRemote);
		if (transferWorldId == null || transferWorldId.isBlank() || transferWorldId.equals(currentWorldId)) {
			return;
		}
		switchServerBackendWorld(client, transferWorldId);
	}

	private static String resolveRemoteAddressKey(Minecraft client) {
		try {
			if (client == null || client.getConnection() == null || client.getConnection().getConnection() == null) {
				return null;
			}
			java.net.SocketAddress address = client.getConnection().getConnection().getRemoteAddress();
			if (address instanceof java.net.InetSocketAddress inet) {
				String host = inet.getHostString();
				int port = inet.getPort();
				if (host == null || host.isBlank()) {
					java.net.InetAddress resolved = inet.getAddress();
					host = resolved != null ? resolved.getHostAddress() : null;
				}
				if (host == null || host.isBlank()) {
					return null;
				}
				return host.toLowerCase(java.util.Locale.ROOT) + ":" + port;
			}
			return address != null ? address.toString().toLowerCase(java.util.Locale.ROOT) : null;
		} catch (Throwable ignored) {
			return null;
		}
	}

	private static String resolveTransferredServerWorldId(Minecraft client, String liveRemote) {
		String base = resolveWorldId(client);
		String hash = ModPaths.shortHash(liveRemote);
		String remote = ModPaths.sanitizeForFilename(liveRemote);
		if (remote.length() > 48) {
			remote = remote.substring(0, 48);
		}
		return ModPaths.sanitizeForFilename(base + "__transfer_" + remote + "_" + hash);
	}

	private static void switchServerBackendWorld(Minecraft client, String nextWorldId) {
		if (client == null || nextWorldId == null || nextWorldId.isBlank()) {
			return;
		}
		saveWaypoints();
		currentWorldId = nextWorldId;
		currentDimensionId = resolveDimensionId(client);
		activeDimensionId = currentDimensionId;
		menuDimensionOverrideActive = false;
		WaypointStorage.setActiveLocation(new WaypointStorage.WorldLocation(ModPaths.WorldKind.SERVER, ModPaths.sanitizeForFilename(nextWorldId)));

		WaypointStorage.LoadResult loaded = WaypointStorage.loadByDimensionId(currentWorldId, currentDimensionId);
		applyFoldedStateFromLoad(currentWorldId, currentDimensionId, loaded);
		waypointManager.replaceAll(loaded.waypoints(), loaded.clumpsById(), loaded.groupsById(), loaded.foldersById());
		sanitizeWaypointMenuNavigationForCurrentContext();
		boolean resolvedPendingBlockIcons = resolvePendingBlockIconImports();
		ModConfig cfg = getConfig();
		boolean syncedSystemFolders = syncDeathsFolderInManager(waypointManager, cfg != null && cfg.deathWaypoints);
		syncedSystemFolders |= syncHopliteFolderInManager(waypointManager, true);
		if (resolvedPendingBlockIcons || syncedSystemFolders) {
			saveWaypoints();
		}
		toast("wWaypoints: Detected server transfer; switched waypoint set.");
		LOGGER.info("Detected server transfer; switched waypoint world id to {}", currentWorldId);
	}

	private static boolean isRealmServer(Object serverData) {
		if (serverData == null) return false;
		for (String fieldName : java.util.List.of("isRealm", "realm")) {
			try {
				java.lang.reflect.Field field = serverData.getClass().getDeclaredField(fieldName);
				field.setAccessible(true);
				Object value = field.get(serverData);
				if (value instanceof Boolean b && b) {
					return true;
				}
			} catch (Throwable ignored) {
			}
		}
		return false;
	}

	private static String resolveLegacyWorldId(Minecraft client) {
		if (client == null) {
			return "default";
		}
		if (client.getCurrentServer() != null) {
			String addr = client.getCurrentServer().ip;
			return addr.replaceAll("[^a-zA-Z0-9_.-]", "_");
		}
		try {
			if (client.getSingleplayerServer() != null && client.getSingleplayerServer().getWorldData() != null) {
				return ("sp_" + client.getSingleplayerServer().getWorldData().getLevelName()).replaceAll("[^a-zA-Z0-9_.-]", "_");
			}
		} catch (Exception ignored) {
		}
		return "local";
	}

	private static String resolveSingleplayerSaveFolderName(Minecraft client) {
		if (client == null || client.getSingleplayerServer() == null) {
			return null;
		}
		try {
			Path root = client.getSingleplayerServer().getWorldPath(LevelResource.ROOT);
			if (root == null) {
				return null;
			}
			// LevelResource.ROOT can resolve to "<worldDir>/." so normalize before taking file name.
			Path normalized = root.toAbsolutePath().normalize();
			Path folder = normalized.getFileName();
			if (folder == null || folder.toString().isBlank() || ".".equals(folder.toString())) {
				Path parent = normalized.getParent();
				folder = parent != null ? parent.getFileName() : null;
			}
			return folder != null ? folder.toString() : null;
		} catch (Throwable ignored) {
			return null;
		}
	}

	public static void saveWaypoints() {
		if (currentWorldId == null) {
			return;
		}
		sanitizeWaypointMenuNavigationForCurrentContext();
		String dimId = canonicalizeDimensionId(activeDimensionId);

		WaypointStorage.saveByDimensionId(
			currentWorldId,
			dimId,
			waypointManager.getInternal(),
			waypointManager.getClumpsByIdInternal(),
			waypointManager.getGroupsByIdInternal(),
			waypointManager.getFoldersByIdInternal(),
			getFoldedGroupIdsForCurrentContext(),
			getFoldedFolderIdsForCurrentContext(),
			getWaypointMenuNavigationForCurrentContext().stack()
		);
	}

	/**
	 * Reloads the currently active dimension's waypoints from disk into the live manager.
	 * Intended for client-thread use after background IO (e.g., imports).
	 */
	public static void reloadActiveDimensionWaypoints() {
		if (currentWorldId == null) {
			return;
		}
		WaypointStorage.LoadResult loaded = WaypointStorage.loadByDimensionId(currentWorldId, activeDimensionId);
		applyFoldedStateFromLoad(currentWorldId, activeDimensionId, loaded);
		waypointManager.replaceAll(loaded.waypoints(), loaded.clumpsById(), loaded.groupsById(), loaded.foldersById());
		sanitizeWaypointMenuNavigationForCurrentContext();
		boolean resolvedPendingBlockIcons = resolvePendingBlockIconImports();
		ModConfig cfg = getConfig();
		boolean syncedSystemFolders = syncDeathsFolderInManager(waypointManager, cfg != null && cfg.deathWaypoints);
		syncedSystemFolders |= syncHopliteFolderInManager(waypointManager, true);
		if (resolvedPendingBlockIcons || syncedSystemFolders) {
			saveWaypoints();
		}
	}

	public static void toast(String message) {
		if (message == null || message.isBlank()) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc == null) {
			return;
		}
		Component styled = Component.literal(message).withStyle(ChatFormatting.GRAY).withStyle(ChatFormatting.ITALIC);
		if (mc.gui != null) {
			mc.gui.setOverlayMessage(styled, false);
			if (mc.gui.getChat() != null) {
				mc.gui.getChat().addMessage(Component.literal("wWaypoints: ").append(styled));
			}
		}
		if (mc.player != null) {
			// Also show in actionbar for in-world usage.
			mc.player.displayClientMessage(styled, true);
		}
	}

	public static String createTemplateFromGroup(Waypoint group) {
		return createTemplateFromGroup(group, null);
	}

	public static String createTemplateFromGroup(Waypoint group, String desiredNameRaw) {
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.player == null || group == null || group.getType() != Waypoint.Type.GROUP) {
			return null;
		}
		GroupData data = waypointManager.getGroupData(group.getId());
		if (data == null || data.size() <= 0) {
			return null;
		}

		BlockPos anchorPos = standingWaypointPos(mc.player);
		WaypointTemplates.Facing facing = WaypointTemplates.Facing.fromPlayer(mc);

		WaypointTemplates.Template t = new WaypointTemplates.Template();
		String desired = desiredNameRaw != null ? desiredNameRaw.trim() : "";
		if (!desired.isEmpty()) {
			t.name = desired;
		} else {
			String baseName = group.getName() != null ? group.getName().trim() : "";
			baseName = stripTrailingCountSuffix(baseName);
			t.name = baseName.isEmpty() ? "Group" : baseName;
		}

		WaypointTemplates.Anchor anchor = new WaypointTemplates.Anchor();
		anchor.x = anchorPos.getX();
		anchor.y = anchorPos.getY();
		anchor.z = anchorPos.getZ();
		anchor.facing = facing;
		t.anchor = anchor;

		WaypointTemplates.Group g = new WaypointTemplates.Group();
		g.colorRgb = group.getColor() & 0xFFFFFF;
		g.hueDeg = group.getHueDeg();
		g.saturation = group.getSaturation();
		g.value = group.getValue();
		g.iconId = group.getIconId();
		g.collapsedIconId = group.getIconId();
		g.collapsed = true;
		g.displayMode = group.getDisplayMode();
		g.labelType = group.getLabelType();
		g.iconLabelMode = group.getIconLabelMode();
		g.locked = group.isLocked();
		if (group.hasRenderThroughWallsOverride()) g.renderThroughWallsOverride = group.getRenderThroughWallsOverride();
		if (group.hasOutlineOpacityPercentOverride()) g.outlineOpacityPercentOverride = group.getOutlineOpacityPercentOverride();
		if (group.hasFillOpacityPercentOverride()) g.fillOpacityPercentOverride = group.getFillOpacityPercentOverride();
		if (group.hasOutlineThicknessOverride()) g.outlineThicknessOverride = group.getOutlineThicknessOverride();
		if (group.hasIconScaleOverride()) g.iconScaleOverride = group.getIconScaleOverride();
		if (group.hasShowDistanceOverride()) g.showDistanceOverride = group.getShowDistanceOverride();
		if (group.hasLabelFadeRangeOverride()) {
			g.labelFadeStartBlocksOverride = group.getLabelFadeStartBlocksOverride();
			g.labelFadeEndBlocksOverride = group.getLabelFadeEndBlocksOverride();
		}
		g.sourcePresetId = group.getSourcePresetId();
		g.labelComposition = com.wwaypoints.client.label.compose.LabelCompositions.deepCopy(group.getLabelComposition());
		g.labelGlobals = com.wwaypoints.client.label.preset.LabelGlobals.copy(group.getLabelGlobals());
		g.pendingBlockIconResolution = group.hasPendingBlockIconResolution();
		t.group = g;

		List<WaypointTemplates.Member> members = new ArrayList<>();
		for (String memberId : data.getMemberIds()) {
			Waypoint wp = waypointManager.getById(memberId);
			if (wp == null || wp.getType() == Waypoint.Type.GROUP) {
				continue;
			}
			BlockPos p = wp.getPosition();
			WaypointTemplates.Member m = new WaypointTemplates.Member();
			m.dx = p.getX() - anchorPos.getX();
			m.dy = p.getY() - anchorPos.getY();
			m.dz = p.getZ() - anchorPos.getZ();
			m.type = wp.getType();
			m.name = wp.getName();
			m.colorRgb = wp.getColor() & 0xFFFFFF;
			m.hueDeg = wp.getHueDeg();
			m.saturation = wp.getSaturation();
			m.value = wp.getValue();
			m.iconId = wp.getIconId();
			m.displayMode = wp.getDisplayMode();
			m.labelType = wp.getLabelType();
			m.iconLabelMode = wp.getIconLabelMode();
			m.locked = wp.isLocked();
			if (wp.hasRenderThroughWallsOverride()) m.renderThroughWallsOverride = wp.getRenderThroughWallsOverride();
			if (wp.hasOutlineOpacityPercentOverride()) m.outlineOpacityPercentOverride = wp.getOutlineOpacityPercentOverride();
			if (wp.hasFillOpacityPercentOverride()) m.fillOpacityPercentOverride = wp.getFillOpacityPercentOverride();
			if (wp.hasOutlineThicknessOverride()) m.outlineThicknessOverride = wp.getOutlineThicknessOverride();
			if (wp.hasIconScaleOverride()) m.iconScaleOverride = wp.getIconScaleOverride();
			if (wp.hasShowDistanceOverride()) m.showDistanceOverride = wp.getShowDistanceOverride();
			if (wp.hasLabelFadeRangeOverride()) {
				m.labelFadeStartBlocksOverride = wp.getLabelFadeStartBlocksOverride();
				m.labelFadeEndBlocksOverride = wp.getLabelFadeEndBlocksOverride();
			}
			m.sourcePresetId = wp.getSourcePresetId();
			m.labelComposition = com.wwaypoints.client.label.compose.LabelCompositions.deepCopy(wp.getLabelComposition());
			m.labelGlobals = com.wwaypoints.client.label.preset.LabelGlobals.copy(wp.getLabelGlobals());
			m.pendingBlockIconResolution = wp.hasPendingBlockIconResolution();

			if (wp.getType() == Waypoint.Type.CLUMP) {
				ClumpData cd = waypointManager.getClumpData(wp.getId());
				if (cd != null) {
					m.clumpOpen = cd.isOpen();
					m.clumpMembers = new ArrayList<>();
					for (ClumpData.Member cm : cd.getMembersByPos().values()) {
						if (cm == null || cm.pos() == null) continue;
						WaypointTemplates.ClumpMember ctm = new WaypointTemplates.ClumpMember();
						ctm.dx = cm.pos().getX() - anchorPos.getX();
						ctm.dy = cm.pos().getY() - anchorPos.getY();
						ctm.dz = cm.pos().getZ() - anchorPos.getZ();
						ctm.name = cm.name();
						ctm.colorRgb = cm.color() & 0xFFFFFF;
						ctm.iconId = cm.iconId();
						m.clumpMembers.add(ctm);
					}
				}
			}
			members.add(m);
		}
		t.members = members;
		if (t.members.isEmpty()) {
			return null;
		}

		String finalName = WaypointTemplates.addTemplate(t);
		return finalName;
	}

	public static boolean applyTemplate(WaypointTemplates.Template template) {
		Minecraft mc = Minecraft.getInstance();
		if (!canApplyTemplate(mc, template)) {
			return false;
		}

		BlockPos applyAnchorPos = standingWaypointPos(mc.player);
		WaypointTemplates.Facing applyFacing = WaypointTemplates.Facing.fromPlayer(mc);
		int turns = WaypointTemplates.rotationDeltaQuarterTurns(template.anchor.facing, applyFacing);

		// Strict apply: if anything would overlap an existing waypoint/clump member, abort entirely.
		if (hasTemplatePlacementCollision(template, applyAnchorPos, turns)) {
			return false;
		}

		boolean applyAsFolder = false;
		Waypoint container = createTemplateContainer(template, applyAnchorPos, applyAsFolder);
		for (WaypointTemplates.Member member : template.members) {
			applyTemplateMember(container, applyAsFolder, member, applyAnchorPos, turns);
		}

		saveWaypoints();
		return true;
	}

	private static boolean canApplyTemplate(Minecraft mc, WaypointTemplates.Template template) {
		return mc != null && mc.player != null && template != null && template.anchor != null && template.group != null && template.members != null;
	}

	private static Waypoint createTemplateContainer(WaypointTemplates.Template template, BlockPos applyAnchorPos, boolean applyAsFolder) {
		String groupName = WaypointTemplates.uniqueGroupNameForApply(waypointManager, template.name);
		WaypointTemplates.Group group = template.group;
		Waypoint container = applyAsFolder
			? waypointManager.createEmptyFolder(groupName, group.colorRgb)
			: waypointManager.createEmptyGroup(groupName, applyAnchorPos, group.colorRgb);
		applyTemplateGroupStyle(container, group);
		return container;
	}

	private static void applyTemplateGroupStyle(Waypoint container, WaypointTemplates.Group group) {
		container.setColorHsv(group.hueDeg, group.saturation, group.value);
		container.setLocked(group.locked);
		Waypoint.DisplayMode displayMode = group.displayMode != null
			? group.displayMode
			: ((group.labelType != null && group.labelType == Waypoint.LabelType.NONE) ? Waypoint.DisplayMode.BLOCK_ONLY : Waypoint.DisplayMode.BOTH);
		container.setDisplayMode(displayMode);
		container.setLabelType(safeTemplateLabelType(group.labelType, group.iconLabelMode, container.getDisplayMode()));
		container.setIconLabelMode(Waypoint.IconLabelMode.BLOCK);
		String groupIcon = (group.iconId != null && !group.iconId.isBlank()) ? group.iconId : DEFAULT_ICON_ID;
		if (groupIcon != null && !groupIcon.isBlank()) {
			container.setIconId(groupIcon);
		}
		if (group.renderThroughWallsOverride != null) container.setRenderThroughWallsOverride(group.renderThroughWallsOverride);
		if (group.outlineOpacityPercentOverride != null) container.setOutlineOpacityPercentOverride(group.outlineOpacityPercentOverride);
		if (group.fillOpacityPercentOverride != null) container.setFillOpacityPercentOverride(group.fillOpacityPercentOverride);
		if (group.outlineThicknessOverride != null) container.setOutlineThicknessOverride(group.outlineThicknessOverride);
		if (group.iconScaleOverride != null) container.setIconScaleOverride(group.iconScaleOverride);
		if (group.showDistanceOverride != null) container.setShowDistanceOverride(group.showDistanceOverride);
		if (group.labelFadeStartBlocksOverride != null && group.labelFadeEndBlocksOverride != null) {
			container.setLabelFadeRangeOverride(group.labelFadeStartBlocksOverride, group.labelFadeEndBlocksOverride);
		}
		applyTemplateLabelStyle(container, group.sourcePresetId, group.labelComposition, group.labelGlobals, group.pendingBlockIconResolution);
	}

	private static void applyTemplateMember(Waypoint container, boolean applyAsFolder, WaypointTemplates.Member member, BlockPos anchorPos, int turns) {
		if (member == null) return;
		BlockPos pos = templateMemberPosition(member, anchorPos, turns);
		Waypoint.Type type = templateMemberType(member);
		if (type == Waypoint.Type.CLUMP) {
			applyTemplateClumpMember(container, applyAsFolder, member, pos, anchorPos, turns);
			return;
		}
		Waypoint waypoint = waypointManager.createWaypoint(pos, member.name != null ? member.name : "", member.colorRgb, member.iconId, member.locked, type);
		applyTemplateMemberStyle(waypoint, member);
		addTemplateWaypointToContainer(container, waypoint, applyAsFolder);
	}

	private static BlockPos templateMemberPosition(WaypointTemplates.Member member, BlockPos anchorPos, int turns) {
		BlockPos offset = new BlockPos(member.dx, member.dy, member.dz);
		BlockPos rotated = WaypointTemplates.rotateOffset(offset, turns);
		return anchorPos.offset(rotated.getX(), rotated.getY(), rotated.getZ());
	}

	private static Waypoint.Type templateMemberType(WaypointTemplates.Member member) {
		Waypoint.Type type = member.type != null ? member.type : Waypoint.Type.NORMAL;
		return type == Waypoint.Type.GROUP ? Waypoint.Type.NORMAL : type;
	}

	private static void applyTemplateClumpMember(Waypoint container, boolean applyAsFolder, WaypointTemplates.Member member, BlockPos pos, BlockPos anchorPos, int turns) {
		Waypoint waypoint = waypointManager.createWaypoint(pos, member.name != null ? member.name : "", member.colorRgb, member.iconId, member.locked, Waypoint.Type.CLUMP);
		applyTemplateMemberStyle(waypoint, member);
		ClumpData clumpData = waypointManager.getClumpData(waypoint.getId());
		if (clumpData != null) {
			applyTemplateClumpMembers(clumpData, member, pos, anchorPos, turns);
		}
		addTemplateWaypointToContainer(container, waypoint, applyAsFolder);
	}

	private static void applyTemplateMemberStyle(Waypoint waypoint, WaypointTemplates.Member member) {
		waypoint.setColorHsv(member.hueDeg, member.saturation, member.value);
		Waypoint.DisplayMode displayMode = member.displayMode != null
			? member.displayMode
			: ((member.labelType != null && member.labelType == Waypoint.LabelType.NONE) ? Waypoint.DisplayMode.BLOCK_ONLY : Waypoint.DisplayMode.BOTH);
		waypoint.setDisplayMode(displayMode);
		waypoint.setLabelType(safeTemplateLabelType(member.labelType, member.iconLabelMode, waypoint.getDisplayMode()));
		waypoint.setIconLabelMode(Waypoint.IconLabelMode.BLOCK);
		if (member.outlineOpacityPercentOverride != null) waypoint.setOutlineOpacityPercentOverride(member.outlineOpacityPercentOverride);
		if (member.fillOpacityPercentOverride != null) waypoint.setFillOpacityPercentOverride(member.fillOpacityPercentOverride);
		if (member.outlineThicknessOverride != null) waypoint.setOutlineThicknessOverride(member.outlineThicknessOverride);
		if (member.iconScaleOverride != null) waypoint.setIconScaleOverride(member.iconScaleOverride);
		if (member.showDistanceOverride != null) waypoint.setShowDistanceOverride(member.showDistanceOverride);
		if (member.renderThroughWallsOverride != null) waypoint.setRenderThroughWallsOverride(member.renderThroughWallsOverride);
		if (member.labelFadeStartBlocksOverride != null && member.labelFadeEndBlocksOverride != null) {
			waypoint.setLabelFadeRangeOverride(member.labelFadeStartBlocksOverride, member.labelFadeEndBlocksOverride);
		}
		applyTemplateLabelStyle(waypoint, member.sourcePresetId, member.labelComposition, member.labelGlobals, member.pendingBlockIconResolution);
	}

	private static Waypoint.LabelType safeTemplateLabelType(Waypoint.LabelType labelType, Waypoint.IconLabelMode iconLabelMode, Waypoint.DisplayMode displayMode) {
		Waypoint.LabelType result = labelType != null ? labelType : Waypoint.LabelType.INITIAL;
		if (result == Waypoint.LabelType.ICON && iconLabelMode == Waypoint.IconLabelMode.FIRST_LETTER) {
			result = Waypoint.LabelType.INITIAL;
		}
		if (displayMode.includesLabel() && result == Waypoint.LabelType.NONE) {
			result = Waypoint.LabelType.INITIAL;
		}
		return result;
	}

	private static void applyTemplateClumpMembers(ClumpData clumpData, WaypointTemplates.Member member, BlockPos rootPos, BlockPos anchorPos, int turns) {
		clumpData.setOpen(member.clumpOpen == null ? true : Boolean.TRUE.equals(member.clumpOpen));
		clumpData.clear();
		java.util.ArrayList<ClumpData.Member> membersToAdd = new java.util.ArrayList<>();
		boolean hasRoot = false;
		if (member.clumpMembers != null) {
			for (WaypointTemplates.ClumpMember clumpMember : member.clumpMembers) {
				if (clumpMember == null) continue;
				BlockPos memberPos = templateClumpMemberPosition(clumpMember, anchorPos, turns);
				if (rootPos.equals(memberPos)) {
					hasRoot = true;
				}
				membersToAdd.add(new ClumpData.Member(
					memberPos,
					clumpMember.name != null ? clumpMember.name : "",
					clumpMember.colorRgb,
					(clumpMember.iconId != null && !clumpMember.iconId.isBlank()) ? clumpMember.iconId : DEFAULT_ICON_ID
				));
			}
		}
		if (!hasRoot) {
			membersToAdd.add(new ClumpData.Member(rootPos, "", member.colorRgb, (member.iconId != null && !member.iconId.isBlank()) ? member.iconId : DEFAULT_ICON_ID));
		}
		for (ClumpData.Member clumpMember : membersToAdd) {
			clumpData.putMember(clumpMember);
		}
	}

	private static BlockPos templateClumpMemberPosition(WaypointTemplates.ClumpMember member, BlockPos anchorPos, int turns) {
		BlockPos offset = new BlockPos(member.dx, member.dy, member.dz);
		BlockPos rotated = WaypointTemplates.rotateOffset(offset, turns);
		return anchorPos.offset(rotated.getX(), rotated.getY(), rotated.getZ());
	}

	private static void addTemplateWaypointToContainer(Waypoint container, Waypoint waypoint, boolean applyAsFolder) {
		if (applyAsFolder) {
			waypointManager.addMemberToFolder(container, waypoint);
		} else {
			waypointManager.addMemberToGroup(container, waypoint);
		}
	}
	private static void applyTemplateLabelStyle(
		Waypoint waypoint,
		String sourcePresetId,
		com.wwaypoints.client.label.compose.LabelComposition labelComposition,
		com.wwaypoints.client.label.preset.LabelGlobals labelGlobals,
		boolean pendingBlockIconResolution
	) {
		if (waypoint == null) return;
		if (sourcePresetId != null && !sourcePresetId.isBlank()) {
			waypoint.setSourcePresetId(sourcePresetId);
			waypoint.setLabelType(Waypoint.LabelType.STYLIST);
		}
		if (labelComposition != null) {
			waypoint.setLabelComposition(com.wwaypoints.client.label.compose.LabelCompositions.deepCopy(labelComposition));
			waypoint.setLabelType(Waypoint.LabelType.STYLIST);
		}
		if (labelGlobals != null) {
			waypoint.setLabelGlobals(com.wwaypoints.client.label.preset.LabelGlobals.copy(labelGlobals));
			waypoint.setLabelType(Waypoint.LabelType.STYLIST);
		}
		waypoint.setPendingBlockIconResolution(pendingBlockIconResolution);
	}

	private static boolean hasTemplatePlacementCollision(WaypointTemplates.Template template, BlockPos applyAnchorPos, int turns) {
		if (template == null || applyAnchorPos == null || template.members == null) {
			return true;
		}
		java.util.HashSet<BlockPos> plannedBlocks = new java.util.HashSet<>();

		for (WaypointTemplates.Member m : template.members) {
			if (m == null) continue;
			BlockPos off = new BlockPos(m.dx, m.dy, m.dz);
			BlockPos rotated = WaypointTemplates.rotateOffset(off, turns);
			BlockPos pos = applyAnchorPos.offset(rotated.getX(), rotated.getY(), rotated.getZ());

			Waypoint.Type type = m.type != null ? m.type : Waypoint.Type.NORMAL;
			if (type == Waypoint.Type.GROUP) type = Waypoint.Type.NORMAL;

			if (type != Waypoint.Type.CLUMP) {
				if (!plannedBlocks.add(pos) || waypointManager.isOccupied(pos)) {
					return true;
				}
				continue;
			}

			// Clumps occupy all of their member blocks (including the root block). The CLUMP waypoint's own position
			// may match a member, so we only track collisions per occupied block.
			java.util.ArrayList<BlockPos> memberBlocks = new java.util.ArrayList<>();
			boolean hasRoot = false;
			if (m.clumpMembers != null) {
				for (WaypointTemplates.ClumpMember cm : m.clumpMembers) {
					if (cm == null) continue;
					BlockPos cmOff = new BlockPos(cm.dx, cm.dy, cm.dz);
					BlockPos cmRot = WaypointTemplates.rotateOffset(cmOff, turns);
					BlockPos cmPos = applyAnchorPos.offset(cmRot.getX(), cmRot.getY(), cmRot.getZ());
					memberBlocks.add(cmPos);
					if (pos.equals(cmPos)) {
						hasRoot = true;
					}
				}
			}
			if (!hasRoot) {
				memberBlocks.add(pos);
			}

			for (BlockPos block : memberBlocks) {
				if (!plannedBlocks.add(block) || waypointManager.isOccupied(block)) {
					return true;
				}
			}
		}
		return false;
	}

	private static String stripTrailingCountSuffix(String name) {
		if (name == null) return "";
		String n = name.trim();
		if (!n.endsWith(")")) return n;
		int open = n.lastIndexOf('(');
		if (open < 0) return n;
		String inner = n.substring(open + 1, n.length() - 1).trim();
		if (inner.isEmpty()) return n;
		for (int i = 0; i < inner.length(); i++) {
			if (!Character.isDigit(inner.charAt(i))) return n;
		}
		String before = n.substring(0, open).trim();
		return before.isEmpty() ? n : before;
	}

	public static String getCurrentDimensionId() {
		return currentDimensionId;
	}

	public static String getCurrentWorldId() {
		return currentWorldId;
	}

	public static String getActiveDimensionId() {
		return activeDimensionId;
	}

	public static java.util.List<String> getKnownDimensionIds() {
		java.util.LinkedHashSet<String> ids = new java.util.LinkedHashSet<>();
		ids.add("minecraft:overworld");
		ids.add("minecraft:the_nether");
		ids.add("minecraft:the_end");
		if (currentDimensionId != null && !currentDimensionId.isBlank()) {
			ids.add(canonicalizeDimensionId(currentDimensionId));
		}
		if (activeDimensionId != null && !activeDimensionId.isBlank()) {
			ids.add(canonicalizeDimensionId(activeDimensionId));
		}
		ids.addAll(WaypointStorage.listDimensionIdsForActiveLocation());
		return new java.util.ArrayList<>(ids);
	}

	private static String foldedContextKey(String worldId, String dimensionId) {
		String wid = (worldId == null || worldId.isBlank()) ? "unknown" : worldId;
		String dim = (dimensionId == null || dimensionId.isBlank()) ? "minecraft:overworld" : canonicalizeDimensionId(dimensionId);
		return wid + "|" + dim;
	}

	private static String foldedContextKeyForCurrent() {
		return foldedContextKey(currentWorldId, activeDimensionId);
	}

	public static java.util.Set<String> getFoldedGroupIdsForCurrentContext() {
		return FOLDED_GROUP_IDS_BY_CONTEXT.getOrDefault(foldedContextKeyForCurrent(), java.util.Collections.emptySet());
	}

	public static java.util.Set<String> getFoldedFolderIdsForCurrentContext() {
		return FOLDED_FOLDER_IDS_BY_CONTEXT.getOrDefault(foldedContextKeyForCurrent(), java.util.Collections.emptySet());
	}

	public static com.wwaypoints.client.WaypointMenuNavigation.State getWaypointMenuNavigationForCurrentContext() {
		String key = foldedContextKeyForCurrent();
		return WAYPOINT_MENU_NAV_BY_CONTEXT.computeIfAbsent(key, k -> new com.wwaypoints.client.WaypointMenuNavigation.State());
	}

	public static boolean isWaypointMenuItemFocusActive() {
		return getWaypointMenuNavigationForCurrentContext().activeType() == com.wwaypoints.client.WaypointMenuNavigation.ScopeType.ITEM;
	}

	public static void setWaypointMenuNavigationForCurrentContext(List<com.wwaypoints.client.WaypointMenuNavigation.Entry> stack) {
		String key = foldedContextKeyForCurrent();
		com.wwaypoints.client.WaypointMenuNavigation.State state = WAYPOINT_MENU_NAV_BY_CONTEXT.computeIfAbsent(key, k -> new com.wwaypoints.client.WaypointMenuNavigation.State());
		state.setStack(stack);
	}

	public static boolean allowsWaypointInWaypointMenuNavigationScope(String waypointId) {
		if (waypointId == null) {
			return false;
		}
		com.wwaypoints.client.WaypointMenuNavigation.State state = WAYPOINT_MENU_NAV_BY_CONTEXT.get(foldedContextKeyForCurrent());
		if (state == null || state.stack().isEmpty()) {
			return true;
		}
		return state.allowsWaypoint(waypointManager, waypointId);
	}

	private static void sanitizeWaypointMenuNavigationForCurrentContext() {
		String key = foldedContextKeyForCurrent();
		com.wwaypoints.client.WaypointMenuNavigation.State state = WAYPOINT_MENU_NAV_BY_CONTEXT.get(key);
		if (state == null) {
			return;
		}
		boolean changed = state.sanitize(waypointManager);
		// IMPORTANT: Keep an (empty) state object in the map even at root.
		// The UI caches a State reference; removing it causes the UI to mutate a detached State,
		// and later saves will persist a *new* empty State (leading to "every other time" resets).
		if (changed) {
			WAYPOINT_MENU_NAV_BY_CONTEXT.put(key, state);
		}
	}

	public static void setFoldedGroupIdsForCurrentContext(java.util.Set<String> foldedIds) {
		String key = foldedContextKeyForCurrent();
		if (foldedIds == null || foldedIds.isEmpty()) {
			FOLDED_GROUP_IDS_BY_CONTEXT.remove(key);
			return;
		}
		FOLDED_GROUP_IDS_BY_CONTEXT.put(key, new java.util.HashSet<>(foldedIds));
	}

	public static void setFoldedFolderIdsForCurrentContext(java.util.Set<String> foldedIds) {
		String key = foldedContextKeyForCurrent();
		if (foldedIds == null || foldedIds.isEmpty()) {
			FOLDED_FOLDER_IDS_BY_CONTEXT.remove(key);
			return;
		}
		FOLDED_FOLDER_IDS_BY_CONTEXT.put(key, new java.util.HashSet<>(foldedIds));
	}

	public static void setWaypointMenuDimensionOverride(String dimensionId) {
		String canonical = canonicalizeDimensionId(dimensionId);
		menuDimensionOverrideActive = true;
		switchActiveDimension(canonical);
	}

	/**
	 * Called by the waypoint menu UI when closing, so we can deterministically clear the
	 * menu-dimension override without relying on a later tick observing {@code screen == null}.
	 */
	public static void onWaypointMenuClosed(Minecraft client) {
		if (!menuDimensionOverrideActive) {
			return;
		}
		menuDimensionOverrideActive = false;
		currentDimensionId = resolveDimensionId(client);
		switchActiveDimension(currentDimensionId);
	}

	public static ModConfig getConfig() {
		if (config == null) {
			config = ConfigStorage.load();
		}
		return config;
	}

	public static void saveConfig() {
		if (config == null) {
			return;
		}
		ConfigStorage.save(config);
	}

	private static void repairDefaultLabelPresetId(ModConfig.TypeDefaults defaults, String fallbackPresetId) {
		if (defaults == null || fallbackPresetId == null || fallbackPresetId.isBlank()) {
			return;
		}
		String id = defaults.defaultLabelPresetId;
		com.wwaypoints.client.label.preset.LabelPreset current =
			id != null && !id.isBlank() ? com.wwaypoints.client.label.preset.LabelPresetStore.findById(id) : null;
		if (id == null || id.isBlank() || current == null || "builtin.simple".equals(current.builtInId)) {
			defaults.defaultLabelPresetId = fallbackPresetId;
		}
	}

	public static void resetConfigToDefaults() {
		config = ConfigStorage.createDefaultConfig();
		resetModKeyMappingsToDefaults();
		syncDeathWaypointsHiddenStateAfterToggle(config.deathWaypoints);
		com.wwaypoints.render.WaypointOverlayLabelRenderer.clearSpriteCache();
		saveConfig();
	}

	private static void resetModKeyMappingsToDefaults() {
		Minecraft mc = Minecraft.getInstance();
		for (KeyMapping mapping : new KeyMapping[] {
			createWaypointKey,
			openWaypointMenuKey,
			openWaypointSettingsKey,
			toggleSneakKey,
			hideWaypointsKey,
			clearUnlockedKey,
			signGuiPopupToggleKey
		}) {
			if (mapping == null) {
				continue;
			}
			try {
				mapping.setKey(mapping.getDefaultKey());
			} catch (Throwable ignored) {
			}
		}
		try {
			KeyMapping.resetMapping();
		} catch (Throwable ignored) {
		}
		try {
			if (mc != null && mc.options != null) {
				mc.options.save();
			}
		} catch (Throwable ignored) {
		}
	}

	/**
	 * Returns the "standing" block position for placing a waypoint at the player's feet.
	 *
	 * Half-block rule: if the player's feet are halfway (or more) into the current block column,
	 * use that block instead of the block below. This fixes slabs/paths/soul-sand/etc placing one block too low,
	 * while leaving thin blocks like carpet/snow unaffected.
	 */
	public static BlockPos standingWaypointPos(Player player) {
		if (player == null) {
			return BlockPos.ZERO;
		}
		// Only apply the rule when we're actually standing; for air/swim/fall keep the legacy "below" behavior.
		if (!player.onGround()) {
			return player.blockPosition().below();
		}
		double y = player.getY();
		if (!Double.isFinite(y)) {
			return player.blockPosition().below();
		}
		int yFloor = Mth.floor(y);
		double frac = y - (double) yFloor;
		int placeY = frac >= 0.5 ? yFloor : (yFloor - 1);
		return new BlockPos(Mth.floor(player.getX()), placeY, Mth.floor(player.getZ()));
	}

	private static InteractionPos resolveInteractionPos(Minecraft client) {
		if (client == null || client.player == null) {
			return new InteractionPos(null, false);
		}

		boolean useTarget = client.player.isShiftKeyDown();
		if (useTarget) {
			HitResult hit = client.hitResult;
			if (hit != null && hit.getType() == HitResult.Type.BLOCK) {
				BlockPos target = ((BlockHitResult) hit).getBlockPos();
				BlockPos resolved = resolveQuickWaypointTargetPos(client, target);
				if (resolved != null) {
					return new InteractionPos(resolved, true);
				}
			}
		}

		return new InteractionPos(standingWaypointPos(client.player), false);
	}

	private static String iconIdForWorldBlock(BlockPos pos) {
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
				var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(net.minecraft.world.item.Items.WATER_BUCKET);
				return id != null ? id.toString() : "minecraft:water_bucket";
			}
			if (fluid.is(Fluids.LAVA) || fluid.is(Fluids.FLOWING_LAVA)) {
				var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(net.minecraft.world.item.Items.LAVA_BUCKET);
				return id != null ? id.toString() : "minecraft:lava_bucket";
			}
		}
		net.minecraft.world.item.Item item = state.getBlock().asItem();
		if (item == null || item == net.minecraft.world.item.Items.AIR) {
			return null;
		}
		var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item);
		return id != null ? id.toString() : null;
	}

	public static void applyDefaultsToNewWaypoint(BlockPos pos, Waypoint waypoint) {
		if (waypoint == null) {
			return;
		}
		if (waypoint.getType() == Waypoint.Type.FOLDER) {
			waypoint.clearSourcePresetId();
			waypoint.clearLabelComposition();
			waypoint.clearLabelGlobals();
			return;
		}
		ModConfig cfg = getConfig();
		ModConfig.TypeDefaults defaults = null;
		if (cfg != null) {
			defaults = cfg.singleWaypointDefaults;
		}
		if (defaults == null) {
			defaults = new ModConfig.TypeDefaults();
		}

		Waypoint.DisplayMode dm = defaults.hiddenLabel ? Waypoint.DisplayMode.BLOCK_ONLY : Waypoint.DisplayMode.BOTH;
		waypoint.setDisplayMode(dm);

		boolean useLabelStylistDefaults = cfg != null && defaults != null && !defaults.overrideLabelStylist;
		Waypoint.LabelType stylistLt = (cfg != null && cfg.defaultLabelType != null && cfg.defaultLabelType != Waypoint.LabelType.NONE)
			? cfg.defaultLabelType
			: Waypoint.LabelType.INITIAL;

		Waypoint.LabelType lt = useLabelStylistDefaults
			? stylistLt
			: ((defaults.labelType != null && defaults.labelType != Waypoint.LabelType.NONE) ? defaults.labelType : Waypoint.LabelType.INITIAL);
		if (dm.includesLabel()) {
			waypoint.setLabelType(lt);
		} else {
			waypoint.setLabelType(lt);
		}

		String name = waypoint.getName();
		if (name == null || name.isBlank()) {
			String def = cfg != null ? cfg.labelTextDefaultName : "";
			if (def != null && !def.isBlank()) {
				waypoint.setName(def);
			}
		}

		if (useLabelStylistDefaults) {
			waypoint.clearShowDistanceOverride();
		} else {
			waypoint.setShowDistanceOverride(defaults.showDistance);
		}
		waypoint.setRenderThroughWallsOverride(defaults.blockThroughWalls);
		if (defaults.outlineOpacityPercent >= 0) waypoint.setOutlineOpacityPercentOverride(defaults.outlineOpacityPercent);
		if (defaults.fillOpacityPercent >= 0) waypoint.setFillOpacityPercentOverride(defaults.fillOpacityPercent);
		if (defaults.outlineThickness != null && Float.isFinite(defaults.outlineThickness)) {
			waypoint.setOutlineThicknessOverride(defaults.outlineThickness);
		}
		if (useLabelStylistDefaults) {
			waypoint.clearIconScaleOverride();
		} else if (defaults.iconScale != null && Float.isFinite(defaults.iconScale)) {
			waypoint.setIconScaleOverride(defaults.iconScale);
		} else {
			waypoint.clearIconScaleOverride();
		}

		if (waypoint.getType() != Waypoint.Type.GROUP) {
			if (defaults.overrideLabelStylist
				&& defaults.labelFadeStartBlocks != null
				&& defaults.labelFadeEndBlocks != null
				&& Float.isFinite(defaults.labelFadeStartBlocks)
				&& Float.isFinite(defaults.labelFadeEndBlocks)) {
				float start = Math.max(0.0f, defaults.labelFadeStartBlocks);
				float end = Math.max(0.0f, defaults.labelFadeEndBlocks);
				if (start < end) {
					float tmp = start;
					start = end;
					end = tmp;
				}
				waypoint.setLabelFadeRangeOverride(start, end);
			} else {
				waypoint.clearLabelFadeRangeOverride();
			}
		}

		ModConfig.DefaultColorRule rule = defaults.colorRule != null ? defaults.colorRule : ModConfig.DefaultColorRule.RANDOM;
		if (rule == ModConfig.DefaultColorRule.FIXED) {
			waypoint.setColor(defaults.fixedColorRgb);
		} else if (rule == ModConfig.DefaultColorRule.RANDOM) {
			waypoint.setColor(pickNewWaypointColor(waypoint.getType()));
		}

		if (waypoint.getType() == Waypoint.Type.CLUMP && cfg != null) {
			waypointManager.setClumpOpen(waypoint.getId(), cfg.clumpEditDefault);
		}

		if (waypoint.getLabelType() == Waypoint.LabelType.ICON) {
			Waypoint.IconLabelMode mode = cfg != null && cfg.defaultIconLabelMode != null ? cfg.defaultIconLabelMode : Waypoint.IconLabelMode.BLOCK;
			waypoint.setIconLabelMode(mode);
		}
		if (pos != null) {
			String worldIconId = iconIdForWorldBlock(pos);
			if (worldIconId != null && !worldIconId.isBlank()) {
				waypoint.setIconId(worldIconId);
			}
		}
		String presetId = defaults.defaultLabelPresetId;
		if (presetId == null || presetId.isBlank()
			|| com.wwaypoints.client.label.preset.LabelPresetStore.findById(presetId) == null) {
			presetId = com.wwaypoints.client.label.preset.LabelPresetStore.defaultPresetId();
			defaults.defaultLabelPresetId = presetId != null ? presetId : "";
			saveConfig();
		}
		if (presetId != null && !presetId.isBlank()
			&& com.wwaypoints.client.label.preset.LabelPresetStore.findById(presetId) != null
			&& waypoint.getType() != Waypoint.Type.FOLDER) {
			boolean blockRender = com.wwaypoints.client.label.preset.LabelPresetStore.blockRenderForPresetId(presetId);
			waypoint.setSourcePresetId(presetId);
			waypoint.clearLabelComposition();
			waypoint.clearLabelGlobals();
			waypoint.setLabelType(Waypoint.LabelType.STYLIST);
			waypoint.setDisplayMode(defaults.hiddenLabel ? Waypoint.DisplayMode.BLOCK_ONLY : (blockRender ? Waypoint.DisplayMode.BOTH : Waypoint.DisplayMode.LABEL_ONLY));
		}
	}

	private static int resolveVanillaSneakOrder() {
		try {
			Minecraft mc = Minecraft.getInstance();
			if (mc == null || mc.options == null || mc.options.keyShift == null) {
				return 0;
			}
			java.lang.reflect.Field f = KeyMapping.class.getDeclaredField("order");
			f.setAccessible(true);
			return f.getInt(mc.options.keyShift);
		} catch (Throwable t) {
			return 0;
		}
	}

	private static String canonicalizeDimensionId(String raw) {
		if (raw == null || raw.isBlank()) {
			return "minecraft:overworld";
		}
		String id = raw.trim().toLowerCase(java.util.Locale.ROOT);
		if ("minecraft:the_nether".equals(id) || "minecraft:nether".equals(id) || "minecraft:game_nether".equals(id) || id.endsWith(":game_nether")) {
			return "minecraft:the_nether";
		}
		if ("minecraft:the_end".equals(id) || "minecraft:end".equals(id) || "minecraft:game_end".equals(id) || id.endsWith(":game_end")) {
			return "minecraft:the_end";
		}
		if ("minecraft:overworld".equals(id) || "minecraft:game_world".equals(id) || id.endsWith(":game_world")) {
			return "minecraft:overworld";
		}
		return id;
	}

	private static String resolveDimensionId(Minecraft client) {
		if (client == null || client.level == null || client.level.dimension() == null) {
			return "minecraft:overworld";
		}
		try {
			String id = client.level.dimension().identifier().toString();
			return canonicalizeDimensionId(id);
		} catch (Throwable t) {
			return "minecraft:overworld";
		}
	}

	private static void applyFoldedStateFromLoad(String worldId, String dimensionId, WaypointStorage.LoadResult loaded) {
		String key = foldedContextKey(worldId, dimensionId);
		java.util.Set<String> groups = loaded != null && loaded.foldedGroupIds() != null ? new java.util.HashSet<>(loaded.foldedGroupIds()) : java.util.Collections.emptySet();
		java.util.Set<String> folders = loaded != null && loaded.foldedFolderIds() != null ? new java.util.HashSet<>(loaded.foldedFolderIds()) : java.util.Collections.emptySet();
		List<com.wwaypoints.client.WaypointMenuNavigation.Entry> navStack = loaded != null && loaded.waypointMenuNavStack() != null ? new java.util.ArrayList<>(loaded.waypointMenuNavStack()) : java.util.Collections.emptyList();

		if (groups.isEmpty()) {
			FOLDED_GROUP_IDS_BY_CONTEXT.remove(key);
		} else {
			FOLDED_GROUP_IDS_BY_CONTEXT.put(key, groups);
		}
		if (folders.isEmpty()) {
			FOLDED_FOLDER_IDS_BY_CONTEXT.remove(key);
		} else {
			FOLDED_FOLDER_IDS_BY_CONTEXT.put(key, folders);
		}
		com.wwaypoints.client.WaypointMenuNavigation.State nav = new com.wwaypoints.client.WaypointMenuNavigation.State();
		nav.setStack(navStack);
		// Keep a State object even when stack is empty (root), to avoid UI cache desync.
		WAYPOINT_MENU_NAV_BY_CONTEXT.put(key, nav);
	}

	private static void switchActiveDimension(String newDimensionId) {
		if (currentWorldId == null) {
			return;
		}
		String canonical = canonicalizeDimensionId(newDimensionId);
		if (canonical.equals(activeDimensionId) && waypointManager.getWaypoints() != null) {
			return;
		}

		// Persist the current active dimension before swapping.
		saveWaypoints();

		WaypointStorage.LoadResult loaded = WaypointStorage.loadByDimensionId(currentWorldId, canonical);
		// Update activeDimensionId before any "current context" operations (folded state, navigation sanitization).
		// Otherwise, we'll accidentally sanitize the wrong context against the newly loaded manager.
		activeDimensionId = canonical;
		applyFoldedStateFromLoad(currentWorldId, canonical, loaded);
		waypointManager.replaceAll(loaded.waypoints(), loaded.clumpsById(), loaded.groupsById(), loaded.foldersById());
		sanitizeWaypointMenuNavigationForCurrentContext();
		boolean resolvedPendingBlockIcons = resolvePendingBlockIconImports();
		if (resolvedPendingBlockIcons || migrateLegacyRenderThroughWallsDefaults()) {
			saveWaypoints();
		}
	}

	private static boolean resolvePendingBlockIconImports() {
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.level == null) {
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
			com.wwaypoints.client.label.compose.LabelComposition comp = waypoint.getLabelComposition();
			if (comp == null && waypoint.getSourcePresetId() != null && !waypoint.getSourcePresetId().isBlank()) {
				comp = com.wwaypoints.client.label.compose.LabelCompositions.deepCopy(
					com.wwaypoints.client.label.preset.LabelPresetStore.getCompositionForPresetId(waypoint.getSourcePresetId())
				);
			}
			if (comp != null) {
				if (comp.icon == null) {
					comp.icon = new com.wwaypoints.client.label.compose.IconElement();
				}
				comp.icon.visible = true;
				comp.icon.source = com.wwaypoints.client.label.compose.IconElement.Source.BLOCK;
				comp.icon.iconId = iconId;
				comp.icon.customIconFile = "";
				waypoint.setLabelComposition(comp);
			}
			changed = true;
		}
		return changed;
	}

	private static boolean migrateLegacyRenderThroughWallsDefaults() {
		ModConfig cfg = getConfig();
		boolean global = cfg != null && cfg.renderThroughWalls;
		boolean changed = false;
		List<Waypoint> waypoints = waypointManager.getInternal();
		for (Waypoint wp : waypoints) {
			if (wp == null) {
				continue;
			}
			if (wp.getType() != Waypoint.Type.NORMAL && wp.getType() != Waypoint.Type.CLUMP && wp.getType() != Waypoint.Type.GROUP) {
				continue;
			}
			if (!wp.hasRenderThroughWallsOverride()) {
				wp.setRenderThroughWallsOverride(global);
				changed = true;
			}
		}
		return changed;
	}

	private static void clearWaypointMenuDimensionOverride(Minecraft client) {
		if (!menuDimensionOverrideActive) {
			return;
		}
		menuDimensionOverrideActive = false;
		currentDimensionId = resolveDimensionId(client);
		switchActiveDimension(currentDimensionId);
	}

	private static void clearQuickWaypointSessionCache() {
		QUICK_WAYPOINT_SESSION_CACHE.clear();
	}

	private static QuickWaypointKey quickWaypointKey(Minecraft client, BlockPos pos) {
		if (client == null || client.level == null || pos == null) {
			return null;
		}
		String dim = client.level.dimension() != null ? client.level.dimension().toString() : "unknown";
		return new QuickWaypointKey(dim, pos.asLong());
	}

	private static void cacheQuickWaypointForSession(QuickWaypointKey key, Waypoint waypoint) {
		if (key == null || waypoint == null || waypoint.getType() != Waypoint.Type.NORMAL) {
			return;
		}
		String groupId = waypointManager.getGroupIdForWaypoint(waypoint.getId());
		QUICK_WAYPOINT_SESSION_CACHE.put(key, QuickWaypointSnapshot.from(waypoint, groupId));
	}

	private static void restoreQuickWaypointFromSession(BlockPos pos, QuickWaypointSnapshot cached) {
		if (pos == null || cached == null) {
			return;
		}
		Waypoint created = waypointManager.createWaypoint(pos, cached.name, cached.rgb, cached.iconId, cached.locked, Waypoint.Type.NORMAL);
		created.setColorHsv(cached.hueDeg, cached.saturation, cached.value);
		created.setLabelType(cached.labelType);
		created.setIconLabelMode(cached.iconLabelMode);
		if (cached.outlineOpacityPercentOverride >= 0) {
			created.setOutlineOpacityPercentOverride(cached.outlineOpacityPercentOverride);
		}
		if (cached.fillOpacityPercentOverride >= 0) {
			created.setFillOpacityPercentOverride(cached.fillOpacityPercentOverride);
		}
		if (!Float.isNaN(cached.outlineThicknessOverride)) {
			created.setOutlineThicknessOverride(cached.outlineThicknessOverride);
		}
		if (!Float.isNaN(cached.iconScaleOverride)) {
			created.setIconScaleOverride(cached.iconScaleOverride);
		}
		if (cached.showDistanceOverride != null) {
			created.setShowDistanceOverride(cached.showDistanceOverride);
		}
		if (cached.groupId != null) {
			Waypoint group = waypointManager.getById(cached.groupId);
			if (group != null && group.getType() == Waypoint.Type.GROUP) {
				waypointManager.addMemberToGroup(group, created);
			}
		}
	}

	private record QuickWaypointKey(String dimensionId, long posLong) {}

	private record QuickWaypointSnapshot(
		String name,
		int rgb,
		float hueDeg,
		float saturation,
		float value,
		String iconId,
		Waypoint.LabelType labelType,
		Waypoint.IconLabelMode iconLabelMode,
		boolean locked,
		int outlineOpacityPercentOverride,
		int fillOpacityPercentOverride,
		float outlineThicknessOverride,
		float iconScaleOverride,
		Boolean showDistanceOverride,
		String groupId
	) {
		private static QuickWaypointSnapshot from(Waypoint waypoint, String groupId) {
			return new QuickWaypointSnapshot(
				waypoint.getName() != null ? waypoint.getName() : "",
				waypoint.getColor(),
				waypoint.getHueDeg(),
				waypoint.getSaturation(),
				waypoint.getValue(),
				waypoint.getIconId() != null ? waypoint.getIconId() : DEFAULT_ICON_ID,
				waypoint.getLabelType(),
				waypoint.getIconLabelMode(),
				waypoint.isLocked(),
				waypoint.hasOutlineOpacityPercentOverride() ? waypoint.getOutlineOpacityPercentOverride() : -1,
				waypoint.hasFillOpacityPercentOverride() ? waypoint.getFillOpacityPercentOverride() : -1,
				waypoint.hasOutlineThicknessOverride() ? waypoint.getOutlineThicknessOverride() : Float.NaN,
				waypoint.hasIconScaleOverride() ? waypoint.getIconScaleOverride() : Float.NaN,
				waypoint.getShowDistanceOverride(),
				groupId
			);
		}
	}

	private static boolean handleIncomingMessage(Component message, boolean overlayMessage) {
		if (message == null) {
			return true;
		}
		if (overlayMessage) {
			return true;
		}
		ModConfig cfg = getConfig();
		String plain = message.getString().trim();
		ParsedCoords coords = findCoordsInText(plain);
		boolean autoSupply = cfg != null && cfg.hopliteEnabled && cfg.hopliteAutoSupplyDropWaypoints;
		if (autoSupply && !plain.isBlank() && plain.toLowerCase(java.util.Locale.ROOT).contains("supply drop")) {
			if (coords != null) {
				maybeCreateHopliteSupplyDrop(coords.x, coords.z);
			}
		}
		return true;
	}

	public static Component withClickableCoords(Component message) {
		if (message == null) {
			return null;
		}
		String plain = message.getString();
		ParsedCoords coords = findCoordsInText(plain);
		if (coords == null) {
			return message;
		}

		String cmd = coords.y != null
			? ("/" + CHAT_ADD_COMMAND + " " + coords.x + " " + coords.y + " " + coords.z)
			: ("/" + CHAT_ADD_COMMAND + " " + coords.x + " " + coords.z);
		ClickEvent click = new ClickEvent.RunCommand(cmd);
		HoverEvent hover = new HoverEvent.ShowText(Component.literal("Click to create a waypoint (opens menu)"));

		int start = Math.max(0, Math.min(coords.start, plain.length()));
		int end = Math.max(start, Math.min(coords.end, plain.length()));
		if (start == end) {
			return message;
		}
		return applyEventsToPlainRange(message, start, end, click, hover);
	}

	private record StyledRun(String text, Style style) {}

	private static Component applyEventsToPlainRange(Component message, int start, int end, ClickEvent click, HoverEvent hover) {
		if (message == null) {
			return null;
		}
		if (start >= end) {
			return message;
		}

		List<StyledRun> runs = new ArrayList<>();
		message.visit((style, text) -> {
			if (text != null && !text.isEmpty()) {
				runs.add(new StyledRun(text, style));
			}
			return java.util.Optional.empty();
		}, Style.EMPTY);

		int cursor = 0;
		MutableComponent out = Component.empty();
		for (StyledRun run : runs) {
			String t = run.text;
			int runStart = cursor;
			int runEnd = cursor + t.length();

			if (runEnd <= start || runStart >= end) {
				out.append(Component.literal(t).withStyle(run.style));
				cursor = runEnd;
				continue;
			}

			int localStart = Math.max(0, start - runStart);
			int localEnd = Math.min(t.length(), end - runStart);

			if (localStart > 0) {
				out.append(Component.literal(t.substring(0, localStart)).withStyle(run.style));
			}

			Style midStyle = run.style;
			if (midStyle.getClickEvent() == null) {
				midStyle = midStyle.withClickEvent(click);
			}
			if (midStyle.getHoverEvent() == null) {
				midStyle = midStyle.withHoverEvent(hover);
			}
			out.append(Component.literal(t.substring(localStart, localEnd)).withStyle(midStyle));

			if (localEnd < t.length()) {
				out.append(Component.literal(t.substring(localEnd)).withStyle(run.style));
			}

			cursor = runEnd;
		}
		return out;
	}

	private static ParsedCoords findCoordsInText(String raw) {
		if (raw == null || raw.isBlank()) {
			return null;
		}

		String text = raw.trim();
		text = text.replaceAll("\u00a7.", "");

		Matcher xyzOnly = XYZ_ONLY.matcher(text);
		if (xyzOnly.matches()) {
			Integer xVal = parseIntInRangeOrNull(xyzOnly.group(1));
			Integer yVal = parseIntInRangeOrNull(xyzOnly.group(2));
			Integer zVal = parseIntInRangeOrNull(xyzOnly.group(3));
			if (xVal == null || yVal == null || zVal == null) {
				return null;
			}
			return new ParsedCoords(
				xVal,
				yVal,
				zVal,
				0,
				text.length()
			);
		}

		IntMatch x = findFirstIntMatch(text, LABEL_X);
		IntMatch y = findFirstIntMatch(text, LABEL_Y);
		IntMatch z = findFirstIntMatch(text, LABEL_Z);
		if (x != null && z != null) {
			int start = Math.min(x.start, z.start);
			int end = Math.max(x.end, z.end);
			Integer yVal = null;
			if (y != null) {
				start = Math.min(start, y.start);
				end = Math.max(end, y.end);
				yVal = y.value;
			}
			return new ParsedCoords(x.value, yVal, z.value, start, end);
		}

		// Fallback: find the first "10 20 30" triple even inside a longer message (e.g. "<player> 10 20 30").
		Matcher triple = TRIPLE_INT.matcher(text);
		if (triple.find()) {
			Integer xVal = parseIntInRangeOrNull(triple.group(1));
			Integer yVal = parseIntInRangeOrNull(triple.group(2));
			Integer zVal = parseIntInRangeOrNull(triple.group(3));
			if (xVal == null || yVal == null || zVal == null) {
				return null;
			}
			return new ParsedCoords(
				xVal,
				yVal,
				zVal,
				triple.start(),
				triple.end()
			);
		}

		Matcher dbl = DOUBLE_INT.matcher(text);
		if (dbl.find()) {
			Integer xVal = parseIntInRangeOrNull(dbl.group(1));
			Integer zVal = parseIntInRangeOrNull(dbl.group(2));
			if (xVal == null || zVal == null) {
				return null;
			}
			return new ParsedCoords(
				xVal,
				null,
				zVal,
				dbl.start(),
				dbl.end()
			);
		}
		return null;
	}

	private static Integer findFirstInt(String text, Pattern pattern) {
		Matcher m = pattern.matcher(text);
		if (!m.find()) {
			return null;
		}
		try {
			return Integer.parseInt(m.group(1));
		} catch (NumberFormatException e) {
			return null;
		}
	}

	private static Integer parseIntInRangeOrNull(String raw) {
		if (raw == null || raw.isBlank()) {
			return null;
		}
		try {
			long v = Long.parseLong(raw.trim());
			if (v < Integer.MIN_VALUE || v > Integer.MAX_VALUE) {
				return null;
			}
			return (int) v;
		} catch (NumberFormatException e) {
			return null;
		}
	}

	private static IntMatch findFirstIntMatch(String text, Pattern pattern) {
		Matcher m = pattern.matcher(text);
		if (!m.find()) {
			return null;
		}
		try {
			return new IntMatch(Integer.parseInt(m.group(1)), m.start(), m.end());
		} catch (NumberFormatException e) {
			return null;
		}
	}

	private static void openWaypointMenuCreateFromChatCoords(int x, Integer y, int z, boolean yAsHint) {
		Minecraft mc = Minecraft.getInstance();
		if (mc == null) {
			return;
		}
		mc.execute(() -> {
			Minecraft mc2 = Minecraft.getInstance();
			if (mc2 == null) {
				return;
			}
			CreatePreset preset = new CreatePreset("Chat waypoint", x, y, z, yAsHint);
			mc2.setScreen(new WaypointListScreen(null, null, preset));
		});
	}

	private static BlockPos parseCoordinates(String raw) {
		if (raw == null || raw.isBlank()) {
			return null;
		}
		String text = raw.trim();
		text = text.replaceAll("\u00a7.", "");

		Matcher xyzOnly = XYZ_ONLY.matcher(text);
		if (xyzOnly.matches()) {
			Integer xVal = parseIntInRangeOrNull(xyzOnly.group(1));
			Integer yVal = parseIntInRangeOrNull(xyzOnly.group(2));
			Integer zVal = parseIntInRangeOrNull(xyzOnly.group(3));
			if (xVal == null || yVal == null || zVal == null) {
				return null;
			}
			return new BlockPos(
				xVal,
				yVal,
				zVal
			);
		}

		Integer x = findFirstInt(text, LABEL_X);
		Integer y = findFirstInt(text, LABEL_Y);
		Integer z = findFirstInt(text, LABEL_Z);
		if (x != null && z != null) {
			if (y == null) {
				Minecraft mc = Minecraft.getInstance();
				if (mc != null && mc.player != null) {
					y = mc.player.blockPosition().getY();
				} else {
					y = 64;
				}
			}
			return new BlockPos(x, y, z);
		}

		Matcher triple = TRIPLE_INT.matcher(text);
		if (triple.find()) {
			Integer xVal = parseIntInRangeOrNull(triple.group(1));
			Integer yVal = parseIntInRangeOrNull(triple.group(2));
			Integer zVal = parseIntInRangeOrNull(triple.group(3));
			if (xVal == null || yVal == null || zVal == null) {
				return null;
			}
			return new BlockPos(
				xVal,
				yVal,
				zVal
			);
		}

		Matcher dbl = DOUBLE_INT.matcher(text);
		if (dbl.find()) {
			Integer xx = parseIntInRangeOrNull(dbl.group(1));
			Integer zz = parseIntInRangeOrNull(dbl.group(2));
			if (xx == null || zz == null) {
				return null;
			}
			Minecraft mc = Minecraft.getInstance();
			int yy = (mc != null && mc.player != null) ? mc.player.blockPosition().getY() : 64;
			return new BlockPos(xx, yy, zz);
		}

		return null;
	}

	private static void maybeCreateHopliteSupplyDrop(int x, int z) {
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.level == null) {
			return;
		}
		ModConfig cfg = getConfig();
		if (cfg == null || !cfg.hopliteEnabled || !cfg.hopliteAutoSupplyDropWaypoints) {
			return;
		}
		BlockPos pos = new BlockPos(x, HOPLITE_SUPPLY_DROP_Y, z);
		if (waypointManager.isOccupied(pos)) {
			return;
		}
		Waypoint created = waypointManager.createWaypoint(pos, supplyDropDisplayName(nextSupplyDropNumber(waypointManager)), HOPLITE_SUPPLY_COLOR, DEFAULT_ICON_ID, false, Waypoint.Type.NORMAL);
		created.setAutoSupplyDrop(true);
		created.setDeleteOnArrivalOverride(hopliteSupplyDropDeleteOnArrivalDefault());
		applyHopliteAppearance(created, cfg.hopliteSupplyDropAppearance);
		syncHopliteFolderInManager(waypointManager, true);
		saveWaypoints();

		if (mc.player != null) {
			try {
				var refOpt = BuiltInRegistries.SOUND_EVENT.get(Identifier.fromNamespaceAndPath("minecraft", "block.note_block.pling"));
				if (refOpt != null && refOpt.isPresent()) {
					SoundEvent snd = refOpt.get().value();
					if (snd != null) mc.player.playSound(snd, 0.9f, 1.3f);
				}
			} catch (Throwable ignored) {
			}
		}
	}

	private static int nextSupplyDropNumber(WaypointManager mgr) {
		if (mgr == null || mgr.getInternal() == null) {
			return 1;
		}
		int count = 0;
		for (Waypoint wp : mgr.getInternal()) {
			if (wp != null && wp.getType() == Waypoint.Type.NORMAL && wp.isAutoSupplyDrop()) {
				count++;
			}
		}
		return Math.max(1, count + 1);
	}

	private static String supplyDropDisplayName(int number) {
		ModConfig cfg = getConfig();
		ModConfig.HopliteAppearance a = cfg != null ? cfg.hopliteSupplyDropAppearance : null;
		String template = a != null ? a.waypointName : null;
		if (template == null || template.isBlank()) {
			template = "Supply Drop <#>";
		}
		return template.replace("<#>", Integer.toString(Math.max(1, number)));
	}

	private static void handleAutoPickUse(net.minecraft.world.entity.player.Player player, net.minecraft.world.phys.BlockHitResult providedHit) {
		if (player == null) {
			return;
		}
		ModConfig cfg = getConfig();
		if (cfg == null || !cfg.hopliteEnabled || !cfg.hopliteAutoPickCreatesWaypoint) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.level == null) {
			return;
		}

		ItemStack stack = findAutoPickStack(player);
		if (stack == null || stack.isEmpty()) {
			return;
		}

		net.minecraft.world.phys.HitResult hr = mc.hitResult;
		net.minecraft.world.phys.BlockHitResult hit = (hr instanceof net.minecraft.world.phys.BlockHitResult bhr) ? bhr : providedHit;
		if (hit == null || hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK) {
			return;
		}

		int blocks = readAutoPickBlocks(stack);
		if (blocks <= 0) {
			return;
		}
		BlockPos start = hit.getBlockPos();
		// BlockHitResult#getDirection is the clicked face; Auto Pick mines INTO the block (opposite direction).
		net.minecraft.core.Direction side = hit.getDirection().getOpposite();
		int dist = AUTO_PICK_INCLUDES_START ? Math.max(0, blocks - 1) : blocks;
		BlockPos end = start.relative(side, dist);

		String name = AUTO_PICK_NAME_PREFIX + blocks;
		String iconId = autoPickIconId();

		long now = System.currentTimeMillis();
		String updateId = (now - lastAutoPickCreatedAtMs) <= AUTO_PICK_UPDATE_WINDOW_MS ? lastAutoPickWaypointId : null;
		Waypoint existing = updateId != null ? waypointManager.getById(updateId) : null;
		if (existing != null && existing.getType() == Waypoint.Type.NORMAL) {
			if (waypointManager.hasNormalAt(end, existing.getId())) {
				return;
			}
			existing.setPosition(end);
			existing.setName(name);
			existing.setAutoPickWaypoint(true);
			if (!existing.hasDeleteOnArrivalOverride()) {
				existing.setDeleteOnArrivalOverride(hopliteAutoPickDeleteOnArrivalDefault());
			}
			applyHopliteAppearance(existing, getConfig().hopliteAutoPickAppearance);
			syncHopliteFolderInManager(waypointManager, true);
			saveWaypoints();
			lastAutoPickCreatedAtMs = now;
			return;
		}

		if (waypointManager.isOccupied(end)) {
			return;
		}
		Waypoint created = waypointManager.createWaypoint(end, name, AUTO_PICK_COLOR_BROWN, iconId, false, Waypoint.Type.NORMAL);
		created.setAutoPickWaypoint(true);
		created.setDeleteOnArrivalOverride(hopliteAutoPickDeleteOnArrivalDefault());
		applyHopliteAppearance(created, getConfig().hopliteAutoPickAppearance);
		syncHopliteFolderInManager(waypointManager, true);
		saveWaypoints();
		lastAutoPickWaypointId = created.getId();
		lastAutoPickCreatedAtMs = now;
	}

	private static void applyHopliteAppearance(Waypoint waypoint, ModConfig.HopliteAppearance appearance) {
		if (waypoint == null) {
			return;
		}
		ModConfig.HopliteAppearance a = appearance != null ? appearance : new ModConfig.HopliteAppearance();

		Waypoint.DisplayMode dm = a.displayMode != null ? a.displayMode : Waypoint.DisplayMode.BOTH;
		if (waypoint.isAutoSupplyDrop()) {
			dm = Waypoint.DisplayMode.LABEL_ONLY;
		}
		waypoint.setDisplayMode(dm);

		Waypoint.LabelType lt = (a.labelType != null && a.labelType != Waypoint.LabelType.NONE) ? a.labelType : Waypoint.LabelType.INITIAL;
		waypoint.clearSourcePresetId();
		waypoint.clearLabelComposition();
		waypoint.clearLabelGlobals();
		boolean specialLabelEditorStyle = waypoint.isDeathWaypoint() || waypoint.isAutoSupplyDrop() || waypoint.isAutoPickWaypoint() || isAutoPickWaypoint(waypoint);
		if (specialLabelEditorStyle && a.labelComposition != null) {
			if (!waypoint.hasLabelComposition() || LabelCompositions.equals(waypoint.getLabelComposition(), a.labelComposition)) {
				waypoint.clearLabelComposition();
			}
			if (!waypoint.hasLabelGlobals() || com.wwaypoints.client.label.preset.LabelGlobals.equals(waypoint.getLabelGlobals(), a.labelGlobals)) {
				waypoint.clearLabelGlobals();
			}
			lt = Waypoint.LabelType.STYLIST;
		} else if (a.labelComposition != null) {
			waypoint.setLabelComposition(LabelCompositions.deepCopy(a.labelComposition));
			if (a.labelGlobals != null) {
				waypoint.setLabelGlobals(com.wwaypoints.client.label.preset.LabelGlobals.copy(a.labelGlobals));
			}
			lt = Waypoint.LabelType.STYLIST;
		}
		if (dm.includesLabel()) {
			waypoint.setLabelType(lt);
			waypoint.setShowDistanceOverride(a.showDistance);
		} else {
			waypoint.setLabelType(lt);
		}

		if (a.iconId != null && !a.iconId.isBlank()) {
			waypoint.setIconId(a.iconId);
		}
		if (waypoint.getLabelType() == Waypoint.LabelType.ICON) {
			waypoint.setIconLabelMode(Waypoint.IconLabelMode.BLOCK);
		}
		if (waypoint.getLabelType() == Waypoint.LabelType.STYLIST && a.labelComposition != null && a.labelComposition.icon != null) {
			IconElement icon = a.labelComposition.icon;
			if (icon.source == IconElement.Source.BLOCK && icon.iconId != null && !icon.iconId.isBlank()) {
				waypoint.setIconId(icon.iconId);
			}
		}

		waypoint.setColor(a.fixedColorRgb);

		waypoint.setRenderThroughWallsOverride(a.blockThroughWalls);
		if (a.outlineOpacityPercent >= 0) waypoint.setOutlineOpacityPercentOverride(a.outlineOpacityPercent); else waypoint.clearOutlineOpacityPercentOverride();
		if (a.fillOpacityPercent >= 0) waypoint.setFillOpacityPercentOverride(a.fillOpacityPercent); else waypoint.clearFillOpacityPercentOverride();
		if (a.outlineThickness != null && Float.isFinite(a.outlineThickness)) {
			waypoint.setOutlineThicknessOverride(a.outlineThickness);
		} else {
			waypoint.clearOutlineThicknessOverride();
		}
		if (a.iconScale != null && Float.isFinite(a.iconScale)) {
			waypoint.setIconScaleOverride(a.iconScale);
		} else {
			waypoint.clearIconScaleOverride();
		}
	}

	public static boolean isAutoPickWaypoint(Waypoint waypoint) {
		if (waypoint == null || waypoint.getType() != Waypoint.Type.NORMAL) {
			return false;
		}
		if (waypoint.isAutoPickWaypoint()) {
			return true;
		}
		String name = waypoint.getName();
		if (name == null || !name.startsWith(AUTO_PICK_NAME_PREFIX)) {
			return false;
		}
		if ((waypoint.getColor() & 0xFFFFFF) != AUTO_PICK_COLOR_BROWN) {
			return false;
		}
		String iconId = waypoint.getIconId();
		return iconId != null && (iconId.equals(AUTO_PICK_WAYPOINT_ICON_ID) || iconId.equals(AUTO_PICK_WAYPOINT_ICON_ID_LEGACY));
	}

	public static float autoPickArrivalAlphaMul(Waypoint waypoint) {
		if (!isAutoPickWaypoint(waypoint)) {
			return 1.0f;
		}
		AutoPickArrivalState st = AUTO_PICK_ARRIVAL_BY_ID.get(waypoint.getId());
		if (st == null || st.fadeStartAtMs <= 0L) {
			return 1.0f;
		}
		long elapsedMs = System.currentTimeMillis() - st.fadeStartAtMs;
		if (elapsedMs <= 0L) {
			return 1.0f;
		}
		float t = 1.0f - (elapsedMs / (float) Math.max(1L, AUTO_PICK_CLOSE_FADE_MS));
		return Mth.clamp(t, 0.0f, 1.0f);
	}

	private static final class AutoPickArrivalState {
		int insideTicks;
		long fadeStartAtMs;
		long lastSeenGameTick;
	}

	private static void resetQuickWaypointHoldState() {
		quickWaypointDown = false;
		quickWaypointPressedAtMs = 0L;
		quickWaypointHeld = false;
		quickWaypointHoverPosLong = 0L;
		quickWaypointHoverValid = false;
		quickWaypointLastPaintPosLong = 0L;
		quickWaypointHasLastPaintPos = false;
		quickWaypointPaintSubtractMode = false;
		quickWaypointPaintSubtractSinglesOnly = false;
		quickWaypointPaintClumpId = null;
		quickWaypointPaintOwnClump = false;
		quickWaypointPaintDirty = false;
		quickWaypointTapPerformed = false;
		quickWaypointTapPosLong = 0L;
		quickWaypointTapResult = QuickWaypointTapResult.NONE;
	}

	private static BlockPos blockPosFromLong(long packed) {
		return new BlockPos(BlockPos.getX(packed), BlockPos.getY(packed), BlockPos.getZ(packed));
	}

	private static Waypoint getSingleAdjacentOpenClumpFast(BlockPos.MutableBlockPos pos) {
		if (pos == null) {
			return null;
		}
		String foundId = null;
		Waypoint found = null;

		int x = pos.getX();
		int y = pos.getY();
		int z = pos.getZ();

		for (int[] o : NEIGHBOR_OFFSETS_6) {
			TMP_QUICK_NEIGHBOR.set(x + o[0], y + o[1], z + o[2]);
			Waypoint w = waypointManager.getWaypointAt(TMP_QUICK_NEIGHBOR);
			if (w == null || w.getType() != Waypoint.Type.CLUMP) {
				continue;
			}
			if (!waypointManager.isClumpOpen(w.getId())) {
				continue;
			}
			if (foundId == null) {
				foundId = w.getId();
				found = w;
			} else if (!foundId.equals(w.getId())) {
				return null;
			}
		}
		return found;
	}

	private static void tickQuickWaypointHover(Minecraft client) {
		boolean requireTargetWhenSneaking = quickWaypointHeld;
		long packed = resolveQuickWaypointHoverPosLong(client, requireTargetWhenSneaking);
		if (packed == Long.MIN_VALUE) {
			quickWaypointHoverValid = false;
			return;
		}
		quickWaypointHoverPosLong = packed;
		quickWaypointHoverValid = true;
	}

	private static long resolveQuickWaypointHoverPosLong(Minecraft client) {
		return resolveQuickWaypointHoverPosLong(client, false);
	}

	private static long resolveQuickWaypointHoverPosLong(Minecraft client, boolean requireTargetWhenSneaking) {
		if (client == null || client.player == null || client.level == null) {
			return Long.MIN_VALUE;
		}

		boolean sneaking = client.player.isShiftKeyDown();
		boolean tryTarget = sneaking;
		if (tryTarget) {
			HitResult hit = client.hitResult;
			if (hit != null && hit.getType() == HitResult.Type.BLOCK) {
				BlockPos target = ((BlockHitResult) hit).getBlockPos();
				BlockPos resolved = resolveQuickWaypointTargetPos(client, target);
				if (resolved != null) {
					return resolved.asLong();
				}
			}
			if (requireTargetWhenSneaking) {
				return Long.MIN_VALUE;
			}
		}

		BlockPos pos = standingWaypointPos(client.player);
		return pos.asLong();
	}

	private static BlockPos resolveQuickWaypointTargetPos(Minecraft client, BlockPos targetedPos) {
		if (client == null || client.level == null || targetedPos == null) {
			return null;
		}
		if (!areFoliageTargetsIgnored()) {
			return targetedPos;
		}
		if (!isFoliageBlock(client.level, targetedPos)) {
			return targetedPos;
		}

		BlockHitResult reclip = raycastBlockCollider(client);
		if (reclip == null || reclip.getType() != HitResult.Type.BLOCK) {
			return null;
		}
		BlockPos pos = reclip.getBlockPos();
		if (pos == null) {
			return null;
		}
		if (isFoliageBlock(client.level, pos)) {
			return null;
		}
		return pos;
	}

	private static boolean areFoliageTargetsIgnored() {
		ModConfig cfg = getConfig();
		return cfg == null || cfg.targetIgnoresFoliage == null || cfg.targetIgnoresFoliage;
	}

	private static boolean isFoliageBlock(Level level, BlockPos pos) {
		if (level == null || pos == null) {
			return false;
		}
		BlockState state = level.getBlockState(pos);
		if (state == null || state.isAir()) {
			return false;
		}
		if (state.getFluidState() != null && !state.getFluidState().isEmpty()) {
			return false;
		}
		if (state.is(BlockTags.FLOWERS) || state.is(BlockTags.SMALL_FLOWERS)) {
			return true;
		}
		if (state.getBlock() instanceof BushBlock) {
			return true;
		}
		if (!state.canBeReplaced()) {
			return false;
		}
		return state.getCollisionShape(level, pos).isEmpty();
	}

	private static BlockHitResult raycastBlockCollider(Minecraft client) {
		if (client == null || client.player == null || client.level == null) {
			return null;
		}
		double reach = client.player.blockInteractionRange();
		Vec3 from = client.player.getEyePosition(1.0f);
		Vec3 dir = client.player.getViewVector(1.0f);
		Vec3 to = from.add(dir.x * reach, dir.y * reach, dir.z * reach);
		ClipContext ctx = new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, client.player);
		return client.level.clip(ctx);
	}

	private enum QuickWaypointTapResult {
		NONE,
		CREATED_NORMAL,
		REMOVED_NORMAL,
		RESTORED_NORMAL,
		ADDED_TO_CLUMP,
		MOVED_INTO_CLUMP,
		REMOVED_FROM_CLUMP,
		LOCKED
	}

	private static QuickWaypointTapResult handleQuickWaypointTap(Minecraft client, BlockPos pos) {
		if (client == null || client.player == null || client.level == null) {
			if (client != null && client.gui != null && client.gui.getChat() != null) {
				client.gui.getChat().addMessage(Component.literal("wWaypoints: Join a world first."));
			}
			return QuickWaypointTapResult.NONE;
		}
		if (pos == null) {
			return QuickWaypointTapResult.NONE;
		}

		com.wwaypoints.client.WaypointMenuNavigation.State nav = WAYPOINT_MENU_NAV_BY_CONTEXT.get(foldedContextKeyForCurrent());
		QuickCreateContainer container = resolveQuickCreateContainer(nav);
		boolean allowClumpInteraction = nav == null || nav.stack().isEmpty() || nav.activeType() != com.wwaypoints.client.WaypointMenuNavigation.ScopeType.ITEM;

		QuickWaypointKey quickKey = quickWaypointKey(client, pos);
		Waypoint existing = waypointManager.getWaypointAt(pos);
		if (existing != null) {
			if (!allowsWaypointInWaypointMenuNavigationScope(existing.getId())) {
				return QuickWaypointTapResult.NONE;
			}
			if (existing.isLocked()) {
				if (client.gui != null && client.gui.getChat() != null) {
					client.gui.getChat().addMessage(Component.literal("wWaypoints: Waypoint is locked."));
				}
				return QuickWaypointTapResult.LOCKED;
			}
			if (existing.getType() == Waypoint.Type.CLUMP) {
				if (waypointManager.isClumpOpen(existing.getId())) {
					ClumpData.Member removed = waypointManager.removeMemberFromClump(existing.getId(), pos);
					if (removed != null) {
						ClumpData data = waypointManager.getClumpData(existing.getId());
						if (data == null || data.size() == 0) {
							waypointManager.removeWaypoint(existing);
						}
						saveWaypoints();
						return QuickWaypointTapResult.REMOVED_FROM_CLUMP;
					}
				}
				return QuickWaypointTapResult.NONE;
			}
			if (existing.getType() == Waypoint.Type.NORMAL) {
				Waypoint openClump = waypointManager.getSingleAdjacentOpenClump(pos);
				if (openClump != null && (!allowClumpInteraction || !allowsWaypointInWaypointMenuNavigationScope(openClump.getId()))) {
					openClump = null;
				}
				if (openClump != null && !openClump.isLocked()) {
					String name = existing.getName() != null ? existing.getName() : "";
					waypointManager.removeWaypoint(existing);
					waypointManager.addMemberToClump(openClump, pos, name);
					saveWaypoints();
					return QuickWaypointTapResult.MOVED_INTO_CLUMP;
				}
				if (quickKey != null) {
					QUICK_WAYPOINT_SESSION_CACHE.remove(quickKey);
				}
				waypointManager.removeWaypoint(existing);
				saveWaypoints();
				return QuickWaypointTapResult.REMOVED_NORMAL;
			}
			return QuickWaypointTapResult.NONE;
		}

		Waypoint openClump = waypointManager.getSingleAdjacentOpenClump(pos);
		if (openClump != null && (!allowClumpInteraction || !allowsWaypointInWaypointMenuNavigationScope(openClump.getId()))) {
			openClump = null;
		}
		if (openClump != null) {
			if (openClump.isLocked()) {
				if (client.gui != null && client.gui.getChat() != null) {
					client.gui.getChat().addMessage(Component.literal("wWaypoints: Waypoint is locked."));
				}
				return QuickWaypointTapResult.LOCKED;
			}
			waypointManager.addMemberToClump(openClump, pos, "");
			saveWaypoints();
			return QuickWaypointTapResult.ADDED_TO_CLUMP;
		}

		if (quickKey != null) {
			QUICK_WAYPOINT_SESSION_CACHE.remove(quickKey);
		}

		Waypoint created = waypointManager.createWaypoint(pos, "", pickNewWaypointColor(Waypoint.Type.NORMAL), DEFAULT_ICON_ID, false, Waypoint.Type.NORMAL);
		applyDefaultsToNewWaypoint(pos, created);
		applyQuickCreateContainerToWaypoint(created, container);
		boolean exitedDeaths = resetWaypointMenuNavigationIfDeathsFolderActive(nav);
		boolean navChanged = navigateToContainerAfterQuickCreateIfNeeded(nav, container);
		saveWaypoints();
		if (exitedDeaths || navChanged) {
			notifyWaypointMenuNavigationChangedIfOpen();
		}
		return QuickWaypointTapResult.CREATED_NORMAL;
	}

	private static boolean resetWaypointMenuNavigationIfDeathsFolderActive(com.wwaypoints.client.WaypointMenuNavigation.State nav) {
		if (nav == null || nav.activeType() != com.wwaypoints.client.WaypointMenuNavigation.ScopeType.FOLDER) {
			return false;
		}
		String folderId = nav.activeId();
		if (folderId == null || folderId.isBlank()) {
			return false;
		}
		Waypoint folder = waypointManager.getById(folderId);
		if (!isSystemDeathsFolder(folder)) {
			return false;
		}
		nav.resetToRoot();
		return true;
	}

	private static boolean navigateToContainerAfterQuickCreateIfNeeded(com.wwaypoints.client.WaypointMenuNavigation.State nav, QuickCreateContainer container) {
		if (nav == null || nav.activeType() != com.wwaypoints.client.WaypointMenuNavigation.ScopeType.ITEM || container == null) {
			return false;
		}
		java.util.List<com.wwaypoints.client.WaypointMenuNavigation.Entry> before = new java.util.ArrayList<>(nav.stack());

		String groupId = container.groupId();
		if (groupId != null && !groupId.isBlank()) {
			nav.enterGroup(groupId, waypointManager);
		} else {
			String folderId = container.folderId();
			if (folderId != null && !folderId.isBlank()) {
				nav.enterFolder(folderId, waypointManager);
			} else if (nav.canGoBack()) {
				nav.goBack();
			} else {
				nav.resetToRoot();
			}
		}
		return !before.equals(nav.stack());
	}

	private static void notifyWaypointMenuNavigationChangedIfOpen() {
		Minecraft mc = Minecraft.getInstance();
		if (mc != null && mc.screen instanceof com.wwaypoints.client.screen.WaypointListScreen s) {
			s.onExternalNavigationChanged();
		}
	}

	private static QuickCreateContainer resolveQuickCreateContainer(com.wwaypoints.client.WaypointMenuNavigation.State nav) {
		if (nav == null) {
			return new QuickCreateContainer(null, null);
		}
		java.util.List<com.wwaypoints.client.WaypointMenuNavigation.Entry> stack = nav.stack();
		if (stack.isEmpty()) {
			return new QuickCreateContainer(null, null);
		}

		int start = stack.size() - 1;
		com.wwaypoints.client.WaypointMenuNavigation.Entry last = stack.get(start);
		if (last != null && last.type() == com.wwaypoints.client.WaypointMenuNavigation.ScopeType.ITEM) {
			start--;
		}

		String folderCandidate = null;
		for (int i = start; i >= 0; i--) {
			com.wwaypoints.client.WaypointMenuNavigation.Entry e = stack.get(i);
			if (e == null || e.id() == null || e.id().isBlank() || e.type() == null) {
				continue;
			}
			if (e.type() == com.wwaypoints.client.WaypointMenuNavigation.ScopeType.GROUP) {
				Waypoint wp = waypointManager.getById(e.id());
				if (wp != null && wp.getType() == Waypoint.Type.GROUP) {
					return new QuickCreateContainer(null, e.id());
				}
			} else if (e.type() == com.wwaypoints.client.WaypointMenuNavigation.ScopeType.FOLDER) {
				Waypoint wp = waypointManager.getById(e.id());
				if (wp != null && wp.getType() == Waypoint.Type.FOLDER && !isSystemDeathsFolder(wp)) {
					folderCandidate = e.id();
					// Keep searching in case there is a deeper group entry.
				}
			}
		}

		return new QuickCreateContainer(folderCandidate, null);
	}

	private static void applyQuickCreateContainerToWaypoint(Waypoint created, QuickCreateContainer container) {
		if (created == null || container == null) {
			return;
		}
		String groupId = container.groupId();
		if (groupId != null && !groupId.isBlank()) {
			Waypoint group = waypointManager.getById(groupId);
			if (group != null && group.getType() == Waypoint.Type.GROUP) {
				waypointManager.addMemberToGroup(group, created);
				return;
			}
		}
		String folderId = container.folderId();
		if (folderId != null && !folderId.isBlank()) {
			Waypoint folder = waypointManager.getById(folderId);
			if (folder != null && folder.getType() == Waypoint.Type.FOLDER) {
				waypointManager.addMemberToFolder(folder, created);
			}
		}
	}

	private static void startQuickWaypointHoldSession(Minecraft client) {
		// Legacy entry point; current behavior uses enterQuickWaypointPaintMode.
		enterQuickWaypointPaintMode(client, false, false);
	}

	private static void finishQuickWaypointHoldSession(Minecraft client) {
		finishQuickWaypointPaintSession();
	}

	private static QuickWaypointTapResult safeHandleQuickWaypointTap(Minecraft client, BlockPos pos) {
		try {
			return handleQuickWaypointTap(client, pos);
		} catch (Throwable t) {
			LOGGER.error("Quick waypoint tap failed", t);
			if (client != null && client.gui != null && client.gui.getChat() != null) {
				client.gui.getChat().addMessage(Component.literal("wWaypoints: Quick create failed. Reopen the client and try again."));
			}
			return QuickWaypointTapResult.NONE;
		}
	}

	private static void safeFinishQuickWaypointHoldSession(Minecraft client) {
		try {
			finishQuickWaypointHoldSession(client);
		} catch (Throwable t) {
			LOGGER.error("Quick waypoint hold session finish failed", t);
		}
	}

	private static void enterQuickWaypointPaintMode(Minecraft client, boolean forceAddMode, boolean paintCurrentImmediately) {
		if (client == null || client.player == null || client.level == null) {
			return;
		}
		if (!quickWaypointHoverValid && !quickWaypointTapPerformed) {
			return;
		}

		long seedPosLong = quickWaypointTapPerformed ? quickWaypointTapPosLong : (quickWaypointHoverValid ? quickWaypointHoverPosLong : 0L);
		if (seedPosLong == 0L) {
			return;
		}
		long currentPosLong = quickWaypointHoverValid ? quickWaypointHoverPosLong : seedPosLong;

		quickWaypointHeld = true;
		startQuickWaypointPaintSessionAt(client, seedPosLong, forceAddMode);

		// Seed the paint session by ensuring the starting position is included.
		quickWaypointHasLastPaintPos = true;
		quickWaypointLastPaintPosLong = seedPosLong;
		paintAt(client, seedPosLong);

		if (paintCurrentImmediately && currentPosLong != seedPosLong) {
			quickWaypointLastPaintPosLong = currentPosLong;
			paintAt(client, currentPosLong);
		}
	}

	private static void tickQuickWaypointPaintSession(Minecraft client) {
		if (!quickWaypointHoverValid) {
			return;
		}
		long posLong = quickWaypointHoverPosLong;
		if (quickWaypointHasLastPaintPos && posLong == quickWaypointLastPaintPosLong) {
			return;
		}
		quickWaypointHasLastPaintPos = true;
		quickWaypointLastPaintPosLong = posLong;
		paintAt(client, posLong);
	}

	private static void startQuickWaypointPaintSessionAt(Minecraft client, long seedPosLong, boolean forceAddMode) {
		quickWaypointPaintSubtractMode = false;
		quickWaypointPaintSubtractSinglesOnly = false;
		quickWaypointPaintClumpId = null;
		quickWaypointPaintOwnClump = false;
		quickWaypointPaintDirty = false;
		com.wwaypoints.client.WaypointMenuNavigation.State nav = WAYPOINT_MENU_NAV_BY_CONTEXT.get(foldedContextKeyForCurrent());
		quickWaypointPaintContainer = resolveQuickCreateContainer(nav);
		quickWaypointPaintAllowClumpInteraction = nav == null || nav.stack().isEmpty() || nav.activeType() != com.wwaypoints.client.WaypointMenuNavigation.ScopeType.ITEM;

		if (client == null || client.player == null || client.level == null) {
			return;
		}
		if (seedPosLong == 0L) return;
		TMP_QUICK_POS.set(BlockPos.getX(seedPosLong), BlockPos.getY(seedPosLong), BlockPos.getZ(seedPosLong));
		if (forceAddMode) {
			return;
		}

		Waypoint clumpAt = waypointManager.getClumpAt(TMP_QUICK_POS);
		if (clumpAt != null && clumpAt.getType() == Waypoint.Type.CLUMP) {
			if (!allowsWaypointInWaypointMenuNavigationScope(clumpAt.getId())) {
				clumpAt = null;
			}
		}
		if (clumpAt != null && clumpAt.getType() == Waypoint.Type.CLUMP) {
			if (!clumpAt.isLocked() && waypointManager.isClumpOpen(clumpAt.getId())) {
				quickWaypointPaintSubtractMode = true;
				quickWaypointPaintClumpId = clumpAt.getId();
				return;
			}
		}

		Waypoint normalAt = waypointManager.getNormalAt(TMP_QUICK_POS);
		if (normalAt != null && normalAt.getType() == Waypoint.Type.NORMAL && !normalAt.isLocked()) {
			if (!allowsWaypointInWaypointMenuNavigationScope(normalAt.getId())) {
				return;
			}
			quickWaypointPaintSubtractMode = true;
			quickWaypointPaintSubtractSinglesOnly = true;
		}
	}

	private static void paintAt(Minecraft client, long posLong) {
		if (client == null || client.player == null || client.level == null) {
			return;
		}

		TMP_QUICK_POS.set(BlockPos.getX(posLong), BlockPos.getY(posLong), BlockPos.getZ(posLong));
		String seedNameForNewMember = "";

		if (quickWaypointPaintSubtractMode) {
			if (quickWaypointPaintSubtractSinglesOnly) {
				Waypoint normalAt = waypointManager.getNormalAt(TMP_QUICK_POS);
				if (normalAt == null || normalAt.isLocked()) {
					return;
				}
				if (!allowsWaypointInWaypointMenuNavigationScope(normalAt.getId())) {
					return;
				}
				waypointManager.removeWaypoint(normalAt);
				quickWaypointPaintDirty = true;
				return;
			}
			if (quickWaypointPaintClumpId == null) {
				return;
			}
			Waypoint clump = waypointManager.getById(quickWaypointPaintClumpId);
			ClumpData data = clump != null ? waypointManager.getClumpData(quickWaypointPaintClumpId) : null;
			if (clump == null || data == null || clump.getType() != Waypoint.Type.CLUMP) {
				return;
			}
			if (!waypointManager.isClumpOpen(quickWaypointPaintClumpId) || clump.isLocked()) {
				return;
			}
			if (!data.contains(TMP_QUICK_POS)) {
				return;
			}
			ClumpData.Member removed = waypointManager.removeMemberFromClump(quickWaypointPaintClumpId, TMP_QUICK_POS);
			if (removed != null) {
				quickWaypointPaintDirty = true;
				if (data.size() <= 0) {
					// If the clump is fully erased, remove it immediately so no "origin" block can re-render mid-hold.
					waypointManager.removeWaypoint(clump);
					quickWaypointPaintClumpId = null;
					quickWaypointPaintOwnClump = false;
				}
			}
			return;
		}

		if (quickWaypointPaintClumpId == null) {
			Waypoint adjacent = getSingleAdjacentOpenClumpFast(TMP_QUICK_POS);
			if (adjacent != null && (!quickWaypointPaintAllowClumpInteraction || !allowsWaypointInWaypointMenuNavigationScope(adjacent.getId()))) {
				adjacent = null;
			}
			if (adjacent != null && adjacent.getType() == Waypoint.Type.CLUMP && !adjacent.isLocked()) {
				quickWaypointPaintClumpId = adjacent.getId();
			} else {
				if (waypointManager.isOccupied(TMP_QUICK_POS)) {
					Waypoint normalAt = waypointManager.getNormalAt(TMP_QUICK_POS);
					if (normalAt == null || normalAt.isLocked()) {
						return;
					}
					if (!allowsWaypointInWaypointMenuNavigationScope(normalAt.getId())) {
						return;
					}
					seedNameForNewMember = normalAt.getName() != null ? normalAt.getName() : "";
					waypointManager.removeWaypoint(normalAt);
				}
				BlockPos stablePos = TMP_QUICK_POS.immutable();
				int clumpColor = pickNewWaypointColor(Waypoint.Type.CLUMP);
				Waypoint createdClump = waypointManager.createWaypoint(stablePos, "", clumpColor, DEFAULT_ICON_ID, false, Waypoint.Type.CLUMP);
				applyDefaultsToNewWaypoint(stablePos, createdClump);
				applyQuickCreateContainerToWaypoint(createdClump, quickWaypointPaintContainer);
				com.wwaypoints.client.WaypointMenuNavigation.State nav = WAYPOINT_MENU_NAV_BY_CONTEXT.get(foldedContextKeyForCurrent());
				boolean exitedDeaths = resetWaypointMenuNavigationIfDeathsFolderActive(nav);
				boolean navChanged = navigateToContainerAfterQuickCreateIfNeeded(nav, quickWaypointPaintContainer);
				if (exitedDeaths || navChanged) {
					notifyWaypointMenuNavigationChangedIfOpen();
				}
				quickWaypointPaintClumpId = createdClump.getId();
				quickWaypointPaintOwnClump = true;
				quickWaypointPaintDirty = true;
			}
		}

		Waypoint clump = waypointManager.getById(quickWaypointPaintClumpId);
		ClumpData data = clump != null ? waypointManager.getClumpData(quickWaypointPaintClumpId) : null;
		if (clump == null || data == null || clump.getType() != Waypoint.Type.CLUMP) {
			return;
		}
		if (!waypointManager.isClumpOpen(quickWaypointPaintClumpId) || clump.isLocked()) {
			return;
		}
		if (data.contains(TMP_QUICK_POS)) {
			return;
		}

		Waypoint existing = waypointManager.getWaypointAt(TMP_QUICK_POS);
		if (existing != null) {
			if (!allowsWaypointInWaypointMenuNavigationScope(existing.getId())) {
				return;
			}
			if (existing.getType() == Waypoint.Type.NORMAL) {
				if (existing.isLocked()) {
					return;
				}
				String name = existing.getName() != null ? existing.getName() : "";
				BlockPos stablePos = TMP_QUICK_POS.immutable();
				waypointManager.removeWaypoint(existing);
				if (waypointManager.addMemberToClump(clump, stablePos, name)) {
					quickWaypointPaintDirty = true;
				}
				return;
			}
			return;
		}
		if (waypointManager.addMemberToClump(clump, TMP_QUICK_POS.immutable(), seedNameForNewMember)) {
			quickWaypointPaintDirty = true;
		}
	}

	private static void finishQuickWaypointPaintSession() {
		if (quickWaypointPaintClumpId == null) {
			if (quickWaypointPaintDirty) {
				saveWaypoints();
			}
			return;
		}
		Waypoint clump = waypointManager.getById(quickWaypointPaintClumpId);
		ClumpData data = clump != null ? waypointManager.getClumpData(quickWaypointPaintClumpId) : null;
		if (clump == null || data == null || clump.getType() != Waypoint.Type.CLUMP) {
			if (quickWaypointPaintDirty) {
				saveWaypoints();
			}
			return;
		}
		if (data.size() <= 0) {
			waypointManager.removeWaypoint(clump);
			quickWaypointPaintDirty = true;
		} else if (quickWaypointPaintOwnClump) {
			ModConfig cfg = getConfig();
			boolean openDefault = cfg == null || cfg.clumpEditDefault;
			waypointManager.setClumpOpen(quickWaypointPaintClumpId, openDefault);
		}
		if (quickWaypointPaintDirty) {
			saveWaypoints();
		}
	}

	private static ItemStack findAutoPickStack(net.minecraft.world.entity.player.Player player) {
		if (player == null) return ItemStack.EMPTY;
		ItemStack main = player.getMainHandItem();
		if (isAutoPickStack(main)) {
			return main;
		}
		ItemStack off = player.getOffhandItem();
		if (isAutoPickStack(off)) {
			return off;
		}
		return ItemStack.EMPTY;
	}

	private static boolean isAutoPickStack(ItemStack stack) {
		if (stack == null || stack.isEmpty()) {
			return false;
		}
		try {
			var cd = stack.getComponents().get(DataComponents.CUSTOM_DATA);
			if (cd == null || cd.isEmpty()) {
				return false;
			}
			CompoundTag tag = cd.copyTag();
			if (tag == null || tag.isEmpty()) {
				return false;
			}
			CompoundTag pbv = tag.getCompoundOrEmpty("PublicBukkitValues");
			if (pbv.isEmpty()) {
				return false;
			}
			String civid = pbv.getStringOr("hoplite:civid", "");
			return AUTO_PICK_CIVID.equals(civid);
		} catch (Throwable ignored) {
			return false;
		}
	}

	private static int readAutoPickBlocks(ItemStack stack) {
		try {
			var cd = stack.getComponents().get(DataComponents.CUSTOM_DATA);
			if (cd == null || cd.isEmpty()) return 0;
			CompoundTag tag = cd.copyTag();
			if (tag == null || tag.isEmpty()) return 0;
			CompoundTag pbv = tag.getCompoundOrEmpty("PublicBukkitValues");
			if (pbv.isEmpty()) return 0;
			String key = "hoplite:trapper_pickaxe_blocks";
			int v = pbv.getIntOr(key, 0);
			if (v <= 0) {
				String s = pbv.getStringOr(key, "");
				v = s != null && !s.isBlank() ? Integer.parseInt(s.trim()) : 0;
			}
			if (v < AUTO_PICK_BLOCKS_MIN) v = AUTO_PICK_BLOCKS_MIN;
			if (v > AUTO_PICK_BLOCKS_MAX) v = AUTO_PICK_BLOCKS_MAX;
			return v;
		} catch (Throwable ignored) {
			return 0;
		}
	}

	private static String autoPickIconId() {
		return AUTO_PICK_WAYPOINT_ICON_ID;
	}

	private static void sendChat(Component message) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.gui != null && mc.gui.getChat() != null) {
			mc.gui.getChat().addMessage(message);
		}
	}

	private static Component onOffLine(String label, boolean enabled) {
		return Component.literal(label + ": ")
			.append(Component.literal(enabled ? "ON" : "OFF").withStyle(enabled ? ChatFormatting.GREEN : ChatFormatting.RED));
	}

	// (intentionally no "contains letters" guard; we support triples inside messages like "<player> 10 20 30")
}

