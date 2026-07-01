package com.wwaypoints.client.screen;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import com.google.common.collect.LinkedHashMultimap;
import com.google.common.collect.Multimap;
	import com.wwaypoints.client.GroupData;
	import com.wwaypoints.client.FolderData;
	import com.wwaypoints.client.ClumpData;
	import com.wwaypoints.client.ColorUtil;
	import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointClipboard;
import com.wwaypoints.client.WaypointColors;
import com.wwaypoints.client.WaypointMenuNavigation;
	import com.wwaypoints.client.WaypointStorage;
import com.wwaypoints.client.WaypointFadeDefaults;
import com.wwaypoints.client.WaypointIcons;
import com.wwaypoints.client.UiScale;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.label.CustomIcons;
import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.LabelCompositions;
import com.wwaypoints.client.label.preset.LabelGlobals;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import com.wwaypoints.render.WaypointOverlayLabelRenderer;
import com.wwaypoints.WaypointsClient;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

final class CreateExitConfirmScreen extends Screen {
	private static final int PANEL_W = 420;
	private static final int PANEL_H = 176;
	private static final int HEADER_H = 24;
	private static final int PAD = 12;

	private final WaypointListScreen parent;
	private float screenScale = 1.0f;
	private int panelX;
	private int panelY;
	private int panelW;
	private int panelH;
	private int buttonGroupTop;

	CreateExitConfirmScreen(WaypointListScreen parent) {
		super(Component.literal("Waypoint not created"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		this.clearWidgets();
		Minecraft mc = Minecraft.getInstance();
		int actualW = mc.getWindow().getGuiScaledWidth();
		int actualH = mc.getWindow().getGuiScaledHeight();
		screenScale = WaypointListScreen.computeMenuScreenScale(mc, WaypointsClient.getConfig(), actualW, actualH);
		this.width = Math.max(1, Math.round(actualW / screenScale));
		this.height = Math.max(1, Math.round(actualH / screenScale));

		panelW = Math.min(PANEL_W, Math.max(280, this.width - 48));
		panelH = Math.min(PANEL_H, Math.max(160, this.height - 48));
		panelX = (this.width - panelW) / 2;
		panelY = (this.height - panelH) / 2;

		int btnH = 20;
		int gap = 6;
		int btnW = panelW - PAD * 2;
		int btnX = panelX + PAD;
		int buttonsH = (btnH * 3) + (gap * 2);
		buttonGroupTop = panelY + panelH - PAD - buttonsH;
		int btnY = buttonGroupTop;

		UiButton create = new UiButton(btnX, btnY, btnW, btnH, Component.literal("Create waypoint"), () -> {
			closeToParent();
			if (parent != null) {
				parent.primaryAction();
			}
		}, true, UiButton.Style.PRIMARY);
		addRenderableWidget(create);

		UiButton cont = new UiButton(btnX, btnY + btnH + gap, btnW, btnH, Component.literal("Continue editing"), () -> {
			closeToParent();
		}, true);
		addRenderableWidget(cont);

		UiButton close = new UiButton(btnX, btnY + (btnH + gap) * 2, btnW, btnH, Component.literal("Close"), () -> {
			if (mc != null) {
				WaypointsClient.onWaypointMenuClosed(mc);
				mc.setScreen(null);
				WaypointsClient.scheduleWaylandCursorRegrab(mc);
			}
		}, true, UiButton.Style.DANGER);
		addRenderableWidget(close);
	}

	@Override
	public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
		if (event != null && event.key() == GLFW.GLFW_KEY_ESCAPE) {
			Minecraft mc = Minecraft.getInstance();
			if (mc != null) {
				WaypointsClient.onWaypointMenuClosed(mc);
				mc.setScreen(null);
				WaypointsClient.scheduleWaylandCursorRegrab(mc);
			}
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

		if (!ScreenPopupHost.isRenderingHostedPopup()) {
			guiGraphics.fill(0, 0, this.width, this.height, UiTheme.OVERLAY_DIM);
		}
		UiStyle.drawPanelContainer(guiGraphics, panelX, panelY, panelW, panelH);
		guiGraphics.fill(panelX, panelY, panelX + panelW, panelY + HEADER_H,
			ScreenPopupHost.isRenderingHostedPopup() ? UiTheme.POPUP_HEADER_BG : 0x80202020);

		int titleY = panelY + Math.max(0, (HEADER_H - this.font.lineHeight) / 2);
		guiGraphics.drawCenteredString(this.font, this.title, panelX + panelW / 2, titleY, 0xFFE6E6E6);

		int bodyTop = panelY + HEADER_H + 10;
		int bodyBottom = Math.max(bodyTop, buttonGroupTop - 10);
		int lineGap = 2;
		int totalTextH = (this.font.lineHeight * 2) + lineGap;
		int ty = bodyTop + Math.max(0, (bodyBottom - bodyTop - totalTextH) / 2);

		guiGraphics.drawCenteredString(this.font, Component.literal("You didn't finish creating your waypoint."), panelX + panelW / 2, ty, 0xFFB0B0B0);
		ty += this.font.lineHeight + lineGap;
		guiGraphics.drawCenteredString(this.font, Component.literal("What would you like to do?"), panelX + panelW / 2, ty, 0xFFB0B0B0);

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
		closeToParent();
	}

	private void closeToParent() {
		Minecraft mc = Minecraft.getInstance();
		if (mc != null) {
			ScreenPopupHost.closeTo(parent);
		}
	}
}
