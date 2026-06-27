package com.wwaypoints.client.screen;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointStorage;
import com.wwaypoints.client.ModPaths;
import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.LabelCompositions;
import com.wwaypoints.client.label.preset.BuiltInPresets;
import com.wwaypoints.client.label.preset.LabelGlobals;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.UiScale;
import com.wwaypoints.WaypointsClient;
import com.wwaypoints.render.WaypointOverlayLabelRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import java.awt.EventQueue;
import java.awt.FileDialog;
import java.awt.Frame;
import java.awt.GraphicsEnvironment;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.JFileChooser;
import javax.swing.filechooser.FileNameExtensionFilter;

public final class PresetLibraryScreen extends Screen {
	private final PresetLibraryRenderer renderer = new PresetLibraryRenderer(this);
	static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	static final int BASE_PANEL_W = 720;
	static final int BASE_PANEL_H = 520;
	static final int PAD = 12;
	static final int HEADER_H = 24;
	static final int ROW_H = 22;
	static final int MY_PRESET_ROW_H = 74;
	static final int BUTTON_H = 18;
	static final int MY_PRESET_FOOTER_BUTTON_H = 22;
	static final int NAME_FIELD_H = 20;
	static final int PRESET_EXPORT_FORMAT_VERSION = 1;
	static final Identifier EYE_ICON = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/eye_icon.png");
	static final Identifier EYE_CLOSED_ICON = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/eye_closed_icon.png");
	static final Identifier SHARE_ICON = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/share.png");
	static final Identifier IMPORT_ICON = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/import.png");
	static final Identifier IMPORT_DROP_ICON = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/dragndrop.png");
	static final Identifier FOLDER_OPEN_ICON = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/folder_open.png");
	static final Identifier EDIT_ICON = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/pencil2.png");
	static final Identifier COPY_ICON = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/copy.png");
	static final Identifier DELETE_ICON = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/trash16.png");
	static final Identifier GLOBAL_ICON = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/nav_global.png");
	static final Identifier DATA_ICON = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/nav_data.png");

	private enum View {
		MY_PRESETS,
		CREATE_FROM
	}

	final Screen parent;
	final boolean embeddedMode;
	int embeddedX;
	int embeddedY;
	int embeddedW;
	int embeddedH;
	int modalViewportX;
	int modalViewportY;
	int modalViewportW;
	int modalViewportH;
	int panelX;
	int panelY;
	int panelW;
	int panelH;
	int listX;
	int listY;
	int listW;
	int listH;
	int contentTop;
	View activeView = View.MY_PRESETS;
	float screenScale = 1.0f;
	EditBox renameBox;
	EditBox createNameBox;
	EditBox duplicateNameBox;
	String editingPresetId;
	String draggingPresetId;
	int dragStartIndex = -1;
	int dragTargetIndex = -1;
	double dragStartY;
	double dragCurrentY;
	boolean dragMoved;
	double myPresetsScroll;
	final Map<String, Double> myPresetAnimatedRows = new HashMap<>();
	final Map<String, List<AbstractWidget>> myPresetRowWidgets = new HashMap<>();
	boolean draggingMyPresetScrollbar;
	double myPresetScrollbarGrabOffset;
	String lastMyPresetNameClickId;
	long lastMyPresetNameClickMs;
	LabelPreset deleteModalPreset;
	PresetDeleteConfirmScreen.AffectCounts deleteModalCounts = new PresetDeleteConfirmScreen.AffectCounts(0, 0);
	List<LabelPreset> deleteModalReplacements = List.of();
	LabelPreset deleteModalReplacement;
	boolean deleteModalShowImpact;
	boolean deleteModalDropdownOpen;
	long deleteModalOpenedAtMs;
	long deleteModalDropdownOpenedAtMs;
	long deleteModalDropdownClosedAtMs;
	double deleteModalDropdownScroll;
	boolean createModalOpen;
	long createModalOpenedAtMs;
	LabelPreset duplicateModalPreset;
	String duplicateNameDraft = "";
	String duplicateValidationError = "";
	long duplicateModalOpenedAtMs;
	boolean importModalOpen;
	long importModalOpenedAtMs;
	int renderMouseX;
	int renderMouseY;
	BuiltInPresets.Definition selectedBuiltIn;
	String presetNameDraft = "";
	boolean presetNameUserModified;
	boolean suppressPresetNameResponder;
	String validationError = "";
	String statusMessage = "";
	int statusColor = UiTheme.TEXT_MUTED;
	long statusMessageUntilMs;
	final Waypoint createPreviewWaypoint = new Waypoint(
		"preset_create_preview", BlockPos.ZERO, "w", 0x4CAEFF, "minecraft:grass_block", false, Waypoint.Type.NORMAL
	);
	static volatile Path lastNativeDialogDir;
	List<BuiltInPresets.Definition> builtInRows = List.of();
	List<LabelPreset> myRows = List.of();
	final long screenOpenAnimStartMs = System.currentTimeMillis();

	public PresetLibraryScreen(Screen parent) {
		this(parent, false);
	}

	public PresetLibraryScreen(Screen parent, boolean embeddedMode) {
		super(Component.literal("Presets"));
		this.parent = parent;
		this.embeddedMode = embeddedMode;
	}

	net.minecraft.client.gui.Font uiFont() {
		return this.font;
	}

	Minecraft minecraftClient() {
		return this.minecraft;
	}

	public void initEmbedded(int x, int y, int w, int h) {
		initEmbedded(x, y, w, h, x, y, w, h);
	}

	public void initEmbedded(int x, int y, int w, int h, int modalX, int modalY, int modalW, int modalH) {
		this.embeddedX = x;
		this.embeddedY = y;
		this.embeddedW = Math.max(320, w);
		this.embeddedH = Math.max(260, h);
		this.modalViewportX = modalX;
		this.modalViewportY = modalY;
		this.modalViewportW = Math.max(320, modalW);
		this.modalViewportH = Math.max(260, modalH);
		this.init();
	}

