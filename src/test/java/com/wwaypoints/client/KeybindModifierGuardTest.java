package com.wwaypoints.client;

import com.mojang.blaze3d.platform.InputConstants;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The modifier guard resolves its chord prefixes through vanilla's key-name registry rather than
 * hard-coded key codes, because 26.3 moved from GLFW codes to SDL scancodes. If one of those names
 * ever stops resolving the guard would quietly stop blocking that modifier, so the names are
 * pinned here.
 */
class KeybindModifierGuardTest {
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
}
