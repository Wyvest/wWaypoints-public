package com.wwaypoints.dev.nativerender;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.wwaypoints.client.compat.ClientScreenCompat;
import com.wwaypoints.client.screen.ScreenPopupHost;
import com.wwaypoints.client.screen.SettingsScreen;
import com.wwaypoints.client.screen.WaypointListScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Locale;
import java.util.function.Consumer;

/** Game-thread state machine for opt-in real-render parity checks. */
public final class NativeRenderTestController {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final String ENABLED = "wwaypoints.nativeParity.enabled";
	private static final String OUTPUT = "wwaypoints.nativeParity.outputDir";
	private static final String TARGET = "wwaypoints.nativeParity.target";
	private static final String SCENARIOS = "wwaypoints.nativeParity.scenarios";
	private static final String AUTO_STOP = "wwaypoints.nativeParity.autoStop";
	private static final JsonArray ASSERTIONS = new JsonArray();
	private static final JsonArray CAPTURES = new JsonArray();
	private static final JsonArray WORLD_EVIDENCE = new JsonArray();
	private static final String[] WORLD_MODES = {
		"baseline", "visible-depth", "through-walls", "opacity-0", "opacity-50", "opacity-100", "labels"
	};

	private static Stage stage = Stage.WAIT_FOR_CLIENT;
	private static Path outputDir;
	private static Path sentinel;
	private static SettingsScreen screen;
	private static NativeOpacityScreen opacityScreen;
	private static NativeTooltipScreen tooltipScreen;
	private static WaypointListScreen listScreen;
	private static long ticks;
	private static long readyAt;
	private static boolean capturePending;
	private static boolean finished;
	private static long stopAt;
	private static long titleStableAt;
	private static int worldModeIndex;
	private static boolean copiedWorldUpgradeConfirmed;
	private static boolean copiedWorldJoinConfirmed;

	private NativeRenderTestController() {
	}

	public static void tick(Minecraft client) {
		if (!Boolean.getBoolean(ENABLED) || finished) {
			if (finished && stopAt > 0 && ++ticks >= stopAt) stop(client);
			return;
		}
		ticks++;
		try {
			initializeOutput();
			if (capturePending || ticks < readyAt) return;
			switch (stage) {
				case WAIT_FOR_CLIENT -> waitForClient(client);
				case OPEN_STYLIST -> openStylist(client);
				case CAPTURE_STYLIST -> captureStylist(client);
				case OPEN_OPACITY -> openOpacity(client);
				case CAPTURE_OPACITY -> captureOpacity(client);
				case OPEN_TOOLTIP -> openTooltip(client);
				case CAPTURE_TOOLTIP -> captureTooltip(client);
				case OPEN_RESET_PAGE -> openResetPage(client);
				case CAPTURE_RESET_PAGE -> captureResetPage(client);
				case OPEN_POPUP -> openPopup();
				case CAPTURE_POPUP -> capturePopup(client);
				case EXERCISE_POPUP_INPUT -> exercisePopupInput();
				case WAIT_FOR_RESET -> verifyResetCompleted();
				case CAPTURE_RESET_COMPLETE -> captureResetComplete(client);
				case WAIT_FOR_WORLD -> waitForWorld(client);
				case SET_WORLD_MODE -> setWorldMode();
				case CAPTURE_WORLD_MODE -> captureWorldMode(client);
				case OPEN_LIST -> openList(client);
				case CAPTURE_LIST_ROOT -> captureListRoot(client);
				case EXERCISE_LIST_SINGLE_CLICK -> exerciseListSingleClick();
				case EXERCISE_LIST_DOUBLE_CLICK -> exerciseListDoubleClick();
				case CAPTURE_LIST_ITEM -> captureListItem(client);
				case OPEN_DETACHED_STYLIST -> openDetachedStylist(client);
				case CAPTURE_DETACHED_STYLIST -> captureDetachedStylist(client);
				case CLEANUP_WORLD -> cleanupWorld();
				case COMPLETE -> complete(client);
			}
		} catch (Throwable failure) {
			fail(client, failure);
		}
	}

	private static void initializeOutput() throws Exception {
		if (outputDir != null) return;
		String raw = System.getProperty(OUTPUT, "").trim();
		if (raw.isEmpty()) throw new IllegalStateException("Missing -D" + OUTPUT);
		outputDir = Path.of(raw).toAbsolutePath().normalize();
		Files.createDirectories(outputDir.resolve("screenshots"));
		writeState("starting", "bootstrap", null);
	}

