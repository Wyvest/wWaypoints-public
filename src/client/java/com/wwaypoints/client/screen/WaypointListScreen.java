package com.wwaypoints.client.screen;
	import com.wwaypoints.client.GroupData;
	import com.wwaypoints.client.FolderData;
	import com.wwaypoints.client.ClumpData;
import com.wwaypoints.client.ColorUtil;
import com.wwaypoints.client.HsvPickerMath;
	import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointClipboard;
import com.wwaypoints.client.WaypointCoordinateClipboardParser;
import com.wwaypoints.client.WaypointColors;
import com.wwaypoints.client.WaypointMenuNavigation;
	import com.wwaypoints.client.WaypointStorage;
import com.wwaypoints.client.WaypointIcons;
import com.wwaypoints.client.WorldBlockIconService;
import com.wwaypoints.client.UiScale;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.preset.LabelGlobals;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import com.wwaypoints.render.WaypointOverlayLabelRenderer;
import com.wwaypoints.WaypointsClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;
public class WaypointListScreen extends Screen implements PresetLibraryScreen.PresetLibraryParent {
	private static final Logger LOGGER = LoggerFactory.getLogger("wWaypoints");
	static final String DEFAULT_ICON_ID = "minecraft:grass_block";
	static final String DEFAULT_BLOCK_ICON_ID = WaypointIcons.DEFAULT_BLOCK_ICON_ID;
	static final String DEFAULT_BLOCK_DROPDOWN_ID = "__wwaypoints_default_block__";
	static final String MULTIPLE_BLOCKS_DROPDOWN_ID = "__wwaypoints_multiple_blocks__";
	static final String MULTIPLE_CUSTOM_ICONS_DROPDOWN_ID = "__wwaypoints_multiple_custom_icons__";
	static final int LIST_ROW_HEIGHT = 22;
	static final int LIST_ROW_GAP = 4;
	static final int LIST_SPACING = LIST_ROW_HEIGHT + LIST_ROW_GAP;
	static final int LIST_INNER_PADDING = 8;
	static final int LIST_SCROLL_PADDING = 36;
	static final int CONTEXT_ROW_HEIGHT = 18;
	static final int CONTEXT_PAD = 4;
	static final int CONTEXT_HPAD = 8;
	static final int GROUP_FOLD_BUTTON_W = 12;
	static final int FOLDER_FOLD_BUTTON_W = 16;
	static final int FOLDER_ICON_TEXT_GAP = 5;
	static final long SCALE_ANIM_DURATION_MS = 240L;
	static final Identifier LOCK_ICON_TEX = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/lock.png");
	static final Identifier COLLAPSE_ICON_TEX = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/collapse.png");
	static final Identifier EYEDROPPER_ICON_TEX = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/eyedropper.png");
	static final Identifier RESET_ICON_TEX = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/reset.png");
	static final Identifier OPEN_MENU_ICON_TEX = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/open_menu.png");
	static final Identifier LABEL_STYLIST_ICON_TEX = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/nav_label_stylist.png");
	static final Identifier FOLDER_OPEN_ICON_TEX = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/folder_open.png");
	private static final Identifier FOLDER_HALF_ICON_TEX = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/folder_half.png");
	private static final Identifier FOLDER_CLOSED_ICON_TEX = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/folder_closed.png");
	static final boolean DEBUG_FOLDER_TOP_DROP = false;
	static final boolean DEBUG_DROP_TARGET = false;
	final List<ListEntry> listEntries = new ArrayList<>();
	final Set<String> filteredIds = new HashSet<>();
	final Set<String> multiSelectedIds = new HashSet<>();
	final Set<String> foldedGroupIds = new HashSet<>();
	final Set<String> foldedFolderIds = new HashSet<>();
	final Set<String> closingGroupIds = new HashSet<>();
	final Set<String> closingFolderIds = new HashSet<>();
	boolean foldAnimationRebuildPending;
	final java.util.Map<String, Float> folderAnimProgress = new java.util.HashMap<>();
	final java.util.Map<String, Boolean> folderAnimTargets = new java.util.HashMap<>();
	final java.util.Map<String, Float> groupAnimProgress = new java.util.HashMap<>();
	final java.util.Map<String, Boolean> groupAnimTargets = new java.util.HashMap<>();
	private final Set<String> folderToggleAnimFolderIds = new HashSet<>();
	private final Set<String> folderToggleAnimGroupIds = new HashSet<>();
	private Boolean folderToggleAnimTargetOpen;
	long lastFoldAnimUpdateMs;
	double[] layoutRowTops;
	double[] layoutRowClipTops;
	double[] layoutRowClipBottoms;
	float[] layoutRowReveal;
	double layoutContentHeight;
	Waypoint selected;
	String passiveSelectedId;
	final String initialSelectedId;
	final BlockPos initialCreatePos;
	final WaypointCreatePreset initialCreatePreset;
	final boolean mapEditorOnly;
	SelectedSnapshot selectedSnapshot;
boolean dirty;
boolean createDraftTouched;
boolean createDraftLabelTouched;
LabelGlobals createDraftGlobals;
	long lastDirtyAtMs;
	int listLeft;
	int listTop;
	int listWidth;
	int listHeight;
	int detailsLeft;
	int detailsTop;
	int detailsWidth;
	int customizeHeaderY;
	int customizePickerTotalW;
	int customizeSettingsX;
	int customizeSettingsW;
	SectionHeaderWidget propertiesHeaderWidget;
	// Scroll only the waypoint settings section in the right panel, so it never goes off-screen.
	double detailsScroll;
	int detailsScrollTop;
	int detailsScrollBottom;
	int detailsScrollContentHeight;
	int detailsScrollLeft;
	int detailsScrollWidth;
	int propertiesPanelLeft;
	int propertiesPanelTop;
	int propertiesPanelWidth;
	int propertiesPanelBottom;
	WaypointDetailsScrollLayout.CompactAdvancedBounds compactAdvancedBounds = WaypointDetailsScrollLayout.CompactAdvancedBounds.EMPTY;
	final DetailsScrollState detailsScrollState = new DetailsScrollState();
	int windowLeft;
	int windowTop;
	int windowWidth;
	int windowHeight;
	double listScroll;
	float uiScale;
	float screenScale = 1.0f;
	final UiSurfaceScaleTransition scaleSurfaceTransition = new UiSurfaceScaleTransition();
	int lastActualGuiWidth = -1;
	int lastActualGuiHeight = -1;
	int listRowHeight;
	int listRowGap;
	int listSpacing;
	int listInnerPadding;
	int listScrollPadding;
	int contextRowHeight;
	int contextPad;
	int contextHpad;
	UiButton backButton;
	UiButton folderToggleButton;
	EditBox searchBox;
	EditBox nameField;
	EditBox xField;
	EditBox yField;
	EditBox zField;
	EditBox colorHexField;
	EditBox fillOpacityPercentField;
	EditBox outlineOpacityPercentField;
	String createHintX;
	String createHintY;
	String createHintZ;
	boolean createHintsActive;
	static final int HINT_TEXT_RGB = 0xFF575757;
	static final int CONTEXT_ACTION_ORANGE = 0xFFFFB14C;
	private static final int CONTEXT_ACTION_RED = 0xFFFF6B6B;
	UiDropdown<DimensionOption> dimensionButton;
	DimensionOption menuDimension;
	WaypointMenuNavigation.State navState;
	AbstractWidget createButton;
	AbstractWidget deleteButton;
	AbstractWidget closeButton;
	AbstractWidget copyCoordsButton;
	AbstractWidget clearUnlockedButton;
	AbstractWidget colorEyedropperButton;
	AbstractWidget iconButton;
	ToggleRowWidget waypointVisibleToggle;
	ToggleRowWidget blockToggleRow;
	ToggleRowWidget throughWallsRow;
	ToggleRowWidget labelToggleRow;
	UiRangeSlider labelFadeRangeSlider;
	ToggleRowWidget showDistanceRow;
	SectionHeaderWidget blockHeaderWidget;
	SectionHeaderWidget labelHeaderWidget;
	CaptionWidget colorCaptionWidget;
	CaptionWidget presetCaptionWidget;
	CaptionWidget iconTypeCaptionWidget;
	CaptionWidget blockIconCaptionWidget;
	UiDropdown<Waypoint.LabelType> labelTypeDropdown;
	UiDropdown<LabelPreset> labelPresetDropdown;
	UiButton managePresetsButton;
	UiDropdown<IconElement.Source> labelIconTypeDropdown;
	UiDropdown<String> blockIconDropdown;
	UiDropdown<String> customIconDropdown;
	AbstractWidget initialIconPreviewAnchor;
	AbstractWidget labelIconValueButton;
	AbstractWidget labelCustomizeButton;
	ToggleRowWidget lockedToggleRow;
	FolderKeybindRowWidget folderKeybindRow; boolean folderKeybindCaptureActive;
	AbstractWidget settingsGroupSpacer;
	AbstractWidget openClumpToggleButton;
	AbstractWidget deleteOnArrivalToggleButton;
	WaypointRangedFloatSlider groupCollapseDistanceSlider;
	WaypointRangedFloatSlider outlineThicknessSlider;
	WaypointRangedFloatSlider iconScaleSlider;
	int currentColorRgb = 0xFFFFFF;
	float currentHueDeg = 0.0f;
	float currentSaturation = 0.0f;
	float currentValue = 1.0f;
	boolean hsvDragSv;
	boolean hsvDragHue;
	boolean colorPresetEditMode;
	boolean colorPresetEditFolder;
	int colorPresetEditIndex = -1;
	float colorPresetEditReturnHueDeg;
	float colorPresetEditReturnSaturation;
	float colorPresetEditReturnValue;
	int lastScaledMouseX;
	int lastScaledMouseY;
	int hsvSquareX;
	int hsvSquareY;
	int hsvSquareSize;
	int hsvHueX;
	int hsvHueY;
	int hsvHueWidth;
	int baseHsvSquareX;
	int baseHsvHueX;
	int baseCustomizeSettingsX;
	int baseCustomizeSettingsW;
	int baseDetailsScrollLeft;
	int baseDetailsScrollWidth;
	int baseNameFieldX;
	int baseNameFieldW;
	int settingsRowGap;
	boolean outlineOpacityHeaderDrag;
	int outlineOpacityHeaderX;
	int outlineOpacityHeaderY;
	int outlineOpacityHeaderW;
	int outlineOpacityHeaderH;
	long lastOutlineOpacitySaveAtMs;
	boolean fillOpacityHeaderDrag;
	int fillOpacityHeaderX;
	int fillOpacityHeaderY;
	int fillOpacityHeaderW;
	int fillOpacityHeaderH;
	int outlineOpacityValueX;
	int outlineOpacityValueY;
	int outlineOpacityValueW;
	int outlineOpacityValueH;
	int fillOpacityValueX;
	int fillOpacityValueY;
	int fillOpacityValueW;
	int fillOpacityValueH;
	long lastFillOpacitySaveAtMs;
	boolean suppressOpacityFieldUpdate;
	boolean suppressColorHexFieldUpdate;
	boolean colorPickerExpanded;
	boolean colorPickerClosing;
	long colorPickerAnimStartedAtMs;
	double opacityDragMouseX;
	ModConfig.TypeDefaults createDraftDefaults;
	LabelComposition createDraftComposition;
	boolean resumeCreateMode;
	String resumeSelectedId;
	String pendingCutClipboard;
	final Set<String> pendingCutIds = new HashSet<>();
	final double[] tmpClumpAvg = new double[3];
	boolean pendingListBlankClick;
	int pendingListBlankX;
	int pendingListBlankY;
	boolean suppressFieldUpdates;
	ListEntry draggingEntry;
	boolean draggingActive;
	int draggingStartX;
	int draggingStartY;
	int dragClickOffsetX;
	int dragClickOffsetY;
	boolean pendingMultiSelectClick;
	String pendingMultiSelectId;
	boolean dragSortWarningShown;
	final List<String> dragSelectionOrderedIds = new ArrayList<>();
	final Set<String> dragSelectionIds = new HashSet<>();
	boolean dragSelectionHasFolder;
	boolean dragSelectionHasGroup;
	boolean dragSelectionHasLeaf;
	boolean dragSelectionMixedContainers;
	String dragSelectionGroupId;
	String dragSelectionFolderId;
	int dragSelectionMinIndent;
	boolean dragSelectionInvalid;
	final Map<String, Boolean> dragPriorFolderOpen = new HashMap<>();
	final Map<String, Boolean> dragPriorGroupOpen = new HashMap<>();
	final Set<String> dragCollapsedFolderIds = new HashSet<>();
	final Set<String> dragCollapsedGroupIds = new HashSet<>();
	ResolvedDropTarget currentDropTarget;
	long lastDropSuccessAtMs;
	final Set<String> lastDropSuccessIds = new HashSet<>();
	long lastDropRejectedAtMs;
	final Set<String> lastDropRejectedIds = new HashSet<>();
	long lastDimConvertHighlightAtMs;
	String lastDimConvertHighlightId;
	// Micro-animations for premium-feeling interactions (create/delete/toggles).
	long pendingDeleteCommitAtMs;
	java.util.List<Waypoint> pendingDeleteSelection;
	final java.util.Map<String, Long> deleteAnimStartAtMs = new java.util.HashMap<>();
	private long uiInputBlockedUntilMs;
	private int actionRowY;
	private int actionRowHeight;
	private int actionApplyWidth;
	private int actionDeleteWidth;
	private int actionGap;
	int sectionTitleY;
	int modeHintY;
	int modeHintHeight;
	int footerActionY;
	boolean contextMenuOpen;
	int contextMenuX;
	int contextMenuY;
	ListEntry contextMenuEntry;
	final List<ContextAction> contextMenuActions = new ArrayList<>();
	boolean marqueeActive;
	boolean marqueeDragging;
	boolean refreshRequested;
	long liveRefreshHash = Long.MIN_VALUE;
	long nextLiveRefreshCheckAtMs = 0L;
	boolean undoRedoHeld;
	// Small in-menu status toast (for actions like templates).
	String statusToastText;
	long statusToastUntilMs;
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
	Minecraft minecraftClient() {
		return this.minecraft;
	}
	void addWaypointWidget(AbstractWidget widget) {
		this.addRenderableWidget(widget);
	}
	void clearWaypointWidgets() {
		this.clearWidgets();
	}
	boolean isUiInputBlockedNow() {
		return uiInputBlockedUntilMs > 0L && System.currentTimeMillis() < uiInputBlockedUntilMs;
	}
	void blockUiInputForMs(long durationMs) {
		if (durationMs <= 0L) {
			return;
		}
		long until = System.currentTimeMillis() + durationMs;
		if (until > uiInputBlockedUntilMs) {
			uiInputBlockedUntilMs = until;
		}
	}
	boolean marqueeAdditive;
	int marqueeStartX;
	int marqueeStartY;
	int marqueeEndX;
	int marqueeEndY;
	double marqueeStartContentY;
	double marqueeEndContentY;
	final Set<String> marqueeBaseSelectedIds = new HashSet<>();
	static final int UNDO_LIMIT = 50;
	final java.util.ArrayDeque<UndoState> undoStack = new java.util.ArrayDeque<>();
	final java.util.ArrayDeque<UndoState> redoStack = new java.util.ArrayDeque<>();
	boolean editUndoCaptured;
	String editUndoKey;
	private boolean undoHistoryLoaded;
	final long screenOpenAnimStartMs = System.currentTimeMillis();
	public WaypointListScreen() {
		this(null);
	}
	public WaypointListScreen(String initialSelectedId) {
		this(initialSelectedId, null);
	}

