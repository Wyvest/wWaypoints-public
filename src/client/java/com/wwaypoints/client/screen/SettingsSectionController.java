package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;

/** Owns card disclosure, reflow and clipping without rebuilding live controls during motion. */
final class SettingsSectionController {
	private final Map<String, SettingsSectionState> states = new HashMap<>();
	private final List<Section> sections = new ArrayList<>();
	private final Map<AbstractWidget, Integer> originalWidgetY = new IdentityHashMap<>();
	private List<RowText> originalRows = List.of();
	private List<RowActionTarget> originalActions = List.of();
	private final List<RowText> unsectionedRows = new ArrayList<>();
	private int originalHighlightY;
	private int removedTotal = -1;

	boolean active() { return !sections.isEmpty(); }
	void resetLayout() {
		sections.clear();
		originalWidgetY.clear();
		originalRows = List.of();
		originalActions = List.of();
		unsectionedRows.clear();
		removedTotal = -1;
	}

	private static String pageContext(SettingsScreen.Page page, int importSubTab) {
		return page.name() + ":" + (page == SettingsScreen.Page.IMPORT ? importSubTab : 0);
	}

	private static String context(SettingsScreen screen) {
		var extension = SettingsExtensions.active(screen);
		return extension != null ? extension.id().toString() : pageContext(screen.page, screen.importSubTab);
	}

	void capture(SettingsScreen screen) {
		resetLayout();
		if (screen.detachedStylistActive() || !SettingsShellRenderer.pageUsesCards(screen.page, screen.isSearchActive())) return;
		SettingsShellRenderer.buildCards(screen.contentCards, true, screen.headers, screen.contentBaseY, screen.rowTexts, screen.contentTop);
		originalWidgetY.putAll(screen.contentBaseY);
		originalRows = List.copyOf(screen.rowTexts);
		originalActions = List.copyOf(screen.rowActionTargets);
		originalHighlightY = screen.jumpHighlightBaseY;
		Map<String, Integer> occurrences = new HashMap<>();
		for (int i = 0; i < screen.headers.size(); i++) {
			SettingsHeader header = screen.headers.get(i);
			if (i >= screen.contentCards.size()) break;
			String key = context(screen) + ":" + header.text + ":" + occurrences.merge(header.text, 1, Integer::sum);
			SettingsSectionState state = new SettingsSectionState(!WaypointsClient.getConfig().collapsedSettingsSections.contains(key));
			states.put(key, state);
			Section section = new Section(key, header, screen.contentCards.get(i), state);
			section.button = new SettingsSectionButton(screen, header, state, () -> toggle(screen, section));
			screen.addSettingsWidget(section.button);
			sections.add(section);
		}
		update(screen, true);
		if (screen.jumpHighlightUntilMs > System.currentTimeMillis() && screen.jumpHighlightBaseY >= 0) {
			screen.contentScroll = UiListViewport.clampPixelScroll(screen.jumpHighlightBaseY - screen.contentTop - 12, screen.contentMaxScroll);
			SettingsContentRows.applyContentScroll(screen);
		}
	}

	void revealSearchResult(SettingsScreen screen, SettingsSearchEntry entry) {
		String prefix = pageContext(entry.page(), screen.importSubTab) + ":" + entry.section() + ":";
		states.forEach((key, state) -> { if (key.startsWith(prefix)) state.expand(); });
		if (WaypointsClient.getConfig().collapsedSettingsSections.removeIf(key -> key.startsWith(prefix))) WaypointsClient.saveConfig();
	}

	private void toggle(SettingsScreen screen, Section section) {
		UiDropdown.closeAnyMenu();
		SettingsKeybindCaptureController.cancel(screen, false);
		section.state.toggle(System.currentTimeMillis(), UiAnimations.all());
		var collapsed = WaypointsClient.getConfig().collapsedSettingsSections;
		boolean changed = section.state.expanded() ? collapsed.remove(section.key) : collapsed.add(section.key);
		if (changed) WaypointsClient.saveConfig();
		if (!section.state.expanded()) {
			// A field that disappears must not keep receiving keyboard or drag input.
			for (var entry : originalWidgetY.entrySet()) {
				if (belongs(section, entry.getValue())) entry.getKey().setFocused(false);
			}
			screen.setFocused(section.button);
			screen.setDragging(false);
		}
		update(screen, true);
	}

