package com.wwaypoints.client.screen;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import net.minecraft.client.gui.Font;

final class SettingsRowTextModel {
	private SettingsRowTextModel() {
	}

	static int add(
		List<RowText> rows,
		Font font,
		boolean searchFilterMode,
		boolean searchRowTextAllowed,
		Supplier<String> currentSearchMetaLine,
		BiConsumer<String, String> recordSearchEntry,
		int y,
		String label,
		String description,
		int x,
		int w,
		int labelColor,
		int descColor,
		int rowH,
		Runnable action
	) {
		if (label == null) {
			label = "";
		}

		if (description != null && description.isBlank()) {
			description = null;
		}

		if (searchFilterMode && !searchRowTextAllowed) {
			return 0;
		} else {
			recordSearchEntry.accept(label, description);
			int width = Math.max(0, w);
			String meta = currentSearchMetaLine.get();
			int extra = SettingsRowTextRenderer.extraHeight(font, meta, description, width, rowH);
			rows.add(new RowText(y, label, description, meta, rowH + extra, x, width, labelColor, descColor, action));
			return extra;
		}
	}
}