	public WaypointListScreen(String initialSelectedId, BlockPos initialCreatePos) {
		this(initialSelectedId, initialCreatePos, null);
	}

	public WaypointListScreen(String initialSelectedId, BlockPos initialCreatePos, WaypointCreatePreset initialCreatePreset) {
		this(initialSelectedId, initialCreatePos, initialCreatePreset, false);
	}

	WaypointListScreen(String initialSelectedId, BlockPos initialCreatePos, WaypointCreatePreset initialCreatePreset, boolean mapEditorOnly) {
		super(Component.literal("wWaypoints"));
		this.initialSelectedId = initialSelectedId;
		this.initialCreatePos = initialCreatePos;
		this.initialCreatePreset = initialCreatePreset;
		this.mapEditorOnly = mapEditorOnly;
		LOGGER.info("WaypointListScreen constructor called");
		try {
			if (WaypointsClient.waypointManager != null) {
				Minecraft mc = Minecraft.getInstance();
				WaypointsClient.waypointManager.applyWaypointMenuSortNow(mc != null && mc.player != null
					? mc.player.blockPosition()
					: null);
			}
		} catch (Throwable ignored) {
		}
	}
	public static WaypointListScreen mapCreateEditor(BlockPos position) { return new WaypointListScreen(null, position, null, true); }
	public static WaypointListScreen mapEditEditor(String waypointId) { return new WaypointListScreen(waypointId, null, null, true); }

