package com.wwaypoints.importers.xaero;

import com.wwaypoints.client.compat.WidgetVisibility;

import com.wwaypoints.client.screen.UiButton;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class XaeroFormViewportTest {
	@Test void expansionScrollsRowsWithoutMovingFooterOrChangingTheirHeight() {
		var viewport = new XaeroFormViewport();
		viewport.reset(44, 180);
		var first = new UiButton(0, 44, 100, 20, Component.empty(), () -> {});
		var last = new UiButton(0, 220, 100, 20, Component.empty(), () -> {});
		viewport.add(first);
		viewport.add(last);
		viewport.contentBottom = 246;
		viewport.apply(false);
		assertTrue(WidgetVisibility.get(first));
		assertFalse(WidgetVisibility.get(last));
		viewport.reveal(1, false);
		assertTrue(WidgetVisibility.get(last));
		assertTrue(last.getY() + last.getHeight() <= viewport.bottom);
		assertEquals(20, last.getHeight());
		assertEquals(180, viewport.bottom);
		viewport.apply(true);
		assertFalse(last.active);
		viewport.apply(false);
		assertTrue(last.active);
	}

	@Test void partialRowsCannotReceiveInputAcrossTheBodyBoundary() {
		assertFalse(XaeroFormViewport.containsRow(36, 20, 44, 180));
		assertFalse(XaeroFormViewport.containsRow(170, 20, 44, 180));
		assertTrue(XaeroFormViewport.containsRow(160, 20, 44, 180));
	}

	@Test void insetControlsStayWithTheirFullLabelRow() {
		var viewport = new XaeroFormViewport();
		viewport.reset(44, 180);
		var toggle = new UiButton(0, 44, 28, 12, Component.empty(), () -> {});
		viewport.add(toggle, 40, 20);
		viewport.contentBottom = 240;
		viewport.apply(false);
		assertFalse(WidgetVisibility.get(toggle));
	}
}
