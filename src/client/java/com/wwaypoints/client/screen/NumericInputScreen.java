package com.wwaypoints.client.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.Objects;
import java.util.function.Function;
import java.util.function.Predicate;

public final class NumericInputScreen extends ScaledModalScreen {
	private final Component prompt;
	private final String initialValue;
	private final String defaultValue;
	private final boolean allowBlank;
	private final Predicate<String> filter;
	private final Function<String, String> liveValidate; // returns error message (null/blank = ok)
	private final Function<String, String> onApply; // returns error message (null/blank = success)

	private EditBox field;
	private UiButton okButton;
	private String error;

	public NumericInputScreen(
		Screen parent,
		Component title,
		Component prompt,
		String initialValue,
		Predicate<String> filter,
		Function<String, String> onApply
	) {
		this(parent, title, prompt, initialValue, initialValue, false, filter, null, onApply);
	}

	public NumericInputScreen(
		Screen parent,
		Component title,
		Component prompt,
		String initialValue,
		String defaultValue,
		boolean allowBlank,
		Predicate<String> filter,
		Function<String, String> liveValidate,
		Function<String, String> onApply
	) {
		super(parent, title != null ? title : Component.literal("Set Value"), 360, 152, 140);
		this.prompt = prompt != null ? prompt : Component.literal("Value");
		this.initialValue = initialValue != null ? initialValue : "";
		this.defaultValue = defaultValue != null ? defaultValue : "";
		this.allowBlank = allowBlank;
		this.filter = filter;
		this.liveValidate = liveValidate;
		this.onApply = Objects.requireNonNullElseGet(onApply, () -> s -> null);
	}

	public NumericInputScreen(
		Screen parent,
		Component title,
		Component prompt,
		String initialValue,
		String defaultValue,
		Predicate<String> filter,
		Function<String, String> onApply
	) {
		this(parent, title, prompt, initialValue, defaultValue, false, filter, null, onApply);
	}

	public NumericInputScreen(
		Screen parent,
		Component title,
		Component prompt,
		String initialValue,
		String defaultValue,
		boolean allowBlank,
		Predicate<String> filter,
		Function<String, String> onApply
	) {
		this(parent, title, prompt, initialValue, defaultValue, allowBlank, filter, null, onApply);
	}

	@Override
	protected void initModal() {
		int fieldH = buttonHeight;

		field = new EditBox(this.font, panelX + padding, panelY + 56, panelWidth - padding * 2, fieldH, Component.literal("Value"));
		field.setValue(initialValue);
		field.setFocused(true);
		field.setCursorPosition(field.getValue().length());
		if (filter != null) {
			field.setFilter(filter::test);
		}
		field.setResponder(s -> validateAndUpdate());
		addRenderableWidget(field);
		setFocused(field);

		int bw = 74;
		int gap = 6;
		int groupW = bw * 3 + gap * 2;
		int groupX = panelX + panelWidth - padding - groupW;
		int by = panelY + panelHeight - padding - buttonHeight;

		okButton = new UiButton(groupX, by, bw, buttonHeight, Component.literal("OK"), this::apply, true, UiButton.Style.PRIMARY);
		addRenderableWidget(okButton);

		UiButton reset = new UiButton(groupX + bw + gap, by, bw, buttonHeight, Component.literal("Reset"), this::resetToDefault);
		addRenderableWidget(reset);

		UiButton cancel = new UiButton(groupX + (bw + gap) * 2, by, bw, buttonHeight, Component.literal("Cancel"), this::closeToParent);
		addRenderableWidget(cancel);

		validateAndUpdate();
	}

	private void validateAndUpdate() {
		String raw = field != null ? field.getValue() : "";
		String s = raw != null ? raw.trim() : "";
		String err = null;
		if (s.isEmpty() && !allowBlank) {
			err = "Enter a value.";
		} else if (liveValidate != null) {
			err = liveValidate.apply(s);
		}
		if (err != null && err.isBlank()) {
			err = null;
		}
		error = err;
		if (okButton != null) {
			okButton.active = (error == null);
		}
	}

	private void apply() {
		validateAndUpdate();
		if (error != null && !error.isBlank()) {
			return;
		}
		String raw = field != null ? field.getValue() : "";
		String s = raw != null ? raw.trim() : "";
		String err = onApply != null ? onApply.apply(s) : null;
		if (err == null || err.isBlank()) {
			closeToParent();
			return;
		}
		error = err;
		if (okButton != null) {
			okButton.active = true;
		}
	}

	private void resetToDefault() {
		if (field != null) {
			field.setValue(defaultValue != null ? defaultValue : "");
			field.setCursorPosition(field.getValue().length());
		}
		apply();
	}

	protected boolean submitOnEnter() {
		return true;
	}

	@Override
	protected void submitModal() {
		apply();
	}

	@Override
	protected void renderModalContent(GuiGraphics guiGraphics, int mouseX, int mouseY, float delta) {
		guiGraphics.drawString(this.font, prompt, panelX + padding, panelY + 36, UiTheme.TEXT_MUTED, false);
		if (error != null && !error.isBlank()) {
			guiGraphics.drawString(this.font, Component.literal(error), panelX + padding, panelY + 80, 0xFFFF5555, false);
		}
	}

	public static Predicate<String> intFilter() {
		return s -> {
			if (s == null || s.isEmpty()) return true;
			for (int i = 0; i < s.length(); i++) {
				char c = s.charAt(i);
				if (c < '0' || c > '9') return false;
			}
			return true;
		};
	}

	public static Predicate<String> floatFilter() {
		return s -> {
			if (s == null || s.isEmpty()) return true;
			String t = s.trim();
			if (t.isEmpty()) return true;
			boolean seenDigit = false;
			boolean seenDot = false;
			for (int i = 0; i < t.length(); i++) {
				char c = t.charAt(i);
				if (c >= '0' && c <= '9') {
					seenDigit = true;
					continue;
				}
				if (c == '.' && !seenDot) {
					seenDot = true;
					continue;
				}
				if (c == '-' && i == 0) {
					continue;
				}
				return false;
			}
			return seenDigit;
		};
	}
}
