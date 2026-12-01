package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.GuiCompat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import com.wwaypoints.client.dev.DeveloperPreviewState;
import java.time.LocalDate;

/** Shared dated offer control; the caller owns real consent versus presentation-only preview. */
final class DeveloperFreePreviewButton extends com.wwaypoints.client.compat.CompatAbstractWidget {
	private final Runnable action;
	private final LocalDate until;
	private static final int LEADING = 40;
	private static final net.minecraft.resources.Identifier PARTY = com.wwaypoints.client.compat.CompatId.of(
		"wwaypoints", "textures/gui/icons/folder_closed.png");
	DeveloperFreePreviewButton(int x, int y, int width, int height, LocalDate until, Runnable action) {
		super(x, y, width, height, Component.literal(DeveloperPreviewState.buttonLabel(until)));
		this.action = action;
		this.until = until;
	}
	static int height(Font font, int width, LocalDate until) {
		int textWidth = Math.max(1, width - LEADING - 24);
		int lines = font.split(Component.literal(DeveloperPreviewState.FREE_TITLE), textWidth).size()
			+ font.split(Component.literal(DeveloperPreviewState.expiryLabel(until)), textWidth).size();
		return Math.max(38, lines * (font.lineHeight + 2) + 3 + 14);
	}
	@Override public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		if (!active || !visible || event == null || event.button() != 0 || !isMouseOver(event.x(), event.y())) return false;
		action.run();
		return true;
	}
	@Override public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
		if (!active || !visible || !isFocused() || event == null) return false;
		if (event.key() != org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER && event.key() != org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ENTER
			&& event.key() != org.lwjgl.glfw.GLFW.GLFW_KEY_SPACE) return false;
		action.run();
		return true;
	}
	@Override public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		int x = getX(), y = getY(), width = getWidth(), height = getHeight();
		boolean highlighted = active && (isHovered || isFocused());
		graphics.fill(x, y, x + width, y + height, highlighted ? 0xFF30343B : 0xFF22262C);
		graphics.hLine(x + 1, x + width - 2, y + 1, 0x18FFFFFF);
		GuiCompat.renderOutline(graphics, x, y, width, height, highlighted ? 0xFF929BA6 : 0xFF525B66);
		var font = Minecraft.getInstance().font;
		int available = Math.max(1, width - LEADING - 24);
		var title = font.split(Component.literal(DeveloperPreviewState.FREE_TITLE), available);
		var expiry = font.split(Component.literal(DeveloperPreviewState.expiryLabel(until)), available);
		int textWidth = java.util.stream.Stream.concat(title.stream(), expiry.stream()).mapToInt(font::width).max().orElse(0);
		int groupX = x + (width - textWidth - LEADING) / 2;
		int textX = groupX + LEADING;
		int textHeight = (title.size() + expiry.size()) * (font.lineHeight + 2) + 3;
		int textY = y + (height - textHeight) / 2;
		GuiCompat.blit(graphics, PARTY, groupX, y + (height - 16) / 2, 0, 0, 16, 16, 16, 16, 0xFFB4BDC7);
		graphics.fill(groupX + 26, y + 7, groupX + 27, y + height - 7, highlighted ? 0xFF6B7480 : 0xFF464E58);
		for (var line : title) {
			graphics.drawString(font, line, textX, textY, UiTheme.text(), false);
			textY += font.lineHeight + 2;
		}
		textY += 3;
		for (var line : expiry) {
			graphics.drawString(font, line, textX, textY, 0xFF939BA5, false);
			textY += font.lineHeight + 2;
		}
	}
	@Override protected void updateWidgetNarration(net.minecraft.client.gui.narration.NarrationElementOutput output) {
		output.add(net.minecraft.client.gui.narration.NarratedElementType.TITLE, getMessage());
	}
}
