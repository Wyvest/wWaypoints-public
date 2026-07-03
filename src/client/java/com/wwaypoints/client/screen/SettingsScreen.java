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
import net.minecraft.client.renderer.RenderPipelines;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.screens.Screen;
// InputConstants.Key (InputConstants.Key is nested)
// InputConstants.Type (InputConstants.Type is nested)
import org.lwjgl.glfw.GLFW;

@Environment(EnvType.CLIENT)
public class SettingsScreen extends Screen implements PresetLibraryScreen.PresetLibraryParent {
   static final Gson COMPOSER_UNDO_GSON = new Gson();
   private static final int COMPOSER_UNDO_LIMIT = 80;
   static final float COMPOSER_ELEMENT_SCALE_MAX = 2.0F;
   static final float COMPOSER_ELEMENT_SCALE_MIN = 0.25F;
   static final float COMPOSER_LABEL_HEIGHT_MIN_BLOCKS = 1.0F;
   static final float COMPOSER_LABEL_HEIGHT_MAX_BLOCKS = 3.0F;
   static final float COMPOSER_DEFAULT_LABEL_HEIGHT_BLOCKS = 2.5F;
   static final float COMPOSER_LABEL_HEIGHT_PIXELS_PER_BLOCK = 32.0F;
   private static final int TAB_STRIP_HEIGHT = 24;
   private static final int TAB_STRIP_GAP = 4;
   final Screen parent;
   SettingsScreen.Page page = SettingsScreen.Page.GENERAL;
   Component statusMessage;
   long statusMessageUntilMs;
   final SettingsFactoryResetPopup factoryResetPopup = new SettingsFactoryResetPopup();
   final UiTooltips tooltips = new UiTooltips();
   final List<SettingsHeader> headers = new ArrayList<>();
   final List<RowText> rowTexts = new ArrayList<>();
   final List<RowText> stylistRowTexts = new ArrayList<>();
   final List<AbstractWidget> fixedWidgets = new ArrayList<>();
   final List<SettingsSidebarRow> sidebarRows = new ArrayList<>();
   final List<SettingsTabStripRow> tabStripRows = new ArrayList<>();
   final List<SettingsTabStripRow> secondaryTabStripRows = new ArrayList<>();
   final PillIndicator sidebarIndicator = new PillIndicator();
   final PillIndicator primaryTabIndicator = new PillIndicator();
   final PillIndicator secondaryTabIndicator = new PillIndicator();
   SettingsPillGroup pillPressGroup = SettingsPillGroup.NONE;
   int pillPressHoverIdx = -1;
   long pillLastTickMs = 0L;
   final List<ContentCard> contentCards = new ArrayList<>();
   final List<DynamicActiveBinding> dynamicActiveBindings = new ArrayList<>();
   int importSubTab = 0;
   final Map<KeyMapping, UiButton> keybindButtons = new IdentityHashMap<>();
   final SettingsSearchState searchState = new SettingsSearchState();
   final List<RowActionTarget> rowActionTargets = new ArrayList<>();
   List<Component> floatingTooltip;
   int panelLeft;
   int panelTop;
   int panelWidth;
   int panelBottom;
   int panelRight;
   int sidebarLeft;
   int sidebarRight;
   int sidebarWidth;
   int contentTop;
   int contentBottom;
   float screenScale = 1.0F;
   static final Identifier EXPAND_ICON_WINDOWED = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/expand_windowed.png");
   static final Identifier EXPAND_ICON_MAXIMIZED = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/expand_maximized.png");
   static final Identifier CLOSE_ICON = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/close.png");
   private static final Identifier LAYER_TEXT_ICON = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/layer_text.png");
   private static final Identifier LAYER_DISTANCE_ICON = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/layer_distance.png");
   private static final Identifier LAYER_PINPOINT_ICON = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/layer_icon.png");
   private static final Identifier LAYER_SHAPE_ICON = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/layer_shape.png");
   static final Identifier LAYER_BLOCK_RENDER_ICON = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/block_render.png");
   static final Identifier APPLY_TO_ALL_ICON = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/apply_to_all.png");
   static final Identifier ROTATE_ICON = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/rotate.png");
   static final Identifier NAV_GLOBAL_ICON = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/nav_global.png");
   static boolean windowedMode = true;
   private static final long MODE_ANIM_DURATION_MS = 200L;
   static final long SCALE_ANIM_DURATION_MS = 240L;
   static final long STYLIST_OPEN_ANIM_DURATION_MS = 235L;
   long modeAnimStartMs;
   boolean modeAnimActive;
   final UiSurfaceScaleTransition scaleSurfaceTransition = new UiSurfaceScaleTransition();
   int animFromLeft;
   int animFromTop;
   int animFromRight;
   int animFromBottom;
   int frameLeft;
   int frameTop;
   int frameRight;
   int frameBottom;
   int prevScreenW = -1;
   int prevScreenH = -1;
   int lastActualGuiWidth = -1;
   int lastActualGuiHeight = -1;
   AbstractWidget expandButton;
   long screenOpenAnimStartMs;
   int contentScroll;
   int contentMaxScroll;
   final Map<AbstractWidget, Integer> contentBaseY = new IdentityHashMap<>();
   final Map<AbstractWidget, Boolean> contentBaseActive = new IdentityHashMap<>();
   SettingsScreen.Page lastPage = SettingsScreen.Page.GENERAL;
   long deferredRefreshAtMs;
   KeyMapping editingKeyMapping;
   SettingsScreen.Page editingKeybindPage;
   EditBox settingsSearchBox;
   boolean searchFilterMode;
   boolean searchRowTextAllowed;
   boolean searchIndexingMode;
   SettingsScreen.Page searchIndexPage;
   String searchIndexSection;
   SettingsScreen.Page searchBuildPage;
   boolean searchBuildPageHeaderAdded;
   String pendingSearchSectionHeader;
   String currentSectionHeader;
   SettingsScreen.Page jumpHighlightPage;
   String jumpHighlightSection;
   String jumpHighlightLabel;
   long jumpHighlightUntilMs;
   int jumpHighlightBaseX = -1;
   int jumpHighlightBaseY = -1;
   int jumpHighlightW;
   int jumpHighlightH;
   static long handCursorHandle;
   static long arrowCursorHandle;
   List<WaypointTemplates.Template> templates = List.of();
   int templatesScrollRow;
   int templatesSelectedIdx = -1;
   int templatesListX;
   int templatesListY;
   int templatesListW;
   int templatesListH;
   int templatesVisibleRows;
   int templatesRowH;
   final Map<String, List<AbstractWidget>> templatesRowWidgets = new HashMap<>();
   final Map<String, Double> templatesAnimatedRows = new HashMap<>();
   boolean templatesDragActive, templatesDragMoved;
   int templatesDragStartIdx;
   int templatesDragTargetIdx = -1;
   double templatesDragStartY, templatesDragCurrentY;
   String templatesDraggingName;
   EditBox templatesRenameBox;
   String templatesEditingName, templatesLastNameClick;
   long templatesLastNameClickMs, templatesImportModalOpenedAtMs;
   boolean templatesImportModalOpen;
   private static final int[] STYLIST_PREVIEW_DISTANCES = new int[]{10, 50, 200, 1000, 10000, 100000};
   final Waypoint stylistPreviewWaypoint = new Waypoint(
      "stylist_preview", BlockPos.ZERO, "wWaypoint", 16777215, "minecraft:grass_block", false, Waypoint.Type.NORMAL
   );
   float stylistPreviewHueDeg = 209.0F;
   float stylistPreviewS = 0.70F;
   float stylistPreviewV = 1.0F;
   boolean stylistPreviewColorDirty;
   long stylistLastPreviewColorChangeAtMs;
   private int stylistLeftX;
   private int stylistLeftY;
   private int stylistLeftW;
   private int stylistLeftH;
   private int stylistRightX;
   private int stylistRightY;
   private int stylistRightW;
   private int stylistRightH;
   boolean stylistCompactRows;
   private int stylistRowGap;
   int stylistRowLabelX;
   int stylistRowLabelW;
   int stylistRowControlX;
   int stylistRowControlW;
   int stylistHsvSquareX;
   int stylistHsvSquareY;
   int stylistHsvSquareSize;
   int stylistHsvHueX;
   int stylistHsvHueY;
   int stylistHsvHueW;
   boolean stylistHsvDragSv;
   boolean stylistHsvDragHue;
   double stylistLeftScroll;
   int stylistLeftScrollTop;
   int stylistLeftScrollBottom;
   int stylistLeftScrollContentBottom;
   private int stylistHsvSquareBaseY;
   private int stylistHsvHueBaseY;
   final List<AbstractWidget> stylistLeftScrollWidgets = new ArrayList<>();
   final Map<AbstractWidget, Integer> stylistLeftScrollBaseYByWidget = new IdentityHashMap<>();
   final Map<AbstractWidget, Boolean> stylistLeftScrollDesiredVisible = new IdentityHashMap<>();
   final Map<AbstractWidget, Boolean> stylistLeftScrollDesiredActive = new IdentityHashMap<>();
   String composerSelectedKind = "";
   String composerDefaultTextDraft = "";
   final LinkedHashSet<String> composerSelection = new LinkedHashSet<>();
   boolean composerDragActive;
   final SettingsComposerUndoModel composerUndoModel = new SettingsComposerUndoModel(COMPOSER_UNDO_LIMIT);
   boolean composerSelectionNeedsInitOnRelease;
   double composerDragStartMx;
   double composerDragStartMy;
   final float[] composerDragStartOffX = new float[4];
   final float[] composerDragStartOffY = new float[4];
   boolean composerResizeActive;
   int composerResizeHandleIdx = -1;
   double composerResizeStartDistance;
   float composerResizeStartScale;
   float composerResizeStartScaleY;
   float composerResizeStartHalfW;
   float composerResizeStartHalfH;
   final float[] composerResizeStartScaleMulti = new float[4];
   final float[] composerResizeStartScaleMultiY = new float[4];
   final float[] composerResizeStartOffX = new float[4];
   final float[] composerResizeStartOffY = new float[4];
   final float[] composerResizeStartWorldX = new float[4];
   final float[] composerResizeStartWorldY = new float[4];
   float composerResizeStartGroupOffX;
   float composerResizeStartGroupOffY;
   double composerResizeGroupCenterX;
   double composerResizeGroupCenterY;
   double composerResizeCenterX;
   double composerResizeCenterY;
   double composerResizeOutX;
   double composerResizeOutY;
   double composerResizeStartProj;
   double composerResizeStartCenterWorldX;
   double composerResizeStartCenterWorldY;
   boolean composerMarqueeActive;
   boolean composerMarqueeAdditive;
   double composerMarqueeStartX;
   double composerMarqueeStartY;
   double composerMarqueeCurX;
   double composerMarqueeCurY;
   final LinkedHashSet<String> composerMarqueeBaseline = new LinkedHashSet<>();
   boolean composerLayerDragActive;
   String composerLayerDragKind = "";
   double composerLayerDragStartY;
   double composerLayerDragCurY;
   double composerLayerDragAnchorOffY;
   boolean composerLayerDragMoved;
   boolean composerContextMenuOpen;
   int composerContextMenuX;
   int composerContextMenuY;
   final List<ComposerContextAction> composerContextMenuActions = new ArrayList<>();
   int composerPreviewDistIdx = 0;
   float composerCanvasScale = 2.0F;
   /** Canvas-only multiplier so the stylist preview is editable-sized. Applied post-clamp via
    *  fovScaleMul so the bbox matches the rendered visual.
    *  Set to 1.4 so the canvas at 100% zoom shows what 35% of the prior 4.0Ã— boost did. */
   static final float STYLIST_CANVAS_BOOST = 1.4F;
   /** Rename mode for the preset selector header. When ON, the dropdown is replaced by an EditBox. */
   boolean composerPresetRenameActive = false;
   EditBox composerPresetRenameBox = null;
   float composerCanvasZoom = 1.0F;
   float composerCanvasPanX = 0.0F;
   float composerCanvasPanY = 0.0F;
   boolean composerPanActive;
   double composerPanStartMx;
   double composerPanStartMy;
   float composerPanStartX;
   float composerPanStartY;
   boolean composerLabelHeightDragActive;
   double composerLabelHeightDragStartY;
   float composerLabelHeightDragStartValue;
   boolean composerCheckerboard = true;
   boolean composerCenterGuides = true;
   long composerColorPreviewAnimMs = 0L;
   boolean composerColorPreviewAnimExpanding = false;
   boolean composerPreviewColorPickerOpen = false;
   final int[] composerPreviewColorSwatchRect = new int[4];
   final int[] composerPreviewColorHexRect = new int[4];
   final int[] composerPreviewColorOverlayRect = new int[4];
   final int[] composerZoomBadgeRect = new int[4];
   long composerContextMenuOpenedAtMs = 0L;
   boolean composerContextMenuClosing;
   long composerContextMenuClosingAtMs = 0L;
   float composerContextMenuClosingFromEased = 1.0F;
   LabelPreset activeLabelPreset;
   Waypoint detachedStylistWaypoint;
   Runnable detachedStylistOnSave;
   HopliteAppearanceScreen.Kind specialStylistKind;
   boolean detachedStylistConfigPrepared;
   LabelComposition detachedOriginalDefaultComposition;
   LabelGlobals detachedOriginalGlobals;
   static final long COMPOSER_CTX_MENU_ANIM_MS = 150L;
   int composerRowH = 20;
   int composerRowGap = 4;
   int composerPalettePanelX;
   int composerPalettePanelY;
   int composerPalettePanelW;
   int composerPalettePanelH;
   int composerLayersPanelX;
   int composerLayersPanelY;
   int composerLayersPanelW;
   int composerLayersPanelH;
   int composerCanvasX;
   int composerCanvasY;
   int composerCanvasW;
   int composerCanvasH;
   int composerPropsPanelX;
   int composerPropsPanelY;
   int composerPropsPanelW;
   int composerPropsPanelH;
   String composerPropsTitle = "";
   Identifier composerPropsTitleIcon;
   int composerPropsTitleX;
   int composerPropsTitleY;
   int composerPropsTitleW;
   double composerPropsScroll;
   int composerPropsScrollTop;
   int composerPropsScrollBottom;
   int composerPropsScrollContentBottom;
   final List<AbstractWidget> composerPropsScrollWidgets = new ArrayList<>();
   final Map<AbstractWidget, Integer> composerPropsScrollBaseYByWidget = new IdentityHashMap<>();
   final Map<AbstractWidget, Boolean> composerPropsScrollDesiredVisible = new IdentityHashMap<>();
   final Map<AbstractWidget, Boolean> composerPropsScrollDesiredActive = new IdentityHashMap<>();
   final List<RowText> composerPropRowTexts = new ArrayList<>();
   final Map<String, ComposerDisclosureState> composerDisclosureStates = new LinkedHashMap<>();
   final Map<String, ComposerDisclosureClip> composerDisclosureClips = new LinkedHashMap<>();
   final Map<AbstractWidget, String> composerPropsDisclosureKeyByWidget = new IdentityHashMap<>();
   final Map<RowText, String> composerPropsDisclosureKeyByRow = new IdentityHashMap<>();
   AbstractWidget composerPresetResetButton;
   AbstractWidget composerApplyPresetButton;
   PresetLibraryScreen embeddedPresetLibrary;
   boolean embeddedPresetMouseActive;
   boolean forceComposerStylist;
   long stylistOpenAnimStartMs;
   String composerPropsActiveDisclosureKey;
   final Map<String, Boolean> composerShapeUniformScaleByKind = new HashMap<>();
   final int[] composerElScreenX = new int[4];
   final int[] composerElScreenY = new int[4];
   final int[] composerElScreenW = new int[4];
   final int[] composerElScreenH = new int[4];
   final float[] composerElScreenXF = new float[4];
   final float[] composerElScreenYF = new float[4];
   final float[] composerElScreenWF = new float[4];
   final float[] composerElScreenHF = new float[4];
   float composerSnapGX = Float.NaN;
   float composerSnapGY = Float.NaN;
   private static final int SNAP_NONE = 0;
   private static final int SNAP_L = 1;
   private static final int SNAP_CX = 2;
   private static final int SNAP_R = 3;
   private static final int SNAP_T = 1;
   private static final int SNAP_CY = 2;
   private static final int SNAP_B = 3;
   private static final int SNAP_TIER_CANVAS_CENTER = 0;
   private static final int SNAP_TIER_OTHER = 1;
   int composerSnapLockAnchorX = 0;
   int composerSnapLockAnchorY = 0;
   int composerSnapLockTierX = 1;
   int composerSnapLockTierY = 1;
   float composerSnapLockTargetX = Float.NaN;
   float composerSnapLockTargetY = Float.NaN;
   float composerSnapStartL;
   float composerSnapStartCX;
   float composerSnapStartR;
   float composerSnapStartT;
   float composerSnapStartCY;
   float composerSnapStartB;

