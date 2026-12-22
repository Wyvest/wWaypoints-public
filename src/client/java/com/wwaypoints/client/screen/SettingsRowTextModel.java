package com.wwaypoints.client.screen;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

final class SettingsRowTextModel {
	private SettingsRowTextModel() {
	}

	static int add(
		List<RowText> rows,
		Font font,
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

		recordSearchEntry.accept(label, description);
		int width = Math.max(0, w);
		Component descForHeight = descriptionComponent != null ? descriptionComponent : (description != null ? Component.literal(description) : null);
		int extra = SettingsRowTextRenderer.extraHeight(font, descForHeight, width, rowH);
		rows.add(new RowText(y, label, description, labelComponent, descriptionComponent, rowH + extra, x, width, labelColor, descColor, action, enabledSupplier));
		return extra;
	}
}







