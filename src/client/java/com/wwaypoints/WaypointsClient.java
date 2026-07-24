package com.wwaypoints;

import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.screen.WaypointListScreen;
import com.wwaypoints.client.screen.ScreenPopupHost;
import com.wwaypoints.client.screen.StyledConfirmPopupScreen;
import com.wwaypoints.client.screen.WaypointCreatePreset;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.GroupData;
import com.wwaypoints.client.FolderData;
import com.wwaypoints.client.FolderNavigationKeybindService;
import com.wwaypoints.client.WaypointStorage;
import com.wwaypoints.client.WaypointWorldRenderer;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.ConfigStorage;
import com.wwaypoints.client.ModPaths;
import com.wwaypoints.client.ClientCommandRegistrar;
import com.wwaypoints.client.WaypointTemplates;
import com.wwaypoints.client.WaylandCursorRecoveryService;
import com.wwaypoints.client.WorldContextResolver;
import com.wwaypoints.client.WaypointFadeDefaults;
import com.wwaypoints.client.HideWaypointCycle;
import com.wwaypoints.client.KeyInputService;
import com.wwaypoints.client.ToggleSneakService;
import com.wwaypoints.client.ChatWaypointIntegration;
import com.wwaypoints.client.WaypointTemplateService;
import com.wwaypoints.client.SystemFolderService;
import com.wwaypoints.client.WaypointColorService;
import com.wwaypoints.client.WaypointMenuContextService;
import com.wwaypoints.client.WaypointDefaultsService;
import com.wwaypoints.client.WaypointDimensionProjectionService;
import com.wwaypoints.client.WorldBlockIconService;
import com.wwaypoints.client.WaypointTargetingService;
import com.wwaypoints.client.DeathWaypointService;
import com.wwaypoints.client.DeathWaypointRuntime;
import com.wwaypoints.client.HopliteAutoPickService;
import com.wwaypoints.client.HopliteSupplyDropService;
import com.wwaypoints.client.HopliteWaypointStyle;
import com.wwaypoints.client.ModKeybindings;
import com.wwaypoints.client.QuickWaypointController;
import com.wwaypoints.client.ServerTransferService;
import com.wwaypoints.client.StartupStateService;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import com.wwaypoints.client.mixin.RenderSetupAccessor;
import com.wwaypoints.client.mixin.RenderTypeAccessor;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.client.renderer.rendertype.OutputTarget;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.entity.player.Player;
import com.mojang.blaze3d.platform.InputConstants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import com.wwaypoints.render.WaypointOverlayLabelRenderer;

public class WaypointsClient implements ClientModInitializer {
	private static final Logger LOGGER = LoggerFactory.getLogger("wWaypoints");
	private static final String DEFAULT_ICON_ID = "minecraft:grass_block";
	private static String currentWorldId = "default";
	private static String currentDimensionId = "minecraft:overworld";
	private static String activeDimensionId = "minecraft:overworld";
	private static boolean menuDimensionOverrideActive;
	private static ModConfig config;
	private static final ModKeybindings keybindings = new ModKeybindings();
	private static final Map<String, QuickWaypointController> presetQuickWaypointControllers = new LinkedHashMap<>();
	private static final QuickWaypointController quickWaypointController = new QuickWaypointController(new QuickWaypointController.Context() {
		@Override public WaypointManager waypointManager() { return waypointManager; }
		@Override public ModConfig config() { return getConfig(); }
		@Override public KeyMapping createWaypointKey() { return keybindings.createWaypoint(); }
		@Override public String foldedContextKeyForCurrent() { return WaypointsClient.foldedContextKeyForCurrent(); }
		@Override public String defaultIconId() { return DEFAULT_ICON_ID; }
		@Override public boolean allowsWaypointInWaypointMenuNavigationScope(String waypointId) { return WaypointsClient.allowsWaypointInWaypointMenuNavigationScope(waypointId); }
		@Override public int pickNewWaypointColor(Waypoint.Type type) { return WaypointsClient.pickNewWaypointColor(type); }
		@Override public void applyDefaultsToNewWaypoint(BlockPos pos, Waypoint waypoint) { WaypointsClient.applyDefaultsToNewWaypoint(pos, waypoint); }
		@Override public void saveWaypoints() { WaypointsClient.saveWaypoints(); }
		@Override public void notifyWaypointMenuNavigationChangedIfOpen() { WaypointsClient.notifyWaypointMenuNavigationChangedIfOpen(); }
		@Override public Logger logger() { return LOGGER; }
	});
	
