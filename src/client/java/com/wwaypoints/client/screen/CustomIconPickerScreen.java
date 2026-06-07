package com.wwaypoints.client.screen;

import com.wwaypoints.wWaypointsClient;
import com.wwaypoints.client.WwPaths;
import com.wwaypoints.client.WwUiScale;
import com.wwaypoints.client.label.CustomIcons;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;

public final class CustomIconPickerScreen extends Screen {
	private static final Logger LOGGER = LoggerFactory.getLogger("wwaypoints");
	private static final int PANEL_W = 620;
	private static final int PANEL_H = 420;
	private static final int CELL = 32;
	private static final int PAD = 10;
	private static final int HEADER_H = 24;
	private static final int TILE_INSET = 2;
	private static final Set<String> SUPPORTED_EXTS = Set.of("png", "jpg", "jpeg", "bmp", "gif", "tga");
	private static final float[] ZOOM_PRESETS = {0.5F, 0.75F, 1.0F, 1.5F, 2.0F, 3.0F};
	private static final float ZOOM_MIN = 0.5F;
	private static final float ZOOM_MAX = 3.0F;

	private final Screen parent;
	private final Consumer<String> onSelect;
	private final String currentSelected;

	private EditBox searchBox;
	private final List<String> all = new ArrayList<>();
	private final List<String> pinnedFiltered = new ArrayList<>();
	private final List<String> otherFiltered = new ArrayList<>();
	private final List<String> cells = new ArrayList<>();
	private final HashSet<String> pinnedSet = new HashSet<>();
	private int scrollRow;
	private int cell;
	private int pad;
	private float screenScale = 1.0f;
	private float zoom = 1.0F;
	private boolean zoomMenuOpen;
	private final int[] zoomButtonRect = new int[4];
	private int separatorStartCell = -1;
	private int separatorEndCell = -1;
	private boolean contextMenuOpen;
	private int contextX;
	private int contextY;
	private String contextEntry;

	private int panelX;
	private int panelY;
	private int panelW;
	private int panelH;
	private int gridX;
	private int gridY;
	private int gridW;
	private int gridH;
	private int cols;
	private int visibleRows;

	public CustomIconPickerScreen(Screen parent, Consumer<String> onSelect, String currentSelected) {
		super(Component.literal("Choose Custom Icon"));
		this.parent = parent;
		this.onSelect = onSelect;
		this.currentSelected = currentSelected;
	}

	@Override
	protected void init() {
		this.clearWidgets();
		Minecraft mc = Minecraft.getInstance();
		screenScale = WwUiScale.menuScaleFactor(mc, wWaypointsClient.getConfig());
		int actualW = mc.getWindow().getGuiScaledWidth();
		int actualH = mc.getWindow().getGuiScaledHeight();
		this.width = Math.max(1, Math.round(actualW / screenScale));
		this.height = Math.max(1, Math.round(actualH / screenScale));

		pad = PAD;
		cell = CELL;
		int btnH = 20;
		int searchGap = 8;
		int headerGap = 4;

		panelW = Math.min(PANEL_W, Math.max(260, this.width - 24));
		panelH = Math.min(PANEL_H, Math.max(220, this.height - 24));
		panelX = (this.width - panelW) / 2;
		panelY = (this.height - panelH) / 2;

		int searchY = panelY + HEADER_H + headerGap;
		int openW = 90;
		int refreshW = 72;
		int zoomW = 58;
		int actionGap = 5;
		int actionsW = openW + refreshW + zoomW + actionGap * 3;
		searchBox = new EditBox(this.font, panelX + pad, searchY, Math.max(60, panelW - pad * 2 - actionsW), btnH, Component.literal("Search"));
		searchBox.setHint(Component.literal("Search files..."));
		searchBox.setResponder(v -> {
			applyFilter(v);
			scrollRow = 0;
		});
		addRenderableWidget(searchBox);

		int actionsX = panelX + panelW - pad - openW - refreshW - zoomW - actionGap * 2;
		GlassyButton openFolder = new GlassyButton(actionsX, searchY, openW, btnH, Component.literal("Open folder"), WwPaths::openCustomIconsInExplorer);
		addRenderableWidget(openFolder);
		GlassyButton refresh = new GlassyButton(actionsX + openW + actionGap, searchY, refreshW, btnH, Component.literal("Refresh"), () -> {
			CustomIcons.invalidateAll();
			rebuildList();
			applyFilter(searchBox != null ? searchBox.getValue() : "");
		});
		addRenderableWidget(refresh);
		GlassyButton zoomButton = new GlassyButton(actionsX + openW + refreshW + actionGap * 2, searchY, zoomW, btnH, Component.literal(zoomLabel()), () -> zoomMenuOpen = !zoomMenuOpen);
		zoomButtonRect[0] = zoomButton.getX();
		zoomButtonRect[1] = zoomButton.getY();
		zoomButtonRect[2] = zoomButton.getWidth();
		zoomButtonRect[3] = zoomButton.getHeight();
		addRenderableWidget(zoomButton);

		gridX = panelX + pad;
		gridY = searchY + btnH + searchGap;
		gridW = panelW - pad * 2;
		int gridBottom = panelY + panelH - pad - btnH - searchGap;
		gridH = Math.max(0, gridBottom - gridY);

		recomputeGrid();

		int backW = 60;
		GlassyButton done = new GlassyButton(panelX + panelW - pad - backW, panelY + panelH - pad - btnH, backW, btnH, Component.literal("Back"), this::closeScreen);
		addRenderableWidget(done);

		rebuildList();
		applyFilter(searchBox.getValue());
	}

