package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.FactoryResetService;
import com.wwaypoints.client.WaypointMenuContextService;
import com.wwaypoints.client.WaypointTemplates;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.lwjgl.glfw.GLFW;

import java.util.List;

final class SettingsFactoryResetPopup {
	private static final long HOLD_MS = 10_000L;
	private static final int POPUP_SHADOW = 0x30000000;
	private static final int POPUP_PANEL_BG = 0xFF101010;
	private static final int POPUP_HEADER_BG = 0xFF202020;
	private static final int HOLD_BG = 0xFF3A2020;
	private static final int HOLD_PROGRESS_BG = 0xFF202020;
	private static final int HOLD_PROGRESS_FILL = 0xFF7A2626;
	private static final int CANCEL_BG = 0xFF141414;
	private static final int CANCEL_BG_HOVER = 0xFF202020;
	private boolean open;
	private boolean holding;
	private boolean completed;
	private long holdStartedMs;
	private int panelX;
	private int panelY;
	private int panelW;
	private int panelH;
	private int holdX;
	private int holdY;
	private int holdW;
	private int holdH;
	private int cancelX;
	private int cancelY;
	private int cancelW;
	private int cancelH;

	boolean isOpen() {
		return open;
	}

	void open() {
		open = true;
		holding = false;
		completed = false;
	}

	void close() {
		open = false;
		holding = false;
		completed = false;
	}

	boolean keyPressed(KeyEvent event) {
		if (!open) {
			return false;
		}
		if (event != null && event.key() == GLFW.GLFW_KEY_ESCAPE) {
			close();
		}
		return true;
	}

	boolean mouseClicked(SettingsScreen screen, MouseButtonEvent event) {
		if (!open || event == null) {
			return false;
		}
		MouseButtonEvent scaled = SettingsScaleAnimation.scaleMouseEvent(screen, event);
		if (scaled.button() != 0) {
			return true;
		}
		if (contains(holdX, holdY, holdW, holdH, scaled.x(), scaled.y())) {
			holding = true;
			completed = false;
			holdStartedMs = System.currentTimeMillis();
			return true;
		}
		if (contains(cancelX, cancelY, cancelW, cancelH, scaled.x(), scaled.y())) {
			close();
			return true;
		}
		return true;
	}

	boolean mouseReleased(SettingsScreen screen, MouseButtonEvent event) {
		if (!open) {
			return false;
		}
		if (event != null && event.button() == 0) {
			holding = false;
		}
		return true;
	}

	boolean mouseScrolled() {
		return open;
	}

	void render(SettingsScreen screen, GuiGraphics graphics, int mouseX, int mouseY) {
		if (!open) {
			return;
		}
		layout(screen);
		if (holding && !contains(holdX, holdY, holdW, holdH, mouseX, mouseY)) {
			holding = false;
		}
		float holdProgress = progress();
		if (holding && holdProgress >= 1.0F && !completed) {
			completed = true;
			holding = false;
			confirm(screen);
			return;
		}

		com.wwaypoints.client.compat.GuiCompat.beginOverlay(graphics);
		graphics.fill(0, 0, screen.width, screen.height, UiTheme.OVERLAY_DIM);
		graphics.fill(panelX - 6, panelY - 6, panelX + panelW + 6, panelY + panelH + 6, POPUP_SHADOW);
		graphics.fill(panelX, panelY, panelX + panelW, panelY + panelH, POPUP_PANEL_BG);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(graphics, panelX, panelY, panelW, panelH, UiTheme.PANEL_BORDER);
		graphics.fill(panelX, panelY, panelX + panelW, panelY + 24, POPUP_HEADER_BG);
		graphics.drawCenteredString(screen.screenFont(), Component.literal("Factory Reset wWaypoints"), panelX + panelW / 2, panelY + 8, UiTheme.TEXT);

		int textX = panelX + 10;
		int textW = panelW - 20;
		int y = panelY + 34;
		graphics.drawString(screen.screenFont(), Component.literal("This cannot be undone.").withStyle(ChatFormatting.RED), textX, y, 0xFFFF7A7A, false);
		y += 16;
		y = drawWrapped(screen, graphics, "All wWaypoints save data, settings, presets, templates, pinned icons, custom icons, backups, and legacy wWaypoints files will be deleted.", textX, y, textW, UiTheme.TEXT_MUTED);
		y += 8;
		drawWrapped(screen, graphics, "Hold the red button for 10 seconds to confirm the factory reset.", textX, y, textW, UiTheme.TEXT_SUBTLE);
		renderHoldProgress(graphics, holdProgress);
		renderHoldButton(screen, graphics, mouseX, mouseY, holdProgress);
		renderCancelButton(screen, graphics, mouseX, mouseY);
	}

