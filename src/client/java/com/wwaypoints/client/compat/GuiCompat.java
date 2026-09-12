package com.wwaypoints.client.compat;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.List;

/** Small GUI operations whose vanilla method names differ between releases. */
public final class GuiCompat {
	private GuiCompat() {
	}

	public static void renderOutline(GuiGraphics graphics, int x, int y, int width, int height, int color) {
		if (graphics == null || width <= 0 || height <= 0) {
			return;
		}
		int x2 = x + width;
		int y2 = y + height;
		graphics.fill(x, y, x2, y + 1, color);
		graphics.fill(x, y2 - 1, x2, y2, color);
		if (height > 2) {
			graphics.fill(x, y + 1, x + 1, y2 - 1, color);
			graphics.fill(x2 - 1, y + 1, x2, y2 - 1, color);
		}
	}

	public static GuiPoseCompat pose(GuiGraphics graphics) {
		return new GuiPoseCompat(graphics);
	}

	public static void renderScreen(Screen screen, GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		if (screen == null || graphics == null) return;
		//? if >=26.1
		//screen.extractRenderState(graphics.extractor(), mouseX, mouseY, partialTick);
		//? if <26.1
		screen.render(graphics, mouseX, mouseY, partialTick);
	}

	public static void render(Renderable renderable, GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		if (renderable == null || graphics == null) return;
		//? if >=26.1
		//renderable.extractRenderState(graphics.extractor(), mouseX, mouseY, partialTick);
		//? if <26.1
		renderable.render(graphics, mouseX, mouseY, partialTick);
	}

	public static void blit(
		GuiGraphics graphics, Identifier texture, int x, int y, float u, float v,
		int width, int height, int textureWidth, int textureHeight, int color
	) {
		if (graphics == null || texture == null) return;
		//? if >=1.21.6 {
		graphics.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, texture, x, y, u, v,
			width, height, textureWidth, textureHeight, color);
		//?} else if >=1.21.2 {
		/*graphics.blit(net.minecraft.client.renderer.rendertype.RenderType::guiTextured, texture, x, y, u, v,
			width, height, textureWidth, textureHeight, color);
		*///?} else {
		/*setColor(graphics, color);
		graphics.blit(texture, x, y, u, v, width, height, textureWidth, textureHeight);
		graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
		*///?}
	}

	public static void blit(
		GuiGraphics graphics, Identifier texture, int x, int y, float u, float v,
		int width, int height, int sourceWidth, int sourceHeight, int textureWidth, int textureHeight
	) {
		if (graphics == null || texture == null) return;
		//? if >=1.21.6 {
		graphics.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, texture, x, y, u, v,
			width, height, sourceWidth, sourceHeight, textureWidth, textureHeight);
		//?} else if >=1.21.2 {
		/*graphics.blit(net.minecraft.client.renderer.rendertype.RenderType::guiTextured, texture, x, y, u, v,
			width, height, sourceWidth, sourceHeight, textureWidth, textureHeight);
		*///?} else {
		/*graphics.blit(texture, x, y, width, height, u, v, sourceWidth, sourceHeight, textureWidth, textureHeight);
		*///?}
	}

	public static void blit(
		GuiGraphics graphics, Identifier texture, int x, int y, float u, float v,
		int width, int height, int textureWidth, int textureHeight
	) {
		blit(graphics, texture, x, y, u, v, width, height, textureWidth, textureHeight, 0xFFFFFFFF);
	}

	public static void blit(
		GuiGraphics graphics, Identifier texture, int x, int y, float u, float v,
		int width, int height, int sourceWidth, int sourceHeight, int textureWidth, int textureHeight, int color
	) {
		if (graphics == null || texture == null) return;
		//? if >=1.21.6 {
		graphics.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, texture, x, y, u, v,
			width, height, sourceWidth, sourceHeight, textureWidth, textureHeight, color);
		//?} else if >=1.21.2 {
		/*graphics.blit(net.minecraft.client.renderer.rendertype.RenderType::guiTextured, texture, x, y, u, v,
			width, height, sourceWidth, sourceHeight, textureWidth, textureHeight, color);
		*///?} else {
		/*setColor(graphics, color);
		graphics.blit(texture, x, y, width, height, u, v, sourceWidth, sourceHeight, textureWidth, textureHeight);
		graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
		*///?}
	}

	//? if <1.21.2 {
	/*private static void setColor(GuiGraphics graphics, int argb) {
		float a = ((argb >>> 24) & 0xFF) / 255.0F;
		float r = ((argb >>> 16) & 0xFF) / 255.0F;
		float g = ((argb >>> 8) & 0xFF) / 255.0F;
		float b = (argb & 0xFF) / 255.0F;
		graphics.setColor(r, g, b, a);
	}
	*///?}

	public static void tooltip(GuiGraphics graphics, Component text, int x, int y) {
		if (graphics == null || text == null) return;
		//? if >=1.21.6 {
		graphics.setTooltipForNextFrame(text, x, y);
		//?} else
		//graphics.renderTooltip(Minecraft.getInstance().font, text, x, y);
	}

	public static void tooltip(GuiGraphics graphics, net.minecraft.client.gui.Font font, List<Component> lines, int x, int y) {
		if (graphics == null || font == null || lines == null || lines.isEmpty()) return;
		//? if >=1.21.6 {
		graphics.setComponentTooltipForNextFrame(font, lines, x, y);
		//?} else
		//graphics.renderComponentTooltip(font, lines, x, y);
	}
}