	@Override
	protected void init() {
		this.clearWidgets();
		myPresetRowWidgets.clear();
		renameBox = null;
		duplicateNameBox = null;
		LabelPresetStore.ensureLoaded();

		if (embeddedMode) {
			screenScale = 1.0f;
			this.width = embeddedW;
			this.height = embeddedH;
			panelX = embeddedX;
			panelY = embeddedY;
			panelW = embeddedW;
			panelH = embeddedH;
			if (modalViewportW <= 0 || modalViewportH <= 0) {
				modalViewportX = panelX;
				modalViewportY = panelY;
				modalViewportW = panelW;
				modalViewportH = panelH;
			}
		} else {
			Minecraft mc = Minecraft.getInstance();
			ModConfig cfg = WaypointsClient.getConfig();
			float baseScale = UiScale.menuScaleFactor(mc, cfg);
			int actualW = mc.getWindow().getGuiScaledWidth();
			int actualH = mc.getWindow().getGuiScaledHeight();
			final float targetW = 760.0F;
			final float targetH = 560.0F;
			float fitScale = Math.min(1.0F, Math.min(actualW / targetW, actualH / targetH));
			screenScale = Mth.clamp(Math.min(baseScale, fitScale), 0.25F, baseScale);
			double actualGuiScale = mc.getWindow().getGuiScale();
			if (actualGuiScale > 0.0) {
				int effectivePx = Math.max(1, (int)Math.floor(screenScale * actualGuiScale));
				float snappedScale = (float)(effectivePx / actualGuiScale);
				if (snappedScale <= screenScale) {
					screenScale = snappedScale;
				}
			}
			this.width = Math.max(1, Math.round(actualW / screenScale));
			this.height = Math.max(1, Math.round(actualH / screenScale));

			panelW = Math.min(BASE_PANEL_W, Math.max(560, this.width - 56));
			panelH = Math.min(BASE_PANEL_H, Math.max(320, this.height - 56));
			panelX = (this.width - panelW) / 2;
			panelY = (this.height - panelH) / 2;
		}
		listX = panelX + PAD;
		listW = panelW - PAD * 2;
		contentTop = panelY + HEADER_H + PAD;
		listY = contentTop;
		listH = panelH - HEADER_H - PAD * 3 - BUTTON_H - 8;
		rebuildRows();
		myPresetsScroll = UiListViewport.clampPixelScroll(myPresetsScroll, myPresetMaxScroll());

		if (activeView == View.MY_PRESETS) {
			int totalPresets = myRows.size();
			int visiblePresetCount = PresetDeletionService.visiblePresetCount(myRows);
			int rowsTop = myPresetRowsTop();
			int rowsBottom = myPresetRowsBottom();
			MyPresetRowLayout layout = myPresetRowLayout();
			int renameW = Math.max(80, layout.nameRight() - layout.nameX());
			for (int i = 0; i < myRows.size(); i++) {
				LabelPreset preset = myRows.get(i);
				int rowY = myPresetRowTop(i);
				if (rowY + MY_PRESET_ROW_H < rowsTop || rowY > rowsBottom) continue;
				LabelPreset captured = preset;
				if (preset != null && preset.id != null && preset.id.equals(editingPresetId)) {
					String renameValue = preset.name != null ? preset.name : "";
					int inlineRenameW = Math.min(renameW, Math.max(Math.min(118, renameW), this.font.width(renameValue) + 34));
					renameBox = new EditBox(this.font, layout.nameX() - 4, rowY + (MY_PRESET_ROW_H - NAME_FIELD_H) / 2, inlineRenameW, NAME_FIELD_H, Component.literal("Preset name"));
					renameBox.setMaxLength(64);
					renameBox.setBordered(true);
					renameBox.setValue(renameValue);
					renameBox.setCursorPosition(renameBox.getValue().length());
					renameBox.setHighlightPos(renameBox.getCursorPosition());
					addRenderableWidget(renameBox);
					this.setFocused(renameBox);
					renameBox.setFocused(true);
				}
				PresetActionButton edit = new PresetActionButton(
					layout.editX(), rowY + (MY_PRESET_ROW_H - 28) / 2, layout.editW(), 28,
					Component.literal("Edit"),
					EDIT_ICON,
					() -> {
						commitInlineRename();
						if (captured != null && captured.id != null && parent instanceof PresetLibraryParent refreshable) {
							refreshable.openPresetForEditing(captured.id);
						}
					},
					false
				);
				registerMyPresetRowWidget(captured, edit);
				addRenderableWidget(edit);
				PresetActionButton share = new PresetActionButton(
					layout.shareX(), rowY + (MY_PRESET_ROW_H - 28) / 2, layout.shareW(), 28,
					Component.literal("Share"),
					SHARE_ICON,
					() -> sharePreset(captured),
					false
				);
				share.active = captured != null && captured.id != null;
				registerMyPresetRowWidget(captured, share);
				addRenderableWidget(share);
				PresetActionButton del = new PresetActionButton(
					layout.deleteX(), rowY + (MY_PRESET_ROW_H - 28) / 2, layout.deleteW(), 28,
					Component.literal("Delete"),
					DELETE_ICON,
					() -> openDeleteConfirmation(captured),
					true
				);
				del.active = totalPresets > 1;
				registerMyPresetRowWidget(captured, del);
				addRenderableWidget(del);
				UiTextureButton visible = new UiTextureButton(
					layout.visibilityX(), rowY + (MY_PRESET_ROW_H - 28) / 2, layout.visibilityW(), 28,
					Component.literal(captured != null && captured.visibleInLists ? "Hide preset" : "Show preset"),
					() -> captured != null && captured.visibleInLists ? EYE_ICON : EYE_CLOSED_ICON,
					14,
					7,
					() -> {
						if (captured != null && captured.id != null) {
							boolean visibleInLists = !captured.visibleInLists;
							if (LabelPresetStore.setVisibleInLists(captured.id, visibleInLists)) {
								captured.visibleInLists = visibleInLists;
							}
						}
					}
				);
				visible.active = !(captured != null && captured.visibleInLists && visiblePresetCount <= 1);
				registerMyPresetRowWidget(captured, visible);
				addRenderableWidget(visible);
				PresetActionButton copy = new PresetActionButton(
					layout.copyX(), rowY + (MY_PRESET_ROW_H - 28) / 2, layout.copyW(), 28,
					Component.literal("Copy"),
					COPY_ICON,
					() -> openDuplicateModal(captured),
					false
				);
				copy.active = captured != null && captured.id != null;
				registerMyPresetRowWidget(captured, copy);
				addRenderableWidget(copy);
			}
			addRenderableWidget(new RenderCallbackWidget(panelX, panelY + HEADER_H, panelW, panelH - HEADER_H,
				(graphics, mouseX, mouseY, delta) -> renderer.renderMyPresetReservedZoneCovers(graphics)));
		}

		initFooterButtons();
		if (createModalOpen) {
			addRenderableWidget(new RenderCallbackWidget(panelX, panelY, panelW, panelH,
				(graphics, mouseX, mouseY, delta) -> renderer.renderCreateFromView(graphics, renderMouseX, renderMouseY)));
			initCreateFromNameField();
		}
		if (duplicateModalPreset != null) {
			addRenderableWidget(new RenderCallbackWidget(panelX, panelY, panelW, panelH,
				(graphics, mouseX, mouseY, delta) -> renderer.renderDuplicatePresetModal(graphics, renderMouseX, renderMouseY)));
			initDuplicateNameField();
		}
		if (importModalOpen) {
			addRenderableWidget(new RenderCallbackWidget(panelX, panelY, panelW, panelH,
				(graphics, mouseX, mouseY, delta) -> renderer.renderImportModal(graphics, renderMouseX, renderMouseY)));
		}
	}

	public interface PresetLibraryParent {
		void onPresetLibraryClosed();

		default void openPresetForEditing(String presetId) {
			onPresetLibraryClosed();
		}
	}

	public boolean hasOpenModal() {
		return createModalOpen || duplicateModalPreset != null || importModalOpen || deleteModalPreset != null;
	}

	private void rebuildRows() {
		myRows = LabelPresetStore.myPresets();
		builtInRows = new ArrayList<>(BuiltInPresets.all());
	}

	private void registerMyPresetRowWidget(LabelPreset preset, AbstractWidget widget) {
		if (preset == null || preset.id == null || widget == null) return;
		myPresetRowWidgets.computeIfAbsent(preset.id, id -> new ArrayList<>()).add(widget);
	}

	MyPresetRowLayout myPresetRowLayout() {
		int rowX = listX + 8;
		int rowW = Math.max(1, listW - 16);
		int actionGap = 10;
		int deleteW = 78;
		int shareW = 76;
		int editW = 76;
		int copyW = 76;
		int visibilityW = 28;
		int actionRight = rowX + rowW - 14;
		int deleteX = actionRight - deleteW;
		int shareX = deleteX - actionGap - shareW;
		int editX = shareX - actionGap - editW;
		int copyX = editX - actionGap - copyW;
		int visibilityX = copyX - actionGap - visibilityW;
		int previewSize = 60;
		int previewX = rowX + 44;
		int dragX = rowX + 18;
		int nameX = previewX + previewSize + 16;
		int nameRight = visibilityX - 18;
		return new MyPresetRowLayout(
			rowX, rowW, dragX, previewX, previewSize, nameX, nameRight,
			visibilityX, visibilityW, copyX, copyW, editX, editW, shareX, shareW, deleteX, deleteW
		);
	}

	private void initCreateFromNameField() {
		int fieldW = createNameFieldW();
		int fieldX = createNameFieldX(fieldW);
		int fieldY = createNameFieldY();
		if ((presetNameDraft == null || presetNameDraft.isBlank()) && selectedBuiltIn != null) {
			presetNameDraft = LabelPresetStore.suggestedNameForBuiltIn(selectedBuiltIn.builtInId());
			presetNameUserModified = false;
		}
		createNameBox = new CreateNameEditBox(this.font, fieldX, fieldY, fieldW, NAME_FIELD_H, Component.literal("Preset name"));
		createNameBox.setMaxLength(32);
		createNameBox.setBordered(true);
		createNameBox.setValue(presetNameDraft != null ? presetNameDraft : "");
		createNameBox.setCursorPosition(createNameBox.getValue().length());
		createNameBox.setHighlightPos(createNameBox.getCursorPosition());
		createNameBox.setResponder(v -> {
			presetNameDraft = v != null ? v : "";
			if (!suppressPresetNameResponder) {
				presetNameUserModified = true;
			}
			validationError = "";
		});
		addRenderableWidget(createNameBox);
	}

