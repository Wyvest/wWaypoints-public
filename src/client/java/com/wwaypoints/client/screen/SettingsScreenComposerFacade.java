package com.wwaypoints.client.screen;

import com.google.gson.Gson;
import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ColorUtil;
import com.wwaypoints.client.HsvPickerMath;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointIcons;
import com.wwaypoints.client.WaypointTemplates;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.UiScale;
import com.wwaypoints.client.label.compose.DistanceElement;
import com.wwaypoints.client.label.compose.ElementStyle;
import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.LabelCompositions;
import com.wwaypoints.client.label.compose.ShapeElement;
import com.wwaypoints.client.label.compose.TextElement;
import com.wwaypoints.client.label.preset.BuiltInPresets;
import com.wwaypoints.client.label.preset.LabelGlobals;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import com.wwaypoints.render.LabelCompositionRenderer;
import com.wwaypoints.render.WaypointOverlayLabelRenderer;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.input.KeyEvent;
// MouseButtonEvent - used fully qualified
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.util.Mth;
import net.minecraft.client.gui.components.events.GuiEventListener;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.screens.Screen;
// InputConstants.Key (InputConstants.Key is nested)
// InputConstants.Type (InputConstants.Type is nested)
import org.lwjgl.glfw.GLFW;

abstract class SettingsScreenComposerFacade extends com.wwaypoints.client.compat.CompatScreen {
   SettingsScreenComposerFacade(Component title) {
      super(title);
   }

   private SettingsScreen s() {
      return (SettingsScreen)this;
   }

   void buildLabelComposerPage(int startY, int rowH, int rowGap) {
      SettingsComposerPanelBuilder.buildLabelComposerPage(s(), startY, rowH, rowGap);
   }

   int composerAddDetachedWaypointNameControl(int y, int rowH, int rowGap) {
      return SettingsComposerDetachedControls.addWaypointName(
         s().font,
         y,
         rowH,
         rowGap,
         s().specialStylistActive(),
         s().detachedSpecialWaypointKind(),
         s()::detachedWaypointName,
         s()::setDetachedWaypointName,
         s()::composerAddControlRow
      );
   }

   int composerAddSelectedElementControls(int y, int rowH, int rowGap, ModConfig cfg, LabelComposition comp, Object selected) {
      return SettingsComposerSelectionControls.addSelectedElementControls(s(), y, rowH, rowGap, cfg, comp, selected);
   }

   int composerAddDetachedDeleteOnArrivalControl(int y, int rowH, int rowGap) {
      return SettingsComposerDetachedControls.addDeleteOnArrival(
         y,
         rowH,
         rowGap,
         s()::composerAddSectionHeader,
         s()::composerAddControlRow,
         s()::detachedWaypointDeleteOnArrival,
         s()::setDetachedWaypointDeleteOnArrival
      );
   }

   void composerAddPresetResetControls(ModConfig cfg, LabelComposition comp, int rowH) {
      SettingsComposerPresetActions.addPresetResetControls(s(), cfg, comp, rowH);
   }

   int composerAddMultiSelectionControls(int y, int rowH, int rowGap, ModConfig cfg, LabelComposition comp) {
      return SettingsComposerSelectionControls.addMultiSelectionControls(s(), y, rowH, rowGap, cfg, comp);
   }

   void composerResetElement(LabelComposition comp, String kind) {
      SettingsComposerElementActions.resetElement(s(), comp, kind);
   }

   boolean composerResetElementFromPresetOrigin(LabelComposition comp, String kind) {
      return SettingsComposerElementActions.resetElementFromPresetOrigin(s(), comp, kind);
   }

   void buildLabelComposerSearchIndex() {
      s().currentSectionHeader = "Labels";
      SettingsSearchIndex.addLabelComposerEntries(s()::recordSearchEntry);
   }

   String composerDisclosureKey(String kind, String property) {
      return SettingsComposerPropsCoordinator.disclosureKey(kind, property);
   }

   float composerDisclosureProgress(String key, boolean expanded) {
      return SettingsComposerPropsCoordinator.disclosureProgress(s(), key, expanded);
   }

   void composerStartDisclosureAnimation(String key, boolean expanded) {
      SettingsComposerPropsCoordinator.startDisclosureAnimation(s(), key, expanded);
   }

   boolean updateComposerDisclosureAnimations() {
      return SettingsComposerPropsCoordinator.updateDisclosureAnimations(s());
   }

