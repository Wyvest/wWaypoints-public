package com.wwaypoints.client.compat;

import net.minecraft.client.gui.GuiGraphics;

/** Two-dimensional transform facade over both GUI matrix-stack generations. */
public final class GuiPoseCompat {
	private final GuiGraphics graphics;

	GuiPoseCompat(GuiGraphics graphics) {
		this.graphics = graphics;
	}

	public void pushMatrix() {
		if (graphics == null) return;
		//? if >=1.21.6 {
		/*graphics.pose().pushMatrix();
		*///?} else
		graphics.pose().pushPose();
	}

	public void popMatrix() {
		if (graphics == null) return;
		//? if >=1.21.6 {
		/*graphics.pose().popMatrix();
		*///?} else
		graphics.pose().popPose();
	}

	public void translate(float x, float y) {
		if (graphics == null) return;
		//? if >=1.21.6 {
		/*graphics.pose().translate(x, y);
		*///?} else
		graphics.pose().translate(x, y, 0.0F);
	}

	public void translate(double x, double y) {
		translate((float) x, (float) y);
	}

	public void scale(float x, float y) {
		if (graphics == null) return;
		//? if >=1.21.6 {
		/*graphics.pose().scale(x, y);
		*///?} else
		graphics.pose().scale(x, y, 1.0F);
	}

	public void rotate(float radians) {
		if (graphics == null) return;
		//? if >=1.21.6 {
		/*graphics.pose().rotate(radians);
		*///?} else
		graphics.pose().mulPose(com.mojang.math.Axis.ZP.rotation(radians));
	}
}
