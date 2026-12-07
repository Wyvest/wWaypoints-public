package com.wwaypoints.client.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.Consumer;

public final class StyledConfirmPopupScreen extends ScaledModalScreen {
	private final Component message;
	private final Consumer<Boolean> callback;
	private final Component confirmLabel;
	private final Component cancelLabel;

	public StyledConfirmPopupScreen(Screen parent, Component title, Component message, Consumer<Boolean> callback) {
		this(parent, title, message, callback, Component.literal("Confirm"), Component.literal("Cancel"));
	}

	public StyledConfirmPopupScreen(
		Screen parent,
		Component title,
		Component message,
		Consumer<Boolean> callback,
		Component confirmLabel,
		Component cancelLabel
	) {
		super(parent, title, 360, 166, 128);
		this.message = message != null ? message : Component.empty();
		this.callback = callback;
		this.confirmLabel = confirmLabel != null ? confirmLabel : Component.literal("Confirm");
		this.cancelLabel = cancelLabel != null ? cancelLabel : Component.literal("Cancel");
	}

	@Override
	protected int minimumLayoutWidth() { return 384; }

	@Override
	protected int minimumLayoutHeight() { return 190; }

	@Override
	protected void initModal() {
		int btnW = Math.min(110, (panelWidth - padding * 2 - 8) / 2);
		int y = panelY + panelHeight - padding - buttonHeight;
		addModalWidget(new UiButton(
			panelX + panelWidth - padding - btnW * 2 - 8,
			y,
			btnW,
			buttonHeight,
			cancelLabel,
			() -> finish(false)
		));
		addModalWidget(new UiButton(
			panelX + panelWidth - padding - btnW,
			y,
			btnW,
			buttonHeight,
			confirmLabel,
			() -> finish(true),
			false,
			UiButton.Style.DANGER
		));
	}

	@Override
	protected void renderModalContent(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		int textX = panelX + padding;
		int textY = panelY + 42;
		int textW = panelWidth - padding * 2;
		List<net.minecraft.util.FormattedCharSequence> lines = font.split(message, textW);
		int step = font.lineHeight + 2;
		int count = Math.min(lines.size(), (panelHeight - 42 - padding - buttonHeight) / step);
		for (int i = 0; i < count; i++) {
			graphics.drawString(font, lines.get(i), textX, textY + i * step, UiTheme.TEXT_MUTED, false);
		}
	}

	private void finish(boolean confirmed) {
		net.minecraft.client.Minecraft minecraft = net.minecraft.client.Minecraft.getInstance();
		Screen before = minecraft != null ? com.wwaypoints.client.compat.ClientScreenCompat.screen(minecraft) : null;
		if (callback != null) {
			callback.accept(confirmed);
		}
		if (minecraft == null || com.wwaypoints.client.compat.ClientScreenCompat.screen(minecraft) == before) {
			closeToParent();
		}
	}
}
