package com.wwaypoints.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The modifier guard resolves its chord prefixes through vanilla's key-name registry rather than
 * hard-coded key codes, because 26.3 moved from GLFW codes to SDL scancodes. If one of those names
 * ever stops resolving the guard would quietly stop blocking that modifier, so the names are
 * pinned here.
 */
class KeybindModifierGuardTest {
	//? if >=1.21.9 {
	private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(
		Identifier.fromNamespaceAndPath("wwaypoints", "modifier_guard_test")
	);
	//?} else
	//private static final String CATEGORY = "key.categories.wwaypoints.modifier_guard_test";

	@BeforeEach
	@AfterEach
	void clearPendingPresses() {
		KeyMapping.releaseAll();
		KeybindModifierGuard.reset();
	}

	private static final String[] MODIFIER_NAMES = {
		"key.keyboard.left.control",
		"key.keyboard.right.control",
		"key.keyboard.left.alt",
		"key.keyboard.right.alt",
		"key.keyboard.left.win",
		"key.keyboard.right.win"
	};

	@Test
	void everyBlockingModifierNameResolvesToADistinctKey() {
		Set<Integer> values = new LinkedHashSet<>();
		for (String name : MODIFIER_NAMES) {
			InputConstants.Key key = InputConstants.getKey(name);
			assertNotEquals(
				InputConstants.UNKNOWN,
				key,
				"vanilla no longer knows '" + name + "'; the modifier guard would stop blocking it"
			);
			assertTrue(values.add(key.getValue()), "duplicate key value for " + name);
		}
		assertEquals(MODIFIER_NAMES.length, values.size());
	}

	@Test
	void shiftIsNotABlockingModifier() {
		// Sneak plus quick-create is existing wWaypoints behaviour (floating-waypoint removal and
		// sneak-scoped creation), so shift must never be treated as a chord prefix.
		for (String name : MODIFIER_NAMES) {
			assertNotEquals("key.keyboard.left.shift", name);
			assertNotEquals("key.keyboard.right.shift", name);
		}
	}

	@Test
	void toggleSneakAcceptsModifiedPressesButIgnoresRepeatsUntilRelease() {
		InputConstants.Key key = InputConstants.getKey("key.keyboard.b");
		KeyMapping toggle = mapping("key.wwaypoints.test.modified_toggle", key);

		press(key, key, true);
		press(key, key, true);
		assertTrue(KeybindModifierGuard.consumeClick(toggle, true));
		assertFalse(KeybindModifierGuard.consumeClick(toggle, true));

		KeybindModifierGuard.recordRelease(key);
		press(key, key, true);
		assertTrue(KeybindModifierGuard.consumeClick(toggle, true));
		assertFalse(KeybindModifierGuard.consumeClick(toggle, true));
	}

	@Test
	void modifierChangesDuringHoldCannotProduceAnotherToggle() {
		InputConstants.Key key = InputConstants.getKey("key.keyboard.b");
		KeyMapping toggle = mapping("key.wwaypoints.test.changing_modifiers", key);

		press(key, key, true);
		press(key, key, false);
		press(key, key, true);
		assertTrue(KeybindModifierGuard.consumeClick(toggle, true));
		assertFalse(KeybindModifierGuard.consumeClick(toggle, true));

		KeybindModifierGuard.recordRelease(key);
		press(key, key, false);
		assertTrue(KeybindModifierGuard.consumeClick(toggle, true));
	}

	@Test
	void otherActionsStillRejectModifiedPressesAndDrainThemBeforeAcceptedPresses() {
		InputConstants.Key key = InputConstants.getKey("key.keyboard.j");
		InputConstants.Key toggleKey = InputConstants.getKey("key.keyboard.b");
		KeyMapping action = mapping("key.wwaypoints.test.guarded_action", key);

		press(key, toggleKey, true);
		assertFalse(KeybindModifierGuard.consumeClick(action, false));
		assertFalse(action.consumeClick());

		press(key, toggleKey, true);
		press(key, toggleKey, false);
		assertTrue(KeybindModifierGuard.consumeClick(action, false));
		assertFalse(KeybindModifierGuard.consumeClick(action, false));
	}

	@Test
	void focusResetClearsRepeatSuppressionAndStalePressDecisions() {
		InputConstants.Key key = InputConstants.getKey("key.mouse.left");
		KeyMapping toggle = mapping("key.wwaypoints.test.mouse_toggle", key);

		press(key, key, true);
		press(key, key, false);
		KeyMapping.releaseAll();
		KeybindModifierGuard.reset();
		assertFalse(KeybindModifierGuard.consumeClick(toggle, true));

		press(key, key, true);
		assertTrue(KeybindModifierGuard.consumeClick(toggle, true));
		assertFalse(KeybindModifierGuard.consumeClick(toggle, true));
	}

	private static void press(InputConstants.Key key, InputConstants.Key toggleKey, boolean modified) {
		// Unit tests do not apply mixins; supply the native hook's input explicitly.
		KeybindModifierGuard.recordPress(key, toggleKey, modified);
		KeyMapping.click(key);
	}

	private static KeyMapping mapping(String name, InputConstants.Key key) {
		return new KeyMapping(name, key.getType(), key.getValue(), CATEGORY);
	}
}
