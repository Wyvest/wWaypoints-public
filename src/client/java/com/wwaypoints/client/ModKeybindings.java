package com.wwaypoints.client;

import com.mojang.blaze3d.platform.InputConstants;
//? if fabric
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.glfw.GLFW;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import com.wwaypoints.client.mixin.OptionsKeyMappingsAccessor;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

public final class ModKeybindings {
	//? if >=1.21.9 {
	/*private static final KeyMapping.Category KEY_CATEGORY = KeyMapping.Category.register(ResourceLocation.fromNamespaceAndPath("wwaypoints", "wwaypoints"));
	private static final KeyMapping.Category KEY_CATEGORY_CREATE = KeyMapping.Category.register(ResourceLocation.fromNamespaceAndPath("wwaypoints", "create_waypoint"));
	private static final KeyMapping.Category KEY_CATEGORY_EXTRAS = KeyMapping.Category.register(ResourceLocation.fromNamespaceAndPath("wwaypoints", "extras"));
	*///?} else {
	private static final String KEY_CATEGORY = "key.categories.wwaypoints";
	private static final String KEY_CATEGORY_CREATE = "key.categories.wwaypoints.create_waypoint";
	private static final String KEY_CATEGORY_EXTRAS = "key.categories.wwaypoints.extras";
	//?}

