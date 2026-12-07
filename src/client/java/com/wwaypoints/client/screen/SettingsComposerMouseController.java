package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.components.EditBox;

final class SettingsComposerMouseController {
   @FunctionalInterface
   interface SuperMouseClicked {
      boolean call(MouseButtonEvent event, boolean doubleClick);
   }

   @FunctionalInterface
   interface SuperMouseReleased {
      boolean call(MouseButtonEvent event);
   }

   @FunctionalInterface
   interface SuperMouseDragged {
      boolean call(MouseButtonEvent event, double dragX, double dragY);
   }

   private SettingsComposerMouseController() {
   }

   static boolean mouseClicked(SettingsScreen screen, MouseButtonEvent event, boolean doubleClick, SuperMouseClicked superMouseClicked) {
      if (event == null) {
         return false;
      }
      MouseButtonEvent scaled = SettingsScaleAnimation.scaleMouseEvent(screen, event);
      if (UiDropdown.handleGlobalClick(scaled, doubleClick)) return true;
      if (scaled.button() == 0) UiTextInputFocus.blurOutside(screen, scaled.x(), scaled.y());
      if (SettingsTemplatesPage.handleImportModalClick(screen, scaled)) {
         return true;
      }
      if (screen.embeddedPresetLibraryHit(scaled.x(), scaled.y())) {
         if (scaled.button() == 0) screen.setFocused(null);
         screen.embeddedPresetMouseActive = true;
         return screen.embeddedPresetLibrary.mouseClicked(scaled, doubleClick);
      }
      if (scaled.button() == 0 && SettingsPageRouter.showingEmbeddedPresetLibrary(screen) && screen.embeddedPresetLibrary != null) {
         screen.embeddedPresetLibrary.setFocused(null);
      }
      if (scaled.button() == 0
         && screen.page == SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST
         && screen.composerPreviewColorPickerOpen
         && !screen.composerPreviewColorHit(scaled.x(), scaled.y())) {
         screen.composerClosePreviewColorPicker();
         return true;
      }
      if (scaled.button() == 0
         && !screen.isSearchActive()
         && screen.page == SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST
         && SettingsComposerFocusController.unfocusActiveFieldIfClickOutside(screen, scaled.x(), scaled.y())) {
         return true;
      }
      if (scaled.button() == 0) {
         SettingsComposerFocusController.unfocusActiveInlineSliderIfClickOutside(screen, scaled.x(), scaled.y());
      }
      // If preset rename is active and the click lands outside the rename EditBox, commit + exit rename mode.
      if (screen.composerPresetRenameActive && screen.composerPresetRenameBox != null) {
         EditBox box = screen.composerPresetRenameBox;
         double mx = scaled.x();
         double my = scaled.y();
         boolean overBox = SettingsComposerPanelGeometry.contains(box.getX(), box.getY(), box.getWidth(), box.getHeight(), mx, my);
         if (!overBox) {
            screen.composerExitPresetRename(true);
            // Fall through so the click still routes to whatever else got hit.
         }
      }
      if (SettingsKeybindCaptureController.active(screen)) {
         SettingsKeybindCaptureController.complete(screen, InputConstants.Type.MOUSE.getOrCreate(scaled.button()));
         return true;
      }

      if (screen.page == SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST && SettingsComposerContextMenu.active(screen)) {
         if (scaled.button() == 0) {
            if (SettingsComposerContextMenu.handleClick(screen, scaled.x(), scaled.y())) {
               return true;
            }

            boolean overBadge = screen.composerZoomBadgeRect[2] > 0
               && scaled.x() >= screen.composerZoomBadgeRect[0]
               && scaled.x() <= screen.composerZoomBadgeRect[0] + screen.composerZoomBadgeRect[2]
               && scaled.y() >= screen.composerZoomBadgeRect[1]
               && scaled.y() <= screen.composerZoomBadgeRect[1] + screen.composerZoomBadgeRect[3];
            SettingsComposerContextMenu.close(screen);
            if (overBadge) {
               return true;
            }
         } else {
            SettingsComposerContextMenu.close(screen);
         }
      }

      if (screen.scrollbarInput.click(screen, scaled)) return true;

      if (handleRightClick(screen, scaled)) {
         return true;
      }

      if (!screen.isSearchActive() && screen.page == SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST && scaled.button() == 2) {
         ModConfig cfg = WaypointsClient.getConfig();
         if (cfg != null && cfg.defaultLabelComposition != null && screen.composerCanvasInnerContains(scaled.x(), scaled.y())) {
            SettingsComposerContextMenu.close(screen);
            screen.composerPanActive = true;
            screen.composerPanStartMx = scaled.x();
            screen.composerPanStartMy = scaled.y();
            screen.composerPanStartX = screen.composerCanvasPanX;
            screen.composerPanStartY = screen.composerCanvasPanY;
            return true;
         }
      }

      if (!screen.isSearchActive()
         && screen.page == SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST
         && scaled.button() == 0
         && screen.composerZoomBadgeRect[2] > 0
         && scaled.x() >= screen.composerZoomBadgeRect[0]
         && scaled.x() <= screen.composerZoomBadgeRect[0] + screen.composerZoomBadgeRect[2]
         && scaled.y() >= screen.composerZoomBadgeRect[1]
         && scaled.y() <= screen.composerZoomBadgeRect[1] + screen.composerZoomBadgeRect[3]) {
         if (doubleClick) {
            SettingsComposerCanvasViewport.resetCanvasView(screen);
            SettingsComposerContextMenu.close(screen);
            return true;
         }
         if (SettingsComposerContextMenu.active(screen)) {
            SettingsComposerContextMenu.close(screen);
            return true;
         }
         List<ComposerContextAction> zoomActions = new ArrayList<>();
         float[] presets = new float[]{0.25F, 0.5F, 0.75F, 1.0F, 1.5F, 2.0F, 3.0F, 4.0F};

         for (float p : presets) {
            String prefix = Math.abs(screen.composerCanvasZoom - p) < 0.005F ? "\u2022 " : "   ";
            zoomActions.add(
               new ComposerContextAction(prefix + Math.round(p * 100.0F) + "%", false, true, () -> screen.composerCanvasZoom = p)
            );
         }

         SettingsComposerContextMenu.open(screen, screen.composerZoomBadgeRect[0], screen.composerZoomBadgeRect[1] + screen.composerZoomBadgeRect[3] + 2, zoomActions);
         return true;
      }

      if (handleLayerOrColorClick(screen, scaled)) {
         return true;
      }

      if (SettingsNavigationInteractionController.handleNavigationClick(screen, scaled)) {
         return true;
      }

      if (handleCanvasClick(screen, scaled)) {
         return true;
      }

      if (SettingsTemplatesPage.handlePageClick(screen, scaled, doubleClick)) {
         return true;
      }

      return SettingsContentRows.runWithScrollableWidgetsDisabledIfOutside(screen, scaled.y(),
         () -> SettingsContentLayout.runWithScrollableWidgetsDisabledIfOutside(screen.composerPropsScrollWidgets,
            scaled.y(), screen.composerPropsScrollTop, screen.composerPropsScrollBottom,
            () -> superMouseClicked.call(scaled, doubleClick)));
   }

