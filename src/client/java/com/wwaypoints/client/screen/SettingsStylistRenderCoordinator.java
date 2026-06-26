package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.ShapeElement;
import com.wwaypoints.render.LabelCompositionRenderer;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

final class SettingsStylistRenderCoordinator {
   private SettingsStylistRenderCoordinator() {
   }

   static void renderWaypointLabelStylistPanels(SettingsScreen screen, GuiGraphics g, int mouseX, int mouseY) {
      ModConfig cfg = WaypointsClient.getConfig();
      if (cfg != null && screen.screenFont() != null) {
         cfg.ensureLabelComposition();
         LabelComposition comp = cfg.defaultLabelComposition;
         if (comp != null) {
            SettingsStylistPreviewColorController.restoreFromConfig(screen, cfg);
            SettingsComposerCanvasViewport.computeElementRects(screen, cfg, comp);
            SettingsComposerPropertiesRenderer.renderPanel(g, screen.screenFont(), screen.composerLayersPanelX, screen.composerLayersPanelY, screen.composerLayersPanelW, screen.composerLayersPanelH, "Layers");
            SettingsComposerPropertiesRenderer.renderPanel(g, screen.screenFont(), screen.composerCanvasX, screen.composerCanvasY, screen.composerCanvasW, screen.composerCanvasH, "Canvas");
            SettingsComposerPropertiesRenderer.renderPanel(g, screen.screenFont(), screen.composerPropsPanelX, screen.composerPropsPanelY, screen.composerPropsPanelW, screen.composerPropsPanelH, "Properties");
            renderComposerPropertiesSection(screen, g);
            renderComposerLayerList(screen, g, comp, mouseX, mouseY);
            renderComposerCanvasPreview(screen, g, cfg, comp, mouseX, mouseY);
         }
      }
   }

   static void renderComposerLayerList(SettingsScreen screen, GuiGraphics g, LabelComposition comp, int mouseX, int mouseY) {
      boolean blockRenderAvailable = SettingsComposerLayerActions.blockRenderAvailable(screen);
      int blockRenderRowY = blockRenderAvailable ? SettingsComposerLayerActions.blockRenderRowY(screen, comp) : 0;
      boolean blockRenderVisible = blockRenderAvailable && SettingsComposerLayerActions.currentBlockRender(screen);
      SettingsComposerLayerListRenderer.renderLayerList(
         g,
         screen.screenFont(),
         comp,
         screen.composerLayersPanelX,
         screen.composerLayersPanelY,
         screen.composerLayersPanelW,
         screen.composerRowH,
         mouseX,
         mouseY,
         screen.composerKinds(comp),
         screen::composerLayerIcon,
         screen::composerKindLabel,
         screen::composerSelectionContains,
         kind -> screen.composerIsVisible(comp, kind),
         screen.composerLayerDragActive,
         screen.composerLayerDragMoved,
         screen.composerLayerDragKind,
         screen.composerLayerDragCurY,
         screen.composerLayerDragAnchorOffY,
         blockRenderAvailable,
         blockRenderRowY,
         blockRenderVisible,
         SettingsScreen.LAYER_BLOCK_RENDER_ICON
      );
   }

   static void renderComposerCanvasPreview(SettingsScreen screen, GuiGraphics g, ModConfig cfg, LabelComposition comp, int mouseX, int mouseY) {
      SettingsComposerCanvasRenderer.renderZoomBadge(
         g, screen.screenFont(), screen.composerCanvasZoom, screen.composerCanvasX, screen.composerCanvasY, screen.composerCanvasW, mouseX, mouseY, screen.composerZoomBadgeRect
      );
      int canvasX = screen.composerCanvasX + 10;
      int canvasY = screen.composerCanvasY + 26;
      int canvasW = Math.max(1, screen.composerCanvasW - 20);
      int canvasH = Math.max(1, screen.composerCanvasH - 34);
      renderComposerCanvasBackground(screen, g, canvasX, canvasY, canvasW, canvasH, cfg);
      screen.composerConfigurePreviewWaypoint(cfg, comp);
      g.enableScissor(canvasX, canvasY, canvasX + canvasW, canvasY + canvasH);
      LabelCompositionRenderer.drawLabelComposition(
         g,
         screen.screenFont(),
         screen.minecraftClient() != null ? screen.minecraftClient() : Minecraft.getInstance(),
         cfg,
         comp,
         screen.stylistPreviewWaypoint,
         screen.composerPreviewDistanceBlocks(),
         1.0F,
         screen.composerCanvasScale,
         SettingsComposerCanvasViewport.canvasViewCenterX(screen),
         SettingsComposerCanvasViewport.canvasViewCenterY(screen, cfg),
         screen.composerCanvasZoom * SettingsScreen.STYLIST_CANVAS_BOOST,
         1.0F,
         true
      );
      g.disableScissor();
      renderComposerCanvasSelectionOverlays(screen, g, comp, mouseX, mouseY, canvasX, canvasY, canvasW, canvasH);
   }

   static void renderComposerCanvasBackground(SettingsScreen screen, GuiGraphics g, int x, int y, int w, int h, ModConfig cfg) {
      SettingsComposerCanvasRenderer.renderBackground(
         g,
         x,
         y,
         w,
         h,
         screen.composerCheckerboard,
         screen.composerCheckerTileSize(w, h),
         screen.composerCenterGuides,
         Math.round(SettingsComposerCanvasViewport.canvasViewCenterX(screen)),
         Math.round(SettingsComposerCanvasViewport.labelHeightGuideY(screen, cfg)),
         screen.composerSnapGX,
         screen.composerSnapGY
      );
   }

