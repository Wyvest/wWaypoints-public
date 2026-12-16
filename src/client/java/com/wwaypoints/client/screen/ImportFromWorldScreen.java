package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.WidgetVisibility;

import com.google.gson.JsonObject;
import com.wwaypoints.client.WaypointSaveCatalog;
import com.wwaypoints.client.WaypointSaveManagement;
import com.wwaypoints.client.LanWorldSession;
import com.wwaypoints.client.WaypointStorage;
import com.wwaypoints.client.ModPaths;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.WaypointsClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public final class ImportFromWorldScreen extends com.wwaypoints.client.compat.CompatScreen implements ImportUiChrome.ScaleOwner {
	private static final int LIST_TOP_PADDING = 6;

	private record WorldEntry(String key, WaypointSaveCatalog.Save save, String title, String subtitle, int waypointCount) {}

	private record Row(boolean header, String headerText, WorldEntry entry) {}

	private final Screen parent;
	private final boolean manage;
	private final LanWorldSession.Token lanSession = LanWorldSession.token();
	private float screenScale = 1.0f;

	private int panelX;
	private int panelY;
	private int footerHeight() { return manage && !rows.isEmpty() ? 74 : ImportUiChrome.ACTION_FOOTER_HEIGHT; }
	private int panelW;
	private int panelH;
	private int listX;
	private int listY;
	private int listW;
	private int listH;
	private int statusY;

	private int scrollPx;
	private int maxScrollPx;
	private boolean draggingScrollbar;
	private double scrollbarGrabOffset;
	private List<Row> rows = List.of();
	private WorldEntry selected;
	private UiButton importButton;
	private final List<UiButton> selectionActions = new ArrayList<>();

	private String status;
	private String catalogError;
	private List<FormattedCharSequence> descriptionLines = List.of();
	private long statusUntilMs;

	public ImportFromWorldScreen(Screen parent) {
		this(parent, false);
	}

	private ImportFromWorldScreen(Screen parent, boolean manage) {
		super(Component.literal(manage ? "Saved waypoints" : "Import saved waypoints"));
		this.parent = parent;
		this.manage = manage;
	}

	public static ImportFromWorldScreen manageSaves(Screen parent) { return new ImportFromWorldScreen(parent, true); }

	@Override public float importUiScale() { return screenScale; }

	@Override
	protected void init() {
		this.clearWidgets();
		selectionActions.clear();
		draggingScrollbar = false;
		UiDropdown.closeAnyMenu();

		Minecraft mc = Minecraft.getInstance();
		screenScale = ImportUiChrome.parentScale(parent);
		int actualW = mc.getWindow().getGuiScaledWidth();
		int actualH = mc.getWindow().getGuiScaledHeight();
		screenScale = ModalScaleFit.fit(screenScale, mc.getWindow().getGuiScale(), actualW, actualH, 452, 300);
		this.width = Math.max(1, Math.round(actualW / screenScale));
		this.height = Math.max(1, Math.round(actualH / screenScale));

		int outerMargin = 12;
		panelW = Math.min(this.width - outerMargin * 2, 540);
		rebuildRows();
		panelH = Math.min(this.height - outerMargin * 2, Math.max(rows.isEmpty() ? 180 : 240, Math.min(380, 156 + rowsHeight() + (manage ? 30 : 0))));
		panelW = Math.max(320, panelW);
		panelH = Math.max(rows.isEmpty() ? 180 : 240, panelH);
		panelX = (this.width - panelW) / 2;
		panelY = (this.height - panelH) / 2;
		descriptionLines = UiRenderUtil.wrapWithEllipsis(font,
			manage ? "Waypoint saves only. Your Minecraft worlds are unaffected." : ImportUiChrome.destination(), panelW - 28, 2);
		addRenderableWidget(ImportUiChrome.closeButton(panelX + panelW, panelY, this::closeToParent));

		int pad = 14;
		int headerH = rows.isEmpty() ? 34 : 66;
		int rowH = 20;
		int btnW = 90;
		int btnGap = 8;

		int innerX = panelX + pad;
		int innerW = panelW - pad * 2;
		int managementHeight = manage && !rows.isEmpty() ? rowH + btnGap : 0;
		int bottomY = ImportUiChrome.footerActionTop(panelY + panelH, footerHeight(), rowH + managementHeight) + managementHeight;

		listX = innerX;
		listY = panelY + headerH + pad;
		listW = innerW;
		int statusHeight = font.lineHeight + 3;
		int listBottom = panelY + panelH - footerHeight() - 5 - statusHeight;
		listH = Math.max(1, listBottom - listY);
		statusY = UiRenderUtil.centeredTextY(listBottom, statusHeight + 5, font.lineHeight);

		UiButton back = new UiButton(innerX, bottomY, btnW, rowH, Component.literal("Close"), this::closeToParent);
		addRenderableWidget(back);

		UiButton refresh = new UiButton(innerX + btnW + btnGap, bottomY, btnW, rowH, Component.literal(catalogError == null ? "Refresh" : "Retry"), () -> {
			scrollPx = 0;
			init();
		});
		addRenderableWidget(refresh);

		int importW = 146;
		int importX = panelX + panelW - pad - importW;
		importButton = new UiButton(importX, bottomY, importW, rowH, Component.literal("Import selected save"), this::openImportChoice, true, UiButton.Style.PRIMARY);
		if (!rows.isEmpty()) addRenderableWidget(importButton);
		if (manage && !rows.isEmpty()) initManagementButtons(innerX, innerW, bottomY - rowH - btnGap, rowH, btnGap);

		recomputeScrollBounds();
		updateSelectionActions();
	}

	private void rebuildRows() {
		ArrayList<Row> result = new ArrayList<>();
		catalogError = null;
		try {
			if (Minecraft.getInstance().level != null && WaypointStorage.getActiveLocation() != null) {
				WaypointsClient.saveWaypoints();
				WaypointStorage.flushPendingSaves();
			}
			var saves = WaypointSaveCatalog.list();
			for (ModPaths.WorldKind kind : ModPaths.WorldKind.values()) {
				var group = saves.stream().filter(save -> save.kind() == kind).toList();
				if (group.isEmpty()) continue;
				result.add(new Row(true, kind.folderName(), null));
				for (var save : group) result.add(new Row(false, null,
					new WorldEntry(save.directory().toString(), save, save.title(), save.subtitle(), save.waypointCount())));
			}
		} catch (java.io.IOException failure) {
			catalogError = "Could not read saved waypoints";
			org.slf4j.LoggerFactory.getLogger("wwaypoints").warn("Could not list saved waypoint worlds", failure);
		}
		rows = result;
		if (selected != null) selected = rows.stream().filter(row -> !row.header && row.entry.key.equals(selected.key))
			.map(Row::entry).findFirst().orElse(null);
		recomputeScrollBounds();
		updateSelectionActions();
	}

	private void updateSelectionActions() {
		for (UiButton action : selectionActions) { action.active = selected != null; WidgetVisibility.set(action, !rows.isEmpty()); }
		if (importButton != null) WidgetVisibility.set(importButton, !rows.isEmpty());
		if (importButton != null) importButton.active = selected != null && selected.waypointCount > 0
			&& Minecraft.getInstance().level != null;
	}

	private void addSelectionAction(UiButton action) {
		selectionActions.add(action);
		addRenderableWidget(action);
	}

	private void recomputeScrollBounds() {
		maxScrollPx = Math.max(0, rowsHeight() - listH);
		scrollPx = UiListViewport.clampPixelScroll(scrollPx, maxScrollPx);
	}

	private int rowsHeight() {
		return rows.stream().mapToInt(row -> row.header ? 22 : 38).sum() + (rows.isEmpty() ? 0 : LIST_TOP_PADDING);
	}

	private void revealSelection() {
		if (selected == null) return;
		int top = LIST_TOP_PADDING;
		int headerHeight = 0;
		for (Row row : rows) {
			if (row.entry == selected) break;
			headerHeight = row.header ? 22 : 0;
			top += row.header ? headerHeight : 38;
		}
		if (top < scrollPx) {
			scrollPx = top - headerHeight;
			if (scrollPx == LIST_TOP_PADDING) scrollPx = 0;
		}
		else if (top + 38 > scrollPx + listH) scrollPx = top + 38 - listH;
		scrollPx = UiListViewport.clampPixelScroll(scrollPx, maxScrollPx);
	}

	private void initManagementButtons(int x, int width, int y, int height, int gap) {
		boolean lan = LanWorldSession.current(lanSession, Minecraft.getInstance());
		int count = lan ? 4 : 2;
		int buttonWidth = (width - gap * (count - 1)) / count;
		addSelectionAction(new UiButton(x, y, buttonWidth, height, Component.literal("Rename label"), this::renameSave));
		addSelectionAction(new UiButton(x + buttonWidth + gap, y, buttonWidth, height, Component.literal("Delete save"), this::deleteSave));
		if (lan) {
			addSelectionAction(new UiButton(x + (buttonWidth + gap) * 2, y, buttonWidth, height,
				Component.literal("Use for LAN"), () -> selectLanSave(false)));
			addRenderableWidget(new UiButton(x + (buttonWidth + gap) * 3, y, buttonWidth, height,
				Component.literal("New LAN save"), () -> selectLanSave(true)));
		}
	}

	private void renameSave() {
		if (selected == null) { setStatus("Select a save first."); return; }
		var save = selected.save;
		ScreenPopupHost.open(this, new SimpleNameInputScreen(this, "Rename save label", save.title(), label -> {
			try {
				WaypointSaveManagement.rename(save, label);
				init();
				revealSelection();
				setStatus("Save label updated.");
			}
			catch (java.io.IOException failure) { showSaveFailure("Could not rename this save. Check that the waypoint folder is writable.", failure); }
			ScreenPopupHost.closeTo(this);
		}));
	}

	private void deleteSave() {
		if (selected == null) { setStatus("Select a save first."); return; }
		var save = selected.save;
		ScreenPopupHost.open(this, new StyledConfirmPopupScreen(this, Component.literal("Delete waypoint save?"),
			Component.literal("Remove \"" + save.title() + "\" from saved waypoints? A recovery copy is kept in Deleted Saves. The Minecraft world is unaffected."), confirmed -> {
				if (confirmed) {
					var active = WaypointStorage.getActiveLocation();
					try {
						WaypointStorage.flushPendingSaves();
						WaypointSaveManagement.archive(save, active == null ? null : ModPaths.worldDir(active.kind(), active.safeName()));
						init();
						setStatus("Waypoint save deleted; recovery copy retained.");
					} catch (java.io.IOException failure) { showSaveFailure("Could not delete this save. Check that the waypoint folder is writable.", failure); }
				}
				ScreenPopupHost.closeTo(this);
			}, Component.literal("Delete save"), Component.literal("Cancel")));
	}

	private void selectLanSave(boolean create) {
		if (!create && selected == null) { setStatus("Select a server save first."); return; }
		var save = selected == null ? null : selected.save;
		if (!create && (save.kind() != ModPaths.WorldKind.SERVER || !save.directory().equals(
			ModPaths.worldDir(ModPaths.WorldKind.SERVER, save.worldId()).toAbsolutePath().normalize()))) {
			setStatus("Use Import to copy waypoints from this save."); return;
		}
		String message = create ? "Start a separate waypoint save for this LAN world? The previous save remains available."
			: "Use \"" + save.title() + "\" whenever this LAN world is recognized? The current save remains available.";
		ScreenPopupHost.open(this, new StyledConfirmPopupScreen(this, Component.literal("LAN waypoint save"),
			Component.literal(message), confirmed -> {
				if (!confirmed) { ScreenPopupHost.closeTo(this); return; }
				try {
					LanWorldSession.select(lanSession, create ? null : save.worldId());
					closeToParent();
					if (parent instanceof SettingsScreen settings) settings.init();
				} catch (java.io.IOException failure) { showSaveFailure("Could not switch the LAN waypoint save. Your previous save is still available.", failure); ScreenPopupHost.closeTo(this); }
			}));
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
		if (Minecraft.getInstance().level == null || WaypointStorage.getActiveLocation() == null) {
			setStatus("Join a world/server first.");
			return;
		}
		JsonObject world;
		try { world = WaypointSaveCatalog.export(selected.save); }
		catch (java.io.IOException failure) {
			setStatus("Could not read this save. Check the game log.");
			org.slf4j.LoggerFactory.getLogger("wwaypoints").warn("Could not import saved waypoint world", failure);
			return;
		}
		if (world == null || !world.has("dimensions") || !world.get("dimensions").isJsonObject()) {
			setStatus("No waypoint data found.");
			return;
		}
		JsonObject dims = world.getAsJsonObject("dimensions");
		if (dims.size() <= 0) {
			setStatus("No waypoint data found.");
			return;
		}

		ScreenPopupHost.open(this, new ImportDecisionScreen(
			this, "Import waypoints",
			"Add waypoints or replace the destination’s waypoint save.",
			ImportUiChrome.destination(),
			new ImportDecisionScreen.Choice("Add waypoints", () -> onImportAdd(world)),
			new ImportDecisionScreen.Choice("Replace waypoint save", () -> onImportOverride(world))
		));
	}

	private void onImportOverride(JsonObject world) {
		int imported = ImportExportDataService.applyImportSingleWorldOverrideCurrent(world);
		if (imported < 0) {
			setStatus("Import failed.");
		} else {
			setStatus("Import complete (" + formatWaypointCount(imported) + ").");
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
			finishAdd(world, MergeConflictPolicy.KEEP_CURRENT);
			return;
		}

		// Return to the saved-world host before opening its next decision.
		ScreenPopupHost.closeTo(this);
		ScreenPopupHost.open(this, new ImportDecisionScreen(this, "Overlapping waypoints",
			"Some imported waypoints overlap existing waypoints.",
			ImportUiChrome.destination(),
			new ImportDecisionScreen.Choice("Keep existing waypoints", () -> finishAdd(world, MergeConflictPolicy.KEEP_CURRENT)),
			new ImportDecisionScreen.Choice("Replace overlapping waypoints", () -> finishAdd(world, MergeConflictPolicy.OVERRIDE_CONFLICTS))
		));
	}

	private void finishAdd(JsonObject world, MergeConflictPolicy policy) {
		int imported = ImportExportDataService.applyImportSingleWorldAddToCurrent(world, policy);
		setStatus(imported >= 0 ? ("Import complete (" + formatWaypointCount(imported) + ").") : "Import failed.");
		ScreenPopupHost.closeTo(this);
	}

	private static String formatWaypointCount(int count) {
		return count + (count == 1 ? " waypoint" : " waypoints");
	}

	private void setStatus(String msg) {
		this.status = msg;
		this.statusUntilMs = System.currentTimeMillis() + 4000L;
	}

	private void showSaveFailure(String message, java.io.IOException failure) {
		org.slf4j.LoggerFactory.getLogger(ImportFromWorldScreen.class).warn(message, failure);
		setStatus(message);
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
			if (overList(mx, my)) {
				int y = listY + LIST_TOP_PADDING - scrollPx;
				for (Row row : rows) {
					if (row == null) continue;
					int h = row.header ? 22 : 38;
					if (!row.header && row.entry != null) {
						if (my >= y && my < y + h) {
							selected = row.entry;
							updateSelectionActions();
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
		if (UiListViewport.contains(mx, my, listX, listY, listW + (maxScrollPx > 0 ? 6 : 0), listH)) {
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
		if (maxScrollPx <= 0) return false;
		scrollbarGrabOffset = scrollbar().grab(mouseX, mouseY, scrollPx);
		if (scrollbarGrabOffset < 0) return false;
		scrollbarDragTo(mouseY);
		draggingScrollbar = true;
		return true;
	}

	private void scrollbarDragTo(double mouseY) {
		scrollPx = UiListViewport.clampPixelScroll((int)Math.round(scrollbar().scrollAt(mouseY, scrollbarGrabOffset)), maxScrollPx);
	}

	private UiScrollTrack scrollbar() {
		return UiScrollTrack.pixels(listX + listW + 3, listY, listY + listH, listY + listH + maxScrollPx, 18);
	}

	private boolean overList(double mouseX, double mouseY) {
		return UiListViewport.contains(mouseX, mouseY, listX + 1, listY + 1, listW - 2, listH - 2);
	}

	@Override
	public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
		if (event != null && event.key() == GLFW.GLFW_KEY_ESCAPE) {
			closeToParent();
			return true;
		}
		if (event != null && (event.key() == GLFW.GLFW_KEY_UP || event.key() == GLFW.GLFW_KEY_DOWN)) {
			var entries = rows.stream().filter(row -> !row.header).map(Row::entry).toList();
			if (!entries.isEmpty()) {
				int index = selected == null ? -1 : entries.indexOf(selected);
				index = Math.max(0, Math.min(entries.size() - 1, index + (event.key() == GLFW.GLFW_KEY_DOWN ? 1 : -1)));
				selected = entries.get(index);
				revealSelection();
				updateSelectionActions();
			}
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

		ImportUiChrome.frame(guiGraphics, font, title, panelX, panelY, panelW, panelH, footerHeight());
		if (!rows.isEmpty()) {
			int descriptionY = panelY + 44;
			for (var line : descriptionLines) {
				guiGraphics.drawString(font, line, panelX + 14, descriptionY, UiTheme.TEXT_SUBTLE, false);
				descriptionY += font.lineHeight + 3;
			}
		}
		boolean hasSaves = rows.stream().anyMatch(row -> !row.header);
		if (hasSaves) {
			guiGraphics.fill(listX, listY, listX + listW, listY + listH, UiTheme.CONTROL_BG_DISABLED);
			com.wwaypoints.client.compat.GuiCompat.renderOutline(guiGraphics, listX, listY, listW, listH, UiTheme.PANEL_BORDER);
		}

		guiGraphics.enableScissor(listX + 1, listY + 1, listX + listW - 1, listY + listH - 1);
		int y = listY + LIST_TOP_PADDING - scrollPx;
		boolean anyEntries = rows.stream().anyMatch(row -> !row.header);
		for (Row row : rows) {
			if (row == null) continue;
			int h = row.header ? 22 : 38;
			if (y + h < listY) {
				y += h;
				continue;
			}
			if (y > listY + listH) {
				break;
			}

			if (row.header) {
				String label = row.headerText != null ? row.headerText : "";
				guiGraphics.drawString(this.font, Component.literal(label), listX + 10, y + 3, UiTheme.TEXT_MUTED, false);
			} else if (row.entry != null) {
				anyEntries = true;
				WorldEntry e = row.entry;
				boolean hovered = overList(mx, my) && my >= y && my < y + h;
				boolean isSelected = selected != null && selected.key.equals(e.key);
				int bg = isSelected ? UiTheme.ROW_SELECTED_BG : hovered ? UiTheme.ROW_HOVER_BG : 0;
				if (bg != 0) {
					guiGraphics.fill(listX + 1, y, listX + listW - 1, y + h, bg);
				}
				if (isSelected) {
					guiGraphics.fill(listX + 1, y, listX + 3, y + h, UiTheme.ROW_SELECTED_STRIP);
				}

				String title = e.title != null ? e.title : "";
				String sub = e.subtitle != null ? e.subtitle : "";
				String countText = e.waypointCount + (e.waypointCount == 1 ? " waypoint" : " waypoints");
				int countW = this.font.width(countText);
				int rightX = listX + listW - 10 - countW;

				int titleMaxW = Math.max(0, rightX - (listX + 10) - 10);
				String drawTitle = title;
				if (this.font.width(drawTitle) > titleMaxW && titleMaxW > this.font.width("...")) {
					drawTitle = this.font.plainSubstrByWidth(drawTitle, titleMaxW - this.font.width("...")) + "...";
				}
				int rowTextY = UiRenderUtil.centeredTextY(y, h, font.lineHeight + 12);
				guiGraphics.drawString(this.font, Component.literal(drawTitle), listX + 10, rowTextY, UiTheme.TEXT, false);

				String drawSub = sub;
				if (this.font.width(drawSub) > titleMaxW && titleMaxW > this.font.width("...")) {
					drawSub = this.font.plainSubstrByWidth(drawSub, titleMaxW - this.font.width("...")) + "...";
				}
				guiGraphics.drawString(this.font, Component.literal(drawSub), listX + 10, rowTextY + 12, UiTheme.TEXT_SUBTLE, false);

				guiGraphics.drawString(this.font, Component.literal(countText), rightX,
					UiRenderUtil.centeredTextY(y, h, font.lineHeight), UiTheme.TEXT_MUTED, false);
			}

			y += h;
		}

		if (!anyEntries) {
			guiGraphics.drawString(font, catalogError == null ? "No saved waypoints yet" : catalogError, listX + 4, listY + 12, UiTheme.TEXT, false);
			ImportUiChrome.paragraph(guiGraphics, font, catalogError == null ? "Worlds and servers appear here after you save waypoints in them. Use Refresh to check again." : "Check that your waypoint files are accessible, then choose Retry.", listX + 4, listY + 32, listW - 16, UiTheme.TEXT_SUBTLE);
		}
		guiGraphics.disableScissor();
		if (maxScrollPx > 0) scrollbar().render(guiGraphics, scrollPx, 0x3FFFFFFF, 0xB0FFFFFF);

		super.render(guiGraphics, mx, my, partialTick);

		if (status != null && System.currentTimeMillis() < statusUntilMs) {
			String message = this.font.plainSubstrByWidth(status, listW - 12);
			guiGraphics.drawCenteredString(this.font, Component.literal(message), listX + listW / 2, statusY, UiTheme.TEXT_MUTED);
		}

		com.wwaypoints.client.compat.GuiCompat.pose(guiGraphics).popMatrix();
	}

}
