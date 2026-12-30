package com.wwaypoints.client.screen;

import com.wwaypoints.client.WaypointTemplates;

/** Saves a typed template name. The saved name differs from the typed one when that name was taken. */
record TemplateRename(String savedName, String notice) {
	/** Returns null when nothing was renamed, so the current selection stays. */
	static TemplateRename save(String oldName, String typedName) {
		String typed = typedName != null ? typedName.trim() : "";
		String saved = typed.isEmpty() ? null : WaypointTemplates.renameTemplate(oldName, typed);
		if (saved == null) return null;
		return new TemplateRename(saved, saved.equals(typed) ? null : "Renamed to " + saved);
	}
}
