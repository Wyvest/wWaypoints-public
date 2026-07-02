package com.wwaypoints.client.screen;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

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
		return add(rows, font, searchFilterMode, searchRowTextAllowed, currentSearchMetaLine, recordSearchEntry, y, label, description, x, w, labelColor, descColor, rowH, action, null);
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
		Runnable action,
		BooleanSupplier enabledSupplier
	) {
		return addStyled(
			rows,
			font,
			searchFilterMode,
			searchRowTextAllowed,
			currentSearchMetaLine,
			recordSearchEntry,
			y,
			label,
			description,
			null,
			null,
			x,
			w,
			labelColor,
			descColor,
			rowH,
			action,
			enabledSupplier
		);
	}

	static int addStyled(
		List<RowText> rows,
		Font font,
		boolean searchFilterMode,
		boolean searchRowTextAllowed,
		Supplier<String> currentSearchMetaLine,
		BiConsumer<String, String> recordSearchEntry,
		int y,
		String label,
		String description,
		Component labelComponent,
		Component descriptionComponent,
		int x,
		int w,
		int labelColor,
		int descColor,
		int rowH,
		Runnable action
	) {
		return addStyled(
			rows,
			font,
			searchFilterMode,
			searchRowTextAllowed,
			currentSearchMetaLine,
			recordSearchEntry,
			y,
			label,
			description,
			labelComponent,
			descriptionComponent,
			x,
			w,
			labelColor,
			descColor,
			rowH,
			action,
			null
		);
	}

	static int addStyled(
		List<RowText> rows,
		Font font,
		boolean searchFilterMode,
		boolean searchRowTextAllowed,
		Supplier<String> currentSearchMetaLine,
		BiConsumer<String, String> recordSearchEntry,
		int y,
		String label,
		String description,
		Component labelComponent,
		Component descriptionComponent,
		int x,
		int w,
		int labelColor,
		int descColor,
		int rowH,
		Runnable action,
		BooleanSupplier enabledSupplier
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
			Component descForHeight = descriptionComponent != null ? descriptionComponent : (description != null ? Component.literal(description) : null);
			int extra = SettingsRowTextRenderer.extraHeight(font, meta, descForHeight, width, rowH);
			if (searchFilterMode) {
				int minHeight = meta != null && !meta.isBlank() ? 48 : 34;
				extra = Math.max(extra, Math.max(0, minHeight - rowH));
				extra += SettingsRowTextRenderer.searchCardVerticalPadding();
			}
			rows.add(new RowText(y, label, description, labelComponent, descriptionComponent, meta, rowH + extra, x, width, labelColor, descColor, action, enabledSupplier));
			return extra;
		}
	}
}