	boolean isCustomSortOrder() {
		return WaypointListEditState.isCustomSortOrder();
	}

	ModConfig.TypeDefaults quickDefaultsForType(Waypoint.Type type) {
		return WaypointListEditState.quickDefaultsForType(type);
	}

	ModConfig.TypeDefaults createDraftDefaults() {
		return WaypointListEditState.createDraftDefaults(this);
	}

	Minecraft client() {
		return this.minecraft;
	}

	net.minecraft.client.gui.Font screenFont() {
		return this.font;
	}

	Component screenTitle() {
		return this.title;
	}

	String getCurrentEditIconId() {
		return WaypointListEditState.getCurrentEditIconId(this);
	}

	List<Waypoint> currentBulkEditSelection() {
		return WaypointListEditState.currentBulkEditSelection(this);
	}

	EditCollection currentBulkEditCollection() {
		return WaypointListEditState.currentBulkEditCollection(this);
	}

	boolean isBulkEditActive() {
		return WaypointListEditState.isBulkEditActive(this);
	}

	BulkEditProfile currentBulkEditProfile() {
		return WaypointListEditState.currentBulkEditProfile(this);
	}

	boolean bulkSelectionSupportsBlocks() {
		return WaypointListEditState.bulkSelectionSupportsBlocks(this);
	}

	boolean commonBulkFieldsEditorActive() {
		return WaypointListEditState.commonBulkFieldsEditorActive(this);
	}

	boolean isWaypointLockedIncludingContainers(Waypoint waypoint) {
		return WaypointListEditState.isWaypointLockedIncludingContainers(waypoint);
	}

	boolean isCurrentEditLocked() {
		return WaypointListEditState.isCurrentEditLocked(this);
	}

	boolean bulkSelectionAllType(Waypoint.Type type) {
		return WaypointListEditState.bulkSelectionAllType(this, type);
	}

	Waypoint currentEditAnchor() {
		return WaypointListEditState.currentEditAnchor(this);
	}

	void applyDefaultLabelPreset(Waypoint waypoint, ModConfig.TypeDefaults defaults) {
		WaypointListEditState.applyDefaultLabelPreset(waypoint, defaults);
	}

	void loadFoldedGroupsForCurrentContext() {
		WaypointListFoldStateStore.loadGroups(foldedGroupIds);
	}

	void persistFoldedGroupsForCurrentContext() {
		WaypointListFoldStateStore.persistGroups(foldedGroupIds);
	}

	void loadFoldedFoldersForCurrentContext() {
		WaypointListFoldStateStore.loadFolders(foldedFolderIds);
	}

	void persistFoldedFoldersForCurrentContext() {
		WaypointListFoldStateStore.persistFolders(foldedFolderIds);
	}

	void setFolderAnimTarget(String folderId, boolean open) {
		WaypointListFoldAnimationModel.setTarget(folderId, open, folderAnimTargets, folderAnimProgress);
	}

	void setGroupAnimTarget(String groupId, boolean open) {
		WaypointListFoldAnimationModel.setTarget(groupId, open, groupAnimTargets, groupAnimProgress);
	}