	public static final WaypointManager waypointManager = new WaypointManager();
	private static WaypointManager projectedRenderWaypointManager;
	private static String projectedRenderWorldId;
	private static String projectedRenderSourceDimensionId;
	private static String projectedRenderTargetDimensionId;
	private static final ServerTransferService serverTransferService = new ServerTransferService();
	private static final DeathWaypointRuntime deathWaypointRuntime = new DeathWaypointRuntime(new DeathWaypointRuntime.Context() {
		@Override public WaypointManager activeManager() { return waypointManager; }
		@Override public ModConfig config() { return getConfig(); }
		@Override public String currentWorldId() { return currentWorldId; }
		@Override public String activeDimensionId() { return activeDimensionId; }
		@Override public String resolveDimensionId(Minecraft client) { return WaypointsClient.resolveDimensionId(client); }
		@Override public String canonicalizeDimensionId(String raw) { return WaypointsClient.canonicalizeDimensionId(raw); }
		@Override public boolean syncDeathsFolder(WaypointManager manager, boolean enabled) { return syncDeathsFolderInManager(manager, enabled); }
		@Override public void saveWaypoints() { WaypointsClient.saveWaypoints(); }
		@Override public void saveConfig() { WaypointsClient.saveConfig(); }
	});

	public static boolean isSystemDeathsFolder(Waypoint waypoint) {
		return SystemFolderService.isDeathsFolder(waypoint);
	}

	private static boolean syncDeathsFolderInManager(WaypointManager mgr, boolean enabled) {
		return SystemFolderService.syncDeathsFolder(mgr, enabled, WaypointsClient::isDeathWaypointLike);
	}

	private static void log(String location, String message, Object data) {
		// Dev log removed.
	}

	public static void scheduleWaylandCursorRegrab(Minecraft client) {
		WaylandCursorRecoveryService.schedule(client);
	}

	public static int pickNewWaypointColor(Waypoint.Type type) {
		return WaypointColorService.pickNewWaypointColor(getConfig(), type);
	}

	public static KeyMapping getCreateWaypointKey() {
		return keybindings.createWaypoint();
	}

	public static KeyMapping getPresetCreateWaypointKey(String presetId) {
		return keybindings.presetCreateKey(presetId);
	}

	public static java.util.Collection<java.util.Map.Entry<String, KeyMapping>> getPresetCreateWaypointKeys() {
		return keybindings.presetCreateKeys();
	}

	public static void syncPresetCreateKeybindings() {
		keybindings.syncPresetCreateKeybindings();
	}

	public static KeyMapping getOpenWaypointMenuKey() {
		return keybindings.openWaypointMenu();
	}

	public static KeyMapping getOpenWaypointSettingsKey() {
		return keybindings.openWaypointSettings();
	}

	public static KeyMapping getToggleSneakKey() {
		return keybindings.toggleSneak();
	}

	public static boolean isToggleSneakEnabled() {
		return ToggleSneakService.isEnabled();
	}

	public static boolean shouldToggleSneakStaySneakedInContainers() {
		return ToggleSneakService.staySneakedInContainersEnabled(getConfig());
	}

	public static boolean areBetterSneakInteractionsEnabled() {
		return ToggleSneakService.betterInteractionsEnabled(getConfig());
	}

	public static boolean isBetterSneakSprintingEnabled() {
		return ToggleSneakService.betterSprintingEnabled(getConfig());
	}

	public static boolean isToggleSneakInteractionSuppressed() {
		return ToggleSneakService.interactionSuppressed();
	}

	public static boolean isToggleSneakVanillaSneakInteractionOverrideActive() {
		return ToggleSneakService.vanillaSneakInteractionOverrideActive(Minecraft.getInstance(), getConfig());
	}

	public static void pushToggleSneakInteractionSuppression() {
		ToggleSneakService.pushInteractionSuppression();
	}

	public static void popToggleSneakInteractionSuppression() {
		ToggleSneakService.popInteractionSuppression();
	}

	public static KeyMapping getHideWaypointsKey() {
		return keybindings.hideWaypoints();
	}

	public static KeyMapping getClearUnlockedKey() {
		return keybindings.clearUnlocked();
	}

	public static KeyMapping getSignGuiPopupToggleKey() {
		return keybindings.signGuiPopupToggle();
	}

	public static Component getKeybindDisplayLabel(KeyMapping mapping) {
		return KeyInputService.displayLabel(mapping);
	}

	public static InputConstants.Key resolveInputKey(net.minecraft.client.input.KeyEvent event) {
		return KeyInputService.resolve(event);
	}

	public static void rebindKeyMapping(KeyMapping mapping, InputConstants.Key key) {
		KeyInputService.rebind(mapping, key, keybindings.presetConflictMappings(mapping));
	}

	private static volatile int hideWaypointCycleIndex;