	private static void waitForClient(Minecraft client) throws Exception {
		Object currentScreen = client == null ? null : ClientScreenCompat.screen(client);
		boolean world = hasScenario("world");
		String copiedProfile = System.getProperty("wwaypoints.nativeParity.copiedWorldProfile", "");
		if (world && !copiedWorldUpgradeConfirmed && !copiedProfile.isBlank()
			&& currentScreen instanceof net.minecraft.client.gui.screens.BackupConfirmScreen backup) {
			verifyCopiedWorldProfile(copiedProfile);
			copiedWorldUpgradeConfirmed = true;
			((net.minecraft.client.gui.screens.BackupConfirmScreen.Listener) NativeParityAccess.read(backup, "onProceed"))
				.proceed(false, false);
			check("world-copied-profile-upgrade", true, "isolated copied world", copiedProfile);
			readyAt = ticks + 20;
			return;
		}
		if (world && !copiedWorldJoinConfirmed && !copiedProfile.isBlank()
			&& currentScreen instanceof net.minecraft.client.gui.screens.ConfirmScreen confirmation
			&& confirmation.getTitle().getString().equals(
				net.minecraft.network.chat.Component.translatable("upgradeWorld.done").getString())) {
			verifyCopiedWorldProfile(copiedProfile);
			copiedWorldJoinConfirmed = true;
			((it.unimi.dsi.fastutil.booleans.BooleanConsumer) NativeParityAccess.read(confirmation, "callback")).accept(true);
			check("world-copied-profile-join-after-upgrade", true, "join upgraded copy", copiedProfile);
			readyAt = ticks + 20;
			return;
		}
		boolean ready = client != null && client.font != null && (world
			? client.level != null && client.player != null
			: currentScreen != null && currentScreen.getClass().getName().equals("net.minecraft.client.gui.screens.TitleScreen"));
		if (!ready) {
			titleStableAt = 0;
			readyAt = ticks + 2;
			return;
		}
		if (titleStableAt == 0) {
			titleStableAt = ticks + 60;
			writeState("running", "title-stability", null);
			readyAt = ticks + 2;
			return;
		}
		if (ticks < titleStableAt) return;
		if (hasScenario("snow")) {
			mergeScenario("snow", NativeSnowParityScenario.validateInitializedBlocks());
			stage = Stage.COMPLETE;
		} else if (hasScenario("gui")) {
			JsonObject keys = NativeGuiScenario.keybindingEvidence();
			check("initial-native-keybindings-unique", keys.getAsJsonArray("duplicates").isEmpty(), true, keys);
			sentinel = NativeGuiScenario.preparePersistentSentinel();
			writeState("running", "prepare-gui", null);
			stage = Stage.OPEN_STYLIST;
		} else {
			writeState("running", "prepare-world", null);
			stage = Stage.WAIT_FOR_WORLD;
		}
	}

	private static void verifyCopiedWorldProfile(String copiedProfile) {
		if (!Path.of(copiedProfile).toAbsolutePath().normalize().equals(
			com.wwaypoints.client.ModPaths.gameDir().toAbsolutePath().normalize())) {
			throw new IllegalStateException("World upgrade confirmation requires the explicitly copied profile");
		}
	}

	private static void openStylist(Minecraft client) {
		screen = NativeGuiScenario.openPrimaryStylist(client);
		check("primary-stylist-opened", screen != null, "SettingsScreen", className(ClientScreenCompat.screen(client)));
		stage = Stage.CAPTURE_STYLIST;
		readyAt = ticks + 20;
	}

	private static void captureStylist(Minecraft client) throws Exception {
		JsonObject layout = NativeGuiScenario.stylistLayout(screen);
		JsonObject canvas = layout.getAsJsonObject("canvas");
		check("stylist-canvas-layout", positive(canvas, "width") && positive(canvas, "height"), true, layout);
		int visibleElements = 0;
		for (JsonElement element : layout.getAsJsonArray("elements")) {
			JsonObject rect = element.getAsJsonObject();
			if (positive(rect, "width") && positive(rect, "height")) visibleElements++;
		}
		check("stylist-elements-laid-out", visibleElements >= 2, ">=2", visibleElements);
		requestCapture(client, "01-label-stylist.png", layout, stats -> {
			JsonObject region = regionStats(stats, layout.getAsJsonObject("canvas"));
			check("stylist-native-pixels", region.get("brightPixels").getAsLong() >= 8,
				">=8 bright pixels in native canvas", region);
			stage = Stage.OPEN_OPACITY;
			readyAt = ticks + 2;
		});
	}

	private static void openOpacity(Minecraft client) {
		opacityScreen = new NativeOpacityScreen();
		client.setScreen(opacityScreen);
		stage = Stage.CAPTURE_OPACITY;
		readyAt = ticks + 8;
	}

