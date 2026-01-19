package com.wwaypoints.importers.xaero;

import com.wwaypoints.client.WwConfig;
import com.wwaypoints.client.WwUiScale;
import com.wwaypoints.client.screen.GlassyButton;
import com.wwaypoints.client.screen.GlassyDropdown;
import com.wwaypoints.client.screen.GlassyTheme;
import com.wwaypoints.client.screen.GlassyToggle;
import com.wwaypoints.wWaypointsClient;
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
import java.util.concurrent.CompletableFuture;

public final class XaeroImportScreen extends Screen {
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
	private boolean createImportedGroup = true;
	private String importedGroupName = "Xaero Import";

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

	private int createGroupLabelX;
	private int createGroupLabelY;

	private GlassyButton importButton;

	public XaeroImportScreen(Screen parent) {
		super(Component.literal("Import Xaero Minimap Waypoints"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		this.clearWidgets();
		GlassyDropdown.closeAnyMenu();
		Minecraft mc = Minecraft.getInstance();
		screenScale = WwUiScale.menuScaleFactor(mc, wWaypointsClient.getConfig());
		int actualW = mc.getWindow().getGuiScaledWidth();
		int actualH = mc.getWindow().getGuiScaledHeight();
		this.width = Math.max(1, Math.round(actualW / screenScale));
		this.height = Math.max(1, Math.round(actualH / screenScale));

		int margin = 14;
		panelW = Math.min(860, Math.max(520, this.width - margin * 2));
		panelH = Math.min(560, Math.max(320, this.height - margin * 2));
		panelX = (this.width - panelW) / 2;
		panelY = (this.height - panelH) / 2;

		int pad = 14;
		int rowH = 20;
		int gap = 6;

		int x = panelX + pad;
		int y = panelY + 34;
		int w = panelW - pad * 2;

		GlassyDropdown<ImportSource> sourceDd = new GlassyDropdown<>(x, y, w, rowH,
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
		y += rowH + gap;

		GlassyDropdown<XaeroWaypointImporter.DuplicateMode> dupDd = new GlassyDropdown<>(x, y, w, rowH,
			List.of(XaeroWaypointImporter.DuplicateMode.SKIP, XaeroWaypointImporter.DuplicateMode.OVERWRITE_EXISTING),
			duplicateMode,
			v -> v == XaeroWaypointImporter.DuplicateMode.OVERWRITE_EXISTING ? "Duplicates: Overwrite existing" : "Duplicates: Skip duplicates",
			v -> duplicateMode = v != null ? v : XaeroWaypointImporter.DuplicateMode.SKIP
		);
		addRenderableWidget(dupDd);
		y += rowH + gap;

		int toggleW = 44;
		int toggleH = 14;
		createGroupLabelX = x;
		createGroupLabelY = y;
		GlassyToggle groupToggle = new GlassyToggle(x + w - toggleW, y + (rowH - toggleH) / 2, toggleW, toggleH,
			() -> createImportedGroup,
			v -> {
				createImportedGroup = v != null && v;
				init();
			}
		);
		addRenderableWidget(groupToggle);
		y += rowH + gap;

		EditBox groupName = new EditBox(this.font, x, y, w, rowH, Component.literal("Group name"));
		groupName.setValue(importedGroupName != null ? importedGroupName : "Xaero Import");
		groupName.setHint(Component.literal("Group name (optional)"));
		groupName.setResponder(v -> importedGroupName = v != null ? v.trim() : "");
		groupName.visible = createImportedGroup;
		groupName.active = createImportedGroup;
		addRenderableWidget(groupName);
		if (createImportedGroup) {
			y += rowH + gap;
		}

		int halfW = Math.max(60, (w - gap) / 2);
		GlassyButton refreshBtn = new GlassyButton(x, y, halfW, rowH, Component.literal(scanning ? "Scanning..." : "Refresh scan"), this::startScan);
		refreshBtn.active = !scanning;
		addRenderableWidget(refreshBtn);

		importButton = new GlassyButton(x + halfW + gap, y, w - halfW - gap, rowH, Component.literal("Import"), this::startImport);
		importButton.active = false;
		addRenderableWidget(importButton);
		y += rowH + gap;

		listX = x;
		listY = y;
		listW = w;
		listH = panelY + panelH - pad - 34 - listY;

		GlassyButton backBtn = new GlassyButton(panelX + panelW - pad - 70, panelY + panelH - pad - rowH, 70, rowH, Component.literal("Done"), this::closeScreen);
		addRenderableWidget(backBtn);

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
		if (scan == null || profiles == null || profiles.isEmpty()) {
			if (importButton != null) importButton.active = false;
			return;
		}
		if (importSource == ImportSource.CURRENT_WORLD) {
			if (importButton != null) importButton.active = XaeroWaypointImporter.resolveCurrentSessionProfile(scan) != null;
			return;
		}
		if (selectedProfileIndex < 0 || selectedProfileIndex >= profiles.size()) {
			selectedProfileIndex = 0;
		}
		if (importButton != null) importButton.active = selectedProfileIndex >= 0 && selectedProfileIndex < profiles.size();
	}

	private void startImport() {
		if (scan == null || scanning) return;
		wWaypointsClient.saveWaypoints();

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
				duplicateMode,
				createImportedGroup,
				importedGroupName
			);
			Minecraft.getInstance().execute(() -> {
				scanning = false;
				normalizeSelection();
				status = "Imported: " + res.imported()
					+ " | Skipped: " + res.skippedDuplicates()
					+ " | Overwritten: " + res.overwritten()
					+ " | Failed lines: " + res.failedLines();
				wWaypointsClient.toast("Xaero import complete: " + res.imported() + " imported");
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

		WwConfig cfg = wWaypointsClient.getConfig();

		guiGraphics.pose().pushMatrix();
		guiGraphics.pose().scale(screenScale, screenScale);

		int darkness = cfg != null ? Math.max(0, Math.min(100, cfg.menuBackgroundDarknessPercent)) : 60;
		int alpha = (int) Math.round((darkness / 100.0) * 255.0);
		guiGraphics.fill(0, 0, this.width, this.height, (alpha << 24));

		int x0 = panelX - 6;
		int x1 = panelX + panelW + 6;
		int y0 = panelY - 6;
		int y1 = panelY + panelH;
		guiGraphics.fill(x0, y0, x1, y1, GlassyTheme.PANEL_BG);
		guiGraphics.renderOutline(x0, y0, x1 - x0, y1 - y0, GlassyTheme.PANEL_BORDER);
		guiGraphics.fill(x0, y0, x1, panelY + 18, GlassyTheme.PANEL_HEADER_BG);
		guiGraphics.drawCenteredString(this.font, this.title, panelX + panelW / 2, panelY + 2, GlassyTheme.TEXT);

		guiGraphics.drawString(this.font, Component.literal("Create group"), createGroupLabelX, createGroupLabelY + 6, GlassyTheme.TEXT, false);

		guiGraphics.fill(listX - 6, listY - 6, listX + listW + 6, listY + listH, GlassyTheme.PANEL_BG);
		guiGraphics.renderOutline(listX - 6, listY - 6, listW + 12, listH + 6, GlassyTheme.PANEL_BORDER);
		guiGraphics.fill(listX - 6, listY - 6, listX + listW + 6, listY + 18, GlassyTheme.PANEL_HEADER_BG);
		guiGraphics.hLine(listX - 6, listX + listW + 6, listY + 18, GlassyTheme.ACCENT_DIM);
		guiGraphics.drawString(this.font, Component.literal("Detected Xaero folders"), listX, listY + 5, GlassyTheme.TEXT_MUTED, false);

		if (importSource == ImportSource.OTHER_WORLDS) {
			renderProfiles(guiGraphics, mx, my);
		} else {
			renderCurrentWorldInfo(guiGraphics);
		}

		if (status != null && !status.isBlank()) {
			guiGraphics.drawString(this.font, Component.literal(status), panelX + 12, panelY + panelH - 28, GlassyTheme.TEXT_SUBTLE, false);
		}

		super.render(guiGraphics, mx, my, delta);
		GlassyDropdown.renderGlobalMenu(guiGraphics, mx, my);
		guiGraphics.pose().popMatrix();
	}

	private void renderCurrentWorldInfo(GuiGraphics g) {
		int x = listX + 8;
		int y = listY + 26;
		g.drawString(this.font, Component.literal("Import from current world"), x, y, GlassyTheme.TEXT, false);
		y += 14;
		if (scan == null) {
			g.drawString(this.font, Component.literal("Scan not ready."), x, y, GlassyTheme.TEXT_SUBTLE, false);
			return;
		}
		XaeroWaypointImporter.Profile p = XaeroWaypointImporter.resolveCurrentSessionProfile(scan);
		if (p == null) {
			g.drawString(this.font, Component.literal("No matching Xaero folder found for this session."), x, y, 0xFFDD6B6B, false);
			return;
		}
		g.drawString(this.font, Component.literal("Source: " + p.displayName()), x, y, GlassyTheme.TEXT_SUBTLE, false);
		y += 14;
		XaeroWaypointImporter.ProfileScan ps = scan.scansByProfile().get(p);
		if (ps != null) {
			int o = ps.byDimension().get(com.wwaypoints.client.WaypointStorage.DimensionKey.OVERWORLD).size();
			int n = ps.byDimension().get(com.wwaypoints.client.WaypointStorage.DimensionKey.NETHER).size();
			int en = ps.byDimension().get(com.wwaypoints.client.WaypointStorage.DimensionKey.END).size();
			g.drawString(this.font, Component.literal(String.format(Locale.ROOT, "Waypoints: %d (O:%d N:%d E:%d)", ps.total(), o, n, en)), x, y, GlassyTheme.TEXT_SUBTLE, false);
		}
	}

	private void renderProfiles(GuiGraphics g, int mouseX, int mouseY) {
		int rowH = 18;
		int totalH = profiles.size() * rowH;
		int maxScroll = Math.max(0, totalH - (listH - 24));
		listScroll = Mth.clamp(listScroll, 0, maxScroll);

		g.enableScissor(sc(listX - 6), sc(listY + 18), sc(listX + listW + 6), sc(listY + listH));

		int y = listY + 22 - listScroll;
		for (int i = 0; i < profiles.size(); i++) {
			XaeroWaypointImporter.Profile p = profiles.get(i);
			int y0 = y + i * rowH;
			if (y0 + rowH < listY + 18 || y0 > listY + listH) continue;
			boolean hovered = mouseX >= listX && mouseX <= listX + listW && mouseY >= y0 && mouseY <= y0 + rowH;
			boolean selected = i == selectedProfileIndex;
			if (hovered) {
				g.fill(listX, y0, listX + listW, y0 + rowH, GlassyTheme.ROW_HOVER_BG);
			}
			if (selected) {
				g.fill(listX, y0, listX + listW, y0 + rowH, 0x28335468);
			}

			String label = p != null ? p.displayName() : "";
			g.drawString(this.font, Component.literal(label), listX + 6, y0 + 5, GlassyTheme.TEXT, false);

			if (scan != null) {
				XaeroWaypointImporter.ProfileScan ps = scan.scansByProfile().get(p);
				if (ps != null) {
					int o = ps.byDimension().get(com.wwaypoints.client.WaypointStorage.DimensionKey.OVERWORLD).size();
					int n = ps.byDimension().get(com.wwaypoints.client.WaypointStorage.DimensionKey.NETHER).size();
					int en = ps.byDimension().get(com.wwaypoints.client.WaypointStorage.DimensionKey.END).size();
					String counts = String.format(Locale.ROOT, "%d wp  O:%d N:%d E:%d", ps.total(), o, n, en);
					int ww = this.font.width(counts);
					g.drawString(this.font, Component.literal(counts), listX + listW - 6 - ww, y0 + 5, GlassyTheme.TEXT_SUBTLE, false);
				}
			}
		}

		g.disableScissor();
	}

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		if (event == null) return false;
		net.minecraft.client.input.MouseButtonEvent e = new net.minecraft.client.input.MouseButtonEvent(event.x() / screenScale, event.y() / screenScale, event.buttonInfo());

		if (GlassyDropdown.handleGlobalClick(e)) {
			return true;
		}

		double mx = e.x();
		double my = e.y();
		if (importSource == ImportSource.OTHER_WORLDS && mx >= listX && mx <= listX + listW && my >= listY + 18 && my <= listY + listH) {
			int rowH = 18;
			int idx = (int) ((my - (listY + 22) + listScroll) / rowH);
			if (idx >= 0 && idx < profiles.size()) {
				selectedProfileIndex = idx;
				normalizeSelection();
				return true;
			}
		}
		return super.mouseClicked(e, doubleClick);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
		if (GlassyDropdown.handleGlobalScroll(mouseX / screenScale, mouseY / screenScale, deltaY)) {
			return true;
		}
		double mx = mouseX / screenScale;
		double my = mouseY / screenScale;
		if (importSource == ImportSource.OTHER_WORLDS && mx >= listX && mx <= listX + listW && my >= listY + 18 && my <= listY + listH) {
			listScroll = (int) Mth.clamp(listScroll - deltaY * 12.0, 0.0, 1e9);
			return true;
		}
		return super.mouseScrolled(mx, my, deltaX, deltaY);
	}

	@Override
	public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
		if (event != null && event.key() == GLFW.GLFW_KEY_ESCAPE && GlassyDropdown.isAnyMenuOpen()) {
			GlassyDropdown.closeAnyMenu();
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
			mc.setScreen(parent);
		}
	}
}
