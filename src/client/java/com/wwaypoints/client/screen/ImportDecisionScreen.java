package com.wwaypoints.client.screen;

import com.wwaypoints.client.UiScale;
import com.wwaypoints.WaypointsClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.List;

final class ImportDecisionScreen extends com.wwaypoints.client.compat.CompatScreen {
	record Choice(String label, Runnable action, boolean emphasized) {
	}

	private final Screen parent;
	private final String message;
	private final List<Choice> primaryChoices;
	private final Choice cancelChoice;
	private final int dialogHeight;
	private float screenScale = 1.0f;

	ImportDecisionScreen(
		Screen parent,
		String message,
		List<Choice> primaryChoices,
		Choice cancelChoice,
		int dialogHeight
	) {
		super(Component.literal("wWaypoints"));
		this.parent = parent;
		this.message = message != null ? message : "";
		this.primaryChoices = primaryChoices != null ? List.copyOf(primaryChoices) : List.of();
		this.cancelChoice = cancelChoice;
		this.dialogHeight = dialogHeight;
	}

	static ImportDecisionScreen confirm(Screen parent, String message, Runnable onConfirm, Runnable onCancel) {
		return new ImportDecisionScreen(
			parent,
			message,
			List.of(new Choice("Import", onConfirm, true)),
			new Choice("Cancel", onCancel, false),
			140
		);
	}

	static ImportDecisionScreen choose(
		Screen parent,
		String message,
		String leftLabel,
		String rightLabel,
		Runnable onLeft,
		Runnable onRight,
		String cancelLabel,
		Runnable onCancel
	) {
		return new ImportDecisionScreen(
			parent,
			message,
			List.of(
				new Choice(leftLabel != null ? leftLabel : "Left", onLeft, true),
				new Choice(rightLabel != null ? rightLabel : "Right", onRight, true)
			),
			new Choice(cancelLabel != null ? cancelLabel : "Cancel", onCancel, false),
			150
		);
	}

	@Override
	protected void init() {
		clearWidgets();
		Minecraft minecraft = Minecraft.getInstance();
		screenScale = UiScale.menuScaleFactor(minecraft, WaypointsClient.getConfig());
		width = Math.max(1, Math.round(minecraft.getWindow().getGuiScaledWidth() / screenScale));
		height = Math.max(1, Math.round(minecraft.getWindow().getGuiScaledHeight() / screenScale));

		int panelWidth = Math.min(width - 24, 520);
		int panelX = (width - panelWidth) / 2;
		int panelY = (height - dialogHeight) / 2;
		int padding = 14;
		int rowHeight = 20;
		int gap = 8;
		int primaryY = panelY + (primaryChoices.size() > 1 ? 78 : 86);
		int columns = primaryChoices.size() == 1 && cancelChoice != null ? 2 : Math.max(1, primaryChoices.size());
		int choiceWidth = Math.max(80, (panelWidth - padding * 2 - gap * (columns - 1)) / columns);
		for (int i = 0; i < primaryChoices.size(); i++) {
			Choice choice = primaryChoices.get(i);
			int x = panelX + padding + i * (choiceWidth + gap);
			addRenderableWidget(new UiButton(
				x,
				primaryY,
				choiceWidth,
				rowHeight,
				Component.literal(choice.label()),
				() -> run(choice),
				choice.emphasized()
			));
		}
		if (cancelChoice != null) {
			if (primaryChoices.size() == 1) {
				int x = panelX + padding + choiceWidth + gap;
				addRenderableWidget(new UiButton(x, primaryY, choiceWidth, rowHeight, Component.literal(cancelChoice.label()), this::cancel));
			} else {
				addRenderableWidget(new UiButton(
					panelX + padding,
					primaryY + rowHeight + 10,
					panelWidth - padding * 2,
					rowHeight,
					Component.literal(cancelChoice.label()),
					this::cancel
				));
			}
		}
	}

	private void cancel() {
		if (cancelChoice != null && cancelChoice.action() != null) {
			run(cancelChoice);
		} else if (minecraft != null) {
			ScreenPopupHost.closeTo(parent);
		}
	}

	private static void run(Choice choice) {
		if (choice != null && choice.action() != null) {
			choice.action().run();
		}
	}

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		if (event != null) {
			event = new net.minecraft.client.input.MouseButtonEvent(event.x() / screenScale, event.y() / screenScale, event.buttonInfo());
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
		if (event != null && event.key() == GLFW.GLFW_KEY_ESCAPE) {
			cancel();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		int scaledMouseX = (int)Math.round(mouseX / screenScale);
		int scaledMouseY = (int)Math.round(mouseY / screenScale);
		com.wwaypoints.client.compat.GuiCompat.pose(graphics).pushMatrix();
		com.wwaypoints.client.compat.GuiCompat.pose(graphics).scale(screenScale, screenScale);
		if (!ScreenPopupHost.isRenderingHostedPopup()) {
			graphics.fill(0, 0, width, height, 0xA0000000);
		}
		int panelWidth = Math.min(width - 24, 520);
		int panelX = (width - panelWidth) / 2;
		int panelY = (height - dialogHeight) / 2;
		int left = panelX - 6;
		int right = panelX + panelWidth + 6;
		graphics.fill(left, panelY - 6, right, panelY + dialogHeight,
			ScreenPopupHost.isRenderingHostedPopup() ? UiTheme.POPUP_PANEL_BG : UiTheme.PANEL_BG);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(graphics, left, panelY - 6, right - left, dialogHeight + 6, UiTheme.PANEL_BORDER);
		graphics.fill(left, panelY - 6, right, panelY + 18,
			ScreenPopupHost.isRenderingHostedPopup() ? UiTheme.POPUP_HEADER_BG : UiTheme.PANEL_HEADER_BG);
		graphics.drawCenteredString(font, Component.literal("Import"), width / 2, panelY - 2, UiTheme.TEXT);
		List<net.minecraft.util.FormattedCharSequence> lines = font.split(Component.literal(message), panelWidth - 28);
		for (int i = 0; i < Math.min(lines.size(), 2); i++) {
			graphics.drawString(font, lines.get(i), panelX + 14, panelY + 26 + i * 12, UiTheme.TEXT_MUTED, false);
		}
		super.render(graphics, scaledMouseX, scaledMouseY, delta);
		com.wwaypoints.client.compat.GuiCompat.pose(graphics).popMatrix();
	}
}