	private KeyMapping createWaypoint;
	private KeyMapping openWaypointMenu;
	private KeyMapping openWaypointSettings;
	private KeyMapping toggleSneak;
	private KeyMapping hideWaypoints;
	private KeyMapping clearUnlocked;
	private KeyMapping signGuiPopupToggle;
	private final Map<String, KeyMapping> presetCreateKeys = new LinkedHashMap<>();
	private InputConstants.Key legacyCreateWaypointDefaultKey = InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_N);

	public void register(int vanillaSneakOrder) {
		legacyCreateWaypointDefaultKey = readOptionsKey("key.wwaypoints.create_waypoint", legacyCreateWaypointDefaultKey);
		openWaypointMenu = registerLoader(new KeyMapping(
			"key.wwaypoints.open_menu",
			InputConstants.Type.KEYSYM,
			GLFW.GLFW_KEY_M,
			KEY_CATEGORY
		));
		openWaypointSettings = registerLoader(new KeyMapping(
			"key.wwaypoints.open_settings",
			InputConstants.Type.KEYSYM,
			GLFW.GLFW_KEY_K,
			KEY_CATEGORY
		));
		toggleSneak = registerLoader(new KeyMapping(
			"key.wwaypoints.toggle_sneak",
			InputConstants.Type.KEYSYM,
			GLFW.GLFW_KEY_UNKNOWN,
			KEY_CATEGORY_EXTRAS
		));
		hideWaypoints = registerLoader(new KeyMapping(
			"key.wwaypoints.hide_waypoints",
			InputConstants.Type.KEYSYM,
			GLFW.GLFW_KEY_UNKNOWN,
			KEY_CATEGORY
		));
		clearUnlocked = registerLoader(new KeyMapping(
			"key.wwaypoints.clear_unlocked",
			InputConstants.Type.KEYSYM,
			GLFW.GLFW_KEY_MINUS,
			KEY_CATEGORY
		));
		signGuiPopupToggle = registerLoader(new KeyMapping(
			"key.wwaypoints.sign_gui_popup_toggle",
			InputConstants.Type.KEYSYM,
			GLFW.GLFW_KEY_UNKNOWN,
			KEY_CATEGORY_EXTRAS
		));
		syncPresetCreateKeybindings();
	}

	public KeyMapping createWaypoint() {
		return createWaypoint;
	}

	public KeyMapping openWaypointMenu() {
		return openWaypointMenu;
	}

	public KeyMapping openWaypointSettings() {
		return openWaypointSettings;
	}

	public KeyMapping toggleSneak() {
		return toggleSneak;
	}

	public KeyMapping hideWaypoints() {
		return hideWaypoints;
	}

	public KeyMapping clearUnlocked() {
		return clearUnlocked;
	}

	public KeyMapping signGuiPopupToggle() {
		return signGuiPopupToggle;
	}

	public void syncPresetCreateKeybindings() {
		LabelPresetStore.ensureLoaded();
		String defaultPresetId = LabelPresetStore.defaultPresetId();
		Map<String, Integer> nameCounts = presetNameCounts();
		Set<String> usedDescriptions = new HashSet<>();
		for (LabelPreset preset : LabelPresetStore.myPresets()) {
			if (preset == null || preset.id == null || preset.id.isBlank()) {
				continue;
			}
			if (presetCreateKeys.containsKey(preset.id)) {
				continue;
			}
			String description = createPresetKeyDescription(preset, nameCounts, usedDescriptions);
			InputConstants.Key defaultKey = defaultCreateKeyForPreset(preset, defaultPresetId, legacyCreatePresetKeyDescription(preset, nameCounts));
			KeyMapping mapping = registerKeyBinding(new KeyMapping(
				description,
				defaultKey.getType(),
				defaultKey.getValue(),
				KEY_CATEGORY_CREATE
			));
			if (mapping != null) {
				presetCreateKeys.put(preset.id, mapping);
			}
		}
	}

	public KeyMapping presetCreateKey(String presetId) {
		if (presetId == null || presetId.isBlank()) {
			return null;
		}
		return presetCreateKeys.get(presetId);
	}

	public Collection<Map.Entry<String, KeyMapping>> presetCreateKeys() {
		return java.util.List.copyOf(presetCreateKeys.entrySet());
	}

	public Collection<KeyMapping> allMappings() {
		java.util.ArrayList<KeyMapping> mappings = new java.util.ArrayList<>(7 + presetCreateKeys.size());
		for (KeyMapping mapping : new KeyMapping[] {
			createWaypoint,
			openWaypointMenu,
			openWaypointSettings,
			toggleSneak,
			hideWaypoints,
			clearUnlocked,
			signGuiPopupToggle
		}) {
			if (mapping != null) mappings.add(mapping);
		}
		mappings.addAll(presetCreateKeys.values());
		return java.util.List.copyOf(mappings);
	}

	public Collection<KeyMapping> presetConflictMappings(KeyMapping target) {
		return selectPresetConflictMappings(target, presetCreateKeys.values());
	}

	static Collection<KeyMapping> selectPresetConflictMappings(
		KeyMapping target,
		Collection<KeyMapping> presetMappings
	) {
		if (target == null || presetMappings == null) {
			return java.util.List.of();
		}
		for (KeyMapping mapping : presetMappings) {
			if (mapping == target) {
				return java.util.List.copyOf(presetMappings);
			}
		}
		return java.util.List.of();
	}

	public void resetToDefaults() {
		Minecraft mc = Minecraft.getInstance();
		for (KeyMapping mapping : new KeyMapping[] {
			createWaypoint,
			openWaypointMenu,
			openWaypointSettings,
			toggleSneak,
			hideWaypoints,
			clearUnlocked,
			signGuiPopupToggle
		}) {
			if (mapping == null) {
				continue;
			}
			try {
				mapping.setKey(mapping.getDefaultKey());
			} catch (Throwable ignored) {
			}
		}
		for (KeyMapping mapping : presetCreateKeys.values()) {
			if (mapping == null) continue;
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

	private static Map<String, Integer> presetNameCounts() {
		Map<String, Integer> counts = new HashMap<>();
		for (LabelPreset preset : LabelPresetStore.myPresets()) {
			if (preset == null || preset.id == null || preset.id.isBlank()) continue;
			String name = presetDisplayName(preset);
			counts.put(name, counts.getOrDefault(name, 0) + 1);
		}
		return counts;
	}

	private static String createPresetKeyDescription(LabelPreset preset, Map<String, Integer> nameCounts, Set<String> usedDescriptions) {
		String name = presetDisplayName(preset);
		String base = name + " Waypoint";
		String description = base;
		if (nameCounts.getOrDefault(name, 0) > 1) {
			description = base + " (" + shortPresetId(preset.id) + ")";
		}
		int suffix = 2;
		while (usedDescriptions.contains(description)) {
			description = base + " " + suffix++;
		}
		usedDescriptions.add(description);
		return description;
	}

	public static int createPresetKeyOrder(String description) {
		if (description == null || description.isBlank()) {
			return -1;
		}
		LabelPresetStore.ensureLoaded();
		Map<String, Integer> nameCounts = presetNameCounts();
		Set<String> usedDescriptions = new HashSet<>();
		int order = 0;
		for (LabelPreset preset : LabelPresetStore.myPresets()) {
			if (preset == null || preset.id == null || preset.id.isBlank()) {
				continue;
			}
			if (description.equals(createPresetKeyDescription(preset, nameCounts, usedDescriptions))) {
				return order;
			}
			order++;
		}
		return -1;
	}

	private static KeyMapping registerKeyBinding(KeyMapping mapping) {
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.options == null) {
			return registerLoader(mapping);
		}
		if (mc.options.keyMappings == null) {
			return null;
		}
		for (KeyMapping existing : mc.options.keyMappings) {
			if (existing == mapping || existing != null && existing.getName().equals(mapping.getName())) {
				return existing;
			}
		}
		KeyMapping[] previous = mc.options.keyMappings;
		KeyMapping[] next = java.util.Arrays.copyOf(previous, previous.length + 1);
		next[previous.length] = mapping;
		try {
			((OptionsKeyMappingsAccessor) mc.options).wwaypoints$setKeyMappings(next);
		} catch (Throwable ignored) {
			return null;
		}
		KeyMapping.resetMapping();
		return mapping;
	}

	private static KeyMapping registerLoader(KeyMapping mapping) {
		//? if fabric
		KeyBindingHelper.registerKeyBinding(mapping);
		return mapping;
	}

	private static String presetDisplayName(LabelPreset preset) {
		String name = LabelPresetStore.displayName(preset);
		if (name == null || name.isBlank() || "No presets".equals(name)) {
			name = "Preset";
		}
		return name.trim();
	}

	private InputConstants.Key defaultCreateKeyForPreset(LabelPreset preset, String defaultPresetId, String legacyDescription) {
		InputConstants.Key migratedPresetKey = readOptionsKey("key.wwaypoints.create_preset." + sanitizePresetKeyId(preset.id), null);
		if (migratedPresetKey != null) {
			return migratedPresetKey;
		}
		InputConstants.Key legacyDescriptionKey = readOptionsKey(legacyDescription, null);
		if (legacyDescriptionKey != null) {
			return legacyDescriptionKey;
		}
		if (preset.id.equals(defaultPresetId)) {
			return legacyCreateWaypointDefaultKey != null ? legacyCreateWaypointDefaultKey : unknownKey();
		}
		return unknownKey();
	}

	private static String legacyCreatePresetKeyDescription(LabelPreset preset, Map<String, Integer> nameCounts) {
		String name = presetDisplayName(preset);
		String base = "Create " + name + " Waypoint";
		if (nameCounts.getOrDefault(name, 0) > 1) {
			return base + " (" + shortPresetId(preset.id) + ")";
		}
		return base;
	}

	private static InputConstants.Key readOptionsKey(String mappingName, InputConstants.Key fallback) {
		if (mappingName == null || mappingName.isBlank()) {
			return fallback;
		}
		java.nio.file.Path optionsPath = ModPaths.gameDir().resolve("options.txt");
		String prefix = "key_" + mappingName + ":";
		try {
			if (!java.nio.file.Files.isRegularFile(optionsPath)) {
				return fallback;
			}
			for (String line : java.nio.file.Files.readAllLines(optionsPath)) {
				if (line == null || !line.startsWith(prefix)) {
					continue;
				}
				String raw = line.substring(prefix.length()).trim();
				if (raw.isBlank()) {
					return fallback;
				}
				InputConstants.Key key = InputConstants.getKey(raw);
				return key != null ? key : fallback;
			}
		} catch (Throwable ignored) {
		}
		return fallback;
	}

	private static InputConstants.Key unknownKey() {
		return InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_UNKNOWN);
	}

	private static String shortPresetId(String presetId) {
		String sanitized = sanitizePresetKeyId(presetId);
		return sanitized.length() > 8 ? sanitized.substring(0, 8) : sanitized;
	}

	private static String sanitizePresetKeyId(String presetId) {
		StringBuilder out = new StringBuilder();
		for (int i = 0; i < presetId.length(); i++) {
			char c = Character.toLowerCase(presetId.charAt(i));
			if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')) {
				out.append(c);
			} else {
				out.append('_');
			}
		}
		return out.isEmpty() ? "preset" : out.toString();
	}
}
