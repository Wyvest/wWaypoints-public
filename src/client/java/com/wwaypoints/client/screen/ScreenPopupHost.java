package com.wwaypoints.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public final class ScreenPopupHost extends Screen {
	private static final long OPEN_ANIM_MS = 130L;
	private static boolean renderingHostedPopup;
	private static Screen openingOver;

	private final Screen parent;
	private final Screen popup;
	private final long openedAtMs = System.currentTimeMillis();

	private ScreenPopupHost(Screen parent, Screen popup) {
		super(popup != null ? popup.getTitle() : Component.empty());
		this.parent = parent;
		this.popup = popup;
	}

	public static void open(Screen parent, Screen popup) {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft == null || popup == null) {
			return;
		}
		if (parent == null) {
			minecraft.setScreen(popup);
			return;
		}
		Screen visualParent = minecraft.screen instanceof ScreenPopupHost host && host.popup == parent ? host : parent;
		openingOver = parent;
		try {
			minecraft.setScreen(new ScreenPopupHost(visualParent, popup));
		} finally {
			openingOver = null;
		}
	}

	public static void closeTo(Screen target) {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft == null) {
			return;
		}
		if (minecraft.screen instanceof ScreenPopupHost host
			&& host.parent instanceof ScreenPopupHost parentHost
			&& parentHost.popup == target) {
			minecraft.setScreen(parentHost);
			return;
		}
		minecraft.setScreen(target);
	}

	/** Closes the active hosted popup and restores its visual parent. */
	public static boolean closeCurrent() {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft == null || !(minecraft.screen instanceof ScreenPopupHost host)) {
			return false;
		}
		minecraft.setScreen(host.parent);
		return true;
	}

	public static boolean isRenderingHostedPopup() {
		return renderingHostedPopup;
	}

	/** Returns the underlying visual screen for integrations that render behind a hosted popup. */
	public static Screen visualParent(Screen screen) {
		Screen current = screen;
		while (current instanceof ScreenPopupHost host && host.parent != null) current = host.parent;
		return current;
	}

	public static boolean isOpeningOver(Screen screen) {
		return screen != null && openingOver == screen;
	}

	@Override
	protected void init() {
		if (popup != null && minecraft != null) {
			popup.init(width, height);
		}
	}

	@Override
	public void tick() {
		if (popup != null) {
			popup.tick();
		}
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		if (parent != null) {
			parent.render(graphics, -99999, -99999, delta);
		}
		if (popup == null) {
			return;
		}
		graphics.fill(0, 0, width, height, UiTheme.OVERLAY_DIM);
		boolean pushed = pushOpenPose(graphics);
		renderingHostedPopup = true;
		try {
			popup.render(graphics, mouseX, mouseY, delta);
		} finally {
			renderingHostedPopup = false;
			if (pushed) {
				graphics.pose().popMatrix();
			}
		}
	}

	private boolean pushOpenPose(GuiGraphics graphics) {
		float t = Math.min(1.0F, (System.currentTimeMillis() - openedAtMs) / (float)OPEN_ANIM_MS);
		if (t >= 1.0F) {
			return false;
		}
		float e = UiAnimations.easeOutCubic(t);
		float scale = 0.965F + 0.035F * e;
		float cx = width / 2.0F;
		float cy = height / 2.0F;
		graphics.pose().pushMatrix();
		graphics.pose().translate(cx, cy);
		graphics.pose().scale(scale, scale);
		graphics.pose().translate(-cx, -cy);
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		return popup != null && popup.keyPressed(event);
	}

	@Override
	public boolean keyReleased(KeyEvent event) {
		return popup != null && popup.keyReleased(event);
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		return popup != null && popup.charTyped(event);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		return popup != null && popup.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		return popup != null && popup.mouseReleased(event);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
		return popup != null && popup.mouseDragged(event, dragX, dragY);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
		return popup != null && popup.mouseScrolled(mouseX, mouseY, deltaX, deltaY);
	}

	@Override
	public void onClose() {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft != null) {
			closeTo(parent);
		}
	}
}