	private void rebuildList() {
		all.clear();
		all.addAll(CustomIcons.listAvailable());
	}

	private void syncPinnedCache() {
		pinnedSet.clear();
		var cfg = wWaypointsClient.getConfig();
		if (cfg == null || cfg.pinnedCustomIcons == null) {
			return;
		}
		for (String name : cfg.pinnedCustomIcons) {
			if (name == null) continue;
			String trimmed = name.trim();
			if (!trimmed.isEmpty()) {
				pinnedSet.add(trimmed);
			}
		}
	}

	private void recomputeGrid() {
		cell = Math.max(8, Math.round(CELL * zoom));
		cols = Math.max(1, gridW / cell);
		visibleRows = Math.max(1, gridH / cell);
		int maxRow = Math.max(0, rowsTotal() - visibleRows);
		scrollRow = Mth.clamp(scrollRow, 0, maxRow);
	}

	private void setZoom(float v) {
		zoom = Mth.clamp(v, ZOOM_MIN, ZOOM_MAX);
		recomputeGrid();
	}

	private String zoomLabel() {
		return Math.round(zoom * 100.0F) + "%";
	}

	private void applyFilter(String query) {
		syncPinnedCache();
		String q = query != null ? query.trim().toLowerCase(Locale.ROOT) : "";
		pinnedFiltered.clear();
		otherFiltered.clear();
		cells.clear();
		separatorStartCell = -1;
		separatorEndCell = -1;
		var cfg = wWaypointsClient.getConfig();
		if (cfg != null && cfg.pinnedCustomIcons != null) {
			for (String raw : cfg.pinnedCustomIcons) {
				if (raw == null) continue;
				String name = raw.trim();
				if (name.isEmpty() || !all.contains(name)) continue;
				if (!q.isEmpty() && !name.toLowerCase(Locale.ROOT).contains(q)) continue;
				pinnedFiltered.add(name);
			}
		}
		for (String name : all) {
			if (pinnedSet.contains(name)) continue;
			if (q.isEmpty() || name.toLowerCase(Locale.ROOT).contains(q)) {
				otherFiltered.add(name);
			}
		}

		int pinnedRows = pinnedFiltered.isEmpty() ? 0 : (pinnedFiltered.size() + cols - 1) / cols;
		boolean hasSeparatorRow = pinnedRows > 0 && !otherFiltered.isEmpty();
		int totalRows = pinnedRows + (hasSeparatorRow ? 1 : 0) + ((otherFiltered.size() + cols - 1) / cols);
		int totalCells = Math.max(0, totalRows * cols);
		for (int i = 0; i < totalCells; i++) {
			cells.add(null);
		}
		int write = 0;
		for (String name : pinnedFiltered) {
			if (write >= cells.size()) break;
			cells.set(write++, name);
		}
		if (hasSeparatorRow) {
			separatorStartCell = pinnedRows * cols;
			separatorEndCell = separatorStartCell + cols;
			write = separatorEndCell;
		}
		for (String name : otherFiltered) {
			if (write >= cells.size()) break;
			cells.set(write++, name);
		}
		int maxRow = Math.max(0, rowsTotal() - visibleRows);
		scrollRow = Mth.clamp(scrollRow, 0, maxRow);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
		double mx = mouseX / screenScale;
		double my = mouseY / screenScale;
		if (contextMenuOpen) {
			closeContextMenu();
			return true;
		}
		if (zoomMenuOpen) {
			zoomMenuOpen = false;
			return true;
		}
		if (isOverZoomButton(mx, my)) {
			float factor = deltaY > 0 ? 1.1F : (deltaY < 0 ? 1.0F / 1.1F : 1.0F);
			setZoom(zoom * factor);
			this.init();
			return true;
		}
		if (isMouseOverGrid(mx, my)) {
			if (isCtrlDown()) {
				float factor = deltaY > 0 ? 1.1F : (deltaY < 0 ? 1.0F / 1.1F : 1.0F);
				setZoom(zoom * factor);
				this.init();
				return true;
			}
			int maxRow = Math.max(0, rowsTotal() - visibleRows);
			scrollRow = Mth.clamp(scrollRow - (int) Math.signum(deltaY), 0, maxRow);
			return true;
		}
		return super.mouseScrolled(mx, my, deltaX, deltaY);
	}

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		if (event == null) {
			return false;
		}
		net.minecraft.client.input.MouseButtonEvent e = new net.minecraft.client.input.MouseButtonEvent(event.x() / screenScale, event.y() / screenScale, event.buttonInfo());
		if (contextMenuOpen) {
			if (handleContextMenuClick(e.x(), e.y(), e.button())) {
				return true;
			}
			if (e.button() == 0) {
				closeContextMenu();
				return true;
			}
		}
		if (zoomMenuOpen && e.button() == 0) {
			int idx = zoomMenuIndexAt(e.x(), e.y());
			if (idx >= 0) {
				setZoom(ZOOM_PRESETS[idx]);
				zoomMenuOpen = false;
				this.init();
				return true;
			}
			zoomMenuOpen = false;
			// fall through so a click can still hit the badge or grid below
		}
		if (e.button() == 0 && isOverZoomButton(e.x(), e.y())) {
			if (doubleClick) {
				setZoom(1.0F);
				zoomMenuOpen = false;
				this.init();
			} else {
				zoomMenuOpen = !zoomMenuOpen;
			}
			return true;
		}
		if (isMouseOverGrid(e.x(), e.y())) {
			int idx = indexAt(e.x(), e.y());
			if (idx >= 0 && idx < cells.size()) {
				String name = cells.get(idx);
				if (name == null) return true;
				if (e.button() == 0) {
					select(name);
					return true;
				}
				if (e.button() == 1) {
					openContextMenu(name, (int)e.x(), (int)e.y());
					return true;
				}
				return true;
			}
		}
		return super.mouseClicked(e, doubleClick);
	}

	private boolean isOverZoomButton(double mx, double my) {
		return zoomButtonRect[2] > 0
			&& mx >= zoomButtonRect[0] && mx <= zoomButtonRect[0] + zoomButtonRect[2]
			&& my >= zoomButtonRect[1] && my <= zoomButtonRect[1] + zoomButtonRect[3];
	}

	private int zoomMenuIndexAt(double mx, double my) {
		if (!zoomMenuOpen) return -1;
		int rowH = 14;
		int w = zoomMenuWidth();
		int x0 = zoomButtonRect[0] + zoomButtonRect[2] - w;
		int y0 = zoomButtonRect[1] + zoomButtonRect[3] + 2;
		if (mx < x0 || mx > x0 + w) return -1;
		int idx = (int) Math.floor((my - y0) / rowH);
		return idx >= 0 && idx < ZOOM_PRESETS.length ? idx : -1;
	}

	private int zoomMenuWidth() {
		return 64;
	}

	private void openContextMenu(String name, int mouseX, int mouseY) {
		if (name == null || name.isBlank()) return;
		contextMenuOpen = true;
		contextX = mouseX;
		contextY = mouseY;
		contextEntry = name;
	}

	private void closeContextMenu() {
		contextMenuOpen = false;
		contextEntry = null;
	}

	private boolean handleContextMenuClick(double mouseX, double mouseY, int button) {
		if (!contextMenuOpen || contextEntry == null) return false;
		int w = contextMenuWidth();
		int h = contextMenuHeight();
		int x0 = contextMenuLeft(w);
		int y0 = contextMenuTop(h);
		if (mouseX < x0 || mouseX > x0 + w || mouseY < y0 || mouseY > y0 + h) {
			if (button == 1) {
				contextX = (int)mouseX;
				contextY = (int)mouseY;
				return true;
			}
			return false;
		}
		if (button != 0) return true;
		togglePinned(contextEntry);
		applyFilter(searchBox != null ? searchBox.getValue() : "");
		closeContextMenu();
		return true;
	}

	private boolean isMouseOverContextMenu(double mouseX, double mouseY) {
		if (!contextMenuOpen || contextEntry == null) return false;
		int w = contextMenuWidth();
		int h = contextMenuHeight();
		int x0 = contextMenuLeft(w);
		int y0 = contextMenuTop(h);
		return mouseX >= x0 && mouseX <= x0 + w && mouseY >= y0 && mouseY <= y0 + h;
	}

	private int contextMenuWidth() {
		String label = pinnedSet.contains(contextEntry) ? "Unfavorite" : "Favorite";
		return Math.max(82, this.font.width(label) + 14);
	}

	private int contextMenuHeight() {
		return Math.max(16, Math.round((cell > 0 ? cell : CELL) * 0.5f));
	}

	private int contextMenuLeft(int w) {
		int min = panelX + 6;
		int max = panelX + panelW - w - 6;
		return Math.min(Math.max(contextX, min), Math.max(min, max));
	}

	private int contextMenuTop(int h) {
		int min = panelY + HEADER_H + 4;
		int max = panelY + panelH - h - 6;
		return Math.min(Math.max(contextY, min), Math.max(min, max));
	}

	private void togglePinned(String name) {
		if (name == null || name.isBlank()) return;
		var cfg = wWaypointsClient.getConfig();
		if (cfg == null) return;
		if (cfg.pinnedCustomIcons == null) {
			cfg.pinnedCustomIcons = new ArrayList<>();
		}
		String trimmed = name.trim();
		boolean wasPinned = cfg.pinnedCustomIcons.removeIf(s -> s != null && s.trim().equals(trimmed));
		if (!wasPinned) {
			cfg.pinnedCustomIcons.add(0, trimmed);
			if (cfg.pinnedCustomIcons.size() > 96) {
				cfg.pinnedCustomIcons = new ArrayList<>(cfg.pinnedCustomIcons.subList(0, 96));
			}
		}
		wWaypointsClient.saveConfig();
		syncPinnedCache();
	}

	private static boolean isCtrlDown() {
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.getWindow() == null) return false;
		com.mojang.blaze3d.platform.Window window = mc.getWindow();
		return InputConstants.isKeyDown(window, 341) || InputConstants.isKeyDown(window, 345);
	}

	private void select(String filename) {
		if (onSelect != null) {
			onSelect.accept(filename != null ? filename : "");
		}
		closeScreen();
	}

	private boolean isMouseOverGrid(double mouseX, double mouseY) {
		return mouseX >= gridX && mouseX <= (gridX + gridW) && mouseY >= gridY && mouseY <= (gridY + gridH);
	}

	private int rowsTotal() {
		return (cells.size() + cols - 1) / cols;
	}

	private int indexAt(double mouseX, double mouseY) {
		int col = (int) ((mouseX - gridX) / cell);
		int row = (int) ((mouseY - gridY) / cell);
		if (col < 0 || col >= cols || row < 0 || row >= visibleRows) {
			return -1;
		}
		int globalRow = scrollRow + row;
		return globalRow * cols + col;
	}

	@Override
	public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float delta) {
		int mx = (int) Math.floor(mouseX / screenScale);
		int my = (int) Math.floor(mouseY / screenScale);
		guiGraphics.pose().pushMatrix();
		guiGraphics.pose().scale(screenScale, screenScale);
		guiGraphics.fill(0, 0, this.width, this.height, 0xA0000000);
		guiGraphics.fill(panelX - 4, panelY - 4, panelX + panelW + 4, panelY + panelH + 4, 0x50000000);
		guiGraphics.fill(panelX, panelY, panelX + panelW, panelY + panelH, 0xC0101010);
		guiGraphics.fill(panelX, panelY, panelX + panelW, panelY + 24, 0x80202020);
		guiGraphics.drawCenteredString(this.font, this.title, panelX + panelW / 2, panelY + 8, 0xFFFFFFFF);

		super.render(guiGraphics, mx, my, delta);

		boolean overContext = isMouseOverContextMenu(mx, my);
		int hoverIdx = (!overContext && isMouseOverGrid(mx, my)) ? indexAt(mx, my) : -1;
		guiGraphics.enableScissor(gridX, gridY, gridX + gridW, gridY + gridH);
		int start = scrollRow * cols;
		int end = Math.min(cells.size(), start + (visibleRows + 1) * cols);
		for (int i = start; i < end; i++) {
			int local = i - start;
			int row = local / cols;
			int col = local % cols;
			int x = gridX + col * cell;
			int y = gridY + row * cell;

			if (separatorStartCell >= 0 && i >= separatorStartCell && i < separatorEndCell) {
				if (col == 0) {
					int mid = y + cell / 2;
					guiGraphics.fill(gridX, mid, gridX + gridW, mid + 1, 0x304C9AFF);
					guiGraphics.drawString(this.font, Component.literal("All Images"), gridX + 2, y + 4, 0xFF8FA0B3, false);
				}
				continue;
			}
			String name = cells.get(i);
			if (name == null) {
				continue;
			}
			boolean isCurrent = currentSelected != null && currentSelected.equals(name);

			guiGraphics.fill(x, y, x + cell, y + cell, 0x12000000);
			guiGraphics.renderOutline(x, y, cell, cell, 0x20000000);
			if (pinnedSet.contains(name)) {
				guiGraphics.renderOutline(x + 1, y + 1, cell - 2, cell - 2, 0xFFE7C14D);
			}
			if (isCurrent) {
				guiGraphics.renderOutline(x, y, cell, cell, 0xFFFFFFFF);
				guiGraphics.renderOutline(x + 1, y + 1, cell - 2, cell - 2, 0xFF111111);
			}
			if (i == hoverIdx) {
				guiGraphics.fill(x, y, x + cell, y + cell, 0x204C9AFF);
				guiGraphics.renderOutline(x, y, cell, cell, 0xFF4C9AFF);
			}

			drawTile(guiGraphics, name, x + TILE_INSET, y + TILE_INSET, cell - TILE_INSET * 2);
		}
		guiGraphics.disableScissor();

		// Empty state
		if (cells.isEmpty()) {
			String msg = all.isEmpty()
				? "Drag image files here, or click \"Open folder\"."
				: "No matches.";
			guiGraphics.drawCenteredString(this.font, Component.literal(msg), gridX + gridW / 2, gridY + Math.max(8, gridH / 2 - 4), 0xFFAAB0B6);
		}

		// Scrollbar
		int rows = rowsTotal();
		if (rows > visibleRows) {
			int trackX = gridX + gridW + 3;
			int trackY0 = gridY;
			int trackY1 = gridY + gridH;
			int trackH = trackY1 - trackY0;
			int thumbH = Math.max(18, (int) Math.round((double) visibleRows / (double) rows * trackH));
			int maxRow = Math.max(1, rows - visibleRows);
			int thumbY = trackY0 + (int) Math.round((scrollRow / (double) maxRow) * (trackH - thumbH));
			guiGraphics.fill(trackX, trackY0, trackX + 2, trackY1, 0x3FFFFFFF);
			guiGraphics.fill(trackX, thumbY, trackX + 2, thumbY + thumbH, 0xB0FFFFFF);
		}

		// Hover tooltip
		if (!overContext && hoverIdx >= 0 && hoverIdx < cells.size()) {
			String name = cells.get(hoverIdx);
			if (name != null) {
				String hint = pinnedSet.contains(name) ? " (Favorited)" : "";
				guiGraphics.setTooltipForNextFrame(Component.literal(name + hint), mouseX, mouseY);
			}
		}

		if (contextMenuOpen && contextEntry != null) {
			renderContextMenu(guiGraphics, mx, my);
		}
		if (zoomMenuOpen) {
			renderZoomMenu(guiGraphics, mx, my);
		}

		guiGraphics.pose().popMatrix();
	}

	private void renderZoomMenu(GuiGraphics g, int mx, int my) {
		int badgeX = zoomButtonRect[0];
		int badgeY = zoomButtonRect[1];
		int badgeW = zoomButtonRect[2];
		int badgeH = zoomButtonRect[3];

		if (zoomMenuOpen) {
			int rowH = 14;
			int w = zoomMenuWidth();
			int x0 = badgeX + badgeW - w;
			int y0 = badgeY + badgeH + 2;
			int h = rowH * ZOOM_PRESETS.length;
			g.fill(x0, y0, x0 + w, y0 + h, 0xE8101010);
			g.renderOutline(x0, y0, w, h, 0xFF4C9AFF);
			for (int i = 0; i < ZOOM_PRESETS.length; i++) {
				int rowY = y0 + i * rowH;
				boolean rowHover = mx >= x0 && mx <= x0 + w && my >= rowY && my < rowY + rowH;
				if (rowHover) {
					g.fill(x0 + 1, rowY, x0 + w - 1, rowY + rowH, 0x404C9AFF);
				}
				boolean current = Math.abs(zoom - ZOOM_PRESETS[i]) < 0.005F;
				String pct = (current ? "• " : "  ") + Math.round(ZOOM_PRESETS[i] * 100.0F) + "%";
				g.drawString(this.font, Component.literal(pct), x0 + 6, rowY + 3, 0xFFE6E6E6, false);
			}
		}
	}

	private void renderContextMenu(GuiGraphics g, int mouseX, int mouseY) {
		int w = contextMenuWidth();
		int h = contextMenuHeight();
		int x0 = contextMenuLeft(w);
		int y0 = contextMenuTop(h);
		String label = pinnedSet.contains(contextEntry) ? "Unfavorite" : "Favorite";
		boolean hovered = isMouseOverContextMenu(mouseX, mouseY);
		int bg = hovered ? 0xFF1A2633 : 0xE0101010;
		g.fill(x0, y0, x0 + w, y0 + h, bg);
		g.fill(x0, y0, x0 + w, y0 + 1, 0xFF4C9AFF);
		g.fill(x0, y0 + h - 1, x0 + w, y0 + h, 0xFF4C9AFF);
		if (hovered) {
			g.renderOutline(x0, y0, w, h, 0xFF4C9AFF);
		}
		g.drawString(this.font, Component.literal(label), x0 + 7, y0 + Math.max(2, (h - 8) / 2), 0xFFE6E6E6, false);
	}

	private void drawTile(GuiGraphics g, String filename, int x, int y, int size) {
		Identifier tex = CustomIcons.resolve(filename);
		if (tex == null) {
			g.fill(x, y, x + size, y + size, 0x40FF4040);
			g.drawCenteredString(this.font, Component.literal("?"), x + size / 2, y + (size - 9) / 2, 0xFFFF8080);
			return;
		}
		int[] dims = CustomIcons.pixelSize(filename);
		int texW = dims != null ? dims[0] : size;
		int texH = dims != null ? dims[1] : size;
		float fit = Math.min(size / (float) Math.max(1, texW), size / (float) Math.max(1, texH));
		int drawW = Math.max(1, Math.round(texW * fit));
		int drawH = Math.max(1, Math.round(texH * fit));
		int drawX = x + (size - drawW) / 2;
		int drawY = y + (size - drawH) / 2;
		g.blit(RenderPipelines.GUI_TEXTURED, tex, drawX, drawY, 0.0F, 0.0F, drawW, drawH, texW, texH, texW, texH);
	}

	@Override
	public void onFilesDrop(List<Path> paths) {
		if (paths == null || paths.isEmpty()) {
			return;
		}
		Path destDir = WwPaths.ensureCustomIconsDir();
		String lastImported = null;
		int imported = 0;
		for (Path src : paths) {
			if (src == null || !Files.isRegularFile(src)) {
				continue;
			}
			String name = src.getFileName().toString();
			if (!SUPPORTED_EXTS.contains(extension(name))) {
				continue;
			}
			Path dest = destDir.resolve(name);
			try {
				Files.copy(src, dest, StandardCopyOption.REPLACE_EXISTING);
				CustomIcons.invalidate(name);
				lastImported = name;
				imported++;
			} catch (IOException e) {
				LOGGER.warn("Failed to import dropped image {} into {}", src, destDir, e);
			}
		}
		if (imported > 0) {
			rebuildList();
			applyFilter(searchBox != null ? searchBox.getValue() : "");
		}
	}

	private static String extension(String name) {
		int dot = name.lastIndexOf('.');
		return dot >= 0 ? name.substring(dot + 1).toLowerCase(Locale.ROOT) : "";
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