	private static void captureOpacity(Minecraft client) throws Exception {
		JsonObject layout = opacityScreen.layout();
		check("opacity-fixture-layout", layout.getAsJsonArray("cells").size() == 16, 16,
			layout.getAsJsonArray("cells").size());
		requestCapture(client, "02-opacity-sweep.png", layout, stats -> {
			stage = Stage.OPEN_TOOLTIP;
			readyAt = ticks + 2;
		});
	}

	private static void openTooltip(Minecraft client) {
		tooltipScreen = new NativeTooltipScreen();
		client.setScreen(tooltipScreen);
		stage = Stage.CAPTURE_TOOLTIP;
		readyAt = ticks + 6;
	}

	private static void captureTooltip(Minecraft client) throws Exception {
		JsonObject layout = tooltipScreen.layout();
		check("tooltip-non-unit-render-scale", layout.get("renderScale").getAsFloat() != 1.0F,
			"non-1.0", layout.get("renderScale"));
		requestCapture(client, "02b-tooltip-edge.png", layout, stats -> {
			JsonObject bounds = nonBackgroundBounds(stats, layout.getAsJsonObject("searchRegion"),
				layout.get("backgroundRgb").getAsInt(), 6);
			layout.add("tooltipBounds", bounds);
			int count = bounds.get("pixels").getAsInt();
			int right = bounds.get("x").getAsInt() + bounds.get("width").getAsInt();
			int bottom = bounds.get("y").getAsInt() + bounds.get("height").getAsInt();
			boolean inside = count >= 80
				&& bounds.get("x").getAsInt() >= tooltipScreen.width / 2
				&& bounds.get("y").getAsInt() >= tooltipScreen.height / 2
				&& right <= layout.get("anchorX").getAsInt()
				&& bottom <= tooltipScreen.height;
			check("tooltip-vanilla-edge-placement", inside,
				"visible left of the right-bottom anchor and inside the framebuffer", bounds);
			check("tooltip-native-size", bounds.get("width").getAsInt() >= layout.get("textWidth").getAsInt()
				&& bounds.get("height").getAsInt() >= layout.get("lineHeight").getAsInt() * 2,
				"at least native text bounds", bounds);
			int splitY = bounds.get("y").getAsInt() + bounds.get("height").getAsInt() / 2;
			JsonObject firstLine = rect(bounds.get("x").getAsInt(), bounds.get("y").getAsInt(),
				bounds.get("width").getAsInt(), splitY - bounds.get("y").getAsInt());
			JsonObject secondLine = rect(bounds.get("x").getAsInt(), splitY,
				bounds.get("width").getAsInt(), bottom - splitY);
			JsonObject firstStats = regionStats(stats, firstLine);
			JsonObject secondStats = regionStats(stats, secondLine);
			layout.add("firstLinePixels", firstStats);
			layout.add("secondLinePixels", secondStats);
			check("tooltip-both-lines-visible", firstStats.get("brightPixels").getAsLong() >= 8
				&& secondStats.get("brightPixels").getAsLong() >= 8,
				"bright native glyph pixels in both lines", layout);
			stage = Stage.OPEN_RESET_PAGE;
			readyAt = ticks + 2;
		});
	}

	private static void openResetPage(Minecraft client) throws Exception {
		screen = NativeGuiScenario.openResetPage(client);
		stage = Stage.CAPTURE_RESET_PAGE;
		readyAt = ticks + 10;
	}

	private static void captureResetPage(Minecraft client) throws Exception {
		JsonObject evidence = new JsonObject();
		evidence.add("factoryButton", NativeGuiScenario.factoryButtonRect(screen));
		evidence.addProperty("screenWidth", screen.width);
		evidence.addProperty("screenHeight", screen.height);
		requestCapture(client, "03-reset-page.png", evidence, stats -> {
			stage = Stage.OPEN_POPUP;
			readyAt = ticks + 1;
		});
	}

	private static void openPopup() {
		boolean handled = NativeGuiScenario.clickFactoryReset(screen);
		check("factory-reset-button-input", handled, true, handled);
		check("factory-reset-popup-open", NativeGuiScenario.popupOpen(screen), true,
			NativeGuiScenario.popupOpen(screen));
		stage = Stage.CAPTURE_POPUP;
		readyAt = ticks + 4;
	}