   void composerBeginDisclosureGroup(String key) {
      SettingsComposerPropsCoordinator.beginDisclosureGroup(s(), key);
   }

   int composerEndDisclosureGroup(String key, int startY, int fullY, boolean expanded) {
      return SettingsComposerPropsCoordinator.endDisclosureGroup(s(), key, startY, fullY, expanded);
   }

   int composerAddControlRow(int y, int rowH, int rowGap, String label, String description, AbstractWidget control) {
      return SettingsComposerPropsLayout.addControlRow(
         y,
         rowH,
         rowGap,
         label,
         description,
         control,
         s().composerPropsPanelX,
         s().composerPropsPanelW,
         s().screenFont(),
         (rowY, labelText, rowDescription, rowX, rowW, rowHeight) -> SettingsComposerPropsCoordinator.addRowText(s(), rowY, labelText, rowDescription, rowX, rowW, rowHeight),
         widget -> {
            s().addRenderableWidget(widget);
            if (widget instanceof SettingsRevertButton) s().putTip(widget, "Reset to default");
         },
         widget -> SettingsComposerPropsCoordinator.registerScrollWidget(s(), widget)
      );
   }

   int composerAddLeadControlRow(int y, int rowH, int rowGap, String label, String description, AbstractWidget control) {
      return s().composerAddControlRow(y, rowH, rowGap, label, description, control);
   }

   void composerSetRect(int[] rect, int x, int y, int w, int h) {
      SettingsComposerHitModel.setRect(rect, x, y, w, h);
   }

   boolean composerPreviewColorHit(double mouseX, double mouseY) {
      return SettingsComposerHitModel.previewColorHit(
         mouseX,
         mouseY,
         s().composerPreviewColorSwatchRect,
         s().composerPreviewColorHexRect,
         s().composerPreviewColorOverlayRect
      );
   }

   void composerOpenPreviewColorPicker() {
      s().composerPreviewColorPickerOpen = true;
      s().composerColorPreviewAnimExpanding = true;
      s().composerColorPreviewAnimMs = System.currentTimeMillis();
      s().init();
   }

   void composerClosePreviewColorPicker() {
      s().composerPreviewColorPickerOpen = false;
      s().composerColorPreviewAnimExpanding = false;
      s().composerColorPreviewAnimMs = System.currentTimeMillis();
      s().init();
   }

   Font composerFont() {
      return s().font;
   }

   void composerAddRenderableWidget(AbstractWidget widget) {
      s().addRenderableWidget(widget);
   }

   void focusSettingsWidget(AbstractWidget widget) {
      s().setFocused(widget);
   }

   GuiEventListener focusedWidget() {
      return s().getFocused();
   }

   void openSettingsScreen(Screen screen) {
      if (s().minecraft != null) {
         s().minecraft.setScreen(screen);
      }
   }

   String composerDefaultTextFieldValue(ModConfig cfg) {
      return SettingsComposerElementActions.defaultTextFieldValue(s(), cfg);
   }

   int composerAddDisabledLayerNotice(int y, int rowH, int rowGap, ModConfig cfg, LabelComposition comp, String kind) {
      return SettingsComposerDisabledLayerControls.add(
         y,
         rowH,
         rowGap,
         s().composerPropsPanelX,
         s().composerPropsPanelW,
         s().composerKindLabel(kind),
         () -> {
            s().composerSetVisible(comp, kind, true);
            SettingsComposerChangeCoordinator.save(s(), cfg, comp);
            s().init();
         },
         s()::addRenderableWidget,
         widget -> SettingsComposerPropsCoordinator.registerScrollWidget(s(), widget)
      );
   }

   int composerAddSectionHeader(int y, String title) {
      return SettingsComposerPropsLayout.addSectionHeader(
         y,
         s().composerPropsPanelX,
         s().composerPropsPanelW,
         s()::addRenderableWidget,
         widget -> SettingsComposerPropsCoordinator.registerScrollWidget(s(), widget)
      );
   }

   void updateComposerPropsScrollPositions() {
      SettingsComposerPropsCoordinator.updateScrollPositions(s());
   }

   void composerEnsureSelection(LabelComposition comp) {
      SettingsComposerElementActions.ensureSelection(s(), comp);
   }

   void composerToggleVisibilityPreserveY(ModConfig cfg, LabelComposition comp, String kind) {
      SettingsComposerElementActions.toggleVisibilityPreserveY(s(), cfg, comp, kind);
   }

