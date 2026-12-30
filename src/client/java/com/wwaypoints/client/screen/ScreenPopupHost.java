package com.wwaypoints.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.nio.file.Path;
import java.util.List;

public final class ScreenPopupHost extends com.wwaypoints.client.compat.CompatScreen {
	private static final long OPEN_ANIM_MS = 130L;
	private static boolean renderingHostedPopup;
	private static boolean renderingVisualParent;
	private static Screen openingOver;
	private static java.util.function.UnaryOperator<Screen> parentRedirect = java.util.function.UnaryOperator.identity();

	private final Screen parent;
	private final Screen popup;
	private final long openedAtMs = System.currentTimeMillis();
	private boolean popupAttached;

	private ScreenPopupHost(Screen parent, Screen popup) {
		super(popup != null ? popup.getTitle() : Component.empty());
		this.parent = parent;
		this.popup = popup;
	}

	/**
	 * Maps a hidden controller screen to the window that is actually shown, so popups it opens
	 * draw over and return to that window (the OneClient list drives a hidden classic list).
	 */
	public static void setParentRedirect(java.util.function.UnaryOperator<Screen> redirect) {
		parentRedirect = redirect != null ? redirect : java.util.function.UnaryOperator.identity();
	}

	public static void open(Screen parent, Screen popup) {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft == null || popup == null) {
			return;
		}
		parent = parentRedirect.apply(parent);
		if (parent == null) {
			minecraft.setScreen(popup);
			return;
		}
		Screen visualParent = com.wwaypoints.client.compat.ClientScreenCompat.screen(minecraft) instanceof ScreenPopupHost host && host.popup == parent ? host : parent;
		openingOver = parent;
		try {
			// A OneClient-native replacement for the popup opens by itself, over the same parent.
			Screen routed = NativeScreenRoutes.route(popup);
			minecraft.setScreen(routed != popup ? routed : new ScreenPopupHost(visualParent, popup));
		} finally {
			openingOver = null;
		}
	}

	public static void closeTo(Screen target) {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft == null) {
			return;
		}
		target = parentRedirect.apply(target);
		if (com.wwaypoints.client.compat.ClientScreenCompat.screen(minecraft) instanceof ScreenPopupHost host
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
		if (minecraft == null || !(com.wwaypoints.client.compat.ClientScreenCompat.screen(minecraft) instanceof ScreenPopupHost host)) {
			return false;
		}
		minecraft.setScreen(host.parent);
		return true;
	}

	public static boolean isRenderingHostedPopup() {
		return renderingHostedPopup;
	}

	/** Renders a popup whose visual parent and backdrop are supplied by its host. */
	public static void renderHostedContent(Screen popup, GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		boolean previous = renderingHostedPopup;
		renderingHostedPopup = true;
		try {
			com.wwaypoints.client.compat.GuiCompat.renderScreen(popup, graphics, mouseX, mouseY, delta);
		} finally {
			renderingHostedPopup = previous;
		}
	}

	static boolean isRenderingVisualParent() {
		return renderingVisualParent;
	}

	/** Returns the underlying visual screen for integrations that render behind a hosted popup. */
	public static Screen visualParent(Screen screen) {
		Screen current = screen;
		while (current instanceof ScreenPopupHost host && host.parent != null) current = host.parent;
		return current;
	}

	/** The input/render coordinate space belongs to the innermost popup, not its host. */
	static Screen activeContent(Screen screen) {
		Screen current = screen;
		while (current instanceof ScreenPopupHost host && host.popup != null) current = host.popup;
		return current;
	}

	public static boolean isOpeningOver(Screen screen) {
		return screen != null && openingOver == screen;
	}

	/** True while the screen is shown, also underneath popups opened from it, such as its own confirmation. */
	static boolean isShowing(Screen screen) {
		Screen current = com.wwaypoints.client.compat.ClientScreenCompat.screen(Minecraft.getInstance());
		while (current instanceof ScreenPopupHost host) {
			if (host.popup == screen) return true;
			current = host.parent;
		}
		return current == screen;
	}

	static boolean isActive(Screen screen) {
		Minecraft client = Minecraft.getInstance();
		if (client == null) return false;
		Screen current = com.wwaypoints.client.compat.ClientScreenCompat.screen(client);
		return current == screen || current instanceof ScreenPopupHost host && host.popup == screen;
	}

	@Override
	protected void init() {
		if (popup != null && minecraft != null) {
			//? if >=1.21.11 {
			popup.init(width, height);
			//?} else
			//popup.init(minecraft, width, height);
		}
	}

	@Override
	//? if >=1.21.11 {
	public void resize(int width, int height) {
		// Vanilla only resizes the active screen; keep every visible parent in sync.
		if (parent != null) parent.resize(width, height);
		super.resize(width, height);
	}
	//?} else {
	/*public void resize(Minecraft minecraft, int width, int height) {
		if (parent != null) parent.resize(minecraft, width, height);
		super.resize(minecraft, width, height);
	}
	*///?}

	@Override
	public void tick() {
		if (popup != null) {
			popup.tick();
		}
	}

	@Override
	public void added() {
		super.added();
		if (popup != null && !popupAttached) {
			popup.added();
			popupAttached = true;
		}
	}

	@Override
	public void removed() {
		super.removed();
		if (popupAttached && !isOpeningOver(popup)) {
			popup.removed();
			popupAttached = false;
		}
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		if (parent != null) {
			boolean previousVisualParentPass = renderingVisualParent;
			renderingVisualParent = true;
			try {
				com.wwaypoints.client.compat.GuiCompat.renderScreen(parent, graphics, -99999, -99999, delta);
			} finally {
				renderingVisualParent = previousVisualParentPass;
			}
		}
		if (popup == null) {
			return;
		}
		com.wwaypoints.client.compat.GuiCompat.beginOverlay(graphics);
		graphics.fill(0, 0, width, height, UiTheme.OVERLAY_DIM);
		boolean pushed = pushOpenPose(graphics);
		try {
			renderHostedContent(popup, graphics, mouseX, mouseY, delta);
		} finally {
			if (pushed) {
				com.wwaypoints.client.compat.GuiCompat.pose(graphics).popMatrix();
			}
		}
		MembershipCelebrationOverlay.render(this, graphics);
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
		com.wwaypoints.client.compat.GuiCompat.pose(graphics).pushMatrix();
		com.wwaypoints.client.compat.GuiCompat.pose(graphics).translate(cx, cy);
		com.wwaypoints.client.compat.GuiCompat.pose(graphics).scale(scale, scale);
		com.wwaypoints.client.compat.GuiCompat.pose(graphics).translate(-cx, -cy);
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		return com.wwaypoints.client.compat.InputCompat.keyPressed(popup, event);
	}

	@Override
	public boolean keyReleased(KeyEvent event) {
		return com.wwaypoints.client.compat.InputCompat.keyReleased(popup, event);
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		return com.wwaypoints.client.compat.InputCompat.charTyped(popup, event);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		return com.wwaypoints.client.compat.InputCompat.mouseClicked(popup, event, doubleClick);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		return com.wwaypoints.client.compat.InputCompat.mouseReleased(popup, event);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
		return com.wwaypoints.client.compat.InputCompat.mouseDragged(popup, event, dragX, dragY);
	}

	@Override
	public boolean mouseScrolled(
		double mouseX,
		double mouseY,
		//? if >=1.20.2
		double deltaX,
		double deltaY
	) {
		//? if <1.20.2
		//double deltaX = 0.0;
		//? if >=1.20.2 {
		return popup != null && popup.mouseScrolled(mouseX, mouseY, deltaX, deltaY);
		//?} else {
		/*return popup != null && popup.mouseScrolled(mouseX, mouseY, deltaY);
		*///?}
	}

	/** The window only tells the active screen about dropped files. The visible parent must not import them too. */
	@Override
	public void onFilesDrop(List<Path> paths) {
		if (popup != null) popup.onFilesDrop(paths);
	}

	@Override
	public void onClose() {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft != null) {
			closeTo(parent);
		}
	}
}