	void updateFoldAnimations() {
		WaypointListFoldAnimationModel.UpdateResult result = WaypointListFoldAnimationModel.updateAnimations(
			UiAnimations.enabled(),
			folderAnimProgress,
			folderAnimTargets,
			foldedFolderIds,
			closingFolderIds,
			groupAnimProgress,
			groupAnimTargets,
			foldedGroupIds,
			closingGroupIds,
			foldAnimationRebuildPending,
			lastFoldAnimUpdateMs,
			this::persistFoldedFoldersForCurrentContext,
			this::persistFoldedGroupsForCurrentContext,
			() -> {
				WaypointListFoldAnimationModel.clearToggleAnimationTracking(folderToggleAnimFolderIds, folderToggleAnimGroupIds);
				folderToggleAnimTargetOpen = null;
			}
		);
		lastFoldAnimUpdateMs = result.lastUpdateMs();
		foldAnimationRebuildPending = result.rebuildPending();
	}

	void ensureLayoutCache() {
		WaypointListLayoutCacheModel.Result result = WaypointListLayoutCacheModel.compute(
			listEntries,
			layoutRowTops,
			layoutRowClipTops,
			layoutRowClipBottoms,
			layoutRowReveal,
			listTop,
			listHeight,
			listScroll,
			listSpacing,
			listRowGap,
			entry -> WaypointListFoldAnimationModel.entryProgress(
				entry,
				UiAnimations.enabled(),
				folderAnimProgress,
				folderAnimTargets,
				foldedFolderIds,
				groupAnimProgress,
				groupAnimTargets,
				foldedGroupIds
			),
			folderId -> WaypointListFoldAnimationModel.easedProgress(folderId, folderAnimProgress, folderAnimTargets, foldedFolderIds),
			groupId -> WaypointListFoldAnimationModel.easedProgress(groupId, groupAnimProgress, groupAnimTargets, foldedGroupIds)
		);
		layoutRowTops = result.rowTops();
		layoutRowClipTops = result.rowClipTops();
		layoutRowClipBottoms = result.rowClipBottoms();
		layoutRowReveal = result.rowReveal();
		layoutContentHeight = result.contentHeight();
	}

	WaypointMenuNavigation.State nav() {
		if (navState == null) {
			navState = WaypointsClient.getWaypointMenuNavigationForCurrentContext();
		}
		return navState;
	}

	void updateBackButtonState() {
		if (backButton != null) {
			WaypointMenuNavigation.State n = nav();
			backButton.active = n != null && n.canGoBack();
		}
	}

	boolean isRootScope() {
		return WaypointListNavigationModel.isRootScope(nav());
	}

	boolean isFolderScopeWithGroups() {
		return WaypointListNavigationModel.isFolderScopeWithGroups(WaypointsClient.waypointManager, nav());
	}

	boolean isContainerScope() {
		return WaypointListNavigationModel.isContainerScope(nav());
	}

	boolean isBackDropTarget(double mouseX, double mouseY) {
		if (backButton == null || !backButton.visible || !backButton.active) {
			return false;
		}
		WaypointMenuNavigation.State n = nav();
		if (n == null || !n.canGoBack()) {
			return false;
		}
		return WaypointListRules.isMouseOverRect(mouseX, mouseY, backButton.getX(), backButton.getY(), backButton.getWidth(), backButton.getHeight());
	}

	boolean isEmptyListSpaceDrop(double mouseX, double mouseY) {
		return WaypointListHitGeometry.emptyListSpaceDrop(
			mouseX,
			mouseY,
			listEntries,
			listLeft,
			listTop,
			listWidth,
			listHeight,
			this::rowTopForIndex,
			listRowHeight
		);
	}

	int folderTopDropZonePx() {
		return WaypointListHitGeometry.folderTopDropZonePx(listRowHeight);
	}

	List<Integer> folderIndicesInList() {
		return WaypointListHitGeometry.folderIndices(listEntries);
	}

	boolean isMouseInFolderSection(double mouseY, List<Integer> folderIndices) {
		return WaypointListHitGeometry.mouseInFolderSection(mouseY, folderIndices, this::rowTopForIndex, listRowHeight);
	}

	DropTarget resolveNearestFolderDropTarget(double mouseY, List<Integer> folderIndices) {
		return WaypointListHitGeometry.nearestFolderDropTarget(mouseY, folderIndices, listEntries, this::rowTopForIndex, listRowHeight);
	}

	boolean isFolderToggleOpen() {
		return WaypointListNavigationModel.isFolderToggleOpen(
			WaypointsClient.waypointManager,
			nav(),
			foldedFolderIds,
			closingFolderIds,
			foldedGroupIds,
			closingGroupIds
		);
	}

	boolean isSearchActive() {
		return WaypointListSearchListModel.isSearchActive(searchBox != null ? searchBox.getValue() : null);
	}

	void updateFolderToggleButtonState() {
		if (folderToggleButton == null) {
			return;
		}
		if (mapEditorOnly && !(this instanceof WaypointMapListPanel)) {
			folderToggleButton.visible = false;
			folderToggleButton.active = false;
			return;
		}
		boolean show = isRootScope() || isFolderScopeWithGroups();
		boolean active = show && !isSearchActive() && WaypointListNavigationModel.hasFolderToggleTargets(WaypointsClient.waypointManager, nav());
		folderToggleButton.visible = show;
		folderToggleButton.active = active;
		updateHeaderLayoutForFolderToggle();
	}

	boolean hasFolderToggleTargets() {
		return WaypointListNavigationModel.hasFolderToggleTargets(WaypointsClient.waypointManager, nav());
	}

	private void updateHeaderLayoutForFolderToggle() {
		boolean showFolderToggle = isRootScope() || isFolderScopeWithGroups();
		WaypointListHeaderLayout.applyToggleLayout(
			backButton,
			searchBox,
			dimensionButton,
			folderToggleButton,
			listLeft,
			listWidth,
			uiScale,
			showFolderToggle,
			WaypointListColorPickerController.largeUiScale(this) && (windowWidth < 760 || windowHeight < 430)
		);
	}

	void toggleAllFoldersFolded() {
		WaypointListFoldActions.toggleAllFoldersFolded(this);
	}

	void onNavigationChanged() {
		WaypointListNavigationActions.onNavigationChanged(this);
	}

	void goBackNavigation() {
		WaypointListNavigationActions.goBack(this);
	}

	boolean isOverFoldControl(ListEntry entry, double mouseX) {
		return WaypointListNavigationActions.isOverFoldControl(this, entry, mouseX);
	}

	boolean handleListEntryDoubleClick(ListEntry entry) {
		return WaypointListNavigationActions.handleListEntryDoubleClick(this, entry);
	}

	String navigationCrumbText() {
		return WaypointListDisplayText.navigationCrumbText(nav(), WaypointsClient.waypointManager);
	}

	void maybeAddWaypointToActiveScope(Waypoint waypoint) {
		WaypointListNavigationActions.maybeAddWaypointToActiveScope(this, waypoint);
	}

	boolean maybeExitDeathsFolderAfterWaypointCreated(Waypoint created) {
		return WaypointListNavigationActions.maybeExitDeathsFolderAfterWaypointCreated(this, created);
	}

