package com.wwaypoints.client.screen;

import net.minecraft.client.gui.components.EditBox;

/** An unfinished preset rename, handed over when Settings rebuilds its embedded preset list. */
record PresetRename(String presetId, InlineRenameDraft draft, double scroll) {
	/** Returns null when no preset is being renamed. The field is null while its row is out of view. */
	static PresetRename open(String presetId, InlineRenameDraft draft, EditBox field, double scroll) {
		if (presetId == null) return null;
		if (field != null) draft.capture(field);
		return new PresetRename(presetId, draft, scroll);
	}
}
