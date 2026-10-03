package com.wwaypoints.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.UiScale;
import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ServerFeaturePolicy;
import com.wwaypoints.protocol.WaypointsFeature;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;
import java.util.List;

public final class ToggleSneakConfigScreen extends com.wwaypoints.client.compat.CompatScreen {
	private static final int PANEL_W = 520;
	private static final int PANEL_H = 420;
	private static final int HEADER_H = 24;
	private static final int PAD = 12;
	private static final int ROW_H = 20;
	private static final int GAP = 10;

	private final Screen parent;
	private float screenScale = 1.0f;

	private int panelX;
	private int panelY;
	private int panelW;
	private int panelH;

	private UiToggle staySneakedInContainersToggle;
	private UiToggle betterSneakInteractionsToggle;
	private UiToggle sneakKeybindOverridesToggle;
	private UiDropdown<ModConfig.ToggleSneakIndicatorMode> toggleSneakIndicatorDropdown;
	private UiButton toggleSneakKeybindButton;
	private boolean capturingToggleSneakKeybind;

	public ToggleSneakConfigScreen(Screen parent) {
		super(Component.literal("Toggle Sneak Options"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		this.clearWidgets();
		Minecraft mc = Minecraft.getInstance();
		screenScale = UiScale.menuScaleFactor(mc, WaypointsClient.getConfig());
		int actualW = mc.getWindow().getGuiScaledWidth();
		int actualH = mc.getWindow().getGuiScaledHeight();
		this.width = Math.max(1, Math.round(actualW / screenScale));
		this.height = Math.max(1, Math.round(actualH / screenScale));

		panelW = Math.min(PANEL_W, Math.max(320, this.width - 24));
		panelH = Math.min(PANEL_H, Math.max(180, this.height - 24));
		panelX = (this.width - panelW) / 2;
		panelY = (this.height - panelH) / 2;

		ModConfig cfg = WaypointsClient.getConfig();
		if (cfg == null) {
			return;
		}

		int x = panelX + PAD;
		int y = panelY + HEADER_H + PAD;
		int w = panelW - PAD * 2;

		int toggleW = 44;
		int toggleH = 14;
		int buttonW = 120;
		int controlW = Math.max(toggleW, buttonW);
		int controlX = x + w - controlW;
		int toggleX = controlX + controlW - toggleW;

		staySneakedInContainersToggle = new UiToggle(
			toggleX,
			y + (ROW_H - toggleH) / 2,
			toggleW,
			toggleH,
			() -> com.wwaypoints.client.ToggleSneakService.staySneakedInContainersEnabled(cfg),
			v -> {
				cfg.toggleSneakStaySneakedInContainers = v != null && v;
				WaypointsClient.saveConfig();
			}
		);
		addRenderableWidget(staySneakedInContainersToggle);
		y += ROW_H + GAP + 16;

		betterSneakInteractionsToggle = new UiToggle(
			toggleX,
			y + (ROW_H - toggleH) / 2,
			toggleW,
			toggleH,
			() -> com.wwaypoints.client.ToggleSneakService.betterInteractionsEnabled(cfg),
			v -> {
				cfg.toggleSneakBetterInteractions = v != null && v;
				WaypointsClient.saveConfig();
			}
		);
		addRenderableWidget(betterSneakInteractionsToggle);
		y += ROW_H + GAP + 16;

		sneakKeybindOverridesToggle = new UiToggle(
			toggleX,
			y + (ROW_H - toggleH) / 2,
			toggleW,
			toggleH,
			() -> com.wwaypoints.client.ToggleSneakService.keybindOverridesEnabled(cfg),
			v -> {
				cfg.sneakKeybindOverrides = v != null && v;
				WaypointsClient.saveConfig();
			}
		);
		addRenderableWidget(sneakKeybindOverridesToggle);
		y += ROW_H + GAP + 16;

		toggleSneakIndicatorDropdown = new UiDropdown<>(
			controlX,
			y,
			controlW,
			ROW_H,
			List.of(ModConfig.ToggleSneakIndicatorMode.OFF, ModConfig.ToggleSneakIndicatorMode.WHEN_CRAWLING, ModConfig.ToggleSneakIndicatorMode.ALWAYS),
			cfg.toggleSneakIndicatorMode != null ? cfg.toggleSneakIndicatorMode : ModConfig.ToggleSneakIndicatorMode.OFF,
			ToggleSneakConfigScreen::indicatorLabel,
			v -> {
				cfg.toggleSneakIndicatorMode = v != null ? v : ModConfig.ToggleSneakIndicatorMode.OFF;
				cfg.crawlToggleSneakIndicator = cfg.toggleSneakIndicatorMode != ModConfig.ToggleSneakIndicatorMode.OFF;
				WaypointsClient.saveConfig();
			}
		);
		addRenderableWidget(toggleSneakIndicatorDropdown);
		y += ROW_H + GAP + 16;

		toggleSneakKeybindButton = new UiButton(
			controlX,
			y,
			controlW,
			ROW_H,
			toggleSneakKeybindLabel(),
			this::beginToggleSneakKeybindCapture
		);
		addRenderableWidget(toggleSneakKeybindButton);

		int doneW = 90;
		UiButton done = new UiButton(panelX + panelW - PAD - doneW, panelY + panelH - PAD - ROW_H, doneW, ROW_H, Component.literal("Done"), this::closeScreen);
		addRenderableWidget(done);
		updatePolicyControls();
	}

	@Override
	public void tick() {
		super.tick();
		updatePolicyControls();
	}

	private void updatePolicyControls() {
		if (staySneakedInContainersToggle == null) return;
		boolean extras = ServerFeaturePolicy.allows(WaypointsFeature.SNEAK_MODIFICATIONS);
		staySneakedInContainersToggle.active = extras;
		betterSneakInteractionsToggle.active = extras;
		sneakKeybindOverridesToggle.active = extras;
		toggleSneakIndicatorDropdown.active = ServerFeaturePolicy.allowsMod();
		toggleSneakKeybindButton.active = ServerFeaturePolicy.allowsMod();
	}

	@Override
	public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float delta) {
		mouseX = (int) Math.round(mouseX / screenScale);
		mouseY = (int) Math.round(mouseY / screenScale);
		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).pushMatrix();
		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).scale(screenScale, screenScale);

