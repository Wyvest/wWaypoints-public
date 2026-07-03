package com.wwaypoints.client.screen;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.function.BiConsumer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

@Environment(EnvType.CLIENT)
final class SettingsSearchIndex {
	private SettingsSearchIndex() {
	}

	static void recordEntry(List<SettingsSearchEntry> entries, SettingsScreen.Page page, String section, String label, String description) {
		if (entries == null || page == null) {
			return;
		}

		String cleanLabel = label != null ? label.trim() : "";
		String cleanDescription = description != null ? description.trim() : "";
		if (cleanLabel.isEmpty() && cleanDescription.isEmpty()) {
			return;
		}

		SettingsSearchAction action = page == SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST
			? SettingsSearchAction.OPEN_LABEL_STYLIST
			: cycleOptionsRedirect(page, cleanLabel) ? SettingsSearchAction.OPEN_PAGE : SettingsSearchAction.JUMP;
		String keywords = action == SettingsSearchAction.OPEN_LABEL_STYLIST
			? "label stylist labels composer composition style appearance text icon distance shape background outline shadow scale fade height preview preset"
			: "";
		keywords = (keywords + " " + SettingsSearchUtil.inferredKeywords(page.label, section, cleanLabel, cleanDescription)).trim();
		entries.add(new SettingsSearchEntry(page, section, cleanLabel, cleanDescription, entries.size(), action, keywords));
	}

	private static boolean cycleOptionsRedirect(SettingsScreen.Page page, String label) {
		return page == SettingsScreen.Page.KEYBINDS && label != null && label.equalsIgnoreCase("Cycle Options");
	}

