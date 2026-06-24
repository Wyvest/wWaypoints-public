package com.wwaypoints.client.screen;

import com.wwaypoints.client.label.preset.LabelPreset;

final class DefaultLabelPresetChoice {
	final LabelPreset preset;
	final boolean hiddenLabel;

	DefaultLabelPresetChoice(LabelPreset preset, boolean hiddenLabel) {
		this.preset = preset;
		this.hiddenLabel = hiddenLabel;
	}

	String id() {
		return this.hiddenLabel ? "__hidden_label__" : (this.preset != null ? this.preset.id : "");
	}
}
