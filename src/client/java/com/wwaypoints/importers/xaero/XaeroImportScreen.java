package com.wwaypoints.importers.xaero;

import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.screen.UiConfigValues;
import com.wwaypoints.client.UiScale;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import com.wwaypoints.client.screen.CustomIconPickerScreen;
import com.wwaypoints.client.screen.UiButton;
import com.wwaypoints.client.screen.UiDropdown;
import com.wwaypoints.client.screen.UiIconButton;
import com.wwaypoints.client.screen.UiTheme;
import com.wwaypoints.client.screen.UiToggle;
import com.wwaypoints.client.screen.IconPickerScreen;
import com.wwaypoints.client.screen.ScreenPopupHost;
import com.wwaypoints.WaypointsClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.ArrayList;
import java.util.concurrent.CompletableFuture;

public final class XaeroImportScreen extends com.wwaypoints.client.compat.CompatScreen {
	private static final int HEADER_H = 24;
	private static final int PAD = 12;
	private static final int ROW_H = 20;
	private static final int GAP = 6;

	private static final int LIST_HEADER_H = 22;
	private static final int LIST_ROW_H = 18;
	private static final int LIST_CONTENT_PAD_X = 8;
	private static final int LIST_CONTENT_PAD_Y = 6;

	private final Screen parent;
	private float screenScale = 1.0f;

	private XaeroWaypointImporter.ScanResult scan;
	private boolean scanning;
	private String status;

	private enum ImportSource {
		CURRENT_WORLD,
		OTHER_WORLDS
	}

	private ImportSource importSource = ImportSource.CURRENT_WORLD;
	private XaeroWaypointImporter.DuplicateMode duplicateMode = XaeroWaypointImporter.DuplicateMode.SKIP;
	private boolean createImportedFolder = true;
	private String importedFolderName = "Xaero Import";
	private boolean addBlockDisplays;
	private String selectedLabelPresetId = "";
	private XaeroWaypointImporter.IconMode iconMode = XaeroWaypointImporter.IconMode.INITIAL;
	private XaeroWaypointImporter.BlockIconMode blockIconMode = XaeroWaypointImporter.BlockIconMode.WAYPOINT_BLOCK;
	private String fixedBlockIconId = "minecraft:grass_block";
	private String customIconFile = "";
	private XaeroWaypointImporter.LabelHeightSource labelHeightSource = XaeroWaypointImporter.LabelHeightSource.PRESET;

	private List<XaeroWaypointImporter.Profile> profiles = List.of();
	private int selectedProfileIndex = -1;
	private int listScroll;

	private int panelX;
	private int panelY;
	private int panelW;
	private int panelH;
	private int listX;
	private int listY;
	private int listW;
	private int listH;
	private int optionsX;
	private int optionsY;
	private int optionsW;
	private int optionsH;

	private final List<RowLabel> rowLabels = new ArrayList<>();
	private int addBlockTipX;
	private int addBlockTipY;
	private int addBlockTipW;
	private int addBlockTipH;

	private UiButton importButton;

	private record RowLabel(String text, int x, int y) {}