	static void addSyntheticEntries(List<SettingsSearchEntry> entries) {
		recordSyntheticEntry(
			entries,
			SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST,
			"Waypoint Presets",
			"Open Waypoint Presets",
			"Opens preset management for label appearance presets, sharing, creating, editing, visibility, and reordering.",
			"label labels stylist composer composition global default style appearance preset editor menu text icon distance shape background outline shadow scale fade height preview color waypoint",
			SettingsSearchAction.OPEN_LABEL_STYLIST
		);
		recordSyntheticEntry(
			entries,
			SettingsScreen.Page.KEYBINDS,
			"Extras",
			"Toggle Sneak Options",
			"Opens Toggle Sneak settings: container persistence, better interactions, sneak sprinting, Sneak cancel behavior, HUD indicator, and the Toggle Sneak keybind.",
			"toggle sneak options menu configure config improvements advanced containers chests inventory interactions waterlog slab bucket sprinting keybind overrides cancel release crawling crawl indicator hotbar persistent hud",
			SettingsSearchAction.OPEN_TOGGLE_SNEAK_OPTIONS
		);
		recordSyntheticEntry(
			entries,
			SettingsScreen.Page.KEYBINDS,
			"Toggle Sneak Options",
			"Stay Sneaked in Containers",
			"Open Toggle Sneak options to keep Toggle Sneak active while inventory and container screens are open.",
			"toggle sneak stay sneaked containers container chest inventory gui screen persistent",
			SettingsSearchAction.OPEN_TOGGLE_SNEAK_OPTIONS
		);
		recordSyntheticEntry(
			entries,
			SettingsScreen.Page.KEYBINDS,
			"Toggle Sneak Options",
			"Better Sneak Interactions",
			"Open Toggle Sneak options to allow container clicks with items in hand and slab waterlogging while toggle-sneaking.",
			"toggle sneak better interactions container chest right click item hand offhand waterlog waterlogging slab bucket",
			SettingsSearchAction.OPEN_TOGGLE_SNEAK_OPTIONS
		);
		recordSyntheticEntry(
			entries,
			SettingsScreen.Page.KEYBINDS,
			"Toggle Sneak Options",
			"Better Sneak Sprinting",
			"Open Toggle Sneak options to keep sneak-sprinting active while Sprint is held or toggled after movement stops.",
			"toggle sneak better sprint sprinting sneak sprint movement stop keybind held toggled",
			SettingsSearchAction.OPEN_TOGGLE_SNEAK_OPTIONS
		);
		recordSyntheticEntry(
			entries,
			SettingsScreen.Page.KEYBINDS,
			"Toggle Sneak Options",
			"Sneak Keybind Overrides",
			"Open Toggle Sneak options to make the normal Sneak key cancel Toggle Sneak when released.",
			"toggle sneak normal key shift cancel release keybind overrides tap disable",
			SettingsSearchAction.OPEN_TOGGLE_SNEAK_OPTIONS
		);
		recordSyntheticEntry(
			entries,
			SettingsScreen.Page.KEYBINDS,
			"Toggle Sneak Options",
			"Toggle Sneak Indicator",
			"Open Toggle Sneak options to control the persistent indicator above the hotbar.",
			"toggle sneak indicator hud hotbar crawl crawling always persistent enabled message",
			SettingsSearchAction.OPEN_TOGGLE_SNEAK_OPTIONS
		);
		recordSyntheticEntry(
			entries,
			SettingsScreen.Page.KEYBINDS,
			"Toggle Sneak Options",
			"Toggle Sneak Keybind",
			"Open Toggle Sneak options to rebind the key used to toggle sneak on or off.",
			"toggle sneak key keybind bind rebind controls shortcut",
			SettingsSearchAction.OPEN_TOGGLE_SNEAK_OPTIONS
		);
		recordSyntheticEntry(
			entries,
			SettingsScreen.Page.IMPORT,
			"Waypoints",
			"Save or Send Waypoints",
			"Open Import / Export to export waypoint data to a file or clipboard so you can back it up or send it to someone.",
			"save saved saving send share export backup copy copied clipboard file download transfer give upload waypoint waypoints data",
			SettingsSearchAction.OPEN_IMPORT_EXPORT
		);
		recordSyntheticEntry(
			entries,
			SettingsScreen.Page.IMPORT,
			"Waypoints",
			"Receive or Load Waypoints",
			"Open Import / Export to import waypoint data from a file, clipboard, another world, or Xaero's Minimap.",
			"receive received load loaded open import restore bring copy paste clipboard file upload transfer move migrate world xaero waypoint waypoints data",
			SettingsSearchAction.OPEN_IMPORT_EXPORT
		);
		recordSyntheticEntry(
			entries,
			SettingsScreen.Page.IMPORT,
			"Settings",
			"Save or Share Settings",
			"Open Import / Export to save settings, defaults, pinned icons, and Waypoint Presets to a .wsettings file.",
			"save saved saving send share export backup copy file download transfer settings defaults pinned icons presets config configuration",
			SettingsSearchAction.OPEN_IMPORT_EXPORT
		);
		recordSyntheticEntry(
			entries,
			SettingsScreen.Page.IMPORT,
			"Settings",
			"Load or Restore Settings",
			"Open Import / Export to load settings, defaults, pinned icons, and Waypoint Presets from a .wsettings file.",
			"load loaded receive import restore open backup file upload settings defaults pinned icons presets config configuration",
			SettingsSearchAction.OPEN_IMPORT_EXPORT
		);
		recordSyntheticEntry(
			entries,
			SettingsScreen.Page.TEMPLATES,
			"Templates",
			"Open Templates",
			"Opens saved waypoint templates so you can apply, rename, edit, delete, and reorder them.",
			"templates template groups saved layouts apply use rename edit delete remove reorder drag organize",
			SettingsSearchAction.OPEN_PAGE
		);
		recordSyntheticEntry(
			entries,
			SettingsScreen.Page.TEMPLATES,
			"Templates",
			"Rename or Edit Templates",
			"Open Templates to rename a saved template or edit its group settings.",
			"template templates rename edit group settings saved layout change name",
			SettingsSearchAction.OPEN_PAGE
		);
		recordSyntheticEntry(
			entries,
			SettingsScreen.Page.TEMPLATES,
			"Templates",
			"Delete Templates",
			"Open Templates to remove saved waypoint templates.",
			"template templates delete remove erase saved layout group",
			SettingsSearchAction.OPEN_PAGE
		);
	}

