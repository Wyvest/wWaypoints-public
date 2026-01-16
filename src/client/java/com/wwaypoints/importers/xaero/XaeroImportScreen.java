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
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

public final class XaeroImportScreen extends Screen {
	private final Screen parent;
	private float screenScale = 1.0f;

	private XaeroWaypointImporter.ScanResult scan;
	private boolean scanning;
	private String status;

	private XaeroWaypointImporter.Scope scope = XaeroWaypointImporter.Scope.CURRENT_WORLD;
	private XaeroWaypointImporter.DuplicateMode duplicateMode = XaeroWaypointImporter.DuplicateMode.SKIP;
	private boolean createImportedGroup = true;
	private String importedGroupName = "Xaero Import";
	private final List<String> applyTagIds = new ArrayList<>();

	private final List<ProfileEntry> profileEntries = new ArrayList<>();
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
	private GlassyButton selectToggleButton;

	private record ProfileEntry(XaeroWaypointImporter.Profile profile, boolean selected) {}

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

		GlassyDropdown<XaeroWaypointImporter.Scope> scopeDd = new GlassyDropdown<>(x, y, w, rowH,
			List.of(XaeroWaypointImporter.Scope.CURRENT_WORLD, XaeroWaypointImporter.Scope.ALL_WORLDS),
			scope,
			v -> v == XaeroWaypointImporter.Scope.CURRENT_WORLD ? "Scope: Current world/server" : "Scope: All worlds/servers",
			v -> {
				scope = v != null ? v : XaeroWaypointImporter.Scope.CURRENT_WORLD;
				normalizeProfileSelection();
				init();
			}
		);
		addRenderableWidget(scopeDd);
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

		GlassyButton tagsButton = new GlassyButton(x, y, w, rowH, Component.literal("Apply tags… (" + applyTagIds.size() + ")"), () -> {
			if (this.minecraft == null) {
				return;
			}
			List<String> cur = new ArrayList<>(applyTagIds);
			this.minecraft.setScreen(new com.wwaypoints.client.screen.WaypointTagsScreen(this, cur, List.of(), ids -> {
				applyTagIds.clear();
				if (ids != null) {
					applyTagIds.addAll(ids);
				}
				if (this.minecraft != null) {
					this.minecraft.setScreen(this);
				}
			}));
		});
		addRenderableWidget(tagsButton);
		y += rowH + gap;

		int threeW = Math.max(60, (w - gap * 2) / 3);
		GlassyButton refreshBtn = new GlassyButton(x, y, threeW, rowH, Component.literal(scanning ? "Scanning..." : "Refresh scan"), this::startScan);
		refreshBtn.active = !scanning;
		addRenderableWidget(refreshBtn);

		if (scope == XaeroWaypointImporter.Scope.ALL_WORLDS) {
			selectToggleButton = new GlassyButton(x + threeW + gap, y, threeW, rowH, Component.literal(allSelectedLabel()), () -> {
				toggleSelectAll();
				if (selectToggleButton != null) {
					selectToggleButton.setMessage(Component.literal(allSelectedLabel()));
				}
			});
			selectToggleButton.active = !scanning && !profileEntries.isEmpty();
			addRenderableWidget(selectToggleButton);
		} else {
			selectToggleButton = null;
		}

