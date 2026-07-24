package com.wwaypoints.client.screen;

import com.wwaypoints.client.UiScale;

final class WaypointListInitLayout {
	private WaypointListInitLayout() {
	}

	static Frame frame(int width, int height, float uiScale) {
		return frame(width, height, uiScale, false);
	}

	static Frame frame(int width, int height, float uiScale, boolean largeUiScale) {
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
		boolean largeCompact = largeUiScale && (windowWidth < 760 || windowHeight < 430);
		if (largeCompact) {
			windowMargin = Math.max(6, Math.min(10, minDim / 36));
			windowWidth = Math.min(width - windowMargin * 2, 920);
			windowHeight = Math.min(height - windowMargin * 2, 560);
		}
		int windowLeft = (width - windowWidth) / 2;
		int windowTop = (height - windowHeight) / 2;

		boolean compact = largeCompact || windowHeight < 420 || windowWidth < 720;
		int panelPadding = largeCompact ? UiScale.s(8, uiScale, 6) : UiScale.s(compact ? 12 : 16, uiScale, 8);
		int headerHeight = UiScale.s(compact ? 16 : 18, uiScale, 12);
		int headerGap = largeCompact ? UiScale.s(4, uiScale, 3) : UiScale.s(compact ? 6 : 8, uiScale, 4);
		int footerGap = largeCompact ? UiScale.s(4, uiScale, 3) : UiScale.s(compact ? 6 : 8, uiScale, 4);

		int listLeft = windowLeft + panelPadding;
		int listWidth = largeCompact
			? Math.min(210, Math.max(160, (int)Math.round(windowWidth * 0.30)))
			: Math.min(300, Math.max(260, (int)Math.round(windowWidth * 0.30)));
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
			largeCompact,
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

	static Frame mapEditorFrame(int width, int height, float uiScale, boolean largeUiScale) {
		Frame base = frame(width, height, uiScale, largeUiScale);
		int popupWidth = Math.min(base.windowWidth(), 680);
		int popupHeight = Math.min(base.windowHeight(), 500);
		int popupLeft = (width - popupWidth) / 2;
		int popupTop = (height - popupHeight) / 2;
		int editorLeft = popupLeft + base.panelPadding();
		int editorWidth = Math.max(1, popupWidth - base.panelPadding() * 2);
		boolean compact = popupWidth < 640 || popupHeight < 440;
		return new Frame(
			base.listRowHeight(), base.listRowGap(), base.listSpacing(), base.listInnerPadding(), base.listScrollPadding(),
			base.contextRowHeight(), base.contextPad(), base.contextHpad(), popupWidth, popupHeight,
			popupLeft, popupTop, compact, base.largeCompact(), base.panelPadding(), base.headerHeight(),
			base.headerGap(), base.footerGap(), editorLeft, 0, editorLeft, editorWidth,
			popupTop + base.panelPadding()
		);
	}

	static Content content(Frame frame, float uiScale, int searchBoxY, int fontLineHeight) {
		int sectionTitleY = Math.max(frame.windowTop() + UiScale.s(26, uiScale, 18), searchBoxY - UiScale.s(14, uiScale, 10));
		int modeHintHeight = frame.largeCompact() ? UiScale.s(16, uiScale, 14) : UiScale.s(frame.compact() ? 26 : 30, uiScale, 18);
		int modeHintY = frame.detailsTop() + frame.headerHeight() + 2;
		int rowGap = UiScale.s(frame.largeCompact() ? 4 : (frame.compact() ? 4 : 6), uiScale, 3);
		int listTop = searchBoxY + UiScale.s(frame.largeCompact() ? 24 : 28, uiScale, 20);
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
		int detailsCardPad = UiScale.s(frame.largeCompact() ? 8 : (frame.compact() ? 10 : 12), uiScale, 8);
		int detailsCardTop = frame.detailsTop() + frame.headerHeight() + frame.headerGap() + modeHintHeight - UiScale.s(4, uiScale, 2);
		int firstFieldY = detailsCardTop + detailsCardPad + fontLineHeight + UiScale.s(5, uiScale, 3);
		int copyButtonWidth = UiScale.s(112, uiScale, 88);
		int preferredPicker = frame.compact() ? 76 : 88;
		int cardPad = UiScale.s(12, uiScale, 8);
		int footerBottomMargin = frame.largeCompact() ? 24 : 30;
		int closeY = frame.windowTop() + frame.windowHeight() - footerBottomMargin;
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

	static int detailsScrollBottom(Frame frame, Content content) {
		if (frame.largeCompact()) {
			return content.createY() - content.rowGap();
		}
		return content.deleteY() - content.rowGap();
	}

	static TopFields topFields(Frame frame, Content content, int copyLabelWidth) {
		int pad = content.detailsCardPad();
		int detailsLeft = frame.detailsLeft();
		int detailsWidth = frame.detailsWidth();
		int fieldHeight = content.fieldHeight();
		int nameX = detailsLeft + pad;
		int innerW = Math.max(40, detailsWidth - pad * 2);
		if (frame.largeCompact()) {
			int gap = innerW < 280 ? 5 : 6;
			int copyW = Math.max(fieldHeight, content.baseButtonHeight());
			int minCoordW = innerW < 280 ? 28 : 44;
			int maxCoordW = 78;
			int minNameW = innerW < 280 ? 72 : 128;
			int availableForCoords = Math.max(0, innerW - minNameW - copyW - gap * 4);
			int coordW = Math.min(maxCoordW, Math.max(1, availableForCoords / 3));
			if (availableForCoords >= minCoordW * 3) {
				coordW = Math.max(minCoordW, coordW);
			}
			int nameW = Math.max(40, innerW - copyW - coordW * 3 - gap * 4);
			int xX = nameX + nameW + gap;
			int yX = xX + coordW + gap;
			int zX = yX + coordW + gap;
			int maxCopyX = detailsLeft + detailsWidth - pad - copyW;
			int copyX = Math.max(nameX, Math.min(maxCopyX, zX + coordW + gap));
			int nextY = content.firstFieldY() + fieldHeight + pad + content.rowGap();
			return new TopFields(
				false,
				nameX,
				content.firstFieldY(),
				nameW,
				xX,
				yX,
				zX,
				content.firstFieldY(),
				coordW,
				copyX,
				copyW,
				false,
				nextY
			);
		}
		int coordGap = 10;
		int compactCopyBtnW = Math.max(fieldHeight, content.baseButtonHeight());
		int fullCopyBtnW = Math.max(content.copyButtonWidth(), copyLabelWidth + 34);
		int nameW = Math.max(180, (int)Math.round(detailsWidth * 0.36));
		int minCoordW = 66;
		int minLargeNameW = 168;
		int copyBtnW = compactCopyBtnW;
		if (!frame.compact()) {
			int availableForName = detailsWidth - pad * 2 - coordGap * 4 - fullCopyBtnW - minCoordW * 3;
			if (availableForName >= minLargeNameW) {
				copyBtnW = fullCopyBtnW;
				nameW = Math.min(nameW, availableForName);
			}
		}
		int coordWidth = Math.max(66, Math.min(92, (detailsWidth - pad * 2 - nameW - copyBtnW - coordGap * 4) / 3));
		int xX = nameX + nameW + coordGap;
		int yX = xX + coordWidth + coordGap;
		int zX = yX + coordWidth + coordGap;
		int copyX = Math.min(zX + coordWidth + coordGap, detailsLeft + detailsWidth - pad - copyBtnW);
		return new TopFields(
			false,
			nameX,
			content.firstFieldY(),
			nameW,
			xX,
			yX,
			zX,
			content.firstFieldY(),
			coordWidth,
			copyX,
			copyBtnW,
			copyBtnW > compactCopyBtnW,
			content.firstFieldY() + fieldHeight + pad + content.rowGap()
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
		boolean largeCompact,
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
		Frame detailsOnly() {
			int editorLeft = windowLeft + panelPadding;
			int editorWidth = Math.max(1, windowWidth - panelPadding * 2);
			return new Frame(
				listRowHeight, listRowGap, listSpacing, listInnerPadding, listScrollPadding,
				contextRowHeight, contextPad, contextHpad, windowWidth, windowHeight,
				windowLeft, windowTop, compact, largeCompact, panelPadding, headerHeight,
				headerGap, footerGap, editorLeft, 0, editorLeft, editorWidth, detailsTop
			);
		}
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

	record TopFields(
		boolean stacked,
		int nameX,
		int nameY,
		int nameW,
		int xX,
		int yX,
		int zX,
		int coordY,
		int coordW,
		int copyX,
		int copyW,
		boolean copyHasLabel,
		int nextY
	) {
	}
}