	public static boolean areWaypointsHidden() {
		return currentHideWaypointThreshold() >= HideWaypointCycle.HIDE_ALL;
	}

	public static int currentHideWaypointThreshold() {
		return HideWaypointCycle.activeThreshold(getConfig(), hideWaypointCycleIndex);
	}

	public static void applyConfig(ModConfig cfg) {
		if (cfg == null) {
			return;
		}
		config = cfg;
		hideWaypointCycleIndex = 0;
		saveConfig();
	}

	@Override
	public void onInitializeClient() {
		log("WaypointsClient.onInitializeClient", "Client initialization started", null);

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
		config = StartupStateService.load(config);
	}

	private static void registerClientCommands() {
		ClientCommandRegistrar.register(WaypointsClient::openWaypointMenuCreateFromChatCoords, WaypointsClient::createAutoPickTestWaypoint);
	}

	private static void registerRenderCallbacks() {
		WaypointWorldRenderer.register(waypointManager, () -> config);
		// Render after translucent terrain so waypoint fill blends over transparent blocks without hiding them.
		WorldRenderEvents.END_MAIN.register(WaypointWorldRenderer::renderEndMainTransparentImmediate);
		WorldRenderEvents.BEFORE_BLOCK_OUTLINE.register((context, outlineRenderState) -> WaypointWorldRenderer.shouldRenderVanillaBlockOutline());
		// Labels render in screen-space HUD overlay (not world geometry).
		HudRenderCallback.EVENT.register((guiGraphics, tickDelta) -> WaypointOverlayLabelRenderer.render(guiGraphics, tickDelta, getRenderWaypointManager(), getConfig()));
		HudRenderCallback.EVENT.register((guiGraphics, tickDelta) -> ToggleSneakService.renderIndicator(guiGraphics, getConfig()));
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
		keybindings.register(resolveVanillaSneakOrder());
	}

	private static void registerClientTickHandlers() {
		// Handle keybind presses
		ClientTickEvents.END_CLIENT_TICK.register(WaypointsClient::tickClient);
	}

	private static void tickClient(Minecraft client) {
		WaylandCursorRecoveryService.tick(client);
		tickWorldContext(client);
		tickServerTransferDetection(client);
		tickAutoSupplyDrops(client);
		tickDeathWaypoints(client);
		tickAutoPickWaypoints(client);
		maybeCreateDeathWaypointOnDeath(client);
		handlePresetCreateWaypointKeys(client);
		handleOpenWaypointMenuKey(client);
		handleOpenWaypointSettingsKey(client);
		handleToggleSneakKey(client);
		handleHideWaypointsKey(client);
		handleFolderNavigationKeybinds(client);
		handleSignGuiPopupToggleKey(client);
		handleClearUnlockedKey(client);
	}

	private static void handlePresetCreateWaypointKeys(Minecraft client) {
		keybindings.syncPresetCreateKeybindings();
		java.util.HashSet<String> activePresetIds = new java.util.HashSet<>();
		for (java.util.Map.Entry<String, KeyMapping> entry : keybindings.presetCreateKeys()) {
			String presetId = entry.getKey();
			if (presetId == null || presetId.isBlank() || entry.getValue() == null) {
				continue;
			}
			activePresetIds.add(presetId);
			quickWaypointControllerForPreset(presetId).tick(client);
		}
		presetQuickWaypointControllers.keySet().removeIf(id -> !activePresetIds.contains(id));
		KeyMapping legacyCreate = keybindings.createWaypoint();
		while (legacyCreate != null && legacyCreate.consumeClick()) {
			// Legacy mapping is no longer registered; this is only defensive for existing in-memory states.
		}
	}

	private static QuickWaypointController quickWaypointControllerForPreset(String presetId) {
		return presetQuickWaypointControllers.computeIfAbsent(presetId, id -> new QuickWaypointController(new QuickWaypointController.Context() {
			@Override public WaypointManager waypointManager() { return waypointManager; }
			@Override public ModConfig config() { return getConfig(); }
			@Override public KeyMapping createWaypointKey() { return keybindings.presetCreateKey(id); }
			@Override public String foldedContextKeyForCurrent() { return WaypointsClient.foldedContextKeyForCurrent(); }
			@Override public String defaultIconId() { return DEFAULT_ICON_ID; }
			@Override public boolean allowsWaypointInWaypointMenuNavigationScope(String waypointId) { return WaypointsClient.allowsWaypointInWaypointMenuNavigationScope(waypointId); }
			@Override public int pickNewWaypointColor(Waypoint.Type type) { return WaypointsClient.pickNewWaypointColorForPreset(id, type); }
			@Override public void applyDefaultsToNewWaypoint(BlockPos pos, Waypoint waypoint) { WaypointsClient.applyPresetDefaultsToWaypoint(waypoint, LabelPresetStore.findById(id)); }
			@Override public void saveWaypoints() { WaypointsClient.saveWaypoints(); }
			@Override public void notifyWaypointMenuNavigationChangedIfOpen() { WaypointsClient.notifyWaypointMenuNavigationChangedIfOpen(); }
			@Override public Logger logger() { return LOGGER; }
		}));
	}

