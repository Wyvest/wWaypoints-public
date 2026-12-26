package com.wwaypoints.legacy.gui;

import com.wwaypoints.legacy.world.item.ItemStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.render.pipeline.RenderTarget;
import net.minecraft.client.render.platform.GLX;
import net.minecraft.client.render.platform.GlStateManager;
import net.minecraft.client.render.vertex.BufferBuilder;
import net.minecraft.client.render.vertex.DefaultVertexFormat;
import net.minecraft.client.render.vertex.Tesselator;
import org.lwjgl.opengl.GL11;

/**
 * 1.8.9: draws a GUI item at an opacity. The item renderer resets the colour to opaque white and gives every quad an
 * opaque vertex colour, so the GL colour can't fade it. Like the newer versions, the item is drawn into a scratch
 * framebuffer and the finished picture is composited at the requested alpha, which also keeps the hidden faces of
 * block items from showing through.
 */
public final class ItemOpacity {
	private static RenderTarget scratch;
	private static boolean drawing;

	private ItemOpacity() {
	}

	public static void render(GuiGraphics graphics, ItemStack stack, int x, int y, int alpha) {
		if (stack == null || stack.isEmpty() || alpha <= 0) return;
		Minecraft minecraft = Minecraft.getInstance();
		RenderTarget main = minecraft.getRenderTarget();
		if (alpha >= 255 || drawing || main == null || !GLX.useFbo()) {
			graphics.renderItem(stack, x, y);
			return;
		}
		if (scratch == null || scratch.viewWidth != main.viewWidth || scratch.viewHeight != main.viewHeight) {
			close();
			scratch = new RenderTarget(main.viewWidth, main.viewHeight, true);
			scratch.setClearColor(0.0F, 0.0F, 0.0F, 0.0F);
		}
		drawing = true;
		try {
			clear();
			scratch.bindWrite(true);
			graphics.renderItem(stack, x, y);
		} finally {
			drawing = false;
			main.bindWrite(true);
		}
		// 1.8.9's GUI projection uses the exact (fractional) scaled size; a rounded one would squeeze the picture
		net.minecraft.client.render.Window window = new net.minecraft.client.render.Window(minecraft);
		composite(window.getScaledWidth(), window.getScaledHeight(), alpha);
	}

	public static void close() {
		if (scratch != null) scratch.destroyBuffers();
		scratch = null;
	}

	private static void clear() {
		boolean scissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
		if (scissor) GL11.glDisable(GL11.GL_SCISSOR_TEST);
		try {
			scratch.clear();
		} finally {
			if (scissor) GL11.glEnable(GL11.GL_SCISSOR_TEST);
		}
	}

	// The scratch picture is premultiplied (cleared to transparent black, drawn with normal blending), so it is laid over
	// the screen with ONE, ONE_MINUS_SRC_ALPHA and every channel scaled by the fade. Drawn in plain GUI space; the
	// caller's scissor still applies.
	private static void composite(double width, double height, int alpha) {
		float fade = alpha / 255.0F;
		float u = (float) scratch.viewWidth / scratch.width;
		float v = (float) scratch.viewHeight / scratch.height;
		boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
		boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
		boolean alphaTest = GL11.glIsEnabled(GL11.GL_ALPHA_TEST);
		boolean depthWrite = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
		int srcRgb = GL11.glGetInteger(org.lwjgl.opengl.GL14.GL_BLEND_SRC_RGB);
		int dstRgb = GL11.glGetInteger(org.lwjgl.opengl.GL14.GL_BLEND_DST_RGB);
		int srcAlpha = GL11.glGetInteger(org.lwjgl.opengl.GL14.GL_BLEND_SRC_ALPHA);
		int dstAlpha = GL11.glGetInteger(org.lwjgl.opengl.GL14.GL_BLEND_DST_ALPHA);
		GlStateManager.matrixMode(GL11.GL_MODELVIEW);
		GlStateManager.pushMatrix();
		GlStateManager.loadIdentity();
		GlStateManager.translatef(0.0F, 0.0F, -2000.0F);
		GlStateManager.disableDepthTest();
		GlStateManager.depthMask(false);
		GlStateManager.disableLighting();
		GlStateManager.disableAlphaTest();
		GlStateManager.enableBlend();
		GlStateManager.blendFuncSeparate(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
		GlStateManager.enableTexture();
		GlStateManager.bindTexture(scratch.colorTextureId);
		GlStateManager.color4f(fade, fade, fade, fade);
		Tesselator tesselator = Tesselator.getInstance();
		BufferBuilder buffer = tesselator.getBuffer();
		buffer.begin(GL11.GL_QUADS, DefaultVertexFormat.POSITION_TEX);
		buffer.vertex(0.0, height, 0.0).texture(0.0, 0.0).nextVertex();
		buffer.vertex(width, height, 0.0).texture(u, 0.0).nextVertex();
		buffer.vertex(width, 0.0, 0.0).texture(u, v).nextVertex();
		buffer.vertex(0.0, 0.0, 0.0).texture(0.0, v).nextVertex();
		tesselator.end();
		GlStateManager.color4f(1.0F, 1.0F, 1.0F, 1.0F);
		GlStateManager.blendFuncSeparate(srcRgb, dstRgb, srcAlpha, dstAlpha);
		if (!blend) GlStateManager.disableBlend();
		if (alphaTest) GlStateManager.enableAlphaTest();
		GlStateManager.depthMask(depthWrite);
		if (depth) GlStateManager.enableDepthTest();
		GlStateManager.popMatrix();
	}
}
