package com.wwaypoints.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Square menu shortcut which renders the downloaded head or an offline W fallback. */
final class WaypointMenuHeadButton extends AbstractWidget {
	private static final int SOURCE_TEXTURE_SIZE = 256;
	private final Runnable onPress;

	WaypointMenuHeadButton(int x, int y, int size, Runnable onPress) {
		super(x, y, size, size, Component.literal("wWaypoints"));
		this.onPress = onPress;
	}

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		if (event != null && active && visible && event.button() == 0 && isMouseOver(event.x(), event.y())) {
			playDownSound(Minecraft.getInstance().getSoundManager());
			onPress.run();
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		int x = getX();
		int y = getY();
		int size = getWidth();
		graphics.fill(x, y, x + size, y + size, isHovered ? 0xFF5A5A5A : 0xFF3A3A3A);
		graphics.renderOutline(x, y, size, size, isHovered ? 0xFFFFFFFF : 0xFF9A9A9A);
		Identifier texture = WaypointMenuHeadTexture.texture();
		if (texture == null) {
			graphics.drawCenteredString(Minecraft.getInstance().font, "W", x + size / 2, y + (size - 8) / 2, 0xFFFFFFFF);
			return;
		}
		int inset = 2;
		graphics.blit(RenderPipelines.GUI_TEXTURED, texture,
			x + inset, y + inset, 0.0F, 0.0F,
			size - inset * 2, size - inset * 2,
			SOURCE_TEXTURE_SIZE, SOURCE_TEXTURE_SIZE,
			SOURCE_TEXTURE_SIZE, SOURCE_TEXTURE_SIZE);
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		output.add(NarratedElementType.TITLE, getMessage());
	}
}
