package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.WidgetVisibility;

import com.wwaypoints.client.WaypointCreationStyle;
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
abstract class WaypointListScreenState extends com.wwaypoints.client.compat.CompatScreen implements PresetLibraryScreen.PresetLibraryParent {
	final List<ListEntry> listEntries = new ArrayList<>();
	final WaypointListSearchIndex searchIndex = new WaypointListSearchIndex();
	final Set<String> filteredIds = new HashSet<>();
	final Set<String> searchEditIds = new HashSet<>();
	final Set<String> multiSelectedIds = new HashSet<>();
	final Set<String> foldedGroupIds = new HashSet<>();
	final Set<String> foldedFolderIds = new HashSet<>();
	final Set<String> closingGroupIds = new HashSet<>();
	final Set<String> closingFolderIds = new HashSet<>();
	final java.util.Map<String, Float> folderAnimProgress = new java.util.HashMap<>();
	final java.util.Map<String, Boolean> folderAnimTargets = new java.util.HashMap<>();
	final java.util.Map<String, Float> groupAnimProgress = new java.util.HashMap<>();
	final java.util.Map<String, Boolean> groupAnimTargets = new java.util.HashMap<>();
	final Set<String> folderToggleAnimFolderIds = new HashSet<>();
	final Set<String> folderToggleAnimGroupIds = new HashSet<>();
	Boolean folderToggleAnimTargetOpen;
	long lastFoldAnimUpdateMs;
	final WaypointListLayoutCacheModel listLayout = new WaypointListLayoutCacheModel(
		entry -> WaypointListFoldAnimationModel.entryProgress(entry,
			folderAnimProgress, folderAnimTargets, foldedFolderIds, groupAnimProgress, groupAnimTargets, foldedGroupIds),
		id -> WaypointListFoldAnimationModel.easedProgress(id, folderAnimProgress, folderAnimTargets, foldedFolderIds),
		id -> WaypointListFoldAnimationModel.easedProgress(id, groupAnimProgress, groupAnimTargets, foldedGroupIds)
	);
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
	WaypointListTickController.PendingEdit pendingEdit;
	boolean partyPersonalFolderColorDirty;
	boolean createDraftTextTouched;
	boolean createDraftStyleTouched;
boolean createDraftLabelTouched;
LabelGlobals createDraftGlobals;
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
	WaypointSharedFolderEditor sharedFolderEditor;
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
	UiButton addWaypointButton;
	EditBox searchBox;
	/** The search placeholder; the compact large layout shortens it. */
	String searchHint = "Search...";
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
	UiDropdown<DimensionOption> dimensionButton;
	SharingInvitationButton invitationButton;
	int headerBaseDimensionWidth;
	int renderedInvitationCount = -1;
	int renderedIncomingInvitationCount = -1;
	int currentInvitationCount() {
		return menuDimension == null ? 0 : com.wwaypoints.client.sharing.WaypointSharingService.get()
			.invitations(menuDimension.dimensionId).size();
	}
	int currentIncomingInvitationCount() {
		return menuDimension == null ? 0 : (int) com.wwaypoints.client.sharing.WaypointSharingService.get()
			.invitations(menuDimension.dimensionId).stream()
			.filter(com.wwaypoints.client.sharing.WaypointSharingService.Invitation::incoming)
			.count();
	}
	DimensionOption menuDimension;
	WaypointMenuNavigation.State navState;
	WaypointUndoHistoryStore.Context navigationContext;
	AbstractWidget createButton;
	AbstractWidget deleteButton;
	AbstractWidget shareButton;
	AbstractWidget stopSharingButton;
	AbstractWidget closeButton;
	UiTextureButton windowCloseButton;
	UiTextureButton windowSettingsButton;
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
	WaypointCreationStyle createDraftStyle;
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
	long editAccessStamp = Long.MIN_VALUE;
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
	boolean editUndoCaptured;
	String editUndoKey;
	final long screenOpenAnimStartMs = System.currentTimeMillis();

	WaypointListScreenState(String initialSelectedId, BlockPos initialCreatePos, WaypointCreatePreset initialCreatePreset, boolean mapEditorOnly) {
		super(Component.literal("wWaypoints"));
		this.initialSelectedId = initialSelectedId;
		this.initialCreatePos = initialCreatePos;
		this.initialCreatePreset = initialCreatePreset;
		this.mapEditorOnly = mapEditorOnly;
	}

	final WaypointListScreen owner() {
		return (WaypointListScreen) this;
	}

	boolean isCustomSortOrder() {
		return WaypointListEditState.isCustomSortOrder();
	}

