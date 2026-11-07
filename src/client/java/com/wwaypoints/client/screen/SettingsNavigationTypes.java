package com.wwaypoints.client.screen;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.resources.Identifier;

@Environment(EnvType.CLIENT)
final class SettingsSidebarEntry {
	final SettingsScreen.Page page;
	final SettingsExtensions.Entry extension;
	final int indentLevel;
	String group = "";
	int subTab;
	String title;

	SettingsSidebarEntry(SettingsScreen.Page page, int indentLevel) {
		this.page = page;
		this.extension = null;
		this.indentLevel = indentLevel;
	}

	SettingsSidebarEntry(SettingsExtensions.Entry extension, int indentLevel) {
		this.page = null;
		this.extension = extension;
		this.indentLevel = indentLevel;
	}
}

@Environment(EnvType.CLIENT)
final class SettingsSidebarRow {
	final SettingsScreen.Page page;
	final SettingsExtensions.Entry extension;
	final int x;
	int y;
	final int w;
	final int h;
	final int indentLevel;
	String group = "";
	int subTab;
	String title;

	SettingsSidebarRow(SettingsScreen.Page page, int x, int y, int w, int h, int indentLevel) {
		this.page = page;
		this.extension = null;
		this.x = x;
		this.y = y;
		this.w = w;
		this.h = h;
		this.indentLevel = indentLevel;
	}

	SettingsSidebarRow(SettingsExtensions.Entry extension, int x, int y, int w, int h, int indentLevel) {
		this.page = null;
		this.extension = extension;
		this.x = x;
		this.y = y;
		this.w = w;
		this.h = h;
		this.indentLevel = indentLevel;
	}

	String label() {
		if (title != null) return title;
		return extension != null ? extension.label() : SettingsNavigationModel.sidebarLabelFor(page);
	}

	Identifier icon() {
		return extension != null ? extension.icon() : SettingsNavigationModel.sidebarIconFor(page, subTab);
	}
}

@Environment(EnvType.CLIENT)
final class SettingsTabDef {
	private final String label;
	private final SettingsScreen.Page target;
	private final int subTab;

	SettingsTabDef(String label, SettingsScreen.Page target) {
		this(label, target, 0);
	}

	SettingsTabDef(String label, SettingsScreen.Page target, int subTab) {
		this.label = label;
		this.target = target;
		this.subTab = subTab;
	}

	String label() {
		return label;
	}

	SettingsScreen.Page target() {
		return target;
	}

	int subTab() {
		return subTab;
	}
}

@Environment(EnvType.CLIENT)
final class SettingsTabStripRow {
	final String label;
	final SettingsScreen.Page target;
	final int subTab;
	final int x;
	int y;
	final int w;
	final int h;

	SettingsTabStripRow(String label, SettingsScreen.Page target, int subTab, int x, int y, int w, int h) {
		this.label = label;
		this.target = target;
		this.subTab = subTab;
		this.x = x;
		this.y = y;
		this.w = w;
		this.h = h;
	}
}