	void update(SettingsScreen screen, boolean force) {
		if (!active()) return;
		int removed = 0;
		long now = System.currentTimeMillis();
		boolean changed = force;
		for (Section section : sections) {
			int cut = SettingsSectionState.removedHeight(section.card.bottom() - section.card.top(), section.state.reveal(now, UiAnimations.all()));
			changed |= cut != section.cut;
			section.cut = cut;
			section.offset = removed;
			removed += cut;
		}
		if (!changed && removed == removedTotal) return;
		removedTotal = removed;
		screen.headers.clear();
		screen.rowTexts.clear();
		screen.rowActionTargets.clear();
		screen.contentCards.clear();
		unsectionedRows.clear();
		for (Section section : sections) {
			section.rows.clear();
			SettingsHeader h = section.header;
			screen.headers.add(new SettingsHeader(h.y - section.offset, h.text, h.targetPage(), h.color()));
			screen.contentCards.add(new ContentCard(section.card.top() - section.offset, bottom(section), h.text));
			section.button.setY(h.y - section.offset - SettingsSectionButton.TOP_OFFSET - screen.contentScroll);
			screen.contentBaseY.put(section.button, h.y - section.offset - SettingsSectionButton.TOP_OFFSET);
			section.button.refreshMessage();
		}
		for (var entry : originalWidgetY.entrySet()) {
			Section section = sectionAt(entry.getValue());
			screen.contentBaseY.put(entry.getKey(), entry.getValue() - (section != null ? section.offset : 0));
		}
		for (RowText row : originalRows) {
			Section section = sectionAt(row.y);
			int offset = section != null ? section.offset : 0;
			RowText shifted = new RowText(row.y - offset, row.label, row.description, row.labelComponent, row.descriptionComponent,
				row.meta, row.boxHeight, row.x, row.w, row.labelColor, row.descColor, row.action, row.enabledSupplier);
			if (section != null && shifted.y < bottom(section) && section.state.reveal(now, UiAnimations.all()) > 0) {
				section.rows.add(shifted);
				screen.rowTexts.add(shifted);
			} else if (section == null) {
				unsectionedRows.add(shifted);
				screen.rowTexts.add(shifted);
			}
		}
		for (RowActionTarget action : originalActions) {
			Section section = sectionAt(action.y());
			int y = action.y() - (section != null ? section.offset : 0);
			if (section == null || section.state.expanded() && y + action.h() <= bottom(section)) {
				screen.rowActionTargets.add(new RowActionTarget(action.x(), y, action.w(), action.h(), action.action()));
			}
		}
		Section highlightSection = sectionAt(originalHighlightY);
		screen.jumpHighlightBaseY = originalHighlightY - (highlightSection != null ? highlightSection.offset : 0);
		int maxBottom = screen.contentCards.stream().mapToInt(ContentCard::bottom).max().orElse(screen.contentTop);
		screen.contentMaxScroll = Math.max(0, maxBottom - screen.contentBottom + 8);
		screen.contentScroll = UiListViewport.clampPixelScroll(screen.contentScroll, screen.contentMaxScroll);
		SettingsContentRows.applyContentScroll(screen);
	}

	void clipWidgets(SettingsScreen screen) {
		if (!active()) return;
		for (var entry : originalWidgetY.entrySet()) {
			AbstractWidget widget = entry.getKey();
			Section section = sectionAt(entry.getValue());
			if (section == null) continue;
			int limit = bottom(section) - screen.contentScroll;
			boolean bodyVisible = section.card.bottom() - section.card.top() - section.cut > SettingsSectionState.COLLAPSED_HEIGHT;
			widget.visible &= bodyVisible && widget.getY() + widget.getHeight() <= limit;
			widget.active &= widget.visible && section.state.expanded() && widget.getY() + widget.getHeight() <= limit;
		}
		for (Section section : sections) {
			section.button.setY(section.header.y - section.offset - SettingsSectionButton.TOP_OFFSET - screen.contentScroll);
			section.button.visible = section.button.getY() + section.button.getHeight() > screen.contentTop && section.button.getY() < screen.contentBottom;
			section.button.active = section.button.visible;
		}
	}