   public SettingsScreen(Screen parent) {
      super(Component.literal("wWaypoints Settings"));
      this.parent = parent;
      this.screenOpenAnimStartMs = System.currentTimeMillis();
   }

   public static SettingsScreen labelPresetStylist(Screen parent, String presetId) {
      ModConfig cfg = WaypointsClient.getConfig();
      if (cfg != null && presetId != null && !presetId.isBlank()) {
         cfg.activeLabelPresetId = presetId;
         WaypointsClient.saveConfig();
      }
      SettingsScreen screen = new SettingsScreen(parent);
      screen.page = SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST;
      screen.lastPage = SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST;
      screen.forceComposerStylist = true;
      screen.stylistOpenAnimStartMs = System.currentTimeMillis();
      return screen;
   }

   public static SettingsScreen waypointLabelStylist(Screen parent, Waypoint waypoint, Runnable onSave) {
      SettingsScreen screen = new SettingsScreen(parent);
      screen.page = SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST;
      screen.lastPage = SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST;
      screen.detachedStylistWaypoint = waypoint;
      screen.detachedStylistOnSave = onSave;
      screen.stylistOpenAnimStartMs = System.currentTimeMillis();
      return screen;
   }

   public static SettingsScreen specialLabelStylist(Screen parent, HopliteAppearanceScreen.Kind kind) {
      SettingsScreen screen = new SettingsScreen(parent);
      screen.page = SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST;
      screen.lastPage = SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST;
      screen.specialStylistKind = kind != null ? kind : HopliteAppearanceScreen.Kind.SUPPLY_DROP;
      screen.detachedStylistWaypoint = SettingsSpecialAppearanceModel.createPreviewWaypoint(
         screen.specialStylistKind,
         SettingsSpecialAppearanceModel.appearance(screen.specialStylistKind, WaypointsClient.getConfig())
      );
      screen.detachedStylistOnSave = screen::persistSpecialStylistWaypoint;
      screen.stylistOpenAnimStartMs = System.currentTimeMillis();
      return screen;
   }