   static boolean handleRightClick(SettingsScreen screen, MouseButtonEvent scaled) {
      if (screen.isSearchActive() || screen.page != SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST || scaled.button() != 1) {
         return false;
      }
      ModConfig cfg = WaypointsClient.getConfig();
      LabelComposition comp = cfg != null ? cfg.defaultLabelComposition : null;
      if (cfg == null || comp == null) {
         return false;
      }
      if (SettingsComposerLayerActions.isOverLayerPanel(screen, scaled.x(), scaled.y())) {
         int idx = SettingsComposerLayerActions.layerIndexAt(screen, scaled.x(), scaled.y());
         String kind = SettingsComposerLayerActions.layerKindAtRow(screen, comp, idx);
         if (!kind.isEmpty()) {
            if (!screen.composerSelectionContains(kind)) {
               screen.composerSelectSingle(kind);
            }
            SettingsComposerContextMenu.open(screen, (int)scaled.x(), (int)scaled.y(), SettingsComposerContextMenu.buildLayerActions(screen, cfg, comp, kind));
            screen.init();
            return true;
         }
      }
      if (SettingsComposerLayerActions.canvasContains(screen, scaled.x(), scaled.y())) {
         SettingsComposerCanvasViewport.computeElementRects(screen, cfg, comp);
         String hit = screen.composerHitElement(scaled.x(), scaled.y(), comp);
         if (!hit.isEmpty()) {
            if (!screen.composerSelectionContains(hit)) {
               screen.composerSelectSingle(hit);
            }
            SettingsComposerContextMenu.open(screen, (int)scaled.x(), (int)scaled.y(), SettingsComposerContextMenu.buildLayerActions(screen, cfg, comp, hit));
            screen.init();
            return true;
         }
         SettingsComposerContextMenu.open(screen, (int)scaled.x(), (int)scaled.y(), SettingsComposerContextMenu.buildCanvasActions(screen, cfg, comp));
         return true;
      }
      return false;
   }

