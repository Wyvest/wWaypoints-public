package com.wwaypoints.client.screen;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointStorage;
import com.wwaypoints.client.WwPaths;
import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.LabelCompositions;
import com.wwaypoints.client.label.preset.BuiltInPresets;
import com.wwaypoints.client.label.preset.LabelGlobals;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import com.wwaypoints.client.WwConfig;
import com.wwaypoints.client.WwUiScale;
import com.wwaypoints.wWaypointsClient;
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
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.JFileChooser;
import javax.swing.filechooser.FileNameExtensionFilter;

public final class PresetLibraryScreen extends Screen {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final int BASE_PANEL_W = 720;
	private static final int BASE_PANEL_H = 520;
	private static final int PAD = 12;
	private static final int HEADER_H = 24;
	private static final int ROW_H = 22;
	private static final int MY_PRESET_ROW_H = 74;
	private static final int BUTTON_H = 18;
	private static final int MY_PRESET_FOOTER_BUTTON_H = 22;
	private static final int NAME_FIELD_H = 20;
	private static final int PRESET_EXPORT_FORMAT_VERSION = 1;
	private static final Identifier EYE_ICON = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/eye_icon.png");
	private static final Identifier EYE_CLOSED_ICON = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/eye_closed_icon.png");
	private static final Identifier SHARE_ICON = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/share.png");
	private static final Identifier IMPORT_ICON = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/import.png");
	private static final Identifier IMPORT_DROP_ICON = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/dragndrop.png");
	private static final Identifier FOLDER_OPEN_ICON = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/folder_open.png");
	private static final Identifier EDIT_ICON = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/pencil2.png");
	private static final Identifier DELETE_ICON = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/trash16.png");
	private static final Identifier GLOBAL_ICON = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/nav_global.png");
	private static final Identifier DATA_ICON = Identifier.fromNamespaceAndPath("wwaypoints", "textures/gui/icons/nav_data.png");

	private enum View {
		MY_PRESETS,
		CREATE_FROM
	}

	private final Screen parent;
	private final boolean embeddedMode;
	private int embeddedX;
	private int embeddedY;
	private int embeddedW;
	private int embeddedH;
	private int modalViewportX;
	private int modalViewportY;
	private int modalViewportW;
	private int modalViewportH;
	private int panelX;
	private int panelY;
	private int panelW;
	private int panelH;
	private int listX;
	private int listY;
	private int listW;
	private int listH;
	private int contentTop;
	private View activeView = View.MY_PRESETS;
	private float screenScale = 1.0f;
	private EditBox renameBox;
	private EditBox createNameBox;
	private String editingPresetId;
	private String draggingPresetId;
	private int dragStartIndex = -1;
	private int dragTargetIndex = -1;
	private double dragStartY;
	private double dragCurrentY;
	private boolean dragMoved;
	private double myPresetsScroll;
	private final Map<String, Double> myPresetAnimatedRows = new HashMap<>();
	private final Map<String, List<AbstractWidget>> myPresetRowWidgets = new HashMap<>();
	private boolean draggingMyPresetScrollbar;
	private double myPresetScrollbarGrabOffset;
	private String lastMyPresetNameClickId;
	private long lastMyPresetNameClickMs;
	private LabelPreset deleteModalPreset;
	private PresetDeleteConfirmScreen.AffectCounts deleteModalCounts = new PresetDeleteConfirmScreen.AffectCounts(0, 0);
	private List<LabelPreset> deleteModalReplacements = List.of();
	private LabelPreset deleteModalReplacement;
	private boolean deleteModalShowImpact;
	private boolean deleteModalDropdownOpen;
	private long deleteModalOpenedAtMs;
	private long deleteModalDropdownOpenedAtMs;
	private long deleteModalDropdownClosedAtMs;
	private double deleteModalDropdownScroll;
	private boolean createModalOpen;
	private long createModalOpenedAtMs;
	private boolean importModalOpen;
	private long importModalOpenedAtMs;
	private int renderMouseX;
	private int renderMouseY;
	private BuiltInPresets.Definition selectedBuiltIn;
	private String presetNameDraft = "";
	private boolean presetNameUserModified;
	private boolean suppressPresetNameResponder;
	private String validationError = "";
	private String statusMessage = "";
	private int statusColor = GlassyTheme.TEXT_MUTED;
	private long statusMessageUntilMs;
	private final Waypoint createPreviewWaypoint = new Waypoint(
		"preset_create_preview", BlockPos.ZERO, "w", 0x4CAEFF, "minecraft:grass_block", false, Waypoint.Type.NORMAL
	);
	private static volatile Path lastNativeDialogDir;
	private List<BuiltInPresets.Definition> builtInRows = List.of();
	private List<LabelPreset> myRows = List.of();
	private final long screenOpenAnimStartMs = System.currentTimeMillis();

	public PresetLibraryScreen(Screen parent) {
		this(parent, false);
	}

