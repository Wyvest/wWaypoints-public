package com.wwaypoints.client.screen;

import java.lang.reflect.Field;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.lwjgl.glfw.GLFW;
import static org.junit.jupiter.api.Assertions.*;

class UiDropdownPointerTest {
    @AfterEach void close() { UiDropdown.closeAnyMenu(); }
    private UiDropdown<String> open() {
        var dropdown = new UiDropdown<>(0, 0, 120, 20, List.of("A", "B"), "A", v -> v, v -> fail("Selection changed"));
        dropdown.setFocused(true);
        assertTrue(dropdown.keyPressed(TestKeyEvents.press(GLFW.GLFW_KEY_SPACE)));
        return dropdown;
    }
    private MouseButtonEvent click(int button) {
        return com.wwaypoints.client.TestMouseEvents.at(10, 10, button);
    }
    @Test void menuOwnsPointerWithoutLosingItsLogicalCoordinatesAtDifferentScales() {
        open();
        for (double scale : new double[] {.5, 1, 1.75}) {
            int x = (int)Math.round(300 / scale), y = (int)Math.round(240 / scale);
            var pointer = UiDropdownPointer.capture(x, y);
            assertEquals(x, pointer.x()); assertEquals(y, pointer.y());
            assertTrue(TemplateListUi.contains(x, y, x - 1, y - 1, 30, 30));
            assertFalse(TemplateListUi.contains(pointer.backgroundX(), pointer.backgroundY(), x - 1, y - 1, 30, 30));
        }
        UiDropdown.closeAnyMenu();
        var pointer = UiDropdownPointer.capture(300, 240);
        assertEquals(300, pointer.backgroundX()); assertEquals(240, pointer.backgroundY());
    }
    @Test void clickingTheOwnerClosesAndConsumesInsteadOfPassingThrough() {
        open();
        assertTrue(UiDropdown.handleGlobalClick(click(0), false));
        assertFalse(UiDropdown.isAnyMenuOpen());
    }
    @Test void ownerDoubleClickActionRemainsAvailableWithoutForwardingTheClick() {
        AtomicInteger actions = new AtomicInteger();
        open().onHeaderDoubleClick(actions::incrementAndGet);
        assertTrue(UiDropdown.handleGlobalClick(click(0), true));
        assertEquals(1, actions.get());
        assertFalse(UiDropdown.isAnyMenuOpen());
    }
    @Test void rightClickDismissesWithoutActivatingBackgroundControls() {
        open();
        assertTrue(UiDropdown.handleGlobalClick(click(1)));
        assertFalse(UiDropdown.isAnyMenuOpen());
    }
    @Test void captureContinuesDuringClosingAndExpiresEvenWithoutAnotherMenuRender() throws Exception {
        open();
        Object menu = field("openMenu").get(null);
        field("renderedMenu").set(null, menu);
        field("openMenu").set(null, null);
        field("menuVisualProgress").setFloat(null, 1);
        field("menuAnimLastMillis").setLong(null, System.currentTimeMillis());
        assertTrue(UiDropdown.capturesPointer());
        assertTrue(UiDropdown.handleGlobalClick(click(0)));
        field("menuAnimLastMillis").setLong(null, System.currentTimeMillis() - 1000);
        assertFalse(UiDropdown.capturesPointer());
        assertFalse(UiDropdown.handleGlobalClick(click(0)));
    }
    @Test void customModalCaptureUsesTheSameBackgroundPointerPolicy() {
        var pointer = UiDropdownPointer.capture(42, 57, true);
        assertEquals(42, pointer.x()); assertEquals(57, pointer.y());
        assertEquals(UiDropdownPointer.HIDDEN, pointer.backgroundX());
        assertEquals(UiDropdownPointer.HIDDEN, pointer.backgroundY());
    }
    @Test void compactMenusKeepTheirRowLimitWhileNavigating() throws Exception {
        var dropdown = new UiDropdown<>(0, 0, 120, 30, List.of("A", "B", "C", "D", "E", "F"),
            "A", v -> v, v -> fail("Selection changed")).withMaxVisibleRows(4);
        dropdown.setFocused(true);
        assertTrue(dropdown.keyPressed(TestKeyEvents.press(GLFW.GLFW_KEY_SPACE)));
        for (int i = 0; i < 5; i++) {
            assertTrue(dropdown.keyPressed(TestKeyEvents.press(GLFW.GLFW_KEY_DOWN)));
        }
        Object menu = field("openMenu").get(null);
        var visibleRows = UiDropdown.class.getDeclaredMethod("menuVisibleRows", menu.getClass());
        visibleRows.setAccessible(true);
        assertEquals(4, visibleRows.invoke(null, menu));
        Field scrollRow = menu.getClass().getDeclaredField("scrollRow");
        scrollRow.setAccessible(true);
        assertEquals(2, scrollRow.getInt(menu));
    }
    private Field field(String name) throws Exception {
        Field field = UiDropdown.class.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }
}
