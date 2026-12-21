package com.wwaypoints.dev.nativerender;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;
import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ConfigStorage;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.ModPaths;
import com.wwaypoints.client.compat.ClientScreenCompat;
import com.wwaypoints.client.compat.InputCompat;
import com.wwaypoints.client.compat.WidgetVisibility;
import com.wwaypoints.client.label.compose.LabelCompositions;
import com.wwaypoints.client.label.preset.BuiltInPresets;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import com.wwaypoints.client.screen.SettingsScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.input.MouseButtonEvent;
//? if >=1.21.9
import net.minecraft.client.input.MouseButtonInfo;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Drives production settings UI without sharing a package with the production mod. */
public final class NativeGuiScenario {
	private static final String FACTORY_RESET = "Factory Reset wWaypoints";
	private static final String SENTINEL = "native-parity-sentinel.txt";
	private static final Class<?>[] NO_PARAMETERS = new Class<?>[0];

	private NativeGuiScenario() {
	}

	public static Path preparePersistentSentinel() throws Exception {
		ModConfig config = WaypointsClient.getConfig();
		config.renderThroughWalls = true;
		config.uiAnimationMode = ModConfig.UiAnimationMode.NONE;
		WaypointsClient.saveConfig();
		Path sentinel = ModPaths.customIconsDir().resolve(SENTINEL);
		Files.createDirectories(sentinel.getParent());
		Files.writeString(sentinel, "native parity reset sentinel\n", StandardCharsets.UTF_8);
		return sentinel;
	}

	public static SettingsScreen openPrimaryStylist(Minecraft client) {
		SettingsScreen screen = SettingsScreen.labelPresetStylist(null, LabelPresetStore.defaultPresetId());
		client.setScreen(screen);
		return screen;
	}

	@SuppressWarnings({"rawtypes", "unchecked"})
	public static SettingsScreen openResetPage(Minecraft client) throws Exception {
		SettingsScreen screen = new SettingsScreen(null);
		Class<? extends Enum> pageType = (Class<? extends Enum>)Class.forName(SettingsScreen.class.getName() + "$Page");
		Object importPage = Enum.valueOf(pageType, "IMPORT");
		NativeParityAccess.write(screen, "page", importPage);
		NativeParityAccess.write(screen, "lastPage", importPage);
		NativeParityAccess.write(screen, "importSubTab", 1);
		client.setScreen(screen);
		return screen;
	}

	public static JsonObject stylistLayout(SettingsScreen screen) {
		JsonObject result = new JsonObject();
		result.add("canvas", rect(integer(screen, "composerCanvasX"), integer(screen, "composerCanvasY"),
			integer(screen, "composerCanvasW"), integer(screen, "composerCanvasH")));
		int[] xs = (int[])NativeParityAccess.read(screen, "composerElScreenX");
		int[] ys = (int[])NativeParityAccess.read(screen, "composerElScreenY");
		int[] widths = (int[])NativeParityAccess.read(screen, "composerElScreenW");
		int[] heights = (int[])NativeParityAccess.read(screen, "composerElScreenH");
		JsonArray elements = new JsonArray();
		for (int i = 0; i < widths.length; i++) {
			JsonObject element = rect(xs[i], ys[i], widths[i], heights[i]);
			element.addProperty("index", i);
			elements.add(element);
		}
		result.add("elements", elements);
		result.addProperty("screenWidth", screen.width);
		result.addProperty("screenHeight", screen.height);
		result.addProperty("screenScale", ((Number)NativeParityAccess.read(screen, "screenScale")).floatValue());
		return result;
	}

	public static JsonObject factoryButtonRect(SettingsScreen screen) {
		AbstractWidget widget = factoryButton(screen);
		JsonObject result = rect(widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight());
		result.addProperty("active", widget.active);
		result.addProperty("visible", WidgetVisibility.get(widget));
		result.addProperty("screenScale", ((Number)NativeParityAccess.read(screen, "screenScale")).floatValue());
		result.addProperty("eventButton", 0);
		return result;
	}

	public static boolean clickFactoryReset(SettingsScreen screen) {
		return click(screen, factoryButton(screen), false);
	}

	public static boolean popupOpen(SettingsScreen screen) {
		return Boolean.TRUE.equals(NativeParityAccess.invoke(popup(screen), "isOpen", NO_PARAMETERS));
	}

	public static JsonObject popupPanelRect(SettingsScreen screen) {
		Object popup = popup(screen);
		return rect(integer(popup, "panelX"), integer(popup, "panelY"), integer(popup, "panelW"), integer(popup, "panelH"));
	}

	public static boolean cancelPopup(SettingsScreen screen) {
		Object popup = popup(screen);
		return click(screen, integer(popup, "cancelX"), integer(popup, "cancelY"),
			integer(popup, "cancelW"), integer(popup, "cancelH"), false);
	}

	public static boolean beginAndFastForwardHold(SettingsScreen screen) {
		Object popup = popup(screen);
		boolean handled = press(screen, integer(popup, "holdX"), integer(popup, "holdY"),
			integer(popup, "holdW"), integer(popup, "holdH"));
		Object hold = NativeParityAccess.read(popup, "hold");
		boolean holding = Boolean.TRUE.equals(NativeParityAccess.invoke(hold, "isHolding", NO_PARAMETERS));
		long now = System.nanoTime() / 1_000_000L;
		long remaining = ((Number)NativeParityAccess.invoke(hold, "remainingMs", new Class<?>[] {long.class}, now)).longValue();
		// Advance the helper's clock without claiming a physical mouse hold or waiting on desktop focus.
		boolean completed = handled && holding && Boolean.TRUE.equals(NativeParityAccess.invoke(hold,
			"complete", new Class<?>[] {long.class}, now + remaining));
		if (completed) {
			NativeParityAccess.invoke(popup, "confirm", new Class<?>[] {SettingsScreen.class}, screen);
		}
		return completed;
	}