		importButton = new GlassyButton(x + (threeW + gap) * 2, y, w - (threeW + gap) * 2, rowH, Component.literal("Import"), this::startImport);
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
			rebuildProfileEntries();
		}
	}

	private void startScan() {
		if (scanning) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc == null) return;
		Path xaeroDir = mc.gameDirectory.toPath().resolve("xaero").resolve("minimap");
		scanning = true;
		status = "Scanning " + xaeroDir + "...";
		scan = null;
		profileEntries.clear();
		importButton.active = false;
		CompletableFuture<XaeroWaypointImporter.ScanResult> fut = XaeroWaypointImporter.scanAsync(xaeroDir);
		fut.whenComplete((result, err) -> {
			Minecraft.getInstance().execute(() -> {
				scanning = false;
				if (err != null || result == null) {
					status = "Scan failed";
					scan = null;
				} else {
					scan = result;
					status = "Found " + result.profiles().size() + " Xaero profile(s)";
					rebuildProfileEntries();
					normalizeProfileSelection();
				}
				init();
			});
		});
	}

	private void normalizeProfileSelection() {
		if (profileEntries.isEmpty()) {
			return;
		}
		if (scope == XaeroWaypointImporter.Scope.CURRENT_WORLD) {
			// Ensure exactly one selected; try to guess based on the current world id.
			int guess = guessProfileIndex();
			for (int i = 0; i < profileEntries.size(); i++) {
				ProfileEntry e = profileEntries.get(i);
				profileEntries.set(i, new ProfileEntry(e.profile, i == guess));
			}
		} else {
			// Default to selecting everything for ALL_WORLDS unless the user has already made a choice.
			if (!hasAnySelectedProfiles()) {
				for (int i = 0; i < profileEntries.size(); i++) {
					ProfileEntry e = profileEntries.get(i);
					profileEntries.set(i, new ProfileEntry(e.profile, true));
				}
			}
		}
		importButton.active = hasAnySelectedProfiles();
		if (selectToggleButton != null) {
			selectToggleButton.active = !scanning && !profileEntries.isEmpty();
			selectToggleButton.setMessage(Component.literal(allSelectedLabel()));
		}
	}

	private String allSelectedLabel() {
		return areAllSelected() ? "Select None" : "Select All";
	}

	private boolean areAllSelected() {
		if (profileEntries.isEmpty()) return false;
		for (ProfileEntry e : profileEntries) {
			if (!e.selected) return false;
		}
		return true;
	}

	private void toggleSelectAll() {
		boolean next = !areAllSelected();
		for (int i = 0; i < profileEntries.size(); i++) {
			ProfileEntry e = profileEntries.get(i);
			profileEntries.set(i, new ProfileEntry(e.profile, next));
		}
		importButton.active = hasAnySelectedProfiles();
	}

	private int guessProfileIndex() {
		if (profileEntries.isEmpty()) {
			return 0;
		}
		List<String> candidates = currentMinimapProfileCandidates();
		if (candidates.isEmpty()) {
			return 0;
		}
		int bestIdx = 0;
		int bestScore = 0;
		for (int i = 0; i < profileEntries.size(); i++) {
			String n = normalize(profileEntries.get(i).profile.displayName());
			int score = 0;
			for (String c : candidates) {
				String key = normalize(c);
				if (!key.isEmpty() && n.contains(key)) {
					score = Math.max(score, key.length());
				}
			}
			if (score > bestScore) {
				bestScore = score;
				bestIdx = i;
			}
		}
		return bestIdx;
	}

	private static List<String> currentMinimapProfileCandidates() {
		Minecraft mc = Minecraft.getInstance();
		if (mc == null) {
			return List.of();
		}
		if (mc.getCurrentServer() != null) {
			String ip = mc.getCurrentServer().ip != null ? mc.getCurrentServer().ip.trim() : "";
			if (ip.isEmpty()) {
				return List.of();
			}
			String a = "multiplayer_" + ip;
			String b = "multiplayer_" + ip.replace(':', '_');
			String c = "multiplayer_" + ip.replaceAll("[^a-zA-Z0-9_.-]", "_");
			return List.of(a, b, c);
		}
		if (mc.getSingleplayerServer() != null && mc.getSingleplayerServer().getWorldData() != null) {
			String name = mc.getSingleplayerServer().getWorldData().getLevelName();
			name = name != null ? name.trim() : "";
			if (name.isEmpty()) {
				return List.of();
			}
			return List.of(name, name.replaceAll("[^a-zA-Z0-9_.-]", "_"));
		}
		return List.of();
	}

	private static String normalize(String s) {
		String t = s.toLowerCase(Locale.ROOT);
		return t.replaceAll("[^a-z0-9]+", "");
	}

	private boolean hasAnySelectedProfiles() {
		for (ProfileEntry e : profileEntries) {
			if (e.selected) return true;
		}
		return false;
	}

	private void rebuildProfileEntries() {
		profileEntries.clear();
		if (scan == null) return;
		for (XaeroWaypointImporter.Profile p : scan.profiles()) {
			profileEntries.add(new ProfileEntry(p, false));
		}
	}

	private void startImport() {
		if (scan == null || scanning) return;
		// Ensure the current active dimension is persisted before importing off-thread.
		wWaypointsClient.saveWaypoints();
		List<XaeroWaypointImporter.Profile> selected = new ArrayList<>();
		for (ProfileEntry e : profileEntries) {
			if (e.selected) selected.add(e.profile);
		}
		if (selected.isEmpty()) {
			status = "Nothing selected";
			return;
		}
		// For CURRENT_WORLD, only use the first selected profile.
		XaeroWaypointImporter.Scope effectiveScope = scope;
		status = "Importing...";
		scanning = true;
		importButton.active = false;
		CompletableFuture.runAsync(() -> {
			XaeroWaypointImporter.ImportResult res = XaeroWaypointImporter.importIntoCurrentWorld(
				scan,
				effectiveScope == XaeroWaypointImporter.Scope.ALL_WORLDS ? XaeroWaypointImporter.Scope.ALL_WORLDS : XaeroWaypointImporter.Scope.CURRENT_WORLD,
				selected,
				duplicateMode,
				createImportedGroup,
				importedGroupName,
				applyTagIds
			);
			Minecraft.getInstance().execute(() -> {
				scanning = false;
				importButton.active = hasAnySelectedProfiles();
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
		if (cfg != null && this.minecraft != null && this.minecraft.options != null) {
			int desiredBlur = (int) Math.round(Mth.clamp(cfg.menuBackgroundBlur, 0.0f, 10.0f));
			if (desiredBlur > 0) {
				int prevBlur = this.minecraft.options.getMenuBackgroundBlurriness();
				try {
					this.minecraft.options.menuBackgroundBlurriness().set(desiredBlur);
					this.renderBlurredBackground(guiGraphics);
				} catch (Throwable ignored) {
				} finally {
					try {
						this.minecraft.options.menuBackgroundBlurriness().set(prevBlur);
					} catch (Throwable ignored) {
					}
				}
			}
		}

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
		guiGraphics.drawString(this.font, Component.literal("Detected Xaero profiles"), listX, listY - 18, GlassyTheme.TEXT_MUTED, false);

		renderProfiles(guiGraphics, mx, my);

		if (status != null && !status.isBlank()) {
			guiGraphics.drawString(this.font, Component.literal(status), panelX + 12, panelY + panelH - 28, GlassyTheme.TEXT_SUBTLE, false);
		}

		super.render(guiGraphics, mx, my, delta);
		GlassyDropdown.renderGlobalMenu(guiGraphics, mx, my);
		guiGraphics.pose().popMatrix();
	}

	private void renderProfiles(GuiGraphics g, int mouseX, int mouseY) {
		int rowH = 18;
		int totalH = profileEntries.size() * rowH;
		int maxScroll = Math.max(0, totalH - (listH - 24));
		listScroll = Mth.clamp(listScroll, 0, maxScroll);

		g.enableScissor(sc(listX - 6), sc(listY + 18), sc(listX + listW + 6), sc(listY + listH));

		int y = listY + 22 - listScroll;
		for (int i = 0; i < profileEntries.size(); i++) {
			ProfileEntry e = profileEntries.get(i);
			int y0 = y + i * rowH;
			if (y0 + rowH < listY + 18 || y0 > listY + listH) continue;
			boolean hovered = mouseX >= listX && mouseX <= listX + listW && mouseY >= y0 && mouseY <= y0 + rowH;
			if (hovered) {
				g.fill(listX, y0, listX + listW, y0 + rowH, GlassyTheme.ROW_HOVER_BG);
			}
			String mark = e.selected ? "[x]" : "[ ]";
			g.drawString(this.font, Component.literal(mark), listX + 2, y0 + 5, e.selected ? 0xFFB6FFB6 : GlassyTheme.TEXT_SUBTLE, false);
			String label = e.profile.displayName();
			int textX = listX + 26;
			g.drawString(this.font, Component.literal(label), textX, y0 + 5, GlassyTheme.TEXT, false);
			if (scan != null) {
				XaeroWaypointImporter.ProfileScan ps = scan.scansByProfile().get(e.profile);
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
		if (mx >= listX && mx <= listX + listW && my >= listY + 18 && my <= listY + listH) {
			int rowH = 18;
			int idx = (int) ((my - (listY + 22) + listScroll) / rowH);
			if (idx >= 0 && idx < profileEntries.size()) {
				toggleProfile(idx);
				return true;
			}
		}
		return super.mouseClicked(e, doubleClick);
	}

	private void toggleProfile(int idx) {
		if (idx < 0 || idx >= profileEntries.size()) return;
		if (scope == XaeroWaypointImporter.Scope.CURRENT_WORLD) {
			for (int i = 0; i < profileEntries.size(); i++) {
				ProfileEntry cur = profileEntries.get(i);
				profileEntries.set(i, new ProfileEntry(cur.profile, i == idx));
			}
		} else {
			ProfileEntry cur = profileEntries.get(idx);
			profileEntries.set(idx, new ProfileEntry(cur.profile, !cur.selected));
		}
		importButton.active = hasAnySelectedProfiles();
		if (selectToggleButton != null) {
			selectToggleButton.setMessage(Component.literal(allSelectedLabel()));
		}
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
		if (GlassyDropdown.handleGlobalScroll(mouseX / screenScale, mouseY / screenScale, deltaY)) {
			return true;
		}
		double mx = mouseX / screenScale;
		double my = mouseY / screenScale;
		if (mx >= listX && mx <= listX + listW && my >= listY + 18 && my <= listY + listH) {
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