	static void addLabelComposerEntries(BiConsumer<String, String> recorder) {
		if (recorder == null) {
			return;
		}
		recorder.accept("Add icon", "Restore the icon element to the composition.");
		recorder.accept("Add text", "Restore the text element to the composition.");
		recorder.accept("Add distance", "Restore the distance element to the composition.");
		recorder.accept("Add shape", "Show the shape element in the composition.");
		recorder.accept("Shape type", "Pick the shape primitive (square, circle, diamond, triangle).");
		recorder.accept("Uniform Scale", "Keep shape width and height scaling together.");
		recorder.accept("Scale X", "Change the selected shape width.");
		recorder.accept("Scale Y", "Change the selected shape height.");
		recorder.accept("Colored Fill", "Use the waypoint color for this element's fill.");
		recorder.accept("Colored Outline", "Use the waypoint color for this element's outline.");
		recorder.accept("Outline", "Toggle, color, and width of the shape outline.");
		recorder.accept("Rotate", "Rotate the shape 90Â° clockwise.");
		recorder.accept("Preview Color", "Sets the editor preview color for colored fills and outlines.");
		recorder.accept("Label height", "How high above the waypoint the label appears.");
		recorder.accept("Fade Range (Blocks)", "Fade labels when close.");
		recorder.accept("Always Center X", "Keep elements centered on the X axis while editing.");
		recorder.accept("Center When Done", "Center the full composition when closing the stylist.");
		recorder.accept("Scale", "Scales the selected element.");
		recorder.accept("Hide when near", "Hide the selected layer within 20 blocks.");
		recorder.accept("Show only when facing", "Only show the selected layer while facing the waypoint.");
		recorder.accept("Background", "Show or hide the selected element background.");
		recorder.accept("BG Opacity", "Background opacity for the selected element.");
		recorder.accept("Padding", "Background padding for the selected element.");
		recorder.accept("Text Shadow", "Enable a shadow for the selected element.");
		recorder.accept("Icon source", "Switch between initial and block icon.");
		recorder.accept("Block icon", "Pick the block or item icon used by the icon layer.");
		recorder.accept("Custom icon", "Pick a custom image file used by the icon layer.");
		recorder.accept("Capitalize", "Capitalize the first-letter initial.");
		recorder.accept("Square BG", "Use a square background for the initial icon.");
		recorder.accept("Shorten Distance", "Show long distances in a compact format.");
		recorder.accept("Default Text", "Text shown by the global text layer.");
		recorder.accept("Waypoint Name", "Edit this waypoint's label text.");
		recorder.accept("Max limit", "Maximum number of special waypoints to keep.");
		recorder.accept("Delete on arrival", "Delete special waypoints after reaching them.");
	}

	static int score(SettingsSearchEntry entry, String normalizedQuery, String[] tokens) {
		if (entry == null) {
			return Integer.MIN_VALUE;
		}

		return SettingsSearchUtil.score(
			entry.label(),
			entry.description(),
			entry.section(),
			entry.page() != null ? entry.page().label : "",
			entry.keywords(),
			entry.action() == SettingsSearchAction.JUMP,
			entry.ordinal(),
			normalizedQuery,
			tokens
		);
	}

	static boolean isActive(String query) {
		return !SettingsSearchUtil.normalizeQuery(query).isEmpty();
	}

	static String settingKey(SettingsScreen.Page page, String section, String label) {
		return SettingsSearchUtil.settingKey(page != null ? page.label : "", section, label);
	}

	static boolean matchesRow(
		boolean searchFilterMode,
		String query,
		Collection<String> activeSearchResultKeys,
		SettingsScreen.Page searchBuildPage,
		String currentSectionHeader,
		String label,
		String description
	) {
		if (!searchFilterMode || !isActive(query)) {
			return true;
		}
		if (activeSearchResultKeys != null && !activeSearchResultKeys.isEmpty()) {
			return activeSearchResultKeys.contains(settingKey(searchBuildPage, currentSectionHeader, label));
		}
		SettingsSearchEntry entry = new SettingsSearchEntry(searchBuildPage, currentSectionHeader, label, description, 0);
		String normalizedQuery = SettingsSearchUtil.normalizeText(query);
		return normalizedQuery.isEmpty() || score(entry, normalizedQuery, normalizedQuery.split("\\s+")) > Integer.MIN_VALUE;
	}

	static String metaLine(boolean searchFilterMode, SettingsScreen.Page page, String currentSectionHeader) {
		if (!searchFilterMode || page == null) {
			return null;
		}
		String pageLabel = metaPageLabel(page);
		String section = currentSectionHeader;
		return section != null && !section.isBlank() && !section.equalsIgnoreCase(page.label) && !section.equalsIgnoreCase(pageLabel)
			? pageLabel + " / " + section
			: pageLabel;
	}