	boolean maybeNavigateToContainerAfterWaypointCreated(Waypoint created) {
		return WaypointListNavigationActions.maybeNavigateToContainerAfterWaypointCreated(this, created);
	}

	void prepareResumeAfterChild(boolean createMode, String selectedId) {
		this.resumeCreateMode = createMode;
		this.resumeSelectedId = selectedId;
	}

	static float computeMenuScreenScale(Minecraft mc, ModConfig cfg, int actualW, int actualH) {
		float baseScale = UiScale.menuScaleFactor(mc, cfg);
		if (actualW <= 0 || actualH <= 0 || mc == null || mc.getWindow() == null) {
			return baseScale;
		}

		float desiredGuiScale = Mth.clamp(UiScale.menuTargetGuiScale(mc, cfg), 0.25f, 5.0f);

		float comfortableFit = Math.min(actualW / 980.0f, actualH / 620.0f);
		float minimumLayoutFit = desiredGuiScale >= 3.0f
			? Math.min(actualW / 640.0f, actualH / 360.0f)
			: Math.min(actualW / 760.0f, actualH / 420.0f);
		float fitScale = comfortableFit;
		if (desiredGuiScale > 2.0f) {
			float t = desiredGuiScale >= 3.0f ? 1.0f : Mth.clamp(desiredGuiScale - 2.0f, 0.0f, 1.0f);
			fitScale = Mth.lerp(t, comfortableFit, Math.max(comfortableFit, minimumLayoutFit));
		}

		float allowedMax = Math.min(baseScale, fitScale);
		float scale = Mth.clamp(allowedMax, 0.25f, baseScale);
		return UiScale.snapMenuScaleFactor(mc, scale, allowedMax);
	}

	@Override
	protected void init() {
		LOGGER.info("WaypointListScreen.init called - width: {}, height: {}", this.width, this.height);
		WaypointListInitControlsCoordinator.initScreen(this);
	}

	void finishInitLayoutAndRestoreSelection(
		int panelPadding,
		int btnH,
		int footerActionY,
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
		WaypointListDetailsStateController.layoutPropertiesWidgets(this);
		WaypointListDetailsStateController.snapshotDetailsDesiredVisibility(this);
		WaypointListDetailsStateController.layoutDetailsScrollWidgets(this);
		WaypointListInitControlsCoordinator.initFooterActionButtons(this, panelPadding, btnH, footerActionY);
		applySearchFilter();
		rebuildList();
		WaypointListInitControlsCoordinator.restoreSelectionStateAfterInit(this, prevInitialized, prevSelectedId, prevName, prevX, prevY, prevZ, prevHue, prevSat, prevVal);
	}

	void onNameFieldChanged(String value) {
		WaypointListFieldChangeController.onNameFieldChanged(this, value);
	}

	@Override
	public void tick() {
		super.tick();
		WaypointListTickController.tick(this, System.currentTimeMillis());
	}

	@Override
	public void removed() {
		super.removed();
		WaypointListTickController.persistUndoHistoryForCurrentContext(this);
	}

	public void onExternalNavigationChanged() {
		onNavigationChanged();
	}

	void loadUndoHistoryForCurrentContextIfNeeded() {
		undoHistoryLoaded = WaypointUndoHistoryStore.loadCurrentIfNeeded(undoHistoryLoaded, undoStack, redoStack);
	}

	public void requestRefresh() {
		refreshRequested = true;
	}

	int sc(int v) {
		return WaypointListViewportModel.sc(v);
	}

	int scCeil(int v) {
		return WaypointListViewportModel.scCeil(v);
	}

	void applySearchFilter() {
		WaypointListSearchListModel.applySearchFilter(this);
	}

	ModConfig.WaypointMenuSortOrder currentSortOrder() {
		return WaypointListRules.currentSortOrder(WaypointsClient.getConfig());
	}

	void warnSortOverrideIfNeeded() {
		if (dragSortWarningShown || isCustomSortOrder()) {
			return;
		}
		showStatusToast(WaypointListSearchListModel.sortOverrideWarningMessage(currentSortOrder()));
		dragSortWarningShown = true;
	}

	// Group view always shows the group's members in the list.
	int rowTopForIndex(int index) {
		ensureLayoutCache();
		return WaypointListViewportModel.rowTopForIndex(index, layoutRowTops, listTop, listScroll, listSpacing);
	}

	void clearMultiSelection() {
		WaypointListSelectionController.clearMultiSelection(this);
	}

	void applyMultiAction(MultiAction action, List<Waypoint> selection) {
		Waypoint result = WaypointMultiActionService.applyAction(
			action, selection, WaypointsClient.waypointManager, WaypointsClient.getConfig(), this::applyDefaultLabelPreset
		);
		if (result == null) {
			return;
		}
		WaypointsClient.saveWaypoints();
		applySearchFilter();
		clearMultiSelection();
		selectWaypoint(result);
	}

	void combineSelectedClumps(List<Waypoint> selection) {
		if (selection == null || selection.size() < 2) {
			return;
		}
		Waypoint result = WaypointsClient.waypointManager.combineClumps(selection);
		if (result == null) {
			return;
		}
		WaypointsClient.saveWaypoints();
		applySearchFilter();
		clearMultiSelection();
		selectWaypoint(result);
	}
	void deleteSelection(List<Waypoint> selection) {
		WaypointListDeleteActions.deleteSelection(this, () -> this.minecraft, selection);
	}

	void selectAllInScope() {
		WaypointListSelectionController.selectAllInScope(this);
	}
	boolean copySelectionToClipboard() {
		return WaypointListClipboardDimensionActions.copySelectionToClipboard(this);
	}
	boolean cutSelectionToClipboard() {
		return WaypointListClipboardDimensionActions.cutSelectionToClipboard(this);
	}
	void copySelectedCoordsToClipboard() {
		WaypointListClipboardDimensionActions.copySelectedCoordsToClipboard(this);
	}
	boolean tryPasteCoordsIntoCreateDraftFromClipboard() {
		return WaypointListClipboardDimensionActions.tryPasteCoordsIntoCreateDraftFromClipboard(this);
	}
	boolean tryPasteCoordsIntoSelectedNormalFromClipboard() {
		return WaypointListClipboardDimensionActions.tryPasteCoordsIntoSelectedNormalFromClipboard(this);
	}

	boolean tryPasteImportFromClipboard() {
		return WaypointListClipboardDimensionActions.tryPasteImportFromClipboard(this);
	}

	DimensionOption conversionTargetForWaypoint(Waypoint waypoint) {
		return WaypointListClipboardDimensionActions.conversionTargetForWaypoint(this, waypoint);
	}

	String conversionLabelForWaypoint(Waypoint waypoint) {
		return WaypointListClipboardDimensionActions.conversionLabelForWaypoint(this, waypoint);
	}

	void copyWaypointToConvertedDimensionAndNavigate(Waypoint waypoint, DimensionOption targetDimension) {
		WaypointListClipboardDimensionActions.copyWaypointToConvertedDimensionAndNavigate(this, waypoint, targetDimension);
	}

