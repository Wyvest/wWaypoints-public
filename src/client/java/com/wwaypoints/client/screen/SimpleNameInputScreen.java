package com.wwaypoints.client.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

/**
 * Tiny modal that prompts for a single text value and invokes a callback on confirm.
 * Used by preset rename flows.
 */
public final class SimpleNameInputScreen extends com.wwaypoints.client.compat.CompatScreen {
	private final Screen parent;
	private final String prompt;
	private final String initialValue;
	private final Consumer<String> onConfirm;
	private EditBox input;

	public SimpleNameInputScreen(Screen parent, String prompt, String initialValue, Consumer<String> onConfirm) {
		super(Component.literal(prompt));
		this.parent = parent;
		this.prompt = prompt;
		this.initialValue = initialValue == null ? "" : initialValue;
		this.onConfirm = onConfirm;
	}

	@Override
	protected void init() {
		int w = 240;
		int x = (this.width - w) / 2;
		int y = this.height / 2 - 10;

		input = new EditBox(this.font, x, y, w, 20, Component.literal(prompt));
		input.setMaxLength(64);
		input.setValue(initialValue);
		input.setFocused(true);
		this.setInitialFocus(input);
		addRenderableWidget(input);

		addRenderableWidget(new UiButton(x, y + 28, 100, 20, Component.literal("Confirm"), this::doConfirm, true, UiButton.Style.PRIMARY));

		addRenderableWidget(new UiButton(x + w - 100, y + 28, 100, 20, Component.literal("Cancel"), () -> {
			if (this.minecraft != null) ScreenPopupHost.closeTo(parent);
		}));
	}

	private void doConfirm() {
		String value = input != null ? input.getValue() : "";
		if (onConfirm != null) {
			onConfirm.accept(value);
		} else if (this.minecraft != null) {
			ScreenPopupHost.closeTo(parent);
		}
	}

	@Override
	public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
		if (super.keyPressed(event)) {
			return true;
		}
		if (event != null) {
			int k = event.key();
			if (k == 257 || k == 335) {
				doConfirm();
				return true;
			}
		}
		return false;
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
		if (!ScreenPopupHost.isRenderingHostedPopup()) {
			g.fill(0, 0, this.width, this.height, 0xC0000000);
		}
		int panelW = 280;
		int panelH = 92;
		int panelX = (this.width - panelW) / 2;
		int panelY = this.height / 2 - 46;
		UiStyle.drawPanelContainer(g, panelX, panelY, panelW, panelH);
		g.drawCenteredString(this.font, Component.literal(prompt), this.width / 2, panelY + 14, UiTheme.text());
		super.render(g, mouseX, mouseY, delta);
	}
}