	private void initDuplicateNameField() {
		int fieldW = duplicateNameFieldW();
		int fieldX = duplicateNameFieldX(fieldW);
		int fieldY = duplicateNameFieldY();
		duplicateNameBox = new DuplicateNameEditBox(this.font, fieldX, fieldY, fieldW, NAME_FIELD_H, Component.literal("Preset name"));
		duplicateNameBox.setMaxLength(32);
		duplicateNameBox.setBordered(true);
		duplicateNameBox.setValue(duplicateNameDraft != null ? duplicateNameDraft : "");
		duplicateNameBox.setCursorPosition(duplicateNameBox.getValue().length());
		duplicateNameBox.setHighlightPos(duplicateNameBox.getCursorPosition());
		duplicateNameBox.setResponder(v -> {
			duplicateNameDraft = v != null ? v : "";
			duplicateValidationError = "";
		});
		addRenderableWidget(duplicateNameBox);
		this.setFocused(duplicateNameBox);
		duplicateNameBox.setFocused(true);
	}

	private void initFooterButtons() {
		int doneW = 80;
		if (activeView == View.MY_PRESETS) {
			int y = panelY + panelH - PAD - MY_PRESET_FOOTER_BUTTON_H;
			int importW = 88;
			int createW = 104;
			int gap = 7;
			int doneX = panelX + panelW - PAD - doneW;
			int createX = doneX - gap - createW;
			int importX = createX - gap - importW;
			addRenderableWidget(new PresetActionButton(importX, y, importW, MY_PRESET_FOOTER_BUTTON_H, Component.literal("Import"), IMPORT_ICON, this::openImportModal, false));
			addRenderableWidget(new UiButton(createX, y, createW, MY_PRESET_FOOTER_BUTTON_H, Component.literal("Create New"), this::openCreateFrom, true, UiButton.Style.PRIMARY));
			addRenderableWidget(new UiButton(doneX, y, doneW, MY_PRESET_FOOTER_BUTTON_H, Component.literal("Done"), this::closeToParent, true));
		}
	}

	private void openCreateFrom() {
		commitInlineRename();
		selectedBuiltIn = builtInRows.isEmpty() ? null : builtInRows.get(0);
		presetNameDraft = selectedBuiltIn != null ? LabelPresetStore.suggestedNameForBuiltIn(selectedBuiltIn.builtInId()) : "";
		presetNameUserModified = false;
		validationError = "";
		createModalOpen = true;
		createModalOpenedAtMs = System.currentTimeMillis();
		this.init();
	}

	private void cancelCreateFlow() {
		selectedBuiltIn = null;
		presetNameDraft = "";
		presetNameUserModified = false;
		validationError = "";
		createModalOpen = false;
		createModalOpenedAtMs = 0L;
		this.init();
	}

	private void openDuplicateModal(LabelPreset preset) {
		if (preset == null || preset.id == null) return;
		commitInlineRename();
		duplicateModalPreset = preset;
		duplicateNameDraft = LabelPresetStore.suggestedCopyName(preset);
		duplicateValidationError = "";
		duplicateModalOpenedAtMs = System.currentTimeMillis();
		this.init();
	}

	private void closeDuplicateModal() {
		duplicateModalPreset = null;
		duplicateNameDraft = "";
		duplicateValidationError = "";
		duplicateModalOpenedAtMs = 0L;
		this.init();
	}

	private void openImportModal() {
		commitInlineRename();
		importModalOpen = true;
		importModalOpenedAtMs = System.currentTimeMillis();
		this.init();
	}

	private void closeImportModal() {
		importModalOpen = false;
		importModalOpenedAtMs = 0L;
		this.init();
	}

	private void setCreateNameDraft(String value) {
		presetNameDraft = value != null ? value : "";
		if (createNameBox != null) {
			suppressPresetNameResponder = true;
			createNameBox.setValue(presetNameDraft);
			createNameBox.setCursorPosition(createNameBox.getValue().length());
			createNameBox.setHighlightPos(createNameBox.getCursorPosition());
			suppressPresetNameResponder = false;
		}
	}

	private void confirmDuplicatePreset() {
		if (duplicateModalPreset == null || duplicateModalPreset.id == null) return;
		String name = duplicateNameBox != null ? duplicateNameBox.getValue() : duplicateNameDraft;
		name = LabelPresetStore.normalizePresetName(name);
		if (!LabelPresetStore.isValidPresetName(name)) {
			duplicateValidationError = "Name is required.";
			if (duplicateNameBox != null) {
				duplicateNameBox.setFocused(true);
				setFocused(duplicateNameBox);
			}
			return;
		}
		LabelPreset source = duplicateModalPreset;
		LabelPreset created = LabelPresetStore.duplicatePreset(source.id, name);
		if (created == null || created.id == null) {
			duplicateValidationError = "Preset could not be copied.";
			return;
		}
		duplicateModalPreset = null;
		duplicateNameDraft = "";
		duplicateValidationError = "";
		duplicateModalOpenedAtMs = 0L;
		statusMessage = "Copied " + LabelPresetStore.displayName(created);
		statusColor = UiTheme.TEXT;
		statusMessageUntilMs = System.currentTimeMillis() + 2200L;
		if (parent instanceof PresetLibraryParent refreshable) {
			refreshable.onPresetLibraryClosed();
		}
		rebuildRows();
		this.init();
	}

	private void closeToParent() {
		commitInlineRename();
		if (parent instanceof PresetLibraryParent refreshable) {
			refreshable.onPresetLibraryClosed();
		}
		if (embeddedMode) {
			return;
		}
		if (this.minecraft != null) this.minecraft.setScreen(parent);
	}

	private void confirmCreatePreset() {
		String name = createNameBox != null ? createNameBox.getValue() : presetNameDraft;
		name = LabelPresetStore.normalizePresetName(name);
		if (!LabelPresetStore.isValidPresetName(name)) {
			validationError = "Name is required.";
			if (createNameBox != null) {
				createNameBox.setFocused(true);
				setFocused(createNameBox);
			}
			return;
		}
		if (selectedBuiltIn == null) {
			validationError = "Choose a starting preset.";
			return;
		}
		LabelPreset created = LabelPresetStore.createFromBuiltIn(selectedBuiltIn.builtInId(), name);
		if (created == null || created.id == null) {
			validationError = "Preset could not be created.";
			return;
		}
		createModalOpen = false;
		presetNameDraft = "";
		presetNameUserModified = false;
		selectedBuiltIn = null;
		statusMessage = "Created " + LabelPresetStore.displayName(created);
		statusColor = UiTheme.TEXT;
		statusMessageUntilMs = System.currentTimeMillis() + 2200L;
		if (parent instanceof PresetLibraryParent refreshable) {
			refreshable.onPresetLibraryClosed();
		}
		rebuildRows();
		this.init();
	}

	int createNameFieldW() {
		return Math.min(410, Math.max(260, createModalW() - 144));
	}

	int createNameFieldX(int fieldW) {
		return createModalX() + 24;
	}

	int createNameFieldY() {
		return createModalY() + 78;
	}

	int createModalW() {
		int basisW = embeddedMode ? modalViewportW : panelW;
		return Math.min(620, basisW - 80);
	}

	int createModalH() {
		int basisH = embeddedMode ? modalViewportH : panelH;
		return Math.min(360, basisH - 88);
	}

	int createModalX() {
		return (embeddedMode ? modalViewportX : panelX) + ((embeddedMode ? modalViewportW : panelW) - createModalW()) / 2;
	}

	int createModalY() {
		return (embeddedMode ? modalViewportY : panelY) + ((embeddedMode ? modalViewportH : panelH) - createModalH()) / 2;
	}

	int createCardTop() {
		return createNameFieldY() + NAME_FIELD_H + 26;
	}

	int createDetailsY() {
		return createModalY() + createModalH() - 104;
	}

	int duplicateNameFieldW() {
		return Math.min(300, Math.max(180, duplicateModalW() - 92));
	}

	int duplicateNameFieldX(int fieldW) {
		return duplicateModalX() + 24;
	}

	int duplicateNameFieldY() {
		return duplicateModalY() + 76;
	}

	int duplicateModalW() {
		int basisW = embeddedMode ? modalViewportW : panelW;
		return Math.min(360, Math.max(280, basisW - 96));
	}

	int duplicateModalH() {
		int basisH = embeddedMode ? modalViewportH : panelH;
		return Math.min(176, Math.max(154, basisH - 96));
	}

	int duplicateModalX() {
		return (embeddedMode ? modalViewportX : panelX) + ((embeddedMode ? modalViewportW : panelW) - duplicateModalW()) / 2;
	}

	int duplicateModalY() {
		return (embeddedMode ? modalViewportY : panelY) + ((embeddedMode ? modalViewportH : panelH) - duplicateModalH()) / 2;
	}

