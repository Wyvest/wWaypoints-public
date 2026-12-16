package com.wwaypoints.client.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

public final class TemplateCreateScreen extends ScaledModalScreen {
	private final String defaultName;
	private final Consumer<String> onSave;

	private EditBox nameField;

	public TemplateCreateScreen(Screen parent, String defaultName, Consumer<String> onSave) {
		super(parent, Component.literal("Create Template"), 360, 160, 140);
		this.defaultName = defaultName != null ? defaultName : "";
		this.onSave = onSave;
	}

	@Override protected int minimumLayoutWidth() { return 384; }
	@Override protected int minimumLayoutHeight() { return minimumPanelHeight + 24; }
	/** Constructor arguments, read by the OneClient-native window. */
	Screen nativeParent() { return parent; }
	String nativeDefaultName() { return defaultName; }
	Consumer<String> nativeOnSave() { return onSave; }

	@Override
	protected void initModal() {
		String name = nameField == null ? defaultName : nameField.getValue();
		nameField = new EditBox(this.font, panelX + padding, panelY + 48, panelWidth - padding * 2, buttonHeight, Component.literal("Template Name"));
		nameField.setValue(name);
		nameField.setFocused(true);
		nameField.setCursorPosition(nameField.getValue().length());
		addRenderableWidget(nameField);
		setFocused(nameField);

		int gap = 6;
		int bw = 88;
		int groupW = bw * 2 + gap;
		int groupX = panelX + (panelWidth - groupW) / 2;
		int by = panelY + panelHeight - padding - buttonHeight;

		UiButton cancel = new UiButton(groupX, by, bw, buttonHeight, Component.literal("Cancel"), this::closeToParent);
		addRenderableWidget(cancel);

		UiButton save = new UiButton(groupX + bw + gap, by, bw, buttonHeight, Component.literal("Save"), this::apply, true, UiButton.Style.PRIMARY);
		addRenderableWidget(save);
		save.active = !nameField.getValue().isBlank();
		nameField.setResponder(value -> save.active = !value.isBlank());
		addRenderableWidget(UiDialogClose.button(panelX + panelWidth, panelY, PANEL_HEADER_HEIGHT, this::closeToParent));
	}

	private void apply() {
		String n = nameField != null ? nameField.getValue().trim() : "";
		if (n.isEmpty()) return;
		if (onSave != null) onSave.accept(n);
		closeToParent();
	}

	@Override
	protected boolean submitOnEnter() {
		return nameField != null && nameField.isFocused();
	}

	@Override
	protected void submitModal() {
		apply();
	}

	@Override
	protected void renderModalContent(GuiGraphics guiGraphics, int mouseX, int mouseY, float delta) {
		guiGraphics.drawString(this.font, Component.literal("Template name"), panelX + padding, panelY + 34, UiTheme.TEXT_MUTED, false);
	}
}