	WaypointCreationStyle newCreationStyle() {
		return WaypointListEditState.newCreationStyle();
	}

	WaypointCreationStyle createDraftStyle() {
		return WaypointListEditState.createDraftStyle(owner());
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
		return WaypointListEditState.getCurrentEditIconId(owner());
	}

	List<Waypoint> currentBulkEditSelection() {
		return WaypointListEditState.currentBulkEditSelection(owner());
	}

	EditCollection currentBulkEditCollection() {
		return WaypointListEditState.currentBulkEditCollection(owner());
	}

	boolean isBulkEditActive() {
		return WaypointListEditState.isBulkEditActive(owner());
	}

	BulkEditProfile currentBulkEditProfile() {
		return WaypointListEditState.currentBulkEditProfile(owner());
	}

	boolean bulkSelectionSupportsBlocks() {
		return WaypointListEditState.bulkSelectionSupportsBlocks(owner());
	}

	boolean commonBulkFieldsEditorActive() {
		return WaypointListEditState.commonBulkFieldsEditorActive(owner());
	}

	boolean isWaypointLockedIncludingContainers(Waypoint waypoint) {
		return WaypointListEditState.isWaypointLockedIncludingContainers(waypoint);
	}

	boolean isCurrentEditLocked() {
		return WaypointListEditState.isCurrentEditLocked(owner());
	}

	boolean bulkSelectionAllType(Waypoint.Type type) {
		return WaypointListEditState.bulkSelectionAllType(owner(), type);
	}

	Waypoint currentEditAnchor() {
		return WaypointListEditState.currentEditAnchor(owner());
	}

	void applyCreationPreset(Waypoint waypoint, WaypointCreationStyle defaults) {
		WaypointListEditState.applyCreationPreset(waypoint, defaults);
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
		startFoldAnimations();
		WaypointListFoldAnimationModel.setTarget(folderId, open, folderAnimTargets, folderAnimProgress);
	}

	void setGroupAnimTarget(String groupId, boolean open) {
		startFoldAnimations();
		WaypointListFoldAnimationModel.setTarget(groupId, open, groupAnimTargets, groupAnimProgress);
	}

	private void startFoldAnimations() {
		listLayout.invalidate();
		if (folderAnimTargets.isEmpty() && groupAnimTargets.isEmpty()) lastFoldAnimUpdateMs = System.currentTimeMillis();
	}

	void resetFoldAnimations() {
		listLayout.invalidate();
		folderAnimTargets.clear();
		folderAnimProgress.clear();
		groupAnimTargets.clear();
		groupAnimProgress.clear();
		closingFolderIds.clear();
		closingGroupIds.clear();
		WaypointListFoldAnimationModel.clearToggleAnimationTracking(folderToggleAnimFolderIds, folderToggleAnimGroupIds);
		folderToggleAnimTargetOpen = null;
		lastFoldAnimUpdateMs = 0L;
	}

	void updateFoldAnimations() {
		if (folderAnimTargets.isEmpty() && groupAnimTargets.isEmpty()) return;
		long now = System.currentTimeMillis();
		boolean enabled = UiAnimations.enabled();
		if (enabled && now <= lastFoldAnimUpdateMs) return;
		float step = enabled ? Math.min(1.0f, (now - lastFoldAnimUpdateMs) / 140.0f) : 1.0f;
		lastFoldAnimUpdateMs = now;
		listLayout.invalidate();
		boolean closed = WaypointListFoldAnimationModel.advance(folderAnimTargets, folderAnimProgress, closingFolderIds, step);
		closed |= WaypointListFoldAnimationModel.advance(groupAnimTargets, groupAnimProgress, closingGroupIds, step);
		// Both the menu and the hosted map panel advance here, even when the host does not tick us.
		if (closed) {
			owner().rebuildList();
			owner().updateActionButtons();
		}
	}

	void ensureLayoutCache() {
		boolean animate = (!folderAnimTargets.isEmpty() || !groupAnimTargets.isEmpty())
			&& UiAnimations.enabled() && !isSearchActive();
		WaypointListLayoutCacheModel.Result result = listLayout.layout(listEntries,
			listTop, listHeight, listScroll, listSpacing, listRowGap, animate);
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
			WidgetVisibility.set(backButton, backButton.active);
			updateHeaderLayoutForFolderToggle();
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
		if (backButton == null || !WidgetVisibility.get(backButton) || !backButton.active) {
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
			owner()::rowTopForIndex,
			listRowHeight
		);
	}

	int folderTopDropZonePx() {
		return WaypointListHitGeometry.folderTopDropZonePx(listRowHeight);
	}