	int importModalW() {
		int basisW = embeddedMode ? modalViewportW : panelW;
		return Math.min(300, Math.max(236, basisW - 96));
	}

	int importModalH() {
		int basisH = embeddedMode ? modalViewportH : panelH;
		return Math.min(248, Math.max(210, basisH - 96));
	}

	int importModalX() {
		return (embeddedMode ? modalViewportX : panelX) + ((embeddedMode ? modalViewportW : panelW) - importModalW()) / 2;
	}

	int importModalY() {
		return (embeddedMode ? modalViewportY : panelY) + ((embeddedMode ? modalViewportH : panelH) - importModalH()) / 2;
	}

	private void openDeleteConfirmation(LabelPreset preset) {
		if (preset == null) return;
		List<LabelPreset> replacements = PresetDeletionService.replacementPresetsFor(preset);
		PresetDeleteConfirmScreen.AffectCounts counts = PresetDeletionService.countAffectedWaypoints(preset);
		boolean hasSavedReferences = counts != null && counts.total() > 0;
		boolean modified = !PresetDeletionService.presetMatchesOrigin(preset);
		if (!hasSavedReferences && !modified) {
			commitInlineRename();
			PresetDeletionService.applyDeletion(preset, null);
			rebuildRows();
			this.init();
			return;
		}
		if (hasSavedReferences && replacements.isEmpty()) {
			WaypointsClient.toast("At least one other label preset is required.");
			return;
		}
		deleteModalPreset = preset;
		deleteModalCounts = counts != null ? counts : new PresetDeleteConfirmScreen.AffectCounts(0, 0);
		deleteModalReplacements = replacements;
		deleteModalReplacement = replacements.isEmpty() ? null : replacements.get(0);
		deleteModalShowImpact = hasSavedReferences;
		deleteModalDropdownOpen = false;
		deleteModalOpenedAtMs = System.currentTimeMillis();
		deleteModalDropdownOpenedAtMs = 0L;
		deleteModalDropdownClosedAtMs = 0L;
		deleteModalDropdownScroll = 0.0;
		commitInlineRename();
	}

	private void closeDeleteModal() {
		deleteModalPreset = null;
		deleteModalCounts = new PresetDeleteConfirmScreen.AffectCounts(0, 0);
		deleteModalReplacements = List.of();
		deleteModalReplacement = null;
		deleteModalShowImpact = false;
		deleteModalDropdownOpen = false;
		deleteModalOpenedAtMs = 0L;
		deleteModalDropdownOpenedAtMs = 0L;
		deleteModalDropdownClosedAtMs = 0L;
		deleteModalDropdownScroll = 0.0;
	}

	private void confirmDeleteModal() {
		if (deleteModalPreset == null) return;
		LabelPreset preset = deleteModalPreset;
		LabelPreset replacement = deleteModalShowImpact ? deleteModalReplacement : null;
		if (deleteModalShowImpact && replacement == null) return;
		closeDeleteModal();
		PresetDeletionService.applyDeletion(preset, replacement);
		rebuildRows();
		this.init();
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
		int mx = (int)Math.round(mouseX / screenScale);
		int my = (int)Math.round(mouseY / screenScale);
		renderMouseX = mx;
		renderMouseY = my;
		boolean modalActive = deleteModalPreset != null || createModalOpen || duplicateModalPreset != null || importModalOpen;
		int bgMx = modalActive ? -100000 : mx;
		int bgMy = modalActive ? -100000 : my;
		if (embeddedMode) {
			g.fill(panelX, panelY, panelX + panelW, panelY + panelH, 0x70101010);
			g.renderOutline(panelX, panelY, panelW, panelH, UiTheme.PANEL_BORDER);
			g.fill(panelX, panelY, panelX + panelW, panelY + HEADER_H, UiTheme.PANEL_HEADER_BG);
			g.drawCenteredString(this.font, Component.literal(renderer.titleText()), panelX + panelW / 2, panelY + 5, UiTheme.TEXT);
			renderer.renderMyPresetsView(g, bgMx, bgMy);
			updateMyPresetRowWidgetPositions();
			renderer.renderStatus(g);
			super.render(g, bgMx, bgMy, delta);
			renderer.renderDeletePresetModal(g, mx, my);
			return;
		}
		g.pose().pushMatrix();
		g.pose().scale(screenScale, screenScale);
		g.fill(0, 0, this.width, this.height, UiTheme.OVERLAY_DIM);
		boolean openPosePushed = false;
		if (UiAnimations.all()) {
			UiAnimations.OpenProfile openProfile = UiAnimations.allOpenProfile();
			float openT = UiAnimations.progress(screenOpenAnimStartMs, openProfile.durationMs());
			if (openT < 1.0F) {
				float e = UiAnimations.ease(openT, openProfile.curve());
				float scale = openProfile.startScale() + (1.0F - openProfile.startScale()) * e + openProfile.overshoot() * (float)Math.sin(e * Math.PI);
				float settleY = (1.0F - e) * openProfile.slideUpPx();
				float cx = panelX + panelW / 2.0F;
				float cy = panelY + panelH / 2.0F;
				g.pose().pushMatrix();
				g.pose().translate(cx, cy + settleY);
				g.pose().scale(scale, scale);
				g.pose().translate(-cx, -cy);
				openPosePushed = true;
			}
		}
		g.fill(panelX - 8, panelY - 8, panelX + panelW + 8, panelY + panelH + 8, 0xE80B0D10);
		g.renderOutline(panelX - 8, panelY - 8, panelW + 16, panelH + 16, 0x80606A75);
		g.fill(panelX, panelY, panelX + panelW, panelY + panelH, 0x70101010);
		g.renderOutline(panelX, panelY, panelW, panelH, UiTheme.PANEL_BORDER);
		g.fill(panelX, panelY, panelX + panelW, panelY + HEADER_H, UiTheme.PANEL_HEADER_BG);
		g.drawCenteredString(this.font, Component.literal(renderer.titleText()), panelX + panelW / 2, panelY + 5, UiTheme.TEXT);
		if (activeView == View.MY_PRESETS) {
			renderer.renderMyPresetsView(g, bgMx, bgMy);
			updateMyPresetRowWidgetPositions();
		}
		renderer.renderStatus(g);

		super.render(g, bgMx, bgMy, delta);
		renderer.renderDeletePresetModal(g, mx, my);
		if (openPosePushed) {
			g.pose().popMatrix();
		}
		g.pose().popMatrix();
	}

	boolean hasActiveStatus() {
		return statusMessage != null && !statusMessage.isBlank() && System.currentTimeMillis() <= statusMessageUntilMs;
	}

	int myPresetFooterTextY() {
		return panelY + panelH - PAD - MY_PRESET_FOOTER_BUTTON_H - 15;
	}

	private BuiltInPresets.Definition builtInAt(double mouseX, double mouseY) {
		if (builtInRows.isEmpty()) return null;
		int count = builtInRows.size();
		int gap = 12;
		int cardTop = createCardTop();
		int detailsH = 58;
		int detailsY = createDetailsY();
		int availableW = createModalW() - 48;
		int cardW = Math.max(104, Math.min(132, (availableW - gap * (count - 1)) / count));
		int totalW = cardW * count + gap * (count - 1);
		int cardX = createModalX() + (createModalW() - totalW) / 2;
		int cardH = Math.max(110, Math.min(150, detailsY - cardTop - 26));
		for (int i = 0; i < builtInRows.size(); i++) {
			int x = cardX + i * (cardW + gap);
			if (mouseX >= x && mouseX <= x + cardW && mouseY >= cardTop && mouseY <= cardTop + cardH) {
				return builtInRows.get(i);
			}
		}
		return null;
	}

	private int myPresetNameIndexAt(double mouseX, double mouseY) {
		if (mouseY < myPresetRowsTop() || mouseY > myPresetRowsBottom()) return -1;
		MyPresetRowLayout layout = myPresetRowLayout();
		if (mouseX < layout.nameX() - 8 || mouseX > layout.nameRight() + 8) return -1;
		for (int i = 0; i < myRows.size(); i++) {
			LabelPreset preset = myRows.get(i);
			int visualIndex = visualMyPresetIndex(i, preset);
			int targetY = myPresetRowTop(visualIndex);
			int rowY = (int)Math.round(myPresetAnimatedRows.getOrDefault(preset != null && preset.id != null ? preset.id : "", (double)targetY));
			if (mouseY >= rowY && mouseY <= rowY + MY_PRESET_ROW_H - 4) {
				return i;
			}
		}
		return -1;
	}