	boolean isDragOverDimensionButton(double mx, double my) {
		return dimensionButton != null && dimensionButton.visible && dimensionButton.active
			&& mx >= dimensionButton.getX() && mx < dimensionButton.getX() + dimensionButton.getWidth()
			&& my >= dimensionButton.getY() && my < dimensionButton.getY() + dimensionButton.getHeight();
	}

	boolean isDragEligibleForDimensionDrop() {
		return draggingActive
			&& dragSelectionIds.size() <= 1
			&& draggingEntry != null
			&& draggingEntry.waypoint != null
			&& draggingEntry.waypoint.getType() == Waypoint.Type.NORMAL
			&& WaypointDimensionCopyService.dragDropConvertTarget(menuDimension) != null;
	}

	void clearTextInputFocus() {
		WaypointListTextInputFocus.clear(nameField, xField, yField, zField, searchBox);
		setFocused(null);
		editUndoCaptured = false;
		editUndoKey = null;
	}

	boolean isAnyTextInputFocused() {
		return WaypointListTextInputFocus.anyFocused(nameField, xField, yField, zField, searchBox);
	}

	void pushUndoState() {
		WaypointListUndoController.pushUndoState(this);
	}

	void pushUndoState(UndoState state) {
		WaypointListUndoController.pushUndoState(this, state);
	}

	void pushUndoStateForEditIfNeeded(String key) {
		WaypointListUndoController.pushUndoStateForEditIfNeeded(this, key);
	}

	void undo() {
		WaypointListUndoController.undo(this);
	}

	void redo() {
		WaypointListUndoController.redo(this);
	}

	UndoState captureUndoState() {
		return WaypointListUndoController.captureUndoState(this);
	}

	void restoreUndoState(UndoState state) {
		WaypointListUndoController.restoreUndoState(this, state);
	}

	void toggleLockSelection(List<Waypoint> selection) {
		WaypointListLockActions.toggle(selection, WaypointsClient.waypointManager, this::pushUndoState, this::rebuildList, this::updateActionButtons);
	}

	void removeFromGroup(String groupId, List<Waypoint> selection) {
		WaypointListContainerActions.removeFromGroup(
			groupId,
			selection,
			WaypointsClient.waypointManager,
			this::pushUndoState,
			this::applySearchFilter,
			this::clearMultiSelection,
			this::rebuildList,
			this::updateActionButtons
		);
	}

	void removeFromFolder(String folderId, List<Waypoint> selection) {
		WaypointListContainerActions.removeFromFolder(
			folderId,
			selection,
			WaypointsClient.waypointManager,
			this::isDeathsFolderId,
			this::showStatusToast,
			this::pushUndoState,
			this::applySearchFilter,
			this::clearMultiSelection,
			this::rebuildList,
			this::updateActionButtons
		);
	}

	void createFolderFromContext() {
		WaypointListCreateActions.createFolderFromContext(
			WaypointsClient.waypointManager,
			this::pushUndoState, this::applySearchFilter, this::rebuildList, this::selectWaypoint
		);
	}

	void createQuickWaypointFromContext() {
		WaypointListCreateActions.createQuickWaypointFromContext(this, this.minecraft);
	}

	boolean isDeathsFolderId(String folderId) {
		return WaypointMultiActionService.isDeathsFolderId(folderId, WaypointsClient.waypointManager);
	}

	boolean isHopliteFolderId(String folderId) {
		return WaypointMultiActionService.isHopliteFolderId(folderId, WaypointsClient.waypointManager);
	}

	boolean isAllowedHopliteFolderMember(Waypoint waypoint) {
		return com.wwaypoints.client.SystemFolderService.isHopliteFolderMemberAllowed(
			waypoint,
			candidate -> candidate.isAutoSupplyDrop() || candidate.isAutoPickWaypoint() || WaypointsClient.isAutoPickWaypoint(candidate)
		);
	}

	boolean isHopliteWaypoint(Waypoint waypoint) {
		return waypoint != null && (waypoint.isAutoSupplyDrop() || waypoint.isAutoPickWaypoint() || WaypointsClient.isAutoPickWaypoint(waypoint));
	}

	ListEntry entryAt(double mouseX, double mouseY) {
		if (!isMouseOverList(mouseX, mouseY)) {
			return null;
		}
		ensureLayoutCache();
		if (layoutRowTops == null) {
			return null;
		}
		return WaypointListHitGeometry.entryAt(mouseY, listEntries, layoutRowTops, layoutRowReveal, listTop, listHeight, listRowHeight);
	}

	ResolvedDropTarget computeDropTarget(double mouseX, double mouseY, boolean multiDragging) {
		return WaypointListDropController.computeDropTarget(this, mouseX, mouseY, multiDragging);
	}

	void clearDragSelection() {
		WaypointListDragCollapseController.clearDragSelection(this);
	}

	void beginDragCollapseForSelection() {
		WaypointListDragCollapseController.beginDragCollapseForSelection(this);
	}

	void restoreDragCollapsedContainers() {
		WaypointListDragCollapseController.restoreDragCollapsedContainers(this);
	}

	void captureDragSelection() {
		WaypointListDragCollapseController.captureDragSelection(this);
	}

	DropTarget resolveEmptySpaceDropTargetForDrag() {
		return WaypointListDragCollapseController.resolveEmptySpaceDropTargetForDrag(this);
	}

	boolean isMouseOverList(double mouseX, double mouseY) {
		return WaypointListHitGeometry.listContains(mouseX, mouseY, listLeft, listTop, listWidth, listHeight);
	}

	boolean isDragStartAllowed(ListEntry entry, double mouseX) {
		if (entry == null) {
			return false;
		}
		return WaypointListRules.isDragStartAllowed(mouseX, listLeft, listWidth);
	}

	double clampListScroll(double value, int contentHeight) {
		return WaypointListViewportModel.clampListScroll(value, contentHeight, listHeight, listScrollPadding);
	}

	boolean isDragOutOfContainer(double mouseX, int indent, boolean inContainer) {
		return WaypointListDropController.isDragOutOfContainer(this, mouseX, indent, inContainer);
	}

	List<ListEntry> getMultiDragEntriesInListOrder() {
		return WaypointDragSelectionModel.entriesInListOrder(dragSelectionOrderedIds, multiSelectedIds, listEntries);
	}

	boolean handleDropMulti(ListEntry dragged, ListEntry target, boolean dropAfter, double mouseX, double mouseY, boolean allowMoveInto) {
		return WaypointListMultiDropActions.handleDropMulti(this, dragged, target, dropAfter, mouseX, mouseY, allowMoveInto);
	}

	boolean moveDragSelectionToRootFromContainer() {
		return WaypointListDragMoveOutActions.moveDragSelectionToRootFromContainer(this);
	}

