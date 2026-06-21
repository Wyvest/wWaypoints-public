package com.wwaypoints.client.screen;

import com.google.gson.Gson;
import com.wwaypoints.wWaypointsClient;
import com.wwaypoints.client.ColorUtil;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointIcons;
import com.wwaypoints.client.WaypointTemplates;
import com.wwaypoints.client.WwConfig;
import com.wwaypoints.client.WwConfigStorage;
import com.wwaypoints.client.WwPaths;
import com.wwaypoints.client.WwUiScale;
import com.wwaypoints.api.settings.WwSettingsPage;
import com.wwaypoints.api.settings.WwSettingsPageContext;
import com.wwaypoints.api.settings.WwSettingsPageRegistry;
import com.wwaypoints.client.label.compose.AngleVisibility;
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
import com.wwaypoints.importers.xaero.XaeroImportScreen;
import com.wwaypoints.render.WaypointOverlayLabelRenderer;
import java.awt.EventQueue;
import java.awt.FileDialog;
import java.awt.Frame;
import java.awt.GraphicsEnvironment;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import javax.swing.JFileChooser;
import javax.swing.filechooser.FileNameExtensionFilter;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
// net.minecraft.client.Options unused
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
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.renderer.RenderPipelines;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.client.gui.narration.NarrationElementOutput;
// InputConstants.Key (InputConstants.Key is nested)
// InputConstants.Type (InputConstants.Type is nested)
import org.lwjgl.PointerBuffer;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

@Environment(EnvType.CLIENT)
public class WwSettingsScreen extends Screen implements PresetLibraryScreen.PresetLibraryParent {
   private static final Gson COMPOSER_UNDO_GSON = new Gson();
   private static final int COMPOSER_UNDO_LIMIT = 80;
   private static final float COMPOSER_ELEMENT_SCALE_MAX = 2.0F;
   private static final float COMPOSER_ELEMENT_SCALE_MIN = 0.25F;
   private static final float COMPOSER_LABEL_HEIGHT_MIN_BLOCKS = 1.0F;
   private static final float COMPOSER_LABEL_HEIGHT_MAX_BLOCKS = 3.0F;
   private static final float COMPOSER_DEFAULT_LABEL_HEIGHT_BLOCKS = 2.5F;
   private static final float COMPOSER_LABEL_HEIGHT_PIXELS_PER_BLOCK = 32.0F;
   private static final int ACCENT = -11756801;
   private static final int ACCENT_DIM = -2142463233;
   private static final int TEXT_MUTED = -4208688;
   private static final int TEXT_SUBTLE = -7364429;
   private static final long TOGGLE_REFRESH_DELAY_MS = 140L;
   private static final int TAB_STRIP_HEIGHT = 24;
   private static final int TAB_STRIP_GAP = 4;
   private final Screen parent;
   private WwSettingsScreen.Page page = WwSettingsScreen.Page.GENERAL;
   private Component statusMessage;
   private long statusMessageUntilMs;
   private static volatile Path lastNativeDialogDir;
   private final Map<AbstractWidget, List<Component>> tooltips = new IdentityHashMap<>();
   private final List<WwSettingsScreen.Header> headers = new ArrayList<>();
   private final List<WwSettingsScreen.RowText> rowTexts = new ArrayList<>();
   private final List<WwSettingsScreen.RowText> stylistRowTexts = new ArrayList<>();
   private final List<AbstractWidget> fixedWidgets = new ArrayList<>();
   private final List<WwSettingsScreen.SidebarRow> sidebarRows = new ArrayList<>();
   private final List<WwSettingsScreen.TabStripRow> tabStripRows = new ArrayList<>();
   private final List<WwSettingsScreen.TabStripRow> secondaryTabStripRows = new ArrayList<>();
   private final WwSettingsScreen.PillIndicator sidebarIndicator = new WwSettingsScreen.PillIndicator();
   private final WwSettingsScreen.PillIndicator primaryTabIndicator = new WwSettingsScreen.PillIndicator();
   private final WwSettingsScreen.PillIndicator secondaryTabIndicator = new WwSettingsScreen.PillIndicator();
   private WwSettingsScreen.PillGroup pillPressGroup = WwSettingsScreen.PillGroup.NONE;
   private int pillPressHoverIdx = -1;
   private long pillLastTickMs = 0L;
   private final List<WwSettingsScreen.ContentCard> contentCards = new ArrayList<>();
   private int importSubTab = 0;
   private final Map<KeyMapping, GlassyButton> keybindButtons = new IdentityHashMap<>();
   private final List<WwSettingsScreen.SearchEntry> searchEntries = new ArrayList<>();
   private final List<WwSettingsScreen.SearchJumpTarget> searchJumpTargets = new ArrayList<>();
   private final List<WwSettingsScreen.RowActionTarget> rowActionTargets = new ArrayList<>();
   private final Set<String> activeSearchResultKeys = new LinkedHashSet<>();
   private List<Component> floatingTooltip;
   private int panelLeft;
   private int panelTop;
   private int panelWidth;
   private int panelBottom;
   private int panelRight;
   private int sidebarLeft;
   private int sidebarRight;
   private int sidebarWidth;
   private int contentTop;
   private int contentBottom;
   private float screenScale = 1.0F;
   private static final Identifier EXPAND_ICON_WINDOWED = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/expand_windowed.png");
   private static final Identifier EXPAND_ICON_MAXIMIZED = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/expand_maximized.png");
   private static final Identifier RESET_PAGE_ICON = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/reset.png");
   private static final Identifier CLOSE_ICON = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/close.png");
   private static final Identifier LAYER_TEXT_ICON = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/layer_text.png");
   private static final Identifier LAYER_DISTANCE_ICON = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/layer_distance.png");
   private static final Identifier LAYER_PINPOINT_ICON = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/layer_icon.png");
   private static final Identifier LAYER_SHAPE_ICON = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/layer_shape.png");
   private static final Identifier LAYER_BLOCK_RENDER_ICON = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/block_render.png");
   private static final Identifier APPLY_TO_ALL_ICON = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/apply_to_all.png");
   private static final Identifier ROTATE_ICON = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/rotate.png");
   private static final Identifier NAV_GENERAL_ICON = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/nav_general.png");
   private static final Identifier NAV_LABEL_STYLIST_ICON = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/nav_label_stylist.png");
   private static final Identifier NAV_WAYPOINTS_ICON = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/nav_waypoints.png");
   private static final Identifier NAV_CONTROLS_ICON = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/nav_controls.png");
   private static final Identifier NAV_INTEGRATIONS_ICON = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/nav_integrations.png");
   private static final Identifier NAV_DATA_ICON = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/nav_data.png");
   private static final Identifier NAV_GLOBAL_ICON = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/nav_global.png");
   private static boolean windowedMode = true;
   private static final long MODE_ANIM_DURATION_MS = 200L;
   private static final long STYLIST_OPEN_ANIM_DURATION_MS = 235L;
   private long modeAnimStartMs;
   private boolean modeAnimActive;
   private int animFromLeft;
   private int animFromTop;
   private int animFromRight;
   private int animFromBottom;
   private int frameLeft;
   private int frameTop;
   private int frameRight;
   private int frameBottom;
   private int prevScreenW = -1;
   private int prevScreenH = -1;
   private AbstractWidget expandButton;
   private long screenOpenAnimStartMs;
   private int contentScroll;
   private int contentMaxScroll;
   private final Map<AbstractWidget, Integer> contentBaseY = new IdentityHashMap<>();
   private final Map<AbstractWidget, Boolean> contentBaseActive = new IdentityHashMap<>();
   private WwSettingsScreen.Page lastPage = WwSettingsScreen.Page.GENERAL;
   private long deferredRefreshAtMs;
   private KeyMapping editingKeyMapping;
   private WwSettingsScreen.Page editingKeybindPage;
   private EditBox settingsSearchBox;
   private String settingsSearchQuery = "";
   private int savedContentScrollBeforeSearch;
   private List<WwSettingsScreen.SearchResult> cachedSearchResults = List.of();
   private boolean searchFilterMode;
   private boolean searchRowTextAllowed;
   private boolean searchIndexingMode;
   private WwSettingsScreen.Page searchIndexPage;
   private String searchIndexSection;
   private WwSettingsScreen.Page searchBuildPage;
   private boolean searchBuildPageHeaderAdded;
   private String pendingSearchSectionHeader;
   private String currentSectionHeader;
   private WwSettingsScreen.Page jumpHighlightPage;
   private String jumpHighlightSection;
   private String jumpHighlightLabel;
   private long jumpHighlightUntilMs;
   private int jumpHighlightBaseX = -1;
   private int jumpHighlightBaseY = -1;
   private int jumpHighlightW;
   private int jumpHighlightH;
   private static long handCursorHandle;
   private static long arrowCursorHandle;
   private List<WaypointTemplates.Template> templates = List.of();
   private int templatesScrollRow;
   private int templatesSelectedIdx = -1;
   private int templatesListX;
   private int templatesListY;
   private int templatesListW;
   private int templatesListH;
   private int templatesVisibleRows;
   private int templatesRowH;
   private boolean templatesContextMenuOpen;
   private int templatesContextMenuX;
   private int templatesContextMenuY;
   private final List<WwSettingsScreen.TemplatesContextAction> templatesContextMenuActions = new ArrayList<>();
   private boolean templatesDragActive;
   private boolean templatesDragMoved;
   private int templatesDragStartIdx;
   private int templatesDragLastIdx;
   private double templatesDragStartY;
   private static final int[] STYLIST_PREVIEW_DISTANCES = new int[]{10, 50, 200, 1000, 10000, 100000};
   private final Waypoint stylistPreviewWaypoint = new Waypoint(
      "stylist_preview", BlockPos.ZERO, "wWaypoint", 16777215, "minecraft:grass_block", false, Waypoint.Type.NORMAL
   );
   private float stylistPreviewHueDeg = 209.0F;
   private float stylistPreviewS = 0.70F;
   private float stylistPreviewV = 1.0F;
   private boolean stylistPreviewColorDirty;
   private long stylistLastPreviewColorChangeAtMs;
   private int stylistLeftX;
   private int stylistLeftY;
   private int stylistLeftW;
   private int stylistLeftH;
   private int stylistRightX;
   private int stylistRightY;
   private int stylistRightW;
   private int stylistRightH;
   private boolean stylistCompactRows;
   private int stylistRowGap;
   private int stylistRowLabelX;
   private int stylistRowLabelW;
   private int stylistRowControlX;
   private int stylistRowControlW;
   private int stylistHsvSquareX;
   private int stylistHsvSquareY;
   private int stylistHsvSquareSize;
   private int stylistHsvHueX;
   private int stylistHsvHueY;
   private int stylistHsvHueW;
   private boolean stylistHsvDragSv;
   private boolean stylistHsvDragHue;
   private double stylistLeftScroll;
   private int stylistLeftScrollTop;
   private int stylistLeftScrollBottom;
   private int stylistLeftScrollContentBottom;
   private int stylistHsvSquareBaseY;
   private int stylistHsvHueBaseY;
   private final List<AbstractWidget> stylistLeftScrollWidgets = new ArrayList<>();
   private final Map<AbstractWidget, Integer> stylistLeftScrollBaseYByWidget = new IdentityHashMap<>();
   private final Map<AbstractWidget, Boolean> stylistLeftScrollDesiredVisible = new IdentityHashMap<>();
   private final Map<AbstractWidget, Boolean> stylistLeftScrollDesiredActive = new IdentityHashMap<>();
   private String composerSelectedKind = "";
   private String composerDefaultTextDraft = "";
   private final LinkedHashSet<String> composerSelection = new LinkedHashSet<>();
   private boolean composerDragActive;
   private final Deque<LabelComposition> composerUndoStack = new ArrayDeque<>();
   private final Deque<LabelComposition> composerRedoStack = new ArrayDeque<>();
   private LabelComposition composerUndoBaseline;
   private String composerUndoBaselineKey = "";
   private boolean composerUndoTransactionActive;
   private LabelComposition composerUndoTransactionBefore;
   private String composerUndoTransactionBeforeKey = "";
   private boolean composerSelectionNeedsInitOnRelease;
   private double composerDragStartMx;
   private double composerDragStartMy;
   private final float[] composerDragStartOffX = new float[4];
   private final float[] composerDragStartOffY = new float[4];
   private boolean composerResizeActive;
   private int composerResizeHandleIdx = -1;
   private double composerResizeStartDistance;
   private float composerResizeStartScale;
   private float composerResizeStartScaleY;
   private float composerResizeStartHalfW;
   private float composerResizeStartHalfH;
   private final float[] composerResizeStartScaleMulti = new float[4];
   private final float[] composerResizeStartScaleMultiY = new float[4];
   private final float[] composerResizeStartOffX = new float[4];
   private final float[] composerResizeStartOffY = new float[4];
   private final float[] composerResizeStartWorldX = new float[4];
   private final float[] composerResizeStartWorldY = new float[4];
   private float composerResizeStartGroupOffX;
   private float composerResizeStartGroupOffY;
   private double composerResizeGroupCenterX;
   private double composerResizeGroupCenterY;
   private double composerResizeCenterX;
   private double composerResizeCenterY;
   private double composerResizeOutX;
   private double composerResizeOutY;
   private double composerResizeStartProj;
   private double composerResizeStartCenterWorldX;
   private double composerResizeStartCenterWorldY;
   private boolean composerMarqueeActive;
   private boolean composerMarqueeAdditive;
   private double composerMarqueeStartX;
   private double composerMarqueeStartY;
   private double composerMarqueeCurX;
   private double composerMarqueeCurY;
   private final LinkedHashSet<String> composerMarqueeBaseline = new LinkedHashSet<>();
   private boolean composerLayerDragActive;
   private String composerLayerDragKind = "";
   private double composerLayerDragStartY;
   private double composerLayerDragCurY;
   private double composerLayerDragAnchorOffY;
   private boolean composerLayerDragMoved;
   private boolean composerContextMenuOpen;
   private int composerContextMenuX;
   private int composerContextMenuY;
   private final List<WwSettingsScreen.ComposerContextAction> composerContextMenuActions = new ArrayList<>();
   private int composerPreviewDistIdx = 0;
   private float composerCanvasScale = 2.0F;
   /** Canvas-only multiplier so the stylist preview is editable-sized. Applied post-clamp via
    *  fovScaleMul and also into composerBaseScale so the bbox matches the rendered visual.
    *  Set to 1.4 so the canvas at 100% zoom shows what 35% of the prior 4.0× boost did. */
   private static final float STYLIST_CANVAS_BOOST = 1.4F;
   /** Rename mode for the preset selector header. When ON, the dropdown is replaced by an EditBox. */
   private boolean composerPresetRenameActive = false;
   private EditBox composerPresetRenameBox = null;
   private float composerCanvasZoom = 1.0F;
   private float composerCanvasPanX = 0.0F;
   private float composerCanvasPanY = 0.0F;
   private boolean composerPanActive;
   private double composerPanStartMx;
   private double composerPanStartMy;
   private float composerPanStartX;
   private float composerPanStartY;
   private boolean composerLabelHeightDragActive;
   private double composerLabelHeightDragStartY;
   private float composerLabelHeightDragStartValue;
   private boolean composerCheckerboard = true;
   private boolean composerCenterGuides = true;
   private long composerColorPreviewAnimMs = 0L;
   private boolean composerColorPreviewAnimExpanding = false;
   private boolean composerPreviewColorPickerOpen = false;
   private final int[] composerPreviewColorSwatchRect = new int[4];
   private final int[] composerPreviewColorHexRect = new int[4];
   private final int[] composerPreviewColorOverlayRect = new int[4];
   private final int[] composerZoomBadgeRect = new int[4];
   private long composerContextMenuOpenedAtMs = 0L;
   private boolean composerContextMenuClosing;
   private long composerContextMenuClosingAtMs = 0L;
   private float composerContextMenuClosingFromEased = 1.0F;
   private LabelPreset activeLabelPreset;
   private Waypoint detachedStylistWaypoint;
   private Runnable detachedStylistOnSave;
   private HopliteAppearanceScreen.Kind specialStylistKind;
   private boolean detachedStylistConfigPrepared;
   private LabelComposition detachedOriginalDefaultComposition;
   private LabelGlobals detachedOriginalGlobals;
   private static final long COMPOSER_CTX_MENU_ANIM_MS = 150L;
   private int composerRowH = 20;
   private int composerRowGap = 4;
   private int composerPalettePanelX;
   private int composerPalettePanelY;
   private int composerPalettePanelW;
   private int composerPalettePanelH;
   private int composerLayersPanelX;
   private int composerLayersPanelY;
   private int composerLayersPanelW;
   private int composerLayersPanelH;
   private int composerCanvasX;
   private int composerCanvasY;
   private int composerCanvasW;
   private int composerCanvasH;
   private int composerPropsPanelX;
   private int composerPropsPanelY;
   private int composerPropsPanelW;
   private int composerPropsPanelH;
   private String composerPropsTitle = "";
   private Identifier composerPropsTitleIcon;
   private int composerPropsTitleX;
   private int composerPropsTitleY;
   private int composerPropsTitleW;
   private double composerPropsScroll;
   private int composerPropsScrollTop;
   private int composerPropsScrollBottom;
   private int composerPropsScrollContentBottom;
   private final List<AbstractWidget> composerPropsScrollWidgets = new ArrayList<>();
   private final Map<AbstractWidget, Integer> composerPropsScrollBaseYByWidget = new IdentityHashMap<>();
   private final Map<AbstractWidget, Boolean> composerPropsScrollDesiredVisible = new IdentityHashMap<>();
   private final Map<AbstractWidget, Boolean> composerPropsScrollDesiredActive = new IdentityHashMap<>();
   private final List<WwSettingsScreen.RowText> composerPropRowTexts = new ArrayList<>();
   private final Map<String, WwSettingsScreen.ComposerDisclosureState> composerDisclosureStates = new LinkedHashMap<>();
   private final Map<String, WwSettingsScreen.ComposerDisclosureClip> composerDisclosureClips = new LinkedHashMap<>();
   private final Map<AbstractWidget, String> composerPropsDisclosureKeyByWidget = new IdentityHashMap<>();
   private final Map<WwSettingsScreen.RowText, String> composerPropsDisclosureKeyByRow = new IdentityHashMap<>();
   private AbstractWidget composerPresetResetButton;
   private AbstractWidget composerApplyPresetButton;
   private PresetLibraryScreen embeddedPresetLibrary;
   private boolean embeddedPresetMouseActive;
   private boolean forceComposerStylist;
   private long stylistOpenAnimStartMs;
   private String composerPropsActiveDisclosureKey;
   private final Map<String, Boolean> composerShapeUniformScaleByKind = new HashMap<>();
   private final int[] composerElScreenX = new int[4];
   private final int[] composerElScreenY = new int[4];
   private final int[] composerElScreenW = new int[4];
   private final int[] composerElScreenH = new int[4];
   private final float[] composerElScreenXF = new float[4];
   private final float[] composerElScreenYF = new float[4];
   private final float[] composerElScreenWF = new float[4];
   private final float[] composerElScreenHF = new float[4];
   private float composerSnapGX = Float.NaN;
   private float composerSnapGY = Float.NaN;
   private static final int SNAP_NONE = 0;
   private static final int SNAP_L = 1;
   private static final int SNAP_CX = 2;
   private static final int SNAP_R = 3;
   private static final int SNAP_T = 1;
   private static final int SNAP_CY = 2;
   private static final int SNAP_B = 3;
   private static final int SNAP_TIER_CANVAS_CENTER = 0;
   private static final int SNAP_TIER_OTHER = 1;
   private int composerSnapLockAnchorX = 0;
   private int composerSnapLockAnchorY = 0;
   private int composerSnapLockTierX = 1;
   private int composerSnapLockTierY = 1;
   private float composerSnapLockTargetX = Float.NaN;
   private float composerSnapLockTargetY = Float.NaN;
   private float composerSnapStartL;
   private float composerSnapStartCX;
   private float composerSnapStartR;
   private float composerSnapStartT;
   private float composerSnapStartCY;
   private float composerSnapStartB;

   private static List<WwSettingsScreen.SidebarEntry> sidebarEntries() {
      List<WwSettingsScreen.SidebarEntry> entries = new ArrayList<>(List.of(
         new WwSettingsScreen.SidebarEntry(WwSettingsScreen.Page.GENERAL, 0),
         new WwSettingsScreen.SidebarEntry(WwSettingsScreen.Page.WAYPOINTS_LABEL_STYLIST, 0),
         new WwSettingsScreen.SidebarEntry(WwSettingsScreen.Page.KEYBINDS, 0),
         new WwSettingsScreen.SidebarEntry(WwSettingsScreen.Page.HOPLITE, 0),
         new WwSettingsScreen.SidebarEntry(WwSettingsScreen.Page.IMPORT, 0)
      ));
      if (WwSettingsPageRegistry.hasPages()) {
         entries.add(new WwSettingsScreen.SidebarEntry(WwSettingsScreen.Page.WORLD_MAP, 0));
      }
      return entries;
   }

   private static String sidebarLabelFor(WwSettingsScreen.Page page) {
      return switch (page) {
         case GENERAL -> "General";
         case KEYBINDS -> "Controls";
         case WAYPOINTS_LABEL_STYLIST -> "Waypoint Presets";
         case WAYPOINTS -> "Defaults";
         default -> page.label;
         case HOPLITE -> "Integrations";
         case IMPORT -> "Data";
         case WORLD_MAP -> {
            WwSettingsPage settingsPage = WwSettingsPageRegistry.firstPage();
            yield settingsPage != null ? settingsPage.title().getString() : "World Map";
         }
      };
   }

   private static Identifier sidebarIconFor(WwSettingsScreen.Page page) {
      return switch (page) {
         case GENERAL -> NAV_GENERAL_ICON;
         case KEYBINDS -> NAV_CONTROLS_ICON;
         case WAYPOINTS_LABEL_STYLIST -> NAV_WAYPOINTS_ICON;
         case WAYPOINTS -> NAV_WAYPOINTS_ICON;
         case HOPLITE -> NAV_INTEGRATIONS_ICON;
         case IMPORT -> NAV_DATA_ICON;
         case WORLD_MAP -> NAV_GENERAL_ICON;
         default -> null;
      };
   }

   private static WwSettingsScreen.Page sidebarOf(WwSettingsScreen.Page page) {
      return switch (page) {
         case WAYPOINTS_LABEL_STYLIST -> WwSettingsScreen.Page.WAYPOINTS_LABEL_STYLIST;
         case WAYPOINTS, DEFAULTS, DEFAULTS_SINGLE, DEFAULTS_CLUMP, DEFAULTS_GROUP, QUICK_SETTINGS -> WwSettingsScreen.Page.WAYPOINTS;
         case HOPLITE, HOPLITE_EXTRAS, TEMPLATES -> WwSettingsScreen.Page.HOPLITE;
         default -> page;
      };
   }

   private static List<WwSettingsScreen.TabDef> tabsFor(WwSettingsScreen.Page sidebarPage) {
      return switch (sidebarPage) {
         case HOPLITE -> List.of(
            new WwSettingsScreen.TabDef("Hoplite", WwSettingsScreen.Page.HOPLITE),
            new WwSettingsScreen.TabDef("Templates", WwSettingsScreen.Page.TEMPLATES),
            new WwSettingsScreen.TabDef("Extras", WwSettingsScreen.Page.HOPLITE_EXTRAS)
         );
         case IMPORT -> List.of(
            new WwSettingsScreen.TabDef("Waypoints", WwSettingsScreen.Page.IMPORT, 0), new WwSettingsScreen.TabDef("Settings", WwSettingsScreen.Page.IMPORT, 1)
         );
         default -> List.of();
      };
   }

   private static List<WwSettingsScreen.TabDef> secondaryTabsFor(WwSettingsScreen.Page page) {
      return List.of();
   }

   private static boolean isDefaultTabActive(WwSettingsScreen.Page activePage, WwSettingsScreen.TabDef tab) {
      return tab.target() == activePage || tab.target() == WwSettingsScreen.Page.DEFAULTS && activePage == WwSettingsScreen.Page.WAYPOINTS;
   }

   private void layoutTabStrips() {
      this.tabStripRows.clear();
      this.secondaryTabStripRows.clear();
      if (!this.isSearchActive()) {
         WwSettingsScreen.Page sidebarPage = sidebarOf(this.page);
         List<WwSettingsScreen.TabDef> primary = tabsFor(sidebarPage);
         List<WwSettingsScreen.TabDef> secondary = secondaryTabsFor(this.page);
         int baseY = this.contentTop;
         int stripLeft = this.panelLeft + 10;
         int stripRight = this.panelRight - 10;
         int stripW = Math.max(40, stripRight - stripLeft);
         if (!primary.isEmpty()) {
            int tabW = Math.max(40, stripW / primary.size());
            int cx = stripLeft;

            for (int i = 0; i < primary.size(); i++) {
               WwSettingsScreen.TabDef t = primary.get(i);
               int w = i == primary.size() - 1 ? stripRight - cx : tabW;
               this.tabStripRows.add(new WwSettingsScreen.TabStripRow(t.label(), t.target(), t.subTab(), cx, baseY, w, 20));
               cx += w;
            }

            this.contentTop += 24;
         }

         if (!secondary.isEmpty()) {
            int secondaryY = this.contentTop;
            int tabW = Math.max(40, stripW / secondary.size());
            int cx = stripLeft;

            for (int i = 0; i < secondary.size(); i++) {
               WwSettingsScreen.TabDef t = secondary.get(i);
               int w = i == secondary.size() - 1 ? stripRight - cx : tabW;
               this.secondaryTabStripRows.add(new WwSettingsScreen.TabStripRow(t.label(), t.target(), t.subTab(), cx, secondaryY, w, 18));
               cx += w;
            }

            this.contentTop += 22;
         }

         if (!primary.isEmpty() || !secondary.isEmpty()) {
            this.contentTop += 4;
         }
      }
   }

   private void renderTabStrip(GuiGraphics g, int mx, int my, List<WwSettingsScreen.TabStripRow> rows, boolean primary) {
      if (rows != null && !rows.isEmpty()) {
         int stripLeft = rows.get(0).x;
         int stripRight = rows.get(rows.size() - 1).x + rows.get(rows.size() - 1).w;
         int stripTop = rows.get(0).y;
         int stripBot = rows.get(0).y + rows.get(0).h;
         int containerBg = primary ? 1342703624 : 805832712;
         fillRounded(g, stripLeft, stripTop, stripRight, stripBot, containerBg);
         outlineRounded(g, stripLeft, stripTop, stripRight, stripBot, 822083583);
         int pillPad = primary ? 3 : 2;
         WwSettingsScreen.PillIndicator ind = primary ? this.primaryTabIndicator : this.secondaryTabIndicator;
         WwSettingsScreen.PillGroup myGroup = primary ? WwSettingsScreen.PillGroup.PRIMARY_TAB : WwSettingsScreen.PillGroup.SECONDARY_TAB;
         int targetIdx = -1;
         if (this.pillPressGroup == myGroup && this.pillPressHoverIdx >= 0 && this.pillPressHoverIdx < rows.size()) {
            targetIdx = this.pillPressHoverIdx;
         } else {
            for (int i = 0; i < rows.size(); i++) {
               if (this.isTabActive(rows.get(i), primary)) {
                  targetIdx = i;
                  break;
               }
            }
         }

         if (targetIdx >= 0) {
            WwSettingsScreen.TabStripRow tr = rows.get(targetIdx);
            ind.setTarget(tr.x + pillPad, tr.y + pillPad, tr.x + tr.w - pillPad, tr.y + tr.h - pillPad);
         } else {
            ind.reset();
         }

         boolean haveIndicator = targetIdx >= 0 && ind.initialized;
         if (haveIndicator) {
            int ix0 = Math.round(ind.x0);
            int iy0 = Math.round(ind.y0);
            int ix1 = Math.round(ind.x1);
            int iy1 = Math.round(ind.y1);
            fillRounded(g, ix0, iy0, ix1, iy1, -14009771);
            outlineRounded(g, ix0, iy0, ix1, iy1, -11756801);
         }

         boolean pressingThisGroup = this.pillPressGroup == myGroup;

         for (WwSettingsScreen.TabStripRow r : rows) {
            int px0 = r.x + pillPad;
            int py0 = r.y + pillPad;
            int px1 = r.x + r.w - pillPad;
            int py1 = r.y + r.h - pillPad;
            float tOverlap = haveIndicator ? pillOverlapT(px0, py0, px1, py1, ind.x0, ind.y0, ind.x1, ind.y1) : 0.0F;
            boolean hovered = mx >= r.x && mx <= r.x + r.w && my >= r.y && my <= r.y + r.h;
            if (!pressingThisGroup && hovered && tOverlap < 0.1F) {
               fillRounded(g, px0, py0, px1, py1, 536870911);
            }

            int labelColor = argbLerp(-4208688, -1381654, tOverlap);
            int textW = this.font != null ? this.font.width(r.label) : 0;
            int textX = r.x + (r.w - textW) / 2;
            int textY = r.y + (r.h - 8) / 2;
            g.drawString(this.font, Component.literal(r.label), textX, textY, labelColor, false);
         }
      }
   }

   private static void fillRounded(GuiGraphics g, int x0, int y0, int x1, int y1, int color) {
      if (x1 > x0 && y1 > y0) {
         g.fill(x0 + 1, y0, x1 - 1, y1, color);
         g.fill(x0, y0 + 1, x0 + 1, y1 - 1, color);
         g.fill(x1 - 1, y0 + 1, x1, y1 - 1, color);
      }
   }

   private static void outlineRounded(GuiGraphics g, int x0, int y0, int x1, int y1, int color) {
      if (x1 > x0 + 1 && y1 > y0 + 1) {
         g.fill(x0 + 1, y0, x1 - 1, y0 + 1, color);
         g.fill(x0 + 1, y1 - 1, x1 - 1, y1, color);
         g.fill(x0, y0 + 1, x0 + 1, y1 - 1, color);
         g.fill(x1 - 1, y0 + 1, x1, y1 - 1, color);
      }
   }

   private static int argbLerp(int a, int b, float t) {
      if (t <= 0.0F) {
         return a;
      } else if (t >= 1.0F) {
         return b;
      } else {
         int aa = a >>> 24 & 0xFF;
         int ar = a >>> 16 & 0xFF;
         int ag = a >>> 8 & 0xFF;
         int ab = a & 0xFF;
         int ba = b >>> 24 & 0xFF;
         int br = b >>> 16 & 0xFF;
         int bg = b >>> 8 & 0xFF;
         int bb = b & 0xFF;
         int oa = aa + Math.round((ba - aa) * t);
         int or = ar + Math.round((br - ar) * t);
         int og = ag + Math.round((bg - ag) * t);
         int ob = ab + Math.round((bb - ab) * t);
         return oa << 24 | or << 16 | og << 8 | ob;
      }
   }

   private static float pillOverlapT(int rx0, int ry0, int rx1, int ry1, float ix0, float iy0, float ix1, float iy1) {
      float ox0 = Math.max((float)rx0, ix0);
      float ox1 = Math.min((float)rx1, ix1);
      float oy0 = Math.max((float)ry0, iy0);
      float oy1 = Math.min((float)ry1, iy1);
      float ow = Math.max(0.0F, ox1 - ox0);
      float oh = Math.max(0.0F, oy1 - oy0);
      float pillArea = Math.max(1.0F, (float)(rx1 - rx0) * (ry1 - ry0));
      float t = ow * oh / pillArea;
      return t < 0.0F ? 0.0F : (t > 1.0F ? 1.0F : t);
   }

   private int sidebarIndexAt(double mx, double my) {
      for (int i = 0; i < this.sidebarRows.size(); i++) {
         WwSettingsScreen.SidebarRow r = this.sidebarRows.get(i);
         if (mx >= r.x && mx <= r.x + r.w && my >= r.y && my <= r.y + r.h) {
            return i;
         }
      }

      return -1;
   }

   private static int tabStripIndexAt(List<WwSettingsScreen.TabStripRow> rows, double mx, double my) {
      for (int i = 0; i < rows.size(); i++) {
         WwSettingsScreen.TabStripRow r = rows.get(i);
         if (mx >= r.x && mx <= r.x + r.w && my >= r.y && my <= r.y + r.h) {
            return i;
         }
      }

      return -1;
   }

   private static String stripSignature(List<WwSettingsScreen.TabStripRow> rows) {
      StringBuilder sb = new StringBuilder();

      for (WwSettingsScreen.TabStripRow r : rows) {
         sb.append(r.label).append('|');
      }

      return sb.toString();
   }

   private void tickPillIndicators() {
      long now = System.currentTimeMillis();
      long dt = this.pillLastTickMs == 0L ? 0L : now - this.pillLastTickMs;
      this.pillLastTickMs = now;
      this.sidebarIndicator.tick(dt);
      this.primaryTabIndicator.tick(dt);
      this.secondaryTabIndicator.tick(dt);
   }

   private boolean pageUsesCards(WwSettingsScreen.Page p) {
      return p != WwSettingsScreen.Page.WAYPOINTS_LABEL_STYLIST && p != WwSettingsScreen.Page.TEMPLATES && !this.isSearchActive();
   }

   private void buildCards() {
      this.contentCards.clear();
      if (this.pageUsesCards(this.page)) {
         if (!this.headers.isEmpty()) {
            int maxY = this.contentTop;

            for (Entry<AbstractWidget, Integer> e : this.contentBaseY.entrySet()) {
               AbstractWidget w = e.getKey();
               int baseY = e.getValue();
               maxY = Math.max(maxY, baseY + w.getHeight());
            }

            for (WwSettingsScreen.RowText r : this.rowTexts) {
               maxY = Math.max(maxY, r.y + r.boxHeight);
            }

            int cardGap = 10;
            int padTop = 6;
            int padBottom = 8;

            for (int i = 0; i < this.headers.size(); i++) {
               WwSettingsScreen.Header h = this.headers.get(i);
               int top = h.y - padTop;
               int bottom;
               if (i + 1 < this.headers.size()) {
                  bottom = this.headers.get(i + 1).y - cardGap;
               } else {
                  bottom = maxY + padBottom;
               }

               if (bottom > top + 8) {
                  this.contentCards.add(new WwSettingsScreen.ContentCard(top, bottom, h.text));
               }
            }
         }
      }
   }

   private void renderCards(GuiGraphics g) {
      if (!this.contentCards.isEmpty()) {
         int cardLeft = this.panelLeft + 8;
         int cardRight = this.panelRight - 8;

         for (WwSettingsScreen.ContentCard c : this.contentCards) {
            int top = c.top - this.contentScroll;
            int bot = c.bottom - this.contentScroll;
            if (bot >= this.contentTop && top <= this.contentBottom) {
               fillRounded(g, cardLeft, top, cardRight, bot, 806622228);
               outlineRounded(g, cardLeft, top, cardRight, bot, 822083583);
            }
         }
      }
   }

   private boolean isTabActive(WwSettingsScreen.TabStripRow r, boolean primary) {
      if (!primary) {
         return this.page == r.target;
      } else if (sidebarOf(this.page) == WwSettingsScreen.Page.IMPORT && r.target == WwSettingsScreen.Page.IMPORT) {
         return this.importSubTab == r.subTab;
      } else {
         if (r.target == WwSettingsScreen.Page.DEFAULTS_SINGLE) {
            WwSettingsScreen.Page s = sidebarOf(this.page);
            if (s == WwSettingsScreen.Page.WAYPOINTS) {
               return this.page == WwSettingsScreen.Page.DEFAULTS
                  || this.page == WwSettingsScreen.Page.DEFAULTS_SINGLE
                  || this.page == WwSettingsScreen.Page.DEFAULTS_CLUMP
                  || this.page == WwSettingsScreen.Page.DEFAULTS_GROUP;
            }
         }

         return this.page == r.target;
      }
   }

   private static boolean isShiftDown() {
      com.mojang.blaze3d.platform.Window window = Minecraft.getInstance().getWindow();
      return InputConstants.isKeyDown(window, 340) || InputConstants.isKeyDown(window, 344);
   }

   private static boolean isCtrlDown() {
      com.mojang.blaze3d.platform.Window window = Minecraft.getInstance().getWindow();
      return InputConstants.isKeyDown(window, 341) || InputConstants.isKeyDown(window, 345);
   }

   private static boolean isAltDown() {
      com.mojang.blaze3d.platform.Window window = Minecraft.getInstance().getWindow();
      return InputConstants.isKeyDown(window, 342) || InputConstants.isKeyDown(window, 346);
   }

   private static String sanitizeDefaultNameInput(String raw) {
      if (raw == null) {
         return "";
      } else {
         String s = raw.trim();
         return !s.equalsIgnoreCase("<default name>") && !s.equalsIgnoreCase("<default empty>") ? s : "";
      }
   }

   public WwSettingsScreen(Screen parent) {
      super(Component.literal("wWaypoints Settings"));
      this.parent = parent;
      this.screenOpenAnimStartMs = System.currentTimeMillis();
   }

   public static WwSettingsScreen labelPresetStylist(Screen parent, String presetId) {
      WwConfig cfg = wWaypointsClient.getConfig();
      if (cfg != null && presetId != null && !presetId.isBlank()) {
         cfg.activeLabelPresetId = presetId;
         wWaypointsClient.saveConfig();
      }
      WwSettingsScreen screen = new WwSettingsScreen(parent);
      screen.page = WwSettingsScreen.Page.WAYPOINTS_LABEL_STYLIST;
      screen.lastPage = WwSettingsScreen.Page.WAYPOINTS_LABEL_STYLIST;
      screen.forceComposerStylist = true;
      screen.stylistOpenAnimStartMs = System.currentTimeMillis();
      return screen;
   }

   public static WwSettingsScreen waypointLabelStylist(Screen parent, Waypoint waypoint, Runnable onSave) {
      WwSettingsScreen screen = new WwSettingsScreen(parent);
      screen.page = WwSettingsScreen.Page.WAYPOINTS_LABEL_STYLIST;
      screen.lastPage = WwSettingsScreen.Page.WAYPOINTS_LABEL_STYLIST;
      screen.detachedStylistWaypoint = waypoint;
      screen.detachedStylistOnSave = onSave;
      screen.stylistOpenAnimStartMs = System.currentTimeMillis();
      return screen;
   }

   public static WwSettingsScreen specialLabelStylist(Screen parent, HopliteAppearanceScreen.Kind kind) {
      WwSettingsScreen screen = new WwSettingsScreen(parent);
      screen.page = WwSettingsScreen.Page.WAYPOINTS_LABEL_STYLIST;
      screen.lastPage = WwSettingsScreen.Page.WAYPOINTS_LABEL_STYLIST;
      screen.specialStylistKind = kind != null ? kind : HopliteAppearanceScreen.Kind.SUPPLY_DROP;
      screen.detachedStylistWaypoint = screen.createSpecialStylistWaypoint(screen.specialStylistKind);
      screen.detachedStylistOnSave = screen::persistSpecialStylistWaypoint;
      screen.stylistOpenAnimStartMs = System.currentTimeMillis();
      return screen;
   }

   private boolean detachedStylistActive() {
      return this.detachedStylistWaypoint != null;
   }

   private boolean specialStylistActive() {
      return this.specialStylistKind != null;
   }

   private HopliteAppearanceScreen.Kind detachedSpecialWaypointKind() {
      if (this.specialStylistActive()) {
         return this.specialStylistKind;
      }
      Waypoint waypoint = this.detachedStylistWaypoint;
      if (waypoint == null || waypoint.getType() != Waypoint.Type.NORMAL) {
         return null;
      }
      if (waypoint.isDeathWaypoint()) {
         return HopliteAppearanceScreen.Kind.DEATH;
      }
      if (waypoint.isAutoSupplyDrop()) {
         return HopliteAppearanceScreen.Kind.SUPPLY_DROP;
      }
      if (waypoint.isAutoPickWaypoint() || wWaypointsClient.isAutoPickWaypoint(waypoint)) {
         return HopliteAppearanceScreen.Kind.AUTO_PICK;
      }
      return null;
   }

   private WwConfig.HopliteAppearance specialAppearance(HopliteAppearanceScreen.Kind kind) {
      WwConfig cfg = wWaypointsClient.getConfig();
      if (cfg == null || kind == null) return null;
      return switch (kind) {
         case AUTO_PICK -> cfg.hopliteAutoPickAppearance;
         case DEATH -> cfg.deathWaypointAppearance;
         case SUPPLY_DROP -> cfg.hopliteSupplyDropAppearance;
      };
   }

   private WwConfig.HopliteAppearance defaultSpecialAppearance(HopliteAppearanceScreen.Kind kind) {
      return switch (kind) {
         case AUTO_PICK -> WwConfig.defaultHopliteAutoPickAppearance();
         case DEATH -> WwConfig.defaultDeathWaypointAppearance();
         case SUPPLY_DROP -> WwConfig.defaultHopliteSupplyDropAppearance();
      };
   }

   private void copySpecialAppearanceInto(WwConfig.HopliteAppearance src, WwConfig.HopliteAppearance dst) {
      if (src == null || dst == null) return;
      dst.displayMode = src.displayMode;
      dst.labelType = src.labelType;
      dst.colorRule = src.colorRule;
      dst.fixedColorRgb = src.fixedColorRgb;
      dst.iconId = src.iconId;
      dst.customIconFile = src.customIconFile;
      dst.waypointName = src.waypointName;
      dst.showDistance = src.showDistance;
      dst.blockThroughWalls = src.blockThroughWalls;
      dst.labelFadeStartBlocks = src.labelFadeStartBlocks;
      dst.labelFadeEndBlocks = src.labelFadeEndBlocks;
      dst.outlineOpacityPercent = src.outlineOpacityPercent;
      dst.fillOpacityPercent = src.fillOpacityPercent;
      dst.outlineThickness = src.outlineThickness;
      dst.iconScale = src.iconScale;
      dst.labelComposition = src.labelComposition != null ? LabelCompositions.deepCopy(src.labelComposition) : null;
      dst.labelGlobals = src.labelGlobals != null ? LabelGlobals.copy(src.labelGlobals) : null;
   }

   private Waypoint createSpecialStylistWaypoint(HopliteAppearanceScreen.Kind kind) {
      WwConfig.HopliteAppearance a = this.specialAppearance(kind);
      if (a == null) {
         a = switch (kind) {
            case AUTO_PICK -> WwConfig.defaultHopliteAutoPickAppearance();
            case DEATH -> WwConfig.defaultDeathWaypointAppearance();
            case SUPPLY_DROP -> WwConfig.defaultHopliteSupplyDropAppearance();
         };
      }
      this.ensureSpecialAppearanceStyle(kind, a);
      int color = a.fixedColorRgb & 0xFFFFFF;
      String name = switch (kind) {
         case AUTO_PICK -> "AutoPick";
         case DEATH -> "\u2620 Latest Death";
         case SUPPLY_DROP -> "Supply Drop 1";
      };
      if (a.waypointName != null && !a.waypointName.isBlank()) {
         name = a.waypointName;
      }
      name = this.specialPreviewName(kind, name);
      Waypoint wp = new Waypoint("special_stylist_" + kind.name().toLowerCase(Locale.ROOT), BlockPos.ZERO, name, color, "minecraft:grass_block", false, Waypoint.Type.NORMAL);
      wp.setDisplayMode(a.displayMode != null ? a.displayMode : Waypoint.DisplayMode.LABEL_ONLY);
      wp.setLabelType(Waypoint.LabelType.STYLIST);
      wp.setShowDistanceOverride(a.showDistance);
      wp.setLabelComposition(LabelCompositions.deepCopy(a.labelComposition));
      wp.setLabelGlobals(LabelGlobals.copy(a.labelGlobals));
      if (kind == HopliteAppearanceScreen.Kind.DEATH) {
         wp.setDeathWaypoint(true);
      } else if (kind == HopliteAppearanceScreen.Kind.SUPPLY_DROP) {
         wp.setAutoSupplyDrop(true);
      } else if (kind == HopliteAppearanceScreen.Kind.AUTO_PICK) {
         wp.setAutoPickWaypoint(true);
      }
      return wp;
   }

   private void ensureSpecialAppearanceStyle(HopliteAppearanceScreen.Kind kind, WwConfig.HopliteAppearance a) {
      if (a == null || kind == null) return;
      a.colorRule = WwConfig.DefaultColorRule.FIXED;
      a.displayMode = kind == HopliteAppearanceScreen.Kind.AUTO_PICK ? Waypoint.DisplayMode.BOTH : Waypoint.DisplayMode.LABEL_ONLY;
      a.labelType = Waypoint.LabelType.STYLIST;
      if (kind == HopliteAppearanceScreen.Kind.DEATH && (a.waypointName == null || a.waypointName.isBlank() || "Death".equals(a.waypointName))) {
         a.waypointName = "\u2620 <status> Death";
      }
      if (kind == HopliteAppearanceScreen.Kind.SUPPLY_DROP && (a.waypointName == null || a.waypointName.isBlank() || "Supply Drop".equals(a.waypointName))) {
         a.waypointName = "Supply Drop <#>";
      }
      if (a.labelComposition == null) {
         a.labelComposition = this.defaultSpecialComposition(kind);
      }
      if (a.labelGlobals == null) {
         a.labelGlobals = this.defaultSpecialGlobals(kind);
      }
   }

   private LabelComposition defaultSpecialComposition(HopliteAppearanceScreen.Kind kind) {
      LabelComposition comp = BuiltInPresets.compositionFor("builtin.icon");
      if (comp == null) {
         comp = LabelCompositions.defaultComposition();
      }
      if (comp.icon != null) {
         comp.icon.source = IconElement.Source.FIRST_LETTER;
         comp.icon.customIconFile = "";
         comp.icon.iconId = "minecraft:grass_block";
         comp.icon.capitalizeInitial = true;
         if (kind == HopliteAppearanceScreen.Kind.AUTO_PICK) {
            comp.icon.source = IconElement.Source.CUSTOM;
            comp.icon.customIconFile = "autopick.png";
         } else if (kind == HopliteAppearanceScreen.Kind.SUPPLY_DROP) {
            comp.icon.source = IconElement.Source.CUSTOM;
            comp.icon.customIconFile = "supply_drop.png";
         }
      }
      return comp;
   }

   private LabelComposition specialPresetComposition(HopliteAppearanceScreen.Kind kind) {
      if (this.specialStylistActive()) {
         WwConfig.HopliteAppearance defaults = this.defaultSpecialAppearance(kind);
         if (defaults != null && defaults.labelComposition != null) {
            return LabelCompositions.deepCopy(defaults.labelComposition);
         }
      }
      WwConfig.HopliteAppearance appearance = this.specialAppearance(kind);
      if (appearance != null && appearance.labelComposition != null) {
         return LabelCompositions.deepCopy(appearance.labelComposition);
      }
      return this.defaultSpecialComposition(kind);
   }

   private LabelGlobals specialPresetGlobals(HopliteAppearanceScreen.Kind kind) {
      if (this.specialStylistActive()) {
         WwConfig.HopliteAppearance defaults = this.defaultSpecialAppearance(kind);
         if (defaults != null && defaults.labelGlobals != null) {
            return LabelGlobals.copy(defaults.labelGlobals);
         }
      }
      WwConfig.HopliteAppearance appearance = this.specialAppearance(kind);
      if (appearance != null && appearance.labelGlobals != null) {
         return LabelGlobals.copy(appearance.labelGlobals);
      }
      return this.defaultSpecialGlobals(kind);
   }

   private LabelGlobals defaultSpecialGlobals(HopliteAppearanceScreen.Kind kind) {
      LabelGlobals globals = BuiltInPresets.globalsFor("builtin.icon");
      if (globals == null) {
         globals = LabelGlobals.fromConfig(wWaypointsClient.getConfig());
      }
      if (kind == HopliteAppearanceScreen.Kind.AUTO_PICK) {
         globals.labelFadeStartBlocks = (float) com.wwaypoints.client.WaypointFadeDefaults.HOPLITE_AUTO_PICK_LABEL_FADE_START_BLOCKS;
         globals.labelFadeEndBlocks = (float) com.wwaypoints.client.WaypointFadeDefaults.HOPLITE_AUTO_PICK_LABEL_FADE_END_BLOCKS;
      } else if (kind == HopliteAppearanceScreen.Kind.SUPPLY_DROP) {
         globals.labelFadeStartBlocks = (float) com.wwaypoints.client.WaypointFadeDefaults.HOPLITE_SUPPLY_LABEL_FADE_START_BLOCKS;
         globals.labelFadeEndBlocks = (float) com.wwaypoints.client.WaypointFadeDefaults.HOPLITE_SUPPLY_LABEL_FADE_END_BLOCKS;
      } else if (kind == HopliteAppearanceScreen.Kind.DEATH) {
         globals.labelFadeStartBlocks = (float) com.wwaypoints.client.WaypointFadeDefaults.DEATH_LABEL_FADE_START_BLOCKS;
         globals.labelFadeEndBlocks = (float) com.wwaypoints.client.WaypointFadeDefaults.DEATH_LABEL_FADE_END_BLOCKS;
      }
      return globals;
   }

   private void persistSpecialStylistWaypoint() {
      WwConfig.HopliteAppearance a = this.specialAppearance(this.specialStylistKind);
      Waypoint waypoint = this.detachedStylistWaypoint;
      if (a == null || waypoint == null) return;
      LabelComposition oldComp = a.labelComposition != null ? LabelCompositions.deepCopy(a.labelComposition) : null;
      LabelGlobals oldGlobals = a.labelGlobals != null ? LabelGlobals.copy(a.labelGlobals) : null;
      a.colorRule = WwConfig.DefaultColorRule.FIXED;
      a.fixedColorRgb = waypoint.getColor() & 0xFFFFFF;
      if (!this.specialStylistActive()) {
         a.waypointName = waypoint.getName() != null ? waypoint.getName() : "";
      } else if (a.waypointName == null || a.waypointName.isBlank()) {
         a.waypointName = waypoint.getName() != null ? waypoint.getName() : "";
      }
      a.displayMode = waypoint.getDisplayMode() != null ? waypoint.getDisplayMode() : Waypoint.DisplayMode.LABEL_ONLY;
      a.labelType = Waypoint.LabelType.STYLIST;
      a.showDistance = waypoint.getShowDistanceOverride() == null || waypoint.getShowDistanceOverride();
      a.labelComposition = waypoint.hasLabelComposition()
         ? LabelCompositions.deepCopy(waypoint.getLabelComposition())
         : this.defaultSpecialComposition(this.specialStylistKind);
      a.labelGlobals = waypoint.hasLabelGlobals()
         ? LabelGlobals.copy(waypoint.getLabelGlobals())
         : this.defaultSpecialGlobals(this.specialStylistKind);
      if (a.labelGlobals != null) {
         a.labelFadeStartBlocks = a.labelGlobals.labelFadeStartBlocks;
         a.labelFadeEndBlocks = a.labelGlobals.labelFadeEndBlocks;
      }
      if (a.labelComposition != null && a.labelComposition.icon != null) {
         a.customIconFile = a.labelComposition.icon.customIconFile != null ? a.labelComposition.icon.customIconFile : "";
         a.iconId = a.labelComposition.icon.iconId != null ? a.labelComposition.icon.iconId : "";
      }
      this.clearStaleSpecialBakedCopies(this.specialStylistKind, oldComp, oldGlobals);
      wWaypointsClient.saveConfig();
   }

   private void clearStaleSpecialBakedCopies(HopliteAppearanceScreen.Kind kind, LabelComposition oldComp, LabelGlobals oldGlobals) {
      if (kind == null || wWaypointsClient.waypointManager == null) return;
      boolean changed = false;
      for (Waypoint wp : wWaypointsClient.waypointManager.getInternal()) {
         if (wp == null || wp.getType() != Waypoint.Type.NORMAL || !this.specialKindMatchesWaypoint(kind, wp)) continue;
         if (oldComp != null && wp.hasLabelComposition() && LabelCompositions.equals(wp.getLabelComposition(), oldComp)) {
            wp.clearLabelComposition();
            wp.setLabelType(Waypoint.LabelType.STYLIST);
            changed = true;
         }
         if (oldGlobals != null && wp.hasLabelGlobals() && LabelGlobals.equals(wp.getLabelGlobals(), oldGlobals)) {
            wp.clearLabelGlobals();
            wp.setLabelType(Waypoint.LabelType.STYLIST);
            changed = true;
         }
      }
      if (changed) {
         wWaypointsClient.saveWaypoints();
      }
   }

   private boolean specialKindMatchesWaypoint(HopliteAppearanceScreen.Kind kind, Waypoint waypoint) {
      if (kind == null || waypoint == null) return false;
      return switch (kind) {
         case AUTO_PICK -> waypoint.isAutoPickWaypoint() || wWaypointsClient.isAutoPickWaypoint(waypoint);
         case DEATH -> waypoint.isDeathWaypoint();
         case SUPPLY_DROP -> waypoint.isAutoSupplyDrop();
      };
   }

   private boolean detachedWaypointSupportsDeleteOnArrival() {
      Waypoint waypoint = this.detachedStylistWaypoint;
      return waypoint != null && (waypoint.isDeathWaypoint() || waypoint.isAutoSupplyDrop() || waypoint.isAutoPickWaypoint() || wWaypointsClient.isAutoPickWaypoint(waypoint));
   }

   private boolean detachedWaypointDeleteOnArrival() {
      Waypoint waypoint = this.detachedStylistWaypoint;
      if (waypoint == null) return true;
      if (waypoint.isDeathWaypoint()) {
         return waypoint.isDeleteOnArrival();
      }
      if (waypoint.hasDeleteOnArrivalOverride()) {
         return waypoint.isDeleteOnArrival();
      }
      WwConfig cfg = wWaypointsClient.getConfig();
      if (cfg == null) return true;
      if (waypoint.isAutoSupplyDrop()) {
         return cfg.hopliteSupplyDropDeleteOnArrivalDefault == null || cfg.hopliteSupplyDropDeleteOnArrivalDefault;
      }
      return cfg.hopliteAutoPickDeleteOnArrivalDefault == null || cfg.hopliteAutoPickDeleteOnArrivalDefault;
   }

   private void setDetachedWaypointDeleteOnArrival(boolean enabled) {
      Waypoint waypoint = this.detachedStylistWaypoint;
      if (waypoint == null || !this.detachedWaypointSupportsDeleteOnArrival()) return;
      waypoint.setDeleteOnArrivalOverride(enabled);
      if (!waypoint.isAutoPickWaypoint() && wWaypointsClient.isAutoPickWaypoint(waypoint)) {
         waypoint.setAutoPickWaypoint(true);
      }
      if (!this.specialStylistActive()) {
         wWaypointsClient.saveWaypoints();
      }
      if (this.detachedStylistOnSave != null) {
         this.detachedStylistOnSave.run();
      }
   }

   private WwSettingsScreen reopenCurrentPage() {
      WwSettingsScreen screen = new WwSettingsScreen(parent);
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
      GlassyDropdown.closeAnyMenu();
      if (this.lastPage == WwSettingsScreen.Page.WAYPOINTS_LABEL_STYLIST && this.lastPage != this.page && this.forceComposerStylist) {
         this.stylistMaybeSavePreviewColor(true);
      }

      if (this.lastPage != this.page) {
         this.contentScroll = 0;
         this.lastPage = this.page;
      }

      this.clearWidgets();
      this.tooltips.clear();
      this.headers.clear();
      this.rowTexts.clear();
      this.stylistRowTexts.clear();
      this.composerPropRowTexts.clear();
      this.fixedWidgets.clear();
      this.keybindButtons.clear();
      this.contentBaseY.clear();
      this.contentBaseActive.clear();
      this.sidebarRows.clear();
      this.tabStripRows.clear();
      this.secondaryTabStripRows.clear();
      this.contentCards.clear();
      this.searchJumpTargets.clear();
      this.rowActionTargets.clear();
      this.stylistLeftScrollWidgets.clear();
      this.stylistLeftScrollBaseYByWidget.clear();
      this.stylistLeftScrollDesiredVisible.clear();
      this.stylistLeftScrollDesiredActive.clear();
      this.composerPropsScrollWidgets.clear();
      this.composerPropsScrollBaseYByWidget.clear();
      this.composerPropsScrollDesiredVisible.clear();
      this.composerPropsScrollDesiredActive.clear();
      this.composerDisclosureClips.clear();
      this.composerPropsDisclosureKeyByWidget.clear();
      this.composerPropsDisclosureKeyByRow.clear();
      this.composerPropsActiveDisclosureKey = null;
      this.embeddedPresetLibrary = null;
      this.embeddedPresetMouseActive = false;
      this.searchEntries.clear();
      this.settingsSearchBox = null;
      this.jumpHighlightBaseX = -1;
      this.jumpHighlightBaseY = -1;
      Minecraft mc = this.minecraft != null ? this.minecraft : Minecraft.getInstance();
      float baseScale = WwUiScale.menuScaleFactor(mc, wWaypointsClient.getConfig());
      int actualW = mc.getWindow().getGuiScaledWidth();
      int actualH = mc.getWindow().getGuiScaledHeight();
      final float targetW = 980.0F;
      final float targetH = 560.0F;
      float fitScale = Math.min(1.0F, Math.min(actualW / targetW, actualH / targetH));
      this.screenScale = Mth.clamp(Math.min(baseScale, fitScale), 0.25F, baseScale);
      double actualGuiScale = mc.getWindow().getGuiScale();
      if (actualGuiScale > 0.0) {
         int effectivePx = Math.max(1, Math.round(this.screenScale * (float)actualGuiScale));
         float snappedScale = (float)(effectivePx / actualGuiScale);
         this.screenScale = Mth.clamp(snappedScale, 0.25F, baseScale);
      }
      this.width = Math.max(1, Math.round(actualW / this.screenScale));
      this.height = Math.max(1, Math.round(actualH / this.screenScale));
      if (this.prevScreenW != this.width || this.prevScreenH != this.height) {
         this.sidebarIndicator.reset();
         this.primaryTabIndicator.reset();
         this.secondaryTabIndicator.reset();
      }
      this.prevScreenW = this.width;
      this.prevScreenH = this.height;
      float ui = this.computeUiScale();
      int margin = 8;
      if (windowedMode) {
         int minDim = Math.min(this.width, this.height);
         int windowMargin = Math.max(8, Math.min(24, minDim / 18));
         int wWin = Math.min(this.width - windowMargin * 2, 920);
         int hWin = Math.min(this.height - windowMargin * 2, 560);
         this.frameLeft = (this.width - wWin) / 2;
         this.frameTop = (this.height - hWin) / 2;
         this.frameRight = this.frameLeft + wWin;
         this.frameBottom = this.frameTop + hWin;
      } else {
         this.frameLeft = 0;
         this.frameTop = 0;
         this.frameRight = this.width;
         this.frameBottom = this.height;
      }

      this.panelTop = this.frameTop + 6;
      this.panelBottom = this.frameBottom - 6;
      int frameW = Math.max(1, this.frameRight - this.frameLeft);
      this.sidebarWidth = Math.min(190, Math.max(130, frameW / 6));
      int gap = 8;
      this.sidebarLeft = this.frameLeft + margin;
      this.sidebarRight = this.sidebarLeft + this.sidebarWidth;
      this.panelLeft = this.sidebarRight + gap;
      this.panelRight = Math.max(this.panelLeft + 1, this.frameRight - margin);
      this.panelWidth = Math.max(1, this.panelRight - this.panelLeft);
      int headerHeight = Math.max(16, Math.round(18.0F * ui));
      int headerGap = Math.max(4, Math.round(6.0F * ui));
      int btnH = Math.max(14, Math.round(20.0F * ui));
      int rowGap = Math.max(3, Math.round(6.0F * ui));
      this.contentBottom = this.panelBottom - 6;
      this.contentTop = this.panelTop + 2 + headerHeight + headerGap;
      if (this.detachedStylistActive()) {
         this.panelLeft = this.frameLeft + margin;
         this.panelRight = Math.max(this.panelLeft + 1, this.frameRight - margin);
         this.panelWidth = Math.max(1, this.panelRight - this.panelLeft);
         this.sidebarLeft = this.frameLeft + margin;
         this.sidebarRight = this.sidebarLeft;
         this.sidebarWidth = 0;
         this.contentBottom = this.panelBottom - 6;
         this.contentTop = this.panelTop + 2 + headerHeight + headerGap;
         this.prepareDetachedStylistConfig();
         this.buildLabelComposerPage(this.contentTop, btnH, rowGap);
         int closeSize = 14;
         GlassyTextureButton closeBtn = new GlassyTextureButton(
            this.frameRight - closeSize - 6,
            this.frameTop + 5,
            closeSize,
            closeSize,
            Component.literal("Close label editor"),
            () -> CLOSE_ICON,
            10,
            0,
            this::closeScreen
         );
         this.addRenderableWidget(closeBtn);
         this.putTip(closeBtn, "Close label editor");
         this.fixedWidgets.add(closeBtn);
         this.captureContentBaseY();
         this.contentScroll = 0;
         this.contentMaxScroll = 0;
         this.applyContentScroll();
         return;
      }
      this.searchEntries.addAll(this.buildSettingsSearchIndexSnapshot(this.contentTop, btnH, rowGap));
      if (!this.isSearchActive() && this.page == WwSettingsScreen.Page.WAYPOINTS_LABEL_STYLIST && !this.showingEmbeddedPresetLibrary()) {
         this.syncActiveLabelPresetIntoConfig();
      }
      int searchW = Math.min(360, Math.max(220, Math.round(this.panelWidth * 0.38F)));
      int searchX = this.panelLeft + 14;
      int searchY = this.panelTop - 1;
      this.settingsSearchBox = new WwSettingsScreen.OffsetEditBox(
         this.font, searchX + 4, this.panelTop + 2, searchW - 8, 16, Component.literal("Settings search"), 1
      ).withGlassyChrome();
      this.settingsSearchBox.setMaxLength(80);
      this.settingsSearchBox.setValue(this.settingsSearchQuery != null ? this.settingsSearchQuery : "");
      this.settingsSearchBox.setHint(Component.literal("Search settings..."));
      this.settingsSearchBox.setBordered(false);
      this.settingsSearchBox.setTextColor(-1381654);
      this.settingsSearchBox.setTextColorUneditable(-7364429);
      this.settingsSearchBox.setResponder(this::onSearchQueryChanged);
      this.addRenderableWidget(this.settingsSearchBox);
      this.fixedWidgets.add(this.settingsSearchBox);
      int sidebarTop = this.panelTop + 2;
      int sidebarRowH = 18;
      int sidebarPad = 8;
      int sidebarY = sidebarTop + sidebarPad + headerHeight + headerGap;
      int sy = sidebarY;
      int indentStep = Math.max(10, Math.round(12.0F * ui));

      for (WwSettingsScreen.SidebarEntry entry : sidebarEntries()) {
         WwSettingsScreen.Page captured = entry.page;
         int indent = entry.indentLevel * indentStep;
         int bx = this.sidebarLeft + indent;
         int bw = Math.max(1, this.sidebarWidth - indent);
         this.sidebarRows.add(new WwSettingsScreen.SidebarRow(captured, bx, sy, bw, sidebarRowH, entry.indentLevel));
         sy += sidebarRowH + 2;
      }

      this.layoutTabStrips();
      this.buildPageContent(this.contentTop, btnH, rowGap);
      this.buildCards();
      int topBtnSize = 14;
      int topBtnY = this.frameTop + 5;
      int topBtnGap = 3;
      int topBtnPad = 0;
      int closeBtnX = this.frameRight - topBtnSize - 6;
      GlassyTextureButton closeBtn = new GlassyTextureButton(
         closeBtnX, topBtnY, topBtnSize, topBtnSize,
         Component.literal("Close settings"),
         () -> CLOSE_ICON, 10, topBtnPad, this::closeScreen
      );
      this.addRenderableWidget(closeBtn);
      this.putTip(closeBtn, "Close settings");
      this.fixedWidgets.add(closeBtn);
      int expandBtnX = closeBtnX - topBtnSize - topBtnGap;
      GlassyTextureButton expandBtn = new GlassyTextureButton(
         expandBtnX, topBtnY, topBtnSize, topBtnSize,
         Component.literal(windowedMode ? "Expand to fullscreen" : "Shrink to window"),
         () -> windowedMode ? EXPAND_ICON_WINDOWED : EXPAND_ICON_MAXIMIZED,
         10, topBtnPad, this::toggleWindowedMode
      );
      this.addRenderableWidget(expandBtn);
      this.putTip(expandBtn, windowedMode ? "Expand to fullscreen" : "Shrink to window");
      this.expandButton = expandBtn;
      this.fixedWidgets.add(expandBtn);
      int resetPageBtnX = expandBtnX - topBtnSize - topBtnGap;
      GlassyTextureButton resetPageBtn = new GlassyTextureButton(
         resetPageBtnX, topBtnY, topBtnSize, topBtnSize,
         Component.literal("Reset page to defaults"),
         () -> RESET_PAGE_ICON, 10, topBtnPad, this::resetCurrentPageToDefaults
      );
      if (this.page == WwSettingsScreen.Page.WAYPOINTS_LABEL_STYLIST) {
         resetPageBtn.active = false;
      }
      this.addRenderableWidget(resetPageBtn);
      this.putTip(resetPageBtn, this.page == WwSettingsScreen.Page.WAYPOINTS_LABEL_STYLIST
         ? "Use the local reset buttons in Waypoint Presets."
         : "Reset current page settings to defaults");
      this.fixedWidgets.add(resetPageBtn);
      if (this.isSearchActive() && this.settingsSearchBox != null) {
         this.settingsSearchBox.setFocused(true);
         this.settingsSearchBox.setCursorPosition(this.settingsSearchBox.getValue().length());
         this.settingsSearchBox.setHighlightPos(this.settingsSearchBox.getCursorPosition());
      }

      this.captureContentBaseY();
      this.recomputeContentScrollBounds();
      if (!this.isSearchActive() && this.jumpHighlightUntilMs > System.currentTimeMillis() && this.jumpHighlightBaseY >= 0) {
         this.contentScroll = Mth.clamp(this.jumpHighlightBaseY - this.contentTop - 12, 0, this.contentMaxScroll);
      }

      if (!this.isSearchActive() && (this.page == WwSettingsScreen.Page.WAYPOINTS_LABEL_STYLIST || this.page == WwSettingsScreen.Page.TEMPLATES)) {
         this.contentScroll = 0;
         this.contentMaxScroll = 0;
      }

      this.applyContentScroll();
   }

   public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float delta) {
      this.floatingTooltip = null;
      int mx = Math.round(mouseX / this.screenScale);
      int my = Math.round(mouseY / this.screenScale);
      boolean detachedStylistOverlay = this.detachedStylistActive() && this.stylistOpenAnimationActive() && this.parent != null;
      if (detachedStylistOverlay) {
         this.parent.render(guiGraphics, mouseX, mouseY, delta);
      }
      if (this.updateComposerDisclosureAnimations()) {
         this.init();
      }
      WwConfig cfg = wWaypointsClient.getConfig();
      guiGraphics.pose().pushMatrix();
      guiGraphics.pose().scale(this.screenScale, this.screenScale);
      int darkness = cfg != null ? Math.max(0, Math.min(100, cfg.menuBackgroundDarknessPercent)) : 55;
      int alpha = (int)Math.round(darkness / 100.0 * 255.0);
      if (!detachedStylistOverlay) {
         guiGraphics.fill(0, 0, this.width, this.height, alpha << 24);
      }
      float animT = 1.0F;
      boolean animPosePushed = false;
      boolean screenOpenPosePushed = false;
      if (WwAnimations.all() && !this.detachedStylistActive()) {
         WwAnimations.OpenProfile openProfile = WwAnimations.allOpenProfile();
         float openT = WwAnimations.progress(this.screenOpenAnimStartMs, openProfile.durationMs());
         if (openT < 1.0F) {
            float e = WwAnimations.ease(openT, openProfile.curve());
            float scale = openProfile.startScale() + (1.0F - openProfile.startScale()) * e + openProfile.overshoot() * (float)Math.sin(e * Math.PI);
            float settleY = (1.0F - e) * openProfile.slideUpPx();
            float cx = this.frameLeft + Math.max(1, this.frameRight - this.frameLeft) / 2.0F;
            float cy = this.frameTop + Math.max(1, this.frameBottom - this.frameTop) / 2.0F;
            guiGraphics.pose().pushMatrix();
            guiGraphics.pose().translate(cx, cy + settleY);
            guiGraphics.pose().scale(scale, scale);
            guiGraphics.pose().translate(-cx, -cy);
            screenOpenPosePushed = true;
         }
      }
      if (this.modeAnimActive && WwAnimations.enabled()) {
         long elapsed = System.currentTimeMillis() - this.modeAnimStartMs;
         animT = Math.max(0.0F, Math.min(1.0F, (float)elapsed / 280.0F));
         // easeInOutCubic — smoother than easeOutCubic: no snap-out at the end
         float e = animT < 0.5F
            ? 4.0F * animT * animT * animT
            : 1.0F - (float)Math.pow(-2.0F * animT + 2.0F, 3.0) / 2.0F;
         int fW = Math.max(1, this.frameRight - this.frameLeft);
         int fH = Math.max(1, this.frameBottom - this.frameTop);
         int oW = Math.max(1, this.animFromRight - this.animFromLeft);
         int oH = Math.max(1, this.animFromBottom - this.animFromTop);
         float iLeft = this.animFromLeft + (this.frameLeft - this.animFromLeft) * e;
         float iTop = this.animFromTop + (this.frameTop - this.animFromTop) * e;
         float iW = oW + (fW - oW) * e;
         float iH = oH + (fH - oH) * e;
         float sx = iW / fW;
         float sy = iH / fH;
         guiGraphics.pose().pushMatrix();
         guiGraphics.pose().translate(iLeft - this.frameLeft * sx, iTop - this.frameTop * sy);
         guiGraphics.pose().scale(sx, sy);
         animPosePushed = true;
         if (animT >= 1.0F) {
            this.modeAnimActive = false;
         }
      } else if (this.modeAnimActive) {
         this.modeAnimActive = false;
      }

      if (windowedMode || this.modeAnimActive) {
         int wfx0 = this.frameLeft;
         int wfy0 = this.frameTop;
         int wfx1 = this.frameRight;
         int wfy1 = this.frameBottom;
         guiGraphics.fill(wfx0 - 4, wfy0 - 4, wfx1 + 4, wfy1 + 4, 1426063360);
         guiGraphics.fill(wfx0, wfy0, wfx1, wfy1, -1341124592);
      }

      if (this.detachedStylistActive()) {
         boolean stylistAnim = this.stylistOpenAnimationActive();
         if (stylistAnim) {
            float t = this.stylistOpenAnimationProgress();
            this.renderStylistOpenAnimationBackdrop(guiGraphics, t);
            this.pushStylistOpenAnimationPose(guiGraphics, t);
         }
         this.renderDetachedStylistShell(guiGraphics, mx, my, delta);
         if (stylistAnim) {
            guiGraphics.pose().popMatrix();
            this.renderStylistOpenAnimationForeground(guiGraphics, this.stylistOpenAnimationProgress());
         }
         this.renderFocusOutlines(guiGraphics, mx, my);
         this.updatePointerCursor(mx, my);
         GlassyDropdown.renderGlobalMenu(guiGraphics, mx, my);
         if (animPosePushed) {
            guiGraphics.pose().popMatrix();
         }
         if (screenOpenPosePushed) {
            guiGraphics.pose().popMatrix();
         }

         guiGraphics.pose().popMatrix();
         this.renderTooltips(guiGraphics, mx, my, mouseX, mouseY);
         return;
      }

      int sidebarX0 = this.sidebarLeft - 6;
      int sidebarX1 = this.sidebarRight + 6;
      int panelX0 = this.panelLeft - 6;
      int panelX1 = this.panelRight + 6;
      int y0 = this.panelTop - 6;
      int y1 = this.panelBottom;
      guiGraphics.fill(sidebarX0, y0, sidebarX1, y1, -1341124592);
      guiGraphics.renderOutline(sidebarX0, y0, sidebarX1 - sidebarX0, y1 - y0, 822083583);
      guiGraphics.fill(sidebarX0, y0, sidebarX1, y0 + 24, -2145378272);
      guiGraphics.fill(panelX0, y0, panelX1, y1, -1341124592);
      guiGraphics.renderOutline(panelX0, y0, panelX1 - panelX0, y1 - y0, 822083583);
      guiGraphics.fill(panelX0, y0, panelX1, y0 + 24, -2145378272);
      guiGraphics.drawCenteredString(this.font, Component.literal("wWaypoints"), this.sidebarLeft + this.sidebarWidth / 2, this.panelTop + 2, -1381654);
      this.renderSearchBoxChrome(guiGraphics);
      this.tickPillIndicators();
      WwSettingsScreen.Page activeSidebar = sidebarOf(this.page);
      int sidebarTargetIdx = -1;
      if (this.pillPressGroup == WwSettingsScreen.PillGroup.SIDEBAR && this.pillPressHoverIdx >= 0 && this.pillPressHoverIdx < this.sidebarRows.size()) {
         sidebarTargetIdx = this.pillPressHoverIdx;
      } else if (!this.isSearchActive()) {
         for (int i = 0; i < this.sidebarRows.size(); i++) {
            if (this.sidebarRows.get(i).page == activeSidebar) {
               sidebarTargetIdx = i;
               break;
            }
         }
      }

      if (sidebarTargetIdx >= 0) {
         WwSettingsScreen.SidebarRow tr = this.sidebarRows.get(sidebarTargetIdx);
         this.sidebarIndicator.setTarget(tr.x + 4, tr.y + 1, tr.x + tr.w - 4, tr.y + tr.h - 1);
      } else {
         this.sidebarIndicator.reset();
      }

      boolean haveSidebarInd = sidebarTargetIdx >= 0 && this.sidebarIndicator.initialized;
      if (haveSidebarInd) {
         int ix0 = Math.round(this.sidebarIndicator.x0);
         int iy0 = Math.round(this.sidebarIndicator.y0);
         int ix1 = Math.round(this.sidebarIndicator.x1);
         int iy1 = Math.round(this.sidebarIndicator.y1);
         fillRounded(guiGraphics, ix0, iy0, ix1, iy1, -14009771);
         outlineRounded(guiGraphics, ix0, iy0, ix1, iy1, -11756801);
      }

      boolean pressingSidebar = this.pillPressGroup == WwSettingsScreen.PillGroup.SIDEBAR;

      for (WwSettingsScreen.SidebarRow row : this.sidebarRows) {
         int pillX0 = row.x + 4;
         int pillX1 = row.x + row.w - 4;
         int pillY0 = row.y + 1;
         int pillY1 = row.y + row.h - 1;
         float tOverlap = haveSidebarInd
            ? pillOverlapT(
               pillX0, pillY0, pillX1, pillY1, this.sidebarIndicator.x0, this.sidebarIndicator.y0, this.sidebarIndicator.x1, this.sidebarIndicator.y1
            )
            : 0.0F;
         boolean hovered = mx >= row.x && mx <= row.x + row.w && my >= row.y && my <= row.y + row.h;
         if (!pressingSidebar && hovered && tOverlap < 0.1F) {
            fillRounded(guiGraphics, pillX0, pillY0, pillX1, pillY1, 536870911);
         }

         String label = sidebarLabelFor(row.page);
         int color = argbLerp(-4208688, -1381654, tOverlap);
         Identifier navIcon = sidebarIconFor(row.page);
         int labelX = row.x + 12;
         if (navIcon != null) {
            int iconY = row.y + (row.h - 16) / 2;
            int iconTint = argbLerp(0xFF8A93A0, ACCENT, tOverlap);
            guiGraphics.blit(RenderPipelines.GUI_TEXTURED, navIcon, labelX, iconY, 0.0F, 0.0F, 16, 16, 16, 16, iconTint);
            labelX += 22;
         }
         guiGraphics.drawString(this.font, Component.literal(label), labelX, row.y + (row.h - 8) / 2, color, false);
      }

      this.renderTabStrip(guiGraphics, mx, my, this.tabStripRows, true);
      this.renderTabStrip(guiGraphics, mx, my, this.secondaryTabStripRows, false);
      this.applyContentScroll();

      for (GuiEventListener child : this.children()) {
         if (!(child instanceof AbstractWidget w && (this.contentBaseY.containsKey(w) || this.composerPropsScrollWidgets.contains(w))) && child instanceof Renderable r) {
            r.render(guiGraphics, mx, my, delta);
         }
      }

      if (this.showingEmbeddedPresetLibrary()) {
         if (this.embeddedPresetLibrary != null) {
            this.embeddedPresetLibrary.render(guiGraphics, mx, my, delta);
         }
      } else {
         guiGraphics.enableScissor(this.scFloor(panelX0), this.scFloor(this.contentTop), this.scCeil(panelX1), this.scCeil(this.contentBottom));
         if (!this.isSearchActive() && this.page == WwSettingsScreen.Page.WAYPOINTS_LABEL_STYLIST) {
            boolean stylistAnim = this.stylistOpenAnimationActive();
            if (stylistAnim) {
               float t = this.stylistOpenAnimationProgress();
               this.renderStylistOpenAnimationBackdrop(guiGraphics, t);
               this.pushStylistOpenAnimationPose(guiGraphics, t);
            }
            this.renderWaypointLabelStylistPanels(guiGraphics, mx, my);
            this.renderRowTextsWrapped(guiGraphics);
            this.renderComposerPropsWidgets(guiGraphics, mx, my, delta);

            for (GuiEventListener childx : this.children()) {
               if (childx instanceof AbstractWidget w && this.contentBaseY.containsKey(w) && childx instanceof Renderable r) {
                  r.render(guiGraphics, mx, my, delta);
               }
            }

            this.renderComposerContextMenu(guiGraphics, mx, my);
            if (stylistAnim) {
               guiGraphics.pose().popMatrix();
               this.renderStylistOpenAnimationForeground(guiGraphics, this.stylistOpenAnimationProgress());
            }
         } else {
            this.renderCards(guiGraphics);
            if (this.page == WwSettingsScreen.Page.TEMPLATES) {
               this.renderTemplatesList(guiGraphics, mx, my);
               this.renderTemplatesContextMenu(guiGraphics, mx, my);
            }

            this.renderRowTextsWrapped(guiGraphics);

            for (GuiEventListener childxx : this.children()) {
               if (childxx instanceof AbstractWidget w && this.contentBaseY.containsKey(w) && childxx instanceof Renderable r) {
                  r.render(guiGraphics, mx, my, delta);
               }
            }

            this.renderJumpHighlight(guiGraphics);
         }
         guiGraphics.disableScissor();
      }

      for (WwSettingsScreen.Header header : this.headers) {
         int yy = header.y - this.contentScroll;
         if (yy >= this.contentTop && yy <= this.contentBottom) {
            Component text = header.targetPage() != null
               ? Component.literal(header.text).withStyle(ChatFormatting.UNDERLINE)
               : Component.literal(header.text);
            guiGraphics.drawString(this.font, text, this.panelLeft + 14, yy, header.color(), false);
            if (this.pageUsesCards(this.page)) {
               int sepY = yy + 11;
               if (sepY >= this.contentTop && sepY <= this.contentBottom) {
                  guiGraphics.fill(this.panelLeft + 16, sepY, this.panelRight - 16, sepY + 1, 822083583);
               }
            }
         }
      }

      if (this.statusMessage != null && System.currentTimeMillis() < this.statusMessageUntilMs) {
         guiGraphics.drawCenteredString(this.font, this.statusMessage, this.width / 2, this.height - 72, -1);
      }

      this.renderFocusOutlines(guiGraphics, mx, my);
      this.updatePointerCursor(mx, my);
      GlassyDropdown.renderGlobalMenu(guiGraphics, mx, my);
      if (animPosePushed) {
         guiGraphics.pose().popMatrix();
      }
      if (screenOpenPosePushed) {
         guiGraphics.pose().popMatrix();
      }

      guiGraphics.pose().popMatrix();
      this.renderTooltips(guiGraphics, mx, my, mouseX, mouseY);
   }

   private void renderDetachedStylistShell(GuiGraphics guiGraphics, int mx, int my, float delta) {
      int panelX0 = this.panelLeft - 6;
      int panelX1 = this.panelRight + 6;
      int y0 = this.panelTop - 6;
      int y1 = this.panelBottom;
      guiGraphics.fill(panelX0, y0, panelX1, y1, -1341124592);
      guiGraphics.renderOutline(panelX0, y0, panelX1 - panelX0, y1 - y0, 822083583);
      guiGraphics.fill(panelX0, y0, panelX1, y0 + 24, -2145378272);
      guiGraphics.drawCenteredString(this.font, Component.literal("Label Editor"), this.panelLeft + this.panelWidth / 2, this.panelTop + 2, -1381654);

      for (GuiEventListener child : this.children()) {
         if (!(child instanceof AbstractWidget w && this.contentBaseY.containsKey(w)) && child instanceof Renderable r) {
            r.render(guiGraphics, mx, my, delta);
         }
      }

      this.applyContentScroll();
      guiGraphics.enableScissor(this.scFloor(panelX0), this.scFloor(this.contentTop), this.scCeil(panelX1), this.scCeil(this.contentBottom));
      this.renderWaypointLabelStylistPanels(guiGraphics, mx, my);
      this.renderRowTextsWrapped(guiGraphics);
      for (GuiEventListener child : this.children()) {
         if (child instanceof AbstractWidget w && this.contentBaseY.containsKey(w) && child instanceof Renderable r) {
            r.render(guiGraphics, mx, my, delta);
         }
      }
      guiGraphics.disableScissor();
      this.renderComposerContextMenu(guiGraphics, mx, my);
   }

   public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
      if (event == null) {
         return false;
      } else {
         net.minecraft.client.input.MouseButtonEvent scaled = new net.minecraft.client.input.MouseButtonEvent(event.x() / this.screenScale, event.y() / this.screenScale, event.buttonInfo());
         if (this.embeddedPresetLibraryHit(scaled.x(), scaled.y())) {
            this.embeddedPresetMouseActive = true;
            return this.embeddedPresetLibrary.mouseClicked(scaled, doubleClick);
         }
         if (scaled.button() == 0
            && this.page == WwSettingsScreen.Page.WAYPOINTS_LABEL_STYLIST
            && this.composerPreviewColorPickerOpen
            && !this.composerPreviewColorHit(scaled.x(), scaled.y())) {
            this.composerClosePreviewColorPicker();
            return true;
         }
         if (scaled.button() == 0
            && !this.isSearchActive()
            && this.page == WwSettingsScreen.Page.WAYPOINTS_LABEL_STYLIST
            && this.composerUnfocusActiveFieldIfClickOutside(scaled.x(), scaled.y())) {
            return true;
         }
         if (scaled.button() == 0) {
            this.unfocusActiveInlineSliderIfClickOutside(scaled.x(), scaled.y());
         }
         // If preset rename is active and the click lands outside the rename EditBox, commit + exit rename mode.
         if (this.composerPresetRenameActive && this.composerPresetRenameBox != null) {
            EditBox box = this.composerPresetRenameBox;
            double mx = scaled.x();
            double my = scaled.y();
            boolean overBox = mx >= box.getX() && mx <= box.getX() + box.getWidth()
               && my >= box.getY() && my <= box.getY() + box.getHeight();
            if (!overBox) {
               this.composerExitPresetRename(true);
               // Fall through so the click still routes to whatever else got hit.
            }
         }
         if (this.editingKeyMapping != null) {
            this.completeKeybindCapture(InputConstants.Type.MOUSE.getOrCreate(scaled.button()));
            return true;
         } else if (GlassyDropdown.handleGlobalClick(scaled)) {
            return true;
         } else {
            if (this.page == WwSettingsScreen.Page.WAYPOINTS_LABEL_STYLIST && this.composerContextMenuActive()) {
               if (scaled.button() == 0) {
                  if (this.handleComposerContextMenuClick(scaled.x(), scaled.y())) {
                     return true;
                  }

                  boolean overBadge = this.composerZoomBadgeRect[2] > 0
                     && scaled.x() >= this.composerZoomBadgeRect[0]
                     && scaled.x() <= this.composerZoomBadgeRect[0] + this.composerZoomBadgeRect[2]
                     && scaled.y() >= this.composerZoomBadgeRect[1]
                     && scaled.y() <= this.composerZoomBadgeRect[1] + this.composerZoomBadgeRect[3];
                  this.closeComposerContextMenu();
                  if (overBadge) {
                     return true;
                  }
               } else {
                  this.closeComposerContextMenu();
               }
            }

            if (!this.isSearchActive() && this.page == WwSettingsScreen.Page.WAYPOINTS_LABEL_STYLIST && scaled.button() == 1) {
               WwConfig cfg = wWaypointsClient.getConfig();
               LabelComposition comp = cfg != null ? cfg.defaultLabelComposition : null;
               if (cfg != null && comp != null) {
                  if (this.composerIsOverLayerPanel(scaled.x(), scaled.y())) {
                     int idx = this.composerLayerIndexAt(scaled.y());
                     String k = this.composerLayerKindAtRow(comp, idx);
                     if (!k.isEmpty()) {
                        if (!this.composerSelectionContains(k)) {
                           this.composerSelectSingle(k);
                        }

                        this.openComposerContextMenu((int)scaled.x(), (int)scaled.y(), this.composerBuildLayerContextMenu(cfg, comp, k));
                        this.init();
                        return true;
                     }
                  }

                  if (this.composerCanvasContains(scaled.x(), scaled.y())) {
                     this.composerComputeElementRects(cfg, comp);
                     String hit = this.composerHitElement(scaled.x(), scaled.y(), comp);
                     if (!hit.isEmpty()) {
                        if (!this.composerSelectionContains(hit)) {
                           this.composerSelectSingle(hit);
                        }

                        this.openComposerContextMenu((int)scaled.x(), (int)scaled.y(), this.composerBuildLayerContextMenu(cfg, comp, hit));
                        this.init();
                        return true;
                     }

                     this.openComposerContextMenu((int)scaled.x(), (int)scaled.y(), this.composerBuildCanvasContextMenu(cfg, comp));
                     return true;
                  }
               }
            }

            if (!this.isSearchActive() && this.page == WwSettingsScreen.Page.WAYPOINTS_LABEL_STYLIST && scaled.button() == 2) {
               WwConfig cfg = wWaypointsClient.getConfig();
               if (cfg != null && cfg.defaultLabelComposition != null && this.composerCanvasInnerContains(scaled.x(), scaled.y())) {
                  this.closeComposerContextMenu();
                  this.composerPanActive = true;
                  this.composerPanStartMx = scaled.x();
                  this.composerPanStartMy = scaled.y();
                  this.composerPanStartX = this.composerCanvasPanX;
                  this.composerPanStartY = this.composerCanvasPanY;
                  return true;
               }
            }

            if (!this.isSearchActive()
               && this.page == WwSettingsScreen.Page.WAYPOINTS_LABEL_STYLIST
               && scaled.button() == 0
               && this.composerZoomBadgeRect[2] > 0
               && scaled.x() >= this.composerZoomBadgeRect[0]
               && scaled.x() <= this.composerZoomBadgeRect[0] + this.composerZoomBadgeRect[2]
               && scaled.y() >= this.composerZoomBadgeRect[1]
               && scaled.y() <= this.composerZoomBadgeRect[1] + this.composerZoomBadgeRect[3]) {
               if (doubleClick) {
                  this.composerResetCanvasView();
                  this.closeComposerContextMenu();
                  return true;
               } else if (this.composerContextMenuActive()) {
                  this.closeComposerContextMenu();
                  return true;
               } else {
                  List<WwSettingsScreen.ComposerContextAction> zoomActions = new ArrayList<>();
                  float[] presets = new float[]{0.25F, 0.5F, 0.75F, 1.0F, 1.5F, 2.0F, 3.0F, 4.0F};

                  for (float p : presets) {
                     String prefix = Math.abs(this.composerCanvasZoom - p) < 0.005F ? "• " : "   ";
                     zoomActions.add(
                        new WwSettingsScreen.ComposerContextAction(prefix + Math.round(p * 100.0F) + "%", false, true, () -> this.composerCanvasZoom = p)
                     );
                  }

                  this.openComposerContextMenu(this.composerZoomBadgeRect[0], this.composerZoomBadgeRect[1] + this.composerZoomBadgeRect[3] + 2, zoomActions);
                  return true;
               }
            } else {
               if (!this.isSearchActive()
                  && this.page == WwSettingsScreen.Page.WAYPOINTS_LABEL_STYLIST
                  && scaled.button() == 0
                  && this.composerIsOverLayerPanel(scaled.x(), scaled.y())) {
                  WwConfig cfg = wWaypointsClient.getConfig();
                  LabelComposition comp = cfg != null ? cfg.defaultLabelComposition : null;
                  if (cfg != null && comp != null) {
                     if (this.composerBlockRenderRowContains(comp, scaled.x(), scaled.y())) {
                        this.composerSetBlockRender(!this.composerCurrentBlockRender());
                        this.composerSelection.clear();
                        this.composerSelectedKind = "";
                        this.init();
                        return true;
                     }
                     int displayIdx = this.composerLayerIndexAt(scaled.y());
                     String k = this.composerLayerKindAtRow(comp, displayIdx);
                     if (!k.isEmpty()) {
                        int layerRowH = Math.max(26, this.composerRowH + 6);
                        int layerRowGap = 8;
                        int rowRight = this.composerLayersPanelX + this.composerLayersPanelW - 2;
                        int checkSize = 14;
                        int checkX = rowRight - checkSize - 8;
                        boolean inCheck = scaled.x() >= checkX - 4 && scaled.x() <= checkX + checkSize + 4;
                        if (inCheck) {
                           this.composerToggleVisibilityPreserveY(cfg, comp, k);
                           this.init();
                           return true;
                        }

                        if (isShiftDown()) {
                           this.composerSelectToggle(k);
                        } else {
                           this.composerSelectSingle(k);
                        }

                        this.composerLayerDragKind = k;
                        this.composerLayerDragStartY = scaled.y();
                        this.composerLayerDragCurY = scaled.y();
                        int rowTop = this.composerLayersPanelY + 30 + displayIdx * (layerRowH + layerRowGap);
                        this.composerLayerDragAnchorOffY = scaled.y() - rowTop;
                        this.composerLayerDragMoved = false;
                        this.composerLayerDragActive = false;
                        this.init();
                        return true;
                     }
                  }
               }

               if (!this.isSearchActive() && this.page == WwSettingsScreen.Page.WAYPOINTS_LABEL_STYLIST && scaled.button() == 0) {
                  WwConfig cfg = wWaypointsClient.getConfig();
                  boolean colorEditable = cfg != null && cfg.defaultLabelComposition != null && this.composerHasPreviewColorUsers(cfg.defaultLabelComposition);
                  if (this.stylistHitSv(scaled.x(), scaled.y())) {
                     GlassyDropdown.closeAnyMenu();
                     if (colorEditable) {
                        this.stylistHsvDragSv = true;
                        this.stylistUpdateSv(scaled.x(), scaled.y());
                     }

                     return true;
                  }

                  if (this.stylistHitHue(scaled.x(), scaled.y())) {
                     GlassyDropdown.closeAnyMenu();
                     if (colorEditable) {
                        this.stylistHsvDragHue = true;
                        this.stylistUpdateHue(scaled.y());
                     }

                     return true;
                  }
               }

               if (scaled.button() == 0) {
                  WwSettingsScreen.RowActionTarget rowActionTarget = this.findRowActionTargetAt((int)scaled.x(), (int)scaled.y());
                  if (rowActionTarget != null && rowActionTarget.action() != null) {
                     this.cancelKeybindCapture(false);
                     rowActionTarget.action().run();
                     return true;
                  }

                  WwSettingsScreen.SearchJumpTarget searchTarget = this.findSearchJumpTargetAt((int)scaled.x(), (int)scaled.y());
                  if (searchTarget != null) {
                     this.cancelKeybindCapture(false);
                     this.openSearchResult(new WwSettingsScreen.SearchEntry(searchTarget.page(), searchTarget.section(), searchTarget.label(), "", 0));
                     return true;
                  }

                  WwSettingsScreen.Header headerLink = this.findClickableHeaderAt((int)scaled.x(), (int)scaled.y());
                  if (headerLink != null && headerLink.targetPage() != null) {
                     this.cancelKeybindCapture(false);
                     this.clearSearchAndOpenPage(headerLink.targetPage());
                     return true;
                  }

                  for (int i = 0; i < this.sidebarRows.size(); i++) {
                     WwSettingsScreen.SidebarRow row = this.sidebarRows.get(i);
                     if (scaled.x() >= row.x
                        && scaled.x() <= row.x + row.w
                        && scaled.y() >= row.y
                        && scaled.y() <= row.y + row.h) {
                        GlassyDropdown.closeAnyMenu();
                        this.closeTemplatesContextMenu();
                        this.cancelKeybindCapture(false);
                        this.pillPressGroup = WwSettingsScreen.PillGroup.SIDEBAR;
                        this.pillPressHoverIdx = i;
                        return true;
                     }
                  }

                  for (int ix = 0; ix < this.tabStripRows.size(); ix++) {
                     WwSettingsScreen.TabStripRow tab = this.tabStripRows.get(ix);
                     if (scaled.x() >= tab.x
                        && scaled.x() <= tab.x + tab.w
                        && scaled.y() >= tab.y
                        && scaled.y() <= tab.y + tab.h) {
                        GlassyDropdown.closeAnyMenu();
                        this.closeTemplatesContextMenu();
                        this.cancelKeybindCapture(false);
                        this.pillPressGroup = WwSettingsScreen.PillGroup.PRIMARY_TAB;
                        this.pillPressHoverIdx = ix;
                        return true;
                     }
                  }

                  for (int ixx = 0; ixx < this.secondaryTabStripRows.size(); ixx++) {
                     WwSettingsScreen.TabStripRow tab = this.secondaryTabStripRows.get(ixx);
                     if (scaled.x() >= tab.x
                        && scaled.x() <= tab.x + tab.w
                        && scaled.y() >= tab.y
                        && scaled.y() <= tab.y + tab.h) {
                        GlassyDropdown.closeAnyMenu();
                        this.closeTemplatesContextMenu();
                        this.cancelKeybindCapture(false);
                        this.pillPressGroup = WwSettingsScreen.PillGroup.SECONDARY_TAB;
                        this.pillPressHoverIdx = ixx;
                        return true;
                     }
                  }
               }

               if (!this.isSearchActive() && this.page == WwSettingsScreen.Page.WAYPOINTS_LABEL_STYLIST && scaled.button() == 0) {
                  WwConfig cfgx = wWaypointsClient.getConfig();
                  if (cfgx != null && cfgx.defaultLabelComposition != null && this.composerCanvasContains(scaled.x(), scaled.y())) {
                     LabelComposition comp = cfgx.defaultLabelComposition;
                     this.composerComputeElementRects(cfgx, comp);
                     boolean shift = isShiftDown();
                     // If an element is under the cursor, favour the element drag over the height guide.
                     String prehit = this.composerHitElement(scaled.x(), scaled.y(), comp);
                     if (prehit.isEmpty() && this.composerHitLabelHeightGuide(cfgx, scaled.x(), scaled.y())) {
                        this.composerBeginUndoTransaction(cfgx);
                        this.composerLabelHeightDragActive = true;
                        this.composerLabelHeightDragStartY = scaled.y();
                        this.composerLabelHeightDragStartValue = cfgx.labelEyeOffset;
                        return true;
                     }
                     if (this.composerSelectionSize() >= 2 && this.composerHitGroupHandle(scaled.x(), scaled.y())) {
                        this.composerBeginUndoTransaction(cfgx);
                        this.composerBeginGroupResize(cfgx, comp, scaled.x(), scaled.y());
                        return true;
                     }

                     if (this.composerSelectionSize() == 1) {
                        String primary = this.composerSelectionPrimary();
                        Object primaryEl = this.composerElementForKind(comp, primary);
                        int handleIdx = this.composerHitSelectedHandleIndex(scaled.x(), scaled.y());
                        if (primaryEl != null && handleIdx >= 0) {
                           this.composerBeginUndoTransaction(cfgx);
                           this.composerResizeActive = true;
                           this.composerResizeHandleIdx = handleIdx;
                           this.composerResizeStartScale = this.composerElementScale(primaryEl);
                           this.composerResizeStartScaleY = this.composerElementScaleY(primaryEl);
                           int idx = this.composerKindIndex(primary);
                           double centerX = this.composerElScreenXF[idx] + this.composerElScreenWF[idx] / 2.0;
                           double centerY = this.composerElScreenYF[idx] + this.composerElScreenHF[idx] / 2.0;
                           double startR = Math.max(6.0, Math.hypot(scaled.x() - centerX, scaled.y() - centerY));
                           this.composerResizeStartDistance = startR;
                           this.composerResizeCenterX = centerX;
                           this.composerResizeCenterY = centerY;
                           this.composerResizeOutX = (scaled.x() - centerX) / startR;
                           this.composerResizeOutY = (scaled.y() - centerY) / startR;
                           this.composerResizeStartProj = startR;
                           this.composerResizeStartHalfW = this.composerElScreenWF[idx] * 0.5F;
                           this.composerResizeStartHalfH = this.composerElScreenHF[idx] * 0.5F;
                           float previewScale = Math.max(0.01F, this.composerPreviewScale(cfgx));
                           this.composerResizeStartCenterWorldX = (centerX - this.composerCanvasViewCenterX()) / previewScale;
                           this.composerResizeStartCenterWorldY = (centerY - this.composerCanvasViewCenterY(cfgx)) / previewScale;
                           Map<String, Float> startNatY = this.composerNaturalYWorld(cfgx, comp);
                           for (int i = 0; i < 4; i++) {
                              String kindK = this.composerKindForIndex(i);
                              Object elK = this.composerElementForKind(comp, kindK);
                              this.composerResizeStartScaleMulti[i] = elK != null ? this.composerElementScale(elK) : 1.0F;
                              this.composerResizeStartScaleMultiY[i] = elK != null ? this.composerElementScaleY(elK) : 1.0F;
                              this.composerResizeStartOffX[i] = elK != null ? this.composerOffsetX(elK) : 0.0F;
                              this.composerResizeStartOffY[i] = elK != null ? this.composerOffsetY(elK) : 0.0F;
                              Float natY = startNatY.get(kindK);
                              this.composerResizeStartWorldX[i] = comp.groupOffsetX + this.composerResizeStartOffX[i];
                              this.composerResizeStartWorldY[i] = (natY != null ? natY : 0.0F) + comp.groupOffsetY + this.composerResizeStartOffY[i];
                           }
                           return true;
                        }
                     }

                     String hit = this.composerHitElement(scaled.x(), scaled.y(), comp);
                     if (hit.isEmpty()) {
                        this.composerMarqueeActive = true;
                        this.composerMarqueeAdditive = shift;
                        this.composerMarqueeStartX = scaled.x();
                        this.composerMarqueeStartY = scaled.y();
                        this.composerMarqueeCurX = scaled.x();
                        this.composerMarqueeCurY = scaled.y();
                        this.composerMarqueeBaseline.clear();
                        if (shift) {
                           this.composerMarqueeBaseline.addAll(this.composerSelection);
                        }

                        if (!shift && !this.composerSelection.isEmpty()) {
                           this.composerSelectClear();
                           this.composerSelectionNeedsInitOnRelease = true;
                        }

                        return true;
                     }

                     boolean selectionChanged = false;
                     if (shift) {
                        this.composerSelectToggle(hit);
                        selectionChanged = true;
                     } else if (!this.composerSelectionContains(hit)) {
                        this.composerSelectSingle(hit);
                        selectionChanged = true;
                     }

                     if (this.composerSelectionContains(hit)) {
                        this.composerBeginUndoTransaction(cfgx);
                        this.composerBeginGroupDrag(comp, scaled.x(), scaled.y());
                     }

                     if (selectionChanged) {
                        this.composerSelectionNeedsInitOnRelease = true;
                     }

                     return true;
                  }
               }

               if (this.page == WwSettingsScreen.Page.TEMPLATES) {
                  if (this.templatesContextMenuOpen && scaled.button() == 0) {
                     if (this.handleTemplatesContextMenuClick(scaled.x(), scaled.y())) {
                        return true;
                     }

                     if (!this.isMouseOverTemplatesContextMenu(scaled.x(), scaled.y())) {
                        this.closeTemplatesContextMenu();
                     }
                  }

                  if (scaled.button() == 1 && this.isMouseOverTemplatesList(scaled.x(), scaled.y())) {
                     int idx = this.templatesIndexAt(scaled.x(), scaled.y());
                     if (idx >= 0) {
                        this.templatesSelectedIdx = idx;
                        this.init();
                        this.openTemplatesContextMenu((int)scaled.x(), (int)scaled.y());
                     }

                     return true;
                  }

                  if (scaled.button() == 0 && this.isMouseOverTemplatesList(scaled.x(), scaled.y())) {
                     this.closeTemplatesContextMenu();
                     int idx = this.templatesIndexAt(scaled.x(), scaled.y());
                     if (idx >= 0) {
                        this.templatesSelectedIdx = idx;
                        if (doubleClick) {
                           this.editSelectedTemplateGroup();
                           return true;
                        }

                        this.templatesDragActive = true;
                        this.templatesDragMoved = false;
                        this.templatesDragStartIdx = idx;
                        this.templatesDragLastIdx = idx;
                        this.templatesDragStartY = scaled.y();
                        this.init();
                        return true;
                     }

                     return true;
                  }
               }

               return this.runWithScrollableWidgetsDisabledIfOutside(scaled.y(), () -> super.mouseClicked(scaled, doubleClick));
            }
         }
      }
   }

   private boolean composerUnfocusActiveFieldIfClickOutside(double mouseX, double mouseY) {
      GuiEventListener focused = this.getFocused();
      if (!(focused instanceof AbstractWidget widget) || !widget.visible || !widget.active) {
         return false;
      }
      boolean textField = widget instanceof EditBox;
      boolean inlineSlider = widget instanceof WwSettingsScreen.PercentSlider
         || widget instanceof WwSettingsScreen.RangedFloatSlider
         || widget instanceof WwSettingsScreen.RangedIntSlider
         || widget instanceof GlassyRangeSlider;
      if (!textField && !inlineSlider) {
         return false;
      }
      boolean inside = mouseX >= widget.getX()
         && mouseX <= widget.getX() + widget.getWidth()
         && mouseY >= widget.getY()
         && mouseY <= widget.getY() + widget.getHeight();
      if (inside) {
         return false;
      }
      widget.setFocused(false);
      this.setFocused(null);
      return false;
   }

   private void unfocusActiveInlineSliderIfClickOutside(double mouseX, double mouseY) {
      GuiEventListener focused = this.getFocused();
      if (!(focused instanceof AbstractWidget widget) || !widget.visible || !widget.active) {
         return;
      }
      boolean inlineSlider = widget instanceof WwSettingsScreen.PercentSlider
         || widget instanceof WwSettingsScreen.RangedFloatSlider
         || widget instanceof WwSettingsScreen.RangedIntSlider
         || widget instanceof WwSettingsScreen.DefaultPercentSlider
         || widget instanceof WwSettingsScreen.DefaultRangedFloatSlider
         || widget instanceof GlassyRangeSlider;
      if (!inlineSlider) {
         return;
      }
      boolean inside = mouseX >= widget.getX()
         && mouseX <= widget.getX() + widget.getWidth()
         && mouseY >= widget.getY()
         && mouseY <= widget.getY() + widget.getHeight();
      if (!inside) {
         widget.setFocused(false);
         this.setFocused(null);
      }
   }

   public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
      if (event == null) {
         return false;
      } else {
         net.minecraft.client.input.MouseButtonEvent scaled = new net.minecraft.client.input.MouseButtonEvent(event.x() / this.screenScale, event.y() / this.screenScale, event.buttonInfo());
         if (this.embeddedPresetMouseActive && this.embeddedPresetLibrary != null) {
            boolean handled = this.embeddedPresetLibrary.mouseReleased(scaled);
            if (scaled.button() == 0) {
               this.embeddedPresetMouseActive = false;
            }
            return handled;
         }
         if (scaled.button() == 0 && this.pillPressGroup != WwSettingsScreen.PillGroup.NONE) {
            WwSettingsScreen.PillGroup group = this.pillPressGroup;
            int idx = this.pillPressHoverIdx;
            this.pillPressGroup = WwSettingsScreen.PillGroup.NONE;
            this.pillPressHoverIdx = -1;
            if (group == WwSettingsScreen.PillGroup.SIDEBAR && idx >= 0 && idx < this.sidebarRows.size()) {
               int hit = this.sidebarIndexAt(scaled.x(), scaled.y());
               if (hit >= 0) {
                  WwSettingsScreen.SidebarRow row = this.sidebarRows.get(hit);
                  if (this.isSearchActive()
                     || sidebarOf(this.page) != row.page
                     || (row.page == WwSettingsScreen.Page.WAYPOINTS_LABEL_STYLIST && this.forceComposerStylist)) {
                     if (row.page == WwSettingsScreen.Page.IMPORT) {
                        this.importSubTab = 0;
                     }

                     WwSettingsScreen.Page target = row.page;
                     if (target == WwSettingsScreen.Page.WAYPOINTS) {
                        target = WwSettingsScreen.Page.DEFAULTS;
                     } else if (target == WwSettingsScreen.Page.HOPLITE) {
                        target = WwSettingsScreen.Page.HOPLITE;
                     }

                     this.clearSearchAndOpenPage(target);
                  }
               }

               return true;
            } else if (group == WwSettingsScreen.PillGroup.PRIMARY_TAB && idx >= 0 && idx < this.tabStripRows.size()) {
               int hit = tabStripIndexAt(this.tabStripRows, scaled.x(), scaled.y());
               if (hit >= 0) {
                  WwSettingsScreen.TabStripRow tab = this.tabStripRows.get(hit);
                  if (tab.target == WwSettingsScreen.Page.IMPORT) {
                     boolean changed = this.importSubTab != tab.subTab || this.page != WwSettingsScreen.Page.IMPORT || this.isSearchActive();
                     this.importSubTab = tab.subTab;
                     if (changed) {
                        this.clearSearchAndOpenPage(WwSettingsScreen.Page.IMPORT);
                     }
                  } else if (this.isSearchActive() || this.page != tab.target) {
                     this.clearSearchAndOpenPage(tab.target);
                  }
               }

               return true;
            } else if (group == WwSettingsScreen.PillGroup.SECONDARY_TAB && idx >= 0 && idx < this.secondaryTabStripRows.size()) {
               int hit = tabStripIndexAt(this.secondaryTabStripRows, scaled.x(), scaled.y());
               if (hit >= 0) {
                  WwSettingsScreen.TabStripRow tab = this.secondaryTabStripRows.get(hit);
                  if (this.isSearchActive() || this.page != tab.target) {
                     this.clearSearchAndOpenPage(tab.target);
                  }
               }

               return true;
            } else {
               return true;
            }
         } else {
            if (!this.isSearchActive() && this.page == WwSettingsScreen.Page.WAYPOINTS_LABEL_STYLIST && (scaled.button() == 0 || scaled.button() == 2)) {
               if (scaled.button() == 2 && this.composerPanActive) {
                  this.composerPanActive = false;
                  return true;
               }
               if (scaled.button() != 0) {
                  return this.runWithScrollableWidgetsDisabledIfOutside(scaled.y(), () -> super.mouseReleased(scaled));
               }
               boolean wasComposerDrag = this.composerDragActive;
               boolean wasComposerResize = this.composerResizeActive;
               boolean wasHeightDrag = this.composerLabelHeightDragActive;
               this.composerDragActive = false;
               this.composerResizeActive = false;
               this.composerLabelHeightDragActive = false;
               this.composerResizeHandleIdx = -1;
               this.composerSnapGX = Float.NaN;
               this.composerSnapGY = Float.NaN;
               this.composerSnapLockAnchorX = 0;
               this.composerSnapLockAnchorY = 0;
               this.composerSnapLockTierX = 1;
               this.composerSnapLockTierY = 1;
               this.composerSnapLockTargetX = Float.NaN;
               this.composerSnapLockTargetY = Float.NaN;
               if (this.composerMarqueeActive) {
                  this.composerCommitMarquee();
                  this.composerMarqueeActive = false;
                  this.init();
               }

               if (this.composerLayerDragActive && this.composerLayerDragMoved) {
                  WwConfig cfgLd = wWaypointsClient.getConfig();
                  LabelComposition compLd = cfgLd != null ? cfgLd.defaultLabelComposition : null;
                  if (cfgLd != null && compLd != null) {
                     this.composerSave(cfgLd, compLd);
                  }
               }

               this.composerLayerDragActive = false;
               this.composerLayerDragKind = "";
               this.composerLayerDragMoved = false;
               if (wasComposerDrag || wasComposerResize || wasHeightDrag) {
                  WwConfig cfg = wWaypointsClient.getConfig();
                  LabelComposition comp = cfg != null ? cfg.defaultLabelComposition : null;
                  if (cfg != null && comp != null) {
                     this.composerEndUndoTransaction(cfg);
                     this.composerSave(cfg, comp);
                  }
               }
               if (this.composerSelectionNeedsInitOnRelease) {
                  this.composerSelectionNeedsInitOnRelease = false;
                  this.init();
                  return true;
               }
            }

            if (this.page == WwSettingsScreen.Page.TEMPLATES && scaled.button() == 0) {
               this.templatesDragActive = false;
               this.templatesDragMoved = false;
            }

            if (!this.isSearchActive() && this.page == WwSettingsScreen.Page.WAYPOINTS_LABEL_STYLIST && scaled.button() == 0) {
               this.stylistHsvDragSv = false;
               this.stylistHsvDragHue = false;
            }

            return this.runWithScrollableWidgetsDisabledIfOutside(scaled.y(), () -> super.mouseReleased(scaled));
         }
      }
   }

   public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dragX, double dragY) {
      if (event == null) {
         return false;
      } else {
         net.minecraft.client.input.MouseButtonEvent scaled = new net.minecraft.client.input.MouseButtonEvent(event.x() / this.screenScale, event.y() / this.screenScale, event.buttonInfo());
         if (this.embeddedPresetMouseActive && this.embeddedPresetLibrary != null) {
            return this.embeddedPresetLibrary.mouseDragged(scaled, dragX / this.screenScale, dragY / this.screenScale);
         }
         if (scaled.button() == 0 && this.pillPressGroup != WwSettingsScreen.PillGroup.NONE) {
            int hit = -1;
            if (this.pillPressGroup == WwSettingsScreen.PillGroup.SIDEBAR) {
               hit = this.sidebarIndexAt(scaled.x(), scaled.y());
            } else if (this.pillPressGroup == WwSettingsScreen.PillGroup.PRIMARY_TAB) {
               hit = tabStripIndexAt(this.tabStripRows, scaled.x(), scaled.y());
            } else if (this.pillPressGroup == WwSettingsScreen.PillGroup.SECONDARY_TAB) {
               hit = tabStripIndexAt(this.secondaryTabStripRows, scaled.x(), scaled.y());
            }

            if (hit >= 0) {
               this.pillPressHoverIdx = hit;
            }

            return true;
         } else {
            if (this.page == WwSettingsScreen.Page.TEMPLATES
               && scaled.button() == 0
               && this.templatesDragActive
               && this.templatesSelectedIdx >= 0
               && this.templatesSelectedIdx < this.templates.size()) {
               int idx = this.templatesIndexForDrag(scaled.y());
               if (idx >= 0) {
                  if (!this.templatesDragMoved && Math.abs(scaled.y() - this.templatesDragStartY) > 6.0) {
                     this.templatesDragMoved = true;
                  }

                  if (this.templatesDragMoved && idx != this.templatesDragLastIdx) {
                     this.moveSelectedTemplateToIndex(idx);
                     this.templatesDragLastIdx = idx;
                     return true;
                  }

                  this.maybeAutoScrollTemplatesForDrag(scaled.y());
               }
            }

            if (!this.isSearchActive() && this.page == WwSettingsScreen.Page.WAYPOINTS_LABEL_STYLIST && scaled.button() == 2 && this.composerPanActive) {
               this.composerCanvasPanX = this.composerPanStartX + (float)(scaled.x() - this.composerPanStartMx);
               this.composerCanvasPanY = this.composerPanStartY + (float)(scaled.y() - this.composerPanStartMy);
               return true;
            }

            if (!this.isSearchActive() && this.page == WwSettingsScreen.Page.WAYPOINTS_LABEL_STYLIST && scaled.button() == 0) {
               WwConfig cfg = wWaypointsClient.getConfig();
               if (cfg != null && cfg.defaultLabelComposition != null) {
                  if (this.composerLabelHeightDragActive) {
                     this.composerUpdateLabelHeightDrag(cfg, scaled.y());
                     return true;
                  }

                  if (this.composerMarqueeActive) {
                     this.composerMarqueeCurX = scaled.x();
                     this.composerMarqueeCurY = scaled.y();
                     return true;
                  }

                  if (!this.composerLayerDragKind.isEmpty() && this.composerIsOverLayerPanel(scaled.x(), scaled.y())) {
                     if (!this.composerLayerDragMoved && Math.abs(scaled.y() - this.composerLayerDragStartY) > 3.0) {
                        this.composerLayerDragMoved = true;
                        this.composerLayerDragActive = true;
                     }

                     this.composerLayerDragCurY = scaled.y();
                     if (this.composerLayerDragActive) {
                        int displayIdx = this.composerLayerIndexAt(scaled.y());
                        if (displayIdx >= 0) {
                           int dataIdx = this.composerDataIdxFromDisplay(cfg.defaultLabelComposition, displayIdx);
                           this.composerMoveLayerToIndexNoSave(cfg, this.composerLayerDragKind, dataIdx);
                        }

                        return true;
                     }
                  }

                  if (this.composerResizeActive) {
                     this.composerUpdateResize(cfg, cfg.defaultLabelComposition, scaled.x(), scaled.y());
                     return true;
                  }

                  if (this.composerDragActive) {
                     this.composerUpdateDrag(cfg, cfg.defaultLabelComposition, scaled.x(), scaled.y());
                     return true;
                  }
               }
            }

            if (!this.isSearchActive() && this.page == WwSettingsScreen.Page.WAYPOINTS_LABEL_STYLIST && scaled.button() == 0) {
               WwConfig cfg = wWaypointsClient.getConfig();
               boolean colorEditable = cfg != null && cfg.defaultLabelComposition != null && this.composerHasPreviewColorUsers(cfg.defaultLabelComposition);
               if (!colorEditable && (this.stylistHsvDragSv || this.stylistHsvDragHue)) {
                  this.stylistHsvDragSv = false;
                  this.stylistHsvDragHue = false;
                  return true;
               }

               if (this.stylistHsvDragSv) {
                  this.stylistUpdateSv(scaled.x(), scaled.y());
                  return true;
               }

               if (this.stylistHsvDragHue) {
                  this.stylistUpdateHue(scaled.y());
                  return true;
               }
            }

            return this.runWithScrollableWidgetsDisabledIfOutside(
               scaled.y(), () -> super.mouseDragged(scaled, dragX / this.screenScale, dragY / this.screenScale)
            );
         }
      }
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
      double mx = mouseX / this.screenScale;
      double my = mouseY / this.screenScale;
      if (GlassyDropdown.handleGlobalScroll(mx, my, deltaY)) {
         return true;
      } else if (this.embeddedPresetLibraryHit(mx, my)) {
         return this.embeddedPresetLibrary.mouseScrolled(mx, my, deltaX, deltaY);
      } else if (!this.isSearchActive()
         && this.page == WwSettingsScreen.Page.WAYPOINTS_LABEL_STYLIST
         && isCtrlDown()
         && this.composerCanvasInnerContains(mx, my)) {
         float factor = (float)Math.pow(1.06, deltaY);
         this.composerCanvasZoom = Mth.clamp(this.composerCanvasZoom * factor, 0.25F, 4.0F);
         return true;
      } else if (!this.isSearchActive() && this.page == WwSettingsScreen.Page.WAYPOINTS_LABEL_STYLIST && this.isMouseOverStylistLeftPanel(mx, my)) {
         int viewportH = this.stylistLeftScrollBottom - this.stylistLeftScrollTop;
         int contentH = Math.max(0, this.stylistLeftScrollContentBottom - this.stylistLeftScrollTop);
         double maxScroll = Math.max(0.0, (double)(contentH - viewportH));
         this.stylistLeftScroll = Mth.clamp(this.stylistLeftScroll - deltaY * 12.0, 0.0, maxScroll);
         this.updateStylistLeftScrollPositions();
         return true;
      } else if (!this.isSearchActive() && this.page == WwSettingsScreen.Page.WAYPOINTS_LABEL_STYLIST && this.isMouseOverComposerPropsPanel(mx, my)) {
         int viewportH = Math.max(1, this.composerPropsScrollBottom - this.composerPropsScrollTop);
         int contentH = Math.max(0, this.composerPropsScrollContentBottom - this.composerPropsScrollTop);
         double maxScroll = Math.max(0.0, (double)(contentH - viewportH));
         this.composerPropsScroll = Mth.clamp(this.composerPropsScroll - deltaY * 14.0, 0.0, maxScroll);
         this.updateComposerPropsScrollPositions();
         return true;
      } else {
         if (!this.isSearchActive() && this.page == WwSettingsScreen.Page.TEMPLATES) {
            boolean overTemplatesContent = mx >= this.panelLeft && mx <= this.panelRight && my >= this.contentTop && my <= this.contentBottom;
            if (overTemplatesContent) {
               this.closeTemplatesContextMenu();
               if (this.templates.size() > this.templatesVisibleRows) {
                  int maxRow = Math.max(0, this.templates.size() - this.templatesVisibleRows);
                  this.templatesScrollRow = Mth.clamp(this.templatesScrollRow - (int)Math.signum(deltaY), 0, maxRow);
               }

               return true;
            }
         }

         if (this.contentMaxScroll > 0) {
            int step = 12;
            this.contentScroll = Mth.clamp(this.contentScroll - (int)Math.round(deltaY * step), 0, this.contentMaxScroll);
            this.applyContentScroll();
            return true;
         } else {
            return super.mouseScrolled(mx, my, deltaX, deltaY);
         }
      }
   }

   public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
      if (this.showingEmbeddedPresetLibrary() && this.embeddedPresetLibrary != null && this.embeddedPresetLibrary.keyPressed(event)) {
         return true;
      }
      if (this.composerPresetRenameActive && event != null) {
         if (event.key() == 257 || event.key() == 335) { // Enter / Numpad Enter
            this.composerExitPresetRename(true);
            return true;
         } else if (event.key() == 256) { // Escape
            this.composerExitPresetRename(false);
            return true;
         }
      }
      if (this.editingKeyMapping != null) {
         if (event != null && event.key() == 256) {
            this.completeKeybindCapture(null);
            return true;
         } else {
            InputConstants.Key key = wWaypointsClient.resolveInputKey(event);
            if (key != null) {
               this.completeKeybindCapture(key);
               return true;
            } else {
               return true;
            }
         }
      } else if (event != null && event.key() == 256 && this.templatesContextMenuOpen) {
         this.closeTemplatesContextMenu();
         return true;
      } else if (event != null && event.key() == 256 && GlassyDropdown.isAnyMenuOpen()) {
         GlassyDropdown.closeAnyMenu();
         return true;
      } else if (!this.isSearchActive()
         && this.page == WwSettingsScreen.Page.WAYPOINTS_LABEL_STYLIST
         && event != null
         && (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER)
         && this.getFocused() instanceof EditBox box) {
         box.setFocused(false);
         this.setFocused(null);
         return true;
      } else if (this.isSearchActive() && event != null && event.key() == 257 && !this.cachedSearchResults.isEmpty()) {
         this.openSearchResult(this.cachedSearchResults.get(0).entry());
         return true;
      } else {
         if (!this.isSearchActive()
            && this.page == WwSettingsScreen.Page.WAYPOINTS_LABEL_STYLIST
            && event != null
            && !(this.getFocused() instanceof EditBox)
            && !(this.getFocused() instanceof AbstractSliderButton)
            && !(this.getFocused() instanceof GlassyRangeSlider)) {
            WwConfig cfg = wWaypointsClient.getConfig();
            LabelComposition comp = cfg != null ? cfg.defaultLabelComposition : null;
            if (cfg != null && comp != null) {
               if (isCtrlDown() && event.key() == 90) {
                  boolean changed = isShiftDown() ? this.composerRedo(cfg) : this.composerUndo(cfg);
                  if (changed) {
                     this.init();
                  }
                  return true;
               }

               if (event.key() == 256 && this.composerContextMenuActive()) {
                  this.closeComposerContextMenu();
                  return true;
               }

               if (event.key() == 256 && !this.composerSelection.isEmpty()) {
                  this.composerSelectClear();
                  this.init();
                  return true;
               }

               if ((event.key() == 261 || event.key() == 259) && !this.composerSelection.isEmpty()) {
                  for (String k : new ArrayList<>(this.composerSelection)) {
                     this.composerRemoveElement(cfg, k);
                  }

                  this.init();
                  return true;
               }

               if (event.key() == 258) {
                  List<String> kinds = this.composerKinds(comp);
                  if (!kinds.isEmpty()) {
                     String primary = this.composerSelectionPrimary();
                     int idx = primary.isEmpty() ? -1 : kinds.indexOf(primary);
                     int dir = isShiftDown() ? -1 : 1;
                     int next = idx < 0 ? 0 : (idx + dir + kinds.size()) % kinds.size();
                     this.composerSelectSingle(kinds.get(next));
                     this.init();
                     return true;
                  }
               }

               if (isCtrlDown() && event.key() == 65) {
                  List<String> kinds = this.composerKinds(comp);
                  this.composerSelection.clear();

                  for (String k : kinds) {
                     this.composerSelection.add(k);
                  }

                  this.composerSelectedKind = this.composerSelection.isEmpty() ? "" : this.composerSelection.iterator().next();
                  this.init();
                  return true;
               }

               if (!isCtrlDown() && event.key() == 82 && this.composerSelectionContains("shape") && comp.shape != null) {
                  this.composerMutatePreservingCenters(cfg, comp, () -> comp.shape.rotationDeg = ((comp.shape.rotationDeg + 90) % 360 + 360) % 360);
                  this.composerSave(cfg, comp);
                  this.init();
                  return true;
               }

               if (!isCtrlDown() || this.composerSelection.isEmpty() || event.key() != 265 && event.key() != 264) {
                  if (this.composerSelection.isEmpty() || event.key() != 91 && event.key() != 93) {
                     float worldStep = isShiftDown() ? 10.0F : 1.0F;
                     float dx = 0.0F;
                     float dy = 0.0F;
                     switch (event.key()) {
                        case 262:
                           dx = worldStep;
                           break;
                        case 263:
                           dx = -worldStep;
                           break;
                        case 264:
                           dy = worldStep;
                           break;
                        case 265:
                           dy = -worldStep;
                     }
                     if (cfg.labelStylistAlwaysCenterHorizontally) {
                        dx = 0.0F;
                     }

                     if (dx == 0.0F && dy == 0.0F) {
                        return super.keyPressed(event);
                     }

                     if (!this.composerSelection.isEmpty()) {
                        this.composerComputeElementRects(cfg, comp);
                        float[] startX = new float[4];
                        float[] startY = new float[4];

                        for (String kind : this.composerSelection) {
                           int i = this.composerKindIndex(kind);
                           Object selected = this.composerElementForKind(comp, kind);
                           if (i >= 0 && selected != null) {
                              startX[i] = this.composerOffsetX(selected);
                              startY[i] = this.composerOffsetY(selected);
                           }
                        }

                        float[] clamped = this.composerClampGroupDelta(cfg, comp, startX, startY, dx, dy);
                        float cdx = clamped[0];
                        float cdy = clamped[1];
                        if (cdx == 0.0F && cdy == 0.0F) {
                           return true;
                        }

                        for (String kindx : this.composerSelection) {
                           Object selected = this.composerElementForKind(comp, kindx);
                           if (selected != null) {
                              this.composerSetOffsets(selected, this.composerOffsetX(selected) + cdx, this.composerOffsetY(selected) + cdy);
                           }
                        }

                        if (cfg.labelStylistAlwaysCenterHorizontally) {
                           this.composerCenterElementKindsIndividuallyX(cfg, comp, this.composerSelection);
                        }
                        this.composerComputeElementRects(cfg, comp);
                        this.composerSave(cfg, comp);
                        return true;
                     }

                     comp.groupOffsetX += dx;
                     comp.groupOffsetY += dy;
                     if (cfg.labelStylistAlwaysCenterHorizontally) {
                        this.composerCenterAllElementKindsX(cfg, comp);
                     }
                     this.composerComputeElementRects(cfg, comp);
                     this.composerSave(cfg, comp);
                     return true;
                  }

                  int dir = event.key() == 91 ? -1 : 1;

                  for (String k : new ArrayList<>(this.composerSelection)) {
                     this.composerMoveLayer(cfg, k, dir);
                  }

                  this.init();
                  return true;
               }

               int dir = event.key() == 265 ? -1 : 1;

               for (String k : new ArrayList<>(this.composerSelection)) {
                  this.composerMoveLayer(cfg, k, dir);
               }

               this.init();
               return true;
            }
         }

         return super.keyPressed(event);
      }
   }

   @Override
   public boolean charTyped(net.minecraft.client.input.CharacterEvent event) {
      if (this.showingEmbeddedPresetLibrary() && this.embeddedPresetLibrary != null && this.embeddedPresetLibrary.charTyped(event)) {
         return true;
      }
      return super.charTyped(event);
   }

   public boolean keyReleased(net.minecraft.client.input.KeyEvent event) {
      if (this.editingKeyMapping != null) {
         InputConstants.Key key = wWaypointsClient.resolveInputKey(event);
         if (key != null) {
            this.completeKeybindCapture(key);
            return true;
         } else {
            return true;
         }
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
         if (!this.isSearchActive() && this.page == WwSettingsScreen.Page.WAYPOINTS_LABEL_STYLIST && !this.showingEmbeddedPresetLibrary()) {
            this.stylistMaybeSavePreviewColor(false);
         }
      }
   }

   @Override
   public void onFilesDrop(List<Path> paths) {
      if (this.showingEmbeddedPresetLibrary() && this.embeddedPresetLibrary != null) {
         this.embeddedPresetLibrary.onFilesDrop(paths);
      }
   }

   public void onClose() {
      this.closeScreen();
   }

   private void closeScreen() {
      this.resetPointerCursor();
      WwConfig cfg = wWaypointsClient.getConfig();
      if (this.page == WwSettingsScreen.Page.WAYPOINTS_LABEL_STYLIST
         && !this.showingEmbeddedPresetLibrary()
         && cfg != null
         && cfg.defaultLabelComposition != null
         && cfg.labelStylistCenterWhenDone) {
         if (this.composerCenterCompositionBounds(cfg, cfg.defaultLabelComposition, true, true)) {
            this.composerSave(cfg, cfg.defaultLabelComposition);
         }
      }
      if (this.detachedStylistActive()) {
         this.stylistMaybeSavePreviewColor(true);
         this.restoreDetachedStylistConfig();
         this.detachedStylistWaypoint = null;
      }
      if (this.minecraft != null) {
         this.minecraft.setScreen(this.parent);
         if (this.parent == null) {
            wWaypointsClient.scheduleWaylandCursorRegrab(this.minecraft);
         }
      }
   }

   private void toggleWindowedMode() {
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

   private void resetCurrentPageToDefaults() {
      if (this.minecraft != null) {
         String pageLabel = this.page != null ? this.page.label : "current page";
         ConfirmScreen confirm = new ConfirmScreen(confirmed -> {
            if (confirmed) {
               wWaypointsClient.resetConfigToDefaults();
            }
            WwSettingsScreen next = new WwSettingsScreen(this.parent);
            next.page = this.page;
            this.minecraft.setScreen(next);
         }, Component.literal("Reset " + pageLabel + " settings to default?"), Component.literal("This cannot be undone."));
         this.minecraft.setScreen(confirm);
      }
   }

   private static String normalizedSearchQuery(String query) {
      return query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
   }

   private static String normalizedSearchText(String value) {
      if (value == null) {
         return "";
      } else {
         String lower = value.toLowerCase(Locale.ROOT);
         StringBuilder sb = new StringBuilder(lower.length());
         boolean lastSpace = true;

         for (int i = 0; i < lower.length(); i++) {
            char c = lower.charAt(i);
            if (Character.isLetterOrDigit(c)) {
               sb.append(c);
               lastSpace = false;
            } else if (!lastSpace) {
               sb.append(' ');
               lastSpace = true;
            }
         }

         return sb.toString().trim();
      }
   }

   private boolean isSearchActive() {
      return !normalizedSearchQuery(this.settingsSearchQuery).isEmpty();
   }

   private static String normalizedSettingKey(WwSettingsScreen.Page page, String section, String label) {
      return normalizedSearchText((page != null ? page.label : "") + " " + (section != null ? section : "") + " " + (label != null ? label : ""));
   }

   private boolean matchesSearchRow(String label, String description) {
      if (!this.searchFilterMode || !this.isSearchActive()) {
         return true;
      } else if (!this.activeSearchResultKeys.isEmpty()) {
         return this.activeSearchResultKeys.contains(normalizedSettingKey(this.searchBuildPage, this.currentSectionHeader, label));
      } else {
         WwSettingsScreen.SearchEntry entry = new WwSettingsScreen.SearchEntry(this.searchBuildPage, this.currentSectionHeader, label, description, 0);
         String normalizedQuery = normalizedSearchText(this.settingsSearchQuery);
         return normalizedQuery.isEmpty() ? true : this.searchScore(entry, normalizedQuery, normalizedQuery.split("\\s+")) > Integer.MIN_VALUE;
      }
   }

   private int flushSearchHeaders(int y) {
      if (this.searchFilterMode && this.searchBuildPage != null) {
         this.searchBuildPageHeaderAdded = true;
         this.pendingSearchSectionHeader = null;
         return y;
      } else {
         return y;
      }
   }

   private String currentSearchMetaLine() {
      if (this.searchFilterMode && this.page != null) {
         String pageLabel = this.page.label;
         String section = this.currentSectionHeader;
         return section != null && !section.isBlank() && !section.equalsIgnoreCase(pageLabel) ? pageLabel + " / " + section : pageLabel;
      } else {
         return null;
      }
   }

   private int searchMetaLineHeight(String meta, int width) {
      if (meta != null && !meta.isBlank() && this.font != null) {
         int w = Math.max(1, width);
         int lineH = 9;
         int lineGap = 1;
         List<FormattedCharSequence> metaLines = this.font.split(Component.literal(meta), w);
         int metaCount = Math.max(1, metaLines.size());
         return metaCount * lineH + Math.max(0, metaCount - 1) * lineGap + 3;
      } else {
         return 0;
      }
   }

   private int searchTitleOffset(String meta, int width) {
      return 2 + this.searchMetaLineHeight(meta, width);
   }

   private int searchResultExtraGap() {
      return this.searchFilterMode ? 8 : 0;
   }

   private int resultCardX() {
      return this.panelLeft + 8;
   }

   private int resultCardW() {
      return Math.max(1, this.panelRight - this.panelLeft - 16);
   }

   private boolean matchesJumpHighlight(String label) {
      return this.jumpHighlightUntilMs > 0L && System.currentTimeMillis() <= this.jumpHighlightUntilMs
         ? this.page == this.jumpHighlightPage
            && normalizedSettingKey(this.page, this.currentSectionHeader, label)
               .equals(normalizedSettingKey(this.jumpHighlightPage, this.jumpHighlightSection, this.jumpHighlightLabel))
         : false;
   }

   private void onSearchQueryChanged(String query) {
      String next = query != null ? query : "";
      if (!next.equals(this.settingsSearchQuery)) {
         boolean wasActive = this.isSearchActive();
         boolean wasFocused = this.settingsSearchBox != null && this.settingsSearchBox.isFocused();
         this.settingsSearchQuery = next;
         boolean nowActive = this.isSearchActive();
         if (!wasActive && nowActive) {
            this.savedContentScrollBeforeSearch = this.contentScroll;
            this.contentScroll = 0;
         } else if (wasActive && nowActive) {
            this.contentScroll = 0;
         } else if (wasActive) {
            this.contentScroll = this.savedContentScrollBeforeSearch;
         }

         this.init();
         if (wasFocused && this.settingsSearchBox != null) {
            this.settingsSearchBox.setFocused(true);
            this.settingsSearchBox.setCursorPosition(this.settingsSearchBox.getValue().length());
            this.settingsSearchBox.setHighlightPos(this.settingsSearchBox.getCursorPosition());
         }
      }
   }

   private void recordSearchEntry(String label, String description) {
      if (this.searchIndexingMode && this.searchIndexPage != null) {
         String cleanLabel = label != null ? label.trim() : "";
         String cleanDescription = description != null ? description.trim() : "";
         if (!cleanLabel.isEmpty() || !cleanDescription.isEmpty()) {
            WwSettingsScreen.SearchAction action = this.searchIndexPage == WwSettingsScreen.Page.WAYPOINTS_LABEL_STYLIST
               ? WwSettingsScreen.SearchAction.OPEN_LABEL_STYLIST
               : WwSettingsScreen.SearchAction.JUMP;
            String keywords = action == WwSettingsScreen.SearchAction.OPEN_LABEL_STYLIST
               ? "label stylist labels composer composition style appearance text icon distance shape background outline shadow scale fade height preview preset"
               : "";
            keywords = (keywords + " " + this.inferredSearchKeywords(this.searchIndexPage, this.searchIndexSection, cleanLabel, cleanDescription)).trim();
            this.searchEntries
               .add(
                  new WwSettingsScreen.SearchEntry(
                     this.searchIndexPage, this.searchIndexSection, cleanLabel, cleanDescription, this.searchEntries.size(), action, keywords
                  )
               );
         }
      }
   }

   private void recordSyntheticSearchEntry(
      WwSettingsScreen.Page page, String section, String label, String description, String keywords, WwSettingsScreen.SearchAction action
   ) {
      if (page != null && label != null && !label.isBlank()) {
         this.searchEntries.add(new WwSettingsScreen.SearchEntry(page, section, label, description, this.searchEntries.size(), action, keywords));
      }
   }

   private void addSyntheticSearchEntries() {
      this.recordSyntheticSearchEntry(
         WwSettingsScreen.Page.WAYPOINTS_LABEL_STYLIST,
         "Waypoint Presets",
         "Open Waypoint Presets",
         "Opens preset management for label appearance presets, sharing, creating, editing, visibility, and reordering.",
         "label labels stylist composer composition global default style appearance preset editor menu text icon distance shape background outline shadow scale fade height preview color waypoint",
         WwSettingsScreen.SearchAction.OPEN_LABEL_STYLIST
      );
      this.recordSyntheticSearchEntry(
         WwSettingsScreen.Page.KEYBINDS,
         "Extras",
         "Toggle Sneak Options",
         "Opens advanced Toggle Sneak settings: Sneak cancel behavior, HUD indicator, and the Toggle Sneak keybind.",
         "toggle sneak options menu configure config improvements advanced keybind overrides cancel release crawling crawl indicator hotbar persistent hud",
         WwSettingsScreen.SearchAction.OPEN_TOGGLE_SNEAK_OPTIONS
      );
      this.recordSyntheticSearchEntry(
         WwSettingsScreen.Page.KEYBINDS,
         "Toggle Sneak Improvements",
         "Sneak Keybind Overrides",
         "Open Toggle Sneak options to make the normal Sneak key cancel Toggle Sneak when released.",
         "toggle sneak normal key shift cancel release keybind overrides tap disable",
         WwSettingsScreen.SearchAction.OPEN_TOGGLE_SNEAK_OPTIONS
      );
      this.recordSyntheticSearchEntry(
         WwSettingsScreen.Page.KEYBINDS,
         "Toggle Sneak Improvements",
         "Toggle Sneak Indicator",
         "Open Toggle Sneak options to control the persistent indicator above the hotbar.",
         "toggle sneak indicator hud hotbar crawl crawling always persistent enabled message",
         WwSettingsScreen.SearchAction.OPEN_TOGGLE_SNEAK_OPTIONS
      );
      this.recordSyntheticSearchEntry(
         WwSettingsScreen.Page.KEYBINDS,
         "Toggle Sneak Improvements",
         "Toggle Sneak Keybind",
         "Open Toggle Sneak options to rebind the key used to toggle sneak on or off.",
         "toggle sneak key keybind bind rebind controls shortcut",
         WwSettingsScreen.SearchAction.OPEN_TOGGLE_SNEAK_OPTIONS
      );
      this.recordSyntheticSearchEntry(
         WwSettingsScreen.Page.IMPORT,
         "Waypoints",
         "Save or Send Waypoints",
         "Open Import / Export to export waypoint data to a file or clipboard so you can back it up or send it to someone.",
         "save saved saving send share export backup copy copied clipboard file download transfer give upload waypoint waypoints data",
         WwSettingsScreen.SearchAction.OPEN_IMPORT_EXPORT
      );
      this.recordSyntheticSearchEntry(
         WwSettingsScreen.Page.IMPORT,
         "Waypoints",
         "Receive or Load Waypoints",
         "Open Import / Export to import waypoint data from a file, clipboard, another world, or Xaero's Minimap.",
         "receive received load loaded open import restore bring copy paste clipboard file upload transfer move migrate world xaero waypoint waypoints data",
         WwSettingsScreen.SearchAction.OPEN_IMPORT_EXPORT
      );
      this.recordSyntheticSearchEntry(
         WwSettingsScreen.Page.IMPORT,
         "Settings",
         "Save or Share Settings",
         "Open Import / Export to save settings, defaults, pinned icons, and Waypoint Presets to a .wsettings file.",
         "save saved saving send share export backup copy file download transfer settings defaults pinned icons presets config configuration",
         WwSettingsScreen.SearchAction.OPEN_IMPORT_EXPORT
      );
      this.recordSyntheticSearchEntry(
         WwSettingsScreen.Page.IMPORT,
         "Settings",
         "Load or Restore Settings",
         "Open Import / Export to load settings, defaults, pinned icons, and Waypoint Presets from a .wsettings file.",
         "load loaded receive import restore open backup file upload settings defaults pinned icons presets config configuration",
         WwSettingsScreen.SearchAction.OPEN_IMPORT_EXPORT
      );
   }

   private String inferredSearchKeywords(WwSettingsScreen.Page page, String section, String label, String description) {
      String text = normalizedSearchText(
         (page != null ? page.label : "") + " " + (section != null ? section : "") + " " + (label != null ? label : "") + " " + (description != null ? description : "")
      );
      StringBuilder keywords = new StringBuilder();
      if (text.contains("import") || text.contains("load") || text.contains("open")) {
         keywords.append(" receive restore bring paste upload migrate move transfer from file clipboard ");
      }
      if (text.contains("export") || text.contains("save") || text.contains("saves")) {
         keywords.append(" send share backup copy download transfer to file clipboard ");
      }
      if (text.contains("clipboard")) {
         keywords.append(" copy paste copied send share receive ");
      }
      if (text.contains("file") || text.contains("wwaypoint") || text.contains("wsettings")) {
         keywords.append(" disk folder browse pick save open load backup restore ");
      }
      if (text.contains("preset") || text.contains("template")) {
         keywords.append(" save saved reusable library manage collection ");
      }
      if (text.contains("keybind") || text.contains("key") || text.contains("shortcut")) {
         keywords.append(" bind rebind controls hotkey button keyboard mouse ");
      }
      if (text.contains("color") || text.contains("colour")) {
         keywords.append(" hue rgb hex picker swatch tint shade ");
      }
      if (text.contains("waypoint") || text.contains("world") || text.contains("xaero")) {
         keywords.append(" point marker location coordinate coords migrate transfer share send receive ");
      }
      return keywords.toString().trim();
   }

   private List<WwSettingsScreen.SearchEntry> buildSettingsSearchIndexSnapshot(int startY, int btnH, int rowGap) {
      WwSettingsScreen.Page previousPage = this.page;
      boolean previousIndexingMode = this.searchIndexingMode;
      WwSettingsScreen.Page previousIndexPage = this.searchIndexPage;
      String previousIndexSection = this.searchIndexSection;
      this.searchIndexingMode = true;

      for (WwSettingsScreen.SidebarEntry entry : sidebarEntries()) {
         this.page = entry.page;
         this.searchIndexPage = entry.page;
         this.searchIndexSection = entry.page.label;
         this.currentSectionHeader = entry.page.label;
         this.buildPageRows(startY, btnH, rowGap);
      }

      this.addSyntheticSearchEntries();
      List<WwSettingsScreen.SearchEntry> snapshot = List.copyOf(this.searchEntries);
      this.searchEntries.clear();
      this.searchIndexingMode = previousIndexingMode;
      this.searchIndexPage = previousIndexPage;
      this.searchIndexSection = previousIndexSection;
      this.page = previousPage;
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
      this.sidebarRows.clear();
      this.tabStripRows.clear();
      this.secondaryTabStripRows.clear();
      this.contentCards.clear();
      this.searchJumpTargets.clear();
      this.rowActionTargets.clear();
      this.stylistLeftScrollWidgets.clear();
      this.stylistLeftScrollBaseYByWidget.clear();
      this.stylistLeftScrollDesiredVisible.clear();
      this.stylistLeftScrollDesiredActive.clear();
      return snapshot;
   }

   private int searchScore(WwSettingsScreen.SearchEntry entry, String normalizedQuery, String[] tokens) {
      if (entry == null) {
         return Integer.MIN_VALUE;
      } else {
         String label = normalizedSearchText(entry.label());
         String description = normalizedSearchText(entry.description());
         String section = normalizedSearchText(entry.section());
         String pageName = entry.page() != null ? normalizedSearchText(entry.page().label) : "";
         String keywords = normalizedSearchText(entry.keywords());
         String whole = (label + " " + section + " " + pageName + " " + description + " " + keywords).trim();
         if (whole.isEmpty()) {
            return Integer.MIN_VALUE;
         } else {
            int score = entry.action() != WwSettingsScreen.SearchAction.JUMP ? 140 : 0;
            if (!normalizedQuery.isEmpty()) {
               if (label.equals(normalizedQuery)) {
                  score += 1200;
               } else if (label.startsWith(normalizedQuery)) {
                  score += 800;
               } else if (label.contains(normalizedQuery)) {
                  score += 600;
               } else if (section.equals(normalizedQuery) || pageName.equals(normalizedQuery)) {
                  score += 460;
               } else if (keywords.contains(normalizedQuery)) {
                  score += 340;
               } else if (whole.contains(normalizedQuery)) {
                  score += 250;
               }
            }

            int matchedTokens = 0;

            for (String token : tokens) {
               if (token != null && !token.isBlank()) {
                  boolean matched = false;
                  if (label.equals(token)) {
                     score += 420;
                     matched = true;
                  } else if (label.startsWith(token)) {
                     score += 260;
                     matched = true;
                  } else if (label.contains(token)) {
                     score += 180;
                     matched = true;
                  }

                  if (section.contains(token)) {
                     score += 90;
                     matched = true;
                  }

                  if (pageName.contains(token)) {
                     score += 90;
                     matched = true;
                  }

                  if (description.contains(token)) {
                     score += 70;
                     matched = true;
                  }

                  if (keywords.contains(token)) {
                     score += 110;
                     matched = true;
                  }

                  if (!matched) {
                     return Integer.MIN_VALUE;
                  }

                  matchedTokens++;
               }
            }

            return matchedTokens == 0 && !normalizedQuery.isEmpty() ? Integer.MIN_VALUE : score - entry.ordinal();
         }
      }
   }

   private List<WwSettingsScreen.SearchResult> currentSearchResults() {
      String normalizedQuery = normalizedSearchText(this.settingsSearchQuery);
      if (normalizedQuery.isEmpty()) {
         this.cachedSearchResults = List.of();
         return this.cachedSearchResults;
      } else {
         String[] tokens = normalizedQuery.split("\\s+");
         List<WwSettingsScreen.SearchResult> results = new ArrayList<>();

         for (WwSettingsScreen.SearchEntry entry : this.searchEntries) {
            int score = this.searchScore(entry, normalizedQuery, tokens);
            if (score > Integer.MIN_VALUE) {
               results.add(new WwSettingsScreen.SearchResult(entry, score));
            }
         }

         results.sort(
            Comparator.comparingInt(WwSettingsScreen.SearchResult::score)
               .reversed()
               .thenComparing(r -> r.entry().label(), String.CASE_INSENSITIVE_ORDER)
               .thenComparingInt(r -> r.entry().ordinal())
         );
         this.cachedSearchResults = List.copyOf(results);
         return this.cachedSearchResults;
      }
   }

   private void openSearchResult(WwSettingsScreen.SearchEntry entry) {
      if (entry != null && entry.page() != null) {
         if (entry.action() == WwSettingsScreen.SearchAction.OPEN_LABEL_STYLIST) {
            this.clearSearchAndOpenPage(WwSettingsScreen.Page.WAYPOINTS_LABEL_STYLIST);
         } else if (entry.action() == WwSettingsScreen.SearchAction.OPEN_TOGGLE_SNEAK_OPTIONS) {
            this.openToggleSneakOptionsFromSearch();
         } else if (entry.action() == WwSettingsScreen.SearchAction.OPEN_IMPORT_EXPORT) {
            this.clearSearchAndOpenPage(WwSettingsScreen.Page.IMPORT);
         } else {
            this.page = entry.page();
            this.jumpHighlightPage = entry.page();
            this.jumpHighlightSection = entry.section();
            this.jumpHighlightLabel = entry.label();
            this.jumpHighlightUntilMs = System.currentTimeMillis() + 1000L;
            this.settingsSearchQuery = "";
            this.contentScroll = 0;
            this.init();
         }
      }
   }

   private void clearSearchState() {
      this.settingsSearchQuery = "";
      this.searchJumpTargets.clear();
      this.activeSearchResultKeys.clear();
      this.cachedSearchResults = List.of();
   }

   private void openToggleSneakOptionsFromSearch() {
      this.clearSearchState();
      this.contentScroll = 0;
      this.page = WwSettingsScreen.Page.HOPLITE_EXTRAS;
      if (this.minecraft != null) {
         this.minecraft.setScreen(new ToggleSneakConfigScreen(this));
      }
   }

   private void clearSearchAndOpenPage(WwSettingsScreen.Page targetPage) {
      if (targetPage != null) {
         this.clearSearchState();
         this.contentScroll = 0;
         if (targetPage == WwSettingsScreen.Page.WAYPOINTS_LABEL_STYLIST) {
            this.forceComposerStylist = false;
         }
         this.page = targetPage;
         String primarySig = stripSignature(this.tabStripRows);
         String secondarySig = stripSignature(this.secondaryTabStripRows);
         this.init();
         if (!primarySig.equals(stripSignature(this.tabStripRows))) {
            this.primaryTabIndicator.reset();
         }

         if (!secondarySig.equals(stripSignature(this.secondaryTabStripRows))) {
            this.secondaryTabIndicator.reset();
         }
      }
   }

   private WwSettingsScreen.SearchJumpTarget findSearchJumpTargetAt(int mouseX, int mouseY) {
      for (WwSettingsScreen.SearchJumpTarget target : this.searchJumpTargets) {
         int yy = target.y() - this.contentScroll;
         if (yy + target.h() >= this.contentTop
            && yy <= this.contentBottom
            && mouseX >= target.x()
            && mouseX <= target.x() + target.w()
            && mouseY >= yy
            && mouseY <= yy + target.h()) {
            return target;
         }
      }

      return null;
   }

   private WwSettingsScreen.SearchJumpTarget findSearchJumpTargetForRow(WwSettingsScreen.RowText row) {
      if (row == null) {
         return null;
      } else {
         for (WwSettingsScreen.SearchJumpTarget target : this.searchJumpTargets) {
            if (target.page() == this.page
               && target.x() == row.x
               && target.label().equals(row.label)
               && target.y() >= row.y
               && target.y() <= row.y + Math.max(1, row.boxHeight)) {
               return target;
            }
         }

         return null;
      }
   }

   private void renderJumpHighlight(GuiGraphics guiGraphics) {
      if (this.jumpHighlightUntilMs > 0L && this.jumpHighlightBaseX >= 0 && this.jumpHighlightBaseY >= 0) {
         long remaining = this.jumpHighlightUntilMs - System.currentTimeMillis();
         if (remaining <= 0L) {
            this.jumpHighlightUntilMs = 0L;
            this.jumpHighlightBaseX = -1;
            this.jumpHighlightBaseY = -1;
         } else {
            int y = this.jumpHighlightBaseY - this.contentScroll;
            if (y + this.jumpHighlightH >= this.contentTop && y <= this.contentBottom) {
               float t = Mth.clamp((float)remaining / 1000.0F, 0.0F, 1.0F);
               int alpha = Mth.clamp(Math.round(255.0F * t), 0, 255);
               renderThickOutline(guiGraphics, this.jumpHighlightBaseX, y, this.jumpHighlightW, this.jumpHighlightH, alpha << 24 | 16777215, 2);
            }
         }
      }
   }

   private void renderSearchBoxChrome(GuiGraphics guiGraphics) {
      if (this.settingsSearchBox != null) {
         if (this.settingsSearchBox instanceof WwSettingsScreen.OffsetEditBox box && box.glassyChrome) {
            return;
         }
         int x = this.settingsSearchBox.getX() - 4;
         int y = this.settingsSearchBox.getY() - 2;
         int w = this.settingsSearchBox.getWidth() + 8;
         int h = this.settingsSearchBox.getHeight() + 4;
         boolean active = this.settingsSearchBox.isFocused() || this.isSearchActive();
         guiGraphics.fill(x, y, x + w, y + h, active ? 0x70101010 : 0x58101010);
         guiGraphics.renderOutline(x, y, w, h, active ? -11756801 : 822083583);
      }
   }

   private void scheduleDeferredRefresh() {
      this.deferredRefreshAtMs = System.currentTimeMillis() + 140L;
   }

   private void beginKeybindCapture(KeyMapping mapping) {
      if (mapping != null) {
         KeyMapping previous = this.editingKeyMapping;
         this.setFocused(null);
         if (this.settingsSearchBox != null) {
            this.settingsSearchBox.setFocused(false);
         }

         this.editingKeyMapping = mapping;
         this.editingKeybindPage = this.page;
         this.updateKeybindButton(previous);
         this.updateKeybindButton(mapping);
      }
   }

   private void cancelKeybindCapture(boolean refreshButton) {
      KeyMapping previous = this.editingKeyMapping;
      this.editingKeyMapping = null;
      this.editingKeybindPage = null;
      if (refreshButton) {
         this.updateKeybindButton(previous);
      }
   }

   private void completeKeybindCapture(InputConstants.Key key) {
      KeyMapping mapping = this.editingKeyMapping;
      if (mapping != null) {
         wWaypointsClient.rebindKeyMapping(mapping, key);
         this.cancelKeybindCapture(true);
      }
   }

   private void updateKeybindButton(KeyMapping mapping) {
      if (mapping != null) {
         GlassyButton button = this.keybindButtons.get(mapping);
         if (button != null) {
            button.setMessage(this.keybindButtonLabel(mapping));
         }
      }
   }

   private Component keybindButtonLabel(KeyMapping mapping) {
      return (Component)(mapping != null && mapping == this.editingKeyMapping
         ? Component.literal("> Press key <")
         : wWaypointsClient.getKeybindDisplayLabel(mapping));
   }

   private WwSettingsScreen.Header findClickableHeaderAt(int mouseX, int mouseY) {
      for (WwSettingsScreen.Header header : this.headers) {
         if (header.targetPage() != null) {
            int yy = header.y - this.contentScroll;
            if (yy >= this.contentTop && yy <= this.contentBottom) {
               int x = this.panelLeft + 14;
               int w = this.font.width(header.text());
               int h = 9;
               if (mouseX >= x && mouseX <= x + w && mouseY >= yy && mouseY <= yy + h) {
                  return header;
               }
            }
         }
      }

      return null;
   }

   private WwSettingsScreen.RowActionTarget findRowActionTargetAt(int mouseX, int mouseY) {
      for (WwSettingsScreen.RowActionTarget target : this.rowActionTargets) {
         int yy = target.y() - this.contentScroll;
         if (yy + target.h() >= this.contentTop
            && yy <= this.contentBottom
            && mouseX >= target.x()
            && mouseX <= target.x() + target.w()
            && mouseY >= yy
            && mouseY <= yy + target.h()) {
            return target;
         }
      }

      return null;
   }

   private void updatePointerCursor(int mouseX, int mouseY) {
      if (this.minecraft != null && this.minecraft.getWindow() != null) {
         long windowHandle = this.minecraft.getWindow().handle();
         boolean useHand = this.findClickableHeaderAt(mouseX, mouseY) != null
            || this.findSearchJumpTargetAt(mouseX, mouseY) != null
            || this.findRowActionTargetAt(mouseX, mouseY) != null;
         if (useHand) {
            if (handCursorHandle == 0L) {
               handCursorHandle = GLFW.glfwCreateStandardCursor(221188);
            }

            if (handCursorHandle != 0L) {
               GLFW.glfwSetCursor(windowHandle, handCursorHandle);
            }
         } else {
            this.resetPointerCursor();
         }
      }
   }

   private void resetPointerCursor() {
      if (this.minecraft != null && this.minecraft.getWindow() != null) {
         long windowHandle = this.minecraft.getWindow().handle();
         if (arrowCursorHandle == 0L) {
            arrowCursorHandle = GLFW.glfwCreateStandardCursor(221185);
         }

         GLFW.glfwSetCursor(windowHandle, arrowCursorHandle);
      }
   }

   private void buildPageContent(int startY, int btnH, int rowGap) {
      if (!this.searchIndexingMode && this.isSearchActive()) {
         this.buildSearchResultsPage(startY, btnH, rowGap);
      } else {
         if (this.pageUsesCards(this.page)) {
            startY += 6;
         }
         this.buildPageRows(startY, btnH, rowGap);
      }
   }

   private boolean showingEmbeddedPresetLibrary() {
      return !this.searchIndexingMode
         && !this.isSearchActive()
         && !this.detachedStylistActive()
         && !this.specialStylistActive()
         && this.page == WwSettingsScreen.Page.WAYPOINTS_LABEL_STYLIST
         && !this.forceComposerStylist;
   }

   private boolean stylistOpenAnimationActive() {
      return WwAnimations.enabled() && this.stylistOpenAnimStartMs > 0L && System.currentTimeMillis() - this.stylistOpenAnimStartMs < STYLIST_OPEN_ANIM_DURATION_MS;
   }

   private float stylistOpenAnimationProgress() {
      if (this.stylistOpenAnimStartMs <= 0L) {
         return 1.0F;
      }
      float t = Mth.clamp((System.currentTimeMillis() - this.stylistOpenAnimStartMs) / (float)STYLIST_OPEN_ANIM_DURATION_MS, 0.0F, 1.0F);
      return 1.0F - (float)Math.pow(1.0F - t, 3.0F);
   }

   private void pushStylistOpenAnimationPose(GuiGraphics g, float t) {
      float settle = Mth.clamp(t, 0.0F, 1.0F);
      float overshoot = (float)Math.sin(settle * Math.PI) * 0.018F;
      float scale = 0.935F + 0.065F * settle + overshoot;
      float cx = this.panelLeft + this.panelWidth / 2.0F;
      float cy = (this.contentTop + this.contentBottom) / 2.0F;
      g.pose().pushMatrix();
      g.pose().translate(cx, cy);
      g.pose().scale(scale, scale);
      g.pose().translate(-cx, -cy);
   }

   private void renderStylistOpenAnimationBackdrop(GuiGraphics g, float t) {
      int x0 = this.panelLeft;
      int y0 = this.contentTop;
      int x1 = this.panelRight;
      int y1 = this.contentBottom;
      int cx = (x0 + x1) / 2;
      int cy = (y0 + y1) / 2;
      float frameT = 1.0F - (float)Math.pow(1.0F - Math.min(1.0F, t * 1.15F), 3.0F);
      int halfW = Math.round((x1 - x0) * (0.30F + 0.22F * frameT));
      int halfH = Math.round((y1 - y0) * (0.26F + 0.26F * frameT));
      int fx0 = Math.max(x0 + 10, cx - halfW);
      int fx1 = Math.min(x1 - 10, cx + halfW);
      int fy0 = Math.max(y0 + 10, cy - halfH);
      int fy1 = Math.min(y1 - 10, cy + halfH);
      int pulse = Math.round((1.0F - t) * 78.0F);
      int border = (Math.max(24, pulse) << 24) | 0x4CAEFF;
      g.renderOutline(fx0, fy0, Math.max(1, fx1 - fx0), Math.max(1, fy1 - fy0), border);
      if (pulse > 20) {
         g.renderOutline(fx0 - 2, fy0 - 2, Math.max(1, fx1 - fx0 + 4), Math.max(1, fy1 - fy0 + 4), (Math.min(52, pulse) << 24) | 0x4CAEFF);
      }
   }

   private void renderStylistOpenAnimationForeground(GuiGraphics g, float t) {
      int x0 = this.panelLeft;
      int y0 = this.contentTop;
      int x1 = this.panelRight;
      int y1 = this.contentBottom;
      int flashAlpha = Math.round((1.0F - t) * 54.0F);
      if (flashAlpha > 0) {
         int inset = Math.round(5.0F + 8.0F * t);
         int w = Math.max(1, x1 - x0 - inset * 2);
         int h = Math.max(1, y1 - y0 - inset * 2);
         g.renderOutline(x0 + inset, y0 + inset, w, h, (flashAlpha << 24) | 0x9DCCFF);
         int innerAlpha = Math.max(0, flashAlpha - 28);
         if (innerAlpha > 0) {
            g.renderOutline(x0 + inset + 4, y0 + inset + 4, Math.max(1, w - 8), Math.max(1, h - 8), (innerAlpha << 24) | 0x4CAEFF);
         }
      }
   }

   private boolean embeddedPresetLibraryHit(double x, double y) {
      if (!this.showingEmbeddedPresetLibrary() || this.embeddedPresetLibrary == null) {
         return false;
      }
      if (this.embeddedPresetLibrary.hasOpenModal()) {
         return x >= this.frameLeft && x <= this.frameRight && y >= this.frameTop && y <= this.frameBottom;
      }
      return x >= this.panelLeft && x <= this.panelRight && y >= this.contentTop && y <= this.contentBottom;
   }

   private void buildEmbeddedPresetLibraryPage(int startY, int btnH, int rowGap) {
      int x = this.panelLeft + 8;
      int y = startY;
      int w = Math.max(320, this.panelWidth - 16);
      int h = Math.max(260, this.contentBottom - y);
      this.embeddedPresetLibrary = new PresetLibraryScreen(this, true);
      this.embeddedPresetLibrary.initEmbedded(x, y, w, h, this.frameLeft, this.frameTop, Math.max(1, this.frameRight - this.frameLeft), Math.max(1, this.frameBottom - this.frameTop));
   }

   private void buildPageRows(int startY, int btnH, int rowGap) {
      this.currentSectionHeader = this.page != null ? this.page.label : null;
      switch (this.page) {
         case GENERAL:
            int y = this.addHeader(startY, "General");
            WwConfig cfg = wWaypointsClient.getConfig();
            y += 6;
            String zoomLabel = Component.translatable("wwaypoints.setting.zoom_with_fov").getString();
            String zoomDesc = Component.translatable("wwaypoints.setting.zoom_with_fov.tip").getString();
            y = this.addToggleRow(y, btnH, rowGap, zoomLabel, zoomDesc, () -> cfg.ignoreFov, v -> {
               cfg.ignoreFov = v;
               if (cfg.ignoreFov) {
                  Minecraft mc = Minecraft.getInstance();
                  if (mc != null && mc.options != null) {
                     cfg.ignoreFovBaselineDeg = ((Integer)mc.options.fov().get()).intValue();
                  }
               }

               wWaypointsClient.saveConfig();
            }, true);
            y = this.addToggleRowWithButton(
               y, btnH, rowGap, "Death waypoints", "Create a temporary waypoint at your death location.", () -> cfg.deathWaypoints, v -> {
                  boolean prev = cfg.deathWaypoints;
                  cfg.deathWaypoints = v;
                  wWaypointsClient.saveConfig();
                  if (prev != v) {
                     wWaypointsClient.syncDeathWaypointsHiddenStateAfterToggle(v);
                  }
               }, true, "Configure", () -> {
                  if (this.minecraft != null) {
                     this.minecraft.setScreen(WwSettingsScreen.specialLabelStylist(this, HopliteAppearanceScreen.Kind.DEATH));
                  }
               }
            );
            y += 6;
            GlassyDropdown<WwConfig.WaypointMenuSortOrder> sortOrder = new GlassyDropdown<>(
               0,
               0,
               10,
               btnH,
               List.of(WwConfig.WaypointMenuSortOrder.PROXIMITY, WwConfig.WaypointMenuSortOrder.ALPHABETICAL, WwConfig.WaypointMenuSortOrder.CUSTOM),
               cfg.waypointMenuSortOrder != null ? cfg.waypointMenuSortOrder : WwConfig.WaypointMenuSortOrder.PROXIMITY,
               v -> {
                  return switch (v) {
                     case PROXIMITY -> "Proximity";
                     case ALPHABETICAL -> "Alphabetical";
                     case CUSTOM -> "Custom";
                  };
               },
               v -> {
                  cfg.waypointMenuSortOrder = v;
                  wWaypointsClient.saveConfig();
               }
            );
            y = this.addSettingRow(y, btnH, rowGap, "Sort order", "Applies on new waypoints and when opening the Waypoints menu.", sortOrder);
            y += 10;
            y = this.addHeader(y, "UI");
            y = this.addToggleRow(
               y,
               btnH,
               rowGap,
               "Ignore Minecraft GUI scale",
               "When ON, waypoint-related menus use the configured UI scale instead.",
               () -> cfg.ignoreMinecraftGuiScale,
               v -> {
                  cfg.ignoreMinecraftGuiScale = v;
                  wWaypointsClient.saveConfig();
                  this.scheduleDeferredRefresh();
               },
               true
            );
            AbstractSliderButton menuScaleSlider = new WwSettingsScreen.RangedFloatSlider(0, 0, 10, btnH, () -> cfg.waypointMenuGuiScale, v -> {
               cfg.waypointMenuGuiScale = v;
               wWaypointsClient.saveConfig();
            }, 1.0F, 5.0F, 1.0F, v -> Component.literal(String.format(Locale.ROOT, "%d", Math.round(v))), 2.0F);
            menuScaleSlider.active = cfg.ignoreMinecraftGuiScale;
            y = this.addSettingRow(
               y,
               btnH,
               rowGap,
               "Scale",
               cfg.ignoreMinecraftGuiScale ? "Only used when Ignore Minecraft GUI scale is ON." : "Disabled: enable Ignore Minecraft GUI scale.",
               menuScaleSlider
            );
            y += 6;
            AbstractSliderButton darkness = new WwSettingsScreen.PercentSlider(0, 0, 10, btnH, () -> cfg.menuBackgroundDarknessPercent, v -> {
               cfg.menuBackgroundDarknessPercent = Math.max(0, Math.min(100, v));
               wWaypointsClient.saveConfig();
            }, v -> Component.literal(v + "%"), 50);
            y = this.addSettingRow(y, btnH, rowGap, "Menu background darkness", "How dark the backdrop around menus is.", darkness);
            GlassyDropdown<WwConfig.UiAnimationMode> animations = new GlassyDropdown<>(
               0,
               0,
               10,
               btnH,
               List.of(WwConfig.UiAnimationMode.ALL, WwConfig.UiAnimationMode.REDUCED, WwConfig.UiAnimationMode.NONE),
               cfg.uiAnimationMode != null ? cfg.uiAnimationMode : WwConfig.UiAnimationMode.ALL,
               v -> switch (v) {
                  case ALL -> "All";
                  case REDUCED -> "Reduced";
                  case NONE -> "None";
               },
               v -> {
                  cfg.uiAnimationMode = v != null ? v : WwConfig.UiAnimationMode.ALL;
                  wWaypointsClient.saveConfig();
                  this.sidebarIndicator.reset();
                  this.primaryTabIndicator.reset();
                  this.secondaryTabIndicator.reset();
               }
            );
            y = this.addSettingRow(y, btnH, rowGap, "Animations", "All enables full UI motion. Reduced stays non-disruptive and avoids motion that slows you down. None snaps UI changes.", animations);
            y += 10;
            if (cfg.defaultsMode != WwConfig.DefaultsMode.UNIFIED) {
               cfg.defaultsMode = WwConfig.DefaultsMode.UNIFIED;
               copyDefaultsInto(cfg.singleWaypointDefaults, cfg.clumpDefaults);
               copyDefaultsInto(cfg.singleWaypointDefaults, cfg.groupDefaults);
               wWaypointsClient.saveConfig();
            }
            y = this.buildDefaultsCompactSection(y, btnH, rowGap, "Defaults", cfg.singleWaypointDefaults, false);
            y += 10;
            y = this.addHeader(y, "Advanced");
            y = this.addToggleRow(
               y,
               btnH,
               rowGap,
               "Target ignores foliage",
               "When ON, sneak targeting ignores short/tall grass, flowers, etc.",
               () -> cfg.targetIgnoresFoliage == null || cfg.targetIgnoresFoliage,
               v -> {
                  cfg.targetIgnoresFoliage = v;
                  wWaypointsClient.saveConfig();
               },
               true
            );
            break;
         case KEYBINDS:
            this.buildKeybindsPage(startY, btnH, rowGap);
            break;
         case WAYPOINTS_LABEL_STYLIST:
            if (this.showingEmbeddedPresetLibrary()) {
               this.buildEmbeddedPresetLibraryPage(startY, btnH, rowGap);
            } else {
               this.buildWaypointLabelStylistPage(startY, btnH, rowGap);
            }
            break;
         case DEFAULTS:
         case WAYPOINTS:
         case DEFAULTS_SINGLE:
         case DEFAULTS_CLUMP:
         case DEFAULTS_GROUP:
            this.buildDefaultsUnifiedPage(startY, btnH, rowGap);
            break;
         case QUICK_SETTINGS:
            this.buildQuickControlsPage(startY, btnH, rowGap);
            break;
         case TEMPLATES:
            this.buildTemplatesEmbeddedPage(startY, btnH, rowGap);
            break;
         case HOPLITE:
            this.buildHoplitePage(startY, btnH, rowGap);
            break;
         case HOPLITE_EXTRAS:
            this.buildHopliteExtrasPage(startY, btnH, rowGap);
            break;
         case IMPORT:
            this.buildImportPage(startY, btnH, rowGap);
            break;
         case WORLD_MAP:
            this.buildWorldMapExtensionPage(startY, btnH, rowGap);
      }
   }

   private void buildWorldMapExtensionPage(int startY, int btnH, int rowGap) {
      List<WwSettingsPage> pages = WwSettingsPageRegistry.pages();
      if (pages.isEmpty()) {
         int y = this.addHeader(startY, "World Map");
         this.searchRowTextAllowed = true;
         this.addRowText(y, "No world map settings", "Install a compatible world map mod to populate this shared settings page.", this.panelLeft + 14, Math.max(1, this.panelWidth - 28), btnH);
         this.searchRowTextAllowed = false;
         return;
      }

      WwSettingsScreen.ExtensionSettingsContext context = new WwSettingsScreen.ExtensionSettingsContext(startY, btnH, rowGap);
      for (WwSettingsPage page : pages) {
         page.build(context);
      }
   }

   private final class ExtensionSettingsContext implements WwSettingsPageContext {
      private int y;
      private final int rowH;
      private final int rowGap;

      private ExtensionSettingsContext(int startY, int rowH, int rowGap) {
         this.y = startY;
         this.rowH = rowH;
         this.rowGap = rowGap;
      }

      public void header(String text) {
         this.y = WwSettingsScreen.this.addHeader(this.y, text);
      }

      public void text(String label, String description) {
         this.y = WwSettingsScreen.this.addSettingRow(this.y, this.rowH, this.rowGap, label, description, null);
      }

      public void toggle(String label, String description, BooleanSupplier getter, Consumer<Boolean> setter, boolean enabled) {
         this.y = WwSettingsScreen.this.addToggleRow(this.y, this.rowH, this.rowGap, label, description, getter, setter, enabled);
      }

      public void intSlider(
         String label,
         String description,
         IntSupplier getter,
         IntConsumer setter,
         int min,
         int max,
         int step,
         IntFunction<Component> valueLabel,
         int defaultValue
      ) {
         this.y = WwSettingsScreen.this.addSettingRow(
            this.y,
            this.rowH,
            this.rowGap,
            label,
            description,
            new WwSettingsScreen.RangedIntSlider(0, 0, 10, this.rowH, getter, setter, min, max, step, valueLabel, defaultValue)
         );
      }

      public void button(String label, String description, Component buttonLabel, Runnable action, boolean enabled) {
         GlassyButton button = new GlassyButton(0, 0, 10, this.rowH, buttonLabel, action);
         button.active = enabled;
         this.y = WwSettingsScreen.this.addSettingRow(this.y, this.rowH, this.rowGap, label, description, button);
      }
   }

   private void buildSearchResultsPage(int startY, int btnH, int rowGap) {
      List<WwSettingsScreen.SearchResult> results = this.currentSearchResults();
      int y = startY + 2;
      this.searchJumpTargets.clear();
      this.activeSearchResultKeys.clear();
      WwSettingsScreen.Page previousPage = this.page;
      boolean previousSearchFilterMode = this.searchFilterMode;
      WwSettingsScreen.Page previousSearchBuildPage = this.searchBuildPage;
      boolean previousSearchBuildPageHeaderAdded = this.searchBuildPageHeaderAdded;
      String previousPendingSearchSectionHeader = this.pendingSearchSectionHeader;
      String previousCurrentSectionHeader = this.currentSectionHeader;
      LinkedHashSet<WwSettingsScreen.Page> searchPages = new LinkedHashSet<>();
      String normalizedQuery = normalizedSearchText(this.settingsSearchQuery);
      int directLimit = normalizedQuery.length() <= 1 ? 5 : 8;
      int actionLimit = normalizedQuery.length() <= 1 ? 2 : 4;
      int actionCount = 0;
      int directCount = 0;

      this.searchFilterMode = true;
      y = this.addSearchSummary(y, results.size(), normalizedQuery, btnH, rowGap);

      for (WwSettingsScreen.SearchResult result : results) {
         WwSettingsScreen.SearchEntry entry = result.entry();
         if (entry.action() != WwSettingsScreen.SearchAction.JUMP) {
            if (actionCount < actionLimit) {
               y = this.addSearchActionResult(y, result, btnH, rowGap);
               actionCount++;
            }
         } else if (directCount < directLimit) {
            this.activeSearchResultKeys.add(normalizedSettingKey(entry.page(), entry.section(), entry.label()));
            if (entry.page() != null) {
               searchPages.add(entry.page());
            }
            directCount++;
         }
      }

      for (WwSettingsScreen.Page searchPage : searchPages) {
         this.page = searchPage;
         this.searchBuildPage = searchPage;
         this.searchBuildPageHeaderAdded = false;
         this.pendingSearchSectionHeader = searchPage.label;
         this.currentSectionHeader = searchPage.label;
         int before = this.currentBuiltContentBottom(startY);
         this.buildPageRows(y, btnH, rowGap);
         y = this.currentBuiltContentBottom(startY);
         if (y > before) {
            y += 4;
         }
      }

      this.searchFilterMode = previousSearchFilterMode;
      this.searchBuildPage = previousSearchBuildPage;
      this.searchBuildPageHeaderAdded = previousSearchBuildPageHeaderAdded;
      this.pendingSearchSectionHeader = previousPendingSearchSectionHeader;
      this.currentSectionHeader = previousCurrentSectionHeader;
      this.page = previousPage;
      this.activeSearchResultKeys.clear();
      if (results.isEmpty()) {
         this.searchRowTextAllowed = true;
         this.addRowText(y, "No matches", "Try a narrower or different query.", this.panelLeft + 20, this.panelWidth - 40, btnH);
         this.searchRowTextAllowed = false;
      }
   }

   private int addSearchSummary(int y, int resultCount, String normalizedQuery, int rowH, int rowGap) {
      String label = resultCount == 1 ? "1 search result" : resultCount + " search results";
      String description = normalizedQuery != null && !normalizedQuery.isBlank()
         ? "Best matches for \"" + normalizedQuery + "\". Menu results open the right settings screen; direct results can be edited here."
         : "Type to search settings, nested menus, and Waypoint Preset options.";
      this.page = WwSettingsScreen.Page.GENERAL;
      this.currentSectionHeader = "Search";
      this.searchRowTextAllowed = true;
      int extra = this.addRowText(y, label, description, this.panelLeft + 20, Math.max(1, this.panelWidth - 40), rowH);
      this.searchRowTextAllowed = false;
      return y + rowH + extra + rowGap + this.searchResultExtraGap();
   }

   private int addSearchActionResult(int y, WwSettingsScreen.SearchResult result, int rowH, int rowGap) {
      WwSettingsScreen.SearchEntry entry = result != null ? result.entry() : null;
      if (entry == null) {
         return y;
      }

      int pad = 20;
      int innerX = this.panelLeft + pad;
      int innerW = Math.max(1, this.panelWidth - pad * 2);
      String buttonText = this.searchActionButtonLabel(entry.action());
      int buttonW = Math.max(96, Math.min(150, (this.font != null ? this.font.width(buttonText) : 60) + 34));
      int gap = 18;
      int labelW = Math.max(120, innerW - buttonW - gap);
      int buttonX = innerX + labelW + gap;
      this.page = entry.page();
      this.currentSectionHeader = entry.section();
      this.searchRowTextAllowed = true;
      String description = entry.description();
      int extra = this.addRowText(y, entry.label(), description, innerX, labelW, rowH, () -> this.openSearchResult(entry));
      this.searchRowTextAllowed = false;
      int rowHeight = rowH + extra;
      GlassyButton open = new GlassyButton(buttonX, y + Math.max(0, (rowHeight - rowH) / 2), buttonW, rowH, Component.literal(buttonText), () -> this.openSearchResult(entry));
      this.addRenderableWidget(open);
      this.rowActionTargets.add(new WwSettingsScreen.RowActionTarget(this.resultCardX(), y - 6, this.resultCardW(), rowHeight + 10, () -> this.openSearchResult(entry)));
      return y + rowHeight + rowGap + this.searchResultExtraGap();
   }

   private String searchActionButtonLabel(WwSettingsScreen.SearchAction action) {
      return action == WwSettingsScreen.SearchAction.OPEN_TOGGLE_SNEAK_OPTIONS ? "Open Options" : "Open Menu";
   }

   private int currentBuiltContentBottom(int floorY) {
      int maxY = floorY;

      for (WwSettingsScreen.RowText row : this.rowTexts) {
         maxY = Math.max(maxY, row.y + this.rowTextRenderHeight(row));
      }

      for (WwSettingsScreen.Header header : this.headers) {
         maxY = Math.max(maxY, header.y + 9 + 2);
      }

      for (GuiEventListener child : this.children()) {
         if (child instanceof AbstractWidget widget && !this.fixedWidgets.contains(widget)) {
            maxY = Math.max(maxY, widget.getY() + widget.getHeight());
         }
      }

      return maxY;
   }

   private static boolean canResetPage(WwSettingsScreen.Page page) {
      if (page == null) {
         return false;
      } else {
         return switch (page) {
            case KEYBINDS, DEFAULTS, WAYPOINTS, TEMPLATES, IMPORT -> false;
            default -> true;
         };
      }
   }

   private void resetThisPage() {
      WwConfig cfg = wWaypointsClient.getConfig();
      if (cfg != null) {
         WwConfig defaults = WwConfigStorage.createDefaultConfig();
         boolean prevDeathWaypoints = cfg.deathWaypoints;
         switch (this.page) {
            case GENERAL:
               cfg.deathWaypoints = defaults.deathWaypoints;
               cfg.deathWaypointAppearance = defaults.deathWaypointAppearance;
               cfg.deathWaypointDeleteOnArrivalDefault = defaults.deathWaypointDeleteOnArrivalDefault;
               cfg.targetIgnoresFoliage = defaults.targetIgnoresFoliage;
               cfg.waypointRenderMode = defaults.waypointRenderMode;
               cfg.ignoreFov = defaults.ignoreFov;
               cfg.ignoreFovBaselineDeg = defaults.ignoreFovBaselineDeg;
               cfg.ignoreMinecraftGuiScale = defaults.ignoreMinecraftGuiScale;
               cfg.waypointMenuGuiScale = defaults.waypointMenuGuiScale;
               cfg.menuBackgroundDarknessPercent = defaults.menuBackgroundDarknessPercent;
               cfg.hideWaypointsDistanceThreshold = defaults.hideWaypointsDistanceThreshold;
               cfg.waypointMenuSortOrder = defaults.waypointMenuSortOrder;
               break;
            case KEYBINDS:
               cfg.hideWaypointsDistanceThreshold = defaults.hideWaypointsDistanceThreshold;
               break;
            case WAYPOINTS_LABEL_STYLIST:
               this.resetStylistDefaults(cfg, defaults);
            case DEFAULTS:
            case TEMPLATES:
            case IMPORT:
            default:
               break;
            case DEFAULTS_SINGLE:
               cfg.singleWaypointDefaults = defaults.singleWaypointDefaults;
               cfg.labelEyeOffset = defaults.labelEyeOffset;
               cfg.labelFadeOutRange = defaults.labelFadeOutRange;
               cfg.labelFadeStartBlocks = defaults.labelFadeStartBlocks;
               cfg.labelFadeEndBlocks = defaults.labelFadeEndBlocks;
               break;
            case DEFAULTS_CLUMP:
               cfg.clumpDefaults = defaults.clumpDefaults;
               cfg.clumpEditDefault = defaults.clumpEditDefault;
               cfg.labelEyeOffset = defaults.labelEyeOffset;
               cfg.labelFadeOutRange = defaults.labelFadeOutRange;
               cfg.labelFadeStartBlocks = defaults.labelFadeStartBlocks;
               cfg.labelFadeEndBlocks = defaults.labelFadeEndBlocks;
               break;
            case DEFAULTS_GROUP:
               cfg.groupDefaults = defaults.groupDefaults;
               cfg.groupCollapseDistance = defaults.groupCollapseDistance;
               break;
            case QUICK_SETTINGS:
               cfg.perWaypointEditor = defaults.perWaypointEditor;
               break;
            case HOPLITE:
               cfg.hopliteEnabled = defaults.hopliteEnabled;
               cfg.hopliteAutoSupplyDropWaypoints = defaults.hopliteAutoSupplyDropWaypoints;
               cfg.hopliteAutoPickCreatesWaypoint = defaults.hopliteAutoPickCreatesWaypoint;
               cfg.hopliteSupplyDropAppearance = defaults.hopliteSupplyDropAppearance;
               cfg.hopliteAutoPickAppearance = defaults.hopliteAutoPickAppearance;
               break;
            case HOPLITE_EXTRAS:
               cfg.toggleSneakImprovements = defaults.toggleSneakImprovements;
               cfg.sneakKeybindOverrides = defaults.sneakKeybindOverrides;
               cfg.crawlToggleSneakIndicator = defaults.crawlToggleSneakIndicator;
               cfg.toggleSneakIndicatorMode = defaults.toggleSneakIndicatorMode;
               cfg.signGuiPopup = defaults.signGuiPopup;
               cfg.showHiddenPotionEffectsOnHud = defaults.showHiddenPotionEffectsOnHud;
         }

         WwConfigStorage.sanitize(cfg);
         if (this.page == WwSettingsScreen.Page.GENERAL && prevDeathWaypoints != cfg.deathWaypoints) {
            wWaypointsClient.syncDeathWaypointsHiddenStateAfterToggle(cfg.deathWaypoints);
         }
      }
   }

   private void buildKeybindsPage(int startY, int btnH, int rowGap) {
      WwConfig cfg = wWaypointsClient.getConfig();
      if (cfg != null) {
         int y = this.addHeader(startY, "wWaypoints");
         y = this.addKeybindRow(
            y, btnH, rowGap, "Create waypoint", "Creates a waypoint at your target or current position.", wWaypointsClient.getCreateWaypointKey()
         );
         y = this.addKeybindRow(y, btnH, rowGap, "Open waypoint menu", "Opens the waypoint list/menu.", wWaypointsClient.getOpenWaypointMenuKey());
         y = this.addKeybindRow(y, btnH, rowGap, "Open settings", "Opens wWaypoints settings.", wWaypointsClient.getOpenWaypointSettingsKey());
         y = this.addKeybindRow(y, btnH, rowGap, "Clear unlocked", "Prompts to clear unlocked waypoints.", wWaypointsClient.getClearUnlockedKey());
         y += 10;
         y = this.addHeader(y, "Hide Waypoints");
         y = this.addKeybindRow(y, btnH, rowGap, "Keybind", "Toggles the hide-threshold filter for waypoints.", wWaypointsClient.getHideWaypointsKey());
         AbstractSliderButton hideThreshold = new WwSettingsScreen.RangedIntSlider(0, 0, 10, btnH, () -> Math.max(0, cfg.hideWaypointsDistanceThreshold), v -> {
            cfg.hideWaypointsDistanceThreshold = Math.max(0, Math.min(100000, v));
            wWaypointsClient.saveConfig();
         }, 0, 1000, 1, v -> Component.literal(Integer.toString(Math.max(0, v))), 0);
         y = this.addSettingRow(
            y, btnH, rowGap, "Threshold", "Used by the Hide Waypoints keybind: while active, hide items farther than this (0 = hide all).", hideThreshold
         );
         y += 10;
         y = this.addHeaderLink(y, "Extras", WwSettingsScreen.Page.HOPLITE_EXTRAS);
         y = this.addKeybindRow(y, btnH, rowGap, "Toggle Sneak", "Toggles sneak on or off.", wWaypointsClient.getToggleSneakKey(), () -> {
            if (this.minecraft != null) {
               this.minecraft.setScreen(new ToggleSneakConfigScreen(this));
            }
         });
         y = this.addKeybindRow(y, btnH, rowGap, "Sign GUI popup", "Toggles the Sign GUI popup feature on or off.", wWaypointsClient.getSignGuiPopupToggleKey());
      }
   }

   private void buildDefaultsLandingPage(int startY, int btnH, int rowGap) {
      int y = this.addHeader(startY, "Defaults");
      this.addRowText(y, "Select a Defaults page in the sidebar", "Defaults affect newly created items.", this.panelLeft + 14, this.panelWidth - 28, btnH);
   }

   private void buildDefaultsUnifiedPage(int startY, int btnH, int rowGap) {
      WwConfig cfg = wWaypointsClient.getConfig();
      if (cfg == null) return;
      if (cfg.defaultsMode != WwConfig.DefaultsMode.UNIFIED) {
         cfg.defaultsMode = WwConfig.DefaultsMode.UNIFIED;
         copyDefaultsInto(cfg.singleWaypointDefaults, cfg.clumpDefaults);
         copyDefaultsInto(cfg.singleWaypointDefaults, cfg.groupDefaults);
         wWaypointsClient.saveConfig();
      }
      this.buildDefaultsCompactSection(startY, btnH, rowGap, "Defaults", cfg.singleWaypointDefaults, true);
   }

   private int buildDefaultsCompactSection(int y, int btnH, int rowGap, String title, WwConfig.TypeDefaults d, boolean showClumpEdit) {
      WwConfig cfg = wWaypointsClient.getConfig();
      if (cfg == null || d == null) return y;
      y = this.addHeader(y, title);
      y = this.addSettingRow(y, btnH, rowGap, "Default Label Preset", "Preset applied to newly created items.", defaultLabelPresetDropdown(d, btnH));
      WwConfig.DefaultColorRule crValue = d.colorRule != null && d.colorRule != WwConfig.DefaultColorRule.INHERIT ? d.colorRule : WwConfig.DefaultColorRule.RANDOM;
      GlassyDropdown<WwConfig.DefaultColorRule> colorRule = new GlassyDropdown<>(
         0, 0, 10, btnH,
         List.of(WwConfig.DefaultColorRule.FIXED, WwConfig.DefaultColorRule.RANDOM),
         crValue,
         v -> v == WwConfig.DefaultColorRule.FIXED ? "Fixed" : "Random",
         v -> {
            d.colorRule = v == WwConfig.DefaultColorRule.FIXED ? WwConfig.DefaultColorRule.FIXED : WwConfig.DefaultColorRule.RANDOM;
            saveDefaultsAndMirrorIfUnified(d);
            this.minecraft.setScreen(reopenCurrentPage());
         }
      );
      y = this.addSettingRow(y, btnH, rowGap, "Color rule", "How colors are chosen for new items.", colorRule);
      if (crValue == WwConfig.DefaultColorRule.FIXED) {
         Runnable openPicker = () -> {
            if (this.minecraft != null) {
               this.minecraft.setScreen(new HsvColorPickerScreen(this, Component.literal("Pick Fixed Color"), d.fixedColorRgb, rgb -> {
                  d.fixedColorRgb = rgb;
                  saveDefaultsAndMirrorIfUnified(d);
               }));
            }
         };
         int rowPad = 14;
         int innerX = this.panelLeft + rowPad;
         int innerW = Math.max(1, this.panelWidth - rowPad * 2);
         int controlW = Math.min(this.controlWidthForRows(), innerW);
         int gap = 12;
         boolean stackControl = innerW < controlW + gap + 160;
         int labelW = Math.min(380, Math.max(200, innerW - controlW - gap));
         int controlX = innerX + labelW + gap;
         if (controlX + controlW > this.panelRight - rowPad) {
            controlX = this.panelRight - rowPad - controlW;
            labelW = Math.max(0, controlX - innerX - gap);
         }
         if (stackControl) {
            labelW = innerW;
            controlX = innerX;
         }
         int sw = Math.min(btnH, 18);
         int pickW = Math.max(60, controlW - sw - 6);
         String hex = String.format(Locale.ROOT, "#%06X", d.fixedColorRgb & 16777215);
         int extra = this.addRowText(y, "Fixed color", "Pick a fixed color for new items.", innerX, labelW, btnH);
         int controlY = stackControl ? y + btnH + extra + 4 : y;
         GlassyButton pick = new GlassyButton(controlX, controlY, pickW, btnH, Component.literal(hex), openPicker);
         ColorSwatchButton swatch = new ColorSwatchButton(controlX + controlW - sw, controlY + (btnH - sw) / 2, sw, () -> d.fixedColorRgb, openPicker);
         this.addRenderableWidget(pick);
         this.addRenderableWidget(swatch);
         y += (stackControl ? controlY + btnH - y : btnH + extra) + rowGap;
      }
      if (showClumpEdit && title.equals("Clumps")) {
         y = this.addToggleRow(y, btnH, rowGap, "Edit clumps by default", "When ON, clumps open in the clump editor by default.", () -> cfg.clumpEditDefault, v -> {
            cfg.clumpEditDefault = v;
            wWaypointsClient.saveConfig();
         }, true);
      }
      boolean blockEnabled = true;
      y = this.addToggleRow(y, btnH, rowGap, "Block through walls", "Only affects block rendering.", () -> d.blockThroughWalls, v -> {
         d.blockThroughWalls = v;
         saveDefaultsAndMirrorIfUnified(d);
      }, blockEnabled);
      int globalOutlineOpacity = cfg.outlineOpacityPercent;
      int globalFillOpacity = cfg.fillOpacityPercent;
      WwSettingsScreen.DefaultPercentSlider outlineOpacity = new WwSettingsScreen.DefaultPercentSlider(0, 0, 10, btnH, () -> d.outlineOpacityPercent, () -> globalOutlineOpacity, v -> {
         d.outlineOpacityPercent = v;
         saveDefaultsAndMirrorIfUnified(d);
      }, v -> Component.literal(v + "%"));
      outlineOpacity.active = blockEnabled;
      y = this.addSettingRow(y, btnH, rowGap, "Outline opacity", null, outlineOpacity);
      WwSettingsScreen.DefaultPercentSlider fillOpacity = new WwSettingsScreen.DefaultPercentSlider(0, 0, 10, btnH, () -> d.fillOpacityPercent, () -> globalFillOpacity, v -> {
         d.fillOpacityPercent = v;
         saveDefaultsAndMirrorIfUnified(d);
      }, v -> Component.literal(v + "%"));
      fillOpacity.active = blockEnabled;
      y = this.addSettingRow(y, btnH, rowGap, "Fill opacity", null, fillOpacity);
      WwSettingsScreen.DefaultRangedFloatSlider outlineThickness = new WwSettingsScreen.DefaultRangedFloatSlider(0, 0, 10, btnH, () -> d.outlineThickness, v -> {
         d.outlineThickness = v;
         saveDefaultsAndMirrorIfUnified(d);
      }, 0.0F, 10.0F, 0.5F, v -> Component.literal(String.format(Locale.ROOT, "%.1f", v)), 2.0F);
      outlineThickness.active = blockEnabled;
      y = this.addSettingRow(y, btnH, rowGap, "Outline thickness", null, outlineThickness);
      if ("Groups".equals(title)) {
         AbstractSliderButton groupCollapseDistanceSlider = new WwSettingsScreen.RangedFloatSlider(0, 0, 10, btnH, () -> cfg.groupCollapseDistance, v -> {
            cfg.groupCollapseDistance = v;
            wWaypointsClient.saveConfig();
         }, 8.0F, 128.0F, 1.0F, v -> Component.literal(String.format(Locale.ROOT, "%.0f", v)), 32.0F);
         y = this.addSettingRow(y, btnH, rowGap, "Collapse Distance", "Beyond this distance, group members collapse into the group label.", groupCollapseDistanceSlider);
      }
      return y;
   }

   private static final class DefaultLabelPresetChoice {
      final LabelPreset preset;
      final boolean hiddenLabel;

      DefaultLabelPresetChoice(LabelPreset preset, boolean hiddenLabel) {
         this.preset = preset;
         this.hiddenLabel = hiddenLabel;
      }

      String id() {
         return this.hiddenLabel ? "__hidden_label__" : (this.preset != null ? this.preset.id : "");
      }
   }

   private GlassyDropdown<DefaultLabelPresetChoice> defaultLabelPresetDropdown(WwConfig.TypeDefaults d, int rowH) {
      LabelPresetStore.ensureLoaded();
      List<LabelPreset> presets = LabelPresetStore.visiblePresets();
      LabelPreset selected = d.defaultLabelPresetId != null && !d.defaultLabelPresetId.isBlank() ? LabelPresetStore.findById(d.defaultLabelPresetId) : null;
      if (selected == null) {
         selected = LabelPresetStore.defaultPreset();
         if (selected != null && d != null) {
            d.defaultLabelPresetId = selected.id;
            saveDefaultsAndMirrorIfUnified(d);
         }
      }
      ArrayList<DefaultLabelPresetChoice> choices = new ArrayList<>();
      DefaultLabelPresetChoice selectedChoice = null;
      for (LabelPreset preset : presets) {
         DefaultLabelPresetChoice choice = new DefaultLabelPresetChoice(preset, false);
         choices.add(choice);
         if (selected != null && selected.id != null && selected.id.equals(choice.id())) {
            selectedChoice = choice;
         }
      }
      DefaultLabelPresetChoice hiddenChoice = new DefaultLabelPresetChoice(selected != null ? selected : LabelPresetStore.defaultPreset(), true);
      choices.add(hiddenChoice);
      if (d.hiddenLabel) {
         selectedChoice = hiddenChoice;
      } else if (selectedChoice == null && !choices.isEmpty()) {
         selectedChoice = choices.get(0);
      }
      return new GlassyDropdown<>(0, 0, 10, rowH, choices, selectedChoice, choice -> {
         if (choice == null) return "Icon";
         if (choice.hiddenLabel) return "Label Off";
         return LabelPresetStore.displayName(choice.preset);
      }, choice -> {
         DefaultLabelPresetChoice nextChoice = choice != null ? choice : (choices.isEmpty() ? null : choices.get(0));
         if (nextChoice != null && nextChoice.hiddenLabel) {
            LabelPreset fallback = nextChoice.preset != null ? nextChoice.preset : LabelPresetStore.defaultPreset();
            d.defaultLabelPresetId = fallback != null ? fallback.id : "";
            d.hiddenLabel = true;
         } else {
            LabelPreset next = nextChoice != null && nextChoice.preset != null ? nextChoice.preset : LabelPresetStore.defaultPreset();
            d.defaultLabelPresetId = next != null ? next.id : "";
            d.hiddenLabel = false;
         }
         saveDefaultsAndMirrorIfUnified(d);
      });
   }

   private void saveDefaultsAndMirrorIfUnified(WwConfig.TypeDefaults changed) {
      WwConfig cfg = wWaypointsClient.getConfig();
      if (cfg != null) {
         cfg.defaultsMode = WwConfig.DefaultsMode.UNIFIED;
         copyDefaultsInto(changed, cfg.singleWaypointDefaults);
         copyDefaultsInto(changed, cfg.clumpDefaults);
         copyDefaultsInto(changed, cfg.groupDefaults);
      }
      wWaypointsClient.saveConfig();
   }

   private static void copyDefaultsInto(WwConfig.TypeDefaults src, WwConfig.TypeDefaults dst) {
      if (src == null || dst == null || src == dst) return;
      dst.displayMode = src.displayMode;
      dst.labelType = src.labelType;
      dst.colorRule = src.colorRule;
      dst.fixedColorRgb = src.fixedColorRgb;
      dst.iconId = src.iconId;
      dst.defaultLabelPresetId = src.defaultLabelPresetId;
      dst.hiddenLabel = src.hiddenLabel;
      dst.overrideLabelStylist = src.overrideLabelStylist;
      dst.showDistance = src.showDistance;
      dst.blockThroughWalls = src.blockThroughWalls;
      dst.extraOptions = src.extraOptions;
      dst.outlineOpacityPercent = src.outlineOpacityPercent;
      dst.fillOpacityPercent = src.fillOpacityPercent;
      dst.outlineThickness = src.outlineThickness;
      dst.iconScale = src.iconScale;
      dst.labelEyeOffset = src.labelEyeOffset;
      dst.labelFadeStartBlocks = src.labelFadeStartBlocks;
      dst.labelFadeEndBlocks = src.labelFadeEndBlocks;
   }

   private WwConfig.TypeDefaults defaultsFor(WwSettingsScreen.DefaultsKind kind) {
      WwConfig cfg = wWaypointsClient.getConfig();
      if (cfg == null) {
         return new WwConfig.TypeDefaults();
      } else {
         return switch (kind) {
            case SINGLE -> cfg.singleWaypointDefaults;
            case CLUMP -> cfg.clumpDefaults;
            case GROUP -> cfg.groupDefaults;
         };
      }
   }

   private void buildDefaultsTypePage(int startY, int btnH, int rowGap, WwSettingsScreen.DefaultsKind kind) {
      WwConfig cfg = wWaypointsClient.getConfig();
      WwConfig.TypeDefaults d = this.defaultsFor(kind);

      String title = "Defaults: " + switch (kind) {
         case SINGLE -> "Single";
         case CLUMP -> "Clumps";
         case GROUP -> "Groups";
      };
      int y = this.addHeader(startY, title);
      if (kind == WwSettingsScreen.DefaultsKind.GROUP) {
         if (d.displayMode != Waypoint.DisplayMode.LABEL_ONLY) {
            d.displayMode = Waypoint.DisplayMode.LABEL_ONLY;
            wWaypointsClient.saveConfig();
         }

         y = this.addHeader(y, "Label");
         Waypoint.LabelType stylistLabelType = cfg != null && cfg.defaultLabelType != null && cfg.defaultLabelType != Waypoint.LabelType.NONE
            ? cfg.defaultLabelType
            : Waypoint.LabelType.INITIAL;
         y = this.addToggleRow(
            y,
            btnH,
            rowGap,
            "Override label stylist",
            "When OFF, uses Label stylist for label composition.",
            () -> d.overrideLabelStylist,
            v -> {
               d.overrideLabelStylist = v;
               if (v) {
                  if (d.labelType == null || d.labelType == Waypoint.LabelType.NONE) {
                     d.labelType = stylistLabelType;
                  }
               }

               wWaypointsClient.saveConfig();
               this.scheduleDeferredRefresh();
            },
            true
         );
         if (d.overrideLabelStylist) {
            Waypoint.LabelType ltValue = d.labelType != null && d.labelType != Waypoint.LabelType.NONE ? d.labelType : Waypoint.LabelType.TEXT;
            GlassyDropdown<Waypoint.LabelType> labelType = new GlassyDropdown<>(
               0, 0, 10, btnH, List.of(Waypoint.LabelType.TEXT, Waypoint.LabelType.ICON, Waypoint.LabelType.INITIAL), ltValue, v -> {
                  return switch (v) {
                     case TEXT -> "Text";
                     case ICON -> "Icon";
                     case INITIAL -> "Initial";
                     case STYLIST -> "Stylist";
                     case NONE -> "None";
                  };
               }, v -> {
                  d.labelType = v;
                  wWaypointsClient.saveConfig();
               }
            );
            y = this.addSettingRow(y, btnH, rowGap, "Label type", null, labelType);
         }

         WwConfig.DefaultColorRule crValue = d.colorRule != null ? d.colorRule : WwConfig.DefaultColorRule.FIXED;
         if (crValue == WwConfig.DefaultColorRule.INHERIT) {
            crValue = WwConfig.DefaultColorRule.FIXED;
         }

         GlassyDropdown<WwConfig.DefaultColorRule> colorRule = new GlassyDropdown<>(
            0, 0, 10, btnH, List.of(WwConfig.DefaultColorRule.FIXED, WwConfig.DefaultColorRule.RANDOM), crValue, v -> {
               return switch (v) {
                  case FIXED -> "Fixed";
                  case RANDOM -> "Random";
                  case INHERIT -> "Fixed";
               };
            }, v -> {
               d.colorRule = v == WwConfig.DefaultColorRule.INHERIT ? WwConfig.DefaultColorRule.FIXED : v;
               wWaypointsClient.saveConfig();
               this.init();
            }
         );
         y = this.addSettingRow(y, btnH, rowGap, "Color rule", "How colors are chosen for new group labels.", colorRule);
         if (crValue == WwConfig.DefaultColorRule.FIXED) {
            int pad = 14;
            int innerX = this.panelLeft + pad;
            int innerW = Math.max(1, this.panelWidth - pad * 2);
            int controlW = Math.min(this.controlWidthForRows(), innerW);
            int gap = 12;
            boolean stackControl = innerW < controlW + gap + 160;
            int labelW = Math.min(380, Math.max(200, innerW - controlW - gap));
            int controlX = innerX + labelW + gap;
            if (controlX + controlW > this.panelRight - pad) {
               controlX = this.panelRight - pad - controlW;
               labelW = Math.max(0, controlX - innerX - gap);
            }
            if (stackControl) {
               labelW = innerW;
               controlX = innerX;
            }

            int fixedColorExtra = this.addRowText(y, "Fixed color", "Pick a fixed color for group labels.", innerX, labelW, btnH);
            Runnable openPicker = () -> {
               if (this.minecraft != null) {
                  this.minecraft.setScreen(new HsvColorPickerScreen(this, Component.literal("Pick Fixed Color"), d.fixedColorRgb, rgb -> {
                     d.fixedColorRgb = rgb;
                     wWaypointsClient.saveConfig();
                  }));
               }
            };
            int sw = Math.min(btnH, 18);
            int swX = controlX + controlW - sw;
            int pickW = Math.max(60, controlW - sw - 6);
            String hex = String.format(Locale.ROOT, "#%06X", d.fixedColorRgb & 16777215);
            int controlY = stackControl ? y + btnH + fixedColorExtra + 4 : y;
            GlassyButton pick = new GlassyButton(controlX, controlY, pickW, btnH, Component.literal(hex), openPicker);
            ColorSwatchButton swatch = new ColorSwatchButton(swX, controlY + (btnH - sw) / 2, sw, () -> d.fixedColorRgb, openPicker);
            this.addRenderableWidget(pick);
            this.addRenderableWidget(swatch);
            y += (stackControl ? controlY + btnH - y : btnH + fixedColorExtra) + rowGap;
         }

         y += 10;
         y = this.addHeader(y, "Properties");
         if (cfg != null) {
            AbstractSliderButton groupCollapseDistanceSlider = new WwSettingsScreen.RangedFloatSlider(0, 0, 10, btnH, () -> cfg.groupCollapseDistance, v -> {
               cfg.groupCollapseDistance = v;
               wWaypointsClient.saveConfig();
            }, 8.0F, 128.0F, 1.0F, v -> Component.literal(String.format(Locale.ROOT, "%.0f", v)), 32.0F);
            y = this.addSettingRow(
               y, btnH, rowGap, "Collapse Distance", "Beyond this distance, group members collapse into the group label.", groupCollapseDistanceSlider
            );
         }
      } else {
         Waypoint.DisplayMode dmValue = d.displayMode != null ? d.displayMode : Waypoint.DisplayMode.BOTH;
         if (dmValue == Waypoint.DisplayMode.HIDDEN) {
            dmValue = Waypoint.DisplayMode.BOTH;
         }

         boolean labelEnabled = dmValue.includesLabel();
         boolean blockEnabled = dmValue.includesBlock();
         GlassyDropdown<Waypoint.DisplayMode> displayMode = new GlassyDropdown<>(
            0, 0, 10, btnH, List.of(Waypoint.DisplayMode.BOTH, Waypoint.DisplayMode.LABEL_ONLY, Waypoint.DisplayMode.BLOCK_ONLY), dmValue, v -> {
               return switch (v) {
                  case BOTH -> "Block + Label";
                  case LABEL_ONLY -> "Label only";
                  case BLOCK_ONLY -> "Block only";
                  case HIDDEN -> "Hidden";
               };
            }, v -> {
               d.displayMode = v == Waypoint.DisplayMode.HIDDEN ? Waypoint.DisplayMode.BOTH : v;
               if (v != null && v.includesLabel() && (d.labelType == null || d.labelType == Waypoint.LabelType.NONE)) {
                  d.labelType = Waypoint.LabelType.INITIAL;
               }

               wWaypointsClient.saveConfig();
               this.init();
            }
         );
         y += 10;
         y = this.addHeader(y, "Properties");
         y = this.addSettingRow(y, btnH, rowGap, "Display mode", "How new items render in-world.", displayMode);
         WwConfig.DefaultColorRule crValuex = d.colorRule != null ? d.colorRule : WwConfig.DefaultColorRule.RANDOM;
         if (crValuex == WwConfig.DefaultColorRule.INHERIT) {
            crValuex = WwConfig.DefaultColorRule.FIXED;
         }

         GlassyDropdown<WwConfig.DefaultColorRule> colorRulex = new GlassyDropdown<>(
            0, 0, 10, btnH, List.of(WwConfig.DefaultColorRule.FIXED, WwConfig.DefaultColorRule.RANDOM), crValuex, v -> {
               return switch (v) {
                  case FIXED -> "Fixed";
                  case RANDOM -> "Random";
                  case INHERIT -> "Fixed";
               };
            }, v -> {
               d.colorRule = v == WwConfig.DefaultColorRule.INHERIT ? WwConfig.DefaultColorRule.FIXED : v;
               wWaypointsClient.saveConfig();
               this.init();
            }
         );
         y = this.addSettingRow(y, btnH, rowGap, "Color rule", "How colors are chosen for new items.", colorRulex);
         if (crValuex == WwConfig.DefaultColorRule.FIXED) {
            int pad = 14;
            int innerX = this.panelLeft + pad;
            int innerW = Math.max(1, this.panelWidth - pad * 2);
            int controlW = Math.min(this.controlWidthForRows(), innerW);
            int gap = 12;
            boolean stackControl = innerW < controlW + gap + 160;
            int labelW = Math.min(380, Math.max(200, innerW - controlW - gap));
            int controlX = innerX + labelW + gap;
            if (controlX + controlW > this.panelRight - pad) {
               controlX = this.panelRight - pad - controlW;
               labelW = Math.max(0, controlX - innerX - gap);
            }
            if (stackControl) {
               labelW = innerW;
               controlX = innerX;
            }

            int fixedColorExtra = this.addRowText(y, "Fixed color", "Pick a fixed color for new items.", innerX, labelW, btnH);
            Runnable openPicker = () -> {
               if (this.minecraft != null) {
                  this.minecraft.setScreen(new HsvColorPickerScreen(this, Component.literal("Pick Fixed Color"), d.fixedColorRgb, rgb -> {
                     d.fixedColorRgb = rgb;
                     wWaypointsClient.saveConfig();
                  }));
               }
            };
            int sw = Math.min(btnH, 18);
            int swX = controlX + controlW - sw;
            int pickW = Math.max(60, controlW - sw - 6);
            String hex = String.format(Locale.ROOT, "#%06X", d.fixedColorRgb & 16777215);
            int controlY = stackControl ? y + btnH + fixedColorExtra + 4 : y;
            GlassyButton pick = new GlassyButton(controlX, controlY, pickW, btnH, Component.literal(hex), openPicker);
            ColorSwatchButton swatch = new ColorSwatchButton(swX, controlY + (btnH - sw) / 2, sw, () -> d.fixedColorRgb, openPicker);
            this.addRenderableWidget(pick);
            this.addRenderableWidget(swatch);
            this.putTip(pick, "Pick the fixed color for new items.");
            this.putTip(swatch, "Pick the fixed color for new items.");
            y += (stackControl ? controlY + btnH - y : btnH + fixedColorExtra) + rowGap;
         }

         if (kind == WwSettingsScreen.DefaultsKind.CLUMP && cfg != null) {
            y = this.addToggleRow(
               y, btnH, rowGap, "Edit clumps by default", "When ON, clumps open in the clump editor by default.", () -> cfg.clumpEditDefault, v -> {
                  cfg.clumpEditDefault = v;
                  wWaypointsClient.saveConfig();
               }, true
            );
         }

         y += 10;
         y = this.addHeader(y, "Label");
         Waypoint.LabelType stylistLabelTypex = cfg != null && cfg.defaultLabelType != null && cfg.defaultLabelType != Waypoint.LabelType.NONE
            ? cfg.defaultLabelType
            : Waypoint.LabelType.INITIAL;
         y = this.addToggleRow(
            y,
            btnH,
            rowGap,
            "Override label stylist",
            labelEnabled ? "When OFF, uses Label stylist for label composition." : "Disabled: Display mode does not include labels.",
            () -> d.overrideLabelStylist,
            v -> {
               d.overrideLabelStylist = v;
               if (v) {
                  if (d.labelType == null || d.labelType == Waypoint.LabelType.NONE) {
                     d.labelType = stylistLabelTypex;
                  }
               }

               wWaypointsClient.saveConfig();
               this.scheduleDeferredRefresh();
            },
            labelEnabled
         );
         if (labelEnabled && d.overrideLabelStylist) {
            Waypoint.LabelType ltValue = d.labelType != null && d.labelType != Waypoint.LabelType.NONE ? d.labelType : Waypoint.LabelType.INITIAL;
            GlassyDropdown<Waypoint.LabelType> labelType = new GlassyDropdown<>(
               0, 0, 10, btnH, List.of(Waypoint.LabelType.TEXT, Waypoint.LabelType.ICON, Waypoint.LabelType.INITIAL), ltValue, v -> {
                  return switch (v) {
                     case TEXT -> "Text";
                     case ICON -> "Icon";
                     case INITIAL -> "Initial";
                     case STYLIST -> "Stylist";
                     case NONE -> "None";
                  };
               }, v -> {
                  d.labelType = v;
                  wWaypointsClient.saveConfig();
               }
            );
            y = this.addSettingRow(y, btnH, rowGap, "Label type", "Only used when Display mode includes labels.", labelType);
            if ((kind == WwSettingsScreen.DefaultsKind.SINGLE || kind == WwSettingsScreen.DefaultsKind.CLUMP) && cfg != null) {
               float globalLabelHeight = cfg.labelEyeOffset;
               AbstractSliderButton labelHeight = new WwSettingsScreen.DefaultRangedFloatSlider(0, 0, 10, btnH, () -> d.labelEyeOffset, v -> {
                  if (v != null && !(Math.abs(v - globalLabelHeight) < 0.01F)) {
                     d.labelEyeOffset = v;
                  } else {
                     d.labelEyeOffset = null;
                  }

                  wWaypointsClient.saveConfig();
               }, COMPOSER_LABEL_HEIGHT_MIN_BLOCKS, COMPOSER_LABEL_HEIGHT_MAX_BLOCKS, 0.1F, v -> Component.literal(String.format(Locale.ROOT, "%.1f", v)), globalLabelHeight);
               y = this.addSettingRow(y, btnH, rowGap, "Label height", "Overrides the global Label height for this type.", labelHeight);
               float rawGlobalFadeStart = cfg.labelFadeStartBlocks != null ? cfg.labelFadeStartBlocks : 0.0F;
               float rawGlobalFadeEnd = cfg.labelFadeEndBlocks != null ? cfg.labelFadeEndBlocks : 0.0F;
               float globalFadeStart = Math.max(rawGlobalFadeStart, rawGlobalFadeEnd);
               float globalFadeEnd = Math.min(rawGlobalFadeStart, rawGlobalFadeEnd);
               GlassyRangeSlider labelFade = new GlassyRangeSlider(
                  0,
                  0,
                  10,
                  btnH,
                  0.0F,
                  10.0F,
                  0.1F,
                  2.0F,
                  () -> d.labelFadeStartBlocks != null ? d.labelFadeStartBlocks : globalFadeStart,
                  () -> d.labelFadeEndBlocks != null ? d.labelFadeEndBlocks : globalFadeEnd,
                  (start, end) -> {
                     boolean matchesDefault = Math.abs(start - globalFadeStart) < 0.05F && Math.abs(end - globalFadeEnd) < 0.05F;
                     if (matchesDefault) {
                        d.labelFadeStartBlocks = null;
                        d.labelFadeEndBlocks = null;
                     } else {
                        d.labelFadeStartBlocks = start;
                        d.labelFadeEndBlocks = end;
                     }

                     wWaypointsClient.saveConfig();
                  },
                  () -> {
                     float start = d.labelFadeStartBlocks != null ? d.labelFadeStartBlocks : globalFadeStart;
                     float end = d.labelFadeEndBlocks != null ? d.labelFadeEndBlocks : globalFadeEnd;
                     return Component.literal(String.format(Locale.ROOT, "Start %.1f  End %.1f", start, end));
                  },
                  () -> globalFadeStart,
                  () -> globalFadeEnd
               );
               y = this.addSettingRow(y, btnH, rowGap, "Label fade range", "Fade labels when close (blocks). Set where fade starts and ends.", labelFade);
            }
         }

         y += 10;
         y = this.addHeader(y, "Block");
         y = this.addToggleRow(
            y,
            btnH,
            rowGap,
            "Block through walls",
            blockEnabled ? "Only affects block rendering." : "Disabled: Display mode does not include blocks.",
            () -> d.blockThroughWalls,
            v -> {
               d.blockThroughWalls = v;
               wWaypointsClient.saveConfig();
            },
            blockEnabled
         );
         int globalOutlineOpacity = cfg != null ? cfg.outlineOpacityPercent : 100;
         int globalFillOpacity = cfg != null ? cfg.fillOpacityPercent : 10;
         WwSettingsScreen.DefaultPercentSlider outlineOpacity = new WwSettingsScreen.DefaultPercentSlider(
            0, 0, 10, btnH, () -> d.outlineOpacityPercent, () -> globalOutlineOpacity, v -> {
               d.outlineOpacityPercent = v;
               wWaypointsClient.saveConfig();
            }, v -> Component.literal(v + "%")
         );
         outlineOpacity.active = blockEnabled;
         y = this.addSettingRow(y, btnH, rowGap, "Outline opacity", blockEnabled ? null : "Disabled: Display mode does not include blocks.", outlineOpacity);
         WwSettingsScreen.DefaultPercentSlider fillOpacity = new WwSettingsScreen.DefaultPercentSlider(
            0, 0, 10, btnH, () -> d.fillOpacityPercent, () -> globalFillOpacity, v -> {
               d.fillOpacityPercent = v;
               wWaypointsClient.saveConfig();
            }, v -> Component.literal(v + "%")
         );
         fillOpacity.active = blockEnabled;
         y = this.addSettingRow(y, btnH, rowGap, "Fill opacity", blockEnabled ? null : "Disabled: Display mode does not include blocks.", fillOpacity);
         WwSettingsScreen.DefaultRangedFloatSlider outlineThickness = new WwSettingsScreen.DefaultRangedFloatSlider(
            0, 0, 10, btnH, () -> d.outlineThickness, v -> {
               d.outlineThickness = v;
               wWaypointsClient.saveConfig();
            }, 0.0F, 10.0F, 0.5F, v -> Component.literal(String.format(Locale.ROOT, "%.1f", v)), 2.0F
         );
         outlineThickness.active = blockEnabled;
         y = this.addSettingRow(y, btnH, rowGap, "Outline thickness", blockEnabled ? null : "Disabled: Display mode does not include blocks.", outlineThickness);
      }
   }

   private void buildQuickControlsPage(int startY, int btnH, int rowGap) {
      int y = this.addHeader(startY, "Quick Settings");
      WwConfig cfg = wWaypointsClient.getConfig();
      if (cfg != null) {
         int pad = 14;
         int introExtra = this.addRowText(
            y,
            "Choose which overrides appear in the waypoint editor",
            "Unchecked controls are hidden in the waypoint editor.",
            this.panelLeft + pad,
            this.panelWidth - pad * 2,
            btnH
         );
         y += btnH + rowGap + 6 + introExtra;
         y += 6;
         y = this.addHeader(y, "Label");
         y = this.addToggleRow(
            y,
            btnH,
            rowGap,
            "Label Fade Range",
            "Quick override in the waypoint editor.",
            () -> cfg.perWaypointEditor.quickLabelFadeRange == null || cfg.perWaypointEditor.quickLabelFadeRange,
            v -> {
               cfg.perWaypointEditor.quickLabelFadeRange = v;
               wWaypointsClient.saveConfig();
            },
            true
         );
         y += 6;
         y = this.addHeader(y, "Block");
         y = this.addToggleRow(
            y, btnH, rowGap, "Render Through Walls", "Quick override in the waypoint editor.", () -> cfg.perWaypointEditor.quickBlockThroughWalls, v -> {
               cfg.perWaypointEditor.quickBlockThroughWalls = v;
               wWaypointsClient.saveConfig();
            }, true
         );
         y = this.addToggleRow(
            y, btnH, rowGap, "Outline Thickness", "Quick override in the waypoint editor.", () -> cfg.perWaypointEditor.quickOutlineThickness, v -> {
               cfg.perWaypointEditor.quickOutlineThickness = v;
               wWaypointsClient.saveConfig();
            }, true
         );
      }
   }

   private void buildTemplatesEmbeddedPage(int startY, int btnH, int rowGap) {
      int y = this.addHeader(startY, "Templates");
      this.templates = new ArrayList<>(WaypointTemplates.all());
      if (this.templatesSelectedIdx >= this.templates.size()) {
         this.templatesSelectedIdx = -1;
      }

      int listY = y + 4;
      int listH = Math.max(40, this.contentBottom - listY - (btnH + rowGap + 2));
      this.templatesRowH = Math.max(18, btnH + 6);
      this.templatesVisibleRows = Math.max(1, listH / this.templatesRowH);
      int maxRow = Math.max(0, this.templates.size() - this.templatesVisibleRows);
      this.templatesScrollRow = Mth.clamp(this.templatesScrollRow, 0, maxRow);
      this.templatesListX = this.panelLeft;
      this.templatesListY = listY;
      this.templatesListW = this.panelWidth;
      this.templatesListH = listH;
      int btnY = this.templatesListY + this.templatesListH + rowGap;
      int btnW = 92;
      int btnGap = 6;
      GlassyButton rename = new GlassyButton(this.panelLeft, btnY, btnW, btnH, Component.literal("Rename"), this::renameSelectedTemplate);
      this.addRenderableWidget(rename);
      GlassyButton editGroup = new GlassyButton(
         this.panelLeft + btnW + btnGap, btnY, btnW, btnH, Component.literal("Edit"), this::editSelectedTemplateGroup
      );
      this.addRenderableWidget(editGroup);
      GlassyButton delete = new GlassyButton(
         this.panelLeft + (btnW + btnGap) * 2,
         btnY,
         btnW,
         btnH,
         Component.literal("Delete"),
         this::deleteSelectedTemplate,
         true,
         GlassyButton.Style.DANGER
      );
      this.addRenderableWidget(delete);
      boolean ok = this.templatesSelectedIdx >= 0 && this.templatesSelectedIdx < this.templates.size();
      rename.active = ok;
      editGroup.active = ok;
      delete.active = ok;
   }

   private boolean isMouseOverTemplatesList(double mouseX, double mouseY) {
      return this.page == WwSettingsScreen.Page.TEMPLATES
         && this.templatesListW > 0
         && this.templatesListH > 0
         && mouseX >= this.templatesListX
         && mouseX <= this.templatesListX + this.templatesListW
         && mouseY >= this.templatesListY
         && mouseY <= this.templatesListY + this.templatesListH;
   }

   private int templatesIndexAt(double mouseX, double mouseY) {
      if (this.isMouseOverTemplatesList(mouseX, mouseY) && this.templatesRowH > 0) {
         int row = (int)((mouseY - this.templatesListY) / this.templatesRowH);
         if (row >= 0 && row < this.templatesVisibleRows) {
            int idx = this.templatesScrollRow + row;
            return idx >= 0 && idx < this.templates.size() ? idx : -1;
         } else {
            return -1;
         }
      } else {
         return -1;
      }
   }

   private WaypointTemplates.Template selectedTemplate() {
      return this.templatesSelectedIdx >= 0 && this.templatesSelectedIdx < this.templates.size() ? this.templates.get(this.templatesSelectedIdx) : null;
   }

   private void applySelectedTemplate() {
      WaypointTemplates.Template t = this.selectedTemplate();
      if (t != null) {
         if (wWaypointsClient.applyTemplate(t)) {
            String name = t.name != null ? t.name : "Template";
            this.showStatus(Component.literal("Template applied: " + name), ChatFormatting.GREEN);
         } else {
            this.showStatus(Component.literal("Cannot apply template: waypoints in the way"), ChatFormatting.RED);
         }
      }
   }

   private void renameSelectedTemplate() {
      WaypointTemplates.Template t = this.selectedTemplate();
      if (t != null && t.name != null && this.minecraft != null) {
         this.minecraft.setScreen(new TemplateRenameScreen(this, t.name, newName -> {
            if (newName != null && !newName.isBlank()) {
               WaypointTemplates.renameTemplate(t.name, newName);
            }
         }));
      }
   }

   private void editSelectedTemplateGroup() {
      WaypointTemplates.Template t = this.selectedTemplate();
      if (t != null && t.name != null && this.minecraft != null) {
         this.minecraft.setScreen(new TemplateGroupSettingsScreen(this, t.name, () -> {
            if (this.minecraft != null) {
               this.minecraft.setScreen(this);
            }
         }));
      }
   }

   private void deleteSelectedTemplate() {
      WaypointTemplates.Template t = this.selectedTemplate();
      if (t != null && t.name != null && this.minecraft != null) {
         this.minecraft.setScreen(new ConfirmScreen(confirmed -> {
            Minecraft mc = Minecraft.getInstance();
            if (confirmed) {
               WaypointTemplates.deleteTemplate(t.name);
               this.templatesSelectedIdx = -1;
            }

            if (mc != null) {
               mc.setScreen(this);
            }
         }, Component.literal("Delete template?"), Component.literal("This cannot be undone.")));
      }
   }

   private void openTemplatesContextMenu(int x, int y) {
      this.closeTemplatesContextMenu();
      if (this.selectedTemplate() != null) {
         this.templatesContextMenuOpen = true;
         this.templatesContextMenuX = x;
         this.templatesContextMenuY = y;
         this.templatesContextMenuActions.clear();
         this.templatesContextMenuActions.add(new WwSettingsScreen.TemplatesContextAction("Rename", false, this::renameSelectedTemplate));
         this.templatesContextMenuActions.add(new WwSettingsScreen.TemplatesContextAction("Edit", false, this::editSelectedTemplateGroup));
         this.templatesContextMenuActions.add(new WwSettingsScreen.TemplatesContextAction("Delete", true, this::deleteSelectedTemplate));
      }
   }

   private void closeTemplatesContextMenu() {
      this.templatesContextMenuOpen = false;
      this.templatesContextMenuActions.clear();
   }

   private int templatesContextMenuWidth() {
      int width = 0;

      for (WwSettingsScreen.TemplatesContextAction a : this.templatesContextMenuActions) {
         if (a != null) {
            width = Math.max(width, this.font.width(a.label));
         }
      }

      return Math.max(120, width + 16);
   }

   private int templatesContextMenuHeight() {
      int pad = 4;
      int rowH = 18;
      return pad * 2 + this.templatesContextMenuActions.size() * rowH;
   }

   private int templatesContextMenuLeft() {
      int width = this.templatesContextMenuWidth();
      int minX = this.templatesListX;
      int maxX = this.templatesListX + this.templatesListW - width;
      return Math.min(Math.max(this.templatesContextMenuX, minX), Math.max(minX, maxX));
   }

   private int templatesContextMenuTop() {
      int height = this.templatesContextMenuHeight();
      int bottom = this.templatesListY + this.templatesListH;
      int desiredTop = this.templatesContextMenuY;
      if (desiredTop + height > bottom) {
         desiredTop = this.templatesContextMenuY - height;
      }

      int minY = this.templatesListY;
      int maxY = bottom - height;
      return Math.min(Math.max(desiredTop, minY), Math.max(minY, maxY));
   }

   private int templatesIndexForDrag(double mouseY) {
      if (this.page == WwSettingsScreen.Page.TEMPLATES
         && this.templatesRowH > 0
         && this.templatesListW > 0
         && this.templatesListH > 0
         && !this.templates.isEmpty()) {
         int row = (int)((mouseY - this.templatesListY) / this.templatesRowH);
         row = Mth.clamp(row, 0, Math.max(0, this.templatesVisibleRows - 1));
         int idx = this.templatesScrollRow + row;
         return Mth.clamp(idx, 0, this.templates.size() - 1);
      } else {
         return -1;
      }
   }

   private void moveSelectedTemplateToIndex(int toIdx) {
      WaypointTemplates.Template t = this.selectedTemplate();
      if (t != null && t.name != null && !t.name.isBlank()) {
         int fromIdx = this.templatesSelectedIdx;
         toIdx = Mth.clamp(toIdx, 0, this.templates.size() - 1);
         if (fromIdx >= 0 && fromIdx < this.templates.size() && fromIdx != toIdx) {
            WaypointTemplates.moveTemplateToIndex(t.name, toIdx);
            ArrayList<WaypointTemplates.Template> next = new ArrayList<>(this.templates);
            WaypointTemplates.Template moved = next.remove(fromIdx);
            next.add(toIdx, moved);
            this.templates = next;
            this.templatesSelectedIdx = toIdx;
         }
      }
   }

   private void maybeAutoScrollTemplatesForDrag(double mouseY) {
      if (!this.templates.isEmpty() && this.templatesVisibleRows > 0) {
         int maxRow = Math.max(0, this.templates.size() - this.templatesVisibleRows);
         int edge = 10;
         if (mouseY <= this.templatesListY + edge && this.templatesScrollRow > 0) {
            this.templatesScrollRow = Math.max(0, this.templatesScrollRow - 1);
         } else if (mouseY >= this.templatesListY + this.templatesListH - edge && this.templatesScrollRow < maxRow) {
            this.templatesScrollRow = Math.min(maxRow, this.templatesScrollRow + 1);
         }
      }
   }

   private boolean isMouseOverTemplatesContextMenu(double mouseX, double mouseY) {
      if (this.templatesContextMenuOpen && !this.templatesContextMenuActions.isEmpty()) {
         int menuX = this.templatesContextMenuLeft();
         int menuY = this.templatesContextMenuTop();
         int width = this.templatesContextMenuWidth();
         int height = this.templatesContextMenuHeight();
         return mouseX >= menuX && mouseX <= menuX + width && mouseY >= menuY && mouseY <= menuY + height;
      } else {
         return false;
      }
   }

   private boolean handleTemplatesContextMenuClick(double mouseX, double mouseY) {
      if (!this.templatesContextMenuOpen || this.templatesContextMenuActions.isEmpty()) {
         return false;
      } else if (!this.isMouseOverTemplatesContextMenu(mouseX, mouseY)) {
         return false;
      } else {
         int rowH = 18;
         int pad = 4;
         int idx = (int)((mouseY - this.templatesContextMenuTop() - pad) / rowH);
         if (idx >= 0 && idx < this.templatesContextMenuActions.size()) {
            WwSettingsScreen.TemplatesContextAction action = this.templatesContextMenuActions.get(idx);
            if (action != null && action.action != null) {
               action.action.run();
            }

            this.closeTemplatesContextMenu();
            return true;
         } else {
            return true;
         }
      }
   }

   private void renderTemplatesContextMenu(GuiGraphics guiGraphics, int mouseX, int mouseY) {
      if (this.page == WwSettingsScreen.Page.TEMPLATES && this.templatesContextMenuOpen && !this.templatesContextMenuActions.isEmpty()) {
         int menuX = this.templatesContextMenuLeft();
         int menuY = this.templatesContextMenuTop();
         int width = this.templatesContextMenuWidth();
         int height = this.templatesContextMenuHeight();
         guiGraphics.fill(menuX, menuY, menuX + width, menuY + height, -535818224);
         guiGraphics.fill(menuX, menuY, menuX + width, menuY + 1, -11756801);
         guiGraphics.fill(menuX, menuY + height - 1, menuX + width, menuY + height, -11756801);
         int pad = 4;
         int rowH = 18;
         int rowY = menuY + pad;

         for (int i = 0; i < this.templatesContextMenuActions.size(); i++) {
            WwSettingsScreen.TemplatesContextAction action = this.templatesContextMenuActions.get(i);
            boolean hovered = mouseX >= menuX && mouseX <= menuX + width && mouseY >= rowY && mouseY <= rowY + rowH;
            if (hovered) {
               guiGraphics.fill(menuX + 1, rowY, menuX + width - 1, rowY + rowH, 709663487);
            }

            int color = action != null && action.destructive ? -2266261 : -1644826;
            String label = action != null ? action.label : "";
            guiGraphics.drawString(this.font, Component.literal(label), menuX + 8, rowY + 5, color, false);
            rowY += rowH;
         }
      }
   }

   private void renderTemplatesList(GuiGraphics guiGraphics, int mouseX, int mouseY) {
      if (this.templatesListW > 0 && this.templatesListH > 0) {
         guiGraphics.fill(
            this.templatesListX, this.templatesListY, this.templatesListX + this.templatesListW, this.templatesListY + this.templatesListH, 537923600
         );
         guiGraphics.renderOutline(this.templatesListX, this.templatesListY, this.templatesListW, this.templatesListH, 822083583);
         if (this.templates.isEmpty()) {
            guiGraphics.drawCenteredString(
               this.font,
               Component.literal("No templates yet"),
               this.templatesListX + this.templatesListW / 2,
               this.templatesListY + this.templatesListH / 2 - 4,
               -7364429
            );
         } else {
            int end = Math.min(this.templates.size(), this.templatesScrollRow + this.templatesVisibleRows);

            for (int i = this.templatesScrollRow; i < end; i++) {
               int rowY = this.templatesListY + (i - this.templatesScrollRow) * this.templatesRowH;
               boolean hovered = this.isMouseOverTemplatesList(mouseX, mouseY) && mouseY >= rowY && mouseY <= rowY + this.templatesRowH;
               boolean selected = i == this.templatesSelectedIdx;
               int bg = selected ? 573789032 : (hovered ? 536870911 : 0);
               if (bg != 0) {
                  guiGraphics.fill(this.templatesListX + 1, rowY, this.templatesListX + this.templatesListW - 1, rowY + this.templatesRowH, bg);
               }

               if (selected) {
                  guiGraphics.fill(this.templatesListX + 1, rowY, this.templatesListX + 3, rowY + this.templatesRowH, -11756801);
               }

               WaypointTemplates.Template t = this.templates.get(i);
               if (t != null) {
                  String iconId = t.group != null ? (t.group.iconId != null ? t.group.iconId : "minecraft:grass_block") : "minecraft:grass_block";
                  int iconX = this.templatesListX + 4;
                  int iconY = rowY + Math.max(2, (this.templatesRowH - 16) / 2);
                  WaypointIcons.renderIcon(guiGraphics, iconId, iconX, iconY);
                  int count = t.members != null ? t.members.size() : 0;
                  String name = t.name != null ? t.name : "Template";
                  String countText = count + " wp";
                  int countW = this.font.width(countText);
                  int textX = this.templatesListX + 26;
                  int textY = rowY + Math.max(2, (this.templatesRowH - 8) / 2);
                  int maxNameW = Math.max(0, this.templatesListW - 6 - countW - (textX - this.templatesListX) - 6);
                  String drawName = name;
                  if (this.font.width(name) > maxNameW && maxNameW > this.font.width("…")) {
                     drawName = this.font.plainSubstrByWidth(name, maxNameW - this.font.width("…")) + "…";
                  }

                  guiGraphics.drawString(this.font, Component.literal(drawName), textX, textY, -1381654, false);
                  guiGraphics.drawString(
                     this.font, Component.literal(countText), this.templatesListX + this.templatesListW - 6 - countW, textY, -7364429, false
                  );
               }
            }

            if (this.templates.size() > this.templatesVisibleRows) {
               int trackX = this.templatesListX + this.templatesListW - 3;
               int trackY0 = this.templatesListY + 1;
               int trackY1 = this.templatesListY + this.templatesListH - 1;
               int trackH = trackY1 - trackY0;
               int thumbH = Math.max(18, (int)Math.round((double)this.templatesVisibleRows / this.templates.size() * trackH));
               int maxRow = Math.max(1, this.templates.size() - this.templatesVisibleRows);
               int thumbY = trackY0 + (int)Math.round((double)this.templatesScrollRow / maxRow * (trackH - thumbH));
               guiGraphics.fill(trackX, trackY0, trackX + 2, trackY1, 1073741823);
               guiGraphics.fill(trackX, thumbY, trackX + 2, thumbY + thumbH, -1325400065);
            }
         }
      }
   }

   private void buildHoplitePage(int startY, int btnH, int rowGap) {
      int y = startY;
      WwConfig cfg = wWaypointsClient.getConfig();
      if (cfg != null) {
         y = this.addToggleRow(
            y, btnH, rowGap, "Enable Hoplite features", "Master switch for Hoplite-related waypoints and tagging.", () -> cfg.hopliteEnabled, v -> {
               cfg.hopliteEnabled = v;
               wWaypointsClient.saveConfig();
               this.scheduleDeferredRefresh();
            }, true
         );
         if (cfg.hopliteEnabled) {
            y = this.addHeader(y, "Auto supply drop");
            y = this.addToggleRowWithButton(
               y, btnH, rowGap, "Create waypoints", "Automatically creates supply drop waypoints.", () -> cfg.hopliteAutoSupplyDropWaypoints, v -> {
                  cfg.hopliteAutoSupplyDropWaypoints = v;
                  wWaypointsClient.saveConfig();
               }, true, "Configure", () -> {
                  if (this.minecraft != null) {
                     this.minecraft.setScreen(WwSettingsScreen.specialLabelStylist(this, HopliteAppearanceScreen.Kind.SUPPLY_DROP));
                  }
               }
            );
            y += 10;
            y = this.addHeader(y, "Auto pick");
            y = this.addToggleRowWithButton(
               y, btnH, rowGap, "Create waypoints", "Creates a waypoint when you auto-pick an item.", () -> cfg.hopliteAutoPickCreatesWaypoint, v -> {
                  cfg.hopliteAutoPickCreatesWaypoint = v;
                  wWaypointsClient.saveConfig();
               }, true, "Configure", () -> {
                  if (this.minecraft != null) {
                     this.minecraft.setScreen(WwSettingsScreen.specialLabelStylist(this, HopliteAppearanceScreen.Kind.AUTO_PICK));
                  }
               }
            );
         }
      }
   }

   private void buildHopliteExtrasPage(int startY, int btnH, int rowGap) {
      int y = startY;
      WwConfig cfg = wWaypointsClient.getConfig();
      if (cfg != null) {
         y = this.addToggleRowWithButton(
            y, btnH, rowGap, "Toggle Sneak Improvements", "Improvements to toggle sneak.", () -> cfg.toggleSneakImprovements, v -> {
               cfg.toggleSneakImprovements = v;
               wWaypointsClient.saveConfig();
            }, true, "Configure", () -> {
               if (this.minecraft != null) {
                  this.minecraft.setScreen(new ToggleSneakConfigScreen(this));
               }
            }
         );
         y = this.addToggleRowWithKeybindButton(
            y, btnH, rowGap, "Sign GUI popup", "When OFF, placing signs will not open the sign editor.", () -> cfg.signGuiPopup, v -> {
               cfg.signGuiPopup = v;
               wWaypointsClient.saveConfig();
            }, true, wWaypointsClient.getSignGuiPopupToggleKey()
         );
         y = this.addToggleRow(
            y,
            btnH,
            rowGap,
            "Show hidden potion effects (HUD)",
            "When ON, effects with hideParticles=true still show on the HUD.",
            () -> cfg.showHiddenPotionEffectsOnHud,
            v -> {
               cfg.showHiddenPotionEffectsOnHud = v;
               wWaypointsClient.saveConfig();
            },
            true
         );
      }
   }

   private void buildImportPage(int startY, int btnH, int rowGap) {
      int y = startY;
      boolean showWaypoints = this.searchIndexingMode || this.importSubTab == 0;
      boolean showSettings = this.searchIndexingMode || this.importSubTab == 1;
      if (showWaypoints) {
         y = this.addHeader(startY, "Waypoints");
         GlassyButton wwaypointsIo = new GlassyButton(0, 0, 10, btnH, Component.literal("Open"), () -> {
            if (this.minecraft != null) {
               this.minecraft.setScreen(new WwImportExportScreen(this));
            }
         });
         y = this.addSettingRow(y, btnH, rowGap, "Import / Export wWaypoints", "Import/export your wWaypoints data to .wwaypoint files or clipboard.", wwaypointsIo);
         this.putTip(wwaypointsIo, "Exports current world or all worlds.", "Imports from clipboard or file.");
         GlassyButton otherWorld = new GlassyButton(0, 0, 10, btnH, Component.literal("Open"), () -> {
            if (this.minecraft != null) {
               this.minecraft.setScreen(new WwImportFromWorldScreen(this));
            }
         });
         y = this.addSettingRow(y, btnH, rowGap, "Import From Another World", "Import waypoints from a different world/server into the current one.", otherWorld);
         GlassyButton xaeroImport = new GlassyButton(0, 0, 10, btnH, Component.literal("Open"), () -> {
            if (this.minecraft != null) {
               this.minecraft.setScreen(new XaeroImportScreen(this));
            }
         });
         y = this.addSettingRow(y, btnH, rowGap, "Import from Xaero's Minimap", "Imports Xaero minimap waypoints (xaero/minimap or mods/XaeroWaypoints).", xaeroImport);
         this.putTip(xaeroImport, "Read-only: does not modify Xaero files.");
      }

      if (showSettings) {
         if (showWaypoints) {
            y += 10;
         }

         y = this.addHeader(y, "Settings");
         GlassyButton exportSettings = new GlassyButton(0, 0, 10, btnH, Component.literal("Save"), this::exportConfigToFile);
         y = this.addSettingRow(y, btnH, rowGap, "Export settings", "Saves settings, defaults, pinned icons, and Waypoint Presets to a .wsettings file.", exportSettings);
         GlassyButton importSettings = new GlassyButton(0, 0, 10, btnH, Component.literal("Open"), this::importConfigFromFile);
         y = this.addSettingRow(y, btnH, rowGap, "Import settings", "Loads settings, defaults, pinned icons, and Waypoint Presets from a .wsettings file.", importSettings);
         y += 6;
         y = this.addHeader(y, "Reset");
         GlassyButton resetAllBtn = new GlassyButton(0, 0, 10, btnH, Component.literal("Reset All"), () -> {
            if (this.minecraft != null) {
               ConfirmScreen confirm = new ConfirmScreen(confirmed -> {
                  if (confirmed) {
                     wWaypointsClient.resetConfigToDefaults();
                  }

                  WwSettingsScreen next = new WwSettingsScreen(this.parent);
                  next.page = this.page;
                  this.minecraft.setScreen(next);
               }, Component.literal("Reset all settings to default?"), Component.literal("This cannot be undone."));
               this.minecraft.setScreen(confirm);
            }
         });
         y = this.addSettingRow(y, btnH, rowGap, "Reset All Settings", "Resets all wWaypoints settings to defaults.", resetAllBtn);
         this.putTip(resetAllBtn, "Resets all wWaypoints settings to defaults.");
      }
   }

   private void buildWaypointLabelStylistPage(int startY, int rowH, int rowGap) {
      this.buildLabelComposerPage(startY, rowH, rowGap);
   }

   private void syncActiveLabelPresetIntoConfig() {
      WwConfig cfg = wWaypointsClient.getConfig();
      if (cfg == null) return;
      LabelPresetStore.ensureLoaded();
      LabelPreset preset = null;
      if (cfg.activeLabelPresetId != null && !cfg.activeLabelPresetId.isBlank()) {
         preset = LabelPresetStore.findById(cfg.activeLabelPresetId);
      }
      if (preset == null) {
         preset = LabelPresetStore.defaultPreset();
      }
      if (preset != null) {
         cfg.activeLabelPresetId = preset.id;
      }
      this.activeLabelPreset = preset;
      if (preset != null) {
         if (preset.composition != null) {
            cfg.defaultLabelComposition = LabelCompositions.deepCopy(preset.composition);
         }
         if (preset.globals != null) {
            LabelGlobals.copy(preset.globals).applyToConfig(cfg);
         }
      }
   }

   private boolean resetActiveLabelPreset(WwConfig cfg) {
      if (cfg == null) return false;
      LabelPreset preset = this.activeLabelPreset;
      if (preset == null && cfg.activeLabelPresetId != null && !cfg.activeLabelPresetId.isBlank()) {
         preset = LabelPresetStore.findById(cfg.activeLabelPresetId);
      }
      if (preset == null) return false;

      LabelComposition oldComp = LabelCompositions.deepCopy(preset.composition);
      LabelGlobals oldGlobals = LabelGlobals.copy(preset.globals);
      LabelComposition sourceComp = this.resetSourceCompositionForPreset(preset);
      LabelGlobals sourceGlobals = this.resetSourceGlobalsForPreset(preset);
      if (sourceComp == null && sourceGlobals == null) return false;

      LabelPresetStore.resetPresetToOrigin(preset.id);
      preset = LabelPresetStore.findById(preset.id);
      this.activeLabelPreset = preset;
      if (sourceComp != null) {
         cfg.defaultLabelComposition = LabelCompositions.deepCopy(sourceComp);
      }
      if (sourceGlobals != null) {
         LabelGlobals.copy(sourceGlobals).applyToConfig(cfg);
      }
      if (preset != null) {
         cfg.activeLabelPresetId = preset.id;
         refreshPresetBackedWaypointCopies(preset.id, oldComp, preset.composition, oldGlobals);
      }
      this.composerResetCanvasView();
      this.saveAfterStylistChange();
      return true;
   }

   @Override
   public void onPresetLibraryClosed() {
      LabelPresetStore.ensureLoaded();
      if (this.detachedStylistActive()) {
         Waypoint waypoint = this.detachedStylistWaypoint;
         this.activeLabelPreset = waypoint != null && waypoint.hasSourcePresetId()
            ? LabelPresetStore.findById(waypoint.getSourcePresetId())
            : this.activeLabelPreset;
         return;
      }
      this.syncActiveLabelPresetIntoConfig();
   }

   @Override
   public void openPresetForEditing(String presetId) {
      WwConfig cfg = wWaypointsClient.getConfig();
      if (cfg != null && presetId != null && !presetId.isBlank()) {
         cfg.activeLabelPresetId = presetId;
         wWaypointsClient.saveConfig();
      }
      this.forceComposerStylist = true;
      this.stylistOpenAnimStartMs = System.currentTimeMillis();
      this.page = WwSettingsScreen.Page.WAYPOINTS_LABEL_STYLIST;
      this.contentScroll = 0;
      this.init();
   }

   private void prepareDetachedStylistConfig() {
      WwConfig cfg = wWaypointsClient.getConfig();
      Waypoint waypoint = this.detachedStylistWaypoint;
      if (cfg == null || waypoint == null) return;
      cfg.ensureLabelComposition();
      if (!this.detachedStylistConfigPrepared) {
         this.detachedOriginalDefaultComposition = LabelCompositions.deepCopy(cfg.defaultLabelComposition);
         this.detachedOriginalGlobals = LabelGlobals.fromConfig(cfg);
         this.detachedStylistConfigPrepared = true;
      }
      this.loadDetachedComposerStateFromWaypoint(cfg);
   }

   /** Refreshes the in-screen composer state from the current waypoint without re-snapshotting originals. */
   private void loadDetachedComposerStateFromWaypoint(WwConfig cfg) {
      Waypoint waypoint = this.detachedStylistWaypoint;
      if (cfg == null || waypoint == null) return;
      LabelComposition comp = waypoint.hasLabelComposition()
         ? waypoint.getLabelComposition()
         : LabelPresetStore.effectiveComposition(waypoint, cfg);
      if (comp == null) {
         comp = LabelCompositions.defaultComposition();
      }
      cfg.defaultLabelComposition = LabelCompositions.deepCopy(comp);
      LabelGlobals globals = waypoint.hasLabelGlobals()
         ? waypoint.getLabelGlobals()
         : LabelPresetStore.effectiveGlobals(waypoint);
      if (globals == null) {
         globals = this.detachedOriginalGlobals != null ? this.detachedOriginalGlobals : LabelGlobals.fromConfig(cfg);
      }
      LabelGlobals.copy(globals).applyToConfig(cfg);
      this.activeLabelPreset = waypoint.hasSourcePresetId() ? LabelPresetStore.findById(waypoint.getSourcePresetId()) : null;
   }

   /**
    * True if the waypoint's stored composition + globals exactly match its source preset (including
    * icon source). Used to decide whether the standalone-Stylist "Restore Preset" button is
    * actionable.
    */
   private boolean detachedWaypointMatchesPreset() {
      Waypoint waypoint = this.detachedStylistWaypoint;
      if (waypoint == null) return false;
      HopliteAppearanceScreen.Kind specialKind = this.detachedSpecialWaypointKind();
      if (specialKind != null) {
         LabelComposition comp = waypoint.hasLabelComposition() ? waypoint.getLabelComposition() : null;
         LabelGlobals globals = waypoint.hasLabelGlobals() ? waypoint.getLabelGlobals() : null;
         return LabelCompositions.equals(comp, this.specialPresetComposition(specialKind))
            && LabelGlobals.equals(globals, this.specialPresetGlobals(specialKind));
      }
      LabelPreset preset = waypoint.hasSourcePresetId() ? LabelPresetStore.findById(waypoint.getSourcePresetId()) : null;
      if (preset == null) return false;
      LabelComposition sourceComp = preset.composition;
      LabelGlobals sourceGlobals = preset.globals;
      LabelComposition wpComp = waypoint.hasLabelComposition() ? waypoint.getLabelComposition() : preset.composition;
      LabelGlobals wpGlobals = waypoint.hasLabelGlobals() ? waypoint.getLabelGlobals() : preset.globals;
      return LabelCompositions.equals(wpComp, sourceComp) && LabelGlobals.equals(wpGlobals, sourceGlobals);
   }

   private boolean detachedWaypointMatchesPresetIgnoringSourcedFields() {
      Waypoint waypoint = this.detachedStylistWaypoint;
      if (waypoint == null) return false;
      HopliteAppearanceScreen.Kind specialKind = this.detachedSpecialWaypointKind();
      if (specialKind != null) {
         LabelComposition comp = waypoint.hasLabelComposition() ? waypoint.getLabelComposition() : null;
         LabelGlobals globals = waypoint.hasLabelGlobals() ? waypoint.getLabelGlobals() : null;
         return LabelCompositions.equalsIgnoringSourcedFields(comp, this.specialPresetComposition(specialKind))
            && LabelGlobals.equals(globals, this.specialPresetGlobals(specialKind));
      }
      LabelPreset preset = waypoint.hasSourcePresetId() ? LabelPresetStore.findById(waypoint.getSourcePresetId()) : null;
      if (preset == null) return false;
      LabelComposition wpComp = waypoint.hasLabelComposition() ? waypoint.getLabelComposition() : preset.composition;
      LabelGlobals wpGlobals = waypoint.hasLabelGlobals() ? waypoint.getLabelGlobals() : preset.globals;
      return LabelCompositions.equalsIgnoringSourcedFields(wpComp, preset.composition) && LabelGlobals.equals(wpGlobals, preset.globals);
   }

   private boolean detachedWaypointElementMatchesPreset(String kind) {
      Waypoint waypoint = this.detachedStylistWaypoint;
      WwConfig cfg = wWaypointsClient.getConfig();
      if (waypoint == null || cfg == null || kind == null) return false;
      HopliteAppearanceScreen.Kind specialKind = this.detachedSpecialWaypointKind();
      if (specialKind != null) {
         LabelComposition presetComp = this.specialPresetComposition(specialKind);
         if (presetComp == null || cfg.defaultLabelComposition == null) return false;
         Object current = this.composerElementForKind(cfg.defaultLabelComposition, kind);
         Object source = this.composerElementForKind(presetComp, kind);
         return COMPOSER_UNDO_GSON.toJson(current).equals(COMPOSER_UNDO_GSON.toJson(source));
      }
      if (!waypoint.hasSourcePresetId()) return false;
      LabelPreset preset = LabelPresetStore.findById(waypoint.getSourcePresetId());
      if (preset == null || preset.composition == null || cfg.defaultLabelComposition == null) return false;
      Object current = this.composerElementForKind(cfg.defaultLabelComposition, kind);
      Object source = this.composerElementForKind(preset.composition, kind);
      return COMPOSER_UNDO_GSON.toJson(current).equals(COMPOSER_UNDO_GSON.toJson(source));
   }

   private LabelComposition resetSourceCompositionForPreset(LabelPreset preset) {
      return LabelPresetStore.originCompositionForPreset(preset);
   }

   private LabelGlobals resetSourceGlobalsForPreset(LabelPreset preset) {
      return LabelPresetStore.originGlobalsForPreset(preset);
   }

   private boolean detachedSelectionMatchesPreset() {
      if (this.composerSelection.isEmpty()) return this.detachedWaypointMatchesPreset();
      for (String kind : this.composerSelection) {
         if (!this.detachedWaypointElementMatchesPreset(kind)) return false;
      }
      return true;
   }

   private boolean primaryComposerSelectionMatchesPresetOrigin(LabelComposition comp) {
      LabelPreset preset = this.activeLabelPreset;
      if (preset == null || comp == null) {
         return false;
      }
      LabelComposition source = this.resetSourceCompositionForPreset(preset);
      if (source == null) {
         return false;
      }
      if (this.composerSelection.isEmpty()) {
         return LabelCompositions.equalsPresetOrigin(comp, source);
      }
      for (String kind : this.composerSelection) {
         Object current = this.composerElementForKind(comp, kind);
         Object origin = this.composerElementForKind(source, kind);
         if (!COMPOSER_UNDO_GSON.toJson(current).equals(COMPOSER_UNDO_GSON.toJson(origin))) {
            return false;
         }
      }
      return true;
   }

   private boolean primaryComposerGlobalsMatchPresetOrigin(WwConfig cfg) {
      LabelPreset preset = this.activeLabelPreset;
      if (preset == null || cfg == null) {
         return false;
      }
      LabelGlobals origin = this.resetSourceGlobalsForPreset(preset);
      if (origin == null) {
         return false;
      }
      return LabelGlobals.equals(this.currentLabelGlobalsSnapshot(cfg), origin);
   }

   private boolean primaryComposerPresetMatchesResetSource(WwConfig cfg, LabelComposition comp) {
      LabelPreset preset = this.activeLabelPreset;
      if (preset == null || cfg == null) {
         return false;
      }
      LabelComposition originComp = this.resetSourceCompositionForPreset(preset);
      LabelGlobals originGlobals = this.resetSourceGlobalsForPreset(preset);
      boolean compositionMatches = originComp == null || LabelCompositions.equalsPresetOrigin(comp, originComp);
      boolean globalsMatches = originGlobals == null || LabelGlobals.equals(this.currentLabelGlobalsSnapshot(cfg), originGlobals);
      return compositionMatches && globalsMatches;
   }

   private void refreshComposerPresetActionButtons(WwConfig cfg, LabelComposition comp) {
      if (this.composerPresetResetButton == null && this.composerApplyPresetButton == null) {
         return;
      }
      boolean hasSelectionForReset = !this.composerSelection.isEmpty();
      boolean detachedMode = this.detachedStylistActive();
      boolean detachedPresetCustomized = detachedMode && !hasSelectionForReset && !this.detachedWaypointMatchesPresetIgnoringSourcedFields();
      if (this.composerApplyPresetButton != null) {
         this.composerApplyPresetButton.active = detachedMode
            && !hasSelectionForReset
            && !this.specialStylistActive()
            && this.detachedStylistWaypoint != null
            && this.detachedStylistWaypoint.hasSourcePresetId()
            && detachedPresetCustomized;
      }
      if (this.composerPresetResetButton == null) {
         return;
      }
      if (detachedMode) {
         this.composerPresetResetButton.active = this.detachedStylistWaypoint != null
            && (this.specialStylistActive() || this.detachedStylistWaypoint.hasSourcePresetId())
            && (hasSelectionForReset ? !this.detachedSelectionMatchesPreset() : detachedPresetCustomized);
      } else if (hasSelectionForReset) {
         this.composerPresetResetButton.active = this.activeLabelPreset != null
            && this.activeLabelPreset.isBuiltIn()
            && !this.primaryComposerSelectionMatchesPresetOrigin(comp);
      } else {
         this.composerPresetResetButton.active = this.activeLabelPreset != null && !this.primaryComposerPresetMatchesResetSource(cfg, comp);
      }
   }

   private String detachedWaypointName() {
      Waypoint waypoint = this.detachedStylistWaypoint;
      if (this.specialStylistActive()) {
         WwConfig.HopliteAppearance a = this.specialAppearance(this.specialStylistKind);
         return a != null && a.waypointName != null ? a.waypointName : "";
      }
      String name = waypoint != null ? waypoint.getName() : null;
      return name != null ? name : "";
   }

   private void setDetachedWaypointName(String raw) {
      Waypoint waypoint = this.detachedStylistWaypoint;
      if (waypoint == null) return;
      String next = raw != null ? raw : "";
      if (this.specialStylistActive()) {
         WwConfig.HopliteAppearance a = this.specialAppearance(this.specialStylistKind);
         if (a != null) {
            a.waypointName = next;
            waypoint.setName(this.specialPreviewName(this.specialStylistKind, next));
            wWaypointsClient.saveConfig();
            if (this.detachedStylistOnSave != null) {
               this.detachedStylistOnSave.run();
            }
         }
         return;
      }
      if (!next.equals(waypoint.getName())) {
         waypoint.setName(next);
         if (!this.specialStylistActive()) {
            wWaypointsClient.saveWaypoints();
         }
         if (this.detachedStylistOnSave != null) {
            this.detachedStylistOnSave.run();
         }
      }
   }

   private String specialPreviewName(HopliteAppearanceScreen.Kind kind, String template) {
      String value = template != null && !template.isBlank() ? template : switch (kind) {
         case AUTO_PICK -> "AutoPick";
         case DEATH -> "\u2620 <status> Death";
         case SUPPLY_DROP -> "Supply Drop <#>";
      };
      if (kind == HopliteAppearanceScreen.Kind.DEATH) {
         value = value.replace("<status>", "Latest").replace("<#>", "1");
      } else if (kind == HopliteAppearanceScreen.Kind.SUPPLY_DROP) {
         value = value.replace("<#>", "1");
      }
      return value;
   }

   private void applyDetachedWaypointPreset(LabelPreset preset) {
      Waypoint waypoint = this.detachedStylistWaypoint;
      WwConfig cfg = wWaypointsClient.getConfig();
      if (waypoint == null || preset == null || cfg == null) return;
      waypoint.setSourcePresetId(preset.id);
      waypoint.setLabelComposition(LabelCompositions.deepCopy(preset.composition));
      waypoint.setLabelGlobals(LabelGlobals.copy(preset.globals));
      waypoint.setLabelType(Waypoint.LabelType.STYLIST);
      waypoint.setDisplayMode(preset.blockRender ? Waypoint.DisplayMode.BOTH : Waypoint.DisplayMode.LABEL_ONLY);
      wWaypointsClient.saveWaypoints();
      if (this.detachedStylistOnSave != null) {
         this.detachedStylistOnSave.run();
      }
      this.loadDetachedComposerStateFromWaypoint(cfg);
      this.composerUndoStack.clear();
      this.composerRedoStack.clear();
      this.composerUndoBaseline = null;
      this.composerUndoBaselineKey = "";
      this.init();
   }

   private boolean applyDetachedWaypointChangesToPreset(WwConfig cfg, LabelComposition comp) {
      Waypoint waypoint = this.detachedStylistWaypoint;
      if (waypoint == null || cfg == null || comp == null || !waypoint.hasSourcePresetId()) return false;
      LabelPreset preset = LabelPresetStore.findById(waypoint.getSourcePresetId());
      if (preset == null) return false;
      LabelComposition oldComp = LabelCompositions.deepCopy(preset.composition);
      LabelGlobals oldGlobals = LabelGlobals.copy(preset.globals);
      LabelGlobals newGlobals = LabelGlobals.fromConfig(cfg);
      LabelComposition presetComp = LabelCompositions.copyWithSourcedFieldsFrom(comp, oldComp);
      if (LabelCompositions.equals(presetComp, oldComp) && LabelGlobals.equals(newGlobals, oldGlobals)) {
         return false;
      }
      if (!LabelPresetStore.updatePreset(preset.id, presetComp, newGlobals)) {
         return false;
      }
      this.activeLabelPreset = LabelPresetStore.findById(preset.id);
      refreshPresetBackedWaypointCopies(preset.id, oldComp, presetComp, oldGlobals);
      waypoint.setSourcePresetId(preset.id);
      waypoint.clearLabelComposition();
      waypoint.clearLabelGlobals();
      waypoint.setLabelType(Waypoint.LabelType.STYLIST);
      wWaypointsClient.saveWaypoints();
      if (this.detachedStylistOnSave != null) {
         this.detachedStylistOnSave.run();
      }
      this.loadDetachedComposerStateFromWaypoint(cfg);
      this.composerUndoStack.clear();
      this.composerRedoStack.clear();
      this.composerUndoBaseline = null;
      this.composerUndoBaselineKey = "";
      this.composerResetCanvasView();
      return true;
   }

   private boolean restoreDetachedWaypointElementFromPreset(WwConfig cfg, LabelComposition comp, String kind) {
      Waypoint waypoint = this.detachedStylistWaypoint;
      if (waypoint == null || comp == null || kind == null) return false;
      LabelComposition presetComp;
      HopliteAppearanceScreen.Kind specialKind = this.detachedSpecialWaypointKind();
      if (specialKind != null) {
         presetComp = this.specialPresetComposition(specialKind);
      } else {
         if (!waypoint.hasSourcePresetId()) return false;
         LabelPreset preset = LabelPresetStore.findById(waypoint.getSourcePresetId());
         if (preset == null || preset.composition == null) return false;
         presetComp = LabelCompositions.deepCopy(preset.composition);
      }
      switch (kind) {
         case "icon" -> comp.icon = presetComp.icon;
         case "text" -> comp.text = presetComp.text;
         case "distance" -> comp.distance = presetComp.distance;
         case "shape" -> comp.shape = presetComp.shape;
         default -> {
            return false;
         }
      }
      this.composerSave(cfg, comp);
      return true;
   }

   private void persistDetachedWaypointStyle(WwConfig cfg, LabelComposition comp) {
      Waypoint waypoint = this.detachedStylistWaypoint;
      if (waypoint == null || comp == null) return;
      waypoint.setLabelComposition(LabelCompositions.deepCopy(comp));
      waypoint.setLabelGlobals(LabelGlobals.fromConfig(cfg));
      waypoint.setLabelType(Waypoint.LabelType.STYLIST);
      waypoint.setDisplayMode(waypoint.getDisplayMode() != null && waypoint.getDisplayMode().includesBlock() ? Waypoint.DisplayMode.BOTH : Waypoint.DisplayMode.LABEL_ONLY);
      if (this.specialStylistActive()) {
         if (this.detachedStylistOnSave != null) {
            this.detachedStylistOnSave.run();
         }
         return;
      }
      wWaypointsClient.saveWaypoints();
      if (this.detachedStylistOnSave != null) {
         this.detachedStylistOnSave.run();
      }
   }

   private void restoreDetachedStylistConfig() {
      if (!this.detachedStylistConfigPrepared) return;
      WwConfig cfg = wWaypointsClient.getConfig();
      if (cfg != null) {
         cfg.defaultLabelComposition = LabelCompositions.deepCopy(this.detachedOriginalDefaultComposition);
         if (this.detachedOriginalGlobals != null) {
            LabelGlobals.copy(this.detachedOriginalGlobals).applyToConfig(cfg);
         }
      }
      this.detachedStylistConfigPrepared = false;
   }

   private LabelGlobals currentLabelGlobalsSnapshot(WwConfig cfg) {
      return LabelGlobals.fromConfig(cfg);
   }

   private void persistActiveLabelPreset(WwConfig cfg, LabelComposition comp) {
      if (cfg == null || comp == null) return;
      LabelPreset preset = this.activeLabelPreset;
      if (preset == null && cfg.activeLabelPresetId != null && !cfg.activeLabelPresetId.isBlank()) {
         preset = LabelPresetStore.findById(cfg.activeLabelPresetId);
      }
      if (preset != null) {
         LabelComposition oldComp = LabelCompositions.deepCopy(preset.composition);
         LabelGlobals oldGlobals = LabelGlobals.copy(preset.globals);
         LabelPresetStore.updatePreset(preset.id, comp, currentLabelGlobalsSnapshot(cfg));
         this.activeLabelPreset = LabelPresetStore.findById(preset.id);
         refreshPresetBackedWaypointCopies(preset.id, oldComp, comp, oldGlobals);
      }
   }

   /**
    * After a preset is saved, any waypoint that points to this preset and whose stored composition
    * still exactly matches the OLD preset is by definition uncustomized — clear its baked copy so
    * lazy resolution picks up the new preset on next render.
    */
   private static void refreshPresetBackedWaypointCopies(String presetId, LabelComposition oldComp, LabelComposition newComp, LabelGlobals oldGlobals) {
      if (presetId == null || wWaypointsClient.waypointManager == null) return;
      boolean changed = false;
      for (Waypoint wp : wWaypointsClient.waypointManager.getInternal()) {
         if (wp == null || !presetId.equals(wp.getSourcePresetId())) continue;
         LabelComposition wpComp = wp.hasLabelComposition() ? wp.getLabelComposition() : oldComp;
         if (LabelCompositions.equalsIgnoringSourcedFields(wpComp, oldComp)) {
            wp.setLabelComposition(LabelCompositions.copyWithSourcedFieldsFrom(newComp, wpComp));
            changed = true;
         }
         if (wp.hasLabelGlobals() && LabelGlobals.equals(wp.getLabelGlobals(), oldGlobals)) {
            wp.clearLabelGlobals();
            changed = true;
         }
      }
      if (changed) wWaypointsClient.saveWaypoints();
   }

   private void buildLabelPresetBar(WwConfig cfg, int x, int y, int w, int h) {
      LabelPresetStore.ensureLoaded();
      java.util.List<LabelPreset> presets = LabelPresetStore.visiblePresets();
      LabelPreset preset = this.activeLabelPreset;
      // Composer panels render their frame 6px outside the logical panel bounds.
      int barX = x - 6;
      int barW = w + 12;
      int manageW = Math.min(260, Math.max(210, Math.round(w * 0.28F)));
      int gap = 8;
      int selectorW = Math.max(140, barW - manageW - gap);
      int selectorX = barX;
      int manageX = barX + barW - manageW;

      if (this.composerPresetRenameActive && preset != null) {
         this.composerPresetRenameBox = new WwSettingsScreen.OffsetEditBox(this.font, selectorX, y, selectorW, h, Component.literal("Preset name"), 2)
            .withGlassyChrome()
            .withCompactChrome();
         this.composerPresetRenameBox.setMaxLength(64);
         this.composerPresetRenameBox.setBordered(false);
         this.composerPresetRenameBox.setValue(preset.name != null ? preset.name : "");
         this.composerPresetRenameBox.setResponder(v -> {
            LabelPreset current = this.activeLabelPreset;
            String n = v != null ? v.trim() : "";
            if (current != null && !n.isEmpty() && !n.equals(current.name)) {
               LabelPresetStore.renamePreset(current.id, n);
               current.name = n;
            }
         });
         this.addRenderableWidget(this.composerPresetRenameBox);
         this.composerPresetRenameBox.setFocused(true);
         this.setFocused(this.composerPresetRenameBox);
         this.composerPresetRenameBox.moveCursorToEnd(false);
         this.composerPresetRenameBox.setHighlightPos(0);
      } else {
         this.composerPresetRenameBox = null;
         GlassyDropdown<LabelPreset> presetDropdown = new GlassyDropdown<>(
            selectorX, y, selectorW, h,
            presets,
            preset,
            LabelPresetStore::displayName,
            p -> {
               if (p == null) return;
               cfg.activeLabelPresetId = p.id;
               wWaypointsClient.saveConfig();
               this.minecraft.setScreen(reopenCurrentPage());
            }
         );
         presetDropdown.active = !presets.isEmpty();
         if (preset != null) {
            presetDropdown.onHeaderDoubleClick(() -> {
               this.composerPresetRenameActive = true;
               this.init();
            });
         }
         this.addRenderableWidget(presetDropdown);
      }

      GlassyButton library = new GlassyButton(manageX, y, manageW, h, Component.literal("← Back to List"), () -> {
         this.forceComposerStylist = false;
         this.page = WwSettingsScreen.Page.WAYPOINTS_LABEL_STYLIST;
         this.contentScroll = 0;
         this.init();
      });
      this.putTip(library, "Return to Waypoint Presets");
      this.addRenderableWidget(library);
   }

   private void buildDetachedLabelPresetBar(WwConfig cfg, int x, int y, int w, int h) {
      LabelPresetStore.ensureLoaded();
      java.util.List<LabelPreset> presets = LabelPresetStore.visiblePresets();
      Waypoint waypoint = this.detachedStylistWaypoint;
      LabelPreset preset = waypoint != null && waypoint.hasSourcePresetId() ? LabelPresetStore.findById(waypoint.getSourcePresetId()) : this.activeLabelPreset;
      this.activeLabelPreset = preset;
      int barX = x - 6;
      int barW = w + 12;
      int manageW = Math.min(260, Math.max(210, Math.round(w * 0.28F)));
      int gap = 8;
      int selectorW = Math.max(140, barW - manageW - gap);
      int selectorX = barX;
      int manageX = barX + barW - manageW;
      boolean waypointCustomized = waypoint != null && preset != null && !this.detachedWaypointMatchesPreset();
      Function<LabelPreset, String> detachedPresetLabel = p -> {
         String label = LabelPresetStore.displayName(p);
         return waypointCustomized && p != null && preset != null && p.id.equals(preset.id) ? label + " [Customized]" : label;
      };

      GlassyDropdown<LabelPreset> presetDropdown = new GlassyDropdown<>(
         selectorX, y, selectorW, h,
         presets,
         preset,
         detachedPresetLabel,
         p -> {
            if (p != null) {
               this.applyDetachedWaypointPreset(p);
            }
         }
      );
      presetDropdown.active = !presets.isEmpty();
      this.addRenderableWidget(presetDropdown);

      GlassyButton library = new GlassyButton(manageX, y, manageW, h, Component.literal("Manage Presets"), () -> {
         this.minecraft.setScreen(new PresetLibraryScreen(this));
      });
      this.addRenderableWidget(library);
   }

   private void composerExitPresetRename(boolean commit) {
      if (!this.composerPresetRenameActive) return;
      if (!commit && this.composerPresetRenameBox != null && this.activeLabelPreset != null) {
         // Cancel: revert to last-committed name. (Responder writes live so we'd need to remember old name; for simplicity, leave whatever was typed.)
      }
      this.composerPresetRenameActive = false;
      this.composerPresetRenameBox = null;
      this.init();
   }

   private void buildLabelComposerPage(int startY, int rowH, int rowGap) {
      WwConfig cfg = wWaypointsClient.getConfig();
      this.composerPropsTitle = "";
      this.composerPropsTitleIcon = null;
      this.composerPresetResetButton = null;
      this.composerApplyPresetButton = null;
      if (cfg != null) {
         this.composerRowH = rowH;
         this.composerRowGap = rowGap;
         cfg.ensureLabelComposition();
         if (cfg.defaultLabelComposition == null) {
            cfg.defaultLabelComposition = LabelCompositions.defaultComposition();
         }

         this.restoreStylistPreviewColorFromConfig(cfg);
         this.composerEnsureAllElements(cfg);
         LabelComposition comp = cfg.defaultLabelComposition;
         this.composerEnsureSelection(comp);
         if (this.searchIndexingMode) {
            this.buildLabelComposerSearchIndex();
         } else {
            int outerX = this.panelLeft + 10;
            int outerW = Math.max(1, this.panelRight - this.panelLeft - 20);
            int outerGap = 12;
            int presetBarY = startY;
            int areaY;
            if (this.specialStylistActive()) {
               areaY = startY + 10;
            } else if (this.detachedStylistActive()) {
               HopliteAppearanceScreen.Kind specialKind = this.detachedSpecialWaypointKind();
               if (specialKind != null) {
                  this.buildSpecialLabelPresetBar(specialKind, outerX, presetBarY, outerW, Math.max(18, rowH));
               } else {
                  this.buildDetachedLabelPresetBar(cfg, outerX, presetBarY, outerW, Math.max(18, rowH));
               }
               areaY = startY + Math.max(18, rowH) + 10;
            } else {
               this.buildLabelPresetBar(cfg, outerX, presetBarY, outerW, Math.max(18, rowH));
               areaY = startY + Math.max(18, rowH) + 10;
            }
            int areaH = Math.max(120, this.contentBottom - areaY);
            int layersW = Math.min(160, Math.max(130, Math.round(outerW * 0.18F)));
            int propsW = Math.min(260, Math.max(210, Math.round(outerW * 0.28F)));
            int canvasW = Math.max(160, outerW - layersW - propsW - outerGap * 2);
            this.composerPalettePanelX = outerX;
            this.composerPalettePanelY = areaY;
            this.composerPalettePanelW = 0;
            this.composerPalettePanelH = 0;
            this.composerLayersPanelX = outerX;
            this.composerLayersPanelY = areaY;
            this.composerLayersPanelW = layersW;
            this.composerLayersPanelH = areaH;
            this.composerCanvasX = this.composerLayersPanelX + this.composerLayersPanelW + outerGap;
            this.composerCanvasY = areaY;
            this.composerCanvasW = canvasW;
            this.composerCanvasH = areaH;
            this.composerPropsPanelX = this.composerCanvasX + this.composerCanvasW + outerGap;
            this.composerPropsPanelY = areaY;
            this.composerPropsPanelW = propsW;
            this.composerPropsPanelH = areaH;
            this.composerPropsScrollTop = this.composerPropsPanelY + 74;
            this.composerPropsScrollBottom = this.composerPropsPanelY + this.composerPropsPanelH - Math.max(16, rowH) - 32;
            this.composerPropsScrollContentBottom = this.composerPropsScrollTop;
            this.composerSetRect(this.composerPreviewColorSwatchRect, 0, 0, 0, 0);
            this.composerSetRect(this.composerPreviewColorHexRect, 0, 0, 0, 0);
            this.composerSetRect(this.composerPreviewColorOverlayRect, 0, 0, 0, 0);
            int chkH = Math.max(16, this.composerRowH);
            int chkY = 0;
            int labelW = 0;
            int toggleX = 0;
            this.composerPreviewDistIdx = 1;
            chkH = this.composerPropsPanelY + 28;
            if (this.composerSelection.isEmpty()) {
               this.composerPropsTitle = "Global";
               this.composerPropsTitleIcon = NAV_GLOBAL_ICON;
               this.composerPropsTitleX = this.composerPropsPanelX + 8;
               this.composerPropsTitleY = chkH;
               this.composerPropsTitleW = this.composerPropsPanelW - 16;
               chkH += 42;
               if (this.detachedStylistActive()) {
                  WwSettingsScreen.OffsetEditBox waypointName = new WwSettingsScreen.OffsetEditBox(this.font, 0, 0, 10, rowH, Component.literal("Waypoint Name"), 0)
                     .withGlassyChrome()
                     .withCompactChrome();
                  waypointName.setMaxLength(64);
                  waypointName.setBordered(false);
                  waypointName.setHint(Component.literal("Waypoint"));
                  waypointName.setValue(this.detachedWaypointName());
                  waypointName.setCursorPosition(0);
                  waypointName.setHighlightPos(0);
                  waypointName.setResponder(this::setDetachedWaypointName);
                  String nameHint = this.specialStylistActive()
                     ? switch (this.specialStylistKind) {
                        case DEATH -> "Death-only inserts: <status> becomes Latest/Old, <#> becomes the death number.";
                        case SUPPLY_DROP -> "Supply-drop insert: <#> becomes the supply drop number.";
                        default -> null;
                     }
                     : null;
                  chkH = this.composerAddControlRow(chkH, rowH, rowGap, "Waypoint Name", nameHint, waypointName);
               }
               if (this.composerHasPreviewColorUsers(comp)) {
                  labelW = this.composerPropsPanelX + 8;
                  toggleX = this.composerPropsPanelW - 16;
                  final int pickerX = labelW;
                  final int pickerW = toggleX;
                  final int pickerGap = 6;
                  final int hueW = 12;
                  final int swatchSize = Math.max(14, rowH - 2);
                  final int hexH = rowH;
                  final int svSize = Math.min(Math.max(80, pickerW - hueW - pickerGap - 24), 128);
                  final int pickerInnerW = svSize + pickerGap + hueW;
                  final int svOffsetX = Math.max(0, (pickerW - pickerInnerW) / 2);
                  final int hueOffsetX = svOffsetX + svSize + pickerGap;
                  final int overlayPad = 8;
                  final int overlayW = pickerInnerW + overlayPad * 2;
                  final int overlayH = svSize + overlayPad * 2;
                  this.addRowText(chkH, this.detachedStylistActive() ? "Waypoint Color" : "Preview Color", null, this.composerPropsPanelX + 8, this.composerPropsPanelW - 16, 12);
                  chkH += 14;
                  final long animStart = this.composerColorPreviewAnimMs;
                  final boolean animExpanding = this.composerColorPreviewAnimExpanding;
                  final boolean pickerOpen = this.composerPreviewColorPickerOpen;
                  final boolean pickerVisible = pickerOpen || (!animExpanding && System.currentTimeMillis() - animStart < 180L);
                  final EditBox[] previewHexBox = new EditBox[1];
                  int hexBoxY = chkH;
                  int swatchX = pickerX + svOffsetX;
                  int swatchY = hexBoxY + Math.max(0, (hexH - swatchSize) / 2);
                  this.composerSetRect(this.composerPreviewColorSwatchRect, swatchX, swatchY, swatchSize, swatchSize);
                  this.addRenderableWidget(new AbstractWidget(swatchX, swatchY, swatchSize, swatchSize, Component.empty()) {
                     protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
                        int rgb = ColorUtil.hsvToRgb(
                           WwSettingsScreen.this.stylistPreviewHueDeg,
                           WwSettingsScreen.this.stylistPreviewS,
                           WwSettingsScreen.this.stylistPreviewV
                        ) & 0xFFFFFF;
                        g.fill(this.getX(), this.getY(), this.getX() + this.getWidth(), this.getY() + this.getHeight(), 0xFF000000 | rgb);
                        g.renderOutline(this.getX(), this.getY(), this.getWidth(), this.getHeight(), 0x80FFFFFF);
                     }

                     public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
                        if (event != null && this.active && this.visible && event.button() == 0 && this.isMouseOver(event.x(), event.y())) {
                           if (WwSettingsScreen.this.composerPreviewColorPickerOpen) {
                              WwSettingsScreen.this.composerClosePreviewColorPicker();
                           } else {
                              WwSettingsScreen.this.composerOpenPreviewColorPicker();
                           }
                           return true;
                        }
                        return false;
                     }

                     protected void updateWidgetNarration(NarrationElementOutput out) {
                     }
                  });
                  EditBox hexBox = new EditBox(
                     this.font,
                     swatchX + swatchSize + pickerGap,
                     hexBoxY,
                     Math.max(60, pickerInnerW - swatchSize - pickerGap),
                     hexH,
                     Component.literal("Preview Hex")
                  );
                  this.composerSetRect(this.composerPreviewColorHexRect, hexBox.getX(), hexBox.getY(), hexBox.getWidth(), hexBox.getHeight());
                  hexBox.setHint(Component.literal("#RRGGBB"));
                  hexBox.setMaxLength(7);
                  hexBox.setFilter(HexColorText::isValidEdit);
                  this.composerSetPreviewHexValue(hexBox);
                  hexBox.setResponder(v -> {
                     Integer parsed = WwSettingsScreen.parsePreviewRgb(v);
                     if (parsed != null) {
                        WwSettingsScreen.this.composerSetPreviewRgb(parsed);
                     }
                  });
                  previewHexBox[0] = hexBox;
                  this.addRenderableWidget(hexBox);
                  if (pickerVisible) {
                     int overlayX = Math.min(
                        Math.max(this.composerPropsPanelX + 8, swatchX - overlayPad),
                        this.composerPropsPanelX + this.composerPropsPanelW - overlayW - 8
                     );
                     int overlayY = Math.min(hexBoxY + hexH + 4, this.composerPropsPanelY + this.composerPropsPanelH - overlayH - 10);
                     overlayY = Math.max(this.composerPropsPanelY + 38, overlayY);
                     this.composerSetRect(this.composerPreviewColorOverlayRect, overlayX, overlayY, overlayW, overlayH);
                     this.addRenderableWidget(
                        new AbstractWidget(overlayX, overlayY, overlayW, overlayH, Component.empty()) {
                           private boolean draggingSv = false;
                           private boolean draggingHue = false;

                           protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
                              long elapsed = animExpanding ? Math.max(0L, System.currentTimeMillis() - animStart) : 200L;
                              if (!animExpanding) {
                                 elapsed = Math.max(0L, System.currentTimeMillis() - animStart);
                              }
                              float progress = !WwAnimations.enabled() ? 1.0F : Math.min(1.0F, (float)elapsed / 180.0F);
                              float openEased = 1.0F - (float)Math.pow(1.0F - (double)progress, 3.0);
                              float eased = animExpanding ? openEased : (1.0F - openEased);
                              if (eased <= 0.01F) {
                                 return;
                              }
                              int bx = this.getX();
                              int by = this.getY() - Math.round((1.0F - eased) * 6.0F);
                              int alpha = Mth.clamp(Math.round(232.0F * eased), 0, 232);
                              int svX = bx + overlayPad;
                              int svY = by + overlayPad;
                              int hueX = svX + svSize + pickerGap;
                              g.fill(bx - 2, by - 2, bx + overlayW + 2, by + overlayH + 2, Math.round(96.0F * eased) << 24);
                              g.fill(bx, by, bx + overlayW, by + overlayH, alpha << 24 | 0x101416);
                              g.renderOutline(bx, by, overlayW, overlayH, Math.round(255.0F * eased) << 24 | 0x4DA3FF);
                              int hueRgb = ColorUtil.hsvToRgb(WwSettingsScreen.this.stylistPreviewHueDeg, 1.0F, 1.0F) & 0xFFFFFF;
                              g.fill(svX, svY, svX + svSize, svY + svSize, 0xFF000000 | hueRgb);
                              int strips = Math.min(64, svSize);
                              int stripW = Math.max(1, svSize / strips);
                              for (int i = 0; i < strips; i++) {
                                 int x0 = svX + i * stripW;
                                 int x1 = i == strips - 1 ? svX + svSize : Math.min(svX + svSize, x0 + stripW);
                                 float t = strips <= 1 ? 1.0F : (float)i / (strips - 1);
                                 int a = Mth.clamp(Math.round(255.0F * (1.0F - t)), 0, 255);
                                 g.fill(x0, svY, x1, svY + svSize, (a << 24) | 0xFFFFFF);
                              }
                              g.fillGradient(svX, svY, svX + svSize, svY + svSize, 0, 0xFF000000);
                              g.renderOutline(svX, svY, svSize, svSize, 0xA0808080);
                              int selX = svX + Math.round(Mth.clamp(WwSettingsScreen.this.stylistPreviewS, 0.0F, 1.0F) * (svSize - 1));
                              int selY = svY + Math.round(Mth.clamp(1.0F - WwSettingsScreen.this.stylistPreviewV, 0.0F, 1.0F) * (svSize - 1));
                              g.fill(selX - 3, selY - 3, selX + 4, selY + 4, 0xFFFFFFFF);
                              g.fill(selX - 2, selY - 2, selX + 3, selY + 3, 0xFF000000);
                              for (int i = 0; i < svSize; i++) {
                                 float hueDeg = (float)i / Math.max(1, svSize - 1) * 360.0F;
                                 int rgb = ColorUtil.hsvToRgb(hueDeg, 1.0F, 1.0F) & 0xFFFFFF;
                                 g.fill(hueX, svY + i, hueX + hueW, svY + i + 1, 0xFF000000 | rgb);
                              }
                              g.renderOutline(hueX, svY, hueW, svSize, 0xA0808080);
                              int hueSelY = svY + Math.round(Mth.clamp(WwSettingsScreen.this.stylistPreviewHueDeg / 360.0F, 0.0F, 1.0F) * (svSize - 1));
                              g.fill(hueX - 2, hueSelY - 1, hueX + hueW + 2, hueSelY + 2, 0xFFFFFFFF);
                              g.fill(hueX - 1, hueSelY, hueX + hueW + 1, hueSelY + 1, 0xFF000000);
                           }

                           private void applyMouse(double mx, double my) {
                              int svX = this.getX() + overlayPad;
                              int svY = this.getY() + overlayPad;
                              if (this.draggingSv) {
                                 WwSettingsScreen.this.stylistPreviewS = (float)Mth.clamp((mx - svX) / Math.max(1, svSize), 0.0, 1.0);
                                 WwSettingsScreen.this.stylistPreviewV = 1.0F - (float)Mth.clamp((my - svY) / Math.max(1, svSize), 0.0, 1.0);
                              } else if (this.draggingHue) {
                                 WwSettingsScreen.this.stylistPreviewHueDeg = (float)Mth.clamp((my - svY) / Math.max(1, svSize - 1), 0.0, 1.0) * 360.0F;
                              }
                              WwSettingsScreen.this.stylistOnPreviewColorChanged();
                              WwSettingsScreen.this.composerSetPreviewHexValue(previewHexBox[0]);
                           }

                           public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
                              if (!WwSettingsScreen.this.composerPreviewColorPickerOpen) {
                                 return false;
                              }
                              if (event != null && this.active && this.visible && event.button() == 0 && this.isMouseOver(event.x(), event.y())) {
                                 int svX = this.getX() + overlayPad;
                                 int svY = this.getY() + overlayPad;
                                 int hueX = svX + svSize + pickerGap;
                                 if (event.x() >= hueX && event.x() < hueX + hueW && event.y() >= svY && event.y() < svY + svSize) {
                                    this.draggingHue = true;
                                 } else if (event.x() >= svX && event.x() < svX + svSize && event.y() >= svY && event.y() < svY + svSize) {
                                    this.draggingSv = true;
                                 }
                                 this.applyMouse(event.x(), event.y());
                                 return true;
                              }
                              WwSettingsScreen.this.composerClosePreviewColorPicker();
                              return false;
                           }

                           public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dragX, double dragY) {
                              if (event != null && event.button() == 0 && (this.draggingSv || this.draggingHue)) {
                                 this.applyMouse(event.x(), event.y());
                                 return true;
                              }
                              return false;
                           }

                           public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
                              if (event != null && event.button() == 0) {
                                 this.draggingSv = false;
                                 this.draggingHue = false;
                              }
                              return false;
                           }

                           public void setFocused(boolean focused) {
                              super.setFocused(false);
                           }

                           protected void updateWidgetNarration(NarrationElementOutput out) {
                           }
                        }
                     );
                  }
                  chkH += hexH + rowGap;
               }

               if (this.specialStylistActive()) {
                  chkH += 8;
                  chkH = this.composerAddSectionHeader(chkH, "Properties");
                  if (this.specialStylistKind == HopliteAppearanceScreen.Kind.DEATH) {
                     chkH = this.composerAddControlRow(
                        chkH,
                        rowH,
                        rowGap,
                        "Max limit",
                        null,
                        new GlassyIntSlider(
                           0,
                           0,
                           10,
                           rowH,
                           () -> {
                              WwConfig c = wWaypointsClient.getConfig();
                              return c != null ? c.deathWaypointLimit : 8;
                           },
                           v -> {
                              WwConfig c = wWaypointsClient.getConfig();
                              if (c == null) return;
                              c.deathWaypointLimit = v;
                              wWaypointsClient.saveConfig();
                              wWaypointsClient.enforceDeathWaypointLimitNow();
                           },
                           1,
                           32,
                           1,
                           v -> Component.literal(Integer.toString(v)),
                           8
                        )
                     );
                  }
                  chkH = this.composerAddControlRow(
                     chkH,
                     rowH,
                     rowGap,
                     "Delete on arrival",
                     null,
                     new WwSettingsScreen.ComposerSquareToggle(0, 0, rowH, rowH, () -> {
                        WwConfig c = wWaypointsClient.getConfig();
                        if (c == null) return true;
                        return switch (this.specialStylistKind) {
                           case AUTO_PICK -> c.hopliteAutoPickDeleteOnArrivalDefault == null || c.hopliteAutoPickDeleteOnArrivalDefault;
                           case DEATH -> c.deathWaypointDeleteOnArrivalDefault == null || c.deathWaypointDeleteOnArrivalDefault;
                           case SUPPLY_DROP -> c.hopliteSupplyDropDeleteOnArrivalDefault == null || c.hopliteSupplyDropDeleteOnArrivalDefault;
                        };
                     }, v -> {
                        WwConfig c = wWaypointsClient.getConfig();
                        if (c == null) return;
                        switch (this.specialStylistKind) {
                           case AUTO_PICK -> c.hopliteAutoPickDeleteOnArrivalDefault = v;
                           case DEATH -> c.deathWaypointDeleteOnArrivalDefault = v;
                           case SUPPLY_DROP -> c.hopliteSupplyDropDeleteOnArrivalDefault = v;
                        }
                        wWaypointsClient.saveConfig();
                     })
                  );
               } else if (this.detachedStylistActive() && this.detachedWaypointSupportsDeleteOnArrival()) {
                  chkH += 8;
                  chkH = this.composerAddSectionHeader(chkH, "Properties");
                  chkH = this.composerAddControlRow(
                     chkH,
                     rowH,
                     rowGap,
                     "Delete on arrival",
                     null,
                     new WwSettingsScreen.ComposerSquareToggle(0, 0, rowH, rowH, this::detachedWaypointDeleteOnArrival, this::setDetachedWaypointDeleteOnArrival)
                  );
               }

               chkH += 8;
               chkH = this.composerAddSectionHeader(chkH, "Label");
               chkH = this.composerAddControlRow(
                  chkH, rowH, rowGap, "Label height", null, new WwSettingsScreen.RangedFloatSlider(0, 0, 10, rowH, () -> cfg.labelEyeOffset, v -> {
                     cfg.labelEyeOffset = v;
                     this.composerSave(cfg, comp);
                  }, COMPOSER_LABEL_HEIGHT_MIN_BLOCKS, COMPOSER_LABEL_HEIGHT_MAX_BLOCKS, 0.1F, v -> Component.literal(String.format(Locale.ROOT, "%.1f blocks", v)), COMPOSER_DEFAULT_LABEL_HEIGHT_BLOCKS, true)
               );
               chkH += 8;
               chkH = this.composerAddControlRow(
                  chkH,
                  rowH,
                  rowGap,
                  "Fade Range (Blocks)",
                  null,
                  new GlassyRangeSlider(
                     0,
                     0,
                     10,
                     rowH,
                     0.0F,
                     10.0F,
                     0.1F,
                     2.0F,
                     () -> cfg.labelFadeStartBlocks != null ? cfg.labelFadeStartBlocks : 0.0F,
                     () -> cfg.labelFadeEndBlocks != null ? cfg.labelFadeEndBlocks : 0.0F,
                     (start, end) -> {
                        cfg.labelFadeStartBlocks = start;
                        cfg.labelFadeEndBlocks = end;
                        this.composerSave(cfg, comp);
                     },
                     () -> Component.literal(
                        String.format(
                           Locale.ROOT,
                           "%.1f → %.1f blocks",
                           cfg.labelFadeStartBlocks != null ? cfg.labelFadeStartBlocks : 0.0F,
                           cfg.labelFadeEndBlocks != null ? cfg.labelFadeEndBlocks : 0.0F
                        )
                     )
                  )
               );
               chkH += 8;
               chkH = this.composerAddSectionHeader(chkH, "Centering");
               chkH = this.composerAddControlRow(
                  chkH, rowH, rowGap, "Always Center X", null, new WwSettingsScreen.ComposerSquareToggle(0, 0, rowH, rowH, () -> cfg.labelStylistAlwaysCenterHorizontally, v -> {
                     cfg.labelStylistAlwaysCenterHorizontally = v;
                     if (v) {
                        this.composerCenterAllElementKindsX(cfg, comp);
                     }
                     this.composerSave(cfg, comp);
                     this.composerComputeElementRects(cfg, comp);
                  })
               );
               chkH = this.composerAddControlRow(
                  chkH, rowH, rowGap, "Center When Done", null, new WwSettingsScreen.ComposerSquareToggle(0, 0, rowH, rowH, () -> cfg.labelStylistCenterWhenDone, v -> {
                     cfg.labelStylistCenterWhenDone = v;
                     this.composerSave(cfg, comp);
                  })
               );
            } else if (this.composerSelection.size() >= 2) {
               chkY = this.composerSelection.size();
               this.addRowText(chkH, chkY + " selected", null, this.composerPropsPanelX + 8, this.composerPropsPanelW - 16, 20);
               chkH += 28;
               this.composerComputeElementRects(cfg, comp);
               float[] multiScaleCapturedScale = new float[4];
               float[] multiScaleCapturedScaleY = new float[4];
               float[] multiScaleCapturedOffX = new float[4];
               float[] multiScaleCapturedOffY = new float[4];
               float[] multiScaleCapturedWorldX = new float[4];
               float[] multiScaleCapturedWorldY = new float[4];
               double[] multiScaleCenterWorld = new double[]{0.0, 0.0};
               float[] multiScaleV = new float[]{1.0F};
               Runnable recaptureMultiScale = () -> {
                  this.composerComputeElementRects(cfg, comp);
                  Map<String, Float> natY = this.composerNaturalYWorld(cfg, comp);
                  float[] b = this.composerSelectionBoundsF();
                  float previewScale = Math.max(0.01F, this.composerPreviewScale(cfg));
                  if (b != null) {
                     multiScaleCenterWorld[0] = (b[0] + b[2] * 0.5F - this.composerCanvasViewCenterX()) / previewScale;
                     multiScaleCenterWorld[1] = (b[1] + b[3] * 0.5F - this.composerCanvasViewCenterY(cfg)) / previewScale;
                  }
                  for (int _si = 0; _si < 4; _si++) {
                     String _sk = this.composerKindForIndex(_si);
                     Object _any = this.composerElementForKind(comp, _sk);
                     multiScaleCapturedScale[_si] = _any != null ? this.composerElementScale(_any) : 1.0F;
                     multiScaleCapturedScaleY[_si] = _any != null ? this.composerElementScaleY(_any) : 1.0F;
                     multiScaleCapturedOffX[_si] = _any != null ? this.composerOffsetX(_any) : 0.0F;
                     multiScaleCapturedOffY[_si] = _any != null ? this.composerOffsetY(_any) : 0.0F;
                     Float ny = natY.get(_sk);
                     multiScaleCapturedWorldX[_si] = comp.groupOffsetX + multiScaleCapturedOffX[_si];
                     multiScaleCapturedWorldY[_si] = (ny != null ? ny : 0.0F) + comp.groupOffsetY + multiScaleCapturedOffY[_si];
                  }
                  multiScaleV[0] = 1.0F;
               };
               recaptureMultiScale.run();

               WwSettingsScreen.RangedFloatSlider scaleAllSlider = new WwSettingsScreen.RangedFloatSlider(
                  0, 0, 10, rowH, () -> multiScaleV[0], v -> {
                     multiScaleV[0] = v;
                     float effV = v;
                     for (int i = 0; i < 4; i++) {
                        String kk = this.composerKindForIndex(i);
                        if (!this.composerSelection.contains(kk)) continue;
                        float cs = Math.max(1.0E-4F, multiScaleCapturedScale[i]);
                        effV = Math.min(effV, COMPOSER_ELEMENT_SCALE_MAX / cs);
                        effV = Math.max(effV, COMPOSER_ELEMENT_SCALE_MIN / cs);
                     }
                     final float fV = effV;
                     this.composerApplySelectionScaleFromSnapshot(
                        cfg,
                        comp,
                        this.composerSelection,
                        multiScaleCapturedScale,
                        multiScaleCapturedScaleY,
                        multiScaleCapturedWorldX,
                        multiScaleCapturedWorldY,
                        multiScaleCenterWorld[0],
                        multiScaleCenterWorld[1],
                        fV
                     );
                     this.composerSave(cfg, comp);
                  }, COMPOSER_ELEMENT_SCALE_MIN, COMPOSER_ELEMENT_SCALE_MAX, 0.05F, v -> Component.literal(String.format(Locale.ROOT, "×%.2f", v)), 1.0F
               ).withLifecycle(recaptureMultiScale, () -> {
                  this.composerSave(cfg, comp);
                  recaptureMultiScale.run();
               });
               chkH = this.composerAddControlRow(chkH, rowH, rowGap, "Scale all", null, scaleAllSlider);
               GlassyButton reflow = new GlassyButton(0, 0, 10, rowH, Component.literal("Reset transforms"), () -> {
                  for (String k : this.composerSelection) {
                     Object el = this.composerElementForKind(comp, k);
                     if (el != null) {
                        this.composerSetOffsets(el, 0.0F, 0.0F);
                        this.composerSetElementScale(el, 1.0F);
                     }
                  }

                  this.composerSave(cfg, comp);
               });
               chkH = this.composerAddControlRow(chkH, rowH, rowGap, "Reset", null, reflow);
            } else {
               Object selected = this.composerElementForKind(comp, this.composerSelectedKind);
               if (selected != null) {
                  ElementStyle style = this.composerStyle(selected);
                  this.composerPropsTitle = this.composerKindLabel(this.composerSelectedKind);
                  this.composerPropsTitleIcon = this.composerLayerIcon(this.composerSelectedKind);
                  this.composerPropsTitleX = this.composerPropsPanelX + 8;
                  this.composerPropsTitleY = chkH;
                  this.composerPropsTitleW = this.composerPropsPanelW - 16;
                  chkH += 42;
                  if (!this.composerIsVisible(comp, this.composerSelectedKind)) {
                     chkH = this.composerAddDisabledLayerNotice(chkH, rowH, rowGap, cfg, comp, this.composerSelectedKind);
                  } else {
                  boolean isShape = selected instanceof ShapeElement;
                  if (!isShape) {
                     chkH = this.composerAddControlRow(
                        chkH,
                        rowH,
                        rowGap,
                        "Scale",
                        null,
                        new WwSettingsScreen.RangedFloatSlider(0, 0, 10, rowH, () -> this.composerElementScale(selected), v -> {
                           this.composerMutatePreservingCenters(cfg, comp, () -> this.composerSetElementScale(selected, v));
                           this.composerSave(cfg, comp);
                        }, COMPOSER_ELEMENT_SCALE_MIN, COMPOSER_ELEMENT_SCALE_MAX, 0.05F, v -> Component.literal(String.format(Locale.ROOT, "%.2f", v)), 1.0F)
                     );
                     if (selected instanceof TextElement) {
                        boolean detachedText = this.detachedStylistActive();
                        WwSettingsScreen.OffsetEditBox defaultText = new WwSettingsScreen.OffsetEditBox(this.font, 0, 0, 10, rowH, Component.literal(detachedText ? "Waypoint Name" : "Default Text"), 0)
                           .withGlassyChrome()
                           .withCompactChrome();
                        defaultText.setMaxLength(64);
                        defaultText.setBordered(false);
                        defaultText.setHint(Component.literal(detachedText ? "Waypoint" : "wWaypoint"));
                        defaultText.setValue(detachedText ? this.detachedWaypointName() : this.composerDefaultTextFieldValue(cfg));
                        defaultText.setCursorPosition(0);
                        defaultText.setHighlightPos(0);
                        defaultText.setResponder(v -> {
                           if (detachedText) {
                              this.setDetachedWaypointName(v);
                           } else {
                              this.composerDefaultTextDraft = sanitizeDefaultNameInput(v);
                              cfg.labelTextDefaultName = this.composerDefaultTextDraft;
                              this.composerSave(cfg, comp);
                           }
                        });
                        chkH = this.composerAddControlRow(chkH, rowH, rowGap, detachedText ? "Waypoint Name" : "Default Text", null, defaultText);
                        chkH = this.composerAddControlRow(chkH, rowH, rowGap, "Text Shadow", null, new WwSettingsScreen.ComposerSquareToggle(0, 0, rowH, rowH, () -> style.shadowEnabled, v -> {
                           style.shadowEnabled = v;
                           if (v) {
                              style.shadowOpacityPercent = 70;
                           }
                           this.composerSave(cfg, comp);
                        }));
                     }
                     if (selected instanceof IconElement icon) {
                        chkH = this.composerAddIconTextAndSourceControls(chkH, rowH, rowGap, cfg, comp, icon, style);
                     }
                      chkH += 4;
                      chkH = this.composerAddSectionHeader(chkH, "Element options");
                      chkH += 4;
                      String backgroundDisclosureKey = this.composerDisclosureKey(this.composerSelectedKind, "background");
                      chkH = this.composerAddLeadControlRow(
                        chkH, rowH, rowGap, "Background", null, new WwSettingsScreen.ComposerSquareToggle(0, 0, rowH, rowH, () -> style.backgroundEnabled, v -> {
                           this.composerStartDisclosureAnimation(backgroundDisclosureKey, v);
                           this.composerMutatePreservingCenters(cfg, comp, () -> style.backgroundEnabled = v);
                           this.composerSave(cfg, comp);
                           this.init();
                        })
                      );
                      float backgroundProgress = this.composerDisclosureProgress(backgroundDisclosureKey, style.backgroundEnabled);
                      if (style.backgroundEnabled || backgroundProgress > 0.001F) {
                        int groupStart = chkH;
                        this.composerBeginDisclosureGroup(backgroundDisclosureKey);
                        chkH = this.composerAddControlRow(
                           chkH, rowH, rowGap, "Use waypoint color", null, new WwSettingsScreen.ComposerSquareToggle(0, 0, rowH, rowH, () -> style.coloredFill, v -> {
                              style.coloredFill = v;
                              this.composerColorPreviewAnimMs = System.currentTimeMillis();
                              this.composerSave(cfg, comp);
                              this.init();
                           })
                        );
                        chkH = this.composerAddControlRow(
                           chkH, rowH, rowGap, "BG Opacity", null, new WwSettingsScreen.PercentSlider(0, 0, 10, rowH, () -> style.opacityPercent, v -> {
                              style.opacityPercent = v;
                              this.composerSave(cfg, comp);
                           }, v -> Component.literal(v + "%"), 50)
                        );
                        chkH = this.composerAddControlRow(
                           chkH, rowH, rowGap, "Padding (%)", null, new WwSettingsScreen.PercentSlider(0, 0, 10, rowH, () -> style.paddingPercent, v -> {
                              this.composerMutatePreservingCenters(cfg, comp, () -> style.paddingPercent = v);
                              this.composerSave(cfg, comp);
                           }, v -> Component.literal(v + "%"), 10)
                        );
                        chkH = this.composerEndDisclosureGroup(backgroundDisclosureKey, groupStart, chkH, style.backgroundEnabled);
                      }
                      chkH += 8;
                      chkH = this.composerAddSectionHeader(chkH, "Outline");
                      String outlineDisclosureKey = this.composerDisclosureKey(this.composerSelectedKind, "outline");
                      chkH = this.composerAddLeadControlRow(chkH, rowH, rowGap, "Outline", null, new WwSettingsScreen.ComposerSquareToggle(0, 0, rowH, rowH, () -> style.outlineEnabled, v -> {
                        this.composerStartDisclosureAnimation(outlineDisclosureKey, v);
                        this.composerMutatePreservingCenters(cfg, comp, () -> style.outlineEnabled = v);
                        this.composerSave(cfg, comp);
                        this.init();
                      }));
                      float outlineProgress = this.composerDisclosureProgress(outlineDisclosureKey, style.outlineEnabled);
                      if (style.outlineEnabled || outlineProgress > 0.001F) {
                        int groupStart = chkH;
                        this.composerBeginDisclosureGroup(outlineDisclosureKey);
                        chkH = this.composerAddControlRow(chkH, rowH, rowGap, "Use waypoint color", null, new WwSettingsScreen.ComposerSquareToggle(0, 0, rowH, rowH, () -> style.coloredOutline, v -> {
                           style.coloredOutline = v;
                           this.composerColorPreviewAnimMs = System.currentTimeMillis();
                           this.composerSave(cfg, comp);
                           this.init();
                        }));
                        chkH = this.composerAddControlRow(
                           chkH,
                           rowH,
                           rowGap,
                           "Outline Thickness",
                           null,
                        new WwSettingsScreen.PercentSlider(0, 0, 10, rowH, () -> Mth.clamp(style.outlineThicknessPercent, 0, 100), v -> {
                              this.composerMutatePreservingCenters(cfg, comp, () -> style.outlineThicknessPercent = Mth.clamp(v, 0, 100));
                              this.composerSave(cfg, comp);
                           }, v -> Component.literal(v + "%"), 50)
                        );
                        chkH = this.composerEndDisclosureGroup(outlineDisclosureKey, groupStart, chkH, style.outlineEnabled);
                      }
                     if (!(selected instanceof TextElement) && !(selected instanceof IconElement)) {
                        chkH += 6;
                        chkH = this.composerAddSectionHeader(chkH, "Text");
                        chkH = this.composerAddControlRow(chkH, rowH, rowGap, "Text Shadow", null, new WwSettingsScreen.ComposerSquareToggle(0, 0, rowH, rowH, () -> style.shadowEnabled, v -> {
                           style.shadowEnabled = v;
                           if (v) {
                              style.shadowOpacityPercent = 70;
                           }
                           this.composerSave(cfg, comp);
                        }));
                        if (selected instanceof DistanceElement distance) {
                           chkH = this.composerAddControlRow(chkH, rowH, rowGap, "Shorten Distance", null, new WwSettingsScreen.ComposerSquareToggle(0, 0, rowH, rowH, () -> distance.shortenDistance, v -> {
                              distance.shortenDistance = v != null && v;
                              this.composerSave(cfg, comp);
                           }));
                        }
                     }
                  }

                  if (selected instanceof ShapeElement shape) {
                     chkH = this.composerAddSectionHeader(chkH, "Shape");
                     chkH = this.composerAddControlRow(
                        chkH, rowH, rowGap, "Type", null,
                        new GlassyDropdown<>(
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
                              this.composerMutatePreservingCenters(cfg, comp, () -> shape.type = t != null ? t : ShapeElement.Type.SQUARE);
                              this.composerSave(cfg, comp);
                           }
                        )
                     );
                     boolean inferredUniformScale = Math.abs(shape.scaleX - shape.scaleY) < 0.001F;
                     boolean uniformScale = this.composerShapeUniformScaleByKind.getOrDefault(this.composerSelectedKind, inferredUniformScale);
                     String shapeScaleDisclosureKey = this.composerDisclosureKey(this.composerSelectedKind, "shape-scale-axis");
                     chkH = this.composerAddControlRow(
                        chkH, rowH, rowGap, "Uniform Scale", null,
                        new WwSettingsScreen.ComposerSquareToggle(0, 0, rowH, rowH, () -> uniformScale, v -> {
                           this.composerShapeUniformScaleByKind.put(this.composerSelectedKind, v);
                           this.composerStartDisclosureAnimation(shapeScaleDisclosureKey, !v);
                           if (v) {
                              this.composerMutatePreservingCenters(cfg, comp, () -> shape.scaleY = shape.scaleX);
                              this.composerSave(cfg, comp);
                           }
                           this.init();
                        })
                     );
                     chkH = this.composerAddControlRow(
                        chkH, rowH, rowGap, "Scale X", null,
                        new WwSettingsScreen.RangedFloatSlider(0, 0, 10, rowH, () -> shape.scaleX, v -> {
                           float next = Mth.clamp(v, COMPOSER_ELEMENT_SCALE_MIN, COMPOSER_ELEMENT_SCALE_MAX);
                           this.composerMutatePreservingCenters(cfg, comp, () -> {
                              shape.scaleX = next;
                              if (uniformScale) {
                                 shape.scaleY = next;
                              }
                           });
                           this.composerSave(cfg, comp);
                        }, COMPOSER_ELEMENT_SCALE_MIN, COMPOSER_ELEMENT_SCALE_MAX, 0.05F, v -> Component.literal(String.format(Locale.ROOT, "%.2f", v)), 1.0F)
                     );
                     float shapeScaleProgress = this.composerDisclosureProgress(shapeScaleDisclosureKey, !uniformScale);
                     if (!uniformScale || shapeScaleProgress > 0.001F) {
                        int groupStart = chkH;
                        this.composerBeginDisclosureGroup(shapeScaleDisclosureKey);
                        chkH = this.composerAddControlRow(
                           chkH, rowH, rowGap, "Scale Y", null,
                           new WwSettingsScreen.RangedFloatSlider(0, 0, 10, rowH, () -> shape.scaleY, v -> {
                              this.composerMutatePreservingCenters(cfg, comp, () -> {
                                 shape.scaleY = Mth.clamp(v, COMPOSER_ELEMENT_SCALE_MIN, COMPOSER_ELEMENT_SCALE_MAX);
                              });
                              this.composerSave(cfg, comp);
                           }, COMPOSER_ELEMENT_SCALE_MIN, COMPOSER_ELEMENT_SCALE_MAX, 0.05F, v -> Component.literal(String.format(Locale.ROOT, "%.2f", v)), 1.0F)
                        );
                        chkH = this.composerEndDisclosureGroup(shapeScaleDisclosureKey, groupStart, chkH, !uniformScale);
                     }
                     chkH = this.composerAddControlRow(
                        chkH, rowH, rowGap, "Rotate", null,
                        new GlassyTextureButton(0, 0, 10, rowH, Component.literal("Rotate 90 degrees"), () -> ROTATE_ICON, 16, 2, () -> {
                           this.composerMutatePreservingCenters(cfg, comp, () -> shape.rotationDeg = ((shape.rotationDeg + 90) % 360 + 360) % 360);
                           this.composerSave(cfg, comp);
                        }).withAccentSquare()
                     );
                     chkH += 6;
                     chkH = this.composerAddSectionHeader(chkH, "Fill");
                     chkH = this.composerAddControlRow(
                        chkH, rowH, rowGap, "Use waypoint color", null, new WwSettingsScreen.ComposerSquareToggle(0, 0, rowH, rowH, () -> shape.coloredFill, v -> {
                           shape.coloredFill = v;
                           this.composerColorPreviewAnimMs = System.currentTimeMillis();
                           this.composerSave(cfg, comp);
                           this.init();
                        })
                     );
                     chkH = this.composerAddControlRow(
                        chkH, rowH, rowGap, "Fill opacity", null,
                        new WwSettingsScreen.PercentSlider(0, 0, 10, rowH, () -> shape.fillOpacityPercent, v -> {
                           shape.fillOpacityPercent = v;
                           this.composerSave(cfg, comp);
                        }, v -> Component.literal(v + "%"), 50)
                     );
                     chkH += 8;
                     chkH = this.composerAddSectionHeader(chkH, "Outline");
                     String shapeOutlineDisclosureKey = this.composerDisclosureKey(this.composerSelectedKind, "shape-outline");
                     chkH = this.composerAddLeadControlRow(
                        chkH, rowH, rowGap, "Outline", null,
                        new WwSettingsScreen.ComposerSquareToggle(0, 0, rowH, rowH, () -> shape.outlineEnabled, v -> {
                           this.composerStartDisclosureAnimation(shapeOutlineDisclosureKey, v);
                           this.composerMutatePreservingCenters(cfg, comp, () -> shape.outlineEnabled = v);
                           this.composerSave(cfg, comp);
                           this.init();
                        })
                     );
                     float shapeOutlineProgress = this.composerDisclosureProgress(shapeOutlineDisclosureKey, shape.outlineEnabled);
                     if (shape.outlineEnabled || shapeOutlineProgress > 0.001F) {
                        int groupStart = chkH;
                        this.composerBeginDisclosureGroup(shapeOutlineDisclosureKey);
                        chkH = this.composerAddControlRow(
                           chkH, rowH, rowGap, "Use waypoint color", null, new WwSettingsScreen.ComposerSquareToggle(0, 0, rowH, rowH, () -> shape.coloredOutline, v -> {
                              shape.coloredOutline = v;
                              this.composerColorPreviewAnimMs = System.currentTimeMillis();
                              this.composerSave(cfg, comp);
                              this.init();
                           })
                        );
                        chkH = this.composerAddSectionHeader(chkH, "Outline options");
                        chkH = this.composerAddControlRow(
                           chkH, rowH, rowGap, "Outline opacity", null,
                           new WwSettingsScreen.PercentSlider(0, 0, 10, rowH, () -> shape.outlineOpacityPercent, v -> {
                              shape.outlineOpacityPercent = v;
                              this.composerSave(cfg, comp);
                           }, v -> Component.literal(v + "%"), 100)
                        );
                        chkH = this.composerAddControlRow(
                           chkH, rowH, rowGap, "Outline Thickness", null,
                           new WwSettingsScreen.PercentSlider(0, 0, 10, rowH, () -> shape.outlineThicknessPercent, v -> {
                              this.composerMutatePreservingCenters(cfg, comp, () -> shape.outlineThicknessPercent = v);
                              this.composerSave(cfg, comp);
                           }, v -> Component.literal(v + "%"), 50)
                        );
                        chkH = this.composerEndDisclosureGroup(shapeOutlineDisclosureKey, groupStart, chkH, shape.outlineEnabled);
                     }
                  }
                  chkH = this.composerAddVisibilityRules(chkH, rowH, rowGap, cfg, comp, selected);
                  }
               }
            }

            final boolean hasSelectionForReset = !this.composerSelection.isEmpty();
            final boolean detachedMode = this.detachedStylistActive();
            final boolean detachedPresetCustomized = detachedMode && !hasSelectionForReset && !this.detachedWaypointMatchesPresetIgnoringSourcedFields();
            int resetPropW = Math.min(240, this.composerPropsPanelW - 16);
            int resetPropX = this.composerPropsPanelX + (this.composerPropsPanelW - resetPropW) / 2;
            int resetPropY = this.composerPropsPanelY + this.composerPropsPanelH - rowH - 8;
            String resetPropLabel;
            if (detachedMode && !hasSelectionForReset) {
               resetPropLabel = "Restore Preset";
            } else if (detachedMode && this.composerSelection.size() == 1) {
               resetPropLabel = "Restore " + this.composerKindLabel(this.composerSelection.iterator().next()) + " Properties";
            } else if (detachedMode) {
               resetPropLabel = "Restore Selected Properties";
            } else if (!hasSelectionForReset) {
               resetPropLabel = "Reset Preset";
            } else if (this.composerSelection.size() == 1) {
               resetPropLabel = "Reset " + this.composerKindLabel(this.composerSelection.iterator().next()) + " Properties";
            } else {
               resetPropLabel = "Reset Selected Properties";
            }
            Runnable resetPropsAction;
            if (detachedMode) {
               resetPropsAction = () -> {
                  Waypoint w = this.detachedStylistWaypoint;
                  if (w == null) return;
                  if (hasSelectionForReset) {
                     boolean changed = false;
                     for (String kind : this.composerSelection) {
                        changed |= this.restoreDetachedWaypointElementFromPreset(cfg, comp, kind);
                     }
                     if (changed) {
                        this.init();
                     }
                  } else {
                     HopliteAppearanceScreen.Kind specialKind = this.detachedSpecialWaypointKind();
                     if (specialKind != null) {
                        if (this.specialStylistActive()) {
                           WwConfig.HopliteAppearance defaults = this.defaultSpecialAppearance(specialKind);
                           WwConfig.HopliteAppearance target = this.specialAppearance(specialKind);
                           this.copySpecialAppearanceInto(defaults, target);
                           w.setName(this.specialPreviewName(specialKind, target != null ? target.waypointName : ""));
                           w.setColor(target != null ? target.fixedColorRgb : w.getColor());
                           w.setDisplayMode(target != null && target.displayMode != null ? target.displayMode : Waypoint.DisplayMode.LABEL_ONLY);
                           w.setShowDistanceOverride(target == null || target.showDistance);
                        }
                        w.clearSourcePresetId();
                        w.setLabelComposition(this.specialPresetComposition(specialKind));
                        w.setLabelGlobals(this.specialPresetGlobals(specialKind));
                        w.setLabelType(Waypoint.LabelType.STYLIST);
                     } else {
                        LabelPreset preset = w.hasSourcePresetId() ? LabelPresetStore.findById(w.getSourcePresetId()) : null;
                        if (preset != null) {
                           w.clearLabelComposition();
                           w.clearLabelGlobals();
                           w.setLabelType(Waypoint.LabelType.STYLIST);
                           wWaypointsClient.saveWaypoints();
                        }
                     }
                     if (this.detachedStylistOnSave != null) {
                        this.detachedStylistOnSave.run();
                     }
                     this.composerResetCanvasView();
                     this.loadDetachedComposerStateFromWaypoint(cfg);
                     this.init();
                  }
               };
            } else {
               resetPropsAction = () -> {
                  if (hasSelectionForReset) {
                     for (String kind : this.composerSelection) {
                        if (!this.composerResetElementFromPresetOrigin(comp, kind)) {
                           this.composerResetElement(comp, kind);
                        }
                     }
                  } else {
                     this.resetActiveLabelPreset(cfg);
                     this.init();
                     return;
                  }
                  this.composerSave(cfg, comp);
                  this.init();
               };
            }
            if (detachedMode && !hasSelectionForReset && !this.specialStylistActive()) {
               int applyY = resetPropY - rowH - 6;
               AbstractWidget applyPresetBtn = new WwSettingsScreen.ComposerResetButton(
                  resetPropX,
                  applyY,
                  resetPropW,
                  rowH,
                  Component.literal("Apply Changes to Preset"),
                  () -> {
                     if (this.applyDetachedWaypointChangesToPreset(cfg, comp)) {
                        this.init();
                     }
                  },
                  true,
                  APPLY_TO_ALL_ICON
               );
               applyPresetBtn.active = this.detachedStylistWaypoint != null
                  && this.detachedStylistWaypoint.hasSourcePresetId()
                  && detachedPresetCustomized;
               this.composerApplyPresetButton = applyPresetBtn;
               this.addRenderableWidget(applyPresetBtn);
               this.putTip(applyPresetBtn, "Save changes to this preset.");
            }
            AbstractWidget resetPropsBtn = detachedMode
               ? new WwSettingsScreen.ComposerResetButton(resetPropX, resetPropY, resetPropW, rowH, Component.literal(resetPropLabel), resetPropsAction, true)
               : new WwSettingsScreen.ComposerResetButton(resetPropX, resetPropY, resetPropW, rowH, Component.literal(resetPropLabel), resetPropsAction);
            if (detachedMode) {
               resetPropsBtn.active = this.detachedStylistWaypoint != null
                  && (this.specialStylistActive() || this.detachedStylistWaypoint.hasSourcePresetId())
                  && (hasSelectionForReset ? !this.detachedSelectionMatchesPreset() : detachedPresetCustomized);
            } else if (hasSelectionForReset) {
               resetPropsBtn.active = this.activeLabelPreset != null
                  && this.activeLabelPreset.isBuiltIn()
                  && !this.primaryComposerSelectionMatchesPresetOrigin(comp);
            } else {
               resetPropsBtn.active = this.activeLabelPreset != null && !this.primaryComposerPresetMatchesResetSource(cfg, comp);
            }
            this.composerPresetResetButton = resetPropsBtn;
            this.addRenderableWidget(resetPropsBtn);
            this.putTip(resetPropsBtn, detachedMode
               ? (hasSelectionForReset ? "Restore selected properties." : "Restore from preset.")
               : (hasSelectionForReset
                  ? "Resets the selected element's properties to defaults."
                  : "Resets this preset's composition and globals to its saved source."));
            this.updateComposerPropsScrollPositions();
         }
      }
   }

   private void buildSpecialLabelPresetBar(HopliteAppearanceScreen.Kind kind, int x, int y, int w, int h) {
      String label = switch (kind) {
         case DEATH -> "Preset: Death";
         case SUPPLY_DROP -> "Preset: Supply Drop";
         case AUTO_PICK -> "Preset: Autopick";
         default -> "Preset";
      };
      AbstractWidget locked = new AbstractWidget(x, y, w, h, Component.literal(label)) {
         @Override
         protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            int bx = this.getX();
            int by = this.getY();
            int bw = this.getWidth();
            int bh = this.getHeight();
            g.fill(bx, by, bx + bw, by + bh, 0x30101010);
            g.fill(bx, by, bx + bw, by + 1, 0x804C9AFF);
            g.fill(bx, by + bh - 1, bx + bw, by + bh, 0x404C9AFF);
            g.fill(bx, by, bx + 1, by + bh, 0x404C9AFF);
            g.fill(bx + bw - 1, by, bx + bw, by + bh, 0x404C9AFF);
            g.drawString(WwSettingsScreen.this.font, this.getMessage(), bx + 8, by + (bh - 8) / 2, GlassyTheme.TEXT, false);
         }

         @Override
         protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
         }
      };
      locked.active = false;
      this.addRenderableWidget(locked);
   }

   private int composerAddIconTextAndSourceControls(
      int chkH,
      int rowH,
      int rowGap,
      WwConfig cfg,
      LabelComposition comp,
      IconElement icon,
      ElementStyle style
   ) {
      chkH += 6;
      chkH = this.composerAddSectionHeader(chkH, "Text");
      chkH = this.composerAddControlRow(
         chkH,
         rowH,
         rowGap,
         "Icon source",
         null,
         new GlassyDropdown<>(
            0,
            0,
            10,
            rowH,
            List.of(IconElement.Source.FIRST_LETTER, IconElement.Source.BLOCK, IconElement.Source.CUSTOM),
            icon.source,
            v -> switch (v) {
               case BLOCK -> "Block";
               case CUSTOM -> "Custom";
               default -> "Initial";
            },
            v -> {
               IconElement.Source next = v != null ? v : IconElement.Source.FIRST_LETTER;
               boolean wasBlock = icon.source == IconElement.Source.BLOCK;
               icon.source = next;
               if (next == IconElement.Source.BLOCK && (!wasBlock || WaypointIcons.isDefaultBlockIcon(icon.iconId))) {
                  icon.iconId = WaypointIcons.DEFAULT_BLOCK_ICON_ID;
               }
               this.composerSave(cfg, comp);
               this.init();
            }
         )
      );
      if (icon.source == IconElement.Source.BLOCK) {
         GlassyIconButton iconPicker = new GlassyIconButton(
            0,
            0,
            10,
            rowH,
            () -> {
               if (this.minecraft != null) {
                  String current = icon.iconId != null && !icon.iconId.isBlank() ? icon.iconId : WaypointIcons.DEFAULT_BLOCK_ICON_ID;
                  this.minecraft.setScreen(new IconPickerScreen(this, id -> {
                     icon.iconId = id;
                     this.composerSave(cfg, comp);
                  }, false, current));
               }
            },
            () -> icon.iconId != null && !icon.iconId.isBlank() ? icon.iconId : WaypointIcons.DEFAULT_BLOCK_ICON_ID,
            () -> Component.literal(WaypointIcons.displayName(icon.iconId != null && !icon.iconId.isBlank() ? icon.iconId : WaypointIcons.DEFAULT_BLOCK_ICON_ID))
         );
         chkH = this.composerAddControlRow(chkH, rowH, rowGap, "Block icon", null, iconPicker);
      } else if (icon.source == IconElement.Source.CUSTOM) {
         GlassyButton customPicker = new GlassyButton(
            0,
            0,
            10,
            rowH,
            Component.literal(icon.customIconFile != null && !icon.customIconFile.isBlank() ? icon.customIconFile : "(none)"),
            () -> {
               if (this.minecraft != null) {
                  String current = icon.customIconFile != null ? icon.customIconFile : "";
                  this.minecraft.setScreen(new CustomIconPickerScreen(this, name -> {
                     icon.customIconFile = name != null ? name : "";
                     this.composerSave(cfg, comp);
                  }, current));
               }
            }
         );
         chkH = this.composerAddControlRow(chkH, rowH, rowGap, "Custom icon", null, customPicker);
      } else {
         chkH = this.composerAddControlRow(chkH, rowH, rowGap, "Text Shadow", null, new WwSettingsScreen.ComposerSquareToggle(0, 0, rowH, rowH, () -> style.shadowEnabled, v -> {
            style.shadowEnabled = v;
            if (v) {
               style.shadowOpacityPercent = 70;
            }
            this.composerSave(cfg, comp);
         }));
         chkH = this.composerAddControlRow(
            chkH, rowH, rowGap, "Capitalize", null, new WwSettingsScreen.ComposerSquareToggle(0, 0, rowH, rowH, () -> icon.capitalizeInitial, v -> {
               icon.capitalizeInitial = v;
               this.composerSave(cfg, comp);
            })
         );
         chkH = this.composerAddControlRow(
            chkH, rowH, rowGap, "Square BG", null, new WwSettingsScreen.ComposerSquareToggle(0, 0, rowH, rowH, () -> icon.squareBackground, v -> {
               icon.squareBackground = v;
               this.composerSave(cfg, comp);
            })
         );
      }
      return chkH;
   }

   private void composerResetElement(LabelComposition comp, String kind) {
      if (comp == null || kind == null) {
         return;
      }
      switch (kind) {
         case "icon" -> {
            IconElement n = new IconElement();
            n.visible = true;
            n.source = IconElement.Source.FIRST_LETTER;
            n.capitalizeInitial = true;
            n.squareBackground = true;
            this.composerNormalizeEnabledElementPosition(comp, n, true);
            comp.icon = n;
         }
         case "text" -> {
            TextElement n = new TextElement();
            n.visible = true;
            n.source = TextElement.Source.WAYPOINT_NAME;
            this.composerNormalizeEnabledElementPosition(comp, n, true);
            comp.text = n;
         }
         case "distance" -> {
            DistanceElement n = new DistanceElement();
            n.visible = true;
            n.alwaysShow = true;
            this.composerNormalizeEnabledElementPosition(comp, n, true);
            comp.distance = n;
         }
         case "shape" -> {
            ShapeElement n = new ShapeElement();
            n.visible = true;
            this.composerNormalizeEnabledElementPosition(comp, n, true);
            comp.shape = n;
         }
         default -> {
         }
      }
   }

   private boolean composerResetElementFromPresetOrigin(LabelComposition comp, String kind) {
      LabelComposition source = this.resetSourceCompositionForPreset(this.activeLabelPreset);
      if (comp == null || source == null || kind == null) {
         return false;
      }
      Object sourceElement = this.composerElementForKind(source, kind);
      if (sourceElement == null) {
         return false;
      }
      switch (kind) {
         case "icon" -> comp.icon = COMPOSER_UNDO_GSON.fromJson(COMPOSER_UNDO_GSON.toJson(sourceElement), IconElement.class);
         case "text" -> comp.text = COMPOSER_UNDO_GSON.fromJson(COMPOSER_UNDO_GSON.toJson(sourceElement), TextElement.class);
         case "distance" -> comp.distance = COMPOSER_UNDO_GSON.fromJson(COMPOSER_UNDO_GSON.toJson(sourceElement), DistanceElement.class);
         case "shape" -> comp.shape = COMPOSER_UNDO_GSON.fromJson(COMPOSER_UNDO_GSON.toJson(sourceElement), ShapeElement.class);
         default -> {
            return false;
         }
      }
      return true;
   }

   private void buildLabelComposerSearchIndex() {
      this.currentSectionHeader = "Labels";
      this.recordSearchEntry("Add icon", "Restore the icon element to the composition.");
      this.recordSearchEntry("Add text", "Restore the text element to the composition.");
      this.recordSearchEntry("Add distance", "Restore the distance element to the composition.");
      this.recordSearchEntry("Add shape", "Show the shape element in the composition.");
      this.recordSearchEntry("Shape type", "Pick the shape primitive (square, circle, diamond, triangle).");
      this.recordSearchEntry("Colored Fill", "Use the waypoint color for this element's fill.");
      this.recordSearchEntry("Colored Outline", "Use the waypoint color for this element's outline.");
      this.recordSearchEntry("Outline", "Toggle, color, and width of the shape outline.");
      this.recordSearchEntry("Rotate", "Rotate the shape 90° clockwise.");
      this.recordSearchEntry("Preview Color", "Sets the editor preview color for colored fills and outlines.");
      this.recordSearchEntry("Label height", "How high above the waypoint the label appears.");
      this.recordSearchEntry("Fade Range (Blocks)", "Fade labels when close.");
      this.recordSearchEntry("Always Center X", "Keep elements centered on the X axis while editing.");
      this.recordSearchEntry("Center When Done", "Center the full composition when closing the stylist.");
      this.recordSearchEntry("Scale", "Scales the selected element.");
      this.recordSearchEntry("Hide when near", "Hide the selected layer within 20 blocks.");
      this.recordSearchEntry("Show only when facing", "Only show the selected layer while facing the waypoint.");
      this.recordSearchEntry("Background", "Show or hide the selected element background.");
      this.recordSearchEntry("BG Opacity", "Background opacity for the selected element.");
      this.recordSearchEntry("Padding", "Background padding for the selected element.");
      this.recordSearchEntry("Text Shadow", "Enable a shadow for the selected element.");
      this.recordSearchEntry("Icon source", "Switch between initial and block icon.");
      this.recordSearchEntry("Capitalize", "Capitalize the first-letter initial.");
      this.recordSearchEntry("Square BG", "Use a square background for the initial icon.");
   }

   private String composerDisclosureKey(String kind, String property) {
      String k = kind != null && !kind.isBlank() ? kind : "global";
      String p = property != null && !property.isBlank() ? property : "group";
      return k + ":" + p;
   }

   private static float easeInOutCubic(float t) {
      t = Mth.clamp(t, 0.0F, 1.0F);
      return t < 0.5F ? 4.0F * t * t * t : 1.0F - (float)Math.pow(-2.0F * t + 2.0F, 3.0) / 2.0F;
   }

   private float composerDisclosureProgress(String key, boolean expanded) {
      if (key == null || key.isBlank()) {
         return expanded ? 1.0F : 0.0F;
      }
      WwSettingsScreen.ComposerDisclosureState state = this.composerDisclosureStates.get(key);
      if (state == null) {
         state = new WwSettingsScreen.ComposerDisclosureState(expanded ? 1.0F : 0.0F);
         this.composerDisclosureStates.put(key, state);
      } else if (!state.active && state.targetExpanded != expanded) {
         state.progress = expanded ? 1.0F : 0.0F;
         state.startProgress = state.progress;
         state.targetProgress = state.progress;
         state.targetExpanded = expanded;
      }
      return state.progress;
   }

   private void composerStartDisclosureAnimation(String key, boolean expanded) {
      if (key == null || key.isBlank()) {
         return;
      }
      if (!WwAnimations.enabled()) {
         WwSettingsScreen.ComposerDisclosureState state = this.composerDisclosureStates.get(key);
         if (state == null) {
            state = new WwSettingsScreen.ComposerDisclosureState(expanded ? 1.0F : 0.0F);
            this.composerDisclosureStates.put(key, state);
         }
         state.progress = expanded ? 1.0F : 0.0F;
         state.startProgress = state.progress;
         state.targetProgress = state.progress;
         state.targetExpanded = expanded;
         state.active = false;
         return;
      }
      long now = System.currentTimeMillis();
      WwSettingsScreen.ComposerDisclosureState state = this.composerDisclosureStates.get(key);
      float current = state != null ? state.current(now) : (expanded ? 0.0F : 1.0F);
      if (state == null) {
         state = new WwSettingsScreen.ComposerDisclosureState(current);
         this.composerDisclosureStates.put(key, state);
      }
      state.startProgress = current;
      state.progress = current;
      state.targetProgress = expanded ? 1.0F : 0.0F;
      state.targetExpanded = expanded;
      state.startMs = now;
      state.active = Math.abs(state.targetProgress - state.startProgress) > 0.001F;
   }

   private boolean updateComposerDisclosureAnimations() {
      if (this.page != WwSettingsScreen.Page.WAYPOINTS_LABEL_STYLIST || this.composerDisclosureStates.isEmpty()) {
         return false;
      }
      if (!WwAnimations.enabled()) {
         boolean changed = false;
         for (WwSettingsScreen.ComposerDisclosureState state : this.composerDisclosureStates.values()) {
            if (state.active) {
               state.progress = state.targetProgress;
               state.startProgress = state.targetProgress;
               state.active = false;
               changed = true;
            }
         }
         return changed;
      }
      long now = System.currentTimeMillis();
      boolean changed = false;
      for (WwSettingsScreen.ComposerDisclosureState state : this.composerDisclosureStates.values()) {
         if (state.active) {
            float before = state.progress;
            state.progress = state.current(now);
            if (Math.abs(before - state.progress) > 0.001F) {
               changed = true;
            }
            if (now - state.startMs >= WwSettingsScreen.ComposerDisclosureState.DURATION_MS) {
               state.progress = state.targetProgress;
               state.active = false;
               changed = true;
            }
         }
      }
      return changed;
   }

   private void composerBeginDisclosureGroup(String key) {
      this.composerPropsActiveDisclosureKey = key;
   }

   private int composerEndDisclosureGroup(String key, int startY, int fullY, boolean expanded) {
      this.composerPropsActiveDisclosureKey = null;
      float progress = this.composerDisclosureProgress(key, expanded);
      int animatedBottom = startY + Math.round(Math.max(0, fullY - startY) * progress);
      this.composerDisclosureClips.put(key, new WwSettingsScreen.ComposerDisclosureClip(startY, fullY, animatedBottom));
      this.composerPropsScrollContentBottom = Math.max(this.composerPropsScrollContentBottom, animatedBottom);
      return animatedBottom;
   }

   private int composerAddControlRow(int y, int rowH, int rowGap, String label, String description, AbstractWidget control) {
      int x = this.composerPropsPanelX + 8;
      int w = Math.max(1, this.composerPropsPanelW - 16);
      boolean wideControl = control instanceof EditBox;
      int labelW = wideControl ? Math.max(48, Math.round(w * 0.35F)) : Math.min(110, Math.round(w * 0.5F));
      int gap = 8;
      int controlX = x + labelW + gap;
      int controlW = Math.max(40, w - labelW - gap);
      boolean numericSlider = control instanceof WwSettingsScreen.RangedFloatSlider
         || control instanceof WwSettingsScreen.PercentSlider
         || control instanceof WwSettingsScreen.RangedIntSlider
         || control instanceof GlassyRangeSlider;
      boolean squareToggle = control instanceof WwSettingsScreen.ComposerSquareToggle;
      boolean squareButton = control instanceof GlassyTextureButton textureButton && textureButton.prefersSquareControl();
      if (numericSlider) {
         labelW = w;
         controlX = x + 4;
         controlW = Math.max(60, w - 8);
      } else if (squareToggle) {
         controlW = 14;
         controlX = x + w - controlW - 8;
         labelW = Math.max(40, controlX - x - gap);
      } else if (squareButton) {
         controlW = rowH;
         controlX = x + w - controlW - 8;
         labelW = Math.max(40, controlX - x - gap);
      }
      this.composerAddRowText(y, label, description, x, labelW, rowH);
      int sliderH = Math.max(rowH, 20);
      int controlY = numericSlider ? y + rowH - 3 : (squareToggle || squareButton ? y + Math.max(0, (rowH - controlW) / 2) : y);
      control.setX(controlX);
      control.setY(controlY);
      control.setWidth(controlW);
      control.setHeight(numericSlider ? sliderH : (squareToggle || squareButton ? controlW : rowH));
      this.composerPrepareCompactEditBox(control);
      this.addRenderableWidget(control);
      this.registerComposerPropsScrollWidget(control);
      if (numericSlider) {
         return y + rowH + sliderH + rowGap + 1;
      }
      return y + rowH + (squareToggle ? Math.max(2, rowGap / 2) : rowGap);
   }

   private int composerAddLeadControlRow(int y, int rowH, int rowGap, String label, String description, AbstractWidget control) {
      return this.composerAddControlRow(y, rowH, rowGap, label, description, control);
   }

   private void composerSetRect(int[] rect, int x, int y, int w, int h) {
      if (rect != null && rect.length >= 4) {
         rect[0] = x;
         rect[1] = y;
         rect[2] = w;
         rect[3] = h;
      }
   }

   private boolean composerRectContains(int[] rect, double mouseX, double mouseY) {
      return rect != null
         && rect.length >= 4
         && rect[2] > 0
         && rect[3] > 0
         && mouseX >= rect[0]
         && mouseX <= rect[0] + rect[2]
         && mouseY >= rect[1]
         && mouseY <= rect[1] + rect[3];
   }

   private boolean composerPreviewColorHit(double mouseX, double mouseY) {
      return this.composerRectContains(this.composerPreviewColorSwatchRect, mouseX, mouseY)
         || this.composerRectContains(this.composerPreviewColorHexRect, mouseX, mouseY)
         || this.composerRectContains(this.composerPreviewColorOverlayRect, mouseX, mouseY);
   }

   private void composerOpenPreviewColorPicker() {
      this.composerPreviewColorPickerOpen = true;
      this.composerColorPreviewAnimExpanding = true;
      this.composerColorPreviewAnimMs = System.currentTimeMillis();
      this.init();
   }

   private void composerClosePreviewColorPicker() {
      this.composerPreviewColorPickerOpen = false;
      this.composerColorPreviewAnimExpanding = false;
      this.composerColorPreviewAnimMs = System.currentTimeMillis();
      this.init();
   }

   private WwSettingsScreen.OffsetEditBox composerCreateValueBoxForSlider(AbstractWidget control, int x, int y, int w, int h) {
      WwSettingsScreen.OffsetEditBox box = new WwSettingsScreen.OffsetEditBox(this.font, x, y, w, h, Component.literal("Value"), 2);
      box.setMaxLength(8);
      box.setValue(control.getMessage() != null ? control.getMessage().getString().replace("×", "") : "");
      if (control instanceof WwSettingsScreen.RangedFloatSlider slider) {
         box.setResponder(s -> {
            try {
               String cleaned = s != null ? s.replace("×", "").trim() : "";
               if (cleaned.isEmpty()) return;
               float v = Float.parseFloat(cleaned);
               if (!Float.isFinite(v)) return;
               if (!slider.allowTypedOutsideRange) {
                  v = Mth.clamp(v, slider.min, slider.max);
               }
               if (slider.step > 0.0F) {
                  v = Math.round(v / slider.step) * slider.step;
               }
               slider.setter.accept(v);
               slider.updateMessage();
            } catch (NumberFormatException ignored) {
            }
         });
      } else if (control instanceof WwSettingsScreen.PercentSlider slider) {
         box.setResponder(s -> {
            try {
               String cleaned = s != null ? s.replace("%", "").trim() : "";
               if (cleaned.isEmpty()) return;
               int v = WwSettingsScreen.clampPercent(Integer.parseInt(cleaned));
               slider.setPercentDirect(v);
               slider.updateMessage();
            } catch (NumberFormatException ignored) {
            }
         });
      } else if (control instanceof WwSettingsScreen.RangedIntSlider slider) {
         box.setResponder(s -> {
            try {
               String cleaned = s != null ? s.trim() : "";
               if (cleaned.isEmpty()) return;
               int v = Integer.parseInt(cleaned);
               v = Math.max(slider.min, Math.min(slider.max, v));
               if (slider.step > 1) {
                  v = (int)Math.round((double)v / slider.step) * slider.step;
                  v = Math.max(slider.min, Math.min(slider.max, v));
               }
               slider.setter.accept(v);
               slider.updateMessage();
            } catch (NumberFormatException ignored) {
            }
         });
      }
      return box;
   }

   private void composerAddRowText(int y, String label, String description, int x, int w, int rowH) {
      if (label == null) {
         label = "";
      }
      if (description != null && description.isBlank()) {
         description = null;
      }
      this.recordSearchEntry(label, description);
      WwSettingsScreen.RowText row = new WwSettingsScreen.RowText(y, label, description, null, rowH, x, Math.max(0, w), 0xFFEAEAEA, 0xFF8FA0B3, null);
      this.composerPropRowTexts.add(row);
      if (this.composerPropsActiveDisclosureKey != null) {
         this.composerPropsDisclosureKeyByRow.put(row, this.composerPropsActiveDisclosureKey);
      } else {
         this.composerPropsScrollContentBottom = Math.max(this.composerPropsScrollContentBottom, y + rowH);
      }
   }

   private String composerDefaultTextFieldValue(WwConfig cfg) {
      String value = cfg != null && cfg.labelTextDefaultName != null ? cfg.labelTextDefaultName : "";
      if ("t".equals(value)) {
         cfg.labelTextDefaultName = "";
         this.saveAfterStylistChange();
         value = "";
      }
      if (this.composerDefaultTextDraft == null || this.composerDefaultTextDraft.isEmpty() || !this.composerDefaultTextDraft.equals(value)) {
         this.composerDefaultTextDraft = value;
      }
      return this.composerDefaultTextDraft;
   }

   private int composerAddDisabledLayerNotice(int y, int rowH, int rowGap, WwConfig cfg, LabelComposition comp, String kind) {
      int x = this.composerPropsPanelX + 12;
      int w = Math.max(1, this.composerPropsPanelW - 24);
      int h = Math.max(72, rowH * 3 + 18);
      AbstractWidget notice = new AbstractWidget(x, y, w, h, Component.empty()) {
         protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            int bx = this.getX();
            int by = this.getY();
            int bw = this.getWidth();
            Font font = Minecraft.getInstance().font;
            String label = "Enable this layer to edit its properties.";
            int textY = by + 14;
            g.drawCenteredString(font, Component.literal(label), bx + bw / 2, textY, 0xFFB8C4D0);
         }

         protected void updateWidgetNarration(NarrationElementOutput out) {
         }
      };
      notice.active = false;
      this.addRenderableWidget(notice);
      this.registerComposerPropsScrollWidget(notice);
      GlassyButton enable = new GlassyButton(0, 0, 10, rowH, Component.literal("Enable " + this.composerKindLabel(kind)), () -> {
         this.composerSetVisible(comp, kind, true);
         this.composerSave(cfg, comp);
         this.init();
      }, false, GlassyButton.Style.PRIMARY);
      int buttonW = Math.min(160, Math.max(96, w - 32));
      enable.setX(x + (w - buttonW) / 2);
      enable.setY(y + h - rowH - 12);
      enable.setWidth(buttonW);
      enable.setHeight(rowH);
      this.addRenderableWidget(enable);
      this.registerComposerPropsScrollWidget(enable);
      return y + h + rowGap;
   }

   private void composerPrepareCompactEditBox(AbstractWidget control) {
      if (control instanceof WwSettingsScreen.OffsetEditBox box && box.compactChrome) {
         control.setX(control.getX() + 2);
         control.setWidth(Math.max(20, control.getWidth() - 4));
      }
   }

   private int composerAddSectionHeader(int y, String title) {
      int x = this.composerPropsPanelX + 8;
      int w = Math.max(1, this.composerPropsPanelW - 16);
      int h = 9;
      AbstractWidget divider = new AbstractWidget(x, y, w, h, Component.empty()) {
         protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            int yy = this.getY() + this.getHeight() / 2;
            g.fill(this.getX(), yy, this.getX() + this.getWidth(), yy + 1, 0x30FFFFFF);
         }

         protected void updateWidgetNarration(NarrationElementOutput out) {
         }
      };
      divider.active = false;
      this.addRenderableWidget(divider);
      this.registerComposerPropsScrollWidget(divider);
      return y + h + 7;
   }

   private void registerComposerPropsScrollWidget(AbstractWidget widget) {
      if (widget == null) {
         return;
      }
      this.composerPropsScrollWidgets.add(widget);
      this.composerPropsScrollBaseYByWidget.put(widget, widget.getY());
      this.composerPropsScrollDesiredVisible.put(widget, widget.visible);
      this.composerPropsScrollDesiredActive.put(widget, widget.active);
      if (this.composerPropsActiveDisclosureKey != null) {
         this.composerPropsDisclosureKeyByWidget.put(widget, this.composerPropsActiveDisclosureKey);
      } else {
         this.composerPropsScrollContentBottom = Math.max(this.composerPropsScrollContentBottom, widget.getY() + widget.getHeight());
      }
      if (!this.fixedWidgets.contains(widget)) {
         this.fixedWidgets.add(widget);
      }
   }

   private void updateComposerPropsScrollPositions() {
      int viewportH = Math.max(1, this.composerPropsScrollBottom - this.composerPropsScrollTop);
      int contentH = Math.max(0, this.composerPropsScrollContentBottom - this.composerPropsScrollTop);
      double maxScroll = Math.max(0.0, (double)(contentH - viewportH));
      this.composerPropsScroll = Mth.clamp(this.composerPropsScroll, 0.0, maxScroll);
      for (AbstractWidget widget : this.composerPropsScrollWidgets) {
         Integer baseY = this.composerPropsScrollBaseYByWidget.get(widget);
         if (baseY != null) {
            int yy = (int)Math.round(baseY - this.composerPropsScroll);
            boolean inViewport = yy + widget.getHeight() >= this.composerPropsScrollTop && yy <= this.composerPropsScrollBottom;
            boolean desiredVisible = this.composerPropsScrollDesiredVisible.getOrDefault(widget, widget.visible);
            boolean desiredActive = this.composerPropsScrollDesiredActive.getOrDefault(widget, widget.active);
            String disclosureKey = this.composerPropsDisclosureKeyByWidget.get(widget);
            if (disclosureKey != null) {
               WwSettingsScreen.ComposerDisclosureClip clip = this.composerDisclosureClips.get(disclosureKey);
               if (clip != null) {
                  int clipTop = (int)Math.round(clip.startY - this.composerPropsScroll);
                  int clipBottom = (int)Math.round(clip.animatedBottom - this.composerPropsScroll);
                  boolean inDisclosure = clipBottom > clipTop && yy < clipBottom && yy + widget.getHeight() > clipTop;
                  boolean interactive = clip.animatedBottom >= clip.fullBottom - 1;
                  inViewport = inViewport && inDisclosure;
                  desiredActive = desiredActive && interactive;
               }
            }
            widget.setY(yy);
            widget.visible = desiredVisible && inViewport;
            widget.active = desiredActive && inViewport;
         }
      }
   }

   private void composerEnsureSelection(LabelComposition comp) {
      if (comp == null) {
         this.composerSelectClear();
      } else {
         this.composerSelection.removeIf(k -> this.composerElementForKind(comp, k) == null);
         if (this.composerSelection.isEmpty()) {
            this.composerSelectedKind = "";
         } else if (this.composerSelectedKind.isEmpty() || !this.composerSelection.contains(this.composerSelectedKind)) {
            this.composerSelectedKind = this.composerSelection.iterator().next();
         }
      }
   }

   private void composerToggleVisibilityPreserveY(WwConfig cfg, LabelComposition comp, String kind) {
      if (cfg != null && comp != null && kind != null && !kind.isEmpty()) {
         Map<String, Float> preY = this.composerNaturalYWorld(cfg, comp);
         boolean nowVisible = !this.composerIsVisible(comp, kind);
         this.composerSetVisible(comp, kind, nowVisible);
         Map<String, Float> postY = this.composerNaturalYWorld(cfg, comp);

         for (Entry<String, Float> e : preY.entrySet()) {
            String k = e.getKey();
            if (!k.equals(kind)) {
               Float post = postY.get(k);
               if (post != null) {
                  float shift = e.getValue() - post;
                  if (shift != 0.0F) {
                     Object el = this.composerElementForKind(comp, k);
                     if (el != null) {
                        this.composerSetOffsets(el, this.composerOffsetX(el), this.composerOffsetY(el) + shift);
                     }
                  }
               }
            }
         }

         this.composerSave(cfg, comp);
      }
   }

   private void composerEnsureAllElements(WwConfig cfg) {
      if (cfg != null && cfg.defaultLabelComposition != null) {
         LabelComposition comp = cfg.defaultLabelComposition;
         boolean changed = false;
         if (comp.icon == null) {
            comp.icon = new IconElement();
            comp.icon.visible = false;
            changed = true;
         }

         if (comp.text == null) {
            comp.text = new TextElement();
            comp.text.visible = false;
            changed = true;
         }

         if (comp.distance == null) {
            comp.distance = new DistanceElement();
            comp.distance.visible = false;
            changed = true;
         }

         if (comp.shape == null) {
            comp.shape = new ShapeElement();
            comp.shape.visible = false;
            changed = true;
         }

         if (comp.text != null && comp.text.source != TextElement.Source.WAYPOINT_NAME) {
            comp.text.source = TextElement.Source.WAYPOINT_NAME;
            changed = true;
         }

         if (comp.layerOrder == null) {
            comp.layerOrder = new ArrayList<>();
            changed = true;
         }

         for (String kind : new String[]{"icon", "text", "distance", "shape"}) {
            if (!comp.layerOrder.contains(kind)) {
               comp.layerOrder.add(kind);
               changed = true;
            }
         }

         if (changed) {
            this.composerSave(cfg, comp);
         }
      }
   }

   private List<String> composerKinds(LabelComposition comp) {
      List<String> ordered = new ArrayList<>();
      if (comp == null) {
         return ordered;
      } else {
         if (comp.layerOrder == null) {
            comp.layerOrder = new ArrayList<>();
         }

         for (String kind : comp.layerOrder) {
            if (this.composerElementForKind(comp, kind) != null && !ordered.contains(kind)) {
               ordered.add(kind);
            }
         }

         if (comp.icon != null && !ordered.contains("icon")) {
            ordered.add("icon");
         }

         if (comp.text != null && !ordered.contains("text")) {
            ordered.add("text");
         }

         if (comp.distance != null && !ordered.contains("distance")) {
            ordered.add("distance");
         }

         if (comp.shape != null && !ordered.contains("shape")) {
            ordered.add("shape");
         }

         comp.layerOrder.clear();
         comp.layerOrder.addAll(ordered);
         return ordered;
      }
   }

   private Object composerElementForKind(LabelComposition comp, String kind) {
      return comp != null ? comp.elementForKind(kind) : null;
   }

   private String composerKindLabel(String kind) {
      return switch (kind) {
         case "icon" -> "Icon";
         case "text" -> "Text";
         case "distance" -> "Distance";
         case "shape" -> "Shape";
         default -> "Element";
      };
   }

   private boolean composerIsVisible(LabelComposition comp, String kind) {
      Object element = this.composerElementForKind(comp, kind);
      if (element instanceof IconElement icon) {
         return icon.visible;
      } else if (element instanceof TextElement text) {
         return text.visible;
      } else if (element instanceof DistanceElement distance) {
         return distance.visible;
      } else {
         return element instanceof ShapeElement shape ? shape.visible : false;
      }
   }

   private void composerSetVisible(LabelComposition comp, String kind, boolean visible) {
      Object element = this.composerElementForKind(comp, kind);
      boolean wasVisible = this.composerIsVisible(comp, kind);
      if (element instanceof IconElement icon) {
         icon.visible = visible;
      }

      if (element instanceof TextElement text) {
         text.visible = visible;
      }

      if (element instanceof DistanceElement distance) {
         distance.visible = visible;
      }

      if (element instanceof ShapeElement shape) {
         shape.visible = visible;
      }
      if (visible && !wasVisible) {
         this.composerNormalizeEnabledElementPosition(comp, element, false);
      }
   }

   private void composerNormalizeEnabledElementPosition(LabelComposition comp, Object element, boolean force) {
      if (comp == null || element == null) {
         return;
      }
      float x = this.composerOffsetX(element);
      float y = this.composerOffsetY(element);
      boolean unset = Math.abs(x) <= 0.001F && Math.abs(y) <= 0.001F;
      boolean invalid = !Float.isFinite(x) || !Float.isFinite(y);
      if (force || invalid || unset) {
         this.composerSetOffsets(element, -comp.groupOffsetX, -comp.groupOffsetY);
      }
   }

   private float composerElementContentScale(WwConfig cfg, String kind, Object element) {
      if (cfg == null || element == null) return 1.0F;
      float base = "distance".equals(kind) ? cfg.distanceContentScale : cfg.labelContentScale;
      return Mth.clamp(base * this.composerElementScale(element), 0.1F, 8.0F);
   }

   private float composerElementScale(Object element) {
      if (element instanceof IconElement icon) {
         return icon.scale;
      } else if (element instanceof TextElement text) {
         return text.scale;
      } else if (element instanceof DistanceElement distance) {
         return distance.scale;
      } else {
         return element instanceof ShapeElement shape ? shape.scaleX : 1.0F;
      }
   }

   private float composerElementScaleY(Object element) {
      if (element instanceof ShapeElement shape) {
         return shape.scaleY;
      }
      return this.composerElementScale(element);
   }

   private void composerSetElementScale(Object element, float scale) {
      float clamped = Mth.clamp(scale, COMPOSER_ELEMENT_SCALE_MIN, COMPOSER_ELEMENT_SCALE_MAX);
      if (element instanceof IconElement icon) {
         icon.scale = clamped;
      }

      if (element instanceof TextElement text) {
         text.scale = clamped;
      }

      if (element instanceof DistanceElement distance) {
         distance.scale = clamped;
      }

      if (element instanceof ShapeElement shape) {
         shape.scaleX = clamped;
         shape.scaleY = clamped;
      }
   }

   private void composerSetShapeScale(ShapeElement shape, float sx, float sy) {
      shape.scaleX = Mth.clamp(sx, COMPOSER_ELEMENT_SCALE_MIN, COMPOSER_ELEMENT_SCALE_MAX);
      shape.scaleY = Mth.clamp(sy, COMPOSER_ELEMENT_SCALE_MIN, COMPOSER_ELEMENT_SCALE_MAX);
   }

   private float composerOffsetX(Object element) {
      if (element instanceof IconElement icon) {
         return icon.offsetX;
      } else if (element instanceof TextElement text) {
         return text.offsetX;
      } else if (element instanceof DistanceElement distance) {
         return distance.offsetX;
      } else {
         return element instanceof ShapeElement shape ? shape.offsetX : 0.0F;
      }
   }

   private float composerOffsetY(Object element) {
      if (element instanceof IconElement icon) {
         return icon.offsetY;
      } else if (element instanceof TextElement text) {
         return text.offsetY;
      } else if (element instanceof DistanceElement distance) {
         return distance.offsetY;
      } else {
         return element instanceof ShapeElement shape ? shape.offsetY : 0.0F;
      }
   }

   private void composerSetOffsets(Object element, float x, float y) {
      if (element instanceof IconElement icon) {
         icon.offsetX = x;
         icon.offsetY = y;
      }

      if (element instanceof TextElement text) {
         text.offsetX = x;
         text.offsetY = y;
      }

      if (element instanceof DistanceElement distance) {
         distance.offsetX = x;
         distance.offsetY = y;
      }

      if (element instanceof ShapeElement shape) {
         shape.offsetX = x;
         shape.offsetY = y;
      }
   }

   private ElementStyle composerStyle(Object element) {
      if (element instanceof IconElement icon) {
         return icon.style;
      } else if (element instanceof TextElement text) {
         return text.style;
      } else if (element instanceof DistanceElement distance) {
         return distance.style;
      } else {
         return element instanceof ShapeElement shape ? shape.style : new ElementStyle();
      }
   }

   private boolean composerHasPreviewColorUsers(LabelComposition comp) {
      if (comp == null) {
         return false;
      }
      for (String kind : new String[]{"icon", "text", "distance"}) {
         Object el = this.composerElementForKind(comp, kind);
         ElementStyle style = el != null ? this.composerStyle(el) : null;
         if (style != null && (style.coloredFill || style.coloredOutline)) {
            return true;
         }
      }
      ShapeElement shape = comp.shape;
      return shape != null && (shape.coloredFill || shape.coloredOutline);
   }

   private AngleVisibility composerAngleVisibility(Object element) {
      if (element instanceof IconElement icon) {
         return icon.angleVisibility;
      } else if (element instanceof TextElement text) {
         return text.angleVisibility;
      } else if (element instanceof DistanceElement distance) {
         return distance.angleVisibility;
      } else {
         return element instanceof ShapeElement shape ? shape.angleVisibility : new AngleVisibility();
      }
   }

   private boolean composerHideWhenNear(Object element) {
      if (element instanceof IconElement icon) {
         return icon.hideWhenNear;
      } else if (element instanceof TextElement text) {
         return text.hideWhenNear;
      } else if (element instanceof DistanceElement distance) {
         return distance.hideWhenNear;
      } else {
         return element instanceof ShapeElement shape && shape.hideWhenNear;
      }
   }

   private void composerSetHideWhenNear(Object element, boolean value) {
      if (element instanceof IconElement icon) {
         icon.hideWhenNear = value;
      }
      if (element instanceof TextElement text) {
         text.hideWhenNear = value;
      }
      if (element instanceof DistanceElement distance) {
         distance.hideWhenNear = value;
      }
      if (element instanceof ShapeElement shape) {
         shape.hideWhenNear = value;
      }
   }

   private boolean composerShowOnlyWhenFacing(Object element) {
      if (element instanceof IconElement icon) {
         return icon.showOnlyWhenFacing;
      } else if (element instanceof TextElement text) {
         return text.showOnlyWhenFacing;
      } else if (element instanceof DistanceElement distance) {
         return distance.showOnlyWhenFacing;
      } else {
         return element instanceof ShapeElement shape && shape.showOnlyWhenFacing;
      }
   }

   private void composerSetShowOnlyWhenFacing(Object element, boolean value) {
      if (element instanceof IconElement icon) {
         icon.showOnlyWhenFacing = value;
      }
      if (element instanceof TextElement text) {
         text.showOnlyWhenFacing = value;
      }
      if (element instanceof DistanceElement distance) {
         distance.showOnlyWhenFacing = value;
      }
      if (element instanceof ShapeElement shape) {
         shape.showOnlyWhenFacing = value;
      }
   }

   private int composerAddVisibilityRules(int y, int rowH, int rowGap, WwConfig cfg, LabelComposition comp, Object element) {
      y += 4;
      y = this.composerAddSectionHeader(y, "Visibility");
      y = this.composerAddControlRow(y, rowH, rowGap, "Hide when near", null, new WwSettingsScreen.ComposerSquareToggle(0, 0, rowH, rowH, () -> this.composerHideWhenNear(element), v -> {
         this.composerSetHideWhenNear(element, v);
         this.composerSave(cfg, comp);
      }));
      y = this.composerAddControlRow(y, rowH, rowGap, "Show only when facing", null, new WwSettingsScreen.ComposerSquareToggle(0, 0, rowH, rowH, () -> this.composerShowOnlyWhenFacing(element), v -> {
         this.composerSetShowOnlyWhenFacing(element, v);
         this.composerSave(cfg, comp);
      }));
      return y;
   }

   private void composerAddElement(WwConfig cfg, String kind) {
      if (cfg != null) {
         cfg.ensureLabelComposition();
         LabelComposition comp = cfg.defaultLabelComposition;
         if (comp == null) {
            comp = LabelCompositions.defaultComposition();
            cfg.defaultLabelComposition = comp;
         }

         switch (kind) {
            case "icon":
               if (comp.icon == null) {
                  comp.icon = new IconElement();
               }
               break;
            case "text":
               if (comp.text == null) {
                  comp.text = new TextElement();
               }
               break;
            case "distance":
               if (comp.distance == null) {
                  comp.distance = new DistanceElement();
               }
               break;
            case "shape":
               if (comp.shape == null) {
                  comp.shape = new ShapeElement();
               }
               break;
            default:
               return;
         }

         if (!comp.layerOrder.contains(kind)) {
            comp.layerOrder.add(kind);
         }

         this.composerSelectSingle(kind);
         this.composerSave(cfg, comp);
      }
   }

   private void composerRemoveElement(WwConfig cfg, String kind) {
      if (cfg != null && kind != null && !kind.isBlank() && cfg.defaultLabelComposition != null) {
         LabelComposition comp = cfg.defaultLabelComposition;
         switch (kind) {
            case "icon":
               comp.icon = null;
               break;
            case "text":
               comp.text = null;
               break;
            case "distance":
               comp.distance = null;
               break;
            case "shape":
               comp.shape = null;
               break;
            default:
               return;
         }

         comp.layerOrder.remove(kind);
         this.composerSelection.remove(kind);
         this.composerEnsureSelection(comp);
         this.composerSave(cfg, comp);
      }
   }

   private void composerMoveLayer(WwConfig cfg, String kind, int delta) {
      if (cfg != null && cfg.defaultLabelComposition != null && kind != null && !kind.isBlank() && delta != 0) {
         LabelComposition comp = cfg.defaultLabelComposition;
         List<String> kinds = this.composerKinds(comp);
         int idx = kinds.indexOf(kind);
         if (idx >= 0) {
            int next;
            if (delta == Integer.MAX_VALUE) {
               next = kinds.size() - 1;
            } else if (delta == Integer.MIN_VALUE) {
               next = 0;
            } else {
               next = Mth.clamp(idx + Integer.signum(delta), 0, kinds.size() - 1);
            }

            if (next != idx) {
               this.composerReorderPreservingY(cfg, comp, () -> {
                  kinds.remove(idx);
                  kinds.add(next, kind);
                  comp.layerOrder.clear();
                  comp.layerOrder.addAll(kinds);
               });
               this.composerSave(cfg, comp);
            }
         }
      }
   }

   private void composerMoveLayerToIndex(WwConfig cfg, String kind, int targetIdx) {
      if (this.composerMoveLayerToIndexNoSave(cfg, kind, targetIdx) && cfg != null && cfg.defaultLabelComposition != null) {
         this.composerSave(cfg, cfg.defaultLabelComposition);
      }
   }

   private boolean composerMoveLayerToIndexNoSave(WwConfig cfg, String kind, int targetIdx) {
      if (cfg != null && cfg.defaultLabelComposition != null && kind != null && !kind.isBlank()) {
         LabelComposition comp = cfg.defaultLabelComposition;
         List<String> kinds = this.composerKinds(comp);
         int idx = kinds.indexOf(kind);
         if (idx < 0) {
            return false;
         } else {
            int target = Mth.clamp(targetIdx, 0, kinds.size() - 1);
            if (target == idx) {
               return false;
            } else {
               this.composerReorderPreservingY(cfg, comp, () -> {
                  kinds.remove(idx);
                  kinds.add(target, kind);
                  comp.layerOrder.clear();
                  comp.layerOrder.addAll(kinds);
               });
               return true;
            }
         }
      } else {
         return false;
      }
   }

   private void composerReorderPreservingY(WwConfig cfg, LabelComposition comp, Runnable mutate) {
      Map<String, Float> preY = this.composerNaturalYWorld(cfg, comp);
      mutate.run();
      Map<String, Float> postY = this.composerNaturalYWorld(cfg, comp);

      for (Entry<String, Float> e : preY.entrySet()) {
         Float post = postY.get(e.getKey());
         if (post != null) {
            float shift = e.getValue() - post;
            if (shift != 0.0F) {
               Object el = this.composerElementForKind(comp, e.getKey());
               if (el != null) {
                  this.composerSetOffsets(el, this.composerOffsetX(el), this.composerOffsetY(el) + shift);
               }
            }
         }
      }
   }

   private Map<String, Float> composerNaturalYWorld(WwConfig cfg, LabelComposition comp) {
      LinkedHashMap<String, Float> out = new LinkedHashMap<>();
      WaypointOverlayLabelRenderer.CompositionLayout layout = this.composerLayout(cfg, comp);
      if (layout != null) {
         for (WaypointOverlayLabelRenderer.CompositionElementLayout element : layout.elements) {
            out.put(element.kind, element.naturalCenterY);
         }
      }
      return out;
   }

   private boolean composerCenterCompositionBounds(WwConfig cfg, LabelComposition comp, boolean horizontal, boolean vertical) {
      if (cfg == null || comp == null || (!horizontal && !vertical)) {
         return false;
      }
      WaypointOverlayLabelRenderer.CompositionLayout layout = this.composerLayout(cfg, comp);
      if (layout == null || layout.elements.isEmpty()) {
         return false;
      }
      float minX = Float.POSITIVE_INFINITY;
      float minY = Float.POSITIVE_INFINITY;
      float maxX = Float.NEGATIVE_INFINITY;
      float maxY = Float.NEGATIVE_INFINITY;
      for (WaypointOverlayLabelRenderer.CompositionElementLayout element : layout.elements) {
         if (element == null || element.bgRect == null) {
            continue;
         }
         minX = Math.min(minX, element.bgRect.x);
         minY = Math.min(minY, element.bgRect.y);
         maxX = Math.max(maxX, element.bgRect.right());
         maxY = Math.max(maxY, element.bgRect.bottom());
      }
      if (!Float.isFinite(minX) || !Float.isFinite(minY) || !Float.isFinite(maxX) || !Float.isFinite(maxY)) {
         return false;
      }
      boolean changed = false;
      if (horizontal) {
         float centerX = (minX + maxX) * 0.5F;
         if (Math.abs(centerX) > 0.001F) {
            comp.groupOffsetX -= centerX;
            changed = true;
         }
      }
      if (vertical) {
         float centerY = (minY + maxY) * 0.5F;
         if (Math.abs(centerY) > 0.001F) {
            comp.groupOffsetY -= centerY;
            changed = true;
         }
      }
      if (changed) {
         this.composerComputeElementRects(cfg, comp);
      }
      return changed;
   }

   private boolean composerCenterElementKindsBounds(WwConfig cfg, LabelComposition comp, Collection<String> kinds, boolean horizontal, boolean vertical) {
      if (cfg == null || comp == null || kinds == null || kinds.isEmpty() || (!horizontal && !vertical)) {
         return false;
      }
      WaypointOverlayLabelRenderer.CompositionLayout layout = this.composerLayout(cfg, comp);
      if (layout == null || layout.elements.isEmpty()) {
         return false;
      }
      Set<String> targets = new LinkedHashSet<>(kinds);
      float minX = Float.POSITIVE_INFINITY;
      float minY = Float.POSITIVE_INFINITY;
      float maxX = Float.NEGATIVE_INFINITY;
      float maxY = Float.NEGATIVE_INFINITY;
      for (WaypointOverlayLabelRenderer.CompositionElementLayout element : layout.elements) {
         if (element == null || element.bgRect == null || !targets.contains(element.kind)) {
            continue;
         }
         minX = Math.min(minX, element.bgRect.x);
         minY = Math.min(minY, element.bgRect.y);
         maxX = Math.max(maxX, element.bgRect.right());
         maxY = Math.max(maxY, element.bgRect.bottom());
      }
      if (!Float.isFinite(minX) || !Float.isFinite(minY) || !Float.isFinite(maxX) || !Float.isFinite(maxY)) {
         return false;
      }
      float dx = horizontal ? -((minX + maxX) * 0.5F) : 0.0F;
      float dy = vertical ? -((minY + maxY) * 0.5F) : 0.0F;
      if (Math.abs(dx) <= 0.001F && Math.abs(dy) <= 0.001F) {
         return false;
      }
      boolean changed = false;
      for (String kind : targets) {
         Object el = this.composerElementForKind(comp, kind);
         if (el != null) {
            this.composerSetOffsets(el, this.composerOffsetX(el) + dx, this.composerOffsetY(el) + dy);
            changed = true;
         }
      }
      if (changed) {
         this.composerComputeElementRects(cfg, comp);
      }
      return changed;
   }

   private boolean composerElementNeedsCentering(WwConfig cfg, LabelComposition comp, Collection<String> kinds, boolean horizontal, boolean vertical) {
      if (cfg == null || comp == null || kinds == null || kinds.isEmpty() || (!horizontal && !vertical)) {
         return false;
      }
      WaypointOverlayLabelRenderer.CompositionLayout layout = this.composerLayout(cfg, comp);
      if (layout == null || layout.elements.isEmpty()) {
         return false;
      }
      Set<String> targets = new LinkedHashSet<>(kinds);
      float minX = Float.POSITIVE_INFINITY;
      float minY = Float.POSITIVE_INFINITY;
      float maxX = Float.NEGATIVE_INFINITY;
      float maxY = Float.NEGATIVE_INFINITY;
      for (WaypointOverlayLabelRenderer.CompositionElementLayout element : layout.elements) {
         if (element == null || element.bgRect == null || !targets.contains(element.kind)) {
            continue;
         }
         minX = Math.min(minX, element.bgRect.x);
         minY = Math.min(minY, element.bgRect.y);
         maxX = Math.max(maxX, element.bgRect.right());
         maxY = Math.max(maxY, element.bgRect.bottom());
      }
      if (!Float.isFinite(minX) || !Float.isFinite(minY) || !Float.isFinite(maxX) || !Float.isFinite(maxY)) {
         return false;
      }
      return horizontal && Math.abs((minX + maxX) * 0.5F) > 0.001F || vertical && Math.abs((minY + maxY) * 0.5F) > 0.001F;
   }

   private boolean composerCenterElementKindsIndividuallyX(WwConfig cfg, LabelComposition comp, Collection<String> kinds) {
      if (kinds == null || kinds.isEmpty()) {
         return false;
      }
      boolean changed = false;
      for (String kind : new ArrayList<>(kinds)) {
         changed |= this.composerCenterElementKindsBounds(cfg, comp, List.of(kind), true, false);
      }
      return changed;
   }

   private boolean composerCenterAllElementKindsX(WwConfig cfg, LabelComposition comp) {
      return this.composerCenterElementKindsIndividuallyX(cfg, comp, this.composerKinds(comp));
   }

   private void composerMutatePreservingCenters(WwConfig cfg, LabelComposition comp, Runnable mutate) {
      if (cfg == null || comp == null || mutate == null) {
         if (mutate != null) {
            mutate.run();
         }
         return;
      }
      Map<String, Float> preNat = this.composerNaturalYWorld(cfg, comp);
      float[] worldX = new float[4];
      float[] worldY = new float[4];
      boolean[] seen = new boolean[4];
      for (int i = 0; i < 4; i++) {
         String kind = this.composerKindForIndex(i);
         Object el = this.composerElementForKind(comp, kind);
         Float nat = preNat.get(kind);
         if (el != null && nat != null) {
            seen[i] = true;
            worldX[i] = comp.groupOffsetX + this.composerOffsetX(el);
            worldY[i] = nat + comp.groupOffsetY + this.composerOffsetY(el);
         }
      }
      mutate.run();
      Map<String, Float> postNat = this.composerNaturalYWorld(cfg, comp);
      for (int i = 0; i < 4; i++) {
         if (!seen[i]) {
            continue;
         }
         String kind = this.composerKindForIndex(i);
         Object el = this.composerElementForKind(comp, kind);
         Float nat = postNat.get(kind);
         if (el != null && nat != null) {
            this.composerSetOffsets(el, worldX[i] - comp.groupOffsetX, worldY[i] - nat - comp.groupOffsetY);
         }
      }
   }

   private void composerSyncLegacyConfig(WwConfig cfg, LabelComposition comp) {
      // Legacy label type fields stay untouched; preset rendering uses the composition directly.
   }

   private void composerSave(WwConfig cfg, LabelComposition comp) {
      this.composerRecordUndoIfChanged(comp);
      this.composerSyncLegacyConfig(cfg, comp);
      if (this.detachedStylistActive()) {
         this.persistDetachedWaypointStyle(cfg, comp);
      } else if (this.page == WwSettingsScreen.Page.WAYPOINTS_LABEL_STYLIST) {
         this.persistActiveLabelPreset(cfg, comp);
      }
      this.refreshComposerPresetActionButtons(cfg, comp);
      this.saveAfterStylistChange();
   }

   private void composerBeginUndoTransaction(WwConfig cfg) {
      LabelComposition comp = cfg != null ? cfg.defaultLabelComposition : null;
      if (comp == null || this.composerUndoTransactionActive) {
         return;
      }
      this.composerEnsureUndoBaseline(comp);
      this.composerUndoTransactionActive = true;
      this.composerUndoTransactionBefore = LabelCompositions.deepCopy(comp);
      this.composerUndoTransactionBeforeKey = this.composerSnapshotKey(comp);
   }

   private void composerEndUndoTransaction(WwConfig cfg) {
      LabelComposition comp = cfg != null ? cfg.defaultLabelComposition : null;
      if (!this.composerUndoTransactionActive) {
         return;
      }
      LabelComposition before = this.composerUndoTransactionBefore;
      String beforeKey = this.composerUndoTransactionBeforeKey;
      this.composerUndoTransactionActive = false;
      this.composerUndoTransactionBefore = null;
      this.composerUndoTransactionBeforeKey = "";
      if (comp == null || before == null || beforeKey == null || beforeKey.isEmpty()) {
         return;
      }
      String currentKey = this.composerSnapshotKey(comp);
      if (currentKey.equals(beforeKey)) {
         this.composerUndoBaseline = LabelCompositions.deepCopy(comp);
         this.composerUndoBaselineKey = currentKey;
         return;
      }
      this.composerUndoStack.push(LabelCompositions.deepCopy(before));
      while (this.composerUndoStack.size() > COMPOSER_UNDO_LIMIT) {
         this.composerUndoStack.removeLast();
      }
      this.composerRedoStack.clear();
      this.composerUndoBaseline = LabelCompositions.deepCopy(comp);
      this.composerUndoBaselineKey = currentKey;
   }

   private void composerCancelUndoTransaction() {
      this.composerUndoTransactionActive = false;
      this.composerUndoTransactionBefore = null;
      this.composerUndoTransactionBeforeKey = "";
   }

   private void composerEnsureUndoBaseline(LabelComposition comp) {
      if (comp == null) {
         this.composerUndoBaseline = null;
         this.composerUndoBaselineKey = "";
         return;
      }
      String key = this.composerSnapshotKey(comp);
      if (this.composerUndoBaseline == null || this.composerUndoBaselineKey == null || this.composerUndoBaselineKey.isEmpty()) {
         this.composerUndoBaseline = LabelCompositions.deepCopy(comp);
         this.composerUndoBaselineKey = key;
      }
   }

   private void composerRecordUndoIfChanged(LabelComposition comp) {
      if (comp == null) {
         return;
      }
      if (this.composerUndoTransactionActive) {
         return;
      }
      this.composerEnsureUndoBaseline(comp);
      String currentKey = this.composerSnapshotKey(comp);
      if (currentKey.equals(this.composerUndoBaselineKey)) {
         return;
      }
      this.composerUndoStack.push(LabelCompositions.deepCopy(this.composerUndoBaseline));
      while (this.composerUndoStack.size() > COMPOSER_UNDO_LIMIT) {
         this.composerUndoStack.removeLast();
      }
      this.composerRedoStack.clear();
      this.composerUndoBaseline = LabelCompositions.deepCopy(comp);
      this.composerUndoBaselineKey = currentKey;
   }

   private boolean composerUndo(WwConfig cfg) {
      if (cfg == null || cfg.defaultLabelComposition == null) {
         return false;
      }
      this.composerCancelUndoTransaction();
      this.composerEnsureUndoBaseline(cfg.defaultLabelComposition);
      if (this.composerUndoStack.isEmpty()) {
         return false;
      }
      LabelComposition current = LabelCompositions.deepCopy(cfg.defaultLabelComposition);
      LabelComposition previous = this.composerUndoStack.pop();
      this.composerRedoStack.push(current);
      cfg.defaultLabelComposition = LabelCompositions.deepCopy(previous);
      this.composerUndoBaseline = LabelCompositions.deepCopy(cfg.defaultLabelComposition);
      this.composerUndoBaselineKey = this.composerSnapshotKey(cfg.defaultLabelComposition);
      if (this.detachedStylistActive()) {
         this.persistDetachedWaypointStyle(cfg, cfg.defaultLabelComposition);
      } else if (this.page == WwSettingsScreen.Page.WAYPOINTS_LABEL_STYLIST) {
         this.persistActiveLabelPreset(cfg, cfg.defaultLabelComposition);
      }
      this.refreshComposerPresetActionButtons(cfg, cfg.defaultLabelComposition);
      this.saveAfterStylistChange();
      return true;
   }

   private boolean composerRedo(WwConfig cfg) {
      if (cfg == null || cfg.defaultLabelComposition == null) {
         return false;
      }
      this.composerCancelUndoTransaction();
      this.composerEnsureUndoBaseline(cfg.defaultLabelComposition);
      if (this.composerRedoStack.isEmpty()) {
         return false;
      }
      LabelComposition current = LabelCompositions.deepCopy(cfg.defaultLabelComposition);
      LabelComposition next = this.composerRedoStack.pop();
      this.composerUndoStack.push(current);
      while (this.composerUndoStack.size() > COMPOSER_UNDO_LIMIT) {
         this.composerUndoStack.removeLast();
      }
      cfg.defaultLabelComposition = LabelCompositions.deepCopy(next);
      this.composerUndoBaseline = LabelCompositions.deepCopy(cfg.defaultLabelComposition);
      this.composerUndoBaselineKey = this.composerSnapshotKey(cfg.defaultLabelComposition);
      if (this.detachedStylistActive()) {
         this.persistDetachedWaypointStyle(cfg, cfg.defaultLabelComposition);
      } else if (this.page == WwSettingsScreen.Page.WAYPOINTS_LABEL_STYLIST) {
         this.persistActiveLabelPreset(cfg, cfg.defaultLabelComposition);
      }
      this.refreshComposerPresetActionButtons(cfg, cfg.defaultLabelComposition);
      this.saveAfterStylistChange();
      return true;
   }

   private String composerSnapshotKey(LabelComposition comp) {
      return comp == null ? "" : COMPOSER_UNDO_GSON.toJson(comp);
   }

   private static void composerBeginUndoTransactionForActiveScreen() {
      Minecraft mc = Minecraft.getInstance();
      if (mc != null && mc.screen instanceof WwSettingsScreen screen && screen.page == WwSettingsScreen.Page.WAYPOINTS_LABEL_STYLIST && !screen.isSearchActive()) {
         screen.composerBeginUndoTransaction(wWaypointsClient.getConfig());
      }
   }

   private static void composerEndUndoTransactionForActiveScreen() {
      Minecraft mc = Minecraft.getInstance();
      if (mc != null && mc.screen instanceof WwSettingsScreen screen && screen.page == WwSettingsScreen.Page.WAYPOINTS_LABEL_STYLIST && !screen.isSearchActive()) {
         screen.composerEndUndoTransaction(wWaypointsClient.getConfig());
      }
   }

   private boolean composerCanvasContains(double mouseX, double mouseY) {
      return mouseX >= this.composerCanvasX
         && mouseX <= this.composerCanvasX + this.composerCanvasW
         && mouseY >= this.composerCanvasY
         && mouseY <= this.composerCanvasY + this.composerCanvasH;
   }

   private int composerLayerIndexAt(double mouseY) {
      int baseY = this.composerLayersPanelY + 30;
      int layerRowH = Math.max(26, this.composerRowH + 6);
      int layerRowGap = 8;
      int rel = (int)(mouseY - baseY);
      if (rel < 0) {
         return -1;
      } else {
         int stride = layerRowH + layerRowGap;
         return rel / stride;
      }
   }

   private int composerBlockRenderRowY(LabelComposition comp) {
      int baseY = this.composerLayersPanelY + 30;
      int layerRowH = Math.max(26, this.composerRowH + 6);
      int layerRowGap = 8;
      int n = this.composerKinds(comp).size();
      int naturalY = baseY + n * (layerRowH + layerRowGap) + 10;
      int bottomY = this.composerLayersPanelY + this.composerLayersPanelH - layerRowH - 14;
      return Math.max(naturalY, bottomY);
   }

   private boolean composerBlockRenderAvailable() {
      return this.detachedStylistActive() ? this.detachedStylistWaypoint != null : this.activeLabelPreset != null;
   }

   private boolean composerBlockRenderRowContains(LabelComposition comp, double mouseX, double mouseY) {
      if (!this.composerBlockRenderAvailable()) return false;
      int layerRowH = Math.max(26, this.composerRowH + 6);
      int y = this.composerBlockRenderRowY(comp);
      int rowLeft = this.composerLayersPanelX + 2;
      int rowRight = this.composerLayersPanelX + this.composerLayersPanelW - 2;
      return mouseX >= rowLeft && mouseX <= rowRight && mouseY >= y - 2 && mouseY <= y + layerRowH + 2;
   }

   private boolean composerBlockRenderCheckContains(LabelComposition comp, double mouseX, double mouseY) {
      if (!this.composerBlockRenderRowContains(comp, mouseX, mouseY)) return false;
      int rowRight = this.composerLayersPanelX + this.composerLayersPanelW - 2;
      int checkSize = 14;
      int checkX = rowRight - checkSize - 8;
      return mouseX >= checkX - 4 && mouseX <= checkX + checkSize + 4;
   }

   private boolean composerCurrentBlockRender() {
      if (this.detachedStylistActive()) {
         Waypoint waypoint = this.detachedStylistWaypoint;
         return waypoint != null && waypoint.getDisplayMode() != null && waypoint.getDisplayMode().includesBlock();
      }
      LabelPreset preset = this.activeLabelPreset;
      return preset == null || preset.blockRender;
   }

   private void composerSetBlockRender(boolean visible) {
      if (this.detachedStylistActive()) {
         Waypoint waypoint = this.detachedStylistWaypoint;
         if (waypoint == null) return;
         Waypoint.DisplayMode current = waypoint.getDisplayMode() != null ? waypoint.getDisplayMode() : Waypoint.DisplayMode.BOTH;
         boolean labelVisible = current.includesLabel();
         waypoint.setDisplayMode(visible ? (labelVisible ? Waypoint.DisplayMode.BOTH : Waypoint.DisplayMode.BLOCK_ONLY) : (labelVisible ? Waypoint.DisplayMode.LABEL_ONLY : Waypoint.DisplayMode.HIDDEN));
         wWaypointsClient.saveWaypoints();
         if (this.detachedStylistOnSave != null) {
            this.detachedStylistOnSave.run();
         }
      } else {
         LabelPreset preset = this.activeLabelPreset;
         if (preset == null) return;
         preset.blockRender = visible;
         preset.lastModifiedMs = System.currentTimeMillis();
         LabelPresetStore.save();
         this.activeLabelPreset = LabelPresetStore.findById(preset.id);
      }
   }

   private boolean composerIsOverLayerPanel(double mouseX, double mouseY) {
      return mouseX >= this.composerLayersPanelX
         && mouseX <= this.composerLayersPanelX + this.composerLayersPanelW
         && mouseY >= this.composerLayersPanelY
         && mouseY <= this.composerLayersPanelY + this.composerLayersPanelH;
   }

   private String composerLayerKindAtRow(LabelComposition comp, int displayIdx) {
      List<String> kinds = this.composerKinds(comp);
      return displayIdx >= 0 && displayIdx < kinds.size() ? kinds.get(kinds.size() - 1 - displayIdx) : "";
   }

   private int composerDataIdxFromDisplay(LabelComposition comp, int displayIdx) {
      List<String> kinds = this.composerKinds(comp);
      return kinds.isEmpty() ? 0 : Mth.clamp(kinds.size() - 1 - displayIdx, 0, kinds.size() - 1);
   }

   private void openComposerContextMenu(int x, int y, List<WwSettingsScreen.ComposerContextAction> actions) {
      this.closeComposerContextMenuImmediate();
      if (actions != null && !actions.isEmpty()) {
         this.composerContextMenuOpen = true;
         this.composerContextMenuX = x;
         this.composerContextMenuY = y;
         this.composerContextMenuActions.addAll(actions);
         this.composerContextMenuOpenedAtMs = System.currentTimeMillis();
      }
   }

   private void closeComposerContextMenu() {
      if (!this.composerContextMenuOpen || this.composerContextMenuClosing) {
         return;
      }
      if (!WwAnimations.enabled()) {
         this.closeComposerContextMenuImmediate();
         return;
      }
      long elapsed = Math.max(0L, System.currentTimeMillis() - this.composerContextMenuOpenedAtMs);
      float progress = Math.min(1.0F, (float) elapsed / (float) COMPOSER_CTX_MENU_ANIM_MS);
      this.composerContextMenuClosingFromEased = 1.0F - (float) Math.pow(1.0F - progress, 5.0);
      this.composerContextMenuClosing = true;
      this.composerContextMenuClosingAtMs = System.currentTimeMillis();
   }

   private void closeComposerContextMenuImmediate() {
      this.composerContextMenuOpen = false;
      this.composerContextMenuClosing = false;
      this.composerContextMenuActions.clear();
   }

   private boolean composerContextMenuActive() {
      return this.composerContextMenuOpen && !this.composerContextMenuClosing;
   }

   private int composerContextMenuWidth() {
      int w = 0;

      for (WwSettingsScreen.ComposerContextAction a : this.composerContextMenuActions) {
         if (a != null && this.font != null) {
            w = Math.max(w, this.font.width(a.label));
         }
      }

      return Math.max(140, w + 24);
   }

   private int composerContextMenuHeight() {
      int pad = 4;
      int rowHH = 18;
      return pad * 2 + this.composerContextMenuActions.size() * rowHH;
   }

   private boolean isMouseOverComposerContextMenu(double mouseX, double mouseY) {
      if (this.composerContextMenuActive() && !this.composerContextMenuActions.isEmpty()) {
         int w = this.composerContextMenuWidth();
         int h = this.composerContextMenuHeight();
         return mouseX >= this.composerContextMenuX
            && mouseX <= this.composerContextMenuX + w
            && mouseY >= this.composerContextMenuY
            && mouseY <= this.composerContextMenuY + h;
      } else {
         return false;
      }
   }

   private boolean handleComposerContextMenuClick(double mouseX, double mouseY) {
      if (!this.composerContextMenuActive() || this.composerContextMenuActions.isEmpty()) {
         return false;
      } else if (!this.isMouseOverComposerContextMenu(mouseX, mouseY)) {
         return false;
      } else {
         int rowHH = 18;
         int pad = 4;
         int idx = (int)((mouseY - this.composerContextMenuY - pad) / rowHH);
         if (idx >= 0 && idx < this.composerContextMenuActions.size()) {
            WwSettingsScreen.ComposerContextAction a = this.composerContextMenuActions.get(idx);
            if (a != null && a.enabled && a.action != null) {
               a.action.run();
            }

            this.closeComposerContextMenu();
            return true;
         } else {
            this.closeComposerContextMenu();
            return true;
         }
      }
   }

   private void renderComposerContextMenu(GuiGraphics g, int mouseX, int mouseY) {
      if (this.composerContextMenuOpen && !this.composerContextMenuActions.isEmpty() && this.font != null) {
         int w = this.composerContextMenuWidth();
         int h = this.composerContextMenuHeight();
         int x = this.composerContextMenuX;
         int y = this.composerContextMenuY;
         long now = System.currentTimeMillis();
         float eased;
         if (!WwAnimations.enabled()) {
            eased = 1.0F;
         } else if (this.composerContextMenuClosing) {
            long elapsed = Math.max(0L, now - this.composerContextMenuClosingAtMs);
            float progress = Math.min(1.0F, (float) elapsed / (float) COMPOSER_CTX_MENU_ANIM_MS);
            float closeEase = (float) Math.pow(1.0F - progress, 5.0);
            eased = this.composerContextMenuClosingFromEased * closeEase;
            if (progress >= 1.0F) {
               this.closeComposerContextMenuImmediate();
               return;
            }
         } else {
            long elapsed = Math.max(0L, now - this.composerContextMenuOpenedAtMs);
            float progress = Math.min(1.0F, (float) elapsed / (float) COMPOSER_CTX_MENU_ANIM_MS);
            eased = 1.0F - (float) Math.pow(1.0F - progress, 5.0);
         }
         int visibleH = Math.max(1, Math.round(h * eased));
         int alpha = Math.round(224.0F * eased);
         g.enableScissor(x - 2, y - 2, x + w + 2, y + visibleH + 2);
         int bodyBg = (alpha & 0xFF) << 24;
         g.fill(x - 1, y - 1, x + w + 1, y + h + 1, bodyBg);
         g.fill(x, y, x + w, y + h, (alpha & 0xFF) << 24);
         g.renderOutline(x, y, w, h, Math.round(255.0F * eased) << 24 | 5020415);
         g.fill(x, y, x + w, y + 1, Math.round(255.0F * eased) << 24 | 5020415);
         int pad = 4;
         int rowHH = 18;
         int rowY = y + pad;
         int textA = Math.round(255.0F * eased);

         for (int i = 0; i < this.composerContextMenuActions.size(); i++) {
            WwSettingsScreen.ComposerContextAction a = this.composerContextMenuActions.get(i);
            if (a != null) {
               boolean hovered = a.enabled && mouseX >= x && mouseX <= x + w && mouseY >= rowY && mouseY < rowY + rowHH;
               if (hovered) {
                  g.fill(x + 1, rowY, x + w - 1, rowY + rowHH, Math.round(51.0F * eased) << 24 | 5020415);
               }

               int rgb = !a.enabled ? 5592405 : (a.destructive ? 14510955 : 15132390);
               g.drawString(this.font, Component.literal(a.label), x + 10, rowY + 5, textA << 24 | rgb, false);
               rowY += rowHH;
            }
         }

         g.disableScissor();
      }
   }

   private List<WwSettingsScreen.ComposerContextAction> composerBuildLayerContextMenu(WwConfig cfg, LabelComposition comp, String kind) {
      List<WwSettingsScreen.ComposerContextAction> actions = new ArrayList<>();
      boolean multi = this.composerSelectionSize() >= 2 && this.composerSelection.contains(kind);
      if (!multi) {
         actions.add(new WwSettingsScreen.ComposerContextAction("Bring to Front", false, true, () -> this.composerMoveLayer(cfg, kind, Integer.MAX_VALUE)));
         actions.add(new WwSettingsScreen.ComposerContextAction("Send to Back", false, true, () -> this.composerMoveLayer(cfg, kind, Integer.MIN_VALUE)));
         actions.add(
            new WwSettingsScreen.ComposerContextAction(
               this.composerIsVisible(comp, kind) ? "Hide" : "Show", false, true, () -> {
                  this.composerToggleVisibilityPreserveY(cfg, comp, kind);
                  this.init();
               }
            )
         );
         {
            Object elH = this.composerElementForKind(comp, kind);
            boolean hEnabledSingle = elH != null && this.composerElementNeedsCentering(cfg, comp, List.of(kind), true, false);
            if (cfg == null || !cfg.labelStylistAlwaysCenterHorizontally) {
               actions.add(new WwSettingsScreen.ComposerContextAction("Center X", false, hEnabledSingle, () -> {
                  if (this.composerCenterElementKindsBounds(cfg, comp, List.of(kind), true, false)) {
                     this.composerSave(cfg, comp);
                     this.init();
                  }
               }));
            }
            boolean vEnabledSingle = elH != null && this.composerElementNeedsCentering(cfg, comp, List.of(kind), false, true);
            actions.add(new WwSettingsScreen.ComposerContextAction("Center Y", false, vEnabledSingle, () -> {
               if (this.composerCenterElementKindsBounds(cfg, comp, List.of(kind), false, true)) {
                  this.composerSave(cfg, comp);
                  this.init();
               }
            }));
         }
         actions.add(new WwSettingsScreen.ComposerContextAction("Reset transforms", false, true, () -> {
            Object el = this.composerElementForKind(comp, kind);
            if (el != null) {
               this.composerSetOffsets(el, 0.0F, 0.0F);
               this.composerSetElementScale(el, 1.0F);
               this.composerSave(cfg, comp);
            }
         }));
         return actions;
      } else {
         List<String> group = new ArrayList<>(this.composerSelection);
         boolean anyVisible = false;

         for (String g : group) {
            if (this.composerIsVisible(comp, g)) {
               anyVisible = true;
               break;
            }
         }

         boolean targetHide = anyVisible;
         actions.add(new WwSettingsScreen.ComposerContextAction(targetHide ? "Hide selected" : "Show selected", false, true, () -> {
            for (String gx : group) {
               if (this.composerIsVisible(comp, gx) == targetHide) {
                  this.composerToggleVisibilityPreserveY(cfg, comp, gx);
               }
            }
            this.init();
         }));
         boolean hEnabled = this.composerElementNeedsCentering(cfg, comp, group, true, false);
         boolean vEnabled = this.composerElementNeedsCentering(cfg, comp, group, false, true);
         if (cfg == null || !cfg.labelStylistAlwaysCenterHorizontally) {
            actions.add(new WwSettingsScreen.ComposerContextAction("Center X", false, hEnabled, () -> {
               if (this.composerCenterElementKindsBounds(cfg, comp, group, true, false)) {
                  this.composerSave(cfg, comp);
                  this.init();
               }
            }));
         }
         actions.add(new WwSettingsScreen.ComposerContextAction("Center Y", false, vEnabled, () -> {
            if (this.composerCenterElementKindsBounds(cfg, comp, group, false, true)) {
               this.composerSave(cfg, comp);
               this.init();
            }
         }));
         actions.add(new WwSettingsScreen.ComposerContextAction("Reset transforms", false, true, () -> {
            for (String gx : group) {
               Object el = this.composerElementForKind(comp, gx);
               if (el != null) {
                  this.composerSetOffsets(el, 0.0F, 0.0F);
                  this.composerSetElementScale(el, 1.0F);
               }
            }

            this.composerSave(cfg, comp);
         }));
         return actions;
      }
   }

   private List<WwSettingsScreen.ComposerContextAction> composerBuildCanvasContextMenu(WwConfig cfg, LabelComposition comp) {
      List<WwSettingsScreen.ComposerContextAction> actions = new ArrayList<>();
      boolean hasSelection = !this.composerSelection.isEmpty();
      actions.add(new WwSettingsScreen.ComposerContextAction("Select All", false, true, () -> {
         List<String> kinds = this.composerKinds(comp);
         this.composerSelection.clear();

         for (String k : kinds) {
            this.composerSelection.add(k);
         }

         this.composerSelectedKind = this.composerSelection.isEmpty() ? "" : this.composerSelection.iterator().next();
         this.init();
      }));
      actions.add(new WwSettingsScreen.ComposerContextAction("Clear Selection", false, hasSelection, () -> {
         this.composerSelectClear();
         this.init();
      }));
      boolean viewChanged = this.composerCanvasViewChanged();
      actions.add(new WwSettingsScreen.ComposerContextAction("Reset view", false, viewChanged, this::composerResetCanvasView));
      actions.add(new WwSettingsScreen.ComposerContextAction(
         (this.composerCenterGuides ? "Hide" : "Show") + " guides", false, true, () -> this.composerCenterGuides = !this.composerCenterGuides
      ));
      actions.add(new WwSettingsScreen.ComposerContextAction(
         (this.composerCheckerboard ? "Hide" : "Show") + " checker", false, true, () -> this.composerCheckerboard = !this.composerCheckerboard
      ));
      return actions;
   }

   private void composerSelectClear() {
      this.composerSelection.clear();
      this.composerSelectedKind = "";
   }

   private void composerSelectSingle(String kind) {
      this.composerSelection.clear();
      if (kind != null && !kind.isEmpty()) {
         this.composerSelection.add(kind);
         this.composerSelectedKind = kind;
      } else {
         this.composerSelectedKind = "";
      }
   }

   private void composerSelectToggle(String kind) {
      if (kind != null && !kind.isEmpty()) {
         if (this.composerSelection.contains(kind)) {
            this.composerSelection.remove(kind);
         } else {
            this.composerSelection.add(kind);
         }

         this.composerSelectedKind = this.composerSelection.isEmpty() ? "" : this.composerSelection.iterator().next();
      }
   }

   private void composerSelectAdd(String kind) {
      if (kind != null && !kind.isEmpty()) {
         this.composerSelection.add(kind);
         if (this.composerSelectedKind.isEmpty()) {
            this.composerSelectedKind = kind;
         }
      }
   }

   private boolean composerSelectionContains(String kind) {
      return kind != null && !kind.isEmpty() && this.composerSelection.contains(kind);
   }

   private int composerSelectionSize() {
      return this.composerSelection.size();
   }

   private String composerSelectionPrimary() {
      return this.composerSelection.isEmpty() ? "" : this.composerSelection.iterator().next();
   }

   private int[] composerSelectionBounds() {
      float[] precise = this.composerSelectionBoundsF();
      if (precise == null) {
         return null;
      }
      int minX = (int)Math.floor(precise[0]);
      int minY = (int)Math.floor(precise[1]);
      int maxX = (int)Math.ceil(precise[0] + precise[2]);
      int maxY = (int)Math.ceil(precise[1] + precise[3]);
      return new int[]{minX, minY, Math.max(1, maxX - minX), Math.max(1, maxY - minY)};
   }

   private float[] composerSelectionBoundsF() {
      if (this.composerSelection.isEmpty()) {
         return null;
      } else {
         float minX = Float.POSITIVE_INFINITY;
         float minY = Float.POSITIVE_INFINITY;
         float maxX = Float.NEGATIVE_INFINITY;
         float maxY = Float.NEGATIVE_INFINITY;
         boolean any = false;

         for (String kind : this.composerSelection) {
            int idx = this.composerKindIndex(kind);
            if (idx >= 0 && this.composerElScreenWF[idx] > 0.0F && this.composerElScreenHF[idx] > 0.0F) {
               any = true;
               minX = Math.min(minX, this.composerElScreenXF[idx]);
               minY = Math.min(minY, this.composerElScreenYF[idx]);
               maxX = Math.max(maxX, this.composerElScreenXF[idx] + this.composerElScreenWF[idx]);
               maxY = Math.max(maxY, this.composerElScreenYF[idx] + this.composerElScreenHF[idx]);
            }
         }

         return !any ? null : new float[]{minX, minY, Math.max(0.001F, maxX - minX), Math.max(0.001F, maxY - minY)};
      }
   }

   private boolean composerHitGroupHandle(double mouseX, double mouseY) {
      int[] b = this.composerSelectionBounds();
      if (b == null) {
         return false;
      } else {
         int pad = 2;
         int[] c = this.composerHandleCenters(b[0] - pad, b[1] - pad, b[2] + pad * 2, b[3] + pad * 2);
         int handle = this.composerHandleHit();

         for (int i = 0; i < c.length; i += 2) {
            if (Math.abs(mouseX - c[i]) <= handle && Math.abs(mouseY - c[i + 1]) <= handle) {
               return true;
            }
         }

         return false;
      }
   }

   private void composerBeginGroupDrag(LabelComposition comp, double mouseX, double mouseY) {
      this.composerDragActive = true;
      this.composerDragStartMx = mouseX;
      this.composerDragStartMy = mouseY;
      this.composerSnapLockAnchorX = 0;
      this.composerSnapLockAnchorY = 0;
      this.composerSnapLockTierX = 1;
      this.composerSnapLockTierY = 1;
      this.composerSnapLockTargetX = Float.NaN;
      this.composerSnapLockTargetY = Float.NaN;
      float[] b = this.composerSelectionBoundsF();
      if (b != null) {
         this.composerSnapStartL = b[0];
         this.composerSnapStartCX = b[0] + b[2] / 2.0F;
         this.composerSnapStartR = b[0] + b[2];
         this.composerSnapStartT = b[1];
         this.composerSnapStartCY = b[1] + b[3] / 2.0F;
         this.composerSnapStartB = b[1] + b[3];
      }

      for (int i = 0; i < 4; i++) {
         this.composerDragStartOffX[i] = 0.0F;
         this.composerDragStartOffY[i] = 0.0F;
      }

      for (String kind : this.composerSelection) {
         int idx = this.composerKindIndex(kind);
         if (idx >= 0) {
            Object el = this.composerElementForKind(comp, kind);
            if (el != null) {
               this.composerDragStartOffX[idx] = this.composerOffsetX(el);
               this.composerDragStartOffY[idx] = this.composerOffsetY(el);
            }
         }
      }
   }

   private void composerBeginGroupResize(WwConfig cfg, LabelComposition comp, double mouseX, double mouseY) {
      this.composerResizeActive = true;
      float[] b = this.composerSelectionBoundsF();
      if (b != null) {
         this.composerResizeGroupCenterX = b[0] + b[2] / 2.0;
         this.composerResizeGroupCenterY = b[1] + b[3] / 2.0;
         float previewScale = Math.max(0.01F, this.composerPreviewScale(cfg));
         this.composerResizeStartCenterWorldX = (this.composerResizeGroupCenterX - this.composerCanvasViewCenterX()) / previewScale;
         this.composerResizeStartCenterWorldY = (this.composerResizeGroupCenterY - this.composerCanvasViewCenterY(cfg)) / previewScale;
         double startR = Math.max(6.0, Math.hypot(mouseX - this.composerResizeGroupCenterX, mouseY - this.composerResizeGroupCenterY));
         this.composerResizeStartDistance = startR;
         this.composerResizeCenterX = this.composerResizeGroupCenterX;
         this.composerResizeCenterY = this.composerResizeGroupCenterY;
         this.composerResizeOutX = (mouseX - this.composerResizeGroupCenterX) / startR;
         this.composerResizeOutY = (mouseY - this.composerResizeGroupCenterY) / startR;
         this.composerResizeStartProj = startR;

         this.composerResizeStartGroupOffX = comp.groupOffsetX;
         this.composerResizeStartGroupOffY = comp.groupOffsetY;
         Map<String, Float> startNatY = this.composerNaturalYWorld(cfg, comp);
         for (int i = 0; i < 4; i++) {
            String kindK = this.composerKindForIndex(i);
            Object elK = this.composerElementForKind(comp, kindK);
            this.composerResizeStartScaleMulti[i] = elK != null ? this.composerElementScale(elK) : 1.0F;
            this.composerResizeStartScaleMultiY[i] = elK != null ? this.composerElementScaleY(elK) : 1.0F;
            this.composerResizeStartOffX[i] = elK != null ? this.composerOffsetX(elK) : 0.0F;
            this.composerResizeStartOffY[i] = elK != null ? this.composerOffsetY(elK) : 0.0F;
            Float natY = startNatY.get(kindK);
            this.composerResizeStartWorldX[i] = this.composerResizeStartGroupOffX + this.composerResizeStartOffX[i];
            this.composerResizeStartWorldY[i] = (natY != null ? natY : 0.0F) + this.composerResizeStartGroupOffY + this.composerResizeStartOffY[i];
         }
      }
   }

   private int[] composerCanvasInnerRect() {
      int x0 = this.composerCanvasX + 10;
      int y0 = this.composerCanvasY + 26;
      int x1 = x0 + Math.max(1, this.composerCanvasW - 20);
      int y1 = y0 + Math.max(1, this.composerCanvasH - 34);
      return new int[]{x0, y0, x1, y1};
   }

   private int composerGutterPx() {
      return Math.max(4, Math.round(6.0F * Math.max(1.0F, this.screenScale)));
   }

   private float[] composerOffsetXRange(WwConfig cfg, LabelComposition comp, int elemScreenW) {
      return new float[]{-100000.0F, 100000.0F};
   }

   private float[] composerOffsetYRange(WwConfig cfg, LabelComposition comp, String kind, int elemScreenH) {
      return new float[]{-100000.0F, 100000.0F};
   }

   private float composerStackCenterY(WwConfig cfg, LabelComposition comp, String kind) {
      WaypointOverlayLabelRenderer.CompositionLayout layout = this.composerLayout(cfg, comp);
      if (cfg != null && comp != null && layout != null) {
         WaypointOverlayLabelRenderer.CompositionElementLayout element = layout.elementForKind(kind);
         if (element != null) {
            float previewScale = Math.max(0.01F, this.composerPreviewScale(cfg));
            return this.composerCanvasViewCenterY(cfg) + (element.naturalCenterY + comp.groupOffsetY) * previewScale;
         }
      }
      return this.composerCanvasViewCenterY(cfg);
   }

   private float[] composerClampGroupDelta(WwConfig cfg, LabelComposition comp, float[] startOffX, float[] startOffY, float dxWorld, float dyWorld) {
      float outDx = dxWorld;
      float outDy = dyWorld;

      for (String k : this.composerSelection) {
         int i = this.composerKindIndex(k);
         if (i >= 0 && this.composerElScreenW[i] > 0 && this.composerElScreenH[i] > 0) {
            float[] rx = this.composerOffsetXRange(cfg, comp, this.composerElScreenW[i]);
            float[] ry = this.composerOffsetYRange(cfg, comp, k, this.composerElScreenH[i]);
            float sx = startOffX[i];
            float sy = startOffY[i];
            if (outDx > 0.0F) {
               outDx = Math.min(outDx, rx[1] - sx);
            } else if (outDx < 0.0F) {
               outDx = Math.max(outDx, rx[0] - sx);
            }

            if (outDy > 0.0F) {
               outDy = Math.min(outDy, ry[1] - sy);
            } else if (outDy < 0.0F) {
               outDy = Math.max(outDy, ry[0] - sy);
            }
         }
      }

      return new float[]{outDx, outDy};
   }

   private void composerClampElementOffsets(WwConfig cfg, LabelComposition comp, String kind) {
      Object el = this.composerElementForKind(comp, kind);
      if (el != null) {
         int idx = this.composerKindIndex(kind);
         if (idx >= 0) {
            if (this.composerElScreenW[idx] <= 0 || this.composerElScreenH[idx] <= 0) {
               this.composerComputeElementRects(cfg, comp);
            }

            float[] rx = this.composerOffsetXRange(cfg, comp, Math.max(1, this.composerElScreenW[idx]));
            float[] ry = this.composerOffsetYRange(cfg, comp, kind, Math.max(1, this.composerElScreenH[idx]));
            float ox = Mth.clamp(this.composerOffsetX(el), rx[0], rx[1]);
            float oy = Mth.clamp(this.composerOffsetY(el), ry[0], ry[1]);
            this.composerSetOffsets(el, ox, oy);
         }
      }
   }

   private boolean composerCanvasInnerContains(double mouseX, double mouseY) {
      int canvasInnerX = this.composerCanvasX + 10;
      int canvasInnerY = this.composerCanvasY + 26;
      int canvasInnerW = Math.max(1, this.composerCanvasW - 20);
      int canvasInnerH = Math.max(1, this.composerCanvasH - 34);
      return mouseX >= canvasInnerX && mouseX <= canvasInnerX + canvasInnerW && mouseY >= canvasInnerY && mouseY <= canvasInnerY + canvasInnerH;
   }

   private int composerHandleDraw() {
      return Math.max(4, Math.round(4.0F * Math.max(1.0F, this.screenScale)));
   }

   private int composerHandleHit() {
      return Math.max(9, Math.round(7.0F * Math.max(1.0F, this.screenScale)));
   }

   private float composerSnapThreshold() {
      return Math.max(5.0F, 4.0F * Math.max(1.0F, this.screenScale));
   }

   private int composerCheckerTileSize(int w, int h) {
      int area = Math.max(0, w) * Math.max(0, h);
      if (area > 900000) {
         return 32;
      }
      if (area > 450000) {
         return 24;
      }
      if (area > 220000) {
         return 16;
      }
      return 8;
   }

   private float[] composerComputeSnap(float[] startBox, float dxIn, float dyIn) {
      this.composerSnapGX = Float.NaN;
      this.composerSnapGY = Float.NaN;
      if (startBox != null && startBox[2] > 0.0F && startBox[3] > 0.0F) {
         float thr = this.composerSnapThreshold();
         float rawL = this.composerSnapStartL + dxIn;
         float rawCX = this.composerSnapStartCX + dxIn;
         float rawR = this.composerSnapStartR + dxIn;
         float rawT = this.composerSnapStartT + dyIn;
         float rawCY = this.composerSnapStartCY + dyIn;
         float rawB = this.composerSnapStartB + dyIn;
         float dxOut = dxIn;
         float dyOut = dyIn;
         float sxDelta = Float.NaN;
         float sxGuide = Float.NaN;
         if (this.composerSnapLockAnchorX != 0 && Float.isFinite(this.composerSnapLockTargetX)) {
            float startA = this.anchorXStart(this.composerSnapLockAnchorX);
            float rawA = this.anchorXRaw(this.composerSnapLockAnchorX, rawL, rawCX, rawR);
            float exit = this.composerSnapLockTierX == 0 ? thr * 4.0F : thr * 2.0F;
            if (Math.abs(this.composerSnapLockTargetX - rawA) <= exit) {
               sxDelta = this.composerSnapLockTargetX - startA;
               sxGuide = this.composerSnapLockTargetX;
            } else {
               this.composerSnapLockAnchorX = 0;
               this.composerSnapLockTargetX = Float.NaN;
            }
         }

         if (!Float.isFinite(sxDelta)) {
            float[] sx = this.composerPickSnapX(rawL, rawCX, rawR, thr);
            if (Float.isFinite(sx[0])) {
               int anchor = (int)sx[2];
               int tier = (int)sx[3];
               float startA = this.anchorXStart(anchor);
               sxDelta = sx[1] - startA;
               sxGuide = sx[1];
               this.composerSnapLockAnchorX = anchor;
               this.composerSnapLockTierX = tier;
               this.composerSnapLockTargetX = sx[1];
            }
         }

         if (Float.isFinite(sxDelta)) {
            dxOut = sxDelta;
            this.composerSnapGX = sxGuide;
         }

         float syDelta = Float.NaN;
         float syGuide = Float.NaN;
         if (this.composerSnapLockAnchorY != 0 && Float.isFinite(this.composerSnapLockTargetY)) {
            float startA = this.anchorYStart(this.composerSnapLockAnchorY);
            float rawA = this.anchorYRaw(this.composerSnapLockAnchorY, rawT, rawCY, rawB);
            float exit = this.composerSnapLockTierY == 0 ? thr * 4.0F : thr * 2.0F;
            if (Math.abs(this.composerSnapLockTargetY - rawA) <= exit) {
               syDelta = this.composerSnapLockTargetY - startA;
               syGuide = this.composerSnapLockTargetY;
            } else {
               this.composerSnapLockAnchorY = 0;
               this.composerSnapLockTargetY = Float.NaN;
            }
         }

         if (!Float.isFinite(syDelta)) {
            float[] sy = this.composerPickSnapY(rawT, rawCY, rawB, thr);
            if (Float.isFinite(sy[0])) {
               int anchor = (int)sy[2];
               int tier = (int)sy[3];
               float startA = this.anchorYStart(anchor);
               syDelta = sy[1] - startA;
               syGuide = sy[1];
               this.composerSnapLockAnchorY = anchor;
               this.composerSnapLockTierY = tier;
               this.composerSnapLockTargetY = sy[1];
            }
         }

         if (Float.isFinite(syDelta)) {
            dyOut = syDelta;
            this.composerSnapGY = syGuide;
         }

         return new float[]{dxOut, dyOut};
      } else {
         return new float[]{dxIn, dyIn};
      }
   }

   private float anchorXStart(int anchor) {
      return switch (anchor) {
         case 1 -> this.composerSnapStartL;
         case 2 -> this.composerSnapStartCX;
         case 3 -> this.composerSnapStartR;
         default -> this.composerSnapStartCX;
      };
   }

   private float anchorXRaw(int anchor, float L, float CX, float R) {
      return switch (anchor) {
         case 1 -> L;
         case 2 -> CX;
         case 3 -> R;
         default -> CX;
      };
   }

   private float anchorYStart(int anchor) {
      return switch (anchor) {
         case 1 -> this.composerSnapStartT;
         case 2 -> this.composerSnapStartCY;
         case 3 -> this.composerSnapStartB;
         default -> this.composerSnapStartCY;
      };
   }

   private float anchorYRaw(int anchor, float T, float CY, float B) {
      return switch (anchor) {
         case 1 -> T;
         case 2 -> CY;
         case 3 -> B;
         default -> CY;
      };
   }

   private float[] composerPickSnapX(float L, float CX, float R, float thr) {
      float t = this.composerCanvasCenterX();
      float d = t - CX;
      if (Math.abs(d) <= thr) {
         return new float[]{d, t, 2.0F, 0.0F};
      } else {
         t = Float.NaN;
         d = Float.NaN;

         for (int other = 0; other < 3; other++) {
            String ok = this.composerKindForIndex(other);
            if (!ok.isEmpty() && !this.composerSelection.contains(ok) && this.composerElScreenWF[other] > 0.0F && this.composerElScreenHF[other] > 0.0F) {
               float tx = this.composerElScreenXF[other] + this.composerElScreenWF[other] / 2.0F;
               float dx = tx - CX;
               if (Math.abs(dx) <= thr && (!Float.isFinite(t) || Math.abs(dx) < Math.abs(t))) {
                  t = dx;
                  d = tx;
               }
            }
         }

         if (Float.isFinite(t)) {
            return new float[]{t, d, 2.0F, 1.0F};
         } else {
            int[] inner = this.composerCanvasInnerRect();
            int gutter = this.composerGutterPx();
            float leftTarget = inner[0] + gutter;
            float rightTarget = inner[2] - gutter;
            float bestD = Float.NaN;
            float bestT = Float.NaN;
            int bestA = 1;
            float dx = leftTarget - L;
            if (Math.abs(dx) <= thr) {
               bestD = dx;
               bestT = leftTarget;
               bestA = 1;
            }

            dx = rightTarget - R;
            if (Math.abs(dx) <= thr && (!Float.isFinite(bestD) || Math.abs(dx) < Math.abs(bestD))) {
               bestD = dx;
               bestT = rightTarget;
               bestA = 3;
            }

            if (Float.isFinite(bestD)) {
               return new float[]{bestD, bestT, bestA, 1.0F};
            } else {
               t = Float.NaN;
               d = Float.NaN;
               int bestAx = 1;

               for (int otherx = 0; otherx < 3; otherx++) {
                  String ok = this.composerKindForIndex(otherx);
                  if (!ok.isEmpty() && !this.composerSelection.contains(ok) && this.composerElScreenWF[otherx] > 0.0F && this.composerElScreenHF[otherx] > 0.0F) {
                     bestT = this.composerElScreenXF[otherx];
                     float pR = bestT + this.composerElScreenWF[otherx];
                     float[][] pairs = new float[][]{{bestT, L, 1.0F}, {bestT, R, 3.0F}, {pR, L, 1.0F}, {pR, R, 3.0F}};

                     for (float[] pair : pairs) {
                        float tx = pair[0];
                        float p = pair[1];
                        int anchorId = (int)pair[2];
                        float dxx = tx - p;
                        if (Math.abs(dxx) <= thr && (!Float.isFinite(t) || Math.abs(dxx) < Math.abs(t))) {
                           t = dxx;
                           d = tx;
                           bestAx = anchorId;
                        }
                     }
                  }
               }

               return Float.isFinite(t) ? new float[]{t, d, bestAx, 1.0F} : new float[]{Float.NaN, Float.NaN, 0.0F, 1.0F};
            }
         }
      }
   }

   private float[] composerPickSnapY(float T, float CY, float B, float thr) {
      float t = this.composerCanvasCenterY();
      float d = t - CY;
      if (Math.abs(d) <= thr) {
         return new float[]{d, t, 2.0F, 0.0F};
      } else {
         t = Float.NaN;
         d = Float.NaN;

         for (int other = 0; other < 3; other++) {
            String ok = this.composerKindForIndex(other);
            if (!ok.isEmpty() && !this.composerSelection.contains(ok) && this.composerElScreenWF[other] > 0.0F && this.composerElScreenHF[other] > 0.0F) {
               float tx = this.composerElScreenYF[other] + this.composerElScreenHF[other] / 2.0F;
               float dx = tx - CY;
               if (Math.abs(dx) <= thr && (!Float.isFinite(t) || Math.abs(dx) < Math.abs(t))) {
                  t = dx;
                  d = tx;
               }
            }
         }

         if (Float.isFinite(t)) {
            return new float[]{t, d, 2.0F, 1.0F};
         } else {
            int[] inner = this.composerCanvasInnerRect();
            int gutter = this.composerGutterPx();
            float topTarget = inner[1] + gutter;
            float bottomTarget = inner[3] - gutter;
            float bestD = Float.NaN;
            float bestT = Float.NaN;
            int bestA = 1;
            float dx = topTarget - T;
            if (Math.abs(dx) <= thr) {
               bestD = dx;
               bestT = topTarget;
               bestA = 1;
            }

            dx = bottomTarget - B;
            if (Math.abs(dx) <= thr && (!Float.isFinite(bestD) || Math.abs(dx) < Math.abs(bestD))) {
               bestD = dx;
               bestT = bottomTarget;
               bestA = 3;
            }

            if (Float.isFinite(bestD)) {
               return new float[]{bestD, bestT, bestA, 1.0F};
            } else {
               t = Float.NaN;
               d = Float.NaN;
               int bestAx = 1;

               for (int otherx = 0; otherx < 3; otherx++) {
                  String ok = this.composerKindForIndex(otherx);
                  if (!ok.isEmpty() && !this.composerSelection.contains(ok) && this.composerElScreenWF[otherx] > 0.0F && this.composerElScreenHF[otherx] > 0.0F) {
                     bestT = this.composerElScreenYF[otherx];
                     float pB = bestT + this.composerElScreenHF[otherx];
                     float[][] pairs = new float[][]{{bestT, T, 1.0F}, {bestT, B, 3.0F}, {pB, T, 1.0F}, {pB, B, 3.0F}};

                     for (float[] pair : pairs) {
                        float tx = pair[0];
                        float p = pair[1];
                        int anchorId = (int)pair[2];
                        float dxx = tx - p;
                        if (Math.abs(dxx) <= thr && (!Float.isFinite(t) || Math.abs(dxx) < Math.abs(t))) {
                           t = dxx;
                           d = tx;
                           bestAx = anchorId;
                        }
                     }
                  }
               }

               return Float.isFinite(t) ? new float[]{t, d, bestAx, 1.0F} : new float[]{Float.NaN, Float.NaN, 0.0F, 1.0F};
            }
         }
      }
   }

   private int composerMarqueeThreshold() {
      return Math.max(3, Math.round(2.0F * Math.max(1.0F, this.screenScale)));
   }

   private String composerHitElement(double mouseX, double mouseY, LabelComposition comp) {
      List<String> kinds = this.composerKinds(comp);

      for (int i = kinds.size() - 1; i >= 0; i--) {
         String kind = kinds.get(i);
         int idx = this.composerKindIndex(kind);
         if (idx < 0 || this.composerElScreenWF[idx] <= 0.0F || this.composerElScreenHF[idx] <= 0.0F) {
            continue;
         }
         float halfW = this.composerElScreenWF[idx] * 0.5F;
         float halfH = this.composerElScreenHF[idx] * 0.5F;
         // Tolerance scales with element so tiny elements don't get a hitbox that dwarfs the visual.
         float tol = Math.min(2.0F, 0.25F * Math.min(halfW, halfH));
         float cx = this.composerElScreenXF[idx] + halfW;
         float cy = this.composerElScreenYF[idx] + halfH;
         Object el = this.composerElementForKind(comp, kind);
         if (el instanceof ShapeElement sh) {
            // Un-rotate the cursor into the shape's local frame, then test against the primitive
            float lx = (float)(mouseX - cx);
            float ly = (float)(mouseY - cy);
            if (sh.rotationDeg != 0) {
               double rad = -Math.toRadians(sh.rotationDeg);
               double rc = Math.cos(rad);
               double rs = Math.sin(rad);
               float nx = (float)(lx * rc - ly * rs);
               float ny = (float)(lx * rs + ly * rc);
               lx = nx;
               ly = ny;
            }
            if (this.shapePrimitiveContains(sh.type, lx, ly, halfW, halfH, tol)) {
               return kind;
            }
         } else if (mouseX >= cx - halfW - tol
            && mouseX <= cx + halfW + tol
            && mouseY >= cy - halfH - tol
            && mouseY <= cy + halfH + tol) {
            return kind;
         }
      }

      return "";
   }

   private boolean shapePrimitiveContains(ShapeElement.Type type, float lx, float ly, float halfW, float halfH, float tol) {
      float ax = halfW + tol;
      float ay = halfH + tol;
      if (Math.abs(lx) > ax || Math.abs(ly) > ay) return false;
      switch (type) {
         case SQUARE:
            return true;
         case CIRCLE: {
            if (ax <= 0.0F || ay <= 0.0F) return false;
            float nx = lx / ax;
            float ny = ly / ay;
            return nx * nx + ny * ny <= 1.0F;
         }
         case DIAMOND: {
            if (ax <= 0.0F || ay <= 0.0F) return false;
            return Math.abs(lx) / ax + Math.abs(ly) / ay <= 1.0F;
         }
         case TRIANGLE: {
            // Point-up: apex at (0, -halfH), base at y = +halfH.
            if (ay <= 0.0F) return false;
            float yT = (ly + ay) / (2.0F * ay);
            yT = Mth.clamp(yT, 0.0F, 1.0F);
            float xMax = ax * yT;
            return Math.abs(lx) <= xMax + tol;
         }
         default:
            return true;
      }
   }

   private boolean composerHitSelectedHandle(double mouseX, double mouseY) {
      return this.composerHitSelectedHandleIndex(mouseX, mouseY) >= 0;
   }

   /**
    * Returns the handle index 0..7 (TL, T, TR, R, BR, B, BL, L) that contains the cursor,
    * or -1 if none. Indices match {@link #composerHandleCenters}.
    */
   private int composerHitSelectedHandleIndex(double mouseX, double mouseY) {
      if (this.composerSelectedKind == null || this.composerSelectedKind.isBlank()) return -1;
      int idx = this.composerKindIndex(this.composerSelectedKind);
      if (idx < 0 || this.composerElScreenW[idx] <= 0 || this.composerElScreenH[idx] <= 0) return -1;
      int[] c = this.composerHandleCenters(
         this.composerElScreenX[idx], this.composerElScreenY[idx], this.composerElScreenW[idx], this.composerElScreenH[idx]
      );
      WwConfig cfg = wWaypointsClient.getConfig();
      boolean[] visibleMask = cfg != null && cfg.defaultLabelComposition != null
         ? this.composerHandleVisibilityForKind(cfg.defaultLabelComposition, this.composerSelectedKind)
         : null;
      int handle = this.composerHandleHit();
      for (int i = 0; i < c.length; i += 2) {
         int handleIdx = i / 2;
         if (visibleMask != null && handleIdx < visibleMask.length && !visibleMask[handleIdx]) {
            continue;
         }
         if (Math.abs(mouseX - c[i]) <= handle && Math.abs(mouseY - c[i + 1]) <= handle) {
            return handleIdx;
         }
      }
      return -1;
   }

   private void composerUpdateDrag(WwConfig cfg, LabelComposition comp, double mouseX, double mouseY) {
      if (!this.composerSelection.isEmpty()) {
         float previewScale = Math.max(0.01F, this.composerPreviewScale(cfg));
         float dxPixels = (float)(mouseX - this.composerDragStartMx);
         float dyPixels = (float)(mouseY - this.composerDragStartMy);
         if (cfg != null && cfg.labelStylistAlwaysCenterHorizontally) {
            dxPixels = 0.0F;
         }
         this.composerSnapGX = Float.NaN;
         this.composerSnapGY = Float.NaN;
         if (!isCtrlDown()) {
            float[] b = this.composerSelectionBoundsF();
            if (b != null) {
               float[] snapped = this.composerComputeSnap(b, dxPixels, dyPixels);
               dxPixels = snapped[0];
               dyPixels = snapped[1];
            }
         }

         float worldDx = dxPixels / previewScale;
         float worldDy = dyPixels / previewScale;
         if (cfg != null && cfg.labelStylistAlwaysCenterHorizontally) {
            worldDx = 0.0F;
         }
         float[] clamped = this.composerClampGroupDelta(cfg, comp, this.composerDragStartOffX, this.composerDragStartOffY, worldDx, worldDy);
         worldDx = clamped[0];
         worldDy = clamped[1];

         for (String kind : this.composerSelection) {
            int idx = this.composerKindIndex(kind);
            if (idx >= 0) {
               Object el = this.composerElementForKind(comp, kind);
               if (el != null) {
                  this.composerSetOffsets(el, this.composerDragStartOffX[idx] + worldDx, this.composerDragStartOffY[idx] + worldDy);
               }
            }
         }

         if (cfg != null && cfg.labelStylistAlwaysCenterHorizontally) {
            this.composerCenterElementKindsIndividuallyX(cfg, comp, this.composerSelection);
         }
         this.composerComputeElementRects(cfg, comp);
      }
   }

   private void composerApplySelectionScaleFromSnapshot(
      WwConfig cfg,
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
      if (cfg == null || comp == null || selectedKinds == null || selectedKinds.isEmpty()) {
         return;
      }
      float f = Math.max(0.02F, factor);
      for (int i = 0; i < 4; i++) {
         String kind = this.composerKindForIndex(i);
         Object el = this.composerElementForKind(comp, kind);
         if (el == null) {
            continue;
         }
         if (selectedKinds.contains(kind)) {
            if (el instanceof ShapeElement sh) {
               this.composerSetShapeScale(sh, startScaleX[i] * f, startScaleY[i] * f);
            } else {
               this.composerSetElementScale(el, startScaleX[i] * f);
            }
         } else {
            if (el instanceof ShapeElement sh) {
               this.composerSetShapeScale(sh, startScaleX[i], startScaleY[i]);
            } else {
               this.composerSetElementScale(el, startScaleX[i]);
            }
         }
      }

      Map<String, Float> postNat = this.composerNaturalYWorld(cfg, comp);
      for (int i = 0; i < 4; i++) {
         String kind = this.composerKindForIndex(i);
         Object el = this.composerElementForKind(comp, kind);
         if (el == null) {
            continue;
         }
         Float natY = postNat.get(kind);
         float targetX = startWorldX[i];
         float targetY = startWorldY[i];
         if (selectedKinds.contains(kind)) {
            targetX = (float)(centerWorldX + (startWorldX[i] - centerWorldX) * f);
            targetY = (float)(centerWorldY + (startWorldY[i] - centerWorldY) * f);
         }
         this.composerSetOffsets(el, targetX - comp.groupOffsetX, targetY - (natY != null ? natY : 0.0F) - comp.groupOffsetY);
      }

      this.composerComputeElementRects(cfg, comp);
   }

   private void composerRestoreCentersFromResizeSnapshot(WwConfig cfg, LabelComposition comp) {
      if (cfg == null || comp == null) {
         return;
      }
      Map<String, Float> postNat = this.composerNaturalYWorld(cfg, comp);
      for (int i = 0; i < 4; i++) {
         String kind = this.composerKindForIndex(i);
         Object el = this.composerElementForKind(comp, kind);
         if (el == null) {
            continue;
         }
         Float natY = postNat.get(kind);
         this.composerSetOffsets(
            el,
            this.composerResizeStartWorldX[i] - comp.groupOffsetX,
            this.composerResizeStartWorldY[i] - (natY != null ? natY : 0.0F) - comp.groupOffsetY
         );
      }
   }

   private void composerUpdateResize(WwConfig cfg, LabelComposition comp, double mouseX, double mouseY) {
      if (!this.composerSelection.isEmpty()) {
         double curOffX = mouseX - this.composerResizeCenterX;
         double curOffY = mouseY - this.composerResizeCenterY;
         double projRaw = curOffX * this.composerResizeOutX + curOffY * this.composerResizeOutY;
         double proj = Math.max(6.0, projRaw);
         double startProj = Math.max(6.0, this.composerResizeStartProj);
         float f = (float)(proj / startProj);
         f = Math.max(0.02F, f);
         boolean singleSelect = this.composerSelectionSize() < 2;
         if (!singleSelect) {
            float effF = f;
            for (int i = 0; i < 4; i++) {
               String kk = this.composerKindForIndex(i);
               if (!this.composerSelection.contains(kk)) continue;
               float cs = Math.max(1.0E-4F, this.composerResizeStartScaleMulti[i]);
               effF = Math.min(effF, COMPOSER_ELEMENT_SCALE_MAX / cs);
               effF = Math.max(effF, COMPOSER_ELEMENT_SCALE_MIN / cs);
            }
            this.composerApplySelectionScaleFromSnapshot(
               cfg,
               comp,
               this.composerSelection,
               this.composerResizeStartScaleMulti,
               this.composerResizeStartScaleMultiY,
               this.composerResizeStartWorldX,
               this.composerResizeStartWorldY,
               this.composerResizeStartCenterWorldX,
               this.composerResizeStartCenterWorldY,
               effF
            );
            for (String kindx : this.composerSelection) {
               this.composerClampElementOffsets(cfg, comp, kindx);
            }
            this.composerComputeElementRects(cfg, comp);
            return;
         } else {
            String primary = this.composerSelectionPrimary();
            Object selected = this.composerElementForKind(comp, primary);
            if (selected == null) {
               return;
            }

            if (selected instanceof ShapeElement sh && this.composerResizeHandleIdx >= 0) {
               // Handle indices: 0=TL, 1=T, 2=TR, 3=R, 4=BR, 5=B, 6=BL, 7=L
               int hi = this.composerResizeHandleIdx;
               boolean corner = hi == 0 || hi == 2 || hi == 4 || hi == 6;
               boolean affectsX = !corner && (hi == 3 || hi == 7);
               boolean affectsY = !corner && (hi == 1 || hi == 5);
               int signX = (hi == 2 || hi == 3 || hi == 4) ? 1 : (hi == 0 || hi == 6 || hi == 7) ? -1 : 0;
               int signY = (hi == 4 || hi == 5 || hi == 6) ? 1 : (hi == 0 || hi == 1 || hi == 2) ? -1 : 0;
               float fX = 1.0F;
               float fY = 1.0F;
               if (corner) {
                  this.composerSetShapeScale(sh, this.composerResizeStartScale * f, this.composerResizeStartScaleY * f);
                  this.composerRestoreCentersFromResizeSnapshot(cfg, comp);
                  this.composerComputeElementRects(cfg, comp);
                  for (String kindx : this.composerSelection) {
                     this.composerClampElementOffsets(cfg, comp, kindx);
                  }
                  this.composerComputeElementRects(cfg, comp);
                  return;
               }
               if (affectsX && this.composerResizeStartHalfW > 1.0E-3F) {
                  fX = (float)(signX * curOffX) / this.composerResizeStartHalfW;
                  fX = Mth.clamp(fX, 0.05F, 16.0F);
               }
               if (affectsY && this.composerResizeStartHalfH > 1.0E-3F) {
                  fY = (float)(signY * curOffY) / this.composerResizeStartHalfH;
                  fY = Mth.clamp(fY, 0.05F, 16.0F);
               }
               // Map screen-axis factors to un-rotated scaleX/scaleY based on rotation.
               // For 90°/270°, the rotated bbox swaps axes: screen-X stretches un-rotated Y and vice versa.
               int rotMod = ((sh.rotationDeg % 360) + 360) % 360;
               float scaleXNew;
               float scaleYNew;
               if (rotMod == 90 || rotMod == 270) {
                  scaleXNew = this.composerResizeStartScale  * fY;
                  scaleYNew = this.composerResizeStartScaleY * fX;
               } else {
                  scaleXNew = this.composerResizeStartScale  * fX;
                  scaleYNew = this.composerResizeStartScaleY * fY;
               }
               this.composerSetShapeScale(sh, scaleXNew, scaleYNew);
            } else {
               this.composerSetElementScale(selected, this.composerResizeStartScale * f);
            }
         }

         this.composerRestoreCentersFromResizeSnapshot(cfg, comp);
         this.composerComputeElementRects(cfg, comp);

         for (String kindx : this.composerSelection) {
            this.composerClampElementOffsets(cfg, comp, kindx);
         }

         this.composerComputeElementRects(cfg, comp);
      }
   }

   private String composerKindForIndex(int idx) {
      return switch (idx) {
         case 0 -> "icon";
         case 1 -> "text";
         case 2 -> "distance";
         case 3 -> "shape";
         default -> "";
      };
   }

   private int[] composerMarqueeRect() {
      if (!this.composerMarqueeActive) {
         return null;
      } else {
         double dx = this.composerMarqueeCurX - this.composerMarqueeStartX;
         double dy = this.composerMarqueeCurY - this.composerMarqueeStartY;
         if (Math.hypot(dx, dy) < this.composerMarqueeThreshold()) {
            return null;
         } else {
            int x0 = (int)Math.round(Math.min(this.composerMarqueeStartX, this.composerMarqueeCurX));
            int y0 = (int)Math.round(Math.min(this.composerMarqueeStartY, this.composerMarqueeCurY));
            int x1 = (int)Math.round(Math.max(this.composerMarqueeStartX, this.composerMarqueeCurX));
            int y1 = (int)Math.round(Math.max(this.composerMarqueeStartY, this.composerMarqueeCurY));
            return new int[]{x0, y0, x1 - x0, y1 - y0};
         }
      }
   }

   private void composerCommitMarquee() {
      int[] r = this.composerMarqueeRect();
      if (r != null) {
         int mx0 = r[0];
         int my0 = r[1];
         int mx1 = r[0] + r[2];
         int my1 = r[1] + r[3];
         LinkedHashSet<String> hits = new LinkedHashSet<>();

         for (int i = 0; i < 4; i++) {
            if (this.composerElScreenWF[i] > 0.0F && this.composerElScreenHF[i] > 0.0F) {
               float ex0 = this.composerElScreenXF[i];
               float ey0 = this.composerElScreenYF[i];
               float ex1 = ex0 + this.composerElScreenWF[i];
               float ey1 = ey0 + this.composerElScreenHF[i];
               if (ex1 >= mx0 && ex0 <= mx1 && ey1 >= my0 && ey0 <= my1) {
                  hits.add(this.composerKindForIndex(i));
               }
            }
         }

         this.composerSelection.clear();
         if (this.composerMarqueeAdditive) {
            this.composerSelection.addAll(this.composerMarqueeBaseline);

            for (String k : hits) {
               if (this.composerMarqueeBaseline.contains(k)) {
                  this.composerSelection.remove(k);
               } else {
                  this.composerSelection.add(k);
               }
            }
         } else {
            this.composerSelection.addAll(hits);
         }

         this.composerSelectedKind = this.composerSelection.isEmpty() ? "" : this.composerSelection.iterator().next();
      }
   }

   private int addStylistSectionHeader(int y, String text, int x, int w) {
      if (text == null) {
         text = "";
      }

      this.currentSectionHeader = text;
      if (this.searchFilterMode) {
         this.pendingSearchSectionHeader = text;
         return y;
      } else {
         this.stylistRowTexts.add(new WwSettingsScreen.RowText(y, text, null, null, 0, x, Math.max(0, w), -11756801, -7364429, null));
         return y + 16;
      }
   }

   private void updateStylistColorLabelsDependentUi() {
      WwConfig cfg = wWaypointsClient.getConfig();
      if (cfg != null) {
         boolean enabled = cfg.defaultLabelComposition != null && this.composerHasPreviewColorUsers(cfg.defaultLabelComposition);
         if (!enabled) {
            this.stylistHsvDragSv = false;
            this.stylistHsvDragHue = false;
         }

         this.updateStylistLeftScrollPositions();
      }
   }

   private int addStylistSettingRow(
      int y, int rowH, int rowGap, int labelX, int labelW, int controlX, int controlW, String label, String description, AbstractWidget control
   ) {
      if (!this.matchesSearchRow(label, description)) {
         return y;
      } else {
         y = this.flushSearchHeaders(y);
         if (this.searchFilterMode) {
            int pad = 20;
            int innerX = this.panelLeft + pad;
            int innerW = Math.max(1, this.panelWidth - pad * 2);
            int searchControlW = this.preferredSearchControlWidth(control, Math.max(140, controlW));
            int gap = 18;
            int searchLabelW = Math.min(420, Math.max(200, innerW - searchControlW - gap));
            int searchControlX = innerX + searchLabelW + gap;
            if (searchControlX + searchControlW > this.panelRight - pad) {
               searchControlX = this.panelRight - pad - searchControlW;
               searchLabelW = Math.max(0, searchControlX - innerX - gap);
            }

            if (control != null) {
               control.setX(searchControlX);
               control.setY(y);
               control.setWidth(searchControlW);
               control.setHeight(rowH);
               this.addRenderableWidget(control);
               this.registerStylistLeftScrollWidget(control);
            }

            this.searchRowTextAllowed = true;
            int extra = this.addStylistRowText(y, label, description, innerX, searchLabelW, rowH);
            this.searchRowTextAllowed = false;
            int rowHeight = rowH + extra;
            if (control != null) {
               control.setY(y + Math.max(0, (rowHeight - rowH) / 2));
            }

            String meta = this.currentSearchMetaLine();
            int targetY = y + this.searchTitleOffset(meta, searchLabelW);
            this.searchJumpTargets
               .add(
                  new WwSettingsScreen.SearchJumpTarget(
                     this.page, this.currentSectionHeader, label, innerX, targetY, Math.max(18, searchLabelW), this.font != null ? 9 + 4 : rowH
                  )
               );
            return y + rowHeight + rowGap + this.searchResultExtraGap();
         } else if (this.stylistCompactRows) {
            String meta = this.currentSearchMetaLine();
            this.searchRowTextAllowed = true;
            int extra = this.addStylistRowText(y, label, description, this.stylistRowLabelX, this.stylistRowLabelW, rowH);
            this.searchRowTextAllowed = false;
            int textBlockHeight = rowH + extra;
            int compactControlY = y + textBlockHeight + 4;
            if (control != null) {
               control.setX(this.stylistRowControlX);
               control.setY(compactControlY);
               control.setWidth(this.stylistRowControlW);
               control.setHeight(rowH);
               this.addRenderableWidget(control);
               this.registerStylistLeftScrollWidget(control);
            }

            int rowHeight = compactControlY + rowH - y;
            if (this.searchFilterMode) {
               int targetY = y + this.searchTitleOffset(meta, this.stylistRowLabelW);
               this.searchJumpTargets
                  .add(
                     new WwSettingsScreen.SearchJumpTarget(
                        this.page,
                        this.currentSectionHeader,
                        label,
                        this.stylistRowLabelX,
                        targetY,
                        Math.max(18, this.stylistRowLabelW),
                        this.font != null ? 9 + 4 : rowH
                     )
                  );
            } else if (this.matchesJumpHighlight(label)) {
               this.jumpHighlightBaseX = this.stylistRowLabelX - 6;
               this.jumpHighlightBaseY = y - 3;
               this.jumpHighlightW = Math.max(1, this.stylistRowControlX + this.stylistRowControlW - this.stylistRowLabelX + 12);
               this.jumpHighlightH = rowHeight + 6;
            }

            return compactControlY + rowH + rowGap + this.searchResultExtraGap();
         } else {
            if (control != null) {
               control.setX(controlX);
               control.setY(y);
               control.setWidth(controlW);
               control.setHeight(rowH);
               this.addRenderableWidget(control);
               this.registerStylistLeftScrollWidget(control);
            }

            this.searchRowTextAllowed = true;
            int extrax = this.addStylistRowText(y, label, description, labelX, labelW, rowH);
            this.searchRowTextAllowed = false;
            int rowHeight = rowH + extrax;
            if (this.searchFilterMode) {
               if (control != null) {
                  control.setY(y + Math.max(0, (rowHeight - rowH) / 2));
               }

               String metax = this.currentSearchMetaLine();
               int targetY = y + this.searchTitleOffset(metax, labelW);
               this.searchJumpTargets
                  .add(
                     new WwSettingsScreen.SearchJumpTarget(
                        this.page, this.currentSectionHeader, label, labelX, targetY, Math.max(18, labelW), this.font != null ? 9 + 4 : rowH
                     )
                  );
            } else if (this.matchesJumpHighlight(label)) {
               this.jumpHighlightBaseX = labelX - 6;
               this.jumpHighlightBaseY = y - 3;
               this.jumpHighlightW = Math.max(1, controlX + controlW - labelX + 12);
               this.jumpHighlightH = rowHeight + 6;
            }

            return y + rowH + rowGap + extrax + this.searchResultExtraGap();
         }
      }
   }

   private int addStylistToggleRow(
      int y,
      int rowH,
      int rowGap,
      int labelX,
      int labelW,
      int controlX,
      int controlW,
      String label,
      String description,
      BooleanSupplier getter,
      Consumer<Boolean> setter,
      boolean enabled
   ) {
      if (!this.matchesSearchRow(label, description)) {
         return y;
      } else {
         y = this.flushSearchHeaders(y);
         if (this.searchFilterMode) {
            int pad = 20;
            int innerX = this.panelLeft + pad;
            int innerW = Math.max(1, this.panelWidth - pad * 2);
            int toggleW = Math.max(42, rowH * 2);
            int toggleH = Math.max(14, rowH - 2);
            int gap = 18;
            int searchLabelW = Math.min(420, Math.max(200, innerW - toggleW - gap));
            int searchControlX = innerX + searchLabelW + gap;
            if (searchControlX + toggleW > this.panelRight - pad) {
               searchControlX = this.panelRight - pad - toggleW;
               searchLabelW = Math.max(0, searchControlX - innerX - gap);
            }

            GlassyToggle toggle = new GlassyToggle(searchControlX, y + (rowH - toggleH) / 2, toggleW, toggleH, getter, setter);
            toggle.active = enabled;
            this.addRenderableWidget(toggle);
            this.registerStylistLeftScrollWidget(toggle);
            this.searchRowTextAllowed = true;
            int extra = this.addStylistRowText(y, label, description, innerX, searchLabelW, rowH);
            this.searchRowTextAllowed = false;
            int rowHeight = rowH + extra;
            toggle.setY(y + Math.max(0, (rowHeight - toggleH) / 2));
            String meta = this.currentSearchMetaLine();
            int targetY = y + this.searchTitleOffset(meta, searchLabelW);
            this.searchJumpTargets
               .add(
                  new WwSettingsScreen.SearchJumpTarget(
                     this.page, this.currentSectionHeader, label, innerX, targetY, Math.max(18, searchLabelW), this.font != null ? 9 + 4 : rowH
                  )
               );
            return y + rowHeight + rowGap + this.searchResultExtraGap();
         } else if (this.stylistCompactRows) {
            int toggleW = Math.max(42, rowH * 2);
            int toggleH = Math.max(14, rowH - 2);
            String meta = this.currentSearchMetaLine();
            this.searchRowTextAllowed = true;
            int extra = this.addStylistRowText(y, label, description, this.stylistRowLabelX, this.stylistRowLabelW, rowH);
            this.searchRowTextAllowed = false;
            int textBlockHeight = rowH + extra;
            int compactControlY = y + textBlockHeight + 4;
            GlassyToggle toggle = new GlassyToggle(this.stylistRowControlX, compactControlY + (rowH - toggleH) / 2, toggleW, toggleH, getter, setter);
            toggle.active = enabled;
            this.addRenderableWidget(toggle);
            this.registerStylistLeftScrollWidget(toggle);
            int rowHeight = compactControlY + rowH - y;
            if (this.searchFilterMode) {
               int targetY = y + this.searchTitleOffset(meta, this.stylistRowLabelW);
               this.searchJumpTargets
                  .add(
                     new WwSettingsScreen.SearchJumpTarget(
                        this.page,
                        this.currentSectionHeader,
                        label,
                        this.stylistRowLabelX,
                        targetY,
                        Math.max(18, this.stylistRowLabelW),
                        this.font != null ? 9 + 4 : rowH
                     )
                  );
            } else if (this.matchesJumpHighlight(label)) {
               this.jumpHighlightBaseX = this.stylistRowLabelX - 6;
               this.jumpHighlightBaseY = y - 3;
               this.jumpHighlightW = Math.max(1, this.stylistRowControlX + toggleW - this.stylistRowLabelX + 12);
               this.jumpHighlightH = rowHeight + 6;
            }

            return compactControlY + rowH + rowGap + this.searchResultExtraGap();
         } else {
            int toggleW = Math.max(42, rowH * 2);
            int toggleH = Math.max(14, rowH - 2);
            GlassyToggle toggle = new GlassyToggle(controlX, y + (rowH - toggleH) / 2, toggleW, toggleH, getter, setter);
            toggle.active = enabled;
            this.addRenderableWidget(toggle);
            this.registerStylistLeftScrollWidget(toggle);
            this.searchRowTextAllowed = true;
            int extra = this.addStylistRowText(y, label, description, labelX, labelW, rowH);
            this.searchRowTextAllowed = false;
            int rowHeight = rowH + extra;
            if (this.searchFilterMode) {
               toggle.setY(y + Math.max(0, (rowHeight - toggleH) / 2));
               String meta = this.currentSearchMetaLine();
               int targetY = y + this.searchTitleOffset(meta, labelW);
               this.searchJumpTargets
                  .add(
                     new WwSettingsScreen.SearchJumpTarget(
                        this.page, this.currentSectionHeader, label, labelX, targetY, Math.max(18, labelW), this.font != null ? 9 + 4 : rowH
                     )
                  );
            } else if (this.matchesJumpHighlight(label)) {
               this.jumpHighlightBaseX = labelX - 6;
               this.jumpHighlightBaseY = y - 3;
               this.jumpHighlightW = Math.max(1, controlX + toggleW - labelX + 12);
               this.jumpHighlightH = rowHeight + 6;
            }

            return y + rowH + rowGap + extra + this.searchResultExtraGap();
         }
      }
   }

   private void registerStylistLeftScrollWidget(AbstractWidget widget) {
      if (widget != null) {
         this.stylistLeftScrollWidgets.add(widget);
         this.stylistLeftScrollBaseYByWidget.put(widget, widget.getY());
         this.stylistLeftScrollDesiredVisible.put(widget, widget.visible);
         this.stylistLeftScrollDesiredActive.put(widget, widget.active);
         this.stylistLeftScrollContentBottom = Math.max(this.stylistLeftScrollContentBottom, widget.getY() + widget.getHeight());
      }
   }

   private void updateStylistLeftScrollPositions() {
      int viewportH = this.stylistLeftScrollBottom - this.stylistLeftScrollTop;
      int contentH = Math.max(0, this.stylistLeftScrollContentBottom - this.stylistLeftScrollTop);
      double maxScroll = Math.max(0.0, (double)(contentH - viewportH));
      this.stylistLeftScroll = Mth.clamp(this.stylistLeftScroll, 0.0, maxScroll);

      for (AbstractWidget widget : this.stylistLeftScrollWidgets) {
         Integer baseY = this.stylistLeftScrollBaseYByWidget.get(widget);
         if (baseY != null) {
            int yy = (int)Math.round(baseY.intValue() - this.stylistLeftScroll);
            widget.setY(yy);
            boolean inViewport = yy + widget.getHeight() >= this.stylistLeftScrollTop && yy <= this.stylistLeftScrollBottom;
            boolean desiredVisible = this.stylistLeftScrollDesiredVisible.getOrDefault(widget, widget.visible);
            boolean desiredActive = this.stylistLeftScrollDesiredActive.getOrDefault(widget, widget.active);
            widget.visible = desiredVisible && inViewport;
            widget.active = desiredActive && inViewport;
         }
      }

      this.stylistHsvSquareY = (int)Math.round(this.stylistHsvSquareBaseY - this.stylistLeftScroll);
      this.stylistHsvHueY = (int)Math.round(this.stylistHsvHueBaseY - this.stylistLeftScroll);
   }

   private boolean isMouseOverStylistLeftPanel(double mouseX, double mouseY) {
      int x0 = this.stylistLeftX - 6;
      int y0 = this.stylistLeftY - 6;
      int x1 = this.stylistLeftX + this.stylistLeftW + 6;
      int y1 = this.stylistLeftY + this.stylistLeftH;
      return mouseX >= x0 && mouseX <= x1 && mouseY >= y0 && mouseY <= y1;
   }

   private boolean isMouseOverComposerPropsPanel(double mouseX, double mouseY) {
      int x0 = this.composerPropsPanelX - 6;
      int y0 = this.composerPropsPanelY - 6;
      int x1 = this.composerPropsPanelX + this.composerPropsPanelW + 6;
      int y1 = this.composerPropsPanelY + this.composerPropsPanelH;
      return mouseX >= x0 && mouseX <= x1 && mouseY >= y0 && mouseY <= y1;
   }

   private void renderWaypointLabelStylistPanels(GuiGraphics g, int mouseX, int mouseY) {
      WwConfig cfg = wWaypointsClient.getConfig();
      if (cfg != null && this.font != null) {
         cfg.ensureLabelComposition();
         LabelComposition comp = cfg.defaultLabelComposition;
         if (comp != null) {
            this.restoreStylistPreviewColorFromConfig(cfg);
            this.composerComputeElementRects(cfg, comp);
            this.renderComposerPanel(g, this.composerLayersPanelX, this.composerLayersPanelY, this.composerLayersPanelW, this.composerLayersPanelH, "Layers");
            this.renderComposerPanel(g, this.composerCanvasX, this.composerCanvasY, this.composerCanvasW, this.composerCanvasH, "Canvas");
            this.renderComposerPanel(g, this.composerPropsPanelX, this.composerPropsPanelY, this.composerPropsPanelW, this.composerPropsPanelH, "Properties");
            this.renderComposerPropertiesSection(g);
            int baseY = this.composerLayersPanelY + 30;
            int layerRowH = Math.max(26, this.composerRowH + 6);
            int layerRowGap = 8;
            int stride = layerRowH + layerRowGap;
            int rowLeft = this.composerLayersPanelX + 2;
            int rowRight = this.composerLayersPanelX + this.composerLayersPanelW - 2;
            int handleX = this.composerLayersPanelX + 8;
            int handleW = 16;
            int checkSize = 14;
            int checkX = rowRight - checkSize - 8;
            int labelX = handleX + handleW + 6;
            List<String> kinds = this.composerKinds(comp);
            int n = kinds.size();

            for (int disp = 0; disp < n; disp++) {
               String kind = kinds.get(n - 1 - disp);
               int y = baseY + disp * stride;
               boolean selected = this.composerSelectionContains(kind);
               boolean hovered = mouseX >= rowLeft && mouseX <= rowRight && mouseY >= y - 2 && mouseY <= y + layerRowH + 2;
               boolean dragging = this.composerLayerDragActive && kind.equals(this.composerLayerDragKind);
               boolean vis = this.composerIsVisible(comp, kind);
               if (dragging) {
                  g.fill(rowLeft, y - 2, rowRight, y + layerRowH + 2, 805306368);
                  g.renderOutline(rowLeft, y - 2, rowRight - rowLeft, layerRowH + 4, 1615633151);
               } else if (selected) {
                  g.fill(rowLeft, y - 2, rowRight, y + layerRowH + 2, 642554623);
                  g.fill(rowLeft, y - 2, rowLeft + 2, y + layerRowH + 2, -11756801);
               } else if (hovered) {
                  g.fill(rowLeft, y - 2, rowRight, y + layerRowH + 2, 352321535);
               }

               Identifier layerIcon = this.composerLayerIcon(kind);
               if (layerIcon != null) {
                  int iconY = y + (layerRowH - 16) / 2;
                  g.blit(RenderPipelines.GUI_TEXTURED, layerIcon, handleX, iconY, 0.0F, 0.0F, 16, 16, 16, 16);
               }

               String label = this.composerKindLabel(kind);
               int labelColor = vis ? (selected ? -1 : -2039584) : -10066330;
               g.drawString(this.font, Component.literal(label), labelX, y + (layerRowH - 9) / 2 + 1, labelColor, false);
               int cy = y + (layerRowH - checkSize) / 2;
               g.fill(checkX, cy, checkX + checkSize, cy + checkSize, -15000805);
               g.renderOutline(checkX, cy, checkSize, checkSize, vis ? -11756801 : -8947849);
               if (vis) {
                  g.fill(checkX + 2, cy + 2, checkX + checkSize - 2, cy + checkSize - 2, -11756801);
               }
            }

            if (this.composerBlockRenderAvailable()) {
               int y = this.composerBlockRenderRowY(comp);
               boolean hovered = mouseX >= rowLeft && mouseX <= rowRight && mouseY >= y - 2 && mouseY <= y + layerRowH + 2;
               boolean vis = this.composerCurrentBlockRender();
               if (hovered) {
                  g.fill(rowLeft, y - 2, rowRight, y + layerRowH + 2, 352321535);
               }
               int iconY = y + (layerRowH - 16) / 2;
               g.blit(RenderPipelines.GUI_TEXTURED, LAYER_BLOCK_RENDER_ICON, handleX, iconY, 0.0F, 0.0F, 16, 16, 16, 16);
               int labelColor = vis ? -2039584 : -10066330;
               g.drawString(this.font, Component.literal("Block Display"), labelX, y + (layerRowH - 9) / 2 + 1, labelColor, false);
               int cy = y + (layerRowH - checkSize) / 2;
               g.fill(checkX, cy, checkX + checkSize, cy + checkSize, -15000805);
               g.renderOutline(checkX, cy, checkSize, checkSize, vis ? -11756801 : -8947849);
               if (vis) {
                  g.fill(checkX + 2, cy + 2, checkX + checkSize - 2, cy + checkSize - 2, -11756801);
               }
            }

            if (this.composerLayerDragActive && this.composerLayerDragMoved && !this.composerLayerDragKind.isEmpty()) {
               int gy = (int)Math.round(this.composerLayerDragCurY - this.composerLayerDragAnchorOffY);
               gy = Mth.clamp(gy, baseY - 8, baseY + n * stride);
               g.renderOutline(rowLeft, gy - 1, rowRight - rowLeft, layerRowH + 2, -11756801);
            }

            String zoomText = Math.round(this.composerCanvasZoom * 100.0F) + "%";
            layerRowH = this.font.width(zoomText);
            layerRowGap = 5;
            stride = layerRowH + layerRowGap * 2;
            rowLeft = 14;
            rowRight = this.composerCanvasX + this.composerCanvasW - stride - 6;
            handleX = this.composerCanvasY - 4;
            this.composerZoomBadgeRect[0] = rowRight;
            this.composerZoomBadgeRect[1] = handleX;
            this.composerZoomBadgeRect[2] = stride;
            this.composerZoomBadgeRect[3] = rowLeft;
            boolean hoveredx = mouseX >= rowRight && mouseX <= rowRight + stride && mouseY >= handleX && mouseY <= handleX + rowLeft;
            boolean zoomed = Math.abs(this.composerCanvasZoom - 1.0F) > 1.0E-4F;
            checkX = hoveredx ? 587202559 : (zoomed ? 352321535 : 0);
            g.fill(rowRight, handleX, rowRight + stride, handleX + rowLeft, checkX);
            g.renderOutline(rowRight, handleX, stride, rowLeft, hoveredx ? -7829368 : 0);
            labelX = zoomed ? -11756801 : (hoveredx ? -1 : -4208688);
            g.drawString(this.font, Component.literal(zoomText), rowRight + layerRowGap, handleX + (rowLeft - 9) / 2 + 1, labelX, false);
            baseY = this.composerCanvasX + 10;
            layerRowH = this.composerCanvasY + 26;
            layerRowGap = Math.max(1, this.composerCanvasW - 20);
            stride = Math.max(1, this.composerCanvasH - 34);
            if (this.composerCheckerboard) {
               int tile = this.composerCheckerTileSize(layerRowGap, stride);

               for (int _cy = layerRowH; _cy < layerRowH + stride; _cy += tile) {
                  handleX = Math.min(tile, layerRowH + stride - _cy);

                  for (int _cx = baseY; _cx < baseY + layerRowGap; _cx += tile) {
                     int tileW = Math.min(tile, baseY + layerRowGap - _cx);
                     checkX = (_cy - layerRowH) / tile + (_cx - baseY) / tile & 1;
                     g.fill(_cx, _cy, _cx + tileW, _cy + handleX, checkX == 0 ? -3618616 : -986896);
                  }
               }
            } else {
               g.fill(baseY, layerRowH, baseY + layerRowGap, layerRowH + stride, 637534208);
            }

            g.renderOutline(baseY, layerRowH, layerRowGap, stride, 822083583);
            rowLeft = Math.round(this.composerCanvasViewCenterX());
            rowRight = Math.round(this.composerLabelHeightGuideY(cfg));
            if (this.composerCenterGuides) {
               int guideColor = this.composerCheckerboard ? 0xB0202020 : 0xB0E8E8E8;
               if (rowLeft >= baseY && rowLeft <= baseY + layerRowGap) {
                  g.fill(rowLeft - 1, layerRowH, rowLeft + 1, layerRowH + stride, guideColor);
               }
               if (rowRight >= layerRowH && rowRight <= layerRowH + stride) {
                  g.fill(baseY, rowRight - 1, baseY + layerRowGap, rowRight + 1, guideColor);
               }
            }
            if (Float.isFinite(this.composerSnapGX)) {
               handleX = Math.round(this.composerSnapGX);
               int snapColor = -867394817;
               g.fill(handleX, layerRowH + 4, handleX + 1, layerRowH + stride - 4, snapColor);
            }

            if (Float.isFinite(this.composerSnapGY)) {
               handleX = Math.round(this.composerSnapGY);
               int snapColor = -867394817;
               g.fill(baseY + 4, handleX, baseY + layerRowGap - 4, handleX + 1, snapColor);
            }

            this.composerConfigurePreviewWaypoint(cfg, comp);
            g.enableScissor(baseY, layerRowH, baseY + layerRowGap, layerRowH + stride);
            WaypointOverlayLabelRenderer.drawLabelComposition(
               g,
               this.font,
               this.minecraft != null ? this.minecraft : Minecraft.getInstance(),
               cfg,
               comp,
               this.stylistPreviewWaypoint,
               this.composerPreviewDistanceBlocks(),
               1.0F,
               this.composerCanvasScale,  // canvas is WYSIWYG: skip cfg.iconScale so all presets render at the same size
               this.composerCanvasViewCenterX(),
               this.composerCanvasViewCenterY(cfg),
               this.composerCanvasZoom * STYLIST_CANVAS_BOOST,
               1.0F,
               true
            );
            g.disableScissor();
            String hoverKind = "";
            if (!this.composerDragActive && !this.composerResizeActive && !this.composerMarqueeActive && this.composerCanvasInnerContains(mouseX, mouseY)) {
               hoverKind = this.composerHitElement(mouseX, mouseY, comp);
            }

            Set<String> marqueeCandidates = Collections.emptySet();
            int[] marqueeR = this.composerMarqueeRect();
            if (marqueeR != null) {
               LinkedHashSet<String> cands = new LinkedHashSet<>();
               labelX = marqueeR[0];
               int my0 = marqueeR[1];
               n = marqueeR[0] + marqueeR[2];
               int my1 = marqueeR[1] + marqueeR[3];

               for (int i = 0; i < 4; i++) {
                  if (this.composerElScreenWF[i] > 0.0F && this.composerElScreenHF[i] > 0.0F) {
                     float ex1 = this.composerElScreenXF[i] + this.composerElScreenWF[i];
                     float ey1 = this.composerElScreenYF[i] + this.composerElScreenHF[i];
                     if (ex1 >= labelX && this.composerElScreenXF[i] <= n && ey1 >= my0 && this.composerElScreenYF[i] <= my1) {
                        cands.add(this.composerKindForIndex(i));
                     }
                  }
               }

               marqueeCandidates = cands;
            }

            g.enableScissor(baseY, layerRowH, baseY + layerRowGap, layerRowH + stride);
            for (String kindx : this.composerKinds(comp)) {
               int idx = this.composerKindIndex(kindx);
               if (idx >= 0 && this.composerElScreenW[idx] > 0 && this.composerElScreenH[idx] > 0) {
                  int x = this.composerElScreenX[idx];
                  int yx = this.composerElScreenY[idx];
                  int w = this.composerElScreenW[idx];
                  int h = this.composerElScreenH[idx];
                  if (x + w <= baseY || x >= baseY + layerRowGap || yx + h <= layerRowH || yx >= layerRowH + stride) {
                     continue;
                  }
                  boolean selectedx = this.composerSelectionContains(kindx);
                  boolean primary = kindx.equals(this.composerSelectedKind);
                  boolean hover = kindx.equals(hoverKind) && !selectedx;
                  boolean marqueeCand = marqueeCandidates.contains(kindx) && !selectedx;
                  Object elx = this.composerElementForKind(comp, kindx);
                  ShapeElement.Type shapeType = elx instanceof ShapeElement shx ? shx.type : null;
                  int shapeRot = elx instanceof ShapeElement shx ? shx.rotationDeg : 0;
                  if (selectedx) {
                     this.renderComposerElementOutline(g, x - 1, yx - 1, w + 2, h + 2, shapeType, shapeRot, 1078762239);
                     this.renderComposerElementOutline(g, x, yx, w, h, shapeType, shapeRot, -11756801);
                  } else if (hover) {
                     this.renderComposerElementOutline(g, x, yx, w, h, shapeType, shapeRot, 1716296447);
                  } else if (marqueeCand) {
                     this.renderComposerElementOutline(g, x, yx, w, h, shapeType, shapeRot, -1437820161);
                  } else if (!this.composerCheckerboard) {
                     this.renderComposerElementOutline(g, x, yx, w, h, shapeType, shapeRot, 1358954495);
                  }

                  if (selectedx && primary && this.composerSelectionSize() == 1) {
                     this.renderComposerHandles(g, x, yx, w, h, this.composerHandleVisibilityForKind(comp, kindx));
                  }
               }
            }

            if (this.composerSelectionSize() >= 2) {
               int[] b = this.composerSelectionBounds();
               if (b != null) {
                  labelX = 2;
                  g.renderOutline(b[0] - labelX, b[1] - labelX, b[2] + labelX * 2, b[3] + labelX * 2, -11756801);
                  this.renderComposerHandles(g, b[0] - labelX, b[1] - labelX, b[2] + labelX * 2, b[3] + labelX * 2);
               }
            }

            if (marqueeR != null) {
               checkX = marqueeR[0];
               labelX = marqueeR[1];
               int mw = marqueeR[2];
               n = marqueeR[3];
               g.fill(checkX, labelX, checkX + mw, labelX + n, 541891327);
               g.renderOutline(checkX, labelX, mw, n, -867394817);
            }

            g.disableScissor();
         }
      }
   }

   private void renderComposerPanel(GuiGraphics g, int x, int y, int w, int h, String title) {
      int x0 = x - 6;
      int y0 = y - 6;
      int x1 = x + w + 6;
      int y1 = y + h;
      g.fill(x0, y0, x1, y1, 536870912);
      g.renderOutline(x0, y0, x1 - x0, y1 - y0, 822083583);
      if (title != null && !title.isEmpty()) {
         g.drawString(this.font, Component.literal(title), x + 2, y0 + 5, -2039584, false);
      }
   }

   private void renderComposerPropertiesSection(GuiGraphics g) {
      String title = this.composerPropsTitle;
      if (g == null || this.font == null || title == null || title.isEmpty()) {
         return;
      }
      int sectionX = this.composerPropsPanelX + 4;
      int sectionY = this.composerPropsTitleY - 6;
      int headerH = 34;

      Identifier icon = this.composerPropsTitleIcon;
      int iconX = sectionX + 14;
      int iconY = sectionY + (headerH - 16) / 2;
      if (icon != null) {
         g.blit(RenderPipelines.GUI_TEXTURED, icon, iconX, iconY, 0.0F, 0.0F, 16, 16, 16, 16);
      }
      int titleX = icon != null ? iconX + 26 : sectionX + 14;
      int titleY = sectionY + (headerH - 9) / 2 + 1;
      g.drawString(this.font, Component.literal(title), titleX, titleY, -2039584, false);

      for (WwSettingsScreen.RowText row : this.composerPropRowTexts) {
         int yy = (int)Math.round(row.y - this.composerPropsScroll);
         if (yy + row.boxHeight < this.composerPropsScrollTop || yy > this.composerPropsScrollBottom) {
            continue;
         }
         String disclosureKey = this.composerPropsDisclosureKeyByRow.get(row);
         int clipTop = this.composerPropsScrollTop;
         int clipBottom = this.composerPropsScrollBottom;
         if (disclosureKey != null) {
            WwSettingsScreen.ComposerDisclosureClip clip = this.composerDisclosureClips.get(disclosureKey);
            if (clip == null) {
               continue;
            }
            clipTop = Math.max(clipTop, (int)Math.round(clip.startY - this.composerPropsScroll));
            clipBottom = Math.min(clipBottom, (int)Math.round(clip.animatedBottom - this.composerPropsScroll));
            if (clipBottom <= clipTop || yy >= clipBottom || yy + row.boxHeight <= clipTop) {
               continue;
            }
         }
         String label = row.label != null ? row.label : "";
         if (row.w > 0 && this.font.width(label) > row.w && row.w > this.font.width("...")) {
            label = this.font.plainSubstrByWidth(label, row.w - this.font.width("...")) + "...";
         }
         boolean clipRow = disclosureKey != null && (yy < clipTop || yy + row.boxHeight > clipBottom);
         if (clipRow) {
            g.enableScissor(this.scFloor(this.composerPropsPanelX), this.scFloor(clipTop), this.scCeil(this.composerPropsPanelX + this.composerPropsPanelW), this.scCeil(clipBottom));
         }
         g.drawString(this.font, Component.literal(label), row.x, yy + Math.max(0, (row.boxHeight - this.font.lineHeight) / 2) + 1, row.labelColor, false);
         if (clipRow) {
            g.disableScissor();
         }
      }

      int viewportH = Math.max(1, this.composerPropsScrollBottom - this.composerPropsScrollTop);
      int contentH = Math.max(0, this.composerPropsScrollContentBottom - this.composerPropsScrollTop);
      if (contentH > viewportH) {
         int trackX = this.composerPropsPanelX + this.composerPropsPanelW + 2;
         int trackY = this.composerPropsScrollTop;
         int trackH = viewportH;
         int thumbH = Math.max(18, Math.round((float)viewportH / Math.max(1, contentH) * trackH));
         int maxThumbY = Math.max(trackY, trackY + trackH - thumbH);
         int thumbY = trackY + (int)Math.round(this.composerPropsScroll / Math.max(1.0, contentH - viewportH) * Math.max(0, trackH - thumbH));
         thumbY = Mth.clamp(thumbY, trackY, maxThumbY);
         g.fill(trackX, trackY, trackX + 2, trackY + trackH, 0x30303030);
         g.fill(trackX, thumbY, trackX + 2, thumbY + thumbH, 0xAA4C9AFF);
      }
   }

   private void renderComposerPropsWidgets(GuiGraphics g, int mouseX, int mouseY, float delta) {
      if (g == null || this.composerPropsScrollWidgets.isEmpty()) {
         return;
      }
      int panelLeft = this.composerPropsPanelX;
      int panelRight = this.composerPropsPanelX + this.composerPropsPanelW;
      for (GuiEventListener child : this.children()) {
         if (!(child instanceof AbstractWidget widget) || !this.composerPropsScrollWidgets.contains(widget) || !(child instanceof Renderable renderable)) {
            continue;
         }
         String disclosureKey = this.composerPropsDisclosureKeyByWidget.get(widget);
         int clipTop = this.composerPropsScrollTop;
         int clipBottom = this.composerPropsScrollBottom;
         if (disclosureKey != null) {
            WwSettingsScreen.ComposerDisclosureClip clip = this.composerDisclosureClips.get(disclosureKey);
            if (clip == null) {
               continue;
            }
            clipTop = Math.max(clipTop, (int)Math.round(clip.startY - this.composerPropsScroll));
            clipBottom = Math.min(clipBottom, (int)Math.round(clip.animatedBottom - this.composerPropsScroll));
         }
         if (clipBottom <= clipTop || widget.getY() + widget.getHeight() < clipTop || widget.getY() > clipBottom) {
            continue;
         }
         g.enableScissor(this.scFloor(panelLeft), this.scFloor(clipTop), this.scCeil(panelRight), this.scCeil(clipBottom));
         renderable.render(g, mouseX, mouseY, delta);
         g.disableScissor();
      }
   }

   private void composerConfigurePreviewWaypoint(WwConfig cfg, LabelComposition comp) {
      Waypoint detached = this.detachedStylistWaypoint;
      if (detached != null) {
         this.stylistPreviewWaypoint.setColor(detached.getColor());
         this.stylistPreviewWaypoint.setName(detached.getName() != null && !detached.getName().isBlank() ? detached.getName() : "Waypoint");
         this.stylistPreviewWaypoint
            .setIconId(detached.getIconId() != null && !detached.getIconId().isBlank() ? detached.getIconId() : "minecraft:grass_block");
      } else {
         int previewRgb = ColorUtil.hsvToRgb(this.stylistPreviewHueDeg, this.stylistPreviewS, this.stylistPreviewV) & 16777215;
         this.stylistPreviewWaypoint.setColor(previewRgb);
         this.stylistPreviewWaypoint.setName(cfg.labelTextDefaultName != null && !cfg.labelTextDefaultName.isBlank() ? cfg.labelTextDefaultName : "wWaypoint");
         this.stylistPreviewWaypoint
            .setIconId(comp.icon != null && comp.icon.iconId != null && !comp.icon.iconId.isBlank() ? comp.icon.iconId : "minecraft:grass_block");
      }
      this.stylistPreviewWaypoint.setLabelType(Waypoint.LabelType.TEXT);
      this.stylistPreviewWaypoint.setIconLabelMode(Waypoint.IconLabelMode.BLOCK);
      this.stylistPreviewWaypoint.setLabelGlobals(LabelGlobals.fromConfig(cfg));
   }

   private int composerPreviewDistanceBlocks() {
      Waypoint waypoint = this.detachedStylistWaypoint;
      Minecraft mc = this.minecraft != null ? this.minecraft : Minecraft.getInstance();
      if (waypoint != null && mc != null && mc.player != null && waypoint.getPosition() != null) {
         double dx = waypoint.getPosition().getX() + 0.5 - mc.player.getX();
         double dy = waypoint.getPosition().getY() + 0.5 - mc.player.getY();
         double dz = waypoint.getPosition().getZ() + 0.5 - mc.player.getZ();
         return Math.max(0, Mth.floor(Math.sqrt(dx * dx + dy * dy + dz * dz)));
      }
      return STYLIST_PREVIEW_DISTANCES[Mth.clamp(this.composerPreviewDistIdx, 0, STYLIST_PREVIEW_DISTANCES.length - 1)];
   }

   private int composerKindIndex(String kind) {
      return switch (kind) {
         case "icon" -> 0;
         case "text" -> 1;
         case "distance" -> 2;
         case "shape" -> 3;
         default -> -1;
      };
   }

   private Identifier composerLayerIcon(String kind) {
      return switch (kind) {
         case "icon" -> LAYER_PINPOINT_ICON;
         case "text" -> LAYER_TEXT_ICON;
         case "distance" -> LAYER_DISTANCE_ICON;
         case "shape" -> LAYER_SHAPE_ICON;
         default -> null;
      };
   }

   private int composerCanvasCenterX() {
      return this.composerCanvasX + this.composerCanvasW / 2;
   }

   private int composerCanvasCenterY() {
      return this.composerCanvasY + Math.max(20, this.composerCanvasH / 2);
   }

   private float composerLabelHeightOffsetPx(WwConfig cfg) {
      float labelHeight = cfg != null && Float.isFinite(cfg.labelEyeOffset) ? cfg.labelEyeOffset : COMPOSER_DEFAULT_LABEL_HEIGHT_BLOCKS;
      return (COMPOSER_DEFAULT_LABEL_HEIGHT_BLOCKS - labelHeight) * COMPOSER_LABEL_HEIGHT_PIXELS_PER_BLOCK * Math.max(0.25F, this.composerCanvasZoom);
   }

   /** World-Y of the Label Height guide line, in the same composer coords used by element offsets. */
   private float composerLabelHeightWorldY(WwConfig cfg) {
      float labelHeight = cfg != null && Float.isFinite(cfg.labelEyeOffset) ? cfg.labelEyeOffset : COMPOSER_DEFAULT_LABEL_HEIGHT_BLOCKS;
      return (COMPOSER_DEFAULT_LABEL_HEIGHT_BLOCKS - labelHeight) * COMPOSER_LABEL_HEIGHT_PIXELS_PER_BLOCK;
   }

   private float composerLabelHeightGuideY(WwConfig cfg) {
      return this.composerCanvasViewCenterY(cfg);
   }

   private float composerCanvasViewCenterX() {
      return this.composerCanvasCenterX() + this.composerCanvasPanX;
   }

   private float composerCanvasViewCenterY(WwConfig cfg) {
      return this.composerCanvasCenterY() + this.composerCanvasPanY + this.composerLabelHeightOffsetPx(cfg);
   }

   private boolean composerHitLabelHeightGuide(WwConfig cfg, double mouseX, double mouseY) {
      return this.composerCanvasInnerContains(mouseX, mouseY)
         && Math.abs(mouseY - this.composerLabelHeightGuideY(cfg)) <= Math.max(5.0F, 4.0F * Math.max(1.0F, this.screenScale));
   }

   private boolean composerCanvasViewChanged() {
      return Math.abs(this.composerCanvasZoom - 1.0F) > 1.0E-4F
         || Math.abs(this.composerCanvasPanX) > 0.5F
         || Math.abs(this.composerCanvasPanY) > 0.5F;
   }

   private void composerResetCanvasView() {
      this.composerCanvasZoom = 1.0F;
      this.composerCanvasPanX = 0.0F;
      this.composerCanvasPanY = 0.0F;
   }

   private void composerUpdateLabelHeightDrag(WwConfig cfg, double mouseY) {
      if (cfg == null) {
         return;
      }
      float pxPerBlock = COMPOSER_LABEL_HEIGHT_PIXELS_PER_BLOCK * Math.max(0.25F, this.composerCanvasZoom);
      float deltaBlocks = (float)((this.composerLabelHeightDragStartY - mouseY) / Math.max(1.0F, pxPerBlock));
      cfg.labelEyeOffset = Mth.clamp(this.composerLabelHeightDragStartValue + deltaBlocks, COMPOSER_LABEL_HEIGHT_MIN_BLOCKS, COMPOSER_LABEL_HEIGHT_MAX_BLOCKS);
   }

   private float composerPreviewScale(WwConfig cfg) {
      return this.composerBaseScale(cfg) * this.composerCanvasZoom;
   }

   private float composerBaseScale(WwConfig cfg) {
      // Stylist canvas is a proportional preview: independent of the distance curve, tuner override,
      // and min/max clamps. AND independent of the preset's totalScale (= cfg.iconScale), so that
      // the same element-scale value (e.g. 1.0×) always renders at the same on-canvas size
      // regardless of which preset is active. Bbox math here must exactly match
      // drawLabelComposition's composerPreview branch.
      return this.composerCanvasScale * STYLIST_CANVAS_BOOST;
   }

   private WaypointOverlayLabelRenderer.CompositionLayout composerLayout(WwConfig cfg, LabelComposition comp) {
      if (cfg == null || comp == null || this.font == null) {
         return null;
      }
      this.composerConfigurePreviewWaypoint(cfg, comp);
      int dist = this.composerPreviewDistanceBlocks();
      return WaypointOverlayLabelRenderer.layoutLabelComposition(this.font, cfg, comp, this.stylistPreviewWaypoint, dist);
   }

   private void composerComputeElementRects(WwConfig cfg, LabelComposition comp) {
      for (int i = 0; i < 4; i++) {
         this.composerElScreenX[i] = 0;
         this.composerElScreenY[i] = 0;
         this.composerElScreenW[i] = 0;
         this.composerElScreenH[i] = 0;
         this.composerElScreenXF[i] = 0.0F;
         this.composerElScreenYF[i] = 0.0F;
         this.composerElScreenWF[i] = 0.0F;
         this.composerElScreenHF[i] = 0.0F;
      }

      if (cfg != null && comp != null) {
         float previewScale = this.composerPreviewScale(cfg);
         float canvasCenterX = this.composerCanvasViewCenterX();
         float canvasCenterY = this.composerCanvasViewCenterY(cfg);
         WaypointOverlayLabelRenderer.CompositionLayout layout = this.composerLayout(cfg, comp);
         if (layout == null) {
            return;
         }

         for (WaypointOverlayLabelRenderer.CompositionElementLayout element : layout.elements) {
            if (element != null && element.index >= 0 && element.index < 4) {
               WaypointOverlayLabelRenderer.CompositionRect rect = element.bgRect;
               float fx0 = canvasCenterX + rect.x * previewScale;
               float fy0 = canvasCenterY + rect.y * previewScale;
               float fx1 = canvasCenterX + rect.right() * previewScale;
               float fy1 = canvasCenterY + rect.bottom() * previewScale;
               int sx0 = (int)Math.floor(fx0);
               int sy0 = (int)Math.floor(fy0);
               int sx1 = (int)Math.ceil(fx1);
               int sy1 = (int)Math.ceil(fy1);
               int idx = element.index;
               this.composerElScreenXF[idx] = fx0;
               this.composerElScreenYF[idx] = fy0;
               this.composerElScreenWF[idx] = Math.max(0.001F, fx1 - fx0);
               this.composerElScreenHF[idx] = Math.max(0.001F, fy1 - fy0);
               this.composerElScreenX[idx] = sx0;
               this.composerElScreenY[idx] = sy0;
               this.composerElScreenW[idx] = Math.max(1, sx1 - sx0);
               this.composerElScreenH[idx] = Math.max(1, sy1 - sy0);
            }
         }
      }
   }

   private int[] composerHandleCenters(int x, int y, int w, int h) {
      int o = this.composerHandleOutset();
      return new int[]{
         x - o, y - o, x + w / 2, y - o, x + w + o, y - o, x + w + o, y + h / 2, x + w + o, y + h + o, x + w / 2, y + h + o, x - o, y + h + o, x - o, y + h / 2
      };
   }

   private int composerHandleOutset() {
      // Guarantee handles draw OUTSIDE the element bbox: outset >= handleHit + 1 so the hit-test
      // region never overlaps the element interior even when the element is rendered very small.
      return Math.max(this.composerHandleDraw() + 3, this.composerHandleHit() + 2);
   }

   private void renderComposerHandles(GuiGraphics g, int x, int y, int w, int h) {
      this.renderComposerHandles(g, x, y, w, h, null);
   }

   private void renderComposerHandles(GuiGraphics g, int x, int y, int w, int h, boolean[] visibleMask) {
      int handle = this.composerHandleDraw();
      int[] c = this.composerHandleCenters(x, y, w, h);

      for (int i = 0; i < c.length; i += 2) {
         int idx = i / 2;
         if (visibleMask != null && idx < visibleMask.length && !visibleMask[idx]) continue;
         int cx = c[i];
         int cy = c[i + 1];
         g.renderOutline(cx - handle - 1, cy - handle - 1, handle * 2 + 3, handle * 2 + 3, -16116702);
         g.fill(cx - handle, cy - handle, cx + handle + 1, cy + handle + 1, -1379073);
         g.renderOutline(cx - handle, cy - handle, handle * 2 + 1, handle * 2 + 1, -14797739);
      }
   }

   private boolean[] composerHandleVisibilityForKind(LabelComposition comp, String kind) {
      return null;
   }

   private void renderComposerElementOutline(GuiGraphics g, int x, int y, int w, int h, ShapeElement.Type type, int rotationDeg, int color) {
      if (type == null || type == ShapeElement.Type.SQUARE) {
         g.renderOutline(x, y, w, h, color);
         return;
      }
      switch (type) {
         case CIRCLE -> drawEllipseOutline(g, x, y, w, h, color);
         case DIAMOND -> {
            int cx = x + w / 2;
            int cy = y + h / 2;
            int xr = x + w - 1;
            int yb = y + h - 1;
            drawComposerLine(g, cx, y, xr, cy, color);
            drawComposerLine(g, xr, cy, cx, yb, color);
            drawComposerLine(g, cx, yb, x, cy, color);
            drawComposerLine(g, x, cy, cx, y, color);
         }
         case TRIANGLE -> {
            int cx = x + w / 2;
            int cy = y + h / 2;
            int xr = x + w - 1;
            int yb = y + h - 1;
            int rotMod = ((rotationDeg % 360) + 360) % 360;
            int ax;
            int ay;
            int b1x;
            int b1y;
            int b2x;
            int b2y;
            switch (rotMod) {
               case 90 -> { ax = xr; ay = cy; b1x = x;  b1y = y;  b2x = x;  b2y = yb; }
               case 180 -> { ax = cx; ay = yb; b1x = xr; b1y = y;  b2x = x;  b2y = y;  }
               case 270 -> { ax = x;  ay = cy; b1x = xr; b1y = yb; b2x = xr; b2y = y;  }
               default -> { ax = cx; ay = y;  b1x = x;  b1y = yb; b2x = xr; b2y = yb; }
            }
            drawComposerLine(g, ax, ay, b1x, b1y, color);
            drawComposerLine(g, b1x, b1y, b2x, b2y, color);
            drawComposerLine(g, b2x, b2y, ax, ay, color);
         }
         default -> g.renderOutline(x, y, w, h, color);
      }
   }

   private void drawEllipseOutline(GuiGraphics g, int x, int y, int w, int h, int color) {
      int segments = Math.max(24, Math.min(64, (int)(Math.max(w, h) * 0.6F)));
      double cx = x + w / 2.0;
      double cy = y + h / 2.0;
      double rx = Math.max(1.0, (w - 1) / 2.0);
      double ry = Math.max(1.0, (h - 1) / 2.0);
      int prevX = (int)Math.round(cx + rx);
      int prevY = (int)Math.round(cy);
      for (int i = 1; i <= segments; i++) {
         double theta = 2.0 * Math.PI * i / segments;
         int nx = (int)Math.round(cx + rx * Math.cos(theta));
         int ny = (int)Math.round(cy + ry * Math.sin(theta));
         drawComposerLine(g, prevX, prevY, nx, ny, color);
         prevX = nx;
         prevY = ny;
      }
   }

   private void drawComposerLine(GuiGraphics g, int x0, int y0, int x1, int y1, int color) {
      int dx = Math.abs(x1 - x0);
      int dy = Math.abs(y1 - y0);
      int sx = x0 < x1 ? 1 : -1;
      int sy = y0 < y1 ? 1 : -1;
      int err = dx - dy;
      int x = x0;
      int y = y0;
      int safety = dx + dy + 2;
      while (safety-- > 0) {
         g.fill(x, y, x + 1, y + 1, color);
         if (x == x1 && y == y1) break;
         int e2 = 2 * err;
         if (e2 > -dy) { err -= dy; x += sx; }
         if (e2 < dx)  { err += dx; y += sy; }
      }
   }

   private void renderStylistPreview(GuiGraphics g, WwConfig cfg) {
      if (cfg != null && this.stylistRightW > 40 && this.stylistRightH > 40) {
         int cx = this.stylistRightX + this.stylistRightW / 2;
         int startY = this.stylistRightY + 40;
         int rowGap = 12;
         int rowH = 30;
         int previewRgb = ColorUtil.hsvToRgb(this.stylistPreviewHueDeg, this.stylistPreviewS, this.stylistPreviewV) & 16777215;
         this.stylistPreviewWaypoint.setColor(previewRgb);
         Waypoint.LabelType labelType = cfg.defaultLabelType != null && cfg.defaultLabelType != Waypoint.LabelType.NONE
            ? cfg.defaultLabelType
            : Waypoint.LabelType.INITIAL;
         this.stylistPreviewWaypoint.setLabelType(labelType);
         this.stylistPreviewWaypoint.setIconLabelMode(Waypoint.IconLabelMode.BLOCK);
         if (labelType == Waypoint.LabelType.INITIAL) {
            this.stylistPreviewWaypoint.setName("w");
         } else if (labelType == Waypoint.LabelType.ICON) {
            String fallback = cfg.labelIconFallbackId != null && !cfg.labelIconFallbackId.isBlank() ? cfg.labelIconFallbackId : "minecraft:grass_block";
            this.stylistPreviewWaypoint.setIconId(fallback);
         } else if (labelType == Waypoint.LabelType.TEXT) {
            String sample = cfg.labelTextDefaultName != null && !cfg.labelTextDefaultName.isBlank() ? cfg.labelTextDefaultName : "wWaypoint";
            this.stylistPreviewWaypoint.setName(sample);
         }

         g.drawCenteredString(this.font, Component.literal("Preview (in-game HUD renderer)"), cx, this.stylistRightY + 22, -7364429);
         int y = startY;

         for (int i = 0; i < STYLIST_PREVIEW_DISTANCES.length; i++) {
            int dist = STYLIST_PREVIEW_DISTANCES[i];
            int labelY = y + rowH / 2;
            g.drawString(this.font, Component.literal(formatDistanceForUi(dist)), this.stylistRightX, labelY - 9 / 2, -7364429, false);
            WaypointOverlayLabelRenderer.renderPreview(g, cfg, this.stylistPreviewWaypoint, cx, labelY, dist, cfg.iconScale, cfg.showDistance);
            y += rowH + rowGap;
            if (i == 0) {
               y += 18;
            }

            if (y > this.stylistRightY + this.stylistRightH - 10) {
               break;
            }
         }
      }
   }

   private void renderStylistHsvPicker(GuiGraphics g, WwConfig cfg, int mouseX, int mouseY) {
      if (this.stylistHsvSquareSize > 0) {
         int x = this.stylistHsvSquareX;
         int y = this.stylistHsvSquareY;
         int size = this.stylistHsvSquareSize;
         int hueX = this.stylistHsvHueX;
         int hueY = this.stylistHsvHueY;
         int hueW = Math.max(10, this.stylistHsvHueW);
         boolean enabled = cfg != null && cfg.defaultLabelComposition != null && this.composerHasPreviewColorUsers(cfg.defaultLabelComposition);
         g.drawString(this.font, Component.literal("Preview color"), this.stylistLeftX + 6, y - 14, enabled ? -7364429 : -4208688, false);
         int hueRgb = ColorUtil.hsvToRgb(this.stylistPreviewHueDeg, 1.0F, 1.0F) & 16777215;
         g.fill(x, y, x + size, y + size, 0xFF000000 | hueRgb);
         int strips = Math.min(64, size);
         int stripW = Math.max(1, size / strips);

         for (int i = 0; i < strips; i++) {
            int x0 = x + i * stripW;
            int x1 = i == strips - 1 ? x + size : Math.min(x + size, x0 + stripW);
            float t = strips <= 1 ? 1.0F : (float)i / (strips - 1);
            int a = Mth.clamp(Math.round(255.0F * (1.0F - t)), 0, 255);
            g.fill(x0, y, x1, y + size, a << 24 | 16777215);
         }

         g.fillGradient(x, y, x + size, y + size, 0, -16777216);
         g.renderOutline(x, y, size, size, -2130706433);
         int[] hueStops = new int[]{-65536, -256, -16711936, -16711681, -16776961, -65281, -65536};
         int segH = Math.max(1, size / 6);

         for (int i = 0; i < 6; i++) {
            int y0 = hueY + i * segH;
            int y1 = i == 5 ? hueY + size : Math.min(hueY + size, y0 + segH);
            g.fillGradient(hueX, y0, hueX + hueW, y1, hueStops[i], hueStops[i + 1]);
         }

         g.renderOutline(hueX, hueY, hueW, size, -2130706433);
         int selX = x + Math.round(Mth.clamp(this.stylistPreviewS, 0.0F, 1.0F) * (size - 1));
         int selY = y + Math.round(Mth.clamp(1.0F - this.stylistPreviewV, 0.0F, 1.0F) * (size - 1));
         g.fill(selX - 3, selY - 3, selX + 4, selY + 4, -1);
         g.fill(selX - 2, selY - 2, selX + 3, selY + 3, -16777216);
         int hueSelY = hueY + Math.round(Mth.clamp(this.stylistPreviewHueDeg / 360.0F, 0.0F, 1.0F) * (size - 1));
         g.fill(hueX - 2, hueSelY - 2, hueX + hueW + 2, hueSelY + 3, -1);
         g.fill(hueX - 1, hueSelY - 1, hueX + hueW + 1, hueSelY + 2, -16777216);
         boolean hoverSv = mouseX >= x && mouseX < x + size && mouseY >= y && mouseY < y + size;
         boolean hoverHue = mouseX >= hueX && mouseX < hueX + hueW && mouseY >= hueY && mouseY < hueY + size;
         if (!enabled) {
            int shade = -1610612736;
            g.fill(x, y, x + size, y + size, shade);
            g.fill(hueX, hueY, hueX + hueW, hueY + size, shade);
         }

         if (hoverSv || hoverHue) {
            this.floatingTooltip = List.of(
               Component.literal(
                  enabled ? (hoverHue ? "Drag to change Hue" : "Drag to change Saturation/Value") : "Enable a colored fill or outline to edit preview color"
               )
            );
         }
      }
   }

   private boolean stylistHitSv(double mouseX, double mouseY) {
      int x = this.stylistHsvSquareX;
      int y = this.stylistHsvSquareY;
      int s = this.stylistHsvSquareSize;
      return mouseX >= x && mouseX < x + s && mouseY >= y && mouseY < y + s;
   }

   private boolean stylistHitHue(double mouseX, double mouseY) {
      int x = this.stylistHsvHueX;
      int y = this.stylistHsvHueY;
      int s = this.stylistHsvSquareSize;
      int w = Math.max(10, this.stylistHsvHueW);
      return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + s;
   }

   private void stylistUpdateSv(double mouseX, double mouseY) {
      int x = this.stylistHsvSquareX;
      int y = this.stylistHsvSquareY;
      int s = this.stylistHsvSquareSize;
      double u = (mouseX - x) / Math.max(1.0, s - 1.0);
      double v = (mouseY - y) / Math.max(1.0, s - 1.0);
      this.stylistPreviewS = (float)Mth.clamp(u, 0.0, 1.0);
      this.stylistPreviewV = (float)Mth.clamp(1.0 - v, 0.0, 1.0);
      this.stylistOnPreviewColorChanged();
   }

   private void stylistUpdateHue(double mouseY) {
      int y = this.stylistHsvHueY;
      int s = this.stylistHsvSquareSize;
      double t = (mouseY - y) / Math.max(1.0, s - 1.0);
      this.stylistPreviewHueDeg = (float)(Mth.clamp(t, 0.0, 1.0) * 360.0);
      this.stylistOnPreviewColorChanged();
   }

   private void saveAfterStylistChange() {
      if (!this.detachedStylistActive()) {
         wWaypointsClient.saveConfig();
      }
      WaypointOverlayLabelRenderer.clearSpriteCache();
   }

   private void restoreStylistPreviewColorFromConfig(WwConfig cfg) {
      if (this.detachedStylistActive() && this.detachedStylistWaypoint != null) {
         float[] hsv = ColorUtil.rgbToHsv(this.detachedStylistWaypoint.getColor() & 16777215);
         if (hsv != null && hsv.length >= 3) {
            this.stylistPreviewHueDeg = hsv[0];
            this.stylistPreviewS = hsv[1];
            this.stylistPreviewV = hsv[2];
         }
         return;
      }
      if (cfg != null) {
         int rgb = cfg.labelStylistPreviewColorRgb;
         if (rgb >= 0) {
            float[] hsv = ColorUtil.rgbToHsv(rgb & 16777215);
            if (hsv != null && hsv.length >= 3) {
               this.stylistPreviewHueDeg = hsv[0];
               this.stylistPreviewS = hsv[1];
               this.stylistPreviewV = hsv[2];
            }
         }
      }
   }

   private void stylistOnPreviewColorChanged() {
      WwConfig cfg = wWaypointsClient.getConfig();
      int rgb = ColorUtil.hsvToRgb(this.stylistPreviewHueDeg, this.stylistPreviewS, this.stylistPreviewV) & 16777215;
      if (this.detachedStylistActive() && this.detachedStylistWaypoint != null) {
         if (this.detachedStylistWaypoint.getColor() != rgb) {
            this.detachedStylistWaypoint.setColor(rgb);
            this.stylistPreviewColorDirty = true;
            this.stylistLastPreviewColorChangeAtMs = System.currentTimeMillis();
            wWaypointsClient.saveWaypoints();
            if (this.detachedStylistOnSave != null) {
               this.detachedStylistOnSave.run();
            }
         }
         return;
      }
      if (cfg != null) {
         if (cfg.labelStylistPreviewColorRgb != rgb) {
            cfg.labelStylistPreviewColorRgb = rgb;
            this.stylistPreviewColorDirty = true;
            this.stylistLastPreviewColorChangeAtMs = System.currentTimeMillis();
         }
      }
   }

   private void composerSetPreviewRgb(int rgb) {
      int clean = rgb & 0xFFFFFF;
      float[] hsv = ColorUtil.rgbToHsv(clean);
      if (hsv != null && hsv.length >= 3) {
         this.stylistPreviewHueDeg = hsv[0];
         this.stylistPreviewS = hsv[1];
         this.stylistPreviewV = hsv[2];
         this.stylistOnPreviewColorChanged();
      }
   }

   private void composerSetPreviewHexValue(EditBox hexBox) {
      if (hexBox != null && !hexBox.isFocused()) {
         int rgb = ColorUtil.hsvToRgb(this.stylistPreviewHueDeg, this.stylistPreviewS, this.stylistPreviewV) & 0xFFFFFF;
         hexBox.setValue(HexColorText.format(rgb));
      }
   }

   private static Integer parsePreviewRgb(String hex) {
      if (hex == null) {
         return null;
      }
      String s = hex.trim();
      if (s.startsWith("#")) {
         s = s.substring(1);
      }
      if (s.length() != 6) {
         return null;
      }
      try {
         return Integer.parseInt(s, 16) & 0xFFFFFF;
      } catch (Exception ignored) {
         return null;
      }
   }

   private void stylistMaybeSavePreviewColor(boolean force) {
      if (this.stylistPreviewColorDirty) {
         long now = System.currentTimeMillis();
         if (force || now - this.stylistLastPreviewColorChangeAtMs >= 250L) {
            this.stylistPreviewColorDirty = false;
            if (this.detachedStylistActive()) {
               wWaypointsClient.saveWaypoints();
            } else {
               wWaypointsClient.saveConfig();
            }
         }
      }
   }

   private void resetStylistDefaults(WwConfig cfg, WwConfig defaults) {
      if (cfg != null) {
         if (defaults == null) {
            defaults = WwConfigStorage.createDefaultConfig();
         }

         cfg.defaultLabelType = defaults.defaultLabelType;
         cfg.initialAlwaysCapitalize = defaults.initialAlwaysCapitalize;
         cfg.initialSquareBackground = defaults.initialSquareBackground;
         cfg.labelIconFallbackId = defaults.labelIconFallbackId;
         cfg.labelTextDefaultName = defaults.labelTextDefaultName;
         cfg.showDistance = defaults.showDistance;
         cfg.alwaysShowDistance = defaults.alwaysShowDistance;
         cfg.labelOpacityPercent = defaults.labelOpacityPercent;
         cfg.labelBgPad = defaults.labelBgPad;
         cfg.labelContentScale = defaults.labelContentScale;
         cfg.distanceContentScale = defaults.distanceContentScale;
         cfg.iconScale = defaults.iconScale;
         cfg.labelTextShadow = defaults.labelTextShadow;
         cfg.labelTextShadowOpacityPercent = defaults.labelTextShadowOpacityPercent;
         cfg.labelTextShadowDarkenMul = defaults.labelTextShadowDarkenMul;
         cfg.waypointScaleExponent = defaults.waypointScaleExponent;
         cfg.labelStylistPreviewColorRgb = defaults.labelStylistPreviewColorRgb;
         this.restoreStylistPreviewColorFromConfig(cfg);
         WaypointOverlayLabelRenderer.clearSpriteCache();
      }
   }

   private static String formatDistanceForUi(int blocks) {
      int m = Math.max(0, blocks);
      if (m < 1000) {
         return m + "m";
      } else if (m < 10000) {
         int tenths = (m + 50) / 100;
         int whole = tenths / 10;
         int frac = tenths % 10;
         return whole >= 10 ? "10K" : whole + "." + frac + "K";
      } else if (m < 1000000) {
         return (m + 500) / 1000 + "K";
      } else {
         int tenths = (m + 50000) / 100000;
         int whole = tenths / 10;
         int frac = tenths % 10;
         return whole >= 10 ? whole + "M" : whole + "." + frac + "M";
      }
   }

   private void captureContentBaseY() {
      this.contentBaseY.clear();
      this.contentBaseActive.clear();

      for (GuiEventListener child : this.children()) {
         if (child instanceof AbstractWidget w) {
            int y = w.getY();
            if (y >= this.contentTop && !this.fixedWidgets.contains(w)) {
               this.contentBaseY.put(w, y);
               this.contentBaseActive.put(w, w.active);
            }
         }
      }
   }

   private void recomputeContentScrollBounds() {
      int viewH = Math.max(1, this.contentBottom - this.contentTop);
      int maxY = this.contentTop;

      for (Entry<AbstractWidget, Integer> e : this.contentBaseY.entrySet()) {
         AbstractWidget w = e.getKey();
         int by = e.getValue();
         maxY = Math.max(maxY, by + w.getHeight());
      }

      for (WwSettingsScreen.RowText row : this.rowTexts) {
         int rowBottom = row.y + this.rowTextRenderHeight(row);
         maxY = Math.max(maxY, rowBottom);
      }

      for (WwSettingsScreen.Header header : this.headers) {
         maxY = Math.max(maxY, header.y + 9 + 2);
      }

      int contentH = Math.max(0, maxY - this.contentTop);
      this.contentMaxScroll = Math.max(0, contentH - viewH + 8);
      this.contentScroll = Mth.clamp(this.contentScroll, 0, this.contentMaxScroll);
   }

   private int rowTextRenderHeight(WwSettingsScreen.RowText row) {
      if (row != null && this.font != null) {
         int lineH = 9;
         int lineGap = 1;
         int padTop = 2;
         int h = 14;
         int cursorY = 2;
         if (row.meta != null && !row.meta.isBlank()) {
            List<FormattedCharSequence> metaLines = this.font.split(Component.literal(row.meta), Math.max(1, row.w));
            int metaCount = Math.max(1, metaLines.size());
            cursorY += metaCount * lineH + Math.max(0, metaCount - 1) * 1 + 3;
            h = Math.max(h, cursorY);
         }

         cursorY += lineH + 1;
         h = Math.max(h, cursorY);
         if (row.description != null && !row.description.isBlank()) {
            List<FormattedCharSequence> lines = this.font.split(Component.literal(row.description), Math.max(1, row.w));
            int n = Math.max(1, lines.size());
            h = Math.max(h, cursorY + n * lineH + Math.max(0, n - 1) * 1 + 2);
         }

         return h;
      } else {
         return 14;
      }
   }

   private void applyContentScroll() {
      for (Entry<AbstractWidget, Integer> e : this.contentBaseY.entrySet()) {
         AbstractWidget w = e.getKey();
         if (this.isSearchActive() || this.page != WwSettingsScreen.Page.WAYPOINTS_LABEL_STYLIST || !this.stylistLeftScrollBaseYByWidget.containsKey(w)) {
            int by = e.getValue();
            int ny = by - this.contentScroll;
            w.setY(ny);
            boolean visible = ny + w.getHeight() >= this.contentTop && ny <= this.contentBottom;
            w.visible = visible;
            boolean baseActive = this.contentBaseActive.getOrDefault(w, Boolean.TRUE);
            w.active = visible && baseActive;
         }
      }
   }

   private int addHeader(int y, String text) {
      this.currentSectionHeader = text;
      if (this.searchIndexingMode) {
         this.searchIndexSection = text;
      }

      if (this.searchFilterMode) {
         this.pendingSearchSectionHeader = text;
         return y;
      } else {
         this.headers.add(new WwSettingsScreen.Header(y, text, null, -11756801));
         return y + 16;
      }
   }

   private int addHeaderLink(int y, String text, WwSettingsScreen.Page targetPage) {
      this.currentSectionHeader = text;
      if (this.searchIndexingMode) {
         this.searchIndexSection = text;
      }

      if (this.searchFilterMode) {
         this.pendingSearchSectionHeader = text;
         return y;
      } else {
         this.headers.add(new WwSettingsScreen.Header(y, text, targetPage, -11756801));
         return y + 16;
      }
   }

   private int controlWidthForRows() {
      int innerW = Math.max(1, this.panelWidth - 28);
      return Math.min(260, Math.max(160, (int)Math.round(innerW * 0.34)));
   }

   private int preferredSearchControlWidth(AbstractWidget control, int fallback) {
      if (this.searchFilterMode && control != null) {
         String className = control.getClass().getSimpleName();
         if (control instanceof AbstractSliderButton) {
            return Math.min(320, Math.max(240, fallback));
         } else if (className != null && className.toLowerCase(Locale.ROOT).contains("dropdown")) {
            return Math.min(320, Math.max(240, fallback));
         } else if (control instanceof GlassyButton button) {
            int textW = this.font != null ? this.font.width(button.getMessage()) : 80;
            return Math.min(220, Math.max(132, textW + 34));
         } else {
            return Math.min(220, Math.max(164, fallback));
         }
      } else {
         return fallback;
      }
   }

   private int addSettingRow(int y, int rowH, int rowGap, String label, String description, AbstractWidget control) {
      return this.addSettingRow(y, rowH, rowGap, label, description, control, null);
   }

   private int addSettingRow(int y, int rowH, int rowGap, String label, String description, AbstractWidget control, Runnable labelAction) {
      if (!this.matchesSearchRow(label, description)) {
         return y;
      } else {
         y = this.flushSearchHeaders(y);
         int pad = this.searchFilterMode ? 20 : 14;
         int innerX = this.panelLeft + pad;
         int innerW = Math.max(1, this.panelWidth - pad * 2);
         int controlW = this.searchFilterMode ? this.preferredSearchControlWidth(control, this.controlWidthForRows()) : this.controlWidthForRows();
         int gap = this.searchFilterMode ? 18 : 12;
         boolean stackControl = !this.searchFilterMode && innerW < controlW + gap + 160;
         int labelW = Math.min(380, Math.max(200, innerW - controlW - gap));
         int controlX = innerX + labelW + gap;
         if (controlX + controlW > this.panelRight - pad) {
            controlX = this.panelRight - pad - controlW;
            labelW = Math.max(0, controlX - innerX - gap);
         }
         if (stackControl) {
            labelW = innerW;
            controlW = Math.min(controlW, innerW);
            controlX = innerX;
         }

         if (control != null) {
            control.setX(controlX);
            control.setY(y);
            control.setWidth(controlW);
            control.setHeight(rowH);
            this.addRenderableWidget(control);
         }

         this.searchRowTextAllowed = true;
         int extra = this.addRowText(y, label, description, innerX, labelW, rowH, labelAction);
         this.searchRowTextAllowed = false;
         int rowHeight = rowH + extra;
         if (stackControl) {
            int controlY = y + rowH + extra + 4;
            if (control != null) {
               control.setY(controlY);
            }
            rowHeight = controlY + rowH - y;
         }
         if (this.searchFilterMode) {
            if (control != null) {
               control.setY(y + Math.max(0, (rowHeight - rowH) / 2));
            }

            String meta = this.currentSearchMetaLine();
            int targetY = y + this.searchTitleOffset(meta, labelW);
            this.searchJumpTargets
               .add(
                  new WwSettingsScreen.SearchJumpTarget(
                     this.page, this.currentSectionHeader, label, innerX, targetY, Math.max(18, labelW), this.font != null ? 9 + 4 : rowH
                  )
               );
         } else if (this.matchesJumpHighlight(label)) {
            this.jumpHighlightBaseX = innerX - 6;
            this.jumpHighlightBaseY = y - 3;
            this.jumpHighlightW = Math.max(1, controlX + controlW - innerX + 12);
            this.jumpHighlightH = rowHeight + 6;
         }

         if (!this.searchFilterMode && labelAction != null && this.font != null) {
            this.rowActionTargets
               .add(
                  new WwSettingsScreen.RowActionTarget(
                     innerX, y + 2, Math.max(18, Math.min(labelW, this.font.width(label != null ? label : ""))), 9 + 4, labelAction
                  )
               );
         }

         return y + rowHeight + rowGap + this.searchResultExtraGap();
      }
   }

   private int addKeybindRow(int y, int rowH, int rowGap, String label, String description, KeyMapping mapping) {
      return this.addKeybindRow(y, rowH, rowGap, label, description, mapping, null);
   }

   private int addKeybindRow(int y, int rowH, int rowGap, String label, String description, KeyMapping mapping, Runnable labelAction) {
      GlassyButton button = new GlassyButton(0, 0, 10, rowH, this.keybindButtonLabel(mapping), () -> this.beginKeybindCapture(mapping));
      this.keybindButtons.put(mapping, button);
      this.putTip(button, "Click, then press a key or mouse button to bind it.", "Press Esc while rebinding to clear it to Unbound.");
      return this.addSettingRow(y, rowH, rowGap, label, description, button, labelAction);
   }

   private int addToggleRow(int y, int rowH, int rowGap, String label, String description, BooleanSupplier getter, Consumer<Boolean> setter, boolean enabled) {
      if (!this.matchesSearchRow(label, description)) {
         return y;
      } else {
         y = this.flushSearchHeaders(y);
         int pad = this.searchFilterMode ? 20 : 14;
         int innerX = this.panelLeft + pad;
         int innerW = Math.max(1, this.panelWidth - pad * 2);
         int toggleW = Math.max(42, rowH * 2);
         int toggleH = Math.max(14, rowH - 2);
         int controlW = this.searchFilterMode ? toggleW : Math.max(toggleW, this.controlWidthForRows());
         int gap = this.searchFilterMode ? 18 : 12;
         boolean stackControl = !this.searchFilterMode && innerW < controlW + gap + 160;
         int labelW = Math.min(380, Math.max(200, innerW - controlW - gap));
         int controlX = innerX + labelW + gap;
         if (controlX + controlW > this.panelRight - pad) {
            controlX = this.panelRight - pad - controlW;
            labelW = Math.max(0, controlX - innerX - gap);
         }
         if (stackControl) {
            labelW = innerW;
            controlX = innerX;
         }

         GlassyToggle toggle = new GlassyToggle(controlX, y + (rowH - toggleH) / 2, toggleW, toggleH, getter, setter);
         toggle.active = enabled;
         this.addRenderableWidget(toggle);
         this.searchRowTextAllowed = true;
         int extra = this.addRowText(y, label, description, innerX, labelW, rowH);
         this.searchRowTextAllowed = false;
         int rowHeight = rowH + extra;
         if (stackControl) {
            toggle.setY(y + rowH + extra + 4 + (rowH - toggleH) / 2);
            rowHeight = toggle.getY() + toggleH - y;
         }
         if (this.searchFilterMode) {
            toggle.setY(y + Math.max(0, (rowHeight - toggleH) / 2));
            String meta = this.currentSearchMetaLine();
            int targetY = y + this.searchTitleOffset(meta, labelW);
            this.searchJumpTargets
               .add(
                  new WwSettingsScreen.SearchJumpTarget(
                     this.page, this.currentSectionHeader, label, innerX, targetY, Math.max(18, labelW), this.font != null ? 9 + 4 : rowH
                  )
               );
         } else if (this.matchesJumpHighlight(label)) {
            this.jumpHighlightBaseX = innerX - 6;
            this.jumpHighlightBaseY = y - 3;
            this.jumpHighlightW = Math.max(1, controlX + controlW - innerX + 12);
            this.jumpHighlightH = rowHeight + 6;
         }

         return y + rowHeight + rowGap + this.searchResultExtraGap();
      }
   }

   private int addToggleRowWithButton(
      int y,
      int rowH,
      int rowGap,
      String label,
      String description,
      BooleanSupplier getter,
      Consumer<Boolean> setter,
      boolean enabled,
      String buttonLabel,
      Runnable buttonAction
   ) {
      if (!this.matchesSearchRow(label, description)) {
         return y;
      } else {
         y = this.flushSearchHeaders(y);
         int pad = this.searchFilterMode ? 20 : 14;
         int innerX = this.panelLeft + pad;
         int innerW = Math.max(1, this.panelWidth - pad * 2);
         int toggleW = Math.max(42, rowH * 2);
         int toggleH = Math.max(14, rowH - 2);
         int preferredButtonW = this.searchFilterMode
            ? Math.max(
               92,
               Math.min(
                  164,
                  (this.font != null ? this.font.width(Component.literal(buttonLabel != null ? buttonLabel : "Edit")) : 48) + 34
               )
            )
            : 74;
         int controlW = this.searchFilterMode ? toggleW + 12 + preferredButtonW : Math.max(this.controlWidthForRows(), toggleW + 8 + preferredButtonW);
         int gap = this.searchFilterMode ? 18 : 12;
         int labelW = Math.min(380, Math.max(200, innerW - controlW - gap));
         int controlX = innerX + labelW + gap;
         if (controlX + controlW > this.panelRight - pad) {
            controlX = this.panelRight - pad - controlW;
            labelW = Math.max(0, controlX - innerX - gap);
         }

         int buttonX = controlX + toggleW + (this.searchFilterMode ? 12 : 8);
         int buttonW = Math.max(54, Math.min(96, controlX + controlW - buttonX));
         GlassyButton[] buttonRef = new GlassyButton[1];
         GlassyToggle toggle = new GlassyToggle(controlX, y + (rowH - toggleH) / 2, toggleW, toggleH, getter, v -> {
            if (setter != null) {
               setter.accept(v);
            }

            GlassyButton linkedButton = buttonRef[0];
            if (linkedButton != null) {
               linkedButton.active = enabled && getter != null && getter.getAsBoolean();
            }
         });
         toggle.active = enabled;
         this.addRenderableWidget(toggle);
         GlassyButton btn = new GlassyButton(
            buttonX, y, buttonW, rowH, Component.literal(buttonLabel != null ? buttonLabel : "Edit"), buttonAction != null ? buttonAction : () -> {}
         );
         btn.active = enabled && getter.getAsBoolean();
         buttonRef[0] = btn;
         this.addRenderableWidget(btn);
         this.searchRowTextAllowed = true;
         int extra = this.addRowText(y, label, description, innerX, labelW, rowH);
         this.searchRowTextAllowed = false;
         int rowHeight = rowH + extra;
         if (this.searchFilterMode) {
            int centeredY = y + Math.max(0, (rowHeight - rowH) / 2);
            toggle.setY(centeredY + (rowH - toggleH) / 2);
            btn.setY(centeredY);
            String meta = this.currentSearchMetaLine();
            int targetY = y + this.searchTitleOffset(meta, labelW);
            this.searchJumpTargets
               .add(
                  new WwSettingsScreen.SearchJumpTarget(
                     this.page, this.currentSectionHeader, label, innerX, targetY, Math.max(18, labelW), this.font != null ? 9 + 4 : rowH
                  )
               );
         } else if (this.matchesJumpHighlight(label)) {
            this.jumpHighlightBaseX = innerX - 6;
            this.jumpHighlightBaseY = y - 3;
            this.jumpHighlightW = Math.max(1, controlX + controlW - innerX + 12);
            this.jumpHighlightH = rowHeight + 6;
         }

         return y + rowH + rowGap + extra + this.searchResultExtraGap();
      }
   }

   private int addToggleRowWithKeybindButton(
      int y, int rowH, int rowGap, String label, String description, BooleanSupplier getter, Consumer<Boolean> setter, boolean enabled, KeyMapping mapping
   ) {
      if (!this.matchesSearchRow(label, description)) {
         return y;
      } else {
         y = this.flushSearchHeaders(y);
         int pad = this.searchFilterMode ? 20 : 14;
         int innerX = this.panelLeft + pad;
         int innerW = Math.max(1, this.panelWidth - pad * 2);
         int toggleW = Math.max(42, rowH * 2);
         int toggleH = Math.max(14, rowH - 2);
         int preferredButtonW = this.searchFilterMode
            ? Math.max(92, Math.min(164, (this.font != null ? this.font.width(this.keybindButtonLabel(mapping)) : 48) + 34))
            : 74;
         int controlW = this.searchFilterMode ? toggleW + 12 + preferredButtonW : Math.max(this.controlWidthForRows(), toggleW + 8 + preferredButtonW);
         int gap = this.searchFilterMode ? 18 : 12;
         int labelW = Math.min(380, Math.max(200, innerW - controlW - gap));
         int controlX = innerX + labelW + gap;
         if (controlX + controlW > this.panelRight - pad) {
            controlX = this.panelRight - pad - controlW;
            labelW = Math.max(0, controlX - innerX - gap);
         }

         int buttonX = controlX + toggleW + (this.searchFilterMode ? 12 : 8);
         int buttonW = Math.max(54, Math.min(96, controlX + controlW - buttonX));
         GlassyToggle toggle = new GlassyToggle(controlX, y + (rowH - toggleH) / 2, toggleW, toggleH, getter, setter);
         toggle.active = enabled;
         this.addRenderableWidget(toggle);
         GlassyButton btn = new GlassyButton(buttonX, y, buttonW, rowH, this.keybindButtonLabel(mapping), () -> this.beginKeybindCapture(mapping));
         this.keybindButtons.put(mapping, btn);
         btn.active = enabled;
         this.addRenderableWidget(btn);
         this.putTip(btn, "Click, then press a key or mouse button to bind it.", "Press Esc while rebinding to clear it to Unbound.");
         this.searchRowTextAllowed = true;
         int extra = this.addRowText(y, label, description, innerX, labelW, rowH);
         this.searchRowTextAllowed = false;
         int rowHeight = rowH + extra;
         if (this.searchFilterMode) {
            int centeredY = y + Math.max(0, (rowHeight - rowH) / 2);
            toggle.setY(centeredY + (rowH - toggleH) / 2);
            btn.setY(centeredY);
            String meta = this.currentSearchMetaLine();
            int targetY = y + this.searchTitleOffset(meta, labelW);
            this.searchJumpTargets
               .add(
                  new WwSettingsScreen.SearchJumpTarget(
                     this.page, this.currentSectionHeader, label, innerX, targetY, Math.max(18, labelW), this.font != null ? 9 + 4 : rowH
                  )
               );
         } else if (this.matchesJumpHighlight(label)) {
            this.jumpHighlightBaseX = innerX - 6;
            this.jumpHighlightBaseY = y - 3;
            this.jumpHighlightW = Math.max(1, controlX + controlW - innerX + 12);
            this.jumpHighlightH = rowHeight + 6;
         }

         return y + rowH + rowGap + extra + this.searchResultExtraGap();
      }
   }

   private int addToggleRowColored(
      int y,
      int rowH,
      int rowGap,
      String label,
      String description,
      BooleanSupplier getter,
      Consumer<Boolean> setter,
      boolean enabled,
      int labelColor,
      int descColor
   ) {
      if (!this.matchesSearchRow(label, description)) {
         return y;
      } else {
         y = this.flushSearchHeaders(y);
         int pad = this.searchFilterMode ? 20 : 14;
         int innerX = this.panelLeft + pad;
         int innerW = Math.max(1, this.panelWidth - pad * 2);
         int toggleW = Math.max(42, rowH * 2);
         int toggleH = Math.max(14, rowH - 2);
         int controlW = this.searchFilterMode ? toggleW : Math.max(toggleW, this.controlWidthForRows());
         int gap = this.searchFilterMode ? 18 : 12;
         int labelW = Math.min(380, Math.max(200, innerW - controlW - gap));
         int controlX = innerX + labelW + gap;
         if (controlX + controlW > this.panelRight - pad) {
            controlX = this.panelRight - pad - controlW;
            labelW = Math.max(0, controlX - innerX - gap);
         }

         GlassyToggle toggle = new GlassyToggle(controlX, y + (rowH - toggleH) / 2, toggleW, toggleH, getter, setter);
         toggle.active = enabled;
         this.addRenderableWidget(toggle);
         this.searchRowTextAllowed = true;
         int extra = this.addRowText(y, label, description, innerX, labelW, labelColor, descColor, rowH);
         this.searchRowTextAllowed = false;
         int rowHeight = rowH + extra;
         if (this.searchFilterMode) {
            toggle.setY(y + Math.max(0, (rowHeight - toggleH) / 2));
            String meta = this.currentSearchMetaLine();
            int targetY = y + this.searchTitleOffset(meta, labelW);
            this.searchJumpTargets
               .add(
                  new WwSettingsScreen.SearchJumpTarget(
                     this.page, this.currentSectionHeader, label, innerX, targetY, Math.max(18, labelW), this.font != null ? 9 + 4 : rowH
                  )
               );
         } else if (this.matchesJumpHighlight(label)) {
            this.jumpHighlightBaseX = innerX - 6;
            this.jumpHighlightBaseY = y - 3;
            this.jumpHighlightW = Math.max(1, controlX + controlW - innerX + 12);
            this.jumpHighlightH = rowHeight + 6;
         }

         return y + rowH + rowGap + extra + this.searchResultExtraGap();
      }
   }

   private int addRowText(int y, String label, String description, int x, int w, int rowH) {
      return this.addRowText(y, label, description, x, w, -1381654, -7364429, rowH, null);
   }

   private int addRowText(int y, String label, String description, int x, int w, int labelColor, int descColor, int rowH) {
      return this.addRowText(y, label, description, x, w, labelColor, descColor, rowH, null);
   }

   private int addRowText(int y, String label, String description, int x, int w, int rowH, Runnable action) {
      return this.addRowText(y, label, description, x, w, -1381654, -7364429, rowH, action);
   }

   private int addRowText(int y, String label, String description, int x, int w, int labelColor, int descColor, int rowH, Runnable action) {
      if (label == null) {
         label = "";
      }

      if (description != null && description.isBlank()) {
         description = null;
      }

      if (this.searchFilterMode && !this.searchRowTextAllowed) {
         return 0;
      } else {
         this.recordSearchEntry(label, description);
         int width = Math.max(0, w);
         String meta = this.currentSearchMetaLine();
         int extra = this.computeRowTextExtraHeight(meta, description, width, rowH);
         this.rowTexts.add(new WwSettingsScreen.RowText(y, label, description, meta, rowH + extra, x, width, labelColor, descColor, action));
         return extra;
      }
   }

   private void addRowText(int y, String label, String description, int x, int w) {
      this.addRowText(y, label, description, x, w, 20);
   }

   private void addRowText(int y, String label, String description, int x, int w, int labelColor, int descColor) {
      this.addRowText(y, label, description, x, w, labelColor, descColor, 20);
   }

   private int addStylistRowText(int y, String label, String description, int x, int w, int rowH) {
      if (label == null) {
         label = "";
      }

      if (description != null && description.isBlank()) {
         description = null;
      }

      if (this.searchFilterMode && !this.searchRowTextAllowed) {
         return 0;
      } else {
         this.recordSearchEntry(label, description);
         int width = Math.max(0, w);
         String meta = this.currentSearchMetaLine();
         int extra = this.computeRowTextExtraHeight(meta, description, width, rowH);
         this.stylistRowTexts.add(new WwSettingsScreen.RowText(y, label, description, meta, rowH + extra, x, width, -1381654, -7364429, null));
         return extra;
      }
   }

   private void addStylistRowText(int y, String label, String description, int x, int w) {
      this.addStylistRowText(y, label, description, x, w, 20);
   }

   private int computeRowTextExtraHeight(String meta, String description, int w, int rowH) {
      if ((description != null && !description.isBlank() || meta != null && !meta.isBlank()) && this.font != null) {
         int base = Math.max(1, rowH);
         int width = Math.max(1, w);
         int lineH = 9;
         int lineGap = 1;
         int padTop = 2;
         int needed = padTop + lineH + 2;
         if (meta != null && !meta.isBlank()) {
            List<FormattedCharSequence> metaLines = this.font.split(Component.literal(meta), width);
            int metaCount = Math.max(1, metaLines.size());
            needed += metaCount * lineH + Math.max(0, metaCount - 1) * lineGap + 3;
         }

         if (description != null && !description.isBlank()) {
            List<FormattedCharSequence> lines = this.font.split(Component.literal(description), width);
            int n = Math.max(1, lines.size());
            needed += n * lineH + Math.max(0, n - 1) * lineGap + 2;
         }

         return Math.max(0, needed - base);
      } else {
         return 0;
      }
   }

   private void renderRowTextsWrapped(GuiGraphics guiGraphics) {
      if (guiGraphics != null && this.font != null) {
         String ellipsis = "...";
         int lineH = 9;
         int lineGap = 1;
         int padTop = 2;

         for (WwSettingsScreen.RowText row : this.rowTexts) {
            int yy = row.y - this.contentScroll;
            int h = 14;
            int cursorY = yy + 2;
            List<FormattedCharSequence> metaLines = List.of();
            if (row.meta != null && !row.meta.isBlank()) {
               metaLines = this.font.split(Component.literal(row.meta), Math.max(1, row.w));
               int metaCount = Math.max(1, metaLines.size());
               h = Math.max(h, 2 + metaCount * lineH + Math.max(0, metaCount - 1) * 1);
            }

            int labelY = cursorY;
            if (!metaLines.isEmpty()) {
               labelY = cursorY + metaLines.size() * lineH + Math.max(0, metaLines.size() - 1) * 1 + 3;
               h = Math.max(h, labelY - yy);
            }

            int descStartOff = labelY - yy + lineH + 1;
            if (row.description != null && !row.description.isBlank()) {
               List<FormattedCharSequence> lines = this.font.split(Component.literal(row.description), Math.max(1, row.w));
               int n = Math.max(1, lines.size());
               h = Math.max(h, descStartOff + n * lineH + Math.max(0, n - 1) * 1 + 2);
            }

            if (yy + h >= this.contentTop && yy <= this.contentBottom) {
               int x = row.x;
               int w = row.w;
               if (this.searchFilterMode && row.boxHeight > 0) {
                  int cardX = this.resultCardX();
                  int cardW = this.resultCardW();
                  int cardY = yy - 6;
                  int cardH = Math.max(row.boxHeight, h) + 10;
                  guiGraphics.fill(cardX, cardY, cardX + cardW, cardY + cardH, 639048482);
                  guiGraphics.renderOutline(cardX, cardY, cardW, cardH, 911301736);
                  guiGraphics.hLine(cardX + 1, cardX + cardW - 2, cardY + 1, 419430399);
               }

               for (int i = 0; i < metaLines.size(); i++) {
                  guiGraphics.drawString(this.font, metaLines.get(i), x, cursorY + i * (lineH + 1), -4208688, false);
               }

               String label = row.label != null ? row.label : "";
               if (w > 0 && this.font.width(label) > w && w > this.font.width("...")) {
                  label = this.font.plainSubstrByWidth(label, w - this.font.width("...")) + "...";
               }

               WwSettingsScreen.SearchJumpTarget jumpTarget = this.searchFilterMode ? this.findSearchJumpTargetForRow(row) : null;
               Component labelComponent = this.searchFilterMode
                  ? Component.literal(label).withStyle(ChatFormatting.UNDERLINE)
                  : Component.literal(label);
               int labelColor = jumpTarget != null ? -1381654 : row.labelColor;
               guiGraphics.drawString(this.font, labelComponent, x, labelY, labelColor, false);
               if (row.description != null && !row.description.isBlank()) {
                  List<FormattedCharSequence> lines = this.font.split(Component.literal(row.description), Math.max(1, w));
                  int ty = yy + descStartOff;
                  int dy = lineH + 1;

                  for (int i = 0; i < lines.size(); i++) {
                     guiGraphics.drawString(this.font, lines.get(i), x, ty + i * dy, row.descColor, false);
                  }
               }
            }
         }
      }
   }

   private void renderStylistRowTextsWrapped(GuiGraphics guiGraphics) {
      if (guiGraphics != null && this.font != null && !this.stylistRowTexts.isEmpty()) {
         String ellipsis = "...";
         int lineH = 9;
         int lineGap = 1;
         int padTop = 2;

         for (WwSettingsScreen.RowText row : this.stylistRowTexts) {
            int yy = (int)Math.round(row.y - this.stylistLeftScroll);
            int h = 14;
            int cursorY = yy + 2;
            List<FormattedCharSequence> metaLines = List.of();
            if (row.meta != null && !row.meta.isBlank()) {
               metaLines = this.font.split(Component.literal(row.meta), Math.max(1, row.w));
               int metaCount = Math.max(1, metaLines.size());
               h = Math.max(h, 2 + metaCount * lineH + Math.max(0, metaCount - 1) * 1);
            }

            int labelY = cursorY;
            if (!metaLines.isEmpty()) {
               labelY = cursorY + metaLines.size() * lineH + Math.max(0, metaLines.size() - 1) * 1 + 3;
               h = Math.max(h, labelY - yy);
            }

            int descStartOff = labelY - yy + lineH + 1;
            if (row.description != null && !row.description.isBlank()) {
               List<FormattedCharSequence> lines = this.font.split(Component.literal(row.description), Math.max(1, row.w));
               int n = Math.max(1, lines.size());
               h = Math.max(h, descStartOff + n * lineH + Math.max(0, n - 1) * 1 + 2);
            }

            if (yy + h >= this.stylistLeftScrollTop && yy <= this.stylistLeftScrollBottom) {
               int x = row.x;
               int w = row.w;
               if (this.searchFilterMode && row.boxHeight > 0) {
                  int cardX = this.resultCardX();
                  int cardW = this.resultCardW();
                  int cardY = yy - 6;
                  int cardH = Math.max(row.boxHeight, h) + 10;
                  guiGraphics.fill(cardX, cardY, cardX + cardW, cardY + cardH, 639048482);
                  guiGraphics.renderOutline(cardX, cardY, cardW, cardH, 911301736);
                  guiGraphics.hLine(cardX + 1, cardX + cardW - 2, cardY + 1, 419430399);
               }

               for (int i = 0; i < metaLines.size(); i++) {
                  guiGraphics.drawString(this.font, metaLines.get(i), x, cursorY + i * (lineH + 1), -4208688, false);
               }

               String label = row.label != null ? row.label : "";
               if (w > 0 && this.font.width(label) > w && w > this.font.width("...")) {
                  label = this.font.plainSubstrByWidth(label, w - this.font.width("...")) + "...";
               }

               WwSettingsScreen.SearchJumpTarget jumpTarget = this.searchFilterMode ? this.findSearchJumpTargetForRow(row) : null;
               Component labelComponent = this.searchFilterMode
                  ? Component.literal(label).withStyle(ChatFormatting.UNDERLINE)
                  : Component.literal(label);
               int labelColor = jumpTarget != null ? -1381654 : row.labelColor;
               guiGraphics.drawString(this.font, labelComponent, x, labelY, labelColor, false);
               if (row.description != null && !row.description.isBlank()) {
                  List<FormattedCharSequence> lines = this.font.split(Component.literal(row.description), Math.max(1, w));
                  int ty = yy + descStartOff;
                  int dy = lineH + 1;

                  for (int i = 0; i < lines.size(); i++) {
                     guiGraphics.drawString(this.font, lines.get(i), x, ty + i * dy, row.descColor, false);
                  }
               }
            }
         }
      }
   }

   private void renderRowTexts(GuiGraphics guiGraphics) {
      if (guiGraphics != null && this.font != null) {
         for (WwSettingsScreen.RowText row : this.rowTexts) {
            int yy = row.y - this.contentScroll;
            if (yy + 14 >= this.contentTop && yy <= this.contentBottom) {
               int x = row.x;
               int w = row.w;
               String label = row.label != null ? row.label : "";
               if (w > 0 && this.font.width(label) > w && w > this.font.width("…")) {
                  label = this.font.plainSubstrByWidth(label, w - this.font.width("…")) + "…";
               }

               guiGraphics.drawString(this.font, Component.literal(label), x, yy + 2, row.labelColor, false);
               if (row.description != null && !row.description.isBlank()) {
                  String desc = row.description;
                  if (w > 0 && this.font.width(desc) > w && w > this.font.width("…")) {
                     desc = this.font.plainSubstrByWidth(desc, w - this.font.width("…")) + "…";
                  }

                  guiGraphics.drawString(this.font, Component.literal(desc), x, yy + 12, row.descColor, false);
               }
            }
         }
      }
   }

   private float computeUiScale() {
      if (this.width <= 0) {
         return 1.0F;
      } else {
         float t = this.width / 520.0F;
         return Math.max(0.75F, Math.min(1.0F, t));
      }
   }

   private void renderFocusOutlines(GuiGraphics guiGraphics, int mouseX, int mouseY) {
      for (GuiEventListener child : this.children()) {
         if (child instanceof AbstractWidget widget
            && widget != this.settingsSearchBox
            && !(widget instanceof AbstractSliderButton)
            && !(widget instanceof GlassyRangeSlider)
            && widget.visible
            && widget.active) {
            boolean hovered = widget.isMouseOver(mouseX, mouseY);
            if (hovered || widget.isFocused()) {
               renderCleanOutline(
                  guiGraphics,
                  widget.getX() - 1,
                  widget.getY() - 1,
                  widget.getWidth() + 2,
                  widget.getHeight() + 2,
                  -2142463233
               );
            }
         }
      }
   }

   private static void renderCleanOutline(GuiGraphics guiGraphics, int x, int y, int w, int h, int color) {
      if (guiGraphics != null && w > 0 && h > 0) {
         int x2 = x + w;
         int y2 = y + h;
         guiGraphics.fill(x, y, x2, y + 1, color);
         guiGraphics.fill(x, y2 - 1, x2, y2, color);
         if (h > 2) {
            guiGraphics.fill(x, y + 1, x + 1, y2 - 1, color);
            guiGraphics.fill(x2 - 1, y + 1, x2, y2 - 1, color);
         }
      }
   }

   private static void renderThickOutline(GuiGraphics guiGraphics, int x, int y, int w, int h, int color, int thickness) {
      if (guiGraphics != null && w > 0 && h > 0) {
         int t = Math.max(1, thickness);
         int x2 = x + w;
         int y2 = y + h;
         guiGraphics.fill(x, y, x2, Math.min(y2, y + t), color);
         guiGraphics.fill(x, Math.max(y, y2 - t), x2, y2, color);
         guiGraphics.fill(x, y, Math.min(x2, x + t), y2, color);
         guiGraphics.fill(Math.max(x, x2 - t), y, x2, y2, color);
      }
   }

   private int scFloor(int v) {
      return v;
   }

   private int scCeil(int v) {
      return v;
   }

   // $VF: Could not verify finally blocks. A semaphore variable has been added to preserve control flow.
   // Please report this to the Vineflower issue tracker, at https://github.com/Vineflower/vineflower/issues with a copy of the class file (if you have the rights to distribute it!)
   private boolean runWithScrollableWidgetsDisabledIfOutside(double mouseY, BooleanSupplier action) {
      if (action == null) {
         return false;
      } else if (mouseY >= this.contentTop && mouseY <= this.contentBottom) {
         return action.getAsBoolean();
      } else {
         ArrayList<AbstractWidget> disabled = new ArrayList<>();
         ArrayList<Boolean> prev = new ArrayList<>();

         for (AbstractWidget w : this.contentBaseY.keySet()) {
            if (w != null) {
               disabled.add(w);
               prev.add(w.active);
               w.active = false;
            }
         }

         boolean var11 = false /* VF: Semaphore variable */;

         boolean var13;
         try {
            var11 = true;
            var13 = action.getAsBoolean();
            var11 = false;
         } finally {
            if (var11) {
               for (int i = 0; i < disabled.size(); i++) {
                  disabled.get(i).active = prev.get(i);
               }
            }
         }

         for (int i = 0; i < disabled.size(); i++) {
            disabled.get(i).active = prev.get(i);
         }

         return var13;
      }
   }

   private static Component onOffLabel(String label, boolean enabled) {
      return Component.literal(label + ": ")
         .append(Component.literal(enabled ? "ON" : "OFF").withStyle(enabled ? ChatFormatting.GREEN : ChatFormatting.RED));
   }

   private static Component onOffLabel(Component label, boolean enabled) {
      MutableComponent base = (label != null ? label.copy() : Component.empty().copy()).append(Component.literal(": "));
      return base.append(Component.literal(enabled ? "ON" : "OFF").withStyle(enabled ? ChatFormatting.GREEN : ChatFormatting.RED));
   }

   private static WwConfig.WaypointRenderMode nextRenderMode(WwConfig.WaypointRenderMode cur) {
      WwConfig.WaypointRenderMode mode = cur != null ? cur : WwConfig.WaypointRenderMode.ALL;

      return switch (mode) {
         case ALL -> WwConfig.WaypointRenderMode.LABELS_ONLY;
         case LABELS_ONLY -> WwConfig.WaypointRenderMode.BLOCKS_ONLY;
         case BLOCKS_ONLY -> WwConfig.WaypointRenderMode.NONE;
         case NONE -> WwConfig.WaypointRenderMode.ALL;
      };
   }

   private static Component renderModeLabel() {
      WwConfig.WaypointRenderMode mode = wWaypointsClient.getConfig().waypointRenderMode;
      mode = mode != null ? mode : WwConfig.WaypointRenderMode.ALL;

      return Component.literal("Render Waypoints: " + switch (mode) {
         case ALL -> "Render All";
         case LABELS_ONLY -> "Labels Only";
         case BLOCKS_ONLY -> "Blocks Only";
         case NONE -> "None";
      });
   }

   private static WwConfig.RandomColorsMode nextRandomColorsMode(WwConfig.RandomColorsMode cur) {
      WwConfig.RandomColorsMode mode = cur != null ? cur : WwConfig.RandomColorsMode.ON;

      return switch (mode) {
         case ON -> WwConfig.RandomColorsMode.CLUMPS_ONLY;
         case CLUMPS_ONLY -> WwConfig.RandomColorsMode.OFF;
         case OFF -> WwConfig.RandomColorsMode.ON;
      };
   }

   private static Component randomColorsModeLabel() {
      WwConfig.RandomColorsMode mode = wWaypointsClient.getConfig().randomColorsMode;
      mode = mode != null ? mode : WwConfig.RandomColorsMode.ON;

      return Component.literal("Random Colors: " + switch (mode) {
         case ON -> "Always";
         case CLUMPS_ONLY -> "Clumps Only";
         case OFF -> "Never";
      });
   }

   private void showStatus(Component message, ChatFormatting color) {
      this.statusMessage = message.copy().withStyle(color);
      this.statusMessageUntilMs = System.currentTimeMillis() + 4000L;
   }

   private void exportConfigToClipboard() {
      if (this.minecraft != null && this.minecraft.keyboardHandler != null) {
         String json = WwConfigStorage.toSettingsJson(wWaypointsClient.getConfig());
         this.minecraft.keyboardHandler.setClipboard(json);
         this.showStatus(Component.literal("Exported settings to clipboard."), ChatFormatting.GREEN);
      } else {
         this.showStatus(Component.literal("Clipboard not available."), ChatFormatting.RED);
      }
   }

   private void importConfigFromClipboard() {
      if (this.minecraft != null && this.minecraft.keyboardHandler != null) {
         String text = this.minecraft.keyboardHandler.getClipboard();

         WwConfig cfg;
         try {
            cfg = WwConfigStorage.fromJson(text);
         } catch (Exception var4) {
            cfg = null;
         }

         if (cfg == null) {
            this.showStatus(Component.literal("Invalid JSON in clipboard."), ChatFormatting.RED);
         } else {
            wWaypointsClient.applyConfig(cfg);
            this.showStatus(Component.literal("Imported settings from clipboard."), ChatFormatting.GREEN);
            this.init();
         }
      } else {
         this.showStatus(Component.literal("Clipboard not available."), ChatFormatting.RED);
      }
   }

   private void exportConfigToFile() {
      if (this.minecraft != null) {
         WwConfig cfg = wWaypointsClient.getConfig();
         String json = WwConfigStorage.toSettingsJson(cfg);
         this.showStatus(Component.literal("Opening save dialog..."), ChatFormatting.GRAY);
         Minecraft mc = this.minecraft;
         new Thread(() -> {
            syncLastNativeDialogDirFromConfig();
            Path chosen = openSettingsFileDialog("Export wWaypoints settings", 1, suggestedSettingsFileName());
            mc.execute(() -> {
               if (chosen == null) {
                  this.showStatus(Component.literal("Save canceled."), ChatFormatting.GRAY);
               } else {
                  Path out = ensureExtension(chosen, ".wsettings");
                  persistLastImportExportDir(out);

                  try {
                     Path parent = out.toAbsolutePath().getParent();
                     if (parent != null) {
                        Files.createDirectories(parent);
                     }

                     Files.writeString(out, json != null ? json : "");
                     this.showStatus(Component.literal("Saved: " + out.getFileName()), ChatFormatting.GREEN);
                  } catch (Exception var5) {
                     this.showStatus(Component.literal("Save failed."), ChatFormatting.RED);
                  }
               }
            });
         }, "wwaypoints-settings-export-dialog").start();
      }
   }

   private void importConfigFromFile() {
      if (this.minecraft != null) {
         this.showStatus(Component.literal("Opening open dialog..."), ChatFormatting.GRAY);
         Minecraft mc = this.minecraft;
         new Thread(() -> {
            syncLastNativeDialogDirFromConfig();
            Path chosen = openSettingsFileDialog("Import wWaypoints settings", 0, null);
            if (chosen == null) {
               mc.execute(() -> this.showStatus(Component.literal("Open canceled."), ChatFormatting.GRAY));
            } else {
               String text;
               try {
                  text = Files.readString(chosen);
               } catch (Exception var7) {
                  mc.execute(() -> this.showStatus(Component.literal("Failed to read file."), ChatFormatting.RED));
                  return;
               }

               WwConfig importedTemp;
               try {
                  importedTemp = WwConfigStorage.fromJson(text);
               } catch (Exception var6) {
                  importedTemp = null;
               }

               WwConfig imported = importedTemp;
               mc.execute(() -> {
                  persistLastImportExportDir(chosen);
                  if (imported == null) {
                     this.showStatus(Component.literal("Invalid .wsettings file."), ChatFormatting.RED);
                  } else {
                     wWaypointsClient.applyConfig(imported);
                     this.showStatus(Component.literal("Imported settings."), ChatFormatting.GREEN);
                     this.init();
                  }
               });
            }
         }, "wwaypoints-settings-import-dialog").start();
      }
   }

   private static String suggestedSettingsFileName() {
      String base = "wwaypoints";

      try {
         Minecraft mc = Minecraft.getInstance();
         String user = null;

         try {
            if (mc != null && mc.getUser() != null) {
               user = mc.getUser().getName();
            }
         } catch (Throwable var4) {
         }

         if (user != null && !user.isBlank()) {
            String safe = user.replaceAll("[^a-zA-Z0-9_.-]", "_");
            if (!safe.isBlank()) {
               base = safe;
            }
         }
      } catch (Exception var5) {
      }

      return base + ".wsettings";
   }

   private static Path ensureExtension(Path path, String ext) {
      if (path == null) {
         return null;
      } else if (ext != null && !ext.isBlank()) {
         String name = path.getFileName() != null ? path.getFileName().toString() : "";
         String lower = name.toLowerCase(Locale.ROOT);
         String want = ext.toLowerCase(Locale.ROOT);
         return lower.endsWith(want) ? path : path.resolveSibling(name + ext);
      } else {
         return path;
      }
   }

   private static Path openSettingsFileDialog(String title, int mode, String defaultFile) {
      WwSettingsScreen.FileDialogPick tiny = openTinySettingsFileDialog(title, mode, defaultFile);
      if (tiny.isPicked()) {
         return tiny.path();
      } else if (tiny.isCanceled()) {
         return null;
      } else {
         WwSettingsScreen.FileDialogPick awt = openAwtSettingsFileDialog(title, mode, defaultFile);
         if (awt.isPicked()) {
            return awt.path();
         } else {
            return awt.isCanceled() ? null : openSwingSettingsFileDialog(title, mode, defaultFile);
         }
      }
   }

   private static WwSettingsScreen.FileDialogPick openTinySettingsFileDialog(String title, int mode, String defaultFile) {
      try {
         String initialDir = null;
         Path initial = lastNativeDialogDir;
         if (initial == null) {
            try {
               initial = WwPaths.baseDir();
            } catch (Exception var15) {
            }
         }

         if (initial != null) {
            initialDir = initial.toAbsolutePath().toString();
         }

         String[] patterns = new String[]{"*.wsettings"};
         String filterDesc = "wWaypoints settings (*.wsettings)";
         MemoryStack stack = MemoryStack.stackPush();

         String chosen;
         try {
            PointerBuffer filterPatterns = stack.mallocPointer(patterns.length);

            for (String p : patterns) {
               if (p != null && !p.isBlank()) {
                  filterPatterns.put(MemoryUtil.memAddress(stack.UTF8(p)));
               }
            }

            filterPatterns.flip();
            if (mode == 1) {
               String suggested = defaultFile != null && !defaultFile.isBlank() ? defaultFile : "wwaypoints-settings.wsettings";
               if (!suggested.toLowerCase(Locale.ROOT).endsWith(".wsettings")) {
                  suggested = suggested + ".wsettings";
               }

               String defaultPath = initialDir != null ? Path.of(initialDir).resolve(suggested).toString() : suggested;
               chosen = TinyFileDialogs.tinyfd_saveFileDialog(title, defaultPath, filterPatterns, filterDesc);
            } else {
               chosen = TinyFileDialogs.tinyfd_openFileDialog(title, initialDir, filterPatterns, filterDesc, false);
            }
         } catch (Throwable var16) {
            if (stack != null) {
               try {
                  stack.close();
               } catch (Throwable var14) {
                  var16.addSuppressed(var14);
               }
            }

            throw var16;
         }

         if (stack != null) {
            stack.close();
         }

         if (chosen != null && !chosen.isBlank()) {
            Path picked = Path.of(chosen);
            Path parent = picked.toAbsolutePath().getParent();
            if (parent != null) {
               lastNativeDialogDir = parent;
            }

            return WwSettingsScreen.FileDialogPick.picked(picked);
         } else {
            return WwSettingsScreen.FileDialogPick.canceled();
         }
      } catch (Throwable var17) {
         return WwSettingsScreen.FileDialogPick.failed();
      }
   }

   private static WwSettingsScreen.FileDialogPick openAwtSettingsFileDialog(String title, int mode, String defaultFile) {
      AtomicReference<Path> chosen = new AtomicReference<>(null);
      AtomicBoolean canceled = new AtomicBoolean(false);

      try {
         if (GraphicsEnvironment.isHeadless()) {
            return WwSettingsScreen.FileDialogPick.failed();
         }

         EventQueue.invokeAndWait(() -> {
            Frame owner = new Frame();
            owner.setUndecorated(true);
            owner.setAlwaysOnTop(true);

            try {
               owner.setVisible(true);
               owner.toFront();
               owner.requestFocus();
            } catch (Exception var22) {
            }

            FileDialog dialog = new FileDialog(owner, title, mode);

            try {
               dialog.setAlwaysOnTop(true);
               dialog.setModal(true);
               Path initialDir = lastNativeDialogDir;
               if (initialDir != null) {
                  dialog.setDirectory(initialDir.toAbsolutePath().toString());
               }

               if (defaultFile != null && !defaultFile.isBlank()) {
                  dialog.setFile(defaultFile);
               }

               dialog.setFilenameFilter((dirx, name) -> {
                  if (mode == 1) {
                     return true;
                  } else {
                     return name == null ? false : name.toLowerCase(Locale.ROOT).endsWith(".wsettings");
                  }
               });

               try {
                  dialog.setLocationRelativeTo(owner);
               } catch (Exception var21) {
               }

               dialog.setVisible(true);
               String file = dialog.getFile();
               String dir = dialog.getDirectory();
               if (file == null || dir == null) {
                  canceled.set(true);
                  return;
               }

               Path pickedx = Path.of(dir).resolve(file);
               chosen.set(pickedx);
               Path parent = pickedx.toAbsolutePath().getParent();
               if (parent != null) {
                  lastNativeDialogDir = parent;
               }
            } finally {
               dialog.dispose();

               try {
                  owner.dispose();
               } catch (Exception var20) {
               }
            }
         });
      } catch (Throwable var6) {
         return WwSettingsScreen.FileDialogPick.failed();
      }

      Path picked = chosen.get();
      if (picked != null) {
         return WwSettingsScreen.FileDialogPick.picked(picked);
      } else {
         return canceled.get() ? WwSettingsScreen.FileDialogPick.canceled() : WwSettingsScreen.FileDialogPick.failed();
      }
   }

   private static Path openSwingSettingsFileDialog(String title, int mode, String defaultFile) {
      try {
         if (GraphicsEnvironment.isHeadless()) {
            return null;
         } else {
            JFileChooser chooser = new JFileChooser();
            Path initialDir = lastNativeDialogDir;
            if (initialDir != null) {
               chooser.setCurrentDirectory(initialDir.toFile());
            }

            chooser.setDialogTitle(title);
            chooser.setFileFilter(new FileNameExtensionFilter("wWaypoints settings (*.wsettings)", "wsettings"));
            if (mode == 1 && defaultFile != null && !defaultFile.isBlank()) {
               chooser.setSelectedFile(Path.of(defaultFile).toFile());
            }

            int result = mode == 1 ? chooser.showSaveDialog(null) : chooser.showOpenDialog(null);
            if (result != 0) {
               return null;
            } else {
               Path picked = chooser.getSelectedFile() != null ? chooser.getSelectedFile().toPath() : null;
               if (picked == null) {
                  return null;
               } else {
                  Path parent = picked.toAbsolutePath().getParent();
                  if (parent != null) {
                     lastNativeDialogDir = parent;
                  }

                  return picked;
               }
            }
         }
      } catch (Throwable var8) {
         return null;
      }
   }

   private static void syncLastNativeDialogDirFromConfig() {
      WwConfig cfg = wWaypointsClient.getConfig();
      if (cfg != null && cfg.importExportLastFolder != null && !cfg.importExportLastFolder.isBlank()) {
         try {
            Path dir = Path.of(cfg.importExportLastFolder);
            lastNativeDialogDir = dir;
         } catch (Exception var2) {
         }
      }
   }

   private static void persistLastImportExportDir(Path pickedFile) {
      if (pickedFile != null) {
         Path dir = pickedFile.toAbsolutePath().getParent();
         if (dir != null) {
            lastNativeDialogDir = dir;
            WwConfig cfg = wWaypointsClient.getConfig();
            if (cfg != null) {
               cfg.importExportLastFolder = dir.toString();
               wWaypointsClient.saveConfig();
            }
         }
      }
   }

   private void putTip(AbstractWidget widget, String... lines) {
      if (widget != null && lines != null && lines.length != 0) {
         List<Component> components = new ArrayList<>();

         for (String line : lines) {
            if (line != null && !line.isBlank()) {
               components.add(Component.literal(line));
            }
         }

         if (!components.isEmpty()) {
            this.tooltips.put(widget, components);
         }
      }
   }

   private void putTip(AbstractWidget widget, Component... lines) {
      if (widget != null && lines != null && lines.length != 0) {
         List<Component> components = new ArrayList<>();

         for (Component line : lines) {
            if (line != null) {
               String s = line.getString();
               if (s != null && !s.isBlank()) {
                  components.add(line);
               }
            }
         }

         if (!components.isEmpty()) {
            this.tooltips.put(widget, components);
         }
      }
   }

   private void renderTooltips(GuiGraphics guiGraphics, int hoverMouseX, int hoverMouseY, int tooltipMouseX, int tooltipMouseY) {
      if (this.floatingTooltip != null && !this.floatingTooltip.isEmpty()) {
         guiGraphics.setComponentTooltipForNextFrame(this.font, this.floatingTooltip, tooltipMouseX, tooltipMouseY);
      } else {
         for (Entry<AbstractWidget, List<Component>> entry : this.tooltips.entrySet()) {
            AbstractWidget widget = entry.getKey();
            if (widget != null && widget.visible && widget.isMouseOver(hoverMouseX, hoverMouseY)) {
                guiGraphics.setComponentTooltipForNextFrame(this.font, entry.getValue(), tooltipMouseX, tooltipMouseY);
                return;
             }
          }
       }
   }

   private static String keyName(KeyMapping mapping) {
      if (mapping == null) {
         return "?";
      } else {
         Component c = mapping.getTranslatedKeyMessage();
         String s = c != null ? c.getString() : null;
         return s != null && !s.isBlank() ? s : "?";
      }
   }

   private static Integer parseRgb(String hex) {
      if (hex == null) {
         return null;
      } else {
         String s = hex.trim();
         if (s.startsWith("#")) {
            s = s.substring(1);
         }

         if (s.length() != 6) {
            return null;
         } else {
            try {
               return Integer.parseInt(s, 16) & 16777215;
            } catch (Exception var3) {
               return null;
            }
         }
      }
   }

   private static int clampPercent(int value) {
      return Math.max(0, Math.min(100, value));
   }

   private void renderStylistRowTexts(GuiGraphics guiGraphics) {
      if (guiGraphics != null && this.font != null && !this.stylistRowTexts.isEmpty()) {
         for (WwSettingsScreen.RowText row : this.stylistRowTexts) {
            int yy = (int)Math.round(row.y - this.stylistLeftScroll);
            if (yy + 14 >= this.stylistLeftScrollTop && yy <= this.stylistLeftScrollBottom) {
               int x = row.x;
               int w = row.w;
               String label = row.label != null ? row.label : "";
               if (w > 0 && this.font.width(label) > w && w > this.font.width("ƒ?İ")) {
                  label = this.font.plainSubstrByWidth(label, w - this.font.width("ƒ?İ")) + "ƒ?İ";
               }

               guiGraphics.drawString(this.font, Component.literal(label), x, yy + 2, row.labelColor, false);
               if (row.description != null && !row.description.isBlank()) {
                  String desc = row.description;
                  if (w > 0 && this.font.width(desc) > w && w > this.font.width("ƒ?İ")) {
                     desc = this.font.plainSubstrByWidth(desc, w - this.font.width("ƒ?İ")) + "ƒ?İ";
                  }

                  guiGraphics.drawString(this.font, Component.literal(desc), x, yy + 12, row.descColor, false);
               }
            }
         }
      }
   }

   private static void renderGlassySlider(
      GuiGraphics guiGraphics,
      int mouseX,
      int mouseY,
      int x,
      int y,
      int w,
      int h,
      double value,
      double defaultValue01,
      Component message,
      boolean active,
      boolean hovered
   ) {
      int pad = 8;
      int trackH = 3;
      int trackX0 = x + pad;
      int trackX1 = x + w - pad;
      int trackY = y + h - 7;
      int trackBg = active ? 0x66383838 : 0x30303030;
      guiGraphics.fill(trackX0, trackY, trackX1, trackY + trackH, trackBg);
      int knobW = 6;
      int knobH = 7;
      int knobHalf = knobW / 2;
      double clampedValue = Mth.clamp(value, 0.0, 1.0);
      int centerMin = trackX0 + knobHalf;
      int centerMax = trackX1 - knobHalf;
      int centerX = (int)Math.round(Mth.lerp(clampedValue, centerMin, Math.max(centerMin, centerMax)));
      if (Double.isFinite(defaultValue01)) {
         int notchX = (int)Math.round(Mth.lerp(Mth.clamp(defaultValue01, 0.0, 1.0), centerMin, Math.max(centerMin, centerMax)));
         guiGraphics.fill(notchX, trackY - 4, notchX + 1, trackY + trackH + 4, active ? 0x80FFFFFF : 0x40808080);
      }

      int knobX = centerX - knobHalf;
      int knobY = trackY - 2;
      int fillX = knobX + knobW / 2;
      if (fillX > trackX0) {
         int fill = active ? -11756801 : 0x40305078;
         guiGraphics.fill(trackX0, trackY, Math.min(fillX, trackX1), trackY + trackH, fill);
      }

      int knob;
      if (!active) {
         knob = 0x605A626B;
      } else if (hovered) {
         knob = 0xFF73BCFF;
      } else {
         knob = -11756801;
      }

      guiGraphics.fill(knobX, knobY, knobX + knobW, knobY + knobH, knob);
      guiGraphics.renderOutline(knobX, knobY, knobW, knobH, active ? 0xCC9FD5FF : 0x40808080);
      if (message != null) {
         int color = active ? -1381654 : -9667957;
         Font font = Minecraft.getInstance().font;
         guiGraphics.drawCenteredString(font, message, x + w / 2, y + 4, color);
      }
   }

   private static String inlineEditDisplayText(String value, String suffix) {
      String v = value != null ? value : "";
      String s = suffix != null ? suffix : "";
      boolean showCaret = (System.currentTimeMillis() / 450L) % 2L == 0L;
      return showCaret ? v + "_" + s : v + s;
   }

   private static void renderGlassySliderInlineEdit(
      GuiGraphics guiGraphics,
      int x,
      int y,
      int w,
      int h,
      String value,
      String suffix,
      int caret,
      boolean selectionAll,
      boolean active,
      double sliderValue,
      double defaultValue01
   ) {
      Font font = Minecraft.getInstance().font;
      String raw = value != null ? value : "";
      String s = suffix != null ? suffix : "";
      renderGlassySlider(guiGraphics, 0, 0, x, y, w, h, sliderValue, defaultValue01, null, false, false);
      int bw = Mth.clamp(font.width(raw + s) + 12, 38, Math.max(38, w - 32));
      int bh = Math.max(14, Math.min(16, h - 8));
      int bx = x + Math.max(0, (w - bw) / 2);
      int by = y + 2;
      guiGraphics.fill(bx, by, bx + bw, by + bh, active ? 0xB0101010 : 0x70101010);
      guiGraphics.renderOutline(bx, by, bw, bh, active ? 0xCC69B0FF : 0x60708090);
      int textX = bx + Math.max(3, (bw - font.width(raw + s)) / 2);
      int textY = by + Math.max(0, (bh - font.lineHeight) / 2);
      if (selectionAll && !raw.isEmpty()) {
         int sw = Math.min(bw - 10, font.width(raw));
         guiGraphics.fill(textX - 1, textY - 1, textX + sw + 1, textY + font.lineHeight, 0x904C8FD8);
      }
      guiGraphics.drawString(font, Component.literal(raw + s), textX, textY, active ? 0xFFFFFFFF : 0xFFB8C4D0, false);
      boolean showCaret = (System.currentTimeMillis() / 450L) % 2L == 0L;
      if (showCaret && !selectionAll) {
         int clampedCaret = Mth.clamp(caret, 0, raw.length());
         int caretX = textX + font.width(raw.substring(0, clampedCaret));
         if (clampedCaret < raw.length()) {
            guiGraphics.fill(caretX, textY - 1, caretX + 1, textY + font.lineHeight, 0xFFFFFFFF);
         } else {
            guiGraphics.fill(caretX, textY + font.lineHeight, caretX + Math.max(4, font.width("_")), textY + font.lineHeight + 1, 0xFFFFFFFF);
         }
      }
   }

   private static int inlineEditMoveCaret(String value, int caret, int key) {
      int len = value != null ? value.length() : 0;
      if (key == GLFW.GLFW_KEY_HOME) {
         return 0;
      }
      if (key == GLFW.GLFW_KEY_END) {
         return len;
      }
      if (key == GLFW.GLFW_KEY_LEFT) {
         return Math.max(0, caret - 1);
      }
      if (key == GLFW.GLFW_KEY_RIGHT) {
         return Math.min(len, caret + 1);
      }
      return Mth.clamp(caret, 0, len);
   }

   private static String inlineNumberKeyText(int key, boolean allowDecimal, boolean allowMinus) {
      if (key >= GLFW.GLFW_KEY_0 && key <= GLFW.GLFW_KEY_9) {
         return Integer.toString(key - GLFW.GLFW_KEY_0);
      }
      if (key >= GLFW.GLFW_KEY_KP_0 && key <= GLFW.GLFW_KEY_KP_9) {
         return Integer.toString(key - GLFW.GLFW_KEY_KP_0);
      }
      if (allowDecimal && (key == GLFW.GLFW_KEY_PERIOD || key == GLFW.GLFW_KEY_KP_DECIMAL)) {
         return ".";
      }
      if (allowMinus && (key == GLFW.GLFW_KEY_MINUS || key == GLFW.GLFW_KEY_KP_SUBTRACT)) {
         return "-";
      }
      return null;
   }

   private static boolean sliderInlineHotspot(AbstractWidget widget, double mouseX, double mouseY) {
      return widget != null
         && mouseX >= widget.getX()
         && mouseX <= widget.getX() + widget.getWidth()
         && mouseY >= widget.getY()
         && mouseY <= widget.getY() + Math.max(10, widget.getHeight() - 10);
   }

   @Environment(EnvType.CLIENT)
   private static final class ComposerContextAction {
      final String label;
      final boolean destructive;
      final boolean enabled;
      final Runnable action;

      ComposerContextAction(String label, boolean destructive, boolean enabled, Runnable action) {
         this.label = label;
         this.destructive = destructive;
         this.enabled = enabled;
         this.action = action;
      }
   }

   @Environment(EnvType.CLIENT)
   private record ContentCard(int top, int bottom, String title) {
   }

   @Environment(EnvType.CLIENT)
   private static final class DefaultPercentSlider extends AbstractSliderButton {
      private final IntSupplier getter;
      private final IntSupplier defaultValue;
      private final IntConsumer setter;
      private final IntFunction<Component> label;
      private double animValue;
      private final double defaultValue01;
      private boolean inlineEditing;
      private String inlineText = "";
      private int inlineCaret;
      private boolean inlineSelectionAll;

      private DefaultPercentSlider(
         int x, int y, int width, int height, IntSupplier getter, IntSupplier defaultValue, IntConsumer setter, IntFunction<Component> label
      ) {
         super(x, y, width, height, Component.empty(), 0.0);
         this.getter = getter;
         this.defaultValue = defaultValue;
         this.setter = setter;
         this.label = label;
         int shown = this.shownPercent();
         this.value = Mth.clamp(shown / 100.0, 0.0, 1.0);
         this.animValue = this.value;
         this.defaultValue01 = this.shownDefaultPercent() / 100.0;
         this.updateMessage();
      }

      private int shownDefaultPercent() {
         return this.defaultValue != null ? WwSettingsScreen.clampPercent(this.defaultValue.getAsInt()) : 50;
      }

      private int shownPercent() {
         int v = this.getter != null ? this.getter.getAsInt() : -1;
         return v < 0 ? this.shownDefaultPercent() : WwSettingsScreen.clampPercent(v);
      }

      private void resetToDefault() {
         if (this.setter != null) {
            this.setter.accept(-1);
         }

         this.value = this.defaultValue01;
         this.animValue = this.value;
         this.updateMessage();
      }

      protected void updateMessage() {
         int shown = this.shownPercent();
         this.value = Mth.clamp(shown / 100.0, 0.0, 1.0);
         this.setMessage((Component)(this.label != null ? this.label.apply(shown) : Component.literal("Opacity")));
      }

      protected void applyValue() {
         int v = (int)Math.round(this.value * 100.0);
         v = WwSettingsScreen.clampPercent(v);
         if (this.setter != null) {
            this.setter.accept(v);
         }

         this.updateMessage();
      }

      public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dragX, double dragY) {
         if (event != null && this.active && this.visible && event.button() == 0 && WwSettingsScreen.isShiftDown()) {
            this.resetToDefault();
            return true;
         } else {
            return super.mouseDragged(event, dragX, dragY);
         }
      }

      public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
         if (this.inlineEditing) {
            this.animValue = this.value;
            WwSettingsScreen.renderGlassySliderInlineEdit(
               guiGraphics,
               this.getX(),
               this.getY(),
               this.getWidth(),
               this.getHeight(),
               this.inlineText,
               "%",
               this.inlineCaret,
               this.inlineSelectionAll,
               this.active,
               this.value,
               this.defaultValue01
            );
         } else {
            double speed = this.isHovered ? 0.55 : 0.3;
            this.animValue = Mth.lerp(speed, this.animValue, this.value);
            WwSettingsScreen.renderGlassySlider(
               guiGraphics,
               mouseX,
               mouseY,
               this.getX(),
               this.getY(),
               this.getWidth(),
               this.getHeight(),
               this.animValue,
               this.defaultValue01,
               this.getMessage(),
               this.active,
               this.isHovered
            );
         }
      }

      public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
         if (event != null && this.inlineEditing && event.button() == 0 && !this.isMouseOver(event.x(), event.y())) {
            return this.commitInlineEdit();
         }
         if (event != null && this.active && this.visible && event.button() == 0 && WwSettingsScreen.sliderInlineHotspot(this, event.x(), event.y()) && !WwSettingsScreen.isShiftDown()) {
            if (doubleClick) {
               this.beginInlineEdit(Integer.toString(this.shownPercent()));
            }
            return true;
         }
         if (false && event != null && this.active && this.visible && event.button() == 1 && this.isMouseOver(event.x(), event.y())) {
            Minecraft mc = Minecraft.getInstance();
            if (mc == null) {
               return true;
            } else {
               Screen parent = mc.screen;
               int initialPct = this.shownPercent();
               int defaultPct = this.shownDefaultPercent();
               mc.setScreen(
                  new NumericInputScreen(
                     parent,
                     Component.literal("Set Value"),
                     Component.literal("Percent"),
                     Integer.toString(initialPct),
                     Integer.toString(defaultPct),
                     true,
                     NumericInputScreen.intFilter(),
                     s -> {
                        if (s != null && !s.isBlank()) {
                           try {
                              int v = Integer.parseInt(s);
                              return v >= 0 && v <= 100 ? null : "Value outside allowed range (0-100).";
                           } catch (NumberFormatException var2) {
                              return "Invalid number.";
                           }
                        } else {
                           return null;
                        }
                     },
                     s -> {
                        if (s != null && !s.isBlank()) {
                           try {
                              int v = Integer.parseInt(s);
                              v = WwSettingsScreen.clampPercent(v);
                              if (this.setter != null) {
                                 this.setter.accept(v);
                              }

                              this.value = v / 100.0;
                              this.animValue = this.value;
                              this.updateMessage();
                              return null;
                           } catch (NumberFormatException var3x) {
                              return "Invalid number.";
                           }
                        } else {
                           this.resetToDefault();
                           return null;
                        }
                     }
                  )
               );
               return true;
            }
         } else if (event != null
            && this.active
            && this.visible
            && event.button() == 0
            && this.isMouseOver(event.x(), event.y())
            && WwSettingsScreen.isShiftDown()) {
            this.resetToDefault();
            return true;
         } else {
            return super.mouseClicked(event, doubleClick);
         }
      }

      private void beginInlineEdit(String text) {
         this.inlineEditing = true;
         this.inlineText = text != null ? text : "";
         this.inlineCaret = this.inlineText.length();
         this.inlineSelectionAll = true;
         Minecraft mc = Minecraft.getInstance();
         if (mc != null && mc.screen != null) {
            mc.screen.setFocused(this);
         }
         this.setFocused(true);
      }

      private boolean commitInlineEdit() {
         try {
            String s = this.inlineText != null ? this.inlineText.trim() : "";
            if (s.isBlank()) {
               this.resetToDefault();
            } else {
               int v = WwSettingsScreen.clampPercent(Integer.parseInt(s));
               if (this.setter != null) this.setter.accept(v);
               this.value = v / 100.0;
               this.animValue = this.value;
               this.updateMessage();
            }
         } catch (NumberFormatException ignored) {
         }
         this.inlineEditing = false;
         this.inlineSelectionAll = false;
         this.setFocused(false);
         return true;
      }

      public void setFocused(boolean focused) {
         if (!focused && this.inlineEditing) {
            this.commitInlineEdit();
         } else {
            super.setFocused(focused);
         }
      }

      public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
         if (this.inlineEditing && event != null) {
            int key = event.key();
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) return this.commitInlineEdit();
            if (key == GLFW.GLFW_KEY_ESCAPE) {
               this.inlineEditing = false;
               this.inlineSelectionAll = false;
               this.setFocused(false);
               return true;
            }
            if (WwSettingsScreen.isCtrlDown() && key == GLFW.GLFW_KEY_A) {
               this.inlineCaret = this.inlineText.length();
               this.inlineSelectionAll = true;
               return true;
            }
            if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_HOME || key == GLFW.GLFW_KEY_END) {
               this.inlineSelectionAll = false;
               this.inlineCaret = WwSettingsScreen.inlineEditMoveCaret(this.inlineText, this.inlineCaret, key);
               return true;
            }
            if (key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_DOWN) {
               try {
                  int current = this.inlineText.isBlank() ? this.shownPercent() : Integer.parseInt(this.inlineText.trim());
                  current = WwSettingsScreen.clampPercent(current + (key == GLFW.GLFW_KEY_UP ? 1 : -1));
                  this.inlineText = Integer.toString(current);
                  this.inlineCaret = this.inlineText.length();
                  this.inlineSelectionAll = true;
               } catch (NumberFormatException ignored) {
               }
               return true;
            }
            if (key == GLFW.GLFW_KEY_BACKSPACE) {
               if (this.inlineSelectionAll) {
                  this.inlineText = "";
                  this.inlineCaret = 0;
                  this.inlineSelectionAll = false;
               } else if (this.inlineCaret > 0 && !this.inlineText.isEmpty()) {
                  this.inlineText = this.inlineText.substring(0, this.inlineCaret - 1) + this.inlineText.substring(this.inlineCaret);
                  this.inlineCaret--;
               }
               return true;
            }
            if (key == GLFW.GLFW_KEY_DELETE) {
               if (this.inlineSelectionAll) {
                  this.inlineText = "";
                  this.inlineCaret = 0;
                  this.inlineSelectionAll = false;
               } else if (this.inlineCaret < this.inlineText.length()) {
                  this.inlineText = this.inlineText.substring(0, this.inlineCaret) + this.inlineText.substring(this.inlineCaret + 1);
               }
               return true;
            }
            String s = WwSettingsScreen.inlineNumberKeyText(key, false, false);
            if (s != null) {
               if (this.inlineSelectionAll) {
                  this.inlineText = "";
                  this.inlineCaret = 0;
                  this.inlineSelectionAll = false;
               }
               this.inlineText = this.inlineText.substring(0, this.inlineCaret) + s + this.inlineText.substring(this.inlineCaret);
               this.inlineCaret += s.length();
               return true;
            }
            return true;
         }
         return super.keyPressed(event);
      }
   }

   @Environment(EnvType.CLIENT)
   private static final class DefaultRangedFloatSlider extends AbstractSliderButton {
      private final Supplier<Float> getter;
      private final Consumer<Float> setter;
      private final float min;
      private final float max;
      private final float step;
      private final Function<Float, Component> label;
      private final float defaultValue;
      private final double defaultValue01;
      private double animValue;
      private boolean inlineEditing;
      private String inlineText = "";
      private int inlineCaret;
      private boolean inlineSelectionAll;

      private DefaultRangedFloatSlider(
         int x,
         int y,
         int width,
         int height,
         Supplier<Float> getter,
         Consumer<Float> setter,
         float min,
         float max,
         float step,
         Function<Float, Component> label,
         float defaultValue
      ) {
         super(x, y, width, height, Component.empty(), 0.0);
         this.getter = getter;
         this.setter = setter;
         this.min = min;
         this.max = max;
         this.step = step;
         this.label = label;
         this.defaultValue = clamp(defaultValue, min, max);
         this.defaultValue01 = (this.defaultValue - min) / Math.max(1.0E-4F, max - min);
         float shown = this.shownValue();
         this.value = (shown - min) / Math.max(1.0E-4F, max - min);
         this.animValue = this.value;
         this.updateMessage();
      }

      private float shownValue() {
         Float got = this.getter != null ? this.getter.get() : null;
         return got != null && Float.isFinite(got) ? clamp(got, this.min, this.max) : this.defaultValue;
      }

      private void resetToDefault() {
         if (this.setter != null) {
            this.setter.accept(null);
         }

         this.value = this.defaultValue01;
         this.animValue = this.value;
         this.updateMessage();
      }

      protected void updateMessage() {
         float shown = this.shownValue();
         this.value = (shown - this.min) / Math.max(1.0E-4F, this.max - this.min);
         this.setMessage((Component)(this.label != null ? this.label.apply(shown) : Component.literal(String.format(Locale.ROOT, "%.1f", shown))));
      }

      protected void applyValue() {
         float raw = (float)(this.min + (this.max - this.min) * this.value);
         float stepped = this.step <= 0.0F ? raw : Math.round(raw / this.step) * this.step;
         float clamped = clamp(stepped, this.min, this.max);
         this.value = (clamped - this.min) / Math.max(1.0E-4F, this.max - this.min);
         if (this.setter != null) {
            this.setter.accept(clamped);
         }

         this.updateMessage();
      }

      public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
         if (this.inlineEditing) {
            this.animValue = this.value;
            WwSettingsScreen.renderGlassySliderInlineEdit(
               guiGraphics,
               this.getX(),
               this.getY(),
               this.getWidth(),
               this.getHeight(),
               this.inlineText,
               "",
               this.inlineCaret,
               this.inlineSelectionAll,
               this.active,
               this.value,
               this.defaultValue01
            );
         } else {
            double speed = this.isHovered ? 0.55 : 0.3;
            this.animValue = Mth.lerp(speed, this.animValue, this.value);
            WwSettingsScreen.renderGlassySlider(
               guiGraphics,
               mouseX,
               mouseY,
               this.getX(),
               this.getY(),
               this.getWidth(),
               this.getHeight(),
               this.animValue,
               this.defaultValue01,
               this.getMessage(),
               this.active,
               this.isHovered
            );
         }
      }

      public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
         if (event != null && this.inlineEditing && event.button() == 0 && !this.isMouseOver(event.x(), event.y())) {
            return this.commitInlineEdit();
         }
         if (event != null && this.active && this.visible && event.button() == 0 && WwSettingsScreen.sliderInlineHotspot(this, event.x(), event.y()) && !WwSettingsScreen.isShiftDown()) {
            if (doubleClick) {
               this.beginInlineEdit(String.format(Locale.ROOT, "%.2f", this.shownValue()));
            }
            return true;
         }
         if (false && event != null && this.active && this.visible && event.button() == 1 && this.isMouseOver(event.x(), event.y())) {
            Minecraft mc = Minecraft.getInstance();
            if (mc == null) {
               return true;
            } else {
               Screen parent = mc.screen;
               float shown = this.shownValue();
               mc.setScreen(
                  new NumericInputScreen(
                     parent,
                     Component.literal("Set Value"),
                     Component.literal("Value"),
                     String.format(Locale.ROOT, "%.3f", shown),
                     String.format(Locale.ROOT, "%.3f", this.defaultValue),
                     true,
                     NumericInputScreen.floatFilter(),
                     s -> {
                        if (s != null && !s.isBlank()) {
                           try {
                              float v = Float.parseFloat(s);
                              if (!Float.isFinite(v)) {
                                 return "Invalid number.";
                              } else {
                                 return !(v < this.min) && !(v > this.max) ? null : "Value outside allowed range.";
                              }
                           } catch (NumberFormatException var3x) {
                              return "Invalid number.";
                           }
                        } else {
                           return null;
                        }
                     },
                     s -> {
                        if (s != null && !s.isBlank()) {
                           try {
                              float v = Float.parseFloat(s);
                              if (!Float.isFinite(v)) {
                                 return "Invalid number.";
                              } else {
                                 float stepped = this.step <= 0.0F ? v : Math.round(v / this.step) * this.step;
                                 float next = clamp(stepped, this.min, this.max);
                                 if (this.setter != null) {
                                    this.setter.accept(next);
                                 }

                                 this.updateMessage();
                                 this.animValue = this.value;
                                 return null;
                              }
                           } catch (NumberFormatException var5x) {
                              return "Invalid number.";
                           }
                        } else {
                           this.resetToDefault();
                           return null;
                        }
                     }
                  )
               );
               return true;
            }
         } else if (event != null
            && this.active
            && this.visible
            && event.button() == 0
            && this.isMouseOver(event.x(), event.y())
            && WwSettingsScreen.isShiftDown()) {
            this.resetToDefault();
            return true;
         } else {
            return super.mouseClicked(event, doubleClick);
         }
      }

      public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dragX, double dragY) {
         if (event != null && this.active && this.visible && event.button() == 0 && WwSettingsScreen.isShiftDown()) {
            this.resetToDefault();
            return true;
         } else {
            return super.mouseDragged(event, dragX, dragY);
         }
      }

      private static float clamp(float v, float min, float max) {
         return Math.max(min, Math.min(max, v));
      }

      private void beginInlineEdit(String text) {
         this.inlineEditing = true;
         this.inlineText = text != null ? text : "";
         this.inlineCaret = this.inlineText.length();
         this.inlineSelectionAll = true;
         Minecraft mc = Minecraft.getInstance();
         if (mc != null && mc.screen != null) {
            mc.screen.setFocused(this);
         }
         this.setFocused(true);
      }

      private boolean commitInlineEdit() {
         try {
            String s = this.inlineText != null ? this.inlineText.trim() : "";
            if (s.isBlank()) {
               this.resetToDefault();
            } else {
               float v = Float.parseFloat(s);
               if (Float.isFinite(v)) {
                  float stepped = this.step <= 0.0F ? v : Math.round(v / this.step) * this.step;
                  float next = clamp(stepped, this.min, this.max);
                  if (this.setter != null) this.setter.accept(next);
                  this.updateMessage();
                  this.animValue = this.value;
               }
            }
         } catch (NumberFormatException ignored) {
         }
         this.inlineEditing = false;
         this.inlineSelectionAll = false;
         this.setFocused(false);
         return true;
      }

      public void setFocused(boolean focused) {
         if (!focused && this.inlineEditing) {
            this.commitInlineEdit();
         } else {
            super.setFocused(focused);
         }
      }

      public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
         if (this.inlineEditing && event != null) {
            int key = event.key();
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) return this.commitInlineEdit();
            if (key == GLFW.GLFW_KEY_ESCAPE) {
               this.inlineEditing = false;
               this.inlineSelectionAll = false;
               this.setFocused(false);
               return true;
            }
            if (WwSettingsScreen.isCtrlDown() && key == GLFW.GLFW_KEY_A) {
               this.inlineCaret = this.inlineText.length();
               this.inlineSelectionAll = true;
               return true;
            }
            if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_HOME || key == GLFW.GLFW_KEY_END) {
               this.inlineSelectionAll = false;
               this.inlineCaret = WwSettingsScreen.inlineEditMoveCaret(this.inlineText, this.inlineCaret, key);
               return true;
            }
            if (key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_DOWN) {
               try {
                  float current = this.inlineText.isBlank() ? this.shownValue() : Float.parseFloat(this.inlineText.trim());
                  float delta = this.step > 0.0F ? this.step : 0.05F;
                  current = clamp(current + (key == GLFW.GLFW_KEY_UP ? delta : -delta), this.min, this.max);
                  this.inlineText = String.format(Locale.ROOT, "%.2f", current);
                  this.inlineCaret = this.inlineText.length();
                  this.inlineSelectionAll = true;
               } catch (NumberFormatException ignored) {
               }
               return true;
            }
            if (key == GLFW.GLFW_KEY_BACKSPACE) {
               if (this.inlineSelectionAll) {
                  this.inlineText = "";
                  this.inlineCaret = 0;
                  this.inlineSelectionAll = false;
               } else if (this.inlineCaret > 0 && !this.inlineText.isEmpty()) {
                  this.inlineText = this.inlineText.substring(0, this.inlineCaret - 1) + this.inlineText.substring(this.inlineCaret);
                  this.inlineCaret--;
               }
               return true;
            }
            if (key == GLFW.GLFW_KEY_DELETE) {
               if (this.inlineSelectionAll) {
                  this.inlineText = "";
                  this.inlineCaret = 0;
                  this.inlineSelectionAll = false;
               } else if (this.inlineCaret < this.inlineText.length()) {
                  this.inlineText = this.inlineText.substring(0, this.inlineCaret) + this.inlineText.substring(this.inlineCaret + 1);
               }
               return true;
            }
            String s = WwSettingsScreen.inlineNumberKeyText(key, true, this.min < 0.0F);
            if (s != null) {
               if (this.inlineSelectionAll) {
                  this.inlineText = "";
                  this.inlineCaret = 0;
                  this.inlineSelectionAll = false;
               }
               this.inlineText = this.inlineText.substring(0, this.inlineCaret) + s + this.inlineText.substring(this.inlineCaret);
               this.inlineCaret += s.length();
               return true;
            }
            return true;
         }
         return super.keyPressed(event);
      }
   }

   @Environment(EnvType.CLIENT)
   private static enum DefaultsKind {
      SINGLE,
      CLUMP,
      GROUP;
   }

   @Environment(EnvType.CLIENT)
   private record FileDialogPick(WwSettingsScreen.FileDialogPickKind kind, Path path) {
      private static WwSettingsScreen.FileDialogPick picked(Path path) {
         return new WwSettingsScreen.FileDialogPick(WwSettingsScreen.FileDialogPickKind.PICKED, path);
      }

      private static WwSettingsScreen.FileDialogPick canceled() {
         return new WwSettingsScreen.FileDialogPick(WwSettingsScreen.FileDialogPickKind.CANCELED, null);
      }

      private static WwSettingsScreen.FileDialogPick failed() {
         return new WwSettingsScreen.FileDialogPick(WwSettingsScreen.FileDialogPickKind.FAILED, null);
      }

      private boolean isPicked() {
         return this.kind == WwSettingsScreen.FileDialogPickKind.PICKED && this.path != null;
      }

      private boolean isCanceled() {
         return this.kind == WwSettingsScreen.FileDialogPickKind.CANCELED;
      }
   }

   @Environment(EnvType.CLIENT)
   private static enum FileDialogPickKind {
      PICKED,
      CANCELED,
      FAILED;
   }

   @Environment(EnvType.CLIENT)
   private record Header(int y, String text, WwSettingsScreen.Page targetPage, int color) {
   }

   @Environment(EnvType.CLIENT)
   private static final class ComposerResetButton extends AbstractWidget {
      private final Runnable onPress;
      private final boolean orange;
      private final Identifier icon;
      private final int iconTextureSize;
      private boolean pressedVisual;

      private ComposerResetButton(int x, int y, int width, int height, Component message, Runnable onPress) {
         this(x, y, width, height, message, onPress, false);
      }

      private ComposerResetButton(int x, int y, int width, int height, Component message, Runnable onPress, boolean orange) {
         this(x, y, width, height, message, onPress, orange, RESET_PAGE_ICON, 10);
      }

      private ComposerResetButton(int x, int y, int width, int height, Component message, Runnable onPress, boolean orange, Identifier icon) {
         this(x, y, width, height, message, onPress, orange, icon, 16);
      }

      private ComposerResetButton(int x, int y, int width, int height, Component message, Runnable onPress, boolean orange, Identifier icon, int iconTextureSize) {
         super(x, y, width, height, message != null ? message : Component.empty());
         this.onPress = onPress;
         this.orange = orange;
         this.icon = icon != null ? icon : RESET_PAGE_ICON;
         this.iconTextureSize = Math.max(1, iconTextureSize);
      }

      public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
         if (event != null && this.active && this.visible && event.button() == 0 && this.isMouseOver(event.x(), event.y())) {
            this.pressedVisual = true;
            if (this.onPress != null) {
               this.onPress.run();
            }
            return true;
         }
         return super.mouseClicked(event, doubleClick);
      }

      public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
         if (event != null && event.button() == 0) {
            this.pressedVisual = false;
         }
         return super.mouseReleased(event);
      }

      protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
         int x = this.getX();
         int y = this.getY();
         int w = this.getWidth();
         int h = this.getHeight();
         int bg;
         int border;
         int textColor;
         if (this.orange) {
            bg = !this.active ? GlassyTheme.CONTROL_BG_DISABLED : this.pressedVisual && this.isHovered ? 0x80543A18 : this.isHovered ? 0x70462F14 : 0x603A2812;
            border = this.isHovered && this.active ? 0x80FFB84D : 0x50D89A35;
            textColor = this.active ? 0xFFFFE2B8 : GlassyTheme.TEXT_SUBTLE;
         } else {
            bg = !this.active ? GlassyTheme.CONTROL_BG_DISABLED : this.pressedVisual && this.isHovered ? 0x804A2424 : this.isHovered ? 0x70402020 : 0x60382020;
            border = this.isHovered && this.active ? 0x80FF6B6B : 0x40FF6B6B;
            textColor = this.active ? 0xFFFFD8D8 : GlassyTheme.TEXT_SUBTLE;
         }
         g.fill(x, y, x + w, y + h, bg);
         g.renderOutline(x, y, w, h, border);
         g.hLine(x + 1, x + w - 2, y + 1, 0x16FFFFFF);
         int iconSize = Math.min(this.iconTextureSize, Math.max(10, h - 6));
         Font font = Minecraft.getInstance().font;
         String label = this.getMessage() != null ? this.getMessage().getString() : "";
         String ellipsis = "...";
         int maxLabelW = Math.max(0, w - 32 - iconSize - 8);
         if (font.width(label) > maxLabelW && maxLabelW > font.width(ellipsis)) {
            label = font.plainSubstrByWidth(label, maxLabelW - font.width(ellipsis)) + ellipsis;
         }
         int labelW = font.width(label);
         int groupW = iconSize + 8 + labelW;
         int iconX = x + Math.max(8, (w - groupW) / 2);
         int iconY = y + Math.max(0, (h - iconSize) / 2);
         g.pose().pushMatrix();
         g.pose().translate(iconX, iconY);
         g.pose().scale(iconSize / (float)this.iconTextureSize, iconSize / (float)this.iconTextureSize);
         g.blit(RenderPipelines.GUI_TEXTURED, this.icon, 0, 0, 0.0F, 0.0F, this.iconTextureSize, this.iconTextureSize, this.iconTextureSize, this.iconTextureSize, textColor);
         g.pose().popMatrix();
         int textX = iconX + iconSize + 8;
         g.drawString(font, Component.literal(label), textX, y + Math.max(0, (h - font.lineHeight) / 2) + 1, textColor, false);
      }

      protected void updateWidgetNarration(NarrationElementOutput out) {
      }
   }

   @Environment(EnvType.CLIENT)
   private static final class ComposerSquareToggle extends AbstractWidget {
      private final BooleanSupplier getter;
      private final Consumer<Boolean> setter;

      private ComposerSquareToggle(int x, int y, int width, int height, BooleanSupplier getter, Consumer<Boolean> setter) {
         super(x, y, width, height, Component.empty());
         this.getter = getter;
         this.setter = setter;
      }

      private boolean value() {
         return this.getter != null && this.getter.getAsBoolean();
      }

      public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
         if (event != null && this.active && this.visible && event.button() == 0 && this.isMouseOver(event.x(), event.y())) {
            if (this.setter != null) {
               this.setter.accept(!this.value());
            }
            return true;
         }
         return super.mouseClicked(event, doubleClick);
      }

      protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
         boolean on = this.value();
         int x = this.getX();
         int y = this.getY();
         int size = Math.min(this.getWidth(), this.getHeight());
         int boxX = x + Math.max(0, (this.getWidth() - size) / 2);
         int boxY = y + Math.max(0, (this.getHeight() - size) / 2);
         int bg = -15000805;
         int border = on ? -11756801 : -8947849;
         if (!on && this.isHovered && this.active) {
            border = -6250336;
         }
         g.fill(boxX, boxY, boxX + size, boxY + size, bg);
         g.renderOutline(boxX, boxY, size, size, border);
         if (on) {
            g.fill(boxX + 2, boxY + 2, boxX + size - 2, boxY + size - 2, -11756801);
         }
      }

      protected void updateWidgetNarration(NarrationElementOutput out) {
      }
   }

   @Environment(EnvType.CLIENT)
   private static final class OffsetEditBox extends EditBox {
      private final int textYOffset;
      private boolean glassyChrome;
      private boolean compactChrome;

      private OffsetEditBox(Font font, int x, int y, int width, int height, Component message, int textYOffset) {
         super(font, x, y, width, height, message);
         this.textYOffset = textYOffset;
      }

      private WwSettingsScreen.OffsetEditBox withGlassyChrome() {
         this.glassyChrome = true;
         return this;
      }

      private WwSettingsScreen.OffsetEditBox withCompactChrome() {
         this.compactChrome = true;
         return this;
      }

      public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float delta) {
         if (guiGraphics != null && this.glassyChrome) {
            int x = this.compactChrome ? this.getX() : this.getX() - 4;
            int y = this.compactChrome ? this.getY() : this.getY() - 2;
            int w = this.compactChrome ? this.getWidth() : this.getWidth() + 8;
            int h = this.compactChrome ? this.getHeight() : this.getHeight() + 4;
            guiGraphics.fill(x, y, x + w, y + h, this.isFocused() ? 0x70101010 : 0x58101010);
            guiGraphics.renderOutline(x, y, w, h, this.isFocused() ? -11756801 : 822083583);
         }
         int yOffset = this.compactChrome ? Math.max(0, (this.getHeight() - Minecraft.getInstance().font.lineHeight) / 2) + 1 : this.textYOffset;
         int xOffset = this.compactChrome ? 4 : 0;
         if (guiGraphics != null && (xOffset != 0 || yOffset != 0)) {
            guiGraphics.pose().pushMatrix();
            guiGraphics.pose().translate(xOffset, yOffset);
            super.renderWidget(guiGraphics, mouseX, mouseY, delta);
            guiGraphics.pose().popMatrix();
         } else {
            super.renderWidget(guiGraphics, mouseX, mouseY, delta);
         }
      }
   }

   @Environment(EnvType.CLIENT)
   private static enum Page {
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
      IMPORT("Import / Export"),
      WORLD_MAP("World Map");

      final String label;

      private Page(String label) {
         this.label = label;
      }
   }

   @Environment(EnvType.CLIENT)
   private static final class PercentSlider extends AbstractSliderButton {
      private final IntConsumer setter;
      private final IntFunction<Component> label;
      private double animValue;
      private final double defaultValue01;
      private boolean inlineEditing;
      private String inlineText = "";
      private int inlineCaret;
      private boolean inlineSelectionAll;

      private PercentSlider(int x, int y, int width, int height, IntSupplier getter, IntConsumer setter, IntFunction<Component> label, int defaultPercent) {
         super(x, y, width, height, label.apply(WwSettingsScreen.clampPercent(getter.getAsInt())), WwSettingsScreen.clampPercent(getter.getAsInt()) / 100.0);
         this.setter = setter;
         this.label = label;
         this.animValue = this.value;
         this.defaultValue01 = WwSettingsScreen.clampPercent(defaultPercent) / 100.0;
      }

      protected void updateMessage() {
         int pct = (int)Math.round(this.value * 100.0);
         this.setMessage(this.label.apply(WwSettingsScreen.clampPercent(pct)));
      }

      protected void applyValue() {
         int pct = (int)Math.round(this.value * 100.0);
         this.setter.accept(WwSettingsScreen.clampPercent(pct));
      }

      private void setPercentDirect(int percent) {
         this.value = WwSettingsScreen.clampPercent(percent) / 100.0;
         this.applyValue();
      }

      public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
         if (!this.inlineEditing) {
            this.updateMessage();
         }
         if (this.inlineEditing) {
            this.animValue = this.value;
            WwSettingsScreen.renderGlassySliderInlineEdit(
               guiGraphics,
               this.getX(),
               this.getY(),
               this.getWidth(),
               this.getHeight(),
               this.inlineText,
               "%",
               this.inlineCaret,
               this.inlineSelectionAll,
               this.active,
               this.value,
               this.defaultValue01
            );
         } else {
            double speed = this.isHovered ? 0.55 : 0.3;
            this.animValue = Mth.lerp(speed, this.animValue, this.value);
            WwSettingsScreen.renderGlassySlider(
               guiGraphics,
               mouseX,
               mouseY,
               this.getX(),
               this.getY(),
               this.getWidth(),
               this.getHeight(),
               this.animValue,
               this.defaultValue01,
               this.getMessage(),
               this.active,
               this.isHovered
            );
         }
      }

      public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
         if (event != null && this.inlineEditing && event.button() == 0 && !this.isMouseOver(event.x(), event.y())) {
            return this.commitInlineEdit();
         }
         if (event != null && this.active && this.visible && event.button() == 0 && WwSettingsScreen.sliderInlineHotspot(this, event.x(), event.y()) && !WwSettingsScreen.isShiftDown()) {
            if (doubleClick) {
               this.beginInlineEdit(Integer.toString(WwSettingsScreen.clampPercent((int)Math.round(this.value * 100.0))));
            }
            return true;
         }
         if (false && event != null && this.active && this.visible && event.button() == 1 && this.isMouseOver(event.x(), event.y())) {
            Minecraft mc = Minecraft.getInstance();
            if (mc == null) {
               return true;
            } else {
               Screen parent = mc.screen;
               int initialPct = WwSettingsScreen.clampPercent((int)Math.round(this.value * 100.0));
               int defaultPct = Double.isFinite(this.defaultValue01) ? WwSettingsScreen.clampPercent((int)Math.round(this.defaultValue01 * 100.0)) : initialPct;
               mc.setScreen(
                  new NumericInputScreen(
                     parent,
                     Component.literal("Set Value"),
                     Component.literal("Percent"),
                     Integer.toString(initialPct),
                     Integer.toString(defaultPct),
                     false,
                     NumericInputScreen.intFilter(),
                     s -> {
                        try {
                           int v = Integer.parseInt(s);
                           return v >= 0 && v <= 100 ? null : "Value outside allowed range (0-100).";
                        } catch (NumberFormatException var2) {
                           return "Invalid number.";
                        }
                     },
                     s -> {
                        try {
                           int v = Integer.parseInt(s);
                           v = WwSettingsScreen.clampPercent(v);
                           this.value = v / 100.0;
                           this.applyValue();
                           this.updateMessage();
                           return null;
                        } catch (NumberFormatException var3x) {
                           return "Invalid number.";
                        }
                     }
                  )
               );
               return true;
            }
         } else if (event != null
            && this.active
            && this.visible
            && event.button() == 0
            && this.isMouseOver(event.x(), event.y())
            && WwSettingsScreen.isShiftDown()) {
            this.value = this.defaultValue01;
            this.applyValue();
            this.updateMessage();
            return true;
         } else {
            return super.mouseClicked(event, doubleClick);
         }
      }

      private void beginInlineEdit(String text) {
         this.inlineEditing = true;
         this.inlineText = text != null ? text : "";
         this.inlineCaret = this.inlineText.length();
         this.inlineSelectionAll = true;
         Minecraft mc = Minecraft.getInstance();
         if (mc != null && mc.screen != null) {
            mc.screen.setFocused(this);
         }
         this.setFocused(true);
      }

      private boolean commitInlineEdit() {
         try {
            int v = WwSettingsScreen.clampPercent(Integer.parseInt(this.inlineText.trim()));
            this.setPercentDirect(v);
            this.updateMessage();
         } catch (NumberFormatException ignored) {
         }
         this.inlineEditing = false;
         this.inlineSelectionAll = false;
         this.setFocused(false);
         return true;
      }

      public void setFocused(boolean focused) {
         if (!focused && this.inlineEditing) {
            this.commitInlineEdit();
         } else {
            super.setFocused(focused);
         }
      }

      public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
         if (this.inlineEditing && event != null) {
            int key = event.key();
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
               return this.commitInlineEdit();
            }
            if (key == GLFW.GLFW_KEY_ESCAPE) {
               this.inlineEditing = false;
               this.inlineSelectionAll = false;
               this.setFocused(false);
               return true;
            }
            if (WwSettingsScreen.isCtrlDown() && key == GLFW.GLFW_KEY_A) {
               this.inlineCaret = this.inlineText.length();
               this.inlineSelectionAll = true;
               return true;
            }
            if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_HOME || key == GLFW.GLFW_KEY_END) {
               this.inlineSelectionAll = false;
               this.inlineCaret = WwSettingsScreen.inlineEditMoveCaret(this.inlineText, this.inlineCaret, key);
               return true;
            }
            if (key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_DOWN) {
               try {
                  int current = this.inlineText.isBlank() ? WwSettingsScreen.clampPercent((int)Math.round(this.value * 100.0)) : Integer.parseInt(this.inlineText.trim());
                  current = WwSettingsScreen.clampPercent(current + (key == GLFW.GLFW_KEY_UP ? 1 : -1));
                  this.inlineText = Integer.toString(current);
                  this.inlineCaret = this.inlineText.length();
                  this.inlineSelectionAll = true;
               } catch (NumberFormatException ignored) {
               }
               return true;
            }
            if (key == GLFW.GLFW_KEY_BACKSPACE) {
               if (this.inlineSelectionAll) {
                  this.inlineText = "";
                  this.inlineCaret = 0;
                  this.inlineSelectionAll = false;
               } else if (this.inlineCaret > 0 && !this.inlineText.isEmpty()) {
                  this.inlineText = this.inlineText.substring(0, this.inlineCaret - 1) + this.inlineText.substring(this.inlineCaret);
                  this.inlineCaret--;
               }
               return true;
            }
            if (key == GLFW.GLFW_KEY_DELETE) {
               if (this.inlineSelectionAll) {
                  this.inlineText = "";
                  this.inlineCaret = 0;
                  this.inlineSelectionAll = false;
               } else if (this.inlineCaret < this.inlineText.length()) {
                  this.inlineText = this.inlineText.substring(0, this.inlineCaret) + this.inlineText.substring(this.inlineCaret + 1);
               }
               return true;
            }
            String s = WwSettingsScreen.inlineNumberKeyText(key, false, false);
            if (s != null) {
               if (this.inlineSelectionAll) {
                  this.inlineText = "";
                  this.inlineCaret = 0;
                  this.inlineSelectionAll = false;
               }
               if (this.inlineCaret < this.inlineText.length()) {
                  this.inlineText = this.inlineText.substring(0, this.inlineCaret) + s + this.inlineText.substring(this.inlineCaret);
               } else {
                  this.inlineText += s;
               }
               this.inlineCaret += s.length();
               return true;
            }
            return true;
         }
         return super.keyPressed(event);
      }

      public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dragX, double dragY) {
         if (this.inlineEditing) {
            return true;
         }
         if (event != null && this.active && this.visible && event.button() == 0 && WwSettingsScreen.isShiftDown()) {
            this.value = this.defaultValue01;
            this.applyValue();
            this.updateMessage();
            return true;
         } else {
            return super.mouseDragged(event, dragX, dragY);
         }
      }

   }

   @Environment(EnvType.CLIENT)
   private static enum PillGroup {
      NONE,
      SIDEBAR,
      PRIMARY_TAB,
      SECONDARY_TAB;
   }

   @Environment(EnvType.CLIENT)
   private static final class PillIndicator {
      private static final double HALF_LIFE_MS = 55.0;
      float x0;
      float y0;
      float x1;
      float y1;
      float tx0;
      float ty0;
      float tx1;
      float ty1;
      boolean initialized;

      void setTarget(int nx0, int ny0, int nx1, int ny1) {
         this.tx0 = nx0;
         this.ty0 = ny0;
         this.tx1 = nx1;
         this.ty1 = ny1;
         if (!this.initialized || !WwAnimations.enabled()) {
            this.x0 = this.tx0;
            this.y0 = this.ty0;
            this.x1 = this.tx1;
            this.y1 = this.ty1;
            this.initialized = true;
         }
      }

      void tick(long dtMs) {
         if (this.initialized) {
            if (!WwAnimations.enabled()) {
               this.x0 = this.tx0;
               this.y0 = this.ty0;
               this.x1 = this.tx1;
               this.y1 = this.ty1;
               return;
            }
            float k = 1.0F - (float)Math.pow(0.5, Math.max(0L, dtMs) / 55.0);
            if (k < 0.0F) {
               k = 0.0F;
            }

            if (k > 1.0F) {
               k = 1.0F;
            }

            this.x0 = this.x0 + (this.tx0 - this.x0) * k;
            this.y0 = this.y0 + (this.ty0 - this.y0) * k;
            this.x1 = this.x1 + (this.tx1 - this.x1) * k;
            this.y1 = this.y1 + (this.ty1 - this.y1) * k;
         }
      }

      void snap() {
         if (this.initialized) {
            this.x0 = this.tx0;
            this.y0 = this.ty0;
            this.x1 = this.tx1;
            this.y1 = this.ty1;
         }
      }

      void reset() {
         this.initialized = false;
      }
   }

   @Environment(EnvType.CLIENT)
   private static final class RangedFloatSlider extends AbstractSliderButton {
      private final Supplier<Float> getter;
      private final Consumer<Float> setter;
      private final float min;
      private final float max;
      private final float step;
      private final Function<Float, Component> label;
      private final boolean allowTypedOutsideRange;
      private double animValue;
      private final double defaultValue01;
      private boolean defaultState;
      private final float defaultValue;
      private Runnable onPressStart;
      private Runnable onRelease;
      private boolean inlineEditing;
      private String inlineText = "";
      private int inlineCaret;
      private boolean inlineSelectionAll;

      public RangedFloatSlider withLifecycle(Runnable onPressStart, Runnable onRelease) {
         this.onPressStart = onPressStart;
         this.onRelease = onRelease;
         return this;
      }

      private RangedFloatSlider(
         int x,
         int y,
         int width,
         int height,
         Supplier<Float> getter,
         Consumer<Float> setter,
         float min,
         float max,
         float step,
         Function<Float, Component> label,
         float defaultValue
      ) {
         this(x, y, width, height, getter, setter, min, max, step, label, defaultValue, false);
      }

      private RangedFloatSlider(
         int x,
         int y,
         int width,
         int height,
         Supplier<Float> getter,
         Consumer<Float> setter,
         float min,
         float max,
         float step,
         Function<Float, Component> label,
         float defaultValue,
         boolean allowTypedOutsideRange
      ) {
         super(x, y, width, height, Component.empty(), 0.0);
         this.getter = getter;
         this.setter = setter;
         this.min = min;
         this.max = max;
         this.step = step;
         this.label = label;
         this.allowTypedOutsideRange = allowTypedOutsideRange;
         this.defaultValue = defaultValue;
         this.defaultValue01 = Float.isFinite(defaultValue) ? (clamp(defaultValue, min, max) - min) / Math.max(1.0E-4F, max - min) : Double.NaN;
         this.updateMessage();
         this.animValue = this.value;
      }

      protected void updateMessage() {
         float got = this.getter != null ? this.getter.get() : Float.NaN;
         this.defaultState = !Float.isFinite(got);
         if (this.defaultState) {
            if (Double.isFinite(this.defaultValue01)) {
               this.value = this.defaultValue01;
            }

            this.setMessage(this.label.apply(Float.NaN));
         } else {
            float knob = clamp(got, this.min, this.max);
            if (!Float.isFinite(knob)) {
               knob = (this.min + this.max) / 2.0F;
            }

            float denom = Math.max(1.0E-4F, this.max - this.min);
            this.value = (knob - this.min) / denom;
            this.setMessage(this.label.apply(got));
         }
      }

      protected void applyValue() {
         this.defaultState = false;
         float raw = (float)(this.min + (this.max - this.min) * this.value);
         float stepped = this.step <= 0.0F ? raw : Math.round(raw / this.step) * this.step;
         float clamped = clamp(stepped, this.min, this.max);
         float denom = Math.max(1.0E-4F, this.max - this.min);
         this.value = (clamped - this.min) / denom;
         this.setter.accept(clamped);
         this.updateMessage();
      }

      private static float clamp(float v, float min, float max) {
         return Math.max(min, Math.min(max, v));
      }

      public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
         if (!this.inlineEditing) {
            this.updateMessage();
         }
         if (this.inlineEditing) {
            this.animValue = this.value;
            WwSettingsScreen.renderGlassySliderInlineEdit(
               guiGraphics,
               this.getX(),
               this.getY(),
               this.getWidth(),
               this.getHeight(),
               this.inlineText,
               "",
               this.inlineCaret,
               this.inlineSelectionAll,
               this.active,
               this.value,
               this.defaultValue01
            );
         } else {
            double speed = this.isHovered ? 0.55 : 0.3;
            this.animValue = Mth.lerp(speed, this.animValue, this.value);
            WwSettingsScreen.renderGlassySlider(
               guiGraphics,
               mouseX,
               mouseY,
               this.getX(),
               this.getY(),
               this.getWidth(),
               this.getHeight(),
               this.animValue,
               this.defaultValue01,
               this.getMessage(),
               this.active,
               this.isHovered
            );
         }
      }

      public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
         if (event != null && this.inlineEditing && event.button() == 0 && !this.isMouseOver(event.x(), event.y())) {
            return this.commitInlineEdit();
         }
         if (event != null && this.active && this.visible && event.button() == 0 && WwSettingsScreen.sliderInlineHotspot(this, event.x(), event.y()) && !WwSettingsScreen.isShiftDown()) {
            if (doubleClick) {
               float got = this.getter != null ? this.getter.get() : Float.NaN;
               this.beginInlineEdit(Float.isFinite(got) ? String.format(Locale.ROOT, "%.2f", got) : "");
            }
            return true;
         }
         if (false && event != null && this.active && this.visible && event.button() == 1 && this.isMouseOver(event.x(), event.y())) {
            Minecraft mc = Minecraft.getInstance();
            if (mc == null) {
               return true;
            } else {
               Screen parent = mc.screen;
               float got = this.getter != null ? this.getter.get() : Float.NaN;
               String initial = Float.isFinite(got) ? String.format(Locale.ROOT, "%.3f", got) : "";
               String def = Float.isFinite(this.defaultValue) ? String.format(Locale.ROOT, "%.3f", this.defaultValue) : "";
               mc.setScreen(
                  new NumericInputScreen(
                     parent,
                     Component.literal("Set Value"),
                     Component.literal("Value"),
                     initial,
                     def,
                     false,
                     NumericInputScreen.floatFilter(),
                     this.allowTypedOutsideRange ? null : s -> {
                        try {
                           float v = Float.parseFloat(s);
                           if (!Float.isFinite(v)) {
                              return "Invalid number.";
                           } else {
                              return !(v < this.min) && !(v > this.max) ? null : "Value outside allowed range.";
                           }
                        } catch (NumberFormatException var3x) {
                           return "Invalid number.";
                        }
                     },
                     s -> {
                        try {
                           float v = Float.parseFloat(s);
                           if (!Float.isFinite(v)) {
                              return "Invalid number.";
                           } else {
                              WwSettingsScreen.composerBeginUndoTransactionForActiveScreen();
                              float next;
                              if (this.allowTypedOutsideRange) {
                                 next = v;
                              } else {
                                 float stepped = this.step <= 0.0F ? v : Math.round(v / this.step) * this.step;
                                 next = clamp(stepped, this.min, this.max);
                              }

                              if (this.setter != null) {
                                 this.setter.accept(next);
                              }

                              this.updateMessage();
                              this.animValue = this.value;
                              WwSettingsScreen.composerEndUndoTransactionForActiveScreen();
                              return null;
                           }
                        } catch (NumberFormatException var6x) {
                           WwSettingsScreen.composerEndUndoTransactionForActiveScreen();
                           return "Invalid number.";
                        }
                     }
                  )
               );
               return true;
            }
         } else if (event != null
            && this.active
            && this.visible
            && event.button() == 0
            && this.isMouseOver(event.x(), event.y())
            && Double.isFinite(this.defaultValue01)
            && WwSettingsScreen.isShiftDown()) {
            WwSettingsScreen.composerBeginUndoTransactionForActiveScreen();
            this.value = this.defaultValue01;
            this.applyValue();
            this.updateMessage();
            WwSettingsScreen.composerEndUndoTransactionForActiveScreen();
            return true;
         } else {
            if (event != null && this.active && this.visible && event.button() == 0 && this.isMouseOver(event.x(), event.y())) {
               WwSettingsScreen.composerBeginUndoTransactionForActiveScreen();
               if (this.onPressStart != null) {
                  this.onPressStart.run();
               }
            }
            return super.mouseClicked(event, doubleClick);
         }
      }

      public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
         boolean res = super.mouseReleased(event);
         if (event != null && event.button() == 0 && this.onRelease != null) {
            this.onRelease.run();
         }
         if (event != null && event.button() == 0) {
            WwSettingsScreen.composerEndUndoTransactionForActiveScreen();
         }
         return res;
      }

      private void beginInlineEdit(String text) {
         this.inlineEditing = true;
         this.inlineText = text != null ? text : "";
         this.inlineCaret = this.inlineText.length();
         this.inlineSelectionAll = true;
         Minecraft mc = Minecraft.getInstance();
         if (mc != null && mc.screen != null) {
            mc.screen.setFocused(this);
         }
         this.setFocused(true);
      }

      private boolean commitInlineEdit() {
         try {
            float v = Float.parseFloat(this.inlineText.trim());
            if (Float.isFinite(v)) {
               float next = this.allowTypedOutsideRange ? v : Mth.clamp(v, this.min, this.max);
               if (this.step > 0.0F) {
                  next = Math.round(next / this.step) * this.step;
               }
               if (!this.allowTypedOutsideRange) {
                  next = Mth.clamp(next, this.min, this.max);
               }
               if (this.setter != null) {
                  this.setter.accept(next);
               }
               this.updateMessage();
            }
         } catch (NumberFormatException ignored) {
         }
         this.inlineEditing = false;
         this.inlineSelectionAll = false;
         this.setFocused(false);
         return true;
      }

      public void setFocused(boolean focused) {
         if (!focused && this.inlineEditing) {
            this.commitInlineEdit();
         } else {
            super.setFocused(focused);
         }
      }

      public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
         if (this.inlineEditing && event != null) {
            int key = event.key();
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
               return this.commitInlineEdit();
            }
            if (key == GLFW.GLFW_KEY_ESCAPE) {
               this.inlineEditing = false;
               this.inlineSelectionAll = false;
               this.setFocused(false);
               return true;
            }
            if (WwSettingsScreen.isCtrlDown() && key == GLFW.GLFW_KEY_A) {
               this.inlineCaret = this.inlineText.length();
               this.inlineSelectionAll = true;
               return true;
            }
            if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_HOME || key == GLFW.GLFW_KEY_END) {
               this.inlineSelectionAll = false;
               this.inlineCaret = WwSettingsScreen.inlineEditMoveCaret(this.inlineText, this.inlineCaret, key);
               return true;
            }
            if (key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_DOWN) {
               try {
                  float current = this.inlineText.isBlank() ? (this.getter != null ? this.getter.get() : this.defaultValue) : Float.parseFloat(this.inlineText.trim());
                  float delta = this.step > 0.0F ? this.step : 0.05F;
                  current += key == GLFW.GLFW_KEY_UP ? delta : -delta;
                  if (!this.allowTypedOutsideRange) {
                     current = Mth.clamp(current, this.min, this.max);
                  }
                  this.inlineText = String.format(Locale.ROOT, "%.2f", current);
                  this.inlineCaret = this.inlineText.length();
                  this.inlineSelectionAll = true;
               } catch (NumberFormatException ignored) {
               }
               return true;
            }
            if (key == GLFW.GLFW_KEY_BACKSPACE) {
               if (this.inlineSelectionAll) {
                  this.inlineText = "";
                  this.inlineCaret = 0;
                  this.inlineSelectionAll = false;
               } else if (this.inlineCaret > 0 && !this.inlineText.isEmpty()) {
                  this.inlineText = this.inlineText.substring(0, this.inlineCaret - 1) + this.inlineText.substring(this.inlineCaret);
                  this.inlineCaret--;
               }
               return true;
            }
            if (key == GLFW.GLFW_KEY_DELETE) {
               if (this.inlineSelectionAll) {
                  this.inlineText = "";
                  this.inlineCaret = 0;
                  this.inlineSelectionAll = false;
               } else if (this.inlineCaret < this.inlineText.length()) {
                  this.inlineText = this.inlineText.substring(0, this.inlineCaret) + this.inlineText.substring(this.inlineCaret + 1);
               }
               return true;
            }
            String s = WwSettingsScreen.inlineNumberKeyText(key, true, this.allowTypedOutsideRange || this.min < 0.0F);
            if (s != null) {
               if (this.inlineSelectionAll) {
                  this.inlineText = "";
                  this.inlineCaret = 0;
                  this.inlineSelectionAll = false;
               }
               if (this.inlineCaret < this.inlineText.length()) {
                  this.inlineText = this.inlineText.substring(0, this.inlineCaret) + s + this.inlineText.substring(this.inlineCaret);
               } else {
                  this.inlineText += s;
               }
               this.inlineCaret += s.length();
               return true;
            }
            return true;
         }
         return super.keyPressed(event);
      }

      public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dragX, double dragY) {
         if (this.inlineEditing) {
            return true;
         }
         if (event != null
            && this.active
            && this.visible
            && event.button() == 0
            && Double.isFinite(this.defaultValue01)
            && WwSettingsScreen.isShiftDown()) {
            WwSettingsScreen.composerBeginUndoTransactionForActiveScreen();
            this.value = this.defaultValue01;
            this.applyValue();
            this.updateMessage();
            return true;
         } else {
            return super.mouseDragged(event, dragX, dragY);
         }
      }

   }

   @Environment(EnvType.CLIENT)
   private static final class RangedIntSlider extends AbstractSliderButton {
      private final IntSupplier getter;
      private final IntConsumer setter;
      private final int min;
      private final int max;
      private final int step;
      private final IntFunction<Component> label;
      private double animValue;
      private final double defaultValue01;
      private final int defaultValue;
      private boolean inlineEditing;
      private String inlineText = "";
      private int inlineCaret;
      private boolean inlineSelectionAll;

      private RangedIntSlider(
         int x,
         int y,
         int width,
         int height,
         IntSupplier getter,
         IntConsumer setter,
         int min,
         int max,
         int step,
         IntFunction<Component> label,
         int defaultValue
      ) {
         super(x, y, width, height, Component.empty(), 0.0);
         this.getter = getter;
         this.setter = setter;
         this.min = min;
         this.max = max;
         this.step = step;
         this.label = label;
         this.defaultValue = defaultValue;
         this.defaultValue01 = (clamp(defaultValue, min, max) - min) / Math.max(1.0, (double)(max - min));
         int got = getter != null ? getter.getAsInt() : min;
         int knob = clamp(got, min, max);
         this.value = (knob - min) / Math.max(1.0, (double)(max - min));
         this.animValue = this.value;
         this.updateMessage();
      }

      void refreshFromConfig() {
         this.updateMessage();
      }

      protected void updateMessage() {
         int got = this.getter != null ? this.getter.getAsInt() : this.min;
         int knob = clamp(got, this.min, this.max);
         this.value = (knob - this.min) / Math.max(1.0, (double)(this.max - this.min));
         if (this.label != null) {
            this.setMessage(this.label.apply(got));
         } else {
            this.setMessage(Component.literal(Integer.toString(got)));
         }
      }

      protected void applyValue() {
         int raw = (int)Math.round(this.min + (this.max - this.min) * this.value);
         int stepped = this.step <= 1 ? raw : (int)Math.round((double)raw / this.step) * this.step;
         int clamped = clamp(stepped, this.min, this.max);
         this.value = (clamped - this.min) / Math.max(1.0, (double)(this.max - this.min));
         if (this.setter != null) {
            this.setter.accept(clamped);
         }

         this.updateMessage();
      }

      private static int clamp(int v, int min, int max) {
         return Math.max(min, Math.min(max, v));
      }

      public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
         if (!this.inlineEditing) {
            this.updateMessage();
         }
         if (this.inlineEditing) {
            this.animValue = this.value;
            WwSettingsScreen.renderGlassySliderInlineEdit(
               guiGraphics,
               this.getX(),
               this.getY(),
               this.getWidth(),
               this.getHeight(),
               this.inlineText,
               "",
               this.inlineCaret,
               this.inlineSelectionAll,
               this.active,
               this.value,
               this.defaultValue01
            );
         } else {
            double speed = this.isHovered ? 0.55 : 0.3;
            this.animValue = Mth.lerp(speed, this.animValue, this.value);
            WwSettingsScreen.renderGlassySlider(
               guiGraphics,
               mouseX,
               mouseY,
               this.getX(),
               this.getY(),
               this.getWidth(),
               this.getHeight(),
               this.animValue,
               this.defaultValue01,
               this.getMessage(),
               this.active,
               this.isHovered
            );
         }
      }

      public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
         if (event != null && this.inlineEditing && event.button() == 0 && !this.isMouseOver(event.x(), event.y())) {
            return this.commitInlineEdit();
         }
         if (event != null && this.active && this.visible && event.button() == 0 && WwSettingsScreen.sliderInlineHotspot(this, event.x(), event.y()) && !WwSettingsScreen.isShiftDown()) {
            if (doubleClick) {
               int initial = this.getter != null ? this.getter.getAsInt() : this.min;
               this.beginInlineEdit(Integer.toString(initial));
            }
            return true;
         }
         if (false && event != null && this.active && this.visible && event.button() == 1 && this.isMouseOver(event.x(), event.y())) {
            Minecraft mc = Minecraft.getInstance();
            if (mc == null) {
               return true;
            } else {
               Screen parent = mc.screen;
               int initial = this.getter != null ? this.getter.getAsInt() : 0;
               mc.setScreen(
                  new NumericInputScreen(
                     parent,
                     Component.literal("Set Value"),
                     Component.literal("Value"),
                     Integer.toString(Math.max(0, initial)),
                     Integer.toString(this.defaultValue),
                     NumericInputScreen.intFilter(),
                     s -> {
                        try {
                           int v = Integer.parseInt(s);
                           v = Math.max(0, Math.min(100000, v));
                           if (this.setter != null) {
                              this.setter.accept(v);
                           }

                           this.updateMessage();
                           return null;
                        } catch (NumberFormatException var3x) {
                           return "Invalid number.";
                        }
                     }
                  )
               );
               return true;
            }
         } else if (event != null
            && this.active
            && this.visible
            && event.button() == 0
            && this.isMouseOver(event.x(), event.y())
            && WwSettingsScreen.isShiftDown()) {
            this.value = this.defaultValue01;
            this.applyValue();
            this.updateMessage();
            return true;
         } else {
            return super.mouseClicked(event, doubleClick);
         }
      }

      public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dragX, double dragY) {
         if (this.inlineEditing) {
            return true;
         }
         if (event != null && this.active && this.visible && event.button() == 0 && WwSettingsScreen.isShiftDown()) {
            this.value = this.defaultValue01;
            this.applyValue();
            this.updateMessage();
            return true;
         } else {
            return super.mouseDragged(event, dragX, dragY);
         }
      }

      private void beginInlineEdit(String text) {
         this.inlineEditing = true;
         this.inlineText = text != null ? text : "";
         this.inlineCaret = this.inlineText.length();
         this.inlineSelectionAll = true;
         Minecraft mc = Minecraft.getInstance();
         if (mc != null && mc.screen != null) {
            mc.screen.setFocused(this);
         }
         this.setFocused(true);
      }

      private boolean commitInlineEdit() {
         try {
            int v = Integer.parseInt(this.inlineText.trim());
            v = clamp(v, this.min, this.max);
            if (this.step > 1) {
               v = (int)Math.round((double)v / this.step) * this.step;
               v = clamp(v, this.min, this.max);
            }
            if (this.setter != null) {
               this.setter.accept(v);
            }
            this.updateMessage();
         } catch (NumberFormatException ignored) {
         }
         this.inlineEditing = false;
         this.inlineSelectionAll = false;
         this.setFocused(false);
         return true;
      }

      public void setFocused(boolean focused) {
         if (!focused && this.inlineEditing) {
            this.commitInlineEdit();
         } else {
            super.setFocused(focused);
         }
      }

      public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
         if (this.inlineEditing && event != null) {
            int key = event.key();
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
               return this.commitInlineEdit();
            }
            if (key == GLFW.GLFW_KEY_ESCAPE) {
               this.inlineEditing = false;
               this.inlineSelectionAll = false;
               this.setFocused(false);
               return true;
            }
            if (WwSettingsScreen.isCtrlDown() && key == GLFW.GLFW_KEY_A) {
               this.inlineCaret = this.inlineText.length();
               this.inlineSelectionAll = true;
               return true;
            }
            if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_HOME || key == GLFW.GLFW_KEY_END) {
               this.inlineSelectionAll = false;
               this.inlineCaret = WwSettingsScreen.inlineEditMoveCaret(this.inlineText, this.inlineCaret, key);
               return true;
            }
            if (key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_DOWN) {
               try {
                  int current = this.inlineText.isBlank() ? (this.getter != null ? this.getter.getAsInt() : this.defaultValue) : Integer.parseInt(this.inlineText.trim());
                  int delta = Math.max(1, this.step);
                  current = clamp(current + (key == GLFW.GLFW_KEY_UP ? delta : -delta), this.min, this.max);
                  this.inlineText = Integer.toString(current);
                  this.inlineCaret = this.inlineText.length();
                  this.inlineSelectionAll = true;
               } catch (NumberFormatException ignored) {
               }
               return true;
            }
            if (key == GLFW.GLFW_KEY_BACKSPACE) {
               if (this.inlineSelectionAll) {
                  this.inlineText = "";
                  this.inlineCaret = 0;
                  this.inlineSelectionAll = false;
               } else if (this.inlineCaret > 0 && !this.inlineText.isEmpty()) {
                  this.inlineText = this.inlineText.substring(0, this.inlineCaret - 1) + this.inlineText.substring(this.inlineCaret);
                  this.inlineCaret--;
               }
               return true;
            }
            if (key == GLFW.GLFW_KEY_DELETE) {
               if (this.inlineSelectionAll) {
                  this.inlineText = "";
                  this.inlineCaret = 0;
                  this.inlineSelectionAll = false;
               } else if (this.inlineCaret < this.inlineText.length()) {
                  this.inlineText = this.inlineText.substring(0, this.inlineCaret) + this.inlineText.substring(this.inlineCaret + 1);
               }
               return true;
            }
            String s = WwSettingsScreen.inlineNumberKeyText(key, false, this.min < 0);
            if (s != null) {
               if (this.inlineSelectionAll) {
                  this.inlineText = "";
                  this.inlineCaret = 0;
                  this.inlineSelectionAll = false;
               }
               if (this.inlineCaret < this.inlineText.length()) {
                  this.inlineText = this.inlineText.substring(0, this.inlineCaret) + s + this.inlineText.substring(this.inlineCaret);
               } else {
                  this.inlineText += s;
               }
               this.inlineCaret += s.length();
               return true;
            }
            return true;
         }
         return super.keyPressed(event);
      }
   }

   @Environment(EnvType.CLIENT)
   private static final class ComposerDisclosureState {
      static final long DURATION_MS = 220L;
      float progress;
      float startProgress;
      float targetProgress;
      boolean targetExpanded;
      long startMs;
      boolean active;

      private ComposerDisclosureState(float progress) {
         this.progress = Mth.clamp(progress, 0.0F, 1.0F);
         this.startProgress = this.progress;
         this.targetProgress = this.progress;
         this.targetExpanded = this.progress >= 0.5F;
      }

      private float current(long now) {
         if (!this.active) {
            return this.progress;
         }
         float t = (float)Math.max(0L, now - this.startMs) / DURATION_MS;
         float eased = WwSettingsScreen.easeInOutCubic(t);
         return Mth.lerp(eased, this.startProgress, this.targetProgress);
      }
   }

   @Environment(EnvType.CLIENT)
   private record ComposerDisclosureClip(int startY, int fullBottom, int animatedBottom) {
   }

   @Environment(EnvType.CLIENT)
   private record RowActionTarget(int x, int y, int w, int h, Runnable action) {
   }

   @Environment(EnvType.CLIENT)
   private record RowText(int y, String label, String description, String meta, int boxHeight, int x, int w, int labelColor, int descColor, Runnable action) {
   }

   @Environment(EnvType.CLIENT)
   private enum SearchAction {
      JUMP,
      OPEN_LABEL_STYLIST,
      OPEN_TOGGLE_SNEAK_OPTIONS,
      OPEN_IMPORT_EXPORT
   }

   @Environment(EnvType.CLIENT)
   private record SearchEntry(
      WwSettingsScreen.Page page,
      String section,
      String label,
      String description,
      int ordinal,
      WwSettingsScreen.SearchAction action,
      String keywords
   ) {
      private SearchEntry(WwSettingsScreen.Page page, String section, String label, String description, int ordinal) {
         this(page, section, label, description, ordinal, WwSettingsScreen.SearchAction.JUMP, "");
      }

      private SearchEntry {
         action = action != null ? action : WwSettingsScreen.SearchAction.JUMP;
         keywords = keywords != null ? keywords : "";
      }
   }

   @Environment(EnvType.CLIENT)
   private record SearchJumpTarget(WwSettingsScreen.Page page, String section, String label, int x, int y, int w, int h) {
   }

   @Environment(EnvType.CLIENT)
   private record SearchResult(WwSettingsScreen.SearchEntry entry, int score) {
   }

   @Environment(EnvType.CLIENT)
   private record SidebarEntry(WwSettingsScreen.Page page, int indentLevel) {
   }

   @Environment(EnvType.CLIENT)
   private record SidebarRow(WwSettingsScreen.Page page, int x, int y, int w, int h, int indentLevel) {
   }

   @Environment(EnvType.CLIENT)
   private record TabDef(String label, WwSettingsScreen.Page target, int subTab) {
      TabDef(String label, WwSettingsScreen.Page target) {
         this(label, target, 0);
      }
   }

   @Environment(EnvType.CLIENT)
   private record TabStripRow(String label, WwSettingsScreen.Page target, int subTab, int x, int y, int w, int h) {
   }

   @Environment(EnvType.CLIENT)
   private static final class TemplatesContextAction {
      private final String label;
      private final boolean destructive;
      private final Runnable action;

      private TemplatesContextAction(String label, boolean destructive, Runnable action) {
         this.label = label;
         this.destructive = destructive;
         this.action = action;
      }
   }

   @Environment(EnvType.CLIENT)
   static final class WaypointScaleExponentSlider extends AbstractSliderButton {
      private static final double UI_MIN = 0.01;
      private static final double UI_MAX = 0.6;
      private static final double LN_MIN = Math.log(0.01);
      private static final double LN_RANGE = Math.log(0.6) - LN_MIN;
      private final DoubleSupplier getter;
      private final DoubleConsumer setter;
      private double animValue;
      private final double defaultValue01;
      private final double defaultExponent;

      WaypointScaleExponentSlider(int x, int y, int width, int height, DoubleSupplier getter, DoubleConsumer setter, double defaultExponent) {
         super(x, y, width, height, Component.empty(), 0.0);
         this.getter = getter;
         this.setter = setter;
         this.defaultExponent = defaultExponent;
         this.refreshFromConfig();
         this.animValue = this.value;
         this.defaultValue01 = exponentToSlider(defaultExponent);
      }

      void refreshFromConfig() {
         double exp = this.getter != null ? this.getter.getAsDouble() : 0.01;
         if (exp <= 0.0) {
            exp = 0.01;
         }

         this.value = exponentToSlider(exp);
         this.updateMessage();
      }

      protected void updateMessage() {
         double exp = sliderToExponent(this.value);
         this.setMessage(Component.literal(formatExponentForUi(exp)));
      }

      protected void applyValue() {
         double exp = sliderToExponent(this.value);
         if (this.setter != null) {
            this.setter.accept(exp);
         }
      }

      public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
         double speed = this.isHovered ? 0.55 : 0.3;
         this.animValue = Mth.lerp(speed, this.animValue, this.value);
         WwSettingsScreen.renderGlassySlider(
            guiGraphics,
            mouseX,
            mouseY,
            this.getX(),
            this.getY(),
            this.getWidth(),
            this.getHeight(),
            this.animValue,
            this.defaultValue01,
            this.getMessage(),
            this.active,
            this.isHovered
         );
      }

      public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
         if (false && event != null && this.active && this.visible && event.button() == 1 && this.isMouseOver(event.x(), event.y())) {
            Minecraft mc = Minecraft.getInstance();
            if (mc == null) {
               return true;
            } else {
               Screen parent = mc.screen;
               double got = this.getter != null ? this.getter.getAsDouble() : 0.01;
               if (!Double.isFinite(got) || got <= 0.0) {
                  got = 0.01;
               }

               String initial = formatExponentForUi(got);
               String def = formatExponentForUi(this.defaultExponent);
               mc.setScreen(
                  new NumericInputScreen(
                     parent,
                     Component.literal("Set Value"),
                     Component.literal("Value"),
                     initial,
                     def,
                     false,
                     NumericInputScreen.floatFilter(),
                     s -> {
                        try {
                           double v = Double.parseDouble(s);
                           if (!Double.isFinite(v) || v <= 0.0) {
                              return "Enter a positive number.";
                           } else {
                              return !(v < 0.01) && !(v > 0.6) ? null : "Value outside allowed range.";
                           }
                        } catch (NumberFormatException var3x) {
                           return "Invalid number.";
                        }
                     },
                     s -> {
                        try {
                           double v = Double.parseDouble(s);
                           if (Double.isFinite(v) && !(v <= 0.0)) {
                              double clamped = Mth.clamp(v, 0.01, 0.6);
                              if (this.setter != null) {
                                 this.setter.accept(clamped);
                              }

                              this.refreshFromConfig();
                              this.animValue = this.value;
                              return null;
                           } else {
                              return "Enter a positive number.";
                           }
                        } catch (NumberFormatException var6) {
                           return "Invalid number.";
                        }
                     }
                  )
               );
               return true;
            }
         } else if (event != null
            && this.active
            && this.visible
            && event.button() == 0
            && this.isMouseOver(event.x(), event.y())
            && WwSettingsScreen.isShiftDown()) {
            this.value = this.defaultValue01;
            this.applyValue();
            this.updateMessage();
            return true;
         } else {
            return super.mouseClicked(event, doubleClick);
         }
      }

      public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dragX, double dragY) {
         if (event != null && this.active && this.visible && event.button() == 0 && WwSettingsScreen.isShiftDown()) {
            this.value = this.defaultValue01;
            this.applyValue();
            this.updateMessage();
            return true;
         } else {
            return super.mouseDragged(event, dragX, dragY);
         }
      }

      private static double sliderToExponent(double p01) {
         double p = Mth.clamp(p01, 0.0, 1.0);
         return Math.exp(LN_MIN + p * LN_RANGE);
      }

      private static double exponentToSlider(double exponent) {
         double exp = Mth.clamp(exponent, 0.01, 0.6);
         return Mth.clamp((Math.log(exp) - LN_MIN) / LN_RANGE, 0.0, 1.0);
      }

      private static String formatExponentForUi(double exponent) {
         if (!Double.isFinite(exponent)) {
            return "?";
         } else {
            String raw = String.format(Locale.ROOT, "%.2f", exponent);
            int i = raw.length();

            while (i > 0 && raw.charAt(i - 1) == '0') {
               i--;
            }

            if (i > 0 && raw.charAt(i - 1) == '.') {
               i--;
            }

            return raw.substring(0, Math.max(1, i));
         }
      }
   }
}