   static boolean handleLayerOrColorClick(SettingsScreen screen, MouseButtonEvent scaled) {
      if (screen.isSearchActive() || screen.page != SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST || scaled.button() != 0) {
         return false;
      }
      if (handleLayerPanelClick(screen, scaled)) {
         return true;
      }
      return handleColorPickerClick(screen, scaled);
   }

   static boolean handleCanvasClick(SettingsScreen screen, MouseButtonEvent scaled) {
      if (screen.isSearchActive() || screen.page != SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST || scaled.button() != 0) {
         return false;
      }
      ModConfig cfg = WaypointsClient.getConfig();
      if (cfg == null || cfg.defaultLabelComposition == null || !SettingsComposerLayerActions.canvasContains(screen, scaled.x(), scaled.y())) {
         return false;
      }
      LabelComposition comp = cfg.defaultLabelComposition;
      SettingsComposerCanvasViewport.computeElementRects(screen, cfg, comp);
      boolean shift = UiInputUtil.isShiftDown();
      String prehit = screen.composerHitElement(scaled.x(), scaled.y(), comp);
      if (prehit.isEmpty() && SettingsComposerCanvasViewport.hitLabelHeightGuide(screen, cfg, scaled.x(), scaled.y())) {
         SettingsComposerChangeCoordinator.beginUndoTransaction(screen, cfg);
         screen.composerLabelHeightDragActive = true;
         screen.composerLabelHeightDragStartY = scaled.y();
         screen.composerLabelHeightDragStartValue = cfg.labelEyeOffset;
         return true;
      }
      if (screen.composerSelectionSize() >= 2 && screen.composerHitGroupHandle(scaled.x(), scaled.y())) {
         SettingsComposerChangeCoordinator.beginUndoTransaction(screen, cfg);
         screen.composerBeginGroupResize(cfg, comp, scaled.x(), scaled.y());
         return true;
      }
      if (screen.composerSelectionSize() == 1 && handleResizeHandleClick(screen, scaled, cfg, comp)) {
         return true;
      }
      String hit = screen.composerHitElement(scaled.x(), scaled.y(), comp);
      if (hit.isEmpty()) {
         beginMarqueeSelection(screen, scaled, shift);
         return true;
      }
      boolean selectionChanged = false;
      if (shift) {
         screen.composerSelectToggle(hit);
         selectionChanged = true;
      } else if (!screen.composerSelectionContains(hit)) {
         screen.composerSelectSingle(hit);
         selectionChanged = true;
      }
      if (screen.composerSelectionContains(hit)) {
         SettingsComposerChangeCoordinator.beginUndoTransaction(screen, cfg);
         screen.composerBeginGroupDrag(comp, scaled.x(), scaled.y());
      }
      if (selectionChanged) {
         screen.composerSelectionNeedsInitOnRelease = true;
      }
      return true;
   }