   boolean detachedStylistActive() {
      return this.detachedStylistWaypoint != null;
   }

   boolean specialStylistActive() {
      return this.specialStylistKind != null;
   }

   HopliteAppearanceScreen.Kind detachedSpecialWaypointKind() {
      if (this.specialStylistActive()) {
         return this.specialStylistKind;
      }
      return SettingsSpecialAppearanceModel.kindForWaypoint(this.detachedStylistWaypoint);
   }

   LabelComposition specialPresetComposition(HopliteAppearanceScreen.Kind kind) {
      return SettingsSpecialAppearanceModel.presetComposition(
         kind,
         this.specialStylistActive(),
         SettingsSpecialAppearanceModel.appearance(kind, WaypointsClient.getConfig()),
         WaypointsClient.getConfig()
      );
   }

   LabelGlobals specialPresetGlobals(HopliteAppearanceScreen.Kind kind) {
      return SettingsSpecialAppearanceModel.presetGlobals(
         kind,
         this.specialStylistActive(),
         SettingsSpecialAppearanceModel.appearance(kind, WaypointsClient.getConfig()),
         WaypointsClient.getConfig()
      );
   }

   private void persistSpecialStylistWaypoint() {
      SettingsDetachedStylistState.persistSpecialStylistWaypoint(this);
   }

   boolean detachedWaypointSupportsDeleteOnArrival() {
      return SettingsDetachedStylistState.supportsDeleteOnArrival(this);
   }

   private boolean detachedWaypointDeleteOnArrival() {
      return SettingsDetachedStylistState.deleteOnArrival(this);
   }

   private void setDetachedWaypointDeleteOnArrival(boolean enabled) {
      SettingsDetachedStylistState.setDeleteOnArrival(this, enabled);
   }