	private static String metaPageLabel(SettingsScreen.Page page) {
		if (page == null) {
			return "";
		}
		if (page == SettingsScreen.Page.HOPLITE) {
			return "Hoplite";
		}
		SettingsScreen.Page sidebarPage = SettingsNavigationModel.sidebarOf(page);
		String groupLabel = SettingsNavigationModel.sidebarLabelFor(sidebarPage);
		String pageLabel = page.label;
		if (page == SettingsScreen.Page.KEYBINDS || page == SettingsScreen.Page.IMPORT || groupLabel.equalsIgnoreCase(pageLabel)) {
			return groupLabel;
		}
		return groupLabel + " / " + pageLabel;
	}

	static int metaLineHeight(Font font, String meta, int width) {
		if (meta == null || meta.isBlank() || font == null) {
			return 0;
		}
		int w = Math.max(1, width);
		int lineH = 9;
		int lineGap = 1;
		List<FormattedCharSequence> metaLines = font.split(Component.literal(meta), w);
		int metaCount = Math.max(1, metaLines.size());
		return metaCount * lineH + Math.max(0, metaCount - 1) * lineGap + 3;
	}

	static int titleOffset(Font font, String meta, int width) {
		return 2 + metaLineHeight(font, meta, width);
	}

	static int resultExtraGap(boolean searchFilterMode) {
		return searchFilterMode ? 12 : 0;
	}

	static SettingsSearchJumpTarget jumpTarget(
		SettingsScreen.Page page,
		String section,
		String label,
		int x,
		int y,
		int width,
		Font font,
		int rowH
	) {
		return new SettingsSearchJumpTarget(page, section, label, x, y, Math.max(18, width), font != null ? 9 + 4 : rowH);
	}

	static SettingsSearchJumpTarget jumpTargetAt(
		List<SettingsSearchJumpTarget> targets,
		int mouseX,
		int mouseY,
		int contentScroll,
		int contentTop,
		int contentBottom
	) {
		if (targets == null || targets.isEmpty()) {
			return null;
		}
		for (SettingsSearchJumpTarget target : targets) {
			int yy = target.y() - contentScroll;
			if (yy + target.h() >= contentTop
				&& yy <= contentBottom
				&& mouseX >= target.x()
				&& mouseX <= target.x() + target.w()
				&& mouseY >= yy
				&& mouseY <= yy + target.h()) {
				return target;
			}
		}

		return null;
	}

	static SettingsSearchJumpTarget jumpTargetForRow(List<SettingsSearchJumpTarget> targets, SettingsScreen.Page page, RowText row) {
		if (targets == null || targets.isEmpty() || row == null) {
			return null;
		}
		for (SettingsSearchJumpTarget target : targets) {
			if (target.page() == page
				&& target.x() == row.x
				&& target.label().equals(row.label)
				&& target.y() >= row.y
				&& target.y() <= row.y + Math.max(1, row.boxHeight)) {
				return target;
			}
		}

		return null;
	}

	static boolean matchesJumpHighlight(
		long jumpHighlightUntilMs,
		SettingsScreen.Page page,
		String currentSectionHeader,
		String label,
		SettingsScreen.Page jumpHighlightPage,
		String jumpHighlightSection,
		String jumpHighlightLabel
	) {
		return jumpHighlightUntilMs > 0L && System.currentTimeMillis() <= jumpHighlightUntilMs
			&& page == jumpHighlightPage
			&& settingKey(page, currentSectionHeader, label).equals(settingKey(jumpHighlightPage, jumpHighlightSection, jumpHighlightLabel));
	}

	static List<SettingsSearchResult> results(List<SettingsSearchEntry> entries, String query) {
		return results(entries, query, SettingsSearchScope.ALL);
	}

	static List<SettingsSearchResult> results(List<SettingsSearchEntry> entries, String query, SettingsSearchScope scope) {
		String normalizedQuery = SettingsSearchUtil.normalizeText(query);
		if (normalizedQuery.isEmpty()) {
			return List.of();
		}

		String[] tokens = normalizedQuery.split("\\s+");
		List<SettingsSearchResult> results = new ArrayList<>();
		for (SettingsSearchEntry entry : entries) {
			if (scope != null && !scope.includes(entry)) {
				continue;
			}
			int score = score(entry, normalizedQuery, tokens);
			if (score > Integer.MIN_VALUE) {
				results.add(new SettingsSearchResult(entry, score));
			}
		}

		results.sort(
			Comparator.comparingInt(SettingsSearchResult::score)
				.reversed()
				.thenComparing(r -> r.entry().label(), String.CASE_INSENSITIVE_ORDER)
				.thenComparingInt(r -> r.entry().ordinal())
		);
		return List.copyOf(results);
	}