	private static void capturePopup(Minecraft client) throws Exception {
		JsonObject evidence = new JsonObject();
		evidence.add("panel", NativeGuiScenario.popupPanelRect(screen));
		evidence.addProperty("screenWidth", screen.width);
		evidence.addProperty("screenHeight", screen.height);
		requestCapture(client, "04-reset-popup.png", evidence, stats -> {
			JsonObject panelStats = regionStats(stats, evidence.getAsJsonObject("panel"));
			check("factory-reset-popup-native-pixels", panelStats.get("distinctColors").getAsInt() >= 6,
				">=6 colors in native popup panel", panelStats);
			stage = Stage.EXERCISE_POPUP_INPUT;
			readyAt = ticks + 1;
		});
	}

	private static void exercisePopupInput() throws Exception {
		boolean cancelHandled = NativeGuiScenario.cancelPopup(screen);
		check("factory-reset-cancel-input", cancelHandled && !NativeGuiScenario.popupOpen(screen),
			"handled and closed", cancelHandled + "/" + NativeGuiScenario.popupOpen(screen));
		boolean reopenHandled = NativeGuiScenario.clickFactoryReset(screen);
		check("factory-reset-reopen-input", reopenHandled && NativeGuiScenario.popupOpen(screen),
			"handled and open", reopenHandled + "/" + NativeGuiScenario.popupOpen(screen));
		boolean holdHandled = NativeGuiScenario.beginAndFastForwardHold(screen);
		check("factory-reset-hold-input", holdHandled, true, holdHandled);
		stage = Stage.WAIT_FOR_RESET;
		readyAt = ticks + 3;
	}

	private static void verifyResetCompleted() {
		JsonObject evidence = NativeGuiScenario.resetEvidence(sentinel);
		check("factory-reset-popup-completed", !evidence.get("popupOpen").getAsBoolean(), false,
			evidence.get("popupOpen"));
		check("factory-reset-sentinel-deleted", !evidence.get("sentinelExists").getAsBoolean(), false,
			evidence.get("sentinelExists"));
		check("factory-reset-memory-default", !evidence.get("memoryRenderThroughWalls").getAsBoolean(), false,
			evidence.get("memoryRenderThroughWalls"));
		check("factory-reset-disk-default", !evidence.get("diskRenderThroughWalls").getAsBoolean(), false,
			evidence.get("diskRenderThroughWalls"));
		check("factory-reset-config-persisted", evidence.get("configExists").getAsBoolean(), true,
			evidence.get("configExists"));
		check("factory-reset-presets-persisted", evidence.get("presetFileExists").getAsBoolean(), true,
			evidence);
		check("factory-reset-default-preset-exact", evidence.get("defaultPresetExact").getAsBoolean(), true,
			evidence.get("defaultPresetExact"));
		check("factory-reset-config-composition-exact", evidence.get("configCompositionExact").getAsBoolean(), true,
			evidence.get("configCompositionExact"));
		check("factory-reset-block-only-last", evidence.get("blockOnlyLast").getAsBoolean(), true,
			evidence.get("blockOnlyLast"));
		check("factory-reset-block-only-hidden", evidence.get("blockOnlyHidden").getAsBoolean(), true,
			evidence.get("blockOnlyHidden"));
		check("factory-reset-native-keybindings-unique",
			evidence.getAsJsonObject("keybindings").getAsJsonArray("duplicates").isEmpty(), true, evidence.get("keybindings"));
		screen = NativeGuiScenario.openPrimaryStylist(Minecraft.getInstance());
		stage = Stage.CAPTURE_RESET_COMPLETE;
		readyAt = ticks + 12;
	}

	private static void captureResetComplete(Minecraft client) throws Exception {
		JsonObject evidence = NativeGuiScenario.stylistLayout(screen);
		evidence.addProperty("screenClass", className(ClientScreenCompat.screen(client)));
		requestCapture(client, "05-reset-icon-stylist.png", evidence, stats -> {
			stage = hasScenario("world") ? Stage.WAIT_FOR_WORLD : Stage.COMPLETE;
			readyAt = ticks + 1;
		});
	}

	private static void waitForWorld(Minecraft client) {
		if (client.level == null || client.player == null) {
			readyAt = ticks + 5;
			return;
		}
		client.setScreen(null);
		JsonObject prepared = NativeWorldRenderScenario.prepare(client);
		mergeScenario("prepare", prepared);
		if (!prepared.has("ready") || !prepared.get("ready").getAsBoolean()) {
			readyAt = ticks + 5;
			return;
		}
		worldModeIndex = 0;
		stage = Stage.SET_WORLD_MODE;
		readyAt = ticks + 3;
	}