   SettingsScreen reopenCurrentPage() {
      SettingsScreen screen = new SettingsScreen(parent);
      screen.page = this.page;
      screen.lastPage = this.lastPage;
      screen.importSubTab = this.importSubTab;
      screen.windowedMode = this.windowedMode;
      screen.forceComposerStylist = this.forceComposerStylist;
      screen.detachedStylistWaypoint = this.detachedStylistWaypoint;
      screen.detachedStylistOnSave = this.detachedStylistOnSave;
      screen.specialStylistKind = this.specialStylistKind;
      return screen;
   }

   protected void init() {
      SettingsInitCoordinator.init(this);
   }

   public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float delta) {
      SettingsScreenRenderCoordinator.render(this, guiGraphics, mouseX, mouseY, delta);
   }

   public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
      if (this.factoryResetPopup.isOpen()) return this.factoryResetPopup.mouseClicked(this, event);
      if (SettingsScaleAnimation.inputBlocked(this)) return true;
      return SettingsComposerMouseController.mouseClicked(this, event, doubleClick, super::mouseClicked);
   }
   public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
      if (this.factoryResetPopup.isOpen()) return this.factoryResetPopup.mouseReleased(this, event);
      if (SettingsScaleAnimation.inputBlocked(this)) return true;
      return SettingsComposerMouseController.mouseReleased(this, event, super::mouseReleased);
   }

   public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dragX, double dragY) {
      if (this.factoryResetPopup.isOpen()) return true;
      if (SettingsScaleAnimation.inputBlocked(this)) return true;
      return SettingsComposerMouseController.mouseDragged(this, event, dragX, dragY, super::mouseDragged);
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
      if (this.factoryResetPopup.mouseScrolled()) return true;
      return SettingsScrollHandler.mouseScrolled(this, mouseX, mouseY, deltaX, deltaY, super::mouseScrolled);
   }

   public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
      if (this.factoryResetPopup.keyPressed(event)) return true;
      return SettingsKeyboardHandler.keyPressed(this, event, super::keyPressed);
   }

   boolean moveSelectedComposerElements(ModConfig cfg, LabelComposition comp, float dx, float dy) {
      return SettingsKeyboardHandler.moveSelectedComposerElements(this, cfg, comp, dx, dy);
   }

   @Override
   public boolean charTyped(net.minecraft.client.input.CharacterEvent event) {
      if (SettingsPageRouter.showingEmbeddedPresetLibrary(this) && this.embeddedPresetLibrary != null && this.embeddedPresetLibrary.charTyped(event)) {
         return true;
      }
      return super.charTyped(event);
   }

   public boolean keyReleased(net.minecraft.client.input.KeyEvent event) {
      if (SettingsKeybindCaptureController.active(this)) {
         return SettingsKeybindCaptureController.handleKeyReleased(this, event);
      } else {
         return super.keyReleased(event);
      }
   }

   public void removed() {
      super.removed();
      if (this.deferredRefreshAtMs > 0L && System.currentTimeMillis() >= this.deferredRefreshAtMs) {
         this.deferredRefreshAtMs = 0L;
         this.init();
      } else {
         if (!this.isSearchActive() && this.page == SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST && !SettingsPageRouter.showingEmbeddedPresetLibrary(this)) {
            SettingsStylistPreviewColorController.maybeSavePreviewColor(this, false);
         }
      }
   }

   @Override
   public void onFilesDrop(List<Path> paths) {
      if (SettingsPageRouter.showingEmbeddedPresetLibrary(this) && this.embeddedPresetLibrary != null) {
         this.embeddedPresetLibrary.onFilesDrop(paths);
      } else if (this.page == Page.TEMPLATES) {
         SettingsTemplatesPage.onFilesDrop(this, paths);
      }
   }

   public void onClose() {
      this.closeScreen();
   }

   void closeScreen() {
      SettingsSearchInteractionCoordinator.resetPointerCursor(this);
      ModConfig cfg = WaypointsClient.getConfig();
      if (this.page == SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST
         && !SettingsPageRouter.showingEmbeddedPresetLibrary(this)
         && cfg != null
         && cfg.defaultLabelComposition != null
         && cfg.labelStylistCenterWhenDone) {
         if (SettingsComposerTransformModel.centerCompositionBounds(
            cfg.defaultLabelComposition,
            () -> this.composerLayout(cfg, cfg.defaultLabelComposition),
            true,
            true,
            () -> SettingsComposerCanvasViewport.computeElementRects(this, cfg, cfg.defaultLabelComposition)
         )) {
            SettingsComposerChangeCoordinator.save(this, cfg, cfg.defaultLabelComposition);
         }
      }
      if (this.detachedStylistActive()) {
         SettingsStylistPreviewColorController.maybeSavePreviewColor(this, true);
         this.restoreDetachedStylistConfig();
         this.detachedStylistWaypoint = null;
      }
      if (this.minecraft != null) {
         this.minecraft.setScreen(this.parent);
         if (this.parent == null) {
            WaypointsClient.scheduleWaylandCursorRegrab(this.minecraft);
         }
      }
   }

   void toggleWindowedMode() {
      this.animFromLeft = this.frameLeft;
      this.animFromTop = this.frameTop;
      this.animFromRight = this.frameRight;
      this.animFromBottom = this.frameBottom;
      windowedMode = !windowedMode;
      this.modeAnimActive = true;
      this.init();
      this.modeAnimStartMs = System.currentTimeMillis();
      // Snap the pill indicators onto the new layout so they do not run their
      // own independent tween concurrently with the frame resize animation.
      // They will be positioned again by the render pass for whichever row is
      // active in the new layout.
      this.sidebarIndicator.reset();
      this.primaryTabIndicator.reset();
      this.secondaryTabIndicator.reset();
   }

   void resetCurrentPageToDefaults() {
      SettingsConfigActions.resetCurrentPageToDefaults(this.minecraft, this.parent, this.page);
   }

   boolean isSearchActive() {
      return this.searchState.isActive();
   }

   boolean matchesSearchRow(String label, String description) {
      return SettingsSearchCoordinator.matchesRow(this, label, description);
   }

   int flushSearchHeaders(int y) {
      return SettingsSearchCoordinator.flushHeaders(this, y);
   }

   String currentSearchMetaLine() {
      return SettingsSearchCoordinator.currentMetaLine(this);
   }

   void addSearchJumpTarget(String meta, String label, int x, int y, int width, int rowH) {
      SettingsSearchCoordinator.addJumpTarget(this, meta, label, x, y, width, rowH);
   }

   int searchResultExtraGap() {
      return SettingsSearchCoordinator.resultExtraGap(this);
   }

   int resultCardX() {
      return SettingsSearchCoordinator.resultCardX(this);
   }

   int resultCardW() {
      return SettingsSearchCoordinator.resultCardW(this);
   }

   boolean matchesJumpHighlight(String label) {
      return SettingsSearchCoordinator.matchesJumpHighlight(this, label);
   }

   void onSearchQueryChanged(String query) {
      SettingsSearchCoordinator.onQueryChanged(this, query);
   }

   void recordSearchEntry(String label, String description) {
      SettingsSearchInteractionCoordinator.recordSearchEntry(this, label, description);
   }

   void refreshPage() {
      this.init();
   }

   void clearSearchIndexBuildArtifacts() {
      this.clearWidgets();
      this.tooltips.clear();
      this.floatingTooltip = null;
      this.headers.clear();
      this.rowTexts.clear();
      this.stylistRowTexts.clear();
      this.fixedWidgets.clear();
      this.keybindButtons.clear();
      this.contentBaseY.clear();
      this.contentBaseActive.clear();
      this.dynamicActiveBindings.clear();
      this.sidebarRows.clear();
      this.tabStripRows.clear();
      this.secondaryTabStripRows.clear();
      this.contentCards.clear();
      this.searchState.clearJumpTargets();
      this.rowActionTargets.clear();
      this.stylistLeftScrollWidgets.clear();
      this.stylistLeftScrollBaseYByWidget.clear();
      this.stylistLeftScrollDesiredVisible.clear();
      this.stylistLeftScrollDesiredActive.clear();
   }

   List<SettingsSearchResult> currentSearchResults() {
      return this.searchState.currentResults();
   }

   void renderJumpHighlight(GuiGraphics guiGraphics) {
      SettingsSearchInteractionCoordinator.renderJumpHighlight(this, guiGraphics);
   }

   void scheduleDeferredRefresh() {
      this.deferredRefreshAtMs = System.currentTimeMillis() + 140L;
   }

   void resetNavigationIndicators() {
      this.sidebarIndicator.reset();
      this.primaryTabIndicator.reset();
      this.secondaryTabIndicator.reset();
   }

   void openSpecialLabelStylist(HopliteAppearanceScreen.Kind kind) {
      if (this.minecraft != null) {
         ScreenPopupHost.open(this, SettingsScreen.specialLabelStylist(this, kind));
      }
   }

   void openChildScreen(Screen screen) {
      if (this.minecraft != null && screen != null) {
         this.minecraft.setScreen(screen);
      }
   }

   int panelLeft() {
      return this.panelLeft;
   }

   int panelRight() {
      return this.panelRight;
   }

   int panelWidth() {
      return this.panelWidth;
   }

   int contentBottom() {
      return this.contentBottom;
   }

   Font screenFont() {
      return this.font;
   }

   Minecraft minecraftClient() {
      return this.minecraft;
   }

   void addSettingsWidget(AbstractWidget widget) {
      this.addRenderableWidget(widget);
   }

   void clearSettingsWidgets() {
      this.clearWidgets();
   }

   void setSearchPageAndSection(SettingsScreen.Page page, String section) {
      this.page = page;
      this.currentSectionHeader = section;
   }

   void setSearchRowTextAllowed(boolean allowed) {
      this.searchRowTextAllowed = allowed;
   }

   void addRowActionTarget(RowActionTarget target) {
      this.rowActionTargets.add(target);
   }

   void setJumpHighlightBounds(int x, int y, int w, int h) {
      this.jumpHighlightBaseX = x;
      this.jumpHighlightBaseY = y;
      this.jumpHighlightW = w;
      this.jumpHighlightH = h;
   }

   void confirmResetAllSettings() {
      SettingsConfigActions.resetAllSettings(this.minecraft, this.parent, this.page);
   }

   void updatePointerCursor(int mouseX, int mouseY) {
      SettingsSearchInteractionCoordinator.updatePointerCursor(this, mouseX, mouseY);
   }

   boolean embeddedPresetLibraryHit(double x, double y) {
      return SettingsPageRouter.embeddedPresetLibraryHit(this, x, y);
   }

   int currentBuiltContentBottom(int floorY) {
      return SettingsContentLayout.currentBuiltBottom(
         floorY, this.rowTexts, this.headers, this.children(), this.fixedWidgets, row -> row.boxHeight
      );
   }

   void buildWaypointLabelStylistPage(int startY, int rowH, int rowGap) {
      this.buildLabelComposerPage(startY, rowH, rowGap);
   }

   void syncActiveLabelPresetIntoConfig() {
      SettingsActiveLabelPresetState.syncIntoConfig(this);
   }

   boolean resetActiveLabelPreset(ModConfig cfg) {
      return SettingsActiveLabelPresetState.resetActiveLabelPreset(this, cfg);
   }

   @Override
   public void onPresetLibraryClosed() {
      SettingsActiveLabelPresetState.onPresetLibraryClosed(this);
   }

   @Override
   public void openPresetForEditing(String presetId) {
      SettingsActiveLabelPresetState.openPresetForEditing(this, presetId);
   }

   void switchActivePresetForEditing(String presetId) {
      SettingsActiveLabelPresetState.switchActivePresetForEditing(this, presetId);
   }

   void prepareDetachedStylistConfig() {
      SettingsDetachedStylistState.prepareConfig(this);
   }

   /** Refreshes the in-screen composer state from the current waypoint without re-snapshotting originals. */
   void loadDetachedComposerStateFromWaypoint(ModConfig cfg) {
      SettingsDetachedStylistState.loadComposerStateFromWaypoint(this, cfg);
   }

   /**
    * True if the waypoint's stored composition + globals exactly match its source preset (including
    * icon source). Used to decide whether the standalone-Stylist "Restore Preset" button is
    * actionable.
    */
   boolean detachedWaypointMatchesPreset() {
      Waypoint waypoint = this.detachedStylistWaypoint;
      HopliteAppearanceScreen.Kind specialKind = this.detachedSpecialWaypointKind();
      return SettingsComposerPresetActions.detachedWaypointMatchesPreset(
         waypoint,
         specialKind,
         specialKind != null ? this.specialPresetComposition(specialKind) : null,
         specialKind != null ? this.specialPresetGlobals(specialKind) : null
      );
   }

   boolean detachedWaypointMatchesPresetIgnoringSourcedFields() {
      Waypoint waypoint = this.detachedStylistWaypoint;
      HopliteAppearanceScreen.Kind specialKind = this.detachedSpecialWaypointKind();
      return SettingsComposerPresetActions.detachedWaypointMatchesPresetIgnoringSourcedFields(
         waypoint,
         specialKind,
         specialKind != null ? this.specialPresetComposition(specialKind) : null,
         specialKind != null ? this.specialPresetGlobals(specialKind) : null
      );
   }

   boolean primaryComposerSelectionMatchesPresetOrigin(LabelComposition comp) {
      return SettingsComposerPresetActions.primarySelectionMatchesPresetOrigin(
         this.activeLabelPreset,
         comp,
         this.composerSelection,
         COMPOSER_UNDO_GSON
      );
   }

   boolean primaryComposerPresetMatchesResetSource(ModConfig cfg, LabelComposition comp) {
      return SettingsComposerPresetActions.primaryPresetMatchesResetSource(this.activeLabelPreset, cfg, comp);
   }

   String detachedWaypointName() {
      return SettingsDetachedStylistState.waypointName(this);
   }

   void setDetachedWaypointName(String raw) {
      SettingsDetachedStylistState.setWaypointName(this, raw);
   }

   void applyDetachedWaypointPreset(LabelPreset preset) {
      SettingsComposerPresetActions.applyDetachedWaypointPreset(this, preset);
   }

   boolean applyDetachedWaypointChangesToPreset(ModConfig cfg, LabelComposition comp) {
      return SettingsDetachedStylistState.applyChangesToPreset(this, cfg, comp);
   }

   boolean restoreDetachedWaypointElementFromPreset(ModConfig cfg, LabelComposition comp, String kind) {
      return SettingsDetachedStylistState.restoreElementFromPreset(this, cfg, comp, kind);
   }

   void persistDetachedWaypointStyle(ModConfig cfg, LabelComposition comp) {
      SettingsDetachedStylistState.persistWaypointStyle(this, cfg, comp);
   }

   void restoreDetachedStylistConfig() {
      SettingsDetachedStylistState.restoreConfig(this);
   }

   void persistActiveLabelPreset(ModConfig cfg, LabelComposition comp) {
      SettingsActiveLabelPresetState.persistActiveLabelPreset(this, cfg, comp);
   }

   /**
    * After a preset is saved, any waypoint that points to this preset and whose stored composition
    * still exactly matches the OLD preset is by definition uncustomized â€” clear its baked copy so
    * lazy resolution picks up the new preset on next render.
    */
   void composerExitPresetRename(boolean commit) {
      if (!this.composerPresetRenameActive) return;
      if (!commit && this.composerPresetRenameBox != null && this.activeLabelPreset != null) {
         // Cancel: revert to last-committed name. (Responder writes live so we'd need to remember old name; for simplicity, leave whatever was typed.)
      }
      this.composerPresetRenameActive = false;
      this.composerPresetRenameBox = null;
      this.init();
   }

   void buildLabelComposerPage(int startY, int rowH, int rowGap) {
      SettingsComposerPanelBuilder.buildLabelComposerPage(this, startY, rowH, rowGap);
   }

   int composerAddDetachedWaypointNameControl(int y, int rowH, int rowGap) {
      return SettingsComposerDetachedControls.addWaypointName(
         this.font,
         y,
         rowH,
         rowGap,
         this.specialStylistActive(),
         this.specialStylistKind,
         this::detachedWaypointName,
         this::setDetachedWaypointName,
         this::composerAddControlRow
      );
   }

   int composerAddSelectedElementControls(int y, int rowH, int rowGap, ModConfig cfg, LabelComposition comp, Object selected) {
      return SettingsComposerSelectionControls.addSelectedElementControls(this, y, rowH, rowGap, cfg, comp, selected);
   }

   int composerAddDetachedDeleteOnArrivalControl(int y, int rowH, int rowGap) {
      return SettingsComposerDetachedControls.addDeleteOnArrival(
         y,
         rowH,
         rowGap,
         this::composerAddSectionHeader,
         this::composerAddControlRow,
         this::detachedWaypointDeleteOnArrival,
         this::setDetachedWaypointDeleteOnArrival
      );
   }

   void composerAddPresetResetControls(ModConfig cfg, LabelComposition comp, int rowH) {
      SettingsComposerPresetActions.addPresetResetControls(this, cfg, comp, rowH);
   }

   int composerAddMultiSelectionControls(int y, int rowH, int rowGap, ModConfig cfg, LabelComposition comp) {
      return SettingsComposerSelectionControls.addMultiSelectionControls(this, y, rowH, rowGap, cfg, comp);
   }

   void composerResetElement(LabelComposition comp, String kind) {
      SettingsComposerElementActions.resetElement(this, comp, kind);
   }

   boolean composerResetElementFromPresetOrigin(LabelComposition comp, String kind) {
      return SettingsComposerElementActions.resetElementFromPresetOrigin(this, comp, kind);
   }

   void buildLabelComposerSearchIndex() {
      this.currentSectionHeader = "Labels";
      SettingsSearchIndex.addLabelComposerEntries(this::recordSearchEntry);
   }

   String composerDisclosureKey(String kind, String property) {
      return SettingsComposerPropsCoordinator.disclosureKey(kind, property);
   }

   float composerDisclosureProgress(String key, boolean expanded) {
      return SettingsComposerPropsCoordinator.disclosureProgress(this, key, expanded);
   }

   void composerStartDisclosureAnimation(String key, boolean expanded) {
      SettingsComposerPropsCoordinator.startDisclosureAnimation(this, key, expanded);
   }

   boolean updateComposerDisclosureAnimations() {
      return SettingsComposerPropsCoordinator.updateDisclosureAnimations(this);
   }

   void composerBeginDisclosureGroup(String key) {
      SettingsComposerPropsCoordinator.beginDisclosureGroup(this, key);
   }

   int composerEndDisclosureGroup(String key, int startY, int fullY, boolean expanded) {
      return SettingsComposerPropsCoordinator.endDisclosureGroup(this, key, startY, fullY, expanded);
   }

   int composerAddControlRow(int y, int rowH, int rowGap, String label, String description, AbstractWidget control) {
      return SettingsComposerPropsLayout.addControlRow(
         y,
         rowH,
         rowGap,
         label,
         description,
         control,
         this.composerPropsPanelX,
         this.composerPropsPanelW,
         (rowY, labelText, rowDescription, rowX, rowW, rowHeight) -> SettingsComposerPropsCoordinator.addRowText(this, rowY, labelText, rowDescription, rowX, rowW, rowHeight),
         this::addRenderableWidget,
         widget -> SettingsComposerPropsCoordinator.registerScrollWidget(this, widget)
      );
   }

   int composerAddLeadControlRow(int y, int rowH, int rowGap, String label, String description, AbstractWidget control) {
      return this.composerAddControlRow(y, rowH, rowGap, label, description, control);
   }

   void composerSetRect(int[] rect, int x, int y, int w, int h) {
      SettingsComposerHitModel.setRect(rect, x, y, w, h);
   }

   boolean composerPreviewColorHit(double mouseX, double mouseY) {
      return SettingsComposerHitModel.previewColorHit(
         mouseX,
         mouseY,
         this.composerPreviewColorSwatchRect,
         this.composerPreviewColorHexRect,
         this.composerPreviewColorOverlayRect
      );
   }

   void composerOpenPreviewColorPicker() {
      this.composerPreviewColorPickerOpen = true;
      this.composerColorPreviewAnimExpanding = true;
      this.composerColorPreviewAnimMs = System.currentTimeMillis();
      this.init();
   }

   void composerClosePreviewColorPicker() {
      this.composerPreviewColorPickerOpen = false;
      this.composerColorPreviewAnimExpanding = false;
      this.composerColorPreviewAnimMs = System.currentTimeMillis();
      this.init();
   }

   Font composerFont() {
      return this.font;
   }

   void composerAddRenderableWidget(AbstractWidget widget) {
      this.addRenderableWidget(widget);
   }

   void focusSettingsWidget(AbstractWidget widget) {
      this.setFocused(widget);
   }

   GuiEventListener focusedWidget() {
      return this.getFocused();
   }

   void openSettingsScreen(Screen screen) {
      if (this.minecraft != null) {
         this.minecraft.setScreen(screen);
      }
   }

   String composerDefaultTextFieldValue(ModConfig cfg) {
      return SettingsComposerElementActions.defaultTextFieldValue(this, cfg);
   }

   int composerAddDisabledLayerNotice(int y, int rowH, int rowGap, ModConfig cfg, LabelComposition comp, String kind) {
      return SettingsComposerDisabledLayerControls.add(
         y,
         rowH,
         rowGap,
         this.composerPropsPanelX,
         this.composerPropsPanelW,
         this.composerKindLabel(kind),
         () -> {
            this.composerSetVisible(comp, kind, true);
            SettingsComposerChangeCoordinator.save(this, cfg, comp);
            this.init();
         },
         this::addRenderableWidget,
         widget -> SettingsComposerPropsCoordinator.registerScrollWidget(this, widget)
      );
   }

   int composerAddSectionHeader(int y, String title) {
      return SettingsComposerPropsLayout.addSectionHeader(
         y,
         this.composerPropsPanelX,
         this.composerPropsPanelW,
         this::addRenderableWidget,
         widget -> SettingsComposerPropsCoordinator.registerScrollWidget(this, widget)
      );
   }

   void updateComposerPropsScrollPositions() {
      SettingsComposerPropsCoordinator.updateScrollPositions(this);
   }

   void composerEnsureSelection(LabelComposition comp) {
      SettingsComposerElementActions.ensureSelection(this, comp);
   }

   void composerToggleVisibilityPreserveY(ModConfig cfg, LabelComposition comp, String kind) {
      SettingsComposerElementActions.toggleVisibilityPreserveY(this, cfg, comp, kind);
   }

   void composerEnsureAllElements(ModConfig cfg) {
      SettingsComposerElementActions.ensureAllElements(this, cfg);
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
      return SettingsComposerElementModel.visible(this.composerElementForKind(comp, kind));
   }

   void composerSetVisible(LabelComposition comp, String kind, boolean visible) {
      SettingsComposerElementActions.setVisible(this, comp, kind, visible);
   }

   void composerNormalizeEnabledElementPosition(LabelComposition comp, Object element, boolean force) {
      SettingsComposerElementActions.normalizeEnabledElementPosition(this, comp, element, force);
   }

   float composerElementScale(Object element) {
      return SettingsComposerElementModel.scale(element);
   }

   float composerElementScaleY(Object element) {
      return SettingsComposerElementModel.scaleY(element);
   }

   void composerSetElementScale(Object element, float scale) {
      SettingsComposerElementModel.setScale(element, scale, COMPOSER_ELEMENT_SCALE_MIN, COMPOSER_ELEMENT_SCALE_MAX);
   }

   void composerSetShapeScale(ShapeElement shape, float sx, float sy) {
      SettingsComposerElementModel.setShapeScale(shape, sx, sy, COMPOSER_ELEMENT_SCALE_MIN, COMPOSER_ELEMENT_SCALE_MAX);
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
      SettingsComposerElementActions.removeElement(this, cfg, kind);
   }

   void composerMoveLayer(ModConfig cfg, String kind, int delta) {
      SettingsComposerLayerActions.moveLayer(this, cfg, kind, delta);
   }

   boolean composerMoveLayerToIndexNoSave(ModConfig cfg, String kind, int targetIdx) {
      return SettingsComposerLayerActions.moveLayerToIndexNoSave(this, cfg, kind, targetIdx);
   }

   void composerSelectClear() {
      SettingsComposerSelectionModel.SelectedKind selectedKind = new SettingsComposerSelectionModel.SelectedKind(this.composerSelectedKind);
      SettingsComposerSelectionModel.clear(this.composerSelection, selectedKind);
      this.composerSelectedKind = selectedKind.value;
   }

   void composerSelectSingle(String kind) {
      SettingsComposerSelectionModel.SelectedKind selectedKind = new SettingsComposerSelectionModel.SelectedKind(this.composerSelectedKind);
      SettingsComposerSelectionModel.single(this.composerSelection, selectedKind, kind);
      this.composerSelectedKind = selectedKind.value;
   }

   void composerSelectToggle(String kind) {
      SettingsComposerSelectionModel.SelectedKind selectedKind = new SettingsComposerSelectionModel.SelectedKind(this.composerSelectedKind);
      SettingsComposerSelectionModel.toggle(this.composerSelection, selectedKind, kind);
      this.composerSelectedKind = selectedKind.value;
   }

   boolean composerSelectionContains(String kind) {
      return SettingsComposerSelectionModel.contains(this.composerSelection, kind);
   }

   int composerSelectionSize() {
      return this.composerSelection.size();
   }

   String composerSelectionPrimary() {
      return SettingsComposerSelectionModel.primary(this.composerSelection);
   }

   int[] composerSelectionBounds() {
      return SettingsComposerSelectionModel.bounds(this.composerSelectionBoundsF());
   }

   float[] composerSelectionBoundsF() {
      return SettingsComposerSelectionModel.boundsF(
         this.composerSelection,
         this.composerElScreenXF,
         this.composerElScreenYF,
         this.composerElScreenWF,
         this.composerElScreenHF
      );
   }

   boolean composerHitGroupHandle(double mouseX, double mouseY) {
      return SettingsComposerTransformModel.hitGroupHandle(this, mouseX, mouseY);
   }

   void composerBeginGroupDrag(LabelComposition comp, double mouseX, double mouseY) {
      SettingsComposerTransformModel.beginGroupDrag(this, comp, mouseX, mouseY);
   }

   void composerBeginGroupResize(ModConfig cfg, LabelComposition comp, double mouseX, double mouseY) {
      SettingsComposerTransformModel.beginGroupResize(this, cfg, comp, mouseX, mouseY);
   }

   int[] composerCanvasInnerRect() {
      return SettingsComposerCanvasViewport.innerRect(this);
   }

   int composerGutterPx() {
      return SettingsComposerCanvasViewport.gutterPx(this);
   }

   float[] composerClampGroupDelta(ModConfig cfg, LabelComposition comp, float[] startOffX, float[] startOffY, float dxWorld, float dyWorld) {
      return SettingsComposerCanvasViewport.clampGroupDelta(this, startOffX, startOffY, dxWorld, dyWorld);
   }

   void composerClampElementOffsets(ModConfig cfg, LabelComposition comp, String kind) {
      SettingsComposerCanvasViewport.clampElementOffsets(this, cfg, comp, kind);
   }

   boolean composerCanvasInnerContains(double mouseX, double mouseY) {
      return SettingsComposerCanvasViewport.innerContains(this, mouseX, mouseY);
   }

   int composerHandleDraw() {
      return SettingsComposerCanvasViewport.handleDraw(this);
   }

   int composerHandleHit() {
      return SettingsComposerCanvasViewport.handleHit(this);
   }

   float composerSnapThreshold() {
      return SettingsComposerCanvasViewport.snapThreshold(this);
   }

   int composerCheckerTileSize(int w, int h) {
      return SettingsComposerCanvasViewport.checkerTileSize(w, h);
   }

   String composerHitElement(double mouseX, double mouseY, LabelComposition comp) {
      return SettingsComposerHitModel.hitElement(
         mouseX,
         mouseY,
         comp,
         this.composerKinds(comp),
         this.composerElScreenXF,
         this.composerElScreenYF,
         this.composerElScreenWF,
         this.composerElScreenHF
      );
   }

   /**
    * Returns the handle index 0..7 (TL, T, TR, R, BR, B, BL, L) that contains the cursor,
    * or -1 if none.
    */
   int composerHitSelectedHandleIndex(double mouseX, double mouseY) {
      if (this.composerSelectedKind == null || this.composerSelectedKind.isBlank()) return -1;
      int idx = this.composerKindIndex(this.composerSelectedKind);
      if (idx < 0 || this.composerElScreenW[idx] <= 0 || this.composerElScreenH[idx] <= 0) return -1;
      int[] c = SettingsComposerCanvasViewport.handleCenters(
         this, this.composerElScreenX[idx], this.composerElScreenY[idx], this.composerElScreenW[idx], this.composerElScreenH[idx]
      );
      return SettingsComposerHitModel.hitHandleIndex(mouseX, mouseY, c, this.composerHandleHit(), null);
   }

   void composerUpdateDrag(ModConfig cfg, LabelComposition comp, double mouseX, double mouseY) {
      SettingsComposerTransformModel.updateDrag(this, cfg, comp, mouseX, mouseY);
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
         this,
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
      SettingsComposerTransformModel.updateResize(this, cfg, comp, mouseX, mouseY);
   }

   String composerKindForIndex(int idx) {
      return SettingsComposerSelectionModel.kindForIndex(idx);
   }

   int[] composerMarqueeRect() {
      return SettingsComposerTransformModel.marqueeRect(this);
   }

   void composerCommitMarquee() {
      SettingsComposerTransformModel.commitMarquee(this);
   }

   void registerStylistLeftScrollWidget(AbstractWidget widget) {
      this.stylistLeftScrollContentBottom = SettingsStylistLeftScrollModel.registerWidget(
         widget,
         this.stylistLeftScrollWidgets,
         this.stylistLeftScrollBaseYByWidget,
         this.stylistLeftScrollDesiredVisible,
         this.stylistLeftScrollDesiredActive,
         this.stylistLeftScrollContentBottom
      );
   }

   void updateStylistLeftScrollPositions() {
      SettingsStylistLeftScrollModel.UpdateResult result = SettingsStylistLeftScrollModel.updatePositions(
         this.stylistLeftScrollWidgets,
         this.stylistLeftScrollBaseYByWidget,
         this.stylistLeftScrollDesiredVisible,
         this.stylistLeftScrollDesiredActive,
         this.stylistLeftScroll,
         this.stylistLeftScrollTop,
         this.stylistLeftScrollBottom,
         this.stylistLeftScrollContentBottom,
         this.stylistHsvSquareBaseY,
         this.stylistHsvHueBaseY
      );
      this.stylistLeftScroll = result.scroll();
      this.stylistHsvSquareY = result.hsvSquareY();
      this.stylistHsvHueY = result.hsvHueY();
   }

   boolean isMouseOverStylistLeftPanel(double mouseX, double mouseY) {
      return SettingsComposerPanelGeometry.paddedPanelContains(this.stylistLeftX, this.stylistLeftY, this.stylistLeftW, this.stylistLeftH, 6, 6, 0, mouseX, mouseY);
   }

   boolean isMouseOverComposerPropsPanel(double mouseX, double mouseY) {
      return SettingsComposerPanelGeometry.paddedPanelContains(
         this.composerPropsPanelX, this.composerPropsPanelY, this.composerPropsPanelW, this.composerPropsPanelH, 6, 6, 0, mouseX, mouseY
      );
   }

   void renderWaypointLabelStylistPanels(GuiGraphics g, int mouseX, int mouseY) {
      SettingsStylistRenderCoordinator.renderWaypointLabelStylistPanels(this, g, mouseX, mouseY);
   }

   void renderComposerPropsWidgets(GuiGraphics g, int mouseX, int mouseY, float delta) {
      SettingsStylistRenderCoordinator.renderComposerPropsWidgets(this, g, mouseX, mouseY, delta);
   }

   void composerConfigurePreviewWaypoint(ModConfig cfg, LabelComposition comp) {
      SettingsComposerPreviewModel.configurePreviewWaypoint(
         this.stylistPreviewWaypoint,
         this.detachedStylistWaypoint,
         cfg,
         comp,
         this.stylistPreviewHueDeg,
         this.stylistPreviewS,
         this.stylistPreviewV
      );
   }

   int composerPreviewDistanceBlocks() {
      return SettingsComposerPreviewModel.previewDistanceBlocks(this.detachedStylistWaypoint, this.minecraft, this.composerPreviewDistIdx, STYLIST_PREVIEW_DISTANCES);
   }

   int composerKindIndex(String kind) {
      return SettingsComposerSelectionModel.index(kind);
   }

   Identifier composerLayerIcon(String kind) {
      return switch (kind) {
         case "icon" -> LAYER_PINPOINT_ICON;
         case "text" -> LAYER_TEXT_ICON;
         case "distance" -> LAYER_DISTANCE_ICON;
         case "shape" -> LAYER_SHAPE_ICON;
         default -> null;
      };
   }

   LabelCompositionRenderer.CompositionLayout composerLayout(ModConfig cfg, LabelComposition comp) {
      if (cfg == null || comp == null || this.font == null) {
         return null;
      }
      this.composerConfigurePreviewWaypoint(cfg, comp);
      int dist = this.composerPreviewDistanceBlocks();
      return SettingsComposerCanvasModel.layout(this.font, cfg, comp, this.stylistPreviewWaypoint, dist);
   }

   void showStatus(Component message, ChatFormatting color) {
      this.statusMessage = message.copy().withStyle(color);
      this.statusMessageUntilMs = System.currentTimeMillis() + 4000L;
   }

   void exportConfigToFile() {
      SettingsConfigActions.exportToFile(this.minecraft, this::showStatus);
   }

   void importConfigFromFile() {
      SettingsConfigActions.importFromFile(this.minecraft, this::showStatus, this::init);
   }

   void confirmFactoryResetAllData() { this.factoryResetPopup.open(); }

   void putTip(AbstractWidget widget, String... lines) {
      this.tooltips.put(widget, lines);
   }

   @Environment(EnvType.CLIENT)
   static enum Page {
      GENERAL("General"),
      KEYBINDS("Keybinds"),
      WAYPOINTS_LABEL_STYLIST("Waypoint Presets"),
      WAYPOINTS("Defaults"),
      DEFAULTS("Defaults"),
      DEFAULTS_SINGLE("Single"),
      DEFAULTS_CLUMP("Clumps"),
      DEFAULTS_GROUP("Groups"),
      QUICK_SETTINGS("Quick Settings"),
      TEMPLATES("Templates"),
      HOPLITE("Hoplite"),
      HOPLITE_EXTRAS("Extras"),
      IMPORT("Import / Export");

      final String label;

      private Page(String label) {
         this.label = label;
      }
   }
}