	private int myPresetDragHandleIndexAt(double mouseX, double mouseY) {
		if (mouseY < myPresetRowsTop() || mouseY > myPresetRowsBottom()) return -1;
		MyPresetRowLayout layout = myPresetRowLayout();
		int handleRight = layout.previewX() + layout.previewSize() + 8;
		if (mouseX < layout.rowX() || mouseX > handleRight) return -1;
		for (int i = 0; i < myRows.size(); i++) {
			LabelPreset preset = myRows.get(i);
			int visualIndex = visualMyPresetIndex(i, preset);
			int targetY = myPresetRowTop(visualIndex);
			int rowY = (int)Math.round(myPresetAnimatedRows.getOrDefault(preset != null && preset.id != null ? preset.id : "", (double)targetY));
			if (mouseY >= rowY && mouseY <= rowY + MY_PRESET_ROW_H - 4) {
				return i;
			}
		}
		return -1;
	}

	int myPresetRowTop(int index) {
		return myPresetRowsTop() + index * MY_PRESET_ROW_H - (int)Math.round(myPresetsScroll);
	}

	int visualMyPresetIndex(int index, LabelPreset preset) {
		if (!dragMoved || draggingPresetId == null || dragStartIndex < 0 || dragTargetIndex < 0) {
			return index;
		}
		if (preset != null && draggingPresetId.equals(preset.id)) {
			return dragTargetIndex;
		}
		if (dragTargetIndex > dragStartIndex && index > dragStartIndex && index <= dragTargetIndex) {
			return index - 1;
		}
		if (dragTargetIndex < dragStartIndex && index >= dragTargetIndex && index < dragStartIndex) {
			return index + 1;
		}
		return index;
	}

	int myPresetRowsTop() {
		return panelY + HEADER_H + 42;
	}

	int myPresetRowsBottom() {
		return panelY + panelH - PAD - MY_PRESET_FOOTER_BUTTON_H - 30;
	}

	double myPresetMaxScroll() {
		int viewportH = Math.max(1, myPresetRowsBottom() - myPresetRowsTop());
		int contentH = Math.max(0, myRows.size() * MY_PRESET_ROW_H);
		return Math.max(0, contentH - viewportH);
	}

	double animatedMyPresetRowY(LabelPreset preset, int targetY) {
		if (preset == null || preset.id == null) {
			return targetY;
		}
		if (!UiAnimations.enabled()) {
			myPresetAnimatedRows.put(preset.id, (double)targetY);
			return targetY;
		}
		double current = myPresetAnimatedRows.getOrDefault(preset.id, (double)targetY);
		double alpha = 0.14;
		double next = current + ((double)targetY - current) * alpha;
		if (Math.abs(next - targetY) < 0.35) {
			next = targetY;
		}
		myPresetAnimatedRows.put(preset.id, next);
		return next;
	}

	void pruneMyPresetAnimations() {
		Set<String> ids = new HashSet<>();
		for (LabelPreset preset : myRows) {
			if (preset != null && preset.id != null) ids.add(preset.id);
		}
		myPresetAnimatedRows.keySet().removeIf(id -> !ids.contains(id));
	}

	void renderMyPresetScrollbar(GuiGraphics g, int rowsTop, int rowsBottom) {
		double maxScroll = myPresetMaxScroll();
		if (maxScroll <= 0.5) return;
		int trackX = myPresetScrollbarTrackX();
		int trackY = rowsTop;
		int trackH = myPresetScrollbarTrackH();
		int thumbH = myPresetScrollbarThumbH();
		int thumbY = myPresetScrollbarThumbY();
		g.fill(trackX, trackY, trackX + 4, trackY + trackH, 0x301D232A);
		g.fill(trackX, thumbY, trackX + 4, thumbY + thumbH, draggingMyPresetScrollbar ? 0xFFE5EDF7 : 0xAA7A8490);
	}

	int myPresetScrollbarTrackX() {
		return panelX + panelW - PAD - 6;
	}

	int myPresetScrollbarTrackH() {
		return Math.max(24, myPresetRowsBottom() - myPresetRowsTop());
	}

	int myPresetScrollbarThumbH() {
		int trackH = myPresetScrollbarTrackH();
		int contentH = Math.max(1, myRows.size() * MY_PRESET_ROW_H);
		UiListViewport.ScrollbarThumb thumb = UiListViewport.scrollbarThumb(0, trackH, trackH, contentH, myPresetsScroll, 24);
		return thumb != null ? thumb.height() : trackH;
	}

	int myPresetScrollbarThumbY() {
		int trackY = myPresetRowsTop();
		int trackH = myPresetScrollbarTrackH();
		int contentH = Math.max(1, myRows.size() * MY_PRESET_ROW_H);
		UiListViewport.ScrollbarThumb thumb = UiListViewport.scrollbarThumb(trackY, trackH, trackH, contentH, myPresetsScroll, 24);
		return thumb != null ? thumb.y() : trackY;
	}

	private void scrollMyPresetsToThumb(double thumbY) {
		double maxScroll = myPresetMaxScroll();
		if (maxScroll <= 0.5) return;
		int trackY = myPresetRowsTop();
		int trackH = myPresetScrollbarTrackH();
		int thumbH = myPresetScrollbarThumbH();
		myPresetsScroll = UiListViewport.scrollForScrollbarThumb(thumbY, trackY, trackH, thumbH, maxScroll);
	}

	private void updateMyPresetRowWidgetPositions() {
		if (activeView != View.MY_PRESETS || myPresetRowWidgets.isEmpty()) return;
		int rowsTop = myPresetRowsTop();
		int rowsBottom = myPresetRowsBottom();
		for (int i = 0; i < myRows.size(); i++) {
			LabelPreset preset = myRows.get(i);
			if (preset == null || preset.id == null) continue;
			List<AbstractWidget> widgets = myPresetRowWidgets.get(preset.id);
			if (widgets == null || widgets.isEmpty()) continue;
			boolean dragging = preset.id.equals(draggingPresetId) && dragMoved;
			int visualIndex = visualMyPresetIndex(i, preset);
			int targetY = myPresetRowTop(visualIndex);
			int rowY = (int)Math.round(animatedMyPresetRowY(preset, targetY));
			boolean intersectsViewport = !dragging && rowY + MY_PRESET_ROW_H - 4 > rowsTop && rowY < rowsBottom;
			for (AbstractWidget widget : widgets) {
				if (widget == null) continue;
				widget.visible = intersectsViewport;
				if (!intersectsViewport) continue;
				widget.setY(rowY + (MY_PRESET_ROW_H - widget.getHeight()) / 2);
				if (widget instanceof PresetActionButton actionButton) {
					actionButton.setVerticalClip(rowsTop, rowsBottom);
				} else if (widget instanceof UiTextureButton textureButton) {
					textureButton.setVerticalClip(rowsTop, rowsBottom);
				}
			}
		}
	}

	void renderMyPresetDragPreview(GuiGraphics g, int mouseY, int nameW) {
		if (draggingPresetId == null || !dragMoved) return;
		MyPresetRowLayout layout = myPresetRowLayout();
		int rowX = layout.rowX();
		int rowW = layout.rowW();
		int targetY = myPresetRowTop(Math.max(0, dragTargetIndex));
		g.fill(rowX + 4, targetY - 2, rowX + rowW - 4, targetY + 1, UiTheme.ACCENT);
		LabelPreset dragging = null;
		for (LabelPreset preset : myRows) {
			if (preset != null && draggingPresetId.equals(preset.id)) {
				dragging = preset;
				break;
			}
		}
		if (dragging == null) return;
		int y = (int)Math.round(dragCurrentY - MY_PRESET_ROW_H / 2.0);
		y = Math.max(myPresetRowTop(0), Math.min(panelY + panelH - PAD - BUTTON_H - 30 - MY_PRESET_ROW_H, y));
		g.fill(rowX, y, rowX + rowW, y + MY_PRESET_ROW_H - 4, UiTheme.ROW_SELECTED_BG);
		g.renderOutline(rowX, y, rowW, MY_PRESET_ROW_H - 4, UiTheme.ACCENT);
		String label = LabelPresetStore.displayNameWithState(dragging);
		if (this.font.width(label) > nameW) {
			label = this.font.plainSubstrByWidth(label, nameW - this.font.width("...")) + "...";
		}
		if (nameW > 0) {
			g.drawString(this.font, Component.literal(label), layout.nameX(), y + (MY_PRESET_ROW_H - this.font.lineHeight) / 2 - 1, UiTheme.TEXT, false);
		}
	}

