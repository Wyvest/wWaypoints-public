//? if >=26.1 && fabric {
/*package net.minecraft.client.gui;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2fStack;

import java.lang.reflect.Field;
import java.util.List;

// Source-compatibility facade for the 26.x extractor-based GUI API. The
// application targets this stable surface; older versions use Minecraft's
// GuiGraphics directly.
public final class GuiGraphics {
	private static volatile Field guiRenderStateField;
	private final GuiGraphicsExtractor extractor;

	public GuiGraphics(GuiGraphicsExtractor extractor) {
		this.extractor = extractor;
	}

	public GuiGraphicsExtractor extractor() {
		return extractor;
	}

	public int guiWidth() {
		return extractor.guiWidth();
	}

	public int guiHeight() {
		return extractor.guiHeight();
	}

	public GuiRenderState guiRenderState() {
		try {
			Field field = guiRenderStateField;
			if (field == null) {
				field = GuiGraphicsExtractor.class.getDeclaredField("guiRenderState");
				field.setAccessible(true);
				guiRenderStateField = field;
			}
			Object value = field.get(extractor);
			return value instanceof GuiRenderState renderState ? renderState : null;
		} catch (ReflectiveOperationException ignored) {
			return null;
		}
	}

	public Matrix3x2fStack pose() {
		return extractor.pose();
	}

	public void fill(int x0, int y0, int x1, int y1, int color) {
		extractor.fill(x0, y0, x1, y1, color);
	}

	public void fillGradient(int x0, int y0, int x1, int y1, int topColor, int bottomColor) {
		extractor.fillGradient(x0, y0, x1, y1, topColor, bottomColor);
	}

	public void renderOutline(int x, int y, int width, int height, int color) {
		extractor.outline(x, y, width, height, color);
	}

	public void enableScissor(int x0, int y0, int x1, int y1) {
		extractor.enableScissor(x0, y0, x1, y1);
	}

	public void disableScissor() {
		extractor.disableScissor();
	}

	public void hLine(int x0, int x1, int y, int color) {
		extractor.horizontalLine(x0, x1, y, color);
	}

	public void vLine(int x, int y0, int y1, int color) {
		extractor.verticalLine(x, y0, y1, color);
	}

	public int drawString(Font font, Component text, int x, int y, int color, boolean shadow) {
		extractor.text(font, text, x, y, color, shadow);
		return x + font.width(text);
	}

	public int drawString(Font font, FormattedCharSequence text, int x, int y, int color, boolean shadow) {
		extractor.text(font, text, x, y, color, shadow);
		return x + font.width(text);
	}

	public int drawString(Font font, String text, int x, int y, int color, boolean shadow) {
		extractor.text(font, text, x, y, color, shadow);
		return x + font.width(text);
	}

	public int drawCenteredString(Font font, Component text, int centerX, int y, int color) {
		extractor.centeredText(font, text, centerX, y, color);
		return centerX;
	}

	public int drawCenteredString(Font font, FormattedCharSequence text, int centerX, int y, int color) {
		extractor.centeredText(font, text, centerX, y, color);
		return centerX;
	}

	public int drawCenteredString(Font font, String text, int centerX, int y, int color) {
		extractor.centeredText(font, text, centerX, y, color);
		return centerX;
	}

	public void setTooltipForNextFrame(Component tooltip, int x, int y) {
		extractor.setTooltipForNextFrame(tooltip, x, y);
	}

	public void setComponentTooltipForNextFrame(Font font, List<Component> lines, int x, int y) {
		extractor.setComponentTooltipForNextFrame(font, lines, x, y);
	}

	public void renderItem(ItemStack stack, int x, int y) {
		extractor.item(stack, x, y);
	}

	public void blit(RenderPipeline pipeline, Identifier texture, int x, int y, float u, float v,
		int width, int height, int textureWidth, int textureHeight, int tintArgb) {
		extractor.blit(pipeline, texture, x, y, u, v, width, height, textureWidth, textureHeight, tintArgb);
	}

	public void blit(RenderPipeline pipeline, Identifier texture, int x, int y, float u, float v,
		int width, int height, int textureWidth, int textureHeight) {
		blit(pipeline, texture, x, y, u, v, width, height, textureWidth, textureHeight, 0xFFFFFFFF);
	}

	public void blit(RenderPipeline pipeline, Identifier texture, int x, int y, float u, float v,
		int width, int height, int sourceWidth, int sourceHeight, int textureWidth, int textureHeight) {
		blit(pipeline, texture, x, y, u, v, width, height, sourceWidth, sourceHeight, textureWidth, textureHeight, 0xFFFFFFFF);
	}

	public void blit(RenderPipeline pipeline, Identifier texture, int x, int y, float u, float v,
		int width, int height, int sourceWidth, int sourceHeight, int textureWidth, int textureHeight,
		int tintArgb) {
		extractor.blit(pipeline, texture, x, y, u, v, width, height, sourceWidth, sourceHeight, textureWidth, textureHeight, tintArgb);
	}
}
*///?}
