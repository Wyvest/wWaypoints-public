//? if >=1.21 && <1.21.6 && fabric {
/*package com.wwaypoints.client.compat;

import com.mojang.blaze3d.systems.RenderSystem;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import org.joml.Matrix4f;

// Before 1.21.6 PolyCompose paints its windows after the whole GUI pass, just before the frame
// is shown. GUI content that belongs on top of such a window has to wait until then as well.
public final class LegacyLateGui {
	private static final List<Consumer<GuiGraphics>> QUEUE = new ArrayList<>();

	private LegacyLateGui() {
	}

	public static void queue(Consumer<GuiGraphics> draw) {
		QUEUE.add(draw);
	}

	public static void drawQueued() {
		if (QUEUE.isEmpty()) return;
		List<Consumer<GuiGraphics>> draws = List.copyOf(QUEUE);
		QUEUE.clear();
		Minecraft client = Minecraft.getInstance();
		var window = client.getWindow();
		var modelView = RenderSystem.getModelViewStack();
		RenderSystem.backupProjectionMatrix();
		modelView.pushMatrix();
		try {
			// The same projection GameRenderer uses for its own GUI pass.
			Matrix4f projection = new Matrix4f().setOrtho(0.0F, (float) (window.getWidth() / window.getGuiScale()),
				(float) (window.getHeight() / window.getGuiScale()), 0.0F, 1000.0F, 21000.0F);
			//? if >=1.21.2 {
			RenderSystem.setProjectionMatrix(projection, com.mojang.blaze3d.ProjectionType.ORTHOGRAPHIC);
			//?} else {
			RenderSystem.setProjectionMatrix(projection, com.mojang.blaze3d.vertex.VertexSorting.ORTHOGRAPHIC_Z);
			//?}
			modelView.translation(0.0F, 0.0F, -11000.0F);
			//? if <1.21.2
			RenderSystem.applyModelViewMatrix();
			//? if <1.21.5
			client.getMainRenderTarget().bindWrite(true);
			GuiGraphics graphics = new GuiGraphics(client, client.renderBuffers().bufferSource());
			GuiCompat.beginOverlay(graphics);
			for (Consumer<GuiGraphics> draw : draws) draw.accept(graphics);
			graphics.flush();
		} catch (RuntimeException e) {
			com.wwaypoints.WaypointsMod.LOGGER.warn("Could not draw over a OneClient window", e);
		} finally {
			modelView.popMatrix();
			//? if <1.21.2
			RenderSystem.applyModelViewMatrix();
			RenderSystem.restoreProjectionMatrix();
		}
	}
}
*///?}