		ModConfig cfg = WaypointsClient.getConfig();
		int darkness = UiConfigValues.menuBackgroundDarknessPercent(cfg, 60);
		int alpha = (int) Math.round((darkness / 100.0) * 255.0);
		if (!ScreenPopupHost.isRenderingHostedPopup()) {
			guiGraphics.fill(0, 0, this.width, this.height, (alpha << 24));
		}

		int x0 = panelX - 6;
		int y0 = panelY - 6;
		int x1 = panelX + panelW + 6;
		int y1 = panelY + panelH + 6;
		guiGraphics.fill(x0, y0, x1, y1,
			ScreenPopupHost.isRenderingHostedPopup() ? UiTheme.POPUP_PANEL_BG : UiTheme.PANEL_BG);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(guiGraphics, x0, y0, x1 - x0, y1 - y0, UiTheme.PANEL_BORDER);
		guiGraphics.fill(x0, y0, x1, panelY + HEADER_H,
			ScreenPopupHost.isRenderingHostedPopup() ? UiTheme.POPUP_HEADER_BG : UiTheme.PANEL_HEADER_BG);
		guiGraphics.drawCenteredString(this.font, this.title, panelX + panelW / 2, panelY + 8, UiTheme.TEXT);

		int x = panelX + PAD;
		int y = panelY + HEADER_H + PAD;
		int w = panelW - PAD * 2;
		int labelW = Math.max(1, w - 132);

		drawSettingText(
			guiGraphics,
			x,
			y,
			labelW,
			"Stay Sneaked in Containers",
			"Keeps Toggle Sneak active while inventory and container screens are open."
		);
		y += ROW_H + GAP + 16;

		drawSettingText(
			guiGraphics,
			x,
			y,
			labelW,
			"Better Sneak Interactions",
			"Lets container clicks work with items in hand and waterlogs slabs while toggle-sneaking."
		);
		y += ROW_H + GAP + 16;

		drawSettingText(
			guiGraphics,
			x,
			y,
			labelW,
			"Sneak Keybind Overrides",
			"While Toggle Sneak is enabled, tapping Sneak will cancel Toggle Sneak when you release it."
		);
		y += ROW_H + GAP + 16;

		drawSettingText(
			guiGraphics,
			x,
			y,
			labelW,
			"Toggle Sneak Indicator",
			"Show a persistent \"Toggle Sneak Enabled\" indicator above the hotbar."
		);
		y += ROW_H + GAP + 16;

		drawSettingText(
			guiGraphics,
			x,
			y,
			labelW,
			"Toggle Sneak Keybind",
			"Changes the key used to toggle sneak on or off. Press Esc while rebinding to clear it."
		);

