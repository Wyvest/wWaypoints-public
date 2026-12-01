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

	private static final int POPUP_SHADOW = 0x30000000;
	private static final int POPUP_PANEL_BG = 0xFF101010;
	private static final int POPUP_HEADER_BG = 0xFF202020;
	private static final int HOLD_BG = 0xFF3A2020;
	private static final int HOLD_PROGRESS_BG = 0xFF202020;
	private static final int HOLD_PROGRESS_FILL = 0xFF7A2626;
	private static final int CANCEL_BG = 0xFF141414;
	private static final int CANCEL_BG_HOVER = 0xFF202020;
	private boolean open;
	private final SettingsResetHold hold = new SettingsResetHold();
	private boolean settingsOnly;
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
		settingsOnly = false;
		hold.cancel();
	}

	void openSettings() {
		open();
		settingsOnly = true;
	}

	void close() {
		open = false;
		hold.cancel();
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
			hold.start(now());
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
			hold.cancel();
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
		if (hold.isHolding() && (!net.minecraft.client.Minecraft.getInstance().isWindowActive()
			|| !contains(holdX, holdY, holdW, holdH, mouseX, mouseY))) {
			hold.cancel();
		}
		float holdProgress = hold.progress(now());
		if (hold.complete(now())) {
			confirm(screen);
			return;
		}

		com.wwaypoints.client.compat.GuiCompat.beginOverlay(graphics);
		graphics.fill(0, 0, screen.width, screen.height, UiTheme.overlayDim());
		graphics.fill(panelX - 6, panelY - 6, panelX + panelW + 6, panelY + panelH + 6, POPUP_SHADOW);
		graphics.fill(panelX, panelY, panelX + panelW, panelY + panelH, POPUP_PANEL_BG);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(graphics, panelX, panelY, panelW, panelH, UiTheme.panelBorder());
		graphics.fill(panelX, panelY, panelX + panelW, panelY + 24, POPUP_HEADER_BG);
		graphics.drawCenteredString(screen.screenFont(), Component.literal(settingsOnly ? "Reset All Settings" : "Factory Reset wWaypoints"), panelX + panelW / 2, panelY + 8, UiTheme.text());

		int textX = panelX + 10;
		int textW = panelW - 20;
		int y = panelY + 34;
		graphics.drawString(screen.screenFont(), Component.literal("This cannot be undone.").withStyle(ChatFormatting.RED), textX, y, 0xFFFF7A7A, false);
		y += 16;
		y = drawWrapped(screen, graphics, settingsOnly ? SettingsResetDescription.SETTINGS + " " + SettingsResetDescription.PRESERVED : "All wWaypoints save data, settings, presets, templates, pinned icons, custom icons, backups, and legacy wWaypoints files will be deleted.", textX, y, textW, UiTheme.textMuted());
		y += 8;
		drawWrapped(screen, graphics, "Hold the red button for 3 seconds to confirm. Releasing early cancels the countdown.", textX, y, textW, UiTheme.textSubtle());
		renderHoldProgress(graphics, holdProgress);
		renderHoldButton(screen, graphics, mouseX, mouseY, holdProgress);
		renderCancelButton(screen, graphics, mouseX, mouseY);
	}

	private void layout(SettingsScreen screen) {
		panelW = Math.min(360, Math.max(260, screen.width - 24));
		panelH = 234;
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
		if (!hold.isHolding()) {
			return;
		}
		graphics.fill(holdX, holdY - 8, holdX + holdW, holdY - 5, HOLD_PROGRESS_BG);
		graphics.fill(holdX, holdY - 8, holdX + Math.round(holdW * progress), holdY - 5, 0xFFFF4D4D);
	}

	private void renderHoldButton(SettingsScreen screen, GuiGraphics graphics, int mouseX, int mouseY, float progress) {
		boolean hover = contains(holdX, holdY, holdW, holdH, mouseX, mouseY);
		graphics.fill(holdX, holdY, holdX + holdW, holdY + holdH, HOLD_BG);
		if (hold.isHolding()) {
			graphics.fill(holdX + 1, holdY + 1, holdX + 1 + Math.round((holdW - 2) * progress), holdY + holdH - 1, HOLD_PROGRESS_FILL);
		}
		com.wwaypoints.client.compat.GuiCompat.renderOutline(graphics, holdX, holdY, holdW, holdH, hold.isHolding() || hover ? 0xFFFF7A7A : 0x80FF6B6B);
		String label = hold.isHolding()
			? String.format(java.util.Locale.ROOT, "Keep holding %.1fs", Math.max(0.0F, hold.remainingMs(now()) / 1000.0F))
			: settingsOnly ? "Hold 3s to Reset Settings" : "Hold 3s to Factory Reset";
		graphics.drawCenteredString(screen.screenFont(), Component.literal(label), holdX + holdW / 2, holdY + 6, 0xFFFFE0E0);
	}

	private void renderCancelButton(SettingsScreen screen, GuiGraphics graphics, int mouseX, int mouseY) {
		boolean hover = contains(cancelX, cancelY, cancelW, cancelH, mouseX, mouseY);
		graphics.fill(cancelX, cancelY, cancelX + cancelW, cancelY + cancelH, hover ? CANCEL_BG_HOVER : CANCEL_BG);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(graphics, cancelX, cancelY, cancelW, cancelH, hover ? UiTheme.controlBorderHover() : UiTheme.controlBorder());
		graphics.drawCenteredString(screen.screenFont(), Component.literal("Cancel"), cancelX + cancelW / 2, cancelY + 6, UiTheme.text());
	}

	private static long now() {
		return System.nanoTime() / 1_000_000L;
	}

	private void confirm(SettingsScreen screen) {
		if (settingsOnly) {
			WaypointsClient.resetConfigToDefaults();
			close();
			screen.init();
			screen.showStatus(Component.literal("Settings reset to defaults. Saved data kept."), ChatFormatting.GREEN);
			return;
		}
		FactoryResetService.Result result = FactoryResetService.deleteAllPersistentData();
		if (result.success()) {
			WaypointsClient.waypointManager.clearAll();
			WaypointMenuContextService.clearAll();
			WaypointTemplates.clearNoSave();
			WaypointsClient.resetConfigToDefaults();
			FactoryResetService.restoreShippingLabelDefaults(WaypointsClient.getConfig());
			close();
			screen.page = SettingsScreen.Page.IMPORT;
			screen.importSubTab = 0;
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
