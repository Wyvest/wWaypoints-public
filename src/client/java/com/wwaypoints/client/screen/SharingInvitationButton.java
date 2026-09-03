package com.wwaypoints.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import java.util.function.IntSupplier;

final class SharingInvitationButton extends com.wwaypoints.client.compat.CompatAbstractWidget {
	private static final ResourceLocation ICON = com.wwaypoints.client.compat.CompatId.of("wwaypoints", "textures/gui/icons/invitation.png");
	private final Runnable onPress;
	private final IntSupplier countSupplier;
	private boolean pressedVisual;

	SharingInvitationButton(int x, int y, int size, IntSupplier countSupplier, Runnable onPress) {
		super(x, y, size, size, Component.literal("Sharing requests"));
		this.countSupplier = countSupplier;
		this.onPress = onPress;
	}

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		if (event != null && visible && active && event.button() == 0 && isMouseOver(event.x(), event.y())) {
			pressedVisual = true;
			if (onPress != null) onPress.run();
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
		if (event != null && event.button() == 0) pressedVisual = false;
		return super.mouseReleased(event);
	}

	@Override
	public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		int x = getX(), y = getY(), w = getWidth(), h = getHeight();
		int background = pressedVisual && isHovered ? 0xA03A3A3A : isHovered ? 0x8A404040 : 0x70303030;
		int border = isHovered ? 0x70FFFFFF : 0x45FFFFFF;
		graphics.fill(x, y, x + w, y + h, background);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(graphics, x, y, w, h, border);
		graphics.hLine(x + 1, x + w - 2, y + 1, pressedVisual && isHovered ? 0x24000000 : 0x16FFFFFF);
		if (pressedVisual && isHovered) graphics.vLine(x + 1, y + 1, y + h - 2, 0x24000000);
		WaypointListRenderUtil.blitTintedScaledIcon(graphics, ICON, x + (w - 16) / 2, y + (h - 16) / 2, 16, 16, 16, 0xFFFFFFFF);
		int count = countSupplier != null ? countSupplier.getAsInt() : 0;
		if (count > 0) {
			String badge = count > 9 ? "9+" : Integer.toString(count);
			graphics.fill(x + w - 7, y - 2, x + w + 2, y + 7, 0xFFE44C67);
			graphics.drawCenteredString(Minecraft.getInstance().font, badge, x + w - 2, y - 1, 0xFFFFFFFF);
		}
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		output.add(NarratedElementType.TITLE, getMessage());
	}
}