	private static int pickNewWaypointColorForPreset(String presetId, Waypoint.Type type) {
		return pickNewWaypointColor(type);
	}

	private static void applyPresetDefaultsToWaypoint(Waypoint waypoint, LabelPreset preset) {
		if (waypoint == null || preset == null) {
			return;
		}
		waypoint.setRenderThroughWallsOverride(preset.blockThroughWalls);
		if (preset.outlineOpacityPercent >= 0) {
			waypoint.setOutlineOpacityPercentOverride(preset.outlineOpacityPercent);
		}
		if (preset.fillOpacityPercent >= 0) {
			waypoint.setFillOpacityPercentOverride(preset.fillOpacityPercent);
		}
		if (preset.outlineThickness != null && Float.isFinite(preset.outlineThickness)) {
			waypoint.setOutlineThicknessOverride(preset.outlineThickness);
		}
		if (LabelPresetStore.isBlockOnlyPreset(preset)) {
			waypoint.clearSourcePresetId();
			waypoint.clearLabelComposition();
			waypoint.clearLabelGlobals();
			waypoint.setDisplayMode(Waypoint.DisplayMode.BLOCK_ONLY);
			return;
		}
		waypoint.setSourcePresetId(preset.id);
		waypoint.clearLabelComposition();
		waypoint.clearLabelGlobals();
		waypoint.setLabelType(Waypoint.LabelType.STYLIST);
		waypoint.setDisplayMode(preset.blockRender ? Waypoint.DisplayMode.BOTH : Waypoint.DisplayMode.LABEL_ONLY);
	}

	private static void tickWorldContext(Minecraft client) {
		String dimNow = resolveDimensionId(client);
		if (dimNow != null && !dimNow.equals(currentDimensionId)) {
			clearProjectedRenderWaypoints();
			currentDimensionId = dimNow;
			if (!menuDimensionOverrideActive) {
				switchActiveDimension(currentDimensionId);
			}
		}
		if (menuDimensionOverrideActive && client != null && client.screen == null) {
			clearWaypointMenuDimensionOverride(client);
		}
		if (!menuDimensionOverrideActive && refreshRememberedDefaultBlockIcons()) {
			saveWaypoints();
		}
	}

