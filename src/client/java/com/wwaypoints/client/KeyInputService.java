package com.wwaypoints.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public final class KeyInputService {
	private KeyInputService() {
	}

	public static Component displayLabel(KeyMapping mapping) {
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
		InputConstants.Key key = currentKey(mapping);
		try {
			Component label = mapping.getTranslatedKeyMessage();
			String text = label != null ? label.getString().trim() : "";
			if (!savedUnknown && !text.isBlank() && !"None".equalsIgnoreCase(text) && !"Unbound".equalsIgnoreCase(text) && !"Unknown".equalsIgnoreCase(text)) {
				return label;
			}
		} catch (Throwable ignored) {
		}
		if (key == null || isUnknown(key)) {
			if (!savedUnknown) {
				String prettySaved = prettySavedName(saved);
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
		String pretty = prettyName(key);
		if (pretty != null && !pretty.isBlank()) {
			return Component.literal(pretty);
		}
		String prettySaved = prettySavedName(saved);
		return prettySaved != null && !prettySaved.isBlank()
			? Component.literal(prettySaved)
			: Component.literal("Unbound");
	}

	public static Component displayLabel(String savedKeyName) {
		String saved = savedKeyName != null ? savedKeyName.trim() : null;
		if (saved == null || saved.isBlank()) {
			return Component.literal("Unbound");
		}
		InputConstants.Key key = keyFromName(saved);
		if (key == null || isUnknown(key)) {
			return Component.literal("Unbound");
		}
		try {
			Component label = key.getDisplayName();
			if (label != null && !label.getString().isBlank() && !"None".equalsIgnoreCase(label.getString().trim()) && !"Unbound".equalsIgnoreCase(label.getString().trim())) {
				return label;
			}
		} catch (Throwable ignored) {
		}
		String pretty = prettyName(key);
		return pretty != null && !pretty.isBlank() ? Component.literal(pretty) : Component.literal("Unbound");
	}

	public static InputConstants.Key keyFromName(String savedKeyName) {
		if (savedKeyName == null || savedKeyName.isBlank()) {
			return null;
		}
		try {
			return InputConstants.getKey(savedKeyName.trim());
		} catch (Throwable ignored) {
			return null;
		}
	}

	public static String keyName(InputConstants.Key key) {
		if (key == null || isUnknown(key)) {
			return null;
		}
		try {
			String name = key.getName();
			return name != null && !name.isBlank() ? name.trim() : null;
		} catch (Throwable ignored) {
			return null;
		}
	}

	public static InputConstants.Key resolve(net.minecraft.client.input.KeyEvent event) {
		if (event == null) {
			return null;
		}
		int keyCode = event.key();
		int scanCode = extractScanCode(event);
		//? if >=1.21.9 {
		try {
			InputConstants.Key resolved = InputConstants.getKey(event);
			if (resolved != null && !isUnknown(resolved)) {
				return resolved;
			}
		} catch (Throwable ignored) {
		}
		//?}
		if (keyCode != GLFW.GLFW_KEY_UNKNOWN) {
			return InputConstants.Type.KEYSYM.getOrCreate(keyCode);
		}
		// SDL events already contain the portable keyboard scancode in key().
		//? if <26.3 {
		if (scanCode >= 0) {
			try {
				return InputConstants.Type.SCANCODE.getOrCreate(scanCode);
			} catch (Throwable ignored) {
			}
		}
		//?}
		return null;
	}

	public static void rebind(KeyMapping mapping, InputConstants.Key key) {
		rebind(mapping, key, java.util.List.of());
	}

	public static void rebind(KeyMapping mapping, InputConstants.Key key, Iterable<KeyMapping> exclusiveMappings) {
		if (mapping == null) {
			return;
		}
		InputConstants.Key next = key != null ? key : unknownKey();
		try {
			Minecraft mc = Minecraft.getInstance();
			KeyMapping[] registeredMappings = mc != null && mc.options != null ? mc.options.keyMappings : null;
			applyRebind(mapping, next, registeredMappings, exclusiveMappings);
			KeyMapping.resetMapping();
			if (mc != null && mc.options != null) {
				mc.options.save();
			}
		} catch (Throwable ignored) {
		}
	}

	static void applyRebind(
		KeyMapping target,
		InputConstants.Key key,
		KeyMapping[] registeredMappings,
		Iterable<KeyMapping> exclusiveMappings
	) {
		clearExclusiveConflicts(target, key, exclusiveMappings);
		if (registeredMappings != null) {
			for (KeyMapping registered : registeredMappings) {
				if (registered == target) {
					registered.setKey(key);
					return;
				}
			}
		}
		target.setKey(key);
	}

	private static void clearExclusiveConflicts(
		KeyMapping target,
		InputConstants.Key key,
		Iterable<KeyMapping> exclusiveMappings
	) {
		if (isUnknown(key) || exclusiveMappings == null) {
			return;
		}
		for (KeyMapping candidate : exclusiveMappings) {
			if (candidate == null || candidate == target) {
				continue;
			}
			if (sameKey(currentKey(candidate), key)) {
				candidate.setKey(unknownKey());
			}
		}
	}

	static InputConstants.Key currentKey(KeyMapping mapping) {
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
			java.lang.reflect.Field field = KeyMapping.class.getDeclaredField("key");
			field.setAccessible(true);
			Object value = field.get(mapping);
			if (value instanceof InputConstants.Key key) {
				return key;
			}
		} catch (Throwable ignored) {
		}
		try {
			return mapping.getDefaultKey();
		} catch (Throwable ignored) {
			return null;
		}
	}

	public static boolean isUnknown(InputConstants.Key key) {
		return key == null || key.getType() == InputConstants.Type.KEYSYM && key.getValue() == GLFW.GLFW_KEY_UNKNOWN;
	}

	private static boolean sameKey(InputConstants.Key a, InputConstants.Key b) {
		if (a == b) {
			return true;
		}
		if (a == null || b == null || a.getType() != b.getType() || a.getValue() != b.getValue()) {
			return false;
		}
		try {
			String an = a.getName();
			String bn = b.getName();
			return an == null ? bn == null : an.equals(bn);
		} catch (Throwable ignored) {
			return true;
		}
	}

	private static String prettyName(InputConstants.Key key) {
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
		StringBuilder result = new StringBuilder(name.length() + 4);
		for (String part : name.split("\\s+")) {
			if (part.isEmpty()) {
				continue;
			}
			if (!result.isEmpty()) {
				result.append(' ');
			}
			if (part.length() == 1) {
				result.append(part.toUpperCase(java.util.Locale.ROOT));
			} else if ("kp".equals(part) || "keypad".equals(part)) {
				result.append("Numpad");
			} else if (part.length() >= 2 && part.length() <= 3 && (part.charAt(0) == 'f' || part.charAt(0) == 'F') && Character.isDigit(part.charAt(1))) {
				result.append(part.toUpperCase(java.util.Locale.ROOT));
			} else {
				result.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
			}
		}
		return result.toString();
	}

	private static String prettySavedName(String raw) {
		if (raw == null || raw.isBlank() || "key.keyboard.unknown".equalsIgnoreCase(raw) || "key.mouse.unknown".equalsIgnoreCase(raw)) {
			return null;
		}
		return prettyName(InputConstants.getKey(raw));
	}

	private static InputConstants.Key unknownKey() {
		return InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_UNKNOWN);
	}

	private static int extractScanCode(net.minecraft.client.input.KeyEvent event) {
		for (String methodName : new String[] { "scanCode", "scancode", "scan_code" }) {
			try {
				Object result = event.getClass().getMethod(methodName).invoke(event);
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
					Object result = component.getAccessor().invoke(event);
					if (result instanceof Number number) {
						return number.intValue();
					}
				}
			}
		} catch (Throwable ignored) {
		}
		return -1;
	}
}
