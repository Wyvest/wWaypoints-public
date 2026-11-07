package com.wwaypoints.client.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.function.LongSupplier;

final class PresetLibraryModalEditBox extends OffsetEditBox {
	private final BooleanSupplier modalOpen;
	private final LongSupplier openedAtMs;
	private final IntSupplier modalX;
	private final IntSupplier modalY;
	private final IntSupplier modalW;
	private final IntSupplier modalH;

	PresetLibraryModalEditBox(
		net.minecraft.client.gui.Font font,
		int x,
		int y,
		int width,
		int height,
		Component message,
		BooleanSupplier modalOpen,
		LongSupplier openedAtMs,
		IntSupplier modalX,
		IntSupplier modalY,
		IntSupplier modalW,
		IntSupplier modalH
	) {
		super(font, x, y, width, height, message, 0);
		withUiChrome();
		withCompactChrome();
		this.modalOpen = modalOpen;
		this.openedAtMs = openedAtMs;
		this.modalX = modalX;
		this.modalY = modalY;
		this.modalW = modalW;
		this.modalH = modalH;
	}

	@Override
	public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		if (!modalOpen.getAsBoolean()) {
			super.renderWidget(g, mouseX, mouseY, partialTick);
			return;
		}
		float modalT = PresetLibraryRenderer.smoothAnimationProgress(openedAtMs.getAsLong(), 170L);
		float scale = 0.96F + 0.04F * modalT;
		int cx = modalX.getAsInt() + modalW.getAsInt() / 2;
		int cy = modalY.getAsInt() + modalH.getAsInt() / 2;
		com.wwaypoints.client.compat.GuiCompat.pose(g).pushMatrix();
		com.wwaypoints.client.compat.GuiCompat.pose(g).translate(cx, cy);
		com.wwaypoints.client.compat.GuiCompat.pose(g).scale(scale, scale);
		com.wwaypoints.client.compat.GuiCompat.pose(g).translate(-cx, -cy);
		super.renderWidget(g, mouseX, mouseY, partialTick);
		com.wwaypoints.client.compat.GuiCompat.pose(g).popMatrix();
	}
}