	private static void setWorldMode() throws Exception {
		if (worldModeIndex >= WORLD_MODES.length) {
			stage = Stage.OPEN_LIST;
			return;
		}
		String mode = WORLD_MODES[worldModeIndex];
		JsonObject result = NativeWorldRenderScenario.setMode(mode);
		mergeScenario(mode, result);
		writeState("running", "world-" + mode, null);
		stage = Stage.CAPTURE_WORLD_MODE;
		readyAt = ticks + 8;
	}

	private static void openList(Minecraft client) {
		if (listScreen == null) {
			listScreen = NativeListParityScenario.open(client);
			readyAt = ticks + 10;
		}
		stage = Stage.CAPTURE_LIST_ROOT;
	}

	private static void captureListRoot(Minecraft client) throws Exception {
		if (!NativeListParityScenario.rowReady(listScreen)) {
			readyAt = ticks + 3;
			return;
		}
		JsonObject evidence = new JsonObject();
		evidence.addProperty("screenClass", className(ClientScreenCompat.screen(client)));
		evidence.addProperty("rowReady", true);
		requestCapture(client, "13-list-root.png", evidence, stats -> {
			stage = Stage.EXERCISE_LIST_SINGLE_CLICK;
			readyAt = ticks + 1;
		});
	}

	private static void exerciseListSingleClick() {
		mergeScenario("list-single-click", NativeListParityScenario.singleClick(listScreen));
		stage = Stage.EXERCISE_LIST_DOUBLE_CLICK;
		// Legacy native double-click tracking must see the next pair as a fresh gesture.
		readyAt = ticks + 8;
	}

	private static void exerciseListDoubleClick() {
		mergeScenario("list-double-click", NativeListParityScenario.doubleClick(listScreen));
		stage = Stage.CAPTURE_LIST_ITEM;
		readyAt = ticks + 5;
	}

	private static void captureListItem(Minecraft client) throws Exception {
		JsonObject evidence = new JsonObject();
		evidence.addProperty("screenClass", className(ClientScreenCompat.screen(client)));
		evidence.addProperty("detachedButtonReady", NativeListParityScenario.detachedButtonReady(listScreen));
		requestCapture(client, "14-list-item.png", evidence, stats -> {
			stage = Stage.OPEN_DETACHED_STYLIST;
			readyAt = ticks + 1;
		});
	}

	private static void openDetachedStylist(Minecraft client) {
		if (!NativeListParityScenario.detachedButtonReady(listScreen)) {
			readyAt = ticks + 3;
			return;
		}
		mergeScenario("list-detached-stylist", NativeListParityScenario.openDetachedStylist(client, listScreen));
		stage = Stage.CAPTURE_DETACHED_STYLIST;
		readyAt = ticks + 12;
	}

	private static void captureDetachedStylist(Minecraft client) throws Exception {
		JsonObject evidence = new JsonObject();
		evidence.addProperty("screenClass", className(ClientScreenCompat.screen(client)));
		requestCapture(client, "15-detached-stylist.png", evidence, stats -> {
			boolean closed = ScreenPopupHost.closeCurrent();
			check("list-detached-stylist-closed", closed && ClientScreenCompat.screen(client) == listScreen,
				"restored WaypointListScreen", className(ClientScreenCompat.screen(client)));
			stage = Stage.CLEANUP_WORLD;
			readyAt = ticks + 2;
		});
	}

	private static void captureWorldMode(Minecraft client) throws Exception {
		String mode = WORLD_MODES[worldModeIndex];
		mergeScenario("capture-camera-" + mode, NativeWorldRenderScenario.pinCameraForCapture());
		JsonObject evidence = new JsonObject();
		evidence.addProperty("mode", mode);
		evidence.addProperty("playerX", client.player.getX());
		evidence.addProperty("playerY", client.player.getY());
		evidence.addProperty("playerZ", client.player.getZ());
		String name = String.format(Locale.ROOT, "%02d-world-%s.png", 6 + worldModeIndex, mode);
		requestCapture(client, name, evidence, stats -> {
			worldModeIndex++;
			stage = Stage.SET_WORLD_MODE;
			readyAt = ticks + 2;
		});
	}

	private static void cleanupWorld() {
		mergeScenario("cleanup", NativeWorldRenderScenario.cleanup());
		stage = Stage.COMPLETE;
		readyAt = ticks + 1;
	}

	private static void mergeScenario(String phase, JsonObject result) {
		JsonObject evidence = result.deepCopy();
		evidence.addProperty("phase", phase);
		WORLD_EVIDENCE.add(evidence);
		JsonArray assertions = result.getAsJsonArray("assertions");
		if (assertions == null) return;
		for (JsonElement element : assertions) ASSERTIONS.add(element.deepCopy());
	}

