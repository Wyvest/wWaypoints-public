package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.CompatAbstractWidget;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** The entire card header is a disclosure control, including its empty space. */
final class SettingsSectionButton extends CompatAbstractWidget {
	static final int TOP_OFFSET = 5;
	static final int HEIGHT = SettingsSectionState.COLLAPSED_HEIGHT - 2;
	static final int DIVIDER_OFFSET = 15;
	static final int BODY_OFFSET = DIVIDER_OFFSET + 5;
	private final SettingsScreen screen;
	private final SettingsHeader header;
	private final SettingsSectionState state;
	private final Runnable toggle;

	SettingsSectionButton(SettingsScreen screen, SettingsHeader header, SettingsSectionState state, Runnable toggle) {
		super(screen.panelLeft + 9, header.y - TOP_OFFSET, Math.max(1, screen.panelWidth - 18), HEIGHT, Component.empty());
		this.screen = screen;
		this.header = header;
		this.state = state;
		this.toggle = toggle;
	}

	void refreshMessage() {
		setMessage(Component.literal((state.expanded() ? "Collapse " : "Expand ") + header.text));
	}

	@Override
	public boolean isMouseOver(double x, double y) {
		return y >= screen.contentTop && y < screen.contentBottom && super.isMouseOver(x, y);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event != null && active && visible && event.button() == 0 && isMouseOver(event.x(), event.y())) {
			toggle.run();
			return true;
		}
		return false;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event != null && active && visible && isFocused()
			&& (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER || event.key() == GLFW.GLFW_KEY_SPACE)) {
			toggle.run();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		int x = getX(), y = getY(), right = x + getWidth();
		boolean hover = isMouseOver(mouseX, mouseY);
		if (hover) graphics.fill(x, y, right, y + getHeight(), UiTheme.ROW_HOVER_BG);
		var font = screen.screenFont();
		// Reuse the waypoint groups' compact disclosure glyphs.
		String action = state.expanded() ? "v" : ">";
		int actionX = right - font.width(action) - 5;
		Component title = Component.literal(font.plainSubstrByWidth(header.text, Math.max(0, actionX - x - 14)));
		if (header.targetPage() != null) title = title.copy().withStyle(net.minecraft.ChatFormatting.UNDERLINE);
		graphics.drawString(font, title, x + 5, y + TOP_OFFSET, header.color(), false);
		graphics.drawString(font, Component.literal(action), actionX, y + TOP_OFFSET, hover ? UiTheme.TEXT : 0xFFB8B8B8, false);
		// A collapsed card already has a bottom border; a divider would double that edge.
		if (state.expanded()) {
			int dividerY = y + TOP_OFFSET + DIVIDER_OFFSET;
			graphics.fill(x + 5, dividerY, right - 5, dividerY + 1, 0x31FFFFFF);
		}
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		output.add(NarratedElementType.TITLE, getMessage());
	}
}
