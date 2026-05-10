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
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;

public final class CustomIconPickerScreen extends Screen {
	private static final Logger LOGGER = LoggerFactory.getLogger("wwaypoints");
	private static final int PANEL_W = 480;
	private static final int PANEL_H = 320;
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
	private final List<String> filtered = new ArrayList<>();
	private int scrollRow;
	private int cell;
	private int pad;
	private float screenScale = 1.0f;
	private float zoom = 1.0F;
	private boolean zoomMenuOpen;
	private final int[] zoomBadgeRect = new int[4];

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
		int actionsW = 156;
		searchBox = new EditBox(this.font, panelX + pad, searchY, panelW - pad * 2 - actionsW - 6, btnH, Component.literal("Search"));
		searchBox.setHint(Component.literal("Search files..."));
		searchBox.setResponder(v -> {
			applyFilter(v);
			scrollRow = 0;
		});
		addRenderableWidget(searchBox);

		int actionsX = panelX + panelW - pad - actionsW;
		int openW = 90;
		int refreshW = actionsW - openW - 4;
		GlassyButton openFolder = new GlassyButton(actionsX, searchY, openW, btnH, Component.literal("Open folder"), WwPaths::openCustomIconsInExplorer);
		addRenderableWidget(openFolder);
		GlassyButton refresh = new GlassyButton(actionsX + openW + 4, searchY, refreshW, btnH, Component.literal("Refresh"), () -> {
			CustomIcons.invalidateAll();
			rebuildList();
			applyFilter(searchBox != null ? searchBox.getValue() : "");
		});
		addRenderableWidget(refresh);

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

	private void applyFilter(String query) {
		String q = query != null ? query.trim().toLowerCase(Locale.ROOT) : "";
		filtered.clear();
		for (String name : all) {
			if (q.isEmpty() || name.toLowerCase(Locale.ROOT).contains(q)) {
				filtered.add(name);
			}
		}
		int maxRow = Math.max(0, rowsTotal() - visibleRows);
		scrollRow = Mth.clamp(scrollRow, 0, maxRow);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
		double mx = mouseX / screenScale;
		double my = mouseY / screenScale;
		if (zoomMenuOpen) {
			zoomMenuOpen = false;
			return true;
		}
		if (isMouseOverGrid(mx, my)) {
			if (isCtrlDown()) {
				float factor = deltaY > 0 ? 1.1F : (deltaY < 0 ? 1.0F / 1.1F : 1.0F);
				setZoom(zoom * factor);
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
		if (zoomMenuOpen && e.button() == 0) {
			int idx = zoomMenuIndexAt(e.x(), e.y());
			if (idx >= 0) {
				setZoom(ZOOM_PRESETS[idx]);
				zoomMenuOpen = false;
				return true;
			}
			zoomMenuOpen = false;
			// fall through so a click can still hit the badge or grid below
		}
		if (e.button() == 0 && isOverZoomBadge(e.x(), e.y())) {
			if (doubleClick) {
				setZoom(1.0F);
				zoomMenuOpen = false;
			} else {
				zoomMenuOpen = !zoomMenuOpen;
			}
			return true;
		}
		if (isMouseOverGrid(e.x(), e.y()) && e.button() == 0) {
			int idx = indexAt(e.x(), e.y());
			if (idx >= 0 && idx < filtered.size()) {
				select(filtered.get(idx));
				return true;
			}
		}
		return super.mouseClicked(e, doubleClick);
	}

	private boolean isOverZoomBadge(double mx, double my) {
		return zoomBadgeRect[2] > 0
			&& mx >= zoomBadgeRect[0] && mx <= zoomBadgeRect[0] + zoomBadgeRect[2]
			&& my >= zoomBadgeRect[1] && my <= zoomBadgeRect[1] + zoomBadgeRect[3];
	}

	private int zoomMenuIndexAt(double mx, double my) {
		if (!zoomMenuOpen) return -1;
		int rowH = 14;
		int w = zoomMenuWidth();
		int x0 = zoomBadgeRect[0] + zoomBadgeRect[2] - w;
		int y0 = zoomBadgeRect[1] + zoomBadgeRect[3] + 2;
		if (mx < x0 || mx > x0 + w) return -1;
		int idx = (int) Math.floor((my - y0) / rowH);
		return idx >= 0 && idx < ZOOM_PRESETS.length ? idx : -1;
	}

	private int zoomMenuWidth() {
		return 64;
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
		return (filtered.size() + cols - 1) / cols;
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

		int hoverIdx = isMouseOverGrid(mx, my) ? indexAt(mx, my) : -1;
		guiGraphics.enableScissor(gridX, gridY, gridX + gridW, gridY + gridH);
		int start = scrollRow * cols;
		int end = Math.min(filtered.size(), start + (visibleRows + 1) * cols);
		for (int i = start; i < end; i++) {
			int local = i - start;
			int row = local / cols;
			int col = local % cols;
			int x = gridX + col * cell;
			int y = gridY + row * cell;

			String name = filtered.get(i);
			boolean isCurrent = currentSelected != null && currentSelected.equals(name);

			guiGraphics.fill(x, y, x + cell, y + cell, 0x12000000);
			guiGraphics.renderOutline(x, y, cell, cell, 0x20000000);
			if (isCurrent) {
				guiGraphics.renderOutline(x + 1, y + 1, cell - 2, cell - 2, 0xFFE7C14D);
			}
			if (i == hoverIdx) {
				guiGraphics.fill(x, y, x + cell, y + cell, 0x204C9AFF);
				guiGraphics.renderOutline(x, y, cell, cell, 0xFF4C9AFF);
			}

			drawTile(guiGraphics, name, x + TILE_INSET, y + TILE_INSET, cell - TILE_INSET * 2);
		}
		guiGraphics.disableScissor();

		// Empty state
		if (filtered.isEmpty()) {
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
		if (hoverIdx >= 0 && hoverIdx < filtered.size()) {
			guiGraphics.setTooltipForNextFrame(Component.literal(filtered.get(hoverIdx)), mouseX, mouseY);
		}

		renderZoomBadge(guiGraphics, mx, my);

		guiGraphics.pose().popMatrix();
	}

	private void renderZoomBadge(GuiGraphics g, int mx, int my) {
		String label = Math.round(zoom * 100.0F) + "%";
		int textW = this.font.width(label);
		int badgeW = textW + 12;
		int badgeH = 14;
		int badgeX = gridX + gridW - badgeW;
		int badgeY = gridY - badgeH - 2;
		zoomBadgeRect[0] = badgeX;
		zoomBadgeRect[1] = badgeY;
		zoomBadgeRect[2] = badgeW;
		zoomBadgeRect[3] = badgeH;

		boolean hovered = isOverZoomBadge(mx, my);
		int bg = hovered ? 0xC04C9AFF : 0x80202833;
		g.fill(badgeX, badgeY, badgeX + badgeW, badgeY + badgeH, bg);
		g.renderOutline(badgeX, badgeY, badgeW, badgeH, 0x80FFFFFF);
		g.drawString(this.font, Component.literal(label), badgeX + 6, badgeY + 3, 0xFFFFFFFF, false);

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
