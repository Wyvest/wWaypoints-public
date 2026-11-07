package com.wwaypoints.client.screen;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.ArrayList;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.input.MouseButtonEvent;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BlockPropertiesToggleTest {
	private static MouseButtonEvent click(double x, double y, int button) {
		//? if >=26.3 {
		/*return com.wwaypoints.client.compat.SdlInputCompat.mouseEvent(x, y, button);
		*///?} else if >=1.21.9 {
		return new MouseButtonEvent(x, y, new net.minecraft.client.input.MouseButtonInfo(button, 0));
		//?} else {
		/*return new MouseButtonEvent(x, y, com.mojang.blaze3d.platform.InputConstants.Type.MOUSE.getOrCreate(button));
		*///?}
	}

	@Test void labelDescriptionAndIndicatorEachToggleExactlyOnce() {
		AtomicInteger changes = new AtomicInteger();
		var toggle = BlockPropertiesUi.toggle(0, 0, "Block Display", () -> false, changes::incrementAndGet);
		var widgets = new ArrayList<AbstractWidget>();
		BlockPropertiesUi.addRow(widgets::add, toggle, 20, 30, 400, "Block Display", "Show the block highlight.");
		assertTrue(toggle.mouseClicked(click(25, 35, 0), false));
		assertTrue(toggle.mouseClicked(click(40, 57, 0), false));
		assertTrue(toggle.mouseClicked(click(402, 50, 0), false));
		assertEquals(3, changes.get());
		assertFalse(toggle.mouseClicked(click(25, 29, 0), false));
		assertFalse(toggle.mouseClicked(click(420, 45, 0), false));
		assertFalse(toggle.mouseClicked(click(25, 35, 1), false));
		assertEquals(3, changes.get());
	}

	@Test void disabledAndHiddenRowsCannotChangeState() {
		AtomicInteger changes = new AtomicInteger();
		var toggle = BlockPropertiesUi.toggle(20, 30, "Through Walls", () -> false, changes::incrementAndGet);
		BlockPropertiesUi.addRow(ignored -> {}, toggle, 20, 30, 400, "Through Walls", "Show highlights behind blocks.");
		toggle.active = false;
		assertFalse(toggle.mouseClicked(click(25, 35, 0), false));
		toggle.active = true;
		toggle.visible = false;
		assertFalse(toggle.mouseClicked(click(25, 35, 0), false));
		assertEquals(0, changes.get());
	}

	@Test void blockOnlyRowExplainsWhyDisplayCannotBeDisabled() {
		AtomicInteger changes = new AtomicInteger();
		var toggle = BlockPropertiesUi.toggle(20, 30, "Block Display", () -> true, changes::incrementAndGet);
		BlockPropertiesUi.addPresetBlockDisplayRow(ignored -> {}, toggle, 20, 30, 400, true);
		BlockPropertiesUi.setActive(toggle, false, true);
		assertEquals("Block Display. Always on for the Block Only preset.", toggle.getMessage().getString());
		assertTrue(toggle.isLocked());
		assertFalse(toggle.mouseClicked(click(25, 35, 0), false));
		assertEquals(0, changes.get());
	}

	@Test void ordinaryPresetDisplayHasNoLock() {
		var toggle = BlockPropertiesUi.toggle(20, 30, "Block Display", () -> true, () -> {});
		BlockPropertiesUi.addPresetBlockDisplayRow(ignored -> {}, toggle, 20, 30, 400, false);
		assertFalse(toggle.isLocked());
		assertEquals("Block Display. Show the block highlight.", toggle.getMessage().getString());
	}

	@Test void lockHoverUsesItsNativeIconBoundsEvenWhenToggleIsDisabled() {
		var toggle = BlockPropertiesUi.toggle(20, 30, "Block Display", () -> true, () -> fail("Locked"));
		toggle.setWidth(400);
		CompatWidget.setHeight(toggle, 40);
		toggle.setLocked(true);
		toggle.active = false;
		assertTrue(toggle.isLockHovered(374, 42));
		assertTrue(toggle.isLockHovered(389, 57));
		assertFalse(toggle.isLockHovered(373, 42));
		assertFalse(toggle.isLockHovered(390, 42));
		assertFalse(toggle.isLockHovered(374, 58));
		toggle.visible = false;
		assertFalse(toggle.isLockHovered(380, 50));
		toggle.visible = true;
		toggle.setLocked(false);
		assertFalse(toggle.isLockHovered(380, 50));
	}
	@Test void resetUsesNormalActionAndTracksItsDefault() {
		boolean[] value = {true};
		AtomicInteger changes = new AtomicInteger();
		var toggle = BlockPropertiesUi.toggle(20, 30, "Through Walls", () -> value[0], () -> {
			value[0] = !value[0];
			changes.incrementAndGet();
		}).withDefault(() -> false);
		assertTrue(toggle.differsFromDefault());
		toggle.revertToDefault();
		assertFalse(value[0]);
		assertFalse(toggle.differsFromDefault());
		toggle.revertToDefault();
		assertEquals(1, changes.get());
	}

	@Test void rowDoesNotStealResetClicks() {
		boolean[] value = {true};
		var toggle = BlockPropertiesUi.toggle(20, 30, "Through Walls", () -> value[0], () -> value[0] = !value[0])
			.withDefault(() -> false);
		toggle.setWidth(400);
		CompatWidget.setHeight(toggle, 40);
		var reset = new SettingsRevertButton(toggle, toggle, "Through Walls", 120, 30);
		toggle.setResetButton(reset);
		assertTrue(reset.isMouseOver(125, 35));
		assertFalse(toggle.mouseClicked(click(125, 35, 0), false));
		assertTrue(value[0]);
		assertTrue(reset.mouseClicked(click(125, 35, 0), false));
		assertFalse(value[0]);
	}

}