	void renderBody(SettingsScreen screen, GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		// Extension builders may put content before their first section header.
		SettingsRowTextRenderer.renderWrapped(graphics, screen.screenFont(), unsectionedRows, screen.contentScroll,
			screen.contentTop, screen.contentBottom, false, 0, 0, null);
		for (var entry : originalWidgetY.entrySet()) {
			if (sectionAt(entry.getValue()) == null) com.wwaypoints.client.compat.GuiCompat.render(entry.getKey(), graphics, mouseX, mouseY, delta);
		}
		for (Section section : sections) {
			if (section.card.bottom() - section.card.top() - section.cut <= SettingsSectionState.COLLAPSED_HEIGHT) continue;
			int top = Math.max(screen.contentTop, section.header.y - section.offset + SettingsSectionButton.BODY_OFFSET - screen.contentScroll);
			int bottom = Math.min(screen.contentBottom, bottom(section) - screen.contentScroll);
			if (bottom <= top) continue;
			graphics.enableScissor(screen.scFloor(screen.panelLeft + 8), screen.scFloor(top), screen.scCeil(screen.panelRight - 8), screen.scCeil(bottom));
			SettingsRowTextRenderer.renderWrapped(graphics, screen.screenFont(), section.rows, screen.contentScroll,
				top, bottom, false, 0, 0, null);
			for (var entry : originalWidgetY.entrySet()) {
				if (belongs(section, entry.getValue())) renderClippedWidget(screen, graphics, entry.getKey(), mouseX, mouseY, delta, top, bottom);
			}
			graphics.disableScissor();
		}
	}

	private static void renderClippedWidget(SettingsScreen screen, GuiGraphics graphics, AbstractWidget widget,
		int mouseX, int mouseY, float delta, int top, int bottom) {
		if (widget.getY() >= bottom || widget.getY() + widget.getHeight() <= top) return;
		boolean visible = widget.visible, active = widget.active;
		try {
			// Reveal partial pixels smoothly, but retain full-visibility input and tooltip guards.
			widget.visible = true;
			widget.active = screen.contentBaseActive.getOrDefault(widget, Boolean.TRUE);
			com.wwaypoints.client.compat.GuiCompat.render(widget, graphics, active && visible ? mouseX : -99999, active && visible ? mouseY : -99999, delta);
		} finally {
			widget.visible = visible;
			widget.active = active;
		}
	}

	void renderHeaders(SettingsScreen screen, GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		graphics.enableScissor(screen.scFloor(screen.panelLeft + 8), screen.scFloor(screen.contentTop), screen.scCeil(screen.panelRight - 8), screen.scCeil(screen.contentBottom));
		for (Section section : sections) com.wwaypoints.client.compat.GuiCompat.render(section.button, graphics, mouseX, mouseY, delta);
		graphics.disableScissor();
	}

	boolean headerAt(double x, double y) {
		return sections.stream().anyMatch(section -> section.button.visible && section.button.isMouseOver(x, y));
	}

	private Section sectionAt(int y) {
		for (Section section : sections) if (belongs(section, y)) return section;
		return null;
	}

	private static boolean belongs(Section section, int y) { return y >= section.header.y && y < section.card.bottom(); }
	private static int bottom(Section section) { return section.card.bottom() - section.offset - section.cut; }

	private static final class Section {
		final String key;
		final SettingsHeader header;
		final ContentCard card;
		final SettingsSectionState state;
		final List<RowText> rows = new ArrayList<>();
		SettingsSectionButton button;
		int offset, cut;

		Section(String key, SettingsHeader header, ContentCard card, SettingsSectionState state) {
			this.key = key;
			this.header = header;
			this.card = card;
			this.state = state;
		}
	}
}
