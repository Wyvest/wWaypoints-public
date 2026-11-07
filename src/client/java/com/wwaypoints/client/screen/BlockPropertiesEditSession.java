package com.wwaypoints.client.screen;

import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;

/** Keep dragging live in memory and persist once the pointer gesture finishes. */
final class BlockPropertiesEditSession {
	private boolean dragging;
	private boolean dirty;
	private final Runnable persist;

	BlockPropertiesEditSession() { this(LabelPresetStore::save); }
	BlockPropertiesEditSession(Runnable persist) { this.persist = persist; }
	void begin() { dragging = true; }
	void save(LabelPreset preset) {
		if (preset == null) return;
		preset.lastModifiedMs = System.currentTimeMillis();
		dirty = true;
		if (!dragging) flush();
	}
	void finish() { dragging = false; flush(); }
	private void flush() {
		if (!dirty) return;
		persist.run();
		dirty = false;
	}
}