   static void renderComposerCanvasSelectionOverlays(SettingsScreen screen, GuiGraphics g, LabelComposition comp, int mouseX, int mouseY, int canvasX, int canvasY, int canvasW, int canvasH) {
      String hoverKind = "";
      if (!screen.composerDragActive && !screen.composerResizeActive && !screen.composerMarqueeActive && screen.composerCanvasInnerContains(mouseX, mouseY)) {
         hoverKind = screen.composerHitElement(mouseX, mouseY, comp);
      }
      int[] marqueeR = screen.composerMarqueeRect();
      Set<String> marqueeCandidates = composerMarqueeCandidates(screen, marqueeR);
      g.enableScissor(canvasX, canvasY, canvasX + canvasW, canvasY + canvasH);
      for (String kind : screen.composerKinds(comp)) {
         renderComposerElementSelectionOverlay(screen, g, comp, kind, hoverKind, marqueeCandidates, canvasX, canvasY, canvasW, canvasH);
      }
      if (screen.composerSelectionSize() >= 2) {
         SettingsComposerCanvasRenderer.renderMultiSelectionOutline(
            g,
            screen.composerSelectionBounds(),
            (handleGraphics, handleX, handleY, handleW, handleH, visibleMask) ->
               SettingsComposerCanvasViewport.renderHandles(screen, handleGraphics, handleX, handleY, handleW, handleH, visibleMask)
         );
      }
      SettingsComposerCanvasRenderer.renderMarqueeOverlay(g, marqueeR);
      g.disableScissor();
   }

   static Set<String> composerMarqueeCandidates(SettingsScreen screen, int[] marqueeR) {
      return SettingsComposerCanvasModel.marqueeCandidates(
         marqueeR,
         screen.composerElScreenXF,
         screen.composerElScreenYF,
         screen.composerElScreenWF,
         screen.composerElScreenHF,
         screen::composerKindForIndex
      );
   }

   static void renderComposerElementSelectionOverlay(
      SettingsScreen screen,
      GuiGraphics g,
      LabelComposition comp,
      String kind,
      String hoverKind,
      Set<String> marqueeCandidates,
      int canvasX,
      int canvasY,
      int canvasW,
      int canvasH
   ) {
      int idx = screen.composerKindIndex(kind);
      if (idx < 0 || screen.composerElScreenW[idx] <= 0 || screen.composerElScreenH[idx] <= 0) {
         return;
      }
      int x = screen.composerElScreenX[idx];
      int y = screen.composerElScreenY[idx];
      int w = screen.composerElScreenW[idx];
      int h = screen.composerElScreenH[idx];
      if (!SettingsComposerCanvasModel.rectsOverlapInterior(x, y, w, h, canvasX, canvasY, canvasW, canvasH)) {
         return;
      }
      boolean selected = screen.composerSelectionContains(kind);
      boolean primary = kind.equals(screen.composerSelectedKind);
      boolean hover = kind.equals(hoverKind) && !selected;
      boolean marqueeCand = marqueeCandidates.contains(kind) && !selected;
      Object el = screen.composerElementForKind(comp, kind);
      ShapeElement.Type shapeType = el instanceof ShapeElement sh ? sh.type : null;
      int shapeRot = el instanceof ShapeElement sh ? sh.rotationDeg : 0;
      int selectionSize = selected && primary ? screen.composerSelectionSize() : 0;
      SettingsComposerCanvasRenderer.renderElementSelectionOverlay(
         g,
         x,
         y,
         w,
         h,
         shapeType,
         shapeRot,
         selected,
         primary,
         hover,
         marqueeCand,
         screen.composerCheckerboard,
         selectionSize,
         null,
         (handleGraphics, handleX, handleY, handleW, handleH, visibleMask) ->
            SettingsComposerCanvasViewport.renderHandles(screen, handleGraphics, handleX, handleY, handleW, handleH, visibleMask)
      );
   }

   static void renderComposerPropertiesSection(SettingsScreen screen, GuiGraphics g) {
      SettingsComposerPropertiesRenderer.renderSection(
         g,
         screen.screenFont(),
         screen.composerPropsTitle,
         screen.composerPropsTitleIcon,
         screen.composerPropsPanelX,
         screen.composerPropsPanelW,
         screen.composerPropsTitleY,
         screen.composerPropsScroll,
         screen.composerPropsScrollTop,
         screen.composerPropsScrollBottom,
         screen.composerPropsScrollContentBottom,
         screen.composerPropRowTexts,
         screen.composerPropsDisclosureKeyByRow,
         screen.composerDisclosureClips
      );
   }

   static void renderComposerPropsWidgets(SettingsScreen screen, GuiGraphics g, int mouseX, int mouseY, float delta) {
      SettingsComposerPropertiesRenderer.renderWidgets(
         g,
         screen.children(),
         screen.composerPropsScrollWidgets,
         screen.composerPropsDisclosureKeyByWidget,
         screen.composerDisclosureClips,
         screen.composerPropsPanelX,
         screen.composerPropsPanelW,
         screen.composerPropsScroll,
         screen.composerPropsScrollTop,
         screen.composerPropsScrollBottom,
         mouseX,
         mouseY,
         delta
      );
   }
}







