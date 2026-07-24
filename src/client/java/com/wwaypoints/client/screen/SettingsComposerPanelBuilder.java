package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.LabelCompositions;

final class SettingsComposerPanelBuilder {
   private SettingsComposerPanelBuilder() {
   }

   static void buildLabelComposerPage(SettingsScreen screen, int startY, int rowH, int rowGap) {
      ModConfig cfg = WaypointsClient.getConfig();
      screen.composerPropsTitle = "";
      screen.composerPropsTitleIcon = null;
      screen.composerPresetResetButton = null;
      screen.composerApplyPresetButton = null;
      if (cfg != null) {
         screen.composerRowH = rowH;
         screen.composerRowGap = rowGap;
         cfg.ensureLabelComposition();
         if (cfg.defaultLabelComposition == null) {
            cfg.defaultLabelComposition = LabelCompositions.defaultComposition();
         }

         SettingsStylistPreviewColorController.restoreFromConfig(screen, cfg);
         screen.composerEnsureAllElements(cfg);
         LabelComposition comp = cfg.defaultLabelComposition;
         screen.composerEnsureSelection(comp);
         if (screen.searchIndexingMode) {
            screen.buildLabelComposerSearchIndex();
         } else {
            int outerX = screen.panelLeft + 10;
            int outerW = Math.max(1, screen.panelRight - screen.panelLeft - 20);
            int outerGap = 12;
            int presetBarY = startY;
            int areaY;
            if (screen.specialStylistActive()) {
               areaY = startY + 10;
            } else if (screen.detachedStylistActive()) {
               HopliteAppearanceScreen.Kind specialKind = screen.detachedSpecialWaypointKind();
               if (specialKind != null) {
                  SettingsComposerPresetActions.buildSpecialLabelPresetBar(screen, specialKind, outerX, presetBarY, outerW, Math.max(18, rowH));
               } else {
                  SettingsComposerPresetActions.buildDetachedLabelPresetBar(screen, cfg, outerX, presetBarY, outerW, Math.max(18, rowH));
               }
               areaY = startY + Math.max(18, rowH) + 10;
            } else {
               SettingsComposerPresetActions.buildLabelPresetBar(screen, cfg, outerX, presetBarY, outerW, Math.max(18, rowH));
               areaY = startY + Math.max(18, rowH) + 10;
            }
            int areaH = Math.max(120, screen.contentBottom - areaY);
            SettingsComposerPanelGeometry.PanelLayout layout = SettingsComposerPanelGeometry.composerPanels(outerX, outerW, areaY, areaH, outerGap, rowH);
            screen.composerPalettePanelX = outerX;
            screen.composerPalettePanelY = areaY;
            screen.composerPalettePanelW = 0;
            screen.composerPalettePanelH = 0;
            screen.composerLayersPanelX = layout.layersX();
            screen.composerLayersPanelY = layout.layersY();
            screen.composerLayersPanelW = layout.layersW();
            screen.composerLayersPanelH = layout.layersH();
            screen.composerCanvasX = layout.canvasX();
            screen.composerCanvasY = layout.canvasY();
            screen.composerCanvasW = layout.canvasW();
            screen.composerCanvasH = layout.canvasH();
            screen.composerPropsPanelX = layout.propsX();
            screen.composerPropsPanelY = layout.propsY();
            screen.composerPropsPanelW = layout.propsW();
            screen.composerPropsPanelH = layout.propsH();
            screen.composerPropsScrollTop = layout.propsScrollTop();
            screen.composerPropsScrollBottom = layout.propsScrollBottom();
            screen.composerPropsScrollContentBottom = screen.composerPropsScrollTop;
            screen.composerSetRect(screen.composerPreviewColorSwatchRect, 0, 0, 0, 0);
            screen.composerSetRect(screen.composerPreviewColorHexRect, 0, 0, 0, 0);
            screen.composerSetRect(screen.composerPreviewColorOverlayRect, 0, 0, 0, 0);
            int chkH = Math.max(16, screen.composerRowH);
            screen.composerPreviewDistIdx = 1;
            chkH = screen.composerPropsPanelY + 28;
            if (screen.composerSelection.isEmpty()) {
               screen.composerPropsTitle = "Global";
               screen.composerPropsTitleIcon = SettingsScreen.NAV_GLOBAL_ICON;
               screen.composerPropsTitleX = screen.composerPropsPanelX + 8;
               screen.composerPropsTitleY = chkH;
               screen.composerPropsTitleW = screen.composerPropsPanelW - 16;
               chkH += 42;
               if (screen.detachedStylistActive()) {
                  chkH = screen.composerAddDetachedWaypointNameControl(chkH, rowH, rowGap);
               }
                if (!screen.detachedStylistActive()) {
                   chkH = SettingsComposerPresetColorControls.addControls(screen, chkH, rowH, rowGap);
                } else if (screen.composerHasPreviewColorUsers(comp)) {
                   chkH = SettingsComposerPreviewColorControls.addControls(screen, chkH, rowH, rowGap);
                }

               if (screen.specialStylistActive()) {
                  chkH = SettingsSpecialStylistPropertyControls.addControls(screen, chkH, rowH, rowGap);
               } else if (screen.detachedStylistActive() && screen.detachedWaypointSupportsDeleteOnArrival()) {
                  chkH = screen.composerAddDetachedDeleteOnArrivalControl(chkH, rowH, rowGap);
               }

               chkH = SettingsComposerGlobalLayoutControls.add(screen, chkH, rowH, rowGap, cfg, comp);
            } else if (screen.composerSelection.size() >= 2) {
               chkH = screen.composerAddMultiSelectionControls(chkH, rowH, rowGap, cfg, comp);
            } else {
               Object selected = screen.composerElementForKind(comp, screen.composerSelectedKind);
               if (selected != null) {
                  chkH = screen.composerAddSelectedElementControls(chkH, rowH, rowGap, cfg, comp, selected);
               }
            }

            screen.composerAddPresetResetControls(cfg, comp, rowH);
            screen.updateComposerPropsScrollPositions();
         }
      }
   }
}







