package com.wwaypoints.client.screen;

import com.wwaypoints.client.GroupData;
import com.wwaypoints.client.ColorUtil;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointClipboard;
import com.wwaypoints.client.WaypointIcons;
import com.wwaypoints.client.WwTags;
import com.wwaypoints.client.WwUiScale;
import com.wwaypoints.client.WwConfig;
import com.wwaypoints.wWaypointsClient;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

public class WaypointListScreen extends Screen {
	private static final Logger LOGGER = LoggerFactory.getLogger("wWaypoints");
	private static final String DEFAULT_ICON_ID = "minecraft:grass_block";
	private static final String TAG_FILTER_ALL = "__all__";
	private static final int LIST_ROW_HEIGHT = 22;
	private static final int LIST_ROW_GAP = 4;
	private static final int LIST_SPACING = LIST_ROW_HEIGHT + LIST_ROW_GAP;
	private static final int LIST_INNER_PADDING = 8;
	private static final int LIST_SCROLL_PADDING = 36;
	private static final int CONTEXT_ROW_HEIGHT = 18;
	private static final int CONTEXT_PAD = 4;
	private static final int CONTEXT_HPAD = 8;
	private static final int GROUP_FOLD_BUTTON_W = 12;
	private static final Identifier LOCK_ICON_TEX = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/lock.png");
	private static Boolean lockIconPresent;

	private final List<ListEntry> listEntries = new ArrayList<>();
	private final Set<String> filteredIds = new HashSet<>();
	private final Set<String> multiSelectedIds = new HashSet<>();
	private final Set<String> foldedGroupIds = new HashSet<>();
	private static final java.util.Map<String, Set<String>> FOLDED_GROUPS_BY_CONTEXT = new java.util.HashMap<>();
	private Waypoint selected;
	private final String initialSelectedId;
	private final BlockPos initialCreatePos;
	private SelectedSnapshot selectedSnapshot;
	private boolean dirty;
	private long lastDirtyAtMs;

	private int listLeft;
	private int listTop;
	private int listWidth;
	private int listHeight;
	private int detailsLeft;
	private int detailsTop;
	private int detailsWidth;
	private int labelHintY;
	private int pickerHintPadding;

	// Scroll only the waypoint settings section in the right panel, so it never goes off-screen.
	private double detailsScroll;
	private int detailsScrollTop;
	private int detailsScrollBottom;
	private int detailsScrollContentHeight;
	private int detailsScrollLeft;
	private int detailsScrollWidth;
	private final java.util.List<net.minecraft.client.gui.components.AbstractWidget> detailsScrollWidgets = new java.util.ArrayList<>();
	private final java.util.Map<net.minecraft.client.gui.components.AbstractWidget, Integer> detailsScrollBaseY = new java.util.IdentityHashMap<>();
	private final java.util.Map<net.minecraft.client.gui.components.AbstractWidget, Boolean> detailsScrollDesiredVisible = new java.util.IdentityHashMap<>();
	private final java.util.Map<net.minecraft.client.gui.components.AbstractWidget, Boolean> detailsScrollDesiredActive = new java.util.IdentityHashMap<>();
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

	private EditBox searchBox;
	private EditBox nameField;
	private EditBox xField;
	private EditBox yField;
	private EditBox zField;
	private String createHintX;
	private String createHintY;
	private String createHintZ;
	private boolean createHintsActive;
	private static final int HINT_TEXT_RGB = 0xFF575757;
	private GlassyDropdown<DimensionOption> dimensionButton;
	private DimensionOption menuDimension;
	private AbstractWidget tagFilterButton;
	private String tagFilterId = TAG_FILTER_ALL;
	private List<String> tagFilterValues = List.of();
	private boolean tagFilterMenuOpen;
	private int tagFilterMenuX;
	private int tagFilterMenuY;
	private int tagFilterMenuScrollRow;

	private AbstractWidget createButton;
	private AbstractWidget deleteButton;
	private AbstractWidget clearUnlockedButton;
	private AbstractWidget iconButton;
	private int labelNoneX;
	private int labelTextX;
	private int labelIconX;
	private int labelInitialX;
	private int labelButtonsY;
	private int labelButtonsW;
	private int labelButtonsH;
	private int labelButtonsGap;
	private AbstractWidget clumpToggleButton;
	private AbstractWidget openClumpToggleButton;
	private GlassyDropdown<MultiAction> multiActionButton;
	private AbstractWidget groupCollapseToggleButton;
	private AbstractWidget ungroupButton;
	private GlassyDropdown<Waypoint.DisplayMode> displayModeButton;
	private AbstractWidget moreOptionsButton;
	private AbstractWidget showDistanceToggleButton;
	private AbstractWidget showDistanceHeaderButton;
	private AbstractWidget renderThroughBlocksButton;
	private PercentSlider blockFillOpacitySlider;
	private RangedFloatSlider outlineThicknessSlider;
	private RangedFloatSlider iconScaleSlider;

	private int currentColorRgb = 0xFFFFFF;
	private float currentHueDeg = 0.0f;
	private float currentSaturation = 0.0f;
	private float currentValue = 1.0f;
	private Waypoint.DisplayMode createDisplayMode = Waypoint.DisplayMode.BOTH;
	private Waypoint.LabelType createLabelType = Waypoint.LabelType.INITIAL;
	private String createIconId = DEFAULT_ICON_ID;
	private Boolean createShowDistanceOverride;
	private Boolean createRenderThroughWallsOverride;
	private int createOutlineOpacityPercentOverride = -1;
	private int createFillOpacityPercentOverride = -1;
	private float createOutlineThicknessOverride = Float.NaN;
	private float createIconScaleOverride = Float.NaN;
	private boolean hsvDragSv;
	private boolean hsvDragHue;
	private int hsvSquareX;
	private int hsvSquareY;
	private int hsvSquareSize;
	private int hsvHueX;
	private int hsvHueY;
	private int hsvHueWidth;
	private int settingsPanelX;
	private int settingsHeaderHeight;
	private int settingsPanelY;
	private int settingsPanelWidth;
	private int settingsPanelHeight;
	private int settingsBtnH;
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
	private long lastFillOpacitySaveAtMs;
	private boolean resumeCreateMode;
	private String resumeSelectedId;
	private boolean pendingListBlankClick;
	private int pendingListBlankX;
	private int pendingListBlankY;
	private boolean suppressFieldUpdates;
	private MultiAction multiAction = MultiAction.CLUMP;
	private List<MultiAction> lastMultiActions = List.of();
	private ListEntry draggingEntry;
	private boolean draggingActive;
	private int draggingStartX;
	private int draggingStartY;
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
	private boolean applyTagsMenuOpen;
	private int applyTagsMenuX;
	private int applyTagsMenuY;
	private int applyTagsMenuScrollRow;
	private List<Waypoint> applyTagsSelection = List.of();
	private List<String> applyTagsTagIds = List.of();
	private String applyTagsRenameTagId;
	private String applyTagsDeleteConfirmTagId;
	private EditBox applyTagsCreateBox;
	private EditBox applyTagsRenameBox;
	private final List<net.minecraft.client.gui.components.AbstractWidget> applyTagsWidgets = new ArrayList<>();
	private Waypoint.LabelType pressedLabelTypeButton;
	private boolean marqueeActive;
	private boolean marqueeDragging;
	private boolean refreshRequested;
	private boolean showMoreOptions;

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

	public WaypointListScreen() {
		this(null);
	}

	public WaypointListScreen(String initialSelectedId) {
		this(initialSelectedId, null);
	}

	public WaypointListScreen(String initialSelectedId, BlockPos initialCreatePos) {
		super(Component.literal("Waypoints"));
		this.initialSelectedId = initialSelectedId;
		this.initialCreatePos = initialCreatePos;
		WwConfig cfg = wWaypointsClient.getConfig();
		if (cfg != null) {
			this.createLabelType = cfg.defaultLabelType != null
				? cfg.defaultLabelType
				: (cfg.labelStyle == WwConfig.LabelStyle.TEXT ? Waypoint.LabelType.TEXT : Waypoint.LabelType.ICON);
		}
		LOGGER.info("WaypointListScreen constructor called");
	}

	private static String foldedContextKey() {
		String worldId = wWaypointsClient.getCurrentWorldId();
		if (worldId == null || worldId.isBlank()) {
			worldId = "unknown";
		}
		String dimensionId = wWaypointsClient.getActiveDimensionId();
		if (dimensionId == null || dimensionId.isBlank()) {
			dimensionId = "minecraft:overworld";
		}
		return worldId + "|" + dimensionId;
	}

	private void loadFoldedGroupsForCurrentContext() {
		foldedGroupIds.clear();
		Set<String> saved = FOLDED_GROUPS_BY_CONTEXT.get(foldedContextKey());
		if (saved != null) {
			foldedGroupIds.addAll(saved);
			return;
		}
		WwConfig cfg = wWaypointsClient.getConfig();
		if (cfg != null && cfg.groupsCollapsedByDefault) {
			for (Waypoint wp : wWaypointsClient.waypointManager.getWaypoints()) {
				if (wp != null && wp.getType() == Waypoint.Type.GROUP) {
					foldedGroupIds.add(wp.getId());
				}
			}
		}
	}

	private void persistFoldedGroupsForCurrentContext() {
		FOLDED_GROUPS_BY_CONTEXT.put(foldedContextKey(), new HashSet<>(foldedGroupIds));
	}