	void rebuildList() {
		listEntries.clear();
		listEntries.addAll(WaypointListSearchListModel.buildListEntries(this));
		int content = listEntries.isEmpty() ? 0 : (listEntries.size() * listSpacing - listRowGap);
		listScroll = clampListScroll(listScroll, content);
		liveRefreshHash = WaypointListLiveHash.compute(WaypointsClient.waypointManager);
	}

	void enterCreateMode(boolean fillFromPlayer) {
		WaypointListCreateActions.enterCreateMode(this, fillFromPlayer);
	}

	void enterCreateModeAt(BlockPos pos) {
		WaypointListCreateActions.enterCreateModeAt(this, pos);
	}

	void enterCreateModeFromPreset(WaypointCreatePreset preset) {
		WaypointListCreateActions.enterCreateModeFromPreset(this, preset);
	}

	void clearCreateCoordHints() {
		WaypointListCreateActions.clearCreateCoordHints(this);
	}

	void applyCreateCoordHints(BlockPos pos) {
		WaypointListCreateActions.applyCreateCoordHints(this, pos);
	}

	void primaryAction() {
		WaypointListCreateActions.primaryAction(this);
	}

	void selectWaypoint(Waypoint waypoint) {
		WaypointListSelectionDetailsController.selectWaypoint(this, waypoint);
	}

	Waypoint.LabelType getCurrentEditLabelType() {
		Waypoint anchor = currentEditAnchor();
		if (anchor != null) {
			return anchor.getLabelType();
		}
		ModConfig.TypeDefaults d = createDraftDefaults();
		return d != null ? WaypointListRules.normalizeLabelType(d.labelType) : Waypoint.LabelType.INITIAL;
	}

	Waypoint.DisplayMode getCurrentEditDisplayMode() {
		Waypoint anchor = currentEditAnchor();
		if (anchor != null) {
			return WaypointListRules.normalizeDisplayMode(anchor.getDisplayMode());
		}
		ModConfig.TypeDefaults d = createDraftDefaults();
		return WaypointListRules.normalizeDisplayMode(d != null ? d.displayMode : null);
	}

	void setEditLabelType(Waypoint.LabelType type) {
		WaypointListLabelStyleActions.setEditLabelType(this, type);
	}

	BlockPos currentDraftOrPlayerPosition() {
		BlockPos pos = readPosFromFields();
		if (pos == null && this.minecraft != null && this.minecraft.player != null) {
			pos = WaypointsClient.standingWaypointPos(this.minecraft.player);
		}
		return pos;
	}

	@Override
	public void onPresetLibraryClosed() {
		LabelPresetStore.ensureLoaded();
	}

	@Override
	public void openPresetForEditing(String presetId) {
		WaypointListStyleEditingController.openPresetForEditing(this, presetId);
	}

	boolean isCurrentLockEnabled() {
		List<Waypoint> bulkSelection = currentBulkEditSelection();
		if (!bulkSelection.isEmpty() && currentBulkEditCollection() != null) {
			return WaypointListLockActions.anyDirectlyLocked(bulkSelection);
		}
		return selected != null && selected.isLocked();
	}

	boolean isCurrentWaypointVisible() {
		return WaypointListVisibilityActions.isCurrentVisible(currentBulkEditSelection(), currentBulkEditCollection(), selected);
	}

	void toggleCurrentWaypointVisible() {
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

	void toggleCurrentLock() {
		List<Waypoint> bulkSelection = currentBulkEditSelection();
		if (!bulkSelection.isEmpty() && currentBulkEditCollection() != null) {
			toggleLockSelection(bulkSelection);
			return;
		}
		if (selected != null) {
			toggleLockSelection(List.of(selected));
		}
	}

	void applyHexColorIfValid(String raw) {
		WaypointListColorPickerController.applyHexColorIfValid(this, raw);
	}

	boolean isSelectedLockedIncludingContainers() {
		return isWaypointLockedIncludingContainers(selected);
	}

	Component lockedEditTooltip() {
		Waypoint owner = selected != null ? WaypointsClient.waypointManager.lockedContainerFor(selected) : null;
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

	boolean hasValidCoordinates() {
		return WaypointListCoordinateFields.hasValidCoordinates(xField, yField, zField, selected == null && createHintsActive, createHintX, createHintY, createHintZ);
	}

	BlockPos readPosFromFields() {
		return WaypointListCoordinateFields.readPos(xField, yField, zField, selected == null && createHintsActive, createHintX, createHintY, createHintZ, selected != null ? selected.getY() : null);
	}

	void updateActionButtons() {
		WaypointDetailsActionUpdater.update(this);
	}

	void onCoordsChanged() {
		WaypointListFieldChangeController.onCoordsChanged(this);
	}

	void markDirty() {
		dirty = true;
		lastDirtyAtMs = System.currentTimeMillis();
	}


	String iconIdForWorldBlock(BlockPos pos) {
		return WorldBlockIconService.iconIdForWorldBlock(pos);
	}

	String iconIdForWorldBlockIgnoringAir(BlockPos pos) {
		return WorldBlockIconService.iconIdForWorldBlockIgnoringAir(pos);
	}

	ClumpIconChoice mostCommonBlockIconForClump(String clumpId, String currentIconId) {
		return WaypointWorldBlockIconLookup.mostCommonBlockIconForClump(
			clumpId,
			currentIconId,
			DEFAULT_ICON_ID,
			this.minecraft,
			this::iconIdForWorldBlockIgnoringAir,
			bound -> net.minecraft.util.RandomSource.create().nextInt(bound)
		);
	}

	void createWaypoint() {
		WaypointListCreateActions.createWaypoint(this);
	}

	void closeAfterCreate() {
		closeScreen();
	}

	@Override
	public void onClose() {
		closeScreen();
	}

	void closeScreen() {
		if (mapEditorOnly) {
			WaypointListDeleteActions.flushPendingDeleteAnimation(this);
			if (client() != null) {
				WaypointsClient.onWaypointMenuClosed(client());
			}
			if (ScreenPopupHost.closeCurrent()) return;
		}
		WaypointListScreenActions.closeScreen(this);
	}

	void deleteSelected() {
		WaypointListScreenActions.deleteSelected(this);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (WaypointListScaleAnimation.inputBlocked(this)) {
			return true;
		}
		return WaypointListMouseClickHandler.mouseClicked(this, event, doubleClick, super::mouseClicked);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
		if (WaypointListScaleAnimation.inputBlocked(this)) {
			return true;
		}
		return WaypointListMouseDragHandler.mouseDragged(this, event, deltaX, deltaY, super::mouseDragged);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (WaypointListScaleAnimation.inputBlocked(this)) {
			return true;
		}
		return WaypointListMouseDragHandler.mouseReleased(this, event, super::mouseReleased);
	}

	boolean finishDetailsDrag(MouseButtonEvent event) {
		return WaypointListScreenActions.finishDetailsDrag(this, event);
	}

	boolean finishListDrag(MouseButtonEvent event) {
		return WaypointListDropController.finishListDrag(this, event);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
		return WaypointListScrollHandler.mouseScrolled(this, mouseX, mouseY, deltaX, deltaY, super::mouseScrolled);
	}

	@Override
	public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
		return WaypointListKeyHandler.keyPressed(this, this.minecraft, event, super::keyPressed);
	}

	@Override
	public boolean charTyped(net.minecraft.client.input.CharacterEvent event) {
		if (WaypointFolderKeybindCaptureController.handleChar(this)) return true;
		if (event != null && event.codepoint() == ' ' && WaypointListCoordinateFields.focusNextCoordinateField(this)) return true;
		if (event != null && event.codepoint() == '~' && WaypointListCoordinateFields.setFocusedYFieldDynamic(this)) return true;
		if (event != null
			&& WaypointListCoordinateFields.focusedCoordinateFieldExists(this)
			&& !WaypointListCoordinateFields.isAllowedFocusedCoordinateFieldCharacter(this, event.codepoint())) {
			return true;
		}
		return super.charTyped(event);
	}

	@Override
	public boolean keyReleased(net.minecraft.client.input.KeyEvent event) {
		if (WaypointFolderKeybindCaptureController.active(this)) {
			return true;
		}
		if (event != null) {
			int key = event.key();
			if (key == GLFW.GLFW_KEY_Z || key == GLFW.GLFW_KEY_LEFT_CONTROL || key == GLFW.GLFW_KEY_RIGHT_CONTROL) {
				undoRedoHeld = false;
			}
		}
		return super.keyReleased(event);
	}

	boolean isCreateDraftInProgress() {
		return WaypointListCreateActions.isCreateDraftInProgress(this);
	}

	@Override
	public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float delta) {
		WaypointListScreenRenderer.render(this, guiGraphics, mouseX, mouseY, delta, (g, mx, my, d) -> super.render(g, mx, my, d));
	}

