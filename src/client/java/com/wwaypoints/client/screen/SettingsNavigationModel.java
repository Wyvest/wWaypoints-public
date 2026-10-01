package com.wwaypoints.client.screen;

import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;

final class SettingsNavigationModel {
	private static final Identifier NAV_GENERAL_ICON = com.wwaypoints.client.compat.CompatId.of("wwaypoints", "textures/gui/icons/nav_general.png");
	private static final Identifier NAV_WAYPOINTS_ICON = com.wwaypoints.client.compat.CompatId.of("wwaypoints", "textures/gui/icons/nav_waypoints.png");
	private static final Identifier NAV_CONTROLS_ICON = com.wwaypoints.client.compat.CompatId.of("wwaypoints", "textures/gui/icons/nav_controls.png");
	private static final Identifier NAV_INTEGRATIONS_ICON = com.wwaypoints.client.compat.CompatId.of("wwaypoints", "textures/gui/icons/nav_integrations.png");
	private static final Identifier NAV_DATA_ICON = com.wwaypoints.client.compat.CompatId.of("wwaypoints", "textures/gui/icons/nav_data.png");
	private static final Identifier NAV_SHARING_ICON = com.wwaypoints.client.compat.CompatId.of("wwaypoints", "textures/gui/icons/share.png");

	private SettingsNavigationModel() {
	}

	static List<SettingsSidebarEntry> sidebarEntries() {
		return sidebarEntries(false);
	}

	static List<SettingsSidebarEntry> sidebarEntries(boolean developerMenu) {
		List<SettingsSidebarEntry> entries = new ArrayList<>(List.of(
			new SettingsSidebarEntry(SettingsScreen.Page.GENERAL, 0),
			new SettingsSidebarEntry(SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST, 0),
			new SettingsSidebarEntry(SettingsScreen.Page.KEYBINDS, 0),
			new SettingsSidebarEntry(SettingsScreen.Page.HOPLITE, 0)
		));
		for (SettingsExtensions.Entry extension : SettingsExtensions.entries()) {
			entries.add(new SettingsSidebarEntry(extension, 0));
		}
		entries.add(new SettingsSidebarEntry(SettingsScreen.Page.IMPORT, 0));
		if (developerMenu && com.wwaypoints.client.dev.DeveloperPreviewState.enabled()) {
			entries.add(new SettingsSidebarEntry(SettingsScreen.Page.DEV, 0));
		}
		return entries;
	}

	static void buildSidebarRows(
		List<SettingsSidebarRow> rows,
		int panelTop,
		int sidebarLeft,
		int sidebarWidth,
		int headerHeight,
		int headerGap,
		float uiScale,
		boolean developerMenu
	) {
		int sidebarTop = panelTop + 2;
		int sidebarRowH = 18;
		int sidebarPad = 8;
		int sidebarY = sidebarTop + sidebarPad + headerHeight + headerGap;
		int y = sidebarY;
		int indentStep = Math.max(10, Math.round(12.0F * uiScale));

		for (SettingsSidebarEntry entry : sidebarEntries(developerMenu)) {
			SettingsScreen.Page captured = entry.page;
			int indent = entry.indentLevel * indentStep;
			int x = sidebarLeft + indent;
			int width = Math.max(1, sidebarWidth - indent);
			if (entry.extension != null) {
				rows.add(new SettingsSidebarRow(entry.extension, x, y, width, sidebarRowH, entry.indentLevel));
			} else {
				rows.add(new SettingsSidebarRow(captured, x, y, width, sidebarRowH, entry.indentLevel));
			}
			y += sidebarRowH + 2;
		}
	}

	static int layoutTabStrips(
		List<SettingsTabStripRow> primaryRows,
		List<SettingsTabStripRow> secondaryRows,
		SettingsScreen.Page page,
		boolean searchActive,
		int contentTop,
		int panelLeft,
		int panelRight
	) {
		primaryRows.clear();
		secondaryRows.clear();
		if (searchActive) {
			return contentTop;
		}

		SettingsScreen.Page sidebarPage = sidebarOf(page);
		List<SettingsTabDef> primary = tabsFor(sidebarPage);
		List<SettingsTabDef> secondary = secondaryTabsFor(page);
		int baseY = contentTop;
		int stripLeft = panelLeft + 10;
		int stripRight = panelRight - 10;
		int stripW = Math.max(40, stripRight - stripLeft);
		if (!primary.isEmpty()) {
			int tabW = Math.max(40, stripW / primary.size());
			int x = stripLeft;

			for (int i = 0; i < primary.size(); i++) {
				SettingsTabDef tab = primary.get(i);
				int width = i == primary.size() - 1 ? stripRight - x : tabW;
				primaryRows.add(new SettingsTabStripRow(tab.label(), tab.target(), tab.subTab(), x, baseY, width, 20));
				x += width;
			}

			contentTop += 24;
		}

		if (!secondary.isEmpty()) {
			int secondaryY = contentTop;
			int tabW = Math.max(40, stripW / secondary.size());
			int x = stripLeft;

			for (int i = 0; i < secondary.size(); i++) {
				SettingsTabDef tab = secondary.get(i);
				int width = i == secondary.size() - 1 ? stripRight - x : tabW;
				secondaryRows.add(new SettingsTabStripRow(tab.label(), tab.target(), tab.subTab(), x, secondaryY, width, 18));
				x += width;
			}

			contentTop += 22;
		}

		if (!primary.isEmpty() || !secondary.isEmpty()) {
			contentTop += 4;
		}
		return contentTop;
	}