	List<Integer> folderIndicesInList() {
		return WaypointListHitGeometry.folderIndices(
			listEntries,
			entry -> WaypointListDragRules.isFixedDeathsFolder(entry, owner()::isDeathsFolderId)
		);
	}

	boolean isMouseInFolderSection(double mouseY, List<Integer> folderIndices) {
		return WaypointListHitGeometry.mouseInFolderSection(mouseY, folderIndices, owner()::rowTopForIndex, listRowHeight);
	}

	DropTarget resolveNearestFolderDropTarget(double mouseY, List<Integer> folderIndices) {
		return WaypointListHitGeometry.nearestFolderDropTarget(mouseY, folderIndices, listEntries, owner()::rowTopForIndex, listRowHeight);
	}

	boolean isFolderToggleOpen() {
		return WaypointListNavigationModel.isFolderToggleOpen(
			WaypointsClient.waypointManager, nav(), foldedFolderIds, foldedGroupIds);
	}

	@Override
	protected void rebuildWidgets() {
		// Vanilla clears focus before init and chooses its own initial control afterwards.
		boolean searching = searchBox != null && searchBox.isFocused()
			&& (navigationContext == null || navigationContext.isCurrent());
		super.rebuildWidgets();
		if (searching && searchBox != null && WidgetVisibility.get(searchBox)) {
			owner().clearTextInputFocus();
			setFocused(searchBox);
			searchBox.setFocused(true);
		}
	}

	boolean isSearchActive() {
		return WaypointListSearchListModel.isSearchActive(searchBox != null ? searchBox.getValue() : null);
	}

	void updateFolderToggleButtonState() {
		if (folderToggleButton == null) {
			return;
		}
		boolean show = !(mapEditorOnly && !(this instanceof WaypointMapListPanel)) && (isRootScope() || isFolderScopeWithGroups());
		boolean active = show && !isSearchActive() && WaypointListNavigationModel.hasFolderToggleTargets(WaypointsClient.waypointManager, nav());
		WidgetVisibility.set(folderToggleButton, show);
		folderToggleButton.active = active;
		updateHeaderLayoutForFolderToggle();
	}

	boolean hasFolderToggleTargets() {
		return WaypointListNavigationModel.hasFolderToggleTargets(WaypointsClient.waypointManager, nav());
	}

	private void updateHeaderLayoutForFolderToggle() {
		// The map has its own header, without the editor's dimension and create controls.
		if (this instanceof WaypointMapListPanel) return;
		boolean showFolderToggle = isRootScope() || isFolderScopeWithGroups();
		WaypointListHeaderLayout.applyToggleLayout(
			backButton,
			searchBox,
			dimensionButton,
			folderToggleButton,
			addWaypointButton,
			invitationButton,
			listLeft,
			listWidth,
			uiScale,
			headerBaseDimensionWidth,
			backButton != null && WidgetVisibility.get(backButton),
			showFolderToggle,
			invitationButton != null && WidgetVisibility.get(invitationButton),
			WaypointListColorPickerController.largeUiScale(owner()) && (windowWidth < 760 || windowHeight < 430)
		);
	}

	void toggleAllFoldersFolded() {
		WaypointListFoldActions.toggleAllFoldersFolded(owner());
	}

	void onNavigationChanged() {
		WaypointListNavigationActions.onNavigationChanged(owner());
	}

	void goBackNavigation() {
		WaypointListNavigationActions.goBack(owner());
	}

	boolean isOverFoldControl(ListEntry entry, double mouseX) {
		return WaypointListNavigationActions.isOverFoldControl(owner(), entry, mouseX);
	}

	boolean handleListEntryDoubleClick(ListEntry entry) {
		return WaypointListNavigationActions.handleListEntryDoubleClick(owner(), entry);
	}

	String navigationCrumbText() {
		return WaypointListDisplayText.navigationCrumbText(nav(), WaypointsClient.waypointManager);
	}

	void maybeAddWaypointToActiveScope(Waypoint waypoint) {
		WaypointListNavigationActions.maybeAddWaypointToActiveScope(owner(), waypoint);
	}

	boolean maybeExitDeathsFolderAfterWaypointCreated(Waypoint created) {
		return WaypointListNavigationActions.maybeExitDeathsFolderAfterWaypointCreated(owner(), created);
	}

	boolean maybeNavigateToContainerAfterWaypointCreated(Waypoint created) {
		return WaypointListNavigationActions.maybeNavigateToContainerAfterWaypointCreated(owner(), created);
	}

	void prepareResumeAfterChild(boolean createMode, String selectedId) {
		this.resumeCreateMode = createMode;
		this.resumeSelectedId = selectedId;
	}

}