	void prepareResumeAfterChild(boolean createMode, String selectedId) {
		this.resumeCreateMode = createMode;
		this.resumeSelectedId = selectedId;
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
		GlassyDropdown.closeAnyMenu();

		Minecraft mc = Minecraft.getInstance();
		screenScale = WwUiScale.menuScaleFactor(mc, wWaypointsClient.getConfig());
		int actualW = mc.getWindow().getGuiScaledWidth();
		int actualH = mc.getWindow().getGuiScaledHeight();
		this.width = Math.max(1, Math.round(actualW / screenScale));
		this.height = Math.max(1, Math.round(actualH / screenScale));
		uiScale = 1.0f;
		listRowHeight = WwUiScale.s(LIST_ROW_HEIGHT, uiScale, 14);
		listRowGap = WwUiScale.s(LIST_ROW_GAP, uiScale, 2);
		listSpacing = listRowHeight + listRowGap;
		listInnerPadding = WwUiScale.s(LIST_INNER_PADDING, uiScale, 4);
		listScrollPadding = WwUiScale.s(LIST_SCROLL_PADDING, uiScale, 18);
		contextRowHeight = WwUiScale.s(CONTEXT_ROW_HEIGHT, uiScale, 12);
		contextPad = WwUiScale.s(CONTEXT_PAD, uiScale, 2);
		contextHpad = WwUiScale.s(CONTEXT_HPAD, uiScale, 4);

		int minDim = Math.min(this.width, this.height);
		int windowMargin = Math.max(8, Math.min(24, minDim / 18));
		windowWidth = Math.min(this.width - windowMargin * 2, 920);
		windowHeight = Math.min(this.height - windowMargin * 2, 560);
		windowLeft = (this.width - windowWidth) / 2;
		windowTop = (this.height - windowHeight) / 2;

		boolean compact = windowHeight < 420 || windowWidth < 720;
		int panelPadding = WwUiScale.s(compact ? 12 : 16, uiScale, 8);
		int headerHeight = WwUiScale.s(compact ? 16 : 18, uiScale, 12);
		int headerGap = WwUiScale.s(compact ? 6 : 8, uiScale, 4);
		int footerGap = WwUiScale.s(compact ? 6 : 8, uiScale, 4);

		listLeft = windowLeft + panelPadding;
		listWidth = Math.min(420, (int) Math.round(windowWidth * 0.40));
		detailsLeft = listLeft + listWidth + panelPadding;
		detailsWidth = windowLeft + windowWidth - panelPadding - detailsLeft;
		detailsTop = windowTop + panelPadding;

		int searchY = detailsTop + headerHeight + headerGap;
		int dimBtnW = WwUiScale.s(compact ? 112 : 124, uiScale, 92);
		int dimBtnH = WwUiScale.s(20, uiScale, 14);
		int dimGap = WwUiScale.s(6, uiScale, 3);
		int tagBtnW = WwUiScale.s(compact ? 108 : 124, uiScale, 88);
		int minSearchW = WwUiScale.s(compact ? 86 : 96, uiScale, 64);
		int minTagW = WwUiScale.s(compact ? 84 : 98, uiScale, 64);
		int minDimW = WwUiScale.s(compact ? 92 : 98, uiScale, 70);
		int dimW = dimBtnW;
		int tagW = tagBtnW;
		int searchW = listWidth - dimW - tagW - dimGap * 2;
		if (searchW < minSearchW) {
			int deficit = minSearchW - searchW;
			int reduceTag = Math.min((deficit + 1) / 2, Math.max(0, tagW - minTagW));
			tagW -= reduceTag;
			deficit -= reduceTag;
			int reduceDim = Math.min(deficit, Math.max(0, dimW - minDimW));
			dimW -= reduceDim;
			searchW = listWidth - dimW - tagW - dimGap * 2;
			searchW = Math.max(40, searchW);
		}

		searchBox = new EditBox(this.font, listLeft, searchY, searchW, dimBtnH, Component.literal("Search"));
		searchBox.setHint(Component.literal("Search..."));
		searchBox.setResponder(query -> {
			applySearchFilter();
			rebuildList();
		});
		addRenderableWidget(searchBox);

		tagFilterMenuOpen = false;
		tagFilterValues = new ArrayList<>();
		tagFilterValues.add(TAG_FILTER_ALL);
		tagFilterValues.addAll(WwTags.tagFilterIdsForWaypointMenu(wWaypointsClient.getConfig()));
		if (!tagFilterValues.contains(tagFilterId)) {
			tagFilterId = TAG_FILTER_ALL;
		}
		tagFilterButton = new GlassyButton(listLeft + searchW + dimGap, searchY, tagW, dimBtnH, Component.literal(tagFilterButtonLabel(tagW)), this::toggleTagFilterMenu, true);
		addRenderableWidget(tagFilterButton);

		menuDimension = DimensionOption.fromDimensionId(wWaypointsClient.getActiveDimensionId());
		dimensionButton = new GlassyDropdown<>(
			listLeft + searchW + dimGap + tagW + dimGap,
			searchY,
			dimW,
			dimBtnH,
			List.of(DimensionOption.values()),
			menuDimension,
			v -> v != null ? v.label : "",
			v -> v != null ? v.icon : null,
			value -> {
				menuDimension = value != null ? value : DimensionOption.OVERWORLD;
				wWaypointsClient.setWaypointMenuDimensionOverride(menuDimension.dimensionId);
				// Switching dimensions should feel like opening a fresh list: reset list state/selection/scroll.
				contextMenuOpen = false;
				draggingActive = false;
				draggingEntry = null;
				marqueeActive = false;
				marqueeDragging = false;
				loadFoldedGroupsForCurrentContext();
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

		loadFoldedGroupsForCurrentContext();

		sectionTitleY = Math.max(windowTop + WwUiScale.s(26, uiScale, 18), searchBox.getY() - WwUiScale.s(14, uiScale, 10));
		modeHintHeight = WwUiScale.s(compact ? 26 : 30, uiScale, 18);
		modeHintY = detailsTop + headerHeight + 2;

		int rowGap = WwUiScale.s(compact ? 4 : 6, uiScale, 3);
		listTop = searchBox.getY() + WwUiScale.s(28, uiScale, 20);
		int baseBtnH = WwUiScale.s(compact ? 18 : 20, uiScale, 14);
		int listControlsHeight = baseBtnH + rowGap;
		int availableListHeight = windowTop + windowHeight - panelPadding - footerGap - listControlsHeight - listTop;
		listHeight = Math.max(0, availableListHeight);

		int fieldHeight = WwUiScale.s(compact ? 18 : 20, uiScale, 14);
		int y = detailsTop + headerHeight + headerGap + modeHintHeight;

		int labelGap = WwUiScale.s(6, uiScale, 3);
		int labelBtnW = Math.max(60, (detailsWidth - labelGap * 2) / 3);
		int labelBtnH = fieldHeight;
		labelButtonsY = y;
		labelButtonsW = labelBtnW;
		labelButtonsH = labelBtnH;
		labelButtonsGap = labelGap;
		labelNoneX = -1;
		labelTextX = detailsLeft;
		labelIconX = detailsLeft + labelBtnW + labelGap;
		labelInitialX = detailsLeft + (labelBtnW + labelGap) * 2;
		y += labelBtnH + rowGap;

		labelHintY = y;
		y += 10 + rowGap;

		nameField = new EditBox(this.font, detailsLeft, y, detailsWidth, fieldHeight, Component.literal("Name"));
		nameField.setHint(Component.empty());
		nameField.setSuggestion("");
		nameField.setCentered(true);
		nameField.setResponder(v -> {
			if (suppressFieldUpdates) {
				return;
			}
			if (selected != null) {
				String nextName = v != null ? v.trim() : "";
				String priorName = selected.getName() != null ? selected.getName() : "";
				if (!nextName.equals(priorName)) {
					pushUndoStateForEditIfNeeded();
					selected.setName(nextName);
				}
				if (selected.getType() == Waypoint.Type.CLUMP) {
					wWaypointsClient.waypointManager.markClumpDisplayNamesDirty();
				}
				markDirty();
			}
			updateActionButtons();
		});
		addRenderableWidget(nameField);
		y += fieldHeight + rowGap;

		int coordGap = 6;
		int coordWidth = (detailsWidth - coordGap * 2) / 3;
		xField = new EditBox(this.font, detailsLeft, y, coordWidth, fieldHeight, Component.empty());
		yField = new EditBox(this.font, detailsLeft + coordWidth + coordGap, y, coordWidth, fieldHeight, Component.empty());
		zField = new EditBox(this.font, detailsLeft + (coordWidth + coordGap) * 2, y, coordWidth, fieldHeight, Component.empty());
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
		y += fieldHeight + rowGap;
		// Reserve space for the HSV picker hint text so it doesn't overlap the coord fields in compact layouts.
		pickerHintPadding = compact ? 12 : 10;
		y += pickerHintPadding;

		int pickerGap = 6;
		hsvHueWidth = 14;
		int preferredPicker = compact ? 110 : 140;
		int maxPicker = Math.max(80, detailsWidth - hsvHueWidth - pickerGap);
		hsvSquareSize = Math.min(preferredPicker, maxPicker);
		hsvSquareX = detailsLeft;
		hsvSquareY = y;
		hsvHueX = hsvSquareX + hsvSquareSize + pickerGap;
		hsvHueY = hsvSquareY;

		// Color square | Hue slider | Opacity slider | Settings panel.
		int opacityW = 14;
		int opacityGap = 4;
		int outlineOpacityX = hsvHueX + hsvHueWidth + pickerGap;
		int fillOpacityX = outlineOpacityX + opacityW + opacityGap;

		// Waypoint-specific settings scroll panel (to the right of the HSV picker + opacity slider).
		settingsPanelX = fillOpacityX + opacityW + pickerGap;
		settingsPanelWidth = Math.max(0, (detailsLeft + detailsWidth) - settingsPanelX);
		settingsPanelY = hsvSquareY;
		settingsPanelHeight = Math.max(0, hsvSquareSize);
		settingsHeaderHeight = 22;
		int settingsPad = 8;
		detailsScrollLeft = settingsPanelX + settingsPad;
		detailsScrollWidth = Math.max(0, settingsPanelWidth - settingsPad * 2);
		detailsScrollWidgets.clear();
		detailsScrollBaseY.clear();
		detailsScrollDesiredVisible.clear();
		detailsScrollDesiredActive.clear();
		detailsScroll = 0.0;
		detailsScrollTop = settingsPanelY + settingsHeaderHeight;
		detailsScrollBottom = settingsPanelY + settingsPanelHeight;

		int settingsX = detailsScrollLeft;
		int settingsW = Math.max(0, detailsScrollWidth);
		int btnH = baseBtnH;
		int settingsY = detailsScrollTop;
		int settingsSectionGap = Math.max(6, rowGap + 2);
		settingsBtnH = btnH;
		settingsRowGap = rowGap;

		displayModeButton = new GlassyDropdown<>(
			settingsX,
			settingsY,
			settingsW,
			btnH,
			List.of(Waypoint.DisplayMode.BOTH, Waypoint.DisplayMode.LABEL_ONLY, Waypoint.DisplayMode.BLOCK_ONLY),
			getCurrentEditDisplayMode(),
			v -> "Display Mode: " + switch (v) {
				case BOTH -> "Block + Label";
				case LABEL_ONLY -> "Label only";
				case BLOCK_ONLY -> "Block only";
				case HIDDEN -> "Hidden";
			},
			this::setEditDisplayMode
		);
		addRenderableWidget(displayModeButton);
		registerDetailsScrollWidget(displayModeButton, settingsY);
		settingsY += btnH + rowGap;

		iconButton = new GlassyButton(settingsX, settingsY, settingsW, btnH, iconLabel(), this::toggleIcon, true);
		addRenderableWidget(iconButton);
		registerDetailsScrollWidget(iconButton, settingsY);
		settingsY += btnH + rowGap;

		moreOptionsButton = new GlassyButton(settingsX, settingsY, settingsW, btnH, Component.literal(moreOptionsLabel()), () -> {
			showMoreOptions = !showMoreOptions;
			moreOptionsButton.setMessage(Component.literal(moreOptionsLabel()));
			updateActionButtons();
			layoutDetailsScrollWidgets();
		}, true);
		addRenderableWidget(moreOptionsButton);
		registerDetailsScrollWidget(moreOptionsButton, settingsY);
		settingsY += btnH + rowGap;
		settingsY += settingsSectionGap;

		showDistanceHeaderButton = new GlassyButton(settingsX, settingsY, settingsW, btnH, showDistanceLabel(), this::toggleShowDistance, true);
		addRenderableWidget(showDistanceHeaderButton);
		registerDetailsScrollWidget(showDistanceHeaderButton, settingsY);
		settingsY += btnH + rowGap;

		groupCollapseToggleButton = new GlassyButton(settingsX, settingsY, settingsW, btnH, groupCollapseToggleLabel(), this::toggleGroupCollapseEnabled, true);
		addRenderableWidget(groupCollapseToggleButton);
		registerDetailsScrollWidget(groupCollapseToggleButton, settingsY);
		settingsY += btnH + rowGap;

		ungroupButton = new GlassyButton(settingsX, settingsY, settingsW, btnH, Component.literal("Ungroup"), this::ungroupSelected, true);
		addRenderableWidget(ungroupButton);
		registerDetailsScrollWidget(ungroupButton, settingsY);
		settingsY += btnH + rowGap;

		showDistanceToggleButton = new GlassyButton(settingsX, settingsY, settingsW, btnH, showDistanceLabel(), this::toggleShowDistance, true);
		addRenderableWidget(showDistanceToggleButton);
		registerDetailsScrollWidget(showDistanceToggleButton, settingsY);
		settingsY += btnH + rowGap;
		settingsY += settingsSectionGap;

		renderThroughBlocksButton = new GlassyButton(settingsX, settingsY, settingsW, btnH, renderThroughBlocksLabel(), this::toggleRenderThroughBlocks, true);
		addRenderableWidget(renderThroughBlocksButton);
		registerDetailsScrollWidget(renderThroughBlocksButton, settingsY);
		settingsY += btnH + rowGap;

		blockFillOpacitySlider = new PercentSlider(settingsX, settingsY, settingsW, btnH,
			this::getSelectedFillOpacity,
			this::setSelectedFillOpacity,
			this::fillOpacityLabel,
			() -> wWaypointsClient.getConfig().fillOpacityPercent
		);
		addRenderableWidget(blockFillOpacitySlider);
		registerDetailsScrollWidget(blockFillOpacitySlider, settingsY);
		settingsY += btnH + rowGap;

		outlineThicknessSlider = new RangedFloatSlider(settingsX, settingsY, settingsW, btnH,
			this::getSelectedOutlineThickness,
			this::setSelectedOutlineThickness,
			0.5f,
			6.0f,
			0.1f,
			this::outlineThicknessLabel,
			wWaypointsClient.getConfig().outlineThickness
		);
		addRenderableWidget(outlineThicknessSlider);
		registerDetailsScrollWidget(outlineThicknessSlider, settingsY);
		settingsY += btnH + rowGap;

		iconScaleSlider = new RangedFloatSlider(settingsX, settingsY, settingsW, btnH,
			this::getSelectedIconScale,
			this::setSelectedIconScale,
			0.5f,
			4.0f,
			0.1f,
			this::labelScaleOverrideLabel,
			wWaypointsClient.getConfig().iconScale
		);
		addRenderableWidget(iconScaleSlider);
		registerDetailsScrollWidget(iconScaleSlider, settingsY);
		settingsY += btnH + rowGap;

		detailsScrollContentHeight = Math.max(0, settingsY - detailsScrollTop);
		snapshotDetailsDesiredVisibility();
		layoutDetailsScrollWidgets();

		y += hsvSquareSize + rowGap;

		btnH = baseBtnH;
		int btnGap = 6;
		int actionW = detailsWidth;
		deleteButton = new GlassyButton(detailsLeft, y, actionW, btnH, Component.literal("Delete"), this::deleteSelected, true);

		addRenderableWidget(deleteButton);
		y += btnH + rowGap;

		createButton = new GlassyButton(detailsLeft, y, actionW, btnH, Component.literal("Create"), this::primaryAction, true);
		addRenderableWidget(createButton);
		y += btnH + rowGap;

		boolean splitClumpRow = detailsWidth >= 320;
		clumpToggleButton = new GlassyButton(detailsLeft, y, splitClumpRow ? 160 : Math.min(220, detailsWidth), btnH, clumpToggleLabel(), this::toggleClump, true);
		addRenderableWidget(clumpToggleButton);

		openClumpToggleButton = new GlassyButton(
			detailsLeft + (splitClumpRow ? (160 + btnGap) : 0),
			splitClumpRow ? y : (y + btnH + rowGap),
			splitClumpRow ? 140 : Math.min(220, detailsWidth),
			btnH,
			openClumpLabel(),
			this::toggleOpenClump,
			true
		);
		addRenderableWidget(openClumpToggleButton);
		y += splitClumpRow ? (btnH + rowGap) : (btnH * 2 + rowGap * 2);

		GlassyButton closeButton = new GlassyButton(windowLeft + windowWidth - panelPadding - 80, windowTop + windowHeight - 30, 80, 20, Component.literal("Close"), () -> {
			if (this.minecraft != null) {
				this.minecraft.setScreen(null);
			}
		}, true);
		addRenderableWidget(closeButton);

		int listControlsY = listTop + listHeight + 8;

		clearUnlockedButton = new GlassyButton(listLeft, listControlsY, listWidth, btnH, Component.literal("Clear Unlocked"), () -> {
			if (this.minecraft == null) {
				return;
			}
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
			}, Component.literal("Clear unlocked waypoints?"), Component.literal("You can undo with Ctrl+Z."));
				this.minecraft.setScreen(confirm);
		}, true);
		addRenderableWidget(clearUnlockedButton);

		applySearchFilter();
		rebuildList();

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
			updateLabelTypeButtons();

			// Preserve the "create mode defaults" UX across screen re-inits (resize / GUI scale changes):
			// if the coord fields are blank, restore the current-player coordinate hints instead of falling back to X/Y/Z.
			if (this.minecraft != null && this.minecraft.player != null
				&& (prevX == null || prevX.isBlank())
				&& (prevY == null || prevY.isBlank())
				&& (prevZ == null || prevZ.isBlank())
			) {
				applyCreateCoordHints(this.minecraft.player.blockPosition().below());
			}
		} else if (selected == null && !prevInitialized) {
			if (initialCreatePos != null) {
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
		if (refreshRequested) {
			refreshRequested = false;
			applySearchFilter();
			rebuildList();
			updateActionButtons();
		}
		maybeAutoSave();
		refreshCreateCoordHintsFromPlayer();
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
		applyCreateCoordHints(this.minecraft.player.blockPosition().below());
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
		String query = searchBox != null ? searchBox.getValue() : "";
		List<Waypoint> results = query == null || query.isBlank()
			? wWaypointsClient.waypointManager.getWaypoints()
			: wWaypointsClient.waypointManager.searchByName(query);

		filteredIds.clear();
		for (Waypoint wp : results) {
			if (wp.getType() == Waypoint.Type.NORMAL || wp.getType() == Waypoint.Type.CLUMP || wp.getType() == Waypoint.Type.GROUP) {
				if (WwTags.BUILTIN_HIDDEN.equals(tagFilterId)) {
					if (!isHiddenByTag(wp)) {
						continue;
					}
				} else if (tagFilterId != null && !TAG_FILTER_ALL.equals(tagFilterId) && !WwTags.matches(wp, tagFilterId)) {
					continue;
				}
				filteredIds.add(wp.getId());
			}
		}
	}

	private List<ListEntry> buildListEntries() {
		List<ListEntry> entries = new ArrayList<>();
		boolean filterActive = searchBox != null && !searchBox.getValue().isBlank();
		List<Waypoint> all = wWaypointsClient.waypointManager.getWaypoints();
		for (Waypoint waypoint : all) {
			if (waypoint.getType() == Waypoint.Type.GROUP) {
				boolean folded = !filterActive && foldedGroupIds.contains(waypoint.getId());
				List<Waypoint> members = wWaypointsClient.waypointManager.getGroupMembers(waypoint.getId());
				boolean memberVisible = false;
				for (Waypoint member : members) {
					if (filteredIds.contains(member.getId())) {
						memberVisible = true;
						break;
					}
				}
				if (!filteredIds.contains(waypoint.getId()) && !memberVisible) {
					continue;
				}
				entries.add(new ListEntry(waypoint, waypoint.getId(), 0, true));
				if (folded) {
					continue;
				}
				for (Waypoint member : members) {
					if (filterActive && !filteredIds.contains(member.getId())) {
						continue;
					}
					entries.add(new ListEntry(member, waypoint.getId(), 1, false));
				}
				continue;
			}

			if (!filteredIds.contains(waypoint.getId())) {
				continue;
			}
			if (wWaypointsClient.waypointManager.getGroupIdForWaypoint(waypoint.getId()) != null) {
				continue;
			}
			if (waypoint.getType() == Waypoint.Type.TRAP) {
				continue;
			}
			entries.add(new ListEntry(waypoint, null, 0, false));
		}

		return entries;
	}

	private boolean onListEntryClick(ListEntry entry, double mouseX) {
		if (entry != null && entry.groupHeader && mouseX >= listLeft + listInnerPadding && mouseX <= listLeft + listInnerPadding + GROUP_FOLD_BUTTON_W) {
			String groupId = entry.waypoint != null ? entry.waypoint.getId() : null;
			if (groupId != null) {
				if (foldedGroupIds.contains(groupId)) {
					foldedGroupIds.remove(groupId);
				} else {
					foldedGroupIds.add(groupId);
				}
				persistFoldedGroupsForCurrentContext();
				rebuildList();
				return true;
			}
		}
		Waypoint waypoint = entry.waypoint;
		boolean shift = isShiftDown();
		if (shift) {
			toggleMultiSelect(waypoint);
			return false;
		}
		clearMultiSelection();
		selectWaypoint(waypoint);
		return true;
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
			if (entry == null || entry.groupHeader) {
				continue;
			}
			if (entry.waypoint == null || entry.waypoint.getType() == Waypoint.Type.GROUP) {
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
		return (int) Math.round(listTop - listScroll + index * listSpacing);
	}

	private void toggleMultiSelect(Waypoint waypoint) {
		if (waypoint == null) {
			return;
		}
		String id = waypoint.getId();
		if (multiSelectedIds.contains(id)) {
			multiSelectedIds.remove(id);
		} else {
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

	private boolean isShiftDown() {
		if (this.minecraft == null) {
			return false;
		}
		Window window = this.minecraft.getWindow();
		return InputConstants.isKeyDown(window, GLFW.GLFW_KEY_LEFT_SHIFT)
			|| InputConstants.isKeyDown(window, GLFW.GLFW_KEY_RIGHT_SHIFT);
	}

	private GlassyDropdown<MultiAction> buildMultiActionButton(List<MultiAction> actions) {
		List<MultiAction> values = actions.isEmpty() ? List.of(MultiAction.CLUMP) : actions;
		int rightWidth = actionDeleteWidth + actionGap + actionApplyWidth;
		int width = Math.max(0, listWidth - rightWidth - actionGap);
		GlassyDropdown<MultiAction> button = new GlassyDropdown<>(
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
		if (action == MultiAction.CLUMP) {
			result = wWaypointsClient.waypointManager.clumpSelected(selection);
		} else if (action == MultiAction.CONNECT && selection.size() == 2) {
			result = wWaypointsClient.waypointManager.connectWaypoints(selection.get(0), selection.get(1));
		} else if (action == MultiAction.GROUP) {
			result = wWaypointsClient.waypointManager.createGroup("", selection);
		}

		if (result == null) {
			return;
		}
		WwConfig cfg = wWaypointsClient.getConfig();
		if (result.getType() == Waypoint.Type.CLUMP) {
			result.setColor(wWaypointsClient.pickNewWaypointColor(Waypoint.Type.CLUMP));
			ClumpIconChoice choice = mostCommonBlockIconForClump(result.getId(), result.getIconId());
			if (choice != null) {
				result.setIconId(choice.iconId);
			}
			if (cfg != null && cfg.clumpDefaults != null) {
				WwConfig.TypeDefaults d = cfg.clumpDefaults;
				result.setDisplayMode(d.displayMode != null ? d.displayMode : Waypoint.DisplayMode.BLOCK_ONLY);
				Waypoint.LabelType lt = (d.labelType != null && d.labelType != Waypoint.LabelType.NONE) ? d.labelType : Waypoint.LabelType.INITIAL;
				result.setLabelType(lt);
				result.setShowDistanceOverride(d.showDistance);
				result.setRenderThroughWallsOverride(d.blockThroughWalls);
				if (d.outlineOpacityPercent >= 0) result.setOutlineOpacityPercentOverride(d.outlineOpacityPercent);
				if (d.fillOpacityPercent >= 0) result.setFillOpacityPercentOverride(d.fillOpacityPercent);
				if (d.outlineThickness != null && Float.isFinite(d.outlineThickness)) {
					result.setOutlineThicknessOverride(d.outlineThickness);
				}
				if (d.iconScale != null && Float.isFinite(d.iconScale)) {
					result.setIconScaleOverride(d.iconScale);
				}
				if (d.colorRule == WwConfig.DefaultColorRule.FIXED) {
					result.setColor(d.fixedColorRgb);
				}
				wWaypointsClient.waypointManager.setClumpOpen(result.getId(), cfg.clumpEditDefault);
			}
			wWaypointsClient.waypointManager.syncClumpMembersAppearance(result.getId(), result.getColor(), result.getIconId());
		}
		if (result.getType() == Waypoint.Type.GROUP && cfg != null && cfg.groupDefaults != null) {
			WwConfig.TypeDefaults d = cfg.groupDefaults;
			result.setDisplayMode(d.displayMode != null ? d.displayMode : Waypoint.DisplayMode.LABEL_ONLY);
			Waypoint.LabelType lt = (d.labelType != null && d.labelType != Waypoint.LabelType.NONE) ? d.labelType : Waypoint.LabelType.TEXT;
			result.setLabelType(lt);
			result.setShowDistanceOverride(d.showDistance);
			result.setRenderThroughWallsOverride(d.blockThroughWalls);
			if (d.outlineOpacityPercent >= 0) result.setOutlineOpacityPercentOverride(d.outlineOpacityPercent); else result.clearOutlineOpacityPercentOverride();
			if (d.fillOpacityPercent >= 0) result.setFillOpacityPercentOverride(d.fillOpacityPercent); else result.clearFillOpacityPercentOverride();
			if (d.outlineThickness != null && Float.isFinite(d.outlineThickness)) {
				result.setOutlineThicknessOverride(d.outlineThickness);
			} else {
				result.clearOutlineThicknessOverride();
			}
			if (d.iconScale != null && Float.isFinite(d.iconScale)) {
				result.setIconScaleOverride(d.iconScale);
			} else {
				result.clearIconScaleOverride();
			}
			if (d.colorRule == WwConfig.DefaultColorRule.FIXED) {
				result.setColor(d.fixedColorRgb);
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

	private void deleteSelection(List<Waypoint> selection) {
		if (selection.isEmpty()) {
			return;
		}
		boolean hasLocked = selection.stream().anyMatch(Waypoint::isLocked);
		if (hasLocked && this.minecraft != null) {
			this.minecraft.setScreen(new ConfirmScreen(confirmed -> {
				if (confirmed) {
					deleteSelectionInternal(selection);
				}
				if (this.minecraft != null) {
					this.minecraft.setScreen(this);
				}
			}, Component.literal("Delete locked waypoints?"), Component.literal("Your selection includes locked waypoints, are you sure that you want to delete them? You can undo with Ctrl+Z.")));
			return;
		}
		deleteSelectionInternal(selection);
	}

	private void confirmDeleteSelection(List<Waypoint> selection) {
		if (selection == null || selection.isEmpty() || this.minecraft == null) {
			return;
		}
		boolean hasLocked = selection.stream().anyMatch(Waypoint::isLocked);
		String title = selection.size() == 1 ? "Delete waypoint?" : ("Delete " + selection.size() + " selected?");
		String msg = hasLocked
			? "Your selection includes locked waypoints. You can undo with Ctrl+Z."
			: "You can undo with Ctrl+Z.";
		this.minecraft.setScreen(new ConfirmScreen(confirmed -> {
			if (confirmed) {
				deleteSelectionInternal(selection);
			}
			if (this.minecraft != null) {
				this.minecraft.setScreen(this);
			}
		}, Component.literal(title), Component.literal(msg)));
	}

	private void selectAllInScope() {
		if (listEntries.isEmpty()) {
			return;
		}
		multiSelectedIds.clear();
		for (ListEntry entry : listEntries) {
			if (entry == null || entry.groupHeader || entry.waypoint == null) {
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
		java.util.ArrayDeque<String> groupQueue = new java.util.ArrayDeque<>();
		for (Waypoint wp : selection) {
			if (wp == null || wp.getId() == null) continue;
			if (ids.add(wp.getId()) && wp.getType() == Waypoint.Type.GROUP) {
				groupQueue.add(wp.getId());
			}
		}

		while (!groupQueue.isEmpty()) {
			String groupId = groupQueue.removeFirst();
			GroupData group = wWaypointsClient.waypointManager.getGroupsByIdInternal().get(groupId);
			if (group == null) continue;
			for (String memberId : group.getMemberIds()) {
				if (memberId == null || memberId.isBlank()) continue;
				if (!ids.add(memberId)) continue;
				Waypoint member = wWaypointsClient.waypointManager.getById(memberId);
				if (member != null && member.getType() == Waypoint.Type.GROUP) {
					groupQueue.add(memberId);
				}
			}
		}
		return ids;
	}

	private boolean copySelectionToClipboard() {
		if (this.minecraft == null) {
			return false;
		}
		List<Waypoint> selection = currentSelection();
		if (selection.isEmpty()) {
			return false;
		}
		java.util.Set<String> idsToCopy = expandSelectionIdsForClipboard(selection);
		if (idsToCopy.isEmpty()) {
			return false;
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
			wWaypointsClient.waypointManager.getGroupsByIdInternal()
		);
		if (json == null || json.isBlank()) {
			return false;
		}
		try {
			this.minecraft.keyboardHandler.setClipboard(json);
			showStatusToast("Copied " + ordered.size() + " waypoint" + (ordered.size() == 1 ? "" : "s") + ".");
			return true;
		} catch (Exception e) {
			showStatusToast("Clipboard copy failed.");
			return true;
		}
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
		WaypointClipboard.Parsed parsed = WaypointClipboard.parse(text);
		if (parsed == null || parsed.waypoints() == null || parsed.waypoints().isEmpty()) {
			return false;
		}

		int count = parsed.waypoints().size();
		String title = count == 1 ? "Import waypoint?" : ("Import " + count + " waypoints?");
		String msg = "This will add waypoints to your current list.";
		this.minecraft.setScreen(new ConfirmScreen(confirmed -> {
			if (confirmed) {
				int imported = importWaypointsFromClipboardParsed(parsed);
				if (imported > 0) {
					showStatusToast("Imported " + imported + " waypoint" + (imported == 1 ? "" : "s") + ".");
				} else {
					showStatusToast("Import failed.");
				}
			}
			if (this.minecraft != null) {
				this.minecraft.setScreen(this);
			}
		}, Component.literal(title), Component.literal(msg)));
		return true;
	}

	private int importWaypointsFromClipboardParsed(WaypointClipboard.Parsed parsed) {
		if (parsed == null || parsed.waypoints() == null || parsed.waypoints().isEmpty()) {
			return 0;
		}
		pushUndoState();

		var mgr = wWaypointsClient.waypointManager;
		java.util.List<Waypoint> newWaypoints = new java.util.ArrayList<>(mgr.getInternal());
		java.util.Map<String, com.wwaypoints.client.TrapData> newTraps = new java.util.HashMap<>(mgr.getTrapsByIdInternal());
		java.util.Map<String, com.wwaypoints.client.ClumpData> newClumps = new java.util.HashMap<>(mgr.getClumpsByIdInternal());
		java.util.Map<String, GroupData> newGroups = new java.util.HashMap<>(mgr.getGroupsByIdInternal());

		java.util.Map<String, String> idMap = new java.util.HashMap<>();
		for (Waypoint src : parsed.waypoints()) {
			if (src == null || src.getId() == null) continue;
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
					dstGroup.setCollapseEnabled(srcGroup.isCollapseEnabled());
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
		}

		mgr.replaceAll(newWaypoints, newTraps, newClumps, newGroups);
		wWaypointsClient.saveWaypoints();
		applySearchFilter();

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
		dst.setCustomTagIds(src.getCustomTagIds());

		if (src.hasOutlineOpacityPercentOverride()) dst.setOutlineOpacityPercentOverride(src.getOutlineOpacityPercentOverride());
		if (src.hasFillOpacityPercentOverride()) dst.setFillOpacityPercentOverride(src.getFillOpacityPercentOverride());
		if (src.hasOutlineThicknessOverride()) dst.setOutlineThicknessOverride(src.getOutlineThicknessOverride());
		if (src.hasIconScaleOverride()) dst.setIconScaleOverride(src.getIconScaleOverride());
		if (src.hasShowDistanceOverride()) dst.setShowDistanceOverride(src.getShowDistanceOverride());
		if (src.hasRenderThroughWallsOverride()) dst.setRenderThroughWallsOverride(src.getRenderThroughWallsOverride());

		dst.setAutoSupplyDrop(src.isAutoSupplyDrop());
		dst.setAutoPickWaypoint(src.isAutoPickWaypoint());
		dst.setDeathWaypoint(src.isDeathWaypoint());
		return dst;
	}

	private void clearTextInputFocus() {
		if (nameField != null) nameField.setFocused(false);
		if (xField != null) xField.setFocused(false);
		if (yField != null) yField.setFocused(false);
		if (zField != null) zField.setFocused(false);
		if (searchBox != null) searchBox.setFocused(false);
		if (applyTagsCreateBox != null) applyTagsCreateBox.setFocused(false);
		if (applyTagsRenameBox != null) applyTagsRenameBox.setFocused(false);
		setFocused(null);
	}

	private boolean isApplyTagsTextInputFocused() {
		return (applyTagsCreateBox != null && applyTagsCreateBox.visible && applyTagsCreateBox.isFocused())
			|| (applyTagsRenameBox != null && applyTagsRenameBox.visible && applyTagsRenameBox.isFocused());
	}

	private void pushUndoState() {
		undoStack.push(captureUndoState());
		while (undoStack.size() > UNDO_LIMIT) {
			undoStack.removeLast();
		}
		redoStack.clear();
	}

	private void pushUndoStateForEditIfNeeded() {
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

		java.util.Map<String, com.wwaypoints.client.TrapData> traps = new java.util.HashMap<>();
		for (java.util.Map.Entry<String, com.wwaypoints.client.TrapData> e : mgr.getTrapsByIdInternal().entrySet()) {
			if (e.getKey() == null || e.getValue() == null) continue;
			traps.put(e.getKey(), copyTrapData(e.getValue()));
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

		String selectedId = selected != null ? selected.getId() : null;
		java.util.Set<String> multi = new java.util.HashSet<>(multiSelectedIds);
		String search = searchBox != null ? searchBox.getValue() : "";
		String filterId = tagFilterId != null ? tagFilterId : TAG_FILTER_ALL;
		return new UndoState(waypoints, traps, clumps, groups, selectedId, multi, listScroll, detailsScroll, filterId, search);
	}

	private void restoreUndoState(UndoState state) {
		if (state == null) {
			return;
		}
		closeContextMenu();
		tagFilterMenuOpen = false;
		GlassyDropdown.closeAnyMenu();

		wWaypointsClient.waypointManager.replaceAll(state.waypoints, state.trapsById, state.clumpsById, state.groupsById);
		wWaypointsClient.saveWaypoints();

		listScroll = state.listScroll;
		detailsScroll = state.detailsScroll;
		tagFilterId = state.tagFilterId != null ? state.tagFilterId : TAG_FILTER_ALL;
		if (searchBox != null) {
			searchBox.setValue(state.searchText != null ? state.searchText : "");
		}

		rebuildTagFilterValuesFromConfig();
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
		dst.setCustomTagIds(src.getCustomTagIds());

		if (src.hasOutlineOpacityPercentOverride()) dst.setOutlineOpacityPercentOverride(src.getOutlineOpacityPercentOverride());
		if (src.hasFillOpacityPercentOverride()) dst.setFillOpacityPercentOverride(src.getFillOpacityPercentOverride());
		if (src.hasOutlineThicknessOverride()) dst.setOutlineThicknessOverride(src.getOutlineThicknessOverride());
		if (src.hasIconScaleOverride()) dst.setIconScaleOverride(src.getIconScaleOverride());
		if (src.hasShowDistanceOverride()) dst.setShowDistanceOverride(src.getShowDistanceOverride());
		if (src.hasRenderThroughWallsOverride()) dst.setRenderThroughWallsOverride(src.getRenderThroughWallsOverride());

		dst.setAutoSupplyDrop(src.isAutoSupplyDrop());
		dst.setAutoPickWaypoint(src.isAutoPickWaypoint());
		dst.setDeathWaypoint(src.isDeathWaypoint());
		return dst;
	}

	private static com.wwaypoints.client.TrapData copyTrapData(com.wwaypoints.client.TrapData src) {
		com.wwaypoints.client.TrapData dst = new com.wwaypoints.client.TrapData(src.getTrapId());
		for (java.util.Map.Entry<com.wwaypoints.client.TrapPart, java.util.Set<BlockPos>> e : src.getPositionsByPartView().entrySet()) {
			com.wwaypoints.client.TrapPart part = e.getKey();
			if (part == null) continue;
			for (BlockPos pos : e.getValue()) {
				if (pos == null) continue;
				dst.assign(pos, part);
			}
		}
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
		dst.setCollapseEnabled(src.isCollapseEnabled());
		for (String id : src.getMemberIds()) {
			dst.addMember(id);
		}
		return dst;
	}

	private static final class UndoState {
		final List<Waypoint> waypoints;
		final java.util.Map<String, com.wwaypoints.client.TrapData> trapsById;
		final java.util.Map<String, com.wwaypoints.client.ClumpData> clumpsById;
		final java.util.Map<String, GroupData> groupsById;
		final String selectedId;
		final java.util.Set<String> multiSelectedIds;
		final double listScroll;
		final double detailsScroll;
		final String tagFilterId;
		final String searchText;

		UndoState(
			List<Waypoint> waypoints,
			java.util.Map<String, com.wwaypoints.client.TrapData> trapsById,
			java.util.Map<String, com.wwaypoints.client.ClumpData> clumpsById,
			java.util.Map<String, GroupData> groupsById,
			String selectedId,
			java.util.Set<String> multiSelectedIds,
			double listScroll,
			double detailsScroll,
			String tagFilterId,
			String searchText
		) {
			this.waypoints = waypoints != null ? waypoints : List.of();
			this.trapsById = trapsById != null ? trapsById : java.util.Map.of();
			this.clumpsById = clumpsById != null ? clumpsById : java.util.Map.of();
			this.groupsById = groupsById != null ? groupsById : java.util.Map.of();
			this.selectedId = selectedId;
			this.multiSelectedIds = multiSelectedIds != null ? multiSelectedIds : java.util.Set.of();
			this.listScroll = listScroll;
			this.detailsScroll = detailsScroll;
			this.tagFilterId = tagFilterId;
			this.searchText = searchText;
		}
	}

	private void deleteSelectionInternal(List<Waypoint> selection) {
		if (selection == null || selection.isEmpty()) {
			return;
		}
		pushUndoState();
		boolean removedSelected = selected != null && selection.stream().anyMatch(w -> w.getId().equals(selected.getId()));
		for (Waypoint waypoint : selection) {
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
		pushUndoState();
		boolean lock = selection.stream().anyMatch(w -> w != null && !w.isLocked());
		for (Waypoint waypoint : selection) {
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

	private void createEmptyGroupFromContext() {
		BlockPos pos = BlockPos.ZERO;
		if (this.minecraft != null && this.minecraft.player != null) {
			pos = this.minecraft.player.blockPosition().below();
		}
		pushUndoState();
		Waypoint group = wWaypointsClient.waypointManager.createEmptyGroup("New Group", pos, currentColorRgb);
		group.setColorHsv(currentHueDeg, currentSaturation, currentValue);
		wWaypointsClient.saveWaypoints();
		applySearchFilter();
		rebuildList();
		selectWaypoint(group);
	}

	private void createQuickWaypointFromContext() {
		if (this.minecraft == null || this.minecraft.player == null) {
			return;
		}
		BlockPos pos = this.minecraft.player.blockPosition().below();
		Waypoint existing = wWaypointsClient.waypointManager.getWaypointAt(pos);
		if (existing != null) {
			selectWaypoint(existing);
			return;
		}
		pushUndoState();
		String name = nameField != null ? nameField.getValue().trim() : "";
		String iconId = createIconId;
		if (createLabelType == Waypoint.LabelType.ICON && isDefaultIconId(iconId)) {
			iconId = iconIdForWorldBlock(pos);
		}
		Waypoint created = wWaypointsClient.waypointManager.createWaypoint(pos, name, currentColorRgb, iconId, false, Waypoint.Type.NORMAL);
		created.setColorHsv(currentHueDeg, currentSaturation, currentValue);
		created.setDisplayMode(createDisplayMode != null ? createDisplayMode : Waypoint.DisplayMode.BOTH);
		created.setLabelType(createLabelType);
		if (createLabelType == Waypoint.LabelType.ICON) {
			created.setIconLabelMode(Waypoint.IconLabelMode.BLOCK);
		}
		if (createOutlineOpacityPercentOverride >= 0) {
			created.setOutlineOpacityPercentOverride(createOutlineOpacityPercentOverride);
		}
		if (createFillOpacityPercentOverride >= 0) {
			created.setFillOpacityPercentOverride(createFillOpacityPercentOverride);
		}
		if (!Float.isNaN(createOutlineThicknessOverride)) {
			created.setOutlineThicknessOverride(createOutlineThicknessOverride);
		}
		if (!Float.isNaN(createIconScaleOverride)) {
			created.setIconScaleOverride(createIconScaleOverride);
		}
		if (createShowDistanceOverride != null) {
			created.setShowDistanceOverride(createShowDistanceOverride);
		}
		if (createRenderThroughWallsOverride != null) {
			created.setRenderThroughWallsOverride(createRenderThroughWallsOverride);
		}
		Waypoint toSelect = created;
		wWaypointsClient.saveWaypoints();
		applySearchFilter();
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
		if (selection.size() >= 2 && allNormal) {
			actions.add(MultiAction.CLUMP);
		}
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
		if (allNormalOrClump) {
			actions.add(MultiAction.GROUP);
		}
		return actions;
	}

	private ListEntry entryAt(double mouseX, double mouseY) {
		if (!isMouseOverList(mouseX, mouseY)) {
			return null;
		}
		double y = listTop - listScroll;
		for (ListEntry entry : listEntries) {
			if (y + listRowHeight >= listTop && y <= listTop + listHeight) {
				if (mouseY >= y && mouseY <= y + listRowHeight) {
					return entry;
				}
			}
			if (y > listTop + listHeight) {
				break;
			}
			y += listSpacing;
		}
		return null;
	}

	private DropTarget resolveDropTarget(double mouseX, double mouseY) {
		if (listEntries.isEmpty() || !isMouseOverList(mouseX, mouseY)) {
			return null;
		}
		ListEntry entry = entryAt(mouseX, mouseY);
		if (entry != null) {
			int targetIndex = listEntries.indexOf(entry);
			int rowY = rowTopForIndex(targetIndex);
			boolean dropAfter = mouseY > rowY + (listRowHeight / 2.0);
			return new DropTarget(entry, dropAfter);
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

	private boolean isMouseOverList(double mouseX, double mouseY) {
		return mouseX >= listLeft && mouseX <= listLeft + listWidth
			&& mouseY >= listTop && mouseY <= listTop + listHeight;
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

	private void handleDrop(ListEntry dragged, ListEntry target, boolean dropAfter) {
		if (dragged == null || target == null) {
			return;
		}
		if (dragged.waypoint.getId().equals(target.waypoint.getId())) {
			return;
		}

		Waypoint draggedWaypoint = dragged.waypoint;
		Waypoint targetWaypoint = target.waypoint;
		String draggedGroupId = wWaypointsClient.waypointManager.getGroupIdForWaypoint(draggedWaypoint.getId());
		String targetGroupId = target.groupId;
		boolean changed = false;

		if (draggedWaypoint.getType() == Waypoint.Type.GROUP) {
			String targetTopId = target.groupHeader
				? targetWaypoint.getId()
				: (targetGroupId != null ? targetGroupId : targetWaypoint.getId());
			if (!draggedWaypoint.getId().equals(targetTopId)) {
				changed = dropAfter
					? wWaypointsClient.waypointManager.moveWaypointAfter(draggedWaypoint.getId(), targetTopId)
					: wWaypointsClient.waypointManager.moveWaypointBefore(draggedWaypoint.getId(), targetTopId);
			}
		} else if (targetGroupId != null) {
			Waypoint targetGroup = wWaypointsClient.waypointManager.getById(targetGroupId);
			if (targetGroup != null && targetGroup.getType() == Waypoint.Type.GROUP) {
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
		} else {
			if (draggedGroupId != null) {
				wWaypointsClient.waypointManager.removeWaypointFromGroup(draggedWaypoint.getId());
				changed = true;
			}
			changed |= dropAfter
				? wWaypointsClient.waypointManager.moveWaypointAfter(draggedWaypoint.getId(), targetWaypoint.getId())
				: wWaypointsClient.waypointManager.moveWaypointBefore(draggedWaypoint.getId(), targetWaypoint.getId());
		}

		if (changed) {
			wWaypointsClient.saveWaypoints();
			applySearchFilter();
			rebuildList();
			updateActionButtons();
		}
	}

	private void rebuildList() {
		listEntries.clear();
		listEntries.addAll(buildListEntries());
		int content = listEntries.isEmpty() ? 0 : (listEntries.size() * listSpacing - listRowGap);
		listScroll = clampListScroll(listScroll, content);
	}

	private void enterCreateMode(boolean fillFromPlayer) {
		clearMultiSelection();
		selected = null;
		selectedSnapshot = null;
		dirty = false;
		editUndoCaptured = false;
		nameField.setValue("");
		createDisplayMode = Waypoint.DisplayMode.BOTH;
		showMoreOptions = false;

		WwConfig cfg = wWaypointsClient.getConfig();
		createRenderThroughWallsOverride = cfg != null ? cfg.renderThroughWalls : Boolean.FALSE;
		int rgb = wWaypointsClient.pickNewWaypointColor(Waypoint.Type.NORMAL);
		float[] hsv = ColorUtil.rgbToHsv(rgb);
		setCurrentHsv(hsv[0], hsv[1], hsv[2], false);
		updateLabelTypeButtons();
		clearCreateCoordHints();
		suppressFieldUpdates = true;
		xField.setValue("");
		yField.setValue("");
		zField.setValue("");
		suppressFieldUpdates = false;

		if (fillFromPlayer && this.minecraft != null && this.minecraft.player != null) {
			BlockPos pos = this.minecraft.player.blockPosition().below();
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
		selected = waypoint;
		selectedSnapshot = SelectedSnapshot.from(waypoint);
		dirty = false;
		editUndoCaptured = false;
		showMoreOptions = false;

		clearCreateCoordHints();

		suppressFieldUpdates = true;
		nameField.setValue(waypoint.getName() == null ? "" : waypoint.getName());

		if (waypoint.getType() == Waypoint.Type.GROUP) {
			xField.setValue("");
			yField.setValue("");
			zField.setValue("");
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
		updateLabelTypeButtons();

		updateActionButtons();
		rebuildList();
	}

	private String formatWaypointLabel(Waypoint waypoint) {
		if (waypoint.getType() == Waypoint.Type.GROUP) {
			String name = waypoint.getName() != null ? waypoint.getName().trim() : "";
			return name.isEmpty() ? "Group" : name;
		}
		if (waypoint.getType() == Waypoint.Type.CLUMP) {
			return wWaypointsClient.waypointManager.getClumpDisplayName(waypoint);
		}

		String coords = waypoint.getX() + ", " + waypoint.getY() + ", " + waypoint.getZ();
		String name = waypoint.getName() != null ? waypoint.getName().trim() : "";
		if (name.isEmpty()) {
			return coords;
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
		if (selected != null) {
			return selected.getLabelType();
		}
		return createLabelType != null ? createLabelType : Waypoint.LabelType.INITIAL;
	}

	private Waypoint.DisplayMode getCurrentEditDisplayMode() {
		if (selected != null) {
			Waypoint.DisplayMode dm = selected.getDisplayMode();
			return dm == Waypoint.DisplayMode.HIDDEN ? Waypoint.DisplayMode.BOTH : dm;
		}
		Waypoint.DisplayMode dm = createDisplayMode != null ? createDisplayMode : Waypoint.DisplayMode.BOTH;
		return dm == Waypoint.DisplayMode.HIDDEN ? Waypoint.DisplayMode.BOTH : dm;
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
		if (selected != null) {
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
					selected.setIconId(iconIdForWorldBlock(selected.getPosition()));
				}
			}
			markDirty();
		} else {
			createLabelType = next;
			if (next == Waypoint.LabelType.ICON && isDefaultIconId(createIconId)) {
				BlockPos pos = readPosFromFields();
				if (pos == null && this.minecraft != null && this.minecraft.player != null) {
					pos = this.minecraft.player.blockPosition().below();
				}
				createIconId = iconIdForWorldBlock(pos);
			}
		}
		updateLabelTypeButtons();
		updateActionButtons();
	}

	private void setEditDisplayMode(Waypoint.DisplayMode mode) {
		Waypoint.DisplayMode next = mode != null ? mode : Waypoint.DisplayMode.BOTH;
		if (next == Waypoint.DisplayMode.HIDDEN) {
			next = Waypoint.DisplayMode.BOTH;
		}
		if (selected != null) {
			if (selected.getDisplayMode() != next) {
				pushUndoState();
			}
			selected.setDisplayMode(next);
			if (next.includesLabel() && selected.getLabelType() == Waypoint.LabelType.NONE) {
				selected.setLabelType(Waypoint.LabelType.INITIAL);
			}
			markDirty();
		} else {
			createDisplayMode = next;
			if (next.includesLabel() && createLabelType == Waypoint.LabelType.NONE) {
				createLabelType = Waypoint.LabelType.INITIAL;
			}
		}
		updateActionButtons();
	}

	private void updateLabelTypeButtons() {
		// Rendered manually (not widget-based), so there's nothing to update here.
	}

	private void setCurrentHsv(float hueDeg, float saturation, float value, boolean applyToSelected) {
		currentHueDeg = hueDeg;
		currentSaturation = Mth.clamp(saturation, 0.0f, 1.0f);
		currentValue = Mth.clamp(value, 0.0f, 1.0f);
		currentColorRgb = ColorUtil.hsvToRgb(currentHueDeg, currentSaturation, currentValue) & 0xFFFFFF;
		if (applyToSelected && selected != null) {
			pushUndoStateForEditIfNeeded();
			selected.setColorHsv(currentHueDeg, currentSaturation, currentValue);
			if (selected.getType() == Waypoint.Type.CLUMP) {
				wWaypointsClient.waypointManager.syncClumpMembersAppearance(selected.getId(), selected.getColor(), selected.getIconId());
			}
			markDirty();
			rebuildList();
			updateActionButtons();
		}
	}

	private Component iconLabel() {
		String iconId = selected != null ? selected.getIconId() : createIconId;
		String iconName = WaypointIcons.displayName(iconId);
		return Component.literal("Block Icon: " + iconName);
	}

	private String moreOptionsLabel() {
		return "More options: " + (showMoreOptions ? "ON" : "OFF");
	}

	private static boolean isHiddenByTag(Waypoint waypoint) {
		if (waypoint == null) {
			return false;
		}
		// Legacy fallback: older saves may still use displayMode HIDDEN; treat as hidden and migrate on save.
		return waypoint.hasCustomTagId(WwTags.BUILTIN_HIDDEN) || waypoint.getDisplayMode() == Waypoint.DisplayMode.HIDDEN;
	}

	private void toggleIcon() {
		if (getCurrentEditLabelType() != Waypoint.LabelType.ICON) {
			return;
		}
		if (this.minecraft == null) {
			return;
		}
		this.minecraft.setScreen(new IconPickerScreen(this, this::setEditIconId, selected == null, selected != null ? selected.getId() : null));
	}

	private void setEditIconId(String iconId) {
		if (iconId == null || iconId.isBlank()) {
			return;
		}
		if (selected != null) {
			selected.setIconId(iconId);
			if (selected.getType() == Waypoint.Type.CLUMP) {
				wWaypointsClient.waypointManager.syncClumpMembersAppearance(selected.getId(), selected.getColor(), selected.getIconId());
			}
			markDirty();
		} else {
			createIconId = iconId;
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

	private void updateActionButtons() {
		boolean hasSelection = selected != null;
		Waypoint.Type selectedType = hasSelection ? selected.getType() : null;
		Waypoint.LabelType labelType = getCurrentEditLabelType();
		Waypoint.DisplayMode displayMode = getCurrentEditDisplayMode();
		boolean labelEnabled = displayMode.includesLabel();
		boolean blockEnabled = displayMode.includesBlock();
		boolean validCoords = hasValidCoordinates();
		boolean showCoords = selectedType == null || selectedType == Waypoint.Type.NORMAL;
		xField.visible = showCoords;
		yField.visible = showCoords;
		zField.visible = showCoords;
		xField.active = showCoords;
		yField.active = showCoords;
		zField.active = showCoords;

		if (hasSelection) {
			createButton.setMessage(Component.literal("New Waypoint.."));
			createButton.active = true;
			deleteButton.visible = true;
			deleteButton.active = true;
		} else {
			createButton.setMessage(Component.literal("Create Waypoint"));
			createButton.active = validCoords;
			deleteButton.visible = false;
			deleteButton.active = false;
		}

		clumpToggleButton.setMessage(clumpToggleLabel());
		clumpToggleButton.active = selectedType != Waypoint.Type.GROUP && canToggleClump();

		boolean showClumpTools = selected != null && selected.getType() == Waypoint.Type.CLUMP;
		openClumpToggleButton.visible = showClumpTools;
		openClumpToggleButton.active = showClumpTools && !selected.isLocked();
		openClumpToggleButton.setMessage(openClumpLabel());

		boolean showGroupTools = selectedType == Waypoint.Type.GROUP;
		groupCollapseToggleButton.visible = showGroupTools;
		groupCollapseToggleButton.active = showGroupTools;
		groupCollapseToggleButton.setMessage(groupCollapseToggleLabel());
		ungroupButton.visible = showGroupTools;
		ungroupButton.active = showGroupTools;

		if (displayModeButton != null) {
			displayModeButton.setValue(displayMode);
		}
		if (moreOptionsButton != null) {
			moreOptionsButton.setMessage(Component.literal(moreOptionsLabel()));
		}

		boolean showIconMode = labelEnabled && labelType == Waypoint.LabelType.ICON;
		iconButton.visible = showIconMode;
		iconButton.active = showIconMode && labelEnabled;
		iconButton.setMessage(iconLabel());

		WwConfig.PerWaypointEditorCustomization custom = wWaypointsClient.getConfig().perWaypointEditor;
		boolean quickShowDistance = custom == null || custom.quickShowDistance;
		boolean showDistanceQuick = (quickShowDistance || showMoreOptions);
		showDistanceHeaderButton.visible = showIconMode && showDistanceQuick && labelEnabled;
		showDistanceHeaderButton.active = showIconMode && showDistanceQuick && labelEnabled;
		showDistanceHeaderButton.setMessage(showDistanceLabel());

		showDistanceToggleButton.visible = !showIconMode && showDistanceQuick && labelEnabled;
		showDistanceToggleButton.active = !showIconMode && showDistanceQuick && labelEnabled;
		showDistanceToggleButton.setMessage(showDistanceLabel());

		boolean showBlockSettings = selectedType != Waypoint.Type.GROUP;
		boolean quickWalls = custom == null || custom.quickBlockThroughWalls;
		renderThroughBlocksButton.visible = showBlockSettings && blockEnabled && (quickWalls || showMoreOptions);
		renderThroughBlocksButton.active = showBlockSettings && blockEnabled && (quickWalls || showMoreOptions);
		renderThroughBlocksButton.setMessage(renderThroughBlocksLabel());

		boolean quickFill = custom == null || custom.quickFillOpacity;
		boolean showBlockFillOpacity = selectedType != Waypoint.Type.GROUP && blockEnabled && (quickFill || showMoreOptions);
		blockFillOpacitySlider.visible = showBlockFillOpacity;
		blockFillOpacitySlider.active = showBlockFillOpacity && blockEnabled;
		blockFillOpacitySlider.refresh();

		boolean quickThickness = custom == null || custom.quickOutlineThickness;
		boolean showBlockThickness = selectedType != Waypoint.Type.GROUP && blockEnabled && (quickThickness || showMoreOptions);
		outlineThicknessSlider.visible = showBlockThickness;
		outlineThicknessSlider.active = showBlockThickness && blockEnabled;
		outlineThicknessSlider.refresh();

		boolean quickScale = custom == null || custom.quickLabelScale;
		boolean showIconScale = selectedType != Waypoint.Type.GROUP && labelEnabled && (quickScale || showMoreOptions);
		iconScaleSlider.visible = showIconScale;
		iconScaleSlider.active = showIconScale && labelEnabled;
		iconScaleSlider.refresh();

		snapshotDetailsDesiredVisibility();
		layoutDetailsScrollWidgets();
	}

	private void onCoordsChanged() {
		if (suppressFieldUpdates) {
			return;
		}
		if (selected == null || selected.getType() != Waypoint.Type.NORMAL) {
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
			pushUndoStateForEditIfNeeded();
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
		if (!dirty || selected == null) {
			return;
		}
		if (System.currentTimeMillis() - lastDirtyAtMs < 250) {
			return;
		}
		wWaypointsClient.saveWaypoints();
		dirty = false;
		updateActionButtons();
	}


	private Component clumpToggleLabel() {
		if (selected != null && selected.getType() == Waypoint.Type.CLUMP) {
			return Component.literal("Unclump Waypoints");
		}
		return Component.literal("Clump Nearby");
	}

	private Component openClumpLabel() {
		if (selected == null || selected.getType() != Waypoint.Type.CLUMP) {
			return onOffLabel("Edit Clump", false);
		}
		if (selected.isLocked()) {
			return onOffLabel("Edit Clump", false);
		}
		boolean open = wWaypointsClient.waypointManager.isClumpOpen(selected.getId());
		return onOffLabel("Edit Clump", open);
	}

	private void toggleOpenClump() {
		if (selected == null || selected.getType() != Waypoint.Type.CLUMP) {
			return;
		}
		if (selected.isLocked()) {
			if (wWaypointsClient.waypointManager.isClumpOpen(selected.getId())) {
				pushUndoState();
			}
			wWaypointsClient.waypointManager.setClumpOpen(selected.getId(), false);
			wWaypointsClient.saveWaypoints();
			openClumpToggleButton.setMessage(openClumpLabel());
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

	private Component groupCollapseToggleLabel() {
		if (selected == null || selected.getType() != Waypoint.Type.GROUP) {
			return onOffLabel("Group Collapse", true);
		}
		GroupData data = wWaypointsClient.waypointManager.getGroupData(selected.getId());
		boolean enabled = data == null || data.isCollapseEnabled();
		return onOffLabel("Group Collapse", enabled);
	}

	private void toggleGroupCollapseEnabled() {
		if (selected == null || selected.getType() != Waypoint.Type.GROUP) {
			return;
		}
		pushUndoState();
		GroupData data = wWaypointsClient.waypointManager.getGroupData(selected.getId());
		if (data == null) {
			data = new GroupData(selected.getId());
			wWaypointsClient.waypointManager.getGroupsByIdInternal().put(selected.getId(), data);
		}
		data.setCollapseEnabled(!data.isCollapseEnabled());
		wWaypointsClient.saveWaypoints();
		updateActionButtons();
	}

	private void ungroupSelected() {
		if (selected == null || selected.getType() != Waypoint.Type.GROUP) {
			return;
		}
		ungroupGroup(selected);
	}

	private void ungroupGroup(Waypoint group) {
		if (group == null || group.getType() != Waypoint.Type.GROUP) {
			return;
		}
		pushUndoState();
		wWaypointsClient.waypointManager.ungroup(group);
		wWaypointsClient.saveWaypoints();
		enterCreateMode(true);
		applySearchFilter();
		rebuildList();
		updateActionButtons();
	}

	private Component showDistanceLabel() {
		boolean global = wWaypointsClient.getConfig().showDistance;
		boolean value = selected != null
			? (selected.hasShowDistanceOverride() ? Boolean.TRUE.equals(selected.getShowDistanceOverride()) : global)
			: (createShowDistanceOverride != null ? Boolean.TRUE.equals(createShowDistanceOverride) : global);
		return onOffLabel("Show Distance", value);
	}

	private Component renderThroughBlocksLabel() {
		boolean global = wWaypointsClient.getConfig().renderThroughWalls;
		boolean value = selected != null
			? (selected.hasRenderThroughWallsOverride() ? Boolean.TRUE.equals(selected.getRenderThroughWallsOverride()) : global)
			: (createRenderThroughWallsOverride != null ? Boolean.TRUE.equals(createRenderThroughWallsOverride) : global);
		return onOffLabel("Block Through Walls", value);
	}

	private Component outlineOpacityLabel(int pct) {
		int global = wWaypointsClient.getConfig().outlineOpacityPercent;
		boolean overridden = selected != null ? selected.hasOutlineOpacityPercentOverride() : (createOutlineOpacityPercentOverride >= 0);
		if (!overridden) {
			return Component.literal("Block Outline Opacity: Default (" + global + "%)");
		}
		return Component.literal("Block Outline Opacity: " + pct + "%");
	}

	private Component fillOpacityLabel(int pct) {
		int global = wWaypointsClient.getConfig().fillOpacityPercent;
		boolean overridden = selected != null ? selected.hasFillOpacityPercentOverride() : (createFillOpacityPercentOverride >= 0);
		if (!overridden) {
			return Component.literal("Block Fill Opacity: Default (" + global + "%)");
		}
		return Component.literal("Block Fill Opacity: " + pct + "%");
	}

	private Component outlineThicknessLabel(float value) {
		float global = wWaypointsClient.getConfig().outlineThickness;
		boolean overridden = selected != null ? selected.hasOutlineThicknessOverride() : !Float.isNaN(createOutlineThicknessOverride);
		if (!overridden) {
			return Component.literal(String.format(Locale.ROOT, "Outline Thickness: Default (%.1f)", global));
		}
		return Component.literal(String.format(Locale.ROOT, "Outline Thickness: %.1f", value));
	}

	private Component labelScaleOverrideLabel(float value) {
		float global = wWaypointsClient.getConfig().iconScale;
		boolean overridden = selected != null ? selected.hasIconScaleOverride() : !Float.isNaN(createIconScaleOverride);
		if (!overridden) {
			return Component.literal(String.format(Locale.ROOT, "Label Scale: Default (%.1f)", global));
		}
		return Component.literal(String.format(Locale.ROOT, "Label Scale: %.1f", value));
	}

	private void toggleShowDistance() {
		boolean global = wWaypointsClient.getConfig().showDistance;
		if (selected == null) {
			boolean cur = createShowDistanceOverride != null ? createShowDistanceOverride : global;
			boolean next = !cur;
			createShowDistanceOverride = next == global ? null : next;
			updateActionButtons();
			return;
		}
		boolean cur = selected.hasShowDistanceOverride() ? Boolean.TRUE.equals(selected.getShowDistanceOverride()) : global;
		boolean next = !cur;
		if (next == global) {
			selected.clearShowDistanceOverride();
		} else {
			selected.setShowDistanceOverride(next);
		}
		wWaypointsClient.saveWaypoints();
		updateActionButtons();
	}

	private void toggleRenderThroughBlocks() {
		boolean global = wWaypointsClient.getConfig().renderThroughWalls;
		if (selected != null) {
			boolean cur = selected.hasRenderThroughWallsOverride() ? Boolean.TRUE.equals(selected.getRenderThroughWallsOverride()) : global;
			selected.setRenderThroughWallsOverride(!cur);
			wWaypointsClient.saveWaypoints();
		} else {
			boolean cur = createRenderThroughWallsOverride != null ? Boolean.TRUE.equals(createRenderThroughWallsOverride) : global;
			createRenderThroughWallsOverride = !cur;
		}
		updateActionButtons();
	}

	private int getSelectedOutlineOpacity() {
		int global = wWaypointsClient.getConfig().outlineOpacityPercent;
		if (selected == null) {
			return createOutlineOpacityPercentOverride >= 0 ? createOutlineOpacityPercentOverride : global;
		}
		return selected.hasOutlineOpacityPercentOverride() ? selected.getOutlineOpacityPercentOverride() : global;
	}

	private void setSelectedOutlineOpacity(int value) {
		int global = wWaypointsClient.getConfig().outlineOpacityPercent;
		int pct = Mth.clamp(value, 0, 100);
		if (selected == null) {
			createOutlineOpacityPercentOverride = pct == global ? -1 : pct;
			return;
		}
		if (pct == global) {
			selected.clearOutlineOpacityPercentOverride();
		} else {
			selected.setOutlineOpacityPercentOverride(pct);
		}
		wWaypointsClient.saveWaypoints();
	}

	private int getSelectedFillOpacity() {
		int global = wWaypointsClient.getConfig().fillOpacityPercent;
		if (selected == null) {
			return createFillOpacityPercentOverride >= 0 ? createFillOpacityPercentOverride : global;
		}
		return selected.hasFillOpacityPercentOverride() ? selected.getFillOpacityPercentOverride() : global;
	}

	private void setSelectedFillOpacity(int value) {
		int global = wWaypointsClient.getConfig().fillOpacityPercent;
		int pct = Mth.clamp(value, 0, 100);
		if (selected == null) {
			createFillOpacityPercentOverride = pct == global ? -1 : pct;
			return;
		}
		if (pct == global) {
			selected.clearFillOpacityPercentOverride();
		} else {
			selected.setFillOpacityPercentOverride(pct);
		}
		wWaypointsClient.saveWaypoints();
	}

	private float getSelectedOutlineThickness() {
		float global = wWaypointsClient.getConfig().outlineThickness;
		if (selected == null) {
			return !Float.isNaN(createOutlineThicknessOverride) ? createOutlineThicknessOverride : global;
		}
		return selected.hasOutlineThicknessOverride() ? selected.getOutlineThicknessOverride() : global;
	}

	private void setSelectedOutlineThickness(float value) {
		float global = wWaypointsClient.getConfig().outlineThickness;
		if (selected == null) {
			createOutlineThicknessOverride = Math.abs(value - global) < 0.0001f ? Float.NaN : value;
			return;
		}
		if (Math.abs(value - global) < 0.0001f) {
			selected.clearOutlineThicknessOverride();
		} else {
			selected.setOutlineThicknessOverride(value);
		}
		wWaypointsClient.saveWaypoints();
	}

	private float getSelectedIconScale() {
		float global = wWaypointsClient.getConfig().iconScale;
		if (selected == null) {
			return !Float.isNaN(createIconScaleOverride) ? createIconScaleOverride : global;
		}
		return selected.hasIconScaleOverride() ? selected.getIconScaleOverride() : global;
	}

	private void setSelectedIconScale(float value) {
		float global = wWaypointsClient.getConfig().iconScale;
		if (selected == null) {
			createIconScaleOverride = Math.abs(value - global) < 0.0001f ? Float.NaN : value;
			return;
		}
		if (Math.abs(value - global) < 0.0001f) {
			selected.clearIconScaleOverride();
		} else {
			selected.setIconScaleOverride(value);
		}
		wWaypointsClient.saveWaypoints();
	}

	private static boolean isDefaultIconId(String iconId) {
		return iconId == null || iconId.isBlank() || DEFAULT_ICON_ID.equals(iconId);
	}

	private String iconIdForWorldBlock(BlockPos pos) {
		if (pos == null || this.minecraft == null || this.minecraft.level == null) {
			return DEFAULT_ICON_ID;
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
			item = net.minecraft.world.item.Items.GRASS_BLOCK;
		}
		var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item);
		return id != null ? id.toString() : DEFAULT_ICON_ID;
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
			String iconId = iconIdForWorldBlock(member.pos());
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
			return null;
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


	private boolean canToggleClump() {
		Waypoint target = clumpTarget();
		if (target == null) {
			return false;
		}
		if (target.getType() == Waypoint.Type.CLUMP) {
			return true;
		}
		if (target.getType() == Waypoint.Type.NORMAL) {
			return wWaypointsClient.waypointManager.clumpSizeAt(target.getPosition()) >= 2;
		}
		return false;
	}

	private Waypoint clumpTarget() {
		if (selected != null) {
			return selected;
		}
		if (this.minecraft == null || this.minecraft.player == null) {
			return null;
		}
		BlockPos pos = this.minecraft.player.blockPosition().below();
		return wWaypointsClient.waypointManager.getWaypointAt(pos);
	}

	private void toggleClump() {
		Waypoint target = clumpTarget();
		if (target == null) {
			return;
		}

		if (target.getType() == Waypoint.Type.CLUMP) {
			pushUndoState();
			wWaypointsClient.waypointManager.unclump(target);
			wWaypointsClient.saveWaypoints();
			enterCreateMode(true);
			applySearchFilter();
			rebuildList();
			updateActionButtons();
			return;
		}

		if (target.getType() == Waypoint.Type.NORMAL) {
			pushUndoState();
			Waypoint clump = wWaypointsClient.waypointManager.clumpFrom(target.getPosition());
			if (clump == null) {
				return;
			}
			WwConfig cfg = wWaypointsClient.getConfig();
			boolean openDefault = cfg == null || cfg.clumpEditDefault;
			wWaypointsClient.waypointManager.setClumpOpen(clump.getId(), openDefault);
			clump.setColor(wWaypointsClient.pickNewWaypointColor(Waypoint.Type.CLUMP));
			ClumpIconChoice choice = mostCommonBlockIconForClump(clump.getId(), clump.getIconId());
			if (choice != null) {
				clump.setIconId(choice.iconId);
			}
			if (cfg != null && cfg.clumpDefaults != null) {
				WwConfig.TypeDefaults d = cfg.clumpDefaults;
				clump.setDisplayMode(d.displayMode != null ? d.displayMode : Waypoint.DisplayMode.BLOCK_ONLY);
				Waypoint.LabelType lt = (d.labelType != null && d.labelType != Waypoint.LabelType.NONE) ? d.labelType : Waypoint.LabelType.INITIAL;
				clump.setLabelType(lt);
				clump.setShowDistanceOverride(d.showDistance);
				clump.setRenderThroughWallsOverride(d.blockThroughWalls);
				if (d.outlineOpacityPercent >= 0) clump.setOutlineOpacityPercentOverride(d.outlineOpacityPercent);
				if (d.fillOpacityPercent >= 0) clump.setFillOpacityPercentOverride(d.fillOpacityPercent);
				if (d.outlineThickness != null && Float.isFinite(d.outlineThickness)) {
					clump.setOutlineThicknessOverride(d.outlineThickness);
				}
				if (d.iconScale != null && Float.isFinite(d.iconScale)) {
					clump.setIconScaleOverride(d.iconScale);
				}
				if (d.colorRule == WwConfig.DefaultColorRule.FIXED) {
					clump.setColor(d.fixedColorRgb);
				}
			}
			wWaypointsClient.waypointManager.syncClumpMembersAppearance(clump.getId(), clump.getColor(), clump.getIconId());
			wWaypointsClient.saveWaypoints();
			applySearchFilter();
			selectWaypoint(clump);
		}
	}

	private void createWaypoint() {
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
		String iconId = createIconId;
		if (createLabelType == Waypoint.LabelType.ICON && isDefaultIconId(iconId)) {
			iconId = iconIdForWorldBlock(pos);
		}
		Waypoint created = wWaypointsClient.waypointManager.createWaypoint(pos, name, currentColorRgb, iconId, false, Waypoint.Type.NORMAL);
		created.setColorHsv(currentHueDeg, currentSaturation, currentValue);
		created.setLabelType(createLabelType);
		if (createLabelType == Waypoint.LabelType.ICON) {
			created.setIconLabelMode(Waypoint.IconLabelMode.BLOCK);
		}
		if (createOutlineOpacityPercentOverride >= 0) {
			created.setOutlineOpacityPercentOverride(createOutlineOpacityPercentOverride);
		}
		if (createFillOpacityPercentOverride >= 0) {
			created.setFillOpacityPercentOverride(createFillOpacityPercentOverride);
		}
		if (!Float.isNaN(createOutlineThicknessOverride)) {
			created.setOutlineThicknessOverride(createOutlineThicknessOverride);
		}
		if (!Float.isNaN(createIconScaleOverride)) {
			created.setIconScaleOverride(createIconScaleOverride);
		}
		if (createShowDistanceOverride != null) {
			created.setShowDistanceOverride(createShowDistanceOverride);
		}
		if (createRenderThroughWallsOverride != null) {
			created.setRenderThroughWallsOverride(createRenderThroughWallsOverride);
		}

		wWaypointsClient.saveWaypoints();
		closeAfterCreate();
	}

	private void closeAfterCreate() {
		if (this.minecraft != null) {
			this.minecraft.setScreen(null);
		}
	}

	private void deleteSelected() {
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
		event = new MouseButtonEvent(event.x() / screenScale, event.y() / screenScale, event.buttonInfo());
		if (GlassyDropdown.handleGlobalClick(event)) {
			return true;
		}
		if (applyTagsMenuOpen) {
			if (event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
				// Let the tag popup edit boxes consume the click without leaking to underlying widgets.
				if (applyTagsCreateBox != null && applyTagsCreateBox.visible && applyTagsCreateBox.isMouseOver(event.x(), event.y())) {
					applyTagsCreateBox.mouseClicked(event, doubleClick);
					return true;
				}
				if (applyTagsRenameBox != null && applyTagsRenameBox.visible && applyTagsRenameBox.isMouseOver(event.x(), event.y())) {
					applyTagsRenameBox.mouseClicked(event, doubleClick);
					return true;
				}
				if (handleApplyTagsMenuClick(event.x(), event.y())) {
					return true;
				}
				if (isMouseOverApplyTagsMenu(event.x(), event.y())) {
					return true;
				}
				// Click outside closes and is swallowed (no click-through).
				closeApplyTagsMenu();
				if (contextMenuOpen) {
					closeContextMenu();
				}
				return true;
			}
			if (isMouseOverApplyTagsMenu(event.x(), event.y())) {
				return true;
			}
		}
		if (tagFilterMenuOpen) {
			if (event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT && handleTagFilterMenuClick(event.x(), event.y())) {
				return true;
			}
			boolean overMenu = isMouseOverTagFilterMenu(event.x(), event.y());
			boolean overBtn = tagFilterButton != null && tagFilterButton.isMouseOver(event.x(), event.y());
			if (!overMenu && !overBtn) {
				tagFilterMenuOpen = false;
				return true; // capture click (no click-through)
			}
			if (overMenu) {
				return true;
			}
		}
		if (contextMenuOpen) {
			if (event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT && handleContextMenuClick(event.x(), event.y())) {
				return true;
			}
			boolean overAny = isMouseOverContextMenu(event.x(), event.y()) || isMouseOverApplyTagsMenu(event.x(), event.y());
			if (!overAny) {
				closeContextMenu();
				return true; // capture click (no click-through)
			}
			if (isMouseOverContextMenu(event.x(), event.y()) || isMouseOverApplyTagsMenu(event.x(), event.y())) {
				return true;
			}
		}

		boolean handled = false;
		if (event.button() == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
			if (isMouseOverList(event.x(), event.y())) {
				ListEntry entry = entryAt(event.x(), event.y());
				if (entry != null && (multiSelectedIds.isEmpty() || !multiSelectedIds.contains(entry.waypoint.getId()))) {
					clearMultiSelection();
					selectWaypoint(entry.waypoint);
				}
				openContextMenu(entry, (int) event.x(), (int) event.y());
				return true;
			}
		}
		if (event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
			if (handleLabelTypeClick(event.x(), event.y())) {
				return true;
			}
			if (blockOpacityControlsEnabled() && isMouseOverOutlineOpacityHeader(event.x(), event.y())) {
				outlineOpacityHeaderDrag = true;
				updateOutlineOpacityFromHeader(event.y(), false);
				return true;
			}
			if (blockOpacityControlsEnabled() && isMouseOverFillOpacityHeader(event.x(), event.y())) {
				fillOpacityHeaderDrag = true;
				updateFillOpacityFromHeader(event.y(), false);
				return true;
			}
			if (isMouseOverHsvSquare(event.x(), event.y())) {
				hsvDragSv = true;
				updateHsvFromSquare(event.x(), event.y(), selected != null);
				return true;
			}
			if (isMouseOverHsvHue(event.x(), event.y())) {
				hsvDragHue = true;
				updateHueFromSlider(event.y(), selected != null);
				return true;
			}

			ListEntry entry = entryAt(event.x(), event.y());
			if (entry == null && isMouseOverList(event.x(), event.y())) {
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
				if (startDrag) {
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

	private boolean handleLabelTypeClick(double mouseX, double mouseY) {
		if (labelButtonsW <= 0 || labelButtonsH <= 0) {
			return false;
		}
		if (!getCurrentEditDisplayMode().includesLabel()) {
			return false;
		}
		if (isMouseOverRect(mouseX, mouseY, labelTextX, labelButtonsY, labelButtonsW, labelButtonsH)) {
			pressedLabelTypeButton = Waypoint.LabelType.TEXT;
			setEditLabelType(Waypoint.LabelType.TEXT);
			return true;
		}
		if (isMouseOverRect(mouseX, mouseY, labelIconX, labelButtonsY, labelButtonsW, labelButtonsH)) {
			pressedLabelTypeButton = Waypoint.LabelType.ICON;
			setEditLabelType(Waypoint.LabelType.ICON);
			return true;
		}
		if (isMouseOverRect(mouseX, mouseY, labelInitialX, labelButtonsY, labelButtonsW, labelButtonsH)) {
			pressedLabelTypeButton = Waypoint.LabelType.INITIAL;
			setEditLabelType(Waypoint.LabelType.INITIAL);
			return true;
		}
		return false;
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
			if (outlineOpacityHeaderDrag) {
				updateOutlineOpacityFromHeader(event.y(), false);
				return true;
			}
			if (fillOpacityHeaderDrag) {
				updateFillOpacityFromHeader(event.y(), false);
				return true;
			}
			if (hsvDragSv) {
				updateHsvFromSquare(event.x(), event.y(), selected != null);
				return true;
			}
			if (hsvDragHue) {
				updateHueFromSlider(event.y(), selected != null);
				return true;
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
		if (event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
			pressedLabelTypeButton = null;
		}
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
				DropTarget dropTarget = resolveDropTarget(event.x(), event.y());
				if (dropTarget != null) {
					handleDrop(draggingEntry, dropTarget.entry, dropTarget.dropAfter);
				}
			}
			draggingEntry = null;
			draggingActive = false;
		}
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
		mouseX = mouseX / screenScale;
		mouseY = mouseY / screenScale;
		if (GlassyDropdown.handleGlobalScroll(mouseX, mouseY, deltaY)) {
			return true;
		}
		if (tagFilterMenuOpen) {
			if (isMouseOverTagFilterMenu(mouseX, mouseY)) {
				int visible = tagFilterMenuVisibleRows();
				int maxRow = Math.max(0, tagFilterValues.size() - visible);
				tagFilterMenuScrollRow = Mth.clamp(tagFilterMenuScrollRow - (int) Math.signum(deltaY), 0, maxRow);
				return true;
			}
			tagFilterMenuOpen = false;
			return true;
		}
		if (applyTagsMenuOpen) {
			if (isMouseOverApplyTagsMenu(mouseX, mouseY)) {
				int visible = applyTagsMenuVisibleRows();
				int maxRow = Math.max(0, applyTagsTagIds.size() - visible);
				applyTagsMenuScrollRow = Mth.clamp(applyTagsMenuScrollRow - (int) Math.signum(deltaY), 0, maxRow);
				return true;
			}
			closeApplyTagsMenu();
			return true;
		}
		if (contextMenuOpen) {
			closeContextMenu();
			return true;
		}
		if (isMouseOverList(mouseX, mouseY)) {
			int contentHeight = listEntries.isEmpty() ? 0 : (listEntries.size() * listSpacing - listRowGap);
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

	private void registerDetailsScrollWidget(net.minecraft.client.gui.components.AbstractWidget widget, int baseY) {
		if (widget == null) {
			return;
		}
		detailsScrollWidgets.add(widget);
		detailsScrollBaseY.put(widget, baseY);
		detailsScrollDesiredVisible.put(widget, widget.visible);
		detailsScrollDesiredActive.put(widget, widget.active);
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
		int y = detailsScrollTop;
		int gap = Math.max(0, settingsRowGap);
		for (net.minecraft.client.gui.components.AbstractWidget widget : detailsScrollWidgets) {
			boolean desiredVisible = detailsScrollDesiredVisible.getOrDefault(widget, widget.visible);
			if (!desiredVisible) {
				continue;
			}
			detailsScrollBaseY.put(widget, y);
			y += widget.getHeight() + gap;
		}
		detailsScrollContentHeight = Math.max(0, y - gap - detailsScrollTop);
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
		if (applyTagsMenuOpen && event != null) {
			if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
				if (applyTagsRenameTagId != null) {
					applyTagsRenameTagId = null;
					if (applyTagsRenameBox != null) {
						applyTagsRenameBox.visible = false;
						applyTagsRenameBox.setFocused(false);
					}
					return true;
				}
				if (applyTagsDeleteConfirmTagId != null) {
					applyTagsDeleteConfirmTagId = null;
					return true;
				}
				closeApplyTagsMenu();
				return true;
			}
			if (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER) {
				if (applyTagsRenameBox != null && applyTagsRenameBox.visible && applyTagsRenameBox.isFocused()) {
					tryCommitRenameTag();
					return true;
				}
				if (applyTagsCreateBox != null && applyTagsCreateBox.visible && applyTagsCreateBox.isFocused()) {
					tryCreateAndApplyTag();
					return true;
				}
			}
		}
		if (event != null && event.key() == GLFW.GLFW_KEY_ESCAPE && GlassyDropdown.isAnyMenuOpen()) {
			GlassyDropdown.closeAnyMenu();
			return true;
		}
		if (event != null && isCtrlHeld() && !isApplyTagsTextInputFocused()) {
			if (event.key() == GLFW.GLFW_KEY_A) {
				selectAllInScope();
				return true;
			}
			if (event.key() == GLFW.GLFW_KEY_C) {
				if (copySelectionToClipboard()) {
					return true;
				}
			}
			if (event.key() == GLFW.GLFW_KEY_V) {
				if (tryPasteImportFromClipboard()) {
					return true;
				}
			}
			if (event.key() == GLFW.GLFW_KEY_Z) {
				if (isShiftHeld()) {
					redo();
				} else {
					undo();
				}
				return true;
			}
		}
		if (super.keyPressed(event)) {
			return true;
		}
		if (event != null && event.key() == GLFW.GLFW_KEY_DELETE) {
			List<Waypoint> sel = !multiSelectedIds.isEmpty() ? getMultiSelectedWaypoints() : (selected != null ? List.of(selected) : List.of());
			confirmDeleteSelection(sel);
			return true;
		}
		return false;
	}

	@Override
	public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float delta) {
		int tooltipMouseX = mouseX;
		int tooltipMouseY = mouseY;
		int mx = (int) Math.round(mouseX / screenScale);
		int my = (int) Math.round(mouseY / screenScale);

		WwConfig cfg = wWaypointsClient.getConfig();
		boolean overlayOpen = applyTagsMenuOpen || contextMenuOpen || tagFilterMenuOpen || GlassyDropdown.isAnyMenuOpen();

		guiGraphics.pose().pushMatrix();
		guiGraphics.pose().scale(screenScale, screenScale);
		int darkness = cfg != null ? Math.max(0, Math.min(100, cfg.menuBackgroundDarknessPercent)) : 60;
		int alpha = (int) Math.round((darkness / 100.0) * 255.0);
		guiGraphics.fill(0, 0, this.width, this.height, (alpha << 24));

		int panelRight = windowLeft + windowWidth;
		int panelBottom = windowTop + windowHeight;
		guiGraphics.fill(windowLeft - 4, windowTop - 4, panelRight + 4, panelBottom + 4, 0x55000000);
		guiGraphics.fill(windowLeft, windowTop, panelRight, panelBottom, 0xC0101010);
		guiGraphics.fill(windowLeft, windowTop, panelRight, windowTop + 24, 0x80202020);
		guiGraphics.drawCenteredString(this.font, this.title, windowLeft + windowWidth / 2, windowTop + 8, 0xFFFFFFFF);

		guiGraphics.fill(listLeft - 6, listTop - 10, listLeft + listWidth + 6, listTop + listHeight + 6, 0x2B000000);
		int detailsBgTop = Math.max(windowTop + 24, detailsTop);
		guiGraphics.fill(detailsLeft - 6, detailsBgTop, detailsLeft + detailsWidth + 6, panelBottom - 12, 0x2B000000);

		renderLabelTypeButtons(guiGraphics, mx, my);
		renderSettingsPanel(guiGraphics);

		renderHsvPicker(guiGraphics, mx, my);

		java.util.Map<net.minecraft.client.gui.components.AbstractWidget, Boolean> prevDetailsVisible = new java.util.IdentityHashMap<>();
		for (net.minecraft.client.gui.components.AbstractWidget widget : detailsScrollWidgets) {
			prevDetailsVisible.put(widget, widget.visible);
			widget.visible = false;
		}
		java.util.Map<net.minecraft.client.gui.components.AbstractWidget, Boolean> prevOverlayVisible = new java.util.IdentityHashMap<>();
		for (net.minecraft.client.gui.components.AbstractWidget widget : applyTagsWidgets) {
			prevOverlayVisible.put(widget, widget.visible);
			widget.visible = false;
		}
		super.render(guiGraphics, mx, my, delta);
		for (net.minecraft.client.gui.components.AbstractWidget widget : detailsScrollWidgets) {
			Boolean v = prevDetailsVisible.get(widget);
			widget.visible = v != null ? v : widget.visible;
		}
		for (net.minecraft.client.gui.components.AbstractWidget widget : applyTagsWidgets) {
			Boolean v = prevOverlayVisible.get(widget);
			widget.visible = v != null ? v : widget.visible;
		}
		renderNamePlaceholder(guiGraphics);
		renderCreateCoordHints(guiGraphics);

		renderDetailsScrollWidgets(guiGraphics, mx, my, delta);
		renderSettingsSectionHeaders(guiGraphics);

		renderIconButtonPreview(guiGraphics);
		renderList(guiGraphics, mx, my);
		renderDetailsScrollbar(guiGraphics);
		renderStatusToast(guiGraphics);

		guiGraphics.drawString(this.font, Component.literal("Waypoint List"), listLeft, sectionTitleY, 0xFFEAEAEA, false);
		renderModeHint(guiGraphics);
		if (!overlayOpen) {
			renderLabelTypeHint(guiGraphics);
			renderLabelTypeTooltips(guiGraphics, mx, my, tooltipMouseX, tooltipMouseY);
		}

		// Render any popups/menus last so nothing can overlap them.
		if (tagFilterMenuOpen) {
			renderTagFilterMenu(guiGraphics, mx, my);
		}
		if (contextMenuOpen) {
			renderContextMenu(guiGraphics, mx, my);
		}
		GlassyDropdown.renderGlobalMenu(guiGraphics, mx, my);
		if (applyTagsMenuOpen) {
			renderApplyTagsMenu(guiGraphics, mx, my, delta);
		}
		guiGraphics.pose().popMatrix();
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
		for (net.minecraft.client.gui.components.AbstractWidget widget : detailsScrollWidgets) {
			if (widget != null && widget.visible) {
				widget.render(guiGraphics, mouseX, mouseY, delta);
			}
		}
		guiGraphics.disableScissor();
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
		int x0;
		int y0;
		if (statusToastAnchoredToMouse) {
			int minX = windowLeft + 8;
			int maxX = windowLeft + windowWidth - 8 - w;
			int minY = windowTop + 26;
			int maxY = windowTop + windowHeight - 8 - h;
			x0 = Mth.clamp(statusToastMouseX, minX, Math.max(minX, maxX));
			y0 = Mth.clamp(statusToastMouseY - (h / 2), minY, Math.max(minY, maxY));
		} else {
			x0 = windowLeft + 8;
			y0 = windowTop + 26;
		}
		guiGraphics.fill(x0, y0, x0 + w, y0 + h, 0x80202020);
		guiGraphics.drawString(this.font, Component.literal(statusToastText), x0 + 5, y0 + 3, 0xFFBFC7D0, false);
	}

	private void renderIconButtonPreview(GuiGraphics guiGraphics) {
		if (iconButton == null || !iconButton.visible) {
			return;
		}
		int x = iconButton.getX() + 6;
		int y = iconButton.getY() + 2;
		try {
			WaypointIcons.renderIcon(guiGraphics, selected != null ? selected.getIconId() : createIconId, x, y);
		} catch (Exception ignored) {
		}
	}

	private void renderLabelTypeHint(GuiGraphics guiGraphics) {
		if (labelHintY <= 0) {
			return;
		}
		if (!getCurrentEditDisplayMode().includesLabel()) {
			return;
		}
		String msg;
		Waypoint.LabelType cur = getCurrentEditLabelType();
		if (cur == Waypoint.LabelType.TEXT) {
			msg = "Text = full name";
		} else if (cur == Waypoint.LabelType.ICON) {
			msg = "Icon = the chosen block icon";
		} else {
			msg = "Initial = first letter (blank name uses W)";
		}
		guiGraphics.drawString(this.font, Component.literal(msg), detailsLeft, labelHintY, 0xFF8FA0B3, false);
	}

	private void renderLabelTypeButtons(GuiGraphics guiGraphics, int mouseX, int mouseY) {
		if (labelButtonsW <= 0 || labelButtonsH <= 0) {
			return;
		}
		if (!getCurrentEditDisplayMode().includesLabel()) {
			return;
		}
		Waypoint.LabelType cur = getCurrentEditLabelType();
		renderLabelTypeButton(guiGraphics, labelTextX, labelButtonsY, Waypoint.LabelType.TEXT, "Text", cur == Waypoint.LabelType.TEXT, true, mouseX, mouseY);
		renderLabelTypeButton(guiGraphics, labelIconX, labelButtonsY, Waypoint.LabelType.ICON, "Icon", cur == Waypoint.LabelType.ICON, true, mouseX, mouseY);
		renderLabelTypeButton(guiGraphics, labelInitialX, labelButtonsY, Waypoint.LabelType.INITIAL, "Initial", cur == Waypoint.LabelType.INITIAL, true, mouseX, mouseY);
	}

	private void renderLabelTypeButton(GuiGraphics guiGraphics, int x, int y, Waypoint.LabelType type, String label, boolean selected, boolean enabled, int mouseX, int mouseY) {
		boolean hovered = isMouseOverRect(mouseX, mouseY, x, y, labelButtonsW, labelButtonsH);
		boolean pressed = pressedLabelTypeButton != null && pressedLabelTypeButton == type && hovered;
		int bg;
		int border;
		int text;
		if (selected || pressed) {
			bg = GlassyTheme.CONTROL_BG_STRONG_PRESSED;
			border = GlassyTheme.CONTROL_BORDER_STRONG_HOVER;
			text = 0xFFFFFFFF;
		} else if (!enabled) {
			bg = 0x30101010;
			border = 0x30FFFFFF;
			text = 0xFF777777;
		} else if (hovered) {
			bg = GlassyTheme.CONTROL_BG_STRONG_HOVER;
			border = GlassyTheme.CONTROL_BORDER_STRONG_HOVER;
			text = 0xFFFFFFFF;
		} else {
			bg = GlassyTheme.CONTROL_BG_STRONG;
			border = GlassyTheme.CONTROL_BORDER_STRONG;
			text = 0xFFCCCCCC;
		}
		guiGraphics.fill(x, y, x + labelButtonsW, y + labelButtonsH, bg);
		guiGraphics.renderOutline(x, y, labelButtonsW, labelButtonsH, border);
		if (selected || pressed) {
			// Subtle inner shadow for a "pressed" feel.
			guiGraphics.hLine(x + 1, x + labelButtonsW - 1, y + 1, 0x40000000);
			guiGraphics.vLine(x + 1, y + 1, y + labelButtonsH - 1, 0x40000000);
		}
		int ty = y + (labelButtonsH - 8) / 2;
		guiGraphics.drawCenteredString(this.font, Component.literal(label), x + labelButtonsW / 2, ty, text);
	}

	private void renderLabelTypeTooltips(GuiGraphics guiGraphics, int mouseX, int mouseY, int tooltipMouseX, int tooltipMouseY) {
		if (getCurrentEditDisplayMode().includesLabel()) {
			if (isMouseOverRect(mouseX, mouseY, labelTextX, labelButtonsY, labelButtonsW, labelButtonsH)) {
				guiGraphics.setTooltipForNextFrame(Component.literal(isCurrentNameBlank()
					? "Text: sets the name to \"wWaypoint\" and renders it."
					: "Text: render the waypoint name."), tooltipMouseX, tooltipMouseY);
				return;
			}
			if (isMouseOverRect(mouseX, mouseY, labelIconX, labelButtonsY, labelButtonsW, labelButtonsH)) {
				guiGraphics.setTooltipForNextFrame(Component.literal("Icon: render the chosen block icon."), tooltipMouseX, tooltipMouseY);
				return;
			}
			if (isMouseOverRect(mouseX, mouseY, labelInitialX, labelButtonsY, labelButtonsW, labelButtonsH)) {
				guiGraphics.setTooltipForNextFrame(Component.literal("Initial: render the waypoint name's first letter (blank name uses W)."), tooltipMouseX, tooltipMouseY);
				return;
			}
		}
		if (iconButton != null && iconButton.isHovered()) {
			guiGraphics.setTooltipForNextFrame(Component.literal("Choose which item icon to render."), tooltipMouseX, tooltipMouseY);
			return;
		}
		if (showDistanceHeaderButton != null && showDistanceHeaderButton.isHovered()) {
			guiGraphics.setTooltipForNextFrame(Component.literal("Show Distance: shows compact distance below labels (e.g. \"1.0K\")."), tooltipMouseX, tooltipMouseY);
			return;
		}
		if (isMouseOverOutlineOpacityHeader(mouseX, mouseY)) {
			if (!blockOpacityControlsEnabled()) {
				guiGraphics.setTooltipForNextFrame(Component.literal("Locked by Display Mode."), tooltipMouseX, tooltipMouseY);
				return;
			}
			boolean overridden = selected != null ? selected.hasOutlineOpacityPercentOverride() : (createOutlineOpacityPercentOverride >= 0);
			int global = wWaypointsClient.getConfig().outlineOpacityPercent;
			int effective = getOutlineOpacityHeaderPercent();
			String msg = overridden ? ("Outline Opacity: " + effective + "%") : ("Outline Opacity: Default (" + global + "%)");
			guiGraphics.setTooltipForNextFrame(Component.literal(msg), tooltipMouseX, tooltipMouseY);
			return;
		}
		if (isMouseOverFillOpacityHeader(mouseX, mouseY)) {
			if (!blockOpacityControlsEnabled()) {
				guiGraphics.setTooltipForNextFrame(Component.literal("Locked by Display Mode."), tooltipMouseX, tooltipMouseY);
				return;
			}
			boolean overridden = selected != null ? selected.hasFillOpacityPercentOverride() : (createFillOpacityPercentOverride >= 0);
			int global = wWaypointsClient.getConfig().fillOpacityPercent;
			int effective = getFillOpacityHeaderPercent();
			String msg = overridden ? ("Fill Opacity: " + effective + "%") : ("Fill Opacity: Default (" + global + "%)");
			guiGraphics.setTooltipForNextFrame(Component.literal(msg), tooltipMouseX, tooltipMouseY);
		}
	}

	private static boolean isMouseOverRect(double mouseX, double mouseY, int x, int y, int w, int h) {
		return w > 0 && h > 0 && mouseX >= x && mouseX <= (x + w) && mouseY >= y && mouseY <= (y + h);
	}

	private void renderSettingsPanel(GuiGraphics guiGraphics) {
		if (settingsPanelWidth <= 0 || settingsPanelHeight <= 0) {
			return;
		}
		int x0 = settingsPanelX - 4;
		int y0 = settingsPanelY - 4;
		int x1 = settingsPanelX + settingsPanelWidth + 4;
		int y1 = settingsPanelY + settingsPanelHeight + 4;
		guiGraphics.fill(x0, y0, x1, y1, GlassyTheme.PANEL_BG);
		guiGraphics.renderOutline(x0, y0, x1 - x0, y1 - y0, GlassyTheme.PANEL_BORDER);
		int headerH = Math.max(18, settingsHeaderHeight);
		guiGraphics.fill(x0, y0, x1, y0 + headerH, GlassyTheme.PANEL_HEADER_BG);
		int headerTextY = y0 + Math.max(0, (headerH - this.font.lineHeight) / 2);
		guiGraphics.drawString(this.font, Component.literal("Waypoint settings"), settingsPanelX + 6, headerTextY, GlassyTheme.TEXT_MUTED, false);

		// Boxed layout for Icon + Distance controls (render behind widgets, using their current on-screen positions).
		if (getCurrentEditLabelType() == Waypoint.LabelType.ICON) {
			int boxX = detailsScrollLeft;
			int boxW = Math.max(0, detailsScrollWidth);
			if (boxW > 0 && iconButton != null && iconButton.visible) {
				int yTop = iconButton.getY() - 2;
				int yBot = iconButton.getY() + iconButton.getHeight() + 2;
				guiGraphics.fill(boxX, yTop, boxX + boxW, yBot, 0x18000000);
				guiGraphics.renderOutline(boxX, yTop, boxW, Math.max(0, yBot - yTop), 0x40FFFFFF);
			}
			if (boxW > 0 && showDistanceHeaderButton != null && showDistanceHeaderButton.visible) {
				int yTop = showDistanceHeaderButton.getY() - 2;
				int yBot = showDistanceHeaderButton.getY() + showDistanceHeaderButton.getHeight() + 2;
				guiGraphics.fill(boxX, yTop, boxX + boxW, yBot, 0x18000000);
				guiGraphics.renderOutline(boxX, yTop, boxW, Math.max(0, yBot - yTop), 0x40FFFFFF);
			}
		}

	}

	private void renderSettingsSectionHeaders(GuiGraphics guiGraphics) {
		if (guiGraphics == null || this.font == null) {
			return;
		}
		if (detailsScrollWidth <= 0 || detailsScrollBottom <= detailsScrollTop) {
			return;
		}

		Waypoint.DisplayMode dm = getCurrentEditDisplayMode();
		boolean labelEnabled = dm.includesLabel();
		boolean blockEnabled = dm.includesBlock();

		int clipLeft = detailsScrollLeft;
		int clipTop = detailsScrollTop;
		int clipRight = detailsScrollLeft + Math.max(0, detailsScrollWidth);
		int clipBottom = detailsScrollBottom;
		guiGraphics.enableScissor(sc(clipLeft), sc(clipTop), scCeil(clipRight), scCeil(clipBottom));

		net.minecraft.client.gui.components.AbstractWidget labelAnchor =
			(showDistanceHeaderButton != null && showDistanceHeaderButton.visible) ? showDistanceHeaderButton :
				((showDistanceToggleButton != null && showDistanceToggleButton.visible) ? showDistanceToggleButton :
					((iconScaleSlider != null && iconScaleSlider.visible) ? iconScaleSlider : null));
		net.minecraft.client.gui.components.AbstractWidget blockAnchor =
			(renderThroughBlocksButton != null && renderThroughBlocksButton.visible) ? renderThroughBlocksButton :
				((blockFillOpacitySlider != null && blockFillOpacitySlider.visible) ? blockFillOpacitySlider :
					((outlineThicknessSlider != null && outlineThicknessSlider.visible) ? outlineThicknessSlider : null));

		if (labelEnabled && labelAnchor != null) {
			int y = labelAnchor.getY() - 12;
			guiGraphics.drawString(this.font, Component.literal("Label"), detailsScrollLeft, y, 0xFF4C9AFF, false);
		}
		if (blockEnabled && blockAnchor != null) {
			int y = blockAnchor.getY() - 12;
			guiGraphics.drawString(this.font, Component.literal("Block"), detailsScrollLeft, y, 0xFF4C9AFF, false);
		}

		guiGraphics.disableScissor();
	}

	private void renderDetailsScrollbar(GuiGraphics guiGraphics) {
		if (detailsScrollWidgets.isEmpty() || detailsScrollWidth <= 0) {
			return;
		}
		int viewportH = detailsScrollBottom - detailsScrollTop;
		if (viewportH <= 0 || detailsScrollContentHeight <= viewportH) {
			return;
		}

		int trackX = settingsPanelX + settingsPanelWidth + 2;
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

	private void renderModeHint(GuiGraphics guiGraphics) {
		String title;
		String body;
		if (selected == null) {
			title = "Create mode";
			body = "Enter name + coords, then press Create Waypoint";
		} else if (selected.getType() == Waypoint.Type.CLUMP) {
			title = "Edit Clump";
			body = "Clumps are multiple blocks; color/icon apply to members";
		} else if (selected.getType() == Waypoint.Type.GROUP) {
			title = "Edit Group";
			body = "Groups are folders; right-click to add/remove";
		} else {
			title = "Edit Waypoint";
			body = "Changes auto-save; use New Waypoint to start fresh";
		}
		guiGraphics.drawString(this.font, Component.literal(title), detailsLeft, modeHintY, 0xFF4C9AFF, false);
		guiGraphics.drawString(this.font, Component.literal(body), detailsLeft, modeHintY + 10, HINT_TEXT_RGB, false);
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
		String placeholder = "Name";
		int innerX = nameField.getX() + (nameField.isBordered() ? 4 : 0);
		int innerW = nameField.getInnerWidth();
		int x = innerX + Math.max(0, (innerW - this.font.width(placeholder)) / 2);
		int y = nameField.isBordered() ? nameField.getY() + (nameField.getHeight() - 8) / 2 : nameField.getY();
		guiGraphics.drawString(this.font, Component.literal(placeholder), x, y, HINT_TEXT_RGB, false);
	}

	private void renderHsvPicker(GuiGraphics guiGraphics, int mouseX, int mouseY) {
		if (hsvSquareSize <= 0) {
			outlineOpacityHeaderW = 0;
			outlineOpacityHeaderH = 0;
			fillOpacityHeaderW = 0;
			fillOpacityHeaderH = 0;
			return;
		}
		int x = hsvSquareX;
		int y = hsvSquareY;
		int size = hsvSquareSize;
		int hueX = hsvHueX;
		int hueY = hsvHueY;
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

		// Opacity sliders (vertical): transparent -> current color, with checkerboard background.
		int pickerGap = 6;
		int opacityGap = 4;
		int opacityY = hueY;
		int opacityW = hueW;
		int opacityH = size;
		int outlineOpacityX = hueX + hueW + pickerGap;
		int fillOpacityX = outlineOpacityX + opacityW + opacityGap;

		outlineOpacityHeaderX = outlineOpacityX;
		outlineOpacityHeaderY = opacityY;
		outlineOpacityHeaderW = opacityW;
		outlineOpacityHeaderH = opacityH;
		fillOpacityHeaderX = fillOpacityX;
		fillOpacityHeaderY = opacityY;
		fillOpacityHeaderW = opacityW;
		fillOpacityHeaderH = opacityH;

		int tile = 4;
		int c0 = 0xFF2A2A2A;
		int c1 = 0xFF3A3A3A;
		drawOpacitySlider(guiGraphics, outlineOpacityX, opacityY, opacityW, opacityH, c0, c1, currentColorRgb & 0xFFFFFF);
		drawOpacitySlider(guiGraphics, fillOpacityX, opacityY, opacityW, opacityH, c0, c1, currentColorRgb & 0xFFFFFF);

		// Default notches
		drawOpacityNotch(guiGraphics, outlineOpacityX, opacityY, opacityW, opacityH, wWaypointsClient.getConfig().outlineOpacityPercent);
		drawOpacityNotch(guiGraphics, fillOpacityX, opacityY, opacityW, opacityH, wWaypointsClient.getConfig().fillOpacityPercent);

		// Handles
		drawOpacityHandle(guiGraphics, outlineOpacityX, opacityY, opacityW, opacityH, getOutlineOpacityHeaderPercent());
		drawOpacityHandle(guiGraphics, fillOpacityX, opacityY, opacityW, opacityH, getFillOpacityHeaderPercent());

		if (!blockOpacityControlsEnabled()) {
			int x0 = outlineOpacityX;
			int x1 = fillOpacityX + opacityW;
			guiGraphics.fill(x0, opacityY, x1, opacityY + opacityH, 0x80101010);
			guiGraphics.renderOutline(x0, opacityY, Math.max(0, x1 - x0), opacityH, 0x30FFFFFF);
		}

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
		} else if (isMouseOverOutlineOpacityHeader(mouseX, mouseY)) {
			String msg = blockOpacityControlsEnabled() ? "Outline opacity" : "Outline opacity (locked)";
			guiGraphics.drawString(this.font, Component.literal(msg), outlineOpacityX, opacityY - 10, 0xFF8FA0B3, false);
		} else if (isMouseOverFillOpacityHeader(mouseX, mouseY)) {
			String msg = blockOpacityControlsEnabled() ? "Fill opacity" : "Fill opacity (locked)";
			guiGraphics.drawString(this.font, Component.literal(msg), fillOpacityX, opacityY - 10, 0xFF8FA0B3, false);
		}
	}

	private static void drawOpacitySlider(GuiGraphics guiGraphics, int x, int y, int w, int h, int c0, int c1, int rgb) {
		if (guiGraphics == null || w <= 0 || h <= 0) {
			return;
		}
		int tile = 4;
		for (int yy = 0; yy < h; yy += tile) {
			for (int xx = 0; xx < w; xx += tile) {
				int xA = x + xx;
				int yA = y + yy;
				int xB = Math.min(x + w, xA + tile);
				int yB = Math.min(y + h, yA + tile);
				boolean odd = ((xx / tile) + (yy / tile)) % 2 == 1;
				guiGraphics.fill(xA, yA, xB, yB, odd ? c1 : c0);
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

	private static void drawOpacityNotch(GuiGraphics guiGraphics, int x, int y, int w, int h, int pct) {
		if (guiGraphics == null || w <= 0 || h <= 0) {
			return;
		}
		int clamped = Mth.clamp(pct, 0, 100);
		float norm = 1.0f - (clamped / 100.0f);
		int yy = y + Math.round(norm * (h - 1));
		guiGraphics.fill(x, yy, x + w, yy + 1, GlassyTheme.ACCENT_DIM);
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
		guiGraphics.fill(x - 2, handleY0, x + w + 2, handleY0 + handleH, 0xFF101010);
		guiGraphics.renderOutline(x - 2, handleY0, w + 4, handleH, 0x90FFFFFF);
	}

	private boolean isMouseOverHsvSquare(double mouseX, double mouseY) {
		return mouseX >= hsvSquareX && mouseX <= hsvSquareX + hsvSquareSize
			&& mouseY >= hsvSquareY && mouseY <= hsvSquareY + hsvSquareSize;
	}

	private boolean isMouseOverHsvHue(double mouseX, double mouseY) {
		return mouseX >= hsvHueX && mouseX <= hsvHueX + hsvHueWidth
			&& mouseY >= hsvHueY && mouseY <= hsvHueY + hsvSquareSize;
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
		double t = 1.0 - ((mouseY - fillOpacityHeaderY) / Math.max(1.0, fillOpacityHeaderH));
		int pct = Mth.clamp((int) Math.round(t * 100.0), 0, 100);
		int global = wWaypointsClient.getConfig().fillOpacityPercent;
		if (isShiftHeld() && Math.abs(pct - global) <= 6) {
			pct = global;
		}
		setFillOpacityHeaderPercent(pct, forceSave);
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
		Waypoint.DisplayMode dm = getCurrentEditDisplayMode();
		if (!dm.includesBlock()) {
			return false;
		}
		Waypoint.Type type = selected != null ? selected.getType() : Waypoint.Type.NORMAL;
		return type != Waypoint.Type.GROUP;
	}

	private int getFillOpacityHeaderPercent() {
		int global = wWaypointsClient.getConfig().fillOpacityPercent;
		if (selected != null) {
			return selected.hasFillOpacityPercentOverride() ? selected.getFillOpacityPercentOverride() : global;
		}
		return createFillOpacityPercentOverride >= 0 ? createFillOpacityPercentOverride : global;
	}

	private int getOutlineOpacityHeaderPercent() {
		int global = wWaypointsClient.getConfig().outlineOpacityPercent;
		if (selected != null) {
			return selected.hasOutlineOpacityPercentOverride() ? selected.getOutlineOpacityPercentOverride() : global;
		}
		return createOutlineOpacityPercentOverride >= 0 ? createOutlineOpacityPercentOverride : global;
	}

	private void setFillOpacityHeaderPercent(int value, boolean forceSave) {
		int global = wWaypointsClient.getConfig().fillOpacityPercent;
		int pct = Mth.clamp(value, 0, 100);
		long now = System.currentTimeMillis();
		if (selected != null) {
			pushUndoStateForEditIfNeeded();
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
		createFillOpacityPercentOverride = pct == global ? -1 : pct;
		if (forceSave || now - lastFillOpacitySaveAtMs > 250L) {
			lastFillOpacitySaveAtMs = now;
		}
	}

	private void updateOutlineOpacityFromHeader(double mouseY, boolean forceSave) {
		if (outlineOpacityHeaderH <= 0) {
			return;
		}
		double t = 1.0 - ((mouseY - outlineOpacityHeaderY) / Math.max(1.0, outlineOpacityHeaderH));
		int pct = Mth.clamp((int) Math.round(t * 100.0), 0, 100);
		int global = wWaypointsClient.getConfig().outlineOpacityPercent;
		if (isShiftHeld() && Math.abs(pct - global) <= 6) {
			pct = global;
		}
		setOutlineOpacityHeaderPercent(pct, forceSave);
	}

	private void setOutlineOpacityHeaderPercent(int value, boolean forceSave) {
		int global = wWaypointsClient.getConfig().outlineOpacityPercent;
		int pct = Mth.clamp(value, 0, 100);
		long now = System.currentTimeMillis();
		if (selected != null) {
			pushUndoStateForEditIfNeeded();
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
		createOutlineOpacityPercentOverride = pct == global ? -1 : pct;
		if (forceSave || now - lastOutlineOpacitySaveAtMs > 250L) {
			lastOutlineOpacitySaveAtMs = now;
		}
	}

	private void updateHsvFromSquare(double mouseX, double mouseY, boolean applyToSelected) {
		float s = (float) ((mouseX - hsvSquareX) / Math.max(1.0, hsvSquareSize));
		float v = 1.0f - (float) ((mouseY - hsvSquareY) / Math.max(1.0, hsvSquareSize));
		setCurrentHsv(currentHueDeg, Mth.clamp(s, 0.0f, 1.0f), Mth.clamp(v, 0.0f, 1.0f), applyToSelected);
	}

	private void updateHueFromSlider(double mouseY, boolean applyToSelected) {
		float t = (float) ((mouseY - hsvHueY) / Math.max(1.0, hsvSquareSize));
		float hue = Mth.clamp(t, 0.0f, 1.0f) * 360.0f;
		setCurrentHsv(hue, currentSaturation, currentValue, applyToSelected);
	}

	private void renderList(GuiGraphics guiGraphics, int mouseX, int mouseY) {
		int clipLeft = listLeft;
		int clipTop = listTop;
		int clipRight = listLeft + listWidth;
		int clipBottom = listTop + listHeight;
		guiGraphics.enableScissor(sc(clipLeft), sc(clipTop), scCeil(clipRight), scCeil(clipBottom));

		DropTarget dropTarget = draggingActive ? resolveDropTarget(mouseX, mouseY) : null;
		ListEntry dropTargetEntry = dropTarget != null ? dropTarget.entry : null;
		double y = listTop - listScroll;
		for (ListEntry entry : listEntries) {
			if (y + listRowHeight < listTop) {
				y += listSpacing;
				continue;
			}
			if (y > listTop + listHeight) {
				break;
			}

			int rowY = (int) y;
			boolean hovered = isMouseOverList(mouseX, mouseY) && mouseY >= y && mouseY <= y + listRowHeight;
			boolean isSelected = selected != null && selected.getId().equals(entry.waypoint.getId());
			boolean isMulti = multiSelectedIds.contains(entry.waypoint.getId());
			boolean isDragging = draggingEntry != null && draggingEntry.waypoint.getId().equals(entry.waypoint.getId());
			boolean isDropTarget = dropTargetEntry != null && dropTargetEntry.waypoint.getId().equals(entry.waypoint.getId());
			boolean inMarquee = marqueeDragging && entry.waypoint.getType() != Waypoint.Type.GROUP && rowIntersectsMarquee(rowY);

			int bg = 0;
			if (isDropTarget) {
				bg = 0x453C5D3C;
			} else if (isSelected) {
				bg = 0x50335468;
			} else if (inMarquee) {
				bg = 0x3530627A;
			} else if (hovered) {
				bg = 0x2A2A2A2A;
			} else if (isMulti) {
				bg = 0x3330577A;
			} else if (isDragging) {
				bg = 0x20202020;
			}
			if (bg != 0) {
				guiGraphics.fill(listLeft + 1, rowY, listLeft + listWidth - 1, rowY + listRowHeight, bg);
			}

			int stripeColor = 0xFF000000 | (entry.waypoint.getColor() & 0xFFFFFF);
			if (isMulti && !isSelected) {
				stripeColor = 0xFF4C9AFF;
			}
			guiGraphics.fill(listLeft + 2, rowY + 4, listLeft + 4, rowY + listRowHeight - 4, stripeColor);
			if (isMulti) {
				int borderColor = 0xFF4C9AFF;
				guiGraphics.fill(listLeft + 1, rowY, listLeft + listWidth - 1, rowY + 1, borderColor);
				guiGraphics.fill(listLeft + 1, rowY + listRowHeight - 1, listLeft + listWidth - 1, rowY + listRowHeight, borderColor);
				guiGraphics.fill(listLeft + 1, rowY, listLeft + 3, rowY + listRowHeight, borderColor);
				guiGraphics.fill(listLeft + listWidth - 3, rowY, listLeft + listWidth - 1, rowY + listRowHeight, borderColor);
			}

			int indentPixels = entry.indent * 14;
			int textX = listLeft + listInnerPadding + indentPixels;

			boolean filterActive = searchBox != null && !searchBox.getValue().isBlank();
			if (entry.groupHeader) {
				String groupId = entry.waypoint != null ? entry.waypoint.getId() : null;
				boolean folded = !filterActive && groupId != null && foldedGroupIds.contains(groupId);
				String glyph = folded ? ">" : "v";
				guiGraphics.drawString(this.font, Component.literal(glyph), textX, rowY + 7, 0xFFB8B8B8, false);
				textX += GROUP_FOLD_BUTTON_W;
			}

			if (entry.waypoint.getLabelType() == Waypoint.LabelType.ICON && entry.waypoint.getIconLabelMode() == Waypoint.IconLabelMode.BLOCK) {
				try {
					WaypointIcons.renderIcon(guiGraphics, entry.waypoint.getIconId(), textX, rowY + 3);
					textX += 18;
				} catch (Exception ignored) {
				}
			}

			String label = formatEntryLabel(entry);

			int lockX = listLeft + listWidth - 18;
			int lockY = rowY + 6;
			boolean locked = entry.waypoint.isLocked();

			int labelRightLimit = listLeft + listWidth - 6;
			if (locked) {
				labelRightLimit = lockX - 6;
			}

			if (entry.waypoint.getType() == Waypoint.Type.GROUP) {
				int count = groupMemberCount(entry.waypoint.getId());
				if (count > 0) {
					String countText = Integer.toString(count);
					int countW = this.font.width(countText);
					int countRight = locked ? (lockX - 4) : (lockX + 10);
					int countX = countRight - countW;
					guiGraphics.drawString(this.font, Component.literal(countText), countX, rowY + 7, 0xFFBFC7D0, false);
					labelRightLimit = countX - 6;
				}
				label = ellipsizeToWidth(label, labelRightLimit - textX);
			}

			boolean hidden = isHiddenByTag(entry.waypoint);
			int textColor = hidden ? 0xFF8FA0B3 : 0xFFE6E6E6;
			guiGraphics.drawString(this.font, Component.literal(label), textX, rowY + 7, textColor, false);
			if (hidden && label != null && !label.isEmpty()) {
				int labelW = this.font.width(label);
				int strikeY = rowY + 7 + Math.max(1, this.font.lineHeight / 2);
				int strikeX0 = textX;
				int strikeX1 = Math.min(labelRightLimit, textX + labelW);
				if (strikeX1 > strikeX0) {
					guiGraphics.fill(strikeX0, strikeY, strikeX1, strikeY + 1, 0xFF5A6068);
				}
			}
			if (locked) {
				renderLockIcon(guiGraphics, lockX, lockY, 10, 10, entry.waypoint.getColor());
			}
			y += listSpacing;
		}

		if (marqueeDragging) {
			renderMarquee(guiGraphics);
		}

		if (draggingActive && draggingEntry != null) {
			int ghostY = Math.min(Math.max(mouseY - listRowHeight / 2, listTop), listTop + listHeight - listRowHeight);
			int ghostX = listLeft + 4;
			int ghostW = listWidth - 8;
			guiGraphics.fill(ghostX, ghostY, ghostX + ghostW, ghostY + listRowHeight, 0x804C9AFF);
			guiGraphics.fill(ghostX, ghostY, ghostX + ghostW, ghostY + 1, 0xB0D3E6FF);
			guiGraphics.fill(ghostX, ghostY + listRowHeight - 1, ghostX + ghostW, ghostY + listRowHeight, 0xB0D3E6FF);
			String ghostLabel = formatEntryLabel(draggingEntry);
			int indentPixels = draggingEntry.indent * 14;
			int textX = listLeft + listInnerPadding + indentPixels;
			guiGraphics.drawString(this.font, Component.literal(ghostLabel), textX, ghostY + 7, 0xFFFFFFFF, false);
		}

		if (listEntries.isEmpty()) {
			guiGraphics.drawString(this.font, Component.literal("No waypoints yet"), listLeft + 8, listTop + 6, 0xFFAAAAAA, false);
		}

		guiGraphics.disableScissor();
		renderListScrollbar(guiGraphics);
	}

	private static void renderLockIcon(GuiGraphics guiGraphics, int x, int y, int w, int h, int tintRgb) {
		if (guiGraphics == null || w <= 0 || h <= 0) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc == null) {
			return;
		}
		if (lockIconPresent == null) {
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
		int argb = 0xFF000000 | rgb;
		guiGraphics.blit(RenderPipelines.GUI_TEXTURED, LOCK_ICON_TEX, x, y, 0.0f, 0.0f, w, h, w, h, argb);
	}

	private void renderListScrollbar(GuiGraphics guiGraphics) {
		int contentHeight = listEntries.isEmpty() ? 0 : (listEntries.size() * listSpacing - listRowGap);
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

	private String tagFilterButtonLabel(int buttonWidth) {
		WwConfig cfg = wWaypointsClient.getConfig();
		String name = TAG_FILTER_ALL.equals(tagFilterId) ? "All" : WwTags.displayName(cfg, tagFilterId);
		String label = "Tag: " + name;
		int max = Math.max(10, buttonWidth - 10);
		if (this.font.width(label) <= max) {
			return label;
		}
		String ellipsis = "…";
		int ellW = this.font.width(ellipsis);
		if (max <= ellW) {
			return ellipsis;
		}
		return this.font.plainSubstrByWidth(label, max - ellW) + ellipsis;
	}

	private void toggleTagFilterMenu() {
		tagFilterMenuOpen = !tagFilterMenuOpen;
		if (tagFilterMenuOpen) {
			closeContextMenu();
			tagFilterMenuScrollRow = 0;
			if (tagFilterButton != null) {
				tagFilterMenuX = tagFilterButton.getX();
				tagFilterMenuY = tagFilterButton.getY() + tagFilterButton.getHeight() + 2;
			}
		}
	}

	private int tagFilterMenuVisibleRows() {
		return Math.min(10, tagFilterValues.size());
	}

	private int tagFilterMenuWidth() {
		int w = 0;
		WwConfig cfg = wWaypointsClient.getConfig();
		for (String id : tagFilterValues) {
			String text = TAG_FILTER_ALL.equals(id) ? "All" : WwTags.displayName(cfg, id);
			w = Math.max(w, this.font.width(text));
		}
		return Math.max(140, w + contextHpad * 2);
	}

	private int tagFilterMenuHeight() {
		return contextPad * 2 + tagFilterMenuVisibleRows() * contextRowHeight;
	}

	private int tagFilterMenuLeft() {
		int width = tagFilterMenuWidth();
		int minX = windowLeft + 6;
		int maxX = windowLeft + windowWidth - width - 6;
		return Math.min(Math.max(tagFilterMenuX, minX), Math.max(minX, maxX));
	}

	private int tagFilterMenuTop() {
		int height = tagFilterMenuHeight();
		int minY = windowTop + 6;
		int maxY = windowTop + windowHeight - height - 6;
		return Math.min(Math.max(tagFilterMenuY, minY), Math.max(minY, maxY));
	}

	private boolean isMouseOverTagFilterMenu(double mouseX, double mouseY) {
		if (!tagFilterMenuOpen || tagFilterValues.isEmpty()) {
			return false;
		}
		int x = tagFilterMenuLeft();
		int y = tagFilterMenuTop();
		int w = tagFilterMenuWidth();
		int h = tagFilterMenuHeight();
		return mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
	}

	private boolean handleTagFilterMenuClick(double mouseX, double mouseY) {
		if (!tagFilterMenuOpen || tagFilterValues.isEmpty()) {
			return false;
		}
		int menuX = tagFilterMenuLeft();
		int menuY = tagFilterMenuTop();
		int width = tagFilterMenuWidth();
		int height = tagFilterMenuHeight();
		if (mouseX < menuX || mouseX > menuX + width || mouseY < menuY || mouseY > menuY + height) {
			return false;
		}
		int visible = tagFilterMenuVisibleRows();
		int rowIndex = (int) ((mouseY - menuY - contextPad) / contextRowHeight);
		if (rowIndex < 0 || rowIndex >= visible) {
			return true;
		}
		int idx = tagFilterMenuScrollRow + rowIndex;
		if (idx < 0 || idx >= tagFilterValues.size()) {
			return true;
		}

		tagFilterId = tagFilterValues.get(idx);
		tagFilterMenuOpen = false;
		if (tagFilterButton != null) {
			tagFilterButton.setMessage(Component.literal(tagFilterButtonLabel(tagFilterButton.getWidth())));
		}
		applySearchFilter();
		rebuildList();
		updateActionButtons();
		return true;
	}

	private void renderTagFilterMenu(GuiGraphics guiGraphics, int mouseX, int mouseY) {
		if (!tagFilterMenuOpen || tagFilterValues.isEmpty()) {
			return;
		}
		guiGraphics.pose().pushMatrix();
		int menuX = tagFilterMenuLeft();
		int menuY = tagFilterMenuTop();
		int width = tagFilterMenuWidth();
		int height = tagFilterMenuHeight();
		guiGraphics.fill(menuX, menuY, menuX + width, menuY + height, 0xE0101010);
		guiGraphics.fill(menuX, menuY, menuX + width, menuY + 1, 0xFF4C9AFF);
		guiGraphics.fill(menuX, menuY + height - 1, menuX + width, menuY + height, 0xFF4C9AFF);

		WwConfig cfg = wWaypointsClient.getConfig();
		int visible = tagFilterMenuVisibleRows();
		int rowY = menuY + contextPad;
		for (int i = 0; i < visible; i++) {
			int idx = tagFilterMenuScrollRow + i;
			if (idx < 0 || idx >= tagFilterValues.size()) {
				break;
			}
			String id = tagFilterValues.get(idx);
			boolean hovered = mouseX >= menuX && mouseX <= menuX + width && mouseY >= rowY && mouseY <= rowY + contextRowHeight;
			boolean selected = id != null && id.equals(tagFilterId);
			if (selected) {
				guiGraphics.fill(menuX + 1, rowY, menuX + width - 1, rowY + contextRowHeight, 0x2A4C9AFF);
			} else if (hovered) {
				guiGraphics.fill(menuX + 1, rowY, menuX + width - 1, rowY + contextRowHeight, 0x1FFFFFFF);
			}
			String text = TAG_FILTER_ALL.equals(id) ? "All" : WwTags.displayName(cfg, id);
			guiGraphics.drawString(this.font, Component.literal(text), menuX + contextHpad, rowY + 5, 0xFFE6E6E6, false);
			rowY += contextRowHeight;
		}

		if (tagFilterValues.size() > visible) {
			int trackX = menuX + width - 4;
			int trackY0 = menuY + 2;
			int trackY1 = menuY + height - 2;
			int trackH = trackY1 - trackY0;
			int thumbH = Math.max(18, (int) Math.round((double) visible / (double) tagFilterValues.size() * trackH));
			int maxRow = Math.max(1, tagFilterValues.size() - visible);
			int thumbY = trackY0 + (int) Math.round((tagFilterMenuScrollRow / (double) maxRow) * (trackH - thumbH));
			guiGraphics.fill(trackX, trackY0, trackX + 2, trackY1, 0x3FFFFFFF);
			guiGraphics.fill(trackX, thumbY, trackX + 2, thumbY + thumbH, 0xB0FFFFFF);
		}
		guiGraphics.pose().popMatrix();
	}

	private void openContextMenu(ListEntry entry, int mouseX, int mouseY) {
		List<Waypoint> selection = getContextSelection(entry);
		contextMenuActions.clear();
		contextMenuEntry = entry;
		closeApplyTagsMenu();
		boolean hasSelection = !selection.isEmpty();

		if (entry == null) {
			contextMenuActions.add(new ContextAction("Create Waypoint", false, this::createQuickWaypointFromContext));
			contextMenuActions.add(new ContextAction("Create Group", false, this::createEmptyGroupFromContext));
			contextMenuActions.add(new ContextAction("Use template...", false, this::openTemplatePicker));
		}

		if (entry != null && entry.waypoint.getType() == Waypoint.Type.GROUP) {
			// Group rows are always expanded now.
			if (canCreateTemplateFromGroup(entry.waypoint)) {
				contextMenuActions.add(new ContextAction("Create template", false, () -> createTemplateFromGroup(entry.waypoint)));
			}
			contextMenuActions.add(new ContextAction("Ungroup", false, () -> ungroupGroup(entry.waypoint)));
		} else if (hasSelection) {
			String groupId = commonGroupId(selection);
			if (groupId != null) {
				contextMenuActions.add(new ContextAction("Remove from Group", false, () -> removeFromGroup(groupId, selection)));
			}
		}

		if (hasSelection) {
			boolean anyHideable = selection.stream().anyMatch(WaypointListScreen::isHideableInList);
			if (anyHideable) {
				boolean allHidden = selection.stream().filter(WaypointListScreen::isHideableInList).allMatch(WaypointListScreen::isHiddenByTag);
				contextMenuActions.add(new ContextAction(allHidden ? "Unhide" : "Hide", false, () -> setHiddenTag(selection, !allHidden)));
			}

			boolean anyTaggable = selection.stream().anyMatch(wp -> wp != null && wp.getType() != Waypoint.Type.TRAP);
			if (anyTaggable) {
				contextMenuActions.add(new ContextAction("Apply Tags...", false, () -> openApplyTagsMenu(selection)));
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

			String deleteLabel = selection.size() > 1 ? "Delete Selected" : "Delete Waypoint";
			if (selection.size() == 1 && entry != null && entry.waypoint.getType() == Waypoint.Type.GROUP) {
				deleteLabel = "Delete Group";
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

	private static boolean isHideableInList(Waypoint waypoint) {
		if (waypoint == null) {
			return false;
		}
		return waypoint.getType() == Waypoint.Type.NORMAL || waypoint.getType() == Waypoint.Type.CLUMP;
	}

	private void setHiddenTag(List<Waypoint> selection, boolean hidden) {
		if (selection == null || selection.isEmpty()) {
			return;
		}
		boolean changed = false;
		for (Waypoint wp : selection) {
			if (!isHideableInList(wp)) continue;
			if (hidden) {
				if (!wp.hasCustomTagId(WwTags.BUILTIN_HIDDEN)) {
					changed = true;
					break;
				}
			} else {
				if (wp.hasCustomTagId(WwTags.BUILTIN_HIDDEN)) {
					changed = true;
					break;
				}
			}
		}
		if (!changed) {
			return;
		}

		pushUndoState();
		changed = false;
		for (Waypoint wp : selection) {
			if (!isHideableInList(wp)) continue;
			if (hidden) {
				if (!wp.hasCustomTagId(WwTags.BUILTIN_HIDDEN)) {
					wp.addCustomTagId(WwTags.BUILTIN_HIDDEN);
					changed = true;
				}
			} else {
				if (wp.hasCustomTagId(WwTags.BUILTIN_HIDDEN)) {
					wp.removeCustomTagId(WwTags.BUILTIN_HIDDEN);
					changed = true;
				}
			}
		}
		if (!changed) {
			return;
		}
		markDirty();
		wWaypointsClient.saveWaypoints();
		// If the current filter would hide the updated items, clear selection to avoid dangling state.
		if ((hidden && !WwTags.BUILTIN_HIDDEN.equals(tagFilterId)) || (!hidden && WwTags.BUILTIN_HIDDEN.equals(tagFilterId))) {
			selected = null;
			selectedSnapshot = null;
			clearMultiSelection();
		}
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
		WwConfig cfg = wWaypointsClient.getConfig();
		double cutoff = cfg != null ? Math.max(0.0, cfg.groupCollapseDistance) : 0.0;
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
		closeApplyTagsMenu();
	}

	private void closeApplyTagsMenu() {
		applyTagsMenuOpen = false;
		applyTagsSelection = List.of();
		applyTagsTagIds = List.of();
		applyTagsMenuScrollRow = 0;
		applyTagsRenameTagId = null;
		applyTagsDeleteConfirmTagId = null;
		if (applyTagsCreateBox != null) {
			applyTagsCreateBox.setValue("");
			applyTagsCreateBox.setFocused(false);
			applyTagsCreateBox.visible = false;
		}
		if (applyTagsRenameBox != null) {
			applyTagsRenameBox.setValue("");
			applyTagsRenameBox.setFocused(false);
			applyTagsRenameBox.visible = false;
		}
	}

	private void openApplyTagsMenu(List<Waypoint> selection) {
		WwConfig cfg = wWaypointsClient.getConfig();
		if (cfg == null) {
			return;
		}
		closeApplyTagsMenu();

		applyTagsSelection = selection != null ? new ArrayList<>(selection) : List.of();
		applyTagsTagIds = listCustomTagIds(cfg);
		applyTagsMenuScrollRow = 0;
		applyTagsMenuOpen = true;

		// Anchor to the right of the context menu by default.
		applyTagsMenuX = contextMenuLeft() + contextMenuWidth() + 6;
		applyTagsMenuY = contextMenuTop();

		if (applyTagsCreateBox == null) {
			applyTagsCreateBox = new EditBox(this.font, 0, 0, 10, Math.max(16, contextRowHeight - 4), Component.literal("New tag"));
			applyTagsCreateBox.setHint(Component.literal("New tag..."));
			applyTagsCreateBox.setMaxLength(48);
			addRenderableWidget(applyTagsCreateBox);
			applyTagsWidgets.add(applyTagsCreateBox);
		}
		if (applyTagsRenameBox == null) {
			applyTagsRenameBox = new EditBox(this.font, 0, 0, 10, Math.max(16, contextRowHeight - 4), Component.literal("Rename"));
			applyTagsRenameBox.setHint(Component.literal("Rename..."));
			applyTagsRenameBox.setMaxLength(48);
			addRenderableWidget(applyTagsRenameBox);
			applyTagsWidgets.add(applyTagsRenameBox);
		}
		applyTagsCreateBox.visible = true;
		applyTagsCreateBox.active = true;
		applyTagsCreateBox.setValue("");
		applyTagsRenameBox.visible = false;
		applyTagsRenameBox.active = true;
		applyTagsRenameBox.setValue("");
	}

	private List<String> listCustomTagIds(WwConfig cfg) {
		if (cfg == null) {
			return List.of();
		}
		List<WwConfig.CustomTag> tags = new ArrayList<>(com.wwaypoints.client.WwTagRegistry.tags(cfg));
		tags.removeIf(t -> t == null || t.id == null || t.id.isBlank() || t.name == null || t.name.isBlank());
		tags.sort(java.util.Comparator.comparing(t -> t.name.toLowerCase(java.util.Locale.ROOT)));
		List<String> out = new ArrayList<>();
		for (WwConfig.CustomTag t : tags) {
			out.add(t.id);
		}
		return out;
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
		boolean keepOpen = action != null && "Apply Tags...".equals(action.label);
		action.action.run();
		if (!keepOpen) {
			closeContextMenu();
		}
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
			int color = action.destructive ? 0xFFDD6B6B : 0xFFE6E6E6;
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

	private int applyTagsMenuWidth() {
		return 260;
	}

	private int applyTagsMenuVisibleRows() {
		return Math.min(10, Math.max(1, applyTagsTagIds != null ? applyTagsTagIds.size() : 0));
	}

	private int applyTagsMenuHeight() {
		int rows = applyTagsMenuVisibleRows();
		// create row + gap + tag rows
		return contextPad * 2 + contextRowHeight + 4 + rows * contextRowHeight;
	}

	private int applyTagsMenuLeft() {
		int width = applyTagsMenuWidth();
		int minX = windowLeft + 6;
		int maxX = windowLeft + windowWidth - width - 6;
		return Math.min(Math.max(applyTagsMenuX, minX), Math.max(minX, maxX));
	}

	private int applyTagsMenuTop() {
		int height = applyTagsMenuHeight();
		int minY = windowTop + 6;
		int maxY = windowTop + windowHeight - height - 6;
		return Math.min(Math.max(applyTagsMenuY, minY), Math.max(minY, maxY));
	}

	private boolean isMouseOverApplyTagsMenu(double mouseX, double mouseY) {
		if (!applyTagsMenuOpen) {
			return false;
		}
		int x = applyTagsMenuLeft();
		int y = applyTagsMenuTop();
		int w = applyTagsMenuWidth();
		int h = applyTagsMenuHeight();
		return mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
	}

	private void rebuildTagFilterValuesFromConfig() {
		tagFilterValues = new ArrayList<>();
		tagFilterValues.add(TAG_FILTER_ALL);
		tagFilterValues.addAll(WwTags.tagFilterIdsForWaypointMenu(wWaypointsClient.getConfig()));
		if (!tagFilterValues.contains(tagFilterId)) {
			tagFilterId = TAG_FILTER_ALL;
		}
		if (tagFilterButton != null) {
			tagFilterButton.setMessage(Component.literal(tagFilterButtonLabel(tagFilterButton.getWidth())));
		}
	}

	private boolean allSelectionHasTag(String tagId) {
		if (tagId == null || tagId.isBlank() || applyTagsSelection == null || applyTagsSelection.isEmpty()) {
			return false;
		}
		boolean any = false;
		for (Waypoint wp : applyTagsSelection) {
			if (wp == null) continue;
			any = true;
			if (!wp.hasCustomTagId(tagId)) {
				return false;
			}
		}
		return any;
	}

	private void toggleTagOnSelection(String tagId) {
		if (tagId == null || tagId.isBlank() || applyTagsSelection == null || applyTagsSelection.isEmpty()) {
			return;
		}
		boolean remove = allSelectionHasTag(tagId);
		boolean willChange = false;
		for (Waypoint wp : applyTagsSelection) {
			if (wp == null) continue;
			if (remove) {
				if (wp.hasCustomTagId(tagId)) {
					willChange = true;
					break;
				}
			} else {
				if (!wp.hasCustomTagId(tagId)) {
					willChange = true;
					break;
				}
			}
		}
		if (!willChange) {
			return;
		}
		pushUndoState();
		boolean changed = false;
		for (Waypoint wp : applyTagsSelection) {
			if (wp == null) continue;
			if (remove) {
				if (wp.hasCustomTagId(tagId)) {
					wp.removeCustomTagId(tagId);
					changed = true;
				}
			} else {
				if (!wp.hasCustomTagId(tagId)) {
					wp.addCustomTagId(tagId);
					changed = true;
				}
			}
		}
		if (changed) {
			markDirty();
			wWaypointsClient.saveWaypoints();
			refreshWaypointsList();
			requestRefresh();
		}
	}

	private void deleteCustomTagEverywhere(String tagId) {
		if (tagId == null || tagId.isBlank()) {
			return;
		}
		WwConfig cfg = wWaypointsClient.getConfig();
		if (cfg == null) {
			return;
		}
		com.wwaypoints.client.WwTagRegistry.delete(cfg, tagId);
		wWaypointsClient.saveConfig();

		boolean changed = false;
		for (Waypoint wp : wWaypointsClient.waypointManager.getInternal()) {
			if (wp == null) continue;
			if (wp.hasCustomTagId(tagId)) {
				wp.removeCustomTagId(tagId);
				changed = true;
			}
		}
		if (changed) {
			markDirty();
			wWaypointsClient.saveWaypoints();
		}

		if (tagId.equals(tagFilterId)) {
			tagFilterId = TAG_FILTER_ALL;
		}
		rebuildTagFilterValuesFromConfig();
		applyTagsTagIds = listCustomTagIds(cfg);
		applyTagsDeleteConfirmTagId = null;
		applyTagsRenameTagId = null;
	}

	private void layoutApplyTagsWidgets() {
		if (!applyTagsMenuOpen) {
			return;
		}
		int menuX = applyTagsMenuLeft();
		int menuY = applyTagsMenuTop();
		int width = applyTagsMenuWidth();
		int innerX = menuX + contextHpad;
		int createY = menuY + contextPad + 2;
		int createBtnW = 18;
		int createW = Math.max(60, width - contextHpad * 2 - createBtnW - 4);

		if (applyTagsCreateBox != null) {
			applyTagsCreateBox.setX(innerX);
			applyTagsCreateBox.setY(createY);
			applyTagsCreateBox.setWidth(createW);
			applyTagsCreateBox.setHeight(Math.max(16, contextRowHeight - 4));
		}

		if (applyTagsRenameBox != null) {
			if (applyTagsRenameTagId == null || applyTagsRenameTagId.isBlank()) {
				applyTagsRenameBox.visible = false;
				return;
			}
			int listTop = menuY + contextPad + contextRowHeight + 6;
			int visible = applyTagsMenuVisibleRows();
			int startIdx = applyTagsMenuScrollRow;
			int endIdx = Math.min(applyTagsTagIds.size(), startIdx + visible);

			for (int idx = startIdx; idx < endIdx; idx++) {
				String id = applyTagsTagIds.get(idx);
				if (id == null || !id.equals(applyTagsRenameTagId)) continue;
				int row = idx - startIdx;
				int rowY = listTop + row * contextRowHeight;
				int nameX = innerX + 22;
				int nameW = Math.max(40, width - contextHpad * 2 - 22 - 36);
				applyTagsRenameBox.setX(nameX);
				applyTagsRenameBox.setY(rowY + 2);
				applyTagsRenameBox.setWidth(nameW);
				applyTagsRenameBox.setHeight(Math.max(16, contextRowHeight - 4));
				applyTagsRenameBox.visible = true;
				return;
			}
			applyTagsRenameBox.visible = false;
		}
	}

	private void renderApplyTagsMenu(GuiGraphics guiGraphics, int mouseX, int mouseY, float delta) {
		if (!applyTagsMenuOpen) {
			return;
		}
		WwConfig cfg = wWaypointsClient.getConfig();
		if (cfg == null) {
			return;
		}
		guiGraphics.pose().pushMatrix();
		layoutApplyTagsWidgets();

		int menuX = applyTagsMenuLeft();
		int menuY = applyTagsMenuTop();
		int width = applyTagsMenuWidth();
		int height = applyTagsMenuHeight();

		guiGraphics.fill(menuX, menuY, menuX + width, menuY + height, 0xE0101010);
		guiGraphics.fill(menuX, menuY, menuX + width, menuY + 1, 0xFF4C9AFF);
		guiGraphics.fill(menuX, menuY + height - 1, menuX + width, menuY + height, 0xFF4C9AFF);

		// Clip the popup so nothing (including text fields) can draw outside its bounds.
		guiGraphics.enableScissor(sc(menuX), sc(menuY), scCeil(menuX + width), scCeil(menuY + height));

		int innerX = menuX + contextHpad;
		int createBtnW = 18;
		int createBtnX0 = menuX + width - contextHpad - createBtnW;
		int createBtnY0 = menuY + contextPad + 2;
		int createBtnY1 = createBtnY0 + Math.max(16, contextRowHeight - 4);
		boolean createHover = isMouseOverRect(mouseX, mouseY, createBtnX0, createBtnY0, createBtnW, createBtnY1 - createBtnY0);
		guiGraphics.fill(createBtnX0, createBtnY0, createBtnX0 + createBtnW, createBtnY1, createHover ? 0x30303030 : 0x20202020);
		guiGraphics.renderOutline(createBtnX0, createBtnY0, createBtnW, createBtnY1 - createBtnY0, 0x40FFFFFF);
		int plusX = createBtnX0 + (createBtnW - this.font.width("+")) / 2;
		int plusY = createBtnY0 + ((createBtnY1 - createBtnY0) - this.font.lineHeight) / 2;
		guiGraphics.drawString(this.font, Component.literal("+"), plusX, plusY, 0xFFEAEAEA, false);

		if (applyTagsCreateBox != null && applyTagsCreateBox.visible) {
			applyTagsCreateBox.render(guiGraphics, mouseX, mouseY, delta);
		}

		int listTop = menuY + contextPad + contextRowHeight + 6;
		int visible = applyTagsMenuVisibleRows();
		int maxRow = Math.max(0, applyTagsTagIds.size() - visible);
		applyTagsMenuScrollRow = Mth.clamp(applyTagsMenuScrollRow, 0, maxRow);
		int startIdx = Math.max(0, applyTagsMenuScrollRow);
		int endIdx = Math.min(applyTagsTagIds.size(), startIdx + visible);

		if (applyTagsTagIds.isEmpty()) {
			guiGraphics.drawString(this.font, Component.literal("No tags yet"), innerX, listTop + 6, 0xFF8FA0B3, false);
		}

		for (int idx = startIdx; idx < endIdx; idx++) {
			String id = applyTagsTagIds.get(idx);
			if (id == null || id.isBlank()) continue;
			int row = idx - startIdx;
			int rowY = listTop + row * contextRowHeight;
			boolean hovered = mouseX >= menuX && mouseX <= menuX + width && mouseY >= rowY && mouseY <= rowY + contextRowHeight;
			if (hovered) {
				guiGraphics.fill(menuX + 1, rowY, menuX + width - 1, rowY + contextRowHeight, 0x1FFFFFFF);
			}

			String name = com.wwaypoints.client.WwTagRegistry.nameForId(cfg, id);
			name = (name == null || name.isBlank()) ? "(missing tag)" : name;
			boolean on = allSelectionHasTag(id);
			String check = on ? "[x]" : "[ ]";
			guiGraphics.drawString(this.font, Component.literal(check), innerX, rowY + 5, 0xFFE6E6E6, false);

			int rightPad = 6;
			int iconW = 14;
			int iconGap = 4;
			int deleteX = menuX + width - rightPad - iconW;
			int renameX = deleteX - iconGap - iconW;
			int nameX = innerX + 22;
			int nameW = Math.max(0, renameX - iconGap - nameX);

			if (applyTagsRenameTagId != null && applyTagsRenameTagId.equals(id) && applyTagsRenameBox != null && applyTagsRenameBox.visible) {
				applyTagsRenameBox.render(guiGraphics, mouseX, mouseY, delta);
			} else {
				String shown = ellipsizeToWidth(name, nameW);
				guiGraphics.drawString(this.font, Component.literal(shown), nameX, rowY + 5, 0xFFEAEAEA, false);
			}

			renderMiniIconButton(guiGraphics, renameX, rowY + 3, iconW, "R", 0xFFBFC7D0);

			boolean confirm = applyTagsDeleteConfirmTagId != null && applyTagsDeleteConfirmTagId.equals(id);
			renderMiniIconButton(guiGraphics, deleteX, rowY + 3, iconW, confirm ? "!" : "X", confirm ? 0xFFFF7070 : 0xFFBFC7D0);
		}

		if (applyTagsTagIds.size() > visible) {
			int trackX = menuX + width - 4;
			int trackY0 = listTop + 1;
			int trackY1 = listTop + visible * contextRowHeight - 1;
			int trackH = trackY1 - trackY0;
			int thumbH = Math.max(18, (int) Math.round((double) visible / (double) applyTagsTagIds.size() * trackH));
			int maxRow2 = Math.max(1, applyTagsTagIds.size() - visible);
			int thumbY = trackY0 + (int) Math.round((applyTagsMenuScrollRow / (double) maxRow2) * (trackH - thumbH));
			guiGraphics.fill(trackX, trackY0, trackX + 2, trackY1, 0x3FFFFFFF);
			guiGraphics.fill(trackX, thumbY, trackX + 2, thumbY + thumbH, 0xB0FFFFFF);
		}
		guiGraphics.disableScissor();
		guiGraphics.pose().popMatrix();
	}

	private static void renderMiniIconButton(GuiGraphics guiGraphics, int x, int y, int size, String label, int color) {
		if (guiGraphics == null || size <= 0) {
			return;
		}
		guiGraphics.fill(x, y, x + size, y + size, 0x20202020);
		guiGraphics.renderOutline(x, y, size, size, 0x40FFFFFF);
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
		if (mc == null || mc.font == null || label == null) {
			return;
		}
		int tx = x + (size - mc.font.width(label)) / 2;
		int ty = y + (size - mc.font.lineHeight) / 2;
		guiGraphics.drawString(mc.font, net.minecraft.network.chat.Component.literal(label), tx, ty, color, false);
	}

	private boolean handleApplyTagsMenuClick(double mouseX, double mouseY) {
		if (!applyTagsMenuOpen) {
			return false;
		}
		WwConfig cfg = wWaypointsClient.getConfig();
		if (cfg == null) {
			return false;
		}
		layoutApplyTagsWidgets();

		int menuX = applyTagsMenuLeft();
		int menuY = applyTagsMenuTop();
		int width = applyTagsMenuWidth();
		int height = applyTagsMenuHeight();
		if (mouseX < menuX || mouseX > menuX + width || mouseY < menuY || mouseY > menuY + height) {
			return false;
		}

		// Let widgets handle clicks inside the edit boxes.
		if (applyTagsCreateBox != null && applyTagsCreateBox.visible && applyTagsCreateBox.isMouseOver(mouseX, mouseY)) {
			applyTagsDeleteConfirmTagId = null;
			return false;
		}
		if (applyTagsRenameBox != null && applyTagsRenameBox.visible && applyTagsRenameBox.isMouseOver(mouseX, mouseY)) {
			applyTagsDeleteConfirmTagId = null;
			return false;
		}

		int createBtnW = 18;
		int createBtnX0 = menuX + width - contextHpad - createBtnW;
		int createBtnY0 = menuY + contextPad + 2;
		int createBtnY1 = createBtnY0 + Math.max(16, contextRowHeight - 4);
		if (isMouseOverRect(mouseX, mouseY, createBtnX0, createBtnY0, createBtnW, createBtnY1 - createBtnY0)) {
			applyTagsDeleteConfirmTagId = null;
			tryCreateAndApplyTag();
			return true;
		}

		int listTop = menuY + contextPad + contextRowHeight + 6;
		int visible = applyTagsMenuVisibleRows();
		if (mouseY < listTop || mouseY > listTop + visible * contextRowHeight) {
			return true;
		}
		int rowIndex = (int) ((mouseY - listTop) / contextRowHeight);
		int idx = applyTagsMenuScrollRow + rowIndex;
		if (idx < 0 || idx >= applyTagsTagIds.size()) {
			return true;
		}
		String id = applyTagsTagIds.get(idx);
		if (id == null || id.isBlank()) {
			return true;
		}

		int rightPad = 6;
		int iconW = 14;
		int iconGap = 4;
		int deleteX = menuX + width - rightPad - iconW;
		int renameX = deleteX - iconGap - iconW;
		int iconY = listTop + rowIndex * contextRowHeight + 3;

		if (isMouseOverRect(mouseX, mouseY, deleteX, iconY, iconW, iconW)) {
			if (id.equals(applyTagsDeleteConfirmTagId)) {
				deleteCustomTagEverywhere(id);
				return true;
			}
			applyTagsDeleteConfirmTagId = id;
			applyTagsRenameTagId = null;
			if (applyTagsRenameBox != null) {
				applyTagsRenameBox.visible = false;
				applyTagsRenameBox.setFocused(false);
			}
			return true;
		}

		if (isMouseOverRect(mouseX, mouseY, renameX, iconY, iconW, iconW)) {
			applyTagsDeleteConfirmTagId = null;
			applyTagsRenameTagId = id;
			if (applyTagsRenameBox != null) {
				applyTagsRenameBox.setValue(com.wwaypoints.client.WwTagRegistry.nameForId(cfg, id));
				setFocused(applyTagsRenameBox);
				applyTagsRenameBox.setFocused(true);
			}
			return true;
		}

		applyTagsDeleteConfirmTagId = null;
		toggleTagOnSelection(id);
		return true;
	}

	private void tryCreateAndApplyTag() {
		WwConfig cfg = wWaypointsClient.getConfig();
		if (cfg == null || applyTagsCreateBox == null) {
			return;
		}
		String name = applyTagsCreateBox.getValue();
		String id = com.wwaypoints.client.WwTagRegistry.create(cfg, name);
		if (id == null) {
			return;
		}
		wWaypointsClient.saveConfig();
		rebuildTagFilterValuesFromConfig();
		applyTagsTagIds = listCustomTagIds(cfg);
		applyTagsCreateBox.setValue("");

		for (Waypoint wp : applyTagsSelection) {
			if (wp == null) continue;
			if (!wp.hasCustomTagId(id)) {
				wp.addCustomTagId(id);
			}
		}
		markDirty();
		wWaypointsClient.saveWaypoints();
		refreshWaypointsList();
		requestRefresh();
	}

	private void tryCommitRenameTag() {
		WwConfig cfg = wWaypointsClient.getConfig();
		if (cfg == null || applyTagsRenameBox == null || applyTagsRenameTagId == null) {
			return;
		}
		String nextName = applyTagsRenameBox.getValue();
		if (com.wwaypoints.client.WwTagRegistry.rename(cfg, applyTagsRenameTagId, nextName)) {
			wWaypointsClient.saveConfig();
			applyTagsTagIds = listCustomTagIds(cfg);
			applyTagsRenameTagId = null;
			applyTagsRenameBox.visible = false;
			applyTagsRenameBox.setFocused(false);
		}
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
		return false;
	}

	private enum DimensionOption {
		OVERWORLD("Overworld", new ItemStack(Items.GRASS_BLOCK), "minecraft:overworld"),
		NETHER("Nether", new ItemStack(Items.NETHERRACK), "minecraft:the_nether"),
		END("End", new ItemStack(Items.END_STONE), "minecraft:the_end");

		final String label;
		final ItemStack icon;
		final String dimensionId;

		DimensionOption(String label, ItemStack icon, String dimensionId) {
			this.label = label;
			this.icon = icon;
			this.dimensionId = dimensionId;
		}

		Component buttonLabel() {
			// Prefix spaces so the rendered icon doesn't overlap the text.
			return Component.literal("   " + label);
		}

		static DimensionOption fromDimensionId(String id) {
			if ("minecraft:the_nether".equals(id)) return NETHER;
			if ("minecraft:the_end".equals(id)) return END;
			return OVERWORLD;
		}
	}

	private enum MultiAction {
		CLUMP("Clump Waypoints"),
		CONNECT("Connect Waypoints"),
		GROUP("Create Group");

		private final String label;

		MultiAction(String label) {
			this.label = label;
		}
	}

	private static final class ListEntry {
		private final Waypoint waypoint;
		private final String groupId;
		private final int indent;
		private final boolean groupHeader;

		private ListEntry(Waypoint waypoint, String groupId, int indent, boolean groupHeader) {
			this.waypoint = waypoint;
			this.groupId = groupId;
			this.indent = indent;
			this.groupHeader = groupHeader;
		}
	}

	private static final class ContextAction {
		private final String label;
		private final boolean destructive;
		private final Runnable action;

		private ContextAction(String label, boolean destructive, Runnable action) {
			this.label = label;
			this.destructive = destructive;
			this.action = action;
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
			renderGlassySlider(guiGraphics, this.getX(), this.getY(), this.getWidth(), this.getHeight(), this.animValue, defaultValue01, this.getMessage(), this.active, this.isHovered);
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
		private final double defaultValue01;
		private double animValue;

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
			super(x, y, width, height, Component.empty(), 0.0);
			this.getter = getter;
			this.setter = setter;
			this.min = min;
			this.max = max;
			this.step = step <= 0 ? 0.5f : step;
			this.label = label;

			float initial = clamp(getter.get());
			this.value = (initial - this.min) / (this.max - this.min);
			this.animValue = this.value;
			this.defaultValue01 = Float.isFinite(defaultValue) ? ((clamp(defaultValue) - this.min) / Math.max(0.0001f, (this.max - this.min))) : Double.NaN;
			updateMessage();
		}

		@Override
		protected void updateMessage() {
			this.setMessage(label.apply(getRounded()));
		}

		@Override
		protected void applyValue() {
			setter.accept(getRounded());
			updateMessage();
		}

		@Override
		public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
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
			renderGlassySlider(guiGraphics, this.getX(), this.getY(), this.getWidth(), this.getHeight(), this.animValue, defaultValue01, this.getMessage(), this.active, this.isHovered);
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
			float clamped = clamp(getter.get());
			this.value = (clamped - this.min) / (this.max - this.min);
			this.animValue = this.value;
			updateMessage();
		}
	}

	private static void renderGlassySlider(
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
		int bg;
		if (!active) {
			bg = GlassyTheme.CONTROL_BG_DISABLED;
		} else if (hovered) {
			bg = GlassyTheme.CONTROL_BG_HOVER;
		} else {
			bg = GlassyTheme.CONTROL_BG;
		}
		int border;
		if (!active) {
			border = 0x20FFFFFF;
		} else {
			border = hovered ? GlassyTheme.CONTROL_BORDER_HOVER : GlassyTheme.CONTROL_BORDER;
		}
		guiGraphics.fill(x, y, x + w, y + h, bg);
		guiGraphics.renderOutline(x, y, w, h, border);

		int pad = 6;
		int trackH = 3;
		int trackX0 = x + pad;
		int trackX1 = x + w - pad;
		int trackY = y + h - 7;
		int trackBg = active ? 0x30FFFFFF : 0x14FFFFFF;
		guiGraphics.fill(trackX0, trackY, trackX1, trackY + trackH, trackBg);

		if (Double.isFinite(defaultValue01)) {
			int notchX = (int) Math.round(Mth.lerp(Mth.clamp(defaultValue01, 0.0, 1.0), trackX0, trackX1));
			guiGraphics.fill(notchX, trackY - 4, notchX + 1, trackY + trackH + 4, active ? 0x80FFFFFF : 0x40FFFFFF);
		}

		int knobW = 6;
		int knobH = 7;
		int knobMin = trackX0;
		int knobMax = Math.max(knobMin, trackX1 - knobW);
		int knobX = (int) Math.round(Mth.lerp(Mth.clamp(value, 0.0, 1.0), knobMin, knobMax));
		int knobY = trackY - 2;

		int fillX = knobX + knobW / 2;
		if (fillX > trackX0) {
			int fill = active ? GlassyTheme.ACCENT_DIM : 0x204C9AFF;
			guiGraphics.fill(trackX0, trackY, Math.min(fillX, trackX1), trackY + trackH, fill);
		}

		int knob;
		if (!active) {
			knob = 0x40FFFFFF;
		} else if (hovered) {
			knob = 0xFF69B0FF;
		} else {
			knob = GlassyTheme.ACCENT;
		}
		guiGraphics.fill(knobX, knobY, knobX + knobW, knobY + knobH, knob);
		guiGraphics.renderOutline(knobX, knobY, knobW, knobH, active ? 0x80FFFFFF : 0x30FFFFFF);

		if (message != null) {
			int color = active ? GlassyTheme.TEXT : 0xFF6C7A8B;
			var font = Minecraft.getInstance().font;
			guiGraphics.drawCenteredString(font, message, x + w / 2, y + 4, color);
		}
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

}
