package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.WidgetVisibility;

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
		float renderScale = screen.screenScale;
		boolean scaleTransitionActive = WaypointListScaleAnimation.active(screen);
		int mx = scaleTransitionActive ? -99999 : (int) Math.round(mouseX / renderScale);
		int my = scaleTransitionActive ? -99999 : (int) Math.round(mouseY / renderScale);
        var pointer = UiDropdownPointer.capture(mx, my);
        mx = pointer.backgroundX(); my = pointer.backgroundY();
		screen.lastScaledMouseX = mx;
		screen.lastScaledMouseY = my;

		ModConfig cfg = WaypointsClient.getConfig();
		if (screen.colorPickerExpanded && WaypointListColorPickerController.isMouseOverColorPickerOverlay(screen, mx, my)) {
			mx = my = -99999;
		}
		boolean overlayOpen = screen.colorPickerExpanded || screen.contextMenuOpen || UiDropdown.isAnyMenuOpen();
		screen.updateFoldAnimations();
		screen.updateFolderToggleButtonState();

		int darkness = UiConfigValues.menuBackgroundDarknessPercent(cfg, 60);
		int alpha = (int) Math.round((darkness / 100.0) * 255.0);
		// Hosted map editors already receive an overlay dim from ScreenPopupHost.
		// Keeping this fill would make the editor read as another full-screen page.
		if (!screen.mapEditorOnly) {
			guiGraphics.fill(0, 0, WaypointListScaleAnimation.actualGuiWidth(screen), WaypointListScaleAnimation.actualGuiHeight(screen), (alpha << 24));
		}
		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).pushMatrix();
		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).scale(renderScale, renderScale);
		UiSurfaceScaleTransition.Transform surfaceTransform = WaypointListScaleAnimation.renderTransform(screen);
		if (!surfaceTransform.identityLike()) {
			com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).translate(surfaceTransform.logicalTranslateX(renderScale), surfaceTransform.logicalTranslateY(renderScale));
			com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).scale(surfaceTransform.scaleX(), surfaceTransform.scaleY());
		}

		boolean openPosePushed = false;
		if (!scaleTransitionActive && UiAnimations.all()) {
			UiAnimations.OpenProfile openProfile = UiAnimations.allOpenProfile();
			float openT = UiAnimations.progress(screen.screenOpenAnimStartMs, openProfile.durationMs());
			if (openT < 1.0F) {
				float e = UiAnimations.ease(openT, openProfile.curve());
				float scale = openProfile.startScale() + (1.0F - openProfile.startScale()) * e + openProfile.overshoot() * (float)Math.sin(e * Math.PI);
				float settleY = (1.0F - e) * openProfile.slideUpPx();
				float cx = screen.windowLeft + screen.windowWidth / 2.0F;
				float cy = screen.windowTop + screen.windowHeight / 2.0F;
				com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).pushMatrix();
				com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).translate(cx, cy + settleY);
				com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).scale(scale, scale);
				com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).translate(-cx, -cy);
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
			screen.listWidth,
			screen.detailsLeft,
			screen.detailsWidth,
			screen.selected == null && !screen.isBulkEditActive()
		);

		WaypointListDetailsRenderCoordinator.renderCustomizeLayout(screen, guiGraphics);

		if (screen.multiSelectedIds.size() <= 1 || screen.isBulkEditActive()) {
			WaypointListDetailsRenderCoordinator.renderHsvPicker(screen, guiGraphics, mx, my);
		}

		Map<AbstractWidget, Boolean> prevDetailsVisible = new IdentityHashMap<>();
		for (AbstractWidget widget : screen.detailsScrollState.widgets()) {
			prevDetailsVisible.put(widget, WidgetVisibility.get(widget));
			WidgetVisibility.set(widget, false);
		}
		int renderMx = screen.draggingActive ? -99999 : mx;
		int renderMy = screen.draggingActive ? -99999 : my;
		WaypointListColorPickerController.hideColorHexFieldFromWidgetPass(screen);
		superRender.render(guiGraphics, renderMx, renderMy, delta);
		WaypointListWindowControls.renderBadge(screen, guiGraphics);
		for (AbstractWidget widget : screen.detailsScrollState.widgets()) {
			Boolean v = prevDetailsVisible.get(widget);
			WidgetVisibility.set(widget, v != null ? v : WidgetVisibility.get(widget));
		}
		WaypointListDetailsRenderCoordinator.renderFolderToggleIcon(screen, guiGraphics);
		if (!overlayOpen && !scaleTransitionActive) {
			WaypointListDetailsRenderCoordinator.renderHoverOutlines(screen, guiGraphics, mx, my);
		}
		WaypointListDetailsRenderCoordinator.renderNamePlaceholder(screen, guiGraphics);
		WaypointListDetailsRenderCoordinator.renderCreateCoordHints(screen, guiGraphics);

		WaypointListDetailsRenderCoordinator.renderDetailsScrollWidgets(screen, guiGraphics, mx, my, delta);
		WaypointListDetailsRenderCoordinator.renderEyedropperButtonIcon(screen, guiGraphics);
		WaypointListDetailsRenderCoordinator.renderOpenLabelEditorIcon(screen, guiGraphics);

		if (!screen.mapEditorOnly) {
			screen.renderList(guiGraphics, mx, my);
		}
		WaypointListDetailsRenderCoordinator.renderDetailsScrollbar(screen, guiGraphics);
		WaypointListDetailsRenderCoordinator.renderStatusToast(screen, guiGraphics);

		if (!screen.mapEditorOnly) WaypointListChromeRenderer.renderListTitle(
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
		// The label button draws its icon and caption separately from the clipped widget pass.
		WaypointListColorPickerController.renderExpandedColorPickerOverlay(screen, guiGraphics);
		if (!overlayOpen && !scaleTransitionActive) {
			screen.renderCustomizeTooltips(guiGraphics, mx, my, tooltipMouseX, tooltipMouseY);
		}

		if (screen.contextMenuOpen) {
			screen.renderContextMenu(guiGraphics, mx, my);
		}
		UiDropdown.renderGlobalMenu(guiGraphics, pointer.x(), pointer.y());
		if (openPosePushed) {
			com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).popMatrix();
		}
		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).popMatrix();
		if (!overlayOpen && !scaleTransitionActive) {
			if (SharingUnavailableUi.renderButtonHint(screen.children(), guiGraphics, mx, my, tooltipMouseX, tooltipMouseY)) return;
			WaypointListWindowControls.renderTooltip(screen, guiGraphics, mx, my, tooltipMouseX, tooltipMouseY);
		}
	}
}







