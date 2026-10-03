package com.wwaypoints.client.screen;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.network.chat.Component;

final class SettingsScreenChromeRenderer {
	private SettingsScreenChromeRenderer() {
	}

	static void renderFocusOutlines(
		GuiGraphics guiGraphics,
		List<? extends GuiEventListener> children,
		AbstractWidget settingsSearchBox,
		int mouseX,
		int mouseY,
		Collection<AbstractWidget> clippedWidgets,
		int clipLeft,
		int clipTop,
		int clipRight,
		int clipBottom
	) {
		if (guiGraphics == null || children == null) {
			return;
		}
		for (GuiEventListener child : children) {
			if (child instanceof AbstractWidget widget
				&& widget != settingsSearchBox
				&& !(widget instanceof HideWaypointCycleEditor)
				&& !(widget instanceof PresetColorPaletteWidget)
				&& !(widget instanceof SettingsSectionButton)
				&& !(widget instanceof AbstractSliderButton)
				&& !(widget instanceof UiRangeSlider)
				&& widget.visible
				&& widget.active) {
				boolean hovered = widget.isMouseOver(mouseX, mouseY);
				if (hovered || widget.isFocused()) {
					boolean clipped = clippedWidgets != null && clippedWidgets.contains(widget);
					if (clipped && !SettingsComposerPropsCoordinator.intersectsViewport(widget.getY(), widget.getHeight(), clipTop, clipBottom)) {
						continue;
					}
					if (clipped) {
						guiGraphics.enableScissor(clipLeft, clipTop, clipRight, clipBottom);
					}
					UiRenderUtil.renderCleanOutline(
						guiGraphics,
						widget.getX() - 1,
						widget.getY() - 1,
						widget.getWidth() + 2,
						widget.getHeight() + 2,
						-2142463233
					);
					if (clipped) {
						guiGraphics.disableScissor();
					}
				}
			}
		}
	}

	static void renderTooltips(
		GuiGraphics guiGraphics,
		Font font,
		List<Component> floatingTooltip,
		UiTooltips tooltips,
		int hoverMouseX,
		int hoverMouseY,
		int tooltipMouseX,
		int tooltipMouseY
	) {
		if (floatingTooltip != null && !floatingTooltip.isEmpty()) {
			com.wwaypoints.client.compat.GuiCompat.tooltip(guiGraphics, font, floatingTooltip, tooltipMouseX, tooltipMouseY);
		} else {
			tooltips.renderRegistered(guiGraphics, font, hoverMouseX, hoverMouseY, tooltipMouseX, tooltipMouseY);
		}
	}

	static void renderHeaders(
		GuiGraphics guiGraphics,
		Font font,
		List<SettingsHeader> headers,
		int contentScroll,
		int contentTop,
		int contentBottom,
		int panelLeft,
		int panelRight,
		boolean pageUsesCards
	) {
		for (SettingsHeader header : headers) {
			int headerX = panelLeft + 14;
			int headerW = Math.max(1, panelRight - panelLeft - 28);
			int yy = header.y - contentScroll;
			if (yy >= contentTop && yy <= contentBottom) {
				Component text = header.targetPage() != null
					? Component.literal(header.text).withStyle(ChatFormatting.UNDERLINE)
					: Component.literal(header.text);
				guiGraphics.drawString(font, text, headerX, yy, header.color(), false);
				if (pageUsesCards) {
					int sepY = yy + 11;
					if (sepY >= contentTop && sepY <= contentBottom) {
						guiGraphics.fill(headerX + 2, sepY, headerX + headerW - 2, sepY + 1, 822083583);
					}
				}
			}
		}
	}

	static void renderStatus(GuiGraphics guiGraphics, Font font, Component statusMessage, long statusUntilMs, int width, int height) {
		if (statusMessage != null && System.currentTimeMillis() < statusUntilMs) {
			guiGraphics.drawCenteredString(font, statusMessage, width / 2, height - 72, -1);
		}
	}

	static void renderDetachedStylistShell(
		GuiGraphics guiGraphics,
		Font font,
		List<? extends GuiEventListener> children,
		Map<AbstractWidget, Integer> contentBaseY,
		int panelLeft,
		int panelTop,
		int panelRight,
		int panelBottom,
		int panelWidth,
		int contentTop,
		int contentBottom,
		int mouseX,
		int mouseY,
		float delta,
		Runnable applyContentScroll,
		Runnable renderContentPanels,
		Runnable renderRowTexts,
		Runnable renderContextMenu
	) {
		int panelX0 = panelLeft - 6;
		int panelX1 = panelRight + 6;
		int y0 = panelTop - 6;
		int y1 = panelBottom;
		guiGraphics.fill(panelX0, y0, panelX1, y1, -1341124592);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(guiGraphics, panelX0, y0, panelX1 - panelX0, y1 - y0, 822083583);
		guiGraphics.fill(panelX0, y0, panelX1, y0 + 24, -2145378272);
		guiGraphics.drawCenteredString(font, Component.literal("Label Editor"), panelLeft + panelWidth / 2, panelTop + 2, -1381654);

		for (GuiEventListener child : children) {
			if (!(child instanceof AbstractWidget w && contentBaseY.containsKey(w)) && child instanceof Renderable r) {
				com.wwaypoints.client.compat.GuiCompat.render(r, guiGraphics, mouseX, mouseY, delta);
			}
		}

		applyContentScroll.run();
		guiGraphics.enableScissor(
			SettingsContentLayout.scFloor(panelX0),
			SettingsContentLayout.scFloor(contentTop),
			SettingsContentLayout.scCeil(panelX1),
			SettingsContentLayout.scCeil(contentBottom)
		);
		renderContentPanels.run();
		renderRowTexts.run();
		for (GuiEventListener child : children) {
			if (child instanceof AbstractWidget w && contentBaseY.containsKey(w) && child instanceof Renderable r) {
				com.wwaypoints.client.compat.GuiCompat.render(r, guiGraphics, mouseX, mouseY, delta);
			}
		}
		guiGraphics.disableScissor();
		renderContextMenu.run();
	}
}







