package com.wwaypoints.client.screen;

import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.label.compose.DistanceElement;
import com.wwaypoints.client.label.compose.ElementStyle;
import com.wwaypoints.client.label.compose.LabelComposition;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

final class SettingsComposerElementStyleControls {
   private SettingsComposerElementStyleControls() {
   }

   static int addBackgroundControls(SettingsScreen screen, int y, int rowH, int rowGap, ModConfig cfg, LabelComposition comp, ElementStyle style) {
      ElementStyle defaults = SettingsComposerDefaults.forScreen(screen).style(screen.composerSelectedKind);
      y += 4;
      y = screen.composerAddSectionHeader(y, "Element options");
      y += 4;
      String backgroundDisclosureKey = screen.composerDisclosureKey(screen.composerSelectedKind, "background");
      y = screen.composerAddLeadControlRow(
         y, rowH, rowGap, "Background", null, new ComposerSquareToggle(0, 0, rowH, rowH, () -> style.backgroundEnabled, v -> {
            screen.composerStartDisclosureAnimation(backgroundDisclosureKey, v);
            SettingsComposerChangeCoordinator.mutatePreservingCenters(screen, cfg, comp, () -> style.backgroundEnabled = v);
            SettingsComposerChangeCoordinator.save(screen, cfg, comp);
            screen.init();
         }).withDefault(defaults.backgroundEnabled)
      );
      float backgroundProgress = screen.composerDisclosureProgress(backgroundDisclosureKey, style.backgroundEnabled);
      if (style.backgroundEnabled || backgroundProgress > 0.001F) {
         int groupStart = y;
         screen.composerBeginDisclosureGroup(backgroundDisclosureKey);
         y = screen.composerAddControlRow(
            y, rowH, rowGap, "Use waypoint color", null, new ComposerSquareToggle(0, 0, rowH, rowH, () -> style.coloredFill, v -> {
               style.coloredFill = v;
               screen.composerColorPreviewAnimMs = System.currentTimeMillis();
               SettingsComposerChangeCoordinator.save(screen, cfg, comp);
               screen.init();
            }).withDefault(defaults.coloredFill)
         );
         y = screen.composerAddControlRow(
            y, rowH, rowGap, "BG Opacity", null, new PercentSlider(0, 0, 10, rowH, () -> style.opacityPercent, v -> {
               style.opacityPercent = v;
               SettingsComposerChangeCoordinator.save(screen, cfg, comp);
            }, v -> Component.literal(v + "%"), defaults.opacityPercent)
         );
         y = screen.composerAddControlRow(
            y, rowH, rowGap, "Padding (%)", null, new PercentSlider(0, 0, 10, rowH, () -> style.paddingPercent, v -> {
               SettingsComposerChangeCoordinator.mutatePreservingCenters(screen, cfg, comp, () -> style.paddingPercent = v);
               SettingsComposerChangeCoordinator.save(screen, cfg, comp);
            }, v -> Component.literal(v + "%"), defaults.paddingPercent)
         );
         y = screen.composerEndDisclosureGroup(backgroundDisclosureKey, groupStart, y, style.backgroundEnabled);
      }
      return y;
   }

