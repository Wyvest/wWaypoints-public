package com.wwaypoints.dev.nativerender;

import com.google.gson.JsonObject;
import com.wwaypoints.client.compat.CompatScreen;
import com.wwaypoints.client.compat.GuiCompat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.List;

/** Queues a vanilla tooltip after restoring a non-unit content transform. */
public final class NativeTooltipScreen extends CompatScreen {
	private static final float CONTENT_SCALE = 1.5F;
	private static final int BACKGROUND = 0xFF5A7FA0;
	private static final Component LINE_ONE = Component.literal("Native tooltip edge");
	private static final Component LINE_TWO = Component.literal("Scale 1.5");

	public NativeTooltipScreen() {
		super(Component.literal("Native parity tooltip fixture"));
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		GuiCompat.beginOverlay(graphics);
		graphics.fill(0, 0, width, height, BACKGROUND);
		GuiCompat.pose(graphics).pushMatrix();
		try {
			GuiCompat.pose(graphics).scale(CONTENT_SCALE, CONTENT_SCALE);
			graphics.fill(8, 8, 88, 32, 0xFF21425A);
			graphics.drawString(Minecraft.getInstance().font, "Scaled content", 14, 16, 0xFFFFFFFF, false);
		} finally {
			GuiCompat.pose(graphics).popMatrix();
		}
		GuiCompat.tooltip(graphics, Minecraft.getInstance().font, List.of(LINE_ONE, LINE_TWO),
			anchorX(), anchorY());
	}

	public JsonObject layout() {
		JsonObject result = new JsonObject();
		result.addProperty("renderScale", CONTENT_SCALE);
		result.addProperty("backgroundRgb", BACKGROUND & 0xFFFFFF);
		result.addProperty("anchorX", anchorX());
		result.addProperty("anchorY", anchorY());
		result.addProperty("textWidth", Math.max(Minecraft.getInstance().font.width(LINE_ONE),
			Minecraft.getInstance().font.width(LINE_TWO)));
		result.addProperty("lineHeight", Minecraft.getInstance().font.lineHeight);
		JsonObject search = new JsonObject();
		search.addProperty("x", width / 2);
		search.addProperty("y", height / 2);
		search.addProperty("width", width - width / 2);
		search.addProperty("height", height - height / 2);
		result.add("searchRegion", search);
		return result;
	}

	private int anchorX() {
		return Math.max(0, width - 6);
	}

	private int anchorY() {
		return Math.max(0, height - 6);
	}
}
