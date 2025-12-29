package com.wwaypoints.client.screen;

import com.wwaypoints.client.WwUiScale;
import com.wwaypoints.wWaypointsClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.function.Consumer;

public final class TemplateRenameScreen extends Screen {
	private static final int PANEL_W = 360;
	private static final int PANEL_H = 140;
	private static final int PAD = 10;

	private final Screen parent;
	private final String currentName;
	private final Consumer<String> onRename;

	private int panelX;
	private int panelY;
	private int panelW;
	private int panelH;
	private EditBox nameField;
	private int pad;
	private int btnH;
	private float screenScale = 1.0f;

	public TemplateRenameScreen(Screen parent, String currentName, Consumer<String> onRename) {
		super(Component.literal("Rename Template"));
		this.parent = parent;
		this.currentName = currentName != null ? currentName : "";
		this.onRename = onRename;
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

		pad = PAD;
		btnH = 20;
		int fieldH = btnH;

		panelW = Math.min(PANEL_W, Math.max(220, this.width - 24));
		panelH = Math.min(PANEL_H, Math.max(140, this.height - 24));
		panelX = (this.width - panelW) / 2;
		panelY = (this.height - panelH) / 2;

		nameField = new EditBox(this.font, panelX + pad, panelY + 44, panelW - pad * 2, fieldH, Component.literal("Name"));
		nameField.setValue(currentName);
		nameField.setFocused(true);
		nameField.setCursorPosition(nameField.getValue().length());
		addRenderableWidget(nameField);
		setFocused(nameField);

		Button ok = Button.builder(Component.literal("OK"), b -> apply())
			.bounds(panelX + panelW - pad - 150, panelY + panelH - pad - btnH, 70, btnH).build();
		addRenderableWidget(ok);

		Button cancel = Button.builder(Component.literal("Cancel"), b -> closeScreen())
			.bounds(panelX + panelW - pad - 70, panelY + panelH - pad - btnH, 70, btnH).build();
		addRenderableWidget(cancel);
	}

	private void apply() {
		String n = nameField != null ? nameField.getValue().trim() : "";
		if (!n.isEmpty() && onRename != null) {
			onRename.accept(n);
		}
		closeScreen();
	}

	@Override
	public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
		if (event != null && (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER)) {
			apply();
			return true;
		}
		if (event != null && event.key() == GLFW.GLFW_KEY_ESCAPE) {
			closeScreen();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float delta) {
		mouseX = (int) Math.round(mouseX / screenScale);
		mouseY = (int) Math.round(mouseY / screenScale);
		guiGraphics.pose().pushMatrix();
		guiGraphics.pose().scale(screenScale, screenScale);
		guiGraphics.fill(0, 0, this.width, this.height, 0xA0000000);
		int w = panelW > 0 ? panelW : PANEL_W;
		int h = panelH > 0 ? panelH : PANEL_H;
		guiGraphics.fill(panelX - 4, panelY - 4, panelX + w + 4, panelY + h + 4, 0x50000000);
		guiGraphics.fill(panelX, panelY, panelX + w, panelY + h, 0xC0101010);
		guiGraphics.fill(panelX, panelY, panelX + w, panelY + 24, 0x80202020);
		guiGraphics.drawCenteredString(this.font, this.title, panelX + w / 2, panelY + 8, 0xFFFFFFFF);
		guiGraphics.drawString(this.font, Component.literal("Name"), panelX + pad, panelY + 32, 0xFFBFC7D0, false);
		super.render(guiGraphics, mouseX, mouseY, delta);
		guiGraphics.pose().popMatrix();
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