   void composerEnsureAllElements(ModConfig cfg) {
      SettingsComposerElementActions.ensureAllElements(s(), cfg);
   }

   List<String> composerKinds(LabelComposition comp) {
      return SettingsComposerSelectionModel.kinds(comp);
   }

   Object composerElementForKind(LabelComposition comp, String kind) {
      return comp != null ? comp.elementForKind(kind) : null;
   }

   String composerKindLabel(String kind) {
      return SettingsComposerSelectionModel.label(kind);
   }

   boolean composerIsVisible(LabelComposition comp, String kind) {
      return SettingsComposerElementModel.visible(s().composerElementForKind(comp, kind));
   }

   void composerSetVisible(LabelComposition comp, String kind, boolean visible) {
      SettingsComposerElementActions.setVisible(s(), comp, kind, visible);
   }

   void composerNormalizeEnabledElementPosition(LabelComposition comp, Object element, boolean force) {
      SettingsComposerElementActions.normalizeEnabledElementPosition(s(), comp, element, force);
   }

   float composerElementScale(Object element) {
      return SettingsComposerElementModel.scale(element);
   }

   float composerElementScaleY(Object element) {
      return SettingsComposerElementModel.scaleY(element);
   }

   void composerSetElementScale(Object element, float scale) {
      SettingsComposerElementModel.setScale(element, scale, SettingsScreen.COMPOSER_ELEMENT_SCALE_MIN, SettingsScreen.COMPOSER_ELEMENT_SCALE_MAX);
   }

   void composerSetShapeScale(ShapeElement shape, float sx, float sy) {
      SettingsComposerElementModel.setShapeScale(shape, sx, sy, SettingsScreen.COMPOSER_ELEMENT_SCALE_MIN, SettingsScreen.COMPOSER_ELEMENT_SCALE_MAX);
   }

   float composerOffsetX(Object element) {
      return SettingsComposerElementModel.offsetX(element);
   }

   float composerOffsetY(Object element) {
      return SettingsComposerElementModel.offsetY(element);
   }

   void composerSetOffsets(Object element, float x, float y) {
      SettingsComposerElementModel.setOffsets(element, x, y);
   }

   ElementStyle composerStyle(Object element) {
      return SettingsComposerElementModel.style(element);
   }

   boolean composerHasPreviewColorUsers(LabelComposition comp) {
      return SettingsComposerElementModel.hasPreviewColorUsers(comp);
   }

   void composerRemoveElement(ModConfig cfg, String kind) {
      SettingsComposerElementActions.removeElement(s(), cfg, kind);
   }

   void composerMoveLayer(ModConfig cfg, String kind, int delta) {
      SettingsComposerLayerActions.moveLayer(s(), cfg, kind, delta);
   }

   boolean composerMoveLayerToIndexNoSave(ModConfig cfg, String kind, int targetIdx) {
      return SettingsComposerLayerActions.moveLayerToIndexNoSave(s(), cfg, kind, targetIdx);
   }

   void composerSelectClear() {
      SettingsComposerSelectionModel.SelectedKind selectedKind = new SettingsComposerSelectionModel.SelectedKind(s().composerSelectedKind);
      SettingsComposerSelectionModel.clear(s().composerSelection, selectedKind);
      s().composerSelectedKind = selectedKind.value;
   }

   void composerSelectSingle(String kind) {
      SettingsComposerSelectionModel.SelectedKind selectedKind = new SettingsComposerSelectionModel.SelectedKind(s().composerSelectedKind);
      SettingsComposerSelectionModel.single(s().composerSelection, selectedKind, kind);
      s().composerSelectedKind = selectedKind.value;
   }

   void composerSelectToggle(String kind) {
      SettingsComposerSelectionModel.SelectedKind selectedKind = new SettingsComposerSelectionModel.SelectedKind(s().composerSelectedKind);
      SettingsComposerSelectionModel.toggle(s().composerSelection, selectedKind, kind);
      s().composerSelectedKind = selectedKind.value;
   }

   boolean composerSelectionContains(String kind) {
      return SettingsComposerSelectionModel.contains(s().composerSelection, kind);
   }

   int composerSelectionSize() {
      return s().composerSelection.size();
   }

   String composerSelectionPrimary() {
      return SettingsComposerSelectionModel.primary(s().composerSelection);
   }

   int[] composerSelectionBounds() {
      return SettingsComposerSelectionModel.bounds(s().composerSelectionBoundsF());
   }