   private static boolean handleLayerPanelClick(SettingsScreen screen, MouseButtonEvent scaled) {
      if (!SettingsComposerLayerActions.isOverLayerPanel(screen, scaled.x(), scaled.y())) {
         return false;
      }
      ModConfig cfg = WaypointsClient.getConfig();
      LabelComposition comp = cfg != null ? cfg.defaultLabelComposition : null;
      if (cfg == null || comp == null) {
         return false;
      }
      if (SettingsComposerLayerActions.blockRenderRowContains(screen, comp, scaled.x(), scaled.y())) {
         SettingsComposerLayerActions.openBlockProperties(screen);
         screen.composerSelection.clear();
         screen.composerSelectedKind = "";
         screen.init();
         return true;
      }
      int displayIdx = SettingsComposerLayerActions.layerIndexAt(screen, scaled.x(), scaled.y());
      String kind = SettingsComposerLayerActions.layerKindAtRow(screen, comp, displayIdx);
      if (kind.isEmpty()) {
         return false;
      }
      int rowRight = screen.composerLayersPanelX + screen.composerLayersPanelW - SettingsComposerPanelGeometry.LAYER_ROW_INSET;
      int checkSize = 14;
      int checkX = rowRight - checkSize - 8;
      boolean inCheck = scaled.x() >= checkX - 4 && scaled.x() <= checkX + checkSize + 4;
      if (inCheck) {
         screen.composerToggleVisibilityPreserveY(cfg, comp, kind);
         screen.init();
         return true;
      }
      if (UiInputUtil.isShiftDown()) {
         screen.composerSelectToggle(kind);
      } else {
         screen.composerSelectSingle(kind);
      }
      screen.composerLayerDragKind = kind;
      screen.composerLayerDragStartY = scaled.y();
      screen.composerLayerDragCurY = scaled.y();
      int rowTop = SettingsComposerPanelGeometry.layerRowY(screen.composerLayersPanelY, screen.composerRowH, displayIdx);
      screen.composerLayerDragAnchorOffY = scaled.y() - rowTop;
      screen.composerLayerDragMoved = false;
      screen.composerLayerDragActive = false;
      screen.init();
      return true;
   }

   private static boolean handleColorPickerClick(SettingsScreen screen, MouseButtonEvent scaled) {
      ModConfig cfg = WaypointsClient.getConfig();
      boolean colorEditable = cfg != null && cfg.defaultLabelComposition != null && screen.composerHasPreviewColorUsers(cfg.defaultLabelComposition);
      if (SettingsStylistPreviewColorController.hitSv(screen, scaled.x(), scaled.y())) {
         UiDropdown.closeAnyMenu();
         if (colorEditable) {
            screen.stylistHsvDragSv = true;
            SettingsStylistPreviewColorController.updateSv(screen, scaled.x(), scaled.y());
         }
         return true;
      }
      if (SettingsStylistPreviewColorController.hitHue(screen, scaled.x(), scaled.y())) {
         UiDropdown.closeAnyMenu();
         if (colorEditable) {
            screen.stylistHsvDragHue = true;
            SettingsStylistPreviewColorController.updateHue(screen, scaled.y());
         }
         return true;
      }
      return false;
   }

