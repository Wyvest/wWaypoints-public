package com.wwaypoints.client.screen;

import com.wwaypoints.client.WwConfig;
import com.wwaypoints.client.WwUiScale;
import com.wwaypoints.wWaypointsClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public final class ToggleSneakConfigScreen extends Screen {
	private static final int PANEL_W = 520;
	private static final int PANEL_H = 228;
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

	private GlassyToggle sneakKeybindOverridesToggle;
	private GlassyToggle crawlIndicatorToggle;

	public ToggleSneakConfigScreen(Screen parent) {
		super(Component.literal("Toggle Sneak Improvements"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		this.clearWidgets();
		Minecraft mc = Minecraft.getInstance();
		screenScale = WwUiScale.menuScaleFactor(mc, wWaypointsClient.getConfig());
		int actualW = mc.getWindow().getGuiScaledWidth();
		int actualH = mc.getWindow().getGuiScaledHeight();
		this.width = Math.max(1, Math.round(actualW / screenScale));
		this.height = Math.max(1, Math.round(actualH / screenScale));

		panelW = Math.min(PANEL_W, Math.max(320, this.width - 24));
		panelH = Math.min(PANEL_H, Math.max(180, this.height - 24));
		panelX = (this.width - panelW) / 2;
		panelY = (this.height - panelH) / 2;

		WwConfig cfg = wWaypointsClient.getConfig();
		if (cfg == null) {
			return;
		}

		int x = panelX + PAD;
		int y = panelY + HEADER_H + PAD;
		int w = panelW - PAD * 2;

		int toggleW = 44;
		int toggleH = 14;
		int controlX = x + w - toggleW;

		sneakKeybindOverridesToggle = new GlassyToggle(
			controlX,
			y + (ROW_H - toggleH) / 2,
			toggleW,
			toggleH,
			() -> cfg.sneakKeybindOverrides,
			v -> {
				cfg.sneakKeybindOverrides = v != null && v;
				wWaypointsClient.saveConfig();
			}
		);
		addRenderableWidget(sneakKeybindOverridesToggle);
		y += ROW_H + GAP + 16;

		crawlIndicatorToggle = new GlassyToggle(
			controlX,
			y + (ROW_H - toggleH) / 2,
			toggleW,
			toggleH,
			() -> cfg.crawlToggleSneakIndicator,
			v -> {
				cfg.crawlToggleSneakIndicator = v == null || v;
				wWaypointsClient.saveConfig();
			}
		);
		addRenderableWidget(crawlIndicatorToggle);

		int doneW = 90;
		GlassyButton done = new GlassyButton(panelX + panelW - PAD - doneW, panelY + panelH - PAD - ROW_H, doneW, ROW_H, Component.literal("Done"), this::closeScreen);
		addRenderableWidget(done);
	}

	@Override
	public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float delta) {
		mouseX = (int) Math.round(mouseX / screenScale);
		mouseY = (int) Math.round(mouseY / screenScale);
		guiGraphics.pose().pushMatrix();
		guiGraphics.pose().scale(screenScale, screenScale);

		WwConfig cfg = wWaypointsClient.getConfig();
		int darkness = cfg != null ? Math.max(0, Math.min(100, cfg.menuBackgroundDarknessPercent)) : 60;
		int alpha = (int) Math.round((darkness / 100.0) * 255.0);
		guiGraphics.fill(0, 0, this.width, this.height, (alpha << 24));

		int x0 = panelX - 6;
		int y0 = panelY - 6;
		int x1 = panelX + panelW + 6;
		int y1 = panelY + panelH + 6;
		guiGraphics.fill(x0, y0, x1, y1, GlassyTheme.PANEL_BG);
		guiGraphics.renderOutline(x0, y0, x1 - x0, y1 - y0, GlassyTheme.PANEL_BORDER);
		guiGraphics.fill(x0, y0, x1, panelY + HEADER_H, GlassyTheme.PANEL_HEADER_BG);
		guiGraphics.drawCenteredString(this.font, this.title, panelX + panelW / 2, panelY + 8, GlassyTheme.TEXT);

		int x = panelX + PAD;
		int y = panelY + HEADER_H + PAD;
		int w = panelW - PAD * 2;
		int labelW = Math.max(1, w - 60);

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
			"Crawl Toggle Sneak Indicator",
			"While crawling, show a persistent \"Toggle Sneak Enabled\" indicator above the hotbar."
		);

		super.render(guiGraphics, mouseX, mouseY, delta);
		guiGraphics.pose().popMatrix();
	}

	private void drawSettingText(GuiGraphics g, int x, int y, int w, String title, String desc) {
		g.drawString(this.font, Component.literal(title), x, y + 6, GlassyTheme.TEXT, false);
		if (desc != null && !desc.isBlank()) {
			int dy = y + 20;
			var lines = this.font.split(Component.literal(desc), w);
			for (var line : lines) {
				g.drawString(this.font, line, x, dy, GlassyTheme.TEXT_SUBTLE, false);
				dy += 10;
			}
		}
	}

	@Override
	public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
		if (event != null && event.key() == GLFW.GLFW_KEY_ESCAPE) {
			closeScreen();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		if (event != null) {
			event = new net.minecraft.client.input.MouseButtonEvent(event.x() / screenScale, event.y() / screenScale, event.buttonInfo());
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
	public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
		return super.mouseScrolled(mouseX / screenScale, mouseY / screenScale, deltaX, deltaY);
	}

	@Override
	public void onClose() {
		closeScreen();
	}

	private void closeScreen() {
		Minecraft mc = Minecraft.getInstance();
		if (mc != null) {
			mc.setScreen(parent);
		}
	}
}