   float[] composerSelectionBoundsF() {
      return SettingsComposerSelectionModel.boundsF(
         s().composerSelection,
         s().composerElScreenXF,
         s().composerElScreenYF,
         s().composerElScreenWF,
         s().composerElScreenHF
      );
   }

   boolean composerHitGroupHandle(double mouseX, double mouseY) {
      return SettingsComposerTransformModel.hitGroupHandle(s(), mouseX, mouseY);
   }

   void composerBeginGroupDrag(LabelComposition comp, double mouseX, double mouseY) {
      SettingsComposerTransformModel.beginGroupDrag(s(), comp, mouseX, mouseY);
   }

   void composerBeginGroupResize(ModConfig cfg, LabelComposition comp, double mouseX, double mouseY) {
      SettingsComposerTransformModel.beginGroupResize(s(), cfg, comp, mouseX, mouseY);
   }

   int[] composerCanvasInnerRect() {
      return SettingsComposerCanvasViewport.innerRect(s());
   }

   int composerGutterPx() {
      return SettingsComposerCanvasViewport.gutterPx(s());
   }

   float[] composerClampGroupDelta(ModConfig cfg, LabelComposition comp, float[] startOffX, float[] startOffY, float dxWorld, float dyWorld) {
      return SettingsComposerCanvasViewport.clampGroupDelta(s(), startOffX, startOffY, dxWorld, dyWorld);
   }

   void composerClampElementOffsets(ModConfig cfg, LabelComposition comp, String kind) {
      SettingsComposerCanvasViewport.clampElementOffsets(s(), cfg, comp, kind);
   }

   boolean composerCanvasInnerContains(double mouseX, double mouseY) {
      return SettingsComposerCanvasViewport.innerContains(s(), mouseX, mouseY);
   }

   int composerHandleDraw() {
      return SettingsComposerCanvasViewport.handleDraw(s());
   }

   int composerHandleHit() {
      return SettingsComposerCanvasViewport.handleHit(s());
   }

   float composerSnapThreshold() {
      return SettingsComposerCanvasViewport.snapThreshold(s());
   }

   int composerCheckerTileSize(int w, int h) {
      return SettingsComposerCanvasViewport.checkerTileSize(w, h);
   }

   String composerHitElement(double mouseX, double mouseY, LabelComposition comp) {
      return SettingsComposerHitModel.hitElement(
         mouseX,
         mouseY,
         comp,
         s().composerKinds(comp),
         s().composerElScreenXF,
         s().composerElScreenYF,
         s().composerElScreenWF,
         s().composerElScreenHF
      );
   }

   /**
    * Returns the handle index 0..7 (TL, T, TR, R, BR, B, BL, L) that contains the cursor,
    * or -1 if none.
    */
   int composerHitSelectedHandleIndex(double mouseX, double mouseY) {
      if (s().composerSelectedKind == null || s().composerSelectedKind.isBlank()) return -1;
      int idx = s().composerKindIndex(s().composerSelectedKind);
      if (idx < 0 || s().composerElScreenW[idx] <= 0 || s().composerElScreenH[idx] <= 0) return -1;
      int[] c = SettingsComposerCanvasViewport.handleCenters(
         s(), s().composerElScreenX[idx], s().composerElScreenY[idx], s().composerElScreenW[idx], s().composerElScreenH[idx]
      );
      return SettingsComposerHitModel.hitHandleIndex(mouseX, mouseY, c, s().composerHandleHit(), null);
   }

   void composerUpdateDrag(ModConfig cfg, LabelComposition comp, double mouseX, double mouseY) {
      SettingsComposerTransformModel.updateDrag(s(), cfg, comp, mouseX, mouseY);
   }

   void composerApplySelectionScaleFromSnapshot(
      ModConfig cfg,
      LabelComposition comp,
      Set<String> selectedKinds,
      float[] startScaleX,
      float[] startScaleY,
      float[] startWorldX,
      float[] startWorldY,
      double centerWorldX,
      double centerWorldY,
      float factor
   ) {
      SettingsComposerTransformModel.applySelectionScaleFromSnapshot(
         s(),
         cfg,
         comp,
         selectedKinds,
         startScaleX,
         startScaleY,
         startWorldX,
         startWorldY,
         centerWorldX,
         centerWorldY,
         factor
      );
   }

