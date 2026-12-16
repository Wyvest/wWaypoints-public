package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.WidgetVisibility;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.input.KeyEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.lwjgl.glfw.GLFW;
import static org.junit.jupiter.api.Assertions.*;

class UiSelectionKeyboardTest {
	@AfterEach void closeMenus() { UiDropdown.closeAnyMenu(); }

	private static KeyEvent key(int key) { return TestKeyEvents.press(key); }

	@Test void dropdownOpeningAndEscapeDoNotChangeTheSavedSelection() {
		List<String> changes = new ArrayList<>();
		UiDropdown<String> dropdown = new UiDropdown<>(0, 0, 120, 20,
			List.of("Current world", "Other worlds"), "Current world", v -> v, changes::add);
		dropdown.setFocused(true);
		assertTrue(dropdown.keyPressed(key(GLFW.GLFW_KEY_SPACE)));
		assertTrue(UiDropdown.isAnyMenuOpen());
		assertTrue(dropdown.keyPressed(key(GLFW.GLFW_KEY_DOWN)));
		assertEquals("Current world", dropdown.getValue());
		assertTrue(dropdown.keyPressed(key(GLFW.GLFW_KEY_ESCAPE)));
		assertFalse(UiDropdown.isAnyMenuOpen());
		assertEquals("Current world", dropdown.getValue());
		assertTrue(changes.isEmpty());
	}

	@Test void dropdownNavigationCommitsOnceAndCanReachOptionsBeyondTheVisibleRows() {
		List<Integer> choices = java.util.stream.IntStream.range(0, 15).boxed().toList();
		List<Integer> changes = new ArrayList<>();
		UiDropdown<Integer> dropdown = new UiDropdown<>(0, 0, 120, 20,
			choices, 0, String::valueOf, changes::add);
		dropdown.setFocused(true);
		assertTrue(dropdown.keyPressed(key(GLFW.GLFW_KEY_ENTER)));
		for (int i = 0; i < 20; i++) assertTrue(dropdown.keyPressed(key(GLFW.GLFW_KEY_DOWN)));
		assertTrue(changes.isEmpty());
		assertTrue(dropdown.keyPressed(key(GLFW.GLFW_KEY_KP_ENTER)));
		assertEquals(14, dropdown.getValue());
		assertEquals(List.of(14), changes);
		assertFalse(UiDropdown.isAnyMenuOpen());
		assertTrue(dropdown.keyPressed(key(GLFW.GLFW_KEY_UP)));
		assertEquals(List.of(14, 13), changes);
	}

	@Test void losingFocusCancelsPendingDropdownNavigation() {
		List<String> changes = new ArrayList<>();
		UiDropdown<String> dropdown = new UiDropdown<>(0, 0, 120, 20,
			List.of("A", "B"), "A", v -> v, changes::add);
		dropdown.setFocused(true);
		dropdown.keyPressed(key(GLFW.GLFW_KEY_ENTER));
		dropdown.keyPressed(key(GLFW.GLFW_KEY_DOWN));
		dropdown.setFocused(false);
		assertFalse(UiDropdown.isAnyMenuOpen());
		assertEquals("A", dropdown.getValue());
		assertTrue(changes.isEmpty());
	}

	@Test void actionHeadersRunOnlyWhenCommittedEvenWhenTheOptionWasAlreadySelected() {
		AtomicInteger changes = new AtomicInteger();
		UiDropdown<String> dropdown = new UiDropdown<>(0, 0, 120, 20,
			List.of("A", "B"), "A", v -> v, ignored -> changes.incrementAndGet())
			.withActionHeader(null, "Choose preset", false);
		dropdown.setFocused(true);
		dropdown.keyPressed(key(GLFW.GLFW_KEY_ENTER));
		assertEquals(0, changes.get());
		dropdown.keyPressed(key(GLFW.GLFW_KEY_ENTER));
		assertEquals(1, changes.get());
		dropdown.keyPressed(key(GLFW.GLFW_KEY_SPACE));
		dropdown.keyPressed(key(GLFW.GLFW_KEY_ESCAPE));
		assertEquals(1, changes.get());
		dropdown.keyPressed(key(GLFW.GLFW_KEY_DOWN));
		assertTrue(UiDropdown.isAnyMenuOpen());
		assertEquals("A", dropdown.getValue());
		assertEquals(1, changes.get());
		dropdown.keyPressed(key(GLFW.GLFW_KEY_ENTER));
		assertEquals("B", dropdown.getValue());
		assertEquals(2, changes.get());
	}

	@Test void unavailableDropdownsDoNotOpenOrChange() {
		AtomicInteger changes = new AtomicInteger();
		UiDropdown<String> dropdown = new UiDropdown<>(0, 0, 120, 20,
			List.of("A", "B"), "A", v -> v, ignored -> changes.incrementAndGet());
		assertFalse(dropdown.keyPressed(key(GLFW.GLFW_KEY_ENTER)));
		dropdown.setFocused(true);
		dropdown.active = false;
		assertFalse(dropdown.keyPressed(key(GLFW.GLFW_KEY_DOWN)));
		dropdown.active = true;
		WidgetVisibility.set(dropdown, false);
		assertFalse(dropdown.keyPressed(key(GLFW.GLFW_KEY_SPACE)));
		assertFalse(UiDropdown.isAnyMenuOpen());
		assertEquals(0, changes.get());
	}

	@Test void toggleUsesSpaceAndEnterWithoutActivatingUnavailableControls() {
		AtomicBoolean value = new AtomicBoolean(false);
		UiToggle toggle = new UiToggle(0, 0, 28, 12, value::get, value::set);
		assertFalse(toggle.keyPressed(key(GLFW.GLFW_KEY_SPACE)));
		toggle.setFocused(true);
		assertTrue(toggle.keyPressed(key(GLFW.GLFW_KEY_SPACE)));
		assertTrue(value.get());
		assertTrue(toggle.keyPressed(key(GLFW.GLFW_KEY_ENTER)));
		assertFalse(value.get());
		toggle.active = false;
		assertFalse(toggle.keyPressed(key(GLFW.GLFW_KEY_ENTER)));
		toggle.active = true;
		WidgetVisibility.set(toggle, false);
		assertFalse(toggle.keyPressed(key(GLFW.GLFW_KEY_SPACE)));
		assertFalse(value.get());
	}
}