   private static boolean handleResizeHandleClick(SettingsScreen screen, MouseButtonEvent scaled, ModConfig cfg, LabelComposition comp) {
      String primary = screen.composerSelectionPrimary();
      Object primaryEl = screen.composerElementForKind(comp, primary);
      int handleIdx = screen.composerHitSelectedHandleIndex(scaled.x(), scaled.y());
      if (primaryEl == null || handleIdx < 0) {
         return false;
      }
      SettingsComposerChangeCoordinator.beginUndoTransaction(screen, cfg);
      screen.composerResizeActive = true;
      screen.composerResizeHandleIdx = handleIdx;
      screen.composerResizeStartScale = screen.composerElementScale(primaryEl);
      screen.composerResizeStartScaleY = screen.composerElementScaleY(primaryEl);
      int idx = screen.composerKindIndex(primary);
      double centerX = screen.composerElScreenXF[idx] + screen.composerElScreenWF[idx] / 2.0;
      double centerY = screen.composerElScreenYF[idx] + screen.composerElScreenHF[idx] / 2.0;
      double startR = Math.max(6.0, Math.hypot(scaled.x() - centerX, scaled.y() - centerY));
      screen.composerResizeStartDistance = startR;
      screen.composerResizeCenterX = centerX;
      screen.composerResizeCenterY = centerY;
      screen.composerResizeOutX = (scaled.x() - centerX) / startR;
      screen.composerResizeOutY = (scaled.y() - centerY) / startR;
      screen.composerResizeStartProj = startR;
      screen.composerResizeStartHalfW = screen.composerElScreenWF[idx] * 0.5F;
      screen.composerResizeStartHalfH = screen.composerElScreenHF[idx] * 0.5F;
      float previewScale = Math.max(0.01F, SettingsComposerCanvasViewport.previewScale(screen, cfg));
      screen.composerResizeStartCenterWorldX = (centerX - SettingsComposerCanvasViewport.canvasViewCenterX(screen)) / previewScale;
      screen.composerResizeStartCenterWorldY = (centerY - SettingsComposerCanvasViewport.canvasViewCenterY(screen, cfg)) / previewScale;
      Map<String, Float> startNatY = SettingsComposerChangeCoordinator.naturalYWorld(screen, cfg, comp);
      for (int i = 0; i < 4; i++) {
         String kind = screen.composerKindForIndex(i);
         Object element = screen.composerElementForKind(comp, kind);
         screen.composerResizeStartScaleMulti[i] = element != null ? screen.composerElementScale(element) : 1.0F;
         screen.composerResizeStartScaleMultiY[i] = element != null ? screen.composerElementScaleY(element) : 1.0F;
         screen.composerResizeStartOffX[i] = element != null ? screen.composerOffsetX(element) : 0.0F;
         screen.composerResizeStartOffY[i] = element != null ? screen.composerOffsetY(element) : 0.0F;
         Float natY = startNatY.get(kind);
         screen.composerResizeStartWorldX[i] = comp.groupOffsetX + screen.composerResizeStartOffX[i];
         screen.composerResizeStartWorldY[i] = (natY != null ? natY : 0.0F) + comp.groupOffsetY + screen.composerResizeStartOffY[i];
      }
      return true;
   }

   private static void beginMarqueeSelection(SettingsScreen screen, MouseButtonEvent scaled, boolean shift) {
      screen.composerMarqueeActive = true;
      screen.composerMarqueeAdditive = shift;
      screen.composerMarqueeStartX = scaled.x();
      screen.composerMarqueeStartY = scaled.y();
      screen.composerMarqueeCurX = scaled.x();
      screen.composerMarqueeCurY = scaled.y();
      screen.composerMarqueeBaseline.clear();
      if (shift) {
         screen.composerMarqueeBaseline.addAll(screen.composerSelection);
      }
      if (!shift && !screen.composerSelection.isEmpty()) {
         screen.composerSelectClear();
         screen.composerSelectionNeedsInitOnRelease = true;
      }
   }

