package com.wwaypoints.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import java.util.function.IntSupplier;
import java.util.function.BooleanSupplier;

final class SharingInvitationButton extends com.wwaypoints.client.compat.CompatAbstractWidget {
	private static final ResourceLocation ICON = com.wwaypoints.client.compat.CompatId.of("wwaypoints", "textures/gui/icons/invitation.png");
	private static final ResourceLocation OUTGOING_ICON = com.wwaypoints.client.compat.CompatId.of("wwaypoints", "textures/gui/icons/outgoing_invitation.png");
	private final Runnable onPress;
	private final IntSupplier countSupplier;
	private final BooleanSupplier incomingSupplier;

	SharingInvitationButton(int x, int y, int size, IntSupplier countSupplier, BooleanSupplier incomingSupplier, Runnable onPress) {
		super(x, y, size, size, Component.literal("Sharing requests"));
		this.countSupplier = countSupplier;
		this.incomingSupplier = incomingSupplier;
		this.onPress = onPress;
	}

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		if (event != null && visible && active && event.button() == 0 && isMouseOver(event.x(), event.y())) {
			if (onPress != null) onPress.run();
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		int x = getX(), y = getY(), w = getWidth(), h = getHeight();
		double phase = (System.currentTimeMillis() % 2400L) / 2400.0;
		for (int offset = 1; offset < w - 1; offset++) {
			double wave = (Math.sin((offset / (double)w - phase) * Math.PI * 2.0) + 1.0) * 0.5;
			int red = 54 + (int)(42 * wave), green = 72 + (int)(20 * wave), blue = 128 + (int)(70 * wave);
			graphics.fill(x + offset, y + 1, x + offset + 1, y + h - 1, 0xD0000000 | red << 16 | green << 8 | blue);
		}
		com.wwaypoints.client.compat.GuiCompat.renderOutline(graphics, x, y, w, h, isHovered ? 0xFFD8B2FF : 0xFFA779E8);
		ResourceLocation icon = incomingSupplier != null && incomingSupplier.getAsBoolean() ? ICON : OUTGOING_ICON;
		WaypointListRenderUtil.blitTintedScaledIcon(graphics, icon, x + (w - 12) / 2, y + (h - 12) / 2, 12, 12, 16, 0xFFFFFFFF);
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
