package com.wwaypoints.client.screen;

import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.ShapeElement;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

final class SettingsComposerShapeControls {
   private SettingsComposerShapeControls() {
   }

   static int addControls(SettingsScreen screen, int y, int rowH, int rowGap, ModConfig cfg, LabelComposition comp, ShapeElement shape) {
      ShapeElement defaults = SettingsComposerDefaults.forScreen(screen).shape();
      y = screen.composerAddSectionHeader(y, "Shape");
      y = screen.composerAddControlRow(
         y, rowH, rowGap, "Type", null,
         new UiDropdown<>(
            0, 0, 10, rowH,
            List.of(ShapeElement.Type.SQUARE, ShapeElement.Type.CIRCLE, ShapeElement.Type.DIAMOND, ShapeElement.Type.TRIANGLE),
            shape.type,
            t -> switch (t) {
               case SQUARE -> "Square";
               case CIRCLE -> "Circle";
               case DIAMOND -> "Diamond";
               case TRIANGLE -> "Triangle";
            },
            t -> {
               SettingsComposerChangeCoordinator.mutatePreservingCenters(screen, cfg, comp, () -> shape.type = t != null ? t : ShapeElement.Type.SQUARE);
               SettingsComposerChangeCoordinator.save(screen, cfg, comp);
            }
         ).withDefault(defaults.type)
      );
      boolean inferredUniformScale = Math.abs(shape.scaleX - shape.scaleY) < 0.001F;
      boolean uniformScale = screen.composerShapeUniformScaleByKind.getOrDefault(screen.composerSelectedKind, inferredUniformScale);
      String shapeScaleDisclosureKey = screen.composerDisclosureKey(screen.composerSelectedKind, "shape-scale-axis");
      y = screen.composerAddControlRow(
         y, rowH, rowGap, "Uniform Scale", null,
         new ComposerSquareToggle(0, 0, rowH, rowH, () -> uniformScale, v -> {
            screen.composerShapeUniformScaleByKind.put(screen.composerSelectedKind, v);
            screen.composerStartDisclosureAnimation(shapeScaleDisclosureKey, !v);
            if (v) {
               SettingsComposerChangeCoordinator.mutatePreservingCenters(screen, cfg, comp, () -> shape.scaleY = shape.scaleX);
               SettingsComposerChangeCoordinator.save(screen, cfg, comp);
            }
            screen.init();
         }).withDefault(Math.abs(defaults.scaleX - defaults.scaleY) < 0.001F)
      );
      y = screen.composerAddControlRow(
         y, rowH, rowGap, "Scale X", null,
         new RangedFloatSlider(0, 0, 10, rowH, () -> shape.scaleX, v -> {
            float next = Mth.clamp(v, SettingsScreen.COMPOSER_ELEMENT_SCALE_MIN, SettingsScreen.COMPOSER_ELEMENT_SCALE_MAX);
            SettingsComposerChangeCoordinator.mutatePreservingCenters(screen, cfg, comp, () -> {
               shape.scaleX = next;
               if (uniformScale) {
                  shape.scaleY = next;
               }
            });
            SettingsComposerChangeCoordinator.save(screen, cfg, comp);
         }, SettingsScreen.COMPOSER_ELEMENT_SCALE_MIN, SettingsScreen.COMPOSER_ELEMENT_SCALE_MAX, 0.05F, v -> Component.literal(String.format(Locale.ROOT, "%.2f", v)), defaults.scaleX)
      );
      float shapeScaleProgress = screen.composerDisclosureProgress(shapeScaleDisclosureKey, !uniformScale);
      if (!uniformScale || shapeScaleProgress > 0.001F) {
         int groupStart = y;
         screen.composerBeginDisclosureGroup(shapeScaleDisclosureKey);
         y = screen.composerAddControlRow(
            y, rowH, rowGap, "Scale Y", null,
            new RangedFloatSlider(0, 0, 10, rowH, () -> shape.scaleY, v -> {
               SettingsComposerChangeCoordinator.mutatePreservingCenters(screen, cfg, comp, () -> {
                  shape.scaleY = Mth.clamp(v, SettingsScreen.COMPOSER_ELEMENT_SCALE_MIN, SettingsScreen.COMPOSER_ELEMENT_SCALE_MAX);
               });
               SettingsComposerChangeCoordinator.save(screen, cfg, comp);
            }, SettingsScreen.COMPOSER_ELEMENT_SCALE_MIN, SettingsScreen.COMPOSER_ELEMENT_SCALE_MAX, 0.05F, v -> Component.literal(String.format(Locale.ROOT, "%.2f", v)), defaults.scaleY)
         );
         y = screen.composerEndDisclosureGroup(shapeScaleDisclosureKey, groupStart, y, !uniformScale);
      }
      y = screen.composerAddControlRow(
         y, rowH, rowGap, "Rotate", null,
         new UiTextureButton(0, 0, 10, rowH, Component.literal("Rotate 90 degrees"), () -> SettingsScreen.ROTATE_ICON, 16, 2, () -> {
            SettingsComposerChangeCoordinator.mutatePreservingCenters(screen, cfg, comp, () -> shape.rotationDeg = ((shape.rotationDeg + 90) % 360 + 360) % 360);
            SettingsComposerChangeCoordinator.save(screen, cfg, comp);
         }).withAccentSquare()
      );
      y += 6;
      y = screen.composerAddSectionHeader(y, "Fill");
      y = screen.composerAddControlRow(
         y, rowH, rowGap, "Use waypoint color", null, new ComposerSquareToggle(0, 0, rowH, rowH, () -> shape.coloredFill, v -> {
            shape.coloredFill = v;
            screen.composerColorPreviewAnimMs = System.currentTimeMillis();
            SettingsComposerChangeCoordinator.save(screen, cfg, comp);
            screen.init();
         }).withDefault(defaults.coloredFill)
      );
      y = screen.composerAddControlRow(
         y, rowH, rowGap, "Fill opacity", null,
         new PercentSlider(0, 0, 10, rowH, () -> shape.fillOpacityPercent, v -> {
            shape.fillOpacityPercent = v;
            SettingsComposerChangeCoordinator.save(screen, cfg, comp);
         }, v -> Component.literal(v + "%"), defaults.fillOpacityPercent)
      );
      y += 8;
      y = screen.composerAddSectionHeader(y, "Outline");
      String shapeOutlineDisclosureKey = screen.composerDisclosureKey(screen.composerSelectedKind, "shape-outline");
      y = screen.composerAddLeadControlRow(
         y, rowH, rowGap, "Outline", null,
         new ComposerSquareToggle(0, 0, rowH, rowH, () -> shape.outlineEnabled, v -> {
            screen.composerStartDisclosureAnimation(shapeOutlineDisclosureKey, v);
            SettingsComposerChangeCoordinator.mutatePreservingCenters(screen, cfg, comp, () -> shape.outlineEnabled = v);
            SettingsComposerChangeCoordinator.save(screen, cfg, comp);
            screen.init();
         }).withDefault(defaults.outlineEnabled)
      );
      float shapeOutlineProgress = screen.composerDisclosureProgress(shapeOutlineDisclosureKey, shape.outlineEnabled);
      if (shape.outlineEnabled || shapeOutlineProgress > 0.001F) {
         int groupStart = y;
         screen.composerBeginDisclosureGroup(shapeOutlineDisclosureKey);
         y = screen.composerAddControlRow(
            y, rowH, rowGap, "Use waypoint color", null, new ComposerSquareToggle(0, 0, rowH, rowH, () -> shape.coloredOutline, v -> {
               shape.coloredOutline = v;
               screen.composerColorPreviewAnimMs = System.currentTimeMillis();
               SettingsComposerChangeCoordinator.save(screen, cfg, comp);
               screen.init();
            }).withDefault(defaults.coloredOutline)
         );
         y = screen.composerAddSectionHeader(y, "Outline options");
         y = screen.composerAddControlRow(
            y, rowH, rowGap, "Outline opacity", null,
            new PercentSlider(0, 0, 10, rowH, () -> shape.outlineOpacityPercent, v -> {
               shape.outlineOpacityPercent = v;
               SettingsComposerChangeCoordinator.save(screen, cfg, comp);
            }, v -> Component.literal(v + "%"), defaults.outlineOpacityPercent)
         );
         y = screen.composerAddControlRow(
            y, rowH, rowGap, "Outline Thickness", null,
            new PercentSlider(0, 0, 10, rowH, () -> shape.outlineThicknessPercent, v -> {
               SettingsComposerChangeCoordinator.mutatePreservingCenters(screen, cfg, comp, () -> shape.outlineThicknessPercent = v);
               SettingsComposerChangeCoordinator.save(screen, cfg, comp);
            }, v -> Component.literal(v + "%"), defaults.outlineThicknessPercent)
         );
         y = screen.composerEndDisclosureGroup(shapeOutlineDisclosureKey, groupStart, y, shape.outlineEnabled);
      }
      return y;
   }
}