	private boolean handleDeleteModalClick(double mouseX, double mouseY, int button) {
		if (button != 0 || deleteModalPreset == null) return true;
		int modalW = deleteModalW();
		int modalH = deleteModalH();
		int x = deleteModalX();
		int y = deleteModalY();
		int closeX = x + modalW - 27;
		int closeY = y + 16;
		if (mouseX >= closeX - 8 && mouseX <= closeX + 18 && mouseY >= closeY - 8 && mouseY <= closeY + 18) {
			closeDeleteModal();
			return true;
		}
		int dropdownX = x + 18;
		int dropdownY = y + 170;
		int dropdownW = modalW - 36;
		int dropdownH = 46;
		boolean dropdownActive = deleteModalShowImpact && !deleteModalReplacements.isEmpty();
		if (deleteModalDropdownOpen && dropdownActive) {
			int rowH = 46;
			int visible = Math.min(4, deleteModalReplacements.size());
			int menuY = dropdownY + dropdownH + 3;
			if (mouseX >= dropdownX && mouseX <= dropdownX + dropdownW && mouseY >= menuY && mouseY <= menuY + visible * rowH) {
				int idx = (int)((mouseY - menuY + deleteModalDropdownScroll) / rowH);
				if (idx >= 0 && idx < deleteModalReplacements.size()) {
					deleteModalReplacement = deleteModalReplacements.get(idx);
				}
				closeDeleteModalDropdown();
				return true;
			}
		}
		if (dropdownActive && mouseX >= dropdownX && mouseX <= dropdownX + dropdownW && mouseY >= dropdownY && mouseY <= dropdownY + dropdownH) {
			if (deleteModalDropdownOpen) {
				closeDeleteModalDropdown();
			} else {
				deleteModalDropdownOpen = true;
				deleteModalDropdownOpenedAtMs = System.currentTimeMillis();
				deleteModalDropdownClosedAtMs = 0L;
				deleteModalDropdownScroll = 0.0;
			}
			return true;
		}
		closeDeleteModalDropdown();
		int buttonY = y + modalH - 42;
		int deleteX = x + 18;
		int deleteW = 146;
		int cancelW = 102;
		int cancelX = x + modalW - 18 - cancelW;
		if (mouseY >= buttonY && mouseY <= buttonY + 28) {
			if (mouseX >= deleteX && mouseX <= deleteX + deleteW) {
				confirmDeleteModal();
				return true;
			}
			if (mouseX >= cancelX && mouseX <= cancelX + cancelW) {
				closeDeleteModal();
				return true;
			}
		}
		return true;
	}

	private boolean handleCreateModalClick(net.minecraft.client.input.MouseButtonEvent scaled, boolean doubleClick) {
		if (scaled == null || !createModalOpen) return false;
		if (scaled.button() != 0) return true;
		double mouseX = scaled.x();
		double mouseY = scaled.y();
		int modalW = createModalW();
		int modalH = createModalH();
		int x = createModalX();
		int y = createModalY();
		int closeX = x + modalW - 27;
		int closeY = y + 16;
		if (mouseX >= closeX - 8 && mouseX <= closeX + 18 && mouseY >= closeY - 8 && mouseY <= closeY + 18) {
			cancelCreateFlow();
			return true;
		}
		int buttonY = y + modalH - 34;
		int createW = 80;
		int cancelW = 80;
		int gap = 8;
		int createX = x + modalW - 24 - createW;
		int cancelX = createX - gap - cancelW;
		if (mouseY >= buttonY && mouseY <= buttonY + 22) {
			if (mouseX >= cancelX && mouseX <= cancelX + cancelW) {
				cancelCreateFlow();
				return true;
			}
			if (mouseX >= createX && mouseX <= createX + createW) {
				confirmCreatePreset();
				return true;
			}
		}
		if (createNameBox != null && createNameBox.isMouseOver(mouseX, mouseY)) {
			return super.mouseClicked(scaled, doubleClick);
		}
		if (createNameBox != null && createNameBox.isFocused()) {
			createNameBox.setFocused(false);
			if (this.getFocused() == createNameBox) {
				this.setFocused(null);
			}
		}
		BuiltInPresets.Definition clicked = builtInAt(mouseX, mouseY);
		if (clicked != null) {
			selectedBuiltIn = clicked;
			presetNameUserModified = false;
			setCreateNameDraft(LabelPresetStore.suggestedNameForBuiltIn(clicked.builtInId()));
			return true;
		}
		return true;
	}

	private boolean handleDuplicateModalClick(net.minecraft.client.input.MouseButtonEvent scaled, boolean doubleClick) {
		if (scaled == null || duplicateModalPreset == null) return false;
		if (scaled.button() != 0) return true;
		double mouseX = scaled.x();
		double mouseY = scaled.y();
		int modalW = duplicateModalW();
		int modalH = duplicateModalH();
		int x = duplicateModalX();
		int y = duplicateModalY();
		int closeX = x + modalW - 27;
		int closeY = y + 16;
		if (mouseX >= closeX - 8 && mouseX <= closeX + 18 && mouseY >= closeY - 8 && mouseY <= closeY + 18) {
			closeDuplicateModal();
			return true;
		}
		int buttonY = y + modalH - 36;
		int copyW = 82;
		int cancelW = 82;
		int gap = 8;
		int copyX = x + modalW - 24 - copyW;
		int cancelX = copyX - gap - cancelW;
		if (mouseY >= buttonY && mouseY <= buttonY + 24) {
			if (mouseX >= cancelX && mouseX <= cancelX + cancelW) {
				closeDuplicateModal();
				return true;
			}
			if (mouseX >= copyX && mouseX <= copyX + copyW) {
				confirmDuplicatePreset();
				return true;
			}
		}
		if (duplicateNameBox != null && duplicateNameBox.isMouseOver(mouseX, mouseY)) {
			return super.mouseClicked(scaled, doubleClick);
		}
		if (duplicateNameBox != null && duplicateNameBox.isFocused()) {
			duplicateNameBox.setFocused(false);
			if (this.getFocused() == duplicateNameBox) {
				this.setFocused(null);
			}
		}
		return true;
	}

	private boolean handleImportModalClick(double mouseX, double mouseY, int button) {
		if (button != 0 || !importModalOpen) return true;
		int modalW = importModalW();
		int modalH = importModalH();
		int x = importModalX();
		int y = importModalY();
		int closeX = x + modalW - 27;
		int closeY = y + 16;
		if (mouseX >= closeX - 8 && mouseX <= closeX + 18 && mouseY >= closeY - 8 && mouseY <= closeY + 18) {
			closeImportModal();
			return true;
		}
		int dropY = y + 46;
		int dropH = Math.max(118, modalH - 96);
		int openW = 118;
		int openH = 22;
		int openX = x + modalW / 2 - openW / 2;
		int openY = dropY + dropH - openH - 22;
		if (mouseX >= openX && mouseX <= openX + openW && mouseY >= openY && mouseY <= openY + openH) {
			browseImportPreset();
			return true;
		}
		int cancelW = 82;
		int cancelH = 24;
		int cancelX = x + modalW - 18 - cancelW;
		int cancelY = y + modalH - 34;
		if (mouseX >= cancelX && mouseX <= cancelX + cancelW && mouseY >= cancelY && mouseY <= cancelY + cancelH) {
			closeImportModal();
			return true;
		}
		return true;
	}

	void closeDeleteModalDropdown() {
		if (!deleteModalDropdownOpen) return;
		deleteModalDropdownOpen = false;
		deleteModalDropdownClosedAtMs = System.currentTimeMillis();
	}

	int deleteModalW() {
		return Math.min(356, panelW - 96);
	}

	int deleteModalH() {
		return deleteModalShowImpact ? 292 : 152;
	}

	int deleteModalX() {
		return (embeddedMode ? modalViewportX : panelX) + ((embeddedMode ? modalViewportW : panelW) - deleteModalW()) / 2;
	}