   static boolean mouseReleased(SettingsScreen screen, MouseButtonEvent event, SuperMouseReleased superMouseReleased) {
      if (UiDropdown.handleGlobalRelease(event)) {
         SettingsScaleAnimation.cancelActiveDrags(screen);
         SettingsTemplatesPage.clearTemplateDrag(screen);
         screen.setDragging(false);
         return true;
      }
      if (event == null) {
         return false;
      } else {
         MouseButtonEvent scaled = SettingsScaleAnimation.scaleMouseEvent(screen, event);
         if (screen.scrollbarInput.release(scaled)) return true;
         if (SettingsTemplatesPage.visiblePage(screen) && screen.templatesImportModalOpen) {
            return true;
         }
         if (screen.embeddedPresetMouseActive && screen.embeddedPresetLibrary != null) {
            boolean handled = screen.embeddedPresetLibrary.mouseReleased(scaled);
            if (scaled.button() == 0) {
               screen.embeddedPresetMouseActive = false;
            }
            return handled;
         }
         if (SettingsNavigationInteractionController.handlePillRelease(screen, scaled)) {
            return true;
         } else {
            if (!screen.isSearchActive() && screen.page == SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST && (scaled.button() == 0 || scaled.button() == 2)) {
               if (scaled.button() == 2 && screen.composerPanActive) {
                  screen.composerPanActive = false;
                  return true;
               }
               if (scaled.button() != 0) {
                  return SettingsContentRows.runWithScrollableWidgetsDisabledIfOutside(screen, scaled.y(), () -> superMouseReleased.call(scaled));
               }
               boolean wasComposerDrag = screen.composerDragActive;
               boolean wasComposerResize = screen.composerResizeActive;
               boolean wasHeightDrag = screen.composerLabelHeightDragActive;
               screen.composerDragActive = false;
               screen.composerResizeActive = false;
               screen.composerLabelHeightDragActive = false;
               screen.composerResizeHandleIdx = -1;
               screen.composerSnapGX = Float.NaN;
               screen.composerSnapGY = Float.NaN;
               screen.composerSnapLockAnchorX = 0;
               screen.composerSnapLockAnchorY = 0;
               screen.composerSnapLockTierX = 1;
               screen.composerSnapLockTierY = 1;
               screen.composerSnapLockTargetX = Float.NaN;
               screen.composerSnapLockTargetY = Float.NaN;
               if (screen.composerMarqueeActive) {
                  screen.composerCommitMarquee();
                  screen.composerMarqueeActive = false;
                  screen.init();
               }

               if (screen.composerLayerDragActive && screen.composerLayerDragMoved) {
                  ModConfig cfgLd = WaypointsClient.getConfig();
                  LabelComposition compLd = cfgLd != null ? cfgLd.defaultLabelComposition : null;
                  if (cfgLd != null && compLd != null) {
                     SettingsComposerChangeCoordinator.save(screen, cfgLd, compLd);
                  }
               }

               screen.composerLayerDragActive = false;
               screen.composerLayerDragKind = "";
               screen.composerLayerDragMoved = false;
               if (wasComposerDrag || wasComposerResize || wasHeightDrag) {
                  ModConfig cfg = WaypointsClient.getConfig();
                  LabelComposition comp = cfg != null ? cfg.defaultLabelComposition : null;
                  if (cfg != null && comp != null) {
                     SettingsComposerChangeCoordinator.endUndoTransaction(screen, cfg);
                     SettingsComposerChangeCoordinator.save(screen, cfg, comp);
                  }
               }
               if (screen.composerSelectionNeedsInitOnRelease) {
                  screen.composerSelectionNeedsInitOnRelease = false;
                  screen.init();
                  return true;
               }
            }

            if (SettingsTemplatesPage.visiblePage(screen) && scaled.button() == 0) {
               SettingsTemplatesPage.finishDrag(screen);
            }

            if (!screen.isSearchActive() && screen.page == SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST && scaled.button() == 0) {
               screen.stylistHsvDragSv = false;
               screen.stylistHsvDragHue = false;
            }

            return SettingsContentRows.runWithScrollableWidgetsDisabledIfOutside(screen, scaled.y(), () -> superMouseReleased.call(scaled));
         }
      }
   }