	public static JsonObject resetEvidence(Path sentinel) {
		JsonObject result = new JsonObject();
		ModConfig memory = WaypointsClient.getConfig();
		ModConfig disk = ConfigStorage.load();
		Object current = ClientScreenCompat.screen(Minecraft.getInstance());
		result.addProperty("popupOpen", current instanceof SettingsScreen settings && popupOpen(settings));
		result.addProperty("sentinelExists", Files.exists(sentinel));
		result.addProperty("memoryRenderThroughWalls", memory.renderThroughWalls);
		result.addProperty("diskRenderThroughWalls", disk.renderThroughWalls);
		result.addProperty("configExists", Files.isRegularFile(ModPaths.configDir().resolve("wwaypoints.json")));
		result.addProperty("presetFileExists", Files.isRegularFile(ModPaths.configDir().resolve("wwaypoints_label_presets.json")));
		var presets = LabelPresetStore.myPresets();
		LabelPreset restored = LabelPresetStore.defaultPreset();
		LabelPreset blockOnly = presets.isEmpty() ? null : presets.get(presets.size() - 1);
		result.addProperty("shippingPresetCount", presets.size());
		result.addProperty("defaultPresetExact", restored != null && LabelCompositions.equals(
			BuiltInPresets.compositionFor("builtin.icon"), restored.composition));
		result.addProperty("configCompositionExact", restored != null
			&& LabelCompositions.equals(restored.composition, memory.defaultLabelComposition));
		result.addProperty("blockOnlyLast", blockOnly != null
			&& LabelPresetStore.BLOCK_ONLY_PRESET_ID.equals(blockOnly.id));
		result.addProperty("blockOnlyHidden", blockOnly != null && blockOnly.blockOnly && !blockOnly.visibleInLists);
		WaypointsClient.syncPresetCreateKeybindings();
		result.add("keybindings", keybindingEvidence());
		return result;
	}

	public static JsonObject keybindingEvidence() {
		JsonObject result = new JsonObject();
		java.util.Set<String> names = new java.util.HashSet<>();
		JsonArray duplicates = new JsonArray();
		for (net.minecraft.client.KeyMapping mapping : Minecraft.getInstance().options.keyMappings) {
			if (!names.add(mapping.getName())) duplicates.add(mapping.getName());
		}
		names.clear();
		for (net.minecraft.client.KeyMapping mapping : WaypointsClient.getAllKeyMappings()) {
			if (!names.add(mapping.getName())) duplicates.add("active: " + mapping.getName());
		}
		result.add("duplicates", duplicates);
		return result;
	}

	private static Object popup(SettingsScreen screen) {
		return NativeParityAccess.read(screen, "factoryResetPopup");
	}

	private static AbstractWidget factoryButton(SettingsScreen screen) {
		for (GuiEventListener child : screen.children()) {
			if (child instanceof AbstractWidget widget && FACTORY_RESET.equals(widget.getMessage().getString())) return widget;
		}
		throw new IllegalStateException("Factory reset button is unavailable");
	}

	private static boolean click(SettingsScreen screen, AbstractWidget widget, boolean doubleClick) {
		return click(screen, widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight(), doubleClick);
	}

	private static boolean click(SettingsScreen screen, int x, int y, int width, int height, boolean doubleClick) {
		double scale = ((Number)NativeParityAccess.read(screen, "screenScale")).doubleValue();
		double mx = (x + Math.max(1, width) / 2.0) * scale;
		double my = (y + Math.max(1, height) / 2.0) * scale;
		//? if >=26.3 {
		/*MouseButtonEvent event = com.wwaypoints.client.compat.SdlInputCompat.mouseEvent(mx, my, 0);
		*///?} else if >=1.21.9 {
		MouseButtonEvent event = new MouseButtonEvent(mx, my, new MouseButtonInfo(0, 0));
		//?} else
		//MouseButtonEvent event = new MouseButtonEvent(mx, my, InputConstants.Type.MOUSE.getOrCreate(0));
		boolean handled = InputCompat.mouseClicked(screen, event, doubleClick);
		InputCompat.mouseReleased(screen, event);
		return handled;
	}

	private static boolean press(SettingsScreen screen, int x, int y, int width, int height) {
		double scale = ((Number)NativeParityAccess.read(screen, "screenScale")).doubleValue();
		double mx = (x + Math.max(1, width) / 2.0) * scale;
		double my = (y + Math.max(1, height) / 2.0) * scale;
		//? if >=26.3 {
		/*MouseButtonEvent event = com.wwaypoints.client.compat.SdlInputCompat.mouseEvent(mx, my, 0);
		*///?} else if >=1.21.9 {
		MouseButtonEvent event = new MouseButtonEvent(mx, my, new MouseButtonInfo(0, 0));
		//?} else
		//MouseButtonEvent event = new MouseButtonEvent(mx, my, InputConstants.Type.MOUSE.getOrCreate(0));
		return InputCompat.mouseClicked(screen, event, false);
	}

	private static int integer(Object target, String name) {
		return ((Number)NativeParityAccess.read(target, name)).intValue();
	}

	private static JsonObject rect(int x, int y, int width, int height) {
		JsonObject result = new JsonObject();
		result.addProperty("x", x);
		result.addProperty("y", y);
		result.addProperty("width", width);
		result.addProperty("height", height);
		return result;
	}
}
