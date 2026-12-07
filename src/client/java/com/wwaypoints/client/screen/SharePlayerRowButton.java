package com.wwaypoints.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

import java.util.function.BooleanSupplier;

final class SharePlayerRowButton extends com.wwaypoints.client.compat.CompatAbstractWidget {
	private static final int FACE_SIZE = 24;
	private static final int SELECT_BOX_SIZE = 14;

	private final String username;
	private final BooleanSupplier selected;
	private final Runnable onPress;
	private String accountStatus = "";

	SharePlayerRowButton(int x, int y, int width, int height, String username, BooleanSupplier selected, Runnable onPress) {
		super(x, y, width, height, Component.literal(username != null ? username : ""));
		this.username = username != null ? username : "";
		this.selected = selected;
		this.onPress = onPress;
	}

	SharePlayerRowButton withAccountStatus(String status) {
		accountStatus = status != null ? status : "";
		return this;
	}

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		if (event != null && active && visible && event.button() == 0 && isMouseOver(event.x(), event.y())) {
			if (onPress != null) onPress.run();
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (!UiKeyActivation.canActivate(this, event)) return super.keyPressed(event);
		if (onPress != null) onPress.run();
		return true;
	}

	@Override
	public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		int x = getX();
		int y = getY();
		int width = getWidth();
		int height = getHeight();
		boolean chosen = selected != null && selected.getAsBoolean();
		int background = chosen ? 0x80304462 : ((isHovered || isFocused()) ? 0x701D2630 : 0x5015191F);
		int border = chosen ? 0xFF4DA3FF : ((isHovered || isFocused()) ? UiTheme.CONTROL_BORDER_HOVER : UiTheme.CONTROL_BORDER);

		graphics.fill(x, y, x + width, y + height, background);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(graphics, x, y, width, height, border);
		if (chosen) graphics.fill(x, y, x + 2, y + height, 0xFF4DA3FF);

		int faceX = x + 8;
		int faceY = y + (height - FACE_SIZE) / 2;
		SharePlayerFace.render(graphics, username, faceX, faceY, FACE_SIZE);
		var font = Minecraft.getInstance().font;
		int textX = faceX + FACE_SIZE + 10;
		int textWidth = Math.max(0, x + width - 20 - SELECT_BOX_SIZE - textX);
		int textY = y + (height - font.lineHeight) / 2 + 1;
		if (!accountStatus.isEmpty()) textY = y + (height - font.lineHeight * 2 - 3) / 2;
		graphics.drawString(font, UiRenderUtil.ellipsize(font, username, textWidth), textX, textY,
			active ? UiTheme.TEXT : UiTheme.TEXT_SUBTLE, false);
		if (!accountStatus.isEmpty()) {
			graphics.drawString(font, UiRenderUtil.ellipsize(font, accountStatus, textWidth), textX,
				textY + font.lineHeight + 3, "Patreon".equals(accountStatus) ? 0xFFFFC857 : UiTheme.TEXT_MUTED, false);
		}

		int boxX = x + width - 10 - SELECT_BOX_SIZE;
		int boxY = y + (height - SELECT_BOX_SIZE) / 2;
		graphics.fill(boxX, boxY, boxX + SELECT_BOX_SIZE, boxY + SELECT_BOX_SIZE,
			chosen ? 0xFF2E73D2 : 0x401A1F26);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(graphics, boxX, boxY, SELECT_BOX_SIZE, SELECT_BOX_SIZE,
			chosen ? 0xFF69B0FF : 0xFF65707C);
	}
	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		boolean chosen = selected != null && selected.getAsBoolean();
		output.add(NarratedElementType.TITLE, Component.literal(username
			+ (accountStatus.isEmpty() ? "" : ", " + accountStatus)
			+ (chosen ? ", selected" : ", not selected")));
	}
}