   static boolean mouseDragged(SettingsScreen screen, MouseButtonEvent event, double dragX, double dragY, SuperMouseDragged superMouseDragged) {
      if (event == null) {
         return false;
      } else {
         MouseButtonEvent scaled = SettingsScaleAnimation.scaleMouseEvent(screen, event);
         if (SettingsTemplatesPage.visiblePage(screen) && screen.templatesImportModalOpen) {
            return true;
         }
         if (UiDropdown.handleGlobalDrag(scaled)) return true;
         if (screen.scrollbarInput.drag(screen, scaled)) return true;
         if (screen.embeddedPresetMouseActive && screen.embeddedPresetLibrary != null) {
            return screen.embeddedPresetLibrary.mouseDragged(
               scaled,
               dragX / SettingsScaleAnimation.renderScaleX(screen),
               dragY / SettingsScaleAnimation.renderScaleY(screen)
            );
         }
         if (SettingsNavigationInteractionController.handlePillDrag(screen, scaled)) {
            return true;
         } else {
            if (SettingsTemplatesPage.handleDrag(screen, scaled)) {
               return true;
            }

            if (!screen.isSearchActive() && screen.page == SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST && scaled.button() == 2 && screen.composerPanActive) {
               screen.composerCanvasPanX = screen.composerPanStartX + (float)(scaled.x() - screen.composerPanStartMx);
               screen.composerCanvasPanY = screen.composerPanStartY + (float)(scaled.y() - screen.composerPanStartMy);
               return true;
            }

            if (!screen.isSearchActive() && screen.page == SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST && scaled.button() == 0) {
               ModConfig cfg = WaypointsClient.getConfig();
               if (cfg != null && cfg.defaultLabelComposition != null) {
                  if (screen.composerLabelHeightDragActive) {
                     SettingsComposerCanvasViewport.updateLabelHeightDrag(screen, cfg, scaled.y());
                     return true;
                  }

                  if (screen.composerMarqueeActive) {
                     screen.composerMarqueeCurX = scaled.x();
                     screen.composerMarqueeCurY = scaled.y();
                     return true;
                  }

                  if (!screen.composerLayerDragKind.isEmpty() && SettingsComposerLayerActions.isOverLayerPanel(screen, scaled.x(), scaled.y())) {
                     if (!screen.composerLayerDragMoved && Math.abs(scaled.y() - screen.composerLayerDragStartY) > 3.0) {
                        screen.composerLayerDragMoved = true;
                        screen.composerLayerDragActive = true;
                     }

                     screen.composerLayerDragCurY = scaled.y();
                     if (screen.composerLayerDragActive) {
                        int displayIdx = SettingsComposerPanelGeometry.layerSlotAt(screen.composerLayersPanelY, screen.composerRowH, scaled.y());
                        if (displayIdx >= 0) {
                           int dataIdx = SettingsComposerLayerActions.dataIdxFromDisplay(screen, cfg.defaultLabelComposition, displayIdx);
                           screen.composerMoveLayerToIndexNoSave(cfg, screen.composerLayerDragKind, dataIdx);
                        }

                        return true;
                     }
                  }

                  if (screen.composerResizeActive) {
                     screen.composerUpdateResize(cfg, cfg.defaultLabelComposition, scaled.x(), scaled.y());
                     return true;
                  }

                  if (screen.composerDragActive) {
                     screen.composerUpdateDrag(cfg, cfg.defaultLabelComposition, scaled.x(), scaled.y());
                     return true;
                  }
               }
            }

            if (!screen.isSearchActive() && screen.page == SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST && scaled.button() == 0) {
               ModConfig cfg = WaypointsClient.getConfig();
               boolean colorEditable = cfg != null && cfg.defaultLabelComposition != null && screen.composerHasPreviewColorUsers(cfg.defaultLabelComposition);
               if (!colorEditable && (screen.stylistHsvDragSv || screen.stylistHsvDragHue)) {
                  screen.stylistHsvDragSv = false;
                  screen.stylistHsvDragHue = false;
                  return true;
               }

               if (screen.stylistHsvDragSv) {
                  SettingsStylistPreviewColorController.updateSv(screen, scaled.x(), scaled.y());
                  return true;
               }

               if (screen.stylistHsvDragHue) {
                  SettingsStylistPreviewColorController.updateHue(screen, scaled.y());
                  return true;
               }
            }

            return SettingsContentRows.runWithScrollableWidgetsDisabledIfOutside(screen, 
               scaled.y(),
               () -> superMouseDragged.call(
                  scaled,
                  dragX / SettingsScaleAnimation.renderScaleX(screen),
                  dragY / SettingsScaleAnimation.renderScaleY(screen)
               )
            );
         }
      }
   }
}