	private static void complete(Minecraft client) throws Exception {
		boolean success = true;
		for (JsonElement assertion : ASSERTIONS) {
			if (!assertion.getAsJsonObject().get("success").getAsBoolean()) success = false;
		}
		JsonObject result = baseResult();
		result.addProperty("success", success);
		result.add("assertions", ASSERTIONS);
		result.add("captures", CAPTURES);
		result.add("worldEvidence", WORLD_EVIDENCE);
		writeJson(outputDir.resolve("result.json"), result);
		writeState(success ? "passed" : "failed", "complete", success ? null : "One or more assertions failed");
		finished = true;
		stopAt = ticks + 8;
		if (!Boolean.parseBoolean(System.getProperty(AUTO_STOP, "true"))) stopAt = 0;
	}

	private static void requestCapture(Minecraft client, String fileName, JsonObject evidence,
		Consumer<JsonObject> completed) throws Exception {
		capturePending = true;
		writeState("capturing", fileName, null);
		Path expected = outputDir.resolve("screenshots").resolve(fileName);
		Object active = ClientScreenCompat.screen(client);
		int logicalWidth = active instanceof Screen activeScreen ? activeScreen.width : client.getWindow().getGuiScaledWidth();
		int logicalHeight = active instanceof Screen activeScreen ? activeScreen.height : client.getWindow().getGuiScaledHeight();
		Consumer<Object> callback = ignored -> client.execute(() -> {
			try {
				if (!Files.isRegularFile(expected)) throw new IllegalStateException("Screenshot was not written: " + expected);
				JsonObject stats = imageStats(expected, logicalWidth, logicalHeight);
				JsonObject capture = new JsonObject();
				capture.addProperty("name", fileName);
				capture.addProperty("path", expected.toString());
				capture.add("evidence", evidence);
				capture.add("image", stats);
				CAPTURES.add(capture);
				check("capture-" + fileName, true, "file written", stats.get("sha256"));
				completed.accept(stats);
				capturePending = false;
			} catch (Throwable failure) {
				capturePending = false;
				fail(client, failure);
			}
		});
		invokeScreenshot(client, outputDir.toFile(), fileName, callback);
	}

	private static void invokeScreenshot(Minecraft client, File directory, String name,
		Consumer<Object> callback) throws Exception {
		Object target = mainRenderTarget(client);
		for (Method method : Screenshot.class.getMethods()) {
			if (!method.getName().equals("grab")) continue;
			Class<?>[] types = method.getParameterTypes();
			if (types.length == 4 && types[0] == File.class && types[1] == String.class
				&& Consumer.class.isAssignableFrom(types[3])) {
				method.invoke(null, directory, name, target, callback);
				return;
			}
			if (types.length == 5 && types[0] == File.class && types[1] == String.class
				&& types[3] == int.class && Consumer.class.isAssignableFrom(types[4])) {
				method.invoke(null, directory, name, target, 1, callback);
				return;
			}
		}
		throw new NoSuchMethodException("Compatible Screenshot.grab overload");
	}

	private static Object mainRenderTarget(Minecraft client) {
		try {
			return NativeParityAccess.invoke(client, "getMainRenderTarget", new Class<?>[0]);
		} catch (IllegalStateException legacyAbsent) {
			Object gameRenderer = NativeParityAccess.read(client, "gameRenderer");
			return NativeParityAccess.invoke(gameRenderer, "mainRenderTarget", new Class<?>[0]);
		}
	}

	private static JsonObject imageStats(Path path, int logicalWidth, int logicalHeight) throws Exception {
		BufferedImage image = ImageIO.read(path.toFile());
		if (image == null) throw new IllegalStateException("Unreadable screenshot: " + path);
		JsonObject result = scan(image, 0, 0, image.getWidth(), image.getHeight());
		result.addProperty("width", image.getWidth());
		result.addProperty("height", image.getHeight());
		result.addProperty("logicalWidth", logicalWidth);
		result.addProperty("logicalHeight", logicalHeight);
		result.addProperty("sha256", sha256(path));
		return result;
	}

	private static JsonObject regionStats(JsonObject imageStats, JsonObject logicalRect) {
		try {
			String capturePath = CAPTURES.get(CAPTURES.size() - 1).getAsJsonObject().get("path").getAsString();
			BufferedImage image = ImageIO.read(Path.of(capturePath).toFile());
			double sx = image.getWidth() / (double) imageStats.get("logicalWidth").getAsInt();
			double sy = image.getHeight() / (double) imageStats.get("logicalHeight").getAsInt();
			int x = clamp((int)Math.floor(logicalRect.get("x").getAsInt() * sx), 0, image.getWidth());
			int y = clamp((int)Math.floor(logicalRect.get("y").getAsInt() * sy), 0, image.getHeight());
			int right = clamp((int)Math.ceil((logicalRect.get("x").getAsInt() + logicalRect.get("width").getAsInt()) * sx), x, image.getWidth());
			int bottom = clamp((int)Math.ceil((logicalRect.get("y").getAsInt() + logicalRect.get("height").getAsInt()) * sy), y, image.getHeight());
			return scan(image, x, y, right, bottom);
		} catch (Exception failure) {
			JsonObject result = new JsonObject();
			result.addProperty("error", failure.toString());
			result.addProperty("brightPixels", 0);
			result.addProperty("distinctColors", 0);
			return result;
		}
	}

