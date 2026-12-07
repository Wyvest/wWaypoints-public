package com.wwaypoints.client.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

public final class TemplateRenameScreen extends ScaledModalScreen {
	private final String currentName;
	private final Consumer<String> onRename;

	private EditBox nameField;

	public TemplateRenameScreen(Screen parent, String currentName, Consumer<String> onRename) {
		super(parent, Component.literal("Rename Template"), 360, 140, 140);
		this.currentName = currentName != null ? currentName : "";
		this.onRename = onRename;
	}

	/** Constructor arguments, read by the OneClient-native window. */
	Screen nativeParent() { return parent; }
	String nativeCurrentName() { return currentName; }
	Consumer<String> nativeOnRename() { return onRename; }

	@Override
	protected void initModal() {
		int fieldH = buttonHeight;

		nameField = new EditBox(this.font, panelX + padding, panelY + 44, panelWidth - padding * 2, fieldH, Component.literal("Name"));
		nameField.setValue(currentName);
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

		UiButton ok = new UiButton(groupX + bw + gap, by, bw, buttonHeight, Component.literal("OK"), this::apply, true, UiButton.Style.PRIMARY);
		addRenderableWidget(ok);
	}

	private void apply() {
		String n = nameField != null ? nameField.getValue().trim() : "";
		if (!n.isEmpty() && onRename != null) {
			onRename.accept(n);
		}
		closeToParent();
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
		guiGraphics.drawString(this.font, Component.literal("Name"), panelX + padding, panelY + 32, UiTheme.textMuted(), false);
	}
}
