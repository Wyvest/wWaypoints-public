package com.wwaypoints.legacy.client;

/** 1.8.9 stand-in for Mojang's {@code Window}, from 1.8.9's display size and GUI scale. */
public final class Window {
	private final net.minecraft.client.Minecraft minecraft;

	Window(net.minecraft.client.Minecraft minecraft) {
		this.minecraft = minecraft;
	}

	private net.minecraft.client.render.Window scaled() {
		return new net.minecraft.client.render.Window(minecraft);
	}

	public int getGuiScaledWidth() {
		return scaled().getWidth();
	}

	public int getGuiScaledHeight() {
		return scaled().getHeight();
	}

	public double getGuiScale() {
		return scaled().getScale();
	}

	public int getScreenWidth() {
		return minecraft.width;
	}

	public int getScreenHeight() {
		return minecraft.height;
	}

	public int getWidth() {
		return minecraft.width;
	}

	public int getHeight() {
		return minecraft.height;
	}

	/** LWJGL 2 has no window handle; the shared code only passes it back to GLFW calls, which ignore it. */
	public long getWindow() {
		return 0L;
	}

	public long handle() {
		return 0L;
	}
}