	public XaeroImportScreen(Screen parent) {
		super(Component.literal("Import Xaero Minimap Waypoints"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		resetModalState();
		configurePanelLayout();
		int optionEndY = initImportOptions();
		initProfileListAndFooter(optionEndY);
		refreshScanState();
	}

	private void resetModalState() {
		this.clearWidgets();
		rowLabels.clear();
		addBlockTipX = addBlockTipY = addBlockTipW = addBlockTipH = 0;
		UiDropdown.closeAnyMenu();
	}

	private void configurePanelLayout() {
		Minecraft mc = Minecraft.getInstance();
		screenScale = UiScale.menuScaleFactor(mc, WaypointsClient.getConfig());
		int actualW = mc.getWindow().getGuiScaledWidth();
		int actualH = mc.getWindow().getGuiScaledHeight();
		this.width = Math.max(1, Math.round(actualW / screenScale));
		this.height = Math.max(1, Math.round(actualH / screenScale));
		normalizePresetSelection();

		int margin = 16;
		int desiredH = HEADER_H
			+ PAD
			+ 28
			+ (ROW_H * optionRowCount()) + (GAP * Math.max(0, optionRowCount() - 1))
			+ 148
			+ GAP + 14
			+ GAP + ROW_H
			+ PAD;
		panelW = Math.min(760, Math.max(560, this.width - margin * 2));
		panelH = Math.min(Math.max(1, this.height - margin * 2), Math.max(320, desiredH));
		panelX = (this.width - panelW) / 2;
		panelY = (this.height - panelH) / 2;
		optionsX = panelX + PAD;
		optionsY = panelY + HEADER_H + 8;
		optionsW = panelW - PAD * 2;
	}

	private int optionRowCount() {
		LabelPreset selectedPreset = LabelPresetStore.findById(selectedLabelPresetId);
		boolean presetHasIcon = XaeroWaypointImporter.presetHasVisibleIcon(selectedPreset);
		return 5
			+ (createImportedFolder ? 1 : 0)
			+ 1
			+ (presetHasIcon ? 1 : 0)
			+ (presetHasIcon && iconMode == XaeroWaypointImporter.IconMode.BLOCK ? 1 : 0)
			+ (presetHasIcon && iconMode == XaeroWaypointImporter.IconMode.BLOCK && blockIconMode == XaeroWaypointImporter.BlockIconMode.SET_BLOCK_FOR_ALL ? 1 : 0)
			+ (presetHasIcon && iconMode == XaeroWaypointImporter.IconMode.CUSTOM ? 1 : 0);
	}

	private int initImportOptions() {
		int x = optionsX + 12;
		int y = optionsY + 28;
		int w = Math.max(1, optionsW - 24);
		int labelW = 150;
		int controlX = x + labelW;
		int controlW = Math.max(160, w - labelW);
		int yAfterCore = addCoreImportOptions(x, y, w, controlX, controlW);
		int yAfterIcon = addIconImportOptions(x, yAfterCore, controlX, controlW);
		optionsH = Math.max(1, yAfterIcon - optionsY - GAP + 14);
		return yAfterIcon;
	}

	private int addCoreImportOptions(int x, int y, int w, int controlX, int controlW) {
		UiDropdown<ImportSource> sourceDd = new UiDropdown<>(controlX, y, controlW, ROW_H,
			List.of(ImportSource.CURRENT_WORLD, ImportSource.OTHER_WORLDS),
			importSource,
			v -> v == ImportSource.OTHER_WORLDS ? "Import from other worlds" : "Import from current world",
			v -> {
				importSource = v != null ? v : ImportSource.CURRENT_WORLD;
				normalizeSelection();
				init();
			}
		);
		addRenderableWidget(sourceDd);
		rowLabels.add(new RowLabel("Source", x, y + 6));
		y += ROW_H + GAP;

		UiDropdown<XaeroWaypointImporter.DuplicateMode> dupDd = new UiDropdown<>(controlX, y, controlW, ROW_H,
			List.of(XaeroWaypointImporter.DuplicateMode.SKIP, XaeroWaypointImporter.DuplicateMode.OVERWRITE_EXISTING),
			duplicateMode,
			v -> v == XaeroWaypointImporter.DuplicateMode.OVERWRITE_EXISTING ? "Duplicates: Overwrite existing" : "Duplicates: Skip duplicates",
			v -> duplicateMode = v != null ? v : XaeroWaypointImporter.DuplicateMode.SKIP
		);
		addRenderableWidget(dupDd);
		rowLabels.add(new RowLabel("Duplicates", x, y + 6));
		y += ROW_H + GAP;

		int toggleW = 44;
		int toggleH = 14;
		int toggleX = controlX + controlW - toggleW;
		UiToggle groupToggle = new UiToggle(toggleX, y + (ROW_H - toggleH) / 2, toggleW, toggleH,
			() -> createImportedFolder,
			v -> {
				createImportedFolder = v != null && v;
				init();
			}
		);
		addRenderableWidget(groupToggle);
		rowLabels.add(new RowLabel("Import to Folder", x, y + 6));
		y += ROW_H + GAP;

		if (createImportedFolder) {
			EditBox groupName = new EditBox(this.font, controlX, y, controlW, ROW_H, Component.literal("Folder name"));
			groupName.setValue(importedFolderName != null && !importedFolderName.isBlank() ? importedFolderName : "Xaero Import");
			groupName.setHint(Component.literal("Xaero Import"));
			groupName.setResponder(v -> importedFolderName = v != null ? v.trim() : "");
			addRenderableWidget(groupName);
			rowLabels.add(new RowLabel("Folder Name", x, y + 6));
			y += ROW_H + GAP;
		}

		UiToggle blockDisplaysToggle = new UiToggle(toggleX, y + (ROW_H - toggleH) / 2, toggleW, toggleH,
			() -> addBlockDisplays,
			v -> addBlockDisplays = v != null && v
		);
		addRenderableWidget(blockDisplaysToggle);
		rowLabels.add(new RowLabel("Add Block Displays", x, y + 6));
		addBlockTipX = x;
		addBlockTipY = y;
		addBlockTipW = w;
		addBlockTipH = ROW_H;
		y += ROW_H + GAP;

		LabelPreset selectedPreset = LabelPresetStore.findById(selectedLabelPresetId);
		List<LabelPreset> presets = visiblePresetChoices(selectedPreset);
		UiDropdown<LabelPreset> presetDd = new UiDropdown<>(controlX, y, controlW, ROW_H,
			presets,
			selectedPreset,
			p -> LabelPresetStore.displayName(p),
			p -> {
				if (p != null && p.id != null) {
					selectedLabelPresetId = p.id;
				}
				init();
			}
		);
		addRenderableWidget(presetDd);
		rowLabels.add(new RowLabel("Label Preset", x, y + 6));
		y += ROW_H + GAP;

		UiDropdown<XaeroWaypointImporter.LabelHeightSource> heightDd = new UiDropdown<>(controlX, y, controlW, ROW_H,
			List.of(XaeroWaypointImporter.LabelHeightSource.PRESET, XaeroWaypointImporter.LabelHeightSource.XAERO),
			labelHeightSource,
			v -> v == XaeroWaypointImporter.LabelHeightSource.XAERO ? "Xaero height (1.0)" : "Preset height",
			v -> labelHeightSource = v != null ? v : XaeroWaypointImporter.LabelHeightSource.PRESET
		);
		addRenderableWidget(heightDd);
		rowLabels.add(new RowLabel("Label Height Source", x, y + 6));
		return y + ROW_H + GAP;
	}

	private int addIconImportOptions(int x, int y, int controlX, int controlW) {
		LabelPreset selectedPreset = LabelPresetStore.findById(selectedLabelPresetId);
		if (!XaeroWaypointImporter.presetHasVisibleIcon(selectedPreset)) {
			return y;
		}
		UiDropdown<XaeroWaypointImporter.IconMode> iconModeDd = new UiDropdown<>(controlX, y, controlW, ROW_H,
			List.of(XaeroWaypointImporter.IconMode.INITIAL, XaeroWaypointImporter.IconMode.BLOCK, XaeroWaypointImporter.IconMode.CUSTOM),
			iconMode,
			v -> switch (v != null ? v : XaeroWaypointImporter.IconMode.INITIAL) {
				case INITIAL -> "Initial";
				case BLOCK -> "Block";
				case CUSTOM -> "Custom image for all";
			},
			v -> {
				iconMode = v != null ? v : XaeroWaypointImporter.IconMode.INITIAL;
				init();
			}
		);
		addRenderableWidget(iconModeDd);
		rowLabels.add(new RowLabel("Icon Source", x, y + 6));
		y += ROW_H + GAP;
		if (iconMode == XaeroWaypointImporter.IconMode.BLOCK) {
			return addBlockIconOptions(x, y, controlX, controlW);
		}
		if (iconMode == XaeroWaypointImporter.IconMode.CUSTOM) {
			UiButton customBtn = new UiButton(controlX, y, controlW, ROW_H, Component.literal(customIconFile == null || customIconFile.isBlank() ? "Choose custom image" : customIconFile), () -> {
				if (this.minecraft != null) {
					ScreenPopupHost.open(this, new CustomIconPickerScreen(this, name -> {
						customIconFile = name != null ? name : "";
						ScreenPopupHost.closeTo(this);
						init();
					}, customIconFile));
				}
			});
			addRenderableWidget(customBtn);
			rowLabels.add(new RowLabel("Custom Image", x, y + 6));
			y += ROW_H + GAP;
		}
		return y;
	}

	private int addBlockIconOptions(int x, int y, int controlX, int controlW) {
		UiDropdown<XaeroWaypointImporter.BlockIconMode> blockModeDd = new UiDropdown<>(controlX, y, controlW, ROW_H,
			List.of(XaeroWaypointImporter.BlockIconMode.WAYPOINT_BLOCK, XaeroWaypointImporter.BlockIconMode.SET_BLOCK_FOR_ALL),
			blockIconMode,
			v -> v == XaeroWaypointImporter.BlockIconMode.SET_BLOCK_FOR_ALL ? "Set block for all" : "Use waypoint block",
			v -> {
				blockIconMode = v != null ? v : XaeroWaypointImporter.BlockIconMode.WAYPOINT_BLOCK;
				init();
			}
		);
		addRenderableWidget(blockModeDd);
		rowLabels.add(new RowLabel("Block Mode", x, y + 6));
		y += ROW_H + GAP;

		if (blockIconMode == XaeroWaypointImporter.BlockIconMode.SET_BLOCK_FOR_ALL) {
			UiIconButton blockBtn = new UiIconButton(controlX, y, controlW, ROW_H, () -> {
				if (this.minecraft != null) {
					ScreenPopupHost.open(this, new IconPickerScreen(this, id -> {
						if (id != null && !id.isBlank()) fixedBlockIconId = id;
						ScreenPopupHost.closeTo(this);
						init();
					}, false, null));
				}
			}, () -> fixedBlockIconId, () -> Component.literal(fixedBlockIconId));
			addRenderableWidget(blockBtn);
			rowLabels.add(new RowLabel("Block", x, y + 6));
			y += ROW_H + GAP;
		}
		return y;
	}

	private void initProfileListAndFooter(int optionsEndY) {
		listX = optionsX;
		listY = optionsEndY + 8;
		listW = optionsW;
		int buttonsY = panelY + panelH - PAD - ROW_H;
		int statusY = buttonsY - GAP - 14;
		listH = Math.max(90, statusY - GAP - listY);

		int doneW = 90;
		int rescanW = 100;
		int importW = 160;
		int buttonsGap = 8;

		addRenderableWidget(new UiButton(panelX + PAD, buttonsY, doneW, ROW_H, Component.literal("Done"), this::closeScreen));

		UiButton rescanBtn = new UiButton(panelX + PAD + doneW + buttonsGap, buttonsY, rescanW, ROW_H, Component.literal(scanning ? "Scanning..." : "Rescan"), this::startScan);
		rescanBtn.active = !scanning;
		addRenderableWidget(rescanBtn);

		importButton = new UiButton(panelX + panelW - PAD - importW, buttonsY, importW, ROW_H, Component.literal("Import"), this::startImport, true, UiButton.Style.PRIMARY);
		importButton.active = false;
		addRenderableWidget(importButton);
	}

	private void refreshScanState() {
		if (scan == null && !scanning) {
			startScan();
		} else {
			rebuildProfiles();
			normalizeSelection();
		}
	}
	private void startScan() {
		if (scanning) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc == null) return;
		Path mcDir = mc.gameDirectory.toPath();
		scanning = true;
		status = "Scanning Xaero minimap folders...";
		scan = null;
		profiles = List.of();
		selectedProfileIndex = -1;
		importButton.active = false;
		CompletableFuture<XaeroWaypointImporter.ScanResult> fut = XaeroWaypointImporter.scanAsync(mcDir);
		fut.whenComplete((result, err) -> Minecraft.getInstance().execute(() -> {
			scanning = false;
			if (err != null || result == null) {
				status = "Scan failed";
				scan = null;
			} else {
				scan = result;
				status = "Found " + result.profiles().size() + " Xaero world folder(s)";
				rebuildProfiles();
				normalizeSelection();
			}
			init();
		}));
	}

	private void rebuildProfiles() {
		if (scan == null || scan.profiles() == null) {
			profiles = List.of();
			return;
		}
		profiles = scan.profiles();
		if (selectedProfileIndex >= profiles.size()) {
			selectedProfileIndex = profiles.isEmpty() ? -1 : 0;
		}
	}

	private void normalizeSelection() {
		if (scan != null && profiles != null && !profiles.isEmpty() && importSource == ImportSource.OTHER_WORLDS
			&& (selectedProfileIndex < 0 || selectedProfileIndex >= profiles.size())) {
			selectedProfileIndex = 0;
		}
		if (importButton != null) importButton.active = importValidationMessage() == null;
	}

	private void normalizePresetSelection() {
		LabelPreset preset = LabelPresetStore.findById(selectedLabelPresetId);
		if (preset == null) {
			preset = LabelPresetStore.defaultPreset();
		}
		if (preset == null) {
			List<LabelPreset> presets = LabelPresetStore.myPresets();
			preset = presets.isEmpty() ? null : presets.get(0);
		}
		selectedLabelPresetId = preset != null && preset.id != null ? preset.id : "";
	}

	private List<LabelPreset> visiblePresetChoices(LabelPreset selected) {
		ArrayList<LabelPreset> presets = new ArrayList<>(LabelPresetStore.visiblePresets());
		if (selected != null && selected.id != null) {
			boolean present = false;
			for (LabelPreset p : presets) {
				if (p != null && selected.id.equals(p.id)) {
					present = true;
					break;
				}
			}
			if (!present) presets.add(0, selected);
		}
		return presets;
	}

	private void startImport() {
		if (scan == null || scanning) return;
		String invalid = importValidationMessage();
		if (invalid != null) {
			status = invalid;
			normalizeSelection();
			return;
		}
		WaypointsClient.saveWaypoints();

		XaeroWaypointImporter.Profile sourceProfile;
		if (importSource == ImportSource.CURRENT_WORLD) {
			sourceProfile = XaeroWaypointImporter.resolveCurrentSessionProfile(scan);
			if (sourceProfile == null) {
				status = "Could not find Xaero folder for current world/server.";
				return;
			}
		} else {
			if (selectedProfileIndex < 0 || selectedProfileIndex >= profiles.size()) {
				status = "Select a world folder first.";
				normalizeSelection();
				return;
			}
			sourceProfile = profiles.get(selectedProfileIndex);
		}

		status = "Importing...";
		scanning = true;
		importButton.active = false;
		CompletableFuture.runAsync(() -> {
			XaeroWaypointImporter.ImportResult res = XaeroWaypointImporter.importIntoCurrentWorld(
				scan,
				sourceProfile,
				new XaeroWaypointImporter.ImportOptions(
					duplicateMode,
					createImportedFolder,
					importedFolderName,
					addBlockDisplays,
					selectedLabelPresetId,
					iconMode,
					blockIconMode,
					fixedBlockIconId,
					customIconFile,
					labelHeightSource
				)
			);
			Minecraft.getInstance().execute(() -> {
				scanning = false;
				normalizeSelection();
				status = "Imported: " + res.imported()
					+ " | Skipped: " + res.skippedDuplicates()
					+ " | Overwritten: " + res.overwritten()
					+ " | Failed lines: " + res.failedLines();
				WaypointsClient.toast("Xaero import complete: " + res.imported() + " imported");
			});
		});
	}

	private int sc(int v) {
		// GuiGraphics.enableScissor applies the current pose transform, so use unscaled coords here.
		return v;
	}

	@Override
	public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float delta) {
		int mx = (int) Math.round(mouseX / screenScale);
		int my = (int) Math.round(mouseY / screenScale);

		ModConfig cfg = WaypointsClient.getConfig();

		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).pushMatrix();
		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).scale(screenScale, screenScale);

		int darkness = UiConfigValues.menuBackgroundDarknessPercent(cfg, 60);
		int alpha = (int) Math.round((darkness / 100.0) * 255.0);
		if (!ScreenPopupHost.isRenderingHostedPopup()) {
			guiGraphics.fill(0, 0, this.width, this.height, (alpha << 24));
		}

		int x0 = panelX - 8;
		int x1 = panelX + panelW + 8;
		int y0 = panelY - 8;
		int y1 = panelY + panelH + 8;
		guiGraphics.fill(x0, y0, x1, y1,
			ScreenPopupHost.isRenderingHostedPopup() ? UiTheme.POPUP_PANEL_BG : 0xE80B0D10);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(guiGraphics, x0, y0, x1 - x0, y1 - y0, 0x80606A75);
		guiGraphics.fill(x0, y0, x1, panelY + HEADER_H,
			ScreenPopupHost.isRenderingHostedPopup() ? UiTheme.POPUP_HEADER_BG : UiTheme.PANEL_HEADER_BG);
		guiGraphics.drawCenteredString(this.font, this.title, panelX + panelW / 2, panelY + 2, UiTheme.TEXT);

		renderSection(guiGraphics, optionsX, optionsY, optionsW, optionsH, "Import Options");

		for (RowLabel row : rowLabels) {
			if (row != null && row.text() != null) {
				guiGraphics.drawString(this.font, Component.literal(row.text()), row.x(), row.y(), UiTheme.TEXT, false);
			}
		}

		guiGraphics.fill(listX, listY, listX + listW, listY + listH, 0x48101010);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(guiGraphics, listX, listY, listW, listH, 0x664F5964);
		guiGraphics.fill(listX, listY, listX + listW, listY + LIST_HEADER_H, 0x5012161C);
		guiGraphics.hLine(listX + 8, listX + listW - 8, listY + LIST_HEADER_H, UiTheme.ACCENT_DIM);
		String listTitle = importSource == ImportSource.OTHER_WORLDS ? "Select a Xaero world folder" : "Current world folder";
		guiGraphics.drawString(this.font, Component.literal(listTitle), listX + LIST_CONTENT_PAD_X, listY + 6, UiTheme.TEXT_MUTED, false);

		if (importSource == ImportSource.OTHER_WORLDS) {
			renderProfiles(guiGraphics, mx, my);
		} else {
			renderCurrentWorldInfo(guiGraphics);
		}

		if (status != null && !status.isBlank()) {
			guiGraphics.drawString(this.font, Component.literal(status), panelX + PAD + 2, panelY + panelH - PAD - ROW_H - GAP - 14, UiTheme.TEXT_SUBTLE, false);
		} else {
			String invalid = importValidationMessage();
			if (invalid != null) {
				guiGraphics.drawString(this.font, Component.literal(invalid), panelX + PAD + 2, panelY + panelH - PAD - ROW_H - GAP - 14, 0xFFE0B36A, false);
			}
		}

		super.render(guiGraphics, mx, my, delta);
		UiDropdown.renderGlobalMenu(guiGraphics, mx, my);
		renderTooltipIfNeeded(guiGraphics, mx, my);
		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).popMatrix();
	}

	private void renderSection(GuiGraphics g, int x, int y, int w, int h, String title) {
		g.fill(x, y, x + w, y + h, 0x48101010);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(g, x, y, w, h, 0x664F5964);
		g.drawString(this.font, Component.literal(title), x + 8, y + 6, UiTheme.ACCENT, false);
		g.hLine(x + 8, x + w - 8, y + 20, 0x554F5964);
	}

	private String importValidationMessage() {
		if (scanning) return "Scanning Xaero folders...";
		if (scan == null) return "Scan for Xaero waypoint folders first.";
		if (importSource == ImportSource.CURRENT_WORLD) {
			if (XaeroWaypointImporter.resolveCurrentSessionProfile(scan) == null) {
				return "No Xaero folder matched this world. Pick 'other worlds' or rescan.";
			}
		} else {
			if (profiles == null || profiles.isEmpty()) {
				return "No Xaero world folders found.";
			}
			if (selectedProfileIndex < 0 || selectedProfileIndex >= profiles.size()) {
				return "Select a world folder to import waypoints from.";
			}
		}
		LabelPreset preset = LabelPresetStore.findById(selectedLabelPresetId);
		if (preset == null) return "Select a label preset.";
		if (XaeroWaypointImporter.presetHasVisibleIcon(preset)) {
			if (iconMode == XaeroWaypointImporter.IconMode.CUSTOM && (customIconFile == null || customIconFile.isBlank())) {
				return "Choose a custom image before importing.";
			}
			if (iconMode == XaeroWaypointImporter.IconMode.BLOCK
				&& blockIconMode == XaeroWaypointImporter.BlockIconMode.SET_BLOCK_FOR_ALL
				&& (fixedBlockIconId == null || fixedBlockIconId.isBlank())) {
				return "Choose a block icon before importing.";
			}
		}
		return null;
	}

	private void renderTooltipIfNeeded(GuiGraphics g, int mouseX, int mouseY) {
		if (addBlockTipW <= 0) return;
		if (mouseX < addBlockTipX || mouseX > addBlockTipX + addBlockTipW || mouseY < addBlockTipY || mouseY > addBlockTipY + addBlockTipH) return;
		String text = "Shows a block marker at the waypoint position while keeping the imported label visible.";
		List<String> lines = wrapTooltip(text, 310);
		int tw = 12;
		for (String line : lines) {
			tw = Math.max(tw, this.font.width(line) + 12);
		}
		int th = 8 + lines.size() * (this.font.lineHeight + 2);
		int tx = Math.min(this.width - tw - 8, Math.max(8, mouseX + 10));
		int ty = Math.min(this.height - th - 8, mouseY + 12);
		g.fill(tx, ty, tx + tw, ty + th, 0xF0120B1D);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(g, tx, ty, tw, th, UiTheme.ACCENT_DIM);
		int lineY = ty + 5;
		for (String line : lines) {
			g.drawString(this.font, Component.literal(line), tx + 6, lineY, UiTheme.TEXT, false);
			lineY += this.font.lineHeight + 2;
		}
	}

	private List<String> wrapTooltip(String text, int maxWidth) {
		ArrayList<String> lines = new ArrayList<>();
		String remaining = text != null ? text.trim() : "";
		while (!remaining.isEmpty()) {
			if (this.font.width(remaining) <= maxWidth) {
				lines.add(remaining);
				break;
			}
			String slice = this.font.plainSubstrByWidth(remaining, maxWidth);
			int breakAt = slice.lastIndexOf(' ');
			if (breakAt <= 0) breakAt = Math.max(1, slice.length());
			lines.add(remaining.substring(0, breakAt).trim());
			remaining = remaining.substring(Math.min(remaining.length(), breakAt)).trim();
		}
		if (lines.isEmpty()) lines.add("");
		return lines;
	}

	private void renderCurrentWorldInfo(GuiGraphics g) {
		int x = listX + LIST_CONTENT_PAD_X;
		int y = listY + LIST_HEADER_H + LIST_CONTENT_PAD_Y;
		if (scan == null) {
			g.drawString(this.font, Component.literal("Scan not ready."), x, y, UiTheme.TEXT_SUBTLE, false);
			return;
		}
		XaeroWaypointImporter.Profile p = XaeroWaypointImporter.resolveCurrentSessionProfile(scan);
		if (p == null) {
			g.drawString(this.font, Component.literal("No matching Xaero folder found for this session."), x, y, 0xFFDD6B6B, false);
			y += 14;
			g.drawString(this.font, Component.literal("Switch Source to other worlds, then select a folder from the list."), x, y, UiTheme.TEXT_SUBTLE, false);
			return;
		}
		g.drawString(this.font, Component.literal("Source: " + p.displayName()), x, y, UiTheme.TEXT_SUBTLE, false);
		y += 14;
		XaeroWaypointImporter.ProfileScan ps = scan.scansByProfile().get(p);
		if (ps != null) {
			int o = ps.byDimension().get(com.wwaypoints.client.WaypointStorage.DimensionKey.OVERWORLD).size();
			int n = ps.byDimension().get(com.wwaypoints.client.WaypointStorage.DimensionKey.NETHER).size();
			int en = ps.byDimension().get(com.wwaypoints.client.WaypointStorage.DimensionKey.END).size();
			g.drawString(
				this.font,
				Component.literal(String.format(Locale.ROOT, "Waypoints: %d (Overworld %d, Nether %d, End %d)", ps.total(), o, n, en)),
				x,
				y,
				UiTheme.TEXT_SUBTLE,
				false
			);
		}
	}

	private void renderProfiles(GuiGraphics g, int mouseX, int mouseY) {
		if (profiles == null || profiles.isEmpty()) {
			g.drawString(this.font, Component.literal("No Xaero world folders found. Use Rescan after joining/loading a world."), listX + LIST_CONTENT_PAD_X, listY + LIST_HEADER_H + LIST_CONTENT_PAD_Y, UiTheme.TEXT_SUBTLE, false);
			return;
		}
		int totalH = profiles.size() * LIST_ROW_H;
		int maxScroll = Math.max(0, totalH - (listH - (LIST_HEADER_H + LIST_CONTENT_PAD_Y)));
		listScroll = Mth.clamp(listScroll, 0, maxScroll);

		g.enableScissor(sc(listX), sc(listY + LIST_HEADER_H), sc(listX + listW), sc(listY + listH));

		int y = listY + LIST_HEADER_H + LIST_CONTENT_PAD_Y - listScroll;
		for (int i = 0; i < profiles.size(); i++) {
			XaeroWaypointImporter.Profile p = profiles.get(i);
			int y0 = y + i * LIST_ROW_H;
			if (y0 + LIST_ROW_H < listY + LIST_HEADER_H || y0 > listY + listH) continue;
			boolean hovered = mouseX >= listX && mouseX <= listX + listW && mouseY >= y0 && mouseY <= y0 + LIST_ROW_H;
			boolean selected = i == selectedProfileIndex;
			if (hovered) {
				g.fill(listX, y0, listX + listW, y0 + LIST_ROW_H, UiTheme.ROW_HOVER_BG);
			}
			if (selected) {
				g.fill(listX, y0, listX + listW, y0 + LIST_ROW_H, 0x28335468);
			}

			String label = p != null ? p.displayName() : "";
			g.drawString(this.font, Component.literal(label), listX + LIST_CONTENT_PAD_X, y0 + 5, UiTheme.TEXT, false);

			if (scan != null) {
				XaeroWaypointImporter.ProfileScan ps = scan.scansByProfile().get(p);
				if (ps != null) {
					int o = ps.byDimension().get(com.wwaypoints.client.WaypointStorage.DimensionKey.OVERWORLD).size();
					int n = ps.byDimension().get(com.wwaypoints.client.WaypointStorage.DimensionKey.NETHER).size();
					int en = ps.byDimension().get(com.wwaypoints.client.WaypointStorage.DimensionKey.END).size();
					String counts = String.format(Locale.ROOT, "%d wp  Overworld %d, Nether %d, End %d", ps.total(), o, n, en);
					int ww = this.font.width(counts);
					g.drawString(this.font, Component.literal(counts), listX + listW - LIST_CONTENT_PAD_X - ww, y0 + 5, UiTheme.TEXT_SUBTLE, false);
				}
			}
		}

		g.disableScissor();
	}

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		if (event == null) return false;
		net.minecraft.client.input.MouseButtonEvent e = new net.minecraft.client.input.MouseButtonEvent(event.x() / screenScale, event.y() / screenScale, event.buttonInfo());

		if (UiDropdown.handleGlobalClick(e)) {
			return true;
		}

		double mx = e.x();
		double my = e.y();
		if (importSource == ImportSource.OTHER_WORLDS && mx >= listX && mx <= listX + listW && my >= listY + LIST_HEADER_H && my <= listY + listH) {
			int idx = (int) ((my - (listY + LIST_HEADER_H + LIST_CONTENT_PAD_Y) + listScroll) / LIST_ROW_H);
			if (idx >= 0 && idx < profiles.size()) {
				selectedProfileIndex = idx;
				normalizeSelection();
				return true;
			}
		}
		return super.mouseClicked(e, doubleClick);
	}

	@Override
	public boolean mouseScrolled(
		double mouseX,
		double mouseY,
		//? if >=1.20.2
		double deltaX,
		double deltaY
	) {
		//? if <1.20.2
		//double deltaX = 0.0;
		if (UiDropdown.handleGlobalScroll(mouseX / screenScale, mouseY / screenScale, deltaY)) {
			return true;
		}
		double mx = mouseX / screenScale;
		double my = mouseY / screenScale;
		if (importSource == ImportSource.OTHER_WORLDS && mx >= listX && mx <= listX + listW && my >= listY + LIST_HEADER_H && my <= listY + listH) {
			listScroll = (int) Mth.clamp(listScroll - deltaY * 12.0, 0.0, 1e9);
			return true;
		}
		//? if >=1.20.2 {
		return super.mouseScrolled(mx, my, deltaX, deltaY);
		//?} else {
		/*return super.mouseScrolled(mx, my, deltaY);
		*///?}
	}

	@Override
	public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
		if (event != null && event.key() == GLFW.GLFW_KEY_ESCAPE && UiDropdown.isAnyMenuOpen()) {
			UiDropdown.closeAnyMenu();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void onClose() {
		closeScreen();
	}

	private void closeScreen() {
		Minecraft mc = Minecraft.getInstance();
		if (mc != null) {
			ScreenPopupHost.closeTo(parent);
		}
	}
}