		super.render(guiGraphics, mouseX, mouseY, delta);
		UiDropdown.renderGlobalMenu(guiGraphics, mouseX, mouseY);
		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).popMatrix();
	}

	private void drawSettingText(GuiGraphics g, int x, int y, int w, String title, String desc) {
		g.drawString(this.font, Component.literal(title), x, y + 6, UiTheme.TEXT, false);
		if (desc != null && !desc.isBlank()) {
			int dy = y + 20;
			var lines = this.font.split(Component.literal(desc), w);
			for (var line : lines) {
				g.drawString(this.font, line, x, dy, UiTheme.TEXT_SUBTLE, false);
				dy += 10;
			}
		}
	}

	@Override
	public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
		if (event != null && event.key() == GLFW.GLFW_KEY_ESCAPE && UiDropdown.isAnyMenuOpen()) {
			UiDropdown.closeAnyMenu();
			return true;
		}
		if (capturingToggleSneakKeybind) {
			if (event != null && event.key() == GLFW.GLFW_KEY_ESCAPE) {
				WaypointsClient.rebindKeyMapping(WaypointsClient.getToggleSneakKey(), null);
				stopToggleSneakKeybindCapture();
				return true;
			}
			var key = WaypointsClient.resolveInputKey(event);
			if (key != null) {
				WaypointsClient.rebindKeyMapping(WaypointsClient.getToggleSneakKey(), key);
				stopToggleSneakKeybindCapture();
				return true;
			}
			return true;
		}
		if (event != null && event.key() == GLFW.GLFW_KEY_ESCAPE) {
			closeScreen();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean keyReleased(net.minecraft.client.input.KeyEvent event) {
		if (capturingToggleSneakKeybind) {
			var key = WaypointsClient.resolveInputKey(event);
			if (key != null) {
				WaypointsClient.rebindKeyMapping(WaypointsClient.getToggleSneakKey(), key);
				stopToggleSneakKeybindCapture();
				return true;
			}
			return true;
		}
		return super.keyReleased(event);
	}

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		if (event != null) {
			event = new net.minecraft.client.input.MouseButtonEvent(event.x() / screenScale, event.y() / screenScale, event.buttonInfo());
		}
		if (UiDropdown.handleGlobalClick(event)) {
			return true;
		}
		if (capturingToggleSneakKeybind && event != null) {
			WaypointsClient.rebindKeyMapping(WaypointsClient.getToggleSneakKey(), InputConstants.Type.MOUSE.getOrCreate(event.button()));
			stopToggleSneakKeybindCapture();
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dragX, double dragY) {
		if (event != null) {
			event = new net.minecraft.client.input.MouseButtonEvent(event.x() / screenScale, event.y() / screenScale, event.buttonInfo());
		}
		return super.mouseDragged(event, dragX / screenScale, dragY / screenScale);
	}

	@Override
	public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
		if (event != null) {
			event = new net.minecraft.client.input.MouseButtonEvent(event.x() / screenScale, event.y() / screenScale, event.buttonInfo());
		}
		return super.mouseReleased(event);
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
		if (UiDropdown.handleGlobalScroll(mouseX / screenScale, mouseY / screenScale, deltaY)) {
			return true;
		}
		//? if >=1.20.2 {
		return super.mouseScrolled(mouseX / screenScale, mouseY / screenScale, deltaX, deltaY);
		//?} else {
		/*return super.mouseScrolled(mouseX / screenScale, mouseY / screenScale, deltaY);
		*///?}
	}

	@Override
	public void onClose() {
		closeScreen();
	}

	private void closeScreen() {
		Minecraft mc = Minecraft.getInstance();
		if (mc != null) {
			ScreenPopupHost.closeTo(parent);
		}
	}

	private void beginToggleSneakKeybindCapture() {
		this.setFocused(null);
		capturingToggleSneakKeybind = true;
		if (toggleSneakKeybindButton != null) {
			toggleSneakKeybindButton.setMessage(toggleSneakKeybindLabel());
		}
	}

	private void stopToggleSneakKeybindCapture() {
		capturingToggleSneakKeybind = false;
		if (toggleSneakKeybindButton != null) {
			toggleSneakKeybindButton.setMessage(toggleSneakKeybindLabel());
		}
	}

	private Component toggleSneakKeybindLabel() {
		if (capturingToggleSneakKeybind) {
			return Component.literal("> Press key <");
		}
		return WaypointsClient.getKeybindDisplayLabel(WaypointsClient.getToggleSneakKey());
	}

	private static String indicatorLabel(ModConfig.ToggleSneakIndicatorMode mode) {
		return switch (mode != null ? mode : ModConfig.ToggleSneakIndicatorMode.OFF) {
			case OFF -> "Off";
			case WHEN_CRAWLING -> "When Crawling";
			case ALWAYS -> "Always";
		};
	}
}
