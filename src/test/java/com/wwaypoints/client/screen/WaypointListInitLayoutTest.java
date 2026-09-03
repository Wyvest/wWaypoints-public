package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WaypointListInitLayoutTest {
	@Test
	void mapEditorIsCenteredAndBoundedAsAPopup() {
		WaypointListInitLayout.Frame frame = WaypointListInitLayout.mapEditorFrame(1200, 800, 1.0f, false);

		assertEquals(680, frame.windowWidth());
		assertEquals(500, frame.windowHeight());
		assertEquals((1200 - 680) / 2, frame.windowLeft());
		assertEquals((800 - 500) / 2, frame.windowTop());
		assertFalse(frame.compact());
		assertEquals(0, frame.listWidth());
		assertEquals(frame.windowWidth() - frame.panelPadding() * 2, frame.detailsWidth());
		WaypointListInitLayout.Content content = WaypointListInitLayout.content(frame, 1.0f, 0, 9);
		WaypointListInitLayout.TopFields fields = WaypointListInitLayout.topFields(frame, content, 58);
		assertTrue(fields.copyHasLabel());
		assertTrue(fields.copyW() >= content.copyButtonWidth());
	}

	@Test
	void largeScale1080pUsesCompactLargeLayoutWithWiderDetailsPane() {
		WaypointListInitLayout.Frame frame = WaypointListInitLayout.frame(640, 360, 1.0f, true);

		assertTrue(frame.largeCompact());
		assertTrue(frame.compact());
		assertTrue(frame.listWidth() <= 210);
		assertTrue(frame.detailsWidth() >= 400);
		assertTrue(frame.detailsLeft() + frame.detailsWidth() <= frame.windowLeft() + frame.windowWidth() - frame.panelPadding());
	}

	@Test
	void largeScale1440pKeepsExistingDesktopLayout() {
		WaypointListInitLayout.Frame frame = WaypointListInitLayout.frame(853, 480, 1.0f, true);

		assertFalse(frame.largeCompact());
		assertFalse(frame.compact());
		assertEquals(805, frame.windowWidth());
		assertEquals(432, frame.windowHeight());
		assertEquals(260, frame.listWidth());
	}

	@Test
	void compactLargeTopFieldsKeepCoordinatesOnNameLine() {
		WaypointListInitLayout.Frame frame = WaypointListInitLayout.frame(640, 360, 1.0f, true);
		WaypointListInitLayout.Content content = WaypointListInitLayout.content(frame, 1.0f, 45, 9);
		WaypointListInitLayout.TopFields fields = WaypointListInitLayout.topFields(frame, content, 58);

		assertFalse(fields.stacked());
		assertEquals(frame.detailsLeft() + content.detailsCardPad(), fields.nameX());
		assertEquals(fields.nameY(), fields.coordY());
		assertTrue(fields.nameW() >= 128);
		assertTrue(fields.xX() > fields.nameX() + fields.nameW());
		assertTrue(fields.zX() + fields.coordW() < fields.copyX());
		assertTrue(fields.copyX() + fields.copyW() <= frame.detailsLeft() + frame.detailsWidth() - content.detailsCardPad());
		assertFalse(fields.copyHasLabel());
	}

	@Test
	void compactLargeTopFieldsDoNotOverlapOnVeryTightScreens() {
		WaypointListInitLayout.Frame frame = WaypointListInitLayout.frame(426, 240, 1.0f, true);
		WaypointListInitLayout.Content content = WaypointListInitLayout.content(frame, 1.0f, 35, 9);
		WaypointListInitLayout.TopFields fields = WaypointListInitLayout.topFields(frame, content, 58);

		assertFalse(fields.stacked());
		assertEquals(fields.nameY(), fields.coordY());
		assertTrue(fields.nameX() + fields.nameW() < fields.xX());
		assertTrue(fields.xX() + fields.coordW() < fields.yX());
		assertTrue(fields.yX() + fields.coordW() < fields.zX());
		assertTrue(fields.zX() + fields.coordW() < fields.copyX());
		assertTrue(fields.copyX() + fields.copyW() <= frame.detailsLeft() + frame.detailsWidth() - content.detailsCardPad());
	}

	@Test
	void compactLargeDetailsViewportUsesGapAboveCreateButton() {
		WaypointListInitLayout.Frame frame = WaypointListInitLayout.frame(640, 360, 1.0f, true);
		WaypointListInitLayout.Content content = WaypointListInitLayout.content(frame, 1.0f, 51, 9);

		assertEquals(content.createY() - content.rowGap(), WaypointListInitLayout.detailsScrollBottom(frame, content));
	}

	@Test
	void compactLargeUsesTitleOnlyModeHintAndLowerFooter() {
		WaypointListInitLayout.Frame frame = WaypointListInitLayout.frame(640, 360, 1.0f, true);
		WaypointListInitLayout.Content content = WaypointListInitLayout.content(frame, 1.0f, 51, 9);

		assertEquals(16, content.modeHintHeight());
		assertEquals(frame.windowTop() + frame.windowHeight() - 24, content.closeY());
	}

	@Test
	void compactLargeListHeaderFavorsDimensionLabelWithoutOverflowingList() {
		WaypointListHeaderLayout.Initial layout = WaypointListHeaderLayout.initial(true, true, 1.0f, 186);
		int totalWidth = layout.backWidth()
			+ layout.backGap()
			+ layout.folderToggleWidth()
			+ layout.folderToggleGap()
			+ layout.addWaypointWidth()
			+ layout.addWaypointGap()
			+ layout.searchWidth()
			+ layout.gap()
			+ layout.dimensionWidth();

		assertEquals(186, totalWidth);
		assertEquals(layout.buttonHeight(), layout.addWaypointWidth());
		assertTrue(layout.dimensionWidth() >= 76);
		assertTrue(layout.searchWidth() >= 32);
	}

	@Test
	void compactLargeListHeaderShrinksDimensionBeforeOverflowingTinyLists() {
		WaypointListHeaderLayout.Initial layout = WaypointListHeaderLayout.initial(true, true, 1.0f, 160);
		int totalWidth = layout.backWidth()
			+ layout.backGap()
			+ layout.folderToggleWidth()
			+ layout.folderToggleGap()
			+ layout.addWaypointWidth()
			+ layout.addWaypointGap()
			+ layout.searchWidth()
			+ layout.gap()
			+ layout.dimensionWidth();

		assertEquals(160, totalWidth);
		assertTrue(layout.searchWidth() >= 18);
	}

	@Test
	void desktopDetailsViewportKeepsExistingReservedActionRow() {
		WaypointListInitLayout.Frame frame = WaypointListInitLayout.frame(853, 480, 1.0f, true);
		WaypointListInitLayout.Content content = WaypointListInitLayout.content(frame, 1.0f, 67, 9);

		assertEquals(content.deleteY() - content.rowGap(), WaypointListInitLayout.detailsScrollBottom(frame, content));
	}

	@Test
	void desktopTopFieldsRemainSingleRow() {
		WaypointListInitLayout.Frame frame = WaypointListInitLayout.frame(853, 480, 1.0f, true);
		WaypointListInitLayout.Content content = WaypointListInitLayout.content(frame, 1.0f, 67, 9);
		WaypointListInitLayout.TopFields fields = WaypointListInitLayout.topFields(frame, content, 58);

		assertFalse(fields.stacked());
		assertEquals(fields.nameY(), fields.coordY());
		assertTrue(fields.nameW() < frame.detailsWidth() - content.detailsCardPad() * 2);
	}
}
