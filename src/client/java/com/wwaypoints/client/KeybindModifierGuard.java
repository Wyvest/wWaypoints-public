package com.wwaypoints.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Keeps this mod's keybinds from firing on another mod's modifier combination.
 *
 * <p>Vanilla {@link KeyMapping}s ignore modifiers entirely, so a bind on {@code B} also fires for
 * {@code Ctrl+B} and {@code Alt+B}. Mods built on modifier chords — Tweakeroo and MaLiLib being the
 * common case — therefore cannot share a key with wWaypoints without also creating a waypoint.
 *
 * <p>Shift is deliberately not treated as a blocking modifier: sneak plus quick-create is an
 * existing wWaypoints behavior (floating-waypoint removal and sneak-scoped creation), and treating
 * it as a chord prefix would silently remove that.
 *
 * <p>A modifier held at the moment of the press is what matters, not one held when the tick later
 * drains the click, so presses are recorded from the native click hook and matched on consumption.
 */
public final class KeybindModifierGuard {
	/** Vanilla key names for the chord prefixes other mods build hotkeys from. */
	private static final String[] BLOCKING_MODIFIER_NAMES = {
		"key.keyboard.left.control",
		"key.keyboard.right.control",
		"key.keyboard.left.alt",
		"key.keyboard.right.alt",
		"key.keyboard.left.win",
		"key.keyboard.right.win"
	};

	private static final Map<Integer, AtomicInteger> MODIFIED_PRESSES = new ConcurrentHashMap<>();

	private static volatile int[] modifierKeyValues;

	private KeybindModifierGuard() {
	}

	/**
	 * Called from the native key-click hook for every in-game press. Mouse buttons are recorded too,
	 * because a binding on a side button is just as reachable from another mod's chord as a letter
	 * key is. Keyboard and mouse key values do not overlap on either input backend, so one map and
	 * one self-exclusion check cover both.
	 */
	public static void recordPress(InputConstants.Key key) {
		if (key == null) {
			return;
		}
		if (!blockingModifierDown(key.getValue())) {
			return;
		}
		MODIFIED_PRESSES.computeIfAbsent(key.getValue(), value -> new AtomicInteger()).incrementAndGet();
	}

	public static void reset() {
		MODIFIED_PRESSES.clear();
	}

	/**
	 * Drains one queued click, reporting it only when no blocking modifier was held for that press.
	 * The click is always drained so a modified press cannot fire later.
	 */
	public static boolean consumeClick(KeyMapping mapping) {
		if (mapping == null) {
			return false;
		}
		if (!mapping.consumeClick()) {
			return false;
		}
		return !wasModifiedPress(mapping);
	}

	/** Drains every queued click, reporting whether any unmodified press was among them. */
	public static boolean drainClicks(KeyMapping mapping) {
		boolean clicked = false;
		while (consumeClick(mapping)) {
			clicked = true;
		}
		return clicked;
	}

	/** Whether a blocking modifier is currently held that is not itself this binding's key. */
	public static boolean blockingModifierDown(KeyMapping mapping) {
		return blockingModifierDown(boundKeyValue(mapping));
	}

	/** Same check for bindings stored as a raw key rather than a {@link KeyMapping}. */
	public static boolean blockingModifierDown(InputConstants.Key key) {
		return blockingModifierDown(key != null ? key.getValue() : InputConstants.UNKNOWN.getValue());
	}

	private static boolean wasModifiedPress(KeyMapping mapping) {
		int bound = boundKeyValue(mapping);
		if (bound == InputConstants.UNKNOWN.getValue()) {
			return false;
		}
		AtomicInteger pending = MODIFIED_PRESSES.get(bound);
		if (pending == null) {
			return false;
		}
		while (true) {
			int current = pending.get();
			if (current <= 0) {
				MODIFIED_PRESSES.remove(bound, pending);
				return false;
			}
			if (pending.compareAndSet(current, current - 1)) {
				return true;
			}
		}
	}

	private static int boundKeyValue(KeyMapping mapping) {
		if (mapping == null) {
			return InputConstants.UNKNOWN.getValue();
		}
		try {
			InputConstants.Key key = InputConstants.getKey(mapping.saveString());
			return key != null ? key.getValue() : InputConstants.UNKNOWN.getValue();
		} catch (Throwable ignored) {
			// An unrecognized save string simply means we cannot exclude a self-bound modifier.
			return InputConstants.UNKNOWN.getValue();
		}
	}

	/**
	 * @param excludedKeyValue a key that must not block itself, so binding an action directly to a
	 *                         modifier key keeps working.
	 */
	private static boolean blockingModifierDown(int excludedKeyValue) {
		Minecraft client = Minecraft.getInstance();
		if (client == null || client.getWindow() == null) {
			return false;
		}
		for (int keyValue : modifierKeyValues()) {
			if (keyValue == InputConstants.UNKNOWN.getValue() || keyValue == excludedKeyValue) {
				continue;
			}
			try {
				if (InputConstants.isKeyDown(client.getWindow(), keyValue)) {
					return true;
				}
			} catch (Throwable ignored) {
				// Keep vanilla behavior for input backends that cannot poll this key.
			}
		}
		return false;
	}

	private static int[] modifierKeyValues() {
		int[] cached = modifierKeyValues;
		if (cached != null) {
			return cached;
		}
		int[] resolved = new int[BLOCKING_MODIFIER_NAMES.length];
		for (int index = 0; index < BLOCKING_MODIFIER_NAMES.length; index++) {
			int value = InputConstants.UNKNOWN.getValue();
			try {
				InputConstants.Key key = InputConstants.getKey(BLOCKING_MODIFIER_NAMES[index]);
				if (key != null) {
					value = key.getValue();
				}
			} catch (Throwable ignored) {
				// This target does not expose the name; the remaining modifiers still apply.
			}
			resolved[index] = value;
		}
		modifierKeyValues = resolved;
		return resolved;
	}
}