	private static JsonObject nonBackgroundBounds(JsonObject imageStats, JsonObject logicalRect,
		int backgroundRgb, int tolerance) {
		JsonObject result = new JsonObject();
		try {
			String capturePath = CAPTURES.get(CAPTURES.size() - 1).getAsJsonObject().get("path").getAsString();
			BufferedImage image = ImageIO.read(Path.of(capturePath).toFile());
			double sx = image.getWidth() / (double)imageStats.get("logicalWidth").getAsInt();
			double sy = image.getHeight() / (double)imageStats.get("logicalHeight").getAsInt();
			int left = clamp((int)Math.floor(logicalRect.get("x").getAsInt() * sx), 0, image.getWidth());
			int top = clamp((int)Math.floor(logicalRect.get("y").getAsInt() * sy), 0, image.getHeight());
			int right = clamp((int)Math.ceil((logicalRect.get("x").getAsInt() + logicalRect.get("width").getAsInt()) * sx), left, image.getWidth());
			int bottom = clamp((int)Math.ceil((logicalRect.get("y").getAsInt() + logicalRect.get("height").getAsInt()) * sy), top, image.getHeight());
			int expectedR = backgroundRgb >>> 16 & 0xFF;
			int expectedG = backgroundRgb >>> 8 & 0xFF;
			int expectedB = backgroundRgb & 0xFF;
			int minX = right;
			int minY = bottom;
			int maxX = left - 1;
			int maxY = top - 1;
			int count = 0;
			for (int y = top; y < bottom; y++) {
				for (int x = left; x < right; x++) {
					int rgb = image.getRGB(x, y) & 0xFFFFFF;
					int delta = Math.max(Math.abs((rgb >>> 16 & 0xFF) - expectedR),
						Math.max(Math.abs((rgb >>> 8 & 0xFF) - expectedG), Math.abs((rgb & 0xFF) - expectedB)));
					if (delta <= tolerance) continue;
					count++;
					minX = Math.min(minX, x);
					minY = Math.min(minY, y);
					maxX = Math.max(maxX, x);
					maxY = Math.max(maxY, y);
				}
			}
			result.addProperty("pixels", count);
			result.addProperty("x", count == 0 ? 0 : (int)Math.floor(minX / sx));
			result.addProperty("y", count == 0 ? 0 : (int)Math.floor(minY / sy));
			result.addProperty("width", count == 0 ? 0 : (int)Math.ceil((maxX + 1) / sx) - (int)Math.floor(minX / sx));
			result.addProperty("height", count == 0 ? 0 : (int)Math.ceil((maxY + 1) / sy) - (int)Math.floor(minY / sy));
		} catch (Exception failure) {
			result.addProperty("error", failure.toString());
			result.addProperty("pixels", 0);
			result.addProperty("x", 0);
			result.addProperty("y", 0);
			result.addProperty("width", 0);
			result.addProperty("height", 0);
		}
		return result;
	}