	static int sidebarIndexAt(List<SettingsSidebarRow> rows, double mouseX, double mouseY) {
		for (int i = 0; i < rows.size(); i++) {
			SettingsSidebarRow row = rows.get(i);
			if (SettingsComposerPanelGeometry.contains(row.x, row.y, row.w, row.h, mouseX, mouseY)) {
				return i;
			}
		}

		return -1;
	}

	static int tabStripIndexAt(List<SettingsTabStripRow> rows, double mouseX, double mouseY) {
		for (int i = 0; i < rows.size(); i++) {
			SettingsTabStripRow row = rows.get(i);
			if (SettingsComposerPanelGeometry.contains(row.x, row.y, row.w, row.h, mouseX, mouseY)) {
				return i;
			}
		}

		return -1;
	}

	static String stripSignature(List<SettingsTabStripRow> rows) {
		StringBuilder sb = new StringBuilder();

		for (SettingsTabStripRow row : rows) {
			sb.append(row.label).append('|');
		}

		return sb.toString();
	}

	static boolean isTabActive(SettingsScreen.Page page, int importSubTab, SettingsTabStripRow row, boolean primary) {
		if (!primary) {
			return page == row.target;
		} else if (sidebarOf(page) == SettingsScreen.Page.IMPORT && row.target == SettingsScreen.Page.IMPORT) {
			return importSubTab == row.subTab;
		} else {
			if (row.target == SettingsScreen.Page.DEFAULTS_SINGLE) {
				SettingsScreen.Page sidebarPage = sidebarOf(page);
				if (sidebarPage == SettingsScreen.Page.WAYPOINTS) {
					return page == SettingsScreen.Page.DEFAULTS
						|| page == SettingsScreen.Page.DEFAULTS_SINGLE
						|| page == SettingsScreen.Page.DEFAULTS_CLUMP
						|| page == SettingsScreen.Page.DEFAULTS_GROUP;
				}
			}

			return page == row.target;
		}
	}

	static String sidebarLabelFor(SettingsScreen.Page page) {
		if (page == null) {
			return "";
		}
		return switch (page) {
			case GENERAL -> "General";
			case KEYBINDS -> "Controls";
			case SHARING -> "Sharing";
			case WAYPOINTS_LABEL_STYLIST -> "Waypoint Presets";
			case WAYPOINTS -> "Defaults";
			default -> page.label;
			case HOPLITE -> "Integrations";
			case IMPORT -> "Data";
		};
	}

	static Identifier sidebarIconFor(SettingsScreen.Page page) {
		if (page == null) {
			return null;
		}
		return switch (page) {
			case GENERAL -> NAV_GENERAL_ICON;
			case KEYBINDS, DEV -> NAV_CONTROLS_ICON;
			case SHARING -> NAV_SHARING_ICON;
			case WAYPOINTS_LABEL_STYLIST -> NAV_WAYPOINTS_ICON;
			case WAYPOINTS -> NAV_WAYPOINTS_ICON;
			case HOPLITE -> NAV_INTEGRATIONS_ICON;
			case IMPORT -> NAV_DATA_ICON;
			default -> null;
		};
	}

	static Identifier sidebarIconForSearchMeta(String meta) {
		if (meta == null || meta.isBlank()) {
			return null;
		}
		String root = meta;
		int slash = root.indexOf('/');
		if (slash >= 0) {
			root = root.substring(0, slash);
		}
		root = root.trim();
		return switch (root) {
			case "General" -> NAV_GENERAL_ICON;
			case "Waypoint Presets", "Defaults" -> NAV_WAYPOINTS_ICON;
			case "Controls", "Keybinds" -> NAV_CONTROLS_ICON;
			case "Sharing" -> NAV_SHARING_ICON;
			case "Integrations" -> NAV_INTEGRATIONS_ICON;
			case "Data" -> NAV_DATA_ICON;
			default -> null;
		};
	}

	static SettingsScreen.Page sidebarOf(SettingsScreen.Page page) {
		return switch (page) {
			case SHARING -> SettingsScreen.Page.GENERAL;
			case WAYPOINTS_LABEL_STYLIST -> SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST;
			case WAYPOINTS, DEFAULTS, DEFAULTS_SINGLE, DEFAULTS_CLUMP, DEFAULTS_GROUP, QUICK_SETTINGS -> SettingsScreen.Page.WAYPOINTS;
			case HOPLITE, HOPLITE_EXTRAS, TEMPLATES -> SettingsScreen.Page.HOPLITE;
			default -> page;
		};
	}

	static List<SettingsTabDef> tabsFor(SettingsScreen.Page sidebarPage) {
		return switch (sidebarPage) {
			case HOPLITE -> List.of(
				new SettingsTabDef("Hoplite", SettingsScreen.Page.HOPLITE),
				new SettingsTabDef("Templates", SettingsScreen.Page.TEMPLATES),
				new SettingsTabDef("Extras", SettingsScreen.Page.HOPLITE_EXTRAS)
			);
			case IMPORT -> List.of(
				new SettingsTabDef("Waypoints", SettingsScreen.Page.IMPORT, 0), new SettingsTabDef("Settings", SettingsScreen.Page.IMPORT, 1),
				new SettingsTabDef("Cloud", SettingsScreen.Page.IMPORT, 2)
			);
			default -> List.of();
		};
	}

	static List<SettingsTabDef> secondaryTabsFor(SettingsScreen.Page page) {
		return List.of();
	}
}







