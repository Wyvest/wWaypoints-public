package com.wwaypoints.client.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.Objects;
import java.util.function.BiFunction;
import java.util.function.Predicate;

public final class RangeInputScreen extends ScaledModalScreen {
	private final Component startPrompt;
	private final Component endPrompt;
	private final String initialStart;
	private final String initialEnd;
	private final String defaultStart;
	private final String defaultEnd;
	private final Predicate<String> filter;
	private final BiFunction<String, String, String> liveValidate; // returns error message (null/blank = ok)
	private final BiFunction<String, String, String> onApply; // returns error message (null/blank = success)

	private EditBox startField;
	private EditBox endField;
	private UiButton okButton;
	private String error;

	public RangeInputScreen(
		Screen parent,
		Component title,
		Component startPrompt,
		Component endPrompt,
		String initialStart,
		String initialEnd,
		String defaultStart,
		String defaultEnd,
		Predicate<String> filter,
		BiFunction<String, String, String> liveValidate,
		BiFunction<String, String, String> onApply
	) {
		super(parent, title != null ? title : Component.literal("Set Value"), 360, 196, 170);
		this.startPrompt = startPrompt != null ? startPrompt : Component.literal("Start");
		this.endPrompt = endPrompt != null ? endPrompt : Component.literal("End");
		this.initialStart = initialStart != null ? initialStart : "";
		this.initialEnd = initialEnd != null ? initialEnd : "";
		this.defaultStart = defaultStart != null ? defaultStart : "";
		this.defaultEnd = defaultEnd != null ? defaultEnd : "";
		this.filter = filter;
		this.liveValidate = liveValidate;
		this.onApply = Objects.requireNonNullElseGet(onApply, () -> (a, b) -> null);
	}

	@Override
	protected void initModal() {
		startField = new EditBox(this.font, panelX + padding, panelY + 52, panelWidth - padding * 2, buttonHeight, Component.literal("Start"));
		startField.setValue(initialStart);
		if (filter != null) {
			startField.setFilter(filter::test);
		}
		startField.setResponder(s -> validateAndUpdate());
		addRenderableWidget(startField);

		endField = new EditBox(this.font, panelX + padding, panelY + 96, panelWidth - padding * 2, buttonHeight, Component.literal("End"));
		endField.setValue(initialEnd);
		if (filter != null) {
			endField.setFilter(filter::test);
		}
		endField.setResponder(s -> validateAndUpdate());
		addRenderableWidget(endField);

		startField.setFocused(true);
		setFocused(startField);
		startField.setCursorPosition(startField.getValue().length());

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
		String s0 = startField != null ? startField.getValue() : "";
		String s1 = endField != null ? endField.getValue() : "";
		String start = s0 != null ? s0.trim() : "";
		String end = s1 != null ? s1.trim() : "";
		String err = null;
		if (start.isEmpty() || end.isEmpty()) {
			err = "Enter a value.";
		} else if (liveValidate != null) {
			err = liveValidate.apply(start, end);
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
		String s0 = startField != null ? startField.getValue() : "";
		String s1 = endField != null ? endField.getValue() : "";
		String start = s0 != null ? s0.trim() : "";
		String end = s1 != null ? s1.trim() : "";
		String err = onApply != null ? onApply.apply(start, end) : null;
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
		if (startField != null) {
			startField.setValue(defaultStart != null ? defaultStart : "");
			startField.setCursorPosition(startField.getValue().length());
		}
		if (endField != null) {
			endField.setValue(defaultEnd != null ? defaultEnd : "");
			endField.setCursorPosition(endField.getValue().length());
		}
		apply();
	}

	@Override
	protected boolean submitOnEnter() {
		return true;
	}

	@Override
	protected void submitModal() {
		apply();
	}

	@Override
	protected void renderModalContent(GuiGraphics guiGraphics, int mouseX, int mouseY, float delta) {
		guiGraphics.drawString(this.font, startPrompt, panelX + padding, panelY + 36, UiTheme.TEXT_MUTED, false);
		guiGraphics.drawString(this.font, endPrompt, panelX + padding, panelY + 80, UiTheme.TEXT_MUTED, false);
		if (error != null && !error.isBlank()) {
			guiGraphics.drawString(this.font, Component.literal(error), panelX + padding, panelY + 124, 0xFFFF5555, false);
		}
	}
}