   void composerUpdateResize(ModConfig cfg, LabelComposition comp, double mouseX, double mouseY) {
      SettingsComposerTransformModel.updateResize(s(), cfg, comp, mouseX, mouseY);
   }

   String composerKindForIndex(int idx) {
      return SettingsComposerSelectionModel.kindForIndex(idx);
   }

   int[] composerMarqueeRect() {
      return SettingsComposerTransformModel.marqueeRect(s());
   }

   void composerCommitMarquee() {
      SettingsComposerTransformModel.commitMarquee(s());
   }

   void registerStylistLeftScrollWidget(AbstractWidget widget) {
      s().stylistLeftScrollContentBottom = SettingsStylistLeftScrollModel.registerWidget(
         widget,
         s().stylistLeftScrollWidgets,
         s().stylistLeftScrollBaseYByWidget,
         s().stylistLeftScrollDesiredVisible,
         s().stylistLeftScrollDesiredActive,
         s().stylistLeftScrollContentBottom
      );
   }

   void updateStylistLeftScrollPositions() {
      SettingsStylistLeftScrollModel.UpdateResult result = SettingsStylistLeftScrollModel.updatePositions(
         s().stylistLeftScrollWidgets,
         s().stylistLeftScrollBaseYByWidget,
         s().stylistLeftScrollDesiredVisible,
         s().stylistLeftScrollDesiredActive,
         s().stylistLeftScroll,
         s().stylistLeftScrollTop,
         s().stylistLeftScrollBottom,
         s().stylistLeftScrollContentBottom,
         s().stylistHsvSquareBaseY,
         s().stylistHsvHueBaseY
      );
      s().stylistLeftScroll = result.scroll();
      s().stylistHsvSquareY = result.hsvSquareY();
      s().stylistHsvHueY = result.hsvHueY();
   }

   boolean isMouseOverStylistLeftPanel(double mouseX, double mouseY) {
      return SettingsComposerPanelGeometry.paddedPanelContains(s().stylistLeftX, s().stylistLeftY, s().stylistLeftW, s().stylistLeftH, 6, 6, 0, mouseX, mouseY);
   }

   boolean isMouseOverComposerPropsPanel(double mouseX, double mouseY) {
      return SettingsComposerPanelGeometry.paddedPanelContains(
         s().composerPropsPanelX, s().composerPropsPanelY, s().composerPropsPanelW, s().composerPropsPanelH, 6, 6, 0, mouseX, mouseY
      );
   }

   void renderWaypointLabelStylistPanels(GuiGraphics g, int mouseX, int mouseY) {
      SettingsStylistRenderCoordinator.renderWaypointLabelStylistPanels(s(), g, mouseX, mouseY);
   }

   void renderComposerPropsWidgets(GuiGraphics g, int mouseX, int mouseY, float delta) {
      SettingsStylistRenderCoordinator.renderComposerPropsWidgets(s(), g, mouseX, mouseY, delta);
   }

   void composerConfigurePreviewWaypoint(ModConfig cfg, LabelComposition comp) {
      SettingsComposerPreviewModel.configurePreviewWaypoint(
         s().stylistPreviewWaypoint,
         s().detachedStylistWaypoint,
         cfg,
         comp,
         s().activeLabelPreset
      );
   }

   int composerPreviewDistanceBlocks() {
      return SettingsComposerPreviewModel.previewDistanceBlocks(s().detachedStylistWaypoint, s().minecraft, s().composerPreviewDistIdx, SettingsScreen.STYLIST_PREVIEW_DISTANCES);
   }

   int composerKindIndex(String kind) {
      return SettingsComposerSelectionModel.index(kind);
   }

   Identifier composerLayerIcon(String kind) {
      return switch (kind) {
         case "icon" -> SettingsScreen.LAYER_PINPOINT_ICON;
         case "text" -> SettingsScreen.LAYER_TEXT_ICON;
         case "distance" -> SettingsScreen.LAYER_DISTANCE_ICON;
         case "shape" -> SettingsScreen.LAYER_SHAPE_ICON;
         default -> null;
      };
   }

   LabelCompositionRenderer.CompositionLayout composerLayout(ModConfig cfg, LabelComposition comp) {
      if (cfg == null || comp == null || s().font == null) {
         return null;
      }
      s().composerConfigurePreviewWaypoint(cfg, comp);
      int dist = s().composerPreviewDistanceBlocks();
      return SettingsComposerCanvasModel.layout(s().font, cfg, comp, s().stylistPreviewWaypoint, dist);
   }
}
