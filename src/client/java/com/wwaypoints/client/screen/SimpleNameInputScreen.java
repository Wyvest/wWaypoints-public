package com.wwaypoints.client.screen;

import com.wwaypoints.client.WaypointSaveLabels;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

public final class SimpleNameInputScreen extends ScaledModalScreen {
	private final String initialValue;
	private final Consumer<String> onConfirm;
	private EditBox input;

	public SimpleNameInputScreen(Screen parent, String prompt, String initialValue, Consumer<String> onConfirm) {
		super(parent, Component.literal(prompt), 320, 124, 124);
		this.initialValue = initialValue == null ? "" : initialValue;
		this.onConfirm = onConfirm;
	}

	@Override protected int minimumLayoutWidth() { return preferredPanelWidth + 24; }
	@Override protected int minimumLayoutHeight() { return minimumPanelHeight + 24; }

	@Override
	protected void initModal() {
		String draft = input == null ? initialValue : input.getValue();
		input = new EditBox(font, panelX + padding, panelY + 46, panelWidth - padding * 2, buttonHeight,
			Component.literal("Save label"));
		input.setMaxLength(WaypointSaveLabels.MAX_LABEL_LENGTH);
		input.setValue(draft);
		addModalWidget(input);
		setFocused(input);
		input.setFocused(true);

		int buttonWidth = 88;
		int gap = 6;
		int buttonY = panelY + panelHeight - padding - buttonHeight;
		int buttonX = panelX + (panelWidth - buttonWidth * 2 - gap) / 2;
		addModalWidget(new UiButton(buttonX, buttonY, buttonWidth, buttonHeight, Component.literal("Cancel"),
			this::closeToParent));
		UiButton save = addModalWidget(new UiButton(buttonX + buttonWidth + gap, buttonY, buttonWidth, buttonHeight,
			Component.literal("Save"), this::submitModal, true, UiButton.Style.PRIMARY));
		save.active = !draft.isBlank();
		input.setResponder(value -> save.active = !value.isBlank());
		addModalWidget(UiDialogClose.button(panelX + panelWidth, panelY, PANEL_HEADER_HEIGHT, this::closeToParent));
	}

	@Override
	protected boolean submitOnEnter() {
		return input != null && input.isFocused();
	}

	@Override
	protected void submitModal() {
		String label = input.getValue().trim();
		if (label.isBlank()) return;
		if (onConfirm != null) onConfirm.accept(label);
		else closeToParent();
	}

	@Override
	protected void renderModalContent(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		graphics.drawString(font, Component.literal("Save label"), panelX + padding, panelY + 32, UiTheme.TEXT_MUTED, false);
	}
}