	int deleteModalY() {
		return (embeddedMode ? modalViewportY : panelY) + ((embeddedMode ? modalViewportH : panelH) - deleteModalH()) / 2;
	}

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		if (event == null) {
			return false;
		}
		net.minecraft.client.input.MouseButtonEvent scaled = new net.minecraft.client.input.MouseButtonEvent(event.x() / screenScale, event.y() / screenScale, event.buttonInfo());
		if (deleteModalPreset != null) {
			return handleDeleteModalClick(scaled.x(), scaled.y(), scaled.button());
		}
		if (createModalOpen) {
			return handleCreateModalClick(scaled, doubleClick);
		}
		if (duplicateModalPreset != null) {
			return handleDuplicateModalClick(scaled, doubleClick);
		}
		if (importModalOpen) {
			return handleImportModalClick(scaled.x(), scaled.y(), scaled.button());
		}
		if (scaled.button() == 0 && renameBox != null && editingPresetId != null) {
			if (renameBox.isMouseOver(scaled.x(), scaled.y())) {
				return super.mouseClicked(scaled, doubleClick);
			}
			commitInlineRename();
		}
		if (scaled.button() == 0 && activeView == View.MY_PRESETS && myPresetMaxScroll() > 0.5
			&& scaled.x() >= myPresetScrollbarTrackX() - 5 && scaled.x() <= myPresetScrollbarTrackX() + 9
			&& scaled.y() >= myPresetRowsTop() && scaled.y() <= myPresetRowsBottom()) {
			int thumbY = myPresetScrollbarThumbY();
			int thumbH = myPresetScrollbarThumbH();
			if (scaled.y() >= thumbY && scaled.y() <= thumbY + thumbH) {
				myPresetScrollbarGrabOffset = scaled.y() - thumbY;
			} else {
				myPresetScrollbarGrabOffset = thumbH / 2.0;
				scrollMyPresetsToThumb(scaled.y() - myPresetScrollbarGrabOffset);
				this.init();
			}
			draggingMyPresetScrollbar = true;
			draggingPresetId = null;
			dragMoved = false;
			return true;
		}
		if (scaled.button() == 0 && activeView == View.MY_PRESETS) {
			int idx = myPresetNameIndexAt(scaled.x(), scaled.y());
			if (idx >= 0 && idx < myRows.size()) {
				LabelPreset p = myRows.get(idx);
				long now = System.currentTimeMillis();
				boolean timedDoubleClick = p != null && p.id != null && p.id.equals(lastMyPresetNameClickId) && now - lastMyPresetNameClickMs <= 450L;
				lastMyPresetNameClickId = p != null ? p.id : null;
				lastMyPresetNameClickMs = now;
				if (doubleClick || timedDoubleClick) {
					beginInlineRename(p);
					return true;
				}
				draggingPresetId = p != null ? p.id : null;
				dragStartIndex = idx;
				dragTargetIndex = idx;
				dragStartY = scaled.y();
				dragCurrentY = scaled.y();
				dragMoved = false;
				return true;
			}
			idx = myPresetDragHandleIndexAt(scaled.x(), scaled.y());
			if (idx >= 0 && idx < myRows.size()) {
				LabelPreset p = myRows.get(idx);
				draggingPresetId = p != null ? p.id : null;
				dragStartIndex = idx;
				dragTargetIndex = idx;
				dragStartY = scaled.y();
				dragCurrentY = scaled.y();
				dragMoved = false;
				return true;
			}
		}
		return super.mouseClicked(scaled, doubleClick);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
		double mx = mouseX / screenScale;
		double my = mouseY / screenScale;
		if (deleteModalPreset != null) {
			if (deleteModalDropdownOpen) {
				int modalW = deleteModalW();
				int x = deleteModalX();
				int y = deleteModalY();
				int dropdownX = x + 18;
				int dropdownY = y + 170;
				int dropdownW = modalW - 36;
				int dropdownH = 46;
				int rowH = 46;
				int menuY = dropdownY + dropdownH + 3;
				int menuH = Math.min(4, deleteModalReplacements.size()) * rowH;
				if (mx >= dropdownX && mx <= dropdownX + dropdownW && my >= menuY && my <= menuY + menuH) {
					int maxScroll = Math.max(0, deleteModalReplacements.size() * rowH - menuH);
					deleteModalDropdownScroll = UiListViewport.scrollPixelsByWheel(deleteModalDropdownScroll, deltaY, 24.0, maxScroll);
				}
			}
			return true;
		}
		if (createModalOpen) {
			return true;
		}
		if (duplicateModalPreset != null) {
			return true;
		}
		if (importModalOpen) {
			return true;
		}
		if (activeView == View.MY_PRESETS && mx >= panelX && mx <= panelX + panelW && my >= myPresetRowsTop() && my <= myPresetRowsBottom()) {
			double maxScroll = myPresetMaxScroll();
			if (maxScroll > 0.5) {
				myPresetsScroll = UiListViewport.scrollPixelsByWheel(myPresetsScroll, deltaY, 28.0, maxScroll);
				draggingPresetId = null;
				dragMoved = false;
				this.init();
				return true;
			}
		}
		return super.mouseScrolled(mx, my, deltaX, deltaY);
	}

	private void beginInlineRename(LabelPreset preset) {
		if (preset == null || preset.id == null) return;
		draggingPresetId = null;
		editingPresetId = preset.id;
		this.init();
	}

	private void commitInlineRename() {
		if (editingPresetId == null || renameBox == null) {
			editingPresetId = null;
			renameBox = null;
			return;
		}
		String value = renameBox.getValue() != null ? renameBox.getValue().trim() : "";
		String id = editingPresetId;
		editingPresetId = null;
		renameBox = null;
		if (!value.isEmpty()) {
			LabelPresetStore.renamePreset(id, value);
		}
		this.init();
	}

	private void cancelInlineRename() {
		editingPresetId = null;
		renameBox = null;
		this.init();
	}

	@Override
	public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
		if (event == null) {
			return false;
		}
		net.minecraft.client.input.MouseButtonEvent scaled = new net.minecraft.client.input.MouseButtonEvent(event.x() / screenScale, event.y() / screenScale, event.buttonInfo());
		if (deleteModalPreset != null) {
			return true;
		}
		if (createModalOpen) {
			if (createNameBox != null && this.getFocused() == createNameBox) {
				return super.mouseReleased(scaled);
			}
			return true;
		}
		if (duplicateModalPreset != null) {
			if (duplicateNameBox != null && this.getFocused() == duplicateNameBox) {
				return super.mouseReleased(scaled);
			}
			return true;
		}
		if (importModalOpen) {
			return true;
		}
		if (scaled.button() == 0 && draggingMyPresetScrollbar) {
			draggingMyPresetScrollbar = false;
			return true;
		}
		if (scaled.button() == 0 && draggingPresetId != null) {
			if (dragMoved && dragTargetIndex >= 0) {
				LabelPresetStore.movePreset(draggingPresetId, dragTargetIndex);
			}
			draggingPresetId = null;
			dragStartIndex = -1;
			dragTargetIndex = -1;
			dragMoved = false;
			this.init();
			return true;
		}
		return super.mouseReleased(scaled);
	}

	@Override
	public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dragX, double dragY) {
		if (event == null) return false;
		net.minecraft.client.input.MouseButtonEvent scaled = new net.minecraft.client.input.MouseButtonEvent(event.x() / screenScale, event.y() / screenScale, event.buttonInfo());
		if (deleteModalPreset != null) {
			return true;
		}
		if (createModalOpen) {
			if (createNameBox != null && this.getFocused() == createNameBox) {
				return super.mouseDragged(scaled, dragX / screenScale, dragY / screenScale);
			}
			return true;
		}
		if (duplicateModalPreset != null) {
			if (duplicateNameBox != null && this.getFocused() == duplicateNameBox) {
				return super.mouseDragged(scaled, dragX / screenScale, dragY / screenScale);
			}
			return true;
		}
		if (importModalOpen) {
			return true;
		}
		if (renameBox != null && editingPresetId != null && this.getFocused() == renameBox) {
			return super.mouseDragged(scaled, dragX / screenScale, dragY / screenScale);
		}
		if (scaled.button() == 0 && draggingMyPresetScrollbar) {
			scrollMyPresetsToThumb(scaled.y() - myPresetScrollbarGrabOffset);
			this.init();
			return true;
		}
		if (scaled.button() == 0 && activeView == View.MY_PRESETS && draggingPresetId != null) {
			dragCurrentY = scaled.y();
			if (Math.abs(dragCurrentY - dragStartY) > 3.0) {
				dragMoved = true;
			}
			boolean scrolled = autoScrollMyPresetsDuringDrag(dragCurrentY);
			int idx = (int)Math.floor((dragCurrentY - myPresetRowTop(0) + MY_PRESET_ROW_H / 2.0) / MY_PRESET_ROW_H);
			dragTargetIndex = Math.max(0, Math.min(Math.max(0, myRows.size() - 1), idx));
			if (scrolled) {
				this.init();
			}
			return true;
		}
		return super.mouseDragged(scaled, dragX / screenScale, dragY / screenScale);
	}

	private boolean autoScrollMyPresetsDuringDrag(double y) {
		double maxScroll = myPresetMaxScroll();
		if (!dragMoved || maxScroll <= 0.5) return false;
		int top = myPresetRowsTop();
		int bottom = myPresetRowsBottom();
		int edge = 38;
		double delta = 0.0;
		if (y < top + edge) {
			delta = -Math.max(4.0, (top + edge - y) * 0.32);
		} else if (y > bottom - edge) {
			delta = Math.max(4.0, (y - (bottom - edge)) * 0.32);
		}
		if (Math.abs(delta) < 0.01) return false;
		double before = myPresetsScroll;
		myPresetsScroll = UiListViewport.clampPixelScroll(myPresetsScroll + delta, maxScroll);
		return Math.abs(myPresetsScroll - before) > 0.01;
	}

	@Override
	public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
		if (event != null && deleteModalPreset != null) {
			if (event.key() == 256) {
				if (deleteModalDropdownOpen) {
					closeDeleteModalDropdown();
				} else {
					closeDeleteModal();
				}
				return true;
			}
			return true;
		}
		if (event != null && createModalOpen) {
			if (event.key() == 257 || event.key() == 335) {
				confirmCreatePreset();
				return true;
			}
			if (event.key() == 256) {
				cancelCreateFlow();
				return true;
			}
		}
		if (event != null && duplicateModalPreset != null) {
			if (event.key() == 257 || event.key() == 335) {
				confirmDuplicatePreset();
				return true;
			}
			if (event.key() == 256) {
				closeDuplicateModal();
				return true;
			}
		}
		if (event != null && importModalOpen) {
			if (event.key() == 256) {
				closeImportModal();
				return true;
			}
			return true;
		}
		if (event != null && editingPresetId != null) {
			if (event.key() == 257 || event.key() == 335) {
				commitInlineRename();
				return true;
			}
			if (event.key() == 256) {
				cancelInlineRename();
				return true;
			}
		}
		if (embeddedMode && event != null && event.key() == 256) {
			return false;
		}
		return super.keyPressed(event);
	}

	private void sharePreset(LabelPreset preset) {
		if (preset == null || this.minecraft == null) return;
		String json = PresetImportExportService.buildPresetExportJson(preset);
		String defaultFile = PresetImportExportService.defaultPresetExportFileName(preset);
		setStatus("Opening save dialog...", UiTheme.TEXT_MUTED);
		Minecraft mc = this.minecraft;
		new Thread(() -> {
			PresetImportExportService.syncLastNativeDialogDirFromConfig();
			Path chosen = PresetImportExportService.openPresetFileDialog("Share Preset", PresetImportExportService.SAVE, defaultFile);
			mc.execute(() -> {
				if (chosen == null) {
					setStatus("Share canceled.", UiTheme.TEXT_MUTED);
					return;
				}
				Path out = ExportFileUtil.ensureExtension(chosen, ".wpreset");
				PresetImportExportService.persistLastImportExportDir(out);
				try {
					Path parentDir = out.toAbsolutePath().getParent();
					if (parentDir != null) {
						Files.createDirectories(parentDir);
					}
					Files.writeString(out, json != null ? json : "");
					setStatus("Saved: " + out.getFileName(), 0xFF8FE88F);
				} catch (Exception ignored) {
					setStatus("Preset save failed.", 0xFFFF8A8A);
				}
			});
		}, "wwaypoints-preset-share-dialog").start();
	}

	private void browseImportPreset() {
		if (this.minecraft == null) return;
		setStatus("Opening import dialog...", UiTheme.TEXT_MUTED);
		Minecraft mc = this.minecraft;
		new Thread(() -> {
			PresetImportExportService.syncLastNativeDialogDirFromConfig();
			Path chosen = PresetImportExportService.openPresetFileDialog("Import Preset", PresetImportExportService.LOAD, "");
			mc.execute(() -> {
				if (chosen == null) {
					setStatus("Import canceled.", UiTheme.TEXT_MUTED);
					return;
				}
				importPresetPath(chosen);
			});
		}, "wwaypoints-preset-import-dialog").start();
	}

	private void importPresetPath(Path path) {
		if (path == null) {
			setStatus("Import canceled.", UiTheme.TEXT_MUTED);
			return;
		}
		if (!Files.isRegularFile(path) || !ExportFileUtil.hasExtension(path.getFileName().toString(), ".wpreset")) {
			setStatus("Drop a .wpreset file to import.", 0xFFFFC36A);
			return;
		}
		PresetImportExportService.persistLastImportExportDir(path);
		try {
			LabelPreset imported = PresetImportExportService.importPresetFile(path);
			if (imported == null) {
				setStatus("Preset import failed.", 0xFFFF8A8A);
				return;
			}
			setStatus("Imported: " + imported.name, 0xFF8FE88F);
			importModalOpen = false;
			importModalOpenedAtMs = 0L;
			rebuildRows();
			this.init();
		} catch (Exception ignored) {
			setStatus("Preset import failed.", 0xFFFF8A8A);
		}
	}

	@Override
	public void onFilesDrop(List<Path> paths) {
		if (paths == null || paths.isEmpty()) {
			if (!importModalOpen) {
				openImportModal();
			}
			setStatus("Drop a .wpreset file to import.", 0xFFFFC36A);
			return;
		}
		for (Path path : paths) {
			if (path != null && Files.isRegularFile(path) && ExportFileUtil.hasExtension(path.getFileName().toString(), ".wpreset")) {
				if (!importModalOpen) {
					importModalOpen = true;
					importModalOpenedAtMs = System.currentTimeMillis();
				}
				importPresetPath(path);
				return;
			}
		}
		if (!importModalOpen) {
			openImportModal();
		}
		setStatus("Drop a .wpreset file to import.", 0xFFFFC36A);
	}

	private void setStatus(String message, int color) {
		this.statusMessage = message != null ? message : "";
		this.statusColor = color;
		this.statusMessageUntilMs = System.currentTimeMillis() + 4000L;
	}

	private final class CreateNameEditBox extends EditBox {
		private CreateNameEditBox(net.minecraft.client.gui.Font font, int x, int y, int width, int height, Component message) {
			super(font, x, y, width, height, message);
		}

		@Override
		public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
			if (!createModalOpen) {
				super.renderWidget(g, mouseX, mouseY, partialTick);
				return;
			}
			float modalT = PresetLibraryRenderer.smoothAnimationProgress(createModalOpenedAtMs, 170L);
			float scale = 0.96F + 0.04F * modalT;
			int cx = createModalX() + createModalW() / 2;
			int cy = createModalY() + createModalH() / 2;
			g.pose().pushMatrix();
			g.pose().translate(cx, cy);
			g.pose().scale(scale, scale);
			g.pose().translate(-cx, -cy);
			super.renderWidget(g, mouseX, mouseY, partialTick);
			g.pose().popMatrix();
		}
	}

	private final class DuplicateNameEditBox extends EditBox {
		private DuplicateNameEditBox(net.minecraft.client.gui.Font font, int x, int y, int width, int height, Component message) {
			super(font, x, y, width, height, message);
		}

		@Override
		public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
			if (duplicateModalPreset == null) {
				super.renderWidget(g, mouseX, mouseY, partialTick);
				return;
			}
			float modalT = PresetLibraryRenderer.smoothAnimationProgress(duplicateModalOpenedAtMs, 170L);
			float scale = 0.96F + 0.04F * modalT;
			int cx = duplicateModalX() + duplicateModalW() / 2;
			int cy = duplicateModalY() + duplicateModalH() / 2;
			g.pose().pushMatrix();
			g.pose().translate(cx, cy);
			g.pose().scale(scale, scale);
			g.pose().translate(-cx, -cy);
			super.renderWidget(g, mouseX, mouseY, partialTick);
			g.pose().popMatrix();
		}
	}

	@Override
	public boolean isPauseScreen() {
		return true;
	}

	@Override
	public void onClose() {
		closeToParent();
	}
}
