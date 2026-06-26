package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModConfig;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;

import java.util.IdentityHashMap;
import java.util.Map;

final class WaypointListScreenRenderer {
	private WaypointListScreenRenderer() {
	}

	@FunctionalInterface
	interface SuperRender {
		void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float delta);
	}

	static void render(WaypointListScreen screen, GuiGraphics guiGraphics, int mouseX, int mouseY, float delta, SuperRender superRender) {
		int tooltipMouseX = mouseX;
		int tooltipMouseY = mouseY;
		float renderScaleX = WaypointListScaleAnimation.renderScaleX(screen);
		float renderScaleY = WaypointListScaleAnimation.renderScaleY(screen);
		float renderTranslateX = WaypointListScaleAnimation.translateX(screen);
		float renderTranslateY = WaypointListScaleAnimation.translateY(screen);
		int mx = (int) Math.round((mouseX - renderTranslateX) / renderScaleX);
		int my = (int) Math.round((mouseY - renderTranslateY) / renderScaleY);
		screen.lastScaledMouseX = mx;
		screen.lastScaledMouseY = my;

		ModConfig cfg = WaypointsClient.getConfig();
		boolean overlayOpen = screen.contextMenuOpen || UiDropdown.isAnyMenuOpen();
		screen.updateFoldAnimations();
		screen.updateFolderToggleButtonState();

		int darkness = UiConfigValues.menuBackgroundDarknessPercent(cfg, 60);
		int alpha = (int) Math.round((darkness / 100.0) * 255.0);
		guiGraphics.fill(0, 0, WaypointListScaleAnimation.actualGuiWidth(screen), WaypointListScaleAnimation.actualGuiHeight(screen), (alpha << 24));
		guiGraphics.pose().pushMatrix();
		guiGraphics.pose().translate(renderTranslateX, renderTranslateY);
		guiGraphics.pose().scale(renderScaleX, renderScaleY);

		boolean openPosePushed = false;
		if (UiAnimations.all()) {
			UiAnimations.OpenProfile openProfile = UiAnimations.allOpenProfile();
			float openT = UiAnimations.progress(screen.screenOpenAnimStartMs, openProfile.durationMs());
			if (openT < 1.0F) {
				float e = UiAnimations.ease(openT, openProfile.curve());
				float scale = openProfile.startScale() + (1.0F - openProfile.startScale()) * e + openProfile.overshoot() * (float)Math.sin(e * Math.PI);
				float settleY = (1.0F - e) * openProfile.slideUpPx();
				float cx = screen.windowLeft + screen.windowWidth / 2.0F;
				float cy = screen.windowTop + screen.windowHeight / 2.0F;
				guiGraphics.pose().pushMatrix();
				guiGraphics.pose().translate(cx, cy + settleY);
				guiGraphics.pose().scale(scale, scale);
				guiGraphics.pose().translate(-cx, -cy);
				openPosePushed = true;
			}
		}
		WaypointListChromeRenderer.renderWindowChrome(
			guiGraphics,
			screen.screenFont(),
			screen.screenTitle(),
			screen.windowLeft,
			screen.windowTop,
			screen.windowWidth,
			screen.windowHeight,
			screen.listLeft,
			screen.listTop,
			screen.listWidth,
			screen.listHeight,
			screen.detailsLeft,
			screen.detailsTop,
			screen.detailsWidth,
			screen.selected == null && !screen.isBulkEditActive()
		);

		WaypointListDetailsRenderCoordinator.renderCustomizeLayout(screen, guiGraphics);

		if (screen.multiSelectedIds.size() <= 1 || screen.isBulkEditActive()) {
			WaypointListDetailsRenderCoordinator.renderHsvPicker(screen, guiGraphics, mx, my);
		}

		Map<AbstractWidget, Boolean> prevDetailsVisible = new IdentityHashMap<>();
		for (AbstractWidget widget : screen.detailsScrollState.widgets()) {
			prevDetailsVisible.put(widget, widget.visible);
			widget.visible = false;
		}
		int renderMx = screen.draggingActive ? -99999 : mx;
		int renderMy = screen.draggingActive ? -99999 : my;
		WaypointListColorPickerController.hideColorHexFieldFromWidgetPass(screen);
		superRender.render(guiGraphics, renderMx, renderMy, delta);
		for (AbstractWidget widget : screen.detailsScrollState.widgets()) {
			Boolean v = prevDetailsVisible.get(widget);
			widget.visible = v != null ? v : widget.visible;
		}
		WaypointListDetailsRenderCoordinator.renderFolderToggleIcon(screen, guiGraphics);
		if (!overlayOpen) {
			WaypointListDetailsRenderCoordinator.renderHoverOutlines(screen, guiGraphics, mx, my);
		}
		WaypointListDetailsRenderCoordinator.renderNamePlaceholder(screen, guiGraphics);
		WaypointListDetailsRenderCoordinator.renderCreateCoordHints(screen, guiGraphics);

		WaypointListDetailsRenderCoordinator.renderDetailsScrollWidgets(screen, guiGraphics, mx, my, delta);
		WaypointListColorPickerController.renderExpandedColorPickerOverlay(screen, guiGraphics);
		WaypointListDetailsRenderCoordinator.renderEyedropperButtonIcon(screen, guiGraphics);
		WaypointListDetailsRenderCoordinator.renderOpenLabelEditorIcon(screen, guiGraphics);

		screen.renderList(guiGraphics, mx, my);
		WaypointListDetailsRenderCoordinator.renderDetailsScrollbar(screen, guiGraphics);
		WaypointListDetailsRenderCoordinator.renderStatusToast(screen, guiGraphics);

		WaypointListChromeRenderer.renderListTitle(
			guiGraphics,
			screen.screenFont(),
			"wWaypoints",
			screen.navigationCrumbText(),
			screen.listLeft,
			screen.listWidth,
			screen.sectionTitleY,
			(text, maxWidthPx) -> WaypointListFormat.ellipsize(screen.screenFont(), text, maxWidthPx)
		);
		WaypointListDetailsRenderCoordinator.renderModeHint(screen, guiGraphics);
		if (!overlayOpen) {
			screen.renderCustomizeTooltips(guiGraphics, mx, my, tooltipMouseX, tooltipMouseY);
		}

		if (screen.contextMenuOpen) {
			screen.renderContextMenu(guiGraphics, mx, my);
		}
		UiDropdown.renderGlobalMenu(guiGraphics, mx, my);
		if (openPosePushed) {
			guiGraphics.pose().popMatrix();
		}
		guiGraphics.pose().popMatrix();
	}
}