	private void layout(SettingsScreen screen) {
		panelW = Math.min(360, Math.max(260, screen.width - 24));
		panelH = 202;
		panelX = (screen.width - panelW) / 2;
		panelY = (screen.height - panelH) / 2;
		holdW = Math.min(250, panelW - 20);
		holdH = 20;
		holdX = panelX + (panelW - holdW) / 2;
		holdY = panelY + panelH - 10 - holdH * 2 - 6;
		cancelW = holdW;
		cancelH = holdH;
		cancelX = holdX;
		cancelY = holdY + holdH + 6;
	}

	private int drawWrapped(SettingsScreen screen, GuiGraphics graphics, String text, int x, int y, int width, int color) {
		List<FormattedCharSequence> lines = screen.screenFont().split(Component.literal(text), width);
		for (FormattedCharSequence line : lines) {
			graphics.drawString(screen.screenFont(), line, x, y, color, false);
			y += screen.screenFont().lineHeight + 2;
		}
		return y;
	}

	private void renderHoldProgress(GuiGraphics graphics, float progress) {
		if (!holding) {
			return;
		}
		graphics.fill(holdX, holdY - 8, holdX + holdW, holdY - 5, HOLD_PROGRESS_BG);
		graphics.fill(holdX, holdY - 8, holdX + Math.round(holdW * progress), holdY - 5, 0xFFFF4D4D);
	}

	private void renderHoldButton(SettingsScreen screen, GuiGraphics graphics, int mouseX, int mouseY, float progress) {
		boolean hover = contains(holdX, holdY, holdW, holdH, mouseX, mouseY);
		graphics.fill(holdX, holdY, holdX + holdW, holdY + holdH, HOLD_BG);
		if (holding) {
			graphics.fill(holdX + 1, holdY + 1, holdX + 1 + Math.round((holdW - 2) * progress), holdY + holdH - 1, HOLD_PROGRESS_FILL);
		}
		com.wwaypoints.client.compat.GuiCompat.renderOutline(graphics, holdX, holdY, holdW, holdH, holding || hover ? 0xFFFF7A7A : 0x80FF6B6B);
		String label = holding
			? String.format(java.util.Locale.ROOT, "Keep holding %.1fs", Math.max(0.0F, (HOLD_MS - (System.currentTimeMillis() - holdStartedMs)) / 1000.0F))
			: "Hold 10s to Factory Reset";
		graphics.drawCenteredString(screen.screenFont(), Component.literal(label), holdX + holdW / 2, holdY + 6, 0xFFFFE0E0);
	}

	private void renderCancelButton(SettingsScreen screen, GuiGraphics graphics, int mouseX, int mouseY) {
		boolean hover = contains(cancelX, cancelY, cancelW, cancelH, mouseX, mouseY);
		graphics.fill(cancelX, cancelY, cancelX + cancelW, cancelY + cancelH, hover ? CANCEL_BG_HOVER : CANCEL_BG);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(graphics, cancelX, cancelY, cancelW, cancelH, hover ? UiTheme.CONTROL_BORDER_HOVER : UiTheme.CONTROL_BORDER);
		graphics.drawCenteredString(screen.screenFont(), Component.literal("Cancel"), cancelX + cancelW / 2, cancelY + 6, UiTheme.TEXT);
	}

	private float progress() {
		if (!holding) {
			return 0.0F;
		}
		return Math.min(1.0F, (System.currentTimeMillis() - holdStartedMs) / (float)HOLD_MS);
	}

	private void confirm(SettingsScreen screen) {
		FactoryResetService.Result result = FactoryResetService.deleteAllPersistentData();
		if (result.success()) {
			WaypointsClient.waypointManager.clearAll();
			WaypointMenuContextService.clearAll();
			WaypointTemplates.clearNoSave();
			WaypointsClient.resetConfigToDefaults();
			FactoryResetService.restoreShippingLabelDefaults(WaypointsClient.getConfig());
			close();
			screen.page = SettingsScreen.Page.IMPORT;
			screen.importSubTab = 1;
			screen.init();
			screen.showStatus(Component.literal("Factory reset complete."), ChatFormatting.GREEN);
			WaypointsClient.toast("Factory reset complete.");
		} else {
			close();
			screen.showStatus(Component.literal("Factory reset incomplete: " + result.failedPaths().size() + " file(s) could not be deleted."), ChatFormatting.RED);
			WaypointsClient.toast("Factory reset incomplete because file cleanup failed.");
		}
	}

	private static boolean contains(int x, int y, int w, int h, double mouseX, double mouseY) {
		return mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
	}
}