	static SearchResultPlan resultPlan(List<SettingsSearchResult> results, String normalizedQuery) {
		int directLimit = normalizedQuery.length() <= 1 ? 5 : 8;
		int actionLimit = normalizedQuery.length() <= 1 ? 2 : 4;
		int actionCount = 0;
		int directCount = 0;
		List<SettingsSearchResult> actionResults = new ArrayList<>();
		LinkedHashSet<String> actionKeys = new LinkedHashSet<>();
		LinkedHashSet<SettingsScreen.Page> pages = new LinkedHashSet<>();
		LinkedHashSet<String> activeKeys = new LinkedHashSet<>();

		for (SettingsSearchResult result : results) {
			SettingsSearchEntry entry = result.entry();
			if (entry.action() != SettingsSearchAction.JUMP) {
				String actionKey = actionResultKey(entry);
				if (actionCount < actionLimit && actionKeys.add(actionKey)) {
					actionResults.add(canonicalActionResult(result));
					actionCount++;
				}
			} else if (directCount < directLimit) {
				activeKeys.add(settingKey(entry.page(), entry.section(), entry.label()));
				if (entry.page() != null) {
					pages.add(entry.page());
				}
				directCount++;
			}
		}

		return new SearchResultPlan(List.copyOf(actionResults), pages, activeKeys);
	}

	private static String actionResultKey(SettingsSearchEntry entry) {
		if (entry == null) {
			return "";
		}
		SettingsScreen.Page page = entry.action() == SettingsSearchAction.OPEN_LABEL_STYLIST
			? SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST
			: entry.page();
		return entry.action() + ":" + (page != null ? page.name() : "");
	}

	private static SettingsSearchResult canonicalActionResult(SettingsSearchResult result) {
		SettingsSearchEntry entry = result != null ? result.entry() : null;
		if (entry == null) {
			return result;
		}
		SettingsSearchEntry canonical = switch (entry.action()) {
			case OPEN_LABEL_STYLIST -> new SettingsSearchEntry(
				SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST,
				"Waypoint Presets",
				"Open Waypoint Presets",
				"Opens the Waypoint Presets editor for label colors, outlines, fills, text, icons, shape, scale, and visibility.",
				entry.ordinal(),
				SettingsSearchAction.OPEN_LABEL_STYLIST,
				entry.keywords()
			);
			case OPEN_IMPORT_EXPORT -> new SettingsSearchEntry(
				SettingsScreen.Page.IMPORT,
				"Data",
				"Open Import / Export",
				"Opens import, export, backup, restore, and sharing tools for waypoints and settings.",
				entry.ordinal(),
				SettingsSearchAction.OPEN_IMPORT_EXPORT,
				entry.keywords()
			);
			case OPEN_PAGE -> new SettingsSearchEntry(
				entry.page(),
				entry.section(),
				canonicalOpenPageLabel(entry),
				canonicalOpenPageDescription(entry),
				entry.ordinal(),
				entry.action(),
				entry.keywords()
			);
			default -> entry;
		};
		return new SettingsSearchResult(canonical, result.score());
	}

	private static String canonicalOpenPageLabel(SettingsSearchEntry entry) {
		if (entry != null && cycleOptionsRedirect(entry.page(), entry.label())) {
			return "Open Controls";
		}
		return entry != null && entry.page() != null ? "Open " + entry.page().label : (entry != null ? entry.label() : "");
	}

	private static String canonicalOpenPageDescription(SettingsSearchEntry entry) {
		if (entry != null && cycleOptionsRedirect(entry.page(), entry.label())) {
			return "Open Controls / Hide Waypoints to edit cycle visibility options.";
		}
		return entry != null ? entry.description() : "";
	}

	record SearchResultPlan(
		List<SettingsSearchResult> actionResults,
		LinkedHashSet<SettingsScreen.Page> pages,
		LinkedHashSet<String> activeKeys
	) {
		int visibleCount() {
			return actionResults.size() + activeKeys.size();
		}
	}

	private static void recordSyntheticEntry(
		List<SettingsSearchEntry> entries,
		SettingsScreen.Page page,
		String section,
		String label,
		String description,
		String keywords,
		SettingsSearchAction action
	) {
		if (entries != null && page != null && label != null && !label.isBlank()) {
			entries.add(new SettingsSearchEntry(page, section, label, description, entries.size(), action, keywords));
		}
	}
}