	private static JsonObject scan(BufferedImage image, int left, int top, int right, int bottom) {
		java.util.HashSet<Integer> colors = new java.util.HashSet<>();
		long bright = 0;
		long colorful = 0;
		long pixels = 0;
		for (int y = top; y < bottom; y++) {
			for (int x = left; x < right; x++) {
				int rgb = image.getRGB(x, y) & 0xFFFFFF;
				int r = rgb >>> 16;
				int g = rgb >>> 8 & 0xFF;
				int b = rgb & 0xFF;
				if (r + g + b >= 600) bright++;
				if (Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b)) >= 48) colorful++;
				if (colors.size() < 65_536) colors.add(rgb);
				pixels++;
			}
		}
		JsonObject result = new JsonObject();
		result.addProperty("pixels", pixels);
		result.addProperty("brightPixels", bright);
		result.addProperty("colorfulPixels", colorful);
		result.addProperty("distinctColors", colors.size());
		return result;
	}

	private static void check(String id, boolean success, Object expected, Object actual) {
		JsonObject assertion = new JsonObject();
		assertion.addProperty("id", id);
		assertion.addProperty("success", success);
		assertion.add("expected", GSON.toJsonTree(expected));
		assertion.add("actual", GSON.toJsonTree(actual));
		ASSERTIONS.add(assertion);
	}

	private static void fail(Minecraft client, Throwable failure) {
		if (finished) return;
		try {
			JsonObject result = baseResult();
			result.addProperty("success", false);
			result.addProperty("failure", failure.getClass().getName() + ": " + String.valueOf(failure.getMessage()));
			result.add("assertions", ASSERTIONS);
			result.add("captures", CAPTURES);
			result.add("worldEvidence", WORLD_EVIDENCE);
			if (outputDir != null) {
				writeJson(outputDir.resolve("result.json"), result);
				writeState("failed", stage.name().toLowerCase(Locale.ROOT), result.get("failure").getAsString());
			}
		} catch (Throwable ignored) {
		}
		finished = true;
		stopAt = ticks + 8;
		if (!Boolean.parseBoolean(System.getProperty(AUTO_STOP, "true"))) stopAt = 0;
	}

	private static JsonObject baseResult() {
		JsonObject result = new JsonObject();
		result.addProperty("target", System.getProperty(TARGET, "unknown"));
		result.addProperty("scenarios", System.getProperty(SCENARIOS, "gui"));
		result.addProperty("timestamp", Instant.now().toString());
		result.addProperty("ticks", ticks);
		return result;
	}

	private static void writeState(String status, String currentStage, String failure) throws Exception {
		JsonObject state = baseResult();
		state.addProperty("status", status);
		state.addProperty("stage", currentStage);
		if (failure != null) state.addProperty("failure", failure);
		writeJson(outputDir.resolve("state.json"), state);
	}

	private static void writeJson(Path path, JsonObject value) throws Exception {
		Files.createDirectories(path.getParent());
		Path temporary = path.resolveSibling(path.getFileName() + ".new");
		Files.writeString(temporary, GSON.toJson(value) + "\n", StandardCharsets.UTF_8);
		try {
			Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		} catch (AtomicMoveNotSupportedException ignored) {
			Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING);
		}
	}

	private static String sha256(Path path) throws Exception {
		MessageDigest digest = MessageDigest.getInstance("SHA-256");
		try (java.io.InputStream input = Files.newInputStream(path)) {
			byte[] buffer = new byte[8192];
			for (int count; (count = input.read(buffer)) >= 0; ) digest.update(buffer, 0, count);
		}
		return HexFormat.of().formatHex(digest.digest());
	}

	private static boolean positive(JsonObject value, String key) {
		return value.has(key) && value.get(key).getAsInt() > 0;
	}

	private static JsonObject rect(int x, int y, int width, int height) {
		JsonObject result = new JsonObject();
		result.addProperty("x", x);
		result.addProperty("y", y);
		result.addProperty("width", width);
		result.addProperty("height", height);
		return result;
	}

	private static boolean hasScenario(String name) {
		for (String scenario : System.getProperty(SCENARIOS, "gui").split(",")) {
			if (scenario.trim().equalsIgnoreCase(name)) return true;
		}
		return false;
	}

	private static String className(Object value) {
		return value == null ? "" : value.getClass().getName();
	}

	private static int clamp(int value, int min, int max) {
		return Math.max(min, Math.min(max, value));
	}

	private static void stop(Minecraft client) {
		stopAt = 0;
		try {
			client.stop();
		} catch (Throwable ignored) {
		}
	}

	private enum Stage {
		WAIT_FOR_CLIENT,
		OPEN_STYLIST,
		CAPTURE_STYLIST,
		OPEN_OPACITY,
		CAPTURE_OPACITY,
		OPEN_TOOLTIP,
		CAPTURE_TOOLTIP,
		OPEN_RESET_PAGE,
		CAPTURE_RESET_PAGE,
		OPEN_POPUP,
		CAPTURE_POPUP,
		EXERCISE_POPUP_INPUT,
		WAIT_FOR_RESET,
		CAPTURE_RESET_COMPLETE,
		WAIT_FOR_WORLD,
		SET_WORLD_MODE,
		CAPTURE_WORLD_MODE,
		OPEN_LIST,
		CAPTURE_LIST_ROOT,
		EXERCISE_LIST_SINGLE_CLICK,
		EXERCISE_LIST_DOUBLE_CLICK,
		CAPTURE_LIST_ITEM,
		OPEN_DETACHED_STYLIST,
		CAPTURE_DETACHED_STYLIST,
		CLEANUP_WORLD,
		COMPLETE
	}
}