	static final int QUICK_COLOR_SWATCH_COUNT = 9;

	void renderCustomizeTooltips(GuiGraphics guiGraphics, int mouseX, int mouseY, int tooltipMouseX, int tooltipMouseY) {
		WaypointListTooltipRenderer.renderCustomizeTooltips(this, guiGraphics, mouseX, mouseY, tooltipMouseX, tooltipMouseY);
	}

	@Override
	public boolean shouldCloseOnEsc() {
		return true;
	}

	net.minecraft.client.gui.Font waypointListFont() {
		return this.font;
	}

	void renderList(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        WaypointListRenderer.render(this, guiGraphics, mouseX, mouseY);
    }

	boolean isRectFullyInsideListViewport(int x, int y, int w, int h) {
		return WaypointListViewportModel.rectFullyInsideListViewport(x, y, w, h, listLeft, listTop, listWidth, listHeight);
	}

	Identifier folderIconTexture(String folderId, boolean folded) {
		return WaypointListFoldAnimationModel.folderIconTexture(
			folderId,
			folded,
			WaypointListFoldAnimationModel.easedProgress(folderId, folderAnimProgress, folderAnimTargets, foldedFolderIds),
			FOLDER_CLOSED_ICON_TEX,
			FOLDER_OPEN_ICON_TEX,
			FOLDER_HALF_ICON_TEX
		);
	}

	Identifier folderToggleIconTexture() {
		return WaypointListFoldAnimationModel.folderToggleIconTexture(
			folderToggleAnimTargetOpen,
			folderToggleAnimFolderIds,
			folderToggleAnimGroupIds,
			folderAnimTargets,
			groupAnimTargets,
			() -> {
				WaypointListFoldAnimationModel.clearToggleAnimationTracking(folderToggleAnimFolderIds, folderToggleAnimGroupIds);
				folderToggleAnimTargetOpen = null;
			},
			this::isFolderToggleOpen,
			FOLDER_OPEN_ICON_TEX,
			FOLDER_CLOSED_ICON_TEX,
			FOLDER_HALF_ICON_TEX
		);
	}

	void setFolderToggleAnimationTracking(Set<String> folderIds, Set<String> groupIds, boolean open) {
		folderToggleAnimTargetOpen = WaypointListFoldAnimationModel.setToggleAnimationTracking(
			folderToggleAnimFolderIds,
			folderToggleAnimGroupIds,
			folderIds,
			groupIds,
			open
		);
	}

	void renderListScrollbar(GuiGraphics guiGraphics) {
		ensureLayoutCache();
		WaypointListScrollbarRenderer.render(guiGraphics, layoutContentHeight, listScrollPadding, listHeight, listLeft, listWidth, listTop, listScroll);
	}

	void openContextMenu(ListEntry entry, int mouseX, int mouseY) {
		WaypointListContextMenuController.open(this, entry, mouseX, mouseY);
	}

	boolean canTeleportFromContextMenu() {
		return WaypointListTeleportActions.canTeleport(this.minecraft);
	}

	void teleportToWaypoint(Waypoint waypoint) {
		WaypointListTeleportActions.teleport(this.minecraft, waypoint, WaypointListClipboardDimensionActions.getMenuDimensionForActions(this), WaypointsClient.waypointManager);
	}

	void setHidden(List<Waypoint> selection, boolean hidden) {
		WaypointListVisibilityActions.setHidden(
			selection,
			hidden,
			foldedGroupIds,
			foldedFolderIds,
			this::pushUndoState,
			this::persistFoldedGroupsForCurrentContext,
			this::persistFoldedFoldersForCurrentContext,
			this::markDirty,
			() -> WaypointListScreenActions.refreshWaypointsList(this),
			this::requestRefresh
		);
	}

	void openTemplatePicker() {
		WaypointListTemplateActions.openTemplatePicker(this.minecraft, this, () -> WaypointListScreenActions.refreshWaypointsList(this));
	}

	void createTemplateFromGroup(Waypoint group) {
		WaypointListTemplateActions.createTemplateFromGroup(this.minecraft, this, group, contextMenuX, contextMenuY);
	}

	boolean canCreateTemplateFromGroup(Waypoint group) {
		return WaypointListTemplateActions.canCreateTemplateFromGroup(this.minecraft, group, WaypointsClient.getConfig(), WaypointsClient.waypointManager);
	}

	void closeContextMenu() {
		WaypointListContextMenuController.close(this);
	}

	boolean handleContextMenuClick(double mouseX, double mouseY) {
		return WaypointListContextMenuController.handleClick(this, mouseX, mouseY);
	}

	boolean isMouseOverContextMenu(double mouseX, double mouseY) {
		return WaypointListContextMenuController.isMouseOver(this, mouseX, mouseY);
	}

	void renderContextMenu(GuiGraphics guiGraphics, int mouseX, int mouseY) {
		WaypointListContextMenuController.render(this, guiGraphics, mouseX, mouseY);
	}

	@Override
	public boolean isPauseScreen() {
		return true;
	}

}
