package com.wwaypoints.client.screen;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import com.google.common.collect.LinkedHashMultimap;
import com.google.common.collect.Multimap;
	import com.wwaypoints.client.GroupData;
	import com.wwaypoints.client.FolderData;
	import com.wwaypoints.client.ClumpData;
	import com.wwaypoints.client.ColorUtil;
	import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointClipboard;
import com.wwaypoints.client.WaypointColors;
import com.wwaypoints.client.WaypointMenuNavigation;
	import com.wwaypoints.client.WaypointStorage;
import com.wwaypoints.client.WaypointFadeDefaults;
import com.wwaypoints.client.WaypointIcons;
import com.wwaypoints.client.UiScale;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.label.CustomIcons;
import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.LabelCompositions;
import com.wwaypoints.client.label.preset.LabelGlobals;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import com.wwaypoints.render.WaypointOverlayLabelRenderer;
import com.wwaypoints.wWaypointsClient;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

public class WaypointListScreen extends Screen implements PresetLibraryScreen.PresetLibraryParent {
	public record CreatePreset(String name, int x, Integer y, int z, boolean yAsHint) {}

	private static final Logger LOGGER = LoggerFactory.getLogger("wWaypoints");
	private static final String DEFAULT_ICON_ID = "minecraft:grass_block";
	private static final String DEFAULT_BLOCK_ICON_ID = WaypointIcons.DEFAULT_BLOCK_ICON_ID;
	private static final String DEFAULT_BLOCK_DROPDOWN_ID = "__wwaypoints_default_block__";
	private static final String MULTIPLE_BLOCKS_DROPDOWN_ID = "__wwaypoints_multiple_blocks__";
	private static final String MULTIPLE_CUSTOM_ICONS_DROPDOWN_ID = "__wwaypoints_multiple_custom_icons__";
	private static final int LIST_ROW_HEIGHT = 22;
	private static final int LIST_ROW_GAP = 4;
	private static final int LIST_SPACING = LIST_ROW_HEIGHT + LIST_ROW_GAP;
	private static final int LIST_INNER_PADDING = 8;
	private static final int LIST_SCROLL_PADDING = 36;
	private static final int CONTEXT_ROW_HEIGHT = 18;
	private static final int CONTEXT_PAD = 4;
	private static final int CONTEXT_HPAD = 8;
	private static final int GROUP_FOLD_BUTTON_W = 12;
	private static final int FOLDER_FOLD_BUTTON_W = 16;
	private static final int FOLDER_ICON_TEXT_GAP = 5;
	private static final int FOLDER_ICON_TEX_SIZE = 32;
	private static final int LOCK_ICON_TEX_SIZE = 32;
	private static final Identifier LOCK_ICON_TEX = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/lock.png");
	private static final Identifier COLLAPSE_ICON_TEX = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/collapse.png");
	private static final Identifier EYEDROPPER_ICON_TEX = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/eyedropper.png");
	private static final Identifier RESET_ICON_TEX = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/reset.png");
	private static final Identifier OPEN_MENU_ICON_TEX = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/open_menu.png");
	private static final Identifier LABEL_STYLIST_ICON_TEX = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/nav_label_stylist.png");
	private static final Identifier FOLDER_OPEN_ICON_TEX = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/folder_open.png");
	private static final Identifier FOLDER_HALF_ICON_TEX = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/folder_half.png");
	private static final Identifier FOLDER_CLOSED_ICON_TEX = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/folder_closed.png");
	private static final boolean DEBUG_FOLDER_TOP_DROP = false;
	private static final boolean DEBUG_DROP_TARGET = false;
	private static Boolean lockIconPresent;
	private final Map<UUID, PlayerSkin> editorSkinByUuid = new HashMap<>();
	private final Set<UUID> editorSkinLookupInFlight = new HashSet<>();

	private final List<ListEntry> listEntries = new ArrayList<>();
	private final Set<String> filteredIds = new HashSet<>();
	private final Set<String> multiSelectedIds = new HashSet<>();
	private final Set<String> foldedGroupIds = new HashSet<>();
	private final Set<String> foldedFolderIds = new HashSet<>();
	private final Set<String> closingGroupIds = new HashSet<>();
	private final Set<String> closingFolderIds = new HashSet<>();
	private boolean foldAnimationRebuildPending;
	private final java.util.Map<String, Float> folderAnimProgress = new java.util.HashMap<>();
	private final java.util.Map<String, Boolean> folderAnimTargets = new java.util.HashMap<>();
	private final java.util.Map<String, Float> groupAnimProgress = new java.util.HashMap<>();
	private final java.util.Map<String, Boolean> groupAnimTargets = new java.util.HashMap<>();
	private final Set<String> folderToggleAnimFolderIds = new HashSet<>();
	private final Set<String> folderToggleAnimGroupIds = new HashSet<>();
	private Boolean folderToggleAnimTargetOpen;
	private long lastFoldAnimUpdateMs;
	private double[] layoutRowTops;
	private double[] layoutRowClipTops;
	private double[] layoutRowClipBottoms;
	private float[] layoutRowReveal;
	private double layoutContentHeight;
	private Waypoint selected;
	private String passiveSelectedId;
	private final String initialSelectedId;
	private final BlockPos initialCreatePos;
	private final CreatePreset initialCreatePreset;
	private SelectedSnapshot selectedSnapshot;
private boolean dirty;
private boolean createDraftTouched;
private boolean createDraftLabelTouched;
private LabelGlobals createDraftGlobals;
private long lastDirtyAtMs;

	private int listLeft;
	private int listTop;
	private int listWidth;
	private int listHeight;
	private int detailsLeft;
	private int detailsTop;
	private int detailsWidth;
	private int customizeHeaderY;
	private int customizePickerTotalW;
	private int customizeSettingsX;
	private int customizeSettingsW;
	private SectionHeaderWidget propertiesHeaderWidget;

	// Scroll only the waypoint settings section in the right panel, so it never goes off-screen.
	private double detailsScroll;
	private int detailsScrollTop;
	private int detailsScrollBottom;
	private int detailsScrollContentHeight;
	private int detailsScrollLeft;
	private int detailsScrollWidth;
	private int propertiesPanelLeft;
	private int propertiesPanelTop;
	private int propertiesPanelWidth;
	private int propertiesPanelBottom;
	private final java.util.List<net.minecraft.client.gui.components.AbstractWidget> detailsScrollWidgets = new java.util.ArrayList<>();
	private final java.util.Map<net.minecraft.client.gui.components.AbstractWidget, Integer> detailsScrollBaseY = new java.util.IdentityHashMap<>();
	private final java.util.Map<net.minecraft.client.gui.components.AbstractWidget, Boolean> detailsScrollDesiredVisible = new java.util.IdentityHashMap<>();
	private final java.util.Map<net.minecraft.client.gui.components.AbstractWidget, Boolean> detailsScrollDesiredActive = new java.util.IdentityHashMap<>();
	private final java.util.Map<net.minecraft.client.gui.components.AbstractWidget, DetailsColumn> detailsScrollColumns = new java.util.IdentityHashMap<>();
	private int windowLeft;
	private int windowTop;
	private int windowWidth;
	private int windowHeight;
	private double listScroll;

	private float uiScale;
	private float screenScale = 1.0f;
	private int listRowHeight;
	private int listRowGap;
	private int listSpacing;
	private int listInnerPadding;
	private int listScrollPadding;
	private int contextRowHeight;
	private int contextPad;
	private int contextHpad;

	private UiButton backButton;
	private UiButton folderToggleButton;
	private EditBox searchBox;
	private EditBox nameField;
	private EditBox xField;
	private EditBox yField;
	private EditBox zField;
	private EditBox colorHexField;
	private EditBox fillOpacityPercentField;
	private EditBox outlineOpacityPercentField;
	private String createHintX;
	private String createHintY;
	private String createHintZ;
	private boolean createHintsActive;
	private static final int HINT_TEXT_RGB = 0xFF575757;
	private static final int CONTEXT_ACTION_ORANGE = 0xFFFFB14C;
	private static final int CONTEXT_ACTION_RED = 0xFFFF6B6B;
	private static final Component SLIDER_RIGHT_CLICK_HINT = Component.literal("Right click to set value.");
	private static final java.util.regex.Pattern COORDS_TRIPLE = java.util.regex.Pattern.compile("([+-]?\\d+)\\s*[ ,/|;]+\\s*([+-]?\\d+)\\s*[ ,/|;]+\\s*([+-]?\\d+)");
	private UiDropdown<DimensionOption> dimensionButton;
	private DimensionOption menuDimension;
	private WaypointMenuNavigation.State navState;

	private AbstractWidget createButton;
	private AbstractWidget deleteButton;
	private AbstractWidget closeButton;
	private AbstractWidget copyCoordsButton;
	private AbstractWidget clearUnlockedButton;
	private AbstractWidget colorEyedropperButton;
	private AbstractWidget iconButton;
	private ToggleRowWidget waypointVisibleToggle;
	private ToggleRowWidget blockToggleRow;
	private ToggleRowWidget throughWallsRow;
	private ToggleRowWidget labelToggleRow;
	private UiRangeSlider labelFadeRangeSlider;
	private ToggleRowWidget showDistanceRow;
	private SectionHeaderWidget blockHeaderWidget;
	private SectionHeaderWidget labelHeaderWidget;
	private CaptionWidget colorCaptionWidget;
	private CaptionWidget presetCaptionWidget;
	private CaptionWidget iconTypeCaptionWidget;
	private CaptionWidget blockIconCaptionWidget;
	private UiDropdown<Waypoint.LabelType> labelTypeDropdown;
	private UiDropdown<LabelPreset> labelPresetDropdown;
	private UiButton managePresetsButton;
	private UiDropdown<IconElement.Source> labelIconTypeDropdown;
	private UiDropdown<String> blockIconDropdown;
	private UiDropdown<String> customIconDropdown;
	private AbstractWidget initialIconPreviewAnchor;
	private AbstractWidget labelIconValueButton;
	private AbstractWidget labelCustomizeButton;
	private ToggleRowWidget lockedToggleRow;
	private AbstractWidget settingsGroupSpacer;
	private AbstractWidget openClumpToggleButton;
	private AbstractWidget deleteOnArrivalToggleButton;
	private UiDropdown<MultiAction> multiActionButton;
	private RangedFloatSlider groupCollapseDistanceSlider;
	private RangedFloatSlider outlineThicknessSlider;
	private RangedFloatSlider iconScaleSlider;

	private int currentColorRgb = 0xFFFFFF;
	private float currentHueDeg = 0.0f;
	private float currentSaturation = 0.0f;
	private float currentValue = 1.0f;
	private boolean hsvDragSv;
	private boolean hsvDragHue;
	private boolean colorPresetEditMode;
	private boolean colorPresetEditFolder;
	private int colorPresetEditIndex = -1;
	private float colorPresetEditReturnHueDeg;
	private float colorPresetEditReturnSaturation;
	private float colorPresetEditReturnValue;
	private int lastScaledMouseX;
	private int lastScaledMouseY;
	private int hsvSquareX;
	private int hsvSquareY;
	private int hsvSquareSize;
	private int hsvHueX;
	private int hsvHueY;
	private int hsvHueWidth;
	private int baseHsvSquareX;
	private int baseHsvHueX;
	private int baseCustomizeSettingsX;
	private int baseCustomizeSettingsW;
	private int baseDetailsScrollLeft;
	private int baseDetailsScrollWidth;
	private int baseNameFieldX;
	private int baseNameFieldW;
	private int settingsRowGap;
	private boolean outlineOpacityHeaderDrag;
	private int outlineOpacityHeaderX;
	private int outlineOpacityHeaderY;
	private int outlineOpacityHeaderW;
	private int outlineOpacityHeaderH;
	private long lastOutlineOpacitySaveAtMs;
	private boolean fillOpacityHeaderDrag;
	private int fillOpacityHeaderX;
	private int fillOpacityHeaderY;
	private int fillOpacityHeaderW;
	private int fillOpacityHeaderH;
	private int outlineOpacityValueX;
	private int outlineOpacityValueY;
	private int outlineOpacityValueW;
	private int outlineOpacityValueH;
	private int fillOpacityValueX;
	private int fillOpacityValueY;
	private int fillOpacityValueW;
	private int fillOpacityValueH;
	private long lastFillOpacitySaveAtMs;
	private boolean suppressOpacityFieldUpdate;
	private boolean suppressColorHexFieldUpdate;
	private boolean colorPickerExpanded;
	private boolean colorPickerClosing;
	private long colorPickerAnimStartedAtMs;
	private double opacityDragMouseX;
	private ModConfig.TypeDefaults createDraftDefaults;
	private LabelComposition createDraftComposition;
	private boolean resumeCreateMode;
	private String resumeSelectedId;
	private String pendingCutClipboard;
	private final Set<String> pendingCutIds = new HashSet<>();
	private final double[] tmpClumpAvg = new double[3];
	private boolean pendingListBlankClick;
	private int pendingListBlankX;
	private int pendingListBlankY;
	private boolean suppressFieldUpdates;
	private MultiAction multiAction = MultiAction.GROUP;
	private List<MultiAction> lastMultiActions = List.of();
	private ListEntry draggingEntry;
	private boolean draggingActive;
	private int draggingStartX;
	private int draggingStartY;
	private int dragClickOffsetX;
	private int dragClickOffsetY;
	private boolean pendingMultiSelectClick;
	private String pendingMultiSelectId;
	private boolean dragSortWarningShown;
	private final List<String> dragSelectionOrderedIds = new ArrayList<>();
	private final Set<String> dragSelectionIds = new HashSet<>();
	private boolean dragSelectionHasFolder;
	private boolean dragSelectionHasGroup;
	private boolean dragSelectionHasLeaf;
	private boolean dragSelectionMixedContainers;
	private String dragSelectionGroupId;
	private String dragSelectionFolderId;
	private int dragSelectionMinIndent;
	private boolean dragSelectionInvalid;
	private final Map<String, Boolean> dragPriorFolderOpen = new HashMap<>();
	private final Map<String, Boolean> dragPriorGroupOpen = new HashMap<>();
	private final Set<String> dragCollapsedFolderIds = new HashSet<>();
	private final Set<String> dragCollapsedGroupIds = new HashSet<>();
	private ResolvedDropTarget currentDropTarget;
	private long lastDropSuccessAtMs;
	private final Set<String> lastDropSuccessIds = new HashSet<>();
	private long lastDropRejectedAtMs;
	private final Set<String> lastDropRejectedIds = new HashSet<>();
	private long lastDimConvertHighlightAtMs;
	private String lastDimConvertHighlightId;
	// Micro-animations for premium-feeling interactions (create/delete/toggles).
	private long pendingDeleteCommitAtMs;
	private java.util.List<Waypoint> pendingDeleteSelection;
	private final java.util.Map<String, Long> deleteAnimStartAtMs = new java.util.HashMap<>();
	private long uiInputBlockedUntilMs;
	private int actionRowY;
	private int actionRowHeight;
	private int actionApplyWidth;
	private int actionDeleteWidth;
	private int actionGap;
	private int sectionTitleY;
	private int modeHintY;
	private int modeHintHeight;
	private boolean contextMenuOpen;
	private int contextMenuX;
	private int contextMenuY;
	private ListEntry contextMenuEntry;
	private final List<ContextAction> contextMenuActions = new ArrayList<>();
	private boolean marqueeActive;
	private boolean marqueeDragging;
	private boolean refreshRequested;
	private long liveRefreshHash = Long.MIN_VALUE;
	private long nextLiveRefreshCheckAtMs = 0L;
	private boolean undoRedoHeld;

	private enum DetailsColumn {
		BLOCK,
		LABEL,
		FULL
	}

	// Small in-menu status toast (for actions like templates).
	private String statusToastText;
	private long statusToastUntilMs;
	private boolean statusToastAnchoredToMouse;
	private int statusToastMouseX;
	private int statusToastMouseY;

	void showStatusToast(String text) {
		if (text == null || text.isBlank()) {
			return;
		}
		this.statusToastText = text;
		this.statusToastUntilMs = System.currentTimeMillis() + 2800L;
		this.statusToastAnchoredToMouse = false;
	}

	void showStatusToastAtMouse(String text, int mouseX, int mouseY) {
		if (text == null || text.isBlank()) {
			return;
		}
		this.statusToastText = text;
		this.statusToastUntilMs = System.currentTimeMillis() + 2800L;
		this.statusToastAnchoredToMouse = true;
		this.statusToastMouseX = mouseX;
		this.statusToastMouseY = mouseY;
	}

	private boolean isUiInputBlockedNow() {
		return uiInputBlockedUntilMs > 0L && System.currentTimeMillis() < uiInputBlockedUntilMs;
	}

	private void blockUiInputForMs(long durationMs) {
		if (durationMs <= 0L) {
			return;
		}
		long until = System.currentTimeMillis() + durationMs;
		if (until > uiInputBlockedUntilMs) {
			uiInputBlockedUntilMs = until;
		}
	}
	private boolean marqueeAdditive;
	private int marqueeStartX;
	private int marqueeStartY;
	private int marqueeEndX;
	private int marqueeEndY;
	private double marqueeStartContentY;
	private double marqueeEndContentY;
	private final Set<String> marqueeBaseSelectedIds = new HashSet<>();

	private static final int UNDO_LIMIT = 50;
	private final java.util.ArrayDeque<UndoState> undoStack = new java.util.ArrayDeque<>();
	private final java.util.ArrayDeque<UndoState> redoStack = new java.util.ArrayDeque<>();
	private boolean editUndoCaptured;
	private String editUndoKey;
	private boolean undoHistoryLoaded;
	private final long screenOpenAnimStartMs = System.currentTimeMillis();

	private static final java.util.Map<String, UndoHistory> UNDO_HISTORY_BY_CONTEXT = new java.util.HashMap<>();

	public WaypointListScreen() {
		this(null);
	}

	public WaypointListScreen(String initialSelectedId) {
		this(initialSelectedId, null);
	}

	public WaypointListScreen(String initialSelectedId, BlockPos initialCreatePos) {
		this(initialSelectedId, initialCreatePos, null);
	}

	public WaypointListScreen(String initialSelectedId, BlockPos initialCreatePos, CreatePreset initialCreatePreset) {
		super(Component.literal("wWaypoints"));
		this.initialSelectedId = initialSelectedId;
		this.initialCreatePos = initialCreatePos;
		this.initialCreatePreset = initialCreatePreset;
		LOGGER.info("WaypointListScreen constructor called");
		try {
			if (wWaypointsClient.waypointManager != null) {
				Minecraft mc = Minecraft.getInstance();
				wWaypointsClient.waypointManager.applyWaypointMenuSortNow(mc != null && mc.player != null
					? mc.player.blockPosition()
					: null);
			}
		} catch (Throwable ignored) {
		}
	}

	private boolean isCustomSortOrder() {
		ModConfig cfg = wWaypointsClient.getConfig();
		ModConfig.WaypointMenuSortOrder order = cfg != null ? cfg.waypointMenuSortOrder : null;
		return order == null || order == ModConfig.WaypointMenuSortOrder.CUSTOM;
	}

	private static Waypoint.Type normalizeType(Waypoint.Type type) {
		if (type == null) {
			return Waypoint.Type.NORMAL;
		}
		return type;
	}

	private ModConfig.TypeDefaults quickDefaultsForType(Waypoint.Type type) {
		ModConfig cfg = wWaypointsClient.getConfig();
		if (cfg == null) {
			return null;
		}
		if (cfg.defaultsMode == ModConfig.DefaultsMode.UNIFIED) {
			return cfg.singleWaypointDefaults;
		}
		type = normalizeType(type);
		return switch (type) {
			case CLUMP -> cfg.clumpDefaults;
			case GROUP -> cfg.groupDefaults;
			default -> cfg.singleWaypointDefaults;
		};
	}

	private ModConfig.TypeDefaults createDraftDefaults() {
		if (selected != null) {
			return null;
		}
		if (createDraftDefaults == null) {
			createDraftDefaults = copyDefaults(quickDefaultsForType(Waypoint.Type.NORMAL));
		}
		return createDraftDefaults;
	}

	private String getCurrentEditIconId() {
		Waypoint anchor = currentEditAnchor();
		if (anchor != null) {
			String id = anchor.getIconId();
			return (id == null || id.isBlank()) ? DEFAULT_ICON_ID : id;
		}
		ModConfig.TypeDefaults d = createDraftDefaults();
		if (d == null || d.iconId == null || d.iconId.isBlank()) {
			return DEFAULT_ICON_ID;
		}
		return d.iconId;
	}

	private List<Waypoint> currentBulkEditSelection() {
		if (multiSelectedIds.size() <= 1) {
			return List.of();
		}
		return getMultiSelectedWaypoints();
	}

	private EditCollection classifyBulkEditCollection(List<Waypoint> selection) {
		if (selection == null || selection.size() <= 1) {
			return null;
		}
		boolean allWaypoints = true;
		boolean allGroups = true;
		boolean allFolders = true;
		for (Waypoint waypoint : selection) {
			if (waypoint == null) {
				return null;
			}
			Waypoint.Type type = waypoint.getType();
			if (type != Waypoint.Type.NORMAL && type != Waypoint.Type.CLUMP) {
				allWaypoints = false;
			}
			if (type != Waypoint.Type.GROUP) {
				allGroups = false;
			}
			if (type != Waypoint.Type.FOLDER) {
				allFolders = false;
			}
		}
		if (allWaypoints) {
			return EditCollection.WAYPOINTS;
		}
		if (allGroups) {
			return EditCollection.GROUPS;
		}
		if (allFolders) {
			return EditCollection.FOLDERS;
		}
		return EditCollection.MIXED;
	}

	private EditCollection currentBulkEditCollection() {
		return classifyBulkEditCollection(currentBulkEditSelection());
	}

	private boolean isBulkEditActive() {
		return currentBulkEditCollection() != null;
	}

	private BulkEditProfile currentBulkEditProfile() {
		List<Waypoint> selection = currentBulkEditSelection();
		return selection.isEmpty() ? null : BulkEditProfile.from(selection);
	}

	private boolean bulkSelectionSupportsLabels() {
		BulkEditProfile profile = currentBulkEditProfile();
		return profile != null && profile.supportsLabels();
	}

	private boolean bulkSelectionSupportsBlocks() {
		BulkEditProfile profile = currentBulkEditProfile();
		return profile != null && profile.supportsBlocks();
	}

	private boolean mixedSelectionWideLabelEditorActive() {
		BulkEditProfile profile = currentBulkEditProfile();
		return profile != null && profile.supportsLabels() && !profile.supportsBlocks();
	}

	private boolean commonBulkFieldsEditorActive() {
		BulkEditProfile profile = currentBulkEditProfile();
		return profile != null && !profile.supportsLabels() && !profile.supportsBlocks();
	}

	private boolean isWaypointLockedIncludingContainers(Waypoint waypoint) {
		if (waypoint == null) {
			return false;
		}
		if (false && false) {
			return true;
		}
		return wWaypointsClient.waypointManager.isLockedIncludingContainers(waypoint);
	}

	private boolean isCurrentEditLocked() {
		EditCollection bulkCollection = currentBulkEditCollection();
		if (bulkCollection != null) {
			for (Waypoint waypoint : currentBulkEditSelection()) {
				if (isWaypointLockedIncludingContainers(waypoint)) {
					return true;
				}
			}
			return false;
		}
		return isSelectedLockedIncludingContainers();
	}

	private boolean bulkSelectionAllType(Waypoint.Type type) {
		List<Waypoint> selection = currentBulkEditSelection();
		if (selection.isEmpty()) {
			return false;
		}
		for (Waypoint waypoint : selection) {
			if (waypoint == null || waypoint.getType() != type) {
				return false;
			}
		}
		return true;
	}

	private boolean supportsDeleteOnArrival(Waypoint waypoint) {
		if (waypoint == null || waypoint.getType() != Waypoint.Type.NORMAL) {
			return false;
		}
		return waypoint.isDeathWaypoint() || waypoint.isAutoSupplyDrop() || wWaypointsClient.isAutoPickWaypoint(waypoint) || waypoint.isAutoPickWaypoint();
	}

	private Waypoint currentEditAnchor() {
		List<Waypoint> bulkSelection = currentBulkEditSelection();
		if (!bulkSelection.isEmpty() && currentBulkEditCollection() != null) {
			return bulkSelection.get(0);
		}
		return selected;
	}

	private static ModConfig.TypeDefaults copyDefaults(ModConfig.TypeDefaults src) {
		return src != null ? src.copy() : new ModConfig.TypeDefaults();
	}

	private void applyDefaultLabelPreset(Waypoint waypoint, ModConfig.TypeDefaults defaults) {
		if (waypoint == null || defaults == null) {
			return;
		}
		if (waypoint.getType() == Waypoint.Type.FOLDER) {
			waypoint.clearSourcePresetId();
			waypoint.clearLabelComposition();
			waypoint.clearLabelGlobals();
			return;
		}
		String presetId = defaults.defaultLabelPresetId;
		if (presetId == null || presetId.isBlank() || LabelPresetStore.findById(presetId) == null) {
			presetId = LabelPresetStore.defaultPresetId();
			defaults.defaultLabelPresetId = presetId;
			wWaypointsClient.saveConfig();
		}
		if (presetId == null || presetId.isBlank() || LabelPresetStore.findById(presetId) == null) {
			return;
		}
		waypoint.setSourcePresetId(presetId);
		LabelPreset preset = LabelPresetStore.findById(presetId);
		waypoint.setLabelComposition(preset != null ? LabelCompositions.deepCopy(preset.composition) : null);
		waypoint.clearLabelGlobals();
		waypoint.setLabelType(Waypoint.LabelType.STYLIST);
		waypoint.setDisplayMode(Waypoint.DisplayMode.BOTH);
	}

	private void loadFoldedGroupsForCurrentContext() {
		foldedGroupIds.clear();
		Set<String> saved = wWaypointsClient.getFoldedGroupIdsForCurrentContext();
		if (saved != null) {
			foldedGroupIds.addAll(saved);
		}
	}

	private void persistFoldedGroupsForCurrentContext() {
		wWaypointsClient.setFoldedGroupIdsForCurrentContext(new HashSet<>(foldedGroupIds));
	}

	private void loadFoldedFoldersForCurrentContext() {
		foldedFolderIds.clear();
		Set<String> saved = wWaypointsClient.getFoldedFolderIdsForCurrentContext();
		if (saved != null) {
			foldedFolderIds.addAll(saved);
		}
	}

	private void persistFoldedFoldersForCurrentContext() {
		wWaypointsClient.setFoldedFolderIdsForCurrentContext(new HashSet<>(foldedFolderIds));
	}

	private float getFolderAnimProgress(String folderId) {
		if (folderId == null) {
			return 1.0f;
		}
		Float p = folderAnimProgress.get(folderId);
		if (p != null) {
			return p;
		}
		return foldedFolderIds.contains(folderId) ? 0.0f : 1.0f;
	}

	private float getGroupAnimProgress(String groupId) {
		if (groupId == null) {
			return 1.0f;
		}
		Float p = groupAnimProgress.get(groupId);
		if (p != null) {
			return p;
		}
		return foldedGroupIds.contains(groupId) ? 0.0f : 1.0f;
	}

	private static float easeOutCubic(float t) {
		t = Mth.clamp(t, 0.0f, 1.0f);
		float inv = 1.0f - t;
		return 1.0f - inv * inv * inv;
	}

	private static float easeInCubic(float t) {
		t = Mth.clamp(t, 0.0f, 1.0f);
		return t * t * t;
	}

	private float getFolderAnimProgressEased(String folderId) {
		float raw = getFolderAnimProgress(folderId);
		Boolean target = folderAnimTargets.get(folderId);
		if (target == null) {
			return raw;
		}
		return target ? easeOutCubic(raw) : easeInCubic(raw);
	}

	private float getGroupAnimProgressEased(String groupId) {
		float raw = getGroupAnimProgress(groupId);
		Boolean target = groupAnimTargets.get(groupId);
		if (target == null) {
			return raw;
		}
		return target ? easeOutCubic(raw) : easeInCubic(raw);
	}

	private float getEntryAnimProgress(ListEntry entry) {
		if (!UiAnimations.enabled()) {
			return 1.0f;
		}
		if (entry == null) {
			return 1.0f;
		}
		float progress = 1.0f;
		if (entry.folderId != null && !entry.folderHeader) {
			progress = Math.min(progress, getFolderAnimProgressEased(entry.folderId));
		}
		if (entry.groupId != null && !entry.groupHeader) {
			progress = Math.min(progress, getGroupAnimProgressEased(entry.groupId));
		}
		return progress;
	}

	private void setFolderAnimTarget(String folderId, boolean open) {
		if (folderId == null) {
			return;
		}
		folderAnimTargets.put(folderId, open);
		if (!folderAnimProgress.containsKey(folderId)) {
			folderAnimProgress.put(folderId, open ? 0.0f : 1.0f);
		}
	}

	private void setGroupAnimTarget(String groupId, boolean open) {
		if (groupId == null) {
			return;
		}
		groupAnimTargets.put(groupId, open);
		if (!groupAnimProgress.containsKey(groupId)) {
			groupAnimProgress.put(groupId, open ? 0.0f : 1.0f);
		}
	}

	private void updateFoldAnimations() {
		if (!UiAnimations.enabled()) {
			for (String id : new ArrayList<>(folderAnimTargets.keySet())) {
				Boolean open = folderAnimTargets.get(id);
				if (Boolean.FALSE.equals(open)) {
					foldedFolderIds.add(id);
					closingFolderIds.remove(id);
					persistFoldedFoldersForCurrentContext();
				}
				folderAnimProgress.remove(id);
			}
			for (String id : new ArrayList<>(groupAnimTargets.keySet())) {
				Boolean open = groupAnimTargets.get(id);
				if (Boolean.FALSE.equals(open)) {
					foldedGroupIds.add(id);
					closingGroupIds.remove(id);
				}
				groupAnimProgress.remove(id);
			}
			if (!folderAnimTargets.isEmpty() || !groupAnimTargets.isEmpty()) {
				foldAnimationRebuildPending = true;
			}
			folderAnimTargets.clear();
			groupAnimTargets.clear();
			clearFolderToggleAnimationTracking();
			lastFoldAnimUpdateMs = System.currentTimeMillis();
			return;
		}
		long now = System.currentTimeMillis();
		if (lastFoldAnimUpdateMs == 0L) {
			lastFoldAnimUpdateMs = now;
			return;
		}
		long elapsed = now - lastFoldAnimUpdateMs;
		if (elapsed <= 0L) {
			return;
		}
		lastFoldAnimUpdateMs = now;
		float step = Math.min(1.0f, elapsed / 140.0f);
		if (!folderAnimTargets.isEmpty()) {
			List<String> ids = new ArrayList<>(folderAnimTargets.keySet());
			for (String id : ids) {
				Boolean open = folderAnimTargets.get(id);
				if (open == null) {
					folderAnimTargets.remove(id);
					continue;
				}
				float p = folderAnimProgress.getOrDefault(id, open ? 0.0f : 1.0f);
				p += (open ? 1.0f : -1.0f) * step;
				p = Mth.clamp(p, 0.0f, 1.0f);
				folderAnimProgress.put(id, p);
				if ((open && p >= 1.0f) || (!open && p <= 0.0f)) {
					folderAnimTargets.remove(id);
					if (!open) {
						if (closingFolderIds.remove(id)) {
							foldedFolderIds.add(id);
							persistFoldedFoldersForCurrentContext();
							foldAnimationRebuildPending = true;
						}
						folderAnimProgress.remove(id);
					}
				}
			}
		}
		if (!groupAnimTargets.isEmpty()) {
			List<String> ids = new ArrayList<>(groupAnimTargets.keySet());
			for (String id : ids) {
				Boolean open = groupAnimTargets.get(id);
				if (open == null) {
					groupAnimTargets.remove(id);
					continue;
				}
				float p = groupAnimProgress.getOrDefault(id, open ? 0.0f : 1.0f);
				p += (open ? 1.0f : -1.0f) * step;
				p = Mth.clamp(p, 0.0f, 1.0f);
				groupAnimProgress.put(id, p);
				if ((open && p >= 1.0f) || (!open && p <= 0.0f)) {
					groupAnimTargets.remove(id);
					if (!open) {
						if (closingGroupIds.remove(id)) {
							foldedGroupIds.add(id);
							persistFoldedGroupsForCurrentContext();
							foldAnimationRebuildPending = true;
						}
						groupAnimProgress.remove(id);
					}
				}
			}
		}
	}

	private void ensureLayoutCache() {
		int count = listEntries.size();
		if (count == 0) {
			layoutRowTops = null;
			layoutRowClipTops = null;
			layoutRowClipBottoms = null;
			layoutRowReveal = null;
			layoutContentHeight = 0.0;
			return;
		}
		if (layoutRowTops == null || layoutRowTops.length != count) {
			layoutRowTops = new double[count];
			layoutRowClipTops = new double[count];
			layoutRowClipBottoms = new double[count];
			layoutRowReveal = new float[count];
		}

		int[] headerChildCounts = new int[count];
		java.util.ArrayDeque<Integer> countStack = new java.util.ArrayDeque<>();
		for (int i = 0; i < count; i++) {
			ListEntry entry = listEntries.get(i);
			if (entry == null) {
				continue;
			}
			while (!countStack.isEmpty()) {
				int topIdx = countStack.peek();
				ListEntry topEntry = listEntries.get(topIdx);
				if (topEntry == null || entry.indent <= topEntry.indent) {
					countStack.pop();
					continue;
				}
				break;
			}
			for (int idx : countStack) {
				headerChildCounts[idx]++;
			}
			if (entry.folderHeader || entry.groupHeader) {
				countStack.push(i);
			}
		}

		java.util.Map<String, Integer> folderIndex = new java.util.HashMap<>();
		java.util.Map<String, Integer> groupIndex = new java.util.HashMap<>();
		int[] stackIndent = new int[count];
		double[] stackCollapseOffset = new double[count];
		double[] stackEffectiveTop = new double[count];
		double[] stackEffectiveBottom = new double[count];
		int[] stackRemainingChildren = new int[count];
		int stackSize = 0;
		double y = listTop - listScroll;
		double offset = 0.0;
		double listClipTop = listTop;
		double listClipBottom = listTop + listHeight;
		float staggerStep = 0.07f;

		for (int i = 0; i < count; i++) {
			ListEntry entry = listEntries.get(i);
			if (entry == null) {
				double clipTop = stackSize == 0 ? listClipTop : Math.max(listClipTop, stackEffectiveTop[stackSize - 1]);
				double clipBottom = stackSize == 0 ? listClipBottom : Math.min(listClipBottom, stackEffectiveBottom[stackSize - 1]);
				layoutRowTops[i] = y - offset;
				layoutRowClipTops[i] = clipTop;
				layoutRowClipBottoms[i] = clipBottom;
				layoutRowReveal[i] = 1.0f;
				y += listSpacing;
				continue;
			}

			while (stackSize > 0 && entry.indent <= stackIndent[stackSize - 1]) {
				stackSize--;
				offset += stackCollapseOffset[stackSize];
			}

			double clipTop = stackSize == 0 ? listClipTop : Math.max(listClipTop, stackEffectiveTop[stackSize - 1]);
			double clipBottom = stackSize == 0 ? listClipBottom : Math.min(listClipBottom, stackEffectiveBottom[stackSize - 1]);

			layoutRowTops[i] = y - offset;
			layoutRowClipTops[i] = clipTop;
			layoutRowClipBottoms[i] = clipBottom;

			float baseProgress = getEntryAnimProgress(entry);
			float reveal = 1.0f;
			if (!entry.folderHeader && !entry.groupHeader) {
				int idx = 0;
				if (entry.groupId != null) {
					idx = groupIndex.getOrDefault(entry.groupId, 0);
					groupIndex.put(entry.groupId, idx + 1);
				} else if (entry.folderId != null) {
					idx = folderIndex.getOrDefault(entry.folderId, 0);
					folderIndex.put(entry.folderId, idx + 1);
				}
				float start = idx * staggerStep;
				float denom = Math.max(0.001f, 1.0f - start);
				reveal = Mth.clamp((baseProgress - start) / denom, 0.0f, 1.0f);
			}
			layoutRowReveal[i] = reveal;

			for (int j = 0; j < stackSize; j++) {
				stackRemainingChildren[j]--;
			}

			if (entry.waypoint != null && (entry.folderHeader || entry.groupHeader)) {
				int childCount = headerChildCounts[i];
				if (childCount > 0) {
					String id = entry.waypoint.getId();
					float progress = entry.folderHeader ? getFolderAnimProgressEased(id) : getGroupAnimProgressEased(id);
					progress = Mth.clamp(progress, 0.0f, 1.0f);
					if (progress < 1.0f && stackSize == 0) {
						double fullHeight = childCount * listSpacing;
						double childTop = layoutRowTops[i] + listSpacing;
						double childBottom = childTop + (double) progress * fullHeight;
						double effectiveTop = Math.max(clipTop, childTop);
						double effectiveBottom = Math.min(clipBottom, childBottom);
						double collapseOffset = (1.0 - progress) * fullHeight;
						stackIndent[stackSize] = entry.indent;
						stackCollapseOffset[stackSize] = collapseOffset;
						stackEffectiveTop[stackSize] = effectiveTop;
						stackEffectiveBottom[stackSize] = effectiveBottom;
						stackRemainingChildren[stackSize] = childCount;
						stackSize++;
					}
				}
			}

			while (stackSize > 0 && stackRemainingChildren[stackSize - 1] <= 0) {
				stackSize--;
				offset += stackCollapseOffset[stackSize];
			}

			y += listSpacing;
		}

		layoutContentHeight = Math.max(0.0, (count * listSpacing) - listRowGap - offset);
	}

	private WaypointMenuNavigation.State nav() {
		if (navState == null) {
			navState = wWaypointsClient.getWaypointMenuNavigationForCurrentContext();
		}
		return navState;
	}

	private void updateBackButtonState() {
		if (backButton != null) {
			WaypointMenuNavigation.State n = nav();
			backButton.active = n != null && n.canGoBack();
		}
	}

	private boolean isRootScope() {
		WaypointMenuNavigation.State n = nav();
		return n == null || n.activeType() == WaypointMenuNavigation.ScopeType.ROOT;
	}

	private String activeFolderId() {
		WaypointMenuNavigation.State n = nav();
		if (n == null || n.activeType() != WaypointMenuNavigation.ScopeType.FOLDER) {
			return null;
		}
		return n.activeId();
	}

	private boolean folderHasGroups(String folderId) {
		if (folderId == null) {
			return false;
		}
		FolderData data = wWaypointsClient.waypointManager.getFolderData(folderId);
		if (data == null) {
			return false;
		}
		for (String memberId : data.getMemberIds()) {
			if (memberId == null) continue;
			Waypoint member = wWaypointsClient.waypointManager.getById(memberId);
			if (member == null || member.getType() != Waypoint.Type.GROUP) {
				continue;
			}
			if (isHiddenInList(member)) {
				continue;
			}
			return true;
		}
		return false;
	}

	private boolean isFolderScopeWithGroups() {
		String folderId = activeFolderId();
		return folderId != null && folderHasGroups(folderId);
	}

	private boolean isContainerScope() {
		WaypointMenuNavigation.State n = nav();
		if (n == null) {
			return false;
		}
		WaypointMenuNavigation.ScopeType type = n.activeType();
		return type == WaypointMenuNavigation.ScopeType.FOLDER || type == WaypointMenuNavigation.ScopeType.GROUP;
	}

	private boolean anyFolderOpen() {
		for (Waypoint waypoint : wWaypointsClient.waypointManager.getWaypoints()) {
			if (waypoint == null || waypoint.getType() != Waypoint.Type.FOLDER) {
				continue;
			}
			if (isHiddenInList(waypoint)) {
				continue;
			}
			if (!foldedFolderIds.contains(waypoint.getId()) || closingFolderIds.contains(waypoint.getId())) {
				return true;
			}
		}
		return false;
	}

	private void collectGroupAndSubgroups(String groupId, java.util.Set<String> out, java.util.Set<String> visiting) {
		if (groupId == null || out == null || visiting == null) {
			return;
		}
		if (!visiting.add(groupId)) {
			return;
		}
		Waypoint group = wWaypointsClient.waypointManager.getById(groupId);
		if (group == null || group.getType() != Waypoint.Type.GROUP) {
			return;
		}
		if (isHiddenInList(group)) {
			return;
		}
		out.add(groupId);
		GroupData data = wWaypointsClient.waypointManager.getGroupData(groupId);
		if (data == null) {
			return;
		}
		for (String memberId : data.getMemberIds()) {
			if (memberId == null) continue;
			Waypoint member = wWaypointsClient.waypointManager.getById(memberId);
			if (member == null || member.getType() != Waypoint.Type.GROUP) {
				continue;
			}
			collectGroupAndSubgroups(member.getId(), out, visiting);
		}
	}

	private java.util.Set<String> collectAllGroupIds() {
		java.util.Set<String> out = new java.util.HashSet<>();
		java.util.Set<String> visiting = new java.util.HashSet<>();
		for (Waypoint waypoint : wWaypointsClient.waypointManager.getWaypoints()) {
			if (waypoint == null || waypoint.getType() != Waypoint.Type.GROUP) {
				continue;
			}
			collectGroupAndSubgroups(waypoint.getId(), out, visiting);
		}
		return out;
	}

	private java.util.Set<String> collectGroupIdsInFolder(String folderId) {
		java.util.Set<String> out = new java.util.HashSet<>();
		if (folderId == null) {
			return out;
		}
		FolderData data = wWaypointsClient.waypointManager.getFolderData(folderId);
		if (data == null) {
			return out;
		}
		java.util.Set<String> visiting = new java.util.HashSet<>();
		for (String memberId : data.getMemberIds()) {
			if (memberId == null) continue;
			Waypoint member = wWaypointsClient.waypointManager.getById(memberId);
			if (member == null || member.getType() != Waypoint.Type.GROUP) {
				continue;
			}
			collectGroupAndSubgroups(member.getId(), out, visiting);
		}
		return out;
	}

	private boolean isBackDropTarget(double mouseX, double mouseY) {
		if (backButton == null || !backButton.visible || !backButton.active) {
			return false;
		}
		WaypointMenuNavigation.State n = nav();
		if (n == null || !n.canGoBack()) {
			return false;
		}
		return isMouseOverRect(mouseX, mouseY, backButton.getX(), backButton.getY(), backButton.getWidth(), backButton.getHeight());
	}

	private boolean isEmptyListSpaceDrop(double mouseX, double mouseY) {
		if (!isMouseOverList(mouseX, mouseY)) {
			return false;
		}
		if (listEntries.isEmpty()) {
			return true;
		}
		int lastIdx = listEntries.size() - 1;
		int lastBottom = rowTopForIndex(lastIdx) + listRowHeight;
		return mouseY > lastBottom;
	}

	private int folderTopDropZonePx() {
		return Math.min(22, Math.max(14, listRowHeight / 2));
	}

	private boolean isMouseOverListExtendedTop(double mouseX, double mouseY, int extraTopPx) {
		return mouseX >= listLeft && mouseX <= listLeft + listWidth
			&& mouseY >= listTop - extraTopPx && mouseY <= listTop + listHeight;
	}

	private List<Integer> folderIndicesInList() {
		if (listEntries.isEmpty()) {
			return List.of();
		}
		List<Integer> out = new ArrayList<>();
		for (int i = 0; i < listEntries.size(); i++) {
			ListEntry entry = listEntries.get(i);
			if (entry != null && entry.folderHeader) {
				out.add(i);
			}
		}
		return out;
	}

	private boolean isMouseInFolderSection(double mouseY, List<Integer> folderIndices) {
		if (folderIndices == null || folderIndices.isEmpty()) {
			return false;
		}
		int firstIdx = folderIndices.getFirst();
		int lastIdx = folderIndices.getLast();
		int top = rowTopForIndex(firstIdx);
		int bottom = rowTopForIndex(lastIdx) + listRowHeight;
		return mouseY >= top && mouseY <= bottom;
	}

	private DropTarget resolveNearestFolderDropTarget(double mouseY, List<Integer> folderIndices) {
		if (folderIndices == null || folderIndices.isEmpty()) {
			return null;
		}
		int bestIdx = folderIndices.getFirst();
		double bestDist = Double.POSITIVE_INFINITY;
		for (int idx : folderIndices) {
			int rowY = rowTopForIndex(idx);
			double center = rowY + (listRowHeight / 2.0);
			double dist = Math.abs(mouseY - center);
			if (dist < bestDist) {
				bestDist = dist;
				bestIdx = idx;
			}
		}
		return new DropTarget(listEntries.get(bestIdx), false);
	}

	private String lastRootAnchorId(java.util.Set<String> movingIds) {
		String anchorId = null;
		for (Waypoint waypoint : wWaypointsClient.waypointManager.getWaypoints()) {
			if (waypoint == null) continue;
			String id = waypoint.getId();
			if (id == null || (movingIds != null && movingIds.contains(id))) {
				continue;
			}
			if (wWaypointsClient.waypointManager.getGroupIdForWaypoint(id) != null) {
				continue;
			}
			if (wWaypointsClient.waypointManager.getFolderIdForWaypoint(id) != null) {
				continue;
			}
			anchorId = id;
		}
		return anchorId;
	}

	private String lastFolderAnchorId(String folderId, java.util.Set<String> movingIds) {
		if (folderId == null) {
			return null;
		}
		FolderData data = wWaypointsClient.waypointManager.getFolderData(folderId);
		if (data == null) {
			return null;
		}
		String anchorId = null;
		for (String memberId : data.getMemberIds()) {
			if (memberId == null) continue;
			if (movingIds != null && movingIds.contains(memberId)) {
				continue;
			}
			anchorId = memberId;
		}
		return anchorId;
	}

	private boolean anyGroupOpenInFolder(String folderId) {
		if (folderId == null) {
			return false;
		}
		FolderData data = wWaypointsClient.waypointManager.getFolderData(folderId);
		if (data == null) {
			return false;
		}
		for (String memberId : data.getMemberIds()) {
			if (memberId == null) continue;
			Waypoint member = wWaypointsClient.waypointManager.getById(memberId);
			if (member == null || member.getType() != Waypoint.Type.GROUP) {
				continue;
			}
			if (isHiddenInList(member)) {
				continue;
			}
			if (!foldedGroupIds.contains(member.getId()) || closingGroupIds.contains(member.getId())) {
				return true;
			}
		}
		return false;
	}

	private boolean anyGroupOpen() {
		for (String id : collectAllGroupIds()) {
			if (!foldedGroupIds.contains(id) || closingGroupIds.contains(id)) {
				return true;
			}
		}
		return false;
	}

	private boolean isFolderToggleOpen() {
		if (isRootScope()) {
			return anyFolderOpen() || anyGroupOpen();
		}
		String folderId = activeFolderId();
		return anyGroupOpenInFolder(folderId);
	}

	private String currentSearchQuery() {
		if (searchBox == null) {
			return "";
		}
		String query = searchBox.getValue();
		return query == null ? "" : query.trim();
	}

	private boolean isSearchActive() {
		return !currentSearchQuery().isEmpty();
	}

	private void updateFolderToggleButtonState() {
		if (folderToggleButton == null) {
			return;
		}
		boolean show = isRootScope() || isFolderScopeWithGroups();
		boolean active = show && !isSearchActive();
		folderToggleButton.visible = show;
		folderToggleButton.active = active;
		updateHeaderLayoutForFolderToggle();
	}

	private void updateHeaderLayoutForFolderToggle() {
		if (backButton == null || searchBox == null || dimensionButton == null || folderToggleButton == null) {
			return;
		}
		int dimGap = UiScale.s(6, uiScale, 3);
		int backW = backButton.getWidth();
		int backGap = dimGap;
		int folderToggleW = folderToggleButton.getWidth();
		int folderToggleGap = dimGap;
		int dimW = dimensionButton.getWidth();
		boolean showFolderToggle = isRootScope() || isFolderScopeWithGroups();
		int extra = showFolderToggle ? (folderToggleW + folderToggleGap) : 0;
		int searchX = listLeft + backW + backGap + extra;
		int searchW = listWidth - backW - backGap - extra - dimW - dimGap;
		searchW = Math.max(40, searchW);
		searchBox.setX(searchX);
		searchBox.setWidth(searchW);
		dimensionButton.setX(searchX + searchW + dimGap);
	}

	private void toggleAllFoldersFolded() {
		if (isSearchActive()) {
			return;
		}
		if (!isRootScope() && !isFolderScopeWithGroups()) {
			return;
		}
		if (!isRootScope()) {
			toggleAllGroupsFoldedInFolder(activeFolderId());
			return;
		}
		java.util.Set<String> folderIds = new java.util.HashSet<>();
		for (Waypoint waypoint : wWaypointsClient.waypointManager.getWaypoints()) {
			if (waypoint == null || waypoint.getType() != Waypoint.Type.FOLDER) {
				continue;
			}
			if (isHiddenInList(waypoint)) {
				continue;
			}
			folderIds.add(waypoint.getId());
		}
		java.util.Set<String> groupIds = collectAllGroupIds();
		if (folderIds.isEmpty() && groupIds.isEmpty()) {
			return;
		}
		boolean closingAll = anyFolderOpen() || anyGroupOpen();
		java.util.Set<String> animatedFolderIds = new java.util.HashSet<>();
		java.util.Set<String> animatedGroupIds = new java.util.HashSet<>();
		if (closingAll) {
			for (String id : folderIds) {
				if (!foldedFolderIds.contains(id) || closingFolderIds.contains(id)) {
					closingFolderIds.add(id);
					setFolderAnimTarget(id, false);
					animatedFolderIds.add(id);
				}
			}
			for (String id : groupIds) {
				if (!foldedGroupIds.contains(id) || closingGroupIds.contains(id)) {
					closingGroupIds.add(id);
					setGroupAnimTarget(id, false);
					animatedGroupIds.add(id);
				}
			}
		} else {
			foldedFolderIds.removeAll(folderIds);
			closingFolderIds.removeAll(folderIds);
			for (String id : folderIds) {
				setFolderAnimTarget(id, true);
				animatedFolderIds.add(id);
			}
			persistFoldedFoldersForCurrentContext();
			foldedGroupIds.removeAll(groupIds);
			closingGroupIds.removeAll(groupIds);
			for (String id : groupIds) {
				setGroupAnimTarget(id, true);
				animatedGroupIds.add(id);
			}
			persistFoldedGroupsForCurrentContext();
			applySearchFilter();
			rebuildList();
			updateActionButtons();
		}
		setFolderToggleAnimationTracking(animatedFolderIds, animatedGroupIds, !closingAll);
		wWaypointsClient.saveWaypoints();
	}

	private void toggleAllGroupsFoldedInFolder(String folderId) {
		if (folderId == null) {
			return;
		}
		FolderData data = wWaypointsClient.waypointManager.getFolderData(folderId);
		if (data == null) {
			return;
		}
		java.util.Set<String> groupIds = collectGroupIdsInFolder(folderId);
		if (groupIds.isEmpty()) {
			return;
		}
		boolean closingAll = anyGroupOpenInFolder(folderId);
		if (closingAll) {
			for (String id : groupIds) {
				if (!foldedGroupIds.contains(id) || closingGroupIds.contains(id)) {
					closingGroupIds.add(id);
					setGroupAnimTarget(id, false);
				}
			}
		} else {
			foldedGroupIds.removeAll(groupIds);
			closingGroupIds.removeAll(groupIds);
			for (String id : groupIds) {
				setGroupAnimTarget(id, true);
			}
			persistFoldedGroupsForCurrentContext();
			applySearchFilter();
			rebuildList();
			updateActionButtons();
		}
		wWaypointsClient.saveWaypoints();
	}

	private void onNavigationChanged() {
		contextMenuOpen = false;
		draggingActive = false;
		draggingEntry = null;
		marqueeActive = false;
		marqueeDragging = false;
		pendingListBlankClick = false;
		listScroll = 0.0;
		folderAnimProgress.clear();
		folderAnimTargets.clear();
		groupAnimProgress.clear();
		groupAnimTargets.clear();
		lastFoldAnimUpdateMs = 0L;

		WaypointMenuNavigation.State n = nav();
		Waypoint priorSelected = selected;
		boolean clearedSelection = false;
		if (selected != null && (n == null || !n.allowsWaypoint(wWaypointsClient.waypointManager, selected.getId()))) {
			clearMultiSelection();
			selected = null;
			selectedSnapshot = null;
			dirty = false;
			clearedSelection = true;
		}
		// If we navigated away from a folder/group row, don't leak its name into create mode.
		if (clearedSelection && priorSelected != null && (priorSelected.getType() == Waypoint.Type.FOLDER || priorSelected.getType() == Waypoint.Type.GROUP)) {
			enterCreateMode(true);
		}
		updateBackButtonState();
		updateFolderToggleButtonState();
		applySearchFilter();
		rebuildList();
		updateActionButtons();
		requestRefresh();
	}

	private void goBackNavigation() {
		WaypointMenuNavigation.State n = nav();
		if (n == null || !n.canGoBack()) {
			return;
		}
		n.goBack();
		wWaypointsClient.saveWaypoints();
		onNavigationChanged();
	}

	private void enterFolder(String folderId) {
		WaypointMenuNavigation.State n = nav();
		n.enterFolder(folderId, wWaypointsClient.waypointManager);
		wWaypointsClient.saveWaypoints();
		onNavigationChanged();
	}

	private void enterGroup(String groupId) {
		WaypointMenuNavigation.State n = nav();
		n.enterGroup(groupId, wWaypointsClient.waypointManager);
		wWaypointsClient.saveWaypoints();
		onNavigationChanged();
	}

	private void enterItem(String itemId) {
		WaypointMenuNavigation.State n = nav();
		n.enterItem(itemId, wWaypointsClient.waypointManager);
		wWaypointsClient.saveWaypoints();
		Waypoint wp = itemId != null ? wWaypointsClient.waypointManager.getById(itemId) : null;
		if (wp != null) {
			selectWaypoint(wp);
		}
		onNavigationChanged();
	}

	private boolean isOverFoldControl(ListEntry entry, double mouseX) {
		if (entry == null || entry.waypoint == null) {
			return false;
		}
		if (!entry.groupHeader && !entry.folderHeader) {
			return false;
		}
		int indentPixels = entry.indent * 14;
		int foldX0 = listLeft + listInnerPadding + indentPixels;
		int foldW = entry.folderHeader ? FOLDER_FOLD_BUTTON_W : GROUP_FOLD_BUTTON_W;
		return mouseX >= foldX0 && mouseX <= foldX0 + foldW;
	}

	private boolean handleListEntryDoubleClick(ListEntry entry) {
		if (entry == null || entry.waypoint == null) {
			return false;
		}
		Waypoint wp = entry.waypoint;
		if (wp.getType() == Waypoint.Type.FOLDER && entry.folderHeader) {
			if (foldedFolderIds.remove(wp.getId())) {
				setFolderAnimTarget(wp.getId(), true);
				persistFoldedFoldersForCurrentContext();
			}
			enterFolder(wp.getId());
			return true;
		}
		if (wp.getType() == Waypoint.Type.GROUP && entry.groupHeader) {
			if (foldedGroupIds.remove(wp.getId())) {
				setGroupAnimTarget(wp.getId(), true);
				persistFoldedGroupsForCurrentContext();
			}
			enterGroup(wp.getId());
			return true;
		}
		if (wp.getType() == Waypoint.Type.NORMAL || wp.getType() == Waypoint.Type.CLUMP) {
			enterItem(wp.getId());
			return true;
		}
		return false;
	}

	private String navigationCrumbText() {
		WaypointMenuNavigation.State n = nav();
		if (n == null || n.stack().isEmpty()) {
			return "All Waypoints";
		}
		StringBuilder sb = new StringBuilder("All Waypoints");
		for (WaypointMenuNavigation.Entry e : n.stack()) {
			if (e == null || e.id() == null) continue;
			Waypoint wp = wWaypointsClient.waypointManager.getById(e.id());
			String label = null;
			if (wp != null) {
				label = wp.getName() != null ? wp.getName().trim() : "";
				if (label.isBlank()) {
					if (wp.getType() == Waypoint.Type.NORMAL || wp.getType() == Waypoint.Type.CLUMP) {
						label = "(" + wp.getX() + ", " + wp.getY() + ", " + wp.getZ() + ")";
					} else if (wp.getType() == Waypoint.Type.FOLDER) {
						label = "Folder";
					} else if (wp.getType() == Waypoint.Type.GROUP) {
						label = "Group";
					} else {
						label = e.type().name();
					}
				}
			}
			if (label == null || label.isBlank()) {
				label = e.type().name();
			}
			sb.append(" > ").append(label);
		}
		return sb.toString();
	}

	private void maybeAddWaypointToActiveScope(Waypoint waypoint) {
		if (waypoint == null || waypoint.getId() == null) {
			return;
		}
		WaypointMenuNavigation.State n = nav();
		if (n == null) {
			return;
		}
		String folderId = null;
		String groupId = null;
		WaypointMenuNavigation.ScopeType type = n.activeType();
		if (type == WaypointMenuNavigation.ScopeType.FOLDER) {
			folderId = n.activeId();
		} else if (type == WaypointMenuNavigation.ScopeType.GROUP) {
			groupId = n.activeId();
		} else if (type == WaypointMenuNavigation.ScopeType.ITEM) {
			List<WaypointMenuNavigation.Entry> stack = n.stack();
			if (stack.size() >= 2) {
				WaypointMenuNavigation.Entry parent = stack.get(stack.size() - 2);
				if (parent != null && parent.type() == WaypointMenuNavigation.ScopeType.GROUP) {
					groupId = parent.id();
				} else if (parent != null && parent.type() == WaypointMenuNavigation.ScopeType.FOLDER) {
					folderId = parent.id();
				}
			}
		}
		if (folderId == null && groupId == null && passiveSelectedId != null) {
			Waypoint passive = wWaypointsClient.waypointManager.getById(passiveSelectedId);
			if (passive != null && passive.getType() == Waypoint.Type.FOLDER) {
				folderId = passive.getId();
			}
		}
		if (groupId != null) {
			Waypoint group = wWaypointsClient.waypointManager.getById(groupId);
			if (group != null && group.getType() == Waypoint.Type.GROUP) {
				wWaypointsClient.waypointManager.addMemberToGroup(group, waypoint);
			}
			return;
		}
		if (folderId != null) {
			Waypoint folder = wWaypointsClient.waypointManager.getById(folderId);
			if (folder != null && folder.getType() == Waypoint.Type.FOLDER) {
				wWaypointsClient.waypointManager.addMemberToFolder(folder, waypoint);
			}
		}
	}

	private boolean maybeExitDeathsFolderAfterWaypointCreated(Waypoint created) {
		if (created == null || created.isDeathWaypoint()) {
			return false;
		}
		WaypointMenuNavigation.State n = nav();
		if (n == null || n.activeType() != WaypointMenuNavigation.ScopeType.FOLDER) {
			return false;
		}
		String folderId = n.activeId();
		if (!isDeathsFolderId(folderId)) {
			return false;
		}
		n.resetToRoot();
		return true;
	}

	private boolean maybeNavigateToContainerAfterWaypointCreated(Waypoint created) {
		if (created == null) {
			return false;
		}
		WaypointMenuNavigation.State n = nav();
		if (n == null || n.activeType() != WaypointMenuNavigation.ScopeType.ITEM) {
			return false;
		}

		List<WaypointMenuNavigation.Entry> before = new ArrayList<>(n.stack());

		String createdId = created.getId();
		String groupId = createdId != null ? wWaypointsClient.waypointManager.getGroupIdForWaypoint(createdId) : null;
		if (groupId != null) {
			n.enterGroup(groupId, wWaypointsClient.waypointManager);
		} else {
			String folderId = createdId != null ? wWaypointsClient.waypointManager.getFolderIdForWaypoint(createdId) : null;
			if (folderId != null) {
				n.enterFolder(folderId, wWaypointsClient.waypointManager);
			} else if (n.canGoBack()) {
				n.goBack();
			} else {
				n.resetToRoot();
			}
		}
		return !before.equals(n.stack());
	}

	void prepareResumeAfterChild(boolean createMode, String selectedId) {
		this.resumeCreateMode = createMode;
		this.resumeSelectedId = selectedId;
	}

	private static float computeMenuScreenScale(Minecraft mc, ModConfig cfg, int actualW, int actualH) {
		float baseScale = UiScale.menuScaleFactor(mc, cfg);
		if (actualW <= 0 || actualH <= 0 || mc == null || mc.getWindow() == null) {
			return baseScale;
		}

		double actualGuiScale = mc.getWindow().getGuiScale();
		float desiredGuiScale = cfg != null && cfg.ignoreMinecraftGuiScale
			? Math.round(cfg.waypointMenuGuiScale)
			: (float) actualGuiScale;
		desiredGuiScale = Mth.clamp(desiredGuiScale, 1.0f, 5.0f);

		float comfortableFit = Math.min(actualW / 980.0f, actualH / 620.0f);
		float minimumLayoutFit = Math.min(actualW / 760.0f, actualH / 420.0f);
		float fitScale = comfortableFit;
		if (desiredGuiScale > 2.0f) {
			float t = Mth.clamp((desiredGuiScale - 2.0f) / 3.0f, 0.0f, 1.0f);
			fitScale = Mth.lerp(t, comfortableFit, Math.max(comfortableFit, minimumLayoutFit));
		}

		float scale = Mth.clamp(Math.min(baseScale, fitScale), 0.25f, baseScale);
		if (actualGuiScale > 0.0) {
			float snapped = (float) (Math.max(1, Math.round(scale * actualGuiScale)) / actualGuiScale);
			float allowedMax = Math.min(baseScale, fitScale);
			if (snapped <= allowedMax + 0.001f && Math.abs(snapped - scale) <= 0.08f) {
				scale = snapped;
			}
		}
		return scale;
	}

	@Override
	protected void init() {
		LOGGER.info("WaypointListScreen.init called - width: {}, height: {}", this.width, this.height);

		boolean prevInitialized = nameField != null;
		String prevSelectedId = selected != null ? selected.getId() : null;
		String prevName = prevInitialized && nameField != null ? nameField.getValue() : null;
		String prevX = prevInitialized && xField != null ? xField.getValue() : null;
		String prevY = prevInitialized && yField != null ? yField.getValue() : null;
		String prevZ = prevInitialized && zField != null ? zField.getValue() : null;
		float prevHue = currentHueDeg;
		float prevSat = currentSaturation;
		float prevVal = currentValue;

		this.clearWidgets();
		UiDropdown.closeAnyMenu();

		if (!prevInitialized) {
			loadUndoHistoryForCurrentContextIfNeeded();
		}

		Minecraft mc = Minecraft.getInstance();
		int actualW = mc.getWindow().getGuiScaledWidth();
		int actualH = mc.getWindow().getGuiScaledHeight();
		screenScale = computeMenuScreenScale(mc, wWaypointsClient.getConfig(), actualW, actualH);
		this.width = Math.max(1, Math.round(actualW / screenScale));
		this.height = Math.max(1, Math.round(actualH / screenScale));
		uiScale = 1.0f;
		listRowHeight = UiScale.s(LIST_ROW_HEIGHT, uiScale, 14);
		listRowGap = UiScale.s(LIST_ROW_GAP, uiScale, 2);
		listSpacing = listRowHeight + listRowGap;
		listInnerPadding = UiScale.s(LIST_INNER_PADDING, uiScale, 4);
		listScrollPadding = UiScale.s(LIST_SCROLL_PADDING, uiScale, 18);
		contextRowHeight = UiScale.s(CONTEXT_ROW_HEIGHT, uiScale, 12);
		contextPad = UiScale.s(CONTEXT_PAD, uiScale, 2);
		contextHpad = UiScale.s(CONTEXT_HPAD, uiScale, 4);

		int minDim = Math.min(this.width, this.height);
		int windowMargin = Math.max(8, Math.min(24, minDim / 18));
		windowWidth = Math.min(this.width - windowMargin * 2, 920);
		windowHeight = Math.min(this.height - windowMargin * 2, 560);
		windowLeft = (this.width - windowWidth) / 2;
		windowTop = (this.height - windowHeight) / 2;

		boolean compact = windowHeight < 420 || windowWidth < 720;
		int panelPadding = UiScale.s(compact ? 12 : 16, uiScale, 8);
		int headerHeight = UiScale.s(compact ? 16 : 18, uiScale, 12);
		int headerGap = UiScale.s(compact ? 6 : 8, uiScale, 4);
		int footerGap = UiScale.s(compact ? 6 : 8, uiScale, 4);

		listLeft = windowLeft + panelPadding;
		listWidth = Math.min(300, Math.max(260, (int) Math.round(windowWidth * 0.30)));
		detailsLeft = listLeft + listWidth + panelPadding;
		detailsWidth = windowLeft + windowWidth - panelPadding - detailsLeft;
		detailsTop = windowTop + panelPadding;

		initListHeaderControls(compact, detailsTop + headerHeight + headerGap);

		refreshNavigationStateAfterHeaderInit();

		sectionTitleY = Math.max(windowTop + UiScale.s(26, uiScale, 18), searchBox.getY() - UiScale.s(14, uiScale, 10));
		modeHintHeight = UiScale.s(compact ? 26 : 30, uiScale, 18);
		modeHintY = detailsTop + headerHeight + 2;

		int rowGap = UiScale.s(compact ? 4 : 6, uiScale, 3);
		listTop = searchBox.getY() + UiScale.s(28, uiScale, 20);
		int baseBtnH = UiScale.s(compact ? 18 : 20, uiScale, 14);
		int listControlsHeight = baseBtnH + rowGap;
		int availableListHeight = windowTop + windowHeight - panelPadding - footerGap - baseBtnH - UiScale.s(8, uiScale, 4) - listTop;
		listHeight = Math.max(0, availableListHeight);

		int fieldHeight = UiScale.s(compact ? 18 : 20, uiScale, 14);
		int detailsCardPad = UiScale.s(compact ? 10 : 12, uiScale, 8);
		int detailsCardTop = detailsTop + headerHeight + headerGap + modeHintHeight - UiScale.s(4, uiScale, 2);
		int y = detailsCardTop + detailsCardPad + this.font.lineHeight + UiScale.s(5, uiScale, 3);
		int coordGap = 10;
		int copyBtnW = UiScale.s(112, uiScale, 88);
		int nameW = Math.max(180, (int) Math.round(detailsWidth * 0.36));
		int coordWidth = Math.max(66, Math.min(92, (detailsWidth - detailsCardPad * 2 - nameW - copyBtnW - coordGap * 4) / 3));
		int nameX = detailsLeft + detailsCardPad;
		int xX = nameX + nameW + coordGap;
		int yX = xX + coordWidth + coordGap;
		int zX = yX + coordWidth + coordGap;
		int copyX = zX + coordWidth + coordGap;

		y = initPrimaryEditFields(y, nameX, nameW, xX, yX, zX, coordWidth, fieldHeight, detailsCardPad, rowGap, copyX, copyBtnW, baseBtnH);

		int btnH = baseBtnH;

		// Main edit cards.
		int pickerGap = 6;
		hsvHueWidth = 14;
		int opacityW = 14;
		int opacityGap = 4;
		int extrasW = pickerGap + hsvHueWidth + pickerGap + (opacityW * 2) + opacityGap;
		int preferredPicker = compact ? 76 : 88;
		int labelCardW = Math.max(240, (detailsWidth - 10) / 2);
		int blockCardW = Math.max(220, detailsWidth - labelCardW - 10);
		int labelCardX = detailsLeft;
		int blockCardX = detailsLeft + labelCardW + 10;
		int cardTop = y;
		int cardPad = UiScale.s(12, uiScale, 8);

		// Bottom anchors: Create/Delete row
		int closeY = windowTop + windowHeight - 30;
		int createY = closeY - rowGap - btnH;
		int deleteY = createY - rowGap - btnH;
		initEditCardGeometry(compact, rowGap, deleteY, preferredPicker, labelCardW, blockCardW, labelCardX, blockCardX, cardTop, cardPad, extrasW, pickerGap);

		initHiddenColorEditControls(btnH);

		int actionGap = 8;
		createButton = new UiButton(detailsLeft, createY, Math.max(0, detailsWidth), btnH, Component.literal("Create"), this::primaryAction, true, UiButton.Style.PRIMARY);
		addRenderableWidget(createButton);

		propertiesHeaderWidget = new SectionHeaderWidget(propertiesPanelLeft, propertiesPanelTop, Math.max(0, propertiesPanelWidth), 20, "Properties");
		addRenderableWidget(propertiesHeaderWidget);

		groupCollapseDistanceSlider = new RangedFloatSlider(propertiesPanelLeft, propertiesPanelTop, Math.max(0, propertiesPanelWidth), btnH,
			this::getSelectedGroupCollapseDistance,
			this::setSelectedGroupCollapseDistance,
			8.0f,
			128.0f,
			1.0f,
			this::groupCollapseDistanceLabel,
			wWaypointsClient.getConfig().groupCollapseDistance
		);
		groupCollapseDistanceSlider.setEmbeddedRow(true);
		addRenderableWidget(groupCollapseDistanceSlider);

		openClumpToggleButton = new ToggleRowWidget(propertiesPanelLeft, propertiesPanelTop, Math.max(0, propertiesPanelWidth), btnH, "Clump Edits", this::isCurrentClumpOpen, this::toggleOpenClump);
		addRenderableWidget(openClumpToggleButton);

		deleteOnArrivalToggleButton = new UiButton(propertiesPanelLeft, propertiesPanelTop, Math.max(0, propertiesPanelWidth), btnH, deleteOnArrivalLabel(), this::toggleDeleteOnArrival, true);
		addRenderableWidget(deleteOnArrivalToggleButton);

		initLabelPresetControls(btnH);

		initLabelIconControls(btnH);

		initLabelBehaviorControls(btnH);

		initBlockAndFullWidthControls(btnH);

		finishInitLayoutAndRestoreSelection(panelPadding, btnH, prevInitialized, prevSelectedId, prevName, prevX, prevY, prevZ, prevHue, prevSat, prevVal);
	}

	private void initListHeaderControls(boolean compact, int searchY) {
		int dimBtnW = UiScale.s(compact ? 112 : 124, uiScale, 92);
		int dimBtnH = UiScale.s(20, uiScale, 14);
		int dimGap = UiScale.s(6, uiScale, 3);
		int minSearchW = UiScale.s(compact ? 86 : 96, uiScale, 64);
		int minDimW = UiScale.s(compact ? 92 : 98, uiScale, 70);
		int dimW = dimBtnW;
		navState = wWaypointsClient.getWaypointMenuNavigationForCurrentContext();
		int backW = dimBtnH;
		int backGap = dimGap;
		int folderToggleW = dimBtnH;
		int folderToggleGap = dimGap;
		int searchW = listWidth - backW - backGap - folderToggleW - folderToggleGap - dimW - dimGap;
		if (searchW < minSearchW) {
			int deficit = minSearchW - searchW;
			int reduceDim = Math.min(deficit, Math.max(0, dimW - minDimW));
			dimW -= reduceDim;
			searchW = listWidth - backW - backGap - folderToggleW - folderToggleGap - dimW - dimGap;
			searchW = Math.max(40, searchW);
		}

		backButton = new UiButton(listLeft, searchY, backW, dimBtnH, Component.literal("←"), this::goBackNavigation, true);
		backButton.active = navState != null && navState.canGoBack();
		addRenderableWidget(backButton);

		folderToggleButton = new UiButton(listLeft + backW + backGap, searchY, folderToggleW, dimBtnH, Component.empty(), this::toggleAllFoldersFolded, true);
		addRenderableWidget(folderToggleButton);
		updateFolderToggleButtonState();

		int searchX = listLeft + backW + backGap + folderToggleW + folderToggleGap;
		searchBox = new EditBox(this.font, searchX, searchY, searchW, dimBtnH, Component.literal("Search"));
		searchBox.setHint(Component.literal("Search..."));
		searchBox.setResponder(query -> {
			applySearchFilter();
			rebuildList();
			updateFolderToggleButtonState();
		});
		addRenderableWidget(searchBox);

		menuDimension = DimensionOption.fromDimensionId(wWaypointsClient.getActiveDimensionId());
		dimensionButton = new UiDropdown<>(
			searchX + searchW + dimGap,
			searchY,
			dimW,
			dimBtnH,
			DimensionOption.valuesList(),
			menuDimension,
			v -> v != null ? v.label : "",
			v -> v != null ? v.icon : null,
			value -> {
				menuDimension = value != null ? value : DimensionOption.OVERWORLD;
				wWaypointsClient.setWaypointMenuDimensionOverride(menuDimension.dimensionId);
				contextMenuOpen = false;
				draggingActive = false;
				draggingEntry = null;
				marqueeActive = false;
				marqueeDragging = false;
				loadFoldedGroupsForCurrentContext();
				loadFoldedFoldersForCurrentContext();
				navState = wWaypointsClient.getWaypointMenuNavigationForCurrentContext();
				if (backButton != null) {
					backButton.active = navState != null && navState.canGoBack();
				}
				updateFolderToggleButtonState();
				listScroll = 0.0;
				detailsScroll = 0.0;
				clearMultiSelection();
				selected = null;
				selectedSnapshot = null;
				dirty = false;
				enterCreateMode(true);
				applySearchFilter();
				rebuildList();
				updateActionButtons();
			}
		);
		addRenderableWidget(dimensionButton);
		updateFolderToggleButtonState();
	}

	private void refreshNavigationStateAfterHeaderInit() {
		loadFoldedGroupsForCurrentContext();
		loadFoldedFoldersForCurrentContext();
		navState = wWaypointsClient.getWaypointMenuNavigationForCurrentContext();
		if (backButton != null) {
			backButton.active = navState != null && navState.canGoBack();
		}
		updateFolderToggleButtonState();
	}

	private void initFooterActionButtons(int panelPadding, int btnH) {
		UiButton cancelButton = new UiButton(
			windowLeft + windowWidth - panelPadding - 166,
			windowTop + windowHeight - 30,
			80,
			20,
			Component.literal("Delete"),
			this::deleteSelected,
			true,
			UiButton.Style.DANGER
		);
		addRenderableWidget(cancelButton);
		deleteButton = cancelButton;

		UiButton closeButton = new UiButton(
			windowLeft + windowWidth - panelPadding - 80,
			windowTop + windowHeight - 30,
			80,
			20,
			Component.literal("Cancel"),
			this::closeScreen,
			true
		);
		addRenderableWidget(closeButton);
		this.closeButton = closeButton;

		int listControlsY = listTop + listHeight + 8;
		clearUnlockedButton = new UiButton(listLeft, listControlsY, listWidth, btnH, Component.literal("Clear Unlocked"), () -> {
			if (this.minecraft == null) {
				return;
			}
			Component title = Component.literal("Clear unlocked waypoints?");
			Component desc = Component.literal("You can undo with Ctrl+Z.");
			ConfirmScreen confirm = new ConfirmScreen(confirmed -> {
				if (confirmed) {
					pushUndoState();
					wWaypointsClient.waypointManager.clearUnlocked();
					wWaypointsClient.saveWaypoints();
					enterCreateMode(true);
					applySearchFilter();
					rebuildList();
					updateActionButtons();
				}
				this.minecraft.setScreen(this);
			}, title, desc);
			this.minecraft.setScreen(confirm);
		}, true);
		addRenderableWidget(clearUnlockedButton);
	}

	private void initHiddenColorEditControls(int btnH) {
		colorEyedropperButton = new UiButton(hsvSquareX + 8 * (btnH + 5), hsvSquareY, 28, btnH, Component.literal("..."), () -> {
			if (isCurrentEditLocked()) {
				return;
			}
			if (colorPickerExpanded && colorPresetEditMode) {
				closeColorPresetEditor();
			}
			if (colorPickerExpanded && !colorPickerClosing) {
				closeExpandedColorPicker();
			} else {
				openExpandedColorPicker();
			}
			if (colorHexField != null && colorPickerExpanded) {
				syncHexFieldToCurrentColor();
				setFocused(colorHexField);
				colorHexField.setFocused(true);
				colorHexField.setHighlightPos(0);
				colorHexField.setCursorPosition(colorHexField.getValue().length());
			}
		}, true);
		colorEyedropperButton.visible = false;
		colorEyedropperButton.active = false;
		addRenderableWidget(colorEyedropperButton);

		colorHexField = new EditBox(this.font, hsvSquareX, hsvSquareY, 100, btnH, Component.literal("Hex Color"));
		colorHexField.setMaxLength(64);
		colorHexField.setFilter(HexColorText::isValidEdit);
		colorHexField.setValue(HexColorText.format(currentColorRgb));
		colorHexField.setResponder(this::applyHexColorIfValid);
		colorHexField.visible = false;
		colorHexField.active = false;
		addRenderableWidget(colorHexField);

		fillOpacityPercentField = new EditBox(this.font, hsvSquareX, hsvSquareY, 44, btnH, Component.literal("Fill opacity percent"));
		fillOpacityPercentField.setMaxLength(3);
		fillOpacityPercentField.setCentered(true);
		fillOpacityPercentField.setFilter(WaypointListScreen::isOpacityPercentText);
		fillOpacityPercentField.setResponder(value -> applyOpacityPercentField(false, value));
		fillOpacityPercentField.visible = false;
		fillOpacityPercentField.active = false;
		addRenderableWidget(fillOpacityPercentField);

		outlineOpacityPercentField = new EditBox(this.font, hsvSquareX, hsvSquareY, 44, btnH, Component.literal("Outline opacity percent"));
		outlineOpacityPercentField.setMaxLength(3);
		outlineOpacityPercentField.setCentered(true);
		outlineOpacityPercentField.setFilter(WaypointListScreen::isOpacityPercentText);
		outlineOpacityPercentField.setResponder(value -> applyOpacityPercentField(true, value));
		outlineOpacityPercentField.visible = false;
		outlineOpacityPercentField.active = false;
		addRenderableWidget(outlineOpacityPercentField);
	}

	private int initPrimaryEditFields(
		int y,
		int nameX,
		int nameW,
		int xX,
		int yX,
		int zX,
		int coordWidth,
		int fieldHeight,
		int detailsCardPad,
		int rowGap,
		int copyX,
		int copyBtnW,
		int baseBtnH
	) {
		nameField = new EditBox(this.font, nameX, y, nameW, fieldHeight, Component.literal("Name"));
		baseNameFieldX = nameX;
		baseNameFieldW = nameW;
		nameField.setHint(Component.empty());
		nameField.setSuggestion("");
		nameField.setCentered(false);
		nameField.setResponder(this::onNameFieldChanged);
		addRenderableWidget(nameField);

		xField = new EditBox(this.font, xX, y, coordWidth, fieldHeight, Component.empty());
		yField = new EditBox(this.font, yX, y, coordWidth, fieldHeight, Component.empty());
		zField = new EditBox(this.font, zX, y, coordWidth, fieldHeight, Component.empty());
		xField.setHint(Component.empty());
		yField.setHint(Component.empty());
		zField.setHint(Component.empty());
		xField.setSuggestion("");
		yField.setSuggestion("");
		zField.setSuggestion("");
		xField.setCentered(true);
		yField.setCentered(true);
		zField.setCentered(true);
		xField.setResponder(v -> onCoordsChanged());
		yField.setResponder(v -> onCoordsChanged());
		zField.setResponder(v -> onCoordsChanged());
		addRenderableWidget(xField);
		addRenderableWidget(yField);
		addRenderableWidget(zField);

		int copyBtnX = Math.min(copyX, detailsLeft + detailsWidth - detailsCardPad - copyBtnW);
		copyCoordsButton = new UiButton(copyBtnX, y, copyBtnW, baseBtnH, Component.literal("Copy Coords"), this::copySelectedCoordsToClipboard, true);
		addRenderableWidget(copyCoordsButton);
		y += fieldHeight + detailsCardPad + rowGap;
		customizeHeaderY = y + rowGap;

		waypointVisibleToggle = new ToggleRowWidget(detailsLeft + detailsWidth - 118, modeHintY + 3, 112, baseBtnH, "Visible", this::isCurrentWaypointVisible, this::toggleCurrentWaypointVisible);
		addRenderableWidget(waypointVisibleToggle);
		return y;
	}

	private void initEditCardGeometry(
		boolean compact,
		int rowGap,
		int deleteY,
		int preferredPicker,
		int labelCardW,
		int blockCardW,
		int labelCardX,
		int blockCardX,
		int cardTop,
		int cardPad,
		int extrasW,
		int pickerGap
	) {
		int maxPicker = Math.max(60, labelCardW - cardPad * 2 - extrasW);
		hsvSquareSize = Math.min(preferredPicker, maxPicker);
		hsvSquareX = labelCardX + cardPad;
		hsvSquareY = cardTop + UiScale.s(compact ? 96 : 110, uiScale, 70);
		hsvHueX = hsvSquareX + hsvSquareSize + pickerGap;
		hsvHueY = hsvSquareY;
		customizePickerTotalW = hsvSquareSize + extrasW;

		propertiesPanelLeft = detailsLeft;
		propertiesPanelTop = cardTop + UiScale.s(compact ? 235 : 255, uiScale, 182);
		propertiesPanelWidth = detailsWidth;
		propertiesPanelBottom = propertiesPanelTop;

		detailsScrollLeft = detailsLeft;
		detailsScrollWidth = detailsWidth;
		customizeSettingsX = blockCardX;
		customizeSettingsW = blockCardW;
		detailsScrollTop = cardTop;
		detailsScrollBottom = Math.max(detailsScrollTop, deleteY - rowGap);
		detailsScrollWidgets.clear();
		detailsScrollColumns.clear();
		detailsScrollBaseY.clear();
		detailsScrollDesiredVisible.clear();
		detailsScrollDesiredActive.clear();
		detailsScroll = 0.0;
		settingsRowGap = rowGap;

		baseHsvSquareX = hsvSquareX;
		baseHsvHueX = hsvHueX;
		baseCustomizeSettingsX = customizeSettingsX;
		baseCustomizeSettingsW = customizeSettingsW;
		baseDetailsScrollLeft = detailsScrollLeft;
		baseDetailsScrollWidth = detailsScrollWidth;
	}

	private void initLabelPresetControls(int btnH) {
		labelHeaderWidget = new SectionHeaderWidget(detailsScrollLeft, detailsScrollTop, Math.max(0, detailsScrollWidth), 20, "Label");
		addRenderableWidget(labelHeaderWidget);
		registerDetailsScrollWidget(labelHeaderWidget, DetailsColumn.LABEL);

		labelToggleRow = new ToggleRowWidget(detailsScrollLeft, detailsScrollTop, Math.max(0, detailsScrollWidth), btnH, "Visible", this::isLabelEnabled, this::toggleLabelEnabled);
		addRenderableWidget(labelToggleRow);
		registerDetailsScrollWidget(labelToggleRow, DetailsColumn.LABEL);

		colorCaptionWidget = new CaptionWidget(detailsScrollLeft, detailsScrollTop, Math.max(0, detailsScrollWidth), this.font.lineHeight, "Waypoint Color");
		addRenderableWidget(colorCaptionWidget);
		registerDetailsScrollWidget(colorCaptionWidget, DetailsColumn.LABEL);

		presetCaptionWidget = new CaptionWidget(detailsScrollLeft, detailsScrollTop, Math.max(0, detailsScrollWidth), this.font.lineHeight, "Preset");
		addRenderableWidget(presetCaptionWidget);
		registerDetailsScrollWidget(presetCaptionWidget, DetailsColumn.LABEL);

		LabelPresetStore.ensureLoaded();
		labelPresetDropdown = new UiDropdown<>(
			detailsScrollLeft,
			detailsScrollTop,
			Math.max(0, detailsScrollWidth),
			btnH,
			LabelPresetStore.visiblePresets(),
			currentSourcePreset(),
			this::labelPresetDropdownText,
			this::applyPresetToCurrentSelection,
			UiDropdown.Style.EMBEDDED_ROW
		);
		addRenderableWidget(labelPresetDropdown);
		registerDetailsScrollWidget(labelPresetDropdown, DetailsColumn.LABEL);

		managePresetsButton = new UiButton(detailsScrollLeft, detailsScrollTop, Math.max(0, detailsScrollWidth), btnH, Component.literal("Manage Presets"), this::openPresetLibrary, true);
		addRenderableWidget(managePresetsButton);
		registerDetailsScrollWidget(managePresetsButton, DetailsColumn.LABEL);
	}

	private void initLabelIconControls(int btnH) {
		iconTypeCaptionWidget = new CaptionWidget(detailsScrollLeft, detailsScrollTop, Math.max(0, detailsScrollWidth), this.font.lineHeight, "Icon Type");
		addRenderableWidget(iconTypeCaptionWidget);
		registerDetailsScrollWidget(iconTypeCaptionWidget, DetailsColumn.LABEL);

		labelIconTypeDropdown = new UiDropdown<>(
			detailsScrollLeft,
			detailsScrollTop,
			Math.max(0, detailsScrollWidth),
			btnH,
			List.of(IconElement.Source.BLOCK, IconElement.Source.FIRST_LETTER, IconElement.Source.CUSTOM),
			currentQuickIconSource(),
			v -> switch (v != null ? v : IconElement.Source.FIRST_LETTER) {
				case BLOCK -> "Block";
				case CUSTOM -> "Custom";
				default -> "Initial";
			},
			this::setQuickIconSource,
			UiDropdown.Style.EMBEDDED_ROW
		);
		addRenderableWidget(labelIconTypeDropdown);
		registerDetailsScrollWidget(labelIconTypeDropdown, DetailsColumn.LABEL);

		blockIconCaptionWidget = new CaptionWidget(detailsScrollLeft, detailsScrollTop, Math.max(0, detailsScrollWidth), this.font.lineHeight, "Block");
		addRenderableWidget(blockIconCaptionWidget);
		registerDetailsScrollWidget(blockIconCaptionWidget, DetailsColumn.LABEL);

		blockIconDropdown = new UiDropdown<>(
			detailsScrollLeft,
			detailsScrollTop,
			Math.max(0, detailsScrollWidth),
			btnH,
			pinnedBlockIconValues(),
			currentBlockIconDropdownValue(),
			this::blockIconDropdownLabel,
			id -> WaypointIcons.stack(resolveBlockDropdownIconId(id)),
			this::setQuickBlockIconId,
			UiDropdown.Style.EMBEDDED_ROW
		).showHeaderIcon(false);
		addRenderableWidget(blockIconDropdown);
		registerDetailsScrollWidget(blockIconDropdown, DetailsColumn.LABEL);

		customIconDropdown = new UiDropdown<>(
			detailsScrollLeft,
			detailsScrollTop,
			Math.max(0, detailsScrollWidth),
			btnH,
			pinnedCustomIconValues(),
			currentCustomIconDropdownValue(),
			this::customIconDropdownLabel,
			this::setQuickCustomIconFile,
			UiDropdown.Style.EMBEDDED_ROW
		).showHeaderIcon(false);
		addRenderableWidget(customIconDropdown);
		registerDetailsScrollWidget(customIconDropdown, DetailsColumn.LABEL);

		initialIconPreviewAnchor = new SpacerWidget(detailsScrollLeft, detailsScrollTop, Math.max(0, detailsScrollWidth), btnH);
		addRenderableWidget(initialIconPreviewAnchor);
		registerDetailsScrollWidget(initialIconPreviewAnchor, DetailsColumn.LABEL);

		labelIconValueButton = new UiButton(
			detailsScrollLeft,
			detailsScrollTop,
			Math.max(0, detailsScrollWidth),
			btnH,
			Component.literal("Browse"),
			this::openQuickIconValuePicker,
			true
		);
		addRenderableWidget(labelIconValueButton);
		registerDetailsScrollWidget(labelIconValueButton, DetailsColumn.LABEL);
	}

	private void initLabelBehaviorControls(int btnH) {
		labelCustomizeButton = new UiButton(
			detailsScrollLeft,
			detailsScrollTop,
			Math.max(0, detailsScrollWidth),
			btnH,
			Component.literal("Customize"),
			this::openWaypointLabelCustomize,
			true,
			UiButton.Style.DEFAULT
		);
		addRenderableWidget(labelCustomizeButton);
		registerDetailsScrollWidget(labelCustomizeButton, DetailsColumn.LABEL);

		labelTypeDropdown = new UiDropdown<>(
			detailsScrollLeft,
			detailsScrollTop,
			Math.max(0, detailsScrollWidth),
			btnH,
			List.of(Waypoint.LabelType.INITIAL, Waypoint.LabelType.TEXT, Waypoint.LabelType.ICON, Waypoint.LabelType.STYLIST),
			normalizeLabelType(getCurrentEditLabelType()),
			v -> "Label Type: " + switch (v) {
				case TEXT -> "Text";
				case ICON -> "Icon";
				case INITIAL -> "Initial";
				case STYLIST -> "Stylist";
				default -> "Initial";
			},
			v -> setEditLabelType(normalizeLabelType(v)),
			UiDropdown.Style.EMBEDDED_ROW
		);
		addRenderableWidget(labelTypeDropdown);
		registerDetailsScrollWidget(labelTypeDropdown, DetailsColumn.LABEL);

		iconButton = new IconPickerRowWidget(detailsScrollLeft, detailsScrollTop, Math.max(0, detailsScrollWidth), btnH, iconLabel(), this::toggleIcon);
		addRenderableWidget(iconButton);
		registerDetailsScrollWidget(iconButton, DetailsColumn.LABEL);

		iconScaleSlider = new RangedFloatSlider(detailsScrollLeft, detailsScrollTop, Math.max(0, detailsScrollWidth), btnH,
			this::getSelectedIconScale,
			this::setSelectedIconScale,
			0.5f,
			4.0f,
			0.1f,
			this::labelScaleOverrideLabel,
			wWaypointsClient.getConfig().iconScale
		);
		addRenderableWidget(iconScaleSlider);
		registerDetailsScrollWidget(iconScaleSlider, DetailsColumn.LABEL);

		showDistanceRow = new ToggleRowWidget(detailsScrollLeft, detailsScrollTop, Math.max(0, detailsScrollWidth), btnH, "Show Distance", this::getCurrentEditShowDistanceEffective, this::toggleShowDistance);
		addRenderableWidget(showDistanceRow);
		registerDetailsScrollWidget(showDistanceRow, DetailsColumn.LABEL);

		labelFadeRangeSlider = new UiRangeSlider(
			detailsScrollLeft,
			detailsScrollTop,
			Math.max(0, detailsScrollWidth),
			btnH,
			0.0f,
			10.0f,
			0.1f,
			2.0f,
			this::getCurrentEditLabelFadeStartEffective,
			this::getCurrentEditLabelFadeEndEffective,
			this::setCurrentEditLabelFadeRange,
			this::labelFadeRangeLabel,
			this::defaultLabelFadeStartForSelected,
			this::defaultLabelFadeEndForSelected
		);
		addRenderableWidget(labelFadeRangeSlider);
		registerDetailsScrollWidget(labelFadeRangeSlider, DetailsColumn.LABEL);
	}

	private void initBlockAndFullWidthControls(int btnH) {
		settingsGroupSpacer = new SpacerWidget(detailsScrollLeft, detailsScrollTop, Math.max(0, detailsScrollWidth), 0);
		addRenderableWidget(settingsGroupSpacer);
		registerDetailsScrollWidget(settingsGroupSpacer, DetailsColumn.BLOCK);

		blockHeaderWidget = new SectionHeaderWidget(detailsScrollLeft, detailsScrollTop, Math.max(0, detailsScrollWidth), 20, "Block Display");
		addRenderableWidget(blockHeaderWidget);
		registerDetailsScrollWidget(blockHeaderWidget, DetailsColumn.BLOCK);

		blockToggleRow = new ToggleRowWidget(detailsScrollLeft, detailsScrollTop, Math.max(0, detailsScrollWidth), btnH, "Visible", this::isBlockEnabled, this::toggleBlockEnabled);
		addRenderableWidget(blockToggleRow);
		registerDetailsScrollWidget(blockToggleRow, DetailsColumn.BLOCK);

		throughWallsRow = new ToggleRowWidget(detailsScrollLeft, detailsScrollTop, Math.max(0, detailsScrollWidth), btnH, "Render Through Walls", this::getCurrentEditRenderThroughWallsEffective, this::toggleRenderThroughBlocks);
		addRenderableWidget(throughWallsRow);
		registerDetailsScrollWidget(throughWallsRow, DetailsColumn.BLOCK);

		outlineThicknessSlider = new RangedFloatSlider(detailsScrollLeft, detailsScrollTop, Math.max(0, detailsScrollWidth), btnH,
			this::getSelectedOutlineThickness,
			this::setSelectedOutlineThickness,
			0.5f,
			6.0f,
			0.1f,
			this::outlineThicknessLabel,
			wWaypointsClient.getConfig().outlineThickness
		);
		addRenderableWidget(outlineThicknessSlider);
		registerDetailsScrollWidget(outlineThicknessSlider, DetailsColumn.BLOCK);

		registerDetailsScrollWidget(openClumpToggleButton, DetailsColumn.FULL);

		lockedToggleRow = new ToggleRowWidget(detailsScrollLeft, detailsScrollTop, Math.max(0, detailsScrollWidth), btnH, "Locked", this::isCurrentLockEnabled, this::toggleCurrentLock);
		addRenderableWidget(lockedToggleRow);
		registerDetailsScrollWidget(lockedToggleRow, DetailsColumn.FULL);
		registerDetailsScrollWidget(groupCollapseDistanceSlider, DetailsColumn.FULL);
	}

	private void finishInitLayoutAndRestoreSelection(
		int panelPadding,
		int btnH,
		boolean prevInitialized,
		String prevSelectedId,
		String prevName,
		String prevX,
		String prevY,
		String prevZ,
		float prevHue,
		float prevSat,
		float prevVal
	) {
		layoutPropertiesWidgets();
		snapshotDetailsDesiredVisibility();
		layoutDetailsScrollWidgets();
		initFooterActionButtons(panelPadding, btnH);
		applySearchFilter();
		rebuildList();
		restoreSelectionStateAfterInit(prevInitialized, prevSelectedId, prevName, prevX, prevY, prevZ, prevHue, prevSat, prevVal);
	}

	private void onNameFieldChanged(String value) {
		if (suppressFieldUpdates) {
			return;
		}
		List<Waypoint> bulkSelection = currentBulkEditSelection();
		if (!bulkSelection.isEmpty() && currentBulkEditCollection() != null) {
			applyBulkNameFieldChange(value, bulkSelection);
			return;
		}
		if (selected == null && value != null && !value.isBlank()) {
			createDraftTouched = true;
		}
		if (selected != null) {
			applySelectedNameFieldChange(value);
		}
		updateActionButtons();
	}

	private void applyBulkNameFieldChange(String value, List<Waypoint> bulkSelection) {
		String nextName = value != null ? value.trim() : "";
		if (isCurrentEditLocked()) {
			syncBulkNameField();
			updateActionButtons();
			return;
		}
		boolean changed = false;
		for (Waypoint waypoint : bulkSelection) {
			if (waypoint == null) {
				continue;
			}
			String priorName = waypoint.getName() != null ? waypoint.getName() : "";
			if (!nextName.equals(priorName)) {
				changed = true;
				break;
			}
		}
		if (changed) {
			pushUndoStateForEditIfNeeded("bulk-name");
			for (Waypoint waypoint : bulkSelection) {
				if (waypoint == null) {
					continue;
				}
				waypoint.setName(nextName);
				if (waypoint.getType() == Waypoint.Type.CLUMP) {
					wWaypointsClient.waypointManager.markClumpDisplayNamesDirty();
				}
			}
			markDirty();
			refreshListAfterNameEditIfNeeded();
		}
		updateActionButtons();
	}

	private void applySelectedNameFieldChange(String value) {
		String nextName = value != null ? value.trim() : "";
		String priorName = selected.getName() != null ? selected.getName() : "";
		if (isSelectedLockedIncludingContainers()) {
			if (nameField != null && !java.util.Objects.equals(value, priorName)) {
				suppressFieldUpdates = true;
				nameField.setValue(priorName);
				suppressFieldUpdates = false;
			}
			updateActionButtons();
			return;
		}
		if (!nextName.equals(priorName)) {
			pushUndoStateForEditIfNeeded("name");
			selected.setName(nextName);
		}
		if (selected.getType() == Waypoint.Type.CLUMP) {
			wWaypointsClient.waypointManager.markClumpDisplayNamesDirty();
		}
		markDirty();
		refreshListAfterNameEditIfNeeded();
	}

	private void restoreSelectionStateAfterInit(
		boolean prevInitialized,
		String prevSelectedId,
		String prevName,
		String prevX,
		String prevY,
		String prevZ,
		float prevHue,
		float prevSat,
		float prevVal
	) {
		String targetId = null;
		boolean restoreCreate = false;
		if (resumeSelectedId != null) {
			targetId = resumeSelectedId;
		} else if (resumeCreateMode) {
			restoreCreate = true;
		} else if (initialSelectedId != null) {
			targetId = initialSelectedId;
		} else if (prevSelectedId != null) {
			targetId = prevSelectedId;
		} else if (prevInitialized) {
			restoreCreate = true;
		}

		if (targetId != null) {
			Waypoint initial = wWaypointsClient.waypointManager.getById(targetId);
			if (initial != null) {
				selectWaypoint(initial);
			} else {
				restoreCreate = true;
			}
		}

		if (restoreCreate) {
			clearMultiSelection();
			selected = null;
			selectedSnapshot = null;
			dirty = false;
			suppressFieldUpdates = true;
			nameField.setValue(prevName != null ? prevName : "");
			xField.setValue(prevX != null ? prevX : "");
			yField.setValue(prevY != null ? prevY : "");
			zField.setValue(prevZ != null ? prevZ : "");
			suppressFieldUpdates = false;
			setCurrentHsv(prevHue, prevSat, prevVal, false);

			if (this.minecraft != null && this.minecraft.player != null
				&& (prevX == null || prevX.isBlank())
				&& (prevY == null || prevY.isBlank())
				&& (prevZ == null || prevZ.isBlank())
			) {
				applyCreateCoordHints(wWaypointsClient.standingWaypointPos(this.minecraft.player));
			}
		} else if (selected == null && !prevInitialized) {
			if (initialCreatePreset != null) {
				enterCreateModeFromPreset(initialCreatePreset);
			} else if (initialCreatePos != null) {
				enterCreateModeAt(initialCreatePos);
			} else {
				enterCreateMode(true);
			}
		}
		resumeCreateMode = false;
		resumeSelectedId = null;

		updateActionButtons();
		editUndoCaptured = false;
		if (!prevInitialized && nameField != null) {
			setFocused(nameField);
			nameField.setFocused(true);
			nameField.setCursorPosition(nameField.getValue().length());
		}
	}

	@Override
	public void tick() {
		super.tick();
		long now = System.currentTimeMillis();
		if (pendingDeleteCommitAtMs > 0L && now >= pendingDeleteCommitAtMs) {
			pendingDeleteCommitAtMs = 0L;
			deleteAnimStartAtMs.clear();
			java.util.List<Waypoint> toDelete = pendingDeleteSelection;
			pendingDeleteSelection = null;
			if (toDelete != null && !toDelete.isEmpty()) {
				deleteSelectionInternal(toDelete);
			}
		}
		if (refreshRequested) {
			refreshRequested = false;
			applySearchFilter();
			rebuildList();
			updateActionButtons();
		}
		if (foldAnimationRebuildPending) {
			foldAnimationRebuildPending = false;
			rebuildList();
			updateActionButtons();
		}
		maybeAutoSave();
		refreshCreateCoordHintsFromPlayer();
		maybeRefreshLiveList(now);
	}

	private void maybeRefreshLiveList(long now) {
		if (now < nextLiveRefreshCheckAtMs) {
			return;
		}
		nextLiveRefreshCheckAtMs = now + 250L;
		long currentHash = computeLiveListHash();
		if (liveRefreshHash == Long.MIN_VALUE) {
			liveRefreshHash = currentHash;
			return;
		}
		if (currentHash == liveRefreshHash) {
			return;
		}
		liveRefreshHash = currentHash;
		if (dirty || draggingActive || contextMenuOpen) {
			refreshRequested = true;
			return;
		}
		applySearchFilter();
		rebuildList();
		updateActionButtons();
	}

	private long computeLiveListHash() {
		var manager = wWaypointsClient.waypointManager;
		if (manager == null) {
			return 0L;
		}
		long hash = 0xCBF29CE484222325L;
		for (Waypoint waypoint : manager.getWaypoints()) {
			if (waypoint == null) {
				continue;
			}
			hash = mixLiveHash(hash, waypoint.getId());
			hash = mixLiveHash(hash, waypoint.getType() != null ? waypoint.getType().ordinal() : -1);
			hash = mixLiveHash(hash, waypoint.getName());
			hash = mixLiveHash(hash, waypoint.getColor());
			hash = mixLiveHash(hash, waypoint.getX());
			hash = mixLiveHash(hash, waypoint.getY());
			hash = mixLiveHash(hash, waypoint.getZ());
			hash = mixLiveHash(hash, waypoint.getIconId());
			hash = mixLiveHash(hash, waypoint.isHidden() ? 1 : 0);
			hash = mixLiveHash(hash, waypoint.getDisplayMode() != null ? waypoint.getDisplayMode().ordinal() : -1);
			hash = mixLiveHash(hash, waypoint.getLabelType() != null ? waypoint.getLabelType().ordinal() : -1);
			hash = mixLiveHash(hash, waypoint.getIconLabelMode() != null ? waypoint.getIconLabelMode().ordinal() : -1);
			String id = waypoint.getId();
			hash = mixLiveHash(hash, manager.getGroupIdForWaypoint(id));
			hash = mixLiveHash(hash, manager.getFolderIdForWaypoint(id));
			ClumpData clump = manager.getClumpData(id);
			if (clump != null) {
				hash = mixLiveHash(hash, clump.size());
				for (BlockPos pos : clump.getMembersByPos().keySet()) {
					if (pos == null) {
						continue;
					}
					hash = mixLiveHash(hash, pos.getX());
					hash = mixLiveHash(hash, pos.getY());
					hash = mixLiveHash(hash, pos.getZ());
				}
			}
		}
		return hash;
	}

	private static long mixLiveHash(long hash, String value) {
		if (value == null) {
			return (hash ^ 0x9E3779B97F4A7C15L) * 0x100000001B3L;
		}
		long out = hash;
		for (int i = 0; i < value.length(); i++) {
			out ^= value.charAt(i);
			out *= 0x100000001B3L;
		}
		return out;
	}

	private static long mixLiveHash(long hash, long value) {
		long out = hash ^ value;
		out *= 0x100000001B3L;
		return out;
	}

	@Override
	public void removed() {
		super.removed();
		persistUndoHistoryForCurrentContext();
	}

	public void onExternalNavigationChanged() {
		onNavigationChanged();
	}

	private static String undoHistoryContextKey() {
		String worldId = wWaypointsClient.getCurrentWorldId();
		String dimId = wWaypointsClient.getActiveDimensionId();
		String wid = (worldId == null || worldId.isBlank()) ? "unknown" : worldId;
		String dim = (dimId == null || dimId.isBlank()) ? "minecraft:overworld" : dimId;
		return wid + "|" + dim;
	}

	private void loadUndoHistoryForCurrentContextIfNeeded() {
		if (undoHistoryLoaded) {
			return;
		}
		undoHistoryLoaded = true;
		UndoHistory history = UNDO_HISTORY_BY_CONTEXT.get(undoHistoryContextKey());
		if (history == null) {
			return;
		}
		undoStack.clear();
		redoStack.clear();
		if (history.undoStack != null) {
			undoStack.addAll(history.undoStack);
		}
		if (history.redoStack != null) {
			redoStack.addAll(history.redoStack);
		}
	}

	private void persistUndoHistoryForCurrentContext() {
		if (undoStack.isEmpty() && redoStack.isEmpty()) {
			UNDO_HISTORY_BY_CONTEXT.remove(undoHistoryContextKey());
			return;
		}
		UNDO_HISTORY_BY_CONTEXT.put(undoHistoryContextKey(), new UndoHistory(new java.util.ArrayDeque<>(undoStack), new java.util.ArrayDeque<>(redoStack)));
	}

	public void requestRefresh() {
		refreshRequested = true;
	}

	private void refreshCreateCoordHintsFromPlayer() {
		if (selected != null || !createHintsActive) {
			return;
		}
		if (this.minecraft == null || this.minecraft.player == null) {
			return;
		}
		applyCreateCoordHints(wWaypointsClient.standingWaypointPos(this.minecraft.player));
	}

	private int sc(int v) {
		// GuiGraphics.enableScissor applies the current pose transform, so use unscaled coords here.
		return v;
	}

	private int scCeil(int v) {
		// GuiGraphics.enableScissor applies the current pose transform, so use unscaled coords here.
		return v;
	}

	private void applySearchFilter() {
		String query = currentSearchQuery();
		List<Waypoint> results;
		if (query == null || query.isBlank()) {
			results = wWaypointsClient.waypointManager.getWaypoints();
		} else {
			String queryLower = query.toLowerCase(Locale.ROOT).trim();
			String queryNormalized = normalizeSearchText(queryLower);
			results = wWaypointsClient.waypointManager.getWaypoints()
				.stream()
				.filter(wp -> waypointMatchesSearchQuery(wp, queryLower, queryNormalized))
				.toList();
		}

		filteredIds.clear();
		for (Waypoint wp : results) {
			if (wp.getType() == Waypoint.Type.NORMAL || wp.getType() == Waypoint.Type.CLUMP || wp.getType() == Waypoint.Type.GROUP || wp.getType() == Waypoint.Type.FOLDER) {
				filteredIds.add(wp.getId());
			}
		}
		if (isSearchActive()) {
			forceOpenSearchResultContainers();
		}
	}

	private void forceOpenSearchResultContainers() {
		for (Waypoint waypoint : wWaypointsClient.waypointManager.getWaypoints()) {
			if (waypoint == null) {
				continue;
			}
			String id = waypoint.getId();
			if (id == null) {
				continue;
			}
			if (waypoint.getType() == Waypoint.Type.FOLDER) {
				if (!filteredIds.contains(id) && !anyFolderMemberVisible(id, true)) {
					continue;
				}
				closingFolderIds.remove(id);
				folderAnimTargets.remove(id);
				folderAnimProgress.put(id, 1.0f);
				continue;
			}
			if (waypoint.getType() == Waypoint.Type.GROUP) {
				if (!filteredIds.contains(id) && !anyGroupMemberVisible(id, true)) {
					continue;
				}
				closingGroupIds.remove(id);
				groupAnimTargets.remove(id);
				groupAnimProgress.put(id, 1.0f);
			}
		}
	}

	private static String normalizeSearchText(String input) {
		if (input == null || input.isBlank()) {
			return "";
		}
		StringBuilder sb = new StringBuilder(input.length());
		for (int i = 0; i < input.length(); i++) {
			char c = input.charAt(i);
			if (Character.isLetterOrDigit(c)) {
				sb.append(Character.toLowerCase(c));
			}
		}
		return sb.toString();
	}

	private boolean textMatchesSearchQuery(String text, String queryLower, String queryNormalized) {
		if (text == null || text.isBlank()) {
			return false;
		}
		String lower = text.toLowerCase(Locale.ROOT);
		if (lower.contains(queryLower)) {
			return true;
		}
		if (!queryNormalized.isEmpty()) {
			String normalized = normalizeSearchText(lower);
			return !normalized.isEmpty() && normalized.contains(queryNormalized);
		}
		return false;
	}

	private boolean waypointMatchesSearchQuery(Waypoint waypoint, String queryLower, String queryNormalized) {
		if (waypoint == null) {
			return false;
		}
		if (textMatchesSearchQuery(waypoint.getName(), queryLower, queryNormalized)) {
			return true;
		}
		if (textMatchesSearchQuery(formatWaypointLabel(waypoint), queryLower, queryNormalized)) {
			return true;
		}
		// Provide a stable coordinate search key even when labels differ by punctuation/spacing.
		if (waypoint.getType() == Waypoint.Type.NORMAL || waypoint.getType() == Waypoint.Type.CLUMP) {
			String coordText = waypoint.getX() + "," + waypoint.getY() + "," + waypoint.getZ();
			if (textMatchesSearchQuery(coordText, queryLower, queryNormalized)) {
				return true;
			}
		}
		return false;
	}

	private ModConfig.WaypointMenuSortOrder currentSortOrder() {
		ModConfig cfg = wWaypointsClient.getConfig();
		return cfg != null && cfg.waypointMenuSortOrder != null
			? cfg.waypointMenuSortOrder
			: ModConfig.WaypointMenuSortOrder.PROXIMITY;
	}

	private void warnSortOverrideIfNeeded() {
		if (dragSortWarningShown || isCustomSortOrder()) {
			return;
		}
		ModConfig.WaypointMenuSortOrder order = currentSortOrder();
		String label = switch (order) {
			case ALPHABETICAL -> "Alphabetical";
			case CUSTOM -> "Custom";
			default -> "Proximity";
		};
		showStatusToast("List is sorted by " + label + ". Switch to Custom sort to reorder.");
		dragSortWarningShown = true;
	}

	private void refreshListAfterNameEditIfNeeded() {
		boolean filterActive = searchBox != null && !searchBox.getValue().isBlank();
		if (currentSortOrder() == ModConfig.WaypointMenuSortOrder.ALPHABETICAL || filterActive) {
			applySearchFilter();
			rebuildList();
		}
	}

	private BlockPos currentPlayerPos() {
		if (this.minecraft == null || this.minecraft.player == null) {
			return BlockPos.ZERO;
		}
		return this.minecraft.player.blockPosition();
	}

	private boolean groupVisibleInList(String groupId, boolean filterActive) {
		if (groupId == null) {
			return false;
		}
		if (!filterActive) {
			return true;
		}
		return filteredIds.contains(groupId) || anyGroupMemberVisible(groupId, true);
	}

	private boolean leafVisibleForSort(Waypoint leaf, boolean filterActive) {
		if (leaf == null) {
			return false;
		}
		if (leaf.getType() != Waypoint.Type.NORMAL && leaf.getType() != Waypoint.Type.CLUMP) {
			return false;
		}
		if (isHiddenInList(leaf)) {
			return false;
		}
		return !filterActive || filteredIds.contains(leaf.getId());
	}

	private long leafDistanceSqForSort(Waypoint leaf, BlockPos playerPos) {
		if (leaf == null || playerPos == null) {
			return Long.MAX_VALUE;
		}
		if (leaf.getType() == Waypoint.Type.CLUMP && wWaypointsClient.waypointManager.clumpAverageInto(leaf.getId(), tmpClumpAvg)) {
			double dx = tmpClumpAvg[0] - playerPos.getX();
			double dy = tmpClumpAvg[1] - playerPos.getY();
			double dz = tmpClumpAvg[2] - playerPos.getZ();
			double distSq = dx * dx + dy * dy + dz * dz;
			if (!Double.isFinite(distSq) || distSq >= (double) Long.MAX_VALUE) {
				return Long.MAX_VALUE;
			}
			return (long) Math.round(distSq);
		}
		BlockPos pos = leaf.getPosition();
		if (pos == null) {
			return Long.MAX_VALUE;
		}
		long dx = (long) pos.getX() - (long) playerPos.getX();
		long dy = (long) pos.getY() - (long) playerPos.getY();
		long dz = (long) pos.getZ() - (long) playerPos.getZ();
		return dx * dx + dy * dy + dz * dz;
	}

	private long groupMinLeafDistanceSqForSort(String groupId, BlockPos playerPos, boolean filterActive, java.util.Set<String> visiting) {
		if (groupId == null || playerPos == null) {
			return Long.MAX_VALUE;
		}
		if (visiting == null) {
			visiting = new java.util.HashSet<>();
		}
		if (!visiting.add(groupId)) {
			return Long.MAX_VALUE;
		}
		GroupData data = wWaypointsClient.waypointManager.getGroupData(groupId);
		long best = Long.MAX_VALUE;
		if (data != null) {
			for (String memberId : data.getMemberIds()) {
				if (memberId == null) continue;
				Waypoint member = wWaypointsClient.waypointManager.getById(memberId);
				if (member == null) continue;
				if (member.getType() == Waypoint.Type.GROUP) {
					long sub = groupMinLeafDistanceSqForSort(member.getId(), playerPos, filterActive, visiting);
					if (sub < best) {
						best = sub;
					}
					continue;
				}
				if (!leafVisibleForSort(member, filterActive)) {
					continue;
				}
				long dist = leafDistanceSqForSort(member, playerPos);
				if (dist < best) {
					best = dist;
				}
			}
		}
		visiting.remove(groupId);
		return best != Long.MAX_VALUE ? best : Long.MAX_VALUE;
	}

	private long proximitySortDistanceSqForList(Waypoint waypoint, BlockPos playerPos, boolean filterActive) {
		if (waypoint == null) {
			return Long.MAX_VALUE;
		}
		if (waypoint.getType() == Waypoint.Type.GROUP) {
			return groupMinLeafDistanceSqForSort(waypoint.getId(), playerPos, filterActive, new java.util.HashSet<>());
		}
		return leafDistanceSqForSort(waypoint, playerPos);
	}

	private java.util.Comparator<Waypoint> proximityComparator(BlockPos playerPos, boolean filterActive) {
		BlockPos safe = playerPos != null ? playerPos : BlockPos.ZERO;
		return java.util.Comparator
			.comparingLong((Waypoint wp) -> proximitySortDistanceSqForList(wp, safe, filterActive))
			.thenComparing(Waypoint::getId);
	}

	private static int compareNaturalText(String a, String b) {
		if (a == null) {
			a = "";
		}
		if (b == null) {
			b = "";
		}
		int aLen = a.length();
		int bLen = b.length();
		int i = 0;
		int j = 0;
		while (i < aLen && j < bLen) {
			char ca = a.charAt(i);
			char cb = b.charAt(j);
			boolean da = Character.isDigit(ca);
			boolean db = Character.isDigit(cb);
			if (da && db) {
				int startA = i;
				int startB = j;
				while (i < aLen && Character.isDigit(a.charAt(i))) {
					i++;
				}
				while (j < bLen && Character.isDigit(b.charAt(j))) {
					j++;
				}
				int zeroA = startA;
				while (zeroA < i && a.charAt(zeroA) == '0') {
					zeroA++;
				}
				int zeroB = startB;
				while (zeroB < j && b.charAt(zeroB) == '0') {
					zeroB++;
				}
				int lenA = i - zeroA;
				int lenB = j - zeroB;
				if (lenA != lenB) {
					return lenA - lenB;
				}
				if (lenA == 0) {
					int zeroCmp = (i - startA) - (j - startB);
					if (zeroCmp != 0) {
						return zeroCmp;
					}
				} else {
					for (int k = 0; k < lenA; k++) {
						char na = a.charAt(zeroA + k);
						char nb = b.charAt(zeroB + k);
						if (na != nb) {
							return na - nb;
						}
					}
					int zeroCmp = (i - startA) - (j - startB);
					if (zeroCmp != 0) {
						return zeroCmp;
					}
				}
				continue;
			}
			int la = Character.toLowerCase(ca);
			int lb = Character.toLowerCase(cb);
			if (la != lb) {
				return la - lb;
			}
			i++;
			j++;
		}
		return (aLen - i) - (bLen - j);
	}

	private java.util.Comparator<Waypoint> alphabeticalComparator() {
		return (a, b) -> {
			String nameA = a != null ? a.getName() : "";
			String nameB = b != null ? b.getName() : "";
			nameA = nameA != null ? nameA.trim() : "";
			nameB = nameB != null ? nameB.trim() : "";
			boolean emptyA = nameA.isEmpty();
			boolean emptyB = nameB.isEmpty();
			if (emptyA != emptyB) {
				return emptyA ? -1 : 1;
			}
			int cmp = compareNaturalText(nameA, nameB);
			if (cmp != 0) {
				return cmp;
			}
			String idA = a != null ? a.getId() : "";
			String idB = b != null ? b.getId() : "";
			return idA.compareTo(idB);
		};
	}

	private List<Waypoint> sortProximityItems(List<Waypoint> items, BlockPos playerPos, boolean filterActive) {
		if (items == null || items.size() < 2) {
			return items;
		}
		List<Waypoint> sorted = new ArrayList<>(items);
		sorted.sort(proximityComparator(playerPos, filterActive));
		return sorted;
	}

	private List<Waypoint> sortAlphabeticalItems(List<Waypoint> items) {
		if (items == null || items.size() < 2) {
			return items;
		}
		List<Waypoint> sorted = new ArrayList<>(items);
		sorted.sort(alphabeticalComparator());
		return sorted;
	}

	private List<ListEntry> buildListEntries() {
		List<ListEntry> entries = new ArrayList<>();
		boolean filterActive = searchBox != null && !searchBox.getValue().isBlank();
		boolean proximitySort = currentSortOrder() == ModConfig.WaypointMenuSortOrder.PROXIMITY;
		boolean alphabeticalSort = currentSortOrder() == ModConfig.WaypointMenuSortOrder.ALPHABETICAL;
		BlockPos playerPos = currentPlayerPos();
		WaypointMenuNavigation.State n = nav();
		if (n != null && n.sanitize(wWaypointsClient.waypointManager)) {
			wWaypointsClient.saveWaypoints();
			updateBackButtonState();
			updateFolderToggleButtonState();
		}

		WaypointMenuNavigation.ScopeType scope = n != null ? n.activeType() : WaypointMenuNavigation.ScopeType.ROOT;
		String scopeId = n != null ? n.activeId() : null;
		if (appendScopedListEntries(entries, scope, scopeId, filterActive, proximitySort, alphabeticalSort, playerPos)) {
			return entries;
		}

		appendRootListEntries(entries, filterActive, proximitySort, alphabeticalSort, playerPos);
		return entries;
	}

	private boolean appendScopedListEntries(
		List<ListEntry> entries,
		WaypointMenuNavigation.ScopeType scope,
		String scopeId,
		boolean filterActive,
		boolean proximitySort,
		boolean alphabeticalSort,
		BlockPos playerPos
	) {
		if (scope == WaypointMenuNavigation.ScopeType.FOLDER && scopeId != null) {
			appendFolderMembers(entries, scopeId, filterActive, 0, proximitySort, alphabeticalSort, playerPos);
			return true;
		}
		if (scope == WaypointMenuNavigation.ScopeType.GROUP && scopeId != null) {
			appendGroupScopeMembers(entries, scopeId, filterActive, proximitySort, alphabeticalSort, playerPos);
			return true;
		}
		if (scope == WaypointMenuNavigation.ScopeType.ITEM && scopeId != null) {
			Waypoint item = wWaypointsClient.waypointManager.getById(scopeId);
			if (item != null && (item.getType() == Waypoint.Type.NORMAL || item.getType() == Waypoint.Type.CLUMP)) {
				String groupId = wWaypointsClient.waypointManager.getGroupIdForWaypoint(scopeId);
				String folderId = groupId != null ? wWaypointsClient.waypointManager.getFolderIdForWaypoint(groupId) : wWaypointsClient.waypointManager.getFolderIdForWaypoint(scopeId);
				if (!filterActive || filteredIds.contains(scopeId)) {
					entries.add(new ListEntry(item, groupId, folderId, 0, false, false));
				}
			}
			return true;
		}
		return false;
	}

	private void appendGroupScopeMembers(List<ListEntry> entries, String scopeId, boolean filterActive, boolean proximitySort, boolean alphabeticalSort, BlockPos playerPos) {
		String folderId = wWaypointsClient.waypointManager.getFolderIdForWaypoint(scopeId);
		List<Waypoint> members = wWaypointsClient.waypointManager.getGroupMembers(scopeId);
		if (proximitySort || alphabeticalSort) {
			List<Waypoint> visibleMembers = visibleGroupScopeMembers(members, filterActive);
			members = proximitySort
				? sortProximityItems(visibleMembers, playerPos, filterActive)
				: sortAlphabeticalItems(visibleMembers);
		}
		for (Waypoint member : members) {
			if (member == null) continue;
			if (member.getType() == Waypoint.Type.GROUP) {
				appendGroup(entries, member.getId(), folderId, filterActive, 0, proximitySort, alphabeticalSort, playerPos);
				continue;
			}
			if (filterActive && !filteredIds.contains(member.getId())) continue;
			entries.add(new ListEntry(member, scopeId, folderId, 0, false, false));
		}
	}

	private List<Waypoint> visibleGroupScopeMembers(List<Waypoint> members, boolean filterActive) {
		List<Waypoint> visibleMembers = new ArrayList<>();
		for (Waypoint member : members) {
			if (member == null) continue;
			if (member.getType() == Waypoint.Type.GROUP) {
				if (groupVisibleInList(member.getId(), filterActive)) {
					visibleMembers.add(member);
				}
				continue;
			}
			if (filterActive && !filteredIds.contains(member.getId())) continue;
			visibleMembers.add(member);
		}
		return visibleMembers;
	}

	private void appendRootListEntries(List<ListEntry> entries, boolean filterActive, boolean proximitySort, boolean alphabeticalSort, BlockPos playerPos) {
		List<Waypoint> all = wWaypointsClient.waypointManager.getWaypoints();
		appendRootFolders(entries, all, filterActive, proximitySort, alphabeticalSort, playerPos);
		appendRootItems(entries, all, filterActive, proximitySort, alphabeticalSort, playerPos);
	}

	private void appendRootFolders(List<ListEntry> entries, List<Waypoint> all, boolean filterActive, boolean proximitySort, boolean alphabeticalSort, BlockPos playerPos) {
		if (alphabeticalSort) {
			List<Waypoint> folders = new ArrayList<>();
			for (Waypoint waypoint : all) {
				if (waypoint == null || waypoint.getType() != Waypoint.Type.FOLDER) {
					continue;
				}
				folders.add(waypoint);
			}
			folders = sortAlphabeticalItems(folders);
			for (Waypoint folder : folders) {
				appendFolder(entries, folder, filterActive, proximitySort, alphabeticalSort, playerPos);
			}
		} else {
			Waypoint deathsFolder = findDeathsFolder(all);
			for (int i = 0; i < all.size(); i++) {
				Waypoint waypoint = all.get(i);
				if (waypoint == null || waypoint.getType() != Waypoint.Type.FOLDER) {
					continue;
				}
				if (wWaypointsClient.isSystemDeathsFolder(waypoint)) {
					continue;
				}
				appendFolder(entries, waypoint, filterActive, proximitySort, alphabeticalSort, playerPos);
			}
			if (deathsFolder != null) {
				appendFolder(entries, deathsFolder, filterActive, proximitySort, alphabeticalSort, playerPos);
			}
		}
	}

	private Waypoint findDeathsFolder(List<Waypoint> all) {
		Waypoint deathsFolder = null;
		for (int i = 0; i < all.size(); i++) {
			Waypoint waypoint = all.get(i);
			if (waypoint == null || waypoint.getType() != Waypoint.Type.FOLDER) continue;
			if (wWaypointsClient.isSystemDeathsFolder(waypoint)) {
				deathsFolder = waypoint;
			}
		}
		return deathsFolder;
	}

	private void appendRootItems(List<ListEntry> entries, List<Waypoint> all, boolean filterActive, boolean proximitySort, boolean alphabeticalSort, BlockPos playerPos) {
		if (proximitySort || alphabeticalSort) {
			List<Waypoint> proximityItems = collectSortableRootItems(all, filterActive);
			List<Waypoint> sorted = proximitySort
				? sortProximityItems(proximityItems, playerPos, filterActive)
				: sortAlphabeticalItems(proximityItems);
			for (Waypoint waypoint : sorted) {
				if (waypoint == null) continue;
				if (waypoint.getType() == Waypoint.Type.GROUP) {
					appendGroup(entries, waypoint.getId(), null, filterActive, 0, proximitySort, alphabeticalSort, playerPos);
				} else {
					entries.add(new ListEntry(waypoint, null, null, 0, false, false));
				}
			}
		} else {
			appendUnsortedRootItems(entries, all, filterActive, proximitySort, alphabeticalSort, playerPos);
		}
	}

	private List<Waypoint> collectSortableRootItems(List<Waypoint> all, boolean filterActive) {
		List<Waypoint> proximityItems = new ArrayList<>();
		for (Waypoint waypoint : all) {
			if (waypoint == null || waypoint.getType() == Waypoint.Type.FOLDER) {
				continue;
			}
			if (wWaypointsClient.waypointManager.getFolderIdForWaypoint(waypoint.getId()) != null) {
				continue;
			}
			if (waypoint.getType() == Waypoint.Type.GROUP) {
				if (groupVisibleInList(waypoint.getId(), filterActive)) {
					proximityItems.add(waypoint);
				}
				continue;
			}
			if (wWaypointsClient.waypointManager.getGroupIdForWaypoint(waypoint.getId()) != null) {
				continue;
			}
			if (filterActive && !filteredIds.contains(waypoint.getId())) {
				continue;
			}
			proximityItems.add(waypoint);
		}
		return proximityItems;
	}

	private void appendUnsortedRootItems(List<ListEntry> entries, List<Waypoint> all, boolean filterActive, boolean proximitySort, boolean alphabeticalSort, BlockPos playerPos) {
		for (int i = 0; i < all.size(); i++) {
			Waypoint waypoint = all.get(i);
			if (waypoint == null || waypoint.getType() == Waypoint.Type.FOLDER) {
				continue;
			}
			if (wWaypointsClient.waypointManager.getFolderIdForWaypoint(waypoint.getId()) != null) {
				continue;
			}
			if (waypoint.getType() == Waypoint.Type.GROUP) {
				appendGroup(entries, waypoint.getId(), null, filterActive, 0, proximitySort, alphabeticalSort, playerPos);
				continue;
			}
			if (!filteredIds.contains(waypoint.getId())) {
				continue;
			}
			if (wWaypointsClient.waypointManager.getGroupIdForWaypoint(waypoint.getId()) != null) {
				continue;
			}
			entries.add(new ListEntry(waypoint, null, null, 0, false, false));
		}
	}

	private void appendFolder(List<ListEntry> out, Waypoint folder, boolean filterActive, boolean proximitySort, boolean alphabeticalSort, BlockPos playerPos) {
		if (out == null || folder == null || folder.getType() != Waypoint.Type.FOLDER) {
			return;
		}
		boolean memberVisible = anyFolderMemberVisible(folder.getId(), filterActive);
		if (!filteredIds.contains(folder.getId()) && !memberVisible) {
			return;
		}
		out.add(new ListEntry(folder, null, folder.getId(), 0, false, true));

		boolean hidden = isHiddenInList(folder);
		boolean folded = hidden
			|| (!filterActive && foldedFolderIds.contains(folder.getId()) && !closingFolderIds.contains(folder.getId()));
		if (hidden) {
			return;
		}
		if (folded) {
			return;
		}
		appendFolderMembers(out, folder.getId(), filterActive, 1, proximitySort, alphabeticalSort, playerPos);
	}

	private void appendFolderMembers(List<ListEntry> out, String folderId, boolean filterActive, int baseIndent, boolean proximitySort, boolean alphabeticalSort, BlockPos playerPos) {
		if (folderId == null) {
			return;
		}
		FolderData data = wWaypointsClient.waypointManager.getFolderData(folderId);
		if (data == null) {
			return;
		}
		List<Waypoint> members = new ArrayList<>();
		for (String memberId : data.getMemberIds()) {
			if (memberId == null) {
				continue;
			}
			Waypoint member = wWaypointsClient.waypointManager.getById(memberId);
			if (member == null || member.getType() == Waypoint.Type.FOLDER) {
				continue;
			}
			if (member.getType() == Waypoint.Type.GROUP) {
				if (groupVisibleInList(member.getId(), filterActive)) {
					members.add(member);
				}
				continue;
			}
			if (filterActive && !filteredIds.contains(member.getId())) {
				continue;
			}
			members.add(member);
		}
		if (proximitySort) {
			members = sortProximityItems(members, playerPos, filterActive);
		} else if (alphabeticalSort) {
			members = sortAlphabeticalItems(members);
		}
		for (Waypoint member : members) {
			if (member == null) {
				continue;
			}
			if (member.getType() == Waypoint.Type.GROUP) {
				appendGroup(out, member.getId(), folderId, filterActive, baseIndent, proximitySort, alphabeticalSort, playerPos);
			} else {
				out.add(new ListEntry(member, null, folderId, baseIndent, false, false));
			}
		}
	}

	private void appendGroup(List<ListEntry> out, String groupId, String folderId, boolean filterActive, int baseIndent, boolean proximitySort, boolean alphabeticalSort, BlockPos playerPos) {
		if (groupId == null) {
			return;
		}
		Waypoint group = wWaypointsClient.waypointManager.getById(groupId);
		if (group == null || group.getType() != Waypoint.Type.GROUP) {
			return;
		}
		boolean memberVisible = anyGroupMemberVisible(groupId, filterActive);
		if (!filteredIds.contains(groupId) && !memberVisible) {
			return;
		}
		out.add(new ListEntry(group, groupId, folderId, baseIndent, true, false));

		boolean hidden = isHiddenInList(group);
		boolean folded = hidden
			|| (!filterActive && foldedGroupIds.contains(groupId) && !closingGroupIds.contains(groupId));
		if (hidden) {
			return;
		}
		if (folded) {
			return;
		}
		List<Waypoint> members = wWaypointsClient.waypointManager.getGroupMembers(groupId);
		if (proximitySort || alphabeticalSort) {
			List<Waypoint> visibleMembers = new ArrayList<>();
			for (Waypoint member : members) {
				if (member == null) {
					continue;
				}
				if (member.getType() == Waypoint.Type.GROUP) {
					if (groupVisibleInList(member.getId(), filterActive)) {
						visibleMembers.add(member);
					}
					continue;
				}
				if (filterActive && !filteredIds.contains(member.getId())) {
					continue;
				}
				visibleMembers.add(member);
			}
			members = proximitySort
				? sortProximityItems(visibleMembers, playerPos, filterActive)
				: sortAlphabeticalItems(visibleMembers);
		}
		for (Waypoint member : members) {
			if (member == null) {
				continue;
			}
			if (member.getType() == Waypoint.Type.GROUP) {
				appendGroup(out, member.getId(), folderId, filterActive, baseIndent + 1, proximitySort, alphabeticalSort, playerPos);
				continue;
			}
			if (filterActive && !filteredIds.contains(member.getId())) {
				continue;
			}
			out.add(new ListEntry(member, groupId, folderId, baseIndent + 1, false, false));
		}
	}

	// Group view always shows the group's members in the list.

	private boolean anyGroupMemberVisible(String groupId, boolean filterActive) {
		return anyGroupMemberVisible(groupId, filterActive, new java.util.HashSet<>());
	}

	private boolean anyGroupMemberVisible(String groupId, boolean filterActive, java.util.Set<String> visiting) {
		if (groupId == null) {
			return false;
		}
		if (visiting == null) {
			visiting = new java.util.HashSet<>();
		}
		if (!visiting.add(groupId)) {
			return false;
		}
		List<Waypoint> members = wWaypointsClient.waypointManager.getGroupMembers(groupId);
		for (Waypoint member : members) {
			if (member == null) {
				continue;
			}
			if (filteredIds.contains(member.getId())) {
				visiting.remove(groupId);
				return true;
			}
			if (member.getType() == Waypoint.Type.GROUP && anyGroupMemberVisible(member.getId(), filterActive, visiting)) {
				visiting.remove(groupId);
				return true;
			}
		}
		visiting.remove(groupId);
		return false;
	}

	private boolean anyFolderMemberVisible(String folderId, boolean filterActive) {
		if (folderId == null) {
			return false;
		}
		FolderData data = wWaypointsClient.waypointManager.getFolderData(folderId);
		if (data == null) {
			return false;
		}
		for (String memberId : data.getMemberIds()) {
			if (memberId == null) {
				continue;
			}
			if (filteredIds.contains(memberId)) {
				return true;
			}
			Waypoint member = wWaypointsClient.waypointManager.getById(memberId);
			if (member != null && member.getType() == Waypoint.Type.GROUP) {
				if (filteredIds.contains(member.getId()) || anyGroupMemberVisible(member.getId(), filterActive)) {
					return true;
				}
			}
		}
		return false;
	}

	private boolean onListEntryClick(ListEntry entry, double mouseX) {
		pendingMultiSelectClick = false;
		pendingMultiSelectId = null;
		if (entry != null && (entry.groupHeader || entry.folderHeader) && entry.waypoint != null) {
			int indentPixels = entry.indent * 14;
			int foldX0 = listLeft + listInnerPadding + indentPixels;
			int foldW = entry.folderHeader ? FOLDER_FOLD_BUTTON_W : GROUP_FOLD_BUTTON_W;
			if (mouseX >= foldX0 && mouseX <= foldX0 + foldW) {
				if (isSearchActive()) {
					return true;
				}
				if (isHiddenInList(entry.waypoint)) {
					return true;
				}
				String id = entry.waypoint.getId();
				if (entry.folderHeader) {
					boolean wasFolded = foldedFolderIds.contains(id);
					if (wasFolded) {
						foldedFolderIds.remove(id);
						closingFolderIds.remove(id);
						persistFoldedFoldersForCurrentContext();
						setFolderAnimTarget(id, true);
						applySearchFilter();
						rebuildList();
						updateActionButtons();
					} else {
						closingFolderIds.add(id);
						setFolderAnimTarget(id, false);
					}
					wWaypointsClient.saveWaypoints();
				} else {
					boolean wasFolded = foldedGroupIds.contains(id);
					if (wasFolded) {
						foldedGroupIds.remove(id);
						closingGroupIds.remove(id);
						persistFoldedGroupsForCurrentContext();
						setGroupAnimTarget(id, true);
						applySearchFilter();
						rebuildList();
						updateActionButtons();
					} else {
						closingGroupIds.add(id);
						setGroupAnimTarget(id, false);
					}
					wWaypointsClient.saveWaypoints();
				}
				return true;
			}
		}
		Waypoint waypoint = entry.waypoint;
		boolean shift = isShiftDown();
		if (shift) {
			if (waypoint != null) {
				if (isWaypointSelected(waypoint)) {
					shiftDeselectWaypoint(waypoint);
					return false;
				}
				if (selected != null && multiSelectedIds.isEmpty()) {
					multiSelectedIds.add(selected.getId());
				}
				if (!canAddToMultiSelection(waypoint)) {
					return false;
				}
				if (!multiSelectedIds.contains(waypoint.getId())) {
					multiSelectedIds.add(waypoint.getId());
				}
				updateActionButtons();
				rebuildList();
			}
			return false;
		}
		if (waypoint != null && multiSelectedIds.size() > 1 && multiSelectedIds.contains(waypoint.getId())) {
			pendingMultiSelectClick = true;
			pendingMultiSelectId = waypoint.getId();
			selectWaypoint(waypoint);
			return true;
		}
		clearMultiSelection();
		selectWaypoint(waypoint);
		return true;
	}

	private boolean isWaypointSelected(Waypoint waypoint) {
		if (waypoint == null || waypoint.getId() == null) {
			return false;
		}
		return (selected != null && waypoint.getId().equals(selected.getId())) || multiSelectedIds.contains(waypoint.getId());
	}

	private void shiftDeselectWaypoint(Waypoint waypoint) {
		if (waypoint == null || waypoint.getId() == null) {
			return;
		}
		String removedId = waypoint.getId();
		boolean wasPrimary = selected != null && removedId.equals(selected.getId());
		multiSelectedIds.remove(removedId);
		if (multiSelectedIds.isEmpty()) {
			if (wasPrimary) {
				selected = null;
				selectedSnapshot = null;
				enterCreateMode(false);
			}
			updateActionButtons();
			rebuildList();
			return;
		}
		List<Waypoint> remaining = getMultiSelectedWaypoints();
		if (remaining.size() == 1) {
			multiSelectedIds.clear();
			selectWaypoint(remaining.get(0));
			updateActionButtons();
			rebuildList();
			return;
		}
		if (wasPrimary || selected == null || !multiSelectedIds.contains(selected.getId())) {
			selectWaypoint(remaining.get(0));
		}
		updateActionButtons();
		rebuildList();
	}

	private void startMarqueeSelection(double mouseX, double mouseY) {
		marqueeActive = true;
		marqueeDragging = false;
		marqueeAdditive = isShiftDown();
		marqueeStartX = (int) mouseX;
		marqueeStartY = (int) mouseY;
		marqueeEndX = marqueeStartX;
		marqueeEndY = marqueeStartY;
		marqueeStartContentY = (mouseY - listTop) + listScroll;
		marqueeEndContentY = marqueeStartContentY;

		marqueeBaseSelectedIds.clear();
		if (marqueeAdditive) {
			marqueeBaseSelectedIds.addAll(multiSelectedIds);
		} else {
			clearMultiSelection();
		}
	}

	private void updateMarquee(double mouseX, double mouseY) {
		marqueeEndX = (int) mouseX;
		marqueeEndY = (int) mouseY;
		marqueeEndContentY = (mouseY - listTop) + listScroll;
		int dist = Math.abs(marqueeEndX - marqueeStartX) + Math.abs(marqueeEndY - marqueeStartY);
		if (dist > 3) {
			marqueeDragging = true;
		}
		if (marqueeDragging) {
			applyMarqueeSelection();
		}
	}

	private void finishMarqueeSelection() {
		if (!marqueeDragging) {
			if (!marqueeAdditive) {
				clearMultiSelection();
			}
		} else {
			applyMarqueeSelection();
		}
		marqueeActive = false;
		marqueeDragging = false;
	}

	private void applyMarqueeSelection() {
		int minX = Math.min(marqueeStartX, marqueeEndX);
		int maxX = Math.max(marqueeStartX, marqueeEndX);
		double minY = Math.min(marqueeStartContentY, marqueeEndContentY);
		double maxY = Math.max(marqueeStartContentY, marqueeEndContentY);

		multiSelectedIds.clear();
		multiSelectedIds.addAll(marqueeBaseSelectedIds);
		for (int i = 0; i < listEntries.size(); i++) {
			ListEntry entry = listEntries.get(i);
			if (entry == null) {
				continue;
			}
			if (entry.waypoint == null) {
				continue;
			}

			double rowTop = i * (double) listSpacing;
			double rowBottom = rowTop + listRowHeight;
			boolean intersects = maxX >= listLeft && minX <= (listLeft + listWidth) && maxY >= rowTop && minY <= rowBottom;
			if (intersects) {
				multiSelectedIds.add(entry.waypoint.getId());
			}
		}
		updateActionButtons();
	}

	private int rowTopForIndex(int index) {
		ensureLayoutCache();
		if (layoutRowTops == null || index < 0 || index >= layoutRowTops.length) {
			return (int) Math.round(listTop - listScroll + index * listSpacing);
		}
		return (int) Math.round(layoutRowTops[index]);
	}

	private void toggleMultiSelect(Waypoint waypoint) {
		if (waypoint == null) {
			return;
		}
		String id = waypoint.getId();
		if (multiSelectedIds.contains(id)) {
			multiSelectedIds.remove(id);
		} else {
			if (!canAddToMultiSelection(waypoint)) {
				return;
			}
			multiSelectedIds.add(id);
		}
		updateActionButtons();
		rebuildList();
	}

	private void clearMultiSelection() {
		if (multiSelectedIds.isEmpty()) {
			return;
		}
		multiSelectedIds.clear();
		updateActionButtons();
		rebuildList();
	}

	private void setPassiveSelectedId(String waypointId) {
		passiveSelectedId = (waypointId != null && !waypointId.isBlank()) ? waypointId : null;
	}

	private boolean canAddToMultiSelection(Waypoint candidate) {
		return candidate != null;
	}


	private boolean isShiftDown() {
		if (this.minecraft == null) {
			return false;
		}
		Window window = this.minecraft.getWindow();
		return InputConstants.isKeyDown(window, GLFW.GLFW_KEY_LEFT_SHIFT)
			|| InputConstants.isKeyDown(window, GLFW.GLFW_KEY_RIGHT_SHIFT);
	}

	private UiDropdown<MultiAction> buildMultiActionButton(List<MultiAction> actions) {
		List<MultiAction> values = actions.isEmpty() ? List.of(MultiAction.GROUP) : actions;
		int rightWidth = actionDeleteWidth + actionGap + actionApplyWidth;
		int width = Math.max(0, listWidth - rightWidth - actionGap);
		UiDropdown<MultiAction> button = new UiDropdown<>(
			listLeft,
			actionRowY,
			width,
			actionRowHeight,
			values,
			multiAction,
			action -> action != null ? ("Action: " + action.label) : "",
			value -> multiAction = value
		);
		if (!actions.isEmpty() && !actions.contains(multiAction)) {
			multiAction = actions.get(0);
			button.setValue(multiAction);
		}
		button.active = !actions.isEmpty();
		lastMultiActions = new ArrayList<>(actions);
		return button;
	}

	private void refreshMultiActionButton(List<MultiAction> actions) {
		if (multiActionButton != null && actions.equals(lastMultiActions)) {
			if (!actions.isEmpty() && !actions.contains(multiAction)) {
				multiAction = actions.get(0);
				multiActionButton.setValue(multiAction);
			}
			multiActionButton.active = !actions.isEmpty();
			return;
		}
		if (multiActionButton != null) {
			this.removeWidget(multiActionButton);
		}
		multiActionButton = buildMultiActionButton(actions);
		addRenderableWidget(multiActionButton);
	}

	private void applyMultiAction() {
		applyMultiAction(multiAction, getMultiSelectedWaypoints());
	}

	private void applyMultiAction(MultiAction action, List<Waypoint> selection) {
		List<MultiAction> options = getAvailableMultiActions(selection);
		if (options.isEmpty() || selection.isEmpty()) {
			return;
		}
		if (!options.contains(action)) {
			action = options.get(0);
		}

		String commonGroupId = commonGroupId(selection);
		Waypoint result = null;
		if (action == MultiAction.CONNECT && selection.size() == 2) {
			result = wWaypointsClient.waypointManager.connectWaypoints(selection.get(0), selection.get(1));
		} else if (action == MultiAction.GROUP) {
			result = wWaypointsClient.waypointManager.createGroup("", selection);
		}

		if (result == null) {
			return;
		}
		ModConfig cfg = wWaypointsClient.getConfig();
		if (result.getType() == Waypoint.Type.GROUP && cfg != null && cfg.groupDefaults != null) {
			ModConfig.TypeDefaults d = cfg.groupDefaults;
			result.setDisplayMode(d.displayMode != null ? d.displayMode : Waypoint.DisplayMode.LABEL_ONLY);
			boolean useStylist = !d.overrideLabelStylist;
			Waypoint.LabelType lt = useStylist
				? ((cfg.defaultLabelType != null && cfg.defaultLabelType != Waypoint.LabelType.NONE) ? cfg.defaultLabelType : Waypoint.LabelType.INITIAL)
				: ((d.labelType != null && d.labelType != Waypoint.LabelType.NONE) ? d.labelType : Waypoint.LabelType.TEXT);
			result.setLabelType(lt);
			if (useStylist) {
				result.clearShowDistanceOverride();
			}
			result.setRenderThroughWallsOverride(d.blockThroughWalls);
			if (d.outlineOpacityPercent >= 0) result.setOutlineOpacityPercentOverride(d.outlineOpacityPercent); else result.clearOutlineOpacityPercentOverride();
			if (d.fillOpacityPercent >= 0) result.setFillOpacityPercentOverride(d.fillOpacityPercent); else result.clearFillOpacityPercentOverride();
			if (d.outlineThickness != null && Float.isFinite(d.outlineThickness)) {
				result.setOutlineThicknessOverride(d.outlineThickness);
			} else {
				result.clearOutlineThicknessOverride();
			}
			result.clearIconScaleOverride();
			applyDefaultLabelPreset(result, d);
			if (d.colorRule == ModConfig.DefaultColorRule.FIXED) {
				result.setColor(d.fixedColorRgb);
			} else if (d.colorRule == ModConfig.DefaultColorRule.RANDOM) {
				result.setColor(wWaypointsClient.pickNewWaypointColor(Waypoint.Type.GROUP));
			}
		}
		if (commonGroupId != null && action != MultiAction.GROUP) {
			Waypoint group = wWaypointsClient.waypointManager.getById(commonGroupId);
			if (group != null && group.getType() == Waypoint.Type.GROUP) {
				wWaypointsClient.waypointManager.addMemberToGroup(group, result);
			}
		}
		wWaypointsClient.saveWaypoints();
		applySearchFilter();
		clearMultiSelection();
		selectWaypoint(result);
	}

	private void combineSelectedClumps(List<Waypoint> selection) {
		if (selection == null || selection.size() < 2) {
			return;
		}
		Waypoint result = wWaypointsClient.waypointManager.combineClumps(selection);
		if (result == null) {
			return;
		}
		wWaypointsClient.saveWaypoints();
		applySearchFilter();
		clearMultiSelection();
		selectWaypoint(result);
	}

	private void deleteMultiSelected() {
		deleteSelection(getMultiSelectedWaypoints());
	}

	private void beginDeleteAnimation(List<Waypoint> selection) {
		if (selection == null || selection.isEmpty()) {
			return;
		}
		// Avoid overlapping delete operations. If another delete is pending, commit it immediately.
		if (pendingDeleteCommitAtMs > 0L && pendingDeleteSelection != null && !pendingDeleteSelection.isEmpty()) {
			deleteSelectionInternal(pendingDeleteSelection);
			pendingDeleteSelection = null;
			pendingDeleteCommitAtMs = 0L;
			deleteAnimStartAtMs.clear();
		}
		if (!UiAnimations.enabled()) {
			deleteSelectionInternal(selection);
			pendingDeleteSelection = null;
			pendingDeleteCommitAtMs = 0L;
			deleteAnimStartAtMs.clear();
			return;
		}

		long now = System.currentTimeMillis();
		pendingDeleteSelection = selection;
		pendingDeleteCommitAtMs = now + 160L;
		deleteAnimStartAtMs.clear();
		for (Waypoint wp : selection) {
			if (wp != null && wp.getId() != null && !wp.getId().isBlank()) {
				deleteAnimStartAtMs.put(wp.getId(), now);
			}
		}
		blockUiInputForMs(160L);
	}

	private void deleteSelection(List<Waypoint> selection) {
		if (selection.isEmpty()) {
			return;
		}
		List<Waypoint> expanded = expandSelectionForDeletion(selection);
		boolean hasLocked = expanded.stream().anyMatch(Waypoint::isLocked);
		if (hasLocked && this.minecraft != null) {
			this.minecraft.setScreen(new ConfirmScreen(confirmed -> {
				if (confirmed) {
					beginDeleteAnimation(expanded);
				}
				if (this.minecraft != null) {
					this.minecraft.setScreen(this);
				}
			}, Component.literal("Delete locked waypoints?"), Component.literal("Your selection includes locked waypoints, are you sure that you want to delete them? You can undo with Ctrl+Z.")));
			return;
		}
		beginDeleteAnimation(expanded);
	}

	private void confirmDeleteSelection(List<Waypoint> selection) {
		if (selection == null || selection.isEmpty() || this.minecraft == null) {
			return;
		}
		List<Waypoint> expanded = expandSelectionForDeletion(selection);
		boolean hasLocked = expanded.stream().anyMatch(Waypoint::isLocked);
		String title = selection.size() == 1 ? "Delete waypoint?" : ("Delete " + selection.size() + " selected?");
		String msg = hasLocked
			? "Your selection includes locked waypoints. You can undo with Ctrl+Z."
			: "You can undo with Ctrl+Z.";
		this.minecraft.setScreen(new ConfirmScreen(confirmed -> {
			if (confirmed) {
				beginDeleteAnimation(expanded);
			}
			if (this.minecraft != null) {
				this.minecraft.setScreen(this);
			}
		}, Component.literal(title), Component.literal(msg)));
	}

	private List<Waypoint> expandSelectionForDeletion(List<Waypoint> selection) {
		if (selection == null || selection.isEmpty() || wWaypointsClient.waypointManager == null) {
			return selection != null ? selection : List.of();
		}
		java.util.Set<String> ids = new java.util.HashSet<>();
		java.util.ArrayDeque<String> queue = new java.util.ArrayDeque<>();
		for (Waypoint wp : selection) {
			if (wp == null || wp.getId() == null) continue;
			if (ids.add(wp.getId()) && (wp.getType() == Waypoint.Type.GROUP || wp.getType() == Waypoint.Type.FOLDER)) {
				queue.add(wp.getId());
			}
		}

		while (!queue.isEmpty()) {
			String id = queue.removeFirst();
			Waypoint container = wWaypointsClient.waypointManager.getById(id);
			if (container == null) continue;
			if (container.getType() == Waypoint.Type.GROUP) {
				GroupData data = wWaypointsClient.waypointManager.getGroupData(id);
				if (data == null) continue;
				for (String memberId : data.getMemberIds()) {
					if (memberId == null || memberId.isBlank()) continue;
					if (!ids.add(memberId)) continue;
					Waypoint member = wWaypointsClient.waypointManager.getById(memberId);
					if (member != null && (member.getType() == Waypoint.Type.GROUP || member.getType() == Waypoint.Type.FOLDER)) {
						queue.add(memberId);
					}
				}
			} else if (container.getType() == Waypoint.Type.FOLDER) {
				FolderData data = wWaypointsClient.waypointManager.getFolderData(id);
				if (data == null) continue;
				for (String memberId : data.getMemberIds()) {
					if (memberId == null || memberId.isBlank()) continue;
					if (!ids.add(memberId)) continue;
					Waypoint member = wWaypointsClient.waypointManager.getById(memberId);
					if (member != null && (member.getType() == Waypoint.Type.GROUP || member.getType() == Waypoint.Type.FOLDER)) {
						queue.add(memberId);
					}
				}
			}
		}

		java.util.List<Waypoint> expanded = new java.util.ArrayList<>();
		for (Waypoint wp : wWaypointsClient.waypointManager.getInternal()) {
			if (wp != null && wp.getId() != null && ids.contains(wp.getId())) {
				expanded.add(wp);
			}
		}
		return expanded;
	}

	private void selectAllInScope() {
		if (listEntries.isEmpty()) {
			return;
		}
		multiSelectedIds.clear();
		for (ListEntry entry : listEntries) {
			if (entry == null || entry.waypoint == null) {
				continue;
			}
			multiSelectedIds.add(entry.waypoint.getId());
		}
		updateActionButtons();
		rebuildList();
	}

	private List<Waypoint> currentSelection() {
		if (!multiSelectedIds.isEmpty()) {
			return getMultiSelectedWaypoints();
		}
		if (selected != null) {
			return List.of(selected);
		}
		return List.of();
	}

	private java.util.Set<String> expandSelectionIdsForClipboard(List<Waypoint> selection) {
		java.util.Set<String> ids = new java.util.HashSet<>();
		if (selection == null || selection.isEmpty()) {
			return ids;
		}
		java.util.ArrayDeque<String> containerQueue = new java.util.ArrayDeque<>();
		for (Waypoint wp : selection) {
			if (wp == null || wp.getId() == null) continue;
			if (ids.add(wp.getId()) && (wp.getType() == Waypoint.Type.GROUP || wp.getType() == Waypoint.Type.FOLDER)) {
				containerQueue.add(wp.getId());
			}
		}

		while (!containerQueue.isEmpty()) {
			String id = containerQueue.removeFirst();
			Waypoint container = wWaypointsClient.waypointManager.getById(id);
			if (container == null) continue;
			if (container.getType() == Waypoint.Type.GROUP) {
				GroupData group = wWaypointsClient.waypointManager.getGroupsByIdInternal().get(id);
				if (group == null) continue;
				for (String memberId : group.getMemberIds()) {
					if (memberId == null || memberId.isBlank()) continue;
					if (!ids.add(memberId)) continue;
					Waypoint member = wWaypointsClient.waypointManager.getById(memberId);
					if (member != null && (member.getType() == Waypoint.Type.GROUP || member.getType() == Waypoint.Type.FOLDER)) {
						containerQueue.add(memberId);
					}
				}
			} else if (container.getType() == Waypoint.Type.FOLDER) {
				FolderData folder = wWaypointsClient.waypointManager.getFoldersByIdInternal().get(id);
				if (folder == null) continue;
				for (String memberId : folder.getMemberIds()) {
					if (memberId == null || memberId.isBlank()) continue;
					if (!ids.add(memberId)) continue;
					Waypoint member = wWaypointsClient.waypointManager.getById(memberId);
					if (member != null && (member.getType() == Waypoint.Type.GROUP || member.getType() == Waypoint.Type.FOLDER)) {
						containerQueue.add(memberId);
					}
				}
			}
		}
		return ids;
	}

	private record ClipboardPayload(String json, java.util.Set<String> ids, int count) {}

	private ClipboardPayload buildClipboardPayload() {
		if (this.minecraft == null) {
			return null;
		}
		List<Waypoint> selection = currentSelection();
		if (selection.isEmpty()) {
			return null;
		}
		java.util.Set<String> idsToCopy = expandSelectionIdsForClipboard(selection);
		if (idsToCopy.isEmpty()) {
			return null;
		}

		java.util.List<Waypoint> ordered = new java.util.ArrayList<>();
		for (Waypoint wp : wWaypointsClient.waypointManager.getInternal()) {
			if (wp != null && idsToCopy.contains(wp.getId())) {
				ordered.add(wp);
			}
		}
		String json = WaypointClipboard.toClipboardJson(
			ordered,
			wWaypointsClient.waypointManager.getClumpsByIdInternal(),
			wWaypointsClient.waypointManager.getGroupsByIdInternal(),
			wWaypointsClient.waypointManager.getFoldersByIdInternal()
		);
		if (json == null || json.isBlank()) {
			return null;
		}
		return new ClipboardPayload(json, idsToCopy, ordered.size());
	}

	private boolean copySelectionToClipboard() {
		ClipboardPayload payload = buildClipboardPayload();
		if (payload == null) {
			return false;
		}
		try {
			this.minecraft.keyboardHandler.setClipboard(payload.json());
			pendingCutClipboard = null;
			pendingCutIds.clear();
			showStatusToast("Copied " + payload.count() + " waypoint" + (payload.count() == 1 ? "" : "s") + ".");
			return true;
		} catch (Exception e) {
			showStatusToast("Clipboard copy failed.");
			return true;
		}
	}

	private boolean cutSelectionToClipboard() {
		List<Waypoint> selection = currentSelection();
		if (selection.isEmpty()) {
			return false;
		}
		List<Waypoint> expanded = expandSelectionForDeletion(selection);
		boolean hasLocked = expanded.stream().anyMatch(Waypoint::isLocked);
		if (hasLocked) {
			showStatusToast("Cannot cut locked items.");
			return true;
		}
		ClipboardPayload payload = buildClipboardPayload();
		if (payload == null) {
			return false;
		}
		try {
			this.minecraft.keyboardHandler.setClipboard(payload.json());
			showStatusToast("Cut " + payload.count() + " waypoint" + (payload.count() == 1 ? "" : "s") + ".");
			pendingCutClipboard = null;
			pendingCutIds.clear();
			deleteSelectionInternal(expanded);
			return true;
		} catch (Exception e) {
			showStatusToast("Clipboard copy failed.");
			return true;
		}
	}

	private void copySelectedCoordsToClipboard() {
		if (this.minecraft == null) {
			return;
		}
		if (multiSelectedIds.size() > 1) {
			return;
		}
		int x;
		int y;
		int z;
		if (selected == null) {
			BlockPos pos = readPosFromFields();
			if (pos == null) {
				showStatusToast("Enter coordinates first.");
				return;
			}
			x = pos.getX();
			y = pos.getY();
			z = pos.getZ();
		} else if (selected.getType() == Waypoint.Type.CLUMP) {
			double[] avg = wWaypointsClient.waypointManager.clumpAverage(selected.getId());
			if (avg != null) {
				x = (int) Math.round(avg[0]);
				y = (int) Math.round(avg[1]);
				z = (int) Math.round(avg[2]);
			} else {
				x = selected.getX();
				y = selected.getY();
				z = selected.getZ();
			}
		} else if (selected.getType() == Waypoint.Type.NORMAL) {
			x = selected.getX();
			y = selected.getY();
			z = selected.getZ();
		} else {
			return;
		}
		String coords = x + " " + y + " " + z;
		try {
			this.minecraft.keyboardHandler.setClipboard(coords);
			showStatusToast("Copied coords.");
		} catch (Exception e) {
			showStatusToast("Clipboard copy failed.");
		}
	}

	private static String sanitizeCoordPasteNamePrefix(String prefixRaw) {
		if (prefixRaw == null) {
			return "";
		}
		String t = prefixRaw.trim();
		while (!t.isEmpty()) {
			char c = t.charAt(t.length() - 1);
			if (c == '(' || c == '[' || c == '{' || c == ':' || c == ',' || c == '-' || c == '–' || c == '—') {
				t = t.substring(0, t.length() - 1).trim();
				continue;
			}
			break;
		}
		return t;
	}

	private boolean tryPasteCoordsIntoCreateDraftFromClipboard() {
		if (this.minecraft == null || selected != null) {
			return false;
		}
		if (nameField == null || xField == null || yField == null || zField == null) {
			return false;
		}
		if (!nameField.visible || !xField.visible || !yField.visible || !zField.visible) {
			return false;
		}

		String text;
		try {
			text = this.minecraft.keyboardHandler.getClipboard();
		} catch (Exception e) {
			return false;
		}
		if (text == null) {
			return false;
		}
		String raw = text.trim();
		if (raw.isEmpty()) {
			return false;
		}
		char first = raw.charAt(0);
		if (first == '{' || first == '[') {
			return false;
		}

		var m = COORDS_TRIPLE.matcher(raw);
		if (!m.find()) {
			return false;
		}

		int x;
		int y;
		int z;
		try {
			x = Integer.parseInt(m.group(1));
			y = Integer.parseInt(m.group(2));
			z = Integer.parseInt(m.group(3));
		} catch (NumberFormatException e) {
			return false;
		}

		BlockPos newPos = new BlockPos(x, y, z);
		Waypoint occupied = wWaypointsClient.waypointManager.getWaypointAt(newPos);
		if (occupied != null && occupied.getId() != null) {
			showStatusToast("That location already has a waypoint.");
			return true;
		}

		String prefix = raw.substring(0, m.start());
		String nameCandidate = sanitizeCoordPasteNamePrefix(prefix);
		if (nameCandidate.isEmpty()) {
			nameCandidate = "Pasted Waypoint";
		}

		suppressFieldUpdates = true;
		nameField.setValue(nameCandidate);
		xField.setValue(Integer.toString(newPos.getX()));
		yField.setValue(Integer.toString(newPos.getY()));
		zField.setValue(Integer.toString(newPos.getZ()));
		suppressFieldUpdates = false;

		updateActionButtons();
		showStatusToast("Pasted coords.");
		return true;
	}

	private boolean tryPasteCoordsIntoSelectedNormalFromClipboard() {
		if (this.minecraft == null || selected == null) {
			return false;
		}
		if (selected.getType() != Waypoint.Type.NORMAL) {
			return false;
		}
		if (multiSelectedIds.size() > 1) {
			return false;
		}
		if (isSelectedLockedIncludingContainers()) {
			showStatusToast(lockedEditTooltip().getString());
			return true;
		}

		String text;
		try {
			text = this.minecraft.keyboardHandler.getClipboard();
		} catch (Exception e) {
			return false;
		}
		if (text == null) {
			return false;
		}
		String raw = text.trim();
		if (raw.isEmpty()) {
			return false;
		}
		char first = raw.charAt(0);
		if (first == '{' || first == '[') {
			return false;
		}

		var m = COORDS_TRIPLE.matcher(raw);
		if (!m.find()) {
			return false;
		}

		int x;
		int y;
		int z;
		try {
			x = Integer.parseInt(m.group(1));
			y = Integer.parseInt(m.group(2));
			z = Integer.parseInt(m.group(3));
		} catch (NumberFormatException e) {
			return false;
		}

		BlockPos newPos = new BlockPos(x, y, z);
		Waypoint occupied = wWaypointsClient.waypointManager.getWaypointAt(newPos);
		if (occupied != null && occupied.getId() != null && !occupied.getId().equals(selected.getId())) {
			showStatusToast("That location already has a waypoint.");
			return true;
		}

		String prefix = raw.substring(0, m.start());
		String nameCandidate = sanitizeCoordPasteNamePrefix(prefix);
		String priorName = selected.getName() != null ? selected.getName().trim() : "";
		boolean changeName = !nameCandidate.isEmpty() && !nameCandidate.equals(priorName);
		boolean changePos = !newPos.equals(selected.getPosition());

		if (changeName || changePos) {
			pushUndoStateForEditIfNeeded("paste-coords");
			if (changeName) {
				selected.setName(nameCandidate);
			}
			if (changePos) {
				selected.setPosition(newPos);
			}
			markDirty();
		}

		suppressFieldUpdates = true;
		if (changeName && nameField != null) {
			nameField.setValue(nameCandidate);
		}
		if (xField != null) xField.setValue(Integer.toString(newPos.getX()));
		if (yField != null) yField.setValue(Integer.toString(newPos.getY()));
		if (zField != null) zField.setValue(Integer.toString(newPos.getZ()));
		suppressFieldUpdates = false;

		updateActionButtons();
		rebuildList();
		showStatusToast("Pasted coords.");
		return true;
	}

	private boolean tryPasteImportFromClipboard() {
		if (this.minecraft == null) {
			return false;
		}
		String text;
		try {
			text = this.minecraft.keyboardHandler.getClipboard();
		} catch (Exception e) {
			showStatusToast("Clipboard read failed.");
			return true;
		}
		if (pendingCutClipboard != null && !pendingCutClipboard.equals(text)) {
			pendingCutClipboard = null;
			pendingCutIds.clear();
		}
		WaypointClipboard.Parsed parsed = WaypointClipboard.parse(text);
		if (parsed == null || parsed.waypoints() == null || parsed.waypoints().isEmpty()) {
			return false;
		}
		boolean applyCut = pendingCutClipboard != null && pendingCutClipboard.equals(text);
		int imported = importWaypointsFromClipboardParsed(parsed, applyCut);
		if (imported > 0) {
			showStatusToast("Imported " + imported + " waypoint" + (imported == 1 ? "" : "s") + ".");
		} else {
			showStatusToast("Import failed.");
		}
		return true;
	}

	private int importWaypointsFromClipboardParsed(WaypointClipboard.Parsed parsed, boolean applyCut) {
		if (parsed == null || parsed.waypoints() == null || parsed.waypoints().isEmpty()) {
			return 0;
		}
		pushUndoState();

		var mgr = wWaypointsClient.waypointManager;
		java.util.List<Waypoint> newWaypoints = new java.util.ArrayList<>(mgr.getInternal());
		java.util.Map<String, com.wwaypoints.client.ClumpData> newClumps = new java.util.HashMap<>(mgr.getClumpsByIdInternal());
		java.util.Map<String, GroupData> newGroups = new java.util.HashMap<>(mgr.getGroupsByIdInternal());
		java.util.Map<String, FolderData> newFolders = new java.util.HashMap<>(mgr.getFoldersByIdInternal());

		java.util.Map<String, String> idMap = new java.util.HashMap<>();
		java.util.Set<String> occupiedKeys = new java.util.HashSet<>();
		for (Waypoint existing : newWaypoints) {
			if (existing == null) {
				continue;
			}
			if (existing.getType() != Waypoint.Type.NORMAL && existing.getType() != Waypoint.Type.CLUMP) {
				continue;
			}
			occupiedKeys.add(existing.getType() + "|" + existing.getX() + "|" + existing.getY() + "|" + existing.getZ());
		}
		int skippedOverlapCount = 0;
		for (Waypoint src : parsed.waypoints()) {
			if (src == null || src.getId() == null) continue;
			if (src.getType() == Waypoint.Type.NORMAL || src.getType() == Waypoint.Type.CLUMP) {
				String key = src.getType() + "|" + src.getX() + "|" + src.getY() + "|" + src.getZ();
				if (!occupiedKeys.add(key)) {
					skippedOverlapCount++;
					continue;
				}
			}
			idMap.put(src.getId(), java.util.UUID.randomUUID().toString());
		}

		java.util.Map<String, Waypoint> newWaypointByNewId = new java.util.HashMap<>();
		java.util.List<Waypoint> imported = new java.util.ArrayList<>();
		for (Waypoint src : parsed.waypoints()) {
			if (src == null || src.getId() == null) continue;
			String newId = idMap.get(src.getId());
			if (newId == null) continue;
			Waypoint dst = copyWaypointWithNewId(src, newId);
			if (dst == null) continue;
			newWaypointByNewId.put(newId, dst);
			imported.add(dst);
			newWaypoints.add(dst);
		}
		if (imported.isEmpty()) {
			if (skippedOverlapCount > 0) {
				showStatusToast("Skipped " + skippedOverlapCount + " overlapping waypoint" + (skippedOverlapCount == 1 ? "" : "s") + ".");
			}
			return 0;
		}

		for (Waypoint src : parsed.waypoints()) {
			if (src == null || src.getId() == null) continue;
			String newId = idMap.get(src.getId());
			if (newId == null) continue;

			if (src.getType() == Waypoint.Type.CLUMP) {
				com.wwaypoints.client.ClumpData srcClump = parsed.clumpsById() != null ? parsed.clumpsById().get(src.getId()) : null;
				com.wwaypoints.client.ClumpData dstClump = new com.wwaypoints.client.ClumpData(newId);
				if (srcClump != null) {
					dstClump.setOpen(srcClump.isOpen());
					for (com.wwaypoints.client.ClumpData.Member m : srcClump.getMembersByPos().values()) {
						if (m == null || m.pos() == null) continue;
						BlockPos pos = new BlockPos(m.pos().getX(), m.pos().getY(), m.pos().getZ());
						dstClump.putMember(new com.wwaypoints.client.ClumpData.Member(pos, m.name(), m.color(), m.iconId()));
					}
				} else {
					dstClump.setOpen(true);
				}

				Waypoint dstWp = newWaypointByNewId.get(newId);
				if (dstWp != null) {
					dstClump.setAllColor(dstWp.getColor());
					dstClump.setAllIcon(dstWp.getIconId());
				}
				newClumps.put(newId, dstClump);
			}

			if (src.getType() == Waypoint.Type.GROUP) {
				GroupData srcGroup = parsed.groupsById() != null ? parsed.groupsById().get(src.getId()) : null;
				GroupData dstGroup = new GroupData(newId);
				if (srcGroup != null) {
					for (String memberId : srcGroup.getMemberIds()) {
						if (memberId == null || memberId.isBlank()) continue;
						String mapped = idMap.get(memberId);
						if (mapped != null && !mapped.isBlank()) {
							dstGroup.addMember(mapped);
						}
					}
				}
				newGroups.put(newId, dstGroup);
			}

			if (src.getType() == Waypoint.Type.FOLDER) {
				FolderData srcFolder = parsed.foldersById() != null ? parsed.foldersById().get(src.getId()) : null;
				FolderData dstFolder = new FolderData(newId);
				if (srcFolder != null) {
					for (String memberId : srcFolder.getMemberIds()) {
						if (memberId == null || memberId.isBlank()) continue;
						String mapped = idMap.get(memberId);
						if (mapped != null && !mapped.isBlank()) {
							dstFolder.addMember(mapped);
						}
					}
				}
				newFolders.put(newId, dstFolder);
			}
		}

		for (GroupData group : newGroups.values()) {
			if (group == null) continue;
			java.util.List<String> snapshot = new java.util.ArrayList<>(group.getMemberIds());
			for (String memberId : snapshot) {
				Waypoint member = newWaypointByNewId.get(memberId);
				if (member == null) continue;
				if (member.getType() == Waypoint.Type.GROUP || member.getType() == Waypoint.Type.FOLDER) {
					group.removeMember(memberId);
				}
			}
		}

		for (FolderData folder : newFolders.values()) {
			if (folder == null) continue;
			java.util.List<String> snapshot = new java.util.ArrayList<>(folder.getMemberIds());
			for (String memberId : snapshot) {
				Waypoint member = newWaypointByNewId.get(memberId);
				if (member != null && member.getType() == Waypoint.Type.FOLDER) {
					folder.removeMember(memberId);
				}
			}
		}

		mgr.replaceAll(newWaypoints, newClumps, newGroups, newFolders);
		WaypointMenuNavigation.State n = nav();
		WaypointMenuNavigation.ScopeType scope = n != null ? n.activeType() : WaypointMenuNavigation.ScopeType.ROOT;
		String scopeId = n != null ? n.activeId() : null;
		String targetGroupId = null;
		String targetFolderId = null;
		if (scope == WaypointMenuNavigation.ScopeType.FOLDER) {
			targetFolderId = scopeId;
		} else if (scope == WaypointMenuNavigation.ScopeType.GROUP) {
			targetGroupId = scopeId;
			targetFolderId = targetGroupId != null ? mgr.getFolderIdForWaypoint(targetGroupId) : null;
		} else if (scope == WaypointMenuNavigation.ScopeType.ITEM && scopeId != null) {
			targetGroupId = mgr.getGroupIdForWaypoint(scopeId);
			targetFolderId = targetGroupId != null ? mgr.getFolderIdForWaypoint(targetGroupId) : mgr.getFolderIdForWaypoint(scopeId);
		}
		Waypoint targetGroup = targetGroupId != null ? mgr.getById(targetGroupId) : null;
		if (targetGroup != null && targetGroup.getType() != Waypoint.Type.GROUP) {
			targetGroup = null;
		}
		Waypoint targetFolder = targetFolderId != null ? mgr.getById(targetFolderId) : null;
		if (targetFolder != null && targetFolder.getType() != Waypoint.Type.FOLDER) {
			targetFolder = null;
		}

		if (targetGroup != null) {
			for (Waypoint wp : imported) {
				if (wp == null) continue;
				if (wp.getType() != Waypoint.Type.NORMAL && wp.getType() != Waypoint.Type.CLUMP) continue;
				if (mgr.getGroupIdForWaypoint(wp.getId()) != null) continue;
				mgr.addMemberToGroup(targetGroup, wp);
			}
		}
		if (targetFolder != null) {
			for (Waypoint wp : imported) {
				if (wp == null) continue;
				if (wp.getType() == Waypoint.Type.FOLDER) continue;
				if (wp.getType() != Waypoint.Type.GROUP) {
					if (mgr.getGroupIdForWaypoint(wp.getId()) != null) {
						continue;
					}
				}
				if (mgr.getFolderIdForWaypoint(wp.getId()) != null) {
					continue;
				}
				mgr.addMemberToFolder(targetFolder, wp);
			}
		}

		if (applyCut && pendingCutClipboard != null && !pendingCutIds.isEmpty()) {
			for (String id : pendingCutIds) {
				Waypoint toRemove = mgr.getById(id);
				if (toRemove != null) {
					mgr.removeWaypoint(toRemove);
				}
			}
			pendingCutClipboard = null;
			pendingCutIds.clear();
		}

		wWaypointsClient.saveWaypoints();
		applySearchFilter();
		if (skippedOverlapCount > 0) {
			showStatusToast("Skipped " + skippedOverlapCount + " overlapping waypoint" + (skippedOverlapCount == 1 ? "" : "s") + ".");
		}

		multiSelectedIds.clear();
		for (Waypoint wp : imported) {
			if (wp != null) {
				multiSelectedIds.add(wp.getId());
			}
		}
		updateActionButtons();
		rebuildList();
		requestRefresh();
		return imported.size();
	}

	private static Waypoint copyWaypointWithNewId(Waypoint src, String newId) {
		if (src == null || newId == null || newId.isBlank()) {
			return null;
		}
		BlockPos pos = new BlockPos(src.getX(), src.getY(), src.getZ());
		Waypoint dst = new Waypoint(newId, pos, src.getName(), src.getColor(), src.getIconId(), src.isLocked(), src.getType());
		dst.setColorHsv(src.getHueDeg(), src.getSaturation(), src.getValue());
		dst.setDisplayMode(src.getDisplayMode());
		dst.setLabelType(src.getLabelType());
		dst.setIconLabelMode(src.getIconLabelMode());
		dst.setHidden(src.isHidden());
		dst.setSourcePresetId(src.getSourcePresetId());
		dst.setLabelComposition(LabelCompositions.deepCopy(src.getLabelComposition()));
		dst.setLabelGlobals(LabelGlobals.copy(src.getLabelGlobals()));

		if (src.hasOutlineOpacityPercentOverride()) dst.setOutlineOpacityPercentOverride(src.getOutlineOpacityPercentOverride());
		if (src.hasFillOpacityPercentOverride()) dst.setFillOpacityPercentOverride(src.getFillOpacityPercentOverride());
		if (src.hasOutlineThicknessOverride()) dst.setOutlineThicknessOverride(src.getOutlineThicknessOverride());
		if (src.hasIconScaleOverride()) dst.setIconScaleOverride(src.getIconScaleOverride());
		if (src.hasShowDistanceOverride()) dst.setShowDistanceOverride(src.getShowDistanceOverride());
		if (src.hasRenderThroughWallsOverride()) dst.setRenderThroughWallsOverride(src.getRenderThroughWallsOverride());
		if (src.hasLabelFadeRangeOverride()) dst.setLabelFadeRangeOverride(src.getLabelFadeStartBlocksOverride(), src.getLabelFadeEndBlocksOverride());
		if (src.getType() == Waypoint.Type.GROUP && src.hasGroupCollapseDistanceOverride()) dst.setGroupCollapseDistanceOverride(src.getGroupCollapseDistanceOverride());
		if (src.getType() == Waypoint.Type.GROUP && src.hasGroupCollapseDistanceOverride()) dst.setGroupCollapseDistanceOverride(src.getGroupCollapseDistanceOverride());

		dst.setAutoSupplyDrop(src.isAutoSupplyDrop());
		dst.setAutoPickWaypoint(src.isAutoPickWaypoint());
		dst.setDeathWaypoint(src.isDeathWaypoint());
		return dst;
	}

	private static String convertedWaypointName(String name) {
		String base = name != null ? name.trim() : "";
		if (base.isEmpty()) {
			base = "Waypoint";
		}
		return base.endsWith(" (Converted)") ? base : (base + " (Converted)");
	}

	private static BlockPos convertWaypointPositionToDimension(BlockPos sourcePos, DimensionOption targetDimension) {
		if (sourcePos == null || targetDimension == null) {
			return sourcePos;
		}
		if (targetDimension == DimensionOption.OVERWORLD) {
			return new BlockPos(sourcePos.getX() * 8, sourcePos.getY(), sourcePos.getZ() * 8);
		}
		if (targetDimension == DimensionOption.NETHER) {
			return new BlockPos(Math.floorDiv(sourcePos.getX(), 8), sourcePos.getY(), Math.floorDiv(sourcePos.getZ(), 8));
		}
		return sourcePos;
	}

	private static boolean hasWaypointAtPosition(List<Waypoint> waypoints, BlockPos pos) {
		if (waypoints == null || pos == null) {
			return false;
		}
		for (Waypoint waypoint : waypoints) {
			if (waypoint == null) {
				continue;
			}
			if (waypoint.getType() != Waypoint.Type.NORMAL && waypoint.getType() != Waypoint.Type.CLUMP) {
				continue;
			}
			if (pos.equals(waypoint.getPosition())) {
				return true;
			}
		}
		return false;
	}

	private static boolean containsWaypointId(List<Waypoint> waypoints, String id) {
		if (waypoints == null || id == null || id.isBlank()) {
			return false;
		}
		for (Waypoint waypoint : waypoints) {
			if (waypoint != null && id.equals(waypoint.getId())) {
				return true;
			}
		}
		return false;
	}

	private static Waypoint copyWaypointForConvertedDimension(Waypoint src, String newId, BlockPos newPos, String newName) {
		Waypoint dst = copyWaypointWithNewId(src, newId);
		if (dst == null || newPos == null) {
			return dst;
		}
		dst.setPosition(newPos);
		dst.setName(newName);
		if (src.hasDeleteOnArrivalOverride()) {
			dst.setDeleteOnArrivalOverride(src.getDeleteOnArrivalOverride());
		} else {
			dst.clearDeleteOnArrivalOverride();
		}
		return dst;
	}

	private DimensionOption getMenuDimensionForActions() {
		if (menuDimension != null) {
			return menuDimension;
		}
		return DimensionOption.fromDimensionId(wWaypointsClient.getActiveDimensionId());
	}

	private DimensionOption conversionTargetForWaypoint(Waypoint waypoint) {
		if (waypoint == null || waypoint.getType() != Waypoint.Type.NORMAL) {
			return null;
		}
		DimensionOption currentDimension = DimensionOption.fromDimensionId(wWaypointsClient.getCurrentDimensionId());
		DimensionOption viewedDimension = getMenuDimensionForActions();
		if (currentDimension == viewedDimension) {
			return null;
		}
		if (currentDimension == DimensionOption.OVERWORLD && viewedDimension == DimensionOption.NETHER) {
			return DimensionOption.OVERWORLD;
		}
		if (currentDimension == DimensionOption.NETHER && viewedDimension == DimensionOption.OVERWORLD) {
			return DimensionOption.NETHER;
		}
		return null;
	}

	private String conversionLabelForWaypoint(Waypoint waypoint) {
		DimensionOption targetDimension = conversionTargetForWaypoint(waypoint);
		if (targetDimension == null) {
			return null;
		}
		return targetDimension == DimensionOption.OVERWORLD ? "Convert to Overworld" : "Convert to Nether";
	}

	private String copyWaypointToConvertedDimension(Waypoint waypoint, DimensionOption targetDimension) {
		if (waypoint == null || waypoint.getType() != Waypoint.Type.NORMAL || targetDimension == null) {
			return null;
		}
		if (wWaypointsClient.waypointManager.isLockedIncludingContainers(waypoint)) {
			Waypoint owner = wWaypointsClient.waypointManager.lockedContainerFor(waypoint);
			if (owner == null) {
				showStatusToast("Waypoint is locked.");
			} else {
				String type = switch (owner.getType()) {
					case FOLDER -> "Folder";
					case GROUP -> "Group";
					default -> "Waypoint";
				};
				showStatusToast(type + " is locked.");
			}
			return null;
		}

		String worldId = wWaypointsClient.getCurrentWorldId();
		if (worldId == null || worldId.isBlank()) {
			showStatusToast("World is not ready.");
			return null;
		}

		BlockPos targetPos = convertWaypointPositionToDimension(waypoint.getPosition(), targetDimension);
		if (targetPos == null) {
			showStatusToast("Could not convert waypoint.");
			return null;
		}

		WaypointStorage.DimensionKey targetKey = WaypointStorage.DimensionKey.fromId(targetDimension.dimensionId);
		WaypointStorage.LoadResult loaded = WaypointStorage.load(worldId, targetKey);
		List<Waypoint> targetWaypoints = new ArrayList<>(loaded.waypoints());
		if (hasWaypointAtPosition(targetWaypoints, targetPos)) {
			showStatusToast("That location already has a waypoint.");
			return null;
		}

		String newId = waypoint.getId();
		if (containsWaypointId(targetWaypoints, newId)) {
			do {
				newId = UUID.randomUUID().toString();
			} while (containsWaypointId(targetWaypoints, newId));
		}

		Waypoint converted = copyWaypointForConvertedDimension(
			waypoint,
			newId,
			targetPos,
			convertedWaypointName(waypoint.getName())
		);
		if (converted == null) {
			showStatusToast("Could not convert waypoint.");
			return null;
		}

		targetWaypoints.add(converted);
		WaypointStorage.save(
			worldId,
			targetKey,
			targetWaypoints,
			new HashMap<>(loaded.clumpsById()),
			new HashMap<>(loaded.groupsById()),
			new HashMap<>(loaded.foldersById()),
			new HashSet<>(loaded.foldedGroupIds()),
			new HashSet<>(loaded.foldedFolderIds()),
			loaded.waypointMenuNavStack() != null ? new ArrayList<>(loaded.waypointMenuNavStack()) : null
		);

		showStatusToast("Copied to " + targetDimension.label + ".");
		return newId;
	}

	private void copyWaypointToConvertedDimensionAndNavigate(Waypoint waypoint, DimensionOption targetDimension) {
		String convertedId = copyWaypointToConvertedDimension(waypoint, targetDimension);
		if (convertedId == null) return;
		menuDimension = targetDimension;
		wWaypointsClient.setWaypointMenuDimensionOverride(targetDimension.dimensionId);
		if (dimensionButton != null) dimensionButton.setValue(targetDimension);
		contextMenuOpen = false;
		loadFoldedGroupsForCurrentContext();
		loadFoldedFoldersForCurrentContext();
		navState = wWaypointsClient.getWaypointMenuNavigationForCurrentContext();
		if (backButton != null) backButton.active = navState != null && navState.canGoBack();
		updateFolderToggleButtonState();
		listScroll = 0.0;
		detailsScroll = 0.0;
		clearMultiSelection();
		selected = null;
		selectedSnapshot = null;
		dirty = false;
		enterCreateMode(true);
		applySearchFilter();
		rebuildList();
		updateActionButtons();
		lastDimConvertHighlightAtMs = System.currentTimeMillis();
		lastDimConvertHighlightId = convertedId;
	}

	private DimensionOption dragDropConvertTarget() {
		if (menuDimension == DimensionOption.OVERWORLD) return DimensionOption.NETHER;
		if (menuDimension == DimensionOption.NETHER) return DimensionOption.OVERWORLD;
		return null;
	}

	private boolean isDragOverDimensionButton(double mx, double my) {
		return dimensionButton != null && dimensionButton.visible && dimensionButton.active
			&& mx >= dimensionButton.getX() && mx < dimensionButton.getX() + dimensionButton.getWidth()
			&& my >= dimensionButton.getY() && my < dimensionButton.getY() + dimensionButton.getHeight();
	}

	private boolean isDragEligibleForDimensionDrop() {
		return draggingActive
			&& dragSelectionIds.size() <= 1
			&& draggingEntry != null
			&& draggingEntry.waypoint != null
			&& draggingEntry.waypoint.getType() == Waypoint.Type.NORMAL
			&& dragDropConvertTarget() != null;
	}

	private void clearTextInputFocus() {
		if (nameField != null) nameField.setFocused(false);
		if (xField != null) xField.setFocused(false);
		if (yField != null) yField.setFocused(false);
		if (zField != null) zField.setFocused(false);
		if (searchBox != null) searchBox.setFocused(false);
		setFocused(null);
		editUndoCaptured = false;
		editUndoKey = null;
	}

	private boolean isAnyTextInputFocused() {
		return (nameField != null && nameField.visible && nameField.isFocused())
			|| (xField != null && xField.visible && xField.isFocused())
			|| (yField != null && yField.visible && yField.isFocused())
			|| (zField != null && zField.visible && zField.isFocused())
			|| (searchBox != null && searchBox.visible && searchBox.isFocused());
	}

	private void pushUndoState() {
		undoStack.push(captureUndoState());
		while (undoStack.size() > UNDO_LIMIT) {
			undoStack.removeLast();
		}
		redoStack.clear();
	}

	private void pushUndoState(UndoState state) {
		if (state == null) {
			return;
		}
		undoStack.push(state);
		while (undoStack.size() > UNDO_LIMIT) {
			undoStack.removeLast();
		}
		redoStack.clear();
	}

	private void pushUndoStateForEditIfNeeded(String key) {
		if (key == null) {
			key = "";
		}
		if (!java.util.Objects.equals(editUndoKey, key)) {
			editUndoKey = key;
			editUndoCaptured = false;
		}
		if (editUndoCaptured) {
			return;
		}
		pushUndoState();
		editUndoCaptured = true;
	}

	private void undo() {
		if (undoStack.isEmpty()) {
			return;
		}
		redoStack.push(captureUndoState());
		restoreUndoState(undoStack.pop());
		editUndoCaptured = false;
	}

	private void redo() {
		if (redoStack.isEmpty()) {
			return;
		}
		undoStack.push(captureUndoState());
		while (undoStack.size() > UNDO_LIMIT) {
			undoStack.removeLast();
		}
		restoreUndoState(redoStack.pop());
		editUndoCaptured = false;
	}

	private UndoState captureUndoState() {
		var mgr = wWaypointsClient.waypointManager;
		List<Waypoint> waypoints = new ArrayList<>();
		for (Waypoint wp : mgr.getInternal()) {
			Waypoint copy = copyWaypoint(wp);
			if (copy != null) {
				waypoints.add(copy);
			}
		}

		java.util.Map<String, com.wwaypoints.client.ClumpData> clumps = new java.util.HashMap<>();
		for (java.util.Map.Entry<String, com.wwaypoints.client.ClumpData> e : mgr.getClumpsByIdInternal().entrySet()) {
			if (e.getKey() == null || e.getValue() == null) continue;
			clumps.put(e.getKey(), copyClumpData(e.getValue()));
		}

		java.util.Map<String, GroupData> groups = new java.util.HashMap<>();
		for (java.util.Map.Entry<String, GroupData> e : mgr.getGroupsByIdInternal().entrySet()) {
			if (e.getKey() == null || e.getValue() == null) continue;
			groups.put(e.getKey(), copyGroupData(e.getValue()));
		}

		java.util.Map<String, FolderData> folders = new java.util.HashMap<>();
		for (java.util.Map.Entry<String, FolderData> e : mgr.getFoldersByIdInternal().entrySet()) {
			if (e.getKey() == null || e.getValue() == null) continue;
			folders.put(e.getKey(), copyFolderData(e.getValue()));
		}

		String selectedId = selected != null ? selected.getId() : null;
		java.util.Set<String> multi = new java.util.HashSet<>(multiSelectedIds);
		String search = searchBox != null ? searchBox.getValue() : "";
		return new UndoState(waypoints, clumps, groups, folders, selectedId, multi, listScroll, detailsScroll, search);
	}

	private void restoreUndoState(UndoState state) {
		if (state == null) {
			return;
		}
		closeContextMenu();
		UiDropdown.closeAnyMenu();

		wWaypointsClient.waypointManager.replaceAll(state.waypoints, state.clumpsById, state.groupsById, state.foldersById);
		wWaypointsClient.saveWaypoints();

		listScroll = state.listScroll;
		detailsScroll = state.detailsScroll;
		if (searchBox != null) {
			searchBox.setValue(state.searchText != null ? state.searchText : "");
		}

		applySearchFilter();
		rebuildList();
		int contentHeight = listEntries.isEmpty() ? 0 : (listEntries.size() * listSpacing - listRowGap);
		listScroll = clampListScroll(listScroll, contentHeight);

		multiSelectedIds.clear();
		if (state.multiSelectedIds != null) {
			multiSelectedIds.addAll(state.multiSelectedIds);
		}

		if (state.selectedId != null) {
			Waypoint wp = wWaypointsClient.waypointManager.getById(state.selectedId);
			if (wp != null) {
				selectWaypoint(wp);
			} else {
				enterCreateMode(true);
			}
		} else {
			enterCreateMode(true);
		}
		updateActionButtons();
		requestRefresh();
	}

	private static Waypoint copyWaypoint(Waypoint src) {
		if (src == null) {
			return null;
		}
		BlockPos pos = new BlockPos(src.getX(), src.getY(), src.getZ());
		Waypoint dst = new Waypoint(src.getId(), pos, src.getName(), src.getColor(), src.getIconId(), src.isLocked(), src.getType());
		dst.setColorHsv(src.getHueDeg(), src.getSaturation(), src.getValue());
		dst.setDisplayMode(src.getDisplayMode());
		dst.setLabelType(src.getLabelType());
		dst.setIconLabelMode(src.getIconLabelMode());
		dst.setHidden(src.isHidden());
		dst.setSourcePresetId(src.getSourcePresetId());
		dst.setLabelComposition(LabelCompositions.deepCopy(src.getLabelComposition()));
		dst.setLabelGlobals(LabelGlobals.copy(src.getLabelGlobals()));

		if (src.hasOutlineOpacityPercentOverride()) dst.setOutlineOpacityPercentOverride(src.getOutlineOpacityPercentOverride());
		if (src.hasFillOpacityPercentOverride()) dst.setFillOpacityPercentOverride(src.getFillOpacityPercentOverride());
		if (src.hasOutlineThicknessOverride()) dst.setOutlineThicknessOverride(src.getOutlineThicknessOverride());
		if (src.hasIconScaleOverride()) dst.setIconScaleOverride(src.getIconScaleOverride());
		if (src.hasShowDistanceOverride()) dst.setShowDistanceOverride(src.getShowDistanceOverride());
		if (src.hasRenderThroughWallsOverride()) dst.setRenderThroughWallsOverride(src.getRenderThroughWallsOverride());
		if (src.hasLabelFadeRangeOverride()) dst.setLabelFadeRangeOverride(src.getLabelFadeStartBlocksOverride(), src.getLabelFadeEndBlocksOverride());

		dst.setAutoSupplyDrop(src.isAutoSupplyDrop());
		dst.setAutoPickWaypoint(src.isAutoPickWaypoint());
		dst.setDeathWaypoint(src.isDeathWaypoint());
		return dst;
	}

	private static com.wwaypoints.client.ClumpData copyClumpData(com.wwaypoints.client.ClumpData src) {
		com.wwaypoints.client.ClumpData dst = new com.wwaypoints.client.ClumpData(src.getId());
		dst.setOpen(src.isOpen());
		for (com.wwaypoints.client.ClumpData.Member m : src.getMembersByPos().values()) {
			if (m == null || m.pos() == null) continue;
			BlockPos pos = new BlockPos(m.pos().getX(), m.pos().getY(), m.pos().getZ());
			dst.putMember(new com.wwaypoints.client.ClumpData.Member(pos, m.name(), m.color(), m.iconId()));
		}
		return dst;
	}

	private static GroupData copyGroupData(GroupData src) {
		GroupData dst = new GroupData(src.getId());
		for (String id : src.getMemberIds()) {
			dst.addMember(id);
		}
		return dst;
	}

	private static FolderData copyFolderData(FolderData src) {
		FolderData dst = new FolderData(src.getId());
		for (String id : src.getMemberIds()) {
			dst.addMember(id);
		}
		return dst;
	}

	private static final class UndoState {
		final List<Waypoint> waypoints;
		final java.util.Map<String, com.wwaypoints.client.ClumpData> clumpsById;
		final java.util.Map<String, GroupData> groupsById;
		final java.util.Map<String, FolderData> foldersById;
		final String selectedId;
		final java.util.Set<String> multiSelectedIds;
		final double listScroll;
		final double detailsScroll;
		final String searchText;

		UndoState(
			List<Waypoint> waypoints,
			java.util.Map<String, com.wwaypoints.client.ClumpData> clumpsById,
			java.util.Map<String, GroupData> groupsById,
			java.util.Map<String, FolderData> foldersById,
			String selectedId,
			java.util.Set<String> multiSelectedIds,
			double listScroll,
			double detailsScroll,
			String searchText
		) {
			this.waypoints = waypoints != null ? waypoints : List.of();
			this.clumpsById = clumpsById != null ? clumpsById : java.util.Map.of();
			this.groupsById = groupsById != null ? groupsById : java.util.Map.of();
			this.foldersById = foldersById != null ? foldersById : java.util.Map.of();
			this.selectedId = selectedId;
			this.multiSelectedIds = multiSelectedIds != null ? multiSelectedIds : java.util.Set.of();
			this.listScroll = listScroll;
			this.detailsScroll = detailsScroll;
			this.searchText = searchText;
		}
	}

	private static final class UndoHistory {
		final java.util.ArrayDeque<UndoState> undoStack;
		final java.util.ArrayDeque<UndoState> redoStack;

		UndoHistory(java.util.ArrayDeque<UndoState> undoStack, java.util.ArrayDeque<UndoState> redoStack) {
			this.undoStack = undoStack;
			this.redoStack = redoStack;
		}
	}

	private void deleteSelectionInternal(List<Waypoint> selection) {
		if (selection == null || selection.isEmpty()) {
			return;
		}
		List<Waypoint> effective = selection;
		if (effective.isEmpty()) {
			return;
		}
		pushUndoState();
		boolean removedSelected = selected != null && effective.stream().anyMatch(w -> w.getId().equals(selected.getId()));
		for (Waypoint waypoint : effective) {
			wWaypointsClient.waypointManager.removeWaypoint(waypoint);
		}
		wWaypointsClient.saveWaypoints();
		applySearchFilter();
		clearMultiSelection();
		rebuildList();
		updateActionButtons();
		if (removedSelected) {
			enterCreateMode(true);
		}
	}

	private void toggleLockSelection(List<Waypoint> selection) {
		if (selection == null || selection.isEmpty()) {
			return;
		}
		List<Waypoint> effective = selection;
		if (effective.isEmpty()) {
			return;
		}
		pushUndoState();
		boolean lock = effective.stream().anyMatch(w -> w != null && !w.isLocked());
		for (Waypoint waypoint : effective) {
			if (waypoint == null) {
				continue;
			}
			waypoint.setLocked(lock);
			if (lock && waypoint.getType() == Waypoint.Type.CLUMP) {
				wWaypointsClient.waypointManager.setClumpOpen(waypoint.getId(), false);
			}
		}
		wWaypointsClient.saveWaypoints();
		rebuildList();
		updateActionButtons();
	}

















	private void removeFromGroup(String groupId, List<Waypoint> selection) {
		if (groupId == null || selection.isEmpty()) {
			return;
		}
		pushUndoState();
		for (Waypoint waypoint : selection) {
			wWaypointsClient.waypointManager.removeWaypointFromGroup(waypoint.getId());
		}
		wWaypointsClient.saveWaypoints();
		applySearchFilter();
		clearMultiSelection();
		rebuildList();
		updateActionButtons();
	}

	private void removeFromFolder(String folderId, List<Waypoint> selection) {
		if (folderId == null || selection.isEmpty()) {
			return;
		}
		if (isDeathsFolderId(folderId)) {
			showStatusToast("The Deaths folder is separate.");
			return;
		}
		pushUndoState();
		for (Waypoint waypoint : selection) {
			wWaypointsClient.waypointManager.removeWaypointFromFolder(waypoint.getId());
		}
		wWaypointsClient.saveWaypoints();
		applySearchFilter();
		clearMultiSelection();
		rebuildList();
		updateActionButtons();
	}

	private void createFolderFromContext() {
		pushUndoState();
		Waypoint folder = wWaypointsClient.waypointManager.createEmptyFolder("New Folder", currentColorRgb);
		folder.setColorHsv(currentHueDeg, currentSaturation, currentValue);
		wWaypointsClient.saveWaypoints();
		applySearchFilter();
		rebuildList();
		selectWaypoint(folder);
	}

	private void createQuickWaypointFromContext() {
		if (this.minecraft == null || this.minecraft.player == null) {
			return;
		}
		ModConfig cfg = wWaypointsClient.getConfig();
		ModConfig.TypeDefaults d = quickDefaultsForType(Waypoint.Type.NORMAL);
		BlockPos pos = wWaypointsClient.standingWaypointPos(this.minecraft.player);
		Waypoint existing = wWaypointsClient.waypointManager.getWaypointAt(pos);
		if (existing != null) {
			selectWaypoint(existing);
			return;
		}
		pushUndoState();
		String name = nameField != null ? nameField.getValue().trim() : "";
		Waypoint.DisplayMode dm = d != null && d.displayMode != null ? d.displayMode : Waypoint.DisplayMode.BOTH;
		Waypoint.LabelType lt = d != null ? normalizeLabelType(d.labelType) : Waypoint.LabelType.INITIAL;
		String iconId = d != null ? d.iconId : DEFAULT_ICON_ID;
		if (lt == Waypoint.LabelType.ICON && isDefaultIconId(iconId)) {
			String worldIconId = iconIdForWorldBlock(pos);
			iconId = worldIconId != null && !worldIconId.isBlank() ? worldIconId : DEFAULT_BLOCK_ICON_ID;
		}
		Waypoint created = wWaypointsClient.waypointManager.createWaypoint(pos, name, currentColorRgb, iconId, false, Waypoint.Type.NORMAL);
		created.setColorHsv(currentHueDeg, currentSaturation, currentValue);
		created.setDisplayMode(dm);
		created.setLabelType(lt);
		if (lt == Waypoint.LabelType.ICON) {
			created.setIconLabelMode(Waypoint.IconLabelMode.BLOCK);
		}
		if (d != null) {
			applyDefaultLabelPreset(created, d);
			if (d.outlineOpacityPercent >= 0) created.setOutlineOpacityPercentOverride(d.outlineOpacityPercent);
			if (d.fillOpacityPercent >= 0) created.setFillOpacityPercentOverride(d.fillOpacityPercent);
			if (d.outlineThickness != null && Float.isFinite(d.outlineThickness)) created.setOutlineThicknessOverride(d.outlineThickness);
			if (cfg != null && d.blockThroughWalls != cfg.renderThroughWalls) created.setRenderThroughWallsOverride(d.blockThroughWalls);
			if (d.labelFadeStartBlocks != null && d.labelFadeEndBlocks != null && Float.isFinite(d.labelFadeStartBlocks) && Float.isFinite(d.labelFadeEndBlocks)) {
				float start = Math.max(0.0f, d.labelFadeStartBlocks);
				float end = Math.max(0.0f, d.labelFadeEndBlocks);
				if (start < end) {
					float tmp = start;
					start = end;
					end = tmp;
				}
				float defStart = globalLabelFadeStart();
				float defEnd = globalLabelFadeEnd();
				boolean matchesDefault = Math.abs(start - defStart) < 0.05f && Math.abs(end - defEnd) < 0.05f;
				if (!matchesDefault) {
					created.setLabelFadeRangeOverride(start, end);
				}
			}
		}
		Waypoint toSelect = created;
		maybeAddWaypointToActiveScope(created);
		boolean exitedDeaths = maybeExitDeathsFolderAfterWaypointCreated(created);
		boolean navChanged = maybeNavigateToContainerAfterWaypointCreated(created);
		wWaypointsClient.saveWaypoints();
		if (exitedDeaths || navChanged) {
			onNavigationChanged();
		} else {
			applySearchFilter();
		}
		selectWaypoint(toSelect);
	}

	private String commonGroupId(List<Waypoint> selection) {
		String groupId = null;
		for (Waypoint waypoint : selection) {
			String current = wWaypointsClient.waypointManager.getGroupIdForWaypoint(waypoint.getId());
			if (current == null) {
				return null;
			}
			if (groupId == null) {
				groupId = current;
			} else if (!groupId.equals(current)) {
				return null;
			}
		}
		return groupId;
	}

	private String commonFolderId(List<Waypoint> selection) {
		String folderId = null;
		for (Waypoint waypoint : selection) {
			String current = wWaypointsClient.waypointManager.getFolderIdForWaypoint(waypoint.getId());
			if (current == null) {
				return null;
			}
			if (folderId == null) {
				folderId = current;
			} else if (!folderId.equals(current)) {
				return null;
			}
		}
		return folderId;
	}

	private List<Waypoint> getMultiSelectedWaypoints() {
		List<Waypoint> out = new ArrayList<>();
		for (String id : multiSelectedIds) {
			Waypoint waypoint = wWaypointsClient.waypointManager.getById(id);
			if (waypoint != null) {
				out.add(waypoint);
			}
		}
		return out;
	}

	private List<MultiAction> getAvailableMultiActions() {
		return getAvailableMultiActions(getMultiSelectedWaypoints());
	}

	private List<MultiAction> getAvailableMultiActions(List<Waypoint> selection) {
		if (selection.isEmpty()) {
			return List.of();
		}
		if (selection.stream().anyMatch(w -> w != null && w.isDeathWaypoint())) {
			return List.of();
		}
		boolean allNormal = true;
		boolean allNormalOrClump = true;
		for (Waypoint waypoint : selection) {
			if (waypoint.getType() != Waypoint.Type.NORMAL) {
				allNormal = false;
			}
			if (waypoint.getType() != Waypoint.Type.NORMAL && waypoint.getType() != Waypoint.Type.CLUMP) {
				allNormalOrClump = false;
			}
		}
		List<MultiAction> actions = new ArrayList<>();
		if (selection.size() == 2 && allNormal) {
			BlockPos a = selection.get(0).getPosition();
			BlockPos b = selection.get(1).getPosition();
			int dx = a.getX() - b.getX();
			int dy = a.getY() - b.getY();
			int dz = a.getZ() - b.getZ();
			long distSq = (long) dx * (long) dx + (long) dy * (long) dy + (long) dz * (long) dz;
			if (distSq <= 32L * 32L) {
				actions.add(MultiAction.CONNECT);
			}
		}
		if (selection.size() >= 2 && allNormalOrClump) {
			actions.add(MultiAction.GROUP);
		}
		return actions;
	}

	private boolean isDeathsFolderId(String folderId) {
		if (folderId == null) {
			return false;
		}
		Waypoint folder = wWaypointsClient.waypointManager.getById(folderId);
		return folder != null && folder.getType() == Waypoint.Type.FOLDER && wWaypointsClient.isSystemDeathsFolder(folder);
	}

	private ListEntry entryAt(double mouseX, double mouseY) {
		if (!isMouseOverList(mouseX, mouseY)) {
			return null;
		}
		ensureLayoutCache();
		if (layoutRowTops == null) {
			return null;
		}
		for (int i = 0; i < listEntries.size(); i++) {
			ListEntry entry = listEntries.get(i);
			if (entry == null) {
				continue;
			}
			double y = layoutRowTops[i];
			if (y + listRowHeight < listTop || y > listTop + listHeight) {
				continue;
			}
			float reveal = layoutRowReveal != null && i < layoutRowReveal.length ? layoutRowReveal[i] : 1.0f;
			if (!entry.folderHeader && !entry.groupHeader && reveal < 0.35f) {
				continue;
			}
			if (mouseY >= y && mouseY <= y + listRowHeight) {
				return entry;
			}
		}
		return null;
	}

	private DropTarget resolveFolderReorderTarget(double mouseY) {
		if (listEntries.isEmpty()) {
			return null;
		}
		List<Integer> folderIndices = new ArrayList<>();
		for (int i = 0; i < listEntries.size(); i++) {
			ListEntry entry = listEntries.get(i);
			if (entry != null && entry.folderHeader) {
				folderIndices.add(i);
			}
		}
		if (folderIndices.isEmpty()) {
			return null;
		}
		int firstIdx = folderIndices.getFirst();
		int firstTop = rowTopForIndex(firstIdx);
		int topZone = folderTopDropZonePx();
		if (mouseY <= firstTop + topZone) {
			return new DropTarget(listEntries.get(firstIdx), false);
		}
		for (int idx : folderIndices) {
			int rowY = rowTopForIndex(idx);
			if (mouseY <= rowY + (listRowHeight / 2.0)) {
				return new DropTarget(listEntries.get(idx), false);
			}
		}
		int lastIdx = folderIndices.getLast();
		return new DropTarget(listEntries.get(lastIdx), true);
	}

	private DropTarget resolveDropTarget(double mouseX, double mouseY) {
		if (listEntries.isEmpty()) {
			return null;
		}
		if (draggingActive && dragSelectionHasFolder && isRootScope()) {
			int topZone = folderTopDropZonePx();
			if (!isMouseOverListExtendedTop(mouseX, mouseY, topZone)) {
				return null;
			}
			DropTarget folderTarget = resolveFolderReorderTarget(mouseY);
			if (folderTarget != null) {
				return folderTarget;
			}
		}
		if (!isMouseOverList(mouseX, mouseY)) {
			return null;
		}
		List<Integer> folderIndices = (draggingActive && isRootScope() && !dragSelectionHasFolder)
			? folderIndicesInList()
			: List.of();
		ListEntry entry = entryAt(mouseX, mouseY);
		if (entry == null && draggingActive && isRootScope() && !dragSelectionHasFolder) {
			if (isMouseInFolderSection(mouseY, folderIndices)) {
				DropTarget snapTarget = resolveNearestFolderDropTarget(mouseY, folderIndices);
				if (snapTarget != null) {
					return snapTarget;
				}
			}
		}
		if (entry != null) {
			int targetIndex = listEntries.indexOf(entry);
			int rowY = rowTopForIndex(targetIndex);
			boolean dropAfter = mouseY > rowY + (listRowHeight / 2.0);
			return new DropTarget(entry, dropAfter);
		}
		// If you're dragging into the empty area below the last row, treat it as a "drop to blank space"
		// (handled as a root-level drop), instead of snapping to the last entry (which can keep it in a folder/group).
		int lastIdx = listEntries.size() - 1;
		if (lastIdx >= 0) {
			int lastRowTop = rowTopForIndex(lastIdx);
			int lastRowBottom = lastRowTop + listRowHeight;
			if (mouseY > lastRowBottom) {
				return null;
			}
		}
		double relative = mouseY - listTop + listScroll;
		int index = (int) Math.floor(relative / listSpacing);
		if (index < 0) {
			return new DropTarget(listEntries.getFirst(), false);
		}
		if (index >= listEntries.size()) {
			return new DropTarget(listEntries.getLast(), true);
		}
		int rowY = rowTopForIndex(index);
		boolean dropAfter = mouseY > rowY + (listRowHeight / 2.0);
		return new DropTarget(listEntries.get(index), dropAfter);
	}

	private DropTarget resolveContainerBlockDropTarget(ListEntry containerEntry, double mouseY) {
		if (containerEntry == null) {
			return null;
		}
		int targetIndex = listEntries.indexOf(containerEntry);
		if (targetIndex < 0) {
			return null;
		}
		int baseIndent = containerEntry.indent;
		int endIndex = targetIndex;
		for (int i = targetIndex + 1; i < listEntries.size(); i++) {
			ListEntry entry = listEntries.get(i);
			if (entry == null || entry.indent <= baseIndent) {
				break;
			}
			endIndex = i;
		}
		double top = layoutRowTops != null && targetIndex < layoutRowTops.length
			? layoutRowTops[targetIndex]
			: rowTopForIndex(targetIndex);
		double bottom = layoutRowTops != null && endIndex < layoutRowTops.length
			? layoutRowTops[endIndex] + listRowHeight
			: rowTopForIndex(endIndex) + listRowHeight;
		boolean dropAfter = mouseY >= (top + bottom) / 2.0;
		return new DropTarget(containerEntry, dropAfter);
	}

	private ResolvedDropTarget computeDropTarget(double mouseX, double mouseY, boolean multiDragging) {
		DropTarget dropTarget = resolveDropTarget(mouseX, mouseY);
		if (multiDragging && dropTarget != null && dropTarget.entry != null && dropTarget.entry.waypoint != null) {
			if (dragSelectionIds.contains(dropTarget.entry.waypoint.getId())) {
				dropTarget = null;
			}
		}
		ListEntry hoveredContainer = resolveHoveredContainerEntry(mouseY);
		boolean customSort = isCustomSortOrder();
		boolean inMoveIntoZone = hoveredContainer != null
			&& (!customSort || isMouseInContainerMoveIntoZone(hoveredContainer, mouseX));

		DragIntentState dragState = dropTarget != null
			? resolveDragIntent(dropTarget, mouseX, mouseY, multiDragging)
			: new DragIntentState(DragIntent.NONE, null, false, null, 0);
		DragIntentState containerState = hoveredContainer != null
			? resolveContainerHoverIntent(hoveredContainer, mouseX, mouseY, multiDragging)
			: new DragIntentState(DragIntent.NONE, null, false, null, 0);

		boolean invalid = dragState.intent == DragIntent.INVALID || containerState.intent == DragIntent.INVALID;
		boolean greenActive = !invalid && inMoveIntoZone && containerState.intent == DragIntent.DROP_INTO;
		if (customSort && hoveredContainer != null && !greenActive) {
			DropTarget blockTarget = resolveContainerBlockDropTarget(hoveredContainer, mouseY);
			if (blockTarget != null && (dropTarget == null
				|| blockTarget.entry != dropTarget.entry
				|| blockTarget.dropAfter != dropTarget.dropAfter)) {
				dropTarget = blockTarget;
				dragState = resolveDragIntent(dropTarget, mouseX, mouseY, multiDragging);
				invalid = dragState.intent == DragIntent.INVALID || containerState.intent == DragIntent.INVALID;
				greenActive = !invalid && inMoveIntoZone && containerState.intent == DragIntent.DROP_INTO;
			}
		}
		DropMode mode;
		String invalidReason = containerState.invalidReason != null ? containerState.invalidReason : dragState.invalidReason;
		if (invalid) {
			mode = DropMode.INVALID;
		} else if (greenActive) {
			mode = DropMode.MOVE_INTO;
		} else if (dragState.intent == DragIntent.REORDER) {
			mode = DropMode.REORDER;
		} else {
			mode = DropMode.NONE;
		}

		return new ResolvedDropTarget(mode, dragState.target, dragState.rowY, hoveredContainer, invalidReason, greenActive);
	}

	private DragIntentState resolveDragIntent(DropTarget dropTarget, double mouseX, double mouseY, boolean multiDragging) {
		if (dropTarget == null || dropTarget.entry == null || dropTarget.entry.waypoint == null) {
			return new DragIntentState(DragIntent.NONE, dropTarget, false, null, 0);
		}
		if (draggingEntry == null || draggingEntry.waypoint == null) {
			return new DragIntentState(DragIntent.NONE, dropTarget, false, null, 0);
		}
		if (draggingEntry.waypoint.getId().equals(dropTarget.entry.waypoint.getId())) {
			return new DragIntentState(DragIntent.NONE, dropTarget, false, null, 0);
		}
		int targetIndex = listEntries.indexOf(dropTarget.entry);
		int rowY = targetIndex >= 0 ? rowTopForIndex(targetIndex) : (int) Math.round(mouseY - listRowHeight / 2.0);
		boolean headerTarget = dropTarget.entry.folderHeader || dropTarget.entry.groupHeader;
		boolean wantsMoveInto = headerTarget;
		if (headerTarget && isCustomSortOrder()) {
			wantsMoveInto = isMouseInContainerMoveIntoZone(dropTarget.entry, mouseX);
		}
		if (dragSelectionHasFolder && dropTarget.entry.folderHeader && dropTarget.dropAfter && targetIndex >= 0) {
			int baseIndent = dropTarget.entry.indent;
			int endIndex = targetIndex;
			for (int i = targetIndex + 1; i < listEntries.size(); i++) {
				ListEntry entry = listEntries.get(i);
				if (entry == null || entry.indent <= baseIndent) {
					break;
				}
				endIndex = i;
			}
			rowY = rowTopForIndex(endIndex);
		}
		if (dragSelectionInvalid) {
			return new DragIntentState(DragIntent.INVALID, dropTarget, false, "Not allowed.", rowY);
		}
		if (dragSelectionHasFolder) {
			if (dropTarget.entry.waypoint.getType() != Waypoint.Type.FOLDER) {
				return new DragIntentState(DragIntent.INVALID, dropTarget, false, "Folders only reorder with folders.", rowY);
			}
			wantsMoveInto = false;
		}
		if (dropTarget.entry.groupId != null && (dragSelectionHasGroup || dragSelectionHasFolder)) {
			return new DragIntentState(DragIntent.INVALID, dropTarget, false, "Groups cannot contain groups.", rowY);
		}
		if (!dragSelectionHasFolder && dropTarget.entry.folderHeader && isRootScope()) {
			if (isMouseInFolderSection(mouseY, folderIndicesInList())) {
				wantsMoveInto = true;
			} else if (!wantsMoveInto) {
				return new DragIntentState(DragIntent.INVALID, dropTarget, false, "Drop into the folder to move.", rowY);
			}
		}
		boolean moveIntoAllowed = wantsMoveInto && isMoveIntoAllowed(dropTarget.entry, draggingEntry.waypoint);
		boolean moveInto = wantsMoveInto && moveIntoAllowed;
		String invalidReason = dragDropInvalidReason(dropTarget.entry, multiDragging);
		DragIntent intent = invalidReason != null ? DragIntent.INVALID : DragIntent.REORDER;
		if (moveInto && invalidReason == null) {
			intent = DragIntent.DROP_INTO;
		}
		return new DragIntentState(intent, dropTarget, moveInto, invalidReason, rowY);
	}

	private boolean isMoveIntoAllowed(ListEntry target, Waypoint dragged) {
		if (target == null || dragged == null) {
			return false;
		}
		if (dragSelectionInvalid) {
			return false;
		}
		boolean multiDragging = dragSelectionIds.size() > 1;
		if (target.folderHeader) {
			if (multiDragging) {
				return !dragSelectionHasFolder;
			}
			return dragged.getType() != Waypoint.Type.FOLDER;
		}
		if (target.groupHeader) {
			if (multiDragging) {
				return dragSelectionHasLeaf && !dragSelectionHasGroup && !dragSelectionHasFolder;
			}
			return dragged.getType() == Waypoint.Type.NORMAL || dragged.getType() == Waypoint.Type.CLUMP;
		}
		return false;
	}

	private String dragDropInvalidReason(ListEntry dropTargetEntry, boolean multiDragging) {
		if (dragSelectionInvalid) {
			return "Not allowed.";
		}
		if (dragSelectionHasFolder) {
			return null;
		}
		if (dropTargetEntry == null || dropTargetEntry.waypoint == null) {
			return null;
		}
		if (draggingEntry == null || draggingEntry.waypoint == null) {
			return null;
		}
		boolean dragAnyDeath = false;
		boolean dragAllDeath = true;
		boolean dragIsGroupOrFolder = false;
		List<ListEntry> dragEntries = multiDragging ? getMultiDragEntriesInListOrder() : List.of(draggingEntry);
		for (ListEntry e : dragEntries) {
			if (e == null || e.waypoint == null) continue;
			boolean d = e.waypoint.isDeathWaypoint();
			dragAnyDeath |= d;
			dragAllDeath &= d;
			if (e.waypoint.getType() == Waypoint.Type.GROUP || e.waypoint.getType() == Waypoint.Type.FOLDER) {
				dragIsGroupOrFolder = true;
			}
		}

		String dropFolderId = dropTargetEntry.folderHeader ? dropTargetEntry.waypoint.getId() : dropTargetEntry.folderId;
		String dropGroupId = dropTargetEntry.groupHeader ? dropTargetEntry.waypoint.getId() : dropTargetEntry.groupId;
		boolean dropIsDeaths = dropFolderId != null && isDeathsFolderId(dropFolderId);

		if (dropIsDeaths) {
			if (!dragAllDeath || dragIsGroupOrFolder) {
				return "Deaths folder only holds death waypoints.";
			}
		} else if (dragAnyDeath) {
			return "Death waypoints stay in the Deaths folder.";
		}
		if (dragAnyDeath && dropGroupId != null) {
			return "Death waypoints cannot be grouped.";
		}
		return null;
	}

	private void registerDropSuccess(DragIntentState dragState, boolean multiDragging) {
		lastDropSuccessAtMs = System.currentTimeMillis();
		lastDropSuccessIds.clear();
		if (dragState != null && dragState.intent == DragIntent.DROP_INTO && dragState.target != null && dragState.target.entry != null) {
			lastDropSuccessIds.add(dragState.target.entry.waypoint.getId());
			return;
		}
		if (multiDragging) {
			for (String id : dragSelectionOrderedIds) {
				if (id != null) {
					lastDropSuccessIds.add(id);
				}
			}
		} else if (draggingEntry != null && draggingEntry.waypoint != null) {
			lastDropSuccessIds.add(draggingEntry.waypoint.getId());
		}
	}

	private void registerDropRejected(boolean multiDragging) {
		lastDropRejectedAtMs = System.currentTimeMillis();
		lastDropRejectedIds.clear();
		if (multiDragging) {
			for (String id : dragSelectionOrderedIds) {
				if (id != null) {
					lastDropRejectedIds.add(id);
				}
			}
		} else if (draggingEntry != null && draggingEntry.waypoint != null) {
			lastDropRejectedIds.add(draggingEntry.waypoint.getId());
		}
	}

	private void clearDragSelection() {
		dragSelectionOrderedIds.clear();
		dragSelectionIds.clear();
		dragSelectionHasFolder = false;
		dragSelectionHasGroup = false;
		dragSelectionHasLeaf = false;
		dragSelectionMixedContainers = false;
		dragSelectionGroupId = null;
		dragSelectionFolderId = null;
		dragSelectionMinIndent = 0;
		dragSelectionInvalid = false;
	}

	private boolean wasFolderOpenForDrag(String folderId) {
		if (folderId == null) {
			return false;
		}
		return !foldedFolderIds.contains(folderId) && !closingFolderIds.contains(folderId);
	}

	private boolean wasGroupOpenForDrag(String groupId) {
		if (groupId == null) {
			return false;
		}
		return !foldedGroupIds.contains(groupId) && !closingGroupIds.contains(groupId);
	}

	private void beginDragCollapseForSelection() {
		dragPriorFolderOpen.clear();
		dragPriorGroupOpen.clear();
		dragCollapsedFolderIds.clear();
		dragCollapsedGroupIds.clear();
		if (draggingEntry == null || draggingEntry.waypoint == null) {
			return;
		}
		List<ListEntry> dragEntries = dragSelectionIds.size() > 1 ? getMultiDragEntriesInListOrder() : List.of(draggingEntry);
		boolean needsRebuild = false;
		for (ListEntry entry : dragEntries) {
			if (entry == null || entry.waypoint == null) {
				continue;
			}
			String id = entry.waypoint.getId();
			if (entry.waypoint.getType() == Waypoint.Type.FOLDER) {
				boolean wasOpen = wasFolderOpenForDrag(id);
				dragPriorFolderOpen.put(id, wasOpen);
				dragCollapsedFolderIds.add(id);
				foldedFolderIds.add(id);
				closingFolderIds.remove(id);
				folderAnimTargets.remove(id);
				folderAnimProgress.put(id, 0.0f);
				needsRebuild |= wasOpen;
			} else if (entry.waypoint.getType() == Waypoint.Type.GROUP) {
				boolean wasOpen = wasGroupOpenForDrag(id);
				dragPriorGroupOpen.put(id, wasOpen);
				dragCollapsedGroupIds.add(id);
				foldedGroupIds.add(id);
				closingGroupIds.remove(id);
				groupAnimTargets.remove(id);
				groupAnimProgress.put(id, 0.0f);
				needsRebuild |= wasOpen;
			}
		}
		if (needsRebuild) {
			applySearchFilter();
			rebuildList();
			updateActionButtons();
		}
	}

	private void restoreDragCollapsedContainers() {
		if (dragCollapsedFolderIds.isEmpty() && dragCollapsedGroupIds.isEmpty()) {
			return;
		}
		boolean needsRebuild = false;
		for (String id : new ArrayList<>(dragCollapsedFolderIds)) {
			boolean shouldOpen = dragPriorFolderOpen.getOrDefault(id, false);
			closingFolderIds.remove(id);
			if (shouldOpen) {
				foldedFolderIds.remove(id);
				setFolderAnimTarget(id, true);
				needsRebuild = true;
			} else {
				foldedFolderIds.add(id);
			}
		}
		for (String id : new ArrayList<>(dragCollapsedGroupIds)) {
			boolean shouldOpen = dragPriorGroupOpen.getOrDefault(id, false);
			closingGroupIds.remove(id);
			if (shouldOpen) {
				foldedGroupIds.remove(id);
				setGroupAnimTarget(id, true);
				needsRebuild = true;
			} else {
				foldedGroupIds.add(id);
			}
		}
		dragPriorFolderOpen.clear();
		dragPriorGroupOpen.clear();
		dragCollapsedFolderIds.clear();
		dragCollapsedGroupIds.clear();
		if (needsRebuild) {
			applySearchFilter();
			rebuildList();
			updateActionButtons();
		}
	}

	private void captureDragSelection() {
		clearDragSelection();
		if (draggingEntry == null || draggingEntry.waypoint == null) {
			return;
		}
		boolean useMulti = multiSelectedIds.size() > 1 && multiSelectedIds.contains(draggingEntry.waypoint.getId());
		if (useMulti) {
			java.util.Set<String> selectedContainerIds = new java.util.HashSet<>();
			for (ListEntry entry : listEntries) {
				if (entry == null || entry.waypoint == null) continue;
				if (!multiSelectedIds.contains(entry.waypoint.getId())) continue;
				if (entry.folderHeader || entry.groupHeader) {
					selectedContainerIds.add(entry.waypoint.getId());
				}
			}
			java.util.ArrayDeque<DragContainerFrame> stack = new java.util.ArrayDeque<>();
			for (ListEntry entry : listEntries) {
				if (entry == null || entry.waypoint == null) continue;
				while (!stack.isEmpty() && entry.indent <= stack.peek().indent) {
					stack.pop();
				}
				boolean ancestorSelected = !stack.isEmpty() && stack.peek().selectedInChain;
				if (multiSelectedIds.contains(entry.waypoint.getId())) {
					if (!ancestorSelected) {
						addDragSelectionEntry(entry);
					}
				}
				if (entry.folderHeader || entry.groupHeader) {
					boolean selfSelected = selectedContainerIds.contains(entry.waypoint.getId());
					stack.push(new DragContainerFrame(entry.indent, ancestorSelected || selfSelected));
				}
			}
		} else {
			addDragSelectionEntry(draggingEntry);
		}
		if (dragSelectionOrderedIds.size() > 1) {
			if (dragSelectionHasFolder && (dragSelectionHasGroup || dragSelectionHasLeaf)) {
				dragSelectionInvalid = true;
			}
		}
	}

	private void addDragSelectionEntry(ListEntry entry) {
		if (entry == null || entry.waypoint == null) {
			return;
		}
		String id = entry.waypoint.getId();
		if (id == null || dragSelectionIds.contains(id)) {
			return;
		}
		dragSelectionOrderedIds.add(id);
		dragSelectionIds.add(id);
		dragSelectionMinIndent = dragSelectionOrderedIds.size() == 1
			? entry.indent
			: Math.min(dragSelectionMinIndent, entry.indent);

		Waypoint.Type type = entry.waypoint.getType();
		if (type == Waypoint.Type.FOLDER) {
			dragSelectionHasFolder = true;
		} else if (type == Waypoint.Type.GROUP) {
			dragSelectionHasGroup = true;
		} else if (type == Waypoint.Type.NORMAL || type == Waypoint.Type.CLUMP) {
			dragSelectionHasLeaf = true;
		}

		String parentGroupId = type == Waypoint.Type.GROUP ? null : entry.groupId;
		String parentFolderId = type == Waypoint.Type.FOLDER ? null : entry.folderId;

		if (dragSelectionGroupId == null) {
			dragSelectionGroupId = parentGroupId;
		} else if (!java.util.Objects.equals(dragSelectionGroupId, parentGroupId)) {
			dragSelectionMixedContainers = true;
			dragSelectionGroupId = null;
		}
		if (dragSelectionFolderId == null) {
			dragSelectionFolderId = parentFolderId;
		} else if (!java.util.Objects.equals(dragSelectionFolderId, parentFolderId)) {
			dragSelectionMixedContainers = true;
			dragSelectionFolderId = null;
		}
	}

	private DropTarget resolveEmptySpaceDropTargetForDrag() {
		if (draggingEntry == null || draggingEntry.waypoint == null || listEntries.isEmpty()) {
			return null;
		}
		boolean multiDragging = draggingActive && dragSelectionIds.size() > 1;

		java.util.Set<String> movingIds = new java.util.HashSet<>();
		if (multiDragging) {
			movingIds.addAll(dragSelectionIds);
		} else {
			movingIds.add(draggingEntry.waypoint.getId());
		}

		for (int i = listEntries.size() - 1; i >= 0; i--) {
			ListEntry entry = listEntries.get(i);
			if (entry == null || entry.waypoint == null) continue;
			if (entry.indent != 0) continue;
			if (movingIds.contains(entry.waypoint.getId())) continue;
			return new DropTarget(entry, true);
		}
		for (int i = listEntries.size() - 1; i >= 0; i--) {
			ListEntry entry = listEntries.get(i);
			if (entry == null || entry.waypoint == null) continue;
			if (movingIds.contains(entry.waypoint.getId())) continue;
			return new DropTarget(entry, true);
		}
		return null;
	}

	private boolean isMouseOverList(double mouseX, double mouseY) {
		return mouseX >= listLeft && mouseX <= listLeft + listWidth
			&& mouseY >= listTop && mouseY <= listTop + listHeight;
	}

	private boolean isDragStartAllowed(ListEntry entry, double mouseX) {
		if (entry == null) {
			return false;
		}
		int rightLimit = listLeft + listWidth - 28;
		return mouseX <= rightLimit;
	}

	private double clampListScroll(double value, int contentHeight) {
		int max = Math.max(0, contentHeight - listHeight + listScrollPadding);
		if (value < 0) {
			return 0;
		}
		if (value > max) {
			return max;
		}
		return value;
	}

	private boolean isDragOutOfContainer(double mouseX, int indent, boolean inContainer) {
		if (!inContainer) {
			return false;
		}
		if (indent <= 0) {
			return false;
		}
		int boundaryIndent = Math.max(0, indent - 1);
		int boundaryX = listLeft + listInnerPadding + boundaryIndent * 14 + 4;
		return mouseX < boundaryX;
	}

	private boolean isMouseInContainerMoveIntoZone(ListEntry entry, double mouseX) {
		if (entry == null) {
			return false;
		}
		int childIndent = entry.indent + 1;
		int thresholdX = listLeft + listInnerPadding + (childIndent * 14) - 2;
		return mouseX >= thresholdX;
	}

	private boolean handleDrop(ListEntry dragged, ListEntry target, boolean dropAfter, double mouseX, boolean allowMoveInto) {
		if (dragged == null || target == null) {
			return false;
		}
		if (dragged.waypoint.getId().equals(target.waypoint.getId())) {
			return false;
		}

		Waypoint draggedWaypoint = dragged.waypoint;
		Waypoint targetWaypoint = target.waypoint;
		String draggedGroupId = wWaypointsClient.waypointManager.getGroupIdForWaypoint(draggedWaypoint.getId());
		String draggedFolderId = wWaypointsClient.waypointManager.getFolderIdForWaypoint(draggedWaypoint.getId());
		String targetGroupId = target.groupId;
		String targetFolderId = target.folderId;
		if (!allowMoveInto) {
			String activeGroupId = null;
			String activeFolderId = null;
			WaypointMenuNavigation.State n = nav();
			if (n != null) {
				if (n.activeType() == WaypointMenuNavigation.ScopeType.GROUP) {
					activeGroupId = n.activeId();
				} else if (n.activeType() == WaypointMenuNavigation.ScopeType.FOLDER) {
					activeFolderId = n.activeId();
				}
			}
			if (target.groupHeader) {
				if (activeGroupId == null || !targetWaypoint.getId().equals(activeGroupId)) {
					targetGroupId = null;
				}
			} else if (targetGroupId != null) {
				if (activeGroupId == null || !targetGroupId.equals(activeGroupId)) {
					targetGroupId = null;
				}
			}
			if (target.folderHeader) {
				if (activeFolderId == null || !targetWaypoint.getId().equals(activeFolderId)) {
					targetFolderId = null;
				}
			} else if (targetFolderId != null) {
				if (activeFolderId == null || !targetFolderId.equals(activeFolderId)) {
					targetFolderId = null;
				}
			}
		}
		boolean forceRoot = isDragOutOfContainer(mouseX, dragged.indent, draggedGroupId != null || draggedFolderId != null);
		String targetTopId = targetFolderId != null ? targetFolderId : (targetGroupId != null ? targetGroupId : targetWaypoint.getId());
		if (forceRoot) {
			targetGroupId = null;
			targetFolderId = null;
		}

		boolean draggedIsDeath = draggedWaypoint.isDeathWaypoint();
		boolean draggedInDeathsFolder = draggedFolderId != null && isDeathsFolderId(draggedFolderId);
		boolean targetIsDeathsFolder = targetFolderId != null && isDeathsFolderId(targetFolderId);
		if (draggedIsDeath) {
			// Death waypoints are locked to the Deaths folder (no moving out / grouping) to avoid duplication.
			if (!draggedInDeathsFolder || !targetIsDeathsFolder || targetGroupId != null) {
				showStatusToast("Death waypoints stay in the Deaths folder.");
				return false;
			}
		} else {
			// Nothing else can be moved into the Deaths folder.
			if (targetIsDeathsFolder) {
				showStatusToast("The Deaths folder is separate.");
				return false;
			}
		}
		UndoState before = captureUndoState();
		boolean changed = false;

		if (draggedWaypoint.getType() == Waypoint.Type.FOLDER) {
			String folderTargetTopId = targetFolderId != null ? targetFolderId : (targetGroupId != null ? targetGroupId : targetWaypoint.getId());
			if (!draggedWaypoint.getId().equals(folderTargetTopId)) {
				changed = dropAfter
					? wWaypointsClient.waypointManager.moveWaypointAfter(draggedWaypoint.getId(), folderTargetTopId)
					: wWaypointsClient.waypointManager.moveWaypointBefore(draggedWaypoint.getId(), folderTargetTopId);
			}
		} else if (targetFolderId != null && draggedWaypoint.getType() == Waypoint.Type.GROUP) {
			Waypoint targetFolder = wWaypointsClient.waypointManager.getById(targetFolderId);
			if (targetFolder == null || targetFolder.getType() != Waypoint.Type.FOLDER) {
				return false;
			}
			String anchorId = targetGroupId != null ? targetGroupId : (target.folderHeader ? null : targetWaypoint.getId());
			if (draggedFolderId != null && draggedFolderId.equals(targetFolderId)) {
				if (anchorId != null) {
					changed = dropAfter
						? wWaypointsClient.waypointManager.moveFolderMemberAfter(targetFolderId, draggedWaypoint.getId(), anchorId)
						: wWaypointsClient.waypointManager.moveFolderMemberBefore(targetFolderId, draggedWaypoint.getId(), anchorId);
				}
			} else {
				if (draggedFolderId != null) {
					wWaypointsClient.waypointManager.removeWaypointFromFolder(draggedWaypoint.getId());
					changed = true;
				}
				if (draggedGroupId != null) {
					// Should never happen, but keep invariants intact.
					wWaypointsClient.waypointManager.removeWaypointFromGroup(draggedWaypoint.getId());
					changed = true;
				}
				boolean added = wWaypointsClient.waypointManager.addMemberToFolder(targetFolder, draggedWaypoint);
				changed |= added;
				if (added && anchorId != null) {
					if (dropAfter) {
						wWaypointsClient.waypointManager.moveFolderMemberAfter(targetFolderId, draggedWaypoint.getId(), anchorId);
					} else {
						wWaypointsClient.waypointManager.moveFolderMemberBefore(targetFolderId, draggedWaypoint.getId(), anchorId);
					}
				}
			}
		} else if (targetGroupId != null) {
			Waypoint targetGroup = wWaypointsClient.waypointManager.getById(targetGroupId);
			if (targetGroup == null || targetGroup.getType() != Waypoint.Type.GROUP) {
				return false;
			}
			if (draggedWaypoint.getType() == Waypoint.Type.GROUP) {
				if (targetFolderId == null && draggedFolderId != null) {
					wWaypointsClient.waypointManager.removeWaypointFromFolder(draggedWaypoint.getId());
					changed = true;
				}
				String groupTargetTopId = targetFolderId != null ? targetFolderId : (target.groupHeader ? targetWaypoint.getId() : targetGroupId);
				if (!draggedWaypoint.getId().equals(groupTargetTopId)) {
					changed |= dropAfter
						? wWaypointsClient.waypointManager.moveWaypointAfter(draggedWaypoint.getId(), groupTargetTopId)
						: wWaypointsClient.waypointManager.moveWaypointBefore(draggedWaypoint.getId(), groupTargetTopId);
				}
			} else {
				if (draggedGroupId != null && draggedGroupId.equals(targetGroupId)) {
					if (!target.groupHeader) {
						changed = dropAfter
							? wWaypointsClient.waypointManager.moveGroupMemberAfter(targetGroupId, draggedWaypoint.getId(), targetWaypoint.getId())
							: wWaypointsClient.waypointManager.moveGroupMemberBefore(targetGroupId, draggedWaypoint.getId(), targetWaypoint.getId());
					}
				} else {
				changed = wWaypointsClient.waypointManager.addMemberToGroup(targetGroup, draggedWaypoint);
				if (changed && !target.groupHeader) {
					if (dropAfter) {
						wWaypointsClient.waypointManager.moveGroupMemberAfter(targetGroupId, draggedWaypoint.getId(), targetWaypoint.getId());
					} else {
							wWaypointsClient.waypointManager.moveGroupMemberBefore(targetGroupId, draggedWaypoint.getId(), targetWaypoint.getId());
						}
					}
				}
			}
		} else if (targetFolderId != null) {
			if (draggedWaypoint.getType() == Waypoint.Type.FOLDER) {
				return false;
			}
			Waypoint targetFolder = wWaypointsClient.waypointManager.getById(targetFolderId);
			if (targetFolder == null || targetFolder.getType() != Waypoint.Type.FOLDER) {
				return false;
			}

			if (draggedFolderId != null && draggedFolderId.equals(targetFolderId)) {
				if (!target.folderHeader) {
					changed = dropAfter
						? wWaypointsClient.waypointManager.moveFolderMemberAfter(targetFolderId, draggedWaypoint.getId(), targetWaypoint.getId())
						: wWaypointsClient.waypointManager.moveFolderMemberBefore(targetFolderId, draggedWaypoint.getId(), targetWaypoint.getId());
				}
			} else {
				if (draggedGroupId != null) {
					wWaypointsClient.waypointManager.removeWaypointFromGroup(draggedWaypoint.getId());
					changed = true;
				}
				if (draggedFolderId != null) {
					wWaypointsClient.waypointManager.removeWaypointFromFolder(draggedWaypoint.getId());
					changed = true;
				}
				boolean added = wWaypointsClient.waypointManager.addMemberToFolder(targetFolder, draggedWaypoint);
				changed |= added;
				if (added && !target.folderHeader) {
					if (dropAfter) {
						wWaypointsClient.waypointManager.moveFolderMemberAfter(targetFolderId, draggedWaypoint.getId(), targetWaypoint.getId());
					} else {
						wWaypointsClient.waypointManager.moveFolderMemberBefore(targetFolderId, draggedWaypoint.getId(), targetWaypoint.getId());
					}
				}
			}
		} else {
			if (draggedGroupId != null) {
				wWaypointsClient.waypointManager.removeWaypointFromGroup(draggedWaypoint.getId());
				changed = true;
			}
			if (draggedFolderId != null) {
				wWaypointsClient.waypointManager.removeWaypointFromFolder(draggedWaypoint.getId());
				changed = true;
			}
			String anchorId = forceRoot ? targetTopId : targetWaypoint.getId();
			changed |= dropAfter
				? wWaypointsClient.waypointManager.moveWaypointAfter(draggedWaypoint.getId(), anchorId)
				: wWaypointsClient.waypointManager.moveWaypointBefore(draggedWaypoint.getId(), anchorId);
		}

		if (changed) {
			pushUndoState(before);
			if (!isCustomSortOrder() && minecraft != null && minecraft.player != null) {
				wWaypointsClient.waypointManager.applyWaypointMenuGroupMemberSortNow(minecraft.player.blockPosition());
			}
			wWaypointsClient.saveWaypoints();
			applySearchFilter();
			rebuildList();
			updateActionButtons();
		}
		return changed;
	}

	private List<ListEntry> getMultiDragEntriesInListOrder() {
		if (dragSelectionOrderedIds.isEmpty()) {
			if (multiSelectedIds.size() <= 1) {
				return List.of();
			}
		}
		List<ListEntry> out = new ArrayList<>();
		if (!dragSelectionOrderedIds.isEmpty()) {
			for (String id : dragSelectionOrderedIds) {
				if (id == null) continue;
				for (ListEntry entry : listEntries) {
					if (entry == null || entry.waypoint == null) continue;
					if (id.equals(entry.waypoint.getId())) {
						out.add(entry);
						break;
					}
				}
			}
		} else {
			for (ListEntry entry : listEntries) {
				if (entry == null || entry.waypoint == null) {
					continue;
				}
				if (multiSelectedIds.contains(entry.waypoint.getId())) {
					out.add(entry);
				}
			}
		}
		return out;
	}

	private boolean handleDropMulti(ListEntry dragged, ListEntry target, boolean dropAfter, double mouseX, double mouseY, boolean allowMoveInto) {
		if (dragged == null || target == null || dragged.waypoint == null || target.waypoint == null) {
			return false;
		}
		if (dragSelectionIds.size() <= 1) {
			return handleDrop(dragged, target, dropAfter, mouseX, allowMoveInto);
		}
		if (dragSelectionInvalid) {
			return false;
		}
		if (dragSelectionIds.contains(target.waypoint.getId())) {
			return false;
		}

		List<ListEntry> draggedEntries = getMultiDragEntriesInListOrder();
		if (draggedEntries.size() <= 1) {
			return handleDrop(dragged, target, dropAfter, mouseX, allowMoveInto);
		}

		boolean headerTarget = target.folderHeader || target.groupHeader;
		boolean wantsMoveInto = headerTarget && allowMoveInto;

		if (dragSelectionHasFolder) {
			if (target.waypoint.getType() != Waypoint.Type.FOLDER) {
				return false;
			}
			if (wantsMoveInto) {
				return false;
			}
			UndoState before = captureUndoState();
			boolean changed = false;
			String anchorId = target.waypoint.getId();
			if (dropAfter) {
				for (ListEntry entry : draggedEntries) {
					if (entry == null || entry.waypoint == null) continue;
					String id = entry.waypoint.getId();
					changed |= wWaypointsClient.waypointManager.moveWaypointAfter(id, anchorId);
					anchorId = id;
				}
			} else {
				for (int i = draggedEntries.size() - 1; i >= 0; i--) {
					ListEntry entry = draggedEntries.get(i);
					if (entry == null || entry.waypoint == null) continue;
					String id = entry.waypoint.getId();
					changed |= wWaypointsClient.waypointManager.moveWaypointBefore(id, anchorId);
					anchorId = id;
				}
			}
			if (changed) {
				pushUndoState(before);
				if (!isCustomSortOrder() && minecraft != null && minecraft.player != null) {
					wWaypointsClient.waypointManager.applyWaypointMenuGroupMemberSortNow(minecraft.player.blockPosition());
				}
				wWaypointsClient.saveWaypoints();
				applySearchFilter();
				rebuildList();
				updateActionButtons();
			}
			return changed;
		}

		UndoState before = captureUndoState();
		boolean changed = false;

		String targetGroupId = target.groupId;
		String targetFolderId = target.folderId;
		if (!allowMoveInto) {
			String activeGroupId = null;
			String activeFolderId = null;
			WaypointMenuNavigation.State n = nav();
			if (n != null) {
				if (n.activeType() == WaypointMenuNavigation.ScopeType.GROUP) {
					activeGroupId = n.activeId();
				} else if (n.activeType() == WaypointMenuNavigation.ScopeType.FOLDER) {
					activeFolderId = n.activeId();
				}
			}
			if (target.groupHeader) {
				if (activeGroupId == null || !target.waypoint.getId().equals(activeGroupId)) {
					targetGroupId = null;
				}
			} else if (targetGroupId != null) {
				if (activeGroupId == null || !targetGroupId.equals(activeGroupId)) {
					targetGroupId = null;
				}
			}
			if (target.folderHeader) {
				if (activeFolderId == null || !target.waypoint.getId().equals(activeFolderId)) {
					targetFolderId = null;
				}
			} else if (targetFolderId != null) {
				if (activeFolderId == null || !targetFolderId.equals(activeFolderId)) {
					targetFolderId = null;
				}
			}
		}
		String targetTopId = targetFolderId != null ? targetFolderId : (targetGroupId != null ? targetGroupId : target.waypoint.getId());
		boolean forceRoot = isDragOutOfContainer(mouseX, dragSelectionMinIndent, dragSelectionGroupId != null || dragSelectionFolderId != null);
		if (forceRoot) {
			targetGroupId = null;
			targetFolderId = null;
		}

		boolean anyDeath = false;
		boolean allDeath = true;
		for (ListEntry entry : draggedEntries) {
			if (entry == null || entry.waypoint == null) continue;
			boolean isDeath = entry.waypoint.isDeathWaypoint();
			anyDeath |= isDeath;
			allDeath &= isDeath;
		}
		if (anyDeath) {
			boolean inDeaths = dragSelectionFolderId != null && isDeathsFolderId(dragSelectionFolderId);
			boolean targetIsDeaths = targetFolderId != null && isDeathsFolderId(targetFolderId);
			if (!allDeath || !inDeaths || !targetIsDeaths || targetGroupId != null) {
				showStatusToast("Death waypoints stay in the Deaths folder.");
				return false;
			}
		} else if (targetFolderId != null && isDeathsFolderId(targetFolderId)) {
			showStatusToast("The Deaths folder is separate.");
			return false;
		}
		if (targetGroupId != null) {
			for (ListEntry entry : draggedEntries) {
				Waypoint waypoint = entry.waypoint;
				if (waypoint == null) {
					continue;
				}
				if (waypoint.getType() == Waypoint.Type.GROUP || waypoint.getType() == Waypoint.Type.FOLDER) {
					return false;
				}
			}
			Waypoint targetGroup = wWaypointsClient.waypointManager.getById(targetGroupId);
			if (targetGroup == null || targetGroup.getType() != Waypoint.Type.GROUP) {
				return false;
			}
			for (ListEntry entry : draggedEntries) {
				Waypoint waypoint = entry.waypoint;
				if (waypoint == null || waypoint.getType() == Waypoint.Type.FOLDER) {
					continue;
				}
				changed |= wWaypointsClient.waypointManager.addMemberToGroup(targetGroup, waypoint);
			}
			if (!target.groupHeader) {
				String anchorId = target.waypoint.getId();
				if (dropAfter) {
					for (ListEntry entry : draggedEntries) {
						String id = entry.waypoint.getId();
						wWaypointsClient.waypointManager.moveGroupMemberAfter(targetGroupId, id, anchorId);
						anchorId = id;
					}
				} else {
					for (int i = draggedEntries.size() - 1; i >= 0; i--) {
						String id = draggedEntries.get(i).waypoint.getId();
						wWaypointsClient.waypointManager.moveGroupMemberBefore(targetGroupId, id, anchorId);
						anchorId = id;
					}
				}
			}
		} else if (targetFolderId != null) {
			Waypoint targetFolder = wWaypointsClient.waypointManager.getById(targetFolderId);
			if (targetFolder == null || targetFolder.getType() != Waypoint.Type.FOLDER) {
				return false;
			}
			for (ListEntry entry : draggedEntries) {
				Waypoint waypoint = entry.waypoint;
				if (waypoint == null || waypoint.getType() == Waypoint.Type.FOLDER) {
					continue;
				}
				String groupId = wWaypointsClient.waypointManager.getGroupIdForWaypoint(waypoint.getId());
				if (groupId != null) {
					wWaypointsClient.waypointManager.removeWaypointFromGroup(waypoint.getId());
					changed = true;
				}
				String folderId = wWaypointsClient.waypointManager.getFolderIdForWaypoint(waypoint.getId());
				if (folderId != null && !folderId.equals(targetFolderId)) {
					wWaypointsClient.waypointManager.removeWaypointFromFolder(waypoint.getId());
					changed = true;
				}
				changed |= wWaypointsClient.waypointManager.addMemberToFolder(targetFolder, waypoint);
			}

			if (!target.folderHeader) {
				String anchorId = target.waypoint.getId();
				if (dropAfter) {
					for (ListEntry entry : draggedEntries) {
						String id = entry.waypoint.getId();
						wWaypointsClient.waypointManager.moveFolderMemberAfter(targetFolderId, id, anchorId);
						anchorId = id;
					}
				} else {
					for (int i = draggedEntries.size() - 1; i >= 0; i--) {
						String id = draggedEntries.get(i).waypoint.getId();
						wWaypointsClient.waypointManager.moveFolderMemberBefore(targetFolderId, id, anchorId);
						anchorId = id;
					}
				}
			}
		} else {
			for (ListEntry entry : draggedEntries) {
				Waypoint waypoint = entry.waypoint;
				if (waypoint == null || waypoint.getType() == Waypoint.Type.GROUP || waypoint.getType() == Waypoint.Type.FOLDER) {
					continue;
				}
				String groupId = wWaypointsClient.waypointManager.getGroupIdForWaypoint(waypoint.getId());
				if (groupId != null) {
					wWaypointsClient.waypointManager.removeWaypointFromGroup(waypoint.getId());
					changed = true;
				}
				String folderId = wWaypointsClient.waypointManager.getFolderIdForWaypoint(waypoint.getId());
				if (folderId != null) {
					wWaypointsClient.waypointManager.removeWaypointFromFolder(waypoint.getId());
					changed = true;
				}
			}

			String anchorId = forceRoot ? targetTopId : target.waypoint.getId();
			if (dropAfter) {
				for (ListEntry entry : draggedEntries) {
					String id = entry.waypoint.getId();
					changed |= wWaypointsClient.waypointManager.moveWaypointAfter(id, anchorId);
					anchorId = id;
				}
			} else {
				for (int i = draggedEntries.size() - 1; i >= 0; i--) {
					String id = draggedEntries.get(i).waypoint.getId();
					changed |= wWaypointsClient.waypointManager.moveWaypointBefore(id, anchorId);
					anchorId = id;
				}
			}
		}

		if (changed) {
			pushUndoState(before);
			if (!isCustomSortOrder() && minecraft != null && minecraft.player != null) {
				wWaypointsClient.waypointManager.applyWaypointMenuGroupMemberSortNow(minecraft.player.blockPosition());
			}
			wWaypointsClient.saveWaypoints();
			applySearchFilter();
			rebuildList();
			updateActionButtons();
		}
		return changed;
	}

	private WaypointMenuNavigation.Entry parentNavigationEntry() {
		WaypointMenuNavigation.State n = nav();
		if (n == null) {
			return null;
		}
		List<WaypointMenuNavigation.Entry> stack = n.stack();
		if (stack.isEmpty()) {
			return null;
		}
		int parentIdx = stack.size() - 2;
		if (parentIdx < 0) {
			return null;
		}
		return stack.get(parentIdx);
	}

	private boolean moveDragSelectionToRootFromContainer() {
		if (!isRootScope()) {
			return false;
		}
		if (dragSelectionInvalid) {
			return false;
		}
		if (dragSelectionGroupId == null && dragSelectionFolderId == null) {
			return false;
		}
		List<ListEntry> draggedEntries = dragSelectionIds.size() > 1
			? getMultiDragEntriesInListOrder()
			: (draggingEntry != null ? List.of(draggingEntry) : List.of());
		if (draggedEntries.isEmpty()) {
			return false;
		}
		java.util.Set<String> movingIds = new java.util.HashSet<>();
		for (ListEntry entry : draggedEntries) {
			if (entry == null || entry.waypoint == null) continue;
			String id = entry.waypoint.getId();
			if (id != null) {
				movingIds.add(id);
			}
		}

		boolean anyDeath = false;
		boolean allDeath = true;
		for (ListEntry entry : draggedEntries) {
			if (entry == null || entry.waypoint == null) continue;
			boolean isDeath = entry.waypoint.isDeathWaypoint();
			anyDeath |= isDeath;
			allDeath &= isDeath;
		}
		if (anyDeath) {
			showStatusToast("Death waypoints stay in the Deaths folder.");
			return false;
		}

		UndoState before = captureUndoState();
		boolean changed = false;
		for (ListEntry entry : draggedEntries) {
			Waypoint waypoint = entry.waypoint;
			if (waypoint == null || waypoint.getType() == Waypoint.Type.FOLDER) {
				continue;
			}
			String id = waypoint.getId();
			String groupId = wWaypointsClient.waypointManager.getGroupIdForWaypoint(id);
			if (groupId != null) {
				wWaypointsClient.waypointManager.removeWaypointFromGroup(id);
				changed = true;
			}
			String folderId = wWaypointsClient.waypointManager.getFolderIdForWaypoint(id);
			if (folderId != null) {
				wWaypointsClient.waypointManager.removeWaypointFromFolder(id);
				changed = true;
			}
		}

		String anchorId = lastRootAnchorId(movingIds);
		if (anchorId != null) {
			for (ListEntry entry : draggedEntries) {
				if (entry == null || entry.waypoint == null) continue;
				String id = entry.waypoint.getId();
				changed |= wWaypointsClient.waypointManager.moveWaypointAfter(id, anchorId);
				anchorId = id;
			}
		}

		if (changed) {
			pushUndoState(before);
			if (!isCustomSortOrder() && minecraft != null && minecraft.player != null) {
				wWaypointsClient.waypointManager.applyWaypointMenuGroupMemberSortNow(minecraft.player.blockPosition());
			}
			wWaypointsClient.saveWaypoints();
			applySearchFilter();
			rebuildList();
			updateActionButtons();
		}
		return changed;
	}

	private boolean moveDragSelectionToParent() {
		if (!isContainerScope()) {
			return false;
		}
		if (dragSelectionInvalid) {
			return false;
		}
		UndoState before = captureUndoState();
		List<ListEntry> draggedEntries = dragSelectionIds.size() > 1
			? getMultiDragEntriesInListOrder()
			: (draggingEntry != null ? List.of(draggingEntry) : List.of());
		if (draggedEntries.isEmpty()) {
			return false;
		}
		java.util.Set<String> movingIds = new java.util.HashSet<>();
		for (ListEntry entry : draggedEntries) {
			if (entry == null || entry.waypoint == null) continue;
			String id = entry.waypoint.getId();
			if (id != null) {
				movingIds.add(id);
			}
		}

		boolean anyDeath = false;
		boolean allDeath = true;
		for (ListEntry entry : draggedEntries) {
			if (entry == null || entry.waypoint == null) continue;
			boolean isDeath = entry.waypoint.isDeathWaypoint();
			anyDeath |= isDeath;
			allDeath &= isDeath;
		}

		WaypointMenuNavigation.Entry parent = parentNavigationEntry();
		String parentFolderId = parent != null && parent.type() == WaypointMenuNavigation.ScopeType.FOLDER ? parent.id() : null;
		boolean parentIsDeaths = parentFolderId != null && isDeathsFolderId(parentFolderId);
		boolean inDeaths = false;
		WaypointMenuNavigation.State n = nav();
		if (n != null && n.activeType() == WaypointMenuNavigation.ScopeType.FOLDER) {
			String activeFolderId = n.activeId();
			inDeaths = activeFolderId != null && isDeathsFolderId(activeFolderId);
		} else if (n != null && n.activeType() == WaypointMenuNavigation.ScopeType.GROUP) {
			String groupId = n.activeId();
			String groupFolderId = groupId != null ? wWaypointsClient.waypointManager.getFolderIdForWaypoint(groupId) : null;
			inDeaths = groupFolderId != null && isDeathsFolderId(groupFolderId);
		}

		if (anyDeath) {
			if (!allDeath || !inDeaths || !parentIsDeaths) {
				showStatusToast("Death waypoints stay in the Deaths folder.");
				return false;
			}
		} else if (parentIsDeaths) {
			showStatusToast("The Deaths folder is separate.");
			return false;
		}

		boolean changed = false;
		if (parentFolderId != null) {
			Waypoint parentFolder = wWaypointsClient.waypointManager.getById(parentFolderId);
			if (parentFolder == null || parentFolder.getType() != Waypoint.Type.FOLDER) {
				return false;
			}
			for (ListEntry entry : draggedEntries) {
				Waypoint waypoint = entry.waypoint;
				if (waypoint == null || waypoint.getType() == Waypoint.Type.FOLDER) {
					continue;
				}
				String id = waypoint.getId();
				String groupId = wWaypointsClient.waypointManager.getGroupIdForWaypoint(id);
				if (groupId != null) {
					wWaypointsClient.waypointManager.removeWaypointFromGroup(id);
					changed = true;
				}
				String folderId = wWaypointsClient.waypointManager.getFolderIdForWaypoint(id);
				if (folderId != null && !folderId.equals(parentFolderId)) {
					wWaypointsClient.waypointManager.removeWaypointFromFolder(id);
					changed = true;
				}
				folderId = wWaypointsClient.waypointManager.getFolderIdForWaypoint(id);
				if (!parentFolderId.equals(folderId)) {
					changed |= wWaypointsClient.waypointManager.addMemberToFolder(parentFolder, waypoint);
				}
			}
			String anchorId = lastFolderAnchorId(parentFolderId, movingIds);
			if (anchorId != null) {
				for (ListEntry entry : draggedEntries) {
					if (entry == null || entry.waypoint == null) continue;
					String id = entry.waypoint.getId();
					wWaypointsClient.waypointManager.moveFolderMemberAfter(parentFolderId, id, anchorId);
					anchorId = id;
				}
			}
		} else {
			for (ListEntry entry : draggedEntries) {
				Waypoint waypoint = entry.waypoint;
				if (waypoint == null || waypoint.getType() == Waypoint.Type.FOLDER) {
					continue;
				}
				String id = waypoint.getId();
				String groupId = wWaypointsClient.waypointManager.getGroupIdForWaypoint(id);
				if (groupId != null) {
					wWaypointsClient.waypointManager.removeWaypointFromGroup(id);
					changed = true;
				}
				String folderId = wWaypointsClient.waypointManager.getFolderIdForWaypoint(id);
				if (folderId != null) {
					wWaypointsClient.waypointManager.removeWaypointFromFolder(id);
					changed = true;
				}
			}
			String anchorId = lastRootAnchorId(movingIds);
			if (anchorId != null) {
				for (ListEntry entry : draggedEntries) {
					if (entry == null || entry.waypoint == null) continue;
					String id = entry.waypoint.getId();
					changed |= wWaypointsClient.waypointManager.moveWaypointAfter(id, anchorId);
					anchorId = id;
				}
			}
		}

		if (changed) {
			pushUndoState(before);
			if (!isCustomSortOrder() && minecraft != null && minecraft.player != null) {
				wWaypointsClient.waypointManager.applyWaypointMenuGroupMemberSortNow(minecraft.player.blockPosition());
			}
			wWaypointsClient.saveWaypoints();
			applySearchFilter();
			rebuildList();
			updateActionButtons();
		}
		return changed;
	}

	private void rebuildList() {
		listEntries.clear();
		listEntries.addAll(buildListEntries());
		int content = listEntries.isEmpty() ? 0 : (listEntries.size() * listSpacing - listRowGap);
		listScroll = clampListScroll(listScroll, content);
		liveRefreshHash = computeLiveListHash();
	}

	private ListEntry resolveHoveredContainerEntry(double mouseY) {
		if (layoutRowTops == null || listEntries.isEmpty()) {
			return null;
		}
		if (mouseY < listTop || mouseY > listTop + listHeight) {
			return null;
		}
		ListEntry best = null;
		int bestIndent = -1;
		for (int i = 0; i < listEntries.size(); i++) {
			ListEntry entry = listEntries.get(i);
			if (entry == null || (!entry.folderHeader && !entry.groupHeader)) {
				continue;
			}
			double top = layoutRowTops[i];
			if (layoutRowClipTops != null && i < layoutRowClipTops.length) {
				top = Math.max(top, layoutRowClipTops[i]);
			}
			int endIndex = i;
			for (int j = i + 1; j < listEntries.size(); j++) {
				ListEntry next = listEntries.get(j);
				if (next == null || next.indent <= entry.indent) {
					break;
				}
				endIndex = j;
			}
			double bottom = layoutRowTops[endIndex] + listRowHeight;
			if (layoutRowClipBottoms != null && endIndex < layoutRowClipBottoms.length) {
				bottom = Math.min(bottom, layoutRowClipBottoms[endIndex]);
			}
			if (mouseY >= top && mouseY <= bottom) {
				if (entry.indent > bestIndent) {
					bestIndent = entry.indent;
					best = entry;
				}
			}
		}
		return best;
	}

	private DragIntentState resolveContainerHoverIntent(ListEntry containerEntry, double mouseX, double mouseY, boolean multiDragging) {
		if (containerEntry == null || containerEntry.waypoint == null) {
			return new DragIntentState(DragIntent.NONE, null, false, null, 0);
		}
		if (!containerEntry.folderHeader && !containerEntry.groupHeader) {
			return new DragIntentState(DragIntent.NONE, null, false, null, 0);
		}
		String invalidReason = dragDropInvalidReason(containerEntry, multiDragging);
		boolean customSort = isCustomSortOrder();
		if (customSort && !isMouseInContainerMoveIntoZone(containerEntry, mouseX) && !dragSelectionInvalid && invalidReason == null) {
			return new DragIntentState(DragIntent.NONE, null, false, null, 0);
		}
		DropTarget target = new DropTarget(containerEntry, false);
		Waypoint dragged = draggingEntry != null ? draggingEntry.waypoint : null;
		boolean moveIntoAllowed = isMoveIntoAllowed(containerEntry, dragged);
		int index = listEntries.indexOf(containerEntry);
		int rowY = index >= 0 ? rowTopForIndex(index) : (int) Math.round(mouseY - listRowHeight / 2.0);
		if (invalidReason != null || !moveIntoAllowed) {
			String reason = invalidReason != null ? invalidReason : "Not allowed.";
			return new DragIntentState(DragIntent.INVALID, target, false, reason, rowY);
		}
		return new DragIntentState(DragIntent.DROP_INTO, target, true, null, rowY);
	}

	private void enterCreateMode(boolean fillFromPlayer) {
		clearMultiSelection();
		setPassiveSelectedId(null);
		selected = null;
		selectedSnapshot = null;
		dirty = false;
		createDraftTouched = false;
		editUndoCaptured = false;
		nameField.setValue("");

		createDraftDefaults = copyDefaults(quickDefaultsForType(Waypoint.Type.NORMAL));
		createDraftComposition = null;
		createDraftLabelTouched = false;
		createDraftGlobals = null;
		ModConfig cfg = wWaypointsClient.getConfig();
		if (cfg != null && createDraftDefaults != null && !createDraftDefaults.overrideLabelStylist) {
			Waypoint.LabelType lt = (cfg.defaultLabelType != null && cfg.defaultLabelType != Waypoint.LabelType.NONE) ? cfg.defaultLabelType : Waypoint.LabelType.INITIAL;
			createDraftDefaults.labelType = lt;
			createDraftDefaults.showDistance = cfg.showDistance;
			createDraftDefaults.iconScale = null;
		}

		ModConfig.TypeDefaults d = createDraftDefaults;
		int rgb = (d != null && d.colorRule == ModConfig.DefaultColorRule.FIXED) ? d.fixedColorRgb : wWaypointsClient.pickNewWaypointColor(Waypoint.Type.NORMAL);
		float[] hsv = ColorUtil.rgbToHsv(rgb);
		setCurrentHsv(hsv[0], hsv[1], hsv[2], false);
		clearCreateCoordHints();
		suppressFieldUpdates = true;
		xField.setValue("");
		yField.setValue("");
		zField.setValue("");
		suppressFieldUpdates = false;

		if (fillFromPlayer && this.minecraft != null && this.minecraft.player != null) {
			BlockPos pos = wWaypointsClient.standingWaypointPos(this.minecraft.player);
			applyCreateCoordHints(pos);
		}

		updateActionButtons();
	}

	private void enterCreateModeAt(BlockPos pos) {
		enterCreateMode(false);
		if (pos == null) {
			return;
		}
		applyCreateCoordHints(pos);
	}

	private void enterCreateModeFromPreset(CreatePreset preset) {
		enterCreateMode(false);
		if (preset == null) {
			return;
		}
		suppressFieldUpdates = true;
		nameField.setValue(preset.name != null ? preset.name : "");
		xField.setValue(Integer.toString(preset.x));
		zField.setValue(Integer.toString(preset.z));
		if (preset.yAsHint) {
			yField.setValue("");
			if (this.minecraft != null && this.minecraft.player != null) {
				applyCreateCoordHints(wWaypointsClient.standingWaypointPos(this.minecraft.player));
			} else {
				applyCreateCoordHints(new BlockPos(preset.x, 64, preset.z));
			}
		} else {
			clearCreateCoordHints();
			int yy = preset.y != null ? preset.y : 64;
			yField.setValue(Integer.toString(yy));
		}
		suppressFieldUpdates = false;
		updateActionButtons();
	}

	private void clearCreateCoordHints() {
		createHintsActive = false;
		createHintX = null;
		createHintY = null;
		createHintZ = null;
		if (xField != null) xField.setSuggestion("");
		if (yField != null) yField.setSuggestion("");
		if (zField != null) zField.setSuggestion("");
	}

	private void applyCreateCoordHints(BlockPos pos) {
		if (pos == null || xField == null || yField == null || zField == null) {
			return;
		}
		createHintsActive = true;
		String nextX = Integer.toString(pos.getX());
		String nextY = Integer.toString(pos.getY());
		String nextZ = Integer.toString(pos.getZ());
		createHintX = nextX;
		createHintY = nextY;
		createHintZ = nextZ;
	}

	private void primaryAction() {
		if (selected == null) {
			createWaypoint();
			return;
		}
		enterCreateMode(true);
		updateActionButtons();
	}

	private void selectWaypoint(Waypoint waypoint) {
		if (waypoint == null) {
			enterCreateMode(false);
			rebuildList();
			return;
		}
		setPassiveSelectedId(null);
		selected = waypoint;
		selectedSnapshot = SelectedSnapshot.from(waypoint);
		dirty = false;
		editUndoCaptured = false;

		clearCreateCoordHints();

		suppressFieldUpdates = true;
		nameField.setValue(waypoint.getName() == null ? "" : waypoint.getName());

		if (waypoint.getType() == Waypoint.Type.GROUP) {
			double[] avg = groupAverage(waypoint.getId());
			if (avg != null) {
				xField.setValue(Integer.toString((int) Math.round(avg[0])));
				yField.setValue(Integer.toString((int) Math.round(avg[1])));
				zField.setValue(Integer.toString((int) Math.round(avg[2])));
			} else {
				xField.setValue(Integer.toString(waypoint.getX()));
				yField.setValue(Integer.toString(waypoint.getY()));
				zField.setValue(Integer.toString(waypoint.getZ()));
			}
		} else if (waypoint.getType() == Waypoint.Type.CLUMP) {
			double[] avg = wWaypointsClient.waypointManager.clumpAverage(waypoint.getId());
			if (avg != null) {
				xField.setValue(Integer.toString((int) Math.round(avg[0])));
				yField.setValue(Integer.toString((int) Math.round(avg[1])));
				zField.setValue(Integer.toString((int) Math.round(avg[2])));
			} else {
				xField.setValue(Integer.toString(waypoint.getX()));
				yField.setValue(Integer.toString(waypoint.getY()));
				zField.setValue(Integer.toString(waypoint.getZ()));
			}
		} else {
			xField.setValue(Integer.toString(waypoint.getX()));
			yField.setValue(Integer.toString(waypoint.getY()));
			zField.setValue(Integer.toString(waypoint.getZ()));
		}
		suppressFieldUpdates = false;

		setCurrentHsv(waypoint.getHueDeg(), waypoint.getSaturation(), waypoint.getValue(), false);

		updateActionButtons();
		rebuildList();
	}

	private String formatWaypointLabel(Waypoint waypoint) {
		if (waypoint.getType() == Waypoint.Type.GROUP) {
			String name = waypoint.getName() != null ? waypoint.getName().trim() : "";
			return name.isEmpty() ? "Group" : name;
		}
		if (waypoint.getType() == Waypoint.Type.FOLDER) {
			String name = waypoint.getName() != null ? waypoint.getName().trim() : "";
			return name.isEmpty() ? "Folder" : name;
		}
		if (waypoint.getType() == Waypoint.Type.CLUMP) {
			return wWaypointsClient.waypointManager.getClumpDisplayName(waypoint);
		}

		String coords = waypoint.getX() + ", " + waypoint.getY() + ", " + waypoint.getZ();
		String name = waypoint.getName() != null ? waypoint.getName().trim() : "";
		if (name.isEmpty()) {
			return "(" + coords + ")";
		}
		return name + " (" + coords + ")";
	}

	private int groupMemberCount(String groupId) {
		if (groupId == null) {
			return 0;
		}
		GroupData data = wWaypointsClient.waypointManager.getGroupData(groupId);
		if (data == null) {
			return 0;
		}
		int count = 0;
		for (String memberId : data.getMemberIds()) {
			if (memberId != null && wWaypointsClient.waypointManager.getById(memberId) != null) {
				count++;
			}
		}
		return count;
	}

	private double[] groupAverage(String groupId) {
		if (groupId == null || groupId.isBlank()) {
			return null;
		}
		List<Waypoint> members = wWaypointsClient.waypointManager.getGroupMembers(groupId);
		if (members == null || members.isEmpty()) {
			return null;
		}
		int minX = Integer.MAX_VALUE;
		int minY = Integer.MAX_VALUE;
		int minZ = Integer.MAX_VALUE;
		int maxX = Integer.MIN_VALUE;
		int maxY = Integer.MIN_VALUE;
		int maxZ = Integer.MIN_VALUE;
		boolean any = false;
		for (Waypoint wp : members) {
			if (wp == null || wp.getType() == Waypoint.Type.GROUP) continue;
			BlockPos p = wp.getPosition();
			minX = Math.min(minX, p.getX());
			minY = Math.min(minY, p.getY());
			minZ = Math.min(minZ, p.getZ());
			maxX = Math.max(maxX, p.getX());
			maxY = Math.max(maxY, p.getY());
			maxZ = Math.max(maxZ, p.getZ());
			any = true;
		}
		if (!any) {
			return null;
		}
		double centerX = (minX + maxX) / 2.0;
		double centerY = (minY + maxY) / 2.0;
		double centerZ = (minZ + maxZ) / 2.0;
		return new double[] { centerX, centerY, centerZ };
	}

	private String ellipsizeToWidth(String text, int maxWidthPx) {
		if (text == null) {
			return "";
		}
		if (maxWidthPx <= 0) {
			return "";
		}
		if (this.font == null || this.font.width(text) <= maxWidthPx) {
			return text;
		}
		String ellipsis = "...";
		int ellW = this.font.width(ellipsis);
		if (ellW >= maxWidthPx) {
			// Best-effort fall back without ellipsis if there's no room.
			return text;
		}
		String base = this.font.plainSubstrByWidth(text, Math.max(0, maxWidthPx - ellW));
		if (base == null || base.isEmpty()) {
			return ellipsis;
		}
		return base + ellipsis;
	}

	private String formatEntryLabel(ListEntry entry) {
		return formatWaypointLabel(entry.waypoint);
	}





	private Waypoint.LabelType getCurrentEditLabelType() {
		Waypoint anchor = currentEditAnchor();
		if (anchor != null) {
			return anchor.getLabelType();
		}
		ModConfig.TypeDefaults d = createDraftDefaults();
		return d != null ? normalizeLabelType(d.labelType) : Waypoint.LabelType.INITIAL;
	}

	private Waypoint.DisplayMode getCurrentEditDisplayMode() {
		Waypoint anchor = currentEditAnchor();
		if (anchor != null) {
			return normalizeDisplayMode(anchor.getDisplayMode());
		}
		ModConfig.TypeDefaults d = createDraftDefaults();
		return normalizeDisplayMode(d != null ? d.displayMode : null);
	}

	private boolean isCurrentNameBlank() {
		String raw;
		if (nameField != null) {
			raw = nameField.getValue();
		} else if (selected != null) {
			raw = selected.getName();
		} else {
			raw = "";
		}
		return raw == null || raw.trim().isEmpty();
	}

	private void setEditLabelType(Waypoint.LabelType type) {
		Waypoint.LabelType next = (type != null && type != Waypoint.LabelType.NONE) ? type : Waypoint.LabelType.INITIAL;
		List<Waypoint> bulkSelection = currentBulkEditSelection();
		if (!bulkSelection.isEmpty() && currentBulkEditCollection() != null) {
			if (isCurrentEditLocked()) {
				updateActionButtons();
				return;
			}
			pushUndoState();
			for (Waypoint waypoint : bulkSelection) {
				if (waypoint == null) {
					continue;
				}
				waypoint.setLabelType(next);
				if (next == Waypoint.LabelType.ICON) {
					waypoint.setIconLabelMode(Waypoint.IconLabelMode.BLOCK);
					String currentIconId = waypoint.getIconId();
					if (waypoint.getType() == Waypoint.Type.CLUMP) {
						ClumpIconChoice choice = mostCommonBlockIconForClump(waypoint.getId(), currentIconId);
						if (choice != null && isDefaultIconId(currentIconId)) {
							waypoint.setIconId(choice.iconId);
						}
						wWaypointsClient.waypointManager.syncClumpMembersAppearance(waypoint.getId(), waypoint.getColor(), waypoint.getIconId());
					} else if (isDefaultIconId(currentIconId)) {
						String worldIconId = iconIdForWorldBlock(waypoint.getPosition());
						if (worldIconId != null && !worldIconId.isBlank()) {
							waypoint.setIconId(worldIconId);
						}
					}
				}
			}
			markDirty();
		} else if (selected != null) {
			if (isSelectedLockedIncludingContainers()) {
				updateActionButtons();
				return;
			}
			if (selected.getLabelType() != next) {
				pushUndoState();
			}
			selected.setLabelType(next);
			// 0.0.6+: Icon labels are always "block icon" (no per-waypoint mode toggle).
			if (next == Waypoint.LabelType.ICON) {
				selected.setIconLabelMode(Waypoint.IconLabelMode.BLOCK);
				String currentIconId = selected.getIconId();
				if (selected.getType() == Waypoint.Type.CLUMP) {
					ClumpIconChoice choice = mostCommonBlockIconForClump(selected.getId(), currentIconId);
					if (choice != null && isDefaultIconId(currentIconId)) {
						selected.setIconId(choice.iconId);
						wWaypointsClient.waypointManager.syncClumpMembersAppearance(selected.getId(), selected.getColor(), selected.getIconId());
					}
				} else if (isDefaultIconId(currentIconId)) {
					String worldIconId = iconIdForWorldBlock(selected.getPosition());
					if (worldIconId != null && !worldIconId.isBlank()) {
						selected.setIconId(worldIconId);
					}
				}
			}
			markDirty();
		} else {
			ModConfig.TypeDefaults d = createDraftDefaults();
			if (d != null) {
				d.labelType = next;
			}
			if (next == Waypoint.LabelType.ICON && isDefaultIconId(getCurrentEditIconId())) {
				BlockPos pos = readPosFromFields();
				if (pos == null && this.minecraft != null && this.minecraft.player != null) {
					pos = wWaypointsClient.standingWaypointPos(this.minecraft.player);
				}
				if (d != null) {
					String worldIconId = iconIdForWorldBlock(pos);
					d.iconId = worldIconId != null && !worldIconId.isBlank() ? worldIconId : DEFAULT_BLOCK_ICON_ID;
				}
			}
		}
		updateActionButtons();
	}

	private LabelPreset currentSourcePreset() {
		LabelPresetStore.ensureLoaded();
		String presetId = null;
		List<Waypoint> bulkSelection = currentBulkEditSelection();
		if (!bulkSelection.isEmpty() && currentBulkEditCollection() != null) {
			for (Waypoint waypoint : bulkSelection) {
				if (waypoint == null) return null;
				String id = effectiveSourcePresetId(waypoint);
				if (id == null) return null;
				if (presetId == null) presetId = id;
				else if (!presetId.equals(id)) return null;
			}
		} else if (selected != null) {
			presetId = effectiveSourcePresetId(selected);
		} else {
			ModConfig.TypeDefaults defaults = createDraftDefaults != null ? createDraftDefaults : quickDefaultsForType(Waypoint.Type.NORMAL);
			if (defaults != null && defaults.defaultLabelPresetId != null && !defaults.defaultLabelPresetId.isBlank()) {
				presetId = defaults.defaultLabelPresetId;
			}
			if (presetId == null || presetId.isBlank() || LabelPresetStore.findById(presetId) == null) {
				presetId = LabelPresetStore.defaultPresetId();
				if (createDraftDefaults != null) {
					createDraftDefaults.defaultLabelPresetId = presetId;
				}
			}
		}
		return presetId != null ? LabelPresetStore.findById(presetId) : null;
	}

	/**
	 * Returns a non-null source preset id for a waypoint when one can be inferred. Falls back to
	 * the waypoint's type defaults, then to the first My Preset. Used so the waypoint label preset
	 * dropdown always shows an active preset rather than "Custom style".
	 */
	private String effectiveSourcePresetId(Waypoint waypoint) {
		if (waypoint == null) return null;
		if (waypoint.getType() == Waypoint.Type.FOLDER || waypoint.isDeathWaypoint() || waypoint.isAutoSupplyDrop() || waypoint.isAutoPickWaypoint() || wWaypointsClient.isAutoPickWaypoint(waypoint)) {
			return null;
		}
		if (waypoint.hasSourcePresetId()) {
			String id = waypoint.getSourcePresetId();
			if (LabelPresetStore.findById(id) != null) return id;
		}
		ModConfig.TypeDefaults defaults = quickDefaultsForType(waypoint.getType());
		if (defaults != null && defaults.defaultLabelPresetId != null && !defaults.defaultLabelPresetId.isBlank()) {
			if (LabelPresetStore.findById(defaults.defaultLabelPresetId) != null) {
				return defaults.defaultLabelPresetId;
			}
		}
		String fallback = LabelPresetStore.defaultPresetId();
		if (fallback != null && !fallback.isBlank()) return fallback;
		return null;
	}

	private String labelPresetDropdownText(LabelPreset preset) {
		if (preset == null) {
			return currentWaypointStyleStatus();
		}
		return presetNameForWaypointMenu(preset);
	}

	private List<LabelPreset> visibleLabelPresetChoices() {
		LabelPresetStore.ensureLoaded();
		ArrayList<LabelPreset> choices = new ArrayList<>();
		for (LabelPreset preset : LabelPresetStore.visiblePresets()) {
			addPresetChoiceIfValid(choices, preset);
		}
		return choices;
	}

	private void addPresetChoiceIfValid(List<LabelPreset> choices, LabelPreset preset) {
		if (choices == null || preset == null || preset.id == null || preset.id.isBlank()) {
			return;
		}
		String name = preset.name != null ? preset.name.trim() : "";
		if ("Multiple presets".equalsIgnoreCase(name)) {
			return;
		}
		for (LabelPreset existing : choices) {
			if (existing != null && preset.id.equals(existing.id)) {
				return;
			}
		}
		choices.add(preset);
	}

	private String currentWaypointStyleStatus() {
		String bulkStatus = currentBulkWaypointStyleStatus();
		if (bulkStatus != null) {
			return bulkStatus;
		}
		Waypoint waypoint = representativeStyleTarget();
		String special = specialPresetLabelForWaypoint(waypoint);
		if (special != null) {
			return special;
		}
		LabelPreset preset = currentSourcePreset();
		String name = preset != null ? presetNameForWaypointMenu(preset) : "(no preset)";
		if (waypointHasCustomStyle(waypoint, preset)) {
			return name + " [Customized]";
		}
		return name;
	}

	private String currentBulkWaypointStyleStatus() {
		List<Waypoint> bulkSelection = currentBulkEditSelection();
		if (bulkSelection.isEmpty() || currentBulkEditCollection() == null || !bulkSelectionSupportsLabels()) {
			return null;
		}
		String sharedKey = null;
		LabelPreset sharedPreset = null;
		String sharedSpecial = null;
		boolean mixed = false;
		boolean customized = false;
		for (Waypoint waypoint : bulkSelection) {
			if (waypoint == null || waypoint.getType() == Waypoint.Type.FOLDER) {
				continue;
			}
			String key;
			LabelPreset preset = null;
			String special = specialPresetLabelForWaypoint(waypoint);
			if (special != null) {
				key = "special:" + special;
			} else {
				String presetId = effectiveSourcePresetId(waypoint);
				preset = presetId != null ? LabelPresetStore.findById(presetId) : null;
				key = preset != null && preset.id != null ? "preset:" + preset.id : "none";
				key += waypointHasCustomStyle(waypoint, preset) ? ":customized" : ":preset";
			}
			if (sharedKey == null) {
				sharedKey = key;
				sharedPreset = preset;
				sharedSpecial = special;
			} else if (!sharedKey.equals(key)) {
				mixed = true;
			}
			if (special == null && waypointHasCustomStyle(waypoint, preset)) {
				customized = true;
			}
		}
		if (sharedKey == null) {
			return null;
		}
		if (mixed) {
			return "Multiple presets";
		}
		if (sharedSpecial != null) {
			return sharedSpecial;
		}
		String name = sharedPreset != null ? presetNameForWaypointMenu(sharedPreset) : "(no preset)";
		return customized ? name + " [Customized]" : name;
	}

	private String specialPresetLabelForWaypoint(Waypoint waypoint) {
		if (waypoint == null || waypoint.getType() != Waypoint.Type.NORMAL) return null;
		if (waypoint.isDeathWaypoint()) return "Death";
		if (waypoint.isAutoSupplyDrop()) return "Supply Drop";
		if (waypoint.isAutoPickWaypoint() || wWaypointsClient.isAutoPickWaypoint(waypoint)) return "Autopick";
		return null;
	}

	private boolean representativeUsesLockedSpecialPreset() {
		return specialPresetLabelForWaypoint(representativeStyleTarget()) != null;
	}

	private static String presetNameForWaypointMenu(LabelPreset preset) {
		return preset != null && preset.name != null && !preset.name.isBlank() ? preset.name : "Preset";
	}

	private boolean waypointHasCustomStyle(Waypoint waypoint, LabelPreset preset) {
		if (waypoint == null) return false;
		boolean hasComposition = waypoint.hasLabelComposition();
		boolean hasGlobals = waypoint.hasLabelGlobals();
		if (!hasComposition && !hasGlobals) return false;
		if (preset == null) return true;
		boolean compositionMatches = !hasComposition
			|| LabelCompositions.equalsIgnoringSourcedFields(waypoint.getLabelComposition(), preset.composition);
		boolean globalsMatches = !hasGlobals || LabelGlobals.equals(waypoint.getLabelGlobals(), preset.globals);
		return !compositionMatches || !globalsMatches;
	}

	private Waypoint singleEditableStyleTarget() {
		List<Waypoint> bulkSelection = currentBulkEditSelection();
		if (!bulkSelection.isEmpty() && currentBulkEditCollection() != null) {
			if (isCurrentEditLocked() || !bulkSelectionSupportsLabels()) return null;
			return representativeStyleTarget();
		}
		if (selected == null) return null;
		if (isSelectedLockedIncludingContainers()) return null;
		if (false && false) return null;
		return selected;
	}

	private Waypoint singleDisplayedStyleTarget() {
		List<Waypoint> bulkSelection = currentBulkEditSelection();
		if (!bulkSelection.isEmpty() && currentBulkEditCollection() != null) {
			return bulkSelectionSupportsLabels() ? representativeStyleTarget() : null;
		}
		return selected;
	}

	private List<Waypoint> currentEditableStyleTargets() {
		List<Waypoint> bulkSelection = currentBulkEditSelection();
		if (!bulkSelection.isEmpty() && currentBulkEditCollection() != null) {
			if (isCurrentEditLocked() || !bulkSelectionSupportsLabels()) {
				return List.of();
			}
			return bulkSelection.stream()
				.filter(waypoint -> waypoint != null && waypoint.getType() != Waypoint.Type.FOLDER)
				.toList();
		}
		Waypoint target = singleEditableStyleTarget();
		return target != null ? List.of(target) : List.of();
	}

	private LabelComposition createDraftComposition() {
		if (selected != null) {
			return null;
		}
		if (createDraftComposition == null) {
			LabelPreset preset = currentSourcePreset();
			if (preset != null && preset.composition != null) {
				createDraftComposition = LabelCompositions.deepCopy(preset.composition);
			}
			if (createDraftComposition == null) {
				createDraftComposition = LabelCompositions.defaultComposition();
			}
		}
		if (createDraftComposition.icon == null) {
			createDraftComposition.icon = new IconElement();
		}
		createDraftComposition.icon.visible = true;
		return createDraftComposition;
	}

	private boolean createDraftLabelDiffersFromPreset(LabelPreset preset) {
		if (!createDraftLabelTouched) {
			return false;
		}
		if (createDraftComposition == null && createDraftGlobals == null) {
			return false;
		}
		if (preset == null) {
			return createDraftComposition != null || createDraftGlobals != null;
		}
		boolean compositionDiffers = createDraftComposition != null
			&& !LabelCompositions.equals(createDraftComposition, preset.composition);
		boolean globalsDiffers = createDraftGlobals != null && !LabelGlobals.equals(createDraftGlobals, preset.globals);
		return compositionDiffers || globalsDiffers;
	}

	private LabelComposition effectiveStyleComposition(Waypoint waypoint) {
		ModConfig cfg = wWaypointsClient.getConfig();
		LabelComposition comp = LabelPresetStore.effectiveComposition(waypoint, cfg);
		if (comp == null && cfg != null) {
			cfg.ensureLabelComposition();
			comp = cfg.defaultLabelComposition;
		}
		return comp != null ? comp : LabelCompositions.defaultComposition();
	}

	private LabelGlobals effectiveStyleGlobals(Waypoint waypoint) {
		ModConfig cfg = wWaypointsClient.getConfig();
		LabelGlobals globals = LabelPresetStore.effectiveGlobals(waypoint);
		return globals != null ? globals : LabelGlobals.fromConfig(cfg);
	}

	private boolean hasVisibleEffectiveIconLayer(Waypoint waypoint) {
		LabelComposition comp = effectiveStyleComposition(waypoint);
		return comp != null && comp.icon != null && comp.icon.visible;
	}

	private boolean hasVisibleCurrentStyleIconLayer(Waypoint waypoint) {
		if (waypoint != null) {
			return hasVisibleEffectiveIconLayer(waypoint);
		}
		if (selected == null) {
			LabelComposition draft = createDraftComposition();
			return draft != null && draft.icon != null && draft.icon.visible;
		}
		LabelPreset preset = currentSourcePreset();
		return preset != null && preset.composition != null && preset.composition.icon != null && preset.composition.icon.visible;
	}

	private IconElement effectiveIconElement(Waypoint waypoint) {
		LabelComposition comp = effectiveStyleComposition(waypoint);
		return comp != null ? comp.icon : null;
	}

	private IconElement.Source currentQuickIconSource() {
		Waypoint waypoint = singleDisplayedStyleTarget();
		IconElement icon = waypoint != null ? effectiveIconElement(waypoint) : null;
		if (icon == null && selected == null) {
			LabelComposition draft = createDraftComposition();
			icon = draft != null ? draft.icon : null;
		}
		if (icon == null) {
			LabelPreset preset = currentSourcePreset();
			icon = preset != null && preset.composition != null ? preset.composition.icon : null;
		}
		return icon != null && icon.source != null ? icon.source : IconElement.Source.FIRST_LETTER;
	}

	private boolean bulkHasMultipleIconTypes() {
		return currentBulkIconSources().size() > 1;
	}

	private List<IconElement.Source> currentBulkIconSources() {
		List<Waypoint> bulkSelection = currentBulkEditSelection();
		if (bulkSelection.isEmpty() || currentBulkEditCollection() == null) {
			return List.of();
		}
		ArrayList<IconElement.Source> sources = new ArrayList<>();
		for (Waypoint waypoint : bulkSelection) {
			if (waypoint == null || waypoint.getType() == Waypoint.Type.FOLDER) {
				continue;
			}
			IconElement icon = effectiveIconElement(waypoint);
			IconElement.Source source = icon != null && icon.source != null ? icon.source : IconElement.Source.FIRST_LETTER;
			if (!sources.contains(source)) {
				sources.add(source);
			}
		}
		return sources;
	}

	private Waypoint currentBulkIconPreviewWaypoint() {
		List<Waypoint> targets = currentBulkIconPreviewTargets();
		if (targets.isEmpty()) {
			return null;
		}
		if (targets.size() == 1) {
			return targets.get(0);
		}
		long bucket = System.currentTimeMillis() / 1000L;
		int index = Math.floorMod((int) bucket, targets.size());
		return targets.get(index);
	}

	private List<Waypoint> currentBulkIconPreviewTargets() {
		List<Waypoint> bulkSelection = currentBulkEditSelection();
		if (bulkSelection.isEmpty() || currentBulkEditCollection() == null) {
			return List.of();
		}
		ArrayList<Waypoint> targets = new ArrayList<>();
		for (Waypoint waypoint : bulkSelection) {
			if (waypoint != null && waypoint.getType() != Waypoint.Type.FOLDER) {
				targets.add(waypoint);
			}
		}
		return targets;
	}

	private List<String> pinnedBlockIconValues() {
		ArrayList<String> values = new ArrayList<>();
		values.add(DEFAULT_BLOCK_DROPDOWN_ID);
		String selectedIcon = currentBlockIconDropdownValue();
		if (selectedIcon != null && !selectedIcon.isBlank() && !isDefaultBlockDropdownId(selectedIcon) && !isMultipleBlocksDropdownId(selectedIcon) && !values.contains(selectedIcon)) {
			values.add(selectedIcon);
		}
		if (isMultipleBlocksDropdownId(selectedIcon)) {
			values.add(MULTIPLE_BLOCKS_DROPDOWN_ID);
		}
		ModConfig cfg = wWaypointsClient.getConfig();
		if (cfg != null && cfg.pinnedBlockIcons != null) {
			for (String raw : cfg.pinnedBlockIcons) {
				String id = raw != null ? raw.trim() : "";
				if (id.isBlank()) {
					continue;
				}
				boolean exists = false;
				for (String value : values) {
					if (id.equals(value)) {
						exists = true;
						break;
					}
				}
				if (!exists) {
					values.add(id);
				}
			}
		}
		return values;
	}

	private String currentBlockIconDropdownValue() {
		String mixedBulk = currentMixedBulkBlockIconDropdownValue();
		if (mixedBulk != null) {
			return mixedBulk;
		}
		IconElement icon = currentQuickBlockIconElement();
		if (icon == null || icon.iconId == null || icon.iconId.isBlank() || isDefaultIconId(icon.iconId)) {
			return DEFAULT_BLOCK_DROPDOWN_ID;
		}
		return icon.iconId;
	}

	private String blockIconDropdownLabel(String iconId) {
		if (isMultipleBlocksDropdownId(iconId)) {
			return "Multiple Blocks";
		}
		if (isDefaultBlockDropdownId(iconId)) {
			return UiDropdown.isRenderingHeader() ? WaypointIcons.displayName(currentDefaultBlockPreviewIconId()) : "Default Block";
		}
		return WaypointIcons.displayName(iconId != null && !iconId.isBlank() ? iconId : DEFAULT_ICON_ID);
	}

	private String resolveBlockDropdownIconId(String iconId) {
		if (isMultipleBlocksDropdownId(iconId)) {
			return currentMixedBulkBlockPreviewIconId();
		}
		if (isDefaultBlockDropdownId(iconId)) {
			return currentDefaultBlockPreviewIconId();
		}
		return iconId != null && !iconId.isBlank() ? iconId : DEFAULT_ICON_ID;
	}

	private boolean isDefaultBlockDropdownId(String iconId) {
		return DEFAULT_BLOCK_DROPDOWN_ID.equals(iconId);
	}

	private boolean isMultipleBlocksDropdownId(String iconId) {
		return MULTIPLE_BLOCKS_DROPDOWN_ID.equals(iconId);
	}

	private String currentMixedBulkBlockIconDropdownValue() {
		List<String> ids = currentExplicitBulkBlockIconIds();
		return ids.size() > 1 ? MULTIPLE_BLOCKS_DROPDOWN_ID : null;
	}

	private String currentMixedBulkBlockPreviewIconId() {
		List<String> ids = currentExplicitBulkBlockIconIds();
		if (ids.isEmpty()) {
			return DEFAULT_ICON_ID;
		}
		if (ids.size() == 1) {
			return ids.get(0);
		}
		long bucket = System.currentTimeMillis() / 1000L;
		int index = Math.floorMod((int) bucket, ids.size());
		return ids.get(index);
	}

	private List<String> currentExplicitBulkBlockIconIds() {
		List<Waypoint> bulkSelection = currentBulkEditSelection();
		if (bulkSelection.isEmpty() || currentBulkEditCollection() == null) {
			return List.of();
		}
		ArrayList<String> ids = new ArrayList<>();
		boolean sawTarget = false;
		for (Waypoint waypoint : bulkSelection) {
			if (waypoint == null || waypoint.getType() == Waypoint.Type.FOLDER) {
				continue;
			}
			sawTarget = true;
			IconElement icon = effectiveIconElement(waypoint);
			String id = icon != null && icon.source == IconElement.Source.BLOCK ? icon.iconId : null;
			if (id == null || id.isBlank() || isDefaultIconId(id)) {
				return List.of();
			}
			if (!ids.contains(id)) {
				ids.add(id);
			}
		}
		return sawTarget ? ids : List.of();
	}

	private IconElement currentQuickBlockIconElement() {
		Waypoint waypoint = singleDisplayedStyleTarget();
		IconElement icon = waypoint != null ? effectiveIconElement(waypoint) : null;
		if (icon == null && selected == null) {
			LabelComposition draft = createDraftComposition();
			icon = draft != null ? draft.icon : null;
		}
		if (icon == null) {
			LabelPreset preset = currentSourcePreset();
			icon = preset != null && preset.composition != null ? preset.composition.icon : null;
		}
		return icon;
	}

	private List<String> pinnedCustomIconValues() {
		ArrayList<String> values = new ArrayList<>();
		String selectedIcon = currentCustomIconDropdownValue();
		if (isMultipleCustomIconsDropdownId(selectedIcon)) {
			values.add(MULTIPLE_CUSTOM_ICONS_DROPDOWN_ID);
		} else if (selectedIcon != null && !selectedIcon.isBlank()) {
			values.add(selectedIcon);
		}
		List<String> available = CustomIcons.listAvailable();
		ModConfig cfg = wWaypointsClient.getConfig();
		boolean hasPinnedAvailable = false;
		if (cfg != null && cfg.pinnedCustomIcons != null) {
			for (String raw : cfg.pinnedCustomIcons) {
				String name = raw != null ? raw.trim() : "";
				if (name.isBlank() || !available.contains(name)) {
					continue;
				}
				hasPinnedAvailable = true;
				if (values.contains(name)) {
					continue;
				}
				values.add(name);
			}
		}
		if (!hasPinnedAvailable) {
			for (String name : available) {
				if (name != null && !name.isBlank() && !values.contains(name)) {
					values.add(name);
				}
			}
		}
		if (values.isEmpty()) {
			values.add("");
		}
		return values;
	}

	private String currentCustomIconDropdownValue() {
		String mixedBulk = currentMixedBulkCustomIconDropdownValue();
		if (mixedBulk != null) {
			return mixedBulk;
		}
		return currentCustomIconFile();
	}

	private String customIconDropdownLabel(String name) {
		if (isMultipleCustomIconsDropdownId(name)) {
			return "Multiple";
		}
		return name != null && !name.isBlank() ? name : "(none)";
	}

	private boolean isMultipleCustomIconsDropdownId(String name) {
		return MULTIPLE_CUSTOM_ICONS_DROPDOWN_ID.equals(name);
	}

	private String currentMixedBulkCustomIconDropdownValue() {
		List<String> names = currentExplicitBulkCustomIconFiles();
		return names.size() > 1 ? MULTIPLE_CUSTOM_ICONS_DROPDOWN_ID : null;
	}

	private String currentMixedBulkCustomPreviewFile() {
		List<String> names = currentExplicitBulkCustomIconFiles();
		names = names.stream().filter(name -> name != null && !name.isBlank()).toList();
		if (names.isEmpty()) {
			return "";
		}
		if (names.size() == 1) {
			return names.get(0);
		}
		long bucket = System.currentTimeMillis() / 1000L;
		int index = Math.floorMod((int) bucket, names.size());
		return names.get(index);
	}

	private List<String> currentExplicitBulkCustomIconFiles() {
		List<Waypoint> bulkSelection = currentBulkEditSelection();
		if (bulkSelection.isEmpty() || currentBulkEditCollection() == null) {
			return List.of();
		}
		ArrayList<String> names = new ArrayList<>();
		boolean sawTarget = false;
		for (Waypoint waypoint : bulkSelection) {
			if (waypoint == null || waypoint.getType() == Waypoint.Type.FOLDER) {
				continue;
			}
			sawTarget = true;
			IconElement icon = effectiveIconElement(waypoint);
			String name = icon != null && icon.source == IconElement.Source.CUSTOM && icon.customIconFile != null ? icon.customIconFile.trim() : "";
			if (!names.contains(name)) {
				names.add(name);
			}
		}
		return sawTarget ? names : List.of();
	}

	private String currentBlockIconId() {
		String dropdownValue = blockIconDropdown != null ? blockIconDropdown.getValue() : null;
		if (isMultipleBlocksDropdownId(dropdownValue)) {
			return currentMixedBulkBlockPreviewIconId();
		}
		if (isDefaultBlockDropdownId(dropdownValue)) {
			return currentDefaultBlockPreviewIconId();
		}
		Waypoint waypoint = singleDisplayedStyleTarget();
		String worldBlock = currentWorldBlockIconId(waypoint);
		IconElement icon = currentQuickBlockIconElement();
		if (worldBlock != null && !worldBlock.isBlank() && (icon == null || icon.iconId == null || icon.iconId.isBlank() || isDefaultIconId(icon.iconId))) {
			return worldBlock;
		}
		if (icon != null && isDefaultIconId(icon.iconId)) {
			String remembered = rememberedBlockIconId(waypoint);
			if (remembered != null && !remembered.isBlank()) {
				return remembered;
			}
			return DEFAULT_BLOCK_ICON_ID;
		}
		if (icon != null && icon.iconId != null && !icon.iconId.isBlank()) {
			return icon.iconId;
		}
		String remembered = rememberedBlockIconId(waypoint);
		return remembered != null && !remembered.isBlank() ? remembered : DEFAULT_BLOCK_ICON_ID;
	}

	private String currentDefaultBlockPreviewIconId() {
		List<String> defaults = currentDefaultBlockPreviewIconIds();
		if (defaults.isEmpty()) {
			return DEFAULT_BLOCK_ICON_ID;
		}
		if (defaults.size() == 1) {
			return defaults.get(0);
		}
		long bucket = System.currentTimeMillis() / 1000L;
		int index = Math.floorMod((int) bucket, defaults.size());
		return defaults.get(index);
	}

	private List<String> currentDefaultBlockPreviewIconIds() {
		ArrayList<String> ids = new ArrayList<>();
		List<Waypoint> bulkSelection = currentBulkEditSelection();
		if (!bulkSelection.isEmpty() && currentBulkEditCollection() != null) {
			for (Waypoint waypoint : bulkSelection) {
				if (waypoint == null || waypoint.getType() == Waypoint.Type.FOLDER) {
					continue;
				}
				String id = currentWorldBlockIconId(waypoint);
				if (id != null && !id.isBlank() && !ids.contains(id)) {
					ids.add(id);
				}
			}
		} else {
			Waypoint waypoint = singleDisplayedStyleTarget();
			String id = currentWorldBlockIconId(waypoint);
			if (id != null && !id.isBlank()) {
				ids.add(id);
			}
		}
		if (ids.isEmpty()) {
			if (!bulkSelection.isEmpty() && currentBulkEditCollection() != null) {
				for (Waypoint waypoint : bulkSelection) {
					String remembered = rememberedBlockIconId(waypoint);
					if (remembered != null && !remembered.isBlank() && !ids.contains(remembered)) {
						ids.add(remembered);
					}
				}
			} else {
				String remembered = rememberedBlockIconId(singleDisplayedStyleTarget());
				if (remembered != null && !remembered.isBlank()) {
					ids.add(remembered);
				}
			}
		}
		if (ids.isEmpty()) {
			ids.add(DEFAULT_BLOCK_ICON_ID);
		}
		return ids;
	}

	private String currentCustomIconFile() {
		Waypoint waypoint = singleDisplayedStyleTarget();
		IconElement icon = waypoint != null ? effectiveIconElement(waypoint) : null;
		if (icon == null && selected == null) {
			LabelComposition draft = createDraftComposition();
			icon = draft != null ? draft.icon : null;
		}
		if (icon == null) {
			LabelPreset preset = currentSourcePreset();
			icon = preset != null && preset.composition != null ? preset.composition.icon : null;
		}
		return icon != null && icon.customIconFile != null ? icon.customIconFile : "";
	}

	private String currentCustomIconPreviewFile() {
		String dropdownValue = customIconDropdown != null ? customIconDropdown.getValue() : null;
		if (isMultipleCustomIconsDropdownId(dropdownValue)) {
			return currentMixedBulkCustomPreviewFile();
		}
		return currentCustomIconFile();
	}

	private String currentWorldBlockIconId(Waypoint waypoint) {
		if (waypoint != null && waypoint.getType() == Waypoint.Type.CLUMP) {
			String majority = majorityClumpBlockIconId(waypoint);
			if (majority != null && !majority.isBlank()) {
				return majority;
			}
		}
		if (waypoint != null && waypoint.getPosition() != null) {
			return iconIdForWorldBlock(waypoint.getPosition());
		}
		if (selected == null && !isBulkEditActive()) {
			BlockPos pos = readPosFromFields();
			if (pos == null && this.minecraft != null && this.minecraft.player != null) {
				pos = wWaypointsClient.standingWaypointPos(this.minecraft.player);
			}
			if (pos != null) {
				return iconIdForWorldBlock(pos);
			}
		}
		return null;
	}

	private String majorityClumpBlockIconId(Waypoint waypoint) {
		if (waypoint == null || waypoint.getType() != Waypoint.Type.CLUMP || wWaypointsClient.waypointManager == null) {
			return null;
		}
		ClumpData data = wWaypointsClient.waypointManager.getClumpData(waypoint.getId());
		if (data == null || data.getMembersByPos().isEmpty()) {
			return null;
		}
		Map<String, Integer> counts = new HashMap<>();
		for (ClumpData.Member member : data.getMembersByPos().values()) {
			if (member == null) {
				continue;
			}
			String id = iconIdForWorldBlockIgnoringAir(member.pos());
			if (id == null || id.isBlank()) {
				continue;
			}
			counts.merge(id, 1, Integer::sum);
		}
		String best = null;
		int bestCount = -1;
		for (Map.Entry<String, Integer> entry : counts.entrySet()) {
			if (entry.getValue() > bestCount) {
				best = entry.getKey();
				bestCount = entry.getValue();
			}
		}
		return best;
	}

	private static String rememberedBlockIconId(Waypoint waypoint) {
		if (waypoint == null) {
			return null;
		}
		String iconId = waypoint.getIconId();
		return !WaypointIcons.isDefaultBlockIcon(iconId) ? iconId : null;
	}

	private void setQuickBlockIconId(String iconId) {
		if (isMultipleBlocksDropdownId(iconId)) {
			updateActionButtons();
			return;
		}
		String id = iconId != null && !iconId.isBlank() && !isDefaultBlockDropdownId(iconId) ? iconId : DEFAULT_BLOCK_ICON_ID;
		if (selected == null && !isBulkEditActive()) {
			LabelComposition draft = createDraftComposition();
			if (draft != null) {
				draft.icon.source = IconElement.Source.BLOCK;
				draft.icon.iconId = id;
				ModConfig.TypeDefaults d = createDraftDefaults();
				if (d != null) {
					d.iconId = id;
					d.labelType = Waypoint.LabelType.STYLIST;
				}
				createDraftLabelTouched = true;
				createDraftTouched = true;
				updateActionButtons();
			}
			return;
		}
		List<Waypoint> targets = currentEditableStyleTargets();
		if (targets.isEmpty()) {
			return;
		}
		pushUndoStateForEditIfNeeded("bulk-label-block-icon");
		for (Waypoint waypoint : targets) {
			Waypoint target = ensureWaypointCustomStyleSnapshot(waypoint);
			IconElement icon = ensureWaypointCustomIconElement(target);
			if (icon == null) {
				continue;
			}
			icon.source = IconElement.Source.BLOCK;
			if (isDefaultIconId(id)) {
				String resolved = target != null ? iconIdForWorldBlock(target.getPosition()) : null;
				icon.iconId = DEFAULT_BLOCK_ICON_ID;
				if (resolved != null && !resolved.isBlank()) {
					target.setIconId(resolved);
					target.clearPendingBlockIconResolution();
				} else {
					target.setPendingBlockIconResolution(true);
				}
			} else {
				icon.iconId = id;
				target.setIconId(id);
				target.clearPendingBlockIconResolution();
			}
		}
		saveWaypointCustomStyleChange();
	}

	private void setQuickCustomIconFile(String filename) {
		if (isMultipleCustomIconsDropdownId(filename)) {
			updateActionButtons();
			return;
		}
		String name = filename != null ? filename.trim() : "";
		if (selected == null && !isBulkEditActive()) {
			LabelComposition draft = createDraftComposition();
			if (draft != null) {
				draft.icon.source = IconElement.Source.CUSTOM;
				draft.icon.customIconFile = name;
				ModConfig.TypeDefaults d = createDraftDefaults();
				if (d != null) {
					d.labelType = Waypoint.LabelType.STYLIST;
				}
				createDraftLabelTouched = true;
				createDraftTouched = true;
				updateActionButtons();
			}
			return;
		}
		List<Waypoint> targets = currentEditableStyleTargets();
		if (targets.isEmpty()) {
			return;
		}
		pushUndoStateForEditIfNeeded("bulk-label-custom-icon");
		for (Waypoint waypoint : targets) {
			Waypoint target = ensureWaypointCustomStyleSnapshot(waypoint);
			IconElement icon = ensureWaypointCustomIconElement(target);
			if (icon == null) {
				continue;
			}
			icon.source = IconElement.Source.CUSTOM;
			icon.customIconFile = name;
		}
		saveWaypointCustomStyleChange();
	}

	private void openPresetLibrary() {
		if (this.minecraft != null) {
			this.minecraft.setScreen(new PresetLibraryScreen(this));
		}
	}

	@Override
	public void onPresetLibraryClosed() {
		LabelPresetStore.ensureLoaded();
	}

	@Override
	public void openPresetForEditing(String presetId) {
		if (this.minecraft != null) {
			this.minecraft.setScreen(SettingsScreen.labelPresetStylist(this, presetId));
		}
	}

	private boolean isCurrentLockEnabled() {
		List<Waypoint> bulkSelection = currentBulkEditSelection();
		if (!bulkSelection.isEmpty() && currentBulkEditCollection() != null) {
			return bulkSelection.stream().anyMatch(w -> w != null && w.isLocked());
		}
		return selected != null && selected.isLocked();
	}

	private boolean isCurrentWaypointVisible() {
		List<Waypoint> bulkSelection = currentBulkEditSelection();
		if (!bulkSelection.isEmpty() && currentBulkEditCollection() != null) {
			return bulkSelection.stream().noneMatch(WaypointListScreen::isHiddenInList);
		}
		return selected == null || !isHiddenInList(selected);
	}

	private void toggleCurrentWaypointVisible() {
		List<Waypoint> bulkSelection = currentBulkEditSelection();
		if (!bulkSelection.isEmpty() && currentBulkEditCollection() != null) {
			boolean nextVisible = !isCurrentWaypointVisible();
			setHidden(bulkSelection, !nextVisible);
			return;
		}
		if (selected != null) {
			setHidden(List.of(selected), isCurrentWaypointVisible());
		}
	}

	private void toggleCurrentLock() {
		List<Waypoint> bulkSelection = currentBulkEditSelection();
		if (!bulkSelection.isEmpty() && currentBulkEditCollection() != null) {
			toggleLockSelection(bulkSelection);
			return;
		}
		if (selected != null) {
			toggleLockSelection(List.of(selected));
		}
	}

	private void applyHexColorIfValid(String raw) {
		if (suppressColorHexFieldUpdate || raw == null) {
			return;
		}
		Integer parsed = HexColorText.parseFlexible(raw);
		if (parsed == null && raw != null && !raw.isBlank() && !HexColorText.looksLikeIncompleteHex(raw)) {
			parsed = 0x000000;
		}
		if (parsed == null) {
			return;
		}
		int rgb = parsed & 0xFFFFFF;
		if (colorPresetEditMode) {
			updateColorPresetEditRgb(rgb);
			return;
		}
		float[] hsv = ColorUtil.rgbToHsv(rgb);
		setCurrentHsv(hsv[0], hsv[1], hsv[2], selected != null || isBulkEditActive());
		if (selected == null && !isBulkEditActive()) {
			createDraftTouched = true;
		}
		updateActionButtons();
	}

	private Waypoint ensureWaypointCustomStyleSnapshot() {
		Waypoint waypoint = singleEditableStyleTarget();
		return ensureWaypointCustomStyleSnapshot(waypoint);
	}

	private Waypoint ensureWaypointCustomStyleSnapshot(Waypoint waypoint) {
		if (waypoint == null) return null;
		ensureWaypointSourcePresetId(waypoint);
		if (!waypoint.hasLabelComposition()) {
			waypoint.setLabelComposition(LabelCompositions.deepCopy(effectiveStyleComposition(waypoint)));
		}
		if (!waypoint.hasLabelGlobals()) {
			waypoint.setLabelGlobals(LabelGlobals.copy(effectiveStyleGlobals(waypoint)));
		}
		waypoint.setLabelType(Waypoint.LabelType.STYLIST);
		return waypoint;
	}

	private void ensureWaypointSourcePresetId(Waypoint waypoint) {
		if (waypoint == null || waypoint.hasSourcePresetId()) return;
		if (waypoint.getType() == Waypoint.Type.FOLDER || waypoint.isDeathWaypoint() || waypoint.isAutoSupplyDrop() || waypoint.isAutoPickWaypoint() || wWaypointsClient.isAutoPickWaypoint(waypoint)) return;
		String id = effectiveSourcePresetId(waypoint);
		if (id != null) {
			waypoint.setSourcePresetId(id);
		}
	}

	private IconElement ensureWaypointCustomIconElement(Waypoint waypoint) {
		if (waypoint == null) return null;
		ensureWaypointSourcePresetId(waypoint);
		LabelComposition comp = waypoint.getLabelComposition();
		if (comp == null) {
			waypoint.setLabelComposition(LabelCompositions.deepCopy(effectiveStyleComposition(waypoint)));
			comp = waypoint.getLabelComposition();
		}
		if (comp == null) return null;
		if (comp.icon == null) {
			comp.icon = new IconElement();
		}
		comp.icon.visible = true;
		return comp.icon;
	}

	private void saveWaypointCustomStyleChange() {
		markDirty();
		wWaypointsClient.saveWaypoints();
		WaypointOverlayLabelRenderer.clearSpriteCache();
		updateActionButtons();
	}

	private void setQuickIconSource(IconElement.Source source) {
		IconElement.Source next = source != null ? source : IconElement.Source.FIRST_LETTER;
		if (selected == null && !isBulkEditActive()) {
			LabelComposition draft = createDraftComposition();
			if (draft == null) return;
			draft.icon.source = next;
			if (draft.icon.source == IconElement.Source.BLOCK && isDefaultIconId(draft.icon.iconId)) {
				draft.icon.iconId = DEFAULT_BLOCK_ICON_ID;
			}
			ModConfig.TypeDefaults d = createDraftDefaults();
			if (d != null) {
				d.labelType = Waypoint.LabelType.STYLIST;
				d.iconId = draft.icon.iconId != null && !draft.icon.iconId.isBlank() ? draft.icon.iconId : DEFAULT_ICON_ID;
			}
			createDraftLabelTouched = true;
			createDraftTouched = true;
			updateActionButtons();
			return;
		}
		List<Waypoint> targets = currentEditableStyleTargets();
		if (targets.isEmpty()) return;
		pushUndoStateForEditIfNeeded("bulk-label-icon-source");
		for (Waypoint waypoint : targets) {
			Waypoint target = ensureWaypointCustomStyleSnapshot(waypoint);
			IconElement icon = ensureWaypointCustomIconElement(target);
			if (icon == null) continue;
			icon.source = next;
			if (icon.source == IconElement.Source.BLOCK && isDefaultIconId(icon.iconId)) {
				icon.iconId = DEFAULT_BLOCK_ICON_ID;
			}
		}
		saveWaypointCustomStyleChange();
	}

	private void openQuickIconValuePicker() {
		if (this.minecraft == null) return;
		if (selected == null && !isBulkEditActive()) {
			LabelComposition draft = createDraftComposition();
			IconElement icon = draft != null ? draft.icon : null;
			if (icon == null) return;
			if (icon.source == IconElement.Source.BLOCK) {
				String current = icon.iconId != null && !icon.iconId.isBlank() ? icon.iconId : currentBlockIconId();
				if (current == null || current.isBlank()) {
					current = DEFAULT_BLOCK_ICON_ID;
				}
				this.resumeCreateMode = true;
				this.minecraft.setScreen(new IconPickerScreen(this, id -> setQuickBlockIconId(id), true, current, null));
			} else if (icon.source == IconElement.Source.CUSTOM) {
				String current = icon.customIconFile != null ? icon.customIconFile : "";
				this.resumeCreateMode = true;
				this.minecraft.setScreen(new CustomIconPickerScreen(this, name -> {
					LabelComposition nextDraft = createDraftComposition();
					if (nextDraft == null || nextDraft.icon == null) return;
					nextDraft.icon.source = IconElement.Source.CUSTOM;
					nextDraft.icon.customIconFile = name != null ? name : "";
					createDraftLabelTouched = true;
					createDraftTouched = true;
					updateActionButtons();
				}, current));
			}
			return;
		}
		Waypoint waypoint = ensureWaypointCustomStyleSnapshot();
		IconElement icon = ensureWaypointCustomIconElement(waypoint);
		if (waypoint == null || icon == null) return;
		String returnId = waypoint.getId();
		if (icon.source == IconElement.Source.BLOCK) {
			String current = icon.iconId != null && !icon.iconId.isBlank() ? icon.iconId : iconIdForWorldBlock(waypoint.getPosition());
			this.resumeSelectedId = returnId;
			this.minecraft.setScreen(new IconPickerScreen(this, id -> {
				this.resumeSelectedId = returnId;
				setQuickBlockIconId(id);
			}, false, current, returnId));
		} else if (icon.source == IconElement.Source.CUSTOM) {
			String current = currentCustomIconPreviewFile();
			this.resumeSelectedId = returnId;
			this.minecraft.setScreen(new CustomIconPickerScreen(this, name -> {
				this.resumeSelectedId = returnId;
				setQuickCustomIconFile(name);
			}, current));
		}
	}

	private String quickIconPreviewId() {
		Waypoint waypoint = singleDisplayedStyleTarget();
		IconElement icon = waypoint != null ? effectiveIconElement(waypoint) : null;
		if (icon == null && selected == null) {
			LabelComposition draft = createDraftComposition();
			icon = draft != null ? draft.icon : null;
		}
		if (icon == null) {
			LabelPreset preset = currentSourcePreset();
			icon = preset != null && preset.composition != null ? preset.composition.icon : null;
		}
		if (icon == null || icon.source != IconElement.Source.BLOCK) return null;
		return icon.iconId != null && !icon.iconId.isBlank() ? icon.iconId : DEFAULT_ICON_ID;
	}

	private Component quickIconValueLabel() {
		Waypoint waypoint = singleDisplayedStyleTarget();
		IconElement icon = waypoint != null ? effectiveIconElement(waypoint) : null;
		if (icon == null && selected == null) {
			LabelComposition draft = createDraftComposition();
			icon = draft != null ? draft.icon : null;
		}
		if (icon == null) {
			LabelPreset preset = currentSourcePreset();
			icon = preset != null && preset.composition != null ? preset.composition.icon : null;
		}
		if (icon == null) return Component.literal("Icon");
		if (icon.source == IconElement.Source.BLOCK) {
			String iconId = icon.iconId != null && !icon.iconId.isBlank() ? icon.iconId : DEFAULT_ICON_ID;
			return Component.literal("Block: " + WaypointIcons.displayName(iconId));
		}
		if (icon.source == IconElement.Source.CUSTOM) {
			String name = icon.customIconFile != null && !icon.customIconFile.isBlank() ? icon.customIconFile : "(none)";
			return Component.literal(name);
		}
		String initial = waypoint != null ? initialForWaypoint(waypoint) : "W";
		return Component.literal("Initial: " + initial);
	}

	private static String initialForWaypoint(Waypoint waypoint) {
		String name = waypoint != null ? waypoint.getName() : null;
		if (name == null || name.isBlank()) return "W";
		String trimmed = name.trim();
		return trimmed.isEmpty() ? "W" : trimmed.substring(0, 1).toUpperCase(Locale.ROOT);
	}

	private IconElement.Source rowIconSource(Waypoint waypoint) {
		if (waypoint == null || waypoint.getType() == Waypoint.Type.FOLDER) {
			return null;
		}
		String effectivePresetId = effectiveSourcePresetId(waypoint);
		if (waypoint.getLabelType() == Waypoint.LabelType.STYLIST || waypoint.hasSourcePresetId() || waypoint.hasLabelComposition() || effectivePresetId != null) {
			IconElement icon = effectiveIconElement(waypoint);
			if (icon == null || !icon.visible) {
				return null;
			}
			return icon.source != null ? icon.source : IconElement.Source.FIRST_LETTER;
		}
		Waypoint.LabelType lt = waypoint.getLabelType();
		if (lt == Waypoint.LabelType.NONE) {
			lt = Waypoint.LabelType.INITIAL;
		}
		return switch (lt) {
			case ICON -> waypoint.getIconLabelMode() == Waypoint.IconLabelMode.BLOCK ? IconElement.Source.BLOCK : IconElement.Source.FIRST_LETTER;
			case INITIAL -> IconElement.Source.FIRST_LETTER;
			default -> null;
		};
	}

	private String rowBlockIconId(Waypoint waypoint) {
		if (waypoint == null) {
			return DEFAULT_BLOCK_ICON_ID;
		}
		IconElement icon = effectiveIconElement(waypoint);
		String iconId = icon != null ? icon.iconId : null;
		if (iconId == null || iconId.isBlank() || isDefaultIconId(iconId)) {
			String worldBlock = currentWorldBlockIconId(waypoint);
			if (worldBlock != null && !worldBlock.isBlank()) {
				return worldBlock;
			}
			String remembered = rememberedBlockIconId(waypoint);
			if (remembered != null && !remembered.isBlank()) {
				return remembered;
			}
			return DEFAULT_BLOCK_ICON_ID;
		}
		return iconId;
	}

	private String rowCustomIconFile(Waypoint waypoint) {
		IconElement icon = waypoint != null ? effectiveIconElement(waypoint) : null;
		return icon != null && icon.customIconFile != null ? icon.customIconFile : "";
	}

	private void openWaypointLabelCustomize() {
		if (this.minecraft == null) return;
		if (selected == null && !isBulkEditActive()) {
			Waypoint draftWaypoint = createDraftStylistWaypoint();
			this.minecraft.setScreen(SettingsScreen.waypointLabelStylist(this, draftWaypoint, () -> {
				copyDraftStylistWaypoint(draftWaypoint);
				updateActionButtons();
				rebuildList();
			}));
			return;
		}
		Waypoint waypoint = ensureWaypointCustomStyleSnapshot();
		if (waypoint == null) return;
		saveWaypointCustomStyleChange();
		this.minecraft.setScreen(SettingsScreen.waypointLabelStylist(this, waypoint, () -> {
			markDirty();
			updateActionButtons();
			rebuildList();
		}));
	}

	private Waypoint createDraftStylistWaypoint() {
		BlockPos pos = readPosFromFields();
		if (pos == null && this.minecraft != null && this.minecraft.player != null) {
			pos = wWaypointsClient.standingWaypointPos(this.minecraft.player);
		}
		if (pos == null) {
			pos = BlockPos.ZERO;
		}
		String name = nameField != null && nameField.getValue() != null && !nameField.getValue().isBlank()
			? nameField.getValue().trim()
			: "New Waypoint";
		Waypoint waypoint = new Waypoint("create-draft", pos, name, currentColorRgb, currentBlockIconId(), false, Waypoint.Type.NORMAL);
		waypoint.setColorHsv(currentHueDeg, currentSaturation, currentValue);
		waypoint.setDisplayMode(getCurrentEditDisplayMode());
		waypoint.setLabelType(Waypoint.LabelType.STYLIST);
		LabelPreset preset = currentSourcePreset();
		if (preset != null) {
			waypoint.setSourcePresetId(preset.id);
		}
		if (createDraftLabelDiffersFromPreset(preset)) {
			if (createDraftComposition != null) {
				waypoint.setLabelComposition(LabelCompositions.deepCopy(createDraftComposition));
			}
			if (createDraftGlobals != null) {
				waypoint.setLabelGlobals(LabelGlobals.copy(createDraftGlobals));
			}
		}
		return waypoint;
	}

	private void copyDraftStylistWaypoint(Waypoint waypoint) {
		if (waypoint == null) {
			return;
		}
		if (waypoint.getLabelComposition() != null) {
			createDraftComposition = LabelCompositions.deepCopy(waypoint.getLabelComposition());
		}
		if (waypoint.getLabelGlobals() != null) {
			createDraftGlobals = LabelGlobals.copy(waypoint.getLabelGlobals());
		}
		LabelPreset sourcePreset = waypoint.hasSourcePresetId() ? LabelPresetStore.findById(waypoint.getSourcePresetId()) : null;
		if (sourcePreset == null) {
			createDraftLabelTouched = createDraftComposition != null || createDraftGlobals != null;
		} else {
			createDraftLabelTouched = (createDraftComposition != null && !LabelCompositions.equals(createDraftComposition, sourcePreset.composition))
				|| (createDraftGlobals != null && !LabelGlobals.equals(createDraftGlobals, sourcePreset.globals));
		}
		ModConfig.TypeDefaults d = createDraftDefaults();
		if (d != null) {
			d.labelType = Waypoint.LabelType.STYLIST;
			d.displayMode = waypoint.getDisplayMode();
			IconElement icon = createDraftComposition != null ? createDraftComposition.icon : null;
			if (icon != null && icon.iconId != null && !icon.iconId.isBlank()) {
				d.iconId = icon.iconId;
			}
			d.defaultLabelPresetId = waypoint.getSourcePresetId();
		}
		createDraftTouched = true;
	}

	private void applyPresetToCurrentSelection(LabelPreset preset) {
		if (preset == null || preset.composition == null) return;
		List<Waypoint> targets = new ArrayList<>();
		List<Waypoint> bulkSelection = currentBulkEditSelection();
		if (!bulkSelection.isEmpty() && currentBulkEditCollection() != null) {
			if (isCurrentEditLocked()) {
				updateActionButtons();
				return;
			}
			targets.addAll(bulkSelection);
		} else if (selected != null) {
			if (isSelectedLockedIncludingContainers()) {
				updateActionButtons();
				return;
			}
			targets.add(selected);
		}
		if (selected == null && (bulkSelection == null || bulkSelection.isEmpty())) {
			ModConfig.TypeDefaults d = createDraftDefaults();
			if (d != null) {
				d.defaultLabelPresetId = preset.id;
				createDraftComposition = null;
				createDraftGlobals = null;
				createDraftLabelTouched = false;
				createDraftTouched = true;
			}
			updateActionButtons();
			return;
		}
		if (targets.isEmpty()) return;
		pushUndoState();
		for (Waypoint waypoint : targets) {
			if (waypoint == null) continue;
			if (waypoint.getType() == Waypoint.Type.FOLDER || waypoint.isDeathWaypoint() || waypoint.isAutoSupplyDrop() || waypoint.isAutoPickWaypoint() || wWaypointsClient.isAutoPickWaypoint(waypoint)) {
				waypoint.clearSourcePresetId();
				continue;
			}
			waypoint.setSourcePresetId(preset.id);
			waypoint.setLabelComposition(LabelCompositions.deepCopy(preset.composition));
			waypoint.clearLabelGlobals();
			waypoint.setLabelType(Waypoint.LabelType.STYLIST);
			waypoint.setDisplayMode(preset.blockRender ? Waypoint.DisplayMode.BOTH : Waypoint.DisplayMode.LABEL_ONLY);
		}
		markDirty();
		wWaypointsClient.saveWaypoints();
		updateActionButtons();
	}

	private Waypoint representativeStyleTarget() {
		List<Waypoint> bulkSelection = currentBulkEditSelection();
		if (!bulkSelection.isEmpty() && currentBulkEditCollection() != null) {
			return bulkSelection.get(0);
		}
		return selected;
	}

	private void setEditDisplayMode(Waypoint.DisplayMode mode) {
		Waypoint.DisplayMode next = normalizeDisplayMode(mode);
		List<Waypoint> bulkSelection = currentBulkEditSelection();
		if (!bulkSelection.isEmpty() && currentBulkEditCollection() != null) {
			if (isCurrentEditLocked()) {
				updateActionButtons();
				return;
			}
			pushUndoState();
			for (Waypoint waypoint : bulkSelection) {
				if (waypoint == null) {
					continue;
				}
				waypoint.setDisplayMode(next);
				if (next.includesLabel() && waypoint.getLabelType() == Waypoint.LabelType.NONE) {
					waypoint.setLabelType(Waypoint.LabelType.INITIAL);
				}
			}
			markDirty();
		} else if (selected != null) {
			if (isSelectedLockedIncludingContainers()) {
				updateActionButtons();
				return;
			}
			if (selected.getDisplayMode() != next) {
				pushUndoState();
			}
			selected.setDisplayMode(next);
			if (next.includesLabel() && selected.getLabelType() == Waypoint.LabelType.NONE) {
				selected.setLabelType(Waypoint.LabelType.INITIAL);
			}
			markDirty();
		} else {
			ModConfig.TypeDefaults d = createDraftDefaults();
			if (d != null) {
				d.displayMode = next;
				if (next.includesLabel() && (d.labelType == null || d.labelType == Waypoint.LabelType.NONE)) {
					d.labelType = Waypoint.LabelType.INITIAL;
				}
			}
		}
		updateActionButtons();
	}

	private static Waypoint.DisplayMode normalizeDisplayMode(Waypoint.DisplayMode mode) {
		Waypoint.DisplayMode dm = mode != null ? mode : Waypoint.DisplayMode.BOTH;
		if (!dm.includesLabel() && !dm.includesBlock()) {
			return Waypoint.DisplayMode.BOTH;
		}
		return dm;
	}

	private static Waypoint.LabelType normalizeLabelType(Waypoint.LabelType type) {
		return (type != null && type != Waypoint.LabelType.NONE) ? type : Waypoint.LabelType.INITIAL;
	}

	private static Waypoint.DisplayMode displayModeFromBooleans(boolean labelEnabled, boolean blockEnabled) {
		if (labelEnabled && blockEnabled) {
			return Waypoint.DisplayMode.BOTH;
		}
		if (labelEnabled) {
			return Waypoint.DisplayMode.LABEL_ONLY;
		}
		if (blockEnabled) {
			return Waypoint.DisplayMode.BLOCK_ONLY;
		}
		return Waypoint.DisplayMode.HIDDEN;
	}

	private Component blockToggleLabel() {
		return onOffLabel("Block", getCurrentEditDisplayMode().includesBlock());
	}

	private Component labelToggleLabel() {
		return onOffLabel("Label", getCurrentEditDisplayMode().includesLabel());
	}

	private void toggleBlockEnabled() {
		Waypoint.DisplayMode dm = getCurrentEditDisplayMode();
		boolean labelEnabled = dm.includesLabel();
		boolean blockEnabled = dm.includesBlock();
		if (blockEnabled) {
			// Turning Block OFF. If it was the last enabled mode, swap to Label-only.
			setEditDisplayMode(Waypoint.DisplayMode.LABEL_ONLY);
			return;
		}
		// Turning Block ON.
		setEditDisplayMode(labelEnabled ? Waypoint.DisplayMode.BOTH : Waypoint.DisplayMode.BLOCK_ONLY);
	}

	private void toggleLabelEnabled() {
		Waypoint.DisplayMode dm = getCurrentEditDisplayMode();
		boolean labelEnabled = dm.includesLabel();
		boolean blockEnabled = dm.includesBlock();
		if (labelEnabled) {
			// Turning Label OFF. If it was the last enabled mode, swap to Block-only.
			setEditDisplayMode(Waypoint.DisplayMode.BLOCK_ONLY);
			return;
		}
		// Turning Label ON.
		setEditDisplayMode(blockEnabled ? Waypoint.DisplayMode.BOTH : Waypoint.DisplayMode.LABEL_ONLY);
	}

	private boolean isBlockEnabled() {
		return getCurrentEditDisplayMode().includesBlock();
	}

	private boolean isLabelEnabled() {
		return getCurrentEditDisplayMode().includesLabel();
	}

	private boolean getCurrentEditRenderThroughWallsEffective() {
		boolean global = wWaypointsClient.getConfig().renderThroughWalls;
		Waypoint anchor = currentEditAnchor();
		if (anchor != null) {
			return anchor.hasRenderThroughWallsOverride()
				? Boolean.TRUE.equals(anchor.getRenderThroughWallsOverride())
				: global;
		}
		ModConfig.TypeDefaults d = createDraftDefaults();
		return d != null ? d.blockThroughWalls : global;
	}

	private boolean getCurrentEditShowDistanceEffective() {
		boolean global = wWaypointsClient.getConfig().showDistance;
		Waypoint anchor = currentEditAnchor();
		if (anchor != null) {
			return anchor.hasShowDistanceOverride()
				? Boolean.TRUE.equals(anchor.getShowDistanceOverride())
				: global;
		}
		ModConfig.TypeDefaults d = createDraftDefaults();
		return d != null ? d.showDistance : global;
	}

	private float globalLabelFadeStart() {
		ModConfig cfg = wWaypointsClient.getConfig();
		if (cfg == null || cfg.labelFadeStartBlocks == null || !Float.isFinite(cfg.labelFadeStartBlocks)) {
			return 0.0f;
		}
		return Math.max(0.0f, cfg.labelFadeStartBlocks);
	}

	private float globalLabelFadeEnd() {
		ModConfig cfg = wWaypointsClient.getConfig();
		if (cfg == null || cfg.labelFadeEndBlocks == null || !Float.isFinite(cfg.labelFadeEndBlocks)) {
			return 0.0f;
		}
		return Math.max(0.0f, cfg.labelFadeEndBlocks);
	}

	private float defaultLabelFadeStartForSelected() {
		Waypoint anchor = currentEditAnchor();
		if (anchor == null) {
			return globalLabelFadeStart();
		}
		if (anchor.isAutoSupplyDrop()) {
			return (float) WaypointFadeDefaults.HOPLITE_SUPPLY_LABEL_FADE_START_BLOCKS;
		}
		if (anchor.isDeathWaypoint()) {
			return (float) WaypointFadeDefaults.DEATH_LABEL_FADE_START_BLOCKS;
		}
		return globalLabelFadeStart();
	}

	private float defaultLabelFadeEndForSelected() {
		Waypoint anchor = currentEditAnchor();
		if (anchor == null) {
			return globalLabelFadeEnd();
		}
		if (anchor.isAutoSupplyDrop()) {
			return (float) WaypointFadeDefaults.HOPLITE_SUPPLY_LABEL_FADE_END_BLOCKS;
		}
		if (anchor.isDeathWaypoint()) {
			return (float) WaypointFadeDefaults.DEATH_LABEL_FADE_END_BLOCKS;
		}
		return globalLabelFadeEnd();
	}

	private Float getCurrentEditLabelFadeStartEffective() {
		Waypoint anchor = currentEditAnchor();
		if (anchor == null) {
			ModConfig.TypeDefaults d = createDraftDefaults();
			if (d != null && d.labelFadeStartBlocks != null && Float.isFinite(d.labelFadeStartBlocks)) {
				return Math.max(0.0f, d.labelFadeStartBlocks);
			}
			return globalLabelFadeStart();
		}
		if (anchor.getType() == Waypoint.Type.GROUP) {
			return 0.0f;
		}
		if (anchor.hasLabelFadeRangeOverride()) {
			return anchor.getLabelFadeStartBlocksOverride();
		}
		return defaultLabelFadeStartForSelected();
	}

	private Float getCurrentEditLabelFadeEndEffective() {
		Waypoint anchor = currentEditAnchor();
		if (anchor == null) {
			ModConfig.TypeDefaults d = createDraftDefaults();
			if (d != null && d.labelFadeEndBlocks != null && Float.isFinite(d.labelFadeEndBlocks)) {
				return Math.max(0.0f, d.labelFadeEndBlocks);
			}
			return globalLabelFadeEnd();
		}
		if (anchor.getType() == Waypoint.Type.GROUP) {
			return 0.0f;
		}
		if (anchor.hasLabelFadeRangeOverride()) {
			return anchor.getLabelFadeEndBlocksOverride();
		}
		return defaultLabelFadeEndForSelected();
	}

	private void setCurrentEditLabelFadeRange(Float startBlocks, Float endBlocks) {
		float start = startBlocks != null ? startBlocks : 0.0f;
		float end = endBlocks != null ? endBlocks : 0.0f;
		start = Math.max(0.0f, start);
		end = Math.max(0.0f, end);
		if (start < end) {
			float tmp = start;
			start = end;
			end = tmp;
		}

		float defStart = defaultLabelFadeStartForSelected();
		float defEnd = defaultLabelFadeEndForSelected();
		boolean matchesDefault = Math.abs(start - defStart) < 0.05f && Math.abs(end - defEnd) < 0.05f;
		List<Waypoint> bulkSelection = currentBulkEditSelection();
		EditCollection bulkCollection = currentBulkEditCollection();
		if (bulkCollection != null) {
			if (bulkCollection != EditCollection.WAYPOINTS || isCurrentEditLocked()) {
				return;
			}
			pushUndoStateForEditIfNeeded("label-fade");
			for (Waypoint waypoint : bulkSelection) {
				if (waypoint == null || waypoint.getType() == Waypoint.Type.GROUP || waypoint.getType() == Waypoint.Type.FOLDER) {
					continue;
				}
				if (matchesDefault) {
					waypoint.clearLabelFadeRangeOverride();
				} else {
					waypoint.setLabelFadeRangeOverride(start, end);
				}
			}
			wWaypointsClient.saveWaypoints();
			updateActionButtons();
			return;
		}

		if (selected == null) {
			ModConfig.TypeDefaults d = createDraftDefaults();
			if (d == null) {
				return;
			}
			if (matchesDefault) {
				d.labelFadeStartBlocks = null;
				d.labelFadeEndBlocks = null;
			} else {
				d.labelFadeStartBlocks = start;
				d.labelFadeEndBlocks = end;
			}
			updateActionButtons();
			return;
		}

		if (selected.getType() == Waypoint.Type.GROUP || selected.getType() == Waypoint.Type.FOLDER || isSelectedLockedIncludingContainers()) {
			return;
		}
		pushUndoStateForEditIfNeeded("label-fade");
		if (matchesDefault) {
			selected.clearLabelFadeRangeOverride();
		} else {
			selected.setLabelFadeRangeOverride(start, end);
		}
		wWaypointsClient.saveWaypoints();
		updateActionButtons();
	}

	private Component labelFadeRangeLabel() {
		Waypoint anchor = currentEditAnchor();
		if (anchor != null && anchor.getType() == Waypoint.Type.GROUP) {
			return Component.literal("Label Fade Range: N/A");
		}
		if (!isLabelEnabled()) {
			return Component.literal("Label Fade Range: Disabled");
		}
		float start = getCurrentEditLabelFadeStartEffective();
		float end = getCurrentEditLabelFadeEndEffective();
		if (anchor == null) {
			ModConfig.TypeDefaults d = createDraftDefaults();
			boolean overridden = d != null && d.labelFadeStartBlocks != null && d.labelFadeEndBlocks != null;
			if (!overridden) {
				float ds = defaultLabelFadeStartForSelected();
				float de = defaultLabelFadeEndForSelected();
				return Component.literal(String.format(Locale.ROOT, "Label Fade Range: Default (%.1f \u2192 %.1f)", ds, de));
			}
			return Component.literal(String.format(Locale.ROOT, "Label Fade Range: %.1f \u2192 %.1f", start, end));
		}
		boolean overridden = anchor.hasLabelFadeRangeOverride();
		if (!overridden) {
			float ds = defaultLabelFadeStartForSelected();
			float de = defaultLabelFadeEndForSelected();
			return Component.literal(String.format(Locale.ROOT, "Label Fade Range: Default (%.1f → %.1f)", ds, de));
		}
		return Component.literal(String.format(Locale.ROOT, "Label Fade Range: %.1f → %.1f", start, end));
	}

	private void setCurrentHsv(float hueDeg, float saturation, float value, boolean applyToSelected) {
		currentHueDeg = hueDeg;
		currentSaturation = Mth.clamp(saturation, 0.0f, 1.0f);
		currentValue = Mth.clamp(value, 0.0f, 1.0f);
		currentColorRgb = ColorUtil.hsvToRgb(currentHueDeg, currentSaturation, currentValue) & 0xFFFFFF;
		if (applyToSelected && currentEditAnchor() != null) {
			List<Waypoint> bulkSelection = currentBulkEditSelection();
			EditCollection bulkCollection = currentBulkEditCollection();
			if (bulkCollection != null) {
				if (isCurrentEditLocked()) {
					updateActionButtons();
					return;
				}
				pushUndoStateForEditIfNeeded("color");
				for (Waypoint waypoint : bulkSelection) {
					if (waypoint == null) {
						continue;
					}
					waypoint.setColorHsv(currentHueDeg, currentSaturation, currentValue);
					if (waypoint.getType() == Waypoint.Type.CLUMP) {
						wWaypointsClient.waypointManager.syncClumpMembersAppearance(waypoint.getId(), waypoint.getColor(), waypoint.getIconId());
					}
				}
				markDirty();
				rebuildList();
				updateActionButtons();
				return;
			}
			if (isSelectedLockedIncludingContainers()) {
				updateActionButtons();
				return;
			}
			pushUndoStateForEditIfNeeded("color");
			selected.setColorHsv(currentHueDeg, currentSaturation, currentValue);
			if (selected.getType() == Waypoint.Type.CLUMP) {
				wWaypointsClient.waypointManager.syncClumpMembersAppearance(selected.getId(), selected.getColor(), selected.getIconId());
			}
			markDirty();
			rebuildList();
			updateActionButtons();
			return;
		}
	}

	private Component iconLabel() {
		String iconId = getCurrentEditIconId();
		String iconName = WaypointIcons.displayName(iconId);
		return Component.literal("Icon: " + iconName);
	}

	private static boolean isHiddenInList(Waypoint waypoint) {
		// Legacy fallback: older saves may still use displayMode HIDDEN; treat as hidden and migrate on save.
		return wWaypointsClient.waypointManager.isHiddenIncludingGroup(
			waypoint,
			wWaypointsClient.getWaypointMenuNavigationForCurrentContext()
		);
	}

	private static int brightenColor(int argb, float amount) {
		amount = Mth.clamp(amount, 0.0f, 1.0f);
		int r = (argb >> 16) & 0xFF;
		int g = (argb >> 8) & 0xFF;
		int b = argb & 0xFF;
		r = Math.min(255, Math.round(r + (255 - r) * amount));
		g = Math.min(255, Math.round(g + (255 - g) * amount));
		b = Math.min(255, Math.round(b + (255 - b) * amount));
		return (argb & 0xFF000000) | (r << 16) | (g << 8) | b;
	}

	private boolean isSelectedLockedIncludingContainers() {
		return isWaypointLockedIncludingContainers(selected);
	}

	private Component lockedEditTooltip() {
		if (selected != null && false && false) {
			return null;
		}
		Waypoint owner = selected != null ? wWaypointsClient.waypointManager.lockedContainerFor(selected) : null;
		if (owner == null) {
			return Component.literal("Unlock waypoint to edit.");
		}
		String type = switch (owner.getType()) {
			case FOLDER -> "Folder";
			case GROUP -> "Group";
			default -> "Waypoint";
		};
		return Component.literal(type + " is locked.");
	}

	private void toggleIcon() {
		if (getCurrentEditLabelType() != Waypoint.LabelType.ICON) {
			return;
		}
		if (this.minecraft == null) {
			return;
		}
		Waypoint anchor = currentEditAnchor();
		this.minecraft.setScreen(new IconPickerScreen(this, this::setEditIconId, anchor == null, getCurrentEditIconId(), anchor != null ? anchor.getId() : null));
	}

	private void setEditIconId(String iconId) {
		if (iconId == null || iconId.isBlank()) {
			return;
		}
		List<Waypoint> bulkSelection = currentBulkEditSelection();
		if (!bulkSelection.isEmpty() && currentBulkEditCollection() != null) {
			if (isCurrentEditLocked()) {
				return;
			}
			pushUndoStateForEditIfNeeded("icon");
			for (Waypoint waypoint : bulkSelection) {
				if (waypoint == null) {
					continue;
				}
				waypoint.setIconId(iconId);
				if (waypoint.getType() == Waypoint.Type.CLUMP) {
					wWaypointsClient.waypointManager.syncClumpMembersAppearance(waypoint.getId(), waypoint.getColor(), waypoint.getIconId());
				}
			}
			markDirty();
		} else if (selected != null) {
			if (isSelectedLockedIncludingContainers()) {
				return;
			}
			pushUndoStateForEditIfNeeded("icon");
			selected.setIconId(iconId);
			if (selected.getType() == Waypoint.Type.CLUMP) {
				wWaypointsClient.waypointManager.syncClumpMembersAppearance(selected.getId(), selected.getColor(), selected.getIconId());
			}
			markDirty();
		} else {
			ModConfig.TypeDefaults d = createDraftDefaults();
			if (d != null) {
				d.iconId = iconId;
			}
		}
		updateActionButtons();
	}

	private boolean hasValidCoordinates() {
		try {
			String xRaw = coordValueOrHint(xField, createHintX);
			String yRaw = coordValueOrHint(yField, createHintY);
			String zRaw = coordValueOrHint(zField, createHintZ);
			if (xRaw.isBlank() || yRaw.isBlank() || zRaw.isBlank()) {
				return false;
			}
			Integer.parseInt(xRaw);
			Integer.parseInt(yRaw);
			Integer.parseInt(zRaw);
			return true;
		} catch (NumberFormatException e) {
			return false;
		}
	}

	private String coordValueOrHint(EditBox field, String hint) {
		if (field == null) {
			return "";
		}
		String v = field.getValue();
		if (v != null && !v.isBlank()) {
			return v.trim();
		}
		if (selected == null && createHintsActive && hint != null && !hint.isBlank()) {
			return hint;
		}
		return "";
	}

	private BlockPos readPosFromFields() {
		if (!hasValidCoordinates()) {
			return null;
		}
		try {
			int x = Integer.parseInt(coordValueOrHint(xField, createHintX));
			int y = Integer.parseInt(coordValueOrHint(yField, createHintY));
			int z = Integer.parseInt(coordValueOrHint(zField, createHintZ));
			return new BlockPos(x, y, z);
		} catch (NumberFormatException e) {
			return null;
		}
	}

	private void applyCustomizeLayoutForSelectedType(Waypoint.Type selectedType) {
		hsvSquareX = baseHsvSquareX;
		hsvHueX = baseHsvHueX;
		customizeSettingsX = baseCustomizeSettingsX;
		customizeSettingsW = baseCustomizeSettingsW;
		detailsScrollLeft = baseDetailsScrollLeft;
		detailsScrollWidth = baseDetailsScrollWidth;
	}

	private boolean groupEditorActive() {
		EditCollection bulkCollection = currentBulkEditCollection();
		if (bulkCollection != null) {
			return bulkCollection == EditCollection.GROUPS;
		}
		return selected != null && selected.getType() == Waypoint.Type.GROUP;
	}

	private boolean folderEditorActive() {
		EditCollection bulkCollection = currentBulkEditCollection();
		if (bulkCollection != null) {
			return bulkCollection == EditCollection.FOLDERS;
		}
		return selected != null && selected.getType() == Waypoint.Type.FOLDER;
	}

	private boolean wideCollectionEditorActive() {
		return groupEditorActive() || folderEditorActive() || mixedSelectionWideLabelEditorActive() || commonBulkFieldsEditorActive();
	}

	private int folderNamePanelBottom() {
		if (nameField == null || !nameField.visible) {
			return detailsTop;
		}
		int bottom = nameField.getY() + nameField.getHeight() + 12;
		if ((folderEditorActive() || commonBulkFieldsEditorActive()) && colorEyedropperButton != null && colorEyedropperButton.visible) {
			bottom = Math.max(bottom, hsvSquareY + colorSwatchSize() + 12);
		}
		return bottom;
	}

	private int advancedPanelTop() {
		if (folderEditorActive() || commonBulkFieldsEditorActive()) {
			return folderNamePanelBottom() + 10;
		}
		return propertiesPanelTop;
	}

	private void layoutTopEditFields(boolean showCoords, boolean groupSelected) {
		if (nameField == null) {
			return;
		}
		int nameX = baseNameFieldX > 0 ? baseNameFieldX : nameField.getX();
		int rightPad = Math.max(0, nameX - detailsLeft);
		if (!showCoords || groupSelected || xField == null) {
			nameField.setX(nameX);
			nameField.setWidth(Math.max(40, detailsWidth - rightPad * 2));
			return;
		}
		nameField.setX(nameX);
		nameField.setWidth(Math.max(40, baseNameFieldW > 0 ? baseNameFieldW : nameField.getWidth()));
	}

	private void syncBulkNameField() {
		if (nameField == null || suppressFieldUpdates) {
			return;
		}
		List<Waypoint> bulkSelection = currentBulkEditSelection();
		if (bulkSelection.isEmpty() || currentBulkEditCollection() == null) {
			return;
		}
		String common = null;
		boolean mixed = false;
		for (Waypoint waypoint : bulkSelection) {
			if (waypoint == null) {
				continue;
			}
			String name = waypoint.getName() != null ? waypoint.getName() : "";
			if (common == null) {
				common = name;
			} else if (!common.equals(name)) {
				mixed = true;
				break;
			}
		}
		String value = mixed ? "" : (common != null ? common : "");
		if (!java.util.Objects.equals(nameField.getValue(), value)) {
			suppressFieldUpdates = true;
			nameField.setValue(value);
			suppressFieldUpdates = false;
		}
		nameField.setSuggestion("");
	}

	private boolean bulkNameFieldHasMixedNames() {
		List<Waypoint> bulkSelection = currentBulkEditSelection();
		if (bulkSelection.isEmpty() || currentBulkEditCollection() == null) {
			return false;
		}
		String common = null;
		for (Waypoint waypoint : bulkSelection) {
			if (waypoint == null) {
				continue;
			}
			String name = waypoint.getName() != null ? waypoint.getName() : "";
			if (common == null) {
				common = name;
			} else if (!common.equals(name)) {
				return true;
			}
		}
		return false;
	}

	private void updateActionButtons() {
		boolean hasSelection = selected != null;
		EditCollection bulkCollection = currentBulkEditCollection();
		boolean bulkEditing = bulkCollection != null;
		BulkEditProfile bulkProfile = currentBulkEditProfile();
		boolean selectionLocked = bulkEditing
			? currentBulkEditSelection().stream().anyMatch(this::isWaypointLockedIncludingContainers)
			: (hasSelection && isSelectedLockedIncludingContainers());
		boolean multiEditing = multiSelectedIds.size() > 1;
		Waypoint.Type selectedType = hasSelection ? selected.getType() : null;
		applyCustomizeLayoutForSelectedType(selectedType);
		Waypoint.LabelType labelType = getCurrentEditLabelType();
		Waypoint.DisplayMode displayMode = getCurrentEditDisplayMode();
		boolean labelEnabled = displayMode.includesLabel();
		boolean blockEnabled = displayMode.includesBlock();
		boolean groupSelected = bulkEditing ? bulkCollection == EditCollection.GROUPS : selectedType == Waypoint.Type.GROUP;
		boolean folderSelected = bulkEditing ? bulkCollection == EditCollection.FOLDERS : selectedType == Waypoint.Type.FOLDER;
		boolean supportsLabels = bulkEditing ? bulkProfile != null && bulkProfile.supportsLabels() : !folderSelected;
		boolean supportsBlocks = bulkEditing ? bulkProfile != null && bulkProfile.supportsBlocks() : (!groupSelected && !folderSelected);
		boolean showBlockSection = supportsBlocks;
		ModConfig cfg = wWaypointsClient.getConfig();
		ModConfig.PerWaypointEditorCustomization qc = cfg != null ? cfg.perWaypointEditor : null;
		boolean showQuickLabelFadeRange = qc == null || qc.quickLabelFadeRange == null || qc.quickLabelFadeRange;
		boolean showQuickRenderThroughWalls = true;
		boolean showQuickOutlineThickness = qc == null || qc.quickOutlineThickness;
		boolean anyEnabled = labelEnabled || blockEnabled;
		boolean validCoords = hasValidCoordinates();
		boolean showCoords = !bulkEditing && (selectedType == null || selectedType == Waypoint.Type.NORMAL || selectedType == Waypoint.Type.CLUMP);
		boolean coordsEditable = !bulkEditing && (selectedType == null || selectedType == Waypoint.Type.NORMAL);
		xField.visible = showCoords;
		yField.visible = showCoords;
		zField.visible = showCoords;
		xField.active = showCoords && coordsEditable && !selectionLocked;
		yField.active = showCoords && coordsEditable && !selectionLocked;
		zField.active = showCoords && coordsEditable && !selectionLocked;
		if (copyCoordsButton != null) {
			boolean showCopy = (!hasSelection && !bulkEditing && validCoords)
				|| (hasSelection && !multiEditing && (selectedType == Waypoint.Type.NORMAL || selectedType == Waypoint.Type.CLUMP));
			copyCoordsButton.visible = showCopy;
			copyCoordsButton.active = showCopy;
		}
		nameField.visible = !multiEditing || bulkEditing;
		nameField.active = nameField.visible && !selectionLocked;
		if (bulkEditing && !nameField.isFocused()) {
			syncBulkNameField();
		} else if (!bulkEditing && nameField != null && !nameField.isFocused()) {
			nameField.setSuggestion("");
		}
		layoutTopEditFields(showCoords, groupSelected || folderSelected);
		if (waypointVisibleToggle != null) {
			waypointVisibleToggle.visible = hasSelection || bulkEditing;
			waypointVisibleToggle.active = waypointVisibleToggle.visible && !selectionLocked;
		}

		int btnH = createButton != null ? createButton.getHeight() : 20;
		int actionGap = 8;
		if (hasSelection || bulkEditing) {
			createButton.setMessage(Component.literal("New Waypoint"));
			createButton.active = false;
			createButton.visible = false;
			deleteButton.visible = true;
			deleteButton.active = bulkEditing || !selectionLocked;
			deleteButton.setX(windowLeft + windowWidth - 16 - 166);
			deleteButton.setY(windowTop + windowHeight - 30);
			deleteButton.setWidth(80);
			deleteButton.setHeight(btnH);
		} else {
			createButton.setMessage(Component.literal("Create Waypoint"));
			createButton.active = validCoords && anyEnabled;
			createButton.visible = true;
			deleteButton.visible = false;
			deleteButton.active = false;
			createButton.setX(detailsLeft);
			createButton.setWidth(detailsWidth);
		}
		if (closeButton != null) {
			closeButton.setMessage(Component.literal(hasSelection || bulkEditing ? "Done" : "Cancel"));
		}

		if (multiEditing && !bulkEditing) {
			createButton.visible = false;
			createButton.active = false;
			deleteButton.visible = false;
			deleteButton.active = false;

			if (blockHeaderWidget != null) {
				blockHeaderWidget.visible = false;
				blockHeaderWidget.active = false;
			}
			if (blockToggleRow != null) {
				blockToggleRow.visible = false;
				blockToggleRow.active = false;
			}
			if (throughWallsRow != null) {
				throughWallsRow.visible = false;
				throughWallsRow.active = false;
			}
			if (outlineThicknessSlider != null) {
				outlineThicknessSlider.visible = false;
				outlineThicknessSlider.active = false;
			}
			if (settingsGroupSpacer != null) {
				settingsGroupSpacer.visible = false;
				settingsGroupSpacer.active = false;
			}
			if (labelHeaderWidget != null) {
				labelHeaderWidget.visible = false;
				labelHeaderWidget.active = false;
			}
			if (labelToggleRow != null) {
				labelToggleRow.visible = false;
				labelToggleRow.active = false;
			}
			if (colorCaptionWidget != null) {
				colorCaptionWidget.visible = false;
				colorCaptionWidget.active = false;
			}
			if (labelPresetDropdown != null) {
				labelPresetDropdown.visible = false;
				labelPresetDropdown.active = false;
			}
			if (presetCaptionWidget != null) {
				presetCaptionWidget.visible = false;
				presetCaptionWidget.active = false;
			}
			if (managePresetsButton != null) {
				managePresetsButton.visible = false;
				managePresetsButton.active = false;
			}
			if (labelIconTypeDropdown != null) {
				labelIconTypeDropdown.visible = false;
				labelIconTypeDropdown.active = false;
			}
			if (iconTypeCaptionWidget != null) {
				iconTypeCaptionWidget.visible = false;
				iconTypeCaptionWidget.active = false;
			}
			if (blockIconDropdown != null) {
				blockIconDropdown.visible = false;
				blockIconDropdown.active = false;
			}
			if (customIconDropdown != null) {
				customIconDropdown.visible = false;
				customIconDropdown.active = false;
			}
			if (initialIconPreviewAnchor != null) {
				initialIconPreviewAnchor.visible = false;
				initialIconPreviewAnchor.active = false;
			}
			if (blockIconCaptionWidget != null) {
				blockIconCaptionWidget.visible = false;
				blockIconCaptionWidget.active = false;
			}
			if (labelIconValueButton != null) {
				labelIconValueButton.visible = false;
				labelIconValueButton.active = false;
			}
			if (labelCustomizeButton != null) {
				labelCustomizeButton.visible = false;
				labelCustomizeButton.active = false;
			}
			if (labelTypeDropdown != null) {
				labelTypeDropdown.visible = false;
				labelTypeDropdown.active = false;
			}
			if (iconButton != null) {
				iconButton.visible = false;
				iconButton.active = false;
			}
			if (labelFadeRangeSlider != null) {
				labelFadeRangeSlider.visible = false;
				labelFadeRangeSlider.active = false;
			}
			if (showDistanceRow != null) {
				showDistanceRow.visible = false;
				showDistanceRow.active = false;
			}
			if (iconScaleSlider != null) {
				iconScaleSlider.visible = false;
				iconScaleSlider.active = false;
			}
			if (openClumpToggleButton != null) {
				openClumpToggleButton.visible = false;
				openClumpToggleButton.active = false;
			}
			if (deleteOnArrivalToggleButton != null) {
				deleteOnArrivalToggleButton.visible = false;
				deleteOnArrivalToggleButton.active = false;
			}
			if (propertiesHeaderWidget != null) {
				propertiesHeaderWidget.visible = false;
				propertiesHeaderWidget.active = false;
			}
			if (groupCollapseDistanceSlider != null) {
				groupCollapseDistanceSlider.visible = false;
				groupCollapseDistanceSlider.active = false;
			}
			if (lockedToggleRow != null) {
				lockedToggleRow.visible = false;
				lockedToggleRow.active = false;
			}

			snapshotDetailsDesiredVisibility();
			layoutDetailsScrollWidgets();
			return;
		}

		if (bulkEditing) {
			createButton.visible = false;
			createButton.active = false;
			deleteButton.visible = true;
			deleteButton.active = true;
		} else {
			createButton.visible = !hasSelection;
		}

		if (blockHeaderWidget != null) {
			blockHeaderWidget.active = showBlockSection;
			blockHeaderWidget.visible = showBlockSection;
		}
		if (blockToggleRow != null) {
			blockToggleRow.active = showBlockSection;
			blockToggleRow.visible = showBlockSection;
		}
		if (settingsGroupSpacer != null) {
			settingsGroupSpacer.active = showBlockSection;
			settingsGroupSpacer.visible = showBlockSection;
		}
		if (propertiesHeaderWidget != null) {
			propertiesHeaderWidget.visible = true;
			propertiesHeaderWidget.active = false;
		}
		if (labelHeaderWidget != null) {
			labelHeaderWidget.active = supportsLabels;
			labelHeaderWidget.visible = supportsLabels;
		}
		if (labelToggleRow != null) {
			labelToggleRow.active = supportsLabels;
			labelToggleRow.visible = supportsLabels;
		}
		if (!supportsLabels) {
			if (labelHeaderWidget != null) {
				labelHeaderWidget.visible = false;
				labelHeaderWidget.active = false;
			}
			if (labelToggleRow != null) {
				labelToggleRow.visible = false;
				labelToggleRow.active = false;
			}
		}
		Waypoint displayedStyleTarget = singleDisplayedStyleTarget();
		Waypoint customizeTarget = singleEditableStyleTarget();
		if (labelPresetDropdown != null) {
			boolean folderStyleTarget = displayedStyleTarget != null && displayedStyleTarget.getType() == Waypoint.Type.FOLDER;
			boolean lockedSpecialPreset = representativeUsesLockedSpecialPreset();
			String bulkPresetStatus = currentBulkWaypointStyleStatus();
			labelPresetDropdown.setValues(visibleLabelPresetChoices());
			labelPresetDropdown.setHeaderLabelOverride("Multiple presets".equals(bulkPresetStatus) ? "Multiple presets" : null);
			labelPresetDropdown.setValue(currentSourcePreset());
			labelPresetDropdown.visible = supportsLabels && !folderStyleTarget;
			labelPresetDropdown.active = labelEnabled && !selectionLocked && !lockedSpecialPreset && !folderStyleTarget;
		}
		if (presetCaptionWidget != null) {
			presetCaptionWidget.visible = labelPresetDropdown != null && labelPresetDropdown.visible;
			presetCaptionWidget.active = false;
		}
		if (managePresetsButton != null) {
			managePresetsButton.visible = labelPresetDropdown != null && labelPresetDropdown.visible;
			managePresetsButton.active = managePresetsButton.visible;
		}
		boolean createMode = !hasSelection && !bulkEditing;
		boolean showCustomizeControls = displayedStyleTarget != null || createMode;
		boolean canCustomize = customizeTarget != null || createMode;
		boolean hasIconLayer = showCustomizeControls && hasVisibleCurrentStyleIconLayer(displayedStyleTarget);
		boolean labelControlsEnabled = labelEnabled && !selectionLocked;
		boolean multipleIconTypes = bulkHasMultipleIconTypes();
		if (labelIconTypeDropdown != null) {
			labelIconTypeDropdown.setHeaderLabelOverride(multipleIconTypes ? "Multiple" : null);
			labelIconTypeDropdown.setValue(currentQuickIconSource());
			labelIconTypeDropdown.visible = hasIconLayer && !folderSelected;
			labelIconTypeDropdown.active = labelIconTypeDropdown.visible && canCustomize && labelControlsEnabled;
		}
		if (iconTypeCaptionWidget != null) {
			iconTypeCaptionWidget.visible = labelIconTypeDropdown != null && labelIconTypeDropdown.visible;
			iconTypeCaptionWidget.active = false;
		}
		if (colorEyedropperButton != null) {
			colorEyedropperButton.visible = hasSelection || bulkEditing || !bulkEditing;
			colorEyedropperButton.active = colorEyedropperButton.visible && !selectionLocked;
			if (selectionLocked) {
				colorPickerExpanded = false;
				colorPickerClosing = false;
				closeColorPresetEditor();
			}
		}
		if (colorCaptionWidget != null) {
			colorCaptionWidget.visible = !commonBulkFieldsEditorActive() && !groupSelected && !folderSelected && colorEyedropperButton != null && colorEyedropperButton.visible;
			colorCaptionWidget.active = false;
		}
		IconElement.Source source = currentQuickIconSource();
		if (blockIconDropdown != null) {
			blockIconDropdown.setValues(pinnedBlockIconValues());
			blockIconDropdown.setValue(currentBlockIconDropdownValue());
			blockIconDropdown.visible = hasIconLayer && !multipleIconTypes && source == IconElement.Source.BLOCK && !folderSelected;
			blockIconDropdown.active = blockIconDropdown.visible && canCustomize && labelControlsEnabled;
		}
		if (customIconDropdown != null) {
			customIconDropdown.setValues(pinnedCustomIconValues());
			customIconDropdown.setValue(currentCustomIconDropdownValue());
			customIconDropdown.visible = hasIconLayer && !multipleIconTypes && source == IconElement.Source.CUSTOM && !folderSelected;
			customIconDropdown.active = customIconDropdown.visible && canCustomize && labelControlsEnabled;
		}
		if (initialIconPreviewAnchor != null) {
			initialIconPreviewAnchor.visible = hasIconLayer && (multipleIconTypes || source == IconElement.Source.FIRST_LETTER) && !folderSelected;
			initialIconPreviewAnchor.active = false;
		}
		if (blockIconCaptionWidget != null) {
			blockIconCaptionWidget.visible = (blockIconDropdown != null && blockIconDropdown.visible) || (customIconDropdown != null && customIconDropdown.visible);
			if (initialIconPreviewAnchor != null && initialIconPreviewAnchor.visible) {
				blockIconCaptionWidget.visible = true;
			}
			boolean genericBulkPreview = bulkEditing && initialIconPreviewAnchor != null && initialIconPreviewAnchor.visible;
			String caption = (multipleIconTypes || genericBulkPreview) ? "Preview" : switch (source) {
				case CUSTOM -> "Image";
				case FIRST_LETTER -> "Initial Preview";
				default -> "Block";
			};
			blockIconCaptionWidget.setText(caption);
			blockIconCaptionWidget.active = false;
		}
		if (labelIconValueButton != null) {
			labelIconValueButton.visible = hasIconLayer && !multipleIconTypes && source != IconElement.Source.FIRST_LETTER && !folderSelected;
			labelIconValueButton.active = labelIconValueButton.visible && canCustomize && labelControlsEnabled;
			labelIconValueButton.setMessage(Component.literal("Browse"));
		}
		if (labelCustomizeButton != null) {
			labelCustomizeButton.visible = showCustomizeControls && !folderSelected;
			labelCustomizeButton.active = canCustomize && labelControlsEnabled;
			labelCustomizeButton.setMessage(Component.empty());
		}
		if (labelTypeDropdown != null) {
			labelTypeDropdown.setValue(normalizeLabelType(labelType));
			labelTypeDropdown.visible = false;
			labelTypeDropdown.active = false;
		}

		boolean clumpSelected = bulkEditing ? bulkSelectionAllType(Waypoint.Type.CLUMP) : selected != null && selected.getType() == Waypoint.Type.CLUMP;
		openClumpToggleButton.visible = clumpSelected;
		openClumpToggleButton.active = clumpSelected && !selectionLocked;

		boolean deleteOnArrivalSelected = bulkEditing
			? bulkSelectionAllType(Waypoint.Type.NORMAL) && currentBulkEditSelection().stream().allMatch(this::supportsDeleteOnArrival)
			: selectedSupportsDeleteOnArrival();
		deleteOnArrivalSelected = false;
		deleteOnArrivalToggleButton.visible = deleteOnArrivalSelected;
		deleteOnArrivalToggleButton.active = deleteOnArrivalSelected && (selected != null || bulkEditing) && !selectionLocked;
		deleteOnArrivalToggleButton.setMessage(deleteOnArrivalLabel());
		boolean showCollapseDistance = groupSelected;
		groupCollapseDistanceSlider.visible = showCollapseDistance;
		groupCollapseDistanceSlider.active = showCollapseDistance && !selectionLocked;
		if (showCollapseDistance) {
			groupCollapseDistanceSlider.refresh();
		}

		boolean showProperties = deleteOnArrivalSelected;
		if (propertiesHeaderWidget != null) {
			propertiesHeaderWidget.visible = showProperties;
			propertiesHeaderWidget.active = false;
		}
		if (lockedToggleRow != null) {
			lockedToggleRow.visible = hasSelection || bulkEditing;
			lockedToggleRow.active = lockedToggleRow.visible;
		}

		boolean stylistDriven = labelType == Waypoint.LabelType.STYLIST;
		boolean showIconMode = false;
		iconButton.visible = false;
		iconButton.active = false;
		iconButton.setMessage(iconLabel());

		boolean showBlockSettings = supportsBlocks && showQuickRenderThroughWalls;
		if (throughWallsRow != null) {
			throughWallsRow.visible = showBlockSettings;
			throughWallsRow.active = showBlockSettings && blockEnabled;
		}

		boolean showBlockThickness = false && supportsBlocks && showQuickOutlineThickness;
		outlineThicknessSlider.visible = showBlockThickness;
		outlineThicknessSlider.active = showBlockThickness && blockEnabled;
		outlineThicknessSlider.refresh();

		boolean showIconScale = false;
		iconScaleSlider.visible = showIconScale;
		iconScaleSlider.active = showIconScale && labelEnabled;
		iconScaleSlider.refresh();

		if (showDistanceRow != null) {
			showDistanceRow.visible = false;
			showDistanceRow.active = false;
		}

		if (labelFadeRangeSlider != null) {
			boolean showFade = showQuickLabelFadeRange && supportsLabels && !folderSelected && !stylistDriven;
			labelFadeRangeSlider.visible = showFade;
			labelFadeRangeSlider.active = showFade && labelEnabled && !selectionLocked;
		}

		if (selectionLocked) {
			for (AbstractWidget widget : detailsScrollWidgets) {
				if (widget == null || !widget.visible) {
					continue;
				}
				if (widget == createButton || widget == deleteButton) {
					continue;
				}
				if (widget == lockedToggleRow) {
					continue;
				}
				widget.active = false;
			}
		}
		if (clearUnlockedButton != null && false) {
			boolean syncBusy = false;
			clearUnlockedButton.setMessage(Component.literal(syncBusy ? "Syncing..." : "Sync"));
			clearUnlockedButton.active = true;
		}
		layoutPropertiesWidgets();
		snapshotDetailsDesiredVisibility();
		layoutDetailsScrollWidgets();
		updateBackButtonState();
	}


	private void onCoordsChanged() {
		if (suppressFieldUpdates) {
			return;
		}
		if (selected == null) {
			boolean anyCoords = (xField != null && !xField.getValue().isBlank())
				|| (yField != null && !yField.getValue().isBlank())
				|| (zField != null && !zField.getValue().isBlank());
			if (anyCoords) {
				createDraftTouched = true;
			}
			updateActionButtons();
			return;
		}
		if (selected == null || selected.getType() != Waypoint.Type.NORMAL) {
			updateActionButtons();
			return;
		}
		if (isSelectedLockedIncludingContainers()) {
			suppressFieldUpdates = true;
			if (xField != null) xField.setValue(Integer.toString(selected.getX()));
			if (yField != null) yField.setValue(Integer.toString(selected.getY()));
			if (zField != null) zField.setValue(Integer.toString(selected.getZ()));
			suppressFieldUpdates = false;
			updateActionButtons();
			return;
		}

		BlockPos newPos = readPosFromFields();
		if (newPos == null) {
			updateActionButtons();
			return;
		}

		Waypoint occupied = wWaypointsClient.waypointManager.getWaypointAt(newPos);
		if (occupied != null && !occupied.getId().equals(selected.getId())) {
			updateActionButtons();
			return;
		}

		if (!newPos.equals(selected.getPosition())) {
			pushUndoStateForEditIfNeeded("coords");
			selected.setPosition(newPos);
		}
		markDirty();
		updateActionButtons();
	}

	private void markDirty() {
		dirty = true;
		lastDirtyAtMs = System.currentTimeMillis();
	}

	private void maybeAutoSave() {
		if (!dirty || currentEditAnchor() == null) {
			return;
		}
		if (System.currentTimeMillis() - lastDirtyAtMs < 250) {
			return;
		}
		wWaypointsClient.saveWaypoints();
		dirty = false;
		updateActionButtons();
	}

	private Component openClumpLabel() {
		if (isBulkEditActive()) {
			if (!bulkSelectionAllType(Waypoint.Type.CLUMP)) {
				return onOffLabel("Clump Edits", false);
			}
			if (isCurrentEditLocked()) {
				return onOffLabel("Clump Edits", false);
			}
			boolean open = currentBulkEditSelection().stream().allMatch(waypoint -> wWaypointsClient.waypointManager.isClumpOpen(waypoint.getId()));
			return onOffLabel("Clump Edits", open);
		}
		if (selected == null || selected.getType() != Waypoint.Type.CLUMP) {
			return onOffLabel("Clump Edits", false);
		}
		if (isSelectedLockedIncludingContainers()) {
			return onOffLabel("Clump Edits", false);
		}
		boolean open = wWaypointsClient.waypointManager.isClumpOpen(selected.getId());
		return onOffLabel("Clump Edits", open);
	}

	private boolean isCurrentClumpOpen() {
		if (isBulkEditActive()) {
			return bulkSelectionAllType(Waypoint.Type.CLUMP)
				&& currentBulkEditSelection().stream().allMatch(waypoint -> waypoint != null && wWaypointsClient.waypointManager.isClumpOpen(waypoint.getId()));
		}
		return selected != null
			&& selected.getType() == Waypoint.Type.CLUMP
			&& wWaypointsClient.waypointManager.isClumpOpen(selected.getId());
	}

	private void toggleOpenClump() {
		if (isBulkEditActive()) {
			if (!bulkSelectionAllType(Waypoint.Type.CLUMP)) {
				return;
			}
			if (isCurrentEditLocked()) {
				updateActionButtons();
				return;
			}
			boolean open = currentBulkEditSelection().stream().allMatch(waypoint -> wWaypointsClient.waypointManager.isClumpOpen(waypoint.getId()));
			pushUndoState();
			for (Waypoint waypoint : currentBulkEditSelection()) {
				if (waypoint != null) {
					wWaypointsClient.waypointManager.setClumpOpen(waypoint.getId(), !open);
				}
			}
			wWaypointsClient.saveWaypoints();
			openClumpToggleButton.setMessage(openClumpLabel());
			updateActionButtons();
			return;
		}
		if (selected == null || selected.getType() != Waypoint.Type.CLUMP) {
			return;
		}
		if (isSelectedLockedIncludingContainers()) {
			updateActionButtons();
			return;
		}
		boolean open = wWaypointsClient.waypointManager.isClumpOpen(selected.getId());
		pushUndoState();
		wWaypointsClient.waypointManager.setClumpOpen(selected.getId(), !open);
		wWaypointsClient.saveWaypoints();
		openClumpToggleButton.setMessage(openClumpLabel());
		updateActionButtons();
	}

	private boolean selectedSupportsDeleteOnArrival() {
		return supportsDeleteOnArrival(selected);
	}

	private boolean effectiveDeleteOnArrivalForWaypoint(Waypoint waypoint) {
		if (!supportsDeleteOnArrival(waypoint) || waypoint == null) {
			return true;
		}
		if (waypoint.isDeathWaypoint()) {
			return waypoint.isDeleteOnArrival();
		}
		if (waypoint.hasDeleteOnArrivalOverride()) {
			return waypoint.isDeleteOnArrival();
		}
		ModConfig cfg = wWaypointsClient.getConfig();
		if (cfg == null) {
			return true;
		}
		if (waypoint.isAutoSupplyDrop()) {
			return cfg.hopliteSupplyDropDeleteOnArrivalDefault == null || cfg.hopliteSupplyDropDeleteOnArrivalDefault;
		}
		return cfg.hopliteAutoPickDeleteOnArrivalDefault == null || cfg.hopliteAutoPickDeleteOnArrivalDefault;
	}

	private boolean effectiveDeleteOnArrivalForSelected() {
		if (isBulkEditActive()) {
			List<Waypoint> selection = currentBulkEditSelection();
			if (selection.isEmpty() || !selection.stream().allMatch(this::supportsDeleteOnArrival)) {
				return true;
			}
			return selection.stream().allMatch(this::effectiveDeleteOnArrivalForWaypoint);
		}
		return effectiveDeleteOnArrivalForWaypoint(selected);
	}

	private Component deleteOnArrivalLabel() {
		return onOffLabel("Delete on arrival", effectiveDeleteOnArrivalForSelected());
	}

	private void toggleDeleteOnArrival() {
		if (isBulkEditActive()) {
			List<Waypoint> selection = currentBulkEditSelection();
			if (selection.isEmpty() || !selection.stream().allMatch(this::supportsDeleteOnArrival)) {
				return;
			}
			if (isCurrentEditLocked()) {
				return;
			}
			boolean next = !effectiveDeleteOnArrivalForSelected();
			pushUndoState();
			for (Waypoint waypoint : selection) {
				if (waypoint == null) {
					continue;
				}
				waypoint.setDeleteOnArrivalOverride(next);
				if (!waypoint.isAutoPickWaypoint() && wWaypointsClient.isAutoPickWaypoint(waypoint)) {
					waypoint.setAutoPickWaypoint(true);
				}
			}
			wWaypointsClient.saveWaypoints();
			deleteOnArrivalToggleButton.setMessage(deleteOnArrivalLabel());
			updateActionButtons();
			return;
		}
		if (!selectedSupportsDeleteOnArrival() || selected == null) {
			return;
		}
		if (isSelectedLockedIncludingContainers()) {
			return;
		}
		boolean next = !effectiveDeleteOnArrivalForSelected();
		pushUndoState();
		selected.setDeleteOnArrivalOverride(next);
		// Persist legacy auto-pick detection (so per-waypoint properties serialize correctly).
		if (!selected.isAutoPickWaypoint() && wWaypointsClient.isAutoPickWaypoint(selected)) {
			selected.setAutoPickWaypoint(true);
		}
		wWaypointsClient.saveWaypoints();
		deleteOnArrivalToggleButton.setMessage(deleteOnArrivalLabel());
		updateActionButtons();
	}

	private Component groupCollapseDistanceLabel(float value) {
		float global = wWaypointsClient.getConfig().groupCollapseDistance;
		Waypoint anchor = currentEditAnchor();
		boolean overridden = anchor != null && anchor.getType() == Waypoint.Type.GROUP && anchor.hasGroupCollapseDistanceOverride();
		if (!overridden) {
			return Component.literal(String.format(Locale.ROOT, "%.0f", global));
		}
		return Component.literal(String.format(Locale.ROOT, "%.0f", value));
	}

	private float getSelectedGroupCollapseDistance() {
		float global = wWaypointsClient.getConfig().groupCollapseDistance;
		Waypoint anchor = currentEditAnchor();
		if (anchor == null || anchor.getType() != Waypoint.Type.GROUP) {
			return global;
		}
		return anchor.hasGroupCollapseDistanceOverride() ? anchor.getGroupCollapseDistanceOverride() : global;
	}

	private void setSelectedGroupCollapseDistance(float value) {
		if (isBulkEditActive()) {
			if (currentBulkEditCollection() != EditCollection.GROUPS) {
				return;
			}
			if (isCurrentEditLocked()) {
				updateActionButtons();
				return;
			}
			float global = wWaypointsClient.getConfig().groupCollapseDistance;
			float v = (Float.isFinite(value)) ? Math.max(0.0f, Math.min(128.0f, value)) : global;
			pushUndoStateForEditIfNeeded("group-collapse");
			for (Waypoint waypoint : currentBulkEditSelection()) {
				if (waypoint == null) {
					continue;
				}
				if (Math.abs(v - global) < 0.0001f) {
					waypoint.clearGroupCollapseDistanceOverride();
				} else {
					waypoint.setGroupCollapseDistanceOverride(v);
				}
			}
			wWaypointsClient.saveWaypoints();
			updateActionButtons();
			return;
		}
		if (selected == null || selected.getType() != Waypoint.Type.GROUP) {
			return;
		}
		if (isSelectedLockedIncludingContainers()) {
			updateActionButtons();
			return;
		}
		float global = wWaypointsClient.getConfig().groupCollapseDistance;
		float v = (Float.isFinite(value)) ? Math.max(0.0f, Math.min(128.0f, value)) : global;
		pushUndoStateForEditIfNeeded("group-collapse");
		if (Math.abs(v - global) < 0.0001f) {
			selected.clearGroupCollapseDistanceOverride();
		} else {
			selected.setGroupCollapseDistanceOverride(v);
		}
		wWaypointsClient.saveWaypoints();
		updateActionButtons();
	}

	private Component outlineThicknessLabel(float value) {
		float global = wWaypointsClient.getConfig().outlineThickness;
		ModConfig.TypeDefaults d = createDraftDefaults();
		Waypoint anchor = currentEditAnchor();
		boolean overridden = anchor != null ? anchor.hasOutlineThicknessOverride() : (d != null && d.outlineThickness != null);
		if (!overridden) {
			return Component.literal(String.format(Locale.ROOT, "Outline Thickness: Default (%.1f)", global));
		}
		return Component.literal(String.format(Locale.ROOT, "Outline Thickness: %.1f", value));
	}

	private Component labelScaleOverrideLabel(float value) {
		float global = wWaypointsClient.getConfig().iconScale;
		ModConfig.TypeDefaults d = createDraftDefaults();
		Waypoint anchor = currentEditAnchor();
		boolean overridden = anchor != null ? anchor.hasIconScaleOverride() : (d != null && d.iconScale != null);
		if (!overridden) {
			return Component.literal(String.format(Locale.ROOT, "Label Scale: Default (%.1f)", global));
		}
		return Component.literal(String.format(Locale.ROOT, "Label Scale: %.1f", value));
	}

	private void toggleShowDistance() {
		ModConfig cfg = wWaypointsClient.getConfig();
		boolean global = cfg != null && cfg.showDistance;
		boolean cur;
		if (isBulkEditActive()) {
			List<Waypoint> selection = currentBulkEditSelection();
			cur = !selection.isEmpty() && selection.stream().allMatch(waypoint ->
				waypoint.hasShowDistanceOverride() ? Boolean.TRUE.equals(waypoint.getShowDistanceOverride()) : global
			);
		} else {
			cur = selected != null
				? (selected.hasShowDistanceOverride() ? Boolean.TRUE.equals(selected.getShowDistanceOverride()) : global)
				: getCurrentEditShowDistanceEffective();
		}
		boolean next = !cur;
		if (isBulkEditActive()) {
			if (isCurrentEditLocked()) {
				updateActionButtons();
				return;
			}
			pushUndoState();
			for (Waypoint waypoint : currentBulkEditSelection()) {
				if (waypoint == null) {
					continue;
				}
				if (next == global) {
					waypoint.clearShowDistanceOverride();
				} else {
					waypoint.setShowDistanceOverride(next);
				}
			}
			wWaypointsClient.saveWaypoints();
		} else if (selected != null) {
			if (isSelectedLockedIncludingContainers()) {
				updateActionButtons();
				return;
			}
			pushUndoState();
			if (next == global) {
				selected.clearShowDistanceOverride();
			} else {
				selected.setShowDistanceOverride(next);
			}
			wWaypointsClient.saveWaypoints();
		}
		if (selected == null) {
			ModConfig.TypeDefaults d = createDraftDefaults();
			if (d != null) {
				d.showDistance = next;
			}
		}
		updateActionButtons();
	}

	private void toggleRenderThroughBlocks() {
		ModConfig cfg = wWaypointsClient.getConfig();
		boolean global = cfg != null && cfg.renderThroughWalls;
		boolean cur;
		if (isBulkEditActive()) {
			List<Waypoint> selection = currentBulkEditSelection();
			cur = !selection.isEmpty() && selection.stream().allMatch(waypoint ->
				waypoint.hasRenderThroughWallsOverride() ? Boolean.TRUE.equals(waypoint.getRenderThroughWallsOverride()) : global
			);
		} else {
			cur = selected != null
				? (selected.hasRenderThroughWallsOverride() ? Boolean.TRUE.equals(selected.getRenderThroughWallsOverride()) : global)
				: getCurrentEditRenderThroughWallsEffective();
		}
		boolean next = !cur;
		if (isBulkEditActive()) {
			if (isCurrentEditLocked()) {
				updateActionButtons();
				return;
			}
			pushUndoState();
			for (Waypoint waypoint : currentBulkEditSelection()) {
				if (waypoint == null) {
					continue;
				}
				if (next == global) {
					waypoint.clearRenderThroughWallsOverride();
				} else {
					waypoint.setRenderThroughWallsOverride(next);
				}
			}
			wWaypointsClient.saveWaypoints();
		} else if (selected != null) {
			if (isSelectedLockedIncludingContainers()) {
				updateActionButtons();
				return;
			}
			pushUndoState();
			if (next == global) {
				selected.clearRenderThroughWallsOverride();
			} else {
				selected.setRenderThroughWallsOverride(next);
			}
			wWaypointsClient.saveWaypoints();
		}
		if (selected == null) {
			ModConfig.TypeDefaults d = createDraftDefaults();
			if (d != null) {
				d.blockThroughWalls = next;
			}
		}
		updateActionButtons();
	}

	private float getSelectedOutlineThickness() {
		float global = wWaypointsClient.getConfig().outlineThickness;
		Waypoint anchor = currentEditAnchor();
		if (anchor == null) {
			ModConfig.TypeDefaults d = createDraftDefaults();
			return (d != null && d.outlineThickness != null && Float.isFinite(d.outlineThickness)) ? d.outlineThickness : global;
		}
		return anchor.hasOutlineThicknessOverride() ? anchor.getOutlineThicknessOverride() : global;
	}

	private void setSelectedOutlineThickness(float value) {
		float global = wWaypointsClient.getConfig().outlineThickness;
		if (selected == null && !isBulkEditActive()) {
			ModConfig.TypeDefaults d = createDraftDefaults();
			if (d != null) {
				d.outlineThickness = Math.abs(value - global) < 0.0001f ? null : value;
			}
			return;
		}
		if (isBulkEditActive()) {
			if (isCurrentEditLocked()) {
				updateActionButtons();
				return;
			}
			pushUndoStateForEditIfNeeded("outline-thickness");
			for (Waypoint waypoint : currentBulkEditSelection()) {
				if (waypoint == null) {
					continue;
				}
				if (Math.abs(value - global) < 0.0001f) {
					waypoint.clearOutlineThicknessOverride();
				} else {
					waypoint.setOutlineThicknessOverride(value);
				}
			}
			wWaypointsClient.saveWaypoints();
			return;
		}
		if (isSelectedLockedIncludingContainers()) {
			updateActionButtons();
			return;
		}
		pushUndoStateForEditIfNeeded("outline-thickness");
		if (Math.abs(value - global) < 0.0001f) {
			selected.clearOutlineThicknessOverride();
		} else {
			selected.setOutlineThicknessOverride(value);
		}
		wWaypointsClient.saveWaypoints();
	}

	private float getSelectedIconScale() {
		float global = wWaypointsClient.getConfig().iconScale;
		Waypoint anchor = currentEditAnchor();
		if (anchor == null) {
			ModConfig.TypeDefaults d = createDraftDefaults();
			return (d != null && d.iconScale != null && Float.isFinite(d.iconScale)) ? d.iconScale : global;
		}
		return anchor.hasIconScaleOverride() ? anchor.getIconScaleOverride() : global;
	}

	private void setSelectedIconScale(float value) {
		float global = wWaypointsClient.getConfig().iconScale;
		if (selected == null && !isBulkEditActive()) {
			ModConfig.TypeDefaults d = createDraftDefaults();
			if (d != null) {
				d.iconScale = Math.abs(value - global) < 0.0001f ? null : value;
			}
			return;
		}
		if (isBulkEditActive()) {
			if (isCurrentEditLocked()) {
				updateActionButtons();
				return;
			}
			pushUndoStateForEditIfNeeded("icon-scale");
			for (Waypoint waypoint : currentBulkEditSelection()) {
				if (waypoint == null) {
					continue;
				}
				if (Math.abs(value - global) < 0.0001f) {
					waypoint.clearIconScaleOverride();
				} else {
					waypoint.setIconScaleOverride(value);
				}
			}
			wWaypointsClient.saveWaypoints();
			return;
		}
		if (isSelectedLockedIncludingContainers()) {
			updateActionButtons();
			return;
		}
		pushUndoStateForEditIfNeeded("icon-scale");
		if (Math.abs(value - global) < 0.0001f) {
			selected.clearIconScaleOverride();
		} else {
			selected.setIconScaleOverride(value);
		}
		wWaypointsClient.saveWaypoints();
	}

	private static boolean isDefaultIconId(String iconId) {
		return WaypointIcons.isDefaultBlockIcon(iconId);
	}

	private String iconIdForWorldBlock(BlockPos pos) {
		if (pos == null || this.minecraft == null || this.minecraft.level == null) {
			return null;
		}
		if (!this.minecraft.level.hasChunkAt(pos)) {
			return null;
		}
		net.minecraft.world.level.block.state.BlockState state = this.minecraft.level.getBlockState(pos);
		var fluid = state.getFluidState();
		if (fluid != null && !fluid.isEmpty()) {
			if (fluid.is(net.minecraft.world.level.material.Fluids.WATER) || fluid.is(net.minecraft.world.level.material.Fluids.FLOWING_WATER)) {
				var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(net.minecraft.world.item.Items.WATER_BUCKET);
				return id != null ? id.toString() : "minecraft:water_bucket";
			}
			if (fluid.is(net.minecraft.world.level.material.Fluids.LAVA) || fluid.is(net.minecraft.world.level.material.Fluids.FLOWING_LAVA)) {
				var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(net.minecraft.world.item.Items.LAVA_BUCKET);
				return id != null ? id.toString() : "minecraft:lava_bucket";
			}
		}
		net.minecraft.world.item.Item item = state.getBlock().asItem();
		if (item == null || item == net.minecraft.world.item.Items.AIR) {
			return null;
		}
		var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item);
		return id != null ? id.toString() : null;
	}

	private String iconIdForWorldBlockIgnoringAir(BlockPos pos) {
		if (pos == null || this.minecraft == null || this.minecraft.level == null) {
			return null;
		}
		net.minecraft.world.level.block.state.BlockState state = this.minecraft.level.getBlockState(pos);
		var fluid = state.getFluidState();
		if (fluid != null && !fluid.isEmpty()) {
			if (fluid.is(net.minecraft.world.level.material.Fluids.WATER) || fluid.is(net.minecraft.world.level.material.Fluids.FLOWING_WATER)) {
				var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(net.minecraft.world.item.Items.WATER_BUCKET);
				return id != null ? id.toString() : "minecraft:water_bucket";
			}
			if (fluid.is(net.minecraft.world.level.material.Fluids.LAVA) || fluid.is(net.minecraft.world.level.material.Fluids.FLOWING_LAVA)) {
				var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(net.minecraft.world.item.Items.LAVA_BUCKET);
				return id != null ? id.toString() : "minecraft:lava_bucket";
			}
		}
		net.minecraft.world.item.Item item = state.getBlock().asItem();
		if (item == null || item == net.minecraft.world.item.Items.AIR) {
			return null;
		}
		var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item);
		return id != null ? id.toString() : null;
	}

	private ClumpIconChoice mostCommonBlockIconForClump(String clumpId, String currentIconId) {
		if (clumpId == null || this.minecraft == null || this.minecraft.level == null) {
			return null;
		}
		com.wwaypoints.client.ClumpData data = wWaypointsClient.waypointManager.getClumpData(clumpId);
		if (data == null || data.size() <= 0) {
			return null;
		}

		java.util.HashMap<String, Integer> counts = new java.util.HashMap<>();
		int bestCount = 0;
		java.util.ArrayList<String> bestIds = new java.util.ArrayList<>();
		boolean containsCurrent = false;

		for (com.wwaypoints.client.ClumpData.Member member : data.getMembersByPos().values()) {
			if (member == null) continue;
			String iconId = iconIdForWorldBlockIgnoringAir(member.pos());
			if (iconId == null || iconId.isBlank()) continue;
			if (iconId.equals(currentIconId)) {
				containsCurrent = true;
			}
			int next = counts.getOrDefault(iconId, 0) + 1;
			counts.put(iconId, next);
			if (next > bestCount) {
				bestCount = next;
				bestIds.clear();
				bestIds.add(iconId);
			} else if (next == bestCount) {
				boolean already = false;
				for (String id : bestIds) {
					if (id.equals(iconId)) {
						already = true;
						break;
					}
				}
				if (!already) {
					bestIds.add(iconId);
				}
			}
		}

		if (bestIds.isEmpty()) {
			return new ClumpIconChoice(DEFAULT_ICON_ID, DEFAULT_ICON_ID.equals(currentIconId));
		}
		String picked = bestIds.size() == 1
			? bestIds.getFirst()
			: bestIds.get(net.minecraft.util.RandomSource.create().nextInt(bestIds.size()));
		return new ClumpIconChoice(picked, containsCurrent);
	}

	private record ClumpIconChoice(String iconId, boolean containsCurrent) {
	}

	private static Component onOffLabel(String label, boolean enabled) {
		return Component.literal(label + ": ")
			.append(Component.literal(enabled ? "ON" : "OFF").withStyle(enabled ? ChatFormatting.GREEN : ChatFormatting.RED));
	}

	private void createWaypoint() {
		ModConfig cfg = wWaypointsClient.getConfig();
		boolean usingDraft = createDraftDefaults != null;
		ModConfig.TypeDefaults d = usingDraft ? createDraftDefaults : copyDefaults(quickDefaultsForType(Waypoint.Type.NORMAL));
		BlockPos pos = readPosFromFields();
		if (pos == null) {
			return;
		}

		Waypoint existing = wWaypointsClient.waypointManager.getWaypointAt(pos);
		if (existing != null) {
			selectWaypoint(existing);
			return;
		}

		pushUndoState();
		Waypoint absorbed = wWaypointsClient.waypointManager.tryAbsorbIntoAdjacentOpenClump(pos, nameField.getValue() != null ? nameField.getValue().trim() : "");
		if (absorbed != null) {
			wWaypointsClient.saveWaypoints();
			closeAfterCreate();
			return;
		}

		String name = nameField.getValue() != null ? nameField.getValue().trim() : "";
		Waypoint.DisplayMode dm = d != null && d.displayMode != null ? d.displayMode : Waypoint.DisplayMode.BOTH;
		boolean overrideLabelStylist = d != null && d.overrideLabelStylist;
		boolean allowLabelOverrides = usingDraft || overrideLabelStylist;
		Waypoint.LabelType lt = usingDraft
			? (d != null ? normalizeLabelType(d.labelType) : Waypoint.LabelType.INITIAL)
			: ((!overrideLabelStylist && cfg != null) ? normalizeLabelType(cfg.defaultLabelType) : (d != null ? normalizeLabelType(d.labelType) : Waypoint.LabelType.INITIAL));
		String iconId = d != null ? d.iconId : DEFAULT_ICON_ID;
		if (lt == Waypoint.LabelType.ICON && isDefaultIconId(iconId)) {
			String worldIconId = iconIdForWorldBlock(pos);
			iconId = worldIconId != null && !worldIconId.isBlank() ? worldIconId : DEFAULT_BLOCK_ICON_ID;
		}
		Waypoint created = wWaypointsClient.waypointManager.createWaypoint(pos, name, currentColorRgb, iconId, false, Waypoint.Type.NORMAL);
		created.setColorHsv(currentHueDeg, currentSaturation, currentValue);
		created.setDisplayMode(dm);
		created.setLabelType(lt);
		if (lt == Waypoint.LabelType.ICON) {
			created.setIconLabelMode(Waypoint.IconLabelMode.BLOCK);
		}
		if (d != null) {
			applyDefaultLabelPreset(created, d);
			LabelPreset preset = created.hasSourcePresetId() ? LabelPresetStore.findById(created.getSourcePresetId()) : currentSourcePreset();
			if (createDraftLabelDiffersFromPreset(preset)) {
				if (createDraftComposition != null) {
					created.setLabelComposition(LabelCompositions.deepCopy(createDraftComposition));
				}
				created.setLabelGlobals(createDraftGlobals != null ? LabelGlobals.copy(createDraftGlobals) : null);
				created.setLabelType(Waypoint.LabelType.STYLIST);
				created.setDisplayMode(Waypoint.DisplayMode.BOTH);
				IconElement icon = createDraftComposition != null ? createDraftComposition.icon : null;
				if (icon != null && icon.iconId != null && !icon.iconId.isBlank() && !isDefaultIconId(icon.iconId)) {
					created.setIconId(icon.iconId);
				}
			}
			if (d.outlineOpacityPercent >= 0) created.setOutlineOpacityPercentOverride(d.outlineOpacityPercent);
			if (d.fillOpacityPercent >= 0) created.setFillOpacityPercentOverride(d.fillOpacityPercent);
			if (d.outlineThickness != null && Float.isFinite(d.outlineThickness)) created.setOutlineThicknessOverride(d.outlineThickness);
			if (cfg != null && d.blockThroughWalls != cfg.renderThroughWalls) created.setRenderThroughWallsOverride(d.blockThroughWalls);
		}
		maybeAddWaypointToActiveScope(created);
		maybeExitDeathsFolderAfterWaypointCreated(created);
		maybeNavigateToContainerAfterWaypointCreated(created);

		wWaypointsClient.saveWaypoints();
		closeAfterCreate();
	}

	private void closeAfterCreate() {
		closeScreen();
	}

	@Override
	public void onClose() {
		closeScreen();
	}

	private void flushPendingDeleteAnimation() {
		if (pendingDeleteSelection == null || pendingDeleteSelection.isEmpty()) {
			pendingDeleteCommitAtMs = 0L;
			deleteAnimStartAtMs.clear();
			pendingDeleteSelection = null;
			return;
		}
		java.util.List<Waypoint> toDelete = pendingDeleteSelection;
		pendingDeleteSelection = null;
		pendingDeleteCommitAtMs = 0L;
		deleteAnimStartAtMs.clear();
		deleteSelectionInternal(toDelete);
	}

	private void closeScreen() {
		flushPendingDeleteAnimation();
		if (this.minecraft != null) {
			wWaypointsClient.onWaypointMenuClosed(this.minecraft);
			this.minecraft.setScreen(null);
			wWaypointsClient.scheduleWaylandCursorRegrab(this.minecraft);
		}
	}

	private void deleteSelected() {
		List<Waypoint> bulkSelection = currentBulkEditSelection();
		if (!bulkSelection.isEmpty() && currentBulkEditCollection() != null) {
			deleteSelection(bulkSelection);
			return;
		}
		if (selected == null) {
			return;
		}
		deleteSelection(List.of(selected));
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event == null) {
			return false;
		}
		if (isUiInputBlockedNow()) {
			// Prevent double-actions during short confirm/commit animations.
			return true;
		}
		event = new MouseButtonEvent(event.x() / screenScale, event.y() / screenScale, event.buttonInfo());
		if (UiDropdown.handleGlobalClick(event)) {
			return true;
		}
		if (colorPickerExpanded && handleColorPickerOverlayClick(event)) {
			return true;
		}
		unfocusOpacityFieldsIfClickAway(event.x(), event.y());
		if (contextMenuOpen) {
			if (event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT && handleContextMenuClick(event.x(), event.y())) {
				return true;
			}
			boolean overAny = isMouseOverContextMenu(event.x(), event.y());
			if (!overAny) {
				closeContextMenu();
				return true; // capture click (no click-through)
			}
			if (isMouseOverContextMenu(event.x(), event.y())) {
				return true;
			}
		}

		boolean handled = false;
		if (event.button() == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
			if (isMouseOverList(event.x(), event.y())) {
				ListEntry entry = entryAt(event.x(), event.y());
				if (entry == null) {
					clearMultiSelection();
					if (selected != null) {
						enterCreateMode(false);
					}
				} else if (multiSelectedIds.isEmpty() || !multiSelectedIds.contains(entry.waypoint.getId())) {
					clearMultiSelection();
					selectWaypoint(entry.waypoint);
				}
				openContextMenu(entry, (int) event.x(), (int) event.y());
				return true;
			}
		}
		if (event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
			if (waypointVisibleToggle != null && waypointVisibleToggle.visible && waypointVisibleToggle.active && waypointVisibleToggle.isMouseOver(event.x(), event.y())) {
				toggleCurrentWaypointVisible();
				return true;
			}
			if (labelHeaderWidget != null && labelHeaderWidget.visible && labelHeaderWidget.active && labelHeaderWidget.isMouseOver(event.x(), event.y())) {
				toggleLabelEnabled();
				return true;
			}
			if (labelToggleRow != null && labelToggleRow.visible && labelToggleRow.active && labelToggleRow.isMouseOver(event.x(), event.y())) {
				toggleLabelEnabled();
				return true;
			}
			if (blockHeaderWidget != null && blockHeaderWidget.visible && blockHeaderWidget.active && blockHeaderWidget.isMouseOver(event.x(), event.y())) {
				toggleBlockEnabled();
				return true;
			}
			if (blockToggleRow != null && blockToggleRow.visible && blockToggleRow.active && blockToggleRow.isMouseOver(event.x(), event.y())) {
				toggleBlockEnabled();
				return true;
			}
			boolean allowDetailsEditing = (multiSelectedIds.size() <= 1 || isBulkEditActive()) && !isCurrentEditLocked();
			if (allowDetailsEditing) {
				if (handleColorSwatchClick(event.x(), event.y(), doubleClick)) {
					return true;
				}
				if (blockOpacityControlsEnabled() && isMouseOverOutlineOpacityHeader(event.x(), event.y())) {
					outlineOpacityHeaderDrag = true;
					opacityDragMouseX = event.x();
					updateOutlineOpacityFromHeader(event.y(), false);
					return true;
				}
				if (blockOpacityControlsEnabled() && isMouseOverFillOpacityHeader(event.x(), event.y())) {
					fillOpacityHeaderDrag = true;
					opacityDragMouseX = event.x();
					updateFillOpacityFromHeader(event.y(), false);
					return true;
				}
				if (isMouseOverHsvSquare(event.x(), event.y())) {
					hsvDragSv = true;
					updateHsvFromSquare(event.x(), event.y(), selected != null || isBulkEditActive());
					syncHexFieldToCurrentColor();
					return true;
				}
				if (isMouseOverHsvHue(event.x(), event.y())) {
					hsvDragHue = true;
					updateHueFromSlider(event.y(), selected != null || isBulkEditActive());
					syncHexFieldToCurrentColor();
					return true;
				}
			}

			ListEntry entry = entryAt(event.x(), event.y());
			if (entry == null && isMouseOverList(event.x(), event.y())) {
				pendingMultiSelectClick = false;
				pendingMultiSelectId = null;
				clearTextInputFocus();
				pendingListBlankClick = true;
				pendingListBlankX = (int) event.x();
				pendingListBlankY = (int) event.y();
				draggingEntry = null;
				draggingActive = false;
				return true;
			}
			if (entry != null) {
				pendingListBlankClick = false;
				clearTextInputFocus();
				boolean startDrag = onListEntryClick(entry, event.x());
				if (doubleClick && !isShiftDown() && !isOverFoldControl(entry, event.x())) {
					draggingEntry = null;
					draggingActive = false;
					pendingMultiSelectClick = false;
					pendingMultiSelectId = null;
					handled = handleListEntryDoubleClick(entry);
					return handled || super.mouseClicked(event, doubleClick);
				}
				if (startDrag && !doubleClick && isDragStartAllowed(entry, event.x())) {
					draggingEntry = entry;
					draggingActive = false;
					draggingStartX = (int) event.x();
					draggingStartY = (int) event.y();
				} else {
					draggingEntry = null;
					draggingActive = false;
				}
				handled = true;
			}
		}
		return handled || super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
		if (event == null) {
			return false;
		}
		event = new MouseButtonEvent(event.x() / screenScale, event.y() / screenScale, event.buttonInfo());
		deltaX = deltaX / screenScale;
		deltaY = deltaY / screenScale;
		if (event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
			boolean allowDetailsEditing = (multiSelectedIds.size() <= 1 || isBulkEditActive()) && !isCurrentEditLocked();
			if (allowDetailsEditing) {
				if (outlineOpacityHeaderDrag) {
					opacityDragMouseX = event.x();
					updateOutlineOpacityFromHeader(event.y(), false);
					return true;
				}
				if (fillOpacityHeaderDrag) {
					opacityDragMouseX = event.x();
					updateFillOpacityFromHeader(event.y(), false);
					return true;
				}
				if (hsvDragSv) {
					if (colorPresetEditMode) {
						updateColorPresetHsvFromSquare(event.x(), event.y());
					} else {
						updateHsvFromSquare(event.x(), event.y(), selected != null || isBulkEditActive());
					}
					syncHexFieldToCurrentColor();
					return true;
				}
				if (hsvDragHue) {
					if (colorPresetEditMode) {
						updateColorPresetHueFromSlider(event.y());
					} else {
						updateHueFromSlider(event.y(), selected != null || isBulkEditActive());
					}
					syncHexFieldToCurrentColor();
					return true;
				}
			} else {
				outlineOpacityHeaderDrag = false;
				fillOpacityHeaderDrag = false;
				hsvDragSv = false;
				hsvDragHue = false;
			}
			if (pendingListBlankClick) {
				int dist = Math.abs((int) event.x() - pendingListBlankX) + Math.abs((int) event.y() - pendingListBlankY);
				if (dist > 3) {
					pendingListBlankClick = false;
					startMarqueeSelection(pendingListBlankX, pendingListBlankY);
					updateMarquee(event.x(), event.y());
					return true;
				}
			}
		}
		if (marqueeActive) {
			updateMarquee(event.x(), event.y());
			return true;
		}
		if (event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT && draggingEntry != null) {
			if (!draggingActive) {
				int dist = Math.abs((int) event.x() - draggingStartX) + Math.abs((int) event.y() - draggingStartY);
				if (dist > 3) {
					draggingActive = true;
					pendingMultiSelectClick = false;
					pendingMultiSelectId = null;
					dragSortWarningShown = false;
					int index = listEntries.indexOf(draggingEntry);
					int rowY = index >= 0 ? rowTopForIndex(index) : (int) Math.round(event.y() - listRowHeight / 2.0);
					int rowX = listLeft;
					dragClickOffsetX = (int) Math.round(event.x() - rowX);
					dragClickOffsetY = (int) Math.round(event.y() - rowY);
					captureDragSelection();
					beginDragCollapseForSelection();
				}
			}
			if (draggingActive) {
				return true;
			}
		}
		return super.mouseDragged(event, deltaX, deltaY);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (event == null) {
			return false;
		}
		event = new MouseButtonEvent(event.x() / screenScale, event.y() / screenScale, event.buttonInfo());
		boolean allowDetailsEditing = (multiSelectedIds.size() <= 1 || isBulkEditActive()) && !isCurrentEditLocked();
		if (allowDetailsEditing) {
			if (event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT && fillOpacityHeaderDrag) {
				fillOpacityHeaderDrag = false;
				updateFillOpacityFromHeader(event.y(), true);
				return true;
			}
			if (event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT && outlineOpacityHeaderDrag) {
				outlineOpacityHeaderDrag = false;
				updateOutlineOpacityFromHeader(event.y(), true);
				return true;
			}
			if (event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT && (hsvDragSv || hsvDragHue)) {
				hsvDragSv = false;
				hsvDragHue = false;
				return true;
			}
		} else {
			outlineOpacityHeaderDrag = false;
			fillOpacityHeaderDrag = false;
			hsvDragSv = false;
			hsvDragHue = false;
		}
		if (event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT && pendingListBlankClick) {
			pendingListBlankClick = false;
			enterCreateMode(true);
			return true;
		}
		if (marqueeActive && event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
			finishMarqueeSelection();
			return true;
		}
		if (event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT && draggingEntry != null) {
			if (draggingActive) {
				boolean multiDragging = dragSelectionIds.size() > 1;
				if (isDragEligibleForDimensionDrop() && isDragOverDimensionButton(event.x(), event.y())) {
					DimensionOption dimTarget = dragDropConvertTarget();
					if (dimTarget != null) {
						copyWaypointToConvertedDimensionAndNavigate(draggingEntry.waypoint, dimTarget);
					}
					restoreDragCollapsedContainers();
					draggingEntry = null;
					draggingActive = false;
					clearDragSelection();
					dragSortWarningShown = false;
					return true;
				}
				boolean backDrop = isBackDropTarget(event.x(), event.y());
				if (backDrop) {
					boolean changed = moveDragSelectionToParent();
					if (changed) {
						registerDropSuccess(null, multiDragging);
						goBackNavigation();
					} else {
						registerDropRejected(multiDragging);
					}
					restoreDragCollapsedContainers();
					draggingEntry = null;
					draggingActive = false;
					clearDragSelection();
					dragSortWarningShown = false;
					return true;
				}
				ensureLayoutCache();
				ResolvedDropTarget resolved = currentDropTarget != null
					? currentDropTarget
					: computeDropTarget(event.x(), event.y(), multiDragging);
				DropTarget dropTarget = resolved != null ? resolved.target : null;
				boolean greenActive = resolved != null && resolved.greenActive;
				DropMode dropMode = greenActive ? DropMode.MOVE_INTO : (resolved != null ? resolved.mode : DropMode.NONE);
				DragIntent dragIntent = switch (dropMode) {
					case MOVE_INTO -> DragIntent.DROP_INTO;
					case REORDER -> DragIntent.REORDER;
					case INVALID -> DragIntent.INVALID;
					default -> DragIntent.NONE;
				};
				DragIntentState dragState = new DragIntentState(dragIntent, dropTarget, dropMode == DropMode.MOVE_INTO,
					resolved != null ? resolved.invalidReason : null, resolved != null ? resolved.rowY : 0);
				boolean changed = false;
				if (dropTarget != null) {
					if (dragState.intent == DragIntent.REORDER && !dragSelectionHasFolder) {
						warnSortOverrideIfNeeded();
					}
					if (dragState.intent != DragIntent.INVALID && dragState.intent != DragIntent.NONE) {
						changed = handleDropMulti(draggingEntry, dropTarget.entry, dropTarget.dropAfter, event.x(), event.y(), greenActive);
					}
				} else if (isRootScope() && isEmptyListSpaceDrop(event.x(), event.y())
					&& (dragSelectionGroupId != null || dragSelectionFolderId != null)) {
					changed = moveDragSelectionToRootFromContainer();
					if (!changed) {
						registerDropRejected(multiDragging);
					}
				} else if (isContainerScope() && isEmptyListSpaceDrop(event.x(), event.y())) {
					if (isCustomSortOrder()) {
						DropTarget emptyTarget = resolveEmptySpaceDropTargetForDrag();
						if (emptyTarget != null) {
							dragState = resolveDragIntent(emptyTarget, event.x(), event.y(), multiDragging);
							if (dragState.intent == DragIntent.REORDER && !dragSelectionHasFolder) {
								warnSortOverrideIfNeeded();
							}
							if (dragState.intent != DragIntent.INVALID && dragState.intent != DragIntent.NONE) {
								double safeX = listLeft + listInnerPadding + (dragSelectionMinIndent * 14) + 8;
								changed = handleDropMulti(draggingEntry, emptyTarget.entry, emptyTarget.dropAfter, safeX, event.y(), dragState.intent == DragIntent.DROP_INTO);
							}
						}
					}
				} else {
					if (isContainerScope() && !isMouseOverList(event.x(), event.y())) {
						// Ignore drops outside the list while inside a container.
					} else {
					DropTarget emptyTarget = resolveEmptySpaceDropTargetForDrag();
					if (emptyTarget != null) {
						// Dropped outside list area: treat it like dropping after the last top-level item,
						// and force root so members pop out of groups/folders.
						dragState = resolveDragIntent(emptyTarget, 0.0, listTop + listHeight, multiDragging);
						if (dragState.intent == DragIntent.REORDER && !dragSelectionHasFolder) {
							warnSortOverrideIfNeeded();
						}
						if (dragState.intent != DragIntent.INVALID && dragState.intent != DragIntent.NONE) {
							changed = handleDropMulti(draggingEntry, emptyTarget.entry, emptyTarget.dropAfter, 0.0, listTop + listHeight, dragState.intent == DragIntent.DROP_INTO);
						}
					}
					}
				}
				if (changed) {
					registerDropSuccess(dragState, multiDragging);
				} else if (dragState.intent == DragIntent.INVALID) {
					registerDropRejected(multiDragging);
				}
				restoreDragCollapsedContainers();
			}
			draggingEntry = null;
			draggingActive = false;
			clearDragSelection();
			dragSortWarningShown = false;
		}
		if (pendingMultiSelectClick && !draggingActive) {
			pendingMultiSelectClick = false;
			String id = pendingMultiSelectId;
			pendingMultiSelectId = null;
			clearMultiSelection();
			if (id != null) {
				Waypoint wp = wWaypointsClient.waypointManager.getById(id);
				if (wp != null) {
					selectWaypoint(wp);
				}
			}
		}
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
		mouseX = mouseX / screenScale;
		mouseY = mouseY / screenScale;
		if (UiDropdown.handleGlobalScroll(mouseX, mouseY, deltaY)) {
			return true;
		}
		if (contextMenuOpen) {
			closeContextMenu();
			return true;
		}
		if (isMouseOverList(mouseX, mouseY)) {
			ensureLayoutCache();
			int contentHeight = (int) Math.round(layoutContentHeight);
			double next = clampListScroll(listScroll - deltaY * 12.0, contentHeight);
			if (next != listScroll) {
				listScroll = next;
				if (marqueeActive) {
					updateMarquee(mouseX, mouseY);
				}
				return true;
			}
		} else if (isMouseOverDetailsScrollArea(mouseX, mouseY)) {
			double maxScroll = Math.max(0.0, detailsScrollContentHeight - (detailsScrollBottom - detailsScrollTop));
			double next = clamp(detailsScroll - deltaY * 12.0, 0.0, maxScroll);
			if (next != detailsScroll) {
				detailsScroll = next;
				updateDetailsScrollPositions();
				return true;
			}
		}
		return super.mouseScrolled(mouseX, mouseY, deltaX, deltaY);
	}

	private boolean isMouseOverDetailsScrollArea(double mouseX, double mouseY) {
		if (detailsScrollWidgets.isEmpty()) {
			return false;
		}
		int right = detailsScrollLeft + Math.max(0, detailsScrollWidth);
		return mouseX >= detailsScrollLeft && mouseX <= right && mouseY >= detailsScrollTop && mouseY <= detailsScrollBottom;
	}

	private static double clamp(double value, double min, double max) {
		return Math.max(min, Math.min(max, value));
	}

	private void registerDetailsScrollWidget(net.minecraft.client.gui.components.AbstractWidget widget, DetailsColumn column) {
		if (widget == null) {
			return;
		}
		detailsScrollWidgets.add(widget);
		detailsScrollColumns.put(widget, column != null ? column : DetailsColumn.LABEL);
		detailsScrollBaseY.put(widget, detailsScrollTop);
		detailsScrollDesiredVisible.put(widget, widget.visible);
		detailsScrollDesiredActive.put(widget, widget.active);
	}

	private void layoutPropertiesWidgets() {
		int x = propertiesPanelLeft;
		int w = Math.max(0, propertiesPanelWidth);
		int y = propertiesPanelTop;
		int gap = Math.max(0, settingsRowGap);

		propertiesPanelBottom = propertiesPanelTop;

		boolean any = (propertiesHeaderWidget != null && propertiesHeaderWidget.visible)
			|| (openClumpToggleButton != null && openClumpToggleButton.visible)
			|| (deleteOnArrivalToggleButton != null && deleteOnArrivalToggleButton.visible);

		if (!any || w <= 0) {
			if (propertiesHeaderWidget != null) {
				propertiesHeaderWidget.setX(x);
				propertiesHeaderWidget.setY(y);
				propertiesHeaderWidget.setWidth(w);
			}
			if (openClumpToggleButton != null) {
				openClumpToggleButton.setX(x);
				openClumpToggleButton.setY(y);
				openClumpToggleButton.setWidth(w);
			}
			if (deleteOnArrivalToggleButton != null) {
				deleteOnArrivalToggleButton.setX(x);
				deleteOnArrivalToggleButton.setY(y);
				deleteOnArrivalToggleButton.setWidth(w);
			}
			return;
		}

		if (propertiesHeaderWidget != null) {
			propertiesHeaderWidget.setX(x);
			propertiesHeaderWidget.setY(y);
			propertiesHeaderWidget.setWidth(w);
			y += propertiesHeaderWidget.getHeight() + Math.max(4, gap);
		}

		if (openClumpToggleButton != null && openClumpToggleButton.visible) {
			openClumpToggleButton.setX(x);
			openClumpToggleButton.setY(y);
			openClumpToggleButton.setWidth(w);
			y += openClumpToggleButton.getHeight() + gap;
		}
		if (deleteOnArrivalToggleButton != null && deleteOnArrivalToggleButton.visible) {
			deleteOnArrivalToggleButton.setX(x);
			deleteOnArrivalToggleButton.setY(y);
			deleteOnArrivalToggleButton.setWidth(w);
			y += deleteOnArrivalToggleButton.getHeight() + gap;
		}

		propertiesPanelBottom = Math.max(propertiesPanelTop, y - gap);
	}

	private void snapshotDetailsDesiredVisibility() {
		for (net.minecraft.client.gui.components.AbstractWidget widget : detailsScrollWidgets) {
			detailsScrollDesiredVisible.put(widget, widget.visible);
			detailsScrollDesiredActive.put(widget, widget.active);
		}
	}

	private void layoutDetailsScrollWidgets() {
		if (detailsScrollWidgets.isEmpty()) {
			return;
		}
		int colGap = 10;
		int labelX = detailsScrollLeft;
		int labelW = Math.max(120, (detailsScrollWidth - colGap) / 2);
		int blockX = labelX + labelW + colGap;
		int blockW = Math.max(120, detailsScrollWidth - labelW - colGap);
		int labelY = detailsScrollTop;
		int blockY = detailsScrollTop;
		int gap = Math.max(0, settingsRowGap);
		int rowInset = 14;
		int rowGap = Math.max(12, gap + 4);
		boolean groupEditor = groupEditorActive();
		boolean wideEditor = wideCollectionEditorActive();
		int labelActionButtonW = Math.min(132, Math.max(112, labelW / 4 + 8));
		int blockBrowseButtonW = Math.min(92, Math.max(70, labelW / 4));
		int blockPreviewW = Math.max(18, Math.min(28, labelIconValueButton != null ? labelIconValueButton.getHeight() : 22));
		int rowRightPad = 14;
		int commonDropdownW = Math.max(80, Math.min(
			labelW - rowInset * 2,
			Math.min(
				labelW - rowInset - labelActionButtonW - rowGap - rowRightPad,
				labelW - rowInset - blockPreviewW - rowGap * 2 - blockBrowseButtonW - rowRightPad
			)
		));
		int colorRowY = 0;
		boolean colorRowPlaced = false;
		boolean folderEditor = folderEditorActive();
		boolean commonBulkEditor = commonBulkFieldsEditorActive();
		boolean folderLikeColorEditor = folderEditor || commonBulkEditor;
		if (folderLikeColorEditor && colorEyedropperButton != null && detailsScrollDesiredVisible.getOrDefault(colorEyedropperButton, colorEyedropperButton.visible)) {
			hsvSquareX = nameField != null ? nameField.getX() : detailsLeft + 10;
			hsvSquareY = nameField != null ? nameField.getY() + nameField.getHeight() + Math.max(10, gap + 4) : detailsTop + 42;
			colorRowPlaced = true;
		}
		for (net.minecraft.client.gui.components.AbstractWidget widget : detailsScrollWidgets) {
			boolean desiredVisible = detailsScrollDesiredVisible.getOrDefault(widget, widget.visible);
			if (!desiredVisible) {
				continue;
			}
			if (widget == managePresetsButton && labelPresetDropdown != null && detailsScrollDesiredVisible.getOrDefault(labelPresetDropdown, labelPresetDropdown.visible)) {
				continue;
			}
			if (widget == labelToggleRow && labelHeaderWidget != null && detailsScrollDesiredVisible.getOrDefault(labelHeaderWidget, labelHeaderWidget.visible)) {
				continue;
			}
			if (widget == blockToggleRow && blockHeaderWidget != null && detailsScrollDesiredVisible.getOrDefault(blockHeaderWidget, blockHeaderWidget.visible)) {
				continue;
			}
			if (widget == settingsGroupSpacer) {
				continue;
			}
			if (folderLikeColorEditor && widget != lockedToggleRow) {
				if (widget == groupCollapseDistanceSlider || widget == openClumpToggleButton || widget == deleteOnArrivalToggleButton || widget == propertiesHeaderWidget) {
					continue;
				}
			}
			if (widget == colorCaptionWidget) {
				int captionInset = 14;
				widget.setX(labelX + captionInset);
				widget.setWidth(Math.max(0, labelW - captionInset * 2));
				detailsScrollBaseY.put(widget, labelY);
				labelY += widget.getHeight() + 5;
				if (!colorRowPlaced && hsvSquareSize > 0) {
					hsvSquareX = labelX + captionInset;
					hsvSquareY = labelY;
					labelY += colorSwatchSize() + Math.max(14, gap + 2);
					colorRowPlaced = true;
				}
				continue;
			}
			if (wideEditor && !commonBulkEditor && (widget == presetCaptionWidget || widget == iconTypeCaptionWidget) && !colorRowPlaced
				&& colorEyedropperButton != null && detailsScrollDesiredVisible.getOrDefault(colorEyedropperButton, colorEyedropperButton.visible)
				&& hsvSquareSize > 0) {
				hsvSquareX = labelX + rowInset;
				hsvSquareY = labelY;
				labelY += colorSwatchSize() + Math.max(14, gap + 2);
				colorRowPlaced = true;
			}
			if (widget == presetCaptionWidget || widget == iconTypeCaptionWidget || widget == blockIconCaptionWidget) {
				int captionInset = 14;
				widget.setX(labelX + captionInset);
				widget.setWidth(Math.max(0, labelW - captionInset * 2));
				detailsScrollBaseY.put(widget, labelY);
				labelY += widget.getHeight() + 5;
				continue;
			}
			if (widget == labelIconValueButton
				&& ((blockIconDropdown != null && detailsScrollDesiredVisible.getOrDefault(blockIconDropdown, blockIconDropdown.visible))
					|| (customIconDropdown != null && detailsScrollDesiredVisible.getOrDefault(customIconDropdown, customIconDropdown.visible)))) {
				continue;
			}
			if (widget == labelCustomizeButton) {
				continue;
			}
			if (widget == labelHeaderWidget && labelToggleRow != null && detailsScrollDesiredVisible.getOrDefault(labelToggleRow, labelToggleRow.visible)) {
				widget.setX(labelX);
				widget.setWidth(wideEditor ? detailsScrollWidth : labelW);
				labelToggleRow.setX(labelX + (wideEditor ? detailsScrollWidth : labelW) - 49);
				labelToggleRow.setWidth(44);
				detailsScrollBaseY.put(labelHeaderWidget, labelY);
				detailsScrollBaseY.put(labelToggleRow, labelY);
				labelY += widget.getHeight() + gap;
				continue;
			}
			if (widget == blockHeaderWidget && blockToggleRow != null && detailsScrollDesiredVisible.getOrDefault(blockToggleRow, blockToggleRow.visible)) {
				widget.setX(blockX);
				widget.setWidth(blockW);
				blockToggleRow.setX(blockX + blockW - 49);
				blockToggleRow.setWidth(44);
				detailsScrollBaseY.put(blockHeaderWidget, blockY);
				detailsScrollBaseY.put(blockToggleRow, blockY);
				blockY += widget.getHeight() + gap;
				continue;
			}
			if (widget == labelPresetDropdown && managePresetsButton != null && detailsScrollDesiredVisible.getOrDefault(managePresetsButton, managePresetsButton.visible)) {
				labelPresetDropdown.setX(labelX + rowInset);
				labelPresetDropdown.setWidth(commonDropdownW);
				managePresetsButton.setX(labelX + rowInset + commonDropdownW + rowGap);
				managePresetsButton.setWidth(labelActionButtonW);
				detailsScrollBaseY.put(labelPresetDropdown, labelY);
				detailsScrollBaseY.put(managePresetsButton, labelY);
				labelY += widget.getHeight() + gap;
				continue;
			}
			if ((widget == blockIconDropdown || widget == customIconDropdown) && labelIconValueButton != null && detailsScrollDesiredVisible.getOrDefault(labelIconValueButton, labelIconValueButton.visible)) {
				widget.setX(labelX + rowInset + blockPreviewW + rowGap);
				widget.setWidth(commonDropdownW);
				labelIconValueButton.setX(labelX + rowInset + blockPreviewW + rowGap + commonDropdownW + rowGap);
				labelIconValueButton.setWidth(blockBrowseButtonW);
				detailsScrollBaseY.put(widget, labelY);
				detailsScrollBaseY.put(labelIconValueButton, labelY);
				labelY += widget.getHeight() + gap;
				continue;
			}
			if (widget == initialIconPreviewAnchor) {
				widget.setX(labelX + rowInset + blockPreviewW + rowGap);
				widget.setWidth(commonDropdownW);
				detailsScrollBaseY.put(widget, labelY);
				labelY += widget.getHeight() + gap;
				continue;
			}
			if (widget == labelIconTypeDropdown) {
				widget.setX(labelX + rowInset);
				widget.setWidth(commonDropdownW);
				detailsScrollBaseY.put(widget, labelY);
				labelY += widget.getHeight() + gap;
				continue;
			}
			DetailsColumn col = detailsScrollColumns.getOrDefault(widget, DetailsColumn.LABEL);
			if (col == DetailsColumn.BLOCK) {
				widget.setX(blockX);
				widget.setWidth(blockW);
				detailsScrollBaseY.put(widget, blockY);
				blockY += widget.getHeight() + gap;
			} else if (col == DetailsColumn.FULL) {
				int y = Math.max(blockY, labelY);
				int rowX = detailsScrollLeft + 10;
				int rowW = Math.max(0, detailsScrollWidth - 20);
				widget.setX(rowX);
				widget.setWidth(rowW);
				if (widget == openClumpToggleButton) {
					y = advancedPanelTop() + 34;
				}
				if (widget == groupCollapseDistanceSlider) {
					y = advancedPanelTop() + 34;
					int labelSpace = Math.min(260, Math.max(160, rowW / 3));
					int sliderX = rowX + labelSpace;
					widget.setX(sliderX);
					widget.setWidth(Math.max(120, rowW - labelSpace));
				}
				if (widget == lockedToggleRow) {
					y = advancedPanelTop() + 34;
					if (openClumpToggleButton != null && detailsScrollDesiredVisible.getOrDefault(openClumpToggleButton, openClumpToggleButton.visible)) {
						y += openClumpToggleButton.getHeight() + Math.max(6, gap);
					}
					if (groupCollapseDistanceSlider != null && detailsScrollDesiredVisible.getOrDefault(groupCollapseDistanceSlider, groupCollapseDistanceSlider.visible)) {
						y += groupCollapseDistanceSlider.getHeight() + Math.max(6, gap);
					}
				}
				detailsScrollBaseY.put(widget, y);
				blockY = y + widget.getHeight() + gap;
				labelY = blockY;
			} else {
				widget.setX(labelX);
				widget.setWidth(labelW);
				detailsScrollBaseY.put(widget, labelY);
				labelY += widget.getHeight() + gap;
			}
		}
		if (labelCustomizeButton != null && detailsScrollDesiredVisible.getOrDefault(labelCustomizeButton, labelCustomizeButton.visible)) {
			int editorY;
			int editorX;
			int editorW;
			if (wideEditor) {
				editorX = blockX + rowInset;
				editorW = Math.max(140, blockW - rowInset * 2);
				editorY = labelPresetDropdown != null
					? detailsScrollBaseY.getOrDefault(labelPresetDropdown, detailsScrollTop + 30)
					: detailsScrollTop + 30;
			} else {
				editorX = labelX + rowInset;
				editorW = Math.max(140, labelW - rowInset * 2);
				editorY = propertiesPanelTop - labelCustomizeButton.getHeight() - 20;
				int minEditorY = detailsScrollTop + 24;
				editorY = Math.max(minEditorY, editorY);
			}
			labelCustomizeButton.setX(editorX);
			labelCustomizeButton.setWidth(editorW);
			detailsScrollBaseY.put(labelCustomizeButton, editorY);
			if (wideEditor) {
				blockY = Math.max(blockY, editorY + labelCustomizeButton.getHeight() + gap);
			} else {
				labelY = Math.max(labelY, editorY + labelCustomizeButton.getHeight() + gap);
			}
		}
		int yEnd = Math.max(blockY, labelY);
		detailsScrollContentHeight = Math.max(0, yEnd - gap - detailsScrollTop);
		double maxScroll = Math.max(0.0, detailsScrollContentHeight - (detailsScrollBottom - detailsScrollTop));
		detailsScroll = clamp(detailsScroll, 0.0, maxScroll);
		updateDetailsScrollPositions();
	}

	private void updateDetailsScrollPositions() {
		if (detailsScrollWidgets.isEmpty()) {
			return;
		}
		for (net.minecraft.client.gui.components.AbstractWidget widget : detailsScrollWidgets) {
			Integer baseY = detailsScrollBaseY.get(widget);
			if (baseY == null) {
				continue;
			}
			int y = (int) Math.round(baseY - detailsScroll);
			widget.setY(y);
			boolean inViewport = y + widget.getHeight() >= detailsScrollTop && y <= detailsScrollBottom;
			boolean desiredVisible = detailsScrollDesiredVisible.getOrDefault(widget, widget.visible);
			boolean desiredActive = detailsScrollDesiredActive.getOrDefault(widget, widget.active);
			widget.visible = desiredVisible && inViewport;
			widget.active = desiredActive && inViewport;
		}
	}

	@Override
	public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
		if (event != null && event.key() == GLFW.GLFW_KEY_ESCAPE && UiDropdown.isAnyMenuOpen()) {
			UiDropdown.closeAnyMenu();
			return true;
		}
		if (event != null && event.key() == GLFW.GLFW_KEY_ESCAPE && contextMenuOpen) {
			closeContextMenu();
			return true;
		}
		if (event != null && event.key() == GLFW.GLFW_KEY_ESCAPE && selected == null && isCreateDraftInProgress() && this.minecraft != null) {
			this.minecraft.setScreen(new CreateExitConfirmScreen(this));
			return true;
		}
		if (this.getFocused() instanceof EditBox && super.keyPressed(event)) {
			return true;
		}
		if (event != null && isCtrlHeld()) {
			if (event.key() == GLFW.GLFW_KEY_V) {
				if (tryPasteCoordsIntoCreateDraftFromClipboard()) {
					return true;
				}
				if (tryPasteCoordsIntoSelectedNormalFromClipboard()) {
					return true;
				}
				if (!isAnyTextInputFocused() && tryPasteImportFromClipboard()) {
					return true;
				}
			}
			if (!isAnyTextInputFocused()) {
				if (event.key() == GLFW.GLFW_KEY_A) {
					selectAllInScope();
					return true;
				}
				if (event.key() == GLFW.GLFW_KEY_X) {
					if (cutSelectionToClipboard()) {
						return true;
					}
				}
				if (event.key() == GLFW.GLFW_KEY_C) {
					if (copySelectionToClipboard()) {
						return true;
					}
				}
				if (event.key() == GLFW.GLFW_KEY_Z) {
					if (!undoRedoHeld) {
						undoRedoHeld = true;
						if (isShiftHeld()) {
							redo();
						} else {
							undo();
						}
					}
					return true;
				}
			}
		}
		if (super.keyPressed(event)) {
			return true;
		}
		if (event != null && event.key() == GLFW.GLFW_KEY_DELETE) {
			List<Waypoint> sel = !multiSelectedIds.isEmpty() ? getMultiSelectedWaypoints() : (selected != null ? List.of(selected) : List.of());
			deleteSelection(sel);
			return true;
		}
		return false;
	}

	@Override
	public boolean keyReleased(net.minecraft.client.input.KeyEvent event) {
		if (event != null) {
			int key = event.key();
			if (key == GLFW.GLFW_KEY_Z || key == GLFW.GLFW_KEY_LEFT_CONTROL || key == GLFW.GLFW_KEY_RIGHT_CONTROL) {
				undoRedoHeld = false;
			}
		}
		return super.keyReleased(event);
	}

	private boolean isCreateDraftInProgress() {
		if (selected != null || !createDraftTouched) {
			return false;
		}
		if (nameField != null && !nameField.getValue().isBlank()) {
			return true;
		}
		if (xField != null && !xField.getValue().isBlank()) {
			return true;
		}
		if (yField != null && !yField.getValue().isBlank()) {
			return true;
		}
		return zField != null && !zField.getValue().isBlank();
	}

	@Override
	public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float delta) {
		int tooltipMouseX = mouseX;
		int tooltipMouseY = mouseY;
		int mx = (int) Math.round(mouseX / screenScale);
		int my = (int) Math.round(mouseY / screenScale);
		lastScaledMouseX = mx;
		lastScaledMouseY = my;

		ModConfig cfg = wWaypointsClient.getConfig();
		boolean overlayOpen = contextMenuOpen || UiDropdown.isAnyMenuOpen();
		updateFoldAnimations();
		updateFolderToggleButtonState();

		guiGraphics.pose().pushMatrix();
		guiGraphics.pose().scale(screenScale, screenScale);
		int darkness = cfg != null ? Math.max(0, Math.min(100, cfg.menuBackgroundDarknessPercent)) : 60;
		int alpha = (int) Math.round((darkness / 100.0) * 255.0);
		guiGraphics.fill(0, 0, this.width, this.height, (alpha << 24));

		int panelRight = windowLeft + windowWidth;
		int panelBottom = windowTop + windowHeight;
		boolean openPosePushed = false;
		if (UiAnimations.all()) {
			UiAnimations.OpenProfile openProfile = UiAnimations.allOpenProfile();
			float openT = UiAnimations.progress(screenOpenAnimStartMs, openProfile.durationMs());
			if (openT < 1.0F) {
				float e = UiAnimations.ease(openT, openProfile.curve());
				float scale = openProfile.startScale() + (1.0F - openProfile.startScale()) * e + openProfile.overshoot() * (float)Math.sin(e * Math.PI);
				float settleY = (1.0F - e) * openProfile.slideUpPx();
				float cx = windowLeft + windowWidth / 2.0F;
				float cy = windowTop + windowHeight / 2.0F;
				guiGraphics.pose().pushMatrix();
				guiGraphics.pose().translate(cx, cy + settleY);
				guiGraphics.pose().scale(scale, scale);
				guiGraphics.pose().translate(-cx, -cy);
				openPosePushed = true;
			}
		}
		guiGraphics.fill(windowLeft - 4, windowTop - 4, panelRight + 4, panelBottom + 4, 0x55000000);
		guiGraphics.fill(windowLeft, windowTop, panelRight, panelBottom, 0xC0101010);
		guiGraphics.fill(windowLeft, windowTop, panelRight, windowTop + 24, 0x80202020);
		guiGraphics.drawCenteredString(this.font, this.title, windowLeft + windowWidth / 2, windowTop + 8, 0xFFFFFFFF);

		guiGraphics.fill(listLeft - 6, listTop - 10, listLeft + listWidth + 6, listTop + listHeight + 6, 0x2B000000);
		int detailsBgTop = Math.max(windowTop + 24, detailsTop);
		guiGraphics.fill(detailsLeft - 6, detailsBgTop, detailsLeft + detailsWidth + 6, panelBottom - 12, 0x2B000000);
		// Create mode subtle panel tint for quick mode recognition (kept extremely low opacity).
		if (selected == null && !isBulkEditActive()) {
			guiGraphics.fill(detailsLeft - 6, detailsBgTop, detailsLeft + detailsWidth + 6, panelBottom - 12, 0x081A6FB3);
		}

		renderCustomizeLayout(guiGraphics);

		if (multiSelectedIds.size() <= 1 || isBulkEditActive()) {
			renderHsvPicker(guiGraphics, mx, my);
		}

		java.util.Map<net.minecraft.client.gui.components.AbstractWidget, Boolean> prevDetailsVisible = new java.util.IdentityHashMap<>();
		for (net.minecraft.client.gui.components.AbstractWidget widget : detailsScrollWidgets) {
			prevDetailsVisible.put(widget, widget.visible);
			widget.visible = false;
		}
		int renderMx = draggingActive ? -99999 : mx;
		int renderMy = draggingActive ? -99999 : my;
		hideColorHexFieldFromWidgetPass();
		super.render(guiGraphics, renderMx, renderMy, delta);
		for (net.minecraft.client.gui.components.AbstractWidget widget : detailsScrollWidgets) {
			Boolean v = prevDetailsVisible.get(widget);
			widget.visible = v != null ? v : widget.visible;
		}
		renderFolderToggleIcon(guiGraphics);
		if (!overlayOpen) {
			renderHoverOutlines(guiGraphics, mx, my);
		}
		renderNamePlaceholder(guiGraphics);
		renderCreateCoordHints(guiGraphics);

		renderDetailsScrollWidgets(guiGraphics, mx, my, delta);
		renderExpandedColorPickerOverlay(guiGraphics);
		renderEyedropperButtonIcon(guiGraphics);
		renderOpenLabelEditorIcon(guiGraphics);

		renderList(guiGraphics, mx, my);
		renderDetailsScrollbar(guiGraphics);
		renderStatusToast(guiGraphics);

		String title = "wWaypoints";
		guiGraphics.drawString(this.font, Component.literal(title), listLeft, sectionTitleY, 0xFFEAEAEA, false);
		String crumb = navigationCrumbText();
		if (crumb != null && !crumb.isBlank()) {
			int x = listLeft + this.font.width(title) + 10;
			int maxW = Math.max(0, listWidth - (x - listLeft) - 4);
			if (maxW > 30) {
				guiGraphics.drawString(this.font, Component.literal(ellipsizeToWidth(crumb, maxW)), x, sectionTitleY, 0xFF8FA0B3, false);
			}
		}
		renderModeHint(guiGraphics);
		if (!overlayOpen) {
			renderCustomizeTooltips(guiGraphics, mx, my, tooltipMouseX, tooltipMouseY);
		}

		// Render any popups/menus last so nothing can overlap them.
		if (contextMenuOpen) {
			renderContextMenu(guiGraphics, mx, my);
		}
		UiDropdown.renderGlobalMenu(guiGraphics, mx, my);
		if (openPosePushed) {
			guiGraphics.pose().popMatrix();
		}
		guiGraphics.pose().popMatrix();
	}

	private void renderCustomizeLayout(GuiGraphics guiGraphics) {
		if (guiGraphics == null) {
			return;
		}
		EditCollection bulkCollection = currentBulkEditCollection();
		if (multiSelectedIds.size() > 1 && bulkCollection == null) {
			return;
		}
		renderEditCardChrome(guiGraphics);
		renderTopFieldLabels(guiGraphics);
	}

	private void renderEditCardChrome(GuiGraphics guiGraphics) {
		int cardPad = 10;
		if (nameField != null && nameField.visible) {
			int top = Math.max(detailsTop + 20, nameField.getY() - this.font.lineHeight - 10);
			int bottom = (folderEditorActive() || commonBulkFieldsEditorActive()) ? folderNamePanelBottom() : nameField.getY() + nameField.getHeight() + 12;
			UiStyle.drawPanelContainer(guiGraphics, detailsLeft, top, detailsWidth, Math.max(1, bottom - top));
		}
		if (detailsScrollWidth <= 0 || detailsScrollBottom <= detailsScrollTop) {
			return;
		}
		boolean folderEditor = folderEditorActive();
		boolean commonBulkEditor = commonBulkFieldsEditorActive();
		int colGap = 10;
		int cardW = Math.max(120, (detailsScrollWidth - colGap) / 2);
		int labelCardX = detailsScrollLeft;
		int blockCardX = detailsScrollLeft + cardW + colGap;
		int cardTop = detailsScrollTop;
		boolean wideEditor = wideCollectionEditorActive();
		int normalCardBottom = propertiesPanelTop - 10;
		int groupCardBottom = lockedToggleRow != null && lockedToggleRow.visible ? propertiesPanelTop - 10 : detailsScrollBottom;
		int cardBottom = wideEditor ? groupCardBottom : normalCardBottom;
		int cardH = Math.max(120, Math.min(detailsScrollBottom - cardTop, cardBottom - cardTop));
		if (folderEditor || commonBulkEditor) {
			// Folder editing only uses the Name/color panel plus Advanced.
		} else if (wideEditor) {
			UiStyle.drawPanelContainer(guiGraphics, labelCardX, cardTop, detailsScrollWidth, cardH);
		} else {
			UiStyle.drawPanelContainer(guiGraphics, labelCardX, cardTop, cardW, cardH);
			UiStyle.drawPanelContainer(guiGraphics, blockCardX, cardTop, Math.max(1, detailsScrollWidth - cardW - colGap), cardH);
		}
		if (lockedToggleRow != null && lockedToggleRow.visible) {
			int advTop = advancedPanelTop();
			int advBottom = lockedToggleRow.getY() + lockedToggleRow.getHeight();
			if (groupCollapseDistanceSlider != null && groupCollapseDistanceSlider.visible) {
				advBottom = Math.max(advBottom, groupCollapseDistanceSlider.getY() + groupCollapseDistanceSlider.getHeight());
			}
			int advH = Math.max(70, advBottom + cardPad - advTop);
			UiStyle.drawPanelContainer(guiGraphics, detailsScrollLeft, advTop, detailsScrollWidth, advH);
			guiGraphics.drawString(this.font, Component.literal("Advanced").withStyle(net.minecraft.network.chat.Style.EMPTY.withBold(true)), detailsScrollLeft + cardPad, advTop + 8, UiTheme.TEXT, false);
		}
	}

	private void renderTopFieldLabels(GuiGraphics guiGraphics) {
		if (nameField == null || !nameField.visible) {
			return;
		}
		int labelY = nameField.getY() - this.font.lineHeight - 3;
		guiGraphics.drawString(this.font, Component.literal("Name"), nameField.getX(), labelY, UiTheme.TEXT_SUBTLE, false);
		if (xField != null && xField.visible) {
			guiGraphics.drawString(this.font, Component.literal("X"), xField.getX(), labelY, UiTheme.TEXT_SUBTLE, false);
		}
		if (yField != null && yField.visible) {
			guiGraphics.drawString(this.font, Component.literal("Y"), yField.getX(), labelY, UiTheme.TEXT_SUBTLE, false);
		}
		if (zField != null && zField.visible) {
			guiGraphics.drawString(this.font, Component.literal("Z"), zField.getX(), labelY, UiTheme.TEXT_SUBTLE, false);
		}
	}

	private void renderFolderToggleIcon(GuiGraphics guiGraphics) {
		if (guiGraphics == null || folderToggleButton == null || !folderToggleButton.visible) {
			return;
		}
		int x = folderToggleButton.getX();
		int y = folderToggleButton.getY();
		int w = folderToggleButton.getWidth();
		int h = folderToggleButton.getHeight();
		boolean enabled = folderToggleButton.active;
		if (!isRootScope() && isFolderScopeWithGroups()) {
			String glyph = isFolderToggleOpen() ? "v" : ">";
			int textX = x + (w - this.font.width(glyph)) / 2;
			int textY = y + (h - this.font.lineHeight) / 2 + 1;
			guiGraphics.drawString(this.font, Component.literal(glyph), textX, textY, enabled ? 0xFFE6E6E6 : 0xFF8A8A8A, false);
			return;
		}
		Identifier icon = folderToggleIconTexture();
		int iconW = Math.max(1, Math.min(16, w - 8));
		int iconH = Math.max(1, Math.min(16, h - 8));
		int iconX = x + (w - iconW) / 2;
		int iconY = y + (h - iconH) / 2;
		blitTintedScaledFolderIcon(guiGraphics, icon, iconX, iconY, iconW, iconH, enabled ? 0xFFFFFFFF : 0xFF8A8A8A);
	}

	private void renderHoverOutlines(GuiGraphics guiGraphics, int mouseX, int mouseY) {
		if (guiGraphics == null) {
			return;
		}
		int thickness = screenScale < 1.0f ? Math.max(1, (int) Math.ceil(1.0f / screenScale)) : 1;
		if (draggingActive && isBackDropTarget(mouseX, mouseY) && backButton != null) {
			renderThickOutline(guiGraphics, backButton.getX() - 1, backButton.getY() - 1, backButton.getWidth() + 2, backButton.getHeight() + 2, UiTheme.ACCENT, thickness);
		}
		if (draggingActive) {
			if (isDragEligibleForDimensionDrop() && isDragOverDimensionButton(mouseX, mouseY) && dimensionButton != null) {
				renderThickOutline(guiGraphics, dimensionButton.getX() - 1, dimensionButton.getY() - 1, dimensionButton.getWidth() + 2, dimensionButton.getHeight() + 2, UiTheme.ACCENT, thickness);
			}
			return;
		}
		for (var child : this.children()) {
			if (!(child instanceof AbstractWidget widget)) {
				continue;
			}
			if (!widget.visible || !widget.active) {
				continue;
			}
			if (!widget.isMouseOver(mouseX, mouseY)) {
				continue;
			}
			// Row widgets already render their own hover/pressed background; avoid extra outlines that
			// make the panel feel like a stack of detached boxes.
			if (widget instanceof ToggleRowWidget
				|| widget instanceof SectionHeaderWidget
				|| widget instanceof SpacerWidget
				|| widget instanceof IconPickerRowWidget
				|| widget == labelTypeDropdown
				|| widget == outlineThicknessSlider
				|| widget == iconScaleSlider
				|| widget == groupCollapseDistanceSlider
			) {
				continue;
			}
			renderThickOutline(guiGraphics, widget.getX() - 1, widget.getY() - 1, widget.getWidth() + 2, widget.getHeight() + 2, UiTheme.ACCENT_DIM, thickness);
		}
	}

	private static void renderThickOutline(GuiGraphics guiGraphics, int x, int y, int w, int h, int color, int thickness) {
		if (guiGraphics == null || w <= 0 || h <= 0) {
			return;
		}
		int t = Math.max(1, thickness);
		int x2 = x + w;
		int y2 = y + h;
		guiGraphics.fill(x, y, x2, Math.min(y2, y + t), color);
		guiGraphics.fill(x, Math.max(y, y2 - t), x2, y2, color);
		guiGraphics.fill(x, y, Math.min(x2, x + t), y2, color);
		guiGraphics.fill(Math.max(x, x2 - t), y, x2, y2, color);
	}

	private void renderDetailsScrollWidgets(GuiGraphics guiGraphics, int mouseX, int mouseY, float delta) {
		if (detailsScrollWidgets.isEmpty() || detailsScrollWidth <= 0 || detailsScrollBottom <= detailsScrollTop) {
			return;
		}
		int clipLeft = detailsScrollLeft;
		int clipTop = detailsScrollTop;
		int clipRight = detailsScrollLeft + Math.max(0, detailsScrollWidth);
		int clipBottom = detailsScrollBottom;
		guiGraphics.enableScissor(sc(clipLeft), sc(clipTop), scCeil(clipRight), scCeil(clipBottom));
		renderDetailsRowDividers(guiGraphics);
		renderIconPreviewBox(guiGraphics);
		renderAdvancedCollapseDistanceRow(guiGraphics, mouseX, mouseY);
		for (net.minecraft.client.gui.components.AbstractWidget widget : detailsScrollWidgets) {
			if (widget != null && widget.visible) {
				widget.render(guiGraphics, mouseX, mouseY, delta);
			}
		}
		guiGraphics.disableScissor();
	}

	private void renderIconPreviewBox(GuiGraphics guiGraphics) {
		if (guiGraphics == null) {
			return;
		}
		AbstractWidget anchor = null;
		IconElement.Source source = currentQuickIconSource();
		boolean multipleIconTypes = bulkHasMultipleIconTypes();
		if (multipleIconTypes && initialIconPreviewAnchor != null && initialIconPreviewAnchor.visible) {
			anchor = initialIconPreviewAnchor;
		} else if (source == IconElement.Source.BLOCK && blockIconDropdown != null && blockIconDropdown.visible) {
			anchor = blockIconDropdown;
		} else if (source == IconElement.Source.CUSTOM && customIconDropdown != null && customIconDropdown.visible) {
			anchor = customIconDropdown;
		} else if (source == IconElement.Source.FIRST_LETTER && initialIconPreviewAnchor != null && initialIconPreviewAnchor.visible) {
			anchor = initialIconPreviewAnchor;
		}
		if (anchor == null) {
			return;
		}
		int x = detailsScrollLeft + 14;
		int y = anchor.getY();
		int h = anchor.getHeight();
		int w = h;
		guiGraphics.fill(x, y, x + w, y + h, 0x32101010);
		guiGraphics.renderOutline(x, y, w, h, 0x45FFFFFF);
		if (multipleIconTypes) {
			renderBulkMixedIconPreview(guiGraphics, x, y, w, h);
		} else if (source == IconElement.Source.BLOCK) {
			ItemStack stack = WaypointIcons.stack(currentBlockIconId());
			if (stack != null && !stack.isEmpty()) {
				try {
					guiGraphics.renderItem(stack, x + Math.max(0, (w - 16) / 2), y + Math.max(0, (h - 16) / 2));
				} catch (Exception ignored) {
				}
			}
		} else if (source == IconElement.Source.CUSTOM) {
			renderCustomIconPreview(guiGraphics, currentCustomIconPreviewFile(), x + 2, y + 2, Math.max(1, w - 4), Math.max(1, h - 4));
		} else {
			String initial = currentInitialPreviewText();
			int textW = this.font.width(initial);
			int textX = x + Math.max(0, (w - textW) / 2);
			int textY = y + Math.max(0, (h - this.font.lineHeight) / 2);
			guiGraphics.drawString(this.font, Component.literal(initial), textX, textY, 0xFFFFFFFF, false);
		}
	}

	private void renderBulkMixedIconPreview(GuiGraphics guiGraphics, int x, int y, int w, int h) {
		Waypoint waypoint = currentBulkIconPreviewWaypoint();
		if (waypoint == null) {
			return;
		}
		IconElement icon = effectiveIconElement(waypoint);
		IconElement.Source source = icon != null && icon.source != null ? icon.source : IconElement.Source.FIRST_LETTER;
		if (source == IconElement.Source.BLOCK) {
			String iconId = blockPreviewIconIdForWaypoint(waypoint, icon);
			ItemStack stack = WaypointIcons.stack(iconId);
			if (stack != null && !stack.isEmpty()) {
				try {
					guiGraphics.renderItem(stack, x + Math.max(0, (w - 16) / 2), y + Math.max(0, (h - 16) / 2));
				} catch (Exception ignored) {
				}
			}
			return;
		}
		if (source == IconElement.Source.CUSTOM) {
			String filename = icon != null && icon.customIconFile != null ? icon.customIconFile : "";
			renderCustomIconPreview(guiGraphics, filename, x + 2, y + 2, Math.max(1, w - 4), Math.max(1, h - 4));
			return;
		}
		String initial = initialForWaypoint(waypoint);
		int textW = this.font.width(initial);
		int textX = x + Math.max(0, (w - textW) / 2);
		int textY = y + Math.max(0, (h - this.font.lineHeight) / 2);
		guiGraphics.drawString(this.font, Component.literal(initial), textX, textY, 0xFFFFFFFF, false);
	}

	private String blockPreviewIconIdForWaypoint(Waypoint waypoint, IconElement icon) {
		String iconId = icon != null ? icon.iconId : null;
		if (iconId == null || iconId.isBlank() || isDefaultIconId(iconId)) {
			String worldBlock = currentWorldBlockIconId(waypoint);
			if (worldBlock != null && !worldBlock.isBlank()) {
				return worldBlock;
			}
			String remembered = rememberedBlockIconId(waypoint);
			if (remembered != null && !remembered.isBlank()) {
				return remembered;
			}
			return DEFAULT_BLOCK_ICON_ID;
		}
		return iconId != null && !iconId.isBlank() ? iconId : DEFAULT_BLOCK_ICON_ID;
	}

	private void renderCustomIconPreview(GuiGraphics guiGraphics, String filename, int x, int y, int boxW, int boxH) {
		Identifier tex = CustomIcons.resolve(filename);
		if (tex == null || boxW <= 0 || boxH <= 0) {
			guiGraphics.drawCenteredString(this.font, Component.literal("?"), x + boxW / 2, y + Math.max(0, (boxH - this.font.lineHeight) / 2), 0xFFFF8080);
			return;
		}
		int[] dims = CustomIcons.pixelSize(filename);
		int texW = dims != null ? dims[0] : boxW;
		int texH = dims != null ? dims[1] : boxH;
		float fit = Math.min(boxW / (float) Math.max(1, texW), boxH / (float) Math.max(1, texH));
		int drawW = Math.max(1, Math.round(texW * fit));
		int drawH = Math.max(1, Math.round(texH * fit));
		int drawX = x + Math.max(0, (boxW - drawW) / 2);
		int drawY = y + Math.max(0, (boxH - drawH) / 2);
		guiGraphics.blit(RenderPipelines.GUI_TEXTURED, tex, drawX, drawY, 0.0F, 0.0F, drawW, drawH, texW, texH, texW, texH);
	}

	private String currentInitialPreviewText() {
		Waypoint bulkWaypoint = currentBulkIconPreviewWaypoint();
		if (bulkWaypoint != null) {
			return initialForWaypoint(bulkWaypoint);
		}
		Waypoint waypoint = singleDisplayedStyleTarget();
		if (waypoint != null) {
			return initialForWaypoint(waypoint);
		}
		String name = nameField != null ? nameField.getValue() : null;
		if (name == null || name.isBlank()) {
			return "W";
		}
		String trimmed = name.trim();
		return trimmed.isEmpty() ? "W" : trimmed.substring(0, 1).toUpperCase(Locale.ROOT);
	}

	private void renderAdvancedCollapseDistanceRow(GuiGraphics guiGraphics, int mouseX, int mouseY) {
		if (guiGraphics == null || groupCollapseDistanceSlider == null || !groupCollapseDistanceSlider.visible) {
			return;
		}
		int rowX = detailsScrollLeft + 10;
		int rowW = Math.max(0, detailsScrollWidth - 20);
		int rowY = groupCollapseDistanceSlider.getY();
		int rowH = groupCollapseDistanceSlider.getHeight();
		if (rowW <= 0 || rowH <= 0) {
			return;
		}
		boolean hovered = mouseX >= rowX && mouseX <= rowX + rowW && mouseY >= rowY && mouseY <= rowY + rowH;
		UiStyle.drawRowBackground(guiGraphics, rowX, rowY, rowW, rowH, hovered, false, groupCollapseDistanceSlider.active);
		int iconSize = 16;
		int iconX = rowX + 10;
		int iconY = rowY + Math.max(0, (rowH - iconSize) / 2) - 1;
		blitTintedScaledIcon(guiGraphics, COLLAPSE_ICON_TEX, iconX, iconY, iconSize, iconSize, 32, groupCollapseDistanceSlider.active ? 0xFF9AA0A8 : 0xFF6C727A);
		Component label = groupCollapseDistanceSlider.active
			? Component.literal("Collapse Distance")
			: Component.literal("Collapse Distance").withStyle(ChatFormatting.GRAY);
		int textX = iconX + iconSize + 7;
		int textY = rowY + Math.max(0, (rowH - this.font.lineHeight) / 2) - 1;
		int maxTextW = Math.max(0, groupCollapseDistanceSlider.getX() - textX - 8);
		if (this.font.width(label) <= maxTextW) {
			guiGraphics.drawString(this.font, label, textX, textY, 0xFFFFFFFF, false);
		} else if (maxTextW > this.font.width("...")) {
			String s = this.font.plainSubstrByWidth(label.getString(), maxTextW - this.font.width("...")) + "...";
			guiGraphics.drawString(this.font, Component.literal(s), textX, textY, 0xFFFFFFFF, false);
		}
	}

	private void renderEyedropperButtonIcon(GuiGraphics guiGraphics) {
		if (guiGraphics == null || colorEyedropperButton == null || !colorEyedropperButton.visible) {
			return;
		}
		int size = Math.min(16, Math.max(10, Math.min(colorEyedropperButton.getWidth() - 4, colorEyedropperButton.getHeight() - 4)));
		int x = colorEyedropperButton.getX() + Math.max(0, (colorEyedropperButton.getWidth() - size) / 2);
		int y = colorEyedropperButton.getY() + Math.max(0, (colorEyedropperButton.getHeight() - size) / 2);
		blitTintedScaledIcon(guiGraphics, EYEDROPPER_ICON_TEX, x, y, size, size, 16, colorEyedropperButton.active ? 0xFFFFFFFF : 0xFF777777);
	}

	private void renderOpenLabelEditorIcon(GuiGraphics guiGraphics) {
		if (guiGraphics == null || labelCustomizeButton == null || !labelCustomizeButton.visible) {
			return;
		}
		String label = "Open Label Editor";
		int size = 16;
		int gap = 6;
		int textW = this.font.width(label);
		int groupW = size + gap + textW;
		int x = labelCustomizeButton.getX() + Math.max(0, (labelCustomizeButton.getWidth() - groupW) / 2);
		int y = labelCustomizeButton.getY() + Math.max(0, (labelCustomizeButton.getHeight() - size) / 2);
		int color = labelCustomizeButton.active ? 0xFFFFFFFF : 0xFF777777;
		blitTintedScaledIcon(guiGraphics, OPEN_MENU_ICON_TEX, x, y, size, size, 16, color);
		int textY = labelCustomizeButton.getY() + Math.max(0, (labelCustomizeButton.getHeight() - this.font.lineHeight) / 2) + 1;
		guiGraphics.drawString(this.font, Component.literal(label), x + size + gap, textY, color, false);
	}

	private static final int QUICK_COLOR_SWATCH_COUNT = 9;

	private int quickColorSwatchRgb(int index) {
		return WaypointColors.presetRgb(folderEditorActive(), index);
	}

	private boolean handleColorSwatchClick(double mouseX, double mouseY, boolean doubleClick) {
		if (hsvSquareSize <= 0 || colorEyedropperButton == null || !colorEyedropperButton.visible || isCurrentEditLocked()) {
			return false;
		}
		int size = colorSwatchSize();
		int gap = 5;
		int y = hsvSquareY;
		for (int i = 0; i < QUICK_COLOR_SWATCH_COUNT; i++) {
			int x = hsvSquareX + i * (size + gap);
			if (isMouseOverRect(mouseX, mouseY, x, y, size, size)) {
				if (doubleClick) {
					openColorPresetEditor(i);
					return true;
				}
				float[] hsv = ColorUtil.rgbToHsv(quickColorSwatchRgb(i));
				setCurrentHsv(hsv[0], hsv[1], hsv[2], selected != null || isBulkEditActive());
				if (selected == null && !isBulkEditActive()) {
					createDraftTouched = true;
				}
				updateActionButtons();
				return true;
			}
		}
		return false;
	}

	private void openColorPresetEditor(int index) {
		colorPresetEditMode = true;
		colorPresetEditFolder = folderEditorActive();
		colorPresetEditIndex = index;
		colorPresetEditReturnHueDeg = currentHueDeg;
		colorPresetEditReturnSaturation = currentSaturation;
		colorPresetEditReturnValue = currentValue;
		openExpandedColorPicker();
		float[] hsv = ColorUtil.rgbToHsv(WaypointColors.presetRgb(colorPresetEditFolder, colorPresetEditIndex));
		setCurrentHsv(hsv[0], hsv[1], hsv[2], false);
		if (colorHexField != null) {
			syncHexFieldToCurrentColor();
			setFocused(colorHexField);
			colorHexField.setFocused(true);
			colorHexField.setHighlightPos(0);
			colorHexField.setCursorPosition(colorHexField.getValue().length());
		}
	}

	private void openExpandedColorPicker() {
		colorPickerExpanded = true;
		colorPickerClosing = false;
		colorPickerAnimStartedAtMs = UiAnimations.all() ? System.currentTimeMillis() : 0L;
	}

	private void closeExpandedColorPicker() {
		if (!colorPickerExpanded) {
			return;
		}
		hsvDragSv = false;
		hsvDragHue = false;
		hideAndUnfocusColorHexField();
		if (UiAnimations.all()) {
			colorPickerClosing = true;
			colorPickerAnimStartedAtMs = System.currentTimeMillis();
		} else {
			colorPickerExpanded = false;
			colorPickerClosing = false;
			colorPickerAnimStartedAtMs = 0L;
		}
	}

	private float colorPickerVisualProgress() {
		if (!colorPickerExpanded) {
			return 0.0F;
		}
		if (!UiAnimations.all()) {
			return 1.0F;
		}
		float t = UiAnimations.progress(colorPickerAnimStartedAtMs, 145L);
		float eased = UiAnimations.easeOutCubic(t);
		if (colorPickerClosing) {
			eased = 1.0F - eased;
			if (t >= 1.0F) {
				colorPickerExpanded = false;
				colorPickerClosing = false;
				colorPickerAnimStartedAtMs = 0L;
				hideAndUnfocusColorHexField();
				return 0.0F;
			}
		}
		return Mth.clamp(eased, 0.0F, 1.0F);
	}

	private void closeColorPresetEditor() {
		if (!colorPresetEditMode) {
			return;
		}
		colorPresetEditMode = false;
		colorPresetEditIndex = -1;
		restoreCurrentColorFromEditTarget();
		syncHexFieldToCurrentColor();
	}

	private void updateColorPresetEditRgb(int rgb) {
		if (!colorPresetEditMode || colorPresetEditIndex < 0) {
			return;
		}
		WaypointColors.setPresetRgb(colorPresetEditFolder, colorPresetEditIndex, rgb);
		float[] hsv = ColorUtil.rgbToHsv(rgb);
		setCurrentHsv(hsv[0], hsv[1], hsv[2], false);
		syncHexFieldToCurrentColor();
	}

	private void updateColorPresetEditHsv(float hueDeg, float saturation, float value) {
		int rgb = ColorUtil.hsvToRgb(hueDeg, Mth.clamp(saturation, 0.0f, 1.0f), Mth.clamp(value, 0.0f, 1.0f)) & 0xFFFFFF;
		updateColorPresetEditRgb(rgb);
	}

	private void updateColorPresetHsvFromSquare(double mouseX, double mouseY) {
		int pickerY = expandedColorPickerY();
		int size = expandedColorPickerSquareSize();
		float saturation = (float) ((mouseX - expandedColorPickerX()) / Math.max(1.0, size));
		float value = 1.0f - (float) ((mouseY - pickerY) / Math.max(1.0, size));
		updateColorPresetEditHsv(currentHueDeg, saturation, value);
	}

	private void updateColorPresetHueFromSlider(double mouseY) {
		int pickerY = expandedColorPickerY();
		float t = (float) ((mouseY - pickerY) / Math.max(1.0, expandedColorPickerSquareSize()));
		updateColorPresetEditHsv(Mth.clamp(t, 0.0f, 1.0f) * 360.0f, currentSaturation, currentValue);
	}

	private boolean colorPresetEditCanReset() {
		return colorPresetEditMode
			&& colorPresetEditIndex >= 0
			&& !WaypointColors.presetMatchesDefault(colorPresetEditFolder, colorPresetEditIndex);
	}

	private void resetColorPresetEditSlot() {
		if (!colorPresetEditMode || colorPresetEditIndex < 0 || !colorPresetEditCanReset()) {
			return;
		}
		int rgb = WaypointColors.defaultPresetRgb(colorPresetEditFolder, colorPresetEditIndex);
		updateColorPresetEditRgb(rgb);
	}

	private void restoreCurrentColorFromEditTarget() {
		Waypoint anchor = currentEditAnchor();
		if (anchor != null) {
			setCurrentHsv(anchor.getHueDeg(), anchor.getSaturation(), anchor.getValue(), false);
			return;
		}
		setCurrentHsv(colorPresetEditReturnHueDeg, colorPresetEditReturnSaturation, colorPresetEditReturnValue, false);
	}

	private void renderColorSwatches(GuiGraphics guiGraphics) {
		if (guiGraphics == null || hsvSquareSize <= 0 || colorEyedropperButton == null || !colorEyedropperButton.visible) {
			return;
		}
		int size = colorSwatchSize();
		int gap = 5;
		for (int i = 0; i < QUICK_COLOR_SWATCH_COUNT; i++) {
			int x = hsvSquareX + i * (size + gap);
			int y = hsvSquareY;
			int rgb = quickColorSwatchRgb(i);
			boolean locked = isCurrentEditLocked();
			int fill = locked ? (0xFF000000 | desaturatedGray(rgb)) : (0xFF000000 | rgb);
			guiGraphics.fill(x, y, x + size, y + size, fill);
			boolean selected = Math.abs((currentColorRgb & 0xFFFFFF) - rgb) < 2;
			int border = selected ? (rgb == 0xFFFFFF ? 0xFF000000 : 0xFFFFFFFF) : 0x55FFFFFF;
			if (locked) {
				border = 0x44555555;
			}
			if (selected && rgb == 0xFFFFFF && !locked) {
				renderThickOutline(guiGraphics, x - 1, y - 1, size + 2, size + 2, 0xFFFFFFFF, 2);
				renderThickOutline(guiGraphics, x + 1, y + 1, size - 2, size - 2, 0xFF000000, 1);
			} else {
				int t = selected ? 2 : 1;
				renderThickOutline(guiGraphics, x, y, size, size, border, t);
			}
		}
		if (colorEyedropperButton != null) {
			colorEyedropperButton.setX(hsvSquareX + QUICK_COLOR_SWATCH_COUNT * (size + gap) + 2);
			colorEyedropperButton.setY(hsvSquareY);
			colorEyedropperButton.setWidth(size);
			colorEyedropperButton.setHeight(size);
			colorEyedropperButton.setMessage(Component.empty());
			int indicatorX = colorEyedropperButton.getX() + size + 3;
			boolean wideEditor = wideCollectionEditorActive();
			int indicatorW = wideEditor ? Math.max(size + 12, size * 2) : Math.max(7, size / 3);
			int indicatorH = wideEditor ? size : size + 4;
			int indicatorY = wideEditor ? hsvSquareY : hsvSquareY - 2;
			int indicatorColor = isCurrentEditLocked() ? desaturatedGray(currentColorRgb & 0xFFFFFF) : (currentColorRgb & 0xFFFFFF);
			guiGraphics.fill(indicatorX, indicatorY, indicatorX + indicatorW, indicatorY + indicatorH, 0xFF000000 | indicatorColor);
			guiGraphics.renderOutline(indicatorX, indicatorY, indicatorW, indicatorH, 0x77FFFFFF);
		}
	}

	private static int desaturatedGray(int rgb) {
		int r = (rgb >> 16) & 0xFF;
		int g = (rgb >> 8) & 0xFF;
		int b = rgb & 0xFF;
		int lum = Math.round(r * 0.299f + g * 0.587f + b * 0.114f);
		lum = Mth.clamp(lum, 36, 205);
		return (lum << 16) | (lum << 8) | lum;
	}

	private boolean isCurrentColorQuickSwatch() {
		int rgb = currentColorRgb & 0xFFFFFF;
		for (int i = 0; i < QUICK_COLOR_SWATCH_COUNT; i++) {
			if (Math.abs(quickColorSwatchRgb(i) - rgb) < 2) {
				return true;
			}
		}
		return false;
	}

	private int colorSwatchSize() {
		int available = wideCollectionEditorActive()
			? Math.max(0, detailsScrollWidth - 64)
			: (labelHeaderWidget != null ? Math.max(0, labelHeaderWidget.getWidth() - 64) : 220);
		if (wideCollectionEditorActive()) {
			return Math.max(22, Math.min(30, (available - 8 * 6) / 11));
		}
		return Math.max(18, Math.min(26, (available - 8 * 5) / 9));
	}

	private int colorSwatchStripWidth() {
		int size = colorSwatchSize();
		int gap = 5;
		int buttonW = size;
		int indicatorW = Math.max(7, size / 3);
		return QUICK_COLOR_SWATCH_COUNT * size + (QUICK_COLOR_SWATCH_COUNT - 1) * gap + 2 + buttonW + 3 + indicatorW;
	}

	private void renderDetailsRowDividers(GuiGraphics guiGraphics) {
		if (guiGraphics == null || detailsScrollWidth <= 0) {
			return;
		}
		// Draw subtle 1px dividers between visible rows. Row widgets do their own backgrounds.
		for (net.minecraft.client.gui.components.AbstractWidget widget : detailsScrollWidgets) {
			if (widget == null || !widget.visible) {
				continue;
			}
			if (widget instanceof SpacerWidget || widget instanceof SectionHeaderWidget || widget instanceof CaptionWidget
				|| widget == lockedToggleRow || widget == openClumpToggleButton || widget == groupCollapseDistanceSlider) {
				continue;
			}
			int x = widget.getX();
			int y = widget.getY();
			int w = widget.getWidth();
			int h = widget.getHeight();
			if (w <= 0 || h <= 0) {
				continue;
			}
			UiStyle.drawRowDivider(guiGraphics, x + 1, y + h - 1, w - 2);
		}
	}

	private void renderCreateCoordHints(GuiGraphics guiGraphics) {
		if (guiGraphics == null || this.font == null || selected != null || !createHintsActive) {
			return;
		}
		if (xField == null || yField == null || zField == null || !xField.visible) {
			return;
		}
		renderCenteredHint(guiGraphics, xField, createHintX);
		renderCenteredHint(guiGraphics, yField, createHintY);
		renderCenteredHint(guiGraphics, zField, createHintZ);
	}

	private void renderCenteredHint(GuiGraphics guiGraphics, EditBox field, String hint) {
		if (guiGraphics == null || this.font == null || field == null || hint == null || hint.isBlank()) {
			return;
		}
		String v = field.getValue();
		if (v != null && !v.isBlank()) {
			return;
		}
		int innerX = field.getX() + (field.isBordered() ? 4 : 0);
		int innerW = field.getInnerWidth();
		int x = innerX + Math.max(0, (innerW - this.font.width(hint)) / 2);
		int y = field.isBordered() ? field.getY() + (field.getHeight() - 8) / 2 : field.getY();
		guiGraphics.drawString(this.font, Component.literal(hint), x, y, HINT_TEXT_RGB, false);
	}

	private void renderStatusToast(GuiGraphics guiGraphics) {
		if (statusToastText == null || statusToastText.isBlank()) {
			return;
		}
		long now = System.currentTimeMillis();
		if (now > statusToastUntilMs) {
			statusToastText = null;
			return;
		}
		int w = this.font.width(statusToastText) + 10;
		int h = 14;

		int x0 = windowLeft + 8;
		int y0 = windowTop + 26;
		if (clearUnlockedButton != null && clearUnlockedButton.visible) {
			x0 = clearUnlockedButton.getX() + (clearUnlockedButton.getWidth() - w) / 2;
			y0 = clearUnlockedButton.getY() - h - 6;
		}

		int minX = windowLeft + 8;
		int maxX = windowLeft + windowWidth - 8 - w;
		int minY = windowTop + 8;
		int maxY = windowTop + windowHeight - 8 - h;
		x0 = Mth.clamp(x0, minX, Math.max(minX, maxX));
		y0 = Mth.clamp(y0, minY, Math.max(minY, maxY));

		guiGraphics.fill(x0, y0, x0 + w, y0 + h, 0x80202020);
		guiGraphics.drawString(this.font, Component.literal(statusToastText), x0 + 5, y0 + 3, 0xFFBFC7D0, false);
	}

	private void renderCustomizeTooltips(GuiGraphics guiGraphics, int mouseX, int mouseY, int tooltipMouseX, int tooltipMouseY) {
		if (guiGraphics == null) {
			return;
		}
		if (backButton != null && backButton.visible && backButton.isMouseOver(mouseX, mouseY)) {
			String label = (draggingActive && isBackDropTarget(mouseX, mouseY)) ? "Move back" : "Back";
			guiGraphics.setTooltipForNextFrame(Component.literal(label), tooltipMouseX, tooltipMouseY);
			return;
		}
		if (folderToggleButton != null && folderToggleButton.visible && folderToggleButton.isMouseOver(mouseX, mouseY)) {
			String label = folderToggleButton.active
				? (isFolderToggleOpen() ? "Close all" : "Open all")
				: "Search is active";
			guiGraphics.setTooltipForNextFrame(Component.literal(label), tooltipMouseX, tooltipMouseY);
			return;
		}
		if (selected != null && isCurrentEditLocked() && (multiSelectedIds.size() <= 1 || isBulkEditActive())) {
			for (AbstractWidget widget : detailsScrollWidgets) {
				if (widget == null || !widget.visible || widget.active) {
					continue;
				}
				if (widget == createButton || widget == deleteButton) {
					continue;
				}
				if (widget.isMouseOver(mouseX, mouseY)) {
					guiGraphics.setTooltipForNextFrame(lockedEditTooltip(), tooltipMouseX, tooltipMouseY);
					return;
				}
			}
			if (isMouseOverHsvSquare(mouseX, mouseY) || isMouseOverHsvHue(mouseX, mouseY)
				|| isMouseOverOutlineOpacityHeader(mouseX, mouseY) || isMouseOverFillOpacityHeader(mouseX, mouseY)) {
				guiGraphics.setTooltipForNextFrame(lockedEditTooltip(), tooltipMouseX, tooltipMouseY);
				return;
			}
		}
		if (iconButton != null && iconButton.visible && iconButton.isHovered()) {
			guiGraphics.setTooltipForNextFrame(Component.literal("Choose which block icon to render."), tooltipMouseX, tooltipMouseY);
			return;
		}
		if (showDistanceRow != null && showDistanceRow.visible && showDistanceRow.isHovered()) {
			guiGraphics.setTooltipForNextFrame(Component.literal("Show Distance: shows compact distance below labels (e.g. \"1.0K\")."), tooltipMouseX, tooltipMouseY);
			return;
		}
		if (throughWallsRow != null && throughWallsRow.visible && throughWallsRow.isHovered()) {
			guiGraphics.setTooltipForNextFrame(Component.literal("Render Through Walls: when ON, this waypoint renders through walls."), tooltipMouseX, tooltipMouseY);
			return;
		}
		if (labelTypeDropdown != null && labelTypeDropdown.visible && labelTypeDropdown.isHovered()) {
			guiGraphics.setTooltipForNextFrame(Component.literal("Label Type: Initial, Text, or Icon."), tooltipMouseX, tooltipMouseY);
			return;
		}
		for (AbstractWidget widget : detailsScrollWidgets) {
			if (widget == null || !widget.visible) {
				continue;
			}
			if (!widget.isMouseOver(mouseX, mouseY)) {
				continue;
			}
			if (widget instanceof AbstractSliderButton || widget instanceof UiRangeSlider) {
				guiGraphics.setTooltipForNextFrame(SLIDER_RIGHT_CLICK_HINT, tooltipMouseX, tooltipMouseY);
				return;
			}
		}
	}

	private static boolean isMouseOverRect(double mouseX, double mouseY, int x, int y, int w, int h) {
		return w > 0 && h > 0 && mouseX >= x && mouseX <= (x + w) && mouseY >= y && mouseY <= (y + h);
	}

	private static final class SpacerWidget extends AbstractWidget {
		private SpacerWidget(int x, int y, int w, int h) {
			super(x, y, w, h, Component.empty());
			this.active = false;
		}

		@Override
		protected void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
		}

		@Override
		protected void updateWidgetNarration(net.minecraft.client.gui.narration.NarrationElementOutput narrationElementOutput) {
		}
	}

	private final class CaptionWidget extends AbstractWidget {
		private String text;

		private CaptionWidget(int x, int y, int w, int h, String text) {
			super(x, y, w, h, Component.empty());
			this.text = text != null ? text : "";
			this.active = false;
		}

		private void setText(String text) {
			this.text = text != null ? text : "";
		}

		@Override
		protected void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
			if (guiGraphics == null || text.isBlank()) {
				return;
			}
			guiGraphics.drawString(WaypointListScreen.this.font, Component.literal(text), getX(), getY(), UiTheme.TEXT_SUBTLE, false);
		}

		@Override
		protected void updateWidgetNarration(net.minecraft.client.gui.narration.NarrationElementOutput narrationElementOutput) {
		}
	}

	private final class SectionHeaderWidget extends AbstractWidget {
		private final String title;

		private SectionHeaderWidget(int x, int y, int w, int h, String title) {
			super(x, y, w, h, Component.empty());
			this.title = title != null ? title : "";
			this.active = false;
		}

		@Override
		protected void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
			UiStyle.drawSectionHeader(guiGraphics, getX(), getY(), getWidth(), getHeight(), "");
			if (title != null && !title.isBlank()) {
				int ty = getY() + Math.max(0, (getHeight() - WaypointListScreen.this.font.lineHeight) / 2);
				guiGraphics.drawString(
					WaypointListScreen.this.font,
					Component.literal(title).withStyle(net.minecraft.network.chat.Style.EMPTY.withBold(true)),
					getX() + 10,
					ty,
					UiTheme.TEXT,
					false
				);
			}
		}

		@Override
		protected void updateWidgetNarration(net.minecraft.client.gui.narration.NarrationElementOutput narrationElementOutput) {
		}
	}

	private final class ToggleRowWidget extends AbstractWidget {
		private final String label;
		private final BooleanSupplier isEnabled;
		private final Runnable onToggle;
		private boolean pressedVisual;
		private boolean animInit;
		private float onVisualRaw;
		private float pressVisualRaw;
		private long lastAnimMs;

		private ToggleRowWidget(int x, int y, int w, int h, String label, BooleanSupplier isEnabled, Runnable onToggle) {
			super(x, y, w, h, Component.empty());
			this.label = label != null ? label : "";
			this.isEnabled = isEnabled != null ? isEnabled : () -> false;
			this.onToggle = onToggle;
		}

		@Override
		public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
			if (event != null && active && visible && event.button() == 0 && isMouseOver(event.x(), event.y())) {
				pressedVisual = true;
				pressVisualRaw = 1.0f;
				if (onToggle != null) {
					onToggle.run();
				}
				return true;
			}
			return super.mouseClicked(event, doubleClick);
		}

		@Override
		public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
			if (event != null && event.button() == 0) {
				pressedVisual = false;
			}
			return super.mouseReleased(event);
		}

		@Override
		protected void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
			int x = getX();
			int y = getY();
			int w = getWidth();
			int h = getHeight();

			boolean hovered = isHovered;
			boolean on = isEnabled.getAsBoolean();

			boolean switchOnly = w <= 56;
			if (!switchOnly) {
				UiStyle.drawRowBackground(guiGraphics, x, y, w, h, hovered, pressedVisual, active);
			}

			int segmentW = 38;
			int segmentH = Math.max(12, Math.min(16, h - 8));
			int segmentX = switchOnly ? x + Math.max(0, (w - segmentW) / 2) : x + w - 8 - segmentW;
			int segmentY = y + ((h - segmentH) / 2);

			// Avoid drawing a hard divider line next to the segment (it reads as a stray 1px seam).
			long now = System.currentTimeMillis();
			if (!animInit) {
				animInit = true;
				onVisualRaw = on ? 1.0f : 0.0f;
				pressVisualRaw = pressedVisual ? 1.0f : 0.0f;
				lastAnimMs = now;
			} else if (!UiAnimations.enabled()) {
				onVisualRaw = on ? 1.0f : 0.0f;
				pressVisualRaw = pressedVisual ? 1.0f : 0.0f;
				lastAnimMs = now;
			} else {
				long elapsedMs = now - lastAnimMs;
				if (elapsedMs < 0L) elapsedMs = 0L;
				lastAnimMs = now;
				float dt = elapsedMs / 1000.0f;
				float target = on ? 1.0f : 0.0f;
				float duration = 0.10f;
				float step = duration <= 0.0f ? 1.0f : (dt / duration);
				step = Mth.clamp(step, 0.0f, 1.0f);
				onVisualRaw = onVisualRaw + (target - onVisualRaw) * step;
				if (pressedVisual) {
					pressVisualRaw = 1.0f;
				} else {
					float pressDuration = 0.035f;
					float pressStep = pressDuration <= 0.0f ? 1.0f : (dt / pressDuration);
					pressStep = Mth.clamp(pressStep, 0.0f, 1.0f);
					pressVisualRaw = pressVisualRaw + (0.0f - pressVisualRaw) * pressStep;
				}
			}
			float onVisual = Mth.clamp(onVisualRaw, 0.0f, 1.0f);
			float onVisualEased = on ? easeOutCubic(onVisual) : easeInCubic(onVisual);
			float pressDepth = easeOutCubic(Mth.clamp(pressVisualRaw, 0.0f, 1.0f));
			UiStyle.drawToggleSegmentAnimated(guiGraphics, segmentX, segmentY, segmentW, segmentH, onVisualEased, pressDepth, hovered, active);

			if (w <= 56) {
				return;
			}

			Component left = active
				? Component.literal(label)
				: Component.literal(label).withStyle(ChatFormatting.GRAY);
			int leftX = x + 10;
			if ("Locked".equals(label)) {
				int iconSize = 16;
				int iconY = y + Math.max(0, (h - iconSize) / 2) - 1;
				renderLockIcon(guiGraphics, leftX, iconY, iconSize, iconSize, active ? 0xFF9AA0A8 : 0xFF6C727A, 1.0f);
				leftX += iconSize + 7;
			} else if ("Clump Edits".equals(label)) {
				int iconSize = 16;
				int iconY = y + Math.max(0, (h - iconSize) / 2) - 1;
				blitTintedScaledIcon(guiGraphics, LABEL_STYLIST_ICON_TEX, leftX, iconY, iconSize, iconSize, 32, active ? 0xFF9AA0A8 : 0xFF6C727A);
				leftX += iconSize + 7;
			}
			int leftY = y + Math.max(0, (h - WaypointListScreen.this.font.lineHeight) / 2) - 1;
			int maxLeftW = Math.max(0, segmentX - leftX - 8);
			if (WaypointListScreen.this.font.width(left) <= maxLeftW) {
				guiGraphics.drawString(WaypointListScreen.this.font, left, leftX, leftY, 0xFFFFFFFF, false);
			} else {
				String s = left.getString();
				String ellipsis = "...";
				if (WaypointListScreen.this.font.width(s) > maxLeftW && maxLeftW > WaypointListScreen.this.font.width(ellipsis)) {
					s = WaypointListScreen.this.font.plainSubstrByWidth(s, maxLeftW - WaypointListScreen.this.font.width(ellipsis)) + ellipsis;
				}
				guiGraphics.drawString(WaypointListScreen.this.font, Component.literal(s), leftX, leftY, 0xFFFFFFFF, false);
			}
		}

		@Override
		protected void updateWidgetNarration(net.minecraft.client.gui.narration.NarrationElementOutput narrationElementOutput) {
		}
	}

	private final class IconPickerRowWidget extends AbstractWidget {
		private final Runnable onClick;
		private boolean pressedVisual;

		private IconPickerRowWidget(int x, int y, int w, int h, Component message, Runnable onClick) {
			super(x, y, w, h, message != null ? message : Component.empty());
			this.onClick = onClick;
		}

		@Override
		public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
			if (event != null && active && visible && event.button() == 0 && isMouseOver(event.x(), event.y())) {
				pressedVisual = true;
				if (onClick != null) {
					onClick.run();
				}
				return true;
			}
			return super.mouseClicked(event, doubleClick);
		}

		@Override
		public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
			if (event != null && event.button() == 0) {
				pressedVisual = false;
			}
			return super.mouseReleased(event);
		}

		@Override
		protected void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
			int x = getX();
			int y = getY();
			int w = getWidth();
			int h = getHeight();

			UiStyle.drawRowBackground(guiGraphics, x, y, w, h, isHovered, pressedVisual, active);

			// Right caret segment.
			int segW = 26;
			int segX = x + w - segW;
			guiGraphics.fill(segX, y, x + w, y + h, 0x18000000);
			guiGraphics.fill(segX + 1, y + 1, x + w - 1, y + 2, 0x18FFFFFF);
			UiStyle.drawDropdownCaret(guiGraphics, segX, y, segW, h, active);

			// Icon + text.
			int iconX = x + 10;
			int iconY = y + (h - 16) / 2;
			try {
				WaypointIcons.renderIcon(guiGraphics, getCurrentEditIconId(), iconX, iconY);
			} catch (Exception ignored) {
			}

			int textX = iconX + 18 + 6;
			int textW = Math.max(0, segX - 8 - textX);
			Component msg = getMessage();
			String raw = msg != null ? msg.getString() : "";
			String trimmed = ellipsizeToWidth(raw, textW);
			int color = active ? UiTheme.TEXT : UiTheme.TEXT_SUBTLE;
			int textY = y + Math.max(0, (h - WaypointListScreen.this.font.lineHeight) / 2) - 1;
			guiGraphics.drawString(WaypointListScreen.this.font, Component.literal(trimmed), textX, textY, color, false);
		}

		@Override
		protected void updateWidgetNarration(net.minecraft.client.gui.narration.NarrationElementOutput narrationElementOutput) {
		}
	}

	private void renderDetailsScrollbar(GuiGraphics guiGraphics) {
		if (detailsScrollWidgets.isEmpty() || detailsScrollWidth <= 0) {
			return;
		}
		int viewportH = detailsScrollBottom - detailsScrollTop;
		if (viewportH <= 0 || detailsScrollContentHeight <= viewportH) {
			return;
		}

		int trackX = detailsScrollLeft + detailsScrollWidth + 2;
		int trackTop = detailsScrollTop;
		int trackBottom = detailsScrollBottom;
		int trackH = trackBottom - trackTop;
		int thumbH = Math.max(18, (int) Math.round((double) viewportH / (double) detailsScrollContentHeight * trackH));
		double maxScroll = Math.max(1.0, detailsScrollContentHeight - viewportH);
		int thumbY = trackTop + (int) Math.round((detailsScroll / maxScroll) * (trackH - thumbH));

		guiGraphics.fill(trackX, trackTop, trackX + 2, trackBottom, 0x3FFFFFFF);
		guiGraphics.fill(trackX, thumbY, trackX + 2, thumbY + thumbH, 0xB0FFFFFF);
	}

	@Override
	public boolean shouldCloseOnEsc() {
		return true;
	}

	private void renderModeHeaderBar(GuiGraphics guiGraphics, boolean createMode, String helperText) {
		String title = createMode ? "Create waypoint" : currentEditHeaderTitle();
		// Use wWaypoints' existing blue accent for create mode; keep edit mode calmer and not warning-like.
		int titleColor = createMode ? UiTheme.ACCENT : 0xFFC98A3D;
		int subtitleColor = UiTheme.TEXT_SUBTLE;
		int separatorColor = 0x35FFFFFF;

		int x = detailsLeft;
		int y = modeHintY;
		int padX = 10;
		int titleX = x + padX;
		int titleY = y + 3;

		Component titleComponent = Component.literal(title).withStyle(net.minecraft.network.chat.Style.EMPTY.withBold(true));
		guiGraphics.drawString(this.font, titleComponent, titleX, titleY, titleColor, false);

		int subtitleY = titleY + this.font.lineHeight + 4;
		guiGraphics.drawString(this.font, Component.literal(helperText), titleX, subtitleY, subtitleColor, false);

		// Single consistent separator under the header region (same for both modes).
		int sepY = y + modeHintHeight - 1;
		guiGraphics.fill(x, sepY, x + detailsWidth, sepY + 1, separatorColor);
	}

	private void renderModeHint(GuiGraphics guiGraphics) {
		EditCollection bulkCollection = currentBulkEditCollection();
		if (multiSelectedIds.size() > 1 && bulkCollection == null) {
			return;
		}
		boolean createMode = selected == null && bulkCollection == null;
		String helperText = createMode
			? "Fill details then press Create"
			: (bulkCollection != null ? "Changes apply to all selected items" : "Changes save automatically");
		renderModeHeaderBar(guiGraphics, createMode, helperText);
	}

	private String currentEditHeaderTitle() {
		EditCollection bulkCollection = currentBulkEditCollection();
		if (bulkCollection != null) {
			return "Edit " + bulkCollection.pluralLabel;
		}
		Waypoint waypoint = selected;
		if (waypoint == null) {
			return "Edit waypoint";
		}
		return switch (waypoint.getType()) {
			case CLUMP -> "Edit clump";
			case GROUP -> "Edit group";
			case FOLDER -> "Edit folder";
			case NORMAL -> "Edit waypoint";
		};
	}


	private void renderNamePlaceholder(GuiGraphics guiGraphics) {
		if (guiGraphics == null || this.font == null || nameField == null || !nameField.visible) {
			return;
		}
		if (nameField.isFocused()) {
			return;
		}
		String v = nameField.getValue();
		if (v != null && !v.isBlank()) {
			return;
		}
		String placeholder = bulkNameFieldHasMixedNames() ? "Multiple names" : "Name";
		int innerX = nameField.getX() + (nameField.isBordered() ? 4 : 0);
		int x = innerX;
		int y = nameField.isBordered() ? nameField.getY() + (nameField.getHeight() - 8) / 2 : nameField.getY();
		guiGraphics.drawString(this.font, Component.literal(placeholder), x, y, HINT_TEXT_RGB, false);
	}

	private void renderHsvPicker(GuiGraphics guiGraphics, int mouseX, int mouseY) {
		if (multiSelectedIds.size() > 1 && !isBulkEditActive()) {
			outlineOpacityHeaderW = 0;
			outlineOpacityHeaderH = 0;
			fillOpacityHeaderW = 0;
			fillOpacityHeaderH = 0;
			return;
		}
		if (hsvSquareSize <= 0) {
			return;
		}
		renderColorSwatches(guiGraphics);
		renderBlockOpacityControls(guiGraphics, mouseX, mouseY);
		if (!colorPickerExpanded && colorHexField != null) {
			hideAndUnfocusColorHexField();
		}
		if (colorPickerExpanded || !colorPickerExpanded) return;
		int x = expandedColorPickerX();
		int y = hsvSquareY + 28;
		int size = hsvSquareSize;
		int hueX = hsvHueX;
		int hueY = y;
		int hueW = Math.max(10, hsvHueWidth);

		// SV square
		int hueRgb = ColorUtil.hsvToRgb(currentHueDeg, 1.0f, 1.0f) & 0xFFFFFF;
		guiGraphics.fill(x, y, x + size, y + size, 0xFF000000 | hueRgb);

		int strips = Math.min(64, size);
		int stripW = Math.max(1, size / strips);
		for (int i = 0; i < strips; i++) {
			int x0 = x + i * stripW;
			int x1 = (i == strips - 1) ? (x + size) : Math.min(x + size, x0 + stripW);
			float t = strips <= 1 ? 1.0f : (float) i / (float) (strips - 1);
			int a = Mth.clamp(Math.round(255.0f * (1.0f - t)), 0, 255);
			guiGraphics.fill(x0, y, x1, y + size, (a << 24) | 0xFFFFFF);
		}
		guiGraphics.fillGradient(x, y, x + size, y + size, 0x00000000, 0xFF000000);
		guiGraphics.renderOutline(x, y, size, size, 0x80FFFFFF);

		// Hue slider (vertical)
		int[] hueStops = new int[] {
			0xFFFF0000, // red
			0xFFFFFF00, // yellow
			0xFF00FF00, // green
			0xFF00FFFF, // cyan
			0xFF0000FF, // blue
			0xFFFF00FF, // magenta
			0xFFFF0000  // red
		};
		int segH = Math.max(1, size / 6);
		for (int i = 0; i < 6; i++) {
			int y0 = hueY + i * segH;
			int y1 = (i == 5) ? (hueY + size) : Math.min(hueY + size, y0 + segH);
			guiGraphics.fillGradient(hueX, y0, hueX + hueW, y1, hueStops[i], hueStops[i + 1]);
		}
		guiGraphics.renderOutline(hueX, hueY, hueW, size, 0x80FFFFFF);

		// Current selection markers
		int selX = x + Math.round(Mth.clamp(currentSaturation, 0.0f, 1.0f) * (size - 1));
		int selY = y + Math.round(Mth.clamp(1.0f - currentValue, 0.0f, 1.0f) * (size - 1));
		guiGraphics.fill(selX - 3, selY - 3, selX + 4, selY + 4, 0xFFFFFFFF);
		guiGraphics.fill(selX - 2, selY - 2, selX + 3, selY + 3, 0xFF000000);

		float hueNorm = (currentHueDeg % 360.0f) / 360.0f;
		if (hueNorm < 0.0f) hueNorm += 1.0f;
		int markerY = hueY + Math.round(hueNorm * (size - 1));
		guiGraphics.fill(hueX - 2, markerY - 1, hueX + hueW + 2, markerY + 2, 0xFFFFFFFF);

		// Hover hints
		if (isMouseOverHsvSquare(mouseX, mouseY)) {
			guiGraphics.drawString(this.font, Component.literal("Pick S/V"), x, y - 10, 0xFF8FA0B3, false);
		} else if (isMouseOverHsvHue(mouseX, mouseY)) {
			guiGraphics.drawString(this.font, Component.literal("Pick Hue"), hueX, hueY - 10, 0xFF8FA0B3, false);
		}
	}

	private void renderBlockOpacityControls(GuiGraphics guiGraphics, int mouseX, int mouseY) {
		if (guiGraphics == null || throughWallsRow == null || blockHeaderWidget == null || !blockHeaderWidget.visible) {
			outlineOpacityHeaderW = 0;
			outlineOpacityHeaderH = 0;
			fillOpacityHeaderW = 0;
			fillOpacityHeaderH = 0;
			hideInlineOpacityFields();
			return;
		}
		int x = throughWallsRow.getX();
		int w = throughWallsRow.getWidth();
		int rowH = throughWallsRow.getHeight();
		int startY = throughWallsRow.getY() + rowH + 34;
		drawHorizontalOpacityRow(guiGraphics, x, startY, w, "Fill Opacity", getFillOpacityHeaderPercent(), false, blockOpacityControlsEnabled());
		drawHorizontalOpacityRow(guiGraphics, x, startY + 54, w, "Outline Opacity", getOutlineOpacityHeaderPercent(), true, blockOpacityControlsEnabled());
	}

	private void renderExpandedColorPickerOverlay(GuiGraphics guiGraphics) {
		if (!colorPickerExpanded || hsvSquareSize <= 0) {
			hideColorHexFieldFromWidgetPass();
			return;
		}
		float pickerT = colorPickerVisualProgress();
		if (pickerT <= 0.06F) {
			hideColorHexFieldFromWidgetPass();
			return;
		}
		int pad = 6;
		int size = expandedColorPickerSquareSize();
		int square = size;
		int hueW = 14;
		int x = expandedColorPickerX();
		int y = hsvSquareY + colorSwatchSize() + 8;
		int resetSize = 20;
		int popupW = Math.max(square + 8 + Math.max(hueW, colorPresetEditMode ? resetSize : hueW), 148);
		int hexH = 20;
		int popupH = square + hexH + pad * 4;
		boolean posePushed = false;
		if (UiAnimations.all() && !colorPickerClosing && pickerT < 0.999F) {
			float scaleY = 0.94F + 0.06F * pickerT;
			float scaleX = 0.992F + 0.008F * pickerT;
			float originX = x + popupW / 2.0F;
			float originY = y - pad;
			guiGraphics.pose().pushMatrix();
			guiGraphics.pose().translate(originX, originY);
			guiGraphics.pose().scale(scaleX, scaleY);
			guiGraphics.pose().translate(-originX, -originY);
			posePushed = true;
		}
		float alpha = colorPickerClosing ? Mth.clamp(pickerT, 0.0F, 1.0F) : 1.0F;
		guiGraphics.fill(x - pad, y - pad, x + popupW + pad, y - pad + popupH, scaleAlpha(0xF0181818, alpha));
		guiGraphics.renderOutline(x - pad, y - pad, popupW + pad * 2, popupH, scaleAlpha(0x90FFFFFF, alpha));

		int hueRgb = ColorUtil.hsvToRgb(currentHueDeg, 1.0f, 1.0f) & 0xFFFFFF;
		guiGraphics.fill(x, y, x + square, y + square, scaleAlpha(0xFF000000 | hueRgb, alpha));
		int strips = Math.min(64, square);
		int stripW = Math.max(1, square / strips);
		for (int i = 0; i < strips; i++) {
			int x0 = x + i * stripW;
			int x1 = (i == strips - 1) ? (x + square) : Math.min(x + square, x0 + stripW);
			float t = strips <= 1 ? 1.0f : (float) i / (float) (strips - 1);
			int a = Mth.clamp(Math.round(255.0f * (1.0f - t)), 0, 255);
			guiGraphics.fill(x0, y, x1, y + square, scaleAlpha((a << 24) | 0xFFFFFF, alpha));
		}
		guiGraphics.fillGradient(x, y, x + square, y + square, 0x00000000, scaleAlpha(0xFF000000, alpha));
		guiGraphics.renderOutline(x, y, square, square, scaleAlpha(0xC0FFFFFF, alpha));

		int hueX = x + square + 8;
		int[] hueStops = { 0xFFFF0000, 0xFFFFFF00, 0xFF00FF00, 0xFF00FFFF, 0xFF0000FF, 0xFFFF00FF, 0xFFFF0000 };
		int segH = Math.max(1, square / 6);
		for (int i = 0; i < 6; i++) {
			int y0 = y + i * segH;
			int y1 = (i == 5) ? (y + square) : Math.min(y + square, y0 + segH);
			guiGraphics.fillGradient(hueX, y0, hueX + hueW, y1, scaleAlpha(hueStops[i], alpha), scaleAlpha(hueStops[i + 1], alpha));
		}
		guiGraphics.renderOutline(hueX, y, hueW, square, scaleAlpha(0xC0FFFFFF, alpha));

		int selX = x + Math.round(Mth.clamp(currentSaturation, 0.0f, 1.0f) * (square - 1));
		int selY = y + Math.round(Mth.clamp(1.0f - currentValue, 0.0f, 1.0f) * (square - 1));
		guiGraphics.fill(selX - 3, selY - 3, selX + 4, selY + 4, scaleAlpha(0xFFFFFFFF, alpha));
		guiGraphics.fill(selX - 2, selY - 2, selX + 3, selY + 3, scaleAlpha(0xFF000000, alpha));

		float hueNorm = (currentHueDeg % 360.0f) / 360.0f;
		if (hueNorm < 0.0f) hueNorm += 1.0f;
		int markerY = y + Math.round(hueNorm * (square - 1));
		markerY = Mth.clamp(markerY, y + 2, y + square - 3);
		guiGraphics.fill(hueX - 2, markerY - 1, hueX + hueW + 2, markerY + 2, scaleAlpha(0xFFFFFFFF, alpha));

		int hexY = y + square + pad;
		if (colorHexField != null && !colorPickerClosing) {
			colorHexField.setX(x);
			colorHexField.setY(hexY);
			colorHexField.setWidth(square);
			colorHexField.setHeight(hexH);
			colorHexField.visible = true;
			colorHexField.active = true;
			colorHexField.render(guiGraphics, -99999, -99999, 0.0f);
		} else {
			hideColorHexFieldFromWidgetPass();
		}
		if (colorPresetEditMode) {
			renderColorPresetResetButton(guiGraphics, hueX + (hueW - resetSize) / 2, hexY, resetSize);
		}
		if (posePushed) {
			guiGraphics.pose().popMatrix();
		}
	}

	private void hideColorHexFieldFromWidgetPass() {
		if (colorHexField != null) {
			colorHexField.visible = false;
			colorHexField.active = false;
		}
	}

	private void hideAndUnfocusColorHexField() {
		if (colorHexField == null) {
			return;
		}
		colorHexField.visible = false;
		colorHexField.active = false;
		colorHexField.setFocused(false);
		if (getFocused() == colorHexField) {
			setFocused(null);
		}
	}

	private boolean handleColorPickerOverlayClick(MouseButtonEvent event) {
		if (event == null || event.button() != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
			return false;
		}
		if (colorEyedropperButton != null && colorEyedropperButton.visible && colorEyedropperButton.isMouseOver(event.x(), event.y())) {
			closeExpandedColorPicker();
			closeColorPresetEditor();
			return true;
		}
		if (!isMouseOverColorPickerOverlay(event.x(), event.y())) {
			closeExpandedColorPicker();
			closeColorPresetEditor();
			if (colorHexField != null) {
				colorHexField.setFocused(false);
			}
			return true;
		}
		if (colorHexField != null && isMouseOverRect(event.x(), event.y(), colorHexField.getX(), colorHexField.getY(), colorHexField.getWidth(), colorHexField.getHeight())) {
			setFocused(colorHexField);
			colorHexField.setFocused(true);
			return colorHexField.mouseClicked(event, false);
		}
		if (isMouseOverHsvSquare(event.x(), event.y())) {
			hsvDragSv = true;
			if (colorPresetEditMode) {
				updateColorPresetHsvFromSquare(event.x(), event.y());
			} else {
				updateHsvFromSquare(event.x(), event.y(), selected != null || isBulkEditActive());
			}
			syncHexFieldToCurrentColor();
			return true;
		}
		if (isMouseOverHsvHue(event.x(), event.y())) {
			hsvDragHue = true;
			if (colorPresetEditMode) {
				updateColorPresetHueFromSlider(event.y());
			} else {
				updateHueFromSlider(event.y(), selected != null || isBulkEditActive());
			}
			syncHexFieldToCurrentColor();
			return true;
		}
		if (colorPresetEditMode && isMouseOverColorPresetResetButton(event.x(), event.y())) {
			resetColorPresetEditSlot();
			return true;
		}
		return true;
	}

	private boolean isMouseOverColorPickerOverlay(double mouseX, double mouseY) {
		if (!colorPickerExpanded) {
			return false;
		}
		int pad = 6;
		int size = expandedColorPickerSquareSize();
		int x = expandedColorPickerX();
		int y = expandedColorPickerY();
		int popupW = Math.max(size + 8 + Math.max(10, colorPresetEditMode ? 20 : hsvHueWidth), 148);
		int popupH = size + 20 + pad * 4;
		return isMouseOverRect(mouseX, mouseY, x - pad, y - pad, popupW + pad * 2, popupH);
	}

	private void renderColorPresetResetButton(GuiGraphics guiGraphics, int x, int y, int size) {
		boolean canReset = colorPresetEditCanReset();
		int bg = canReset ? (isMouseOverColorPresetResetButton(lastScaledMouseX, lastScaledMouseY) ? 0x70402020 : 0x60382020) : UiTheme.CONTROL_BG_DISABLED;
		int border = canReset ? 0x70FF6B6B : 0x40555555;
		int tint = canReset ? 0xFFFFD8D8 : UiTheme.TEXT_SUBTLE;
		guiGraphics.fill(x, y, x + size, y + size, bg);
		guiGraphics.renderOutline(x, y, size, size, border);
		int iconSize = Math.min(10, Math.max(8, size - 6));
		blitTintedScaledIcon(guiGraphics, RESET_ICON_TEX, x + (size - iconSize) / 2, y + (size - iconSize) / 2, iconSize, iconSize, 10, tint);
	}

	private boolean isMouseOverColorPresetResetButton(double mouseX, double mouseY) {
		if (!colorPresetEditMode) {
			return false;
		}
		int size = expandedColorPickerSquareSize();
		int hueW = 14;
		int resetSize = 20;
		int x = expandedColorPickerX() + size + 8 + (hueW - resetSize) / 2;
		int y = expandedColorPickerY() + size + 6;
		return isMouseOverRect(mouseX, mouseY, x, y, resetSize, resetSize);
	}

	private void syncHexFieldToCurrentColor() {
		if (colorHexField != null) {
			suppressColorHexFieldUpdate = true;
			colorHexField.setValue(HexColorText.format(currentColorRgb));
			suppressColorHexFieldUpdate = false;
		}
	}

	private boolean isMouseOverOutlineOpacityValue(double mouseX, double mouseY) {
		return isMouseOverRect(mouseX, mouseY, outlineOpacityValueX, outlineOpacityValueY, outlineOpacityValueW, outlineOpacityValueH);
	}

	private boolean isMouseOverFillOpacityValue(double mouseX, double mouseY) {
		return isMouseOverRect(mouseX, mouseY, fillOpacityValueX, fillOpacityValueY, fillOpacityValueW, fillOpacityValueH);
	}

	private void hideInlineOpacityFields() {
		if (fillOpacityPercentField != null) {
			fillOpacityPercentField.visible = false;
			fillOpacityPercentField.active = false;
		}
		if (outlineOpacityPercentField != null) {
			outlineOpacityPercentField.visible = false;
			outlineOpacityPercentField.active = false;
		}
	}

	private void unfocusOpacityFieldsIfClickAway(double mouseX, double mouseY) {
		boolean fillFocused = fillOpacityPercentField != null && fillOpacityPercentField.isFocused();
		boolean outlineFocused = outlineOpacityPercentField != null && outlineOpacityPercentField.isFocused();
		if (!fillFocused && !outlineFocused) {
			return;
		}
		boolean overFill = fillOpacityPercentField != null
			&& fillOpacityPercentField.visible
			&& isMouseOverRect(mouseX, mouseY, fillOpacityPercentField.getX(), fillOpacityPercentField.getY(), fillOpacityPercentField.getWidth(), fillOpacityPercentField.getHeight());
		boolean overOutline = outlineOpacityPercentField != null
			&& outlineOpacityPercentField.visible
			&& isMouseOverRect(mouseX, mouseY, outlineOpacityPercentField.getX(), outlineOpacityPercentField.getY(), outlineOpacityPercentField.getWidth(), outlineOpacityPercentField.getHeight());
		if (overFill || overOutline) {
			return;
		}
		if (fillOpacityPercentField != null) {
			fillOpacityPercentField.setFocused(false);
			syncOpacityPercentField(fillOpacityPercentField, getFillOpacityHeaderPercent());
		}
		if (outlineOpacityPercentField != null) {
			outlineOpacityPercentField.setFocused(false);
			syncOpacityPercentField(outlineOpacityPercentField, getOutlineOpacityHeaderPercent());
		}
		if (getFocused() == fillOpacityPercentField || getFocused() == outlineOpacityPercentField) {
			setFocused(null);
		}
	}

	private static boolean isOpacityPercentText(String value) {
		if (value == null || value.length() > 3) {
			return false;
		}
		for (int i = 0; i < value.length(); i++) {
			char c = value.charAt(i);
			if (c < '0' || c > '9') {
				return false;
			}
		}
		return true;
	}

	private void syncOpacityPercentField(EditBox field, int pct) {
		if (field == null || field.isFocused()) {
			return;
		}
		String value = Integer.toString(Mth.clamp(pct, 0, 100));
		if (!value.equals(field.getValue())) {
			suppressOpacityFieldUpdate = true;
			field.setValue(value);
			suppressOpacityFieldUpdate = false;
		}
	}

	private void applyOpacityPercentField(boolean outline, String raw) {
		if (suppressOpacityFieldUpdate || raw == null) {
			return;
		}
		String trimmed = raw.trim();
		if (trimmed.endsWith("%")) {
			trimmed = trimmed.substring(0, trimmed.length() - 1);
		}
		if (trimmed.isBlank()) {
			return;
		}
		try {
			int pct = Mth.clamp(Integer.parseInt(trimmed), 0, 100);
			if (outline) {
				setOutlineOpacityHeaderPercent(pct, true);
			} else {
				setFillOpacityHeaderPercent(pct, true);
			}
		} catch (NumberFormatException ignored) {
			// The field filter prevents invalid input; keep this guard for paste edge cases.
		}
	}

	private void drawHorizontalOpacityRow(GuiGraphics guiGraphics, int x, int y, int w, String label, int pct, boolean outline, boolean enabled) {
		int valueW = 46;
		int percentW = this.font.width("%") + 4;
		int contentW = Math.min(Math.max(180, w - 70), 430);
		int contentX = x + Math.max(22, (w - contentW) / 2);
		int labelX = contentX;
		guiGraphics.drawString(this.font, Component.literal(label), labelX, y, enabled ? UiTheme.TEXT : 0xFF596575, false);
		int sliderX = labelX;
		int sliderY = y + 20;
		int sliderW = Math.max(90, contentW - valueW - percentW - 18);
		if (outline) {
			outlineOpacityHeaderX = sliderX;
			outlineOpacityHeaderY = sliderY - 4;
			outlineOpacityHeaderW = sliderW;
			outlineOpacityHeaderH = 12;
		} else {
			fillOpacityHeaderX = sliderX;
			fillOpacityHeaderY = sliderY - 4;
			fillOpacityHeaderW = sliderW;
			fillOpacityHeaderH = 12;
		}
		if (!enabled) {
			guiGraphics.fill(sliderX - 4, y - 3, sliderX + sliderW + valueW + percentW + 24, y + 36, 0x22101010);
		}
		guiGraphics.fill(sliderX, sliderY, sliderX + sliderW, sliderY + 2, enabled ? 0xFF3EA4E8 : 0xFF2C333C);
		int knobX = sliderX + Math.round(Mth.clamp(pct, 0, 100) / 100.0f * sliderW);
		guiGraphics.fill(knobX - 4, sliderY - 4, knobX + 5, sliderY + 5, enabled ? 0xFFE6E6E6 : 0xFF555D67);
		int valueX = sliderX + sliderW + 16;
		if (outline) {
			outlineOpacityValueX = valueX;
			outlineOpacityValueY = y + 13;
			outlineOpacityValueW = valueW;
			outlineOpacityValueH = 20;
		} else {
			fillOpacityValueX = valueX;
			fillOpacityValueY = y + 13;
			fillOpacityValueW = valueW;
			fillOpacityValueH = 20;
		}
		EditBox field = outline ? outlineOpacityPercentField : fillOpacityPercentField;
		if (field != null) {
			syncOpacityPercentField(field, pct);
			field.setX(valueX);
			field.setY(y + 13);
			field.setWidth(valueW);
			field.setHeight(20);
			field.visible = true;
			field.active = enabled;
			guiGraphics.drawString(this.font, Component.literal("%"), valueX + valueW + 4, y + 19, enabled ? UiTheme.TEXT_SUBTLE : 0xFF596575, false);
		}
	}

	private static void drawOpacitySlider(GuiGraphics guiGraphics, int x, int y, int w, int h, int c0, int c1, int rgb) {
		if (guiGraphics == null || w <= 0 || h <= 0) {
			return;
		}
		int cell = 4;
		int cols = (w + cell - 1) / cell;
		int rows = (h + cell - 1) / cell;
		for (int row = 0; row < rows; row++) {
			for (int col = 0; col < cols; col++) {
				int cx0 = x + col * cell;
				int cy0 = y + row * cell;
				int cx1 = Math.min(cx0 + cell, x + w);
				int cy1 = Math.min(cy0 + cell, y + h);
				guiGraphics.fill(cx0, cy0, cx1, cy1, (row + col) % 2 == 0 ? c0 : c1);
			}
		}

		int denom = Math.max(1, h - 1);
		for (int i = 0; i < h; i++) {
			float t = 1.0f - (i / (float) denom);
			int a = Mth.clamp(Math.round(t * 255.0f), 0, 255);
			guiGraphics.fill(x, y + i, x + w, y + i + 1, (a << 24) | rgb);
		}
		guiGraphics.renderOutline(x, y, w, h, 0x80FFFFFF);
	}

	private static void drawOpacityHandle(GuiGraphics guiGraphics, int x, int y, int w, int h, int pct) {
		if (guiGraphics == null || w <= 0 || h <= 0) {
			return;
		}
		int clamped = Mth.clamp(pct, 0, 100);
		float norm = 1.0f - (clamped / 100.0f);
		int handleY = y + Math.round(norm * (h - 1));
		int handleH = 7;
		int handleY0 = Mth.clamp(handleY - handleH / 2, y, y + h - handleH);
		// Keep the handle fully inside the picker gutter so it doesn't appear clipped on the right.
		int pad = 1;
		guiGraphics.fill(x - pad, handleY0, x + w + pad, handleY0 + handleH, 0xFF101010);
		guiGraphics.renderOutline(x - pad, handleY0, w + pad * 2, handleH, 0x90FFFFFF);
	}

	private boolean isMouseOverHsvSquare(double mouseX, double mouseY) {
		int y = expandedColorPickerY();
		int size = expandedColorPickerSquareSize();
		int x = expandedColorPickerX();
		return colorPickerExpanded && mouseX >= x && mouseX <= x + size
			&& mouseY >= y && mouseY <= y + size;
	}

	private boolean isMouseOverHsvHue(double mouseX, double mouseY) {
		int y = expandedColorPickerY();
		int size = expandedColorPickerSquareSize();
		int hueX = expandedColorPickerX() + size + 8;
		return colorPickerExpanded && mouseX >= hueX && mouseX <= hueX + hsvHueWidth
			&& mouseY >= y && mouseY <= y + size;
	}

	private boolean isMouseOverOutlineOpacityHeader(double mouseX, double mouseY) {
		if (outlineOpacityHeaderW <= 0 || outlineOpacityHeaderH <= 0) {
			return false;
		}
		return mouseX >= outlineOpacityHeaderX && mouseX <= (outlineOpacityHeaderX + outlineOpacityHeaderW)
			&& mouseY >= outlineOpacityHeaderY && mouseY <= (outlineOpacityHeaderY + outlineOpacityHeaderH);
	}

	private boolean isMouseOverFillOpacityHeader(double mouseX, double mouseY) {
		if (fillOpacityHeaderW <= 0 || fillOpacityHeaderH <= 0) {
			return false;
		}
		return mouseX >= fillOpacityHeaderX && mouseX <= (fillOpacityHeaderX + fillOpacityHeaderW)
			&& mouseY >= fillOpacityHeaderY && mouseY <= (fillOpacityHeaderY + fillOpacityHeaderH);
	}

	private void updateFillOpacityFromHeader(double mouseY, boolean forceSave) {
		if (fillOpacityHeaderH <= 0) {
			return;
		}
		double t = fillOpacityHeaderW > fillOpacityHeaderH
			? ((lastMouseXForHorizontalOpacity() - fillOpacityHeaderX) / Math.max(1.0, fillOpacityHeaderW))
			: 1.0 - ((mouseY - fillOpacityHeaderY) / Math.max(1.0, fillOpacityHeaderH));
		int pct = Mth.clamp((int) Math.round(t * 100.0), 0, 100);
		int global = wWaypointsClient.getConfig().fillOpacityPercent;
		if (isShiftHeld() && Math.abs(pct - global) <= 6) {
			pct = global;
		}
		setFillOpacityHeaderPercent(pct, forceSave);
	}

	private void updateOutlineOpacityFromHeader(double mouseY, boolean forceSave) {
		if (outlineOpacityHeaderH <= 0) {
			return;
		}
		double t = outlineOpacityHeaderW > outlineOpacityHeaderH
			? ((lastMouseXForHorizontalOpacity() - outlineOpacityHeaderX) / Math.max(1.0, outlineOpacityHeaderW))
			: 1.0 - ((mouseY - outlineOpacityHeaderY) / Math.max(1.0, outlineOpacityHeaderH));
		int pct = Mth.clamp((int) Math.round(t * 100.0), 0, 100);
		int global = wWaypointsClient.getConfig().outlineOpacityPercent;
		if (isShiftHeld() && Math.abs(pct - global) <= 6) {
			pct = global;
		}
		setOutlineOpacityHeaderPercent(pct, forceSave);
	}

	private boolean isShiftHeld() {
		if (this.minecraft == null) {
			return false;
		}
		Window window = this.minecraft.getWindow();
		return InputConstants.isKeyDown(window, GLFW.GLFW_KEY_LEFT_SHIFT)
			|| InputConstants.isKeyDown(window, GLFW.GLFW_KEY_RIGHT_SHIFT);
	}

	private boolean isCtrlHeld() {
		if (this.minecraft == null) {
			return false;
		}
		Window window = this.minecraft.getWindow();
		return InputConstants.isKeyDown(window, GLFW.GLFW_KEY_LEFT_CONTROL)
			|| InputConstants.isKeyDown(window, GLFW.GLFW_KEY_RIGHT_CONTROL);
	}

	private boolean blockOpacityControlsEnabled() {
		if (isCurrentEditLocked()) {
			return false;
		}
		Waypoint.DisplayMode dm = getCurrentEditDisplayMode();
		if (!dm.includesBlock()) {
			return false;
		}
		EditCollection bulkCollection = currentBulkEditCollection();
		if (bulkCollection != null) {
			return bulkSelectionSupportsBlocks();
		}
		Waypoint.Type type = selected != null ? selected.getType() : Waypoint.Type.NORMAL;
		return type != Waypoint.Type.GROUP && type != Waypoint.Type.FOLDER;
	}

	private int getFillOpacityHeaderPercent() {
		int global = wWaypointsClient.getConfig().fillOpacityPercent;
		Waypoint anchor = currentEditAnchor();
		if (anchor != null) {
			return anchor.hasFillOpacityPercentOverride() ? anchor.getFillOpacityPercentOverride() : global;
		}
		ModConfig.TypeDefaults d = createDraftDefaults();
		return (d != null && d.fillOpacityPercent >= 0) ? d.fillOpacityPercent : global;
	}

	private int getOutlineOpacityHeaderPercent() {
		int global = wWaypointsClient.getConfig().outlineOpacityPercent;
		Waypoint anchor = currentEditAnchor();
		if (anchor != null) {
			return anchor.hasOutlineOpacityPercentOverride() ? anchor.getOutlineOpacityPercentOverride() : global;
		}
		ModConfig.TypeDefaults d = createDraftDefaults();
		return (d != null && d.outlineOpacityPercent >= 0) ? d.outlineOpacityPercent : global;
	}

	private void setFillOpacityHeaderPercent(int value, boolean forceSave) {
		int global = wWaypointsClient.getConfig().fillOpacityPercent;
		int pct = Mth.clamp(value, 0, 100);
		long now = System.currentTimeMillis();
		if (isBulkEditActive()) {
			if (isCurrentEditLocked()) {
				updateActionButtons();
				return;
			}
			pushUndoStateForEditIfNeeded("fill-opacity");
			for (Waypoint waypoint : currentBulkEditSelection()) {
				if (waypoint == null) {
					continue;
				}
				if (pct == global) {
					waypoint.clearFillOpacityPercentOverride();
				} else {
					waypoint.setFillOpacityPercentOverride(pct);
				}
			}
			if (forceSave || now - lastFillOpacitySaveAtMs > 250L) {
				lastFillOpacitySaveAtMs = now;
				wWaypointsClient.saveWaypoints();
			}
			return;
		}
		if (selected != null) {
			pushUndoStateForEditIfNeeded("fill-opacity");
			if (pct == global) {
				selected.clearFillOpacityPercentOverride();
			} else {
				selected.setFillOpacityPercentOverride(pct);
			}
			if (forceSave || now - lastFillOpacitySaveAtMs > 250L) {
				lastFillOpacitySaveAtMs = now;
				wWaypointsClient.saveWaypoints();
			}
			return;
		}
		ModConfig.TypeDefaults d = createDraftDefaults();
		if (d != null) {
			d.fillOpacityPercent = pct == global ? -1 : pct;
		}
	}

	private void setOutlineOpacityHeaderPercent(int value, boolean forceSave) {
		int global = wWaypointsClient.getConfig().outlineOpacityPercent;
		int pct = Mth.clamp(value, 0, 100);
		long now = System.currentTimeMillis();
		if (isBulkEditActive()) {
			if (isCurrentEditLocked()) {
				updateActionButtons();
				return;
			}
			pushUndoStateForEditIfNeeded("outline-opacity");
			for (Waypoint waypoint : currentBulkEditSelection()) {
				if (waypoint == null) {
					continue;
				}
				if (pct == global) {
					waypoint.clearOutlineOpacityPercentOverride();
				} else {
					waypoint.setOutlineOpacityPercentOverride(pct);
				}
			}
			if (forceSave || now - lastOutlineOpacitySaveAtMs > 250L) {
				lastOutlineOpacitySaveAtMs = now;
				wWaypointsClient.saveWaypoints();
			}
			return;
		}
		if (selected != null) {
			pushUndoStateForEditIfNeeded("outline-opacity");
			if (pct == global) {
				selected.clearOutlineOpacityPercentOverride();
			} else {
				selected.setOutlineOpacityPercentOverride(pct);
			}
			if (forceSave || now - lastOutlineOpacitySaveAtMs > 250L) {
				lastOutlineOpacitySaveAtMs = now;
				wWaypointsClient.saveWaypoints();
			}
			return;
		}
		ModConfig.TypeDefaults d = createDraftDefaults();
		if (d != null) {
			d.outlineOpacityPercent = pct == global ? -1 : pct;
		}
	}

	private void updateHsvFromSquare(double mouseX, double mouseY, boolean applyToSelected) {
		int pickerY = expandedColorPickerY();
		int size = expandedColorPickerSquareSize();
		float s = (float) ((mouseX - expandedColorPickerX()) / Math.max(1.0, size));
		float v = 1.0f - (float) ((mouseY - pickerY) / Math.max(1.0, size));
		setCurrentHsv(currentHueDeg, Mth.clamp(s, 0.0f, 1.0f), Mth.clamp(v, 0.0f, 1.0f), applyToSelected);
	}

	private void updateHueFromSlider(double mouseY, boolean applyToSelected) {
		int pickerY = expandedColorPickerY();
		float t = (float) ((mouseY - pickerY) / Math.max(1.0, expandedColorPickerSquareSize()));
		float hue = Mth.clamp(t, 0.0f, 1.0f) * 360.0f;
		setCurrentHsv(hue, currentSaturation, currentValue, applyToSelected);
	}

	private int expandedColorPickerY() {
		return hsvSquareY + colorSwatchSize() + 8;
	}

	private int expandedColorPickerX() {
		int size = expandedColorPickerSquareSize();
		int popupW = size + 8 + Math.max(10, colorPresetEditMode ? 20 : hsvHueWidth);
		if (colorEyedropperButton != null) {
			return Math.max(hsvSquareX, colorEyedropperButton.getX() + colorEyedropperButton.getWidth() - popupW);
		}
		return hsvSquareX;
	}

	private int expandedColorPickerSquareSize() {
		return Math.max(110, hsvSquareSize + 28);
	}

	private int scaleAlpha(int argb, float scale) {
		int a = (argb >>> 24) & 0xFF;
		int scaled = Math.max(0, Math.min(255, Math.round(a * scale)));
		return (scaled << 24) | (argb & 0xFFFFFF);
	}

	private void renderList(GuiGraphics guiGraphics, int mouseX, int mouseY) {
		int clipLeft = listLeft;
		int clipTop = listTop;
		int clipRight = listLeft + listWidth;
		int clipBottom = listTop + listHeight;
		guiGraphics.enableScissor(sc(clipLeft), sc(clipTop), scCeil(clipRight), scCeil(clipBottom));
		try {
			ensureLayoutCache();
			int contentHeight = (int) Math.round(layoutContentHeight);
			double clamped = clampListScroll(listScroll, contentHeight);
			if (clamped != listScroll) {
				listScroll = clamped;
				ensureLayoutCache();
			}

			boolean multiDragging = draggingActive
				&& draggingEntry != null
				&& draggingEntry.waypoint != null
				&& dragSelectionIds.size() > 1;

			ResolvedDropTarget resolved = draggingActive ? computeDropTarget(mouseX, mouseY, multiDragging) : null;
			currentDropTarget = draggingActive ? resolved : null;
			DropTarget dropTarget = resolved != null ? resolved.target : null;
			ListEntry hoveredContainer = resolved != null ? resolved.containerEntry : null;
			boolean sortAllowsPrecision = isCustomSortOrder();
			boolean reorderAllowedBySort = sortAllowsPrecision || (dragSelectionHasFolder && isRootScope());
			boolean sortedMode = !sortAllowsPrecision;
			boolean greenActive = resolved != null && resolved.greenActive;
			DropMode dropMode = greenActive ? DropMode.MOVE_INTO : (resolved != null ? resolved.mode : DropMode.NONE);
			ListEntry dropTargetEntry = dropTarget != null ? dropTarget.entry : null;
			ListEntry blockTargetEntry = hoveredContainer != null ? hoveredContainer : dropTargetEntry;
			boolean targetIsContainer = blockTargetEntry != null && (blockTargetEntry.folderHeader || blockTargetEntry.groupHeader);
			boolean showInvalid = dropMode == DropMode.INVALID;
			boolean showDropInto = greenActive;
			boolean showDropIntoIntentOnly = showDropInto && sortedMode;
			boolean blockInvalid = showInvalid && targetIsContainer;
			boolean blockMoveInto = !blockInvalid && showDropInto && targetIsContainer;
			boolean blockHighlightActive = blockInvalid || blockMoveInto;
			boolean showPreciseInvalid = sortAllowsPrecision && showInvalid && targetIsContainer && !blockHighlightActive;
			boolean showPreciseMoveInto = sortAllowsPrecision && showDropInto && targetIsContainer && !blockHighlightActive;
			boolean showMoveIntoLine = sortAllowsPrecision && showDropInto && dropTargetEntry != null && !blockInvalid;
			boolean showInsertionLine = (
				dropMode == DropMode.REORDER
					&& dropTargetEntry != null
					&& reorderAllowedBySort
					&& !blockInvalid
					&& (!blockHighlightActive || sortAllowsPrecision)
				) || showMoveIntoLine;
			long nowMs = System.currentTimeMillis();
			if (blockHighlightActive && layoutRowTops != null && blockTargetEntry != null) {
				int targetIndex = listEntries.indexOf(blockTargetEntry);
				if (targetIndex >= 0 && targetIndex < listEntries.size()) {
					int baseIndent = blockTargetEntry.indent;
					int endIndex = targetIndex;
					for (int i = targetIndex + 1; i < listEntries.size(); i++) {
						ListEntry entry = listEntries.get(i);
						if (entry == null || entry.indent <= baseIndent) {
							break;
						}
						endIndex = i;
					}
					double top = layoutRowTops[targetIndex];
					double bottom = layoutRowTops[endIndex] + listRowHeight;
					int y0 = (int) Math.max(top, listTop);
					int y1 = (int) Math.min(bottom, listTop + listHeight);
					if (y1 > y0) {
						int baseColor = blockInvalid ? 0x663B0E0E : 0x663A4C3C;
						guiGraphics.fill(listLeft + 1, y0, listLeft + listWidth - 1, y1, baseColor);
						double headerBottom = top + listRowHeight;
						int hy0 = (int) Math.max(top, listTop);
						int hy1 = (int) Math.min(headerBottom, listTop + listHeight);
						if (hy1 > hy0) {
							int baseAlpha = (baseColor >>> 24) & 0xFF;
							int headerAlpha = Math.min(0xFF, baseAlpha + 0x22);
							int headerColor = (headerAlpha << 24) | (baseColor & 0xFFFFFF);
							guiGraphics.fill(listLeft + 1, hy0, listLeft + listWidth - 1, hy1, headerColor);
						}
					}
				}
			}
			if (DEBUG_FOLDER_TOP_DROP && draggingActive && dragSelectionHasFolder && isRootScope() && layoutRowTops != null) {
				List<Integer> folderIndices = folderIndicesInList();
				if (!folderIndices.isEmpty()) {
					int firstIdx = folderIndices.getFirst();
					double top = layoutRowTops[firstIdx];
					int zone = folderTopDropZonePx();
					int y0 = (int) Math.max(listTop, top - zone);
					int y1 = (int) Math.min(listTop + listHeight, top + zone);
					if (y1 > y0) {
						guiGraphics.fill(listLeft + 1, y0, listLeft + listWidth - 1, y1, 0x2222FF22);
						if (mouseY <= top + zone) {
							guiGraphics.drawString(this.font, Component.literal("TOP DROP ACTIVE"), listLeft + 6, y0 + 2, 0xFFBFFFBF, false);
						}
					}
				}
			}
			if (DEBUG_DROP_TARGET && draggingActive && resolved != null) {
				String label = resolved.greenActive ? "DROP MODE: INTO" : "DROP MODE: REORDER";
				guiGraphics.drawString(this.font, Component.literal(label), mouseX + 12, mouseY + 12, 0xFFB7E8FF, false);
			}

			if (layoutRowTops != null) {
				for (int i = 0; i < listEntries.size(); i++) {
					ListEntry entry = listEntries.get(i);
					if (entry == null) {
						continue;
					}
					double baseY = layoutRowTops[i];
					if (baseY + listRowHeight < listTop || baseY > listTop + listHeight) {
						continue;
					}

					float entryAnim = layoutRowReveal != null && i < layoutRowReveal.length ? layoutRowReveal[i] : 1.0f;
					if (!entry.folderHeader && !entry.groupHeader && entryAnim <= 0.0f) {
						continue;
					}
					int animOffset = (int) Math.round((1.0f - entryAnim) * 6.0f);
					int drawY = (int) Math.round(baseY - animOffset);
					boolean hovered = !blockHighlightActive
						&& isMouseOverList(mouseX, mouseY)
						&& mouseY >= drawY && mouseY <= drawY + listRowHeight;
					boolean isSelected = (selected != null && selected.getId().equals(entry.waypoint.getId()))
						|| (passiveSelectedId != null && passiveSelectedId.equals(entry.waypoint.getId()));
					boolean isMulti = multiSelectedIds.contains(entry.waypoint.getId());
					boolean isDragging = draggingActive && draggingEntry != null && (multiDragging
						? multiSelectedIds.contains(entry.waypoint.getId())
						: draggingEntry.waypoint.getId().equals(entry.waypoint.getId()));
					boolean isDropTarget = dropTargetEntry != null && dropTargetEntry.waypoint.getId().equals(entry.waypoint.getId());
					boolean showInvalidRow = showInvalid && !blockHighlightActive;
					boolean showDropIntoRow = showDropInto && !blockHighlightActive;
					boolean inMarquee = marqueeDragging && rowIntersectsMarquee(drawY);

					boolean dropSuccess = (nowMs - lastDropSuccessAtMs) < 260L && lastDropSuccessIds.contains(entry.waypoint.getId());
					boolean dropRejected = (nowMs - lastDropRejectedAtMs) < 280L && lastDropRejectedIds.contains(entry.waypoint.getId());
					int rowOffsetX = 0;
					if (dropRejected) {
						double t = (nowMs - lastDropRejectedAtMs) / 280.0;
						double amp = Math.max(0.0, 4.0 * (1.0 - t));
						rowOffsetX = (int) Math.round(Math.sin(t * Math.PI * 6.0) * amp);
					}

					int rowLeft = listLeft + rowOffsetX;
					int rowRight = rowLeft + listWidth;

					double clipRowTop = layoutRowClipTops != null && i < layoutRowClipTops.length ? layoutRowClipTops[i] : clipTop;
					double clipRowBottom = layoutRowClipBottoms != null && i < layoutRowClipBottoms.length ? layoutRowClipBottoms[i] : clipBottom;
					if (clipRowBottom <= clipRowTop) {
						continue;
					}
					int rowClipTop = (int) Math.max(clipRowTop, clipTop);
					int rowClipBottom = (int) Math.min(clipRowBottom, clipBottom);
					boolean clippedRow = rowClipTop > clipTop || rowClipBottom < clipBottom;
					if (clippedRow) {
						guiGraphics.enableScissor(sc(clipLeft), sc(rowClipTop), scCeil(clipRight), scCeil(rowClipBottom));
					}

					if (isDragging) {
						int placeholderBg = scaleAlpha(0x0C000000, entryAnim);
						guiGraphics.fill(rowLeft + 4, drawY + 2, rowRight - 4, drawY + listRowHeight - 2, placeholderBg);
						if (clippedRow) {
							guiGraphics.disableScissor();
						}
						continue;
					}

					Long deleteStart = pendingDeleteCommitAtMs > 0L && entry.waypoint != null ? deleteAnimStartAtMs.get(entry.waypoint.getId()) : null;
					boolean deleting = deleteStart != null;
					float deleteEase = 0.0f;
					float deleteScale = 1.0f;
					int deleteOverlay = 0;
					if (deleting) {
						float t = (nowMs - deleteStart) / 160.0f;
						t = Mth.clamp(t, 0.0f, 1.0f);
						deleteEase = easeInCubic(t);
						deleteScale = 1.0f - (0.08f * deleteEase);
						int overlayAlpha = Math.max(0, Math.min(255, Math.round(210.0f * deleteEase)));
						deleteOverlay = (overlayAlpha << 24) | 0x101010;
						float cx = rowLeft + (listWidth / 2.0f);
						float cy = drawY + (listRowHeight / 2.0f);
						guiGraphics.pose().pushMatrix();
						guiGraphics.pose().translate(cx, cy);
						guiGraphics.pose().scale(deleteScale, deleteScale);
						guiGraphics.pose().translate(-cx, -cy);
					}

					int bg = 0;
					if (showPreciseInvalid && isDropTarget) {
						bg = 0x1F3B0E0E;
					} else if (showPreciseMoveInto && isDropTarget) {
						bg = 0x1C2A3D33;
					} else if (showInvalidRow && isDropTarget) {
						bg = 0x663B0E0E;
					} else if (showDropIntoRow && isDropTarget) {
						bg = showDropIntoIntentOnly ? 0x1F2C3C31 : 0x263A4C3C;
					} else if (isSelected) {
						bg = 0x50335468;
					} else if (inMarquee) {
						bg = 0x3530627A;
			} else if (hovered) {
				bg = 0x2A2A2A2A;
			} else if (isMulti) {
				bg = 0x3330577A;
			}
			if (bg != 0) {
				guiGraphics.fill(rowLeft + 1, drawY, rowRight - 1, drawY + listRowHeight, scaleAlpha(bg, entryAnim));
			}
			if (dropSuccess) {
				double t = (nowMs - lastDropSuccessAtMs) / 260.0;
				int alpha = (int) Math.round(70 * Math.max(0.0, 1.0 - t));
				int glow = (alpha << 24) | 0x4C9AFF;
				guiGraphics.fill(rowLeft + 1, drawY, rowRight - 1, drawY + listRowHeight, scaleAlpha(glow, entryAnim));
			}
			boolean dimConvertHighlight = lastDimConvertHighlightId != null
				&& lastDimConvertHighlightId.equals(entry.waypoint.getId())
				&& (nowMs - lastDimConvertHighlightAtMs) < 2000L;
			if (dimConvertHighlight) {
				double t = (nowMs - lastDimConvertHighlightAtMs) / 2000.0;
				int alpha = (int) Math.round(80 * Math.max(0.0, 1.0 - t));
				int glow = (alpha << 24) | 0xB8FF6A;
				guiGraphics.fill(rowLeft + 1, drawY, rowRight - 1, drawY + listRowHeight, scaleAlpha(glow, entryAnim));
			}
			if (dropRejected) {
				int border = scaleAlpha(0xB0333333, entryAnim);
				guiGraphics.fill(rowLeft + 1, drawY, rowRight - 1, drawY + 1, border);
				guiGraphics.fill(rowLeft + 1, drawY + listRowHeight - 1, rowRight - 1, drawY + listRowHeight, border);
			}
					if (showPreciseInvalid && isDropTarget) {
						int border = scaleAlpha(0x805A2A2A, entryAnim);
						guiGraphics.fill(rowLeft + 1, drawY, rowRight - 1, drawY + 1, border);
						guiGraphics.fill(rowLeft + 1, drawY + listRowHeight - 1, rowRight - 1, drawY + listRowHeight, border);
					} else if (showPreciseMoveInto && isDropTarget) {
						int border = scaleAlpha(0x706FB0A0, entryAnim);
						guiGraphics.fill(rowLeft + 1, drawY, rowRight - 1, drawY + 1, border);
						guiGraphics.fill(rowLeft + 1, drawY + listRowHeight - 1, rowRight - 1, drawY + listRowHeight, border);
					} else if (showDropIntoRow && isDropTarget && !showDropIntoIntentOnly) {
						int border = scaleAlpha(0x6A7FB0A0, entryAnim);
						guiGraphics.fill(rowLeft + 1, drawY, rowRight - 1, drawY + 1, border);
						guiGraphics.fill(rowLeft + 1, drawY + listRowHeight - 1, rowRight - 1, drawY + listRowHeight, border);
					}

			int indentPixels = entry.indent * 14;

			int stripeColor = 0xFF000000 | (entry.waypoint.getColor() & 0xFFFFFF);
			if (isMulti && !isSelected) {
				stripeColor = 0xFF4C9AFF;
			}
			int stripeX0 = rowLeft + 2 + indentPixels;
			guiGraphics.fill(stripeX0, drawY + 4, stripeX0 + 2, drawY + listRowHeight - 4, scaleAlpha(stripeColor, entryAnim));
			if (isMulti) {
				int borderColor = scaleAlpha(0xFF4C9AFF, entryAnim);
				guiGraphics.fill(rowLeft + 1, drawY, rowRight - 1, drawY + 1, borderColor);
				guiGraphics.fill(rowLeft + 1, drawY + listRowHeight - 1, rowRight - 1, drawY + listRowHeight, borderColor);
				guiGraphics.fill(rowLeft + 1, drawY, rowLeft + 3, drawY + listRowHeight, borderColor);
				guiGraphics.fill(rowRight - 3, drawY, rowRight - 1, drawY + listRowHeight, borderColor);
			}

			int textX = rowLeft + listInnerPadding + indentPixels;

			boolean filterActive = searchBox != null && !searchBox.getValue().isBlank();
				if (entry.folderHeader) {
					String folderId = entry.waypoint != null ? entry.waypoint.getId() : null;
					boolean folded = (folderId != null && !filterActive && (foldedFolderIds.contains(folderId) || closingFolderIds.contains(folderId)))
						|| isHiddenInList(entry.waypoint);
					Identifier icon = folderIconTexture(folderId, folded);
					int tintArgb = 0xFF000000 | (entry.waypoint.getColor() & 0xFFFFFF);
					if (showDropIntoRow && isDropTarget) {
						tintArgb = brightenColor(tintArgb, 0.35f);
					}
					tintArgb = scaleAlpha(tintArgb, entryAnim);
				int iconW = Math.max(1, FOLDER_FOLD_BUTTON_W);
				int iconH = Math.max(1, FOLDER_FOLD_BUTTON_W);
				int iconX = textX;
				int iconY = drawY + (listRowHeight - iconH) / 2;
				blitTintedScaledFolderIcon(guiGraphics, icon, iconX, iconY, iconW, iconH, tintArgb);
				textX += FOLDER_FOLD_BUTTON_W + FOLDER_ICON_TEXT_GAP;
				} else if (entry.groupHeader) {
					String groupId = entry.waypoint != null ? entry.waypoint.getId() : null;
					boolean folded = (groupId != null && !filterActive && (foldedGroupIds.contains(groupId) || closingGroupIds.contains(groupId)))
						|| isHiddenInList(entry.waypoint);
					String glyph = folded ? ">" : "v";
					int glyphColor = showDropIntoRow && isDropTarget ? 0xFFEAF6FF : 0xFFB8B8B8;
					guiGraphics.drawString(this.font, Component.literal(glyph), textX, drawY + 7, scaleAlpha(glyphColor, entryAnim), false);
					textX += GROUP_FOLD_BUTTON_W;
				}

			IconElement.Source rowIconSource = rowIconSource(entry.waypoint);
			if (rowIconSource == IconElement.Source.FIRST_LETTER) {
				ModConfig cfg = wWaypointsClient.getConfig();
				String letter = entry.waypoint.getFirstLetterOrW();
				if (cfg != null && cfg.initialAlwaysCapitalize && letter != null && !letter.isEmpty()) {
					letter = letter.toUpperCase(Locale.ROOT);
				}
				if (letter == null) {
					letter = "";
				}
				int boxSize = 14;
				int boxX = textX;
				int boxY = drawY + Math.max(0, (listRowHeight - boxSize) / 2);
				guiGraphics.fill(boxX, boxY, boxX + boxSize, boxY + boxSize, scaleAlpha(0x20101010, entryAnim));
				int outlineColor = scaleAlpha(0xFF000000 | (entry.waypoint.getColor() & 0xFFFFFF), entryAnim);
				guiGraphics.renderOutline(boxX, boxY, boxSize, boxSize, outlineColor);
				int ly = boxY + Math.max(0, (boxSize - this.font.lineHeight) / 2) + 1;
				guiGraphics.drawCenteredString(this.font, Component.literal(letter), boxX + (boxSize / 2), ly, scaleAlpha(0xFFFFFFFF, entryAnim));
				textX += 18;
			} else if (rowIconSource == IconElement.Source.BLOCK) {
				int iconFadeMaskRgb = bg != 0 ? bg : 0x14101010;
				renderAnimatedRowIcon(guiGraphics, rowBlockIconId(entry.waypoint), textX, drawY + 3, entryAnim, clippedRow, iconFadeMaskRgb);
				textX += 18;
			} else if (rowIconSource == IconElement.Source.CUSTOM) {
				renderCustomIconPreview(guiGraphics, rowCustomIconFile(entry.waypoint), textX, drawY + 3, 16, 16);
				textX += 18;
			}

			String label = formatEntryLabel(entry);
			String sessionTag = "";
			int sessionTagColor = 0xFF7EDC98;
			String sendingTag = "";
			int sendingTagColor = 0xFF8FCBFF;
			float sendingTagAlpha = 1.0f;
			int contentRightX = rowRight - 8;
			int lockRenderSize = 16;
			int markerX = rowRight - (lockRenderSize + 8);
			int markerY = drawY + Math.max(0, (listRowHeight - lockRenderSize) / 2);
			boolean locked = entry.waypoint.isLocked();
			boolean showLock = locked;

			int labelRightLimit = rowRight - 6;
			if (showLock) {
				labelRightLimit = Math.min(labelRightLimit, markerX - 6);
			}

			int tagWidth = sessionTag.isEmpty() ? 0 : this.font.width(" " + sessionTag);
			int sendingTagWidth = sendingTag.isEmpty() ? 0 : this.font.width(" " + sendingTag);
			label = ellipsizeToWidth(label, Math.max(0, labelRightLimit - textX - tagWidth - sendingTagWidth));

			boolean hidden = isHiddenInList(entry.waypoint);
			int textColor = hidden ? 0xFF8FA0B3 : 0xFFE6E6E6;
			int labelY = drawY + 7;
			guiGraphics.drawString(this.font, Component.literal(label), textX, labelY, scaleAlpha(textColor, entryAnim), false);
			int suffixX = textX + this.font.width(label);
			if (!sessionTag.isEmpty()) {
				guiGraphics.drawString(this.font, Component.literal(" " + sessionTag), suffixX, labelY, scaleAlpha(sessionTagColor, entryAnim), false);
				suffixX += this.font.width(" " + sessionTag);
			}
			if (!sendingTag.isEmpty()) {
				guiGraphics.drawString(
					this.font,
					Component.literal(" " + sendingTag),
					suffixX,
					labelY,
					scaleAlpha(sendingTagColor, entryAnim * sendingTagAlpha),
					false
				);
				suffixX += this.font.width(" " + sendingTag);
			}
			if (hidden && label != null && !label.isEmpty()) {
				int labelW = this.font.width(label);
				int strikeY = labelY + Math.max(1, this.font.lineHeight / 2);
				int strikeX0 = textX;
				int strikeX1 = Math.min(labelRightLimit, textX + labelW);
				if (strikeX1 > strikeX0) {
					guiGraphics.fill(strikeX0, strikeY, strikeX1, strikeY + 1, scaleAlpha(0xFF5A6068, entryAnim));
				}
			}
					if (showDropIntoRow && isDropTarget && !showDropIntoIntentOnly) {
						String arrow = ">";
						int arrowX = rowRight - 10;
						if (showLock && arrowX > markerX - 10) {
							arrowX = markerX - 10;
						}
						guiGraphics.drawString(this.font, Component.literal(arrow), arrowX, drawY + 7, scaleAlpha(0xFFB9E6C8, entryAnim), false);
					}
					if (showLock) {
						renderLockIcon(guiGraphics, markerX, markerY, lockRenderSize, lockRenderSize, entry.waypoint.getColor(), entryAnim);
					}
					if (deleting) {
						// Fade-out by covering with the list background color (keeps changes localized and avoids touching all draw calls).
						if (deleteOverlay != 0) {
							guiGraphics.fill(rowLeft + 1, drawY, rowRight - 1, drawY + listRowHeight, deleteOverlay);
						}
						guiGraphics.pose().popMatrix();
					}
					if (clippedRow) {
						guiGraphics.disableScissor();
					}
				}

				if (showInsertionLine && dropTarget != null && resolved != null) {
					int lineY = dropTarget.dropAfter ? (resolved.rowY + listRowHeight) : resolved.rowY;
					if (showMoveIntoLine && dropTarget.entry != null && (dropTarget.entry.folderHeader || dropTarget.entry.groupHeader) && layoutRowTops != null) {
						int targetIndex = listEntries.indexOf(dropTarget.entry);
						if (targetIndex >= 0 && targetIndex < listEntries.size()) {
							int baseIndent = dropTarget.entry.indent;
							int endIndex = targetIndex;
							for (int i = targetIndex + 1; i < listEntries.size(); i++) {
								ListEntry entry = listEntries.get(i);
								if (entry == null || entry.indent <= baseIndent) {
									break;
								}
								endIndex = i;
							}
							lineY = (int) Math.round(layoutRowTops[endIndex] + listRowHeight);
						}
					}
					int lineX0 = listLeft + 6;
					int lineX1 = listLeft + listWidth - 6;
					guiGraphics.fill(lineX0, lineY, lineX1, lineY + 1, 0xFF8AD7FF);
					guiGraphics.fill(lineX0, lineY - 1, lineX1, lineY, 0x804C9AFF);
				}

				if (marqueeDragging) {
					renderMarquee(guiGraphics);
				}

				if (draggingActive && draggingEntry != null) {
					renderDragPreview(guiGraphics, mouseX, mouseY, draggingEntry, multiDragging, showInvalid);
				}
			}

			if (listEntries.isEmpty()) {
				guiGraphics.drawString(this.font, Component.literal("No waypoints yet"), listLeft + 8, listTop + 6, 0xFFAAAAAA, false);
			}
		} finally {
			guiGraphics.disableScissor();
		}
		renderListScrollbar(guiGraphics);
	}

	private void renderAnimatedRowIcon(GuiGraphics guiGraphics, String iconId, int x, int y, float entryAnim, boolean clippedRow, int fadeMaskRgb) {
		if (guiGraphics == null) {
			return;
		}
		float t = Mth.clamp(entryAnim, 0.0f, 1.0f);
		if (t <= 0.0f) {
			return;
		}
		// Item icons are rendered through a different pipeline and can visually pop during row reveal.
		// Keep the icon tied to the row animation by easing scale and masking until it is nearly fully revealed.
		float eased = easeOutCubic(t);
		float scale = 0.88f + (0.12f * eased);
		guiGraphics.pose().pushMatrix();
		float cx = x + 8.0f;
		float cy = y + 8.0f;
		guiGraphics.pose().translate(cx, cy);
		guiGraphics.pose().scale(scale, scale);
		guiGraphics.pose().translate(-cx, -cy);
		int iconArgb = scaleAlpha(0xFFFFFFFF, t);
		try {
			WaypointIcons.renderIcon(guiGraphics, iconId, x, y, 16, iconArgb);
		} catch (Exception ignored) {
		}
		guiGraphics.pose().popMatrix();
		int maskAlpha = Math.max(0, Math.min(255, Math.round((1.0f - t) * 160.0f)));
		if (maskAlpha > 0) {
			guiGraphics.fill(x, y, x + 16, y + 16, (maskAlpha << 24) | (fadeMaskRgb & 0x00FFFFFF));
		}
	}

	private void renderDragPreview(GuiGraphics guiGraphics, double mouseX, double mouseY, ListEntry entry, boolean multiDragging, boolean showInvalid) {
		if (guiGraphics == null || entry == null || entry.waypoint == null) {
			return;
		}
		if (multiDragging) {
			int count = dragSelectionIds.isEmpty() ? multiSelectedIds.size() : dragSelectionIds.size();
			String badge = "x" + count;
			int badgeSize = Math.max(18, this.font.width(badge) + 10);
			int badgeX = (int) Math.round(mouseX - (badgeSize / 2.0));
			int badgeY = (int) Math.round(mouseY - (badgeSize / 2.0));
			int badgeBg = showInvalid ? 0xFF6A2A2A : 0xFF2B3C4F;
			guiGraphics.fill(badgeX, badgeY, badgeX + badgeSize, badgeY + badgeSize, badgeBg);
			guiGraphics.renderOutline(badgeX, badgeY, badgeSize, badgeSize, 0xFF7FA9D4);
			int textY = badgeY + Math.max(0, (badgeSize - this.font.lineHeight) / 2) + 1;
			guiGraphics.drawCenteredString(this.font, Component.literal(badge), badgeX + (badgeSize / 2), textY, 0xFFE6F1FF);
			return;
		}

		int indentPixels = entry.indent * 14;
		String label = formatEntryLabel(entry);
		int maxLabelW = Math.min(listWidth - 40, 240);
		label = ellipsizeToWidth(label, maxLabelW);
		int labelW = this.font.width(label);

		int contentX = listInnerPadding + indentPixels;
		int extra = 0;
		if (entry.folderHeader) {
			extra += FOLDER_FOLD_BUTTON_W + FOLDER_ICON_TEXT_GAP;
		} else if (entry.groupHeader) {
			extra += GROUP_FOLD_BUTTON_W;
		}
		IconElement.Source rowIconSource = rowIconSource(entry.waypoint);
		boolean showInitial = rowIconSource == IconElement.Source.FIRST_LETTER;
		boolean showIcon = rowIconSource == IconElement.Source.BLOCK;
		boolean showCustomIcon = rowIconSource == IconElement.Source.CUSTOM;
		if (showInitial || showIcon || showCustomIcon) {
			extra += 18;
		}
		int previewW = Math.max(80, contentX + extra + labelW + 10);
		int clampOffsetX = (int) Math.min(dragClickOffsetX, Math.max(6, previewW - 6));
		int previewX = (int) Math.round(mouseX - clampOffsetX);
		int previewY = (int) Math.round(mouseY - dragClickOffsetY);
		int previewH = listRowHeight;
		int textX = previewX + contentX;

		guiGraphics.fill(previewX + 2, previewY + 2, previewX + previewW + 2, previewY + previewH + 2, 0x66000000);
		guiGraphics.fill(previewX, previewY, previewX + previewW, previewY + previewH, 0xCC1B232B);
		guiGraphics.fill(previewX, previewY, previewX + previewW, previewY + 1, 0x805D86A8);
		guiGraphics.fill(previewX, previewY + previewH - 1, previewX + previewW, previewY + previewH, 0x805D86A8);

		int stripeX0 = previewX + 2 + indentPixels;
		int stripeColor = 0xFF000000 | (entry.waypoint.getColor() & 0xFFFFFF);
		guiGraphics.fill(stripeX0, previewY + 4, stripeX0 + 2, previewY + previewH - 4, stripeColor);

		if (entry.folderHeader) {
			Identifier icon = FOLDER_OPEN_ICON_TEX;
			int tintArgb = brightenColor(0xFF000000 | (entry.waypoint.getColor() & 0xFFFFFF), 0.2f);
			int iconW = Math.max(1, Math.min(FOLDER_FOLD_BUTTON_W, previewH - 6));
			int iconH = iconW;
			int iconX = textX + 1;
			int iconY = previewY + (previewH - iconH) / 2;
			blitTintedScaledFolderIcon(guiGraphics, icon, iconX, iconY, iconW, iconH, tintArgb);
			textX += FOLDER_FOLD_BUTTON_W + FOLDER_ICON_TEXT_GAP;
		} else if (entry.groupHeader) {
			String glyph = ">";
			guiGraphics.drawString(this.font, Component.literal(glyph), textX, previewY + 7, 0xFFB8B8B8, false);
			textX += GROUP_FOLD_BUTTON_W;
		}

		if (showInitial) {
			ModConfig cfg = wWaypointsClient.getConfig();
			String letter = entry.waypoint.getFirstLetterOrW();
			if (cfg != null && cfg.initialAlwaysCapitalize && letter != null && !letter.isEmpty()) {
				letter = letter.toUpperCase(Locale.ROOT);
			}
			if (letter == null) {
				letter = "";
			}
			int boxSize = 14;
			int boxX = textX;
			int boxY = previewY + Math.max(0, (previewH - boxSize) / 2);
			guiGraphics.fill(boxX, boxY, boxX + boxSize, boxY + boxSize, 0x20101010);
			int outlineColor = 0xFF000000 | (entry.waypoint.getColor() & 0xFFFFFF);
			guiGraphics.renderOutline(boxX, boxY, boxSize, boxSize, outlineColor);
			int ly = boxY + Math.max(0, (boxSize - this.font.lineHeight) / 2) + 1;
			guiGraphics.drawCenteredString(this.font, Component.literal(letter), boxX + (boxSize / 2), ly, 0xFFFFFFFF);
			textX += 18;
		} else if (showIcon) {
			int iconX = textX;
			int iconY = previewY + 3;
			// Item icons are deferred through the GUI render state, so list scissor will not clip them reliably.
			// Only enqueue the drag-preview icon while the full 16x16 box remains inside the visible list viewport.
			if (isRectFullyInsideListViewport(iconX, iconY, 16, 16)) {
				try {
					WaypointIcons.renderIcon(guiGraphics, rowBlockIconId(entry.waypoint), iconX, iconY);
				} catch (Exception ignored) {
				}
			}
			textX += 18;
		} else if (showCustomIcon) {
			renderCustomIconPreview(guiGraphics, rowCustomIconFile(entry.waypoint), textX, previewY + 3, 16, 16);
			textX += 18;
		}

		int labelY = previewY + 7;
		guiGraphics.drawString(this.font, Component.literal(label), textX, labelY, 0xFFE6E6E6, false);

		if (showInvalid) {
			int border = 0xFF7A2A2A;
			guiGraphics.fill(previewX, previewY, previewX + previewW, previewY + 1, border);
			guiGraphics.fill(previewX, previewY + previewH - 1, previewX + previewW, previewY + previewH, border);
		}
	}

	private boolean isRectFullyInsideListViewport(int x, int y, int w, int h) {
		return x >= listLeft
			&& y >= listTop
			&& x + w <= listLeft + listWidth
			&& y + h <= listTop + listHeight;
	}














	private void requestEditorSkinLookup(
		Minecraft mc,
		UUID lookupUuid,
		String lookupName,
		String textureValue,
		String textureSignature,
		boolean localEditor
	) {
		if (mc == null || lookupUuid == null || editorSkinLookupInFlight.contains(lookupUuid)) {
			return;
		}
		editorSkinLookupInFlight.add(lookupUuid);
		// GameProfile name must never be null; UUID is the identity key for skin lookup.
		String profileName = isLikelyMinecraftName(lookupName) ? lookupName : lookupUuid.toString();
		if (profileName == null || profileName.isBlank()) {
			profileName = "player";
		}
		// Mojang authlib 7+ PropertyMap is immutable (it copies into ImmutableMultimap in ctor).
		Multimap<String, Property> props = LinkedHashMultimap.create();
		if (textureValue != null && !textureValue.isBlank()) {
			Property textures = (textureSignature != null && !textureSignature.isBlank())
				? new Property("textures", textureValue, textureSignature)
				: new Property("textures", textureValue);
			props.put("textures", textures);
		}
		PropertyMap properties = props.isEmpty() ? PropertyMap.EMPTY : new PropertyMap(props);
		GameProfile profile = new GameProfile(lookupUuid, profileName, properties);
		mc.getSkinManager().get(profile).whenComplete((opt, err) -> {
			mc.execute(() -> {
				editorSkinLookupInFlight.remove(lookupUuid);
				if (err != null || opt == null || opt.isEmpty()) {
					return;
				}
				PlayerSkin resolved = opt.get();
				if (resolved == null) {
					return;
				}
				if (!isLikelyDefaultRemoteSkin(resolved, lookupUuid, mc)) {
					editorSkinByUuid.put(lookupUuid, resolved);
					refreshRequested = true;
				}
			});
		});
	}

	private static UUID resolveLocalUuid(Minecraft mc) {
		if (mc == null) {
			return null;
		}
		if (mc.getUser() != null && mc.getUser().getProfileId() != null) {
			UUID fromUser = parseUuidOrNull(mc.getUser().getProfileId().toString());
			if (fromUser != null) {
				return fromUser;
			}
		}
		if (mc.player != null && mc.player.getUUID() != null) {
			return mc.player.getUUID();
		}
		return null;
	}

	private boolean isLikelyDefaultRemoteSkin(PlayerSkin skin, UUID uuid, Minecraft mc) {
		if (skin == null) {
			return true;
		}
		if (uuid == null) {
			return false;
		}
		try {
			PlayerSkin fallback = DefaultPlayerSkin.get(uuid);
			if (fallback != null && fallback.body() != null && skin.body() != null && fallback.body().equals(skin.body())) {
				// Keep local/default-player legit skin rendering untouched.
				if (mc != null && mc.player != null && uuid.equals(mc.player.getUUID())) {
					return false;
				}
				return true;
			}
		} catch (Throwable ignored) {
		}
		return false;
	}

	private static boolean isLikelyMinecraftName(String raw) {
		if (raw == null || raw.isBlank()) {
			return false;
		}
		String trimmed = raw.trim();
		if (trimmed.length() < 3 || trimmed.length() > 16) {
			return false;
		}
		for (int i = 0; i < trimmed.length(); i++) {
			char c = trimmed.charAt(i);
			if (!(c == '_' || Character.isLetterOrDigit(c))) {
				return false;
			}
		}
		return true;
	}

	private static UUID parseUuidOrNull(String raw) {
		if (raw == null || raw.isBlank()) {
			return null;
		}
		String trimmed = raw.trim();
		try {
			return UUID.fromString(trimmed);
		} catch (Exception ignored) {
		}
		String undashed = trimmed.replace("-", "");
		if (undashed.length() == 32) {
			String dashed = undashed.replaceFirst(
				"([0-9a-fA-F]{8})([0-9a-fA-F]{4})([0-9a-fA-F]{4})([0-9a-fA-F]{4})([0-9a-fA-F]{12})",
				"$1-$2-$3-$4-$5"
			);
			try {
				return UUID.fromString(dashed);
			} catch (Exception ignored) {
			}
		}
		return null;
	}

	private Identifier folderIconTexture(String folderId, boolean folded) {
		if (folderId == null) {
			return folded ? FOLDER_CLOSED_ICON_TEX : FOLDER_OPEN_ICON_TEX;
		}
		float progress = getFolderAnimProgressEased(folderId);
		if (progress <= 0.15f) {
			return FOLDER_CLOSED_ICON_TEX;
		}
		if (progress >= 0.85f) {
			return FOLDER_OPEN_ICON_TEX;
		}
		return FOLDER_HALF_ICON_TEX;
	}

	private boolean isFolderToggleAnimating() {
		if (folderToggleAnimTargetOpen == null) {
			return false;
		}
		Boolean expectedTarget = folderToggleAnimTargetOpen;
		folderToggleAnimFolderIds.removeIf(id -> !expectedTarget.equals(folderAnimTargets.get(id)));
		folderToggleAnimGroupIds.removeIf(id -> !expectedTarget.equals(groupAnimTargets.get(id)));
		if (folderToggleAnimFolderIds.isEmpty() && folderToggleAnimGroupIds.isEmpty()) {
			clearFolderToggleAnimationTracking();
			return false;
		}
		return true;
	}

	private Identifier folderToggleIconTexture() {
		if (isFolderToggleAnimating()) {
			return FOLDER_HALF_ICON_TEX;
		}
		return isFolderToggleOpen() ? FOLDER_OPEN_ICON_TEX : FOLDER_CLOSED_ICON_TEX;
	}

	private void setFolderToggleAnimationTracking(Set<String> folderIds, Set<String> groupIds, boolean open) {
		folderToggleAnimFolderIds.clear();
		folderToggleAnimGroupIds.clear();
		if (folderIds != null) {
			folderToggleAnimFolderIds.addAll(folderIds);
		}
		if (groupIds != null) {
			folderToggleAnimGroupIds.addAll(groupIds);
		}
		if (folderToggleAnimFolderIds.isEmpty() && folderToggleAnimGroupIds.isEmpty()) {
			folderToggleAnimTargetOpen = null;
			return;
		}
		folderToggleAnimTargetOpen = open;
	}

	private void clearFolderToggleAnimationTracking() {
		folderToggleAnimFolderIds.clear();
		folderToggleAnimGroupIds.clear();
		folderToggleAnimTargetOpen = null;
	}

	private static void blitTintedScaledIcon(
		GuiGraphics guiGraphics,
		Identifier texture,
		int x,
		int y,
		int drawW,
		int drawH,
		int textureSize,
		int tintArgb
	) {
		if (guiGraphics == null || texture == null || drawW <= 0 || drawH <= 0 || textureSize <= 0) {
			return;
		}
		guiGraphics.pose().pushMatrix();
		guiGraphics.pose().translate(x, y);
		guiGraphics.pose().scale(drawW / (float) textureSize, drawH / (float) textureSize);
		guiGraphics.blit(
			RenderPipelines.GUI_TEXTURED,
			texture,
			0,
			0,
			0.0f,
			0.0f,
			textureSize,
			textureSize,
			textureSize,
			textureSize,
			tintArgb
		);
		guiGraphics.pose().popMatrix();
	}

	private static void blitTintedScaledFolderIcon(
		GuiGraphics guiGraphics,
		Identifier texture,
		int x,
		int y,
		int drawW,
		int drawH,
		int tintArgb
	) {
		if (guiGraphics == null || texture == null || drawW <= 0 || drawH <= 0) {
			return;
		}
		blitTintedScaledIcon(guiGraphics, texture, x, y, drawW, drawH, FOLDER_ICON_TEX_SIZE, tintArgb);
	}

	private static void blitTintedScaledLockIcon(
		GuiGraphics guiGraphics,
		Identifier texture,
		int x,
		int y,
		int drawW,
		int drawH,
		int tintArgb
	) {
		if (guiGraphics == null || texture == null || drawW <= 0 || drawH <= 0) {
			return;
		}
		blitTintedScaledIcon(guiGraphics, texture, x, y, drawW, drawH, LOCK_ICON_TEX_SIZE, tintArgb);
	}

	private static void renderLockIcon(GuiGraphics guiGraphics, int x, int y, int w, int h, int tintRgb, float alpha) {
		if (guiGraphics == null || w <= 0 || h <= 0) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc == null) {
			return;
		}
		if (lockIconPresent == null || !lockIconPresent) {
			try {
				lockIconPresent = mc.getResourceManager().getResource(LOCK_ICON_TEX).isPresent();
			} catch (Throwable t) {
				lockIconPresent = false;
			}
		}
		if (!lockIconPresent) {
			return;
		}
		int rgb = tintRgb & 0xFFFFFF;
		int a = Math.max(0, Math.min(255, Math.round(255.0f * alpha)));
		blitTintedScaledLockIcon(guiGraphics, LOCK_ICON_TEX, x, y, w, h, (a << 24) | rgb);
	}

	private void renderListScrollbar(GuiGraphics guiGraphics) {
		ensureLayoutCache();
		int contentHeight = (int) Math.round(layoutContentHeight);
		int scrollHeight = contentHeight + listScrollPadding;
		if (scrollHeight <= listHeight) {
			return;
		}
		int trackX = listLeft + listWidth - 4;
		int trackTop = listTop + 2;
		int trackBottom = listTop + listHeight - 2;
		int trackHeight = trackBottom - trackTop;
		int thumbHeight = Math.max(22, (int) Math.round((double) listHeight / (double) scrollHeight * trackHeight));
		int maxScroll = Math.max(1, scrollHeight - listHeight);
		int thumbY = trackTop + (int) Math.round((listScroll / maxScroll) * (trackHeight - thumbHeight));

		guiGraphics.fill(trackX, trackTop, trackX + 2, trackBottom, 0x3FFFFFFF);
		guiGraphics.fill(trackX, thumbY, trackX + 2, thumbY + thumbHeight, 0xB0FFFFFF);
	}

	private void openContextMenu(ListEntry entry, int mouseX, int mouseY) {
		List<Waypoint> selection = getContextSelection(entry);
		contextMenuActions.clear();
		contextMenuEntry = entry;
		boolean hasSelection = !selection.isEmpty();

		if (entry == null && !hasSelection) {
			boolean root = nav() == null || nav().activeType() == WaypointMenuNavigation.ScopeType.ROOT;
			contextMenuActions.add(new ContextAction("Create Waypoint", false, this::createQuickWaypointFromContext));
			if (root) {
				contextMenuActions.add(new ContextAction("New Folder", false, this::createFolderFromContext));
			}
			contextMenuActions.add(new ContextAction("Use template...", false, this::openTemplatePicker));
		}

		if (entry != null && entry.waypoint.getType() == Waypoint.Type.GROUP) {
			// Group rows are always expanded now.
			if (canCreateTemplateFromGroup(entry.waypoint)) {
				contextMenuActions.add(new ContextAction("Create template", false, () -> createTemplateFromGroup(entry.waypoint)));
			}
		} else if (hasSelection) {
			Waypoint teleportTarget = getTeleportContextTarget(entry, selection);
			if (teleportTarget != null && canTeleportFromContextMenu()) {
				contextMenuActions.add(new ContextAction("Teleport", false, () -> teleportToWaypoint(teleportTarget)));
			}
			if (selection.size() == 1 && entry != null && entry.waypoint != null
				&& !wWaypointsClient.waypointManager.isLockedIncludingContainers(entry.waypoint)) {
				String convertLabel = conversionLabelForWaypoint(entry.waypoint);
				DimensionOption convertTarget = conversionTargetForWaypoint(entry.waypoint);
				if (convertLabel != null && convertTarget != null) {
					contextMenuActions.add(new ContextAction(convertLabel, false, () -> copyWaypointToConvertedDimensionAndNavigate(entry.waypoint, convertTarget)));
				}
			}
		}

		if (hasSelection) {
			boolean anyHideable = selection.stream().anyMatch(WaypointListScreen::isHideableInList);
			if (anyHideable) {
				boolean allHidden = selection.stream().filter(WaypointListScreen::isHideableInList).allMatch(WaypointListScreen::isHiddenInList);
				contextMenuActions.add(new ContextAction(allHidden ? "Unhide" : "Hide", false, () -> setHidden(selection, !allHidden)));
			}
			boolean allLocked = selection.stream().allMatch(Waypoint::isLocked);
			contextMenuActions.add(new ContextAction(allLocked ? "Unlock" : "Lock", false, () -> toggleLockSelection(selection)));

			List<MultiAction> actions = getAvailableMultiActions(selection);
			for (MultiAction action : actions) {
				contextMenuActions.add(new ContextAction(action.label, false, () -> applyMultiAction(action, selection)));
			}

			boolean allClumps = selection.size() >= 2 && selection.stream().allMatch(w -> w != null && w.getType() == Waypoint.Type.CLUMP);
			if (allClumps) {
				contextMenuActions.add(new ContextAction("Combine clumps", false, () -> combineSelectedClumps(selection)));
			}

			String groupId = commonGroupId(selection);
			if (groupId != null) {
				contextMenuActions.add(new ContextAction("Remove from Group", false, CONTEXT_ACTION_ORANGE, () -> removeFromGroup(groupId, selection)));
			}
			String folderId = commonFolderId(selection);
			if (folderId != null) {
				if (!isDeathsFolderId(folderId)) {
					contextMenuActions.add(new ContextAction("Remove from Folder", false, CONTEXT_ACTION_ORANGE, () -> removeFromFolder(folderId, selection)));
				}
			}

			String deleteLabel = selection.size() > 1 ? "Delete Selected" : "Delete Waypoint";
			if (selection.size() == 1 && entry != null && entry.waypoint.getType() == Waypoint.Type.GROUP) {
				deleteLabel = "Delete Group";
			}
			if (selection.size() == 1 && entry != null && entry.waypoint.getType() == Waypoint.Type.FOLDER) {
				deleteLabel = "Delete Folder";
			}
			contextMenuActions.add(new ContextAction(deleteLabel, true, () -> deleteSelection(selection)));
		}
		if (contextMenuActions.isEmpty()) {
			return;
		}

		contextMenuX = mouseX;
		contextMenuY = mouseY;
		contextMenuOpen = true;
	}

	private boolean canTeleportFromContextMenu() {
		if (this.minecraft == null || this.minecraft.player == null || this.minecraft.player.connection == null) {
			return false;
		}
		return canTeleportWithCurrentPlayer(this.minecraft.player);
	}

	private static boolean canTeleportWithCurrentPlayer(net.minecraft.client.player.LocalPlayer player) {
		if (player == null) {
			return false;
		}
		net.minecraft.server.permissions.PermissionSet perms = player.permissions();
		boolean hasOp = player.canUseGameMasterBlocks()
			|| (perms != null && perms.hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER));
		return hasOp && (player.isCreative() || player.isSpectator());
	}

	private static Waypoint getTeleportContextTarget(ListEntry entry, List<Waypoint> selection) {
		if (selection == null || selection.isEmpty()) return null;
		// Disable teleport if multi-select is active with 2+ waypoints (right-click should not teleport).
		if (selection.size() > 1) return null;
		Waypoint only = selection.getFirst();
		return isTeleportableInList(only) ? only : null;
	}

	private void teleportToWaypoint(Waypoint waypoint) {
		if (waypoint == null || this.minecraft == null || this.minecraft.player == null || this.minecraft.player.connection == null) {
			return;
		}
		BlockPos pos = waypoint.getPosition();
		if (pos == null) return;
		DimensionOption targetDimension = getMenuDimensionForActions();
		String dimensionId = targetDimension != null ? targetDimension.dimensionId : null;

		if (waypoint.getType() == Waypoint.Type.CLUMP) {
			double[] avg = wWaypointsClient.waypointManager != null ? wWaypointsClient.waypointManager.clumpAverage(waypoint.getId()) : null;
			double x = avg != null ? (avg[0] + 0.5) : (pos.getX() + 0.5);
			double y = avg != null ? avg[1] : pos.getY();
			double z = avg != null ? (avg[2] + 0.5) : (pos.getZ() + 0.5);
			// Bump Y by +1 so the player doesn't end up inside the clump blocks.
			String command = String.format(Locale.US, "tp %.3f %.3f %.3f", x, y + 1.0, z);
			if (dimensionId != null && !dimensionId.isBlank()) {
				command = "execute in " + dimensionId + " run " + command;
			}
			this.minecraft.player.connection.sendCommand(command);
			return;
		}

		int x = pos.getX();
		int y = pos.getY() + 1;
		int z = pos.getZ();
		String command = "tp " + x + " " + y + " " + z;
		if (dimensionId != null && !dimensionId.isBlank()) {
			command = "execute in " + dimensionId + " run " + command;
		}
		this.minecraft.player.connection.sendCommand(command);
	}

	private static boolean isTeleportableInList(Waypoint waypoint) {
		if (waypoint == null) {
			return false;
		}
		return waypoint.getType() == Waypoint.Type.NORMAL || waypoint.getType() == Waypoint.Type.CLUMP;
	}

	private static boolean isHideableInList(Waypoint waypoint) {
		if (waypoint == null) {
			return false;
		}
		return waypoint.getType() == Waypoint.Type.NORMAL
			|| waypoint.getType() == Waypoint.Type.CLUMP
			|| waypoint.getType() == Waypoint.Type.GROUP
			|| waypoint.getType() == Waypoint.Type.FOLDER;
	}

	private void setHidden(List<Waypoint> selection, boolean hidden) {
		if (selection == null || selection.isEmpty()) {
			return;
		}
		boolean changed = false;
		for (Waypoint wp : selection) {
			if (!isHideableInList(wp)) continue;
			boolean curHidden = wp.isHidden() || wp.getDisplayMode() == Waypoint.DisplayMode.HIDDEN;
			if (curHidden != hidden) {
				changed = true;
				break;
			}
		}
		if (!changed) {
			return;
		}

		pushUndoState();
		changed = false;
		boolean foldChanged = false;
		for (Waypoint wp : selection) {
			if (!isHideableInList(wp)) continue;
			if (hidden) {
				if (!wp.isHidden()) {
					wp.setHidden(true);
					changed = true;
				}
				if (wp.getType() == Waypoint.Type.GROUP) {
					if (!foldedGroupIds.contains(wp.getId())) {
						foldedGroupIds.add(wp.getId());
						foldChanged = true;
					}
				} else if (wp.getType() == Waypoint.Type.FOLDER) {
					if (!foldedFolderIds.contains(wp.getId())) {
						foldedFolderIds.add(wp.getId());
						foldChanged = true;
					}
				}
			} else {
				if (wp.isHidden()) {
					wp.setHidden(false);
					changed = true;
				}
				if (wp.getDisplayMode() == Waypoint.DisplayMode.HIDDEN) {
					wp.setDisplayMode(wp.getType() == Waypoint.Type.GROUP ? Waypoint.DisplayMode.LABEL_ONLY : Waypoint.DisplayMode.BOTH);
					changed = true;
				}
				if (wp.getType() == Waypoint.Type.GROUP) {
					if (foldedGroupIds.remove(wp.getId())) {
						foldChanged = true;
					}
				} else if (wp.getType() == Waypoint.Type.FOLDER) {
					if (foldedFolderIds.remove(wp.getId())) {
						foldChanged = true;
					}
				}
			}
		}
		if (!changed && !foldChanged) {
			return;
		}
		if (foldChanged) {
			persistFoldedGroupsForCurrentContext();
			persistFoldedFoldersForCurrentContext();
		}
		markDirty();
		wWaypointsClient.saveWaypoints();
		refreshWaypointsList();
		requestRefresh();
	}

	private void openTemplatePicker() {
		if (this.minecraft == null) {
			return;
		}
		this.minecraft.setScreen(new TemplateEditorScreen(this, this::refreshWaypointsList));
	}

	private void createTemplateFromGroup(Waypoint group) {
		if (this.minecraft == null || group == null) {
			return;
		}
		final int mx = contextMenuX;
		final int my = contextMenuY;
		String base = group.getName() != null ? stripTrailingCountSuffix(group.getName().trim()) : "";
		if (base.isBlank()) {
			base = "Group";
		}
		this.minecraft.setScreen(new TemplateCreateScreen(this, base, entered -> {
			String name = wWaypointsClient.createTemplateFromGroup(group, entered);
			if (name != null && !name.isBlank()) {
				showStatusToastAtMouse("Template saved: " + name, mx, my);
			}
		}));
	}

	private static String stripTrailingCountSuffix(String name) {
		if (name == null) return "";
		String n = name.trim();
		if (!n.endsWith(")")) return n;
		int open = n.lastIndexOf('(');
		if (open < 0) return n;
		String inner = n.substring(open + 1, n.length() - 1).trim();
		if (inner.isEmpty()) return n;
		for (int i = 0; i < inner.length(); i++) {
			if (!Character.isDigit(inner.charAt(i))) return n;
		}
		String before = n.substring(0, open).trim();
		return before.isEmpty() ? n : before;
	}

	private void refreshWaypointsList() {
		applySearchFilter();
		rebuildList();
		updateActionButtons();
	}

	private boolean canCreateTemplateFromGroup(Waypoint group) {
		if (group == null || group.getType() != Waypoint.Type.GROUP || this.minecraft == null || this.minecraft.player == null) {
			return false;
		}
		ModConfig cfg = wWaypointsClient.getConfig();
		double cutoff = cfg != null ? Math.max(0.0, cfg.groupCollapseDistance) : 0.0;
		if (group.hasGroupCollapseDistanceOverride()) {
			cutoff = Math.max(0.0, group.getGroupCollapseDistanceOverride());
		}
		if (cutoff <= 0.0) {
			return false;
		}
		GroupData data = wWaypointsClient.waypointManager.getGroupData(group.getId());
		if (data == null || data.size() <= 0) {
			return false;
		}
		double px = this.minecraft.player.getX();
		double py = this.minecraft.player.getY();
		double pz = this.minecraft.player.getZ();
		double cutoffSq = cutoff * cutoff;
		for (String memberId : data.getMemberIds()) {
			Waypoint wp = wWaypointsClient.waypointManager.getById(memberId);
			if (wp == null || wp.getType() == Waypoint.Type.GROUP) continue;
			BlockPos p = wp.getPosition();
			double dx = (p.getX() + 0.5) - px;
			double dy = (p.getY() + 0.5) - py;
			double dz = (p.getZ() + 0.5) - pz;
			double distSq = dx * dx + dy * dy + dz * dz;
			if (distSq <= cutoffSq) {
				return true;
			}
		}
		return false;
	}

	private void closeContextMenu() {
		contextMenuOpen = false;
		contextMenuEntry = null;
		contextMenuActions.clear();
	}

	private List<Waypoint> getContextSelection(ListEntry entry) {
		if (!multiSelectedIds.isEmpty()) {
			return getMultiSelectedWaypoints();
		}
		if (entry != null) {
			return List.of(entry.waypoint);
		}
		if (selected != null) {
			return List.of(selected);
		}
		return List.of();
	}

	private boolean handleContextMenuClick(double mouseX, double mouseY) {
		if (!contextMenuOpen || contextMenuActions.isEmpty()) {
			return false;
		}
		int menuX = contextMenuLeft();
		int menuY = contextMenuTop();
		int width = contextMenuWidth();
		int height = contextMenuHeight();
		if (mouseX < menuX || mouseX > menuX + width || mouseY < menuY || mouseY > menuY + height) {
			return false;
		}
		int rowIndex = (int) ((mouseY - menuY - contextPad) / contextRowHeight);
		if (rowIndex < 0 || rowIndex >= contextMenuActions.size()) {
			return true;
		}
		ContextAction action = contextMenuActions.get(rowIndex);
		action.action.run();
		closeContextMenu();
		return true;
	}

	private boolean isMouseOverContextMenu(double mouseX, double mouseY) {
		if (!contextMenuOpen || contextMenuActions.isEmpty()) {
			return false;
		}
		int menuX = contextMenuLeft();
		int menuY = contextMenuTop();
		int width = contextMenuWidth();
		int height = contextMenuHeight();
		return mouseX >= menuX && mouseX <= menuX + width && mouseY >= menuY && mouseY <= menuY + height;
	}

	private void renderContextMenu(GuiGraphics guiGraphics, int mouseX, int mouseY) {
		if (!contextMenuOpen || contextMenuActions.isEmpty()) {
			return;
		}
		guiGraphics.pose().pushMatrix();
		int menuX = contextMenuLeft();
		int menuY = contextMenuTop();
		int width = contextMenuWidth();
		int height = contextMenuHeight();
		guiGraphics.fill(menuX, menuY, menuX + width, menuY + height, 0xE0101010);
		guiGraphics.fill(menuX, menuY, menuX + width, menuY + 1, 0xFF4C9AFF);
		guiGraphics.fill(menuX, menuY + height - 1, menuX + width, menuY + height, 0xFF4C9AFF);

		int rowY = menuY + contextPad;
		for (int i = 0; i < contextMenuActions.size(); i++) {
			ContextAction action = contextMenuActions.get(i);
			boolean hovered = mouseX >= menuX && mouseX <= menuX + width && mouseY >= rowY && mouseY <= rowY + contextRowHeight;
			if (hovered) {
				guiGraphics.fill(menuX + 1, rowY, menuX + width - 1, rowY + contextRowHeight, 0x2A4C9AFF);
			}
			int color = action.colorOverride != -1 ? action.colorOverride : (action.destructive ? 0xFFDD6B6B : 0xFFE6E6E6);
			guiGraphics.drawString(this.font, Component.literal(action.label), menuX + contextHpad, rowY + 5, color, false);
			rowY += contextRowHeight;
		}
		guiGraphics.pose().popMatrix();
	}

	private int contextMenuWidth() {
		int width = 0;
		for (ContextAction action : contextMenuActions) {
			width = Math.max(width, this.font.width(action.label));
		}
		return Math.max(140, width + contextHpad * 2);
	}

	private int contextMenuHeight() {
		return contextPad * 2 + contextMenuActions.size() * contextRowHeight;
	}

	private int contextMenuLeft() {
		int width = contextMenuWidth();
		int minX = windowLeft + 6;
		int maxX = windowLeft + windowWidth - width - 6;
		return Math.min(Math.max(contextMenuX, minX), Math.max(minX, maxX));
	}

	private int contextMenuTop() {
		int height = contextMenuHeight();
		int minY = windowTop + 6;
		int maxY = windowTop + windowHeight - height - 6;
		return Math.min(Math.max(contextMenuY, minY), Math.max(minY, maxY));
	}

	private void renderActionCenter(GuiGraphics guiGraphics) {
		int panelX = listLeft;
		int panelY = actionRowY - 6;
		int panelW = listWidth;
		int panelH = actionRowHeight + 12;
		guiGraphics.fill(panelX, panelY, panelX + panelW, panelY + panelH, 0x2A000000);
		guiGraphics.drawString(this.font, Component.literal("Selection Actions"), panelX + 6, panelY + 2, 0xFFBFC7D0, false);
		int count = multiSelectedIds.size();
		if (count > 0) {
			String countLabel = count + " selected";
			int w = this.font.width(countLabel);
			int pillX = panelX + panelW - w - 12;
			guiGraphics.fill(pillX, panelY + 1, pillX + w + 8, panelY + 11, 0x384C9AFF);
			guiGraphics.drawString(this.font, Component.literal(countLabel), pillX + 4, panelY + 2, 0xFFBFE3FF, false);
		} else {
			String hint = "Shift or drag to multi-select";
			int w = this.font.width(hint);
			guiGraphics.drawString(this.font, Component.literal(hint), panelX + panelW - w - 6, panelY + 2, 0xFF6A7683, false);
		}
	}

	private boolean rowIntersectsMarquee(int rowY) {
		int minX = Math.min(marqueeStartX, marqueeEndX);
		int maxX = Math.max(marqueeStartX, marqueeEndX);
		int minY = Math.min(marqueeStartY, marqueeEndY);
		int maxY = Math.max(marqueeStartY, marqueeEndY);
		int rowLeft = listLeft;
		int rowRight = listLeft + listWidth;
		int rowBottom = rowY + listRowHeight;
		return maxX >= rowLeft && minX <= rowRight && maxY >= rowY && minY <= rowBottom;
	}

	private void renderMarquee(GuiGraphics guiGraphics) {
		int minX = Math.min(marqueeStartX, marqueeEndX);
		int maxX = Math.max(marqueeStartX, marqueeEndX);
		int minY = Math.min(marqueeStartY, marqueeEndY);
		int maxY = Math.max(marqueeStartY, marqueeEndY);

		minX = Math.max(minX, listLeft);
		maxX = Math.min(maxX, listLeft + listWidth);
		minY = Math.max(minY, listTop);
		maxY = Math.min(maxY, listTop + listHeight);

		guiGraphics.fill(minX, minY, maxX, maxY, 0x20358AD6);
		guiGraphics.fill(minX, minY, maxX, minY + 1, 0xFF4C9AFF);
		guiGraphics.fill(minX, maxY - 1, maxX, maxY, 0xFF4C9AFF);
		guiGraphics.fill(minX, minY, minX + 1, maxY, 0xFF4C9AFF);
		guiGraphics.fill(maxX - 1, minY, maxX, maxY, 0xFF4C9AFF);
	}

	@Override
	public boolean isPauseScreen() {
		return true;
	}

	private static final class DimensionOption {
		static final DimensionOption OVERWORLD = new DimensionOption("Overworld", new ItemStack(Items.GRASS_BLOCK), "minecraft:overworld", true);
		static final DimensionOption NETHER = new DimensionOption("Nether", new ItemStack(Items.NETHERRACK), "minecraft:the_nether", true);
		static final DimensionOption END = new DimensionOption("End", new ItemStack(Items.END_STONE), "minecraft:the_end", true);

		final String label;
		final ItemStack icon;
		final String dimensionId;
		final boolean vanilla;

		DimensionOption(String label, ItemStack icon, String dimensionId, boolean vanilla) {
			this.label = label;
			this.icon = icon;
			this.dimensionId = dimensionId;
			this.vanilla = vanilla;
		}

		Component buttonLabel() {
			// Prefix spaces so the rendered icon doesn't overlap the text.
			return Component.literal("   " + label);
		}

		static DimensionOption fromDimensionId(String id) {
			if ("minecraft:the_nether".equals(id)) return NETHER;
			if ("minecraft:the_end".equals(id)) return END;
			if ("minecraft:overworld".equals(id) || id == null || id.isBlank()) return OVERWORLD;
			return new DimensionOption(displayLabel(id), new ItemStack(Items.COMMAND_BLOCK), id, false);
		}

		static java.util.List<DimensionOption> valuesList() {
			java.util.ArrayList<DimensionOption> out = new java.util.ArrayList<>();
			for (String id : wWaypointsClient.getKnownDimensionIds()) {
				DimensionOption option = fromDimensionId(id);
				boolean exists = false;
				for (DimensionOption current : out) {
					if (current.dimensionId.equals(option.dimensionId)) {
						exists = true;
						break;
					}
				}
				if (!exists) out.add(option);
			}
			return out;
		}

		private static String displayLabel(String id) {
			if (id == null || id.isBlank()) return "Unknown";
			int colon = id.indexOf(':');
			String path = colon >= 0 ? id.substring(colon + 1) : id;
			if (path.isBlank()) return id;
			String[] parts = path.replace('_', ' ').replace('/', ' ').split(" ");
			StringBuilder sb = new StringBuilder();
			for (String part : parts) {
				if (part.isBlank()) continue;
				if (!sb.isEmpty()) sb.append(' ');
				sb.append(Character.toUpperCase(part.charAt(0))).append(part.length() > 1 ? part.substring(1) : "");
			}
			return sb.isEmpty() ? id : sb.toString();
		}

		@Override
		public boolean equals(Object obj) {
			return obj instanceof DimensionOption other && java.util.Objects.equals(this.dimensionId, other.dimensionId);
		}

		@Override
		public int hashCode() {
			return java.util.Objects.hashCode(this.dimensionId);
		}

		@Override
		public String toString() {
			return label;
		}
	}

	private enum MultiAction {
		CONNECT("Connect Waypoints"),
		GROUP("Group Waypoints");

		private final String label;

		MultiAction(String label) {
			this.label = label;
		}
	}

	private enum EditCollection {
		WAYPOINTS("waypoint", "waypoints"),
		GROUPS("group", "groups"),
		FOLDERS("folder", "folders"),
		MIXED("item", "items");

		private final String singularLabel;
		private final String pluralLabel;

		EditCollection(String singularLabel, String pluralLabel) {
			this.singularLabel = singularLabel;
			this.pluralLabel = pluralLabel;
		}
	}

	private static final class BulkEditProfile {
		private boolean hasNormal;
		private boolean hasClump;
		private boolean hasGroup;
		private boolean hasFolder;

		private static BulkEditProfile from(List<Waypoint> selection) {
			BulkEditProfile profile = new BulkEditProfile();
			if (selection != null) {
				for (Waypoint waypoint : selection) {
					if (waypoint == null) {
						continue;
					}
					switch (waypoint.getType()) {
						case CLUMP -> profile.hasClump = true;
						case GROUP -> profile.hasGroup = true;
						case FOLDER -> profile.hasFolder = true;
						default -> profile.hasNormal = true;
					}
				}
			}
			return profile;
		}

		private boolean supportsLabels() {
			return !hasFolder && (hasNormal || hasClump || hasGroup);
		}

		private boolean supportsBlocks() {
			return !hasFolder && !hasGroup && (hasNormal || hasClump);
		}
	}

	private enum DragIntent {
		NONE,
		REORDER,
		DROP_INTO,
		INVALID
	}

	private enum DropMode {
		NONE,
		REORDER,
		MOVE_INTO,
		INVALID
	}

	private static final class ListEntry {
		private final Waypoint waypoint;
		private final String groupId;
		private final String folderId;
		private final int indent;
		private final boolean groupHeader;
		private final boolean folderHeader;

		private ListEntry(Waypoint waypoint, String groupId, String folderId, int indent, boolean groupHeader, boolean folderHeader) {
			this.waypoint = waypoint;
			this.groupId = groupId;
			this.folderId = folderId;
			this.indent = indent;
			this.groupHeader = groupHeader;
			this.folderHeader = folderHeader;
		}
	}

	private static final class ContextAction {
		private final String label;
		private final boolean destructive;
		private final int colorOverride;
		private final Runnable action;

		private ContextAction(String label, boolean destructive, Runnable action) {
			this(label, destructive, -1, action);
		}

		private ContextAction(String label, boolean destructive, int colorOverride, Runnable action) {
			this.label = label;
			this.destructive = destructive;
			this.colorOverride = colorOverride;
			this.action = action;
		}
	}

	private static final class DragContainerFrame {
		private final int indent;
		private final boolean selectedInChain;

		private DragContainerFrame(int indent, boolean selectedInChain) {
			this.indent = indent;
			this.selectedInChain = selectedInChain;
		}
	}

	private static final class DropTarget {
		private final ListEntry entry;
		private final boolean dropAfter;

		private DropTarget(ListEntry entry, boolean dropAfter) {
			this.entry = entry;
			this.dropAfter = dropAfter;
		}
	}

	private record DragIntentState(DragIntent intent, DropTarget target, boolean moveInto, String invalidReason, int rowY) {
	}

	private record ResolvedDropTarget(DropMode mode, DropTarget target, int rowY, ListEntry containerEntry, String invalidReason, boolean greenActive) {
	}

	private static final class CreateExitConfirmScreen extends Screen {
		private static final int PANEL_W = 420;
		private static final int PANEL_H = 176;
		private static final int HEADER_H = 24;
		private static final int PAD = 12;

		private final WaypointListScreen parent;
		private float screenScale = 1.0f;
		private int panelX;
		private int panelY;
		private int panelW;
		private int panelH;
		private int buttonGroupTop;

		private CreateExitConfirmScreen(WaypointListScreen parent) {
			super(Component.literal("Waypoint not created"));
			this.parent = parent;
		}

		@Override
		protected void init() {
			this.clearWidgets();
			Minecraft mc = Minecraft.getInstance();
			int actualW = mc.getWindow().getGuiScaledWidth();
			int actualH = mc.getWindow().getGuiScaledHeight();
			screenScale = computeMenuScreenScale(mc, wWaypointsClient.getConfig(), actualW, actualH);
			this.width = Math.max(1, Math.round(actualW / screenScale));
			this.height = Math.max(1, Math.round(actualH / screenScale));

			panelW = Math.min(PANEL_W, Math.max(280, this.width - 48));
			panelH = Math.min(PANEL_H, Math.max(160, this.height - 48));
			panelX = (this.width - panelW) / 2;
			panelY = (this.height - panelH) / 2;

			int btnH = 20;
			int gap = 6;
			int btnW = panelW - PAD * 2;
			int btnX = panelX + PAD;
			int buttonsH = (btnH * 3) + (gap * 2);
			buttonGroupTop = panelY + panelH - PAD - buttonsH;
			int btnY = buttonGroupTop;

			UiButton create = new UiButton(btnX, btnY, btnW, btnH, Component.literal("Create waypoint"), () -> {
				closeToParent();
				if (parent != null) {
					parent.primaryAction();
				}
			}, true, UiButton.Style.PRIMARY);
			addRenderableWidget(create);

			UiButton cont = new UiButton(btnX, btnY + btnH + gap, btnW, btnH, Component.literal("Continue editing"), () -> {
				closeToParent();
			}, true);
			addRenderableWidget(cont);

			UiButton close = new UiButton(btnX, btnY + (btnH + gap) * 2, btnW, btnH, Component.literal("Close"), () -> {
				if (mc != null) {
					wWaypointsClient.onWaypointMenuClosed(mc);
					mc.setScreen(null);
					wWaypointsClient.scheduleWaylandCursorRegrab(mc);
				}
			}, true, UiButton.Style.DANGER);
			addRenderableWidget(close);
		}

		@Override
		public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
			if (event != null && event.key() == GLFW.GLFW_KEY_ESCAPE) {
				Minecraft mc = Minecraft.getInstance();
				if (mc != null) {
					wWaypointsClient.onWaypointMenuClosed(mc);
					mc.setScreen(null);
					wWaypointsClient.scheduleWaylandCursorRegrab(mc);
				}
				return true;
			}
			return super.keyPressed(event);
		}

		@Override
		public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float delta) {
			mouseX = (int) Math.round(mouseX / screenScale);
			mouseY = (int) Math.round(mouseY / screenScale);
			guiGraphics.pose().pushMatrix();
			guiGraphics.pose().scale(screenScale, screenScale);

			guiGraphics.fill(0, 0, this.width, this.height, UiTheme.OVERLAY_DIM);
			UiStyle.drawPanelContainer(guiGraphics, panelX, panelY, panelW, panelH);
			guiGraphics.fill(panelX, panelY, panelX + panelW, panelY + HEADER_H, 0x80202020);

			int titleY = panelY + Math.max(0, (HEADER_H - this.font.lineHeight) / 2);
			guiGraphics.drawCenteredString(this.font, this.title, panelX + panelW / 2, titleY, 0xFFE6E6E6);

			int bodyTop = panelY + HEADER_H + 10;
			int bodyBottom = Math.max(bodyTop, buttonGroupTop - 10);
			int lineGap = 2;
			int totalTextH = (this.font.lineHeight * 2) + lineGap;
			int ty = bodyTop + Math.max(0, (bodyBottom - bodyTop - totalTextH) / 2);

			guiGraphics.drawCenteredString(this.font, Component.literal("You didn't finish creating your waypoint."), panelX + panelW / 2, ty, 0xFFB0B0B0);
			ty += this.font.lineHeight + lineGap;
			guiGraphics.drawCenteredString(this.font, Component.literal("What would you like to do?"), panelX + panelW / 2, ty, 0xFFB0B0B0);

			super.render(guiGraphics, mouseX, mouseY, delta);
			guiGraphics.pose().popMatrix();
		}

		@Override
		public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
			if (event != null) {
				event = new net.minecraft.client.input.MouseButtonEvent(event.x() / screenScale, event.y() / screenScale, event.buttonInfo());
			}
			return super.mouseClicked(event, doubleClick);
		}

		@Override
		public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dragX, double dragY) {
			if (event != null) {
				event = new net.minecraft.client.input.MouseButtonEvent(event.x() / screenScale, event.y() / screenScale, event.buttonInfo());
			}
			return super.mouseDragged(event, dragX / screenScale, dragY / screenScale);
		}

		@Override
		public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
			if (event != null) {
				event = new net.minecraft.client.input.MouseButtonEvent(event.x() / screenScale, event.y() / screenScale, event.buttonInfo());
			}
			return super.mouseReleased(event);
		}

		@Override
		public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
			return super.mouseScrolled(mouseX / screenScale, mouseY / screenScale, deltaX, deltaY);
		}

		@Override
		public void onClose() {
			closeToParent();
		}

		private void closeToParent() {
			Minecraft mc = Minecraft.getInstance();
			if (mc != null) {
				mc.setScreen(parent);
			}
		}
	}

	private final class PercentSlider extends AbstractSliderButton {
		private final IntSupplier getter;
		private final IntConsumer setter;
		private final IntFunction<Component> label;
		private final IntSupplier defaultGetter;
		private final double defaultValue01;
		private double animValue;

		private PercentSlider(int x, int y, int width, int height, IntSupplier getter, IntConsumer setter, IntFunction<Component> label, IntSupplier defaultGetter) {
			super(x, y, width, height, Component.empty(), 0.0);
			this.getter = getter;
			this.setter = setter;
			this.label = label;
			this.defaultGetter = defaultGetter;

			int initial = clampPercent(getter != null ? getter.getAsInt() : 0);
			this.value = initial / 100.0;
			this.animValue = this.value;

			int def = defaultGetter != null ? clampPercent(defaultGetter.getAsInt()) : -1;
			this.defaultValue01 = def >= 0 ? (def / 100.0) : Double.NaN;
			updateMessage();
		}

		@Override
		protected void updateMessage() {
			int pct = clampPercent((int) Math.round(this.value * 100.0));
			this.setMessage(label.apply(pct));
		}

		@Override
		protected void applyValue() {
			int pct = clampPercent((int) Math.round(this.value * 100.0));
			setter.accept(pct);
			updateMessage();
		}

		@Override
		public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
			if (event != null && this.active && this.visible && event.button() == 1 && this.isMouseOver(event.x(), event.y())) {
				Minecraft mc = Minecraft.getInstance();
				if (mc == null) {
					return true;
				}
				Screen parent = mc.screen;
				int initialPct = clampPercent(getter != null ? getter.getAsInt() : 0);
				int defaultPct = defaultGetter != null ? clampPercent(defaultGetter.getAsInt()) : initialPct;
				mc.setScreen(new NumericInputScreen(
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
							if (v < 0 || v > 100) {
								return "Value outside allowed range (0-100).";
							}
							return null;
						} catch (NumberFormatException ignored) {
							return "Invalid number.";
						}
					},
					s -> {
						try {
							int v = Integer.parseInt(s);
							v = clampPercent(v);
							this.value = v / 100.0;
							applyValue();
							return null;
						} catch (NumberFormatException ignored) {
							return "Invalid number.";
						}
					}
				));
				return true;
			}
			if (event != null && this.active && this.visible && event.button() == 0 && this.isMouseOver(event.x(), event.y()) && Double.isFinite(defaultValue01) && isShiftDown()) {
				this.value = defaultValue01;
				applyValue();
				return true;
			}
			return super.mouseClicked(event, doubleClick);
		}

		@Override
		public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dragX, double dragY) {
			if (event != null && this.active && this.visible && event.button() == 0 && Double.isFinite(defaultValue01) && isShiftDown()) {
				this.value = defaultValue01;
				applyValue();
				return true;
			}
			return super.mouseDragged(event, dragX, dragY);
		}

		@Override
		public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
			double speed = this.isHovered ? 0.55 : 0.30;
			this.animValue = Mth.lerp(speed, this.animValue, this.value);
			renderUiSlider(guiGraphics, this.getX(), this.getY(), this.getWidth(), this.getHeight(), this.animValue, defaultValue01, this.getMessage(), this.active, this.isHovered);
		}

		private static int clampPercent(int v) {
			if (v < 0) return 0;
			if (v > 100) return 100;
			return v;
		}

		private void refresh() {
			int pct = clampPercent(getter.getAsInt());
			this.value = pct / 100.0;
			this.animValue = this.value;
			updateMessage();
		}
	}

	private final class RangedFloatSlider extends AbstractSliderButton {
		private final Supplier<Float> getter;
		private final Consumer<Float> setter;
		private final float min;
		private final float max;
		private final float step;
		private final java.util.function.Function<Float, Component> label;
		private final boolean allowTypedOutsideRange;
		private final double defaultValue01;
		private final float defaultValue;
		private double animValue;
		private boolean embeddedRow;
		private boolean inlineEditing;
		private String inlineText = "";
		private int inlineCaret;
		private boolean inlineSelectionAll;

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
			java.util.function.Function<Float, Component> label,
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
			java.util.function.Function<Float, Component> label,
			float defaultValue,
			boolean allowTypedOutsideRange
		) {
			super(x, y, width, height, Component.empty(), 0.0);
			this.getter = getter;
			this.setter = setter;
			this.min = min;
			this.max = max;
			this.step = step <= 0 ? 0.5f : step;
			this.label = label;
			this.allowTypedOutsideRange = allowTypedOutsideRange;
			this.defaultValue = defaultValue;

			float initial = clamp(getter.get());
			this.value = (initial - this.min) / (this.max - this.min);
			this.animValue = this.value;
			this.defaultValue01 = Float.isFinite(defaultValue) ? ((clamp(defaultValue) - this.min) / Math.max(0.0001f, (this.max - this.min))) : Double.NaN;
			updateMessage();
		}

		private void setEmbeddedRow(boolean embeddedRow) {
			this.embeddedRow = embeddedRow;
		}

		@Override
		protected void updateMessage() {
			if (allowTypedOutsideRange) {
				float got = getter != null ? getter.get() : Float.NaN;
				float knob = clamp(got);
				this.value = (knob - this.min) / (this.max - this.min);
				this.setMessage(label.apply(got));
				return;
			}
			this.setMessage(label.apply(getRounded()));
		}

		@Override
		protected void applyValue() {
			setter.accept(getRounded());
			updateMessage();
		}

		@Override
		public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
			if (event != null && this.inlineEditing && event.button() == 0 && !this.isMouseOver(event.x(), event.y())) {
				return commitInlineEdit();
			}
			if (event != null && this.active && this.visible && event.button() == 0 && isSliderInlineHotspot(event.x(), event.y()) && !isShiftDown()) {
				if (doubleClick) {
					float got = getter != null ? getter.get() : Float.NaN;
					beginInlineEdit(Float.isFinite(got) ? inlineSliderText(got) : "");
				}
				return true;
			}
			if (event != null && this.active && this.visible && event.button() == 1 && this.isMouseOver(event.x(), event.y())) {
				Minecraft mc = Minecraft.getInstance();
				if (mc == null) {
					return true;
				}
				Screen parent = mc.screen;
				float got = getter != null ? getter.get() : Float.NaN;
				String initial = Float.isFinite(got) ? String.format(Locale.ROOT, "%.3f", got) : "";
				String def = Float.isFinite(defaultValue) ? String.format(Locale.ROOT, "%.3f", defaultValue) : "";
				mc.setScreen(new NumericInputScreen(
					parent,
					Component.literal("Set Value"),
					Component.literal("Value"),
					initial,
					def,
					false,
					NumericInputScreen.floatFilter(),
					allowTypedOutsideRange ? null : (s -> {
						try {
							float v = Float.parseFloat(s);
							if (!Float.isFinite(v)) {
								return "Invalid number.";
							}
							if (v < min || v > max) {
								return "Value outside allowed range.";
							}
							return null;
						} catch (NumberFormatException ignored) {
							return "Invalid number.";
						}
					}),
					s -> {
						try {
							float raw = Float.parseFloat(s);
							if (!Float.isFinite(raw)) {
								return "Invalid number.";
							}
							float next;
							if (allowTypedOutsideRange) {
								next = raw;
							} else {
								float stepped = Math.round(raw / step) * step;
								next = clamp(stepped);
							}
							setter.accept(next);
							refresh();
							return null;
						} catch (NumberFormatException ignored) {
							return "Invalid number.";
						}
					}
				));
				return true;
			}
			if (event != null && this.active && this.visible && event.button() == 0 && this.isMouseOver(event.x(), event.y()) && Double.isFinite(defaultValue01) && isShiftDown()) {
				this.value = defaultValue01;
				applyValue();
				return true;
			}
			return super.mouseClicked(event, doubleClick);
		}

		@Override
		public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dragX, double dragY) {
			if (inlineEditing) {
				return true;
			}
			if (event != null && this.active && this.visible && event.button() == 0 && Double.isFinite(defaultValue01) && isShiftDown()) {
				this.value = defaultValue01;
				applyValue();
				return true;
			}
			return super.mouseDragged(event, dragX, dragY);
		}

		@Override
		public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
			if (!inlineEditing) {
				updateMessage();
			}
			double speed = this.isHovered ? 0.55 : 0.30;
			this.animValue = Mth.lerp(speed, this.animValue, this.value);
			if (inlineEditing) {
				this.animValue = this.value;
				renderUiSliderInlineEdit(guiGraphics, this.getX(), this.getY(), this.getWidth(), this.getHeight(), this.inlineText, this.inlineCaret, this.inlineSelectionAll, this.active, this.value, defaultValue01);
			} else if (embeddedRow) {
				renderUiSliderContents(guiGraphics, this.getX(), this.getY(), this.getWidth(), this.getHeight(), this.animValue, defaultValue01, this.getMessage(), this.active, this.isHovered);
			} else {
				renderUiSlider(guiGraphics, this.getX(), this.getY(), this.getWidth(), this.getHeight(), this.animValue, defaultValue01, this.getMessage(), this.active, this.isHovered);
			}
		}

		private boolean isSliderInlineHotspot(double mouseX, double mouseY) {
			return mouseX >= this.getX()
				&& mouseX <= this.getX() + this.getWidth()
				&& mouseY >= this.getY()
				&& mouseY <= this.getY() + Math.max(10, this.getHeight() - 10);
		}

		private String inlineSliderText(float value) {
			if (step >= 1.0f) {
				return String.format(Locale.ROOT, "%.0f", value);
			}
			return String.format(Locale.ROOT, "%.2f", value);
		}

		private void beginInlineEdit(String text) {
			inlineEditing = true;
			inlineText = text != null ? text : "";
			inlineCaret = inlineText.length();
			inlineSelectionAll = true;
			Minecraft mc = Minecraft.getInstance();
			if (mc != null && mc.screen != null) {
				mc.screen.setFocused(this);
			}
			setFocused(true);
		}

		private boolean commitInlineEdit() {
			try {
				float raw = Float.parseFloat(inlineText.trim());
				if (Float.isFinite(raw)) {
					float next = allowTypedOutsideRange ? raw : Mth.clamp(raw, min, max);
					if (step > 0.0f) {
						next = Math.round(next / step) * step;
					}
					if (!allowTypedOutsideRange) {
						next = Mth.clamp(next, min, max);
					}
					if (setter != null) {
						setter.accept(next);
					}
					refresh();
				}
			} catch (NumberFormatException ignored) {
			}
			inlineEditing = false;
			inlineSelectionAll = false;
			setFocused(false);
			return true;
		}

		@Override
		public void setFocused(boolean focused) {
			if (!focused && inlineEditing) {
				commitInlineEdit();
			} else {
				super.setFocused(focused);
			}
		}

		@Override
		public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
			if (inlineEditing && event != null) {
				int key = event.key();
				if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
					return commitInlineEdit();
				}
				if (key == GLFW.GLFW_KEY_ESCAPE) {
					inlineEditing = false;
					inlineSelectionAll = false;
					setFocused(false);
					return true;
				}
				if (isCtrlHeld() && key == GLFW.GLFW_KEY_A) {
					inlineCaret = inlineText.length();
					inlineSelectionAll = true;
					return true;
				}
				if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_HOME || key == GLFW.GLFW_KEY_END) {
					inlineSelectionAll = false;
					inlineCaret = moveInlineCaret(inlineText, inlineCaret, key);
					return true;
				}
				if (key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_DOWN) {
					try {
						float current = inlineText.isBlank() ? (getter != null ? getter.get() : defaultValue) : Float.parseFloat(inlineText.trim());
						float delta = step > 0.0f ? step : 0.1f;
						current += key == GLFW.GLFW_KEY_UP ? delta : -delta;
						current = allowTypedOutsideRange ? current : Mth.clamp(current, min, max);
						inlineText = inlineSliderText(current);
						inlineCaret = inlineText.length();
						inlineSelectionAll = true;
					} catch (NumberFormatException ignored) {
					}
					return true;
				}
				if (key == GLFW.GLFW_KEY_BACKSPACE) {
					if (inlineSelectionAll) {
						inlineText = "";
						inlineCaret = 0;
						inlineSelectionAll = false;
					} else if (inlineCaret > 0 && !inlineText.isEmpty()) {
						inlineText = inlineText.substring(0, inlineCaret - 1) + inlineText.substring(inlineCaret);
						inlineCaret--;
					}
					return true;
				}
				if (key == GLFW.GLFW_KEY_DELETE) {
					if (inlineSelectionAll) {
						inlineText = "";
						inlineCaret = 0;
						inlineSelectionAll = false;
					} else if (inlineCaret < inlineText.length()) {
						inlineText = inlineText.substring(0, inlineCaret) + inlineText.substring(inlineCaret + 1);
					}
					return true;
				}
				String s = inlineNumberKeyText(key, true, allowTypedOutsideRange || min < 0.0f);
				if (s != null) {
					if (inlineSelectionAll) {
						inlineText = "";
						inlineCaret = 0;
						inlineSelectionAll = false;
					}
					if (inlineCaret < inlineText.length()) {
						inlineText = inlineText.substring(0, inlineCaret) + s + inlineText.substring(inlineCaret);
					} else {
						inlineText += s;
					}
					inlineCaret += s.length();
					return true;
				}
				return true;
			}
			return super.keyPressed(event);
		}

		private float getRounded() {
			float raw = this.min + (float) this.value * (this.max - this.min);
			float snapped = Math.round(raw / step) * step;
			return clamp(snapped);
		}

		private float clamp(Float v) {
			float f = v != null ? v : min;
			if (f < min) return min;
			if (f > max) return max;
			return f;
		}

		private void refresh() {
			float got = getter.get();
			float clamped = clamp(got);
			this.value = (clamped - this.min) / (this.max - this.min);
			this.animValue = this.value;
			updateMessage();
		}
	}

	private static void renderUiSlider(
		GuiGraphics guiGraphics,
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
		UiStyle.drawRowBackground(guiGraphics, x, y, w, h, hovered, false, active);
		renderUiSliderContents(guiGraphics, x, y, w, h, value, defaultValue01, message, active, hovered);
	}

	private static void renderUiSliderContents(
		GuiGraphics guiGraphics,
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
		int pad = 10;
		int trackH = 3;
		int trackX0 = x + pad;
		int trackX1 = x + w - pad;
		int trackY = y + h - 7;
		int trackBg = active ? 0x30FFFFFF : 0x14FFFFFF;
		guiGraphics.fill(trackX0, trackY, trackX1, trackY + trackH, trackBg);

		int knobW = 6;
		int knobH = 7;
		int knobHalf = knobW / 2;
		double clampedValue = Mth.clamp(value, 0.0, 1.0);
		int centerMin = trackX0 + knobHalf;
		int centerMax = trackX1 - knobHalf;
		int centerX = (int) Math.round(Mth.lerp(clampedValue, centerMin, Math.max(centerMin, centerMax)));

		if (Double.isFinite(defaultValue01)) {
			int notchX = (int) Math.round(Mth.lerp(Mth.clamp(defaultValue01, 0.0, 1.0), centerMin, Math.max(centerMin, centerMax)));
			guiGraphics.fill(notchX, trackY - 4, notchX + 1, trackY + trackH + 4, active ? 0x80FFFFFF : 0x40FFFFFF);
		}

		int knobX = centerX - knobHalf;
		int knobY = trackY - 2;

		int fillX = knobX + knobW / 2;
		if (fillX > trackX0) {
			int fill = active ? UiTheme.ACCENT : 0x204C9AFF;
			guiGraphics.fill(trackX0, trackY, Math.min(fillX, trackX1), trackY + trackH, fill);
		}

		int knob;
		if (!active) {
			knob = 0x40FFFFFF;
		} else if (hovered) {
			knob = 0xFF69B0FF;
		} else {
			knob = UiTheme.ACCENT;
		}
		guiGraphics.fill(knobX, knobY, knobX + knobW, knobY + knobH, knob);
		guiGraphics.renderOutline(knobX, knobY, knobW, knobH, active ? 0x60FFFFFF : 0x20FFFFFF);

		if (message != null) {
			int color = active ? UiTheme.TEXT : 0xFF6C7A8B;
			var font = Minecraft.getInstance().font;
			guiGraphics.drawCenteredString(font, message, x + w / 2, y + 4, color);
		}
	}

	private static void renderUiSliderInlineEdit(
		GuiGraphics guiGraphics,
		int x,
		int y,
		int w,
		int h,
		String value,
		int caret,
		boolean selectionAll,
		boolean active,
		double sliderValue,
		double defaultValue01
	) {
		renderUiSliderContents(guiGraphics, x, y, w, h, sliderValue, defaultValue01, null, false, false);
		var font = Minecraft.getInstance().font;
		String raw = value != null ? value : "";
		int bw = Mth.clamp(font.width(raw) + 12, 38, Math.max(38, w - 32));
		int bh = Math.max(14, Math.min(16, h - 8));
		int bx = x + Math.max(0, (w - bw) / 2);
		int by = y + 2;
		guiGraphics.fill(bx, by, bx + bw, by + bh, active ? 0xB0101010 : 0x70101010);
		guiGraphics.renderOutline(bx, by, bw, bh, active ? 0xCC69B0FF : 0x60708090);
		int textX = bx + Math.max(3, (bw - font.width(raw)) / 2);
		int textY = by + Math.max(0, (bh - font.lineHeight) / 2);
		if (selectionAll && !raw.isEmpty()) {
			int sw = Math.min(bw - 10, font.width(raw));
			guiGraphics.fill(textX - 1, textY - 1, textX + sw + 1, textY + font.lineHeight, 0x904C8FD8);
		}
		guiGraphics.drawString(font, Component.literal(raw), textX, textY, active ? 0xFFFFFFFF : 0xFFB8C4D0, false);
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

	private static int moveInlineCaret(String value, int caret, int key) {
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

	private static final class SelectedSnapshot {
		private final String name;
		private final BlockPos pos;
		private final int color;

		private SelectedSnapshot(String name, BlockPos pos, int color) {
			this.name = name;
			this.pos = pos;
			this.color = color;
		}

		private static SelectedSnapshot from(Waypoint waypoint) {
			String name = waypoint.getName() != null ? waypoint.getName() : "";
			BlockPos pos = waypoint.getPosition();
			int color = waypoint.getColor();
			return new SelectedSnapshot(name, pos, color);
		}
	}

	private double lastMouseXForHorizontalOpacity() {
		return opacityDragMouseX;
	}
}
