package com.wwaypoints.client.screen;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.wwaypoints.client.WaypointStorage;
import com.wwaypoints.client.ModPaths;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.UiScale;
import com.wwaypoints.WaypointsClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.LevelSummary;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class ImportFromWorldScreen extends com.wwaypoints.client.compat.CompatScreen {
	private enum SourceKind { SINGLEPLAYER, MULTIPLAYER }

	private record WorldEntry(SourceKind kind, String worldId, WaypointStorage.WorldLocation location, String title, String subtitle, int waypointCount) {}

	private record Row(boolean header, String headerText, WorldEntry entry) {}

	private final Screen parent;
	private float screenScale = 1.0f;

	private int panelX;
	private int panelY;
	private int panelW;
	private int panelH;
	private int listX;
	private int listY;
	private int listW;
	private int listH;

	private int scrollPx;
	private int maxScrollPx;
	private boolean draggingScrollbar;
	private double scrollbarGrabOffset;
	private List<Row> rows = List.of();
	private WorldEntry selected;

	private String status;
	private long statusUntilMs;

	public ImportFromWorldScreen(Screen parent) {
		super(Component.literal("Import From Another World"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		this.clearWidgets();
		UiDropdown.closeAnyMenu();

		Minecraft mc = Minecraft.getInstance();
		screenScale = UiScale.menuScaleFactor(mc, WaypointsClient.getConfig());
		int actualW = mc.getWindow().getGuiScaledWidth();
		int actualH = mc.getWindow().getGuiScaledHeight();
		this.width = Math.max(1, Math.round(actualW / screenScale));
		this.height = Math.max(1, Math.round(actualH / screenScale));

		int outerMargin = 12;
		panelW = Math.min(this.width - outerMargin * 2, 660);
		panelH = Math.min(this.height - outerMargin * 2, 440);
		panelW = Math.max(320, panelW);
		panelH = Math.max(240, panelH);
		panelX = (this.width - panelW) / 2;
		panelY = (this.height - panelH) / 2;

		int pad = 14;
		int headerH = 24;
		int rowH = 20;
		int btnW = 110;
		int btnGap = 8;

		int innerX = panelX + pad;
		int innerW = panelW - pad * 2;
		int bottomY = panelY + panelH - pad - rowH;

		listX = innerX;
		listY = panelY + headerH + pad;
		listW = innerW;
		listH = Math.max(1, bottomY - btnGap - listY);

		UiButton back = new UiButton(innerX, bottomY, btnW, rowH, Component.literal("Back"), this::closeToParent);
		addRenderableWidget(back);

		UiButton refresh = new UiButton(innerX + btnW + btnGap, bottomY, btnW, rowH, Component.literal("Refresh"), () -> {
			scrollPx = 0;
			rebuildRows();
		});
		addRenderableWidget(refresh);

		int importW = Math.max(140, innerW - (btnW * 2 + btnGap * 2));
		int importX = panelX + panelW - pad - importW;
		UiButton importBtn = new UiButton(importX, bottomY, importW, rowH, Component.literal("Import"), this::openImportChoice, true, UiButton.Style.PRIMARY);
		addRenderableWidget(importBtn);

		rebuildRows();
	}

	private void rebuildRows() {
		List<WorldEntry> single = loadSingleplayerWorlds();
		List<WorldEntry> multi = loadMultiplayerWorlds();

		ArrayList<Row> r = new ArrayList<>();
		if (!single.isEmpty()) {
			r.add(new Row(true, "Singleplayer", null));
			for (WorldEntry e : single) r.add(new Row(false, null, e));
		}
		if (!multi.isEmpty()) {
			r.add(new Row(true, "Multiplayer", null));
			for (WorldEntry e : multi) r.add(new Row(false, null, e));
		}
		this.rows = r;

		if (selected != null) {
			boolean still = false;
			for (Row row : rows) {
				if (row != null && !row.header && row.entry != null && row.entry.worldId.equals(selected.worldId)) {
					still = true;
					break;
				}
			}
			if (!still) {
				selected = null;
			}
		}

		recomputeScrollBounds();
	}

	private void recomputeScrollBounds() {
		int contentH = rowsHeight();
		maxScrollPx = Math.max(0, contentH - listH);
		scrollPx = UiListViewport.clampPixelScroll(scrollPx, maxScrollPx);
	}

	private int rowsHeight() {
		int h = 0;
		for (Row row : rows) {
			if (row == null) continue;
			h += row.header ? 16 : 30;
		}
		if (h > 0) h += 6;
		return h;
	}

	private List<WorldEntry> loadSingleplayerWorlds() {
		ArrayList<WorldEntry> out = new ArrayList<>();
		Minecraft mc = Minecraft.getInstance();
		if (mc == null) return out;

		try {
			LevelStorageSource source = mc.getLevelSource();
			LevelStorageSource.LevelCandidates candidates = source.findLevelCandidates();
			Object summariesRaw = source.loadLevelSummaries(candidates);
			List<LevelSummary> summaries;
			if (summariesRaw instanceof java.util.concurrent.CompletableFuture<?> f) {
				@SuppressWarnings("unchecked")
				List<LevelSummary> joined = (List<LevelSummary>) f.join();
				summaries = joined;
			} else {
				@SuppressWarnings("unchecked")
				List<LevelSummary> direct = (List<LevelSummary>) summariesRaw;
				summaries = direct;
			}

			for (LevelSummary s : summaries) {
				if (s == null) continue;
				String folder;
				String name;
				try {
					folder = s.getLevelId();
				} catch (Throwable t) {
					folder = null;
				}
				try {
					name = s.getLevelName();
				} catch (Throwable t) {
					name = null;
				}
				if (folder == null || folder.isBlank()) continue;
				String worldId = ("sp_" + folder.trim()).replaceAll("[^a-zA-Z0-9_.-]", "_");
				WaypointStorage.WorldLocation location = new WaypointStorage.WorldLocation(ModPaths.WorldKind.SINGLEPLAYER, folder.trim());
				int count = countWaypoints(worldId, location);
				if (count <= 0) continue;
				String title = (name != null && !name.isBlank()) ? name : folder.trim();
				out.add(new WorldEntry(SourceKind.SINGLEPLAYER, worldId, location, title, folder.trim(), count));
			}
		} catch (Throwable ignored) {
		}

		out.sort(Comparator.comparing((WorldEntry e) -> e.title != null ? e.title.toLowerCase(Locale.ROOT) : "")
			.thenComparing(e -> e.subtitle != null ? e.subtitle.toLowerCase(Locale.ROOT) : ""));
		return out;
	}

	private List<WorldEntry> loadMultiplayerWorlds() {
		ArrayList<WorldEntry> out = new ArrayList<>();
		Minecraft mc = Minecraft.getInstance();
		if (mc == null) return out;
		try {
			ServerList list = new ServerList(mc);
			list.load();
			for (int i = 0; i < list.size(); i++) {
				ServerData s = list.get(i);
				if (s == null) continue;
				String ip = s.ip;
				if (ip == null || ip.isBlank()) continue;
				String worldId = ip.replaceAll("[^a-zA-Z0-9_.-]", "_");
				WaypointStorage.WorldLocation location = new WaypointStorage.WorldLocation(ModPaths.WorldKind.SERVER, worldId);
				int count = countWaypoints(worldId, location);
				if (count <= 0) continue;
				String title = s.name != null && !s.name.isBlank() ? s.name : ip;
				out.add(new WorldEntry(SourceKind.MULTIPLAYER, worldId, location, title, ip, count));
			}
		} catch (Throwable ignored) {
		}
		out.sort(Comparator.comparing((WorldEntry e) -> e.title != null ? e.title.toLowerCase(Locale.ROOT) : "")
			.thenComparing(e -> e.subtitle != null ? e.subtitle.toLowerCase(Locale.ROOT) : ""));
		return out;
	}

	private static int countWaypoints(String worldId, WaypointStorage.WorldLocation location) {
		if (worldId == null || worldId.isBlank()) {
			return 0;
		}
		JsonObject w = ImportExportDataService.exportWorld(location, worldId);
		if (w == null || !w.has("dimensions") || !w.get("dimensions").isJsonObject()) {
			return 0;
		}
		JsonObject dims = w.getAsJsonObject("dimensions");
		int count = 0;
		for (String dimId : dims.keySet()) {
			JsonElement el = dims.get(dimId);
			if (!el.isJsonObject()) continue;
			JsonObject dim = el.getAsJsonObject();
			if (dim.has("waypoints") && dim.get("waypoints").isJsonArray()) {
				count += dim.getAsJsonArray("waypoints").size();
			} else if (dim.has("items") && dim.get("items").isJsonArray()) {
				count += dim.getAsJsonArray("items").size();
			}
		}
		return count;
	}

	private void openImportChoice() {
		if (this.minecraft == null) {
			return;
		}
		if (selected == null) {
			setStatus("Select a world/server first.");
			return;
		}
		String currentWorldId = WaypointsClient.getCurrentWorldId();
		if (currentWorldId == null || currentWorldId.isBlank()) {
			setStatus("Join a world/server first.");
			return;
		}
		JsonObject world = ImportExportDataService.exportWorld(selected.location, selected.worldId);
		if (world == null || !world.has("dimensions") || !world.get("dimensions").isJsonObject()) {
			setStatus("No waypoint data found.");
			return;
		}
		JsonObject dims = world.getAsJsonObject("dimensions");
		if (dims.size() <= 0) {
			setStatus("No waypoint data found.");
			return;
		}

		String targetLabel = ImportExportDataService.currentWorldOrServerLabel(this.minecraft);
		ScreenPopupHost.open(this, ImportDecisionScreen.choose(
			this,
			"Would you like to add to " + targetLabel + " or override it?",
			"Add to " + targetLabel,
			"Override " + targetLabel,
			() -> onImportAdd(world),
			() -> onImportOverride(world),
			"Cancel",
			() -> ScreenPopupHost.closeTo(this)
		));
	}

	private void onImportOverride(JsonObject world) {
		int imported = ImportExportDataService.applyImportSingleWorldOverrideCurrent(world);
		if (imported < 0) {
			setStatus("Import failed.");
		} else {
			setStatus("Import complete (" + ImportExportScreen.formatWaypointCount(imported) + ").");
		}
		if (this.minecraft != null) {
			ScreenPopupHost.closeTo(this);
		}
	}

	private void onImportAdd(JsonObject world) {
		if (this.minecraft == null) {
			return;
		}
		String currentWorldId = WaypointsClient.getCurrentWorldId();
		if (currentWorldId == null || currentWorldId.isBlank()) {
			setStatus("Join a world/server first.");
			ScreenPopupHost.closeTo(this);
			return;
		}
		JsonObject dims = world.has("dimensions") && world.get("dimensions").isJsonObject()
			? world.getAsJsonObject("dimensions")
			: new JsonObject();
		boolean hasOverlaps = ImportExportDataService.hasAnyOverlapsWithCurrentWorld(dims, currentWorldId);
		if (!hasOverlaps) {
			int imported = ImportExportDataService.applyImportSingleWorldAddToCurrent(world, MergeConflictPolicy.KEEP_CURRENT);
			setStatus(imported >= 0 ? ("Import complete (" + ImportExportScreen.formatWaypointCount(imported) + ").") : "Import failed.");
			ScreenPopupHost.closeTo(this);
			return;
		}

		String targetLabel = ImportExportDataService.currentWorldOrServerLabel(this.minecraft);
		ScreenPopupHost.open(this, ImportDecisionScreen.choose(this,
			"Some waypoints will overlap in " + targetLabel + ". What would you like to do?",
			"Keep Existing",
			"Override Existing",
			() -> {
				int imported = ImportExportDataService.applyImportSingleWorldAddToCurrent(world, MergeConflictPolicy.KEEP_CURRENT);
				setStatus(imported >= 0 ? ("Import complete (" + ImportExportScreen.formatWaypointCount(imported) + ").") : "Import failed.");
				if (this.minecraft != null) {
					ScreenPopupHost.closeTo(this);
				}
			},
			() -> {
				int imported = ImportExportDataService.applyImportSingleWorldAddToCurrent(world, MergeConflictPolicy.OVERRIDE_CONFLICTS);
				setStatus(imported >= 0 ? ("Import complete (" + ImportExportScreen.formatWaypointCount(imported) + ").") : "Import failed.");
				if (this.minecraft != null) {
					ScreenPopupHost.closeTo(this);
				}
			},
			"Cancel",
			() -> {
				if (this.minecraft != null) {
					ScreenPopupHost.closeTo(this);
				}
			}
		));
	}

	private void setStatus(String msg) {
		this.status = msg;
		this.statusUntilMs = System.currentTimeMillis() + 4000L;
	}

	private void closeToParent() {
		if (this.minecraft != null) {
			ScreenPopupHost.closeTo(parent);
		}
	}

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		if (event != null) {
			event = new net.minecraft.client.input.MouseButtonEvent(event.x() / screenScale, event.y() / screenScale, event.buttonInfo());
		}
		if (event != null && event.button() == 0) {
			double mx = event.x();
			double my = event.y();
			if (handleScrollbarClick(mx, my)) {
				return true;
			}
			if (mx >= listX && mx <= listX + listW && my >= listY && my <= listY + listH) {
				int y = listY + 6 - scrollPx;
				for (Row row : rows) {
					if (row == null) continue;
					int h = row.header ? 16 : 30;
					if (!row.header && row.entry != null) {
						if (my >= y && my <= y + h) {
							selected = row.entry;
							return true;
						}
					}
					y += h;
				}
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dragX, double dragY) {
		if (event == null) {
			return false;
		}
		net.minecraft.client.input.MouseButtonEvent scaled = new net.minecraft.client.input.MouseButtonEvent(event.x() / screenScale, event.y() / screenScale, event.buttonInfo());
		if (scaled.button() == 0 && draggingScrollbar) {
			scrollbarDragTo(scaled.y());
			return true;
		}
		return super.mouseDragged(scaled, dragX / screenScale, dragY / screenScale);
	}

	@Override
	public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
		if (event == null) {
			return false;
		}
		net.minecraft.client.input.MouseButtonEvent scaled = new net.minecraft.client.input.MouseButtonEvent(event.x() / screenScale, event.y() / screenScale, event.buttonInfo());
		if (scaled.button() == 0 && draggingScrollbar) {
			draggingScrollbar = false;
			return true;
		}
		return super.mouseReleased(scaled);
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
		double mx = mouseX / screenScale;
		double my = mouseY / screenScale;
		if (mx >= listX && mx <= listX + listW && my >= listY && my <= listY + listH) {
			scrollPx = UiListViewport.scrollPixelsByWheel(scrollPx, deltaY, 18, maxScrollPx);
			return true;
		}
		//? if >=1.20.2 {
		return super.mouseScrolled(mx, my, deltaX, deltaY);
		//?} else {
		/*return super.mouseScrolled(mx, my, deltaY);
		*///?}
	}

	private boolean handleScrollbarClick(double mouseX, double mouseY) {
		if (maxScrollPx <= 0) {
			return false;
		}
		int trackX = listX + listW + 3;
		if (!UiListViewport.scrollbarTrackContains(mouseX, mouseY, trackX, listY, listH, 5)) {
			return false;
		}
		UiListViewport.ScrollbarThumb thumb = UiListViewport.scrollbarThumb(listY, listH, listH, rowsHeight(), scrollPx, 18);
		if (thumb == null) {
			return false;
		}
		if (mouseY >= thumb.y() && mouseY <= thumb.y() + thumb.height()) {
			scrollbarGrabOffset = mouseY - thumb.y();
		} else {
			scrollbarGrabOffset = thumb.height() / 2.0;
			scrollbarDragTo(mouseY);
		}
		draggingScrollbar = true;
		return true;
	}

	private void scrollbarDragTo(double mouseY) {
		scrollPx = UiListViewport.clampPixelScroll(
			(int)Math.round(UiListViewport.scrollForScrollbarClick(mouseY, scrollbarGrabOffset, listY, listH, listH, rowsHeight(), 18)),
			maxScrollPx
		);
	}

	@Override
	public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
		if (event != null && event.key() == GLFW.GLFW_KEY_ESCAPE) {
			closeToParent();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
		int mx = (int) Math.round(mouseX / screenScale);
		int my = (int) Math.round(mouseY / screenScale);
		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).pushMatrix();
		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).scale(screenScale, screenScale);

		ModConfig cfg = WaypointsClient.getConfig();
		int darkness = UiConfigValues.menuBackgroundDarknessPercent(cfg, 60);
		int alpha = (int) Math.round((darkness / 100.0) * 255.0);
		if (!ScreenPopupHost.isRenderingHostedPopup()) {
			guiGraphics.fill(0, 0, this.width, this.height, (alpha << 24));
		}

		guiGraphics.fill(panelX, panelY, panelX + panelW, panelY + panelH,
			ScreenPopupHost.isRenderingHostedPopup() ? UiTheme.POPUP_PANEL_BG : UiTheme.PANEL_BG);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(guiGraphics, panelX, panelY, panelW, panelH, UiTheme.PANEL_BORDER);
		guiGraphics.fill(panelX, panelY, panelX + panelW, panelY + 24,
			ScreenPopupHost.isRenderingHostedPopup() ? UiTheme.POPUP_HEADER_BG : UiTheme.PANEL_HEADER_BG);
		guiGraphics.drawCenteredString(this.font, this.title, panelX + panelW / 2, panelY + 8, UiTheme.TEXT);

		guiGraphics.fill(listX, listY, listX + listW, listY + listH, UiTheme.CONTROL_BG_DISABLED);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(guiGraphics, listX, listY, listW, listH, UiTheme.PANEL_BORDER);

		int y = listY + 6 - scrollPx;
		boolean anyEntries = false;
		for (Row row : rows) {
			if (row == null) continue;
			int h = row.header ? 16 : 30;
			if (y + h < listY) {
				y += h;
				continue;
			}
			if (y > listY + listH) {
				break;
			}

			if (row.header) {
				String label = row.headerText != null ? row.headerText : "";
				guiGraphics.drawString(this.font, Component.literal(label), listX + 10, y + 3, UiTheme.ACCENT, false);
			} else if (row.entry != null) {
				anyEntries = true;
				WorldEntry e = row.entry;
				boolean hovered = mx >= listX && mx <= listX + listW && my >= y && my <= y + h;
				boolean isSelected = selected != null && selected.worldId.equals(e.worldId);
				int bg = isSelected ? UiTheme.ROW_SELECTED_BG : hovered ? UiTheme.ROW_HOVER_BG : 0;
				if (bg != 0) {
					guiGraphics.fill(listX + 1, y, listX + listW - 1, y + h, bg);
				}
				if (isSelected) {
					guiGraphics.fill(listX + 1, y, listX + 3, y + h, UiTheme.ROW_SELECTED_STRIP);
				}

				String title = e.title != null ? e.title : "";
				String sub = e.subtitle != null ? e.subtitle : "";
				String countText = e.waypointCount + " wp";
				int countW = this.font.width(countText);
				int rightX = listX + listW - 10 - countW;

				int titleMaxW = Math.max(0, rightX - (listX + 10) - 10);
				String drawTitle = title;
				if (this.font.width(drawTitle) > titleMaxW && titleMaxW > this.font.width("ƒ?İ")) {
					drawTitle = this.font.plainSubstrByWidth(drawTitle, titleMaxW - this.font.width("ƒ?İ")) + "ƒ?İ";
				}
				guiGraphics.drawString(this.font, Component.literal(drawTitle), listX + 10, y + 6, UiTheme.TEXT, false);

				String drawSub = sub;
				if (this.font.width(drawSub) > titleMaxW && titleMaxW > this.font.width("ƒ?İ")) {
					drawSub = this.font.plainSubstrByWidth(drawSub, titleMaxW - this.font.width("ƒ?İ")) + "ƒ?İ";
				}
				guiGraphics.drawString(this.font, Component.literal(drawSub), listX + 10, y + 18, UiTheme.TEXT_SUBTLE, false);

				guiGraphics.drawString(this.font, Component.literal(countText), rightX, y + 12, UiTheme.TEXT_MUTED, false);
			}

			y += h;
		}

		if (!anyEntries) {
			guiGraphics.drawCenteredString(this.font, Component.literal("No worlds/servers with waypoints found."), listX + listW / 2, listY + listH / 2 - 4, UiTheme.TEXT_SUBTLE);
		}
		renderScrollbar(guiGraphics);

		super.render(guiGraphics, mx, my, partialTick);

		if (status != null && System.currentTimeMillis() < statusUntilMs) {
			guiGraphics.drawCenteredString(this.font, Component.literal(status), panelX + panelW / 2, panelY + panelH - 46, UiTheme.TEXT_MUTED);
		}

		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).popMatrix();
	}

	private void renderScrollbar(GuiGraphics guiGraphics) {
		if (maxScrollPx <= 0) {
			return;
		}
		int trackX = listX + listW + 3;
		UiListViewport.ScrollbarThumb thumb = UiListViewport.scrollbarThumb(listY, listH, listH, rowsHeight(), scrollPx, 18);
		if (thumb == null) {
			return;
		}
		guiGraphics.fill(trackX, listY, trackX + 2, listY + listH, 0x3FFFFFFF);
		guiGraphics.fill(trackX, thumb.y(), trackX + 2, thumb.y() + thumb.height(), 0xB0FFFFFF);
	}
}
