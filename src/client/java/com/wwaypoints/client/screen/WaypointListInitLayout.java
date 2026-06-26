package com.wwaypoints.client.screen;

import com.wwaypoints.client.UiScale;

final class WaypointListInitLayout {
	private WaypointListInitLayout() {
	}

	static Frame frame(int width, int height, float uiScale) {
		int listRowHeight = UiScale.s(WaypointListScreen.LIST_ROW_HEIGHT, uiScale, 14);
		int listRowGap = UiScale.s(WaypointListScreen.LIST_ROW_GAP, uiScale, 2);
		int listSpacing = listRowHeight + listRowGap;
		int listInnerPadding = UiScale.s(WaypointListScreen.LIST_INNER_PADDING, uiScale, 4);
		int listScrollPadding = UiScale.s(WaypointListScreen.LIST_SCROLL_PADDING, uiScale, 18);
		int contextRowHeight = UiScale.s(WaypointListScreen.CONTEXT_ROW_HEIGHT, uiScale, 12);
		int contextPad = UiScale.s(WaypointListScreen.CONTEXT_PAD, uiScale, 2);
		int contextHpad = UiScale.s(WaypointListScreen.CONTEXT_HPAD, uiScale, 4);

		int minDim = Math.min(width, height);
		int windowMargin = Math.max(8, Math.min(24, minDim / 18));
		int windowWidth = Math.min(width - windowMargin * 2, 920);
		int windowHeight = Math.min(height - windowMargin * 2, 560);
		int windowLeft = (width - windowWidth) / 2;
		int windowTop = (height - windowHeight) / 2;

		boolean compact = windowHeight < 420 || windowWidth < 720;
		int panelPadding = UiScale.s(compact ? 12 : 16, uiScale, 8);
		int headerHeight = UiScale.s(compact ? 16 : 18, uiScale, 12);
		int headerGap = UiScale.s(compact ? 6 : 8, uiScale, 4);
		int footerGap = UiScale.s(compact ? 6 : 8, uiScale, 4);

		int listLeft = windowLeft + panelPadding;
		int listWidth = Math.min(300, Math.max(260, (int)Math.round(windowWidth * 0.30)));
		int detailsLeft = listLeft + listWidth + panelPadding;
		int detailsWidth = windowLeft + windowWidth - panelPadding - detailsLeft;
		int detailsTop = windowTop + panelPadding;

		return new Frame(
			listRowHeight,
			listRowGap,
			listSpacing,
			listInnerPadding,
			listScrollPadding,
			contextRowHeight,
			contextPad,
			contextHpad,
			windowWidth,
			windowHeight,
			windowLeft,
			windowTop,
			compact,
			panelPadding,
			headerHeight,
			headerGap,
			footerGap,
			listLeft,
			listWidth,
			detailsLeft,
			detailsWidth,
			detailsTop
		);
	}

	static Content content(Frame frame, float uiScale, int searchBoxY, int fontLineHeight) {
		int sectionTitleY = Math.max(frame.windowTop() + UiScale.s(26, uiScale, 18), searchBoxY - UiScale.s(14, uiScale, 10));
		int modeHintHeight = UiScale.s(frame.compact() ? 26 : 30, uiScale, 18);
		int modeHintY = frame.detailsTop() + frame.headerHeight() + 2;
		int rowGap = UiScale.s(frame.compact() ? 4 : 6, uiScale, 3);
		int listTop = searchBoxY + UiScale.s(28, uiScale, 20);
		int baseButtonHeight = UiScale.s(frame.compact() ? 18 : 20, uiScale, 14);
		int listControlsHeight = baseButtonHeight + rowGap;
		int availableListHeight = frame.windowTop() + frame.windowHeight()
			- frame.panelPadding()
			- frame.footerGap()
			- baseButtonHeight
			- UiScale.s(8, uiScale, 4)
			- listTop;
		int listHeight = Math.max(0, availableListHeight);
		int fieldHeight = UiScale.s(frame.compact() ? 18 : 20, uiScale, 14);
		int detailsCardPad = UiScale.s(frame.compact() ? 10 : 12, uiScale, 8);
		int detailsCardTop = frame.detailsTop() + frame.headerHeight() + frame.headerGap() + modeHintHeight - UiScale.s(4, uiScale, 2);
		int firstFieldY = detailsCardTop + detailsCardPad + fontLineHeight + UiScale.s(5, uiScale, 3);
		int copyButtonWidth = UiScale.s(112, uiScale, 88);
		int preferredPicker = frame.compact() ? 76 : 88;
		int cardPad = UiScale.s(12, uiScale, 8);
		int closeY = frame.windowTop() + frame.windowHeight() - 30;
		int createY = closeY - rowGap - baseButtonHeight;
		int deleteY = createY - rowGap - baseButtonHeight;
		return new Content(
			sectionTitleY,
			modeHintHeight,
			modeHintY,
			rowGap,
			listTop,
			baseButtonHeight,
			listControlsHeight,
			listHeight,
			fieldHeight,
			detailsCardPad,
			detailsCardTop,
			firstFieldY,
			copyButtonWidth,
			preferredPicker,
			cardPad,
			closeY,
			createY,
			deleteY
		);
	}

	record Frame(
		int listRowHeight,
		int listRowGap,
		int listSpacing,
		int listInnerPadding,
		int listScrollPadding,
		int contextRowHeight,
		int contextPad,
		int contextHpad,
		int windowWidth,
		int windowHeight,
		int windowLeft,
		int windowTop,
		boolean compact,
		int panelPadding,
		int headerHeight,
		int headerGap,
		int footerGap,
		int listLeft,
		int listWidth,
		int detailsLeft,
		int detailsWidth,
		int detailsTop
	) {
	}

	record Content(
		int sectionTitleY,
		int modeHintHeight,
		int modeHintY,
		int rowGap,
		int listTop,
		int baseButtonHeight,
		int listControlsHeight,
		int listHeight,
		int fieldHeight,
		int detailsCardPad,
		int detailsCardTop,
		int firstFieldY,
		int copyButtonWidth,
		int preferredPicker,
		int cardPad,
		int closeY,
		int createY,
		int deleteY
	) {
	}
}







