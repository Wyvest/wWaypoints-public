package com.wwaypoints.render;

//? if >=1.21.7 {
/*import com.wwaypoints.client.WaypointIconAlphaRegistry;
//? if <26
import com.wwaypoints.client.mixin.GuiGraphicsAccessor;
*///?}
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
//? if >=1.21.7 {
/*import net.minecraft.client.gui.render.state.GuiItemRenderState;
import net.minecraft.client.gui.render.state.GuiRenderState;
*///?}
//? if >=1.21.7
//import net.minecraft.client.renderer.item.TrackingItemStackRenderState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2f;

/** Low-level GUI drawing operations shared by legacy and composed labels. */
final class WaypointLabelGraphics {
	private WaypointLabelGraphics() {
	}

	static void renderItemWithAlpha(GuiGraphics graphics, Minecraft minecraft, ItemStack item, int x, int y, int alpha) {
		if (graphics == null || item == null || item.isEmpty()) return;
		//? if <1.21.7 {
		graphics.renderItem(item, x, y);
		return;
		//?} else {
		/*alpha = Mth.clamp(alpha, 0, 255);
		if (minecraft == null || minecraft.level == null || minecraft.player == null) {
			graphics.renderItem(item, x, y);
			return;
		}
		//? if >=26.1 {
		/^GuiRenderState renderState = graphics.guiRenderState();
		^///?} else {
		GuiRenderState renderState = ((GuiGraphicsAccessor) (Object) graphics).wwaypoints$getGuiRenderState();
		//?}
		if (renderState == null) {
			graphics.renderItem(item, x, y);
			return;
		}
		TrackingItemStackRenderState itemState = new TrackingItemStackRenderState();
		minecraft.getItemModelResolver().updateForTopItem(itemState, item, ItemDisplayContext.GUI,
			minecraft.level, minecraft.player, 0);
		WaypointIconAlphaRegistry.register(itemState, alpha);
		String itemKey;
		try {
			itemKey = String.valueOf(BuiltInRegistries.ITEM.getKey(item.getItem()));
		} catch (Throwable ignored) {
			itemKey = "item";
		}
		//? if >=26.1
		//renderState.addItem(new GuiItemRenderState(new Matrix3x2f(graphics.pose()), itemState, x, y, null));
		//? if <26.1
		renderState.submitItem(new GuiItemRenderState("wwaypoints_icon:" + itemKey, new Matrix3x2f(graphics.pose()), itemState, x, y, null));
		*///?}
	}

	static void drawString(
		GuiGraphics graphics, Font font, String text, int x, int y, int argb, int shadowArgb
	) {
		if (text == null || text.isEmpty()) return;
		if (((shadowArgb >>> 24) & 0xFF) != 0) graphics.drawString(font, text, x + 1, y + 1, shadowArgb, false);
		graphics.drawString(font, text, x, y, argb, false);
	}

	static void blitNearest(
		GuiGraphics graphics, Minecraft minecraft, ResourceLocation texture, int x, int y,
		int width, int height, int argb
	) {
		if (graphics == null || texture == null) return;
		com.wwaypoints.client.compat.GuiCompat.blit(graphics, texture, x, y, 0.0F, 0.0F,
			width, height, width, height, argb);
	}

	static void drawCenteredStringScaled(
		GuiGraphics graphics, Font font, String text, int centerX, int centerY,
		int argb, int shadowArgb, float scale
	) {
		if (text == null || text.isEmpty()) return;
		float safeScale = Mth.clamp(scale, 0.01F, 20.0F);
		boolean shadow = ((shadowArgb >>> 24) & 0xFF) != 0;
		TextInkBounds ink = TextInkMetrics.measureTextInkBounds(font, text, shadow);
		int x = Math.round(centerX - ink.width() * safeScale / 2.0F);
		int y = Math.round(centerY - ink.height() * safeScale / 2.0F);
		if (safeScale >= 0.999F && safeScale <= 1.001F) {
			drawString(graphics, font, text, x - ink.left, y - ink.top, argb, shadowArgb);
			return;
		}
		com.wwaypoints.client.compat.GuiCompat.pose(graphics).pushMatrix();
		com.wwaypoints.client.compat.GuiCompat.pose(graphics).translate(x, y);
		com.wwaypoints.client.compat.GuiCompat.pose(graphics).scale(safeScale, safeScale);
		drawString(graphics, font, text, -ink.left, -ink.top, argb, shadowArgb);
		com.wwaypoints.client.compat.GuiCompat.pose(graphics).popMatrix();
	}
}