	private static void handleOpenWaypointMenuKey(Minecraft client) {
		while (keybindings.openWaypointMenu().consumeClick()) {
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
		currentDimensionId = resolveDimensionId(client);
		if (projectedRenderWaypointsValidForCurrentWorld()) {
			menuDimensionOverrideActive = true;
			switchActiveDimension(projectedRenderSourceDimensionId);
		} else {
			clearProjectedRenderWaypoints();
			menuDimensionOverrideActive = false;
			switchActiveDimension(currentDimensionId);
		}
		try {
			waypointManager.applyWaypointMenuSortNow(client.player != null ? client.player.blockPosition() : null);
		} catch (Throwable ignored) {
		}
		WaypointTargetingService.InteractionPosition interaction = resolveInteractionPos(client);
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
		while (keybindings.openWaypointSettings().consumeClick()) {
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
		while (keybindings.toggleSneak().consumeClick()) {
			ToggleSneakService.toggle(client);
		}
		ToggleSneakService.tickKeybindOverrides(client, getConfig());
	}

	private static void handleHideWaypointsKey(Minecraft client) {
		while (keybindings.hideWaypoints().consumeClick()) {
			ModConfig cfg = getConfig();
			hideWaypointCycleIndex = HideWaypointCycle.nextIndex(cfg, hideWaypointCycleIndex);
			if (client.gui == null) {
				continue;
			}
			int threshold = HideWaypointCycle.activeThreshold(cfg, hideWaypointCycleIndex);
			Component msg = threshold == HideWaypointCycle.SHOW_ALL
				? Component.literal("Showing waypoints")
				: (threshold == HideWaypointCycle.HIDE_ALL
					? Component.literal("Hiding all waypoints")
					: Component.literal("Showing waypoints within " + threshold + " blocks"));
			showActionbarStyleFeedback(client, msg);
		}
	}

	private static void handleFolderNavigationKeybinds(Minecraft client) {
		FolderNavigationKeybindService.tick(
			client,
			waypointManager,
			getWaypointMenuNavigationForCurrentContext(),
			WaypointsClient::saveWaypoints,
			WaypointsClient::notifyWaypointMenuNavigationChangedIfOpen,
			msg -> showActionbarStyleFeedback(client, msg)
		);
	}

	private static void handleSignGuiPopupToggleKey(Minecraft client) {
		while (keybindings.signGuiPopupToggle().consumeClick()) {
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
		while (keybindings.clearUnlocked().consumeClick()) {
			if (client.player == null || client.level == null) {
				showJoinWorldFirst(client);
				continue;
			}

			Screen prev = client.screen;
			Component title = Component.literal("Clear unlocked waypoints?");
			Component desc = Component.literal("This cannot be undone.");
			ScreenPopupHost.open(prev, new StyledConfirmPopupScreen(prev, title, desc, confirmed -> {
				Minecraft mc = Minecraft.getInstance();
				if (confirmed) {
					waypointManager.clearUnlocked();
					saveWaypoints();
					if (mc.gui != null && mc.gui.getChat() != null) {
						mc.gui.getChat().addMessage(Component.literal("wWaypoints: Cleared unlocked waypoints."));
					}
				}
			}));
		}
	}

	private static void showJoinWorldFirst(Minecraft client) {
		if (client.gui != null && client.gui.getChat() != null) {
			client.gui.getChat().addMessage(Component.literal("wWaypoints: Join a world first."));
		}
	}

	private static void registerChatHandlers() {
		ChatWaypointIntegration.register(WaypointsClient::getConfig, WaypointsClient::openWaypointMenuCreateFromChatCoords, WaypointsClient::maybeCreateHopliteSupplyDrop);
	}

	private static void registerWorldLifecycleHandlers() {
		// Load/save per world
		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> handleWorldJoin(client));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> handleWorldDisconnect());
		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
			if (WaypointStorage.getActiveLocation() != null) {
				saveWaypoints();
			}
			WaypointStorage.flushPendingSaves();
		});
	}

	private static void handleWorldJoin(Minecraft client) {
		WaypointStorage.flushPendingSaves();
		String resolvedWorldId = WorldContextResolver.worldId(client);
		String legacyWorldId = WorldContextResolver.legacyWorldId(client);
		serverTransferService.onWorldJoin(client);
		currentWorldId = resolvedWorldId;
		currentDimensionId = resolveDimensionId(client);
		activeDimensionId = currentDimensionId;
		WaypointStorage.setActiveLocation(WorldContextResolver.worldLocation(client, resolvedWorldId));
		LabelPresetStore.ensureLoaded();
		menuDimensionOverrideActive = false;
		clearProjectedRenderWaypoints();
		resetDeathTracking();

		migrateWorldIdsIfNeeded(client, resolvedWorldId, legacyWorldId);
		WaypointStorage.LoadResult loaded = loadCurrentWorldWaypoints(legacyWorldId);
		applyFoldedStateFromLoad(currentWorldId, currentDimensionId, loaded);
		waypointManager.replaceAll(loaded.waypoints(), loaded.clumpsById(), loaded.groupsById(), loaded.foldersById());
		sanitizeWaypointMenuNavigationForCurrentContext();
		migrateLegacyRenderThroughWallsDefaults();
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
		WaypointStorage.flushPendingSaves();
		serverTransferService.onWorldDisconnect();
		resetDeathTracking();
		clearProjectedRenderWaypoints();
		WaypointStorage.clearActiveLocation();
	}

	private static void resetDeathTracking() {
		deathWaypointRuntime.reset();
	}

	private static void tickAutoSupplyDrops(Minecraft client) {
		HopliteSupplyDropService.tickArrivalCleanup(client, waypointManager, getConfig(), WaypointsClient::saveWaypoints, wp -> resolveDeleteOnArrivalFadeEndBlocks(wp, getConfig()));
	}

	private static void tickDeathWaypoints(Minecraft client) {
		deathWaypointRuntime.tickCleanup(client);
	}

	private static boolean isDeathWaypointLike(Waypoint wp) {
		return DeathWaypointService.isDeathWaypointLike(wp);
	}

	public static void enforceDeathWaypointLimitNow() {
		deathWaypointRuntime.enforceLimitNow();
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
		deathWaypointRuntime.syncHiddenStateAfterToggle(enabled);
	}

	private static void tickAutoPickWaypoints(Minecraft client) {
		HopliteAutoPickService.tickArrivalCleanup(client, waypointManager, getConfig(), WaypointsClient::saveWaypoints, wp -> resolveDeleteOnArrivalFadeEndBlocks(wp, getConfig()));
	}

	private static void maybeCreateDeathWaypointOnDeath(Minecraft client) {
		deathWaypointRuntime.maybeCreateOnDeath(client);
	}

	public static boolean isSystemHopliteFolder(Waypoint waypoint) {
		return SystemFolderService.isHopliteFolder(waypoint);
	}

	private static boolean isHopliteWaypoint(Waypoint waypoint) {
		return waypoint != null && (waypoint.isAutoSupplyDrop() || waypoint.isAutoPickWaypoint() || isAutoPickWaypoint(waypoint));
	}

	private static boolean syncHopliteFolderInManager(WaypointManager mgr, boolean enabled) {
		return SystemFolderService.syncHopliteFolder(mgr, enabled, WaypointsClient::isHopliteWaypoint);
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

	private static void tickServerTransferDetection(Minecraft client) {
		String transferWorldId = serverTransferService.detectTransferredWorldId(client, currentWorldId);
		if (transferWorldId == null || transferWorldId.isBlank() || transferWorldId.equals(currentWorldId)) {
			return;
		}
		switchServerBackendWorld(client, transferWorldId);
	}

	private static void switchServerBackendWorld(Minecraft client, String nextWorldId) {
		if (client == null || nextWorldId == null || nextWorldId.isBlank()) {
			return;
		}
		saveWaypoints();
		WaypointStorage.flushPendingSaves();
		currentWorldId = nextWorldId;
		currentDimensionId = resolveDimensionId(client);
		activeDimensionId = currentDimensionId;
		menuDimensionOverrideActive = false;
		clearProjectedRenderWaypoints();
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

	public static void saveWaypoints() {
		if (currentWorldId == null) {
			return;
		}
		sanitizeWaypointMenuNavigationForCurrentContext();
		String dimId = canonicalizeDimensionId(activeDimensionId);

		WaypointStorage.saveByDimensionIdAsync(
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
		WaypointStorage.flushPendingSaves();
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
		Minecraft client = Minecraft.getInstance();
		if (client == null || client.player == null) {
			return null;
		}
		return new WaypointTemplateService(waypointManager, DEFAULT_ICON_ID).capture(
			group,
			desiredNameRaw,
			standingWaypointPos(client.player),
			WaypointTemplates.Facing.fromPlayer(client)
		);
	}

	public static boolean applyTemplate(WaypointTemplates.Template template) {
		Minecraft client = Minecraft.getInstance();
		if (client == null || client.player == null) {
			return false;
		}
		boolean applied = new WaypointTemplateService(waypointManager, DEFAULT_ICON_ID).apply(
			template,
			standingWaypointPos(client.player),
			WaypointTemplates.Facing.fromPlayer(client)
		);
		if (applied) {
			saveWaypoints();
		}
		return applied;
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

	public static WaypointManager getRenderWaypointManager() {
		if (projectedRenderWaypointManager == null) {
			return waypointManager;
		}
		if (!projectedRenderWaypointsValidForCurrentWorld()) {
			clearProjectedRenderWaypoints();
			return waypointManager;
		}
		return projectedRenderWaypointManager;
	}

	private static boolean projectedRenderWaypointsValidForCurrentWorld() {
		if (projectedRenderWaypointManager == null) {
			return false;
		}
		String current = canonicalizeDimensionId(currentDimensionId);
		if (!current.equals(projectedRenderTargetDimensionId)) {
			return false;
		}
		if (currentWorldId == null || !currentWorldId.equals(projectedRenderWorldId)) {
			return false;
		}
		if (!WaypointDimensionProjectionService.canProject(projectedRenderSourceDimensionId, projectedRenderTargetDimensionId)) {
			return false;
		}
		return true;
	}

	private static boolean projectedRenderWaypointsActiveForRendering() {
		return projectedRenderWaypointsValidForCurrentWorld();
	}

	private static void clearProjectedRenderWaypoints() {
		projectedRenderWaypointManager = null;
		projectedRenderWorldId = null;
		projectedRenderSourceDimensionId = null;
		projectedRenderTargetDimensionId = null;
	}

	private static WaypointManager createProjectedRenderWaypoints(String sourceDimensionId, String targetDimensionId) {
		String source = canonicalizeDimensionId(sourceDimensionId);
		String target = canonicalizeDimensionId(targetDimensionId);
		if (!WaypointDimensionProjectionService.canProject(source, target)) {
			return null;
		}
		return WaypointDimensionProjectionService.projectManager(waypointManager, source, target);
	}

	private static void activateProjectedRenderWaypoints(String sourceDimensionId, String targetDimensionId, WaypointManager projected) {
		if (projected == null || currentWorldId == null) {
			clearProjectedRenderWaypoints();
			return;
		}
		projectedRenderWaypointManager = projected;
		projectedRenderWorldId = currentWorldId;
		projectedRenderSourceDimensionId = canonicalizeDimensionId(sourceDimensionId);
		projectedRenderTargetDimensionId = canonicalizeDimensionId(targetDimensionId);
	}

	private static String foldedContextKeyForRendering() {
		if (projectedRenderWaypointsActiveForRendering()) {
			return foldedContextKey(projectedRenderWorldId, projectedRenderSourceDimensionId);
		}
		return foldedContextKeyForCurrent();
	}

	public static com.wwaypoints.client.WaypointMenuNavigation.State getRenderWaypointMenuNavigation() {
		return WaypointMenuContextService.navigation(foldedContextKeyForRendering());
	}

	public static boolean isRenderWaypointMenuItemFocusActive() {
		return WaypointMenuContextService.itemFocusActive(foldedContextKeyForRendering());
	}

	public static boolean allowsWaypointInRenderNavigationScope(WaypointManager manager, String waypointId) {
		WaypointManager renderManager = manager != null ? manager : getRenderWaypointManager();
		return WaypointMenuContextService.allowsWaypoint(foldedContextKeyForRendering(), renderManager, waypointId);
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
		return WaypointMenuContextService.contextKey(worldId, dimensionId, WaypointsClient::canonicalizeDimensionId);
	}

	private static String foldedContextKeyForCurrent() {
		return foldedContextKey(currentWorldId, activeDimensionId);
	}

	public static java.util.Set<String> getFoldedGroupIdsForCurrentContext() {
		return WaypointMenuContextService.foldedGroupIds(foldedContextKeyForCurrent());
	}

	public static java.util.Set<String> getFoldedFolderIdsForCurrentContext() {
		return WaypointMenuContextService.foldedFolderIds(foldedContextKeyForCurrent());
	}

	public static com.wwaypoints.client.WaypointMenuNavigation.State getWaypointMenuNavigationForCurrentContext() {
		return WaypointMenuContextService.navigation(foldedContextKeyForCurrent());
	}

	public static boolean isWaypointMenuItemFocusActive() {
		return WaypointMenuContextService.itemFocusActive(foldedContextKeyForCurrent());
	}

	public static void setWaypointMenuNavigationForCurrentContext(List<com.wwaypoints.client.WaypointMenuNavigation.Entry> stack) {
		WaypointMenuContextService.setNavigation(foldedContextKeyForCurrent(), stack);
	}

	public static boolean allowsWaypointInWaypointMenuNavigationScope(String waypointId) {
		return WaypointMenuContextService.allowsWaypoint(foldedContextKeyForCurrent(), waypointManager, waypointId);
	}

	private static void sanitizeWaypointMenuNavigationForCurrentContext() {
		WaypointMenuContextService.sanitizeNavigation(foldedContextKeyForCurrent(), waypointManager);
	}

	public static void setFoldedGroupIdsForCurrentContext(java.util.Set<String> foldedIds) {
		WaypointMenuContextService.setFoldedGroupIds(foldedContextKeyForCurrent(), foldedIds);
	}

	public static void setFoldedFolderIdsForCurrentContext(java.util.Set<String> foldedIds) {
		WaypointMenuContextService.setFoldedFolderIds(foldedContextKeyForCurrent(), foldedIds);
	}

	public static void setWaypointMenuDimensionOverride(String dimensionId) {
		String canonical = canonicalizeDimensionId(dimensionId);
		clearProjectedRenderWaypoints();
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
		String viewedDimensionId = canonicalizeDimensionId(activeDimensionId);
		String actualDimensionId = canonicalizeDimensionId(resolveDimensionId(client));
		WaypointManager projected = createProjectedRenderWaypoints(viewedDimensionId, actualDimensionId);
		menuDimensionOverrideActive = false;
		currentDimensionId = actualDimensionId;
		switchActiveDimension(currentDimensionId);
		activateProjectedRenderWaypoints(viewedDimensionId, actualDimensionId, projected);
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

	public static void resetConfigToDefaults() {
		config = ConfigStorage.createDefaultConfig();
		hideWaypointCycleIndex = 0;
		resetModKeyMappingsToDefaults();
		syncDeathWaypointsHiddenStateAfterToggle(config.deathWaypoints);
		com.wwaypoints.render.WaypointOverlayLabelRenderer.clearSpriteCache();
		saveConfig();
	}

	private static void resetModKeyMappingsToDefaults() {
		keybindings.resetToDefaults();
	}

	/**
	 * Returns the "standing" block position for placing a waypoint at the player's feet.
	 *
	 * Half-block rule: if the player's feet are halfway (or more) into the current block column,
	 * use that block instead of the block below. This fixes slabs/paths/soul-sand/etc placing one block too low,
	 * while leaving thin blocks like carpet/snow unaffected.
	 */
	public static BlockPos standingWaypointPos(Player player) {
		return WaypointTargetingService.standingWaypointPos(player);
	}

	private static WaypointTargetingService.InteractionPosition resolveInteractionPos(Minecraft client) {
		return WaypointTargetingService.resolveInteractionPos(client);
	}

	private static String iconIdForWorldBlock(BlockPos pos) {
		return WorldBlockIconService.iconIdForWorldBlock(pos);
	}

	public static void applyDefaultsToNewWaypoint(BlockPos pos, Waypoint waypoint) {
		WaypointDefaultsService.applyDefaultsToNewWaypoint(
			pos,
			waypoint,
			getConfig(),
			waypointManager,
			WaypointsClient::iconIdForWorldBlock,
			WaypointsClient::saveConfig
		);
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
		WaypointMenuContextService.applyFoldedState(foldedContextKey(worldId, dimensionId), loaded);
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
		WaypointStorage.flushPendingSaves();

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
		return WorldBlockIconService.resolvePendingBlockIconImports(waypointManager);
	}

	private static boolean refreshRememberedDefaultBlockIcons() {
		return WorldBlockIconService.refreshRememberedDefaultBlockIcons(waypointManager, getConfig());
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
		String viewedDimensionId = canonicalizeDimensionId(activeDimensionId);
		String actualDimensionId = canonicalizeDimensionId(resolveDimensionId(client));
		WaypointManager projected = createProjectedRenderWaypoints(viewedDimensionId, actualDimensionId);
		menuDimensionOverrideActive = false;
		currentDimensionId = actualDimensionId;
		switchActiveDimension(currentDimensionId);
		activateProjectedRenderWaypoints(viewedDimensionId, actualDimensionId, projected);
	}

	public static Component withClickableCoords(Component message) {
		return ChatWaypointIntegration.withClickableCoords(message);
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
			WaypointCreatePreset preset = new WaypointCreatePreset("Chat waypoint", x, y, z, yAsHint);
			mc2.setScreen(new WaypointListScreen(null, null, preset));
		});
	}

	private static void maybeCreateHopliteSupplyDrop(int x, int z) {
		HopliteSupplyDropService.maybeCreate(x, z, waypointManager, getConfig(), DEFAULT_ICON_ID, () -> {
			syncHopliteFolderInManager(waypointManager, true);
			saveWaypoints();
		});
	}

	private static boolean createAutoPickTestWaypoint(Minecraft client) {
		if (client == null || client.player == null) {
			return false;
		}
		BlockPos pos = client.player.blockPosition();
		if (waypointManager.isOccupied(pos)) {
			client.player.displayClientMessage(Component.literal("wWaypoints: Block is already occupied by a waypoint."), true);
			return false;
		}
		Waypoint created = waypointManager.createWaypoint(pos, "AutoPick Test", HopliteAutoPickService.WAYPOINT_COLOR, HopliteAutoPickService.waypointIconId(), false, Waypoint.Type.NORMAL);
		created.setAutoPickWaypoint(true);
		applyHopliteAppearance(created, getConfig().hopliteAutoPickAppearance);
		created.setDeleteOnArrivalOverride(false);
		syncHopliteFolderInManager(waypointManager, true);
		saveWaypoints();
		return true;
	}

	private static void handleAutoPickUse(net.minecraft.world.entity.player.Player player, net.minecraft.world.phys.BlockHitResult providedHit) {
		HopliteAutoPickService.handleUse(player, providedHit, waypointManager, getConfig(), () -> {
			syncHopliteFolderInManager(waypointManager, true);
			saveWaypoints();
		});
	}

	private static void applyHopliteAppearance(Waypoint waypoint, ModConfig.HopliteAppearance appearance) {
		HopliteWaypointStyle.apply(waypoint, appearance, isAutoPickWaypoint(waypoint));
	}

	public static boolean isAutoPickWaypoint(Waypoint waypoint) {
		return HopliteAutoPickService.isWaypoint(waypoint);
	}

	public static float autoPickArrivalAlphaMul(Waypoint waypoint) {
		return HopliteAutoPickService.arrivalAlphaMul(waypoint);
	}

	private static void notifyWaypointMenuNavigationChangedIfOpen() {
		Minecraft mc = Minecraft.getInstance();
		if (mc != null && mc.screen instanceof com.wwaypoints.client.screen.WaypointListScreen s) {
			s.onExternalNavigationChanged();
		}
	}

	// (intentionally no "contains letters" guard; we support triples inside messages like "<player> 10 20 30")
}