   static int addOutlineControls(SettingsScreen screen, int y, int rowH, int rowGap, ModConfig cfg, LabelComposition comp, ElementStyle style) {
      ElementStyle defaults = SettingsComposerDefaults.forScreen(screen).style(screen.composerSelectedKind);
      y += 8;
      y = screen.composerAddSectionHeader(y, "Outline");
      String outlineDisclosureKey = screen.composerDisclosureKey(screen.composerSelectedKind, "outline");
      y = screen.composerAddLeadControlRow(y, rowH, rowGap, "Outline", null, new ComposerSquareToggle(0, 0, rowH, rowH, () -> style.outlineEnabled, v -> {
         screen.composerStartDisclosureAnimation(outlineDisclosureKey, v);
         SettingsComposerChangeCoordinator.mutatePreservingCenters(screen, cfg, comp, () -> style.outlineEnabled = v);
         SettingsComposerChangeCoordinator.save(screen, cfg, comp);
         screen.init();
      }).withDefault(defaults.outlineEnabled));
      float outlineProgress = screen.composerDisclosureProgress(outlineDisclosureKey, style.outlineEnabled);
      if (style.outlineEnabled || outlineProgress > 0.001F) {
         int groupStart = y;
         screen.composerBeginDisclosureGroup(outlineDisclosureKey);
         y = screen.composerAddControlRow(y, rowH, rowGap, "Use waypoint color", null, new ComposerSquareToggle(0, 0, rowH, rowH, () -> style.coloredOutline, v -> {
            style.coloredOutline = v;
            screen.composerColorPreviewAnimMs = System.currentTimeMillis();
            SettingsComposerChangeCoordinator.save(screen, cfg, comp);
            screen.init();
         }).withDefault(defaults.coloredOutline));
         y = screen.composerAddControlRow(
            y,
            rowH,
            rowGap,
            "Outline Thickness",
            null,
            new PercentSlider(0, 0, 10, rowH, () -> Mth.clamp(style.outlineThicknessPercent, 0, 100), v -> {
               SettingsComposerChangeCoordinator.mutatePreservingCenters(screen, cfg, comp, () -> style.outlineThicknessPercent = Mth.clamp(v, 0, 100));
               SettingsComposerChangeCoordinator.save(screen, cfg, comp);
            }, v -> Component.literal(v + "%"), defaults.outlineThicknessPercent)
         );
         y = screen.composerEndDisclosureGroup(outlineDisclosureKey, groupStart, y, style.outlineEnabled);
      }
      return y;
   }

   static int addNonTextElementTextControls(SettingsScreen screen, int y, int rowH, int rowGap, ModConfig cfg, LabelComposition comp, Object selected, ElementStyle style) {
      y += 6;
      y = screen.composerAddSectionHeader(y, "Text");
      y = addTextShadowControl(screen, y, rowH, rowGap, cfg, comp, style);
      if (selected instanceof DistanceElement distance) {
         y = screen.composerAddControlRow(y, rowH, rowGap, "Shorten Distance", null, new ComposerSquareToggle(0, 0, rowH, rowH, () -> distance.shortenDistance, v -> {
            distance.shortenDistance = v != null && v;
            SettingsComposerChangeCoordinator.save(screen, cfg, comp);
         }).withDefault(SettingsComposerDefaults.forScreen(screen).distance().shortenDistance));
      }
      return y;
   }

   static int addTextShadowControl(SettingsScreen screen, int y, int rowH, int rowGap, ModConfig cfg, LabelComposition comp, ElementStyle style) {
      ElementStyle defaults = SettingsComposerDefaults.forScreen(screen).style(screen.composerSelectedKind);
      return screen.composerAddControlRow(y, rowH, rowGap, "Text Shadow", null, new ComposerSquareToggle(0, 0, rowH, rowH, () -> style.shadowEnabled, v -> {
         style.shadowEnabled = v;
         if (v) {
            style.shadowOpacityPercent = 70;
         }
         SettingsComposerChangeCoordinator.save(screen, cfg, comp);
      }).withDefault(defaults.shadowEnabled));
   }

   static int addVisibilityRules(SettingsScreen screen, int y, int rowH, int rowGap, ModConfig cfg, LabelComposition comp, Object element) {
      Object defaults = SettingsComposerDefaults.forScreen(screen).element(screen.composerSelectedKind);
      y += 4;
      y = screen.composerAddSectionHeader(y, "Visibility");
      y = screen.composerAddControlRow(y, rowH, rowGap, "Hide when near", null, new ComposerSquareToggle(0, 0, rowH, rowH, () -> SettingsComposerElementModel.hideWhenNear(element), v -> {
         SettingsComposerElementModel.setHideWhenNear(element, v);
         SettingsComposerChangeCoordinator.save(screen, cfg, comp);
      }).withDefault(SettingsComposerElementModel.hideWhenNear(defaults)));
      y = screen.composerAddControlRow(y, rowH, rowGap, "Show only when facing", null, new ComposerSquareToggle(0, 0, rowH, rowH, () -> SettingsComposerElementModel.showOnlyWhenFacing(element), v -> {
         SettingsComposerElementModel.setShowOnlyWhenFacing(element, v);
         SettingsComposerChangeCoordinator.save(screen, cfg, comp);
      }).withDefault(SettingsComposerElementModel.showOnlyWhenFacing(defaults)));
      return y;
   }
}







