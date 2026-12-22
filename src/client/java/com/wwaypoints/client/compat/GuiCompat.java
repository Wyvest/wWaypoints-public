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

	/** Draws everything that follows above what is already drawn. */
	public static void nextStratum(GuiGraphics graphics) {
		//? if >=26.1 {
		/*graphics.extractor().nextStratum();
		*///?} else if >=1.21.6 {
		graphics.nextStratum();
		//?} else
		//beginOverlay(graphics);
	}

	/** Starts an independent overlay above all text/item depths from its visual parent. */
	public static void beginOverlay(GuiGraphics graphics) {
		if (graphics == null) return;
		//? if <1.21.6 {
		/*graphics.flush();
		//? if >=1.21.5 {
		var depth = Minecraft.getInstance().getMainRenderTarget().getDepthTexture();
		if (depth != null) com.mojang.blaze3d.systems.RenderSystem.getDevice()
			.createCommandEncoder().clearDepthTexture(depth, 1.0);
		//?} else if >=1.21.2 {
		com.mojang.blaze3d.systems.RenderSystem.clear(org.lwjgl.opengl.GL11.GL_DEPTH_BUFFER_BIT);
		//?} else {
		com.mojang.blaze3d.systems.RenderSystem.clear(org.lwjgl.opengl.GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
		//?}
		*///?}
	}

	//? if >=26.4 {
	/*// Vanilla widgets now read the pointer from the extractor. Limit logical
	// coordinates to this draw so deferred tooltips still see screen coordinates.
	private static void extractAt(Renderable target, net.minecraft.client.gui.GuiGraphicsExtractor extractor, int x, int y) {
		var pointer = (com.wwaypoints.client.mixin.GuiMouseAccessor) extractor;
		int previousX = pointer.wwaypoints$mouseX();
		int previousY = pointer.wwaypoints$mouseY();
		try {
			pointer.wwaypoints$setMouseX(x);
			pointer.wwaypoints$setMouseY(y);
			target.extractRenderState(extractor);
		} finally {
			pointer.wwaypoints$setMouseX(previousX);
			pointer.wwaypoints$setMouseY(previousY);
		}
	}
	*///?}

	public static void renderScreen(Screen screen, GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		if (screen == null || graphics == null) return;
		//? if >=26.4
		//extractAt(screen, graphics.extractor(), mouseX, mouseY);
		//? if >=26.1 && <26.4
		//screen.extractRenderState(graphics.extractor(), mouseX, mouseY, partialTick);
		//? if <26.1
		screen.render(graphics, mouseX, mouseY, partialTick);
	}

	public static void render(Renderable renderable, GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		if (renderable == null || graphics == null) return;
		//? if >=26.4
		//extractAt(renderable, graphics.extractor(), mouseX, mouseY);
		//? if >=26.1 && <26.4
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
		/*LegacyGuiTextureBlit.draw(graphics, texture, x, y, u, v, width, height, width, height, textureWidth, textureHeight, color);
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
		/*LegacyGuiTextureBlit.draw(graphics, texture, x, y, u, v, width, height, sourceWidth, sourceHeight, textureWidth, textureHeight, 0xFFFFFFFF);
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
		/*LegacyGuiTextureBlit.draw(graphics, texture, x, y, u, v, width, height, sourceWidth, sourceHeight, textureWidth, textureHeight, color);
		*///?}
	}

	public static void tooltip(GuiGraphics graphics, Component text, int x, int y) {
		if (graphics == null || text == null || com.wwaypoints.client.screen.UiDropdown.capturesPointer()) return;
		//? if >=1.21.6 {
		graphics.setTooltipForNextFrame(text, x, y);
		//?} else
		//LegacyGuiTooltip.queue(List.of(text), x, y);
	}

	public static void tooltip(GuiGraphics graphics, net.minecraft.client.gui.Font font, List<Component> lines, int x, int y) {
		if (graphics == null || font == null || lines == null || lines.isEmpty()
            || com.wwaypoints.client.screen.UiDropdown.capturesPointer()) return;
		//? if >=1.21.6 {
		graphics.setComponentTooltipForNextFrame(font, lines, x, y);
		//?} else
		//LegacyGuiTooltip.queue(lines, x, y);
	}
}