	public PresetLibraryScreen(Screen parent, boolean embeddedMode) {
		super(Component.literal("Presets"));
		this.parent = parent;
		this.embeddedMode = embeddedMode;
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
			WwConfig cfg = wWaypointsClient.getConfig();
			float baseScale = WwUiScale.menuScaleFactor(mc, cfg);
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
		myPresetsScroll = Mth.clamp(myPresetsScroll, 0.0, myPresetMaxScroll());

		if (activeView == View.MY_PRESETS) {
			int totalPresets = myRows.size();
			int visiblePresetCount = visiblePresetCount(myRows);
			int rowsTop = myPresetRowsTop();
			int rowsBottom = myPresetRowsBottom();
			MyPresetRowLayout layout = myPresetRowLayout();
			int renameW = Math.max(80, layout.nameRight - layout.nameX);
			for (int i = 0; i < myRows.size(); i++) {
				LabelPreset preset = myRows.get(i);
				int rowY = myPresetRowTop(i);
				if (rowY + MY_PRESET_ROW_H < rowsTop || rowY > rowsBottom) continue;
				LabelPreset captured = preset;
				if (preset != null && preset.id != null && preset.id.equals(editingPresetId)) {
					String renameValue = preset.name != null ? preset.name : "";
					int inlineRenameW = Math.min(renameW, Math.max(Math.min(118, renameW), this.font.width(renameValue) + 34));
					renameBox = new EditBox(this.font, layout.nameX - 4, rowY + (MY_PRESET_ROW_H - NAME_FIELD_H) / 2, inlineRenameW, NAME_FIELD_H, Component.literal("Preset name"));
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
					layout.editX, rowY + (MY_PRESET_ROW_H - 28) / 2, layout.editW, 28,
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
					layout.shareX, rowY + (MY_PRESET_ROW_H - 28) / 2, layout.shareW, 28,
					Component.literal("Share"),
					SHARE_ICON,
					() -> sharePreset(captured),
					false
				);
				share.active = captured != null && captured.id != null;
				registerMyPresetRowWidget(captured, share);
				addRenderableWidget(share);
				PresetActionButton del = new PresetActionButton(
					layout.deleteX, rowY + (MY_PRESET_ROW_H - 28) / 2, layout.deleteW, 28,
					Component.literal("Delete"),
					DELETE_ICON,
					() -> openDeleteConfirmation(captured),
					true
				);
				del.active = totalPresets > 1;
				registerMyPresetRowWidget(captured, del);
				addRenderableWidget(del);
				GlassyTextureButton visible = new GlassyTextureButton(
					layout.visibilityX, rowY + (MY_PRESET_ROW_H - 28) / 2, layout.visibilityW, 28,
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
			}
			addRenderableWidget(new MyPresetViewportCover());
		}

		initFooterButtons();
		if (createModalOpen) {
			addRenderableWidget(new CreateFromModalCover());
			initCreateFromNameField();
		}
		if (importModalOpen) {
			addRenderableWidget(new ImportModalCover());
		}
	}

	public interface PresetLibraryParent {
		void onPresetLibraryClosed();

		default void openPresetForEditing(String presetId) {
			onPresetLibraryClosed();
		}
	}

	public boolean hasOpenModal() {
		return createModalOpen || importModalOpen || deleteModalPreset != null;
	}

	private void rebuildRows() {
		myRows = LabelPresetStore.myPresets();
		builtInRows = new ArrayList<>(BuiltInPresets.all());
	}

	private void registerMyPresetRowWidget(LabelPreset preset, AbstractWidget widget) {
		if (preset == null || preset.id == null || widget == null) return;
		myPresetRowWidgets.computeIfAbsent(preset.id, id -> new ArrayList<>()).add(widget);
	}

	private MyPresetRowLayout myPresetRowLayout() {
		int rowX = listX + 8;
		int rowW = Math.max(1, listW - 16);
		int actionGap = 10;
		int deleteW = 78;
		int shareW = 76;
		int editW = 76;
		int visibilityW = 48;
		int actionRight = rowX + rowW - 14;
		int deleteX = actionRight - deleteW;
		int shareX = deleteX - actionGap - shareW;
		int editX = shareX - actionGap - editW;
		int visibilityX = editX - actionGap - visibilityW;
		int previewSize = 60;
		int previewX = rowX + 44;
		int dragX = rowX + 18;
		int nameX = previewX + previewSize + 16;
		int nameRight = visibilityX - 18;
		return new MyPresetRowLayout(
			rowX, rowW, dragX, previewX, previewSize, nameX, nameRight,
			visibilityX, visibilityW, editX, editW, shareX, shareW, deleteX, deleteW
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
			addRenderableWidget(new GlassyButton(createX, y, createW, MY_PRESET_FOOTER_BUTTON_H, Component.literal("Create New"), this::openCreateFrom, true, GlassyButton.Style.PRIMARY));
			addRenderableWidget(new GlassyButton(doneX, y, doneW, MY_PRESET_FOOTER_BUTTON_H, Component.literal("Done"), this::closeToParent, true));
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
		statusColor = GlassyTheme.TEXT;
		statusMessageUntilMs = System.currentTimeMillis() + 2200L;
		if (parent instanceof PresetLibraryParent refreshable) {
			refreshable.onPresetLibraryClosed();
		}
		rebuildRows();
		this.init();
	}

	private int createNameFieldW() {
		return Math.min(410, Math.max(260, createModalW() - 144));
	}

	private int createNameFieldX(int fieldW) {
		return createModalX() + 24;
	}

	private int createNameFieldY() {
		return createModalY() + 78;
	}

	private int createModalW() {
		int basisW = embeddedMode ? modalViewportW : panelW;
		return Math.min(620, basisW - 80);
	}

	private int createModalH() {
		int basisH = embeddedMode ? modalViewportH : panelH;
		return Math.min(360, basisH - 88);
	}

	private int createModalX() {
		return (embeddedMode ? modalViewportX : panelX) + ((embeddedMode ? modalViewportW : panelW) - createModalW()) / 2;
	}

	private int createModalY() {
		return (embeddedMode ? modalViewportY : panelY) + ((embeddedMode ? modalViewportH : panelH) - createModalH()) / 2;
	}

	private int createCardTop() {
		return createNameFieldY() + NAME_FIELD_H + 26;
	}

	private int createDetailsY() {
		return createModalY() + createModalH() - 104;
	}

	private int importModalW() {
		int basisW = embeddedMode ? modalViewportW : panelW;
		return Math.min(300, Math.max(236, basisW - 96));
	}

	private int importModalH() {
		int basisH = embeddedMode ? modalViewportH : panelH;
		return Math.min(248, Math.max(210, basisH - 96));
	}

	private int importModalX() {
		return (embeddedMode ? modalViewportX : panelX) + ((embeddedMode ? modalViewportW : panelW) - importModalW()) / 2;
	}

	private int importModalY() {
		return (embeddedMode ? modalViewportY : panelY) + ((embeddedMode ? modalViewportH : panelH) - importModalH()) / 2;
	}

	private void openDeleteConfirmation(LabelPreset preset) {
		if (preset == null) return;
		List<LabelPreset> replacements = replacementPresetsFor(preset);
		PresetDeleteConfirmScreen.AffectCounts counts = countAffectedWaypoints(preset);
		boolean hasSavedReferences = counts != null && counts.total() > 0;
		boolean modified = !presetMatchesOrigin(preset);
		if (!hasSavedReferences && !modified) {
			commitInlineRename();
			applyDeletion(preset, null);
			rebuildRows();
			this.init();
			return;
		}
		if (hasSavedReferences && replacements.isEmpty()) {
			wWaypointsClient.toast("At least one other label preset is required.");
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
		applyDeletion(preset, replacement);
		rebuildRows();
		this.init();
	}

	private List<LabelPreset> replacementPresetsFor(LabelPreset preset) {
		ArrayList<LabelPreset> out = new ArrayList<>();
		for (LabelPreset p : LabelPresetStore.myPresets()) {
			if (p == null || p.id == null) continue;
			if (preset != null && p.id.equals(preset.id)) continue;
			out.add(p);
		}
		out.sort((a, b) -> Integer.compare(bestFitRemapScore(preset, b), bestFitRemapScore(preset, a)));
		return out;
	}

	private static int bestFitRemapScore(LabelPreset deleted, LabelPreset candidate) {
		if (deleted == null || candidate == null) return 0;
		LabelComposition source = deleted.composition;
		LabelComposition target = candidate.composition;
		int score = 0;
		int sourcePrimary = primaryElementKind(source);
		int targetPrimary = primaryElementKind(target);
		if (sourcePrimary != 0 && sourcePrimary == targetPrimary) score += 1000;
		score += 140 * sharedVisibleElementCount(source, target);
		score -= 90 * missingVisibleElementCount(source, target);
		score -= 35 * extraVisibleElementCount(source, target);
		boolean sourceColored = compositionUsesWaypointColor(source);
		boolean targetColored = compositionUsesWaypointColor(target);
		if (sourceColored == targetColored) {
			score += 260;
		} else if (sourcePrimary == targetPrimary) {
			score -= 70;
		}
		if (visibleText(source) == visibleText(target)) score += 80;
		if (visibleIcon(source) == visibleIcon(target)) score += 80;
		if (visibleDistance(source) == visibleDistance(target)) score += 40;
		if (visibleShape(source) == visibleShape(target)) score += 30;
		return score;
	}

	private static int primaryElementKind(LabelComposition composition) {
		if (visibleText(composition)) return 1;
		if (visibleIcon(composition)) return 2;
		if (visibleShape(composition)) return 3;
		if (visibleDistance(composition)) return 4;
		return 0;
	}

	private static int sharedVisibleElementCount(LabelComposition a, LabelComposition b) {
		int count = 0;
		if (visibleIcon(a) && visibleIcon(b)) count++;
		if (visibleText(a) && visibleText(b)) count++;
		if (visibleDistance(a) && visibleDistance(b)) count++;
		if (visibleShape(a) && visibleShape(b)) count++;
		return count;
	}

	private static int missingVisibleElementCount(LabelComposition source, LabelComposition target) {
		int count = 0;
		if (visibleIcon(source) && !visibleIcon(target)) count++;
		if (visibleText(source) && !visibleText(target)) count++;
		if (visibleDistance(source) && !visibleDistance(target)) count++;
		if (visibleShape(source) && !visibleShape(target)) count++;
		return count;
	}

	private static int extraVisibleElementCount(LabelComposition source, LabelComposition target) {
		int count = 0;
		if (!visibleIcon(source) && visibleIcon(target)) count++;
		if (!visibleText(source) && visibleText(target)) count++;
		if (!visibleDistance(source) && visibleDistance(target)) count++;
		if (!visibleShape(source) && visibleShape(target)) count++;
		return count;
	}

	private static boolean visibleIcon(LabelComposition composition) {
		return composition != null && composition.icon != null && composition.icon.visible;
	}

	private static boolean visibleText(LabelComposition composition) {
		return composition != null && composition.text != null && composition.text.visible;
	}

	private static boolean visibleDistance(LabelComposition composition) {
		return composition != null && composition.distance != null && composition.distance.visible;
	}

	private static boolean visibleShape(LabelComposition composition) {
		return composition != null && composition.shape != null && composition.shape.visible;
	}

	private static boolean compositionUsesWaypointColor(LabelComposition composition) {
		if (composition == null) return false;
		return styleUsesWaypointColor(composition.icon != null ? composition.icon.style : null)
			|| styleUsesWaypointColor(composition.text != null ? composition.text.style : null)
			|| styleUsesWaypointColor(composition.distance != null ? composition.distance.style : null)
			|| styleUsesWaypointColor(composition.shape != null ? composition.shape.style : null);
	}

	private static boolean styleUsesWaypointColor(com.wwaypoints.client.label.compose.ElementStyle style) {
		return style != null && (style.coloredFill || style.coloredOutline);
	}

	private static boolean presetMatchesOrigin(LabelPreset preset) {
		if (preset == null) return true;
		LabelComposition originComp = LabelPresetStore.originCompositionForPreset(preset);
		LabelGlobals originGlobals = LabelPresetStore.originGlobalsForPreset(preset);
		if (originComp != null || originGlobals != null) {
			boolean compMatches = originComp == null || LabelCompositions.equalsPresetOrigin(preset.composition, originComp);
			boolean globalsMatches = originGlobals == null || LabelGlobals.equals(preset.globals, originGlobals);
			return compMatches && globalsMatches;
		}
		LabelComposition builtInComp = LabelPresetStore.builtInCompositionForPreset(preset);
		LabelGlobals builtInGlobals = LabelPresetStore.builtInGlobalsForPreset(preset);
		boolean compMatches = builtInComp == null || LabelCompositions.equalsPresetOrigin(preset.composition, builtInComp);
		boolean globalsMatches = builtInGlobals == null || LabelGlobals.equals(preset.globals, builtInGlobals);
		return compMatches && globalsMatches;
	}

	private static int visiblePresetCount(List<LabelPreset> presets) {
		int count = 0;
		if (presets == null) return 0;
		for (LabelPreset p : presets) {
			if (p != null && p.visibleInLists) count++;
		}
		return count;
	}

	private void applyDeletion(LabelPreset preset, LabelPreset replacement) {
		if (preset == null || preset.id == null) return;
		String replacementId = replacement != null ? replacement.id : "";
		try {
			if (wWaypointsClient.waypointManager != null) {
				boolean changedLiveWaypoints = false;
				for (Waypoint wp : wWaypointsClient.waypointManager.getInternal()) {
					if (wp == null || !preset.id.equals(wp.getSourcePresetId())) continue;
					if (replacementId != null && !replacementId.isBlank()) {
						IconElement remapIcon = effectiveRemapIcon(wp, preset);
						clearStaleRemappedWaypointCustomizations(wp, preset);
						wp.setSourcePresetId(replacementId);
						preserveRemappedIconSource(wp, replacement, remapIcon);
						changedLiveWaypoints = true;
					} else {
						boolean customizedComposition = wp.hasLabelComposition() && !LabelCompositions.equals(wp.getLabelComposition(), preset.composition);
						boolean customizedGlobals = wp.hasLabelGlobals() && !LabelGlobals.equals(wp.getLabelGlobals(), preset.globals);
						wp.clearSourcePresetId();
						changedLiveWaypoints = true;
						if (!customizedComposition && !customizedGlobals) {
							wp.clearLabelComposition();
							wp.clearLabelGlobals();
						}
					}
				}
				if (changedLiveWaypoints) {
					wWaypointsClient.saveWaypoints();
				}
			}
		} catch (Throwable ignored) {
		}
		if (replacementId != null && !replacementId.isBlank()) {
			replacePresetReferencesInAllSaves(preset, replacement);
		}
		var cfg = wWaypointsClient.getConfig();
		if (cfg != null) {
			boolean configChanged = false;
			String newConfigPresetId = replacementId != null ? replacementId : "";
			if (preset.id.equals(cfg.activeLabelPresetId)) {
				cfg.activeLabelPresetId = newConfigPresetId;
				configChanged = true;
			}
			configChanged |= replaceDefaultPresetId(cfg.singleWaypointDefaults, preset.id, newConfigPresetId);
			configChanged |= replaceDefaultPresetId(cfg.clumpDefaults, preset.id, newConfigPresetId);
			configChanged |= replaceDefaultPresetId(cfg.groupDefaults, preset.id, newConfigPresetId);
			if (configChanged) {
				wWaypointsClient.saveConfig();
			}
		}
		if (!LabelPresetStore.deletePreset(preset.id)) {
			wWaypointsClient.toast("At least one label preset must exist.");
		}
	}

	private static boolean replaceDefaultPresetId(WwConfig.TypeDefaults defaults, String oldPresetId, String newPresetId) {
		if (defaults == null || oldPresetId == null || !oldPresetId.equals(defaults.defaultLabelPresetId)) {
			return false;
		}
		defaults.defaultLabelPresetId = newPresetId != null ? newPresetId : "";
		return true;
	}

	private PresetDeleteConfirmScreen.AffectCounts countAffectedWaypoints(LabelPreset preset) {
		int currentWorld = 0;
		int otherWorlds = 0;
		try {
			if (preset == null || preset.id == null) {
				return new PresetDeleteConfirmScreen.AffectCounts(0, 0);
			}
			ReferenceCounts live = countLivePresetReferences(preset);
			currentWorld += live.total();
			Path activeSavePath = activeWaypointSavePath();
			for (Path path : waypointSaveFiles()) {
				if (samePath(path, activeSavePath)) {
					continue;
				}
				ReferenceCounts c = countPresetReferencesInFile(path, preset);
				int total = c.total();
				if (total <= 0) {
					continue;
				}
				if (isCurrentWorldSaveFile(path)) {
					currentWorld += total;
				} else {
					otherWorlds += total;
				}
			}
		} catch (Throwable ignored) {
		}
		return new PresetDeleteConfirmScreen.AffectCounts(currentWorld, otherWorlds);
	}

	private record ReferenceCounts(int pristine, int customized) {
		int total() {
			return pristine + customized;
		}
	}

	private static ReferenceCounts countLivePresetReferences(LabelPreset preset) {
		if (preset == null || preset.id == null || wWaypointsClient.waypointManager == null) {
			return new ReferenceCounts(0, 0);
		}
		int pristine = 0;
		int customized = 0;
		try {
			for (Waypoint wp : wWaypointsClient.waypointManager.getInternal()) {
				if (wp == null || !preset.id.equals(wp.getSourcePresetId())) continue;
				boolean customizedComposition = wp.hasLabelComposition() && !LabelCompositions.equals(wp.getLabelComposition(), preset.composition);
				boolean customizedGlobals = wp.hasLabelGlobals() && !LabelGlobals.equals(wp.getLabelGlobals(), preset.globals);
				if (customizedComposition || customizedGlobals) customized++;
				else pristine++;
			}
		} catch (Throwable ignored) {
		}
		return new ReferenceCounts(pristine, customized);
	}

	private static void clearStaleRemappedWaypointCustomizations(Waypoint waypoint, LabelPreset deletedPreset) {
		if (waypoint == null || deletedPreset == null) return;
		if (waypoint.hasLabelComposition() && compositionMatchesDeletedPresetForRemap(waypoint.getLabelComposition(), deletedPreset)) {
			waypoint.clearLabelComposition();
		}
		if (waypoint.hasLabelGlobals() && LabelGlobals.equals(waypoint.getLabelGlobals(), deletedPreset.globals)) {
			waypoint.clearLabelGlobals();
		}
	}

	private static IconElement effectiveRemapIcon(Waypoint waypoint, LabelPreset deletedPreset) {
		if (waypoint != null && waypoint.hasLabelComposition()) {
			LabelComposition comp = waypoint.getLabelComposition();
			if (comp != null && comp.icon != null) {
				return comp.icon;
			}
		}
		return deletedPreset != null && deletedPreset.composition != null ? deletedPreset.composition.icon : null;
	}

	private static void preserveRemappedIconSource(Waypoint waypoint, LabelPreset replacement, IconElement sourceIcon) {
		if (waypoint == null || replacement == null || replacement.composition == null || replacement.composition.icon == null || sourceIcon == null) {
			return;
		}
		LabelComposition custom = waypoint.hasLabelComposition() && waypoint.getLabelComposition() != null
			? LabelCompositions.deepCopy(waypoint.getLabelComposition())
			: LabelCompositions.deepCopy(replacement.composition);
		if (custom == null || custom.icon == null) {
			return;
		}
		copyIconSourceAndSubsource(sourceIcon, custom.icon);
		if (LabelCompositions.equals(custom, replacement.composition)) {
			waypoint.clearLabelComposition();
		} else {
			waypoint.setLabelComposition(custom);
			waypoint.setLabelType(Waypoint.LabelType.STYLIST);
		}
	}

	private static void copyIconSourceAndSubsource(IconElement from, IconElement to) {
		if (from == null || to == null) return;
		to.source = from.source != null ? from.source : IconElement.Source.FIRST_LETTER;
		to.iconId = from.iconId != null ? from.iconId : "";
		to.customIconFile = from.customIconFile != null ? from.customIconFile : "";
	}

	private static boolean compositionMatchesDeletedPresetForRemap(LabelComposition composition, LabelPreset deletedPreset) {
		if (composition == null || deletedPreset == null || deletedPreset.composition == null) return false;
		return LabelCompositions.equals(composition, deletedPreset.composition)
			|| LabelCompositions.equalsIgnoringIconSource(composition, deletedPreset.composition);
	}

	private static List<Path> waypointSaveFiles() {
		ArrayList<Path> out = new ArrayList<>();
		Set<Path> seen = new HashSet<>();
		for (Path root : List.of(WwPaths.worldsRootDir(), WwPaths.worldsDir(), WwPaths.baseDir())) {
			if (!Files.isDirectory(root)) continue;
			try (var stream = Files.walk(root)) {
				stream
					.filter(Files::isRegularFile)
					.filter(PresetLibraryScreen::isWaypointJsonFile)
					.forEach(path -> {
						Path normalized = path.toAbsolutePath().normalize();
						if (seen.add(normalized)) out.add(normalized);
					});
			} catch (Exception ignored) {
			}
		}
		return out;
	}

	private static Path activeWaypointSavePath() {
		try {
			String worldId = wWaypointsClient.getCurrentWorldId();
			String dimensionId = wWaypointsClient.getActiveDimensionId();
			if (worldId == null || worldId.isBlank()) {
				return null;
			}
			return WaypointStorage.getPathForDimensionId(worldId, dimensionId).toAbsolutePath().normalize();
		} catch (Throwable ignored) {
			return null;
		}
	}

	private static boolean samePath(Path a, Path b) {
		if (a == null || b == null) {
			return false;
		}
		Path na = a.toAbsolutePath().normalize();
		Path nb = b.toAbsolutePath().normalize();
		if (na.equals(nb)) {
			return true;
		}
		try {
			return Files.exists(na) && Files.exists(nb) && Files.isSameFile(na, nb);
		} catch (Exception ignored) {
			return false;
		}
	}

	private static boolean isCurrentWorldSaveFile(Path path) {
		if (path == null) {
			return false;
		}
		Path normalized = path.toAbsolutePath().normalize();
		WaypointStorage.WorldLocation location = WaypointStorage.getActiveLocation();
		if (location != null) {
			Path currentRoot = WwPaths.worldDir(location.kind(), location.safeName()).toAbsolutePath().normalize();
			if (normalized.startsWith(currentRoot)) {
				return true;
			}
		}
		String worldId = wWaypointsClient.getCurrentWorldId();
		if (worldId == null || worldId.isBlank()) {
			return false;
		}
		Path legacyWorldsRoot = WwPaths.worldsDir().resolve(worldId).toAbsolutePath().normalize();
		if (normalized.startsWith(legacyWorldsRoot)) {
			return true;
		}
		Path legacyPerWorldRoot = WwPaths.baseDir().resolve(worldId).toAbsolutePath().normalize();
		if (normalized.startsWith(legacyPerWorldRoot)) {
			return true;
		}
		Path legacyFlatFile = WwPaths.baseDir().resolve(worldId + ".json").toAbsolutePath().normalize();
		return normalized.equals(legacyFlatFile);
	}

	private static boolean isWaypointJsonFile(Path path) {
		if (path == null) return false;
		String name = path.getFileName().toString();
		if (!name.endsWith(".json") || name.endsWith(".tmp") || name.endsWith(".bak")) return false;
		for (Path part : path) {
			if ("backups".equalsIgnoreCase(part.toString()) || "config".equalsIgnoreCase(part.toString())) {
				return false;
			}
		}
		return true;
	}

	private static ReferenceCounts countPresetReferencesInFile(Path path, LabelPreset preset) {
		try {
			JsonElement root = GSON.fromJson(Files.readString(path), JsonElement.class);
			return countPresetReferences(root, preset);
		} catch (Exception ignored) {
			return new ReferenceCounts(0, 0);
		}
	}

	private static ReferenceCounts countPresetReferences(JsonElement root, LabelPreset preset) {
		if (root == null || preset == null || preset.id == null) return new ReferenceCounts(0, 0);
		int pristine = 0;
		int customized = 0;
		if (root.isJsonArray()) {
			for (JsonElement el : root.getAsJsonArray()) {
				ReferenceCounts c = countLegacyWaypointReference(el, preset);
				pristine += c.pristine();
				customized += c.customized();
			}
			return new ReferenceCounts(pristine, customized);
		}
		if (!root.isJsonObject()) return new ReferenceCounts(0, 0);
		JsonObject obj = root.getAsJsonObject();
		JsonArray arr = null;
		boolean v10 = false;
		if (obj.has("items") && obj.get("items").isJsonArray()) {
			arr = obj.getAsJsonArray("items");
			v10 = true;
		} else if (obj.has("waypoints") && obj.get("waypoints").isJsonArray()) {
			arr = obj.getAsJsonArray("waypoints");
		}
		if (arr == null) return new ReferenceCounts(0, 0);
		for (JsonElement el : arr) {
			ReferenceCounts c = v10 ? countV10ItemReference(el, preset) : countLegacyWaypointReference(el, preset);
			pristine += c.pristine();
			customized += c.customized();
		}
		return new ReferenceCounts(pristine, customized);
	}

	private static ReferenceCounts countV10ItemReference(JsonElement el, LabelPreset preset) {
		if (el == null || !el.isJsonObject()) return new ReferenceCounts(0, 0);
		JsonObject item = el.getAsJsonObject();
		JsonObject label = item.has("label") && item.get("label").isJsonObject() ? item.getAsJsonObject("label") : null;
		if (label == null || !label.has("preset") || label.get("preset").isJsonNull()) return new ReferenceCounts(0, 0);
		if (!preset.id.equals(label.get("preset").getAsString())) return new ReferenceCounts(0, 0);
		boolean customized = label.has("customized") && label.get("customized").getAsBoolean();
		return customized ? new ReferenceCounts(0, 1) : new ReferenceCounts(1, 0);
	}

	private static ReferenceCounts countLegacyWaypointReference(JsonElement el, LabelPreset preset) {
		if (el == null || !el.isJsonObject()) return new ReferenceCounts(0, 0);
		JsonObject obj = el.getAsJsonObject();
		if (!obj.has("sourcePresetId") || obj.get("sourcePresetId").isJsonNull()) return new ReferenceCounts(0, 0);
		if (!preset.id.equals(obj.get("sourcePresetId").getAsString())) return new ReferenceCounts(0, 0);
		boolean customized = obj.has("labelComposition") || obj.has("labelGlobals");
		return customized ? new ReferenceCounts(0, 1) : new ReferenceCounts(1, 0);
	}

	private static void replacePresetReferencesInAllSaves(LabelPreset deletedPreset, LabelPreset replacementPreset) {
		String oldPresetId = deletedPreset != null ? deletedPreset.id : null;
		String newPresetId = replacementPreset != null ? replacementPreset.id : null;
		if (oldPresetId == null || oldPresetId.isBlank() || newPresetId == null || newPresetId.isBlank()) return;
		for (Path path : waypointSaveFiles()) {
			replacePresetReferencesInFile(path, deletedPreset, replacementPreset);
		}
	}

	private static void replacePresetReferencesInFile(Path path, LabelPreset deletedPreset, LabelPreset replacementPreset) {
		try {
			JsonElement root = GSON.fromJson(Files.readString(path), JsonElement.class);
			if (!replacePresetReferences(root, deletedPreset, replacementPreset)) {
				return;
			}
			Path bak = path.resolveSibling(path.getFileName().toString() + ".bak");
			Path tmp = path.resolveSibling(path.getFileName().toString() + ".tmp");
			try {
				Files.copy(path, bak, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
			} catch (Exception ignored) {
			}
			Files.writeString(tmp, GSON.toJson(root));
			try {
				Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			} catch (Exception ignored) {
				Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING);
			}
		} catch (Exception ignored) {
		}
	}

	private static boolean replacePresetReferences(JsonElement root, LabelPreset deletedPreset, LabelPreset replacementPreset) {
		if (root == null) return false;
		String oldPresetId = deletedPreset != null ? deletedPreset.id : null;
		String newPresetId = replacementPreset != null ? replacementPreset.id : null;
		if (oldPresetId == null || oldPresetId.isBlank()) return false;
		if (newPresetId == null || newPresetId.isBlank()) return false;
		boolean changed = false;
		if (root.isJsonArray()) {
			for (JsonElement el : root.getAsJsonArray()) {
				changed |= replaceLegacyWaypointReference(el, deletedPreset, replacementPreset);
			}
			return changed;
		}
		if (!root.isJsonObject()) return false;
		JsonObject obj = root.getAsJsonObject();
		if (obj.has("items") && obj.get("items").isJsonArray()) {
			for (JsonElement el : obj.getAsJsonArray("items")) {
				changed |= replaceV10ItemReference(el, deletedPreset, replacementPreset);
			}
		}
		if (obj.has("waypoints") && obj.get("waypoints").isJsonArray()) {
			for (JsonElement el : obj.getAsJsonArray("waypoints")) {
				changed |= replaceLegacyWaypointReference(el, deletedPreset, replacementPreset);
			}
		}
		return changed;
	}

	private static boolean replaceV10ItemReference(JsonElement el, LabelPreset deletedPreset, LabelPreset replacementPreset) {
		if (el == null || !el.isJsonObject()) return false;
		String oldPresetId = deletedPreset != null ? deletedPreset.id : null;
		String newPresetId = replacementPreset != null ? replacementPreset.id : null;
		JsonObject item = el.getAsJsonObject();
		JsonObject label = item.has("label") && item.get("label").isJsonObject() ? item.getAsJsonObject("label") : null;
		if (label == null || !label.has("preset") || label.get("preset").isJsonNull()) return false;
		if (!oldPresetId.equals(label.get("preset").getAsString())) return false;
		IconElement remapIcon = effectiveV10RemapIcon(label, deletedPreset);
		label.addProperty("preset", newPresetId);
		clearStaleV10LabelCustomizations(label, deletedPreset);
		preserveV10RemappedIconSource(label, replacementPreset, remapIcon);
		return true;
	}

	private static boolean replaceLegacyWaypointReference(JsonElement el, LabelPreset deletedPreset, LabelPreset replacementPreset) {
		if (el == null || !el.isJsonObject()) return false;
		String oldPresetId = deletedPreset != null ? deletedPreset.id : null;
		String newPresetId = replacementPreset != null ? replacementPreset.id : null;
		JsonObject obj = el.getAsJsonObject();
		if (!obj.has("sourcePresetId") || obj.get("sourcePresetId").isJsonNull()) return false;
		if (!oldPresetId.equals(obj.get("sourcePresetId").getAsString())) return false;
		IconElement remapIcon = effectiveLegacyRemapIcon(obj, deletedPreset);
		obj.addProperty("sourcePresetId", newPresetId);
		clearStaleLegacyWaypointCustomizations(obj, deletedPreset);
		preserveLegacyRemappedIconSource(obj, replacementPreset, remapIcon);
		return true;
	}

	private static IconElement effectiveV10RemapIcon(JsonObject label, LabelPreset deletedPreset) {
		if (label != null) {
			JsonObject custom = label.has("customizations") && label.get("customizations").isJsonObject() ? label.getAsJsonObject("customizations") : null;
			if (custom != null && custom.has("composition") && custom.get("composition").isJsonObject()) {
				LabelComposition comp = fromJsonElement(custom.get("composition"), LabelComposition.class);
				comp = comp != null ? LabelCompositions.migrate(comp) : null;
				if (comp != null && comp.icon != null) {
					return comp.icon;
				}
			}
		}
		return deletedPreset != null && deletedPreset.composition != null ? deletedPreset.composition.icon : null;
	}

	private static IconElement effectiveLegacyRemapIcon(JsonObject obj, LabelPreset deletedPreset) {
		if (obj != null && obj.has("labelComposition") && obj.get("labelComposition").isJsonObject()) {
			LabelComposition comp = fromJsonElement(obj.get("labelComposition"), LabelComposition.class);
			comp = comp != null ? LabelCompositions.migrate(comp) : null;
			if (comp != null && comp.icon != null) {
				return comp.icon;
			}
		}
		return deletedPreset != null && deletedPreset.composition != null ? deletedPreset.composition.icon : null;
	}

	private static void preserveV10RemappedIconSource(JsonObject label, LabelPreset replacementPreset, IconElement sourceIcon) {
		LabelComposition custom = remappedCompositionWithPreservedIcon(replacementPreset, sourceIcon);
		if (label == null || custom == null) return;
		JsonObject customizations = label.has("customizations") && label.get("customizations").isJsonObject()
			? label.getAsJsonObject("customizations")
			: new JsonObject();
		customizations.add("composition", GSON.toJsonTree(custom));
		label.add("customizations", customizations);
		label.addProperty("customized", true);
	}

	private static void preserveLegacyRemappedIconSource(JsonObject obj, LabelPreset replacementPreset, IconElement sourceIcon) {
		LabelComposition custom = remappedCompositionWithPreservedIcon(replacementPreset, sourceIcon);
		if (obj == null || custom == null) return;
		obj.add("labelComposition", GSON.toJsonTree(custom));
		obj.addProperty("labelType", Waypoint.LabelType.STYLIST.name());
	}

	private static LabelComposition remappedCompositionWithPreservedIcon(LabelPreset replacementPreset, IconElement sourceIcon) {
		if (replacementPreset == null || replacementPreset.composition == null || replacementPreset.composition.icon == null || sourceIcon == null) {
			return null;
		}
		LabelComposition custom = LabelCompositions.deepCopy(replacementPreset.composition);
		if (custom == null || custom.icon == null) {
			return null;
		}
		copyIconSourceAndSubsource(sourceIcon, custom.icon);
		return LabelCompositions.equals(custom, replacementPreset.composition) ? null : custom;
	}

	private static void clearStaleV10LabelCustomizations(JsonObject label, LabelPreset deletedPreset) {
		if (label == null || deletedPreset == null) return;
		JsonObject custom = label.has("customizations") && label.get("customizations").isJsonObject() ? label.getAsJsonObject("customizations") : null;
		if (custom == null) return;
		if (custom.has("composition") && custom.get("composition").isJsonObject()) {
			LabelComposition comp = fromJsonElement(custom.get("composition"), LabelComposition.class);
			if (comp != null && compositionMatchesDeletedPresetForRemap(LabelCompositions.migrate(comp), deletedPreset)) {
				custom.remove("composition");
			}
		}
		if (custom.has("globals") && custom.get("globals").isJsonObject()) {
			LabelGlobals globals = fromJsonElement(custom.get("globals"), LabelGlobals.class);
			if (globals != null && LabelGlobals.equals(globals, deletedPreset.globals)) {
				custom.remove("globals");
			}
		}
		if (custom.size() == 0) {
			label.addProperty("customized", false);
			label.add("customizations", JsonNull.INSTANCE);
		}
	}

	private static void clearStaleLegacyWaypointCustomizations(JsonObject obj, LabelPreset deletedPreset) {
		if (obj == null || deletedPreset == null) return;
		if (obj.has("labelComposition") && obj.get("labelComposition").isJsonObject()) {
			LabelComposition comp = fromJsonElement(obj.get("labelComposition"), LabelComposition.class);
			if (comp != null && compositionMatchesDeletedPresetForRemap(LabelCompositions.migrate(comp), deletedPreset)) {
				obj.remove("labelComposition");
			}
		}
		if (obj.has("labelGlobals") && obj.get("labelGlobals").isJsonObject()) {
			LabelGlobals globals = fromJsonElement(obj.get("labelGlobals"), LabelGlobals.class);
			if (globals != null && LabelGlobals.equals(globals, deletedPreset.globals)) {
				obj.remove("labelGlobals");
			}
		}
	}

	private static <T> T fromJsonElement(JsonElement element, Class<T> type) {
		try {
			return GSON.fromJson(element, type);
		} catch (Exception ignored) {
			return null;
		}
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
		int mx = (int)Math.round(mouseX / screenScale);
		int my = (int)Math.round(mouseY / screenScale);
		renderMouseX = mx;
		renderMouseY = my;
		boolean modalActive = deleteModalPreset != null || createModalOpen || importModalOpen;
		int bgMx = modalActive ? -100000 : mx;
		int bgMy = modalActive ? -100000 : my;
		if (embeddedMode) {
			g.fill(panelX, panelY, panelX + panelW, panelY + panelH, 0x70101010);
			g.renderOutline(panelX, panelY, panelW, panelH, GlassyTheme.PANEL_BORDER);
			g.fill(panelX, panelY, panelX + panelW, panelY + HEADER_H, GlassyTheme.PANEL_HEADER_BG);
			g.drawCenteredString(this.font, Component.literal(titleText()), panelX + panelW / 2, panelY + 5, GlassyTheme.TEXT);
			renderMyPresetsView(g, bgMx, bgMy);
			updateMyPresetRowWidgetPositions();
			renderStatus(g);
			super.render(g, bgMx, bgMy, delta);
			renderDeletePresetModal(g, mx, my);
			return;
		}
		g.pose().pushMatrix();
		g.pose().scale(screenScale, screenScale);
		g.fill(0, 0, this.width, this.height, GlassyTheme.OVERLAY_DIM);
		boolean openPosePushed = false;
		if (WwAnimations.all()) {
			WwAnimations.OpenProfile openProfile = WwAnimations.allOpenProfile();
			float openT = WwAnimations.progress(screenOpenAnimStartMs, openProfile.durationMs());
			if (openT < 1.0F) {
				float e = WwAnimations.ease(openT, openProfile.curve());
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
		g.renderOutline(panelX, panelY, panelW, panelH, GlassyTheme.PANEL_BORDER);
		g.fill(panelX, panelY, panelX + panelW, panelY + HEADER_H, GlassyTheme.PANEL_HEADER_BG);
		g.drawCenteredString(this.font, Component.literal(titleText()), panelX + panelW / 2, panelY + 5, GlassyTheme.TEXT);
		if (activeView == View.MY_PRESETS) {
			renderMyPresetsView(g, bgMx, bgMy);
			updateMyPresetRowWidgetPositions();
		}
		renderStatus(g);

		super.render(g, bgMx, bgMy, delta);
		renderDeletePresetModal(g, mx, my);
		if (openPosePushed) {
			g.pose().popMatrix();
		}
		g.pose().popMatrix();
	}

	private void renderCreateFromView(GuiGraphics g, int mouseX, int mouseY) {
		if (!createModalOpen) return;
		int modalW = createModalW();
		int modalH = createModalH();
		int x = createModalX();
		int y = createModalY();
		float modalT = smoothAnimationProgress(createModalOpenedAtMs, 170L);
		int dimAlpha = (int)(0x18 + 0x68 * modalT);
		int dimX = embeddedMode ? modalViewportX : panelX;
		int dimY = embeddedMode ? modalViewportY : panelY;
		int dimW = embeddedMode ? modalViewportW : panelW;
		int dimH = embeddedMode ? modalViewportH : panelH;
		g.fill(dimX, dimY, dimX + dimW, dimY + dimH, (dimAlpha << 24));
		float scale = 0.96F + 0.04F * modalT;
		g.pose().pushMatrix();
		g.pose().translate(x + modalW / 2.0F, y + modalH / 2.0F);
		g.pose().scale(scale, scale);
		g.pose().translate(-(x + modalW / 2.0F), -(y + modalH / 2.0F));
		g.fill(x - 3, y - 3, x + modalW + 3, y + modalH + 3, 0x70353D48);
		g.fill(x, y, x + modalW, y + modalH, 0xF011161C);
		g.renderOutline(x, y, modalW, modalH, 0x90606A75);

		g.drawCenteredString(this.font, Component.literal("Create From"), x + modalW / 2, y + 14, GlassyTheme.TEXT);
		drawModalCloseX(g, x + modalW - 27, y + 16, mouseX, mouseY);
		int contentX = x + 24;
		int headerY = y + 45;
		g.drawString(this.font, Component.literal("Choose a built-in preset to use as a starting point."), contentX, headerY, GlassyTheme.TEXT_MUTED, false);
		if (selectedBuiltIn == null && !builtInRows.isEmpty()) {
			selectedBuiltIn = builtInRows.get(0);
		}
		renderCreateFromNameField(g);

		int count = Math.max(1, builtInRows.size());
		int gap = 12;
		int cardTop = createCardTop();
		int detailsH = 58;
		int detailsY = createDetailsY();
		int availableW = modalW - 48;
		int cardW = Math.max(104, Math.min(132, (availableW - gap * (count - 1)) / count));
		int totalW = cardW * count + gap * (count - 1);
		int cardX = x + (modalW - totalW) / 2;
		int cardH = Math.max(110, Math.min(150, detailsY - cardTop - 26));

		for (int i = 0; i < builtInRows.size(); i++) {
			BuiltInPresets.Definition def = builtInRows.get(i);
			int cardXPos = cardX + i * (cardW + gap);
			boolean selected = selectedBuiltIn != null && selectedBuiltIn.builtInId().equals(def.builtInId());
			boolean hovered = mouseX >= cardXPos && mouseX <= cardXPos + cardW && mouseY >= cardTop && mouseY <= cardTop + cardH;
			renderBuiltInPresetCard(g, def, cardXPos, cardTop, cardW, cardH, selected, hovered);
		}
		renderSelectedBuiltInPanel(g, contentX, detailsY, modalW - 48, detailsH);
		int buttonY = y + modalH - 34;
		int createW = 80;
		int cancelW = 80;
		int gapButtons = 8;
		int createX = x + modalW - 24 - createW;
		int cancelX = createX - gapButtons - cancelW;
		renderModalButton(g, cancelX, buttonY, cancelW, 22, "Cancel", false, false, true, mouseX, mouseY);
		renderModalButton(g, createX, buttonY, createW, 22, "Create", false, true, selectedBuiltIn != null, mouseX, mouseY);
		g.pose().popMatrix();
	}

	private void renderImportModal(GuiGraphics g, int mouseX, int mouseY) {
		if (!importModalOpen) return;
		int modalW = importModalW();
		int modalH = importModalH();
		int x = importModalX();
		int y = importModalY();
		float modalT = smoothAnimationProgress(importModalOpenedAtMs, 170L);
		int dimAlpha = (int)(0x18 + 0x68 * modalT);
		int dimX = embeddedMode ? modalViewportX : panelX;
		int dimY = embeddedMode ? modalViewportY : panelY;
		int dimW = embeddedMode ? modalViewportW : panelW;
		int dimH = embeddedMode ? modalViewportH : panelH;
		g.fill(dimX, dimY, dimX + dimW, dimY + dimH, (dimAlpha << 24));
		float scale = 0.96F + 0.04F * modalT;
		g.pose().pushMatrix();
		g.pose().translate(x + modalW / 2.0F, y + modalH / 2.0F);
		g.pose().scale(scale, scale);
		g.pose().translate(-(x + modalW / 2.0F), -(y + modalH / 2.0F));
		g.fill(x - 3, y - 3, x + modalW + 3, y + modalH + 3, 0x70353D48);
		g.fill(x, y, x + modalW, y + modalH, 0xF011161C);
		g.renderOutline(x, y, modalW, modalH, 0x90606A75);

		g.drawCenteredString(this.font, Component.literal("Import Preset"), x + modalW / 2, y + 16, GlassyTheme.TEXT);
		drawModalCloseX(g, x + modalW - 27, y + 16, mouseX, mouseY);

		int dropX = x + 18;
		int dropY = y + 46;
		int dropW = modalW - 36;
		int dropH = Math.max(118, modalH - 96);
		boolean dropHovered = mouseX >= dropX && mouseX <= dropX + dropW && mouseY >= dropY && mouseY <= dropY + dropH;
		g.fill(dropX, dropY, dropX + dropW, dropY + dropH, dropHovered ? 0x321F4D8D : 0x2A111820);
		drawDashedOutline(g, dropX, dropY, dropW, dropH, dropHovered ? GlassyTheme.ACCENT : 0x907A8490);

		int iconSize = 34;
		int iconX = x + modalW / 2 - iconSize / 2;
		int iconY = dropY + 24;
		g.blit(RenderPipelines.GUI_TEXTURED, IMPORT_DROP_ICON, iconX, iconY, 0.0F, 0.0F, iconSize, iconSize, 16, 16, 16, 16, GlassyTheme.TEXT);
		g.drawCenteredString(this.font, Component.literal("Drag and drop your .wpreset file here"), x + modalW / 2, iconY + iconSize + 20, GlassyTheme.TEXT);
		g.drawCenteredString(this.font, Component.literal("or click the button below to browse"), x + modalW / 2, iconY + iconSize + 38, GlassyTheme.TEXT_MUTED);

		int openW = 118;
		int openH = 22;
		int openX = x + modalW / 2 - openW / 2;
		int openY = dropY + dropH - openH - 22;
		renderImportOpenButton(g, openX, openY, openW, openH, mouseX, mouseY);

		int cancelW = 82;
		int cancelH = 24;
		int cancelX = x + modalW - 18 - cancelW;
		int cancelY = y + modalH - 34;
		renderModalButton(g, cancelX, cancelY, cancelW, cancelH, "Cancel", false, false, true, mouseX, mouseY);
		g.pose().popMatrix();
	}

	private void renderMyPresetsView(GuiGraphics g, int mouseX, int mouseY) {
		int contentX = panelX + PAD + 8;
		int subtitleY = panelY + HEADER_H + 18;
		renderMyPresetSubtitle(g);

		int rowsTop = myPresetRowsTop();
		int rowsBottom = myPresetRowsBottom();
		if (myRows.isEmpty()) {
			g.drawCenteredString(this.font, Component.literal("No presets saved"), panelX + panelW / 2, (rowsTop + rowsBottom) / 2, GlassyTheme.TEXT_SUBTLE);
			return;
		}
		MyPresetRowLayout layout = myPresetRowLayout();
		int rowX = layout.rowX;
		int rowW = layout.rowW;
		int nameMaxW = Math.max(0, layout.nameRight - layout.nameX);
		pruneMyPresetAnimations();
		g.enableScissor(rowX, rowsTop, rowX + rowW + 8, rowsBottom);
		for (int i = 0; i < myRows.size(); i++) {
			LabelPreset preset = myRows.get(i);
			int visualIndex = visualMyPresetIndex(i, preset);
			int targetY = myPresetRowTop(visualIndex);
			if (targetY + MY_PRESET_ROW_H < rowsTop || targetY > rowsBottom) continue;
			boolean dragging = preset != null && preset.id != null && preset.id.equals(draggingPresetId) && dragMoved;
			if (dragging) continue;
			int rowY = (int)Math.round(animatedMyPresetRowY(preset, targetY));
			boolean hovered = mouseX >= rowX && mouseX <= rowX + rowW && mouseY >= rowY && mouseY <= rowY + MY_PRESET_ROW_H;
			int bg = hovered ? 0x4A202831 : 0x3813171B;
			g.fill(rowX, rowY, rowX + rowW, rowY + MY_PRESET_ROW_H - 4, bg);
			g.renderOutline(rowX, rowY, rowW, MY_PRESET_ROW_H - 4, hovered ? GlassyTheme.CONTROL_BORDER_HOVER : 0x604F5964);
			if (preset != null && !preset.visibleInLists) {
				g.fill(rowX + 1, rowY + 1, rowX + rowW - 1, rowY + MY_PRESET_ROW_H - 5, 0x26000000);
			}
			renderDragDots(g, layout.dragX, rowY + 26, preset != null && preset.visibleInLists ? 0xFF7F8994 : 0xFF4E5660);
			int previewY = rowY + (MY_PRESET_ROW_H - 4 - layout.previewSize) / 2;
			renderPresetPreviewBox(g, preset, layout.previewX, previewY, layout.previewSize, layout.previewSize);
			if (!dragging && (preset == null || preset.id == null || !preset.id.equals(editingPresetId))) {
				String label = LabelPresetStore.displayNameWithState(preset);
				if (this.font.width(label) > nameMaxW && nameMaxW > this.font.width("...")) {
					label = this.font.plainSubstrByWidth(label, nameMaxW - this.font.width("...")) + "...";
				}
				if (nameMaxW > 0) {
					g.drawString(this.font, Component.literal(label), layout.nameX, rowY + (MY_PRESET_ROW_H - this.font.lineHeight) / 2 - 1, preset != null && preset.visibleInLists ? GlassyTheme.TEXT : GlassyTheme.TEXT_SUBTLE, false);
				}
			}
		}
		renderMyPresetDragPreview(g, mouseY, nameMaxW);
		g.disableScissor();
		renderMyPresetScrollbar(g, rowsTop, rowsBottom);
		renderMyPresetFooterHint(g);
	}

	private void renderPresetPreviewBox(GuiGraphics g, LabelPreset preset, int x, int y, int w, int h) {
		g.fill(x, y, x + w, y + h, 0x3813171B);
		g.renderOutline(x, y, w, h, 0x604F5964);
		renderChecker(g, x + 1, y + 1, w - 2, h - 2, 8);
		if (preset == null || preset.composition == null) return;
		renderPresetPreviewFit(g, preset.composition, preset.globals, x + 5, y + 5, w - 10, h - 10, 50);
	}

	private void renderDeletePresetModal(GuiGraphics g, int mouseX, int mouseY) {
		if (deleteModalPreset == null) return;
		int modalW = deleteModalW();
		int modalH = deleteModalH();
		int x = deleteModalX();
		int y = deleteModalY();
		float modalT = smoothAnimationProgress(deleteModalOpenedAtMs, 170L);
		int dimAlpha = (int)(0x22 + 0x66 * modalT);
		int dimX = embeddedMode ? modalViewportX : panelX;
		int dimY = embeddedMode ? modalViewportY : panelY;
		int dimW = embeddedMode ? modalViewportW : panelW;
		int dimH = embeddedMode ? modalViewportH : panelH;
		g.fill(dimX, dimY, dimX + dimW, dimY + dimH, (dimAlpha << 24));
		float scale = 0.94F + 0.06F * modalT;
		g.pose().pushMatrix();
		g.pose().translate(x + modalW / 2.0F, y + modalH / 2.0F);
		g.pose().scale(scale, scale);
		g.pose().translate(-(x + modalW / 2.0F), -(y + modalH / 2.0F));
		g.fill(x - 3, y - 3, x + modalW + 3, y + modalH + 3, 0x70353D48);
		g.fill(x, y, x + modalW, y + modalH, 0xEE11161C);
		g.renderOutline(x, y, modalW, modalH, 0x90606A75);

		g.drawCenteredString(this.font, Component.literal("Delete Preset"), x + modalW / 2, y + 16, GlassyTheme.TEXT);
		drawModalCloseX(g, x + modalW - 27, y + 16, mouseX, mouseY);

		String name = deleteModalPreset.name != null && !deleteModalPreset.name.isBlank() ? deleteModalPreset.name : "Preset";
		if (deleteModalShowImpact) {
			g.drawString(this.font, Component.literal("Are you sure you want to delete " + name + "?"), x + 18, y + 50, GlassyTheme.TEXT, false);
		} else {
			g.drawString(this.font, Component.literal("You have modified this preset."), x + 18, y + 48, GlassyTheme.TEXT, false);
			g.drawString(this.font, Component.literal("Are you sure you want to delete " + name + "?"), x + 18, y + 64, GlassyTheme.TEXT_MUTED, false);
		}

		int labelY = y + 72;
		if (deleteModalShowImpact) {
			int countsX = x + 18;
			int countsY = y + 72;
			int countsW = modalW - 36;
			int countsH = 62;
			g.fill(countsX, countsY, countsX + countsW, countsY + countsH, 0x3A111820);
			g.renderOutline(countsX, countsY, countsW, countsH, 0x604F5964);
			g.blit(RenderPipelines.GUI_TEXTURED, GLOBAL_ICON, countsX + 13, countsY + 12, 0.0F, 0.0F, 16, 16, 16, 16, GlassyTheme.TEXT);
			g.blit(RenderPipelines.GUI_TEXTURED, DATA_ICON, countsX + 13, countsY + 38, 0.0F, 0.0F, 16, 16, 16, 16, GlassyTheme.TEXT);
			g.drawString(this.font, Component.literal("This world: " + formatWaypointCount(deleteModalCounts.currentWorld())), countsX + 40, countsY + 16, GlassyTheme.TEXT_MUTED, false);
			g.drawString(this.font, Component.literal("Other saves: " + formatWaypointCount(deleteModalCounts.otherWorlds())), countsX + 40, countsY + 42, GlassyTheme.TEXT_MUTED, false);

			labelY = y + 152;
			g.drawString(this.font, Component.literal("Remap these waypoints to:"), x + 18, labelY, GlassyTheme.TEXT_MUTED, false);
			renderDeleteReplacementDropdown(g, x + 18, labelY + 18, modalW - 36, 46, mouseX, mouseY);
		}

		int buttonY = y + modalH - 42;
		int deleteW = 146;
		int cancelW = 102;
		int gap = 10;
		int deleteX = x + 18;
		int cancelX = x + modalW - 18 - cancelW;
		boolean deleteActive = deleteModalCounts.total() <= 0 || deleteModalReplacement != null;
		renderModalButton(g, deleteX, buttonY, deleteW, 28, "Delete Preset", true, false, deleteActive, mouseX, mouseY);
		renderModalButton(g, cancelX, buttonY, cancelW, 28, "Cancel", false, false, true, mouseX, mouseY);
		if (deleteModalShowImpact) {
			renderDeleteReplacementDropdownMenu(g, x + 18, labelY + 18, modalW - 36, 46, mouseX, mouseY);
		}
		g.pose().popMatrix();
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

	private void closeDeleteModalDropdown() {
		if (!deleteModalDropdownOpen) return;
		deleteModalDropdownOpen = false;
		deleteModalDropdownClosedAtMs = System.currentTimeMillis();
	}

	private float deleteDropdownAnimationProgress() {
		if (deleteModalDropdownOpen) {
			return smoothAnimationProgress(deleteModalDropdownOpenedAtMs, 150L);
		}
		if (deleteModalDropdownClosedAtMs > 0L) {
			return 1.0F - smoothAnimationProgress(deleteModalDropdownClosedAtMs, 130L);
		}
		return 0.0F;
	}

	private int deleteModalW() {
		return Math.min(356, panelW - 96);
	}

	private int deleteModalH() {
		return deleteModalShowImpact ? 292 : 152;
	}

	private int deleteModalX() {
		return (embeddedMode ? modalViewportX : panelX) + ((embeddedMode ? modalViewportW : panelW) - deleteModalW()) / 2;
	}

	private int deleteModalY() {
		return (embeddedMode ? modalViewportY : panelY) + ((embeddedMode ? modalViewportH : panelH) - deleteModalH()) / 2;
	}

	private void renderDeleteReplacementDropdown(GuiGraphics g, int x, int y, int w, int h, int mouseX, int mouseY) {
		boolean active = !deleteModalReplacements.isEmpty();
		int bg = active ? 0x3A111820 : 0x24111820;
		g.fill(x, y, x + w, y + h, bg);
		g.renderOutline(x, y, w, h, active ? 0x604F5964 : 0x404F5964);
		if (deleteModalReplacement != null) {
			renderPresetPreviewBox(g, deleteModalReplacement, x + 1, y + 1, h - 2, h - 2);
			String label = LabelPresetStore.displayName(deleteModalReplacement);
			int labelX = x + h + 10;
			int maxW = Math.max(20, w - h - 34);
			if (this.font.width(label) > maxW && maxW > this.font.width("...")) {
				label = this.font.plainSubstrByWidth(label, maxW - this.font.width("...")) + "...";
			}
			g.drawString(this.font, Component.literal(label), labelX, y + (h - this.font.lineHeight) / 2, active ? GlassyTheme.TEXT : GlassyTheme.TEXT_SUBTLE, false);
		}
		drawDownChevron(g, x + w - 18, y + h / 2 - 2, active ? GlassyTheme.TEXT : GlassyTheme.TEXT_SUBTLE);
		if (!deleteModalDropdownOpen || !active) return;
	}

	private void renderDeleteReplacementDropdownMenu(GuiGraphics g, int x, int y, int w, int h, int mouseX, int mouseY) {
		boolean active = !deleteModalReplacements.isEmpty();
		float openT = deleteDropdownAnimationProgress();
		if (openT <= 0.01F || !active) return;
		int rowH = 46;
		int maxVisible = Math.min(4, deleteModalReplacements.size());
		int menuY = y + h + 3;
		int menuH = maxVisible * rowH;
		int maxScroll = Math.max(0, deleteModalReplacements.size() * rowH - menuH);
		deleteModalDropdownScroll = Mth.clamp(deleteModalDropdownScroll, 0.0, maxScroll);
		int visibleH = Math.max(1, (int)Math.round(menuH * openT));
		g.fill(x, menuY, x + w, menuY + visibleH, 0xF011161C);
		g.renderOutline(x, menuY, w, visibleH, 0x90606A75);
		g.enableScissor(x, menuY, x + w, menuY + visibleH);
		int start = Math.max(0, (int)(deleteModalDropdownScroll / rowH));
		int offset = -(int)Math.round(deleteModalDropdownScroll - start * rowH);
		for (int i = start; i < deleteModalReplacements.size(); i++) {
			LabelPreset preset = deleteModalReplacements.get(i);
			int rowY = menuY + offset + (i - start) * rowH;
			if (rowY >= menuY + menuH) break;
			if (rowY + rowH <= menuY) continue;
			boolean hovered = deleteModalDropdownOpen && mouseX >= x && mouseX <= x + w && mouseY >= Math.max(menuY, rowY) && mouseY <= Math.min(menuY + visibleH, rowY + rowH);
			g.fill(x + 1, rowY + 1, x + w - 1, rowY + rowH - 1, hovered ? 0x4A202831 : 0x00111111);
			renderPresetPreviewBox(g, preset, x + 1, rowY + 1, rowH - 2, rowH - 2);
			String label = LabelPresetStore.displayName(preset);
			int maxW = Math.max(20, w - rowH - 14);
			if (this.font.width(label) > maxW && maxW > this.font.width("...")) {
				label = this.font.plainSubstrByWidth(label, maxW - this.font.width("...")) + "...";
			}
			g.drawString(this.font, Component.literal(label), x + rowH + 10, rowY + (rowH - this.font.lineHeight) / 2, GlassyTheme.TEXT, false);
		}
		if (maxScroll > 0) {
			int trackX = x + w - 5;
			int thumbH = Math.max(18, (int)Math.round(menuH * (menuH / (double)(deleteModalReplacements.size() * rowH))));
			int travel = Math.max(1, menuH - thumbH);
			int thumbY = menuY + (int)Math.round((deleteModalDropdownScroll / maxScroll) * travel);
			g.fill(trackX, menuY + 2, trackX + 2, menuY + visibleH - 2, 0x50353D48);
			g.fill(trackX, thumbY, trackX + 2, Math.min(menuY + visibleH, thumbY + thumbH), 0xB0AEB8C4);
		}
		g.disableScissor();
	}

	private void renderModalButton(GuiGraphics g, int x, int y, int w, int h, String label, boolean danger, boolean active, int mouseX, int mouseY) {
		renderModalButton(g, x, y, w, h, label, danger, false, active, mouseX, mouseY);
	}

	private void renderModalButton(GuiGraphics g, int x, int y, int w, int h, String label, boolean danger, boolean primary, boolean active, int mouseX, int mouseY) {
		boolean hovered = active && mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
		int bg = !active
			? GlassyTheme.CONTROL_BG_DISABLED
			: danger
				? (hovered ? 0x60401C1C : 0x40241111)
				: primary
					? (hovered ? 0xC03575D8 : 0xAA1F4D8D)
					: (hovered ? GlassyTheme.CONTROL_BG_HOVER : GlassyTheme.CONTROL_BG);
		int border = danger
			? (active ? 0xFFFF5555 : 0xB0AA3333)
			: primary
				? (active ? GlassyTheme.ACCENT : GlassyTheme.CONTROL_BORDER)
				: (hovered ? GlassyTheme.CONTROL_BORDER_HOVER : GlassyTheme.CONTROL_BORDER);
		int color = danger ? (active ? 0xFFFF6666 : 0xFF7A4D4D) : (active ? GlassyTheme.TEXT : GlassyTheme.TEXT_SUBTLE);
		g.fill(x, y, x + w, y + h, bg);
		g.renderOutline(x, y, w, h, border);
		if (danger) {
			int iconSize = 16;
			int gap = 8;
			int groupW = iconSize + gap + this.font.width(label);
			int groupX = x + (w - groupW) / 2;
			g.blit(RenderPipelines.GUI_TEXTURED, DELETE_ICON, groupX, y + (h - iconSize) / 2, 0.0F, 0.0F, iconSize, iconSize, iconSize, iconSize, color);
			g.drawString(this.font, Component.literal(label), groupX + iconSize + gap, y + (h - this.font.lineHeight) / 2 + 1, color, false);
		} else {
			g.drawCenteredString(this.font, Component.literal(label), x + w / 2, y + (h - this.font.lineHeight) / 2 + 1, color);
		}
	}

	private void renderImportOpenButton(GuiGraphics g, int x, int y, int w, int h, int mouseX, int mouseY) {
		boolean hovered = mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
		int bg = hovered ? GlassyTheme.CONTROL_BG_HOVER : GlassyTheme.CONTROL_BG;
		int border = hovered ? GlassyTheme.ACCENT : GlassyTheme.CONTROL_BORDER_HOVER;
		g.fill(x, y, x + w, y + h, bg);
		g.renderOutline(x, y, w, h, border);
		int iconSize = 16;
		String label = "Open File...";
		int gap = 7;
		int groupW = iconSize + gap + this.font.width(label);
		int groupX = x + (w - groupW) / 2;
		int iconY = y + (h - iconSize) / 2;
		g.blit(RenderPipelines.GUI_TEXTURED, FOLDER_OPEN_ICON, groupX, iconY, 0.0F, 0.0F, iconSize, iconSize, iconSize, iconSize, 0xFFE8EEF6);
		g.drawString(this.font, Component.literal(label), groupX + iconSize + gap, y + (h - this.font.lineHeight) / 2 + 1, GlassyTheme.TEXT, false);
	}

	private static void drawDashedOutline(GuiGraphics g, int x, int y, int w, int h, int color) {
		int dash = 5;
		int gap = 4;
		for (int px = x; px < x + w; px += dash + gap) {
			g.fill(px, y, Math.min(px + dash, x + w), y + 1, color);
			g.fill(px, y + h - 1, Math.min(px + dash, x + w), y + h, color);
		}
		for (int py = y; py < y + h; py += dash + gap) {
			g.fill(x, py, x + 1, Math.min(py + dash, y + h), color);
			g.fill(x + w - 1, py, x + w, Math.min(py + dash, y + h), color);
		}
	}

	private void drawModalCloseX(GuiGraphics g, int x, int y, int mouseX, int mouseY) {
		int color = mouseX >= x - 6 && mouseX <= x + 14 && mouseY >= y - 6 && mouseY <= y + 14 ? 0xFFFFFFFF : GlassyTheme.TEXT_MUTED;
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		for (int i = 0; i < 13; i++) {
			g.fill(i, i, i + 2, i + 2, color);
			g.fill(12 - i, i, 14 - i, i + 2, color);
		}
		g.pose().popMatrix();
	}

	private static void drawDownChevron(GuiGraphics g, int x, int y, int color) {
		g.fill(x, y, x + 10, y + 2, color);
		g.fill(x + 2, y + 2, x + 8, y + 4, color);
		g.fill(x + 4, y + 4, x + 6, y + 6, color);
	}

	private static String formatWaypointCount(int count) {
		return count + " waypoint" + (count == 1 ? "" : "s");
	}

	private static float smoothAnimationProgress(long startedAtMs, long durationMs) {
		if (!WwAnimations.enabled()) return 1.0F;
		if (startedAtMs <= 0L || durationMs <= 0L) return 1.0F;
		float t = (System.currentTimeMillis() - startedAtMs) / (float)durationMs;
		t = Mth.clamp(t, 0.0F, 1.0F);
		return t * t * (3.0F - 2.0F * t);
	}

	private void renderDragDots(GuiGraphics g, int x, int y, int color) {
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 2; col++) {
				int px = x + col * 8;
				int py = y + row * 8;
				g.fill(px, py, px + 4, py + 4, color);
			}
		}
	}

	private void renderCreateFromNameField(GuiGraphics g) {
		int fieldW = createNameFieldW();
		int fieldX = createNameFieldX(fieldW);
		int fieldY = createNameFieldY();
		g.drawString(this.font, Component.literal("Preset name"), fieldX, fieldY - 14, GlassyTheme.TEXT_SUBTLE, false);
		String current = createNameBox != null ? createNameBox.getValue() : presetNameDraft;
		String count = (current != null ? current.length() : 0) + "/32";
		g.drawString(this.font, Component.literal(count), fieldX + fieldW + 8, fieldY + 6, GlassyTheme.TEXT_MUTED, false);
		if (validationError != null && !validationError.isBlank()) {
			g.drawString(this.font, Component.literal(validationError), fieldX, fieldY + NAME_FIELD_H + 6, 0xFFFF8A8A, false);
		}
	}

	private void renderBuiltInPresetCard(
		GuiGraphics g,
		BuiltInPresets.Definition def,
		int x,
		int y,
		int w,
		int h,
		boolean selected,
		boolean hovered
	) {
		int bg = selected ? 0x5A111B29 : (hovered ? 0x4A202831 : 0x3813171B);
		int border = selected ? GlassyTheme.ACCENT : (hovered ? GlassyTheme.CONTROL_BORDER_HOVER : 0x604F5964);
		g.fill(x, y, x + w, y + h, bg);
		g.renderOutline(x, y, w, h, border);
		int previewH = Math.max(58, h - 44);
		renderChecker(g, x + 1, y + 1, w - 2, previewH, 8);
		renderBuiltInPresetPreview(g, def, x + 8, y + 10, w - 16, Math.max(34, previewH - 14));
		String label = def != null ? def.displayName() : "";
		int maxLabelW = Math.max(20, w - 14);
		if (this.font.width(label) > maxLabelW && maxLabelW > this.font.width("...")) {
			label = this.font.plainSubstrByWidth(label, maxLabelW - this.font.width("...")) + "...";
		}
		g.drawCenteredString(this.font, Component.literal(label), x + w / 2, y + h - 22, selected ? GlassyTheme.TEXT : GlassyTheme.TEXT_MUTED);
	}

	private void renderSelectedBuiltInPanel(GuiGraphics g, int x, int y, int w, int h) {
		BuiltInPresets.Definition def = selectedBuiltIn;
		g.fill(x, y, x + w, y + h, 0x4213171B);
		g.renderOutline(x, y, w, h, 0x604F5964);
		int iconX = x + 24;
		int iconY = y + 19;
		drawSparkIcon(g, iconX, iconY, GlassyTheme.TEXT);
		String title = def != null ? def.displayName() : "Select a preset";
		int textX = x + 68;
		drawScaledString(g, title, textX, y + 13, 1.18F, GlassyTheme.TEXT);
		g.drawString(this.font, Component.literal(descriptionForBuiltIn(def)), textX, y + 33, GlassyTheme.TEXT_MUTED, false);
	}

	private void renderBuiltInPresetPreview(GuiGraphics g, BuiltInPresets.Definition def, int x, int y, int w, int h) {
		if (def == null) return;
		LabelComposition comp = def.factory().get();
		LabelGlobals globals = def.globalsFactory().get();
		renderPresetPreviewFit(g, comp, globals, x, y, w, h, 50);
	}

	private void renderPresetPreviewFit(GuiGraphics g, LabelComposition comp, LabelGlobals globals, int x, int y, int w, int h, int distanceBlocks) {
		if (comp == null || w <= 0 || h <= 0) return;
		WwConfig cfg = wWaypointsClient.getConfig();
		if (cfg == null) return;
		createPreviewWaypoint.setName("wWaypoint");
		createPreviewWaypoint.setColor(globals != null ? globals.previewColorRgb : 0x4CAEFF);
		createPreviewWaypoint.setIconId("minecraft:grass_block");
		createPreviewWaypoint.setLabelType(Waypoint.LabelType.STYLIST);
		createPreviewWaypoint.setIconLabelMode(Waypoint.IconLabelMode.BLOCK);
		createPreviewWaypoint.setLabelGlobals(globals);
		WaypointOverlayLabelRenderer.CompositionLayout layout = WaypointOverlayLabelRenderer.layoutLabelComposition(this.font, cfg, comp, createPreviewWaypoint, distanceBlocks);
		float minX = Float.POSITIVE_INFINITY;
		float minY = Float.POSITIVE_INFINITY;
		float maxX = Float.NEGATIVE_INFINITY;
		float maxY = Float.NEGATIVE_INFINITY;
		if (layout != null) {
			for (WaypointOverlayLabelRenderer.CompositionElementLayout element : layout.elements) {
				if (element == null) continue;
				if (element.bgRect != null) {
					minX = Math.min(minX, element.bgRect.x);
					minY = Math.min(minY, element.bgRect.y);
					maxX = Math.max(maxX, element.bgRect.right());
					maxY = Math.max(maxY, element.bgRect.bottom());
				}
				if (element.contentRect != null) {
					minX = Math.min(minX, element.contentRect.x);
					minY = Math.min(minY, element.contentRect.y);
					maxX = Math.max(maxX, element.contentRect.right());
					maxY = Math.max(maxY, element.contentRect.bottom());
				}
			}
		}
		if (!Float.isFinite(minX) || !Float.isFinite(minY) || !Float.isFinite(maxX) || !Float.isFinite(maxY)) {
			minX = -12.0F;
			minY = -12.0F;
			maxX = 12.0F;
			maxY = 12.0F;
		}
		float boundsW = Math.max(1.0F, maxX - minX);
		float boundsH = Math.max(1.0F, maxY - minY);
		float fit = Math.min(w / boundsW, h / boundsH);
		fit = Mth.clamp(fit, 0.22F, 3.0F);
		float cx = (minX + maxX) * 0.5F;
		float cy = (minY + maxY) * 0.5F;
		g.pose().pushMatrix();
		g.pose().translate(x + w / 2.0F, y + h / 2.0F);
		g.pose().scale(fit, fit);
		WaypointOverlayLabelRenderer.renderCompositionPreview(g, this.font, this.minecraft, cfg, comp, createPreviewWaypoint, -cx, -cy, distanceBlocks, 1.0F);
		g.pose().popMatrix();
	}

	private void drawScaledString(GuiGraphics g, String text, int x, int y, float scale, int color) {
		if (text == null || text.isBlank()) return;
		float s = Math.max(0.5F, scale);
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(s, s);
		g.drawString(this.font, Component.literal(text), 0, 0, color, false);
		g.pose().popMatrix();
	}

	private static void renderChecker(GuiGraphics g, int x, int y, int w, int h, int tile) {
		if (w <= 0 || h <= 0) return;
		int t = Math.max(4, tile);
		for (int yy = y; yy < y + h; yy += t) {
			for (int xx = x; xx < x + w; xx += t) {
				boolean alt = ((xx - x) / t + (yy - y) / t & 1) == 0;
				g.fill(xx, yy, Math.min(x + w, xx + t), Math.min(y + h, yy + t), alt ? 0x38363F47 : 0x302C343C);
			}
		}
	}

	private static void drawSparkIcon(GuiGraphics g, int x, int y, int color) {
		g.fill(x + 6, y, x + 8, y + 14, color);
		g.fill(x, y + 6, x + 14, y + 8, color);
		g.fill(x + 18, y + 2, x + 20, y + 10, color);
		g.fill(x + 15, y + 5, x + 23, y + 7, color);
		g.fill(x + 13, y + 14, x + 15, y + 20, color);
		g.fill(x + 11, y + 16, x + 17, y + 18, color);
	}

	private static String descriptionForBuiltIn(BuiltInPresets.Definition def) {
		if (def == null) return "Choose a built-in preset to continue.";
		return switch (def.builtInId()) {
			case "builtin.icon" -> "Displays an icon above the distance label.";
			case "builtin.text" -> "Displays waypoint text above the distance label.";
			case "builtin.icon_colored" -> "Displays a colored icon above the distance label.";
			case "builtin.text_colored" -> "Displays colored waypoint text above the distance label.";
			case "builtin.simple" -> "Displays a compact simple marker style.";
			default -> "Uses this built-in preset as a starting point.";
		};
	}

	private String titleText() {
		return "Waypoint Presets";
	}

	private void renderStatus(GuiGraphics g) {
		if (!hasActiveStatus()) {
			return;
		}
		int x = panelX + PAD;
		int y = myPresetFooterTextY();
		int maxW = Math.max(40, panelW - PAD * 2 - 292);
		String s = statusMessage;
		if (this.font.width(s) > maxW && maxW > this.font.width("...")) {
			s = this.font.plainSubstrByWidth(s, maxW - this.font.width("...")) + "...";
		}
		g.drawString(this.font, Component.literal(s), x, y, statusColor, false);
	}

	private void renderMyPresetSubtitle(GuiGraphics g) {
		int contentX = panelX + PAD + 8;
		int subtitleY = panelY + HEADER_H + 18;
		g.drawString(this.font, Component.literal("Manage, reorder, and share your waypoint presets."), contentX, subtitleY, GlassyTheme.TEXT_MUTED, false);
	}

	private void renderMyPresetFooterHint(GuiGraphics g) {
		if (hasActiveStatus()) return;
		int contentX = panelX + PAD + 8;
		String hint = "Drag and drop to reorder presets.";
		int doneW = 80;
		int createW = 104;
		int importW = 88;
		int gap = 7;
		int actionLeft = panelX + panelW - PAD - doneW - gap - createW - gap - importW;
		int maxHintW = Math.max(40, actionLeft - contentX - 14);
		if (this.font.width(hint) > maxHintW && maxHintW > this.font.width("...")) {
			hint = this.font.plainSubstrByWidth(hint, maxHintW - this.font.width("...")) + "...";
		}
		g.drawString(this.font, Component.literal(hint), contentX, myPresetFooterTextY(), GlassyTheme.TEXT_MUTED, false);
	}

	private void renderMyPresetReservedZoneCovers(GuiGraphics g) {
		int fill = 0xF00B0D10;
		int left = panelX + 1;
		int right = panelX + panelW - 1;
		g.fill(left, panelY + HEADER_H, right, myPresetRowsTop(), fill);
		g.fill(left, myPresetRowsBottom(), right, panelY + panelH - 1, fill);
		renderMyPresetSubtitle(g);
		if (hasActiveStatus()) {
			renderStatus(g);
		} else {
			renderMyPresetFooterHint(g);
		}
	}

	private boolean hasActiveStatus() {
		return statusMessage != null && !statusMessage.isBlank() && System.currentTimeMillis() <= statusMessageUntilMs;
	}

	private int myPresetFooterTextY() {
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
		if (mouseX < layout.nameX - 8 || mouseX > layout.nameRight + 8) return -1;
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
		int handleRight = layout.previewX + layout.previewSize + 8;
		if (mouseX < layout.rowX || mouseX > handleRight) return -1;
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

	private int myPresetRowTop(int index) {
		return myPresetRowsTop() + index * MY_PRESET_ROW_H - (int)Math.round(myPresetsScroll);
	}

	private int visualMyPresetIndex(int index, LabelPreset preset) {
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

	private int myPresetRowsTop() {
		return panelY + HEADER_H + 42;
	}

	private int myPresetRowsBottom() {
		return panelY + panelH - PAD - MY_PRESET_FOOTER_BUTTON_H - 30;
	}

	private double myPresetMaxScroll() {
		int viewportH = Math.max(1, myPresetRowsBottom() - myPresetRowsTop());
		int contentH = Math.max(0, myRows.size() * MY_PRESET_ROW_H);
		return Math.max(0, contentH - viewportH);
	}

	private double animatedMyPresetRowY(LabelPreset preset, int targetY) {
		if (preset == null || preset.id == null) {
			return targetY;
		}
		if (!WwAnimations.enabled()) {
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

	private void pruneMyPresetAnimations() {
		Set<String> ids = new HashSet<>();
		for (LabelPreset preset : myRows) {
			if (preset != null && preset.id != null) ids.add(preset.id);
		}
		myPresetAnimatedRows.keySet().removeIf(id -> !ids.contains(id));
	}

	private void renderMyPresetScrollbar(GuiGraphics g, int rowsTop, int rowsBottom) {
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

	private int myPresetScrollbarTrackX() {
		return panelX + panelW - PAD - 6;
	}

	private int myPresetScrollbarTrackH() {
		return Math.max(24, myPresetRowsBottom() - myPresetRowsTop());
	}

	private int myPresetScrollbarThumbH() {
		int trackH = myPresetScrollbarTrackH();
		int contentH = Math.max(1, myRows.size() * MY_PRESET_ROW_H);
		return Math.max(24, (int)Math.round(trackH * (trackH / (double)contentH)));
	}

	private int myPresetScrollbarThumbY() {
		double maxScroll = myPresetMaxScroll();
		int trackY = myPresetRowsTop();
		int trackH = myPresetScrollbarTrackH();
		int thumbH = myPresetScrollbarThumbH();
		int thumbTravel = Math.max(1, trackH - thumbH);
		return trackY + (int)Math.round((maxScroll <= 0.5 ? 0.0 : myPresetsScroll / maxScroll) * thumbTravel);
	}

	private void scrollMyPresetsToThumb(double thumbY) {
		double maxScroll = myPresetMaxScroll();
		if (maxScroll <= 0.5) return;
		int trackY = myPresetRowsTop();
		int trackH = myPresetScrollbarTrackH();
		int thumbH = myPresetScrollbarThumbH();
		int thumbTravel = Math.max(1, trackH - thumbH);
		double clampedThumbY = Mth.clamp(thumbY, trackY, trackY + thumbTravel);
		myPresetsScroll = Mth.clamp(((clampedThumbY - trackY) / thumbTravel) * maxScroll, 0.0, maxScroll);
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
				} else if (widget instanceof GlassyTextureButton textureButton) {
					textureButton.setVerticalClip(rowsTop, rowsBottom);
				}
			}
		}
	}

	private void renderMyPresetDragPreview(GuiGraphics g, int mouseY, int nameW) {
		if (draggingPresetId == null || !dragMoved) return;
		MyPresetRowLayout layout = myPresetRowLayout();
		int rowX = layout.rowX;
		int rowW = layout.rowW;
		int targetY = myPresetRowTop(Math.max(0, dragTargetIndex));
		g.fill(rowX + 4, targetY - 2, rowX + rowW - 4, targetY + 1, GlassyTheme.ACCENT);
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
		g.fill(rowX, y, rowX + rowW, y + MY_PRESET_ROW_H - 4, GlassyTheme.ROW_SELECTED_BG);
		g.renderOutline(rowX, y, rowW, MY_PRESET_ROW_H - 4, GlassyTheme.ACCENT);
		String label = LabelPresetStore.displayNameWithState(dragging);
		if (this.font.width(label) > nameW) {
			label = this.font.plainSubstrByWidth(label, nameW - this.font.width("...")) + "...";
		}
		if (nameW > 0) {
			g.drawString(this.font, Component.literal(label), layout.nameX, y + (MY_PRESET_ROW_H - this.font.lineHeight) / 2 - 1, GlassyTheme.TEXT, false);
		}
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
					deleteModalDropdownScroll = Mth.clamp(deleteModalDropdownScroll - deltaY * 24.0, 0.0, maxScroll);
				}
			}
			return true;
		}
		if (createModalOpen) {
			return true;
		}
		if (importModalOpen) {
			return true;
		}
		if (activeView == View.MY_PRESETS && mx >= panelX && mx <= panelX + panelW && my >= myPresetRowsTop() && my <= myPresetRowsBottom()) {
			double maxScroll = myPresetMaxScroll();
			if (maxScroll > 0.5) {
				myPresetsScroll = Mth.clamp(myPresetsScroll - deltaY * 28.0, 0.0, maxScroll);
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
		myPresetsScroll = Mth.clamp(myPresetsScroll + delta, 0.0, maxScroll);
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
		String json = buildPresetExportJson(preset);
		String defaultFile = defaultPresetExportFileName(preset);
		setStatus("Opening save dialog...", GlassyTheme.TEXT_MUTED);
		Minecraft mc = this.minecraft;
		new Thread(() -> {
			syncLastNativeDialogDirFromConfig();
			Path chosen = openPresetFileDialog("Share Preset", FileDialog.SAVE, defaultFile);
			mc.execute(() -> {
				if (chosen == null) {
					setStatus("Share canceled.", GlassyTheme.TEXT_MUTED);
					return;
				}
				Path out = ensureExtension(chosen, ".wpreset");
				persistLastImportExportDir(out);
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
		setStatus("Opening import dialog...", GlassyTheme.TEXT_MUTED);
		Minecraft mc = this.minecraft;
		new Thread(() -> {
			syncLastNativeDialogDirFromConfig();
			Path chosen = openPresetFileDialog("Import Preset", FileDialog.LOAD, "");
			mc.execute(() -> {
				if (chosen == null) {
					setStatus("Import canceled.", GlassyTheme.TEXT_MUTED);
					return;
				}
				importPresetPath(chosen);
			});
		}, "wwaypoints-preset-import-dialog").start();
	}

	private void importPresetPath(Path path) {
		if (path == null) {
			setStatus("Import canceled.", GlassyTheme.TEXT_MUTED);
			return;
		}
		if (!Files.isRegularFile(path) || !path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".wpreset")) {
			setStatus("Drop a .wpreset file to import.", 0xFFFFC36A);
			return;
		}
		persistLastImportExportDir(path);
		try {
			LabelPreset imported = importPresetFile(path);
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

	private static LabelPreset importPresetFile(Path path) throws Exception {
		if (path == null) return null;
		JsonObject root = GSON.fromJson(Files.readString(path), JsonObject.class);
		if (root == null || !"wwaypoints.labelPreset".equals(jsonString(root, "format", ""))) {
			return null;
		}
		int formatVersion = jsonInt(root, "formatVersion", 0);
		if (formatVersion < 1 || formatVersion > PRESET_EXPORT_FORMAT_VERSION) {
			return null;
		}
		JsonObject data = jsonObject(root, "presetData");
		if (data == null) return null;
		String name = jsonString(data, "name", jsonString(root, "presetName", "Imported Preset"));
		String sourceBuiltInId = jsonString(data, "sourceBuiltInId", null);
		boolean blockRender = jsonBoolean(data, "blockRender", true);
		JsonObject metadata = jsonObject(root, "metadata");
		boolean visibleInLists = metadata == null || jsonBoolean(metadata, "visibleInLists", true);
		LabelGlobals globals = fromJsonObject(data, "globals", LabelGlobals.class);
		if (globals == null) globals = new LabelGlobals();
		LabelComposition composition = fromJsonObject(data, "composition", LabelComposition.class);
		if (composition == null) return null;
		LabelCompositions.migrate(composition);
		JsonObject origin = jsonObject(data, "origin");
		String originBuiltInId = origin != null ? jsonString(origin, "builtInId", null) : null;
		String originPresetId = origin != null ? jsonString(origin, "presetId", null) : null;
		LabelGlobals originGlobals = origin != null ? fromJsonObject(origin, "globals", LabelGlobals.class) : null;
		LabelComposition originComposition = origin != null ? fromJsonObject(origin, "composition", LabelComposition.class) : null;
		if (originComposition != null) {
			LabelCompositions.migrate(originComposition);
		}
		return LabelPresetStore.importPreset(name, sourceBuiltInId, composition, globals, blockRender, visibleInLists, originBuiltInId, originPresetId, originComposition, originGlobals);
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
			if (path != null && Files.isRegularFile(path) && path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".wpreset")) {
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

	private static JsonObject jsonObject(JsonObject object, String key) {
		if (object == null || key == null || !object.has(key)) return null;
		JsonElement element = object.get(key);
		return element != null && element.isJsonObject() ? element.getAsJsonObject() : null;
	}

	private static String jsonString(JsonObject object, String key, String fallback) {
		if (object == null || key == null || !object.has(key)) return fallback;
		JsonElement element = object.get(key);
		if (element == null || element.isJsonNull()) return fallback;
		try {
			return element.getAsString();
		} catch (Exception ignored) {
			return fallback;
		}
	}

	private static int jsonInt(JsonObject object, String key, int fallback) {
		if (object == null || key == null || !object.has(key)) return fallback;
		try {
			return object.get(key).getAsInt();
		} catch (Exception ignored) {
			return fallback;
		}
	}

	private static boolean jsonBoolean(JsonObject object, String key, boolean fallback) {
		if (object == null || key == null || !object.has(key)) return fallback;
		try {
			return object.get(key).getAsBoolean();
		} catch (Exception ignored) {
			return fallback;
		}
	}

	private static <T> T fromJsonObject(JsonObject object, String key, Class<T> type) {
		if (object == null || key == null || type == null || !object.has(key)) return null;
		JsonElement element = object.get(key);
		if (element == null || element.isJsonNull()) return null;
		try {
			return GSON.fromJson(element, type);
		} catch (Exception ignored) {
			return null;
		}
	}

	private void setStatus(String message, int color) {
		this.statusMessage = message != null ? message : "";
		this.statusColor = color;
		this.statusMessageUntilMs = System.currentTimeMillis() + 4000L;
	}

	private static String buildPresetExportJson(LabelPreset preset) {
		JsonObject root = new JsonObject();
		root.addProperty("format", "wwaypoints.labelPreset");
		root.addProperty("formatVersion", PRESET_EXPORT_FORMAT_VERSION);
		root.addProperty("exportedAtMs", System.currentTimeMillis());
		root.addProperty("presetName", preset != null && preset.name != null ? preset.name : "Preset");

		JsonObject data = new JsonObject();
		data.addProperty("name", preset != null && preset.name != null ? preset.name : "Preset");
		if (preset != null && preset.builtInId != null && !preset.builtInId.isBlank()) {
			data.addProperty("sourceBuiltInId", preset.builtInId);
		}
		data.addProperty("blockRender", preset == null || preset.blockRender);
		data.add("globals", GSON.toJsonTree(preset != null && preset.globals != null ? LabelGlobals.copy(preset.globals) : new LabelGlobals()));
		data.add("composition", GSON.toJsonTree(sanitizedExportComposition(preset)));
		JsonObject origin = new JsonObject();
		if (preset != null && preset.originBuiltInId != null && !preset.originBuiltInId.isBlank()) {
			origin.addProperty("builtInId", preset.originBuiltInId);
		}
		if (preset != null && preset.originPresetId != null && !preset.originPresetId.isBlank()) {
			origin.addProperty("presetId", preset.originPresetId);
		}
		origin.add("globals", GSON.toJsonTree(preset != null && preset.originGlobals != null ? LabelGlobals.copy(preset.originGlobals) : null));
		origin.add("composition", GSON.toJsonTree(sanitizedExportOriginComposition(preset)));
		data.add("origin", origin);
		root.add("presetData", data);

		JsonObject metadata = new JsonObject();
		metadata.addProperty("app", "wWaypoints");
		metadata.addProperty("presetFormatVersion", preset != null ? preset.formatVersion : 1);
		metadata.addProperty("visibleInLists", preset == null || preset.visibleInLists);
		root.add("metadata", metadata);
		return GSON.toJson(root);
	}

	private static Object sanitizedExportComposition(LabelPreset preset) {
		if (preset == null || preset.composition == null) return null;
		var composition = LabelCompositions.deepCopy(preset.composition);
		sanitizeCompositionForExport(composition);
		return composition;
	}

	private static Object sanitizedExportOriginComposition(LabelPreset preset) {
		if (preset == null || preset.originComposition == null) return null;
		var composition = LabelCompositions.deepCopy(preset.originComposition);
		sanitizeCompositionForExport(composition);
		return composition;
	}

	private static void sanitizeCompositionForExport(com.wwaypoints.client.label.compose.LabelComposition composition) {
		if (composition == null) return;
		if (composition.icon != null && composition.icon.customIconFile != null && !composition.icon.customIconFile.isBlank()) {
			composition.icon.customIconFile = portableCustomIconFile(composition.icon.customIconFile);
			if (composition.icon.customIconFile.isBlank() && composition.icon.source == IconElement.Source.CUSTOM) {
				composition.icon.source = IconElement.Source.FIRST_LETTER;
			}
		}
	}

	private static String portableCustomIconFile(String value) {
		if (value == null || value.isBlank()) return "";
		String s = value.trim().replace('\\', '/');
		int slash = s.lastIndexOf('/');
		if (slash >= 0) {
			s = s.substring(slash + 1);
		}
		if (s.contains(":")) {
			int colon = s.lastIndexOf(':');
			s = colon >= 0 && colon + 1 < s.length() ? s.substring(colon + 1) : "";
		}
		return s.replaceAll("[\\\\/]", "").trim();
	}

	private static String defaultPresetExportFileName(LabelPreset preset) {
		String base = preset != null && preset.name != null && !preset.name.isBlank() ? preset.name.trim() : "Preset";
		base = base.replaceAll("[\\\\/:*?\"<>|]", "_").replaceAll("\\s+", " ").trim();
		if (base.isBlank()) base = "Preset";
		return base + ".wpreset";
	}

	private static Path ensureExtension(Path path, String ext) {
		if (path == null || ext == null || ext.isBlank()) return path;
		String name = path.getFileName() != null ? path.getFileName().toString() : "";
		return name.toLowerCase(Locale.ROOT).endsWith(ext.toLowerCase(Locale.ROOT)) ? path : path.resolveSibling(name + ext);
	}

	private static Path openPresetFileDialog(String title, int mode, String defaultFile) {
		FileDialogPick tiny = openTinyPresetFileDialog(title, mode, defaultFile);
		if (tiny.isPicked()) return tiny.path();
		if (tiny.isCanceled()) return null;
		FileDialogPick awt = openAwtPresetFileDialog(title, mode, defaultFile);
		if (awt.isPicked()) return awt.path();
		return awt.isCanceled() ? null : openSwingPresetFileDialog(title, mode, defaultFile);
	}

	private static FileDialogPick openTinyPresetFileDialog(String title, int mode, String defaultFile) {
		try {
			Path initial = lastNativeDialogDir;
			if (initial == null) {
				try {
					initial = WwPaths.baseDir();
				} catch (Exception ignored) {
				}
			}
			String initialDir = initial != null ? initial.toAbsolutePath().toString() : null;
			String[] patterns = new String[]{"*.wpreset"};
			String filterDesc = "wWaypoints preset (*.wpreset)";
			String chosen;
			try (MemoryStack stack = MemoryStack.stackPush()) {
				PointerBuffer filterPatterns = stack.mallocPointer(patterns.length);
				for (String pattern : patterns) {
					filterPatterns.put(MemoryUtil.memAddress(stack.UTF8(pattern)));
				}
				filterPatterns.flip();
				if (mode == FileDialog.LOAD) {
					chosen = TinyFileDialogs.tinyfd_openFileDialog(title, initialDir, filterPatterns, filterDesc, false);
				} else {
					String suggested = defaultFile != null && !defaultFile.isBlank() ? defaultFile : "Preset.wpreset";
					if (!suggested.toLowerCase(Locale.ROOT).endsWith(".wpreset")) {
						suggested += ".wpreset";
					}
					String defaultPath = initialDir != null ? Path.of(initialDir).resolve(suggested).toString() : suggested;
					chosen = TinyFileDialogs.tinyfd_saveFileDialog(title, defaultPath, filterPatterns, filterDesc);
				}
			}
			if (chosen == null || chosen.isBlank()) return FileDialogPick.canceled();
			Path picked = Path.of(chosen);
			Path parent = picked.toAbsolutePath().getParent();
			if (parent != null) lastNativeDialogDir = parent;
			return FileDialogPick.picked(picked);
		} catch (Throwable ignored) {
			return FileDialogPick.failed();
		}
	}

	private static FileDialogPick openAwtPresetFileDialog(String title, int mode, String defaultFile) {
		AtomicReference<Path> chosen = new AtomicReference<>(null);
		AtomicBoolean canceled = new AtomicBoolean(false);
		try {
			if (GraphicsEnvironment.isHeadless()) return FileDialogPick.failed();
			EventQueue.invokeAndWait(() -> {
				Frame owner = new Frame();
				owner.setUndecorated(true);
				owner.setAlwaysOnTop(true);
				try {
					owner.setVisible(true);
					owner.toFront();
					owner.requestFocus();
				} catch (Exception ignored) {
				}
				FileDialog dialog = new FileDialog(owner, title, mode);
				try {
					dialog.setAlwaysOnTop(true);
					dialog.setModal(true);
					if (lastNativeDialogDir != null) {
						dialog.setDirectory(lastNativeDialogDir.toAbsolutePath().toString());
					}
					if (defaultFile != null && !defaultFile.isBlank()) {
						dialog.setFile(defaultFile);
					}
					dialog.setFilenameFilter((dir, name) -> mode == FileDialog.SAVE || (name != null && name.toLowerCase(Locale.ROOT).endsWith(".wpreset")));
					dialog.setVisible(true);
					String file = dialog.getFile();
					String dir = dialog.getDirectory();
					if (file == null || dir == null) {
						canceled.set(true);
						return;
					}
					Path picked = Path.of(dir).resolve(file);
					chosen.set(picked);
					Path parent = picked.toAbsolutePath().getParent();
					if (parent != null) lastNativeDialogDir = parent;
				} finally {
					dialog.dispose();
					owner.dispose();
				}
			});
		} catch (Throwable ignored) {
			return FileDialogPick.failed();
		}
		Path picked = chosen.get();
		if (picked != null) return FileDialogPick.picked(picked);
		return canceled.get() ? FileDialogPick.canceled() : FileDialogPick.failed();
	}

	private static Path openSwingPresetFileDialog(String title, int mode, String defaultFile) {
		try {
			if (GraphicsEnvironment.isHeadless()) return null;
			JFileChooser chooser = new JFileChooser();
			if (lastNativeDialogDir != null) {
				chooser.setCurrentDirectory(lastNativeDialogDir.toFile());
			}
			chooser.setDialogTitle(title);
			chooser.setFileFilter(new FileNameExtensionFilter("wWaypoints preset (*.wpreset)", "wpreset"));
			if (mode == FileDialog.SAVE && defaultFile != null && !defaultFile.isBlank()) {
				chooser.setSelectedFile(Path.of(defaultFile).toFile());
			}
			int result = mode == FileDialog.SAVE ? chooser.showSaveDialog(null) : chooser.showOpenDialog(null);
			if (result != JFileChooser.APPROVE_OPTION || chooser.getSelectedFile() == null) return null;
			Path picked = chooser.getSelectedFile().toPath();
			Path parent = picked.toAbsolutePath().getParent();
			if (parent != null) lastNativeDialogDir = parent;
			return picked;
		} catch (Throwable ignored) {
			return null;
		}
	}

	private static void syncLastNativeDialogDirFromConfig() {
		WwConfig cfg = wWaypointsClient.getConfig();
		if (cfg != null && cfg.importExportLastFolder != null && !cfg.importExportLastFolder.isBlank()) {
			try {
				lastNativeDialogDir = Path.of(cfg.importExportLastFolder);
			} catch (Exception ignored) {
			}
		}
	}

	private static void persistLastImportExportDir(Path pickedFile) {
		if (pickedFile == null) return;
		Path dir = pickedFile.toAbsolutePath().getParent();
		if (dir == null) return;
		lastNativeDialogDir = dir;
		WwConfig cfg = wWaypointsClient.getConfig();
		if (cfg != null) {
			cfg.importExportLastFolder = dir.toString();
			wWaypointsClient.saveConfig();
		}
	}

	private enum FileDialogPickKind {
		PICKED,
		CANCELED,
		FAILED
	}

	private record FileDialogPick(FileDialogPickKind kind, Path path) {
		private static FileDialogPick picked(Path path) {
			return new FileDialogPick(FileDialogPickKind.PICKED, path);
		}

		private static FileDialogPick canceled() {
			return new FileDialogPick(FileDialogPickKind.CANCELED, null);
		}

		private static FileDialogPick failed() {
			return new FileDialogPick(FileDialogPickKind.FAILED, null);
		}

		private boolean isPicked() {
			return kind == FileDialogPickKind.PICKED && path != null;
		}

		private boolean isCanceled() {
			return kind == FileDialogPickKind.CANCELED;
		}
	}

	private record MyPresetRowLayout(
		int rowX,
		int rowW,
		int dragX,
		int previewX,
		int previewSize,
		int nameX,
		int nameRight,
		int visibilityX,
		int visibilityW,
		int editX,
		int editW,
		int shareX,
		int shareW,
		int deleteX,
		int deleteW
	) {
	}

	private static final class OffsetEditBox extends EditBox {
		private final int textYOffset;

		private OffsetEditBox(net.minecraft.client.gui.Font font, int x, int y, int width, int height, Component message, int textYOffset) {
			super(font, x, y, width, height, message);
			this.textYOffset = textYOffset;
		}

		@Override
		public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float delta) {
			if (guiGraphics != null && textYOffset != 0) {
				guiGraphics.pose().pushMatrix();
				guiGraphics.pose().translate(0.0F, textYOffset);
				super.renderWidget(guiGraphics, mouseX, mouseY, delta);
				guiGraphics.pose().popMatrix();
			} else {
				super.renderWidget(guiGraphics, mouseX, mouseY, delta);
			}
		}
	}

	private final class MyPresetViewportCover extends AbstractWidget {
		private MyPresetViewportCover() {
			super(panelX, panelY + HEADER_H, panelW, panelH - HEADER_H, Component.empty());
			this.active = false;
		}

		@Override
		public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
			renderMyPresetReservedZoneCovers(g);
		}

		@Override
		protected void updateWidgetNarration(net.minecraft.client.gui.narration.NarrationElementOutput out) {
		}
	}

	private final class CreateFromModalCover extends AbstractWidget {
		private CreateFromModalCover() {
			super(panelX, panelY, panelW, panelH, Component.empty());
			this.active = false;
		}

		@Override
		protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
			renderCreateFromView(g, renderMouseX, renderMouseY);
		}

		@Override
		protected void updateWidgetNarration(net.minecraft.client.gui.narration.NarrationElementOutput out) {
		}
	}

	private final class ImportModalCover extends AbstractWidget {
		private ImportModalCover() {
			super(panelX, panelY, panelW, panelH, Component.empty());
			this.active = false;
		}

		@Override
		protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
			renderImportModal(g, renderMouseX, renderMouseY);
		}

		@Override
		protected void updateWidgetNarration(net.minecraft.client.gui.narration.NarrationElementOutput out) {
		}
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
			float modalT = smoothAnimationProgress(createModalOpenedAtMs, 170L);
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

	private static final class PresetActionButton extends net.minecraft.client.gui.components.AbstractWidget {
		private final Identifier icon;
		private final Runnable onPress;
		private final boolean danger;
		private boolean pressedVisual;
		private int clipTop = Integer.MIN_VALUE;
		private int clipBottom = Integer.MAX_VALUE;

		private PresetActionButton(int x, int y, int width, int height, Component label, Identifier icon, Runnable onPress, boolean danger) {
			super(x, y, width, height, label != null ? label : Component.empty());
			this.icon = icon;
			this.onPress = onPress;
			this.danger = danger;
		}

		private void setVerticalClip(int top, int bottom) {
			this.clipTop = top;
			this.clipBottom = bottom;
		}

		private void clearVerticalClip() {
			this.clipTop = Integer.MIN_VALUE;
			this.clipBottom = Integer.MAX_VALUE;
		}

		@Override
		public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
			if (event != null && this.active && this.visible && event.button() == 0 && this.isMouseOver(event.x(), event.y()) && event.y() >= this.clipTop && event.y() <= this.clipBottom) {
				this.pressedVisual = true;
				Minecraft mc = Minecraft.getInstance();
				if (mc != null) {
					this.playDownSound(mc.getSoundManager());
				}
				if (this.onPress != null) {
					this.onPress.run();
				}
				return true;
			}
			return super.mouseClicked(event, doubleClick);
		}

		@Override
		public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
			if (event != null && event.button() == 0) {
				this.pressedVisual = false;
			}
			return super.mouseReleased(event);
		}

		@Override
		protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
			int x = this.getX();
			int y = this.getY();
			int w = this.getWidth();
			int h = this.getHeight();
			int bg = !this.active ? GlassyTheme.CONTROL_BG_DISABLED : (this.pressedVisual && this.isHovered ? 0x60303030 : (this.isHovered ? GlassyTheme.CONTROL_BG_HOVER : GlassyTheme.CONTROL_BG));
			int border = this.danger
				? (this.isHovered && this.active ? 0xFFFF5555 : 0xB0AA3333)
				: (this.isHovered && this.active ? GlassyTheme.CONTROL_BORDER_HOVER : GlassyTheme.CONTROL_BORDER);
			int textColor = this.danger ? (this.active ? 0xFFFF6666 : 0xFF7A4D4D) : (this.active ? GlassyTheme.TEXT : GlassyTheme.TEXT_SUBTLE);
			int iconTint = this.danger ? (this.active ? 0xFFFF6666 : 0xFF7A4D4D) : (this.active ? 0xFFE8EEF6 : 0xFF6D7680);
			g.fill(x, y, x + w, y + h, bg);
			g.renderOutline(x, y, w, h, border);
			g.hLine(x + 1, x + w - 2, y + 1, 0x16FFFFFF);
			if (this.icon != null) {
				int iconSize = 16;
				int ix = x + 10;
				int iy = y + (h - iconSize) / 2;
				g.blit(RenderPipelines.GUI_TEXTURED, this.icon, ix, iy, 0.0F, 0.0F, iconSize, iconSize, iconSize, iconSize, iconTint);
			}
			Minecraft mc = Minecraft.getInstance();
			if (mc != null) {
				String label = this.getMessage() != null ? this.getMessage().getString() : "";
				int textX = x + 32;
				int maxW = Math.max(0, x + w - 7 - textX);
				if (mc.font.width(label) > maxW && maxW > mc.font.width("...")) {
					label = mc.font.plainSubstrByWidth(label, maxW - mc.font.width("...")) + "...";
				}
				g.drawString(mc.font, Component.literal(label), textX, y + Math.max(0, (h - mc.font.lineHeight) / 2) + 1, textColor, false);
			}
		}

		@Override
		protected void updateWidgetNarration(net.minecraft.client.gui.narration.NarrationElementOutput out) {
			out.add(net.minecraft.client.gui.narration.NarratedElementType.TITLE, this.getMessage());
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
